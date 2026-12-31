package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class FirestoreOperationType(val value: String) {
  GET("get"),
  LIST("list"),
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  WRITE("write"),
}

/**
 * Provides the single named Firestore database instance strictly for:
 * - `app_config/security`
 * - `app_config/wallet_limits`
 * - `app_config/support_links`
 * - `admin_gate/config`
 * - `telemetry_logs` collection (Spark quota/retention config logs only)
 *
 * Auth, players, wallets, deposits, withdrawals, ledger, matches, and leaderboard remain in Supabase.
 */
object FirestoreConfigProvider {
  const val APP_CONFIG_COLLECTION = "app_config"
  const val SECURITY_DOC_ID = "security"
  const val WALLET_LIMITS_DOC_ID = "wallet_limits"
  const val SUPPORT_LINKS_DOC_ID = "support_links"

  const val SECURITY_PATH = "$APP_CONFIG_COLLECTION/$SECURITY_DOC_ID"
  const val WALLET_LIMITS_PATH = "$APP_CONFIG_COLLECTION/$WALLET_LIMITS_DOC_ID"
  const val SUPPORT_LINKS_PATH = "$APP_CONFIG_COLLECTION/$SUPPORT_LINKS_DOC_ID"

  const val ADMIN_GATE_COLLECTION = "admin_gate"
  const val ADMIN_GATE_DOC_ID = "config"
  const val ADMIN_GATE_PATH = "$ADMIN_GATE_COLLECTION/$ADMIN_GATE_DOC_ID"

  const val TELEMETRY_LOGS_COLLECTION = "telemetry_logs"

  fun getNamedFirestoreOrNull(context: Context): FirebaseFirestore? {
    return try {
      if (FirebaseApp.getApps(context).isEmpty()) {
        FirebaseApp.initializeApp(context)
      }
      val dbId = context.getString(R.string.firestore_database_id).trim()
      if (dbId.isEmpty()) {
        Log.w("FirestoreConfig", "Missing firestore_database_id resource; using defaults.")
        null
      } else {
        FirebaseFirestore.getInstance(dbId)
      }
    } catch (e: Exception) {
      Log.w("FirestoreConfig", "Firestore unavailable (${e.message}); falling back to defaults.")
      null
    }
  }

  fun handleFirestoreError(
    exception: Throwable,
    operationType: FirestoreOperationType,
    path: String,
  ): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
      ?: causes.firstOrNull { it !is CancellationException }
      ?: exception

    val payload = JSONObject().apply {
      put("error", rootError.message ?: rootError.toString())
      put("operationType", operationType.value)
      put("path", path)
      put("authProvider", "supabase_only")
    }.toString()

    Log.e("FirestoreError", "Firestore Error: $payload")
    return payload
  }
}
