package com.oshostream.app.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Pure PCM studio voice processor supporting both 32-bit Float and 16-bit PCM:
 * 1) Applies VoiceClarityEngine (High-Pass rumble cut -> Parametric EQ -> Soft-Knee Broadcast
 *    Compressor + Auto-Makeup -> Soft-Clip True-Peak Limiter) when clarityPreset != OFF.
 * 2) Applies a subtle 22ms raised-cosine anti-pop fade-in after every flush/seek/start.
 * 3) Optionally sums L/R to equal-level centered mono ((L + R) * 0.5).
 */
@OptIn(UnstableApi::class)
class MonoCenterAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var monoEnabled: Boolean = false

    @Volatile
    var clarityPreset: ClarityPreset = ClarityPreset.OFF

    @Volatile
    var eqBandsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f)

    @Volatile
    var loudnessMode: LoudnessMode = LoudnessMode.OFF

    private val dspEngine = VoiceClarityEngine()
    private var fadeSamplesTotal = 0
    private var fadeSamplesElapsed = 0

    fun hasActiveEqOrLoudness(): Boolean =
        loudnessMode != LoudnessMode.OFF || eqBandsDb.any { kotlin.math.abs(it) >= 0.1f }

    /**
     * True when no clarity preset, mono summing, EQ, or loudness normalization is active.
     * In this state [onConfigure] returns [AudioProcessor.AudioFormat.NOT_SET] so Media3
     * marks [isActive] = false and sends bit-accurate raw audio directly to AudioSink / offload.
     */
    fun isAnyProcessingEnabled(): Boolean =
        monoEnabled || clarityPreset != ClarityPreset.OFF || hasActiveEqOrLoudness()

    fun getTelemetry(): DspTelemetry =
        dspEngine.telemetry(
            preset = clarityPreset,
            isFloatInput = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        )

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val supportedEncoding = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val supportedChannels = inputAudioFormat.channelCount == 1 || inputAudioFormat.channelCount == 2
        if (!supportedEncoding || !supportedChannels || !isAnyProcessingEnabled()) {
            fadeSamplesTotal = 0
            fadeSamplesElapsed = 0
            return AudioProcessor.AudioFormat.NOT_SET
        }
        dspEngine.configure(
            inputAudioFormat.sampleRate,
            inputAudioFormat.channelCount,
            clarityPreset,
            eqBandsDb,
            loudnessMode
        )
        return inputAudioFormat
    }

    override fun onFlush() {
        if (!isAnyProcessingEnabled()) {
            fadeSamplesTotal = 0
            fadeSamplesElapsed = 0
            dspEngine.resetState()
            return
        }
        val sr = inputAudioFormat.sampleRate.takeIf { it > 0 } ?: 44_100
        // 22ms raised-cosine soft attack prevents seek/start pops when DSP/mono is active
        fadeSamplesTotal = ((sr * 22L) / 1000L).toInt().coerceAtLeast(1)
        fadeSamplesElapsed = 0
        dspEngine.resetState()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val activePreset = clarityPreset
        val activeEq = eqBandsDb
        val activeLoudness = loudnessMode
        dspEngine.ensureParams(activePreset, activeEq, activeLoudness)

        val outBuffer = replaceOutputBuffer(remaining)
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val channels = inputAudioFormat.channelCount
        val needMono = monoEnabled && channels == 2
        val needDsp = activePreset != ClarityPreset.OFF ||
            activeLoudness != LoudnessMode.OFF ||
            activeEq.any { kotlin.math.abs(it) >= 0.1f }
        val needFade = fadeSamplesElapsed < fadeSamplesTotal

        if (!needMono && !needDsp && !needFade) {
            outBuffer.put(inputBuffer)
            outBuffer.flip()
            return
        }

        if (isFloat) {
            val frameBytes = channels * 4
            while (inputBuffer.remaining() >= frameBytes) {
                val gain = nextFadeGain()
                val isLast = inputBuffer.remaining() < frameBytes * 2
                if (channels == 2) {
                    var left = inputBuffer.float
                    var right = inputBuffer.float
                    if (needMono) {
                        val mid = (left + right) * 0.5f
                        left = mid
                        right = mid
                    }
                    if (needDsp) {
                        dspEngine.processStereo(left, right, isLast)
                        left = dspEngine.outLeft
                        right = dspEngine.outRight
                    }
                    outBuffer.putFloat((left * gain).coerceIn(-1.0f, 1.0f))
                    outBuffer.putFloat((right * gain).coerceIn(-1.0f, 1.0f))
                } else {
                    var sample = inputBuffer.float
                    if (needDsp) {
                        sample = dspEngine.processMonoFrame(sample, isLast)
                    }
                    outBuffer.putFloat((sample * gain).coerceIn(-1.0f, 1.0f))
                }
            }
        } else {
            val frameBytes = channels * 2
            while (inputBuffer.remaining() >= frameBytes) {
                val gain = nextFadeGain()
                val isLast = inputBuffer.remaining() < frameBytes * 2
                if (channels == 2) {
                    var left = inputBuffer.short / 32768.0f
                    var right = inputBuffer.short / 32768.0f
                    if (needMono) {
                        val mid = (left + right) * 0.5f
                        left = mid
                        right = mid
                    }
                    if (needDsp) {
                        dspEngine.processStereo(left, right, isLast)
                        left = dspEngine.outLeft
                        right = dspEngine.outRight
                    }
                    outBuffer.putShort(((left * gain) * 32767.0f).roundToInt().coerceIn(-32768, 32767).toShort())
                    outBuffer.putShort(((right * gain) * 32767.0f).roundToInt().coerceIn(-32768, 32767).toShort())
                } else {
                    var sample = inputBuffer.short / 32768.0f
                    if (needDsp) {
                        sample = dspEngine.processMonoFrame(sample, isLast)
                    }
                    outBuffer.putShort(((sample * gain) * 32767.0f).roundToInt().coerceIn(-32768, 32767).toShort())
                }
            }
        }

        while (inputBuffer.hasRemaining()) {
            outBuffer.put(inputBuffer.get())
        }
        outBuffer.flip()
    }

    private fun nextFadeGain(): Float {
        if (fadeSamplesElapsed >= fadeSamplesTotal) return 1.0f
        val progress = fadeSamplesElapsed.toFloat() / fadeSamplesTotal.toFloat()
        fadeSamplesElapsed++
        // Raised cosine (Hann half-window) 0.0 -> 1.0
        return (0.5 * (1.0 - cos(PI * progress))).toFloat().coerceIn(0f, 1f)
    }
}
