package com.music.echo.spotify

import android.content.Context
import android.content.SharedPreferences
import echo.music.iad1tya.spotify.Spotify
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

/**
 * Thread-safe, persisted per-endpoint circuit breaker for Spotify recommendation calls.
 *
 * Prevents wasted latency and 429 storms when Spotify deprecates REST endpoints (`403`/`404`/`410`),
 * rotates persisted GraphQL query hashes (`412`), or temporarily rate-limits (`429`).
 */
class RecommendationCircuitBreaker(context: Context) {

  enum class State {
    CLOSED,
    OPEN,
    HALF_OPEN,
  }

  data class EndpointStatus(
    val endpoint: String,
    val state: State,
    val openUntilMs: Long,
    val lastStatusCode: Int,
    val lastError: String?,
    val failureCount: Int,
  )

  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val memory = ConcurrentHashMap<String, EndpointStatus>()
  private val halfOpenInFlight = ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicBoolean>()

  fun canAttempt(endpoint: String): Boolean {
    val status = getStatus(endpoint)
    return when (status.state) {
      State.CLOSED -> true
      State.HALF_OPEN -> {
        val flag = halfOpenInFlight.getOrPut(endpoint) { java.util.concurrent.atomic.AtomicBoolean(false) }
        flag.compareAndSet(false, true)
      }
      State.OPEN -> {
        if (System.currentTimeMillis() >= status.openUntilMs) {
          val flag = halfOpenInFlight.getOrPut(endpoint) { java.util.concurrent.atomic.AtomicBoolean(false) }
          if (flag.compareAndSet(false, true)) {
            saveStatus(status.copy(state = State.HALF_OPEN))
            true
          } else {
            false
          }
        } else {
          false
        }
      }
    }
  }

  fun recordSuccess(endpoint: String) {
    halfOpenInFlight[endpoint]?.set(false)
    val existing = memory[endpoint]
    if (existing == null || (existing.state == State.CLOSED && existing.failureCount == 0)) {
      return
    }
    saveStatus(
      EndpointStatus(
        endpoint = endpoint,
        state = State.CLOSED,
        openUntilMs = 0L,
        lastStatusCode = 200,
        lastError = null,
        failureCount = 0,
      ),
    )
  }

  fun recordFailure(endpoint: String, error: Throwable?) {
    halfOpenInFlight[endpoint]?.set(false)
    val prev = getStatus(endpoint)
    val now = System.currentTimeMillis()
    val spEx = error as? Spotify.SpotifyException
    val code = spEx?.statusCode ?: -1
    val message = error?.message?.take(180)
    val nextFailures = prev.failureCount + 1

    val backoffMs: Long? =
      when (code) {
        403 ->
          when {
            nextFailures >= 3 -> OPEN_DEPRECATED_MS // 24h after repeated 403s
            nextFailures == 2 -> 2 * 60 * 60 * 1000L // 2h
            else -> 15 * 60 * 1000L // 15m (never permanently kill on one WAF blip)
          }
        404, 410 -> OPEN_DEPRECATED_MS // 24h — endpoint unavailable/deprecated
        412 -> OPEN_HASH_EXPIRED_MS // 6h — GQL hash expired (cleared immediately on OTA hash update)
        429 -> {
          val retrySec = (spEx?.retryAfterSec ?: 0L).coerceAtLeast(60L)
          min(retrySec * 1000L, OPEN_RATE_LIMIT_MAX_MS)
        }
        in 500..599 -> {
          if (nextFailures >= 2) OPEN_SERVER_ERROR_MS else null
        }
        else -> {
          // Network / timeout / unknown error
          if (nextFailures >= 3) OPEN_NETWORK_ERROR_MS else null
        }
      }

    val openUntil =
      if (backoffMs != null) {
        now + backoffMs
      } else {
        0L
      }
    val nextState = if (backoffMs != null) State.OPEN else State.CLOSED

    if (nextState == State.OPEN) {
      Timber.tag(TAG).w(
        "Circuit OPEN for $endpoint (code=$code, failures=$nextFailures, for=${backoffMs!! / 1000}s): $message",
      )
    }

    saveStatus(
      EndpointStatus(
        endpoint = endpoint,
        state = nextState,
        openUntilMs = openUntil,
        lastStatusCode = code,
        lastError = message,
        failureCount = nextFailures,
      ),
    )
  }

  fun getStatus(endpoint: String): EndpointStatus {
    memory[endpoint]?.let { return it }
    val stateName = prefs.getString("${endpoint}_state", State.CLOSED.name) ?: State.CLOSED.name
    val state = runCatching { State.valueOf(stateName) }.getOrDefault(State.CLOSED)
    val loaded =
      EndpointStatus(
        endpoint = endpoint,
        state = state,
        openUntilMs = prefs.getLong("${endpoint}_open_until", 0L),
        lastStatusCode = prefs.getInt("${endpoint}_last_code", 0),
        lastError = prefs.getString("${endpoint}_last_err", null),
        failureCount = prefs.getInt("${endpoint}_failures", 0),
      )
    memory[endpoint] = loaded
    return loaded
  }

  fun snapshotAll(): Map<String, EndpointStatus> =
    ALL_ENDPOINTS.associateWith { getStatus(it) }

  fun reset(endpoint: String) {
    halfOpenInFlight.remove(endpoint)
    memory.remove(endpoint)
    prefs.edit()
      .remove("${endpoint}_state")
      .remove("${endpoint}_open_until")
      .remove("${endpoint}_last_code")
      .remove("${endpoint}_last_err")
      .remove("${endpoint}_failures")
      .apply()
  }

  fun resetAll() {
    halfOpenInFlight.clear()
    memory.clear()
    prefs.edit().clear().apply()
  }

  private fun saveStatus(status: EndpointStatus) {
    memory[status.endpoint] = status
    prefs.edit()
      .putString("${status.endpoint}_state", status.state.name)
      .putLong("${status.endpoint}_open_until", status.openUntilMs)
      .putInt("${status.endpoint}_last_code", status.lastStatusCode)
      .putString("${status.endpoint}_last_err", status.lastError)
      .putInt("${status.endpoint}_failures", status.failureCount)
      .apply()
  }

  companion object {
    private const val TAG = "SpotifyRecsCB"
    private const val PREFS_NAME = "spotify_rec_circuit_breaker"

    const val ENDPOINT_HOME_GQL = "home_gql"
    const val ENDPOINT_BROWSE_ALL = "browse_all"
    const val ENDPOINT_BROWSE_PAGE = "browse_page"
    const val ENDPOINT_TOP_ARTISTS = "top_artists"
    const val ENDPOINT_TOP_TRACKS = "top_tracks"
    const val ENDPOINT_RECENTLY_PLAYED = "recently_played"
    const val ENDPOINT_REST_RECS = "rest_recommendations"
    const val ENDPOINT_LIKED_SONGS = "liked_songs"

    val ALL_ENDPOINTS =
      listOf(
        ENDPOINT_HOME_GQL,
        ENDPOINT_BROWSE_ALL,
        ENDPOINT_BROWSE_PAGE,
        ENDPOINT_TOP_ARTISTS,
        ENDPOINT_TOP_TRACKS,
        ENDPOINT_RECENTLY_PLAYED,
        ENDPOINT_REST_RECS,
        ENDPOINT_LIKED_SONGS,
      )

    private const val OPEN_DEPRECATED_MS = 24 * 60 * 60 * 1000L
    private const val OPEN_HASH_EXPIRED_MS = 6 * 60 * 60 * 1000L
    private const val OPEN_RATE_LIMIT_MAX_MS = 15 * 60 * 1000L
    private const val OPEN_SERVER_ERROR_MS = 15 * 60 * 1000L
    private const val OPEN_NETWORK_ERROR_MS = 2 * 60 * 1000L
  }
}
