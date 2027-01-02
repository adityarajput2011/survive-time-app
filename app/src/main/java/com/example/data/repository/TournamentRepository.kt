package com.example.data.repository

import com.example.data.model.GetTournamentParticipantsRpcRequest
import com.example.data.model.JoinTournamentAtomicRpcRequest
import com.example.data.model.Notice
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.isActiveLobby
import com.example.data.model.isUpcomingLobby
import com.example.data.remote.SupabaseClient
import com.example.ui.components.sortTournamentsChronologically
import com.squareup.moshi.Moshi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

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

    private val UUID_REGEX = Regex(
      "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    )

    fun isValidUuid(value: String?): Boolean {
      val clean = value?.trim().orEmpty()
      if (clean.isEmpty()) return false
      if (clean.equals("undefined", ignoreCase = true) || clean.equals("null", ignoreCase = true)) {
        return false
      }
      return UUID_REGEX.matches(clean)
    }

    fun resolveValidTournamentId(tournament: Tournament?, fallbackId: String? = null): String? {
      val candidates = listOfNotNull(
        tournament?.id,
        tournament?.tournament_id,
        fallbackId,
      ).map { it.trim() }.filter { it.isNotEmpty() }
      return candidates.firstOrNull { isValidUuid(it) }
    }

    private fun Map<*, *>.str(key: String): String? {
      val v = this[key] ?: return null
      val s = v.toString().trim()
      return s.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) && !it.equals("undefined", ignoreCase = true) }
    }

    private fun Map<*, *>.intVal(key: String): Int? {
      return when (val v = this[key]) {
        is Number -> v.toInt()
        is String -> v.trim().toDoubleOrNull()?.toInt()
        else -> null
      }
    }

    private fun Map<*, *>.doubleVal(key: String): Double? {
      return when (val v = this[key]) {
        is Number -> v.toDouble()
        is String -> v.trim().toDoubleOrNull()
        else -> null
      }
    }

    private fun Map<*, *>.boolVal(key: String): Boolean? {
      return when (val v = this[key]) {
        is Boolean -> v
        is String -> when (v.trim().lowercase()) {
          "true" -> true
          "false" -> false
          else -> null
        }
        else -> null
      }
    }

    /**
     * Parses any valid PostgREST/RPC JSON payload returned by `join_tournament_atomic` without
     * crashing on strict Moshi `id` schema expectations (e.g. `entry_id`, JSON array, wrapped
     * `{ "success": true, "entry": ... }`, or status-only success JSON).
     */
    fun parseJoinTournamentRpcPayload(
      moshi: Moshi,
      rawJson: String,
      tournamentId: String,
      userId: String,
      fallbackSlot: Int? = null,
    ): RepoResult<TournamentEntry> {
      val trimmed = rawJson.trim()
      if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) {
        return RepoResult.Error("Join succeeded on server but returned an empty response.")
      }

      val parsedAny = try {
        moshi.adapter(Any::class.java).fromJson(trimmed)
      } catch (e: Exception) {
        return RepoResult.Error("Invalid join response from server: ${e.localizedMessage ?: "malformed JSON"}")
      } ?: return RepoResult.Error("Join succeeded on server but returned an empty payload.")

      val rootMap: Map<*, *> = when (parsedAny) {
        is Map<*, *> -> parsedAny
        is List<*> -> {
          val first = parsedAny.firstOrNull() as? Map<*, *>
            ?: return RepoResult.Error("Join RPC returned an empty list.")
          first
        }
        else -> return RepoResult.Error("Unexpected join RPC payload type.")
      }

      val successFlag = rootMap.boolVal("success") ?: rootMap.boolVal("ok")
      val errorMap = rootMap["error"] as? Map<*, *>
      val errorStr = rootMap.str("error")
      if (successFlag == false || errorMap != null || errorStr != null) {
        val code = errorMap?.str("code") ?: rootMap.str("code")
        val msg = errorMap?.str("message")
          ?: rootMap.str("message")
          ?: errorStr
          ?: rootMap.str("msg")
          ?: "Unable to join this match."
        val details = errorMap?.str("details") ?: rootMap.str("details")
        val codePrefix = code?.let { "[$it] " }.orEmpty()
        val detailSuffix = details?.takeIf { it != msg }?.let { " ($it)" }.orEmpty()
        return RepoResult.Error("$codePrefix$msg$detailSuffix")
      }

      val nestedEntry = (rootMap["entry"] as? Map<*, *>)
        ?: (rootMap["data"] as? Map<*, *>)
        ?: (rootMap["result"] as? Map<*, *>)
        ?: rootMap

      val resolvedTournamentId = nestedEntry.str("tournament_id")
        ?: rootMap.str("tournament_id")
        ?: tournamentId
      val resolvedUserId = nestedEntry.str("user_id")
        ?: rootMap.str("user_id")
        ?: userId
      val resolvedSlot = nestedEntry.intVal("slot_number")
        ?: nestedEntry.intVal("slot")
        ?: rootMap.intVal("slot_number")
        ?: rootMap.intVal("slot")
        ?: fallbackSlot
      val explicitEntryId = nestedEntry.str("id")
        ?: nestedEntry.str("entry_id")
        ?: nestedEntry.str("p_entry_id")
        ?: rootMap.str("entry_id")
        ?: rootMap.str("p_entry_id")
        ?: rootMap.str("id")

      val confirmsJoin = explicitEntryId != null ||
        successFlag == true ||
        resolvedSlot != null ||
        nestedEntry.str("tournament_id") != null

      if (!confirmsJoin) {
        return RepoResult.Error("Join response did not include confirmation or entry details.")
      }

      val finalId = explicitEntryId ?: "rpc_${resolvedTournamentId}_${resolvedUserId}"

      return RepoResult.Success(
        TournamentEntry(
          id = finalId,
          tournament_id = resolvedTournamentId,
          user_id = resolvedUserId,
          slot_number = resolvedSlot,
          kills = nestedEntry.intVal("kills") ?: rootMap.intVal("kills"),
          rank = nestedEntry.intVal("rank") ?: rootMap.intVal("rank"),
          payout = nestedEntry.doubleVal("payout") ?: rootMap.doubleVal("payout"),
          created_at = nestedEntry.str("created_at") ?: rootMap.str("created_at"),
          in_game_name = nestedEntry.str("in_game_name") ?: rootMap.str("in_game_name"),
          free_fire_uid = nestedEntry.str("free_fire_uid") ?: rootMap.str("free_fire_uid"),
        )
      )
    }
  }

  private fun buildModeOrFilter(modeFilter: String?): Pair<String?, String?> {
    val clean = modeFilter?.trim()?.takeIf { it.isNotBlank() } ?: return null to null
    return when (clean.lowercase()) {
      "survival" -> "ilike.survival" to null
      "per kill", "per_kill" -> null to "(mode.ilike.per kill,mode.ilike.per_kill,mode.ilike.per-kill,mode.ilike.perkill)"
      "lone wolf", "lone_wolf" -> null to "(mode.ilike.lone wolf,mode.ilike.lone_wolf,mode.ilike.lone-wolf,mode.ilike.lonewolf,mode.ilike.lone wolf 1v1,mode.ilike.lone_wolf_1v1,mode.ilike.lone-wolf-1v1,mode.ilike.lonewolf 1v1,mode.ilike.lone wolf solo,mode.ilike.lone_wolf_solo)"
      "lone wolf 2v2", "lone_wolf_2v2" -> null to "(mode.ilike.lone wolf 2v2,mode.ilike.lone_wolf_2v2,mode.ilike.lone-wolf-2v2,mode.ilike.lonewolf 2v2,mode.ilike.lonewolf_2v2,mode.ilike.lone wolf duo,mode.ilike.lone_wolf_duo)"
      "lone wolf head 1v1", "lone_wolf_head_1v1", "lone wolf head" -> null to "(mode.ilike.lone wolf head,mode.ilike.lone_wolf_head,mode.ilike.lone-wolf-head,mode.ilike.lonewolf head,mode.ilike.lone wolf head 1v1,mode.ilike.lone_wolf_head_1v1,mode.ilike.lone-wolf-head-1v1,mode.ilike.lonewolf head 1v1,mode.ilike.lone wolf hs 1v1,mode.ilike.lone_wolf_hs_1v1,mode.ilike.lone wolf hs)"
      "lone wolf head 2v2", "lone_wolf_head_2v2" -> null to "(mode.ilike.lone wolf head 2v2,mode.ilike.lone_wolf_head_2v2,mode.ilike.lone-wolf-head-2v2,mode.ilike.lonewolf head 2v2,mode.ilike.lone wolf hs 2v2,mode.ilike.lone_wolf_hs_2v2)"
      "clash squad 1v1/2v2", "clash squad", "clash_squad" -> null to "(mode.ilike.clash squad,mode.ilike.clash_squad,mode.ilike.clash-squad,mode.ilike.clash squad 1v1,mode.ilike.clash_squad_1v1,mode.ilike.clash-squad-1v1,mode.ilike.clash squad 2v2,mode.ilike.clash_squad_2v2,mode.ilike.clash-squad-2v2,mode.ilike.clash squad 1v1/2v2)"
      "clash squad head 1v1/2v2", "clash squad head", "clash_squad_head" -> null to "(mode.ilike.clash squad head,mode.ilike.clash_squad_head,mode.ilike.clash-squad-head,mode.ilike.clash squad head 1v1,mode.ilike.clash_squad_head_1v1,mode.ilike.clash-squad-head-1v1,mode.ilike.clash squad head 2v2,mode.ilike.clash_squad_head_2v2,mode.ilike.clash-squad-head-2v2,mode.ilike.clash squad head 1v1/2v2)"
      "free match", "free_match" -> null to "(mode.ilike.free match,mode.ilike.free_match,mode.ilike.free,entry_fee.lte.0)"
      else -> "ilike.$clean" to null
    }
  }

  fun matchesModeFilter(tournament: Tournament, modeFilter: String?): Boolean {
    val clean = modeFilter?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return true
    val mode = tournament.mode.trim().lowercase().replace("_", " ").replace("-", " ").replace("/", " ").replace(Regex("\\s+"), " ")
    return when (clean) {
      "survival" -> mode == "survival"
      "per kill", "per_kill" -> mode == "per kill" || mode == "perkill"
      "lone wolf", "lone_wolf" -> mode in setOf("lone wolf", "lonewolf", "lone wolf 1v1", "lone wolf 1 v 1", "lonewolf 1v1", "lone wolf solo", "lonewolf solo")
      "lone wolf 2v2", "lone_wolf_2v2" -> mode in setOf("lone wolf 2v2", "lone wolf 2 v 2", "lonewolf 2v2", "lone wolf duo", "lonewolf duo")
      "lone wolf head 1v1", "lone_wolf_head_1v1", "lone wolf head" -> mode in setOf("lone wolf head", "lonewolf head", "lonewolfhead", "lone wolf head 1v1", "lone wolf head 1 v 1", "lonewolf head 1v1", "lone wolf hs", "lone wolf hs 1v1", "lonewolf hs 1v1")
      "lone wolf head 2v2", "lone_wolf_head_2v2" -> mode in setOf("lone wolf head 2v2", "lone wolf head 2 v 2", "lonewolf head 2v2", "lone wolf hs 2v2", "lonewolf hs 2v2")
      "clash squad 1v1/2v2", "clash squad", "clash_squad" -> mode == "clash squad" || mode == "clashsquad" || mode == "clash squad 1v1" || mode == "clash squad 2v2" || mode == "clash squad 1v1 2v2"
      "clash squad head 1v1/2v2", "clash squad head", "clash_squad_head" -> mode == "clash squad head" || mode == "clashsquad head" || mode == "clash squad head 1v1" || mode == "clash squad head 2v2" || mode == "clash squad head 1v1 2v2"
      "free match", "free_match" -> mode == "free match" || mode == "free" || tournament.entry_fee <= 0.0
      else -> mode == clean.replace("_", " ").replace("-", " ").replace("/", " ").replace(Regex("\\s+"), " ")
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
        statusFilter = "ilike.upcoming",
        offset = offset,
        limit = PAGE_SIZE,
      )
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Failed to load tournaments."),
          isUnauthorized = response.code() == 401,
        )
      }
      val rawBody = response.body().orEmpty()
      val items = sortTournamentsChronologically(rawBody.filter { it.isUpcomingLobby() })
      val rawTotal = client.parseContentRangeTotal(response)
      val total = when {
        offset == 0 && items.isEmpty() -> 0L
        offset == 0 && rawBody.size < PAGE_SIZE -> items.size.toLong()
        else -> rawTotal
      }
      val hasMore = if (total != null) {
        (offset + items.size) < total
      } else {
        rawBody.size >= PAGE_SIZE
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

  suspend fun fetchTournamentById(tournamentId: String): RepoResult<Tournament> {
    val cleanId = tournamentId.trim()
    if (!isValidUuid(cleanId)) {
      return RepoResult.Error("Invalid tournament ID.")
    }
    return authRepository.executeAuthenticated {
      val response = client.restApi.getTournamentById(idFilter = "eq.$cleanId")
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Failed to load tournament details."),
          isUnauthorized = response.code() == 401,
        )
      }
      val row = response.body().orEmpty().firstOrNull()
        ?: return@executeAuthenticated RepoResult.Error("Tournament no longer exists.")
      val resolved = row.resolvedId(cleanId)
      RepoResult.Success(if (row.id == resolved) row else row.copy(id = resolved))
    }
  }

  suspend fun fetchTournamentsByIds(ids: List<String>): RepoResult<List<Tournament>> {
    val distinctIds = ids.map { it.trim() }.filter { isValidUuid(it) }.distinct()
    if (distinctIds.isEmpty()) return RepoResult.Success(emptyList())
    val filter = "in.(${distinctIds.joinToString(",")})"
    return authRepository.executeRestCall("Failed to load joined tournaments.") {
      client.restApi.getTournamentsByIds(idInFilter = filter)
    }
  }

  private fun isMissingRelationError(responseCode: Int, rawError: String): Boolean {
    return responseCode == 404 ||
      rawError.contains("PGRST205", ignoreCase = true) ||
      rawError.contains("42P01", ignoreCase = true) ||
      rawError.contains("could not find the table", ignoreCase = true) ||
      rawError.contains("does not exist", ignoreCase = true)
  }

  suspend fun fetchUserEntries(userId: String, profileId: String? = null): RepoResult<List<TournamentEntry>> {
    val candidateIds = listOfNotNull(userId, profileId)
      .map { it.trim() }
      .filter { isValidUuid(it) }
      .distinct()
    if (candidateIds.isEmpty()) {
      return RepoResult.Error("Invalid user session ID for match entries.")
    }
    val userFilter = if (candidateIds.size == 1) {
      "eq.${candidateIds.first()}"
    } else {
      "in.(${candidateIds.joinToString(",")})"
    }

    return authRepository.executeAuthenticated {
      val primaryRes = client.restApi.getUserParticipants(userIdFilter = userFilter)
      if (primaryRes.isSuccessful) {
        val rows = primaryRes.body().orEmpty()
        if (rows.isNotEmpty()) {
          return@executeAuthenticated RepoResult.Success(rows)
        }
        // If tournament_participants returned 0 rows, also check legacy tournament_entries cleanly
        val legacyRows = runCatching {
          val legacyRes = client.restApi.getUserEntries(userIdFilter = userFilter)
          if (legacyRes.isSuccessful) legacyRes.body().orEmpty() else emptyList()
        }.getOrDefault(emptyList())
        return@executeAuthenticated RepoResult.Success(if (legacyRows.isNotEmpty()) legacyRows else rows)
      }
      val primaryErr = client.parseRawRpcError(primaryRes, "Failed to load your joined matches.")
      if (isMissingRelationError(primaryRes.code(), "${primaryErr.code} ${primaryErr.message}")) {
        val legacyRes = client.restApi.getUserEntries(userIdFilter = userFilter)
        if (legacyRes.isSuccessful) {
          return@executeAuthenticated RepoResult.Success(legacyRes.body().orEmpty())
        }
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(legacyRes, "Failed to load your match entries."),
          isUnauthorized = legacyRes.code() == 401,
        )
      }
      RepoResult.Error(
        message = primaryErr.message.ifBlank { "Failed to load your match entries." },
        isUnauthorized = primaryRes.code() == 401,
      )
    }
  }

  private fun sortParticipantsBySlot(rows: List<TournamentEntry>): List<TournamentEntry> {
    return rows.sortedWith(
      compareBy<TournamentEntry>({ it.slot_number ?: Int.MAX_VALUE }, { it.created_at ?: "" }, { it.id })
    )
  }

  private suspend fun enrichMissingParticipantProfiles(rows: List<TournamentEntry>): List<TournamentEntry> {
    if (rows.isEmpty()) return rows
    val missingUserIds = rows
      .filter { it.in_game_name.isNullOrBlank() }
      .map { it.resolvedUserId() }
      .filter { isValidUuid(it) }
      .distinct()
    if (missingUserIds.isEmpty()) return rows

    val profilesById = runCatching {
      val res = client.restApi.getProfilesByIds(
        idInFilter = "in.(${missingUserIds.joinToString(",")})",
        select = "id,in_game_name",
      )
      if (res.isSuccessful) {
        res.body().orEmpty().associateBy { it.id.trim().lowercase() }
      } else {
        emptyMap()
      }
    }.getOrDefault(emptyMap())

    return rows.map { row ->
      val profile = profilesById[row.resolvedUserId().lowercase()]
      row.copy(
        in_game_name = row.in_game_name?.takeIf { it.isNotBlank() } ?: profile?.in_game_name,
        free_fire_uid = null,
        phone = null,
      )
    }
  }

  suspend fun fetchTournamentEntries(tournamentId: String): RepoResult<List<TournamentEntry>> {
    val cleanTournamentId = tournamentId.trim()
    if (!isValidUuid(cleanTournamentId)) {
      return RepoResult.Error("Invalid tournament ID.")
    }
    return authRepository.executeAuthenticated {
      val (tableRes, rpcRes) = coroutineScope {
        val tableJob = async {
          client.restApi.getTournamentParticipantsTable(
            tournamentIdFilter = "eq.$cleanTournamentId",
            select = "user_id,slot_number,in_game_name",
            order = "slot_number.asc",
          )
        }
        val rpcJob = async {
          runCatching {
            client.restApi.getTournamentParticipants(
              GetTournamentParticipantsRpcRequest(p_tournament_id = cleanTournamentId)
            )
          }.getOrNull()
        }
        tableJob.await() to rpcJob.await()
      }

      val rpcRows = if (rpcRes != null && rpcRes.isSuccessful) rpcRes.body().orEmpty() else emptyList()

      if (tableRes.isSuccessful) {
        val tableRows = tableRes.body().orEmpty().map { row ->
          val resolvedUid = row.resolvedUserId()
          row.copy(
            tournament_id = row.tournament_id.ifBlank { cleanTournamentId },
            id = row.id.ifBlank { "${cleanTournamentId}_${resolvedUid}_${row.slot_number ?: 0}" },
          )
        }
        val combinedMap = linkedMapOf<String, TournamentEntry>()
        fun mergeIntoMap(row: TournamentEntry) {
          val normalizedRow = row.copy(
            tournament_id = row.tournament_id.ifBlank { cleanTournamentId },
            id = row.id.ifBlank { "${cleanTournamentId}_${row.resolvedUserId()}_${row.slot_number ?: combinedMap.size}" },
          )
          val key = normalizedRow.resolvedUserId().takeIf { it.isNotBlank() }?.lowercase()
            ?: normalizedRow.id.trim().takeIf { it.isNotBlank() }?.lowercase()
            ?: "slot_${normalizedRow.slot_number ?: combinedMap.size}"
          val existing = combinedMap[key]
          combinedMap[key] = if (existing == null) {
            normalizedRow
          } else {
            existing.copy(
              id = existing.id.ifBlank { normalizedRow.id },
              user_id = existing.user_id.ifBlank { normalizedRow.user_id },
              auth_user_id = existing.auth_user_id ?: normalizedRow.auth_user_id,
              profile_id = existing.profile_id ?: normalizedRow.profile_id,
              player_id = existing.player_id ?: normalizedRow.player_id,
              slot_number = existing.slot_number ?: normalizedRow.slot_number,
              kills = existing.kills ?: normalizedRow.kills,
              rank = existing.rank ?: normalizedRow.rank,
              payout = existing.payout ?: normalizedRow.payout,
              created_at = existing.created_at ?: normalizedRow.created_at,
              in_game_name = existing.in_game_name?.takeIf { it.isNotBlank() } ?: normalizedRow.in_game_name,
              free_fire_uid = null,
              phone = null,
            )
          }
        }
        tableRows.forEach(::mergeIntoMap)
        rpcRows.forEach(::mergeIntoMap)

        val baseRows = if (combinedMap.isNotEmpty()) {
          combinedMap.values.toList()
        } else {
          // Check legacy tournament_entries only if tournament_participants + RPC returned 0 rows
          runCatching {
            val legacyRes = client.restApi.getTournamentEntries(
              tournamentIdFilter = "eq.$cleanTournamentId",
              select = "id,tournament_id,user_id,slot_number,kills,rank,payout,created_at,in_game_name",
            )
            if (legacyRes.isSuccessful) legacyRes.body().orEmpty() else emptyList()
          }.getOrDefault(emptyList())
        }
        val enriched = enrichMissingParticipantProfiles(baseRows).map {
          it.copy(free_fire_uid = null, phone = null)
        }
        return@executeAuthenticated RepoResult.Success(sortParticipantsBySlot(enriched))
      }

      if (rpcRes != null && rpcRes.isSuccessful) {
        val enriched = enrichMissingParticipantProfiles(rpcRows).map {
          it.copy(free_fire_uid = null, phone = null)
        }
        return@executeAuthenticated RepoResult.Success(sortParticipantsBySlot(enriched))
      }

      val tableErr = client.parseRawRpcError(tableRes, "")
      if (isMissingRelationError(tableRes.code(), "${tableErr.code} ${tableErr.message}")) {
        val fallbackResponse = client.restApi.getTournamentEntries(
          tournamentIdFilter = "eq.$cleanTournamentId",
          select = "id,tournament_id,user_id,slot_number,kills,rank,payout,created_at,in_game_name",
        )
        if (fallbackResponse.isSuccessful) {
          val enriched = enrichMissingParticipantProfiles(fallbackResponse.body().orEmpty()).map {
            it.copy(free_fire_uid = null, phone = null)
          }
          return@executeAuthenticated RepoResult.Success(sortParticipantsBySlot(enriched))
        }
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(fallbackResponse, "Failed to load match slots."),
          isUnauthorized = fallbackResponse.code() == 401,
        )
      }

      RepoResult.Error(
        message = tableErr.message.ifBlank { "Failed to load match slots." },
        isUnauthorized = tableRes.code() == 401,
      )
    }
  }

  suspend fun fetchJoinedCountsByTournamentIds(tournamentIds: List<String>): RepoResult<Map<String, Long>> {
    val cleanIds = tournamentIds.map { it.trim() }.filter { isValidUuid(it) }.distinct()
    if (cleanIds.isEmpty()) return RepoResult.Success(emptyMap())
    val filter = "in.(${cleanIds.joinToString(",")})"
    return authRepository.executeAuthenticated {
      val primaryRes = client.restApi.getTournamentParticipantsForIds(tournamentIdInFilter = filter)
      if (primaryRes.isSuccessful) {
        val primaryRows = primaryRes.body().orEmpty()
        val effectiveRows = if (primaryRows.isNotEmpty()) {
          primaryRows
        } else {
          runCatching {
            val legacyRes = client.restApi.getTournamentEntriesForIds(tournamentIdInFilter = filter)
            if (legacyRes.isSuccessful) legacyRes.body().orEmpty() else emptyList()
          }.getOrDefault(emptyList())
        }
        val grouped = effectiveRows
          .map { it.tournament_id.trim() }
          .filter { it.isNotEmpty() }
          .groupingBy { it }
          .eachCount()
          .mapValues { it.value.toLong() }
        val fullMap = cleanIds.associateWith { id -> grouped[id] ?: 0L }
        return@executeAuthenticated RepoResult.Success(fullMap)
      }

      val err = client.parseRawRpcError(primaryRes, "")
      if (isMissingRelationError(primaryRes.code(), "${err.code} ${err.message}")) {
        val legacyRes = client.restApi.getTournamentEntriesForIds(tournamentIdInFilter = filter)
        if (legacyRes.isSuccessful) {
          val grouped = legacyRes.body().orEmpty()
            .map { it.tournament_id.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .mapValues { it.value.toLong() }
          return@executeAuthenticated RepoResult.Success(cleanIds.associateWith { id -> grouped[id] ?: 0L })
        }
      }

      RepoResult.Error(
        message = err.message.ifBlank { "Failed to count tournament participants." },
        isUnauthorized = primaryRes.code() == 401,
      )
    }
  }

  suspend fun fetchFilledSlotsCount(tournamentId: String): RepoResult<Long> {
    val cleanTournamentId = tournamentId.trim()
    if (!isValidUuid(cleanTournamentId)) {
      return RepoResult.Success(0L)
    }
    return authRepository.executeAuthenticated {
      val response = client.restApi.getTournamentParticipantsCountHead(
        tournamentIdFilter = "eq.$cleanTournamentId"
      )
      if (response.isSuccessful) {
        val count = client.parseContentRangeTotal(response) ?: 0L
        return@executeAuthenticated RepoResult.Success(count)
      }
      val err = client.parseRawRpcError(response, "")
      if (isMissingRelationError(response.code(), "${err.code} ${err.message}")) {
        val legacyResponse = client.restApi.getTournamentEntriesCountHead(
          tournamentIdFilter = "eq.$cleanTournamentId"
        )
        if (legacyResponse.isSuccessful) {
          return@executeAuthenticated RepoResult.Success(client.parseContentRangeTotal(legacyResponse) ?: 0L)
        }
      }
      RepoResult.Error(
        message = err.message.ifBlank { "Failed to count match slots." },
        isUnauthorized = response.code() == 401,
      )
    }
  }

  suspend fun joinTournament(
    tournamentId: String,
    userId: String,
    entryFee: Double = 0.0,
    slotNumber: Int? = null,
  ): RepoResult<TournamentEntry> {
    val cleanTournamentId = tournamentId.trim()
    val cleanUserId = userId.trim()
    if (!isValidUuid(cleanTournamentId)) {
      runCatching {
        android.util.Log.e(
          "TournamentRepository",
          "joinTournament blocked due to invalid tournamentId='$tournamentId'"
        )
      }
      return RepoResult.Error("Invalid tournament ID. Please refresh matches and try again.")
    }
    if (!isValidUuid(cleanUserId)) {
      runCatching {
        android.util.Log.e(
          "TournamentRepository",
          "joinTournament blocked due to invalid userId='$userId'"
        )
      }
      return RepoResult.Error("Invalid player account ID. Please sign out and sign in again.")
    }

    return authRepository.executeAuthenticated {
      var rpcResponse = client.restApi.joinTournamentAtomic(
        JoinTournamentAtomicRpcRequest(
          p_tournament_id = cleanTournamentId,
          p_desired_slot = slotNumber,
        )
      )

      // Support RPC deployments that define only `join_tournament_atomic(p_tournament_id uuid)`
      if (!rpcResponse.isSuccessful && slotNumber != null) {
        val initialErr = client.parseRawRpcError(rpcResponse, "")
        val signatureMismatch = initialErr.httpStatus == 404 ||
          initialErr.code.equals("PGRST202", ignoreCase = true) ||
          initialErr.message.contains("could not find the function", ignoreCase = true)
        if (signatureMismatch) {
          rpcResponse = client.restApi.joinTournamentAtomic(
            JoinTournamentAtomicRpcRequest(
              p_tournament_id = cleanTournamentId,
              p_desired_slot = null,
            )
          )
        } else {
          val codeLabel = initialErr.code?.takeIf { it.isNotBlank() }?.let { "[$it] " }.orEmpty()
          val detailsLabel = initialErr.details?.takeIf { it.isNotBlank() && it != initialErr.message }?.let { " ($it)" }.orEmpty()
          val exactError = "${codeLabel}${initialErr.message}${detailsLabel} (HTTP ${initialErr.httpStatus})"
          return@executeAuthenticated RepoResult.Error(
            message = exactError,
            isUnauthorized = initialErr.httpStatus == 401,
          )
        }
      }

      if (rpcResponse.isSuccessful) {
        val rawBody = rpcResponse.body()?.string().orEmpty()
        return@executeAuthenticated parseJoinTournamentRpcPayload(
          moshi = client.moshi,
          rawJson = rawBody,
          tournamentId = cleanTournamentId,
          userId = cleanUserId,
          fallbackSlot = slotNumber,
        )
      }

      val parsed = client.parseRawRpcError(rpcResponse, "Unable to join this match.")
      val codeLabel = parsed.code?.takeIf { it.isNotBlank() }?.let { "[$it] " }.orEmpty()
      val detailsLabel = parsed.details?.takeIf { it.isNotBlank() && it != parsed.message }?.let { " ($it)" }.orEmpty()
      val exactError = "${codeLabel}${parsed.message}${detailsLabel} (HTTP ${parsed.httpStatus})"

      val isMissingRpc = parsed.httpStatus == 404 ||
        parsed.code.equals("PGRST202", ignoreCase = true) ||
        parsed.message.contains("could not find the function", ignoreCase = true)

      val message = if (isMissingRpc) {
        "$exactError — Run supabase/join_tournament_atomic.sql in Supabase SQL Editor."
      } else {
        exactError
      }

      RepoResult.Error(
        message = message,
        isUnauthorized = parsed.httpStatus == 401,
      )
    }
  }

  suspend fun fetchNotices(): RepoResult<List<Notice>> {
    return authRepository.executeRestCall("Failed to load notices.") {
      client.restApi.getNotices()
    }
  }

  suspend fun fetchModeBanners(): RepoResult<Map<String, String>> {
    return authRepository.executeAuthenticated {
      val response = runCatching { client.restApi.getModeBanners() }.getOrNull()
        ?: return@executeAuthenticated RepoResult.Success(emptyMap())
      if (!response.isSuccessful) {
        // Table may not yet be created in Supabase; fall back cleanly to bundled drawables / local cache.
        return@executeAuthenticated RepoResult.Success(emptyMap())
      }
      val map = response.body().orEmpty()
        .filter { it.mode_key.isNotBlank() && it.banner_url.isNotBlank() }
        .associate { it.mode_key.trim().lowercase() to it.banner_url.trim() }
      RepoResult.Success(map)
    }
  }
}
