package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.SessionStore
import com.example.data.model.SupabaseErrorResponse
import com.squareup.moshi.Moshi
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

data class ParsedSupabaseError(
  val httpStatus: Int,
  val code: String?,
  val message: String,
  val details: String?,
  val hint: String?,
  val formatted: String,
)

class SupabaseClient(
  private val sessionStore: SessionStore,
  private val baseUrl: String = BuildConfig.SUPABASE_URL,
) {
  val moshi: Moshi = Moshi.Builder().build()

  private val errorAdapter = moshi.adapter(SupabaseErrorResponse::class.java)

  private val supabaseHeaderInterceptor = Interceptor { chain ->
    val original = chain.request()
    val builder = original.newBuilder()
      .header("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)

    if (original.header("Authorization") == null) {
      val token = runBlocking { sessionStore.getCurrentSession().accessToken }
      if (!token.isNullOrBlank()) {
        builder.header("Authorization", "Bearer $token")
      }
    }

    if (original.method in listOf("POST", "PATCH", "PUT")) {
      if (original.header("Content-Type") == null) {
        builder.header("Content-Type", "application/json")
      }
    }

    chain.proceed(builder.build())
  }

  private val loggingInterceptor = HttpLoggingInterceptor().apply {
    level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
    else HttpLoggingInterceptor.Level.NONE
  }

  private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
    .addInterceptor(supabaseHeaderInterceptor)
    .addInterceptor(loggingInterceptor)
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(25, TimeUnit.SECONDS)
    .writeTimeout(20, TimeUnit.SECONDS)
    .build()

  private val retrofit: Retrofit = Retrofit.Builder()
    .baseUrl(ensureTrailingSlash(baseUrl))
    .client(okHttpClient)
    .addConverterFactory(MoshiConverterFactory.create(moshi))
    .build()

  val authApi: SupabaseAuthApi = retrofit.create(SupabaseAuthApi::class.java)
  val restApi: SupabaseRestApi = retrofit.create(SupabaseRestApi::class.java)
  val functionsApi: SupabaseFunctionsApi = retrofit.create(SupabaseFunctionsApi::class.java)
  val storageApi: SupabaseStorageApi = retrofit.create(SupabaseStorageApi::class.java)

  fun storagePublicUrl(
    bucket: String,
    objectPath: String,
    cacheBuster: Long? = null,
  ): String {
    val cleanBase = baseUrl.trimEnd('/')
    val cleanPath = objectPath.trimStart('/')
    val base = "$cleanBase/storage/v1/object/public/$bucket/$cleanPath"
    return if (cacheBuster != null) "$base?v=$cacheBuster" else base
  }

  fun resolveSignedStorageUrl(signedPath: String): String {
    val cleanBase = baseUrl.trimEnd('/')
    return when {
      signedPath.startsWith("http://") || signedPath.startsWith("https://") -> signedPath
      signedPath.startsWith("/storage/v1") -> "$cleanBase$signedPath"
      signedPath.startsWith("/") -> "$cleanBase/storage/v1$signedPath"
      else -> "$cleanBase/storage/v1/$signedPath"
    }
  }

  suspend fun isUrlPubliclyReadable(url: String): Boolean =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      try {
        val request = okhttp3.Request.Builder()
          .url(url)
          .head()
          .build()
        okHttpClient.newCall(request).execute().use { response ->
          response.isSuccessful
        }
      } catch (_: Exception) {
        false
      }
    }

  fun <T> parseErrorMessage(response: Response<T>, fallback: String): String {
    val raw = try {
      response.errorBody()?.string()
    } catch (_: Exception) {
      null
    }
    if (!raw.isNullOrBlank()) {
      try {
        val parsed = errorAdapter.fromJson(raw)
        if (parsed != null) {
          return parsed.bestMessage(fallback)
        }
      } catch (_: Exception) {
        // Return raw body below so Supabase error message is never hidden
      }
      return "${raw.trim().take(300)} (HTTP ${response.code()})"
    }
    return "$fallback (HTTP ${response.code()})"
  }

  fun <T> parseRawRpcError(response: Response<T>, fallback: String): ParsedSupabaseError {
    val status = response.code()
    val raw = try {
      response.errorBody()?.string()
    } catch (_: Exception) {
      null
    }
    if (!raw.isNullOrBlank()) {
      try {
        val parsed = errorAdapter.fromJson(raw)
        if (parsed != null) {
          val resolvedMessage = parsed.message?.takeIf { it.isNotBlank() }
            ?: parsed.error_description?.takeIf { it.isNotBlank() }
            ?: parsed.msg?.takeIf { it.isNotBlank() }
            ?: parsed.error?.takeIf { it.isNotBlank() }
            ?: fallback
          return ParsedSupabaseError(
            httpStatus = status,
            code = parsed.code?.takeIf { it.isNotBlank() },
            message = resolvedMessage,
            details = parsed.details?.takeIf { it.isNotBlank() },
            hint = parsed.hint?.takeIf { it.isNotBlank() },
            formatted = parsed.formatRawRpcError(status, fallback),
          )
        }
      } catch (_: Exception) {
        // Fall through to raw body formatting below.
      }
      val snippet = raw.trim().take(500)
      return ParsedSupabaseError(
        httpStatus = status,
        code = "unparsed",
        message = snippet,
        details = null,
        hint = null,
        formatted = "HTTP $status\nerror.code: unparsed\nerror.message: $snippet\nerror.details: null",
      )
    }
    return ParsedSupabaseError(
      httpStatus = status,
      code = "empty_body",
      message = fallback,
      details = null,
      hint = null,
      formatted = "HTTP $status\nerror.code: empty_body\nerror.message: $fallback\nerror.details: null",
    )
  }

  fun parseContentRangeTotal(response: Response<*>): Long? {
    val contentRange = response.headers()["Content-Range"] ?: return null
    val slashIdx = contentRange.lastIndexOf('/')
    if (slashIdx == -1 || slashIdx >= contentRange.length - 1) return null
    val totalPart = contentRange.substring(slashIdx + 1).trim()
    return totalPart.toLongOrNull()
  }

  private fun ensureTrailingSlash(url: String): String =
    if (url.endsWith("/")) url else "$url/"
}
