package echo.music.iad1tya.playback

import echo.music.iad1tya.models.SponsorBlockSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SponsorBlockSkipOnceTest {
  @Test
  fun skipsSegmentOnlyOnceToPreventSeekBackLoop() {
    val segments =
      TrackSponsorBlockSegments(
        videoId = "abc123",
        segments =
          listOf(
            SponsorBlockSegment(
              segment = listOf(10f, 25f),
              UUID = "u1",
              category = "music_offtopic",
              actionType = "skip",
              locked = 0,
              votes = 5,
              description = "",
            ),
          ),
      )

    val skipped = mutableSetOf<String>()
    val first = findNextSponsorBlockSkip(segments, "abc123", 12_000L, skipped)
    assertNotNull(first)
    assertEquals(25_000L, first!!.targetMs)

    skipped.add(first.key)
    // User manually seeks back to 12s (or player buffers briefly at 12s) -> must NOT loop!
    val second = findNextSponsorBlockSkip(segments, "abc123", 12_000L, skipped)
    assertNull(second)
  }

  @Test
  fun ignoresSegmentsForDifferentVideoId() {
    val segments =
      TrackSponsorBlockSegments(
        videoId = "abc123",
        segments =
          listOf(
            SponsorBlockSegment(
              segment = listOf(0f, 15f),
              UUID = "u2",
              category = "intro",
              actionType = "skip",
              locked = 0,
              votes = 3,
              description = "",
            ),
          ),
      )
    assertNull(findNextSponsorBlockSkip(segments, "other999", 5_000L))
  }
}
