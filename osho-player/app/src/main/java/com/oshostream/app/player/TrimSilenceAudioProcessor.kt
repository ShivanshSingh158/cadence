package com.oshostream.app.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Adaptive Pocket-Casts-inspired silence compressor [BaseAudioProcessor]:
 * - Measures short-window RMS energy (~15 ms blocks) across 16-bit PCM or 32-bit Float stereo/mono.
 * - Preserves an asymmetric speech hangover window (`hangoverMs`) so contemplative breaths and
 *   sentence tails in Osho discourses never clip.
 * - Compresses only sustained dead air beyond hangover using stride decimation + smooth entry
 *   crossfade, tracking exact listening time saved (`totalTrimmedMs`).
 */
@OptIn(UnstableApi::class)
class TrimSilenceAudioProcessor : BaseAudioProcessor() {

  @Volatile var trimMode: TrimSilenceMode = TrimSilenceMode.OFF

  @Volatile var suspendForVideo: Boolean = false

  private val totalTrimmedFrames = AtomicLong(0L)
  @Volatile private var currentSampleRate = 44_100
  private var currentChannels = 2
  private var bytesPerSample = 4

  // Per-block speech state
  private var consecutiveSilentFrames = 0L
  private var silentStridePhase = 0
  private var wasSkippingSilence = false
  private var wakeRampRemaining = 0
  private var wakeRampTotal = 1
  private var inFloats = FloatArray(0)
  private var outFloats = FloatArray(0)
  private var inShorts = ShortArray(0)
  private var outShorts = ShortArray(0)

  private fun ensureFloatScratch(count: Int) {
    if (inFloats.size < count) {
      inFloats = FloatArray(count)
      outFloats = FloatArray(count)
    }
  }

  private fun ensureShortScratch(count: Int) {
    if (inShorts.size < count) {
      inShorts = ShortArray(count)
      outShorts = ShortArray(count)
    }
  }

  fun isEnabled(): Boolean = trimMode != TrimSilenceMode.OFF && !suspendForVideo

  fun getTotalTrimmedMs(): Long {
    val sr = currentSampleRate.coerceAtLeast(8_000)
    return (totalTrimmedFrames.get() * 1000L) / sr
  }

  override fun onConfigure(
    inputAudioFormat: AudioProcessor.AudioFormat
  ): AudioProcessor.AudioFormat {
    val validEncoding =
      inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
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
    if (mode == TrimSilenceMode.OFF || suspendForVideo || frameBytes <= 0) {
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
    val channels = currentChannels
    val totalSamples = frameCount * channels
    val out = replaceOutputBuffer(frameCount * frameBytes)
    val startPos = inputBuffer.position()
    val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
    var outSamples = 0

    if (isFloat) {
      ensureFloatScratch(totalSamples)
      inputBuffer.asFloatBuffer().get(inFloats, 0, totalSamples)
      var cursor = 0
      while (cursor < frameCount) {
        val blockEnd = (cursor + blockFrames).coerceAtMost(frameCount)
        val len = blockEnd - cursor
        val avgPower = measureBlockPowerFloat(inFloats, cursor * channels, len * channels)
        if (avgPower < mode.thresholdLinearSq) {
          consecutiveSilentFrames += len
          if (consecutiveSilentFrames > hangoverFrames) {
            wasSkippingSilence = true
            var emitted = 0
            for (f in cursor until blockEnd) {
              if (silentStridePhase == 0) {
                val base = f * channels
                outFloats[outSamples++] = inFloats[base]
                if (channels == 2) outFloats[outSamples++] = inFloats[base + 1]
                emitted++
              }
              silentStridePhase = (silentStridePhase + 1) % mode.skipStride
            }
            totalTrimmedFrames.addAndGet((len - emitted).toLong().coerceAtLeast(0L))
          } else {
            val copyCount = len * channels
            System.arraycopy(inFloats, cursor * channels, outFloats, outSamples, copyCount)
            outSamples += copyCount
          }
        } else {
          if (wasSkippingSilence) {
            wakeRampRemaining = wakeRampTotal
            wasSkippingSilence = false
          }
          consecutiveSilentFrames = 0L
          silentStridePhase = 0
          for (f in cursor until blockEnd) {
            val gain =
              if (wakeRampRemaining > 0) {
                val elapsed = wakeRampTotal - wakeRampRemaining
                wakeRampRemaining--
                (elapsed.toFloat() / wakeRampTotal.toFloat()).coerceIn(0f, 1f)
              } else 1f
            val base = f * channels
            outFloats[outSamples++] = inFloats[base] * gain
            if (channels == 2) outFloats[outSamples++] = inFloats[base + 1] * gain
          }
        }
        cursor = blockEnd
      }
      out.asFloatBuffer().put(outFloats, 0, outSamples)
      out.position(outSamples * 4)
    } else {
      ensureShortScratch(totalSamples)
      inputBuffer.asShortBuffer().get(inShorts, 0, totalSamples)
      var cursor = 0
      while (cursor < frameCount) {
        val blockEnd = (cursor + blockFrames).coerceAtMost(frameCount)
        val len = blockEnd - cursor
        val avgPower = measureBlockPowerShort(inShorts, cursor * channels, len * channels)
        if (avgPower < mode.thresholdLinearSq) {
          consecutiveSilentFrames += len
          if (consecutiveSilentFrames > hangoverFrames) {
            wasSkippingSilence = true
            var emitted = 0
            for (f in cursor until blockEnd) {
              if (silentStridePhase == 0) {
                val base = f * channels
                outShorts[outSamples++] = inShorts[base]
                if (channels == 2) outShorts[outSamples++] = inShorts[base + 1]
                emitted++
              }
              silentStridePhase = (silentStridePhase + 1) % mode.skipStride
            }
            totalTrimmedFrames.addAndGet((len - emitted).toLong().coerceAtLeast(0L))
          } else {
            val copyCount = len * channels
            System.arraycopy(inShorts, cursor * channels, outShorts, outSamples, copyCount)
            outSamples += copyCount
          }
        } else {
          if (wasSkippingSilence) {
            wakeRampRemaining = wakeRampTotal
            wasSkippingSilence = false
          }
          consecutiveSilentFrames = 0L
          silentStridePhase = 0
          for (f in cursor until blockEnd) {
            val gain =
              if (wakeRampRemaining > 0) {
                val elapsed = wakeRampTotal - wakeRampRemaining
                wakeRampRemaining--
                (elapsed.toFloat() / wakeRampTotal.toFloat()).coerceIn(0f, 1f)
              } else 1f
            val base = f * channels
            outShorts[outSamples++] =
              (inShorts[base] * gain)
                .roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            if (channels == 2) {
              outShorts[outSamples++] =
                (inShorts[base + 1] * gain)
                  .roundToInt()
                  .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                  .toShort()
            }
          }
        }
        cursor = blockEnd
      }
      out.asShortBuffer().put(outShorts, 0, outSamples)
      out.position(outSamples * 2)
    }

    inputBuffer.position(startPos + frameCount * frameBytes)
    out.flip()
  }

  private fun measureBlockPowerFloat(samples: FloatArray, startIdx: Int, count: Int): Double {
    var sumSq = 0.0
    val end = startIdx + count
    for (i in startIdx until end) {
      val s = samples[i].toDouble()
      sumSq += s * s
    }
    return sumSq / count.coerceAtLeast(1)
  }

  private fun measureBlockPowerShort(samples: ShortArray, startIdx: Int, count: Int): Double {
    var sumSq = 0.0
    val invShort = 1.0 / 32768.0
    val end = startIdx + count
    for (i in startIdx until end) {
      val s = samples[i] * invShort
      sumSq += s * s
    }
    return sumSq / count.coerceAtLeast(1)
  }
}
