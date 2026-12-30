package com.example.data.repository

import com.example.data.model.Notice
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentEntryInsertRequest
import com.example.data.remote.SupabaseClient

data class PaginatedTournaments(
  val items: List<Tournament>,
  val totalCount: Long?,
  val page: Int,
  val hasMore: Boolean,
)

class TournamentRepository(
  private val client: SupabaseClient,
  private val authRepository: AuthRepository,
) {
  companion object {
    const val PAGE_SIZE = 25
  }

  private fun buildModeOrFilter(modeFilter: String?): Pair<String?, String?> {
    val clean = modeFilter?.trim()?.takeIf { it.isNotBlank() } ?: return null to null
    return when (clean.lowercase()) {
      "survival" -> "ilike.survival" to null
      "per kill" -> null to "(mode.ilike.per kill,mode.ilike.per_kill,mode.ilike.per-kill)"
      "lone wolf" -> null to "(mode.ilike.lone wolf,mode.ilike.lone_wolf,mode.ilike.lone-wolf,mode.ilike.lone wolf 1v1,mode.ilike.lone_wolf_1v1,mode.ilike.lone-wolf-1v1,mode.ilike.lone wolf 2v2,mode.ilike.lone_wolf_2v2,mode.ilike.lone-wolf-2v2)"
      "lone wolf head" -> null to "(mode.ilike.lone wolf head,mode.ilike.lone_wolf_head,mode.ilike.lone-wolf-head,mode.ilike.lone wolf head 1v1,mode.ilike.lone_wolf_head_1v1,mode.ilike.lone-wolf-head-1v1,mode.ilike.lone wolf head 2v2,mode.ilike.lone_wolf_head_2v2,mode.ilike.lone-wolf-head-2v2)"
      "clash squad" -> null to "(mode.ilike.clash squad,mode.ilike.clash_squad,mode.ilike.clash-squad,mode.ilike.clash squad 1v1,mode.ilike.clash_squad_1v1,mode.ilike.clash-squad-1v1,mode.ilike.clash squad 2v2,mode.ilike.clash_squad_2v2,mode.ilike.clash-squad-2v2)"
      "clash squad head" -> null to "(mode.ilike.clash squad head,mode.ilike.clash_squad_head,mode.ilike.clash-squad-head,mode.ilike.clash squad head 1v1,mode.ilike.clash_squad_head_1v1,mode.ilike.clash-squad-head-1v1,mode.ilike.clash squad head 2v2,mode.ilike.clash_squad_head_2v2,mode.ilike.clash-squad-head-2v2)"
      "free match" -> null to "(mode.ilike.free match,mode.ilike.free_match,mode.ilike.free,entry_fee.lte.0)"
      else -> "ilike.$clean" to null
    }
  }

  fun matchesModeFilter(tournament: Tournament, modeFilter: String?): Boolean {
    val clean = modeFilter?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return true
    val mode = tournament.mode.trim().lowercase().replace("_", " ").replace("-", " ")
    return when (clean) {
      "survival" -> mode == "survival"
      "per kill" -> mode == "per kill"
      "lone wolf" -> mode == "lone wolf" || mode == "lone wolf 1v1" || mode == "lone wolf 2v2"
      "lone wolf head" -> mode == "lone wolf head" || mode == "lone wolf head 1v1" || mode == "lone wolf head 2v2"
      "clash squad" -> mode == "clash squad" || mode == "clash squad 1v1" || mode == "clash squad 2v2"
      "clash squad head" -> mode == "clash squad head" || mode == "clash squad head 1v1" || mode == "clash squad head 2v2"
      "free match" -> mode == "free match" || mode == "free" || tournament.entry_fee <= 0.0
      else -> mode == clean
    }
  }

  suspend fun fetchTournamentsPage(
    page: Int,
    modeFilter: String? = null,
  ): RepoResult<PaginatedTournaments> {
    val offset = page * PAGE_SIZE
    val (directModeFilter, orModeFilter) = buildModeOrFilter(modeFilter)
    return authRepository.executeAuthenticated {
      val response = client.restApi.getTournaments(
        modeFilter = directModeFilter,
        orFilter = orModeFilter,
        offset = offset,
        limit = PAGE_SIZE,
      )
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Failed to load tournaments."),
          isUnauthorized = response.code() == 401,
        )
      }
      val items = response.body().orEmpty()
      val total = client.parseContentRangeTotal(response)
      val hasMore = if (total != null) {
        (offset + items.size) < total
      } else {
        items.size >= PAGE_SIZE
      }
      RepoResult.Success(
        PaginatedTournaments(
          items = items,
          totalCount = total,
          page = page,
          hasMore = hasMore,
        )
      )
    }
  }

  suspend fun fetchUserEntries(userId: String): RepoResult<List<TournamentEntry>> {
    return authRepository.executeRestCall("Failed to load your match entries.") {
      client.restApi.getUserEntries(userIdFilter = "eq.$userId")
    }
  }

  suspend fun fetchTournamentEntries(tournamentId: String): RepoResult<List<TournamentEntry>> {
    return authRepository.executeRestCall("Failed to load match slots.") {
      client.restApi.getTournamentEntries(tournamentIdFilter = "eq.$tournamentId")
    }
  }

  suspend fun fetchFilledSlotsCount(tournamentId: String): RepoResult<Long> {
    return authRepository.executeAuthenticated {
      val response = client.restApi.getTournamentEntriesCountHead(
        tournamentIdFilter = "eq.$tournamentId"
      )
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Failed to count match slots."),
          isUnauthorized = response.code() == 401,
        )
      }
      val count = client.parseContentRangeTotal(response) ?: 0L
      RepoResult.Success(count)
    }
  }

  suspend fun joinTournament(
    tournamentId: String,
    userId: String,
    slotNumber: Int? = null,
  ): RepoResult<TournamentEntry> {
    return authRepository.executeAuthenticated {
      val response = client.restApi.createTournamentEntry(
        TournamentEntryInsertRequest(
          tournament_id = tournamentId,
          user_id = userId,
          slot_number = slotNumber,
        )
      )
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Unable to join this match."),
          isUnauthorized = response.code() == 401,
        )
      }
      val entry = response.body()?.firstOrNull()
        ?: return@executeAuthenticated RepoResult.Error("Join succeeded but no entry was returned.")
      RepoResult.Success(entry)
    }
  }

  suspend fun fetchNotices(): RepoResult<List<Notice>> {
    return authRepository.executeRestCall("Failed to load notices.") {
      client.restApi.getNotices()
    }
  }
}
