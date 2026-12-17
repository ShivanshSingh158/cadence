package com.oshostream.app.player

import kotlin.math.pow

enum class ClarityPreset(val label: String, val description: String) {
  OFF("Original", "Natural sound"),
  NATURAL_WARMTH("Clear Voice", "Crisp speech"),
  NIGHT_MEDITATION("Night", "Softer for sleep"),
  COMMUTE_CLARITY("Commute", "Cuts background"),
}

enum class LoudnessMode(val label: String, val targetRmsDb: Double?, val ceilingLinear: Double) {
  OFF("Off", null, 0.96),
  QUIET("Quiet", -21.0, 0.72),
  NORMAL("Normal", -16.0, 0.92),
  LOUD("Loud", -12.5, 0.97),
}

enum class TrimSilenceMode(
  val label: String,
  val description: String,
  val hangoverMs: Int,
  val skipStride: Int,
  val thresholdDb: Double,
) {
  OFF("Off", "Preserve all original pauses verbatim", 0, 1, -90.0),
  GENTLE("Gentle", "Keep mindful breath pauses; softly trim >0.5s dead air", 500, 2, -45.0),
  BALANCED("Balanced", "Natural podcast pacing with smooth pause compression", 280, 3, -40.0),
  FAST("Fast", "Aggressive dead-air trim for dense lectures & reviews", 160, 4, -36.0);

  /** Linear mean-square threshold matching 10^(thresholdDb/10) so queueInput skips sqrt/log10. */
  val thresholdLinearSq: Double = 10.0.pow(thresholdDb / 10.0)
}

object EqPresets {
  // ISO 10-band graphic EQ center frequencies matching AutoEq compensation targets
  val FREQUENCIES_HZ =
    listOf(31.25, 62.5, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
  val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

  val PRESETS: Map<String, List<Float>> =
    linkedMapOf(
      "Flat" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
      "Voice Focus" to listOf(-4.0f, -3.5f, -2.5f, -1.5f, 0.5f, 1.5f, 2.5f, 3.5f, 2.0f, 1.0f),
      "Warm Depth" to listOf(2.0f, 2.5f, 2.0f, 1.5f, 0.5f, 0f, -0.5f, -1.0f, -1.5f, -1.5f),
      "Midnight Soft" to listOf(-3.0f, -2.0f, -0.5f, 0.5f, 0.8f, 0.5f, -1.0f, -2.5f, -3.8f, -4.5f),
      "Treble Crisp" to listOf(-2.0f, -1.5f, -1.0f, -0.5f, 0.2f, 1.0f, 2.5f, 4.0f, 4.0f, 3.5f),
    )

  fun normalizeBands10(raw: List<Float>): List<Float> {
    return when {
      raw.size >= 10 -> raw.take(10).map { it.coerceIn(-12f, 12f) }
      raw.size == 5 ->
        listOf(
            raw[0],
            raw[0],
            (raw[0] + raw[1]) * 0.5f,
            raw[1],
            (raw[1] + raw[2]) * 0.5f,
            raw[2],
            (raw[2] + raw[3]) * 0.5f,
            raw[3],
            (raw[3] + raw[4]) * 0.5f,
            raw[4],
          )
          .map { it.coerceIn(-12f, 12f) }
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
  val processedFrames: Long = 0L,
)
