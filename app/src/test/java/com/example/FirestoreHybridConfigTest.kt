package com.example

import com.example.data.model.AdminGateConfig
import com.example.data.model.AppConfig
import com.example.data.model.DEFAULT_FALLBACK_UPI
import com.example.data.model.SecurityConfig
import com.example.data.model.SupportLinksConfig
import com.example.data.model.WalletLimitsConfig
import com.example.data.model.sanitizeExternalUrl
import com.example.data.repository.WalletRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreHybridConfigTest {

  @Test
  fun appConfig_nullOrMissingDoc_fallsBackToDefaultUpiAndLimits() {
    val config = AppConfig.combine(
      security = SecurityConfig.fromFirestoreMap(null),
      limits = WalletLimitsConfig.fromFirestoreMap(null),
      support = SupportLinksConfig.fromFirestoreMap(null),
    )
    assertEquals(DEFAULT_FALLBACK_UPI, config.effectiveUpiId)
    assertEquals("adityakumar28yt-2@okicici", config.effectiveUpiId)
    assertEquals("adityakumar28yt-2@okicici", config.liveWalletUpiDisplay)
    assertTrue(config.isUsingFallbackUpi)
    assertEquals(10, config.minDeposit)
    assertEquals(500, config.maxDeposit)
    assertEquals(50, config.minWithdraw)
    assertEquals(300, config.maxWithdraw)
    assertTrue(config.activeQrSlots.isEmpty())
  }

  @Test
  fun securityConfig_parsesMultiQrSlots_yesNoStrings_booleans_andCapsAtThree() {
    val raw = mapOf<String, Any>(
      "defaultFallbackUpi" to "  invalid  ",
      "multiQrSlots" to listOf(
        mapOf(
          "label" to "QR Slot 1",
          "upiId" to "merchant1@okicici",
          "qrImageUrl" to "https://cdn.example.com/qr1.png",
          "isActive" to "YES",
        ),
        mapOf(
          "label" to "Disabled Slot",
          "upiId" to "off@okicici",
          "qrImageUrl" to "https://cdn.example.com/qr2.png",
          "isActive" to "NO",
        ),
        mapOf(
          "label" to "Fallback UPI Active Slot",
          "qrImageUrl" to "ftp://bad-url.example/qr.png",
          "isActive" to true,
        ),
        mapOf(
          "label" to "Fourth Ignored Slot",
          "upiId" to "fourth@okicici",
          "isActive" to true,
        ),
      ),
    )

    val security = SecurityConfig.fromFirestoreMap(raw)
    assertEquals(DEFAULT_FALLBACK_UPI, security.effectiveFallbackUpi)
    assertEquals(3, security.multiQrSlots.size)

    val combined = AppConfig.combine(security = security)
    assertFalse(combined.isUsingFallbackUpi)
    assertEquals("merchant1@okicici", combined.liveWalletUpiDisplay)
    assertEquals(2, combined.activeQrSlots.size)
    assertEquals("QR Slot 1", combined.activeQrSlots[0].label)
    assertEquals("https://cdn.example.com/qr1.png", combined.activeQrSlots[0].imageUrl)
    assertEquals(DEFAULT_FALLBACK_UPI, combined.activeQrSlots[1].upiId)
    assertEquals("", combined.activeQrSlots[1].imageUrl)
  }

  @Test
  fun walletLimitsAndSupportLinks_parseCamelCaseAndClampSafely() {
    val limits = WalletLimitsConfig.fromFirestoreMap(
      mapOf(
        "minDeposit" to 25L,
        "maxDeposit" to 10L, // inverted -> clamped to minDeposit
        "minWithdrawal" to 100L,
        "maxWithdrawal" to 750L,
      )
    )
    assertEquals(25, limits.minDeposit)
    assertEquals(25, limits.maxDeposit)
    assertEquals(100, limits.minWithdrawal)
    assertEquals(750, limits.maxWithdrawal)

    val support = SupportLinksConfig.fromFirestoreMap(
      mapOf(
        "email" to "help@survivetime.app",
        "instagram" to "https://instagram.com/survivetime",
        "telegram" to "javascript:alert(1)",
        "whatsapp" to "https://wa.me/916203098554",
        "youtube" to "https://youtube.com/@survivetime",
        "tagline" to "Custom Esports Arenas Daily",
        "appShareLink" to "https://survivetime.app/invite",
      )
    )
    assertEquals("help@survivetime.app", support.email)
    assertEquals("https://instagram.com/survivetime", support.instagram)
    assertEquals("https://wa.me/916203098554", support.whatsapp)
    assertEquals("https://t.me/survivetimeofficial", support.telegram)
    assertEquals("https://youtube.com/@survivetime", support.youtube)
    assertEquals("Custom Esports Arenas Daily", support.tagline)
    assertEquals("https://survivetime.app/invite", support.appShareLink)
  }

  @Test
  fun sanitizeExternalUrl_acceptsOnlyHttpAndHttps() {
    assertEquals("https://instagram.com/survivetime", sanitizeExternalUrl("  https://instagram.com/survivetime  "))
    assertEquals("http://example.com", sanitizeExternalUrl("http://example.com"))
    assertEquals("", sanitizeExternalUrl("javascript:alert(1)"))
    assertEquals("", sanitizeExternalUrl("file:///etc/passwd"))
    assertEquals("", sanitizeExternalUrl(null))
  }

  @Test
  fun adminGateConfig_verifies4to8DigitSaltedSha256PinAndRejectsShortOrLong() {
    val salt = "survive_time_salt_v1"
    val testPin4 = "2468"
    val hash4 = AdminGateConfig.sha256Hex(salt + testPin4)

    val gate = AdminGateConfig.fromFirestoreMap(
      mapOf(
        "authorizedPhone" to "+91 6203098554",
        "pinSha256" to hash4.uppercase(),
        "pinSalt" to salt,
        "enabled" to true,
        "maxAttempts" to 4L,
      )
    )

    assertNotNull(gate)
    assertEquals("6203098554", gate!!.normalizedAuthorizedPhone)
    assertTrue(gate.hasPinHash)
    assertEquals(4, gate.maxAttempts)
    assertTrue(gate.verifyPin(testPin4))
    assertTrue(gate.verifyPin("  $testPin4  "))
    assertFalse(gate.verifyPin("0000"))
    assertFalse(gate.verifyPin("123")) // too short (<4)
    assertFalse(gate.verifyPin("123456789")) // too long (>8)
    assertFalse(gate.verifyPin("abcd")) // non-digits
    assertNull(AdminGateConfig.fromFirestoreMap(null))
  }

  @Test
  fun walletRules_respectCustomRemoteLimits() {
    assertTrue(WalletRules.isValidDepositAmount(200.0, minInr = 25, maxInr = 1000))
    assertFalse(WalletRules.isValidDepositAmount(10.0, minInr = 25, maxInr = 1000))
    assertTrue(WalletRules.isValidWithdrawAmount(400.0, minInr = 100, maxInr = 500))
    assertFalse(WalletRules.isValidWithdrawAmount(50.0, minInr = 100, maxInr = 500))
  }
}
