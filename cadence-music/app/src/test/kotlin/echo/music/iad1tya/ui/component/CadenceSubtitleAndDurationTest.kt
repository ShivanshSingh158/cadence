package echo.music.iad1tya.ui.component

import echo.music.iad1tya.utils.formatEpisodeDuration
import org.junit.Assert.assertEquals
import org.junit.Test

class CadenceSubtitleAndDurationTest {

  @Test
  fun normalizesFourPartDaysDurationToHours() {
    assertEquals("25:03:33", formatEpisodeDuration("1:01:03:33", compact = false))
    assertEquals("25h 3m", formatEpisodeDuration("1:01:03:33", compact = true))
    assertEquals("25:03:33", formatEpisodeDuration(90_213_000L, compact = false))
    assertEquals("25h 3m", formatEpisodeDuration(90_213_000L, compact = true))
  }

  @Test
  fun dropsDuplicateTitleAndNoisyPlaylistSegments() {
    assertEquals(
      "Podcast",
      CadenceSubtitleFormatter.format("Podcast", "My Show", rowTitle = "My Show"),
    )
    assertEquals(
      "Playlist • YouTube Music",
      CadenceSubtitleFormatter.format("Playlist", "Playlist, • , YouTube Music", rowTitle = "Chill Mix"),
    )
  }

  @Test
  fun stripsTopicAndPipePodcastWrappers() {
    assertEquals(
      "Song • Arijit Singh",
      CadenceSubtitleFormatter.format("Song", "Arijit Singh - Topic", rowTitle = "Kesariya"),
    )
    assertEquals(
      "Episode • News Pinch • 1:02:03",
      CadenceSubtitleFormatter.format(
        "Episode",
        "Pinch Podcast | News Pinch",
        "1:02:03",
        rowTitle = "Court Stories",
      ),
    )
  }
}
