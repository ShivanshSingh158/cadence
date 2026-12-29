package com.music.echo.spotify

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyIdempotencyTest {
  @Test
  fun duplicateKeyWithinTtlIsRejectedAndAllowedAfterClearOrExpiry() {
    val key = "test:add:playlist1:trackA,trackB"
    val t0 = 1_000_000L
    SpotifyTwoWaySyncManager.clearIdempotencyKey(key)

    assertTrue(SpotifyTwoWaySyncManager.claimIdempotencyKey(key, nowMs = t0))
    // Duplicate inside 30s TTL must be blocked
    assertFalse(SpotifyTwoWaySyncManager.claimIdempotencyKey(key, nowMs = t0 + 5_000L))
    // After clearing on failure, retry is immediately permitted
    SpotifyTwoWaySyncManager.clearIdempotencyKey(key)
    assertTrue(SpotifyTwoWaySyncManager.claimIdempotencyKey(key, nowMs = t0 + 6_000L))
    // After TTL elapses (> 30s), same key is permitted again
    assertTrue(SpotifyTwoWaySyncManager.claimIdempotencyKey(key, nowMs = t0 + 40_000L))

    SpotifyTwoWaySyncManager.clearIdempotencyKey(key)
  }
}
