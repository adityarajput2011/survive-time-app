package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PendingDepositDraft
import com.example.data.local.SessionStore
import com.example.data.model.AppConfig
import com.example.data.model.TournamentEntry
import com.example.data.model.WalletLedgerEntry
import com.example.data.model.WalletRequest
import com.example.data.repository.RepoResult
import com.example.data.repository.WalletRepository
import com.example.data.repository.WalletRules
import com.example.data.repository.WithdrawMethod
import com.example.ui.components.epochMillisToIsoUtc
import com.example.ui.components.normalizeModeLabel
import com.example.ui.components.parseIsoToEpochMillis
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

fun formatJoinedTournamentHistoryTitle(mode: String): String {
  val modeUpper = normalizeModeLabel(mode).uppercase(Locale.US).ifBlank { "TOURNAMENT" }
  return "Joined match : $modeUpper"
}

fun normalizeJoinDebitTitle(rawTitle: String?, mode: String? = null): String? {
  val clean = rawTitle?.trim().orEmpty()
  if (clean.startsWith("Joined match", ignoreCase = true)) {
    val suffix = clean.substringAfter(":", missingDelimiterValue = "").trim()
    return if (suffix.isNotEmpty()) {
      "Joined match : ${suffix.uppercase(Locale.US)}"
    } else if (!mode.isNullOrBlank()) {
      formatJoinedTournamentHistoryTitle(mode)
    } else {
      "Joined match : MATCH"
    }
  }
  if (clean.startsWith("Joined Tournament", ignoreCase = true)) {
    val suffix = clean.substringAfter(":", missingDelimiterValue = "").trim()
    return if (suffix.isNotEmpty()) {
      "Joined match : ${suffix.uppercase(Locale.US)}"
    } else if (!mode.isNullOrBlank()) {
      formatJoinedTournamentHistoryTitle(mode)
    } else {
      "Joined match : MATCH"
    }
  }
  if (clean.isEmpty() && !mode.isNullOrBlank()) {
    return formatJoinedTournamentHistoryTitle(mode)
  }
  return clean.takeIf { it.isNotEmpty() }
}

data class WalletBalanceBreakdown(
  val totalBalance: Double,
  val depositBalance: Double,
  val winningBalance: Double,
  val totalWon: Double,
  val playedMatches: Int,
)

fun computeWalletBalanceBreakdown(
  totalBalance: Double,
  requests: List<WalletRequest>,
  userEntries: Collection<TournamentEntry>,
  profileDepositBalance: Double? = null,
  profileWinningBalance: Double? = null,
  ledgerEntries: List<WalletLedgerEntry> = emptyList(),
): WalletBalanceBreakdown {
  val safeTotal = totalBalance.coerceAtLeast(0.0)
  val matchPayoutTotal = userEntries.sumOf { (it.payout ?: 0.0).coerceAtLeast(0.0) }
  val adminWinningsCredits = ledgerEntries
    .filter { entry ->
      val titleLower = entry.resolvedTitle().orEmpty().lowercase(Locale.US)
      val typeLower = entry.type.orEmpty().lowercase(Locale.US)
      entry.resolvedDirection().equals("credit", ignoreCase = true) &&
        entry.bucket.equals("winnings", ignoreCase = true) &&
        entry.tournament_id.isNullOrBlank() &&
        typeLower != "refund" &&
        !titleLower.startsWith("match prize") &&
        !titleLower.startsWith("tournament prize") &&
        !titleLower.contains("withdrawal rejected refund") &&
        !titleLower.contains("match refund")
    }
    .sumOf { abs(it.amount) }
  val totalWon = matchPayoutTotal + adminWinningsCredits
  val playedMatches = userEntries.size

  val bothBucketsUninitialized = (profileDepositBalance ?: 0.0) <= 0.001 &&
    (profileWinningBalance ?: 0.0) <= 0.001 &&
    safeTotal > 0.001
  val hasServerBuckets = (profileDepositBalance != null || profileWinningBalance != null) &&
    !bothBucketsUninitialized
  val winningBalance: Double
  val depositBalance: Double
  if (hasServerBuckets) {
    winningBalance = (profileWinningBalance ?: 0.0).coerceIn(0.0, safeTotal)
    depositBalance = if (profileDepositBalance != null) {
      val clampedDep = profileDepositBalance.coerceIn(0.0, safeTotal)
      if (abs((clampedDep + winningBalance) - safeTotal) < 0.01) {
        clampedDep
      } else {
        (safeTotal - winningBalance).coerceAtLeast(0.0)
      }
    } else {
      (safeTotal - winningBalance).coerceAtLeast(0.0)
    }
  } else {
    val approvedDeposits = requests
      .filter { it.type.equals("deposit", ignoreCase = true) && it.status.equals("approved", ignoreCase = true) }
      .sumOf { it.amount.coerceAtLeast(0.0) }
    val usedWithdrawals = requests
      .filter {
        it.type.equals("withdrawal", ignoreCase = true) &&
          (it.status.equals("approved", ignoreCase = true) || it.status.equals("pending", ignoreCase = true))
      }
      .sumOf { it.amount.coerceAtLeast(0.0) }

    winningBalance = when {
      totalWon > 0.0 -> (totalWon - usedWithdrawals).coerceIn(0.0, safeTotal)
      approvedDeposits > 0.0 -> (safeTotal - minOf(safeTotal, approvedDeposits)).coerceAtLeast(0.0)
      else -> safeTotal
    }
    depositBalance = (safeTotal - winningBalance).coerceAtLeast(0.0)
  }

  return WalletBalanceBreakdown(
    totalBalance = safeTotal,
    depositBalance = depositBalance,
    winningBalance = winningBalance,
    totalWon = totalWon,
    playedMatches = playedMatches,
  )
}

data class WalletUiState(
  val requests: List<WalletRequest> = emptyList(),
  val ledgerEntries: List<WalletLedgerEntry> = emptyList(),
  val selectedDepositAmount: Int = 100,
  val customDepositText: String = "100",
  val pendingDepositDraft: PendingDepositDraft? = null,
  val showQrDepositModal: Boolean = false,
  val showWithdrawModal: Boolean = false,
  val withdrawMethod: WithdrawMethod = WithdrawMethod.UPI,
  val withdrawAmountText: String = "50",
  val withdrawUpiId: String = "",
  val withdrawEmail: String = "",
  val pendingWithdrawIdempotencyKey: String? = null,
  val modalErrorMessage: String? = null,
  val isLoading: Boolean = false,
  val isRefreshing: Boolean = false,
  val isSubmitting: Boolean = false,
  val errorMessage: String? = null,
  val successMessage: String? = null,
)

class WalletViewModel(
  private val walletRepository: WalletRepository,
  private val sessionStore: SessionStore? = null,
  private val clockMs: () -> Long = System::currentTimeMillis,
) : ViewModel() {

  private val _uiState = MutableStateFlow(WalletUiState())
  val uiState: StateFlow<WalletUiState> = _uiState.asStateFlow()

  private var draftLoadedForUserId: String? = null

  fun loadRequests(
    userId: String?,
    silent: Boolean = false,
    isManualRefresh: Boolean = false,
  ) {
    if (userId.isNullOrBlank()) return
    if (isManualRefresh && _uiState.value.isRefreshing) return

    if (draftLoadedForUserId != userId) {
      draftLoadedForUserId = userId
      restorePendingDraft(userId)
    }

    viewModelScope.launch {
      _uiState.update { current ->
        val showInitialLoader = !silent && !isManualRefresh && current.requests.isEmpty()
        current.copy(
          isLoading = showInitialLoader,
          isRefreshing = isManualRefresh,
          errorMessage = if (silent) current.errorMessage else null,
        )
      }
      val (requestsResult, ledgerResult) = coroutineScope {
        val reqDeferred = async { walletRepository.fetchWalletRequests(userId) }
        val ledgerDeferred = async { walletRepository.fetchWalletLedger(userId) }
        reqDeferred.await() to ledgerDeferred.await()
      }

      when (requestsResult) {
        is RepoResult.Success -> {
          val fetchedLedger = (ledgerResult as? RepoResult.Success)?.data
          _uiState.update { current ->
            val mergedLedger = if (fetchedLedger != null) {
              val pendingLocalRows = current.ledgerEntries.filter { local ->
                if (local.id.startsWith("local_withdraw_hold_")) {
                  val localReqId = local.request_id?.trim().orEmpty()
                  val matchedOnServer = fetchedLedger.any { remote ->
                    (localReqId.isNotEmpty() && remote.request_id == localReqId) ||
                      (remote.resolvedTitle().orEmpty().contains("Withdrawal Request Held", ignoreCase = true) &&
                        abs(abs(remote.amount) - abs(local.amount)) < 0.01)
                  }
                  return@filter !matchedOnServer
                }
                if (!local.id.startsWith("local_join_")) return@filter false
                val localMs = parseIsoToEpochMillis(local.created_at) ?: 0L
                val matchedOnServer = fetchedLedger.any { remote ->
                  val remoteTid = remote.tournament_id?.trim().orEmpty()
                  val localTid = local.tournament_id?.trim().orEmpty()
                  val sameTid = remoteTid.isNotEmpty() && localTid.isNotEmpty() && remoteTid == localTid
                  val remoteTitle = normalizeJoinDebitTitle(remote.resolvedTitle(), remote.mode)
                  val localTitle = normalizeJoinDebitTitle(local.resolvedTitle(), local.mode)
                  val sameReason = remoteTitle != null && remoteTitle.equals(localTitle, ignoreCase = true)
                  val sameAmount = abs(remote.amount - local.amount) < 0.01
                  val remoteMs = parseIsoToEpochMillis(remote.created_at) ?: 0L
                  sameTid || (sameReason && sameAmount && abs(remoteMs - localMs) <= 120_000L)
                }
                !matchedOnServer
              }
              pendingLocalRows + fetchedLedger
            } else {
              current.ledgerEntries
            }
            current.copy(
              requests = requestsResult.data,
              ledgerEntries = mergedLedger,
              isLoading = false,
              isRefreshing = false,
            )
          }
        }
        is RepoResult.Error -> {
          // Keep existing request history intact if offline or transient failure occurs
          _uiState.update {
            it.copy(
              isLoading = false,
              isRefreshing = false,
              errorMessage = if (silent) it.errorMessage else requestsResult.message,
            )
          }
        }
      }
    }
  }

  fun recordLocalJoinDebit(
    userId: String?,
    tournamentMode: String,
    entryFee: Double,
    balanceAfter: Double?,
    tournamentId: String? = null,
    matchStartIso: String? = null,
  ) {
    if (userId.isNullOrBlank()) return
    val nowMs = clockMs()
    val entry = WalletLedgerEntry(
      id = "local_join_${nowMs}_${tournamentMode.hashCode()}",
      user_id = userId,
      direction = "debit",
      type = "debit",
      bucket = "deposit",
      amount = entryFee.coerceAtLeast(0.0),
      balance_after = balanceAfter,
      reason = formatJoinedTournamentHistoryTitle(tournamentMode),
      title = formatJoinedTournamentHistoryTitle(tournamentMode),
      tournament_id = tournamentId,
      mode = normalizeModeLabel(tournamentMode).uppercase(Locale.US),
      match_time = matchStartIso,
      created_at = epochMillisToIsoUtc(nowMs),
    )
    _uiState.update { current ->
      current.copy(ledgerEntries = listOf(entry) + current.ledgerEntries)
    }
    loadRequests(userId = userId, silent = true)
  }

  suspend fun refreshWalletAfterJoin(
    userId: String?,
    tournamentId: String?,
    tournamentMode: String,
    entryFee: Double,
    balanceAfter: Double?,
    matchStartIso: String?,
  ) {
    val cleanUserId = userId?.trim()?.takeIf { it.isNotBlank() } ?: return
    val nowMs = clockMs()
    val optimistic = WalletLedgerEntry(
      id = "local_join_${nowMs}_${tournamentMode.hashCode()}",
      user_id = cleanUserId,
      direction = "debit",
      type = "debit",
      bucket = "deposit",
      amount = entryFee.coerceAtLeast(0.0),
      balance_after = balanceAfter,
      reason = formatJoinedTournamentHistoryTitle(tournamentMode),
      title = formatJoinedTournamentHistoryTitle(tournamentMode),
      tournament_id = tournamentId,
      mode = normalizeModeLabel(tournamentMode).uppercase(Locale.US),
      match_time = matchStartIso,
      created_at = epochMillisToIsoUtc(nowMs),
    )
    _uiState.update { current ->
      current.copy(ledgerEntries = listOf(optimistic) + current.ledgerEntries)
    }

    val (requestsResult, ledgerResult) = coroutineScope {
      val reqDeferred = async { walletRepository.fetchWalletRequests(cleanUserId) }
      val ledgerDeferred = async { walletRepository.fetchWalletLedger(cleanUserId) }
      reqDeferred.await() to ledgerDeferred.await()
    }

    _uiState.update { current ->
      val nextRequests = if (requestsResult is RepoResult.Success) requestsResult.data else current.requests
      val nextLedger = if (ledgerResult is RepoResult.Success) {
        val fetchedLedger = ledgerResult.data
        val pendingLocalRows = current.ledgerEntries.filter { local ->
          if (local.id.startsWith("local_withdraw_hold_")) {
            val localReqId = local.request_id?.trim().orEmpty()
            val matchedOnServer = fetchedLedger.any { remote ->
              (localReqId.isNotEmpty() && remote.request_id == localReqId) ||
                (remote.resolvedTitle().orEmpty().contains("Withdrawal Request Held", ignoreCase = true) &&
                  abs(abs(remote.amount) - abs(local.amount)) < 0.01)
            }
            return@filter !matchedOnServer
          }
          if (!local.id.startsWith("local_join_")) return@filter false
          val localMs = parseIsoToEpochMillis(local.created_at) ?: 0L
          val matchedOnServer = fetchedLedger.any { remote ->
            val remoteTid = remote.tournament_id?.trim().orEmpty()
            val localTid = local.tournament_id?.trim().orEmpty()
            val sameTid = remoteTid.isNotEmpty() && localTid.isNotEmpty() && remoteTid == localTid
            val remoteTitle = normalizeJoinDebitTitle(remote.resolvedTitle(), remote.mode)
            val localTitle = normalizeJoinDebitTitle(local.resolvedTitle(), local.mode)
            val sameReason = remoteTitle != null && remoteTitle.equals(localTitle, ignoreCase = true)
            val sameAmount = abs(remote.amount - local.amount) < 0.01
            val remoteMs = parseIsoToEpochMillis(remote.created_at) ?: 0L
            sameTid || (sameReason && sameAmount && abs(remoteMs - localMs) <= 120_000L)
          }
          !matchedOnServer
        }
        pendingLocalRows + fetchedLedger
      } else {
        current.ledgerEntries
      }
      current.copy(
        requests = nextRequests,
        ledgerEntries = nextLedger,
        isLoading = false,
        isRefreshing = false,
      )
    }
  }

  private fun restorePendingDraft(userId: String) {
    val store = sessionStore ?: return
    viewModelScope.launch {
      val draft = store.getPendingDepositDraft(userId)
      if (draft != null && draftLoadedForUserId == userId) {
        _uiState.update { current ->
          if (current.pendingDepositDraft == null) {
            current.copy(
              pendingDepositDraft = draft,
              selectedDepositAmount = draft.amount.coerceIn(
                WalletRules.DEPOSIT_MIN_INR,
                WalletRules.DEPOSIT_MAX_INR,
              ),
              customDepositText = draft.amount.toString(),
            )
          } else {
            current
          }
        }
      }
    }
  }

  fun selectQuickDepositAmount(amount: Int, appConfig: AppConfig = AppConfig.DEFAULT) {
    val clamped = amount.coerceIn(appConfig.minDeposit, appConfig.maxDeposit)
    _uiState.update {
      it.copy(
        selectedDepositAmount = clamped,
        customDepositText = clamped.toString(),
        errorMessage = null,
      )
    }
  }

  fun onCustomDepositTextChanged(raw: String) {
    val digits = raw.filter(Char::isDigit).take(6)
    val parsed = digits.toIntOrNull()
    _uiState.update {
      it.copy(
        customDepositText = digits,
        selectedDepositAmount = parsed ?: it.selectedDepositAmount,
        errorMessage = null,
      )
    }
  }

  fun openQrDeposit(userId: String?, appConfig: AppConfig = AppConfig.DEFAULT) {
    val parsed = _uiState.value.customDepositText.trim().toIntOrNull()
    if (parsed == null || !WalletRules.isValidDepositAmount(parsed.toDouble(), appConfig.minDeposit, appConfig.maxDeposit)) {
      _uiState.update {
        it.copy(
          errorMessage = "Enter a deposit amount between ₹${appConfig.minDeposit} and ₹${appConfig.maxDeposit}.",
          successMessage = null,
        )
      }
      return
    }

    val now = clockMs()
    val existing = _uiState.value.pendingDepositDraft
    val draft = if (existing != null && existing.amount == parsed && existing.expiresAtEpochMs > now) {
      existing
    } else {
      PendingDepositDraft(
        amount = parsed,
        last4Digits = "",
        expiresAtEpochMs = now + WalletRules.DEPOSIT_SESSION_DURATION_MS,
      )
    }

    _uiState.update {
      it.copy(
        selectedDepositAmount = parsed,
        pendingDepositDraft = draft,
        showQrDepositModal = true,
        modalErrorMessage = null,
        errorMessage = null,
        successMessage = null,
      )
    }

    if (!userId.isNullOrBlank()) {
      viewModelScope.launch {
        sessionStore?.savePendingDepositDraft(userId, draft)
      }
    }
  }

  fun resumePendingDepositDraft() {
    val existing = _uiState.value.pendingDepositDraft ?: return
    _uiState.update {
      it.copy(
        selectedDepositAmount = existing.amount,
        customDepositText = existing.amount.toString(),
        showQrDepositModal = true,
        modalErrorMessage = null,
        errorMessage = null,
      )
    }
  }

  fun refreshDepositTimer(userId: String?) {
    val existing = _uiState.value.pendingDepositDraft ?: return
    val refreshed = existing.copy(expiresAtEpochMs = clockMs() + WalletRules.DEPOSIT_SESSION_DURATION_MS)
    _uiState.update { it.copy(pendingDepositDraft = refreshed, modalErrorMessage = null) }
    if (!userId.isNullOrBlank()) {
      viewModelScope.launch {
        sessionStore?.savePendingDepositDraft(userId, refreshed)
      }
    }
  }

  fun updateDraftLast4(userId: String?, raw: String) {
    val digits = raw.filter(Char::isDigit).take(4)
    val existing = _uiState.value.pendingDepositDraft ?: return
    val updated = existing.copy(last4Digits = digits)
    _uiState.update {
      it.copy(
        pendingDepositDraft = updated,
        modalErrorMessage = null,
      )
    }
    if (!userId.isNullOrBlank()) {
      viewModelScope.launch {
        sessionStore?.savePendingDepositDraft(userId, updated)
      }
    }
  }

  fun dismissQrDepositKeepDraft(userId: String?) {
    val draft = _uiState.value.pendingDepositDraft
    _uiState.update {
      it.copy(
        showQrDepositModal = false,
        modalErrorMessage = null,
      )
    }
    if (!userId.isNullOrBlank() && draft != null) {
      viewModelScope.launch {
        sessionStore?.savePendingDepositDraft(userId, draft)
      }
    }
  }

  fun discardDepositDraft(userId: String?) {
    _uiState.update {
      it.copy(
        pendingDepositDraft = null,
        showQrDepositModal = false,
        modalErrorMessage = null,
      )
    }
    if (!userId.isNullOrBlank()) {
      viewModelScope.launch {
        sessionStore?.clearPendingDepositDraft(userId)
      }
    }
  }

  fun submitDepositFromModal(
    userId: String?,
    appConfig: AppConfig = AppConfig.DEFAULT,
    onSuccess: (String) -> Unit = {},
  ) {
    if (userId.isNullOrBlank()) return
    val draft = _uiState.value.pendingDepositDraft
    if (draft == null || !WalletRules.isValidDepositAmount(draft.amount.toDouble(), appConfig.minDeposit, appConfig.maxDeposit)) {
      _uiState.update {
        it.copy(modalErrorMessage = "Enter a valid deposit amount between ₹${appConfig.minDeposit} and ₹${appConfig.maxDeposit}.")
      }
      return
    }
    val cleanLast4 = draft.last4Digits.filter(Char::isDigit)
    if (cleanLast4.length != 4) {
      _uiState.update { it.copy(modalErrorMessage = "Enter the last 4 digits of your transaction ID.") }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isSubmitting = true, modalErrorMessage = null, errorMessage = null, successMessage = null) }
      when (
        val result = walletRepository.submitDepositRequest(
          userId = userId,
          amount = draft.amount.toDouble(),
          utrReference = cleanLast4,
          minAmountInr = appConfig.minDeposit,
          maxAmountInr = appConfig.maxDeposit,
        )
      ) {
        is RepoResult.Success -> {
          sessionStore?.clearPendingDepositDraft(userId)
          _uiState.update { state ->
            state.copy(
              isSubmitting = false,
              requests = listOf(result.data) + state.requests,
              pendingDepositDraft = null,
              showQrDepositModal = false,
              modalErrorMessage = null,
              successMessage = null,
            )
          }
        }
        is RepoResult.Error -> {
          // Keep draft persisted so the user never loses their ₹X or 4-digit ref on failure/offline
          _uiState.update {
            it.copy(
              isSubmitting = false,
              modalErrorMessage = "${result.message} Your ₹${draft.amount} draft is still saved.",
            )
          }
        }
      }
    }
  }

  fun openWithdrawModal(defaultEmail: String?) {
    _uiState.update { current ->
      current.copy(
        showWithdrawModal = true,
        modalErrorMessage = null,
        errorMessage = null,
        successMessage = null,
        withdrawEmail = if (current.withdrawEmail.isBlank() && !defaultEmail.isNullOrBlank()) {
          defaultEmail.trim()
        } else {
          current.withdrawEmail
        },
      )
    }
  }

  fun closeWithdrawModal() {
    if (_uiState.value.isSubmitting) return
    _uiState.update {
      it.copy(
        showWithdrawModal = false,
        pendingWithdrawIdempotencyKey = null,
        modalErrorMessage = null,
      )
    }
  }

  fun setWithdrawMethod(method: WithdrawMethod) {
    _uiState.update {
      it.copy(
        withdrawMethod = method,
        pendingWithdrawIdempotencyKey = null,
        modalErrorMessage = null,
      )
    }
  }

  fun updateWithdrawAmount(raw: String) {
    val sanitized = raw.filter { it.isDigit() || it == '.' }
    _uiState.update {
      it.copy(
        withdrawAmountText = sanitized,
        pendingWithdrawIdempotencyKey = null,
        modalErrorMessage = null,
      )
    }
  }

  fun updateWithdrawUpiId(raw: String) {
    _uiState.update {
      it.copy(
        withdrawUpiId = raw,
        pendingWithdrawIdempotencyKey = null,
        modalErrorMessage = null,
      )
    }
  }

  fun updateWithdrawEmail(raw: String) {
    _uiState.update {
      it.copy(
        withdrawEmail = raw,
        pendingWithdrawIdempotencyKey = null,
        modalErrorMessage = null,
      )
    }
  }

  fun submitWithdrawalFromModal(
    userId: String?,
    withdrawableBalance: Double,
    appConfig: AppConfig = AppConfig.DEFAULT,
    onSuccess: (String) -> Unit = {},
  ) {
    if (userId.isNullOrBlank()) return
    val state = _uiState.value
    if (state.isSubmitting) return

    val amount = state.withdrawAmountText.trim().toDoubleOrNull()
    if (amount == null || !amount.isFinite() || !WalletRules.isValidWithdrawAmount(amount, appConfig.minWithdraw, appConfig.maxWithdraw)) {
      _uiState.update {
        it.copy(
          modalErrorMessage = "Withdrawal amount must be between ₹${appConfig.minWithdraw} and ₹${appConfig.maxWithdraw}."
        )
      }
      return
    }
    if (amount > withdrawableBalance + 0.001) {
      _uiState.update {
        it.copy(modalErrorMessage = "Requested amount exceeds your withdrawable winning balance.")
      }
      return
    }

    val destination = if (state.withdrawMethod == WithdrawMethod.UPI) {
      state.withdrawUpiId.trim()
    } else {
      state.withdrawEmail.trim()
    }
    if (state.withdrawMethod == WithdrawMethod.UPI && !WalletRules.isValidUpiId(destination)) {
      _uiState.update { it.copy(modalErrorMessage = "Enter a valid UPI ID (e.g. player@upi).") }
      return
    }
    if (state.withdrawMethod == WithdrawMethod.REDEEM && !WalletRules.isValidEmail(destination)) {
      _uiState.update { it.copy(modalErrorMessage = "Enter a valid delivery email for your redeem code.") }
      return
    }

    val idempotencyKey = state.pendingWithdrawIdempotencyKey ?: UUID.randomUUID().toString()
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isSubmitting = true,
          pendingWithdrawIdempotencyKey = idempotencyKey,
          modalErrorMessage = null,
          errorMessage = null,
          successMessage = null,
        )
      }
      when (
        val result = walletRepository.submitWithdrawalRequest(
          userId = userId,
          amount = amount,
          destination = destination,
          method = state.withdrawMethod,
          minAmountInr = appConfig.minWithdraw,
          maxAmountInr = appConfig.maxWithdraw,
          idempotencyKey = idempotencyKey,
        )
      ) {
        is RepoResult.Success -> {
          val created = result.data
          val methodText = if (state.withdrawMethod == WithdrawMethod.REDEEM) "Redeem Code" else "UPI"
          val amountLabel = if (amount % 1.0 == 0.0) amount.toInt().toString() else String.format(Locale.US, "%.2f", amount)
          val msg = "$methodText withdrawal of ₹$amountLabel submitted. Amount held from Winnings."
          val holdEntry = WalletLedgerEntry(
            id = "local_withdraw_hold_${created.id}",
            user_id = userId,
            direction = "debit",
            type = "withdrawal",
            bucket = "winnings",
            amount = created.amount,
            title = "Withdrawal Request Held",
            subtitle = "$methodText • Held from Winnings • PENDING",
            reason = "Withdrawal escrow hold ($methodText)",
            status = "HELD",
            request_id = created.id,
            created_at = created.created_at ?: epochMillisToIsoUtc(clockMs()),
          )
          _uiState.update { current ->
            val nextRequests = if (current.requests.any { it.id == created.id }) {
              current.requests.map { if (it.id == created.id) created else it }
            } else {
              listOf(created) + current.requests
            }
            val nextLedger = if (current.ledgerEntries.any { it.request_id == created.id && it.resolvedDirection() == "debit" }) {
              current.ledgerEntries
            } else {
              listOf(holdEntry) + current.ledgerEntries
            }
            current.copy(
              isSubmitting = false,
              requests = nextRequests,
              ledgerEntries = nextLedger,
              showWithdrawModal = false,
              pendingWithdrawIdempotencyKey = null,
              withdrawAmountText = "",
              withdrawUpiId = "",
              modalErrorMessage = null,
              successMessage = msg,
            )
          }
          loadRequests(userId = userId, silent = true)
          onSuccess(msg)
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              isSubmitting = false,
              modalErrorMessage = result.message,
            )
          }
        }
      }
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(errorMessage = null, successMessage = null, modalErrorMessage = null) }
  }

  class Factory(
    private val walletRepository: WalletRepository,
    private val sessionStore: SessionStore? = null,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return WalletViewModel(walletRepository, sessionStore) as T
    }
  }
}
