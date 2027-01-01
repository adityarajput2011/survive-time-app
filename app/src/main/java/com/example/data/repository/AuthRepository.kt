package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.SessionStore
import com.example.data.local.StoredSession
import com.example.data.model.AuthRecoverRequest
import com.example.data.model.AuthRefreshRequest
import com.example.data.model.AuthSignInRequest
import com.example.data.model.AuthSignUpRequest
import com.example.data.model.AuthUpdateUserRequest
import com.example.data.model.AuthUserMetadata
import com.example.data.model.LookupAuthEmailByPhoneRequest
import com.example.data.model.Profile
import com.example.data.model.ProfileFcmTokenUpdateRequest
import com.example.data.model.ProfileInsertRequest
import com.example.data.model.ProfileUpdateRequest
import com.example.data.model.StorageSignRequest
import com.example.data.remote.SupabaseClient
import com.google.firebase.messaging.FirebaseMessaging
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response

sealed class ChangePasswordResult {
  data class Success(val message: String) : ChangePasswordResult()
  data class WrongCurrentPassword(val message: String) : ChangePasswordResult()
  data class Error(val message: String) : ChangePasswordResult()
}

/**
 * Shared Indian phone normalizer used across Sign Up, Login, Forgot/Change Password, and Admin checks.
 * Strips all non-digits and handles optional 0 / 91 / +91 / 091 / 0091 prefixes uniformly.
 */
fun normalizeIndianPhone10(raw: String?): String {
  val digits = raw.orEmpty().filter { it.isDigit() }
  return when {
    digits.length == 10 -> digits
    digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
    digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
    digits.length == 13 && digits.startsWith("091") -> digits.drop(3)
    digits.length == 14 && digits.startsWith("0091") -> digits.drop(4)
    digits.length > 10 -> digits.takeLast(10)
    else -> digits
  }
}

private sealed class PhoneLookupResult {
  data class Found(val email: String) : PhoneLookupResult()
  data class NotFound(val digits10: String, val message: String) : PhoneLookupResult()
  data class Failure(
    val message: String,
    val isMissingRpc: Boolean = false,
    val isUnauthorized: Boolean = false,
  ) : PhoneLookupResult()
}

fun maskEmailAddress(email: String): String {
  val trimmed = email.trim()
  val atIndex = trimmed.indexOf('@')
  if (atIndex <= 0 || atIndex == trimmed.lastIndex) return "***"
  val local = trimmed.substring(0, atIndex)
  val domain = trimmed.substring(atIndex)
  return if (local.length <= 1) {
    "***$domain"
  } else {
    "${local.first()}***$domain"
  }
}

class AuthRepository(
  private val client: SupabaseClient,
  private val sessionStore: SessionStore,
) {
  private val refreshMutex = Mutex()

  val sessionFlow: Flow<StoredSession> = sessionStore.sessionFlow

  /**
   * Extracts normalized 10-digit Indian mobile digits from user input
   * (e.g. "+91 98765 43210", "09876543210", "919876543210", "00919876543210" -> "9876543210").
   */
  fun normalizeIndianDigits10(raw: String): String = normalizeIndianPhone10(raw)

  /**
   * Formats phone number as `'91' + digits10` (e.g. "919876543210").
   */
  fun formatIndianPhoneWith91(raw: String): String {
    val digits10 = normalizeIndianDigits10(raw)
    return if (digits10.isNotBlank()) "91$digits10" else ""
  }

  internal fun parseLookupEmailResponse(rawBody: String?): String? {
    val trimmed = rawBody?.trim().orEmpty()
    if (trimmed.isBlank() || trimmed == "null" || trimmed == "\"\"") return null
    return try {
      val parsed = client.moshi.adapter(Any::class.java).fromJson(trimmed)
      when (parsed) {
        is String -> parsed.trim().takeIf { it.isNotBlank() && it.contains("@") }
        is Map<*, *> -> (parsed["email"] as? String)?.trim()?.takeIf { it.isNotBlank() && it.contains("@") }
        is List<*> -> {
          val first = parsed.firstOrNull()
          when (first) {
            is String -> first.trim().takeIf { it.isNotBlank() && it.contains("@") }
            is Map<*, *> -> (first["email"] as? String)?.trim()?.takeIf { it.isNotBlank() && it.contains("@") }
            else -> null
          }
        }
        else -> null
      }
    } catch (_: Exception) {
      trimmed.removeSurrounding("\"").trim().takeIf { it.contains("@") }
    }
  }

  private fun isNetworkException(e: Exception): Boolean =
    e is IOException || e is SocketTimeoutException || e is UnknownHostException

  private fun classifyLookupFailure(
    code: Int,
    rawCode: String?,
    message: String,
  ): PhoneLookupResult.Failure {
    val isMissingRpc = code == 404 ||
      rawCode.equals("PGRST202", ignoreCase = true) ||
      message.contains("could not find the function", ignoreCase = true)
    return when {
      isMissingRpc -> PhoneLookupResult.Failure(
        message = "Phone lookup service unavailable on Supabase (missing lookup_auth_email_by_phone RPC). Sign in with your Gmail address or run the SQL setup.",
        isMissingRpc = true,
      )
      code == 401 -> PhoneLookupResult.Failure(
        message = "Session/authorization error while verifying mobile number (HTTP 401). Please retry or sign in with your Gmail address.",
        isUnauthorized = true,
      )
      code == 403 || rawCode.equals("42501", ignoreCase = true) -> PhoneLookupResult.Failure(
        message = "Supabase permission/RLS error while looking up mobile number ($message). Please sign in with your Gmail address.",
      )
      code >= 500 -> PhoneLookupResult.Failure(
        message = "Supabase server error (HTTP $code) while looking up your mobile number. Please try again shortly.",
      )
      else -> PhoneLookupResult.Failure(
        message = "Phone lookup failed: $message",
      )
    }
  }

  private suspend fun callPhoneLookupRpcOnce(phoneParam: String): PhoneLookupResult {
    return try {
      var response = client.restApi.lookupAuthEmailByPhone(
        body = LookupAuthEmailByPhoneRequest(p_phone = phoneParam)
      )
      // If a stale/expired JWT in SessionStore caused HTTP 401 on an unauthenticated phone lookup, retry once with anon key.
      if (response.code() == 401 && BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank()) {
        response = client.restApi.lookupAuthEmailByPhone(
          body = LookupAuthEmailByPhoneRequest(p_phone = phoneParam),
          authorization = "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}",
        )
      }
      if (!response.isSuccessful) {
        val parsed = client.parseRawRpcError(response, "Phone lookup failed.")
        return classifyLookupFailure(response.code(), parsed.code, parsed.message)
      }
      val raw = try {
        response.body()?.string()
      } catch (e: Exception) {
        return PhoneLookupResult.Failure(
          message = "Network error reading phone lookup response. Please try again."
        )
      }
      val email = parseLookupEmailResponse(raw)
      if (email != null) {
        PhoneLookupResult.Found(email)
      } else {
        PhoneLookupResult.NotFound(
          digits10 = normalizeIndianDigits10(phoneParam),
          message = "No registered account found for mobile number ${normalizeIndianDigits10(phoneParam)}.",
        )
      }
    } catch (e: Exception) {
      val msg = if (isNetworkException(e)) {
        "Network error while looking up mobile number. Check your internet connection and try again."
      } else {
        "Error looking up mobile number: ${e.localizedMessage ?: "unexpected error"}"
      }
      PhoneLookupResult.Failure(message = msg)
    }
  }

  private suspend fun lookupEmailByPhoneInternal(
    rawPhone: String,
    useLocalCacheFallback: Boolean = true,
  ): PhoneLookupResult {
    val digits10 = normalizeIndianDigits10(rawPhone)
    if (digits10.length != 10) {
      return PhoneLookupResult.Failure("Enter a valid 10-digit Indian mobile number.")
    }

    val candidates = listOf(digits10, "91$digits10", "+91$digits10")
    for (candidate in candidates) {
      when (val res = callPhoneLookupRpcOnce(candidate)) {
        is PhoneLookupResult.Found -> {
          sessionStore.savePhoneEmailMapping("91$digits10", res.email)
          return res
        }
        is PhoneLookupResult.NotFound -> continue
        is PhoneLookupResult.Failure -> {
          // Only fall back to cached phone-to-email mapping when RPC itself is missing (404/PGRST202)
          if (res.isMissingRpc) {
            val mapped = sessionStore.getEmailForPhone(digits10)
            if (!mapped.isNullOrBlank() && mapped.contains("@")) {
              return PhoneLookupResult.Found(mapped)
            }
          }
          return res
        }
      }
    }

    // Check locally mapped auth identifier before concluding no account exists
    if (useLocalCacheFallback) {
      val mapped = sessionStore.getEmailForPhone(digits10)
      if (!mapped.isNullOrBlank() && mapped.contains("@")) {
        return PhoneLookupResult.Found(mapped)
      }
    }

    return PhoneLookupResult.NotFound(
      digits10 = digits10,
      message = "No registered account found for mobile number $digits10.",
    )
  }

  private suspend fun lookupEmailByPhoneRpc(rawPhone: String): RepoResult<String> {
    return when (val res = lookupEmailByPhoneInternal(rawPhone)) {
      is PhoneLookupResult.Found -> RepoResult.Success(res.email)
      is PhoneLookupResult.NotFound -> RepoResult.Error(res.message)
      is PhoneLookupResult.Failure -> RepoResult.Error(res.message, isUnauthorized = res.isUnauthorized)
    }
  }

  suspend fun signInWithMobileOrEmail(identifier: String, password: String): RepoResult<Profile> {
    val cleanIdentifier = identifier.trim()
    return try {
      val resolvedEmail = if (cleanIdentifier.contains("@")) {
        cleanIdentifier
      } else {
        when (val lookup = lookupEmailByPhoneRpc(cleanIdentifier)) {
          is RepoResult.Success -> lookup.data
          is RepoResult.Error -> return lookup
        }
      }

      val response = client.authApi.signInWithPassword(
        AuthSignInRequest(email = resolvedEmail, password = password)
      )
      if (!response.isSuccessful) {
        return RepoResult.Error(
          client.parseErrorMessage(response, "Sign in failed.")
        )
      }

      val body = response.body()
        ?: return RepoResult.Error("Empty authentication response from server.")
      val accessToken = body.access_token
      val userId = body.user?.id ?: body.id
      if (accessToken.isNullOrBlank() || userId.isNullOrBlank()) {
        return RepoResult.Error("Incomplete session returned by Supabase Auth.")
      }
      val userEmail = body.user?.email ?: body.email ?: resolvedEmail
      val expiresAt = body.expires_at ?: ((System.currentTimeMillis() / 1000L) + (body.expires_in ?: 3600L))

      // Fetch/ensure profile using explicit Bearer token BEFORE committing session
      // so any profile error stays visible on AuthScreen instead of navigating away.
      val profileResult = ensureProfile(
        userId = userId,
        email = userEmail,
        explicitAuthorization = "Bearer $accessToken",
      )
      if (profileResult is RepoResult.Error) {
        return profileResult
      }

      val profile = (profileResult as RepoResult.Success).data
      sessionStore.saveSession(
        accessToken = accessToken,
        refreshToken = body.refresh_token,
        expiresAtEpochSec = expiresAt,
        userId = userId,
        userEmail = userEmail,
      )
      if (!cleanIdentifier.contains("@")) {
        sessionStore.savePhoneEmailMapping(formatIndianPhoneWith91(cleanIdentifier), userEmail)
      }
      val profPhone = profile.phone
      val profEmail = profile.email ?: userEmail
      if (!profPhone.isNullOrBlank() && !profEmail.isNullOrBlank()) {
        sessionStore.savePhoneEmailMapping(formatIndianPhoneWith91(profPhone), profEmail)
      }
      RepoResult.Success(profile)
    } catch (e: Exception) {
      RepoResult.Error(e.localizedMessage ?: "Network error during sign in.")
    }
  }

  /**
   * Instant-entry sign up:
   * 1. Calls Supabase Auth `signUp` with user metadata.
   * 2. If `access_token` is not immediately returned, attempts `signInWithPassword`
   *    and surfaces the exact Supabase error if that fails.
   * 3. Always upserts `profiles` with `id = user.id`, `phone = '91' + digits10`,
   *    `email`, `in_game_name`, `free_fire_uid` before saving session—showing any exact
   *    Supabase error on failure instead of hiding it.
   */
  suspend fun signUp(
    email: String,
    password: String,
    inGameName: String,
    freeFireUid: String,
    phone: String,
    referralCode: String? = null,
  ): RepoResult<Profile> {
    return try {
      val cleanEmail = email.trim()
      val cleanIgn = inGameName.trim().ifBlank { null }
      val cleanUid = freeFireUid.trim().ifBlank { null }
      val digits10 = normalizeIndianDigits10(phone)
      if (digits10.length != 10) {
        return RepoResult.Error("Enter a valid 10-digit Indian mobile number.")
      }
      val formattedPhone = "91$digits10"
      val cleanReferral = referralCode?.trim()?.uppercase()?.ifBlank { null }

      // Prevent duplicate account creation if this normalized phone number already belongs to an account.
      // Do not fall back to stale local device cache after the live RPC returns not found for all variants.
      when (val existingPhoneCheck = lookupEmailByPhoneInternal(digits10, useLocalCacheFallback = false)) {
        is PhoneLookupResult.Found -> {
          return RepoResult.Error(
            "An account is already registered with mobile number $digits10 (${maskEmailAddress(existingPhoneCheck.email)}). Please switch to Login instead."
          )
        }
        is PhoneLookupResult.Failure -> {
          if (!existingPhoneCheck.isMissingRpc) {
            return RepoResult.Error(existingPhoneCheck.message)
          }
        }
        is PhoneLookupResult.NotFound -> Unit
      }

      val response = client.authApi.signUp(
        AuthSignUpRequest(
          email = cleanEmail,
          password = password,
          data = AuthUserMetadata(
            in_game_name = cleanIgn,
            free_fire_uid = cleanUid,
            phone = formattedPhone,
            referral_code = cleanReferral,
          ),
        )
      )
      if (!response.isSuccessful) {
        val rawErr = client.parseErrorMessage(response, "Could not create account.")
        val looksDuplicate = response.code() == 422 ||
          rawErr.contains("already registered", ignoreCase = true) ||
          rawErr.contains("already exists", ignoreCase = true) ||
          rawErr.contains("duplicate", ignoreCase = true)
        return RepoResult.Error(
          if (looksDuplicate) {
            "An account with this email or mobile number already exists. Please switch to Login instead. ($rawErr)"
          } else {
            rawErr
          }
        )
      }
      val body = response.body()
        ?: return RepoResult.Error("Empty sign-up response from server.")

      // Supabase GoTrue returns an empty identities list when email already exists with confirmation enabled.
      if (body.user?.identities != null && body.user.identities.isEmpty()) {
        return RepoResult.Error(
          "An account with this email already exists. Please switch to Login or reset your password."
        )
      }

      var accessToken = body.access_token
      var refreshToken = body.refresh_token
      var expiresIn = body.expires_in
      var expiresAtField = body.expires_at
      var userId = body.user?.id ?: body.id
      var userEmail = body.user?.email ?: body.email ?: cleanEmail

      if (accessToken.isNullOrBlank()) {
        val loginRes = client.authApi.signInWithPassword(
          AuthSignInRequest(email = cleanEmail, password = password)
        )
        if (!loginRes.isSuccessful) {
          return RepoResult.Error(
            client.parseErrorMessage(loginRes, "Sign-in after account creation failed.")
          )
        }
        val loginBody = loginRes.body()
          ?: return RepoResult.Error("Empty sign-in response after account creation.")
        accessToken = loginBody.access_token
        refreshToken = loginBody.refresh_token
        expiresIn = loginBody.expires_in
        expiresAtField = loginBody.expires_at
        userId = loginBody.user?.id ?: loginBody.id ?: userId
        userEmail = loginBody.user?.email ?: loginBody.email ?: cleanEmail
      }

      if (accessToken.isNullOrBlank() || userId.isNullOrBlank()) {
        return RepoResult.Error("Supabase Auth did not return a valid session token or user ID.")
      }

      // Check whether a profile already exists so we NEVER overwrite existing wallet balances with 0.0.
      val existingCheck = runCatching {
        client.restApi.getProfile(
          idFilter = "eq.$userId",
          authorization = "Bearer $accessToken",
        )
      }.getOrNull()
      val existingProfile = if (existingCheck?.isSuccessful == true) {
        existingCheck.body()?.firstOrNull()
      } else {
        null
      }

      val finalProfile = if (existingProfile != null) {
        val needsPatch = existingProfile.phone.isNullOrBlank() ||
          existingProfile.in_game_name.isNullOrBlank() ||
          existingProfile.free_fire_uid.isNullOrBlank()
        if (needsPatch) {
          val patchRes = client.restApi.updateProfile(
            idFilter = "eq.$userId",
            body = ProfileUpdateRequest(
              phone = existingProfile.phone ?: formattedPhone,
              in_game_name = existingProfile.in_game_name ?: cleanIgn,
              free_fire_uid = existingProfile.free_fire_uid ?: cleanUid,
            ),
            authorization = "Bearer $accessToken",
          )
          if (patchRes.isSuccessful) {
            patchRes.body()?.firstOrNull() ?: existingProfile
          } else {
            existingProfile
          }
        } else {
          existingProfile
        }
      } else {
        // Always upsert profiles with id = user.id, phone = '91' + digits10, email, in_game_name, free_fire_uid
        // before saving session so any Supabase upsert error is displayed immediately on AuthScreen.
        val upsertPayload = ProfileInsertRequest(
          id = userId,
          email = userEmail,
          phone = formattedPhone,
          in_game_name = cleanIgn,
          free_fire_uid = cleanUid,
          wallet_balance = 0.0,
        )
        val upsertResponse = client.restApi.upsertProfile(
          body = upsertPayload,
          authorization = "Bearer $accessToken",
        )
        if (!upsertResponse.isSuccessful) {
          return RepoResult.Error(
            client.parseErrorMessage(upsertResponse, "Failed to upsert player profile.")
          )
        }
        upsertResponse.body()?.firstOrNull()
          ?: return RepoResult.Error("Profile upsert returned an empty response.")
      }

      val expiresAt = expiresAtField ?: ((System.currentTimeMillis() / 1000L) + (expiresIn ?: 3600L))
      sessionStore.clearPendingProfileMetadata()
      sessionStore.savePhoneEmailMapping(formattedPhone, userEmail)
      sessionStore.saveSession(
        accessToken = accessToken,
        refreshToken = refreshToken,
        expiresAtEpochSec = expiresAt,
        userId = userId,
        userEmail = userEmail,
      )
      RepoResult.Success(finalProfile)
    } catch (e: Exception) {
      RepoResult.Error(e.localizedMessage ?: "Network error during sign up.")
    }
  }

  /**
   * Looks up the registered email by 10-digit Indian mobile number and returns ONLY
   * a masked preview (e.g. `a***@gmail.com`) so full emails are never exposed to unauthenticated callers.
   */
  suspend fun lookupMaskedEmailByPhone(rawPhone: String): RepoResult<String> {
    return try {
      when (val lookup = lookupEmailByPhoneRpc(rawPhone)) {
        is RepoResult.Success -> RepoResult.Success(maskEmailAddress(lookup.data))
        is RepoResult.Error -> lookup
      }
    } catch (e: Exception) {
      RepoResult.Error(e.localizedMessage ?: "Network error while checking mobile number.")
    }
  }

  suspend fun recoverPassword(
    emailOrPhone: String,
    redirectTo: String = RECOVERY_REDIRECT_URI,
  ): RepoResult<String> {
    return try {
      val trimmed = emailOrPhone.trim()
      val targetEmail = if (trimmed.contains("@")) {
        trimmed
      } else {
        when (val lookup = lookupEmailByPhoneRpc(trimmed)) {
          is RepoResult.Success -> lookup.data
          is RepoResult.Error -> return lookup
        }
      }
      val response = client.authApi.recoverPassword(
        body = AuthRecoverRequest(email = targetEmail),
        redirectTo = redirectTo,
      )
      if (!response.isSuccessful) {
        return RepoResult.Error(
          client.parseErrorMessage(response, "Could not send password reset email.")
        )
      }
      val masked = maskEmailAddress(targetEmail)
      RepoResult.Success("Password reset link sent to $masked. Open the link from your inbox to set a new password.")
    } catch (e: Exception) {
      RepoResult.Error(e.localizedMessage ?: "Network error sending password reset.")
    }
  }

  /**
   * Re-authenticates with the user's current password via Supabase Auth `signInWithPassword`,
   * then updates the password via `PUT /auth/v1/user` and clears the temporary session so
   * the user returns cleanly to Login.
   */
  suspend fun changePasswordWithCurrentPassword(
    mobile: String,
    optionalEmail: String,
    currentPassword: String,
    newPassword: String,
  ): ChangePasswordResult {
    val digits10 = normalizeIndianDigits10(mobile)
    if (digits10.length != 10) {
      return ChangePasswordResult.Error("Enter a valid 10-digit Indian mobile number.")
    }
    if (currentPassword.isBlank()) {
      return ChangePasswordResult.Error("Enter your current password.")
    }
    if (newPassword.length < 6) {
      return ChangePasswordResult.Error("New password must be at least 6 characters.")
    }
    return try {
      val cleanEmail = optionalEmail.trim()
      val targetEmail = if (cleanEmail.isNotBlank() && cleanEmail.contains("@")) {
        cleanEmail
      } else {
        when (val lookup = lookupEmailByPhoneRpc(digits10)) {
          is RepoResult.Success -> lookup.data
          is RepoResult.Error -> return ChangePasswordResult.Error(lookup.message)
        }
      }

      val authResponse = client.authApi.signInWithPassword(
        AuthSignInRequest(email = targetEmail, password = currentPassword)
      )
      if (!authResponse.isSuccessful) {
        val rawMsg = client.parseErrorMessage(authResponse, "Current password is incorrect.")
        val looksLikeWrongPassword = authResponse.code() == 400 ||
          authResponse.code() == 401 ||
          rawMsg.contains("invalid", ignoreCase = true) ||
          rawMsg.contains("credential", ignoreCase = true) ||
          rawMsg.contains("password", ignoreCase = true)
        return if (looksLikeWrongPassword) {
          ChangePasswordResult.WrongCurrentPassword(
            "Current password is incorrect. Double-check it or reset via Gmail Link."
          )
        } else {
          ChangePasswordResult.Error(rawMsg)
        }
      }

      val freshToken = authResponse.body()?.access_token
      if (freshToken.isNullOrBlank()) {
        return ChangePasswordResult.Error("Could not verify current password session.")
      }

      val updateResponse = client.authApi.updateUser(
        body = AuthUpdateUserRequest(password = newPassword),
        authorization = "Bearer $freshToken",
      )
      if (!updateResponse.isSuccessful) {
        return ChangePasswordResult.Error(
          client.parseErrorMessage(updateResponse, "Failed to update password.")
        )
      }

      // Sign out temporary re-auth session so user signs in cleanly with their new password
      runCatching { client.authApi.signOut() }
      sessionStore.clearSession()
      ChangePasswordResult.Success("Password updated successfully! Please login with your new password.")
    } catch (e: Exception) {
      ChangePasswordResult.Error(e.localizedMessage ?: "Network error while changing password.")
    }
  }

  /**
   * Completes the `/reset-password` recovery flow using the recovery access token
   * delivered via the Supabase Auth reset link.
   */
  suspend fun updatePasswordWithRecoveryToken(
    recoveryAccessToken: String,
    newPassword: String,
  ): RepoResult<String> {
    if (recoveryAccessToken.isBlank()) {
      return RepoResult.Error("Recovery session expired or invalid. Please request a new reset link.")
    }
    if (newPassword.length < 6) {
      return RepoResult.Error("New password must be at least 6 characters.")
    }
    return try {
      val response = client.authApi.updateUser(
        body = AuthUpdateUserRequest(password = newPassword),
        authorization = "Bearer $recoveryAccessToken",
      )
      if (!response.isSuccessful) {
        return RepoResult.Error(
          client.parseErrorMessage(response, "Could not update password. Please request a new reset link.")
        )
      }
      sessionStore.clearSession()
      RepoResult.Success("Password reset complete! Please login with your new password.")
    } catch (e: Exception) {
      RepoResult.Error(e.localizedMessage ?: "Network error updating password.")
    }
  }

  suspend fun ensureProfile(
    userId: String,
    email: String?,
    explicitPhone: String? = null,
    explicitIgn: String? = null,
    explicitUid: String? = null,
    explicitAuthorization: String? = null,
  ): RepoResult<Profile> {
    val block: suspend () -> RepoResult<Profile> = {
      val fetchResponse = client.restApi.getProfile(
        idFilter = "eq.$userId",
        authorization = explicitAuthorization,
      )
      if (!fetchResponse.isSuccessful) {
        RepoResult.Error(
          message = client.parseErrorMessage(fetchResponse, "Failed to fetch player profile."),
          isUnauthorized = fetchResponse.code() == 401,
        )
      } else {
        val stored = sessionStore.getCurrentSession()
        val desiredPhone = explicitPhone ?: stored.pendingPhone
        val desiredIgn = explicitIgn ?: stored.pendingIgn
        val desiredUid = explicitUid ?: stored.pendingUid

        val existing = fetchResponse.body()?.firstOrNull()
        if (existing != null) {
          val needsMetadataSync =
            (!desiredPhone.isNullOrBlank() && existing.phone.isNullOrBlank()) ||
              (!desiredIgn.isNullOrBlank() && existing.in_game_name.isNullOrBlank()) ||
              (!desiredUid.isNullOrBlank() && existing.free_fire_uid.isNullOrBlank())

          if (needsMetadataSync) {
            val patchResponse = client.restApi.updateProfile(
              idFilter = "eq.$userId",
              body = ProfileUpdateRequest(
                phone = desiredPhone ?: existing.phone,
                in_game_name = desiredIgn ?: existing.in_game_name,
                free_fire_uid = desiredUid ?: existing.free_fire_uid,
              ),
              authorization = explicitAuthorization,
            )
            if (!patchResponse.isSuccessful) {
              RepoResult.Error(
                message = client.parseErrorMessage(patchResponse, "Failed to sync player profile."),
                isUnauthorized = patchResponse.code() == 401,
              )
            } else {
              val patched = patchResponse.body()?.firstOrNull() ?: existing
              sessionStore.clearPendingProfileMetadata()
              RepoResult.Success(patched)
            }
          } else {
            sessionStore.clearPendingProfileMetadata()
            RepoResult.Success(existing)
          }
        } else {
          val insertPayload = ProfileInsertRequest(
            id = userId,
            email = email ?: stored.userEmail,
            phone = desiredPhone,
            in_game_name = desiredIgn ?: email?.substringBefore("@")?.take(20),
            free_fire_uid = desiredUid,
            wallet_balance = 0.0,
          )
          val createResponse = client.restApi.upsertProfile(
            body = insertPayload,
            authorization = explicitAuthorization,
          )
          if (!createResponse.isSuccessful) {
            RepoResult.Error(
              message = client.parseErrorMessage(createResponse, "Failed to create player profile."),
              isUnauthorized = createResponse.code() == 401,
            )
          } else {
            val created = createResponse.body()?.firstOrNull()
            if (created == null) {
              RepoResult.Error("Profile creation returned no record.")
            } else {
              sessionStore.clearPendingProfileMetadata()
              RepoResult.Success(created)
            }
          }
        }
      }
    }

    return if (explicitAuthorization != null) {
      try {
        block()
      } catch (e: Exception) {
        RepoResult.Error(e.localizedMessage ?: "Network error occurred.")
      }
    } else {
      executeAuthenticated(block)
    }
  }

  suspend fun refreshCurrentProfile(): RepoResult<Profile> {
    val session = sessionStore.getCurrentSession()
    val userId = session.userId
      ?: return RepoResult.Error("Not signed in.", isUnauthorized = true)
    val result = ensureProfile(userId = userId, email = session.userEmail)
    if (result is RepoResult.Success) {
      runCatching { syncFcmToken() }
    }
    return result
  }

  suspend fun syncFcmToken(explicitToken: String? = null): RepoResult<Unit> {
    val session = sessionStore.getCurrentSession()
    val userId = session.userId ?: return RepoResult.Error("Not signed in.", isUnauthorized = true)
    val token = explicitToken?.trim()?.takeIf { it.isNotEmpty() } ?: fetchCurrentFcmToken()
      ?: return RepoResult.Error("FCM token unavailable.")

    return executeAuthenticated {
      val response = try {
        client.restApi.updateProfileFcmToken(
          idFilter = "eq.$userId",
          body = ProfileFcmTokenUpdateRequest(fcm_token = token),
        )
      } catch (e: Exception) {
        return@executeAuthenticated RepoResult.Error(e.message ?: "Failed to sync FCM token.")
      }
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Failed to sync FCM token."),
          isUnauthorized = response.code() == 401,
        )
      }
      RepoResult.Success(Unit)
    }
  }

  private suspend fun fetchCurrentFcmToken(): String? = runCatching {
    withTimeoutOrNull(2_000L) {
      suspendCancellableCoroutine<String?> { continuation ->
        FirebaseMessaging.getInstance().token
          .addOnCompleteListener { task ->
            if (continuation.isActive) {
              continuation.resume(if (task.isSuccessful) task.result else null)
            }
          }
      }
    }
  }.getOrNull()

  suspend fun updateProfileDetails(
    inGameName: String,
    freeFireUid: String,
    phone: String,
    avatarUrl: String? = null,
  ): RepoResult<Profile> {
    val session = sessionStore.getCurrentSession()
    val userId = session.userId
      ?: return RepoResult.Error("Not signed in.", isUnauthorized = true)
    val digits10 = normalizeIndianDigits10(phone)
    val formattedPhone = when {
      phone.isBlank() -> null
      digits10.length == 10 -> "91$digits10"
      else -> phone.trim()
    }
    return executeAuthenticated {
      val response = client.restApi.updateProfile(
        idFilter = "eq.$userId",
        body = ProfileUpdateRequest(
          phone = formattedPhone,
          in_game_name = inGameName.trim().ifBlank { null },
          free_fire_uid = freeFireUid.trim().ifBlank { null },
          avatar_url = avatarUrl?.takeIf { it.isNotBlank() },
        ),
      )
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Unable to update profile."),
          isUnauthorized = response.code() == 401,
        )
      }
      val updated = response.body()?.firstOrNull()
        ?: return@executeAuthenticated RepoResult.Error("Profile update returned empty response.")
      if (!formattedPhone.isNullOrBlank() && !updated.email.isNullOrBlank()) {
        sessionStore.savePhoneEmailMapping(formattedPhone, updated.email)
      }
      RepoResult.Success(updated)
    }
  }

  suspend fun uploadProfileAvatar(
    bytes: ByteArray,
    mimeType: String,
    extension: String,
  ): RepoResult<Profile> {
    val normalizedMime = mimeType.trim().lowercase()
    if (!normalizedMime.startsWith("image/")) {
      return RepoResult.Error("Only image files are supported for profile avatars.")
    }
    if (bytes.isEmpty()) {
      return RepoResult.Error("Selected image file is empty.")
    }
    if (bytes.size > MAX_AVATAR_BYTES) {
      return RepoResult.Error("Image exceeds the 5 MB size limit.")
    }

    val session = sessionStore.getCurrentSession()
    val userId = session.userId
      ?: return RepoResult.Error("Not signed in.", isUnauthorized = true)

    val safeExt = extension.lowercase().trimStart('.')
      .takeIf { it in ALLOWED_AVATAR_EXTENSIONS }
      ?: when (normalizedMime) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        else -> "jpg"
      }
    val objectPath = "$userId/avatar.$safeExt"

    return executeAuthenticated {
      val mediaType = normalizedMime.toMediaTypeOrNull()
      val requestBody = bytes.toRequestBody(mediaType)
      val uploadResponse = client.storageApi.uploadAvatar(
        path = objectPath,
        contentType = normalizedMime,
        upsert = "true",
        body = requestBody,
      )
      if (!uploadResponse.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(uploadResponse, "Failed to upload avatar image."),
          isUnauthorized = uploadResponse.code() == 401,
        )
      }

      val rawPublicUrl = client.storagePublicUrl(bucket = "avatars", objectPath = objectPath)
      val finalAvatarUrl = if (client.isUrlPubliclyReadable(rawPublicUrl)) {
        client.storagePublicUrl(
          bucket = "avatars",
          objectPath = objectPath,
          cacheBuster = System.currentTimeMillis(),
        )
      } else {
        val signResponse = client.storageApi.createSignedAvatarUrl(
          path = objectPath,
          body = StorageSignRequest(expiresIn = 31536000),
        )
        val signedPath = if (signResponse.isSuccessful) {
          signResponse.body()?.signedURL?.takeIf { it.isNotBlank() }
        } else {
          null
        }
        if (signedPath != null) {
          client.resolveSignedStorageUrl(signedPath)
        } else {
          client.storagePublicUrl(
            bucket = "avatars",
            objectPath = objectPath,
            cacheBuster = System.currentTimeMillis(),
          )
        }
      }

      val patchResponse = client.restApi.updateProfile(
        idFilter = "eq.$userId",
        body = ProfileUpdateRequest(avatar_url = finalAvatarUrl),
      )
      if (!patchResponse.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(patchResponse, "Failed to save avatar URL to profile."),
          isUnauthorized = patchResponse.code() == 401,
        )
      }
      val updated = patchResponse.body()?.firstOrNull()
        ?: return@executeAuthenticated RepoResult.Error("Profile avatar update returned empty response.")
      RepoResult.Success(updated)
    }
  }

  private companion object {
    const val MAX_AVATAR_BYTES = 5 * 1024 * 1024
    val ALLOWED_AVATAR_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif")
    const val RECOVERY_REDIRECT_URI = "survivetime://reset-password"
  }

  suspend fun signOut() {
    try {
      client.authApi.signOut()
    } catch (_: Exception) {
      // Clear local session regardless of network failure
    } finally {
      sessionStore.clearSession()
    }
  }

  suspend fun <T> executeAuthenticated(block: suspend () -> RepoResult<T>): RepoResult<T> {
    val firstAttempt = try {
      block()
    } catch (e: Exception) {
      return RepoResult.Error(e.localizedMessage ?: "Network error occurred.")
    }

    if (firstAttempt is RepoResult.Error && firstAttempt.isUnauthorized) {
      val refreshed = tryRefreshToken()
      if (refreshed) {
        return try {
          block()
        } catch (e: Exception) {
          RepoResult.Error(e.localizedMessage ?: "Network error after token refresh.")
        }
      }
    }
    return firstAttempt
  }

  suspend fun <T> executeRestCall(
    fallbackError: String,
    call: suspend () -> Response<T>,
  ): RepoResult<T> {
    return executeAuthenticated {
      val response = call()
      if (response.isSuccessful) {
        val body = response.body()
        if (body != null) {
          RepoResult.Success(body)
        } else {
          RepoResult.Error("Server returned an empty response.")
        }
      } else {
        RepoResult.Error(
          message = client.parseErrorMessage(response, fallbackError),
          isUnauthorized = response.code() == 401,
        )
      }
    }
  }

  /**
   * Proactively refreshes the stored session if the access token is missing or near expiry.
   * Preserves the stored session on transient network/5xx/rate-limit errors.
   */
  suspend fun refreshSessionIfNeeded(bufferSeconds: Long = 60L): Boolean {
    val session = sessionStore.getCurrentSession()
    if (!session.hasRefreshableSession) return session.isAuthenticated
    val nowSec = System.currentTimeMillis() / 1000L
    val needsRefresh = session.accessToken.isNullOrBlank() ||
      (session.expiresAtEpochSec > 0L && nowSec >= session.expiresAtEpochSec - bufferSeconds)
    return if (needsRefresh) {
      tryRefreshToken()
    } else {
      true
    }
  }

  private suspend fun tryRefreshToken(): Boolean = refreshMutex.withLock {
    val session = sessionStore.getCurrentSession()
    val refreshToken = session.refreshToken ?: return@withLock false
    return@withLock try {
      val res = client.authApi.refreshSession(AuthRefreshRequest(refreshToken))
      if (!res.isSuccessful) {
        val code = res.code()
        val msg = client.parseErrorMessage(res, "").lowercase()
        val permanentlyInvalid = code == 401 || (
          code == 400 && (
            msg.contains("invalid_grant") ||
              msg.contains("refresh_token") ||
              msg.contains("session_not_found") ||
              msg.contains("revoked") ||
              msg.contains("expired") ||
              msg.contains("not found")
            )
          )
        if (permanentlyInvalid) {
          sessionStore.clearSession()
        }
        return@withLock false
      }
      val body = res.body() ?: return@withLock false
      val newAccess = body.access_token ?: return@withLock false
      val newUserId = body.user?.id ?: body.id ?: session.userId ?: return@withLock false
      val expiresAt = body.expires_at ?: ((System.currentTimeMillis() / 1000L) + (body.expires_in ?: 3600L))
      sessionStore.saveSession(
        accessToken = newAccess,
        refreshToken = body.refresh_token ?: refreshToken,
        expiresAtEpochSec = expiresAt,
        userId = newUserId,
        userEmail = body.user?.email ?: body.email ?: session.userEmail,
      )
      true
    } catch (_: Exception) {
      false
    }
  }
}
