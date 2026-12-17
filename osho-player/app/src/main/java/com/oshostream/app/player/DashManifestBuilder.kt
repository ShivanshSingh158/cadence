package com.oshostream.app.player

import android.net.Uri
import com.oshostream.app.data.remote.AudioTrackOption
import com.oshostream.app.data.remote.VideoTrackOption
import java.util.Base64
import java.util.Locale

/**
 * Constructs minimal single-representation DASH static MPD manifests directly from NewPipe's
 * extracted `initStart..initEnd` and `indexStart..indexEnd` (`sidx`/`Cues`) byte ranges so
 * Media3's `DashMediaSource` loads the tiny ~2-3 KB seek index once and jumps straight to the
 * exact byte offset for any timestamp in a 1-hour+ podcast without blind progressive scanning.
 */
object DashManifestBuilder {

    fun supportsDashSeek(track: AudioTrackOption, durationMs: Long): Boolean {
        val effectiveDur = if (durationMs > 0L) durationMs else track.durationMs
        if (effectiveDur <= 0L) return false
        if (!track.streamUrl.startsWith("http", ignoreCase = true)) return false
        if (track.initStart < 0 || track.initEnd <= track.initStart) return false
        if (track.indexStart <= track.initEnd || track.indexEnd <= track.indexStart) return false
        return track.mimeType == "audio/mp4" || track.mimeType == "audio/webm"
    }

    fun buildSingleTrackMpdXml(track: AudioTrackOption, durationMs: Long): String? {
        val effectiveDur = if (durationMs > 0L) durationMs else track.durationMs
        if (!supportsDashSeek(track, effectiveDur)) return null

        val profile = if (track.mimeType == "audio/webm") {
            "urn:webm:dash:profile:webm-on-demand:2012"
        } else {
            "urn:mpeg:dash:profile:isoff-on-demand:2011"
        }
        val samplingRate = if (track.mimeType == "audio/webm") 48000 else 44100
        val safeBandwidth = track.bitrateBps.coerceAtLeast(32_000)
        val durationIso = String.format(Locale.US, "PT%.3fS", effectiveDur.coerceAtLeast(1000L) / 1000.0)
        val safeLang = escapeXml(track.languageCode.ifBlank { "und" })
        val safeCodecs = escapeXml(track.codecs.ifBlank { if (track.mimeType == "audio/webm") "opus" else "mp4a.40.2" })
        val safeBaseUrl = escapeXml(track.streamUrl)
        val safeRepId = escapeXml(track.trackKey.ifBlank { "audio" })

        return buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append('\n')
            append("""<MPD xmlns="urn:mpeg:dash:schema:mpd:2011" profiles="$profile" type="static" mediaPresentationDuration="$durationIso" minBufferTime="PT1.5S">""")
            append('\n')
            append("""  <Period id="0" duration="$durationIso">""")
            append('\n')
            append("""    <AdaptationSet id="0" contentType="audio" mimeType="${track.mimeType}" lang="$safeLang" subsegmentAlignment="true">""")
            append('\n')
            append("""      <Representation id="$safeRepId" bandwidth="$safeBandwidth" codecs="$safeCodecs" audioSamplingRate="$samplingRate">""")
            append('\n')
            append("""        <AudioChannelConfiguration schemeIdUri="urn:mpeg:dash:23003:3:audio_channel_configuration:2011" value="2"/>""")
            append('\n')
            append("""        <BaseURL>$safeBaseUrl</BaseURL>""")
            append('\n')
            append("""        <SegmentBase indexRange="${track.indexStart}-${track.indexEnd}">""")
            append('\n')
            append("""          <Initialization range="${track.initStart}-${track.initEnd}"/>""")
            append('\n')
            append("""        </SegmentBase>""")
            append('\n')
            append("""      </Representation>""")
            append('\n')
            append("""    </AdaptationSet>""")
            append('\n')
            append("""  </Period>""")
            append('\n')
            append("""</MPD>""")
        }
    }

    const val MPD_SCHEME = "cadence"

    fun encodeMpdDataUriString(mpdXml: String): String {
        val encoded = Base64.getEncoder().encodeToString(mpdXml.toByteArray(Charsets.UTF_8))
        return "data:application/dash+xml;charset=utf-8;base64,$encoded"
    }

    /**
     * Hierarchical URI wrapper so Media3 1.8.0 `DashMediaSource` (`CmcdData.removeFromUri`)
     * can parse query parameters without throwing `UnsupportedOperationException: This isn't a hierarchical URI`.
     */
    fun encodeHierarchicalMpdUriString(mpdXml: String): String {
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(mpdXml.toByteArray(Charsets.UTF_8))
        return "$MPD_SCHEME://mpd/manifest.mpd?d=$encoded"
    }

    fun decodeHierarchicalMpdBytes(uriString: String): ByteArray? {
        if (!uriString.startsWith("$MPD_SCHEME://")) return null
        val rawParam = uriString.substringAfter("?d=", "").substringBefore('&')
        if (rawParam.isBlank()) return null
        return runCatching { Base64.getUrlDecoder().decode(rawParam) }.getOrNull()
    }

    fun buildDataUri(track: AudioTrackOption, durationMs: Long): Uri? {
        val xml = buildSingleTrackMpdXml(track, durationMs) ?: return null
        return Uri.parse(encodeHierarchicalMpdUriString(xml))
    }

    /**
     * Constructs a dual AdaptationSet MPD combining the chosen [AudioTrackOption] with a full
     * adaptive ABR ladder of [VideoTrackOption] representations (`360p -> 480p -> 720p -> 1080p`)
     * so ExoPlayer starts instantly and scales quality upward automatically while allowing
     * zero-stutter `setTrackTypeDisabled(VIDEO)` audio <-> video toggling.
     */
    fun buildDualAudioVideoMpdXml(
        audioTrack: AudioTrackOption,
        videoTracks: List<VideoTrackOption>,
        durationMs: Long
    ): String? {
        val effectiveDur = if (durationMs > 0L) durationMs else audioTrack.durationMs
        if (!supportsDashSeek(audioTrack, effectiveDur)) return null
        val validVideos = videoTracks.filter {
            it.streamUrl.startsWith("http", ignoreCase = true) &&
                it.initStart >= 0 &&
                it.initEnd > it.initStart &&
                it.indexStart > it.initEnd &&
                it.indexEnd > it.indexStart
        }
        if (validVideos.isEmpty()) return buildSingleTrackMpdXml(audioTrack, effectiveDur)

        val webmVideos = validVideos.filter {
            it.mimeType == "video/webm" && !it.codecs.startsWith("av01", ignoreCase = true)
        }
        val mp4Videos = validVideos.filter {
            it.mimeType == "video/mp4" && !it.codecs.startsWith("av01", ignoreCase = true)
        }
        val webmMaxH = webmVideos.maxOfOrNull { it.height } ?: 0
        val mp4MaxH = mp4Videos.maxOfOrNull { it.height } ?: 0
        val videoMime = when {
            webmVideos.size >= 2 && webmMaxH >= mp4MaxH -> "video/webm"
            webmMaxH > mp4MaxH && webmVideos.isNotEmpty() -> "video/webm"
            mp4Videos.isNotEmpty() -> "video/mp4"
            else -> validVideos.first().mimeType
        }
        val profile = if (audioTrack.mimeType == "audio/webm" && videoMime == "video/webm") {
            "urn:webm:dash:profile:webm-on-demand:2012"
        } else {
            "urn:mpeg:dash:profile:isoff-on-demand:2011"
        }
        val samplingRate = if (audioTrack.mimeType == "audio/webm") 48000 else 44100
        val safeAudioBandwidth = audioTrack.bitrateBps.coerceAtLeast(32_000)
        val durationIso = String.format(Locale.US, "PT%.3fS", effectiveDur.coerceAtLeast(1000L) / 1000.0)
        val safeLang = escapeXml(audioTrack.languageCode.ifBlank { "und" })
        val safeAudioCodecs = escapeXml(audioTrack.codecs.ifBlank { if (audioTrack.mimeType == "audio/webm") "opus" else "mp4a.40.2" })
        val safeAudioUrl = escapeXml(audioTrack.streamUrl)
        val safeAudioRepId = escapeXml(audioTrack.trackKey.ifBlank { "audio" })

        val ladderVideos = validVideos.filter { it.mimeType == videoMime }.ifEmpty { validVideos }

        return buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append('\n')
            append("""<MPD xmlns="urn:mpeg:dash:schema:mpd:2011" profiles="$profile" type="static" mediaPresentationDuration="$durationIso" minBufferTime="PT1.5S">""")
            append('\n')
            append("""  <Period id="0" duration="$durationIso">""")
            append('\n')
            append("""    <AdaptationSet id="0" contentType="audio" mimeType="${audioTrack.mimeType}" lang="$safeLang" subsegmentAlignment="true">""")
            append('\n')
            append("""      <Representation id="$safeAudioRepId" bandwidth="$safeAudioBandwidth" codecs="$safeAudioCodecs" audioSamplingRate="$samplingRate">""")
            append('\n')
            append("""        <AudioChannelConfiguration schemeIdUri="urn:mpeg:dash:23003:3:audio_channel_configuration:2011" value="2"/>""")
            append('\n')
            append("""        <BaseURL>$safeAudioUrl</BaseURL>""")
            append('\n')
            append("""        <SegmentBase indexRange="${audioTrack.indexStart}-${audioTrack.indexEnd}">""")
            append('\n')
            append("""          <Initialization range="${audioTrack.initStart}-${audioTrack.initEnd}"/>""")
            append('\n')
            append("""        </SegmentBase>""")
            append('\n')
            append("""      </Representation>""")
            append('\n')
            append("""    </AdaptationSet>""")
            append('\n')
            append("""    <AdaptationSet id="1" contentType="video" mimeType="$videoMime" subsegmentAlignment="true" startWithSAP="1">""")
            append('\n')
            for (v in ladderVideos) {
                val safeVCodecs = escapeXml(v.codecs.ifBlank { if (v.mimeType == "video/webm") "vp9" else "avc1.4d401f" })
                val safeVUrl = escapeXml(v.streamUrl)
                append("""      <Representation id="v_${v.itag}" width="${v.width}" height="${v.height}" frameRate="${v.fps}" bandwidth="${v.bitrateBps.coerceAtLeast(150_000)}" codecs="$safeVCodecs">""")
                append('\n')
                append("""        <BaseURL>$safeVUrl</BaseURL>""")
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

    fun buildDualDataUri(
        audioTrack: AudioTrackOption,
        videoTracks: List<VideoTrackOption>,
        durationMs: Long
    ): Uri? {
        val xml = buildDualAudioVideoMpdXml(audioTrack, videoTracks, durationMs) ?: return null
        return Uri.parse(encodeHierarchicalMpdUriString(xml))
    }

    /**
     * Constructs a video-only adaptive ABR DASH MPD so [MergingMediaSource] can pair any
     * standalone HQ audio track (including progressive MP3 or Opus WebM) with H.264/VP9 video
     * without container profile mismatches or audio cache eviction.
     */
    fun buildVideoOnlyMpdXml(
        videoTracks: List<VideoTrackOption>,
        durationMs: Long
    ): String? {
        val validVideos = videoTracks.filter {
            it.streamUrl.startsWith("http", ignoreCase = true) &&
                it.initStart >= 0 &&
                it.initEnd > it.initStart &&
                it.indexStart > it.initEnd &&
                it.indexEnd > it.indexStart
        }
        if (validVideos.isEmpty()) return null

        val webmVideos = validVideos.filter {
            it.mimeType == "video/webm" && !it.codecs.startsWith("av01", ignoreCase = true)
        }
        val mp4Videos = validVideos.filter {
            it.mimeType == "video/mp4" && !it.codecs.startsWith("av01", ignoreCase = true)
        }
        val webmMaxH = webmVideos.maxOfOrNull { it.height } ?: 0
        val mp4MaxH = mp4Videos.maxOfOrNull { it.height } ?: 0
        val videoMime = when {
            webmVideos.size >= 2 && webmMaxH >= mp4MaxH -> "video/webm"
            webmMaxH > mp4MaxH && webmVideos.isNotEmpty() -> "video/webm"
            mp4Videos.isNotEmpty() -> "video/mp4"
            else -> validVideos.first().mimeType
        }
        val profile = if (videoMime == "video/webm") {
            "urn:webm:dash:profile:webm-on-demand:2012"
        } else {
            "urn:mpeg:dash:profile:isoff-on-demand:2011"
        }
        val effectiveDur = durationMs.coerceAtLeast(validVideos.first().durationMs).coerceAtLeast(1000L)
        val durationIso = String.format(Locale.US, "PT%.3fS", effectiveDur / 1000.0)
        val ladderVideos = validVideos.filter { it.mimeType == videoMime }.ifEmpty { validVideos }

        return buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append('\n')
            append("""<MPD xmlns="urn:mpeg:dash:schema:mpd:2011" profiles="$profile" type="static" mediaPresentationDuration="$durationIso" minBufferTime="PT1.5S">""")
            append('\n')
            append("""  <Period id="0" duration="$durationIso">""")
            append('\n')
            append("""    <AdaptationSet id="1" contentType="video" mimeType="$videoMime" subsegmentAlignment="true" startWithSAP="1">""")
            append('\n')
            for (v in ladderVideos) {
                val safeVCodecs = escapeXml(v.codecs.ifBlank { if (v.mimeType == "video/webm") "vp9" else "avc1.4d401f" })
                val safeVUrl = escapeXml(v.streamUrl)
                append("""      <Representation id="v_${v.itag}" width="${v.width}" height="${v.height}" frameRate="${v.fps}" bandwidth="${v.bitrateBps.coerceAtLeast(150_000)}" codecs="$safeVCodecs">""")
                append('\n')
                append("""        <BaseURL>$safeVUrl</BaseURL>""")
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

    fun buildVideoDataUri(
        videoTracks: List<VideoTrackOption>,
        durationMs: Long
    ): Uri? {
        val xml = buildVideoOnlyMpdXml(videoTracks, durationMs) ?: return null
        return Uri.parse(encodeHierarchicalMpdUriString(xml))
    }

    internal fun escapeXml(raw: String): String {
        return raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
