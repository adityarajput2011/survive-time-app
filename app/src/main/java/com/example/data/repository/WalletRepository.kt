package com.example.data.repository

import com.example.data.model.WalletRequest
import com.example.data.model.WalletRequestInsert
import com.example.data.remote.SupabaseClient

class WalletRepository(
  private val client: SupabaseClient,
  private val authRepository: AuthRepository,
) {
  suspend fun fetchWalletRequests(userId: String): RepoResult<List<WalletRequest>> {
    return authRepository.executeRestCall("Failed to load wallet requests.") {
      client.restApi.getWalletRequests(userIdFilter = "eq.$userId")
    }
  }

  /**
   * Submits a deposit request with status='pending'.
   * Never mutates profiles.wallet_balance or approves wallet_requests from client code.
   */
  suspend fun submitDepositRequest(
    userId: String,
    amount: Double,
    utrReference: String,
  ): RepoResult<WalletRequest> {
    if (amount <= 0.0) return RepoResult.Error("Enter a valid deposit amount greater than 0.")
    val cleanUtr = utrReference.trim()
    if (cleanUtr.length < 6) return RepoResult.Error("Enter a valid UTR reference number.")

    return authRepository.executeAuthenticated {
      val response = client.restApi.createWalletRequest(
        WalletRequestInsert(
          user_id = userId,
          type = "deposit",
          amount = amount,
          utr_reference = cleanUtr,
          upi_id = null,
          status = "pending",
        )
      )
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Could not submit deposit request."),
          isUnauthorized = response.code() == 401,
        )
      }
      val created = response.body()?.firstOrNull()
        ?: return@executeAuthenticated RepoResult.Error("Deposit request returned empty response.")
      RepoResult.Success(created)
    }
  }

  /**
   * Submits a withdrawal request with status='pending'.
   * Never mutates profiles.wallet_balance or approves wallet_requests from client code.
   */
  suspend fun submitWithdrawalRequest(
    userId: String,
    amount: Double,
    upiId: String,
  ): RepoResult<WalletRequest> {
    if (amount <= 0.0) return RepoResult.Error("Enter a valid withdrawal amount greater than 0.")
    val cleanUpi = upiId.trim()
    if (!cleanUpi.contains("@") || cleanUpi.length < 5) {
      return RepoResult.Error("Enter a valid UPI ID (e.g. player@upi).")
    }

    return authRepository.executeAuthenticated {
      val response = client.restApi.createWalletRequest(
        WalletRequestInsert(
          user_id = userId,
          type = "withdrawal",
          amount = amount,
          utr_reference = null,
          upi_id = cleanUpi,
          status = "pending",
        )
      )
      if (!response.isSuccessful) {
        return@executeAuthenticated RepoResult.Error(
          message = client.parseErrorMessage(response, "Could not submit withdrawal request."),
          isUnauthorized = response.code() == 401,
        )
      }
      val created = response.body()?.firstOrNull()
        ?: return@executeAuthenticated RepoResult.Error("Withdrawal request returned empty response.")
      RepoResult.Success(created)
    }
  }
}
