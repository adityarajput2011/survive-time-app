package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PendingDepositDraft
import com.example.data.local.SessionStore
import com.example.data.model.TournamentEntry
import com.example.data.model.WalletLedgerEntry
import com.example.data.model.WalletRequest
import com.example.data.remote.SupabaseClient
import com.example.data.repository.AdminStatsRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.RepoResult
import com.example.data.repository.WalletRepository
import com.example.data.repository.WalletRules
import com.example.data.repository.WithdrawMethod
import com.example.ui.screens.WalletHistoryFilter
import com.example.ui.screens.WalletHistoryItem
import com.example.ui.screens.buildUnifiedWalletHistory
import com.example.ui.screens.filterWalletHistory
import com.example.ui.screens.formatMatchRefundTitle
import com.example.ui.screens.isMatchRefundTransaction
import com.example.ui.screens.resolveJoinTransactionSubtitle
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
  fun buildUnifiedWalletHistory_showsSingleRejectedWithdrawalCard_andDeduplicatesOtherTransactions() {
    val req = WalletRequest(
      id = "w_escrow_1",
      user_id = "u1",
      type = "withdrawal",
      amount = 50.0,
      upi_id = "verylongplayerhandle.1234567890@okicici",
      status = "rejected",
      escrow_deducted = true,
      created_at = "2026-12-31T10:00:00Z",
    )
    val dupReq = req.copy()
    val holdEcho = WalletLedgerEntry(
      id = "l_hold",
      user_id = "u1",
      type = "withdrawal",
      amount = 50.0,
      status = "rejected",
      request_id = "w_escrow_1",
      created_at = "2026-12-31T10:00:01Z",
    )
    val txRefundRow = WalletLedgerEntry(
      id = "wt_refund",
      user_id = "u1",
      type = "refund",
      amount = 50.0,
      status = "completed",
      request_id = "w_escrow_1",
      created_at = "2026-12-31T10:05:00Z",
    )
    val legacyLedgerRefundRow = WalletLedgerEntry(
      id = "l_refund",
      user_id = "u1",
      direction = "credit",
      type = "refund",
      bucket = "winnings",
      amount = 50.0,
      title = "Withdrawal Rejected Refund",
      status = "REFUNDED",
      created_at = "2026-12-31T10:05:02Z",
    )
    val matchRefund = WalletLedgerEntry(
      id = "l_match_refund",
      user_id = "u1",
      type = "refund",
      amount = 20.0,
      title = "Match Refund : LONE WOLF",
      tournament_id = "t_99",
      status = "completed",
      created_at = "2026-12-31T10:06:00Z",
    )
    val adminAdjust = WalletLedgerEntry(
      id = "wt_admin_credit",
      user_id = "u1",
      type = "deposit",
      amount = 100.0,
      status = "completed",
      created_at = "2026-12-31T10:07:00Z",
    )
    val localJoin = WalletLedgerEntry(
      id = "local_join_123",
      user_id = "u1",
      type = "entry_fee",
      amount = 10.0,
      title = "Joined match : SURVIVAL",
      tournament_id = "t_50",
      created_at = "2026-12-31T10:08:00Z",
    )
    val serverJoin = WalletLedgerEntry(
      id = "wt_join_123",
      user_id = "u1",
      type = "entry_fee",
      amount = 10.0,
      title = "Joined match : SURVIVAL",
      tournament_id = "t_50",
      status = "completed",
      created_at = "2026-12-31T10:08:01Z",
    )

    val history = buildUnifiedWalletHistory(
      requests = listOf(req, dupReq),
      ledgerEntries = listOf(holdEcho, txRefundRow, legacyLedgerRefundRow, matchRefund, adminAdjust, localJoin, serverJoin),
    )

    // Expect: 1 withdrawal RequestItem (rejected) + 1 match refund + 1 admin manual deposit + 1 server join = 4 cards
    assertEquals(4, history.size)
    val withdrawalItems = history.filterIsInstance<WalletHistoryItem.RequestItem>()
    assertEquals(1, withdrawalItems.size)
    assertEquals("w_escrow_1", withdrawalItems.first().request.id)
    assertEquals("rejected", withdrawalItems.first().request.status)
    assertFalse(history.any { it is WalletHistoryItem.LedgerItem && it.ledger.id in setOf("l_hold", "wt_refund", "l_refund", "local_join_123") })
    assertTrue(history.any { it is WalletHistoryItem.LedgerItem && it.ledger.id == "l_match_refund" })
    assertTrue(history.any { it is WalletHistoryItem.LedgerItem && it.ledger.id == "wt_admin_credit" })
    assertTrue(history.any { it is WalletHistoryItem.LedgerItem && it.ledger.id == "wt_join_123" })
  }

  @Test
  fun filterWalletHistory_supportsStrictlyThreeTabsAllInOut_andRedeemCodeResolution() {
    assertEquals(listOf("ALL", "IN", "OUT"), WalletHistoryFilter.entries.map { it.label })

    val depositReq = WalletRequest(
      id = "d_1",
      user_id = "u1",
      type = "deposit",
      amount = 100.0,
      status = "approved",
      created_at = "2026-12-31T10:01:00Z",
    )
    val redeemReq = WalletRequest(
      id = "w_redeem_1",
      user_id = "u1",
      type = "withdrawal",
      amount = 50.0,
      upi_id = "REDEEM:adityakumar28yt@gmail.com",
      status = "approved",
      admin_note = "Redeem code delivered",
      redeem_code = "XTYA4FST7GS09",
      escrow_deducted = true,
      created_at = "2026-12-31T10:02:00Z",
    )
    val upiReq = WalletRequest(
      id = "w_upi_rejected",
      user_id = "u1",
      type = "withdrawal",
      amount = 50.0,
      upi_id = "player@upi",
      status = "rejected",
      escrow_deducted = true,
      created_at = "2026-12-31T10:03:00Z",
    )
    val prizeEntry = WalletLedgerEntry(
      id = "wt_prize_1",
      user_id = "u1",
      type = "prize",
      amount = 80.0,
      status = "completed",
      created_at = "2026-12-31T10:04:00Z",
    )
    val joinFee = WalletLedgerEntry(
      id = "wt_entry_1",
      user_id = "u1",
      type = "entry_fee",
      amount = 20.0,
      tournament_id = "t_10",
      status = "completed",
      created_at = "2026-12-31T10:05:00Z",
    )
    val adminDebit = WalletLedgerEntry(
      id = "wt_admin_debit_1",
      user_id = "u1",
      type = "withdrawal",
      amount = 15.0,
      status = "completed",
      created_at = "2026-12-31T10:06:00Z",
    )

    assertEquals("adityakumar28yt@gmail.com", WalletRules.extractRedeemEmail(redeemReq.upi_id))
    assertEquals("XTYA4FST7GS09", redeemReq.resolvedRedeemCode())

    val unified = buildUnifiedWalletHistory(
      requests = listOf(depositReq, redeemReq, upiReq),
      ledgerEntries = listOf(prizeEntry, joinFee, adminDebit),
    )
    val allItems = filterWalletHistory(unified, WalletHistoryFilter.ALL)
    val inItems = filterWalletHistory(unified, WalletHistoryFilter.IN)
    val outItems = filterWalletHistory(unified, WalletHistoryFilter.OUT)

    assertEquals(6, allItems.size)
    assertEquals(listOf("ledger_wt_prize_1", "req_d_1"), inItems.map { it.stableKey })
    assertEquals(
      listOf("ledger_wt_admin_debit_1", "ledger_wt_entry_1", "req_w_upi_rejected", "req_w_redeem_1"),
      outItems.map { it.stableKey },
    )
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

  @Test
  fun matchRefundHistory_formatsExactTitleAndScheduledTime_deduplicatesWalletCredit_andFiltersAllAndIn() {
    val matchRefundTx = WalletLedgerEntry(
      id = "wt_match_ref_1",
      user_id = "u1",
      type = "refund",
      amount = 10.0,
      status = "completed",
      utr_ref = "Match refund: LONE WOLF",
      created_at = "2027-01-01T14:30:00Z", // 1 Jan, 8:00 PM IST
    )
    val bareDepositEcho = WalletLedgerEntry(
      id = "wt_bare_echo_1",
      user_id = "u1",
      type = "deposit",
      amount = 10.0,
      status = "completed",
      utr_ref = null,
      created_at = "2027-01-01T04:05:00Z",
    )
    val realAdminCredit = WalletLedgerEntry(
      id = "wt_admin_dep_1",
      user_id = "u1",
      type = "deposit",
      amount = 50.0,
      status = "completed",
      utr_ref = "Admin Deposit Credit",
      created_at = "2027-01-01T03:00:00Z",
    )

    assertTrue(isMatchRefundTransaction(matchRefundTx))
    assertFalse(isMatchRefundTransaction(bareDepositEcho))
    assertEquals("Match refund: LONE WOLF", formatMatchRefundTitle(matchRefundTx))
    assertEquals(
      com.example.ui.components.formatIsoTimestamp("2027-01-01T14:30:00Z"),
      resolveJoinTransactionSubtitle(matchRefundTx),
    )

    val history = buildUnifiedWalletHistory(
      requests = emptyList(),
      ledgerEntries = listOf(matchRefundTx, bareDepositEcho, realAdminCredit),
    )

    // Bare Wallet Credit echo must NOT appear alongside Match refund: LONE WOLF; real Admin credit stays.
    assertEquals(2, history.size)
    assertFalse(history.any { it is WalletHistoryItem.LedgerItem && it.ledger.id == "wt_bare_echo_1" })
    assertTrue(history.any { it is WalletHistoryItem.LedgerItem && it.ledger.id == "wt_match_ref_1" })
    assertTrue(history.any { it is WalletHistoryItem.LedgerItem && it.ledger.id == "wt_admin_dep_1" })

    val allItems = filterWalletHistory(history, WalletHistoryFilter.ALL)
    val inItems = filterWalletHistory(history, WalletHistoryFilter.IN)
    val outItems = filterWalletHistory(history, WalletHistoryFilter.OUT)
    assertTrue(allItems.any { it.stableKey == "ledger_wt_match_ref_1" })
    assertTrue(inItems.any { it.stableKey == "ledger_wt_match_ref_1" })
    assertFalse(outItems.any { it.stableKey == "ledger_wt_match_ref_1" })
  }

  @Test
  fun deleteTournament_fallbackOmitsBucketAndDirection_usesMatchStartTime_andIsIdempotentPerPlayer() = runTest {
    val recordedRequests = ConcurrentLinkedQueue<Pair<String, String>>()
    val tournamentId = "11111111-1111-1111-1111-111111111111"
    val player1 = "22222222-2222-2222-2222-222222222222"
    val player2 = "33333333-3333-3333-3333-333333333333"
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
          val method = parts.getOrElse(0) { "" }
          val path = parts.getOrElse(1) { "" }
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

          val (status, respBody) = when {
            path.contains("/rest/v1/rpc/admin_delete_tournament_with_refund") ->
              404 to """{"code":"PGRST202","message":"Could not find the function public.admin_delete_tournament_with_refund"}"""
            method == "GET" && path.startsWith("/rest/v1/tournaments") ->
              200 to """[{"id":"$tournamentId","title":"Lone Wolf Clash","mode":"lone_wolf","entry_fee":10.0,"prize_pool":15.0,"max_slots":2,"status":"upcoming","starts_at":"2027-01-01T14:30:00Z"}]"""
            method == "GET" && path.startsWith("/rest/v1/tournament_participants") ->
              200 to """[{"id":"e1","tournament_id":"$tournamentId","user_id":"$player1","slot_number":1},{"id":"e2","tournament_id":"$tournamentId","user_id":"$player2","slot_number":2}]"""
            method == "GET" && path.startsWith("/rest/v1/wallet_transactions") && path.contains(player1) ->
              // Player 1 was already refunded in a prior partial attempt
              200 to """[{"id":"wt_prev","user_id":"$player1","tournament_id":"$tournamentId","type":"refund","status":"completed","amount":10,"utr_ref":"Match refund: LONE WOLF"}]"""
            method == "GET" && path.startsWith("/rest/v1/wallet_transactions") && path.contains(player2) ->
              200 to """[]"""
            method == "POST" && path.startsWith("/rest/v1/rpc/admin_adjust_player_wallet") ->
              200 to """{"id":"$player2","wallet_balance":110.0,"deposit_balance":110.0,"winning_balance":0.0}"""
            method == "POST" && path.startsWith("/rest/v1/wallet_transactions") ->
              201 to """[{"id":"wt_new","user_id":"$player2","tournament_id":"$tournamentId","type":"refund","status":"completed","amount":10,"utr_ref":"Match refund: LONE WOLF","created_at":"2027-01-01T14:30:00Z"}]"""
            method == "DELETE" && path.startsWith("/rest/v1/tournaments") ->
              204 to ""
            else -> 200 to "{}"
          }

          val bytes = respBody.toByteArray(Charsets.UTF_8)
          val out = client.getOutputStream()
          val header = "HTTP/1.1 $status OK\r\n" +
            "Content-Type: application/json\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
          out.write(header.toByteArray(Charsets.UTF_8))
          if (bytes.isNotEmpty()) out.write(bytes)
          out.flush()
        }
      }
    }

    try {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val store = SessionStore(context)
      store.saveSession(
        accessToken = "tok_admin",
        refreshToken = "ref_admin",
        expiresAtEpochSec = 9999999999L,
        userId = "00000000-0000-0000-0000-000000000001",
        userEmail = "admin@gmail.com",
      )
      val client = SupabaseClient(store, baseUrl = "http://127.0.0.1:${serverSocket.localPort}/")
      val authRepo = AuthRepository(client, store)
      val adminRepo = AdminStatsRepository(client, authRepo)

      val result = adminRepo.deleteTournament(tournamentId)
      assertTrue(result is RepoResult.Success)
      assertEquals(true, (result as RepoResult.Success).data)

      val allCalls = recordedRequests.toList()
      val adjustCalls = allCalls.filter { it.first.startsWith("POST /rest/v1/rpc/admin_adjust_player_wallet") }
      val txInsertCalls = allCalls.filter { it.first.startsWith("POST /rest/v1/wallet_transactions") }
      val deleteCalls = allCalls.filter { it.first.startsWith("DELETE /rest/v1/tournaments") }

      // Player 1 was already refunded, so ONLY Player 2 should be credited and logged once.
      assertEquals(1, adjustCalls.size)
      assertTrue(adjustCalls.first().second.contains(player2))
      assertFalse(adjustCalls.first().second.contains(player1))

      assertEquals(1, txInsertCalls.size)
      val txPayload = txInsertCalls.first().second
      assertFalse("Must NOT send bucket column to wallet_transactions", txPayload.contains("\"bucket\""))
      assertFalse("Must NOT send direction column to wallet_transactions", txPayload.contains("\"direction\""))
      assertTrue(txPayload.contains("\"type\":\"refund\""))
      assertTrue(txPayload.contains("\"status\":\"completed\""))
      assertTrue(txPayload.contains("\"amount\":10"))
      assertTrue(txPayload.contains("\"utr_ref\":\"Match refund: LONE WOLF\""))
      assertTrue(txPayload.contains("\"created_at\":\"2027-01-01T14:30:00Z\""))

      assertEquals(1, deleteCalls.size)
    } finally {
      running = false
      runCatching { serverSocket.close() }
    }
  }
}
