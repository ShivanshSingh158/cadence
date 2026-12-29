package echo.music.iad1tya.utils

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.lang.ref.WeakReference

/**
 * Lightweight, event-driven runtime performance governor inspired by Spotify's device-tiering.
 *
 * Zero background polling threads: updates solely from system signals
 * ([ComponentCallbacks2.onTrimMemory], [PowerManager.ACTION_POWER_SAVE_MODE_CHANGED],
 * and foreground resume checks).
 */
object DevicePerformanceGovernor {
  enum class PerformanceTier {
    LOW,
    BALANCED,
    HIGH,
  }

  data class PerformanceState(
    val isLowRamDevice: Boolean = false,
    val memoryClassMb: Int = 256,
    val isPowerSaveMode: Boolean = false,
    val isUnderMemoryPressure: Boolean = false,
    val isScreenInteractive: Boolean = true,
    val thermalStatus: Int = 0, // PowerManager.THERMAL_STATUS_NONE
    val isAnimatorDisabled: Boolean = false,
  ) {
    val isThermallyThrottled: Boolean
      get() =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
          thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE

    /**
     * Device capability tier used to scale RAM caches, buffers, and visual effects
     * without introducing polling threads or GC churn.
     */
    val tier: PerformanceTier
      get() =
        when {
          isLowRamDevice || isUnderMemoryPressure || isThermallyThrottled || memoryClassMb <= 192 ->
            PerformanceTier.LOW
          isPowerSaveMode || memoryClassMb <= 384 -> PerformanceTier.BALANCED
          else -> PerformanceTier.HIGH
        }

    /** Coil in-memory bitmap cache cap scaled by device tier. */
    val coilMemoryCacheBytes: Long
      get() =
        when (tier) {
          PerformanceTier.LOW -> 32L * 1024L * 1024L
          PerformanceTier.BALANCED -> 64L * 1024L * 1024L
          PerformanceTier.HIGH -> 96L * 1024L * 1024L
        }

    /** Maximum concurrent Coil decode/fetch workers to protect audio & UI threads. */
    val maxConcurrentImageLoads: Int
      get() =
        when (tier) {
          PerformanceTier.LOW -> 2
          PerformanceTier.BALANCED -> 4
          PerformanceTier.HIGH -> 6
        }

    /** ExoPlayer minimum forward buffer duration scaled by device tier. */
    val exoMinBufferMs: Int
      get() =
        when (tier) {
          PerformanceTier.LOW -> 15_000
          PerformanceTier.BALANCED -> 30_000
          PerformanceTier.HIGH -> 60_000
        }

    /** ExoPlayer maximum forward buffer duration scaled by device tier. */
    val exoMaxBufferMs: Int
      get() =
        when (tier) {
          PerformanceTier.LOW -> 30_000
          PerformanceTier.BALANCED -> 60_000
          PerformanceTier.HIGH -> 120_000
        }

    /** ExoPlayer back-buffer duration (0 on low-RAM to save heap). */
    val exoBackBufferMs: Int
      get() =
        when (tier) {
          PerformanceTier.LOW -> 0
          PerformanceTier.BALANCED -> 10_000
          PerformanceTier.HIGH -> 15_000
        }

    /**
     * Disable heavy looping video Canvas decoding when under memory pressure,
     * battery saver, thermal throttling, or when the screen is off.
     */
    val allowCanvas: Boolean
      get() =
        isScreenInteractive &&
          !isUnderMemoryPressure &&
          !isPowerSaveMode &&
          !isThermallyThrottled

    /**
     * Pause continuous GPU background washes/animations when battery saver,
     * memory pressure, thermal throttling, screen-off, or animator-off is active.
     */
    val allowAnimatedGlow: Boolean
      get() =
        isScreenInteractive &&
          tier != PerformanceTier.LOW &&
          !isPowerSaveMode &&
          !isUnderMemoryPressure &&
          !isThermallyThrottled &&
          !isAnimatorDisabled

    /**
     * Real-time RenderEffect blur (liquid glass / backdrop blur) runs only on HIGH tier
     * devices when battery saver, thermal throttling, screen-off, animator-off, and memory
     * pressure are inactive.
     */
    val allowLiveBlur: Boolean
      get() =
        isScreenInteractive &&
          tier == PerformanceTier.HIGH &&
          !isPowerSaveMode &&
          !isUnderMemoryPressure &&
          !isThermallyThrottled &&
          !isAnimatorDisabled

    /**
     * Continuous shimmer sweeps and ambient equalizer animations degrade to calm static
     * surfaces on LOW tier, battery saver, thermal throttling, screen-off, or memory pressure.
     */
    val allowShimmerAnimation: Boolean
      get() =
        isScreenInteractive &&
          tier != PerformanceTier.LOW &&
          !isPowerSaveMode &&
          !isUnderMemoryPressure &&
          !isThermallyThrottled &&
          !isAnimatorDisabled

    /** Burst particle flourishes skip on LOW tier, power-save, thermal throttling, or screen-off. */
    val allowParticles: Boolean
      get() =
        isScreenInteractive &&
          tier != PerformanceTier.LOW &&
          !isPowerSaveMode &&
          !isUnderMemoryPressure &&
          !isThermallyThrottled &&
          !isAnimatorDisabled

    /** Shared-element transitions only run on BALANCED/HIGH devices while interactive and cool. */
    val allowSharedElements: Boolean
      get() =
        isScreenInteractive &&
          tier != PerformanceTier.LOW &&
          !isPowerSaveMode &&
          !isUnderMemoryPressure &&
          !isThermallyThrottled &&
          !isAnimatorDisabled
  }

  private val _state = MutableStateFlow(PerformanceState())
  val state: StateFlow<PerformanceState> = _state.asStateFlow()

  @Volatile private var initialized = false
  @Volatile private var appContextRef: WeakReference<Context>? = null
  @Volatile private var lastThermalThrottleAtMs = 0L
  @Volatile private var lastTrimPressureAtMs = 0L
  private const val THERMAL_RECOVERY_COOLDOWN_MS = 20_000L
  private const val MEMORY_PRESSURE_COOLDOWN_MS = 15_000L
  private val trimListeners = mutableListOf<() -> Unit>()

  fun initialize(context: Context) {
    if (initialized) return
    val appCtx = context.applicationContext
    appContextRef = WeakReference(appCtx)

    val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val isLowRam = am?.isLowRamDevice == true
    val memClass = am?.memoryClass ?: 256
    val powerSave = pm?.isPowerSaveMode == true
    val isInteractive = pm?.isInteractive ?: true
    val thermal =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching { pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE }
          .getOrDefault(PowerManager.THERMAL_STATUS_NONE)
      } else {
        0
      }
    val animDisabled = readAnimatorDisabled(appCtx)

    _state.value =
      PerformanceState(
        isLowRamDevice = isLowRam,
        memoryClassMb = memClass,
        isPowerSaveMode = powerSave,
        isUnderMemoryPressure = false,
        isScreenInteractive = isInteractive,
        thermalStatus = thermal,
        isAnimatorDisabled = animDisabled,
      )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      runCatching {
        pm?.addThermalStatusListener { status ->
          val now = android.os.SystemClock.elapsedRealtime()
          val prevStatus = _state.value.thermalStatus
          val wasThrottled = prevStatus >= PowerManager.THERMAL_STATUS_MODERATE
          val nowThrottled = status >= PowerManager.THERMAL_STATUS_MODERATE
          if (nowThrottled) {
            lastThermalThrottleAtMs = now
            _state.update { it.copy(thermalStatus = status) }
            // Evict caches ONLY on the rising edge into MODERATE+ (no repeated thrashing).
            if (!wasThrottled) {
              notifyTrimListeners()
            }
          } else {
            // Thermal hysteresis: keep throttled until cooldown elapses to avoid ON/OFF flicker.
            val cooledDown = (now - lastThermalThrottleAtMs) >= THERMAL_RECOVERY_COOLDOWN_MS
            if (!wasThrottled || cooledDown) {
              _state.update { it.copy(thermalStatus = status) }
            }
          }
        }
      }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
      val receiver =
        object : BroadcastReceiver() {
          override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
              val nowPowerSave =
                (appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode ==
                  true
              _state.update { it.copy(isPowerSaveMode = nowPowerSave) }
            }
          }
        }
      try {
        ContextCompat.registerReceiver(
          appCtx,
          receiver,
          IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
          ContextCompat.RECEIVER_NOT_EXPORTED,
        )
      } catch (_: Throwable) {}
    }

    initialized = true
  }

  /** Register a cleanup hook invoked when the OS signals UI hidden or memory pressure. */
  @Synchronized
  fun registerTrimListener(listener: () -> Unit) {
    if (!trimListeners.contains(listener)) {
      trimListeners.add(listener)
    }
  }

  @Synchronized
  fun unregisterTrimListener(listener: () -> Unit) {
    trimListeners.remove(listener)
  }

  private fun readAnimatorDisabled(context: Context): Boolean =
    runCatching {
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
      ) == 0f
    }.getOrDefault(false)

  private fun notifyTrimListeners() {
    val listeners = synchronized(this) { trimListeners.toList() }
    for (listener in listeners) {
      try {
        listener()
      } catch (_: Throwable) {}
    }
  }

  /** Update screen interactivity immediately from ACTION_SCREEN_OFF / ACTION_SCREEN_ON.
   *  Does NOT evict bitmap/palette caches so unlocking the phone keeps artwork instant;
   *  Canvas & animations stop via [PerformanceState.isScreenInteractive]. */
  fun setScreenInteractive(interactive: Boolean) {
    _state.update { it.copy(isScreenInteractive = interactive) }
  }

  fun onTrimMemory(level: Int) {
    val underPressure =
      level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
        level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
        level == ComponentCallbacks2.TRIM_MEMORY_MODERATE
    if (underPressure) {
      lastTrimPressureAtMs = android.os.SystemClock.elapsedRealtime()
      _state.update { it.copy(isUnderMemoryPressure = true) }
    }
    if (underPressure || level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
      notifyTrimListeners()
    }
  }

  /** Clear transient memory-pressure flag once the app returns to foreground after cooldown. */
  fun onForegroundResume() {
    val now = android.os.SystemClock.elapsedRealtime()
    val appCtx = appContextRef?.get()
    val pm = appCtx?.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val powerSave = pm?.isPowerSaveMode == true
    val interactive = pm?.isInteractive ?: true
    val rawThermal =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching { pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE }
          .getOrDefault(PowerManager.THERMAL_STATUS_NONE)
      } else {
        0
      }
    val animDisabled = appCtx?.let(::readAnimatorDisabled) ?: false
    _state.update { prev ->
      val keepPressure =
        prev.isUnderMemoryPressure && (now - lastTrimPressureAtMs) < MEMORY_PRESSURE_COOLDOWN_MS
      val keepThermal =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
          prev.thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE &&
          rawThermal < PowerManager.THERMAL_STATUS_MODERATE &&
          (now - lastThermalThrottleAtMs) < THERMAL_RECOVERY_COOLDOWN_MS
      prev.copy(
        isPowerSaveMode = powerSave,
        isUnderMemoryPressure = keepPressure,
        isScreenInteractive = interactive,
        thermalStatus = if (keepThermal) prev.thermalStatus else rawThermal,
        isAnimatorDisabled = animDisabled,
      )
    }
  }
}
