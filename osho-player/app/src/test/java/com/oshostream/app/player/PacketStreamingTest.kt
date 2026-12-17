package com.oshostream.app.player

import androidx.media3.common.C
import com.oshostream.app.data.remote.AudioTrackOption
import java.net.URI
import java.nio.ByteBuffer
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PacketStreamingTest {

  @Test
  fun computeSliceLength_boundsUnsetAndOversizedRequests() {
    val max512 = PacketRangePlanner.PACKET_BYTES_WIFI
    assertEquals(max512, PacketRangePlanner.computeSliceLength(C.LENGTH_UNSET.toLong(), max512))
    assertEquals(max512, PacketRangePlanner.computeSliceLength(60L * 1024L * 1024L, max512))
    assertEquals(3072L, PacketRangePlanner.computeSliceLength(3072L, max512))
    assertEquals(2L * 1024L * 1024L, PacketRangePlanner.STREAM_SLICE_BYTES_WIFI)
  }

  @Test
  fun alignToPacketBoundary_snapsOffsetsToSharedPacketSlots() {
    val p = PacketRangePlanner.PACKET_BYTES_WIFI // 524,288
    assertEquals(0L, PacketRangePlanner.alignToPacketBoundary(1024L, p))
    assertEquals(p, PacketRangePlanner.alignToPacketBoundary(p + 12_345L, p))
    assertEquals(10L * p, PacketRangePlanner.alignToPacketBoundary(10L * p + 500_000L, p))
  }

  @Test
  fun estimateByteOffsetForPosition_maps30MinuteSeekIn1HourPodcast() {
    val oneHourMs = 3_600_000L
    val halfHourMs = 1_800_000L
    val est =
      PacketRangePlanner.estimateByteOffsetForPosition(
        positionMs = halfHourMs,
        durationMs = oneHourMs,
        bitrateBps = 128_000,
        minStartByte = 4_096L,
      )
    // 1800s * (128,000 / 8) = 28,800,000 bytes
    assertEquals(28_800_000L, est)

    val clampedStart =
      PacketRangePlanner.estimateByteOffsetForPosition(
        positionMs = 100L,
        durationMs = oneHourMs,
        bitrateBps = 128_000,
        minStartByte = 4_096L,
      )
    assertEquals(4_096L, clampedStart)
  }

  @Test
  fun parseContentRangeTotalLength_extractsTotalSizeSafely() {
    val headers = mapOf("Content-Range" to listOf("bytes 0-524287/59842100"))
    assertEquals(59_842_100L, BoundedRangeDataSource.parseContentRangeTotalLength(headers))

    val unknownHeaders = mapOf("content-range" to listOf("bytes 0-524287/*"))
    assertNull(BoundedRangeDataSource.parseContentRangeTotalLength(unknownHeaders))
  }

  @Test
  fun dashManifestBuilder_buildsEscapedMpdForYoutubeSeekableAudio() {
    val track =
      AudioTrackOption(
        trackKey = "en_orig",
        label = "English (Original)",
        shortBadge = "EN · Orig",
        languageCode = "en",
        isOriginal = true,
        isAutoDubbed = false,
        streamUrl =
          "https://rr3---sn-gwpa-qxa6.googlevideo.com/videoplayback?expire=1796700000&itag=140&sig=abc&sparams=expire",
        mimeType = "audio/mp4",
        codecs = "mp4a.40.2",
        bitrateBps = 128_000,
        initStart = 0,
        initEnd = 741,
        indexStart = 742,
        indexEnd = 3421,
        durationMs = 3_600_000L,
      )
    val xml = DashManifestBuilder.buildSingleTrackMpdXml(track, 3_600_000L)
    assertNotNull(xml)
    assertTrue(xml!!.contains("""mimeType="audio/mp4""""))
    assertTrue(xml.contains("""indexRange="742-3421""""))
    assertTrue(xml.contains("""<Initialization range="0-741"/>"""))
    assertTrue(xml.contains("&amp;itag=140&amp;sig=abc"))

    val dataUri = DashManifestBuilder.encodeMpdDataUriString(xml)
    assertTrue(dataUri.startsWith("data:application/dash+xml;charset=utf-8;base64,"))
    val decoded =
      String(Base64.getDecoder().decode(dataUri.substringAfter("base64,")), Charsets.UTF_8)
    assertEquals(xml, decoded)
  }

  @Test
  fun dashManifestBuilder_returnsNullWhenRangesMissing() {
    val progressiveOnly =
      AudioTrackOption(
        trackKey = "orig",
        label = "Original Audio",
        shortBadge = "ORIG",
        languageCode = "orig",
        isOriginal = true,
        isAutoDubbed = false,
        streamUrl = "https://oshoworld.com/audio/talk.mp3",
        mimeType = "audio/mpeg",
        initStart = -1,
        initEnd = -1,
        indexStart = -1,
        indexEnd = -1,
        durationMs = 3_000_000L,
      )
    assertNull(DashManifestBuilder.buildSingleTrackMpdXml(progressiveOnly, 3_000_000L))
  }

  @Test
  fun parseMp4SidxBox_extractsExactByteOffsetsForChapters() {
    // 3 subsegments, 32-byte header + 3 * 12-byte entries = 68 bytes total box at file offset 742
    val boxSize = 68
    val buf =
      ByteBuffer.allocate(boxSize)
        .apply {
          putInt(boxSize)
          put('s'.code.toByte())
          put('i'.code.toByte())
          put('d'.code.toByte())
          put('x'.code.toByte())
          putInt(0) // version 0 + flags
          putInt(1) // reference_ID
          putInt(1000) // timescale = 1000 Hz (1 tick = 1 ms)
          putInt(0) // earliest_presentation_time
          putInt(0) // first_offset (immediately after sidx box -> 742 + 68 = 810)
          putShort(0) // reserved
          putShort(3) // reference_count = 3
          // seg 0: 30s, 480_000 bytes -> starts at 810
          putInt(480_000)
          putInt(30_000)
          putInt(0)
          // seg 1: 60s, 960_000 bytes -> starts at 480_810
          putInt(960_000)
          putInt(60_000)
          putInt(0)
          // seg 2: 60s, 960_000 bytes -> starts at 1_440_810
          putInt(960_000)
          putInt(60_000)
          putInt(0)
        }
        .array()

    val segs =
      PacketRangePlanner.parseMp4SidxBox(
        headerBytes = buf,
        bufferFileOffset = 742L,
        expectedSidxFileOffset = 742L,
      )
    assertEquals(3, segs.size)
    assertEquals(810L, segs[0].startByte)
    assertEquals(480_810L, segs[1].startByte)
    assertEquals(30_000L, segs[1].startMs)
    assertEquals(1_440_810L, segs[2].startByte)
    assertEquals(90_000L, segs[2].startMs)

    // Chapter starting at 45s maps directly to seg 1's exact moof start byte (480_810)
    val chByte =
      PacketRangePlanner.resolveByteOffsetForChapter(
        chapterStartMs = 45_000L,
        durationMs = 150_000L,
        bitrateBps = 128_000,
        sidxSegments = segs,
      )
    assertEquals(480_810L, chByte)
  }

  @Test
  fun resolveByteOffsetForChapter_alignsTo256KbWhenNoSidx() {
    assertEquals(
      0L,
      PacketRangePlanner.resolveByteOffsetForChapter(
        chapterStartMs = 0L,
        durationMs = 3_600_000L,
        bitrateBps = 128_000,
      ),
    )
    val midOffset =
      PacketRangePlanner.resolveByteOffsetForChapter(
        chapterStartMs = 1_800_000L,
        durationMs = 3_600_000L,
        bitrateBps = 128_000,
      )
    assertEquals(0L, midOffset % PacketRangePlanner.CHAPTER_PACKET_BYTES)
    assertTrue(midOffset > 28_000_000L)
  }

  @Test
  fun streamSignatureCompatibility_matchesRotatedUrlsAndRejectsMismatchedBitrate() {
    val hq1 = "https://rr1---sn.googlevideo.com/videoplayback?expire=1796700000&itag=140&sig=aaa"
    val hq2 = "https://rr5---sn.googlevideo.com/videoplayback?expire=1796799999&itag=140&sig=bbb"
    val ds = "https://rr1---sn.googlevideo.com/videoplayback?expire=1796700000&itag=139&sig=ccc"

    val sigHq1 = PacketRangePlanner.extractStreamSignature(hq1)
    val sigHq2 = PacketRangePlanner.extractStreamSignature(hq2)
    val sigDs = PacketRangePlanner.extractStreamSignature(ds)

    assertEquals("itag:140", sigHq1)
    assertEquals(sigHq1, sigHq2)
    assertTrue(
      PacketRangePlanner.isStreamSignatureCompatible(sigHq1, sigHq2, 55_000_000L, 55_000_000L)
    )
    assertFalse(
      PacketRangePlanner.isStreamSignatureCompatible(sigDs, sigHq2, 20_000_000L, 55_000_000L)
    )
    assertFalse(
      PacketRangePlanner.isStreamSignatureCompatible(sigHq1, sigHq2, 54_000_000L, 55_000_000L)
    )
  }

  @Test
  fun hierarchicalMpdUri_preservesXmlWithoutOpaqueUriException() {
    val sampleXml =
      """<?xml version="1.0"?><MPD type="static"><BaseURL>https://example.com/a.m4a</BaseURL></MPD>"""
    val uriStr = DashManifestBuilder.encodeHierarchicalMpdUriString(sampleXml)
    assertTrue(uriStr.startsWith("${DashManifestBuilder.MPD_SCHEME}://mpd/manifest.mpd?d="))
    val parsedJavaUri = URI.create(uriStr)
    assertFalse("Must be hierarchical, not opaque", parsedJavaUri.isOpaque)
    assertEquals("mpd", parsedJavaUri.authority)
    val decoded = DashManifestBuilder.decodeHierarchicalMpdBytes(uriStr)
    assertNotNull(decoded)
    assertEquals(sampleXml, String(decoded!!, Charsets.UTF_8))
  }

  @Test
  fun packetRangePlanner_chainsEarlySocketCloseAndFlagsZeroBytePrematureEof() {
    val sliceLen = 524_288L
    val totalLen = 39_621_073L

    // Server closed early at 310 KB of a 512 KB slice when Content-Range total is 39.6 MB: MUST
    // chain.
    assertTrue(
      PacketRangePlanner.shouldChainNextSlice(
        bytesReadInSlice = 310_000L,
        sliceLength = sliceLen,
        nextReadPosition = 310_000L,
        knownTotalStreamLength = totalLen,
        totalRemainingRequested = C.LENGTH_UNSET.toLong(),
      )
    )
    assertFalse(
      PacketRangePlanner.isUnexpectedPrematureEof(
        bytesReadInSlice = 310_000L,
        nextReadPosition = 310_000L,
        knownTotalStreamLength = totalLen,
        totalRemainingRequested = C.LENGTH_UNSET.toLong(),
      )
    )

    // Zero bytes delivered despite Content-Range showing remaining bytes: flag premature EOF so Exo
    // retries.
    assertTrue(
      PacketRangePlanner.isUnexpectedPrematureEof(
        bytesReadInSlice = 0L,
        nextReadPosition = 1_048_576L,
        knownTotalStreamLength = totalLen,
        totalRemainingRequested = C.LENGTH_UNSET.toLong(),
      )
    )
    assertFalse(
      PacketRangePlanner.shouldChainNextSlice(
        bytesReadInSlice = 0L,
        sliceLength = sliceLen,
        nextReadPosition = 1_048_576L,
        knownTotalStreamLength = totalLen,
        totalRemainingRequested = C.LENGTH_UNSET.toLong(),
      )
    )

    // True end of stream reached: neither unexpected EOF nor next-slice chaining.
    assertFalse(
      PacketRangePlanner.isUnexpectedPrematureEof(
        bytesReadInSlice = 0L,
        nextReadPosition = totalLen,
        knownTotalStreamLength = totalLen,
        totalRemainingRequested = C.LENGTH_UNSET.toLong(),
      )
    )
    assertFalse(
      PacketRangePlanner.shouldChainNextSlice(
        bytesReadInSlice = 123_456L,
        sliceLength = sliceLen,
        nextReadPosition = totalLen,
        knownTotalStreamLength = totalLen,
        totalRemainingRequested = C.LENGTH_UNSET.toLong(),
      )
    )
  }

  @Test
  fun userAgentForStreamUrl_andInvalidateVideoHeads_coverEmbeddedAndCleanup() {
    val embeddedUa =
      ExoCacheProvider.userAgentForStreamUrl(
        "https://rr1.googlevideo.com/videoplayback?itag=248&c=WEB_EMBEDDED_PLAYER"
      )
    assertEquals(
      com.oshostream.app.data.remote.InnerTubeSessionManager.DEFAULT_WEB_USER_AGENT,
      embeddedUa,
    )

    val vidUrl = "https://rr1.googlevideo.com/videoplayback?itag=248&c=ANDROID_VR"
    ExoCacheProvider.registerUncachedVideoUrl(vidUrl)
    ExoCacheProvider.registerVideoEpisodeKey(vidUrl, "ytv:testVid123")
    assertTrue(ExoCacheProvider.isUncachedVideoUrl(vidUrl))
    ExoCacheProvider.invalidateVideoHeadsForEpisode("ytv:testVid123")
    assertFalse(ExoCacheProvider.isUncachedVideoUrl(vidUrl))
  }
}
