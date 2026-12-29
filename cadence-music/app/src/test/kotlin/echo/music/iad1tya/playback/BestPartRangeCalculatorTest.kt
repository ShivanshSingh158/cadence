package echo.music.iad1tya.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BestPartRangeCalculatorTest {
  @Test
  fun webmIncludesHeaderTrailingCuesAndHookWithinCap() {
    val totalSize = 4L * 1024L * 1024L
    val ranges =
      BestPartRangeCalculator.planRanges(
        url = "https://example.googlevideo.com/videoplayback",
        mimeType = "audio/webm",
        contentLength = totalSize,
        durationMs = 200_000L,
        bitrateBps = 160_000,
        windowStartMs = 60_000L,
        windowEndMs = 88_000L,
      )
    assertTrue(ranges.isNotEmpty())
    assertEquals(0L, ranges.first().start)
    assertTrue(ranges.any { it.endExclusive == totalSize })
    assertTrue(ranges.sumOf { it.length } <= BestPartRangeCalculator.MAX_PREFETCH_BYTES_PER_SONG)
  }

  @Test
  fun dashUsesExplicitInitAndIndexRangesAndCoalescesAdjacent() {
    val ranges =
      BestPartRangeCalculator.planRanges(
        url = "https://example.googlevideo.com/videoplayback",
        mimeType = "audio/mp4",
        contentLength = 5_000_000L,
        durationMs = 200_000L,
        bitrateBps = 128_000,
        initRangeEnd = 700L,
        indexRangeStart = 701L,
        indexRangeEnd = 1_500L,
        windowStartMs = 50_000L,
        windowEndMs = 78_000L,
      )
    assertEquals(2, ranges.size)
    assertEquals(0L, ranges[0].start)
    assertEquals(1_501L, ranges[0].length)
    assertTrue(ranges.sumOf { it.length } <= BestPartRangeCalculator.MAX_PREFETCH_BYTES_PER_SONG)
  }

  @Test
  fun skipsHlsManifestStreams() {
    val ranges =
      BestPartRangeCalculator.planRanges(
        url = "https://cdn.example.com/master.m3u8",
        mimeType = "application/x-mpegURL",
        contentLength = null,
        durationMs = 180_000L,
        bitrateBps = 128_000,
        windowStartMs = 40_000L,
        windowEndMs = 68_000L,
      )
    assertTrue(ranges.isEmpty())
  }

  @Test
  fun enforcesHardOnePointFiveMbCapEvenWithHugeBitrate() {
    val ranges =
      BestPartRangeCalculator.planRanges(
        url = "https://example.googlevideo.com/audio",
        mimeType = "audio/mp4",
        contentLength = 50_000_000L,
        durationMs = 180_000L,
        bitrateBps = 1_411_000,
        windowStartMs = 40_000L,
        windowEndMs = 68_000L,
      )
    assertTrue(ranges.sumOf { it.length } <= BestPartRangeCalculator.MAX_PREFETCH_BYTES_PER_SONG)
  }
}
