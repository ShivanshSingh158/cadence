package com.music.echo.playback

import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.playback.StreamingTelemetry
import echo.music.iad1tya.podcast.AdaptiveAbrPolicy
import java.net.SocketException
import java.net.SocketTimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamingResilienceTest {

  @Test
  fun parseTotalLengthFromContentRangeHandles206And416() {
    assertEquals(
      4_194_304L,
      ChunkedDataSource.parseTotalLengthFromHeaders(
        mapOf("Content-Range" to listOf("bytes 0-524287/4194304")),
      ),
    )
    assertEquals(
      1_234_567L,
      ChunkedDataSource.parseTotalLengthFromHeaders(
        mapOf("content-range" to listOf("bytes */1234567")),
      ),
    )
    assertNull(ChunkedDataSource.parseTotalLengthFromHeaders(emptyMap()))
    assertNull(ChunkedDataSource.parseTotalLengthFromHeaders(mapOf("Content-Range" to listOf("bytes 0-100/*"))))
  }

  @Test
  fun isRetryableIoErrorSeparatesTransientFromPermanentRefusals() {
    assertTrue(ChunkedDataSource.isRetryableIoError(SocketException("reset")))
    assertTrue(ChunkedDataSource.isRetryableIoError(SocketTimeoutException("timeout")))
    assertTrue(ChunkedDataSource.isRetryableHttpStatus(500))
    assertTrue(ChunkedDataSource.isRetryableHttpStatus(502))
    assertTrue(ChunkedDataSource.isRetryableHttpStatus(504))
    assertFalse(ChunkedDataSource.isRetryableHttpStatus(403))
    assertFalse(ChunkedDataSource.isRetryableHttpStatus(416))
  }

  @Test
  fun podcastAheadBytesBounds3MinNormalAnd90sSaver() {
    val normal128 = ProgressiveTrackBufferer.computePodcastAheadBytes(128_000, isMeteredOrSaver = false)
    assertEquals(16_000L * 180L, normal128) // 2.88 MB for 3 min at 128 kbps

    val saver128 = ProgressiveTrackBufferer.computePodcastAheadBytes(128_000, isMeteredOrSaver = true)
    assertEquals(16_000L * 90L, saver128) // 1.44 MB for 90s at 128 kbps
  }

  @Test
  fun progressivePauseGatesProtectDataBatteryDiskAndActiveBuffer() {
    assertFalse(
      ProgressiveTrackBufferer.shouldPauseBuffering(
        isDataSaver = false,
        isOffline = false,
        isRateLimited = false,
        freeDiskBytes = 2_000L * 1024L * 1024L,
        isLowBatteryScreenOff = false,
        exoBufferedAheadMs = 15_000L,
        isPodcast = false,
      ),
    )
    assertTrue(
      ProgressiveTrackBufferer.shouldPauseBuffering(
        isDataSaver = true,
        isOffline = false,
        isRateLimited = false,
        freeDiskBytes = 2_000L * 1024L * 1024L,
        isLowBatteryScreenOff = false,
        exoBufferedAheadMs = 15_000L,
        isPodcast = false,
      ),
    )
    assertTrue(
      ProgressiveTrackBufferer.shouldPauseBuffering(
        isDataSaver = false,
        isOffline = false,
        isRateLimited = false,
        freeDiskBytes = 400L * 1024L * 1024L,
        isLowBatteryScreenOff = false,
        exoBufferedAheadMs = 15_000L,
        isPodcast = false,
      ),
    )
    assertTrue(
      ProgressiveTrackBufferer.shouldPauseBuffering(
        isDataSaver = false,
        isOffline = false,
        isRateLimited = false,
        freeDiskBytes = 2_000L * 1024L * 1024L,
        isLowBatteryScreenOff = false,
        exoBufferedAheadMs = 5_000L,
        isPodcast = false,
      ),
    )
  }

  @Test
  fun singleFlightPreventsDuplicateConcurrentDownloads() {
    val key = "test_track_single_flight"
    assertTrue(ProgressiveTrackBufferer.tryAcquireFlight(key))
    assertFalse(ProgressiveTrackBufferer.tryAcquireFlight(key))
    ProgressiveTrackBufferer.releaseFlight(key)
    assertTrue(ProgressiveTrackBufferer.tryAcquireFlight(key))
    ProgressiveTrackBufferer.releaseFlight(key)
  }

  @Test
  fun audioAbrHysteresisStepsDownFastAndWaitsBeforeSteppingUp() {
    // Down-switch immediately on rebuffer even from manual HIGH ceiling
    assertEquals(
      AudioQuality.MEDIUM,
      AdaptiveAbrPolicy.selectAudioQualityWithHysteresis(
        currentTierKbps = 320,
        measuredBps = 900_000L,
        bufferAheadMs = 20_000L,
        msSinceLastSwitch = 1_000L,
        userCeiling = AudioQuality.HIGH,
        networkClass = AdaptiveAbrPolicy.NetworkClass.CELLULAR_FAST,
        isDataSaver = false,
        recentRebuffer = true,
      ),
    )
    // Stay put during 10s dwell before stepping UP
    assertEquals(
      AudioQuality.MEDIUM,
      AdaptiveAbrPolicy.selectAudioQualityWithHysteresis(
        currentTierKbps = 160,
        measuredBps = 2_000_000L,
        bufferAheadMs = 20_000L,
        msSinceLastSwitch = 3_000L,
        userCeiling = AudioQuality.AUTO,
        networkClass = AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED,
        isDataSaver = false,
        recentRebuffer = false,
      ),
    )
    // Step UP to HIGH after dwell + healthy buffer
    assertEquals(
      AudioQuality.HIGH,
      AdaptiveAbrPolicy.selectAudioQualityWithHysteresis(
        currentTierKbps = 160,
        measuredBps = 2_000_000L,
        bufferAheadMs = 20_000L,
        msSinceLastSwitch = 12_000L,
        userCeiling = AudioQuality.AUTO,
        networkClass = AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED,
        isDataSaver = false,
        recentRebuffer = false,
      ),
    )
    // Weak 3G (< 176 kbps down-switch margin) drops down to LOW
    assertEquals(
      AudioQuality.LOW,
      AdaptiveAbrPolicy.selectAudioQualityWithHysteresis(
        currentTierKbps = 160,
        measuredBps = 150_000L,
        bufferAheadMs = 15_000L,
        msSinceLastSwitch = 15_000L,
        userCeiling = AudioQuality.AUTO,
        networkClass = AdaptiveAbrPolicy.NetworkClass.CELLULAR_SLOW,
        isDataSaver = false,
        recentRebuffer = false,
      ),
    )
  }

  @Test
  fun videoAbrStartsAt240pOnPoorSignalAndCapsCellularFullscreen() {
    assertEquals(
      240,
      AdaptiveAbrPolicy.selectStartupMaxHeight(
        AdaptiveAbrPolicy.NetworkClass.CELLULAR_SLOW,
        300_000L,
        720,
      ),
    )
    assertEquals(
      720,
      AdaptiveAbrPolicy.computeAutoMaxVideoHeight(AdaptiveAbrPolicy.NetworkClass.CELLULAR_FAST, 1_440),
    )
    assertEquals(
      1440,
      AdaptiveAbrPolicy.computeAutoMaxVideoHeight(AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED, 1_440),
    )
  }

  @Test
  fun videoAudioOnlyRescueEntersOnStarvationAndExitsAfter10sDwell() {
    assertFalse(AdaptiveAbrPolicy.shouldEnterAudioOnlyRescue(3_100L, 600_000L))
    assertTrue(AdaptiveAbrPolicy.shouldEnterAudioOnlyRescue(8_100L, 600_000L))
    assertTrue(AdaptiveAbrPolicy.shouldEnterAudioOnlyRescue(3_600L, 180_000L))

    assertFalse(AdaptiveAbrPolicy.shouldExitAudioOnlyRescue(600_000L, 5_000L, isOnline = true))
    assertFalse(AdaptiveAbrPolicy.shouldExitAudioOnlyRescue(600_000L, 12_000L, isOnline = false))
    assertTrue(AdaptiveAbrPolicy.shouldExitAudioOnlyRescue(600_000L, 10_000L, isOnline = true))
  }

  @Test
  fun telemetrySnapshotRecordsCountersSafely() {
    StreamingTelemetry.recordCacheHit()
    StreamingTelemetry.recordCacheMiss()
    StreamingTelemetry.recordChunkRetry()
    StreamingTelemetry.recordAudioOnlyRescue()
    StreamingTelemetry.recordSourceSwitch()
    StreamingTelemetry.recordRebuffer(1_200L)
    val snap = StreamingTelemetry.snapshot()
    assertTrue(snap.cacheHitRatio > 0.0)
    assertTrue(snap.chunkRetryCount >= 1)
    assertTrue(snap.audioOnlyRescueCount >= 1)
    assertTrue(snap.sourceSwitchCount >= 1)
    assertTrue(snap.rebufferCount >= 1)
    assertTrue(snap.rebufferTotalMs >= 1_200L)
  }
}
