package echo.music.iad1tya.ui.player.podcast

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import echo.music.iad1tya.ui.player.SwipeGesturePolicy
import echo.music.iad1tya.ui.player.cadenceSystemGestureExclusion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import echo.music.iad1tya.podcast.AdaptiveAbrPolicy
import echo.music.iad1tya.podcast.DashManifestBuilder
import echo.music.iad1tya.podcast.PodcastVideoProvider
import echo.music.iad1tya.podcast.VideoStreamCache
import echo.music.iad1tya.podcast.VideoTrackOption
import echo.music.iad1tya.ui.component.filterSpacedChapterBreaks
import echo.music.iad1tya.utils.makeTimeString
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val PODCAST_SKIP_BACK_MS = 10_000L
private const val PODCAST_SKIP_FORWARD_MS = 30_000L
private val PodcastAccentGreen: Color
  @Composable get() = echo.music.iad1tya.ui.theme.CadenceTokens.accent

private fun enterVideoPip(activity: Activity?) {
  if (activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
  runCatching {
    val params =
      PictureInPictureParams.Builder()
        .setAspectRatio(Rational(16, 9))
        .build()
    activity.enterPictureInPictureMode(params)
  }
}

private fun formatRemaining(remainingMs: Long): String {
  val safe = remainingMs.coerceAtLeast(0L)
  return "-${makeTimeString(safe)}"
}

/**
 * Ported directly from Cadence Podcast (`osho-player` VideoPlayerSurface.kt `PortraitVideoCardOverlay`).
 * Hardware-accelerated TextureView Media3 player surface with:
 * - Auto-hiding controls (2.8s)
 * - Top-right circular Settings gear (subtitles + quality)
 * - Bottom-right circular PiP + Fullscreen buttons
 * - Double-tap left (-10s) / center (play/pause) / right (+30s)
 * - Long-press 2.0x fast-forward
 * - Pinch-to-zoom Fit/Fill
 * - Vertical drag Brightness (left) / Volume (right) HUD
 */
/**
 * Gentle two-clock lip-sync nudge: keeps video smoothly locked to MusicService's single audio
 * clock without visible micro-seeks for moderate drift (150–750 ms).
 */
internal fun computeSyncedVideoSpeed(baseSpeed: Float, driftMs: Long): Float =
  when {
    driftMs in 150L..750L -> (baseSpeed * 1.03f).coerceAtMost(3.2f)
    driftMs in -750L..-150L -> (baseSpeed * 0.97f).coerceAtLeast(0.45f)
    else -> baseSpeed
  }

@OptIn(UnstableApi::class)
@Composable
fun InlinePodcastVideoSurface(
  videoId: String,
  thumbnailUrl: String?,
  isPlaying: Boolean,
  playbackSpeed: Float,
  positionProvider: () -> Long,
  activeCaptionText: String?,
  videoState: PodcastVideoUiState,
  onSyncAudioMute: (Boolean) -> Unit,
  onSeekTo: (Long) -> Unit,
  onEnterFullscreen: () -> Unit,
  attachSurface: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val view = androidx.compose.ui.platform.LocalView.current
  val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
  val isInPip = echo.music.iad1tya.LocalIsInPipMode.current
  val activity = context as? Activity
  val window = activity?.window
  val audioManager =
    remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
  var isAppStopped by remember { mutableStateOf(false) }

  // Keep screen awake while actively watching video (matching Spotify & YouTube)
  DisposableEffect(view, isPlaying, videoState.mode) {
    val shouldKeepOn = isPlaying && videoState.mode == PodcastMediaMode.VIDEO
    if (shouldKeepOn) view.keepScreenOn = true
    onDispose { view.keepScreenOn = false }
  }

  var videoPlayer by remember(videoId) { mutableStateOf(PodcastVideoSession.sharedPlayer) }
  var forceRefreshCount by remember(videoId) { mutableStateOf(0) }
  val failedTrackUrls = remember(videoId) { mutableSetOf<String>() }
  val failedItagExpiryMs = remember(videoId) { mutableMapOf<Int, Long>() }
  val failedHeights = remember(videoId) { mutableSetOf<Int>() }

  var controlsVisible by remember { mutableStateOf(true) }
  var quickSeekFeedback by remember { mutableStateOf<String?>(null) }
  var holdSpeedActive by remember { mutableStateOf(false) }
  var zoomFeedback by remember { mutableStateOf<String?>(null) }
  var hudIndicator by remember { mutableStateOf<Pair<Boolean, Float>?>(null) }
  var cardWidthPx by remember { mutableIntStateOf(1) }

  // Resolve available tracks (hits instant VideoStreamCache.formatBundleCache on preview handoff / prewarm!)
  LaunchedEffect(videoId, videoState.mode) {
    if (videoState.mode != PodcastMediaMode.VIDEO) return@LaunchedEffect
    if (videoState.tracks.isEmpty() && !videoState.isResolvingTracks) {
      videoState.isResolvingTracks = true
      videoState.resolveError = null
      val cachedBundle = echo.music.iad1tya.podcast.VideoStreamCache.getFormatBundle(videoId)
      val resolved =
        cachedBundle?.tracks?.takeIf { it.isNotEmpty() }
          ?: PodcastVideoProvider.resolveVideoTracks(videoId, context = context, forceRefresh = forceRefreshCount > 0)
      videoState.tracks = resolved
      videoState.selectedTrack =
        if (videoState.qualityPreference == "Auto") {
          resolved.firstOrNull { DashManifestBuilder.hasValidRanges(it) }
            ?: resolved.firstOrNull { it.isMuxed && it.height in 360..720 }
            ?: resolved.firstOrNull { it.isMuxed }
            ?: resolved.firstOrNull { it.height in 480..720 }
            ?: resolved.firstOrNull()
        } else {
          resolved.firstOrNull { it.label == videoState.qualityPreference } ?: resolved.firstOrNull()
        }
      videoState.isResolvingTracks = false
      if (resolved.isEmpty()) {
        videoState.resolveError = "Video unavailable for this episode"
      }
    }
  }

  val activeTrack = videoState.selectedTrack
  var isAppStoppedInner by remember { mutableStateOf(false) }
  var inlineTrackSelector by remember(videoId) { mutableStateOf<DefaultTrackSelector?>(null) }

  val latestIsPlaying by rememberUpdatedState(isPlaying)
  val latestPositionProvider by rememberUpdatedState(positionProvider)
  val latestAllowCanvas = echo.music.iad1tya.ui.theme.LocalMotionBudget.current.allowCanvas
  val updatedAllowCanvas by rememberUpdatedState(latestAllowCanvas)

  // Audio-only battery & data saver when phone locks, app moves to background, or player sheet
  // collapses / Queue opens (attachSurface == false), unless in PiP.
  // Also pauses video track when DevicePerformanceGovernor revokes allowCanvas (thermal/power-save).
  LaunchedEffect(latestAllowCanvas, inlineTrackSelector, videoPlayer, isInPip, isAppStopped, attachSurface) {
    val shouldPauseVideo = !isInPip && (!latestAllowCanvas || isAppStopped || !attachSurface)
    if (shouldPauseVideo) {
      inlineTrackSelector?.let { sel ->
        sel.parameters =
          sel.buildUponParameters()
            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, true)
            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
            .build()
      }
      videoPlayer?.pause()
    } else if (latestAllowCanvas && !isAppStopped && attachSurface && latestIsPlaying) {
      inlineTrackSelector?.let { sel ->
        sel.parameters =
          sel.buildUponParameters()
            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, false)
            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
            .build()
      }
      videoPlayer?.seekTo(latestPositionProvider().coerceAtLeast(0L))
      videoPlayer?.playWhenReady = true
      videoPlayer?.play()
    }
  }

  DisposableEffect(lifecycleOwner, inlineTrackSelector, videoPlayer, isInPip) {
    val observer =
      androidx.lifecycle.LifecycleEventObserver { _, event ->
        when (event) {
          androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
            if (!isInPip) {
              isAppStopped = true
              inlineTrackSelector?.let { sel ->
                sel.parameters =
                  sel.buildUponParameters()
                    .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, true)
                    .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
                    .build()
              }
              videoPlayer?.pause()
            }
          }
          androidx.lifecycle.Lifecycle.Event.ON_START -> {
            if (isAppStopped) {
              isAppStopped = false
              if (updatedAllowCanvas) {
                inlineTrackSelector?.let { sel ->
                  sel.parameters =
                    sel.buildUponParameters()
                      .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, false)
                      .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
                      .build()
                }
                if (latestIsPlaying) {
                  videoPlayer?.seekTo(latestPositionProvider().coerceAtLeast(0L))
                  videoPlayer?.playWhenReady = true
                  videoPlayer?.play()
                }
              }
            }
          }
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Dynamically apply viewport- & network-aware quality cap / Auto changes (zero rebuild / zero flash).
  // Never call clearVideoSizeConstraints() here — that wiped the portrait startup cap and caused
  // ExoPlayer to jump straight to Auto • 1440p inside the tiny portrait player box.
  LaunchedEffect(inlineTrackSelector, videoState.qualityPreference, activeTrack) {
    val selector = inlineTrackSelector ?: return@LaunchedEffect
    val hasDashAbr = videoState.tracks.any { DashManifestBuilder.hasValidRanges(it) }
    if (!hasDashAbr) return@LaunchedEffect
    val (netClass, downstreamKbps) = AdaptiveAbrPolicy.classifyNetwork(context)
    selector.parameters =
      if (videoState.qualityPreference == "Auto") {
        val portraitMaxH =
          when (netClass) {
            AdaptiveAbrPolicy.NetworkClass.DATA_SAVER -> 360
            AdaptiveAbrPolicy.NetworkClass.CELLULAR_SLOW -> 480
            else -> 720
          }
        val estBps =
          VideoStreamCache.currentEstimatedBitrateBps(context)
            .takeIf { it > 0L }
            ?: AdaptiveAbrPolicy.estimateInitialBitrateBps(netClass, 0L, downstreamKbps)
        val startupCapH =
          AdaptiveAbrPolicy.selectStartupMaxHeight(netClass, estBps, portraitMaxH).coerceAtMost(480)
        selector.buildUponParameters()
          .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
          .setMaxVideoSize(Int.MAX_VALUE, portraitMaxH)
          .setViewportSize(Int.MAX_VALUE, startupCapH, true)
          .build()
      } else {
        val targetH =
          videoState.tracks.firstOrNull { it.label == videoState.qualityPreference }?.height
            ?: activeTrack?.height
            ?: 720
        selector.buildUponParameters()
          .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
          .setMaxVideoSize(Int.MAX_VALUE, targetH.coerceAtLeast(240))
          .clearViewportSizeConstraints()
          .build()
      }
  }

  val latestSyncAudioMute by rememberUpdatedState(onSyncAudioMute)
  val latestOnSeekTo by rememberUpdatedState(onSeekTo)

  // Shared single ExoPlayer across inline portrait and fullscreen landscape (zero reload/flicker)
  DisposableEffect(videoId, activeTrack?.videoUrl, videoState.mode) {
    if (videoState.mode != PodcastMediaMode.VIDEO || activeTrack == null) {
      latestSyncAudioMute(false)
      onDispose {}
    } else {
      PodcastVideoSession.onSyncAudioMute = { muted -> latestSyncAudioMute(muted) }
      PodcastVideoSession.onSeekToLastPos = { pos -> latestOnSeekTo(pos) }
      val hasDashAbr = videoState.tracks.any { DashManifestBuilder.hasValidRanges(it) }
      val (player, trackSelector) =
        acquireOrReuseSharedVideoPlayer(
          context = context,
          videoId = videoId,
          activeTrack = activeTrack,
          allTracks = videoState.tracks,
          videoState = videoState,
          hasDashAbr = hasDashAbr,
          startPosMs = latestPositionProvider(),
          playbackSpeed = playbackSpeed,
          isPlaying = isPlaying,
          failedTrackUrls = failedTrackUrls,
          failedItagExpiryMs = failedItagExpiryMs,
          failedHeights = failedHeights,
          onFatalFallback = {
            if (forceRefreshCount < 1) {
              forceRefreshCount++
              videoState.tracks = emptyList()
              videoState.selectedTrack = null
              videoState.activeVideoHeight = 0
              videoState.resolveError = null
            } else {
              videoState.resolveError = "Video unavailable — playing audio"
            }
          },
        )
      inlineTrackSelector = trackSelector
      videoPlayer = player
      PodcastVideoSession.activeOwners++
      // Single-Audio Lock: MusicService owns the sole audible audio track always.
      latestSyncAudioMute(false)

      onDispose {
        PodcastVideoSession.activeOwners = (PodcastVideoSession.activeOwners - 1).coerceAtLeast(0)
        if (PodcastVideoSession.activeOwners == 0) {
          PodcastVideoSession.releaseSharedPlayer(force = false)
          videoPlayer = null
          inlineTrackSelector = null
        }
      }
    }
  }

  // Proactive URL expiry refresh
  LaunchedEffect(videoId, activeTrack?.videoUrl, videoState.mode) {
    if (videoState.mode != PodcastMediaMode.VIDEO || activeTrack == null) return@LaunchedEffect
    val expireSec =
      runCatching { android.net.Uri.parse(activeTrack.videoUrl).getQueryParameter("expire")?.toLongOrNull() }
        .getOrNull() ?: return@LaunchedEffect
    val refreshInMs = ((expireSec - 900L) - (System.currentTimeMillis() / 1000L)) * 1000L
    if (refreshInMs > 0L) delay(refreshInMs)
    if (videoState.mode == PodcastMediaMode.VIDEO && !videoState.isResolvingTracks) {
      val refreshed = PodcastVideoProvider.resolveVideoTracks(videoId, context = context, forceRefresh = true)
      if (refreshed.isNotEmpty()) {
        videoState.tracks = refreshed
        videoState.selectedTrack =
          refreshed.firstOrNull { it.label == activeTrack.label }
            ?: refreshed.firstOrNull { it.isMuxed && it.height in 360..720 }
            ?: refreshed.firstOrNull()
      }
    }
  }

  LaunchedEffect(isPlaying, videoPlayer, isAppStopped, attachSurface) {
    val p = videoPlayer ?: return@LaunchedEffect
    // Single-Audio Lock: video surface player stays permanently muted — zero echo ever.
    p.volume = 0f
    val shouldPlay = isPlaying && !isAppStopped && (attachSurface || isInPip)
    p.playWhenReady = shouldPlay
    if (shouldPlay) {
      p.play()
    } else {
      p.pause()
    }
  }

  LaunchedEffect(playbackSpeed, holdSpeedActive, videoPlayer) {
    videoPlayer?.setPlaybackSpeed(if (holdSpeedActive) 2.0f else playbackSpeed)
  }

  // Smooth lip-sync loop: polled inside coroutine (never recomposes InlinePodcastVideoSurface per tick).
  LaunchedEffect(videoPlayer, isPlaying, playbackSpeed, holdSpeedActive, isAppStopped, attachSurface, videoState.isAudioOnlyRescue) {
    val p = videoPlayer ?: return@LaunchedEffect
    if (isAppStopped || (!attachSurface && !isInPip) || !isPlaying || holdSpeedActive || videoState.isAudioOnlyRescue) return@LaunchedEffect
    while (true) {
      val audioPos = latestPositionProvider()
      val driftMs = audioPos - p.currentPosition
      if (abs(driftMs) > 750L) {
        p.seekTo(audioPos.coerceAtLeast(0L))
        p.setPlaybackSpeed(playbackSpeed)
      } else {
        p.setPlaybackSpeed(computeSyncedVideoSpeed(playbackSpeed, driftMs))
      }
      delay(400L)
    }
  }

  // Audio-Only Rescue: only arm buffering stall detection AFTER the first frame has rendered
  // (never kill cold video startup at 0:00). If truly offline, enter rescue immediately.
  LaunchedEffect(videoPlayer, inlineTrackSelector, videoState.mode, isPlaying, isAppStopped, attachSurface) {
    val p = videoPlayer ?: return@LaunchedEffect
    val sel = inlineTrackSelector ?: return@LaunchedEffect
    if (videoState.mode != PodcastMediaMode.VIDEO || !isPlaying || isAppStopped || (!attachSurface && !isInPip)) return@LaunchedEffect
    var bufferingMs = 0L
    var healthyMs = 0L
    while (true) {
      delay(500L)
      val estBps = VideoStreamCache.currentEstimatedBitrateBps(context)
      val isOnline = !echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value
      if (!videoState.isAudioOnlyRescue) {
        if (!isOnline) {
          bufferingMs += 500L
        } else if (videoState.isFirstFrameReady && p.playbackState == Player.STATE_BUFFERING) {
          bufferingMs += 500L
        } else {
          bufferingMs = 0L
        }
        if (
          !isOnline ||
            (videoState.isFirstFrameReady &&
              AdaptiveAbrPolicy.shouldEnterAudioOnlyRescue(
                stallDurationMs = bufferingMs,
                estimatedBitrateBps = estBps,
              ))
        ) {
          videoState.isAudioOnlyRescue = true
          videoState.audioRescueCue = if (!isOnline) "Offline — audio mode" else "Low connection — audio mode"
          echo.music.iad1tya.playback.StreamingTelemetry.recordAudioOnlyRescue()
          if (isOnline && echo.music.iad1tya.playback.StreamingTelemetry.snapshot().audioOnlyRescueCount == 3) {
            echo.music.iad1tya.utils.SilentFailureReporter.reportNonFatal(
              context = context,
              throwable = IllegalStateException("Podcast video Audio-Only Rescue spike while online (estBps=$estBps)"),
              category = echo.music.iad1tya.utils.DiagnosticCategory.NETWORK,
              kind = echo.music.iad1tya.utils.DiagnosticKind.SILENT_ANOMALY,
              severity = echo.music.iad1tya.utils.DiagnosticSeverity.WARN,
              summary = "Podcast video entered Audio-Only Rescue 3+ times while online",
            )
          }
          sel.parameters =
            sel.buildUponParameters()
              .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, true)
              .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
              .build()
          p.pause()
          bufferingMs = 0L
          healthyMs = 0L
        }
      } else {
        if (isOnline && estBps >= AdaptiveAbrPolicy.POOR_VIDEO_THRESHOLD_BPS) {
          healthyMs += 500L
        } else {
          healthyMs = 0L
        }
        if (
          AdaptiveAbrPolicy.shouldExitAudioOnlyRescue(
            estimatedBitrateBps = estBps,
            stableDurationMs = healthyMs,
            isOnline = isOnline,
          )
        ) {
          videoState.isAudioOnlyRescue = false
          videoState.audioRescueCue = null
          sel.parameters =
            sel.buildUponParameters()
              .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, false)
              .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
              .build()
          p.seekTo(latestPositionProvider().coerceAtLeast(0L))
          p.playWhenReady = true
          p.play()
          healthyMs = 0L
        }
      }
    }
  }

  LaunchedEffect(controlsVisible, isPlaying) {
    if (controlsVisible && isPlaying) {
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

  Surface(
    color = Color.Black,
    modifier =
      modifier
        .fillMaxWidth()
        .aspectRatio(16f / 9f)
        .onSizeChanged { cardWidthPx = it.width.coerceAtLeast(1) }
        .pointerInput(Unit) {
          detectTapGestures(
            onTap = { controlsVisible = !controlsVisible },
            onLongPress = { holdSpeedActive = true },
            onDoubleTap = { offset ->
              val p = videoPlayer
              val curPos = p?.currentPosition ?: latestPositionProvider()
              when {
                offset.x < cardWidthPx * 0.45f -> {
                  val target = (curPos - PODCAST_SKIP_BACK_MS).coerceAtLeast(0L)
                  p?.seekTo(target)
                  onSeekTo(target)
                  quickSeekFeedback = "-10s"
                }
                offset.x > cardWidthPx * 0.55f -> {
                  val target = (curPos + PODCAST_SKIP_FORWARD_MS).coerceAtLeast(0L)
                  p?.seekTo(target)
                  onSeekTo(target)
                  quickSeekFeedback = "+30s"
                }
                else -> {
                  if (p != null) p.playWhenReady = !p.playWhenReady
                }
              }
            },
          )
        }
        .pointerInput(Unit) {
          awaitPointerEventScope {
            while (true) {
              val event = awaitPointerEvent()
              if (holdSpeedActive && event.changes.all { !it.pressed }) {
                holdSpeedActive = false
              }
            }
          }
        }
        .pointerInput(Unit) {
          detectTransformGestures { _, _, zoom, _ ->
            if (zoom > 1.08f && !videoState.zoomFill) {
              videoState.zoomFill = true
              zoomFeedback = "Zoom to Fill"
            } else if (zoom < 0.92f && videoState.zoomFill) {
              videoState.zoomFill = false
              zoomFeedback = "Fit Original"
            }
          }
        },
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      // 1. Always keep episode artwork underneath (zero black flash on Audio<->Video switch or track change)
      if (!thumbnailUrl.isNullOrBlank()) {
        val posterModel =
          remember(thumbnailUrl) {
            echo.music.iad1tya.utils.ArtworkCacheKey.request(
              context = context,
              rawUrl = thumbnailUrl,
              sizePx = 640,
              tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.HERO,
            )
          }
        AsyncImage(
          model = posterModel,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }

      // 2. Live Video Surface faded in via graphicsLayer strictly after onRenderedFirstFrame()
      val videoSurfaceAlpha =
        animateFloatAsState(
          targetValue =
            if (attachSurface && videoState.isFirstFrameReady && !videoState.isAudioOnlyRescue) 1f
            else 0f,
          animationSpec = tween(220),
          label = "inlineVideoAlpha",
        )
      if (attachSurface) {
        videoPlayer?.let { player ->
          AndroidView(
            factory = { ctx ->
              val textureView =
                android.view.TextureView(ctx).apply {
                  isOpaque = false
                  layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                }
              val container =
                AspectRatioFrameLayout(ctx).apply {
                  setBackgroundColor(android.graphics.Color.TRANSPARENT)
                  resizeMode =
                    if (videoState.zoomFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    else AspectRatioFrameLayout.RESIZE_MODE_FIT
                  layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                  addView(textureView)
                }
              val sizeListener =
                object : Player.Listener {
                  override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                      container.setAspectRatio(videoSize.width.toFloat() / videoSize.height)
                    }
                  }
                }
              player.videoSize.let { vs ->
                if (vs.width > 0 && vs.height > 0) {
                  container.setAspectRatio(vs.width.toFloat() / vs.height)
                }
              }
              player.addListener(sizeListener)
              player.setVideoTextureView(textureView)
              container.tag = Triple(player, textureView, sizeListener)
              container
            },
            update = { container ->
              @Suppress("UNCHECKED_CAST")
              val prev = container.tag as? Triple<ExoPlayer, android.view.TextureView, Player.Listener>
              val tv = prev?.second
              if (tv != null && prev.first !== player) {
                prev.first.removeListener(prev.third)
                prev.first.clearVideoTextureView(tv)
                val newListener =
                  object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                      if (videoSize.width > 0 && videoSize.height > 0) {
                        container.setAspectRatio(videoSize.width.toFloat() / videoSize.height)
                      }
                    }
                  }
                player.videoSize.let { vs ->
                  if (vs.width > 0 && vs.height > 0) {
                    container.setAspectRatio(vs.width.toFloat() / vs.height)
                  }
                }
                player.addListener(newListener)
                player.setVideoTextureView(tv)
                container.tag = Triple(player, tv, newListener)
              }
              val desired =
                if (videoState.zoomFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                else AspectRatioFrameLayout.RESIZE_MODE_FIT
              if (container.resizeMode != desired) container.resizeMode = desired
            },
            onRelease = { container ->
              @Suppress("UNCHECKED_CAST")
              val prev = container.tag as? Triple<ExoPlayer, android.view.TextureView, Player.Listener>
              if (prev != null) {
                prev.first.removeListener(prev.third)
                prev.first.clearVideoTextureView(prev.second)
              }
              container.tag = null
            },
            modifier =
              Modifier.fillMaxSize().graphicsLayer {
                alpha = videoSurfaceAlpha.value
              },
          )
        }
      }

      if (videoState.isResolvingTracks) {
        CircularProgressIndicator(
          color = Color.White,
          strokeWidth = 2.5.dp,
          modifier = Modifier.size(32.dp).align(Alignment.Center),
        )
      }

      (videoState.audioRescueCue ?: videoState.resolveError)?.let { err ->
        Surface(
          color = Color.Black.copy(alpha = 0.68f),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
        ) {
          Text(
            text = err,
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }

      // 2.0x Hold-speed HUD
      AnimatedVisibility(
        visible = holdSpeedActive,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(160)),
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
      ) {
        Surface(color = Color.Black.copy(alpha = 0.72f), shape = CircleShape) {
          Text(
            text = "2.0x Fast-forward",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
          )
        }
      }

      // Brightness / Volume / Zoom HUD
      AnimatedVisibility(
        visible = (hudIndicator != null || zoomFeedback != null) && !holdSpeedActive,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(160)),
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
      ) {
        val hudText =
          zoomFeedback
            ?: hudIndicator?.let { (isBri, frac) ->
              "${if (isBri) "Brightness" else "Volume"} ${(frac * 100).roundToInt()}%"
            }.orEmpty()
        if (hudText.isNotBlank()) {
          Surface(color = Color.Black.copy(alpha = 0.72f), shape = CircleShape) {
            Text(
              text = hudText,
              color = Color.White,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
          }
        }
      }

      // Inline live caption pill
      val captionBottomPad by
        animateDpAsState(
          targetValue = if (controlsVisible) 42.dp else 10.dp,
          animationSpec = tween(220),
          label = "portrait_caption_pad",
        )
      AnimatedVisibility(
        visible = videoState.subtitlesEnabled && !activeCaptionText.isNullOrBlank(),
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(140)),
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .padding(horizontal = 24.dp, vertical = captionBottomPad),
      ) {
        val allowMultiLine = LocalDensity.current.fontScale > 1.25f
        Surface(color = Color.Black.copy(alpha = 0.28f), shape = RoundedCornerShape(8.dp)) {
          Text(
            text = activeCaptionText.orEmpty(),
            color = Color.White,
            style =
              TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 18.sp,
                shadow =
                  Shadow(
                    color = Color.Black.copy(alpha = 0.92f),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 6f,
                  ),
              ),
            maxLines = if (allowMultiLine) 2 else 1,
            overflow = if (allowMultiLine) TextOverflow.Ellipsis else TextOverflow.Clip,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      // Double-tap seek feedback
      AnimatedVisibility(
        visible = quickSeekFeedback != null,
        enter = scaleIn(initialScale = 0.85f) + fadeIn(tween(150)),
        exit = scaleOut(targetScale = 0.90f) + fadeOut(tween(180)),
        modifier = Modifier.align(Alignment.Center),
      ) {
        Surface(color = Color.Black.copy(alpha = 0.65f), shape = CircleShape) {
          Text(
            text = quickSeekFeedback.orEmpty(),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )
        }
      }

      // Minimalist Cadence Podcast overlay controls (Settings top-right, PiP + Fullscreen bottom-right)
      AnimatedVisibility(
        visible = controlsVisible && !isInPip,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(280)),
        modifier = Modifier.fillMaxSize(),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.verticalGradient(
                  listOf(
                    Color.Black.copy(alpha = 0.56f),
                    Color.Transparent,
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.58f),
                  ),
                ),
              )
              .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
          // Top-right Settings only (opens Subtitles + Video Quality)
          Box(
            modifier =
              Modifier.align(Alignment.TopEnd)
                .size(44.dp)
                .clip(CircleShape)
                .clickable {
                  controlsVisible = true
                  videoState.showVideoSettingsSheet = true
                },
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier =
                Modifier.size(34.dp)
                  .clip(CircleShape)
                  .background(Color.Black.copy(alpha = 0.42f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Video settings",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
              )
            }
          }

          // Bottom-right PiP + Fullscreen
          Row(
            modifier = Modifier.align(Alignment.BottomEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
              Box(
                modifier =
                  Modifier.size(44.dp)
                    .clip(CircleShape)
                    .clickable { enterVideoPip(activity) },
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier.size(34.dp)
                      .clip(CircleShape)
                      .background(Color.Black.copy(alpha = 0.42f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.PictureInPictureAlt,
                    contentDescription = "Picture-in-picture",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
            Box(
              modifier =
                Modifier.size(44.dp)
                  .clip(CircleShape)
                  .clickable(onClick = onEnterFullscreen),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier =
                  Modifier.size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Fullscreen,
                  contentDescription = "Fullscreen",
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }

      PodcastSubtitleToast(
        message = videoState.subtitleToastMessage,
        onDismissed = { videoState.subtitleToastMessage = null },
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
      )
    }
  }
}

/**
 * Ported directly from Cadence Podcast (`osho-player` VideoPlayerSurface.kt
 * `FullscreenLandscapeVideoOverlay`).
 *
 * Top bar: Collapse | Title & Show | [Audio] | [480p] | [Chapters] | [CC] | [PiP] | [Fit/Fill] | [Lock]
 * Center: -10s | Play/Pause translucent circle | +30s
 * Bottom: Smooth seekbar | elapsed (0:06) | remaining (-41:17)
 */
@OptIn(UnstableApi::class)
@Composable
fun PodcastFullscreenVideoOverlay(
  videoId: String,
  title: String,
  showName: String,
  thumbnailUrl: String?,
  isPlaying: Boolean,
  isSaved: Boolean,
  currentPositionMs: Long = 0L,
  durationMs: Long,
  chapters: List<PodcastChapterItem>,
  videoState: PodcastVideoUiState,
  onTogglePlayPause: () -> Unit,
  onSeekBy: (Long) -> Unit,
  onSeekTo: (Long) -> Unit,
  onShare: () -> Unit,
  onToggleSave: () -> Unit,
  onExitFullscreen: () -> Unit,
  onSwitchToAudio: () -> Unit = onExitFullscreen,
  onSyncAudioMute: (Boolean) -> Unit = {},
  positionProvider: (() -> Long)? = null,
) {
  val context = LocalContext.current
  val view = LocalView.current
  val isInPip = echo.music.iad1tya.LocalIsInPipMode.current
  val activity = context as? Activity
  val window = activity?.window
  val audioManager =
    remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }

  var controlsVisible by remember { mutableStateOf(true) }
  var isScreenLocked by remember { mutableStateOf(false) }
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubFrac by remember { mutableFloatStateOf(0f) }
  var doubleTapFeedback by remember { mutableStateOf<String?>(null) }
  var doubleTapAccumSec by remember { mutableIntStateOf(0) }
  var horizontalDragDeltaMs by remember { mutableLongStateOf(0L) }
  var isHorizontalSeeking by remember { mutableStateOf(false) }
  var zoomFeedback by remember { mutableStateOf<String?>(null) }
  var showSubtitleStyleSheet by remember { mutableStateOf(false) }
  var showOverflowMenu by remember { mutableStateOf(false) }
  var subtitleSizeSp by remember { mutableFloatStateOf(15f) }
  var subtitleBgAlpha by remember { mutableFloatStateOf(0.66f) }
  var hudIndicator by remember { mutableStateOf<Pair<Boolean, Float>?>(null) }
  var isSingleFingerDragActive by remember { mutableStateOf(false) }
  var screenWidthPx by remember { mutableFloatStateOf(1f) }
  var screenHeightPx by remember { mutableFloatStateOf(1f) }
  val fsDensity = LocalDensity.current.density
  val fsLayoutDirection = LocalLayoutDirection.current

  val effectivePositionProvider by rememberUpdatedState(positionProvider ?: { currentPositionMs })
  val latestDur by rememberUpdatedState(durationMs.coerceAtLeast(1L))
  val latestSyncAudioMute by rememberUpdatedState(onSyncAudioMute)
  val latestOnSeekTo by rememberUpdatedState(onSeekTo)

  BackHandler { onExitFullscreen() }

  // Force immersive landscape ONLY while fullscreen overlay is active on compact phones
  val allowOrientationLock = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current.allowOrientationLock
  DisposableEffect(view, allowOrientationLock) {
    val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    val safeRestoreOrientation =
      if (
        prevOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE ||
          prevOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE ||
          prevOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
      ) {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      } else {
        prevOrientation
      }
    if (allowOrientationLock) {
      activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    val controller = window?.let { WindowCompat.getInsetsController(it, view) }
    controller?.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller?.hide(WindowInsetsCompat.Type.systemBars())
    onDispose {
      if (allowOrientationLock) {
        activity?.requestedOrientation = safeRestoreOrientation
      }
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      controller?.show(WindowInsetsCompat.Type.systemBars())
      window?.let { w ->
        val attrs = w.attributes
        if (attrs.screenBrightness >= 0f) {
          attrs.screenBrightness = -1f
          w.attributes = attrs
        }
      }
    }
  }

  LaunchedEffect(controlsVisible, isPlaying, isScreenLocked, isScrubbing, showOverflowMenu, showSubtitleStyleSheet) {
    if (controlsVisible && isPlaying && !isScrubbing && !showOverflowMenu && !showSubtitleStyleSheet) {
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

  // Ensure tracks are resolved if opened directly (e.g., from PodcastShowScreen / PodcastsScreen)
  LaunchedEffect(videoId) {
    if (videoState.tracks.isEmpty() && !videoState.isResolvingTracks) {
      videoState.isResolvingTracks = true
      videoState.resolveError = null
      val resolved = PodcastVideoProvider.resolveVideoTracks(videoId, context = context)
      videoState.tracks = resolved
      videoState.selectedTrack =
        resolved.firstOrNull { DashManifestBuilder.hasValidRanges(it) }
          ?: resolved.firstOrNull { it.isMuxed && it.height in 360..720 }
          ?: resolved.firstOrNull { it.isMuxed }
          ?: resolved.firstOrNull()
      videoState.isResolvingTracks = false
    }
  }

  val activeTrack = videoState.selectedTrack
  var fsPlayer by remember(videoId) { mutableStateOf(PodcastVideoSession.sharedPlayer) }
  var fsTrackSelector by remember(videoId) { mutableStateOf(PodcastVideoSession.sharedTrackSelector) }
  val fsFailedUrls = remember(videoId) { mutableSetOf<String>() }

  LaunchedEffect(fsTrackSelector, videoState.qualityPreference, activeTrack) {
    val selector = fsTrackSelector ?: return@LaunchedEffect
    val hasDashAbr = videoState.tracks.any { DashManifestBuilder.hasValidRanges(it) }
    if (!hasDashAbr) return@LaunchedEffect
    val (netClass, _) = AdaptiveAbrPolicy.classifyNetwork(context)
    val shortSide =
      minOf(
        context.resources.displayMetrics.widthPixels,
        context.resources.displayMetrics.heightPixels,
      )
    selector.parameters =
      if (videoState.qualityPreference == "Auto") {
        val fsMaxH = AdaptiveAbrPolicy.computeAutoMaxVideoHeight(netClass, shortSide)
        selector.buildUponParameters()
          .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
          .setMaxVideoSize(Int.MAX_VALUE, fsMaxH)
          .clearViewportSizeConstraints()
          .build()
      } else {
        val targetH =
          videoState.tracks.firstOrNull { it.label == videoState.qualityPreference }?.height
            ?: activeTrack?.height
            ?: 720
        selector.buildUponParameters()
          .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
          .setMaxVideoSize(Int.MAX_VALUE, targetH.coerceAtLeast(240))
          .clearViewportSizeConstraints()
          .build()
      }
  }

  // Reuse the shared single ExoPlayer (zero black flash, zero re-buffer on fullscreen enter/exit)
  DisposableEffect(videoId, activeTrack?.videoUrl) {
    if (activeTrack == null) {
      onDispose {}
    } else {
      PodcastVideoSession.onSyncAudioMute = { muted -> latestSyncAudioMute(muted) }
      PodcastVideoSession.onSeekToLastPos = { pos -> latestOnSeekTo(pos) }
      val hasDashAbr = videoState.tracks.any { DashManifestBuilder.hasValidRanges(it) }
      val (p, trackSelector) =
        acquireOrReuseSharedVideoPlayer(
          context = context,
          videoId = videoId,
          activeTrack = activeTrack,
          allTracks = videoState.tracks,
          videoState = videoState,
          hasDashAbr = hasDashAbr,
          startPosMs = effectivePositionProvider(),
          playbackSpeed = videoState.playbackSpeed,
          isPlaying = isPlaying,
          failedTrackUrls = fsFailedUrls,
          onFatalFallback = {
            videoState.resolveError = "Video unavailable — playing audio"
          },
        )
      fsTrackSelector = trackSelector
      fsPlayer = p
      PodcastVideoSession.activeOwners++
      // Single-Audio Lock: MusicService owns the sole audible audio track always.
      latestSyncAudioMute(false)
      onDispose {
        PodcastVideoSession.activeOwners = (PodcastVideoSession.activeOwners - 1).coerceAtLeast(0)
        if (PodcastVideoSession.activeOwners == 0) {
          PodcastVideoSession.releaseSharedPlayer(force = false)
          fsPlayer = null
          fsTrackSelector = null
        }
      }
    }
  }

  // Keep screen awake in fullscreen video playback
  val fsView = androidx.compose.ui.platform.LocalView.current
  DisposableEffect(fsView, isPlaying) {
    if (isPlaying) fsView.keepScreenOn = true
    onDispose { fsView.keepScreenOn = false }
  }

  LaunchedEffect(isPlaying, fsPlayer) {
    val p = fsPlayer ?: return@LaunchedEffect
    // Single-Audio Lock: video surface player stays permanently muted — zero echo ever.
    p.volume = 0f
    p.playWhenReady = isPlaying
    if (isPlaying) {
      p.play()
    } else {
      p.pause()
    }
  }
  LaunchedEffect(videoState.playbackSpeed, fsPlayer) {
    fsPlayer?.setPlaybackSpeed(videoState.playbackSpeed)
  }
  LaunchedEffect(fsPlayer, isPlaying, videoState.playbackSpeed, positionProvider != null) {
    val p = fsPlayer ?: return@LaunchedEffect
    if (positionProvider == null) return@LaunchedEffect
    while (true) {
      val posMs = effectivePositionProvider()
      val driftMs = posMs - p.currentPosition
      if (abs(driftMs) > 750L) {
        p.seekTo(posMs.coerceAtLeast(0L))
        p.setPlaybackSpeed(videoState.playbackSpeed)
      } else {
        p.setPlaybackSpeed(computeSyncedVideoSpeed(videoState.playbackSpeed, driftMs))
      }
      delay(400L)
    }
  }
  LaunchedEffect(currentPositionMs, fsPlayer, isPlaying, videoState.playbackSpeed, positionProvider == null) {
    if (positionProvider != null) return@LaunchedEffect
    val p = fsPlayer ?: return@LaunchedEffect
    val driftMs = currentPositionMs - p.currentPosition
    if (abs(driftMs) > 750L) {
      p.seekTo(currentPositionMs.coerceAtLeast(0L))
      p.setPlaybackSpeed(videoState.playbackSpeed)
    } else {
      p.setPlaybackSpeed(computeSyncedVideoSpeed(videoState.playbackSpeed, driftMs))
    }
  }

  val qualityLabel =
    when {
      videoState.qualityPreference != "Auto" -> videoState.qualityPreference
      videoState.activeQualityLabel != null -> videoState.activeQualityLabel!!
      else -> "Auto"
    }

  var liveCaption by remember(videoState.subtitlesEnabled, videoState.transcriptLines) {
    mutableStateOf<String?>(null)
  }
  LaunchedEffect(videoState.subtitlesEnabled, videoState.transcriptLines, positionProvider != null, isPlaying) {
    if (!videoState.subtitlesEnabled || videoState.transcriptLines.isEmpty()) {
      liveCaption = null
      return@LaunchedEffect
    }
    if (positionProvider == null) return@LaunchedEffect
    while (true) {
      val next = videoState.activeCaptionAt(effectivePositionProvider())
      if (next != liveCaption) liveCaption = next
      if (!isPlaying) break
      delay(300L)
    }
  }
  LaunchedEffect(currentPositionMs, videoState.subtitlesEnabled, videoState.transcriptLines, positionProvider == null) {
    if (positionProvider != null) return@LaunchedEffect
    liveCaption =
      if (videoState.subtitlesEnabled) videoState.activeCaptionAt(currentPositionMs) else null
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black)
        .onSizeChanged {
          screenWidthPx = it.width.toFloat().coerceAtLeast(1f)
          screenHeightPx = it.height.toFloat().coerceAtLeast(1f)
        },
  ) {
    // 1. Video surface (shares single ExoPlayer instance seamlessly)
    // Keep poster underneath fullscreen video (zero black flash before first rendered frame)
    if (!thumbnailUrl.isNullOrBlank()) {
      AsyncImage(
        model = thumbnailUrl,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
      )
    }
    val fsVideoAlpha =
      animateFloatAsState(
        targetValue = if (fsPlayer != null && videoState.isFirstFrameReady && !videoState.isAudioOnlyRescue) 1f else 0f,
        animationSpec = tween(220),
        label = "fullscreenVideoAlpha",
      )
    fsPlayer?.let { player ->
      AndroidView(
        factory = { ctx ->
          PlayerView(ctx).apply {
            useController = false
            subtitleView?.visibility = android.view.View.GONE
            setKeepContentOnPlayerReset(false)
            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
            resizeMode =
              if (videoState.zoomFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
              else AspectRatioFrameLayout.RESIZE_MODE_FIT
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            this.player = player
          }
        },
        update = { view ->
          if (view.player !== player) view.player = player
          val desired =
            if (videoState.zoomFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            else AspectRatioFrameLayout.RESIZE_MODE_FIT
          if (view.resizeMode != desired) view.resizeMode = desired
        },
        onRelease = { view ->
          view.player = null
        },
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = fsVideoAlpha.value },
      )
    }

    // 2. Gesture Layer (tap, double-tap cumulative seek, pinch zoom, horizontal scrub, brightness/volume)
    Box(
      modifier =
        Modifier.fillMaxSize()
          .pointerInput(isScreenLocked) {
            detectTapGestures(
              onTap = { controlsVisible = !controlsVisible },
              onDoubleTap = { offset ->
                if (isScreenLocked) return@detectTapGestures
                when {
                  offset.x < screenWidthPx * 0.45f -> {
                    onSeekBy(-PODCAST_SKIP_BACK_MS)
                    doubleTapAccumSec = (if (doubleTapAccumSec < 0) doubleTapAccumSec else 0) - 10
                    doubleTapFeedback = "${doubleTapAccumSec}s"
                  }
                  offset.x > screenWidthPx * 0.55f -> {
                    onSeekBy(PODCAST_SKIP_FORWARD_MS)
                    doubleTapAccumSec = (if (doubleTapAccumSec > 0) doubleTapAccumSec else 0) + 30
                    doubleTapFeedback = "+${doubleTapAccumSec}s"
                  }
                  else -> onTogglePlayPause()
                }
              },
            )
          }
          .pointerInput(isScreenLocked) {
            if (isScreenLocked) return@pointerInput
            detectTransformGestures { _, _, zoom, _ ->
              if (isSingleFingerDragActive) return@detectTransformGestures
              if (zoom > 1.20f && !videoState.zoomFill) {
                videoState.zoomFill = true
                zoomFeedback = "Zoom to Fill"
              } else if (zoom < 0.82f && videoState.zoomFill) {
                videoState.zoomFill = false
                zoomFeedback = "Fit Original"
              }
            }
          }
          .pointerInput(isScreenLocked, fsDensity, fsLayoutDirection) {
            if (isScreenLocked) return@pointerInput
            val lockMinPx = SwipeGesturePolicy.AXIS_LOCK_MIN_DP * fsDensity
            val edgePx = SwipeGesturePolicy.DOCK_EDGE_EXCLUSION_DP * fsDensity
            val topShadeGuardPx = 28f * fsDensity
            val exitDragThresholdPx = 72f * fsDensity
            val exitFlingDpPerSec = 650f
            val vRangePx = 240f * fsDensity
            val velocityTracker = VelocityTracker()

            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              val w = size.width.toFloat().coerceAtLeast(1f)
              val h = size.height.toFloat().coerceAtLeast(1f)
              // Yield Android edge back & notification shade pull
              if (down.position.x < edgePx || down.position.x > w - edgePx || down.position.y < topShadeGuardPx) {
                return@awaitEachGesture
              }

              val pointerId = down.id
              velocityTracker.resetTracking()
              velocityTracker.addPosition(down.uptimeMillis, down.position)
              var accumDx = 0f
              var accumDy = 0f
              var accumAbsX = 0f
              var accumAbsY = 0f
              // 0 = undecided, 1 = H-seek, 2 = V-brightness, 3 = V-volume, 4 = V-exit-fullscreen
              var mode = 0
              val startX = down.position.x
              val startY = down.position.y
              val gestureStartPos = effectivePositionProvider()
              val gestureDur = latestDur
              horizontalDragDeltaMs = 0L
              isHorizontalSeeking = false

              try {
                while (true) {
                  val event = awaitPointerEvent()
                  // Multi-touch pinch owns gesture: cancel any pending 1-finger drag
                  if (event.changes.count { it.pressed } > 1) {
                    isHorizontalSeeking = false
                    horizontalDragDeltaMs = 0L
                    isSingleFingerDragActive = false
                    return@awaitEachGesture
                  }
                  val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                  if (!change.pressed) {
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    break
                  }
                  val delta = change.positionChange()
                  if (delta.x == 0f && delta.y == 0f) continue
                  velocityTracker.addPosition(change.uptimeMillis, change.position)
                  accumDx += delta.x
                  accumDy += delta.y
                  accumAbsX += abs(delta.x)
                  accumAbsY += abs(delta.y)

                  if (mode == 0) {
                    if (accumAbsX < lockMinPx && accumAbsY < lockMinPx) continue
                    when {
                      accumAbsX >= accumAbsY * SwipeGesturePolicy.AXIS_LOCK_RATIO -> {
                        mode = 1
                        isSingleFingerDragActive = true
                        isHorizontalSeeking = true
                      }
                      accumAbsY >= accumAbsX * SwipeGesturePolicy.AXIS_LOCK_RATIO -> {
                        val inCenterStrip = startX in (w * 0.36f)..(w * 0.64f)
                        val inTopZone = startY < h * 0.24f && accumDy > 0f
                        mode =
                          when {
                            inCenterStrip || inTopZone -> 4
                            startX < w * 0.5f -> 2
                            else -> 3
                          }
                        isSingleFingerDragActive = true
                      }
                      else -> continue
                    }
                  }

                  change.consume()
                  when (mode) {
                    1 -> {
                      val logicalDx = SwipeGesturePolicy.applyRtl(delta.x, fsLayoutDirection)
                      val msPerPx = (90_000f / w).coerceIn(30f, 180f)
                      horizontalDragDeltaMs =
                        (horizontalDragDeltaMs + (logicalDx * msPerPx).toLong()).coerceIn(
                          -gestureStartPos,
                          (gestureDur - gestureStartPos).coerceAtLeast(0L),
                        )
                    }
                    2 -> if (window != null) {
                      val deltaFrac = -delta.y / vRangePx
                      val lp = window.attributes
                      val cur = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                      val next = (cur + deltaFrac).coerceIn(0.05f, 1.0f)
                      lp.screenBrightness = next
                      window.attributes = lp
                      hudIndicator = true to next
                    }
                    3 -> if (audioManager != null) {
                      val deltaFrac = -delta.y / vRangePx
                      val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                      val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                      val nextFrac = ((curVol.toFloat() / maxVol) + deltaFrac).coerceIn(0f, 1f)
                      audioManager.setStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        (nextFrac * maxVol).roundToInt().coerceIn(0, maxVol),
                        0,
                      )
                      hudIndicator = false to nextFrac
                    }
                    4 -> Unit // Exit evaluated on release
                  }
                }

                when (mode) {
                  1 -> if (horizontalDragDeltaMs != 0L) {
                    val target = (gestureStartPos + horizontalDragDeltaMs).coerceIn(0L, gestureDur)
                    latestOnSeekTo(target)
                  }
                  4 -> {
                    val vyDp = velocityTracker.calculateVelocity().y / fsDensity
                    if (accumDy >= exitDragThresholdPx || (accumDy >= lockMinPx * 2f && vyDp >= exitFlingDpPerSec)) {
                      onExitFullscreen()
                    }
                  }
                }
              } finally {
                isHorizontalSeeking = false
                horizontalDragDeltaMs = 0L
                isSingleFingerDragActive = false
                velocityTracker.resetTracking()
              }
            }
          },
    )

    // Live caption pill
    AnimatedVisibility(
      visible = !liveCaption.isNullOrBlank(),
      enter = fadeIn(tween(150)),
      exit = fadeOut(tween(150)),
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .padding(horizontal = 48.dp, vertical = if (controlsVisible && !isScreenLocked) 68.dp else 20.dp),
    ) {
      Surface(
        color = Color.Black.copy(alpha = subtitleBgAlpha),
        shape = RoundedCornerShape(8.dp),
      ) {
        Text(
          text = liveCaption.orEmpty(),
          color = Color.White,
          fontSize = subtitleSizeSp.sp,
          lineHeight = (subtitleSizeSp + 4f).sp,
          fontWeight = FontWeight.Medium,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
      }
    }

    // Horizontal scrub HUD
    AnimatedVisibility(
      visible = isHorizontalSeeking,
      enter = fadeIn(tween(120)),
      exit = fadeOut(tween(150)),
      modifier = Modifier.align(Alignment.Center),
    ) {
      val sign = if (horizontalDragDeltaMs >= 0L) "+" else ""
      Surface(color = Color.Black.copy(alpha = 0.78f), shape = RoundedCornerShape(12.dp)) {
        Text(
          text = "$sign${horizontalDragDeltaMs / 1000L}s  (${makeTimeString((effectivePositionProvider() + horizontalDragDeltaMs).coerceIn(0L, latestDur))})",
          color = Color.White,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }

    // Zoom feedback HUD
    AnimatedVisibility(
      visible = zoomFeedback != null,
      enter = scaleIn(initialScale = 0.90f) + fadeIn(tween(160)),
      exit = fadeOut(tween(200)),
      modifier = Modifier.align(Alignment.Center),
    ) {
      Surface(color = Color.Black.copy(alpha = 0.74f), shape = CircleShape) {
        Text(
          text = zoomFeedback.orEmpty(),
          color = Color.White,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }

    // Brightness / Volume HUD
    AnimatedVisibility(
      visible = hudIndicator != null,
      enter = scaleIn(initialScale = 0.90f) + fadeIn(tween(150)),
      exit = scaleOut(targetScale = 0.94f) + fadeOut(tween(180)),
      modifier = Modifier.align(Alignment.Center).padding(16.dp),
    ) {
      val (isBrightness, frac) = hudIndicator ?: (false to 0f)
      Surface(color = Color.Black.copy(alpha = 0.72f), shape = RoundedCornerShape(14.dp)) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector =
              if (isBrightness) Icons.Rounded.BrightnessHigh
              else Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = null,
            tint = PodcastAccentGreen,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = "${(frac * 100).roundToInt()}%",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }

    // Double-tap seek feedback badge
    AnimatedVisibility(
      visible = doubleTapFeedback != null,
      enter = scaleIn(initialScale = 0.86f) + fadeIn(tween(150)),
      exit = scaleOut(targetScale = 0.92f) + fadeOut(tween(180)),
      modifier =
        Modifier.align(
            if (doubleTapFeedback?.startsWith("-") == true) Alignment.CenterStart
            else Alignment.CenterEnd,
          )
          .padding(horizontal = 54.dp),
    ) {
      Surface(color = Color.Black.copy(alpha = 0.72f), shape = CircleShape) {
        Text(
          text = doubleTapFeedback.orEmpty(),
          color = PodcastAccentGreen,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
      }
    }

    if (videoState.isResolvingTracks) {
      CircularProgressIndicator(
        color = PodcastAccentGreen,
        strokeWidth = 3.dp,
        modifier = Modifier.size(40.dp).align(Alignment.Center),
      )
    }

    // 3. Exact Cadence Podcast Overlay Chrome
    AnimatedVisibility(
      visible = controlsVisible && !isInPip,
      enter = fadeIn(tween(220)),
      exit = fadeOut(tween(280)),
      modifier = Modifier.fillMaxSize(),
    ) {
      if (isScreenLocked) {
        Box(modifier = Modifier.fillMaxSize().padding(20.dp)) {
          Surface(
            color = Color.Black.copy(alpha = 0.56f),
            shape = CircleShape,
            modifier =
              Modifier.align(Alignment.BottomStart)
                .clip(CircleShape)
                .clickable { isScreenLocked = false },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.LockOpen,
                contentDescription = "Unlock screen",
                tint = Color.White,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = "Unlock",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      } else {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.verticalGradient(
                  listOf(
                    Color.Black.copy(alpha = 0.62f),
                    Color.Black.copy(alpha = 0.12f),
                    Color.Black.copy(alpha = 0.68f),
                  ),
                ),
              )
              .safeDrawingPadding()
              .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
          // Top bar (exact match to Cadence Podcast screenshot)
          Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              IconButton(onClick = onExitFullscreen) {
                Icon(
                  imageVector = Icons.Rounded.FullscreenExit,
                  contentDescription = "Exit fullscreen",
                  tint = Color.White,
                  modifier = Modifier.size(24.dp),
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = title,
                  color = Color.White,
                  fontSize = 14.5.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = showName,
                  color = Color.White.copy(alpha = 0.70f),
                  fontSize = 11.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              // Frosted Audio pill
              Surface(
                color = Color.White.copy(alpha = 0.14f),
                shape = CircleShape,
                modifier =
                  Modifier.height(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onSwitchToAudio),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.size(13.dp),
                  )
                  Text(
                    text = "Audio",
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }

              // Frosted Quality pill (e.g., 480p / 720p / Auto)
              Surface(
                color = Color.White.copy(alpha = 0.14f),
                shape = CircleShape,
                modifier =
                  Modifier.height(32.dp)
                    .clip(CircleShape)
                    .clickable { videoState.showQualityPickerSheet = true },
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 12.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = qualityLabel,
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }

              // Compact icon-only Chapters button (only if episode has chapters)
              if (chapters.isNotEmpty()) {
                Box(
                  modifier =
                    Modifier.size(36.dp)
                      .clip(CircleShape)
                      .background(Color.White.copy(alpha = 0.12f))
                      .clickable {
                        showOverflowMenu = false
                        showSubtitleStyleSheet = false
                        videoState.showChaptersSheet = true
                      },
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.List,
                    contentDescription = "Chapters",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }

              // Caption style toggle button
              Box(
                modifier =
                  Modifier.size(36.dp)
                    .clip(CircleShape)
                    .background(
                      if (showSubtitleStyleSheet || videoState.subtitlesEnabled)
                        PodcastAccentGreen.copy(alpha = 0.24f)
                      else Color.White.copy(alpha = 0.12f),
                    )
                    .clickable {
                      showOverflowMenu = false
                      showSubtitleStyleSheet = !showSubtitleStyleSheet
                    },
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Subtitles,
                  contentDescription = "Caption style",
                  tint =
                    if (showSubtitleStyleSheet || videoState.subtitlesEnabled) PodcastAccentGreen
                    else Color.White,
                  modifier = Modifier.size(17.dp),
                )
              }

              // Overflow button (PiP, Fit/Fill, Lock) — keeps fullscreen top bar uncluttered
              Box(
                modifier =
                  Modifier.size(36.dp)
                    .clip(CircleShape)
                    .background(
                      if (showOverflowMenu) Color.White.copy(alpha = 0.22f)
                      else Color.White.copy(alpha = 0.12f),
                    )
                    .clickable {
                      showSubtitleStyleSheet = false
                      showOverflowMenu = !showOverflowMenu
                    },
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.MoreVert,
                  contentDescription = "More controls",
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }

          // Compact overflow popover (PiP, Fit/Fill, Lock screen)
          if (showOverflowMenu) {
            Surface(
              color = Color.Black.copy(alpha = 0.88f),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.18f)),
              modifier = Modifier.align(Alignment.TopEnd).padding(top = 50.dp).width(210.dp),
            ) {
              Column(modifier = Modifier.padding(vertical = 6.dp)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clickable {
                          showOverflowMenu = false
                          enterVideoPip(activity)
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.PictureInPictureAlt,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = "Picture-in-picture",
                      color = Color.White,
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Medium,
                    )
                  }
                }
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clickable {
                        videoState.zoomFill = !videoState.zoomFill
                        zoomFeedback = if (videoState.zoomFill) "Zoom to Fill" else "Fit Original"
                        showOverflowMenu = false
                      }
                      .padding(horizontal = 14.dp, vertical = 11.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Icon(
                    imageVector = if (videoState.zoomFill) Icons.Rounded.FitScreen else Icons.Rounded.CropFree,
                    contentDescription = null,
                    tint = if (videoState.zoomFill) PodcastAccentGreen else Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = if (videoState.zoomFill) "Fit original" else "Zoom to fill",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                  )
                }
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clickable {
                        showOverflowMenu = false
                        isScreenLocked = true
                      }
                      .padding(horizontal = 14.dp, vertical = 11.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "Lock screen",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                  )
                }
              }
            }
          }

          // Caption style popover
          if (showSubtitleStyleSheet) {
            Surface(
              color = Color.Black.copy(alpha = 0.86f),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.2f)),
              modifier = Modifier.align(Alignment.TopEnd).padding(top = 52.dp).width(230.dp),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Show Captions",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                  echo.music.iad1tya.ui.component.EchoSwitch(
                    checked = videoState.subtitlesEnabled,
                    onCheckedChange = { videoState.toggleSubtitles() },
                  )
                }
                Text(
                  text = "Captions Size (${subtitleSizeSp.toInt()}sp)",
                  color = Color.White,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                )
                Slider(
                  value = subtitleSizeSp,
                  onValueChange = { subtitleSizeSp = it },
                  valueRange = 12f..24f,
                  colors =
                    SliderDefaults.colors(
                      thumbColor = PodcastAccentGreen,
                      activeTrackColor = PodcastAccentGreen,
                    ),
                )
                Text(
                  text = "Backdrop Opacity (${(subtitleBgAlpha * 100).toInt()}%)",
                  color = Color.White,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                )
                Slider(
                  value = subtitleBgAlpha,
                  onValueChange = { subtitleBgAlpha = it },
                  valueRange = 0f..0.9f,
                  colors =
                    SliderDefaults.colors(
                      thumbColor = PodcastAccentGreen,
                      activeTrackColor = PodcastAccentGreen,
                    ),
                )
              }
            }
          }

          // Center transport: -10s | Play/Pause translucent circle | +30s
          Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(36.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = { onSeekBy(-PODCAST_SKIP_BACK_MS) },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Replay10,
                contentDescription = "Back 10 seconds",
                tint = Color.White,
                modifier = Modifier.size(36.dp),
              )
            }
            Surface(
              color = Color.Black.copy(alpha = 0.55f),
              shape = CircleShape,
              modifier =
                Modifier.size(62.dp)
                  .clip(CircleShape)
                  .clickable(onClick = onTogglePlayPause),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (isPlaying) "Pause" else "Play",
                  tint = Color.White,
                  modifier = Modifier.size(38.dp),
                )
              }
            }
            IconButton(
              onClick = { onSeekBy(PODCAST_SKIP_FORWARD_MS) },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Forward30,
                contentDescription = "Forward 30 seconds",
                tint = Color.White,
                modifier = Modifier.size(36.dp),
              )
            }
          }

          // Minimal osho-player fullscreen scrubber with slim line, circle thumb & chapter row
          PodcastFullscreenScrubber(
            currentPositionMs = if (positionProvider == null) currentPositionMs else 0L,
            positionProvider = positionProvider,
            durationMs = durationMs.coerceAtLeast(1L),
            chapters = chapters,
            isScrubbing = isScrubbing,
            scrubFrac = scrubFrac,
            onScrubbingChange = { isScrubbing = it },
            onScrubFracChange = { scrubFrac = it },
            onSeek = { target ->
              onSeekTo(target)
              fsPlayer?.seekTo(target)
            },
            onOpenChapters = { videoState.showChaptersSheet = true },
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
          )
        }
      }
    }

    PodcastSubtitleToast(
      message = videoState.subtitleToastMessage,
      onDismissed = { videoState.subtitleToastMessage = null },
      modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
    )
  }
}

@OptIn(UnstableApi::class)
private fun buildUnifiedMediaSource(
  context: Context,
  option: VideoTrackOption,
  allTracks: List<VideoTrackOption> = emptyList(),
  useAbrDash: Boolean = true,
  includeAudio: Boolean = true,
): MediaSource {
  val dataSourceFactory = VideoStreamCache.buildVideoDataSourceFactory(context)
  val factory = DefaultMediaSourceFactory(dataSourceFactory)

  fun detectMime(url: String, explicitMime: String?, fallback: String?): String? {
    if (!explicitMime.isNullOrBlank()) return explicitMime
    val queryMime = runCatching { android.net.Uri.parse(url).getQueryParameter("mime") }.getOrNull()
    if (!queryMime.isNullOrBlank()) return queryMime.substringBefore(';').trim()
    val decoded = url.lowercase()
    return when {
      decoded.contains("m3u8") -> MimeTypes.APPLICATION_M3U8
      decoded.contains("video/webm") || decoded.contains("webm") -> MimeTypes.VIDEO_WEBM
      decoded.contains("audio/webm") || decoded.contains("opus") -> MimeTypes.AUDIO_OPUS
      decoded.contains("audio/mp4") || decoded.contains("m4a") -> MimeTypes.AUDIO_AAC
      decoded.contains("video/mp4") -> MimeTypes.VIDEO_MP4
      else -> fallback
    }
  }

  val dashTracks =
    if (useAbrDash) allTracks.filter { DashManifestBuilder.hasValidRanges(it) }
    else listOf(option).filter { DashManifestBuilder.hasValidRanges(it) }
  val mpdXml =
    if (dashTracks.isNotEmpty() && (!includeAudio || !option.audioUrl.isNullOrBlank())) {
      DashManifestBuilder.buildVideoOnlyMpdXml(
        videoTracks = dashTracks,
        durationMs = dashTracks.maxOfOrNull { it.durationMs } ?: option.durationMs,
      )
    } else {
      null
    }

  val videoSource: MediaSource =
    if (mpdXml != null) {
      val mpdUri = DashManifestBuilder.encodeHierarchicalMpdUri(mpdXml)
      DashMediaSource.Factory(dataSourceFactory)
        .createMediaSource(
          MediaItem.Builder()
            .setUri(mpdUri)
            .setMimeType(MimeTypes.APPLICATION_MPD)
            .build(),
        )
    } else {
      val videoMime = detectMime(option.videoUrl, option.videoMimeType, null)
      factory.createMediaSource(
        MediaItem.Builder()
          .setUri(option.videoUrl)
          .apply { if (!videoMime.isNullOrBlank()) setMimeType(videoMime) }
          .build(),
      )
    }

  val audioUrl = option.audioUrl
  if (!includeAudio || audioUrl.isNullOrBlank()) return videoSource

  val audioMime = detectMime(audioUrl, option.audioMimeType, null)
  val audioSource =
    factory.createMediaSource(
      MediaItem.Builder()
        .setUri(audioUrl)
        .apply { if (!audioMime.isNullOrBlank()) setMimeType(audioMime) }
        .build(),
    )

  return MergingMediaSource(videoSource, audioSource)
}

/**
 * Minimal fullscreen scrubber matching `osho-player`'s `FullscreenBottomScrubberBlock`:
 * - 3.5dp slim rounded track (expands smoothly to 5dp while scrubbing)
 * - Crisp 12dp white circular thumb (14dp while scrubbing) drawn on top
 * - Subtle spaced chapter gaps strictly inside track height (never a barcode)
 * - Floating scrub preview pill (timestamp + active chapter) while dragging
 * - Clean left-aligned active chapter title between elapsed and remaining timestamps
 */
@Composable
private fun PodcastFullscreenScrubber(
  currentPositionMs: Long,
  durationMs: Long,
  chapters: List<PodcastChapterItem>,
  isScrubbing: Boolean,
  scrubFrac: Float,
  onScrubbingChange: (Boolean) -> Unit,
  onScrubFracChange: (Float) -> Unit,
  onSeek: (Long) -> Unit,
  onOpenChapters: () -> Unit,
  modifier: Modifier = Modifier,
  positionProvider: (() -> Long)? = null,
) {
  val latestPosProvider by rememberUpdatedState(positionProvider ?: { currentPositionMs })
  var polledPosMs by remember { mutableLongStateOf(positionProvider?.invoke() ?: currentPositionMs) }
  LaunchedEffect(positionProvider != null, isScrubbing) {
    if (positionProvider == null || isScrubbing) return@LaunchedEffect
    while (true) {
      val next = latestPosProvider()
      if (next != polledPosMs) polledPosMs = next
      delay(250L)
    }
  }
  val effectivePosMs = if (positionProvider != null) polledPosMs else currentPositionMs
  val safeDur = durationMs.coerceAtLeast(1L)
  val activeFrac =
    if (isScrubbing) scrubFrac.coerceIn(0f, 1f)
    else (effectivePosMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
  val displayPosMs = (activeFrac * safeDur).toLong().coerceIn(0L, safeDur)
  val activeChapterIdx =
    remember(chapters, displayPosMs) { findActiveChapterIndex(chapters, displayPosMs) }
  val activeChapter = chapters.getOrNull(activeChapterIdx)

  val rawChapterBreaks =
    remember(chapters, safeDur) {
      if (chapters.size > 1 && safeDur > 0L) {
        chapters.drop(1).map { (it.startMs.toFloat() / safeDur.toFloat()).coerceIn(0.01f, 0.99f) }
      } else {
        emptyList()
      }
    }

  val animatedTrackH by
    animateDpAsState(
      targetValue = if (isScrubbing) 5.dp else 3.5.dp,
      animationSpec = tween(140),
      label = "fs_track_h",
    )
  val animatedThumbSize by
    animateDpAsState(
      targetValue = if (isScrubbing) 14.dp else 12.dp,
      animationSpec = tween(140),
      label = "fs_thumb_sz",
    )

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    // Floating scrub tooltip pill while dragging
    AnimatedVisibility(
      visible = isScrubbing,
      enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.92f),
      exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.92f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
          color = Color.Black.copy(alpha = 0.82f),
          shape = CircleShape,
          border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.28f)),
        ) {
          Text(
            text =
              buildString {
                append(makeTimeString(displayPosMs))
                if (activeChapter != null && chapters.size > 1) {
                  append(" • ")
                  append(activeChapter.title)
                }
              },
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          )
        }
      }
    }

    var barW by remember { mutableFloatStateOf(1f) }
    val thumbSizePx = with(LocalDensity.current) { animatedThumbSize.toPx() }
    val gapPx = with(LocalDensity.current) { 2.dp.toPx() }
    val minSpacingPx = with(LocalDensity.current) { 20.dp.toPx() }
    val edgeMarginPx = with(LocalDensity.current) { 8.dp.toPx() }

    val scrubberRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(48.dp)
          .cadenceSystemGestureExclusion()
          .onSizeChanged { barW = it.width.toFloat().coerceAtLeast(1f) }
          .semantics(mergeDescendants = true) {
            progressBarRangeInfo = ProgressBarRangeInfo(activeFrac, 0f..1f)
            setProgress { frac ->
              onSeek((frac.coerceIn(0f, 1f) * safeDur).toLong())
              true
            }
          }
          .pointerInput(safeDur, scrubberRtl) {
            detectTapGestures { offset ->
              val rawF = (offset.x / barW).coerceIn(0f, 1f)
              val f = if (scrubberRtl) 1f - rawF else rawF
              onSeek((f * safeDur).toLong())
            }
          }
          .pointerInput(safeDur, scrubberRtl) {
            var latestDragFrac = 0f
            detectHorizontalDragGestures(
              onDragStart = { offset ->
                onScrubbingChange(true)
                val rawF = (offset.x / barW).coerceIn(0f, 1f)
                latestDragFrac = if (scrubberRtl) 1f - rawF else rawF
                onScrubFracChange(latestDragFrac)
              },
              onHorizontalDrag = { change, _ ->
                change.consume()
                val rawF = (change.position.x / barW).coerceIn(0f, 1f)
                latestDragFrac = if (scrubberRtl) 1f - rawF else rawF
                onScrubFracChange(latestDragFrac)
              },
              onDragEnd = {
                onSeek((latestDragFrac * safeDur).toLong())
                onScrubbingChange(false)
              },
              onDragCancel = { onScrubbingChange(false) },
            )
          },
      contentAlignment = Alignment.CenterStart,
    ) {
      Canvas(modifier = Modifier.fillMaxWidth().height(animatedTrackH)) {
        val h = size.height
        val cornerPx = h / 2f
        val visibleBreaks =
          filterSpacedChapterBreaks(
            rawFractions = rawChapterBreaks,
            trackWidthPx = size.width,
            minSpacingPx = minSpacingPx,
            edgeMarginPx = edgeMarginPx,
          )
        if (visibleBreaks.isEmpty()) {
          val radius = CornerRadius(cornerPx, cornerPx)
          drawRoundRect(
            color = Color.White.copy(alpha = 0.24f),
            size = Size(size.width, h),
            cornerRadius = radius,
          )
          val fillW = (size.width * activeFrac).coerceAtLeast(0f)
          if (fillW > 0.5f) {
            drawRoundRect(
              color = Color.White,
              size = Size(fillW, h),
              cornerRadius = CornerRadius(minOf(cornerPx, fillW / 2f), cornerPx),
            )
          }
        } else {
          val halfGap = gapPx / 2f
          val activeEndX = size.width * activeFrac
          var segStart = 0f
          val boundaries = visibleBreaks.map { it * size.width } + size.width
          for ((idx, boundaryX) in boundaries.withIndex()) {
            val segEnd = if (idx == boundaries.lastIndex) size.width else (boundaryX - halfGap)
            val segW = (segEnd - segStart).coerceAtLeast(0f)
            if (segW > 0.5f) {
              val radius = CornerRadius(minOf(cornerPx, segW / 2f), cornerPx)
              drawRoundRect(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = Offset(segStart, 0f),
                size = Size(segW, h),
                cornerRadius = radius,
              )
              val clippedRight = minOf(segEnd, activeEndX)
              if (clippedRight > segStart) {
                clipRect(left = segStart, top = -1f, right = clippedRight, bottom = h + 1f) {
                  drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(segStart, 0f),
                    size = Size(segW, h),
                    cornerRadius = radius,
                  )
                }
              }
            }
            segStart = boundaryX + halfGap
          }
        }
      }

      // Crisp circular thumb always drawn on top of track segments
      Box(
        modifier =
          Modifier.graphicsLayer {
              translationX = ((barW - thumbSizePx) * activeFrac).coerceAtLeast(0f)
            }
            .size(animatedThumbSize)
            .clip(CircleShape)
            .background(Color.White),
      )
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
    ) {
      Text(
        text = makeTimeString(displayPosMs),
        color = Color.White,
        fontSize = 12.sp,
        style = TextStyle(fontFeatureSettings = "tnum"),
        maxLines = 1,
      )
      if (activeChapter != null && chapters.size > 1) {
        Spacer(Modifier.width(10.dp))
        Text(
          text = "Ch. ${activeChapterIdx + 1} • ${activeChapter.title}",
          color = Color.White.copy(alpha = 0.78f),
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
          textAlign = TextAlign.Start,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier =
            Modifier.weight(1f)
              .clip(RoundedCornerShape(4.dp))
              .clickable(onClick = onOpenChapters),
        )
        Spacer(Modifier.width(10.dp))
      } else {
        Spacer(Modifier.weight(1f))
      }
      Text(
        text = formatRemaining(safeDur - displayPosMs),
        color = Color.White.copy(alpha = 0.72f),
        fontSize = 12.sp,
        style = TextStyle(fontFeatureSettings = "tnum"),
        maxLines = 1,
      )
    }
  }
}

@OptIn(UnstableApi::class)
private fun acquireOrReuseSharedVideoPlayer(
  context: Context,
  videoId: String,
  activeTrack: VideoTrackOption,
  allTracks: List<VideoTrackOption>,
  videoState: PodcastVideoUiState,
  hasDashAbr: Boolean,
  startPosMs: Long,
  playbackSpeed: Float,
  isPlaying: Boolean,
  failedTrackUrls: MutableSet<String>,
  failedItagExpiryMs: MutableMap<Int, Long> = mutableMapOf(),
  failedHeights: MutableSet<Int> = mutableSetOf(),
  onFatalFallback: () -> Unit,
): Pair<ExoPlayer, DefaultTrackSelector> {
  val existingPlayer = PodcastVideoSession.sharedPlayer
  val existingSelector = PodcastVideoSession.sharedTrackSelector
  if (
    existingPlayer != null &&
      existingSelector != null &&
      PodcastVideoSession.canReusePlayer(videoId, activeTrack.videoUrl, hasDashAbr)
  ) {
    return existingPlayer to existingSelector
  }

  // Tear down any previous player cleanly before creating a replacement
  if (existingPlayer != null) {
    PodcastVideoSession.sharedListener?.let { existingPlayer.removeListener(it) }
    existingPlayer.release()
  }

  val trackSelector =
    VideoStreamCache.buildAdaptiveTrackSelector(context).apply {
      val (netClass, downstreamKbps) = AdaptiveAbrPolicy.classifyNetwork(context)
      val estBps =
        VideoStreamCache.currentEstimatedBitrateBps(context)
          .takeIf { it > 0L }
          ?: AdaptiveAbrPolicy.estimateInitialBitrateBps(netClass, 0L, downstreamKbps)
      val shortSide =
        minOf(
          context.resources.displayMetrics.widthPixels,
          context.resources.displayMetrics.heightPixels,
        )
      if (videoState.qualityPreference != "Auto") {
        val targetH =
          (allTracks.firstOrNull { it.label == videoState.qualityPreference }?.height
            ?: activeTrack.height).coerceAtLeast(240)
        parameters =
          buildUponParameters()
            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
            .setMaxVideoSize(Int.MAX_VALUE, targetH)
            .build()
      } else {
        val portraitMaxH =
          when (netClass) {
            AdaptiveAbrPolicy.NetworkClass.DATA_SAVER -> 360
            AdaptiveAbrPolicy.NetworkClass.CELLULAR_SLOW -> 480
            else -> 720
          }
        val maxAutoH =
          if (videoState.isManualFullscreen) {
            AdaptiveAbrPolicy.computeAutoMaxVideoHeight(netClass, shortSide)
          } else {
            portraitMaxH
          }
        val startupCapH =
          if (videoState.isManualFullscreen) {
            AdaptiveAbrPolicy.selectStartupMaxHeight(netClass, estBps, maxAutoH)
          } else {
            AdaptiveAbrPolicy.selectStartupMaxHeight(netClass, estBps, maxAutoH).coerceAtMost(480)
          }
        parameters =
          buildUponParameters()
            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, true)
            .setMaxVideoSize(Int.MAX_VALUE, maxAutoH)
            .setViewportSize(Int.MAX_VALUE, startupCapH, true)
            .build()
      }
    }

  val appContext = context.applicationContext
  val player =
    ExoPlayer.Builder(appContext)
      .setTrackSelector(trackSelector)
      .setBandwidthMeter(VideoStreamCache.getBandwidthMeter(context))
      .setLoadControl(VideoStreamCache.buildVideoLoadControl())
      .build()
      .apply {
        // Single-Audio Lock: video player is strictly video-only & permanently muted (0f).
        // MusicService plays the ONLY audible audio stream across inline, fullscreen & background.
        volume = 0f
        setMediaSource(
          buildUnifiedMediaSource(
            context = context,
            option = activeTrack,
            allTracks = allTracks,
            useAbrDash = hasDashAbr || videoState.qualityPreference == "Auto",
            includeAudio = false,
          ),
        )
        prepare()
        seekTo(startPosMs.coerceAtLeast(0L))
        setPlaybackSpeed(playbackSpeed)
        playWhenReady = isPlaying
      }

  val listener =
    object : Player.Listener {
      override fun onRenderedFirstFrame() {
        val sz = player.videoSize
        if (sz.width > 0 && sz.height > 0) {
          videoState.resolveError = null
          videoState.isFirstFrameReady = true
          PodcastVideoSession.onSyncAudioMute?.invoke(false)
        }
      }

      override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
        if (videoSize.height > 0) {
          videoState.activeVideoHeight = videoSize.height
        }
      }

      override fun onPlayerError(error: PlaybackException) {
        timber.log.Timber.tag("SharedVideo").w(error, "Video playback failed for ${activeTrack.label} (itag=${activeTrack.itag})")
        failedTrackUrls.add(activeTrack.videoUrl)
        val now = System.currentTimeMillis()
        if (activeTrack.itag > 0) {
          failedItagExpiryMs[activeTrack.itag] = now + AdaptiveAbrPolicy.TRACK_EXCLUSION_MS
        }
        if (activeTrack.height in 1..360) {
          failedHeights.add(activeTrack.height)
        }
        failedItagExpiryMs.entries.removeAll { it.value <= now }
        videoState.isFirstFrameReady = false
        PodcastVideoSession.onSyncAudioMute?.invoke(false)

        val candidates = videoState.tracks.filter { it.videoUrl !in failedTrackUrls }
        val activeExcludedItags = failedItagExpiryMs.keys.toSet()
        val isVp9OrWebm =
          (activeTrack.videoMimeType ?: "").contains("webm", ignoreCase = true) ||
            (activeTrack.codecs ?: "").startsWith("vp", ignoreCase = true)
        val retryPool =
          AdaptiveAbrPolicy.filterRetryVideoTracks(
            videoTracks = candidates,
            excludedItags = activeExcludedItags,
            preferH264Only = isVp9OrWebm,
            include240p = false,
          )
        val minHealthyHeight = AdaptiveAbrPolicy.computeRetryMinHeight(retryPool, failedHeights)
        val nextFallback =
          retryPool
            .filter { minHealthyHeight <= 0 || it.height >= minHealthyHeight }
            .ifEmpty { retryPool }
            .sortedWith(
              compareByDescending<VideoTrackOption> { it.isMuxed }
                .thenBy { kotlin.math.abs(it.height - 480) },
            )
            .firstOrNull()
        if (nextFallback != null) {
          videoState.selectedTrack = nextFallback
        } else {
          echo.music.iad1tya.utils.SilentFailureReporter.reportNonFatal(
            context = context,
            throwable = error,
            summary = "Podcast video fatal fallback failed (${activeTrack.label}, itag=${activeTrack.itag})",
          )
          onFatalFallback()
        }
      }
    }

  player.addListener(listener)
  PodcastVideoSession.sharedPlayer = player
  PodcastVideoSession.sharedTrackSelector = trackSelector
  PodcastVideoSession.sharedListener = listener
  PodcastVideoSession.attachedVideoId = videoId
  PodcastVideoSession.attachedTrackUrl = activeTrack.videoUrl
  return player to trackSelector
}
