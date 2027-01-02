package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.local.SessionStore
import com.example.data.model.BannedPhone
import com.example.data.model.Profile
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentInsertRequest
import com.example.data.model.TournamentUpdateRequest
import com.example.data.model.WalletLedgerEntry
import com.example.data.model.WalletRequest
import com.example.data.model.isActiveLobby
import com.example.data.repository.AdminStatsRepository
import com.example.data.repository.AdminVerifyMode
import com.example.data.repository.DummyLobbyPlayer
import com.example.data.repository.EarningsStatus
import com.example.data.repository.RepoResult
import com.example.data.repository.StagedPlayerResult
import com.example.ui.components.formatCurrency
import com.example.ui.components.sortTournamentsChronologically
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminConsoleTab(val label: String) {
  MATCHES("Matches"),
  DEPOSIT("Deposits"),
  WITHDRAW("Withdrawals"),
  PLAYERS("Players"),
  SECURITY("Security"),
  ANNOUNCEMENTS("Announcements"),
  SUB_ADMIN("Sub-Admin"),
  BANNERS("Banners"),
}

enum class WalletModerationFilter(val label: String) {
  ALL("ALL"),
  PENDING("PENDING"),
  APPROVED("APPROVED"),
  REJECTED("REJECTED"),
}

private fun defaultAdminVerifyMode(): AdminVerifyMode {
  val pin = BuildConfig.ADMIN_PANEL_PIN.trim()
  return if (pin.isBlank() || pin.equals("UNCONFIGURED", ignoreCase = true)) {
    AdminVerifyMode.PHONE
  } else {
    AdminVerifyMode.PIN
  }
}

data class AdminStatsUiState(
  // Gate state: ALWAYS starts false, reset on lock / leave / account switch
  val isAdminUnlocked: Boolean = false,
  val verifyMode: AdminVerifyMode = defaultAdminVerifyMode(),
  val attemptsLeft: Int = 5,
  val maxAttempts: Int = 5,
  val isVerifying: Boolean = false,
  val verifyError: String? = null,

  // Active console tab & filters
  val selectedTab: AdminConsoleTab = AdminConsoleTab.MATCHES,
  val selectedModeFilter: String? = null,
  val depositStatusFilter: WalletModerationFilter = WalletModerationFilter.ALL,
  val withdrawStatusFilter: WalletModerationFilter = WalletModerationFilter.ALL,

  // Top counters & data
  val registeredPlayerCount: Long? = null,
  val tournaments: List<Tournament> = emptyList(),
  val slotCountsByTournamentId: Map<String, Long> = emptyMap(),
  val walletRequests: List<WalletRequest> = emptyList(),
  val players: List<Profile> = emptyList(),
  val walletTransactionsByUserId: Map<String, List<WalletLedgerEntry>> = emptyMap(),
  val entriesByUserId: Map<String, List<TournamentEntry>> = emptyMap(),
  val bannedPhones: List<BannedPhone> = emptyList(),
  val bannedTableAvailable: Boolean = true,

  // Tournament players modal & player wallet management sheet
  val viewingPlayersTournament: Tournament? = null,
  val viewingTournamentEntries: List<TournamentEntry> = emptyList(),
  val isLoadingEntries: Boolean = false,
  val managingWalletPlayer: Profile? = null,
  val isMutatingWallet: Boolean = false,
  val walletModalError: String? = null,

  // Admin-managed settings (rules, notice ticker, sub-admins, custom mode banners)
  val tournamentRulesText: String = DEFAULT_TOURNAMENT_RULES,
  val noticeBannerText: String = DEFAULT_HOME_NOTICE,
  val subAdminPhones: List<String> = emptyList(),
  val modeBannerUrls: Map<String, String> = emptyMap(),
  val uploadingBannerKey: String? = null,

  // Staged results, dummy lobby players & active dialogs
  val stagedResults: Map<String, Map<String, StagedPlayerResult>> = emptyMap(),
  val dummyPlayers: Map<String, List<DummyLobbyPlayer>> = emptyMap(),
  val markCompletedMap: Map<String, Boolean> = emptyMap(),
  val roomNotifyTournament: Tournament? = null,
  val activeRecordResultTarget: Pair<Tournament, TournamentEntry>? = null,

  val isLoading: Boolean = false,
  val isRefreshing: Boolean = false,
  val isMutating: Boolean = false,
  val errorMessage: String? = null,
  val actionMessage: String? = null,
) {
  fun stagedCountFor(tournamentId: String): Int = stagedResults[tournamentId]?.size ?: 0

  fun stagedTotalFor(tournamentId: String): Double =
    stagedResults[tournamentId]?.values
      ?.filter { it.status == EarningsStatus.CREDITED }
      ?.sumOf { it.earnedAmount } ?: 0.0

  fun isMarkCompletedFor(tournamentId: String): Boolean = markCompletedMap[tournamentId] ?: false

  fun dummyPlayersFor(tournamentId: String): List<DummyLobbyPlayer> = dummyPlayers[tournamentId].orEmpty()
  val activeLobbiesCount: Int
    get() = tournaments.count { it.isActiveLobby() }
  val totalMatchesCount: Int get() = activeLobbiesCount
  val upcomingMatchesCount: Int
    get() = tournaments.count { it.isActiveLobby() && !it.status.trim().equals("live", ignoreCase = true) }
  val liveMatchesCount: Int
    get() = tournaments.count { it.status.trim().equals("live", ignoreCase = true) }
  val completedMatchesCount: Int
    get() = tournaments.count {
      it.status.trim().lowercase() in setOf("completed", "ended", "finished")
    }
  val pendingDepositCount: Int
    get() = walletRequests.count {
      it.type.equals("deposit", ignoreCase = true) && it.status.equals("pending", ignoreCase = true)
    }
  val pendingWithdrawCount: Int
    get() = walletRequests.count {
      it.type.equals("withdrawal", ignoreCase = true) && it.status.equals("pending", ignoreCase = true)
    }
  val approvedDepositsCount: Int
    get() = walletRequests.count {
      it.type.equals("deposit", ignoreCase = true) && it.status.equals("approved", ignoreCase = true)
    }
  val approvedDepositsTotal: Double
    get() = walletRequests
      .filter { it.type.equals("deposit", ignoreCase = true) && it.status.equals("approved", ignoreCase = true) }
      .sumOf { it.amount }
  val approvedWithdrawalsCount: Int
    get() = walletRequests.count {
      it.type.equals("withdrawal", ignoreCase = true) && it.status.equals("approved", ignoreCase = true)
    }
  val approvedWithdrawalsTotal: Double
    get() = walletRequests
      .filter { it.type.equals("withdrawal", ignoreCase = true) && it.status.equals("approved", ignoreCase = true) }
      .sumOf { it.amount }
  val bannedPhonesCount: Int get() = bannedPhones.size
}

private const val DEFAULT_TOURNAMENT_RULES =
  "1. No hacking, teaming, or emulator abuse.\n" +
    "2. Room ID & Password unlock 15 minutes before match start.\n" +
    "3. Join only your registered Free Fire IGN & UID.\n" +
    "4. Screenshot proof is required for disputes within 30 minutes."

const val DEFAULT_HOME_NOTICE =
  "Welcome to Survive Time! Join tournaments early • Room ID & Password unlock 15 min prior • Deposits & withdrawals are manually verified."

class AdminStatsViewModel(
  private val adminStatsRepository: AdminStatsRepository,
  private val sessionStore: SessionStore? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(AdminStatsUiState())
  val uiState: StateFlow<AdminStatsUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      val remoteMax = adminStatsRepository.fetchAdminGateMaxAttempts().coerceIn(1, 10)
      _uiState.update { state ->
        if (!state.isAdminUnlocked && state.attemptsLeft == state.maxAttempts) {
          state.copy(maxAttempts = remoteMax, attemptsLeft = remoteMax)
        } else {
          state.copy(maxAttempts = remoteMax)
        }
      }
    }
    sessionStore?.let { store ->
      viewModelScope.launch {
        store.adminRulesFlow.collect { rules ->
          if (!rules.isNullOrBlank()) {
            _uiState.update { it.copy(tournamentRulesText = rules) }
          }
        }
      }
      viewModelScope.launch {
        store.adminNoticeFlow.collect { notice ->
          if (!notice.isNullOrBlank()) {
            _uiState.update { it.copy(noticeBannerText = notice) }
          }
        }
      }
      viewModelScope.launch {
        store.subAdminPhonesFlow.collect { phones ->
          _uiState.update { it.copy(subAdminPhones = phones) }
        }
      }
      viewModelScope.launch {
        store.modeBannerUrlsFlow.collect { cached ->
          if (cached.isNotEmpty()) {
            _uiState.update { state ->
              state.copy(modeBannerUrls = state.modeBannerUrls + cached)
            }
          }
        }
      }
    }
  }

  fun setVerifyMode(mode: AdminVerifyMode) {
    _uiState.update { it.copy(verifyMode = mode, verifyError = null) }
  }

  fun clearVerifyError() {
    _uiState.update { it.copy(verifyError = null) }
  }

  fun verifyAndUnlock(input: String) {
    val current = _uiState.value
    if (current.isVerifying) return
    if (current.attemptsLeft <= 0) {
      _uiState.update {
        it.copy(
          isAdminUnlocked = false,
          verifyError = "Maximum verification attempts reached (0/${current.maxAttempts}). Switch account or re-authenticate to reset.",
        )
      }
      return
    }
    if (input.isBlank()) {
      _uiState.update {
        it.copy(
          verifyError = if (current.verifyMode == AdminVerifyMode.PIN) {
            "Enter your Admin PIN."
          } else {
            "Enter the 10-digit Authorized Admin Phone."
          }
        )
      }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isVerifying = true, verifyError = null) }
      when (
        val result = adminStatsRepository.verifyAdminGate(
          mode = current.verifyMode,
          input = input,
          subAdminPhones = current.subAdminPhones,
        )
      ) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(
              isAdminUnlocked = true,
              isVerifying = false,
              attemptsLeft = it.maxAttempts,
              verifyError = null,
            )
          }
          loadDashboard()
        }
        is RepoResult.Error -> {
          _uiState.update { state ->
            val nextAttempts = (state.attemptsLeft - 1).coerceAtLeast(0)
            state.copy(
              isAdminUnlocked = false,
              isVerifying = false,
              attemptsLeft = nextAttempts,
              verifyError = result.message,
            )
          }
        }
      }
    }
  }

  fun lockAdmin() {
    _uiState.update {
      it.copy(
        isAdminUnlocked = false,
        isVerifying = false,
        verifyError = null,
        actionMessage = null,
        viewingPlayersTournament = null,
        viewingTournamentEntries = emptyList(),
      )
    }
  }

  fun resetGateOnAccountSwitch() {
    _uiState.update { state ->
      AdminStatsUiState(
        isAdminUnlocked = false,
        verifyMode = defaultAdminVerifyMode(),
        attemptsLeft = 5,
        tournamentRulesText = state.tournamentRulesText,
        noticeBannerText = state.noticeBannerText,
        subAdminPhones = state.subAdminPhones,
        modeBannerUrls = state.modeBannerUrls,
      )
    }
  }

  fun selectTab(tab: AdminConsoleTab) {
    _uiState.update { it.copy(selectedTab = tab, actionMessage = null, errorMessage = null) }
    if (tab in setOf(AdminConsoleTab.PLAYERS, AdminConsoleTab.WITHDRAW, AdminConsoleTab.DEPOSIT, AdminConsoleTab.MATCHES)) {
      loadDashboard(silent = true)
    }
  }

  fun selectModeFilter(mode: String?) {
    _uiState.update { it.copy(selectedModeFilter = mode) }
  }

  fun selectDepositStatusFilter(filter: WalletModerationFilter) {
    _uiState.update { it.copy(depositStatusFilter = filter) }
  }

  fun selectWithdrawStatusFilter(filter: WalletModerationFilter) {
    _uiState.update { it.copy(withdrawStatusFilter = filter) }
  }

  fun openManagePlayerWallet(player: Profile) {
    _uiState.update { it.copy(managingWalletPlayer = player, walletModalError = null, errorMessage = null) }
  }

  fun closeManagePlayerWallet() {
    if (_uiState.value.isMutatingWallet) return
    _uiState.update { it.copy(managingWalletPlayer = null, walletModalError = null) }
  }

  fun clearWalletModalError() {
    _uiState.update { it.copy(walletModalError = null) }
  }

  fun loadExactPlayerCount() {
    if (!_uiState.value.isAdminUnlocked) return
    loadDashboard()
  }

  fun loadDashboard(silent: Boolean = false, isManualRefresh: Boolean = false) {
    if (!_uiState.value.isAdminUnlocked) return
    if (isManualRefresh && _uiState.value.isRefreshing) return
    viewModelScope.launch {
      _uiState.update { current ->
        val showLoader = !silent && !isManualRefresh && current.tournaments.isEmpty()
        current.copy(
          isLoading = showLoader,
          isRefreshing = isManualRefresh,
          errorMessage = if (silent) current.errorMessage else null,
        )
      }
      when (val result = adminStatsRepository.fetchAdminDashboard()) {
        is RepoResult.Success -> {
          val snap = result.data
          val remoteBanners = when (val bRes = adminStatsRepository.fetchModeBanners()) {
            is RepoResult.Success -> bRes.data
            is RepoResult.Error -> emptyMap()
          }
          if (remoteBanners.isNotEmpty()) {
            sessionStore?.saveModeBannerUrls(remoteBanners)
          }
          _uiState.update {
            it.copy(
              registeredPlayerCount = snap.registeredPlayerCount,
              tournaments = sortTournamentsChronologically(snap.tournaments),
              slotCountsByTournamentId = snap.slotCountsByTournamentId,
              walletRequests = snap.walletRequests,
              players = snap.players,
              walletTransactionsByUserId = snap.walletTransactionsByUserId,
              entriesByUserId = snap.entriesByUserId,
              bannedPhones = snap.bannedPhones,
              bannedTableAvailable = snap.bannedTableAvailable,
              modeBannerUrls = if (remoteBanners.isNotEmpty()) it.modeBannerUrls + remoteBanners else it.modeBannerUrls,
              isLoading = false,
              isRefreshing = false,
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              isLoading = false,
              isRefreshing = false,
              errorMessage = if (silent) it.errorMessage else result.message,
            )
          }
        }
      }
    }
  }

  fun createTournament(
    title: String,
    mode: String,
    entryFee: Double,
    prizePool: Double,
    maxSlots: Int,
    startsAt: String?,
    status: String = "upcoming",
    roomId: String? = null,
    roomPassword: String? = null,
  ) {
    if (!_uiState.value.isAdminUnlocked) return
    val normalizedStatus = status.trim().lowercase().ifBlank { "upcoming" }
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      val res = adminStatsRepository.createTournament(
        TournamentInsertRequest(
          title = title.trim(),
          mode = mode.trim(),
          entry_fee = entryFee,
          prize_pool = prizePool,
          max_slots = maxSlots,
          status = normalizedStatus,
          room_id = roomId?.trim()?.ifBlank { null },
          room_password = roomPassword?.trim()?.ifBlank { null },
          starts_at = startsAt?.trim()?.ifBlank { null },
        )
      )
      when (res) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(
              isMutating = false,
              tournaments = sortTournamentsChronologically(listOf(res.data) + it.tournaments),
              actionMessage = "Created ${res.data.title}.",
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun updateTournamentDetails(
    tournamentId: String,
    title: String,
    mode: String,
    entryFee: Double,
    prizePool: Double,
    maxSlots: Int,
    startsAt: String?,
    status: String? = null,
    roomId: String? = null,
    roomPassword: String? = null,
  ) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      val res = adminStatsRepository.updateTournament(
        id = tournamentId,
        request = TournamentUpdateRequest(
          title = title.trim(),
          mode = mode.trim(),
          entry_fee = entryFee,
          prize_pool = prizePool,
          max_slots = maxSlots,
          status = status?.trim()?.lowercase()?.ifBlank { null },
          room_id = roomId?.trim()?.ifBlank { null },
          room_password = roomPassword?.trim()?.ifBlank { null },
          starts_at = startsAt?.trim()?.ifBlank { null },
        ),
      )
      when (res) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              tournaments = sortTournamentsChronologically(
                state.tournaments.map { if (it.id == tournamentId) res.data else it }
              ),
              actionMessage = "Updated ${res.data.title}.",
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun updateRoomCredentials(tournamentId: String, roomId: String, roomPassword: String) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      val res = adminStatsRepository.updateTournament(
        id = tournamentId,
        request = TournamentUpdateRequest(
          room_id = roomId.trim().ifBlank { null },
          room_password = roomPassword.trim().ifBlank { null },
        ),
      )
      when (res) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              tournaments = state.tournaments.map { if (it.id == tournamentId) res.data else it },
              actionMessage = "Room ID & Password updated.",
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun updateTournamentStatus(
    tournamentId: String,
    newStatus: String,
    onSuccess: () -> Unit = {},
  ) {
    if (!_uiState.value.isAdminUnlocked) return
    val currentStatus = _uiState.value.tournaments
      .firstOrNull { it.resolvedId() == tournamentId || it.id == tournamentId }
      ?.status
      ?.trim()
      ?.lowercase()
      .orEmpty()
    val targetStatus = newStatus.trim().lowercase()
    val allowed = when (currentStatus) {
      "upcoming", "" -> targetStatus == "live"
      "live", "ongoing", "active" -> targetStatus == "completed"
      else -> false
    }
    if (!allowed) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      val res = adminStatsRepository.updateTournament(
        id = tournamentId,
        request = TournamentUpdateRequest(status = targetStatus),
      )
      when (res) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              tournaments = state.tournaments.map { if (it.id == tournamentId) res.data else it },
              actionMessage = "Match marked as ${targetStatus.uppercase()}.",
            )
          }
          onSuccess()
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun deleteTournament(
    tournamentId: String,
    onSuccess: (deletedTournamentId: String) -> Unit = {},
  ) {
    if (!_uiState.value.isAdminUnlocked || _uiState.value.isMutating) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.deleteTournamentWithSummary(tournamentId)) {
        is RepoResult.Success -> {
          val summary = res.data
          val feedback = when {
            !summary.hardDeleted ->
              "Completed match removed from Admin Console & feeds. No refund issued; full snapshot kept in Match History."
            summary.refundedCount > 0 && summary.refundPerPlayer > 0.0 -> {
              val singleAmt = formatCurrency(summary.refundPerPlayer)
              if (summary.refundedCount == 1) {
                "Match deleted. Refunded $singleAmt to 1 player."
              } else {
                "Match deleted. Refunded $singleAmt each to ${summary.refundedCount} players."
              }
            }
            else -> "Match deleted."
          }
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              tournaments = state.tournaments.filterNot { it.id == tournamentId },
              actionMessage = feedback,
            )
          }
          onSuccess(tournamentId)
          loadDashboard(silent = true)
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun openTournamentPlayers(tournament: Tournament) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          viewingPlayersTournament = tournament,
          viewingTournamentEntries = emptyList(),
          isLoadingEntries = true,
        )
      }
      when (val res = adminStatsRepository.fetchTournamentPlayers(tournament.id)) {
        is RepoResult.Success -> {
          val tid = tournament.resolvedId()
          _uiState.update { state ->
            val updatedCounts = state.slotCountsByTournamentId
              .filterKeys { !it.equals(tid, ignoreCase = true) } + (tid to res.data.size.toLong())
            state.copy(
              viewingTournamentEntries = res.data,
              slotCountsByTournamentId = updatedCounts,
              isLoadingEntries = false,
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              isLoadingEntries = false,
              errorMessage = res.message,
            )
          }
        }
      }
    }
  }

  fun closeTournamentPlayers() {
    _uiState.update { it.copy(viewingPlayersTournament = null, viewingTournamentEntries = emptyList()) }
  }

  fun openRoomNotify(tournament: Tournament) {
    if (!_uiState.value.isAdminUnlocked) return
    _uiState.update { it.copy(roomNotifyTournament = tournament) }
  }

  fun closeRoomNotify() {
    _uiState.update { it.copy(roomNotifyTournament = null) }
  }

  fun saveRoomAndNotify(
    tournamentId: String,
    roomId: String,
    roomPassword: String,
    setLiveNow: Boolean,
    showPublicly: Boolean,
    onSuccess: () -> Unit = {},
  ) {
    if (!_uiState.value.isAdminUnlocked) return
    val matchTitle = _uiState.value.tournaments.find { it.resolvedId().equals(tournamentId, ignoreCase = true) }?.title ?: "Tournament"
    val realCount = com.example.data.repository.TournamentRepository.findSlotCount(
      _uiState.value.slotCountsByTournamentId,
      tournamentId,
    )?.toInt() ?: 0
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.saveRoomAndNotify(
        tournamentId = tournamentId,
        roomId = roomId,
        roomPassword = roomPassword,
        setLiveNow = setLiveNow,
        showPublicly = showPublicly,
        matchTitle = matchTitle,
        realCount = realCount,
      )) {
        is RepoResult.Success -> {
          val saveResult = res.data
          val updated = saveResult.tournament
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              roomNotifyTournament = null,
              tournaments = state.tournaments.map { if (it.resolvedId() == updated.resolvedId()) updated else it },
              actionMessage = saveResult.notificationMessage,
            )
          }
          onSuccess()
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun openRegisteredPlayers(tournament: Tournament) {
    openTournamentPlayers(tournament)
  }

  fun closeRegisteredPlayers() {
    closeTournamentPlayers()
  }

  fun openRecordResult(tournament: Tournament, player: TournamentEntry) {
    if (!_uiState.value.isAdminUnlocked) return
    _uiState.update { it.copy(activeRecordResultTarget = tournament to player) }
  }

  fun closeRecordResult() {
    _uiState.update { it.copy(activeRecordResultTarget = null) }
  }

  fun stagePlayerResult(tournamentId: String, userId: String, result: StagedPlayerResult) {
    _uiState.update { state ->
      val currentTournamentStaged = state.stagedResults[tournamentId].orEmpty()
      val updated = currentTournamentStaged + (userId to result)
      state.copy(
        stagedResults = state.stagedResults + (tournamentId to updated),
        activeRecordResultTarget = null,
      )
    }
  }

  fun setMarkCompleted(tournamentId: String, completed: Boolean) {
    _uiState.update { state ->
      state.copy(markCompletedMap = state.markCompletedMap + (tournamentId to completed))
    }
  }

  fun addDummyPlayer(tournamentId: String, customIgn: String? = null) {
    _uiState.update { state ->
      val currentRealCount = state.viewingTournamentEntries.size
      val currentDummies = state.dummyPlayers[tournamentId].orEmpty()
      val nextSlot = currentRealCount + currentDummies.size + 1
      val randomUid = (3000000000L + (100000000L..999999999L).random()).toString()
      val ign = customIgn?.trim()?.ifBlank { null } ?: "PRO_BOT_${(100..999).random()}"
      val dummy = DummyLobbyPlayer(
        id = UUID.randomUUID().toString(),
        slotNumber = nextSlot,
        ign = ign,
        uid = randomUid,
      )
      state.copy(
        dummyPlayers = state.dummyPlayers + (tournamentId to (currentDummies + dummy))
      )
    }
  }

  fun removeDummyPlayer(tournamentId: String, dummyId: String) {
    _uiState.update { state ->
      val currentDummies = state.dummyPlayers[tournamentId].orEmpty()
      state.copy(
        dummyPlayers = state.dummyPlayers + (tournamentId to currentDummies.filterNot { it.id == dummyId })
      )
    }
  }

  fun saveAllStagedResults(
    tournament: Tournament,
    onSuccess: () -> Unit = {},
  ) {
    if (!_uiState.value.isAdminUnlocked) return
    val tournamentId = tournament.resolvedId()
    val staged = _uiState.value.stagedResults[tournamentId].orEmpty()
    val markCompleted = _uiState.value.isMarkCompletedFor(tournamentId)
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.saveAllStagedResults(tournament, staged, markCompleted)) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              stagedResults = state.stagedResults - tournamentId,
              viewingPlayersTournament = null,
              viewingTournamentEntries = emptyList(),
              actionMessage = "All results saved successfully${if (markCompleted) " • Match moved to Match History" else ""}.",
            )
          }
          loadDashboard(silent = true)
          onSuccess()
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun moderateWalletRequest(
    requestId: String,
    newStatus: String,
    adminNote: String? = null,
    redeemCode: String? = null,
    onSuccess: (updated: WalletRequest, message: String) -> Unit = { _, _ -> },
  ) {
    if (!_uiState.value.isAdminUnlocked || _uiState.value.isMutating) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.updateWalletRequestStatus(requestId, newStatus, adminNote, redeemCode)) {
        is RepoResult.Success -> {
          val updated = res.data
          val isRejectedEscrowWithdraw = updated.type.equals("withdrawal", ignoreCase = true) &&
            newStatus.equals("rejected", ignoreCase = true) &&
            updated.escrow_deducted == true
          val msg = when {
            isRejectedEscrowWithdraw -> "Withdrawal rejected and refunded to Winnings balance."
            updated.type.equals("withdrawal", ignoreCase = true) && newStatus.equals("approved", ignoreCase = true) ->
              "Withdrawal marked as PAID."
            else -> "Request ${newStatus.lowercase()}."
          }
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              walletRequests = state.walletRequests.map { if (it.id == requestId) updated else it },
              actionMessage = msg,
            )
          }
          loadDashboard(silent = true)
          onSuccess(updated, msg)
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun adjustPlayerWallet(
    playerId: String,
    isCredit: Boolean,
    amount: Double,
    countAsWinnings: Boolean,
    reason: String?,
    onSuccess: (updated: Profile, message: String) -> Unit = { _, _ -> },
  ) {
    if (!_uiState.value.isAdminUnlocked || _uiState.value.isMutatingWallet) return
    if (!amount.isFinite() || amount <= 0.0) {
      _uiState.update { it.copy(walletModalError = "Amount must be greater than ₹0.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isMutatingWallet = true, walletModalError = null, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.adjustPlayerWallet(playerId, isCredit, amount, countAsWinnings, reason)) {
        is RepoResult.Success -> {
          val updated = res.data
          val amountLabel = if (amount % 1.0 == 0.0) amount.toInt().toString() else String.format(java.util.Locale.US, "%.2f", amount)
          val bucketLabel = if (countAsWinnings) "Winnings" else "Deposit"
          val playerLabel = updated.in_game_name?.takeIf { it.isNotBlank() } ?: "player"
          val message = if (isCredit) {
            "Credited ₹$amountLabel to $bucketLabel for $playerLabel"
          } else {
            "Deducted ₹$amountLabel from $bucketLabel for $playerLabel"
          }
          _uiState.update { state ->
            state.copy(
              isMutatingWallet = false,
              managingWalletPlayer = null,
              walletModalError = null,
              players = state.players.map { if (it.id == updated.id) updated else it },
              actionMessage = message,
            )
          }
          loadDashboard(silent = true)
          onSuccess(updated, message)
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              isMutatingWallet = false,
              walletModalError = res.message,
              errorMessage = res.message,
            )
          }
          // If the RPC updated the balance before logging failed, refresh dashboard so stale numbers aren't shown.
          if (res.message.startsWith("Balance updated", ignoreCase = true)) {
            loadDashboard(silent = true)
          }
        }
      }
    }
  }

  fun sendPlayerPasswordReset(player: Profile) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.sendPlayerPasswordReset(player.email)) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(
              isMutating = false,
              actionMessage = "Password reset link sent to ${player.email}.",
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun removePlayerFromLeaderboard(player: Profile) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.removePlayerFromLeaderboard(player)) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(
              isMutating = false,
              actionMessage = "Removed ${player.in_game_name ?: "player"} from leaderboard.",
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun clearOldTransactions() {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.clearOldTransactions(days = 30)) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(
              isMutating = false,
              actionMessage = "Cleared ${res.data} finalized transaction(s) older than 30 days.",
            )
          }
          loadDashboard(silent = true)
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun banPhone(phone: String, reason: String?) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.addBannedPhone(phone, reason)) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              bannedPhones = listOf(res.data) + state.bannedPhones,
              actionMessage = "Banned ${res.data.phone}.",
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun unbanPhone(recordId: String) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.removeBannedPhone(recordId)) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              bannedPhones = state.bannedPhones.filterNot { it.id == recordId },
              actionMessage = "Phone unbanned.",
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun saveTournamentRules(rules: String) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      sessionStore?.saveAdminRules(rules)
      _uiState.update {
        it.copy(
          tournamentRulesText = rules.trim().ifBlank { DEFAULT_TOURNAMENT_RULES },
          actionMessage = "Tournament rules & regulations saved.",
        )
      }
    }
  }

  fun saveHomeNotice(notice: String, title: String? = "Notice") {
    if (!_uiState.value.isAdminUnlocked) return
    val cleanNotice = notice.trim().ifBlank { DEFAULT_HOME_NOTICE }
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      sessionStore?.saveAdminNotice(cleanNotice)
      val remoteRes = adminStatsRepository.publishNotice(title, cleanNotice)
      val msg = when (remoteRes) {
        is RepoResult.Success -> "Notice published live to Supabase & Home ticker."
        is RepoResult.Error -> "Saved locally (Supabase publish skipped: ${remoteRes.message})"
      }
      _uiState.update {
        it.copy(
          isMutating = false,
          noticeBannerText = cleanNotice,
          actionMessage = msg,
        )
      }
    }
  }

  fun addSubAdminPhone(rawPhone: String) {
    if (!_uiState.value.isAdminUnlocked) return
    val digits = rawPhone.filter(Char::isDigit)
    val digits10 = when {
      digits.length == 10 -> digits
      digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
      digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
      digits.length > 10 -> digits.takeLast(10)
      else -> digits
    }
    if (digits10.length != 10) {
      _uiState.update { it.copy(errorMessage = "Enter a valid 10-digit Indian mobile number.") }
      return
    }
    if (digits10 == AdminStatsRepository.AUTHORIZED_ADMIN_DIGITS10) {
      _uiState.update { it.copy(actionMessage = "+91$digits10 is already the primary Super Admin.") }
      return
    }
    viewModelScope.launch {
      val updated = (_uiState.value.subAdminPhones + digits10).distinct()
      sessionStore?.saveSubAdminPhones(updated)
      _uiState.update {
        it.copy(
          subAdminPhones = updated,
          actionMessage = "Sub-Admin +91$digits10 added.",
        )
      }
    }
  }

  fun removeSubAdminPhone(digits10: String) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      val updated = _uiState.value.subAdminPhones.filterNot { it == digits10 }
      sessionStore?.saveSubAdminPhones(updated)
      _uiState.update {
        it.copy(
          subAdminPhones = updated,
          actionMessage = "Sub-Admin +91$digits10 removed.",
        )
      }
    }
  }

  fun uploadModeBanner(
    modeKey: String,
    modeLabel: String,
    bytes: ByteArray,
    mimeType: String,
    extension: String,
    onUploaded: ((String) -> Unit)? = null,
  ) {
    if (!_uiState.value.isAdminUnlocked) return
    if (_uiState.value.uploadingBannerKey != null) return
    val cleanKey = modeKey.trim().lowercase()
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          uploadingBannerKey = cleanKey,
          isMutating = true,
          errorMessage = null,
          actionMessage = null,
        )
      }
      when (
        val res = adminStatsRepository.uploadModeBanner(
          modeKey = cleanKey,
          bytes = bytes,
          mimeType = mimeType,
          extension = extension,
        )
      ) {
        is RepoResult.Success -> {
          val newUrl = res.data
          sessionStore?.saveModeBannerUrl(cleanKey, newUrl)
          _uiState.update { state ->
            state.copy(
              uploadingBannerKey = null,
              isMutating = false,
              modeBannerUrls = state.modeBannerUrls + (cleanKey to newUrl),
              actionMessage = "Banner updated for $modeLabel.",
            )
          }
          onUploaded?.invoke(newUrl)
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              uploadingBannerKey = null,
              isMutating = false,
              errorMessage = res.message,
            )
          }
        }
      }
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(errorMessage = null, actionMessage = null) }
  }

  class Factory(
    private val adminStatsRepository: AdminStatsRepository,
    private val sessionStore: SessionStore? = null,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return AdminStatsViewModel(adminStatsRepository, sessionStore) as T
    }
  }
}

fun computeAutoMatchPrize(tournament: Tournament, rank: Int, kills: Int): Pair<Double, String> {
  val mode = tournament.mode.uppercase()
  val pool = tournament.prize_pool
  val fee = tournament.entry_fee

  return when {
    mode.contains("LONE WOLF") || tournament.max_slots <= 2 -> {
      if (rank == 1) {
        val prize = if (pool > 0.0) pool else (fee * 1.6).coerceAtLeast(8.0)
        prize to "Auto formula: Winner Takes All — Rank #1 gets ₹${prize.toInt()}"
      } else {
        0.0 to "Auto formula: Winner Takes All — Rank #$rank gets ₹0"
      }
    }
    mode.contains("PER KILL") -> {
      val perKillRate = (fee * 0.8).coerceAtLeast(5.0)
      val killPrize = kills * perKillRate
      val rankBonus = if (rank == 1) (pool * 0.3).coerceAtLeast(10.0) else 0.0
      val total = killPrize + rankBonus
      total to "Auto formula: Per Kill ₹${perKillRate.toInt()}/kill ($kills kills) + Rank #$rank bonus ₹${rankBonus.toInt()}"
    }
    else -> {
      when (rank) {
        1 -> {
          val prize = if (pool > 0.0) {
            if (pool >= 100.0) 40.0 else (pool * 0.5)
          } else (fee * 4.0).coerceAtLeast(20.0)
          prize to "Auto formula: Survival Top 3 — Rank #1 gets ₹${prize.toInt()}"
        }
        2 -> {
          val prize = if (pool > 0.0) {
            if (pool >= 100.0) 25.0 else (pool * 0.3)
          } else (fee * 2.5).coerceAtLeast(10.0)
          prize to "Auto formula: Survival Top 3 — Rank #2 gets ₹${prize.toInt()}"
        }
        3 -> {
          val prize = if (pool > 0.0) {
            if (pool >= 100.0) 20.0 else (pool * 0.2)
          } else (fee * 1.5).coerceAtLeast(5.0)
          prize to "Auto formula: Survival Top 3 — Rank #3 gets ₹${prize.toInt()}"
        }
        else -> {
          0.0 to "Auto formula: Outside prize cutoff (Rank #$rank)"
        }
      }
    }
  }
}

