package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PendingDepositDraft
import com.example.data.local.SessionStore
import com.example.data.model.TournamentEntry
import com.example.data.model.WalletRequest
import com.example.data.repository.WalletRules
import com.example.data.repository.WithdrawMethod
import com.example.ui.viewmodel.computeWalletBalanceBreakdown
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WalletFlowTest {

  @Test
  fun depositRules_validateAmountRangeAndLast4Digits() {
    assertFalse(WalletRules.isValidDepositAmount(9.0))
    assertTrue(WalletRules.isValidDepositAmount(10.0))
    assertTrue(WalletRules.isValidDepositAmount(250.0))
    assertTrue(WalletRules.isValidDepositAmount(500.0))
    assertFalse(WalletRules.isValidDepositAmount(501.0))

    assertFalse(WalletRules.isValidDepositRef("123"))
    assertFalse(WalletRules.isValidDepositRef("12a4"))
    assertTrue(WalletRules.isValidDepositRef("4821"))
    assertTrue(WalletRules.isValidDepositRef("UTR123456789"))
    assertEquals("TXN Last 4: 4821", WalletRules.formatDepositRefLabel("4821"))
    assertEquals("UTR: UTR123456789", WalletRules.formatDepositRefLabel("UTR123456789"))
  }

  @Test
  fun withdrawRules_validateRangeUpiAndRedeemEmail() {
    assertFalse(WalletRules.isValidWithdrawAmount(49.0))
    assertTrue(WalletRules.isValidWithdrawAmount(50.0))
    assertTrue(WalletRules.isValidWithdrawAmount(150.0))
    assertTrue(WalletRules.isValidWithdrawAmount(300.0))
    assertFalse(WalletRules.isValidWithdrawAmount(301.0))

    assertTrue(WalletRules.isValidUpiId("player@upi"))
    assertFalse(WalletRules.isValidUpiId("playerupi"))

    assertTrue(WalletRules.isValidEmail("player@gmail.com"))
    assertFalse(WalletRules.isValidEmail("not-an-email"))

    val encoded = WalletRules.encodeWithdrawDestination(WithdrawMethod.REDEEM, "player@gmail.com")
    assertTrue(WalletRules.isRedeemRequest(encoded))
    assertEquals("Redeem Email: player@gmail.com", WalletRules.formatWithdrawDestinationLabel(encoded))
    assertEquals("UPI: player@upi", WalletRules.formatWithdrawDestinationLabel("player@upi"))
  }

  @Test
  fun balanceBreakdown_splitsDepositAndWinningProperly() {
    val requests = listOf(
      WalletRequest(id = "r1", user_id = "u1", type = "deposit", amount = 100.0, status = "approved"),
      WalletRequest(id = "r2", user_id = "u1", type = "withdrawal", amount = 50.0, status = "pending"),
    )
    val entries = listOf(
      TournamentEntry(id = "e1", tournament_id = "t1", user_id = "u1", payout = 120.0),
      TournamentEntry(id = "e2", tournament_id = "t2", user_id = "u1", payout = 30.0),
    )

    val breakdown = computeWalletBalanceBreakdown(
      totalBalance = 200.0,
      requests = requests,
      userEntries = entries,
    )
    assertEquals(200.0, breakdown.totalBalance, 0.001)
    assertEquals(150.0, breakdown.totalWon, 0.001)
    assertEquals(2, breakdown.playedMatches)
    assertEquals(100.0, breakdown.winningBalance, 0.001)
    assertEquals(100.0, breakdown.depositBalance, 0.001)
  }

  @Test
  fun sessionStore_persistsAndClearsPendingDepositDraft() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = SessionStore(context)
    val userId = "test-wallet-user-1"

    val draft = PendingDepositDraft(amount = 100, last4Digits = "4821", expiresAtEpochMs = 999999L)
    store.savePendingDepositDraft(userId, draft)

    val restored = store.getPendingDepositDraft(userId)
    assertNotNull(restored)
    assertEquals(100, restored?.amount)
    assertEquals("4821", restored?.last4Digits)
    assertEquals(999999L, restored?.expiresAtEpochMs)

    store.clearPendingDepositDraft(userId)
    assertNull(store.getPendingDepositDraft(userId))
  }
}
