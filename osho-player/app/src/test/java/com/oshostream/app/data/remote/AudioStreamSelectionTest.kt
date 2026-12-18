package com.oshostream.app.data.remote

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod

class AudioStreamSelectionTest {

  private fun buildStream(
    id: String,
    url: String,
    format: MediaFormat,
    bitrate: Int,
    trackType: AudioTrackType?,
    trackName: String? = null,
    locale: Locale? = null,
  ): AudioStream {
    return AudioStream.Builder()
      .setId(id)
      .setContent(url, true)
      .setMediaFormat(format)
      .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
      .setAverageBitrate(bitrate)
      .setAudioTrackType(trackType)
      .setAudioTrackName(trackName)
      .setAudioLocale(locale)
      .build()
  }

  @Test
  fun pickBestAudioStream_ignoresHigherBitrateDubbedAndDescriptiveTracks() {
    val esDubbed =
      buildStream(
        id = "es-140",
        url = "https://example.com/audio_es_dubbed.m4a",
        format = MediaFormat.M4A,
        bitrate = 136_000,
        trackType = AudioTrackType.DUBBED,
        trackName = "Spanish (auto-dubbed)",
        locale = Locale("es"),
      )
    val hiDubbed =
      buildStream(
        id = "hi-140",
        url = "https://example.com/audio_hi_dubbed.m4a",
        format = MediaFormat.M4A,
        bitrate = 132_000,
        trackType = AudioTrackType.DUBBED,
        trackName = "Hindi (auto-dubbed)",
        locale = Locale("hi"),
      )
    val descriptive =
      buildStream(
        id = "desc-140",
        url = "https://example.com/audio_desc.m4a",
        format = MediaFormat.M4A,
        bitrate = 140_000,
        trackType = AudioTrackType.DESCRIPTIVE,
        trackName = "English descriptive",
        locale = Locale.ENGLISH,
      )
    val original =
      buildStream(
        id = "orig-140",
        url = "https://example.com/audio_original.m4a",
        format = MediaFormat.M4A,
        bitrate = 128_000,
        trackType = AudioTrackType.ORIGINAL,
        trackName = "English original",
        locale = Locale.ENGLISH,
      )

    val hqPicked =
      YouTubeSpokenClient.pickBestAudioStream(
        listOf(esDubbed, hiDubbed, descriptive, original),
        dataSaver = false,
      )
    val saverPicked =
      YouTubeSpokenClient.pickBestAudioStream(
        listOf(esDubbed, hiDubbed, descriptive, original),
        dataSaver = true,
      )

    assertNotNull(hqPicked)
    assertEquals("https://example.com/audio_original.m4a", hqPicked!!.content)
    assertEquals("https://example.com/audio_original.m4a", saverPicked!!.content)
  }

  @Test
  fun extractAudioTrackOptions_normalizesNewPipeKbpsBitratesIntoOrderedBpsAbrRungs() {
    val opusLow =
      buildStream(
        id = "249",
        url = "https://example.com/249.webm",
        format = MediaFormat.WEBMA_OPUS,
        bitrate = 50, // NewPipe kbps
        trackType = AudioTrackType.ORIGINAL,
        locale = Locale.ENGLISH,
      ).apply { /* verify kbps normalization produces 50_000 */ }
    val opusHq =
      buildStream(
        id = "251",
        url = "https://example.com/251.webm",
        format = MediaFormat.WEBMA_OPUS,
        bitrate = 160, // NewPipe kbps
        trackType = AudioTrackType.ORIGINAL,
        locale = Locale.ENGLISH,
      )
    val pickedHq =
      YouTubeSpokenClient.pickBestAudioStream(listOf(opusLow, opusHq), dataSaver = false)
    val pickedSaver =
      YouTubeSpokenClient.pickBestAudioStream(listOf(opusLow, opusHq), dataSaver = true)
    assertEquals("https://example.com/251.webm", pickedHq!!.content)
    assertEquals("https://example.com/249.webm", pickedSaver!!.content)
    assertEquals(160_000, YouTubeStreamResolver.normalizeBitrateBps(pickedHq.averageBitrate))
    assertEquals(50_000, YouTubeStreamResolver.normalizeBitrateBps(pickedSaver.averageBitrate))
  }

  @Test
  fun pickBestAudioStream_prefersUntaggedNativeOverNameLabeledDubbed() {
    val dubbedByName =
      buildStream(
        id = "ta-251",
        url = "https://example.com/audio_tamil_dubbed.webm",
        format = MediaFormat.WEBMA_OPUS,
        bitrate = 160_000,
        trackType = null,
        trackName = "Tamil dubbed",
        locale = Locale("ta"),
      )
    val nativeUntagged =
      buildStream(
        id = "native-140",
        url = "https://example.com/audio_native.m4a",
        format = MediaFormat.M4A,
        bitrate = 128_000,
        trackType = null,
        trackName = null,
        locale = null,
      )

    val picked =
      YouTubeSpokenClient.pickBestAudioStream(
        listOf(dubbedByName, nativeUntagged),
        dataSaver = false,
      )
    assertEquals("https://example.com/audio_native.m4a", picked?.content)
  }

  @Test
  fun extractAudioTrackOptions_ordersOriginalFirstAndDetectsDubbedXtags() {
    val aiHindiDubXtag =
      buildStream(
        id = "hi-140",
        url = "https://example.com/videoplayback?xtags=acont%3Ddubbed%3Alang%3Dhi",
        format = MediaFormat.M4A,
        bitrate = 132_000,
        trackType = null,
        trackName = "Hindi auto-dubbed",
        locale = Locale("hi"),
      )
    val spanishDub =
      buildStream(
        id = "es-140",
        url = "https://example.com/videoplayback?itag=140&lang=es",
        format = MediaFormat.M4A,
        bitrate = 136_000,
        trackType = AudioTrackType.DUBBED,
        trackName = "Spanish",
        locale = Locale("es"),
      )
    val englishOriginal =
      buildStream(
        id = "en-140",
        url = "https://example.com/videoplayback?xtags=acont%3Doriginal%3Alang%3Den",
        format = MediaFormat.M4A,
        bitrate = 128_000,
        trackType = AudioTrackType.ORIGINAL,
        trackName = "English original",
        locale = Locale.ENGLISH,
      )

    val tracks =
      YouTubeSpokenClient.extractAudioTrackOptions(
        listOf(aiHindiDubXtag, spanishDub, englishOriginal),
        dataSaver = false,
      )

    assertEquals(3, tracks.size)
    // Original creator voice MUST come first
    assertEquals("en_orig", tracks[0].trackKey)
    assertEquals(true, tracks[0].isOriginal)
    assertEquals("English (Original)", tracks[0].label)

    // All alternate dubbed tracks remain cleanly selectable in UI switcher
    val labels = tracks.map { it.label }
    assertEquals(true, labels.any { it.contains("Hindi") && it.contains("Dubbed") })
    assertEquals(true, labels.any { it.contains("Spanish") && it.contains("Dubbed") })
  }

  @Test
  fun pickBestAudioStream_prefersHighestQuality256kAndOpusWhenNotDataSaver() {
    val heavy256k =
      buildStream(
        id = "orig-141",
        url = "https://example.com/audio_256k.m4a",
        format = MediaFormat.M4A,
        bitrate = 256_000,
        trackType = AudioTrackType.ORIGINAL,
        trackName = "English original",
        locale = Locale.ENGLISH,
      )
    val opus160k =
      buildStream(
        id = "orig-251",
        url = "https://example.com/audio_160k.webm",
        format = MediaFormat.WEBMA_OPUS,
        bitrate = 160_000,
        trackType = AudioTrackType.ORIGINAL,
        trackName = "English original",
        locale = Locale.ENGLISH,
      )
    val optimal128k =
      buildStream(
        id = "orig-140",
        url = "https://example.com/audio_128k.m4a",
        format = MediaFormat.M4A,
        bitrate = 128_000,
        trackType = AudioTrackType.ORIGINAL,
        trackName = "English original",
        locale = Locale.ENGLISH,
      )

    val pickedHq =
      YouTubeSpokenClient.pickBestAudioStream(
        listOf(heavy256k, opus160k, optimal128k),
        dataSaver = false,
      )
    assertEquals("https://example.com/audio_256k.m4a", pickedHq?.content)

    val pickedOpusHq =
      YouTubeSpokenClient.pickBestAudioStream(listOf(opus160k, optimal128k), dataSaver = false)
    assertEquals("https://example.com/audio_160k.webm", pickedOpusHq?.content)

    val pickedSaver =
      YouTubeSpokenClient.pickBestAudioStream(
        listOf(heavy256k, opus160k, optimal128k),
        dataSaver = true,
      )
    assertEquals("https://example.com/audio_128k.m4a", pickedSaver?.content)
  }

  @Test
  fun extractMuxedAudioFallbackTracks_selectsBestMuxedTrackWhenAdaptiveAudioEmpty() {
    val muxed360 =
      org.schabi.newpipe.extractor.stream.VideoStream.Builder()
        .setId("18")
        .setContent("https://example.com/muxed_360.mp4", true)
        .setMediaFormat(MediaFormat.MPEG_4)
        .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
        .setResolution("360p")
        .setIsVideoOnly(false)
        .build()
    val muxed720 =
      org.schabi.newpipe.extractor.stream.VideoStream.Builder()
        .setId("22")
        .setContent("https://example.com/muxed_720.mp4", true)
        .setMediaFormat(MediaFormat.MPEG_4)
        .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
        .setResolution("720p")
        .setIsVideoOnly(false)
        .build()

    val hqFallback =
      YouTubeSpokenClient.extractMuxedAudioFallbackTracks(
        videoStreams = listOf(muxed720, muxed360),
        dataSaver = false,
        durationMs = 7026_000L,
      )
    assertEquals(1, hqFallback.size)
    assertEquals("https://example.com/muxed_360.mp4", hqFallback.first().streamUrl)
    assertEquals(-1, hqFallback.first().initStart)
    assertEquals(7026_000L, hqFallback.first().durationMs)
  }
}
