package echo.music.iad1tya.musicflow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BestPartResolverTest {
  @Test
  fun shortTrackReturnsNull() {
    assertNull(BestPartResolver.resolveBestPart(durationMs = 20_000L))
  }

  @Test
  fun heatMapPeakTakesPrecedenceOverLyricsAndRatio() {
    val lyrics =
      """
      [00:10.00] First line of the opening verse
      [00:40.00] This is the catchy chorus hook line
      [00:45.00] We sing it loud under the city lights
      [01:20.00] Second verse keeps the story moving on
      [01:50.00] This is the catchy chorus hook line
      [01:55.00] We sing it loud under the city lights
      """.trimIndent()
    val result =
      BestPartResolver.resolveBestPart(
        durationMs = 200_000L,
        lyricsText = lyrics,
        heatMapPeakMs = 72_000L,
      )
    assertNotNull(result)
    assertEquals(BestPartWindow.Source.HEAT_MAP, result!!.source)
    assertEquals(72_000L, result.startMs)
    assertEquals(100_000L, result.endMs)
  }

  @Test
  fun detectsRepeatedSyncedChorusHook() {
    val lyrics =
      """
      [00:08.00] Walking down the empty street tonight
      [00:16.00] Looking at the shadows fade away
      [00:42.00] Dancing in the rain until the morning light
      [00:48.00] Nothing in the world can slow us down tonight
      [01:12.00] Another quiet verse begins right here
      [01:24.00] Waiting for the drop to come around
      [01:48.00] Dancing in the rain until the morning light
      [01:54.00] Nothing in the world can slow us down tonight
      """.trimIndent()
    val result =
      BestPartResolver.resolveBestPart(
        durationMs = 200_000L,
        lyricsText = lyrics,
      )
    assertNotNull(result)
    assertEquals(BestPartWindow.Source.LYRICS_CHORUS, result!!.source)
    assertEquals(42_000L, result.startMs)
  }

  @Test
  fun fallsBackToClampedRatioWithoutLyrics() {
    val result = BestPartResolver.resolveBestPart(durationMs = 180_000L)
    assertNotNull(result)
    assertEquals(BestPartWindow.Source.FALLBACK_RATIO, result!!.source)
    assertEquals(57_600L, result.startMs)
    assertEquals(85_600L, result.endMs)
  }
}
