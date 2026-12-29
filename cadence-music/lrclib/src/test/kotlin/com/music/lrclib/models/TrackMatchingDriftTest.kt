package com.music.lrclib.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackMatchingDriftTest {
  @Test
  fun rejectsUnrelatedSongWithSameDuration() {
    val wrong =
      Track(
        id = 1,
        trackName = "Completely Different Song",
        artistName = "Other Artist",
        duration = 180.0,
        plainLyrics = "wrong lyrics",
        syncedLyrics = "[00:01.00] wrong",
      )
    val match = listOf(wrong).bestMatchingFor(duration = 181, trackName = "Saibo", artistName = "Shreya Ghoshal")
    assertNull(match)
  }

  @Test
  fun acceptsMatchingTitleAndArtistWithin5Seconds() {
    val right =
      Track(
        id = 2,
        trackName = "Saibo",
        artistName = "Shreya Ghoshal, Tochi Raina",
        duration = 194.0,
        plainLyrics = "right lyrics",
        syncedLyrics = "[00:01.00] right",
      )
    val match = listOf(right).bestMatchingFor(duration = 192, trackName = "Saibo", artistName = "Shreya Ghoshal")
    assertEquals(2, match?.id)
  }
}
