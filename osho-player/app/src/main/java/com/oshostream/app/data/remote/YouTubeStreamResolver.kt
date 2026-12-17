package com.oshostream.app.data.remote

/**
 * Pure stream/track selection helpers extracted cleanly from YouTubeSpokenClient so playback media
 * track arbitration stays decoupled from catalog & UULF RSS discovery.
 */
object YouTubeStreamResolver {

  private val POT_PARAM_REGEX = Regex("""(?:[?&])pot=([^&#]+)""", RegexOption.IGNORE_CASE)
  private val CLIENT_PARAM_REGEX = Regex("""(?:[?&])c=([^&#]+)""", RegexOption.IGNORE_CASE)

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
  ): List<VideoTrackOption> {
    if (tracks.isEmpty()) return emptyList()
    val eligible = tracks.filter { it.height in 240..maxHeight }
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
