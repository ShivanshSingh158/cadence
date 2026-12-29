package echo.music.iad1tya.podcast

import echo.music.iad1tya.utils.formatCompactDuration
import echo.music.iad1tya.utils.makeTimeString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastFullStackFixesTest {

  @Test
  fun makeTimeStringFormatsOver24HoursWithoutDayColon() {
    val twentyFiveHoursMs = ((25L * 3600L) + (3L * 60L) + 33L) * 1000L
    assertEquals("25:03:33", makeTimeString(twentyFiveHoursMs))

    val fiftyMinMs = ((50L * 60L) + 14L) * 1000L
    assertEquals("50:14", makeTimeString(fiftyMinMs))

    val oneHourNineMs = (3600L + 19L * 60L) * 1000L
    assertEquals("1:19:00", makeTimeString(oneHourNineMs))
  }

  @Test
  fun formatCompactDurationRendersCleanHoursAndMinutes() {
    val twentyFiveHoursMs = ((25L * 3600L) + (3L * 60L)) * 1000L
    assertEquals("25h 3m", formatCompactDuration(twentyFiveHoursMs))

    val twoHoursMs = 2L * 3600L * 1000L
    assertEquals("2h", formatCompactDuration(twoHoursMs))

    val fortyTwoMinMs = 42L * 60L * 1000L
    assertEquals("42m", formatCompactDuration(fortyTwoMinMs))
  }

  @Test
  fun sanitizeChannelNameStripsRedundantPodcastWrappers() {
    assertEquals(
      "News Pinch",
      VerifiedChannelResolver.sanitizeChannelName("Pinch Podcast | News Pinch"),
    )
    assertEquals(
      "The Deshbhakt",
      VerifiedChannelResolver.sanitizeChannelName("Economy & Your Finance", ownerChannelName = "The Deshbhakt"),
    )
    assertEquals(
      "Think School",
      VerifiedChannelResolver.sanitizeChannelName("Think School | Official Podcast"),
    )
    assertEquals(
      "Raj Shamani",
      VerifiedChannelResolver.sanitizeChannelName("Podcast | Raj Shamani"),
    )
  }

  @Test
  fun verifiedChannelCanonicalIdCheckRejectsPlaylistAndBlankIds() {
    val valid = VerifiedChannel("vid1", "UC1234567890123456789012", "The Deshbhakt", null)
    val badPlaylist = VerifiedChannel("vid2", "MPSPPL123456789012345", "Stories", null)
    assertTrue(valid.isCanonicalChannelId)
    assertFalse(badPlaylist.isCanonicalChannelId)
  }

  @Test
  fun lipSyncSpeedNudgeCorrectsModerateDriftWithoutMicroSeeks() {
    val speedUp = echo.music.iad1tya.ui.player.podcast.computeSyncedVideoSpeed(1.0f, 300L)
    assertEquals(1.03f, speedUp, 0.001f)

    val slowDown = echo.music.iad1tya.ui.player.podcast.computeSyncedVideoSpeed(1.0f, -300L)
    assertEquals(0.97f, slowDown, 0.001f)

    val exact = echo.music.iad1tya.ui.player.podcast.computeSyncedVideoSpeed(1.5f, 80L)
    assertEquals(1.5f, exact, 0.001f)
  }
}
