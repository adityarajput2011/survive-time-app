package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SessionStore
import com.example.data.model.Notice
import com.example.data.model.Profile
import com.example.data.model.Tournament
import com.example.data.remote.RealtimeConnectionState
import com.example.data.remote.RealtimeEvent
import com.example.data.remote.SupabaseClient
import com.example.data.remote.SupabaseRealtimeClient
import com.example.data.repository.AuthRepository
import com.example.data.repository.TournamentRepository
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.MatchesViewModel
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import com.example.data.model.isActiveLobby
import com.example.data.model.isUpcomingLobby
import com.example.ui.viewmodel.AdminStatsUiState

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SupabaseRealtimeSyncTest {

  private lateinit var sessionStore: SessionStore
  private lateinit var supabaseClient: SupabaseClient
  private lateinit var realtimeClient: SupabaseRealtimeClient
  private lateinit var serverSocket: ServerSocket
  private val responses = ConcurrentLinkedQueue<Pair<Int, String>>()
  private var serverRunning = true

  @Before
  fun setUp() {
    serverSocket = ServerSocket(0)
    val port = serverSocket.localPort
    thread(isDaemon = true) {
      while (serverRunning && !serverSocket.isClosed) {
        try {
          handleSocket(serverSocket.accept())
        } catch (_: Exception) {
          break
        }
      }
    }

    val context = ApplicationProvider.getApplicationContext<Context>()
    sessionStore = SessionStore(context)
    supabaseClient = SupabaseClient(
      sessionStore = sessionStore,
      baseUrl = "http://127.0.0.1:$port/",
    )
    realtimeClient = SupabaseRealtimeClient(
      sessionStore = sessionStore,
      moshi = supabaseClient.moshi,
      baseUrl = "https://noiggijdiprjgyxqepyo.supabase.co",
      apiKey = "test_key",
    )
  }

  @After
  fun tearDown() {
    realtimeClient.disconnect()
    serverRunning = false
    runCatching { serverSocket.close() }
  }

  private fun handleSocket(socket: Socket) {
    socket.use { client ->
      val reader = BufferedReader(InputStreamReader(client.getInputStream()))
      val requestLine = reader.readLine() ?: return
      val method = requestLine.split(" ").getOrElse(0) { "GET" }
      var contentLength = 0
      while (true) {
        val line = reader.readLine() ?: break
        if (line.isEmpty()) break
        val idx = line.indexOf(':')
        if (idx > 0 && line.substring(0, idx).trim().equals("content-length", ignoreCase = true)) {
          contentLength = line.substring(idx + 1).trim().toIntOrNull() ?: 0
        }
      }
      if (contentLength > 0) {
        val buf = CharArray(contentLength)
        var read = 0
        while (read < contentLength) {
          val n = reader.read(buf, read, contentLength - read)
          if (n == -1) break
          read += n
        }
      }
      val (status, respBody) = responses.poll() ?: (200 to "[]")
      val bytes = respBody.toByteArray(Charsets.UTF_8)
      val out = client.getOutputStream()
      val header = "HTTP/1.1 $status OK\r\n" +
        "Content-Type: application/json\r\n" +
        "Content-Range: 0-0/1\r\n" +
        "Content-Length: ${bytes.size}\r\n" +
        "Connection: close\r\n\r\n"
      out.write(header.toByteArray(Charsets.UTF_8))
      if (method != "HEAD") {
        out.write(bytes)
      }
      out.flush()
    }
  }

  @Test
  fun `buildWebSocketUrl converts https to wss with apikey and vsn`() {
    assertEquals(
      "wss://noiggijdiprjgyxqepyo.supabase.co/realtime/v1/websocket?apikey=test_key&vsn=1.0.0",
      realtimeClient.buildWebSocketUrl(),
    )
  }

  @Test
  fun `handleIncomingMessage parses tournament INSERT UPDATE DELETE notices and profiles`() = runTest {
    val tournamentEventDeferred = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
      realtimeClient.events.first { it is RealtimeEvent.TournamentChanged } as RealtimeEvent.TournamentChanged
    }
    realtimeClient.handleIncomingMessage(
      """
      {
        "topic": "realtime:public:tournaments",
        "event": "postgres_changes",
        "payload": {
          "data": {
            "schema": "public",
            "table": "tournaments",
            "type": "INSERT",
            "record": {
              "id": "t_101",
              "title": "Evening Survival",
              "mode": "Survival",
              "entry_fee": 20.0,
              "prize_pool": 500.0,
              "max_slots": 48,
              "status": "upcoming"
            }
          }
        }
      }
      """.trimIndent()
    )
    val tournamentEvent = tournamentEventDeferred.await()
    assertEquals("INSERT", tournamentEvent.eventType)
    assertEquals("t_101", tournamentEvent.newRecord?.id)
    assertEquals("Evening Survival", tournamentEvent.newRecord?.title)

    val noticeEventDeferred = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
      realtimeClient.events.first { it is RealtimeEvent.NoticeChanged } as RealtimeEvent.NoticeChanged
    }
    realtimeClient.handleIncomingMessage(
      """
      {
        "topic": "realtime:public:notices",
        "event": "postgres_changes",
        "payload": {
          "data": {
            "schema": "public",
            "table": "notices",
            "type": "INSERT",
            "record": {
              "id": "n_1",
              "title": "Free Match Live",
              "message": "Join room now!",
              "active": true
            }
          }
        }
      }
      """.trimIndent()
    )
    val noticeEvent = noticeEventDeferred.await()
    assertEquals("INSERT", noticeEvent.eventType)
    assertEquals("Free Match Live — Join room now!", noticeEvent.newRecord?.displayText())

    val profileEventDeferred = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
      realtimeClient.events.first { it is RealtimeEvent.ProfileChanged } as RealtimeEvent.ProfileChanged
    }
    realtimeClient.handleIncomingMessage(
      """
      {
        "topic": "realtime:public:profiles:u_9",
        "event": "postgres_changes",
        "payload": {
          "data": {
            "schema": "public",
            "table": "profiles",
            "type": "UPDATE",
            "record": {
              "id": "u_9",
              "in_game_name": "SyncedHero",
              "wallet_balance": 250.0,
              "avatar_url": "https://cdn.example/a.png"
            }
          }
        }
      }
      """.trimIndent()
    )
    val profileEvent = profileEventDeferred.await()
    assertEquals("UPDATE", profileEvent.eventType)
    assertEquals("u_9", profileEvent.newRecord?.id)
    assertEquals(250.0, profileEvent.newRecord?.wallet_balance ?: 0.0, 0.001)
  }

  @Test
  fun `disconnect resets Realtime connection state cleanly`() {
    realtimeClient.disconnect()
    assertEquals(RealtimeConnectionState.DISCONNECTED, realtimeClient.connectionState.value)
  }

  @Test
  fun `MatchesViewModel applies realtime tournament and notice changes without clearing existing UI`() = runTest {
    val authRepo = AuthRepository(supabaseClient, sessionStore)
    val tournamentRepo = TournamentRepository(supabaseClient, authRepo)
    val vm = MatchesViewModel(tournamentRepo)

    // Queue responses for silent reconciliation requests triggered after realtime events
    repeat(6) { responses.add(200 to "[]") }

    val t1 = Tournament(id = "t1", title = "Match One", mode = "Survival", entry_fee = 10.0, prize_pool = 100.0, max_slots = 48)
    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("INSERT", t1, "t1"))
    assertEquals(1, vm.uiState.value.tournaments.size)
    assertFalse(vm.uiState.value.isLoading)

    val t1Updated = t1.copy(status = "upcoming", title = "Match One Updated")
    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("UPDATE", t1Updated, "t1"))
    assertEquals("upcoming", vm.uiState.value.tournaments.firstOrNull()?.status)
    assertEquals("Match One Updated", vm.uiState.value.tournaments.firstOrNull()?.title)

    val t1Live = t1.copy(status = "live", title = "Match One Live")
    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("UPDATE", t1Live, "t1"))
    assertTrue(vm.uiState.value.tournaments.isEmpty())

    val notice = Notice(id = "n1", title = "Mega Bonus", message = "Free room added", active = true)
    vm.applyRealtimeEvent(RealtimeEvent.NoticeChanged("INSERT", notice, "n1"))
    assertEquals(1, vm.uiState.value.notices.size)
    assertTrue(vm.uiState.value.notices.first().displayText()?.contains("Mega Bonus") == true)

    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("DELETE", null, "t1"))
    assertTrue(vm.uiState.value.tournaments.isEmpty())
  }

  @Test
  fun `AuthViewModel applyRealtimeProfile updates only matching signed-in userId`() = runTest {
    sessionStore.saveSession(
      accessToken = "tok_sync",
      refreshToken = "ref_sync",
      expiresAtEpochSec = 9999999999L,
      userId = "user_me",
      userEmail = "me@gmail.com",
    )
    responses.add(
      200 to """[{"id":"user_me","email":"me@gmail.com","in_game_name":"OldIGN","wallet_balance":10.0}]"""
    )
    val authRepo = AuthRepository(supabaseClient, sessionStore)
    val vm = AuthViewModel(authRepo)

    // Wait briefly for initial session load
    vm.applyRealtimeProfile(Profile(id = "other_user", in_game_name = "Intruder", wallet_balance = 9999.0))
    assertTrue(vm.uiState.value.profile?.in_game_name != "Intruder")
  }

  @Test
  fun `admin monitoring emits AdminDataChanged for other users without emitting ProfileChanged or WalletChanged`() = runTest {
    val activeField = SupabaseRealtimeClient::class.java.getDeclaredField("activeUserId")
    activeField.isAccessible = true
    activeField.set(realtimeClient, "admin_me")

    realtimeClient.setAdminMonitoring(true)

    val emitted = mutableListOf<RealtimeEvent>()
    val collectJob = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
      realtimeClient.events.collect { emitted.add(it) }
    }

    realtimeClient.handleIncomingMessage(
      """
      {
        "topic": "realtime:public:wallet_requests",
        "event": "postgres_changes",
        "payload": {
          "data": {
            "schema": "public",
            "table": "wallet_requests",
            "type": "INSERT",
            "record": {
              "id": "wr_other",
              "user_id": "other_player",
              "type": "withdrawal",
              "amount": 50.0,
              "status": "pending"
            }
          }
        }
      }
      """.trimIndent()
    )
    realtimeClient.handleIncomingMessage(
      """
      {
        "topic": "realtime:public:profiles",
        "event": "postgres_changes",
        "payload": {
          "data": {
            "schema": "public",
            "table": "profiles",
            "type": "UPDATE",
            "record": {
              "id": "other_player",
              "wallet_balance": 100.0
            }
          }
        }
      }
      """.trimIndent()
    )

    testScheduler.runCurrent()
    collectJob.cancel()

    assertTrue("Expected AdminDataChanged for wallet_requests, got: $emitted", emitted.any { it is RealtimeEvent.AdminDataChanged && it.table == "wallet_requests" })
    assertTrue("Expected AdminDataChanged for profiles, got: $emitted", emitted.any { it is RealtimeEvent.AdminDataChanged && it.table == "profiles" })
    assertFalse("Did not expect WalletChanged, got: $emitted", emitted.any { it is RealtimeEvent.WalletChanged })
    assertFalse("Did not expect ProfileChanged, got: $emitted", emitted.any { it is RealtimeEvent.ProfileChanged })
  }

  @Test
  fun `active lobby helpers and viewmodel counters exclude archived completed cancelled and draft matches`() = runTest {
    val upcoming = Tournament(id = "t_up", title = "Open", mode = "Lone Wolf", entry_fee = 10.0, status = "upcoming")
    val liveFree = Tournament(id = "t_live", title = "Free Live", mode = "Survival", entry_fee = 0.0, status = "LIVE")
    val completed = Tournament(id = "t_comp", title = "Done", mode = "Survival", entry_fee = 10.0, status = "completed")
    val archived = Tournament(id = "t_arch", title = "Old", mode = "Survival", entry_fee = 0.0, status = " archived ")
    val cancelled = Tournament(id = "t_can", title = "Can", mode = "Per Kill", entry_fee = 10.0, status = "Cancelled")
    val draft = Tournament(id = "t_draft", title = "Draft", mode = "Clash Squad", entry_fee = 10.0, status = "draft")
    val ended = Tournament(id = "t_end", title = "End", mode = "Survival", entry_fee = 10.0, status = "ended")

    assertTrue(upcoming.isActiveLobby())
    assertTrue(liveFree.isActiveLobby())
    assertTrue(upcoming.isUpcomingLobby())
    assertFalse(liveFree.isUpcomingLobby())
    assertFalse(completed.isActiveLobby())
    assertFalse(archived.isActiveLobby())
    assertFalse(cancelled.isActiveLobby())
    assertFalse(draft.isActiveLobby())
    assertFalse(ended.isActiveLobby())

    val adminStateWithInactiveOnly = AdminStatsUiState(
      tournaments = listOf(completed, archived, cancelled, draft, ended)
    )
    assertEquals(0, adminStateWithInactiveOnly.activeLobbiesCount)
    assertEquals(0, adminStateWithInactiveOnly.totalMatchesCount)
    assertEquals(0, adminStateWithInactiveOnly.upcomingMatchesCount)
    assertEquals(2, adminStateWithInactiveOnly.completedMatchesCount)

    val adminStateMixed = AdminStatsUiState(
      tournaments = listOf(upcoming, liveFree, completed, archived, cancelled, draft)
    )
    assertEquals(2, adminStateMixed.activeLobbiesCount)
    assertEquals(1, adminStateMixed.upcomingMatchesCount)
    assertEquals(1, adminStateMixed.liveMatchesCount)

    val authRepo = AuthRepository(supabaseClient, sessionStore)
    val tournamentRepo = TournamentRepository(supabaseClient, authRepo)
    val vm = MatchesViewModel(tournamentRepo)
    repeat(8) { responses.add(200 to "[]") }

    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("INSERT", upcoming, "t_up"))
    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("INSERT", liveFree, "t_live"))
    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("INSERT", completed, "t_comp"))
    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("INSERT", archived, "t_arch"))
    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("INSERT", cancelled, "t_can"))
    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("INSERT", draft, "t_draft"))

    assertEquals(1, vm.uiState.value.activeLobbyCount)
    assertEquals(0, vm.uiState.value.activeFreeLobbyCount)
    assertEquals(mapOf("Lone Wolf" to 1), vm.uiState.value.modeLobbyCounts)

    // Completing and archiving remaining active matches must bring counters strictly to 0
    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("UPDATE", upcoming.copy(status = "completed"), "t_up"))
    vm.applyRealtimeEvent(RealtimeEvent.TournamentChanged("UPDATE", liveFree.copy(status = "archived"), "t_live"))

    assertEquals(0, vm.uiState.value.activeLobbyCount)
    assertEquals(0, vm.uiState.value.activeFreeLobbyCount)
    assertTrue(vm.uiState.value.modeLobbyCounts.isEmpty())
    assertTrue(vm.uiState.value.tournaments.isEmpty())
  }
}
