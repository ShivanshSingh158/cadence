package echo.music.iad1tya.playback.mix

import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlendLimiterTest {
  @Test
  fun aSumPastFullScaleIsBroughtUnderTheCeilingByItsGainNotClipped() {
    val rate = 48_000
    val frames = rate * 4
    // Quiet for a second, then two songs summed to 1.6 for two seconds, then quiet again.
    val pcm = FloatArray(frames * 2) { i ->
      val k = i / 2
      val amp = if (k in rate until 3 * rate) 1.6f else 0.3f
      (amp * sin(2 * Math.PI * 220 * k / rate)).toFloat()
    }
    val before = pcm.copyOf()
    BlendRenderer.limit(pcm, 0, frames, rate)
    assertTrue(pcm.maxOf { abs(it) } <= 0.841f)
    // Well before the loud part: untouched.
    assertEquals(before[rate], pcm[rate], 0f)
    // Inside it, a gain, not a bent waveform: the ratio to the original is the same at two samples
    // a few ms apart (a soft clip would flatten the peak and keep the zero crossings).
    val k1 = 2 * rate + 50
    val k2 = 2 * rate + 60
    assertEquals(pcm[k1 * 2] / before[k1 * 2], pcm[k2 * 2] / before[k2 * 2], 0.01f)
  }

  @Test
  fun streamingLimiterMatchesReferenceGainEnvelopeAndLeavesQuietAudioUntouched() {
    val rate = 48_000
    val frames = rate * 2
    val quiet = FloatArray(frames * 2) { 0.4f }
    val quietBefore = quiet.copyOf()
    BlendRenderer.limit(quiet, 0, frames, rate)
    assertTrue(quiet.contentEquals(quietBefore))

    val pcm = FloatArray(frames * 2) { i ->
      val f = i / 2
      when {
        f in 10_000 until 10_100 -> 1.6f
        f in 40_000 until 45_000 -> (1.4 * sin(2 * Math.PI * 110 * f / rate)).toFloat()
        else -> 0.25f * sin(2 * Math.PI * 440 * f / rate).toFloat()
      }
    }
    val ref = pcm.copyOf()
    // Original reference O(N) algorithm.
    val att = (rate * 0.005).toInt().coerceAtLeast(1)
    val rel = 1f / (rate * 0.15f)
    val stop = minOf(frames, frames + (rate * 0.3).toInt())
    val need = FloatArray(stop) { i ->
      val peak = maxOf(abs(ref[i * 2]), abs(ref[i * 2 + 1]))
      if (peak > 0.84f) 0.84f / peak else 1f
    }
    var next = 1f
    for (i in need.indices.reversed()) {
      next = minOf(need[i], next + 1f / att)
      need[i] = next
    }
    var cur = 1f
    for (i in need.indices) {
      cur = minOf(need[i], cur + rel)
      ref[i * 2] *= cur
      ref[i * 2 + 1] *= cur
    }

    BlendRenderer.limit(pcm, 0, frames, rate)
    for (i in ref.indices) {
      assertEquals("sample $i", ref[i], pcm[i], 1e-5f)
    }
  }
}
