package echo.music.iad1tya.net

import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, thread-safe client-side circuit breaker for external providers
 * (lyrics, canvas, audio fallbacks, metadata scrapers).
 *
 * After [failureThreshold] consecutive transport/server failures, [isAllowed] returns
 * `false` for [cooldownMs] so slow or down providers stop stalling playback or UI.
 */
class ProviderCircuitBreaker(
  private val failureThreshold: Int = 3,
  private val cooldownMs: Long = 60_000L,
  private val clockMs: () -> Long = System::currentTimeMillis,
) {
  private data class State(
    val failures: Int = 0,
    val openUntilMs: Long = 0L,
    val probeInFlight: Boolean = false,
  )

  private val states = ConcurrentHashMap<String, State>()

  /**
   * Returns `true` when requests to [providerKey] may proceed. Once a cooldown window expires,
   * only a single half-open probe is admitted until [recordSuccess] or [recordFailure] completes,
   * preventing thundering herds against a recovering host.
   */
  fun isAllowed(providerKey: String): Boolean {
    var allowed = false
    states.compute(providerKey) { _, st ->
      if (st == null || st.openUntilMs == 0L) {
        allowed = true
        st
      } else if (clockMs() < st.openUntilMs) {
        allowed = false
        st
      } else if (!st.probeInFlight) {
        allowed = true
        st.copy(probeInFlight = true)
      } else {
        allowed = false
        st
      }
    }
    return allowed
  }

  fun recordSuccess(providerKey: String) {
    states.remove(providerKey)
  }

  fun recordFailure(providerKey: String, overrideCooldownMs: Long? = null) {
    states.compute(providerKey) { _, prev ->
      val now = clockMs()
      val baseFailures =
        if (prev != null && prev.openUntilMs > 0L && now >= prev.openUntilMs) 0
        else (prev?.failures ?: 0)
      val nextFails = baseFailures + 1
      if (overrideCooldownMs != null || nextFails >= failureThreshold) {
        State(
          failures = nextFails,
          openUntilMs = now + (overrideCooldownMs ?: cooldownMs),
          probeInFlight = false,
        )
      } else {
        State(failures = nextFails, openUntilMs = 0L, probeInFlight = false)
      }
    }
  }

  fun remainingCooldownMs(providerKey: String): Long {
    val st = states[providerKey] ?: return 0L
    if (st.openUntilMs == 0L) return 0L
    return (st.openUntilMs - clockMs()).coerceAtLeast(0L)
  }

  fun reset(providerKey: String) {
    states.remove(providerKey)
  }

  fun resetAll() {
    states.clear()
  }
}
