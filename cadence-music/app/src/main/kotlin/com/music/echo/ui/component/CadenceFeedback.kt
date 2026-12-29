package echo.music.iad1tya.ui.component

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Ambient SnackbarHostState provided at app root so nested menus/rows can emit Undo snackbars. */
val LocalSnackbarHostState = compositionLocalOf<SnackbarHostState?> { null }

/** Ambient callback to expand the Now Playing Queue sheet from anywhere in the app. */
val LocalOpenQueue = compositionLocalOf<(() -> Unit)?> { null }

/**
 * Unified transient feedback helper for Cadence Music.
 * Prefers themed [SnackbarHostState] inside Compose UI; falls back to OS [Toast]
 * only when no Compose host is attached (e.g., background receivers / widgets / shares).
 *
 * Preserves active actionable snackbars (e.g., Undo) against lower-priority messages.
 */
fun showCadenceFeedback(
  message: String,
  snackbarHostState: SnackbarHostState? = null,
  scope: CoroutineScope? = null,
  context: Context? = null,
  isLong: Boolean = false,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  priority: Boolean = actionLabel != null,
  durationMs: Long? = null,
) {
  if (snackbarHostState != null && scope != null) {
    scope.launch {
      val current = snackbarHostState.currentSnackbarData
      // Never let a non-actionable low-priority message clobber an active Undo snackbar.
      if (current != null && current.visuals.actionLabel != null && !priority) {
        return@launch
      }
      current?.dismiss()
      val timerJob =
        if (durationMs != null) {
          launch {
            delay(durationMs)
            val active = snackbarHostState.currentSnackbarData
            if (active != null && active.visuals.message == message) {
              active.dismiss()
            }
          }
        } else {
          null
        }
      val result =
        snackbarHostState.showSnackbar(
          message = message,
          actionLabel = actionLabel,
          withDismissAction = false,
          duration =
            when {
              durationMs != null -> SnackbarDuration.Indefinite
              isLong || actionLabel != null -> SnackbarDuration.Long
              else -> SnackbarDuration.Short
            },
        )
      timerJob?.cancel()
      if (result == SnackbarResult.ActionPerformed) {
        onAction?.invoke()
      }
    }
  } else if (context != null) {
    Toast.makeText(
      context,
      message,
      if (isLong) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
    ).show()
  }
}
