package echo.music.iad1tya.ui.player

import echo.music.iad1tya.utils.DiagnosticKind
import echo.music.iad1tya.utils.DiagnosticSeverity
import echo.music.iad1tya.utils.SilentFailureReporter

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import echo.music.iad1tya.net.CadenceHttpClient
import echo.music.iad1tya.utils.DevicePerformanceGovernor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient

/**
 * Bounded LRU pool of muted looping ExoPlayer instances tuned for Spotify-grade smoothness:
 * - Default [maxPlayers] = 1 so Canvas never competes for multiple hardware MediaCodec decoders.
 * - Shared [OkHttpClient] across all Canvas requests (no duplicate connection pools/TLS).
 * - Compact [DefaultLoadControl] (1.5s-4s buffer instead of ExoPlayer's 50s default).
 * - 720p video cap + disabled audio tracks.
 * - Deferred release after surface detach so UI frames never stall on MediaCodec teardown.
 */
class CanvasPlayerPool(
  private val context: Context,
  downloadCache: Cache?,
  private val maxPlayers: Int = 1,
) {
  companion object {
    internal val sharedOkHttpClient: OkHttpClient by lazy {
      CadenceHttpClient.playbackStream.newBuilder()
        .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
        .addInterceptor { chain ->
          val request = chain.request()
          val host = request.url.host
          val isYouTubeMediaHost =
            host.endsWith("googlevideo.com") ||
              host.endsWith("googleusercontent.com") ||
              host.endsWith("youtube.com") ||
              host.endsWith("youtube-nocookie.com") ||
              host.endsWith("ytimg.com")
          if (!isYouTubeMediaHost) return@addInterceptor chain.proceed(request)

          val url = request.url.toString()
          val extraHeaders =
            echo.music.iad1tya.utils.InnerTubeXResolver.headersFor(url)
              ?: echo.music.iad1tya.utils.PlayerClient.forStreamUrl(url).mediaHeaders()
          val builder = request.newBuilder()
          for ((k, v) in extraHeaders) {
            builder.header(k, v)
          }
          chain.proceed(builder.build())
        }
        .build()
    }

    internal fun createCanvasLoadControl(): DefaultLoadControl =
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(
          /* minBufferMs = */ 1_500,
          /* maxBufferMs = */ 4_000,
          /* bufferForPlaybackMs = */ 500,
          /* bufferForPlaybackAfterRebufferMs = */ 1_000,
        )
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    private val mainHandler = Handler(Looper.getMainLooper())

    internal fun releaseDeferred(player: ExoPlayer) {
      try {
        player.playWhenReady = false
        player.clearVideoSurface()
        player.stop()
      } catch (_: Throwable) {}
      mainHandler.post {
        try {
          player.release()
        } catch (_: Throwable) {}
      }
    }
  }

  private val trimListener: () -> Unit = { releaseAll() }

  init {
    DevicePerformanceGovernor.registerTrimListener(trimListener)
  }

  private class Entry(
    val mediaId: String,
    var primaryUrl: String?,
    var fallbackUrl: String?,
    var activeUrl: String,
    var clipStartMs: Long?,
    var clipEndMs: Long?,
    val player: ExoPlayer,
    var isReady: Boolean = false,
    var hasFailed: Boolean = false,
  )

  private val okHttpClient: OkHttpClient = sharedOkHttpClient

  @Volatile private var attachedCache: Cache? = downloadCache

  private fun buildMediaSourceFactory(cache: Cache?): DefaultMediaSourceFactory {
    val upstreamFactory =
      DefaultDataSource.Factory(
        context.applicationContext,
        OkHttpDataSource.Factory(okHttpClient),
      )
    val dataSourceFactory =
      if (cache != null) {
        CacheDataSource.Factory()
          .setCache(cache)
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
    return DefaultMediaSourceFactory(dataSourceFactory)
  }

  @Volatile private var mediaSourceFactory: DefaultMediaSourceFactory = buildMediaSourceFactory(downloadCache)

  /**
   * Attaches the disk [Cache] asynchronously once initialized without tearing down or
   * recreating the pool or interrupting any currently rendered Canvas player.
   */
  fun attachCache(cache: Cache?) {
    if (cache == null || attachedCache === cache) return
    attachedCache = cache
    mediaSourceFactory = buildMediaSourceFactory(cache)
  }

  private val pool = LinkedHashMap<String, Entry>(maxPlayers + 1, 0.75f, true)

  private val _stateVersion = MutableStateFlow(0)
  val stateVersion: StateFlow<Int> = _stateVersion.asStateFlow()

  fun prepare(
    mediaId: String,
    primaryUrl: String?,
    fallbackUrl: String?,
    clipStartMs: Long? = null,
    clipEndMs: Long? = null,
    playWhenReady: Boolean = true,
  ): ExoPlayer? {
    if (mediaId.isBlank()) return null
    val primary = primaryUrl?.takeIf { it.isNotBlank() }
    val fallback = fallbackUrl?.takeIf { it.isNotBlank() }
    val initialUrl = primary ?: fallback ?: return null

    val existing = pool[mediaId]
    if (existing != null &&
      existing.primaryUrl == primary &&
      existing.fallbackUrl == fallback &&
      existing.clipStartMs == clipStartMs &&
      existing.clipEndMs == clipEndMs
    ) {
      if (existing.player.playWhenReady != playWhenReady) {
        existing.player.playWhenReady = playWhenReady
      }
      return existing.player
    }

    // Replace stale entry for same mediaId if URL changed.
    if (existing != null) {
      pool.remove(mediaId)
      releaseDeferred(existing.player)
    }

    // Evict oldest LRU entry if pool is full.
    while (pool.size >= maxPlayers) {
      val iterator = pool.entries.iterator()
      if (!iterator.hasNext()) break
      val oldest = iterator.next()
      iterator.remove()
      releaseDeferred(oldest.value.player)
    }

    if (!DevicePerformanceGovernor.state.value.allowCanvas) {
      return null
    }

    val exoPlayer =
      ExoPlayer.Builder(context.applicationContext)
        .setMediaSourceFactory(mediaSourceFactory)
        .setLoadControl(createCanvasLoadControl())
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
          this.playWhenReady = playWhenReady
        }

    val entry =
      Entry(
        mediaId = mediaId,
        primaryUrl = primary,
        fallbackUrl = fallback,
        activeUrl = initialUrl,
        clipStartMs = clipStartMs,
        clipEndMs = clipEndMs,
        player = exoPlayer,
      )

    exoPlayer.addListener(
      object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
          val nextUrl = if (entry.activeUrl == entry.primaryUrl) entry.fallbackUrl else null
          if (!nextUrl.isNullOrBlank()) {
            entry.activeUrl = nextUrl
            entry.isReady = false
            entry.hasFailed = false
            _stateVersion.value += 1
            preparePlayerMedia(exoPlayer, nextUrl, entry.clipStartMs, entry.clipEndMs, exoPlayer.playWhenReady)
          } else {
            entry.isReady = false
            entry.hasFailed = true
            _stateVersion.value += 1
            SilentFailureReporter.reportNonFatal(
              context = context,
              throwable = error,
              kind = DiagnosticKind.SILENT_ANOMALY,
              severity = DiagnosticSeverity.WARN,
              summary = "Pooled Canvas playback failed: code=${error.errorCodeName}",
            )
          }
        }

        override fun onRenderedFirstFrame() {
          if (!entry.isReady || entry.hasFailed) {
            entry.isReady = true
            entry.hasFailed = false
            _stateVersion.value += 1
          }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0)
            exoPlayer.play()
          }
        }
      },
    )

    pool[mediaId] = entry
    preparePlayerMedia(exoPlayer, initialUrl, clipStartMs, clipEndMs, playWhenReady)
    _stateVersion.value += 1
    return exoPlayer
  }

  private fun preparePlayerMedia(
    player: ExoPlayer,
    rawUrl: String,
    clipStartMs: Long?,
    clipEndMs: Long?,
    playWhenReady: Boolean,
  ) {
    val normalized = rawUrl.trim()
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
    val builder = MediaItem.Builder().setUri(normalized)
    if (mimeType != null) builder.setMimeType(mimeType)
    if (clipStartMs != null && clipEndMs != null && clipEndMs > clipStartMs) {
      builder.setClippingConfiguration(
        MediaItem.ClippingConfiguration.Builder()
          .setStartPositionMs(clipStartMs)
          .setEndPositionMs(clipEndMs)
          .setStartsAtKeyFrame(true)
          .build(),
      )
    }
    player.setMediaItem(builder.build())
    player.prepare()
    player.playWhenReady = playWhenReady
  }

  fun getPlayer(mediaId: String?): ExoPlayer? {
    if (mediaId.isNullOrBlank()) return null
    return pool[mediaId]?.player
  }

  fun isReady(mediaId: String?): Boolean {
    if (mediaId.isNullOrBlank()) return false
    return pool[mediaId]?.isReady == true
  }

  fun hasFailed(mediaId: String?): Boolean {
    if (mediaId.isNullOrBlank()) return false
    return pool[mediaId]?.hasFailed == true
  }

  fun pauseAll() {
    for (entry in pool.values) {
      entry.player.playWhenReady = false
    }
  }

  fun resumeActive(mediaIds: Set<String>, isPlayingCurrent: Boolean, currentId: String?) {
    for ((id, entry) in pool) {
      val shouldPlay =
        if (id == currentId) isPlayingCurrent else mediaIds.contains(id)
      if (entry.player.playWhenReady != shouldPlay) {
        entry.player.playWhenReady = shouldPlay
      }
    }
  }

  fun releaseAll() {
    if (pool.isEmpty()) return
    for (entry in pool.values) {
      releaseDeferred(entry.player)
    }
    pool.clear()
    _stateVersion.value += 1
  }

  fun dispose() {
    DevicePerformanceGovernor.unregisterTrimListener(trimListener)
    releaseAll()
  }
}
