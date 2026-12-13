package com.oshostream.app.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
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
import kotlinx.serialization.json.Json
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
import kotlinx.coroutines.runBlocking
import java.lang.ref.WeakReference

class OshoPlaybackService : MediaLibraryService() {

    private var mediaSession: MediaLibrarySession? = null
    private val audioProcessor = MonoCenterAudioProcessor()
    private val trimSilenceProcessor = TrimSilenceAudioProcessor()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var retryJob: Job? = null
    private var retryCount = 0
    private var lastRetryMediaId: String? = null
    private var lastRetryAtMs = 0L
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

    companion object {
        @Volatile
        var activeExoPlayer: ExoPlayer? = null
            private set

        private val _activePlayerFlow = MutableStateFlow<ExoPlayer?>(null)
        val activePlayerFlow: StateFlow<ExoPlayer?> = _activePlayerFlow.asStateFlow()

        @Volatile
        var activePlayerViewRef: WeakReference<androidx.media3.ui.PlayerView>? = null

        const val CMD_SET_CLARITY_PRESET = "com.oshostream.app.SET_CLARITY_PRESET"
        const val ARG_PRESET = "preset"
        const val CMD_SET_SKIP_SILENCE = "com.oshostream.app.SET_SKIP_SILENCE"
        const val CMD_SET_CENTERED_MONO = "com.oshostream.app.SET_CENTERED_MONO"
        const val CMD_SET_EQ_BANDS = "com.oshostream.app.SET_EQ_BANDS"
        const val CMD_SET_LOUDNESS_MODE = "com.oshostream.app.SET_LOUDNESS_MODE"
        const val CMD_GET_DSP_TELEMETRY = "com.oshostream.app.GET_DSP_TELEMETRY"
        const val CMD_SET_VIDEO_MODE = "com.oshostream.app.SET_VIDEO_MODE"
        const val CMD_SET_VIDEO_QUALITY = "com.oshostream.app.SET_VIDEO_QUALITY"
        const val CMD_SET_TRIM_SILENCE_MODE = "com.oshostream.app.SET_TRIM_SILENCE_MODE"
        const val ARG_ENABLED = "enabled"
        const val ARG_REOPEN_OFFLOAD = "reopen_offload"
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

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val app = application as OshoStreamApp
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        currentRouteKey = detectRouteKey(audioManager)
        currentDeviceName = detectRouteDeviceName(audioManager, currentRouteKey)
        currentClarityPreset = if (app.preferences.outputAwareClarityEnabled) {
            app.preferences.getPresetForRoute(currentRouteKey)
        } else {
            app.preferences.lastClarityPreset
        }
        audioProcessor.monoEnabled = app.preferences.centeredMonoEnabled
        audioProcessor.clarityPreset = currentClarityPreset
        audioProcessor.eqBandsDb = app.preferences.eqBandsDb10
        audioProcessor.loudnessMode = runCatching {
            LoudnessMode.valueOf(app.preferences.loudnessMode.uppercase())
        }.getOrDefault(LoudnessMode.OFF)
        trimSilenceProcessor.trimMode = runCatching {
            TrimSilenceMode.valueOf(app.preferences.trimSilenceMode.uppercase())
        }.getOrDefault(TrimSilenceMode.OFF)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()

        ExoCacheProvider.setSaverPacketMode(app.preferences.streamQualityMode == "saver")

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(20_000, 60_000, 100, 1_000)
            .setBackBuffer(15_000, false)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val cacheDataSourceFactory = ExoCacheProvider.buildDataSourceFactory(
            context = this,
            okHttpClient = app.oshoClient.httpClient,
            uriResolver = { spec ->
                val uriStr = spec.uri.toString()
                val cacheKey = spec.key ?: ExoCacheProvider.lookupStreamCacheKey(uriStr)
                if (cacheKey != null &&
                    (cacheKey.startsWith("ytv_t:") || cacheKey.startsWith("ytv:") || cacheKey.startsWith("ytv_orig:")) &&
                    !uriStr.startsWith("file:") &&
                    !uriStr.startsWith("data:") &&
                    !uriStr.startsWith("${DashManifestBuilder.MPD_SCHEME}:")
                ) {
                    val expSec = spec.uri.getQueryParameter("expire")?.toLongOrNull()
                    val nowSec = System.currentTimeMillis() / 1000L
                    if (expSec != null && nowSec >= expSec - 120L) {
                        val (ytTarget, trackKey) = if (cacheKey.startsWith("ytv_t:")) {
                            val parts = cacheKey.removePrefix("ytv_t:").split(":", limit = 2)
                            "ytv:${parts[0]}" to parts.getOrNull(1)
                        } else {
                            cacheKey to null
                        }
                        val fresh = runCatching {
                            runBlocking {
                                app.youtubeClient.resolveAudioStreamUrl(
                                    videoIdOrSlug = ytTarget,
                                    dataSaver = app.preferences.streamQualityMode == "saver",
                                    forceRefresh = true,
                                    preferredTrackKey = trackKey
                                )
                            }
                        }.getOrNull()
                        if (!fresh.isNullOrBlank()) {
                            ExoCacheProvider.registerStreamCacheKey(fresh, cacheKey)
                            return@buildDataSourceFactory spec.buildUpon()
                                .setUri(Uri.parse(fresh))
                                .setKey(cacheKey)
                                .build()
                        }
                    }
                }
                spec
            }
        )
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setMp3ExtractorFlags(Mp3Extractor.FLAG_ENABLE_INDEX_SEEKING)

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(audioProcessor, trimSilenceProcessor))
                    .build()
            }
        }.setEnableDecoderFallback(true)

        val seekBackMs = (app.preferences.skipBackSec * 1000L).coerceIn(5_000L, 60_000L)
        val seekFwdMs = (app.preferences.skipForwardSec * 1000L).coerceIn(5_000L, 60_000L)
        val bandwidthMeter = DefaultBandwidthMeter.Builder(this)
            .setInitialBitrateEstimate(2_500_000L)
            .build()
        val adaptiveFactory = AdaptiveTrackSelection.Factory(
            /* minDurationForQualityIncreaseMs = */ 1_500,
            /* maxDurationForQualityDecreaseMs = */ 10_000,
            /* minDurationToRetainAfterDiscardMs = */ 10_000,
            /* bandwidthFraction = */ 0.80f
        )
        val trackSelector = DefaultTrackSelector(this, adaptiveFactory)

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setBandwidthMeter(bandwidthMeter)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(cacheDataSourceFactory, extractorsFactory))
            .setSeekBackIncrementMs(seekBackMs)
            .setSeekForwardIncrementMs(seekFwdMs)
            .build()
            .also { exo ->
                activeExoPlayer = exo
                _activePlayerFlow.value = exo
                updateVideoTrackSelection(exo, enabled = false, capHeight = maxVideoHeight, reopenOffload = false)
                updateAudioOffload(exo, reopenOnPcmSwitch = false)
            }

        player.addListener(OshoAudioFocusListener(this, player))
        player.addListener(object : Player.Listener {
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

            override fun onTracksChanged(tracks: Tracks) {
                val activeHeight = tracks.groups
                    .firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.isSelected }
                    ?.getTrackFormat(0)
                    ?.height
                    ?.takeIf { it > 0 } ?: 0
                if (activeHeight != currentVideoHeight) {
                    currentVideoHeight = if (isVideoModeActive) activeHeight else 0
                    publishDspExtras()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY &&
                    retryCount > 0 &&
                    lastRetryAtMs > 0L &&
                    System.currentTimeMillis() - lastRetryAtMs >= 15_000L
                ) {
                    retryCount = 0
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
                if (retryCount >= 3) return
                val resumePos = player.currentPosition.coerceAtLeast(0L)
                val attempt = ++retryCount
                lastRetryAtMs = System.currentTimeMillis()
                retryJob?.cancel()
                retryJob = serviceScope.launch {
                    delay(attempt * 500L)
                    val curUri = curItem?.localConfiguration?.uri?.toString()
                    val curCacheKey = curItem?.localConfiguration?.customCacheKey
                        ?: curUri?.let { ExoCacheProvider.lookupStreamCacheKey(it) }
                    if (attempt == 1 && !curCacheKey.isNullOrBlank() && curUri != null && !curUri.startsWith("file:")) {
                        kotlinx.coroutines.withContext(Dispatchers.IO) {
                            ExoCacheProvider.evictCacheKey(this@OshoPlaybackService, curCacheKey)
                        }
                    }
                    val isYt = YouTubeSpokenClient.isYouTubeSlug(mediaId) || mediaId.startsWith("ytv:")
                    if (isYt && curItem != null) {
                        val useFallbackSaver = attempt >= 2 || app.preferences.streamQualityMode == "saver"
                        val curTrackKey = if (curCacheKey?.startsWith("ytv_t:") == true) {
                            curCacheKey.removePrefix("ytv_t:").substringAfter(":", "").ifBlank { null }
                        } else null
                        val freshUrl = runCatching {
                            app.youtubeClient.resolveAudioStreamUrl(
                                videoIdOrSlug = mediaId,
                                dataSaver = useFallbackSaver,
                                forceRefresh = true,
                                preferredTrackKey = curTrackKey
                            )
                        }.getOrNull()
                        if (!freshUrl.isNullOrBlank()) {
                            if (!curCacheKey.isNullOrBlank()) {
                                ExoCacheProvider.registerStreamCacheKey(freshUrl, curCacheKey)
                            }
                            val refreshed = curItem.buildUpon()
                                .setUri(freshUrl)
                                .setMimeType(null)
                                .setCustomCacheKey(curCacheKey)
                                .build()
                            player.setMediaItem(refreshed, resumePos)
                            player.prepare()
                            player.play()
                            return@launch
                        }
                    }
                    player.seekTo(resumePos)
                    player.prepare()
                    player.play()
                }
            }
        })
        if (player.audioSessionId != 0) {
            lastBroadcastAudioSessionId = player.audioSessionId
            broadcastAudioSessionOpen(player.audioSessionId)
        }

        val callback = object : MediaLibrarySession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(CMD_SET_CLARITY_PRESET, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_SKIP_SILENCE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_CENTERED_MONO, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_EQ_BANDS, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_LOUDNESS_MODE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_GET_DSP_TELEMETRY, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_VIDEO_MODE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_VIDEO_QUALITY, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_TRIM_SILENCE_MODE, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onMediaButtonEvent(
                session: MediaSession,
                controllerInfo: MediaSession.ControllerInfo,
                intent: Intent
            ): Boolean {
                if (app.preferences.headsetSeekInsteadOfNext) {
                    val event = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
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
                args: Bundle
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    CMD_SET_CLARITY_PRESET -> {
                        val name = args.getString(ARG_PRESET) ?: ClarityPreset.OFF.name
                        val preset = runCatching { ClarityPreset.valueOf(name) }
                            .getOrDefault(ClarityPreset.OFF)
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
                        val mode = runCatching { TrimSilenceMode.valueOf(raw.uppercase()) }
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
                        val mode = runCatching { LoudnessMode.valueOf(modeName.uppercase()) }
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
                        updateVideoTrackSelection(player, enabled = enable, capHeight = capH, reopenOffload = reopenOffload)
                        return Futures.immediateFuture(
                            SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
                        )
                    }
                    CMD_SET_VIDEO_QUALITY -> {
                        val capH = args.getInt(ARG_VIDEO_HEIGHT, 1080)
                        updateVideoTrackSelection(player, enabled = isVideoModeActive, capHeight = capH, reopenOffload = false)
                        return Futures.immediateFuture(
                            SessionResult(SessionResult.RESULT_SUCCESS, buildTelemetryBundle())
                        )
                    }
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }

            override fun onGetLibraryRoot(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<MediaItem>> {
                val rootItem = MediaItem.Builder()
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
                params: LibraryParams?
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
                mediaItems: List<MediaItem>
            ): ListenableFuture<List<MediaItem>> {
                val future = SettableFuture.create<List<MediaItem>>()
                serviceScope.launch(Dispatchers.IO) {
                    val resolved = mediaItems.map { item ->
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
                params: LibraryParams?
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
                params: LibraryParams?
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

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        setListener(OshoMediaServiceListener(this, sessionActivityPendingIntent))

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this).build().apply {
            setSmallIcon(com.oshostream.app.R.drawable.ic_stat_osho)
        }
        setMediaNotificationProvider(notificationProvider)

        mediaSession = MediaLibrarySession.Builder(this, player, callback)
            .setBitmapLoader(CoilBitmapLoader(this, serviceScope))
            .setSessionActivity(sessionActivityPendingIntent)
            .build()

        publishDspExtras()
        setupAudioRouteMonitoring(app, player)
    }

    private suspend fun loadBrowseChildren(app: OshoStreamApp, parentId: String): List<MediaItem> {
        if (app.authSessionManager.authState.value.status == com.oshostream.app.data.local.AuthStatus.SIGNED_OUT) {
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
            parentId == BROWSE_ROOT -> listOf(
                folderItem(BROWSE_CONTINUE, "Continue Listening", "Resume recent talks"),
                folderItem(BROWSE_RECOMMENDED, "For You & Trending", "Personalized podcasts & talks"),
                folderItem(BROWSE_MIXES, "Made For You Mixes", "Curated cross-source mixes"),
                folderItem(BROWSE_DOWNLOADS, "Offline Downloads", "Play without internet"),
                folderItem(BROWSE_PLAYLISTS, "Custom Playlists", "Your curated mixes"),
                folderItem(BROWSE_SAVED, "Saved Library", "Your saved series & books")
            )
            parentId == BROWSE_RECOMMENDED -> {
                val cachedRow = dao.getHomeFeedCache("home_all")
                val homeRec = cachedRow?.let {
                    runCatching { browseJson.decodeFromString<HomeRecommendations>(it.payloadJson) }.getOrNull()
                }
                val picks = ((homeRec?.trendingPodcasts.orEmpty() + homeRec?.standoutOshoEpisodes.orEmpty()))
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
                val cachedRow = dao.getHomeFeedCache("home_all")
                val homeRec = cachedRow?.let {
                    runCatching { browseJson.decodeFromString<HomeRecommendations>(it.payloadJson) }.getOrNull()
                }
                homeRec?.madeForYouMixes.orEmpty().map { mix ->
                    folderItem("mix:${mix.id}", mix.title, mix.subtitle.ifBlank { mix.badge })
                }
            }
            parentId.startsWith("mix:") -> {
                val mixId = parentId.removePrefix("mix:")
                val cachedRow = dao.getHomeFeedCache("home_all")
                val homeRec = cachedRow?.let {
                    runCatching { browseJson.decodeFromString<HomeRecommendations>(it.payloadJson) }.getOrNull()
                }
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
        if (app.authSessionManager.authState.value.status == com.oshostream.app.data.local.AuthStatus.SIGNED_OUT) {
            return emptyList()
        }
        val dao = app.database.oshoDao()
        val dlHits = dao.searchDownloadsForAuto(q).map { dl ->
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
        val epHits = dao.searchCachedEpisodesForAuto(q)
            .filter { ep -> dlHits.none { it.mediaId == ep.slug } }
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
        if (app.authSessionManager.authState.value.status == com.oshostream.app.data.local.AuthStatus.SIGNED_OUT) {
            return null
        }
        val dao = app.database.oshoDao()
        val dl = dao.getDownload(mediaId)
        val prog = dao.getProgress(mediaId)
        val cached = dao.getEpisodeCache(mediaId)
        val rawUrl = when {
            dl != null && java.io.File(dl.localPath).exists() -> Uri.fromFile(java.io.File(dl.localPath)).toString()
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
        val matched = when (routeKey) {
            "car_bt" -> outputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }
            "headphones" -> outputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
            else -> null
        }
        val product = matched?.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
        return product ?: routeLabelFor(routeKey)
    }

    private fun routeLabelFor(key: String): String = when (key) {
        "car_bt" -> "Bluetooth Audio"
        "headphones" -> "Wired / USB Headphones"
        else -> "Phone Speaker"
    }

    @OptIn(UnstableApi::class)
    private fun updateVideoTrackSelection(
        player: ExoPlayer,
        enabled: Boolean,
        capHeight: Int,
        reopenOffload: Boolean
    ) {
        isVideoModeActive = enabled
        trimSilenceProcessor.suspendForVideo = enabled
        maxVideoHeight = capHeight.coerceAtLeast(0)
        if (!enabled) currentVideoHeight = 0

        val builder = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !enabled)
        if (maxVideoHeight > 0) {
            builder.setMaxVideoSize(3840, maxVideoHeight)
        } else {
            builder.clearVideoSizeConstraints()
        }
        player.trackSelectionParameters = builder.build()
        updateAudioOffload(player, reopenOnPcmSwitch = reopenOffload)
        publishDspExtras()
    }

    @OptIn(UnstableApi::class)
    private fun updateAudioOffload(player: ExoPlayer, reopenOnPcmSwitch: Boolean) {
        // Use standard PCM AudioTrack across all devices instead of OEM compressed DSP offload,
        // avoiding hardware offload teardown/underrun play-pause loops on segmented HTTP streams.
        lastAllowOffload = false
        val pcmProcessingActive = audioProcessor.isAnyProcessingEnabled() || trimSilenceProcessor.isEnabled()
        val dspStateChanged = lastPcmProcessingActive != pcmProcessingActive
        lastPcmProcessingActive = pcmProcessingActive

        val offloadPrefs = TrackSelectionParameters.AudioOffloadPreferences.Builder()
            .setAudioOffloadMode(AUDIO_OFFLOAD_MODE_DISABLED)
            .build()
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setAudioOffloadPreferences(offloadPrefs)
            .build()

        // Force AudioSink / pipeline recreation when DSP / TrimSilence engages or disengages
        // so PCM AudioProcessor attaches or bypasses immediately.
        if (reopenOnPcmSwitch && dspStateChanged && player.mediaItemCount > 0 && player.playbackState != Player.STATE_IDLE) {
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
            sendBroadcast(Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            })
        }
    }

    private fun broadcastAudioSessionClose(sessionId: Int) {
        if (sessionId == 0) return
        runCatching {
            sendBroadcast(Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
            })
        }
    }

    private fun setupAudioRouteMonitoring(app: OshoStreamApp, player: ExoPlayer) {
        val am = audioManager ?: return
        val updateRoute = {
            currentRouteKey = detectRouteKey(am)
            currentDeviceName = detectRouteDeviceName(am, currentRouteKey)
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
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = updateRoute()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = updateRoute()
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

    override fun onDestroy() {
        activeExoPlayer = null
        _activePlayerFlow.value = null
        activePlayerViewRef = null
        audioDeviceCallback?.let { audioManager?.unregisterAudioDeviceCallback(it) }
        broadcastAudioSessionClose(lastBroadcastAudioSessionId)
        retryJob?.cancel()
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
