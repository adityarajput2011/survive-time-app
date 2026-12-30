package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.LeaderboardEntry
import com.example.data.repository.LeaderboardRepository
import com.example.data.repository.RepoResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LeaderboardUiState(
  val entries: List<LeaderboardEntry> = emptyList(),
  val availablePeriods: List<String> = emptyList(),
  val selectedPeriod: String = "all",
  val isLoading: Boolean = false,
  val isRefreshing: Boolean = false,
  val errorMessage: String? = null,
)

class LeaderboardViewModel(
  private val leaderboardRepository: LeaderboardRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(LeaderboardUiState())
  val uiState: StateFlow<LeaderboardUiState> = _uiState.asStateFlow()

  fun loadLeaderboard(
    period: String = _uiState.value.selectedPeriod,
    silent: Boolean = false,
    isManualRefresh: Boolean = false,
  ) {
    if (isManualRefresh && _uiState.value.isRefreshing) return
    viewModelScope.launch {
      _uiState.update { current ->
        val showInitialLoader = !silent && !isManualRefresh && current.entries.isEmpty()
        current.copy(
          isLoading = showInitialLoader,
          isRefreshing = isManualRefresh,
          errorMessage = if (silent) current.errorMessage else null,
          selectedPeriod = period,
        )
      }
      when (val result = leaderboardRepository.fetchTop50(period = period)) {
        is RepoResult.Success -> {
          val rows = result.data.sortedBy { it.rank }
          val discoveredPeriods = if (period == "all") {
            rows.map { it.period }.filter { it.isNotBlank() }.distinct()
          } else {
            _uiState.value.availablePeriods
          }
          _uiState.update { state ->
            state.copy(
              entries = rows,
              availablePeriods = discoveredPeriods,
              isLoading = false,
              isRefreshing = false,
            )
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

  class Factory(
    private val leaderboardRepository: LeaderboardRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return LeaderboardViewModel(leaderboardRepository) as T
    }
  }
}
