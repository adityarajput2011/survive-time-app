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
  val errorMessage: String? = null,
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
  private val recentOptimisticJoins = linkedMapOf<String, Pair<Long, TournamentEntry>>()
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
    val activeUnjoined = tournaments.filter {
      it.isUpcomingLobby() && it.resolvedId() !in hiddenOrJoinedIds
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
          it.isUpcomingLobby() && it.resolvedId() !in hiddenOrJoinedIds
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

  private fun activeOptimisticJoins(nowMs: Long = System.currentTimeMillis()): Map<String, TournamentEntry> {
    recentOptimisticJoins.entries.removeAll { (_, pair) -> (nowMs - pair.first) > 15_000L }
    return recentOptimisticJoins.mapValues { it.value.second }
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
    val identityChanged = cleanUserId != currentUserId || cleanProfileId != currentProfileId
    currentUserId = cleanUserId
    currentProfileId = cleanProfileId
    if (identityChanged && cleanUserId == null && cleanProfileId == null) {
      recentOptimisticJoins.clear()
      _uiState.update {
        it.copy(
          userEntriesByTournamentId = emptyMap(),
          joinedTournamentsById = emptyMap(),
          hiddenForMeIds = emptySet(),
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
    // Always query tournament_participants for the authenticated user on My Matches open/refresh
    val candidates = candidateUserIds()
    if (candidates.isNotEmpty()) {
      loadUserEntries(candidates.first(), candidates.getOrNull(1))
    }
    if (!silent && _uiState.value.isRefreshing) return
    if (!silent || _uiState.value.tournaments.isEmpty()) {
      loadPage(page = 0, append = false, silent = silent, isManualRefresh = !silent)
    }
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
      (candidates.isNotEmpty() && event.entry?.matchesAnyUserId(candidates) == true)
    if (affectsCurrentUser && candidates.isNotEmpty()) {
      loadUserEntries(candidates.first(), candidates.getOrNull(1))
    }
  }

  private fun applyRealtimeTournamentChange(event: RealtimeEvent.TournamentChanged) {
    val activeFilter = _uiState.value.selectedModeFilter
    _uiState.update { current ->
      val updatedList = when (event.eventType) {
        "DELETE" -> {
          val targetId = event.oldId ?: event.newRecord?.id
          if (targetId != null) {
            cachedAllActiveTournaments = cachedAllActiveTournaments - targetId
            current.tournaments.filterNot { it.id == targetId }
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
              cachedAllActiveTournaments - rid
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
        event.eventType == "DELETE" && current.selectedTournament?.id == (event.oldId ?: event.newRecord?.id) -> null
        event.newRecord != null && current.selectedTournament?.id == event.newRecord.id -> event.newRecord
        else -> current.selectedTournament
      }

      val updatedJoinedMap = when (event.eventType) {
        "DELETE" -> {
          val targetId = event.oldId ?: event.newRecord?.id
          if (targetId != null) current.joinedTournamentsById - targetId else current.joinedTournamentsById
        }
        "INSERT", "UPDATE" -> {
          val record = event.newRecord ?: return@update current
          if (current.userEntriesByTournamentId.containsKey(record.id) || current.joinedTournamentsById.containsKey(record.id)) {
            current.joinedTournamentsById + (record.id to record)
          } else {
            current.joinedTournamentsById
          }
        }
        else -> current.joinedTournamentsById
      }

      val computed = recomputeLobbyCounts(
        current = current,
        tournaments = updatedList,
        hiddenOrJoinedIds = current.userEntriesByTournamentId.keys + current.hiddenForMeIds,
        modeFilter = activeFilter,
      )

      val updatedSlotCounts = if (event.eventType in setOf("INSERT", "UPDATE") && event.newRecord != null) {
        val record = event.newRecord
        val tid = record.resolvedId()
        if (tid.isNotBlank() && (record.joined_slots != null || record.joined_count != null)) {
          val recordCount = record.resolvedJoinedCount()
          val floor = maxOf(
            if (current.userEntriesByTournamentId.containsKey(tid)) 1 else 0,
            if (current.selectedTournament?.resolvedId() == tid) current.selectedTournamentEntries.size else 0,
          )
          current.slotCountsByTournamentId + (tid to maxOf(recordCount, floor).toLong())
        } else {
          current.slotCountsByTournamentId
        }
      } else {
        current.slotCountsByTournamentId
      }

      current.copy(
        tournaments = sortTournamentsChronologically(updatedList),
        joinedTournamentsById = updatedJoinedMap,
        selectedTournament = updatedSelected,
        modeLobbyCounts = computed.modeLobbyCounts,
        activeLobbyCount = computed.activeLobbyCount,
        activeFreeLobbyCount = computed.activeFreeLobbyCount,
        slotCountsByTournamentId = updatedSlotCounts,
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
                tid.isNotBlank() && current.userEntriesByTournamentId.containsKey(tid)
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
          val optimisticJoins = activeOptimisticJoins()
          _uiState.update { current ->
            val adjustedCounts = rawCounts.mapValues { (tid, count) ->
              val floor = maxOf(
                if (current.userEntriesByTournamentId.containsKey(tid) || optimisticJoins.containsKey(tid)) 1 else 0,
                if (current.selectedTournament?.resolvedId() == tid) current.selectedTournamentEntries.size else 0,
              )
              maxOf(count, floor.toLong())
            }
            val updatedTournaments = current.tournaments.map { item ->
              val tid = item.resolvedId()
              val liveCount = adjustedCounts[tid]?.toInt()
              if (liveCount != null) item.copy(joined_slots = liveCount, joined_count = liveCount) else item
            }
            val updatedSelected = current.selectedTournament?.let { sel ->
              val liveCount = adjustedCounts[sel.resolvedId()]?.toInt()
              if (liveCount != null) sel.copy(joined_slots = liveCount, joined_count = liveCount) else sel
            }
            current.copy(
              tournaments = updatedTournaments,
              selectedTournament = updatedSelected,
              slotCountsByTournamentId = current.slotCountsByTournamentId + adjustedCounts,
            )
          }
        }
      }
      is RepoResult.Error -> Unit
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
    guaranteedEntry: Pair<String, TournamentEntry>? = null,
  ) {
    if (!TournamentRepository.isValidUuid(cleanUserId)) return
    userEntriesMutex.withLock {
      when (val res = tournamentRepository.fetchUserEntries(cleanUserId, profileId)) {
        is RepoResult.Success -> {
          val fetchedMap = res.data
            .filter { TournamentRepository.isValidUuid(it.tournament_id) }
            .associateBy { it.tournament_id.trim() }
          val optimistic = activeOptimisticJoins()
          val entryMap = buildMap {
            putAll(optimistic)
            putAll(fetchedMap)
            if (guaranteedEntry != null && !containsKey(guaranteedEntry.first)) {
              put(guaranteedEntry.first, guaranteedEntry.second)
            }
          }
          val joinedIds = entryMap.keys.filter { TournamentRepository.isValidUuid(it) }

          _uiState.update { state ->
            val knownFromFeed = state.tournaments
              .mapNotNull { item ->
                TournamentRepository.resolveValidTournamentId(item)?.let { tid -> tid to item }
              }
              .toMap()
            val mergedJoined = (state.joinedTournamentsById + knownFromFeed)
              .filterKeys { entryMap.containsKey(it) }
            val nextHidden = state.hiddenForMeIds + entryMap.keys
            val computed = recomputeLobbyCounts(
              current = state,
              tournaments = state.tournaments,
              hiddenOrJoinedIds = entryMap.keys + nextHidden,
              modeFilter = state.selectedModeFilter,
            )
            state.copy(
              userEntriesByTournamentId = entryMap,
              joinedTournamentsById = mergedJoined,
              hiddenForMeIds = nextHidden,
              modeLobbyCounts = computed.modeLobbyCounts,
              activeLobbyCount = computed.activeLobbyCount,
              activeFreeLobbyCount = computed.activeFreeLobbyCount,
            )
          }

          if (joinedIds.isNotEmpty()) {
            when (val tRes = tournamentRepository.fetchTournamentsByIds(joinedIds)) {
              is RepoResult.Success -> {
                val fetchedById = tRes.data.mapNotNull { item ->
                  TournamentRepository.resolveValidTournamentId(item)?.let { tid ->
                    val normalized = if (item.id == tid) item else item.copy(id = tid)
                    tid to normalized
                  }
                }.toMap()
                _uiState.update { state ->
                  val userKeysLower = state.userEntriesByTournamentId.keys.map { it.lowercase() }.toSet()
                  state.copy(
                    joinedTournamentsById = (state.joinedTournamentsById + fetchedById).filterKeys {
                      it.lowercase() in userKeysLower
                    }
                  )
                }
              }
              is RepoResult.Error -> Unit
            }
            fetchSlotCountsForIdsSync(joinedIds)
          }
        }
        is RepoResult.Error -> Unit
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
          val candidates = candidateUserIds()
          val optimisticEntry = activeOptimisticJoins()[cleanTournamentId]
          val rawEntries = entriesRes.data
          val mergedEntries = if (
            optimisticEntry != null &&
            rawEntries.none { it.id == optimisticEntry.id || (candidates.isNotEmpty() && it.matchesAnyUserId(candidates)) }
          ) {
            rawEntries + optimisticEntry
          } else {
            rawEntries
          }
          val sortedEntries = mergedEntries.sortedWith(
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
              ?: state.selectedTournament?.takeIf { it.resolvedId() == cleanTournamentId }
            val updatedTournament = baseTournament?.copy(
              joined_slots = liveCount,
              joined_count = liveCount,
            )
            val updatedSelected = if (state.selectedTournament?.resolvedId() == cleanTournamentId) {
              updatedTournament ?: state.selectedTournament.copy(joined_slots = liveCount, joined_count = liveCount)
            } else {
              state.selectedTournament
            }
            val updatedList = state.tournaments.map { item ->
              if (item.resolvedId() == cleanTournamentId) {
                (updatedTournament ?: item).copy(joined_slots = liveCount, joined_count = liveCount)
              } else {
                item
              }
            }
            val fallbackKnownEntry = state.userEntriesByTournamentId[cleanTournamentId]
            val effectiveUserParticipant = matchedUserParticipant ?: optimisticEntry
            val updatedUserEntries = when {
              effectiveUserParticipant != null -> state.userEntriesByTournamentId + (cleanTournamentId to effectiveUserParticipant)
              candidates.isNotEmpty() && optimisticEntry == null -> state.userEntriesByTournamentId - cleanTournamentId
              else -> state.userEntriesByTournamentId
            }
            val updatedJoinedMap = when {
              effectiveUserParticipant != null && updatedTournament != null ->
                state.joinedTournamentsById + (cleanTournamentId to updatedTournament)
              candidates.isNotEmpty() && optimisticEntry == null && fallbackKnownEntry == null ->
                state.joinedTournamentsById - cleanTournamentId
              else -> state.joinedTournamentsById
            }
            val computed = recomputeLobbyCounts(
              current = state,
              tournaments = updatedList,
              hiddenOrJoinedIds = updatedUserEntries.keys + state.hiddenForMeIds,
              modeFilter = state.selectedModeFilter,
            )

            state.copy(
              tournaments = updatedList,
              selectedTournament = updatedSelected,
              selectedTournamentEntries = if (state.selectedTournament?.resolvedId() == cleanTournamentId) {
                sortedEntries
              } else {
                state.selectedTournamentEntries
              },
              userEntriesByTournamentId = updatedUserEntries,
              joinedTournamentsById = updatedJoinedMap,
              modeLobbyCounts = computed.modeLobbyCounts,
              activeLobbyCount = computed.activeLobbyCount,
              activeFreeLobbyCount = computed.activeFreeLobbyCount,
              slotCountsByTournamentId = state.slotCountsByTournamentId + (cleanTournamentId to liveCount.toLong()),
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
              tid.isNotBlank() && current.userEntriesByTournamentId.containsKey(tid)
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
    val alreadyJoined = state.userEntriesByTournamentId.containsKey(cleanTournamentId)
    val filled = state.slotCountsByTournamentId[cleanTournamentId]?.toInt() ?: normalized.resolvedJoinedCount()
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
    if (snapshot.userEntriesByTournamentId.containsKey(cleanTournamentId)) {
      _uiState.update {
        it.copy(
          confirmingJoinTournament = null,
          joinSheetError = null,
          actionMessage = "You are already enrolled in this match.",
        )
      }
      return
    }

    val liveFilled = snapshot.slotCountsByTournamentId[cleanTournamentId]?.toInt() ?: tournament.resolvedJoinedCount()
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
          val remainingBalance = computeRemainingBalanceAfterJoin(walletBalance, entryFee).coerceAtLeast(0.0)
          recentOptimisticJoins[cleanTournamentId] = System.currentTimeMillis() to joinedEntry
          detailsEpoch += 1L
          tournamentsPageJob?.cancel()

          // Apply immediate enrolled entry, slot increment, joined maps, and lobby counts atomically
          var updatedJoinedTournament = tournament
          _uiState.update { state ->
            val currentKnownCount = state.slotCountsByTournamentId[cleanTournamentId]?.toInt()
              ?: tournament.resolvedJoinedCount()
            val updatedEntries = if (state.selectedTournament?.resolvedId() == cleanTournamentId) {
              (state.selectedTournamentEntries.filterNot { it.id == joinedEntry.id } + joinedEntry)
                .sortedWith(compareBy<TournamentEntry>({ it.slot_number ?: Int.MAX_VALUE }, { it.created_at ?: "" }))
            } else {
              state.selectedTournamentEntries
            }
            val newFilledCount = if (state.selectedTournament?.resolvedId() == cleanTournamentId) {
              maxOf(currentKnownCount + 1, updatedEntries.size)
            } else {
              currentKnownCount + 1
            }
            updatedJoinedTournament = tournament.copy(joined_slots = newFilledCount, joined_count = newFilledCount)
            val updatedSelected = if (state.selectedTournament?.resolvedId() == cleanTournamentId) {
              state.selectedTournament.copy(joined_slots = newFilledCount, joined_count = newFilledCount)
            } else {
              state.selectedTournament
            }
            val updatedTournaments = state.tournaments.map { item ->
              if (item.resolvedId() == cleanTournamentId) {
                item.copy(joined_slots = newFilledCount, joined_count = newFilledCount)
              } else {
                item
              }
            }
            val nextUserEntries = state.userEntriesByTournamentId + (cleanTournamentId to joinedEntry)
            val nextHiddenForMe = state.hiddenForMeIds + cleanTournamentId
            val computed = recomputeLobbyCounts(
              current = state,
              tournaments = updatedTournaments,
              hiddenOrJoinedIds = nextUserEntries.keys + nextHiddenForMe,
              modeFilter = state.selectedModeFilter,
            )

            state.copy(
              tournaments = updatedTournaments,
              joinedTournamentsById = state.joinedTournamentsById + (cleanTournamentId to updatedJoinedTournament),
              hiddenForMeIds = nextHiddenForMe,
              selectedTournament = updatedSelected,
              selectedTournamentEntries = updatedEntries,
              userEntriesByTournamentId = nextUserEntries,
              modeLobbyCounts = computed.modeLobbyCounts,
              activeLobbyCount = computed.activeLobbyCount,
              activeFreeLobbyCount = computed.activeFreeLobbyCount,
              slotCountsByTournamentId = state.slotCountsByTournamentId + (cleanTournamentId to newFilledCount.toLong()),
            )
          }

          // Refetch profiles, tournament_participants, tournaments, and wallet_transactions before closing sheet
          coroutineScope {
            val walletProfileJob = async {
              runCatching { onSyncAfterJoin(updatedJoinedTournament, remainingBalance) }
            }
            val userEntriesJob = async {
              runCatching {
                loadUserEntriesSync(
                  cleanUserId = cleanUserId,
                  profileId = currentProfileId,
                  guaranteedEntry = cleanTournamentId to joinedEntry,
                )
              }
            }
            val feedJob = async {
              runCatching { refreshTournamentsPageSync(_uiState.value.selectedModeFilter) }
            }
            val detailJob = async {
              if (_uiState.value.selectedTournament?.resolvedId() == cleanTournamentId) {
                runCatching { refreshSelectedTournamentEntriesSync(cleanTournamentId) }
              }
            }
            walletProfileJob.await()
            userEntriesJob.await()
            feedJob.await()
            detailJob.await()
          }

          _uiState.update { state ->
            state.copy(
              confirmingJoinTournament = null,
              joinSheetError = null,
              isJoining = false,
              actionMessage = "Joined match! Assigned Slot #${joinedEntry.slot_number ?: nextSlot ?: 1}",
            )
          }
        }
        is RepoResult.Error -> {
          // If backend blocked because slot filled up, refresh slot counts too
          fetchSlotCountsForIdsSync(listOf(cleanTournamentId))
          _uiState.update {
            it.copy(
              isJoining = false,
              joinSheetError = res.message,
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
