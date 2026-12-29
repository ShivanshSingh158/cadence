package echo.music.iad1tya.videohub

import android.content.Context
import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * Dual Watch History coordinator:
 * - Local `PodcastProgress` ALWAYS stays exact (caller updates `PodcastProgress` independently).
 * - Remote YouTube `TrackingApi` fires ONLY when:
 *   `VideoHubAuthStore.isSignedIn` AND `syncYouTubeHistoryEnabled` AND `!globalPauseListenHistory`.
 *
 * Key guarantees:
 * - Uses cached `(cpn, eventId, visitorMonitoringData, ofParam)` from `VideoFormatBundle` — ZERO extra `/player` call!
 * - Sends `final=1` on every watchtime ping so YouTube actually stores the exact resume bar.
 * - Handles backward seeks cleanly (fixes `MusicService.kt:3169` negative-delta bug).
 * - Persists up to 50 pending final watchtime pings offline (24 h TTL) and drains on reconnect.
 */
class DualWatchHistoryReporter(
  private val context: Context? = null,
  private val sendCreateRecord: suspend (
    videoId: String, lengthSec: Float, watchStartSec: Float,
    cpn: String, eventId: String, vm: String, ofParam: String, shortFinished: Boolean,
  ) -> Boolean = MediaServiceCoreAdapter::sendCreateWatchRecord,
  private val sendUpdateWatchTime: suspend (
    videoId: String, lengthSec: Float, startSec: Float, endSec: Float,
    cpn: String, eventId: String, vm: String, ofParam: String, shortFinished: Boolean,
  ) -> Boolean = MediaServiceCoreAdapter::sendUpdateWatchTimeFinal,
  private val nowElapsedMs: () -> Long = { SystemClock.elapsedRealtime() },
  private val nowWallMs: () -> Long = { System.currentTimeMillis() },
) {
  data class Session(
    val videoId: String,
    val cpn: String,
    val eventId: String,
    val vm: String,
    val ofParam: String,
    val lengthSec: Float,
    val isLive: Boolean,
    var recordCreatedAtElapsedMs: Long = 0L,
    var lastReportedPosSec: Float = 0f,
    var lastReportedAtElapsedMs: Long = 0L,
    var markedFinished: Boolean = false,
  )

  private data class PendingPing(
    val videoId: String,
    val lengthSec: Float,
    val startSec: Float,
    val endSec: Float,
    val cpn: String,
    val eventId: String,
    val vm: String,
    val ofParam: String,
    val shortFinished: Boolean,
    val queuedAtMs: Long,
  )

  private val mutex = Mutex()
  private val sessions = ConcurrentHashMap<String, Session>()
  private val pendingQueue = ArrayDeque<PendingPing>()
  @Volatile private var loadedOfflineQueue = false

  fun attachTrackingBundle(bundle: VideoFormatBundle) {
    if (!bundle.hasTrackingParams || bundle.isLive) return
    val lengthSec = (bundle.durationMs / 1000f).coerceAtLeast(0f)
    if (lengthSec <= 0f) return
    sessions[bundle.videoId] =
      Session(
        videoId = bundle.videoId,
        cpn = bundle.cpn!!,
        eventId = bundle.eventId!!,
        vm = bundle.visitorMonitoringData!!,
        ofParam = bundle.ofParam!!,
        lengthSec = lengthSec,
        isLive = false,
      )
  }

  fun clearAllSessions() {
    sessions.clear()
  }

  /**
   * Reports playback progress to YouTube.
   * Returns `true` if a remote ping was sent and acknowledged, `false` if gated/throttled/queued.
   */
  suspend fun reportIfAllowed(
    videoId: String,
    positionMs: Long,
    durationMs: Long,
    isSignedIn: Boolean,
    syncYouTubeHistoryEnabled: Boolean,
    globalPauseListenHistory: Boolean,
    isForceEvent: Boolean = false,
  ): Boolean {
    if (!isSignedIn || !syncYouTubeHistoryEnabled || globalPauseListenHistory) return false
    val session = sessions[videoId] ?: return false
    if (session.isLive) return false
    val lengthSec = (durationMs / 1000f).takeIf { it > 0f } ?: session.lengthSec
    if (lengthSec <= 0f) return false

    val posSec = (positionMs.coerceAtLeast(0L) / 1000f).coerceAtMost(lengthSec)
    val nowEl = nowElapsedMs()

    return mutex.withLock {
      val needsThrottleCheck = !isForceEvent && session.recordCreatedAtElapsedMs > 0L
      if (needsThrottleCheck) {
        val elapsedSinceLast = nowEl - session.lastReportedAtElapsedMs
        val movedSec = kotlin.math.abs(posSec - session.lastReportedPosSec)
        if (elapsedSinceLast < REPORT_INTERVAL_MS && movedSec < REPORT_INTERVAL_SEC) {
          return@withLock false
        }
      }

      val endThresholdSec = (lengthSec * 0.05f).coerceIn(15f, 180f)
      val isAlmostFinished = (lengthSec - posSec) < endThresholdSec && !session.markedFinished

      val needNewRecord =
        session.recordCreatedAtElapsedMs == 0L || (nowEl - session.recordCreatedAtElapsedMs) > RECORD_RENEW_MS
      val startSec =
        if (session.recordCreatedAtElapsedMs == 0L) posSec else session.lastReportedPosSec

      val ok =
        try {
          if (isAlmostFinished) {
            val recOk = sendCreateRecord(videoId, lengthSec, posSec, session.cpn, session.eventId, session.vm, session.ofParam, true)
            val wtOk = sendUpdateWatchTime(videoId, lengthSec, lengthSec, lengthSec, session.cpn, session.eventId, session.vm, session.ofParam, true)
            if (recOk && wtOk) session.markedFinished = true
            recOk && wtOk
          } else {
            val recOk =
              if (needNewRecord) {
                sendCreateRecord(videoId, lengthSec, posSec, session.cpn, session.eventId, session.vm, session.ofParam, false)
              } else true
            if (!recOk) {
              false
            } else {
              if (needNewRecord) session.recordCreatedAtElapsedMs = nowEl
              sendUpdateWatchTime(videoId, lengthSec, startSec, posSec, session.cpn, session.eventId, session.vm, session.ofParam, false)
            }
          }
        } catch (e: Exception) {
          Timber.tag(TAG).w(e, "Watch-history ping failed for $videoId")
          false
        }

      if (ok) {
        session.lastReportedPosSec = posSec
        session.lastReportedAtElapsedMs = nowEl
        true
      } else {
        if (isForceEvent || isAlmostFinished) {
          enqueueOfflineLocked(
            PendingPing(
              videoId = videoId,
              lengthSec = lengthSec,
              startSec = startSec,
              endSec = if (isAlmostFinished) lengthSec else posSec,
              cpn = session.cpn,
              eventId = session.eventId,
              vm = session.vm,
              ofParam = session.ofParam,
              shortFinished = isAlmostFinished,
              queuedAtMs = nowWallMs(),
            ),
          )
        }
        false
      }
    }
  }

  /** Flushes queued offline final watchtime pings (drops expired > 24 h entries). */
  suspend fun flushPendingQueue(
    isSignedIn: Boolean,
    syncYouTubeHistoryEnabled: Boolean,
    globalPauseListenHistory: Boolean,
  ): Int {
    if (!isSignedIn || !syncYouTubeHistoryEnabled || globalPauseListenHistory) return 0
    return mutex.withLock {
      ensureQueueLoadedLocked()
      val now = nowWallMs()
      var sent = 0
      val keep = ArrayList<PendingPing>()
      while (pendingQueue.isNotEmpty()) {
        val p = pendingQueue.removeFirst()
        if (now - p.queuedAtMs > PENDING_TTL_MS) continue
        val ok =
          runCatching {
            if (p.shortFinished) {
              sendCreateRecord(p.videoId, p.lengthSec, p.endSec, p.cpn, p.eventId, p.vm, p.ofParam, true) &&
                sendUpdateWatchTime(p.videoId, p.lengthSec, p.endSec, p.endSec, p.cpn, p.eventId, p.vm, p.ofParam, true)
            } else {
              sendUpdateWatchTime(p.videoId, p.lengthSec, p.startSec, p.endSec, p.cpn, p.eventId, p.vm, p.ofParam, false)
            }
          }.getOrDefault(false)
        if (ok) sent++ else keep.add(p)
      }
      keep.forEach { pendingQueue.addLast(it) }
      persistQueueLocked()
      sent
    }
  }

  private fun enqueueOfflineLocked(ping: PendingPing) {
    ensureQueueLoadedLocked()
    pendingQueue.removeAll { it.videoId == ping.videoId }
    while (pendingQueue.size >= MAX_PENDING_PINGS) {
      pendingQueue.removeFirst()
    }
    pendingQueue.addLast(ping)
    persistQueueLocked()
  }

  private fun ensureQueueLoadedLocked() {
    if (loadedOfflineQueue) return
    loadedOfflineQueue = true
    val ctx = context ?: return
    val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_QUEUE, null) ?: return
    runCatching {
      val arr = JSONArray(raw)
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        pendingQueue.addLast(
          PendingPing(
            videoId = o.getString("v"),
            lengthSec = o.getDouble("l").toFloat(),
            startSec = o.getDouble("s").toFloat(),
            endSec = o.getDouble("e").toFloat(),
            cpn = o.getString("c"),
            eventId = o.getString("ei"),
            vm = o.getString("vm"),
            ofParam = o.getString("of"),
            shortFinished = o.optBoolean("f", false),
            queuedAtMs = o.getLong("t"),
          ),
        )
      }
    }
  }

  private fun persistQueueLocked() {
    val ctx = context ?: return
    val arr = JSONArray()
    pendingQueue.forEach { p ->
      arr.put(
        JSONObject()
          .put("v", p.videoId)
          .put("l", p.lengthSec.toDouble())
          .put("s", p.startSec.toDouble())
          .put("e", p.endSec.toDouble())
          .put("c", p.cpn)
          .put("ei", p.eventId)
          .put("vm", p.vm)
          .put("of", p.ofParam)
          .put("f", p.shortFinished)
          .put("t", p.queuedAtMs),
      )
    }
    ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_QUEUE, arr.toString())
      .apply()
  }

  companion object {
    private const val TAG = "DualWatchHistory"
    private const val PREFS_NAME = "cadence_yt_watch_history_queue"
    private const val KEY_QUEUE = "pending_pings_json"
    const val REPORT_INTERVAL_MS = 30_000L
    const val REPORT_INTERVAL_SEC = 30f
    const val RECORD_RENEW_MS = 30L * 60_000L
    const val MAX_PENDING_PINGS = 50
    const val PENDING_TTL_MS = 24L * 3_600_000L
  }
}
