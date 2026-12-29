package echo.music.iad1tya.ui.player

import android.content.res.Configuration
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.Stable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.CropAlbumArtKey
import echo.music.iad1tya.constants.DarkModeKey
import echo.music.iad1tya.constants.DockedMiniPlayerHeight
import echo.music.iad1tya.constants.MiniPlayerBackgroundStyleKey
import echo.music.iad1tya.constants.MiniPlayerHeight
import echo.music.iad1tya.constants.PlayerBackgroundStyle
import echo.music.iad1tya.constants.PureBlackKey
import echo.music.iad1tya.constants.PureBlackMiniPlayerKey
import echo.music.iad1tya.constants.SwipeSensitivityKey
import echo.music.iad1tya.constants.SwipeThumbnailKey
import echo.music.iad1tya.constants.ThumbnailCornerRadius
import echo.music.iad1tya.constants.UseFloatingNavBarKey
import echo.music.iad1tya.constants.UseNewMiniPlayerDesignKey
import echo.music.iad1tya.echomusic.AudioDeviceBottomSheet
import echo.music.iad1tya.echomusic.isBluetoothHeadphoneConnected
import echo.music.iad1tya.listentogether.ListenTogetherManager
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.playback.CastConnectionHandler
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.ui.component.GlassComponent
import echo.music.iad1tya.ui.component.HeartBurstIcon
import echo.music.iad1tya.ui.component.Icon as MIcon
import echo.music.iad1tya.ui.component.LocalGlassEffectConfig
import echo.music.iad1tya.ui.component.NothingCircularProgressArtwork
import echo.music.iad1tya.ui.component.NothingMiniProgressLine
import echo.music.iad1tya.ui.component.isGlassSupported
import echo.music.iad1tya.ui.component.liquidGlass
import echo.music.iad1tya.ui.screens.settings.DarkMode
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.PlayerColorExtractor
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PolygonCookieShape(val sides: Int, val indent: Float) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val path = Path()
    val maxRadius = minOf(size.width, size.height) / 2f
    val cx = size.width / 2f
    val cy = size.height / 2f

    val steps = 120
    for (i in 0..steps) {
      val angle = i * Math.PI * 2 / steps
      val r = maxRadius * (1f - indent + indent * cos(sides * angle))
      val x = cx + r * cos(angle)
      val y = cy + r * sin(angle)
      if (i == 0) path.moveTo(x.toFloat(), y.toFloat()) else path.lineTo(x.toFloat(), y.toFloat())
    }
    path.close()
    return Outline.Generic(path)
  }
}

@Stable
class ProgressState(
  private val positionState: MutableLongState,
  private val durationState: MutableLongState,
) {
  val durationMs: Long
    get() = durationState.longValue

  val progress: Float
    get() {
      val duration = durationState.longValue
      return if (duration > 0) (positionState.longValue.toFloat() / duration).coerceIn(0f, 1f)
      else 0f
    }
}

@Composable
fun MiniPlayer(
  positionState: MutableLongState,
  durationState: MutableLongState,
  modifier: Modifier = Modifier,
  isInlineWithNav: Boolean = false,
  onClick: () -> Unit = {},
) {
  val useNewMiniPlayerDesign by
    rememberPreference(
      UseNewMiniPlayerDesignKey,
      echo.music.iad1tya.constants.DefaultUseNewMiniPlayerDesign,
    )

  val (useFloatingNavBar) = rememberPreference(UseFloatingNavBarKey, defaultValue = false)
  val progressState = remember { ProgressState(positionState, durationState) }

  if (!useFloatingNavBar) {
    SpotifyDockedMiniPlayer(
      progressState = progressState,
      onClick = onClick,
      modifier = modifier,
    )
    return
  }

  if (useFloatingNavBar) {
    val isNothing = MaterialTheme.isNothingTheme
    val tokens = MaterialTheme.nothing
    val miniPlayerBackground by
      rememberEnumPreference(
        MiniPlayerBackgroundStyleKey,
        defaultValue = PlayerBackgroundStyle.LIVE_MESH,
      )
    val pureBlackMini by rememberPreference(PureBlackMiniPlayerKey, defaultValue = false)

    val isSystemInDarkTheme = androidx.compose.foundation.isSystemInDarkTheme()
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.ON)
    val useDarkTheme =
      remember(darkTheme, isSystemInDarkTheme) {
        if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
      }
    val pureBlackGlobalPref by
      rememberPreference(echo.music.iad1tya.constants.PureBlackKey, defaultValue = true)
    val globalPureBlack = pureBlackGlobalPref && useDarkTheme

    val pureBlack = pureBlackMini && useDarkTheme

    val glassConfig = LocalGlassEffectConfig.current
    val useGlass =
      !isNothing &&
        glassConfig.isEnabledFor(GlassComponent.MINI_PLAYER) &&
        isGlassSupported()

    val bgTint =
      when {
        isNothing -> if (tokens.isDark) tokens.canvas else tokens.surface1
        useGlass -> Color.Transparent
        pureBlack -> Color.Black
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
      }

    val tabBarContentModifier =
      when {
        isNothing ->
          Modifier.clip(RoundedCornerShape(percent = 50))
            .background(bgTint)
            .border(1.dp, tokens.border, RoundedCornerShape(percent = 50))
        useGlass ->
          Modifier.liquidGlass(
            config = glassConfig,
            shape = RoundedCornerShape(percent = 50),
          )
        else -> Modifier.clip(RoundedCornerShape(percent = 50)).background(bgTint)
      }

    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .height(MiniPlayerHeight)
          .padding(
            horizontal = if (isNothing) 12.dp else 16.dp,
            vertical = if (isNothing) 0.dp else 8.dp,
          ),
      contentAlignment = Alignment.Center,
    ) {
      FloatingMiniPlayer(
        isInline = false,
        contentColor =
          when {
            isNothing -> tokens.textPrimary
            useGlass && glassConfig.textColor != androidx.compose.ui.graphics.Color.Unspecified ->
              glassConfig.textColor
            pureBlack -> androidx.compose.ui.graphics.Color.White
            else -> androidx.compose.material3.MaterialTheme.colorScheme.onSurface
          },
        onClick = onClick,
        progressProvider = { progressState.progress },
        modifier =
          Modifier.fillMaxWidth()
            .then(
              if (echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current.isCompactPhone) Modifier
              else Modifier.wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = echo.music.iad1tya.ui.theme.CadenceTokens.miniPlayerMaxWidthMedium),
            )
            .then(tabBarContentModifier),
      )
    }
  } else if (useNewMiniPlayerDesign) {
    NewMiniPlayer(
      progressState = progressState,
      isInlineWithNav = isInlineWithNav,
      modifier = modifier,
    )
  } else {
    val legacyInlineStartPadding by
      animateDpAsState(
        targetValue =
          if (isInlineWithNav) {
            echo.music.iad1tya.constants.FloatingToolbarHorizontalPadding + MiniPlayerHeight + 8.dp
          } else {
            0.dp
          },
        animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.playerCloseSpring,
        label = "legacyMiniPlayerInlineStartPadding",
      )
    Box(
      modifier =
        modifier.fillMaxWidth().graphicsLayer {
          translationX = legacyInlineStartPadding.coerceAtLeast(0.dp).toPx()
        },
    ) {
      LegacyMiniPlayer(progressState = progressState, modifier = Modifier.align(Alignment.Center))
    }
  }
}

@Composable
private fun SpotifyDockedMiniPlayer(
  progressState: ProgressState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val database = LocalDatabase.current
  val context = LocalContext.current
  val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
  val layoutDirection = LocalLayoutDirection.current
  val coroutineScope = rememberCoroutineScope()

  val isLanRemote by playerConnection.lanSync.isRemoteControlling.collectAsStateWithLifecycle()
  val localMediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val lanRemoteMediaMetadata by
    playerConnection.lanSync.remoteMediaMetadata.collectAsStateWithLifecycle()
  val mediaMetadata =
    if (isLanRemote) (lanRemoteMediaMetadata ?: localMediaMetadata) else localMediaMetadata
  val localIsPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()
  val lanRemotePlaying by playerConnection.lanSync.remotePlaying.collectAsStateWithLifecycle()
  val isPlaying = if (isLanRemote) lanRemotePlaying else localIsPlaying
  val flacUpgradedMediaId by playerConnection.flacUpgradedMediaId.collectAsStateWithLifecycle()
  val isFlacUpgraded = mediaMetadata?.id != null && flacUpgradedMediaId == mediaMetadata.id
  val playbackState by playerConnection.playbackState.collectAsStateWithLifecycle()

  val songId = mediaMetadata?.id.orEmpty()
  val librarySong by
    remember(songId) {
        if (songId.isNotBlank()) database.song(songId)
        else kotlinx.coroutines.flow.flowOf(null)
      }
      .collectAsStateWithLifecycle(initialValue = null)
  val isLiked = librarySong?.song?.liked == true

  val swipeThumbnailPref by rememberPreference(SwipeThumbnailKey, true)
  val swipeSensitivity by rememberPreference(SwipeSensitivityKey, 0.73f)
  val listenTogetherManager = LocalListenTogetherManager.current
  val isListenTogetherGuest = listenTogetherManager?.let { it.isInRoom && !it.isHost } ?: false
  val swipeEnabled = swipeThumbnailPref && !isListenTogetherGuest

  val (gradientColors, onGradientColorsChange) =
    remember { mutableStateOf<List<Color>>(emptyList()) }
  MiniPlayerColorExtractor(
    mediaMetadata = mediaMetadata,
    miniPlayerBackground = PlayerBackgroundStyle.GRADIENT,
    onGradientColorsChange = onGradientColorsChange,
  )

  val baseCardBg = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated
  val targetCardColor =
    remember(gradientColors) {
      val seed = gradientColors.firstOrNull()
      if (seed != null) lerp(baseCardBg, seed, 0.28f) else baseCardBg
    }
  val cardColor by
    androidx.compose.animation.animateColorAsState(
      targetValue = targetCardColor,
      animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.colorCrossfadeSpec(),
      label = "miniPlayerTint",
    )

  val primaryColor = MaterialTheme.colorScheme.primary
  val onSurfaceColor = Color.White
  val trackColor = Color.White.copy(alpha = 0.24f)
  val cardShape = RoundedCornerShape(6.dp)
  val artShape =
    remember {
      RoundedCornerShape(
        echo.music.iad1tya.ui.theme.CadenceTokens.concentricRadius(
          outer = 6.dp,
          padding = 8.dp,
          preferredInner = 4.dp,
        ),
      )
    }
  val connectedDeviceName by
    androidx.compose.runtime.produceState<String?>(
      initialValue = echo.music.iad1tya.echomusic.getConnectedBluetoothDeviceName(context),
      key1 = context,
    ) {
      val audioManager =
        context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
      val callback =
        object : android.media.AudioDeviceCallback() {
          override fun onAudioDevicesAdded(addedDevices: Array<out android.media.AudioDeviceInfo>?) {
            value = echo.music.iad1tya.echomusic.getConnectedBluetoothDeviceName(context)
          }

          override fun onAudioDevicesRemoved(removedDevices: Array<out android.media.AudioDeviceInfo>?) {
            value = echo.music.iad1tya.echomusic.getConnectedBluetoothDeviceName(context)
          }
        }
      runCatching {
        audioManager.registerAudioDeviceCallback(
          callback,
          android.os.Handler(android.os.Looper.getMainLooper()),
        )
      }
      awaitDispose {
        runCatching { audioManager.unregisterAudioDeviceCallback(callback) }
      }
    }
  val hasConnectedDevice = !connectedDeviceName.isNullOrBlank()
  val spotifyGreen = MaterialTheme.colorScheme.primary
  val dragOffsetX = remember { Animatable(0f) }
  // Conflated drag channel: eliminates per-pointer-move coroutine allocation during swipes.
  val dragChannel = remember { kotlinx.coroutines.channels.Channel<Float>(kotlinx.coroutines.channels.Channel.CONFLATED) }
  LaunchedEffect(dragChannel) {
    for (offset in dragChannel) {
      dragOffsetX.snapTo(offset)
    }
  }
  val isMiniSwiping by remember {
    androidx.compose.runtime.derivedStateOf { kotlin.math.abs(dragOffsetX.value) > 1f }
  }
  var containerWidthPx by remember { mutableFloatStateOf(1f) }
  var dragStartMs by remember { mutableLongStateOf(0L) }
  var crossedSwipeThreshold by remember { mutableStateOf(false) }
  val lastResumeMsState = rememberLastResumeTimeMs()

  val windowLayout = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current
  val maxMiniWidth =
    when {
      windowLayout.isExpandedPortrait -> echo.music.iad1tya.ui.theme.CadenceTokens.miniPlayerMaxWidthExpanded
      windowLayout.isMedium -> echo.music.iad1tya.ui.theme.CadenceTokens.miniPlayerMaxWidthMedium
      else -> androidx.compose.ui.unit.Dp.Unspecified
    }
  val widthClampMod =
    if (maxMiniWidth != androidx.compose.ui.unit.Dp.Unspecified) {
      Modifier.wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = maxMiniWidth)
    } else {
      Modifier
    }
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .then(widthClampMod)
        .padding(horizontal = 6.dp)
        .height(DockedMiniPlayerHeight)
        .clip(cardShape)
        .background(cardColor)
        .drawWithContent {
          drawContent()
          val progress = progressState.progress
          val barHeight = 2.dp.toPx()
          val hInset = 8.dp.toPx()
          val startX = hInset
          val endX = (size.width - hInset).coerceAtLeast(startX)
          val trackWidth = (endX - startX).coerceAtLeast(0f)
          val y = size.height - barHeight / 2f - 1.dp.toPx()
          drawLine(
            color = trackColor,
            start = Offset(startX, y),
            end = Offset(endX, y),
            strokeWidth = barHeight,
            cap = StrokeCap.Round,
          )
          if (progress > 0f && trackWidth > 0f) {
            drawLine(
              color = onSurfaceColor,
              start = Offset(startX, y),
              end = Offset(startX + trackWidth * progress.coerceIn(0f, 1f), y),
              strokeWidth = barHeight,
              cap = StrokeCap.Round,
            )
          }
        }
        .clickable(onClick = onClick)
        .let { base ->
          base
            .onSizeChanged { containerWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .horizontalTrackSwipe(
              surface = SwipeGesturePolicy.Surface.DOCK,
              enabled = swipeEnabled,
              sensitivity = swipeSensitivity,
              canNextProvider = { isLanRemote || playerConnection.player.nextMediaItemIndex != -1 },
              canPreviousProvider = { isLanRemote || playerConnection.player.previousMediaItemIndex != -1 },
              isDock = true,
              lastResumeMs = lastResumeMsState.longValue,
              maxDragFraction = 0.42f,
              onVisualOffsetChange = { physicalPx -> dragChannel.trySend(physicalPx) },
              onThresholdCrossed = { crossedSwipeThreshold = it },
              onSkipDecision = { decision, widthPx ->
                val sign = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                coroutineScope.launch {
                  if (decision == SwipeGesturePolicy.Decision.NEXT) {
                    dragOffsetX.animateTo(-widthPx * 0.42f * sign, tween(110))
                    playerConnection.seekToNext()
                    dragOffsetX.snapTo(widthPx * 0.24f * sign)
                  } else if (decision == SwipeGesturePolicy.Decision.PREVIOUS) {
                    dragOffsetX.animateTo(widthPx * 0.42f * sign, tween(110))
                    playerConnection.skipToPreviousItem()
                    dragOffsetX.snapTo(-widthPx * 0.24f * sign)
                  }
                  dragOffsetX.animateTo(
                    0f,
                    echo.music.iad1tya.ui.theme.CadenceMotion.miniSwipeResetSpring,
                  )
                }
              },
              onCancelOrReset = {
                coroutineScope.launch {
                  dragOffsetX.animateTo(
                    0f,
                    echo.music.iad1tya.ui.theme.CadenceMotion.miniSwipeResetSpring,
                  )
                }
              },
            )
        },
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxSize().padding(end = 6.dp),
    ) {
      val miniVideoState = echo.music.iad1tya.ui.player.podcast.PodcastVideoSession.state
      val isMiniVideoMode =
        miniVideoState.mode == echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO &&
          mediaMetadata != null
      val miniThumbAspect by
        androidx.compose.animation.core.animateFloatAsState(
          targetValue =
            when {
              isMiniVideoMode && miniVideoState.largerVideoInMiniPlayer -> 2.0f
              isMiniVideoMode -> 16f / 9f
              else -> 1f
            },
          animationSpec = spring(dampingRatio = 0.88f, stiffness = 320f),
          label = "miniPlayerThumbAspect",
        )
      Box(
        modifier =
          if (isMiniVideoMode) {
            Modifier.fillMaxHeight()
              .aspectRatio(miniThumbAspect)
              .background(Color.White.copy(alpha = 0.08f))
          } else {
            Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp)
              .size(40.dp)
              .clip(artShape)
              .background(Color.White.copy(alpha = 0.08f))
          },
      ) {
        AsyncImage(
          model =
            remember(mediaMetadata?.thumbnailUrl) {
              echo.music.iad1tya.utils.ArtworkCacheKey.request(
                context = context,
                rawUrl = mediaMetadata?.thumbnailUrl,
                sizePx = 256,
                tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
              )
            },
          contentDescription = mediaMetadata?.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        val isPlayerSheetOpenForVideo = echo.music.iad1tya.ui.theme.LocalIsPlayerSheetActive.current
        if (
          isMiniVideoMode &&
            miniVideoState.isFirstFrameReady &&
            !miniVideoState.isAudioOnlyRescue &&
            !isPlayerSheetOpenForVideo
        ) {
          val shared = echo.music.iad1tya.ui.player.podcast.PodcastVideoSession.sharedPlayer
          if (shared != null && echo.music.iad1tya.ui.player.podcast.PodcastVideoSession.attachedVideoId == mediaMetadata?.id) {
            // Use TextureView (never SurfaceView inside a clipped Compose Box) so the live video
            // renders smoothly with zero black punch-through rectangle on Android 10-16.
            androidx.compose.ui.viewinterop.AndroidView(
              factory = { ctx ->
                android.view.TextureView(ctx).apply {
                  isOpaque = false
                  layoutParams =
                    android.widget.FrameLayout.LayoutParams(
                      android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                      android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                  tag = shared
                  shared.setVideoTextureView(this)
                }
              },
              update = { tv ->
                if (tv.isAvailable && tv.tag !== shared) {
                  tv.tag = shared
                  shared.setVideoTextureView(tv)
                }
              },
              onRelease = { tv ->
                tv.tag = null
                shared.clearVideoTextureView(tv)
              },
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      }

      Spacer(Modifier.width(10.dp))

      // Finger-following track text clipped cleanly inside its own slot (never overlaps artwork)
      val peekNextItem =
        remember(mediaMetadata?.id) {
          val p = playerConnection.player
          val idx = p.nextMediaItemIndex
          if (idx != -1 && idx in 0 until p.mediaItemCount && idx != p.currentMediaItemIndex) {
            p.getMediaItemAt(idx)
          } else null
        }
      val peekPrevItem =
        remember(mediaMetadata?.id) {
          val p = playerConnection.player
          val idx = p.previousMediaItemIndex
          if (idx != -1 && idx in 0 until p.mediaItemCount && idx != p.currentMediaItemIndex) {
            p.getMediaItemAt(idx)
          } else null
        }

      Box(
        modifier = Modifier.weight(1f).clip(RoundedCornerShape(2.dp)),
        contentAlignment = Alignment.CenterStart,
      ) {
        // Peeking NEXT track title+artist sliding in from right as user drags left
        if (isMiniSwiping && peekNextItem != null) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth().graphicsLayer {
                val dx = dragOffsetX.value
                val slotWidth = (containerWidthPx * 0.6f).coerceAtLeast(180f)
                translationX = slotWidth + dx
                alpha = if (dx < -4f) (kotlin.math.abs(dx) / (slotWidth * 0.45f)).coerceIn(0f, 1f) else 0f
              },
          ) {
            val nextPeekContext = LocalContext.current
            val nextPeekPx = with(LocalDensity.current) { 30.dp.roundToPx().coerceAtLeast(64) }
            val nextPeekUrl = peekNextItem.mediaMetadata.artworkUri?.toString()
            val nextPeekModel =
              remember(nextPeekUrl, nextPeekPx) {
                echo.music.iad1tya.utils.ArtworkCacheKey.request(
                  context = nextPeekContext,
                  rawUrl = nextPeekUrl,
                  sizePx = nextPeekPx,
                  tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
                )
              }
            AsyncImage(
              model = nextPeekModel,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(30.dp).clip(RoundedCornerShape(4.dp)),
            )
            Spacer(Modifier.width(8.dp))
            Column {
              Text(
                text = peekNextItem.mediaMetadata.title?.toString().orEmpty(),
                color = onSurfaceColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = peekNextItem.mediaMetadata.artist?.toString().orEmpty(),
                color = onSurfaceColor.copy(alpha = 0.68f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        // Peeking PREVIOUS track title+artist sliding in from left as user drags right
        if (isMiniSwiping && peekPrevItem != null) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth().graphicsLayer {
                val dx = dragOffsetX.value
                val slotWidth = (containerWidthPx * 0.6f).coerceAtLeast(180f)
                translationX = -slotWidth + dx
                alpha = if (dx > 4f) (kotlin.math.abs(dx) / (slotWidth * 0.45f)).coerceIn(0f, 1f) else 0f
              },
          ) {
            val prevPeekContext = LocalContext.current
            val prevPeekPx = with(LocalDensity.current) { 30.dp.roundToPx().coerceAtLeast(64) }
            val prevPeekUrl = peekPrevItem.mediaMetadata.artworkUri?.toString()
            val prevPeekModel =
              remember(prevPeekUrl, prevPeekPx) {
                echo.music.iad1tya.utils.ArtworkCacheKey.request(
                  context = prevPeekContext,
                  rawUrl = prevPeekUrl,
                  sizePx = prevPeekPx,
                  tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
                )
              }
            AsyncImage(
              model = prevPeekModel,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(30.dp).clip(RoundedCornerShape(4.dp)),
            )
            Spacer(Modifier.width(8.dp))
            Column {
              Text(
                text = peekPrevItem.mediaMetadata.title?.toString().orEmpty(),
                color = onSurfaceColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = peekPrevItem.mediaMetadata.artist?.toString().orEmpty(),
                color = onSurfaceColor.copy(alpha = 0.68f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        Column(
          verticalArrangement = Arrangement.Center,
          modifier =
            Modifier.fillMaxWidth().graphicsLayer {
              translationX = dragOffsetX.value
              val fadeFraction =
                (kotlin.math.abs(dragOffsetX.value) / (containerWidthPx * 0.55f)).coerceIn(0f, 0.72f)
              alpha = 1f - fadeFraction
            },
        ) {
          val titleLine =
            remember(mediaMetadata?.title, mediaMetadata?.artists, hasConnectedDevice, onSurfaceColor) {
              val t = mediaMetadata?.title.orEmpty()
              val a = mediaMetadata?.artists?.joinToString(", ") { it.name }.orEmpty()
              androidx.compose.ui.text.buildAnnotatedString {
                pushStyle(
                  androidx.compose.ui.text.SpanStyle(
                    color = onSurfaceColor,
                    fontWeight = FontWeight.SemiBold,
                  ),
                )
                append(t)
                pop()
                if (hasConnectedDevice && a.isNotBlank()) {
                  pushStyle(
                    androidx.compose.ui.text.SpanStyle(
                      color = onSurfaceColor.copy(alpha = 0.68f),
                      fontWeight = FontWeight.Normal,
                    ),
                  )
                  append(" • $a")
                  pop()
                }
              }
            }
          val isPlayerSheetOpen = echo.music.iad1tya.ui.theme.LocalIsPlayerSheetActive.current
          Text(
            text = titleLine,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            modifier =
              if (!isPlayerSheetOpen) Modifier.basicMarquee(iterations = 3, initialDelayMillis = 2000)
              else Modifier,
          )
          if (hasConnectedDevice) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.bluetooth),
                contentDescription = null,
                tint = spotifyGreen,
                modifier = Modifier.size(12.dp),
              )
              Text(
                text = connectedDeviceName.orEmpty(),
                color = spotifyGreen,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier =
                  if (!isPlayerSheetOpen) Modifier.basicMarquee(iterations = 3, initialDelayMillis = 2000)
                  else Modifier,
              )
            }
          } else {
            val verifiedChannelName =
              mediaMetadata?.id?.let { id ->
                echo.music.iad1tya.podcast.VerifiedChannelResolver.getCached(id)?.cleanName
              }
            val artistText =
              miniVideoState.showNameOverride?.takeIf { it.isNotBlank() }
                ?: verifiedChannelName
                ?: mediaMetadata?.artists?.joinToString { it.name }.orEmpty()
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              if (isFlacUpgraded) {
                Text(
                  text = "FLAC",
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      fontFeatureSettings = "tnum",
                    ),
                  color = spotifyGreen,
                  modifier =
                    Modifier.clip(RoundedCornerShape(4.dp))
                      .background(spotifyGreen.copy(alpha = 0.16f))
                      .padding(horizontal = 5.dp, vertical = 1.dp),
                )
              }
              if (artistText.isNotBlank()) {
                Text(
                  text = artistText,
                  color = onSurfaceColor.copy(alpha = 0.74f),
                  fontSize = 11.5.sp,
                  lineHeight = 14.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.width(4.dp))

      // Exact Spotify-style MiniPlayer right controls: Output device + Save (+/Check) + Play/Pause
      var showMiniDeviceSheet by remember { mutableStateOf(false) }
      if (showMiniDeviceSheet) {
        AudioDeviceBottomSheet(onDismiss = { showMiniDeviceSheet = false })
      }
      var showMiniAddToPlaylistDialog by remember { mutableStateOf(false) }
      val currentDurationMs =
        progressState.durationMs.takeIf { it > 0L }
          ?: ((mediaMetadata?.duration ?: 0).takeIf { it > 0 }?.times(1000L) ?: 0L)
      val miniActiveQueue by playerConnection.service.activeQueue.collectAsStateWithLifecycle()
      val miniFromPodcastQueue =
        miniActiveQueue.playbackContext?.type ==
          echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PODCAST_SHOW
      val isMiniEpisode =
        remember(mediaMetadata?.id, mediaMetadata?.title, mediaMetadata?.duration, mediaMetadata?.musicVideoType, currentDurationMs, miniFromPodcastQueue) {
          mediaMetadata != null &&
            echo.music.iad1tya.utils.PodcastProgress.isPodcastPlayback(
              metadata = mediaMetadata,
              durationMs = currentDurationMs,
              launchedFromPodcast = miniFromPodcastQueue,
            )
        }
      val isMiniEpisodeSaved =
        echo.music.iad1tya.ui.menu.rememberIsEpisodeSavedInYourEpisodes(
          episodeId = songId,
          isEpisode = isMiniEpisode,
        )
      val miniIsRadio = songId.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX)
      val miniRadioFavs by
        echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.favorites.collectAsStateWithLifecycle()
      val isMiniSaved =
        when {
          miniIsRadio -> miniRadioFavs.any { it.mediaId == songId }
          isMiniEpisode -> isMiniEpisodeSaved
          else -> isLiked
        }
      echo.music.iad1tya.ui.menu.SavedInCurrentMediaSheet(
        isVisible = showMiniAddToPlaylistDialog && !miniIsRadio,
        mediaMetadata = mediaMetadata,
        durationMs = currentDurationMs,
        launchedFromPodcast = miniFromPodcastQueue,
        onDismiss = { showMiniAddToPlaylistDialog = false },
      )

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(36.dp)
            .clip(CircleShape)
            .clickable(
              onClick = {
                haptics.performHapticFeedback(
                  androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                )
                showMiniDeviceSheet = true
              },
            ),
      ) {
        if (hasConnectedDevice) {
          Icon(
            painter = painterResource(R.drawable.ic_player_headphones),
            contentDescription = "Audio output device",
            tint = spotifyGreen,
            modifier = Modifier.size(22.dp),
          )
        } else {
          Icon(
            painter = painterResource(R.drawable.speaker_apple),
            contentDescription = "Audio output device",
            tint = onSurfaceColor.copy(alpha = 0.92f),
            modifier = Modifier.size(22.dp),
          )
        }
      }

      val addInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
      val addPressed by addInteraction.collectIsPressedAsState()
      val addScale by
        androidx.compose.animation.core.animateFloatAsState(
          targetValue = if (addPressed) 0.78f else 1f,
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioMediumBouncy,
              stiffness = Spring.StiffnessMedium,
            ),
          label = "miniAddScale",
        )
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(36.dp)
            .graphicsLayer {
              scaleX = addScale
              scaleY = addScale
            }
            .clip(CircleShape)
            .combinedClickable(
              interactionSource = addInteraction,
              indication = null,
              onClick = {
                haptics.performHapticFeedback(
                  androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                )
                when {
                  miniIsRadio -> {
                    val fav = echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.toggleFavoriteById(songId)
                    if (fav != null) {
                      echo.music.iad1tya.ui.component.showCadenceFeedback(
                        message = if (fav) "Saved station" else "Removed station",
                        context = context,
                      )
                    }
                  }
                  !isMiniSaved -> {
                    // Locked A1 contract: 1-tap unsaved = instant save + "Change" snackbar
                    playerConnection.toggleLike()
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message = if (isMiniEpisode) "Saved to Your Episodes" else "Added to Liked Songs",
                      context = context,
                      actionLabel = "Change",
                      onAction = { showMiniAddToPlaylistDialog = true },
                    )
                  }
                  else -> {
                    // Locked A1 contract: 1-tap checked = open Save to... sheet
                    showMiniAddToPlaylistDialog = true
                  }
                }
              },
              onLongClick = {
                if (!miniIsRadio) {
                  haptics.performHapticFeedback(
                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress,
                  )
                  showMiniAddToPlaylistDialog = true
                }
              },
            ),
      ) {
        if (isMiniSaved) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(22.dp)
                .clip(CircleShape)
                .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
          ) {
            Icon(
              painter = painterResource(R.drawable.check),
              contentDescription = if (isMiniEpisode) "Saved in Your Episodes" else "Saved in library",
              tint = Color.Black,
              modifier = Modifier.size(14.dp),
            )
          }
        } else {
          Icon(
            painter = painterResource(R.drawable.ic_player_add_circle),
            contentDescription = if (isMiniEpisode) "Save to Your Episodes" else "Add to playlist",
            tint = onSurfaceColor.copy(alpha = 0.92f),
            modifier = Modifier.size(22.dp),
          )
        }
      }

      val playInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
      val playPressed by playInteraction.collectIsPressedAsState()
      val playScale by
        androidx.compose.animation.core.animateFloatAsState(
          targetValue = if (playPressed) 0.80f else 1f,
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioMediumBouncy,
              stiffness = Spring.StiffnessMedium,
            ),
          label = "miniPlayScale",
        )
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(38.dp)
            .graphicsLayer {
              scaleX = playScale
              scaleY = playScale
            }
            .clip(CircleShape)
            .clickable(
              interactionSource = playInteraction,
              indication = null,
              onClick = {
                haptics.performHapticFeedback(
                  androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                )
                if (playbackState == Player.STATE_ENDED && !isLanRemote) {
                  playerConnection.player.seekTo(0, 0)
                  playerConnection.player.playWhenReady = true
                } else {
                  playerConnection.togglePlayPause()
                }
              },
            ),
      ) {
        androidx.compose.animation.AnimatedContent(
          targetState = isPlaying,
          transitionSpec = {
            androidx.compose.animation.ContentTransform(
              targetContentEnter =
                androidx.compose.animation.scaleIn(
                  initialScale = 0.65f,
                  animationSpec = tween(160),
                ) + fadeIn(tween(140)),
              initialContentExit =
                androidx.compose.animation.scaleOut(
                  targetScale = 0.65f,
                  animationSpec = tween(120),
                ) + fadeOut(tween(110)),
            )
          },
          label = "miniPlayPauseMorph",
        ) { playing ->
          Icon(
            painter = painterResource(if (playing) R.drawable.pause else R.drawable.play),
            contentDescription = if (playing) "Pause" else "Play",
            tint = onSurfaceColor,
            modifier = Modifier.size(30.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun NewMiniPlayer(
  progressState: ProgressState,
  isInlineWithNav: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val playerConnection = LocalPlayerConnection.current ?: return

  val pureBlackMini by rememberPreference(PureBlackMiniPlayerKey, defaultValue = false)
  val isSystemInDarkTheme = isSystemInDarkTheme()
  val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
  val useDarkTheme =
    remember(darkTheme, isSystemInDarkTheme) {
      if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
    }

  val miniPlayerBackground by
    rememberEnumPreference(
      MiniPlayerBackgroundStyleKey,
      defaultValue = PlayerBackgroundStyle.DEFAULT,
    )

  val pureBlackGlobalPref by
    rememberPreference(echo.music.iad1tya.constants.PureBlackKey, defaultValue = true)
  val globalPureBlack = pureBlackGlobalPref && useDarkTheme
  val isFollowTheme = miniPlayerBackground == PlayerBackgroundStyle.DEFAULT
  val pureBlack = if (isFollowTheme) pureBlackMini && useDarkTheme else pureBlackMini && useDarkTheme

  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val glassConfig = LocalGlassEffectConfig.current
  val useGlass =
    !isNothing &&
      (miniPlayerBackground == PlayerBackgroundStyle.LIQUID_GLASS ||
        glassConfig.isEnabledFor(GlassComponent.MINI_PLAYER)) &&
      isGlassSupported()
  val bgTint =
    when {
      isNothing -> if (tokens.isDark) tokens.canvas else tokens.surface1
      useGlass -> Color.Transparent
      pureBlack -> Color.Black
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

  val playbackState by playerConnection.playbackState.collectAsStateWithLifecycle()
  val localMediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val isLanRemote by playerConnection.lanSync.isRemoteControlling.collectAsStateWithLifecycle()
  val lanRemoteMediaMetadata by playerConnection.lanSync.remoteMediaMetadata.collectAsStateWithLifecycle()
  val mediaMetadata =
    if (isLanRemote) (lanRemoteMediaMetadata ?: localMediaMetadata) else localMediaMetadata
  val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()
  val canSkipPrevious by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()

  val castHandler =
    remember(playerConnection) {
      try {
        playerConnection.service.castConnectionHandler
      } catch (e: Exception) {
        null
      }
    }
  val isCasting by castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
  val castDeviceName by
    castHandler?.castDeviceName?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) }

  val context = LocalContext.current
  val isBluetoothConnected = isBluetoothHeadphoneConnected(context)
  var showAudioDeviceBottomSheet by remember { mutableStateOf(false) }

  val swipeSensitivity by rememberPreference(SwipeSensitivityKey, 0.73f)
  val swipeThumbnailPref by rememberPreference(SwipeThumbnailKey, true)

  val listenTogetherManager = LocalListenTogetherManager.current
  val isListenTogetherGuest = listenTogetherManager?.let { it.isGuestPlaybackRestricted } ?: false
  val swipeThumbnail = swipeThumbnailPref && !isListenTogetherGuest

  val layoutDirection = LocalLayoutDirection.current
  val coroutineScope = rememberCoroutineScope()

  val configuration = LocalConfiguration.current
  val isTabletLandscape =
    remember(configuration.screenWidthDp, configuration.orientation) {
      configuration.screenWidthDp >= 600 &&
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

  val offsetXAnimatable = remember { Animatable(0f) }
  var dragStartTime by remember { mutableLongStateOf(0L) }
  var totalDragDistance by remember { mutableFloatStateOf(0f) }
  val lastResumeMsState = rememberLastResumeTimeMs()

  val animationSpec = remember {
    spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)
  }

  val autoSwipeThreshold =
    remember(swipeSensitivity) {
      (600 / (1f + kotlin.math.exp(-(-11.44748 * swipeSensitivity + 9.04945)))).roundToInt()
    }

  val (gradientColors, onGradientColorsChange) =
    remember { mutableStateOf<List<Color>>(emptyList()) }

  MiniPlayerColorExtractor(
    mediaMetadata = mediaMetadata,
    miniPlayerBackground = miniPlayerBackground,
    onGradientColorsChange = onGradientColorsChange,
  )

  val isDynamicBackground = !isNothing && miniPlayerBackground != PlayerBackgroundStyle.DEFAULT
  val backgroundColor =
    when {
      isNothing -> if (tokens.isDark) tokens.canvas else tokens.surface1
      useGlass -> Color.Transparent
      pureBlack && useDarkTheme -> Color.Black
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

  val primaryColor =
    when {
      isNothing -> tokens.textPrimary
      useGlass && glassConfig.textColor != androidx.compose.ui.graphics.Color.Unspecified ->
        glassConfig.textColor
      isDynamicBackground && !useGlass -> androidx.compose.ui.graphics.Color.White
      else -> androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    }
  val onPrimaryColor =
    when {
      isNothing -> tokens.canvas
      useGlass && glassConfig.textColor != androidx.compose.ui.graphics.Color.Unspecified ->
        glassConfig.textColor
      isDynamicBackground && !useGlass -> androidx.compose.ui.graphics.Color.Black
      else -> androidx.compose.material3.MaterialTheme.colorScheme.surface
    }
  val outlineColor =
    when {
      isNothing -> tokens.border
      useGlass && glassConfig.textColor != androidx.compose.ui.graphics.Color.Unspecified ->
        glassConfig.textColor.copy(alpha = 0.5f)
      isDynamicBackground && !useGlass ->
        androidx.compose.ui.graphics.Color.White.copy(alpha = 0.5f)
      else -> androidx.compose.material3.MaterialTheme.colorScheme.outline
    }
  val onSurfaceColor =
    when {
      isNothing -> tokens.textPrimary
      useGlass && glassConfig.textColor != androidx.compose.ui.graphics.Color.Unspecified ->
        glassConfig.textColor
      isDynamicBackground && !useGlass -> androidx.compose.ui.graphics.Color.White
      else -> androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    }
  val errorColor = if (isNothing) NothingRed else MaterialTheme.colorScheme.error

  val animatedStartPadding by
    animateDpAsState(
      targetValue =
        if (isInlineWithNav) {
          echo.music.iad1tya.constants.FloatingToolbarHorizontalPadding + MiniPlayerHeight + 8.dp
        } else {
          12.dp
        },
      animationSpec =
        androidx.compose.animation.core.spring(
          stiffness = 500f,
          dampingRatio = 0.9f,
        ),
      label = "miniPlayerInlineStartPadding",
    )

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
        .padding(start = animatedStartPadding.coerceAtLeast(0.dp), end = 12.dp)
        .wrapContentWidth(Alignment.CenterHorizontally)
        .widthIn(max = if (isTabletLandscape) 480.dp else if (isNothing) 420.dp else 340.dp)
        .height(MiniPlayerHeight)
        .horizontalTrackSwipe(
          surface = SwipeGesturePolicy.Surface.DOCK,
          enabled = swipeThumbnail,
          sensitivity = swipeSensitivity,
          canNextProvider = { isLanRemote || playerConnection.player.nextMediaItemIndex != -1 },
          canPreviousProvider = { isLanRemote || playerConnection.player.previousMediaItemIndex != -1 },
          isDock = true,
          lastResumeMs = lastResumeMsState.longValue,
          onVisualOffsetChange = { physicalPx ->
            coroutineScope.launch { offsetXAnimatable.snapTo(physicalPx) }
          },
          onSkipDecision = { decision, _ ->
            if (decision == SwipeGesturePolicy.Decision.PREVIOUS) {
              playerConnection.skipToPreviousItem()
            } else if (decision == SwipeGesturePolicy.Decision.NEXT) {
              playerConnection.seekToNext()
            }
            coroutineScope.launch { offsetXAnimatable.animateTo(0f, animationSpec) }
          },
          onCancelOrReset = {
            coroutineScope.launch { offsetXAnimatable.animateTo(0f, animationSpec) }
          },
        ),
  ) {
    Box(
      modifier =
        Modifier.then(
            if (isTabletLandscape) Modifier.width(480.dp).align(Alignment.Center)
            else Modifier.fillMaxWidth(),
          )
          .height(MiniPlayerHeight)
          .graphicsLayer { translationX = offsetXAnimatable.value }
          .let { m ->
            val shape = RoundedCornerShape(percent = 50)
            if (useGlass) {
                m.clip(shape).liquidGlass(config = glassConfig, shape = shape)
              } else {
                m.clip(shape).background(bgTint)
              }
              .border(
                1.dp,
                if (isNothing) tokens.border else outlineColor.copy(alpha = 0.3f),
                shape,
              )
          },
    ) {
      if (!isNothing) {
        MiniPlayerBackgroundLayer(
          style = miniPlayerBackground,
          mediaMetadata = mediaMetadata,
          gradientColors = gradientColors,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxSize()
            .padding(
              start = if (isNothing) 6.dp else 8.dp,
              end = if (isNothing) 10.dp else 8.dp,
              top = if (isNothing) 6.dp else 8.dp,
              bottom = if (isNothing) 6.dp else 8.dp,
            ),
      ) {
        NewMiniPlayerThumbnail(
          progressProvider = { progressState.progress },
          mediaMetadata = mediaMetadata,
          primaryColor = primaryColor,
          outlineColor = outlineColor,
        )

        Spacer(modifier = Modifier.width(if (isNothing) 14.dp else 16.dp))

        NewMiniPlayerSongInfo(
          mediaMetadata = mediaMetadata,
          onSurfaceColor = onSurfaceColor,
          errorColor = errorColor,
          modifier = Modifier.weight(1f),
        )

        Spacer(modifier = Modifier.width(if (isNothing) 8.dp else 4.dp))

        if (isCasting) {
          Icon(
            painter = painterResource(R.drawable.cast_connected),
            contentDescription = "Casting to ${castDeviceName ?: "device"}",
            tint = primaryColor,
            modifier = Modifier.size(20.dp),
          )
          castDeviceName?.let { device ->
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = device,
              style = MaterialTheme.typography.labelSmall,
              color = primaryColor,
              maxLines = 1,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
        }

        MiniPlayerControls(
          playerConnection = playerConnection,
          playbackState = playbackState,
          isCasting = isCasting,
          castHandler = castHandler,
          listenTogetherManager = listenTogetherManager,
          canSkipPrevious = canSkipPrevious,
          canSkipNext = canSkipNext,
          onSurfaceColor = onSurfaceColor,
          primaryColor = primaryColor,
          onPrimaryColor = onPrimaryColor,
        )
      }
    }
  }

  if (showAudioDeviceBottomSheet) {
    AudioDeviceBottomSheet(onDismiss = { showAudioDeviceBottomSheet = false })
  }
}

@Composable
private fun NewMiniPlayerThumbnail(
  progressProvider: () -> Float,
  mediaMetadata: MediaMetadata?,
  primaryColor: Color,
  outlineColor: Color,
) {
  if (MaterialTheme.isNothingTheme) {
    NothingCircularProgressArtwork(
      progress = progressProvider(),
      thumbnailUrl = mediaMetadata?.thumbnailUrl,
      outerSize = 52.dp,
      artworkSize = 38.dp,
    )
    return
  }

  val trackColor = outlineColor.copy(alpha = 0.2f)
  val strokeWidth = 3.dp

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(48.dp).drawWithContent {
        drawContent()

        val progress = progressProvider()
        val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
        val startAngle = -90f
        val sweepAngle = 360f * progress
        val diameter = size.minDimension
        val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)

        drawArc(
          color = trackColor,
          startAngle = 0f,
          sweepAngle = 360f,
          useCenter = false,
          topLeft = topLeft,
          size = Size(diameter, diameter),
          style = stroke,
        )

        drawArc(
          color = primaryColor,
          startAngle = startAngle,
          sweepAngle = sweepAngle,
          useCenter = false,
          topLeft = topLeft,
          size = Size(diameter, diameter),
          style = stroke,
        )
      },
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(40.dp)
          .clip(CircleShape)
          .border(1.dp, outlineColor.copy(alpha = 0.3f), CircleShape),
    ) {
      mediaMetadata?.let { metadata ->
        val artContext = LocalContext.current
        val artModel =
          remember(metadata.thumbnailUrl) {
            echo.music.iad1tya.utils.ArtworkCacheKey.request(
              context = artContext,
              rawUrl = metadata.thumbnailUrl,
              sizePx = 128,
              tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
            )
          }
        AsyncImage(
          model = artModel,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().clip(CircleShape),
        )
      }
    }
  }
}

@Composable
private fun NewMiniPlayerSongInfo(
  mediaMetadata: MediaMetadata?,
  onSurfaceColor: Color,
  errorColor: Color,
  modifier: Modifier = Modifier,
) {
  val error by
    LocalPlayerConnection.current?.error?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) }

  Column(modifier = modifier, verticalArrangement = Arrangement.Center) {
    val isNothing = MaterialTheme.isNothingTheme
    mediaMetadata?.let { metadata ->
      Text(
        text = metadata.title,
        color = onSurfaceColor,
        style =
          if (isNothing) {
            NothingTextStyles.trackTitle.copy(
              fontSize = 15.5.sp,
              lineHeight = 19.sp,
              fontWeight = FontWeight.Medium,
            )
          } else {
            androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)
          },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
          Modifier.basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
      )
      if (isNothing && (metadata.explicit || metadata.artists.any { it.name.isNotBlank() })) {
        Spacer(modifier = Modifier.height(3.dp))
      }
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (metadata.explicit) MIcon.Explicit()
        if (metadata.artists.any { it.name.isNotBlank() }) {
          Text(
            text = metadata.artists.joinToString { it.name },
            color =
              if (isNothing) MaterialTheme.nothing.textSecondary
              else onSurfaceColor.copy(alpha = 0.7f),
            style =
              if (isNothing) NothingTextStyles.meta.copy(fontSize = 12.5.sp, lineHeight = 16.sp)
              else androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
              Modifier.basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
          )
        }
      }

      AnimatedVisibility(visible = error != null, enter = fadeIn(), exit = fadeOut()) {
        Text(
          text = stringResource(R.string.error_playing),
          color = errorColor,
          fontSize = 10.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun LegacyMiniPlayer(progressState: ProgressState, modifier: Modifier = Modifier) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val pureBlackMini by rememberPreference(PureBlackMiniPlayerKey, defaultValue = false)
  val isSystemInDarkTheme = isSystemInDarkTheme()
  val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
  val useDarkTheme =
    remember(darkTheme, isSystemInDarkTheme) {
      if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
    }

  val miniPlayerBackground by
    rememberEnumPreference(
      MiniPlayerBackgroundStyleKey,
      defaultValue = PlayerBackgroundStyle.DEFAULT,
    )

  val pureBlackGlobalPref by
    rememberPreference(echo.music.iad1tya.constants.PureBlackKey, defaultValue = true)
  val globalPureBlack = pureBlackGlobalPref && useDarkTheme
  val isFollowTheme = miniPlayerBackground == PlayerBackgroundStyle.DEFAULT
  val pureBlack = if (isFollowTheme) pureBlackMini && useDarkTheme else pureBlackMini && useDarkTheme
  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val glassConfig = LocalGlassEffectConfig.current
  val useGlass =
    !isNothing &&
      (miniPlayerBackground == PlayerBackgroundStyle.LIQUID_GLASS ||
        glassConfig.isEnabledFor(GlassComponent.MINI_PLAYER)) &&
      isGlassSupported()
  val bgTint =
    when {
      isNothing -> if (tokens.isDark) tokens.canvas else tokens.surface1
      useGlass -> Color.Transparent
      pureBlack -> Color.Black
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

  val playbackState by playerConnection.playbackState.collectAsStateWithLifecycle()
  val localMediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val isLanRemote by playerConnection.lanSync.isRemoteControlling.collectAsStateWithLifecycle()
  val lanRemoteMediaMetadata by playerConnection.lanSync.remoteMediaMetadata.collectAsStateWithLifecycle()
  val mediaMetadata =
    if (isLanRemote) (lanRemoteMediaMetadata ?: localMediaMetadata) else localMediaMetadata
  val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()
  val canSkipPrevious by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()

  val castHandler =
    remember(playerConnection) {
      try {
        playerConnection.service.castConnectionHandler
      } catch (e: Exception) {
        null
      }
    }
  val isCasting by castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

  val swipeSensitivity by rememberPreference(SwipeSensitivityKey, 0.73f)
  val swipeThumbnailPref by rememberPreference(SwipeThumbnailKey, true)

  val listenTogetherManager = LocalListenTogetherManager.current
  val isListenTogetherGuest = listenTogetherManager?.let { it.isGuestPlaybackRestricted } ?: false
  val swipeThumbnail = swipeThumbnailPref && !isListenTogetherGuest

  val layoutDirection = LocalLayoutDirection.current
  val coroutineScope = rememberCoroutineScope()

  val configuration = LocalConfiguration.current
  val isTabletLandscape =
    remember(configuration.screenWidthDp, configuration.orientation) {
      configuration.screenWidthDp >= 600 &&
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

  val offsetXAnimatable = remember { Animatable(0f) }
  var dragStartTime by remember { mutableLongStateOf(0L) }
  var totalDragDistance by remember { mutableFloatStateOf(0f) }
  val lastResumeMsState = rememberLastResumeTimeMs()

  val animationSpec = remember {
    spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)
  }

  val autoSwipeThreshold =
    remember(swipeSensitivity) {
      (600 / (1f + kotlin.math.exp(-(-11.44748 * swipeSensitivity + 9.04945)))).roundToInt()
    }

  val primaryColor = MaterialTheme.colorScheme.onSurface
  val trackColor = MaterialTheme.colorScheme.surfaceVariant

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .wrapContentWidth(Alignment.CenterHorizontally)
        .widthIn(max = if (isTabletLandscape) 480.dp else if (isNothing) 420.dp else 340.dp)
        .height(MiniPlayerHeight)
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
        .clip(
          RoundedCornerShape(
            topStart = if (isNothing) 20.dp else 16.dp,
            topEnd = if (isNothing) 20.dp else 16.dp,
          ),
        )
        .background(
          when {
            isNothing -> tokens.surface1
            pureBlack && useDarkTheme -> Color.Black
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
          },
        )
        .then(
          if (isNothing) {
            Modifier.border(
              1.dp,
              tokens.border,
              RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            )
          } else {
            Modifier
          },
        )
        .horizontalTrackSwipe(
          surface = SwipeGesturePolicy.Surface.DOCK,
          enabled = swipeThumbnail,
          sensitivity = swipeSensitivity,
          canNextProvider = { isLanRemote || playerConnection.player.nextMediaItemIndex != -1 },
          canPreviousProvider = { isLanRemote || playerConnection.player.previousMediaItemIndex != -1 },
          isDock = true,
          lastResumeMs = lastResumeMsState.longValue,
          onVisualOffsetChange = { physicalPx ->
            coroutineScope.launch { offsetXAnimatable.snapTo(physicalPx) }
          },
          onSkipDecision = { decision, _ ->
            if (decision == SwipeGesturePolicy.Decision.PREVIOUS) {
              playerConnection.skipToPreviousItem()
            } else if (decision == SwipeGesturePolicy.Decision.NEXT) {
              playerConnection.seekToNext()
            }
            coroutineScope.launch { offsetXAnimatable.animateTo(0f, animationSpec) }
          },
          onCancelOrReset = {
            coroutineScope.launch { offsetXAnimatable.animateTo(0f, animationSpec) }
          },
        ),
  ) {
    if (isNothing) {
      NothingMiniProgressLine(
        progress = progressState.progress,
        modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
      )
    } else {
      Box(
        modifier =
          Modifier.fillMaxWidth().height(2.dp).align(Alignment.BottomCenter).drawWithContent {
            val progress = progressState.progress
            drawRect(trackColor)
            drawRect(primaryColor, size = Size(size.width * progress, size.height))
          },
      )
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer { translationX = offsetXAnimatable.value }
          .padding(end = 12.dp),
    ) {
      Box(Modifier.weight(1f)) {
        mediaMetadata?.let {
          LegacyMiniMediaInfo(
            mediaMetadata = it,
            pureBlack = pureBlack,
            modifier = Modifier.padding(horizontal = 6.dp),
          )
        }
      }

      LegacyPlayPauseButton(
        playbackState = playbackState,
        isCasting = isCasting,
        castHandler = castHandler,
        playerConnection = playerConnection,
        listenTogetherManager = listenTogetherManager,
      )

      IconButton(
        enabled = canSkipNext && !isListenTogetherGuest,
        onClick = if (isListenTogetherGuest) ({}) else ({ playerConnection.seekToNext() }),
      ) {
        Icon(painter = painterResource(R.drawable.skip_next), contentDescription = null)
      }
    }

    if (offsetXAnimatable.value.absoluteValue > 50f) {
      Box(
        modifier =
          Modifier.align(
              if (offsetXAnimatable.value > 0) Alignment.CenterStart else Alignment.CenterEnd,
            )
            .padding(horizontal = 16.dp),
      ) {
        Icon(
          painter =
            painterResource(
              if (offsetXAnimatable.value > 0) R.drawable.skip_previous else R.drawable.skip_next,
            ),
          contentDescription = null,
          tint =
            primaryColor.copy(
              alpha = (offsetXAnimatable.value.absoluteValue / autoSwipeThreshold).coerceIn(0f, 1f),
            ),
          modifier = Modifier.size(24.dp),
        )
      }
    }
  }
}

@Composable
private fun LegacyPlayPauseButton(
  playbackState: Int,
  isCasting: Boolean,
  castHandler: CastConnectionHandler?,
  playerConnection: PlayerConnection,
  listenTogetherManager: ListenTogetherManager?,
  tint: Color = androidx.compose.material3.LocalContentColor.current,
) {
  val isPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()
  val isLanRemote by playerConnection.lanSync.isRemoteControlling.collectAsStateWithLifecycle()
  val lanRemotePlaying by playerConnection.lanSync.remotePlaying.collectAsStateWithLifecycle()
  val castIsPlaying by
    castHandler?.castIsPlaying?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
  val effectiveIsPlaying =
    when {
      isCasting -> castIsPlaying
      isLanRemote -> lanRemotePlaying
      else -> isPlaying
    }
  val isListenTogetherGuest = listenTogetherManager?.let { it.isGuestPlaybackRestricted } ?: false
  val isMuted by playerConnection.isMuted.collectAsStateWithLifecycle()

  IconButton(
    onClick = {
      if (isListenTogetherGuest) {
        playerConnection.toggleMute()
        return@IconButton
      }
      if (isCasting) {
        if (castIsPlaying) castHandler?.pause() else castHandler?.play()
      } else if (playbackState == Player.STATE_ENDED) {
        playerConnection.player.seekTo(0, 0)
        playerConnection.player.playWhenReady = true
      } else {
        playerConnection.togglePlayPause()
      }
    },
  ) {
    Icon(
      painter =
        painterResource(
          when {
            isListenTogetherGuest -> if (isMuted) R.drawable.volume_off else R.drawable.volume_up
            playbackState == Player.STATE_ENDED -> R.drawable.replay
            effectiveIsPlaying -> R.drawable.pause
            else -> R.drawable.play
          },
        ),
      contentDescription = null,
      tint = tint,
    )
  }
}

@Composable
private fun LegacyMiniMediaInfo(
  mediaMetadata: MediaMetadata,
  pureBlack: Boolean,
  modifier: Modifier = Modifier,
) {
  val error by
    LocalPlayerConnection.current?.error?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) }
  val cropAlbumArt by rememberPreference(CropAlbumArtKey, false)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier,
  ) {
    Box(
      modifier = Modifier.padding(6.dp).size(48.dp).clip(RoundedCornerShape(ThumbnailCornerRadius)),
    ) {
      Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))

      val artContext = LocalContext.current
      val artModel =
        remember(mediaMetadata.thumbnailUrl) {
          echo.music.iad1tya.utils.ArtworkCacheKey.request(
            context = artContext,
            rawUrl = mediaMetadata.thumbnailUrl,
            sizePx = 128,
            tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
          )
        }
      AsyncImage(
        model = artModel,
        contentDescription = null,
        contentScale = if (cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(ThumbnailCornerRadius)),
      )

      androidx.compose.animation.AnimatedVisibility(
        visible = error != null,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        Box(
          Modifier.fillMaxSize()
            .background(
              color = if (pureBlack) Color.Black else Color.Black.copy(alpha = 0.6f),
              shape = RoundedCornerShape(ThumbnailCornerRadius),
            ),
        ) {
          Icon(
            painter = painterResource(R.drawable.info),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.align(Alignment.Center),
          )
        }
      }
    }

    Column(
      modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
    ) {
      Text(
        text = mediaMetadata.title,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.basicMarquee(),
      )

      if (mediaMetadata.artists.any { it.name.isNotBlank() }) {
        Text(
          text = mediaMetadata.artists.joinToString { it.name },
          color = MaterialTheme.colorScheme.secondary,
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun FavoriteButton(
  songId: String,
  onSurfaceColor: Color,
  errorColor: Color,
  outlineColor: Color,
) {
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val librarySong by database.song(songId).collectAsStateWithLifecycle(initialValue = null)
  val isLiked = librarySong?.song?.liked == true

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(48.dp)
        .clip(CircleShape)
        .clickable { playerConnection.service.toggleLike() },
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(40.dp)
          .clip(CircleShape)
          .border(
            width = 1.dp,
            color = if (isLiked) errorColor.copy(alpha = 0.5f) else outlineColor.copy(alpha = 0.3f),
            shape = CircleShape,
          )
          .background(
            color = if (isLiked) errorColor.copy(alpha = 0.1f) else Color.Transparent,
            shape = CircleShape,
          ),
    ) {
      HeartBurstIcon(
        isLiked = isLiked,
        iconSize = 20.dp,
        unlikedColor = onSurfaceColor.copy(alpha = 0.7f),
      )
    }
  }
}

@Composable
private fun MiniPlayerColorExtractor(
  mediaMetadata: MediaMetadata?,
  miniPlayerBackground: PlayerBackgroundStyle,
  onGradientColorsChange: (List<Color>) -> Unit,
) {
  val context = LocalContext.current
  val fallbackColor = MaterialTheme.colorScheme.surfaceContainer.toArgb()

  LaunchedEffect(mediaMetadata?.id, miniPlayerBackground) {
    if (
      miniPlayerBackground == PlayerBackgroundStyle.GRADIENT ||
        miniPlayerBackground == PlayerBackgroundStyle.GLOW_ANIMATED
    ) {
      val currentMetadata = mediaMetadata
      if (currentMetadata?.thumbnailUrl != null) {
        withContext(Dispatchers.IO) {
          val entry =
            echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getOrExtract(
              context = context,
              url = currentMetadata.thumbnailUrl,
              fallbackColor = Color(fallbackColor),
            )
          if (entry != null) {
            val palette = entry.palette
            val extractedColors =
                if (miniPlayerBackground == PlayerBackgroundStyle.GLOW_ANIMATED) {
                  listOfNotNull(
                      palette.getVibrantColor(fallbackColor).let { Color(it) },
                      palette.getLightVibrantColor(fallbackColor).let { Color(it) },
                      palette.getDarkVibrantColor(fallbackColor).let { Color(it) },
                      palette.getMutedColor(fallbackColor).let { Color(it) },
                      palette.getLightMutedColor(fallbackColor).let { Color(it) },
                      palette.getDarkMutedColor(fallbackColor).let { Color(it) },
                    )
                    .distinct()
                    .map {
                      PlayerColorExtractor.clampForWhiteTextContrast(it, maxLuminance = 0.20f)
                    }
                } else {
                  PlayerColorExtractor.extractGradientColors(
                    palette = palette,
                    fallbackColor = fallbackColor,
                    baseCanvas = Color(fallbackColor),
                  )
                }
              withContext(Dispatchers.Main) { onGradientColorsChange(extractedColors) }
          }
        }
      }
    } else {
      onGradientColorsChange(emptyList())
    }
  }
}

@Composable
private fun MiniPlayerBackgroundLayer(
  style: PlayerBackgroundStyle,
  mediaMetadata: MediaMetadata?,
  gradientColors: List<Color>,
) {
  val context = LocalContext.current

  when (style) {
    PlayerBackgroundStyle.BLUR -> {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val blurBgModel =
          remember(mediaMetadata?.thumbnailUrl) {
            echo.music.iad1tya.utils.ArtworkCacheKey.request(
              context = context,
              rawUrl = mediaMetadata?.thumbnailUrl,
              sizePx = 24,
              tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.BLUR,
            )
          }
        AsyncImage(
          model = blurBgModel,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.56f)))
      } else {
        // API < 31 fallback: keep subtle dark elevated tint instead of blank transparent panel.
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                if (gradientColors.isNotEmpty()) {
                  Brush.verticalGradient(gradientColors)
                } else {
                  Brush.verticalGradient(
                    listOf(
                      echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated,
                      echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet,
                    ),
                  )
                },
              ),
        )
      }
    }
    PlayerBackgroundStyle.GRADIENT -> {
      if (gradientColors.isNotEmpty()) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Brush.verticalGradient(gradientColors))
              .background(Color.Black.copy(alpha = 0.2f)),
        )
      }
    }
    PlayerBackgroundStyle.GLOW_ANIMATED -> {
      if (gradientColors.isNotEmpty()) {
        val c1 = gradientColors.getOrElse(0) { echo.music.iad1tya.ui.theme.CadenceTokens.surfaceCard }
        val c2 = gradientColors.getOrElse(1) { c1 }
        val baseCanvas = echo.music.iad1tya.ui.theme.CadenceTokens.canvas
        val glowBrush =
          remember(c1, c2, baseCanvas) {
            Brush.linearGradient(
              colors = listOf(c1.copy(alpha = 0.65f), baseCanvas, c2.copy(alpha = 0.55f)),
            )
          }
        Box(modifier = Modifier.fillMaxSize().background(glowBrush))
      }
    }
    PlayerBackgroundStyle.LIVE_MESH -> {
      Box(
        modifier =
          Modifier.fillMaxSize().graphicsLayer {
            scaleX = 1.5f
            scaleY = 1.5f
          },
      ) {
        val matrix = remember { ColorMatrix().apply { setToSaturation(1.6f) } }
        val colorFilter = remember(matrix) { ColorFilter.colorMatrix(matrix) }
        val meshModel =
          remember(mediaMetadata?.thumbnailUrl) {
            mediaMetadata?.thumbnailUrl?.let {
              ImageRequest.Builder(context).data(it).size(32, 32).build()
            }
          }
        if (meshModel != null) {
          AsyncImage(
            model = meshModel,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            modifier = Modifier.fillMaxSize(),
          )
        }
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.56f)))
      }
    }
    PlayerBackgroundStyle.LIQUID_GLASS -> {
      if (gradientColors.isNotEmpty()) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Brush.verticalGradient(gradientColors))
              .background(Color.Black.copy(alpha = 0.2f)),
        )
      }
    }
    else -> {}
  }
}

@Composable
private fun MiniPlayerControls(
  playerConnection: PlayerConnection,
  playbackState: Int,
  isCasting: Boolean,
  castHandler: CastConnectionHandler?,
  listenTogetherManager: ListenTogetherManager?,
  canSkipPrevious: Boolean,
  canSkipNext: Boolean,
  onSurfaceColor: Color,
  primaryColor: Color,
  onPrimaryColor: Color,
) {
  val isListenTogetherGuest = listenTogetherManager?.let { it.isGuestPlaybackRestricted } ?: false
  val isPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()
  val isLanRemote by playerConnection.lanSync.isRemoteControlling.collectAsStateWithLifecycle()
  val lanRemotePlaying by playerConnection.lanSync.remotePlaying.collectAsStateWithLifecycle()
  val castIsPlaying by
    castHandler?.castIsPlaying?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
  val effectiveIsPlaying =
    when {
      isCasting -> castIsPlaying
      isLanRemote -> lanRemotePlaying
      else -> isPlaying
    }
  val isMuted by playerConnection.isMuted.collectAsStateWithLifecycle()
  val wavyPlayPause by
    echo.music.iad1tya.utils.rememberPreference(
      echo.music.iad1tya.constants.WavyPlayPauseKey,
      defaultValue = true,
    )
  Row(verticalAlignment = Alignment.CenterVertically) {
    IconButton(
      enabled = canSkipPrevious && !isListenTogetherGuest,
      onClick =
        if (isListenTogetherGuest) ({})
        else ({ playerConnection.skipToPreviousItem() }),
      modifier = Modifier.size(48.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.skip_previous),
        contentDescription = stringResource(R.string.previous),
        tint = onSurfaceColor,
        modifier = Modifier.size(22.dp),
      )
    }

    Spacer(modifier = Modifier.width(if (MaterialTheme.isNothingTheme) 4.dp else 8.dp))

    val isNothing = MaterialTheme.isNothingTheme
    val reducedMotion = echo.music.iad1tya.ui.theme.LocalReducedMotion.current
    val cookieIndent by
      androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (effectiveIsPlaying) 0.08f else 0f,
        animationSpec =
          androidx.compose.animation.core.tween(
            durationMillis = if (reducedMotion) 0 else 300,
            easing = androidx.compose.animation.core.LinearEasing,
          ),
        label = "cookieIndent",
      )

    val motionBudget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
    val rotationState =
      if (
        !isNothing &&
          wavyPlayPause &&
          effectiveIsPlaying &&
          !motionBudget.isPlayerSheetOpen &&
          motionBudget.isLifecycleStarted &&
          !motionBudget.isReducedMotion &&
          motionBudget.allowAnimatedGlow
      ) {
        val infiniteTransition =
          androidx.compose.animation.core.rememberInfiniteTransition(label = "rotation")
        infiniteTransition.animateFloat(
          initialValue = 0f,
          targetValue = 360f,
          animationSpec =
            androidx.compose.animation.core.infiniteRepeatable(
              animation =
                androidx.compose.animation.core.tween(
                  8000,
                  easing = androidx.compose.animation.core.LinearEasing,
                ),
              repeatMode = androidx.compose.animation.core.RepeatMode.Restart,
            ),
          label = "rotation",
        )
      } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
      }
    val cookieShape =
      androidx.compose.runtime.remember(isNothing, wavyPlayPause, cookieIndent) {
        if (!isNothing && wavyPlayPause)
          PolygonCookieShape(sides = 9, indent = cookieIndent)
        else androidx.compose.foundation.shape.CircleShape
      }

    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(48.dp).clip(CircleShape).clickable {
          if (isListenTogetherGuest) {
            playerConnection.toggleMute()
            return@clickable
          }
          if (isCasting) {
            if (castIsPlaying) castHandler?.pause() else castHandler?.play()
          } else if (playbackState == Player.STATE_ENDED) {
            playerConnection.player.seekTo(0, 0)
            playerConnection.player.playWhenReady = true
          } else {
            playerConnection.togglePlayPause()
          }
        },
    ) {
      Box(
        modifier =
          Modifier.matchParentSize()
            .graphicsLayer {
              rotationZ = rotationState.value
              clip = true
              shape = cookieShape
            }
            .background(primaryColor),
      )

      Icon(
        painter =
          painterResource(
            when {
              isListenTogetherGuest -> if (isMuted) R.drawable.volume_off else R.drawable.volume_up
              playbackState == Player.STATE_ENDED -> R.drawable.replay
              effectiveIsPlaying -> R.drawable.pause
              else -> R.drawable.play
            },
          ),
        contentDescription =
          when {
            isListenTogetherGuest -> if (isMuted) stringResource(R.string.unmute) else stringResource(R.string.mute)
            effectiveIsPlaying -> stringResource(R.string.pause)
            else -> stringResource(R.string.play)
          },
        tint = onPrimaryColor,
        modifier = Modifier.size(24.dp),
      )
    }

    Spacer(modifier = Modifier.width(if (isNothing) 4.dp else 8.dp))

    IconButton(
      enabled = canSkipNext && !isListenTogetherGuest,
      onClick = if (isListenTogetherGuest) ({}) else ({ playerConnection.seekToNext() }),
      modifier = Modifier.size(48.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.skip_next),
        contentDescription = stringResource(R.string.next),
        tint = onSurfaceColor,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}


