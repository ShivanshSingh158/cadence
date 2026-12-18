package com.oshostream.app.player

import com.oshostream.app.data.remote.AudioAbrRung
import com.oshostream.app.data.remote.AudioTrackOption
import com.oshostream.app.data.remote.InnerTubeClientProfile
import com.oshostream.app.data.remote.VideoTrackOption
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.data.remote.YouTubeStreamResolver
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
    indexEnd: Int = 3200,
  ): VideoStream {
    val h = resolution.removeSuffix("p").toIntOrNull() ?: 360
    val w = (h * 16) / 9
    val itag =
      ItagItem(id.toIntOrNull() ?: 134, ItagItem.ItagType.VIDEO_ONLY, format, resolution, 30)
        .apply {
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
    val v1080Mp4 =
      buildVideoStream(
        "137",
        "https://example.com/1080.mp4",
        MediaFormat.MPEG_4,
        "1080p",
        3_200_000,
        "avc1.640028",
      )
    val v720Mp4 =
      buildVideoStream(
        "136",
        "https://example.com/720.mp4",
        MediaFormat.MPEG_4,
        "720p",
        1_650_000,
        "avc1.4d401f",
      )
    val v720Webm =
      buildVideoStream(
        "247",
        "https://example.com/720.webm",
        MediaFormat.WEBM,
        "720p",
        1_400_000,
        "vp9",
      )
    val v480Mp4 =
      buildVideoStream(
        "135",
        "https://example.com/480.mp4",
        MediaFormat.MPEG_4,
        "480p",
        820_000,
        "avc1.4d401f",
      )
    val v360Mp4 =
      buildVideoStream(
        "134",
        "https://example.com/360.mp4",
        MediaFormat.MPEG_4,
        "360p",
        420_000,
        "avc1.4d401e",
      )
    val vBroken =
      buildVideoStream(
        "broken",
        "https://example.com/broken.mp4",
        MediaFormat.MPEG_4,
        "240p",
        200_000,
        "avc1.42",
        initEnd = -1,
        indexEnd = -1,
      )

    val ladder =
      YouTubeSpokenClient.extractVideoTrackOptions(
        listOf(v1080Mp4, v720Webm, vBroken, v480Mp4, v360Mp4, v720Mp4),
        durationMs = 3_600_000L,
      )

    assertEquals(listOf(360, 480, 720, 1080), ladder.map { it.height })
    assertTrue(ladder.all { it.mimeType == "video/mp4" })
    assertEquals("https://example.com/720.mp4", ladder.first { it.height == 720 }.streamUrl)
    assertTrue(
      ladder.first { it.height == 1080 }.bitrateBps > ladder.first { it.height == 360 }.bitrateBps
    )
    assertFalse(ladder.any { it.height == 240 })
  }

  @Test
  fun dashManifestBuilder_emitsDualAudioAndAbrVideoAdaptationSets() {
    val audio =
      AudioTrackOption(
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
        durationMs = 3_600_000L,
      )
    val videos =
      listOf(
        VideoTrackOption(
          134,
          "360p",
          640,
          360,
          30,
          420_000,
          "video/mp4",
          "avc1.4d401e",
          "https://rr1.googlevideo.com/videoplayback?itag=134&a=1",
          0,
          700,
          701,
          3100,
          3_600_000L,
        ),
        VideoTrackOption(
          136,
          "720p",
          1280,
          720,
          30,
          1_650_000,
          "video/mp4",
          "avc1.4d401f",
          "https://rr1.googlevideo.com/videoplayback?itag=136&a=1",
          0,
          720,
          721,
          3200,
          3_600_000L,
        ),
      )

    val xml = DashManifestBuilder.buildDualAudioVideoMpdXml(audio, videos, 3_600_000L)
    assertNotNull(xml)
    assertTrue(xml!!.contains("""contentType="audio""""))
    assertTrue(xml.contains("""contentType="video""""))
    assertTrue(xml.contains("""id="v_134" width="640" height="360""""))
    assertTrue(xml.contains("""id="v_136" width="1280" height="720""""))
    assertTrue(xml.contains("&amp;a=1"))

    val singleFallback =
      DashManifestBuilder.buildDualAudioVideoMpdXml(audio, emptyList(), 3_600_000L)
    assertNotNull(singleFallback)
    assertFalse(singleFallback!!.contains("""contentType="video""""))
  }

  @Test
  fun streamResolverAndMpd_preferCrispVp9LadderAndMatchClientUserAgent() {
    val mixedTracks =
      listOf(
        VideoTrackOption(
          136,
          "720p",
          1280,
          720,
          30,
          1_400_000,
          "video/mp4",
          "avc1.4d401f",
          "https://rr1.googlevideo.com/videoplayback?itag=136&c=ANDROID_VR",
          0,
          700,
          701,
          3100,
          3_600_000L,
        ),
        VideoTrackOption(
          247,
          "720p",
          1280,
          720,
          30,
          1_500_000,
          "video/webm",
          "vp9",
          "https://rr1.googlevideo.com/videoplayback?itag=247&c=ANDROID_VR",
          0,
          700,
          701,
          3100,
          3_600_000L,
        ),
        VideoTrackOption(
          248,
          "1080p",
          1920,
          1080,
          30,
          2_800_000,
          "video/webm",
          "vp9",
          "https://rr1.googlevideo.com/videoplayback?itag=248&c=ANDROID_VR",
          0,
          700,
          701,
          3100,
          3_600_000L,
        ),
        VideoTrackOption(
          271,
          "1440p",
          2560,
          1440,
          30,
          7_200_000,
          "video/webm",
          "vp9",
          "https://rr1.googlevideo.com/videoplayback?itag=271&c=ANDROID_VR",
          0,
          700,
          701,
          3100,
          3_600_000L,
        ),
        VideoTrackOption(
          399,
          "1080p",
          1920,
          1080,
          30,
          2_100_000,
          "video/mp4",
          "av01.0.08M.08",
          "https://rr1.googlevideo.com/videoplayback?itag=399&c=ANDROID_VR",
          0,
          700,
          701,
          3100,
          3_600_000L,
        ),
      )
    val vp9Ladder =
      YouTubeStreamResolver.selectBestVideoTracks(mixedTracks, maxHeight = 2160, preferVp9 = true)
    assertEquals(listOf(720, 1080, 1440), vp9Ladder.map { it.height })
    assertTrue(vp9Ladder.all { it.mimeType == "video/webm" && !it.codecs.startsWith("av01") })

    val audio =
      AudioTrackOption(
        trackKey = "en_orig",
        label = "English",
        shortBadge = "ORIG",
        languageCode = "en",
        isOriginal = true,
        isAutoDubbed = false,
        streamUrl = "https://rr1.googlevideo.com/videoplayback?itag=251&c=ANDROID_VR",
        mimeType = "audio/webm",
        codecs = "opus",
        bitrateBps = 160_000,
        initStart = 0,
        initEnd = 500,
        indexStart = 501,
        indexEnd = 2400,
        durationMs = 3_600_000L,
      )
    val dualXml = DashManifestBuilder.buildDualAudioVideoMpdXml(audio, mixedTracks, 3_600_000L)!!
    assertTrue(dualXml.contains("""mimeType="video/webm""""))
    assertTrue(dualXml.contains("""height="1440""""))
    assertTrue(dualXml.contains("""profiles="urn:webm:dash:profile:webm-on-demand:2012""""))

    val videoOnlyXml = DashManifestBuilder.buildVideoOnlyMpdXml(mixedTracks, 3_600_000L)!!
    assertTrue(videoOnlyXml.contains("""contentType="video""""))
    assertFalse(videoOnlyXml.contains("""contentType="audio""""))
    assertTrue(videoOnlyXml.contains("""profiles="urn:webm:dash:profile:webm-on-demand:2012""""))

    assertEquals(
      InnerTubeClientProfile.ANDROID_VR.userAgent,
      ExoCacheProvider.userAgentForStreamUrl(
        "https://rr1.googlevideo.com/videoplayback?itag=248&c=ANDROID_VR"
      ),
    )
    assertEquals(
      InnerTubeClientProfile.IOS.userAgent,
      ExoCacheProvider.userAgentForStreamUrl(
        "https://rr1.googlevideo.com/videoplayback?itag=140&c=IOS"
      ),
    )
  }

  @Test
  fun dashManifestBuilder_andCacheProvider_emitMultiRungAudioLadderAndIsolateKeys() {
    val lowRung =
      AudioAbrRung(
        itag = 249,
        streamUrl = "https://rr1.googlevideo.com/videoplayback?itag=249&c=VISIONOS",
        mimeType = "audio/webm",
        codecs = "opus",
        bitrateBps = 54_000,
        initStart = 0,
        initEnd = 250,
        indexStart = 251,
        indexEnd = 2200,
      )
    val midRung =
      AudioAbrRung(
        itag = 250,
        streamUrl = "https://rr1.googlevideo.com/videoplayback?itag=250&c=VISIONOS",
        mimeType = "audio/webm",
        codecs = "opus",
        bitrateBps = 72_000,
        initStart = 0,
        initEnd = 255,
        indexStart = 256,
        indexEnd = 2300,
      )
    val hqRung =
      AudioAbrRung(
        itag = 251,
        streamUrl = "https://rr1.googlevideo.com/videoplayback?itag=251&c=VISIONOS",
        mimeType = "audio/webm",
        codecs = "opus",
        bitrateBps = 160_000,
        initStart = 0,
        initEnd = 265,
        indexStart = 266,
        indexEnd = 2500,
      )
    val crossCodecMp4 =
      AudioAbrRung(
        itag = 140,
        streamUrl = "https://rr1.googlevideo.com/videoplayback?itag=140&c=VISIONOS",
        mimeType = "audio/mp4",
        codecs = "mp4a.40.2",
        bitrateBps = 128_000,
        initStart = 0,
        initEnd = 700,
        indexStart = 701,
        indexEnd = 3000,
      )
    val ladder =
      YouTubeStreamResolver.buildSameContainerAudioRungs(
        chosenMimeType = "audio/webm",
        chosenCodecs = "opus",
        candidates = listOf(hqRung, crossCodecMp4, lowRung, midRung),
      )
    assertEquals(listOf(249, 250, 251), ladder.map { it.itag })

    val audioWithLadder =
      AudioTrackOption(
        trackKey = "en_orig",
        label = "Original Audio",
        shortBadge = "ORIG",
        languageCode = "en",
        isOriginal = true,
        isAutoDubbed = false,
        streamUrl = hqRung.streamUrl,
        mimeType = "audio/webm",
        codecs = "opus",
        bitrateBps = 160_000,
        initStart = 0,
        initEnd = 265,
        indexStart = 266,
        indexEnd = 2500,
        durationMs = 1_200_000L,
        abrRungs = ladder,
      )

    val singleXml = DashManifestBuilder.buildSingleTrackMpdXml(audioWithLadder, 1_200_000L)!!
    assertTrue(singleXml.contains("""bandwidth="54000""""))
    assertTrue(singleXml.contains("""bandwidth="72000""""))
    assertTrue(singleXml.contains("""bandwidth="160000""""))
    assertFalse(singleXml.contains("itag=140"))

    ExoCacheProvider.registerAudioAbrCacheKeys("ytv_t:abc123:en_orig", audioWithLadder)
    assertEquals("ytv_t:abc123:en_orig", ExoCacheProvider.lookupStreamCacheKey(hqRung.streamUrl))
    assertEquals("ytv_t:abc123:en_orig:r249", ExoCacheProvider.lookupStreamCacheKey(lowRung.streamUrl))
    assertEquals("ytv_t:abc123:en_orig:r250", ExoCacheProvider.lookupStreamCacheKey(midRung.streamUrl))
  }
}
