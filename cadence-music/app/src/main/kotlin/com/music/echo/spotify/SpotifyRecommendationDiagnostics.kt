package com.music.echo.spotify

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

enum class SpotifyAuthHealth {
  DISCONNECTED,
  CONNECTED,
  REFRESHED,
  NEEDS_REAUTH,
}

data class RecDiagnostics(
  val authHealth: SpotifyAuthHealth = SpotifyAuthHealth.DISCONNECTED,
  val lastTierUsed: String = "None",
  val lastSyncMs: Long = 0L,
  val lastShelfCount: Int = 0,
  val lastError: String? = null,
  val resolverHits: Int = 0,
  val resolverMisses: Int = 0,
  val resolverNegativeHits: Int = 0,
  val circuits: Map<String, RecommendationCircuitBreaker.EndpointStatus> = emptyMap(),
)

/**
 * Lightweight in-process telemetry store for Spotify recommendation health and fallback diagnostics.
 */
object SpotifyRecommendationDiagnostics {
  private val _state = MutableStateFlow(RecDiagnostics())
  val state: StateFlow<RecDiagnostics> = _state.asStateFlow()

  private val hits = AtomicInteger(0)
  private val misses = AtomicInteger(0)
  private val negHits = AtomicInteger(0)

  fun updateAuthHealth(health: SpotifyAuthHealth) {
    _state.update { it.copy(authHealth = health) }
  }

  fun recordRun(
    tierUsed: String,
    shelfCount: Int,
    lastError: String? = null,
    circuits: Map<String, RecommendationCircuitBreaker.EndpointStatus> = emptyMap(),
  ) {
    _state.update {
      it.copy(
        lastTierUsed = tierUsed,
        lastSyncMs = System.currentTimeMillis(),
        lastShelfCount = shelfCount,
        lastError = lastError,
        resolverHits = hits.get(),
        resolverMisses = misses.get(),
        resolverNegativeHits = negHits.get(),
        circuits = circuits,
      )
    }
  }

  fun recordResolverHit() {
    hits.incrementAndGet()
  }

  fun recordResolverMiss() {
    misses.incrementAndGet()
  }

  fun recordResolverNegativeHit() {
    negHits.incrementAndGet()
  }

  fun resetCounters() {
    hits.set(0)
    misses.set(0)
    negHits.set(0)
    _state.update {
      it.copy(resolverHits = 0, resolverMisses = 0, resolverNegativeHits = 0, lastError = null)
    }
  }
}
