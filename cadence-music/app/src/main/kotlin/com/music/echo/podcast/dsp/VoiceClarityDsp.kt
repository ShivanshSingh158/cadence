package echo.music.iad1tya.podcast.dsp

import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/** Opt-in spoken-word voice clarity presets (strictly OFF by default; bypassed for music). */
enum class ClarityPreset(val label: String) {
  OFF("Off"),
  NATURAL_WARMTH("Natural"),
  NIGHT_MEDITATION("Night"),
  COMMUTE_CLARITY("Boost"),
}

/** Optional loudness target mode for spoken episodes (OFF by default). */
enum class LoudnessMode(val targetRmsDb: Double?, val ceilingLinear: Double) {
  OFF(null, 0.96),
  PODCAST_NORMAL(-16.0, 0.94),
  NIGHT_GENTLE(-18.0, 0.72),
}

/** Optional dead-air silence compression modes for spoken episodes (OFF by default). */
enum class TrimSilenceMode(
  val label: String,
  val hangoverMs: Long,
  val thresholdLinearSq: Double,
  val skipStride: Int,
) {
  OFF("Off", 0L, 0.0, 1),
  GENTLE("Mild", 320L, 0.00018, 2),
  MEDIUM("Medium", 220L, 0.00035, 3),
  MAD("Max", 140L, 0.00060, 4),
}

data class DspTelemetry(
  val preset: ClarityPreset,
  val sampleRateHz: Int,
  val channelCount: Int,
  val isFloatPipeline: Boolean,
  val gainReductionDb: Float,
  val outputLevelDb: Float,
  val processedFrames: Long,
)

/** Double-precision Transposed Direct Form II Biquad filter (supports 1 or 2 channels). */
internal class StereoBiquad {
  private var b0 = 1.0
  private var b1 = 0.0
  private var b2 = 0.0
  private var a1 = 0.0
  private var a2 = 0.0

  private var z1L = 0.0
  private var z2L = 0.0
  private var z1R = 0.0
  private var z2R = 0.0

  fun resetState() {
    z1L = 0.0
    z2L = 0.0
    z1R = 0.0
    z2R = 0.0
  }

  fun setHighPass(sampleRate: Double, freqHz: Double, q: Double = 0.7071) {
    val fc = freqHz.coerceIn(20.0, sampleRate * 0.42)
    val w0 = 2.0 * PI * fc / sampleRate
    val cosW0 = cos(w0)
    val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.1))
    val a0 = 1.0 + alpha
    b0 = ((1.0 + cosW0) * 0.5) / a0
    b1 = -(1.0 + cosW0) / a0
    b2 = b0
    a1 = (-2.0 * cosW0) / a0
    a2 = (1.0 - alpha) / a0
  }

  fun setPeakingEq(sampleRate: Double, freqHz: Double, q: Double, gainDb: Double) {
    if (abs(gainDb) < 0.01) {
      setBypass()
      return
    }
    val fc = freqHz.coerceIn(20.0, sampleRate * 0.42)
    val a = 10.0.pow(gainDb / 40.0)
    val w0 = 2.0 * PI * fc / sampleRate
    val cosW0 = cos(w0)
    val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.1))
    val a0 = 1.0 + alpha / a
    b0 = (1.0 + alpha * a) / a0
    b1 = (-2.0 * cosW0) / a0
    b2 = (1.0 - alpha * a) / a0
    a1 = (-2.0 * cosW0) / a0
    a2 = (1.0 - alpha / a) / a0
  }

  fun setHighShelf(sampleRate: Double, freqHz: Double, slope: Double, gainDb: Double) {
    if (abs(gainDb) < 0.01) {
      setBypass()
      return
    }
    val fc = freqHz.coerceIn(20.0, sampleRate * 0.45)
    val a = 10.0.pow(gainDb / 40.0)
    val w0 = 2.0 * PI * fc / sampleRate
    val cosW0 = cos(w0)
    val sinW0 = sin(w0)
    val s = slope.coerceIn(0.25, 1.0)
    val inner = ((a + 1.0 / a) * (1.0 / s - 1.0) + 2.0).coerceAtLeast(0.01)
    val alpha = (sinW0 * 0.5) * sqrt(inner)
    val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
    val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
    b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
    b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
    b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
    a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
    a2 = ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
  }

  private fun setBypass() {
    b0 = 1.0
    b1 = 0.0
    b2 = 0.0
    a1 = 0.0
    a2 = 0.0
  }

  fun processLeft(x: Double): Double {
    val y = b0 * x + z1L
    val nz1 = b1 * x - a1 * y + z2L
    val nz2 = b2 * x - a2 * y
    z1L = if (abs(nz1) < 1e-18) 0.0 else nz1
    z2L = if (abs(nz2) < 1e-18) 0.0 else nz2
    return y
  }

  fun processRight(x: Double): Double {
    val y = b0 * x + z1R
    val nz1 = b1 * x - a1 * y + z2R
    val nz2 = b2 * x - a2 * y
    z1R = if (abs(nz1) < 1e-18) 0.0 else nz1
    z2R = if (abs(nz2) < 1e-18) 0.0 else nz2
    return y
  }
}

internal data class ClarityProfile(
  val hpfHz: Double,
  val mudCutHz: Double,
  val mudCutQ: Double,
  val mudCutDb: Double,
  val clarityHz: Double,
  val clarityQ: Double,
  val clarityDb: Double,
  val hissShelfHz: Double,
  val hissShelfDb: Double,
  val compThresholdDb: Double,
  val compRatio: Double,
  val compKneeDb: Double,
  val rmsWindowMs: Double,
  val gainAttackMs: Double,
  val gainReleaseMs: Double,
  val activeSpeechGateDb: Double,
  val makeupDb: Double,
  val ceilingLinear: Double,
)

/**
 * Pure Kotlin Studio Voice DSP Chain ported from `osho-player`.
 * Applies ONLY to spoken podcast episodes when explicitly enabled by the user (default OFF).
 * Strictly bypassed for music playback so music EQ and ReplayGain remain untouched.
 */
class VoiceClarityEngine {
  private val hpf = StereoBiquad()
  private val mudDip = StereoBiquad()
  private val clarityBell = StereoBiquad()
  private val hissShelf = StereoBiquad()

  @Volatile private var sampleRateHz = 44_100
  @Volatile private var channelCount = 2
  private var configuredPreset = ClarityPreset.OFF
  private var configuredLoudnessMode = LoudnessMode.OFF
  private var profile: ClarityProfile? = null

  private var rmsSq = 0.0
  private var rmsCoeff = 0.999
  private var smoothedGainDb = 0.0
  private var cachedGainLinear = 1.0
  private var gainUpdateCounter = 0
  private var gainAttackCoeff = 0.999
  private var gainReleaseCoeff = 0.9999

  @Volatile private var latestGainReductionDb = 0f
  @Volatile private var latestOutputLevelDb = -60f
  private val totalProcessedFrames = AtomicLong(0L)
  private var pendingFrames = 0L

  var outLeft: Float = 0f
    private set
  var outRight: Float = 0f
    private set

  fun configure(
    sampleRate: Int,
    channels: Int,
    preset: ClarityPreset,
    loudnessMode: LoudnessMode = LoudnessMode.OFF,
  ) {
    sampleRateHz = sampleRate.coerceAtLeast(8_000)
    channelCount = channels.coerceIn(1, 2)
    applyParams(preset, loudnessMode, forceRecompute = true)
    resetState()
  }

  fun resetState() {
    hpf.resetState()
    mudDip.resetState()
    clarityBell.resetState()
    hissShelf.resetState()
    rmsSq = 0.0
    smoothedGainDb = 0.0
    cachedGainLinear = 1.0
    gainUpdateCounter = 0
    latestGainReductionDb = 0f
    if (pendingFrames > 0L) {
      totalProcessedFrames.addAndGet(pendingFrames)
      pendingFrames = 0L
    }
  }

  fun ensureParams(preset: ClarityPreset, loudnessMode: LoudnessMode) {
    if (configuredPreset != preset || configuredLoudnessMode != loudnessMode) {
      applyParams(preset, loudnessMode, forceRecompute = false)
    }
  }

  fun telemetry(preset: ClarityPreset, isFloatInput: Boolean): DspTelemetry =
    DspTelemetry(
      preset = preset,
      sampleRateHz = sampleRateHz,
      channelCount = channelCount,
      isFloatPipeline = isFloatInput,
      gainReductionDb = latestGainReductionDb,
      outputLevelDb = latestOutputLevelDb,
      processedFrames = totalProcessedFrames.get(),
    )

  private fun applyParams(
    preset: ClarityPreset,
    loudnessMode: LoudnessMode,
    forceRecompute: Boolean,
  ) {
    if (!forceRecompute && configuredPreset == preset && configuredLoudnessMode == loudnessMode) {
      return
    }
    configuredPreset = preset
    configuredLoudnessMode = loudnessMode
    val sr = sampleRateHz.toDouble()
    val next = profileFor(preset)
    profile = next
    val rmsWindow = next?.rmsWindowMs ?: 110.0
    val attack = next?.gainAttackMs ?: 55.0
    val release = next?.gainReleaseMs ?: 600.0
    rmsCoeff = exp(-1.0 / (sr * (rmsWindow / 1000.0)).coerceAtLeast(1.0))
    gainAttackCoeff = exp(-1.0 / (sr * (attack / 1000.0)).coerceAtLeast(1.0))
    gainReleaseCoeff = exp(-1.0 / (sr * (release / 1000.0)).coerceAtLeast(1.0))
    if (next == null) {
      if (loudnessMode == LoudnessMode.OFF) {
        smoothedGainDb = 0.0
        latestGainReductionDb = 0f
      }
      return
    }
    hpf.setHighPass(sr, next.hpfHz, q = 0.7071)
    mudDip.setPeakingEq(sr, next.mudCutHz, next.mudCutQ, next.mudCutDb)
    clarityBell.setPeakingEq(sr, next.clarityHz, next.clarityQ, next.clarityDb)
    hissShelf.setHighShelf(sr, next.hissShelfHz, slope = 0.707, gainDb = next.hissShelfDb)
  }

  fun processMonoFrame(sample: Float, isLastInBuffer: Boolean): Float {
    pendingFrames++
    if (isLastInBuffer) {
      totalProcessedFrames.addAndGet(pendingFrames)
      pendingFrames = 0L
    }
    val p = profile
    val useLoudness = configuredLoudnessMode != LoudnessMode.OFF
    if (p == null && !useLoudness) return sample

    var y = sample.toDouble()
    if (p != null) {
      y = hpf.processLeft(y)
      y = mudDip.processLeft(y)
      y = clarityBell.processLeft(y)
      y = hissShelf.processLeft(y)
    }
    val gain = computeCombinedGain(y * y, p, configuredLoudnessMode)
    val ceiling =
      when {
        p != null && useLoudness -> minOf(p.ceilingLinear, configuredLoudnessMode.ceilingLinear)
        p != null -> p.ceilingLinear
        useLoudness -> configuredLoudnessMode.ceilingLinear
        else -> 0.96
      }
    val out = softSafetyGuard(y * gain, ceiling).toFloat()
    if (isLastInBuffer) updateMeters(abs(out.toDouble()), (-smoothedGainDb).coerceAtLeast(0.0))
    return out
  }

  fun processStereo(left: Float, right: Float, isLastInBuffer: Boolean) {
    pendingFrames++
    if (isLastInBuffer) {
      totalProcessedFrames.addAndGet(pendingFrames)
      pendingFrames = 0L
    }
    val p = profile
    val useLoudness = configuredLoudnessMode != LoudnessMode.OFF
    if (p == null && !useLoudness) {
      outLeft = left
      outRight = right
      return
    }
    var l = left.toDouble()
    var r = right.toDouble()
    if (p != null) {
      l = hpf.processLeft(l)
      r = hpf.processRight(r)
      l = mudDip.processLeft(l)
      r = mudDip.processRight(r)
      l = clarityBell.processLeft(l)
      r = clarityBell.processRight(r)
      l = hissShelf.processLeft(l)
      r = hissShelf.processRight(r)
    }
    val energy = (l * l + r * r) * 0.5
    val gain = computeCombinedGain(energy, p, configuredLoudnessMode)
    val ceiling =
      when {
        p != null && useLoudness -> minOf(p.ceilingLinear, configuredLoudnessMode.ceilingLinear)
        p != null -> p.ceilingLinear
        useLoudness -> configuredLoudnessMode.ceilingLinear
        else -> 0.96
      }
    val ol = softSafetyGuard(l * gain, ceiling).toFloat()
    val or = softSafetyGuard(r * gain, ceiling).toFloat()
    if (isLastInBuffer) {
      updateMeters(max(abs(ol.toDouble()), abs(or.toDouble())), (-smoothedGainDb).coerceAtLeast(0.0))
    }
    outLeft = ol
    outRight = or
  }

  private fun computeCombinedGain(
    sampleEnergy: Double,
    p: ClarityProfile?,
    mode: LoudnessMode,
  ): Double {
    if (p == null && mode == LoudnessMode.OFF) return 1.0
    rmsSq = rmsCoeff * rmsSq + (1.0 - rmsCoeff) * sampleEnergy
    if ((gainUpdateCounter++ and GAIN_CONTROL_MASK) != 0) return cachedGainLinear
    val rmsDb = 10.0 * log10(rmsSq.coerceAtLeast(1e-10))
    val gateDb = p?.activeSpeechGateDb ?: -46.0
    val gateLow = gateDb - 6.0
    val gateHigh = gateDb + 4.0
    val gateT = ((rmsDb - gateLow) / (gateHigh - gateLow)).coerceIn(0.0, 1.0)
    val gateBlend = gateT * gateT * (3.0 - 2.0 * gateT)

    val targetGainDb =
      if (gateBlend <= 1e-4) {
        0.0
      } else {
        var gDb = 0.0
        if (p != null) {
          val halfKnee = p.compKneeDb * 0.5
          val thr = p.compThresholdDb
          val compressedDb =
            when {
              rmsDb <= thr - halfKnee -> rmsDb
              rmsDb >= thr + halfKnee -> thr + (rmsDb - thr) / p.compRatio
              else -> {
                val x = rmsDb - thr + halfKnee
                rmsDb + ((1.0 / p.compRatio - 1.0) * x * x) / (2.0 * p.compKneeDb)
              }
            }
          gDb = p.makeupDb - (rmsDb - compressedDb).coerceAtLeast(0.0)
        }
        val normTarget = mode.targetRmsDb
        if (normTarget != null) {
          gDb += (normTarget - (rmsDb + gDb)).coerceIn(-8.0, 9.0)
        }
        gDb * gateBlend
      }

    val coeff = if (targetGainDb < smoothedGainDb) gainAttackCoeff else gainReleaseCoeff
    val blockCoeff = coeff.pow(GAIN_CONTROL_STRIDE.toDouble())
    smoothedGainDb = blockCoeff * smoothedGainDb + (1.0 - blockCoeff) * targetGainDb
    cachedGainLinear = 10.0.pow(smoothedGainDb / 20.0)
    return cachedGainLinear
  }

  private fun softSafetyGuard(x: Double, ceiling: Double): Double {
    val ax = abs(x)
    if (ax <= ceiling) return x
    val sign = if (x >= 0.0) 1.0 else -1.0
    val head = (0.995 - ceiling).coerceAtLeast(0.02)
    return sign * (ceiling + head * tanh((ax - ceiling) / head))
  }

  private fun updateMeters(peakOut: Double, grDb: Double) {
    latestGainReductionDb =
      (latestGainReductionDb * 0.55f + grDb.toFloat() * 0.45f).coerceIn(0f, 24f)
    val db = (20.0 * log10(peakOut.coerceAtLeast(1e-3))).toFloat().coerceIn(-60f, 0f)
    latestOutputLevelDb = latestOutputLevelDb * 0.5f + db * 0.5f
  }

  companion object {
    private const val GAIN_CONTROL_STRIDE = 16
    private const val GAIN_CONTROL_MASK = GAIN_CONTROL_STRIDE - 1

    internal fun profileFor(preset: ClarityPreset): ClarityProfile? =
      when (preset) {
        ClarityPreset.OFF -> null
        ClarityPreset.NATURAL_WARMTH ->
          ClarityProfile(65.0, 240.0, 1.05, -1.6, 3000.0, 1.05, 1.8, 10000.0, -1.2, -19.0, 1.8, 6.0, 110.0, 55.0, 600.0, -46.0, 0.8, 0.94)
        ClarityPreset.NIGHT_MEDITATION ->
          ClarityProfile(80.0, 250.0, 1.05, -2.0, 2700.0, 1.0, 1.2, 7200.0, -3.8, -24.0, 2.6, 6.0, 110.0, 50.0, 550.0, -46.0, 1.8, 0.70)
        ClarityPreset.COMMUTE_CLARITY ->
          ClarityProfile(125.0, 250.0, 1.0, -2.2, 2950.0, 1.0, 2.8, 9800.0, -1.2, -21.0, 2.3, 6.0, 100.0, 50.0, 520.0, -46.0, 1.5, 0.94)
      }
  }
}
