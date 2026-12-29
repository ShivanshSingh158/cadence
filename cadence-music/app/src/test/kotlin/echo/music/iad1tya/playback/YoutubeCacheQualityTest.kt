package echo.music.iad1tya.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeCacheQualityTest {
  @Test
  fun sameTierKeepsCachedBytes() {
    assertFalse(MusicService.isYoutubeCacheStale("HIGH", "HIGH"))
  }

  @Test
  fun changedTierDropsCachedBytes() {
    assertTrue(MusicService.isYoutubeCacheStale("LOW", "HIGH"))
    assertTrue(MusicService.isYoutubeCacheStale("HIGH", "LOW"))
  }

  @Test
  fun bytesCachedBeforeTheTierWasRecordedAreDropped() {
    assertTrue(MusicService.isYoutubeCacheStale(null, "HIGH"))
  }

  @Test
  fun cacheVersionCompatiblePreservesCurrentSchemaAndLegacyVersionCodes() {
    assertTrue(MusicService.isCacheVersionCompatible(MusicService.CACHE_SCHEMA_VERSION, 1L))
    // Legacy BuildConfig.VERSION_CODE stamps (>= 100) survive migration without wiping cache.
    assertTrue(MusicService.isCacheVersionCompatible(210L, 1L))
    assertTrue(MusicService.isCacheVersionCompatible(190L, 1L))
    // Untagged entries or mismatched schema versions are rejected.
    assertFalse(MusicService.isCacheVersionCompatible(-1L, 1L))
    assertFalse(MusicService.isCacheVersionCompatible(0L, 1L))
    assertFalse(MusicService.isCacheVersionCompatible(1L, 2L))
  }
}
