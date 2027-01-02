package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SessionStore
import com.example.data.model.Tournament
import com.example.data.remote.SupabaseClient
import com.example.data.repository.AuthRepository
import com.example.data.repository.TournamentRepository
import com.example.ui.viewmodel.MatchesViewModel
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MyMatchesSyncRegressionTest {

  private val userId = "aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee"
  private val tournamentId = "11111111-2222-4333-8444-555555555555"
  private val entryId = "99999999-8888-4777-8666-555555555555"

  private lateinit var serverSocket: ServerSocket
  private lateinit var sessionStore: SessionStore
  private lateinit var supabaseClient: SupabaseClient
  private lateinit var repository: TournamentRepository
  private val requestsLog = CopyOnWriteArrayList<String>()
  @Volatile
  private var serverRunning = true
  @Volatile
  private var handler: (String) -> Pair<Int, String> = { 200 to "[]" }

  @Before
  fun setUp() {
    Dispatchers.setMain(StandardTestDispatcher())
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
    val authRepository = AuthRepository(supabaseClient, sessionStore)
    repository = TournamentRepository(supabaseClient, authRepository)
  }

  @After
  fun tearDown() {
    serverRunning = false
    runCatching { serverSocket.close() }
    Dispatchers.resetMain()
  }

  private fun handleSocket(socket: Socket) {
    socket.use { client ->
      val reader = BufferedReader(InputStreamReader(client.getInputStream()))
      val requestLine = reader.readLine() ?: return
      requestsLog.add(requestLine)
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
      val (status, respBody) = handler(requestLine)
      val bytes = respBody.toByteArray(Charsets.UTF_8)
      val out = client.getOutputStream()
      val header = "HTTP/1.1 $status OK\r\n" +
        "Content-Type: application/json\r\n" +
        "Content-Range: 0-0/1\r\n" +
        "Content-Length: ${bytes.size}\r\n" +
        "Connection: close\r\n\r\n"
      out.write(header.toByteArray(Charsets.UTF_8))
      if (!requestLine.startsWith("HEAD ")) {
        out.write(bytes)
      }
      out.flush()
    }
  }

  private fun sampleEntryJson(): String = """
    [{
      "id": "$entryId",
      "tournament_id": "$tournamentId",
      "user_id": "$userId",
      "slot_number": 1,
      "created_at": "2027-01-01T12:00:00Z"
    }]
  """.trimIndent()

  private fun sampleTournamentJson(): String = """
    [{
      "id": "$tournamentId",
      "title": "Lone Wolf 1v1",
      "mode": "Lone Wolf",
      "entry_fee": 10.0,
      "prize_pool": 18.0,
      "max_slots": 2,
      "status": "upcoming",
      "starts_at": "2027-01-02T15:00:00Z"
    }]
  """.trimIndent()

  private suspend fun drain(vm: MatchesViewModel) {
    // Allow StandardTestDispatcher + background IO HTTP calls to complete cleanly.
    repeat(30) {
      delay(20)
      (Dispatchers.Main as? kotlinx.coroutines.CoroutineDispatcher)?.let { }
    }
    vm.uiState.value // touch
  }

  @Test
  fun refreshMyMatchesDoesNotWipeStateWhenAuthIsNotReadyOrReadsFail() = kotlinx.coroutines.runBlocking {
    Dispatchers.setMain(Dispatchers.Unconfined)
    try {
      handler = { req ->
        when {
          req.contains("/rest/v1/tournament_participants") -> 200 to sampleEntryJson()
          req.contains("/rest/v1/tournaments") -> 200 to sampleTournamentJson()
          else -> 200 to "[]"
        }
      }

      val vm = MatchesViewModel(repository, sessionStore)
      vm.loadInitial(userId = userId, profileId = null)
      val deadline1 = System.currentTimeMillis() + 3000L
      while (vm.uiState.value.userEntriesByTournamentId.isEmpty() && System.currentTimeMillis() < deadline1) {
        delay(25)
      }
      assertEquals(1, vm.uiState.value.userEntriesByTournamentId.size)
      assertTrue(tournamentId in vm.uiState.value.joinedTournamentIds)

      // 1) Profile ID hydrating from null -> same userId must NOT wipe joined entries
      vm.loadInitial(userId = userId, profileId = userId)
      assertEquals(1, vm.uiState.value.userEntriesByTournamentId.size)

      // 2) Read failure on tournament_participants & RPC must preserve joined state and surface error
      handler = { req ->
        when {
          req.contains("/rest/v1/tournament_participants") -> 500 to """{"code":"42501","message":"permission denied for table tournament_participants"}"""
          req.contains("/rest/v1/rpc/get_tournament_participants") -> 404 to """{"code":"PGRST202","message":"Could not find the function public.get_tournament_participants"}"""
          req.contains("/rest/v1/tournaments") -> 200 to sampleTournamentJson()
          else -> 200 to "[]"
        }
      }
      vm.refreshMyMatches(silent = true)
      val deadline2 = System.currentTimeMillis() + 3000L
      while (vm.uiState.value.myMatchesError == null && System.currentTimeMillis() < deadline2) {
        delay(25)
      }
      assertEquals(1, vm.uiState.value.userEntriesByTournamentId.size)
      assertNotNull(vm.uiState.value.myMatchesError)

      // 3) Auth not ready (new VM with null userId) does not crash or error; empty refresh keeps state
      val vmUninitialized = MatchesViewModel(repository, sessionStore)
      vmUninitialized.refreshMyMatches(silent = true)
      assertTrue(vmUninitialized.uiState.value.userEntriesByTournamentId.isEmpty())
      assertNull(vmUninitialized.uiState.value.myMatchesError)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun p0001AlreadyJoinedWithEmptyParticipantsDoesNotFabricateConfirmedSlot() = kotlinx.coroutines.runBlocking {
    Dispatchers.setMain(Dispatchers.Unconfined)
    try {
      handler = { req ->
        when {
          req.contains("/rest/v1/rpc/join_tournament_atomic") ->
            400 to """{"code":"P0001","message":"Already joined this tournament"}"""
          req.contains("/rest/v1/tournament_participants") -> 200 to "[]"
          req.contains("/rest/v1/rpc/get_tournament_participants") -> 200 to "[]"
          req.contains("/rest/v1/tournaments") -> 200 to sampleTournamentJson()
          else -> 200 to "[]"
        }
      }

      val tournament = Tournament(
        id = tournamentId,
        title = "Lone Wolf 1v1",
        mode = "Lone Wolf",
        entry_fee = 10.0,
        prize_pool = 18.0,
        max_slots = 2,
        status = "upcoming",
      )
      val vm = MatchesViewModel(repository, sessionStore)
      vm.loadInitial(userId = userId, profileId = userId)
      delay(150)

      vm.openConfirmJoinSheet(tournament)
      vm.joinTournamentFromConfirmSheet(walletBalance = 100.0)

      val deadline = System.currentTimeMillis() + 3000L
      while ((vm.uiState.value.isJoining || vm.uiState.value.joinSheetError == null) &&
        System.currentTimeMillis() < deadline
      ) {
        delay(25)
      }

      val state = vm.uiState.value
      assertFalse(state.isJoining)
      assertTrue("Must NOT fabricate a joined entry when DB returns []", state.userEntriesByTournamentId.isEmpty())
      assertTrue("Must NOT show fake joined banner", state.actionMessage == null || !state.actionMessage.contains("confirmed", ignoreCase = true))
      assertNotNull("Must surface verification error in join sheet", state.joinSheetError)
      assertTrue(state.joinSheetError.orEmpty().contains("P0001"))
      assertTrue(state.joinSheetError.orEmpty().contains("tournament_id=$tournamentId"))
      assertTrue(state.joinSheetError.orEmpty().contains("auth.uid()=$userId"))
      assertTrue(state.joinSheetError.orEmpty().contains("rpc=join_tournament_atomic"))
      assertTrue(state.joinSheetError.orEmpty().contains("args={p_tournament_id=$tournamentId"))
      assertTrue(state.joinSheetError.orEmpty().contains("Already joined this tournament"))
      assertNotNull("Confirm sheet must stay open on unverified P0001", state.confirmingJoinTournament)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun p0001NormalizesUuidsAndAcceptsNullSlotNumberUsingIndexFallback() = kotlinx.coroutines.runBlocking {
    Dispatchers.setMain(Dispatchers.Unconfined)
    try {
      val otherUserId = "22222222-3333-4444-8555-666666666666"
      val upperTid = "  ${tournamentId.uppercase()}  "
      val upperUid = "  ${userId.uppercase()}  "
      val mixedParticipantsJson = """
        [
          {
            "id": "entry-other",
            "tournament_id": "$upperTid",
            "user_id": "$otherUserId",
            "slot_number": 1,
            "created_at": "2027-01-01T11:00:00Z"
          },
          {
            "id": "$entryId",
            "tournament_id": "$upperTid",
            "user_id": "$upperUid",
            "slot_number": null,
            "created_at": "2027-01-01T12:00:00Z"
          }
        ]
      """.trimIndent()
      // Initial load returns empty so the user can open the confirm sheet (stale client state).
      handler = { req ->
        when {
          req.contains("/rest/v1/tournaments") -> 200 to sampleTournamentJson()
          else -> 200 to "[]"
        }
      }

      val tournament = Tournament(
        id = tournamentId.uppercase(),
        title = "Lone Wolf 1v1",
        mode = "Lone Wolf",
        entry_fee = 10.0,
        prize_pool = 18.0,
        max_slots = 2,
        status = "upcoming",
      )
      val vm = MatchesViewModel(repository, sessionStore)
      vm.loadInitial(userId = userId.uppercase(), profileId = userId.uppercase())
      delay(150)

      vm.openConfirmJoinSheet(tournament)

      // Now server reports P0001 and returns uppercase/padded UUIDs with slot_number = null.
      requestsLog.clear()
      handler = { req ->
        when {
          req.contains("/rest/v1/rpc/join_tournament_atomic") ->
            400 to """{"code":"P0001","message":"Already joined this tournament"}"""
          req.contains("/rest/v1/tournament_participants") -> 200 to mixedParticipantsJson
          req.contains("/rest/v1/rpc/get_tournament_participants") -> 200 to mixedParticipantsJson
          req.contains("/rest/v1/tournaments") -> 200 to sampleTournamentJson()
          else -> 200 to "[]"
        }
      }

      vm.joinTournamentFromConfirmSheet(walletBalance = 100.0)

      val deadline = System.currentTimeMillis() + 3000L
      while ((vm.uiState.value.isJoining || vm.uiState.value.confirmingJoinTournament != null) &&
        System.currentTimeMillis() < deadline
      ) {
        delay(25)
      }

      val state = vm.uiState.value
      assertFalse(state.isJoining)
      assertNull("Confirm modal must close once user row is verified", state.confirmingJoinTournament)
      assertNull(state.joinSheetError)
      assertTrue("Normalized tournament_id must be marked joined", tournamentId in state.userEntriesByTournamentId)
      assertTrue("Normalized tournament_id must be in My Matches", tournamentId in state.joinedTournamentsById)
      assertEquals(2L, TournamentRepository.findSlotCount(state.slotCountsByTournamentId, tournamentId))
      assertEquals("Already joined — Slot #2 confirmed.", state.actionMessage)
      assertTrue(
        "P0001 recovery must re-fetch tournament by ID",
        requestsLog.any { it.contains("/rest/v1/tournaments") && it.contains(tournamentId) }
      )
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun joinHttp200WithSyntheticRpcIdAndEmptyParticipantsSurfacesRawRpcBody() = kotlinx.coroutines.runBlocking {
    Dispatchers.setMain(Dispatchers.Unconfined)
    try {
      handler = { req ->
        when {
          req.contains("/rest/v1/tournaments") -> 200 to sampleTournamentJson()
          else -> 200 to "[]"
        }
      }

      val tournament = Tournament(
        id = tournamentId,
        title = "Lone Wolf 1v1",
        mode = "Lone Wolf",
        entry_fee = 10.0,
        prize_pool = 18.0,
        max_slots = 2,
        status = "upcoming",
      )
      val vm = MatchesViewModel(repository, sessionStore)
      vm.loadInitial(userId = userId, profileId = userId)
      delay(150)

      vm.openConfirmJoinSheet(tournament)

      // Live RPC returns 200 OK with no `id` field (causing synthetic `rpc_<tid>_<uid>`)
      // while public.tournament_participants and get_tournament_participants remain empty.
      val rawPayload = """{"success": true, "slot_number": 1}"""
      handler = { req ->
        when {
          req.contains("/rest/v1/rpc/join_tournament_atomic") -> 200 to rawPayload
          req.contains("/rest/v1/tournament_participants") -> 200 to "[]"
          req.contains("/rest/v1/rpc/get_tournament_participants") -> 200 to "[]"
          req.contains("/rest/v1/tournaments") -> 200 to sampleTournamentJson()
          else -> 200 to "[]"
        }
      }

      vm.joinTournamentFromConfirmSheet(walletBalance = 100.0)

      val deadline = System.currentTimeMillis() + 3000L
      while ((vm.uiState.value.isJoining || vm.uiState.value.joinSheetError == null) &&
        System.currentTimeMillis() < deadline
      ) {
        delay(25)
      }

      val state = vm.uiState.value
      val err = state.joinSheetError.orEmpty()
      assertFalse(state.isJoining)
      assertTrue("Must NOT fabricate a joined entry when DB returns []", state.userEntriesByTournamentId.isEmpty())
      assertNotNull("Confirm sheet must stay open on unverified 200 OK", state.confirmingJoinTournament)
      assertNotNull("Must surface verification error in join sheet", state.joinSheetError)
      assertTrue("Error must include synthetic rpc_entry_id: $err", err.contains("rpc_entry_id=rpc_${tournamentId}_${userId}"))
      assertTrue("Error must include rpc_raw prefix: $err", err.contains("rpc_raw="))
      assertTrue("Error must include raw RPC body: $err", err.contains("\"success\": true"))
      assertTrue("Error must include normalized tournament_id: $err", err.contains("tournament_id=$tournamentId"))
      assertTrue("Error must include normalized auth.uid(): $err", err.contains("auth.uid()=$userId"))
      assertTrue("Error must include participants_fetched=0: $err", err.contains("participants_fetched=0"))
    } finally {
      Dispatchers.resetMain()
    }
  }
}
