package com.oshostream.app.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.oshostream.app.data.local.MediaProcessingUtils
import com.oshostream.app.data.remote.SponsorBlockClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class EcosystemUpgradesTest {

    @Test
    fun sponsorBlock_sha256PrefixAndSkipParsing() {
        val vid = "dQw4w9WgXcQ"
        val prefix = SponsorBlockClient.sha256Prefix4(vid)
        assertEquals(4, prefix.length)
        assertTrue(prefix.all { it in '0'..'9' || it in 'a'..'f' })

        val sampleJson = """
            [
              {
                "videoID": "otherVid123",
                "segments": [{"UUID": "u0", "category": "sponsor", "segment": [5.0, 25.0]}]
              },
              {
                "videoID": "$vid",
                "segments": [
                  {"UUID": "u1", "category": "intro", "segment": [0.0, 12.5]},
                  {"UUID": "u2", "category": "sponsor", "segment": [120.0, 165.4]},
                  {"UUID": "u3", "category": "music_offtopic", "segment": [300.0, 320.0]}
                ]
              }
            ]
        """.trimIndent()

        val segs = SponsorBlockClient.parseSkipSegmentsJson(
            rawJson = sampleJson,
            targetVideoId = vid,
            allowedCategories = setOf("sponsor", "intro", "outro")
        )
        assertEquals(2, segs.size)
        assertEquals("intro", segs[0].category)
        assertEquals(12_500L, segs[0].endMs)
        assertEquals("sponsor", segs[1].category)
        assertEquals(120_000L, segs[1].startMs)

        val hit = SponsorBlockClient.findActiveSegment(segs, positionMs = 135_000L, ignoredUuids = emptySet())
        assertNotNull(hit)
        assertEquals("u2", hit?.uuid)

        val afterUndo = SponsorBlockClient.findActiveSegment(segs, positionMs = 135_000L, ignoredUuids = setOf("u2"))
        assertNull(afterUndo)
    }

    @Test
    fun deArrow_parsesCleanTitleAndTimestamp() {
        val json = """
            {
              "titles": [{"title": ">The Real Meaning of Zen Meditation", "votes": 14}],
              "thumbnails": [{"timestamp": 412.5, "votes": 5}]
            }
        """.trimIndent()
        val branding = SponsorBlockClient.parseDeArrowBrandingJson(json)
        assertNotNull(branding)
        assertEquals("The Real Meaning of Zen Meditation", branding?.cleanTitle)
        assertEquals(412.5, branding?.timestampSec ?: 0.0, 0.01)
    }

    @Test
    fun trimSilence_preservesOffPassthroughAndTrimsSustainedDeadAir() {
        val processor = TrimSilenceAudioProcessor()
        val format = AudioProcessor.AudioFormat(16_000, 1, C.ENCODING_PCM_FLOAT)
        assertEquals(AudioProcessor.AudioFormat.NOT_SET, processor.configure(format))

        processor.trimMode = TrimSilenceMode.BALANCED
        assertEquals(format, processor.configure(format))
        processor.flush()

        // 1.5s of dead silence (24,000 samples @ 16kHz): hangover is 280ms (~4480 samples), rest trimmed 3x
        val totalFrames = 24_000
        val input = ByteBuffer.allocateDirect(totalFrames * 4).order(ByteOrder.LITTLE_ENDIAN)
        repeat(totalFrames) { input.putFloat(0f) }
        input.flip()

        processor.queueInput(input)
        val out = processor.output
        val outFrames = out.remaining() / 4
        assertTrue("Expected silence compression: outFrames=$outFrames < $totalFrames", outFrames < totalFrames * 2 / 3)
        assertTrue("Expected positive trimmed silence ms, got ${processor.getTotalTrimmedMs()}", processor.getTotalTrimmedMs() > 300L)

        // When video playback is active, processor MUST bypass completely so audio & video stay in sync.
        processor.suspendForVideo = true
        assertEquals(AudioProcessor.AudioFormat.NOT_SET, processor.configure(format))
        val prevTrimmed = processor.getTotalTrimmedMs()
        val videoInput = ByteBuffer.allocateDirect(totalFrames * 4).order(ByteOrder.LITTLE_ENDIAN)
        repeat(totalFrames) { videoInput.putFloat(0f) }
        videoInput.flip()
        processor.queueInput(videoInput)
        val videoOut = processor.output
        assertEquals(totalFrames, videoOut.remaining() / 4)
        assertEquals(prevTrimmed, processor.getTotalTrimmedMs())
    }

    @Test
    fun trimSilence_handlesTinyDecoderFrameBuffersWithoutCoerceInCrash() {
        val processor = TrimSilenceAudioProcessor().apply {
            trimMode = TrimSilenceMode.BALANCED
        }
        val format16 = AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT)
        assertEquals(format16, processor.configure(format16))
        processor.flush()

        for (frames in listOf(1, 13, 47, 63)) {
            val buf = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
            repeat(frames * 2) { buf.putShort(1200) }
            buf.flip()
            processor.queueInput(buf)
            val out = processor.output
            assertEquals(frames * 4, out.remaining())
        }
    }

    @Test
    fun eq10Band_boostsTargeted1KhzAndInterpolates5To10() {
        val bands10 = EqPresets.normalizeBands10(listOf(0f, 0f, 6f, 0f, 0f))
        assertEquals(10, bands10.size)
        assertEquals(6f, bands10[5], 0.01f) // 1 kHz exact center
        assertEquals(3f, bands10[4], 0.01f) // 500 Hz interpolated

        val sr = 48_000
        val processor = MonoCenterAudioProcessor().apply {
            clarityPreset = ClarityPreset.OFF
            eqBandsDb = List(10) { idx -> if (idx == 5) 6f else 0f }
        }
        processor.configure(AudioProcessor.AudioFormat(sr, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()

        val frames = sr / 4
        val buf = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val s = (0.15 * sin(2.0 * PI * 1000.0 * i / sr)).toFloat()
            buf.putFloat(s)
            buf.putFloat(s)
        }
        buf.flip()
        processor.queueInput(buf)
        val out = processor.output
        var sumSq = 0.0
        var count = 0
        while (out.remaining() >= 8) {
            val l = out.float.toDouble()
            out.float
            if (count > frames / 3) sumSq += l * l
            count++
        }
        val rmsOut = sqrt(sumSq / (count - frames / 3).coerceAtLeast(1))
        val rmsIn = 0.15 / sqrt(2.0)
        assertTrue("Expected 1kHz +6dB boost ($rmsOut > ${rmsIn * 1.4})", rmsOut > rmsIn * 1.4)
    }

    @Test
    fun autoEq_parsesJsonAndSearchesCaseInsensitive() {
        val raw = """
            [
              {"name": "Sony WH-1000XM5", "brand": "Sony", "type": "ANC", "bands10": [-2.8,-4.2,-3.5,-1.6,0.4,2.2,1.8,3.1,2.5,0.8]},
              {"name": "Sennheiser HD 600", "brand": "Sennheiser", "type": "Open-Back", "bands10": [4.8,3.2,0.6,-1.0,-0.8,-0.4,0.2,-1.2,0.4,1.4]}
            ]
        """.trimIndent()
        val parsed = AutoEqRepository.parseJson(raw)
        assertEquals(2, parsed.size)
        val filtered = AutoEqRepository.searchProfiles(parsed, "sony")
        assertEquals(1, filtered.size)
        assertEquals("Sony WH-1000XM5", filtered[0].name)
    }

    @Test
    fun waveformDownsampler_normalizesPeaksAndRoundTripsCsv() {
        val raw = listOf(0.0, 0.25, 0.5, 1.0, 0.1, 0.8)
        val bins = MediaProcessingUtils.downsamplePeaks(raw, targetBins = 4)
        assertEquals(4, bins.size)
        assertTrue(bins.all { it in 4..100 })
        assertTrue(bins.any { it == 100 })
        val csv = MediaProcessingUtils.encodeWaveformCsv(bins)
        assertEquals(bins, MediaProcessingUtils.decodeWaveformCsv(csv))
    }
}
