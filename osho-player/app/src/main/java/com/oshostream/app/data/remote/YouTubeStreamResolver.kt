package com.oshostream.app.data.remote

/**
 * Pure stream/track selection helpers extracted cleanly from YouTubeSpokenClient so playback media
 * track arbitration stays decoupled from catalog & UULF RSS discovery.
 */
object YouTubeStreamResolver {

  private val POT_PARAM_REGEX = Regex("""(?:[?&])pot=([^&#]+)""", RegexOption.IGNORE_CASE)
  private val CLIENT_PARAM_REGEX = Regex("""(?:[?&])c=([^&#]+)""", RegexOption.IGNORE_CASE)

  /**
   * Normalizes audio bitrates to bits-per-second (`bps`): NewPipe `AudioStream.averageBitrate`
   * reports kilobits-per-second (`48`, `128`, `160`), while InnerTube `bitrate` reports `bps`.
   */
  fun normalizeBitrateBps(raw: Int, fallbackBps: Int = 128_000): Int =
    when {
      raw <= 0 -> fallbackBps
      raw < 2_000 -> raw * 1_000
      else -> raw
    }

  /**
   * Returns `true` when [streamUrl] originates from a native client (`IOS` or `ANDROID_VR`)
   * without a BotGuard `pot` token — YouTube CDN serves only the initial ~1–2% head of these
   * URLs before returning `HTTP 403 Forbidden` further into playback.
   */
  fun isPoTokenGatedClientUrl(streamUrl: String): Boolean {
    if (streamUrl.isBlank()) return false
    if (POT_PARAM_REGEX.containsMatchIn(streamUrl)) return false
    val cParam = CLIENT_PARAM_REGEX.find(streamUrl)?.groupValues?.getOrNull(1)?.uppercase().orEmpty()
    return cParam == "IOS" || cParam == "ANDROID_VR"
  }

  private fun codecFamily(mimeType: String, codecs: String): String {
    val c = codecs.lowercase()
    val m = mimeType.lowercase()
    return when {
      c.contains("opus") -> "opus"
      c.contains("mp4a") || c.contains("aac") -> "aac"
      c.contains("ec-3") || c.contains("ac-3") -> c
      m.contains("webm") -> "opus"
      else -> "aac"
    }
  }

  /**
   * Builds an ascending (lowest-to-highest bitrate) same-container, same-codec Audio ABR ladder
   * for seamless ExoPlayer DASH segment-level switching (`48-64k -> 128k -> 160k+`) without
   * mid-stream decoder reconfiguration.
   */
  fun buildSameContainerAudioRungs(
    chosenMimeType: String,
    chosenCodecs: String,
    candidates: List<AudioAbrRung>,
    maxBitrateBps: Int = Int.MAX_VALUE,
  ): List<AudioAbrRung> {
    if (candidates.isEmpty()) return emptyList()
    val targetMime = chosenMimeType.lowercase()
    val targetFamily = codecFamily(chosenMimeType, chosenCodecs)
    val eligible =
      candidates.filter { rung ->
        rung.streamUrl.startsWith("http", ignoreCase = true) &&
          rung.initStart >= 0 &&
          rung.initEnd > rung.initStart &&
          rung.indexStart > rung.initEnd &&
          rung.indexEnd > rung.indexStart &&
          rung.bitrateBps in 1..maxBitrateBps &&
          rung.mimeType.equals(targetMime, ignoreCase = true) &&
          codecFamily(rung.mimeType, rung.codecs) == targetFamily
      }
    if (eligible.isEmpty()) return emptyList()
    return eligible
      .sortedBy { it.bitrateBps }
      .distinctBy { if (it.itag > 0) "i:${it.itag}" else "b:${it.bitrateBps / 1000}" }
  }

  fun prioritizeOriginalAudioTracks(tracks: List<AudioTrackOption>): List<AudioTrackOption> {
    if (tracks.size <= 1) return tracks
    return tracks.sortedWith(
      compareByDescending<AudioTrackOption> { it.isOriginal && !it.isAutoDubbed }
        .thenBy { it.isAutoDubbed }
        .thenByDescending { it.bitrateBps }
    )
  }

  fun selectBestVideoTracks(
    tracks: List<VideoTrackOption>,
    maxHeight: Int = 2160,
    preferVp9: Boolean = true,
    include240p: Boolean = true,
  ): List<VideoTrackOption> {
    if (tracks.isEmpty()) return emptyList()
    val minHeight = if (include240p) 240 else 360
    val eligible =
      tracks.filter { it.height in minHeight..maxHeight }.ifEmpty {
        tracks.filter { it.height in 240..maxHeight }
      }
    if (eligible.isEmpty()) return emptyList()

    val byHeight = eligible.groupBy { it.height }
    val heights = byHeight.keys.sorted()

    val webmPool =
      if (preferVp9) {
        heights.mapNotNull { h ->
          byHeight[h]
            .orEmpty()
            .filter {
              val mime = it.mimeType.lowercase()
              val cdc = it.codecs.lowercase()
              (mime == "video/webm" || cdc.startsWith("vp")) && !cdc.startsWith("av01")
            }
            .maxByOrNull { it.fps * 10_000_000L + it.bitrateBps }
        }
      } else emptyList()

    val mp4Pool =
      heights.mapNotNull { h ->
        byHeight[h]
          .orEmpty()
          .filter {
            val mime = it.mimeType.lowercase()
            val cdc = it.codecs.lowercase()
            !cdc.startsWith("av01") &&
              !cdc.startsWith("vp") &&
              (mime == "video/mp4" || cdc.startsWith("avc") || cdc.contains("h264")) &&
              (cdc.isBlank() || cdc.startsWith("avc") || cdc.contains("h264"))
          }
          .maxByOrNull { it.fps * 10_000_000L + it.bitrateBps }
      }

    val webmMaxH = webmPool.maxOfOrNull { it.height } ?: 0
    val mp4MaxH = mp4Pool.maxOfOrNull { it.height } ?: 0
    val chosen =
      when {
        webmPool.size >= 3 || (webmPool.size >= 2 && webmMaxH >= mp4MaxH) -> webmPool
        mp4Pool.isNotEmpty() -> mp4Pool
        else -> webmPool
      }
    return chosen.sortedBy { it.height }
  }
}
