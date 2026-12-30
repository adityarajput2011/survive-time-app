package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.SessionStore
import com.example.data.model.BannedPhone
import com.example.data.model.Profile
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentInsertRequest
import com.example.data.model.TournamentUpdateRequest
import com.example.data.model.WalletRequest
import com.example.data.repository.AdminStatsRepository
import com.example.data.repository.AdminVerifyMode
import com.example.data.repository.RepoResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminConsoleTab(val label: String) {
  MATCHES("Matches"),
  DEPOSIT("Deposit"),
  WITHDRAW("Withdraw"),
  PLAYERS("Players"),
  SECURITY("Security"),
  ANNOUNCEMENTS("Announcements"),
  SUB_ADMIN("Sub-Admin"),
  BANNERS("Banners"),
}

data class AdminStatsUiState(
  // Gate state: ALWAYS starts false, reset on lock / leave / account switch
  val isAdminUnlocked: Boolean = false,
  val verifyMode: AdminVerifyMode = AdminVerifyMode.PIN,
  val attemptsLeft: Int = 5,
  val maxAttempts: Int = 5,
  val isVerifying: Boolean = false,
  val verifyError: String? = null,

  // Active console tab & match filters
  val selectedTab: AdminConsoleTab = AdminConsoleTab.MATCHES,
  val selectedModeFilter: String? = null,

  // Top counters & data
  val registeredPlayerCount: Long? = null,
  val tournaments: List<Tournament> = emptyList(),
  val slotCountsByTournamentId: Map<String, Long> = emptyMap(),
  val walletRequests: List<WalletRequest> = emptyList(),
  val players: List<Profile> = emptyList(),
  val bannedPhones: List<BannedPhone> = emptyList(),
  val bannedTableAvailable: Boolean = true,

  // Tournament players modal
  val viewingPlayersTournament: Tournament? = null,
  val viewingTournamentEntries: List<TournamentEntry> = emptyList(),
  val isLoadingEntries: Boolean = false,

  // Admin-managed settings (rules, notice ticker, sub-admins)
  val tournamentRulesText: String = DEFAULT_TOURNAMENT_RULES,
  val noticeBannerText: String = DEFAULT_HOME_NOTICE,
  val subAdminPhones: List<String> = emptyList(),

  val isLoading: Boolean = false,
  val isRefreshing: Boolean = false,
  val isMutating: Boolean = false,
  val errorMessage: String? = null,
  val actionMessage: String? = null,
) {
  val totalMatchesCount: Int get() = tournaments.size
  val upcomingMatchesCount: Int
    get() = tournaments.count { it.status.equals("upcoming", ignoreCase = true) }
  val liveMatchesCount: Int
    get() = tournaments.count { it.status.equals("live", ignoreCase = true) }
  val completedMatchesCount: Int
    get() = tournaments.count {
      it.status.equals("completed", ignoreCase = true) ||
        it.status.equals("ended", ignoreCase = true)
    }
  val pendingDepositCount: Int
    get() = walletRequests.count {
      it.type.equals("deposit", ignoreCase = true) && it.status.equals("pending", ignoreCase = true)
    }
  val pendingWithdrawCount: Int
    get() = walletRequests.count {
      it.type.equals("withdrawal", ignoreCase = true) && it.status.equals("pending", ignoreCase = true)
    }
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
        verifyMode = AdminVerifyMode.PIN,
        attemptsLeft = 5,
        tournamentRulesText = state.tournamentRulesText,
        noticeBannerText = state.noticeBannerText,
        subAdminPhones = state.subAdminPhones,
      )
    }
  }

  fun selectTab(tab: AdminConsoleTab) {
    _uiState.update { it.copy(selectedTab = tab, actionMessage = null, errorMessage = null) }
  }

  fun selectModeFilter(mode: String?) {
    _uiState.update { it.copy(selectedModeFilter = mode) }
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
          _uiState.update {
            it.copy(
              registeredPlayerCount = snap.registeredPlayerCount,
              tournaments = snap.tournaments,
              slotCountsByTournamentId = snap.slotCountsByTournamentId,
              walletRequests = snap.walletRequests,
              players = snap.players,
              bannedPhones = snap.bannedPhones,
              bannedTableAvailable = snap.bannedTableAvailable,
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
  ) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      val res = adminStatsRepository.createTournament(
        TournamentInsertRequest(
          title = title.trim(),
          mode = mode.trim(),
          entry_fee = entryFee,
          prize_pool = prizePool,
          max_slots = maxSlots,
          status = "upcoming",
          starts_at = startsAt?.trim()?.ifBlank { null },
        )
      )
      when (res) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(
              isMutating = false,
              tournaments = listOf(res.data) + it.tournaments,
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
          starts_at = startsAt?.trim()?.ifBlank { null },
        ),
      )
      when (res) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              tournaments = state.tournaments.map { if (it.id == tournamentId) res.data else it },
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

  fun updateTournamentStatus(tournamentId: String, newStatus: String) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      val res = adminStatsRepository.updateTournament(
        id = tournamentId,
        request = TournamentUpdateRequest(status = newStatus),
      )
      when (res) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              tournaments = state.tournaments.map { if (it.id == tournamentId) res.data else it },
              actionMessage = "Match marked as ${newStatus.uppercase()}.",
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isMutating = false, errorMessage = res.message) }
        }
      }
    }
  }

  fun deleteTournament(tournamentId: String) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.deleteTournament(tournamentId)) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              tournaments = state.tournaments.filterNot { it.id == tournamentId },
              actionMessage = "Match deleted.",
            )
          }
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
          _uiState.update {
            it.copy(
              viewingTournamentEntries = res.data,
              slotCountsByTournamentId = it.slotCountsByTournamentId + (tournament.id to res.data.size.toLong()),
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

  fun moderateWalletRequest(requestId: String, newStatus: String) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      _uiState.update { it.copy(isMutating = true, errorMessage = null, actionMessage = null) }
      when (val res = adminStatsRepository.updateWalletRequestStatus(requestId, newStatus)) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isMutating = false,
              walletRequests = state.walletRequests.map { if (it.id == requestId) res.data else it },
              actionMessage = "Request ${newStatus.lowercase()}.",
            )
          }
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

  fun saveHomeNotice(notice: String) {
    if (!_uiState.value.isAdminUnlocked) return
    viewModelScope.launch {
      sessionStore?.saveAdminNotice(notice)
      _uiState.update {
        it.copy(
          noticeBannerText = notice.trim().ifBlank { DEFAULT_HOME_NOTICE },
          actionMessage = "Home notice announcement updated.",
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
