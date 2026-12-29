package echo.music.iad1tya.ui.screens.ambient

import android.app.Activity
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.view.WindowManager
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.constants.*
import echo.music.iad1tya.extensions.togglePlayPause
import echo.music.iad1tya.ui.player.InlineLyricsView
import echo.music.iad1tya.ui.player.SwipeGesturePolicy
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.abs

@Composable
@androidx.compose.material3.ExperimentalMaterial3Api
fun AmbientModeScreen(navController: NavController) {
  val context = LocalContext.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val artScale by rememberPreference(AmbientArtScaleKey, 0.85f)
  val showArt by rememberPreference(AmbientShowArtKey, true)
  val fullScreenArt by rememberPreference(AmbientFullScreenArtKey, false)

  val showTitle by rememberPreference(AmbientShowTitleKey, false)
  val showArtist by rememberPreference(AmbientShowArtistKey, false)
  val showLyrics by rememberPreference(AmbientShowLyricsKey, true)
  val spacing by rememberPreference(AmbientSpacingKey, 32f)

  val allowOrientationLock = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current.allowOrientationLock
  DisposableEffect(allowOrientationLock) {
    val activity = context as? Activity
    val originalOrientation =
      activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    if (allowOrientationLock) {
      activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    val window = activity?.window
    var windowInsetsController: WindowInsetsControllerCompat? = null
    if (window != null) {
      window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      windowInsetsController = WindowInsetsControllerCompat(window, window.decorView)
      windowInsetsController.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
    }

    onDispose {
      if (allowOrientationLock) {
        activity?.requestedOrientation = originalOrientation
      }
      if (window != null) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        windowInsetsController?.show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }

  var predictiveBackProgress by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
  PredictiveBackHandler { progressFlow ->
    try {
      progressFlow.collect { backEvent ->
        predictiveBackProgress = backEvent.progress.coerceIn(0f, 1f)
      }
      predictiveBackProgress = 0f
      navController.popBackStack()
    } catch (_: CancellationException) {
      predictiveBackProgress = 0f
    }
  }

  var showSettingsSheet by remember { mutableStateOf(false) }

  val density = LocalDensity.current
  val configuration = LocalConfiguration.current
  val audioManager = context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager

  val ambientSwipeEnabled by
    echo.music.iad1tya.utils.rememberPreference(
      echo.music.iad1tya.constants.SwipeThumbnailKey,
      defaultValue = true,
    )
  val ambientSwipeSensitivity by
    echo.music.iad1tya.utils.rememberPreference(
      echo.music.iad1tya.constants.SwipeSensitivityKey,
      defaultValue = 0.73f,
    )
  val listenTogetherManager = echo.music.iad1tya.LocalListenTogetherManager.current
  val isAmbientGuest = listenTogetherManager?.isGuestPlaybackRestricted ?: false

  val ambientLayoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
  val ambientHaptics = androidx.compose.ui.platform.LocalHapticFeedback.current
  var containerWidthPx by remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
  Box(
    modifier =
      Modifier.fillMaxSize()
        .pointerInput(ambientSwipeEnabled, ambientSwipeSensitivity, isAmbientGuest, ambientLayoutDirection) {
        containerWidthPx = size.width.toFloat().coerceAtLeast(1f)
        val lockMinPx = with(density) { SwipeGesturePolicy.AXIS_LOCK_MIN_DP.dp.toPx() }
        val edgePx = with(density) { SwipeGesturePolicy.DOCK_EDGE_EXCLUSION_DP.dp.toPx() }
        val volumeStepPx = with(density) { 32.dp.toPx() }
        var totalX = 0f
        var totalY = 0f
        var volumeAccumY = 0f
        var lockedAxis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
        var ignoreDrag = false
        var crossedThreshold = false
        val velocityTracker = VelocityTracker()

        detectDragGestures(
          onDragStart = { startOffset ->
            totalX = 0f
            totalY = 0f
            volumeAccumY = 0f
            crossedThreshold = false
            velocityTracker.resetTracking()
            lockedAxis = 0
            ignoreDrag = startOffset.x < edgePx || startOffset.x > (size.width - edgePx)
          },
          onDragCancel = {
            totalX = 0f
            totalY = 0f
            volumeAccumY = 0f
            crossedThreshold = false
            ignoreDrag = false
            velocityTracker.resetTracking()
            lockedAxis = 0
          },
          onDragEnd = {
            if (!ignoreDrag && lockedAxis == 1 && ambientSwipeEnabled && !isAmbientGuest) {
              val logicalDxDp = with(density) { SwipeGesturePolicy.applyRtl(totalX, ambientLayoutDirection).toDp().value }
              val rawVxDpPerSec = with(density) { velocityTracker.calculateVelocity().x.toDp().value }
              val logicalVxDpPerSec = SwipeGesturePolicy.applyRtl(rawVxDpPerSec, ambientLayoutDirection)
              val decision =
                SwipeGesturePolicy.evaluate(
                  surface = SwipeGesturePolicy.Surface.MUSIC_COVER,
                  containerWidthDp = with(density) { containerWidthPx.toDp() },
                  dxDp = logicalDxDp,
                  vxDpPerSec = logicalVxDpPerSec,
                  sensitivity = ambientSwipeSensitivity,
                )
              when (decision) {
                SwipeGesturePolicy.Decision.PREVIOUS ->
                  if (playerConnection.player.previousMediaItemIndex != -1) {
                    playerConnection.skipToPreviousItem()
                  }
                SwipeGesturePolicy.Decision.NEXT ->
                  if (playerConnection.player.nextMediaItemIndex != -1) {
                    playerConnection.seekToNext()
                  }
                SwipeGesturePolicy.Decision.NONE -> Unit
              }
            }
            totalX = 0f
            totalY = 0f
            volumeAccumY = 0f
            crossedThreshold = false
            ignoreDrag = false
            velocityTracker.resetTracking()
            lockedAxis = 0
          },
          onDrag = { change, dragAmount ->
            if (ignoreDrag) return@detectDragGestures
            velocityTracker.addPointerInputChange(change)
            totalX += dragAmount.x
            totalY += dragAmount.y

            if (lockedAxis == 0) {
              val absX = abs(totalX)
              val absY = abs(totalY)
              if (absX >= lockMinPx && absX >= absY * SwipeGesturePolicy.AXIS_LOCK_RATIO) {
                lockedAxis = 1
              } else if (absY >= lockMinPx && absY >= absX * SwipeGesturePolicy.AXIS_LOCK_RATIO) {
                lockedAxis = 2
              }
            }

            if (lockedAxis == 1) {
              change.consume()
              val logicalDx = SwipeGesturePolicy.applyRtl(totalX, ambientLayoutDirection)
              val canAdvance =
                (logicalDx < 0f && playerConnection.player.nextMediaItemIndex != -1) ||
                  (logicalDx > 0f && playerConnection.player.previousMediaItemIndex != -1)
              val thresholdPx =
                SwipeGesturePolicy.distanceThresholdPx(
                  surface = SwipeGesturePolicy.Surface.MUSIC_COVER,
                  containerWidthPx = containerWidthPx,
                  density = density.density,
                  sensitivity = ambientSwipeSensitivity,
                )
              val nowCrossed = canAdvance && abs(logicalDx) >= thresholdPx
              if (nowCrossed && !crossedThreshold) {
                ambientHaptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
              }
              crossedThreshold = nowCrossed
            } else if (lockedAxis == 2) {
              change.consume()
              volumeAccumY += dragAmount.y
              if (abs(volumeAccumY) >= volumeStepPx) {
                val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                if (volumeAccumY < 0 && currentVolume < maxVolume) {
                  audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI,
                  )
                } else if (volumeAccumY > 0 && currentVolume > 0) {
                  audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI,
                  )
                }
                volumeAccumY = 0f
              }
            }
          },
        )
      },
  ) {
    val isNothing = MaterialTheme.isNothingTheme
    val nothingTokens = MaterialTheme.nothing
    AmbientGlowBackground(mediaMetadata = mediaMetadata, modifier = Modifier.fillMaxSize())
    Row(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            val scale = 1f - predictiveBackProgress * 0.06f
            scaleX = scale
            scaleY = scale
            alpha = 1f - predictiveBackProgress * 0.25f
          }
          .safeDrawingPadding(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (showArt) {
        // Left Side: Album Art & Info
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxHeight()
              .padding(
                start = if (showLyrics) spacing.dp else 0.dp,
                end = if (showLyrics) (spacing / 2).dp else 0.dp,
                top = 32.dp,
                bottom = 32.dp,
              ),
          contentAlignment = if (showLyrics) Alignment.CenterEnd else Alignment.Center,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val artShape = RoundedCornerShape(if (isNothing) 20.dp else 16.dp)
            Box(
              modifier =
                Modifier.fillMaxHeight(artScale)
                  .aspectRatio(1f)
                  .clip(artShape)
                  .then(
                    if (isNothing) Modifier.border(1.dp, nothingTokens.border, artShape)
                    else Modifier,
                  )
                  .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { playerConnection.togglePlayPause() })
                  },
            ) {
              AsyncImage(
                model = mediaMetadata?.thumbnailUrl,
                contentDescription = "Album Art",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
              AmbientCanvasBackground(modifier = Modifier.fillMaxSize())
            }

            if (showTitle || showArtist) {
              Spacer(modifier = Modifier.height(16.dp))
              if (showTitle) {
                Text(
                  text = mediaMetadata?.title ?: "",
                  style =
                    if (isNothing) NothingTextStyles.trackTitle
                    else MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                  color = if (isNothing) nothingTokens.textPrimary else Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (showArtist) {
                Text(
                  text = mediaMetadata?.artists?.joinToString { it.name } ?: "",
                  style =
                    if (isNothing) NothingTextStyles.meta else MaterialTheme.typography.bodyLarge,
                  color =
                    if (isNothing) nothingTokens.textSecondary else Color.White.copy(alpha = 0.7f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      // Right Side: Lyrics
      if (showLyrics) {
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxHeight()
              .padding(
                start = if (showArt) (spacing / 2).dp else 32.dp,
                end = if (showArt) spacing.dp else 32.dp,
                top = 32.dp,
                bottom = 32.dp,
              ),
          contentAlignment = if (showArt) Alignment.CenterStart else Alignment.Center,
        ) {
          InlineLyricsView(
            mediaMetadata = mediaMetadata,
            showLyrics = true,
            modifier = if (showArt) Modifier else Modifier.fillMaxWidth(0.6f),
            positionProvider = { playerConnection.player.currentPosition },
          )
        }
      }
    }

    // Top Left Controls
    Box(
      modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(16.dp),
    ) {
      var expandedMenu by remember { mutableStateOf(false) }
      IconButton(onClick = { expandedMenu = true }) {
        Icon(
          imageVector = androidx.compose.material.icons.Icons.Rounded.MoreVert,
          contentDescription = "Menu",
          tint = Color.White.copy(alpha = 0.78f),
        )
      }

      androidx.compose.material3.DropdownMenu(
        expanded = expandedMenu,
        shape = echo.music.iad1tya.ui.component.CadenceSheetDefaults.MenuShape,
        containerColor = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated,
        onDismissRequest = { expandedMenu = false },
      ) {
        androidx.compose.material3.DropdownMenuItem(
          text = { Text("Settings") },
          leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
          onClick = {
            expandedMenu = false
            showSettingsSheet = true
          },
        )
        androidx.compose.material3.DropdownMenuItem(
          text = { Text("Back") },
          leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null) },
          onClick = {
            expandedMenu = false
            navController.popBackStack()
          },
        )
      }
    }

    if (showSettingsSheet) {
      androidx.compose.ui.window.Dialog(
        onDismissRequest = { showSettingsSheet = false },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
              ) {
                showSettingsSheet = false
              }
              .padding(16.dp),
          contentAlignment = Alignment.CenterEnd,
        ) {
          androidx.compose.material3.Surface(
            modifier =
              Modifier.fillMaxHeight()
                .widthIn(min = 300.dp, max = 420.dp)
                .fillMaxWidth(0.5f)
                .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
              ) {}, // consume clicks so they don't dismiss
            shape = RoundedCornerShape(24.dp),
            color = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet,
            tonalElevation = 0.dp,
          ) {
            echo.music.iad1tya.ui.screens.settings.AmbientSettingsContent(
              modifier = Modifier.padding(8.dp),
            )
          }
        }
      }
    }
  }
}
