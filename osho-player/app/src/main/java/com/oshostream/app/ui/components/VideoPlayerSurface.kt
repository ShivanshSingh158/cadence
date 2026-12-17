package com.oshostream.app.ui.components

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.oshostream.app.R
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.SyncedTranscript
import com.oshostream.app.data.remote.VideoTrackOption
import com.oshostream.app.player.OshoPlaybackService
import com.oshostream.app.player.PlaybackTickState
import com.oshostream.app.player.PlayerUiState
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoMotion
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

/**
 * Hardware-accelerated TextureView Media3 video surface bound to the in-process [ExoPlayer] instance.
 * TextureView ensures seamless Compose rounded corners, sheet swipe animations, and orientation rotation.
 */
@OptIn(UnstableApi::class)
@Composable
fun OshoVideoTextureBox(
    zoomFill: Boolean,
    isPlaying: Boolean,
    isVideoActive: Boolean,
    episodeKey: String? = null,
    useSurfaceView: Boolean = false,
    modifier: Modifier = Modifier,
    onFirstFrameRendered: () -> Unit = {}
) {
    val activePlayer by OshoPlaybackService.activePlayerFlow.collectAsStateWithLifecycle()
    val currentOnFirstFrame by rememberUpdatedState(onFirstFrameRendered)
    val currentEpisodeKey by rememberUpdatedState(episodeKey)
    val boundListener = remember { mutableStateOf<Pair<Player, Player.Listener>?>(null) }

    fun attachFirstFrameListener(player: Player?) {
        boundListener.value?.let { (prevPlayer, prevListener) ->
            prevPlayer.removeListener(prevListener)
        }
        boundListener.value = null
        if (player == null) return
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                val targetKey = currentEpisodeKey
                if (targetKey == null || player.currentMediaItem?.mediaId == targetKey) {
                    currentOnFirstFrame()
                }
            }
        }
        player.addListener(listener)
        boundListener.value = player to listener
    }

    AndroidView(
        modifier = modifier.background(Color.Black),
        factory = { ctx ->
            val layoutId = if (useSurfaceView) R.layout.osho_surface_player_view else R.layout.osho_texture_player_view
            val pv = LayoutInflater.from(ctx).inflate(layoutId, null) as PlayerView
            pv.useController = false
            pv.subtitleView?.visibility = android.view.View.GONE
            pv.setKeepContentOnPlayerReset(true)
            pv.setShutterBackgroundColor(android.graphics.Color.BLACK)
            pv.resizeMode = if (zoomFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            OshoPlaybackService.activePlayerViewRef = WeakReference(pv)
            if (isVideoActive) {
                attachFirstFrameListener(activePlayer)
            }
            pv.player = activePlayer
            pv.tag = pv.videoSurfaceView
            activePlayer?.let { p ->
                val matchesEp = currentEpisodeKey == null || p.currentMediaItem?.mediaId == currentEpisodeKey
                if (isVideoActive && matchesEp && p.videoSize.height > 0 && p.playbackState == Player.STATE_READY) {
                    currentOnFirstFrame()
                }
            }
            pv
        },
        update = { pv ->
            val prevOwner = OshoPlaybackService.activePlayerViewRef?.get()
            OshoPlaybackService.activePlayerViewRef = WeakReference(pv)
            if (pv.player !== activePlayer) {
                if (isVideoActive) {
                    attachFirstFrameListener(activePlayer)
                }
                pv.player = activePlayer
                pv.videoSurfaceView?.let { sv ->
                    pv.tag = sv
                }
            } else if (isVideoActive && activePlayer != null) {
                if (boundListener.value?.first !== activePlayer) {
                    attachFirstFrameListener(activePlayer)
                }
                val surfaceView = pv.videoSurfaceView
                if (surfaceView != null && (prevOwner !== pv || pv.tag !== surfaceView)) {
                    pv.tag = surfaceView
                    when (surfaceView) {
                        is android.view.TextureView -> activePlayer?.setVideoTextureView(surfaceView)
                        is android.view.SurfaceView -> activePlayer?.setVideoSurfaceView(surfaceView)
                    }
                }
            }
            val desiredMode = if (zoomFill) {
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            } else {
                AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
            if (pv.resizeMode != desiredMode) {
                pv.resizeMode = desiredMode
            }
        },
        onRelease = { pv ->
            if (isVideoActive) {
                (pv.videoSurfaceView as? android.view.TextureView)
                    ?.takeIf { it.isAvailable && it.width > 0 && it.height > 0 }
                    ?.let { tv ->
                        runCatching { tv.bitmap }.getOrNull()?.let { bmp ->
                            OshoPlaybackService.lastFrozenVideoFrame = currentEpisodeKey to bmp
                        }
                    }
            }
            boundListener.value?.let { (prevPlayer, prevListener) ->
                prevPlayer.removeListener(prevListener)
            }
            boundListener.value = null
            pv.player = null
            val currentOwner = OshoPlaybackService.activePlayerViewRef?.get()
            if (currentOwner != null && currentOwner !== pv && currentOwner.isAttachedToWindow) {
                val p = OshoPlaybackService.activeExoPlayer
                if (p != null) {
                    when (val sv = currentOwner.videoSurfaceView) {
                        is android.view.TextureView -> {
                            currentOwner.tag = sv
                            p.setVideoTextureView(sv)
                        }
                        is android.view.SurfaceView -> {
                            currentOwner.tag = sv
                            p.setVideoSurfaceView(sv)
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun PortraitVideoCardOverlay(
    state: PlayerUiState,
    onTogglePlay: () -> Unit,
    onSkipBack: () -> Unit,
    onSkipForward: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: androidx.compose.ui.unit.Dp = 0.dp,
    subtitlesEnabled: Boolean = false,
    activeCaptionLine: String? = null,
    subtitleTextSizeSp: Float = 15f,
    hasTranscript: Boolean = true,
    isPipEligible: Boolean = true,
    playbackTicks: StateFlow<PlaybackTickState>? = null,
    onToggleSubtitles: () -> Unit = {},
    onOpenVideoSettings: () -> Unit = onOpenQualitySheet,
    onHoldSpeedActive: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val window = (context as? Activity)?.window
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }

    var controlsVisible by remember { mutableStateOf(true) }
    var quickSeekFeedback by remember { mutableStateOf<String?>(null) }
    var holdSpeedActive by remember { mutableStateOf(false) }
    var zoomFill by remember { mutableStateOf(false) }
    var zoomFeedback by remember { mutableStateOf<String?>(null) }
    var hudIndicator by remember { mutableStateOf<Pair<Boolean, Float>?>(null) }
    var cardWidthPx by remember { mutableIntStateOf(1) }
    var firstFrameRendered by remember(state.currentEpisode?.slug, state.isVideoMode) { mutableStateOf(false) }

    LaunchedEffect(controlsVisible, state.isPlaying) {
        if (controlsVisible && state.isPlaying) {
            delay(2_800L)
            controlsVisible = false
        }
    }
    LaunchedEffect(quickSeekFeedback) {
        if (quickSeekFeedback != null) {
            delay(750L)
            quickSeekFeedback = null
        }
    }
    LaunchedEffect(zoomFeedback) {
        if (zoomFeedback != null) {
            delay(900L)
            zoomFeedback = null
        }
    }
    LaunchedEffect(hudIndicator) {
        if (hudIndicator != null) {
            delay(900L)
            hudIndicator = null
        }
    }

    val shape = if (cornerRadius > 0.dp) RoundedCornerShape(cornerRadius) else androidx.compose.ui.graphics.RectangleShape

    Surface(
        shape = shape,
        color = Color.Black,
        shadowElevation = if (cornerRadius > 0.dp) 10.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(shape)
            .onSizeChanged { cardWidthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onLongPress = {
                        holdSpeedActive = true
                        onHoldSpeedActive(true)
                    },
                    onDoubleTap = { offset ->
                        if (offset.x < cardWidthPx * 0.45f) {
                            onSkipBack()
                            quickSeekFeedback = "-${state.skipBackSec}s"
                        } else if (offset.x > cardWidthPx * 0.55f) {
                            onSkipForward()
                            quickSeekFeedback = "+${state.skipForwardSec}s"
                        } else {
                            onTogglePlay()
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (holdSpeedActive && event.changes.all { !it.pressed }) {
                            holdSpeedActive = false
                            onHoldSpeedActive(false)
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom > 1.08f && !zoomFill) {
                        zoomFill = true
                        zoomFeedback = "Zoom to Fill"
                    } else if (zoom < 0.92f && zoomFill) {
                        zoomFill = false
                        zoomFeedback = "Fit Original"
                    }
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    val isLeftSide = change.position.x < cardWidthPx * 0.5f
                    val deltaFrac = -dragAmount / 420f
                    if (isLeftSide && window != null) {
                        val attrs = window.attributes
                        val cur = if (attrs.screenBrightness < 0f) 0.5f else attrs.screenBrightness
                        val next = (cur + deltaFrac).coerceIn(0.05f, 1.0f)
                        attrs.screenBrightness = next
                        window.attributes = attrs
                        hudIndicator = true to next
                    } else if (!isLeftSide && audioManager != null) {
                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        val curFrac = curVol.toFloat() / maxVol
                        val nextFrac = (curFrac + deltaFrac).coerceIn(0f, 1f)
                        audioManager.setStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            (nextFrac * maxVol).roundToInt().coerceIn(0, maxVol),
                            0
                        )
                        hudIndicator = false to nextFrac
                    }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            OshoVideoTextureBox(
                zoomFill = zoomFill,
                isPlaying = state.isPlaying,
                isVideoActive = state.isVideoMode,
                episodeKey = state.currentEpisode?.slug,
                modifier = Modifier.fillMaxSize(),
                onFirstFrameRendered = { firstFrameRendered = true }
            )

            // Instant frozen-frame (Spotify-style) or poster fallback eliminating black flash on switch/rotation
            val frozenBmp = remember(state.currentEpisode?.slug, firstFrameRendered) {
                if (firstFrameRendered) null
                else OshoPlaybackService.lastFrozenVideoFrame
                    ?.takeIf { it.first == state.currentEpisode?.slug && !it.second.isRecycled }
                    ?.second
            }
            val posterUrl = state.currentEpisode?.imageUrl ?: state.currentEpisode?.channelAvatarUrl
            AnimatedVisibility(
                visible = !firstFrameRendered && (frozenBmp != null || !posterUrl.isNullOrBlank()),
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(220)),
                modifier = Modifier.fillMaxSize()
            ) {
                if (frozenBmp != null) {
                    Image(
                        bitmap = frozenBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = if (zoomFill) ContentScale.Crop else ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (state.isBuffering) {
                CircularProgressIndicator(
                    color = OshoColors.AccentGlow,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier
                        .size(32.dp)
                        .align(Alignment.Center)
                )
            }

            AnimatedVisibility(
                visible = holdSpeedActive,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = CircleShape
                ) {
                    Text(
                        text = "2.0x Fast-forward",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = hudIndicator != null || zoomFeedback != null,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(160)),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
            ) {
                val hudText = zoomFeedback ?: hudIndicator?.let { (isBri, frac) ->
                    "${if (isBri) "Brightness" else "Volume"} ${(frac * 100).roundToInt()}%"
                }.orEmpty()
                if (hudText.isNotBlank() && !holdSpeedActive) {
                    Surface(color = Color.Black.copy(alpha = 0.72f), shape = CircleShape) {
                        Text(
                            text = hudText,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Live Subtitle Overlay in Portrait Video Frame
            val captionBottomPad by animateDpAsState(
                targetValue = if (controlsVisible) 42.dp else 10.dp,
                animationSpec = tween(220, easing = OshoMotion.CrispEase),
                label = "portrait_caption_pad"
            )
            AnimatedVisibility(
                visible = subtitlesEnabled && !activeCaptionLine.isNullOrBlank(),
                enter = fadeIn(tween(140, easing = OshoMotion.CrispEase)),
                exit = fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = captionBottomPad)
            ) {
                val allowMultiLine = LocalDensity.current.fontScale > 1.25f
                Surface(
                    color = Color.Black.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = activeCaptionLine.orEmpty(),
                        color = Color.White,
                        style = TextStyle(
                            fontSize = subtitleTextSizeSp.coerceIn(12f, 15f).sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = (subtitleTextSizeSp.coerceIn(12f, 15f) + 4f).sp,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.92f),
                                offset = Offset(0f, 1.5f),
                                blurRadius = 6f
                            )
                        ),
                        maxLines = if (allowMultiLine) 2 else 1,
                        overflow = if (allowMultiLine) TextOverflow.Ellipsis else TextOverflow.Clip,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Subtle double-tap seek feedback
            AnimatedVisibility(
                visible = quickSeekFeedback != null,
                enter = scaleIn(initialScale = 0.85f, animationSpec = OshoMotion.PressSpring) + fadeIn(tween(150)),
                exit = scaleOut(targetScale = 0.90f, animationSpec = tween(180)) + fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = CircleShape
                ) {
                    Text(
                        text = quickSeekFeedback.orEmpty(),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(tween(220, easing = OshoMotion.CrispEase)),
                exit = fadeOut(tween(280, easing = OshoMotion.ExitEase)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.34f),
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.44f)
                                )
                            )
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    // Top-right Settings only (opens Subtitles + Video Quality)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable {
                                controlsVisible = true
                                onOpenVideoSettings()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Video settings",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Bottom-right PiP + Fullscreen
                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isPipEligible) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable { onEnterPip() },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.42f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureInPictureAlt,
                                        contentDescription = "Picture in picture",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable { onToggleFullscreen() },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.42f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.OpenInFull,
                                    contentDescription = "Fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Always-on 2.5dp flush progress hairline at bottom of video frame
            val portraitTicks = playbackTicks?.collectAsStateWithLifecycle()?.value
            val livePos = (portraitTicks?.positionMs?.takeIf { it > 0L } ?: state.positionMs).coerceAtLeast(0L)
            val liveDur = (portraitTicks?.durationMs?.takeIf { it > 0L } ?: state.durationMs).coerceAtLeast(1L)
            val videoProgress = (livePos.toFloat() / liveDur.toFloat()).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.20f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = videoProgress
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                        }
                        .background(OshoColors.AccentGlow)
                )
            }
        }
    }
}

@Composable
fun FullscreenLandscapeVideoOverlay(
    state: PlayerUiState,
    transcript: SyncedTranscript?,
    isInPipMode: Boolean,
    playbackTicks: StateFlow<PlaybackTickState>,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onSkipBack: () -> Unit,
    onSkipForward: () -> Unit,
    onExitFullscreen: () -> Unit,
    onSwitchToAudio: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onEnterPip: () -> Unit,
    subtitlesEnabled: Boolean = false,
    subtitleTextSizeSp: Float = 15f,
    isPipEligible: Boolean = true,
    onToggleSubtitles: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val window = (context as? Activity)?.window
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }

    var controlsVisible by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var zoomFill by remember { mutableStateOf(false) }
    var showChaptersDrawer by remember { mutableStateOf(false) }
    var doubleTapFeedback by remember { mutableStateOf<String?>(null) }
    var doubleTapAccumSec by remember { mutableIntStateOf(0) }
    var horizontalDragDeltaMs by remember { mutableLongStateOf(0L) }
    var isHorizontalSeeking by remember { mutableStateOf(false) }
    var zoomFeedback by remember { mutableStateOf<String?>(null) }
    var showSubtitleStyleSheet by remember { mutableStateOf(false) }
    var subtitleSizeSp by remember(subtitleTextSizeSp) { mutableFloatStateOf(subtitleTextSizeSp) }
    var subtitleBgAlpha by remember { mutableFloatStateOf(0.66f) }
    var hudIndicator by remember { mutableStateOf<Pair<Boolean, Float>?>(null) } // true=brightness, false=volume
    var screenWidthPx by remember { mutableFloatStateOf(1f) }

    // Immersive system bar hiding when in fullscreen landscape (not PiP)
    DisposableEffect(isInPipMode, view) {
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (!isInPipMode && controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            window?.let { w ->
                val attrs = w.attributes
                if (attrs.screenBrightness >= 0f) {
                    attrs.screenBrightness = -1f // restore system auto brightness
                    w.attributes = attrs
                }
            }
        }
    }

    LaunchedEffect(controlsVisible, state.isPlaying, isScreenLocked, showChaptersDrawer) {
        if (controlsVisible && state.isPlaying && !showChaptersDrawer) {
            delay(3_200L)
            controlsVisible = false
        }
    }
    LaunchedEffect(doubleTapFeedback) {
        if (doubleTapFeedback != null) {
            delay(750L)
            doubleTapFeedback = null
            doubleTapAccumSec = 0
        }
    }
    LaunchedEffect(zoomFeedback) {
        if (zoomFeedback != null) {
            delay(900L)
            zoomFeedback = null
        }
    }
    LaunchedEffect(hudIndicator) {
        if (hudIndicator != null) {
            delay(900L)
            hudIndicator = null
        }
    }

    val ep = state.currentEpisode ?: return
    val ticks by playbackTicks.collectAsStateWithLifecycle()
    val livePos = if (ticks.positionMs > 0L) ticks.positionMs else state.positionMs
    val dur = (if (ticks.durationMs > 0L) ticks.durationMs else state.durationMs).coerceAtLeast(1L)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFrac by remember { mutableFloatStateOf(0f) }
    val activeFrac = if (isScrubbing) scrubFrac else (livePos.toFloat() / dur).coerceIn(0f, 1f)

    val activeCaptionLine = remember(transcript, livePos) {
        val lines = transcript?.lines ?: return@remember null
        resolveSingleLineLiveCaption(lines, livePos, maxChars = 46)
    }

    val qualityBadge = remember(state.selectedVideoMaxHeight, state.activeVideoResolutionHeight) {
        when {
            state.selectedVideoMaxHeight > 0 -> "${state.selectedVideoMaxHeight}p"
            state.activeVideoResolutionHeight > 0 -> "Auto · ${state.activeVideoResolutionHeight}p"
            else -> "Auto"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { screenWidthPx = it.width.toFloat().coerceAtLeast(1f) }
    ) {
        OshoVideoTextureBox(
            zoomFill = zoomFill,
            isPlaying = state.isPlaying,
            isVideoActive = state.isVideoMode,
            episodeKey = state.currentEpisode?.slug,
            useSurfaceView = true,
            modifier = Modifier.fillMaxSize()
        )

        if (isInPipMode) {
            if (subtitlesEnabled && !activeCaptionLine.isNullOrBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = subtitleBgAlpha),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = activeCaptionLine,
                        color = Color.White,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            return@Box
        }

        // Gesture layer: tap, cumulative double-tap seek, pinch zoom, horizontal scrub, brightness & volume
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isScreenLocked) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            if (isScreenLocked) return@detectTapGestures
                            if (offset.x < screenWidthPx * 0.45f) {
                                onSkipBack()
                                doubleTapAccumSec = (if (doubleTapAccumSec < 0) doubleTapAccumSec else 0) - state.skipBackSec
                                doubleTapFeedback = "${doubleTapAccumSec}s"
                            } else if (offset.x > screenWidthPx * 0.55f) {
                                onSkipForward()
                                doubleTapAccumSec = (if (doubleTapAccumSec > 0) doubleTapAccumSec else 0) + state.skipForwardSec
                                doubleTapFeedback = "+${doubleTapAccumSec}s"
                            } else {
                                onTogglePlay()
                            }
                        }
                    )
                }
                .pointerInput(isScreenLocked) {
                    if (isScreenLocked) return@pointerInput
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom > 1.20f && !zoomFill) {
                            zoomFill = true
                            zoomFeedback = "Zoom to Fill"
                        } else if (zoom < 0.82f && zoomFill) {
                            zoomFill = false
                            zoomFeedback = "Fit Original"
                        }
                    }
                }
                .pointerInput(isScreenLocked, livePos, dur) {
                    if (isScreenLocked) return@pointerInput
                    val deadzonePx = 22.dp.toPx()
                    var accumDx = 0f
                    var seekActive = false
                    detectHorizontalDragGestures(
                        onDragStart = {
                            horizontalDragDeltaMs = 0L
                            isHorizontalSeeking = false
                            accumDx = 0f
                            seekActive = false
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            accumDx += dragAmount
                            if (!seekActive) {
                                if (kotlin.math.abs(accumDx) < deadzonePx) return@detectHorizontalDragGestures
                                seekActive = true
                                isHorizontalSeeking = true
                            }
                            change.consume()
                            val msPerPx = (90_000f / screenWidthPx).coerceIn(30f, 180f)
                            horizontalDragDeltaMs = (horizontalDragDeltaMs + (dragAmount * msPerPx).toLong())
                                .coerceIn(-livePos, (dur - livePos).coerceAtLeast(0L))
                        },
                        onDragCancel = {
                            isHorizontalSeeking = false
                            horizontalDragDeltaMs = 0L
                        },
                        onDragEnd = {
                            if (seekActive && horizontalDragDeltaMs != 0L) {
                                onSeek((livePos + horizontalDragDeltaMs).coerceIn(0L, dur))
                            }
                            isHorizontalSeeking = false
                            horizontalDragDeltaMs = 0L
                        }
                    )
                }
                .pointerInput(isScreenLocked) {
                    if (isScreenLocked) return@pointerInput
                    val deadzonePx = 22.dp.toPx()
                    var accumDy = 0f
                    var active = false
                    detectVerticalDragGestures(
                        onDragStart = {
                            accumDy = 0f
                            active = false
                        },
                        onVerticalDrag = { change, dragAmount ->
                            accumDy += dragAmount
                            if (!active) {
                                if (kotlin.math.abs(accumDy) < deadzonePx) return@detectVerticalDragGestures
                                active = true
                            }
                            change.consume()
                            val isLeftSide = change.position.x < screenWidthPx * 0.5f
                            val deltaFrac = -dragAmount / 480f
                            if (isLeftSide && window != null) {
                                val lp = window.attributes
                                val cur = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                                val next = (cur + deltaFrac).coerceIn(0.05f, 1.0f)
                                lp.screenBrightness = next
                                window.attributes = lp
                                hudIndicator = true to next
                            } else if (!isLeftSide && audioManager != null) {
                                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val nextFrac = ((curVol.toFloat() / maxVol) + deltaFrac).coerceIn(0f, 1f)
                                val nextStep = (nextFrac * maxVol).roundToInt().coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextStep, 0)
                                hudIndicator = false to nextFrac
                            }
                        }
                    )
                }
        )

        // Subtle live synced caption pill above controls (only when Captions preference is enabled)
        if (subtitlesEnabled && !activeCaptionLine.isNullOrBlank()) {
            val allowMultiLine = LocalDensity.current.fontScale > 1.25f
            Surface(
                color = Color.Black.copy(alpha = 0.28f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 40.dp, vertical = if (controlsVisible) 86.dp else 20.dp)
            ) {
                Text(
                    text = activeCaptionLine,
                    color = Color.White,
                    style = TextStyle(
                        fontSize = subtitleSizeSp.sp,
                        lineHeight = (subtitleSizeSp * 1.35f).sp,
                        fontWeight = FontWeight.Medium,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.92f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 6f
                        )
                    ),
                    maxLines = if (allowMultiLine) 2 else 1,
                    overflow = if (allowMultiLine) TextOverflow.Ellipsis else TextOverflow.Clip,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        // Live Horizontal Swipe Scrub HUD or Pinch-Zoom HUD
        if (isHorizontalSeeking && horizontalDragDeltaMs != 0L) {
            val targetPos = (livePos + horizontalDragDeltaMs).coerceIn(0L, dur)
            val sign = if (horizontalDragDeltaMs >= 0) "+" else "-"
            val deltaSec = kotlin.math.abs(horizontalDragDeltaMs / 1000L)
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.7.dp, OshoColors.AccentGlow.copy(alpha = 0.4f)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$sign${deltaSec}s",
                        color = OshoColors.AccentGlow,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatDuration(targetPos),
                        color = Color.White,
                        fontSize = 13.sp,
                        style = OshoTypography.tabular
                    )
                }
            }
        }

        // Zoom Feedback
        AnimatedVisibility(
            visible = !isHorizontalSeeking && zoomFeedback != null,
            enter = scaleIn(initialScale = 0.90f, animationSpec = OshoMotion.PressSpring) + fadeIn(tween(160)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.74f),
                shape = CircleShape
            ) {
                Text(
                    text = zoomFeedback.orEmpty(),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Brightness / Volume HUD
        AnimatedVisibility(
            visible = hudIndicator != null,
            enter = scaleIn(initialScale = 0.90f, animationSpec = OshoMotion.PressSpring) + fadeIn(tween(150)),
            exit = scaleOut(targetScale = 0.94f, animationSpec = tween(180)) + fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(16.dp)
        ) {
            val (isBrightness, frac) = hudIndicator ?: (false to 0f)
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isBrightness) Icons.Default.BrightnessHigh else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = OshoColors.AccentGlow,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "${(frac * 100).roundToInt()}%",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Double tap seek feedback badge
        AnimatedVisibility(
            visible = doubleTapFeedback != null,
            enter = scaleIn(initialScale = 0.86f, animationSpec = OshoMotion.PressSpring) + fadeIn(tween(150)),
            exit = scaleOut(targetScale = 0.92f, animationSpec = tween(180)) + fadeOut(tween(180)),
            modifier = Modifier
                .align(if (doubleTapFeedback?.startsWith("-") == true) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 54.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = CircleShape
            ) {
                Text(
                    text = doubleTapFeedback.orEmpty(),
                    color = OshoColors.AccentGlow,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        if (state.isBuffering) {
            CircularProgressIndicator(
                color = OshoColors.AccentGlow,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .size(40.dp)
                    .align(Alignment.Center)
            )
        }

        // Overlay Chrome
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(220, easing = OshoMotion.CrispEase)),
            exit = fadeOut(tween(280, easing = OshoMotion.ExitEase)),
            modifier = Modifier.fillMaxSize()
        ) {
            if (isScreenLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.56f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .clip(CircleShape)
                            .clickable { isScreenLocked = false }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.LockOpen, contentDescription = "Unlock screen", tint = Color.White, modifier = Modifier.size(15.dp))
                            Text("Unlock", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.62f),
                                    Color.Black.copy(alpha = 0.12f),
                                    Color.Black.copy(alpha = 0.68f)
                                )
                            )
                        )
                        .safeDrawingPadding()
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(onClick = onExitFullscreen) {
                                Icon(Icons.Default.FullscreenExit, contentDescription = "Exit fullscreen", tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ep.title,
                                    color = Color.White,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ep.seriesTitle,
                                    color = Color.White.copy(alpha = 0.70f),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Minimalist borderless frosted pill: Audio
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .clickable { onSwitchToAudio() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.Headphones, contentDescription = null, tint = Color.White.copy(alpha = 0.90f), modifier = Modifier.size(13.dp))
                                    Text("Audio", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            // Minimalist borderless frosted pill: Quality
                            val compactQualityLabel = when {
                                state.selectedVideoMaxHeight > 0 -> "${state.selectedVideoMaxHeight}p"
                                state.activeVideoResolutionHeight > 0 -> "${state.activeVideoResolutionHeight}p"
                                else -> "Auto"
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .clickable { onOpenQualitySheet() }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = compactQualityLabel,
                                        color = Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        style = OshoTypography.tabular
                                    )
                                }
                            }
                            if (state.chapters.isNotEmpty()) {
                                Surface(
                                    color = if (showChaptersDrawer) OshoColors.AccentGlow.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.14f),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .height(32.dp)
                                        .clip(CircleShape)
                                        .clickable { showChaptersDrawer = !showChaptersDrawer }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.List,
                                            contentDescription = "Chapters",
                                            tint = if (showChaptersDrawer) OshoColors.AccentGlow else Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            "Chapters",
                                            color = if (showChaptersDrawer) OshoColors.AccentGlow else Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (showSubtitleStyleSheet || subtitlesEnabled) OshoColors.AccentGlow.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f))
                                    .clickable { showSubtitleStyleSheet = !showSubtitleStyleSheet },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Subtitles,
                                    contentDescription = "Caption style",
                                    tint = if (showSubtitleStyleSheet || subtitlesEnabled) OshoColors.AccentGlow else Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isPipEligible) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.10f))
                                        .clickable { onEnterPip() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.PictureInPictureAlt, contentDescription = "Picture-in-picture", tint = Color.White, modifier = Modifier.size(17.dp))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (zoomFill) OshoColors.AccentGlow.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f))
                                    .clickable { zoomFill = !zoomFill },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (zoomFill) Icons.Default.FitScreen else Icons.Default.CropFree,
                                    contentDescription = "Fit or Fill",
                                    tint = if (zoomFill) OshoColors.AccentGlow else Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .clickable { isScreenLocked = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = "Lock screen", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    if (showSubtitleStyleSheet) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.86f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 52.dp)
                                .width(230.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Show Captions", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Switch(
                                        checked = subtitlesEnabled,
                                        onCheckedChange = { onToggleSubtitles() },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = OshoColors.CanvasObsidian,
                                            checkedTrackColor = OshoColors.AccentPrimary
                                        )
                                    )
                                }
                                Text("Captions Size (${subtitleSizeSp.toInt()}sp)", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = subtitleSizeSp,
                                    onValueChange = { subtitleSizeSp = it },
                                    valueRange = 12f..24f,
                                    colors = SliderDefaults.colors(thumbColor = OshoColors.AccentGlow, activeTrackColor = OshoColors.AccentPrimary)
                                )
                                Text("Backdrop Opacity (${(subtitleBgAlpha * 100).toInt()}%)", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = subtitleBgAlpha,
                                    onValueChange = { subtitleBgAlpha = it },
                                    valueRange = 0f..0.9f,
                                    colors = SliderDefaults.colors(thumbColor = OshoColors.AccentGlow, activeTrackColor = OshoColors.AccentPrimary)
                                )
                            }
                        }
                    }

                    // Center controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(36.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onSkipBack,
                            modifier = Modifier.semantics {
                                role = Role.Button
                                contentDescription = "Rewind ${state.skipBackSec} seconds"
                            }
                        ) {
                            OshoSkipIcon(
                                isForward = false,
                                seconds = state.skipBackSec,
                                tint = Color.White,
                                size = 36.dp
                            )
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(62.dp)
                                .semantics(mergeDescendants = true) {
                                    role = Role.Button
                                    contentDescription = if (state.isPlaying) "Pause" else "Play"
                                }
                                .clip(CircleShape)
                                .clickable { onTogglePlay() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onSkipForward,
                            modifier = Modifier.semantics {
                                role = Role.Button
                                contentDescription = "Forward ${state.skipForwardSec} seconds"
                            }
                        ) {
                            OshoSkipIcon(
                                isForward = true,
                                seconds = state.skipForwardSec,
                                tint = Color.White,
                                size = 36.dp
                            )
                        }
                    }

                    // Bottom seek slider & timestamps
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val fsScrubChapter = remember(state.chapters, activeFrac, dur) {
                            if (state.chapters.size < 2) null
                            else state.chapters.lastOrNull { (activeFrac * dur).toLong() >= it.startPositionMs }?.title
                        }
                        StoryboardScrubPreviewBox(
                            visible = isScrubbing,
                            storyboardSpec = state.storyboardSpec,
                            positionMs = (activeFrac * dur).toLong(),
                            durationMs = dur,
                            chapterTitle = fsScrubChapter,
                            heatMarkers = state.heatMarkers,
                            modifier = Modifier.fillMaxWidth()
                        )
                        var barW by remember { mutableFloatStateOf(1f) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .onSizeChanged { barW = it.width.toFloat().coerceAtLeast(1f) }
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "Video playback scrubber"
                                    progressBarRangeInfo = ProgressBarRangeInfo(activeFrac, 0f..1f)
                                    setProgress { frac ->
                                        if (dur > 0L) {
                                            onSeek((frac.coerceIn(0f, 1f) * dur).toLong())
                                            true
                                        } else false
                                    }
                                }
                                .pointerInput(dur) {
                                    detectTapGestures { offset ->
                                        onSeek(((offset.x / barW).coerceIn(0f, 1f) * dur).toLong())
                                    }
                                }
                                .pointerInput(dur) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            isScrubbing = true
                                            scrubFrac = (offset.x / barW).coerceIn(0f, 1f)
                                        },
                                        onHorizontalDrag = { change, _ ->
                                            change.consume()
                                            scrubFrac = (change.position.x / barW).coerceIn(0f, 1f)
                                        },
                                        onDragEnd = {
                                            onSeek((scrubFrac * dur).toLong())
                                            isScrubbing = false
                                        },
                                        onDragCancel = { isScrubbing = false }
                                    )
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (state.heatMarkers.isNotEmpty()) {
                                val sortedHeat = remember(state.heatMarkers) { state.heatMarkers.sortedBy { it.startMs } }
                                androidx.compose.foundation.Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(14.dp)
                                        .align(Alignment.TopStart)
                                ) {
                                    drawYouTubeHeatmapSilhouette(
                                        markers = sortedHeat,
                                        durationMs = dur,
                                        baselineY = size.height,
                                        maxCurveHeightPx = size.height,
                                        activeFraction = activeFrac
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (isScrubbing) 5.dp else 3.5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color.White.copy(alpha = 0.24f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(activeFrac)
                                        .background(Color.White)
                                )
                            }
                            val thumbSizePx = with(LocalDensity.current) { 12.dp.toPx() }
                            Box(
                                modifier = Modifier
                                    .offset {
                                        androidx.compose.ui.unit.IntOffset(
                                            x = ((barW - thumbSizePx) * activeFrac).roundToInt().coerceAtLeast(0),
                                            y = 0
                                        )
                                    }
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                        val landscapeActiveChap = remember(state.chapters, activeFrac, dur) {
                            if (state.chapters.size < 2) null
                            else {
                                val pos = (activeFrac * dur).toLong()
                                state.chapters.lastOrNull { pos >= it.startPositionMs }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatDuration((activeFrac * dur).toLong()),
                                color = Color.White,
                                fontSize = 12.sp,
                                style = OshoTypography.tabular
                            )
                            if (landscapeActiveChap != null) {
                                Text(
                                    text = "Ch. ${landscapeActiveChap.index} • ${landscapeActiveChap.title}",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 12.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { showChaptersDrawer = true }
                                )
                            }
                            Text(
                                text = "-${formatDuration((dur - (activeFrac * dur).toLong()).coerceAtLeast(0L))}",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                style = OshoTypography.tabular
                            )
                        }
                    }
                }
            }
        }

        // Translucent right-side Chapter Drawer in Landscape
        AnimatedVisibility(
            visible = showChaptersDrawer && state.chapters.isNotEmpty(),
            enter = fadeIn(tween(200, easing = OshoMotion.CrispEase)),
            exit = fadeOut(tween(200, easing = OshoMotion.ExitEase)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { showChaptersDrawer = false }
            ) {
                Surface(
                    color = OshoColors.CanvasObsidian.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .animateEnterExit(
                            enter = slideInHorizontally(animationSpec = OshoMotion.DetailPushSpring) { it },
                            exit = slideOutHorizontally(animationSpec = tween(230, easing = OshoMotion.ExitEase)) { it }
                        )
                        .fillMaxHeight()
                        .width(300.dp)
                        .clickable(enabled = false) {}
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Chapters", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { showChaptersDrawer = false }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = OshoColors.TextSecondary)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.chapters, key = { it.slug }) { ch ->
                                val isCurChap = livePos >= ch.startPositionMs
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isCurChap) OshoColors.AccentGlowSoft else Color.White.copy(alpha = 0.05f))
                                        .clickable {
                                            onSeek(ch.startPositionMs)
                                            showChaptersDrawer = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = formatDuration(ch.startPositionMs),
                                        color = OshoColors.AccentGlow,
                                        fontSize = 11.5.sp,
                                        style = OshoTypography.tabular
                                    )
                                    Text(
                                        text = ch.title,
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoQualityBottomSheet(
    availableTracks: List<VideoTrackOption>,
    selectedCapHeight: Int,
    activeHeight: Int,
    onSelectCap: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    OshoBottomSheet(
        title = "Video Quality",
        subtitle = if (activeHeight > 0) "Currently streaming ${activeHeight}p adaptive" else "Auto-scales cleanly with network headroom",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QualityOptionRow(
                label = "Auto (Recommended)",
                subtitle = if (activeHeight > 0) "Scaling dynamically • Now ${activeHeight}p" else "Fast start -> up to 1080p VP9 / 480p Saver",
                selected = selectedCapHeight == 0,
                onClick = {
                    onSelectCap(0)
                    onDismiss()
                }
            )
            availableTracks.sortedByDescending { it.height }.forEach { track ->
                val kbps = (track.bitrateBps / 1000).coerceAtLeast(100)
                val tierDesc = when {
                    track.height >= 2160 -> "4K Ultra HD • ${kbps} kbps"
                    track.height >= 1440 -> "2K QHD • ${kbps} kbps"
                    track.height >= 1080 -> "Full HD • ${kbps} kbps"
                    track.height >= 720 -> "Crisp HD • ${kbps} kbps"
                    track.height >= 480 -> "Balanced SD • ${kbps} kbps"
                    else -> "Data Saver • ${kbps} kbps"
                }
                QualityOptionRow(
                    label = track.resolutionLabel,
                    subtitle = tierDesc,
                    selected = selectedCapHeight == track.height,
                    onClick = {
                        onSelectCap(track.height)
                        onDismiss()
                    }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun QualityOptionRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) OshoColors.AccentGlowSoft else OshoColors.SurfaceGroupRow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            0.7.dp,
            if (selected) OshoColors.AccentPrimary.copy(alpha = 0.65f) else OshoColors.DividerHairline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = if (selected) OshoColors.AccentGlow else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    color = OshoColors.TextSecondary,
                    fontSize = 11.5.sp
                )
            }
            if (selected) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = OshoColors.AccentGlow, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun VideoSettingsBottomSheet(
    subtitlesEnabled: Boolean,
    hasCaptions: Boolean,
    activeResolutionHeight: Int,
    selectedCapHeight: Int,
    onToggleSubtitles: () -> Unit,
    onOpenQuality: () -> Unit,
    onDismiss: () -> Unit
) {
    val qualitySummary = when {
        selectedCapHeight > 0 -> "${selectedCapHeight}p"
        activeResolutionHeight > 0 -> "Auto • ${activeResolutionHeight}p"
        else -> "Auto"
    }
    val subtitleSummary = when {
        subtitlesEnabled && hasCaptions -> "On • Synced captions"
        subtitlesEnabled -> "On • Auto when available"
        else -> "Off"
    }

    OshoBottomSheet(
        title = "Video settings",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 1. Subtitles row (Spotify style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleSubtitles)
                    .padding(horizontal = 6.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Subtitles,
                    contentDescription = "Subtitles",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Subtitles",
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = subtitleSummary,
                        color = if (subtitlesEnabled) OshoColors.SuccessEmerald else OshoColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = OshoColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            // 2. Video quality row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenQuality)
                    .padding(horizontal = 6.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.OndemandVideo,
                    contentDescription = "Video quality",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Video quality",
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = qualitySummary,
                        color = OshoColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = OshoColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
