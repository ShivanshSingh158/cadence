package echo.music.iad1tya.podcast

/**
 * Pure stream/track selection helpers ported from Cadence (`osho-player`) so video track
 * arbitration eliminates PO-token 403 drops and AV1 software-decode stalls.
 */
object YouTubeStreamResolver {
  private val POT_PARAM_REGEX = Regex("""(?:[?&])pot=([^&#]+)""", RegexOption.IGNORE_CASE)
  private val CLIENT_PARAM_REGEX = Regex("""(?:[?&])c=([^&#]+)""", RegexOption.IGNORE_CASE)

  fun normalizeBitrateBps(raw: Int, fallbackBps: Int = 128_000): Int =
    when {
      raw <= 0 -> fallbackBps
      raw < 2_000 -> raw * 1_000
      else -> raw
    }

  /**
   * Returns `true` when [streamUrl] originates from a native client (`IOS` or `ANDROID_VR`)
   * without a BotGuard `pot` token — YouTube CDN serves only ~1–2% head of these URLs before
   * returning `HTTP 403 Forbidden`.
   */
  fun isPoTokenGatedClientUrl(streamUrl: String): Boolean {
    if (streamUrl.isBlank()) return false
    if (POT_PARAM_REGEX.containsMatchIn(streamUrl)) return false
    val cParam = CLIENT_PARAM_REGEX.find(streamUrl)?.groupValues?.getOrNull(1)?.uppercase().orEmpty()
    return cParam == "IOS" || cParam == "ANDROID_VR"
  }

  /**
   * Selects the best adaptive ladder (VP9 WebM preferred when >= 3 rungs, otherwise H.264 MP4),
   * strictly excluding AV1 (`av01`) based on `codecs` and `mimeType`.
   */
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
              val mime = it.videoMimeType.orEmpty().lowercase()
              val cdc = it.codecs.orEmpty().lowercase()
              !cdc.startsWith("av01") &&
                (mime == "video/webm" || cdc.startsWith("vp"))
            }
            .maxByOrNull { it.fps * 10_000_000L + it.bitrateBps }
        }
      } else {
        emptyList()
      }

    val mp4Pool =
      heights.mapNotNull { h ->
        byHeight[h]
          .orEmpty()
          .filter {
            val mime = it.videoMimeType.orEmpty().lowercase()
            val cdc = it.codecs.orEmpty().lowercase()
            !cdc.startsWith("av01") &&
              !cdc.startsWith("vp") &&
              (mime == "video/mp4" || cdc.startsWith("avc") || cdc.contains("h264") || it.videoUrl.contains("mime=video%2Fmp4", ignoreCase = true))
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
