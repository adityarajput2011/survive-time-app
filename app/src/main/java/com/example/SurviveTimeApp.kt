package com.example

import android.app.Application
import com.example.data.local.SessionStore
import com.example.data.remote.SupabaseClient
import com.example.data.remote.SupabaseRealtimeClient
import com.example.data.repository.AdminStatsRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.FirestoreConfigRepository
import com.example.data.repository.LeaderboardRepository
import com.example.data.repository.TournamentRepository
import com.example.data.repository.WalletRepository

class AppContainer(application: Application) {
  val sessionStore: SessionStore = SessionStore(application.applicationContext)
  val supabaseClient: SupabaseClient = SupabaseClient(sessionStore)
  val realtimeClient: SupabaseRealtimeClient = SupabaseRealtimeClient(
    sessionStore = sessionStore,
    moshi = supabaseClient.moshi,
  )
  val firestoreConfigRepository: FirestoreConfigRepository =
    FirestoreConfigRepository(application.applicationContext)
  val authRepository: AuthRepository = AuthRepository(supabaseClient, sessionStore)
  val tournamentRepository: TournamentRepository = TournamentRepository(supabaseClient, authRepository)
  val leaderboardRepository: LeaderboardRepository = LeaderboardRepository(supabaseClient, authRepository)
  val walletRepository: WalletRepository = WalletRepository(supabaseClient, authRepository)
  val adminStatsRepository: AdminStatsRepository = AdminStatsRepository(
    client = supabaseClient,
    authRepository = authRepository,
    firestoreConfigRepository = firestoreConfigRepository,
  )
}

class SurviveTimeApp : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    com.example.notifications.SurviveTimeMessagingService.ensureNotificationChannel(this)
  }
}
