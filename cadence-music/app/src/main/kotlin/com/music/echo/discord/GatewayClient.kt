package echo.music.iad1tya.discord

import echo.music.iad1tya.net.CadenceHttpClient
import kotlin.random.Random
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

private sealed class GatewayFrame {
  data class Text(
    val text: String,
  ) : GatewayFrame()

  data class Close(
    val code: Int,
    val reason: String,
  ) : GatewayFrame()
}

class GatewayClient {
  companion object {
    private const val TAG = "GatewayClient"
  }

  @Volatile private var wsSession: WebSocket? = null
  private var processingJob: Job? = null
  private var outgoingJob: Job? = null
  private var heartbeatJob: Job? = null
  private var helloTimerJob: Job? = null
  private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
  // Bounded channel preserves frame order via trySend() without spawning one coroutine per frame.
  private val incomingChannel =
    Channel<GatewayFrame>(
      capacity = 128,
      onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )
  @Volatile private var outgoingChannel: Channel<String>? = null

  @Volatile private var lastAck = true
  @Volatile private var lastHeartbeatAt = 0L
  @Volatile private var ping = -1

  @Volatile private var sessionState: GatewaySessionState? = null
  private val liveSeq = java.util.concurrent.atomic.AtomicInteger(0)
  private var token = ""
  @Volatile private var closed = false

  var onReady: ((GatewayReadyEvent) -> Unit)? = null
  var onClose: ((GatewayCloseInfo) -> Unit)? = null
  var onError: ((Throwable) -> Unit)? = null
  var onDebug: ((String) -> Unit)? = null

  val latency: Int
    get() = ping

  val isConnected: Boolean
    get() = !closed && wsSession != null

  suspend fun connect(accessToken: String) {
    if (wsSession != null) throw IllegalStateException("GatewayClient already connected")

    token = accessToken
    sessionState = null
    liveSeq.set(0)
    closed = false
    lastAck = true
    val outbound =
      Channel<String>(
        capacity = 64,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
      )
    outgoingChannel = outbound

    val url = "${GatewayDefaults.GATEWAY_URL}/?v=${GatewayDefaults.GATEWAY_VERSION}&encoding=json"
    val ready = CompletableDeferred<Unit>()

    debug("connecting $url")

    val request = Request.Builder().url(url).build()

    wsSession =
      CadenceHttpClient.webSocket.newWebSocket(
        request,
        object : WebSocketListener() {
          override fun onOpen(
            webSocket: WebSocket,
            response: Response,
          ) {
            response.close()
          }

          override fun onMessage(
            webSocket: WebSocket,
            text: String,
          ) {
            incomingChannel.trySend(GatewayFrame.Text(text))
          }

          override fun onClosing(
            webSocket: WebSocket,
            code: Int,
            reason: String,
          ) {
            incomingChannel.trySend(GatewayFrame.Close(code, reason))
          }

          override fun onClosed(
            webSocket: WebSocket,
            code: Int,
            reason: String,
          ) {
            incomingChannel.trySend(GatewayFrame.Close(code, reason))
          }

          override fun onFailure(
            webSocket: WebSocket,
            t: Throwable,
            response: Response?,
          ) {
            response?.close()
            incomingChannel.trySend(GatewayFrame.Close(1006, t.message ?: "websocket failure"))
            onError?.invoke(t)
          }
        },
      )

    helloTimerJob = scope.launch {
      delay(GatewayDefaults.HELLO_TIMEOUT_MS)
      debug("HELLO timeout")
      wsSession?.close(4009, "HELLO timeout")
      ready.completeExceptionally(Exception("HELLO timeout"))
    }

    outgoingJob = scope.launch {
      for (payload in outbound) {
        val activeSession = wsSession ?: break
        try {
          activeSession.send(payload)
        } catch (e: Exception) {
          onError?.invoke(e)
        }
      }
    }

    processingJob = scope.launch {
      try {
        for (frame in incomingChannel) {
          when (frame) {
            is GatewayFrame.Text -> {
              handleMessage(frame.text, ready)
            }
            is GatewayFrame.Close -> {
              handleClose(frame.reason, frame.code)
              if (!ready.isCompleted) {
                ready.completeExceptionally(
                  Exception("Gateway closed before ready"),
                )
              }
              break
            }
          }
        }
      } catch (e: Exception) {
        if (!ready.isCompleted) ready.completeExceptionally(e)
        onError?.invoke(e)
      }
    }

    ready.await()
  }

  fun sendPresenceUpdate(presenceJson: JSONObject): Boolean =
    send(GatewayOp.PRESENCE_UPDATE, presenceJson)

  fun disconnect() {
    closed = true
    stopHeartbeat()
    helloTimerJob?.cancel()
    processingJob?.cancel()
    outgoingJob?.cancel()
    outgoingChannel?.close()
    outgoingChannel = null
    val sessionToClose = wsSession
    wsSession = null
    runCatching { sessionToClose?.close(1000, "Client disconnect") }
    incomingChannel.close()
    scope.cancel()
  }

  private fun send(
    op: Int,
    d: Any?,
  ): Boolean {
    if (wsSession == null) return false
    val channel = outgoingChannel ?: return false
    return try {
      channel.trySend(buildJsonString(op, d)).isSuccess
    } catch (e: Exception) {
      onError?.invoke(e)
      false
    }
  }

  private fun buildJsonString(
    op: Int,
    d: Any?,
  ): String {
    val json = JSONObject()
    json.put("op", op)
    when (d) {
      is JSONObject -> json.put("d", d)
      is JSONArray -> json.put("d", d)
      is Map<*, *> -> json.put("d", JSONObject(d as Map<*, *>))
      is Int -> json.put("d", d)
      is String -> json.put("d", d)
      is Boolean -> json.put("d", d)
      null -> json.put("d", JSONObject.NULL)
      else -> json.put("d", d.toString())
    }
    return json.toString()
  }

  private fun handleMessage(
    raw: String,
    ready: CompletableDeferred<Unit>,
  ) {
    try {
      val json = JSONObject(raw)
      val op = json.getInt("op")
      val d = json.opt("d")
      val s = if (json.has("s") && !json.isNull("s")) json.getInt("s") else null
      val t = json.optString("t", null)

      if (s != null) {
        val prev = liveSeq.get()
        if (s > prev && liveSeq.compareAndSet(prev, s)) {
          touchSession(seq = s)
        }
      }

      when (op) {
        GatewayOp.HELLO -> {
          helloTimerJob?.cancel()
          val dObj = d as JSONObject
          val interval = dObj.getInt("heartbeat_interval")
          startHeartbeat(interval.toLong())
          debug("HELLO received, heartbeat_interval=${interval}ms")
          sendIdentify()
        }
        GatewayOp.HEARTBEAT_ACK -> {
          lastAck = true
          ping = (System.currentTimeMillis() - lastHeartbeatAt).toInt()
          debug("heartbeat ack (${ping}ms)")
        }
        GatewayOp.HEARTBEAT -> {
          debug("received server heartbeat")
          sendHeartbeat(force = true)
        }
        GatewayOp.RECONNECT -> {
          debug("server requested RECONNECT")
          forceClose(4000, "server reconnect")
        }
        GatewayOp.INVALID_SESSION -> {
          val resumable = if (d is Boolean) d else false
          debug("INVALID_SESSION resumable=$resumable")
          if (!resumable) {
            sessionState = null
            touchSession(sessionId = null, resumeGatewayUrl = null, seq = 0)
          }
          forceClose(if (resumable) 4000 else 1000, "invalid session")
        }
        GatewayOp.DISPATCH -> {
          handleDispatch(t ?: "", d, s, ready)
        }
      }
    } catch (e: Exception) {
      onError?.invoke(e)
    }
  }

  private fun handleDispatch(
    t: String,
    d: Any?,
    s: Int?,
    ready: CompletableDeferred<Unit>,
  ) {
    when (t) {
      "READY" -> {
        val obj = d as JSONObject
        val re = GatewayReadyEvent.fromJson(obj)
        val seq = liveSeq.get()
        debug("READY: user=${re.user.username} (${re.user.id}) session=${re.sessionId}")
        sessionState = GatewaySessionState(re.sessionId, seq, re.resumeGatewayUrl)
        touchSession(re.sessionId, seq, re.resumeGatewayUrl)
        ready.complete(Unit)
        onReady?.invoke(re)
      }
      "RESUMED" -> {
        val seq = liveSeq.get()
        debug("RESUMED: session restored, seq=$seq")
        touchSession(
          sessionState?.sessionId,
          seq,
          sessionState?.resumeGatewayUrl,
        )
        ready.complete(Unit)
      }
      else -> {
        debug("dispatch $t")
      }
    }
  }

  private fun sendIdentify() {
    val capabilities = GatewayCapabilitiesFlags.FLAGS
    val intents = IntentsFlags.FLAGS

    val capsBitfield = capabilities.values.reduce { a, b -> a or b }
    val intentsBitfield = intents.values.reduce { a, b -> a or b }

    val d = JSONObject()
    d.put("capabilities", capsBitfield)
    d.put("intents", intentsBitfield)
    d.put("token", token)
    val properties = JSONObject()
    properties.put("os", "Android")
    properties.put("browser", "Cadence Music")
    properties.put("device", "Android")
    properties.put("browser_user_agent", "Cadence Music")
    properties.put("browser_version", "1.0")
    properties.put("client_version", "1.0")
    properties.put("client_build_number", 1)
    properties.put("native_build_number", 1)
    properties.put("release_channel", "unknown")
    d.put("properties", properties)
    debug("sending IDENTIFY")
    send(GatewayOp.IDENTIFY, d)
  }

  private fun startHeartbeat(intervalMs: Long) {
    stopHeartbeat()
    val safeIntervalMs = intervalMs.coerceAtLeast(1000L)
    debug("heartbeat every ${safeIntervalMs}ms")
    val firstDelay = (safeIntervalMs * Random.nextDouble()).toLong()
    heartbeatJob = scope.launch {
      delay(firstDelay)
      if (wsSession != null) {
        sendHeartbeat()
        while (isActive) {
          delay(safeIntervalMs)
          sendHeartbeat()
        }
      }
    }
  }

  private fun sendHeartbeat(force: Boolean = false) {
    if (!force && !lastAck) {
      debug("zombie connection; closing 4009")
      forceClose(4009, "heartbeat ack missed")
      return
    }
    lastAck = false
    lastHeartbeatAt = System.currentTimeMillis()
    val currentSeq = liveSeq.get()
    val seq = if (currentSeq > 0) currentSeq else null
    send(GatewayOp.HEARTBEAT, seq)
    debug("heartbeat dispatched seq=$seq")
  }

  private fun stopHeartbeat() {
    heartbeatJob?.cancel()
    heartbeatJob = null
  }

  private fun touchSession(
    sessionId: String? = null,
    seq: Int = liveSeq.get(),
    resumeGatewayUrl: String? = null,
  ) {}

  private fun forceClose(
    code: Int,
    reason: String,
  ) {
    scope.launch { wsSession?.close(code, reason) }
  }

  private fun handleClose(
    reason: String,
    code: Int,
  ) {
    if (closed) return
    closed = true
    stopHeartbeat()
    helloTimerJob?.cancel()
    outgoingJob?.cancel()
    outgoingChannel?.close()
    outgoingChannel = null
    val fatal = NON_RESUMABLE_CLOSE_CODES.contains(code)
    val snapshot = sessionState?.copy(seq = liveSeq.get())
    if (fatal) sessionState = null
    wsSession = null
    onClose?.invoke(
      GatewayCloseInfo(
        code = code,
        reason = reason,
        resumable = !fatal && snapshot != null,
        session = snapshot,
      ),
    )
    debug("close code=$code reason=$reason resumable=${!fatal && snapshot != null}")
  }

  private fun debug(msg: String) {
    Timber.tag(TAG).v(msg)
    onDebug?.invoke(msg)
  }
}
