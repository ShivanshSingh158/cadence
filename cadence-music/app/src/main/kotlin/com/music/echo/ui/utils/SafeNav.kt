package echo.music.iad1tya.ui.utils

import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder
import java.util.concurrent.atomic.AtomicLong

private const val DEFAULT_NAV_DEBOUNCE_MS = 250L
private val lastNavigateAtMs = AtomicLong(0L)
@Volatile private var lastNavigateRoute: String? = null
private val lastPopAtMs = AtomicLong(0L)

/**
 * Lifecycle-aware, debounced single-top navigation helper.
 * Prevents double-taps (< 250 ms) or transitions while not [Lifecycle.State.RESUMED]
 * from pushing duplicate destinations onto the back stack.
 */
fun NavController.safeNavigate(
  route: String,
  debounceMs: Long = DEFAULT_NAV_DEBOUNCE_MS,
  builder: (NavOptionsBuilder.() -> Unit)? = null,
): Boolean {
  val entry = currentBackStackEntry
  if (entry != null && entry.lifecycle.currentState != Lifecycle.State.RESUMED) {
    return false
  }
  val now = SystemClock.elapsedRealtime()
  val prevTime = lastNavigateAtMs.get()
  if (route == lastNavigateRoute && now - prevTime < debounceMs) {
    return false
  }
  lastNavigateRoute = route
  lastNavigateAtMs.set(now)
  navigate(route) {
    launchSingleTop = true
    builder?.invoke(this)
  }
  return true
}

/**
 * Lifecycle-aware, debounced back navigation.
 * Prevents rapid double-taps on Back/Close buttons from popping two screens.
 */
fun NavController.safePopBackStack(debounceMs: Long = DEFAULT_NAV_DEBOUNCE_MS): Boolean {
  val entry = currentBackStackEntry ?: return false
  if (entry.lifecycle.currentState != Lifecycle.State.RESUMED) return false
  if (previousBackStackEntry == null) return false
  val now = SystemClock.elapsedRealtime()
  val prev = lastPopAtMs.get()
  if (now - prev < debounceMs) return false
  if (!lastPopAtMs.compareAndSet(prev, now)) return false
  return popBackStack()
}

/** Alias for [safePopBackStack] at call sites migrating from `navigateUp()`. */
fun NavController.safeNavigateUp(debounceMs: Long = DEFAULT_NAV_DEBOUNCE_MS): Boolean =
  safePopBackStack(debounceMs)
