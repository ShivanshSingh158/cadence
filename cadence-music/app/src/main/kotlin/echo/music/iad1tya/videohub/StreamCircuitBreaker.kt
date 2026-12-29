package echo.music.iad1tya.videohub

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/**
 * Single-flight stream resolution circuit breaker:
 * - Coalesces concurrent resolves for the same `videoId` (eliminates duplicate prewarm/autoplay/player waterfalls!)
 * - Bounds primary engine (`MediaServiceCore`) to 2.5 s so slow failures fall back silently
 * - Uses SHORT cooldowns (30 s after 2 timeouts/5xx, 2 min after 429) — never 6-hour lockouts
 * - Negative-caches transient failures for 15 s (permanent unplayable for 5 min)
 */
class StreamCircuitBreaker(
  private val clockMs: () -> Long = { System.currentTimeMillis() },
  private val primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
  private val fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
) {
  enum class Engine {
    MEDIA_SERVICE_CORE,
    YT_PLAYER_UTILS,
    NEWPIPE,
  }

  private data class EngineState(
    var consecutiveFailures: Int = 0,
    var openUntilMs: Long = 0L,
  )

  private data class NegCacheEntry(
    val expiresAtMs: Long,
    val permanent: Boolean,
  )

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val inFlight = ConcurrentHashMap<String, CompletableDeferred<VideoFormatBundle?>>()
  private val engineStates = ConcurrentHashMap<Engine, EngineState>()
  private val negativeCache = ConcurrentHashMap<String, NegCacheEntry>()

  fun isEngineAvailable(engine: Engine): Boolean {
    val st = engineStates[engine] ?: return true
    return clockMs() >= st.openUntilMs
  }

  fun recordSuccess(engine: Engine) {
    engineStates[engine] = EngineState()
  }

  fun recordFailure(engine: Engine, isRateLimit429: Boolean = false) {
    val now = clockMs()
    val st = engineStates.computeIfAbsent(engine) { EngineState() }
    synchronized(st) {
      if (isRateLimit429) {
        st.consecutiveFailures = 0
        st.openUntilMs = now + RATE_LIMIT_COOLDOWN_MS
        Timber.tag(TAG).w("Circuit opened for $engine (429 rate-limit, 2m cooldown)")
      } else {
        st.consecutiveFailures += 1
        if (st.consecutiveFailures >= FAILURE_THRESHOLD) {
          st.consecutiveFailures = 0
          st.openUntilMs = now + TRANSIENT_COOLDOWN_MS
          Timber.tag(TAG).w("Circuit opened for $engine (transient failure, 30s cooldown)")
        }
      }
    }
  }

  fun clearNegativeCache(videoId: String? = null) {
    if (videoId == null) negativeCache.clear() else negativeCache.remove(videoId)
  }

  fun resetAll() {
    engineStates.clear()
    negativeCache.clear()
  }

  suspend fun resolveSingleFlight(
    videoId: String,
    forceRefresh: Boolean = false,
    primaryResolver: suspend () -> VideoFormatBundle?,
    secondaryResolver: suspend () -> VideoFormatBundle?,
    newPipeResolver: suspend () -> VideoFormatBundle?,
  ): VideoFormatBundle? {
    if (videoId.isBlank()) return null

    if (forceRefresh) {
      negativeCache.remove(videoId)
    } else {
      negativeCache[videoId]?.let { neg ->
        if (clockMs() < neg.expiresAtMs) return null
        negativeCache.remove(videoId)
      }
    }

    // Single-flight coalescing (unless forceRefresh explicitly requests a fresh fetch)
    if (!forceRefresh) {
      inFlight[videoId]?.let { existing ->
        return existing.await()
      }
    }

    val mine = CompletableDeferred<VideoFormatBundle?>()
    val winner =
      if (forceRefresh) {
        inFlight[videoId] = mine
        mine
      } else {
        inFlight.putIfAbsent(videoId, mine) ?: mine
      }
    if (winner !== mine) {
      return winner.await()
    }

    val job =
      scope.async {
        try {
          val resolved =
            tryEngine(Engine.MEDIA_SERVICE_CORE, primaryTimeoutMs, primaryResolver)
              ?: tryEngine(Engine.YT_PLAYER_UTILS, fallbackTimeoutMs, secondaryResolver)
              ?: tryEngine(Engine.NEWPIPE, fallbackTimeoutMs, newPipeResolver)

          if (resolved != null && resolved.tracks.isNotEmpty()) {
            negativeCache.remove(videoId)
            resolved
          } else {
            negativeCache[videoId] =
              NegCacheEntry(expiresAtMs = clockMs() + NEG_TRANSIENT_TTL_MS, permanent = false)
            null
          }
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          Timber.tag(TAG).w(e, "Single-flight resolve failed for $videoId")
          negativeCache[videoId] =
            NegCacheEntry(expiresAtMs = clockMs() + NEG_TRANSIENT_TTL_MS, permanent = false)
          null
        }
      }

    return try {
      val result = job.await()
      mine.complete(result)
      result
    } catch (e: Throwable) {
      mine.complete(null)
      if (e is kotlinx.coroutines.CancellationException) throw e
      null
    } finally {
      inFlight.remove(videoId, mine)
    }
  }

  private suspend fun tryEngine(
    engine: Engine,
    timeoutMs: Long,
    block: suspend () -> VideoFormatBundle?,
  ): VideoFormatBundle? {
    if (!isEngineAvailable(engine)) return null
    var rateLimited = false
    val result =
      withTimeoutOrNull(timeoutMs) {
        try {
          block()
        } catch (e: Exception) {
          val msg = e.message.orEmpty()
          if (msg.contains("429") || msg.contains("TOO_MANY_REQUESTS", ignoreCase = true)) {
            rateLimited = true
          }
          Timber.tag(TAG).w(e, "Engine $engine failed")
          null
        }
      }
    if (result != null && result.tracks.isNotEmpty()) {
      recordSuccess(engine)
      return result
    }
    recordFailure(engine, isRateLimit429 = rateLimited)
    return null
  }

  companion object {
    private const val TAG = "StreamCircuitBreaker"
    const val PRIMARY_TIMEOUT_MS = 2_500L
    const val FALLBACK_TIMEOUT_MS = 4_000L
    const val FAILURE_THRESHOLD = 2
    const val TRANSIENT_COOLDOWN_MS = 30_000L
    const val RATE_LIMIT_COOLDOWN_MS = 2L * 60_000L
    const val NEG_TRANSIENT_TTL_MS = 15_000L
  }
}
