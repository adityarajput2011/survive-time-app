package com.example.data.repository

import com.example.BuildConfig
import com.example.data.model.AdminAdjustWalletRpcRequest
import com.example.data.model.AdminDeleteTournamentRpcRequest
import com.example.data.model.AdminModerateWalletRequest3ArgRpcRequest
import com.example.data.model.AdminModerateWalletRequestMinimalRpcRequest
import com.example.data.model.AdminModerateWalletRequestRpcRequest
import com.example.data.model.AdminRemoveLeaderboardRpcRequest
import com.example.data.model.BannedPhone
import com.example.data.model.BannedPhoneInsertRequest
import com.example.data.model.ClearOldTransactionsRpcRequest
import com.example.data.model.ModeBannerUpsertRequest
import com.example.data.model.Notice
import com.example.data.model.NoticeInsertRequest
import com.example.data.model.Profile
import com.example.data.model.SendRoomNotificationRequest
import com.example.data.model.StorageSignRequest
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentInsertRequest
import com.example.data.model.TournamentParticipantUpdateRequest
import com.example.data.model.TournamentUpdateRequest
import com.example.data.model.WalletLedgerEntry
import com.example.data.model.WalletRequest
import com.example.data.model.WalletRequestRedeemCodeUpdate
import com.example.data.model.WalletRequestStatusOnlyUpdate
import com.example.data.model.WalletRequestStatusUpdate
import com.example.data.model.WalletRequestUtrFallbackUpdate
import com.example.data.model.WalletTransactionInsertRequest
import com.example.data.remote.ParsedSupabaseError
import com.example.data.remote.SupabaseClient
import com.example.ui.components.effectiveStartRaw
import com.example.ui.components.normalizeModeLabel
import com.example.ui.components.parseIsoToEpochMillis
import com.example.ui.components.sortTournamentsChronologically
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class RoomSaveResult(
  val tournament: Tournament,
  val notificationMessage: String,
)

enum class EarningsStatus(val label: String) {
  CREDITED("Credited"),
  PENDING("Pending"),
  NO_PRIZE("No Prize"),
}

data class StagedPlayerResult(
  val rank: Int = 1,
  val kills: Int = 0,
  val earnedAmount: Double = 0.0,
  val status: EarningsStatus = EarningsStatus.CREDITED,
)

data class DummyLobbyPlayer(
  val id: String,
  val slotNumber: Int,
  val ign: String,
  val phone: String = "919999900000",
  val uid: String,
)

enum class AdminVerifyMode {
  PIN,
  PHONE,
}

data class AdminDashboardSnapshot(
  val registeredPlayerCount: Long?,
  val tournaments: List<Tournament>,
  val slotCountsByTournamentId: Map<String, Long>,
  val walletRequests: List<WalletRequest>,
  val players: List<Profile>,
  val bannedPhones: List<BannedPhone>,
  val bannedTableAvailable: Boolean,
  val walletTransactionsByUserId: Map<String, List<WalletLedgerEntry>> = emptyMap(),
  val entriesByUserId: Map<String, List<TournamentEntry>> = emptyMap(),
)

const val ADMIN_PHONE = "6203098554"

fun normalizePhone10(raw: String?): String = normalizeIndianPhone10(raw)

/**
 * Strict Admin Guard: ONLY normalized Indian phone 6203098554 (+916203098554).
 * Database `role == "admin"` alone is intentionally rejected so no non-authorized phone can enter.
 */
fun isAuthorizedAdminProfile(profile: Profile?): Boolean {
  if (profile == null) return false
  val normalizedPhone = normalizePhone10(profile.phone)
  return normalizedPhone == ADMIN_PHONE
}

class AdminStatsRepository(
  private val client: SupabaseClient,
  private val authRepository: AuthRepository,
  private val firestoreConfigRepository: FirestoreConfigRepository? = null,
) {
  companion object {
    const val AUTHORIZED_ADMIN_DIGITS10 = ADMIN_PHONE
  }

  suspend fun fetchAdminGateMaxAttempts(): Int {
    return firestoreConfigRepository?.fetchAdminGateConfig()?.maxAttempts ?: 5
  }

  /**
   * Queries exact registered player count using Supabase PostgREST Count.EXACT head request
   * (`HEAD /rest/v1/profiles?select=id` with `Prefer: count=exact`).
   */
  suspend fun fetchExactRegisteredPlayerCount(): RepoResult<Long> {
    return authRepository.executeAuthenticated {
      val response = client.restApi.getProfilesExactCountHead(select = "id")
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Failed to query exact player count."),
          isUnauthorized = response.code() == 401,
        )
      }
      val exactCount = client.parseContentRangeTotal(response)
        ?: return@executeAuthenticated RepoResult.Error(
          "Server did not return Content-Range exact count header."
        )
      RepoResult.Success(exactCount)
    }
  }

  suspend fun verifyAdminGate(
    mode: AdminVerifyMode,
    input: String,
    @Suppress("UNUSED_PARAMETER") subAdminPhones: List<String> = emptyList(),
  ): RepoResult<Profile> {
    val cleanInput = input.trim()
    val gateConfig = firestoreConfigRepository?.fetchAdminGateConfig()
    if (gateConfig != null && !gateConfig.enabled) {
      return RepoResult.Error("Admin panel is currently disabled.")
    }
    // Strictly lock authorized admin phone to 6203098554 regardless of remote doc drift
    val requiredPhone = AUTHORIZED_ADMIN_DIGITS10
    if (gateConfig != null && gateConfig.normalizedAuthorizedPhone != requiredPhone) {
      return RepoResult.Error("Admin gate phone mismatch. Access denied.")
    }

    when (mode) {
      AdminVerifyMode.PIN -> {
        if (gateConfig?.hasPinHash == true) {
          if (!gateConfig.verifyPin(cleanInput)) {
            return RepoResult.Error("Incorrect Admin PIN.")
          }
        } else {
          val configuredPin = BuildConfig.ADMIN_PANEL_PIN.trim()
          if (configuredPin.isBlank() || configuredPin.equals("UNCONFIGURED", ignoreCase = true)) {
            return RepoResult.Error(
              "Admin PIN is not configured (optional). Sign in with Authorized Phone (+91$requiredPhone)."
            )
          }
          val matches = MessageDigest.isEqual(
            cleanInput.toByteArray(Charsets.UTF_8),
            configuredPin.toByteArray(Charsets.UTF_8),
          )
          if (!matches) {
            return RepoResult.Error("Incorrect Admin PIN.")
          }
        }
      }
      AdminVerifyMode.PHONE -> {
        val digits10 = normalizePhone10(cleanInput)
        if (digits10.length != 10 || digits10 != requiredPhone) {
          return RepoResult.Error("Unauthorized mobile number. Authorized Admin Phone is +91$requiredPhone.")
        }
      }
    }

    // Verify active Supabase session AND confirm the logged-in Supabase profile phone is strictly 6203098554
    return when (val profileResult = authRepository.refreshCurrentProfile()) {
      is RepoResult.Success -> {
        val profilePhone = normalizePhone10(profileResult.data.phone)
        if (profilePhone != requiredPhone) {
          RepoResult.Error("Access denied: your signed-in phone must be +91$requiredPhone.")
        } else {
          RepoResult.Success(profileResult.data)
        }
      }
      is RepoResult.Error -> RepoResult.Error("Supabase verification failed: ${profileResult.message}")
    }
  }

  suspend fun fetchAdminDashboard(): RepoResult<AdminDashboardSnapshot> {
    val profileCheck = authRepository.refreshCurrentProfile()
    if (profileCheck !is RepoResult.Success || !isAuthorizedAdminProfile(profileCheck.data)) {
      return RepoResult.Error("Access denied: authorized admin account required.")
    }
    return authRepository.executeAuthenticated {
      coroutineScope {
        val countDeferred = async { client.restApi.getProfilesExactCountHead(select = "id") }
        val tournamentsDeferred = async { client.restApi.getTournaments(offset = 0, limit = 100) }
        val walletDeferred = async { client.restApi.getAllWalletRequests(limit = 150) }
        val profilesDeferred = async { client.restApi.getAllProfiles(limit = 100) }
        val walletTxDeferred = async {
          runCatching { client.restApi.getAllWalletTransactions(limit = 500) }.getOrNull()
        }
        val allEntriesDeferred = async {
          runCatching { client.restApi.getAllTournamentParticipants(limit = 500) }.getOrNull()
        }
        val bannedDeferred = async {
          runCatching { client.restApi.getBannedPhones() }.getOrNull()
        }

        val countRes = countDeferred.await()
        val tournamentsRes = tournamentsDeferred.await()
        val walletRes = walletDeferred.await()
        val profilesRes = profilesDeferred.await()
        val walletTxRes = walletTxDeferred.await()
        val allEntriesRes = allEntriesDeferred.await()
        val bannedRes = bannedDeferred.await()

        if (!tournamentsRes.isSuccessful) {
          return@coroutineScope RepoResult.Error(
            message = client.parseErrorMessage(tournamentsRes, "Failed to load tournaments."),
            isUnauthorized = tournamentsRes.code() == 401,
          )
        }

        val tournaments = sortTournamentsChronologically(
          tournamentsRes.body().orEmpty().filterNot { it.status.trim().equals("archived", ignoreCase = true) }
        )
        val targetIds = tournaments.take(40).mapNotNull { t ->
          t.resolvedId().takeIf { TournamentRepository.isValidUuid(it) }
        }
        val slotCounts: Map<String, Long> = if (targetIds.isEmpty()) {
          emptyMap()
        } else {
          val filter = "in.(${targetIds.joinToString(",")})"
          val primaryBatch = runCatching {
            client.restApi.getTournamentParticipantsForIds(tournamentIdInFilter = filter)
          }.getOrNull()
          val rows = when {
            primaryBatch != null && primaryBatch.isSuccessful -> primaryBatch.body().orEmpty()
            else -> {
              val legacyBatch = runCatching {
                client.restApi.getTournamentEntriesForIds(tournamentIdInFilter = filter)
              }.getOrNull()
              if (legacyBatch != null && legacyBatch.isSuccessful) legacyBatch.body().orEmpty() else emptyList()
            }
          }
          val grouped = rows.map { it.tournament_id.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .mapValues { it.value.toLong() }
          targetIds.associateWith { id -> grouped[id] ?: 0L }
        }

        val exactCount = if (countRes.isSuccessful) client.parseContentRangeTotal(countRes) else null
        val walletRequests = if (walletRes.isSuccessful) walletRes.body().orEmpty() else emptyList()
        val players = if (profilesRes.isSuccessful) profilesRes.body().orEmpty() else emptyList()
        val walletTxByUser = if (walletTxRes != null && walletTxRes.isSuccessful) {
          walletTxRes.body().orEmpty().groupBy { it.user_id }
        } else {
          emptyMap()
        }
        val entriesByUser = if (allEntriesRes != null && allEntriesRes.isSuccessful) {
          allEntriesRes.body().orEmpty().groupBy { it.resolvedUserId() }
        } else {
          emptyMap()
        }
        val bannedAvailable = bannedRes != null && bannedRes.isSuccessful
        val bannedList = if (bannedAvailable) bannedRes?.body().orEmpty() else emptyList()

        RepoResult.Success(
          AdminDashboardSnapshot(
            registeredPlayerCount = exactCount ?: players.size.toLong(),
            tournaments = tournaments,
            slotCountsByTournamentId = slotCounts,
            walletRequests = walletRequests,
            players = players,
            bannedPhones = bannedList,
            bannedTableAvailable = bannedAvailable,
            walletTransactionsByUserId = walletTxByUser,
            entriesByUserId = entriesByUser,
          )
        )
      }
    }
  }

  suspend fun createTournament(request: TournamentInsertRequest): RepoResult<Tournament> {
    return authRepository.executeAuthenticated {
      val response = client.restApi.createTournament(request)
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Failed to create tournament."),
          isUnauthorized = response.code() == 401,
        )
      }
      val created = response.body()?.firstOrNull()
        ?: return@executeAuthenticated RepoResult.Error("Tournament created but no record was returned.")
      RepoResult.Success(created)
    }
  }

  suspend fun updateTournament(id: String, request: TournamentUpdateRequest): RepoResult<Tournament> {
    return authRepository.executeAuthenticated {
      val response = client.restApi.updateTournament(idFilter = "eq.$id", body = request)
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Failed to update tournament."),
          isUnauthorized = response.code() == 401,
        )
      }
      val updated = response.body()?.firstOrNull()
        ?: return@executeAuthenticated RepoResult.Error("Tournament update returned empty response.")
      RepoResult.Success(updated)
    }
  }

  data class DeleteTournamentResult(
    val hardDeleted: Boolean,
    val refundedCount: Int = 0,
    val refundPerPlayer: Double = 0.0,
  )

  suspend fun deleteTournament(id: String): RepoResult<Boolean> {
    return when (val res = deleteTournamentWithSummary(id)) {
      is RepoResult.Success -> RepoResult.Success(res.data.hardDeleted)
      is RepoResult.Error -> res
    }
  }

  suspend fun deleteTournamentWithSummary(id: String): RepoResult<DeleteTournamentResult> {
    val cleanId = id.trim()
    if (!TournamentRepository.isValidUuid(cleanId)) {
      return RepoResult.Error("Invalid tournament ID.")
    }
    return deleteRefundMutex.withLock {
      authRepository.executeAuthenticated {
        // 1. Prefer the atomic SQL RPC when deployed on Supabase (advisory + unique lock table, zero duplicates).
        val rpcAttempt = try {
          client.restApi.adminDeleteTournamentWithRefund(
            AdminDeleteTournamentRpcRequest(p_tournament_id = cleanId)
          )
        } catch (_: Exception) {
          null
        }

        if (rpcAttempt != null) {
          if (rpcAttempt.isSuccessful) {
            val raw = runCatching { rpcAttempt.body()?.string() }.getOrNull().orEmpty()
            val json = runCatching { if (raw.isBlank()) null else JSONObject(raw) }.getOrNull()
            val archived = json?.optBoolean("archived", false) ?: false
            val refundedCount = json?.optInt("refunded_count", 0) ?: 0
            val refundPerPlayer = json?.optDouble("refunded_amount_per_player", 0.0)
              ?.takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
            return@executeAuthenticated RepoResult.Success(
              DeleteTournamentResult(
                hardDeleted = !archived,
                refundedCount = refundedCount,
                refundPerPlayer = refundPerPlayer,
              )
            )
          }
          val parsed = client.parseRawRpcError(rpcAttempt, "")
          val rpcMissing = rpcAttempt.code() == 404 ||
            parsed.code.equals("PGRST202", ignoreCase = true) ||
            parsed.message.contains("could not find the function", ignoreCase = true)
          if (!rpcMissing) {
            return@executeAuthenticated RepoResult.Error(
              message = parsed.message.ifBlank { "Failed to delete tournament." },
              isUnauthorized = rpcAttempt.code() == 401,
            )
          }
        }

        // 2. Fallback REST flow when admin_delete_tournament_with_refund RPC is not yet installed.
        val tRes = try {
          client.restApi.getTournamentById(idFilter = "eq.$cleanId")
        } catch (e: Exception) {
          return@executeAuthenticated RepoResult.Error(
            message = e.message ?: "Failed to load tournament details before delete.",
          )
        }
        if (!tRes.isSuccessful) {
          return@executeAuthenticated RepoResult.Error(
            message = client.parseErrorMessage(tRes, "Failed to load tournament details before delete."),
            isUnauthorized = tRes.code() == 401,
          )
        }
        val tournament = tRes.body()?.firstOrNull()
          ?: return@executeAuthenticated RepoResult.Error("Tournament not found.")

        val status = tournament.status.trim().lowercase(Locale.US)
        if (status == "completed" || status == "finished" || status == "ended") {
          // Soft-delete (archive) completed matches so Postgres ON DELETE CASCADE does not wipe
          // tournament_participants — every joined player keeps a full snapshot in Match History
          // with zero refunds issued.
          val archiveRes = try {
            client.restApi.updateTournament(
              idFilter = "eq.$cleanId",
              body = TournamentUpdateRequest(status = "archived"),
            )
          } catch (e: Exception) {
            return@executeAuthenticated RepoResult.Error(
              message = "Failed to remove completed match from active console: ${e.message ?: "network error"}",
            )
          }
          if (!archiveRes.isSuccessful) {
            return@executeAuthenticated RepoResult.Error(
              message = client.parseErrorMessage(
                archiveRes,
                "Failed to archive completed match (check tournaments.status constraints).",
              ),
              isUnauthorized = archiveRes.code() == 401,
            )
          }
          return@executeAuthenticated RepoResult.Success(DeleteTournamentResult(hardDeleted = false))
        }

        val entryFee = tournament.entry_fee.coerceAtLeast(0.0)
        var refundedCount = 0
        if ((status == "upcoming" || status == "live") && entryFee > 0.0) {
          val participantsRes = try {
            client.restApi.getTournamentParticipantsTable(tournamentIdFilter = "eq.$cleanId")
          } catch (e: Exception) {
            return@executeAuthenticated RepoResult.Error(
              message = e.message ?: "Failed to load tournament participants for refund.",
            )
          }
          val entries = if (participantsRes.isSuccessful) {
            participantsRes.body().orEmpty()
          } else {
            val pErr = client.parseErrorMessage(participantsRes, "Failed to load participants.")
            val missingTable = participantsRes.code() == 404 ||
              pErr.contains("does not exist", ignoreCase = true) ||
              pErr.contains("schema cache", ignoreCase = true)
            if (!missingTable) {
              return@executeAuthenticated RepoResult.Error(
                message = pErr,
                isUnauthorized = participantsRes.code() == 401,
              )
            }
            val legacy = try {
              client.restApi.getTournamentEntries(tournamentIdFilter = "eq.$cleanId")
            } catch (e: Exception) {
              return@executeAuthenticated RepoResult.Error(
                message = e.message ?: "Failed to load tournament entries for refund.",
              )
            }
            if (!legacy.isSuccessful) {
              return@executeAuthenticated RepoResult.Error(
                message = client.parseErrorMessage(legacy, "Failed to load tournament entries for refund."),
                isUnauthorized = legacy.code() == 401,
              )
            }
            legacy.body().orEmpty()
          }

          val modeUpper = normalizeModeLabel(tournament.mode)
            .uppercase(Locale.US)
            .ifBlank { tournament.title.trim().uppercase(Locale.US) }
            .ifBlank { "MATCH" }
          val refundTitle = "Match refund: $modeUpper"
          val refundLockTag = "[tid:$cleanId]"
          val refundTimestamp = tournament.effectiveStartRaw?.trim()?.takeIf { it.isNotEmpty() }
            ?: tournament.created_at?.trim()?.takeIf { it.isNotEmpty() }
          val refundAmountInt = entryFee.roundToInt()

          val distinctUids = entries
            .mapNotNull { it.resolvedUserId().trim().takeIf { uid -> TournamentRepository.isValidUuid(uid) } }
            .distinct()

          for (uid in distinctUids) {
            val lockKey = "$cleanId:$uid"
            // Check existing wallet_transactions refund row.
            val existingTxRes = runCatching {
              client.restApi.getWalletTransactionsForTournament(
                userIdFilter = "eq.$uid",
                tournamentIdFilter = "eq.$cleanId",
              )
            }.getOrNull()
            val alreadyInTx = existingTxRes?.isSuccessful == true &&
              existingTxRes.body().orEmpty().any { tx ->
                tx.type.equals("refund", ignoreCase = true)
              }
            if (alreadyInTx) {
              refundedTournamentPlayerKeys.add(lockKey)
              continue
            }

            // Check existing wallet_ledger credit containing [tid:<matchId>] to guard against partial-retry double credit.
            val existingLedgerRes = runCatching {
              client.restApi.getWalletLedger(userIdFilter = "eq.$uid", limit = 100)
            }.getOrNull()
            val alreadyInLedger = existingLedgerRes?.isSuccessful == true &&
              existingLedgerRes.body().orEmpty().any { ledger ->
                ledger.direction.equals("credit", ignoreCase = true) &&
                  (ledger.reason?.contains(refundLockTag, ignoreCase = true) == true)
              }
            if (alreadyInLedger) {
              refundedTournamentPlayerKeys.add(lockKey)
              continue
            }

            // Only credit the player's wallet ONCE per (tournament_id, player_id).
            val alreadyCreditedLocally = lockKey in refundedTournamentPlayerKeys
            if (!alreadyCreditedLocally) {
              val adjustRes = try {
                client.restApi.adminAdjustPlayerWallet(
                  AdminAdjustWalletRpcRequest(
                    p_user_id = uid,
                    p_direction = "credit",
                    p_amount = entryFee,
                    p_count_as_winnings = false,
                    p_reason = "$refundTitle $refundLockTag",
                  )
                )
              } catch (e: Exception) {
                return@executeAuthenticated RepoResult.Error(
                  message = "Refund failed before delete for player $uid: ${e.message ?: "network error"}",
                )
              }
              if (!adjustRes.isSuccessful) {
                return@executeAuthenticated RepoResult.Error(
                  message = "Refund failed before delete for player $uid: ${client.parseErrorMessage(adjustRes, "wallet adjustment failed")}",
                  isUnauthorized = adjustRes.code() == 401,
                )
              }
              refundedTournamentPlayerKeys.add(lockKey)
              refundedCount += 1
            }

            if (refundAmountInt > 0) {
              val txRes = try {
                client.restApi.createWalletTransaction(
                  WalletTransactionInsertRequest(
                    user_id = uid,
                    tournament_id = cleanId,
                    type = "refund",
                    status = "completed",
                    amount = refundAmountInt,
                    utr_ref = refundTitle,
                    created_at = refundTimestamp,
                  )
                )
              } catch (e: Exception) {
                return@executeAuthenticated RepoResult.Error(
                  message = "Refund transaction log failed before delete for player $uid: ${e.message ?: "network error"}",
                )
              }
              if (!txRes.isSuccessful) {
                val txErr = client.parseErrorMessage(txRes, "wallet transaction failed")
                val isDuplicateConflict = txRes.code() == 409 ||
                  txErr.contains("duplicate", ignoreCase = true) ||
                  txErr.contains("unique constraint", ignoreCase = true)
                if (!isDuplicateConflict) {
                  return@executeAuthenticated RepoResult.Error(
                    message = "Refund transaction log failed before delete for player $uid: $txErr",
                    isUnauthorized = txRes.code() == 401,
                  )
                }
              }
            }
          }
        }

        val response = try {
          client.restApi.deleteTournament(idFilter = "eq.$cleanId")
        } catch (e: Exception) {
          return@executeAuthenticated RepoResult.Error(
            message = e.message ?: "Failed to delete tournament.",
          )
        }
        if (!response.isSuccessful) {
          return@executeAuthenticated RepoResult.Error(
            message = client.parseErrorMessage(response, "Failed to delete tournament."),
            isUnauthorized = response.code() == 401,
          )
        }
        RepoResult.Success(
          DeleteTournamentResult(
            hardDeleted = true,
            refundedCount = refundedCount,
            refundPerPlayer = if (refundedCount > 0) entryFee else 0.0,
          )
        )
      }
    }
  }

  suspend fun fetchTournamentPlayers(tournamentId: String): RepoResult<List<TournamentEntry>> {
    val cleanId = tournamentId.trim()
    if (!TournamentRepository.isValidUuid(cleanId)) {
      return RepoResult.Error("Invalid tournament ID.")
    }
    return authRepository.executeAuthenticated {
      val primary = runCatching {
        client.restApi.getTournamentParticipantsTable(tournamentIdFilter = "eq.$cleanId")
      }.getOrNull()
      val rawList = if (primary != null && primary.isSuccessful) {
        primary.body().orEmpty()
      } else {
        val legacy = client.restApi.getTournamentEntries(tournamentIdFilter = "eq.$cleanId")
        if (!legacy.isSuccessful) {
          return@executeAuthenticated RepoResult.Error(
            message = client.parseErrorMessage(legacy, "Failed to load tournament players."),
            isUnauthorized = legacy.code() == 401,
          )
        }
        legacy.body().orEmpty()
      }

      val userIds = rawList.mapNotNull { it.user_id?.trim() }.filter { it.isNotEmpty() }.distinct()
      val profilesMap = if (userIds.isNotEmpty()) {
        runCatching {
          val profRes = client.restApi.getAllProfiles(limit = 100)
          if (profRes.isSuccessful) profRes.body().orEmpty().associateBy { it.id } else emptyMap()
        }.getOrDefault(emptyMap())
      } else emptyMap()

      val enriched = rawList.map { entry ->
        val prof = entry.user_id.let { profilesMap[it] }
        if (prof != null) {
          entry.copy(
            phone = entry.phone ?: prof.phone,
            in_game_name = if (entry.in_game_name?.isNotBlank() == true) entry.in_game_name else (prof.in_game_name ?: prof.email.orEmpty()),
          )
        } else {
          entry
        }
      }.sortedBy { it.slot_number ?: 999 }
      RepoResult.Success(enriched)
    }
  }

  suspend fun saveRoomAndNotify(
    tournamentId: String,
    roomId: String,
    roomPassword: String,
    setLiveNow: Boolean,
    showPublicly: Boolean,
    matchTitle: String,
    realCount: Int,
  ): RepoResult<RoomSaveResult> {
    val cleanId = tournamentId.trim()
    if (!TournamentRepository.isValidUuid(cleanId)) {
      return RepoResult.Error("Invalid tournament ID.")
    }
    return authRepository.executeAuthenticated {
      val primaryReq = TournamentUpdateRequest(
        room_id = roomId.trim(),
        room_password = roomPassword.trim(),
        status = if (setLiveNow) "live" else null,
        show_room_publicly = showPublicly,
      )
      val res = try {
        client.restApi.updateTournament(idFilter = "eq.$cleanId", body = primaryReq)
      } catch (e: Exception) {
        return@executeAuthenticated RepoResult.Error(
          message = e.message ?: "Failed to update room credentials.",
        )
      }

      val updated = if (res.isSuccessful) {
        res.body()?.firstOrNull()
          ?: return@executeAuthenticated RepoResult.Error("Room updated but empty response.")
      } else {
        val primaryErr = client.parseErrorMessage(res, "Failed to update room credentials.")
        val missingShowPubliclyCol = primaryErr.contains("show_room_publicly", ignoreCase = true) && (
          primaryErr.contains("column", ignoreCase = true) ||
            primaryErr.contains("schema cache", ignoreCase = true) ||
            primaryErr.contains("does not exist", ignoreCase = true) ||
            primaryErr.contains("PGRST204", ignoreCase = true)
          )
        if (!missingShowPubliclyCol) {
          return@executeAuthenticated RepoResult.Error(
            message = primaryErr,
            isUnauthorized = res.code() == 401,
          )
        }

        val fallbackReq = TournamentUpdateRequest(
          room_id = roomId.trim(),
          room_password = roomPassword.trim(),
          status = if (setLiveNow) "live" else null,
        )
        val fallbackRes = try {
          client.restApi.updateTournament(idFilter = "eq.$cleanId", body = fallbackReq)
        } catch (e: Exception) {
          return@executeAuthenticated RepoResult.Error(
            message = e.message ?: "Failed to update room credentials.",
          )
        }
        if (!fallbackRes.isSuccessful) {
          return@executeAuthenticated RepoResult.Error(
            message = client.parseErrorMessage(fallbackRes, "Failed to update room credentials."),
            isUnauthorized = fallbackRes.code() == 401,
          )
        }
        fallbackRes.body()?.firstOrNull()
          ?: return@executeAuthenticated RepoResult.Error("Room updated but empty response.")
      }

      // Send Room ID push notification via Firebase (FCM) sender endpoint without failing room save.
      val notificationMessage = sendRoomPushViaFcmBestEffort(
        tournamentId = cleanId,
        matchTitle = matchTitle,
        roomId = roomId.trim(),
        roomPassword = roomPassword.trim(),
      )

      RepoResult.Success(
        RoomSaveResult(
          tournament = updated,
          notificationMessage = notificationMessage,
        )
      )
    }
  }

  private suspend fun sendRoomPushViaFcmBestEffort(
    tournamentId: String,
    matchTitle: String,
    roomId: String,
    roomPassword: String,
  ): String {
    val senderUrl = BuildConfig.FCM_SENDER_URL.trim()
    if (senderUrl.isBlank() ||
      senderUrl.equals("UNCONFIGURED", ignoreCase = true) ||
      (!senderUrl.startsWith("https://") && !senderUrl.startsWith("http://"))
    ) {
      return "Room credentials saved. Push skipped (set FCM_SENDER_URL secret to enable FCM push)."
    }

    val tokens = try {
      val participantsRes = client.restApi.getTournamentParticipantsTable(tournamentIdFilter = "eq.$tournamentId")
      val rows = if (participantsRes.isSuccessful) {
        participantsRes.body().orEmpty()
      } else {
        val legacyRes = client.restApi.getTournamentEntries(tournamentIdFilter = "eq.$tournamentId")
        if (legacyRes.isSuccessful) legacyRes.body().orEmpty() else emptyList()
      }
      val userIds = rows.mapNotNull { it.user_id?.trim() }
        .filter { TournamentRepository.isValidUuid(it) }
        .distinct()
      if (userIds.isEmpty()) {
        return "Room credentials saved. No joined players to notify yet."
      }
      val idInFilter = "in.(${userIds.joinToString(",")})"
      val profRes = client.restApi.getProfilesByIds(idInFilter = idInFilter, select = "id,fcm_token")
      if (!profRes.isSuccessful) {
        return "Room credentials saved. Could not read player FCM tokens."
      }
      profRes.body().orEmpty()
        .mapNotNull { it.fcm_token?.trim()?.takeIf(String::isNotEmpty) }
        .distinct()
    } catch (_: Exception) {
      return "Room credentials saved. Could not read player FCM tokens."
    }

    if (tokens.isEmpty()) {
      return "Room credentials saved. No FCM device tokens registered yet."
    }

    return withContext(Dispatchers.IO) {
      try {
        val payload = JSONObject().apply {
          put("tournament_id", tournamentId)
          put("title", matchTitle)
          put("room_id", roomId)
          put("room_password", roomPassword)
          put("tokens", JSONArray(tokens))
        }.toString()
        val request = Request.Builder()
          .url(senderUrl)
          .post(payload.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
          .build()
        OkHttpClient().newCall(request).execute().use { resp ->
          if (resp.isSuccessful) {
            "Room credentials saved & FCM push sent to ${tokens.size} device(s)."
          } else {
            "Room credentials saved. FCM push returned HTTP ${resp.code}."
          }
        }
      } catch (_: Exception) {
        "Room credentials saved. FCM push endpoint unreachable."
      }
    }
  }

  suspend fun saveAllStagedResults(
    tournament: Tournament,
    stagedResults: Map<String, StagedPlayerResult>,
    markCompleted: Boolean,
  ): RepoResult<Unit> {
    val cleanId = tournament.resolvedId()
    if (!TournamentRepository.isValidUuid(cleanId)) {
      return RepoResult.Error("Invalid tournament ID.")
    }
    if (stagedResults.isEmpty() && !markCompleted) {
      return RepoResult.Error("No staged results to save.")
    }
    return authRepository.executeAuthenticated {
      val adminUuid = (authRepository.refreshCurrentProfile() as? RepoResult.Success)
        ?.data?.id?.trim()?.takeIf { TournamentRepository.isValidUuid(it) }
      val matchStartIso = tournament.starts_at?.trim()?.takeIf { it.isNotEmpty() }
      for ((userId, result) in stagedResults) {
        val cleanUserId = userId.trim()
        if (cleanUserId.isEmpty()) continue

        val participantUpdate = TournamentParticipantUpdateRequest(
          kills = result.kills,
          rank = result.rank,
          payout = result.earnedAmount,
        )
        val pRes = try {
          client.restApi.updateTournamentParticipant(
            tournamentIdFilter = "eq.$cleanId",
            userIdFilter = "eq.$cleanUserId",
            body = participantUpdate,
          )
        } catch (e: Exception) {
          return@executeAuthenticated RepoResult.Error(
            message = "Failed to save participant result for $cleanUserId: ${e.message ?: "network error"}",
          )
        }
        if (!pRes.isSuccessful) {
          val pErr = client.parseErrorMessage(pRes, "Failed to update participant result.")
          val missingTable = pRes.code() == 404 ||
            pErr.contains("does not exist", ignoreCase = true) ||
            pErr.contains("schema cache", ignoreCase = true)
          if (!missingTable) {
            return@executeAuthenticated RepoResult.Error(
              message = "Failed to save participant result for $cleanUserId: $pErr",
              isUnauthorized = pRes.code() == 401,
            )
          }
          val legacyRes = try {
            client.restApi.updateTournamentEntry(
              tournamentIdFilter = "eq.$cleanId",
              userIdFilter = "eq.$cleanUserId",
              body = participantUpdate,
            )
          } catch (e: Exception) {
            return@executeAuthenticated RepoResult.Error(
              message = "Failed to save entry result for $cleanUserId: ${e.message ?: "network error"}",
            )
          }
          if (!legacyRes.isSuccessful) {
            return@executeAuthenticated RepoResult.Error(
              message = "Failed to save entry result for $cleanUserId: ${client.parseErrorMessage(legacyRes, "entry update failed")}",
              isUnauthorized = legacyRes.code() == 401,
            )
          }
        }

        if (result.status == EarningsStatus.CREDITED && result.earnedAmount > 0.0) {
          val walletRes = try {
            client.restApi.adminAdjustPlayerWallet(
              AdminAdjustWalletRpcRequest(
                p_user_id = cleanUserId,
                p_direction = "credit",
                p_amount = result.earnedAmount,
                p_count_as_winnings = true,
                p_reason = "Match Prize: ${tournament.title} (Rank #${result.rank}, ${result.kills} kills)",
              )
            )
          } catch (e: Exception) {
            return@executeAuthenticated RepoResult.Error(
              message = "Failed to credit winnings for $cleanUserId: ${e.message ?: "network error"}",
            )
          }
          if (!walletRes.isSuccessful) {
            return@executeAuthenticated RepoResult.Error(
              message = "Failed to credit winnings for $cleanUserId: ${client.parseErrorMessage(walletRes, "wallet payout failed")}",
              isUnauthorized = walletRes.code() == 401,
            )
          }

          val prizeAmountInt = result.earnedAmount.roundToInt()
          if (prizeAmountInt > 0) {
            val txRes = try {
              client.restApi.createWalletTransaction(
                WalletTransactionInsertRequest(
                  user_id = cleanUserId,
                  tournament_id = cleanId,
                  type = "prize",
                  status = "completed",
                  amount = prizeAmountInt,
                  utr_ref = "Tournament Prize • ${tournament.title}",
                  created_at = matchStartIso,
                )
              )
            } catch (e: Exception) {
              return@executeAuthenticated RepoResult.Error(
                message = "Payout credited, but failed to log transaction for $cleanUserId: ${e.message ?: "network error"}",
              )
            }
            if (!txRes.isSuccessful) {
              return@executeAuthenticated RepoResult.Error(
                message = "Payout credited, but failed to log transaction for $cleanUserId: ${client.parseErrorMessage(txRes, "wallet transaction failed")}",
                isUnauthorized = txRes.code() == 401,
              )
            }
          }
        }
      }

      if (markCompleted) {
        val statusRes = try {
          client.restApi.updateTournament(
            idFilter = "eq.$cleanId",
            body = TournamentUpdateRequest(status = "completed"),
          )
        } catch (e: Exception) {
          return@executeAuthenticated RepoResult.Error(
            message = "Failed to mark match completed: ${e.message ?: "network error"}",
          )
        }
        if (!statusRes.isSuccessful) {
          return@executeAuthenticated RepoResult.Error(
            message = "Failed to mark match completed: ${client.parseErrorMessage(statusRes, "status update failed")}",
            isUnauthorized = statusRes.code() == 401,
          )
        }

        val noticeRes = try {
          client.restApi.createNotice(
            NoticeInsertRequest(
              title = "Match Completed • ${tournament.title}",
              message = "Results declared! Match is now moved to Match History.",
              active = true,
            )
          )
        } catch (e: Exception) {
          return@executeAuthenticated RepoResult.Error(
            message = "Match completed, but failed to publish notice: ${e.message ?: "network error"}",
          )
        }
        if (!noticeRes.isSuccessful) {
          return@executeAuthenticated RepoResult.Error(
            message = "Match completed, but failed to publish notice: ${client.parseErrorMessage(noticeRes, "notice creation failed")}",
            isUnauthorized = noticeRes.code() == 401,
          )
        }
      }

      RepoResult.Success(Unit)
    }
  }

  suspend fun updateWalletRequestStatus(
    id: String,
    status: String,
    adminNote: String? = null,
    redeemCode: String? = null,
  ): RepoResult<WalletRequest> {
    // Enforce authorized admin guard (6203098554 ONLY) before any moderation mutation
    val profileCheck = authRepository.refreshCurrentProfile()
    if (profileCheck !is RepoResult.Success || !isAuthorizedAdminProfile(profileCheck.data)) {
      return RepoResult.Error("Access denied: authorized admin +91$AUTHORIZED_ADMIN_DIGITS10 required.")
    }

    val normalizedStatus = status.trim().lowercase()
    if (normalizedStatus != "approved" && normalizedStatus != "rejected") {
      return RepoResult.Error("Status must be approved or rejected.")
    }

    return authRepository.executeAuthenticated {
      val cleanNote = adminNote?.trim()?.ifBlank { null }
      val cleanRedeemCode = redeemCode?.trim()?.ifBlank { null }

      suspend fun finalizeWithRedeemCode(updated: WalletRequest): WalletRequest {
        if (normalizedStatus != "approved" || cleanRedeemCode == null) return updated
        if (updated.redeem_code?.trim().equals(cleanRedeemCode, ignoreCase = false)) return updated
        val patchRes = runCatching {
          client.restApi.updateWalletRequestRedeemCode(
            idFilter = "eq.$id",
            select = "*",
            body = WalletRequestRedeemCodeUpdate(
              redeem_code = cleanRedeemCode,
              admin_note = cleanNote ?: updated.admin_note,
            ),
          )
        }.getOrNull()
        if (patchRes != null && patchRes.isSuccessful) {
          patchRes.body()?.firstOrNull()?.let { return it }
          return updated.copy(redeem_code = cleanRedeemCode, admin_note = cleanNote ?: updated.admin_note)
        }
        val utrPatchRes = runCatching {
          client.restApi.updateWalletRequestUtrFallback(
            idFilter = "eq.$id",
            select = "*",
            body = WalletRequestUtrFallbackUpdate(
              utr_reference = cleanRedeemCode,
              admin_note = cleanNote ?: updated.admin_note,
            ),
          )
        }.getOrNull()
        if (utrPatchRes != null && utrPatchRes.isSuccessful) {
          utrPatchRes.body()?.firstOrNull()?.let { row ->
            return row.copy(redeem_code = row.redeem_code ?: cleanRedeemCode)
          }
        }
        return updated.copy(redeem_code = cleanRedeemCode, admin_note = cleanNote ?: updated.admin_note)
      }

      // Primary path: atomic SECURITY DEFINER RPC (strictly enforces 6203098554,
      // prevents double-approval, updates wallet_balance + ledger atomically).
      val rpcRes = when {
        cleanRedeemCode != null -> client.restApi.adminModerateWalletRequest(
          AdminModerateWalletRequestRpcRequest(
            p_request_id = id,
            p_status = normalizedStatus,
            p_admin_note = cleanNote,
            p_redeem_code = cleanRedeemCode,
          )
        )
        cleanNote != null -> client.restApi.adminModerateWalletRequest3Arg(
          AdminModerateWalletRequest3ArgRpcRequest(
            p_request_id = id,
            p_status = normalizedStatus,
            p_admin_note = cleanNote,
          )
        )
        else -> client.restApi.adminModerateWalletRequestMinimal(
          AdminModerateWalletRequestMinimalRpcRequest(
            p_request_id = id,
            p_status = normalizedStatus,
          )
        )
      }
      if (rpcRes.isSuccessful) {
        val updated = rpcRes.body()
        if (updated != null) return@executeAuthenticated RepoResult.Success(finalizeWithRedeemCode(updated))
      }

      val firstRpcErr = if (!rpcRes.isSuccessful) {
        client.parseRawRpcError(rpcRes, "admin_moderate_wallet_request failed")
      } else {
        null
      }

      // If 4-arg/3-arg/2-arg overload wasn't found, try compatible alternate RPC signatures before PATCH fallback
      val isMissingSignature = firstRpcErr != null && (
        firstRpcErr.httpStatus == 404 ||
          firstRpcErr.message.contains("Could not find the function", ignoreCase = true) ||
          (cleanRedeemCode != null && firstRpcErr.message.contains("p_redeem_code", ignoreCase = true)) ||
          (cleanNote != null && firstRpcErr.message.contains("admin_note", ignoreCase = true))
        )

      var altRpcRes: retrofit2.Response<WalletRequest>? = null
      var altRpcErr: ParsedSupabaseError? = null

      if (isMissingSignature && cleanRedeemCode != null) {
        val res3 = if (cleanNote != null) {
          client.restApi.adminModerateWalletRequest3Arg(
            AdminModerateWalletRequest3ArgRpcRequest(
              p_request_id = id,
              p_status = normalizedStatus,
              p_admin_note = cleanNote,
            )
          )
        } else {
          client.restApi.adminModerateWalletRequestMinimal(
            AdminModerateWalletRequestMinimalRpcRequest(
              p_request_id = id,
              p_status = normalizedStatus,
            )
          )
        }
        altRpcRes = res3
        if (res3.isSuccessful) {
          res3.body()?.let { return@executeAuthenticated RepoResult.Success(finalizeWithRedeemCode(it)) }
        } else {
          altRpcErr = client.parseRawRpcError(res3, "admin_moderate_wallet_request failed")
        }
      }

      val shouldTry2ArgOr4Arg = isMissingSignature && altRpcRes?.isSuccessful != true
      if (shouldTry2ArgOr4Arg) {
        val nextRes = if (cleanNote != null) {
          client.restApi.adminModerateWalletRequestMinimal(
            AdminModerateWalletRequestMinimalRpcRequest(
              p_request_id = id,
              p_status = normalizedStatus,
            )
          )
        } else {
          client.restApi.adminModerateWalletRequest3Arg(
            AdminModerateWalletRequest3ArgRpcRequest(
              p_request_id = id,
              p_status = normalizedStatus,
              p_admin_note = null,
            )
          )
        }
        altRpcRes = nextRes
        if (nextRes.isSuccessful) {
          nextRes.body()?.let { return@executeAuthenticated RepoResult.Success(finalizeWithRedeemCode(it)) }
        } else {
          altRpcErr = client.parseRawRpcError(nextRes, "admin_moderate_wallet_request failed")
        }
      }

      val effectiveRpcRes = altRpcRes ?: rpcRes
      val effectiveRpcErr = altRpcErr ?: firstRpcErr
      val rpcErrorMessage = effectiveRpcErr?.message.orEmpty()
      val rpcRawBlock = if (effectiveRpcErr != null) {
        "admin_moderate_wallet_request failed:\n${effectiveRpcErr.formatted}"
      } else {
        "admin_moderate_wallet_request failed:\nHTTP ${effectiveRpcRes.code()}\nerror.code: empty_body\nerror.message: RPC returned empty body\nerror.details: null"
      }

      val rpcMissing = effectiveRpcRes.code() == 404 ||
        rpcErrorMessage.contains("Could not find the function", ignoreCase = true)
      val rpcMissingAdminNote = rpcErrorMessage.contains("admin_note", ignoreCase = true) &&
        (rpcErrorMessage.contains("schema cache", ignoreCase = true) || rpcErrorMessage.contains("does not exist", ignoreCase = true))

      if (!rpcMissing && !rpcMissingAdminNote) {
        return@executeAuthenticated RepoResult.Error(
          message = rpcRawBlock,
          isUnauthorized = effectiveRpcRes.code() == 401,
        )
      }

      // Safe fallback ONLY when the atomic RPC is missing or lacks admin_note:
      // For escrowed withdrawals, refuse non-atomic fallback so approval/refund never double-deducts or skips refund.
      val preCheckRow = runCatching {
        client.restApi.getWalletRequestById(idFilter = "eq.$id", select = "*")
      }.getOrNull()?.body()?.firstOrNull()
      if (preCheckRow != null &&
        preCheckRow.type.equals("withdrawal", ignoreCase = true) &&
        preCheckRow.escrow_deducted == true
      ) {
        return@executeAuthenticated RepoResult.Error(
          "Atomic withdrawal moderation RPC is required for escrowed withdrawals. Run supabase/request_withdrawal_escrow.sql in Supabase SQL Editor.\n\n$rpcRawBlock"
        )
      }

      // Always request select=* + Prefer: return=representation (never .single() crash on 0 rows).
      val initialPatch = if (cleanNote == null || rpcMissingAdminNote) {
        client.restApi.updateWalletRequestStatusOnly(
          idFilter = "eq.$id",
          select = "*",
          body = WalletRequestStatusOnlyUpdate(status = normalizedStatus),
        )
      } else {
        client.restApi.updateWalletRequestStatus(
          idFilter = "eq.$id",
          select = "*",
          body = WalletRequestStatusUpdate(status = normalizedStatus, admin_note = cleanNote),
        )
      }

      var initialPatchErr: String? = null
      val finalPatch = if (!initialPatch.isSuccessful && cleanNote != null && !rpcMissingAdminNote) {
        val parsedInitial = client.parseRawRpcError(initialPatch, "Failed to update wallet request.")
        if (parsedInitial.message.contains("admin_note", ignoreCase = true)) {
          client.restApi.updateWalletRequestStatusOnly(
            idFilter = "eq.$id",
            select = "*",
            body = WalletRequestStatusOnlyUpdate(status = normalizedStatus),
          )
        } else {
          initialPatchErr = parsedInitial.formatted
          initialPatch
        }
      } else {
        initialPatch
      }

      if (!finalPatch.isSuccessful) {
        val patchErrText = initialPatchErr
          ?: client.parseRawRpcError(finalPatch, "Failed to update wallet request.").formatted
        return@executeAuthenticated RepoResult.Error(
          message = "$rpcRawBlock\n\nFallback PATCH failed:\n$patchErrText",
          isUnauthorized = finalPatch.code() == 401,
        )
      }

      val updated = finalPatch.body()?.firstOrNull()
      if (updated == null) {
        // 0 rows updated (PostgREST HTTP 200 with []). Diagnose whether ID didn't match or RLS filtered it out.
        val existingRow = runCatching {
          client.restApi.getWalletRequestById(idFilter = "eq.$id", select = "*")
        }.getOrNull()?.body()?.firstOrNull()

        val diagnostic = if (existingRow == null) {
          "0 rows updated for request '$id'. Row ID did not match any visible record (deleted, stale ID, or blocked by SELECT RLS)."
        } else {
          "0 rows updated for request '$id' (exists with status '${existingRow.status}'). Supabase RLS filtered out UPDATE for this session."
        }
        return@executeAuthenticated RepoResult.Error("$rpcRawBlock\n\nFallback PATCH diagnostic:\n$diagnostic")
      }

      // Ensure approved legacy requests never silently skip wallet crediting when RPC was missing
      if (normalizedStatus == "approved") {
        val isDeposit = updated.type.equals("deposit", ignoreCase = true)
        val alreadyEscrowed = !isDeposit && updated.escrow_deducted == true
        if (!alreadyEscrowed) {
          val adjustRes = client.restApi.adminAdjustPlayerWallet(
            AdminAdjustWalletRpcRequest(
              p_user_id = updated.user_id,
              p_direction = if (isDeposit) "credit" else "debit",
              p_amount = updated.amount,
              p_count_as_winnings = !isDeposit,
              p_reason = cleanNote ?: if (isDeposit) "UPI Deposit Approved" else "Withdrawal Approved",
            )
          )
          if (!adjustRes.isSuccessful) {
            val adjustErr = client.parseRawRpcError(adjustRes, "admin_adjust_player_wallet failed")
            // Roll back status so a deposit/withdrawal is never left approved without updating wallet balance
            runCatching {
              client.restApi.updateWalletRequestStatusOnly(
                idFilter = "eq.$id",
                body = WalletRequestStatusOnlyUpdate(status = "pending"),
              )
            }
            return@executeAuthenticated RepoResult.Error(
              message = "$rpcRawBlock\n\nadmin_adjust_player_wallet failed (reverted to pending):\n${adjustErr.formatted}",
              isUnauthorized = adjustRes.code() == 401,
            )
          }
        }
      }
      RepoResult.Success(updated)
    }
  }

  suspend fun adjustPlayerWallet(
    userId: String,
    isCredit: Boolean,
    amount: Double,
    countAsWinnings: Boolean,
    reason: String?,
  ): RepoResult<Profile> {
    val cleanUserId = userId.trim()
    if (!TournamentRepository.isValidUuid(cleanUserId)) {
      return RepoResult.Error("Invalid player ID.")
    }
    if (!amount.isFinite() || amount <= 0.0) {
      return RepoResult.Error("Amount must be greater than ₹0.")
    }
    val cleanReason = reason?.trim()?.ifBlank { null }
    val direction = if (isCredit) "credit" else "debit"
    val bucket = if (countAsWinnings) "winnings" else "deposit"
    val txType = if (isCredit) "deposit" else "withdrawal"
    val txTitle = when {
      isCredit && countAsWinnings -> "Admin Winnings Credit"
      isCredit -> "Admin Deposit Credit"
      else -> "Admin Debit"
    }

    return authRepository.executeAuthenticated {
      val response = try {
        client.restApi.adminAdjustPlayerWallet(
          AdminAdjustWalletRpcRequest(
            p_user_id = cleanUserId,
            p_direction = direction,
            p_amount = amount,
            p_count_as_winnings = countAsWinnings,
            p_reason = cleanReason,
          )
        )
      } catch (e: Exception) {
        return@executeAuthenticated RepoResult.Error(
          message = e.message ?: "Network error while updating player wallet.",
        )
      }
      if (!response.isSuccessful) {
        val fallback = if (response.code() == 404) {
          "Wallet RPC missing. Run supabase/admin_rls_and_rpcs.sql in Supabase SQL Editor."
        } else {
          "Failed to update player wallet."
        }
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, fallback),
          isUnauthorized = response.code() == 401,
        )
      }
      val updated = response.body()
        ?: return@executeAuthenticated RepoResult.Error("Wallet updated but empty profile returned.")

      // Ensure a wallet_transactions audit row exists (avoids duplicates when the updated SQL RPC already inserted one).
      val nowMs = System.currentTimeMillis()
      val recentTxRes = runCatching {
        client.restApi.getWalletTransactions(userIdFilter = "eq.$cleanUserId", limit = 5)
      }.getOrNull()
      val hasRecentMatchingTx = recentTxRes?.isSuccessful == true &&
        recentTxRes.body().orEmpty().any { tx ->
          val txMs = parseIsoToEpochMillis(tx.created_at) ?: 0L
          val isRecent = txMs > 0L && abs(nowMs - txMs) <= 60_000L
          val sameAmount = abs(abs(tx.amount) - amount) < 0.01
          val sameDirection = tx.resolvedDirection().equals(direction, ignoreCase = true)
          val sameBalAfter = tx.balance_after == null || abs(tx.balance_after - updated.wallet_balance) < 0.01
          isRecent && sameAmount && sameDirection && sameBalAfter
        }

      if (!hasRecentMatchingTx) {
        val amountInt = amount.roundToInt().coerceAtLeast(1)
        val txRes = try {
          client.restApi.createWalletTransaction(
            WalletTransactionInsertRequest(
              user_id = cleanUserId,
              type = txType,
              status = "completed",
              amount = amountInt,
              utr_ref = cleanReason ?: txTitle,
            )
          )
        } catch (e: Exception) {
          return@executeAuthenticated RepoResult.Error(
            message = "Balance updated to ₹${updated.wallet_balance}, but failed to log transaction history: ${e.message ?: "network error"}",
          )
        }
        if (!txRes.isSuccessful) {
          return@executeAuthenticated RepoResult.Error(
            message = "Balance updated to ₹${updated.wallet_balance}, but failed to log transaction history: ${client.parseErrorMessage(txRes, "wallet_transactions insert failed")}",
            isUnauthorized = txRes.code() == 401,
          )
        }
      }

      RepoResult.Success(updated)
    }
  }

  suspend fun sendPlayerPasswordReset(email: String?): RepoResult<String> {
    val cleanEmail = email?.trim().orEmpty()
    if (!cleanEmail.contains("@")) {
      return RepoResult.Error("Player has no valid registered email address.")
    }
    return authRepository.recoverPassword(cleanEmail)
  }

  suspend fun removePlayerFromLeaderboard(player: Profile): RepoResult<Unit> {
    if (normalizePhone10(player.phone) == AUTHORIZED_ADMIN_DIGITS10) {
      return RepoResult.Error("Primary admin +91$AUTHORIZED_ADMIN_DIGITS10 is exempt.")
    }
    return authRepository.executeAuthenticated {
      val response = client.restApi.adminRemoveFromLeaderboard(
        AdminRemoveLeaderboardRpcRequest(p_user_id = player.id)
      )
      if (!response.isSuccessful) {
        val fallback = if (response.code() == 404) {
          "Leaderboard removal RPC missing. Run supabase/admin_rls_and_rpcs.sql."
        } else {
          "Unable to remove player from leaderboard."
        }
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, fallback),
          isUnauthorized = response.code() == 401,
        )
      }
      RepoResult.Success(Unit)
    }
  }

  suspend fun clearOldTransactions(days: Int = 30): RepoResult<Int> {
    return authRepository.executeAuthenticated {
      val response = client.restApi.adminClearOldTransactions(
        ClearOldTransactionsRpcRequest(p_days = days.coerceAtLeast(7))
      )
      if (!response.isSuccessful) {
        val fallback = if (response.code() == 404) {
          "Cleanup RPC missing. Run supabase/admin_rls_and_rpcs.sql."
        } else {
          "Failed to clear old transactions."
        }
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, fallback),
          isUnauthorized = response.code() == 401,
        )
      }
      RepoResult.Success(response.body() ?: 0)
    }
  }

  suspend fun publishNotice(title: String?, message: String): RepoResult<Notice> {
    val cleanMsg = message.trim()
    if (cleanMsg.isEmpty()) return RepoResult.Error("Enter an announcement message.")
    return authRepository.executeAuthenticated {
      val response = client.restApi.createNotice(
        NoticeInsertRequest(
          title = title?.trim()?.ifBlank { "Notice" },
          message = cleanMsg,
          active = true,
        )
      )
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Unable to publish notice to Supabase."),
          isUnauthorized = response.code() == 401,
        )
      }
      val created = response.body()?.firstOrNull()
        ?: return@executeAuthenticated RepoResult.Error("Notice published but no record returned.")
      RepoResult.Success(created)
    }
  }

  suspend fun addBannedPhone(phone: String, reason: String?): RepoResult<BannedPhone> {
    val digits10 = authRepository.normalizeIndianDigits10(phone)
    if (digits10.length != 10) {
      return RepoResult.Error("Enter a valid 10-digit Indian phone number to ban.")
    }
    if (digits10 == AUTHORIZED_ADMIN_DIGITS10) {
      return RepoResult.Error("Primary admin +91$AUTHORIZED_ADMIN_DIGITS10 is exempt and cannot be banned.")
    }
    return authRepository.executeAuthenticated {
      val response = client.restApi.addBannedPhone(
        BannedPhoneInsertRequest(
          phone = "91$digits10",
          reason = reason?.trim()?.ifBlank { null },
        )
      )
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Unable to ban phone number."),
          isUnauthorized = response.code() == 401,
        )
      }
      val created = response.body()?.firstOrNull()
        ?: return@executeAuthenticated RepoResult.Error("Ban added but no record returned.")
      RepoResult.Success(created)
    }
  }

  suspend fun removeBannedPhone(id: String): RepoResult<Unit> {
    return authRepository.executeAuthenticated {
      val response = client.restApi.deleteBannedPhone(idFilter = "eq.$id")
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Unable to unban phone number."),
          isUnauthorized = response.code() == 401,
        )
      }
      RepoResult.Success(Unit)
    }
  }

  suspend fun fetchModeBanners(): RepoResult<Map<String, String>> {
    return authRepository.executeAuthenticated {
      val response = runCatching { client.restApi.getModeBanners() }.getOrNull()
        ?: return@executeAuthenticated RepoResult.Success(emptyMap())
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Success(emptyMap())
      }
      val urls = response.body().orEmpty()
        .filter { it.mode_key.isNotBlank() && it.banner_url.isNotBlank() }
        .associate { it.mode_key.trim().lowercase() to it.banner_url.trim() }
      RepoResult.Success(urls)
    }
  }

  suspend fun uploadModeBanner(
    modeKey: String,
    bytes: ByteArray,
    mimeType: String,
    extension: String,
  ): RepoResult<String> {
    val cleanModeKey = modeKey.trim().lowercase()
      .filter { it.isLetterOrDigit() || it == '_' }
    if (cleanModeKey.isBlank()) {
      return RepoResult.Error("Invalid mode banner key.")
    }
    val normalizedMime = mimeType.trim().lowercase()
    if (!normalizedMime.startsWith("image/")) {
      return RepoResult.Error("Only image files are supported for mode banners.")
    }
    if (bytes.isEmpty()) {
      return RepoResult.Error("Selected image file is empty.")
    }
    if (bytes.size > MAX_BANNER_BYTES) {
      return RepoResult.Error("Image exceeds the 5 MB size limit.")
    }

    val safeExt = extension.lowercase().trimStart('.')
      .takeIf { it in ALLOWED_BANNER_EXTENSIONS }
      ?: when (normalizedMime) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        else -> "jpg"
      }
    val objectPath = "$cleanModeKey/banner.$safeExt"

    return authRepository.executeAuthenticated {
      val mediaType = normalizedMime.toMediaTypeOrNull()
      val requestBody = bytes.toRequestBody(mediaType)
      val uploadResponse = client.storageApi.uploadModeBanner(
        path = objectPath,
        contentType = normalizedMime,
        upsert = "true",
        body = requestBody,
      )
      if (!uploadResponse.isSuccessful) {
        val fallback = if (uploadResponse.code() == 404) {
          "Storage bucket 'banners' missing. Run supabase/mode_banners_storage.sql in Supabase SQL Editor."
        } else {
          "Failed to upload banner image."
        }
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(uploadResponse, fallback),
          isUnauthorized = uploadResponse.code() == 401,
        )
      }

      val cacheBuster = System.currentTimeMillis()
      val rawPublicUrl = client.storagePublicUrl(bucket = "banners", objectPath = objectPath)
      val finalBannerUrl = if (client.isUrlPubliclyReadable(rawPublicUrl)) {
        client.storagePublicUrl(
          bucket = "banners",
          objectPath = objectPath,
          cacheBuster = cacheBuster,
        )
      } else {
        val signResponse = runCatching {
          client.storageApi.createSignedBannerUrl(
            path = objectPath,
            body = StorageSignRequest(expiresIn = 31536000),
          )
        }.getOrNull()
        val signedPath = if (signResponse != null && signResponse.isSuccessful) {
          signResponse.body()?.signedURL?.takeIf { it.isNotBlank() }
        } else {
          null
        }
        if (signedPath != null) {
          val resolved = client.resolveSignedStorageUrl(signedPath)
          val sep = if (resolved.contains("?")) "&" else "?"
          "$resolved${sep}v=$cacheBuster"
        } else {
          client.storagePublicUrl(
            bucket = "banners",
            objectPath = objectPath,
            cacheBuster = cacheBuster,
          )
        }
      }

      // Persist URL to mode_banners table when available (non-fatal if SQL table isn't applied yet)
      val upsertResponse = runCatching {
        client.restApi.upsertModeBanner(
          body = ModeBannerUpsertRequest(
            mode_key = cleanModeKey,
            banner_url = finalBannerUrl,
          )
        )
      }.getOrNull()
      if (upsertResponse != null && !upsertResponse.isSuccessful && upsertResponse.code() != 404) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(upsertResponse, "Uploaded image but failed to save banner URL."),
          isUnauthorized = upsertResponse.code() == 401,
        )
      }
      RepoResult.Success(finalBannerUrl)
    }
  }
}

private val deleteRefundMutex = Mutex()
private val refundedTournamentPlayerKeys = mutableSetOf<String>()

private const val MAX_BANNER_BYTES = 5 * 1024 * 1024
private val ALLOWED_BANNER_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif")
