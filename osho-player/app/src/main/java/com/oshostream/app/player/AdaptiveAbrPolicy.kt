package com.oshostream.app.player

import com.oshostream.app.data.remote.VideoTrackOption
import kotlin.math.roundToLong

/**
 * Pure, unit-testable Adaptive Bitrate (ABR) policy governing network-aware initial bandwidth
 * estimation, startup resolution clamping (never forcing broken 240p on normal connections),
 * prewarm rung alignment, and self-healing retry ladder filtering (step-up + VP9 -> H.264).
 */
object AdaptiveAbrPolicy {

  enum class NetworkClass {
    WIFI_UNMETERED,
    CELLULAR_FAST,
    CELLULAR_SLOW,
    DATA_SAVER,
  }

  const val MIN_ESTIMATE_BPS = 600_000L
  const val MAX_ESTIMATE_BPS = 50_000_000L

  const val DEFAULT_WIFI_BPS = 12_000_000L
  const val DEFAULT_CELLULAR_FAST_BPS = 4_500_000L
  const val DEFAULT_CELLULAR_SLOW_BPS = 1_200_000L
  const val DEFAULT_SAVER_BPS = 900_000L

  const val FAST_WIFI_THRESHOLD_BPS = 8_000_000L
  const val MODERATE_CELL_THRESHOLD_BPS = 2_000_000L

  /** Exponential moving average weight for newly measured CDN throughput samples. */
  const val EMA_ALPHA = 0.35

  /** Conservative factor turning OS physical link speed into realistic CDN goodput. */
  const val LINK_GOODPUT_FACTOR = 0.35

  /** Duration (ms) a failing video representation stays excluded during live playback. */
  const val TRACK_EXCLUSION_MS = 60_000L

  /**
   * Computes a realistic startup bitrate estimate (bps) from persisted EMA throughput and/or
   * Android `NetworkCapabilities.linkDownstreamBandwidthKbps`, replacing the old 800 kbps constant.
   */
  fun estimateInitialBitrateBps(
    networkClass: NetworkClass,
    persistedEmaBps: Long,
    linkDownstreamKbps: Int = 0,
  ): Long {
    if (networkClass == NetworkClass.DATA_SAVER) {
      return persistedEmaBps.takeIf { it > 0L }?.coerceIn(MIN_ESTIMATE_BPS, 2_000_000L)
        ?: DEFAULT_SAVER_BPS
    }
    if (persistedEmaBps in MIN_ESTIMATE_BPS..MAX_ESTIMATE_BPS) {
      return persistedEmaBps
    }
    if (linkDownstreamKbps > 0) {
      val scaled = (linkDownstreamKbps.toDouble() * 1_000.0 * LINK_GOODPUT_FACTOR).roundToLong()
      return scaled.coerceIn(MIN_ESTIMATE_BPS, MAX_ESTIMATE_BPS)
    }
    return when (networkClass) {
      NetworkClass.WIFI_UNMETERED -> DEFAULT_WIFI_BPS
      NetworkClass.CELLULAR_FAST -> DEFAULT_CELLULAR_FAST_BPS
      NetworkClass.CELLULAR_SLOW -> DEFAULT_CELLULAR_SLOW_BPS
      NetworkClass.DATA_SAVER -> DEFAULT_SAVER_BPS
    }
  }

  /** Updates persisted EMA throughput when ExoPlayer reports a clean bandwidth sample. */
  fun updateEmaBitrateBps(previousEmaBps: Long, measuredBps: Long): Long {
    val cleanSample = measuredBps.coerceIn(MIN_ESTIMATE_BPS, MAX_ESTIMATE_BPS)
    if (previousEmaBps !in MIN_ESTIMATE_BPS..MAX_ESTIMATE_BPS) return cleanSample
    return (previousEmaBps * (1.0 - EMA_ALPHA) + cleanSample * EMA_ALPHA)
      .roundToLong()
      .coerceIn(MIN_ESTIMATE_BPS, MAX_ESTIMATE_BPS)
  }

  /**
   * Chooses the fast-start frame-0 resolution cap based on real connection capacity so video never
   * starts trapped on broken 240p on normal Wi-Fi/4G/5G connections.
   */
  fun selectStartupMaxHeight(
    networkClass: NetworkClass,
    estimatedBitrateBps: Long,
    userCapHeight: Int,
  ): Int {
    val cap =
      when {
        networkClass == NetworkClass.DATA_SAVER -> 360
        estimatedBitrateBps >= FAST_WIFI_THRESHOLD_BPS -> 720
        estimatedBitrateBps >= MODERATE_CELL_THRESHOLD_BPS -> 480
        else -> 360
      }
    return if (userCapHeight > 0) minOf(cap, userCapHeight) else cap
  }

  /**
   * Computes the maximum Auto ABR video ceiling appropriate for the device screen & network mode.
   */
  fun computeAutoMaxVideoHeight(
    networkClass: NetworkClass,
    screenShortSidePx: Int,
  ): Int =
    when {
      networkClass == NetworkClass.DATA_SAVER -> 480
      screenShortSidePx >= 1_400 -> 1440
      else -> 1080
    }

  /**
   * Selects the video rung to prewarm in `video_head_cache` so the cached 96 KB IDR header matches
   * the actual startup rung instead of wasting cache on 240p.
   */
  fun selectStartupPrewarmTrack(
    videoTracks: List<VideoTrackOption>,
    networkClass: NetworkClass,
    estimatedBitrateBps: Long,
    userCapHeight: Int = 0,
  ): VideoTrackOption? {
    if (videoTracks.isEmpty()) return null
    val include240p = networkClass == NetworkClass.DATA_SAVER
    val eligible =
      videoTracks.filter { include240p || it.height >= 360 }.ifEmpty { videoTracks }
    val targetCap = selectStartupMaxHeight(networkClass, estimatedBitrateBps, userCapHeight)
    return eligible
      .filter { it.height <= targetCap }
      .maxByOrNull { it.height }
      ?: eligible.minByOrNull { it.height }
  }

  /**
   * Filters a video ladder for recovery after a segment/representation failure: removes explicitly
   * blacklisted `itag`s and optionally switches to H.264 MP4 when VP9/WebM fails.
   */
  fun filterRetryVideoTracks(
    videoTracks: List<VideoTrackOption>,
    excludedItags: Set<Int>,
    preferH264Only: Boolean,
    include240p: Boolean = false,
  ): List<VideoTrackOption> {
    if (videoTracks.isEmpty()) return emptyList()
    val notExcluded =
      videoTracks.filter { it.itag !in excludedItags }.ifEmpty { emptyList() }
    if (notExcluded.isEmpty()) return emptyList()

    val codecFiltered =
      if (preferH264Only) {
        notExcluded
          .filter { vt ->
            val mime = vt.mimeType.lowercase()
            val cdc = vt.codecs.lowercase()
            mime == "video/mp4" && !cdc.startsWith("vp") && !cdc.startsWith("av01")
          }
          .ifEmpty { notExcluded }
      } else {
        notExcluded
      }

    val nonLow = codecFiltered.filter { include240p || it.height >= 360 }
    return nonLow.ifEmpty { codecFiltered }.sortedBy { it.height }
  }

  /**
   * When retrying after a low-rung (`240p`/`360p`) failure, compute a minimum height floor so the
   * player steps UP onto a healthy rung (`480p`/`720p`/`1080p`) rather than re-selecting the rung
   * that just failed.
   */
  fun computeRetryMinHeight(
    availableTracks: List<VideoTrackOption>,
    failedHeights: Set<Int>,
  ): Int {
    if (availableTracks.isEmpty() || failedHeights.isEmpty()) return 0
    val highestFailed = failedHeights.maxOrNull() ?: return 0
    val nextHealthy =
      availableTracks.filter { it.height > highestFailed }.minOfOrNull { it.height }
    return nextHealthy ?: 0
  }
}
