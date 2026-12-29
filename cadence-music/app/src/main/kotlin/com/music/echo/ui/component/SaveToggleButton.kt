package echo.music.iad1tya.ui.component

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope

private val SpotifyGreen: Color
  @Composable get() = echo.music.iad1tya.ui.theme.CadenceTokens.accent
const val LIBRARY_FEEDBACK_DURATION_MS = 1800L

/**
 * Shared animated + / green check-circle toggle icon used across all save-to-library
 * entry points (Songs, Playlists, Albums/Singles, Artists, Podcast Shows & Episodes).
 *
 * Animates a crisp spring scale (0.78f -> 1.08f -> 1.0f), crossfades outline -> filled
 * check circle, and fires light haptic feedback on user toggle.
 */
@Composable
fun SaveToggleButton(
  saved: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  iconSize: Dp = 26.dp,
  touchSize: Dp = 48.dp,
  unsavedTint: Color = Color.White.copy(alpha = 0.78f),
  savedTint: Color = SpotifyGreen,
  contentDescription: String? = if (saved) "Saved to Your Library" else "Save to Your Library",
  enabled: Boolean = true,
) {
  val haptic = LocalHapticFeedback.current
  val scale = remember { Animatable(1f) }
  var hasUserToggled by remember { mutableStateOf(false) }

  LaunchedEffect(saved) {
    if (hasUserToggled) {
      scale.snapTo(0.78f)
      scale.animateTo(
        targetValue = 1.08f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      )
      scale.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
      )
    }
  }

  Box(
    modifier =
      modifier
        .size(touchSize)
        .clickable(
          enabled = enabled,
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
        ) {
          hasUserToggled = true
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        },
    contentAlignment = Alignment.Center,
  ) {
    SaveToggleIcon(
      saved = saved,
      size = iconSize,
      unsavedTint = unsavedTint,
      savedTint = savedTint,
      contentDescription = contentDescription,
      modifier = Modifier.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
      },
    )
  }
}

/** Non-clickable animated + / check icon for embedding inside existing clickable rows. */
@Composable
fun SaveToggleIcon(
  saved: Boolean,
  modifier: Modifier = Modifier,
  size: Dp = 24.dp,
  unsavedTint: Color = Color.White.copy(alpha = 0.78f),
  savedTint: Color = SpotifyGreen,
  contentDescription: String? = if (saved) "Saved" else "Save",
) {
  AnimatedContent(
    targetState = saved,
    transitionSpec = {
      fadeIn(animationSpec = tween(durationMillis = 150)) togetherWith
        fadeOut(animationSpec = tween(durationMillis = 120))
    },
    label = "save_toggle_icon",
    modifier = modifier,
  ) { isSaved ->
    Icon(
      imageVector = if (isSaved) Icons.Filled.CheckCircle else Icons.Filled.AddCircleOutline,
      contentDescription = contentDescription,
      tint = if (isSaved) savedTint else unsavedTint,
      modifier = Modifier.size(size),
    )
  }
}

/**
 * Emits a crisp 1.8s single-line white card confirmation using the existing
 * [showCadenceFeedback] helper and root [LocalSnackbarHostState].
 */
fun showLibraryFeedback(
  message: String,
  snackbarHostState: SnackbarHostState?,
  scope: CoroutineScope,
  context: Context,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  showCadenceFeedback(
    message = message,
    snackbarHostState = snackbarHostState,
    scope = scope,
    context = context,
    actionLabel = actionLabel,
    onAction = onAction,
    priority = actionLabel != null,
    durationMs = LIBRARY_FEEDBACK_DURATION_MS,
  )
}

/** Compact Spotify-style green downloaded circle badge for Library rows. */
@Composable
fun DownloadedBadge(modifier: Modifier = Modifier, size: Dp = 14.dp) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier.size(size).background(SpotifyGreen, CircleShape),
  ) {
    Icon(
      imageVector = Icons.Filled.ArrowDownward,
      contentDescription = "Downloaded",
      tint = Color.Black,
      modifier = Modifier.size(size * 0.72f),
    )
  }
}
