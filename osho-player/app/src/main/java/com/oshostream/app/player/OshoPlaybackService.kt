package com.oshostream.app.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.FilteringMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.source.preload.DefaultPreloadManager
import androidx.media3.exoplayer.source.preload.TargetPreloadStatusControl
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.oshostream.app.MainActivity
import com.oshostream.app.OshoStreamApp
import com.oshostream.app.data.local.HomeRecommendations
import com.oshostream.app.data.remote.YouTubeSpokenClient
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class OshoPlaybackService : MediaLibraryService() {

  private var mediaSession: MediaLibrarySession? = null
  private val audioProcessor = MonoCenterAudioProcessor()
  private val trimSilenceProcessor = TrimSilenceAudioProcessor()
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private var retryJob: Job? = null
  private var retryResetJob: Job? = null
  private var retryCount = 0
  private var lastRetryMediaId: String? = null
  private var lastRetryAtMs = 0L
  private var lastRecoveredMediaId: String? = null
  private var lastRecoveredAudioUrl: String? = null
  private var audioManager: AudioManager? = null
  private var audioDeviceCallback: AudioDeviceCallback? = null
  private var currentRouteKey: String = "speaker"
  private var currentDeviceName: String = "Phone Speaker"
  private var currentClarityPreset: ClarityPreset = ClarityPreset.OFF
  private var lastBroadcastAudioSessionId: Int = 0
  private var lastAllowOffload: Boolean = false
  private var lastPcmProcessingActive: Boolean = false
  private var isVideoModeActive: Boolean = false
  private var maxVideoHeight: Int = 1080
  private var currentVideoHeight: Int = 0
  private var lastVideoErrorFallback: Boolean = false
  private var isRecoveringStream: Boolean = false
  private var liveCapsuleController: LiveCapsuleOverlayController? = null
  private var preloadManager: DefaultPreloadManager? = null
  private var videoCapReleaseJob: Job? = null
  private var audioCapReleaseJob: Job? = null
  private var autoVideoAttachJob: Job? = null
  @Volatile private var pendingAudioRampMediaId: String? = null
  @Volatile private var pendingAutoVideoMediaId: String? = null
  @Volatile private var pendingAutoVideoCapHeight: Int = 1080
  @Volatile private var pendingAutoVideoPinExact: Boolean = false
  @Volatile private var pendingAutoVideoStartPosMs: Long = 0L
  @Volatile private var reserveNoOffloadForVideo: Boolean = false
  private var perfGeneration: Long = 0L
  private var perfMediaId: String = ""
  private var perfTapElapsedMs: Long = 0L
  private var perfPlayIssuedElapsedMs: Long = 0L
  private var perfFirstAudioByteMs: Long = -1L
  private var perfReadyMs: Long = -1L
  private var perfVidAttachMs: Long = -1L
  private var perfVidFirstFrameMs: Long = -1L
  private var perfReloadCount: Int = 0
  private var perfCacheLabel: String = "NONE"
  private var perfResolverWinner: String = "local"
  private var perfSummaryLogged: Boolean = false
  private var perfVidFrameLogged: Boolean = false
  @Volatile private var cachedBrowseHomeKey: String? = null
  @Volatile private var cachedBrowseHome: HomeRecommendations? = null
  private var lastLoadedMediaId: String? = null
  private var wifiLock: WifiManager.WifiLock? = null
  private var bitmapLoader: CoilBitmapLoader? = null
  private val preResolvedStreamUrls: MutableMap<String, Pair<String, Long>> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, Pair<String, Long>>(32, 0.75f, true) {
        override fun removeEldestEntry(
          eldest: MutableMap.MutableEntry<String, Pair<String, Long>>?
        ): Boolean = size > 64
      }
    )
  private val inFlightPreRefreshes = ConcurrentHashMap.newKeySet<String>()
  private val failedVideoItagsByEpisode = ConcurrentHashMap<String, MutableSet<Int>>()
  private val failedVideoHeightsByEpisode = ConcurrentHashMap<String, MutableSet<Int>>()
  private val forceH264ByEpisode = ConcurrentHashMap.newKeySet<String>()
  @Volatile private var pendingVideoUnlockMediaId: String? = null
  @Volatile private var currentPlayingMediaId: String? = null
  @Volatile private var videoStartupStartedAtMs: Long = 0L
  @Volatile private var activeNetClass: AdaptiveAbrPolicy.NetworkClass =
    AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED
  @Volatile private var activeBandwidthMeter: DefaultBandwidthMeter? = null
  @Volatile private var isVideoLoadProfileActive: Boolean = false
  @Volatile private var isLocalOrCachedActive: Boolean = false

  companion object {
    @Volatile
    var activeExoPlayer: ExoPlayer? = null
      private set

    @Volatile private var activePreloadManager: DefaultPreloadManager? = null

    private val preloadedMediaItemById = ConcurrentHashMap<String, MediaItem>()
    private val creatingForPreload = ThreadLocal<Boolean>()

    private val _activePlayerFlow = MutableStateFlow<ExoPlayer?>(null)
    val activePlayerFlow: StateFlow<ExoPlayer?> = _activePlayerFlow.asStateFlow()

    private val _firstVideoFrameMediaIdFlow = MutableStateFlow<String?>(null)
    val firstVideoFrameMediaIdFlow: StateFlow<String?> = _firstVideoFrameMediaIdFlow.asStateFlow()

    @Volatile var activePlayerViewRef: WeakReference<androidx.media3.ui.PlayerView>? = null

    const val EXTRA_SEPARATE_VIDEO_MPD_URI = "cadence_separate_video_mpd_uri"
    const val EXTRA_MUXED_VIDEO_FALLBACK_URL = "cadence_muxed_video_fallback_url"
    const val EXTRA_AUDIO_CACHE_KEY = "cadence_audio_cache_key"
    const val EXTRA_FAST_RUNG_CACHE_KEY = "cadence_fast_rung_cache_key"

    fun preloadNextItems(items: List<Pair<MediaItem, Long>>) {
      val mgr = activePreloadManager ?: return
      if (items.isEmpty()) return
      runCatching {
        val activeId = activeExoPlayer?.currentMediaItem?.mediaId
        if (!activeId.isNullOrBlank() && preloadedMediaItemById.containsKey(activeId)) {
          // Do not reset while ExoPlayer holds an active preloaded MediaSource.
          return
        }
        preloadedMediaItemById.clear()
        mgr.reset()
        items.take(2).forEachIndexed { idx, (item, _) ->
          if (item.localConfiguration != null) {
            preloadedMediaItemById[item.mediaId] = item
            creatingForPreload.set(true)
            try {
              mgr.add(item, idx)
            } finally {
              creatingForPreload.set(false)
            }
          }
        }
        mgr.setCurrentPlayingIndex(-1)
        mgr.invalidate()
      }
    }

    const val CMD_SET_CLARITY_PRESET = "com.oshostream.app.SET_CLARITY_PRESET"
    const val ARG_PRESET = "preset"
    const val CMD_SET_SKIP_SILENCE = "com.oshostream.app.SET_SKIP_SILENCE"
    const val CMD_SET_CENTERED_MONO = "com.oshostream.app.SET_CENTERED_MONO"
    const val CMD_SET_EQ_BANDS = "com.oshostream.app.SET_EQ_BANDS"
    const val CMD_SET_LOUDNESS_MODE = "com.oshostream.app.SET_LOUDNESS_MODE"
    const val CMD_GET_DSP_TELEMETRY = "com.oshostream.app.GET_DSP_TELEMETRY"
    const val CMD_SET_VIDEO_MODE = "com.oshostream.app.SET_VIDEO_MODE"
    const val CMD_SET_VIDEO_QUALITY = "com.oshostream.app.SET_VIDEO_QUALITY"
    const val CMD_PREPARE_AUDIO_FAST_START = "com.oshostream.app.PREPARE_AUDIO_FAST_START"
    const val CMD_START_PLAYBACK_BUNDLE = "com.oshostream.app.START_PLAYBACK_BUNDLE"
    const val CMD_SET_TRIM_SILENCE_MODE = "com.oshostream.app.SET_TRIM_SILENCE_MODE"
    const val ARG_ENABLED = "enabled"
    const val ARG_REOPEN_OFFLOAD = "reopen_offload"
    const val ARG_PIN_EXACT_VIDEO = "pin_exact_video"
    const val ARG_MAX_AUDIO_BITRATE = "max_audio_bitrate"
    const val ARG_MEDIA_ID = "media_id"
    const val ARG_MEDIA_URI = "media_uri"
    const val ARG_MEDIA_MIME_TYPE = "media_mime_type"
    const val ARG_MEDIA_CACHE_KEY = "media_cache_key"
    const val ARG_FAST_RUNG_CACHE_KEY = "fast_rung_cache_key"
    const val ARG_MEDIA_TITLE = "media_title"
    const val ARG_MEDIA_ARTIST = "media_artist"
    const val ARG_MEDIA_ALBUM = "media_album"
    const val ARG_MEDIA_ARTWORK_URI = "media_artwork_uri"
    const val ARG_START_POSITION_MS = "start_position_ms"
    const val ARG_PLAYBACK_SPEED = "playback_speed"
    const val ARG_WANT_VIDEO_AFTER_AUDIBLE = "want_video_after_audible"
    const val ARG_IS_HEAD_CACHED = "is_head_cached"
    const val ARG_PERF_GEN = "perf_gen"
    const val ARG_PERF_TAP_ELAPSED_MS = "perf_tap_elapsed_ms"
    const val ARG_PERF_CACHE_LABEL = "perf_cache_label"
    const val ARG_PERF_WINNER = "perf_winner"
    const val ARG_SEPARATE_VIDEO_MPD_URI = "separate_video_mpd_uri"
    const val ARG_MUXED_VIDEO_FALLBACK_URL = "muxed_video_fallback_url"
    const val ARG_TRIM_MODE = "trim_mode"
    const val ARG_VIDEO_HEIGHT = "video_height"
    const val ARG_EQ_BANDS = "eq_bands"
    const val ARG_EQ_PRESET = "eq_preset"
    const val ARG_LOUDNESS_MODE = "loudness_mode"

    const val EXTRA_ACTIVE_PRESET = "active_preset"
    const val EXTRA_ROUTE_KEY = "route_key"
    const val EXTRA_ROUTE_LABEL = "route_label"
    const val EXTRA_BT_DEVICE_NAME = "bt_device_name"
    const val EXTRA_LOUDNESS_MODE = "loudness_mode"
    const val EXTRA_DSP_SAMPLE_RATE = "dsp_sample_rate"
    const val EXTRA_DSP_CHANNELS = "dsp_channels"
    const val EXTRA_DSP_FLOAT = "dsp_float"
    const val EXTRA_DSP_GR_DB = "dsp_gr_db"
    const val EXTRA_DSP_LEVEL_DB = "dsp_level_db"
    const val EXTRA_DSP_FRAMES = "dsp_frames"
    const val EXTRA_OFFLOAD_MODE = "dsp_offload_mode"
    const val EXTRA_VIDEO_ACTIVE = "video_active"
    const val EXTRA_VIDEO_HEIGHT = "video_height"
    const val EXTRA_VIDEO_FALLBACK = "video_fallback"
    const val EXTRA_RECOVERING = "stream_recovering"
    const val EXTRA_RECOVERED_MEDIA_ID = "recovered_media_id"
    const val EXTRA_RECOVERED_AUDIO_URL = "recovered_audio_url"
    const val EXTRA_DSP_TRIM_SAVED_MS = "dsp_trim_saved_ms"
    const val EXTRA_TRIM_MODE = "dsp_trim_mode"

    private const val BROWSE_ROOT = "osho_root"
    private const val BROWSE_CONTINUE = "dir_continue"
    private const val BROWSE_RECOMMENDED = "dir_recommended"
    private const val BROWSE_MIXES = "dir_mixes"
    private const val BROWSE_DOWNLOADS = "dir_downloads"
    private const val BROWSE_PLAYLISTS = "dir_playlists"
    private const val BROWSE_SAVED = "dir_saved"
    private val browseJson = Json { ignoreUnknownKeys = true }
  }

  private fun lookupPreResolvedUrl(key: String, nowMs: Long = System.currentTimeMillis()): String? {
    val entry = preResolvedStreamUrls[key] ?: return null
    if (nowMs - entry.second > 600_000L) {
      preResolvedStreamUrls.remove(key)
      return null
    }
    return entry.first
  }

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()
    val app = application as OshoStreamApp
    audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    currentRouteKey = detectRouteKey(audioManager)
    currentDeviceName = detectRouteDeviceName(audioManager, currentRouteKey)
    currentClarityPreset =
      if (app.preferences.outputAwareClarityEnabled) {
        app.preferences.getPresetForRoute(currentRouteKey)
      } else {
        app.preferences.lastClarityPreset
      }
    audioProcessor.monoEnabled = app.preferences.centeredMonoEnabled
    audioProcessor.clarityPreset = currentClarityPreset
    audioProcessor.eqBandsDb = app.preferences.eqBandsDb10
    audioProcessor.loudnessMode =
      runCatching { LoudnessMode.valueOf(app.preferences.loudnessMode.uppercase()) }
        .getOrDefault(LoudnessMode.OFF)
    trimSilenceProcessor.trimMode =
      runCatching { TrimSilenceMode.valueOf(app.preferences.trimSilenceMode.uppercase()) }
        .getOrDefault(TrimSilenceMode.OFF)

    val audioAttributes =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    ExoCacheProvider.setSaverPacketMode(app.preferences.streamQualityMode == "saver")

    val sharedAllocator = DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE)
    val audioLoadControl =
      DefaultLoadControl.Builder()
        .setAllocator(sharedAllocator)
        .setBufferDurationsMs(180_000, 360_000, 150, 500)
        .setBackBuffer(30_000, false)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()
    val videoLoadControl =
      DefaultLoadControl.Builder()
        .setAllocator(sharedAllocator)
        .setBufferDurationsMs(10_000, 25_000, 300, 1_100)
        .setTargetBufferBytes(16 * 1024 * 1024)
        .setBackBuffer(15_000, false)
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()
    val loadControl =
      object : LoadControl {
        private fun activeDelegate(): DefaultLoadControl =
          if (isVideoLoadProfileActive) videoLoadControl else audioLoadControl

        override fun onPrepared(playerId: androidx.media3.exoplayer.analytics.PlayerId) {
          audioLoadControl.onPrepared(playerId)
          videoLoadControl.onPrepared(playerId)
        }

        override fun onTracksSelected(
          parameters: LoadControl.Parameters,
          trackGroups: TrackGroupArray,
          trackSelections: Array<out ExoTrackSelection?>,
        ) {
          audioLoadControl.onTracksSelected(parameters, trackGroups, trackSelections)
          videoLoadControl.onTracksSelected(parameters, trackGroups, trackSelections)
        }

        override fun onStopped(playerId: androidx.media3.exoplayer.analytics.PlayerId) {
          audioLoadControl.onStopped(playerId)
          videoLoadControl.onStopped(playerId)
        }

        override fun onReleased(playerId: androidx.media3.exoplayer.analytics.PlayerId) {
          audioLoadControl.onReleased(playerId)
          videoLoadControl.onReleased(playerId)
        }

        override fun getAllocator(): Allocator = sharedAllocator

        override fun getBackBufferDurationUs(
          playerId: androidx.media3.exoplayer.analytics.PlayerId
        ): Long = activeDelegate().getBackBufferDurationUs(playerId)

        override fun retainBackBufferFromKeyframe(
          playerId: androidx.media3.exoplayer.analytics.PlayerId
        ): Boolean = activeDelegate().retainBackBufferFromKeyframe(playerId)

        override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean =
          activeDelegate().shouldContinueLoading(parameters)

        override fun shouldContinuePreloading(
          timeline: androidx.media3.common.Timeline,
          mediaPeriodId: androidx.media3.exoplayer.source.MediaSource.MediaPeriodId,
          bufferedDurationUs: Long,
        ): Boolean = bufferedDurationUs < 2_000_000L

        override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean {
          // Spotify-inspired fast-start for local/cached audio without starving streaming video
          if (!isVideoLoadProfileActive && isLocalOrCachedActive && !parameters.rebuffering) {
            val minCachedStartUs = 80_000L
            val effectiveBufferedUs =
              (parameters.bufferedDurationUs / parameters.playbackSpeed).toLong()
            if (effectiveBufferedUs >= minCachedStartUs) return true
          }
          return activeDelegate().shouldStartPlayback(parameters)
        }
      }

    // Shared isolated PlaybackCdnPool OkHttpClient so prewarmPlaybackCdnHost() warms the exact
    // same ConnectionPool ExoPlayer uses for audio/video startup bytes.
    val playbackHttpClient = PlaybackNetworkModule.playbackHttpClient

    val cacheDataSourceFactory =
      ExoCacheProvider.buildDataSourceFactory(
        context = this,
        okHttpClient = playbackHttpClient,
        uriResolver = { spec ->
          val uriStr = spec.uri.toString()
          val cacheKey = spec.key ?: ExoCacheProvider.lookupStreamCacheKey(uriStr)
          val nowSec = System.currentTimeMillis() / 1000L
          if (
            cacheKey != null &&
              (cacheKey.startsWith("ytv_t:") ||
                cacheKey.startsWith("ytv:") ||
                cacheKey.startsWith("ytv_orig:")) &&
              !uriStr.startsWith("file:") &&
              !uriStr.startsWith("data:") &&
              !uriStr.startsWith("${DashManifestBuilder.MPD_SCHEME}:")
          ) {
            val expSec = spec.uri.getQueryParameter("expire")?.toLongOrNull()
            if (expSec != null && nowSec >= expSec - 900L) {
              val preResolved = lookupPreResolvedUrl(cacheKey)
              if (!preResolved.isNullOrBlank()) {
                ExoCacheProvider.registerStreamCacheKey(preResolved, cacheKey)
                return@buildDataSourceFactory spec
                  .buildUpon()
                  .setUri(Uri.parse(preResolved))
                  .setKey(cacheKey)
                  .build()
              }
              if (inFlightPreRefreshes.add(cacheKey)) {
                val (ytTarget, trackKey) =
                  if (cacheKey.startsWith("ytv_t:")) {
                    val parts = cacheKey.removePrefix("ytv_t:").split(":", limit = 3)
                    "ytv:${parts[0]}" to parts.getOrNull(1)
                  } else {
                    cacheKey to null
                  }
                serviceScope.launch(Dispatchers.IO) {
                  try {
                    val fresh =
                      runCatching {
                          app.youtubeClient.resolveAudioStreamUrl(
                            videoIdOrSlug = ytTarget,
                            dataSaver = app.preferences.streamQualityMode == "saver",
                            forceRefresh = true,
                            preferredTrackKey = trackKey,
                          )
                        }
                        .getOrNull()
                    if (!fresh.isNullOrBlank()) {
                      preResolvedStreamUrls[cacheKey] = fresh to System.currentTimeMillis()
                      ExoCacheProvider.registerStreamCacheKey(fresh, cacheKey)
                    }
                  } finally {
                    inFlightPreRefreshes.remove(cacheKey)
                  }
                }
              }
            }
          } else if (ExoCacheProvider.isUncachedVideoUrl(uriStr)) {
            val expSec = spec.uri.getQueryParameter("expire")?.toLongOrNull()
            val epSlug = ExoCacheProvider.lookupVideoEpisodeKey(uriStr)
            if (expSec != null && nowSec >= expSec - 900L && !epSlug.isNullOrBlank()) {
              val reqItag = spec.uri.getQueryParameter("itag")?.toIntOrNull()
              val videoCacheKey = "vid:$epSlug:${reqItag ?: 0}"
              val preResolved = lookupPreResolvedUrl(videoCacheKey)
              if (!preResolved.isNullOrBlank()) {
                ExoCacheProvider.registerUncachedVideoUrl(preResolved)
                ExoCacheProvider.registerVideoEpisodeKey(preResolved, epSlug)
                return@buildDataSourceFactory spec
                  .buildUpon()
                  .setUri(Uri.parse(preResolved))
                  .build()
              }
              if (inFlightPreRefreshes.add(videoCacheKey)) {
                serviceScope.launch(Dispatchers.IO) {
                  try {
                    val freshVid =
                      runCatching {
                          app.youtubeClient.resolveVideoTracks(epSlug, forceRefresh = true)
                        }
                        .getOrNull()
                    val picked =
                      freshVid?.firstOrNull { reqItag == null || it.itag == reqItag }
                        ?: freshVid?.firstOrNull()
                    if (picked != null && picked.streamUrl.isNotBlank()) {
                      preResolvedStreamUrls[videoCacheKey] =
                        picked.streamUrl to System.currentTimeMillis()
                      ExoCacheProvider.registerUncachedVideoUrl(picked.streamUrl)
                      ExoCacheProvider.registerVideoEpisodeKey(picked.streamUrl, epSlug)
                    }
                  } finally {
                    inFlightPreRefreshes.remove(videoCacheKey)
                  }
                }
              }
            }
          }
          spec
        },
      )
    val extractorsFactory =
      DefaultExtractorsFactory()
        .setConstantBitrateSeekingEnabled(true)
        .setMp3ExtractorFlags(Mp3Extractor.FLAG_ENABLE_INDEX_SEEKING)

    val renderersFactory =
      object : DefaultRenderersFactory(this) {
          override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean,
          ): AudioSink {
            return DefaultAudioSink.Builder(context)
              .setEnableFloatOutput(enableFloatOutput)
              .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
              .setAudioTrackBufferSizeProvider(
                DefaultAudioTrackBufferSizeProvider.Builder()
                  .setMinPcmBufferDurationUs(750_000)
                  .setMaxPcmBufferDurationUs(1_200_000)
                  .setPcmBufferMultiplicationFactor(4)
                  .build()
              )
              .setAudioProcessors(arrayOf(audioProcessor, trimSilenceProcessor))
              .build()
          }
        }
        .setEnableDecoderFallback(true)

    val seekBackMs = (app.preferences.skipBackSec * 1000L).coerceIn(5_000L, 60_000L)
    val seekFwdMs = (app.preferences.skipForwardSec * 1000L).coerceIn(5_000L, 60_000L)
    val initNetClass = detectNetworkClass()
    activeNetClass = initNetClass
    val initLinkKbps = readLinkDownstreamKbps()
    val initPersistedEma =
      if (initNetClass == AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED) {
        app.preferences.lastWifiBandwidthBps
      } else {
        app.preferences.lastCellularBandwidthBps
      }
    val initBitrateBps =
      AdaptiveAbrPolicy.estimateInitialBitrateBps(
        networkClass = initNetClass,
        persistedEmaBps = initPersistedEma,
        linkDownstreamKbps = initLinkKbps,
      )
    android.util.Log.i(
      "CadenceAbr",
      "init net=$initNetClass linkKbps=$initLinkKbps persistedEma=$initPersistedEma seedBps=$initBitrateBps",
    )
    val bandwidthMeter =
      DefaultBandwidthMeter.Builder(this).setInitialBitrateEstimate(initBitrateBps).build()
    activeBandwidthMeter = bandwidthMeter
    var lastEmaPersistAtMs = 0L
    bandwidthMeter.addEventListener(android.os.Handler(android.os.Looper.getMainLooper())) {
      elapsedMs,
      bytesTransferred,
      bitrateEstimate ->
      if (bytesTransferred >= 64L * 1024L && elapsedMs >= 100L && bitrateEstimate > 0L) {
        val now = System.currentTimeMillis()
        if (now - lastEmaPersistAtMs >= 5_000L) {
          lastEmaPersistAtMs = now
          serviceScope.launch(Dispatchers.IO) {
            val nc = detectNetworkClass()
            activeNetClass = nc
            if (nc == AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED) {
              app.preferences.lastWifiBandwidthBps =
                AdaptiveAbrPolicy.updateEmaBitrateBps(
                  app.preferences.lastWifiBandwidthBps,
                  bitrateEstimate,
                )
            } else if (nc != AdaptiveAbrPolicy.NetworkClass.DATA_SAVER) {
              app.preferences.lastCellularBandwidthBps =
                AdaptiveAbrPolicy.updateEmaBitrateBps(
                  app.preferences.lastCellularBandwidthBps,
                  bitrateEstimate,
                )
            }
          }
        }
      }
    }
    val adaptiveFactory =
      AdaptiveTrackSelection.Factory(
        /* minDurationForQualityIncreaseMs = */ 1_200,
        /* maxDurationForQualityDecreaseMs = */ 5_000,
        /* minDurationToRetainAfterDiscardMs = */ 4_000,
        /* bandwidthFraction = */ 0.85f,
      )

    val fastFailoverPolicy =
      object : DefaultLoadErrorHandlingPolicy(2) {
        override fun getRetryDelayMsFor(
          loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo
        ): Long {
          val httpErr = loadErrorInfo.exception as? HttpDataSource.InvalidResponseCodeException
          if (httpErr != null && httpErr.responseCode in setOf(403, 404, 410)) {
            // Dead/expired signed URL: never waste 6-15s retrying the same rejected CDN token
            return C.TIME_UNSET
          }
          return ((loadErrorInfo.errorCount - 1L).coerceAtLeast(0L) * 350L + 250L).coerceAtMost(
            1_000L
          )
        }

        override fun getFallbackSelectionFor(
          fallbackOptions: LoadErrorHandlingPolicy.FallbackOptions,
          loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo,
        ): LoadErrorHandlingPolicy.FallbackSelection? {
          val httpErr = loadErrorInfo.exception as? HttpDataSource.InvalidResponseCodeException
          val isTrackLevelError =
            loadErrorInfo.mediaLoadData.trackType == C.TRACK_TYPE_VIDEO ||
              httpErr?.responseCode in setOf(403, 404, 410) ||
              loadErrorInfo.errorCount >= 2
          if (
            isTrackLevelError &&
              fallbackOptions.isFallbackAvailable(LoadErrorHandlingPolicy.FALLBACK_TYPE_TRACK)
          ) {
            val failedFormat = loadErrorInfo.mediaLoadData.trackFormat
            val failedHeight = failedFormat?.height ?: 0
            val failedItag =
              failedFormat?.id?.removePrefix("v_")?.toIntOrNull()
            val curId = currentPlayingMediaId
            if (!curId.isNullOrBlank() && loadErrorInfo.mediaLoadData.trackType == C.TRACK_TYPE_VIDEO) {
              if (failedItag != null && failedItag > 0) {
                failedVideoItagsByEpisode
                  .getOrPut(curId) { ConcurrentHashMap.newKeySet() }
                  .add(failedItag)
              }
              if (failedHeight > 0) {
                failedVideoHeightsByEpisode
                  .getOrPut(curId) { ConcurrentHashMap.newKeySet() }
                  .add(failedHeight)
              }
            }
            android.util.Log.w(
              "CadenceAbr",
              "track_fallback type=${loadErrorInfo.mediaLoadData.trackType} itag=$failedItag h=${failedHeight}p code=${httpErr?.responseCode} excludeMs=${AdaptiveAbrPolicy.TRACK_EXCLUSION_MS}",
            )
            return LoadErrorHandlingPolicy.FallbackSelection(
              LoadErrorHandlingPolicy.FALLBACK_TYPE_TRACK,
              AdaptiveAbrPolicy.TRACK_EXCLUSION_MS,
            )
          }
          return super.getFallbackSelectionFor(fallbackOptions, loadErrorInfo)
        }
      }

    val rawMediaSourceFactory =
      DefaultMediaSourceFactory(cacheDataSourceFactory, extractorsFactory)
        .setLoadErrorHandlingPolicy(fastFailoverPolicy)

    val preloadAwareMediaSourceFactory =
      object : MediaSource.Factory {
        override fun setDrmSessionManagerProvider(
          drmSessionManagerProvider: androidx.media3.exoplayer.drm.DrmSessionManagerProvider
        ): MediaSource.Factory {
          rawMediaSourceFactory.setDrmSessionManagerProvider(drmSessionManagerProvider)
          return this
        }

        override fun setLoadErrorHandlingPolicy(
          loadErrorHandlingPolicy: LoadErrorHandlingPolicy
        ): MediaSource.Factory {
          rawMediaSourceFactory.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
          return this
        }

        override fun getSupportedTypes(): IntArray = rawMediaSourceFactory.supportedTypes

        override fun createMediaSource(mediaItem: MediaItem): MediaSource {
          val extras = mediaItem.mediaMetadata.extras
          val sepVideoMpd =
            extras?.getString(EXTRA_SEPARATE_VIDEO_MPD_URI)?.takeIf { it.isNotBlank() }
          if (sepVideoMpd != null) {
            val cleanAudioItem =
              mediaItem
                .buildUpon()
                .setMediaMetadata(
                  mediaItem.mediaMetadata
                    .buildUpon()
                    .setExtras(Bundle(extras).apply { remove(EXTRA_SEPARATE_VIDEO_MPD_URI) })
                    .build()
                )
                .build()
            val videoOnlyItem =
              MediaItem.Builder()
                .setMediaId("${mediaItem.mediaId}_v")
                .setUri(Uri.parse(sepVideoMpd))
                .setMimeType(MimeTypes.APPLICATION_MPD)
                .build()
            return MergingMediaSource(
              true,
              true,
              rawMediaSourceFactory.createMediaSource(cleanAudioItem),
              rawMediaSourceFactory.createMediaSource(videoOnlyItem),
            )
          }
          val muxedFallback =
            extras?.getString(EXTRA_MUXED_VIDEO_FALLBACK_URL)?.takeIf { it.isNotBlank() }
          if (muxedFallback != null) {
            val cleanAudioItem =
              mediaItem
                .buildUpon()
                .setMediaMetadata(
                  mediaItem.mediaMetadata
                    .buildUpon()
                    .setExtras(Bundle(extras).apply { remove(EXTRA_MUXED_VIDEO_FALLBACK_URL) })
                    .build()
                )
                .build()
            val muxedItem =
              MediaItem.Builder()
                .setMediaId("${mediaItem.mediaId}_mv")
                .setUri(Uri.parse(muxedFallback))
                .build()
            return MergingMediaSource(
              true,
              true,
              rawMediaSourceFactory.createMediaSource(cleanAudioItem),
              FilteringMediaSource(
                rawMediaSourceFactory.createMediaSource(muxedItem),
                C.TRACK_TYPE_VIDEO,
              ),
            )
          }
          if (creatingForPreload.get() != true) {
            val preloaded =
              preloadManager?.getMediaSource(mediaItem)
                ?: preloadedMediaItemById[mediaItem.mediaId]
                  ?.takeIf { it.localConfiguration?.uri == mediaItem.localConfiguration?.uri }
                  ?.let { preloadManager?.getMediaSource(it) }
            if (preloaded != null) {
              return preloaded
            }
          }
          return rawMediaSourceFactory.createMediaSource(mediaItem)
        }
      }

    val preloadTargetControl =
      TargetPreloadStatusControl<Int, DefaultPreloadManager.PreloadStatus> { idx ->
        when (idx) {
          0 -> DefaultPreloadManager.PreloadStatus.specifiedRangeLoaded(0L, 2_000L)
          1 -> DefaultPreloadManager.PreloadStatus.TRACKS_SELECTED
          else -> null
        }
      }
    val preloadBuilder =
      DefaultPreloadManager.Builder(this, preloadTargetControl)
        .setMediaSourceFactory(preloadAwareMediaSourceFactory)
        .setRenderersFactory(renderersFactory)
        .setTrackSelectorFactory { ctx -> DefaultTrackSelector(ctx, adaptiveFactory) }
        .setBandwidthMeter(bandwidthMeter)
        .setLoadControl(loadControl)

    val exoBuilder =
      ExoPlayer.Builder(this, renderersFactory)
        .setAudioAttributes(audioAttributes, true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .setSeekBackIncrementMs(seekBackMs)
        .setSeekForwardIncrementMs(seekFwdMs)
    val player =
      preloadBuilder.buildExoPlayer(exoBuilder).also { exo ->
        activeExoPlayer = exo
        _activePlayerFlow.value = exo
        updateVideoTrackSelection(
          exo,
          enabled = false,
          capHeight = maxVideoHeight,
          reopenOffload = false,
        )
        updateAudioOffload(exo, reopenOnPcmSwitch = false)
      }
    preloadManager = preloadBuilder.build().also { activePreloadManager = it }

    player.addListener(OshoAudioFocusListener(this, player))
    player.addAnalyticsListener(
      object : androidx.media3.exoplayer.analytics.AnalyticsListener {
        override fun onLoadStarted(
          eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
          loadEventInfo: androidx.media3.exoplayer.source.LoadEventInfo,
          mediaLoadData: androidx.media3.exoplayer.source.MediaLoadData,
        ) {
          if (
            perfFirstAudioByteMs < 0L &&
              perfPlayIssuedElapsedMs > 0L &&
              mediaLoadData.trackType == C.TRACK_TYPE_AUDIO
          ) {
            perfFirstAudioByteMs =
              (android.os.SystemClock.elapsedRealtime() - perfPlayIssuedElapsedMs).coerceAtLeast(0L)
          }
        }
      }
    )
    player.addListener(
      object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
          broadcastAudioSessionClose(lastBroadcastAudioSessionId)
          lastBroadcastAudioSessionId = audioSessionId
          broadcastAudioSessionOpen(audioSessionId)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
          if (videoSize.height > 0 && currentVideoHeight != videoSize.height) {
            currentVideoHeight = videoSize.height
            publishDspExtras()
          }
        }

        override fun onRenderedFirstFrame() {
          player.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() }?.let { id ->
            if (id == perfMediaId && perfVidFirstFrameMs < 0L && perfPlayIssuedElapsedMs > 0L) {
              perfVidFirstFrameMs =
                (android.os.SystemClock.elapsedRealtime() - perfPlayIssuedElapsedMs).coerceAtLeast(0L)
              logPerfSummaryIfReady("vid_frame1")
            }
            _firstVideoFrameMediaIdFlow.value = id
            unlockVideoCeilingIfPending(player, id, trigger = "first_frame")
          }
        }

        override fun onTracksChanged(tracks: Tracks) {
          var activeHeight = 0
          for (group in tracks.groups) {
            if (group.type == C.TRACK_TYPE_VIDEO && group.isSelected) {
              for (i in 0 until group.length) {
                if (group.isTrackSelected(i)) {
                  val h = group.getTrackFormat(i).height
                  if (h > 0) {
                    activeHeight = h
                    break
                  }
                }
              }
              if (activeHeight > 0) break
            }
          }
          if (activeHeight != currentVideoHeight) {
            currentVideoHeight = if (isVideoModeActive) activeHeight else 0
            publishDspExtras()
          }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_READY) {
            if (isRecoveringStream) {
              isRecoveringStream = false
              publishDspExtras()
            }
            val curId = player.currentMediaItem?.mediaId
            if (curId == perfMediaId && perfReadyMs < 0L && perfPlayIssuedElapsedMs > 0L) {
              perfReadyMs =
                (android.os.SystemClock.elapsedRealtime() - perfPlayIssuedElapsedMs).coerceAtLeast(0L)
              logPerfSummaryIfReady("ready_audio")
            }
            // Buffer-gated audio ramp: unlock full HQ Opus/AAC ceiling once ahead buffer >= 2.5s
            // (with 3.5s safety cap) so slow links start immediately without stalling.
            val rampTarget = pendingAudioRampMediaId
            if (rampTarget != null && curId == rampTarget) {
              pendingAudioRampMediaId = null
              audioCapReleaseJob?.cancel()
              audioCapReleaseJob =
                serviceScope.launch {
                  var waitedMs = 0L
                  while (
                    activeExoPlayer === player &&
                      player.currentMediaItem?.mediaId == rampTarget &&
                      waitedMs < 3_500L
                  ) {
                    val bufAhead = (player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)
                    if (isLocalOrCachedActive || bufAhead >= 2_500L) break
                    delay(120L)
                    waitedMs += 120L
                  }
                  if (
                    activeExoPlayer === player &&
                      player.currentMediaItem?.mediaId == rampTarget
                  ) {
                    player.trackSelectionParameters =
                      player.trackSelectionParameters
                        .buildUpon()
                        .setMaxAudioBitrate(Int.MAX_VALUE)
                        .build()
                  }
                }
            }
            maybeAttachPendingVideoAfterAudible(player)
            if (retryCount > 0 && lastRetryAtMs > 0L) {
              val elapsed = System.currentTimeMillis() - lastRetryAtMs
              if (elapsed >= 15_000L) {
                retryCount = 0
                retryResetJob?.cancel()
              } else {
                val targetMediaId = lastRetryMediaId
                retryResetJob?.cancel()
                retryResetJob =
                  serviceScope.launch {
                    delay(15_000L - elapsed)
                    if (
                      activeExoPlayer === player &&
                        player.playbackState == Player.STATE_READY &&
                        player.currentMediaItem?.mediaId == targetMediaId
                    ) {
                      retryCount = 0
                    }
                  }
              }
            }
          } else if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            retryResetJob?.cancel()
          }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
          if (isPlaying && !isLocalOrCachedActive) {
            acquireWifiLock()
          } else {
            releaseWifiLock()
          }
          if (isPlaying) {
            maybeAttachPendingVideoAfterAudible(player)
          }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
          val newId = mediaItem?.mediaId ?: ""
          currentPlayingMediaId = newId.ifBlank { null }
          if (_firstVideoFrameMediaIdFlow.value != newId) {
            _firstVideoFrameMediaIdFlow.value = null
          }
          val uriStr = mediaItem?.localConfiguration?.uri?.toString().orEmpty()
          val extras = mediaItem?.mediaMetadata?.extras
          val baseCacheKey =
            extras?.getString(EXTRA_AUDIO_CACHE_KEY)
              ?: mediaItem?.localConfiguration?.customCacheKey
              ?: ExoCacheProvider.lookupStreamCacheKey(uriStr)
          val fastRungKey = extras?.getString(EXTRA_FAST_RUNG_CACHE_KEY)
          val isDirectLocal = uriStr.startsWith("file:") || uriStr.startsWith("content:")
          isLocalOrCachedActive = isDirectLocal
          if (player.isPlaying && !isLocalOrCachedActive) acquireWifiLock() else releaseWifiLock()
          if (!isDirectLocal && (!baseCacheKey.isNullOrBlank() || !fastRungKey.isNullOrBlank())) {
            val expectedId = newId
            serviceScope.launch(Dispatchers.IO) {
              val cached =
                ExoCacheProvider.hasAnyHeadCached(
                  this@OshoPlaybackService,
                  baseCacheKey = baseCacheKey,
                  fastRungCacheKey = fastRungKey,
                )
              if (cached) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                  if (currentPlayingMediaId == expectedId) {
                    isLocalOrCachedActive = true
                    releaseWifiLock()
                  }
                }
              }
            }
          }
          runCatching { preloadManager?.setCurrentPlayingIndex(player.currentMediaItemIndex) }
          val nextIndex = player.currentMediaItemIndex + 1
          if (nextIndex in 0 until player.mediaItemCount) {
            bitmapLoader?.prefetch(player.getMediaItemAt(nextIndex).mediaMetadata.artworkUri)
          }
          if (newId != lastRetryMediaId) {
            retryJob?.cancel()
            retryJob = null
            retryResetJob?.cancel()
            retryResetJob = null
            audioCapReleaseJob?.cancel()
            audioCapReleaseJob = null
            if (pendingAudioRampMediaId != null && pendingAudioRampMediaId != newId) {
              pendingAudioRampMediaId = null
              player.trackSelectionParameters =
                player.trackSelectionParameters
                  .buildUpon()
                  .setMaxAudioBitrate(Int.MAX_VALUE)
                  .build()
            }
            lastRetryMediaId = newId
            retryCount = 0
            lastVideoErrorFallback = false
            pendingVideoUnlockMediaId = null
            if (isRecoveringStream) {
              isRecoveringStream = false
              publishDspExtras()
            }
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          if (player.mediaItemCount == 0) return
          val curItem = player.currentMediaItem
          val mediaId = curItem?.mediaId ?: ""
          if (mediaId != lastRetryMediaId) {
            lastRetryMediaId = mediaId
            retryCount = 0
          }
          if (retryCount >= 3) {
            if (isRecoveringStream) {
              isRecoveringStream = false
              publishDspExtras()
            }
            return
          }
          val resumePos = player.currentPosition.coerceAtLeast(0L)
          val wasPlayWhenReady = player.playWhenReady
          val gen = perfGeneration
          val curIdx = player.currentMediaItemIndex
          val attempt = ++retryCount
          lastRetryAtMs = System.currentTimeMillis()
          isRecoveringStream = true
          publishDspExtras()
          retryResetJob?.cancel()
          retryJob?.cancel()
          retryJob =
            serviceScope.launch {
              if (attempt == 1) delay(120L) else delay(attempt * 350L)
              if (gen != perfGeneration || player.currentMediaItem?.mediaId != mediaId) {
                return@launch
              }
              val curUri = curItem?.localConfiguration?.uri?.toString()
              val curCacheKey =
                curItem?.mediaMetadata?.extras?.getString(EXTRA_AUDIO_CACHE_KEY)
                  ?: curItem?.localConfiguration?.customCacheKey
                  ?: curUri?.let { ExoCacheProvider.lookupStreamCacheKey(it) }
              if (attempt == 1) {
                kotlinx.coroutines.withContext(Dispatchers.IO) {
                  ExoCacheProvider.invalidateVideoHeadsForEpisode(mediaId)
                }
              }
              val isHttpExpirationOrNetworkError =
                generateSequence<Throwable>(error) { it.cause }
                  .take(8)
                  .any {
                    it is HttpDataSource.InvalidResponseCodeException && it.responseCode != 416 ||
                      it is HttpDataSource.HttpDataSourceException
                  }
              if (
                attempt == 1 &&
                  !isVideoModeActive &&
                  !isHttpExpirationOrNetworkError &&
                  !curCacheKey.isNullOrBlank() &&
                  curUri != null &&
                  !curUri.startsWith("file:")
              ) {
                kotlinx.coroutines.withContext(Dispatchers.IO) {
                  ExoCacheProvider.evictCacheKey(this@OshoPlaybackService, curCacheKey)
                }
              }
              val isYt = YouTubeSpokenClient.isYouTubeSlug(mediaId) || mediaId.startsWith("ytv:")
              if (isYt && curItem != null) {
                // Never downgrade audio quality to Data Saver solely because a video track failed
                val useFallbackSaver =
                  (app.preferences.streamQualityMode == "saver") ||
                    (!isVideoModeActive && attempt >= 2)
                val curTrackKey =
                  if (curCacheKey?.startsWith("ytv_t:") == true) {
                    curCacheKey.removePrefix("ytv_t:").substringAfter(":", "").ifBlank { null }
                  } else null
                // Prioritize unthrottled NewPipe/ciphered extraction (VISIONOS/WEB) first on
                // attempt 1 so PoToken-gated 403s heal cleanly, alternating on attempt 2.
                val bundle =
                  app.youtubeClient.resolveFreshPlaybackBundle(
                    videoIdOrSlug = mediaId,
                    dataSaver = useFallbackSaver,
                    preferredTrackKey = curTrackKey,
                    preferWebCipher = (attempt % 2 == 1),
                  )
                if (gen != perfGeneration || player.currentMediaItem?.mediaId != mediaId) {
                  return@launch
                }

                val freshAudio = bundle.audioTrack
                val ytId =
                  mediaId
                    .removePrefix("ytv_t:")
                    .removePrefix("ytv_orig:")
                    .removePrefix("ytv:")
                    .removePrefix("ytc_ep:")
                    .substringBefore(":")
                val resolvedCacheKey =
                  curCacheKey ?: freshAudio?.trackKey?.let { "ytv_t:$ytId:$it" }

                if (freshAudio != null) {
                  lastRecoveredMediaId = mediaId
                  lastRecoveredAudioUrl = freshAudio.streamUrl
                  if (!resolvedCacheKey.isNullOrBlank()) {
                    ExoCacheProvider.registerAudioAbrCacheKeys(resolvedCacheKey, freshAudio)
                  }
                }

                // Record any currently selected failing video rung so retries never keep
                // hitting the exact same broken 240p/360p representation.
                if (isVideoModeActive) {
                  val selectedVidGroup =
                    player.currentTracks.groups.firstOrNull {
                      it.type == C.TRACK_TYPE_VIDEO && it.isSelected
                    }
                  if (selectedVidGroup != null) {
                    for (ti in 0 until selectedVidGroup.length) {
                      if (selectedVidGroup.isTrackSelected(ti)) {
                        val fmt = selectedVidGroup.getTrackFormat(ti)
                        val badItag = fmt.id?.removePrefix("v_")?.toIntOrNull()
                        if (badItag != null && badItag > 0) {
                          failedVideoItagsByEpisode
                            .getOrPut(mediaId) { ConcurrentHashMap.newKeySet() }
                            .add(badItag)
                        }
                        if (fmt.height > 0) {
                          failedVideoHeightsByEpisode
                            .getOrPut(mediaId) { ConcurrentHashMap.newKeySet() }
                            .add(fmt.height)
                        }
                      }
                    }
                  }
                  if (attempt >= 2) {
                    forceH264ByEpisode.add(mediaId)
                  }
                }
                val excludedItags = failedVideoItagsByEpisode[mediaId].orEmpty()
                val failedHeights = failedVideoHeightsByEpisode[mediaId].orEmpty()
                val useH264Only = forceH264ByEpisode.contains(mediaId)
                val retryVideos =
                  if (bundle.videoTracks.isNotEmpty()) {
                    AdaptiveAbrPolicy.filterRetryVideoTracks(
                      videoTracks = bundle.videoTracks,
                      excludedItags = excludedItags,
                      preferH264Only = useH264Only,
                      include240p = (app.preferences.streamQualityMode == "saver"),
                    ).ifEmpty {
                      AdaptiveAbrPolicy.filterRetryVideoTracks(
                        videoTracks = bundle.videoTracks,
                        excludedItags = emptySet(),
                        preferH264Only = useH264Only,
                        include240p = false,
                      )
                    }
                  } else emptyList()
                val retryMinH =
                  if (isVideoModeActive && retryVideos.isNotEmpty()) {
                    AdaptiveAbrPolicy.computeRetryMinHeight(retryVideos, failedHeights)
                  } else 0
                android.util.Log.i(
                  "CadenceAbr",
                  "recovery_attempt gen=$attempt id=$mediaId excluded=$excludedItags failedH=$failedHeights h264Only=$useH264Only retryMinH=${retryMinH}p rungs=${retryVideos.map { it.height }}",
                )

                // On attempts 1-2, preserve Video Mode cleanly using filtered healthy video rungs
                // (never re-clamping back down to a failed 240p/360p rung).
                if (
                  isVideoModeActive &&
                    attempt <= 2 &&
                    freshAudio != null &&
                    retryVideos.isNotEmpty()
                ) {
                  retryVideos.forEach { vt ->
                    ExoCacheProvider.registerUncachedVideoUrl(vt.streamUrl)
                    ExoCacheProvider.registerVideoEpisodeKey(vt.streamUrl, mediaId)
                  }
                  val effDur =
                    freshAudio.durationMs.takeIf { it > 0L }
                      ?: player.duration.takeIf { it > 0L }
                      ?: 0L
                  val hasMixedContainer =
                    (freshAudio.mimeType == "audio/webm") !=
                      retryVideos.any { it.mimeType == "video/webm" }
                  val dualUri =
                    if (!hasMixedContainer) {
                      DashManifestBuilder.buildDualDataUri(freshAudio, retryVideos, effDur)
                    } else null
                  val sepVideoUri =
                    if (dualUri == null) {
                      DashManifestBuilder.buildVideoDataUri(retryVideos, effDur)
                    } else null
                  val cleanExtras =
                    (curItem.mediaMetadata.extras?.let { Bundle(it) } ?: Bundle()).apply {
                      remove(EXTRA_SEPARATE_VIDEO_MPD_URI)
                      remove(EXTRA_MUXED_VIDEO_FALLBACK_URL)
                      if (!resolvedCacheKey.isNullOrBlank()) {
                        putString(EXTRA_AUDIO_CACHE_KEY, resolvedCacheKey)
                      }
                    }
                  if (dualUri != null) {
                    lastVideoErrorFallback = false
                    updateVideoTrackSelection(
                      player = player,
                      enabled = true,
                      capHeight = maxVideoHeight,
                      reopenOffload = false,
                      pinExactResolution = false,
                      skipAutoClamp = true,
                      minHeightOverride = retryMinH,
                    )
                    val refreshed =
                      curItem
                        .buildUpon()
                        .setUri(dualUri)
                        .setMimeType(MimeTypes.APPLICATION_MPD)
                        .setCustomCacheKey(null)
                        .setMediaMetadata(
                          curItem.mediaMetadata.buildUpon().setExtras(cleanExtras).build()
                        )
                        .build()
                    replaceCurrentMediaItemPreservingQueue(
                      player = player,
                      curIdx = curIdx,
                      expectedMediaId = mediaId,
                      refreshed = refreshed,
                      resumePos = resumePos,
                      wasPlayWhenReady = wasPlayWhenReady,
                    )
                    publishDspExtras()
                    return@launch
                  }
                  if (sepVideoUri != null) {
                    lastVideoErrorFallback = false
                    updateVideoTrackSelection(
                      player = player,
                      enabled = true,
                      capHeight = maxVideoHeight,
                      reopenOffload = false,
                      pinExactResolution = false,
                      skipAutoClamp = true,
                      minHeightOverride = retryMinH,
                    )
                    val audioUri =
                      DashManifestBuilder.buildDataUri(freshAudio, effDur)
                        ?: Uri.parse(freshAudio.streamUrl)
                    cleanExtras.putString(EXTRA_SEPARATE_VIDEO_MPD_URI, sepVideoUri.toString())
                    val refreshed =
                      curItem
                        .buildUpon()
                        .setUri(audioUri)
                        .setMimeType(
                          if (audioUri.scheme == DashManifestBuilder.MPD_SCHEME)
                            MimeTypes.APPLICATION_MPD
                          else null
                        )
                        .setCustomCacheKey(
                          if (audioUri.scheme == DashManifestBuilder.MPD_SCHEME) null
                          else resolvedCacheKey
                        )
                        .setMediaMetadata(
                          curItem.mediaMetadata.buildUpon().setExtras(cleanExtras).build()
                        )
                        .build()
                    replaceCurrentMediaItemPreservingQueue(
                      player = player,
                      curIdx = curIdx,
                      expectedMediaId = mediaId,
                      refreshed = refreshed,
                      resumePos = resumePos,
                      wasPlayWhenReady = wasPlayWhenReady,
                    )
                    publishDspExtras()
                    return@launch
                  }
                }

                // If Dual/Separate MPD had no video tracks or failed once, merge HQ adaptive audio
                // with muxed video-only (FilteringMediaSource strips low-bitrate muxed audio)
                if (isVideoModeActive && attempt <= 2 && freshAudio != null) {
                  val muxedUrl =
                    runCatching { app.youtubeClient.resolveMuxedVideoStreamUrl(mediaId) }
                      .getOrNull()
                  if (gen != perfGeneration || player.currentMediaItem?.mediaId != mediaId) {
                    return@launch
                  }
                  if (!muxedUrl.isNullOrBlank()) {
                    ExoCacheProvider.registerUncachedVideoUrl(muxedUrl)
                    ExoCacheProvider.registerVideoEpisodeKey(muxedUrl, mediaId)
                    lastVideoErrorFallback = false
                    val effMuxedDur =
                      freshAudio.durationMs.takeIf { it > 0L }
                        ?: player.duration.takeIf { it > 0L }
                        ?: 0L
                    val audioUri =
                      DashManifestBuilder.buildDataUri(freshAudio, effMuxedDur)
                        ?: Uri.parse(freshAudio.streamUrl)
                    val baseExtras = curItem.mediaMetadata.extras?.let { Bundle(it) } ?: Bundle()
                    baseExtras.remove(EXTRA_SEPARATE_VIDEO_MPD_URI)
                    baseExtras.putString(EXTRA_MUXED_VIDEO_FALLBACK_URL, muxedUrl)
                    if (!resolvedCacheKey.isNullOrBlank()) {
                      baseExtras.putString(EXTRA_AUDIO_CACHE_KEY, resolvedCacheKey)
                    }
                    val refreshed =
                      curItem
                        .buildUpon()
                        .setUri(audioUri)
                        .setMimeType(
                          if (audioUri.scheme == DashManifestBuilder.MPD_SCHEME)
                            MimeTypes.APPLICATION_MPD
                          else null
                        )
                        .setCustomCacheKey(
                          if (audioUri.scheme == DashManifestBuilder.MPD_SCHEME) null
                          else resolvedCacheKey
                        )
                        .setMediaMetadata(
                          curItem.mediaMetadata.buildUpon().setExtras(baseExtras).build()
                        )
                        .build()
                    replaceCurrentMediaItemPreservingQueue(
                      player = player,
                      curIdx = curIdx,
                      expectedMediaId = mediaId,
                      refreshed = refreshed,
                      resumePos = resumePos,
                      wasPlayWhenReady = wasPlayWhenReady,
                    )
                    publishDspExtras()
                    return@launch
                  }
                }

                val freshUrl = freshAudio?.streamUrl
                if (!freshUrl.isNullOrBlank()) {
                  if (isVideoModeActive) {
                    // Clear failing dual-MPD video selection only after video recovery attempts
                    // fail
                    lastVideoErrorFallback = true
                    updateVideoTrackSelection(
                      player,
                      enabled = false,
                      capHeight = maxVideoHeight,
                      reopenOffload = false,
                    )
                  }
                  val baseExtras = curItem.mediaMetadata.extras?.let { Bundle(it) } ?: Bundle()
                  baseExtras.remove(EXTRA_SEPARATE_VIDEO_MPD_URI)
                  baseExtras.remove(EXTRA_MUXED_VIDEO_FALLBACK_URL)
                  val refreshed =
                    curItem
                      .buildUpon()
                      .setUri(freshUrl)
                      .setMimeType(null)
                      .setCustomCacheKey(resolvedCacheKey)
                      .setMediaMetadata(
                        curItem.mediaMetadata.buildUpon().setExtras(baseExtras).build()
                      )
                      .build()
                  replaceCurrentMediaItemPreservingQueue(
                    player = player,
                    curIdx = curIdx,
                    expectedMediaId = mediaId,
                    refreshed = refreshed,
                    resumePos = resumePos,
                    wasPlayWhenReady = wasPlayWhenReady,
                  )
                  publishDspExtras()
                  return@launch
                }
              }
              if (gen != perfGeneration || player.currentMediaItem?.mediaId != mediaId) {
                return@launch
              }
              if (attempt >= 3) {
                isRecoveringStream = false
                publishDspExtras()
              }
              player.seekTo(resumePos)
              player.prepare()
              if (wasPlayWhenReady) player.play() else player.pause()
            }
        }
      }
    )
    if (player.audioSessionId != 0) {
      lastBroadcastAudioSessionId = player.audioSessionId
      broadcastAudioSessionOpen(player.audioSessionId)
    }

    val callback =
      object : MediaLibrarySession.Callback {
        override fun onConnect(
          session: MediaSession,
          controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
          val sessionCommands =
            MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
              .add(SessionCommand(CMD_SET_CLARITY_PRESET, Bundle.EMPTY))
              .add(SessionCommand(CMD_SET_SKIP_SILENCE, Bundle.EMPTY))
              .add(SessionCommand(CMD_SET_CENTERED_MONO, Bundle.EMPTY))
              .add(SessionCommand(CMD_SET_EQ_BANDS, Bundle.EMPTY))
              .add(SessionCommand(CMD_SET_LOUDNESS_MODE, Bundle.EMPTY))
              .add(SessionCommand(CMD_GET_DSP_TELEMETRY, Bundle.EMPTY))
              .add(SessionCommand(CMD_SET_VIDEO_MODE, Bundle.EMPTY))
              .add(SessionCommand(CMD_SET_VIDEO_QUALITY, Bundle.EMPTY))
              .add(SessionCommand(CMD_PREPARE_AUDIO_FAST_START, Bundle.EMPTY))
              .add(SessionCommand(CMD_START_PLAYBACK_BUNDLE, Bundle.EMPTY))
              .add(SessionCommand(CMD_SET_TRIM_SILENCE_MODE, Bundle.EMPTY))
              .build()
          return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            .setAvailableSessionCommands(sessionCommands)
            .build()
        }

        override fun onMediaButtonEvent(
          session: MediaSession,
          controllerInfo: MediaSession.ControllerInfo,
          intent: Intent,
        ): Boolean {
          if (app.preferences.headsetSeekInsteadOfNext) {
            val event =
              if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
              } else {
                @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
              }
            if (event != null && event.action == KeyEvent.ACTION_DOWN) {
              when (event.keyCode) {
                KeyEvent.KEYCODE_MEDIA_NEXT -> {
                  player.seekForward()
                  return true
                }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                  player.seekBack()
                  return true
                }
              }
            }
          }
          return super.onMediaButtonEvent(session, controllerInfo, intent)
        }

        override fun onCustomCommand(
          session: MediaSession,
          controller: MediaSession.ControllerInfo,
          customCommand: SessionCommand,
          args: Bundle,
        ): ListenableFuture<SessionResult> {
          when (customCommand.customAction) {
            CMD_SET_CLARITY_PRESET -> {
              val name = args.getString(ARG_PRESET) ?: ClarityPreset.OFF.name
              val preset =
                runCatching { ClarityPreset.valueOf(name) }.getOrDefault(ClarityPreset.OFF)
              currentClarityPreset = preset
              audioProcessor.clarityPreset = preset
              app.preferences.lastClarityPreset = preset
              app.preferences.setPresetForRoute(currentRouteKey, preset)
              updateAudioOffload(player, reopenOnPcmSwitch = true)
              publishDspExtras()
              return Futures.immediateFuture(
                SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
              )
            }
            CMD_SET_SKIP_SILENCE -> {
              val enable = args.getBoolean(ARG_ENABLED, false)
              val mode = if (enable) TrimSilenceMode.GENTLE else TrimSilenceMode.OFF
              trimSilenceProcessor.trimMode = mode
              app.preferences.trimSilenceMode = mode.name.lowercase()
              updateAudioOffload(player, reopenOnPcmSwitch = true)
              publishDspExtras()
              return Futures.immediateFuture(
                SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
              )
            }
            CMD_SET_TRIM_SILENCE_MODE -> {
              val raw = args.getString(ARG_TRIM_MODE) ?: TrimSilenceMode.OFF.name
              val mode =
                runCatching { TrimSilenceMode.valueOf(raw.uppercase()) }
                  .getOrDefault(TrimSilenceMode.OFF)
              trimSilenceProcessor.trimMode = mode
              app.preferences.trimSilenceMode = mode.name.lowercase()
              updateAudioOffload(player, reopenOnPcmSwitch = true)
              publishDspExtras()
              return Futures.immediateFuture(
                SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
              )
            }
            CMD_SET_CENTERED_MONO -> {
              val enable = args.getBoolean(ARG_ENABLED, false)
              audioProcessor.monoEnabled = enable
              app.preferences.centeredMonoEnabled = enable
              updateAudioOffload(player, reopenOnPcmSwitch = true)
              publishDspExtras()
              return Futures.immediateFuture(
                SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
              )
            }
            CMD_SET_EQ_BANDS -> {
              val arr = args.getFloatArray(ARG_EQ_BANDS)?.toList() ?: List(10) { 0f }
              val presetName = args.getString(ARG_EQ_PRESET) ?: "Custom"
              audioProcessor.eqBandsDb = arr
              if (arr.size == 10) {
                app.preferences.eqBandsDb10 = arr
              } else {
                app.preferences.eqBandsDb = arr
              }
              app.preferences.eqPresetName = presetName
              updateAudioOffload(player, reopenOnPcmSwitch = true)
              publishDspExtras()
              return Futures.immediateFuture(
                SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
              )
            }
            CMD_SET_LOUDNESS_MODE -> {
              val modeName = args.getString(ARG_LOUDNESS_MODE) ?: LoudnessMode.OFF.name
              val mode =
                runCatching { LoudnessMode.valueOf(modeName.uppercase()) }
                  .getOrDefault(LoudnessMode.OFF)
              audioProcessor.loudnessMode = mode
              app.preferences.loudnessMode = mode.name.lowercase()
              updateAudioOffload(player, reopenOnPcmSwitch = true)
              publishDspExtras()
              return Futures.immediateFuture(
                SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
              )
            }
            CMD_GET_DSP_TELEMETRY -> {
              return Futures.immediateFuture(
                SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
              )
            }
            CMD_SET_VIDEO_MODE -> {
              val enable = args.getBoolean(ARG_ENABLED, false)
              val capH = args.getInt(ARG_VIDEO_HEIGHT, maxVideoHeight)
              val reopenOffload = args.getBoolean(ARG_REOPEN_OFFLOAD, true)
              val pinExact = args.getBoolean(ARG_PIN_EXACT_VIDEO, false)
              val explicitMediaId = args.getString(ARG_MEDIA_ID)?.takeIf { it.isNotBlank() }
              if (explicitMediaId != null) {
                currentPlayingMediaId = explicitMediaId
              }
              if (!enable) {
                autoVideoAttachJob?.cancel()
                pendingAutoVideoMediaId = null
                reserveNoOffloadForVideo = false
              }
              updateVideoTrackSelection(
                player,
                enabled = enable,
                capHeight = capH,
                reopenOffload = reopenOffload,
                pinExactResolution = pinExact,
                resetRetryState = true,
                explicitMediaId = explicitMediaId,
              )
              return Futures.immediateFuture(
                SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
              )
            }
            CMD_SET_VIDEO_QUALITY -> {
              val capH = args.getInt(ARG_VIDEO_HEIGHT, 1080)
              val pinExact = args.getBoolean(ARG_PIN_EXACT_VIDEO, false)
              updateVideoTrackSelection(
                player,
                enabled = isVideoModeActive,
                capHeight = capH,
                reopenOffload = false,
                pinExactResolution = pinExact,
              )
              return Futures.immediateFuture(
                SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
              )
            }
            CMD_PREPARE_AUDIO_FAST_START -> {
              val maxAudioBitrate = args.getInt(ARG_MAX_AUDIO_BITRATE, Int.MAX_VALUE)
              val mediaId = args.getString(ARG_MEDIA_ID)
              audioCapReleaseJob?.cancel()
              if (maxAudioBitrate in 1 until Int.MAX_VALUE && !mediaId.isNullOrBlank()) {
                pendingAudioRampMediaId = mediaId
                player.trackSelectionParameters =
                  player.trackSelectionParameters
                    .buildUpon()
                    .setMaxAudioBitrate(maxAudioBitrate)
                    .build()
                audioCapReleaseJob =
                  serviceScope.launch {
                    delay(4_500L)
                    if (
                      activeExoPlayer === player &&
                        player.currentMediaItem?.mediaId == mediaId
                    ) {
                      pendingAudioRampMediaId = null
                      player.trackSelectionParameters =
                        player.trackSelectionParameters
                          .buildUpon()
                          .setMaxAudioBitrate(Int.MAX_VALUE)
                          .build()
                    }
                  }
              } else {
                pendingAudioRampMediaId = null
                player.trackSelectionParameters =
                  player.trackSelectionParameters
                    .buildUpon()
                    .setMaxAudioBitrate(Int.MAX_VALUE)
                    .build()
              }
              return Futures.immediateFuture(
                SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
              )
            }
            CMD_START_PLAYBACK_BUNDLE -> {
              handleStartPlaybackBundle(player, args)
              return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
          }
          return super.onCustomCommand(session, controller, customCommand, args)
        }

        override fun onGetLibraryRoot(
          session: MediaLibrarySession,
          browser: MediaSession.ControllerInfo,
          params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
          val rootItem =
            MediaItem.Builder()
              .setMediaId(BROWSE_ROOT)
              .setMediaMetadata(
                MediaMetadata.Builder()
                  .setTitle("Cadence")
                  .setIsBrowsable(true)
                  .setIsPlayable(false)
                  .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                  .build()
              )
              .build()
          return Futures.immediateFuture(LibraryResult.ofItem(rootItem, params))
        }

        override fun onGetChildren(
          session: MediaLibrarySession,
          browser: MediaSession.ControllerInfo,
          parentId: String,
          page: Int,
          pageSize: Int,
          params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
          val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
          serviceScope.launch(Dispatchers.IO) {
            val items = runCatching { loadBrowseChildren(app, parentId) }.getOrDefault(emptyList())
            future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
          }
          return future
        }

        override fun onAddMediaItems(
          mediaSession: MediaSession,
          controller: MediaSession.ControllerInfo,
          mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> {
          val future = SettableFuture.create<List<MediaItem>>()
          serviceScope.launch(Dispatchers.IO) {
            val resolved =
              mediaItems.map { item ->
                if (item.localConfiguration != null) item
                else resolveBrowsePlayableItem(app, item.mediaId) ?: item
              }
            future.set(resolved)
          }
          return future
        }

        override fun onSearch(
          session: MediaLibrarySession,
          browser: MediaSession.ControllerInfo,
          query: String,
          params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
          val future = SettableFuture.create<LibraryResult<Void>>()
          serviceScope.launch(Dispatchers.IO) {
            val hits = runCatching { searchAutoItems(app, query) }.getOrDefault(emptyList())
            session.notifySearchResultChanged(browser, query, hits.size, params)
            future.set(LibraryResult.ofVoid(params))
          }
          return future
        }

        override fun onGetSearchResult(
          session: MediaLibrarySession,
          browser: MediaSession.ControllerInfo,
          query: String,
          page: Int,
          pageSize: Int,
          params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
          val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
          serviceScope.launch(Dispatchers.IO) {
            val hits = runCatching { searchAutoItems(app, query) }.getOrDefault(emptyList())
            val slice = hits.drop(page * pageSize).take(pageSize)
            future.set(LibraryResult.ofItemList(ImmutableList.copyOf(slice), params))
          }
          return future
        }
      }

    val launchIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val sessionActivityPendingIntent =
      PendingIntent.getActivity(
        this,
        0,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    setListener(OshoMediaServiceListener(this, sessionActivityPendingIntent))

    val notificationProvider =
      DefaultMediaNotificationProvider.Builder(this).build().apply {
        setSmallIcon(com.oshostream.app.R.drawable.ic_stat_osho)
      }
    setMediaNotificationProvider(notificationProvider)

    val sessionBitmapLoader = CoilBitmapLoader(this, serviceScope).also { bitmapLoader = it }
    mediaSession =
      MediaLibrarySession.Builder(this, player, callback)
        .setBitmapLoader(sessionBitmapLoader)
        .setSessionActivity(sessionActivityPendingIntent)
        .build()

    publishDspExtras()
    setupAudioRouteMonitoring(app, player)
    liveCapsuleController = LiveCapsuleOverlayController(this, serviceScope).also { it.start() }
    LiveCapsuleBridge.setSettingEnabled(app.preferences.liveCapsuleEnabled)
    serviceScope.launch(Dispatchers.IO) { ExoCacheProvider.getCache(this@OshoPlaybackService) }
  }

  private suspend fun loadCachedBrowseHome(app: OshoStreamApp): HomeRecommendations? {
    val cachedRow = app.database.oshoDao().getHomeFeedCache("home_all") ?: return null
    val key = "${cachedRow.cachedAt}:${cachedRow.payloadJson.length}:${cachedRow.payloadJson.hashCode()}"
    if (key == cachedBrowseHomeKey) {
      return cachedBrowseHome
    }
    val parsed =
      runCatching { browseJson.decodeFromString<HomeRecommendations>(cachedRow.payloadJson) }
        .getOrNull()
    cachedBrowseHomeKey = key
    cachedBrowseHome = parsed
    return parsed
  }

  private fun replaceCurrentMediaItemPreservingQueue(
    player: ExoPlayer,
    curIdx: Int,
    expectedMediaId: String,
    refreshed: MediaItem,
    resumePos: Long,
    wasPlayWhenReady: Boolean,
  ) {
    if (
      player.mediaItemCount > 1 &&
        curIdx in 0 until player.mediaItemCount &&
        player.getMediaItemAt(curIdx).mediaId == expectedMediaId
    ) {
      player.replaceMediaItem(curIdx, refreshed)
      player.seekTo(curIdx, resumePos)
    } else {
      player.setMediaItem(refreshed, resumePos)
    }
    player.prepare()
    if (wasPlayWhenReady) player.play() else player.pause()
  }

  private suspend fun loadBrowseChildren(app: OshoStreamApp, parentId: String): List<MediaItem> {
    if (
      app.authSessionManager.authState.value.status ==
        com.oshostream.app.data.local.AuthStatus.SIGNED_OUT
    ) {
      return emptyList()
    }
    val dao = app.database.oshoDao()
    fun folderItem(id: String, title: String, subtitle: String): MediaItem =
      MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
          MediaMetadata.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
            .build()
        )
        .build()

    return when {
      parentId == BROWSE_ROOT ->
        listOf(
          folderItem(BROWSE_CONTINUE, "Continue Listening", "Resume recent talks"),
          folderItem(BROWSE_RECOMMENDED, "For You & Trending", "Personalized podcasts & talks"),
          folderItem(BROWSE_MIXES, "Made For You Mixes", "Curated cross-source mixes"),
          folderItem(BROWSE_DOWNLOADS, "Offline Downloads", "Play without internet"),
          folderItem(BROWSE_PLAYLISTS, "Custom Playlists", "Your curated mixes"),
          folderItem(BROWSE_SAVED, "Saved Library", "Your saved series & books"),
        )
      parentId == BROWSE_RECOMMENDED -> {
        val homeRec = loadCachedBrowseHome(app)
        val picks =
          ((homeRec?.trendingPodcasts.orEmpty() + homeRec?.standoutOshoEpisodes.orEmpty()))
            .distinctBy { it.slug }
            .take(25)
        picks.map { ep ->
          MediaItem.Builder()
            .setMediaId(ep.slug)
            .setUri(ep.audioUrl.ifBlank { ep.slug })
            .setMediaMetadata(
              MediaMetadata.Builder()
                .setTitle(ep.title)
                .setArtist(ep.seriesTitle.ifBlank { ep.language })
                .setArtworkUri(ep.imageUrl?.let { Uri.parse(it) })
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
                .build()
            )
            .build()
        }
      }
      parentId == BROWSE_MIXES -> {
        val homeRec = loadCachedBrowseHome(app)
        homeRec?.madeForYouMixes.orEmpty().map { mix ->
          folderItem("mix:${mix.id}", mix.title, mix.subtitle.ifBlank { mix.badge })
        }
      }
      parentId.startsWith("mix:") -> {
        val mixId = parentId.removePrefix("mix:")
        val homeRec = loadCachedBrowseHome(app)
        val mix = homeRec?.madeForYouMixes?.firstOrNull { it.id == mixId }
        mix?.seriesList.orEmpty().take(15).map { s ->
          folderItem("ser:${s.slug}", s.title, s.language)
        }
      }
      parentId == BROWSE_CONTINUE -> {
        dao.observeContinueListening().first().take(20).map { prog ->
          MediaItem.Builder()
            .setMediaId(prog.episodeSlug)
            .setUri(prog.audioUrl)
            .setMediaMetadata(
              MediaMetadata.Builder()
                .setTitle(prog.episodeTitle)
                .setArtist(prog.seriesTitle)
                .setArtworkUri(prog.imageUrl?.let { Uri.parse(it) })
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
                .build()
            )
            .build()
        }
      }
      parentId == BROWSE_DOWNLOADS -> {
        dao.observeAllDownloads().first().take(30).map { dl ->
          MediaItem.Builder()
            .setMediaId(dl.episodeSlug)
            .setUri(Uri.fromFile(java.io.File(dl.localPath)))
            .setMediaMetadata(
              MediaMetadata.Builder()
                .setTitle(dl.episodeTitle)
                .setArtist(dl.seriesTitle)
                .setArtworkUri(dl.imageUrl?.let { Uri.parse(it) })
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
                .build()
            )
            .build()
        }
      }
      parentId == BROWSE_PLAYLISTS -> {
        dao.getAllPlaylistsList().map { pl ->
          folderItem("pl:${pl.playlistId}", pl.name, pl.description.ifBlank { "Playlist" })
        }
      }
      parentId.startsWith("pl:") -> {
        val pid = parentId.removePrefix("pl:")
        dao.getTracksForPlaylist(pid).map { tr ->
          MediaItem.Builder()
            .setMediaId(tr.episodeSlug)
            .setUri(tr.audioUrl)
            .setMediaMetadata(
              MediaMetadata.Builder()
                .setTitle(tr.episodeTitle)
                .setArtist(tr.seriesTitle)
                .setArtworkUri(tr.imageUrl?.let { Uri.parse(it) })
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
                .build()
            )
            .build()
        }
      }
      parentId == BROWSE_SAVED -> {
        dao.observeSavedSeries().first().map { s ->
          folderItem("ser:${s.seriesSlug}", s.title, "${s.episodeCount} talks")
        }
      }
      parentId.startsWith("ser:") -> {
        val slug = parentId.removePrefix("ser:")
        dao.getEpisodesForSeries(slug).take(40).map { ep ->
          MediaItem.Builder()
            .setMediaId(ep.slug)
            .setUri(ep.audioUrl)
            .setMediaMetadata(
              MediaMetadata.Builder()
                .setTitle(ep.title)
                .setArtist(ep.seriesTitle)
                .setArtworkUri(ep.imageUrl?.let { Uri.parse(it) })
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
                .build()
            )
            .build()
        }
      }
      else -> emptyList()
    }
  }

  private suspend fun searchAutoItems(app: OshoStreamApp, rawQuery: String): List<MediaItem> {
    val q = rawQuery.trim()
    if (q.isBlank()) return emptyList()
    if (
      app.authSessionManager.authState.value.status ==
        com.oshostream.app.data.local.AuthStatus.SIGNED_OUT
    ) {
      return emptyList()
    }
    val dao = app.database.oshoDao()
    val dlHits =
      dao.searchDownloadsForAuto(q).map { dl ->
        MediaItem.Builder()
          .setMediaId(dl.episodeSlug)
          .setUri(Uri.fromFile(java.io.File(dl.localPath)))
          .setMediaMetadata(
            MediaMetadata.Builder()
              .setTitle(dl.episodeTitle)
              .setArtist(dl.seriesTitle)
              .setArtworkUri(dl.imageUrl?.let { Uri.parse(it) })
              .setIsBrowsable(false)
              .setIsPlayable(true)
              .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
              .build()
          )
          .build()
      }
    val ftsQuery =
      q.trim()
        .split(Regex("\\s+"))
        .map { it.replace(Regex("[^\\p{L}\\p{N}]"), "") }
        .filter { it.isNotBlank() }
        .joinToString(" ") { "${it}*" }
    val dlIdSet = dlHits.mapTo(HashSet(dlHits.size)) { it.mediaId }
    val epHits =
      (if (ftsQuery.isNotBlank()) {
          runCatching { dao.searchCachedEpisodesForAutoFts(ftsQuery) }
            .getOrElse { dao.searchCachedEpisodesForAuto(q) }
        } else {
          dao.searchCachedEpisodesForAuto(q)
        })
        .filter { ep -> ep.slug !in dlIdSet }
        .map { ep ->
          MediaItem.Builder()
            .setMediaId(ep.slug)
            .setUri(ep.audioUrl)
            .setMediaMetadata(
              MediaMetadata.Builder()
                .setTitle(ep.title)
                .setArtist(ep.seriesTitle)
                .setArtworkUri(ep.imageUrl?.let { Uri.parse(it) })
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
                .build()
            )
            .build()
        }
    return (dlHits + epHits).take(30)
  }

  private suspend fun resolveBrowsePlayableItem(app: OshoStreamApp, mediaId: String): MediaItem? {
    if (
      app.authSessionManager.authState.value.status ==
        com.oshostream.app.data.local.AuthStatus.SIGNED_OUT
    ) {
      return null
    }
    val dao = app.database.oshoDao()
    val dl = dao.getDownload(mediaId)
    val prog = dao.getProgress(mediaId)
    val cached = dao.getEpisodeCache(mediaId)
    val rawUrl =
      when {
        dl != null && java.io.File(dl.localPath).exists() ->
          Uri.fromFile(java.io.File(dl.localPath)).toString()
        app.preferences.offlineModeEnabled -> ""
        YouTubeSpokenClient.isYouTubeSlug(mediaId) ->
          runCatching { app.youtubeClient.resolveAudioStreamUrl(mediaId) }.getOrNull() ?: ""
        else -> cached?.audioUrl ?: prog?.audioUrl ?: ""
      }
    if (rawUrl.isBlank()) return null
    return MediaItem.Builder()
      .setMediaId(mediaId)
      .setUri(rawUrl)
      .setMediaMetadata(
        MediaMetadata.Builder()
          .setTitle(dl?.episodeTitle ?: cached?.title ?: prog?.episodeTitle ?: "Discourse")
          .setArtist(dl?.seriesTitle ?: cached?.seriesTitle ?: prog?.seriesTitle ?: "Cadence")
          .setIsPlayable(true)
          .build()
      )
      .build()
  }

  private fun detectRouteKey(am: AudioManager?): String {
    val outputs = am?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) ?: return "speaker"
    return detectRouteKey(outputs)
  }

  private fun detectRouteKey(outputs: Array<out AudioDeviceInfo>): String {
    return when {
      outputs.any {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
          it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
      } -> "car_bt"
      outputs.any {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
          it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
          it.type == AudioDeviceInfo.TYPE_USB_HEADSET
      } -> "headphones"
      else -> "speaker"
    }
  }

  private fun detectRouteDeviceName(am: AudioManager?, routeKey: String): String {
    val outputs = am?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) ?: return routeLabelFor(routeKey)
    return detectRouteDeviceName(outputs, routeKey)
  }

  private fun detectRouteDeviceName(
    outputs: Array<out AudioDeviceInfo>,
    routeKey: String,
  ): String {
    val matched =
      when (routeKey) {
        "car_bt" ->
          outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
              it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
          }
        "headphones" ->
          outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
              it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
              it.type == AudioDeviceInfo.TYPE_USB_HEADSET
          }
        else -> null
      }
    val product = matched?.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
    return product ?: routeLabelFor(routeKey)
  }

  private fun routeLabelFor(key: String): String =
    when (key) {
      "car_bt" -> "Bluetooth Audio"
      "headphones" -> "Wired / USB Headphones"
      else -> "Phone Speaker"
    }

  private fun detectNetworkClass(): AdaptiveAbrPolicy.NetworkClass {
    val hostApp = application as OshoStreamApp
    if (hostApp.preferences.streamQualityMode == "saver") {
      return AdaptiveAbrPolicy.NetworkClass.DATA_SAVER
    }
    return runCatching {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val net = cm?.activeNetwork
        val caps = net?.let { cm.getNetworkCapabilities(it) }
        when {
          caps == null -> AdaptiveAbrPolicy.NetworkClass.CELLULAR_SLOW
          !cm.isActiveNetworkMetered ||
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) ->
            AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED
          caps.linkDownstreamBandwidthKbps >= 6_000 ->
            AdaptiveAbrPolicy.NetworkClass.CELLULAR_FAST
          else -> AdaptiveAbrPolicy.NetworkClass.CELLULAR_SLOW
        }
      }
      .getOrDefault(AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED)
  }

  private fun readLinkDownstreamKbps(): Int =
    runCatching {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        cm?.activeNetwork?.let { cm.getNetworkCapabilities(it)?.linkDownstreamBandwidthKbps } ?: 0
      }
      .getOrDefault(0)

  @OptIn(UnstableApi::class)
  private fun unlockVideoCeilingIfPending(player: ExoPlayer, mediaId: String, trigger: String) {
    val pending = pendingVideoUnlockMediaId ?: return
    if (pending != mediaId || !isVideoModeActive || activeExoPlayer !== player) return
    pendingVideoUnlockMediaId = null
    videoCapReleaseJob?.cancel()
    val elapsed = (System.currentTimeMillis() - videoStartupStartedAtMs).coerceAtLeast(0L)
    val releaseBuilder = player.trackSelectionParameters.buildUpon()
    if (maxVideoHeight > 0) {
      releaseBuilder.setMaxVideoSize(3840, maxVideoHeight).setMinVideoSize(0, 0)
    } else {
      releaseBuilder.clearVideoSizeConstraints()
    }
    player.trackSelectionParameters = releaseBuilder.build()
    android.util.Log.i(
      "CadenceAbr",
      "frame1_unlock trigger=$trigger id=$mediaId +${elapsed}ms unlockedCapH=${if (maxVideoHeight > 0) maxVideoHeight else 2160}",
    )
  }

  @OptIn(UnstableApi::class)
  private fun updateVideoTrackSelection(
    player: ExoPlayer,
    enabled: Boolean,
    capHeight: Int,
    reopenOffload: Boolean,
    pinExactResolution: Boolean = false,
    resetRetryState: Boolean = false,
    skipAutoClamp: Boolean = false,
    minHeightOverride: Int = 0,
    explicitMediaId: String? = null,
  ) {
    val wasEnabled = isVideoModeActive
    isVideoModeActive = enabled
    isVideoLoadProfileActive = enabled
    if (resetRetryState) {
      retryJob?.cancel()
      retryJob = null
      retryResetJob?.cancel()
      retryResetJob = null
      retryCount = 0
    }
    if (enabled) lastVideoErrorFallback = false
    trimSilenceProcessor.suspendForVideo = enabled
    maxVideoHeight = capHeight.coerceAtLeast(0)
    if (!enabled) {
      currentVideoHeight = 0
      pendingVideoUnlockMediaId = null
      videoCapReleaseJob?.cancel()
    }

    // Network-aware fast-start ABR cap: starts at 720p on fast Wi-Fi/5G, 480p on 4G, 360p on
    // slow/saver (never forcing broken 240p on healthy networks), then unlocks full device
    // ceiling immediately on onRenderedFirstFrame().
    val netClass = detectNetworkClass()
    val hostApp = application as OshoStreamApp
    activeNetClass = netClass
    val liveEstBps =
      activeBandwidthMeter?.bitrateEstimate?.takeIf { it > 0L }
        ?: AdaptiveAbrPolicy.estimateInitialBitrateBps(
          networkClass = netClass,
          persistedEmaBps =
            if (netClass == AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED) {
              hostApp.preferences.lastWifiBandwidthBps
            } else {
              hostApp.preferences.lastCellularBandwidthBps
            },
          linkDownstreamKbps = readLinkDownstreamKbps(),
        )
    val startupCapH =
      AdaptiveAbrPolicy.selectStartupMaxHeight(netClass, liveEstBps, maxVideoHeight)
    val isAutoSwitchStart =
      enabled &&
        !wasEnabled &&
        !pinExactResolution &&
        !skipAutoClamp &&
        (maxVideoHeight == 0 || maxVideoHeight > startupCapH)
    val initialHeightCap = if (isAutoSwitchStart) startupCapH else maxVideoHeight

    val builder =
      player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !enabled)
    if (initialHeightCap > 0) {
      val maxW = if (isAutoSwitchStart) (initialHeightCap * 16) / 9 + 16 else 3840
      builder.setMaxVideoSize(maxW, initialHeightCap)
      val minH =
        when {
          pinExactResolution && enabled -> (initialHeightCap * 0.85f).toInt()
          minHeightOverride > 0 && enabled -> minHeightOverride.coerceAtMost(initialHeightCap)
          else -> 0
        }
      builder.setMinVideoSize(0, minH)
    } else if (minHeightOverride > 0 && enabled) {
      builder.setMinVideoSize(0, minHeightOverride).setMaxVideoSize(3840, 2160)
    } else {
      builder.clearVideoSizeConstraints()
    }
    player.trackSelectionParameters = builder.build()

    if (isAutoSwitchStart) {
      val curId = explicitMediaId ?: currentPlayingMediaId ?: player.currentMediaItem?.mediaId
      pendingVideoUnlockMediaId = curId
      videoStartupStartedAtMs = System.currentTimeMillis()
      android.util.Log.i(
        "CadenceAbr",
        "startup_cap id=$curId net=$netClass estBps=$liveEstBps startupCapH=${startupCapH}p targetCapH=${maxVideoHeight}p",
      )
      videoCapReleaseJob?.cancel()
      videoCapReleaseJob =
        serviceScope.launch {
          // Safety timeout only in case video surface is detached (e.g. minimized audio-first).
          // Keep generous (5s) so 720p renders frame 1 before upgrading to 1080p/1440p.
          delay(5_000L)
          if (
            !curId.isNullOrBlank() &&
              player.isPlaying &&
              activePlayerViewRef?.get()?.isShown == true
          ) {
            unlockVideoCeilingIfPending(player, curId, trigger = "safety_timeout")
          }
        }
    } else {
      pendingVideoUnlockMediaId = null
      videoCapReleaseJob?.cancel()
    }

    // Never call player.seekTo(curPos) on Audio <-> Video toggle: keeping AudioTrack intact
    // preserves 100% seamless audio continuity, prevents 22ms fade dips, and keeps biquad/RMS DSP
    // warm.
    updateAudioOffload(player, reopenOnPcmSwitch = false)
    publishDspExtras()
  }

  @OptIn(UnstableApi::class)
  private fun handleStartPlaybackBundle(player: ExoPlayer, args: Bundle) {
    val mediaId = args.getString(ARG_MEDIA_ID).orEmpty()
    val uriStr = args.getString(ARG_MEDIA_URI).orEmpty()
    if (mediaId.isBlank() || uriStr.isBlank()) return

    val mimeType = args.getString(ARG_MEDIA_MIME_TYPE)?.takeIf { it.isNotBlank() }
    val baseCacheKey = args.getString(ARG_MEDIA_CACHE_KEY)?.takeIf { it.isNotBlank() }
    val fastRungCacheKey = args.getString(ARG_FAST_RUNG_CACHE_KEY)?.takeIf { it.isNotBlank() }
    val title = args.getString(ARG_MEDIA_TITLE).orEmpty()
    val artist = args.getString(ARG_MEDIA_ARTIST).orEmpty()
    val album = args.getString(ARG_MEDIA_ALBUM).orEmpty()
    val artworkUriStr = args.getString(ARG_MEDIA_ARTWORK_URI)?.takeIf { it.isNotBlank() }
    val sepVideoMpdUri = args.getString(ARG_SEPARATE_VIDEO_MPD_URI)?.takeIf { it.isNotBlank() }
    val muxedFallbackUrl = args.getString(ARG_MUXED_VIDEO_FALLBACK_URL)?.takeIf { it.isNotBlank() }
    val startPosMs = args.getLong(ARG_START_POSITION_MS, 0L).coerceAtLeast(0L)
    val speed = args.getFloat(ARG_PLAYBACK_SPEED, 1.0f).coerceIn(0.5f, 2.5f)
    val wantVideoAfterAudible = args.getBoolean(ARG_WANT_VIDEO_AFTER_AUDIBLE, false)
    val videoCapHeight = args.getInt(ARG_VIDEO_HEIGHT, maxVideoHeight).coerceAtLeast(0)
    val pinExact = args.getBoolean(ARG_PIN_EXACT_VIDEO, false)
    val maxAudioBitrate = args.getInt(ARG_MAX_AUDIO_BITRATE, Int.MAX_VALUE)
    val isHeadCached = args.getBoolean(ARG_IS_HEAD_CACHED, false)
    val incomingGen = args.getLong(ARG_PERF_GEN, 0L)

    if (lastLoadedMediaId == mediaId && incomingGen == perfGeneration && perfGeneration > 0L) {
      perfReloadCount++
    } else {
      perfGeneration = incomingGen
      perfMediaId = mediaId
      perfTapElapsedMs = args.getLong(ARG_PERF_TAP_ELAPSED_MS, 0L)
      perfPlayIssuedElapsedMs = android.os.SystemClock.elapsedRealtime()
      perfFirstAudioByteMs = -1L
      perfReadyMs = -1L
      perfVidAttachMs = -1L
      perfVidFirstFrameMs = -1L
      perfReloadCount = 0
      perfCacheLabel = args.getString(ARG_PERF_CACHE_LABEL).orEmpty().ifBlank { "NONE" }
      perfResolverWinner = args.getString(ARG_PERF_WINNER).orEmpty().ifBlank { "local" }
      perfSummaryLogged = false
      perfVidFrameLogged = false
    }
    lastLoadedMediaId = mediaId
    currentPlayingMediaId = mediaId
    isLocalOrCachedActive = isHeadCached || uriStr.startsWith("file:") || uriStr.startsWith("content:")
    reserveNoOffloadForVideo = wantVideoAfterAudible

    // Audio-First invariant: ALWAYS start on audioLoadControl with TRACK_TYPE_VIDEO disabled so
    // ExoPlayer fetches 0 video bytes before first audible PCM sample.
    autoVideoAttachJob?.cancel()
    audioCapReleaseJob?.cancel()
    retryJob?.cancel()
    retryResetJob?.cancel()
    retryCount = 0
    lastVideoErrorFallback = false
    isVideoLoadProfileActive = false
    isVideoModeActive = false
    currentVideoHeight = 0
    maxVideoHeight = videoCapHeight
    pendingVideoUnlockMediaId = null
    videoCapReleaseJob?.cancel()

    if (wantVideoAfterAudible) {
      pendingAutoVideoMediaId = mediaId
      pendingAutoVideoCapHeight = videoCapHeight
      pendingAutoVideoPinExact = pinExact
      pendingAutoVideoStartPosMs = startPosMs
    } else {
      pendingAutoVideoMediaId = null
    }

    val paramsBuilder =
      player.trackSelectionParameters
        .buildUpon()
        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
        .setMaxAudioBitrate(if (maxAudioBitrate in 1 until Int.MAX_VALUE) maxAudioBitrate else Int.MAX_VALUE)
    if (maxAudioBitrate in 1 until Int.MAX_VALUE) {
      pendingAudioRampMediaId = mediaId
      audioCapReleaseJob =
        serviceScope.launch {
          delay(4_500L)
          if (
            activeExoPlayer === player &&
              player.currentMediaItem?.mediaId == mediaId
          ) {
            pendingAudioRampMediaId = null
            player.trackSelectionParameters =
              player.trackSelectionParameters.buildUpon().setMaxAudioBitrate(Int.MAX_VALUE).build()
          }
        }
    } else {
      pendingAudioRampMediaId = null
    }
    val pcmProcessingActive =
      audioProcessor.isAnyProcessingEnabled() || trimSilenceProcessor.isEnabled()
    val allowOffload = !pcmProcessingActive && !wantVideoAfterAudible
    lastAllowOffload = allowOffload
    paramsBuilder.setAudioOffloadPreferences(
      TrackSelectionParameters.AudioOffloadPreferences.Builder()
        .setAudioOffloadMode(
          if (allowOffload) {
            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
          } else {
            AUDIO_OFFLOAD_MODE_DISABLED
          }
        )
        .setIsSpeedChangeSupportRequired(true)
        .setIsGaplessSupportRequired(true)
        .build()
    )
    player.trackSelectionParameters = paramsBuilder.build()

    val extras =
      Bundle().apply {
        if (!baseCacheKey.isNullOrBlank()) putString(EXTRA_AUDIO_CACHE_KEY, baseCacheKey)
        if (!fastRungCacheKey.isNullOrBlank()) putString(EXTRA_FAST_RUNG_CACHE_KEY, fastRungCacheKey)
        if (!sepVideoMpdUri.isNullOrBlank()) putString(EXTRA_SEPARATE_VIDEO_MPD_URI, sepVideoMpdUri)
        if (!muxedFallbackUrl.isNullOrBlank()) putString(EXTRA_MUXED_VIDEO_FALLBACK_URL, muxedFallbackUrl)
      }
    val metadata =
      MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist.ifBlank { "Cadence" })
        .setAlbumTitle(album)
        .setExtras(extras)
        .apply { if (artworkUriStr != null) setArtworkUri(Uri.parse(artworkUriStr)) }
        .build()
    val item =
      MediaItem.Builder()
        .setMediaId(mediaId)
        .setUri(Uri.parse(uriStr))
        .setMediaMetadata(metadata)
        .apply {
          if (mimeType != null) setMimeType(mimeType)
          else if (!baseCacheKey.isNullOrBlank()) setCustomCacheKey(baseCacheKey)
        }
        .build()
    val curIdx = player.currentMediaItemIndex
    if (
      player.mediaItemCount > 1 &&
        curIdx in 0 until player.mediaItemCount &&
        player.getMediaItemAt(curIdx).mediaId == mediaId
    ) {
      player.replaceMediaItem(curIdx, item)
      player.seekTo(curIdx, startPosMs)
    } else {
      player.setMediaItem(item, startPosMs)
    }
    player.setPlaybackSpeed(speed)
    player.prepare()
    player.play()
  }

  /**
   * Seamlessly enables `TRACK_TYPE_VIDEO` inside the already-prepared dual-MPD/MergingMediaSource
   * the moment real audio playback is confirmed — 0 ms AudioTrack interruption, 0 reloads.
   */
  @OptIn(UnstableApi::class)
  private fun maybeAttachPendingVideoAfterAudible(player: ExoPlayer) {
    val targetId = pendingAutoVideoMediaId ?: return
    if (player.currentMediaItem?.mediaId != targetId) return
    if (autoVideoAttachJob?.isActive == true) return
    autoVideoAttachJob =
      serviceScope.launch {
        var waitedMs = 0L
        var audibleReady = false
        while (
          activeExoPlayer === player &&
            pendingAutoVideoMediaId == targetId &&
            player.currentMediaItem?.mediaId == targetId &&
            waitedMs < 4_000L
        ) {
          val bufAhead = (player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)
          val posAdvance = (player.currentPosition - pendingAutoVideoStartPosMs).coerceAtLeast(0L)
          val audibleOk =
            player.playbackState == Player.STATE_READY &&
              player.isPlaying &&
              (isLocalOrCachedActive || posAdvance >= 80L || bufAhead >= 800L)
          if (audibleOk) {
            audibleReady = true
            break
          }
          delay(40L)
          waitedMs += 40L
        }
        if (
          !audibleReady ||
            activeExoPlayer !== player ||
            pendingAutoVideoMediaId != targetId ||
            player.currentMediaItem?.mediaId != targetId
        ) {
          // Keep pendingAutoVideoMediaId armed until playback actually becomes READY & playing.
          return@launch
        }
        pendingAutoVideoMediaId = null
        perfVidAttachMs =
          if (perfPlayIssuedElapsedMs > 0L) {
            (android.os.SystemClock.elapsedRealtime() - perfPlayIssuedElapsedMs).coerceAtLeast(0L)
          } else -1L
        updateVideoTrackSelection(
          player = player,
          enabled = true,
          capHeight = pendingAutoVideoCapHeight,
          reopenOffload = false,
          pinExactResolution = pendingAutoVideoPinExact,
          explicitMediaId = targetId,
        )
      }
  }

  private fun logPerfSummaryIfReady(trigger: String) {
    if (perfMediaId.isBlank() || perfPlayIssuedElapsedMs <= 0L) return
    if (trigger == "vid_frame1") {
      if (perfVidFrameLogged) return
      perfVidFrameLogged = true
      android.util.Log.i(
        "CadencePlayPerf",
        "v2_vid gen=$perfGeneration slug=$perfMediaId trigger=vid_frame1 play->vidAttach=${perfVidAttachMs}ms play->vidFrame1=${perfVidFirstFrameMs}ms reloads=$perfReloadCount",
      )
      return
    }
    if (perfSummaryLogged) return
    perfSummaryLogged = true
    val tapToPlay =
      if (perfTapElapsedMs > 0L) (perfPlayIssuedElapsedMs - perfTapElapsedMs).coerceAtLeast(0L) else -1L
    val totalAudible =
      if (tapToPlay >= 0L && perfReadyMs >= 0L) tapToPlay + perfReadyMs else -1L
    android.util.Log.i(
      "CadencePlayPerf",
      "v2 gen=$perfGeneration slug=$perfMediaId trigger=$trigger cache=$perfCacheLabel winner=$perfResolverWinner tap->play=${tapToPlay}ms play->firstByte=${perfFirstAudioByteMs}ms play->ready=${perfReadyMs}ms total->ready=${totalAudible}ms play->vidAttach=${perfVidAttachMs}ms play->vidFrame1=${perfVidFirstFrameMs}ms reloads=$perfReloadCount",
    )
  }

  @OptIn(UnstableApi::class)
  private fun updateAudioOffload(player: ExoPlayer, reopenOnPcmSwitch: Boolean) {
    val pcmProcessingActive =
      audioProcessor.isAnyProcessingEnabled() || trimSilenceProcessor.isEnabled()
    val dspStateChanged = lastPcmProcessingActive != pcmProcessingActive
    lastPcmProcessingActive = pcmProcessingActive

    val allowOffload = !pcmProcessingActive && !isVideoModeActive && !reserveNoOffloadForVideo
    lastAllowOffload = allowOffload

    val offloadMode =
      if (allowOffload) {
        TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
      } else {
        AUDIO_OFFLOAD_MODE_DISABLED
      }
    val offloadPrefs =
      TrackSelectionParameters.AudioOffloadPreferences.Builder()
        .setAudioOffloadMode(offloadMode)
        .setIsSpeedChangeSupportRequired(true)
        .setIsGaplessSupportRequired(true)
        .build()
    player.trackSelectionParameters =
      player.trackSelectionParameters.buildUpon().setAudioOffloadPreferences(offloadPrefs).build()

    // Force AudioSink / pipeline recreation ONLY when user toggles DSP / TrimSilence,
    // never during Audio <-> Video toggles.
    if (
      reopenOnPcmSwitch &&
        dspStateChanged &&
        player.mediaItemCount > 0 &&
        player.playbackState != Player.STATE_IDLE
    ) {
      val pos = player.currentPosition.coerceAtLeast(0L)
      val resumePlay = player.playWhenReady
      val params = player.playbackParameters
      player.stop()
      player.playbackParameters = params
      player.seekTo(pos)
      player.prepare()
      player.playWhenReady = resumePlay
    }
  }

  @OptIn(UnstableApi::class)
  private fun buildTelemetryBundle(): Bundle {
    val t = audioProcessor.getTelemetry()
    return Bundle().apply {
      putString(EXTRA_ACTIVE_PRESET, t.preset.name)
      putString(EXTRA_ROUTE_KEY, currentRouteKey)
      putString(EXTRA_ROUTE_LABEL, currentDeviceName)
      putString(EXTRA_BT_DEVICE_NAME, currentDeviceName)
      putString(EXTRA_LOUDNESS_MODE, audioProcessor.loudnessMode.name)
      putInt(EXTRA_DSP_SAMPLE_RATE, t.sampleRateHz)
      putInt(EXTRA_DSP_CHANNELS, t.channelCount)
      putBoolean(EXTRA_DSP_FLOAT, t.isFloatPipeline)
      putFloat(EXTRA_DSP_GR_DB, t.gainReductionDb)
      putFloat(EXTRA_DSP_LEVEL_DB, t.outputLevelDb)
      putLong(EXTRA_DSP_FRAMES, t.processedFrames)
      putBoolean(EXTRA_OFFLOAD_MODE, lastAllowOffload)
      putBoolean(EXTRA_VIDEO_ACTIVE, isVideoModeActive)
      putInt(EXTRA_VIDEO_HEIGHT, currentVideoHeight)
      putBoolean(EXTRA_VIDEO_FALLBACK, lastVideoErrorFallback)
      putBoolean(EXTRA_RECOVERING, isRecoveringStream)
      if (!lastRecoveredMediaId.isNullOrBlank() && !lastRecoveredAudioUrl.isNullOrBlank()) {
        putString(EXTRA_RECOVERED_MEDIA_ID, lastRecoveredMediaId)
        putString(EXTRA_RECOVERED_AUDIO_URL, lastRecoveredAudioUrl)
      }
      putLong(EXTRA_DSP_TRIM_SAVED_MS, trimSilenceProcessor.getTotalTrimmedMs())
      putString(EXTRA_TRIM_MODE, trimSilenceProcessor.trimMode.name)
    }
  }

  private fun publishDspExtras() {
    mediaSession?.setSessionExtras(buildTelemetryBundle())
  }

  private fun broadcastAudioSessionOpen(sessionId: Int) {
    if (sessionId == 0) return
    runCatching {
      sendBroadcast(
        Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
          putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
          putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
          putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        }
      )
    }
  }

  private fun broadcastAudioSessionClose(sessionId: Int) {
    if (sessionId == 0) return
    runCatching {
      sendBroadcast(
        Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
          putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
          putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
        }
      )
    }
  }

  private fun setupAudioRouteMonitoring(app: OshoStreamApp, player: ExoPlayer) {
    val am = audioManager ?: return
    val updateRoute = {
      val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
      currentRouteKey = detectRouteKey(outputs)
      currentDeviceName = detectRouteDeviceName(outputs, currentRouteKey)
      if (app.preferences.outputAwareClarityEnabled) {
        val preset = app.preferences.getPresetForRoute(currentRouteKey)
        currentClarityPreset = preset
        audioProcessor.clarityPreset = preset
        app.preferences.lastClarityPreset = preset
        // Update offload prefs without tearing down active audio sink during route handoff
        updateAudioOffload(player, reopenOnPcmSwitch = !player.isPlaying)
      }
      publishDspExtras()
    }
    val cb =
      object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = updateRoute()

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) =
          updateRoute()
      }
    audioDeviceCallback = cb
    am.registerAudioDeviceCallback(cb, null)
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
    return mediaSession
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
      stopSelf()
    }
  }

  private fun acquireWifiLock() {
    runCatching {
      if (wifiLock == null) {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val mode =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WifiManager.WIFI_MODE_FULL_LOW_LATENCY
          } else {
            @Suppress("DEPRECATION") WifiManager.WIFI_MODE_FULL_HIGH_PERF
          }
        wifiLock =
          wm?.createWifiLock(mode, "Cadence:PlaybackWifiLock")?.apply { setReferenceCounted(false) }
      }
      if (wifiLock?.isHeld == false) wifiLock?.acquire()
    }
  }

  private fun releaseWifiLock() {
    runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
  }

  override fun onDestroy() {
    releaseWifiLock()
    bitmapLoader = null
    liveCapsuleController?.destroy()
    liveCapsuleController = null
    activePreloadManager = null
    preloadedMediaItemById.clear()
    runCatching { preloadManager?.release() }
    preloadManager = null
    autoVideoAttachJob?.cancel()
    videoCapReleaseJob?.cancel()
    audioCapReleaseJob?.cancel()
    activeExoPlayer = null
    _activePlayerFlow.value = null
    activePlayerViewRef = null
    audioDeviceCallback?.let { audioManager?.unregisterAudioDeviceCallback(it) }
    broadcastAudioSessionClose(lastBroadcastAudioSessionId)
    retryJob?.cancel()
    retryResetJob?.cancel()
    serviceScope.cancel()
    mediaSession?.run {
      player.release()
      release()
      mediaSession = null
    }
    super.onDestroy()
  }
}
