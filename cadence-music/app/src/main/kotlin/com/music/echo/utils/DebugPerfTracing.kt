package echo.music.iad1tya.utils

import android.os.Build
import android.os.Trace
import echo.music.iad1tya.BuildConfig

/**
 * Zero-overhead Perfetto / System Trace marker constants and helpers for Cadence Music.
 *
 * Uses framework [android.os.Trace] directly so it compiles with zero extra Gradle dependency
 * (`androidx.tracing:tracing-ktx` is currently runtime-only on `:app`'s classpath). On API 29+
 * `androidx.tracing.trace(...)` delegates to these exact same framework calls.
 *
 * In release builds without an active Perfetto capture, [BuildConfig.DEBUG] is constant-folded
 * to `false` and [Trace.isEnabled] returns `false` with minimal overhead. When Perfetto or
 * Macrobenchmark attaches (or in debug builds), slices appear directly in the timeline.
 *
 * Note: Android's `Trace.beginSection` truncates labels longer than 127 characters; keep all
 * custom section names short and static (never include raw song URLs, tokens, or PII).
 */
object DebugPerfTracing {
  const val APP_ON_CREATE = "Cadence.App.onCreate"
  const val HOME_LOAD = "Cadence.HomeLoad"
  const val TAB_SWITCH = "Cadence.TabSwitch"
  const val MINI_PLAYER_DRAG = "Cadence.MiniPlayerDrag"
  const val SEARCH_TYPE = "Cadence.SearchType"
  const val SONG_PLAY = "Cadence.SongPlay"

  fun isActive(): Boolean =
    BuildConfig.DEBUG || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Trace.isEnabled())

  fun beginAsync(section: String, cookie: Int) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isActive()) {
      Trace.beginAsyncSection(section, cookie)
    }
  }

  fun endAsync(section: String, cookie: Int) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isActive()) {
      Trace.endAsyncSection(section, cookie)
    }
  }
}

/**
 * Wraps [block] in a Perfetto / Systrace section when running a debug build or when a
 * Perfetto/Systrace session is actively recording (API 29+).
 */
inline fun <T> perfTrace(section: String, block: () -> T): T {
  val enabled =
    BuildConfig.DEBUG || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Trace.isEnabled())
  if (!enabled) return block()
  Trace.beginSection(section)
  return try {
    block()
  } finally {
    Trace.endSection()
  }
}
