package com.example.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AuthSignInRequest(
  val email: String,
  val password: String,
)

@JsonClass(generateAdapter = true)
data class AuthPhoneSignInRequest(
  val phone: String,
  val password: String,
)

@JsonClass(generateAdapter = true)
data class LookupAuthEmailByPhoneRequest(
  val p_phone: String,
)

@JsonClass(generateAdapter = true)
data class AuthRecoverRequest(
  val email: String,
)

@JsonClass(generateAdapter = true)
data class AuthUpdateUserRequest(
  val password: String,
)

@JsonClass(generateAdapter = true)
data class AuthUserMetadata(
  val in_game_name: String? = null,
  val free_fire_uid: String? = null,
  val phone: String? = null,
  val referral_code: String? = null,
)

@JsonClass(generateAdapter = true)
data class ProfileEmailLookup(
  val id: String? = null,
  val email: String? = null,
  val phone: String? = null,
)

@JsonClass(generateAdapter = true)
data class AuthSignUpRequest(
  val email: String,
  val password: String,
  val data: AuthUserMetadata? = null,
)

@JsonClass(generateAdapter = true)
data class AuthRefreshRequest(
  val refresh_token: String,
)

@JsonClass(generateAdapter = true)
data class SupabaseAuthIdentity(
  val id: String? = null,
  val provider: String? = null,
)

@JsonClass(generateAdapter = true)
data class SupabaseAuthUser(
  val id: String,
  val email: String? = null,
  val identities: List<SupabaseAuthIdentity>? = null,
)

@JsonClass(generateAdapter = true)
data class AuthSessionResponse(
  val access_token: String? = null,
  val refresh_token: String? = null,
  val expires_in: Long? = null,
  val expires_at: Long? = null,
  val token_type: String? = null,
  val user: SupabaseAuthUser? = null,
  val id: String? = null,
  val email: String? = null,
)

@JsonClass(generateAdapter = true)
data class SupabaseErrorResponse(
  val error: String? = null,
  val error_description: String? = null,
  val msg: String? = null,
  val message: String? = null,
  val code: String? = null,
  val hint: String? = null,
  val details: String? = null,
) {
  fun bestMessage(fallback: String): String {
    val primary = error_description
      ?: message
      ?: msg
      ?: details
      ?: hint
      ?: error
      ?: fallback
    val extra = details?.takeIf { it.isNotBlank() && it != primary }
      ?: hint?.takeIf { it.isNotBlank() && it != primary }
    return if (extra != null) "$primary ($extra)" else primary
  }

  fun formatRawRpcError(httpStatus: Int, fallback: String): String {
    val rawCode = code?.takeIf { it.isNotBlank() } ?: "null"
    val rawMessage = message?.takeIf { it.isNotBlank() }
      ?: error_description?.takeIf { it.isNotBlank() }
      ?: msg?.takeIf { it.isNotBlank() }
      ?: error?.takeIf { it.isNotBlank() }
      ?: fallback
    val rawDetails = details?.takeIf { it.isNotBlank() } ?: "null"
    val hintLine = hint?.takeIf { it.isNotBlank() }?.let { "\nhint: $it" }.orEmpty()
    return "HTTP $httpStatus\nerror.code: $rawCode\nerror.message: $rawMessage\nerror.details: $rawDetails$hintLine"
  }
}

@JsonClass(generateAdapter = true)
data class Profile(
  val id: String,
  val email: String? = null,
  val phone: String? = null,
  val in_game_name: String? = null,
  val free_fire_uid: String? = null,
  val avatar_url: String? = null,
  val role: String? = null,
  val wallet_balance: Double = 0.0,
  val deposit_balance: Double? = null,
  val winning_balance: Double? = null,
  val is_banned: Boolean? = null,
  val fcm_token: String? = null,
  val created_at: String? = null,
)

/**
 * Client-side profile creation payload.
 * Enforces `wallet_balance == 0.0` so client code can never grant or mutate balances.
 */
@JsonClass(generateAdapter = true)
data class ProfileInsertRequest(
  val id: String,
  val email: String? = null,
  val phone: String? = null,
  val in_game_name: String? = null,
  val free_fire_uid: String? = null,
  val avatar_url: String? = null,
  val wallet_balance: Double = 0.0,
) {
  init {
    require(wallet_balance == 0.0) { "Initial client profile creation must keep wallet_balance at 0.0." }
  }
}

/**
 * Client-side profile edit payload.
 * Intentionally omits `wallet_balance` so client code can never mutate balances.
 */
@JsonClass(generateAdapter = true)
data class ProfileUpdateRequest(
  val phone: String? = null,
  val in_game_name: String? = null,
  val free_fire_uid: String? = null,
  val avatar_url: String? = null,
)

@JsonClass(generateAdapter = true)
data class ProfileFcmTokenUpdateRequest(
  val fcm_token: String,
)

@JsonClass(generateAdapter = true)
data class SendRoomNotificationRequest(
  val tournament_id: String,
  val title: String,
  val room_id: String,
  val room_password: String,
)

@JsonClass(generateAdapter = true)
data class StorageSignRequest(
  val expiresIn: Int = 31536000,
)

@JsonClass(generateAdapter = true)
data class StorageSignResponse(
  val signedURL: String? = null,
)

@JsonClass(generateAdapter = true)
data class Tournament(
  val id: String = "",
  val title: String = "",
  val mode: String = "",
  val entry_fee: Double = 0.0,
  val prize_pool: Double = 0.0,
  val max_slots: Int = 0,
  val status: String = "upcoming",
  val room_id: String? = null,
  val room_password: String? = null,
  val starts_at: String? = null,
  val created_at: String? = null,
  val map: String? = null,
  val banner_url: String? = null,
  val format: String? = null,
  val match_time: String? = null,
  val scheduled_at: String? = null,
  val joined_slots: Int? = null,
  val joined_count: Int? = null,
  val tournament_id: String? = null,
  val show_room_publicly: Boolean? = null,
) {
  fun resolvedId(fallbackId: String? = null): String {
    return id.trim()
      .ifBlank { tournament_id?.trim().orEmpty() }
      .ifBlank { fallbackId?.trim().orEmpty() }
  }

  fun resolvedJoinedCount(): Int = maxOf(joined_slots ?: 0, joined_count ?: 0)
}

private val INACTIVE_TOURNAMENT_STATUSES = setOf(
  "archived",
  "completed",
  "ended",
  "finished",
  "cancelled",
  "canceled",
  "draft",
)

fun Tournament.isActiveLobby(): Boolean {
  return status.trim().lowercase() !in INACTIVE_TOURNAMENT_STATUSES
}

fun Tournament.isUpcomingLobby(): Boolean {
  return status.trim().lowercase() == "upcoming"
}

fun Tournament.isFreeMatch(): Boolean {
  return entry_fee <= 0.0 || mode.contains("free", ignoreCase = true)
}

@JsonClass(generateAdapter = true)
data class TournamentEntry(
  val id: String = "",
  val tournament_id: String = "",
  val user_id: String = "",
  val auth_user_id: String? = null,
  val profile_id: String? = null,
  val player_id: String? = null,
  val slot_number: Int? = null,
  val kills: Int? = null,
  val rank: Int? = null,
  val payout: Double? = null,
  val created_at: String? = null,
  val in_game_name: String? = null,
  val free_fire_uid: String? = null,
  val phone: String? = null,
) {
  fun resolvedUserId(): String {
    return user_id.trim()
      .ifBlank { auth_user_id?.trim().orEmpty() }
      .ifBlank { profile_id?.trim().orEmpty() }
      .ifBlank { player_id?.trim().orEmpty() }
  }

  fun matchesAnyUserId(candidateIds: Collection<String>): Boolean {
    if (candidateIds.isEmpty()) return false
    val normalizedCandidates = candidateIds
      .map { it.trim().lowercase() }
      .filter { it.isNotEmpty() }
      .toSet()
    if (normalizedCandidates.isEmpty()) return false
    val entryIds = listOfNotNull(user_id, auth_user_id, profile_id, player_id)
      .map { it.trim().lowercase() }
      .filter { it.isNotEmpty() }
    return entryIds.any { it in normalizedCandidates }
  }
}

@JsonClass(generateAdapter = true)
data class TournamentEntryInsertRequest(
  val tournament_id: String,
  val user_id: String,
  val slot_number: Int? = null,
)

@JsonClass(generateAdapter = true)
data class JoinTournamentAtomicRpcRequest(
  val p_tournament_id: String,
  val p_desired_slot: Int? = null,
)

@JsonClass(generateAdapter = true)
data class GetTournamentParticipantsRpcRequest(
  val p_tournament_id: String,
)

@JsonClass(generateAdapter = true)
data class WalletRequest(
  val id: String,
  val user_id: String,
  val type: String,
  val amount: Double,
  val utr_reference: String? = null,
  val upi_id: String? = null,
  val status: String = "pending",
  val admin_note: String? = null,
  val escrow_deducted: Boolean? = null,
  val idempotency_key: String? = null,
  val created_at: String? = null,
  val redeem_code: String? = null,
) {
  fun resolvedRedeemCode(): String? {
    val direct = redeem_code?.trim()?.takeIf { it.isNotEmpty() }
    if (direct != null) return direct
    if (type.equals("withdrawal", ignoreCase = true)) {
      val fallbackRef = utr_reference?.trim()?.takeIf {
        it.isNotEmpty() && !it.startsWith("REDEEM", ignoreCase = true)
      }
      if (fallbackRef != null) return fallbackRef
    }
    return null
  }
}

/**
 * Client-side wallet request submission payload.
 * Always defaults `status` to "pending" and never approves or mutates `wallet_balance`.
 */
@JsonClass(generateAdapter = true)
data class WalletRequestInsert(
  val user_id: String,
  val type: String,
  val amount: Double,
  val utr_reference: String? = null,
  val upi_id: String? = null,
  val status: String = "pending",
) {
  init {
    require(status == "pending") { "Client wallet requests must always be submitted as pending." }
    require(type == "deposit" || type == "withdrawal") { "Invalid wallet request type." }
  }
}

@JsonClass(generateAdapter = true)
data class WalletLedgerEntry(
  val id: String = "",
  val user_id: String = "",
  val direction: String = "",
  val type: String? = null,
  val bucket: String? = null,
  val amount: Double = 0.0,
  val balance_after: Double? = null,
  val reason: String? = null,
  val title: String? = null,
  val description: String? = null,
  val subtitle: String? = null,
  val tournament_id: String? = null,
  val mode: String? = null,
  val match_time: String? = null,
  val status: String? = null,
  val request_id: String? = null,
  val utr_ref: String? = null,
  val created_at: String? = null,
) {
  fun resolvedDirection(): String {
    val raw = direction.trim().ifBlank { type?.trim().orEmpty() }.lowercase()
    return when (raw) {
      "credit", "deposit", "refund", "winning", "winnings", "payout", "prize" -> "credit"
      else -> "debit"
    }
  }

  fun resolvedTitle(): String? {
    return title?.trim()?.takeIf { it.isNotEmpty() }
      ?: reason?.trim()?.takeIf { it.isNotEmpty() }
      ?: description?.trim()?.takeIf { it.isNotEmpty() }
      ?: utr_ref?.trim()?.takeIf { it.isNotEmpty() }
  }
}

@JsonClass(generateAdapter = true)
data class LeaderboardEntry(
  val period: String,
  val rank: Int,
  val user_id: String,
  val in_game_name: String? = null,
  val points: Double = 0.0,
  val updated_at: String? = null,
)

@JsonClass(generateAdapter = true)
data class TournamentInsertRequest(
  val title: String,
  val mode: String,
  val entry_fee: Double,
  val prize_pool: Double,
  val max_slots: Int,
  val status: String = "upcoming",
  val room_id: String? = null,
  val room_password: String? = null,
  val starts_at: String? = null,
  val show_room_publicly: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class TournamentUpdateRequest(
  val title: String? = null,
  val mode: String? = null,
  val entry_fee: Double? = null,
  val prize_pool: Double? = null,
  val max_slots: Int? = null,
  val status: String? = null,
  val room_id: String? = null,
  val room_password: String? = null,
  val starts_at: String? = null,
  val show_room_publicly: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class TournamentParticipantUpdateRequest(
  val kills: Int? = null,
  val rank: Int? = null,
  val payout: Double? = null,
)

@JsonClass(generateAdapter = true)
data class WalletTransactionInsertRequest(
  val user_id: String,
  val tournament_id: String? = null,
  val type: String = "deposit",
  val status: String = "completed",
  val amount: Int,
  val utr_ref: String? = null,
  val created_at: String? = null,
  val request_id: String? = null,
)

@JsonClass(generateAdapter = true)
data class WalletRequestStatusUpdate(
  val status: String,
  val admin_note: String? = null,
)

@JsonClass(generateAdapter = true)
data class WalletRequestStatusOnlyUpdate(
  val status: String,
)

@JsonClass(generateAdapter = true)
data class AdminAdjustWalletRpcRequest(
  val p_user_id: String,
  val p_direction: String,
  val p_amount: Double,
  val p_count_as_winnings: Boolean,
  val p_reason: String? = null,
)

@JsonClass(generateAdapter = true)
data class AdminDeleteTournamentRpcRequest(
  val p_tournament_id: String,
)

@JsonClass(generateAdapter = true)
data class RequestWithdrawalEscrowRpcRequest(
  val p_amount: Double,
  val p_destination: String,
  val p_min_amount: Double = 50.0,
  val p_max_amount: Double = 300.0,
  val p_idempotency_key: String? = null,
)

@JsonClass(generateAdapter = true)
data class WalletRequestRedeemCodeUpdate(
  val redeem_code: String? = null,
  val admin_note: String? = null,
)

@JsonClass(generateAdapter = true)
data class WalletRequestUtrFallbackUpdate(
  val utr_reference: String? = null,
  val admin_note: String? = null,
)

@JsonClass(generateAdapter = true)
data class AdminModerateWalletRequestRpcRequest(
  val p_request_id: String,
  val p_status: String,
  val p_admin_note: String? = null,
  val p_redeem_code: String? = null,
)

@JsonClass(generateAdapter = true)
data class AdminModerateWalletRequest3ArgRpcRequest(
  val p_request_id: String,
  val p_status: String,
  val p_admin_note: String? = null,
)

@JsonClass(generateAdapter = true)
data class AdminModerateWalletRequestMinimalRpcRequest(
  val p_request_id: String,
  val p_status: String,
)

@JsonClass(generateAdapter = true)
data class AdminRemoveLeaderboardRpcRequest(
  val p_user_id: String,
)

@JsonClass(generateAdapter = true)
data class ClearOldTransactionsRpcRequest(
  val p_days: Int = 30,
)

@JsonClass(generateAdapter = true)
data class NoticeInsertRequest(
  val title: String? = null,
  val message: String,
  val active: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class BannedPhone(
  val id: String? = null,
  val phone: String,
  val reason: String? = null,
  val created_at: String? = null,
)

@JsonClass(generateAdapter = true)
data class BannedPhoneInsertRequest(
  val phone: String,
  val reason: String? = null,
)

@JsonClass(generateAdapter = true)
data class Notice(
  val id: String,
  val title: String? = null,
  val message: String? = null,
  val body: String? = null,
  val active: Boolean? = true,
  val created_at: String? = null,
) {
  fun displayText(): String? {
    val msg = message?.trim()?.takeIf { it.isNotEmpty() }
      ?: body?.trim()?.takeIf { it.isNotEmpty() }
    val ttl = title?.trim()?.takeIf { it.isNotEmpty() }
    return when {
      ttl != null && msg != null && !msg.startsWith(ttl, ignoreCase = true) -> "$ttl — $msg"
      msg != null -> msg
      else -> ttl
    }
  }
}

@JsonClass(generateAdapter = true)
data class ModeBannerRecord(
  val mode_key: String,
  val banner_url: String,
  val updated_at: String? = null,
)

@JsonClass(generateAdapter = true)
data class ModeBannerUpsertRequest(
  val mode_key: String,
  val banner_url: String,
)

