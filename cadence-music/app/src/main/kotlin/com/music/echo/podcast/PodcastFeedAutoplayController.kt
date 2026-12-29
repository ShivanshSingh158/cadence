package echo.music.iad1tya.podcast

import android.content.Context
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import timber.log.Timber

/**
 * Single shared ExoPlayer controller for inline Spotify-style podcast video preview autoplay.
 *
 * Design guarantees:
 * - At most ONE ExoPlayer instance exists for the entire feed.
 * - Uses lightweight 360p-480p muxed MP4 streams with an in-memory LRU cache.
 * - Never steals audio focus while muted so background music keeps playing uninterrupted.
 * - Cancels in-flight stream resolution immediately when the user scrolls away.
 * - Exposes [currentPositionMs] so tapping the card hands off seamlessly to full video playback.
 */
@OptIn(UnstableApi::class)
class PodcastFeedAutoplayController(
  private val context: Context,
  private val onRequestPauseMainPlayer: () -> Unit = {},
  private val onRequestResumeMainPlayer: () -> Unit = {},
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var resolveJob: Job? = null

  /** Lightweight handoff snapshot passed on tap so full video never re-resolves streams. */
  data class PreviewHandoff(
    val videoId: String,
    val positionMs: Long,
    val formatBundle: echo.music.iad1tya.videohub.VideoFormatBundle?,
  )

  private val okHttpClient: OkHttpClient
    get() = VideoStreamCache.httpClient

  private var exoPlayer: ExoPlayer? = null

  private val _activeVideoId = MutableStateFlow<String?>(null)
  val activeVideoId: StateFlow<String?> = _activeVideoId.asStateFlow()

  private val _isMuted = MutableStateFlow(true)
  val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

  private val _isFirstFrameRendered = MutableStateFlow(false)
  val isFirstFrameRendered: StateFlow<Boolean> = _isFirstFrameRendered.asStateFlow()

  private val _isBuffering = MutableStateFlow(false)
  val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

  private val _autoplayEnabled = MutableStateFlow(loadAutoplayMode(context) != AUTOPLAY_OFF)
  val autoplayEnabled: StateFlow<Boolean> = _autoplayEnabled.asStateFlow()

  private val _autoplayMode = MutableStateFlow(loadAutoplayMode(context))
  val autoplayMode: StateFlow<Int> = _autoplayMode.asStateFlow()

  private var hasRetriedCurrentPreview = false
  private val failedPreviewItags = mutableSetOf<Int>()
  private var currentPreviewTrack: VideoTrackOption? = null

  private val playerListener =
    object : Player.Listener {
      override fun onRenderedFirstFrame() {
        val videoSize = exoPlayer?.videoSize
        if (videoSize != null && videoSize.height > 0 && videoSize.width > 0) {
          _isFirstFrameRendered.value = true
        }
      }

      override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
        if (videoSize.height > 0 && videoSize.width > 0 && exoPlayer?.playbackState == Player.STATE_READY) {
          _isFirstFrameRendered.value = true
        }
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        _isBuffering.value = playbackState == Player.STATE_BUFFERING
        if (playbackState == Player.STATE_READY) {
          val vs = exoPlayer?.videoSize
          if (vs != null && vs.height > 0 && vs.width > 0) {
            _isFirstFrameRendered.value = true
          }
        }
      }

      override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
        val vid = _activeVideoId.value
        Timber.tag(TAG).w(error, "Preview autoplay error for $vid")
        _isFirstFrameRendered.value = false
        if (vid != null && !hasRetriedCurrentPreview) {
          hasRetriedCurrentPreview = true
          currentPreviewTrack?.itag?.takeIf { it > 0 }?.let { failedPreviewItags.add(it) }
          val resumeAt = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
          resolveJob?.cancel()
          resolveJob =
            scope.launch {
              val fallbackLadder =
                PodcastVideoProvider.resolveRecoveryVideoTracks(
                  videoId = vid,
                  context = context,
                  excludedItags = failedPreviewItags.toSet(),
                  preferH264Only = true,
                )
              val fallback =
                fallbackLadder.firstOrNull { it.isMuxed && it.height in 360..480 }
                  ?: fallbackLadder.firstOrNull { it.isMuxed }
                  ?: fallbackLadder.firstOrNull()
              if (_activeVideoId.value != vid || fallback == null) {
                _isBuffering.value = false
                return@launch
              }
              currentPreviewTrack = fallback
              val p = ensurePlayer()
              p.setMediaSource(buildMediaSource(fallback))
              if (resumeAt > 0L) p.seekTo(resumeAt)
              p.volume = if (_isMuted.value) 0f else 1f
              p.prepare()
              p.playWhenReady = true
            }
        } else {
          _isBuffering.value = false
        }
      }
    }

  val player: ExoPlayer?
    get() = exoPlayer

  private fun ensurePlayer(): ExoPlayer {
    exoPlayer?.let { return it }
    val attrs =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()
    return ExoPlayer.Builder(context)
      .setLoadControl(VideoStreamCache.buildVideoLoadControl())
      .setBandwidthMeter(VideoStreamCache.getBandwidthMeter(context))
      .setAudioAttributes(attrs, /* handleAudioFocus = */ false)
      .build()
      .apply {
        repeatMode = Player.REPEAT_MODE_ONE
        volume = if (_isMuted.value) 0f else 1f
        playWhenReady = true
        addListener(playerListener)
        exoPlayer = this
      }
  }

  private var isFastScrolling = false

  fun onScrollStateChanged(isScrollingFast: Boolean) {
    if (isFastScrolling == isScrollingFast) return
    isFastScrolling = isScrollingFast
    if (isScrollingFast) {
      resolveJob?.cancel()
      exoPlayer?.playWhenReady = false
    } else if (_activeVideoId.value != null && canAutoplayRightNow()) {
      exoPlayer?.playWhenReady = true
    }
  }

  fun canAutoplayRightNow(): Boolean {
    if (!echo.music.iad1tya.utils.DevicePerformanceGovernor.state.value.allowCanvas) return false
    val powerSave =
      runCatching {
        context.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true
      }.getOrDefault(false)
    if (powerSave) return false
    val (netClass, _) = AdaptiveAbrPolicy.classifyNetwork(context)
    if (netClass == AdaptiveAbrPolicy.NetworkClass.DATA_SAVER) return false
    return when (_autoplayMode.value) {
      AUTOPLAY_OFF -> false
      AUTOPLAY_WIFI_ONLY -> netClass == AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED
      else -> true // AUTOPLAY_ALWAYS: Wi-Fi + cellular (respecting Data Saver above!)
    }
  }

  fun setAutoplayMode(mode: Int) {
    val cleanMode = mode.coerceIn(AUTOPLAY_OFF, AUTOPLAY_ALWAYS)
    _autoplayMode.value = cleanMode
    _autoplayEnabled.value = cleanMode != AUTOPLAY_OFF
    runCatching {
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putInt(KEY_AUTOPLAY_MODE, cleanMode)
        .apply()
    }
    if (!canAutoplayRightNow()) {
      stop()
    }
  }

  fun cycleAutoplayMode(): Int {
    val next =
      when (_autoplayMode.value) {
        AUTOPLAY_WIFI_ONLY -> AUTOPLAY_ALWAYS
        AUTOPLAY_ALWAYS -> AUTOPLAY_OFF
        else -> AUTOPLAY_WIFI_ONLY
      }
    setAutoplayMode(next)
    return next
  }

  fun setAutoplayEnabled(enabled: Boolean) {
    setAutoplayMode(if (enabled) AUTOPLAY_WIFI_ONLY else AUTOPLAY_OFF)
  }

  fun activate(videoId: String, startPositionMs: Long = 0L) {
    if (isFastScrolling || !canAutoplayRightNow()) {
      stop()
      return
    }
    if (_activeVideoId.value == videoId && exoPlayer != null) {
      exoPlayer?.playWhenReady = true
      return
    }

    resolveJob?.cancel()
    hasRetriedCurrentPreview = false
    failedPreviewItags.clear()
    currentPreviewTrack = null
    _activeVideoId.value = videoId
    _isFirstFrameRendered.value = false
    _isBuffering.value = true

    // Pause current preview cleanly while resolving next stream
    exoPlayer?.let {
      it.playWhenReady = false
      it.stop()
      it.clearMediaItems()
    }

    resolveJob =
      scope.launch {
        val cachedBundle = VideoStreamCache.getFormatBundle(videoId)
        val allTracks =
          cachedBundle?.tracks
            ?: PodcastVideoProvider.resolveVideoTracks(videoId, context = context)
        val previewTrack = PodcastVideoProvider.selectPreviewTrack(allTracks)

        if (_activeVideoId.value != videoId || !canAutoplayRightNow()) return@launch
        if (previewTrack == null) {
          _isBuffering.value = false
          return@launch
        }

        currentPreviewTrack = previewTrack
        val playerInstance = ensurePlayer()
        val source = buildMediaSource(previewTrack)
        playerInstance.setMediaSource(source)
        if (startPositionMs > 0L) {
          playerInstance.seekTo(startPositionMs)
        }
        playerInstance.volume = if (_isMuted.value) 0f else 1f
        playerInstance.prepare()
        playerInstance.playWhenReady = true
      }
  }

  private var pausedMainForUnmutedPreview = false

  fun toggleMute() {
    val nextMuted = !_isMuted.value
    _isMuted.value = nextMuted
    if (!nextMuted) {
      if (!pausedMainForUnmutedPreview) {
        pausedMainForUnmutedPreview = true
        onRequestPauseMainPlayer()
      }
    } else {
      releaseMainPlayerPauseIfHeld()
    }
    exoPlayer?.volume = if (nextMuted) 0f else 1f
  }

  fun mute() {
    if (_isMuted.value) return
    _isMuted.value = true
    exoPlayer?.volume = 0f
    releaseMainPlayerPauseIfHeld()
  }

  private fun releaseMainPlayerPauseIfHeld() {
    if (pausedMainForUnmutedPreview) {
      pausedMainForUnmutedPreview = false
      onRequestResumeMainPlayer()
    }
  }

  fun pause() {
    resolveJob?.cancel()
    exoPlayer?.playWhenReady = false
    releaseMainPlayerPauseIfHeld()
  }

  fun resume() {
    if (!canAutoplayRightNow()) {
      exoPlayer?.playWhenReady = false
      return
    }
    if (_activeVideoId.value != null) {
      exoPlayer?.playWhenReady = true
    }
  }

  fun stop() {
    resolveJob?.cancel()
    _activeVideoId.value = null
    _isFirstFrameRendered.value = false
    _isBuffering.value = false
    releaseMainPlayerPauseIfHeld()
    exoPlayer?.let {
      it.playWhenReady = false
      it.stop()
      it.clearMediaItems()
    }
  }

  /** Reads position + cached MediaItemFormatInfo bundle before stopping preview on tap. */
  fun handoffSnapshot(videoId: String): PreviewHandoff =
    PreviewHandoff(
      videoId = videoId,
      positionMs = currentPositionMs(videoId),
      formatBundle = VideoStreamCache.getFormatBundle(videoId),
    )

  fun currentPositionMs(videoId: String): Long {
    if (_activeVideoId.value != videoId) return 0L
    return exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
  }

  fun durationMs(): Long {
    val d = exoPlayer?.duration ?: 0L
    return if (d > 0L && d != C.TIME_UNSET) d else 0L
  }

  fun seekTo(positionMs: Long) {
    val player = exoPlayer ?: return
    val dur = durationMs()
    val target = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
    player.seekTo(target)
  }

  fun release() {
    resolveJob?.cancel()
    scope.cancel()
    exoPlayer?.let {
      it.removeListener(playerListener)
      it.release()
    }
    exoPlayer = null
    _activeVideoId.value = null
    _isFirstFrameRendered.value = false
  }

  private fun buildMediaSource(option: VideoTrackOption): androidx.media3.exoplayer.source.MediaSource {
    val cachedFactory = VideoStreamCache.buildVideoDataSourceFactory(context)
    val mediaSourceFactory = DefaultMediaSourceFactory(cachedFactory)

    val videoMime =
      option.videoMimeType?.takeIf { it.isNotBlank() }
        ?: when {
          option.videoUrl.contains("webm", ignoreCase = true) -> MimeTypes.VIDEO_WEBM
          option.videoUrl.contains("mp4", ignoreCase = true) ||
            option.videoUrl.contains("googlevideo", ignoreCase = true) -> MimeTypes.VIDEO_MP4
          else -> MimeTypes.APPLICATION_M3U8
        }

    val videoSource =
      mediaSourceFactory.createMediaSource(
        MediaItem.Builder().setUri(option.videoUrl).setMimeType(videoMime).build(),
      )

    val audioUrl = option.audioUrl
    return if (!option.isMuxed && !audioUrl.isNullOrBlank()) {
      val audioMime =
        option.audioMimeType?.takeIf { it.isNotBlank() }
          ?: if (audioUrl.contains("webm", ignoreCase = true)) MimeTypes.AUDIO_WEBM
          else MimeTypes.AUDIO_MP4
      val audioSource =
        mediaSourceFactory.createMediaSource(
          MediaItem.Builder().setUri(audioUrl).setMimeType(audioMime).build(),
        )
      MergingMediaSource(videoSource, audioSource)
    } else {
      videoSource
    }
  }

  companion object {
    private const val TAG = "PodcastAutoplay"
    private const val PREFS_NAME = "cadence_podcast_prefs"
    private const val KEY_AUTOPLAY_MODE = "inline_autoplay_mode"
    const val AUTOPLAY_OFF = 0
    const val AUTOPLAY_WIFI_ONLY = 1
    const val AUTOPLAY_ALWAYS = 2

    fun loadAutoplayMode(context: Context): Int =
      runCatching {
        context.applicationContext
          .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
          .getInt(KEY_AUTOPLAY_MODE, AUTOPLAY_ALWAYS)
      }.getOrDefault(AUTOPLAY_ALWAYS)
  }
}
