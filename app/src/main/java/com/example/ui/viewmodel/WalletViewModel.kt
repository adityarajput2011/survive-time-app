package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.WalletRequest
import com.example.data.repository.RepoResult
import com.example.data.repository.WalletRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WalletActionTab {
  DEPOSIT,
  WITHDRAWAL,
}

data class WalletUiState(
  val requests: List<WalletRequest> = emptyList(),
  val activeTab: WalletActionTab = WalletActionTab.DEPOSIT,
  val isLoading: Boolean = false,
  val isRefreshing: Boolean = false,
  val isSubmitting: Boolean = false,
  val errorMessage: String? = null,
  val successMessage: String? = null,
)

class WalletViewModel(
  private val walletRepository: WalletRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(WalletUiState())
  val uiState: StateFlow<WalletUiState> = _uiState.asStateFlow()

  fun setTab(tab: WalletActionTab) {
    _uiState.update { it.copy(activeTab = tab, errorMessage = null, successMessage = null) }
  }

  fun loadRequests(
    userId: String?,
    silent: Boolean = false,
    isManualRefresh: Boolean = false,
  ) {
    if (userId.isNullOrBlank()) return
    if (isManualRefresh && _uiState.value.isRefreshing) return
    viewModelScope.launch {
      _uiState.update { current ->
        val showInitialLoader = !silent && !isManualRefresh && current.requests.isEmpty()
        current.copy(
          isLoading = showInitialLoader,
          isRefreshing = isManualRefresh,
          errorMessage = if (silent) current.errorMessage else null,
        )
      }
      when (val result = walletRepository.fetchWalletRequests(userId)) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(requests = result.data, isLoading = false, isRefreshing = false)
          }
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              isLoading = false,
              isRefreshing = false,
              errorMessage = if (silent) it.errorMessage else result.message,
            )
          }
        }
      }
    }
  }

  fun submitDeposit(userId: String?, amountText: String, utrReference: String, onSuccess: () -> Unit) {
    if (userId.isNullOrBlank()) return
    val amount = amountText.trim().toDoubleOrNull()
    if (amount == null || amount <= 0.0) {
      _uiState.update { it.copy(errorMessage = "Enter a valid deposit amount.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
      when (val result = walletRepository.submitDepositRequest(userId, amount, utrReference)) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isSubmitting = false,
              requests = listOf(result.data) + state.requests,
              successMessage = "Deposit request submitted as pending verification.",
            )
          }
          onSuccess()
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
        }
      }
    }
  }

  fun submitWithdrawal(
    userId: String?,
    amountText: String,
    upiId: String,
    currentBalance: Double,
    onSuccess: () -> Unit,
  ) {
    if (userId.isNullOrBlank()) return
    val amount = amountText.trim().toDoubleOrNull()
    if (amount == null || amount <= 0.0) {
      _uiState.update { it.copy(errorMessage = "Enter a valid withdrawal amount.") }
      return
    }
    if (amount > currentBalance) {
      _uiState.update {
        it.copy(errorMessage = "Requested amount exceeds your current wallet balance.")
      }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
      when (val result = walletRepository.submitWithdrawalRequest(userId, amount, upiId)) {
        is RepoResult.Success -> {
          _uiState.update { state ->
            state.copy(
              isSubmitting = false,
              requests = listOf(result.data) + state.requests,
              successMessage = "Withdrawal request submitted as pending verification.",
            )
          }
          onSuccess()
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
        }
      }
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(errorMessage = null, successMessage = null) }
  }

  class Factory(private val walletRepository: WalletRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return WalletViewModel(walletRepository) as T
    }
  }
}
