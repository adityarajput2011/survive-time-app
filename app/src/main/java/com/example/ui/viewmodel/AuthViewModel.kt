package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.Profile
import com.example.data.repository.AuthRepository
import com.example.data.repository.ChangePasswordResult
import com.example.data.repository.RepoResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
  val isInitializing: Boolean = true,
  val isSubmitting: Boolean = false,
  val isAuthenticated: Boolean = false,
  val userId: String? = null,
  val userEmail: String? = null,
  val profile: Profile? = null,
  val isLoadingProfile: Boolean = false,
  val isRefreshingProfile: Boolean = false,
  val isUploadingAvatar: Boolean = false,
  val isLookingUpEmail: Boolean = false,
  val maskedMatchedEmail: String? = null,
  val emailLookupError: String? = null,
  val showResetViaGmailShortcut: Boolean = false,
  val recoveryAccessToken: String? = null,
  val errorMessage: String? = null,
  val infoMessage: String? = null,
)

class AuthViewModel(
  private val authRepository: AuthRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(AuthUiState())
  val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

  private var lastLoadedUserId: String? = null

  init {
    viewModelScope.launch {
      authRepository.sessionFlow.collect { session ->
        val authenticated = session.isAuthenticated || session.hasRefreshableSession
        _uiState.update {
          it.copy(
            isInitializing = false,
            isAuthenticated = authenticated,
            userId = session.userId,
            userEmail = session.userEmail,
            profile = if (authenticated && session.userId == it.userId) it.profile else null,
          )
        }
        if (
          authenticated &&
          session.userId != null &&
          session.userId != lastLoadedUserId &&
          !_uiState.value.isSubmitting
        ) {
          lastLoadedUserId = session.userId
          loadOrCreateProfile(session.userId, session.userEmail)
        } else if (!authenticated) {
          lastLoadedUserId = null
        }
      }
    }
  }

  private fun loadOrCreateProfile(userId: String, email: String?) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingProfile = true) }
      // Proactively refresh access token on cold start / rebuild so valid sessions never drop.
      authRepository.refreshSessionIfNeeded()
      when (val result = authRepository.ensureProfile(userId, email)) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(
              isLoadingProfile = false,
              profile = result.data,
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              isLoadingProfile = false,
              errorMessage = result.message,
            )
          }
        }
      }
    }
  }

  fun signIn(mobileOrEmail: String, password: String) {
    val clean = mobileOrEmail.trim()
    val digits10 = authRepository.normalizeIndianDigits10(clean)
    if (clean.isBlank() || (!clean.contains("@") && digits10.length != 10)) {
      _uiState.update { it.copy(errorMessage = "Enter a valid 10-digit Indian mobile number (e.g. +91 98765 43210).") }
      return
    }
    if (password.length < 6) {
      _uiState.update { it.copy(errorMessage = "Password must be at least 6 characters.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
      when (val result = authRepository.signInWithMobileOrEmail(clean, password)) {
        is RepoResult.Success -> {
          lastLoadedUserId = result.data.id
          _uiState.update {
            it.copy(
              isSubmitting = false,
              isAuthenticated = true,
              profile = result.data,
              userId = result.data.id,
              userEmail = result.data.email,
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(isSubmitting = false, errorMessage = result.message)
          }
        }
      }
    }
  }

  fun signUp(
    phone: String,
    inGameName: String,
    freeFireUid: String,
    email: String,
    referralCode: String?,
    password: String,
  ) {
    val digits10 = authRepository.normalizeIndianDigits10(phone)
    if (digits10.length != 10) {
      _uiState.update { it.copy(errorMessage = "Enter a valid 10-digit Indian mobile number (e.g. +91 98765 43210).") }
      return
    }
    if (inGameName.isBlank()) {
      _uiState.update { it.copy(errorMessage = "Enter your Free Fire IGN (In-Game Name).") }
      return
    }
    if (email.isBlank() || !email.contains("@")) {
      _uiState.update { it.copy(errorMessage = "Enter a valid Gmail address.") }
      return
    }
    if (password.length < 6) {
      _uiState.update { it.copy(errorMessage = "Create a password with at least 6 characters.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
      when (
        val result = authRepository.signUp(
          email = email,
          password = password,
          inGameName = inGameName,
          freeFireUid = freeFireUid,
          phone = phone,
          referralCode = referralCode,
        )
      ) {
        is RepoResult.Success -> {
          lastLoadedUserId = result.data.id
          _uiState.update {
            it.copy(
              isSubmitting = false,
              isAuthenticated = true,
              profile = result.data,
              userId = result.data.id,
              userEmail = result.data.email ?: email.trim(),
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(isSubmitting = false, errorMessage = result.message)
          }
        }
      }
    }
  }

  fun lookupMaskedEmailForPhone(rawPhone: String) {
    val digits10 = authRepository.normalizeIndianDigits10(rawPhone)
    if (digits10.length != 10) {
      _uiState.update {
        it.copy(
          isLookingUpEmail = false,
          maskedMatchedEmail = null,
          emailLookupError = null,
        )
      }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isLookingUpEmail = true,
          maskedMatchedEmail = null,
          emailLookupError = null,
        )
      }
      when (val result = authRepository.lookupMaskedEmailByPhone(digits10)) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(
              isLookingUpEmail = false,
              maskedMatchedEmail = result.data,
              emailLookupError = null,
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              isLookingUpEmail = false,
              maskedMatchedEmail = null,
              emailLookupError = result.message,
            )
          }
        }
      }
    }
  }

  fun sendPasswordReset(emailOrPhone: String) {
    val trimmed = emailOrPhone.trim()
    val digits10 = authRepository.normalizeIndianDigits10(trimmed)
    if (trimmed.isBlank() || (!trimmed.contains("@") && digits10.length != 10)) {
      _uiState.update {
        it.copy(errorMessage = "Enter a valid 10-digit mobile number.")
      }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isSubmitting = true,
          errorMessage = null,
          infoMessage = null,
          showResetViaGmailShortcut = false,
        )
      }
      when (val result = authRepository.recoverPassword(trimmed)) {
        is RepoResult.Success -> {
          _uiState.update { it.copy(isSubmitting = false, infoMessage = result.data) }
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
        }
      }
    }
  }

  fun changePassword(
    mobile: String,
    optionalEmail: String,
    currentPassword: String,
    newPassword: String,
    confirmPassword: String,
    onSuccess: () -> Unit,
  ) {
    val digits10 = authRepository.normalizeIndianDigits10(mobile)
    if (digits10.length != 10) {
      _uiState.update { it.copy(errorMessage = "Enter a valid 10-digit Indian mobile number.") }
      return
    }
    if (currentPassword.isBlank()) {
      _uiState.update { it.copy(errorMessage = "Enter your current password.") }
      return
    }
    if (newPassword.length < 6) {
      _uiState.update { it.copy(errorMessage = "Create a new password with at least 6 characters.") }
      return
    }
    if (newPassword != confirmPassword) {
      _uiState.update { it.copy(errorMessage = "New password and Confirm password do not match.") }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isSubmitting = true,
          errorMessage = null,
          infoMessage = null,
          showResetViaGmailShortcut = false,
        )
      }
      when (
        val result = authRepository.changePasswordWithCurrentPassword(
          mobile = digits10,
          optionalEmail = optionalEmail,
          currentPassword = currentPassword,
          newPassword = newPassword,
        )
      ) {
        is ChangePasswordResult.Success -> {
          lastLoadedUserId = null
          _uiState.update {
            it.copy(
              isSubmitting = false,
              isAuthenticated = false,
              profile = null,
              showResetViaGmailShortcut = false,
              infoMessage = result.message,
            )
          }
          onSuccess()
        }
        is ChangePasswordResult.WrongCurrentPassword -> {
          _uiState.update {
            it.copy(
              isSubmitting = false,
              errorMessage = result.message,
              showResetViaGmailShortcut = true,
            )
          }
        }
        is ChangePasswordResult.Error -> {
          _uiState.update {
            it.copy(
              isSubmitting = false,
              errorMessage = result.message,
              showResetViaGmailShortcut = false,
            )
          }
        }
      }
    }
  }

  fun enterPasswordRecovery(accessToken: String) {
    if (accessToken.isBlank()) return
    _uiState.update {
      it.copy(
        recoveryAccessToken = accessToken,
        errorMessage = null,
        infoMessage = "Recovery session verified. Create your new password below.",
        showResetViaGmailShortcut = false,
      )
    }
  }

  fun completeRecoveryPasswordReset(
    newPassword: String,
    confirmPassword: String,
    onSuccess: () -> Unit,
  ) {
    val token = _uiState.value.recoveryAccessToken
    if (token.isNullOrBlank()) {
      _uiState.update { it.copy(errorMessage = "Recovery session missing or expired. Request a new reset link.") }
      return
    }
    if (newPassword.length < 6) {
      _uiState.update { it.copy(errorMessage = "New password must be at least 6 characters.") }
      return
    }
    if (newPassword != confirmPassword) {
      _uiState.update { it.copy(errorMessage = "New password and Confirm password do not match.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
      when (val result = authRepository.updatePasswordWithRecoveryToken(token, newPassword)) {
        is RepoResult.Success -> {
          lastLoadedUserId = null
          _uiState.update {
            it.copy(
              isSubmitting = false,
              isAuthenticated = false,
              profile = null,
              recoveryAccessToken = null,
              infoMessage = result.data,
            )
          }
          onSuccess()
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              isSubmitting = false,
              errorMessage = result.message,
            )
          }
        }
      }
    }
  }

  fun cancelRecoveryMode() {
    _uiState.update {
      it.copy(
        recoveryAccessToken = null,
        errorMessage = null,
        infoMessage = null,
      )
    }
  }

  fun refreshProfile(silent: Boolean = false) {
    if (_uiState.value.isRefreshingProfile) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isLoadingProfile = if (silent || it.profile != null) it.isLoadingProfile else true,
          isRefreshingProfile = !silent,
          errorMessage = if (silent) it.errorMessage else null,
        )
      }
      when (val result = authRepository.refreshCurrentProfile()) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(
              isLoadingProfile = false,
              isRefreshingProfile = false,
              profile = result.data,
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              isLoadingProfile = false,
              isRefreshingProfile = false,
              errorMessage = if (silent) it.errorMessage else result.message,
            )
          }
        }
      }
    }
  }

  suspend fun refreshProfileNow() {
    when (val result = authRepository.refreshCurrentProfile()) {
      is RepoResult.Success -> {
        _uiState.update {
          it.copy(
            isLoadingProfile = false,
            isRefreshingProfile = false,
            profile = result.data,
          )
        }
      }
      is RepoResult.Error -> Unit
    }
  }

  fun applyOptimisticBalanceAfterJoin(remainingBalance: Double) {
    val safeRemaining = remainingBalance.coerceAtLeast(0.0)
    _uiState.update { current ->
      val prof = current.profile ?: return@update current
      val deducted = (prof.wallet_balance - safeRemaining).coerceAtLeast(0.0)
      val curDeposit = prof.deposit_balance
      val curWinning = prof.winning_balance
      val (nextDeposit, nextWinning) = if (curDeposit != null && curWinning != null) {
        val fromDeposit = minOf(curDeposit.coerceAtLeast(0.0), deducted)
        val fromWinning = (deducted - fromDeposit).coerceAtLeast(0.0)
        (curDeposit - fromDeposit).coerceAtLeast(0.0) to (curWinning - fromWinning).coerceAtLeast(0.0)
      } else {
        curDeposit to curWinning
      }
      current.copy(
        profile = prof.copy(
          wallet_balance = safeRemaining,
          deposit_balance = nextDeposit,
          winning_balance = nextWinning,
        )
      )
    }
  }

  /**
   * Applies an authoritative Supabase Realtime profile payload for the signed-in user,
   * never mutating balances from local client calculations.
   */
  fun applyRealtimeProfile(profile: Profile) {
    val currentUserId = _uiState.value.userId ?: return
    if (profile.id != currentUserId) return
    _uiState.update { it.copy(profile = profile, isLoadingProfile = false) }
  }

  fun updateProfile(inGameName: String, freeFireUid: String, phone: String) {
    if (inGameName.isBlank()) {
      _uiState.update { it.copy(errorMessage = "In-Game Name cannot be empty.") }
      return
    }
    val preservedAvatarUrl = _uiState.value.profile?.avatar_url
    viewModelScope.launch {
      _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
      when (
        val result = authRepository.updateProfileDetails(
          inGameName = inGameName,
          freeFireUid = freeFireUid,
          phone = phone,
          avatarUrl = preservedAvatarUrl,
        )
      ) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(
              isSubmitting = false,
              profile = result.data,
              infoMessage = "Player profile updated.",
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
        }
      }
    }
  }

  fun uploadAvatar(bytes: ByteArray, mimeType: String, extension: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isUploadingAvatar = true, errorMessage = null, infoMessage = null) }
      when (val result = authRepository.uploadProfileAvatar(bytes, mimeType, extension)) {
        is RepoResult.Success -> {
          _uiState.update {
            it.copy(
              isUploadingAvatar = false,
              profile = result.data,
              infoMessage = "Profile photo updated.",
            )
          }
        }
        is RepoResult.Error -> {
          _uiState.update {
            it.copy(
              isUploadingAvatar = false,
              errorMessage = result.message,
            )
          }
        }
      }
    }
  }

  fun signOut() {
    viewModelScope.launch {
      authRepository.signOut()
      lastLoadedUserId = null
      _uiState.update {
        AuthUiState(isInitializing = false, isAuthenticated = false)
      }
    }
  }

  fun clearMessages() {
    _uiState.update {
      it.copy(
        errorMessage = null,
        infoMessage = null,
        showResetViaGmailShortcut = false,
      )
    }
  }

  class Factory(private val authRepository: AuthRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return AuthViewModel(authRepository) as T
    }
  }
}
