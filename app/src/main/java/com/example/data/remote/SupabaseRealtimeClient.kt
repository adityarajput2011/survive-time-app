package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.SessionStore
import com.example.data.model.Notice
import com.example.data.model.Profile
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.squareup.moshi.Moshi
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

enum class RealtimeConnectionState {
  DISCONNECTED,
  CONNECTING,
  CONNECTED,
  RECONNECTING,
}

sealed class RealtimeEvent {
  data class TournamentChanged(
    val eventType: String,
    val newRecord: Tournament?,
    val oldId: String?,
  ) : RealtimeEvent()

  data class NoticeChanged(
    val eventType: String,
    val newRecord: Notice?,
    val oldId: String?,
  ) : RealtimeEvent()

  data class ProfileChanged(
    val eventType: String,
    val newRecord: Profile?,
  ) : RealtimeEvent()

  data class ParticipantChanged(
    val eventType: String,
    val tournamentId: String?,
    val entry: TournamentEntry?,
  ) : RealtimeEvent()

  data class WalletChanged(
    val table: String,
    val eventType: String,
    val userId: String?,
  ) : RealtimeEvent()

  data class AdminDataChanged(
    val table: String,
    val eventType: String,
  ) : RealtimeEvent()

  data object Reconnected : RealtimeEvent()
}

/**
 * Lightweight Supabase Realtime (Phoenix v2) WebSocket client built on OkHttp.
 *
 * Subscribes to Postgres changes for:
 * - `public.tournaments` (INSERT / UPDATE / DELETE)
 * - `public.notices` (INSERT / UPDATE / DELETE)
 * - `public.profiles` filtered by `id=eq.<currentUserId>`
 *
 * Handles heartbeats, exponential-backoff reconnects, token updates,
 * and full channel cleanup on unmount or account switch.
 */
class SupabaseRealtimeClient(
  private val sessionStore: SessionStore,
  private val moshi: Moshi,
  private val baseUrl: String = BuildConfig.SUPABASE_URL,
  private val apiKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
  private val heartbeatIntervalMs: Long = 25_000L,
  private val baseReconnectDelayMs: Long = 1_500L,
  private val maxReconnectDelayMs: Long = 30_000L,
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
  private val wsClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(0, TimeUnit.MILLISECONDS) // Required for persistent WebSockets
    .pingInterval(30, TimeUnit.SECONDS)
    .build()

  private val mapAdapter = moshi.adapter<Map<String, Any?>>(
    com.squareup.moshi.Types.newParameterizedType(
      Map::class.java,
      String::class.java,
      Any::class.java,
    )
  )
  private val tournamentAdapter = moshi.adapter(Tournament::class.java)
  private val tournamentEntryAdapter = moshi.adapter(TournamentEntry::class.java)
  private val noticeAdapter = moshi.adapter(Notice::class.java)
  private val profileAdapter = moshi.adapter(Profile::class.java)

  private val _events = MutableSharedFlow<RealtimeEvent>(extraBufferCapacity = 64)
  val events: SharedFlow<RealtimeEvent> = _events.asSharedFlow()

  private val _connectionState = MutableStateFlow(RealtimeConnectionState.DISCONNECTED)
  val connectionState: StateFlow<RealtimeConnectionState> = _connectionState.asStateFlow()

  private val refCounter = AtomicInteger(1)
  private val lock = Any()

  private var activeWebSocket: WebSocket? = null
  private var activeUserId: String? = null
  private var activeToken: String? = null
  private var adminMonitoringEnabled: Boolean = false
  private var manuallyStopped: Boolean = true
  private var hasConnectedOnce: Boolean = false
  private var reconnectAttempt: Int = 0

  private var heartbeatJob: Job? = null
  private var reconnectJob: Job? = null

  private val joinedTopics = mutableSetOf<String>()

  internal fun buildWebSocketUrl(): String {
    val clean = baseUrl.trim().trimEnd('/')
    val wsBase = when {
      clean.startsWith("https://") -> "wss://" + clean.removePrefix("https://")
      clean.startsWith("http://") -> "ws://" + clean.removePrefix("http://")
      clean.startsWith("wss://") || clean.startsWith("ws://") -> clean
      else -> "wss://$clean"
    }
    return "$wsBase/realtime/v1/websocket?apikey=$apiKey&vsn=1.0.0"
  }

  /**
   * Starts (or switches) Realtime subscriptions for [userId].
   * If already connected for the same [userId], updates the access token if it changed.
   */
  fun connectForUser(userId: String) {
    if (userId.isBlank()) {
      disconnect()
      return
    }
    scope.launch {
      val token = sessionStore.getCurrentSession().accessToken
      synchronized(lock) {
        if (!manuallyStopped && activeUserId == userId && activeWebSocket != null) {
          if (!token.isNullOrBlank() && token != activeToken) {
            activeToken = token
            pushAccessTokenLocked(token)
          }
          return@launch
        }
        val switchedAccount = activeUserId != null && activeUserId != userId
        if (switchedAccount) {
          hasConnectedOnce = false
        }
        teardownSocketLocked(sendLeave = true)
        activeUserId = userId
        activeToken = token
        manuallyStopped = false
        reconnectAttempt = 0
        openSocketLocked()
      }
    }
  }

  /**
   * Updates the JWT sent on all joined channels (e.g. after a silent token refresh).
   */
  fun updateAccessToken(token: String?) {
    if (token.isNullOrBlank()) return
    synchronized(lock) {
      if (token == activeToken) return
      activeToken = token
      if (activeWebSocket != null && joinedTopics.isNotEmpty()) {
        pushAccessTokenLocked(token)
      }
    }
  }

  /**
   * Enables or disables unfiltered admin realtime channels for profiles, wallet_requests,
   * and wallet_transactions. Supabase RLS enforces that only authorized admin receives other users' rows.
   */
  fun setAdminMonitoring(enabled: Boolean) {
    synchronized(lock) {
      if (adminMonitoringEnabled == enabled) return
      adminMonitoringEnabled = enabled
      val ws = activeWebSocket ?: return
      if (manuallyStopped) return
      if (enabled) {
        subscribeAdminChannelsLocked(ws, activeToken)
      } else {
        listOf(
          "realtime:admin:profiles",
          "realtime:admin:wallet_requests",
          "realtime:admin:wallet_transactions",
        ).forEach { topic ->
          if (joinedTopics.remove(topic)) {
            val leaveMsg = buildEnvelope(topic = topic, event = "phx_leave", payload = emptyMap())
            runCatching { ws.send(leaveMsg) }
          }
        }
      }
    }
  }

  /**
   * Gracefully leaves all channels, cancels heartbeat/reconnect loops, and closes the socket.
   */
  fun disconnect() {
    synchronized(lock) {
      manuallyStopped = true
      adminMonitoringEnabled = false
      activeUserId = null
      activeToken = null
      hasConnectedOnce = false
      reconnectAttempt = 0
      teardownSocketLocked(sendLeave = true)
      _connectionState.value = RealtimeConnectionState.DISCONNECTED
    }
  }

  private fun teardownSocketLocked(sendLeave: Boolean) {
    heartbeatJob?.cancel()
    heartbeatJob = null
    reconnectJob?.cancel()
    reconnectJob = null

    val ws = activeWebSocket
    activeWebSocket = null

    if (ws != null) {
      if (sendLeave) {
        joinedTopics.toList().forEach { topic ->
          val leaveMsg = buildEnvelope(topic = topic, event = "phx_leave", payload = emptyMap())
          runCatching { ws.send(leaveMsg) }
        }
      }
      runCatching { ws.close(1000, "Client closing") }
    }
    joinedTopics.clear()
  }

  private fun openSocketLocked() {
    val userId = activeUserId ?: return
    val token = activeToken
    val isReconnect = hasConnectedOnce
    _connectionState.value = if (isReconnect) {
      RealtimeConnectionState.RECONNECTING
    } else {
      RealtimeConnectionState.CONNECTING
    }

    val request = Request.Builder()
      .url(buildWebSocketUrl())
      .build()

    lateinit var socketRef: WebSocket
    val listener = object : WebSocketListener() {
      override fun onOpen(webSocket: WebSocket, response: Response) {
        val emitReconnected: Boolean
        synchronized(lock) {
          if (manuallyStopped || activeWebSocket !== webSocket) {
            runCatching { webSocket.close(1000, "Stale socket") }
            return
          }
          emitReconnected = hasConnectedOnce
          hasConnectedOnce = true
          reconnectAttempt = 0
          _connectionState.value = RealtimeConnectionState.CONNECTED
          subscribeAllChannelsLocked(webSocket, userId, activeToken ?: token)
          startHeartbeatLocked(webSocket)
        }
        if (emitReconnected) {
          _events.tryEmit(RealtimeEvent.Reconnected)
        }
      }

      override fun onMessage(webSocket: WebSocket, text: String) {
        handleIncomingMessage(text)
      }

      override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        runCatching { webSocket.close(code, reason) }
      }

      override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
        handleSocketDropped(webSocket)
      }

      override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        handleSocketDropped(webSocket)
      }
    }

    socketRef = wsClient.newWebSocket(request, listener)
    activeWebSocket = socketRef
  }

  private fun subscribeAllChannelsLocked(
    webSocket: WebSocket,
    userId: String,
    token: String?,
  ) {
    joinedTopics.clear()

    val tournamentsTopic = "realtime:public:tournaments"
    sendJoinLocked(
      webSocket = webSocket,
      topic = tournamentsTopic,
      table = "tournaments",
      filter = null,
      token = token,
    )

    val noticesTopic = "realtime:public:notices"
    sendJoinLocked(
      webSocket = webSocket,
      topic = noticesTopic,
      table = "notices",
      filter = null,
      token = token,
    )

    val profileTopic = "realtime:public:profiles:$userId"
    sendJoinLocked(
      webSocket = webSocket,
      topic = profileTopic,
      table = "profiles",
      filter = "id=eq.$userId",
      token = token,
    )

    val participantsTopic = "realtime:public:tournament_participants"
    sendJoinLocked(
      webSocket = webSocket,
      topic = participantsTopic,
      table = "tournament_participants",
      filter = null,
      token = token,
    )

    val walletTxTopic = "realtime:public:wallet_transactions:$userId"
    sendJoinLocked(
      webSocket = webSocket,
      topic = walletTxTopic,
      table = "wallet_transactions",
      filter = "user_id=eq.$userId",
      token = token,
    )

    val walletReqTopic = "realtime:public:wallet_requests:$userId"
    sendJoinLocked(
      webSocket = webSocket,
      topic = walletReqTopic,
      table = "wallet_requests",
      filter = "user_id=eq.$userId",
      token = token,
    )

    if (adminMonitoringEnabled) {
      subscribeAdminChannelsLocked(webSocket, token)
    }
  }

  private fun subscribeAdminChannelsLocked(
    webSocket: WebSocket,
    token: String?,
  ) {
    val adminTopics = listOf(
      "realtime:admin:profiles" to "profiles",
      "realtime:admin:wallet_requests" to "wallet_requests",
      "realtime:admin:wallet_transactions" to "wallet_transactions",
    )
    for ((topic, table) in adminTopics) {
      if (topic !in joinedTopics) {
        sendJoinLocked(
          webSocket = webSocket,
          topic = topic,
          table = table,
          filter = null,
          token = token,
        )
      }
    }
  }

  private fun sendJoinLocked(
    webSocket: WebSocket,
    topic: String,
    table: String,
    filter: String?,
    token: String?,
  ) {
    val pgChange = linkedMapOf<String, Any?>(
      "event" to "*",
      "schema" to "public",
      "table" to table,
    )
    if (!filter.isNullOrBlank()) {
      pgChange["filter"] = filter
    }
    val payload = linkedMapOf<String, Any?>(
      "config" to linkedMapOf<String, Any?>(
        "broadcast" to linkedMapOf("self" to false),
        "presence" to linkedMapOf("key" to ""),
        "postgres_changes" to listOf(pgChange),
      ),
    )
    if (!token.isNullOrBlank()) {
      payload["access_token"] = token
    }
    val envelope = buildEnvelope(topic = topic, event = "phx_join", payload = payload)
    if (runCatching { webSocket.send(envelope) }.getOrDefault(false)) {
      joinedTopics.add(topic)
    }
  }

  private fun pushAccessTokenLocked(token: String) {
    val ws = activeWebSocket ?: return
    joinedTopics.toList().forEach { topic ->
      val envelope = buildEnvelope(
        topic = topic,
        event = "access_token",
        payload = mapOf("access_token" to token),
      )
      runCatching { ws.send(envelope) }
    }
  }

  private fun startHeartbeatLocked(webSocket: WebSocket) {
    heartbeatJob?.cancel()
    heartbeatJob = scope.launch {
      while (isActive) {
        delay(heartbeatIntervalMs)
        val current = synchronized(lock) { activeWebSocket }
        if (current !== webSocket || manuallyStopped) break
        val msg = buildEnvelope(topic = "phoenix", event = "heartbeat", payload = emptyMap())
        val sent = runCatching { webSocket.send(msg) }.getOrDefault(false)
        if (!sent) {
          handleSocketDropped(webSocket)
          break
        }
      }
    }
  }

  private fun handleSocketDropped(webSocket: WebSocket) {
    val delayMs: Long
    synchronized(lock) {
      if (activeWebSocket !== webSocket) return
      activeWebSocket = null
      heartbeatJob?.cancel()
      heartbeatJob = null
      joinedTopics.clear()

      if (manuallyStopped || activeUserId.isNullOrBlank()) {
        _connectionState.value = RealtimeConnectionState.DISCONNECTED
        return
      }
      _connectionState.value = RealtimeConnectionState.RECONNECTING
      val exp = reconnectAttempt.coerceAtMost(5)
      reconnectAttempt += 1
      delayMs = (baseReconnectDelayMs * (1L shl exp)).coerceAtMost(maxReconnectDelayMs)
    }

    reconnectJob?.cancel()
    reconnectJob = scope.launch {
      delay(delayMs)
      val latestToken = runCatching { sessionStore.getCurrentSession().accessToken }.getOrNull()
      synchronized(lock) {
        if (manuallyStopped || activeUserId.isNullOrBlank() || activeWebSocket != null) return@launch
        if (!latestToken.isNullOrBlank()) {
          activeToken = latestToken
        }
        openSocketLocked()
      }
    }
  }

  private fun buildEnvelope(
    topic: String,
    event: String,
    payload: Map<String, Any?>,
  ): String {
    val msg = linkedMapOf<String, Any?>(
      "topic" to topic,
      "event" to event,
      "payload" to payload,
      "ref" to refCounter.getAndIncrement().toString(),
    )
    return mapAdapter.toJson(msg)
  }

  @Suppress("UNCHECKED_CAST")
  internal fun handleIncomingMessage(rawJson: String) {
    val parsed = runCatching { mapAdapter.fromJson(rawJson) }.getOrNull() ?: return
    val event = parsed["event"] as? String ?: return
    if (event != "postgres_changes") return

    val payload = parsed["payload"] as? Map<String, Any?> ?: return
    val data = payload["data"] as? Map<String, Any?> ?: payload
    val table = (data["table"] as? String)?.lowercase() ?: return
    val changeType = (data["type"] as? String)?.uppercase() ?: return
    val recordMap = data["record"] as? Map<String, Any?>
    val oldRecordMap = data["old_record"] as? Map<String, Any?>
    val oldId = oldRecordMap?.get("id") as? String

    when (table) {
      "tournaments" -> {
        val tournament = recordMap?.let {
          runCatching { tournamentAdapter.fromJson(mapAdapter.toJson(it)) }.getOrNull()
        }
        _events.tryEmit(
          RealtimeEvent.TournamentChanged(
            eventType = changeType,
            newRecord = tournament,
            oldId = oldId ?: tournament?.id,
          )
        )
      }
      "notices" -> {
        val notice = recordMap?.let {
          runCatching { noticeAdapter.fromJson(mapAdapter.toJson(it)) }.getOrNull()
        }
        _events.tryEmit(
          RealtimeEvent.NoticeChanged(
            eventType = changeType,
            newRecord = notice,
            oldId = oldId ?: notice?.id,
          )
        )
      }
      "profiles" -> {
        val profile = recordMap?.let {
          runCatching { profileAdapter.fromJson(mapAdapter.toJson(it)) }.getOrNull()
        }
        val expectedUserId = synchronized(lock) { activeUserId }
        if (profile != null && (expectedUserId == null || profile.id == expectedUserId)) {
          _events.tryEmit(
            RealtimeEvent.ProfileChanged(
              eventType = changeType,
              newRecord = profile,
            )
          )
        }
        if (synchronized(lock) { adminMonitoringEnabled }) {
          _events.tryEmit(RealtimeEvent.AdminDataChanged(table = table, eventType = changeType))
        }
      }
      "tournament_participants" -> {
        val entry = recordMap?.let {
          runCatching { tournamentEntryAdapter.fromJson(mapAdapter.toJson(it)) }.getOrNull()
        }
        val tournamentId = entry?.tournament_id?.takeIf { it.isNotBlank() }
          ?: (recordMap?.get("tournament_id") as? String)?.takeIf { it.isNotBlank() }
          ?: (oldRecordMap?.get("tournament_id") as? String)?.takeIf { it.isNotBlank() }
        _events.tryEmit(
          RealtimeEvent.ParticipantChanged(
            eventType = changeType,
            tournamentId = tournamentId,
            entry = entry,
          )
        )
      }
      "wallet_transactions", "wallet_requests" -> {
        val txUserId = (recordMap?.get("user_id") as? String)?.takeIf { it.isNotBlank() }
          ?: (oldRecordMap?.get("user_id") as? String)?.takeIf { it.isNotBlank() }
        val expectedUserId = synchronized(lock) { activeUserId }
        if (expectedUserId == null || txUserId == null || txUserId == expectedUserId) {
          _events.tryEmit(
            RealtimeEvent.WalletChanged(
              table = table,
              eventType = changeType,
              userId = txUserId ?: expectedUserId,
            )
          )
        }
        if (synchronized(lock) { adminMonitoringEnabled }) {
          _events.tryEmit(RealtimeEvent.AdminDataChanged(table = table, eventType = changeType))
        }
      }
    }
  }
}
