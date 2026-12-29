package echo.music.iad1tya.viewmodels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsAggregationTest {

  private fun event(
    songId: String,
    title: String = songId,
    artists: List<StatArtistInput> = listOf(StatArtistInput("a1", "Artist One", null)),
    playTimeMs: Long = 180_000L,
    thumb: String? = null,
    durationSec: Int = 200,
  ) =
    StatEventInput(
      songId = songId,
      title = title,
      artistLabel = artists.joinToString(", ") { it.name },
      thumbnailUrl = thumb,
      playTimeMs = playTimeMs,
      isVideo = false,
      durationSec = durationSec,
      artists = artists,
    )

  @Test
  fun songsRankByPlayCountFirstThenTime() {
    val events =
      listOf(
        event("long_once", playTimeMs = 1_200_000L),
        event("short_three", playTimeMs = 60_000L),
        event("short_three", playTimeMs = 60_000L),
        event("short_three", playTimeMs = 60_000L),
        event("mid_two", playTimeMs = 180_000L),
        event("mid_two", playTimeMs = 180_000L),
      )

    val top = StatsAggregation.aggregateTopSongs(events, limit = 10)
    assertEquals(listOf("short_three", "mid_two", "long_once"), top.map { it.id })
    assertEquals(3, top.first().songCountListened)
  }

  @Test
  fun duplicateArtistsAcrossDifferentIdsMergeWithoutDoubleCounting() {
    val events =
      listOf(
        event(
          "s1",
          artists =
            listOf(
              StatArtistInput("UC_1", "Karan Aujla", null),
              StatArtistInput("UC_2", "karan  aujla ", "https://img/artist.jpg"),
            ),
        ),
        event(
          "s2",
          artists = listOf(StatArtistInput("UC_2", "Karan Aujla", "https://img/artist.jpg")),
        ),
        event(
          "s3",
          artists = listOf(StatArtistInput("UC_2", "Karan Aujla", null)),
        ),
      )

    val artists = StatsAggregation.aggregateTopArtists(events, limit = 10)
    assertEquals(1, artists.size)
    assertEquals("UC_2", artists.first().id)
    assertEquals(3, artists.first().playCount)
    assertEquals("https://img/artist.jpg", artists.first().thumbnailUrl)
  }

  @Test
  fun topListsAreStrictlyCappedAtTen() {
    val events =
      (1..25).flatMap { idx ->
        List(if (idx == 1) 5 else 1) {
          event(
            songId = "song_$idx",
            artists = listOf(StatArtistInput("artist_$idx", "Artist $idx", null)),
          )
        }
      }

    assertEquals(10, StatsAggregation.aggregateTopSongs(events, limit = StatsAggregation.TOP_LIMIT).size)
    assertEquals(10, StatsAggregation.aggregateTopArtists(events, limit = StatsAggregation.TOP_LIMIT).size)
  }

  @Test
  fun podcastDetectionSeparatesLongOrKnownEpisodes() {
    assertTrue(
      StatsAggregation.isPodcast("ep1", "Morning Talk", "Host", 600, setOf("ep1")),
    )
    assertTrue(
      StatsAggregation.isPodcast("ep2", "Deep Dive", "Creator", 25 * 60, emptySet()),
    )
    assertFalse(
      StatsAggregation.isPodcast("song1", "Tauba Tauba", "Karan Aujla", 210, emptySet()),
    )
  }

  @Test
  fun rankTrendsComputeUpDownSameAndNew() {
    val trends =
      StatsAggregation.computeTrends(
        currentIds = listOf("b", "a", "d"),
        previousIds = listOf("a", "b", "c"),
      )
    assertEquals(StatsRankTrend.Up(1), trends["b"])
    assertEquals(StatsRankTrend.Down(1), trends["a"])
    assertEquals(StatsRankTrend.New, trends["d"])
  }
}
