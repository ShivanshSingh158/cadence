package echo.music.iad1tya.generate

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.echomusic.updater.SmartShuffleConfig
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persistent, exponentially-forgetting Beta-posterior store tracking how often the user completes
 * vs. early-skips tracks **injected by Smart Shuffle** (`recommendedQueueUids`).
 *
 * Smoothly adapts `discoveryRatio` per device within `[discoveryMin, discoveryMax]` without any
 * manual user configuration:
 * - Finishing / liking injected tracks nudges Smart Shuffle slightly more adventurous.
 * - Early-skipping / dismissing injected tracks pulls Smart Shuffle closer to familiar favorites.
 */
@Singleton
open class SmartShuffleFeedbackStore
@Inject
constructor(
  @ApplicationContext private val context: Context,
) {
  private val lock = Any()

  private val prefs by lazy {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  }

  open fun recordOutcome(accepted: Boolean, weight: Float = 1.0f) {
    val safeWeight = weight.coerceIn(0f, 3f)
    if (safeWeight <= 0f) return
    synchronized(lock) {
      val prevAccept = prefs.getFloat(KEY_ACCEPT, 0f) * FORGET_FACTOR
      val prevReject = prefs.getFloat(KEY_REJECT, 0f) * FORGET_FACTOR
      val nextAccept = if (accepted) prevAccept + safeWeight else prevAccept
      val nextReject = if (accepted) prevReject else prevReject + safeWeight
      prefs.edit()
        .putFloat(KEY_ACCEPT, nextAccept)
        .putFloat(KEY_REJECT, nextReject)
        .apply()
    }
  }

  open fun effectiveDiscoveryRatio(config: SmartShuffleConfig): Float {
    val (accept, reject) =
      synchronized(lock) {
        prefs.getFloat(KEY_ACCEPT, 0f) to prefs.getFloat(KEY_REJECT, 0f)
      }
    return computeEffectiveDiscoveryRatio(
      baseRatio = config.discoveryRatio,
      acceptCount = accept,
      rejectCount = reject,
      minRatio = config.discoveryMin,
      maxRatio = config.discoveryMax,
    )
  }

  open fun reset() {
    synchronized(lock) {
      prefs.edit().remove(KEY_ACCEPT).remove(KEY_REJECT).apply()
    }
  }

  companion object {
    private const val PREFS_NAME = "smart_shuffle_feedback_prefs"
    private const val KEY_ACCEPT = "accept_count"
    private const val KEY_REJECT = "reject_count"
    internal const val FORGET_FACTOR = 0.96f
    private const val PRIOR_HALF_STRENGTH = 3.0f
    private const val MAX_SHIFT_SCALE = 0.45f

    /** Pure, JVM-testable calculation for the adaptive discovery ratio. */
    fun computeEffectiveDiscoveryRatio(
      baseRatio: Float,
      acceptCount: Float,
      rejectCount: Float,
      minRatio: Float = 0.40f,
      maxRatio: Float = 0.85f,
    ): Float {
      val safeMin = minRatio.coerceIn(0.10f, 0.90f)
      val safeMax = maxRatio.coerceIn(safeMin, 0.95f)
      val safeAccept = acceptCount.coerceAtLeast(0f)
      val safeReject = rejectCount.coerceAtLeast(0f)
      val total = safeAccept + safeReject
      if (total <= 0.01f) return baseRatio.coerceIn(safeMin, safeMax)

      val acceptanceRate = (safeAccept + PRIOR_HALF_STRENGTH) / (total + PRIOR_HALF_STRENGTH * 2f)
      val delta = (acceptanceRate - 0.50f) * MAX_SHIFT_SCALE
      return (baseRatio + delta).coerceIn(safeMin, safeMax)
    }
  }
}
