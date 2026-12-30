package com.example.data.repository

import com.example.data.model.LeaderboardEntry
import com.example.data.remote.SupabaseClient

class LeaderboardRepository(
  private val client: SupabaseClient,
  private val authRepository: AuthRepository,
) {
  /**
   * Reads strictly from `leaderboard_top50` only.
   */
  suspend fun fetchTop50(period: String? = null): RepoResult<List<LeaderboardEntry>> {
    return authRepository.executeRestCall("Failed to load leaderboard.") {
      client.restApi.getLeaderboardTop50(
        periodFilter = period?.takeIf { it.isNotBlank() && it != "all" }?.let { "eq.$it" },
        limit = 50,
      )
    }
  }
}
