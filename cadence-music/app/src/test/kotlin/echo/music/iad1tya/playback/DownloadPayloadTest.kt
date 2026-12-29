package echo.music.iad1tya.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPayloadTest {
  @Test
  fun encodesAndDecodesFullMetadataPayload() {
    val payload =
      DownloadTrackPayload(
        title = "Alfaaz",
        artist = "Hamza Malik, Zain Zohaib",
        durationSec = 184,
        thumbnailUrl = "https://example.com/art.jpg",
        albumName = "Alfaaz",
        explicit = true,
        isAuto = false,
      )
    val bytes = DownloadUtil.encodePayload(payload)
    val decoded = DownloadUtil.decodePayload(bytes)
    assertEquals("Alfaaz", decoded.title)
    assertEquals("Hamza Malik, Zain Zohaib", decoded.artist)
    assertEquals(184, decoded.durationSec)
    assertEquals("https://example.com/art.jpg", decoded.thumbnailUrl)
    assertEquals("Alfaaz", decoded.albumName)
    assertTrue(decoded.explicit)
    assertFalse(decoded.isAuto)
  }

  @Test
  fun decodesLegacyPlainTextAndAutoDownloadPrefix() {
    val legacy = DownloadUtil.decodePayload("Main Jahaan Rahoon".toByteArray(Charsets.UTF_8))
    assertEquals("Main Jahaan Rahoon", legacy.title)
    assertFalse(legacy.isAuto)

    val auto = DownloadUtil.decodePayload(DownloadUtil.autoDownloadData("Pee Loon"))
    assertEquals("Pee Loon", auto.title)
    assertTrue(auto.isAuto)

    val empty = DownloadUtil.decodePayload(ByteArray(0))
    assertEquals("Unknown", empty.title)
  }

  @Test
  fun computeAggregateCountsPinnedAsCompletedWithoutReDownloading() {
    val agg =
      DownloadUtil.computeAggregate(
        songIds = listOf("a", "b", "c"),
        downloads = emptyMap(),
        pinnedIds = setOf("a", "b"),
        hasActiveJob = true,
      )
    assertEquals(CollectionDownloadStatus.PARTIAL_OR_FAILED, agg.status)
    assertEquals(2, agg.completedCount)
    assertEquals(3, agg.totalCount)

    val done =
      DownloadUtil.computeAggregate(
        songIds = listOf("a", "b"),
        downloads = emptyMap(),
        pinnedIds = setOf("a", "b"),
      )
    assertEquals(CollectionDownloadStatus.COMPLETED, done.status)
    assertEquals(1f, done.progressFraction, 0.001f)
  }

  @Test
  fun computeAggregateMarksCompletedWhenOnlyUnavailableTracksRemain() {
    val agg =
      DownloadUtil.computeAggregate(
        songIds = listOf("a", "b", "c"),
        downloads = emptyMap(),
        pinnedIds = setOf("a", "b", "c"),
        unavailableCount = 1,
      )
    assertEquals(CollectionDownloadStatus.COMPLETED, agg.status)
    assertEquals(3, agg.completedCount)
    assertEquals(1, agg.unavailableCount)
    assertEquals(4, agg.totalCount)
    assertEquals(0.75f, agg.progressFraction, 0.001f)
  }

  @Test
  fun computeAggregateShowsIdleWhenZeroSongsMatchedAndUnavailableOnly() {
    val agg =
      DownloadUtil.computeAggregate(
        songIds = emptyList(),
        downloads = emptyMap(),
        unavailableCount = 2,
      )
    assertEquals(CollectionDownloadStatus.IDLE, agg.status)
    assertEquals(2, agg.unavailableCount)
  }
}
