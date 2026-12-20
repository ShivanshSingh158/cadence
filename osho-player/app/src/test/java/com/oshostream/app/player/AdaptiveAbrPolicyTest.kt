package com.oshostream.app.player

import com.oshostream.app.data.remote.VideoTrackOption
import com.oshostream.app.data.remote.YouTubeStreamResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveAbrPolicyTest {

  private fun track(
    itag: Int,
    height: Int,
    mime: String = "video/webm",
    codecs: String = "vp9",
    bps: Int = height * 2_500,
  ) =
    VideoTrackOption(
      itag = itag,
      resolutionLabel = "${height}p",
      width = (height * 16) / 9,
      height = height,
      fps = 30,
      bitrateBps = bps,
      mimeType = mime,
      codecs = codecs,
      streamUrl = "https://rr1.googlevideo.com/videoplayback?itag=$itag",
      initStart = 0,
      initEnd = 700,
      indexStart = 701,
      indexEnd = 2000,
      durationMs = 120_000L,
    )

  @Test
  fun selectBestVideoTracks_drops240pByDefault_andKeepsItForDataSaver() {
    val ladder =
      listOf(
        track(278, 240),
        track(243, 360),
        track(244, 480),
        track(247, 720),
        track(248, 1080),
      )

    val normal = YouTubeStreamResolver.selectBestVideoTracks(ladder, include240p = false)
    assertFalse(normal.any { it.height == 240 })
    assertEquals(listOf(360, 480, 720, 1080), normal.map { it.height })

    val saver = YouTubeStreamResolver.selectBestVideoTracks(ladder, include240p = true)
    assertTrue(saver.any { it.height == 240 })
  }

  @Test
  fun estimateInitialBitrate_usesPersistedEmaThenLinkSpeedThenNetworkDefault() {
    val fromEma =
      AdaptiveAbrPolicy.estimateInitialBitrateBps(
        networkClass = AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED,
        persistedEmaBps = 18_500_000L,
        linkDownstreamKbps = 100_000,
      )
    assertEquals(18_500_000L, fromEma)

    val fromLink =
      AdaptiveAbrPolicy.estimateInitialBitrateBps(
        networkClass = AdaptiveAbrPolicy.NetworkClass.CELLULAR_FAST,
        persistedEmaBps = 0L,
        linkDownstreamKbps = 20_000, // 20 Mbps * 0.35 = 7 Mbps
      )
    assertEquals(7_000_000L, fromLink)

    val fromSaver =
      AdaptiveAbrPolicy.estimateInitialBitrateBps(
        networkClass = AdaptiveAbrPolicy.NetworkClass.DATA_SAVER,
        persistedEmaBps = 15_000_000L,
        linkDownstreamKbps = 100_000,
      )
    assertEquals(2_000_000L, fromSaver)
  }

  @Test
  fun selectStartupMaxHeight_picksSmartRungByBandwidth() {
    assertEquals(
      720,
      AdaptiveAbrPolicy.selectStartupMaxHeight(
        AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED,
        14_000_000L,
        userCapHeight = 0,
      ),
    )
    assertEquals(
      480,
      AdaptiveAbrPolicy.selectStartupMaxHeight(
        AdaptiveAbrPolicy.NetworkClass.CELLULAR_FAST,
        4_500_000L,
        userCapHeight = 0,
      ),
    )
    assertEquals(
      360,
      AdaptiveAbrPolicy.selectStartupMaxHeight(
        AdaptiveAbrPolicy.NetworkClass.CELLULAR_SLOW,
        1_100_000L,
        userCapHeight = 0,
      ),
    )
    assertEquals(
      360,
      AdaptiveAbrPolicy.selectStartupMaxHeight(
        AdaptiveAbrPolicy.NetworkClass.DATA_SAVER,
        12_000_000L,
        userCapHeight = 1080,
      ),
    )
  }

  @Test
  fun selectStartupPrewarmTrack_matchesTargetRungInsteadOf240p() {
    val ladder = listOf(track(278, 240), track(243, 360), track(244, 480), track(247, 720), track(248, 1080))
    val wifiWarm =
      AdaptiveAbrPolicy.selectStartupPrewarmTrack(
        ladder,
        AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED,
        14_000_000L,
      )
    assertNotNull(wifiWarm)
    assertEquals(720, wifiWarm!!.height)

    val cellWarm =
      AdaptiveAbrPolicy.selectStartupPrewarmTrack(
        ladder,
        AdaptiveAbrPolicy.NetworkClass.CELLULAR_FAST,
        4_000_000L,
      )
    assertEquals(480, cellWarm!!.height)
  }

  @Test
  fun filterRetryVideoTracks_excludesBrokenItagAndSwitchesToH264() {
    val mixed =
      listOf(
        track(278, 240, "video/webm", "vp9"),
        track(243, 360, "video/webm", "vp9"),
        track(248, 1080, "video/webm", "vp9"),
        track(134, 360, "video/mp4", "avc1.4d401e"),
        track(135, 480, "video/mp4", "avc1.4d401f"),
        track(137, 1080, "video/mp4", "avc1.640028"),
      )

    val step1 =
      AdaptiveAbrPolicy.filterRetryVideoTracks(
        mixed,
        excludedItags = setOf(278, 243),
        preferH264Only = false,
      )
    assertFalse(step1.any { it.itag == 278 || it.itag == 243 })

    val h264Fallback =
      AdaptiveAbrPolicy.filterRetryVideoTracks(
        mixed,
        excludedItags = setOf(278),
        preferH264Only = true,
      )
    assertEquals(listOf(360, 480, 1080), h264Fallback.map { it.height })
    assertTrue(h264Fallback.all { it.mimeType == "video/mp4" })
  }

  @Test
  fun computeRetryMinHeight_stepsUpAboveFailedLowRung() {
    val ladder = listOf(track(243, 360), track(244, 480), track(247, 720), track(248, 1080))
    assertEquals(480, AdaptiveAbrPolicy.computeRetryMinHeight(ladder, setOf(240, 360)))
    assertEquals(720, AdaptiveAbrPolicy.computeRetryMinHeight(ladder, setOf(360, 480)))
    assertEquals(0, AdaptiveAbrPolicy.computeRetryMinHeight(ladder, setOf(1080)))
  }

  @Test
  fun updateEmaBitrateBps_smoothlyBlendsAndClampsSamples() {
    val ema1 = AdaptiveAbrPolicy.updateEmaBitrateBps(0L, 10_000_000L)
    assertEquals(10_000_000L, ema1)

    val ema2 = AdaptiveAbrPolicy.updateEmaBitrateBps(ema1, 20_000_000L)
    assertEquals(13_500_000L, ema2)

    val clamped = AdaptiveAbrPolicy.updateEmaBitrateBps(10_000_000L, 999_000_000L)
    assertEquals(24_000_000L, clamped) // 10M * 0.65 + 50M * 0.35
  }
}
