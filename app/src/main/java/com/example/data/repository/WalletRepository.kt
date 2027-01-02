package com.example.data.repository

import com.example.data.model.RequestWithdrawalEscrowRpcRequest
import com.example.data.model.WalletLedgerEntry
import com.example.data.model.WalletRequest
import com.example.data.model.WalletRequestInsert
import com.example.data.remote.SupabaseClient
import java.util.UUID

enum class WithdrawMethod(val label: String) {
  UPI("UPI"),
  REDEEM("Redeem"),
}

object WalletRules {
  const val DEPOSIT_MIN_INR = 10
  const val DEPOSIT_MAX_INR = 500
  const val WITHDRAW_MIN_INR = 50
  const val WITHDRAW_MAX_INR = 300
  const val DEPOSIT_PAYEE_NAME = "Aditya Kumar"
  const val DEPOSIT_UPI_ID = "adityakumar28yt-2@okicici"
  const val DEPOSIT_SESSION_DURATION_MS = 5 * 60_000L
  const val REDEEM_PREFIX = "REDEEM:"

  private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

  fun isValidDepositAmount(
    amount: Double,
    minInr: Int = DEPOSIT_MIN_INR,
    maxInr: Int = DEPOSIT_MAX_INR,
  ): Boolean {
    return amount in minInr.toDouble()..maxInr.toDouble()
  }

  fun isValidDepositRef(reference: String): Boolean {
    val clean = reference.trim()
    return (clean.length == 4 && clean.all(Char::isDigit)) || clean.length >= 6
  }

  fun isValidWithdrawAmount(
    amount: Double,
    minInr: Int = WITHDRAW_MIN_INR,
    maxInr: Int = WITHDRAW_MAX_INR,
  ): Boolean {
    return amount in minInr.toDouble()..maxInr.toDouble()
  }

  fun isValidUpiId(upiId: String): Boolean {
    val clean = upiId.trim()
    return clean.contains("@") && clean.length >= 5 && !clean.contains(" ")
  }

  fun isValidEmail(email: String): Boolean {
    return EMAIL_REGEX.matches(email.trim())
  }

  fun encodeWithdrawDestination(method: WithdrawMethod, rawDestination: String): String {
    val clean = rawDestination.trim()
    return if (method == WithdrawMethod.REDEEM) {
      "$REDEEM_PREFIX$clean"
    } else {
      clean
    }
  }

  fun isRedeemRequest(upiIdField: String?): Boolean {
    return upiIdField?.startsWith(REDEEM_PREFIX, ignoreCase = true) == true
  }

  fun extractRedeemEmail(upiIdField: String?): String {
    val raw = upiIdField?.trim().orEmpty()
    return if (isRedeemRequest(raw)) {
      raw.substringAfter(":").trim()
    } else {
      raw
    }
  }

  fun formatWithdrawDestinationLabel(upiIdField: String?): String {
    val raw = upiIdField?.trim().orEmpty()
    return if (isRedeemRequest(raw)) {
      val email = extractRedeemEmail(raw)
      "Redeem Email: ${email.ifEmpty { "-" }}"
    } else {
      "UPI: ${raw.ifEmpty { "-" }}"
    }
  }

  fun formatDepositRefLabel(utrReference: String?): String {
    val clean = utrReference?.trim().orEmpty()
    return when {
      clean.isEmpty() -> "TXN Ref: -"
      clean.length == 4 && clean.all(Char::isDigit) -> "TXN Last 4: $clean"
      else -> "UTR: $clean"
    }
  }
}

class WalletRepository(
  private val client: SupabaseClient,
  private val authRepository: AuthRepository,
) {
  suspend fun fetchWalletRequests(userId: String): RepoResult<List<WalletRequest>> {
    val cleanUserId = userId.trim()
    if (!TournamentRepository.isValidUuid(cleanUserId)) {
      return RepoResult.Error("Invalid user session ID.")
    }
    return authRepository.executeRestCall("Failed to load wallet requests.") {
      client.restApi.getWalletRequests(userIdFilter = "eq.$cleanUserId")
    }
  }

  suspend fun fetchWalletLedger(userId: String): RepoResult<List<WalletLedgerEntry>> {
    val cleanUserId = userId.trim()
    if (!TournamentRepository.isValidUuid(cleanUserId)) {
      return RepoResult.Success(emptyList())
    }
    return authRepository.executeAuthenticated {
      val txResponse = runCatching {
        client.restApi.getWalletTransactions(userIdFilter = "eq.$cleanUserId")
      }.getOrNull()

      if (txResponse != null) {
        if (txResponse.isSuccessful) {
          return@executeAuthenticated RepoResult.Success(txResponse.body().orEmpty())
        }
        val err = client.parseRawRpcError(txResponse, "")
        val isMissingTable = txResponse.code() == 404 ||
          err.code.equals("PGRST205", ignoreCase = true) ||
          err.code.equals("42P01", ignoreCase = true) ||
          err.message.contains("does not exist", ignoreCase = true) ||
          err.message.contains("could not find the table", ignoreCase = true)
        if (!isMissingTable) {
          return@executeAuthenticated RepoResult.Error(
            message = err.message.ifBlank { "Failed to load wallet transactions." },
            isUnauthorized = txResponse.code() == 401,
          )
        }
      }

      val legacyResponse = runCatching {
        client.restApi.getWalletLedger(userIdFilter = "eq.$cleanUserId")
      }.getOrNull() ?: return@executeAuthenticated RepoResult.Success(emptyList())

      if (legacyResponse.isSuccessful) {
        return@executeAuthenticated RepoResult.Success(legacyResponse.body().orEmpty())
      }
      val err = client.parseRawRpcError(legacyResponse, "")
      val isMissingTable = legacyResponse.code() == 404 ||
        err.code.equals("PGRST205", ignoreCase = true) ||
        err.code.equals("42P01", ignoreCase = true)
      if (isMissingTable) {
        return@executeAuthenticated RepoResult.Success(emptyList())
      }
      RepoResult.Error(
        message = err.message.ifBlank { "Failed to load wallet transactions." },
        isUnauthorized = legacyResponse.code() == 401,
      )
    }
  }

  /**
   * Submits a deposit request with status='pending'.
   * Accepts either a 4-digit transaction suffix (from QR scan flow) or a full UTR (>= 6 chars).
   * Never mutates profiles.wallet_balance or approves wallet_requests from client code.
   */
  suspend fun submitDepositRequest(
    userId: String,
    amount: Double,
    utrReference: String,
    minAmountInr: Int = WalletRules.DEPOSIT_MIN_INR,
    maxAmountInr: Int = WalletRules.DEPOSIT_MAX_INR,
  ): RepoResult<WalletRequest> {
    if (!WalletRules.isValidDepositAmount(amount, minAmountInr, maxAmountInr)) {
      return RepoResult.Error(
        "Deposit amount must be between ₹$minAmountInr and ₹$maxAmountInr."
      )
    }
    val cleanRef = utrReference.trim()
    if (!WalletRules.isValidDepositRef(cleanRef)) {
      return RepoResult.Error("Enter the last 4 digits of your transaction ID.")
    }

    return authRepository.executeAuthenticated {
      val response = client.restApi.createWalletRequest(
        WalletRequestInsert(
          user_id = userId,
          type = "deposit",
          amount = amount,
          utr_reference = cleanRef,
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
   * Atomically validates, deducts/holds the requested amount from the player's Winnings balance,
   * logs an escrow debit entry, and creates a pending withdrawal request in a single DB transaction.
   */
  suspend fun submitWithdrawalRequest(
    userId: String,
    amount: Double,
    destination: String,
    method: WithdrawMethod = WithdrawMethod.UPI,
    minAmountInr: Int = WalletRules.WITHDRAW_MIN_INR,
    maxAmountInr: Int = WalletRules.WITHDRAW_MAX_INR,
    idempotencyKey: String? = null,
  ): RepoResult<WalletRequest> {
    if (!amount.isFinite() || !WalletRules.isValidWithdrawAmount(amount, minAmountInr, maxAmountInr)) {
      return RepoResult.Error(
        "Withdrawal amount must be between ₹$minAmountInr and ₹$maxAmountInr."
      )
    }
    val cleanDest = destination.trim()
    if (method == WithdrawMethod.UPI && !WalletRules.isValidUpiId(cleanDest)) {
      return RepoResult.Error("Enter a valid UPI ID (e.g. player@upi).")
    }
    if (method == WithdrawMethod.REDEEM && !WalletRules.isValidEmail(cleanDest)) {
      return RepoResult.Error("Enter a valid delivery email for your redeem code.")
    }
    val encodedDest = WalletRules.encodeWithdrawDestination(method, cleanDest)
    val safeKey = idempotencyKey?.trim()?.takeIf { it.isNotEmpty() } ?: UUID.randomUUID().toString()

    return authRepository.executeAuthenticated {
      val response = try {
        client.restApi.requestWithdrawalEscrow(
          RequestWithdrawalEscrowRpcRequest(
            p_amount = amount,
            p_destination = encodedDest,
            p_min_amount = minAmountInr.toDouble(),
            p_max_amount = maxAmountInr.toDouble(),
            p_idempotency_key = safeKey,
          )
        )
      } catch (e: Exception) {
        return@executeAuthenticated RepoResult.Error(
          message = e.message ?: "Network error while submitting withdrawal request.",
        )
      }
      if (!response.isSuccessful) {
        val parsed = client.parseRawRpcError(response, "Could not submit withdrawal request.")
        val rpcMissing = response.code() == 404 ||
          parsed.code.equals("PGRST202", ignoreCase = true) ||
          parsed.message.contains("could not find the function", ignoreCase = true)
        val errMsg = if (rpcMissing) {
          "Withdrawal escrow RPC (request_withdrawal_escrow) is missing on Supabase. Run supabase/request_withdrawal_escrow.sql in Supabase SQL Editor."
        } else {
          parsed.message.ifBlank { "Could not submit withdrawal request." }
        }
        return@executeAuthenticated RepoResult.Error(
          message = errMsg,
          isUnauthorized = response.code() == 401,
        )
      }
      val created = response.body()
        ?: return@executeAuthenticated RepoResult.Error("Withdrawal request returned empty response.")
      RepoResult.Success(created)
    }
  }
}
