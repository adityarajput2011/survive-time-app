package com.example.data.remote

import com.example.data.model.AdminAdjustWalletRpcRequest
import com.example.data.model.AdminDeleteTournamentRpcRequest
import com.example.data.model.AdminModerateWalletRequest3ArgRpcRequest
import com.example.data.model.AdminModerateWalletRequestMinimalRpcRequest
import com.example.data.model.AdminModerateWalletRequestRpcRequest
import com.example.data.model.AdminRemoveLeaderboardRpcRequest
import com.example.data.model.AuthPhoneSignInRequest
import com.example.data.model.AuthRecoverRequest
import com.example.data.model.AuthRefreshRequest
import com.example.data.model.AuthSessionResponse
import com.example.data.model.AuthSignInRequest
import com.example.data.model.AuthSignUpRequest
import com.example.data.model.AuthUpdateUserRequest
import com.example.data.model.BannedPhone
import com.example.data.model.BannedPhoneInsertRequest
import com.example.data.model.ClearOldTransactionsRpcRequest
import com.example.data.model.GetTournamentParticipantsRpcRequest
import com.example.data.model.JoinTournamentAtomicRpcRequest
import com.example.data.model.LeaderboardEntry
import com.example.data.model.LookupAuthEmailByPhoneRequest
import com.example.data.model.ModeBannerRecord
import com.example.data.model.ModeBannerUpsertRequest
import com.example.data.model.Notice
import com.example.data.model.NoticeInsertRequest
import com.example.data.model.Profile
import com.example.data.model.ProfileFcmTokenUpdateRequest
import com.example.data.model.ProfileInsertRequest
import com.example.data.model.ProfileUpdateRequest
import com.example.data.model.RequestWithdrawalEscrowRpcRequest
import com.example.data.model.SendRoomNotificationRequest
import com.example.data.model.StorageSignRequest
import com.example.data.model.StorageSignResponse
import com.example.data.model.SupabaseAuthUser
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentEntryInsertRequest
import com.example.data.model.TournamentInsertRequest
import com.example.data.model.TournamentParticipantUpdateRequest
import com.example.data.model.TournamentUpdateRequest
import com.example.data.model.WalletLedgerEntry
import com.example.data.model.WalletRequest
import com.example.data.model.WalletRequestInsert
import com.example.data.model.WalletRequestRedeemCodeUpdate
import com.example.data.model.WalletRequestStatusOnlyUpdate
import com.example.data.model.WalletRequestStatusUpdate
import com.example.data.model.WalletRequestUtrFallbackUpdate
import com.example.data.model.WalletTransactionInsertRequest
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HEAD
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface SupabaseAuthApi {
  @POST("auth/v1/signup")
  suspend fun signUp(@Body body: AuthSignUpRequest): Response<AuthSessionResponse>

  @POST("auth/v1/token?grant_type=password")
  suspend fun signInWithPassword(@Body body: AuthSignInRequest): Response<AuthSessionResponse>

  @POST("auth/v1/token?grant_type=password")
  suspend fun signInWithPhone(@Body body: AuthPhoneSignInRequest): Response<AuthSessionResponse>

  @POST("auth/v1/recover")
  suspend fun recoverPassword(
    @Body body: AuthRecoverRequest,
    @Query("redirect_to") redirectTo: String? = null,
  ): Response<Void>

  @PUT("auth/v1/user")
  suspend fun updateUser(
    @Body body: AuthUpdateUserRequest,
    @Header("Authorization") authorization: String,
  ): Response<SupabaseAuthUser>

  @POST("auth/v1/token?grant_type=refresh_token")
  suspend fun refreshSession(@Body body: AuthRefreshRequest): Response<AuthSessionResponse>

  @GET("auth/v1/user")
  suspend fun getCurrentUser(): Response<SupabaseAuthUser>

  @POST("auth/v1/logout")
  suspend fun signOut(): Response<Void>
}

interface SupabaseRestApi {
  @GET("rest/v1/profiles")
  suspend fun getProfile(
    @Query("id") idFilter: String,
    @Query("select") select: String = "*",
    @Header("Authorization") authorization: String? = null,
  ): Response<List<Profile>>

  @POST("rest/v1/rpc/lookup_auth_email_by_phone")
  suspend fun lookupAuthEmailByPhone(
    @Body body: LookupAuthEmailByPhoneRequest,
    @Header("Authorization") authorization: String? = null,
  ): Response<ResponseBody>

  @Headers("Prefer: resolution=merge-duplicates,return=representation")
  @POST("rest/v1/profiles")
  suspend fun upsertProfile(
    @Query("on_conflict") onConflict: String = "id",
    @Body body: ProfileInsertRequest,
    @Header("Authorization") authorization: String? = null,
  ): Response<List<Profile>>

  @Headers("Prefer: return=representation")
  @PATCH("rest/v1/profiles")
  suspend fun updateProfile(
    @Query("id") idFilter: String,
    @Body body: ProfileUpdateRequest,
    @Header("Authorization") authorization: String? = null,
  ): Response<List<Profile>>

  @Headers("Prefer: return=representation")
  @PATCH("rest/v1/profiles")
  suspend fun updateProfileFcmToken(
    @Query("id") idFilter: String,
    @Body body: ProfileFcmTokenUpdateRequest,
    @Header("Authorization") authorization: String? = null,
  ): Response<List<Profile>>

  /**
   * Exact registered player count using Supabase PostgREST Count.EXACT head request.
   */
  @Headers("Prefer: count=exact")
  @HEAD("rest/v1/profiles")
  suspend fun getProfilesExactCountHead(
    @Query("select") select: String = "id",
  ): Response<Void>

  @Headers("Prefer: count=exact")
  @GET("rest/v1/tournaments")
  suspend fun getTournaments(
    @Query("select") select: String = "*",
    @Query("order") order: String = "starts_at.asc.nullslast,created_at.asc,id.asc",
    @Query("mode") modeFilter: String? = null,
    @Query("or") orFilter: String? = null,
    @Query("status") statusFilter: String? = null,
    @Query("offset") offset: Int = 0,
    @Query("limit") limit: Int = 25,
  ): Response<List<Tournament>>

  @GET("rest/v1/tournaments")
  suspend fun getTournamentById(
    @Query("id") idFilter: String,
    @Query("select") select: String = "*",
    @Query("limit") limit: Int = 1,
  ): Response<List<Tournament>>

  @GET("rest/v1/tournaments")
  suspend fun getTournamentsByIds(
    @Query("id") idInFilter: String,
    @Query("select") select: String = "*",
  ): Response<List<Tournament>>

  @GET("rest/v1/tournament_participants")
  suspend fun getUserParticipants(
    @Query("user_id") userIdFilter: String,
    @Query("select") select: String = "*",
  ): Response<List<TournamentEntry>>

  @GET("rest/v1/tournament_participants")
  suspend fun getTournamentParticipantsTable(
    @Query("tournament_id") tournamentIdFilter: String,
    @Query("select") select: String = "*",
    @Query("order") order: String = "slot_number.asc",
  ): Response<List<TournamentEntry>>

  @GET("rest/v1/tournament_participants")
  suspend fun getTournamentParticipantsForIds(
    @Query("tournament_id") tournamentIdInFilter: String,
    @Query("select") select: String = "id,tournament_id,user_id,slot_number",
  ): Response<List<TournamentEntry>>

  @Headers("Prefer: count=exact")
  @HEAD("rest/v1/tournament_participants")
  suspend fun getTournamentParticipantsCountHead(
    @Query("tournament_id") tournamentIdFilter: String,
    @Query("select") select: String = "id",
  ): Response<Void>

  @GET("rest/v1/tournament_entries")
  suspend fun getUserEntries(
    @Query("user_id") userIdFilter: String,
    @Query("select") select: String = "*",
    @Query("order") order: String = "created_at.desc",
  ): Response<List<TournamentEntry>>

  @GET("rest/v1/tournament_entries")
  suspend fun getTournamentEntries(
    @Query("tournament_id") tournamentIdFilter: String,
    @Query("select") select: String = "*",
    @Query("order") order: String = "slot_number.asc.nullslast,created_at.asc",
  ): Response<List<TournamentEntry>>

  @GET("rest/v1/tournament_entries")
  suspend fun getTournamentEntriesForIds(
    @Query("tournament_id") tournamentIdInFilter: String,
    @Query("select") select: String = "id,tournament_id,user_id,slot_number",
  ): Response<List<TournamentEntry>>

  @Headers("Prefer: count=exact")
  @HEAD("rest/v1/tournament_entries")
  suspend fun getTournamentEntriesCountHead(
    @Query("tournament_id") tournamentIdFilter: String,
    @Query("select") select: String = "id",
  ): Response<Void>

  @Headers("Prefer: return=representation")
  @POST("rest/v1/tournament_entries")
  suspend fun createTournamentEntry(
    @Body body: TournamentEntryInsertRequest,
  ): Response<List<TournamentEntry>>

  @POST("rest/v1/rpc/join_tournament_atomic")
  suspend fun joinTournamentAtomic(
    @Body body: JoinTournamentAtomicRpcRequest,
  ): Response<ResponseBody>

  @POST("rest/v1/rpc/get_tournament_participants")
  suspend fun getTournamentParticipants(
    @Body body: GetTournamentParticipantsRpcRequest,
  ): Response<List<TournamentEntry>>

  /**
   * Strictly reads from `leaderboard_top50` only.
   */
  @GET("rest/v1/leaderboard_top50")
  suspend fun getLeaderboardTop50(
    @Query("period") periodFilter: String? = null,
    @Query("select") select: String = "*",
    @Query("order") order: String = "rank.asc",
    @Query("limit") limit: Int = 50,
  ): Response<List<LeaderboardEntry>>

  @GET("rest/v1/wallet_requests")
  suspend fun getWalletRequests(
    @Query("user_id") userIdFilter: String,
    @Query("select") select: String = "*",
    @Query("order") order: String = "created_at.desc",
  ): Response<List<WalletRequest>>

  @GET("rest/v1/wallet_transactions")
  suspend fun getWalletTransactions(
    @Query("user_id") userIdFilter: String,
    @Query("select") select: String = "*",
    @Query("order") order: String = "created_at.desc",
    @Query("limit") limit: Int = 100,
  ): Response<List<WalletLedgerEntry>>

  @GET("rest/v1/wallet_transactions")
  suspend fun getWalletTransactionsForTournament(
    @Query("user_id") userIdFilter: String,
    @Query("tournament_id") tournamentIdFilter: String,
    @Query("select") select: String = "*",
    @Query("limit") limit: Int = 50,
  ): Response<List<WalletLedgerEntry>>

  @GET("rest/v1/wallet_ledger")
  suspend fun getWalletLedger(
    @Query("user_id") userIdFilter: String,
    @Query("select") select: String = "*",
    @Query("order") order: String = "created_at.desc",
    @Query("limit") limit: Int = 100,
  ): Response<List<WalletLedgerEntry>>

  @GET("rest/v1/wallet_transactions")
  suspend fun getAllWalletTransactions(
    @Query("select") select: String = "*",
    @Query("order") order: String = "created_at.desc",
    @Query("limit") limit: Int = 500,
  ): Response<List<WalletLedgerEntry>>

  @GET("rest/v1/tournament_participants")
  suspend fun getAllTournamentParticipants(
    @Query("select") select: String = "id,tournament_id,user_id,payout",
    @Query("limit") limit: Int = 500,
  ): Response<List<TournamentEntry>>

  @POST("rest/v1/rpc/request_withdrawal_escrow")
  suspend fun requestWithdrawalEscrow(
    @Body body: RequestWithdrawalEscrowRpcRequest,
  ): Response<WalletRequest>

  @Headers("Prefer: return=representation")
  @POST("rest/v1/wallet_requests")
  suspend fun createWalletRequest(
    @Body body: WalletRequestInsert,
  ): Response<List<WalletRequest>>

  @GET("rest/v1/wallet_requests")
  suspend fun getAllWalletRequests(
    @Query("type") typeFilter: String? = null,
    @Query("select") select: String = "*",
    @Query("order") order: String = "created_at.desc",
    @Query("limit") limit: Int = 150,
  ): Response<List<WalletRequest>>

  @GET("rest/v1/wallet_requests")
  suspend fun getWalletRequestById(
    @Query("id") idFilter: String,
    @Query("select") select: String = "*",
    @Query("limit") limit: Int = 1,
  ): Response<List<WalletRequest>>

  @Headers("Prefer: return=representation")
  @PATCH("rest/v1/wallet_requests")
  suspend fun updateWalletRequestStatus(
    @Query("id") idFilter: String,
    @Query("select") select: String = "*",
    @Body body: WalletRequestStatusUpdate,
  ): Response<List<WalletRequest>>

  @Headers("Prefer: return=representation")
  @PATCH("rest/v1/wallet_requests")
  suspend fun updateWalletRequestStatusOnly(
    @Query("id") idFilter: String,
    @Query("select") select: String = "*",
    @Body body: WalletRequestStatusOnlyUpdate,
  ): Response<List<WalletRequest>>

  @Headers("Prefer: return=representation")
  @PATCH("rest/v1/wallet_requests")
  suspend fun updateWalletRequestRedeemCode(
    @Query("id") idFilter: String,
    @Query("select") select: String = "*",
    @Body body: WalletRequestRedeemCodeUpdate,
  ): Response<List<WalletRequest>>

  @Headers("Prefer: return=representation")
  @PATCH("rest/v1/wallet_requests")
  suspend fun updateWalletRequestUtrFallback(
    @Query("id") idFilter: String,
    @Query("select") select: String = "*",
    @Body body: WalletRequestUtrFallbackUpdate,
  ): Response<List<WalletRequest>>

  @Headers("Prefer: return=representation")
  @POST("rest/v1/tournaments")
  suspend fun createTournament(
    @Body body: TournamentInsertRequest,
  ): Response<List<Tournament>>

  @Headers("Prefer: return=representation")
  @PATCH("rest/v1/tournaments")
  suspend fun updateTournament(
    @Query("id") idFilter: String,
    @Body body: TournamentUpdateRequest,
  ): Response<List<Tournament>>

  @Headers("Prefer: return=representation")
  @PATCH("rest/v1/tournament_participants")
  suspend fun updateTournamentParticipant(
    @Query("tournament_id") tournamentIdFilter: String,
    @Query("user_id") userIdFilter: String,
    @Body body: TournamentParticipantUpdateRequest,
  ): Response<List<TournamentEntry>>

  @Headers("Prefer: return=representation")
  @PATCH("rest/v1/tournament_entries")
  suspend fun updateTournamentEntry(
    @Query("tournament_id") tournamentIdFilter: String,
    @Query("user_id") userIdFilter: String,
    @Body body: TournamentParticipantUpdateRequest,
  ): Response<List<TournamentEntry>>

  @Headers("Prefer: return=representation")
  @POST("rest/v1/wallet_transactions")
  suspend fun createWalletTransaction(
    @Body body: WalletTransactionInsertRequest,
  ): Response<List<WalletLedgerEntry>>

  @DELETE("rest/v1/tournaments")
  suspend fun deleteTournament(
    @Query("id") idFilter: String,
  ): Response<Void>

  @GET("rest/v1/profiles")
  suspend fun getProfilesByIds(
    @Query("id") idInFilter: String,
    @Query("select") select: String = "id,in_game_name,free_fire_uid",
  ): Response<List<Profile>>

  @GET("rest/v1/profiles")
  suspend fun getAllProfiles(
    @Query("select") select: String = "*",
    @Query("order") order: String = "created_at.desc",
    @Query("limit") limit: Int = 100,
  ): Response<List<Profile>>

  @GET("rest/v1/banned_phones")
  suspend fun getBannedPhones(
    @Query("select") select: String = "*",
    @Query("order") order: String = "created_at.desc",
  ): Response<List<BannedPhone>>

  @Headers("Prefer: return=representation")
  @POST("rest/v1/banned_phones")
  suspend fun addBannedPhone(
    @Body body: BannedPhoneInsertRequest,
  ): Response<List<BannedPhone>>

  @DELETE("rest/v1/banned_phones")
  suspend fun deleteBannedPhone(
    @Query("id") idFilter: String,
  ): Response<Void>

  @GET("rest/v1/notices")
  suspend fun getNotices(
    @Query("select") select: String = "*",
    @Query("order") order: String = "created_at.desc",
    @Query("limit") limit: Int = 20,
  ): Response<List<Notice>>

  @Headers("Prefer: return=representation")
  @POST("rest/v1/notices")
  suspend fun createNotice(
    @Body body: NoticeInsertRequest,
  ): Response<List<Notice>>

  @POST("rest/v1/rpc/admin_adjust_player_wallet")
  suspend fun adminAdjustPlayerWallet(
    @Body body: AdminAdjustWalletRpcRequest,
  ): Response<Profile>

  @POST("rest/v1/rpc/admin_moderate_wallet_request")
  suspend fun adminModerateWalletRequest(
    @Body body: AdminModerateWalletRequestRpcRequest,
  ): Response<WalletRequest>

  @POST("rest/v1/rpc/admin_moderate_wallet_request")
  suspend fun adminModerateWalletRequest3Arg(
    @Body body: AdminModerateWalletRequest3ArgRpcRequest,
  ): Response<WalletRequest>

  @POST("rest/v1/rpc/admin_moderate_wallet_request")
  suspend fun adminModerateWalletRequestMinimal(
    @Body body: AdminModerateWalletRequestMinimalRpcRequest,
  ): Response<WalletRequest>

  @POST("rest/v1/rpc/admin_remove_from_leaderboard")
  suspend fun adminRemoveFromLeaderboard(
    @Body body: AdminRemoveLeaderboardRpcRequest,
  ): Response<Void>

  @POST("rest/v1/rpc/admin_clear_old_transactions")
  suspend fun adminClearOldTransactions(
    @Body body: ClearOldTransactionsRpcRequest = ClearOldTransactionsRpcRequest(),
  ): Response<Int>

  @POST("rest/v1/rpc/admin_delete_tournament_with_refund")
  suspend fun adminDeleteTournamentWithRefund(
    @Body body: AdminDeleteTournamentRpcRequest,
  ): Response<ResponseBody>

  @GET("rest/v1/mode_banners")
  suspend fun getModeBanners(
    @Query("select") select: String = "*",
  ): Response<List<ModeBannerRecord>>

  @Headers("Prefer: resolution=merge-duplicates,return=representation")
  @POST("rest/v1/mode_banners")
  suspend fun upsertModeBanner(
    @Query("on_conflict") onConflict: String = "mode_key",
    @Body body: ModeBannerUpsertRequest,
  ): Response<List<ModeBannerRecord>>
}

interface SupabaseFunctionsApi {
  @POST("functions/v1/send-room-notification")
  suspend fun sendRoomNotification(
    @Body body: SendRoomNotificationRequest,
  ): Response<ResponseBody>
}

interface SupabaseStorageApi {
  @POST("storage/v1/object/avatars/{path}")
  suspend fun uploadAvatar(
    @Path(value = "path", encoded = true) path: String,
    @Header("Content-Type") contentType: String,
    @Header("x-upsert") upsert: String = "true",
    @Body body: RequestBody,
  ): Response<ResponseBody>

  @POST("storage/v1/object/sign/avatars/{path}")
  suspend fun createSignedAvatarUrl(
    @Path(value = "path", encoded = true) path: String,
    @Body body: StorageSignRequest = StorageSignRequest(),
  ): Response<StorageSignResponse>

  @POST("storage/v1/object/banners/{path}")
  suspend fun uploadModeBanner(
    @Path(value = "path", encoded = true) path: String,
    @Header("Content-Type") contentType: String,
    @Header("x-upsert") upsert: String = "true",
    @Body body: RequestBody,
  ): Response<ResponseBody>

  @POST("storage/v1/object/sign/banners/{path}")
  suspend fun createSignedBannerUrl(
    @Path(value = "path", encoded = true) path: String,
    @Body body: StorageSignRequest = StorageSignRequest(),
  ): Response<StorageSignResponse>
}
