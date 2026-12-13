package com.oshostream.app.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class TrimSilenceMode(
    val label: String,
    val description: String,
    val hangoverMs: Int,
    val skipStride: Int,
    val thresholdDb: Double
) {
    OFF("Off", "Preserve all original pauses verbatim", 0, 1, -90.0),
    GENTLE("Gentle", "Keep mindful breath pauses; softly trim >0.5s dead air", 500, 2, -45.0),
    BALANCED("Balanced", "Natural podcast pacing with smooth pause compression", 280, 3, -40.0),
    FAST("Fast", "Aggressive dead-air trim for dense lectures & reviews", 160, 4, -36.0)
}

/**
 * Adaptive Pocket-Casts-inspired silence compressor [BaseAudioProcessor]:
 * - Measures short-window RMS energy (~15 ms blocks) across 16-bit PCM or 32-bit Float stereo/mono.
 * - Preserves an asymmetric speech hangover window (`hangoverMs`) so contemplative breaths and
 *   sentence tails in Osho discourses never clip.
 * - Compresses only sustained dead air beyond hangover using stride decimation + smooth entry crossfade,
 *   tracking exact listening time saved (`totalTrimmedMs`).
 */
@OptIn(UnstableApi::class)
class TrimSilenceAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var trimMode: TrimSilenceMode = TrimSilenceMode.OFF

    @Volatile
    var suspendForVideo: Boolean = false

    private val totalTrimmedFrames = AtomicLong(0L)
    private var currentSampleRate = 44_100
    private var currentChannels = 2
    private var bytesPerSample = 4

    // Per-block speech state
    private var consecutiveSilentFrames = 0L
    private var silentStridePhase = 0
    private var wasSkippingSilence = false
    private var wakeRampRemaining = 0
    private var wakeRampTotal = 1

    fun isEnabled(): Boolean = trimMode != TrimSilenceMode.OFF && !suspendForVideo

    fun getTotalTrimmedMs(): Long {
        val sr = currentSampleRate.coerceAtLeast(8_000)
        return (totalTrimmedFrames.get() * 1000L) / sr
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val validEncoding = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val validChannels = inputAudioFormat.channelCount == 1 || inputAudioFormat.channelCount == 2
        if (!validEncoding || !validChannels || !isEnabled()) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        currentSampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8_000)
        currentChannels = inputAudioFormat.channelCount
        bytesPerSample = if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        wakeRampTotal = (currentSampleRate * 12 / 1000).coerceAtLeast(16) // 12 ms speech re-entry fade
        return inputAudioFormat
    }

    override fun onFlush() {
        consecutiveSilentFrames = 0L
        silentStridePhase = 0
        wasSkippingSilence = false
        wakeRampRemaining = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val mode = trimMode
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val frameBytes = bytesPerSample * currentChannels
        if (!isEnabled() || frameBytes <= 0) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val frameCount = remaining / frameBytes
        if (frameCount <= 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }

        val sr = currentSampleRate.coerceAtLeast(8_000)
        val hangoverFrames = (sr.toLong() * mode.hangoverMs) / 1000L
        val blockFrames = (sr * 15 / 1000).coerceAtLeast(1).coerceAtMost(frameCount)
        val out = replaceOutputBuffer(frameCount * frameBytes)
        val startPos = inputBuffer.position()
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT

        var cursor = 0
        while (cursor < frameCount) {
            val blockEnd = (cursor + blockFrames).coerceAtMost(frameCount)
            val len = blockEnd - cursor
            val rmsDb = measureBlockRmsDb(inputBuffer, startPos, cursor, len, currentChannels, isFloat)

            val isSilence = rmsDb < mode.thresholdDb
            if (isSilence) {
                consecutiveSilentFrames += len
                val inTrimZone = consecutiveSilentFrames > hangoverFrames
                if (inTrimZone) {
                    wasSkippingSilence = true
                    var emitted = 0
                    for (f in cursor until blockEnd) {
                        if (silentStridePhase == 0) {
                            copyFrame(inputBuffer, out, startPos + f * frameBytes, currentChannels, isFloat, gain = 1f)
                            emitted++
                        }
                        silentStridePhase = (silentStridePhase + 1) % mode.skipStride
                    }
                    totalTrimmedFrames.addAndGet((len - emitted).toLong().coerceAtLeast(0L))
                } else {
                    for (f in cursor until blockEnd) {
                        copyFrame(inputBuffer, out, startPos + f * frameBytes, currentChannels, isFloat, gain = 1f)
                    }
                }
            } else {
                if (wasSkippingSilence) {
                    wakeRampRemaining = wakeRampTotal
                    wasSkippingSilence = false
                }
                consecutiveSilentFrames = 0L
                silentStridePhase = 0
                for (f in cursor until blockEnd) {
                    val gain = if (wakeRampRemaining > 0) {
                        val elapsed = wakeRampTotal - wakeRampRemaining
                        wakeRampRemaining--
                        (elapsed.toFloat() / wakeRampTotal.toFloat()).coerceIn(0f, 1f)
                    } else 1f
                    copyFrame(inputBuffer, out, startPos + f * frameBytes, currentChannels, isFloat, gain = gain)
                }
            }
            cursor = blockEnd
        }

        inputBuffer.position(startPos + frameCount * frameBytes)
        out.flip()
    }

    private fun measureBlockRmsDb(
        buf: ByteBuffer,
        basePos: Int,
        startFrame: Int,
        lenFrames: Int,
        channels: Int,
        isFloat: Boolean
    ): Double {
        var sumSq = 0.0
        val count = lenFrames * channels
        val stride = bytesPerSample * channels
        for (f in startFrame until startFrame + lenFrames) {
            val framePos = basePos + f * stride
            if (isFloat) {
                val l = buf.getFloat(framePos).toDouble()
                sumSq += l * l
                if (channels == 2) {
                    val r = buf.getFloat(framePos + 4).toDouble()
                    sumSq += r * r
                }
            } else {
                val l = buf.getShort(framePos).toDouble() / 32768.0
                sumSq += l * l
                if (channels == 2) {
                    val r = buf.getShort(framePos + 2).toDouble() / 32768.0
                    sumSq += r * r
                }
            }
        }
        val rms = sqrt((sumSq / count.coerceAtLeast(1)).coerceAtLeast(1e-12))
        return 20.0 * log10(rms)
    }

    private fun copyFrame(
        src: ByteBuffer,
        dst: ByteBuffer,
        frameOffset: Int,
        channels: Int,
        isFloat: Boolean,
        gain: Float
    ) {
        if (isFloat) {
            val l = src.getFloat(frameOffset) * gain
            dst.putFloat(l)
            if (channels == 2) {
                val r = src.getFloat(frameOffset + 4) * gain
                dst.putFloat(r)
            }
        } else {
            val l = (src.getShort(frameOffset) * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            dst.putShort(l)
            if (channels == 2) {
                val r = (src.getShort(frameOffset + 2) * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                dst.putShort(r)
            }
        }
    }
}
