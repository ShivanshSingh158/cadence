package echo.music.iad1tya.podcast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveAbrPolicyTest {

  private fun track(itag: Int, height: Int, mime: String = "video/mp4", codecs: String = "avc1.64001f") =
    VideoTrackOption(
      label = "${height}p",
      height = height,
      videoUrl = "https://example.com/$itag",
      isMuxed = false,
      videoMimeType = mime,
      codecs = codecs,
      itag = itag,
    )

  @Test
  fun estimateInitialBitrateUsesPersistedEmaWhenHealthy() {
    val bps =
      AdaptiveAbrPolicy.estimateInitialBitrateBps(
        networkClass = AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED,
        persistedEmaBps = 9_500_000L,
        linkDownstreamKbps = 150_000,
      )
    assertEquals(9_500_000L, bps)
  }

  @Test
  fun estimateInitialBitrateFallsBackToScaledLinkSpeed() {
    val bps =
      AdaptiveAbrPolicy.estimateInitialBitrateBps(
        networkClass = AdaptiveAbrPolicy.NetworkClass.CELLULAR_FAST,
        persistedEmaBps = 0L,
        linkDownstreamKbps = 20_000,
      )
    assertEquals(7_000_000L, bps)
  }

  @Test
  fun selectStartupMaxHeightClampsProperly() {
    assertEquals(
      720,
      AdaptiveAbrPolicy.selectStartupMaxHeight(
        AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED,
        12_000_000L,
        1080,
      ),
    )
    assertEquals(
      480,
      AdaptiveAbrPolicy.selectStartupMaxHeight(
        AdaptiveAbrPolicy.NetworkClass.CELLULAR_FAST,
        4_500_000L,
        1080,
      ),
    )
    assertEquals(
      360,
      AdaptiveAbrPolicy.selectStartupMaxHeight(
        AdaptiveAbrPolicy.NetworkClass.DATA_SAVER,
        12_000_000L,
        1080,
      ),
    )
  }

  @Test
  fun updateEmaBitrateSmoothsTransitions() {
    val next = AdaptiveAbrPolicy.updateEmaBitrateBps(10_000_000L, 4_000_000L)
    assertEquals(7_900_000L, next)
  }

  @Test
  fun selectStartupPrewarmTrackMatchesNetworkCapAndSkips240p() {
    val ladder = listOf(track(133, 240), track(134, 360), track(135, 480), track(136, 720), track(137, 1080))
    val wifiPick =
      AdaptiveAbrPolicy.selectStartupPrewarmTrack(
        videoTracks = ladder,
        networkClass = AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED,
        estimatedBitrateBps = 12_000_000L,
      )
    assertEquals(720, wifiPick?.height)

    val cellPick =
      AdaptiveAbrPolicy.selectStartupPrewarmTrack(
        videoTracks = ladder,
        networkClass = AdaptiveAbrPolicy.NetworkClass.CELLULAR_FAST,
        estimatedBitrateBps = 4_500_000L,
      )
    assertEquals(480, cellPick?.height)
    assertNull(AdaptiveAbrPolicy.selectStartupPrewarmTrack(emptyList(), AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED, 10_000_000L))
  }

  @Test
  fun filterRetryTracksExcludesBlacklistedItagsAndPrefersH264() {
    val ladder =
      listOf(
        track(243, 360, mime = "video/webm", codecs = "vp9"),
        track(134, 360, mime = "video/mp4", codecs = "avc1.4d401e"),
        track(135, 480, mime = "video/mp4", codecs = "avc1.4d401f"),
      )
    val filtered =
      AdaptiveAbrPolicy.filterRetryVideoTracks(
        videoTracks = ladder,
        excludedItags = setOf(134),
        preferH264Only = true,
      )
    assertEquals(listOf(135), filtered.map { it.itag })
    assertTrue(filtered.all { it.videoMimeType == "video/mp4" })
  }

  @Test
  fun computeRetryMinHeightStepsUpAboveFailedLowRungs() {
    val ladder = listOf(track(134, 360), track(135, 480), track(136, 720))
    assertEquals(480, AdaptiveAbrPolicy.computeRetryMinHeight(ladder, setOf(360)))
    assertEquals(720, AdaptiveAbrPolicy.computeRetryMinHeight(ladder, setOf(360, 480)))
  }
}
