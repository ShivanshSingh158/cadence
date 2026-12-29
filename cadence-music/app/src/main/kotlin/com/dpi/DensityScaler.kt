package com.dpi

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import timber.log.Timber

class DensityScaler : BaseLifecycleContentProvider() {

  override fun onCreate(): Boolean {
    // Avoid synchronous SharedPreferences disk read before Application.onCreate().
    // Custom scale factor (if != 1.0f) is loaded lazily off Main via loadConfigurationIfNeeded().
    return true
  }

  companion object {
    private const val PREFS_NAME = "cadence_settings"
    private const val KEY_DENSITY_SCALE = "density_scale_factor"
    private const val DEFAULT_SCALE_FACTOR = 1.0f

    @Volatile private var loaded = false
    @Volatile private var activeConfiguration: DensityConfiguration? = null

    /**
     * Thread-safe lazy load intended to be called off the Main thread.
     * Returns null when the user is on the default 1.0f scale so zero lifecycle hooks or
     * Handler timers are ever registered.
     */
    @Synchronized
    internal fun loadConfigurationIfNeeded(context: Context): DensityConfiguration? {
      if (loaded) return activeConfiguration
      val scaleFactor = getScaleFactorFromPreferences(context.applicationContext ?: context)
      loaded = true
      if (scaleFactor != DEFAULT_SCALE_FACTOR) {
        activeConfiguration = DensityConfiguration(scaleFactor)
      }
      return activeConfiguration
    }

    fun onConfigurationChanged(activity: Activity, newConfig: Configuration) {
      activeConfiguration?.onActivityConfigurationChanged(activity, newConfig)
    }

    private fun getScaleFactorFromPreferences(context: Context): Float {
      return try {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getFloat(KEY_DENSITY_SCALE, DEFAULT_SCALE_FACTOR)
      } catch (e: Exception) {
        Timber.tag("DensityScaler").w(e, "Failed to read scale factor from preferences")
        DEFAULT_SCALE_FACTOR
      }
    }
  }
}
