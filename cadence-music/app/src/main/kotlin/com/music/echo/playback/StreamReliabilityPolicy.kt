package echo.music.iad1tya.playback

import echo.music.iad1tya.constants.AudioQuality
import java.util.Locale

/**
 * Pure, JVM-testable policies for source-scoped cache isolation, bidirectional cross-source
 * loudness normalization (-14 LUFS Spotify-style target), broken-download detection, and
 * redacted stream-trace diagnostics.
 */
object StreamReliabilityPolicy {
  const val MIN_BIDIRECTIONAL_NORM_MB = -600 // -6.0 dB max cut on hot masters
  const val MAX_BIDIRECTIONAL_NORM_MB = 600  // +6.0 dB max boost on quiet masters
  const val FALLBACK_NO_TAG_OFFSET_MB = -150 // -1.5 dB conservative offset for untagged hot streams
  const val MIN_FINAL_GAIN_MB = -1500
  const val MAX_FINAL_GAIN_MB = 1000

  data class StreamTraceSnapshot(
    val mediaId: String,
    val activeSource: String,
    val mimeType: String,
    val bitrate: Int,
    val itag: Int,
    val cacheState: String,
    val fallbackChain: List<String>,
    val loudnessDb: Double?,
    val appliedGainMb: Int,
    val totalElapsedMs: Long,
    val updatedAtMs: Long = System.currentTimeMillis(),
  )

  /**
   * Produces a codec- and provider-scoped cache source tag so YouTube Opus, JioSaavn AAC 320/160,
   * Addon FLAC, Addon MP3, Navidrome, and Jellyfin bytes can never silently share the same tag.
   */
  fun computeSourceTag(
    fromAddon: Boolean,
    mimeType: String?,
    bitrate: Int,
    quality: AudioQuality? = null,
    explicitProviderTag: String? = null,
  ): String {
    val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
    val mimeShort =
      when {
        cleanMime.contains("flac") -> "flac"
        cleanMime.contains("alac") -> "alac"
        cleanMime.contains("webm") || cleanMime.contains("opus") -> "opus"
        cleanMime.contains("mp4") || cleanMime.contains("m4a") || cleanMime.contains("aac") -> "aac"
        cleanMime.contains("mpeg") || cleanMime.contains("mp3") -> "mp3"
        else -> "bin"
      }
    if (!explicitProviderTag.isNullOrBlank()) {
      return if (explicitProviderTag.count { it == ':' } >= 1) {
        explicitProviderTag
      } else {
        "$explicitProviderTag:$mimeShort"
      }
    }
    return if (fromAddon) {
      val tier =
        when {
          mimeShort == "flac" || mimeShort == "alac" -> mimeShort
          bitrate >= 280_000 -> "${mimeShort}320"
          bitrate >= 140_000 -> "${mimeShort}160"
          else -> mimeShort
        }
      "addon:$tier"
    } else {
      val q = quality?.name ?: "AUTO"
      "yt:$mimeShort:$q"
    }
  }

  /**
   * True when [recordedTag] indicates a lossless addon/cloud stream (replaces legacy `== "addon"`).
   */
  fun isLosslessSourceTag(recordedTag: String?): Boolean {
    if (recordedTag.isNullOrBlank()) return false
    val lower = recordedTag.lowercase(Locale.ROOT)
    return lower.contains("flac") ||
      lower.contains("alac") ||
      lower.startsWith("navidrome:") ||
      lower.startsWith("jellyfin:") ||
      lower == "addon"
  }

  /**
   * Only genuine pinned offline downloads can be classified as broken downloads; partial unpinned
   * cache spans inside unified `media_store` must never taint a song as a broken download.
   */
  fun isBrokenDownloadCandidate(
    isPinnedOffline: Boolean,
    hasDownloadSpans: Boolean,
  ): Boolean = isPinnedOffline && hasDownloadSpans

  /**
   * Computes Spotify-parity bidirectional normalization gain (millibels) targeting -14 LUFS:
   * - Applies negative attenuation down to `-6.0 dB` (`-600 mB`) on hot masters for ALL presets
   *   (including default `LOUD`), eliminating ±6–10 dB jumps between quiet YouTube tracks and
   *   loud JioSaavn/FLAC masters.
   * - Applies a conservative `-1.5 dB` fallback offset for untagged fallback streams (JioSaavn /
   *   cloud FLAC without ReplayGain tags) when normalization is enabled.
   */
  fun computeNormalizedGainMb(
    loudnessDb: Double?,
    normalizeAudio: Boolean,
    presetOffsetMb: Int,
    isUntaggedFallback: Boolean = false,
  ): Int {
    val normMb =
      if (!normalizeAudio) {
        0
      } else if (loudnessDb != null && loudnessDb.isFinite()) {
        (-loudnessDb.toFloat() * 100f).toInt().coerceIn(MIN_BIDIRECTIONAL_NORM_MB, MAX_BIDIRECTIONAL_NORM_MB)
      } else if (isUntaggedFallback) {
        FALLBACK_NO_TAG_OFFSET_MB
      } else {
        0
      }
    return (normMb + presetOffsetMb).coerceIn(MIN_FINAL_GAIN_MB, MAX_FINAL_GAIN_MB)
  }

  /**
   * Non-destructive merge for `FormatEntity` fields when a fallback source (JioSaavn / addon)
   * resolves a track that already has YouTube loudness/tracking metadata in Room.
   */
  fun resolveMergedPlaybackUrl(
    incomingPlaybackUrl: String?,
    existingPlaybackUrl: String?,
  ): String? = incomingPlaybackUrl?.takeIf { it.isNotBlank() } ?: existingPlaybackUrl

  fun resolveMergedLoudness(
    isFromAddonFallback: Boolean,
    incomingLoudnessDb: Double?,
    existingLoudnessDb: Double?,
  ): Double? =
    when {
      incomingLoudnessDb != null -> incomingLoudnessDb
      isFromAddonFallback -> existingLoudnessDb
      else -> null
    }
}
