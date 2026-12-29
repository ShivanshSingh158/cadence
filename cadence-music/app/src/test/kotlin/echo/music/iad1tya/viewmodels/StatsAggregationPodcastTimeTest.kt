package echo.music.iad1tya.viewmodels

import org.junit.Assert.assertEquals
import org.junit.Test

class StatsAggregationPodcastTimeTest {
  private fun event(
    id: String,
    title: String,
    artist: String,
    playTimeMs: Long,
  ) = StatEventInput(
    songId = id,
    title = title,
    artistLabel = artist,
    thumbnailUrl = null,
    playTimeMs = playTimeMs,
    isVideo = false,
    durationSec = 3600,
    artists = listOf(StatArtistInput("ar_$artist", artist, null)),
  )

  @Test
  fun podcastsRankByTotalTimeListenedWhileMusicRanksByPlayCount() {
    val events =
      listOf(
        // Played 3 times, 15m total (short clips)
        event("ep_short", "Quick Ep", "Show A", 5 * 60_000L),
        event("ep_short", "Quick Ep", "Show A", 5 * 60_000L),
        event("ep_short", "Quick Ep", "Show A", 5 * 60_000L),
        // Played 1 time, 2h total
        event("ep_long", "Deep Dive Ep", "Show B", 120 * 60_000L),
      )

    val musicRanked = StatsAggregation.aggregateTopSongs(events, sortByTimeListened = false)
    assertEquals("ep_short", musicRanked.first().id)

    val podcastRanked = StatsAggregation.aggregateTopSongs(events, sortByTimeListened = true)
    assertEquals("ep_long", podcastRanked.first().id)
    assertEquals(120 * 60_000L, podcastRanked.first().timeListened)

    val showsRanked = StatsAggregation.aggregateTopArtists(events, sortByTimeListened = true)
    assertEquals("Show B", showsRanked.first().name)
    assertEquals(120 * 60_000L, showsRanked.first().timeListenedMs)

    assertEquals(3, StatsAggregation.PREVIEW_LIMIT)
    assertEquals(10, StatsAggregation.TOP_LIMIT)
  }
}
