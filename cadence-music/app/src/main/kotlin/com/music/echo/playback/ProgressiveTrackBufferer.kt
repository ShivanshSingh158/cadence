package com.music.echo.playback

import android.net.Uri
import android.os.StatFs
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.SimpleCache
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Spotify-style progressive active-track chunked disk bufferer with single-flight coordination:
 * - **Music tracks:** smoothly downloads the remainder of the active song in paced `256–512 KB`
 *   resumable chunks into `playerCache` so turning off Wi-Fi/mobile data mid-song does NOT stop
 *   playback, and replays work 100% offline.
 * - **Long podcasts:** strictly bounds read-ahead to a sliding window (`3 min` normal, `90s` on
 *   Data Saver / tight budget) so multi-hour episodes never fill storage.
 * - **Safety gates:** automatically pauses on Data Saver, low free storage (`< 500 MB`), Battery
 *   Saver / low battery when screen is off, rate-limiting (`429/503`), or when ExoPlayer's own
 *   forward buffer drops below `10s` (active playback always wins 100% of bandwidth).
 */
@UnstableApi
class ProgressiveTrackBufferer(
  private val scope: CoroutineScope,
  private val cache: SimpleCache,
  private val storageDir: File,
  private val dataSourceFactory: () -> DataSource,
) {
  companion object {
    const val TAG = "ProgressiveBuffer"
    const val CACHE_COMPLETE_KEY = "echo-complete"

    const val MIN_FREE_DISK_BYTES = 500L * 1024L * 1024L // 500 MB pause gate
    const val CHUNK_BYTES = 256L * 1024L // 256 KB gentle resumable chunks
    const val READ_BUF_BYTES = 32 * 1024
    const val ACTIVE_BUFFER_HEALTHY_MS = 10_000L
    const val START_DELAY_MS = 2_000L
    const val PAUSE_POLL_MS = 1_500L
    const val PACING_DELAY_MS = 120L

    // Locked design decision Q4: 3 min podcast audio ahead (90s on Data Saver/metered)
    const val PODCAST_AHEAD_WINDOW_MS = 180_000L
    const val PODCAST_AHEAD_WINDOW_SAVER_MS = 90_000L
    const val PODCAST_VIDEO_AHEAD_WINDOW_S = 60
    const val MIN_PODCAST_AHEAD_BYTES = 512L * 1024L
    const val MAX_PODCAST_AHEAD_BYTES = 16L * 1024L * 1024L

    /** Global single-flight registry shared across active bufferer, N+1 prefetch, and Mix prep. */
    private val inFlightKeys = ConcurrentHashMap<String, Boolean>()

    fun tryAcquireFlight(mediaId: String): Boolean = inFlightKeys.putIfAbsent(mediaId, true) == null

    fun releaseFlight(mediaId: String) {
      inFlightKeys.remove(mediaId)
    }

    fun isInFlight(mediaId: String): Boolean = inFlightKeys.containsKey(mediaId)

    /** Pure JVM-testable helper computing the podcast sliding ahead-window target in bytes. */
    fun computePodcastAheadBytes(
      bitrateBps: Int,
      isMeteredOrSaver: Boolean,
    ): Long {
      val safeBps = bitrateBps.coerceIn(32_000, 320_000)
      val windowSec =
        if (isMeteredOrSaver) PODCAST_AHEAD_WINDOW_SAVER_MS / 1000L
        else PODCAST_AHEAD_WINDOW_MS / 1000L
      val rawBytes = (safeBps.toLong() / 8L) * windowSec
      return rawBytes.coerceIn(MIN_PODCAST_AHEAD_BYTES, MAX_PODCAST_AHEAD_BYTES)
    }

    /** Pure JVM-testable helper deciding whether progressive read-ahead should pause right now. */
    fun shouldPauseBuffering(
      isDataSaver: Boolean,
      isOffline: Boolean,
      isRateLimited: Boolean,
      freeDiskBytes: Long,
      isLowBatteryScreenOff: Boolean,
      exoBufferedAheadMs: Long,
      isPodcast: Boolean,
    ): Boolean {
      if (isOffline || isRateLimited) return true
      if (isDataSaver && !isPodcast) return true
      if (freeDiskBytes in 0L until MIN_FREE_DISK_BYTES) return true
      if (isLowBatteryScreenOff) return true
      if (exoBufferedAheadMs < ACTIVE_BUFFER_HEALTHY_MS) return true
      return false
    }

    /** Pure JVM-testable helper checking if a stream is marked complete in cache metadata. */
    fun isMarkedComplete(cache: SimpleCache, mediaId: String): Boolean =
      runCatching {
        val meta = cache.getContentMetadata(mediaId)
        if (meta.get(CACHE_COMPLETE_KEY, 0L) == 1L) return true
        val len = ContentMetadata.getContentLength(meta)
        len > 0L && cache.isCached(mediaId, 0L, len)
      }.getOrDefault(false)
  }

  data class Request(
    val mediaId: String,
    val url: String,
    val headers: Map<String, String>,
    val bitrateBps: Int,
    val durationMs: Long,
    val contentLength: Long?,
    val isPodcast: Boolean,
  )

  interface Environment {
    fun currentMediaId(): String?
    fun currentPositionMs(): Long
    fun currentBufferedAheadMs(): Long
    fun isPlaying(): Boolean
    fun isDataSaver(): Boolean
    fun isMetered(): Boolean
    fun isOffline(): Boolean
    fun isRateLimited(): Boolean
    fun isLowBatteryScreenOff(): Boolean
  }

  private var activeJob: Job? = null
  @Volatile private var activeMediaId: String? = null

  fun cancel() {
    activeJob?.cancel()
    activeJob = null
    activeMediaId = null
  }

  fun start(request: Request, env: Environment) {
    if (request.mediaId.isBlank() || request.url.isBlank()) return
    if (activeMediaId == request.mediaId && activeJob?.isActive == true) return
    cancel()
    activeMediaId = request.mediaId
    activeJob =
      scope.launch(Dispatchers.IO) {
        try {
          delay(START_DELAY_MS)
          if (!isActive || env.currentMediaId() != request.mediaId) return@launch
          if (!request.isPodcast && isMarkedComplete(cache, request.mediaId)) {
            Timber.tag(TAG).d("Track ${request.mediaId} already 100% cached")
            return@launch
          }
          if (!tryAcquireFlight(request.mediaId)) return@launch
          try {
            runLoop(request, env)
          } finally {
            releaseFlight(request.mediaId)
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (e: Exception) {
          Timber.tag(TAG).w(e, "Progressive buffer paused/failed for ${request.mediaId}")
        }
      }
  }

  private suspend fun runLoop(req: Request, env: Environment) {
    var knownTotalLength =
      req.contentLength?.takeIf { it > 0L }
        ?: ContentMetadata.getContentLength(cache.getContentMetadata(req.mediaId))
          .takeIf { it > 0L }
        ?: -1L
    var cursor = 0L
    var consecutiveErrors = 0

    while (coroutineContextActive() && env.currentMediaId() == req.mediaId) {
      val freeBytes = availableDiskBytes()
      val pause =
        shouldPauseBuffering(
          isDataSaver = env.isDataSaver(),
          isOffline = env.isOffline(),
          isRateLimited = env.isRateLimited(),
          freeDiskBytes = freeBytes,
          isLowBatteryScreenOff = env.isLowBatteryScreenOff(),
          exoBufferedAheadMs = env.currentBufferedAheadMs(),
          isPodcast = req.isPodcast,
        )
      if (pause || !env.isPlaying()) {
        delay(PAUSE_POLL_MS)
        continue
      }

      // Compute current target ceiling:
      // - Music: full track length
      // - Podcast: sliding 3-min window (90s on Data Saver / metered) ahead of playback position
      val targetCeilingBytes =
        if (req.isPodcast) {
          val estBytesPerMs = req.bitrateBps.coerceIn(32_000, 320_000).toDouble() / 8_000.0
          val posBytes = (env.currentPositionMs().coerceAtLeast(0L) * estBytesPerMs).toLong()
          val aheadBytes = computePodcastAheadBytes(req.bitrateBps, env.isDataSaver() || env.isMetered())
          val slidingTarget = posBytes + aheadBytes
          if (knownTotalLength > 0L) minOf(slidingTarget, knownTotalLength) else slidingTarget
        } else {
          knownTotalLength
        }

      // Advance cursor past already-cached bytes without issuing HTTP requests.
      if (cursor < targetCeilingBytes || targetCeilingBytes <= 0L) {
        val probeLen = minOf(CHUNK_BYTES, if (targetCeilingBytes > 0L) (targetCeilingBytes - cursor) else CHUNK_BYTES)
        if (probeLen > 0L && cache.isCached(req.mediaId, cursor, probeLen)) {
          cursor += probeLen
          if (knownTotalLength > 0L && cursor >= knownTotalLength) {
            markCompleteIfMusic(req)
            return
          }
          continue
        }
      }

      if (req.isPodcast) {
        val posBytes =
          (env.currentPositionMs().coerceAtLeast(0L) *
            (req.bitrateBps.coerceIn(32_000, 320_000).toDouble() / 8_000.0)).toLong()
        if (cursor < posBytes) cursor = posBytes
        if (cursor >= targetCeilingBytes) {
          delay(PAUSE_POLL_MS)
          continue
        }
      } else if (knownTotalLength > 0L && cursor >= knownTotalLength) {
        markCompleteIfMusic(req)
        return
      }

      val fetchLength =
        if (targetCeilingBytes > 0L) minOf(CHUNK_BYTES, targetCeilingBytes - cursor)
        else CHUNK_BYTES
      if (fetchLength <= 0L) {
        delay(PAUSE_POLL_MS)
        continue
      }

      val spec =
        DataSpec.Builder()
          .setUri(Uri.parse(req.url))
          .setHttpRequestHeaders(req.headers)
          .setKey(req.mediaId)
          .setPosition(cursor)
          .setLength(fetchLength)
          .build()

      var ds: DataSource? = null
      try {
        ds = dataSourceFactory()
        val opened = ds.open(spec)
        if (knownTotalLength <= 0L) {
          val metaLen = ContentMetadata.getContentLength(cache.getContentMetadata(req.mediaId))
          if (metaLen > 0L) knownTotalLength = metaLen
        }
        val buf = ByteArray(READ_BUF_BYTES)
        var readInChunk = 0L
        while (readInChunk < fetchLength && env.currentMediaId() == req.mediaId) {
          val n = ds.read(buf, 0, minOf(buf.size.toLong(), fetchLength - readInChunk).toInt())
          if (n == C.RESULT_END_OF_INPUT) {
            if (!req.isPodcast && (knownTotalLength <= 0L || cursor + readInChunk >= knownTotalLength)) {
              markCompleteIfMusic(req)
              return
            }
            break
          }
          if (n > 0) readInChunk += n
        }
        cursor += readInChunk.coerceAtLeast(if (opened == 0L) fetchLength else 0L)
        consecutiveErrors = 0
        if (readInChunk == 0L && opened <= 0L) {
          markCompleteIfMusic(req)
          return
        }
        delay(PACING_DELAY_MS)
      } catch (ce: CancellationException) {
        throw ce
      } catch (e: Exception) {
        consecutiveErrors++
        if (consecutiveErrors >= 5) {
          Timber.tag(TAG).w(e, "Pausing progressive buffer after $consecutiveErrors errors for ${req.mediaId}")
          delay(10_000L)
          consecutiveErrors = 0
        } else {
          val backoff = (500L shl (consecutiveErrors - 1).coerceAtMost(3)).coerceAtMost(8_000L)
          delay(backoff)
        }
      } finally {
        runCatching { ds?.close() }
      }
    }
  }

  private fun markCompleteIfMusic(req: Request) {
    if (req.isPodcast) return
    runCatching {
      val mutations = ContentMetadataMutations().set(CACHE_COMPLETE_KEY, 1L)
      cache.applyContentMetadataMutations(req.mediaId, mutations)
      Timber.tag(TAG).d("Marked ${req.mediaId} 100% cached for offline replay")
    }
  }

  private fun availableDiskBytes(): Long =
    runCatching { StatFs(storageDir.path).availableBytes }.getOrDefault(-1L)

  private fun coroutineContextActive(): Boolean = activeJob?.isActive == true
}
