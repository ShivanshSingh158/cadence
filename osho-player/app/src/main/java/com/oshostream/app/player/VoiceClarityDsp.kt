package com.oshostream.app.player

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

enum class ClarityPreset(val label: String, val description: String) {
    OFF("Off", "Unprocessed bit-accurate original audio"),
    NATURAL_WARMTH("Warmth", "Tight rumble cut, cleaner low-mids & crisp natural vocal focus"),
    NIGHT_MEDITATION("Night", "Smooth RMS bedtime leveling, softer highs & -3 dB night ceiling"),
    COMMUTE_CLARITY("Commute", "Deep rumble & traffic cut (<125 Hz) with clear speech articulation")
}

enum class LoudnessMode(val label: String, val targetRmsDb: Double?, val ceilingLinear: Double) {
    OFF("Off", null, 0.96),
    QUIET("Quiet", -21.0, 0.72),
    NORMAL("Normal", -16.0, 0.92),
    LOUD("Loud", -12.5, 0.97)
}

object EqPresets {
    // ISO 10-band graphic EQ center frequencies matching AutoEq compensation targets
    val FREQUENCIES_HZ = listOf(
        31.25, 62.5, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0
    )
    val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

    val PRESETS: Map<String, List<Float>> = linkedMapOf(
        "Flat" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        "Voice Focus" to listOf(-4.0f, -3.5f, -2.5f, -1.5f, 0.5f, 1.5f, 2.5f, 3.5f, 2.0f, 1.0f),
        "Warm Depth" to listOf(2.0f, 2.5f, 2.0f, 1.5f, 0.5f, 0f, -0.5f, -1.0f, -1.5f, -1.5f),
        "Midnight Soft" to listOf(-3.0f, -2.0f, -0.5f, 0.5f, 0.8f, 0.5f, -1.0f, -2.5f, -3.8f, -4.5f),
        "Treble Crisp" to listOf(-2.0f, -1.5f, -1.0f, -0.5f, 0.2f, 1.0f, 2.5f, 4.0f, 4.0f, 3.5f)
    )

    fun normalizeBands10(raw: List<Float>): List<Float> {
        return when {
            raw.size >= 10 -> raw.take(10).map { it.coerceIn(-12f, 12f) }
            raw.size == 5 -> listOf(
                raw[0], raw[0],
                (raw[0] + raw[1]) * 0.5f, raw[1],
                (raw[1] + raw[2]) * 0.5f, raw[2],
                (raw[2] + raw[3]) * 0.5f, raw[3],
                (raw[3] + raw[4]) * 0.5f, raw[4]
            ).map { it.coerceIn(-12f, 12f) }
            else -> (raw + List(10) { 0f }).take(10).map { it.coerceIn(-12f, 12f) }
        }
    }
}

data class DspTelemetry(
    val preset: ClarityPreset = ClarityPreset.OFF,
    val sampleRateHz: Int = 0,
    val channelCount: Int = 2,
    val isFloatPipeline: Boolean = true,
    val gainReductionDb: Float = 0f,
    val outputLevelDb: Float = -60f,
    val processedFrames: Long = 0L
)

/**
 * Double-precision Transposed Direct Form II Biquad filter (supports 1 or 2 channels).
 */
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
        b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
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
    val ceilingLinear: Double
)

/**
 * Pure Kotlin 32-bit Float / Double-coefficient Studio Voice DSP Chain.
 * Uses clean subtractive low-mid mud taming + subtle presence EQ + slow RMS broadcast leveler
 * with a -46 dBFS silence gate (preventing background noise/rumble pumping) and linear headroom
 * up to the true-peak safety guard so voice sounds effortless and uncolored.
 */
class VoiceClarityEngine {
    private val hpf = StereoBiquad()
    private val mudDip = StereoBiquad()
    private val clarityBell = StereoBiquad()
    private val hissShelf = StereoBiquad()
    private val eqBands = Array(10) { StereoBiquad() }

    private var sampleRateHz = 44_100
    private var channelCount = 2
    private var configuredPreset = ClarityPreset.OFF
    private var configuredEqBands: List<Float> = List(10) { 0f }
    private var configuredLoudnessMode = LoudnessMode.OFF
    private var hasActiveEq = false
    private var profile: ClarityProfile? = null

    private var rmsSq = 0.0
    private var rmsCoeff = 0.999
    private var smoothedGainDb = 0.0
    private var gainAttackCoeff = 0.999
    private var gainReleaseCoeff = 0.9999

    @Volatile
    private var latestGainReductionDb = 0f

    @Volatile
    private var latestOutputLevelDb = -60f

    @Volatile
    private var totalProcessedFrames = 0L

    var outLeft: Float = 0f
        private set
    var outRight: Float = 0f
        private set

    fun configure(
        sampleRate: Int,
        channels: Int,
        preset: ClarityPreset,
        eqBandsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
        loudnessMode: LoudnessMode = LoudnessMode.OFF
    ) {
        sampleRateHz = sampleRate.coerceAtLeast(8_000)
        channelCount = channels.coerceIn(1, 2)
        applyParamsIfNeeded(preset, eqBandsDb, loudnessMode, forceRecompute = true)
        resetState()
    }

    fun resetState() {
        hpf.resetState()
        mudDip.resetState()
        clarityBell.resetState()
        hissShelf.resetState()
        eqBands.forEach { it.resetState() }
        rmsSq = 0.0
        smoothedGainDb = 0.0
        latestGainReductionDb = 0f
    }

    fun ensureParams(
        preset: ClarityPreset,
        eqBandsDb: List<Float>,
        loudnessMode: LoudnessMode
    ) {
        if (configuredPreset != preset || configuredEqBands != eqBandsDb || configuredLoudnessMode != loudnessMode) {
            applyParamsIfNeeded(preset, eqBandsDb, loudnessMode, forceRecompute = false)
        }
    }

    fun telemetry(preset: ClarityPreset, isFloatInput: Boolean): DspTelemetry {
        return DspTelemetry(
            preset = preset,
            sampleRateHz = sampleRateHz,
            channelCount = channelCount,
            isFloatPipeline = isFloatInput,
            gainReductionDb = latestGainReductionDb,
            outputLevelDb = latestOutputLevelDb,
            processedFrames = totalProcessedFrames
        )
    }

    private fun applyParamsIfNeeded(
        preset: ClarityPreset,
        eqBandsDb: List<Float>,
        loudnessMode: LoudnessMode,
        forceRecompute: Boolean
    ) {
        val normalizedEq = EqPresets.normalizeBands10(eqBandsDb)
        if (!forceRecompute &&
            configuredPreset == preset &&
            configuredEqBands == normalizedEq &&
            configuredLoudnessMode == loudnessMode
        ) return

        configuredPreset = preset
        configuredEqBands = normalizedEq
        configuredLoudnessMode = loudnessMode
        hasActiveEq = normalizedEq.any { abs(it) >= 0.1f }

        val sr = sampleRateHz.toDouble()
        // Update 10-band octave graphic EQ biquads (Q = 1.41 per octave spacing)
        EqPresets.FREQUENCIES_HZ.forEachIndexed { idx, freq ->
            val gain = normalizedEq[idx].toDouble()
            eqBands[idx].setPeakingEq(sr, freq, q = 1.41, gainDb = gain)
        }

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
        totalProcessedFrames++
        val p = profile
        val useEq = hasActiveEq
        val useLoudness = configuredLoudnessMode != LoudnessMode.OFF
        if (p == null && !useEq && !useLoudness) return sample

        var y = sample.toDouble()
        if (p != null) {
            y = hpf.processLeft(y)
            y = mudDip.processLeft(y)
            y = clarityBell.processLeft(y)
            y = hissShelf.processLeft(y)
        }
        if (useEq) {
            for (i in 0 until 10) {
                if (abs(configuredEqBands[i]) >= 0.1f) {
                    y = eqBands[i].processLeft(y)
                }
            }
        }

        val gain = computeCombinedGain(y * y, p, configuredLoudnessMode)
        val ceiling = when {
            p != null && useLoudness -> minOf(p.ceilingLinear, configuredLoudnessMode.ceilingLinear)
            p != null -> p.ceilingLinear
            useLoudness -> configuredLoudnessMode.ceilingLinear
            else -> 0.96
        }
        val out = softSafetyGuard(y * gain, ceiling).toFloat()

        if (isLastInBuffer) {
            updateMeters(abs(out.toDouble()), (-smoothedGainDb).coerceAtLeast(0.0))
        }
        return out
    }

    fun processStereo(
        left: Float,
        right: Float,
        isLastInBuffer: Boolean
    ) {
        totalProcessedFrames++
        val p = profile
        val useEq = hasActiveEq
        val useLoudness = configuredLoudnessMode != LoudnessMode.OFF
        if (p == null && !useEq && !useLoudness) {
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
        if (useEq) {
            for (i in 0 until 10) {
                if (abs(configuredEqBands[i]) >= 0.1f) {
                    l = eqBands[i].processLeft(l)
                    r = eqBands[i].processRight(r)
                }
            }
        }

        val energy = (l * l + r * r) * 0.5
        val gain = computeCombinedGain(energy, p, configuredLoudnessMode)
        val ceiling = when {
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

    private fun computeCombinedGain(sampleEnergy: Double, p: ClarityProfile?, mode: LoudnessMode): Double {
        if (p == null && mode == LoudnessMode.OFF) return 1.0
        rmsSq = rmsCoeff * rmsSq + (1.0 - rmsCoeff) * sampleEnergy
        val rmsDb = 10.0 * log10(rmsSq.coerceAtLeast(1e-10))
        val gateDb = p?.activeSpeechGateDb ?: -46.0

        // Smooth 10 dB soft-knee transition around the speech gate so natural pauses
        // never chatter or pump ("tuk-tuk" modulation) when speech crosses the threshold.
        val gateLow = gateDb - 6.0
        val gateHigh = gateDb + 4.0
        val gateT = ((rmsDb - gateLow) / (gateHigh - gateLow)).coerceIn(0.0, 1.0)
        val gateBlend = gateT * gateT * (3.0 - 2.0 * gateT)

        val targetGainDb = if (gateBlend <= 1e-4) {
            0.0
        } else {
            var gDb = 0.0
            if (p != null) {
                val halfKnee = p.compKneeDb * 0.5
                val thr = p.compThresholdDb
                val compressedDb = when {
                    rmsDb <= thr - halfKnee -> rmsDb
                    rmsDb >= thr + halfKnee -> thr + (rmsDb - thr) / p.compRatio
                    else -> {
                        val x = rmsDb - thr + halfKnee
                        rmsDb + ((1.0 / p.compRatio - 1.0) * x * x) / (2.0 * p.compKneeDb)
                    }
                }
                val grDb = (rmsDb - compressedDb).coerceAtLeast(0.0)
                gDb = p.makeupDb - grDb
            }
            val normTarget = mode.targetRmsDb
            if (normTarget != null) {
                val normAdj = (normTarget - (rmsDb + gDb)).coerceIn(-8.0, 9.0)
                gDb += normAdj
            }
            gDb * gateBlend
        }

        val coeff = if (targetGainDb < smoothedGainDb) gainAttackCoeff else gainReleaseCoeff
        smoothedGainDb = coeff * smoothedGainDb + (1.0 - coeff) * targetGainDb
        return 10.0.pow(smoothedGainDb / 20.0)
    }

    private fun softSafetyGuard(x: Double, ceiling: Double): Double {
        // Strictly linear below ceiling (0% harmonic distortion on normal audio);
        // smoothly cushions peaks only if they attempt to exceed ceiling toward 1.0
        val ax = abs(x)
        if (ax <= ceiling) return x
        val sign = if (x >= 0.0) 1.0 else -1.0
        val head = (0.995 - ceiling).coerceAtLeast(0.02)
        val excess = (ax - ceiling) / head
        return sign * (ceiling + head * tanh(excess))
    }

    private fun updateMeters(peakOut: Double, grDb: Double) {
        latestGainReductionDb = (latestGainReductionDb * 0.55f + grDb.toFloat() * 0.45f)
            .coerceIn(0f, 24f)
        val db = (20.0 * log10(peakOut.coerceAtLeast(1e-3))).toFloat().coerceIn(-60f, 0f)
        latestOutputLevelDb = latestOutputLevelDb * 0.5f + db * 0.5f
    }

    companion object {
        internal fun profileFor(preset: ClarityPreset): ClarityProfile? = when (preset) {
            ClarityPreset.OFF -> null
            ClarityPreset.NATURAL_WARMTH -> ClarityProfile(
                hpfHz = 65.0,
                mudCutHz = 240.0,
                mudCutQ = 1.05,
                mudCutDb = -1.6,
                clarityHz = 3000.0,
                clarityQ = 1.05,
                clarityDb = 1.8,
                hissShelfHz = 10000.0,
                hissShelfDb = -1.2,
                compThresholdDb = -19.0,
                compRatio = 1.8,
                compKneeDb = 6.0,
                rmsWindowMs = 110.0,
                gainAttackMs = 55.0,
                gainReleaseMs = 600.0,
                activeSpeechGateDb = -46.0,
                makeupDb = 0.8,
                ceilingLinear = 0.94
            )
            ClarityPreset.NIGHT_MEDITATION -> ClarityProfile(
                hpfHz = 80.0,
                mudCutHz = 250.0,
                mudCutQ = 1.05,
                mudCutDb = -2.0,
                clarityHz = 2700.0,
                clarityQ = 1.0,
                clarityDb = 1.2,
                hissShelfHz = 7200.0,
                hissShelfDb = -3.8,
                compThresholdDb = -24.0,
                compRatio = 2.6,
                compKneeDb = 6.0,
                rmsWindowMs = 110.0,
                gainAttackMs = 50.0,
                gainReleaseMs = 550.0,
                activeSpeechGateDb = -46.0,
                makeupDb = 1.8,
                ceilingLinear = 0.70
            )
            ClarityPreset.COMMUTE_CLARITY -> ClarityProfile(
                hpfHz = 125.0,
                mudCutHz = 250.0,
                mudCutQ = 1.0,
                mudCutDb = -2.2,
                clarityHz = 2950.0,
                clarityQ = 1.0,
                clarityDb = 2.8,
                hissShelfHz = 9800.0,
                hissShelfDb = -1.2,
                compThresholdDb = -21.0,
                compRatio = 2.3,
                compKneeDb = 6.0,
                rmsWindowMs = 100.0,
                gainAttackMs = 50.0,
                gainReleaseMs = 520.0,
                activeSpeechGateDb = -46.0,
                makeupDb = 1.5,
                ceilingLinear = 0.94
            )
        }
    }
}
