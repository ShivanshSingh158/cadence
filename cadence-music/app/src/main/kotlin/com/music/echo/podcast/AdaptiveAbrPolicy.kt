package echo.music.iad1tya.podcast

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlin.math.roundToLong

/**
 * Pure, unit-testable Adaptive Bitrate (ABR) policy ported from `osho-player`:
 * - network-aware initial bandwidth estimation (replaces hardcoded 800 kbps constant)
 * - startup resolution clamping (never forcing broken 240p on normal connections)
 * - prewarm rung alignment (caches the IDR head of the exact startup rung)
 * - self-healing retry ladder filtering (`60s` failing-`itag` exclusion + step-up + VP9 → H.264)
 */
object AdaptiveAbrPolicy {

  enum class NetworkClass {
    WIFI_UNMETERED,
    CELLULAR_FAST,
    CELLULAR_SLOW,
    DATA_SAVER,
  }

  const val MIN_ESTIMATE_BPS = 80_000L
  /** Video startup/EMA floor matching osho-player so normal links never stall on broken 240p. */
  const val MIN_VIDEO_ESTIMATE_BPS = 600_000L
  const val MAX_ESTIMATE_BPS = 50_000_000L

  const val DEFAULT_WIFI_BPS = 12_000_000L
  const val DEFAULT_CELLULAR_FAST_BPS = 4_500_000L
  const val DEFAULT_CELLULAR_SLOW_BPS = 1_200_000L
  const val DEFAULT_SAVER_BPS = 900_000L

  const val FAST_WIFI_THRESHOLD_BPS = 8_000_000L
  const val MODERATE_CELL_THRESHOLD_BPS = 2_000_000L
  const val POOR_VIDEO_THRESHOLD_BPS = 450_000L

  // Audio ABR ladder thresholds (bps) with hysteresis (1.8x up-switch / 1.1x down-switch).
  const val AUDIO_LOW_MAX_BPS = 250_000L
  const val AUDIO_MED_MAX_BPS = 700_000L
  const val AUDIO_LOSSLESS_MIN_BPS = 2_500_000L
  const val AUDIO_UP_SWITCH_MARGIN = 1.8
  const val AUDIO_DOWN_SWITCH_MARGIN = 1.1
  const val AUDIO_HYSTERESIS_DWELL_MS = 10_000L
  const val AUDIO_HEALTHY_BUFFER_MS = 15_000L

  // Podcast video audio-only rescue thresholds: avoid false trips during cold startup.
  const val VIDEO_AUDIO_RESCUE_STALL_MS = 8_000L
  const val VIDEO_AUDIO_RESCUE_RECOVER_DWELL_MS = 10_000L
  const val VIDEO_MIN_PLAYABLE_BPS = 220_000L

  /** Exponential moving average weight for newly measured CDN throughput samples. */
  const val EMA_ALPHA = 0.35

  /** Conservative factor turning OS physical link speed into realistic CDN goodput. */
  const val LINK_GOODPUT_FACTOR = 0.35

  /** Duration (ms) a failing video representation stays excluded during live playback. */
  const val TRACK_EXCLUSION_MS = 60_000L

  /** Classifies the active Android network into an ABR budget class plus downstream kbps. */
  fun classifyNetwork(context: Context): Pair<NetworkClass, Int> {
    return runCatching {
      val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
        ?: return NetworkClass.CELLULAR_FAST to 0
      val isDataSaver =
        cm.isActiveNetworkMetered &&
          cm.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
      val network = cm.activeNetwork ?: return NetworkClass.CELLULAR_SLOW to 0
      val caps = cm.getNetworkCapabilities(network) ?: return NetworkClass.CELLULAR_SLOW to 0
      val downstreamKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
      val isNotMetered =
        !cm.isActiveNetworkMetered &&
          caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
      val netClass =
        when {
          isDataSaver -> NetworkClass.DATA_SAVER
          isNotMetered &&
            (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
              caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
              !caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) -> NetworkClass.WIFI_UNMETERED
          downstreamKbps >= 5_000 || isNotMetered ->
            NetworkClass.CELLULAR_FAST
          else -> NetworkClass.CELLULAR_SLOW
        }
      netClass to downstreamKbps
    }.getOrDefault(NetworkClass.CELLULAR_FAST to 0)
  }

  /** Convenience helper returning whether the device is currently on an unmetered / Wi-Fi link. */
  fun isOnWifiOrUnmetered(context: Context): Boolean {
    val (netClass, _) = classifyNetwork(context)
    return netClass == NetworkClass.WIFI_UNMETERED
  }

  /**
   * Computes a realistic startup bitrate estimate (bps) from persisted EMA throughput and/or
   * Android `NetworkCapabilities.linkDownstreamBandwidthKbps`.
   */
  fun estimateInitialBitrateBps(
    networkClass: NetworkClass,
    persistedEmaBps: Long,
    linkDownstreamKbps: Int = 0,
  ): Long {
    if (networkClass == NetworkClass.DATA_SAVER) {
      return persistedEmaBps.takeIf { it > 0L }?.coerceIn(MIN_VIDEO_ESTIMATE_BPS, 2_000_000L)
        ?: DEFAULT_SAVER_BPS
    }
    if (persistedEmaBps in MIN_VIDEO_ESTIMATE_BPS..MAX_ESTIMATE_BPS) {
      return persistedEmaBps
    }
    if (linkDownstreamKbps > 0) {
      val scaled = (linkDownstreamKbps.toDouble() * 1_000.0 * LINK_GOODPUT_FACTOR).roundToLong()
      return scaled.coerceIn(MIN_VIDEO_ESTIMATE_BPS, MAX_ESTIMATE_BPS)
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
    val cleanSample = measuredBps.coerceIn(MIN_VIDEO_ESTIMATE_BPS, MAX_ESTIMATE_BPS)
    if (previousEmaBps !in MIN_VIDEO_ESTIMATE_BPS..MAX_ESTIMATE_BPS) return cleanSample
    return (previousEmaBps * (1.0 - EMA_ALPHA) + cleanSample * EMA_ALPHA)
      .roundToLong()
      .coerceIn(MIN_VIDEO_ESTIMATE_BPS, MAX_ESTIMATE_BPS)
  }

  /**
   * Chooses the fast-start frame-0 resolution cap based on real connection capacity so video
   * starts at `240p` on poor links, `360p` on slow/saver links, `480p` on normal cell, and `720p`
   * on fast Wi-Fi.
   */
  fun selectStartupMaxHeight(
    networkClass: NetworkClass,
    estimatedBitrateBps: Long,
    userCapHeight: Int,
  ): Int {
    val cap =
      when {
        networkClass == NetworkClass.DATA_SAVER -> if (estimatedBitrateBps < POOR_VIDEO_THRESHOLD_BPS) 240 else 360
        estimatedBitrateBps < POOR_VIDEO_THRESHOLD_BPS -> 240
        estimatedBitrateBps >= FAST_WIFI_THRESHOLD_BPS -> 720
        estimatedBitrateBps >= MODERATE_CELL_THRESHOLD_BPS -> 480
        else -> 360
      }
    return if (userCapHeight > 0) minOf(cap, userCapHeight) else cap
  }

  /** Maximum Auto ABR video ceiling appropriate for the device screen & network mode. */
  fun computeAutoMaxVideoHeight(
    networkClass: NetworkClass,
    screenShortSidePx: Int,
  ): Int =
    when {
      networkClass == NetworkClass.DATA_SAVER -> 480
      networkClass == NetworkClass.CELLULAR_SLOW -> 480
      networkClass == NetworkClass.CELLULAR_FAST -> 720
      screenShortSidePx >= 1_400 -> 1440
      else -> 1080
    }

  /**
   * Selects the finest playable music audio tier with hysteresis (zero flapping!).
   * - Respects [userCeiling] (e.g. LOW/MEDIUM/HIGH/LOSSLESS) as a maximum ceiling while still
   *   allowing temporary step-down if the connection cannot sustain it.
   */
  fun selectAudioQualityWithHysteresis(
    currentTierKbps: Int,
    measuredBps: Long,
    bufferAheadMs: Long,
    msSinceLastSwitch: Long,
    userCeiling: echo.music.iad1tya.constants.AudioQuality,
    networkClass: NetworkClass,
    isDataSaver: Boolean,
    recentRebuffer: Boolean,
  ): echo.music.iad1tya.constants.AudioQuality {
    if (isDataSaver || userCeiling == echo.music.iad1tya.constants.AudioQuality.LOW) {
      return echo.music.iad1tya.constants.AudioQuality.LOW
    }
    val ceilingRank =
      when (userCeiling) {
        echo.music.iad1tya.constants.AudioQuality.LOW -> 0
        echo.music.iad1tya.constants.AudioQuality.MEDIUM,
        echo.music.iad1tya.constants.AudioQuality.OPUS -> 1
        echo.music.iad1tya.constants.AudioQuality.HIGH -> 2
        echo.music.iad1tya.constants.AudioQuality.LOSSLESS -> 3
        echo.music.iad1tya.constants.AudioQuality.AUTO ->
          if (networkClass == NetworkClass.WIFI_UNMETERED && measuredBps >= AUDIO_LOSSLESS_MIN_BPS) 3 else 2
      }
    val currentRank =
      when {
        currentTierKbps <= 96 -> 0
        currentTierKbps <= 192 -> 1
        currentTierKbps <= 400 -> 2
        else -> 3
      }.coerceAtMost(ceilingRank)

    val safeBps = measuredBps.coerceAtLeast(MIN_ESTIMATE_BPS)
    val currentBitrateBps =
      when (currentRank) {
        0 -> 96_000L
        1 -> 160_000L
        2 -> 320_000L
        else -> 1_100_000L
      }

    // Fast down-switch on rebuffer or insufficient throughput (< 1.1x current bitrate)
    if (recentRebuffer || safeBps < (currentBitrateBps * AUDIO_DOWN_SWITCH_MARGIN).roundToLong()) {
      val targetRank =
        when {
          safeBps < AUDIO_LOW_MAX_BPS -> 0
          safeBps < AUDIO_MED_MAX_BPS -> 1
          safeBps < AUDIO_LOSSLESS_MIN_BPS -> 2
          else -> (currentRank - 1).coerceAtLeast(0)
        }.coerceAtMost(currentRank - 1).coerceAtLeast(0)
      return rankToAudioQuality(targetRank)
    }

    // Hysteresis dwell + buffer health required before stepping UP
    if (msSinceLastSwitch < AUDIO_HYSTERESIS_DWELL_MS || bufferAheadMs < AUDIO_HEALTHY_BUFFER_MS) {
      return rankToAudioQuality(currentRank)
    }

    val nextRank = (currentRank + 1).coerceAtMost(ceilingRank)
    if (nextRank == currentRank) return rankToAudioQuality(currentRank)

    val nextRequiredBps =
      when (nextRank) {
        1 -> (160_000L * AUDIO_UP_SWITCH_MARGIN).roundToLong() // ~288 kbps
        2 -> maxOf(AUDIO_MED_MAX_BPS, (320_000L * AUDIO_UP_SWITCH_MARGIN).roundToLong()) // 700 kbps
        else -> AUDIO_LOSSLESS_MIN_BPS // 2.5 Mbps
      }
    val canLossless =
      nextRank < 3 || networkClass == NetworkClass.WIFI_UNMETERED
    return if (canLossless && safeBps >= nextRequiredBps) {
      rankToAudioQuality(nextRank)
    } else {
      rankToAudioQuality(currentRank)
    }
  }

  private fun rankToAudioQuality(rank: Int): echo.music.iad1tya.constants.AudioQuality =
    when (rank) {
      0 -> echo.music.iad1tya.constants.AudioQuality.LOW
      1 -> echo.music.iad1tya.constants.AudioQuality.MEDIUM
      2 -> echo.music.iad1tya.constants.AudioQuality.HIGH
      else -> echo.music.iad1tya.constants.AudioQuality.LOSSLESS
    }

  /** True when video should temporarily drop into audio-only rescue mode. */
  fun shouldEnterAudioOnlyRescue(
    stallDurationMs: Long,
    estimatedBitrateBps: Long,
  ): Boolean =
    stallDurationMs >= VIDEO_AUDIO_RESCUE_STALL_MS ||
      (stallDurationMs >= 3_500L && estimatedBitrateBps in 1L until VIDEO_MIN_PLAYABLE_BPS)

  /** True when network has recovered strongly enough to leave audio-only rescue. */
  fun shouldExitAudioOnlyRescue(
    estimatedBitrateBps: Long,
    stableDurationMs: Long,
    isOnline: Boolean,
  ): Boolean =
    isOnline &&
      estimatedBitrateBps >= POOR_VIDEO_THRESHOLD_BPS &&
      stableDurationMs >= VIDEO_AUDIO_RESCUE_RECOVER_DWELL_MS

  /**
   * Selects the video rung to prewarm in `cadence_video_head_cache` so the cached 256 KB head
   * matches the actual startup rung instead of wasting cache on 240p.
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
            val mime = (vt.videoMimeType ?: "").lowercase()
            val cdc = (vt.codecs ?: "").lowercase()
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
