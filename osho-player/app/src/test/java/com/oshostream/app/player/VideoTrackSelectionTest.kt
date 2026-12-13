package com.oshostream.app.player

import com.oshostream.app.data.remote.AudioTrackOption
import com.oshostream.app.data.remote.VideoTrackOption
import com.oshostream.app.data.remote.YouTubeSpokenClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.services.youtube.ItagItem
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.VideoStream

class VideoTrackSelectionTest {

    private fun buildVideoStream(
        id: String,
        url: String,
        format: MediaFormat,
        resolution: String,
        bitrate: Int,
        codec: String,
        initEnd: Int = 700,
        indexEnd: Int = 3200
    ): VideoStream {
        val h = resolution.removeSuffix("p").toIntOrNull() ?: 360
        val w = (h * 16) / 9
        val itag = ItagItem(id.toIntOrNull() ?: 134, ItagItem.ItagType.VIDEO_ONLY, format, resolution, 30).apply {
            setWidth(w)
            setHeight(h)
            setBitrate(bitrate)
            setCodec(codec)
            setInitStart(0)
            setInitEnd(initEnd)
            setIndexStart(if (initEnd > 0) initEnd + 1 else -1)
            setIndexEnd(indexEnd)
        }
        return VideoStream.Builder()
            .setId(id)
            .setContent(url, true)
            .setMediaFormat(format)
            .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
            .setIsVideoOnly(true)
            .setResolution(resolution)
            .setItagItem(itag)
            .build()
    }

    @Test
    fun extractVideoTrackOptions_ordersAbrLadderCleanlyAndRejectsInvalidRanges() {
        val v1080Mp4 = buildVideoStream("137", "https://example.com/1080.mp4", MediaFormat.MPEG_4, "1080p", 3_200_000, "avc1.640028")
        val v720Mp4 = buildVideoStream("136", "https://example.com/720.mp4", MediaFormat.MPEG_4, "720p", 1_650_000, "avc1.4d401f")
        val v720Webm = buildVideoStream("247", "https://example.com/720.webm", MediaFormat.WEBM, "720p", 1_400_000, "vp9")
        val v480Mp4 = buildVideoStream("135", "https://example.com/480.mp4", MediaFormat.MPEG_4, "480p", 820_000, "avc1.4d401f")
        val v360Mp4 = buildVideoStream("134", "https://example.com/360.mp4", MediaFormat.MPEG_4, "360p", 420_000, "avc1.4d401e")
        val vBroken = buildVideoStream("broken", "https://example.com/broken.mp4", MediaFormat.MPEG_4, "240p", 200_000, "avc1.42", initEnd = -1, indexEnd = -1)

        val ladder = YouTubeSpokenClient.extractVideoTrackOptions(
            listOf(v1080Mp4, v720Webm, vBroken, v480Mp4, v360Mp4, v720Mp4),
            durationMs = 3_600_000L
        )

        assertEquals(listOf(360, 480, 720, 1080), ladder.map { it.height })
        assertTrue(ladder.all { it.mimeType == "video/mp4" })
        assertEquals("https://example.com/720.mp4", ladder.first { it.height == 720 }.streamUrl)
        assertTrue(ladder.first { it.height == 1080 }.bitrateBps > ladder.first { it.height == 360 }.bitrateBps)
        assertFalse(ladder.any { it.height == 240 })
    }

    @Test
    fun dashManifestBuilder_emitsDualAudioAndAbrVideoAdaptationSets() {
        val audio = AudioTrackOption(
            trackKey = "en_orig",
            label = "English (Original)",
            shortBadge = "EN · Orig",
            languageCode = "en",
            isOriginal = true,
            isAutoDubbed = false,
            streamUrl = "https://rr1.googlevideo.com/videoplayback?itag=140&sig=xyz",
            mimeType = "audio/mp4",
            codecs = "mp4a.40.2",
            bitrateBps = 128_000,
            initStart = 0,
            initEnd = 740,
            indexStart = 741,
            indexEnd = 3400,
            durationMs = 3_600_000L
        )
        val videos = listOf(
            VideoTrackOption(134, "360p", 640, 360, 30, 420_000, "video/mp4", "avc1.4d401e", "https://rr1.googlevideo.com/videoplayback?itag=134&a=1", 0, 700, 701, 3100, 3_600_000L),
            VideoTrackOption(136, "720p", 1280, 720, 30, 1_650_000, "video/mp4", "avc1.4d401f", "https://rr1.googlevideo.com/videoplayback?itag=136&a=1", 0, 720, 721, 3200, 3_600_000L)
        )

        val xml = DashManifestBuilder.buildDualAudioVideoMpdXml(audio, videos, 3_600_000L)
        assertNotNull(xml)
        assertTrue(xml!!.contains("""contentType="audio""""))
        assertTrue(xml.contains("""contentType="video""""))
        assertTrue(xml.contains("""id="v_134" width="640" height="360""""))
        assertTrue(xml.contains("""id="v_136" width="1280" height="720""""))
        assertTrue(xml.contains("&amp;a=1"))

        val singleFallback = DashManifestBuilder.buildDualAudioVideoMpdXml(audio, emptyList(), 3_600_000L)
        assertNotNull(singleFallback)
        assertFalse(singleFallback!!.contains("""contentType="video""""))
    }
}
