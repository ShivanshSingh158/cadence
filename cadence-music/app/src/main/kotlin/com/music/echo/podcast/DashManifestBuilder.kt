package echo.music.iad1tya.podcast

import android.net.Uri
import android.util.Base64
import java.util.Locale

/**
 * Ported from Cadence (`osho-player`): builds static DASH MPD manifests from YouTube
 * `initStart..initEnd` & `indexStart..indexEnd` byte ranges so Media3's `DashMediaSource`
 * starts instantly on 360p, ramps automatically to 720p/1080p, and jumps directly to any
 * timestamp in 1-3 hour podcasts with zero blind progressive scanning.
 */
object DashManifestBuilder {
  const val MPD_SCHEME = "cadence"

  fun encodeHierarchicalMpdUri(mpdXml: String): Uri {
    val encoded = Base64.encodeToString(mpdXml.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    return Uri.parse("$MPD_SCHEME://mpd/manifest.mpd?d=$encoded")
  }

  fun decodeHierarchicalMpdBytes(uriString: String): ByteArray? {
    if (!uriString.startsWith("$MPD_SCHEME://")) return null
    val rawParam = uriString.substringAfter("?d=", "").substringBefore('&')
    if (rawParam.isBlank()) return null
    return runCatching { Base64.decode(rawParam, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING) }.getOrNull()
  }

  fun hasValidRanges(track: VideoTrackOption): Boolean =
    track.videoUrl.startsWith("http", ignoreCase = true) &&
      track.initStart >= 0L &&
      track.initEnd > track.initStart &&
      track.indexStart > track.initEnd &&
      track.indexEnd > track.indexStart

  fun buildVideoOnlyMpdXml(videoTracks: List<VideoTrackOption>, durationMs: Long): String? {
    val validVideos = videoTracks.filter(::hasValidRanges)
    if (validVideos.isEmpty()) return null

    val webmVideos =
      validVideos.filter {
        it.videoMimeType == "video/webm" && !it.codecs.orEmpty().startsWith("av01", ignoreCase = true)
      }
    val mp4Videos =
      validVideos.filter {
        it.videoMimeType == "video/mp4" && !it.codecs.orEmpty().startsWith("av01", ignoreCase = true)
      }
    val webmMaxH = webmVideos.maxOfOrNull { it.height } ?: 0
    val mp4MaxH = mp4Videos.maxOfOrNull { it.height } ?: 0
    val videoMime =
      when {
        webmVideos.size >= 2 && webmMaxH >= mp4MaxH -> "video/webm"
        webmMaxH > mp4MaxH && webmVideos.isNotEmpty() -> "video/webm"
        mp4Videos.isNotEmpty() -> "video/mp4"
        else -> validVideos.first().videoMimeType ?: "video/mp4"
      }
    val profile =
      if (videoMime == "video/webm") {
        "urn:webm:dash:profile:webm-on-demand:2012"
      } else {
        "urn:mpeg:dash:profile:isoff-on-demand:2011"
      }
    val effectiveDur = durationMs.coerceAtLeast(validVideos.first().durationMs).coerceAtLeast(1_000L)
    val durationIso = String.format(Locale.US, "PT%.3fS", effectiveDur / 1000.0)
    val ladder = validVideos.filter { (it.videoMimeType ?: "video/mp4") == videoMime }.ifEmpty { validVideos }

    return buildString {
      append("""<?xml version="1.0" encoding="UTF-8"?>""")
      append('\n')
      append(
        """<MPD xmlns="urn:mpeg:dash:schema:mpd:2011" profiles="$profile" type="static" mediaPresentationDuration="$durationIso" minBufferTime="PT1.5S">""",
      )
      append('\n')
      append("""  <Period id="0" duration="$durationIso">""")
      append('\n')
      append(
        """    <AdaptationSet id="1" contentType="video" mimeType="$videoMime" subsegmentAlignment="true" startWithSAP="1">""",
      )
      append('\n')
      for (v in ladder.sortedBy { it.height }) {
        val safeCodecs = escapeXml(v.codecs?.ifBlank { null } ?: if (videoMime == "video/webm") "vp9" else "avc1.4d401f")
        val safeUrl = escapeXml(v.videoUrl)
        val w = if (v.width > 0) v.width else (v.height * 16 / 9)
        append(
          """      <Representation id="v_${v.itag}_${v.height}" width="$w" height="${v.height}" frameRate="${v.fps.coerceAtLeast(24)}" bandwidth="${v.bitrateBps.coerceAtLeast(150_000)}" codecs="$safeCodecs">""",
        )
        append('\n')
        append("""        <BaseURL>$safeUrl</BaseURL>""")
        append('\n')
        append("""        <SegmentBase indexRange="${v.indexStart}-${v.indexEnd}">""")
        append('\n')
        append("""          <Initialization range="${v.initStart}-${v.initEnd}"/>""")
        append('\n')
        append("""        </SegmentBase>""")
        append('\n')
        append("""      </Representation>""")
        append('\n')
      }
      append("""    </AdaptationSet>""")
      append('\n')
      append("""  </Period>""")
      append('\n')
      append("""</MPD>""")
    }
  }

  private fun escapeXml(input: String): String =
    input
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")
}
