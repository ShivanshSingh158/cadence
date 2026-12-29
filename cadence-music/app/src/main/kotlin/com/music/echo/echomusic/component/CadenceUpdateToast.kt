package echo.music.iad1tya.echomusic.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import echo.music.iad1tya.ui.player.SwipeGesturePolicy
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.echomusic.updater.CadenceBrandPalette
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import kotlinx.coroutines.delay

/**
 * Theme-matched Obsidian glass Snackbar pill used app-wide in place of the plain white box.
 * Supports Dark (CadenceBrandPalette), Light, and Nothing themes cleanly.
 */
@Composable
fun CadenceSnackbarPill(
  data: SnackbarData,
  modifier: Modifier = Modifier,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

  val containerColor =
    when {
      isNothing -> nothingTokens.surface2
      isDark -> echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet.copy(alpha = 0.94f)
      else -> Color(0xF5FFFFFF)
    }
  val borderColor =
    when {
      isNothing -> nothingTokens.border
      isDark -> Color.White.copy(alpha = 0.12f)
      else -> Color.Black.copy(alpha = 0.08f)
    }
  val textColor =
    when {
      isNothing -> nothingTokens.textPrimary
      isDark -> CadenceBrandPalette.TextPrimary
      else -> Color(0xFF141418)
    }
  val actionColor =
    when {
      isNothing -> NothingRed
      isDark -> CadenceBrandPalette.Mint
      else -> Color(0xFF129A42)
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    shadowElevation = if (isDark) 8.dp else 4.dp,
    modifier = modifier.widthIn(max = 520.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      Text(
        text = data.visuals.message,
        color = textColor,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      data.visuals.actionLabel?.let { label ->
        Text(
          text = label,
          color = actionColor,
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold,
          modifier =
            Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable { data.performAction() }
              .padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }
  }
}

/**
 * Sleek top-center floating celebration pill shown once on first open after an app update.
 * Never blocks the mini-player or bottom navigation bar. Auto-dismisses after 4.5s, swipe up to dismiss.
 */
@Composable
fun PostUpdateBannerPill(
  visible: Boolean,
  versionName: String,
  onTap: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LaunchedEffect(visible) {
    if (visible) {
      delay(4_500L)
      onDismiss()
    }
  }

  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

  val containerColor =
    when {
      isNothing -> nothingTokens.surface2
      isDark -> echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet.copy(alpha = 0.95f)
      else -> Color(0xF8FFFFFF)
    }
  val accentColor = if (isNothing) NothingRed else CadenceBrandPalette.Mint
  val borderColor =
    when {
      isNothing -> nothingTokens.border
      isDark -> accentColor.copy(alpha = 0.38f)
      else -> Color.Black.copy(alpha = 0.08f)
    }
  val titleColor =
    when {
      isNothing -> nothingTokens.textPrimary
      isDark -> CadenceBrandPalette.TextPrimary
      else -> Color(0xFF141418)
    }
  val mutedColor =
    when {
      isNothing -> nothingTokens.textSecondary
      isDark -> CadenceBrandPalette.TextMuted
      else -> Color(0xFF5A5A66)
    }

  AnimatedVisibility(
    visible = visible,
    enter =
      fadeIn() +
        slideInVertically(
          initialOffsetY = { -it - 40 },
          animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        ),
    exit =
      fadeOut() +
        slideOutVertically(
          targetOffsetY = { -it - 40 },
        ),
    modifier =
      modifier
        .statusBarsPadding()
        .padding(top = 12.dp, start = 20.dp, end = 20.dp),
  ) {
    val pillOffsetY = remember { Animatable(0f) }
    val pillScope = rememberCoroutineScope()
    val pillDensity = LocalDensity.current.density
    LaunchedEffect(visible) { if (visible) pillOffsetY.snapTo(0f) }
    Surface(
      shape = CircleShape,
      color = containerColor,
      border = BorderStroke(1.dp, borderColor),
      modifier =
        Modifier
          .graphicsLayer { translationY = pillOffsetY.value }
          .shadow(elevation = if (isDark) 12.dp else 6.dp, shape = CircleShape)
          .clip(CircleShape)
          .pointerInput(pillDensity) {
            val dismissPx = SwipeGesturePolicy.DISMISS_THRESHOLD_DP * pillDensity
            val velocityTracker = VelocityTracker()
            var totalDy = 0f
            detectVerticalDragGestures(
              onDragStart = {
                totalDy = 0f
                velocityTracker.resetTracking()
              },
              onVerticalDrag = { change, dragAmount ->
                change.consume()
                velocityTracker.addPointerInputChange(change)
                totalDy = (totalDy + dragAmount).coerceAtMost(12f * pillDensity)
                pillScope.launch { pillOffsetY.snapTo(totalDy) }
              },
              onDragCancel = {
                totalDy = 0f
                velocityTracker.resetTracking()
                pillScope.launch { pillOffsetY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
              },
              onDragEnd = {
                val vyDp = velocityTracker.calculateVelocity().y / pillDensity
                velocityTracker.resetTracking()
                if (totalDy <= -dismissPx || (totalDy < 0f && vyDp <= -SwipeGesturePolicy.DISMISS_FLING_DP_PER_SEC)) {
                  onDismiss()
                } else {
                  pillScope.launch { pillOffsetY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
                }
                totalDy = 0f
              },
            )
          }
          .clickable { onTap() },
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(start = 8.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier
              .size(26.dp)
              .clip(CircleShape)
              .background(accentColor.copy(alpha = 0.18f)),
        ) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(16.dp),
          )
        }
        Text(
          text = "Updated to v$versionName",
          color = titleColor,
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          softWrap = false,
        )
        Text(
          text = "What's new",
          color = mutedColor,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          softWrap = false,
        )
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier
              .size(48.dp)
              .clip(CircleShape)
              .clickable(onClick = onDismiss),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.Transparent),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Dismiss",
              tint = mutedColor,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }
  }
}

/**
 * Compact 3-line summary bottom sheet opened when the user taps the post-update floating pill.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateHighlightsSheet(
  versionName: String,
  bullets: List<String>,
  onFullChangelog: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

  val sheetColor =
    when {
      isNothing -> nothingTokens.surface1
      isDark -> CadenceBrandPalette.SurfaceStrong
      else -> MaterialTheme.colorScheme.surface
    }
  val titleColor =
    when {
      isNothing -> nothingTokens.textPrimary
      isDark -> CadenceBrandPalette.TextPrimary
      else -> MaterialTheme.colorScheme.onSurface
    }
  val mutedColor =
    when {
      isNothing -> nothingTokens.textSecondary
      isDark -> CadenceBrandPalette.TextMuted
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  val accentColor = if (isNothing) NothingRed else CadenceBrandPalette.Mint
  val buttonFg = if (isNothing) Color.White else CadenceBrandPalette.OnMint

  val displayBullets =
    bullets.ifEmpty {
      listOf("You're on the latest build with performance polish and bug fixes.")
    }

  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetColor,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp)
          .padding(bottom = 10.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier
              .size(32.dp)
              .clip(CircleShape)
              .background(accentColor.copy(alpha = 0.16f)),
        ) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp),
          )
        }
        Column {
          Text(
            text = "Updated to v$versionName",
            color = titleColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = "Here's what changed in this build",
            color = mutedColor,
            fontSize = 12.5.sp,
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        displayBullets.take(3).forEach { line ->
          Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(
              modifier =
                Modifier
                  .padding(top = 7.dp)
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(accentColor),
            )
            Text(
              text = line,
              color = titleColor.copy(alpha = 0.9f),
              fontSize = 14.sp,
              lineHeight = 20.sp,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      Spacer(Modifier.height(2.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(onClick = {
          onDismiss()
          onFullChangelog()
        }) {
          Text(
            text = "Full changelog",
            color = if (isNothing) nothingTokens.textSecondary else CadenceBrandPalette.Lavender,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Button(
          onClick = onDismiss,
          shape = CircleShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = accentColor,
              contentColor = buttonFg,
            ),
        ) {
          Text(
            text = "Got it",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp),
          )
        }
      }
    }
  }
}

/**
 * Sleek top-center floating pill shown mid-song once a silent background update finishes downloading
 * and passes SHA-256 verification. Never interrupts active playback.
 */
@Composable
fun UpdateReadyBannerPill(
  visible: Boolean,
  versionName: String,
  onInstall: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

  val containerColor =
    when {
      isNothing -> nothingTokens.surface2
      isDark -> echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet.copy(alpha = 0.95f)
      else -> Color(0xF8FFFFFF)
    }
  val accentColor = if (isNothing) NothingRed else CadenceBrandPalette.Mint
  val borderColor =
    when {
      isNothing -> nothingTokens.border
      isDark -> accentColor.copy(alpha = 0.44f)
      else -> Color.Black.copy(alpha = 0.1f)
    }
  val titleColor =
    when {
      isNothing -> nothingTokens.textPrimary
      isDark -> CadenceBrandPalette.TextPrimary
      else -> Color(0xFF141418)
    }

  AnimatedVisibility(
    visible = visible,
    enter =
      fadeIn() +
        slideInVertically(
          initialOffsetY = { -it - 40 },
          animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        ),
    exit =
      fadeOut() +
        slideOutVertically(
          targetOffsetY = { -it - 40 },
        ),
    modifier =
      modifier
        .statusBarsPadding()
        .padding(top = 12.dp, start = 20.dp, end = 20.dp),
  ) {
    val readyOffsetY = remember { Animatable(0f) }
    val readyScope = rememberCoroutineScope()
    val readyDensity = LocalDensity.current.density
    LaunchedEffect(visible) { if (visible) readyOffsetY.snapTo(0f) }
    Surface(
      shape = CircleShape,
      color = containerColor,
      border = BorderStroke(1.dp, borderColor),
      modifier =
        Modifier
          .graphicsLayer { translationY = readyOffsetY.value }
          .shadow(elevation = if (isDark) 12.dp else 6.dp, shape = CircleShape)
          .clip(CircleShape)
          .pointerInput(readyDensity) {
            val dismissPx = SwipeGesturePolicy.DISMISS_THRESHOLD_DP * readyDensity
            val velocityTracker = VelocityTracker()
            var totalDy = 0f
            detectVerticalDragGestures(
              onDragStart = {
                totalDy = 0f
                velocityTracker.resetTracking()
              },
              onVerticalDrag = { change, dragAmount ->
                change.consume()
                velocityTracker.addPointerInputChange(change)
                totalDy = (totalDy + dragAmount).coerceAtMost(12f * readyDensity)
                readyScope.launch { readyOffsetY.snapTo(totalDy) }
              },
              onDragCancel = {
                totalDy = 0f
                velocityTracker.resetTracking()
                readyScope.launch { readyOffsetY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
              },
              onDragEnd = {
                val vyDp = velocityTracker.calculateVelocity().y / readyDensity
                velocityTracker.resetTracking()
                if (totalDy <= -dismissPx || (totalDy < 0f && vyDp <= -SwipeGesturePolicy.DISMISS_FLING_DP_PER_SEC)) {
                  onDismiss()
                } else {
                  readyScope.launch { readyOffsetY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
                }
                totalDy = 0f
              },
            )
          }
          .clickable { onInstall() },
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(start = 8.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier
              .size(26.dp)
              .clip(CircleShape)
              .background(accentColor.copy(alpha = 0.18f)),
        ) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(16.dp),
          )
        }
        Text(
          text = "Update v$versionName ready",
          color = titleColor,
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          softWrap = false,
        )
        Text(
          text = "Install",
          color = accentColor,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.ExtraBold,
          maxLines = 1,
          softWrap = false,
        )
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier
              .size(48.dp)
              .clip(CircleShape)
              .clickable(onClick = onDismiss),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Dismiss",
            tint = titleColor.copy(alpha = 0.7f),
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}
