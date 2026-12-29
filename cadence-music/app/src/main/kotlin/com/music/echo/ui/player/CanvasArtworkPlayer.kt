package echo.music.iad1tya.ui.player

import echo.music.iad1tya.utils.DiagnosticKind
import echo.music.iad1tya.utils.DiagnosticSeverity
import echo.music.iad1tya.utils.SilentFailureReporter

import android.graphics.Matrix
import android.view.TextureView
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.music.innertube.YouTube
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.utils.DevicePerformanceGovernor
import okhttp3.OkHttpClient

private fun updateTextureTransform(
  textureView: TextureView,
  viewWidth: Int,
  viewHeight: Int,
  videoWidth: Int,
  videoHeight: Int,
) {
  if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return

  val viewRatio = viewWidth.toFloat() / viewHeight
  val videoRatio = videoWidth.toFloat() / videoHeight

  var scaleX = 1f
  var scaleY = 1f

  if (viewRatio > videoRatio) {
    scaleY = viewRatio / videoRatio
  } else {
    scaleX = videoRatio / viewRatio
  }

  // Cinematic letterbox cropping:
  // Many 16:9 YouTube music videos have 2.35:1 or 2.39:1 letterbox bars.
  // 16/9 = 1.78, active 2.35:1 picture height = 16 / 2.35 = 6.8 vs 9 -> 9 / 6.8 = 1.32x.
  // Zooming by 1.32x crops those bars away completely while keeping the central subject focused.
  val letterboxCrop = if (videoRatio > 1.2f) 1.32f else 1.0f
  scaleX *= letterboxCrop
  scaleY *= letterboxCrop

  reusableTextureMatrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
  textureView.setTransform(reusableTextureMatrix)
}

private val reusableTextureMatrix = Matrix()

@Composable
fun CanvasArtworkPlayer(
  primaryUrl: String?,
  fallbackUrl: String?,
  isPlaying: Boolean,
  clipStartMs: Long? = null,
  clipEndMs: Long? = null,
  onReadyChanged: ((Boolean) -> Unit)? = null,
  onFailed: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val primary = primaryUrl?.takeIf { it.isNotBlank() }
  val fallback = fallbackUrl?.takeIf { it.isNotBlank() }
  val initial = primary ?: fallback ?: return
  var currentUrl by remember(initial) { mutableStateOf(initial) }
  var isVideoReady by remember(initial) { mutableStateOf(false) }
  var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
  var currentVideoWidth by remember { mutableIntStateOf(0) }
  var currentVideoHeight by remember { mutableIntStateOf(0) }

  val perfState by DevicePerformanceGovernor.state.collectAsStateWithLifecycle()
  val lifecycleOwner = LocalLifecycleOwner.current
  var isLifecycleStarted by
    remember(lifecycleOwner) {
      mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> isLifecycleStarted = true
        Lifecycle.Event.ON_STOP -> isLifecycleStarted = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val budget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
  val shouldPlay = isPlaying && isLifecycleStarted && budget.allowCanvas && !budget.isReducedMotion

  val okHttpClient = CanvasPlayerPool.sharedOkHttpClient
  val downloadUtil = echo.music.iad1tya.LocalDownloadUtil.current
  var canvasCache by
    remember { mutableStateOf(echo.music.iad1tya.playback.OfflineCanvasCache.peek()) }
  LaunchedEffect(context, downloadUtil) {
    if (canvasCache == null) {
      canvasCache =
        echo.music.iad1tya.playback.OfflineCanvasCache.getAsync(
          context,
          downloadUtil.databaseProvider,
        )
    }
  }
  val mediaSourceFactory =
    remember(okHttpClient, canvasCache) {
      val upstreamFactory =
        DefaultDataSource.Factory(
          context,
          OkHttpDataSource.Factory(okHttpClient),
        )
      val localCache = canvasCache
      val dataSourceFactory =
        if (localCache != null) {
          CacheDataSource.Factory()
            .setCache(localCache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .apply {
              if (!echo.music.iad1tya.playback.OfflineCanvasCache.shouldWriteToCache(context)) {
                setCacheWriteDataSinkFactory(null)
              }
            }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        } else {
          upstreamFactory
        }
      DefaultMediaSourceFactory(dataSourceFactory)
    }
  val exoPlayer = remember {
    ExoPlayer.Builder(context)
      .setMediaSourceFactory(mediaSourceFactory)
      .setLoadControl(CanvasPlayerPool.createCanvasLoadControl())
      .build()
      .apply {
        trackSelectionParameters =
          trackSelectionParameters
            .buildUpon()
            .setMaxVideoSize(720, 1280)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            .build()
        setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build(),
          false,
        )
        videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
        volume = 0f
        repeatMode = Player.REPEAT_MODE_ONE
        playWhenReady = shouldPlay
      }
  }

  LaunchedEffect(shouldPlay, perfState.allowCanvas, isLifecycleStarted) {
    if (!perfState.allowCanvas || !isLifecycleStarted) {
      exoPlayer.playWhenReady = false
      if (!perfState.allowCanvas) {
        isVideoReady = false
        onReadyChanged?.invoke(false)
        exoPlayer.stop()
      }
    } else if (exoPlayer.playWhenReady != shouldPlay) {
      exoPlayer.playWhenReady = shouldPlay
    }
  }

  DisposableEffect(exoPlayer) {
    val trimListener: () -> Unit = {
      exoPlayer.playWhenReady = false
      isVideoReady = false
      onReadyChanged?.invoke(false)
      exoPlayer.stop()
    }
    DevicePerformanceGovernor.registerTrimListener(trimListener)
    onDispose { DevicePerformanceGovernor.unregisterTrimListener(trimListener) }
  }

  DisposableEffect(exoPlayer, primary, fallback) {
    val listener =
      object : Player.Listener {
        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
          val next =
            when (currentUrl) {
              primary -> fallback
              else -> null
            }
          if (!next.isNullOrBlank()) {
            currentUrl = next
            isVideoReady = false
            onReadyChanged?.invoke(false)
          } else {
            isVideoReady = false
            onReadyChanged?.invoke(false)
            SilentFailureReporter.reportNonFatal(
              context = context,
              throwable = error,
              kind = DiagnosticKind.SILENT_ANOMALY,
              severity = DiagnosticSeverity.WARN,
              summary = "Canvas playback failed: code=${error.errorCodeName}",
            )
            onFailed?.invoke()
          }
        }

        override fun onRenderedFirstFrame() {
          isVideoReady = true
          onReadyChanged?.invoke(true)
        }

        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
          if (videoSize.width > 0 && videoSize.height > 0) {
            currentVideoWidth = videoSize.width
            currentVideoHeight = videoSize.height
            textureViewRef?.let { tv ->
              updateTextureTransform(tv, tv.width, tv.height, videoSize.width, videoSize.height)
            }
          }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0)
            exoPlayer.play()
          }
        }
      }
    exoPlayer.addListener(listener)
    onDispose { exoPlayer.removeListener(listener) }
  }

  LaunchedEffect(currentUrl, exoPlayer, clipStartMs, clipEndMs) {
    val normalized = currentUrl.trim()
    val mimeType =
      when {
        normalized.contains("googlevideo.com", ignoreCase = true) ||
          normalized.contains("mime=video", ignoreCase = true) ||
          normalized.contains(".mp4", ignoreCase = true) ||
          normalized.contains("canvaz.scdn.co", ignoreCase = true) -> MimeTypes.VIDEO_MP4
        normalized.contains(".m3u8", ignoreCase = true) ||
          normalized.contains("apple.com", ignoreCase = true) ||
          normalized.contains("music.apple", ignoreCase = true) -> MimeTypes.APPLICATION_M3U8
        else -> null
      }

    val mediaItemBuilder = MediaItem.Builder().setUri(normalized)
    if (mimeType != null) mediaItemBuilder.setMimeType(mimeType)
    if (clipStartMs != null && clipEndMs != null && clipEndMs > clipStartMs) {
      mediaItemBuilder.setClippingConfiguration(
        MediaItem.ClippingConfiguration.Builder()
          .setStartPositionMs(clipStartMs)
          .setEndPositionMs(clipEndMs)
          .setStartsAtKeyFrame(true)
          .build(),
      )
    }
    val mediaItem = mediaItemBuilder.build()

    // Start immediately on disk cache hits; brief stagger only for cold network streams.
    val isDiskCached = echo.music.iad1tya.playback.OfflineCanvasCache.isCached(normalized)
    if (!isDiskCached) {
      kotlinx.coroutines.delay(120L)
    }
    if (!DevicePerformanceGovernor.state.value.allowCanvas || !isLifecycleStarted) {
      onReadyChanged?.invoke(false)
      return@LaunchedEffect
    }
    exoPlayer.stop()
    isVideoReady = false
    onReadyChanged?.invoke(false)
    exoPlayer.setMediaItem(mediaItem)
    // Always prepare frame 0 even when paused so Canvas displays immediately behind controls.
    exoPlayer.prepare()
    exoPlayer.playWhenReady = shouldPlay
  }

  DisposableEffect(exoPlayer) {
    onDispose {
      onReadyChanged?.invoke(false)
      textureViewRef?.let { tv ->
        exoPlayer.clearVideoTextureView(tv)
      }
      CanvasPlayerPool.releaseDeferred(exoPlayer)
    }
  }

  val alpha by
    animateFloatAsState(
      targetValue = if (isVideoReady) 1f else 0f,
      animationSpec = tween(durationMillis = 300),
      label = "canvasAlpha",
    )

  AndroidView(
    factory = { viewContext ->
      FrameLayout(viewContext).apply {
        layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        clipChildren = true

        val textureView =
          TextureView(viewContext).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
              val w = right - left
              val h = bottom - top
              updateTextureTransform(this, w, h, currentVideoWidth, currentVideoHeight)
            }
          }
        addView(textureView)
        textureViewRef = textureView
        exoPlayer.setVideoTextureView(textureView)
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
      }
    },
    update = { _ ->
      textureViewRef?.let { tv ->
        updateTextureTransform(tv, tv.width, tv.height, currentVideoWidth, currentVideoHeight)
      }
    },
    onRelease = { container ->
      textureViewRef?.let { tv ->
        exoPlayer.clearVideoTextureView(tv)
      }
      for (i in 0 until container.childCount) {
        val child = container.getChildAt(i)
        if (child is TextureView) {
          exoPlayer.clearVideoTextureView(child)
        }
      }
      textureViewRef = null
    },
    modifier = modifier.graphicsLayer { this.alpha = alpha },
  )
}

/**
 * Attaches a TextureView directly to a warmed ExoPlayer from [CanvasPlayerPool]
 * with zero player creation lag during horizontal Canvas swiping.
 */
@Composable
fun CanvasPooledTextureView(
  exoPlayer: ExoPlayer,
  isReady: Boolean,
  modifier: Modifier = Modifier,
) {
  var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
  var videoWidth by remember(exoPlayer) { mutableIntStateOf(exoPlayer.videoSize.width) }
  var videoHeight by remember(exoPlayer) { mutableIntStateOf(exoPlayer.videoSize.height) }

  DisposableEffect(exoPlayer) {
    val listener =
      object : Player.Listener {
        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
          if (videoSize.width > 0 && videoSize.height > 0) {
            videoWidth = videoSize.width
            videoHeight = videoSize.height
            textureViewRef?.let { tv ->
              updateTextureTransform(tv, tv.width, tv.height, videoWidth, videoHeight)
            }
          }
        }
      }
    exoPlayer.addListener(listener)
    onDispose {
      exoPlayer.removeListener(listener)
      textureViewRef?.let { tv ->
        exoPlayer.clearVideoTextureView(tv)
      }
    }
  }

  val alpha by
    animateFloatAsState(
      targetValue = if (isReady) 1f else 0f,
      animationSpec = tween(durationMillis = 220),
      label = "pooledCanvasAlpha",
    )

  AndroidView(
    factory = { viewContext ->
      FrameLayout(viewContext).apply {
        layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        clipChildren = true
        val textureView =
          TextureView(viewContext).apply {
            layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
              updateTextureTransform(this, right - left, bottom - top, videoWidth, videoHeight)
            }
          }
        addView(textureView)
        textureViewRef = textureView
        exoPlayer.setVideoTextureView(textureView)
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
      }
    },
    update = { container ->
      textureViewRef?.let { tv ->
        if (container.tag !== exoPlayer) {
          container.tag = exoPlayer
          exoPlayer.setVideoTextureView(tv)
        }
        updateTextureTransform(tv, tv.width, tv.height, videoWidth, videoHeight)
      }
    },
    onRelease = { container ->
      textureViewRef?.let { tv ->
        exoPlayer.clearVideoTextureView(tv)
      }
      for (i in 0 until container.childCount) {
        val child = container.getChildAt(i)
        if (child is TextureView) {
          exoPlayer.clearVideoTextureView(child)
        }
      }
      container.tag = null
      textureViewRef = null
    },
    modifier = modifier.graphicsLayer { this.alpha = alpha },
  )
}
