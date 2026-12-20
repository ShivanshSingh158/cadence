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

  @Volatile var monoEnabled: Boolean = false

  @Volatile var clarityPreset: ClarityPreset = ClarityPreset.OFF

  @Volatile var eqBandsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f)

  @Volatile var loudnessMode: LoudnessMode = LoudnessMode.OFF

  private val dspEngine = VoiceClarityEngine()
  private var fadeSamplesTotal = 0
  private var fadeSamplesElapsed = 0
  private var fadeTable = FloatArray(0)
  private var scratchFloats = FloatArray(0)
  private var scratchShorts = ShortArray(0)

  private fun ensureFloatScratch(count: Int) {
    if (scratchFloats.size < count) scratchFloats = FloatArray(count)
  }

  private fun ensureShortScratch(count: Int) {
    if (scratchShorts.size < count) scratchShorts = ShortArray(count)
  }

  fun hasActiveEqOrLoudness(): Boolean {
    if (loudnessMode != LoudnessMode.OFF) return true
    val bands = eqBandsDb
    for (i in 0 until bands.size) {
      if (kotlin.math.abs(bands[i]) >= 0.1f) return true
    }
    return false
  }

  /**
   * True when no clarity preset, mono summing, EQ, or loudness normalization is active. In this
   * state [onConfigure] returns [AudioProcessor.AudioFormat.NOT_SET] so Media3 marks [isActive] =
   * false and sends bit-accurate raw audio directly to AudioSink / offload.
   */
  fun isAnyProcessingEnabled(): Boolean =
    monoEnabled || clarityPreset != ClarityPreset.OFF || hasActiveEqOrLoudness()

  fun getTelemetry(): DspTelemetry =
    dspEngine.telemetry(
      preset = clarityPreset,
      isFloatInput = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT,
    )

  override fun onConfigure(
    inputAudioFormat: AudioProcessor.AudioFormat
  ): AudioProcessor.AudioFormat {
    val supportedEncoding =
      inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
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
      loudnessMode,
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
    // 22ms raised-cosine soft attack prevents seek/start pops without per-sample cos() calls
    val total = ((sr * 22L) / 1000L).toInt().coerceAtLeast(1)
    fadeSamplesTotal = total
    fadeSamplesElapsed = 0
    if (fadeTable.size != total) {
      fadeTable =
        FloatArray(total) { idx ->
          (0.5 * (1.0 - cos(PI * idx.toDouble() / total.toDouble()))).toFloat().coerceIn(0f, 1f)
        }
    }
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
    var hasActiveEq = false
    for (i in 0 until activeEq.size) {
      if (kotlin.math.abs(activeEq[i]) >= 0.1f) {
        hasActiveEq = true
        break
      }
    }
    val needDsp =
      activePreset != ClarityPreset.OFF ||
        activeLoudness != LoudnessMode.OFF ||
        hasActiveEq
    val needFade = fadeSamplesElapsed < fadeSamplesTotal

    if (!needMono && !needDsp && !needFade) {
      outBuffer.put(inputBuffer)
      outBuffer.flip()
      return
    }

    if (isFloat) {
      val frameBytes = channels * 4
      val frames = remaining / frameBytes
      val count = frames * channels
      if (count > 0) {
        ensureFloatScratch(count)
        inputBuffer.asFloatBuffer().get(scratchFloats, 0, count)
        inputBuffer.position(inputBuffer.position() + count * 4)
        var i = 0
        while (i < count) {
          val gain = nextFadeGain()
          val isLast = i >= count - channels
          if (channels == 2) {
            var left = scratchFloats[i]
            var right = scratchFloats[i + 1]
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
            scratchFloats[i] = (left * gain).coerceIn(-1.0f, 1.0f)
            scratchFloats[i + 1] = (right * gain).coerceIn(-1.0f, 1.0f)
            i += 2
          } else {
            var sample = scratchFloats[i]
            if (needDsp) {
              sample = dspEngine.processMonoFrame(sample, isLast)
            }
            scratchFloats[i] = (sample * gain).coerceIn(-1.0f, 1.0f)
            i++
          }
        }
        outBuffer.asFloatBuffer().put(scratchFloats, 0, count)
        outBuffer.position(outBuffer.position() + count * 4)
      }
    } else {
      val frameBytes = channels * 2
      val frames = remaining / frameBytes
      val count = frames * channels
      if (count > 0) {
        ensureShortScratch(count)
        inputBuffer.asShortBuffer().get(scratchShorts, 0, count)
        inputBuffer.position(inputBuffer.position() + count * 2)
        val invShort = 1.0f / 32768.0f
        var i = 0
        while (i < count) {
          val gain = nextFadeGain()
          val isLast = i >= count - channels
          if (channels == 2) {
            var left = scratchShorts[i] * invShort
            var right = scratchShorts[i + 1] * invShort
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
            scratchShorts[i] =
              ((left * gain) * 32767.0f).roundToInt().coerceIn(-32768, 32767).toShort()
            scratchShorts[i + 1] =
              ((right * gain) * 32767.0f).roundToInt().coerceIn(-32768, 32767).toShort()
            i += 2
          } else {
            var sample = scratchShorts[i] * invShort
            if (needDsp) {
              sample = dspEngine.processMonoFrame(sample, isLast)
            }
            scratchShorts[i] =
              ((sample * gain) * 32767.0f).roundToInt().coerceIn(-32768, 32767).toShort()
            i++
          }
        }
        outBuffer.asShortBuffer().put(scratchShorts, 0, count)
        outBuffer.position(outBuffer.position() + count * 2)
      }
    }

    while (inputBuffer.hasRemaining()) {
      outBuffer.put(inputBuffer.get())
    }
    outBuffer.flip()
  }

  private fun nextFadeGain(): Float {
    val idx = fadeSamplesElapsed
    if (idx >= fadeSamplesTotal) return 1.0f
    fadeSamplesElapsed = idx + 1
    return if (idx < fadeTable.size) fadeTable[idx] else 1.0f
  }
}
