package echo.music.iad1tya.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.utils.ConnectivityState
import echo.music.iad1tya.utils.LocalOfflineState

val ConnectivityStatusBarHeight = 24.dp

/**
 * Slim Spotify-style status strip anchored flush beneath the bottom navigation bar showing
 * `Slow connection`, `You're offline`, or `Offline Mode · Tap to manage`.
 *
 * The parent container owns `navigationBarsPadding()` / `bottomInset` so there is never a
 * duplicate gesture-bar gap underneath this strip.
 */
@Composable
fun ConnectivityStatusBar(
  onClick: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val offlineState = LocalOfflineState.current
  val visible = offlineState.connectivity != ConnectivityState.ONLINE

  AnimatedVisibility(
    visible = visible,
    enter =
      expandVertically(
        animationSpec = tween(durationMillis = 200),
        expandFrom = Alignment.Bottom,
      ) + fadeIn(animationSpec = tween(durationMillis = 180)),
    exit =
      shrinkVertically(
        animationSpec = tween(durationMillis = 200),
        shrinkTowards = Alignment.Bottom,
      ) + fadeOut(animationSpec = tween(durationMillis = 150)),
    modifier = modifier.fillMaxWidth(),
  ) {
    val label =
      when {
        offlineState.manualOfflineMode -> "Offline Mode · Tap to manage"
        offlineState.connectivity == ConnectivityState.OFFLINE -> "You're offline"
        else -> "Slow connection"
      }
    val isDarkBg = androidx.compose.material3.MaterialTheme.colorScheme.background.let {
      (0.2126f * it.red + 0.7152f * it.green + 0.0722f * it.blue) < 0.5f
    }
    val bgColor =
      when (offlineState.connectivity) {
        ConnectivityState.OFFLINE -> androidx.compose.material3.MaterialTheme.colorScheme.background
        ConnectivityState.SLOW_CONNECTION -> androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer
        ConnectivityState.ONLINE -> Color.Transparent
      }
    val fgColor =
      when (offlineState.connectivity) {
        ConnectivityState.OFFLINE ->
          androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDarkBg) 0.90f else 0.88f)
        ConnectivityState.SLOW_CONNECTION ->
          androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
        ConnectivityState.ONLINE -> Color.Transparent
      }

    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxWidth()
          .height(ConnectivityStatusBarHeight)
          .background(bgColor)
          .clickable(onClick = onClick),
    ) {
      Text(
        text = label,
        color = fgColor,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
      )
    }
  }
}
