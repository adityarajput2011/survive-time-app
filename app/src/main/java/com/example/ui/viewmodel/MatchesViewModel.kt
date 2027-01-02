package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.SessionStore
import com.example.data.model.Notice
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.isActiveLobby
import com.example.data.model.isFreeMatch
import com.example.data.model.isUpcomingLobby
import com.example.data.remote.RealtimeEvent
import com.example.data.repository.RepoResult
import com.example.data.repository.TournamentRepository
import com.example.ui.components.formatCurrency
import com.example.ui.components.normalizeModeLabel
import com.example.ui.components.sortTournamentsChronologically
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
  val activeLobbyCount: Int = 0,
  val activeFreeLobbyCount: Int = 0,
  val modeBannerUrls: Map<String, String> = emptyMap(),
  val currentPage: Int = 0,
  val totalCount: Long? = null,
  val hasMore: Boolean = false,
  val isLoading: Boolean = false,
  val isRefreshing: Boolean = false,
  val isLoadingMore: Boolean = false,
  val isLoadingUserEntries: Boolean = false,
  val errorMessage: String? = null,
  val myMatchesError: String? = null,
  val userEntriesByTournamentId: Map<String, TournamentEntry> = emptyMap(),
  val joinedTournamentsById: Map<String, Tournament> = emptyMap(),
  val hiddenForMeIds: Set<String> = emptySet(),
  val slotCountsByTournamentId: Map<String, Long> = emptyMap(),
  val selectedTournament: Tournament? = null,
  val selectedTournamentEntries: List<TournamentEntry> = emptyList(),
  val isLoadingDetails: Boolean = false,
  val detailsError: String? = null,
  val confirmingJoinTournament: Tournament? = null,
  val joinSheetError: String? = null,
  val isJoining: Boolean = false,
  val actionMessage: String? = null,
) {
  val joinedTournamentIds: Set<String>
    get() = userEntriesByTournamentId.keys + hiddenForMeIds
}

fun computeRemainingBalanceAfterJoin(walletBalance: Double, entryFee: Double): Double {
  return walletBalance - entryFee.coerceAtLeast(0.0)
}

fun hasSufficientBalanceForJoin(walletBalance: Double, entryFee: Double): Boolean {
  return walletBalance + 1e-6 >= entryFee.coerceAtLeast(0.0)
}

class MatchesViewModel(
  private val tournamentRepository: TournamentRepository,
  private val sessionStore: SessionStore? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(MatchesUiState())
  val uiState: StateFlow<MatchesUiState> = _uiState.asStateFlow()

  private var currentUserId: String? = null
  private var currentProfileId: String? = null
  private var activeDetailsTournamentId: String? = null
  private var tournamentsPageJob: Job? = null
  private var detailsEpoch: Long = 0L
  private val userEntriesMutex = Mutex()
  private val detailsMutex = Mutex()
  private var cachedAllActiveTournaments: Map<String, Tournament> = emptyMap()
  private var hasLoadedUnfilteredFeed: Boolean = false

  private data class ComputedLobbyCounts(
    val modeLobbyCounts: Map<String, Int>,
    val activeLobbyCount: Int,
    val activeFreeLobbyCount: Int,
  )

  private fun recomputeLobbyCounts(
    current: MatchesUiState,
    tournaments: List<Tournament>,
    hiddenOrJoinedIds: Set<String>,
    modeFilter: String?,
  ): ComputedLobbyCounts {
    val hiddenLower = hiddenOrJoinedIds.map { it.trim().lowercase() }.toSet()
    val activeUnjoined = tournaments.filter {
      it.isUpcomingLobby() && it.resolvedId().lowercase() !in hiddenLower
    }
    return if (modeFilter == null) {
      hasLoadedUnfilteredFeed = true
      cachedAllActiveTournaments = tournaments
        .filter { it.isUpcomingLobby() && it.resolvedId().isNotBlank() }
        .associateBy { it.resolvedId() }
      ComputedLobbyCounts(
        modeLobbyCounts = activeUnjoined.groupingBy { normalizeModeLabel(it.mode) }.eachCount(),
        activeLobbyCount = activeUnjoined.size,
        activeFreeLobbyCount = activeUnjoined.count { it.isFreeMatch() },
      )
    } else {
      val modeKey = normalizeModeLabel(modeFilter)
      val modeCounts = current.modeLobbyCounts + (modeKey to activeUnjoined.size)
      if (hasLoadedUnfilteredFeed) {
        val cachedActiveUnjoined = cachedAllActiveTournaments.values.filter {
          it.isUpcomingLobby() && it.resolvedId().lowercase() !in hiddenLower
        }
        ComputedLobbyCounts(
          modeLobbyCounts = modeCounts,
          activeLobbyCount = cachedActiveUnjoined.size,
          activeFreeLobbyCount = cachedActiveUnjoined.count { it.isFreeMatch() },
        )
      } else {
        ComputedLobbyCounts(
          modeLobbyCounts = modeCounts,
          activeLobbyCount = activeUnjoined.size,
          activeFreeLobbyCount = activeUnjoined.count { it.isFreeMatch() },
        )
      }
    }
  }

  private fun candidateUserIds(): List<String> {
    return listOfNotNull(currentUserId, currentProfileId)
      .map { it.trim() }
      .filter { TournamentRepository.isValidUuid(it) }
      .distinct()
  }

  init {
    sessionStore?.let { store ->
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

  fun loadInitial(userId: String?, profileId: String? = null) {
    val cleanUserId = userId?.trim()?.takeIf { it.isNotBlank() }
    val cleanProfileId = profileId?.trim()?.takeIf { it.isNotBlank() }
    val previousUserId = currentUserId
    val previousProfileId = currentProfileId
    // Only clear user-scoped entries on actual account switch or explicit sign-out;
    // never wipe while auth/profile IDs are still hydrating from null.
    val switchedAccount =
      (previousUserId != null && cleanUserId != null && cleanUserId != previousUserId) ||
        (previousProfileId != null && cleanProfileId != null && cleanProfileId != previousProfileId)
    val signedOut = previousUserId != null && cleanUserId == null
    currentUserId = cleanUserId
    currentProfileId = cleanProfileId
    if (switchedAccount || signedOut) {
      _uiState.update {
        it.copy(
          userEntriesByTournamentId = emptyMap(),
          joinedTournamentsById = emptyMap(),
          hiddenForMeIds = emptySet(),
          selectedTournament = null,
          selectedTournamentEntries = emptyList(),
          myMatchesError = null,
          isLoadingUserEntries = false,
        )
      }
    }
    loadPage(page = 0, append = false, silent = false)
    loadNotices(silent = true)
    loadModeBanners(silent = true)
    val candidates = candidateUserIds()
    if (candidates.isNotEmpty()) {
      loadUserEntries(candidates.first(), candidates.getOrNull(1))
    }
  }

  fun refresh(silent: Boolean = false) {
    val candidates = candidateUserIds()
    if (candidates.isNotEmpty()) {
      loadUserEntries(candidates.first(), candidates.getOrNull(1))
    }
    if (!silent && _uiState.value.isRefreshing) return
    loadPage(page = 0, append = false, silent = silent, isManualRefresh = !silent)
    loadNotices(silent = true)
    loadModeBanners(silent = true)
  }

  fun loadModeBanners(silent: Boolean = true) {
    viewModelScope.launch {
      when (val result = tournamentRepository.fetchModeBanners()) {
        is RepoResult.Success -> {
          if (result.data.isNotEmpty()) {
            sessionStore?.saveModeBannerUrls(result.data)
            _uiState.update { it.copy(modeBannerUrls = it.modeBannerUrls + result.data) }
          }
        }
        is RepoResult.Error -> {
          if (!silent) Unit
        }
      }
    }
  }

  fun applyModeBannerUrl(modeKey: String, url: String) {
    val cleanKey = modeKey.trim().lowercase()
    val cleanUrl = url.trim()
    if (cleanKey.isBlank() || cleanUrl.isBlank()) return
    _uiState.update { it.copy(modeBannerUrls = it.modeBannerUrls + (cleanKey to cleanUrl)) }
  }

  fun refreshMyMatches(silent: Boolean = true) {
    val candidates = candidateUserIds()
    if (candidates.isEmpty()) {
      // Auth session is not hydrated yet — never wipe existing My Matches state here.
      runCatching {
        android.util.Log.w(
          "MatchesViewModel",
          "refreshMyMatches skipped clearing state: no authenticated user UUID ready yet"
        )
      }
      return
    }
    // Never prune or overwrite joinedTournamentIds/myMatches before the live Supabase read finishes.
    loadUserEntries(candidates.first(), candidates.getOrNull(1))
    if (!silent && _uiState.value.isRefreshing) return
    loadPage(page = 0, append = false, silent = silent, isManualRefresh = !silent)
  }

  fun onTournamentDeleted(tournamentId: String) {
    val cleanId = tournamentId.trim()
    val cleanLower = cleanId.lowercase()
    if (cleanId.isNotEmpty()) {
      cachedAllActiveTournaments = cachedAllActiveTournaments.filterKeys { !it.equals(cleanId, ignoreCase = true) }
      _uiState.update { current ->
        val updatedList = current.tournaments.filterNot { it.resolvedId().lowercase() == cleanLower }
        val updatedEntries = current.userEntriesByTournamentId.filterKeys { it.lowercase() != cleanLower }
        val updatedJoined = current.joinedTournamentsById.filterKeys { it.lowercase() != cleanLower }
        val updatedHidden = current.hiddenForMeIds.filterNot { it.lowercase() == cleanLower }.toSet()
        val updatedCounts = current.slotCountsByTournamentId.filterKeys { it.lowercase() != cleanLower }
        val updatedSelected = current.selectedTournament?.takeUnless { it.resolvedId().lowercase() == cleanLower }
        val computed = recomputeLobbyCounts(
          current = current,
          tournaments = updatedList,
          hiddenOrJoinedIds = updatedEntries.keys + updatedHidden,
          modeFilter = current.selectedModeFilter,
        )
        current.copy(
          tournaments = updatedList,
          userEntriesByTournamentId = updatedEntries,
          joinedTournamentsById = updatedJoined,
          hiddenForMeIds = updatedHidden,
          slotCountsByTournamentId = updatedCounts,
          selectedTournament = updatedSelected,
          selectedTournamentEntries = if (updatedSelected == null) emptyList() else current.selectedTournamentEntries,
          modeLobbyCounts = computed.modeLobbyCounts,
          activeLobbyCount = computed.activeLobbyCount,
          activeFreeLobbyCount = computed.activeFreeLobbyCount,
        )
      }
    }
    refresh(silent = true)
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
      is RealtimeEvent.ParticipantChanged -> applyRealtimeParticipantChange(event)
      is RealtimeEvent.Reconnected -> refresh(silent = true)
      is RealtimeEvent.ProfileChanged, is RealtimeEvent.WalletChanged, is RealtimeEvent.AdminDataChanged -> Unit
    }
  }

  private fun applyRealtimeParticipantChange(event: RealtimeEvent.ParticipantChanged) {
    val tid = event.tournamentId?.trim()?.takeIf { TournamentRepository.isValidUuid(it) }
    if (tid != null) {
      viewModelScope.launch {
        fetchSlotCountsForIdsSync(listOf(tid))
      }
      if (activeDetailsTournamentId == tid) {
        refreshSelectedTournamentDetails(tid)
      }
    }
    val candidates = candidateUserIds()
    val affectsCurrentUser = event.eventType == "DELETE" ||
      event.entry == null ||
      (candidates.isNotEmpty() && event.entry.matchesAnyUserId(candidates))
    if (affectsCurrentUser && candidates.isNotEmpty()) {
      loadUserEntries(candidates.first(), candidates.getOrNull(1))
    }
  }

  private fun applyRealtimeTournamentChange(event: RealtimeEvent.TournamentChanged) {
    val activeFilter = _uiState.value.selectedModeFilter
    _uiState.update { current ->
      val deletedIdLower = if (event.eventType == "DELETE") {
        (event.oldId ?: event.newRecord?.id)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
      } else {
        null
      }

      val updatedList = when (event.eventType) {
        "DELETE" -> {
          if (deletedIdLower != null) {
            cachedAllActiveTournaments = cachedAllActiveTournaments.filterKeys { it.lowercase() != deletedIdLower }
            current.tournaments.filterNot { it.resolvedId().lowercase() == deletedIdLower }
          } else {
            current.tournaments
          }
        }
        "INSERT", "UPDATE" -> {
          val record = event.newRecord ?: return@update current
          val isUpcoming = record.isUpcomingLobby()
          val rid = record.resolvedId()
          if (rid.isNotBlank()) {
            cachedAllActiveTournaments = if (isUpcoming) {
              cachedAllActiveTournaments + (rid to record)
            } else {
              cachedAllActiveTournaments.filterKeys { !it.equals(rid, ignoreCase = true) }
            }
          }
          val matchesFilter = isUpcoming && tournamentRepository.matchesModeFilter(record, activeFilter)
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
        deletedIdLower != null && current.selectedTournament?.resolvedId()?.lowercase() == deletedIdLower -> null
        event.newRecord != null && current.selectedTournament?.id == event.newRecord.id -> event.newRecord
        else -> current.selectedTournament
      }

      val updatedEntries = if (deletedIdLower != null) {
        current.userEntriesByTournamentId.filterKeys { it.lowercase() != deletedIdLower }
      } else {
        current.userEntriesByTournamentId
      }

      val updatedHidden = if (deletedIdLower != null) {
        current.hiddenForMeIds.filterNot { it.lowercase() == deletedIdLower }.toSet()
      } else {
        current.hiddenForMeIds
      }

      val updatedJoinedMap = when (event.eventType) {
        "DELETE" -> {
          if (deletedIdLower != null) {
            current.joinedTournamentsById.filterKeys { it.lowercase() != deletedIdLower }
          } else {
            current.joinedTournamentsById
          }
        }
        "INSERT", "UPDATE" -> {
          val record = event.newRecord ?: return@update current
          val rid = record.resolvedId()
          if (updatedEntries.keys.any { it.equals(rid, ignoreCase = true) } ||
            current.joinedTournamentsById.keys.any { it.equals(rid, ignoreCase = true) }
          ) {
            current.joinedTournamentsById.filterKeys { !it.equals(rid, ignoreCase = true) } + (rid to record)
          } else {
            current.joinedTournamentsById
          }
        }
        else -> current.joinedTournamentsById
      }

      val computed = recomputeLobbyCounts(
        current = current,
        tournaments = updatedList,
        hiddenOrJoinedIds = updatedEntries.keys + updatedHidden,
        modeFilter = activeFilter,
      )

      val updatedSlotCounts = if (deletedIdLower != null) {
        current.slotCountsByTournamentId.filterKeys { it.lowercase() != deletedIdLower }
      } else {
        current.slotCountsByTournamentId
      }

      current.copy(
        tournaments = sortTournamentsChronologically(updatedList),
        userEntriesByTournamentId = updatedEntries,
        joinedTournamentsById = updatedJoinedMap,
        hiddenForMeIds = updatedHidden,
        selectedTournament = updatedSelected,
        selectedTournamentEntries = if (updatedSelected == null) emptyList() else current.selectedTournamentEntries,
        modeLobbyCounts = computed.modeLobbyCounts,
        activeLobbyCount = computed.activeLobbyCount,
        activeFreeLobbyCount = computed.activeFreeLobbyCount,
        slotCountsByTournamentId = updatedSlotCounts,
      )
    }
    // Lightweight silent sync to reconcile authoritative ordering and slot counts
    loadPage(page = 0, append = false, silent = true)
    if (event.eventType == "DELETE") {
      val candidates = candidateUserIds()
      if (candidates.isNotEmpty()) {
        loadUserEntries(candidates.first(), candidates.getOrNull(1))
      }
    }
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
    if (!append) {
      tournamentsPageJob?.cancel()
    }
    tournamentsPageJob = viewModelScope.launch {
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
          val normalizedPageItems = pageData.items.map { item ->
            val resolved = item.resolvedId()
            if (resolved.isNotBlank() && item.id != resolved) item.copy(id = resolved) else item
          }
          _uiState.update { current ->
            val merged = sortTournamentsChronologically(
              if (append) {
                (current.tournaments + normalizedPageItems).distinctBy { it.resolvedId().ifBlank { it.title } }
              } else {
                normalizedPageItems
              }
            )
            val updatedJoinedMap = current.joinedTournamentsById + merged
              .filter {
                val tid = it.resolvedId()
                tid.isNotBlank() && current.userEntriesByTournamentId.keys.any { k -> k.equals(tid, ignoreCase = true) }
              }
              .associateBy { it.resolvedId() }
            val computed = recomputeLobbyCounts(
              current = current,
              tournaments = merged,
              hiddenOrJoinedIds = current.userEntriesByTournamentId.keys + current.hiddenForMeIds,
              modeFilter = mode,
            )
            current.copy(
              tournaments = merged,
              joinedTournamentsById = updatedJoinedMap,
              modeLobbyCounts = computed.modeLobbyCounts,
              activeLobbyCount = computed.activeLobbyCount,
              activeFreeLobbyCount = computed.activeFreeLobbyCount,
              currentPage = pageData.page,
              totalCount = pageData.totalCount,
              hasMore = pageData.hasMore,
              isLoading = false,
              isRefreshing = false,
              isLoadingMore = false,
            )
          }
          fetchSlotCountsForTournaments(normalizedPageItems)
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
    val validIds = items.mapNotNull { TournamentRepository.resolveValidTournamentId(it) }.distinct()
    if (validIds.isEmpty()) return
    viewModelScope.launch {
      fetchSlotCountsForIdsSync(validIds)
    }
  }

  private suspend fun fetchSlotCountsForIdsSync(validIds: List<String>) {
    if (validIds.isEmpty()) return
    when (val res = tournamentRepository.fetchJoinedCountsByTournamentIds(validIds)) {
      is RepoResult.Success -> {
        val rawCounts = res.data
        if (rawCounts.isNotEmpty()) {
          _uiState.update { current ->
            val adjustedCounts = rawCounts.mapValues { (tid, count) ->
              val hasUserEntry = current.userEntriesByTournamentId.keys.any { it.equals(tid, ignoreCase = true) }
              val selectedCount = if (current.selectedTournament?.resolvedId()?.equals(tid, ignoreCase = true) == true) {
                current.selectedTournamentEntries.size
              } else {
                0
              }
              val floor = maxOf(if (hasUserEntry) 1 else 0, selectedCount)
              maxOf(count, floor.toLong())
            }
            val updatedKeysLower = adjustedCounts.keys.map { it.lowercase() }.toSet()
            val mergedCounts = current.slotCountsByTournamentId
              .filterKeys { it.lowercase() !in updatedKeysLower } + adjustedCounts
            current.copy(
              slotCountsByTournamentId = mergedCounts,
            )
          }
        }
      }
      is RepoResult.Error -> {
        runCatching {
          android.util.Log.e(
            "MatchesViewModel",
            "fetchSlotCountsForIdsSync failed for ${validIds.size} tournaments: ${res.message}"
          )
        }
      }
    }
  }

  private fun loadUserEntries(userId: String, profileId: String? = currentProfileId) {
    val cleanUserId = userId.trim()
    if (!TournamentRepository.isValidUuid(cleanUserId)) return
    viewModelScope.launch {
      loadUserEntriesSync(cleanUserId, profileId)
    }
  }

  private suspend fun loadUserEntriesSync(
    cleanUserId: String,
    profileId: String? = currentProfileId,
  ) {
    if (!TournamentRepository.isValidUuid(cleanUserId)) {
      runCatching {
        android.util.Log.w(
          "MatchesViewModel",
          "loadUserEntriesSync skipped: invalid user UUID '$cleanUserId'"
        )
      }
      return
    }
    userEntriesMutex.withLock {
      _uiState.update { it.copy(isLoadingUserEntries = true) }
      try {
        val candidates = (candidateUserIds() + listOfNotNull(cleanUserId, profileId?.trim()))
          .filter { TournamentRepository.isValidUuid(it) }
          .distinct()
        var fetchedRows: List<TournamentEntry>? = null
        var readError: String? = null
        var rpcError: String? = null
        var rpcAttempted = false
        var rpcSucceeded = false

        when (val res = tournamentRepository.fetchUserEntries(cleanUserId, profileId)) {
          is RepoResult.Success -> {
            fetchedRows = res.data
          }
          is RepoResult.Error -> {
            readError = res.message
            runCatching {
              android.util.Log.e(
                "MatchesViewModel",
                "loadUserEntriesSync primary SELECT failed for user=$cleanUserId: ${res.message}"
              )
            }
          }
        }

        // If direct table SELECT failed OR returned empty (e.g. RLS returning 200 OK []),
        // check via SECURITY DEFINER `get_tournament_participants` RPC so joined rows are never hidden.
        if (fetchedRows.isNullOrEmpty()) {
          val knownIds = (
            _uiState.value.tournaments.mapNotNull { TournamentRepository.resolveValidTournamentId(it) } +
              cachedAllActiveTournaments.keys +
              _uiState.value.joinedTournamentsById.keys +
              _uiState.value.userEntriesByTournamentId.keys +
              listOfNotNull(_uiState.value.selectedTournament?.resolvedId())
            ).filter { TournamentRepository.isValidUuid(it) }
            .distinctBy { it.lowercase() }
            .take(30)
          if (knownIds.isNotEmpty()) {
            rpcAttempted = true
            when (val rpcRes = tournamentRepository.fetchParticipantsViaRpcForIds(knownIds)) {
              is RepoResult.Success -> {
                rpcSucceeded = true
                val allRpcRows = rpcRes.data.values.flatten()
                fetchedRows = allRpcRows.filter { it.matchesAnyUserId(candidates) }
                val rpcCounts = TournamentRepository.countUniqueParticipantsByTournament(allRpcRows)
                if (rpcCounts.isNotEmpty()) {
                  _uiState.update { state ->
                    val mapped = knownIds.associateWith { id -> rpcCounts[id.lowercase()] ?: 0L }
                    val updatedKeysLower = mapped.keys.map { it.lowercase() }.toSet()
                    state.copy(
                      slotCountsByTournamentId = state.slotCountsByTournamentId
                        .filterKeys { it.lowercase() !in updatedKeysLower } + mapped
                    )
                  }
                }
              }
              is RepoResult.Error -> {
                rpcError = rpcRes.message
                runCatching {
                  android.util.Log.e(
                    "MatchesViewModel",
                    "loadUserEntriesSync RPC fallback also failed: ${rpcRes.message}"
                  )
                }
              }
            }
          }
        }

        val resolvedRows = fetchedRows
        if (resolvedRows == null) {
          val combinedError = listOfNotNull(
            readError?.let { "SELECT: $it" },
            rpcError?.let { "RPC: $it" },
          ).joinToString(" | ").ifBlank {
            "Could not load joined matches from tournament_participants."
          }
          runCatching {
            android.util.Log.e(
              "MatchesViewModel",
              "loadUserEntriesSync preserving existing state after read failure: $combinedError"
            )
          }
          _uiState.update {
            it.copy(
              isLoadingUserEntries = false,
              myMatchesError = "Could not sync My Matches: $combinedError",
            )
          }
          return@withLock
        }

        val fetchedMap = resolvedRows
          .filter { TournamentRepository.isValidUuid(it.tournament_id) }
          .associateBy { TournamentRepository.normalizeUuid(it.tournament_id) }
        val joinedIds = fetchedMap.keys.distinct()

        if (joinedIds.isEmpty()) {
          // Only clear existing My Matches state when the live reads actually succeeded with NO errors.
          val hasAnyReadError = readError != null || (rpcAttempted && !rpcSucceeded)
          if (hasAnyReadError) {
            val combinedError = listOfNotNull(
              readError?.let { "SELECT: $it" },
              rpcError?.let { "RPC: $it" },
            ).joinToString(" | ").ifBlank { "Participant read failed." }
            runCatching {
              android.util.Log.w(
                "MatchesViewModel",
                "loadUserEntriesSync keeping existing My Matches state because a read errored: $combinedError"
              )
            }
            _uiState.update {
              it.copy(
                isLoadingUserEntries = false,
                myMatchesError = "Could not verify joined matches: $combinedError",
              )
            }
            return@withLock
          }

          _uiState.update { state ->
            val computed = recomputeLobbyCounts(
              current = state,
              tournaments = state.tournaments,
              hiddenOrJoinedIds = emptySet(),
              modeFilter = state.selectedModeFilter,
            )
            state.copy(
              userEntriesByTournamentId = emptyMap(),
              joinedTournamentsById = emptyMap(),
              hiddenForMeIds = emptySet(),
              isLoadingUserEntries = false,
              myMatchesError = null,
              modeLobbyCounts = computed.modeLobbyCounts,
              activeLobbyCount = computed.activeLobbyCount,
              activeFreeLobbyCount = computed.activeFreeLobbyCount,
            )
          }
          return@withLock
        }

        when (val tRes = tournamentRepository.fetchTournamentsByIds(joinedIds)) {
          is RepoResult.Success -> {
            // Strictly replace joinedTournamentsById and prune orphan entries confirmed missing from live tournaments table.
            val liveById = tRes.data.mapNotNull { item ->
              TournamentRepository.resolveValidTournamentId(item)?.let { tid ->
                val normTid = TournamentRepository.normalizeUuid(tid)
                val normalized = if (item.id == normTid) item else item.copy(id = normTid)
                normTid to normalized
              }
            }.toMap()
            val liveKeysLower = liveById.keys
            val liveEntries = fetchedMap.filterKeys { it in liveKeysLower }
            val orphanIds = fetchedMap.keys.filter { it !in liveKeysLower }
            if (orphanIds.isNotEmpty()) {
              runCatching {
                android.util.Log.w(
                  "MatchesViewModel",
                  "loadUserEntriesSync skipped ${orphanIds.size} orphan participant row(s) missing from public.tournaments: $orphanIds"
                )
              }
            }
            val liveHidden = liveEntries.keys

            _uiState.update { state ->
              val computed = recomputeLobbyCounts(
                current = state,
                tournaments = state.tournaments,
                hiddenOrJoinedIds = liveHidden,
                modeFilter = state.selectedModeFilter,
              )
              state.copy(
                userEntriesByTournamentId = liveEntries,
                joinedTournamentsById = liveById,
                hiddenForMeIds = liveHidden,
                isLoadingUserEntries = false,
                myMatchesError = null,
                modeLobbyCounts = computed.modeLobbyCounts,
                activeLobbyCount = computed.activeLobbyCount,
                activeFreeLobbyCount = computed.activeFreeLobbyCount,
              )
            }
            val validLiveIds = liveById.keys.toList()
            if (validLiveIds.isNotEmpty()) {
              fetchSlotCountsForIdsSync(validLiveIds)
            }
          }
          is RepoResult.Error -> {
            runCatching {
              android.util.Log.e(
                "MatchesViewModel",
                "loadUserEntriesSync fetchTournamentsByIds failed: ${tRes.message}; preserving existing My Matches state"
              )
            }
            // Never drop joined matches on a transient fetchTournamentsByIds error.
            _uiState.update { state ->
              state.copy(
                isLoadingUserEntries = false,
                myMatchesError = "Could not load match details for your joined entries: ${tRes.message}",
              )
            }
          }
        }
      } finally {
        _uiState.update { state ->
          if (state.isLoadingUserEntries) state.copy(isLoadingUserEntries = false) else state
        }
      }
    }
  }

  fun openTournamentDetails(tournament: Tournament) {
    val cleanTournamentId = TournamentRepository.resolveValidTournamentId(tournament)
    if (cleanTournamentId == null) {
      runCatching {
        android.util.Log.e(
          "MatchesViewModel",
          "openTournamentDetails blocked: missing/invalid tournament id in $tournament"
        )
      }
      _uiState.update {
        it.copy(actionMessage = "Unable to open match details: missing or invalid tournament ID. Pull to refresh.")
      }
      return
    }
    val normalized = if (tournament.id == cleanTournamentId) tournament else tournament.copy(id = cleanTournamentId)
    val sameTournament = _uiState.value.selectedTournament?.resolvedId() == cleanTournamentId
    _uiState.update {
      it.copy(
        selectedTournament = normalized,
        selectedTournamentEntries = if (sameTournament) it.selectedTournamentEntries else emptyList(),
        isLoadingDetails = true,
        detailsError = null,
        actionMessage = null,
      )
    }
    refreshSelectedTournamentDetails(cleanTournamentId)
  }

  fun ensureTournamentDetailsLoaded(tournamentId: String) {
    val cleanTournamentId = tournamentId.trim()
    if (!TournamentRepository.isValidUuid(cleanTournamentId)) return
    if (activeDetailsTournamentId == cleanTournamentId && _uiState.value.isLoadingDetails) return
    refreshSelectedTournamentDetails(cleanTournamentId)
  }

  fun refreshSelectedTournamentDetails(tournamentId: String) {
    val cleanTournamentId = tournamentId.trim()
    if (!TournamentRepository.isValidUuid(cleanTournamentId)) {
      _uiState.update { it.copy(isLoadingDetails = false, detailsError = "Invalid tournament ID.") }
      return
    }
    activeDetailsTournamentId = cleanTournamentId
    detailsEpoch += 1L
    _uiState.update {
      it.copy(
        isLoadingDetails = true,
        detailsError = null,
      )
    }
    viewModelScope.launch {
      refreshSelectedTournamentEntriesSync(cleanTournamentId)
    }
  }

  private suspend fun refreshSelectedTournamentEntriesSync(cleanTournamentId: String) {
    if (!TournamentRepository.isValidUuid(cleanTournamentId)) {
      _uiState.update { it.copy(isLoadingDetails = false, detailsError = "Invalid tournament ID.") }
      return
    }
    detailsMutex.withLock {
      val epochAtStart = detailsEpoch
      val (tournamentRes, entriesRes) = coroutineScope {
        val tJob = async { tournamentRepository.fetchTournamentById(cleanTournamentId) }
        val eJob = async { tournamentRepository.fetchTournamentEntries(cleanTournamentId) }
        tJob.await() to eJob.await()
      }

      if (activeDetailsTournamentId != cleanTournamentId && _uiState.value.selectedTournament?.resolvedId() != cleanTournamentId) {
        return
      }
      if (epochAtStart != detailsEpoch && activeDetailsTournamentId != cleanTournamentId) {
        return
      }

      when (entriesRes) {
        is RepoResult.Success -> {
          val normTid = TournamentRepository.normalizeUuid(cleanTournamentId)
          val candidates = candidateUserIds().map { TournamentRepository.normalizeUuid(it) }.filter { it.isNotEmpty() }
          val sortedEntries = entriesRes.data.sortedWith(
            compareBy<TournamentEntry>({ it.slot_number ?: Int.MAX_VALUE }, { it.created_at ?: "" }, { it.id })
          )
          val liveCount = sortedEntries.size
          val matchedUserParticipant = if (candidates.isNotEmpty()) {
            sortedEntries.firstOrNull { it.matchesAnyUserId(candidates) }
          } else {
            null
          }

          _uiState.update { state ->
            val baseTournament = (tournamentRes as? RepoResult.Success)?.data
              ?: state.selectedTournament?.takeIf { TournamentRepository.normalizeUuid(it.resolvedId()) == normTid }
            val updatedSelected = if (TournamentRepository.normalizeUuid(state.selectedTournament?.resolvedId()) == normTid) {
              baseTournament ?: state.selectedTournament
            } else {
              state.selectedTournament
            }
            val updatedList = state.tournaments.map { item ->
              if (TournamentRepository.normalizeUuid(item.resolvedId()) == normTid) {
                baseTournament ?: item
              } else {
                item
              }
            }
            val updatedUserEntries = when {
              matchedUserParticipant != null ->
                state.userEntriesByTournamentId.filterKeys { TournamentRepository.normalizeUuid(it) != normTid } +
                  (normTid to matchedUserParticipant)
              candidates.isNotEmpty() ->
                state.userEntriesByTournamentId.filterKeys { TournamentRepository.normalizeUuid(it) != normTid }
              else -> state.userEntriesByTournamentId
            }
            val updatedJoinedMap = when {
              matchedUserParticipant != null && baseTournament != null ->
                state.joinedTournamentsById.filterKeys { TournamentRepository.normalizeUuid(it) != normTid } +
                  (normTid to baseTournament)
              candidates.isNotEmpty() && matchedUserParticipant == null ->
                state.joinedTournamentsById.filterKeys { TournamentRepository.normalizeUuid(it) != normTid }
              else -> state.joinedTournamentsById
            }
            val computed = recomputeLobbyCounts(
              current = state,
              tournaments = updatedList,
              hiddenOrJoinedIds = updatedUserEntries.keys + state.hiddenForMeIds,
              modeFilter = state.selectedModeFilter,
            )
            val updatedSlotCounts = state.slotCountsByTournamentId
              .filterKeys { !it.equals(cleanTournamentId, ignoreCase = true) } +
              (cleanTournamentId to liveCount.toLong())

            state.copy(
              tournaments = updatedList,
              selectedTournament = updatedSelected,
              selectedTournamentEntries = if (state.selectedTournament?.resolvedId()?.equals(cleanTournamentId, ignoreCase = true) == true) {
                sortedEntries
              } else {
                state.selectedTournamentEntries
              },
              userEntriesByTournamentId = updatedUserEntries,
              joinedTournamentsById = updatedJoinedMap,
              modeLobbyCounts = computed.modeLobbyCounts,
              activeLobbyCount = computed.activeLobbyCount,
              activeFreeLobbyCount = computed.activeFreeLobbyCount,
              slotCountsByTournamentId = updatedSlotCounts,
              isLoadingDetails = false,
              detailsError = null,
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { state ->
            // Preserve latest fetched tournament row if available, NEVER overwrite slot counts to 0 on error
            val freshTournament = (tournamentRes as? RepoResult.Success)?.data
            val updatedSelected = if (freshTournament != null && state.selectedTournament?.resolvedId() == cleanTournamentId) {
              freshTournament
            } else {
              state.selectedTournament
            }
            state.copy(
              selectedTournament = updatedSelected,
              isLoadingDetails = false,
              detailsError = entriesRes.message,
            )
          }
        }
      }
    }
  }

  private suspend fun refreshTournamentsPageSync(mode: String?) {
    when (val result = tournamentRepository.fetchTournamentsPage(page = 0, modeFilter = mode)) {
      is RepoResult.Success -> {
        val pageData = result.data
        val normalizedPageItems = pageData.items.map { item ->
          val resolved = item.resolvedId()
          if (resolved.isNotBlank() && item.id != resolved) item.copy(id = resolved) else item
        }
        _uiState.update { current ->
          val merged = sortTournamentsChronologically(normalizedPageItems)
          val updatedJoinedMap = current.joinedTournamentsById + merged
            .filter {
              val tid = it.resolvedId()
              tid.isNotBlank() && current.userEntriesByTournamentId.keys.any { k -> k.equals(tid, ignoreCase = true) }
            }
            .associateBy { it.resolvedId() }
          val computed = recomputeLobbyCounts(
            current = current,
            tournaments = merged,
            hiddenOrJoinedIds = current.userEntriesByTournamentId.keys + current.hiddenForMeIds,
            modeFilter = mode,
          )
          current.copy(
            tournaments = merged,
            joinedTournamentsById = updatedJoinedMap,
            modeLobbyCounts = computed.modeLobbyCounts,
            activeLobbyCount = computed.activeLobbyCount,
            activeFreeLobbyCount = computed.activeFreeLobbyCount,
            currentPage = pageData.page,
            totalCount = pageData.totalCount,
            hasMore = pageData.hasMore,
          )
        }
        val validIds = normalizedPageItems.mapNotNull { TournamentRepository.resolveValidTournamentId(it) }.distinct()
        fetchSlotCountsForIdsSync(validIds)
      }
      is RepoResult.Error -> Unit
    }
  }

  fun closeTournamentDetails() {
    activeDetailsTournamentId = null
    _uiState.update {
      it.copy(
        selectedTournament = null,
        selectedTournamentEntries = emptyList(),
        isLoadingDetails = false,
        detailsError = null,
        confirmingJoinTournament = if (it.isJoining) it.confirmingJoinTournament else null,
        joinSheetError = null,
        actionMessage = null,
      )
    }
  }

  fun openConfirmJoinSheet(tournament: Tournament) {
    val cleanTournamentId = TournamentRepository.resolveValidTournamentId(tournament)
    if (cleanTournamentId == null) {
      runCatching {
        android.util.Log.e(
          "MatchesViewModel",
          "openConfirmJoinSheet blocked: missing/invalid tournament id in $tournament"
        )
      }
      _uiState.update {
        it.copy(
          actionMessage = "Unable to join: tournament ID is missing or invalid. Refresh matches and try again."
        )
      }
      return
    }
    val normalized = if (tournament.id == cleanTournamentId) tournament else tournament.copy(id = cleanTournamentId)
    val state = _uiState.value
    val alreadyJoined = state.userEntriesByTournamentId.keys.any { it.equals(cleanTournamentId, ignoreCase = true) }
    val filled = TournamentRepository.findSlotCount(state.slotCountsByTournamentId, cleanTournamentId)?.toInt() ?: 0
    val isFull = normalized.max_slots > 0 && filled >= normalized.max_slots
    val isClosed = !normalized.isActiveLobby()

    if (alreadyJoined || isFull || isClosed) {
      openTournamentDetails(normalized)
      return
    }

    _uiState.update {
      it.copy(
        confirmingJoinTournament = normalized,
        joinSheetError = null,
        actionMessage = null,
      )
    }
  }

  fun closeConfirmJoinSheet() {
    if (_uiState.value.isJoining) return
    _uiState.update {
      it.copy(
        confirmingJoinTournament = null,
        joinSheetError = null,
      )
    }
  }

  fun joinTournamentFromConfirmSheet(
    walletBalance: Double,
    onSyncAfterJoin: suspend (joinedTournament: Tournament, remainingBalance: Double) -> Unit = { _, _ -> },
  ) {
    val snapshot = _uiState.value
    if (snapshot.isJoining) return
    val rawTournament = snapshot.confirmingJoinTournament ?: snapshot.selectedTournament ?: return
    val cleanTournamentId = TournamentRepository.resolveValidTournamentId(
      tournament = rawTournament,
      fallbackId = snapshot.selectedTournament?.resolvedId(),
    )
    if (cleanTournamentId == null) {
      runCatching {
        android.util.Log.e(
          "MatchesViewModel",
          "joinTournamentFromConfirmSheet blocked: missing/invalid tournament id in tournament=$rawTournament, selected=${snapshot.selectedTournament}"
        )
      }
      _uiState.update {
        it.copy(
          joinSheetError = "Unable to join: tournament ID is missing or invalid. Please refresh matches and try again."
        )
      }
      return
    }
    val tournament = if (rawTournament.id == cleanTournamentId) {
      rawTournament
    } else {
      rawTournament.copy(id = cleanTournamentId)
    }

    val cleanUserId = currentUserId?.trim()
    if (cleanUserId.isNullOrBlank() || !TournamentRepository.isValidUuid(cleanUserId)) {
      runCatching {
        android.util.Log.e(
          "MatchesViewModel",
          "joinTournamentFromConfirmSheet blocked: missing/invalid currentUserId='$currentUserId'"
        )
      }
      _uiState.update {
        it.copy(joinSheetError = "Please sign in again to join this tournament.")
      }
      return
    }
    if (snapshot.userEntriesByTournamentId.keys.any { it.equals(cleanTournamentId, ignoreCase = true) }) {
      _uiState.update {
        it.copy(
          confirmingJoinTournament = null,
          joinSheetError = null,
          actionMessage = "You are already enrolled in this match.",
        )
      }
      return
    }

    val liveFilled = TournamentRepository.findSlotCount(snapshot.slotCountsByTournamentId, cleanTournamentId)?.toInt() ?: 0
    if (tournament.max_slots > 0 && liveFilled >= tournament.max_slots) {
      _uiState.update {
        it.copy(
          joinSheetError = "SLOT FULL ($liveFilled/${tournament.max_slots} slots joined)."
        )
      }
      return
    }

    val entryFee = tournament.entry_fee.coerceAtLeast(0.0)
    if (!hasSufficientBalanceForJoin(walletBalance, entryFee)) {
      _uiState.update {
        it.copy(
          joinSheetError = "Insufficient wallet balance (${formatCurrency(walletBalance)} available, ${formatCurrency(entryFee)} required). Add money in My Wallet."
        )
      }
      return
    }

    _uiState.update {
      it.copy(
        isJoining = true,
        joinSheetError = null,
        actionMessage = null,
      )
    }

    viewModelScope.launch {
      val nextSlot = if (_uiState.value.selectedTournament?.resolvedId() == cleanTournamentId) {
        val taken = _uiState.value.selectedTournamentEntries.mapNotNull { it.slot_number }.toSet()
        if (taken.isNotEmpty()) {
          (1..tournament.max_slots.coerceAtLeast(1)).firstOrNull { it !in taken }
        } else {
          null
        }
      } else {
        null
      }

      when (
        val res = tournamentRepository.joinTournament(
          tournamentId = cleanTournamentId,
          userId = cleanUserId,
          entryFee = entryFee,
          slotNumber = nextSlot,
        )
      ) {
        is RepoResult.Success -> {
          val joinedEntry = res.data
          val normTournamentId = TournamentRepository.normalizeUuid(cleanTournamentId)
          val normUserId = TournamentRepository.normalizeUuid(cleanUserId)
          val normProfileId = currentProfileId?.let { TournamentRepository.normalizeUuid(it) }?.takeIf { it.isNotEmpty() }
          val normRpcUserId = TournamentRepository.normalizeUuid(joinedEntry.resolvedUserId())
          val candidates = (candidateUserIds() + listOfNotNull(normUserId, normProfileId, normRpcUserId))
            .map { TournamentRepository.normalizeUuid(it) }
            .filter { TournamentRepository.isValidUuid(it) }
            .distinct()
          val remainingBalance = computeRemainingBalanceAfterJoin(walletBalance, entryFee).coerceAtLeast(0.0)
          detailsEpoch += 1L
          tournamentsPageJob?.cancel()

          // Refetch authoritative live tournaments, tournament_participants (for all cards & auth.uid()),
          // profile, and wallet balance directly from Supabase without swallowing errors.
          var syncError: String? = null
          coroutineScope {
            val walletProfileJob = async {
              try {
                onSyncAfterJoin(tournament, remainingBalance)
              } catch (e: Exception) {
                runCatching { android.util.Log.e("MatchesViewModel", "onSyncAfterJoin failed", e) }
                syncError = syncError ?: (e.localizedMessage ?: "Wallet refresh failed.")
              }
            }
            val userEntriesJob = async {
              try {
                loadUserEntriesSync(
                  cleanUserId = normUserId,
                  profileId = normProfileId,
                )
              } catch (e: Exception) {
                runCatching { android.util.Log.e("MatchesViewModel", "loadUserEntriesSync failed after join", e) }
                syncError = syncError ?: (e.localizedMessage ?: "Could not verify joined match.")
              }
            }
            val feedJob = async {
              try {
                refreshTournamentsPageSync(_uiState.value.selectedModeFilter)
              } catch (e: Exception) {
                runCatching { android.util.Log.e("MatchesViewModel", "refreshTournamentsPageSync failed after join", e) }
                syncError = syncError ?: (e.localizedMessage ?: "Could not refresh tournaments list.")
              }
            }
            val detailJob = async {
              if (TournamentRepository.normalizeUuid(_uiState.value.selectedTournament?.resolvedId()) == normTournamentId) {
                try {
                  refreshSelectedTournamentEntriesSync(normTournamentId)
                } catch (e: Exception) {
                  runCatching { android.util.Log.e("MatchesViewModel", "refreshSelectedTournamentEntriesSync failed", e) }
                  syncError = syncError ?: (e.localizedMessage ?: "Could not refresh match roster.")
                }
              }
            }
            walletProfileJob.await()
            userEntriesJob.await()
            feedJob.await()
            detailJob.await()
          }

          // Re-fetch slot counts explicitly for the joined match and all known cards.
          val allIdsToRefresh = (
            _uiState.value.tournaments.mapNotNull { TournamentRepository.resolveValidTournamentId(it) } +
              _uiState.value.joinedTournamentsById.keys +
              listOf(normTournamentId)
            ).map { TournamentRepository.normalizeUuid(it) }.filter { it.isNotEmpty() }.distinct()
          fetchSlotCountsForIdsSync(allIdsToRefresh)

          // Verify the row actually landed in public.tournament_participants (never show fake "Joined" success).
          val liveUserEntry = _uiState.value.userEntriesByTournamentId.entries
            .firstOrNull { TournamentRepository.normalizeUuid(it.key) == normTournamentId }?.value
          var verifyRows: List<TournamentEntry>? = null
          var verifyMatchIndex = -1
          val confirmedRow = if (liveUserEntry != null) {
            liveUserEntry
          } else {
            when (val verifyEntries = tournamentRepository.fetchTournamentEntries(normTournamentId)) {
              is RepoResult.Success -> {
                verifyRows = verifyEntries.data
                val liveCount = verifyEntries.data.size.toLong()
                verifyMatchIndex = verifyEntries.data.indexOfFirst { row ->
                  val rowTid = TournamentRepository.normalizeUuid(row.tournament_id)
                  (rowTid.isEmpty() || rowTid == normTournamentId) && row.matchesAnyUserId(candidates)
                }
                val matchForUser = if (verifyMatchIndex >= 0) verifyEntries.data[verifyMatchIndex] else null
                _uiState.update { state ->
                  val updatedCounts = state.slotCountsByTournamentId
                    .filterKeys { TournamentRepository.normalizeUuid(it) != normTournamentId } +
                    (normTournamentId to liveCount)
                  val updatedUserEntries = if (matchForUser != null) {
                    state.userEntriesByTournamentId.filterKeys { TournamentRepository.normalizeUuid(it) != normTournamentId } +
                      (normTournamentId to matchForUser)
                  } else {
                    state.userEntriesByTournamentId
                  }
                  val updatedJoinedMap = if (matchForUser != null) {
                    state.joinedTournamentsById.filterKeys { TournamentRepository.normalizeUuid(it) != normTournamentId } +
                      (normTournamentId to tournament)
                  } else {
                    state.joinedTournamentsById
                  }
                  state.copy(
                    slotCountsByTournamentId = updatedCounts,
                    userEntriesByTournamentId = updatedUserEntries,
                    joinedTournamentsById = updatedJoinedMap,
                    hiddenForMeIds = updatedUserEntries.keys,
                    selectedTournamentEntries = if (TournamentRepository.normalizeUuid(state.selectedTournament?.resolvedId()) == normTournamentId) {
                      verifyEntries.data
                    } else {
                      state.selectedTournamentEntries
                    },
                  )
                }
                matchForUser
              }
              is RepoResult.Error -> {
                syncError = syncError ?: verifyEntries.message
                null
              }
            }
          }

          if (confirmedRow == null) {
            val participantsFetched = verifyRows?.size ?: -1
            val returnedUserIds = verifyRows
              ?.map { TournamentRepository.normalizeUuid(it.resolvedUserId()).ifBlank { "<blank>" } }
              ?.distinct()
              ?.joinToString(",")
              ?.ifBlank { "none" }
              ?: "read_error"
            val rawRpcBody = tournamentRepository.lastJoinRpcRawBody
              ?.replace("\r", " ")
              ?.replace("\n", " ")
              ?.take(300)
              ?: "<empty>"
            val myMatchesErr = _uiState.value.myMatchesError
            val mismatchMessage = buildString {
              append("Join returned HTTP 200, but your row was not found in tournament_participants. ")
              append("Debug: [tournament_id=$normTournamentId | auth.uid()=$normUserId | ")
              append("rpc_entry_id=${joinedEntry.id} | rpc_user_id=$normRpcUserId | ")
              append("participants_fetched=$participantsFetched | returned_user_ids=$returnedUserIds | ")
              append("rpc_raw=$rawRpcBody]. ")
              val errDetail = listOfNotNull(syncError, myMatchesErr).joinToString(" | ")
              if (errDetail.isNotBlank()) {
                append(errDetail)
              } else {
                append("Re-run supabase/join_tournament_atomic.sql in Supabase SQL Editor so the RPC writes to public.tournament_participants.")
              }
            }
            runCatching {
              android.util.Log.e(
                "MatchesViewModel",
                "join verification failed for tournament=$normTournamentId user=$normUserId rpcEntry=${joinedEntry.id} participantsFetched=$participantsFetched returnedUserIds=$returnedUserIds rpcRaw=$rawRpcBody syncError=${syncError ?: myMatchesErr}"
              )
            }
            _uiState.update { state ->
              state.copy(
                isJoining = false,
                joinSheetError = mismatchMessage,
                errorMessage = mismatchMessage,
                myMatchesError = mismatchMessage,
              )
            }
          } else {
            val assignedSlot = confirmedRow.slot_number
              ?: joinedEntry.slot_number
              ?: nextSlot
              ?: (if (verifyMatchIndex >= 0) verifyMatchIndex + 1 else 1)
            _uiState.update { state ->
              state.copy(
                confirmingJoinTournament = null,
                joinSheetError = null,
                errorMessage = null,
                myMatchesError = null,
                isJoining = false,
                actionMessage = "Joined match! Assigned Slot #$assignedSlot",
              )
            }
          }
        }
        is RepoResult.Error -> {
          if (TournamentRepository.isAlreadyJoinedError(res.message)) {
            val normTournamentId = TournamentRepository.normalizeUuid(cleanTournamentId)
            val normUserId = TournamentRepository.normalizeUuid(cleanUserId)
            val normProfileId = currentProfileId?.let { TournamentRepository.normalizeUuid(it) }?.takeIf { it.isNotEmpty() }
            runCatching {
              android.util.Log.i(
                "MatchesViewModel",
                "joinTournament returned already-joined for tournament_id=$normTournamentId auth.uid()=$normUserId profile_id=$normProfileId: ${res.message}; re-fetching tournament + participants"
              )
            }
            val parsedSlot = TournamentRepository.parseSlotFromAlreadyJoinedError(res.message)
            var refreshedTournament: Tournament? = null
            var tournamentReadError: String? = null
            var refreshedRows: List<TournamentEntry>? = null
            var rosterReadError: String? = null

            coroutineScope {
              val tournamentJob = async {
                when (val tRes = tournamentRepository.fetchTournamentById(normTournamentId)) {
                  is RepoResult.Success -> refreshedTournament = tRes.data
                  is RepoResult.Error -> {
                    tournamentReadError = tRes.message
                    runCatching {
                      android.util.Log.e(
                        "MatchesViewModel",
                        "already-joined re-fetch fetchTournamentById failed tid=$normTournamentId: ${tRes.message}"
                      )
                    }
                  }
                }
              }
              val entriesJob = async {
                when (val liveRes = tournamentRepository.fetchTournamentEntries(normTournamentId)) {
                  is RepoResult.Success -> refreshedRows = liveRes.data
                  is RepoResult.Error -> {
                    rosterReadError = liveRes.message
                    runCatching {
                      android.util.Log.e(
                        "MatchesViewModel",
                        "already-joined re-fetch fetchTournamentEntries failed tid=$normTournamentId: ${liveRes.message}"
                      )
                    }
                  }
                }
              }
              val userEntriesJob = async {
                try {
                  loadUserEntriesSync(cleanUserId = normUserId, profileId = normProfileId)
                } catch (e: Exception) {
                  runCatching { android.util.Log.e("MatchesViewModel", "already-joined loadUserEntriesSync failed", e) }
                }
              }
              val feedJob = async {
                try {
                  refreshTournamentsPageSync(_uiState.value.selectedModeFilter)
                } catch (e: Exception) {
                  runCatching { android.util.Log.e("MatchesViewModel", "already-joined feed refresh failed", e) }
                }
              }
              val walletJob = async {
                try {
                  onSyncAfterJoin(tournament, walletBalance)
                } catch (e: Exception) {
                  runCatching { android.util.Log.e("MatchesViewModel", "already-joined wallet sync failed", e) }
                }
              }
              tournamentJob.await()
              entriesJob.await()
              userEntriesJob.await()
              feedJob.await()
              walletJob.await()
            }

            val candidates = (candidateUserIds() + listOfNotNull(normUserId, normProfileId))
              .map { TournamentRepository.normalizeUuid(it) }
              .filter { TournamentRepository.isValidUuid(it) }
              .distinct()
            val rosterList = refreshedRows
            val rosterMatchIndex = rosterList?.indexOfFirst { row ->
              val rowTid = TournamentRepository.normalizeUuid(row.tournament_id)
              (rowTid.isEmpty() || rowTid == normTournamentId) && row.matchesAnyUserId(candidates)
            } ?: -1
            val liveFromRoster = if (rosterMatchIndex >= 0) rosterList?.get(rosterMatchIndex) else null
            val liveFromMap = _uiState.value.userEntriesByTournamentId.entries
              .firstOrNull { TournamentRepository.normalizeUuid(it.key) == normTournamentId }?.value
            // Do NOT reject a verified participant row when slot_number is NULL.
            val confirmedEntry = liveFromRoster ?: liveFromMap

            val allIdsToRefresh = (
              _uiState.value.tournaments.mapNotNull { TournamentRepository.resolveValidTournamentId(it) } +
                _uiState.value.joinedTournamentsById.keys +
                listOf(normTournamentId)
              ).map { TournamentRepository.normalizeUuid(it) }.filter { it.isNotEmpty() }.distinct()
            fetchSlotCountsForIdsSync(allIdsToRefresh)

            if (confirmedEntry == null) {
              // NEVER synthesize a fake TournamentEntry or show "Already joined — Slot #1 confirmed."
              // Show exact tournament_id + auth.uid() + returned participant IDs so mismatches are obvious immediately.
              val returnedUserIds = rosterList
                ?.map { TournamentRepository.normalizeUuid(it.resolvedUserId()).ifBlank { "<blank>" } }
                ?.distinct()
                ?.joinToString(",")
                ?.ifBlank { "none" }
                ?: "read_error"
              val participantsFetched = rosterList?.size ?: -1
              val debugDetails = buildString {
                append("tournament_id=$normTournamentId | ")
                append("auth.uid()=$normUserId | ")
                if (!normProfileId.isNullOrBlank() && normProfileId != normUserId) {
                  append("profile_id=$normProfileId | ")
                }
                append("tournament_found=${refreshedTournament != null} | ")
                append("participants_fetched=$participantsFetched | ")
                append("returned_user_ids=$returnedUserIds")
              }
              val rpcDebugDetail = if (participantsFetched == 0 || !res.debugContext.isNullOrBlank()) {
                res.debugContext?.takeIf { it.isNotBlank() }
                  ?: "rpc=join_tournament_atomic | args={p_tournament_id=$normTournamentId, p_desired_slot=$nextSlot} | raw=${res.message}"
              } else {
                null
              }
              val readDetail = listOfNotNull(
                tournamentReadError?.let { "Tournament read: $it" },
                rosterReadError?.let { "Roster read: $it" },
                _uiState.value.myMatchesError,
              ).joinToString(" | ")
              val unverifiedMessage = buildString {
                append("Server returned already joined (P0001), but your row was not found in tournament_participants. ")
                append("Debug: [$debugDetails]. ")
                if (!rpcDebugDetail.isNullOrBlank()) {
                  append("RPC: [$rpcDebugDetail]. ")
                }
                if (readDetail.isNotBlank()) {
                  append(readDetail)
                } else if (participantsFetched == 0) {
                  append("The live database is still running an older join_tournament_atomic function (returning 'Already joined' without a tournament_participants row). Run the updated join_tournament_atomic SQL in Supabase SQL Editor to drop old overloads and reconcile missing rows.")
                }
              }
              runCatching {
                android.util.Log.e(
                  "MatchesViewModel",
                  "already-joined verification failed: $unverifiedMessage"
                )
              }
              _uiState.update { state ->
                state.copy(
                  isJoining = false,
                  joinSheetError = unverifiedMessage,
                  errorMessage = unverifiedMessage,
                  myMatchesError = unverifiedMessage,
                  actionMessage = null,
                )
              }
              return@launch
            }

            val resolvedTournament = (refreshedTournament ?: tournament).let { item ->
              if (TournamentRepository.normalizeUuid(item.id) == normTournamentId && item.id == normTournamentId) {
                item
              } else {
                item.copy(id = normTournamentId)
              }
            }
            val liveCountFromRoster = rosterList?.let {
              TournamentRepository.countUniqueParticipantsByTournament(it)[normTournamentId]
                ?: it.size.toLong()
            }
            val displaySlot = confirmedEntry.slot_number
              ?: parsedSlot
              ?: (if (rosterMatchIndex >= 0) rosterMatchIndex + 1 else 1)

            _uiState.update { state ->
              val updatedUserEntries = state.userEntriesByTournamentId
                .filterKeys { TournamentRepository.normalizeUuid(it) != normTournamentId } +
                (normTournamentId to confirmedEntry)
              val updatedJoinedMap = state.joinedTournamentsById
                .filterKeys { TournamentRepository.normalizeUuid(it) != normTournamentId } +
                (normTournamentId to resolvedTournament)
              val updatedCounts = if (liveCountFromRoster != null) {
                state.slotCountsByTournamentId
                  .filterKeys { TournamentRepository.normalizeUuid(it) != normTournamentId } +
                  (normTournamentId to liveCountFromRoster)
              } else {
                state.slotCountsByTournamentId
              }
              val computed = recomputeLobbyCounts(
                current = state,
                tournaments = state.tournaments,
                hiddenOrJoinedIds = updatedUserEntries.keys,
                modeFilter = state.selectedModeFilter,
              )
              val updatedSelectedEntries = if (TournamentRepository.normalizeUuid(state.selectedTournament?.resolvedId()) == normTournamentId) {
                rosterList ?: state.selectedTournamentEntries
              } else {
                state.selectedTournamentEntries
              }
              val updatedSelectedTournament = if (TournamentRepository.normalizeUuid(state.selectedTournament?.resolvedId()) == normTournamentId) {
                resolvedTournament
              } else {
                state.selectedTournament
              }
              state.copy(
                userEntriesByTournamentId = updatedUserEntries,
                joinedTournamentsById = updatedJoinedMap,
                hiddenForMeIds = updatedUserEntries.keys,
                slotCountsByTournamentId = updatedCounts,
                selectedTournament = updatedSelectedTournament,
                selectedTournamentEntries = updatedSelectedEntries,
                modeLobbyCounts = computed.modeLobbyCounts,
                activeLobbyCount = computed.activeLobbyCount,
                activeFreeLobbyCount = computed.activeFreeLobbyCount,
                confirmingJoinTournament = null,
                joinSheetError = null,
                errorMessage = null,
                myMatchesError = null,
                isJoining = false,
                actionMessage = "Already joined — Slot #$displaySlot confirmed.",
              )
            }
            return@launch
          }

          runCatching {
            android.util.Log.e(
              "MatchesViewModel",
              "joinTournament failed for tournament=$cleanTournamentId user=$cleanUserId error=${res.message}"
            )
          }
          // If backend blocked because slot filled up, refresh slot counts too
          fetchSlotCountsForIdsSync(listOf(cleanTournamentId))
          _uiState.update {
            it.copy(
              isJoining = false,
              joinSheetError = res.message,
              errorMessage = res.message,
            )
          }
        }
      }
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(errorMessage = null, actionMessage = null, joinSheetError = null) }
  }

  class Factory(
    private val tournamentRepository: TournamentRepository,
    private val sessionStore: SessionStore? = null,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MatchesViewModel(tournamentRepository, sessionStore) as T
    }
  }
}
