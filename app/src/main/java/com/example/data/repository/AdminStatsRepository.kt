package com.example.data.repository

import com.example.BuildConfig
import com.example.data.model.BannedPhone
import com.example.data.model.BannedPhoneInsertRequest
import com.example.data.model.Profile
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentInsertRequest
import com.example.data.model.TournamentUpdateRequest
import com.example.data.model.WalletRequest
import com.example.data.model.WalletRequestStatusUpdate
import com.example.data.remote.SupabaseClient
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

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
)

const val ADMIN_PHONE = "6203098554"

fun normalizePhone10(raw: String?): String {
  val digits = raw.orEmpty().filter { it.isDigit() }
  return when {
    digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
    digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
    digits.length > 10 -> digits.takeLast(10)
    else -> digits
  }
}

fun isAuthorizedAdminProfile(profile: Profile?): Boolean {
  if (profile == null) return false
  val normalizedPhone = normalizePhone10(profile.phone)
  val isDbAdmin = profile.role?.trim()?.equals("admin", ignoreCase = true) == true
  return normalizedPhone == ADMIN_PHONE || isDbAdmin
}

class AdminStatsRepository(
  private val client: SupabaseClient,
  private val authRepository: AuthRepository,
) {
  companion object {
    const val AUTHORIZED_ADMIN_DIGITS10 = ADMIN_PHONE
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
    when (mode) {
      AdminVerifyMode.PIN -> {
        val configuredPin = BuildConfig.ADMIN_PANEL_PIN.trim()
        if (configuredPin.isBlank() || configuredPin == "UNCONFIGURED") {
          return RepoResult.Error(
            "Admin PIN is not configured in Secrets. Use Authorized Phone (+91$AUTHORIZED_ADMIN_DIGITS10) or configure ADMIN_PANEL_PIN."
          )
        }
        if (cleanInput != configuredPin) {
          return RepoResult.Error("Incorrect Admin PIN.")
        }
      }
      AdminVerifyMode.PHONE -> {
        val digits10 = normalizePhone10(cleanInput)
        if (digits10.length != 10 || digits10 != AUTHORIZED_ADMIN_DIGITS10) {
          return RepoResult.Error("Unauthorized mobile number. Authorized Admin Phone is +91$AUTHORIZED_ADMIN_DIGITS10.")
        }
      }
    }

    // Verify active Supabase session AND confirm the logged-in Supabase profile is authorized
    return when (val profileResult = authRepository.refreshCurrentProfile()) {
      is RepoResult.Success -> {
        if (!isAuthorizedAdminProfile(profileResult.data)) {
          RepoResult.Error("Access denied: your signed-in account is not an authorized admin.")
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
        val bannedDeferred = async {
          runCatching { client.restApi.getBannedPhones() }.getOrNull()
        }

        val countRes = countDeferred.await()
        val tournamentsRes = tournamentsDeferred.await()
        val walletRes = walletDeferred.await()
        val profilesRes = profilesDeferred.await()
        val bannedRes = bannedDeferred.await()

        if (!tournamentsRes.isSuccessful) {
          return@coroutineScope RepoResult.Error(
            message = client.parseErrorMessage(tournamentsRes, "Failed to load tournaments."),
            isUnauthorized = tournamentsRes.code() == 401,
          )
        }

        val tournaments = tournamentsRes.body().orEmpty()
        val slotCounts = tournaments.take(40).map { t ->
          async {
            val res = runCatching {
              client.restApi.getTournamentEntriesCountHead(tournamentIdFilter = "eq.${t.id}")
            }.getOrNull()
            if (res != null && res.isSuccessful) {
              t.id to (client.parseContentRangeTotal(res) ?: 0L)
            } else {
              null
            }
          }
        }.awaitAll().filterNotNull().toMap()

        val exactCount = if (countRes.isSuccessful) client.parseContentRangeTotal(countRes) else null
        val walletRequests = if (walletRes.isSuccessful) walletRes.body().orEmpty() else emptyList()
        val players = if (profilesRes.isSuccessful) profilesRes.body().orEmpty() else emptyList()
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

  suspend fun deleteTournament(id: String): RepoResult<Unit> {
    return authRepository.executeAuthenticated {
      val response = client.restApi.deleteTournament(idFilter = "eq.$id")
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Failed to delete tournament."),
          isUnauthorized = response.code() == 401,
        )
      }
      RepoResult.Success(Unit)
    }
  }

  suspend fun fetchTournamentPlayers(tournamentId: String): RepoResult<List<TournamentEntry>> {
    return authRepository.executeRestCall("Failed to load tournament players.") {
      client.restApi.getTournamentEntries(tournamentIdFilter = "eq.$tournamentId")
    }
  }

  suspend fun updateWalletRequestStatus(id: String, status: String): RepoResult<WalletRequest> {
    return authRepository.executeAuthenticated {
      val response = client.restApi.updateWalletRequestStatus(
        idFilter = "eq.$id",
        body = WalletRequestStatusUpdate(status = status),
      )
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Failed to update wallet request."),
          isUnauthorized = response.code() == 401,
        )
      }
      val updated = response.body()?.firstOrNull()
        ?: return@executeAuthenticated RepoResult.Error("Wallet status update returned empty response.")
      RepoResult.Success(updated)
    }
  }

  suspend fun addBannedPhone(phone: String, reason: String?): RepoResult<BannedPhone> {
    val digits10 = authRepository.normalizeIndianDigits10(phone)
    if (digits10.length != 10) {
      return RepoResult.Error("Enter a valid 10-digit Indian phone number to ban.")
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
}
