package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.Notice
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.remote.RealtimeEvent
import com.example.data.repository.RepoResult
import com.example.data.repository.TournamentRepository
import com.example.ui.components.normalizeModeLabel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TeamSizeFilter(val label: String) {
  ALL("ALL (1V1 & 2V2)"),
  ONE_V_ONE("1V1"),
  TWO_V_TWO("2V2"),
}

data class MatchesUiState(
  val tournaments: List<Tournament> = emptyList(),
  val notices: List<Notice> = emptyList(),
  val selectedModeFilter: String? = null,
  val selectedTeamSizeFilter: TeamSizeFilter = TeamSizeFilter.ALL,
  val modeLobbyCounts: Map<String, Int> = emptyMap(),
  val currentPage: Int = 0,
  val totalCount: Long? = null,
  val hasMore: Boolean = false,
  val isLoading: Boolean = false,
  val isRefreshing: Boolean = false,
  val isLoadingMore: Boolean = false,
  val errorMessage: String? = null,
  val userEntriesByTournamentId: Map<String, TournamentEntry> = emptyMap(),
  val slotCountsByTournamentId: Map<String, Long> = emptyMap(),
  val selectedTournament: Tournament? = null,
  val selectedTournamentEntries: List<TournamentEntry> = emptyList(),
  val isLoadingDetails: Boolean = false,
  val isJoining: Boolean = false,
  val actionMessage: String? = null,
)

class MatchesViewModel(
  private val tournamentRepository: TournamentRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(MatchesUiState())
  val uiState: StateFlow<MatchesUiState> = _uiState.asStateFlow()

  private var currentUserId: String? = null

  fun loadInitial(userId: String?) {
    currentUserId = userId
    loadPage(page = 0, append = false, silent = false)
    loadNotices(silent = true)
    if (!userId.isNullOrBlank()) {
      loadUserEntries(userId)
    }
  }

  fun refresh(silent: Boolean = false) {
    if (!silent && _uiState.value.isRefreshing) return
    loadPage(page = 0, append = false, silent = silent, isManualRefresh = !silent)
    loadNotices(silent = true)
    currentUserId?.let { loadUserEntries(it) }
  }

  fun refreshMyMatches(silent: Boolean = true) {
    if (!silent && _uiState.value.isRefreshing) return
    loadPage(page = 0, append = false, silent = silent, isManualRefresh = !silent)
    currentUserId?.let { loadUserEntries(it) }
  }

  fun loadNotices(silent: Boolean = true) {
    viewModelScope.launch {
      when (val result = tournamentRepository.fetchNotices()) {
        is RepoResult.Success -> {
          val activeOnly = result.data.filter { it.active != false }
          _uiState.update { it.copy(notices = activeOnly) }
        }
        is RepoResult.Error -> {
          // Keep existing notices if the table is unavailable or transient error occurs
          if (!silent) Unit
        }
      }
    }
  }

  fun applyRealtimeEvent(event: RealtimeEvent) {
    when (event) {
      is RealtimeEvent.TournamentChanged -> applyRealtimeTournamentChange(event)
      is RealtimeEvent.NoticeChanged -> applyRealtimeNoticeChange(event)
      is RealtimeEvent.Reconnected -> refresh(silent = true)
      is RealtimeEvent.ProfileChanged -> Unit
    }
  }

  private fun applyRealtimeTournamentChange(event: RealtimeEvent.TournamentChanged) {
    val activeFilter = _uiState.value.selectedModeFilter
    _uiState.update { current ->
      val updatedList = when (event.eventType) {
        "DELETE" -> {
          val targetId = event.oldId ?: event.newRecord?.id
          if (targetId != null) current.tournaments.filterNot { it.id == targetId } else current.tournaments
        }
        "INSERT", "UPDATE" -> {
          val record = event.newRecord ?: return@update current
          val matchesFilter = tournamentRepository.matchesModeFilter(record, activeFilter)
          val exists = current.tournaments.any { it.id == record.id }
          when {
            exists && matchesFilter -> current.tournaments.map { if (it.id == record.id) record else it }
            exists && !matchesFilter -> current.tournaments.filterNot { it.id == record.id }
            !exists && matchesFilter -> listOf(record) + current.tournaments
            else -> current.tournaments
          }
        }
        else -> current.tournaments
      }

      val updatedSelected = when {
        event.eventType == "DELETE" && current.selectedTournament?.id == (event.oldId ?: event.newRecord?.id) -> null
        event.newRecord != null && current.selectedTournament?.id == event.newRecord.id -> event.newRecord
        else -> current.selectedTournament
      }

      val updatedCounts = if (activeFilter == null) {
        updatedList.groupingBy { normalizeModeLabel(it.mode) }.eachCount()
      } else {
        current.modeLobbyCounts
      }

      current.copy(
        tournaments = updatedList,
        selectedTournament = updatedSelected,
        modeLobbyCounts = updatedCounts,
      )
    }
    // Lightweight silent sync to reconcile authoritative ordering and slot counts
    loadPage(page = 0, append = false, silent = true)
  }

  private fun applyRealtimeNoticeChange(event: RealtimeEvent.NoticeChanged) {
    _uiState.update { current ->
      val updatedNotices = when (event.eventType) {
        "DELETE" -> {
          val targetId = event.oldId ?: event.newRecord?.id
          if (targetId != null) current.notices.filterNot { it.id == targetId } else current.notices
        }
        "INSERT", "UPDATE" -> {
          val record = event.newRecord ?: return@update current
          if (record.active == false) {
            current.notices.filterNot { it.id == record.id }
          } else if (current.notices.any { it.id == record.id }) {
            current.notices.map { if (it.id == record.id) record else it }
          } else {
            listOf(record) + current.notices
          }
        }
        else -> current.notices
      }
      current.copy(notices = updatedNotices)
    }
    loadNotices(silent = true)
  }

  fun selectModeFilter(mode: String?) {
    if (_uiState.value.selectedModeFilter == mode) {
      if (mode == null) {
        _uiState.update { it.copy(selectedTeamSizeFilter = TeamSizeFilter.ALL) }
      }
      return
    }
    _uiState.update {
      it.copy(
        selectedModeFilter = mode,
        selectedTeamSizeFilter = TeamSizeFilter.ALL,
      )
    }
    loadPage(page = 0, append = false)
  }

  fun selectTeamSizeFilter(teamSize: TeamSizeFilter) {
    _uiState.update { it.copy(selectedTeamSizeFilter = teamSize) }
  }

  fun loadNextPage() {
    val state = _uiState.value
    if (state.isLoading || state.isLoadingMore || !state.hasMore) return
    loadPage(page = state.currentPage + 1, append = true)
  }

  private fun loadPage(
    page: Int,
    append: Boolean,
    silent: Boolean = false,
    isManualRefresh: Boolean = false,
  ) {
    viewModelScope.launch {
      _uiState.update { current ->
        val showInitialSpinner = !append && !silent && !isManualRefresh && current.tournaments.isEmpty()
        current.copy(
          isLoading = showInitialSpinner,
          isRefreshing = isManualRefresh,
          isLoadingMore = append,
          errorMessage = if (silent) current.errorMessage else null,
        )
      }
      val mode = _uiState.value.selectedModeFilter
      when (val result = tournamentRepository.fetchTournamentsPage(page = page, modeFilter = mode)) {
        is RepoResult.Success -> {
          val pageData = result.data
          _uiState.update { current ->
            val merged = if (append) {
              (current.tournaments + pageData.items).distinctBy { it.id }
            } else {
              pageData.items
            }
            val updatedCounts = if (mode == null) {
              merged.groupingBy { normalizeModeLabel(it.mode) }.eachCount()
            } else {
              current.modeLobbyCounts + (normalizeModeLabel(mode) to (pageData.totalCount?.toInt() ?: merged.size))
            }
            current.copy(
              tournaments = merged,
              modeLobbyCounts = updatedCounts,
              currentPage = pageData.page,
              totalCount = pageData.totalCount,
              hasMore = pageData.hasMore,
              isLoading = false,
              isRefreshing = false,
              isLoadingMore = false,
            )
          }
          fetchSlotCountsForTournaments(pageData.items)
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              isLoading = false,
              isRefreshing = false,
              isLoadingMore = false,
              errorMessage = if (silent) it.errorMessage else result.message,
            )
          }
        }
      }
    }
  }

  private fun fetchSlotCountsForTournaments(items: List<Tournament>) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      val counts = coroutineScope {
        items.map { tournament ->
          async {
            when (val res = tournamentRepository.fetchFilledSlotsCount(tournament.id)) {
              is RepoResult.Success -> tournament.id to res.data
              is RepoResult.Error -> null
            }
          }
        }.awaitAll().filterNotNull().toMap()
      }
      if (counts.isNotEmpty()) {
        _uiState.update { current ->
          current.copy(slotCountsByTournamentId = current.slotCountsByTournamentId + counts)
        }
      }
    }
  }

  private fun loadUserEntries(userId: String) {
    viewModelScope.launch {
      when (val res = tournamentRepository.fetchUserEntries(userId)) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              userEntriesByTournamentId = res.data.associateBy { it.tournament_id }
            )
          }
        }
        is RepoResult.Error -> Unit
      }
    }
  }

  fun openTournamentDetails(tournament: Tournament) {
    _uiState.update {
      it.copy(
        selectedTournament = tournament,
        selectedTournamentEntries = emptyList(),
        isLoadingDetails = true,
        actionMessage = null,
      )
    }
    viewModelScope.launch {
      when (val res = tournamentRepository.fetchTournamentEntries(tournament.id)) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              selectedTournamentEntries = res.data,
              slotCountsByTournamentId = state.slotCountsByTournamentId + (tournament.id to res.data.size.toLong()),
              isLoadingDetails = false,
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { state ->
            state.copy(isLoadingDetails = false, actionMessage = res.message)
          }
        }
      }
    }
  }

  fun closeTournamentDetails() {
    _uiState.update { it.copy(selectedTournament = null, selectedTournamentEntries = emptyList()) }
  }

  fun joinSelectedTournament(desiredSlot: Int? = null) {
    val tournament = _uiState.value.selectedTournament ?: return
    val userId = currentUserId ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isJoining = true, actionMessage = null) }
      val nextSlot = desiredSlot ?: run {
        val taken = _uiState.value.selectedTournamentEntries.mapNotNull { it.slot_number }.toSet()
        (1..tournament.max_slots.coerceAtLeast(1)).firstOrNull { it !in taken }
      }
      when (val res = tournamentRepository.joinTournament(tournament.id, userId, nextSlot)) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            val updatedEntries = state.selectedTournamentEntries + res.data
            state.copy(
              isJoining = false,
              selectedTournamentEntries = updatedEntries,
              userEntriesByTournamentId = state.userEntriesByTournamentId + (tournament.id to res.data),
              slotCountsByTournamentId = state.slotCountsByTournamentId + (tournament.id to updatedEntries.size.toLong()),
              actionMessage = "Joined match! Assigned Slot #${res.data.slot_number ?: nextSlot ?: "-"}",
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isJoining = false, actionMessage = res.message) }
        }
      }
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(errorMessage = null, actionMessage = null) }
  }

  class Factory(private val tournamentRepository: TournamentRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MatchesViewModel(tournamentRepository) as T
    }
  }
}
