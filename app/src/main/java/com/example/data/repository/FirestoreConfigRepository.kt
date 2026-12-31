package com.example.data.repository

import android.content.Context
import com.example.data.model.AdminGateConfig
import com.example.data.model.AppConfig
import com.example.data.model.FirestoreTelemetrySnapshot
import com.example.data.model.SecurityConfig
import com.example.data.model.SupportLinksConfig
import com.example.data.model.WalletLimitsConfig
import com.example.data.remote.FirestoreConfigProvider
import com.example.data.remote.FirestoreOperationType
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Hybrid Firestore repository strictly limited to:
 * - `app_config/security` (multiQrSlots up to 3, defaultFallbackUpi "adityakumar28yt-2@okicici")
 * - `app_config/wallet_limits` (minDeposit, maxDeposit, minWithdrawal, maxWithdrawal)
 * - `app_config/support_links` (telegram, whatsapp, youtube, instagram, tagline, appShareLink)
 * - `admin_gate/config` (authorizedPhone "6203098554", pinSha256)
 * - Session Spark quota & retention telemetry (reads, readCalls, writes, cacheHits)
 *
 * Always falls back safely to "adityakumar28yt-2@okicici" and default limits/links when offline or missing.
 */
class FirestoreConfigRepository(
  private val firestore: FirebaseFirestore?,
) {
  constructor(context: Context) : this(
    firestore = FirestoreConfigProvider.getNamedFirestoreOrNull(context.applicationContext)
  )

  private val _securityConfig = MutableStateFlow(SecurityConfig.DEFAULT)
  val securityConfig: StateFlow<SecurityConfig> = _securityConfig.asStateFlow()

  private val _walletLimits = MutableStateFlow(WalletLimitsConfig.DEFAULT)
  val walletLimits: StateFlow<WalletLimitsConfig> = _walletLimits.asStateFlow()

  private val _supportLinks = MutableStateFlow(SupportLinksConfig.DEFAULT)
  val supportLinks: StateFlow<SupportLinksConfig> = _supportLinks.asStateFlow()

  private val _appConfig = MutableStateFlow(AppConfig.DEFAULT)
  val appConfig: StateFlow<AppConfig> = _appConfig.asStateFlow()

  private val _telemetry = MutableStateFlow(FirestoreTelemetrySnapshot())
  val telemetry: StateFlow<FirestoreTelemetrySnapshot> = _telemetry.asStateFlow()

  private val listeners = mutableListOf<ListenerRegistration>()
  private var listenersStarted = false

  private fun recomputeCombinedConfig() {
    _appConfig.value = AppConfig.combine(
      security = _securityConfig.value,
      limits = _walletLimits.value,
      support = _supportLinks.value,
    )
  }

  private fun recordRead(isFromCache: Boolean) {
    val stamp = currentIstTimeLabel()
    _telemetry.update { t ->
      if (isFromCache) {
        t.copy(
          cacheHits = t.cacheHits + 1L,
          lastUpdatedLabel = stamp,
        )
      } else {
        t.copy(
          reads = t.reads + 1L,
          readCalls = t.readCalls + 1L,
          lastUpdatedLabel = stamp,
        )
      }
    }
  }

  fun startAppConfigListener() {
    if (listenersStarted) return
    val db = firestore ?: return
    listenersStarted = true

    // 1. app_config/security
    listeners += db
      .collection(FirestoreConfigProvider.APP_CONFIG_COLLECTION)
      .document(FirestoreConfigProvider.SECURITY_DOC_ID)
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          FirestoreConfigProvider.handleFirestoreError(
            exception = error,
            operationType = FirestoreOperationType.GET,
            path = FirestoreConfigProvider.SECURITY_PATH,
          )
          return@addSnapshotListener
        }
        recordRead(isFromCache = snapshot?.metadata?.isFromCache == true)
        _securityConfig.value = if (snapshot != null && snapshot.exists()) {
          SecurityConfig.fromFirestoreMap(snapshot.data)
        } else {
          SecurityConfig.DEFAULT
        }
        recomputeCombinedConfig()
      }

    // 2. app_config/wallet_limits
    listeners += db
      .collection(FirestoreConfigProvider.APP_CONFIG_COLLECTION)
      .document(FirestoreConfigProvider.WALLET_LIMITS_DOC_ID)
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          FirestoreConfigProvider.handleFirestoreError(
            exception = error,
            operationType = FirestoreOperationType.GET,
            path = FirestoreConfigProvider.WALLET_LIMITS_PATH,
          )
          return@addSnapshotListener
        }
        recordRead(isFromCache = snapshot?.metadata?.isFromCache == true)
        _walletLimits.value = if (snapshot != null && snapshot.exists()) {
          WalletLimitsConfig.fromFirestoreMap(snapshot.data)
        } else {
          WalletLimitsConfig.DEFAULT
        }
        recomputeCombinedConfig()
      }

    // 3. app_config/support_links
    listeners += db
      .collection(FirestoreConfigProvider.APP_CONFIG_COLLECTION)
      .document(FirestoreConfigProvider.SUPPORT_LINKS_DOC_ID)
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          FirestoreConfigProvider.handleFirestoreError(
            exception = error,
            operationType = FirestoreOperationType.GET,
            path = FirestoreConfigProvider.SUPPORT_LINKS_PATH,
          )
          return@addSnapshotListener
        }
        recordRead(isFromCache = snapshot?.metadata?.isFromCache == true)
        _supportLinks.value = if (snapshot != null && snapshot.exists()) {
          SupportLinksConfig.fromFirestoreMap(snapshot.data)
        } else {
          SupportLinksConfig.DEFAULT
        }
        recomputeCombinedConfig()
      }
  }

  fun stopAppConfigListener() {
    listeners.forEach { it.remove() }
    listeners.clear()
    listenersStarted = false
  }

  suspend fun refreshAppConfigs(): AppConfig {
    val db = firestore ?: return _appConfig.value
    try {
      val secSnap = awaitTask(
        db.collection(FirestoreConfigProvider.APP_CONFIG_COLLECTION)
          .document(FirestoreConfigProvider.SECURITY_DOC_ID)
          .get()
      )
      recordRead(secSnap.metadata.isFromCache)
      if (secSnap.exists()) {
        _securityConfig.value = SecurityConfig.fromFirestoreMap(secSnap.data)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreConfigProvider.handleFirestoreError(e, FirestoreOperationType.GET, FirestoreConfigProvider.SECURITY_PATH)
    }

    try {
      val limSnap = awaitTask(
        db.collection(FirestoreConfigProvider.APP_CONFIG_COLLECTION)
          .document(FirestoreConfigProvider.WALLET_LIMITS_DOC_ID)
          .get()
      )
      recordRead(limSnap.metadata.isFromCache)
      if (limSnap.exists()) {
        _walletLimits.value = WalletLimitsConfig.fromFirestoreMap(limSnap.data)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreConfigProvider.handleFirestoreError(e, FirestoreOperationType.GET, FirestoreConfigProvider.WALLET_LIMITS_PATH)
    }

    try {
      val supSnap = awaitTask(
        db.collection(FirestoreConfigProvider.APP_CONFIG_COLLECTION)
          .document(FirestoreConfigProvider.SUPPORT_LINKS_DOC_ID)
          .get()
      )
      recordRead(supSnap.metadata.isFromCache)
      if (supSnap.exists()) {
        _supportLinks.value = SupportLinksConfig.fromFirestoreMap(supSnap.data)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreConfigProvider.handleFirestoreError(e, FirestoreOperationType.GET, FirestoreConfigProvider.SUPPORT_LINKS_PATH)
    }

    recomputeCombinedConfig()
    return _appConfig.value
  }

  suspend fun fetchAdminGateConfig(): AdminGateConfig? {
    val db = firestore ?: return null
    return try {
      val snapshot = awaitTask(
        db.collection(FirestoreConfigProvider.ADMIN_GATE_COLLECTION)
          .document(FirestoreConfigProvider.ADMIN_GATE_DOC_ID)
          .get()
      )
      recordRead(snapshot.metadata.isFromCache)
      if (!snapshot.exists()) return null
      AdminGateConfig.fromFirestoreMap(snapshot.data)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreConfigProvider.handleFirestoreError(
        exception = e,
        operationType = FirestoreOperationType.GET,
        path = FirestoreConfigProvider.ADMIN_GATE_PATH,
      )
      null
    }
  }

  fun setOffPeakCleanupOverride(enabled: Boolean) {
    _telemetry.update { it.copy(offPeakOverrideEnabled = enabled) }
  }

  fun isOffPeakIstWindowNow(): Boolean {
    val cal = java.util.Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
    val minutesOfDay = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
    return minutesOfDay >= (13 * 60 + 30)
  }

  private fun currentIstTimeLabel(): String {
    val fmt = SimpleDateFormat("hh:mm a 'IST'", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("Asia/Kolkata")
    return fmt.format(Date())
  }

  private suspend fun <T> awaitTask(task: Task<T>): T = suspendCancellableCoroutine { cont ->
    task
      .addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
      }
      .addOnFailureListener { error ->
        if (cont.isActive) cont.resumeWithException(error)
      }
      .addOnCanceledListener {
        if (cont.isActive) cont.cancel()
      }
  }
}
