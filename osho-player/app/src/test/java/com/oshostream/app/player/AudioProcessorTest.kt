package com.oshostream.app.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class AudioProcessorTest {

    @Test
    fun configure_accepts16BitAndFloatMonoStereoWhenEnabled() {
        val processor = MonoCenterAudioProcessor().apply {
            clarityPreset = ClarityPreset.NATURAL_WARMTH
        }
        val f16 = AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT)
        val fFloat = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
        val unsupported = AudioProcessor.AudioFormat(48_000, 6, C.ENCODING_PCM_FLOAT)

        assertEquals(f16, processor.configure(f16))
        assertEquals(fFloat, processor.configure(fFloat))
        assertEquals(AudioProcessor.AudioFormat.NOT_SET, processor.configure(unsupported))
    }

    @Test
    fun rawPassthrough_isInactiveAndReturnsNotSetWhenAllProcessingOff() {
        val processor = MonoCenterAudioProcessor().apply {
            clarityPreset = ClarityPreset.OFF
            monoEnabled = false
            loudnessMode = LoudnessMode.OFF
            eqBandsDb = listOf(0f, 0f, 0f, 0f, 0f)
        }
        val fFloat = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
        val configured = processor.configure(fFloat)
        assertEquals(AudioProcessor.AudioFormat.NOT_SET, configured)
        assertFalse("Processor must be inactive so Media3 sends raw untouched audio", processor.isActive)
    }

    @Test
    fun floatOutput_rampsSmoothlyAndSumsCenteredMonoWithoutClipping() {
        val processor = MonoCenterAudioProcessor().apply { monoEnabled = true }
        // 1000 Hz sample rate -> 22ms anti-pop fade spans 22 frames
        processor.configure(AudioProcessor.AudioFormat(1_000, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()

        val frames = 30
        val input = ByteBuffer.allocateDirect(frames * 2 * 4).order(ByteOrder.LITTLE_ENDIAN)
        repeat(frames) {
            input.putFloat(1.0f)
            input.putFloat(0.2f)
        }
        input.flip()

        processor.queueInput(input)
        val out = processor.output

        val firstLeft = out.float
        val firstRight = out.float
        assertEquals(firstLeft, firstRight, 1e-5f)
        // First sample sits at the bottom of the raised-cosine fade attack (gain = 0)
        assertEquals(0.0f, firstLeft, 1e-4f)

        // Advance to final frame (past the 22ms ramp) where mid = (1.0 + 0.2) * 0.5 = 0.6
        var lastLeft = 0f
        var lastRight = 0f
        repeat(frames - 1) {
            lastLeft = out.float
            lastRight = out.float
        }
        assertEquals(lastLeft, lastRight, 1e-5f)
        assertTrue("Expected settled centered mono ~0.6 but was $lastLeft", lastLeft in 0.59f..0.61f)
    }

    @Test
    fun pcm16MonoSumming_avoidsInt16OverflowAtMaxAmplitude() {
        val processor = MonoCenterAudioProcessor().apply { monoEnabled = true }
        processor.configure(AudioProcessor.AudioFormat(1_000, 2, C.ENCODING_PCM_16BIT))
        processor.flush()

        // Feed 30 frames past the 22ms fade at max amplitude
        val frames = 30
        val input = ByteBuffer.allocateDirect(frames * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
        repeat(frames) {
            input.putShort(Short.MAX_VALUE)
            input.putShort(Short.MAX_VALUE)
        }
        input.flip()

        processor.queueInput(input)
        val out = processor.output
        var lastL: Short = 0
        var lastR: Short = 0
        repeat(frames) {
            lastL = out.short
            lastR = out.short
        }
        assertEquals(lastL, lastR)
        assertTrue("Expected positive peak near MAX_VALUE without wraparound, got $lastL", lastL > 32_000)
    }

    @Test
    fun commuteClarity_attenuatesRumbleAndMudWhileBoostingVocalPresence() {
        val sampleRate = 48_000
        val processor = MonoCenterAudioProcessor().apply {
            clarityPreset = ClarityPreset.COMMUTE_CLARITY
        }
        processor.configure(AudioProcessor.AudioFormat(sampleRate, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()

        val rumbleRmsRatio = measureSteadySineRmsRatio(processor, sampleRate, freqHz = 60.0, amp = 0.05f, durationMs = 700)
        processor.flush()
        val mudRmsRatio = measureSteadySineRmsRatio(processor, sampleRate, freqHz = 250.0, amp = 0.05f, durationMs = 700)
        processor.flush()
        val vocalRmsRatio = measureSteadySineRmsRatio(processor, sampleRate, freqHz = 2950.0, amp = 0.05f, durationMs = 700)

        assertTrue(
            "Expected 60Hz rumble cut ($rumbleRmsRatio), tighter 250Hz mud ($mudRmsRatio), and 2.95kHz vocal lift ($vocalRmsRatio)",
            rumbleRmsRatio < 0.35f && mudRmsRatio < 1.05f && vocalRmsRatio > 1.45f
        )
        assertTrue("Expected telemetry frames > 0", processor.getTelemetry().processedFrames > 0L)
    }

    @Test
    fun noiseFloorGate_preventsRumblePumpingDuringPauses() {
        val sampleRate = 48_000
        val processor = MonoCenterAudioProcessor().apply {
            clarityPreset = ClarityPreset.COMMUTE_CLARITY
        }
        processor.configure(AudioProcessor.AudioFormat(sampleRate, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()

        // -57 dBFS background hum/room floor sits below -46 dBFS gate -> zero makeup amplification
        val noiseFloorRatio = measureSteadySineRmsRatio(processor, sampleRate, freqHz = 1000.0, amp = 0.002f, durationMs = 700)
        assertTrue("Expected noise floor unamplified (<= 1.05x), got $noiseFloorRatio", noiseFloorRatio <= 1.05f)
    }

    @Test
    fun nightMeditation_liftsWhispersAndSoftLimitsLoudSpikes() {
        val sampleRate = 48_000
        val processor = MonoCenterAudioProcessor().apply {
            clarityPreset = ClarityPreset.NIGHT_MEDITATION
        }
        processor.configure(AudioProcessor.AudioFormat(sampleRate, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()

        // Spoken whisper (-29 dBFS @ 1 kHz) lifted smoothly by RMS makeup once broadcast release settles
        val whisperRatio = measureSteadySineRmsRatio(processor, sampleRate, freqHz = 1000.0, amp = 0.05f, durationMs = 800)
        assertTrue("Expected whisper RMS boost > 1.15x, got $whisperRatio", whisperRatio > 1.15f)

        // Sudden loud burst (0.95f @ 1 kHz) smoothly compressed below Night ceiling
        processor.flush()
        val frames = sampleRate / 2 // 500ms so slow broadcast RMS settles
        val input = ByteBuffer.allocateDirect(frames * 2 * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val s = (0.95 * sin(2.0 * PI * 1000.0 * i / sampleRate)).toFloat()
            input.putFloat(s)
            input.putFloat(s)
        }
        input.flip()
        processor.queueInput(input)
        val out = processor.output
        var steadyMaxPeak = 0f
        var frameIdx = 0
        while (out.remaining() >= 8) {
            val l = abs(out.float)
            out.float
            if (frameIdx > (frames * 3) / 4 && l > steadyMaxPeak) {
                steadyMaxPeak = l
            }
            frameIdx++
        }
        assertTrue("Expected Night ceiling <= 0.72f on steady loud burst, got $steadyMaxPeak", steadyMaxPeak <= 0.72f)
        assertTrue("Expected compressor gain reduction > 2 dB, got ${processor.getTelemetry().gainReductionDb}",
            processor.getTelemetry().gainReductionDb > 2.0f)
    }

    @Test
    fun clarityPresetOff_withMonoPassesAudioUncoloredAfterFade() {
        val sampleRate = 48_000
        val processor = MonoCenterAudioProcessor().apply {
            clarityPreset = ClarityPreset.OFF
            monoEnabled = true
        }
        processor.configure(AudioProcessor.AudioFormat(sampleRate, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()

        val ratio = measureSteadySineRmsRatio(processor, sampleRate, freqHz = 3100.0, amp = 0.25f)
        assertEquals(1.0f, ratio, 0.005f)
    }

    @Test
    fun speechPauseGainTransition_isSmoothWithoutStepJumps() {
        val engine = VoiceClarityEngine()
        val sampleRate = 48_000
        engine.configure(
            sampleRate = sampleRate,
            channels = 2,
            preset = ClarityPreset.COMMUTE_CLARITY,
            loudnessMode = LoudnessMode.NORMAL
        )
        // Drive speech around threshold (-46 dB) oscillating across it
        var maxDelta = 0f
        var prevOut = 0f
        for (i in 0 until sampleRate) {
            val env = if ((i / 2400) % 2 == 0) 0.015 else 0.0025
            val s = (env * sin(2.0 * PI * 400.0 * i / sampleRate)).toFloat()
            engine.processStereo(s, s, isLastInBuffer = false)
            val delta = abs(engine.outLeft - prevOut)
            if (i > 100 && delta > maxDelta) maxDelta = delta
            prevOut = engine.outLeft
        }
        assertTrue("Expected smooth transition without step click (< 0.05), got maxDelta=$maxDelta", maxDelta < 0.05f)
    }

    @Test
    fun custom5BandEq_boostsAndCutsTargetedFrequencies() {
        val sampleRate = 48_000
        val processor = MonoCenterAudioProcessor().apply {
            clarityPreset = ClarityPreset.OFF
            eqBandsDb = listOf(-6f, 0f, 0f, 6f, 0f) // Cut 60Hz, Boost 3.6kHz
        }
        processor.configure(AudioProcessor.AudioFormat(sampleRate, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()

        val bassRatio = measureSteadySineRmsRatio(processor, sampleRate, freqHz = 60.0, amp = 0.08f, durationMs = 400)
        processor.flush()
        val vocalRatio = measureSteadySineRmsRatio(processor, sampleRate, freqHz = 3600.0, amp = 0.08f, durationMs = 400)

        assertTrue("Expected 60Hz cut (<0.65) got $bassRatio", bassRatio < 0.65f)
        assertTrue("Expected 3.6kHz boost (>1.5) got $vocalRatio", vocalRatio > 1.5f)
    }

    @Test
    fun loudnessNormalization_liftsQuietSignalTowardTargetWithoutClipping() {
        val sampleRate = 48_000
        val processor = MonoCenterAudioProcessor().apply {
            clarityPreset = ClarityPreset.OFF
            loudnessMode = LoudnessMode.LOUD
        }
        processor.configure(AudioProcessor.AudioFormat(sampleRate, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()

        val ratio = measureSteadySineRmsRatio(processor, sampleRate, freqHz = 1000.0, amp = 0.02f, durationMs = 600)
        assertTrue("Expected Loud normalization lift (>1.8) on quiet -34dB sine, got $ratio", ratio > 1.8f)
    }

    private fun measureSteadySineRmsRatio(
        processor: MonoCenterAudioProcessor,
        sampleRate: Int,
        freqHz: Double,
        amp: Float,
        durationMs: Int = 250
    ): Float {
        val frames = (sampleRate * durationMs) / 1000
        val measureStart = (frames * 3) / 4
        val input = ByteBuffer.allocateDirect(frames * 2 * 4).order(ByteOrder.LITTLE_ENDIAN)
        var inSumSq = 0.0
        for (i in 0 until frames) {
            val s = (amp * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
            input.putFloat(s)
            input.putFloat(s)
            if (i >= measureStart) inSumSq += (s * s)
        }
        input.flip()
        processor.queueInput(input)
        val out = processor.output
        var outSumSq = 0.0
        var count = 0
        var idx = 0
        while (out.remaining() >= 8) {
            val l = out.float
            out.float
            if (idx >= measureStart) {
                outSumSq += (l * l)
                count++
            }
            idx++
        }
        val inRms = sqrt(inSumSq / count.coerceAtLeast(1))
        val outRms = sqrt(outSumSq / count.coerceAtLeast(1))
        return (outRms / inRms.coerceAtLeast(1e-9)).toFloat()
    }
}
