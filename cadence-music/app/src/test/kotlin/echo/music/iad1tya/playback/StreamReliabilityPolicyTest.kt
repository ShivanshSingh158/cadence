package echo.music.iad1tya.playback

import echo.music.iad1tya.constants.AudioLoudnessPreset
import echo.music.iad1tya.constants.AudioQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamReliabilityPolicyTest {

  @Test
  fun sourceTagsDifferentiateProvidersCodecsAndQualities() {
    val ytHigh = StreamReliabilityPolicy.computeSourceTag(false, "audio/webm; codecs=\"opus\"", 160_000, AudioQuality.HIGH)
    val ytLow = StreamReliabilityPolicy.computeSourceTag(false, "audio/webm; codecs=\"opus\"", 64_000, AudioQuality.LOW)
    val saavn320 = StreamReliabilityPolicy.computeSourceTag(true, "audio/mp4", 320_000, explicitProviderTag = "saavn:aac320")
    val saavn160 = StreamReliabilityPolicy.computeSourceTag(true, "audio/mp4", 160_000, explicitProviderTag = "saavn:aac160")
    val addonFlac = StreamReliabilityPolicy.computeSourceTag(true, "audio/flac", 1411_000, explicitProviderTag = "addon:tidal")
    val navidrome = StreamReliabilityPolicy.computeSourceTag(true, "audio/flac", 1411_000, explicitProviderTag = "navidrome:flac")

    assertEquals("yt:opus:HIGH", ytHigh)
    assertEquals("yt:opus:LOW", ytLow)
    assertEquals("saavn:aac320", saavn320)
    assertEquals("saavn:aac160", saavn160)
    assertEquals("addon:tidal", addonFlac)
    assertEquals("navidrome:flac", navidrome)
    assertNotEquals(saavn320, addonFlac)
    assertNotEquals(ytHigh, ytLow)
    assertNotEquals(saavn320, saavn160)
  }

  @Test
  fun losslessTagDetectionMatchesFlacAndCloudButNotAac() {
    assertTrue(StreamReliabilityPolicy.isLosslessSourceTag("addon:flac"))
    assertTrue(StreamReliabilityPolicy.isLosslessSourceTag("navidrome:flac"))
    assertTrue(StreamReliabilityPolicy.isLosslessSourceTag("jellyfin:flac"))
    assertTrue(StreamReliabilityPolicy.isLosslessSourceTag("addon")) // legacy compatibility
    assertFalse(StreamReliabilityPolicy.isLosslessSourceTag("saavn:aac320"))
    assertFalse(StreamReliabilityPolicy.isLosslessSourceTag("yt:opus:HIGH"))
    assertFalse(StreamReliabilityPolicy.isLosslessSourceTag(null))
  }

  @Test
  fun brokenDownloadRequiresPinnedOfflineFlag() {
    assertFalse(StreamReliabilityPolicy.isBrokenDownloadCandidate(isPinnedOffline = false, hasDownloadSpans = true))
    assertFalse(StreamReliabilityPolicy.isBrokenDownloadCandidate(isPinnedOffline = true, hasDownloadSpans = false))
    assertTrue(StreamReliabilityPolicy.isBrokenDownloadCandidate(isPinnedOffline = true, hasDownloadSpans = true))
  }

  @Test
  fun bidirectionalNormalizationCutsHotMastersAndBoostsQuietOnesOnDefaultLoudPreset() {
    val presetOffset = AudioLoudnessPreset.LOUD.gainOffsetMb // +300 mB (+3 dB)

    // Hot YouTube master (+6 dB above -14 LUFS) is cut by -600 mB -> net -300 mB
    val hotYtGain =
      StreamReliabilityPolicy.computeNormalizedGainMb(
        loudnessDb = 6.0,
        normalizeAudio = true,
        presetOffsetMb = presetOffset,
        isUntaggedFallback = false,
      )
    assertEquals(-300, hotYtGain)

    // Very hot master (+10 dB) clamps normalization cut at -600 mB -> net -300 mB
    val extremeHotGain =
      StreamReliabilityPolicy.computeNormalizedGainMb(
        loudnessDb = 10.0,
        normalizeAudio = true,
        presetOffsetMb = presetOffset,
        isUntaggedFallback = false,
      )
    assertEquals(-300, extremeHotGain)

    // Quiet YouTube track (-7 dB below -14 LUFS) clamps boost at +600 mB -> net +900 mB
    val quietYtGain =
      StreamReliabilityPolicy.computeNormalizedGainMb(
        loudnessDb = -7.0,
        normalizeAudio = true,
        presetOffsetMb = presetOffset,
        isUntaggedFallback = false,
      )
    assertEquals(900, quietYtGain)

    // Untagged JioSaavn/fallback stream receives conservative -1.5 dB (-150 mB) offset -> net +150 mB
    val untaggedFallbackGain =
      StreamReliabilityPolicy.computeNormalizedGainMb(
        loudnessDb = null,
        normalizeAudio = true,
        presetOffsetMb = presetOffset,
        isUntaggedFallback = true,
      )
    assertEquals(150, untaggedFallbackGain)

    // Normalization disabled applies only preset offset
    val disabledGain =
      StreamReliabilityPolicy.computeNormalizedGainMb(
        loudnessDb = 8.0,
        normalizeAudio = false,
        presetOffsetMb = presetOffset,
        isUntaggedFallback = false,
      )
    assertEquals(300, disabledGain)
  }

  @Test
  fun formatMergePreservesExistingYouTubeLoudnessAndTrackingOnFallback() {
    assertEquals("https://yt/tracking", StreamReliabilityPolicy.resolveMergedPlaybackUrl(null, "https://yt/tracking"))
    assertEquals("https://yt/new", StreamReliabilityPolicy.resolveMergedPlaybackUrl("https://yt/new", "https://yt/tracking"))
    assertEquals(-4.2, StreamReliabilityPolicy.resolveMergedLoudness(true, null, -4.2)!!, 0.001)
    assertEquals(1.5, StreamReliabilityPolicy.resolveMergedLoudness(true, 1.5, -4.2)!!, 0.001)
    assertNull(StreamReliabilityPolicy.resolveMergedLoudness(false, null, -4.2))
  }
}
