package echo.music.iad1tya.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadAggregateTest {

  @Test
  fun partialCachedSongsWithoutActiveJobStayIdle() {
    val agg =
      DownloadUtil.computeAggregate(
        songIds = (1..33).map { "s$it" },
        downloads = emptyMap(),
        pinnedIds = (1..5).map { "s$it" }.toSet(),
        isPreparing = false,
        hasActiveJob = false,
        expectedTotalCount = 50,
      )
    assertEquals(CollectionDownloadStatus.IDLE, agg.status)
    assertEquals(5, agg.completedCount)
    assertEquals(50, agg.totalCount)
    assertEquals(45, agg.remainingCount)
  }

  @Test
  fun partialCachedSongsWithActiveJobShowRemainingNotZeroFailed() {
    val agg =
      DownloadUtil.computeAggregate(
        songIds = (1..33).map { "s$it" },
        downloads = emptyMap(),
        pinnedIds = (1..5).map { "s$it" }.toSet(),
        isPreparing = false,
        hasActiveJob = true,
        expectedTotalCount = 50,
      )
    assertEquals(CollectionDownloadStatus.PARTIAL_OR_FAILED, agg.status)
    assertEquals(5, agg.completedCount)
    assertEquals(0, agg.failedCount)
    assertEquals(45, agg.remainingCount)
    assertEquals(50, agg.totalCount)
  }

  @Test
  fun preparingSpotifyPlaylistTracksExactMatchedOfExpectedTotal() {
    val agg =
      DownloadUtil.computeAggregate(
        songIds = (1..10).map { "s$it" },
        downloads = emptyMap(),
        pinnedIds = emptySet(),
        isPreparing = true,
        unavailableCount = 2,
        hasActiveJob = true,
        expectedTotalCount = 50,
        matchedCount = 12,
      )
    assertEquals(CollectionDownloadStatus.PREPARING, agg.status)
    assertEquals(12, agg.matchedCount)
    assertEquals(50, agg.totalCount)
    assertEquals(2, agg.unavailableCount)
  }

  @Test
  fun completedAllPlayableSongsWithUnavailableTurnsSolidGreen() {
    val ids = (1..48).map { "s$it" }
    val agg =
      DownloadUtil.computeAggregate(
        songIds = ids,
        downloads = emptyMap(),
        pinnedIds = ids.toSet(),
        isPreparing = false,
        unavailableCount = 2,
        hasActiveJob = false,
        expectedTotalCount = 50,
      )
    assertEquals(CollectionDownloadStatus.COMPLETED, agg.status)
    assertEquals(48, agg.completedCount)
    assertEquals(2, agg.unavailableCount)
    assertEquals(50, agg.totalCount)
  }
}
