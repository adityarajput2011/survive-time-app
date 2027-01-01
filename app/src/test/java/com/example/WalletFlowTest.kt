package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PendingDepositDraft
import com.example.data.local.SessionStore
import com.example.data.model.TournamentEntry
import com.example.data.model.WalletLedgerEntry
import com.example.data.model.WalletRequest
import com.example.data.remote.SupabaseClient
import com.example.data.repository.AuthRepository
import com.example.data.repository.RepoResult
import com.example.data.repository.WalletRepository
import com.example.data.repository.WalletRules
import com.example.data.repository.WithdrawMethod
import com.example.ui.screens.WalletHistoryItem
import com.example.ui.screens.buildUnifiedWalletHistory
import com.example.ui.viewmodel.computeWalletBalanceBreakdown
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread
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

  @Test
  fun balanceBreakdown_excludesWithdrawalRefundFromTotalWonAndHandlesLegacyZeroBuckets() {
    val requests = listOf(
      WalletRequest(id = "d1", user_id = "u1", type = "deposit", amount = 100.0, status = "approved"),
      WalletRequest(id = "w1", user_id = "u1", type = "withdrawal", amount = 50.0, status = "rejected", escrow_deducted = true),
    )
    val entries = listOf(
      TournamentEntry(id = "e1", tournament_id = "t1", user_id = "u1", payout = 50.0),
    )
    val ledger = listOf(
      WalletLedgerEntry(
        id = "l_ref",
        user_id = "u1",
        direction = "credit",
        type = "refund",
        bucket = "winnings",
        amount = 50.0,
        title = "Withdrawal Rejected Refund",
        status = "REFUNDED",
        request_id = "w1",
      ),
      WalletLedgerEntry(
        id = "l_adm",
        user_id = "u1",
        direction = "credit",
        type = "credit",
        bucket = "winnings",
        amount = 25.0,
        title = "Admin Winnings Credit",
      ),
    )

    val breakdown = computeWalletBalanceBreakdown(
      totalBalance = 150.0,
      requests = requests,
      userEntries = entries,
      profileDepositBalance = 0.0,
      profileWinningBalance = 0.0,
      ledgerEntries = ledger,
    )
    // Match payout (50) + admin winnings credit (25); refund (50) must NOT inflate totalWon
    assertEquals(75.0, breakdown.totalWon, 0.001)
    assertEquals(75.0, breakdown.winningBalance, 0.001)
    assertEquals(75.0, breakdown.depositBalance, 0.001)
  }

  @Test
  fun buildUnifiedWalletHistory_keepsRefundAndSuppressesDuplicateWithdrawHoldEcho() {
    val req = WalletRequest(
      id = "w_escrow_1",
      user_id = "u1",
      type = "withdrawal",
      amount = 50.0,
      status = "rejected",
      escrow_deducted = true,
      created_at = "2026-12-31T10:00:00Z",
    )
    val holdEcho = WalletLedgerEntry(
      id = "l_hold",
      user_id = "u1",
      direction = "debit",
      type = "withdrawal",
      bucket = "winnings",
      amount = 50.0,
      title = "Withdrawal Request Held",
      status = "HELD",
      request_id = "w_escrow_1",
      created_at = "2026-12-31T10:00:01Z",
    )
    val refundRow = WalletLedgerEntry(
      id = "l_refund",
      user_id = "u1",
      direction = "credit",
      type = "refund",
      bucket = "winnings",
      amount = 50.0,
      title = "Withdrawal Rejected Refund",
      status = "REFUNDED",
      request_id = "w_escrow_1",
      created_at = "2026-12-31T10:05:00Z",
    )

    val history = buildUnifiedWalletHistory(
      requests = listOf(req),
      ledgerEntries = listOf(holdEcho, refundRow),
    )

    assertEquals(2, history.size)
    assertTrue(history.any { it is WalletHistoryItem.RequestItem && it.request.id == "w_escrow_1" })
    assertTrue(history.any { it is WalletHistoryItem.LedgerItem && it.ledger.id == "l_refund" })
    assertFalse(history.any { it is WalletHistoryItem.LedgerItem && it.ledger.id == "l_hold" })
  }

  @Test
  fun submitWithdrawalRequest_callsEscrowRpcForUpiAndRedeem_andNeverFallsBackOnError() = runTest {
    val recordedRequests = ConcurrentLinkedQueue<Pair<String, String>>()
    val responses = ConcurrentLinkedQueue<Pair<Int, String>>()
    val serverSocket = ServerSocket(0)
    var running = true
    thread(isDaemon = true) {
      while (running && !serverSocket.isClosed) {
        val socket: Socket = try {
          serverSocket.accept()
        } catch (_: Exception) {
          break
        }
        socket.use { client ->
          val reader = BufferedReader(InputStreamReader(client.getInputStream()))
          val requestLine = reader.readLine() ?: return@use
          val parts = requestLine.split(" ")
          val path = parts.getOrElse(1) { "" }
          val method = parts.getOrElse(0) { "" }
          var contentLength = 0
          while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            val idx = line.indexOf(':')
            if (idx > 0 && line.substring(0, idx).trim().equals("content-length", ignoreCase = true)) {
              contentLength = line.substring(idx + 1).trim().toIntOrNull() ?: 0
            }
          }
          val body = if (contentLength > 0) {
            val buf = CharArray(contentLength)
            var read = 0
            while (read < contentLength) {
              val n = reader.read(buf, read, contentLength - read)
              if (n == -1) break
              read += n
            }
            String(buf, 0, read)
          } else {
            ""
          }
          recordedRequests.add("$method $path" to body)
          val (status, respBody) = responses.poll() ?: (200 to "{}")
          val bytes = respBody.toByteArray(Charsets.UTF_8)
          val out = client.getOutputStream()
          val header = "HTTP/1.1 $status OK\r\n" +
            "Content-Type: application/json\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
          out.write(header.toByteArray(Charsets.UTF_8))
          out.write(bytes)
          out.flush()
        }
      }
    }

    try {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val store = SessionStore(context)
      store.saveSession(
        accessToken = "tok_withdraw",
        refreshToken = "ref_withdraw",
        expiresAtEpochSec = 9999999999L,
        userId = "00000000-0000-0000-0000-000000000001",
        userEmail = "player@gmail.com",
      )
      val client = SupabaseClient(store, baseUrl = "http://127.0.0.1:${serverSocket.localPort}/")
      val authRepo = AuthRepository(client, store)
      val walletRepo = WalletRepository(client, authRepo)

      // 1. UPI success
      responses.add(
        200 to """{"id":"w_upi","user_id":"00000000-0000-0000-0000-000000000001","type":"withdrawal","amount":100.0,"upi_id":"player@upi","status":"pending","escrow_deducted":true,"idempotency_key":"key_upi"}"""
      )
      val upiResult = walletRepo.submitWithdrawalRequest(
        userId = "00000000-0000-0000-0000-000000000001",
        amount = 100.0,
        destination = "player@upi",
        method = WithdrawMethod.UPI,
        idempotencyKey = "key_upi",
      )
      assertTrue(upiResult is RepoResult.Success)
      val upiReq = recordedRequests.poll()
      assertEquals("POST /rest/v1/rpc/request_withdrawal_escrow", upiReq?.first)
      assertTrue(upiReq?.second?.contains("\"p_destination\":\"player@upi\"") == true)
      assertTrue(upiReq?.second?.contains("\"p_idempotency_key\":\"key_upi\"") == true)

      // 2. Redeem Code success
      responses.add(
        200 to """{"id":"w_redeem","user_id":"00000000-0000-0000-0000-000000000001","type":"withdrawal","amount":150.0,"upi_id":"REDEEM:player@gmail.com","status":"pending","escrow_deducted":true,"idempotency_key":"key_redeem"}"""
      )
      val redeemResult = walletRepo.submitWithdrawalRequest(
        userId = "00000000-0000-0000-0000-000000000001",
        amount = 150.0,
        destination = "player@gmail.com",
        method = WithdrawMethod.REDEEM,
        idempotencyKey = "key_redeem",
      )
      assertTrue(redeemResult is RepoResult.Success)
      val redeemReq = recordedRequests.poll()
      assertEquals("POST /rest/v1/rpc/request_withdrawal_escrow", redeemReq?.first)
      assertTrue(redeemReq?.second?.contains("\"p_destination\":\"REDEEM:player@gmail.com\"") == true)
      assertTrue(redeemReq?.second?.contains("\"p_idempotency_key\":\"key_redeem\"") == true)

      // 3. Missing RPC (404 / PGRST202) -> visible error, ZERO fallback insert to wallet_requests
      responses.add(
        404 to """{"code":"PGRST202","message":"Could not find the function public.request_withdrawal_escrow"}"""
      )
      val missingResult = walletRepo.submitWithdrawalRequest(
        userId = "00000000-0000-0000-0000-000000000001",
        amount = 50.0,
        destination = "player@upi",
        method = WithdrawMethod.UPI,
      )
      assertTrue(missingResult is RepoResult.Error)
      assertTrue((missingResult as RepoResult.Error).message.contains("request_withdrawal_escrow"))
      assertEquals(1, recordedRequests.size)
      assertEquals("POST /rest/v1/rpc/request_withdrawal_escrow", recordedRequests.poll()?.first)

      // 4. Insufficient winnings (400) -> visible error, ZERO fallback insert to wallet_requests
      responses.add(
        400 to """{"code":"P0001","message":"Insufficient winnings balance (available: ₹20.00, requested: ₹50.00)."}"""
      )
      val lowBalanceResult = walletRepo.submitWithdrawalRequest(
        userId = "00000000-0000-0000-0000-000000000001",
        amount = 50.0,
        destination = "player@gmail.com",
        method = WithdrawMethod.REDEEM,
      )
      assertTrue(lowBalanceResult is RepoResult.Error)
      assertTrue((lowBalanceResult as RepoResult.Error).message.contains("Insufficient winnings balance"))
      assertEquals(1, recordedRequests.size)
      assertEquals("POST /rest/v1/rpc/request_withdrawal_escrow", recordedRequests.poll()?.first)
    } finally {
      running = false
      runCatching { serverSocket.close() }
    }
  }
}
