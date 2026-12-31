package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties
import java.security.MessageDigest

const val DEFAULT_FALLBACK_UPI = "adityakumar28yt-2@okicici"
const val DEFAULT_TAGLINE = "Free Fire Multi-Mode Esports & Custom Tournaments"
const val DEFAULT_SUPPORT_EMAIL = "support@survivetime.app"
const val DEFAULT_SUPPORT_TELEGRAM = "https://t.me/survivetimeofficial"
const val DEFAULT_SUPPORT_YOUTUBE = "https://www.youtube.com/@survivetime"
const val ADMIN_AUTHORIZED_PHONE_10 = "6203098554"

fun sanitizeExternalUrl(raw: String?): String {
  val clean = raw?.trim().orEmpty()
  if (clean.isEmpty()) return ""
  return if (clean.startsWith("https://", ignoreCase = true) || clean.startsWith("http://", ignoreCase = true)) {
    clean
  } else {
    ""
  }
}

private fun parseActiveFlag(raw: Any?): Boolean {
  return when (raw) {
    is Boolean -> raw
    is String -> when (raw.trim().uppercase()) {
      "YES", "TRUE", "1", "ACTIVE", "ON" -> true
      "NO", "FALSE", "0", "INACTIVE", "OFF" -> false
      else -> false
    }
    is Number -> raw.toInt() != 0
    else -> false
  }
}

@Keep
@IgnoreExtraProperties
data class QrSlot(
  val label: String = "",
  val upiId: String = "",
  val imageUrl: String = "",
  val isActive: Boolean = false,
) {
  companion object {
    fun fromMap(raw: Map<*, *>): QrSlot? {
      val label = (raw["label"] as? String)?.trim().orEmpty()
      val upi = ((raw["upiId"] ?: raw["upi_id"]) as? String)?.trim().orEmpty()
      val image = sanitizeExternalUrl(
        (raw["qrImageUrl"] ?: raw["qr_image_url"] ?: raw["imageUrl"] ?: raw["image_url"]) as? String
      )
      val activeRaw = raw["isActive"] ?: raw["is_active"] ?: raw["enabled"]
      val isActive = if (activeRaw == null) false else parseActiveFlag(activeRaw)
      if (label.isEmpty() && upi.isEmpty() && image.isEmpty()) return null
      return QrSlot(
        label = label.ifEmpty { "UPI QR" },
        upiId = upi.ifEmpty { DEFAULT_FALLBACK_UPI },
        imageUrl = image,
        isActive = isActive,
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class SecurityConfig(
  val multiQrSlots: List<QrSlot> = emptyList(),
  val defaultFallbackUpi: String = DEFAULT_FALLBACK_UPI,
  val isFromRemote: Boolean = false,
) {
  val effectiveFallbackUpi: String
    get() = defaultFallbackUpi.trim().takeIf { it.contains("@") && it.length >= 5 } ?: DEFAULT_FALLBACK_UPI

  val activeQrSlot: QrSlot?
    get() = multiQrSlots.firstOrNull { it.isActive }

  companion object {
    val DEFAULT = SecurityConfig()

    fun fromFirestoreMap(data: Map<String, Any>?): SecurityConfig {
      if (data == null) return DEFAULT
      val rawFallback = (data["defaultFallbackUpi"] ?: data["default_fallback_upi"] ?: data["fallback_upi"] ?: data["fallbackUpi"]) as? String
      val fallbackUpi = rawFallback?.trim()?.takeIf { it.contains("@") && it.length >= 5 }
        ?: DEFAULT_FALLBACK_UPI

      val rawSlots = (data["multiQrSlots"] ?: data["multi_qr_slots"] ?: data["qrSlots"] ?: data["qr_slots"]) as? List<*>
      val parsedSlots = rawSlots
        ?.mapNotNull { item -> (item as? Map<*, *>)?.let(QrSlot::fromMap) }
        ?.take(3)
        ?: emptyList()

      return SecurityConfig(
        multiQrSlots = parsedSlots,
        defaultFallbackUpi = fallbackUpi,
        isFromRemote = true,
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class WalletLimitsConfig(
  val minDeposit: Int = 10,
  val maxDeposit: Int = 500,
  val minWithdrawal: Int = 50,
  val maxWithdrawal: Int = 300,
  val isFromRemote: Boolean = false,
) {
  companion object {
    val DEFAULT = WalletLimitsConfig()

    fun fromFirestoreMap(data: Map<String, Any>?): WalletLimitsConfig {
      if (data == null) return DEFAULT
      val minDepRaw = ((data["minDeposit"] ?: data["min_deposit"]) as? Number)?.toInt() ?: 10
      val maxDepRaw = ((data["maxDeposit"] ?: data["max_deposit"]) as? Number)?.toInt() ?: 500
      val minDeposit = minDepRaw.coerceIn(1, 50_000)
      val maxDeposit = maxDepRaw.coerceIn(minDeposit, 100_000)

      val minWdrRaw = ((data["minWithdrawal"] ?: data["min_withdrawal"] ?: data["minWithdraw"] ?: data["min_withdraw"]) as? Number)?.toInt() ?: 50
      val maxWdrRaw = ((data["maxWithdrawal"] ?: data["max_withdrawal"] ?: data["maxWithdraw"] ?: data["max_withdraw"]) as? Number)?.toInt() ?: 300
      val minWithdrawal = minWdrRaw.coerceIn(1, 50_000)
      val maxWithdrawal = maxWdrRaw.coerceIn(minWithdrawal, 100_000)

      return WalletLimitsConfig(
        minDeposit = minDeposit,
        maxDeposit = maxDeposit,
        minWithdrawal = minWithdrawal,
        maxWithdrawal = maxWithdrawal,
        isFromRemote = true,
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class SupportLinksConfig(
  val email: String = DEFAULT_SUPPORT_EMAIL,
  val telegram: String = DEFAULT_SUPPORT_TELEGRAM,
  val whatsapp: String = "",
  val youtube: String = DEFAULT_SUPPORT_YOUTUBE,
  val instagram: String = "",
  val tagline: String = DEFAULT_TAGLINE,
  val appShareLink: String = "",
  val isFromRemote: Boolean = false,
) {
  companion object {
    val DEFAULT = SupportLinksConfig()

    fun fromFirestoreMap(data: Map<String, Any>?): SupportLinksConfig {
      if (data == null) return DEFAULT
      val nested = (data["support_links"] ?: data["supportLinks"]) as? Map<*, *>
      val emailRaw = (data["email"] ?: data["supportEmail"] ?: data["support_email"] ?: nested?.get("email")) as? String
      val telegramRaw = (data["telegram"] ?: data["supportTelegram"] ?: data["support_telegram"] ?: nested?.get("telegram")) as? String
      val whatsappRaw = (data["whatsapp"] ?: data["supportWhatsapp"] ?: data["support_whatsapp"] ?: nested?.get("whatsapp")) as? String
      val youtubeRaw = (data["youtube"] ?: data["supportYoutube"] ?: data["support_youtube"] ?: nested?.get("youtube")) as? String
      val instagramRaw = (data["instagram"] ?: data["supportInstagram"] ?: data["support_instagram"] ?: nested?.get("instagram")) as? String
      val taglineRaw = (data["tagline"] as? String)?.trim()
      val shareRaw = (data["appShareLink"] ?: data["app_share_link"] ?: data["shareLink"] ?: data["share_link"]) as? String

      return SupportLinksConfig(
        email = emailRaw?.trim()?.takeIf { it.contains("@") } ?: DEFAULT_SUPPORT_EMAIL,
        telegram = sanitizeExternalUrl(telegramRaw).ifEmpty { DEFAULT_SUPPORT_TELEGRAM },
        whatsapp = sanitizeExternalUrl(whatsappRaw),
        youtube = sanitizeExternalUrl(youtubeRaw).ifEmpty { DEFAULT_SUPPORT_YOUTUBE },
        instagram = sanitizeExternalUrl(instagramRaw),
        tagline = taglineRaw?.takeIf { it.isNotEmpty() } ?: DEFAULT_TAGLINE,
        appShareLink = sanitizeExternalUrl(shareRaw),
        isFromRemote = true,
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class FirestoreTelemetrySnapshot(
  val reads: Long = 0L,
  val readCalls: Long = 0L,
  val writes: Long = 0L,
  val cacheHits: Long = 0L,
  val offPeakOverrideEnabled: Boolean = false,
  val lastUpdatedLabel: String = "",
)

/**
 * Combined immutable live view of the 3 Firestore `app_config` documents:
 * - `app_config/security`
 * - `app_config/wallet_limits`
 * - `app_config/support_links`
 */
@Keep
@IgnoreExtraProperties
data class AppConfig(
  val qrSlots: List<QrSlot> = emptyList(),
  val fallbackUpi: String = DEFAULT_FALLBACK_UPI,
  val minDeposit: Int = 10,
  val maxDeposit: Int = 500,
  val minWithdraw: Int = 50,
  val maxWithdraw: Int = 300,
  val supportEmail: String = DEFAULT_SUPPORT_EMAIL,
  val supportTelegram: String = DEFAULT_SUPPORT_TELEGRAM,
  val supportWhatsapp: String = "",
  val supportYoutube: String = DEFAULT_SUPPORT_YOUTUBE,
  val supportInstagram: String = "",
  val tagline: String = DEFAULT_TAGLINE,
  val shareLink: String = "",
  val isFromRemote: Boolean = false,
) {
  val effectiveUpiId: String
    get() = fallbackUpi.trim().takeIf { it.contains("@") && it.length >= 5 } ?: DEFAULT_FALLBACK_UPI

  /** Only slots explicitly marked YES / isActive = true (max 3 slots). */
  val activeQrSlots: List<QrSlot>
    get() = qrSlots.filter { it.isActive }.take(3)

  val liveWalletUpiDisplay: String
    get() = activeQrSlots.firstOrNull()?.upiId?.takeIf { it.contains("@") && it.length >= 5 }
      ?: effectiveUpiId

  val isUsingFallbackUpi: Boolean
    get() = activeQrSlots.isEmpty()

  companion object {
    val DEFAULT = AppConfig()

    fun combine(
      security: SecurityConfig = SecurityConfig.DEFAULT,
      limits: WalletLimitsConfig = WalletLimitsConfig.DEFAULT,
      support: SupportLinksConfig = SupportLinksConfig.DEFAULT,
    ): AppConfig {
      return AppConfig(
        qrSlots = security.multiQrSlots,
        fallbackUpi = security.effectiveFallbackUpi,
        minDeposit = limits.minDeposit,
        maxDeposit = limits.maxDeposit,
        minWithdraw = limits.minWithdrawal,
        maxWithdraw = limits.maxWithdrawal,
        supportEmail = support.email,
        supportTelegram = support.telegram,
        supportWhatsapp = support.whatsapp,
        supportYoutube = support.youtube,
        supportInstagram = support.instagram,
        tagline = support.tagline,
        shareLink = support.appShareLink,
        isFromRemote = security.isFromRemote || limits.isFromRemote || support.isFromRemote,
      )
    }

    /** Backwards-compatible parser for legacy/unit test combined map payloads. */
    fun fromFirestoreMap(data: Map<String, Any>?): AppConfig {
      if (data == null) return DEFAULT
      val security = SecurityConfig.fromFirestoreMap(data)
      val limits = WalletLimitsConfig.fromFirestoreMap(data)
      val support = SupportLinksConfig.fromFirestoreMap(data)
      return combine(security, limits, support)
    }
  }
}

@Keep
@IgnoreExtraProperties
data class AdminGateConfig(
  val authorizedPhone: String = ADMIN_AUTHORIZED_PHONE_10,
  val pinSha256: String = "",
  val pinSalt: String = "",
  val enabled: Boolean = true,
  val maxAttempts: Int = 5,
) {
  val normalizedAuthorizedPhone: String
    get() {
      val digits = authorizedPhone.filter(Char::isDigit)
      return when {
        digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
        digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
        digits.length > 10 -> digits.takeLast(10)
        else -> digits
      }
    }

  val hasPinHash: Boolean
    get() = pinSha256.length == 64 && pinSha256.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }

  fun isValidPinLength(rawPin: String): Boolean {
    val clean = rawPin.trim()
    return clean.length in 4..8 && clean.all(Char::isDigit)
  }

  /** Constant-time SHA-256 comparison; never stores or compares plaintext PINs. */
  fun verifyPin(rawPin: String): Boolean {
    val clean = rawPin.trim()
    if (!hasPinHash || !isValidPinLength(clean)) return false
    val candidateHex = sha256Hex(pinSalt + clean)
    val expectedBytes = pinSha256.lowercase().toByteArray(Charsets.UTF_8)
    val candidateBytes = candidateHex.lowercase().toByteArray(Charsets.UTF_8)
    return MessageDigest.isEqual(expectedBytes, candidateBytes)
  }

  companion object {
    fun sha256Hex(value: String): String {
      val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
      return digest.joinToString("") { "%02x".format(it) }
    }

    fun fromFirestoreMap(data: Map<String, Any>?): AdminGateConfig? {
      if (data == null) return null
      val phone = ((data["authorizedPhone"] ?: data["authorized_phone"]) as? String)?.trim().orEmpty()
      val pinSha256 = ((data["pinSha256"] ?: data["pin_sha256"]) as? String)?.trim()?.lowercase().orEmpty()
      val pinSalt = ((data["pinSalt"] ?: data["pin_salt"]) as? String).orEmpty()
      val enabled = (data["enabled"] as? Boolean) ?: true
      val maxAttempts = ((data["maxAttempts"] ?: data["max_attempts"]) as? Number)?.toInt()?.coerceIn(1, 10) ?: 5
      return AdminGateConfig(
        authorizedPhone = phone.ifEmpty { ADMIN_AUTHORIZED_PHONE_10 },
        pinSha256 = pinSha256,
        pinSalt = pinSalt,
        enabled = enabled,
        maxAttempts = maxAttempts,
      )
    }
  }
}
