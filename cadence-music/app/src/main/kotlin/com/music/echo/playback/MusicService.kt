@file:Suppress("DEPRECATION")

package echo.music.iad1tya.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.SQLException
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.LoudnessEnhancer
import android.net.ConnectivityManager
import android.os.Binder
import android.os.Build
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Player.EVENT_POSITION_DISCONTINUITY
import androidx.media3.common.Player.EVENT_TIMELINE_CHANGED
import androidx.media3.common.Player.REPEAT_MODE_ALL
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.REPEAT_MODE_ONE
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.common.Timeline
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaController
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.music.echo.spotify.SpotifyQueue
import com.music.innertube.YouTube
import com.music.innertube.models.IpVersion
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.response.PlayerResponse
import com.music.innertube.pages.PodcastPage
import dagger.hilt.android.AndroidEntryPoint
import echo.music.dsp.audio.AutomixDuckAudioProcessor
import echo.music.dsp.audio.CustomEqualizerAudioProcessor
import echo.music.dsp.audio.ReverbPreset
import echo.music.dsp.audio.SpatialReverbAudioProcessor
import echo.music.dsp.audio.StereoWidenerAudioProcessor
import echo.music.dsp.controller.DspController
import echo.music.dsp.data.EQProfileRepository
import echo.music.iad1tya.MainActivity
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AudioNormalizationKey
import echo.music.iad1tya.constants.AudioOffload
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.constants.AutoDownloadOnListenKey
import echo.music.iad1tya.constants.AutoDownloadOnLikeKey
import echo.music.iad1tya.constants.AutoDownloadLimitKey
import echo.music.iad1tya.constants.AutoLoadMoreKey
import echo.music.iad1tya.constants.AutoSkipNextOnErrorKey
import echo.music.iad1tya.constants.CrossfadeDurationKey
import echo.music.iad1tya.constants.CrossfadeEnabledKey
import echo.music.iad1tya.constants.CrossfadeManualSkipKey
import echo.music.iad1tya.constants.CrossfadeGaplessKey
import echo.music.iad1tya.constants.CrossmixLengthKey
import echo.music.iad1tya.constants.CrossmixStuntsKey
import echo.music.iad1tya.constants.CrossmixStyleKey
import echo.music.iad1tya.playback.smart.CrossmixLength
import echo.music.iad1tya.playback.smart.CrossmixPlanner
import echo.music.iad1tya.playback.smart.CrossmixSettings
import echo.music.iad1tya.playback.smart.CrossmixStyle
import echo.music.iad1tya.constants.DisableLoadMoreWhenRepeatAllKey
import echo.music.iad1tya.constants.DiscordTokenKey
import echo.music.iad1tya.constants.DspReverbPresetKey
import echo.music.iad1tya.constants.DspReverbRoomSizeKey
import echo.music.iad1tya.constants.DspReverbWetKey
import echo.music.iad1tya.constants.DspSpatial8dDepthKey
import echo.music.iad1tya.constants.DspSpatial8dEnabledKey
import echo.music.iad1tya.constants.DspSpatial8dSpeedKey
import echo.music.iad1tya.constants.JioSaavnSourceEnabledKey
import echo.music.iad1tya.data.sources.extra.ExtraAudioSources
import echo.music.iad1tya.constants.EnableBitPerfectUsbDacKey
import echo.music.iad1tya.constants.EnableDiscordRPCKey
import echo.music.iad1tya.constants.EnableLastFMScrobblingKey
import echo.music.iad1tya.constants.ScrobbleDelayPercentKey
import echo.music.iad1tya.constants.ScrobbleDelaySecondsKey
import echo.music.iad1tya.constants.ScrobbleMinSongDurationKey
import echo.music.iad1tya.constants.ForceOpusKey
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.constants.HistoryDuration
import echo.music.iad1tya.constants.IpVersionKey
import echo.music.iad1tya.constants.LastFMSessionKey
import echo.music.iad1tya.constants.LastFMUseNowPlaying
import echo.music.iad1tya.constants.LastFMUseSendLikes
import echo.music.iad1tya.constants.MediaSessionConstants
import echo.music.iad1tya.constants.MediaSessionConstants.CommandSkipAndRemove
import echo.music.iad1tya.constants.MediaSessionConstants.CommandStopPlayback
import echo.music.iad1tya.constants.MediaSessionConstants.CommandToggleLike
import echo.music.iad1tya.constants.MediaSessionConstants.CommandToggleRepeatMode
import echo.music.iad1tya.constants.MediaSessionConstants.CommandToggleShuffle
import echo.music.iad1tya.constants.MediaSessionConstants.CommandToggleMix
import echo.music.iad1tya.constants.MediaSessionConstants.CommandToggleStartRadio
import echo.music.iad1tya.constants.PauseListenHistoryKey
import echo.music.iad1tya.constants.PauseOnMute
import echo.music.iad1tya.constants.PersistentQueueKey
import echo.music.iad1tya.constants.PersistentShuffleAcrossQueuesKey
import echo.music.iad1tya.constants.PlayerVolumeKey
import echo.music.iad1tya.constants.ScreenOffVolumeKeyControlsKey
import echo.music.iad1tya.constants.PreferExtensionAudioKey
import echo.music.iad1tya.constants.PreferredAudioAddonIdKey
import echo.music.iad1tya.constants.PreloadLyricsEnabledKey
import echo.music.iad1tya.constants.PreloadNextSongEnabledKey
import echo.music.iad1tya.constants.PreloadNextSongLimitKey
import echo.music.iad1tya.constants.PreventDuplicateTracksInQueueKey
import echo.music.iad1tya.constants.RememberShuffleAndRepeatKey
import echo.music.iad1tya.constants.RepeatModeKey
import echo.music.iad1tya.constants.ResumeOnBluetoothConnectKey
import echo.music.iad1tya.constants.ShowLyricsKey
import echo.music.iad1tya.constants.ShuffleModeKey
import echo.music.iad1tya.constants.ShufflePlaylistFirstKey
import echo.music.iad1tya.constants.SimilarContent
import echo.music.iad1tya.constants.SkipSilenceInstantKey
import echo.music.iad1tya.constants.SkipSilenceKey
import echo.music.iad1tya.constants.SpatialAudioKey
import echo.music.iad1tya.constants.StopMusicOnTaskClearKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.BeatInfoEntity
import echo.music.iad1tya.db.entities.Event
import echo.music.iad1tya.db.entities.FormatEntity
import echo.music.iad1tya.db.entities.LyricsEntity
import echo.music.iad1tya.db.entities.RelatedSongMap
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.di.DownloadCache
import echo.music.iad1tya.di.PlayerCache
import echo.music.iad1tya.playback.CadenceNotificationProvider
import echo.music.iad1tya.extensions.SilentHandler
import echo.music.iad1tya.extensions.collect
import echo.music.iad1tya.extensions.collectLatest
import echo.music.iad1tya.extensions.currentMetadata
import echo.music.iad1tya.extensions.findNextMediaItemById
import echo.music.iad1tya.extensions.mediaItems
import echo.music.iad1tya.extensions.metadata
import echo.music.iad1tya.extensions.setOffloadEnabled
import echo.music.iad1tya.extensions.toEnum
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.generate.SongPlayStatsRepository
import echo.music.iad1tya.lyrics.LyricsHelper
import echo.music.iad1tya.models.PersistPlayerState
import echo.music.iad1tya.models.PersistQueue
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.musicflow.MusicFlowQueue
import echo.music.iad1tya.playback.audio.BeatAnalyzer
import echo.music.iad1tya.playback.audio.CacheMediaDataSource
import echo.music.iad1tya.playback.crossfade.AutomixPlanner
import echo.music.iad1tya.playback.audio.SilenceDetectorAudioProcessor
import echo.music.iad1tya.playback.queues.EmptyQueue
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.PlaybackContext
import echo.music.iad1tya.playback.queues.Queue
import echo.music.iad1tya.playback.queues.YouTubePlaylistQueue
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.playback.queues.filterExplicit
import echo.music.iad1tya.playback.queues.filterVideoSongs
import echo.music.iad1tya.ui.screens.settings.DiscordPresenceManager
import echo.music.iad1tya.utils.CoilBitmapLoader
import echo.music.iad1tya.utils.NetworkConnectivityObserver
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.ScrobbleManager
import echo.music.iad1tya.utils.YTPlayerUtils
import echo.music.iad1tya.utils.YTPlayerUtils.PlaybackData
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import echo.music.iad1tya.utils.isLocalMediaId
import echo.music.iad1tya.utils.reportException
import echo.music.iad1tya.widget.EchoMusicWidgetManager
import echo.music.iad1tya.widget.MusicWidgetReceiver
import echo.music.iad1tya.widget.WidgetQueueItem
import echo.music.iad1tya.widget.resolveWidgetTrackDisplay
import echo.music.usbaudio.UsbAudioDriver
import echo.music.usbaudio.UsbDacAudioSink
import echo.music.usbaudio.UsbDacManager
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.coroutines.coroutineContext
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Dns
import okhttp3.OkHttpClient
import timber.log.Timber

private const val INSTANT_SILENCE_SKIP_STEP_MS = 15_000L
private const val INSTANT_SILENCE_SKIP_SETTLE_MS = 350L

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@androidx.annotation.OptIn(UnstableApi::class)
@AndroidEntryPoint
class MusicService : MediaLibraryService(), Player.Listener, PlaybackStatsListener.Callback {
  @Inject lateinit var database: MusicDatabase
  @Inject lateinit var downloadUtil: DownloadUtil
  @Inject lateinit var extensionManager: com.music.echo.extensions.ExtensionManager

  @Inject lateinit var lyricsHelper: echo.music.iad1tya.lyrics.LyricsHelper

  @Inject lateinit var syncUtils: echo.music.iad1tya.utils.SyncUtils

  @Inject lateinit var mediaLibrarySessionCallback: MediaLibrarySessionCallback

  @Inject lateinit var dspController: DspController

  @Inject lateinit var eqProfileRepository: EQProfileRepository

  @Inject lateinit var widgetManager: echo.music.iad1tya.widget.EchoMusicWidgetManager

  @Inject
  lateinit var listenTogetherManager: echo.music.iad1tya.listentogether.ListenTogetherManager

  @Inject lateinit var songPlayStatsRepository: SongPlayStatsRepository

  @Inject lateinit var recommendationEngine: echo.music.iad1tya.generate.RecommendationEngine

  @Inject lateinit var smartShuffleFeedbackStore: echo.music.iad1tya.generate.SmartShuffleFeedbackStore

  @Inject lateinit var tasteHistoryBackfill: echo.music.iad1tya.generate.TasteHistoryBackfill

  @Inject lateinit var recommendationExclusionDao: echo.music.iad1tya.db.daos.RecommendationExclusionDao

  @Inject lateinit var navidromeRepository: com.music.echo.cloud.NavidromeRepository

  @Inject lateinit var jellyfinRepository: com.music.echo.cloud.JellyfinRepository

  @Inject lateinit var saveCoordinator: echo.music.iad1tya.save.CadenceSaveCoordinator

  private var trackedMediaItem: MediaItem? = null
  private var trackedWindowUid: Any? = null
  private var trackedDurationMs: Long = 0L
  private var trackedAccumulatedPlayMs: Long = 0L
  private var trackedPlayStartTs: Long = 0L

  /** Resolves and embeds the current cover; cancelled when the track changes. */
  private val sessionBitmapLoader by lazy { CoilBitmapLoader(this, scope) }

  private lateinit var audioManager: AudioManager
  // Wi-Fi Lock: Prevents modern Wi-Fi 6/7 routers from putting the Wi-Fi chip into
  // low-power sleep mode while music is actively streaming in the background.
  // Without this, the router's power-saving protocol (Target Wake Time) causes
  // packet delays, leading to audio buffering or playback stopping after the screen turns off.
  private var wifiLock: android.net.wifi.WifiManager.WifiLock? = null
  private var audioFocusRequest: AudioFocusRequest? = null
  private var lastAudioFocusState = AudioManager.AUDIOFOCUS_NONE
  private var wasPlayingBeforeAudioFocusLoss = false
  private var hasAudioFocus = false
  private var isAudioDucked = false
  private var volumeRampJob: Job? = null
  private var wasPlayingBeforeInAppPreview = false
  private var inAppPreviewDepth = 0
  private var lastAudioFocusRequestResult = AudioManager.AUDIOFOCUS_REQUEST_FAILED
  @Volatile private var pendingDelayedAudioFocus = false
  @Volatile private var persistentQueueEnabled = true
  @Volatile private var jioSaavnEnabledSnapshot = true
  @Volatile private var hasEnabledAddonsSnapshot = false
  @Volatile private var preferExtensionAudioSnapshot = true
  @Volatile private var dataSaverEnabledSnapshot = false
  @Volatile private var isServiceDestroyed = false
  val watchdogError = MutableStateFlow<PlaybackException?>(null)
  @Volatile var activeTrackSourceSnapshot: String = "idle"
  val activeStreamTrace = MutableStateFlow<StreamReliabilityPolicy.StreamTraceSnapshot?>(null)
  private val queueMetadataSnapshot = ConcurrentHashMap<String, MediaItem>()
  private val inFlightResolutions =
    ConcurrentHashMap<String, kotlinx.coroutines.Deferred<Result<PlaybackData>>>()
  private val fallbackLoudnessCache = ConcurrentHashMap<String, Double>()
  private var transientIoRetryCount = 0
  private var transientIoRetryJob: Job? = null
  private var bufferingWatchdogJob: Job? = null
  private var bufferingWatchdogFiredForMediaId: String? = null
  @Volatile private var lastRebufferStartedAtMs: Long = 0L
  @Volatile private var lastAbrSwitchAtMs: Long = 0L
  @Volatile private var cachedBufferedAheadMs: Long = 0L
  @Volatile private var cachedAudioBitrateKbps: Int = 160
  @Volatile private var buffererMediaIdSnapshot: String? = null
  @Volatile private var buffererPositionMsSnapshot: Long = 0L
  @Volatile private var buffererBufferedAheadMsSnapshot: Long = 0L
  @Volatile private var buffererPlayWhenReadySnapshot: Boolean = false
  private var queueSaveDebounceJob: Job? = null
  private val queueSaveExecutor =
    java.util.concurrent.Executors.newSingleThreadExecutor { r ->
      Thread(r, "cadence-queue-save").apply {
        isDaemon = true
        priority = Thread.NORM_PRIORITY - 1
      }
    }
  private val pendingQueueWrite = java.util.concurrent.atomic.AtomicBoolean(false)
  @Volatile private var latestQueueSnapshot: QueueDiskSnapshot? = null

  private data class QueueDiskSnapshot(
    val persistQueue: PersistQueue,
    val persistAutomix: PersistQueue,
    val persistPlayerState: PersistPlayerState,
    val metaJson: String,
    val mixText: String,
  )

  private fun updateBuffererPlayerSnapshot() {
    if (!::player.isInitialized) return
    val pos = player.currentPosition.coerceAtLeast(0L)
    buffererMediaIdSnapshot = player.currentMediaItem?.mediaId
    buffererPositionMsSnapshot = pos
    buffererBufferedAheadMsSnapshot = (player.bufferedPosition - pos).coerceAtLeast(0L)
    buffererPlayWhenReadySnapshot = player.playWhenReady
  }
  private val progressiveBufferer by lazy {
    com.music.echo.playback.ProgressiveTrackBufferer(
      scope = scope,
      cache = playerCache,
      storageDir = filesDir.resolve("media_store"),
      dataSourceFactory = { createWritablePlayerCacheDataSource().createDataSource() },
    )
  }
  private var reentrantFocusGain = false
  private var wasPlayingBeforeVolumeMute = false
  private var isPausedByVolumeMute = false
  var preferredDeviceId: Int? = null
    private set

  val usbAudioDriver by lazy { UsbAudioDriver() }
  val usbDacManager by lazy {
    UsbDacManager(this, usbAudioDriver).apply {
      onDeviceDetachedCallback = {
        if (isBitPerfectEnabled && ::player.isInitialized) {
          player.pause()
        }
      }
    }
  }

  @Volatile private var isBitPerfectEnabled = false
  @Volatile private var currentUsbDacVolumeMultiplier = 1.0
  private val usbDacSinks = java.util.concurrent.CopyOnWriteArrayList<UsbDacAudioSink>()
  private val usbDacVolumeController =
    echo.music.usbaudio.VolumeController(
      hasHardwareVolume = false,
      volumeMode = echo.music.usbaudio.model.VolumeMode.SOFTWARE_64BIT,
    )

  private fun computeUsbDacVolumeMultiplier(volume: Int? = null, muted: Boolean? = null): Double {
    val dacConnected =
      usbDacManager.activeDacFlow.value is echo.music.usbaudio.DacDeviceState.Connected
    if (!isBitPerfectEnabled || !dacConnected) return 1.0
    if (!::audioManager.isInitialized) return 1.0
    val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    if (maxVolume <= 0) return 1.0
    val currentVolume = volume ?: audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    val isStreamMuted = muted ?: audioManager.isStreamMute(AudioManager.STREAM_MUSIC)
    if (isStreamMuted || currentVolume <= 0) return 0.0
    val ratio = (currentVolume.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
    if (ratio >= 1f) return 1.0
    usbDacVolumeController.setVolume(ratio)
    return usbDacVolumeController.getEffectiveSoftwareMultiplier()
  }

  private fun syncUsbDacVolume(volume: Int? = null, muted: Boolean? = null) {
    val multiplier = computeUsbDacVolumeMultiplier(volume, muted)
    currentUsbDacVolumeMultiplier = multiplier
    usbDacSinks.forEach { it.setDeviceVolumeMultiplier(multiplier) }
  }

  private var crossfadeEnabled = false
  /** "Smooth transition on manual skip": only effective while crossfade itself is on. */
  private var crossfadeManualSkip = false
  private var skipFadeJob: Job? = null
  /** The skip waiting on a running fade-out; null once it ran or was dropped. */
  private var pendingSkip: (() -> Unit)? = null
  /** Whether the pending skip goes forward, and the song it is expected to land on. */
  private var skipFadePendingNext = false
  private var skipFadePendingTarget = C.INDEX_UNSET
  /** True while one of our own Next/Previous skips runs, so its transition isn't a queue pick. */
  private var inOwnSkip = false
  private var crossfadeDuration = 5000f
  private var crossfadeGapless = true
  private var crossfadeTriggerJob: Job? = null
  private val preArmManager by lazy {
    echo.music.iad1tya.playback.crossfade.AdaptivePreArmManager()
  }

  private var automixEnabled = false
  /** Opt-in: in radio queues, move the best-mixing of the next songs up to play next. */
  @Volatile private var automixPickBestNext = false
  /** The song whose next one was already chosen, so the choice is made once per song. */
  private var bestNextPickedFor: String? = null
  private var activeAutomixPlan: AutomixPlan? = null

  /** A secondary player buffered ahead of the trigger so the blend doesn't cold-start. */
  private data class PrebufferedTransition(
    val player: ExoPlayer,
    val plan: AutomixPlan?,
    val targetMediaId: String,
    val prepStartTimeMs: Long = System.currentTimeMillis(),
    /** Incoming position it is buffered from: before the plan's start when it pre-rolls. */
    val startMs: Long = plan?.incomingStartMs ?: 0L,
  )

  /** The last plan logged, so a plan made again unchanged is not logged again. */
  private var lastLoggedPlan: String? = null

  private var prebuffered: PrebufferedTransition? = null
  private val analysisDataSourceFactory by lazy { createDataSourceFactory() }
  /**
   * Where the beat analysis and the blend's alignment run: two threads below normal priority.
   * On Dispatchers.IO/Default they competed with the audio path as equals, and a neural beat
   * tracker decoding megabytes is heard as a glitch in the song playing ("glitches whenever the
   * analysis runs"). One step above THREAD_PRIORITY_BACKGROUND: Android moves a thread at
   * background priority into the background group (little cores, a few percent of the CPU), and
   * a song's analysis took 25-45 s there against 3.6 s on the PC, so at the start of a Mix the
   * songs ended before the next ones were analysed. The audio threads still come well first.
   */
  private var analysisExecutor: java.util.concurrent.ExecutorService? = null
  private var renderExecutor: java.util.concurrent.ExecutorService? = null

  private fun createMixExecutor(name: String): java.util.concurrent.ExecutorService =
    java.util.concurrent.Executors.newSingleThreadExecutor { r ->
      Thread(
        {
          android.os.Process.setThreadPriority(
            android.os.Process.THREAD_PRIORITY_BACKGROUND + android.os.Process.THREAD_PRIORITY_MORE_FAVORABLE
          )
          r.run()
        },
        name,
      ).apply { isDaemon = true }
    }

  private val analysisDispatcher by lazy {
    createMixExecutor("mix-analysis").also { analysisExecutor = it }.asCoroutineDispatcher()
  }
  private val renderDispatcher by lazy {
    createMixExecutor("mix-render").also { renderExecutor = it }.asCoroutineDispatcher()
  }

  private val beatAnalysisJobs =
    java.util.Collections.synchronizedMap(mutableMapOf<String, BeatAnalysisHandle>())
  private val beatAnalysisMutex = kotlinx.coroutines.sync.Mutex()
  private val preemptedLookahead =
    java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())
  @Volatile private var memoryPressureUntilMs = 0L
  private var memoryRecoveryJob: Job? = null
  @Volatile private var beatModelLoadJob: Job? = null
  @Volatile private var beatTrackerDisabledByCrashes = false
  @Volatile private var mixBlendArmed = false
  private val beatModelLock = Any()

  private fun isMemoryConstrained(): Boolean =
    android.os.SystemClock.elapsedRealtime() < memoryPressureUntilMs

  private enum class BeatAnalysisPriority {
    IMMEDIATE,
    LOOKAHEAD,
  }

  private data class BeatAnalysisHandle(
    val priority: BeatAnalysisPriority,
    val job: Job,
    /** The line it waits in, kept when [priority] is raised in place. */
    val startedAs: BeatAnalysisPriority = priority,
  )

  private fun hasActiveImmediateAnalysis(): Boolean =
    synchronized(beatAnalysisJobs) {
      beatAnalysisJobs.any { (_, handle) ->
        handle.priority == BeatAnalysisPriority.IMMEDIATE && handle.job.isActive
      }
    }

  private fun shouldYieldLookahead(mediaId: String): Boolean =
    synchronized(beatAnalysisJobs) {
      val targetImmediate = beatAnalysisJobs[mediaId]?.priority == BeatAnalysisPriority.IMMEDIATE
      MixAnalysisPolicy.shouldYieldLookahead(
        targetId = mediaId,
        targetIsImmediate = targetImmediate,
        activeImmediateIds =
          beatAnalysisJobs.entries
            .filter { (_, h) -> h.priority == BeatAnalysisPriority.IMMEDIATE && h.job.isActive }
            .map { (id, _) -> id },
        pausedOrConstrained = analysisQueue.suspended || isMemoryConstrained(),
      )
    }

  private fun cancelAllBeatAnalysisJobs() {
    val jobs =
      synchronized(beatAnalysisJobs) {
        val all = beatAnalysisJobs.values.map { it.job }
        beatAnalysisJobs.clear()
        all
      }
    preemptedLookahead.clear()
    jobs.forEach { it.cancel() }
  }

  private fun cancelLookaheadBeatAnalysisJobs() {
    val jobs =
      synchronized(beatAnalysisJobs) {
        val lookaheads =
          beatAnalysisJobs.entries.filter { (_, h) -> h.priority == BeatAnalysisPriority.LOOKAHEAD }
        val toCancel = lookaheads.map { (id, h) -> id to h.job }
        toCancel.forEach { (id, _) ->
          beatAnalysisJobs.remove(id)
          preemptedLookahead.add(id)
        }
        toCancel.map { it.second }
      }
    jobs.forEach { it.cancel() }
  }

  private fun ensureBeatModelsLoaded(): Job? =
    synchronized(beatModelLock) {
      if (BeatAnalyzer.tracker != null || beatTrackerDisabledByCrashes) {
        return beatModelLoadJob?.takeIf { it.isActive }
      }
      beatModelLoadJob?.takeIf { it.isActive }?.let { return it }
      val job =
        scope.launch(Dispatchers.IO) {
          // A native crash inside the model cannot be caught: it ends the process. Each track call is
          // marked with a timestamp, and only a death right after one of them is taken for the
          // model's own: the system (or the user) killing the app later looks exactly the same, and
          // that is what used to turn Beat This! off for good. Three deaths inside the model do.
          val guard = getSharedPreferences("automix_tracker", MODE_PRIVATE)
          val since = guard.getLong("runningSince", 0L)
          var crashes = guard.getInt("crashes", 0)
          if (since != 0L) {
            val lasted = System.currentTimeMillis() - since
            if (lasted in 0..TRACKER_CRASH_WINDOW_MS) crashes++
            guard.edit().putLong("runningSince", 0L).putInt("crashes", crashes).commit()
          }
          if (crashes >= MAX_TRACKER_CRASHES) {
            beatTrackerDisabledByCrashes = true
            automixLog("beat tracker: Beat This! off ($crashes deaths inside the model), onset statistics instead")
            return@launch
          }
          try {
            val model =
              echo.music.iad1tya.playback.audio.BeatThisTracker(
                assets.open("beatthis/mel_spectrogram.onnx").use { it.readBytes() },
                assets.open("beatthis/beat_this_small.onnx").use { it.readBytes() },
              )
            val publishedTracker =
              synchronized(beatModelLock) {
                if (!coroutineContext.isActive) {
                  false
                } else {
                  BeatAnalyzer.tracker =
                    object : echo.music.iad1tya.playback.audio.BeatTracker, java.io.Closeable {
                      override fun track(
                        pcm: echo.music.iad1tya.playback.audio.MonoPcm,
                        shouldCancel: () -> Boolean,
                      ): echo.music.iad1tya.playback.audio.TrackedBeats? {
                        guard.edit().putLong("runningSince", System.currentTimeMillis()).commit()
                        return try {
                          model.track(pcm, shouldCancel)
                        } catch (e: Throwable) {
                          // A window the model refuses (a bad tensor shape, an out of memory) must not fail
                          // the whole analysis: the onset statistics of that song still stand.
                          automixLog("beat tracker: Beat This! failed on a window (${e.javaClass.simpleName}: ${e.message})")
                          null
                        } finally {
                          // It survived this window: whatever it was, the model is not what kills the app.
                          guard.edit().putLong("runningSince", 0L).putInt("crashes", 0).apply()
                        }
                      }

                      override fun close() = model.close()
                    }
                  true
                }
              }
            if (!publishedTracker) {
              try {
                model.close()
              } catch (_: Throwable) {}
              return@launch
            }
            automixLog("beat tracker: Beat This! loaded")
            try {
              val vad =
                echo.music.iad1tya.playback.audio.SileroVocalDetector(
                  assets.open("silero/silero_vad.onnx").use { it.readBytes() }
                )
              val publishedVad =
                synchronized(beatModelLock) {
                  if (!coroutineContext.isActive) {
                    false
                  } else {
                    BeatAnalyzer.vocals = vad
                    true
                  }
                }
              if (publishedVad) {
                automixLog("voice detector: Silero VAD loaded")
              } else {
                vad.close()
              }
            } catch (e: Throwable) {
              automixLog("voice detector: Silero VAD not loaded (${e.message})")
            }
            if (automixEnabled) {
              pruneStaleAnalyses()
              analysisQueue.wake()
            }
          } catch (e: Throwable) {
            automixLog("beat tracker: Beat This! not loaded (${e.message}), onset statistics instead")
          }
        }
      beatModelLoadJob = job
      job
    }

  private fun releaseBeatModels(force: Boolean = false) {
    val (tracker, vocals) =
      synchronized(beatModelLock) {
        if (!force && (automixEnabled || beatAnalysisMutex.isLocked || blendRender?.job?.isActive == true)) return
        beatModelLoadJob?.cancel()
        beatModelLoadJob = null
        val t = BeatAnalyzer.tracker
        val v = BeatAnalyzer.vocals
        BeatAnalyzer.tracker = null
        BeatAnalyzer.vocals = null
        t to v
      }
    if (tracker == null && vocals == null) return
    // Close off the main thread so wait for any active ReadWriteLock inference finishes without ANR.
    Thread(
      {
        try {
          (tracker as? java.io.Closeable)?.close()
        } catch (_: Throwable) {}
        try {
          (vocals as? java.io.Closeable)?.close()
        } catch (_: Throwable) {}
      },
      "mix-model-close",
    )
      .apply {
        isDaemon = true
        start()
      }
  }

  // Single generous budget for both priorities: a lookahead fetch can be promoted to
  // immediate mid-download (see maybeAnalyzeBeat), so it must not have been started on a
  // shorter deadline that expires right when the track finally needs its beat data. At 45 s most
  // analyses at the start of a Mix ran out of time and were thrown away and started again
  // ("failed" exactly 45 s after "starting"): none was ready for minutes.
  private fun beatAnalysisTimeoutMs(priority: BeatAnalysisPriority): Long = 150_000L

  private data class AutomixPair(
    val currentId: String,
    val nextId: String,
  )

  /** A transition planned from the beat analysis of both tracks (see [AutomixPlanner]). */
  private data class AutomixPlan(
    val currentId: String,
    val nextId: String,
    val transition: AutomixPlanner.Plan,
    /** Speed and pitch the user plays at; the blend's time stretch applies on top. */
    val baseParameters: PlaybackParameters,
    /**
     * The incoming grid comes from the YouTube analysis because the next song was not known to
     * play lossless when planned: checked again once its stream is resolved.
     */
    val incomingAssumedYouTube: Boolean = false,
  ) {
    val triggerTimeMs: Long
      get() = transition.triggerMs

    val incomingStartMs: Long
      get() = transition.incomingStartMs

    val overlapMs: Long
      get() = transition.overlapMs

    val isBeatMatch: Boolean
      get() = transition.style == AutomixPlanner.Style.BEAT_MATCH

    /** What the incoming player starts with: the user's speed, stretched to the outgoing tempo. */
    val incomingParameters: PlaybackParameters
      get() =
        PlaybackParameters(baseParameters.speed * transition.incomingSpeed, baseParameters.pitch)
  }

  private data class AutomixPlanResult(
    val plan: AutomixPlan?,
    val pairAnalyzed: Boolean,
    /** Outgoing position from which planning again may find more (a lossless tail now cached). */
    val replanAtMs: Long? = null,
  )

  /** Stream measurements of lossless files, by "mediaId:head" / "mediaId:tail". */
  private val streamProbes =
    java.util.concurrent.ConcurrentHashMap<String, Pair<Long, BeatAnalyzer.Result?>>()

  /**
   * Automix decisions, in logcat under "Automix" also in release builds (Timber logs only in debug
   * builds): what each song's analysis found and why each transition went the way it did.
   */
  private fun automixLog(message: String) {
    android.util.Log.i("Automix", message)
    echo.music.iad1tya.playback.mix.MixDiagLog.log("mix", message)
  }

  private fun diagLog(tag: String, message: String) = echo.music.iad1tya.playback.mix.MixDiagLog.log(tag, message)

  /**
   * What the mix's diagnostic log needs to hear from each player: underruns, audio tracks lost and
   * made again, decoders taken back, errors, focus and suppression. Logs only; changes nothing.
   */
  private val diagAnalytics =
    object : AnalyticsListener {
      override fun onAudioUnderrun(eventTime: AnalyticsListener.EventTime, bufferSize: Int, bufferSizeMs: Long, elapsedSinceLastFeedMs: Long) =
        diagLog("audio", "underrun: buffer ${bufferSizeMs} ms, ${elapsedSinceLastFeedMs} ms since last feed")

      override fun onAudioSinkError(eventTime: AnalyticsListener.EventTime, audioSinkError: Exception) =
        diagLog("audio", "sink error: ${audioSinkError.javaClass.simpleName}: ${audioSinkError.message}")

      override fun onAudioCodecError(eventTime: AnalyticsListener.EventTime, audioCodecError: Exception) =
        diagLog("audio", "codec error: ${codecErrorText(audioCodecError)}")

      override fun onAudioTrackInitialized(eventTime: AnalyticsListener.EventTime, audioTrackConfig: androidx.media3.exoplayer.audio.AudioSink.AudioTrackConfig) =
        diagLog("audio", "track made: ${audioTrackConfig.sampleRate} Hz, encoding ${audioTrackConfig.encoding}, buffer ${audioTrackConfig.bufferSize} B, offload ${audioTrackConfig.offload}")

      override fun onAudioTrackReleased(eventTime: AnalyticsListener.EventTime, audioTrackConfig: androidx.media3.exoplayer.audio.AudioSink.AudioTrackConfig) =
        diagLog("audio", "track released")

      override fun onPlayerError(eventTime: AnalyticsListener.EventTime, error: androidx.media3.common.PlaybackException) =
        diagLog("player", "error ${error.errorCodeName}: ${error.cause?.let { codecErrorText(it) } ?: error.message}")

      override fun onPlayWhenReadyChanged(eventTime: AnalyticsListener.EventTime, playWhenReady: Boolean, reason: Int) =
        diagLog("player", "playWhenReady $playWhenReady (reason $reason)")

      override fun onPlaybackSuppressionReasonChanged(eventTime: AnalyticsListener.EventTime, playbackSuppressionReason: Int) =
        diagLog("player", "suppression reason $playbackSuppressionReason")
    }

  /** A codec error with what Android says of it (a decoder taken back by the resource manager is recoverable/transient). */
  private fun codecErrorText(e: Throwable): String {
    val ce = generateSequence(e) { it.cause }.filterIsInstance<android.media.MediaCodec.CodecException>().firstOrNull()
    return "${e.javaClass.simpleName}: ${e.message}" +
      (ce?.let { " [CodecException ${it.errorCode}, transient ${it.isTransient}, recoverable ${it.isRecoverable}: ${it.diagnosticInfo}]" } ?: "")
  }

  private val diagReceiver =
    object : android.content.BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
          Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED -> {
            val plug =
              registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, -1)
            val kind = when (plug) {
              android.os.BatteryManager.BATTERY_PLUGGED_AC -> "AC"
              android.os.BatteryManager.BATTERY_PLUGGED_USB -> "USB"
              android.os.BatteryManager.BATTERY_PLUGGED_WIRELESS -> "wireless"
              0 -> "none"
              else -> "$plug"
            }
            diagLog("power", "${if (intent.action == Intent.ACTION_POWER_CONNECTED) "charger plugged" else "charger unplugged"} (plug: $kind)")
          }
          AudioManager.ACTION_AUDIO_BECOMING_NOISY -> {
            diagLog("route", "audio becoming noisy — clearing auto-resume")
            volumeRampJob?.cancel()
            wasPlayingBeforeAudioFocusLoss = false
            wasPlayingBeforeVolumeMute = false
            wasPlayingBeforeInAppPreview = false
            isAudioDucked = false
          }
          android.app.UiModeManager.ACTION_ENTER_CAR_MODE -> diagLog("car", "car mode on")
          android.app.UiModeManager.ACTION_EXIT_CAR_MODE -> diagLog("car", "car mode off")
        }
      }
    }

  private fun deviceText(d: AudioDeviceInfo) = "${d.productName} (type ${d.type}${if (d.isSink) ", out" else ", in"})"

  /** Songs analyzed again once this session because their end was never measured. */
  private val tailRetried =
    java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())

  /** Songs analyzed from a file cut short in this session: not fetched again until restart. */
  private val partiallyAnalyzed = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())


  private fun userPlaybackParameters(): PlaybackParameters =
    try {
        player.playbackParameters
      } catch (e: Exception) {
        PlaybackParameters.DEFAULT
      }

  /** Live state of the automix engine, surfaced in the player debug overlay. */
  data class AutomixDebugInfo(
    val status: String,
    val outBpm: Float? = null,
    val outConfidence: Float? = null,
    val outMixOutMs: Long? = null,
    val inBpm: Float? = null,
    val inConfidence: Float? = null,
    val inMixInMs: Long? = null,
    val triggerTimeMs: Long? = null,
    val incomingStartMs: Long? = null,
    val tempoRatio: Float? = null,
    /** Beat drift measured during the blend and corrected, in ms. */
    val phaseErrorMs: Long? = null,
    /** How the last transition went, in words. */
    val lastVerdict: String? = null,
    /** [VERDICT_BEAT_MATCH], [VERDICT_SMOOTH] or [VERDICT_FALLBACK]. */
    val lastVerdictLevel: Int = VERDICT_SMOOTH,
  ) {
    companion object {
      const val VERDICT_BEAT_MATCH = 0
      const val VERDICT_SMOOTH = 1
      const val VERDICT_FALLBACK = 2
    }
  }

  /** How the last transition went, kept across songs for the debug overlay. */
  private var lastTransitionVerdict: Pair<String, Int>? = null

  private fun reportVerdict(text: String, level: Int) {
    lastTransitionVerdict = text to level
    automixDebugInfo.value = automixDebugInfo.value?.copy(lastVerdict = text, lastVerdictLevel = level)
    automixLog("result: $text")
  }

  val automixDebugInfo = MutableStateFlow<AutomixDebugInfo?>(null)

  private val secondaryPlayerListener =
    object : Player.Listener {
      override fun onPlayerError(error: PlaybackException) {
        Timber.tag(TAG).e(error, "Secondary player error")
        secondaryPlayer?.stop()
        secondaryPlayer?.clearMediaItems()
        secondaryPlayer = null
      }
    }

  private var scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
  private val autoDownloadMutex = Mutex()
  private val pendingAutoDownloads = mutableSetOf<String>()
  /** Retries scheduled per liked song whose automatic download failed; only touched by its collector. */
  private val likedAutoDownloadRetryAttempts = mutableMapOf<String, Int>()
  /** Song IDs with a retry currently waiting or running; main-thread only, like the collector. */
  private val pendingLikedAutoDownloadRetries = mutableSetOf<String>()
  private val maxLikedAutoDownloadRetries = 3
  private val likedAutoDownloadRetryBaseDelayMs = 30_000L

  private val binder = MusicBinder()

  inner class MusicBinder : Binder() {
    val service: MusicService
      get() = this@MusicService
  }

  private lateinit var connectivityManager: ConnectivityManager
  lateinit var connectivityObserver: NetworkConnectivityObserver
  val waitingForNetworkConnection = MutableStateFlow(false)
  private val isNetworkConnected = MutableStateFlow(false)

  private var audioQuality: echo.music.iad1tya.constants.AudioQuality = echo.music.iad1tya.constants.AudioQuality.OPUS
  @Volatile private var ipVersion: IpVersion = IpVersion.AUTO

  fun getEffectiveAudioQuality(): echo.music.iad1tya.constants.AudioQuality {
    val dataSaver = runCatching {
      dataStore.get(echo.music.iad1tya.constants.DataSaverEnabledKey, false)
    }
      .getOrDefault(false)
    if (dataSaver) {
      echo.music.iad1tya.playback.StreamingTelemetry.selectedQuality = "LOW"
      return echo.music.iad1tya.constants.AudioQuality.LOW
    }

    val isMetered = runCatching { connectivityManager.isActiveNetworkMetered }.getOrDefault(false)
    val globalQuality =
      dataStore
        .get(echo.music.iad1tya.constants.AudioQualityKey)
        ?.takeIf { it.isNotBlank() }
        ?.toEnum(echo.music.iad1tya.constants.AudioQuality.AUTO)
    // Honor per-network Wi-Fi vs Cellular picks directly so choosing Cellular quality is never
    // silently overridden by global AudioQualityKey == AUTO.
    val wifiQuality =
      dataStore
        .get(echo.music.iad1tya.constants.AudioQualityWifiKey)
        ?.takeIf { it.isNotBlank() }
        ?.toEnum(echo.music.iad1tya.constants.AudioQuality.AUTO)
        ?: globalQuality
        ?: echo.music.iad1tya.constants.AudioQuality.AUTO
    val cellularQuality =
      dataStore
        .get(echo.music.iad1tya.constants.AudioQualityCellularKey)
        ?.takeIf { it.isNotBlank() }
        ?.toEnum(echo.music.iad1tya.constants.AudioQuality.AUTO)
        ?: globalQuality
        ?: echo.music.iad1tya.constants.AudioQuality.AUTO
    val resolved = if (isMetered) cellularQuality else wifiQuality
    echo.music.iad1tya.playback.StreamingTelemetry.selectedQuality = resolved.name
    return resolved
  }

  private val activeQueueState = MutableStateFlow<Queue>(EmptyQueue)
  val activeQueue: StateFlow<Queue> = activeQueueState.asStateFlow()
  private var pauseAtEndOwner: Queue? = null
  @Volatile private var currentPlaybackContext: PlaybackContext? = null

  private fun resolvePlaybackContextForEvent(): PlaybackContext? {
    val explicit = currentPlaybackContext ?: currentQueue.playbackContext
    if (explicit != null) {
      return if (explicit.title.isNullOrBlank() && !queueTitle.isNullOrBlank()) {
        explicit.copy(title = queueTitle)
      } else {
        explicit
      }
    }
    val key = currentQueue.sourceKey ?: return null
    return when {
      key == "auto-playlist:liked" || key == "auto-playlist:LP_LIKED" ->
        PlaybackContext(
          type = PlaybackContext.TYPE_LIKED_SONGS,
          id = "liked",
          title = "Liked Songs",
          subtitle = "Playlist",
        )
      key == "auto-playlist:downloaded" || key == "auto-playlist:LP_DOWNLOADED" ->
        PlaybackContext(
          type = PlaybackContext.TYPE_DOWNLOADS,
          id = "downloaded",
          title = "Downloaded",
          subtitle = "Playlist",
        )
      key.startsWith("auto-playlist:top") ->
        PlaybackContext(
          type = PlaybackContext.TYPE_TOP_50,
          id = key.removePrefix("auto-playlist:"),
          title = queueTitle ?: "My top 50",
          subtitle = "Playlist",
        )
      key.startsWith("spotify-playlist:") ->
        PlaybackContext(
          type = PlaybackContext.TYPE_PLAYLIST_SPOTIFY,
          id = key.removePrefix("spotify-playlist:"),
          title = queueTitle,
          subtitle = "Playlist • Spotify",
        )
      key.startsWith("spotify-album:") ->
        PlaybackContext(
          type = PlaybackContext.TYPE_SPOTIFY_ALBUM,
          id = key.removePrefix("spotify-album:"),
          title = queueTitle,
          subtitle = "Album • Spotify",
        )
      key.startsWith("local-playlist:") ->
        PlaybackContext(
          type = PlaybackContext.TYPE_PLAYLIST_LOCAL,
          id = key.removePrefix("local-playlist:"),
          title = queueTitle,
          subtitle = "Playlist",
        )
      key.startsWith("yt-playlist:") -> {
        val rawId = key.removePrefix("yt-playlist:")
        if (rawId.startsWith("RD") || rawId.startsWith("OLAK")) {
          PlaybackContext(
            type = if (rawId.startsWith("OLAK")) PlaybackContext.TYPE_ALBUM else PlaybackContext.TYPE_RADIO,
            id = rawId,
            title = queueTitle,
            subtitle = if (rawId.startsWith("OLAK")) "Album" else "Radio • YT Music",
          )
        } else {
          PlaybackContext(
            type = PlaybackContext.TYPE_PLAYLIST_YT,
            id = rawId,
            title = queueTitle,
            subtitle = "Playlist • YT Music",
          )
        }
      }
      key.startsWith("yt-album:") ->
        PlaybackContext(
          type = PlaybackContext.TYPE_ALBUM,
          id = key.removePrefix("yt-album:"),
          title = queueTitle,
          subtitle = "Album",
        )
      key.startsWith("album:") ->
        PlaybackContext(
          type = PlaybackContext.TYPE_ALBUM,
          id = key.removePrefix("album:"),
          title = queueTitle,
          subtitle = "Album",
        )
      else -> null
    }
  }

  private var currentQueue: Queue
    get() = activeQueueState.value
    set(value) {
      if (pauseAtEndOwner != null && value !== pauseAtEndOwner) {
        pauseAtEndOwner = null
        player.pauseAtEndOfMediaItems = false
      }
      currentPlaybackContext = value.playbackContext
      activeQueueState.value = value
    }

  /**
   * Title of the current queue (e.g. the radio mix). Mirrored into the player's playlist metadata
   * so Android Auto shows it on the queue screen; without it a started radio gave no visible
   * feedback in the car.
   */
  var queueTitle: String? = null
    set(value) {
      field = value
      if (!::player.isInitialized) return
      val update = {
        player.playlistMetadata =
          androidx.media3.common.MediaMetadata.Builder().setTitle(value).build()
      }
      if (android.os.Looper.myLooper() == player.applicationLooper) update()
      else android.os.Handler(player.applicationLooper).post(update)
    }

  val currentMediaMetadata = MutableStateFlow<echo.music.iad1tya.models.MediaMetadata?>(null)
  private val currentSong =
    currentMediaMetadata
      .flatMapLatest { mediaMetadata -> database.song(mediaMetadata?.id) }
      .stateIn(scope, SharingStarted.Lazily, null)
  private val currentFormat = currentMediaMetadata.flatMapLatest { mediaMetadata ->
    database.format(mediaMetadata?.id)
  }

  lateinit var playerVolume: MutableStateFlow<Float>
  val isMuted = MutableStateFlow(false)

  private fun restorePlayerVolume(volume: Float): Float =
    if (volume.isNaN() || volume <= 0f) 1f else volume.coerceAtMost(1f)

  fun toggleMute() {
    val newMutedState = !isMuted.value
    isMuted.value = newMutedState

    player.volume = if (newMutedState) 0f else playerVolume.value
    if (::player.isInitialized) {
      updateWidgetUI(player.isPlaying)
    }
  }

  fun setMuted(muted: Boolean) {
    isMuted.value = muted

    player.volume = if (muted) 0f else playerVolume.value
    if (::player.isInitialized) {
      updateWidgetUI(player.isPlaying)
    }
  }

  fun setPreferredAudioDevice(deviceId: Int?) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
      val deviceInfo = devices.find { it.id == deviceId }
      player.setPreferredAudioDevice(deviceInfo)
      preferredDeviceId = deviceId
    }
  }

  lateinit var sleepTimer: SleepTimer

  @Inject @PlayerCache lateinit var playerCache: SimpleCache

  @Inject @DownloadCache lateinit var downloadCache: SimpleCache

  lateinit var player: ExoPlayer
    private set

  private var secondaryPlayer: ExoPlayer? = null
  private var fadingPlayer: ExoPlayer? = null
  val isCrossfading = MutableStateFlow(false)
  val isAutomixing = MutableStateFlow(false)
  private var crossfadeJob: Job? = null

  private lateinit var mediaSession: MediaLibrarySession
  private val sessionLyricInfo = SessionLyricInfo()
  private var isSessionReleased = false
  private var screenOffVolumeKeyController: ScreenOffVolumeKeyController? = null
  private var controllerFuture: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null

  @Volatile private var notificationDismissedByUser = false

  private fun releaseMediaSessionSafely() {
    if (::mediaSession.isInitialized && !isSessionReleased) {
      isSessionReleased = true
      runCatching { ((mediaSession as MediaSession).player as? SessionArtworkPlayer)?.detachMixDisplay() }
      runCatching { mediaSession.release() }
    }
  }

  private val playerInitialized = MutableStateFlow(false)
  val isPlayerReady: kotlinx.coroutines.flow.StateFlow<Boolean> = playerInitialized.asStateFlow()
  @Volatile private var queueRestored = false
  private val queueRestoredDeferred = CompletableDeferred<Unit>()

  private val _playerFlow = MutableStateFlow<ExoPlayer?>(null)
  val playerFlow = _playerFlow.asStateFlow()

  private val playerSilenceProcessors = HashMap<Player, SilenceDetectorAudioProcessor>()
  private val playerDuckProcessors = HashMap<Player, AutomixDuckAudioProcessor>()
  /** The mix sink of the player being built (its renderers are made in ExoPlayer.Builder.build). */
  private var lastBuiltMixSink: echo.music.iad1tya.playback.mix.MixAudioSink? = null

  /** Each player's mix output (the one-clock mix engine sits in it). */
  private val playerMixSinks = HashMap<Player, echo.music.iad1tya.playback.mix.MixAudioSink>()

  /**
   * The mix is an action, like Play: the queue started with "Mix" plays mixed, for as long as it
   * plays. Started normally, the same playlist or radio plays without it. Nothing is stored.
   */
  private var mixQueue: Queue? = null

  /** Mix pressed: the next queue to start is the mixed one ([startMixSession]). */
  @Volatile private var mixStartPending: Boolean? = null
  /** When Mix was pressed: a press no queue followed is forgotten (see [MIX_PENDING_MS]). */
  private var mixStartPendingAt = 0L

  /** Whether the queue playing now is mixed, and whether it picks the best next song. */
  val mixOn = MutableStateFlow(false)

  /**
   * What the player shows of the mix coming up or playing: set when a transition is armed, updated
   * through its blend, cleared when it is over. The screen reads only this, not the engine.
   */
  data class MixStatus(
    val outgoingId: String,
    val nextTitle: String?,
    val nextArtist: String?,
    val nextArtworkUri: String?,
    /** Where the blend starts, in the outgoing song (ms). */
    val triggerMs: Long,
    val overlapMs: Long,
    val bpm: Float?,
    val blending: Boolean = false,
    /** 0..1 through the blend. */
    val progress: Float = 0f,
  )

  val mixStatus = MutableStateFlow<MixStatus?>(null)
  val mixPickBest = MutableStateFlow(false)

  /**
   * "Mix" pressed on a playlist, album or radio: the queue about to start plays mixed, its first
   * song already in the mix format. [pickBest] moves the best-mixing next song up.
   */
  fun startMixSession(pickBest: Boolean) {
    mixStartPending = pickBest
    val at = android.os.SystemClock.elapsedRealtime()
    mixStartPendingAt = at
    ensureBeatModelsLoaded()
    playerMixSinks.values.forEach { it.mixMode = true }
    // A press that started no new queue (the same playlist already playing, a load that failed)
    // must not stay armed: the next queue the user starts, minutes later, would play mixed (and
    // only from YouTube). Mix on the queue playing now, if it is the one Mix was pressed on, is
    // the queue sheet's switch.
    scope.launch {
      delay(MIX_PENDING_MS)
      if (mixStartPending != null && mixStartPendingAt == at) {
        mixStartPending = null
        automixLog("mix: Mix was pressed but no queue started, forgotten")
        applyMixState()
        if (!automixEnabled && mixStartPending == null) releaseBeatModels()
      }
    }
  }

  /** The queue becomes [next] (its own continuation, like the radio after a playlist): a mix goes on. */
  private fun continueQueueAs(next: Queue) {
    if (mixQueue != null && mixQueue === currentQueue) mixQueue = next
    currentQueue = next
  }

  /** The queue sheet's switches, for the queue playing now. */
  fun setMixForCurrentQueue(on: Boolean, pickBest: Boolean = false) {
    mixQueue = if (on) currentQueue else null
    // What the listener answered when turning it on; the toggle right under the switch changes it.
    mixPickBest.value = on && pickBest
    applyMixState()
  }

  fun setPickBestForCurrentQueue(on: Boolean) {
    mixPickBest.value = on
    applyMixState()
  }

  private fun applyMixState() {
    val on = mixQueue != null && mixQueue === currentQueue
    mixOn.value = on
    automixPickBestNext = on && mixPickBest.value
    playerMixSinks.values.forEach { it.mixMode = on || mixStartPending != null }
    if (on) ensureBeatModelsLoaded()
    if (on == automixEnabled) return
    automixEnabled = on
    analyzeUpcomingTracks()
    if (on) {
      prepareAutomixForCurrentPair()
      scheduleCrossfade()
    } else {
      crossfadeTriggerJob?.cancel()
      crossfadeTriggerJob = null
      blendRender?.job?.cancel()
      blendRender = null
      activeAutomixPlan = null
      automixDebugInfo.value = null
      // A mix not heard yet is called off; one under way is heard out.
      val engine = playerMixSinks[player]?.engine
      val heard =
        engine != null &&
          synchronized(engine) {
            engine.isActive && engine.state != echo.music.iad1tya.playback.mix.MixEngine.State.WAITING
          }
      if (!heard) {
        engine?.let { synchronized(it) { it.reset() } }
        val unarmed = mixJob?.also { mixJob = null }
        unarmed?.cancel()
        if (unarmed != null) {
          scope.launch {
            unarmed.join()
            scheduleCrossfade()
          }
        } else {
          scheduleCrossfade()
        }
      } else {
        scheduleCrossfade()
      }
      if (mixStartPending == null) releaseBeatModels()
    }
  }

  /** A transition's render, kept (by its mix point) so a re-plan can pick it up. */
  private class BlendRenderJob(
    val key: String,
    val job: kotlinx.coroutines.Deferred<echo.music.iad1tya.playback.mix.RenderedBlend?>,
    val startedAt: Long,
  )

  @Volatile private var blendRender: BlendRenderJob? = null

  /** The next song being decoded for the mix running now. */
  private var mixDecoder: echo.music.iad1tya.playback.mix.IncomingDecoder? = null

  /**
   * The transition (from, to) that could not be mixed this time, e.g. the next song was not ready.
   * Forgotten when a song starts or is seeked, so it is tried again: kept, a song skipped once was
   * never mixed again when it came back.
   */
  private var mixSkippedPair: Pair<String, String>? = null

  /** The transition whose "not mixed this time" was already written to the log. */
  private var mixSkipReported: Pair<String, String>? = null

  /** Set for the seek [runMix] moves the player with, which is not the listener's. */
  private var mixHandingOver = false

  private fun forgetMixSkip() {
    mixSkippedPair = null
    mixSkipReported = null
  }

  /** The transition running on the mix engine, apart from the crossfade scheduler's job. */
  private var mixJob: Job? = null

  /**
   * Set while [mixJob] only waits for the blend to come near, with a plan made before both songs
   * were analyzed: the analysis landing then plans it again (the phone kept a 4 s fade, "next not
   * analyzed", though the next song's analysis was ready minutes before the blend).
   */
  @Volatile private var mixWaitingUnanalyzed = false

  private val playerStereoWideners = HashMap<Player, StereoWidenerAudioProcessor>()
  private val playerEqProcessors = HashMap<Player, CustomEqualizerAudioProcessor>()
  private val cutoffGuard = PlaybackCutoffGuard()

  private val instantSilenceSkipEnabled = MutableStateFlow(false)

  private var isAudioEffectSessionOpened = false
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var earbudEqEffect: android.media.audiofx.Equalizer? = null
  @Volatile private var hasCustomEqProfile = false
  // Holds the outgoing track's enhancer alive through the crossfade so its normalization
  // isn't stripped mid-fade (which would make a heavily-cut track jump louder as it fades).
  private var fadingLoudnessEnhancer: LoudnessEnhancer? = null
  private var lastPresenceToken: String? = null

  private var lastPlaybackSpeed = 1.0f
  private var discordUpdateJob: kotlinx.coroutines.Job? = null

  private var scrobbleManager: ScrobbleManager? = null

  private var listenBrainzEnabled = false
  private var listenBrainzToken = ""
  private var listenBrainzCurrentStartTs: Long = 0L
  private var listenBrainzCurrentMediaId: String? = null

  // Cached playback preferences kept in sync with DataStore.
  private var cachedRepeatMode: Int = REPEAT_MODE_OFF
  private var cachedShuffleEnabled: Boolean = false
  private var cachedPreloadEnabled: Boolean = true
  private var cachedPreloadLimit: Int = 1
  private var cachedPreloadLyrics: Boolean = true

  val automixItems = MutableStateFlow<List<MediaItem>>(emptyList())

  private var originalQueueSize: Int = 0
  private var queueGeneration = 0L
  private var loadMoreJob: Job? = null
  /** Queue [loadMoreJob] is loading the next page of. */
  private var loadMoreQueue: Queue? = null

  private var consecutivePlaybackErr = 0
  private var retryJob: Job? = null
  private var retryCount = 0
  private var silenceSkipJob: Job? = null

  private val songUrlCache = ConcurrentHashMap<String, ResolvedStream>()

  fun clearSongUrlCache() {
    songUrlCache.clear()
  }

  private val bypassCacheForQualityChange = mutableSetOf<String>()

  /**
   * Songs whose download could not be read (a file cut short or damaged, still marked downloaded):
   * they play from the stream for the rest of the session. Their download was read again on every
   * retry, and the car was left on a source error until the song was skipped by hand.
   */
  private val brokenDownloads = java.util.Collections.synchronizedSet(mutableSetOf<String>())

  /** Unified EWMA bandwidth estimator shared across audio playback, progressive bufferer, and video. */
  private val bandwidthMeter by lazy {
    echo.music.iad1tya.podcast.VideoStreamCache.getBandwidthMeter(this)
  }

  /** Monotonic elapsedRealtime() stamps so backward NTP clock jumps never wedge cooldowns. */
  @Volatile private var lastAddonStallAtMs = 0L
  /**
   * When the stream host last answered 429/503. Those mean "too many requests right now", not "this
   * song is broken": the audio is fine and the resolved URL keeps working, so playback waits
   * instead of dropping its cached bytes, and prefetching pauses so it does not keep the host
   * pacing us.
   */
  @Volatile private var lastAddonRateLimitAtMs = 0L

  fun addonRateLimitRemainingMs(): Long {
    val stamp = lastAddonRateLimitAtMs
    if (stamp <= 0L) return 0L
    return (RATE_LIMIT_COOLDOWN_MS - (android.os.SystemClock.elapsedRealtime() - stamp)).coerceAtLeast(0L)
  }

  fun addonStallCooldownRemainingMs(): Long {
    val stamp = lastAddonStallAtMs
    if (stamp <= 0L) return 0L
    return (ADDON_STALL_COOLDOWN_MS - (android.os.SystemClock.elapsedRealtime() - stamp)).coerceAtLeast(0L)
  }

  private fun isMediaPinnedOffline(mediaId: String): Boolean =
    mediaId in downloadUtil.pinnedIds.value ||
      mediaId in (echo.music.iad1tya.di.AppModule.playerCacheEvictor?.pinnedKeys.orEmpty())

  /**
   * Removes cached bytes from the unified `media_store` SimpleCache ONLY if the track is not
   * permanently pinned for offline playback. Prevents APK updates and playback errors from
   * silently deleting downloaded songs.
   */
  private fun removeCachedIfUnpinned(mediaId: String): Boolean {
    if (isMediaPinnedOffline(mediaId)) {
      Timber.tag(TAG).d("Preserving pinned offline download $mediaId in media_store")
      return false
    }
    return runCatching {
      playerCache.removeResource(mediaId)
      true
    }.onFailure {
      Timber.tag(TAG).w(it, "Could not clear cached audio for %s", mediaId)
    }.getOrDefault(false)
  }

  /** Atomic temp-file + fsync + rename writer so low-RAM kills never corrupt persisted queues. */
  private fun writeAtomicFile(target: java.io.File, write: (java.io.FileOutputStream) -> Unit) {
    target.parentFile?.mkdirs()
    val tmp = java.io.File(target.parentFile, "${target.name}.tmp")
    java.io.FileOutputStream(tmp).use { fos ->
      write(fos)
      fos.flush()
      runCatching { fos.fd.sync() }
    }
    if (!tmp.renameTo(target)) {
      val bak = java.io.File(target.parentFile, "${target.name}.bak")
      if (target.exists()) {
        runCatching { bak.delete() }
        target.renameTo(bak)
      }
      if (tmp.renameTo(target)) {
        runCatching { bak.delete() }
      } else {
        if (bak.exists() && !target.exists()) bak.renameTo(target)
        tmp.delete()
        throw java.io.IOException("Failed atomic rename for ${target.name}")
      }
    }
  }
  /** Per-song 429/503 attempts: server pacing must not count as a broken song. */
  private val rateLimitRetryCount = mutableMapOf<String, Int>()
  /** Seeks and track changes rebuffer by design; only stalls after them count. */
  @Volatile private var lastPlaybackJumpAtMs = 0L
  /** Whether the current song has played since it started or was seeked. */
  @Volatile private var readySinceJump = false

  /**
   * Whether the connection can carry an addon's lossless stream now. "Lossless" chosen in the
   * settings always gets it; every other quality, "Auto" included, gets it only while the measured
   * throughput allows it and playback has not stalled on it lately. Otherwise the song plays from
   * YouTube, which needs a fraction of the data.
   */
  /** Songs whose addon stream failed: they play from YouTube for a while. */
  private val addonFallbackUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()

  /**
   * Whether [mediaId] may use the addon at all: not while its host is pacing requests (a 429 made
   * the next songs fail too), and not for a song whose addon stream just failed.
   */
  /**
   * With the mix on, no lossless stream from an addon: a FLAC is too heavy to prefetch for the
   * render in time (whole transitions were lost waiting for it). Songs only an addon has still use
   * it; a song already playing keeps its source (the render reads whatever the player plays).
   */
  private fun mixAvoidsLossless(mediaId: String): Boolean =
    (automixEnabled || mixStartPending != null) && hasYouTubeFallback(mediaId)

  private fun addonAllowedFor(mediaId: String): Boolean {
    if (echo.music.iad1tya.data.sources.TrackSourceOverrideStore.isForceYouTube(mediaId)) {
      return false
    }
    if (mixAvoidsLossless(mediaId)) return false
    if (isRateLimitedRecently()) return false
    val until = addonFallbackUntil[mediaId] ?: return true
    if (until > android.os.SystemClock.elapsedRealtime()) return false
    addonFallbackUntil.remove(mediaId)
    return true
  }

  /**
   * Saves a per-song audio source override (AUTO / FORCE_YOUTUBE / PIN_JIOSAAVN), clears ALL
   * cached URL & unpinned audio byte layers for that track (`songUrlCache`, `playerCache`, and
   * forces a fresh network resolve via `bypassCacheForQualityChange`), and seamlessly reloads the
   * currently playing item at its current position.
   */
  fun switchTrackSourceAndReload(
    mediaId: String,
    override: echo.music.iad1tya.data.sources.TrackSourceOverride,
    allowUnpinOffline: Boolean = false,
  ): Boolean {
    val isPinned = isMediaPinnedOffline(mediaId)
    val isOfflineNow = echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value
    if (isPinned && isOfflineNow && !allowUnpinOffline) {
      Timber.tag(TAG).i(
        "Refusing source switch for pinned offline track $mediaId while offline; requires confirmation",
      )
      return false
    }

    echo.music.iad1tya.data.sources.TrackSourceOverrideStore.set(override)
    songUrlCache.keys.filter { it.startsWith("${mediaId}_") || it == mediaId }.forEach {
      songUrlCache.remove(it)
    }
    if (override.mode == echo.music.iad1tya.data.sources.TrackSourceOverrideMode.PIN_JIOSAAVN) {
      addonFallbackUntil.remove(mediaId)
    }

    if (isPinned) {
      // User switched sources on a downloaded song: unpin + drop old bytes synchronously (bounded)
      // so the immediate reload never races against stale pinned bytes.
      val titleSnapshot = currentMediaMetadata.value?.takeIf { it.id == mediaId }?.title ?: mediaId
      downloadUtil.invalidateCachedUrl(mediaId)
      scope.launch(Dispatchers.Main) {
        withContext(Dispatchers.IO) {
          withTimeoutOrNull(500L) {
            runCatching {
              downloadUtil.unpinMedia(mediaId)
              playerCache.removeResource(mediaId)
            }.onFailure {
              Timber.tag(TAG).w(it, "Failed unpinning/removing old bytes for $mediaId during source switch")
            }
          }
          if (!isOfflineNow) {
            runCatching {
              val req =
                androidx.media3.exoplayer.offline.DownloadRequest.Builder(mediaId, mediaId.toUri())
                  .setCustomCacheKey(mediaId)
                  .setData(DownloadUtil.autoDownloadData(titleSnapshot))
                  .build()
              androidx.media3.exoplayer.offline.DownloadService.sendAddDownload(
                this@MusicService,
                ExoDownloadService::class.java,
                req,
                false,
              )
            }.onFailure {
              Timber.tag(TAG).w(it, "Could not re-queue download for $mediaId after source switch")
            }
          }
        }
        val currentItem = player.currentMediaItem ?: return@launch
        if (currentItem.mediaId != mediaId) return@launch
        val posMs = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        val index = player.currentMediaItemIndex
        player.stop()
        player.replaceMediaItem(index, currentItem)
        player.seekTo(index, posMs)
        player.prepare()
        player.playWhenReady = wasPlaying
      }
      if (mediaId == currentMediaMetadata.value?.id) {
        _activeAddonMediaId.value = null
      }
      _sourceOverrideVersion.value += 1
      bypassCacheForQualityChange.add(mediaId)
      reloadingMediaId = mediaId
      return true
    } else {
      downloadUtil.invalidateCachedUrl(mediaId)
      removeCachedIfUnpinned(mediaId)
    }

    if (mediaId == currentMediaMetadata.value?.id) {
      _activeAddonMediaId.value = null
    }
    _sourceOverrideVersion.value += 1
    bypassCacheForQualityChange.add(mediaId)
    reloadingMediaId = mediaId
    scope.launch(Dispatchers.Main) {
      val currentItem = player.currentMediaItem ?: return@launch
      if (currentItem.mediaId != mediaId) return@launch
      val posMs = player.currentPosition.coerceAtLeast(0L)
      val wasPlaying = player.playWhenReady
      val index = player.currentMediaItemIndex
      player.stop()
      player.replaceMediaItem(index, currentItem)
      player.seekTo(index, posMs)
      player.prepare()
      player.playWhenReady = wasPlaying
    }
    return true
  }

  private fun isPlayingFromAddon(mediaId: String): Boolean =
    songUrlCache.entries.any { it.key.startsWith("${mediaId}_") && it.value.isFromExtension }

  /**
   * An addon stream failed: play the same song from YouTube, where it was, instead of retrying the
   * addon or giving up. The car showed a source error and stopped here before.
   */
  /** Whether YouTube has [mediaId] (not a song only an addon, a server or the phone holds). */
  private fun hasYouTubeFallback(mediaId: String): Boolean =
    !mediaId.startsWith("addon_") &&
      !mediaId.startsWith("navidrome_") &&
      !mediaId.startsWith("jellyfin_") &&
      !mediaId.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX) &&
      !mediaId.startsWith(echo.music.iad1tya.data.sources.radio.HEARTHIS_MEDIA_PREFIX) &&
      !mediaId.isLocalMediaId()

  private var consecutiveRadioSkips = 0
  private val maxConsecutiveRadioSkips = 2

  /** [mediaId] plays from YouTube from now on, for [ADDON_FALLBACK_MS]. */
  private fun markAddonFailed(mediaId: String, paced: Boolean) {
    addonFallbackUntil[mediaId] = android.os.SystemClock.elapsedRealtime() + ADDON_FALLBACK_MS
    if (paced) noteAddonPacing()
    songUrlCache.keys.filter { it.startsWith("${mediaId}_") }.forEach { songUrlCache.remove(it) }
  }

  private fun noteAddonPacing() {
    lastAddonRateLimitAtMs = android.os.SystemClock.elapsedRealtime()
  }

  /** The song being reloaded in place from another source: its play tracking carries on. */
  @Volatile private var reloadingMediaId: String? = null

  private fun fallBackToYouTube(mediaId: String, paced: Boolean, dropCache: Boolean = false) {
    android.util.Log.i(
      "ExtensionManager",
      "Addon stream of $mediaId failed (paced=$paced, dropCache=$dropCache): playing it from YouTube",
    )
    echo.music.iad1tya.playback.StreamingTelemetry.recordSourceSwitch()
    addonFallbackUntil[mediaId] = android.os.SystemClock.elapsedRealtime() + ADDON_FALLBACK_MS
    if (paced) lastAddonRateLimitAtMs = android.os.SystemClock.elapsedRealtime()
    songUrlCache.keys.filter { it.startsWith("${mediaId}_") }.forEach { songUrlCache.remove(it) }
    // Never wipe healthy buffered bytes on transient drops — only drop when explicitly requested.
    if (dropCache) removeCachedIfUnpinned(mediaId)
    retryJob?.cancel()
    retryJob = scope.launch {
      if (!playerInitialized.value) return@launch
      val index = player.currentMediaItemIndex
      if (index == C.INDEX_UNSET || player.currentMediaItem?.mediaId != mediaId) return@launch
      player.seekTo(index, player.currentPosition)
      player.prepare()
      if (player.playWhenReady) player.play()
    }
  }

  private fun losslessFitsNetwork(quality: echo.music.iad1tya.constants.AudioQuality): Boolean {
    if (addonStallCooldownRemainingMs() > 0L) return false
    val isMetered = runCatching { connectivityManager.isActiveNetworkMetered }.getOrDefault(false)
    val est = bandwidthMeter.bitrateEstimate
    echo.music.iad1tya.playback.StreamingTelemetry.setMeasuredBandwidthKbps(est / 1000L)
    if (quality == echo.music.iad1tya.constants.AudioQuality.LOSSLESS) {
      // Manual Lossless acts as a ceiling (Q2): temporarily yield if connection cannot sustain ~1.2 Mbps.
      return est >= 1_200_000L
    }
    return !isMetered && est >= LOSSLESS_MIN_BITRATE
  }

  /** YouTube's quality for [quality] on the current connection using hysteresis (zero flapping). */
  private fun youtubeQualityFor(
    quality: echo.music.iad1tya.constants.AudioQuality,
  ): echo.music.iad1tya.constants.AudioQuality {
    val est = bandwidthMeter.bitrateEstimate
    echo.music.iad1tya.playback.StreamingTelemetry.setMeasuredBandwidthKbps(est / 1000L)
    val (netClass, _) = echo.music.iad1tya.podcast.AdaptiveAbrPolicy.classifyNetwork(this)
    // Read Main-thread snapshots only — youtubeQualityFor() runs on LoadTask / Dispatchers.IO.
    val bufferedAhead = cachedBufferedAheadMs
    val currentKbps = cachedAudioBitrateKbps
    val now = android.os.SystemClock.elapsedRealtime()
    val picked =
      echo.music.iad1tya.podcast.AdaptiveAbrPolicy.selectAudioQualityWithHysteresis(
        currentTierKbps = currentKbps.coerceAtLeast(64),
        measuredBps = est,
        bufferAheadMs = bufferedAhead,
        msSinceLastSwitch = now - lastAbrSwitchAtMs,
        userCeiling = quality,
        networkClass = netClass,
        isDataSaver = dataSaverEnabledSnapshot,
        recentRebuffer = lastRebufferStartedAtMs > 0L,
      )
    if (picked != quality) {
      lastAbrSwitchAtMs = now
    }
    echo.music.iad1tya.playback.StreamingTelemetry.selectedQuality = picked.name
    return picked
  }

  /**
   * The player cache keeps a song's bytes under its media id whichever source they came from.
   * Lossless and YouTube bytes of one song must not mix: cached YouTube bytes kept playing in place
   * of the lossless stream, and a mix of both cannot be decoded. The cache records which source its
   * bytes came from, and they are dropped when the song now plays from the other. Entries older
   * than the record are judged by the format saved for the song.
   */
  private fun isSaavn320(extStream: com.music.echo.extensions.AddonStreamResponse?): Boolean =
    extStream != null && extStream.quality.contains("320")

  private fun addonStreamToPlaybackData(
    extStream: com.music.echo.extensions.AddonStreamResponse,
  ): PlaybackData {
    val flac = extStream.format.contains("flac", ignoreCase = true)
    val isAacMp4 =
      extStream.format.contains("aac", ignoreCase = true) ||
        extStream.format.contains("mp4", ignoreCase = true) ||
        extStream.format.contains("m4a", ignoreCase = true) ||
        extStream.url.substringBefore('?').endsWith(".mp4", ignoreCase = true) ||
        extStream.url.substringBefore('?').endsWith(".m4a", ignoreCase = true)
    val resolvedMimeType =
      when {
        flac -> "audio/flac"
        isAacMp4 -> "audio/mp4"
        else -> "audio/mpeg"
      }
    val is320 = extStream.quality.contains("320")
    val bitrate =
      when {
        flac -> 1411000
        is320 -> 320000
        extStream.quality.contains("160") -> 160000
        else -> 320000
      }
    return PlaybackData(
      audioConfig = null,
      videoDetails = null,
      playbackTracking = null,
      format =
        PlayerResponse.StreamingData.Format(
          itag = 0,
          url = extStream.url,
          mimeType = resolvedMimeType,
          bitrate = bitrate,
          width = null,
          height = null,
          contentLength = null,
          quality = extStream.quality,
          fps = null,
          qualityLabel = null,
          averageBitrate = bitrate,
          audioQuality =
            when {
              flac -> "AUDIO_QUALITY_LOSSLESS"
              bitrate >= 240000 -> "AUDIO_QUALITY_HIGH"
              else -> "AUDIO_QUALITY_MEDIUM"
            },
          approxDurationMs = null,
          audioSampleRate = if (flac) 44100 else 48000,
          audioChannels = 2,
          loudnessDb = null,
          lastModified = null,
          signatureCipher = null,
          cipher = null,
          audioTrack = null,
        ),
      streamUrl = extStream.url,
      streamExpiresInSeconds = 3600,
      headers = mapOf(),
    )
  }

  private fun claimPlayerCache(
    mediaId: String,
    fromAddon: Boolean,
    savedCodec: String?,
    quality: echo.music.iad1tya.constants.AudioQuality? = null,
    itag: Int? = null,
    contentLength: Long? = null,
    sourceTag: String? = null,
    mimeType: String? = null,
  ) {
    val wanted =
      sourceTag?.takeIf { it.isNotBlank() }
        ?: StreamReliabilityPolicy.computeSourceTag(
          fromAddon = fromAddon,
          mimeType = mimeType,
          bitrate = 0,
          quality = quality,
        )
    val wantedMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
    val currentSchemaVersion = CACHE_SCHEMA_VERSION
    val validItag = itag?.takeIf { it > 0 }
    val validLength = contentLength?.takeIf { it > 0L }
    runCatching {
      val meta = playerCache.getContentMetadata(mediaId)
      val cached = playerCache.getCachedSpans(mediaId).isNotEmpty()
      val recordedVersion = meta.get(CACHE_VERSION_KEY, -1L)
      val recorded = meta.get(CACHE_SOURCE_KEY, null as String?)
      val recordedMime = meta.get(CACHE_MIME_KEY, null as String?)
      val tier = if (!fromAddon) quality?.name else null
      val recordedTier = if (tier != null) meta.get(CACHE_QUALITY_KEY, null as String?) else null
      val recordedItag = meta.get(CACHE_ITAG_KEY, -1L)
      val recordedLength = meta.get(CACHE_LENGTH_KEY, -1L)

      val shouldDrop =
        when {
          !cached -> false
          // Preserve valid cached songs across normal app updates (legacy BuildConfig.VERSION_CODE
          // >= 100 entries remain valid; only untagged or broken schema versions are dropped).
          !isCacheVersionCompatible(recordedVersion, currentSchemaVersion) -> true
          recorded == null || recorded != wanted -> true
          wantedMime.isNotEmpty() && recordedMime != null && recordedMime != wantedMime -> true
          tier != null && isYoutubeCacheStale(recordedTier, tier) -> true
          validItag != null && recordedItag > 0L && recordedItag != validItag.toLong() -> true
          validLength != null && recordedLength > 0L && recordedLength != validLength -> true
          fromAddon &&
            androidx.media3.datasource.cache.ContentMetadata.getContentLength(meta) ==
              C.LENGTH_UNSET.toLong() -> true
          else -> false
        }

      if (shouldDrop) {
        if (isMediaPinnedOffline(mediaId)) {
          Timber.tag(TAG).d("Skipping cache drop for pinned offline download $mediaId")
        } else {
          Timber.tag(TAG).i(
            "Dropping stale cache of $mediaId (ver=$recordedVersion/$currentSchemaVersion, src=$recorded/$wanted, mime=$recordedMime/$wantedMime, tier=$recordedTier/$tier, itag=$recordedItag/$validItag, len=$recordedLength/$validLength)",
          )
          playerCache.removeResource(mediaId)
        }
      }

      val mutations =
        androidx.media3.datasource.cache.ContentMetadataMutations()
          .set(CACHE_SOURCE_KEY, wanted)
          .set(CACHE_VERSION_KEY, currentSchemaVersion)
      if (wantedMime.isNotEmpty()) mutations.set(CACHE_MIME_KEY, wantedMime)
      if (tier != null) mutations.set(CACHE_QUALITY_KEY, tier)
      if (validItag != null) mutations.set(CACHE_ITAG_KEY, validItag.toLong())
      if (validLength != null) mutations.set(CACHE_LENGTH_KEY, validLength)
      playerCache.applyContentMetadataMutations(mediaId, mutations)
    }
      .onFailure { Timber.tag(TAG).w(it, "Could not mark the cache source of $mediaId") }
  }

  private fun clearStalePlayerCacheOnAppUpdate() {
    val prefs = getSharedPreferences("cadence_cache_meta", Context.MODE_PRIVATE)
    val savedSchema = prefs.getLong("player_cache_schema_version", -1L)
    if (savedSchema == CACHE_SCHEMA_VERSION) return
    // First upgrade from per-versionCode wiping: preserve all existing valid cached songs.
    if (savedSchema == -1L) {
      prefs.edit().putLong("player_cache_schema_version", CACHE_SCHEMA_VERSION).apply()
      Timber.tag(TAG).i(
        "Adopted schema-based cache retention (schema=$CACHE_SCHEMA_VERSION); preserved existing media_store entries",
      )
      return
    }
    prefs.edit().putLong("player_cache_schema_version", CACHE_SCHEMA_VERSION).apply()
    scope.launch(Dispatchers.IO) {
      runCatching {
        // Read authoritative pins directly from Room so cleanup NEVER races
        // against async DownloadUtil.init populating _pinnedIds.
        val dbPinnedIds =
          runCatching { database.pinnedDownloadDao.getAllIdsBlocking().toSet() }
            .getOrDefault(emptySet())
        val mirrorPinnedIds =
          echo.music.iad1tya.playback.MediaStoreMigrator.readPinnedMirror(
            filesDir.resolve("media_store"),
          )
        val keys = playerCache.keys.toList()
        var cleared = 0
        var preservedPinned = 0
        keys.forEach { key ->
          // Re-check live active mediaId and pinned offline downloads on every iteration
          // because @PlayerCache and @DownloadCache share filesDir/media_store.
          val liveActiveId = currentMediaMetadata.value?.id
          if (key == liveActiveId) return@forEach
          if (key in dbPinnedIds || key in mirrorPinnedIds || isMediaPinnedOffline(key)) {
            preservedPinned++
            return@forEach
          }
          runCatching {
            playerCache.removeResource(key)
            cleared++
          }
        }
        Timber.tag(TAG).i(
          "Cleared $cleared/${keys.size} stale unpinned cache entries on cache schema bump ($savedSchema -> $CACHE_SCHEMA_VERSION); preserved $preservedPinned pinned downloads",
        )
      }.onFailure { e ->
        Timber.tag(TAG).w(e, "Failed clearing stale playerCache on schema bump")
      }
    }
  }

  private var currentMediaIdRetryCount = mutableMapOf<String, Int>()
  private val MAX_RETRY_PER_SONG = 3
  private val RETRY_DELAY_MS = 1000L

  private val recentlyFailedSongs = mutableSetOf<String>()
  private var failedSongsClearJob: Job? = null

  var castConnectionHandler: CastConnectionHandler? = null
    private set

  private val screenStateReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
          Intent.ACTION_SCREEN_OFF -> {
            echo.music.iad1tya.utils.DevicePerformanceGovernor.setScreenInteractive(false)
            if (::player.isInitialized) {
              screenOffVolumeKeyController?.update(
                playWhenReady = player.playWhenReady,
                playbackState = player.playbackState,
              )
              if (!player.isPlaying) {
                scope.launch(Dispatchers.IO) { DiscordPresenceManager.stop() }
              }
            }
          }
          Intent.ACTION_SCREEN_ON -> {
            echo.music.iad1tya.utils.DevicePerformanceGovernor.setScreenInteractive(true)
            if (::player.isInitialized) {
              screenOffVolumeKeyController?.update(
                playWhenReady = player.playWhenReady,
                playbackState = player.playbackState,
              )
              if (player.isPlaying) {
                scope.launch { currentSong.value?.let { song -> ensurePresenceManager() } }
              }
            }
          }
        }
      }
    }

  private val audioDeviceCallback =
    object : AudioDeviceCallback() {
      override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
        super.onAudioDevicesRemoved(removedDevices)
        removedDevices?.filter { it.isSink }?.forEach { diagLog("route", "output removed: ${deviceText(it)}") }
      }

      override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
        super.onAudioDevicesAdded(addedDevices)
        addedDevices?.filter { it.isSink }?.forEach { diagLog("route", "output added: ${deviceText(it)}") }
        val hasBluetooth =
          addedDevices?.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
              it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
              (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
          } == true

        if (hasBluetooth) {
          if (dataStore.get(ResumeOnBluetoothConnectKey, false) && ::player.isInitialized) {
            if (
              player.playbackState == Player.STATE_READY &&
                !player.isPlaying &&
                !AudioFocusPolicy.isCallAudioMode(audioManager.mode) &&
                castConnectionHandler?.isCasting?.value != true &&
                requestAudioFocus()
            ) {
              playWithFade()
            }
          }
        }
      }
    }

  override fun startForegroundService(service: Intent): android.content.ComponentName? {
    return try {
      super.startForegroundService(service)
    } catch (e: Exception) {
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          e is android.app.ForegroundServiceStartNotAllowedException
      ) {
        Timber.e(e, "Suppressed ForegroundServiceStartNotAllowedException in MusicService")
        null
      } else {
        throw e
      }
    }
  }

  private var dynamicIslandController: echo.music.iad1tya.ui.island.DynamicIslandController? = null

  override fun onCreate() {
    super.onCreate()
    isRunning = true
    isServiceDestroyed = false
    ipVersion = runCatching { dataStore.get(IpVersionKey).toEnum(IpVersion.AUTO) }.getOrDefault(IpVersion.AUTO)
    YTPlayerUtils.attachPremiumPrefs(this)
    // Keep Smart Shuffle aligned with ExoPlayer shuffleModeEnabled on cold start (activated
    // automatically as soon as an eligible >= 3-song music queue loads).
    smartShuffleEnabledFlow.value = false
    scope.launch(Dispatchers.IO) {
      delay(4_000L)
      tasteHistoryBackfill.runIfNeeded()
    }
    dynamicIslandController =
      echo.music.iad1tya.ui.island.DynamicIslandController(
        context = this,
        onTogglePlayPause = {
          if (::player.isInitialized) {
            if (player.playWhenReady) player.pause() else player.play()
          }
        },
        onPrev = {
          if (::player.isInitialized) player.seekToPreviousMediaItem()
        },
        onNext = {
          if (::player.isInitialized) player.seekToNextMediaItem()
        },
        onToggleLike = { toggleLike() },
        onSeekTo = { posMs ->
          if (::player.isInitialized) player.seekTo(posMs)
        },
      )
    scope.launch {
      dataStore.data
        .map { prefs ->
          Pair(
            prefs[echo.music.iad1tya.constants.DynamicIslandEnabledKey] == true,
            echo.music.iad1tya.ui.island.IslandUserAdjustments(
              anchorMode = prefs[echo.music.iad1tya.constants.DynamicIslandAnchorModeKey] ?: "auto",
              topOffsetDp = prefs[echo.music.iad1tya.constants.DynamicIslandTopOffsetDpKey] ?: 0f,
              horizontalOffsetDp =
                prefs[echo.music.iad1tya.constants.DynamicIslandHorizontalOffsetDpKey] ?: 0f,
              widthScale = prefs[echo.music.iad1tya.constants.DynamicIslandWidthScaleKey] ?: 1.0f,
            ),
          )
        }
        .distinctUntilChanged()
        .collect { (enabled, adjustments) ->
          dynamicIslandController?.setConfig(enabled, adjustments)
        }
    }
    echo.music.iad1tya.playback.mix.MixDiagLog.init(java.io.File(filesDir, "mixlog"))
    diagLog("service", "created")
    runCatching {
      // System broadcasts only: not exported (required from Android 14), the system still sends them.
      androidx.core.content.ContextCompat.registerReceiver(
        this,
        diagReceiver,
        android.content.IntentFilter().apply {
          addAction(Intent.ACTION_POWER_CONNECTED)
          addAction(Intent.ACTION_POWER_DISCONNECTED)
          addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
          addAction(android.app.UiModeManager.ACTION_ENTER_CAR_MODE)
          addAction(android.app.UiModeManager.ACTION_EXIT_CAR_MODE)
        },
        androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
      )
    }.onFailure { diagLog("service", "charger/car receiver not registered: $it") }
    // A song shown by a mix of a previous instance is not the one this player is on.
    MixDisplay.clear()
    instanceRef = java.lang.ref.WeakReference(this)

    // Workaround for ForegroundServiceStartNotAllowedException
    setListener(
      object : Listener {
        override fun onForegroundServiceStartNotAllowedException() {
          Timber.tag(TAG)
            .e("ForegroundServiceStartNotAllowedException caught by MediaSessionService listener")
          reportException(
            Exception(
              "ForegroundServiceStartNotAllowedException caught by MediaSessionService listener",
            ),
          )
        }
      },
    )

    playerInitialized.value = false

    scrobbleManager = ScrobbleManager(scope)

    scope.launch {
      dataStore.data
        .map { prefs ->
          arrayOf<Any?>(
            runCatching { prefs[EnableLastFMScrobblingKey] }.getOrNull() ?: false,
            runCatching { prefs[LastFMUseNowPlaying] }.getOrNull() ?: false,
            runCatching { prefs[LastFMUseSendLikes] }.getOrNull() ?: false,
            runCatching { prefs[LastFMSessionKey] }.getOrNull(),
            runCatching { prefs[PauseListenHistoryKey] }.getOrNull() ?: false,
            runCatching { prefs[ScrobbleDelayPercentKey] }.getOrNull()
              ?: echo.music.iad1tya.utils.lastfm.LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT,
            runCatching { prefs[ScrobbleMinSongDurationKey] }.getOrNull()
              ?: echo.music.iad1tya.utils.lastfm.LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION,
            runCatching { prefs[ScrobbleDelaySecondsKey] }.getOrNull()
              ?: echo.music.iad1tya.utils.lastfm.LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS,
          )
        }
        .distinctUntilChanged { a, b -> a.contentEquals(b) }
        .collect { arr ->
          val historyPaused = arr[4] as Boolean
          scrobbleManager?.enableScrobbling = (arr[0] as Boolean) && !historyPaused
          scrobbleManager?.useNowPlaying = (arr[1] as Boolean) && !historyPaused
          scrobbleManager?.useSendLikes = arr[2] as Boolean
          echo.music.iad1tya.utils.lastfm.LastFM.sessionKey = arr[3] as? String
          scrobbleManager?.scrobbleDelayPercent = arr[5] as Float
          scrobbleManager?.minSongDuration = arr[6] as Int
          scrobbleManager?.scrobbleDelaySeconds = arr[7] as Int
        }
    }

    runCatching {
      CadenceNotificationChannels.init(this)
    }.onFailure { e ->
      Timber.tag(TAG).e(e, "Failed to initialize notification channels")
      reportException(e)
    }

    setMediaNotificationProvider(
      CadenceNotificationProvider(this, { NOTIFICATION_ID }, CHANNEL_ID, R.string.music_player).apply {
        setSmallIcon(echo.music.iad1tya.utils.IconUtils.getActiveNotificationIconRes(this@MusicService))
      },
    )
    player = createExoPlayer()
    _playerFlow.value = player
    player.addListener(this@MusicService)
    sleepTimer = SleepTimer(scope, player)
    player.addListener(sleepTimer)
    playerInitialized.value = true
    clearStalePlayerCacheOnAppUpdate()
    Timber.tag(TAG).d("Player successfully initialized")

    audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
    abandonAudioFocus()
    setupAudioFocusRequest()

    mediaLibrarySessionCallback.ensureActive()
    mediaLibrarySessionCallback.apply {
      service = this@MusicService
      toggleLike = ::toggleLike
      toggleStartRadio = ::toggleStartRadio
      // From the car there is no question to answer: turned on, it also picks the best next song.
      toggleMix = { setMixForCurrentQueue(!mixOn.value, pickBest = true) }
      toggleLibrary = ::toggleLibrary
      onAutomotiveConnected = {
        prefetchQueueArtwork()
        // Once the session counts the car among its controllers (after this call returns).
        scope.launch {
          delay(500)
          refreshCarTags()
        }
      }
      onAutomotiveDisconnected = { refreshCarTags() }
    }
    mediaSession =
      MediaLibrarySession.Builder(
          this,
          SessionArtworkPlayer(
            this,
            player,
            sessionLyricInfo,
            ::runWithSkipFade,
            ::settlePendingSkip,
            ::carTags,
          ),
          mediaLibrarySessionCallback,
        )
        .setSessionActivity(
          PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
          ),
        )
        .setBitmapLoader(sessionBitmapLoader)
        .setCommandButtonsForMediaItems(automotiveItemActions())
        .build()
    screenOffVolumeKeyController =
      ScreenOffVolumeKeyController(
        context = this,
        audioManager = audioManager,
        isPlaybackRequested = { player.playWhenReady },
        onPlayRequested = { player.play() },
        onPauseRequested = { player.pause() },
        onNextTrack = { player.seekToNext() },
        onPreviousTrack = { player.seekToPrevious() },
        onLongPressPreviousTrack = { player.seekToPreviousMediaItem() },
        onFastForwardRequested = { player.seekForward() },
        onRewindRequested = { player.seekBack() },
        onStopRequested = { player.stop() },
      )
    observeFailedLikedAutoDownloads()
    scope.launch {
      dataStore.data
        .map { it[ScreenOffVolumeKeyControlsKey] ?: false }
        .distinctUntilChanged()
        .collect { screenOffVolumeKeyController?.setUserEnabled(it) }
    }
    player.repeatMode = dataStore.get(RepeatModeKey, REPEAT_MODE_OFF)

    if (dataStore.get(RememberShuffleAndRepeatKey, true)) {
      player.shuffleModeEnabled = dataStore.get(ShuffleModeKey, false)
    }

    val sessionToken = SessionToken(this, ComponentName(this, MusicService::class.java))
    val future = MediaController.Builder(this, sessionToken).buildAsync()
    controllerFuture = future
    future.addListener({ runCatching { future.get() } }, MoreExecutors.directExecutor())

    connectivityManager = getSystemService()!!
    connectivityObserver = NetworkConnectivityObserver(this)

    val screenStateFilter =
      IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_SCREEN_OFF)
      }
    androidx.core.content.ContextCompat.registerReceiver(
      this,
      screenStateReceiver,
      screenStateFilter,
      androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
    )

    audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)

    audioQuality = getEffectiveAudioQuality()
    ipVersion = dataStore.get(IpVersionKey).toEnum(IpVersion.AUTO)
    YouTube.ipVersion = ipVersion
    persistentQueueEnabled = dataStore.get(PersistentQueueKey, true)
    jioSaavnEnabledSnapshot = dataStore.get(JioSaavnSourceEnabledKey, true)
    scope.launch {
      dataStore.data
        .map { it[PersistentQueueKey] ?: true }
        .distinctUntilChanged()
        .collect { persistentQueueEnabled = it }
    }
    scope.launch {
      dataStore.data
        .map { it[JioSaavnSourceEnabledKey] ?: true }
        .distinctUntilChanged()
        .collect { jioSaavnEnabledSnapshot = it }
    }
    scope.launch {
      extensionManager.addonsFlow
        .map { addons -> addons.any { it.enabled } }
        .distinctUntilChanged()
        .collect { hasEnabledAddonsSnapshot = it }
    }
    scope.launch {
      dataStore.data
        .map { it[PreferExtensionAudioKey] ?: true }
        .distinctUntilChanged()
        .collect { preferExtensionAudioSnapshot = it }
    }
    scope.launch {
      dataStore.data
        .map { it[echo.music.iad1tya.constants.DataSaverEnabledKey] ?: false }
        .distinctUntilChanged()
        .collect { dataSaverEnabledSnapshot = it }
    }
    playerVolume = MutableStateFlow(restorePlayerVolume(dataStore.get(PlayerVolumeKey, 1f)))

    initializeCast()

    scope.launch {
      eqProfileRepository.activeProfile.collect { profile ->
        hasCustomEqProfile = profile != null
        if (profile != null) {
          val result = dspController.applyProfile(profile)
          if (result.isSuccess && player.playbackState == Player.STATE_READY && player.isPlaying) {

            player.seekTo(player.currentPosition)
          }
        } else {
          dspController.disableEqualizer()
          if (player.playbackState == Player.STATE_READY && player.isPlaying) {
            player.seekTo(player.currentPosition)
          }
        }
        setupLoudnessEnhancer()
      }
    }

    scope.launch {
      usbDacManager.activeDacFlow
        .map { it as? echo.music.usbaudio.DacDeviceState.Connected }
        .distinctUntilChanged { old, new -> old === new }
        .drop(1)
        .collect {
          syncUsbDacVolume()
          // Seek on both connect and disconnect (even while paused) so RoutingAudioSink
          // flushes/reselects between UsbDacAudioSink and DefaultAudioSink and resets stream
          // timing while preserving paused state.
          if (player.playbackState == Player.STATE_READY) {
            player.seekTo(player.currentPosition)
          }
        }
    }

    scope.launch {
      dataStore.data
        .map { it[EnableBitPerfectUsbDacKey] ?: false }
        .distinctUntilChanged()
        .collect { enabled ->
          val wasEnabled = isBitPerfectEnabled
          isBitPerfectEnabled = enabled
          if (enabled) {
            usbDacManager.register()
          } else {
            usbDacManager.unregister()
          }
          syncUsbDacVolume()
          // Refresh the sink even when paused so RoutingAudioSink/UsbDacAudioSink rebases its
          // stream timing on resume while preserving the paused state.
          if (wasEnabled != enabled && player.playbackState == Player.STATE_READY) {
            player.seekTo(player.currentPosition)
          }
        }
    }

    scope.launch {
      connectivityObserver.networkStatus.collect { isConnected ->
        isNetworkConnected.value = isConnected
        if (isConnected && automixEnabled) {
          analysisQueue.wake()
        }
        if (isConnected && waitingForNetworkConnection.value) {
          triggerRetry()
        }

        if (isConnected && player.isPlaying) {
          val mediaId = player.currentMetadata?.id
          if (mediaId != null) {
            database.song(mediaId).first()?.let { song -> ensurePresenceManager() }
          }
        }
      }
    }

    scope.launch {
      dataStore.data
        .map {
          val listenBrainz = it[echo.music.iad1tya.constants.ListenBrainzEnabledKey] ?: false
          val dataSaver = it[echo.music.iad1tya.constants.DataSaverEnabledKey] ?: false
          if (dataSaver) false else listenBrainz
        }
        .distinctUntilChanged()
        .collect { listenBrainzEnabled = it }
    }

    scope.launch {
      dataStore.data
        .map { it[echo.music.iad1tya.constants.ListenBrainzTokenKey] ?: "" }
        .distinctUntilChanged()
        .collect { listenBrainzToken = it }
    }

    var isFirstPreferredAddonEmit = true
    scope.launch {
      dataStore.data
        .map { it[PreferredAudioAddonIdKey].orEmpty() }
        .distinctUntilChanged()
        .collect {
          if (isFirstPreferredAddonEmit) {
            isFirstPreferredAddonEmit = false
            return@collect
          }

          // Invalidate resolutions started with the previous audio source.
          // Include every queued item because player-cache bytes can outlive URL entries.
          preloadJob?.cancel()
          val mediaItem = player.currentMediaItem
          val cachedMediaIds =
            synchronized(preferredAddonCacheLock) {
              val ids = songUrlCache.keys.map { it.substringBeforeLast("_") }.toMutableSet()
              preferredAddonGeneration.incrementAndGet()
              songUrlCache.clear()
              ids
            }
          (0 until player.mediaItemCount).mapTo(cachedMediaIds) {
            player.getMediaItemAt(it).mediaId
          }
          mediaItem?.mediaId?.let(cachedMediaIds::add)
          cachedMediaIds.forEach { cachedMediaId ->
            removeCachedIfUnpinned(cachedMediaId)
          }

          val currentIndex = player.currentMediaItemIndex
          if (mediaItem != null && currentIndex != C.INDEX_UNSET) {
            val currentPosition = player.currentPosition
            val wasPlaying = player.playWhenReady
            player.stop()
            player.seekTo(currentIndex, currentPosition)
            player.prepare()
            player.playWhenReady = wasPlaying
          }

          preloadUpcomingItems()
        }
    }

    var isFirstQualityEmit = true
    scope.launch {
      dataStore.data
        .map { getEffectiveAudioQuality() }
        .distinctUntilChanged()
        .collect { newQuality ->
          val oldQuality = audioQuality
          audioQuality = newQuality

          if (isFirstQualityEmit) {
            isFirstQualityEmit = false
            Timber.tag("MusicService").i("QUALITY INIT: $newQuality")
            return@collect
          }

          Timber.tag("MusicService").i("QUALITY CHANGED: $oldQuality -> $newQuality")

          Timber.tag("MusicService")
            .i(
              "QUALITY CHANGED: $oldQuality -> $newQuality. Will take effect starting from the next song.",
            )

          // Clear cache for upcoming songs so they fetch the new quality, keeping the currently
          // playing track's URL cache entry intact.
          synchronized(preferredAddonCacheLock) {
            val currentMediaId = player.currentMediaItem?.mediaId
            val currentCachedEntry = currentMediaId?.let { mediaId ->
              songUrlCache.filter { it.key.startsWith("${mediaId}_") }
            }
            songUrlCache.clear()
            if (currentCachedEntry != null) {
              songUrlCache.putAll(currentCachedEntry)
            }
          }

          // Re-trigger prefetch to fetch the next songs in the new quality
          preloadUpcomingItems()
        }
    }

    var isFirstIpVersionEmit = true
    scope.launch {
      dataStore.data
        .map {
          (try {
              it[IpVersionKey]
            } catch (e: Exception) {
              null
            })
            ?.toEnum(IpVersion.AUTO) ?: IpVersion.AUTO
        }
        .distinctUntilChanged()
        .collect { newIpVersion ->
          val oldIpVersion = ipVersion
          ipVersion = newIpVersion
          YouTube.ipVersion = newIpVersion

          if (isFirstIpVersionEmit) {
            isFirstIpVersionEmit = false
            Timber.tag("MusicService").i("IP VERSION INIT: $newIpVersion")
            return@collect
          }

          Timber.tag("MusicService").i("IP VERSION CHANGED: $oldIpVersion -> $newIpVersion")

          val mediaId = player.currentMediaItem?.mediaId ?: return@collect
          val currentPosition = player.currentPosition
          val currentIndex = player.currentMediaItemIndex
          val wasPlaying = player.isPlaying

          invalidateSongUrls(mediaId)

          player.stop()
          player.seekTo(currentIndex, currentPosition)
          player.prepare()
          if (player.playWhenReady) {
            player.play()
          }
          if (wasPlaying) {
            player.play()
          }
        }
    }

    combine(playerVolume, isMuted) { volume, muted -> if (muted) 0f else volume }
      .collectLatest(scope) { player.volume = it }

    dataStore.data
      .map { it[CrossfadeManualSkipKey] ?: false }
      .distinctUntilChanged()
      .collect(scope) { crossfadeManualSkip = it }

    currentSong.debounce(1000).collect(scope) { song ->
      if (!notificationDismissedByUser && !isSessionReleased) {
        updateNotification()
      }
      updateWidgetUI(player.isPlaying)
    }

    // The car's Mix button and the "· Mix" after the artist follow the switch, wherever it was turned.
    mixOn.drop(1).collect(scope) {
      if (!notificationDismissedByUser && !isSessionReleased) {
        updateNotification()
      }
      refreshCarTags()
    }

    combine(
        currentMediaMetadata.distinctUntilChangedBy { it?.id },
        dataStore.data
          .map {
            val showLyrics =
              (try {
                it[ShowLyricsKey]
              } catch (e: Exception) {
                null
              }) ?: false
            val dataSaver = it[echo.music.iad1tya.constants.DataSaverEnabledKey] ?: false
            if (dataSaver) false else showLyrics
          }
          .distinctUntilChanged(),
      ) { mediaMetadata, showLyrics ->
        mediaMetadata to showLyrics
      }
      .collectLatest(scope) { (mediaMetadata, showLyrics) ->
        if (
          showLyrics &&
            mediaMetadata != null &&
            !echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value &&
            database.lyrics(mediaMetadata.id).first() == null
        ) {
          val lyricsWithProvider = lyricsHelper.getLyrics(mediaMetadata)
          if (!lyricsWithProvider.isTransientFailure) {
            val fetchedLyrics = lyricsWithProvider.lyrics
            if (
              !fetchedLyrics.isNullOrBlank() ||
                !echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value
            ) {
              database.query {
                upsert(
                  LyricsEntity(
                    id = mediaMetadata.id,
                    lyrics = fetchedLyrics ?: "",
                    provider = lyricsWithProvider.providerName,
                  ),
                )
              }
            }
          }
        }
      }

    // ColorOS / OxygenOS lock-screen and AOD lyrics: publish the current song's synced
    // lyrics as MediaMetadata["lyricInfo"] on the session. Other systems ignore it.
    currentMediaMetadata
      .distinctUntilChangedBy { it?.id }
      .flatMapLatest { metadata ->
        if (metadata == null) {
          flowOf<Pair<echo.music.iad1tya.models.MediaMetadata?, String?>>(null to null)
        } else {
          database.lyrics(metadata.id).map { metadata to it?.lyrics }.distinctUntilChanged()
        }
      }
      .collectLatest(scope) { (metadata, lyrics) ->
        if (metadata == null) return@collectLatest
        val generation = sessionLyricInfo.generationFor(metadata.id)
        val json =
          withContext(Dispatchers.Default) {
            OplusLyricInfo.build(
              packageName = packageName,
              songId = metadata.id,
              title = metadata.title,
              artist = metadata.artists.joinToString { it.name },
              durationSec = metadata.duration,
              lyrics = lyrics,
              generation = generation,
            )
          }
        if (sessionLyricInfo.set(metadata.id, json) && ::mediaSession.isInitialized) {
          (mediaSession.player as? SessionArtworkPlayer)?.onLyricInfoChanged()
        }
      }

    dataStore.data
      .map {
        (try {
          it[SpatialAudioKey]
        } catch (e: Exception) {
          null
        }) ?: false
      }
      .distinctUntilChanged()
      .collectLatest(scope) { spatialAudioEnabled ->
        val width = if (spatialAudioEnabled) SPATIAL_AUDIO_WIDTH else 1f
        playerStereoWideners.values.forEach { it.width = width }
      }

    dataStore.data
      .map {
        ((try {
          it[SkipSilenceKey]
        } catch (e: Exception) {
          null
        }) ?: false) to
          ((try {
            it[SkipSilenceInstantKey]
          } catch (e: Exception) {
            null
          }) ?: false)
      }
      .distinctUntilChanged()
      .collectLatest(scope) { (skipSilence, instantSkip) ->
        player.skipSilenceEnabled = skipSilence
        secondaryPlayer?.skipSilenceEnabled = skipSilence

        val enableInstant = skipSilence && instantSkip
        instantSilenceSkipEnabled.value = enableInstant

        playerSilenceProcessors.values.forEach { processor ->
          processor.instantModeEnabled = enableInstant
          if (!enableInstant) {
            processor.resetTracking()
          }
        }

        if (!enableInstant) {
          silenceSkipJob?.cancel()
        }
      }

    combine(
        currentFormat,
        dataStore.data
          .map {
            (try {
              it[AudioNormalizationKey]
            } catch (e: Exception) {
              null
            }) ?: true
          }
          .distinctUntilChanged(),
        dataStore.data
          .map {
            (try {
              it[echo.music.iad1tya.constants.AudioLoudnessPresetKey]
            } catch (e: Exception) {
              null
            })
          }
          .distinctUntilChanged(),
        dataStore.data
          .map {
            (try {
              it[echo.music.iad1tya.constants.BassWarmthHeadphonesKey]
            } catch (e: Exception) {
              null
            }) ?: true
          }
          .distinctUntilChanged(),
      ) { format, normalizeAudio, loudnessPreset, bassWarmth ->
        listOf(format, normalizeAudio, loudnessPreset, bassWarmth)
      }
      .collectLatest(scope) { setupLoudnessEnhancer() }

    combine(
        dataStore.data.map {
          (try {
            it[AudioOffload]
          } catch (e: Exception) {
            null
          }) ?: false
        },
        dataStore.data.map {
          (try {
            it[CrossfadeEnabledKey]
          } catch (e: Exception) {
            null
          }) ?: false
        },
      ) { offloadPref, crossfadeEnabled ->
        if (crossfadeEnabled) false else offloadPref
      }
      .distinctUntilChanged()
      .collectLatest(scope) { useOffload ->
        player.setOffloadEnabled(useOffload)
        secondaryPlayer?.setOffloadEnabled(useOffload)
      }

    combine(
        dataStore.data.map { prefs ->
          val baseDuration = prefs[CrossfadeDurationKey] ?: 5f
          val lengthName = prefs[CrossmixLengthKey] ?: CrossmixLength.MEDIUM.name
          val length = runCatching { CrossmixLength.valueOf(lengthName) }.getOrDefault(CrossmixLength.MEDIUM)
          Triple(
            prefs[CrossfadeEnabledKey] ?: false,
            CrossmixPlanner.effectiveDurationMs(baseDuration, length) / 1000f,
            prefs[CrossfadeGaplessKey] ?: true,
          )
        },
        listenTogetherManager.roomState,
      ) { (enabled, duration, gapless), roomState ->
        Triple(enabled && roomState == null, duration, gapless)
      }
      .distinctUntilChanged()
      .collect(scope) { (enabled, duration, gapless) ->
        crossfadeEnabled = enabled
        crossfadeDuration = duration * 1000f
        crossfadeGapless = gapless
        if (enabled) {
          prepareAutomixForCurrentPair()
          scheduleCrossfade()
        } else {
          crossfadeTriggerJob?.cancel()
          crossfadeTriggerJob = null
          automixDebugInfo.value = null
        }
      }

    dataStore.data
      .map {
        (try {
          it[ForceOpusKey]
        } catch (e: Exception) {
          null
        }) ?: true
      }
      .distinctUntilChanged()
      .collect(scope) { YTPlayerUtils.forceOpusEnabled = it }

    // The mix follows the queue it was started with (see startMixSession).
    activeQueue.collect(scope) { queue ->
      mixStartPending?.let { pick ->
        if (queue !is EmptyQueue && android.os.SystemClock.elapsedRealtime() - mixStartPendingAt <= MIX_PENDING_MS) {
          mixQueue = queue
          mixPickBest.value = pick
          mixStartPending = null
        }
      }
      applyMixState()
    }

    // Keep cached preferences in sync so Player.Listener callbacks can read
    // them without blocking the main thread.
    dataStore.data
      .map {
        (try {
          it[RepeatModeKey]
        } catch (e: Exception) {
          null
        }) ?: REPEAT_MODE_OFF
      }
      .distinctUntilChanged()
      .collect(scope) { cachedRepeatMode = it }

    dataStore.data
      .map {
        (try {
          it[ShuffleModeKey]
        } catch (e: Exception) {
          null
        }) ?: false
      }
      .distinctUntilChanged()
      .collect(scope) { cachedShuffleEnabled = it }

    dataStore.data
      .map {
        val preload =
          (try {
            it[PreloadNextSongEnabledKey]
          } catch (e: Exception) {
            null
          }) ?: true
        val dataSaver = it[echo.music.iad1tya.constants.DataSaverEnabledKey] ?: false
        if (dataSaver) false else preload
      }
      .distinctUntilChanged()
      .collect(scope) { cachedPreloadEnabled = it }

    dataStore.data
      .map {
        (try {
          it[PreloadNextSongLimitKey]
        } catch (e: Exception) {
          null
        }) ?: 1
      }
      .distinctUntilChanged()
      .collect(scope) { cachedPreloadLimit = it }

    dataStore.data
      .map {
        (try {
          it[PreloadLyricsEnabledKey]
        } catch (e: Exception) {
          null
        }) ?: true
      }
      .distinctUntilChanged()
      .collect(scope) { cachedPreloadLyrics = it }

    if (dataStore.get(PersistentQueueKey, true)) {
      scope.launch(Dispatchers.IO) {
        playerInitialized.first { it }
        if (!isActive) return@launch

        val queueFile = filesDir.resolve(PERSISTENT_QUEUE_FILE)
        val automixFile = filesDir.resolve(PERSISTENT_AUTOMIX_FILE)
        val playerStateFile = filesDir.resolve(PERSISTENT_PLAYER_STATE_FILE)

        val persistQueue =
          if (queueFile.exists()) {
            runCatching {
              queueFile.inputStream().use { fis ->
                java.io.BufferedInputStream(fis).use { bis ->
                  ObjectInputStream(bis).use { oos -> oos.readObject() as PersistQueue }
                }
              }
            }
              .onFailure { error ->
                Timber.tag(TAG).w(error, "Failed to read persisted queue, deleting corrupted file")
                runCatching { queueFile.delete() }
              }
              .getOrNull()
          } else null

        val persistAutomix =
          if (automixFile.exists()) {
            runCatching {
              automixFile.inputStream().use { fis ->
                java.io.BufferedInputStream(fis).use { bis ->
                  ObjectInputStream(bis).use { oos -> oos.readObject() as PersistQueue }
                }
              }
            }
              .onFailure { error ->
                Timber.tag(TAG).w(error, "Failed to read automix queue, deleting corrupted file")
                runCatching { automixFile.delete() }
              }
              .getOrNull()
          } else null

        val persistPlayerState =
          if (playerStateFile.exists()) {
            runCatching {
              playerStateFile.inputStream().use { fis ->
                java.io.BufferedInputStream(fis).use { bis ->
                  ObjectInputStream(bis).use { oos -> oos.readObject() as PersistPlayerState }
                }
              }
            }
              .onFailure { error ->
                Timber.tag(TAG).w(error, "Failed to read player state, deleting corrupted file")
                runCatching { playerStateFile.delete() }
              }
              .getOrNull()
          } else null

        val mixState =
          if (persistQueue != null) {
            runCatching { filesDir.resolve(PERSISTENT_MIX_FILE).readText().trim() }.getOrNull()
          } else null

        withContext(Dispatchers.Main) {
          if (!isActive) return@withContext
          try {
            if (persistAutomix != null) {
              runCatching { automixItems.value = persistAutomix.items.map { it.toMediaItem() } }
            }

            if (persistPlayerState != null) {
              playerVolume.value = restorePlayerVolume(persistPlayerState.volume)
            }

            if (persistQueue != null && !queueTakenOver) {
              runCatching {
                val restoredQueue = persistQueue.toQueue()
                this@MusicService.restoredQueue = restoredQueue
                // The queue was playing mixed: it goes on mixed, as if Mix had been pressed on it.
                if (mixState?.startsWith("on") == true) {
                  automixLog("mix: the queue restored was playing mixed, the Mix goes on")
                  startMixSession(pickBest = mixState.endsWith("best"))
                }
                val playJob =
                  playQueue(
                    queue = restoredQueue,
                    playWhenReady = false,
                    restoredShuffledIndices = persistQueue.shuffledIndices,
                  )
                playJob.join()

                if (
                  !queueTakenOver &&
                    persistPlayerState != null &&
                    persistPlayerState.currentMediaItemIndex < player.mediaItemCount
                ) {
                  player.seekTo(
                    persistPlayerState.currentMediaItemIndex,
                    persistPlayerState.currentPosition,
                  )
                }
                // Restore podcast session snapshot (VIDEO/AUDIO mode, speed, show metadata) when matching active episode.
                runCatching {
                  val snap = echo.music.iad1tya.podcast.PodcastSessionSnapshot.read(applicationContext)
                  val activeMeta = player.currentMetadata
                  if (
                    snap != null &&
                    activeMeta != null &&
                    snap.videoId == activeMeta.id &&
                    snap.savedAtMs > 0L &&
                    System.currentTimeMillis() >= snap.savedAtMs &&
                    (System.currentTimeMillis() - snap.savedAtMs) < 24L * 60L * 60L * 1000L
                  ) {
                    val pvState = echo.music.iad1tya.ui.player.podcast.PodcastVideoSession.state
                    pvState.seedForLaunch(
                      videoId = snap.videoId,
                      mode = snap.modeEnum,
                      showName = snap.showTitle.takeIf { it.isNotBlank() },
                      showChannelId = snap.showBrowseId.takeIf { it.isNotBlank() },
                    )
                    if (snap.playbackSpeed in 0.5f..3.0f) {
                      pvState.playbackSpeed = snap.playbackSpeed
                      player.playbackParameters = PlaybackParameters(snap.playbackSpeed, 1f)
                    }
                    if (snap.positionMs > player.currentPosition + 5_000L) {
                      player.seekTo(snap.positionMs)
                    }
                  }
                }
                // Restore manualQueueUids & sessionPlayedMediaIds from crash-safe JSON sidecar.
                runCatching {
                  val metaFile = filesDir.resolve(PERSISTENT_QUEUE_META_FILE)
                  if (metaFile.exists()) {
                    val metaObj = org.json.JSONObject(metaFile.readText())
                    val playedArr = metaObj.optJSONArray("playedIds")
                    if (playedArr != null) {
                      sessionPlayedMediaIds.clear()
                      for (i in 0 until playedArr.length()) {
                        playedArr.optString(i).takeIf { it.isNotBlank() }?.let { sessionPlayedMediaIds.add(it) }
                      }
                    }
                    val manualArr = metaObj.optJSONArray("manualIndices")
                    val tl = player.currentTimeline
                    if (manualArr != null && !tl.isEmpty) {
                      val win = Timeline.Window()
                      manualQueueUids.clear()
                      for (i in 0 until manualArr.length()) {
                        val idx = manualArr.optInt(i, -1)
                        if (idx in 0 until tl.windowCount && idx != player.currentMediaItemIndex) {
                          tl.getWindow(idx, win)
                          manualQueueUids.add(win.uid)
                        }
                      }
                      publishManualQueueState()
                    }
                    val recArr = metaObj.optJSONArray("recommendedIndices")
                    if (recArr != null && !tl.isEmpty) {
                      val win = Timeline.Window()
                      recommendedQueueUids.clear()
                      for (i in 0 until recArr.length()) {
                        val idx = recArr.optInt(i, -1)
                        if (idx in 0 until tl.windowCount) {
                          tl.getWindow(idx, win)
                          recommendedQueueUids.add(win.uid)
                        }
                      }
                      publishRecommendedQueueState()
                    }
                  }
                }
                currentMediaMetadata.value = player.currentMetadata
              }
                .onFailure { error ->
                  Timber.tag(TAG).w(error, "Failed to restore persisted queue into player")
                }
            }
          } finally {
            queueRestored = true
            queueRestoredDeferred.complete(Unit)
          }
        }
      }
    } else {
      queueRestored = true
      queueRestoredDeferred.complete(Unit)
    }

    scope.launch {
      _isPlayingState.collectLatest { playing ->
        if (!playing) return@collectLatest
        while (isActive) {
          delay(10.seconds)
          if (dataStore.get(PersistentQueueKey, true) && player.isPlaying) {
            saveQueueToDisk()
          }
        }
      }
    }

    scope.launch {
      _isPlayingState.collectLatest { playing ->
        if (!playing) return@collectLatest
        while (isActive) {
          delay(PODCAST_SAVE_INTERVAL_MS)
          if (player.isPlaying) {
            savePodcastPosition()
            reportEpisodeProgress(paused = false)
          }
        }
      }
    }

    scope.launch { PodcastProgress.speed.collect { applyEpisodeSpeed() } }
  }

  /** Waits for the saved queue to be back in the player, within a bound. */
  internal suspend fun awaitQueueRestored() {
    withTimeoutOrNull(QUEUE_RESTORE_WAIT_MS) { queueRestoredDeferred.await() }
  }

  /** Set once a controller replaced the queue, so a late restore does not undo it. */
  @Volatile private var queueTakenOver = false

  /**
   * A controller (Android Auto, a voice request) is about to set its own items: the app's queue no
   * longer owns the player, so it must not append its next pages to them.
   */
  internal fun releaseQueueToSession() {
    // A controller (Android Auto, a voice request) starts its own queue: not the mixed one.
    mixQueue = null
    queueTakenOver = true
    automixItems.value = emptyList()
    loadMoreJob?.cancel()
    queueGeneration++
    currentQueue = EmptyQueue
  }

  /**
   * The queue a controller's items came from, such as a mix started from Android Auto: its next
   * pages then follow those items, as they do for a queue started in the app. Called after
   * [releaseQueueToSession].
   */
  internal fun adoptSessionQueue(queue: Queue) {
    currentQueue = queue
  }

  /** The queue restored at startup, which may still hold songs after an episode. */
  private var restoredQueue: Queue? = null

  internal fun isCurrentQueuePodcast(): Boolean =
    (currentPlaybackContext ?: currentQueue.playbackContext)?.type ==
      PlaybackContext.TYPE_PODCAST_SHOW

  internal val isCurrentEpisode: Boolean
    get() {
      val metadata = player.currentMetadata ?: return false
      return PodcastProgress.get(metadata.id) != null ||
        PodcastProgress.isPodcastPlayback(
          metadata,
          maxOf(player.duration, metadata.duration * 1000L),
          launchedFromPodcast = isCurrentQueuePodcast(),
        )
    }

  private fun isNextItemEpisode(): Boolean {
    val index = player.nextMediaItemIndex
    if (index == C.INDEX_UNSET) return false
    val metadata = player.getMediaItemAt(index).metadata ?: return false
    return PodcastProgress.get(metadata.id) != null ||
      PodcastProgress.isPodcastPlayback(
        metadata,
        metadata.duration * 1000L,
        launchedFromPodcast = isCurrentQueuePodcast(),
      )
  }

  /** Music speed to go back to once an episode is over. */
  private var speedBeforeEpisode: PlaybackParameters? = null

  /**
   * Single speed owner for both podcasts and music:
   * - Podcasts: per-episode saved speed ([PodcastVideoSession.state.savedSpeedForEpisodeOrNull])
   *   when explicitly set, falling back to global [PodcastProgress.speed.value].
   * - Music: restores the user's pre-podcast [speedBeforeEpisode] without clobbering custom speed.
   */
  private fun applyEpisodeSpeed() {
    val metadata = player.currentMetadata
    if (isCurrentEpisode && metadata != null) {
      if (speedBeforeEpisode == null) speedBeforeEpisode = player.playbackParameters
      val pvState = echo.music.iad1tya.ui.player.podcast.PodcastVideoSession.state
      val targetSpeed =
        pvState.savedSpeedForEpisodeOrNull(metadata.id) ?: PodcastProgress.speed.value
      pvState.playbackSpeed = targetSpeed
      if (player.playbackParameters.speed != targetSpeed) {
        player.playbackParameters = PlaybackParameters(targetSpeed, 1f)
      }
    } else {
      speedBeforeEpisode?.let { player.playbackParameters = it }
      speedBeforeEpisode = null
    }
    if (::mediaSession.isInitialized) updateNotification()
  }

  private class EpisodeReport(
    val id: String,
    val cpn: String,
    val watchtimeUrl: String,
    var lastPositionMs: Long,
  ) {
    val startedAtMs = android.os.SystemClock.elapsedRealtime()
  }

  private var episodeReport: EpisodeReport? = null
  @Volatile private var episodeReportRetryAtMs = 0L
  /** The episode [episodeReportRetryAtMs] applies to: another one may have its links. */
  @Volatile private var episodeReportRetryId: String? = null
  private val reportingEpisode = java.util.concurrent.atomic.AtomicBoolean(false)
  /** A pause that arrived during a report, sent once that report is done. */
  @Volatile private var pendingPausedReport = false

  /**
   * Tells YouTube how far the playing episode got, so the account's progress follows what is
   * listened here. Only signed in, and not while listening history is paused.
   */
  private fun reportEpisodeProgress(paused: Boolean) {
    val metadata = player.currentMetadata ?: return
    if (!isCurrentEpisode) return
    val globalPaused = dataStore.get(PauseListenHistoryKey, false)
    if (globalPaused) return
    val positionMs = player.currentPosition
    val durationMs = player.duration
    if (durationMs <= 0) return

    // Primary path: YouTube Video Hub OAuth TrackingApi (zero extra /player fetch, final=1,
    // handles backward seeks cleanly, offline 24h queue, respects SyncYouTubeWatchHistoryKey).
    val videoHubSignedIn = echo.music.iad1tya.videohub.VideoHubRepository.isSignedIn
    if (videoHubSignedIn) {
      val syncYtHistory =
        dataStore.get(echo.music.iad1tya.constants.SyncYouTubeWatchHistoryKey, true)
      if (!syncYtHistory) return
      scope.launch(Dispatchers.IO + SilentHandler) {
        echo.music.iad1tya.videohub.VideoHubRepository.ensureValidAccessToken()
        echo.music.iad1tya.videohub.VideoHubRepository.reporter.reportIfAllowed(
          videoId = metadata.id,
          positionMs = positionMs,
          durationMs = durationMs,
          isSignedIn = true,
          syncYouTubeHistoryEnabled = true,
          globalPauseListenHistory = false,
          isForceEvent = paused,
        )
      }
      return
    }

    // Fallback path: legacy YouTube Music cookie reporting when Video Hub OAuth is signed out.
    if (YouTube.cookie.isNullOrEmpty()) return
    val known = episodeReport?.takeIf { it.id == metadata.id }
    if (
      known == null &&
        episodeReportRetryId == metadata.id &&
        android.os.SystemClock.elapsedRealtime() < episodeReportRetryAtMs
    ) {
      return
    }
    if (
      !paused && known != null && kotlin.math.abs(positionMs - known.lastPositionMs) < EPISODE_REPORT_INTERVAL_MS
    ) {
      return
    }
    if (!reportingEpisode.compareAndSet(false, true)) {
      if (paused) pendingPausedReport = true
      return
    }
    scope.launch(Dispatchers.IO + SilentHandler) {
      try {
        val report =
          known
            ?: run {
              val response = YTPlayerUtils.playerResponseForMetadata(metadata.id, null)
              val tracking = response.getOrNull()?.playbackTracking
              // The player answer can come without tracking links; the stream's saved one
              // shares its parameters with the watchtime link.
              val playbackUrl =
                tracking?.videostatsPlaybackUrl?.baseUrl
                  ?: database.format(metadata.id).first()?.playbackUrl
              val watchtimeUrl =
                tracking?.videostatsWatchtimeUrl?.baseUrl
                  ?: playbackUrl?.replace("/api/stats/playback", "/api/stats/watchtime")
              if (watchtimeUrl == null) {
                // YouTube often refuses this request for a while; do not ask at every tick.
                episodeReportRetryId = metadata.id
                episodeReportRetryAtMs =
                  android.os.SystemClock.elapsedRealtime() + EPISODE_REPORT_RETRY_MS
                return@launch
              }
              val cpn = YouTube.newPlaybackNonce()
              playbackUrl?.let { YouTube.registerPlayback(null, it, cpn) }
              EpisodeReport(
                  metadata.id,
                  cpn,
                  watchtimeUrl,
                  (positionMs - EPISODE_REPORT_INTERVAL_MS).coerceAtLeast(0),
                )
                .also { episodeReport = it }
            }
        YouTube.reportWatchtime(
            report.watchtimeUrl,
            report.cpn,
            // The stretch listened since the last report: an empty one counts for nothing.
            report.lastPositionMs.coerceAtMost(positionMs) / 1000.0,
            positionMs / 1000.0,
            durationMs / 1000.0,
            (android.os.SystemClock.elapsedRealtime() - report.startedAtMs) / 1000.0,
            paused,
          )
          // A refused report is sent again on the next tick.
          .onSuccess { status -> if (status in 200..299) report.lastPositionMs = positionMs }
      } finally {
        reportingEpisode.set(false)
        if (pendingPausedReport) {
          pendingPausedReport = false
          scope.launch { reportEpisodeProgress(paused = true) }
        }
      }
    }
  }

  private fun queueNextEpisodeIfLast() {
    if (!isCurrentEpisode) {
      echo.music.iad1tya.podcast.PodcastUpNextEngine.cancelForNonPodcast()
      echo.music.iad1tya.podcast.PodcastMediaPrefetcher.cancel()
      return
    }
    dropSongsAfterEpisode()
    if (
      player.repeatMode == REPEAT_MODE_OFF &&
        !currentQueue.hasNextPage() &&
        remainingInPlayOrder(1) == 0
    ) {
      queueNextEpisode()
    }
    populatePodcastUpNextIfEligible()
  }

  /**
   * Live YouTube Up-Next auto-queue + N+1 prefetch + persistent resume snapshot, strictly
   * guarded by [isCurrentEpisode] so music tracks and SmartShuffleOrder are 100% untouched.
   */
  private fun populatePodcastUpNextIfEligible() {
    val metadata = player.currentMetadata ?: return
    val isPodcast =
      PodcastProgress.isPodcastPlayback(
        metadata,
        maxOf(player.duration, metadata.duration * 1000L),
        launchedFromPodcast = isCurrentQueuePodcast(),
      )
    if (!isPodcast) {
      echo.music.iad1tya.podcast.PodcastUpNextEngine.cancelForNonPodcast()
      return
    }
    // Respect REPEAT_MODE_ONE and skip auto-append when looping a single episode.
    if (player.repeatMode == Player.REPEAT_MODE_ONE) {
      persistActivePodcastSnapshot(force = false)
      return
    }
    val existingIds =
      buildSet {
        for (i in 0 until player.mediaItemCount) {
          add(player.getMediaItemAt(i).mediaId)
        }
      }
    val finishedIds = PodcastProgress.entries.value.filterValues { it.finished }.keys
    val dismissedIds =
      echo.music.iad1tya.utils.PodcastShowStore.currentInstance()?.dismissedEpisodeIds?.value.orEmpty()
    val blockedTopics =
      echo.music.iad1tya.utils.PodcastShowStore.getBlockedTopicsFromPrefs(applicationContext)
    val startGeneration = queueGeneration
    val currentMediaItemCount = player.mediaItemCount
    val currentIdx = player.currentMediaItemIndex
    val isVideoModeNow =
      echo.music.iad1tya.ui.player.podcast.PodcastVideoSession.state.mode ==
        echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO
    val playedSnapshot = sessionPlayedMediaIds.toSet()
    val nextIdxSnapshot = player.nextMediaItemIndex
    val nextMetaSnapshot =
      if (nextIdxSnapshot != C.INDEX_UNSET && nextIdxSnapshot < player.mediaItemCount) {
        player.getMediaItemAt(nextIdxSnapshot).metadata
      } else null
    scope.launch(Dispatchers.IO) {
      val hiddenKeys =
        runCatching { database.podcastIntelligenceDao.observeHiddenChannelKeys().first().toHashSet() }
          .getOrDefault(emptySet())
      echo.music.iad1tya.podcast.PodcastUpNextEngine.maybePopulate(
        seedVideoId = metadata.id,
        isPodcast = true,
        mediaItemCount = currentMediaItemCount,
        currentIndex = currentIdx,
        existingQueuedIds = existingIds,
        finishedIds = finishedIds,
        hiddenChannelKeys = hiddenKeys,
        dismissedEpisodeIds = dismissedIds,
        blockedTopics = blockedTopics,
        sessionPlayedIds = playedSnapshot,
      ) { _, items ->
        scope.launch(Dispatchers.Main.immediate) {
          if (queueGeneration != startGeneration) return@launch
          val currentMeta = player.currentMetadata ?: return@launch
          if (
            !PodcastProgress.isPodcastPlayback(
              currentMeta,
              maxOf(player.duration, currentMeta.duration * 1000L),
              launchedFromPodcast = isCurrentQueuePodcast(),
            )
          ) return@launch
          val nowIds =
            buildSet {
              for (i in 0 until player.mediaItemCount) add(player.getMediaItemAt(i).mediaId)
            }
          val toAppend =
            items
              .filter { it.id !in nowIds }
              .map { song ->
                val base = song.toMediaMetadata().toMediaItem()
                val extras =
                  android.os.Bundle(base.mediaMetadata.extras ?: android.os.Bundle()).apply {
                    putBoolean(echo.music.iad1tya.podcast.PodcastUpNextEngine.EXTRA_PODCAST_UP_NEXT, true)
                  }
                base.buildUpon()
                  .setMediaMetadata(base.mediaMetadata.buildUpon().setExtras(extras).build())
                  .build()
              }
          if (toAppend.isNotEmpty()) {
            player.addMediaItems(toAppend)
            if (player.shuffleModeEnabled) {
              applyShuffleOrder(
                player.currentMediaItemIndex,
                player.mediaItemCount,
                dataStore.get(ShufflePlaylistFirstKey, false),
              )
            }
            saveQueueToDisk()
            persistActivePodcastSnapshot()
          }
        }
      }
    }
    // N+1 next-episode prefetcher (metadata always; 2MB audio head + 256KB video head on unmetered Wi-Fi only)
    if (nextMetaSnapshot != null && nextMetaSnapshot.id.isNotBlank()) {
      echo.music.iad1tya.podcast.PodcastMediaPrefetcher.prefetchNext(
        context = applicationContext,
        nextVideoId = nextMetaSnapshot.id,
        nextTitle = nextMetaSnapshot.title,
        nextShowName = nextMetaSnapshot.artists.firstOrNull()?.name,
        isVideoMode = isVideoModeNow,
        onAudioHeadWarmRequested = { videoId, headBytes ->
          runCatching {
            val streamRes =
              YTPlayerUtils.playerResponseForPlayback(
                videoId = videoId,
                audioQuality = AudioQuality.LOW,
                connectivityManager = connectivityManager,
              ).getOrNull()
            val streamUrl = streamRes?.streamUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
              ?: return@runCatching
            val cacheDs =
              androidx.media3.datasource.cache.CacheDataSource.Factory()
                .setCache(playerCache)
                .setUpstreamDataSourceFactory(
                  androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(
                    echo.music.iad1tya.podcast.VideoStreamCache.httpClient,
                  ),
                )
                .setFlags(androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                .createDataSource()
            val spec =
              androidx.media3.datasource.DataSpec.Builder()
                .setUri(android.net.Uri.parse(streamUrl))
                .setKey(videoId)
                .setPosition(0L)
                .setLength(headBytes)
                .build()
            try {
              cacheDs.open(spec)
              val buf = ByteArray(16 * 1024)
              var readTotal = 0L
              while (readTotal < headBytes) {
                val n = cacheDs.read(buf, 0, buf.size)
                if (n <= 0) break
                readTotal += n
              }
            } finally {
              runCatching { cacheDs.close() }
            }
          }
        },
      )
    }
    persistActivePodcastSnapshot()
  }

  private fun persistActivePodcastSnapshot(force: Boolean = false) {
    val metadata = player.currentMetadata ?: return
    if (
      !PodcastProgress.isPodcastPlayback(
        metadata,
        maxOf(player.duration, metadata.duration * 1000L),
        launchedFromPodcast = isCurrentQueuePodcast(),
      )
    ) {
      return
    }
    val pvState = echo.music.iad1tya.ui.player.podcast.PodcastVideoSession.state
    val posMs = player.currentPosition.coerceAtLeast(0L)
    val upNextIds =
      buildList {
        val curIdx = player.currentMediaItemIndex.coerceAtLeast(0)
        for (i in curIdx + 1 until minOf(player.mediaItemCount, curIdx + 1 + 20)) {
          val item = player.getMediaItemAt(i)
          val isTagged =
            item.mediaMetadata.extras?.getBoolean(
              echo.music.iad1tya.podcast.PodcastUpNextEngine.EXTRA_PODCAST_UP_NEXT,
              false,
            ) == true
          if (isTagged || isCurrentEpisode) add(item.mediaId)
        }
      }
    echo.music.iad1tya.podcast.PodcastSessionSnapshot.write(
      context = applicationContext,
      data =
        echo.music.iad1tya.podcast.PodcastSessionSnapshotData(
          videoId = metadata.id,
          title = metadata.title,
          showTitle = metadata.artists.firstOrNull()?.name.orEmpty(),
          showBrowseId = metadata.artists.firstOrNull()?.id.orEmpty(),
          thumbnailUrl = metadata.thumbnailUrl.orEmpty(),
          mediaMode = pvState.mode.name,
          positionMs = posMs,
          durationMs = maxOf(player.duration, metadata.duration * 1000L).coerceAtLeast(0L),
          playbackSpeed = player.playbackParameters.speed,
          activeChapterIndex =
            echo.music.iad1tya.ui.player.podcast.findActiveChapterIndex(
              pvState.chapters,
              posMs,
            ),
          transcriptCached = pvState.transcriptLines.isNotEmpty(),
          upNextRelatedIds = upNextIds,
        ),
      force = force,
      async = true,
    )
  }

  /**
   * What follows an episode is another episode. Songs after it came from a YouTube radio, which
   * mixes them in, or from a queue saved by an older build. A YouTube playlist the user started
   * keeps its order.
   */
  private fun dropSongsAfterEpisode() {
    // Only queues the app built itself: a radio, Android Auto's lists, or a queue saved by an
    // older build. A playlist or list the user chose keeps its songs.
    if (
      currentQueue !is YouTubeQueue && currentQueue !== EmptyQueue && currentQueue !== restoredQueue
    ) {
      return
    }
    val current = player.currentMediaItemIndex
    if (current == C.INDEX_UNSET) return
    for (index in player.mediaItemCount - 1 downTo current + 1) {
      val metadata = player.getMediaItemAt(index).metadata ?: continue
      if (
        PodcastProgress.get(metadata.id) == null &&
          !PodcastProgress.isPodcastPlayback(
            metadata,
            metadata.duration * 1000L,
            launchedFromPodcast = isCurrentQueuePodcast(),
          )
      ) {
        player.removeMediaItem(index)
      }
    }
  }

  /**
   * When an episode is the last in the queue, the next one of its show follows, not related music.
   * A show lists its newest episode first, so the next one comes just before it.
   */
  private fun queueNextEpisode() {
    val metadata = player.currentMetadata ?: return
    val showId =
      metadata.artists.firstNotNullOfOrNull { artist ->
        artist.id?.takeIf(PodcastPage::isShowBrowseId)?.let(PodcastPage::showId)
      } ?: return
    if (extendingQueue || pauseAtEndOwner != null) return
    extendingQueue = true
    val startGeneration = queueGeneration
    scope.launch(SilentHandler) {
      try {
        val next =
          withContext(Dispatchers.IO) {
            var page = YouTube.podcast(showId).getOrNull() ?: return@withContext null
            var episodes = page.songs
            var continuation = page.songsContinuation
            var pages = 1
            while (
              episodes.none { it.id == metadata.id } &&
                continuation != null &&
                pages < NEXT_EPISODE_MAX_PAGES
            ) {
              val more = YouTube.playlistContinuation(continuation).getOrNull() ?: break
              episodes = episodes + more.songs
              continuation = more.continuation
              pages++
            }
            val index = episodes.indexOfFirst { it.id == metadata.id }
            // Later pages do not name their show, which the episode needs to stay tracked.
            if (index > 0) {
              episodes[index - 1].let { episode ->
                if (episode.artists.isNotEmpty()) episode
                else
                  episode.copy(
                    artists =
                      listOf(
                        com.music.innertube.models.Artist(
                          name = page.playlist.title,
                          id = PodcastPage.showBrowseId(showId),
                        ),
                      ),
                  )
              }
            } else {
              null
            }
          } ?: return@launch
        if (queueGeneration != startGeneration || player.playbackState == STATE_IDLE) return@launch
        // Another episode was chosen during the lookup: this successor is not for it.
        if (player.currentMetadata?.id != metadata.id) return@launch
        // Right after the episode, whatever else reached the queue during the lookup.
        val queued = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }
        if (next.id !in queued) {
          player.addMediaItem(player.currentMediaItemIndex + 1, next.toMediaItem())
        }
        // A random slot could fall before the current episode, and playback would end there.
        if (player.shuffleModeEnabled) {
          applyShuffleOrder(
            player.currentMediaItemIndex,
            player.mediaItemCount,
            dataStore.get(ShufflePlaylistFirstKey, false),
          )
        }
      } finally {
        extendingQueue = false
      }
    }
  }

  /** Remembers the current podcast episode's position (see [PodcastProgress]). */
  private fun savePodcastPosition() {
    val metadata = player.currentMetadata ?: return
    val fromPodcastQueue = isCurrentQueuePodcast()
    if (
      PodcastProgress.get(metadata.id) == null &&
        !PodcastProgress.isPodcastPlayback(
          metadata,
          player.duration,
          launchedFromPodcast = fromPodcastQueue,
        )
    ) {
      return
    }
    PodcastProgress.update(
      metadata = metadata,
      positionMs = player.currentPosition,
      durationMs = player.duration,
      fallbackShowBrowseId =
        if (fromPodcastQueue) {
          (currentPlaybackContext ?: currentQueue.playbackContext)?.id
        } else null,
    )
  }

  /**
   * Continues an episode where it was left. Strictly guarded so normal songs (even if previously
   * saved by an older build or with unknown duration) NEVER jump to the end and auto-skip.
   */
  private fun resumePodcastPosition(mediaItem: MediaItem?, previous: MediaItem?, reason: Int) {
    // An episode that played to its end is done.
    if (previous != null && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
      PodcastProgress.markFinished(previous.mediaId)
    }
    val item = mediaItem ?: return
    val progress = PodcastProgress.get(item.mediaId) ?: return
    val meta = item.metadata
    val effectiveDurationMs =
      maxOf(
        player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L,
        (meta?.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L),
        progress.durationMs.coerceAtLeast(0L),
      )
    // Never resume a regular music song — purge stale mislabelled entries cleanly.
    if (
      meta != null &&
        !PodcastProgress.isPodcastPlayback(
          meta,
          effectiveDurationMs,
          savedProgress = null,
          launchedFromPodcast = isCurrentQueuePodcast(),
        )
    ) {
      PodcastProgress.clear(item.mediaId)
      return
    }
    // Never seek into the final 20s (or past known end) — start cleanly from 0:00 instead.
    if (
      effectiveDurationMs > 0L &&
        (progress.positionMs >= effectiveDurationMs - 20_000L ||
          PodcastProgress.isNearEnd(progress.positionMs, effectiveDurationMs))
    ) {
      PodcastProgress.markFinished(progress.id)
      return
    }
    PodcastProgress.restore(progress.id)
    if (progress.isInProgress && player.currentPosition < RESUME_START_WINDOW_MS) {
      player.seekTo(progress.positionMs)
    }
  }

  private fun createExoPlayer(): ExoPlayer {
    val eqProcessor = CustomEqualizerAudioProcessor()
    dspController.addAudioProcessor(eqProcessor)

    val duckProcessor = AutomixDuckAudioProcessor()

    val silenceProcessor = SilenceDetectorAudioProcessor { handleLongSilenceDetected() }

    val stereoWidener = StereoWidenerAudioProcessor()
    val spatialReverb = SpatialReverbAudioProcessor()

    // Apply persisted DSP & playback parameters asynchronously off-main so cold start never blocks Main thread.
    dspController.addSpatialReverb(spatialReverb)

    val perf = echo.music.iad1tya.utils.DevicePerformanceGovernor.state.value
    val isLowTier = perf.tier == echo.music.iad1tya.utils.DevicePerformanceGovernor.PerformanceTier.LOW
    val minBufMs = if (isLowTier) 20_000 else 30_000
    val maxBufMs = if (isLowTier) 45_000 else 90_000
    val backBufMs = if (isLowTier) 0 else 15_000
    val targetBufBytes = if (isLowTier) 16 * 1024 * 1024 else 32 * 1024 * 1024
    val player =
      ExoPlayer.Builder(this)
        .setMediaSourceFactory(createMediaSourceFactory())
        .setBandwidthMeter(bandwidthMeter)
        .setRenderersFactory(
          createRenderersFactory(eqProcessor, silenceProcessor, duckProcessor, stereoWidener, spatialReverb),
        )
        .setLoadControl(
          DefaultLoadControl.Builder()
            .setBufferDurationsMs(
              minBufMs, // 30s (20s LOW RAM)
              maxBufMs, // 90s (45s LOW RAM) — capped by targetBufBytes for hi-res FLAC safety
              800,      // bufferForPlaybackMs: < 1s fast start
              1_800,    // bufferForPlaybackAfterRebufferMs: smooth resume without micro-rebuffer thrashing
            )
            .setTargetBufferBytes(targetBufBytes)
            .setBackBuffer(backBufMs, false)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build(),
        )
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build(),
          false,
        )
        .setSeekBackIncrementMs(5000)
        .setSeekForwardIncrementMs(5000)
        .setDeviceVolumeControlEnabled(true)
        .build()

    playerSilenceProcessors[player] = silenceProcessor
    playerDuckProcessors[player] = duckProcessor
    lastBuiltMixSink?.let { playerMixSinks[player] = it }
    lastBuiltMixSink = null
    playerStereoWideners[player] = stereoWidener
    playerEqProcessors[player] = eqProcessor

    player.apply {
      addAnalyticsListener(PlaybackStatsListener(false, this@MusicService))
      addAnalyticsListener(diagAnalytics)
      // A lossless stream starting or ending changes what the car shows after the artist.
      addAnalyticsListener(
        object : AnalyticsListener {
          override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: androidx.media3.common.Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?,
          ) = refreshCarTags()
        },
      )
    }

    scope.launch(Dispatchers.IO) {
      val prefs = echo.music.iad1tya.utils.runSuspendCatching { dataStore.data.first() }.getOrNull() ?: return@launch
      val skipSilence = prefs[SkipSilenceKey] ?: false
      val instantSkip = prefs[SkipSilenceInstantKey] ?: false
      val offload = prefs[AudioOffload] ?: false
      val crossfade = prefs[CrossfadeEnabledKey] ?: false
      val spatialAudio = prefs[SpatialAudioKey] ?: false
      val reverbPresetName = prefs[DspReverbPresetKey] ?: ReverbPreset.OFF.name
      val roomSize = prefs[DspReverbRoomSizeKey]
      val wet = prefs[DspReverbWetKey]
      val spatial8d = prefs[DspSpatial8dEnabledKey] ?: false
      val speed8d = prefs[DspSpatial8dSpeedKey] ?: 0.14f
      val depth8d = prefs[DspSpatial8dDepthKey] ?: 0.75f
      val preset = runCatching { ReverbPreset.valueOf(reverbPresetName) }.getOrDefault(ReverbPreset.OFF)
      silenceProcessor.instantModeEnabled = skipSilence && instantSkip
      stereoWidener.width = if (spatialAudio) SPATIAL_AUDIO_WIDTH else 1f
      dspController.setReverb(preset, roomSize ?: preset.defaultRoomSize, wet ?: preset.defaultWet)
      dspController.setSpatial8d(spatial8d, speed8d, depth8d)
      withContext(Dispatchers.Main) {
        if (!isServiceDestroyed) {
          player.setOffloadEnabled(if (crossfade) false else offload)
          player.skipSilenceEnabled = skipSilence
        }
      }
    }
    return player
  }

  private fun setupAudioFocusRequest() {
    audioFocusRequest =
      AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
          android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
            .build(),
        )
        .setOnAudioFocusChangeListener { focusChange -> handleAudioFocusChange(focusChange) }
        .setAcceptsDelayedFocusGain(true)
        .build()
  }

  private fun isCurrentMediaPodcastEpisode(): Boolean {
    val meta = currentMediaMetadata.value ?: return false
    val durMs =
      if (::player.isInitialized && player.duration > 0L && player.duration != C.TIME_UNSET) {
        player.duration
      } else {
        meta.duration.takeIf { it > 0 }?.times(1000L) ?: 0L
      }
    return PodcastProgress.isPodcastPlayback(
      meta,
      durMs,
      launchedFromPodcast = isCurrentQueuePodcast(),
    )
  }

  private fun isPhoneCallActive(): Boolean = AudioFocusPolicy.isCallAudioMode(audioManager.mode)

  private fun targetPlaybackVolume(): Float =
    if (isMuted.value) 0f else playerVolume.value

  private fun animatePlayerVolumeTo(
    target: Float,
    durationMs: Long,
    onEnd: (() -> Unit)? = null,
  ) {
    if (!::player.isInitialized) {
      onEnd?.invoke()
      return
    }
    volumeRampJob?.cancel()
    val startVol = player.volume
    val safeTarget = target.coerceIn(0f, 1f)
    if (durationMs <= 0L || kotlin.math.abs(startVol - safeTarget) < 0.01f) {
      player.volume = safeTarget
      onEnd?.invoke()
      return
    }
    val stepMs = 16L
    val steps = (durationMs / stepMs).toInt().coerceAtLeast(1)
    volumeRampJob =
      scope.launch {
        for (i in 1..steps) {
          val frac = i.toFloat() / steps.toFloat()
          player.volume = (startVol + (safeTarget - startVol) * frac).coerceIn(0f, 1f)
          delay(stepMs)
        }
        player.volume = safeTarget
        onEnd?.invoke()
      }
  }

  /** Cancels any active volume fade ramp and immediately restores expected volume. */
  fun cancelVolumeRampAndRestore() {
    volumeRampJob?.cancel()
    volumeRampJob = null
    if (::player.isInitialized && !isAudioDucked) {
      player.volume = targetPlaybackVolume()
    }
  }

  fun playWithFade(
    durationMs: Long = AudioFocusPolicy.FADE_IN_RESUME_MS,
    fromUser: Boolean = false,
  ) {
    if (!::player.isInitialized) return
    if (castConnectionHandler?.isCasting?.value == true) return
    if (!fromUser && isPhoneCallActive()) return
    if (fromUser && isPhoneCallActive()) {
      Timber.tag(TAG).w("User requested resume while audioMode=${audioManager.mode}; proceeding instead of silently ignoring")
    }
    val target = targetPlaybackVolume()
    if (!player.isPlaying) {
      player.volume = 0f
      player.play()
    }
    animatePlayerVolumeTo(target, durationMs)
  }

  fun pauseWithFade(
    durationMs: Long = AudioFocusPolicy.FADE_OUT_PAUSE_MS,
    onPaused: (() -> Unit)? = null,
  ) {
    if (!::player.isInitialized) {
      onPaused?.invoke()
      return
    }
    if (!player.playWhenReady) {
      player.volume = targetPlaybackVolume()
      onPaused?.invoke()
      return
    }
    animatePlayerVolumeTo(0f, durationMs) {
      player.pause()
      player.volume = targetPlaybackVolume()
      onPaused?.invoke()
    }
  }

  /** Pauses background music cleanly for an audible in-app preview (Ringtone trimmer, unmuted video). */
  fun pauseForInAppPreview() {
    inAppPreviewDepth++
    if (!::player.isInitialized) return
    if (inAppPreviewDepth == 1) {
      wasPlayingBeforeInAppPreview = player.playWhenReady && !isPhoneCallActive()
      if (wasPlayingBeforeInAppPreview) {
        pauseWithFade(AudioFocusPolicy.FADE_OUT_PAUSE_MS)
      }
    }
  }

  /** Resumes background music smoothly when all audible in-app previews stop/mute/close. */
  fun resumeAfterInAppPreview() {
    if (inAppPreviewDepth > 0) inAppPreviewDepth--
    if (inAppPreviewDepth > 0) return
    if (!wasPlayingBeforeInAppPreview) return
    wasPlayingBeforeInAppPreview = false
    if (
      ::player.isInitialized &&
        !player.playWhenReady &&
        !isPhoneCallActive() &&
        castConnectionHandler?.isCasting?.value != true &&
        requestAudioFocus()
    ) {
      playWithFade(AudioFocusPolicy.FADE_IN_RESUME_MS)
    }
  }

  private fun handleAudioFocusChange(focusChange: Int) {
    diagLog("focus", "audio focus change $focusChange")
    val decision =
      AudioFocusPolicy.evaluate(
        focusChange = focusChange,
        playWhenReady = ::player.isInitialized && player.playWhenReady,
        wasPausedByFocus = wasPlayingBeforeAudioFocusLoss,
        isDucked = isAudioDucked,
        isPodcastEpisode = isCurrentMediaPodcastEpisode(),
        isCallActive = isPhoneCallActive(),
        isCasting = castConnectionHandler?.isCasting?.value == true,
      )
    hasAudioFocus = decision.nextHasFocus
    isAudioDucked = decision.nextIsDucked
    wasPlayingBeforeAudioFocusLoss = decision.nextWasPausedByFocus

    when (decision.action) {
      AudioFocusPolicy.Action.FADE_PLAY -> {
        pendingDelayedAudioFocus = false
        if (!reentrantFocusGain) {
          reentrantFocusGain = true
          scope.launch {
            delay(220)
            if (
              hasAudioFocus &&
                !player.playWhenReady &&
                !isPhoneCallActive() &&
                castConnectionHandler?.isCasting?.value != true
            ) {
              playWithFade(AudioFocusPolicy.FADE_IN_RESUME_MS)
            }
            reentrantFocusGain = false
          }
        }
      }
      AudioFocusPolicy.Action.RESTORE_VOLUME -> {
        animatePlayerVolumeTo(targetPlaybackVolume(), AudioFocusPolicy.FADE_DUCK_UP_MS)
      }
      AudioFocusPolicy.Action.DUCK -> {
        val duckVol = targetPlaybackVolume() * AudioFocusPolicy.DUCK_VOLUME_MULTIPLIER
        animatePlayerVolumeTo(duckVol, AudioFocusPolicy.FADE_DUCK_DOWN_MS)
      }
      AudioFocusPolicy.Action.FADE_PAUSE_KEEP_RESUME -> {
        pauseWithFade(AudioFocusPolicy.FADE_OUT_PAUSE_MS)
      }
      AudioFocusPolicy.Action.FADE_PAUSE_CLEAR_RESUME -> {
        wasPlayingBeforeVolumeMute = false
        pauseWithFade(AudioFocusPolicy.FADE_OUT_PAUSE_MS) {
          if (decision.abandonFocus) abandonAudioFocus()
        }
      }
      AudioFocusPolicy.Action.CLEAR_RESUME_ONLY -> {
        wasPlayingBeforeVolumeMute = false
        if (decision.abandonFocus) abandonAudioFocus()
      }
      AudioFocusPolicy.Action.NONE -> {
        if (decision.abandonFocus) abandonAudioFocus()
      }
    }
    lastAudioFocusState = focusChange
  }

  private fun requestAudioFocus(): Boolean {
    if (hasAudioFocus) {
      if (isAudioDucked) {
        isAudioDucked = false
        if (::player.isInitialized) {
          animatePlayerVolumeTo(targetPlaybackVolume(), AudioFocusPolicy.FADE_DUCK_UP_MS)
        }
      }
      return true
    }

    audioFocusRequest?.let { request ->
      val result = audioManager.requestAudioFocus(request)
      lastAudioFocusRequestResult = result
      when (result) {
        AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> {
          pendingDelayedAudioFocus = false
          hasAudioFocus = true
          if (isAudioDucked) {
            isAudioDucked = false
            if (::player.isInitialized) {
              animatePlayerVolumeTo(targetPlaybackVolume(), AudioFocusPolicy.FADE_DUCK_UP_MS)
            }
          }
        }
        AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> {
          pendingDelayedAudioFocus = true
          wasPlayingBeforeAudioFocusLoss = true
          hasAudioFocus = false
        }
        else -> {
          pendingDelayedAudioFocus = false
          hasAudioFocus = false
        }
      }
      return hasAudioFocus
    }
    return false
  }

  private fun abandonAudioFocus() {
    volumeRampJob?.cancel()
    audioFocusRequest?.let { request ->
      runCatching { audioManager.abandonAudioFocusRequest(request) }
    }
    hasAudioFocus = false
    isAudioDucked = false
  }

  /**
   * Acquires a high-performance Wi-Fi lock when playback starts.
   *
   * WIFI_MODE_FULL_HIGH_PERF tells the system to keep the Wi-Fi chip fully active with minimal
   * latency — disabling power-saving sleep cycles. This is called every time [player.isPlaying]
   * becomes true.
   */
  private fun acquireWifiLock() {
    if (wifiLock == null) {
      val wifiManager =
        applicationContext.getSystemService(android.net.wifi.WifiManager::class.java)
      val mode =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          android.net.wifi.WifiManager.WIFI_MODE_FULL_LOW_LATENCY
        } else {
          @Suppress("DEPRECATION")
          android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF
        }
      wifiLock =
        runCatching { wifiManager?.createWifiLock(mode, "echo_music:wifi_lock") }.getOrNull()
    }
    if (wifiLock?.isHeld == false) {
      runCatching {
        wifiLock?.acquire()
        Timber.tag(TAG).d("Wi-Fi lock acquired")
      }
    }
  }

  /**
   * Releases the Wi-Fi lock when playback is paused, stopped, or the service is destroyed.
   *
   * Releasing the lock allows the device to return to normal Wi-Fi power-saving behaviour,
   * preserving battery when music is not playing.
   */
  private fun releaseWifiLock() {
    if (wifiLock?.isHeld == true) {
      runCatching {
        wifiLock?.release()
        Timber.tag(TAG).d("Wi-Fi lock released")
      }
    }
  }

  fun clearPersistedQueueFiles(): Boolean {
    val queueDeleted = runCatching {
      val file = filesDir.resolve(PERSISTENT_QUEUE_FILE)
      if (!file.exists()) true else file.delete()
    }
      .getOrDefault(false)

    runCatching {
      val file = filesDir.resolve(PERSISTENT_AUTOMIX_FILE)
      if (file.exists()) file.delete()
    }

    runCatching {
      val file = filesDir.resolve(PERSISTENT_PLAYER_STATE_FILE)
      if (file.exists()) file.delete()
    }

    if (!queueDeleted) {
      runCatching { filesDir.resolve(PERSISTENT_QUEUE_FILE).writeBytes(byteArrayOf()) }
    }

    return queueDeleted
  }

  fun hasAudioFocusForPlayback(): Boolean {
    return hasAudioFocus
  }

  private fun waitOnNetworkError() {
    if (waitingForNetworkConnection.value) return

    // While driving, coverage gaps are expected: keep waiting for the network
    // (the delay is capped below) instead of giving up after a few attempts.
    if (retryCount >= MAX_RETRY_COUNT && !isCarConnected()) {
      Timber.tag(TAG).w("Max retry count ($MAX_RETRY_COUNT) reached, stopping playback")
      stopOnError()
      retryCount = 0
      return
    }

    waitingForNetworkConnection.value = true

    retryJob?.cancel()
    retryJob = scope.launch {
      val delayMs = minOf(3000L * (1 shl retryCount.coerceAtMost(4)), 30000L)
      Timber.tag(TAG)
        .d("Waiting ${delayMs}ms before retry attempt ${retryCount + 1}/$MAX_RETRY_COUNT")
      delay(delayMs)

      if (waitingForNetworkConnection.value) {
        val onlineNow = isNetworkConnected.value || connectivityObserver.isCurrentlyConnected()
        if (onlineNow) {
          isNetworkConnected.value = true
          retryCount++
          triggerRetry()
        } else {
          // Don't leave the player silently stuck: bump retry count and either re-wait or stop cleanly.
          waitingForNetworkConnection.value = false
          retryCount++
          if (retryCount >= MAX_RETRY_COUNT && !isCarConnected()) {
            Timber.tag(TAG).w("Network stayed unavailable after $MAX_RETRY_COUNT retries, stopping playback")
            stopOnError()
            retryCount = 0
          } else {
            waitOnNetworkError()
          }
        }
      }
    }
  }

  private fun triggerRetry() {
    waitingForNetworkConnection.value = false
    retryJob?.cancel()

    if (player.currentMediaItem != null) {

      if (retryCount >= 2) {
        Timber.tag(TAG).d("Retry count >= 2, invalidating stale URL cache before retry")
        player.currentMediaItem?.mediaId?.let(::invalidateSongUrls)
        val currentPosition = player.currentPosition
        player.seekTo(player.currentMediaItemIndex, currentPosition)
      }
      player.prepare()
      if (player.playWhenReady) {
        player.play()
      }
    }
  }

  private fun skipOnError() {
    consecutivePlaybackErr += 1
    val nextWindowIndex = player.nextMediaItemIndex
    val shouldContinuePlaying = player.playWhenReady

    if (consecutivePlaybackErr <= MAX_CONSECUTIVE_ERR && nextWindowIndex != C.INDEX_UNSET) {
      player.seekTo(nextWindowIndex, C.TIME_UNSET)
      player.prepare()
      if (shouldContinuePlaying) {
        player.play()
      }
      return
    }

    player.pause()
    consecutivePlaybackErr = 0
  }

  private fun stopOnError() {
    // In the car a stopped player leaves Auto on "source error" with no way to
    // continue but browsing for another song; move on to the next track instead.
    if (isCarConnected()) {
      skipOnError()
      return
    }
    player.pause()
  }

  /**
   * What the car shows after the artist, as a car player does (Spotify's "Lossless"): whether the
   * song plays lossless and whether the Mix is on. Only while a car is connected: the phone's
   * notification and lock screen show the song as it is.
   */
  private fun carTags(): String? {
    if (!isCarConnected()) return null
    val mime = player.audioFormat?.sampleMimeType
    val lossless = mime == androidx.media3.common.MimeTypes.AUDIO_FLAC || mime == androidx.media3.common.MimeTypes.AUDIO_ALAC
    return listOfNotNull(
      getString(R.string.car_tag_lossless).takeIf { lossless },
      getString(R.string.mix_source).takeIf { mixOn.value },
    ).joinToString(" · ").ifEmpty { null }
  }

  /** Sends the session's song again, its car tags changed (see [carTags]). */
  private fun refreshCarTags() {
    if (::mediaSession.isInitialized) (mediaSession.player as? SessionArtworkPlayer)?.refreshMetadata()
  }

  /** Whether Android Auto / Automotive OS is currently connected to the session. */
  private fun isCarConnected(): Boolean =
    ::mediaSession.isInitialized &&
      mediaSession.connectedControllers.any { it.packageName in AUTOMOTIVE_PACKAGES }

  /** Browse actions Android Auto shows next to each song (see [MediaLibrarySessionCallback]). */
  private fun automotiveItemActions(): List<CommandButton> =
    listOf(
      CommandButton.Builder(CommandButton.ICON_HEART_UNFILLED)
        .setDisplayName(getString(R.string.action_like))
        .setIconUri(resourceUri(R.drawable.favorite_border))
        .setSessionCommand(MediaSessionConstants.CommandItemLike)
        .build(),
      CommandButton.Builder(CommandButton.ICON_PLAYLIST_ADD)
        .setDisplayName(getString(R.string.play_next))
        .setIconUri(resourceUri(R.drawable.playlist_play))
        .setSessionCommand(MediaSessionConstants.CommandItemPlayNext)
        .build(),
      CommandButton.Builder(CommandButton.ICON_UNDEFINED)
        .setDisplayName(getString(R.string.remove_from_continue_listening))
        .setIconUri(resourceUri(R.drawable.close))
        .setSessionCommand(MediaSessionConstants.CommandItemDismiss)
        .build(),
      CommandButton.Builder(CommandButton.ICON_UNDEFINED)
        .setDisplayName(getString(R.string.follow))
        .setIconUri(resourceUri(R.drawable.favorite_border))
        .setSessionCommand(MediaSessionConstants.CommandItemFollow)
        .build(),
      CommandButton.Builder(CommandButton.ICON_UNDEFINED)
        .setDisplayName(getString(R.string.unfollow))
        .setIconUri(resourceUri(R.drawable.favorite))
        .setSessionCommand(MediaSessionConstants.CommandItemUnfollow)
        .build(),
    )

  private fun resourceUri(@androidx.annotation.DrawableRes id: Int): android.net.Uri =
    android.net.Uri.Builder()
      .scheme(android.content.ContentResolver.SCHEME_ANDROID_RESOURCE)
      .authority(resources.getResourcePackageName(id))
      .appendPath(resources.getResourceTypeName(id))
      .appendPath(resources.getResourceEntryName(id))
      .build()

  /**
   * Minimal Cadence Music notification controls:
   * - Phone shade & lockscreen: Like · Previous · Play/Pause · Next · Stop (spacious, zero clutter).
   * - Verified Android Auto head units: keep Like, Radio, and Mix per-controller.
   */
  private fun updateNotification() {
    if (notificationDismissedByUser || isSessionReleased || !::mediaSession.isInitialized) {
      return
    }
    if (isCurrentEpisode) {
      mediaSession.setCustomLayout(episodePlayerButtons())
      return
    }
    val hasSong = currentSong.value != null
    val isLiked = currentSong.value?.song?.liked == true
    val likeButton =
      CommandButton.Builder()
        .setDisplayName(getString(if (isLiked) R.string.action_remove_like else R.string.action_like))
        .setIconResId(if (isLiked) R.drawable.ic_player_check_circle else R.drawable.ic_player_add_circle)
        .setSessionCommand(CommandToggleLike)
        .setEnabled(hasSong)
        .build()
    val skipRemoveButton =
      CommandButton.Builder()
        .setDisplayName("Remove & skip")
        .setIconResId(R.drawable.close)
        .setSessionCommand(CommandSkipAndRemove)
        .setEnabled(hasSong && player.mediaItemCount > 0)
        .build()

    // Exact Spotify OnePlus/Android 15 Media Player card layout:
    // - Unsaved: ⊕ (Add to Liked) · Prev · Play/Pause · Next · ✕ (Remove & skip)
    // - Saved:   ✓ (Saved circle) · Prev · Play/Pause · Next
    val phoneButtons = if (isLiked) listOf(likeButton) else listOf(likeButton, skipRemoveButton)
    mediaSession.setCustomLayout(phoneButtons)

    // Verified Android Auto controllers keep Radio & Mix in their car dashboard overflow.
    val carControllers =
      runCatching {
        mediaSession.connectedControllers.filter {
          mediaSession.isAutomotiveController(it) || mediaSession.isAutoCompanionController(it)
        }
      }.getOrDefault(emptyList())
    if (carControllers.isNotEmpty()) {
      val autoButtons =
        listOf(
          likeButton,
          CommandButton.Builder()
            .setDisplayName(getString(R.string.start_radio))
            .setIconResId(R.drawable.radio)
            .setSessionCommand(CommandToggleStartRadio)
            .setEnabled(hasSong)
            .build(),
          CommandButton.Builder()
            .setDisplayName(
              getString(if (mixOn.value) R.string.car_mix_turn_off else R.string.car_mix_turn_on),
            )
            .setIconResId(if (mixOn.value) R.drawable.ic_mix_beta else R.drawable.ic_mix_off)
            .setSessionCommand(CommandToggleMix)
            .setEnabled(hasSong)
            .build(),
        )
      carControllers.forEach { controller ->
        runCatching { mediaSession.setCustomLayout(controller, autoButtons) }
      }
    }
  }

  /**
   * Skip buttons and speed while an episode plays; next and previous episode remain on the regular
   * transport controls.
   */
  private fun episodePlayerButtons(): List<CommandButton> =
    listOf(
      CommandButton.Builder()
        .setDisplayName(getString(R.string.episode_skip_back))
        .setIconResId(R.drawable.replay)
        .setSessionCommand(MediaSessionConstants.CommandEpisodeSkipBack)
        .build(),
      CommandButton.Builder()
        .setDisplayName(getString(R.string.episode_skip_forward))
        .setIconResId(R.drawable.fast_forward)
        .setSessionCommand(MediaSessionConstants.CommandEpisodeSkipForward)
        .build(),
      CommandButton.Builder()
        .setDisplayName(PodcastProgress.speedLabel(PodcastProgress.speed.value))
        // Android Auto shows only the icon, so the icon carries the speed itself.
        .setIconResId(speedIcon(PodcastProgress.speed.value))
        .setSessionCommand(MediaSessionConstants.CommandEpisodeSpeed)
        .build(),
    )

  private fun speedIcon(speed: Float): Int =
    when (speed) {
      0.75f -> R.drawable.speed_0_75x
      1f -> R.drawable.speed_1x
      1.25f -> R.drawable.speed_1_25x
      1.5f -> R.drawable.speed_1_5x
      1.75f -> R.drawable.speed_1_75x
      2f -> R.drawable.speed_2x
      else -> R.drawable.speed
    }

  private suspend fun recoverSong(
    mediaId: String,
    playbackData: YTPlayerUtils.PlaybackData? = null,
    isOfflinePlayback: Boolean = false,
  ) {
    if (
      mediaId.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX) ||
        mediaId.startsWith(echo.music.iad1tya.data.sources.radio.HEARTHIS_MEDIA_PREFIX)
    ) {
      return
    }
    val song = database.song(mediaId).first()
    val mediaMetadata =
      withContext(Dispatchers.Main) { player.findNextMediaItemById(mediaId)?.metadata } ?: return
    val duration =
      song?.song?.duration?.takeIf { it != -1 }
        ?: mediaMetadata.duration.takeIf { it != -1 }
        ?: if (isOfflinePlayback) -1
        else
          (playbackData?.videoDetails
              ?: YTPlayerUtils.playerResponseForMetadata(mediaId, null).getOrNull()?.videoDetails)
            ?.lengthSeconds
            ?.toInt() ?: -1
    database.query {
      if (song == null) insert(mediaMetadata.copy(duration = duration))
      else {
        var updatedSong = song.song
        // Self-heal legacy "Unknown" / missing duration / missing artwork rows automatically!
        if (
          (updatedSong.title.isBlank() || updatedSong.title.equals("Unknown", ignoreCase = true)) &&
            mediaMetadata.title.isNotBlank() &&
            !mediaMetadata.title.equals("Unknown", ignoreCase = true)
        ) {
          updatedSong = updatedSong.copy(title = mediaMetadata.title)
        }
        if (updatedSong.duration <= 0 && duration > 0) {
          updatedSong = updatedSong.copy(duration = duration)
        }
        if (updatedSong.thumbnailUrl.isNullOrBlank() && !mediaMetadata.thumbnailUrl.isNullOrBlank()) {
          updatedSong = updatedSong.copy(thumbnailUrl = mediaMetadata.thumbnailUrl)
        }
        if (updatedSong.albumName.isNullOrBlank() && !mediaMetadata.album?.title.isNullOrBlank()) {
          updatedSong = updatedSong.copy(albumName = mediaMetadata.album?.title)
        }
        if (updatedSong.isVideo != mediaMetadata.isVideoSong) {
          updatedSong = updatedSong.copy(isVideo = mediaMetadata.isVideoSong)
        }
        if (updatedSong != song.song) {
          update(updatedSong)
        }
      }
    }
    if (!isOfflinePlayback && !database.hasRelatedSongs(mediaId)) {
      val relatedEndpoint =
        YouTube.next(WatchEndpoint(videoId = mediaId)).getOrNull()?.relatedEndpoint ?: return
      val relatedPage = YouTube.related(relatedEndpoint).getOrNull() ?: return
      database.query {
        relatedPage.songs
          .map(SongItem::toMediaMetadata)
          .onEach(::insert)
          .map { RelatedSongMap(songId = mediaId, relatedSongId = it.id) }
          .forEach(::insert)
      }
    }
  }

  fun playQueue(
    queue: Queue,
    playWhenReady: Boolean = true,
    restoredShuffledIndices: List<Int>? = null,
    startShuffled: Boolean = false,
  ): Job {
    if (isServiceDestroyed) {
      return kotlinx.coroutines.Job().apply { cancel() }
    }
    if (!scope.isActive) scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    if (!playerInitialized.value) {
      Timber.tag(TAG).w("playQueue called before player initialization, queuing request")
      return scope.launch {
        playerInitialized.first { it }
        playQueue(queue, playWhenReady, restoredShuffledIndices, startShuffled).join()
      }
    }

    queueGeneration++
    loadMoreJob?.cancel()
    loadMoreJob = null
    currentQueue = queue
    queueTitle = null
    // Songs picked to follow the previous queue: kept, one of them landed right after a song
    // just searched for, before its own radio.
    automixItems.value = emptyList()
    val persistShuffleAcrossQueues = dataStore.get(PersistentShuffleAcrossQueuesKey, false)
    val previousShuffleEnabled = player.shuffleModeEnabled
    smartShuffleGeneration.incrementAndGet()
    smartShuffleFetchJob?.cancel()
    smartShuffleFetchJob = null
    smartShuffleLoadingFlow.value = false
    recommendedQueueUids.clear()
    sessionSkipPenalties.clear()
    publishRecommendedQueueState()
    if (startShuffled) {
      explicitNormalShuffleSelected = false
      pendingStartShuffled = true
    } else {
      pendingStartShuffled = false
      if (!persistShuffleAcrossQueues) {
        isInternalShuffleReset = true
        try {
          smartShuffleEnabledFlow.value = false
          player.shuffleModeEnabled = false
        } finally {
          isInternalShuffleReset = false
        }
      }
    }

    if (restoredShuffledIndices == null) {
      sessionPlayedMediaIds.clear()
      manualQueueUids.clear()
      publishManualQueueState()
    }
    originalQueueSize = 0
    // The queue's own songs are on their way: a radio of the started song must not get in first.
    val pendingGeneration = queueGeneration
    val preloadItem = queue.preloadItem
    pendingStatusGeneration = if (preloadItem != null) pendingGeneration else -1L
    if (preloadItem != null) {
      player.setMediaItem(preloadItem.toMediaItem())
      player.prepare()
      if (player.playWhenReady) {
        player.play()
      }
      player.playWhenReady = playWhenReady
    }
    return scope.launch(SilentHandler) {
      try {
        loadInitialStatus(queue, playWhenReady, restoredShuffledIndices)
      } finally {
        if (queueGeneration == pendingGeneration && queueStatusPending) {
          pendingStatusGeneration = -1L
          // Nothing came: continue the started song with related ones, as any short queue.
          if (
            player.mediaItemCount > 0 &&
              dataStore.get(AutoLoadMoreKey, true) &&
              !currentQueue.hasNextPage() &&
              remainingInPlayOrder(QUEUE_EXTEND_THRESHOLD + 1) <= QUEUE_EXTEND_THRESHOLD
          ) {
            extendQueueWithRelated()
          }
        }
      }
    }
  }

  /**
   * The queue generation whose first page is loading, after it started from one song. Tied to the
   * generation, so a queue replaced in the meantime (by the car, say) leaves nothing pending.
   */
  @Volatile private var pendingStatusGeneration = -1L

  private val queueStatusPending: Boolean
    get() = pendingStatusGeneration == queueGeneration

  private suspend fun loadInitialStatus(
    queue: Queue,
    playWhenReady: Boolean,
    restoredShuffledIndices: List<Int>?,
  ) {
    val initialStatus =
      withContext(Dispatchers.IO) {
        queue
          .getInitialStatus()
          .filterExplicit(dataStore.get(HideExplicitKey, false))
          .filterVideoSongs(
            dataStore.get(HideVideoSongsKey, false) ||
              dataStore.get(echo.music.iad1tya.constants.DataSaverEnabledKey, false),
          )
      }
    if (queue.preloadItem != null && player.playbackState == STATE_IDLE) return
    if (initialStatus.title != null) {
      queueTitle = initialStatus.title
    }
    if (initialStatus.items.isEmpty()) return

    originalQueueSize = initialStatus.items.size
    pendingStatusGeneration = -1L
    if (queue.preloadItem != null) {
      val safeIndex =
        initialStatus.mediaItemIndex.coerceIn(0, (initialStatus.items.size - 1).coerceAtLeast(0))
      player.addMediaItems(0, initialStatus.items.subList(0, safeIndex))
      player.addMediaItems(
        initialStatus.items.subList(
          (safeIndex + 1).coerceAtMost(initialStatus.items.size),
          initialStatus.items.size,
        ),
      )
      resyncCastQueueIfCasting()
    } else {
      val safeIndex =
        initialStatus.mediaItemIndex.coerceIn(0, (initialStatus.items.size - 1).coerceAtLeast(0))
      player.setMediaItems(
        initialStatus.items,
        safeIndex,
        initialStatus.position,
      )
      player.prepare()
      if (player.playWhenReady) {
        player.play()
      }
      player.playWhenReady = playWhenReady
    }

    val forcedByPlaylistShuffle = pendingStartShuffled
    val isPodcastQueue =
      currentQueue.playbackContext?.type == PlaybackContext.TYPE_PODCAST_SHOW ||
        initialStatus.items.getOrNull(
          initialStatus.mediaItemIndex.coerceIn(0, (initialStatus.items.size - 1).coerceAtLeast(0)),
        )?.metadata?.let { meta ->
          PodcastProgress.isPodcastPlayback(meta, meta.duration * 1000L)
        } == true
    val autoSmartShuffleEligible =
      echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.current.enableSmartShuffle &&
        restoredShuffledIndices == null &&
        !isPodcastQueue &&
        !explicitNormalShuffleSelected &&
        isSmartShuffleEligible()
    val shouldShuffleNow =
      forcedByPlaylistShuffle || player.shuffleModeEnabled || autoSmartShuffleEligible
    pendingStartShuffled = false
    if (shouldShuffleNow) {
      if (!player.shuffleModeEnabled) {
        isInternalShuffleReset = true
        try {
          player.shuffleModeEnabled = true
        } finally {
          isInternalShuffleReset = false
        }
      }
      if (
        restoredShuffledIndices != null && restoredShuffledIndices.size == player.mediaItemCount
      ) {
        player.setShuffleOrder(
          androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder(
            restoredShuffledIndices.toIntArray(),
            System.currentTimeMillis(),
          ),
        )
      } else {
        val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
        applyShuffleOrder(
          player.currentMediaItemIndex,
          player.mediaItemCount,
          shufflePlaylistFirst,
        )
      }
      val preferSmart = forcedByPlaylistShuffle || autoSmartShuffleEligible
      if (
        preferSmart &&
          echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.current.enableSmartShuffle &&
          isSmartShuffleEligible()
      ) {
        explicitNormalShuffleSelected = false
        smartShuffleEnabledFlow.value = true
        scope.launch {
          dataStore.edit {
            it[ShuffleModeKey] = true
            it[echo.music.iad1tya.constants.SmartShuffleEnabledKey] = true
          }
        }
        requestSmartShuffleRecommendations(isRefill = false)
      }
    }
    // The transition came before the queue was known when it started from a preloaded item.
    queueNextEpisodeIfLast()
  }

  /**
   * Re-load the Cast queue from the local player when casting. Called after the full radio queue
   * has been loaded into the player.
   */
  private fun resyncCastQueueIfCasting() {
    if (castConnectionHandler?.isCasting?.value == true) {
      castConnectionHandler?.loadCurrentMedia()
    }
  }

  /**
   * Replaces what follows the current song with a radio based on it.
   *
   * @param jumpToFirst start the first radio song right away. The car and the notification use
   *   this: there the radio button otherwise had no visible effect, since the current song kept
   *   playing and the queue is not shown.
   */
  fun startRadioSeamlessly(jumpToFirst: Boolean = false) {

    if (!playerInitialized.value) {
      Timber.tag(TAG).w("startRadioSeamlessly called before player initialization")
      return
    }

    val currentMediaMetadata = player.currentMetadata ?: return

    val currentIndex = player.currentMediaItemIndex
    val currentMediaId = currentMediaMetadata.id

    scope.launch(SilentHandler) {
      val radioQueue = YouTubeQueue(endpoint = WatchEndpoint(videoId = currentMediaId))

      try {
        val initialStatus =
          withContext(Dispatchers.IO) {
            radioQueue
              .getInitialStatus()
              .filterExplicit(dataStore.get(HideExplicitKey, false))
              .filterVideoSongs(
                dataStore.get(HideVideoSongsKey, false) ||
                  dataStore.get(echo.music.iad1tya.constants.DataSaverEnabledKey, false),
              )
          }

        if (initialStatus.title != null) {
          queueTitle = initialStatus.title
        }

        val radioItems = initialStatus.items.filter { item -> item.mediaId != currentMediaId }

        if (radioItems.isNotEmpty()) {
          val itemCount = player.mediaItemCount

          if (itemCount > currentIndex + 1) {
            player.removeMediaItems(currentIndex + 1, itemCount)
          }

          player.addMediaItems(currentIndex + 1, radioItems)
          if (player.shuffleModeEnabled) {
            val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
            applyShuffleOrder(
              player.currentMediaItemIndex,
              player.mediaItemCount,
              shufflePlaylistFirst,
            )
          }
          if (jumpToFirst) {
            player.seekToDefaultPosition(currentIndex + 1)
            player.play()
          }
        }

        queueGeneration++
        loadMoreJob?.cancel()
        loadMoreJob = null
        continueQueueAs(radioQueue)
      } catch (e: Exception) {

        try {
          val nextResult =
            withContext(Dispatchers.IO) {
              YouTube.next(WatchEndpoint(videoId = currentMediaId)).getOrNull()
            }
          nextResult?.relatedEndpoint?.let { relatedEndpoint ->
            val relatedPage =
              withContext(Dispatchers.IO) { YouTube.related(relatedEndpoint).getOrNull() }
            relatedPage?.songs?.let { songs ->
              val radioItems =
                songs
                  .filter { it.id != currentMediaId }
                  .map { it.toMediaItem() }
                  .filterExplicit(dataStore.get(HideExplicitKey, false))
                  .filterVideoSongs(
                    dataStore.get(HideVideoSongsKey, false) ||
                      dataStore.get(echo.music.iad1tya.constants.DataSaverEnabledKey, false),
                  )

              if (radioItems.isNotEmpty()) {
                val itemCount = player.mediaItemCount
                if (itemCount > currentIndex + 1) {
                  player.removeMediaItems(currentIndex + 1, itemCount)
                }
                player.addMediaItems(currentIndex + 1, radioItems)
                if (player.shuffleModeEnabled) {
                  val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
                  applyShuffleOrder(
                    player.currentMediaItemIndex,
                    player.mediaItemCount,
                    shufflePlaylistFirst,
                  )
                }
                if (jumpToFirst) {
                  player.seekToDefaultPosition(currentIndex + 1)
                  player.play()
                }
              }
            }
          }
        } catch (ce: kotlinx.coroutines.CancellationException) {
          throw ce
        } catch (e: Exception) {
          Timber.tag(TAG).w(e, "Failed populating radio queue")
        }
      }
    }
  }

  fun getAutomixAlbum(albumId: String) {
    scope.launch(SilentHandler) {
      YouTube.album(albumId).onSuccess { getAutomix(it.album.playlistId) }
    }
  }

  fun getAutomix(playlistId: String) {
    if (
      dataStore.get(SimilarContent, true) &&
        !(dataStore.get(DisableLoadMoreWhenRepeatAllKey, false) &&
          player.repeatMode == REPEAT_MODE_ALL)
    ) {
      scope.launch(SilentHandler) {
        try {

          YouTube.next(WatchEndpoint(playlistId = playlistId))
            .onSuccess { firstResult ->
              YouTube.next(WatchEndpoint(playlistId = firstResult.endpoint.playlistId))
                .onSuccess { secondResult ->
                  automixItems.value = secondResult.items.map { song -> song.toMediaItem() }
                }
                .onFailure {
                  if (firstResult.items.isNotEmpty()) {
                    automixItems.value = firstResult.items.map { song -> song.toMediaItem() }
                  }
                }
            }
            .onFailure {
              val currentSong = player.currentMetadata
              if (currentSong != null) {

                YouTube.next(WatchEndpoint(videoId = currentSong.id))
                  .onSuccess { radioResult ->
                    val filteredItems =
                      radioResult.items.filter { it.id != currentSong.id }.map { it.toMediaItem() }
                    if (filteredItems.isNotEmpty()) {
                      automixItems.value = filteredItems
                    }
                  }
                  .onFailure {
                    YouTube.next(WatchEndpoint(videoId = currentSong.id))
                      .getOrNull()
                      ?.relatedEndpoint
                      ?.let { relatedEndpoint ->
                        YouTube.related(relatedEndpoint).onSuccess { relatedPage ->
                          val relatedItems =
                            relatedPage.songs
                              .filter { it.id != currentSong.id }
                              .map { it.toMediaItem() }
                          if (relatedItems.isNotEmpty()) {
                            automixItems.value = relatedItems
                          }
                        }
                      }
                  }
              }
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
          throw ce
        } catch (e: Exception) {
          Timber.tag(TAG).w(e, "Failed loading automix items")
        }
      }
    }
  }

  fun addToQueueAutomix(
    item: MediaItem,
    position: Int,
  ) {
    automixItems.value = automixItems.value.toMutableList().apply { removeAt(position) }
    addToQueue(listOf(item))
  }

  fun playNextAutomix(
    item: MediaItem,
    position: Int,
  ) {
    automixItems.value = automixItems.value.toMutableList().apply { removeAt(position) }
    playNext(listOf(item))
  }

  fun clearAutomix() {
    automixItems.value = emptyList()
  }

  data class ClearedQueueState(
    val removedItems: List<MediaItem>,
    val startIndex: Int,
    val previousQueue: Queue,
    val previousQueueTitle: String?,
    val originalQueueSize: Int,
    val currentMediaId: String?,
    val queueGeneration: Long,
    val wasShuffled: Boolean,
    val preservedPlaybackOrder: List<Int>?,
  )

  fun clearQueue(): ClearedQueueState? {
    if (!playerInitialized.value) return null
    val timeline = player.currentTimeline
    if (timeline.isEmpty) return null
    val currentIndex = player.currentMediaItemIndex
    if (currentIndex == C.INDEX_UNSET) return null

    val isShuffled = player.shuffleModeEnabled

    val upcomingIndices = mutableListOf<Int>()
    var nextIdx = timeline.getNextWindowIndex(currentIndex, Player.REPEAT_MODE_OFF, isShuffled)
    while (nextIdx != C.INDEX_UNSET) {
      upcomingIndices.add(nextIdx)
      nextIdx = timeline.getNextWindowIndex(nextIdx, Player.REPEAT_MODE_OFF, isShuffled)
    }

    if (upcomingIndices.isEmpty()) return null

    val removedItems = upcomingIndices.map { player.getMediaItemAt(it) }

    loadMoreJob?.cancel()
    loadMoreJob = null

    val prevQueue = currentQueue
    val prevQueueTitle = queueTitle
    val currentMediaId = player.currentMediaItem?.mediaId
    val currentGen = queueGeneration
    val savedOriginalQueueSize = originalQueueSize

    val preservedOrder: List<Int>? =
      if (isShuffled) {
        val prevIndices = mutableListOf<Int>()
        var pIdx = currentIndex
        while (true) {
          pIdx = timeline.getPreviousWindowIndex(pIdx, Player.REPEAT_MODE_OFF, true)
          if (pIdx == C.INDEX_UNSET) break
          prevIndices.add(pIdx)
        }
        prevIndices.reverse()
        val originalPlaybackOrder = prevIndices + listOf(currentIndex)

        val toRemove = upcomingIndices.toSet()
        for (idx in toRemove.sortedDescending()) {
          player.removeMediaItem(idx)
        }

        val newOrder = originalPlaybackOrder.map { oldIdx ->
          oldIdx - toRemove.count { it < oldIdx }
        }
        player.setShuffleOrder(
          DefaultShuffleOrder(newOrder.toIntArray(), System.currentTimeMillis()),
        )
        newOrder
      } else {
        player.removeMediaItems(currentIndex + 1, player.mediaItemCount)
        null
      }

    currentQueue = EmptyQueue
    originalQueueSize = originalQueueSize.coerceAtMost(player.mediaItemCount)

    resyncCastQueueIfCasting()

    if (dataStore.get(PersistentQueueKey, true)) {
      saveQueueToDisk()
    }

    return ClearedQueueState(
      removedItems = removedItems,
      startIndex = currentIndex + 1,
      previousQueue = prevQueue,
      previousQueueTitle = prevQueueTitle,
      originalQueueSize = savedOriginalQueueSize,
      currentMediaId = currentMediaId,
      queueGeneration = currentGen,
      wasShuffled = isShuffled,
      preservedPlaybackOrder = preservedOrder,
    )
  }

  fun restoreQueue(state: ClearedQueueState) {
    if (!playerInitialized.value || state.removedItems.isEmpty()) return

    if (
      queueGeneration != state.queueGeneration ||
        currentQueue != EmptyQueue ||
        player.currentMediaItem?.mediaId != state.currentMediaId
    ) {
      Timber.tag(TAG).d("restoreQueue declined: queue has changed or was replaced")
      return
    }

    if (state.wasShuffled && state.preservedPlaybackOrder != null) {
      val currentCount = player.mediaItemCount
      player.addMediaItems(currentCount, state.removedItems)

      val restoredOrder = IntArray(currentCount + state.removedItems.size)
      var pos = 0
      state.preservedPlaybackOrder.forEach { restoredOrder[pos++] = it }
      for (i in currentCount until (currentCount + state.removedItems.size)) {
        restoredOrder[pos++] = i
      }
      player.setShuffleOrder(DefaultShuffleOrder(restoredOrder, System.currentTimeMillis()))
    } else {
      val insertIndex = state.startIndex.coerceAtMost(player.mediaItemCount)
      player.addMediaItems(insertIndex, state.removedItems)
      if (player.shuffleModeEnabled) {
        val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
        applyShuffleOrder(player.currentMediaItemIndex, player.mediaItemCount, shufflePlaylistFirst)
      }
    }

    currentQueue = state.previousQueue
    queueTitle = state.previousQueueTitle
    originalQueueSize = state.originalQueueSize

    resyncCastQueueIfCasting()

    if (dataStore.get(PersistentQueueKey, true)) {
      saveQueueToDisk()
    }
  }

  data class QueueSnapshot(
    val items: List<MediaItem>,
    val mediaItemIndex: Int,
    val positionMs: Long,
    val queue: Queue,
    val title: String?,
  )

  fun snapshotQueue(): QueueSnapshot? {
    if (!playerInitialized.value || player.mediaItemCount == 0) return null
    return QueueSnapshot(
      items = List(player.mediaItemCount) { player.getMediaItemAt(it) },
      mediaItemIndex = player.currentMediaItemIndex.coerceAtLeast(0),
      positionMs = player.currentPosition.coerceAtLeast(0L),
      queue = currentQueue,
      title = queueTitle,
    )
  }

  fun restoreQueueSnapshot(snapshot: QueueSnapshot, playWhenReady: Boolean) {
    if (isServiceDestroyed) return
    if (!playerInitialized.value) {
      if (!scope.isActive) scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
      scope.launch {
        playerInitialized.first { it }
        restoreQueueSnapshot(snapshot, playWhenReady)
      }
      return
    }
    playQueue(
      ListQueue(snapshot.title, snapshot.items, snapshot.mediaItemIndex, snapshot.positionMs),
      playWhenReady,
    )
    // Re-attach the original queue so its continuation keeps paging after the restore.
    currentQueue = snapshot.queue
  }

  fun setPauseAtEndOfItems(queue: Queue, pause: Boolean) {
    if (!playerInitialized.value || currentQueue !== queue) return
    pauseAtEndOwner = if (pause) queue else null
    player.pauseAtEndOfMediaItems = pause
  }

  /** Tracks explicitly queued ("Next in queue") timeline window UIDs so Shuffle never buries them. */
  private val manualQueueUids = java.util.LinkedHashSet<Any>()
  private val sessionPlayedMediaIds = java.util.LinkedHashSet<String>()
  val manualQueueUidsFlow = MutableStateFlow<List<String>>(emptyList())
  val queueOrderRevisionFlow = MutableStateFlow(0)

  /** Tracks Smart Shuffle recommended window UIDs so they stay tagged, dismissible, and removable. */
  private val recommendedQueueUids = java.util.LinkedHashSet<Any>()
  val recommendedQueueUidsFlow = MutableStateFlow<Set<String>>(emptySet())
  val smartShuffleEnabledFlow = MutableStateFlow(false)
  val smartShuffleLoadingFlow = MutableStateFlow(false)
  private val smartShuffleGeneration = java.util.concurrent.atomic.AtomicLong(0L)
  private var smartShuffleFetchJob: Job? = null
  @Volatile private var pendingStartShuffled = false
  @Volatile private var isInternalShuffleReset = false
  @Volatile private var explicitNormalShuffleSelected = false
  private val sessionSkipPenalties = java.util.concurrent.ConcurrentHashMap<String, Float>()

  private fun publishRecommendedQueueState() {
    recommendedQueueUidsFlow.value = recommendedQueueUids.mapTo(HashSet()) { it.toString() }
    queueOrderRevisionFlow.value = queueOrderRevisionFlow.value + 1
  }

  private fun isSmartShuffleEligible(): Boolean {
    if (!echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.current.enableSmartShuffle) {
      return false
    }
    if (listenTogetherManager.guestPlaybackRestricted.value) return false
    if (!::player.isInitialized || player.mediaItemCount < 3) return false
    val curId = player.currentMediaItem?.mediaId.orEmpty()
    if (curId.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX)) return false
    return true
  }

  /**
   * Cycles shuffle mode cleanly: OFF -> NORMAL -> SMART -> OFF.
   * Falls back from NORMAL -> OFF automatically when Smart Shuffle is ineligible (e.g. Live Radio,
   * Listen Together guest, remote kill-switch, or tiny queue < 3 tracks).
   */
  fun cycleShuffleMode() {
    if (!::player.isInitialized) return
    when {
      !player.shuffleModeEnabled -> {
        explicitNormalShuffleSelected = true
        smartShuffleEnabledFlow.value = false
        player.shuffleModeEnabled = true
        scope.launch {
          dataStore.edit { it[echo.music.iad1tya.constants.SmartShuffleEnabledKey] = false }
        }
      }
      !smartShuffleEnabledFlow.value && isSmartShuffleEligible() -> {
        explicitNormalShuffleSelected = false
        setSmartShuffleEnabled(true)
      }
      else -> {
        explicitNormalShuffleSelected = false
        setSmartShuffleEnabled(false)
        player.shuffleModeEnabled = false
      }
    }
  }

  fun setSmartShuffleEnabled(enabled: Boolean) {
    if (!::player.isInitialized) return
    smartShuffleGeneration.incrementAndGet()
    smartShuffleFetchJob?.cancel()
    smartShuffleFetchJob = null
    smartShuffleLoadingFlow.value = false

    if (enabled && isSmartShuffleEligible()) {
      explicitNormalShuffleSelected = false
      smartShuffleEnabledFlow.value = true
      if (!player.shuffleModeEnabled) {
        player.shuffleModeEnabled = true
      }
      scope.launch {
        dataStore.edit {
          it[ShuffleModeKey] = true
          it[echo.music.iad1tya.constants.SmartShuffleEnabledKey] = true
        }
      }
      requestSmartShuffleRecommendations(isRefill = false)
    } else {
      smartShuffleEnabledFlow.value = false
      removeUnplayedRecommendedTracks()
      scope.launch {
        dataStore.edit { it[echo.music.iad1tya.constants.SmartShuffleEnabledKey] = false }
      }
    }
  }

  /** Dismisses a recommended track immediately and excludes it permanently from recommendations. */
  fun dismissRecommendedTrack(uidString: String) {
    val removed = removeQueueItemByUid(uidString) ?: return
    smartShuffleFeedbackStore.recordOutcome(accepted = false, weight = 1.5f)
    val item = removed.second
    val meta = item.metadata
    val title = meta?.title ?: item.mediaMetadata.title?.toString().orEmpty()
    val artist =
      meta?.artists?.joinToString(", ") { it.name }
        ?: item.mediaMetadata.artist?.toString().orEmpty()
    if (title.isNotBlank()) {
      val key = echo.music.iad1tya.generate.trackKeyOf(title, artist)
      scope.launch(Dispatchers.IO) {
        runCatching {
          recommendationExclusionDao.upsert(
            echo.music.iad1tya.db.entities.RecommendationExclusionEntity(
              trackKey = key,
              excludedAtMillis = System.currentTimeMillis(),
              trackName = title,
              artistName = artist,
            ),
          )
        }
      }
    }
    maybePrefetchSmartShuffleTail()
  }

  private fun removeUnplayedRecommendedTracks() {
    if (!::player.isInitialized || recommendedQueueUids.isEmpty()) return
    val timeline = player.currentTimeline
    if (timeline.isEmpty) {
      recommendedQueueUids.clear()
      publishRecommendedQueueState()
      return
    }
    val curIdx = player.currentMediaItemIndex
    val window = Timeline.Window()
    val indicesToRemove = ArrayList<Int>()
    for (i in 0 until timeline.windowCount) {
      timeline.getWindow(i, window)
      if (i != curIdx && window.uid in recommendedQueueUids) {
        indicesToRemove.add(i)
      }
    }
    // Remove highest indices first so lower indices remain valid.
    indicesToRemove.sortDescending()
    indicesToRemove.forEach { idx ->
      if (idx in 0 until player.mediaItemCount) {
        timeline.getWindow(idx, window)
        recommendedQueueUids.remove(window.uid)
        player.removeMediaItem(idx)
      }
    }
    publishRecommendedQueueState()
    if (player.shuffleModeEnabled && player.mediaItemCount > 0) {
      val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
      applyShuffleOrder(player.currentMediaItemIndex, player.mediaItemCount, shufflePlaylistFirst)
    }
    if (dataStore.get(PersistentQueueKey, true)) {
      saveQueueToDisk()
    }
  }

  private fun maybePrefetchSmartShuffleTail() {
    if (!smartShuffleEnabledFlow.value || !isSmartShuffleEligible()) return
    if (smartShuffleFetchJob?.isActive == true) return
    val timeline = player.currentTimeline
    if (timeline.isEmpty || !player.shuffleModeEnabled) return
    val window = Timeline.Window()
    var idx = timeline.getNextWindowIndex(player.currentMediaItemIndex, Player.REPEAT_MODE_OFF, true)
    var remainingRecs = 0
    while (idx != C.INDEX_UNSET) {
      timeline.getWindow(idx, window)
      if (window.uid in recommendedQueueUids) remainingRecs++
      idx = timeline.getNextWindowIndex(idx, Player.REPEAT_MODE_OFF, true)
    }
    if (remainingRecs <= 2) {
      requestSmartShuffleRecommendations(isRefill = true)
    }
  }

  private fun requestSmartShuffleRecommendations(isRefill: Boolean) {
    if (!isSmartShuffleEligible() || !smartShuffleEnabledFlow.value) return
    if (smartShuffleFetchJob?.isActive == true) return

    val gen = smartShuffleGeneration.incrementAndGet()
    val timeline = player.currentTimeline
    val window = Timeline.Window()
    val seeds = ArrayList<echo.music.iad1tya.generate.QueueSeed>(4)
    val excludeIds = HashSet<String>(timeline.windowCount + sessionPlayedMediaIds.size)
    val excludeKeys = HashSet<String>(timeline.windowCount)

    excludeIds.addAll(sessionPlayedMediaIds)

    val curIdx = player.currentMediaItemIndex
    fun captureSeed(idx: Int) {
      if (idx !in 0 until timeline.windowCount) return
      timeline.getWindow(idx, window)
      val item = window.mediaItem
      val title = item.metadata?.title ?: item.mediaMetadata.title?.toString().orEmpty()
      val artist =
        item.metadata?.artists?.joinToString(", ") { it.name }
          ?: item.mediaMetadata.artist?.toString().orEmpty()
      if (item.mediaId.isNotBlank() && title.isNotBlank()) {
        seeds.add(echo.music.iad1tya.generate.QueueSeed(item.mediaId, title, artist))
      }
    }

    if (curIdx in 0 until timeline.windowCount) captureSeed(curIdx)
    for (i in 0 until timeline.windowCount) {
      timeline.getWindow(i, window)
      val item = window.mediaItem
      if (item.mediaId.isNotBlank()) excludeIds.add(item.mediaId)
      val title = item.metadata?.title ?: item.mediaMetadata.title?.toString().orEmpty()
      val artist =
        item.metadata?.artists?.joinToString(", ") { it.name }
          ?: item.mediaMetadata.artist?.toString().orEmpty()
      if (title.isNotBlank()) {
        excludeKeys.add(echo.music.iad1tya.generate.trackKeyOf(title, artist))
      }
      if (seeds.size < 3 && i != curIdx && window.uid !in recommendedQueueUids) {
        captureSeed(i)
      }
    }

    val skipPenaltiesSnapshot = HashMap<String, Float>(sessionSkipPenalties)
    val targetCount = if (isRefill) 4 else 6
    smartShuffleLoadingFlow.value = true

    smartShuffleFetchJob =
      scope.launch(Dispatchers.IO) {
        val suggested =
          try {
            recommendationEngine.suggestForQueue(
              seeds = seeds,
              excludeMediaIds = excludeIds,
              excludeTrackKeys = excludeKeys,
              sessionSkipPenalties = skipPenaltiesSnapshot,
              count = targetCount,
              listenBrainzToken = listenBrainzToken.takeIf { it.isNotBlank() },
            )
          } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
          } catch (e: Exception) {
            Timber.d(e, "Smart Shuffle recommendation fetch failed")
            emptyList()
          }

        withContext(Dispatchers.Main) {
          smartShuffleLoadingFlow.value = false
          if (gen != smartShuffleGeneration.get()) return@withContext
          if (!smartShuffleEnabledFlow.value || !player.shuffleModeEnabled || !isSmartShuffleEligible()) {
            return@withContext
          }
          if (suggested.isEmpty()) return@withContext

          val existingIds = HashSet<String>(player.mediaItemCount)
          for (i in 0 until player.mediaItemCount) {
            existingIds.add(player.getMediaItemAt(i).mediaId)
          }
          val mediaItemsToAdd =
            suggested
              .distinctBy { it.id }
              .filter { it.id.isNotBlank() && it.id !in existingIds }
              .map { songItem ->
                songItem.toMediaMetadata().toMediaItem()
              }
          if (mediaItemsToAdd.isEmpty()) return@withContext

          val startIdx = player.mediaItemCount
          player.addMediaItems(mediaItemsToAdd)
          val updatedTimeline = player.currentTimeline
          val win = Timeline.Window()
          for (i in startIdx until updatedTimeline.windowCount) {
            updatedTimeline.getWindow(i, win)
            recommendedQueueUids.add(win.uid)
          }
          publishRecommendedQueueState()
          val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
          applyShuffleOrder(player.currentMediaItemIndex, player.mediaItemCount, shufflePlaylistFirst)
        }
      }
  }

  private fun publishManualQueueState() {
    manualQueueUidsFlow.value = manualQueueUids.map { it.toString() }
    queueOrderRevisionFlow.value = queueOrderRevisionFlow.value + 1
  }

  private fun pruneManualQueueUids() {
    val timeline = player.currentTimeline
    if (timeline.isEmpty) {
      manualQueueUids.clear()
      publishManualQueueState()
      return
    }
    val liveUids = HashSet<Any>(timeline.windowCount)
    val window = Timeline.Window()
    for (i in 0 until timeline.windowCount) {
      timeline.getWindow(i, window)
      liveUids.add(window.uid)
    }
    manualQueueUids.retainAll(liveUids)
    val curIdx = player.currentMediaItemIndex
    if (curIdx in 0 until timeline.windowCount) {
      timeline.getWindow(curIdx, window)
      manualQueueUids.remove(window.uid)
    }
    publishManualQueueState()
  }

  /**
   * Moves the given window UIDs immediately right after the currently playing item in their
   * exact given order (never reversing selection order), keeping both ExoPlayer timeline /
   * ShuffleOrder and [manualQueueUidsFlow] strictly in sync.
   */
  fun moveToTopOfQueue(targetUidStrings: List<String>) {
    if (targetUidStrings.isEmpty()) return
    val timeline = player.currentTimeline
    if (timeline.isEmpty) return

    pruneManualQueueUids()
    val window = Timeline.Window()
    val uidMap = HashMap<String, Any>(timeline.windowCount)
    for (i in 0 until timeline.windowCount) {
      timeline.getWindow(i, window)
      uidMap[window.uid.toString()] = window.uid
    }
    val targetUids = targetUidStrings.mapNotNull { uidMap[it] }.distinct()
    if (targetUids.isEmpty()) return

    if (player.shuffleModeEnabled) {
      rebuildShuffleOrderWithManualQueue(targetUids, insertAtFront = true)
    } else {
      // Non-shuffle: move each selected item sequentially right after currentMediaItemIndex
      // using live timeline index lookup every step (never stale indices!).
      val targetSet = targetUids.toSet()
      val remainingManual = manualQueueUids.filterNot { it in targetSet }
      var insertOffset = 1
      for (uid in targetUids) {
        val curTimeline = player.currentTimeline
        val curPlayingIdx = player.currentMediaItemIndex
        val fromIdx =
          (0 until curTimeline.windowCount).firstOrNull { i ->
            curTimeline.getWindow(i, window).uid == uid
          } ?: continue
        if (fromIdx == curPlayingIdx) continue
        val rawDest = (curPlayingIdx + insertOffset).coerceIn(0, curTimeline.windowCount - 1)
        val destIdx = if (fromIdx < rawDest) (rawDest - 1).coerceAtLeast(0) else rawDest
        if (fromIdx != destIdx) {
          player.moveMediaItem(fromIdx, destIdx)
        }
        insertOffset++
      }
      manualQueueUids.clear()
      manualQueueUids.addAll(targetUids)
      manualQueueUids.addAll(remainingManual)
    }
    publishManualQueueState()
  }

  /**
   * Authoritative UID-based queue drag-and-drop reorder.
   *
   * Resolves live ExoPlayer Timeline indices from window UIDs so rotated/shuffled UI lists
   * never move the wrong song or snap back. Persists the updated queue when enabled.
   */
  fun reorderQueueItem(fromUidString: String, toUidString: String, afterTarget: Boolean) {
    if (fromUidString.isBlank() || toUidString.isBlank() || fromUidString == toUidString) return
    val timeline = player.currentTimeline
    if (timeline.isEmpty || timeline.windowCount <= 1) return

    val window = Timeline.Window()
    val size = timeline.windowCount
    var fromIdx = -1
    var toIdx = -1
    var fromUid: Any? = null
    for (i in 0 until size) {
      timeline.getWindow(i, window)
      val uidStr = window.uid.toString()
      if (uidStr == fromUidString) {
        fromIdx = i
        fromUid = window.uid
      }
      if (uidStr == toUidString) {
        toIdx = i
      }
    }
    if (fromIdx == -1 || toIdx == -1 || fromIdx == toIdx) return
    val currentIndex = player.currentMediaItemIndex
    if (fromIdx == currentIndex) return

    if (player.shuffleModeEnabled) {
      // Walk the ACTUAL live shuffled playback order starting from currentIndex.
      val order = ArrayList<Int>(size)
      val visited = HashSet<Int>(size)
      if (currentIndex in 0 until size && visited.add(currentIndex)) {
        order.add(currentIndex)
      }
      var nextIdx = timeline.getNextWindowIndex(currentIndex, Player.REPEAT_MODE_OFF, true)
      while (nextIdx != C.INDEX_UNSET && visited.add(nextIdx)) {
        order.add(nextIdx)
        nextIdx = timeline.getNextWindowIndex(nextIdx, Player.REPEAT_MODE_OFF, true)
      }
      for (i in 0 until size) {
        if (visited.add(i)) order.add(i)
      }

      val posFrom = order.indexOf(fromIdx)
      if (posFrom == -1) return
      order.removeAt(posFrom)
      val posTo = order.indexOf(toIdx)
      if (posTo == -1) return
      val insertPos = (if (afterTarget) posTo + 1 else posTo).coerceIn(if (order.firstOrNull() == currentIndex) 1 else 0, order.size)
      order.add(insertPos, fromIdx)

      player.setShuffleOrder(DefaultShuffleOrder(order.toIntArray(), System.currentTimeMillis()))
    } else {
      // Non-shuffle: compute true timeline move destination accounting for removal shift.
      val rawTarget = if (afterTarget) toIdx + 1 else toIdx
      val destIdx = (if (fromIdx < rawTarget) rawTarget - 1 else rawTarget).coerceIn(0, size - 1)
      if (fromIdx != destIdx) {
        player.moveMediaItem(fromIdx, destIdx)
      }
    }

    // If the dragged song was manually queued, keep manualQueueUids ordered with playback.
    if (fromUid != null && fromUid in manualQueueUids) {
      val updatedTl = player.currentTimeline
      if (!updatedTl.isEmpty) {
        val liveOrderUids = ArrayList<Any>(updatedTl.windowCount)
        val curIdx = player.currentMediaItemIndex
        if (player.shuffleModeEnabled) {
          var idx = curIdx
          while (true) {
            idx = updatedTl.getNextWindowIndex(idx, Player.REPEAT_MODE_OFF, true)
            if (idx == C.INDEX_UNSET) break
            updatedTl.getWindow(idx, window)
            liveOrderUids.add(window.uid)
          }
        } else {
          for (i in (curIdx + 1) until updatedTl.windowCount) {
            updatedTl.getWindow(i, window)
            liveOrderUids.add(window.uid)
          }
          for (i in 0 until curIdx) {
            updatedTl.getWindow(i, window)
            liveOrderUids.add(window.uid)
          }
        }
        val oldManual = manualQueueUids.toSet()
        manualQueueUids.clear()
        liveOrderUids.filter { it in oldManual }.forEach { manualQueueUids.add(it) }
      }
    }

    publishManualQueueState()
    if (dataStore.get(PersistentQueueKey, true)) {
      saveQueueToDisk()
    }
  }

  /** Removes a queue item by live window UID (safe even when rotated/shuffled). */
  fun removeQueueItemByUid(uidString: String): Pair<Int, MediaItem>? {
    if (uidString.isBlank()) return null
    val timeline = player.currentTimeline
    if (timeline.isEmpty) return null
    val window = Timeline.Window()
    for (i in 0 until timeline.windowCount) {
      timeline.getWindow(i, window)
      if (window.uid.toString() == uidString) {
        val item = player.getMediaItemAt(i)
        manualQueueUids.remove(window.uid)
        val removedRec = recommendedQueueUids.remove(window.uid)
        player.removeMediaItem(i)
        publishManualQueueState()
        if (removedRec) publishRecommendedQueueState()
        if (dataStore.get(PersistentQueueKey, true)) {
          saveQueueToDisk()
        }
        return i to item
      }
    }
    return null
  }

  /**
   * Restores a previously removed item (Undo) into [preferredTimelineIdx], placing it immediately
   * after [afterUidString] in ShuffleOrder when Shuffle mode is enabled.
   */
  fun restoreQueueItem(item: MediaItem, preferredTimelineIdx: Int, afterUidString: String?) {
    val insertIdx = preferredTimelineIdx.coerceIn(0, player.mediaItemCount)
    player.addMediaItem(insertIdx, item)
    if (player.shuffleModeEnabled) {
      val timeline = player.currentTimeline
      if (!timeline.isEmpty) {
        val window = Timeline.Window()
        val size = timeline.windowCount
        val currentIndex = player.currentMediaItemIndex
        val order = ArrayList<Int>(size)
        val visited = HashSet<Int>(size)
        if (currentIndex in 0 until size && visited.add(currentIndex)) order.add(currentIndex)
        var nextIdx = timeline.getNextWindowIndex(currentIndex, Player.REPEAT_MODE_OFF, true)
        while (nextIdx != C.INDEX_UNSET && visited.add(nextIdx)) {
          if (nextIdx != insertIdx) order.add(nextIdx)
          nextIdx = timeline.getNextWindowIndex(nextIdx, Player.REPEAT_MODE_OFF, true)
        }
        for (i in 0 until size) {
          if (i != insertIdx && visited.add(i)) order.add(i)
        }
        val anchorPos =
          afterUidString?.let { targetUid ->
            order.indexOfFirst { idx ->
              timeline.getWindow(idx, window).uid.toString() == targetUid
            }
          } ?: -1
        val destPos = if (anchorPos != -1) (anchorPos + 1).coerceIn(1, order.size) else 1.coerceAtMost(order.size)
        order.add(destPos, insertIdx)
        player.setShuffleOrder(DefaultShuffleOrder(order.toIntArray(), System.currentTimeMillis()))
      }
    }
    publishManualQueueState()
    if (dataStore.get(PersistentQueueKey, true)) {
      saveQueueToDisk()
    }
  }

  /** Removes all manually queued ("Next in queue") items except the currently playing track. */
  fun clearManualQueue() {
    if (manualQueueUids.isEmpty()) return
    val toRemove = manualQueueUids.toSet()
    val timeline = player.currentTimeline
    if (!timeline.isEmpty) {
      val window = Timeline.Window()
      val curIdx = player.currentMediaItemIndex
      val indices =
        (0 until timeline.windowCount).filter { i ->
          timeline.getWindow(i, window).uid in toRemove && i != curIdx
        }
      indices.sortedDescending().forEach { idx -> player.removeMediaItem(idx) }
    }
    manualQueueUids.clear()
    publishManualQueueState()
  }

  private fun rebuildShuffleOrderWithManualQueue(newQueuedUids: List<Any>, insertAtFront: Boolean) {
    if (!player.shuffleModeEnabled) return
    val timeline = player.currentTimeline
    if (timeline.isEmpty) return
    val window = Timeline.Window()
    val size = timeline.windowCount
    val currentIndex = player.currentMediaItemIndex

    val uidToIndex = HashMap<Any, Int>(size)
    for (i in 0 until size) {
      timeline.getWindow(i, window)
      uidToIndex[window.uid] = i
    }

    // Preserve exact FIFO manual queue order right after current item.
    val orderedManual = mutableListOf<Any>()
    if (insertAtFront) {
      orderedManual.addAll(newQueuedUids)
      manualQueueUids.filterNot { it in newQueuedUids }.forEach { orderedManual.add(it) }
    } else {
      manualQueueUids.filterNot { it in newQueuedUids }.forEach { orderedManual.add(it) }
      orderedManual.addAll(newQueuedUids)
    }
    manualQueueUids.clear()
    manualQueueUids.addAll(orderedManual)

    val manualIndices = orderedManual.mapNotNull { uidToIndex[it] }.filter { it != currentIndex }
    val manualIndexSet = manualIndices.toSet()

    // Preserve existing shuffled order for everything else (never re-shuffle randomly!).
    val existingOrder = mutableListOf<Int>()
    var idx = currentIndex
    while (true) {
      idx = timeline.getNextWindowIndex(idx, Player.REPEAT_MODE_OFF, true)
      if (idx == C.INDEX_UNSET) break
      if (idx != currentIndex && idx !in manualIndexSet) existingOrder.add(idx)
    }
    val prevList = mutableListOf<Int>()
    var pIdx = currentIndex
    while (true) {
      pIdx = timeline.getPreviousWindowIndex(pIdx, Player.REPEAT_MODE_OFF, true)
      if (pIdx == C.INDEX_UNSET) break
      if (pIdx != currentIndex && pIdx !in manualIndexSet) prevList.add(pIdx)
    }
    prevList.reverse()

    val finalOrder = IntArray(size)
    var pos = 0
    if (currentIndex in 0 until size) finalOrder[pos++] = currentIndex
    manualIndices.forEach { if (pos < size) finalOrder[pos++] = it }
    // Keep unplayed tracks (existingOrder) BEFORE already-played tracks (prevList) so adding
    // a song to Queue in Shuffle mode never replays songs you just listened to.
    existingOrder.forEach { if (pos < size) finalOrder[pos++] = it }
    prevList.forEach { if (pos < size) finalOrder[pos++] = it }
    if (pos < size) {
      val used = finalOrder.take(pos).toHashSet()
      for (i in 0 until size) {
        if (i !in used && pos < size) finalOrder[pos++] = i
      }
    }
    player.setShuffleOrder(DefaultShuffleOrder(finalOrder, System.currentTimeMillis()))
  }

  fun playNext(items: List<MediaItem>) {
    val isCasting = castConnectionHandler?.isCasting?.value == true
    val wasPlaying = player.playWhenReady
    Timber.d(
      "CastFlow.playNext: items=${items.size}, isCasting=$isCasting, playerItemCount=${player.mediaItemCount}",
    )

    if ((player.mediaItemCount == 0 || player.playbackState == STATE_IDLE) && !isCasting) {
      Timber.d("CastFlow.playNext: empty queue, setting items directly")
      player.setMediaItems(items)
      player.prepare()
      player.play()
      return
    }

    if (dataStore.get(PreventDuplicateTracksInQueueKey, true)) {
      val itemIds = items.map { it.mediaId }.toSet()
      val indicesToRemove = mutableListOf<Int>()
      val currentIndex = player.currentMediaItemIndex

      for (i in 0 until player.mediaItemCount) {
        if (i != currentIndex && player.getMediaItemAt(i).mediaId in itemIds) {
          indicesToRemove.add(i)
        }
      }

      indicesToRemove.sortedDescending().forEach { index -> player.removeMediaItem(index) }
    }

    pruneManualQueueUids()
    val before = snapshotTimelineUids().toHashSet()
    val insertIndex = (player.currentMediaItemIndex + 1).coerceIn(0, player.mediaItemCount)

    player.addMediaItems(insertIndex, items)
    val newUids = snapshotTimelineUids().filterNot { it in before }
    if (player.shuffleModeEnabled) {
      rebuildShuffleOrderWithManualQueue(newUids, insertAtFront = true)
    } else {
      val kept = manualQueueUids.toList()
      manualQueueUids.clear()
      manualQueueUids.addAll(newUids)
      manualQueueUids.addAll(kept)
    }
    publishManualQueueState()

    if (player.playbackState == STATE_IDLE) {
      player.prepare()
    }
    // Preserve paused state when a track is already loaded and paused.
    if (wasPlaying && !player.playWhenReady) {
      player.play()
    }

    // Sync new items to Cast queue after current item
    if (isCasting) {
      Timber.d("CastFlow.playNext: dispatching insertItemsAfterCurrent to Cast")
      scope.launch { castConnectionHandler?.insertItemsAfterCurrent(items) }
    }
  }

  fun addToQueue(items: List<MediaItem>) {
    val isCasting = castConnectionHandler?.isCasting?.value == true
    val wasPlaying = player.playWhenReady
    val wasEmpty = player.mediaItemCount == 0
    Timber.d(
      "CastFlow.addToQueue: items=${items.size}, isCasting=$isCasting, playerItemCount=${player.mediaItemCount}",
    )

    if (wasEmpty && !isCasting) {
      player.setMediaItems(items)
      player.prepare()
      player.play()
      return
    }

    if (dataStore.get(PreventDuplicateTracksInQueueKey, true)) {
      val itemIds = items.map { it.mediaId }.toSet()
      val indicesToRemove = mutableListOf<Int>()
      val currentIndex = player.currentMediaItemIndex

      for (i in 0 until player.mediaItemCount) {
        if (i != currentIndex && player.getMediaItemAt(i).mediaId in itemIds) {
          indicesToRemove.add(i)
        }
      }

      indicesToRemove.sortedDescending().forEach { index -> player.removeMediaItem(index) }
    }

    pruneManualQueueUids()
    val before = snapshotTimelineUids().toHashSet()
    val timeline = player.currentTimeline
    val window = Timeline.Window()

    // Insert right after the last manually queued item ("Next in queue") so Add to Queue
    // ALWAYS plays before the remaining album/playlist/radio tracks — exact Spotify behavior.
    val insertIndex =
      if (player.shuffleModeEnabled) {
        player.mediaItemCount
      } else {
        var lastManualIdx = player.currentMediaItemIndex
        for (i in (player.currentMediaItemIndex + 1) until timeline.windowCount) {
          timeline.getWindow(i, window)
          if (window.uid in manualQueueUids) {
            lastManualIdx = i
          }
        }
        (lastManualIdx + 1).coerceIn(0, player.mediaItemCount)
      }

    player.addMediaItems(insertIndex, items)
    val newUids = snapshotTimelineUids().filterNot { it in before }
    if (player.shuffleModeEnabled) {
      rebuildShuffleOrderWithManualQueue(newUids, insertAtFront = false)
    } else {
      manualQueueUids.addAll(newUids)
    }
    publishManualQueueState()

    // Sync new items to Cast queue
    if (isCasting) {
      Timber.d("CastFlow.addToQueue: dispatching appendItemsToCastQueue to Cast")
      scope.launch { castConnectionHandler?.appendItemsToCastQueue(items) }
    }

    if (player.playbackState == STATE_IDLE) {
      player.prepare()
    }
    if (wasPlaying && !player.playWhenReady) {
      player.play()
    }
  }

  data class QueueInsertReceipt(val uids: List<Any>)

  fun playNextWithReceipt(items: List<MediaItem>): QueueInsertReceipt {
    val before = snapshotTimelineUids()
    playNext(items)
    val after = snapshotTimelineUids()
    return QueueInsertReceipt(after.filterNot { it in before })
  }

  fun addToQueueWithReceipt(items: List<MediaItem>): QueueInsertReceipt {
    val before = snapshotTimelineUids()
    addToQueue(items)
    val after = snapshotTimelineUids()
    return QueueInsertReceipt(after.filterNot { it in before })
  }

  fun undoQueueInsert(receipt: QueueInsertReceipt) {
    if (receipt.uids.isEmpty()) return
    val uidSet = receipt.uids.toSet()
    val timeline = player.currentTimeline
    if (timeline.isEmpty) return
    val window = Timeline.Window()
    val indicesToRemove = mutableListOf<Int>()
    for (i in 0 until timeline.windowCount) {
      timeline.getWindow(i, window)
      if (window.uid in uidSet) {
        indicesToRemove.add(i)
      }
    }
    indicesToRemove.sortedDescending().forEach { idx ->
      if (idx in 0 until player.mediaItemCount) {
        player.removeMediaItem(idx)
      }
    }
  }

  private fun snapshotTimelineUids(): Set<Any> {
    val timeline = player.currentTimeline
    if (timeline.isEmpty) return emptySet()
    val window = Timeline.Window()
    val out = HashSet<Any>(timeline.windowCount)
    for (i in 0 until timeline.windowCount) {
      timeline.getWindow(i, window)
      out.add(window.uid)
    }
    return out
  }

  fun toggleLibrary() {
    scope.launch {
      val songToToggle = currentSong.first()
      songToToggle?.let {
        val isInLibrary = it.song.inLibrary != null
        val token = if (isInLibrary) it.song.libraryRemoveToken else it.song.libraryAddToken

        token?.let { feedbackToken -> YouTube.feedback(listOf(feedbackToken)) }

        database.query { update(it.song.toggleLibrary()) }
        currentMediaMetadata.value = player.currentMetadata
      }
    }
  }

  private val likeMutex = kotlinx.coroutines.sync.Mutex()

  fun toggleLike() {
    scope.launch {
      likeMutex.withLock {
        val activeMeta =
          withContext(Dispatchers.Main.immediate) {
            (if (::player.isInitialized) player.currentMetadata else null) ?: currentMediaMetadata.value
          }
        val activeDuration =
          withContext(Dispatchers.Main.immediate) {
            if (::player.isInitialized && player.duration != C.TIME_UNSET) player.duration else 0L
          }
        val isPodcastCtx =
          activeQueue.value.playbackContext?.type ==
            echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PODCAST_SHOW
        val target =
          echo.music.iad1tya.save.classifyMediaTarget(
            metadata = activeMeta,
            durationMs = activeDuration,
            isPodcastQueueContext = isPodcastCtx,
          )
        when (target) {
          is echo.music.iad1tya.save.SaveTarget.PodcastEpisode -> {
            val currentlySaved =
              echo.music.iad1tya.utils.SavedEpisodesStore.isSavedStatic(this@MusicService, target.id)
            val nextSaved = !currentlySaved
            saveCoordinator.setEpisodeSaved(target, saved = nextSaved)
            updateWidgetUI(player.isPlaying || player.playWhenReady, overrideLiked = nextSaved)
          }
          is echo.music.iad1tya.save.SaveTarget.RadioStation -> {
            val fav =
              echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.toggleFavoriteById(target.mediaId)
            if (fav != null) {
              updateWidgetUI(player.isPlaying || player.playWhenReady, overrideLiked = fav)
            }
          }
          is echo.music.iad1tya.save.SaveTarget.Song -> {
            val existing = currentSong.first()?.takeIf { it.song.id == target.id }
            val nextLiked = !(existing?.song?.liked == true)
            // Instant optimistic push so Dynamic Island flips immediately even while paused!
            updateWidgetUI(player.isPlaying || player.playWhenReady, overrideLiked = nextLiked)
            val result = saveCoordinator.setSongLiked(target, nextLiked)
            if (result is echo.music.iad1tya.save.SaveResult.FailedRolledBack) {
              updateWidgetUI(player.isPlaying || player.playWhenReady, overrideLiked = !nextLiked)
            } else {
              if (nextLiked) {
                val isActiveRecommended =
                  target.id == currentMediaMetadata.value?.id &&
                    trackedWindowUid != null &&
                    trackedWindowUid in recommendedQueueUids
                if (isActiveRecommended) {
                  smartShuffleFeedbackStore.recordOutcome(accepted = true, weight = 1.5f)
                }
                if (dataStore.get(AutoDownloadOnLikeKey, false)) {
                  enqueueAutomaticDownload(target.id, target.title.orEmpty())
                }
              }
              currentMediaMetadata.value = player.currentMetadata
              if (!notificationDismissedByUser && !isSessionReleased) {
                updateNotification()
              }
            }
          }
          else -> {
            toggleLike(currentSong.first())
          }
        }
      }
    }
  }

  /** Likes or unlikes [songId], e.g. from an Android Auto browse action. */
  fun toggleLike(songId: String) {
    scope.launch {
      likeMutex.withLock {
        val existing = database.song(songId).first()
        val meta =
          existing?.let {
            echo.music.iad1tya.models.MediaMetadata(
              id = it.id,
              title = it.song.title,
              duration = it.song.duration,
              thumbnailUrl = it.song.thumbnailUrl,
              artists = it.artists.map { a -> echo.music.iad1tya.models.MediaMetadata.Artist(a.id, a.name) },
            )
          }
        val target =
          echo.music.iad1tya.save.classifyMediaTarget(
            metadata = meta,
            durationMs = (existing?.song?.duration ?: 0) * 1000L,
          )
        if (target is echo.music.iad1tya.save.SaveTarget.PodcastEpisode) {
          val curSaved =
            echo.music.iad1tya.utils.SavedEpisodesStore.isSavedStatic(this@MusicService, target.id)
          saveCoordinator.setEpisodeSaved(target, saved = !curSaved)
        } else if (existing != null) {
          saveCoordinator.setSongLiked(
            echo.music.iad1tya.save.SaveTarget.Song(
              id = existing.id,
              metadata = meta,
              title = existing.song.title,
              primaryArtist = existing.artists.firstOrNull()?.name,
            ),
            liked = !existing.song.liked,
          )
        }
      }
    }
  }

  private suspend fun toggleLike(songToToggle: echo.music.iad1tya.db.entities.Song?) {
    songToToggle?.let {
      val nextLiked = !it.song.liked
      updateWidgetUI(player.isPlaying || player.playWhenReady, overrideLiked = nextLiked)
      val res =
        saveCoordinator.setSongLiked(
          echo.music.iad1tya.save.SaveTarget.Song(
            id = it.id,
            title = it.song.title,
            primaryArtist = it.artists.firstOrNull()?.name,
          ),
          liked = nextLiked,
        )
      if (res is echo.music.iad1tya.save.SaveResult.FailedRolledBack) {
        updateWidgetUI(player.isPlaying || player.playWhenReady, overrideLiked = !nextLiked)
        return
      }
      if (nextLiked) {
        val isActiveRecommended =
          it.id == currentMediaMetadata.value?.id &&
            trackedWindowUid != null &&
            trackedWindowUid in recommendedQueueUids
        if (isActiveRecommended) {
          smartShuffleFeedbackStore.recordOutcome(accepted = true, weight = 1.5f)
        }
        if (dataStore.get(AutoDownloadOnLikeKey, false)) {
          enqueueAutomaticDownload(it.id, it.song.title)
        }
      }
      currentMediaMetadata.value = player.currentMetadata
      if (!notificationDismissedByUser && !isSessionReleased) {
        updateNotification()
      }
      updateWidgetUI(player.isPlaying || player.playWhenReady, overrideLiked = nextLiked)
    }
  }

  /**
   * Queues a frequently played song while the automatic-download collection is below its cap.
   * Manual downloads are neither counted nor removed; an already-downloaded song is left alone.
   */
  private suspend fun enqueueAutomaticDownload(songId: String, title: String): Boolean {
    if (!YOUTUBE_VIDEO_ID.matches(songId)) {
      Timber.tag(TAG).d("Skipping automatic download for non-YouTube media ID: $songId")
      return false
    }

    return autoDownloadMutex.withLock {
      val currentDownloads = downloadUtil.downloads.value
      val existingDownload = currentDownloads[songId]
      // Only a failed *automatic* download may be retried here. Any manual entry (even a failed
      // one) belongs to the user: re-adding it with automatic metadata would turn it into an
      // auto-download and count it toward the cap.
      val canRetryExisting =
        existingDownload != null &&
          existingDownload.state == androidx.media3.exoplayer.offline.Download.STATE_FAILED &&
          DownloadUtil.isAutomaticDownload(existingDownload)
      if (
        (existingDownload != null && !canRetryExisting) || songId in pendingAutoDownloads
      ) {
        return@withLock false
      }

      val limit = dataStore.get(AutoDownloadLimitKey, 25).coerceAtLeast(0)
      // Reservations not already in automaticDownloadCount, so overlapping entries count once:
      // a removing automatic entry is counted there and must not be counted again here.
      val pendingNotYetCounted =
        pendingAutoDownloads.count { pendingId ->
          val download = currentDownloads[pendingId]
          download == null ||
            download.state == androidx.media3.exoplayer.offline.Download.STATE_FAILED ||
            !DownloadUtil.isAutomaticDownload(download)
        }
      val currentAutoDownloads =
        DownloadUtil.automaticDownloadCount(currentDownloads) + pendingNotYetCounted
      if (limit != 0 && currentAutoDownloads >= limit) {
        Timber.tag(TAG).d("Auto-download limit reached ($limit); skipping $songId")
        return@withLock false
      }

      pendingAutoDownloads.add(songId)
      try {
        val downloadRequest =
          androidx.media3.exoplayer.offline.DownloadRequest.Builder(songId, songId.toUri())
            .setCustomCacheKey(songId)
            .setData(DownloadUtil.autoDownloadData(title))
            .build()
        androidx.media3.exoplayer.offline.DownloadService.sendAddDownload(
          this@MusicService,
          ExoDownloadService::class.java,
          downloadRequest,
          false
        )
      } catch (error: Exception) {
        pendingAutoDownloads.remove(songId)
        Timber.tag(TAG).w(error, "Could not queue auto-download for $songId")
        return@withLock false
      }

      // Release the reservation as soon as ExoPlayer's DownloadManager reports the request.
      // A retried FAILED entry is already present in the map, so wait for a newer Download
      // instance (DownloadManager publishes a fresh object for every state change) instead of
      // releasing the reservation on the stale failed entry.
      val isAcknowledged: (Map<String, androidx.media3.exoplayer.offline.Download>) -> Boolean =
        { downloads ->
          val download = downloads[songId]
          download != null &&
            download !== existingDownload &&
            download.state != androidx.media3.exoplayer.offline.Download.STATE_REMOVING
        }
      scope.launch {
        val acknowledged = withTimeoutOrNull(15_000) {
          downloadUtil.downloads.first { isAcknowledged(it) }
        }
        if (acknowledged == null) {
          Timber.tag(TAG).w("Auto-download acknowledgement timed out; retaining reservation for $songId")
          // Keep the reservation until a late acknowledgement or a removal/absence is observed.
          // The add request was sent successfully; absence now means the manager did not retain it.
          var requestWasObserved = true
          downloadUtil.downloads.first { downloads ->
            val current = downloads[songId]
            when {
              isAcknowledged(downloads) -> true
              current?.state == androidx.media3.exoplayer.offline.Download.STATE_REMOVING -> true
              current != null -> {
                if (current !== existingDownload) requestWasObserved = true
                false
              }
              else -> requestWasObserved
            }
          }
        }
        autoDownloadMutex.withLock { pendingAutoDownloads.remove(songId) }
      }
      true
    }
  }

  /**
   * Retries automatic downloads of liked songs that end in STATE_FAILED, without waiting for
   * another like toggle or for listen-based downloads. Each song gets at most
   * [maxLikedAutoDownloadRetries] retries per service lifetime, with exponential backoff, and every
   * retry goes through [enqueueAutomaticDownload] so the limit and pending-request guards apply.
   */
  private fun observeFailedLikedAutoDownloads() {
    scope.launch {
      combine(
        downloadUtil.downloads.map { downloads ->
          val failedIds = downloads.values
            .filter { it.state == androidx.media3.exoplayer.offline.Download.STATE_FAILED && DownloadUtil.isAutomaticDownload(it) }
            .map { it.request.id }
            .toSet()
          failedIds to DownloadUtil.automaticDownloadCount(downloads)
        }.distinctUntilChanged(),
        dataStore.data.map { preferences ->
          (preferences[AutoDownloadOnLikeKey] == true) to (preferences[AutoDownloadLimitKey] ?: 25)
        }.distinctUntilChanged(),
      ) { downloadState, settings ->
        Triple(downloadState.first, downloadState.second, settings)
      }
        .distinctUntilChanged()
        .collect { (failedIds, _, settings) ->
          val autoDownloadOnLike = settings.first
          if (failedIds.isEmpty() || !autoDownloadOnLike) return@collect
          failedIds.forEach { songId ->
            // One retry per song at a time; don't count an attempt while one is still pending.
            if (songId in pendingLikedAutoDownloadRetries) return@forEach
            val attempts = likedAutoDownloadRetryAttempts[songId] ?: 0
            if (attempts >= maxLikedAutoDownloadRetries) return@forEach
            val song = database.song(songId).first()?.song ?: return@forEach
            if (!song.liked) return@forEach
            pendingLikedAutoDownloadRetries.add(songId)
            scope.launch {
              try {
                delay(likedAutoDownloadRetryBaseDelayMs shl attempts)
                // Re-check after the wait: the song may have been unliked or deleted meanwhile,
                // and the user may have removed the failed download, which must not be recreated.
                val current = database.song(songId).first()?.song
                val download = downloadUtil.downloads.value[songId]
                if (
                  current != null &&
                    current.liked &&
                    download != null &&
                    download.state == androidx.media3.exoplayer.offline.Download.STATE_FAILED &&
                    DownloadUtil.isAutomaticDownload(download) &&
                    dataStore.get(AutoDownloadOnLikeKey, false)
                ) {
                  if (enqueueAutomaticDownload(songId, current.title)) {
                    likedAutoDownloadRetryAttempts[songId] = attempts + 1
                  }
                }
              } finally {
                // Runs on completion and cancellation, so later failures can retry again.
                pendingLikedAutoDownloadRetries.remove(songId)
              }
            }
          }
        }
    }
  }

  fun toggleStartRadio() {
    startRadioSeamlessly(jumpToFirst = true)
  }

  /**
   * While a rendered mix plays, the song being normalized is the outgoing one until the player's
   * audio of the next song has taken over in the output; there the mix sink moves to the next
   * song's level by itself, on the sample.
   */
  private class NormalizationHold(val outgoingId: String, val nextId: String)

  /** Held by the mix that is armed or playing; each mix lets go only of its own hold. */
  @Volatile private var normalizationHold: NormalizationHold? = null

  /** The latest [setupLoudnessEnhancer] call: an earlier one still reading its gain must not win. */
  private val loudnessSetup = java.util.concurrent.atomic.AtomicInteger()

  private fun releaseNormalizationHold(hold: NormalizationHold) {
    if (normalizationHold !== hold) return
    normalizationHold = null
    setupLoudnessEnhancer()
  }

  private fun setupLoudnessEnhancer() {
    val setup = loudnessSetup.incrementAndGet()
    val audioSessionId = player.audioSessionId

    if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) {
      Timber.tag(TAG)
        .w(
          "setupLoudnessEnhancer: invalid audioSessionId ($audioSessionId), cannot create effect yet",
        )
      return
    }

    scope.launch {
      try {
        // With a mix armed this still runs, for the outgoing song: a pause releases the effect, and
        // skipped here the song came back without normalization, then dropped when it was set again.
        fun songHeard(): String? =
          normalizationHold?.outgoingId?.takeIf { playerMixSinks[player]?.hasJoined != true }
            ?: player.currentMediaItem?.mediaId
        val currentMediaId = withContext(Dispatchers.Main) { songHeard() }

        val (normalizeAudio, loudnessPreset, bassWarmthEnabled) =
          withContext(Dispatchers.IO) {
            val prefs = dataStore.data.first()
            val norm = runCatching { prefs[AudioNormalizationKey] }.getOrNull() ?: true
            val preset =
              runCatching { prefs[echo.music.iad1tya.constants.AudioLoudnessPresetKey] }
                .getOrNull()
                .toEnum(echo.music.iad1tya.constants.AudioLoudnessPreset.LOUD)
            val bass =
              runCatching { prefs[echo.music.iad1tya.constants.BassWarmthHeadphonesKey] }
                .getOrNull() ?: true
            Triple(norm, preset, bass)
          }
        val onExternalOutput =
          bassWarmthEnabled && !hasCustomEqProfile && isExternalAudioOutputConnected()
        // Add +1.5 dB extra warmth/loudness push on headphones/Bluetooth (total +4.5 dB with LOUD)
        val presetOffsetMb = loudnessPreset.gainOffsetMb + if (onExternalOutput) 150 else 0

        if (currentMediaId != null) {
          val format =
            if (normalizeAudio) {
              withContext(Dispatchers.IO) { database.format(currentMediaId).first() }
            } else null

          Timber.tag(TAG).d(
            "Audio normalization enabled: $normalizeAudio, preset: $loudnessPreset, bassWarmth: $onExternalOutput",
          )
          Timber.tag(TAG)
            .d(
              "Format loudnessDb: ${format?.loudnessDb}, perceptualLoudnessDb: ${format?.perceptualLoudnessDb}",
            )

          val loudness =
            fallbackLoudnessCache[currentMediaId]
              ?: format?.loudnessDb
              ?: format?.perceptualLoudnessDb
          val isUntaggedFallback =
            loudness == null && isPlayingFromAddon(currentMediaId)

          withContext(Dispatchers.Main) {
            if (setup != loudnessSetup.get()) return@withContext
            // A mix handed over while the gain was read: it is the outgoing song's, and the sink
            // already plays the next one at its own.
            if (songHeard() != currentMediaId) return@withContext
            // True bidirectional normalization (-6 dB cut to +6 dB boost targeting -14 LUFS)
            // across ALL presets (including default LOUD) for Spotify-like consistency.
            val songGain =
              StreamReliabilityPolicy.computeNormalizedGainMb(
                loudnessDb = loudness,
                normalizeAudio = normalizeAudio,
                presetOffsetMb = presetOffsetMb,
                isUntaggedFallback = isUntaggedFallback,
              )
            // In the mix format the mix sink levels each song on its own samples, and the effect
            // only keeps what is the same for all of them (a louder preset): moved from one song's
            // gain to the next one's it landed off the join, heard as the volume going up and down.
            val mixSink = playerMixSinks[player]?.takeIf { it.isMixFormat }
            mixSink?.setSongGain(mixGain(songGain, presetOffsetMb))
            val clampedGain = if (mixSink != null) maxOf(0, presetOffsetMb) else songGain

            if (clampedGain != 0) {
              Timber.tag(TAG)
                .d(
                  "Calculated gain: $songGain mB (loudnessDb=$loudness, untaggedFallback=$isUntaggedFallback, preset=$presetOffsetMb)",
                )
              if (loudnessEnhancer == null) {
                try {
                  loudnessEnhancer = LoudnessEnhancer(audioSessionId)
                  Timber.tag(TAG).d("LoudnessEnhancer created for sessionId=$audioSessionId")
                } catch (e: Exception) {
                  reportException(e)
                  loudnessEnhancer = null
                }
              }
              try {
                loudnessEnhancer?.setTargetGain(clampedGain)
                loudnessEnhancer?.enabled = true
                Timber.tag(TAG).i("LoudnessEnhancer gain applied: $clampedGain mB")
              } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to apply loudness enhancement")
                reportException(e)
                releaseLoudnessEnhancer()
              }
            } else {
              Timber.tag(TAG).d("Target gain is 0 mB, releasing LoudnessEnhancer completely")
              releaseLoudnessEnhancer()
            }

            // Harman-inspired 5-band earbud EQ on headphones/Bluetooth only (OFF on speakers & when custom EQ is active)
            if (onExternalOutput) {
              try {
                if (earbudEqEffect == null) {
                  earbudEqEffect = android.media.audiofx.Equalizer(0, audioSessionId)
                }
                val eq = earbudEqEffect
                if (eq != null) {
                  val range = eq.bandLevelRange
                  val minMb = range.getOrNull(0)?.toInt() ?: -1500
                  val maxMb = range.getOrNull(1)?.toInt() ?: 1500
                  for (band in 0 until eq.numberOfBands.toInt()) {
                    val centerHz = eq.getCenterFreq(band.toShort()) / 1000
                    // Tight low-bass lift, slight 230 Hz mud cut, crisp vocal presence, gentle treble air
                    val targetMb =
                      when {
                        centerHz <= 90 -> 350     // +3.5 dB sub/low bass punch
                        centerHz <= 350 -> -150   // -1.5 dB mud cut so vocals breathe
                        centerHz <= 1400 -> 50    // +0.5 dB warm mids
                        centerHz <= 5500 -> 250   // +2.5 dB clear vocal presence
                        else -> 150               // +1.5 dB clean treble air
                      }
                    eq.setBandLevel(band.toShort(), targetMb.coerceIn(minMb, maxMb).toShort())
                  }
                  eq.enabled = true
                }
              } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Failed to apply earbud Equalizer")
                releaseEarbudEq()
              }
            } else {
              releaseEarbudEq()
            }
          }
        } else {
          withContext(Dispatchers.Main) {
            if (setup != loudnessSetup.get()) return@withContext
            Timber.tag(TAG)
              .d("setupLoudnessEnhancer: mediaId unavailable, releasing LoudnessEnhancer")
            releaseLoudnessEnhancer()
          }
        }
      } catch (e: Exception) {
        reportException(e)
        releaseLoudnessEnhancer()
      }
    }
  }

  private fun isExternalAudioOutputConnected(): Boolean =
    runCatching {
      val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
      am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { device ->
        when (device.type) {
          android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
          android.media.AudioDeviceInfo.TYPE_BLE_HEADSET,
          android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER,
          android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
          android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,
          android.media.AudioDeviceInfo.TYPE_USB_HEADSET,
          android.media.AudioDeviceInfo.TYPE_USB_DEVICE -> true
          else -> false
        }
      }
    }.getOrDefault(false)

  private fun releaseEarbudEq() {
    try {
      earbudEqEffect?.release()
    } catch (_: Exception) {
    } finally {
      earbudEqEffect = null
    }
  }

  private fun releaseLoudnessEnhancer() {
    try {
      loudnessEnhancer?.release()
      Timber.tag(TAG).d("LoudnessEnhancer released")
    } catch (e: Exception) {
      reportException(e)
      Timber.tag(TAG).e(e, "Error releasing LoudnessEnhancer: ${e.message}")
    } finally {
      loudnessEnhancer = null
    }
    releaseEarbudEq()
  }

  private fun openAudioEffectSession() {
    if (isAudioEffectSessionOpened) return
    isAudioEffectSessionOpened = true
    setupLoudnessEnhancer()
    sendBroadcast(
      Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
      },
    )
  }

  private fun closeAudioEffectSession() {
    if (!isAudioEffectSessionOpened) return
    isAudioEffectSessionOpened = false
    releaseLoudnessEnhancer()
    sendBroadcast(
      Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
      },
    )
  }

  private var previousMediaItemIndex = C.INDEX_UNSET

  val flacUpgradedMediaIdFlow = MutableStateFlow<String?>(null)
  private val _activeAddonMediaId = MutableStateFlow<String?>(null)
  val activeAddonMediaId: StateFlow<String?> = _activeAddonMediaId.asStateFlow()
  private val _sourceOverrideVersion = MutableStateFlow(0)
  val sourceOverrideVersion: StateFlow<Int> = _sourceOverrideVersion.asStateFlow()
  private val _liveStreamTitle = MutableStateFlow<String?>(null)
  val liveStreamTitle: StateFlow<String?> = _liveStreamTitle.asStateFlow()

  override fun onMetadata(metadata: androidx.media3.common.Metadata) {
    val currentId = player.currentMediaItem?.mediaId ?: return
    if (!currentId.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX)) return
    for (i in 0 until metadata.length()) {
      val entry = metadata.get(i)
      if (entry is androidx.media3.extractor.metadata.icy.IcyInfo) {
        val rawTitle = entry.title?.trim()?.takeIf { it.isNotBlank() }
        if (rawTitle != null && !rawTitle.equals(_liveStreamTitle.value, ignoreCase = true)) {
          _liveStreamTitle.value = rawTitle
        }
      }
    }
  }

  private fun syncActiveAddonState(mediaId: String?) {
    if (mediaId.isNullOrBlank() || !hasYouTubeFallback(mediaId)) {
      _activeAddonMediaId.value = null
      return
    }
    _activeAddonMediaId.value = if (isPlayingFromAddon(mediaId)) mediaId else null
  }

  override fun onMediaItemTransition(
    mediaItem: MediaItem?,
    reason: Int,
  ) {
    updateBuffererPlayerSnapshot()
    retryCarArtwork(mediaItem)
    progressiveBufferer.cancel()
    transientIoRetryCount = 0
    transientIoRetryJob?.cancel()
    bufferingWatchdogJob?.cancel()
    bufferingWatchdogJob = null
    bufferingWatchdogFiredForMediaId = null
    lastRebufferStartedAtMs = 0L
    watchdogError.value = null
    // Protect active playing track + N+1 prefetch from LRU eviction while playing.
    echo.music.iad1tya.di.AppModule.playerCacheEvictor?.let { evictor ->
      val nextId =
        runCatching {
          val nextIdx = player.nextMediaItemIndex
          if (nextIdx != C.INDEX_UNSET) player.getMediaItemAt(nextIdx).mediaId else null
        }.getOrNull()
      evictor.protectedActiveKeys = setOfNotNull(mediaItem?.mediaId, nextId)
    }
    populatePodcastUpNextIfEligible()
    refreshQueueMetadataSnapshot()
    if (!isAudioDucked && crossfadeJob?.isActive != true && skipFadeJob?.isActive != true) {
      cancelVolumeRampAndRestore()
    }
    // Our own Next/Previous skips (runWithSkipFade) handle their fade themselves. The mix's move to
    // the song already heard is no skip: faded as one, the volume went to 0 and back up over half a
    // second right at the end of every blend.
    if (!inOwnSkip && !mixHandingOver) {
      val skipPending = pendingSkip != null && skipFadeJob?.isActive == true
      when (reason) {
        Player.MEDIA_ITEM_TRANSITION_REASON_SEEK,
        Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED -> {
          if (skipPending) {
            // The user picked another song while a skip was fading out: drop that pending skip
            // so the chosen song plays instead of being skipped past.
            pendingSkip = null
            fadeInAfterSkip()
          } else if (
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK && isManualSkipFadeEnabled()
          ) {
            // A manual jump (e.g. tapping a song in the queue) gets its own wait and full fade-in,
            // even if an earlier fade-in is still running.
            fadeInAfterSkip()
          }
        }
        else -> {
          if (
            skipPending &&
              skipFadePendingNext &&
              player.currentMediaItemIndex == skipFadePendingTarget
          ) {
            // The song ended on its own during the fade-out and already reached the song Next was
            // heading to: running the pending Next now would skip one more.
            pendingSkip = null
            fadeInAfterSkip()
          }
        }
      }
    }
    cutoffGuard.onTrackChanged(mediaItem?.mediaId)
    syncActiveAddonState(mediaItem?.mediaId)
    _liveStreamTitle.value = null
    mediaItem?.mediaId?.takeIf { it.isNotBlank() }?.let { id ->
      if (sessionPlayedMediaIds.size > 500) {
        val oldest = sessionPlayedMediaIds.firstOrNull()
        if (oldest != null) sessionPlayedMediaIds.remove(oldest)
      }
      sessionPlayedMediaIds.add(id)
    }
    resetInstantSilenceSkip()
    if (automixEnabled) {
      analyzeUpcomingTracks()
      // The plan shown belongs to the song that just ended: its mix time means nothing on this
      // one (the player showed 4:19 while the overlay still said "mix @ 5:48" of the previous
      // song). The next plan fills it again; the last transition's verdict stays.
      automixDebugInfo.value =
        automixDebugInfo.value?.copy(
          status = "planning…",
          triggerTimeMs = null,
          incomingStartMs = null,
          tempoRatio = null,
          phaseErrorMs = null,
          outBpm = null,
          outConfidence = null,
          outMixOutMs = null,
          inBpm = null,
          inConfidence = null,
          inMixInMs = null,
        )
    }
    val prevItem = trackedMediaItem
    if (mediaItem != null && mediaItem.mediaId == reloadingMediaId && prevItem?.mediaId == mediaItem.mediaId) {
      // The same song reloaded from another source (the addon failing over to YouTube): keep its play
      // tracking, only its reader changed.
      reloadingMediaId = null
      trackedMediaItem = mediaItem
    trackedWindowUid =
      if (
        mediaItem != null &&
        player.currentMediaItemIndex in 0 until player.currentTimeline.windowCount
      ) {
        player.currentTimeline.getWindow(player.currentMediaItemIndex, Timeline.Window()).uid
      } else null
      lastPlaybackJumpAtMs = System.currentTimeMillis()
      readySinceJump = false
      return
    }
    forgetMixSkip()
    resumePodcastPosition(mediaItem, prevItem, reason)
    applyEpisodeSpeed()
    if (prevItem != null) {
      if (trackedPlayStartTs > 0L) {
        trackedAccumulatedPlayMs += (System.currentTimeMillis() - trackedPlayStartTs)
        trackedPlayStartTs = 0L
      }
      val durationMs =
        if (trackedDurationMs > 0L) trackedDurationMs
        else (prevItem.metadata?.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L)
      val wasAutoTransition = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
      val wasFlowBrowse =
        currentQueue is MusicFlowQueue &&
          trackedAccumulatedPlayMs < MusicFlowQueue.BROWSE_SKIP_THRESHOLD_MS
      val skipTier =
        echo.music.iad1tya.generate.classifySkipTier(
          listenedMs = trackedAccumulatedPlayMs,
          durationMs = durationMs,
          wasAutoTransition = wasAutoTransition,
        )

      if (!wasFlowBrowse && trackedAccumulatedPlayMs > 0L) {
        val prevMeta = prevItem.metadata
        val title = prevMeta?.title ?: prevItem.mediaMetadata.title?.toString().orEmpty()
        val artist =
          prevMeta?.artists?.joinToString(", ") { it.name }
            ?: prevItem.mediaMetadata.artist?.toString().orEmpty()
        val artworkUrl = prevMeta?.thumbnailUrl ?: prevItem.mediaMetadata.artworkUri?.toString()
        val videoId = prevItem.mediaId
        val listenedSnapshot = trackedAccumulatedPlayMs
        val prevWasRecommended =
          trackedWindowUid != null && trackedWindowUid in recommendedQueueUids
        when (skipTier) {
          echo.music.iad1tya.generate.SkipTier.EARLY_SKIP -> {
            if (prevWasRecommended) {
              smartShuffleFeedbackStore.recordOutcome(accepted = false, weight = 1.0f)
            }
            val trackKey = echo.music.iad1tya.generate.trackKeyOf(title, artist)
            val leadArtist = artist.substringBefore(",").trim().lowercase()
            sessionSkipPenalties[trackKey] =
              (sessionSkipPenalties[trackKey] ?: 0f) +
                echo.music.iad1tya.generate.SESSION_EARLY_SKIP_TRACK_PENALTY
            if (leadArtist.isNotBlank()) {
              val artistKey = "artist:$leadArtist"
              sessionSkipPenalties[artistKey] =
                (sessionSkipPenalties[artistKey] ?: 0f) +
                  echo.music.iad1tya.generate.SESSION_EARLY_SKIP_ARTIST_PENALTY
            }
            scope.launch(Dispatchers.IO) {
              songPlayStatsRepository.recordSkip(
                title = title,
                artist = artist,
                videoId = videoId,
                artworkUrl = artworkUrl,
                listenedMs = listenedSnapshot,
              )
            }
          }
          echo.music.iad1tya.generate.SkipTier.MID_SKIP_COUNTED -> {
            if (prevWasRecommended) {
              smartShuffleFeedbackStore.recordOutcome(accepted = false, weight = 0.5f)
            }
            scope.launch(Dispatchers.IO) {
              songPlayStatsRepository.recordSkip(
                title = title,
                artist = artist,
                videoId = videoId,
                artworkUrl = artworkUrl,
                listenedMs = listenedSnapshot,
              )
            }
          }
          echo.music.iad1tya.generate.SkipTier.MID_SKIP_SOFT -> {
            scope.launch(Dispatchers.IO) {
              songPlayStatsRepository.recordListenedMs(
                title = title,
                artist = artist,
                videoId = videoId,
                artworkUrl = artworkUrl,
                listenedMs = listenedSnapshot,
                completed = false,
              )
            }
          }
          echo.music.iad1tya.generate.SkipTier.NO_SKIP -> {
            if (prevWasRecommended && trackedAccumulatedPlayMs >= 20_000L) {
              smartShuffleFeedbackStore.recordOutcome(accepted = true, weight = 1.0f)
            }
          }
        }
      }
      if (smartShuffleEnabledFlow.value) {
        maybePrefetchSmartShuffleTail()
      }
    }

    trackedMediaItem = mediaItem
    trackedWindowUid =
      if (
        mediaItem != null &&
        player.currentMediaItemIndex in 0 until player.currentTimeline.windowCount
      ) {
        player.currentTimeline.getWindow(player.currentMediaItemIndex, Timeline.Window()).uid
      } else null
    lastPlaybackJumpAtMs = System.currentTimeMillis()
    readySinceJump = false
    trackedDurationMs =
      player.duration.takeIf { it > 0 && it != C.TIME_UNSET }
        ?: (mediaItem?.metadata?.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L)
    trackedAccumulatedPlayMs = 0L
    trackedPlayStartTs = if (player.isPlaying) System.currentTimeMillis() else 0L
    // Stale plan belongs to the previous track; planner re-arms when the new one is READY.
    if (!isCrossfading.value) automixDebugInfo.value = null
    prepareAutomixForCurrentPair()

    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
      if (
        player.repeatMode == REPEAT_MODE_ONE &&
          previousMediaItemIndex != C.INDEX_UNSET &&
          previousMediaItemIndex != player.currentMediaItemIndex
      ) {

        player.seekTo(previousMediaItemIndex, 0)
      }
    }
    previousMediaItemIndex = player.currentMediaItemIndex

    lastPlaybackSpeed = -1.0f

    preloadUpcomingItems()
    setupLoudnessEnhancer()

    discordUpdateJob?.cancel()

    scrobbleManager?.onSongStop()
    checkAndSubmitListenBrainzFinished()

    if (player.playWhenReady && player.playbackState == Player.STATE_READY) {
      val canonicalDur = (player.currentMetadata?.duration ?: 0) * 1000L
      val safeDur = if (canonicalDur > 0L) canonicalDur else player.duration
      scrobbleManager?.onSongStart(player.currentMetadata, duration = safeDur)
      player.currentMediaItem?.mediaId?.let { mediaId ->
        if (listenBrainzCurrentMediaId != mediaId) {
          listenBrainzCurrentMediaId = mediaId
          listenBrainzCurrentStartTs = System.currentTimeMillis()
        }
        checkAndSubmitListenBrainzPlayingNow(mediaId)
      }
    }

    if (
      castConnectionHandler?.isCasting?.value == true &&
        castConnectionHandler?.isSyncingFromCast != true &&
        mediaItem != null
    ) {
      val metadata = mediaItem.metadata
      if (metadata != null) {
        Timber.d("CastFlow.onMediaItemTransition: mediaId=${metadata.id}, reason=$reason")
        val navigated = castConnectionHandler?.navigateToMediaIfInQueue(metadata.id) ?: false
        Timber.d("CastFlow.onMediaItemTransition: navigated=$navigated")
        if (!navigated) {
          Timber.d("CastFlow.onMediaItemTransition: item not in Cast queue, calling loadMedia")
          castConnectionHandler?.loadMedia(metadata)
        }
      }
    }

    val hasPendingSongs =
      (currentQueue as? YouTubePlaylistQueue)?.hasPendingSongs() == true ||
        (currentQueue as? SpotifyQueue)?.hasPendingSongs() == true
    if (
      reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT &&
        player.mediaItemCount - player.currentMediaItemIndex <= 5 &&
        currentQueue.hasNextPage() &&
        (hasPendingSongs ||
          (dataStore.get(AutoLoadMoreKey, true) &&
            player.repeatMode != REPEAT_MODE_ALL)) &&
        // A page already on its way for this queue is kept: cancelling it could
        // drop songs the queue has already handed out.
        !(loadMoreJob?.isActive == true && loadMoreQueue === currentQueue)
    ) {
      loadMoreJob?.cancel()
      val queueAtStart = currentQueue
      val startGeneration = queueGeneration
      loadMoreQueue = queueAtStart
      loadMoreJob =
        scope.launch(SilentHandler) {
          val mediaItems =
            withContext(Dispatchers.IO) {
              queueAtStart
                .nextPage()
                .filterExplicit(dataStore.get(HideExplicitKey, false))
                .filterVideoSongs(
                  dataStore.get(HideVideoSongsKey, false) ||
                    dataStore.get(echo.music.iad1tya.constants.DataSaverEnabledKey, false),
                )
            }
          if (
            isActive &&
              player.playbackState != STATE_IDLE &&
              mediaItems.isNotEmpty() &&
              queueGeneration == startGeneration &&
              currentQueue === queueAtStart &&
              currentQueue != EmptyQueue
          ) {
            player.addMediaItems(mediaItems)
            if (player.shuffleModeEnabled) {
              val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
              applyShuffleOrder(
                player.currentMediaItemIndex,
                player.mediaItemCount,
                shufflePlaylistFirst,
              )
            }
          }
        }
    }

    if (isCurrentEpisode) {
      queueNextEpisodeIfLast()
    } else
    // Queues without further pages (most of those started from Android Auto are
    // fixed lists) used to simply run out: continue them with related songs.
    // Active Spotify playlist queues must not be overridden by YouTube radio recommendations.
    if (
      dataStore.get(AutoLoadMoreKey, true) &&
        reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT &&
        player.repeatMode == REPEAT_MODE_OFF &&
        currentQueue !is SpotifyQueue &&
        !queueStatusPending &&
        !currentQueue.hasNextPage() &&
        remainingInPlayOrder(QUEUE_EXTEND_THRESHOLD + 1) <= QUEUE_EXTEND_THRESHOLD
    ) {
      extendQueueWithRelated()
    }

    if (dataStore.get(PersistentQueueKey, true)) {
      saveQueueToDisk()
    }

    prefetchQueueArtwork()
  }

  /**
   * Android Auto also loads the cover URI itself, through the artwork provider, which keeps its own
   * file cache. Filling it ahead of the transition keeps those loads instant: when tracks are
   * skipped quickly, slow loads finishing out of order made the car show a previous track's cover.
   */
  private fun warmProviderArtwork(artworkUri: android.net.Uri?) {
    // Only Android Auto reads that cache: no network or disk work without a car.
    if (!isCarConnected()) return
    val url = artworkUri?.toString()?.takeIf { it.startsWith("http") } ?: return
    scope.launch(Dispatchers.IO) {
      echo.music.iad1tya.utils.AutomotiveArtwork.artworkFile(this@MusicService, url)
    }
  }

  /**
   * With a car connected, the new song's cover fetched into the car's cache, then offered to it again
   * (see [SessionArtworkPlayer.retryArtwork]): the cockpit's request may have come before it was there.
   */
  private fun retryCarArtwork(mediaItem: MediaItem?) {
    if (!isCarConnected()) return
    val id = mediaItem?.mediaId ?: return
    val url = mediaItem.mediaMetadata.artworkUri?.toString()?.takeIf { it.startsWith("http") } ?: return
    scope.launch {
      val cached = withContext(Dispatchers.IO) { echo.music.iad1tya.utils.AutomotiveArtwork.artworkFile(this@MusicService, url) } != null
      // Still the song playing, with its cover in the cache: once more, a moment after the car's first try.
      if (!cached || player.currentMediaItem?.mediaId != id) return@launch
      delay(1_500)
      if (player.currentMediaItem?.mediaId == id) (mediaSession.player as? SessionArtworkPlayer)?.retryArtwork()
    }
  }

  /** Items after the current one in play order (shuffle aware), counting up to [limit]. */
  private fun remainingInPlayOrder(limit: Int): Int {
    val timeline = player.currentTimeline
    var index = player.currentMediaItemIndex
    if (timeline.isEmpty || index == C.INDEX_UNSET) return 0
    var count = 0
    while (count < limit) {
      index = timeline.getNextWindowIndex(index, REPEAT_MODE_OFF, player.shuffleModeEnabled)
      if (index == C.INDEX_UNSET) break
      count++
    }
    return count
  }

  private var extendingQueue = false

  /**
   * Appends songs related to the last queued one and makes that radio the current queue, so the
   * regular load-more keeps extending it afterwards.
   */
  private fun extendQueueWithRelated() {
    // Pause at end of the queue asks to stop there, not to continue it.
    // Also, active Spotify playlist queues must not be overridden by YouTube radio recommendations.
    if (
      extendingQueue ||
        player.mediaItemCount == 0 ||
        pauseAtEndOwner != null ||
        currentQueue is SpotifyQueue
    )
      return
    val seed = player.getMediaItemAt(player.mediaItemCount - 1)
    // A radio from an episode is music; episodes are followed by queueNextEpisode.
    if (
      seed.metadata?.musicVideoType ==
        com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs
          .WatchEndpointMusicConfig
          .MUSIC_VIDEO_TYPE_PODCAST_EPISODE
    )
      return
    // Restored episodes can lose their type but keep their progress.
    if (PodcastProgress.get(seed.mediaId) != null) return
    val seedId = seed.mediaId
    // The radio needs a YouTube video id; local, addon and cloud songs have none.
    if (!YOUTUBE_VIDEO_ID.matches(seedId)) return
    extendingQueue = true
    val startGeneration = queueGeneration
    val queueAtStart = currentQueue
    scope.launch(SilentHandler) {
      try {
        val radioQueue = YouTubeQueue(endpoint = WatchEndpoint(videoId = seedId))
        val items =
          withContext(Dispatchers.IO) {
            radioQueue
              .getInitialStatus()
              .filterExplicit(dataStore.get(HideExplicitKey, false))
              .filterVideoSongs(
                dataStore.get(HideVideoSongsKey, false) ||
                  dataStore.get(echo.music.iad1tya.constants.DataSaverEnabledKey, false),
              )
              .items
          }
        if (
          queueGeneration != startGeneration ||
            currentQueue !== queueAtStart ||
            player.playbackState == STATE_IDLE
        )
          return@launch
        val queued =
          (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }.toHashSet()
        val newItems = items.filter { it.mediaId !in queued }
        if (newItems.isEmpty()) return@launch
        player.addMediaItems(newItems)
        continueQueueAs(radioQueue)
        if (player.shuffleModeEnabled) {
          applyShuffleOrder(
            player.currentMediaItemIndex,
            player.mediaItemCount,
            dataStore.get(ShufflePlaylistFirstKey, false),
          )
        }
      } finally {
        extendingQueue = false
      }
    }
  }

  /**
   * Warms the session artwork cache for the current item and the next ones.
   *
   * Media3 sends the car the metadata of a new track immediately; the cover is part of that first
   * update only if [sessionBitmapLoader] can return it synchronously. The instrument cluster often
   * ignores the follow-up update that adds the cover, so having it ready before the transition is
   * what makes it appear there consistently.
   */
  /**
   * Loads [artworkUri] before playback starts. The first metadata update for a new queue goes out
   * at once, and without a cached cover it has no bitmap: the car's thumbnail then stayed empty
   * even after the head unit loaded the cover. Bounded, so playback never waits long.
   */
  internal suspend fun warmArtwork(artworkUri: android.net.Uri?) {
    if (artworkUri == null) return
    warmProviderArtwork(artworkUri)
    withTimeoutOrNull(ARTWORK_WARM_TIMEOUT_MS) {
      runCatching { sessionBitmapLoader.loadBitmap(artworkUri).await() }
    }
  }

  private fun prefetchQueueArtwork() {
    if (!::player.isInitialized) return
    val timeline = player.currentTimeline
    var index = player.currentMediaItemIndex
    if (timeline.isEmpty || index == C.INDEX_UNSET) return
    repeat(ARTWORK_PREFETCH_COUNT + 1) {
      if (index == C.INDEX_UNSET || index >= player.mediaItemCount) return
      val artworkUri = player.getMediaItemAt(index).mediaMetadata.artworkUri
      sessionBitmapLoader.prefetch(artworkUri)
      warmProviderArtwork(artworkUri)
      index = timeline.getNextWindowIndex(index, player.repeatMode, player.shuffleModeEnabled)
    }
  }

  override fun onPlaybackStateChanged(
    @Player.State playbackState: Int,
  ) {
    updateBuffererPlayerSnapshot()
    noteAddonStall(playbackState)
    if (playbackState == Player.STATE_READY) {
      if (lastRebufferStartedAtMs > 0L) {
        val dur = (android.os.SystemClock.elapsedRealtime() - lastRebufferStartedAtMs).coerceAtLeast(0L)
        if (dur >= 250L) echo.music.iad1tya.playback.StreamingTelemetry.recordRebuffer(dur)
        lastRebufferStartedAtMs = 0L
      }
      transientIoRetryCount = 0
      bufferingWatchdogJob?.cancel()
      bufferingWatchdogJob = null
      bufferingWatchdogFiredForMediaId = null
      watchdogError.value = null
      val safeBufferedAhead = (player.bufferedPosition - player.currentPosition).coerceAtLeast(0L)
      cachedBufferedAheadMs = safeBufferedAhead
      cachedAudioBitrateKbps = ((player.audioFormat?.bitrate ?: 160_000) / 1000).coerceAtLeast(64)
      echo.music.iad1tya.playback.StreamingTelemetry.setBufferAheadMs(safeBufferedAhead)
      startProgressiveBufferingForActiveTrack()
    } else if (playbackState == Player.STATE_BUFFERING && player.playWhenReady) {
      if (lastRebufferStartedAtMs == 0L) {
        lastRebufferStartedAtMs = android.os.SystemClock.elapsedRealtime()
      }
      val activeId = player.currentMediaItem?.mediaId
      if (
        activeId != null &&
          !activeId.isLocalMediaId() &&
          bufferingWatchdogJob?.isActive != true
      ) {
        bufferingWatchdogJob =
          scope.launch(Dispatchers.Main) {
            delay(12_000L)
            if (
              !playerInitialized.value ||
                player.playbackState != Player.STATE_BUFFERING ||
                !player.playWhenReady ||
                player.currentMediaItem?.mediaId != activeId
            ) {
              return@launch
            }
            val offlineNow =
              echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value ||
                !connectivityObserver.isCurrentlyConnected()
            if (offlineNow) {
              // Hold gracefully and resume automatically when connectivity returns (never kill tunnel listeners).
              waitingForNetworkConnection.value = true
              Timber.tag(TAG).i("Buffering offline on $activeId — holding for automatic resume")
              return@launch
            }
            if (bufferingWatchdogFiredForMediaId == activeId) {
              bufferingWatchdogFiredForMediaId = null
              if (!connectivityObserver.isCurrentlyConnected()) {
                waitingForNetworkConnection.value = true
                return@launch
              }
              Timber.tag(TAG).e("Buffering stalled twice (>24s total) on $activeId; surfacing error")
              val timeoutErr =
                PlaybackException(
                  "Stream timed out after 24s. Tap Retry or switch source.",
                  null,
                  PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                )
              watchdogError.value = timeoutErr
              echo.music.iad1tya.utils.SilentFailureReporter.reportNonFatal(
                context = this@MusicService,
                throwable = timeoutErr,
                category = echo.music.iad1tya.utils.DiagnosticCategory.TIMEOUT,
                summary = "Playback buffering watchdog timed out after 24s",
              )
              player.playWhenReady = false
              player.pause()
              return@launch
            }
            bufferingWatchdogFiredForMediaId = activeId
            if (isPlayingFromAddon(activeId) && hasYouTubeFallback(activeId)) {
              Timber.tag(TAG).w("Buffering stalled >12s on addon stream $activeId; falling back to YouTube")
              fallBackToYouTube(activeId, paced = false, dropCache = false)
            } else {
              Timber.tag(TAG).w("Buffering stalled >12s on $activeId; refreshing stream URL at exact ms")
              invalidateSongUrls(activeId)
              YTPlayerUtils.forceRefreshForVideo(activeId)
              val idx = player.currentMediaItemIndex
              val pos = player.currentPosition.coerceAtLeast(0L)
              if (idx != C.INDEX_UNSET) {
                player.seekTo(idx, pos)
                player.prepare()
                if (player.playWhenReady) player.play()
              }
            }
          }
      }
    } else if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
      lastRebufferStartedAtMs = 0L
      cachedBufferedAheadMs = 0L
      bufferingWatchdogJob?.cancel()
      bufferingWatchdogJob = null
      if (playbackState == Player.STATE_ENDED) watchdogError.value = null
    }

    if (playbackState == Player.STATE_ENDED) {
      // The queue ran out: no transition will tell the last episode is done.
      savePodcastPosition()
      val isCasting = castConnectionHandler?.isCasting?.value == true
      val isSleepTimerStopping = ::sleepTimer.isInitialized && sleepTimer.pauseWhenSongEnd
      val currentItem = player.currentMediaItem
      val canonicalDurationMs = (currentItem?.metadata?.duration ?: 0) * 1000L
      val currentPos = player.currentPosition
      val playerDur = player.duration

      val decision =
        if (!isCasting && !isSleepTimerStopping) {
          cutoffGuard.verifyTrackCompletion(
            currentPositionMs = currentPos,
            canonicalDurationMs = canonicalDurationMs,
            playerDurationMs = playerDur,
          )
        } else {
          CutoffDecision.AllowEnd
        }

      if (decision is CutoffDecision.RecoverPrematureCutoff) {
        Timber.tag(TAG)
          .w(
            "Premature cutoff detected for ${currentItem?.mediaId}: pos=$currentPos ms, canonical=$canonicalDurationMs ms (retry #${decision.retryAttempt}). Recovering...",
          )
        val shouldPlay = player.playWhenReady
        player.seekTo(decision.resumePositionMs)
        player.prepare()
        if (player.playWhenReady) {
          player.play()
        }
        if (shouldPlay) {
          player.play()
        }
        return
      }

      if (player.repeatMode == REPEAT_MODE_ALL && player.mediaItemCount > 0) {
        player.seekTo(0, 0)
        player.prepare()
        if (player.playWhenReady) {
          player.play()
        }
        player.play()
      }
    }

    if (dataStore.get(PersistentQueueKey, true) && !isSilenceSkipping) {
      saveQueueToDisk()
    }

    if (playbackState == Player.STATE_READY) {
      consecutivePlaybackErr = 0
      retryCount = 0
      waitingForNetworkConnection.value = false
      retryJob?.cancel()

      player.currentMediaItem?.mediaId?.let { mediaId ->
        resetRetryCount(mediaId)
        Timber.tag(TAG).d("Playback successful for $mediaId, reset retry count")
      }
      scheduleCrossfade()
      prepareAutomixForCurrentPair()
    }

    if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
      scrobbleManager?.onSongStop()
      checkAndSubmitListenBrainzFinished()
    }
  }

  override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
    updateBuffererPlayerSnapshot()
    if (playWhenReady) {
      notificationDismissedByUser = false
    }
    playerMixSinks[player]?.pausedByUser = !playWhenReady
    pauseAnalysisWhileIdle(playWhenReady)
    if (!playWhenReady) {
      bufferingWatchdogJob?.cancel()
      bufferingWatchdogJob = null
      savePodcastPosition()
      persistActivePodcastSnapshot(force = true)
      reportEpisodeProgress(paused = true)
    }

    if (playWhenReady && castConnectionHandler?.isCasting?.value == true) {
      player.pause()
      return
    }

    if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
      if (playWhenReady) {
        isPausedByVolumeMute = false
        wasPlayingBeforeInAppPreview = false
      } else {
        wasPlayingBeforeAudioFocusLoss = false
        wasPlayingBeforeInAppPreview = false
      }

      if (!playWhenReady && !isPausedByVolumeMute) {
        wasPlayingBeforeVolumeMute = false
      }
    }

    if (playWhenReady) {
      setupLoudnessEnhancer()
    }
  }

  override fun onEvents(
    player: Player,
    events: Player.Events,
  ) {
    screenOffVolumeKeyController?.update(
      playWhenReady = player.playWhenReady,
      playbackState = player.playbackState,
      refreshPriority = events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION),
    )
    if (
      events.containsAny(
        Player.EVENT_PLAYBACK_STATE_CHANGED,
        Player.EVENT_PLAY_WHEN_READY_CHANGED,
        Player.EVENT_MEDIA_ITEM_TRANSITION,
        EVENT_TIMELINE_CHANGED,
        EVENT_POSITION_DISCONTINUITY,
      )
    ) {
      prepareAutomixForCurrentPair()
      scheduleCrossfade()
      val isBufferingOrReady =
        player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_READY
      if (isBufferingOrReady && player.playWhenReady) {
        val focusGranted = requestAudioFocus()
        if (focusGranted) {
          openAudioEffectSession()
        } else {
          // Enforce focus result: never play on top of an active call or exclusive audio app.
          // Preserve resume intent ONLY when Android granted delayed focus (call/voice note ends).
          if (lastAudioFocusRequestResult == AudioManager.AUDIOFOCUS_REQUEST_DELAYED) {
            wasPlayingBeforeAudioFocusLoss = true
          }
          player.pause()
        }
      } else {
        closeAudioEffectSession()
      }
    }
    if (
      events.containsAny(
        EVENT_TIMELINE_CHANGED,
        EVENT_POSITION_DISCONTINUITY,
        Player.EVENT_MEDIA_ITEM_TRANSITION,
      )
    ) {
      updateBuffererPlayerSnapshot()
      currentMediaMetadata.value = player.currentMetadata
    }

    if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
      updateWidgetUI(player.isPlaying)
    }

    if (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED)) {
      _isPlayingState.value = player.isPlaying
      updateWidgetUI(player.isPlaying)
      if (player.isPlaying) {
        startWidgetUpdates()
        acquireWifiLock()
      } else {
        stopWidgetUpdates()
        releaseWifiLock()
      }
      if (
        !player.isPlaying &&
          !events.containsAny(
            Player.EVENT_POSITION_DISCONTINUITY,
            Player.EVENT_MEDIA_ITEM_TRANSITION,
          )
      ) {
        scope.launch { DiscordPresenceManager.stop() }
      }
    }

    if (
      events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED) &&
        player.isPlaying
    ) {
      val mediaId = player.currentMetadata?.id
      if (mediaId != null) {
        scope.launch { database.song(mediaId).first()?.let { song -> ensurePresenceManager() } }
      }
    }

    if (events.containsAny(Player.EVENT_PLAYBACK_STATE_CHANGED)) {
      if (
        player.playbackState == Player.STATE_READY &&
          trackedDurationMs <= 0L &&
          player.duration > 0 &&
          player.duration != C.TIME_UNSET
      ) {
        trackedDurationMs = player.duration
      }
    }

    if (
      events.containsAny(
        Player.EVENT_IS_PLAYING_CHANGED,
        Player.EVENT_PLAYBACK_STATE_CHANGED,
        Player.EVENT_MEDIA_ITEM_TRANSITION,
      )
    ) {
      val canonicalDur = (player.currentMetadata?.duration ?: 0) * 1000L
      val safeDur = if (canonicalDur > 0L) canonicalDur else player.duration
      if (player.isPlaying) {
        if (trackedPlayStartTs == 0L) {
          trackedPlayStartTs = System.currentTimeMillis()
        }
      } else {
        if (trackedPlayStartTs > 0L) {
          trackedAccumulatedPlayMs += (System.currentTimeMillis() - trackedPlayStartTs)
          trackedPlayStartTs = 0L
        }
      }
      scrobbleManager?.onPlayerStateChanged(
        player.isPlaying,
        player.currentMetadata,
        duration = safeDur,
      )

      if (player.isPlaying) {
        player.currentMediaItem?.mediaId?.let { mediaId ->
          if (listenBrainzCurrentMediaId != mediaId) {
            checkAndSubmitListenBrainzFinished()
            listenBrainzCurrentMediaId = mediaId
            listenBrainzCurrentStartTs = System.currentTimeMillis()
            scrobbleManager?.onSongStart(player.currentMetadata, duration = safeDur)
          }
          checkAndSubmitListenBrainzPlayingNow(mediaId)
        }
      }
    }
  }

  private fun refreshQueueMetadataSnapshot() {
    if (!::player.isInitialized) return
    runCatching {
      val map = HashMap<String, MediaItem>(player.mediaItemCount.coerceAtMost(256))
      for (i in 0 until player.mediaItemCount) {
        val item = player.getMediaItemAt(i)
        map[item.mediaId] = item
      }
      queueMetadataSnapshot.clear()
      queueMetadataSnapshot.putAll(map)
    }
  }

  override fun onTimelineChanged(timeline: Timeline, reason: Int) {
    refreshQueueMetadataSnapshot()
    if (automixEnabled) analyzeUpcomingTracks()
  }

  override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
    updateNotification()
    if (castConnectionHandler?.isCasting?.value == true) {
      castConnectionHandler?.setShuffleMode(shuffleModeEnabled, player.repeatMode)
    }
    if (automixEnabled) analyzeUpcomingTracks()
    if (shuffleModeEnabled) {

      if (player.mediaItemCount == 0) return

      val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
      val currentIndex = player.currentMediaItemIndex
      val totalCount = player.mediaItemCount

      applyShuffleOrder(currentIndex, totalCount, shufflePlaylistFirst)
    }

    if (!shuffleModeEnabled && smartShuffleEnabledFlow.value) {
      smartShuffleEnabledFlow.value = false
      smartShuffleGeneration.incrementAndGet()
      smartShuffleFetchJob?.cancel()
      smartShuffleFetchJob = null
      smartShuffleLoadingFlow.value = false
      removeUnplayedRecommendedTracks()
      if (!isInternalShuffleReset) {
        scope.launch {
          dataStore.edit { it[echo.music.iad1tya.constants.SmartShuffleEnabledKey] = false }
        }
      }
    }

    if (dataStore.get(RememberShuffleAndRepeatKey, true)) {
      scope.launch { dataStore.edit { settings -> settings[ShuffleModeKey] = shuffleModeEnabled } }
    }

    if (dataStore.get(PersistentQueueKey, true)) {
      saveQueueToDisk()
    }
    updateWidgetUI(player.isPlaying)
  }

  override fun onRepeatModeChanged(repeatMode: Int) {
    // Update cachedRepeatMode synchronously so transition/automix checks never race DataStore.
    cachedRepeatMode = repeatMode
    // Re-plan transitions immediately so toggling Repeat One near the end cancels stale next-song crossfades.
    crossfadeTriggerJob?.cancel()
    crossfadeTriggerJob = null
    releasePrebuffered()
    if (!isCrossfading.value) {
      automixDebugInfo.value = null
      prepareAutomixForCurrentPair()
      if (player.playbackState == Player.STATE_READY) {
        scheduleCrossfade()
      }
    }
    updateNotification()
    if (castConnectionHandler?.isCasting?.value == true) {
      castConnectionHandler?.setRepeatMode(repeatMode, player.shuffleModeEnabled)
    }
    scope.launch { dataStore.edit { settings -> settings[RepeatModeKey] = repeatMode } }

    if (dataStore.get(PersistentQueueKey, true)) {
      saveQueueToDisk()
    }
    updateWidgetUI(player.isPlaying)
  }

  private fun applyShuffleOrder(currentIndex: Int, totalCount: Int, shufflePlaylistFirst: Boolean) {
    if (totalCount == 0) return

    val timeline = player.currentTimeline
    val window = Timeline.Window()
    val artistKeyByIndex = HashMap<Int, String>(totalCount)
    val manualIndices = ArrayList<Int>()
    val manualIndexSet = HashSet<Int>()
    val alreadyPlayedIndices = HashSet<Int>()
    val recommendedIndices = ArrayList<Int>()
    val recommendedIndexSet = HashSet<Int>()

    if (!timeline.isEmpty && timeline.windowCount == totalCount) {
      val uidToIndex = HashMap<Any, Int>(totalCount)
      for (i in 0 until totalCount) {
        timeline.getWindow(i, window)
        uidToIndex[window.uid] = i
        if (i != currentIndex && window.uid in recommendedQueueUids) {
          recommendedIndices.add(i)
          recommendedIndexSet.add(i)
        }
        val mediaId = window.mediaItem.mediaId
        if (i != currentIndex && mediaId.isNotBlank() && mediaId in sessionPlayedMediaIds) {
          alreadyPlayedIndices.add(i)
        }
        val primaryArtist =
          window.mediaItem.mediaMetadata.artist
            ?.toString()
            ?.substringBefore(",")
            ?.trim()
            ?.lowercase()
            .orEmpty()
        if (primaryArtist.isNotEmpty()) {
          artistKeyByIndex[i] = primaryArtist
        }
      }
      // Keep manually queued ("Play next") tracks pinned right after the playing song!
      manualQueueUids.forEach { uid ->
        val idx = uidToIndex[uid]
        if (idx != null && idx != currentIndex && manualIndexSet.add(idx)) {
          manualIndices.add(idx)
        }
      }
    }

    val seedArtists =
      buildList {
        artistKeyByIndex[currentIndex]?.let { add(it) }
        manualIndices.forEach { idx -> artistKeyByIndex[idx]?.let { add(it) } }
      }

    // If every non-manual track in this queue has already been heard, start a fresh cycle cleanly.
    val eligibleIndices =
      (0 until totalCount).filter {
        it != currentIndex && it !in manualIndexSet && it !in recommendedIndexSet
      }
    val effectivePlayed =
      if (eligibleIndices.isNotEmpty() && eligibleIndices.all { it in alreadyPlayedIndices }) {
        sessionPlayedMediaIds.clear()
        player.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() }?.let { sessionPlayedMediaIds.add(it) }
        emptySet()
      } else {
        alreadyPlayedIndices
      }

    val shuffledTail: List<Int> =
      if (shufflePlaylistFirst && originalQueueSize > 0 && originalQueueSize < totalCount) {
        val originalIndices =
          (0 until originalQueueSize).filter {
            it != currentIndex && it !in manualIndexSet && it !in recommendedIndexSet
          }
        val addedIndices =
          (originalQueueSize until totalCount).filter {
            it != currentIndex && it !in manualIndexSet && it !in recommendedIndexSet
          }
        val firstPart =
          com.music.echo.playback.SmartShuffleOrder.arrangeUnplayedFirst(
            indices = originalIndices,
            alreadyPlayedIndices = effectivePlayed,
            artistKeyByIndex = artistKeyByIndex,
            seedArtists = seedArtists,
          )
        val tailSeeds = firstPart.lastOrNull()?.let { artistKeyByIndex[it] }?.let { listOf(it) } ?: seedArtists
        val secondPart =
          com.music.echo.playback.SmartShuffleOrder.arrangeUnplayedFirst(
            indices = addedIndices,
            alreadyPlayedIndices = effectivePlayed,
            artistKeyByIndex = artistKeyByIndex,
            seedArtists = tailSeeds,
          )
        firstPart + secondPart
      } else {
        com.music.echo.playback.SmartShuffleOrder.arrangeUnplayedFirst(
          indices = eligibleIndices,
          alreadyPlayedIndices = effectivePlayed,
          artistKeyByIndex = artistKeyByIndex,
          seedArtists = seedArtists,
        )
      }

    val baseOrder = ArrayList<Int>(totalCount)
    if (currentIndex in 0 until totalCount) baseOrder.add(currentIndex)
    manualIndices.forEach { baseOrder.add(it) }
    val pinnedPrefixCount = baseOrder.size
    baseOrder.addAll(shuffledTail)

    val interleavedOrder =
      if (recommendedIndices.isNotEmpty()) {
        com.music.echo.playback.SmartShuffleOrder.interleaveRecommendations(
          baseOrder = baseOrder,
          recommendedIndices = recommendedIndices,
          interval = echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.current.smartShuffle.interleaveInterval,
          pinnedPrefixCount = pinnedPrefixCount,
          artistKeyByIndex = artistKeyByIndex,
        )
      } else {
        baseOrder
      }

    val finalOrder = IntArray(totalCount)
    var pos = 0
    interleavedOrder.forEach { if (pos < totalCount) finalOrder[pos++] = it }
    if (pos < totalCount) {
      val used = finalOrder.take(pos).toHashSet()
      for (i in 0 until totalCount) {
        if (i !in used && pos < totalCount) finalOrder[pos++] = i
      }
    }

    player.setShuffleOrder(DefaultShuffleOrder(finalOrder, System.currentTimeMillis()))
    publishManualQueueState()
  }

  override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
    super.onPlaybackParametersChanged(playbackParameters)
    if (playbackParameters.speed != lastPlaybackSpeed) {
      lastPlaybackSpeed = playbackParameters.speed
      discordUpdateJob?.cancel()

      discordUpdateJob = scope.launch {
        delay(1000)
        if (player.playWhenReady && player.playbackState == Player.STATE_READY) {
          currentSong.value?.let { song -> ensurePresenceManager() }
        }
      }
    }
  }

  private fun getHttpResponseCode(error: PlaybackException): Int? {
    var cause: Throwable? = error.cause
    while (cause != null) {
      if (cause is HttpDataSource.InvalidResponseCodeException) {
        return cause.responseCode
      }
      cause = cause.cause
    }
    return null
  }

  private fun isExpiredUrlError(error: PlaybackException): Boolean {
    val responseCode = getHttpResponseCode(error)
    return responseCode == 403
  }

  /**
   * Flow control from the streaming host, not a broken stream: 429 Too Many Requests is what a
   * lossless CDN answers when several files are pulled at once, and 503 is a cold or busy edge.
   * Treated as a retryable condition, never as an unplayable track.
   */
  private fun isRateLimitedError(error: PlaybackException): Boolean {
    val responseCode = getHttpResponseCode(error)
    return responseCode == 429 || responseCode == 503
  }

  /** True while the stream host is still pacing us after a 429/503. */
  private fun isRateLimitedRecently(): Boolean = addonRateLimitRemainingMs() > 0L

  private fun isRangeNotSatisfiableError(error: PlaybackException): Boolean {
    val responseCode = getHttpResponseCode(error)
    return responseCode == 416
  }

  private fun isPageReloadError(error: PlaybackException): Boolean {
    val errorMessage = error.message?.lowercase() ?: ""
    val causeMessage = error.cause?.message?.lowercase() ?: ""
    val innerCauseMessage = error.cause?.cause?.message?.lowercase() ?: ""

    val reloadKeywords =
      listOf(
        "page needs to be reloaded",
        "pagina deve essere ricaricata",
        "la pagina deve essere ricaricata",
        "page must be reloaded",
        "reload",
        "ricaricata",
      )

    return reloadKeywords.any { keyword ->
      errorMessage.contains(keyword) ||
        causeMessage.contains(keyword) ||
        innerCauseMessage.contains(keyword)
    }
  }

  private fun isNetworkRelatedError(error: PlaybackException): Boolean {

    if (isExpiredUrlError(error) || isRangeNotSatisfiableError(error) || isPageReloadError(error)) {
      return false
    }
    return error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
      error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
      error.errorCode == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE ||
      error.cause is java.net.ConnectException ||
      error.cause is java.net.UnknownHostException ||
      (error.cause as? PlaybackException)?.errorCode ==
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
  }

  private fun isAudioRendererError(error: PlaybackException): Boolean {
    return error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
      error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
      (error.cause as? PlaybackException)?.errorCode ==
        PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
      (error.cause as? PlaybackException)?.errorCode ==
        PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
      error.errorCode == PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK
  }

  private fun isCacheOrStreamCorruptionError(error: PlaybackException): Boolean {
    // Do NOT treat benign ERROR_CODE_IO_UNSPECIFIED socket resets as cache corruption.
    return error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
      error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
  }

  override fun onAudioSessionIdChanged(audioSessionId: Int) {
    super.onAudioSessionIdChanged(audioSessionId)
    Timber.tag(TAG).d("onAudioSessionIdChanged: $audioSessionId")
    if (isAudioEffectSessionOpened) {
      releaseLoudnessEnhancer()
      setupLoudnessEnhancer()
      sendBroadcast(
        android.content
          .Intent(android.media.audiofx.AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
          .apply {
            putExtra(android.media.audiofx.AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
            putExtra(android.media.audiofx.AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            putExtra(
              android.media.audiofx.AudioEffect.EXTRA_CONTENT_TYPE,
              android.media.audiofx.AudioEffect.CONTENT_TYPE_MUSIC,
            )
          },
      )
    }
  }

  override fun onPlayerError(error: PlaybackException) {
    super.onPlayerError(error)

    if (!playerInitialized.value) {
      Timber.tag(TAG).e(error, "Player error occurred but player not initialized")
      return
    }

    val mediaId = player.currentMediaItem?.mediaId
    Timber.tag(TAG)
      .w(
        error,
        "Player error occurred for $mediaId: errorCode=${error.errorCode}, message=${error.message}, cause=${error.cause?.javaClass?.simpleName}:${error.cause?.message}",
      )

    // Seamless Wi-Fi <-> 5G / lift / tunnel drop recovery:
    // Retry transient IO errors up to 5 times with jittered exponential backoff
    // (0.5s -> 1s -> 2s -> 4s -> 8s) WITHOUT wiping cached bytes!
    val isTransientIoError =
      error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
        (error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
          (error.cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)
            ?.responseCode in setOf(500, 502, 504))
    val isExternalRadio =
      mediaId != null && mediaId.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX)
    if (isTransientIoError && !isExternalRadio && transientIoRetryCount < 5) {
      val offlineNow =
        echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value ||
          !connectivityObserver.isCurrentlyConnected()
      if (offlineNow) {
        // Hold gracefully and let connectivityObserver resume at exact currentPositionMs.
        waitingForNetworkConnection.value = true
        diagLog("hold", "offline transient IO on $mediaId — waiting for connection at ${player.currentPosition}ms")
        return
      }
      val attempt = ++transientIoRetryCount
      val resumePosMs = player.currentPosition.coerceAtLeast(0L)
      val shouldPlay = player.playWhenReady
      val baseMs = 500L shl (attempt - 1).coerceAtMost(4) // 500, 1000, 2000, 4000, 8000ms
      val jitter = (kotlin.random.Random.nextDouble() * 0.3 - 0.15) * baseMs
      val delayMs = (baseMs + jitter.toLong()).coerceAtLeast(300L)
      // Only switch away from addon/JioSaavn after retries fail so a 1s blip doesn't reset the track.
      if (attempt == 3 && mediaId != null && isPlayingFromAddon(mediaId) && hasYouTubeFallback(mediaId)) {
        fallBackToYouTube(mediaId, paced = false, dropCache = false)
        return
      }
      if (attempt >= 4 && mediaId != null) {
        invalidateSongUrls(mediaId)
      }
      diagLog("retry", "transient IO error on $mediaId — retry #$attempt in ${delayMs}ms at ${resumePosMs}ms")
      waitingForNetworkConnection.value = true
      transientIoRetryJob?.cancel()
      transientIoRetryJob =
        scope.launch(Dispatchers.Main) {
          delay(delayMs)
          if (player.currentMediaItem?.mediaId == mediaId) {
            waitingForNetworkConnection.value = false
            player.seekTo(resumePosMs)
            player.prepare()
            player.playWhenReady = shouldPlay
          }
        }
      return
    }

    // Non-transient addon/JioSaavn failure while online falls back to YouTube without wiping cache.
    if (
      mediaId != null &&
        (isNetworkConnected.value || connectivityObserver.isCurrentlyConnected()) &&
        isPlayingFromAddon(mediaId) &&
        hasYouTubeFallback(mediaId) &&
        !isAudioRendererError(error)
    ) {
      fallBackToYouTube(mediaId, paced = isRateLimitedError(error), dropCache = false)
      return
    }
    val isFallbackError = error.message?.contains("fallback", ignoreCase = true) == true
    if (!isFallbackError) {
      reportException(error)
    }

    // Guard external live radio & Hearthis DJ mixes BEFORE addon/YouTube fallback so a failing
    // station NEVER calls fallBackToYouTube("radio_<uuid>") or loops endlessly.
    if (mediaId != null && mediaId.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX)) {
      echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.markStationDead(mediaId)
      if (consecutiveRadioSkips < maxConsecutiveRadioSkips && player.hasNextMediaItem()) {
        consecutiveRadioSkips += 1
        android.widget.Toast.makeText(
          this@MusicService,
          "Station offline — trying next",
          android.widget.Toast.LENGTH_SHORT,
        ).show()
        scope.launch(Dispatchers.Main) {
          player.seekToNextMediaItem()
          player.prepare()
          player.play()
        }
      } else {
        consecutiveRadioSkips = 0
        android.widget.Toast.makeText(
          this@MusicService,
          "Station unavailable — try another",
          android.widget.Toast.LENGTH_SHORT,
        ).show()
        scope.launch(Dispatchers.Main) { player.stop() }
      }
      return
    }
    if (mediaId != null && mediaId.startsWith(echo.music.iad1tya.data.sources.radio.HEARTHIS_MEDIA_PREFIX)) {
      android.widget.Toast.makeText(
        this@MusicService,
        "Mix stream unavailable",
        android.widget.Toast.LENGTH_SHORT,
      ).show()
      scope.launch(Dispatchers.Main) { player.stop() }
      return
    }

    if (
      mediaId != null &&
        mediaId !in brokenDownloads &&
        !isNetworkConnected.value &&
        isMediaPinnedOffline(mediaId) &&
        isCacheOrStreamCorruptionError(error)
    ) {
      brokenDownloads += mediaId
      Timber.tag(TAG).w(error, "Pinned offline track $mediaId appears damaged while offline")
      scope.launch(Dispatchers.Main) {
        android.widget.Toast.makeText(
          this@MusicService,
          "Downloaded track is damaged — reconnect to re-download",
          android.widget.Toast.LENGTH_SHORT,
        ).show()
        if (player.hasNextMediaItem()) {
          player.seekToNextMediaItem()
          player.prepare()
          if (player.playWhenReady) player.play()
        } else {
          player.stop()
        }
      }
      return
    }

    // A downloaded song that cannot be read: its file is cut short or damaged. It plays from the
    // stream instead, once, right away; every other recovery below would read the same file again.
    if (
      mediaId != null &&
        mediaId !in brokenDownloads &&
        isNetworkConnected.value &&
        !isAudioRendererError(error) &&
        !isRateLimitedError(error) &&
        StreamReliabilityPolicy.isBrokenDownloadCandidate(
          isPinnedOffline = isMediaPinnedOffline(mediaId),
          hasDownloadSpans =
            runCatching { downloadCache.getCachedSpans(mediaId).isNotEmpty() }.getOrDefault(false),
        )
    ) {
      brokenDownloads += mediaId
      android.util.Log.i("Automix", "playback: the download of $mediaId could not be read (${error.message}), streaming it instead")
      invalidateSongUrls(mediaId)
      retryJob?.cancel()
      retryJob = scope.launch {
        player.seekTo(player.currentMediaItemIndex, player.currentPosition)
        player.prepare()
        if (player.playWhenReady) player.play()
      }
      return
    }

    // Host pacing (429/503) comes before every other recovery path: it is neither a broken song
    // nor a bad cache entry, so it must not consume the song's retry budget nor clear cached
    // bytes. This is the error that used to surface as "unplayable or age-restricted" on a track
    // that played fine a minute later.
    if (isRateLimitedError(error)) {
      handleRateLimitedError(mediaId)
      return
    }

    if (mediaId != null && hasExceededRetryLimit(mediaId)) {
      Timber.tag(TAG).w("Song $mediaId has exceeded retry limit, skipping")
      markSongAsFailed(mediaId)
      handleFinalFailure()
      return
    }

    when {
      isAudioRendererError(error) -> {
        Timber.tag(TAG)
          .d("AudioTrack error detected (${error.errorCode}), performing safe recovery")
        handleAudioRendererError(mediaId)
        return
      }
      isRangeNotSatisfiableError(error) -> {
        Timber.tag(TAG).d("Range Not Satisfiable (416) detected, performing strict recovery")
        handleRangeNotSatisfiableError(mediaId)
        return
      }
      isCacheOrStreamCorruptionError(error) -> {
        Timber.tag(TAG).d("Cache or stream corruption detected, clearing cache and refreshing URL")
        if (mediaId != null) performAggressiveCacheClear(mediaId)
        handleExpiredUrlError(mediaId)
        return
      }
      isPageReloadError(error) -> {
        Timber.tag(TAG).d("Page reload error detected, performing strict recovery")
        handlePageReloadError(mediaId)
        return
      }
      isExpiredUrlError(error) -> {
        Timber.tag(TAG).d("Expired URL (403) detected, refreshing stream URL")

        var failedUrl: String? = null
        var cause: Throwable? = error.cause
        while (cause != null) {
          if (cause is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) {
            val urlStr = cause.dataSpec.uri.toString()
            failedUrl = urlStr
            Timber.tag(TAG).d("Extracted 403 URL: $urlStr")
            echo.music.iad1tya.utils.InnerTubeXResolver.onRefused(urlStr)
            break
          }
          cause = cause.cause
        }

        if (mediaId != null) YTPlayerUtils.forceRefreshForVideo(mediaId, failedUrl)
        handleExpiredUrlError(mediaId, skipForceRefresh = true)
        return
      }
      !isNetworkConnected.value -> {
        Timber.tag(TAG).d("Network disconnected, waiting for connection")
        waitOnNetworkError()
        return
      }
      isNetworkRelatedError(error) -> {
        Timber.tag(TAG).d("Network-related error detected, retrying without wiping cached bytes")
        handleGenericIOError(mediaId)
        return
      }
    }

    if (
      error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
        error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
    ) {
      Timber.tag(TAG).d("IO error detected (${error.errorCode}), attempting recovery")
      handleGenericIOError(mediaId)
      return
    }

    if (dataStore.get(AutoSkipNextOnErrorKey, false)) {
      Timber.tag(TAG).d("Auto-skipping to next track due to unrecoverable error")
      if (!echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) {
        echo.music.iad1tya.utils.DiagnosticReportClient.autoReportEvent(
          context = this,
          kind = echo.music.iad1tya.utils.DiagnosticKind.PLAYBACK_ERROR,
          category = echo.music.iad1tya.utils.DiagnosticCategory.NETWORK,
          throwable = error,
          summary = "Unrecoverable playback error (${error.errorCodeName})",
        )
      }
      skipOnError()
    } else {
      Timber.tag(TAG).d("Stopping playback due to unrecoverable error")
      if (!echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) {
        echo.music.iad1tya.utils.DiagnosticReportClient.autoReportEvent(
          context = this,
          kind = echo.music.iad1tya.utils.DiagnosticKind.PLAYBACK_ERROR,
          category = echo.music.iad1tya.utils.DiagnosticCategory.NETWORK,
          throwable = error,
          summary = "Unrecoverable playback error (${error.errorCodeName})",
        )
      }
      stopOnError()
    }
  }

  private fun performAggressiveCacheClear(mediaId: String) {
    Timber.tag(TAG).d("Performing aggressive cache clear for $mediaId")

    invalidateSongUrls(mediaId)

    if (removeCachedIfUnpinned(mediaId)) {
      Timber.tag(TAG).d("Cleared unpinned player cache for $mediaId")
    }

    try {
      YTPlayerUtils.forceRefreshForVideo(mediaId)
      Timber.tag(TAG).d("Cleared decryption caches for $mediaId")
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Failed to clear decryption caches for $mediaId")
    }
  }

  private fun hasExceededRetryLimit(mediaId: String): Boolean {
    val currentRetries = currentMediaIdRetryCount[mediaId] ?: 0
    return currentRetries >= MAX_RETRY_PER_SONG
  }

  private fun incrementRetryCount(mediaId: String) {
    val currentRetries = currentMediaIdRetryCount[mediaId] ?: 0
    currentMediaIdRetryCount[mediaId] = currentRetries + 1
    Timber.tag(TAG).d("Retry count for $mediaId: ${currentRetries + 1}/$MAX_RETRY_PER_SONG")
  }

  private fun resetRetryCount(mediaId: String) {
    currentMediaIdRetryCount.remove(mediaId)
    recentlyFailedSongs.remove(mediaId)
    rateLimitRetryCount.remove(mediaId)
  }

  private fun markSongAsFailed(mediaId: String) {
    recentlyFailedSongs.add(mediaId)
    currentMediaIdRetryCount.remove(mediaId)

    failedSongsClearJob?.cancel()
    failedSongsClearJob = scope.launch {
      delay(5 * 60 * 1000L)
      recentlyFailedSongs.clear()
      Timber.tag(TAG).d("Cleared recently failed songs list")
    }
  }

  private fun handleAudioRendererError(mediaId: String?) {
    if (mediaId == null) {
      handleFinalFailure()
      return
    }

    incrementRetryCount(mediaId)

    retryJob?.cancel()
    retryJob = scope.launch {
      try {

        val wasPlaying = player.playWhenReady
        player.pause()
        Timber.tag(TAG).d("Paused playback due to AudioTrack error")

        delay(RETRY_DELAY_MS * 3)

        if (!playerInitialized.value) {
          Timber.tag(TAG).w("Player no longer initialized, aborting AudioTrack recovery")
          return@launch
        }

        val currentIndex = player.currentMediaItemIndex
        if (currentIndex != C.INDEX_UNSET) {

          val currentPosition = player.currentPosition
          player.seekTo(currentIndex, currentPosition)
          player.prepare()
          if (player.playWhenReady) {
            player.play()
          }

          Timber.tag(TAG).d("Retrying playback for $mediaId after AudioTrack error")

          if (wasPlaying) {
            delay(500)
            if (hasAudioFocus && playerInitialized.value) {
              if (castConnectionHandler?.isCasting?.value != true) {
                player.play()
              }
            }
          }
        } else {
          Timber.tag(TAG).w("Invalid media item index during AudioTrack recovery")
          handleFinalFailure()
        }
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Error during AudioTrack error recovery")
        handleFinalFailure()
      }
    }
  }

  private fun handleRangeNotSatisfiableError(mediaId: String?) {
    if (mediaId == null) {
      handleFinalFailure()
      return
    }

    incrementRetryCount(mediaId)

    retryJob?.cancel()
    retryJob = scope.launch {
      val savedPosition = player.currentPosition.coerceAtLeast(0L)
      val attempts = currentMediaIdRetryCount[mediaId] ?: 1
      performAggressiveCacheClear(mediaId)

      val currentIndex = player.currentMediaItemIndex
      val targetPosition = if (attempts >= 2) 0L else savedPosition
      player.seekTo(currentIndex, targetPosition)
      player.prepare()
      if (player.playWhenReady) {
        player.play()
      }

      Timber.tag(TAG).d("Retrying playback for $mediaId after 416 error (position=$targetPosition)")
    }
  }

  private fun handlePageReloadError(mediaId: String?) {
    if (mediaId == null) {
      handleFinalFailure()
      return
    }

    incrementRetryCount(mediaId)

    retryJob?.cancel()
    retryJob = scope.launch {
      Timber.tag(TAG).d("Handling page reload error for $mediaId")

      performAggressiveCacheClear(mediaId)

      val currentPosition = player.currentPosition
      val currentIndex = player.currentMediaItemIndex
      player.seekTo(currentIndex, currentPosition)
      player.prepare()
      if (player.playWhenReady) {
        player.play()
      }

      Timber.tag(TAG).d("Retrying playback for $mediaId after page reload error")
    }
  }

  private fun handleExpiredUrlError(mediaId: String?, skipForceRefresh: Boolean = false) {
    if (mediaId == null) {
      handleFinalFailure()
      return
    }

    incrementRetryCount(mediaId)

    invalidateSongUrls(mediaId)
    Timber.tag(TAG).d("Cleared cached URL for $mediaId")

    if (!skipForceRefresh) {
      try {
        YTPlayerUtils.forceRefreshForVideo(mediaId)
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Failed to clear decryption caches")
      }
    }

    retryJob?.cancel()
    retryJob = scope.launch {
      val currentPosition = player.currentPosition
      val currentIndex = player.currentMediaItemIndex
      player.seekTo(currentIndex, currentPosition)
      player.prepare()
      if (player.playWhenReady) {
        player.play()
      }

      Timber.tag(TAG).d("Retrying playback for $mediaId after 403 error")
    }
  }

  /**
   * The host answered 429/503: waiting is the fix, because the same URL starts working again once
   * the pacing window passes. The song keeps its cached bytes and its resolved URL; only the retry
   * delay grows (3s, 6s, 12s, 24s) and finally gives up, so a permanently refusing host still ends
   * up skipping instead of retrying forever.
   */
  private fun handleRateLimitedError(mediaId: String?) {
    if (mediaId == null) {
      handleFinalFailure()
      return
    }

    // Only poison addon/JioSaavn cooldown when the error actually came from an addon/JioSaavn host!
    // If YouTube returned 429/503, rescue via JioSaavn immediately instead of locking out rescue sources.
    val fromAddon = isPlayingFromAddon(mediaId)
    if (fromAddon) {
      lastAddonRateLimitAtMs = android.os.SystemClock.elapsedRealtime()
      if (hasYouTubeFallback(mediaId) && isNetworkConnected.value) {
        fallBackToYouTube(mediaId, paced = true)
        return
      }
    } else if (
      jioSaavnEnabledSnapshot &&
        !dataSaverEnabledSnapshot &&
        isNetworkConnected.value &&
        !echo.music.iad1tya.data.sources.TrackSourceOverrideStore.isForceYouTube(mediaId) &&
        !addonFallbackUntil.containsKey(mediaId)
    ) {
      Timber.tag(TAG).i("YouTube paced $mediaId (429/503); attempting JioSaavn rescue before backoff")
      invalidateSongUrls(mediaId)
      retryJob?.cancel()
      retryJob = scope.launch(Dispatchers.Main) {
        val currentIndex = player.currentMediaItemIndex
        if (currentIndex == C.INDEX_UNSET) return@launch
        player.seekTo(currentIndex, player.currentPosition.coerceAtLeast(0L))
        player.prepare()
        if (player.playWhenReady) player.play()
      }
      return
    }

    val attempts = (rateLimitRetryCount[mediaId] ?: 0) + 1
    rateLimitRetryCount[mediaId] = attempts

    if (attempts > MAX_RATE_LIMIT_RETRIES) {
      Timber.tag(TAG).w("Stream host still pacing $mediaId after $attempts attempts, giving up")
      rateLimitRetryCount.remove(mediaId)
      markSongAsFailed(mediaId)
      handleFinalFailure()
      return
    }

    // Exponential backoff (3s, 6s, 12s, 24s) with ±20% jitter to avoid thundering herds.
    val baseMs = RATE_LIMIT_BACKOFF_MS * (1L shl (attempts - 1).coerceAtMost(3))
    val jitterFactor = 0.8 + (kotlin.random.Random.nextDouble() * 0.4)
    val waitMs = (baseMs * jitterFactor).toLong()
    retryJob?.cancel()
    retryJob = scope.launch {
      delay(waitMs)
      if (!playerInitialized.value) return@launch
      val currentIndex = player.currentMediaItemIndex
      if (currentIndex == C.INDEX_UNSET) {
        handleFinalFailure()
        return@launch
      }
      val currentPosition = player.currentPosition
      player.seekTo(currentIndex, currentPosition)
      player.prepare()
      if (player.playWhenReady) {
        player.play()
      }

      Timber.tag(TAG)
        .i("Retrying $mediaId after ${waitMs}ms: the stream host paced us (attempt $attempts)")
    }
  }

  private fun handleGenericIOError(mediaId: String?) {
    if (mediaId == null) {
      handleFinalFailure()
      return
    }

    incrementRetryCount(mediaId)
    val attempts = currentMediaIdRetryCount[mediaId] ?: 1
    val waitMs = if (attempts <= 1) 600L else 1_500L

    retryJob?.cancel()
    retryJob = scope.launch {
      delay(waitMs)
      if (!playerInitialized.value) return@launch
      val currentPosition = player.currentPosition
      val currentIndex = player.currentMediaItemIndex
      if (currentIndex == C.INDEX_UNSET) return@launch
      if (attempts >= 2) invalidateSongUrls(mediaId)
      player.seekTo(currentIndex, currentPosition)
      player.prepare()
      if (player.playWhenReady) {
        player.play()
      }

      Timber.tag(TAG).d("Retrying playback for $mediaId after generic IO error (attempt=$attempts, wait=${waitMs}ms)")
    }
  }

  private fun handleFinalFailure() {
    if (!echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) {
      val trace = activeStreamTrace.value
      val chainSummary =
        trace?.fallbackChain?.take(6)?.joinToString(" -> ")?.takeIf { it.isNotBlank() } ?: "none"
      val detail =
        "Playback exhausted (src=${trace?.activeSource ?: activeTrackSourceSnapshot}, " +
          "cache=${trace?.cacheState ?: "?"}, elapsed=${trace?.totalElapsedMs ?: 0L}ms, chain=$chainSummary)"
      echo.music.iad1tya.utils.DiagnosticReportClient.autoReportEvent(
        context = this,
        kind = echo.music.iad1tya.utils.DiagnosticKind.PLAYBACK_ERROR,
        category = echo.music.iad1tya.utils.DiagnosticCategory.NETWORK,
        throwable = RuntimeException(detail),
        summary = detail,
      )
    }
    if (dataStore.get(AutoSkipNextOnErrorKey, false)) {
      Timber.tag(TAG).d("All recovery attempts exhausted, auto-skipping to next track")
      skipOnError()
    } else {
      Timber.tag(TAG).d("All recovery attempts exhausted, stopping playback")
      stopOnError()
    }
  }

  override fun onDeviceVolumeChanged(volume: Int, muted: Boolean) {
    super.onDeviceVolumeChanged(volume, muted)
    syncUsbDacVolume(volume = volume, muted = muted)
    val pauseOnMute = dataStore.get(PauseOnMute, false)

    if ((volume == 0 || muted) && pauseOnMute) {
      if (player.isPlaying) {
        wasPlayingBeforeVolumeMute = true
        isPausedByVolumeMute = true
        player.pause()
      }
    } else if (volume > 0 && !muted && pauseOnMute) {
      if (
        wasPlayingBeforeVolumeMute &&
          !player.isPlaying &&
          !isPhoneCallActive() &&
          castConnectionHandler?.isCasting?.value != true
      ) {
        wasPlayingBeforeVolumeMute = false
        isPausedByVolumeMute = false
        playWithFade(AudioFocusPolicy.FADE_IN_RESUME_MS)
      }
    }
  }

  private fun createCacheDataSource(): CacheDataSource.Factory {
    val chunkRetryHook: () -> Unit = { echo.music.iad1tya.playback.StreamingTelemetry.recordChunkRetry() }
    val upstreamFactory =
      com.music.echo.playback.ChunkedDataSource.Factory(createOkHttpFactory(), 512 * 1024L, chunkRetryHook)

    if (downloadCache === playerCache) {
      return CacheDataSource.Factory()
        .setCache(playerCache)
        .setUpstreamDataSourceFactory(upstreamFactory)
        .setCacheWriteDataSinkFactory(null)
        .setFlags(androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    return CacheDataSource.Factory()
      .setCache(downloadCache)
      .setUpstreamDataSourceFactory(
        CacheDataSource.Factory()
          .setCache(playerCache)
          .setUpstreamDataSourceFactory(upstreamFactory)
          .setFlags(androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR),
      )
      .setCacheWriteDataSinkFactory(null)
      .setFlags(androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
  }

  /**
   * Write-enabled cache data source for prefetch/preload/progressive-buffer jobs:
   * reads from [downloadCache] first, never writes to [downloadCache], and writes fresh bytes
   * into [playerCache].
   */
  private fun createWritablePlayerCacheDataSource(): CacheDataSource.Factory {
    val upstreamFactory =
      com.music.echo.playback.ChunkedDataSource.Factory(
        createOkHttpFactory(),
        512 * 1024L,
        onChunkRetry = { echo.music.iad1tya.playback.StreamingTelemetry.recordChunkRetry() },
      )
    if (downloadCache === playerCache) {
      return CacheDataSource.Factory()
        .setCache(playerCache)
        .setUpstreamDataSourceFactory(upstreamFactory)
        .setFlags(androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
    return CacheDataSource.Factory()
      .setCache(downloadCache)
      .setCacheWriteDataSinkFactory(null)
      .setUpstreamDataSourceFactory(
        CacheDataSource.Factory()
          .setCache(playerCache)
          .setUpstreamDataSourceFactory(upstreamFactory)
          .setFlags(androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR),
      )
      .setFlags(androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
  }

  @Volatile private var sharedOkHttpClient: OkHttpClient? = null
  @Volatile private var sharedOkHttpKey: String = ""

  private fun getSharedOkHttpClient(): OkHttpClient {
    val existing = sharedOkHttpClient
    if (existing != null) return existing
    return synchronized(this) {
      sharedOkHttpClient
        ?: echo.music.iad1tya.net.CadenceHttpClient.playbackStream.newBuilder()
          // Rely on readTimeout (15s) + ChunkedDataSource per-chunk retries instead of a hard
          // total callTimeout so slow 2G/3G streams never die mid-transfer while bytes arrive.
          .callTimeout(0, java.util.concurrent.TimeUnit.SECONDS)
          .build()
          .also { sharedOkHttpClient = it }
    }
  }

  private fun createOkHttpFactory(): androidx.media3.datasource.DataSource.Factory =
    OkHttpDataSource.Factory(getSharedOkHttpClient())
      // Only network cache misses hit upstream OkHttp, so cached disk hits never spike EWMA to infinity.
      .setTransferListener(bandwidthMeter)

  /** Launches Spotify-style progressive disk buffering for the active track (sliding window for podcasts). */
  private fun startProgressiveBufferingForActiveTrack() {
    if (!playerInitialized.value) return
    val mediaItem = player.currentMediaItem ?: return
    val mediaId = mediaItem.mediaId
    if (mediaId.isLocalMediaId()) return
    if (
      mediaId.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX) ||
        mediaId.startsWith(echo.music.iad1tya.data.sources.radio.HEARTHIS_MEDIA_PREFIX)
    ) {
      return
    }
    if (downloadUtil.isFullyCachedInMediaStore(mediaId)) return
    val stream =
      songUrlCache.entries
        .firstOrNull { it.key.startsWith("${mediaId}_") && it.value.expiresAtMs > System.currentTimeMillis() }
        ?.value ?: return
    val meta = mediaItem.metadata
    val durationMs =
      player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
        ?: (meta?.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L)
    val isPodcast =
      PodcastProgress.get(mediaId) != null ||
        (meta != null &&
          PodcastProgress.isPodcastPlayback(
            meta,
            durationMs,
            launchedFromPodcast = isCurrentQueuePodcast(),
          )) ||
        durationMs >= 15L * 60_000L
    val bitrateBps = stream.bitrate.takeIf { it > 0 } ?: if (isPodcast) 128_000 else 192_000
    updateBuffererPlayerSnapshot()
    val pm = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
    val env =
      object : com.music.echo.playback.ProgressiveTrackBufferer.Environment {
        override fun currentMediaId(): String? =
          if (!playerInitialized.value) null else buffererMediaIdSnapshot
        override fun currentPositionMs(): Long =
          if (!playerInitialized.value) 0L else buffererPositionMsSnapshot
        override fun currentBufferedAheadMs(): Long =
          if (!playerInitialized.value) 0L else buffererBufferedAheadMsSnapshot
        override fun isPlaying(): Boolean =
          playerInitialized.value && buffererPlayWhenReadySnapshot
        override fun isDataSaver(): Boolean = dataSaverEnabledSnapshot
        override fun isMetered(): Boolean =
          runCatching { connectivityManager.isActiveNetworkMetered }.getOrDefault(false)
        override fun isOffline(): Boolean =
          echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value || !isNetworkConnected.value
        override fun isRateLimited(): Boolean = isRateLimitedRecently()
        override fun isLowBatteryScreenOff(): Boolean {
          val powerSave = pm?.isPowerSaveMode == true
          val interactive = pm?.isInteractive ?: true
          return powerSave && !interactive
        }
      }
    progressiveBufferer.start(
      request =
        com.music.echo.playback.ProgressiveTrackBufferer.Request(
          mediaId = mediaId,
          url = stream.url,
          headers = stream.headers,
          bitrateBps = bitrateBps,
          durationMs = durationMs,
          contentLength = stream.contentLength,
          isPodcast = isPodcast,
        ),
      env = env,
    )
  }

  private var isSilenceSkipping = false

  private fun resetInstantSilenceSkip() {
    silenceSkipJob?.cancel()
    silenceSkipJob = null
    playerSilenceProcessors.values.forEach { it.resetTracking() }
  }

  private fun handleLongSilenceDetected() {
    if (!instantSilenceSkipEnabled.value) return
    if (silenceSkipJob?.isActive == true) return

    silenceSkipJob = scope.launch {
      delay(200)
      performInstantSilenceSkip()
    }
  }

  private suspend fun performInstantSilenceSkip() {
    val targetMediaId = player.currentMediaItem?.mediaId ?: return
    val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: return
    if (duration <= INSTANT_SILENCE_SKIP_STEP_MS) return

    isSilenceSkipping = true
    try {
      var hops = 0
      val silenceProcessor = playerSilenceProcessors[player] ?: return
      while (
        coroutineContext.isActive &&
          instantSilenceSkipEnabled.value &&
          player.currentMediaItem?.mediaId == targetMediaId &&
          silenceProcessor.isCurrentlySilent()
      ) {
        val current = player.currentPosition
        val target = (current + INSTANT_SILENCE_SKIP_STEP_MS).coerceAtMost(duration - 500)

        if (target <= current) break

        silenceProcessor.resetTracking()
        player.seekTo(target)
        hops++

        if (hops >= 80 || target >= duration - 500) break

        delay(INSTANT_SILENCE_SKIP_SETTLE_MS)
      }
      if (hops > 0) {
        Timber.tag(TAG).d("Silence skip: jumped $hops times")
      }
    } finally {
      isSilenceSkipping = false
    }
  }

  private fun updateListenBrainz(
    title: String,
    artistNames: String,
    releaseName: String,
    durationMs: Long,
    isFinished: Boolean,
    startMs: Long = 0,
    endMs: Long = 0,
    positionMs: Long = 0,
  ) {
    val cleanToken = listenBrainzToken.trim()
    if (!listenBrainzEnabled || cleanToken.isBlank()) return
    scope.launch {
      if (isFinished) {
        echo.music.iad1tya.ui.screens.settings.ListenBrainzManager.submitFinished(
          context = this@MusicService,
          token = cleanToken,
          title = title,
          artistNames = artistNames,
          releaseName = releaseName,
          durationMs = durationMs,
          startMs = startMs,
          endMs = endMs,
        )
      } else {
        echo.music.iad1tya.ui.screens.settings.ListenBrainzManager.submitPlayingNow(
          context = this@MusicService,
          token = cleanToken,
          title = title,
          artistNames = artistNames,
          releaseName = releaseName,
          durationMs = durationMs,
          positionMs = positionMs,
        )
      }
    }
  }

  private fun currentPresenceSong(): Song? {
    val cached = currentSong.value
    if (cached != null) return cached
    val mediaId = player.currentMediaItem?.mediaId ?: return null
    return currentSong.value?.takeIf { it.id == mediaId }
  }

  private fun ensurePresenceManager() {
    if (DiscordPresenceManager.lastRpcStartTime != null && lastPresenceToken != null) {
      if (
        dataStore.get(EnableDiscordRPCKey, true) && dataStore.get(DiscordTokenKey, "").isNotBlank()
      ) {
        DiscordPresenceManager.restart()
      }
      return
    }

    scope.launch {
      if (!dataStore.get(EnableDiscordRPCKey, true)) {
        if (DiscordPresenceManager.lastRpcStartTime != null) {
          try {
            DiscordPresenceManager.stop()
          } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Failed stopping Discord RPC (disabled)")
          }
          lastPresenceToken = null
        }
        return@launch
      }

      val key = dataStore.get(DiscordTokenKey, "")
      if (key.isBlank()) {
        if (DiscordPresenceManager.lastRpcStartTime != null) {
          try {
            DiscordPresenceManager.stop()
          } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Failed stopping Discord RPC (empty token)")
          }
          lastPresenceToken = null
        }
        return@launch
      }

      if (DiscordPresenceManager.lastRpcStartTime != null && lastPresenceToken == key) {
        return@launch
      }

      try {
        DiscordPresenceManager.stop()
        DiscordPresenceManager.start(
          context = this@MusicService,
          token = key,
          songProvider = { currentPresenceSong() },
          positionProvider = { player.currentPosition },
          isPausedProvider = { !player.isPlaying },
        )
        lastPresenceToken = key
      } catch (ex: Exception) {
        Timber.tag(TAG).e(ex, "Failed to start presence manager")
      }
    }
  }

  private fun createDataSourceFactory(): DataSource.Factory {
    return ResolvingDataSource.Factory(DefaultDataSource.Factory(this, createCacheDataSource())) {
      dataSpec ->
      val mediaId = dataSpec.key ?: error("No media id")
      val resolutionGeneration = preferredAddonGeneration.get()
      val urlGeneration = songUrlGeneration(mediaId)
      if (mediaId.isLocalMediaId()) {
        val localUri = android.net.Uri.parse(mediaId)
        try {
          contentResolver.openFileDescriptor(localUri, "r")?.close()
        } catch (e: java.io.FileNotFoundException) {
          throw androidx.media3.common.PlaybackException(
            "Local file deleted",
            e,
            androidx.media3.common.PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
          )
        }
        return@Factory dataSpec
      }

      if (
        mediaId.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX) ||
          mediaId.startsWith(echo.music.iad1tya.data.sources.radio.HEARTHIS_MEDIA_PREFIX)
      ) {
        val resolvedUrl =
          echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.resolveStreamUrl(mediaId)
            ?: dataSpec.uri.toString().takeIf { it.startsWith("https://") }
            ?: throw PlaybackException(
              "Stream unavailable",
              null,
              PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            )
        return@Factory dataSpec
          .buildUpon()
          .setUri(resolvedUrl.toUri())
          .setFlags(dataSpec.flags or androidx.media3.datasource.DataSpec.FLAG_DONT_CACHE_IF_LENGTH_UNKNOWN)
          .build()
      }

      var shouldBypassCache = bypassCacheForQualityChange.contains(mediaId) || mediaId in brokenDownloads

      val cachedLength =
        androidx.media3.datasource.cache.ContentMetadata.getContentLength(
            downloadCache.getContentMetadata(mediaId),
          )
          .takeIf { it != androidx.media3.common.C.LENGTH_UNSET.toLong() }
          ?: -1L
      val isPinnedOffline = mediaId in downloadUtil.pinnedIds.value
      val isFullyDownloadedFast =
        (cachedLength > 0L && downloadCache.isCached(mediaId, 0, cachedLength)) ||
          com.music.echo.playback.ProgressiveTrackBufferer.isMarkedComplete(playerCache, mediaId)
      // Fast path for complete local/pinned downloads AND 100%-cached played songs (0 network bytes)!
      if (!shouldBypassCache && isFullyDownloadedFast) {
        if (mediaId == currentMediaMetadata.value?.id) {
          _activeAddonMediaId.value = null
        }
        scope.launch(Dispatchers.IO) { recoverSong(mediaId, isOfflinePlayback = true) }
        return@Factory dataSpec
      }

      val (dbFormat, dbSong) =
        runBlocking(Dispatchers.IO) {
          database.format(mediaId).firstOrNull() to database.song(mediaId).firstOrNull()
        }

      val isFullyDownloaded =
        when {
          isFullyDownloadedFast -> true
          cachedLength > 0L -> false
          dbFormat?.contentLength != null && dbFormat.contentLength > 0L ->
            downloadCache.isCached(mediaId, 0, dbFormat.contentLength)
          else ->
            downloadUtil.downloads.value[mediaId]?.state ==
              androidx.media3.exoplayer.offline.Download.STATE_COMPLETED &&
              downloadCache.getCachedSpans(mediaId).isNotEmpty()
        }

      val activeQualityInCache =
        songUrlCache.keys
          .find { it.startsWith("${mediaId}_") }
          ?.substringAfterLast("_")
          ?.let {
            runCatching { AudioQuality.valueOf(it) }.getOrNull()
          }
      val hasPartialPlayerCache =
        !shouldBypassCache &&
          runCatching { playerCache.getCachedSpans(mediaId).isNotEmpty() }.getOrDefault(false)
      val partialMeta = if (hasPartialPlayerCache) playerCache.getContentMetadata(mediaId) else null
      val recordedPartialQuality =
        partialMeta?.get(CACHE_QUALITY_KEY, null as String?)?.let {
          runCatching { AudioQuality.valueOf(it) }.getOrNull()
        }
      val recordedPartialSource =
        partialMeta?.get(CACHE_SOURCE_KEY, null as String?)
      val lockToPartialYouTube =
        hasPartialPlayerCache &&
          recordedPartialSource?.startsWith(CACHE_SOURCE_YOUTUBE) == true
      // Lock quality/source to existing partial bytes so resuming days later fetches only missing bytes.
      val lockedQuality = activeQualityInCache ?: recordedPartialQuality ?: getEffectiveAudioQuality()

      val preferExtensionAudio = preferExtensionAudioSnapshot
      val isDataSaver = dataSaverEnabledSnapshot
      val canUseAddon =
        !isDataSaver &&
          !lockToPartialYouTube &&
          (preferExtensionAudio || lockedQuality.permitsAddons()) &&
          addonAllowedFor(mediaId) &&
          losslessFitsNetwork(lockedQuality)
      val hasExtraSources = jioSaavnEnabledSnapshot
      val hasEnabledAddons = hasEnabledAddonsSnapshot || hasExtraSources
      val canBypassForAddon = canUseAddon && hasEnabledAddons
      if (hasEnabledAddons && !canUseAddon) {
        // Logged in release builds too: why a song plays from YouTube is otherwise invisible.
        val reason =
          when {
            isDataSaver -> "data saver"
            !(preferExtensionAudio || lockedQuality.permitsAddons()) -> "quality $lockedQuality"
            mixAvoidsLossless(mediaId) -> "the mix is on (lossless is too heavy to prefetch for it)"
            isRateLimitedRecently() -> "host paced us (429/503) less than 2 min ago"
            addonFallbackUntil.containsKey(mediaId) -> "its addon stream failed recently"
            addonStallCooldownRemainingMs() > 0L ->
              "playback stalled on lossless recently"
            else ->
              "throughput ${bandwidthMeter.bitrateEstimate / 1000} kbit/s below lossless " +
                "(quality $lockedQuality)"
          }
        android.util.Log.i("ExtensionManager", "Not using the addon for $mediaId: $reason")
      }

      val cachedStream =
        songUrlCache["${mediaId}_${lockedQuality.name}"]?.takeIf {
          it.expiresAtMs > System.currentTimeMillis()
        }

      if (!shouldBypassCache) {
        val playerCachedLength =
          androidx.media3.datasource.cache.ContentMetadata.getContentLength(
              playerCache.getContentMetadata(mediaId),
            )
            .takeIf { it != androidx.media3.common.C.LENGTH_UNSET.toLong() }
            ?: -1L
        val isFullyCachedLocally =
          (playerCachedLength > 0L && playerCache.isCached(mediaId, 0L, playerCachedLength)) ||
            com.music.echo.playback.ProgressiveTrackBufferer.isMarkedComplete(playerCache, mediaId)
        val isOfflineNow = echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value

        if (isFullyDownloaded || isFullyCachedLocally) {
          if (hasEnabledAddons && isFullyDownloaded) {
            android.util.Log.i(
              "ExtensionManager",
              "Not using the addon for $mediaId: it is downloaded",
            )
          }
          if (mediaId == currentMediaMetadata.value?.id) {
            _activeAddonMediaId.value = null
          }
          scope.launch(Dispatchers.IO) { recoverSong(mediaId, isOfflinePlayback = true) }
          return@Factory dataSpec
        }

        // Fast-fail offline when track is NOT complete locally (zero 14s timeout stall!).
        if (isOfflineNow && !mediaId.isLocalMediaId()) {
          throw PlaybackException(
            "Not available offline",
            null,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
          )
        }

        // If a cached stream exists, we only short-circuit if:
        // 1. It is already an addon stream, OR
        // 2. Addons are not active (so YouTube was expected)
        // A cached link is used only when it is from the source this song should play from now.
        // Verify playerCache metadata matches cachedStream source/mime so stale bytes never leak.
        val cacheMatchesStream =
          cachedStream != null &&
            runCatching {
              val spans = playerCache.getCachedSpans(mediaId)
              if (spans.isEmpty()) true
              else {
                val recSrc = playerCache.getContentMetadata(mediaId).get(CACHE_SOURCE_KEY, null as String?)
                val recMime = playerCache.getContentMetadata(mediaId).get(CACHE_MIME_KEY, null as String?)
                (cachedStream.sourceTag.isBlank() || recSrc == cachedStream.sourceTag) &&
                  (cachedStream.mimeType.isBlank() || recMime == null || recMime == cachedStream.mimeType)
              }
            }.getOrDefault(true)
        if (
          cacheMatchesStream &&
            cachedStream != null &&
            cachedStream.isFromExtension == canBypassForAddon &&
            (!mediaId.startsWith("addon_") || cachedStream.isFromExtension) &&
            isPreferredAddonGenerationCurrent(resolutionGeneration)
        ) {
          if (mediaId == currentMediaMetadata.value?.id) {
            syncActiveAddonState(mediaId)
          }
          if (
            downloadCache.isCached(
              mediaId,
              dataSpec.position,
              if (dataSpec.length >= 0) dataSpec.length else 1,
            )
          ) {
            scope.launch(Dispatchers.IO) { recoverSong(mediaId, isOfflinePlayback = true) }
            return@Factory cachedStream.resolve(dataSpec)
          }

          if (playerCache.isCached(mediaId, dataSpec.position, CHUNK_LENGTH)) {
            scope.launch(Dispatchers.IO) { recoverSong(mediaId, isOfflinePlayback = true) }
            return@Factory cachedStream.resolve(dataSpec)
          }

          scope.launch(Dispatchers.IO) { recoverSong(mediaId, isOfflinePlayback = true) }
          return@Factory cachedStream.resolve(dataSpec)
        }
      } else {
        Timber.tag("MusicService").i("BYPASSING CACHE for $mediaId due to quality change")
      }

      Timber.tag("MusicService").i("FETCHING STREAM: $mediaId | quality=$lockedQuality")
      val resolveStartMs = android.os.SystemClock.elapsedRealtime()
      val traceSteps = mutableListOf<String>()
      var isAddonStream = false
      var resolvedProviderTag: String? = null
      val playbackData =
        runBlocking(Dispatchers.IO) {
          withTimeoutOrNull(12_000L) {
            if (mediaId.startsWith("navidrome_")) {
              val rawId = mediaId.removePrefix("navidrome_")
              val streamUrl = navidromeRepository.getStreamUrl(rawId)
              if (streamUrl != null) {
                isAddonStream = true
                resolvedProviderTag = "navidrome:flac"
                traceSteps.add("navidrome:ok")
                return@withTimeoutOrNull Result.success(
                  PlaybackData(
                    audioConfig = null,
                    videoDetails = null,
                    playbackTracking = null,
                    format =
                      PlayerResponse.StreamingData.Format(
                        itag = 0,
                        url = streamUrl,
                        mimeType = "audio/flac",
                        bitrate = 1411000,
                        width = null,
                        height = null,
                        contentLength = null,
                        quality = "Lossless (Subsonic)",
                        fps = null,
                        qualityLabel = null,
                        averageBitrate = 1411000,
                        audioQuality = "AUDIO_QUALITY_LOSSLESS",
                        approxDurationMs = null,
                        audioSampleRate = 44100,
                        audioChannels = 2,
                        loudnessDb = null,
                        lastModified = null,
                        signatureCipher = null,
                        cipher = null,
                        audioTrack = null,
                      ),
                    streamUrl = streamUrl,
                    streamExpiresInSeconds = 86400,
                    headers = mapOf(),
                  ),
                )
              }
            } else if (mediaId.startsWith("jellyfin_")) {
              val rawId = mediaId.removePrefix("jellyfin_")
              val streamUrl = jellyfinRepository.getStreamUrl(rawId)
              if (streamUrl != null) {
                isAddonStream = true
                resolvedProviderTag = "jellyfin:flac"
                traceSteps.add("jellyfin:ok")
                return@withTimeoutOrNull Result.success(
                  PlaybackData(
                    audioConfig = null,
                    videoDetails = null,
                    playbackTracking = null,
                    format =
                      PlayerResponse.StreamingData.Format(
                        itag = 0,
                        url = streamUrl,
                        mimeType = "audio/flac",
                        bitrate = 1411000,
                        width = null,
                        height = null,
                        contentLength = null,
                        quality = "Lossless (Jellyfin)",
                        fps = null,
                        qualityLabel = null,
                        averageBitrate = 1411000,
                        audioQuality = "AUDIO_QUALITY_LOSSLESS",
                        approxDurationMs = null,
                        audioSampleRate = 44100,
                        audioChannels = 2,
                        loudnessDb = null,
                        lastModified = null,
                        signatureCipher = null,
                        cipher = null,
                        audioTrack = null,
                      ),
                    streamUrl = streamUrl,
                    streamExpiresInSeconds = 86400,
                    headers = mapOf(),
                  ),
                )
              }
            }

            val dbSong = database.song(mediaId).firstOrNull()
            // Read lock-free snapshot updated on Main to prevent Main <-> ExoPlayer loader deadlock.
            val queueItem = queueMetadataSnapshot[mediaId]
            val queueMeta = queueItem?.metadata
            val queueMediaMetadata = queueItem?.mediaMetadata
            // Last resort only when it really is the same track.
            val trackedMeta = trackedMediaItem?.takeIf { it.mediaId == mediaId }?.mediaMetadata
            val knownTitle =
              dbSong?.song?.title
                ?: queueMeta?.title?.takeIf { it.isNotBlank() }
                ?: queueMediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
                ?: trackedMeta?.title?.toString()
            val knownArtist =
              dbSong?.artists?.joinToString { it.name }?.replace(" - Topic", "")
                ?: queueMeta?.artists?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() }
                ?: queueMediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() }
                ?: trackedMeta?.artist?.toString()
            val knownDuration =
              dbSong?.song?.duration?.let { if (it > 0) it * 1000L else null }
                ?: queueMeta?.duration?.takeIf { it > 0 }?.times(1000L)
                ?: trackedDurationMs.takeIf { trackedMediaItem?.mediaId == mediaId && it > 0 }

            val isPodcastEpisode =
              PodcastProgress.get(mediaId) != null ||
                (queueMeta != null && PodcastProgress.isPodcastPlayback(queueMeta, knownDuration ?: 0L))

            val saavnEnabled = dataStore.get(JioSaavnSourceEnabledKey, true)
            val saavnWasOnCooldown = ExtraAudioSources.saavnCooldownRemainingMs() > 0L
            var saavnAttempted = false
            var fallbackNon320Stream: com.music.echo.extensions.AddonStreamResponse? = null
            var extStream: com.music.echo.extensions.AddonStreamResponse? = null
            if (canUseAddon && hasEnabledAddons && !isPodcastEpisode) {
              val addonStart = android.os.SystemClock.elapsedRealtime()
              val addonCandidate =
                if (extensionManager.hasEnabledAddons()) {
                  withTimeoutOrNull(3_500L) {
                    extensionManager.resolveStream(
                      knownTitle,
                      knownArtist,
                      knownDuration,
                      mediaId,
                      dataStore.get(PreferredAudioAddonIdKey, "").takeIf { it.isNotBlank() },
                    )
                  }
                } else null
              if (extensionManager.hasEnabledAddons()) {
                val ms = android.os.SystemClock.elapsedRealtime() - addonStart
                traceSteps.add("addon:${if (addonCandidate != null) "ok" else "miss"}@${ms}ms")
              }
              if (addonCandidate != null) {
                extStream = addonCandidate
              } else if (saavnEnabled) {
                saavnAttempted = true
                val sStart = android.os.SystemClock.elapsedRealtime()
                val saavnCandidate =
                  withTimeoutOrNull(2_500L) {
                    ExtraAudioSources.resolveAsAddonStream(
                      title = knownTitle,
                      artist = knownArtist,
                      durationMs = knownDuration,
                      enableJioSaavn = true,
                      pinnedSaavnId =
                        echo.music.iad1tya.data.sources.TrackSourceOverrideStore.getPinnedSaavnId(
                          mediaId,
                        ),
                    )
                  }
                val ms = android.os.SystemClock.elapsedRealtime() - sStart
                traceSteps.add("saavn:${saavnCandidate?.quality ?: "miss"}@${ms}ms")
                if (isSaavn320(saavnCandidate)) {
                  extStream = saavnCandidate
                } else {
                  fallbackNon320Stream = saavnCandidate
                }
              }
            }
            if (extStream == null && fallbackNon320Stream == null && canUseAddon && hasEnabledAddons && extensionManager.isPacing()) {
              markAddonFailed(mediaId, paced = true)
              traceSteps.add("addon:pacing")
              android.util.Log.i(
                "ExtensionManager",
                "Add-on lookup for $mediaId hit host pacing: playing it from YouTube",
              )
            }
            Timber.tag("MusicService")
              .d(
                "ADDON STREAM RESULT: url=${extStream?.url} format=${extStream?.format} quality=${extStream?.quality} audioQuality=${extStream?.audioQuality}",
              )
            if (extStream != null) {
              isAddonStream = true
              resolvedProviderTag = extStream.sourceTag
              Result.success(addonStreamToPlaybackData(extStream))
            } else if (mediaId.startsWith("addon_")) {
              throw PlaybackException(
                "This add-on track could not be resolved. Enable its audio extension or choose another source.",
                null,
                PlaybackException.ERROR_CODE_REMOTE_ERROR,
              )
            } else if (cachedStream != null && !cachedStream.isFromExtension) {
              traceSteps.add("yt:cache_hit")
              Result.success(
                PlaybackData(
                  audioConfig = null,
                  videoDetails = null,
                  playbackTracking = null,
                  format =
                    PlayerResponse.StreamingData.Format(
                      itag = cachedStream.itag,
                      url = cachedStream.url,
                      mimeType = cachedStream.mimeType.ifBlank { "audio/webm" },
                      bitrate = if (cachedStream.bitrate > 0) cachedStream.bitrate else 160000,
                      width = null,
                      height = null,
                      contentLength = cachedStream.contentLength,
                      quality = lockedQuality.name,
                      fps = null,
                      qualityLabel = null,
                      averageBitrate = if (cachedStream.bitrate > 0) cachedStream.bitrate else 160000,
                      audioQuality = "AUDIO_QUALITY_MEDIUM",
                      approxDurationMs = null,
                      audioSampleRate = 48000,
                      audioChannels = 2,
                      loudnessDb = null,
                      lastModified = null,
                      signatureCipher = null,
                      cipher = null,
                      audioTrack = null,
                    ),
                  streamUrl = cachedStream.url,
                  streamExpiresInSeconds =
                    ((cachedStream.expiresAtMs - System.currentTimeMillis()) / 1000L)
                      .coerceAtLeast(60L)
                      .toInt(),
                  headers = cachedStream.headers,
                ),
              )
            } else {
              // Single-flight coalescing: await an in-flight preload/mix resolution instead of duplicating work.
              val sfKey = "$mediaId:${lockedQuality.name}:${echo.music.iad1tya.data.sources.TrackSourceOverrideStore.get(mediaId)?.mode?.name ?: "AUTO"}"
              val ytStart = android.os.SystemClock.elapsedRealtime()
              val ytBudgetMs = if (fallbackNon320Stream != null) 4_500L else 7_000L
              val existingFlight = inFlightResolutions[sfKey]
              val flight =
                existingFlight
                  ?: scope.async(Dispatchers.IO) {
                    try {
                      YTPlayerUtils.playerResponseForPlayback(
                        videoId = mediaId,
                        audioQuality = youtubeQualityFor(lockedQuality),
                        connectivityManager = connectivityManager,
                      )
                    } finally {
                      inFlightResolutions.remove(sfKey)
                    }
                  }.also { inFlightResolutions.putIfAbsent(sfKey, it) }
              val ytResult =
                withTimeoutOrNull(ytBudgetMs) { flight.await() }
                  ?: Result.failure(java.util.concurrent.TimeoutException("YouTube lookup timed out"))
              val ytMs = android.os.SystemClock.elapsedRealtime() - ytStart
              val ytData = ytResult.getOrNull()
              traceSteps.add("yt:${if (ytData != null) "${ytData.format.itag}@${ytMs}ms" else "fail@${ytMs}ms"}")
              when {
                ytData != null && YTPlayerUtils.isHighTierAudioFormat(ytData.format.itag, ytData.format.bitrate) ->
                  ytResult
                ytData != null && ytData.format.bitrate < YT_LOW_BITRATE_FALLBACK_BPS && !saavnAttempted && !isDataSaver && saavnEnabled && !isPodcastEpisode && !echo.music.iad1tya.data.sources.TrackSourceOverrideStore.isForceYouTube(mediaId) -> {
                  val sStart = android.os.SystemClock.elapsedRealtime()
                  val saavnFallback =
                    withTimeoutOrNull(2_500L) {
                      ExtraAudioSources.resolveAsAddonStream(
                        title = knownTitle,
                        artist = knownArtist,
                        durationMs = knownDuration,
                        enableJioSaavn = true,
                        pinnedSaavnId =
                          echo.music.iad1tya.data.sources.TrackSourceOverrideStore.getPinnedSaavnId(
                            mediaId,
                          ),
                      )
                    }
                  traceSteps.add("saavn_upgrade:${saavnFallback?.quality ?: "miss"}@${android.os.SystemClock.elapsedRealtime() - sStart}ms")
                  if (isSaavn320(saavnFallback)) {
                    isAddonStream = true
                    resolvedProviderTag = saavnFallback!!.sourceTag
                    Result.success(addonStreamToPlaybackData(saavnFallback))
                  } else {
                    ytResult
                  }
                }
                ytData == null && fallbackNon320Stream != null -> {
                  isAddonStream = true
                  resolvedProviderTag = fallbackNon320Stream.sourceTag
                  Result.success(addonStreamToPlaybackData(fallbackNon320Stream))
                }
                ytData == null && (!saavnAttempted || saavnWasOnCooldown) && !isDataSaver && saavnEnabled && !isPodcastEpisode && !echo.music.iad1tya.data.sources.TrackSourceOverrideStore.isForceYouTube(mediaId) -> {
                  // YouTube failed across all clients — bypass cooldown once for last-resort rescue.
                  val rStart = android.os.SystemClock.elapsedRealtime()
                  val rescueStream =
                    withTimeoutOrNull(2_500L) {
                      ExtraAudioSources.resolveAsAddonStream(
                        title = knownTitle,
                        artist = knownArtist,
                        durationMs = knownDuration,
                        enableJioSaavn = true,
                        pinnedSaavnId =
                          echo.music.iad1tya.data.sources.TrackSourceOverrideStore.getPinnedSaavnId(
                            mediaId,
                          ),
                        bypassCooldown = true,
                      )
                    }
                  traceSteps.add("saavn_rescue:${rescueStream?.quality ?: "miss"}@${android.os.SystemClock.elapsedRealtime() - rStart}ms")
                  if (rescueStream != null) {
                    isAddonStream = true
                    resolvedProviderTag = rescueStream.sourceTag
                    Result.success(addonStreamToPlaybackData(rescueStream))
                  } else {
                    ytResult
                  }
                }
                else -> ytResult
              }
            }
          } ?: Result.failure(java.util.concurrent.TimeoutException("Stream resolution exceeded 12s budget"))
        }
          .getOrElse { throwable ->
            when (throwable) {
              is PlaybackException -> throw throwable
              is java.net.ConnectException,
              is java.net.UnknownHostException -> {
                throw PlaybackException(
                  getString(R.string.error_no_internet),
                  throwable,
                  PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                )
              }
              is java.net.SocketTimeoutException -> {
                throw PlaybackException(
                  getString(R.string.error_timeout),
                  throwable,
                  PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                )
              }
              else ->
                throw PlaybackException(
                  getString(R.string.error_unknown),
                  throwable,
                  PlaybackException.ERROR_CODE_REMOTE_ERROR,
                )
            }
          }

      if (!isPreferredAddonGenerationCurrent(resolutionGeneration)) {
        throw PlaybackException(
          "Audio source changed while resolving the stream.",
          null,
          PlaybackException.ERROR_CODE_REMOTE_ERROR,
        )
      }
      val nonNullPlayback = requireNotNull(playbackData) { getString(R.string.error_unknown) }
      run {
        val format = nonNullPlayback.format
        val sourceTag =
          StreamReliabilityPolicy.computeSourceTag(
            fromAddon = isAddonStream,
            mimeType = format.mimeType,
            bitrate = format.bitrate,
            quality = lockedQuality,
            explicitProviderTag = resolvedProviderTag,
          )
        val cleanMime = format.mimeType.substringBefore(';').trim().lowercase()

        var targetCacheKey = mediaId

        if (dbFormat != null && shouldBypassCache) {
          Timber.tag(TAG).i("Bypassed cache. Using custom cache key to prevent intercept.")
          targetCacheKey = "${mediaId}_diff"
        }

        val loudnessDb = nonNullPlayback.audioConfig?.loudnessDb
        val perceptualLoudnessDb = nonNullPlayback.audioConfig?.perceptualLoudnessDb
        val mergedLoudnessDb =
          StreamReliabilityPolicy.resolveMergedLoudness(
            isFromAddonFallback = isAddonStream,
            incomingLoudnessDb = loudnessDb,
            existingLoudnessDb = dbFormat?.loudnessDb,
          )
        val mergedPerceptualDb =
          StreamReliabilityPolicy.resolveMergedLoudness(
            isFromAddonFallback = isAddonStream,
            incomingLoudnessDb = perceptualLoudnessDb,
            existingLoudnessDb = dbFormat?.perceptualLoudnessDb,
          )
        val mergedPlaybackUrl =
          StreamReliabilityPolicy.resolveMergedPlaybackUrl(
            incomingPlaybackUrl = nonNullPlayback.playbackTracking?.videostatsPlaybackUrl?.baseUrl,
            existingPlaybackUrl = dbFormat?.playbackUrl,
          )

        // When playing an addon/cloud FLAC stream, parse ReplayGain from cached header bytes if available.
        if (isAddonStream && cleanMime.contains("flac") && loudnessDb == null) {
          scope.launch(Dispatchers.IO) {
            runCatching {
              val ds = echo.music.iad1tya.playback.audio.CacheMediaDataSource(playerCache, mediaId)
              if (ds.isUsable) {
                val buf = ByteArray(minOf(128 * 1024, ds.size.toInt().coerceAtLeast(1)))
                val n = ds.readAt(0L, buf, 0, buf.size)
                ds.close()
                if (n > 16) {
                  echo.music.iad1tya.localmedia.ReplayGainTagParser.parseLoudnessDb(buf, n)?.let { rg ->
                    fallbackLoudnessCache[mediaId] = rg
                    if (currentMediaMetadata.value?.id == mediaId) setupLoudnessEnhancer()
                  }
                }
              }
            }
          }
        }

        Timber.tag(TAG)
          .d(
            "Storing format for $mediaId (source=$sourceTag) with loudnessDb=$mergedLoudnessDb, perceptual=$mergedPerceptualDb",
          )

        if (!isFullyDownloaded) {
          database.query {
            upsert(
              FormatEntity(
                id = mediaId,
                itag = format.itag,
                mimeType = format.mimeType.split(";")[0],
                codecs =
                  if (format.mimeType.contains("flac", ignoreCase = true)) "flac"
                  else if (format.mimeType.contains("alac", ignoreCase = true)) "alac"
                  else
                    format.mimeType
                      .substringAfter("codecs=", "\"\"")
                      .substringBefore(";")
                      .removeSurrounding("\"")
                      .takeIf { it.isNotEmpty() } ?: "unknown",
                bitrate = format.bitrate,
                sampleRate = format.audioSampleRate,
                contentLength = format.contentLength ?: 0L,
                loudnessDb = mergedLoudnessDb,
                perceptualLoudnessDb = mergedPerceptualDb,
                playbackUrl = mergedPlaybackUrl,
              ),
            )
          }
        }
        scope.launch(Dispatchers.IO) { recoverSong(mediaId, nonNullPlayback) }

        val stream =
          ResolvedStream.from(
            playbackData = nonNullPlayback,
            isFromExtension = isAddonStream,
            sourceTag = sourceTag,
          )
        if (
          !cacheStreamIfCurrentPreferredAddonGeneration(
            resolutionGeneration,
            "${mediaId}_${lockedQuality.name}",
            stream,
            mediaId,
            urlGeneration,
          )
        ) {
          throw PlaybackException(
            "Audio source changed while resolving the stream.",
            null,
            PlaybackException.ERROR_CODE_REMOTE_ERROR,
          )
        }
        if (targetCacheKey == mediaId && !isFullyDownloaded) {
          claimPlayerCache(
            mediaId = mediaId,
            fromAddon = isAddonStream,
            savedCodec = dbFormat?.codecs,
            quality = lockedQuality,
            itag = format.itag,
            contentLength = format.contentLength,
            sourceTag = sourceTag,
            mimeType = cleanMime,
          )
        } else if (targetCacheKey != mediaId) {
          // Replace the unpinned old entry so subsequent chunk opens/seeks do not revert to stale bytes.
          removeCachedIfUnpinned(mediaId)
          targetCacheKey = mediaId
          claimPlayerCache(
            mediaId = mediaId,
            fromAddon = isAddonStream,
            savedCodec = dbFormat?.codecs,
            quality = lockedQuality,
            itag = format.itag,
            contentLength = format.contentLength,
            sourceTag = sourceTag,
            mimeType = cleanMime,
          )
        }
        bypassCacheForQualityChange.remove(mediaId)
        activeTrackSourceSnapshot = sourceTag
        activeStreamTrace.value =
          StreamReliabilityPolicy.StreamTraceSnapshot(
            mediaId = mediaId,
            activeSource = sourceTag,
            mimeType = cleanMime,
            bitrate = format.bitrate,
            itag = format.itag,
            cacheState = if (shouldBypassCache) "BYPASS" else "MISS",
            fallbackChain = traceSteps,
            loudnessDb = fallbackLoudnessCache[mediaId] ?: mergedLoudnessDb ?: mergedPerceptualDb,
            appliedGainMb = 0,
            totalElapsedMs = android.os.SystemClock.elapsedRealtime() - resolveStartMs,
          )
        return@Factory stream.resolve(dataSpec.buildUpon().setKey(targetCacheKey).build())
      }
    }
  }

  private fun createMediaSourceFactory() =
    DefaultMediaSourceFactory(
      createDataSourceFactory(),
      androidx.media3.extractor.DefaultExtractorsFactory(),
    )

  private fun createRenderersFactory(
    eqProcessor: CustomEqualizerAudioProcessor,
    silenceProcessor: SilenceDetectorAudioProcessor,
    duckProcessor: AutomixDuckAudioProcessor,
    stereoWidener: StereoWidenerAudioProcessor,
    spatialReverb: SpatialReverbAudioProcessor,
  ) =
    object : DefaultRenderersFactory(this) {
        override fun buildAudioSink(
          context: Context,
          enableFloatOutput: Boolean,
          enableAudioTrackPlaybackParams: Boolean,
        ): androidx.media3.exoplayer.audio.AudioSink {
          val defaultSink =
            DefaultAudioSink.Builder(this@MusicService)
              .setEnableFloatOutput(enableFloatOutput)
              .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
              // A deeper output buffer (~0.75-1.2 s instead of ~0.25): the analysis and the render
              // allocate tens of megabytes, and a garbage collection held the playback thread for
              // 270 ms, heard as a gap of a fraction of a second several times an evening.
              .setAudioTrackBufferSizeProvider(
                androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider.Builder()
                  .setMinPcmBufferDurationUs(750_000)
                  .setMaxPcmBufferDurationUs(1_200_000)
                  .build()
              )
              .setAudioProcessorChain(
                DefaultAudioSink.DefaultAudioProcessorChain(
                  arrayOf(
                    eqProcessor,
                    duckProcessor,
                    silenceProcessor,
                    stereoWidener,
                    spatialReverb,
                  ),
                  SilenceSkippingAudioProcessor(2_000_000, 20_000, 256),
                  SonicAudioProcessor(),
                ),
              )
              .build()

          val mixSink =
            echo.music.iad1tya.playback.mix.MixAudioSink(
                defaultSink,
                echo.music.iad1tya.playback.mix.MixEngine(echo.music.iad1tya.playback.mix.MixAudioSink.MIX_RATE),
              )
              .also {
                it.mixMode = automixEnabled
                it.onEvent = { event -> automixLog(event) }
                // Who normalizes the songs changes with it (see setupLoudnessEnhancer).
                it.onMixFormat = { scope.launch { setupLoudnessEnhancer() } }
                lastBuiltMixSink = it
              }

          val usbSink =
            UsbDacAudioSink(
              driver = usbAudioDriver,
              dacConnectionProvider = {
                usbDacManager.activeDacFlow.value as? echo.music.usbaudio.DacDeviceState.Connected
              },
            )
              .also {
                it.setDeviceVolumeMultiplier(computeUsbDacVolumeMultiplier())
                usbDacSinks.add(it)
              }

          return AudioSinkSelector.createRoutingSink(
            defaultAudioSink = mixSink,
            usbDacAudioSink = usbSink,
            isBitPerfectActive = {
              val dacConnected =
                usbDacManager.activeDacFlow.value is echo.music.usbaudio.DacDeviceState.Connected
              isBitPerfectEnabled && dacConnected
            },
          )
        }
      }
      .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

  override fun onPlaybackStatsReady(
    eventTime: AnalyticsListener.EventTime,
    playbackStats: PlaybackStats,
  ) {
    val mediaItem = eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window()).mediaItem
    val historyDurationMs = dataStore[HistoryDuration]?.times(1000f) ?: 30000f

    if (
      playbackStats.totalPlayTimeMs >= historyDurationMs &&
        !dataStore.get(PauseListenHistoryKey, false)
    ) {
      val eventContext = resolvePlaybackContextForEvent()
      database.query {
        incrementTotalPlayTime(mediaItem.mediaId, playbackStats.totalPlayTimeMs)
        try {
          insert(
            Event(
              songId = mediaItem.mediaId,
              timestamp = LocalDateTime.now(),
              playTime = playbackStats.totalPlayTimeMs,
              contextType = eventContext?.type,
              contextId = eventContext?.id,
              contextTitle = eventContext?.title,
              contextSubtitle = eventContext?.subtitle,
              contextThumbnailUrl = eventContext?.thumbnailUrl,
            ),
          )
        } catch (e: SQLException) {
          Timber.tag(TAG).w(e, "Failed recording playback Event for ${mediaItem.mediaId}")
        }
      }

      val meta = mediaItem.metadata
      val title = meta?.title ?: mediaItem.mediaMetadata.title?.toString().orEmpty()
      val artist =
        meta?.artists?.joinToString(", ") { it.name }
          ?: mediaItem.mediaMetadata.artist?.toString().orEmpty()
      val window = eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window())
      val durationMs =
        if (window.durationMs > 0 && window.durationMs != C.TIME_UNSET) {
          window.durationMs
        } else {
          meta?.duration?.takeIf { it > 0 }?.toLong()?.times(1000L) ?: 0L
        }
      val completed =
        if (durationMs > 0L) {
          (playbackStats.totalPlayTimeMs.toFloat() / durationMs.toFloat()) >= 0.85f
        } else {
          playbackStats.totalPlayTimeMs >= historyDurationMs
        }
      scope.launch(Dispatchers.IO) {
        songPlayStatsRepository.recordListenedMs(
          title = title,
          artist = artist,
          videoId = mediaItem.mediaId,
          artworkUrl = meta?.thumbnailUrl ?: mediaItem.mediaMetadata.artworkUri?.toString(),
          listenedMs = playbackStats.totalPlayTimeMs,
          completed = completed,
        )
        if (completed && dataStore.get(AutoDownloadOnListenKey, false)) {
          // Only cache tracks with repeated completed listens and recent activity.
          // Failed *automatic* downloads stay eligible so enqueueAutomaticDownload can retry them.
          // Every other existing entry is excluded: queued, downloading, paused, completed and
          // removing ones, and any manual download (failed or not), which stays the user's own.
          // A removed song becomes eligible again on a later listen once the removal has completed.
          val downloads = downloadUtil.downloads.value
          val candidates =
            songPlayStatsRepository.automaticDownloadCandidates(
              sinceMillis = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L,
              isExcluded = { songId ->
                // Non-YouTube IDs (e.g. local tracks) can never be downloaded, so keep them from
                // filling the candidate window; enqueueAutomaticDownload still checks as a guard.
                val download = downloads[songId]
                val retryableAutomatic =
                  download != null &&
                    download.state == androidx.media3.exoplayer.offline.Download.STATE_FAILED &&
                    DownloadUtil.isAutomaticDownload(download)
                !YOUTUBE_VIDEO_ID.matches(songId) || (download != null && !retryableAutomatic)
              },
              // Unlimited cap (0): return every eligible candidate. A configured cap keeps the
              // bounded window; enqueueAutomaticDownload enforces the cap itself.
              limit =
                if (dataStore.get(AutoDownloadLimitKey, 25) <= 0) Int.MAX_VALUE else 1000,
            )
          candidates.forEach { candidate ->
            candidate.videoId?.takeIf { it.isNotBlank() }?.let { songId ->
              enqueueAutomaticDownload(songId, candidate.title)
            }
          }
        }
      }
    }

    if (
      playbackStats.totalPlayTimeMs >= historyDurationMs &&
        !dataStore.get(PauseListenHistoryKey, false) &&
        !YouTube.cookie.isNullOrEmpty()
    ) {
      scope.launch(Dispatchers.IO) {
        val playbackUrl =
          database.format(mediaItem.mediaId).first()?.playbackUrl
            ?: YTPlayerUtils.playerResponseForMetadata(mediaItem.mediaId, null)
              .getOrNull()
              ?.playbackTracking
              ?.videostatsPlaybackUrl
              ?.baseUrl
        playbackUrl?.let {
          YouTube.registerPlayback(null, it).onFailure { reportException(it) }
        }
      }
    }
  }

  private fun captureQueueSnapshot(): QueueDiskSnapshot? {
    if (!queueRestored || !::player.isInitialized || player.mediaItemCount == 0) return null
    val timeline = player.currentTimeline
    val shuffledIndicesList =
      if (!timeline.isEmpty && player.shuffleModeEnabled) {
        val indices = mutableListOf<Int>()
        var index = timeline.getFirstWindowIndex(true)
        while (index != androidx.media3.common.C.INDEX_UNSET) {
          indices.add(index)
          index =
            timeline.getNextWindowIndex(
              index,
              androidx.media3.common.Player.REPEAT_MODE_OFF,
              true,
            )
        }
        indices
      } else null

    // Persist all queue items (including injected Smart Shuffle tracks) so their exact order
    // and "Recommended" badges survive process kill & restart cleanly via PERSISTENT_QUEUE_META_FILE.
    val itemsToPersist = mutableListOf<echo.music.iad1tya.models.MediaMetadata>()
    for (i in 0 until player.mediaItemCount) {
      val meta = player.getMediaItemAt(i).metadata ?: continue
      itemsToPersist.add(meta)
    }
    val persistedCurrentIdx =
      player.currentMediaItemIndex.coerceIn(0, (itemsToPersist.size - 1).coerceAtLeast(0))
    val persistQueue =
      currentQueue
        .toPersistQueue(
          title = queueTitle,
          items = itemsToPersist,
          mediaItemIndex = persistedCurrentIdx,
          position = player.currentPosition,
        )
        .copy(shuffledIndices = shuffledIndicesList)

    val persistAutomix =
      PersistQueue(
        title = "automix",
        items = automixItems.value.mapNotNull { it.metadata },
        mediaItemIndex = 0,
        position = 0,
      )

    val persistPlayerState =
      PersistPlayerState(
        playWhenReady = player.playWhenReady,
        repeatMode = player.repeatMode,
        shuffleModeEnabled = player.shuffleModeEnabled,
        volume = restorePlayerVolume(playerVolume.value),
        currentPosition = player.currentPosition,
        currentMediaItemIndex = player.currentMediaItemIndex,
        playbackState = player.playbackState,
      )

    val metaObj = org.json.JSONObject()
    val manualArr = org.json.JSONArray()
    val recommendedArr = org.json.JSONArray()
    if (!timeline.isEmpty && (manualQueueUids.isNotEmpty() || recommendedQueueUids.isNotEmpty())) {
      val win = Timeline.Window()
      val uidToIdx = HashMap<Any, Int>(timeline.windowCount)
      for (i in 0 until timeline.windowCount) {
        timeline.getWindow(i, win)
        uidToIdx[win.uid] = i
      }
      manualQueueUids.forEach { uid -> uidToIdx[uid]?.let { manualArr.put(it) } }
      recommendedQueueUids.forEach { uid -> uidToIdx[uid]?.let { recommendedArr.put(it) } }
    }
    val playedArr = org.json.JSONArray()
    sessionPlayedMediaIds.forEach { playedArr.put(it) }
    metaObj.put("manualIndices", manualArr)
    metaObj.put("recommendedIndices", recommendedArr)
    metaObj.put("playedIds", playedArr)

    val mixText = if (mixOn.value) "on ${if (mixPickBest.value) "best" else "order"}" else "off"
    return QueueDiskSnapshot(
      persistQueue = persistQueue,
      persistAutomix = persistAutomix,
      persistPlayerState = persistPlayerState,
      metaJson = metaObj.toString(),
      mixText = mixText,
    )
  }

  private fun writeQueueSnapshot(snapshot: QueueDiskSnapshot) {
    runCatching {
      writeAtomicFile(filesDir.resolve(PERSISTENT_QUEUE_FILE)) { fos ->
        java.io.BufferedOutputStream(fos).use { bos ->
          ObjectOutputStream(bos).use { oos -> oos.writeObject(snapshot.persistQueue) }
        }
      }
      Timber.tag(TAG).d("Queue saved successfully")
    }
      .onFailure {
        Timber.tag(TAG).e(it, "Failed to save queue")
        reportException(it)
      }

    runCatching {
      writeAtomicFile(filesDir.resolve(PERSISTENT_AUTOMIX_FILE)) { fos ->
        java.io.BufferedOutputStream(fos).use { bos ->
          ObjectOutputStream(bos).use { oos -> oos.writeObject(snapshot.persistAutomix) }
        }
      }
      Timber.tag(TAG).d("Automix saved successfully")
    }
      .onFailure {
        Timber.tag(TAG).e(it, "Failed to save automix")
        reportException(it)
      }

    // Whether this queue plays mixed: an interruption (the app closed by the system, the car
    // turned off) restored the queue but not the Mix, and it went on with plain crossfades.
    // Persist manualQueueUids indices & sessionPlayedMediaIds in a sidecar JSON file
    // (zero Java serialization risk when upgrading from older app versions).
    runCatching {
      writeAtomicFile(filesDir.resolve(PERSISTENT_QUEUE_META_FILE)) { fos ->
        java.io.BufferedOutputStream(fos).use { bos ->
          bos.write(snapshot.metaJson.toByteArray(Charsets.UTF_8))
        }
      }
    }

    runCatching {
      writeAtomicFile(filesDir.resolve(PERSISTENT_MIX_FILE)) { fos ->
        java.io.BufferedOutputStream(fos).use { bos ->
          bos.write(snapshot.mixText.toByteArray(Charsets.UTF_8))
        }
      }
    }

    runCatching {
      writeAtomicFile(filesDir.resolve(PERSISTENT_PLAYER_STATE_FILE)) { fos ->
        java.io.BufferedOutputStream(fos).use { bos ->
          ObjectOutputStream(bos).use { oos -> oos.writeObject(snapshot.persistPlayerState) }
        }
      }
      Timber.tag(TAG).d("Player state saved successfully")
    }
      .onFailure {
        Timber.tag(TAG).e(it, "Failed to save player state")
        reportException(it)
      }
  }

  private fun enqueueQueueSnapshotWrite(snapshot: QueueDiskSnapshot) {
    latestQueueSnapshot = snapshot
    if (!pendingQueueWrite.compareAndSet(false, true)) return
    runCatching {
      queueSaveExecutor.execute {
        try {
          while (true) {
            val next = latestQueueSnapshot
            latestQueueSnapshot = null
            if (next != null) writeQueueSnapshot(next)
            pendingQueueWrite.set(false)
            if (latestQueueSnapshot == null || !pendingQueueWrite.compareAndSet(false, true)) {
              break
            }
          }
        } catch (e: Exception) {
          pendingQueueWrite.set(false)
          Timber.tag(TAG).e(e, "Error during background queue save")
          reportException(e)
        }
      }
    }.onFailure {
      pendingQueueWrite.set(false)
    }
  }

  private fun saveQueueToDisk(immediate: Boolean = false) {
    if (!queueRestored) {
      Timber.tag(TAG).d("Skipping saveQueueToDisk - queue has not been restored yet")
      return
    }
    if (!::player.isInitialized || player.mediaItemCount == 0) {
      Timber.tag(TAG).d("Skipping saveQueueToDisk - no media items in player")
      return
    }

    if (immediate) {
      queueSaveDebounceJob?.cancel()
      queueSaveDebounceJob = null
      try {
        val snap = captureQueueSnapshot() ?: return
        enqueueQueueSnapshotWrite(snap)
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Error capturing queue snapshot")
        reportException(e)
      }
      return
    }

    queueSaveDebounceJob?.cancel()
    queueSaveDebounceJob =
      scope.launch(Dispatchers.Main) {
        delay(400L)
        try {
          val snap = captureQueueSnapshot() ?: return@launch
          enqueueQueueSnapshotWrite(snap)
        } catch (e: Exception) {
          Timber.tag(TAG).e(e, "Error capturing debounced queue snapshot")
          reportException(e)
        }
      }
  }

  override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
    super.onConfigurationChanged(newConfig)
    dynamicIslandController?.onConfigurationChanged()
  }

  override fun onDestroy() {
    isRunning = false
    isServiceDestroyed = true
    val lastWidgetProgress = computeWidgetProgressOrNull()
    markWidgetStoppedSync(lastWidgetProgress)
    dynamicIslandController?.release()
    dynamicIslandController = null
    MixDisplay.clear()
    instanceRef = null
    savePodcastPosition()
    persistActivePodcastSnapshot(force = true)
    crossfadeTriggerJob?.cancel()
    volumeRampJob?.cancel()
    transientIoRetryJob?.cancel()
    bufferingWatchdogJob?.cancel()
    progressiveBufferer.cancel()
    cancelBestPartPrefetches()
    analysisQueueJob?.cancel()
    idleAnalysisJob?.cancel()
    memoryRecoveryJob?.cancel()
    cancelAllBeatAnalysisJobs()
    mixJob?.cancel()
    blendRender?.job?.cancel()
    blendRender = null
    crossfadeJob?.cancel()
    releaseBeatModels(force = true)
    releasePrebuffered()
    secondaryPlayer?.release()
    secondaryPlayer = null
    if (fadingPlayer != null) cleanupCrossfade()

    try {
      unregisterReceiver(screenStateReceiver)
    } catch (e: Exception) {}

    audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
    runCatching { unregisterReceiver(diagReceiver) }
    diagLog("service", "destroyed")
    usbDacManager.unregister()
    castConnectionHandler?.release()
    if (persistentQueueEnabled) {
      saveQueueToDisk(immediate = true)
    }
    queueSaveExecutor.shutdown()
    DiscordPresenceManager.stop()
    controllerFuture?.let { runCatching { MediaController.releaseFuture(it) } }
    controllerFuture = null
    connectivityObserver.unregister()
    releaseWifiLock()
    abandonAudioFocus()
    releaseLoudnessEnhancer()
    try {
      fadingLoudnessEnhancer?.release()
    } catch (e: Exception) {
      Timber.tag(TAG).d(e, "Failed releasing fading enhancer on destroy")
    } finally {
      fadingLoudnessEnhancer = null
    }
    screenOffVolumeKeyController?.release()
    screenOffVolumeKeyController = null
    releaseMediaSessionSafely()
    runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
    runCatching { getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
    player.removeListener(this)
    player.removeListener(sleepTimer)
    playerSilenceProcessors.remove(player)
    playerStereoWideners.remove(player)
    playerEqProcessors.remove(player)?.let { dspController.removeAudioProcessor(it) }

    player.release()
    discordUpdateJob?.cancel()
    mediaLibrarySessionCallback.release()
    analysisExecutor?.shutdownNow()
    analysisExecutor = null
    renderExecutor?.shutdownNow()
    renderExecutor = null
    scope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?) = super.onBind(intent) ?: binder

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (!MixAnalysisPolicy.isLowMemoryTrimLevel(level)) return
    val nowMs = System.currentTimeMillis()
    fallbackLoudnessCache.clear()
    val keepIds =
      buildSet {
        currentMediaMetadata.value?.id?.let(::add)
        buffererMediaIdSnapshot?.let(::add)
        if (::player.isInitialized) {
          player.currentMediaItem?.mediaId?.let(::add)
          val nextIdx = player.nextMediaItemIndex
          if (nextIdx != C.INDEX_UNSET) {
            runCatching { player.getMediaItemAt(nextIdx).mediaId }.getOrNull()?.let(::add)
          }
        }
      }
    songUrlCache.entries.removeIf { (key, value) ->
      val mediaId = key.substringBeforeLast("_")
      value.expiresAtMs <= nowMs || mediaId !in keepIds
    }
    if (!::player.isInitialized || !player.playWhenReady) {
      queueMetadataSnapshot.clear()
    }
    memoryPressureUntilMs = android.os.SystemClock.elapsedRealtime() + ANALYSIS_LOW_MEMORY_PAUSE_MS
    cancelLookaheadBeatAnalysisJobs()
    streamProbes.clear()
    if (blendRender?.job?.isCompleted == true) blendRender = null
    if (!automixEnabled && mixStartPending == null) releaseBeatModels()
    memoryRecoveryJob?.cancel()
    memoryRecoveryJob =
      scope.launch {
        delay(ANALYSIS_LOW_MEMORY_PAUSE_MS + 100L)
        if (automixEnabled) analysisQueue.wake()
      }
    if (automixEnabled) analysisQueue.wake()
    diagLog("memory", "onTrimMemory level=$level (paused lookahead ${ANALYSIS_LOW_MEMORY_PAUSE_MS / 1000}s)")
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    if (!::player.isInitialized) {
      super.onTaskRemoved(rootIntent)
      return
    }

    if (persistentQueueEnabled) {
      saveQueueToDisk(immediate = true)
    }
    savePodcastPosition()
    persistActivePodcastSnapshot(force = true)
    if (
      !shouldStopPlaybackOnTaskRemoval(
        dataStore.get(echo.music.iad1tya.constants.StopMusicOnTaskClearKey, true),
        player.playWhenReady,
        player.playbackState,
      )
    ) {
      super.onTaskRemoved(rootIntent)
      return
    }

    Timber.tag(TAG).d("App task removed while playback is inactive; stopping service")

    notificationDismissedByUser = true
    crossfadeTriggerJob?.cancel()
    volumeRampJob?.cancel()
    transientIoRetryJob?.cancel()
    bufferingWatchdogJob?.cancel()
    progressiveBufferer.cancel()
    cancelBestPartPrefetches()
    analysisQueueJob?.cancel()
    idleAnalysisJob?.cancel()
    cancelAllBeatAnalysisJobs()
    crossfadeJob?.cancel()
    releasePrebuffered()
    fadingPlayer?.pause()
    secondaryPlayer?.pause()
    player.playWhenReady = false
    val lastWidgetProgress = computeWidgetProgressOrNull()
    player.stop()
    markWidgetStoppedSync(lastWidgetProgress)

    runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
    runCatching { getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
    releaseWifiLock()
    abandonAudioFocus()
    runCatching { usbDacManager.unregister() }

    releaseMediaSessionSafely()
    stopSelf()
    super.onTaskRemoved(rootIntent)
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) =
    if (
      ::mediaSession.isInitialized &&
        !isSessionReleased &&
        (mediaLibrarySessionCallback.isVerifiedAutomotiveController(controllerInfo) ||
          !(notificationDismissedByUser && (!::player.isInitialized || !player.playWhenReady)))
    ) {
      mediaSession
    } else {
      null
    }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val isFromWidgetFgs = intent?.getBooleanExtra(MusicWidgetReceiver.EXTRA_FROM_WIDGET_FGS, false) == true
    val isColdMediaButton =
      intent?.action == Intent.ACTION_MEDIA_BUTTON &&
        isWithinColdMediaButtonWake()
    if (isFromWidgetFgs || isColdMediaButton) {
      notificationDismissedByUser = false
      ensureWidgetForegroundNotification()
    }
    val action = intent?.action
    when (action) {
      MusicWidgetReceiver.ACTION_PLAY_PAUSE -> {
        val expectPlay = intent.getBooleanExtra(MusicWidgetReceiver.EXTRA_WIDGET_EXPECT_PLAY, false)
        handleWidgetTransportAction(action, expectPlay = expectPlay)
      }
      MusicWidgetReceiver.ACTION_LIKE -> {
        toggleLike()
      }
      MusicWidgetReceiver.ACTION_NEXT -> {
        handleWidgetTransportAction(action)
      }
      MusicWidgetReceiver.ACTION_PREVIOUS -> {
        handleWidgetTransportAction(action)
      }
      MusicWidgetReceiver.ACTION_SHUFFLE -> {
        player.shuffleModeEnabled = !player.shuffleModeEnabled
        updateWidgetUI(player.isPlaying)
      }
      MusicWidgetReceiver.ACTION_REPEAT -> {
        val nextRepeat =
          when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
          }
        player.repeatMode = nextRepeat
        updateWidgetUI(player.isPlaying)
      }
      MusicWidgetReceiver.ACTION_MUTE -> {
        toggleMute()
        updateWidgetUI(player.isPlaying)
      }
      MusicWidgetReceiver.ACTION_SKIP_TO_QUEUE_ITEM -> {
        val targetIndex = intent.getIntExtra(MusicWidgetReceiver.EXTRA_QUEUE_INDEX, -1)
        if (targetIndex in 0 until player.mediaItemCount) {
          player.seekToDefaultPosition(targetIndex)
          if (!player.isPlaying) player.play()
          updateWidgetUI(true)
        }
      }
      MusicWidgetReceiver.ACTION_PLAY_TILE -> {
        val targetType = intent.getStringExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_TYPE).orEmpty()
        val targetId = intent.getStringExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_ID).orEmpty()
        handleWidgetPlayTile(targetType, targetId)
      }
      MusicWidgetReceiver.ACTION_UPDATE_WIDGET -> {
        if (intent.getBooleanExtra("extra_force_refresh", false)) {
          widgetManager.invalidateCache()
        }
        updateWidgetUI(player.isPlaying)
      }
      CadenceNotificationProvider.ACTION_DISMISS_NOTIFICATION -> {
        if (!::player.isInitialized || !player.playWhenReady) {
          notificationDismissedByUser = true
          runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
          runCatching { getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
          val lastWidgetProgress = computeWidgetProgressOrNull()
          if (::player.isInitialized) {
            if (dataStore.get(PersistentQueueKey, true)) {
              saveQueueToDisk(immediate = true)
            }
            player.playWhenReady = false
            player.stop()
          }
          markWidgetStoppedSync(lastWidgetProgress)
          releaseMediaSessionSafely()
          stopSelf()
          return START_NOT_STICKY
        }
      }
      "echo.music.iad1tya.ACTION_CLEAR_SONG_CACHE" -> {
        val songId = intent.getStringExtra("songId")
        if (songId != null) {
          songUrlCache.keys
            .filter { it.startsWith("${songId}_") }
            .forEach { songUrlCache.remove(it) }
        }
      }
    }

    return super.onStartCommand(intent, flags, startId)
  }

  private fun ensureWidgetForegroundNotification() {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return
    runCatching {
      val notif =
        androidx.core.app.NotificationCompat.Builder(this, CHANNEL_ID)
          .setSmallIcon(echo.music.iad1tya.utils.IconUtils.getActiveNotificationIconRes(this))
          .setContentTitle(echo.music.iad1tya.utils.IconUtils.getActiveAppName(this))
          .setContentText("Starting playback…")
          .setOngoing(true)
          .setSilent(true)
          .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
          .build()
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        startForeground(
          NOTIFICATION_ID,
          notif,
          android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
      } else {
        startForeground(NOTIFICATION_ID, notif)
      }
    }.onFailure {
      Timber.tag(TAG).w(it, "Failed promoting widget start to foreground")
    }
  }

  private fun computeWidgetProgressOrNull(): Int? =
    runCatching {
      if (!::player.isInitialized) return@runCatching null
      val dur = player.duration
      val pos = player.currentPosition
      if (dur != C.TIME_UNSET && dur > 0L && pos >= 0L) {
        ((pos.toDouble() / dur.toDouble()) * 1000.0).toInt().coerceIn(0, 1000)
      } else {
        null
      }
    }.getOrNull()

  internal fun stopPlaybackAndClearSession() {
    notificationDismissedByUser = true
    val lastWidgetProgress = computeWidgetProgressOrNull()
    runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
    runCatching { getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
    if (::player.isInitialized) {
      if (dataStore.get(PersistentQueueKey, true)) {
        saveQueueToDisk(immediate = true)
      }
      player.playWhenReady = false
      player.stop()
    }
    markWidgetStoppedSync(lastWidgetProgress)
    releaseMediaSessionSafely()
    stopSelf()
  }

  internal suspend fun loadRecentQueueIfEmpty(): List<MediaItem> {
    if (::player.isInitialized && player.mediaItemCount > 0) return emptyList()
    return runCatching {
      database.events().first()
        .mapNotNull { it.song }
        .distinctBy { it.id }
        .take(25)
        .map { it.toMediaItem() }
    }.getOrDefault(emptyList())
  }

  private fun markWidgetStoppedSync(progressOverride: Int? = null) {
    runCatching { widgetManager.invalidateCache() }
    MusicWidgetReceiver.markStoppedAndRender(this, progressOverride = progressOverride)
  }

  private fun handleWidgetTransportAction(
    action: String,
    expectPlay: Boolean = false,
  ) {
    scope.launch {
      // If cold-started from widget, wait for persisted queue restore before acting.
      if (!::player.isInitialized || player.mediaItemCount == 0) {
        awaitQueueRestored()
      }
      if (!::player.isInitialized) {
        markWidgetStoppedSync()
        return@launch
      }
      // Fallback: if persisted queue was empty, load up to 25 distinct recently played songs
      // from Room events so Play / Next / Previous always work immediately after app kill.
      if (player.mediaItemCount == 0) {
        val recentItems =
          runCatching {
            database.events().first()
              .mapNotNull { it.song }
              .distinctBy { it.id }
              .take(25)
              .map { it.toMediaItem() }
          }.getOrDefault(emptyList())
        if (recentItems.isNotEmpty()) {
          withContext(Dispatchers.Main) {
            player.setMediaItems(recentItems)
            player.prepare()
          }
        }
      }
      withContext(Dispatchers.Main) {
        if (player.mediaItemCount == 0) {
          runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
          runCatching { getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
          markWidgetStoppedSync()
          stopSelf()
          return@withContext
        }
        when (action) {
          MusicWidgetReceiver.ACTION_PLAY_PAUSE -> {
            if (!expectPlay && player.isPlaying) {
              player.pause()
            } else {
              if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
                player.prepare()
              }
              player.play()
            }
          }
          MusicWidgetReceiver.ACTION_NEXT -> {
            if (player.mediaItemCount > 0) {
              if (player.hasNextMediaItem()) {
                player.seekToNext()
              } else if (player.mediaItemCount > 1) {
                player.seekToDefaultPosition(0)
              }
              if (player.playbackState == Player.STATE_IDLE) player.prepare()
              player.play()
            }
          }
          MusicWidgetReceiver.ACTION_PREVIOUS -> {
            if (player.mediaItemCount > 0) {
              if (player.hasPreviousMediaItem() || player.currentPosition >= 3_000L) {
                player.seekToPrevious()
              } else if (player.mediaItemCount > 1) {
                player.seekToDefaultPosition(player.mediaItemCount - 1)
              }
              if (player.playbackState == Player.STATE_IDLE) player.prepare()
              player.play()
            }
          }
        }
        updateWidgetUI(player.isPlaying || player.playWhenReady)
      }
    }
  }

  private fun handleWidgetPlayTile(targetType: String, targetId: String) {
    scope.launch {
      if (!::player.isInitialized) {
        withTimeoutOrNull(QUEUE_RESTORE_WAIT_MS) { playerInitialized.first { it } }
      }
      if (!::player.isInitialized) {
        markWidgetStoppedSync()
        return@launch
      }
      val mediaItems =
        runCatching {
          when (targetType) {
            EchoMusicWidgetManager.TARGET_LIKED -> {
              database.likedSongsLimited(50).first().map { it.toMediaItem() }
            }
            EchoMusicWidgetManager.TARGET_DOWNLOADED -> {
              database.downloadedSongsLimited(50).first().map { it.toMediaItem() }
            }
            EchoMusicWidgetManager.TARGET_TOP -> {
              database.mostPlayedSongs(0L, limit = 50).first().map { it.toMediaItem() }
            }
            EchoMusicWidgetManager.TARGET_ALBUM -> {
              database.albumSongs(targetId).first().map { it.toMediaItem() }
            }
            EchoMusicWidgetManager.TARGET_PLAYLIST_LOCAL -> {
              database.playlistSongs(targetId).first().map { it.song.toMediaItem() }
            }
            EchoMusicWidgetManager.TARGET_ARTIST -> {
              database.artistSongsLimited(targetId, 50).first().map { it.toMediaItem() }
            }
            else -> emptyList()
          }
        }.getOrDefault(emptyList())

      if (mediaItems.isNotEmpty()) {
        withContext(Dispatchers.Main) {
          queueTakenOver = true
          player.setMediaItems(mediaItems)
          player.prepare()
          player.play()
          updateWidgetUI(true)
        }
      } else {
        // Fallback for online/Spotify playlists not cached locally: open directly in app
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching { getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
        markWidgetStoppedSync()
        stopSelf()
        runCatching {
          val openIntent =
            Intent(this@MusicService, echo.music.iad1tya.MainActivity::class.java).apply {
              action = EchoMusicWidgetManager.ACTION_OPEN_WIDGET_TARGET
              flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
              putExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_TYPE, targetType)
              putExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_ID, targetId)
            }
          startActivity(openIntent)
        }.onFailure {
          Timber.tag(TAG).w(it, "Failed to open widget tile fallback targetType=$targetType id=$targetId")
        }
      }
    }
  }

  private fun updateWidgetUI(
    isPlaying: Boolean,
    skipUnchangedAdaptive: Boolean = false,
    overrideLiked: Boolean? = null,
  ) {
    scope.launch {
      try {
        // Safely capture ALL ExoPlayer state on the Main thread to prevent off-thread player access.
        data class PlayerSnapshot(
          val initialized: Boolean,
          val activeMeta: echo.music.iad1tya.models.MediaMetadata?,
          val durationMs: Long,
          val positionMs: Long,
          val isShuffle: Boolean,
          val repeatMode: Int,
          val canPrev: Boolean,
          val canNext: Boolean,
        )
        val snap =
          withContext(Dispatchers.Main.immediate) {
            val init = ::player.isInitialized
            PlayerSnapshot(
              initialized = init,
              activeMeta = (if (init) player.currentMetadata else null) ?: currentMediaMetadata.value,
              durationMs = if (init && player.duration != C.TIME_UNSET) player.duration else 0L,
              positionMs = if (init) player.currentPosition else 0L,
              isShuffle = init && player.shuffleModeEnabled,
              repeatMode = if (init) player.repeatMode else Player.REPEAT_MODE_OFF,
              canPrev = init && player.hasPreviousMediaItem(),
              canNext = init && player.hasNextMediaItem(),
            )
          }
        val activeMeta = snap.activeMeta
        val songData = currentSong.value?.takeIf { activeMeta == null || it.song.id == activeMeta.id }
        val display =
          resolveWidgetTrackDisplay(
            songTitle = songData?.song?.title,
            songArtist = songData?.artists?.joinToString(", ") { it.name },
            songThumbnailUrl = songData?.song?.thumbnailUrl,
            metadataTitle = activeMeta?.title,
            metadataArtist = activeMeta?.artists?.joinToString(", ") { it.name },
            metadataThumbnailUrl = activeMeta?.thumbnailUrl,
            fallbackTitle = getString(R.string.no_song_playing),
            fallbackArtist = getString(R.string.tap_to_open),
          )
        val songId = songData?.song?.id ?: activeMeta?.id.orEmpty()
        val songTitle = display.title
        val artistName = display.artist
        val artworkUri = display.artworkUri
        val isLiked = overrideLiked ?: (songData?.song?.liked == true)

        dynamicIslandController?.updatePlayback(
          title = songTitle,
          artist = artistName,
          artworkUri = artworkUri,
          isPlaying = isPlaying,
          isLiked = isLiked,
          positionMs = snap.positionMs,
          durationMs = snap.durationMs,
        )

        widgetManager.updateWidgets(
          songId = songId,
          title = songTitle,
          artist = artistName,
          artworkUri = artworkUri,
          isPlaying = isPlaying,
          isLiked = isLiked,
          duration = snap.durationMs,
          currentPosition = snap.positionMs,
          isShuffle = snap.isShuffle,
          repeatMode = snap.repeatMode,
          isMuted = isMuted.value,
          skipUnchangedAdaptive = skipUnchangedAdaptive,
          canPrev = snap.canPrev,
          canNext = snap.canNext,
        )
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Failed to update home screen widgets")
      }
    }
  }

  private val _isPlayingState = MutableStateFlow(false)
  private var widgetUpdateJob: Job? = null

  private fun startWidgetUpdates() {
    widgetUpdateJob?.cancel()
    widgetUpdateJob = scope.launch {
      val powerManager = getSystemService(android.os.PowerManager::class.java)
      while (isActive) {
        val playingNow =
          withContext(Dispatchers.Main.immediate) {
            updateBuffererPlayerSnapshot()
            ::player.isInitialized && player.isPlaying
          }
        if (playingNow && (powerManager?.isInteractive != false)) {
          updateWidgetUI(true, skipUnchangedAdaptive = true)
        }
        // Lightweight partial progress update via RenderSignature + partiallyUpdateAppWidget.
        delay(1000)
      }
    }
  }

  private fun stopWidgetUpdates() {
    widgetUpdateJob?.cancel()
    widgetUpdateJob = null
  }

  private fun shareSong() {
    val songData = currentSong.value
    val songId = songData?.song?.id ?: return

    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "https://cadenceplay.vercel.app/watch?v=$songId")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    startActivity(
      Intent.createChooser(shareIntent, null).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
    )
  }

  suspend fun getStreamUrl(
    mediaId: String,
    title: String? = null,
    artist: String? = null,
  ): String? =
    withContext(Dispatchers.IO) {
      val resolutionGeneration = preferredAddonGeneration.get()
      try {
        val dbSong = database.song(mediaId).firstOrNull()
        val knownTitle = title?.takeIf { it.isNotBlank() } ?: dbSong?.song?.title
        val knownArtist =
          artist?.takeIf { it.isNotBlank() }
            ?: dbSong?.artists?.joinToString(", ") { it.name }?.replace(" - Topic", "")
        val knownDuration = dbSong?.song?.duration?.takeIf { it > 0 }?.times(1000L)
        val preferExtensionAudio = runCatching {
          dataStore.get(PreferExtensionAudioKey, true)
        }
          .getOrDefault(true)
        val isDataSaver = runCatching {
          dataStore.get(echo.music.iad1tya.constants.DataSaverEnabledKey, false)
        }
          .getOrDefault(false)
        val canUseAddon = !isDataSaver && (preferExtensionAudio || audioQuality.permitsAddons())

        val queueMetaForCast = runCatching {
          kotlinx.coroutines.withContext(Dispatchers.Main) {
            player.findNextMediaItemById(mediaId)?.metadata
              ?: player.mediaItems.find { it.mediaId == mediaId }?.metadata
          }
        }.getOrNull()
        val isPodcastEpisode =
          PodcastProgress.get(mediaId) != null ||
            (queueMetaForCast != null && PodcastProgress.isPodcastPlayback(queueMetaForCast, knownDuration ?: 0L)) ||
            (knownDuration != null && knownDuration >= 12 * 60_000L && knownTitle?.contains("podcast", ignoreCase = true) == true)
        val saavnEnabled = dataStore.get(JioSaavnSourceEnabledKey, true)
        var saavnAttempted = false
        var fallbackCastSaavn: com.music.echo.extensions.AddonStreamResponse? = null
        if (canUseAddon && !isPodcastEpisode && (extensionManager.hasEnabledAddons() || saavnEnabled)) {
          val addonCandidate =
            if (extensionManager.hasEnabledAddons()) {
              extensionManager.resolveStream(
                knownTitle,
                knownArtist,
                knownDuration,
                mediaId,
                dataStore.get(PreferredAudioAddonIdKey, "").takeIf { it.isNotBlank() },
              )
            } else null
          if (!isPreferredAddonGenerationCurrent(resolutionGeneration)) return@withContext null
          if (addonCandidate != null) return@withContext addonCandidate.url
          if (saavnEnabled && !echo.music.iad1tya.data.sources.TrackSourceOverrideStore.isForceYouTube(mediaId)) {
            saavnAttempted = true
            val saavnCandidate =
              ExtraAudioSources.resolveAsAddonStream(
                title = knownTitle,
                artist = knownArtist,
                durationMs = knownDuration,
                enableJioSaavn = true,
                pinnedSaavnId =
                  echo.music.iad1tya.data.sources.TrackSourceOverrideStore.getPinnedSaavnId(
                    mediaId,
                  ),
              )
            if (!isPreferredAddonGenerationCurrent(resolutionGeneration)) return@withContext null
            if (isSaavn320(saavnCandidate)) return@withContext saavnCandidate!!.url
            fallbackCastSaavn = saavnCandidate
          }
        }

        // Non-YouTube synthetic IDs (addon, radio, hearthis, navidrome, jellyfin) are not YouTube video IDs.
        if (!hasYouTubeFallback(mediaId)) return@withContext fallbackCastSaavn?.url
        if (!isPreferredAddonGenerationCurrent(resolutionGeneration)) return@withContext null

        val ytCastData =
          YTPlayerUtils.playerResponseForPlayback(
              videoId = mediaId,
              audioQuality = audioQuality,
              connectivityManager = connectivityManager,
            )
            .getOrNull()
        if (!isPreferredAddonGenerationCurrent(resolutionGeneration)) return@withContext null
        if (
          ytCastData != null &&
            !YTPlayerUtils.isHighTierAudioFormat(ytCastData.format.itag, ytCastData.format.bitrate) &&
            ytCastData.format.bitrate < YT_LOW_BITRATE_FALLBACK_BPS &&
            !saavnAttempted &&
            !isDataSaver &&
            saavnEnabled &&
            !isPodcastEpisode &&
            !echo.music.iad1tya.data.sources.TrackSourceOverrideStore.isForceYouTube(mediaId)
        ) {
          val saavnFallback =
            ExtraAudioSources.resolveAsAddonStream(
              title = knownTitle,
              artist = knownArtist,
              durationMs = knownDuration,
              enableJioSaavn = true,
              pinnedSaavnId =
                echo.music.iad1tya.data.sources.TrackSourceOverrideStore.getPinnedSaavnId(
                  mediaId,
                ),
            )
          if (!isPreferredAddonGenerationCurrent(resolutionGeneration)) return@withContext null
          if (isSaavn320(saavnFallback)) return@withContext saavnFallback!!.url
        }
        (ytCastData?.streamUrl ?: fallbackCastSaavn?.url)
          ?.takeIf { isPreferredAddonGenerationCurrent(resolutionGeneration) }
      } catch (e: Exception) {
        timber.log.Timber.e(e, "Failed to get stream URL for Cast")
        null
      }
    }

  private fun initializeCast() {
    if (dataStore.get(echo.music.iad1tya.constants.EnableGoogleCastKey, true)) {
      try {
        castConnectionHandler = CastConnectionHandler(this, scope, this)
        if (castConnectionHandler?.initialize() != true) {
          castConnectionHandler?.release()
          castConnectionHandler = null
          timber.log.Timber.w("Google Cast not available on this device")
        } else {
          timber.log.Timber.d("Google Cast initialized")
        }
      } catch (e: RuntimeException) {
        timber.log.Timber.e(e, "Google Play Services not available for Cast")
        castConnectionHandler?.release()
        castConnectionHandler = null
      } catch (e: Exception) {
        timber.log.Timber.e(e, "Failed to initialize Google Cast")
        castConnectionHandler?.release()
        castConnectionHandler = null
      }
    }
  }

  override fun onPositionDiscontinuity(
    oldPosition: Player.PositionInfo,
    newPosition: Player.PositionInfo,
    reason: Int,
  ) {
    if (reason == Player.DISCONTINUITY_REASON_SEEK) {
      lastPlaybackJumpAtMs = System.currentTimeMillis()
      readySinceJump = false
      // The mix's own move to the next song: it goes on to the join. Cancelled here, the analysis
      // and the plan of the next transition started on the very moment the player took over.
      if (mixHandingOver) return
      // A blend lined up for where the song was is not where it is now: plan it again from here.
      // (The engine cancels an armed mix on the seek's flush; this covers the one still waiting,
      // which otherwise armed at a blend point the song had already passed.)
      mixJob?.cancel()
      mixJob = null
      forgetMixSkip()
      prepareAutomixForCurrentPair()
      scheduleCrossfade()
    }
  }

  /**
   * Playback waiting for data in the middle of an addon stream means the connection cannot keep up
   * with it: the next songs then come from YouTube until [ADDON_STALL_COOLDOWN_MS] has passed.
   * Waits right after a seek or a track change are expected and do not count.
   */
  private fun noteAddonStall(@Player.State playbackState: Int) {
    if (playbackState == Player.STATE_READY) {
      readySinceJump = true
      return
    }
    if (playbackState != Player.STATE_BUFFERING || !player.playWhenReady) return
    // A song still loading has not stalled: the addon lookup and the first bytes of a FLAC can
    // take longer than the grace below, and counting that turned lossless off for every song.
    if (!readySinceJump) return
    if (System.currentTimeMillis() - lastPlaybackJumpAtMs < STALL_GRACE_MS) return
    val mediaId = player.currentMediaItem?.mediaId ?: return
    val fromAddon =
      songUrlCache.entries.any { it.key.startsWith("${mediaId}_") && it.value.isFromExtension }
    if (!fromAddon) return
    android.util.Log.i(
      "ExtensionManager",
      "Lossless stream stalled on $mediaId: next songs from YouTube for a while",
    )
    lastAddonStallAtMs = android.os.SystemClock.elapsedRealtime()
  }

  private fun currentAutomixPair(): AutomixPair? {
    val currentId = player.currentMediaItem?.mediaId ?: return null
    val repeatOne = player.repeatMode == REPEAT_MODE_ONE
    val nextId =
      if (repeatOne) {
        currentId
      } else {
        val nextIndex = player.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET) return null
        player.getMediaItemAt(nextIndex).mediaId
      }
    return AutomixPair(currentId, nextId)
  }

  private fun prepareAutomixForCurrentPair() {
    if (!automixEnabled || isCrossfading.value) return
    // While a mix moves the player to its next song nothing else is started: it plans the next
    // transition, and asks for its analyses, once the player has taken over (see runMix).
    if (mixJob?.isActive == true && player.currentMediaItem?.mediaId == normalizationHold?.nextId) return
    val pair = currentAutomixPair() ?: return
    maybeAnalyzeBeat(pair.currentId, BeatAnalysisPriority.IMMEDIATE)
    if (pair.nextId != pair.currentId) {
      maybeAnalyzeBeat(pair.nextId, BeatAnalysisPriority.IMMEDIATE)
    }
    dropStaleAnalyses(pair)
  }

  /**
   * Takes the songs that are no longer the current or the next one out of the immediate line, when
   * one of those two waits in it. After a skip the song playing waited for long songs left behind:
   * its own analysis started when it was about to end. The look-ahead analyzes them later if they
   * are still in the queue.
   */
  private fun dropStaleAnalyses(pair: AutomixPair) {
    synchronized(beatAnalysisJobs) {
      val wanted = setOf(pair.currentId, pair.nextId)
      val line =
        beatAnalysisJobs.filterValues { it.startedAs == BeatAnalysisPriority.IMMEDIATE }.toMap()
      if (line.keys.none { it in wanted }) return
      for ((id, handle) in line) {
        if (id in wanted) continue
        beatAnalysisJobs.remove(id)
        handle.job.cancel()
        automixLog("analysis $id: dropped, the song playing comes first")
      }
    }
  }

  private fun isAutomixPlanCurrent(plan: AutomixPlan): Boolean {
    val pair = currentAutomixPair() ?: return false
    return pair.currentId == plan.currentId && pair.nextId == plan.nextId
  }

  /** What the mix sink applies of a song's gain of [songMb]: all but a louder preset's part. */
  private fun mixGain(songMb: Int, presetMb: Int): Float =
    Math.pow(10.0, (songMb - maxOf(0, presetMb)) / 2000.0).toFloat()

  /** The level the mix sink gives [mediaId] (see [mixGain]), 1 with the normalization off. */
  private suspend fun mixLevel(mediaId: String): Float =
    try {
      val normalize = dataStore.data.map { it[AudioNormalizationKey] ?: true }.first()
      val preset =
        dataStore.data
          .map { it[echo.music.iad1tya.constants.AudioLoudnessPresetKey] }
          .first()
          .toEnum(echo.music.iad1tya.constants.AudioLoudnessPreset.LOUD)
      val format = if (normalize) withContext(Dispatchers.IO) { database.format(mediaId).first() } else null
      val loudness =
        fallbackLoudnessCache[mediaId]
          ?: format?.loudnessDb
          ?: format?.perceptualLoudnessDb
      val songMb =
        StreamReliabilityPolicy.computeNormalizedGainMb(
          loudnessDb = loudness,
          normalizeAudio = normalize,
          presetOffsetMb = preset.gainOffsetMb,
          isUntaggedFallback = loudness == null && isPlayingFromAddon(mediaId),
        )
      mixGain(songMb, preset.gainOffsetMb)
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (e: Exception) {
      1f
    }

  /** The song shown while a mix runs, before the player moves to it; with where it is heard. */
  @Volatile var mixShownNext: MediaItem? = null
    private set
  @Volatile private var mixShownSink: echo.music.iad1tya.playback.mix.MixAudioSink? = null

  /** Where the next song shown during a mix is heard, in ms; null when no mix shows one. */
  fun mixShownPositionMs(): Long? = mixShownSink?.heardNextSongUs()?.div(1000)

  private fun showMixedNext(nextIndex: Int, sink: echo.music.iad1tya.playback.mix.MixAudioSink) {
    val item = runCatching { player.getMediaItemAt(nextIndex) }.getOrNull() ?: return
    mixShownSink = sink
    mixShownNext = item
    item.metadata?.let { currentMediaMetadata.value = it }
    MixDisplay.show(item) { mixShownPositionMs() }
  }

  private fun clearMixedNext() {
    val shown = mixShownNext ?: return
    // The player may still be on the outgoing song for a moment after the blend: clearing now would
    // put that song back on screen and then jump forward again (the flash the user saw). Wait for
    // the player to be on the song shown, briefly, before taking it off the screen.
    if (runCatching { player.currentMediaItem?.mediaId }.getOrNull() != shown.mediaId) {
      scope.launch {
        withTimeoutOrNull(MIX_DISPLAY_SETTLE_MS) {
          while (runCatching { player.currentMediaItem?.mediaId }.getOrNull() != shown.mediaId) delay(20)
        }
        if (mixShownNext?.mediaId == shown.mediaId) clearMixedNextNow(shown)
      }
      return
    }
    clearMixedNextNow(shown)
  }

  private fun clearMixedNextNow(shown: MediaItem) {
    mixShownNext = null
    mixShownSink = null
    // Only what this mix put on screen: another one may have shown its own song meanwhile.
    MixDisplay.clearIfShowing(shown)
    currentMediaMetadata.value = player.currentMetadata
  }

  /**
   * One transition on the one-clock engine: decodes the next song ahead, arms the engine in this
   * player's output (it mixes at the plan's sample by itself), then, once the blend is over and the
   * next song plays at its own tempo, moves the player to the next song at the engine's sample:
   * the output joins the player's audio there without a seam.
   */
  /**
   * The Smart Crossmix style chosen in the settings, as this engine renders it: "Auto" (the
   * default) leaves the transition to the planner; with DJ stunts off a stunt style (Tape Stop) falls
   * back to Smooth Blend, as Smart Crossmix's own resolution does.
   */
  private suspend fun crossmixFlavour(): AutomixPlanner.Flavour {
    val styleName = dataStore.get(CrossmixStyleKey, CrossmixStyle.AUTO.name)
    val style = runCatching { CrossmixStyle.valueOf(styleName) }.getOrDefault(CrossmixStyle.AUTO)
    if (style == CrossmixStyle.AUTO) return AutomixPlanner.Flavour.NONE
    val stunts = dataStore.get(CrossmixStuntsKey, true)
    val resolved = CrossmixPlanner.resolveStyle(CrossmixSettings(style = style, stunts = stunts))
    return runCatching { AutomixPlanner.Flavour.valueOf(resolved.name) }.getOrDefault(AutomixPlanner.Flavour.NONE)
  }

  /**
   * Logs how far the next song's beats fell from the outgoing ones in the blend as it was mixed
   * (both songs as the engine took them, before their EQ): the alignment's result, measured.
   */
  private fun logBlendCheck(
    plan: AutomixPlan,
    check: Triple<echo.music.iad1tya.playback.audio.MonoPcm, echo.music.iad1tya.playback.audio.MonoPcm, Double>,
  ) {
    val (out, inc, beatMs) = check
    val ms = out.samples.size * 1000.0 / out.sampleRate
    val r =
      runCatching {
          echo.music.iad1tya.playback.mix.MixAlign.lagMs(
            echo.music.iad1tya.playback.audio.BeatAnalyzer.tracker,
            out, 0.0, inc, 0.0, 0.0, 0.0, 1.0, ms - 500.0, beatMs,
          )
        }
        .getOrNull()
    automixLog(
      "blend check ${plan.currentId} -> ${plan.nextId} (${(ms / 1000).toInt()} s): as mixed, " +
        (r?.let { "the next song's beats fell $it" } ?: "too few beats to tell"),
    )
  }

  private suspend fun runMix(
    planned: AutomixPlan,
    sink: echo.music.iad1tya.playback.mix.MixAudioSink,
    outgoingId: String?,
    pairAnalyzed: Boolean = true,
  ) {
    var plan = planned
    val engine = sink.engine
    try {
    // Start decoding the next song well before the blend.
    mixWaitingUnanalyzed = !pairAnalyzed
    try {
      while (true) {
        if (!automixEnabled || player.currentMediaItem?.mediaId != outgoingId || !isAutomixPlanCurrent(plan)) return
        if (plan.triggerTimeMs - player.currentPosition <= MIX_DECODE_LEAD_MS) break
        delay(250)
      }
    } finally {
      // Kept while the render is made and armed too: on a new playlist the first blends come within
      // the decode lead, and an analysis landing then must still be able to plan them again.
    }
    // From here the audio path has the phone to itself until the blend is over: the analysis (a
    // neural beat tracker, megabytes of decodes) starves it, and an underrun is heard as a glitch in
    // the blend. Not before: the wait above can last most of the song, and the look-ahead must run.
    quietAnalysis()
    val nextIndex = player.nextMediaItemIndex
    if (nextIndex == C.INDEX_UNSET || player.getMediaItemAt(nextIndex).mediaId != plan.nextId) return
    if (plan.triggerTimeMs - player.currentPosition < 1_000) {
      automixLog("mix: too late to arm (pos ${player.currentPosition}, mix at ${plan.triggerTimeMs})")
      return
    }
    // Planned on the next song's YouTube grid, but it plays from a lossless file (another encode,
    // often another master with another start): plan again on the file itself, measured from what
    // the player cached, or its beats land off the outgoing ones.
    if (plan.incomingAssumedYouTube && streamIsLossless(plan.nextId)) {
      val again = computeAutomixPlan(player.duration).plan
      if (again == null || again.nextId != plan.nextId || again.triggerTimeMs - player.currentPosition < 1_500) {
        automixLog("mix: the next song plays lossless and could not be planned on it in time, plain transition")
        mixSkippedPair = plan.currentId to plan.nextId
        scope.launch { scheduleCrossfade() }
        return
      }
      automixLog("mix: planned again on the next song's lossless file: ${again.transition.reason}")
      plan = again
    }
    // The next song exactly as the player will play it: its own cached bytes (the player reads far
    // ahead), the same stream (YouTube during a mix, a lossless file otherwise), under the same
    // key. Another stream of the same song can be another master, which would not join.
    val nextCache =
      if (downloadCache.getCachedSpans(plan.nextId).isNotEmpty()) {
        downloadCache
      } else {
        playerCache
      }
    var buffered =
      runCatching {
          echo.music.iad1tya.playback.audio.CacheMediaDataSource(nextCache, plan.nextId).use {
            it.isUsable
          }
        }
        .getOrDefault(false)
    if (!buffered) {
      // The prefetcher may not have reached this song (a skip, a slow network): the mixer needs
      // its first seconds in the player's cache, so they are fetched here, within a bounded wait,
      // instead of falling back to a plain crossfade.
      automixLog("mix: the next song is not in the player's cache yet, fetching it for the blend")
      withTimeoutOrNull(MIX_PREPARE_TIMEOUT_MS) { prepareNextForMix(plan.nextId) }
      buffered =
        runCatching {
            echo.music.iad1tya.playback.audio.CacheMediaDataSource(nextCache, plan.nextId).use {
              it.isUsable
            }
          }
          .getOrDefault(false)
    }
    if (!buffered) {
      automixLog("mix: the next song could not be buffered in time, plain transition this time")
      mixSkippedPair = plan.currentId to plan.nextId
      scope.launch { scheduleCrossfade() }
      return
    }
    // The whole transition rendered ahead, on the exact samples the mix plays: both songs decoded by
    // the mix's own decoder from the streams the player plays, their beats found and lined up on
    // those samples (the next song at its own tempo from its first sample, the outgoing one brought
    // to it), the render checked for flams before it is played, and an echo cut when it cannot be
    // made to lock. The look-ahead analysis (of whatever encode) only planned where and how long.
    // During the blend the audio thread only copies the render.
    val t = plan.transition
    val mixRate = echo.music.iad1tya.playback.mix.MixAudioSink.MIX_RATE
    val budget = plan.triggerTimeMs - player.currentPosition - MIX_ARM_MARGIN_MS - 1_000
    if (budget < MIX_ALIGN_MIN_LEAD_MS) {
      automixLog("mix: the blend is ${plan.triggerTimeMs - player.currentPosition} ms away, too late to render it: plain transition this time")
      mixSkippedPair = plan.currentId to plan.nextId
      scope.launch { scheduleCrossfade() }
      return
    }
    val outCache =
      if (downloadCache.getCachedSpans(plan.currentId).isNotEmpty()) downloadCache else playerCache
    val songEndMs = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
    // One render per transition: a re-plan that keeps the same mix point picks up the render
    // already running (or done) instead of starting a second one beside it (two at once took 48 s
    // and both missed the blend); a different mix point cancels the old one.
    val renderKey = "${plan.currentId}>${plan.nextId}@${t.triggerMs}/${t.incomingStartMs}/${t.overlapMs}/${t.style}"
    val previous = blendRender
    val reused = previous != null && previous.key == renderKey && !previous.job.isCancelled
    if (!reused) previous?.job?.cancel()
    val renderStartedAt = if (reused) previous!!.startedAt else android.os.SystemClock.elapsedRealtime()
    val finishBy = android.os.SystemClock.elapsedRealtime() + budget - MIX_RENDER_FINISH_MS
    if (reused) automixLog("mix: the render of this transition is already under way, picked up")
    val rendering =
      if (reused) previous!!.job else scope.async(renderDispatcher) {
        runCatching {
            val cancelled = { !isActive || !automixEnabled }
            val outFrom = (t.triggerMs - echo.music.iad1tya.playback.mix.BlendRenderer.preMs(t)).coerceAtLeast(0)
            val incFrom = (t.incomingStartMs - echo.music.iad1tya.playback.mix.BlendRenderer.INCOMING_LEAD_MS).coerceAtLeast(0)
            // A decode that fails (its bytes not cached yet, a stream URL that expired) is tried
            // again after fetching the song's start once more, rather than losing the transition.
            suspend fun decode(cache: androidx.media3.datasource.cache.Cache, id: String, fromMs: Long, lenMs: Long): FloatArray? {
              for (attempt in 0 until MIX_DECODE_TRIES) {
                echo.music.iad1tya.playback.mix.IncomingDecoder.stereo(
                  { echo.music.iad1tya.playback.audio.CacheMediaDataSource(cache, id) }, fromMs, lenMs, mixRate, cancelled,
                )?.let { pcm ->
                  // Noise or silence where the song plays (a file read in the wrong sample format)
                  // must not become the blend: it played the next song as silence for seconds.
                  val problem = decodeProblem(pcm)
                  if (problem == null) return pcm
                  automixLog("mix: the decode of $id for the render is $problem, not used")
                  return null
                }
                if (!isActive) return null
                automixLog("mix: decoding $id for the render failed (try ${attempt + 1}), fetching it again")
                // The outgoing song too: just handed over to, the player has buffered only its start,
                // and its blend is near its end ("the outgoing song could not be decoded").
                withTimeoutOrNull(MIX_PREPARE_TIMEOUT_MS) {
                  prepareNextForMix(id, if (id == plan.nextId) MIX_PREFETCH_BYTES else MIX_OUTGOING_FETCH_BYTES)
                }
                delay(1_500)
              }
              return null
            }
            val outPcm = decode(outCache, plan.currentId, outFrom, echo.music.iad1tya.playback.mix.BlendRenderer.outLengthMs(t))
            val incPcm = outPcm?.let { decode(nextCache, plan.nextId, incFrom, echo.music.iad1tya.playback.mix.BlendRenderer.incLengthMs(t)) }
            if (outPcm == null || incPcm == null) {
              automixLog("mix: ${if (outPcm == null) "the outgoing" else "the next"} song could not be decoded for the render")
              null
            } else {
              // Both songs at the level the mix sink plays them at, before and after the blend.
              val outLevel = mixLevel(plan.currentId)
              val nextLevel = mixLevel(plan.nextId)
              automixLog(
                "mix: levels %.1f dB, next %.1f dB (normalization)"
                  .format(20 * kotlin.math.log10(outLevel), 20 * kotlin.math.log10(nextLevel)),
              )
              if (!automixEnabled) return@async null
              ensureBeatModelsLoaded()?.join()
              if (!automixEnabled || !isActive) return@async null
              echo.music.iad1tya.playback.mix.BlendRenderer.render(
                echo.music.iad1tya.playback.mix.BlendSources(outPcm, outFrom * mixRate / 1000, incPcm, incFrom * mixRate / 1000, mixRate, nextLevel / outLevel, outLevel),
                t, echo.music.iad1tya.playback.audio.BeatAnalyzer.tracker, songEndMs,
                log = { automixLog("mix: $it") },
                timeUp = { android.os.SystemClock.elapsedRealtime() > finishBy },
                shouldCancel = cancelled,
              )
            }
          }
          .onFailure { automixLog("mix: the render failed (${it.javaClass.simpleName}: ${it.message})") }
          .getOrNull()
      }.also { job ->
        job.invokeOnCompletion {
          if (!automixEnabled && mixStartPending == null) releaseBeatModels()
        }
        blendRender = BlendRenderJob(renderKey, job, renderStartedAt)
      }
    val blend = withTimeoutOrNull(budget) { rendering.await() }
    if (!rendering.isCompleted) {
      rendering.cancel()
      blendRender = null
    }
    val renderMs = android.os.SystemClock.elapsedRealtime() - renderStartedAt
    if (blend == null) {
      // A failed render is not kept for a re-plan to pick up: the next try renders again.
      if (blendRender?.key == renderKey) blendRender = null
      automixLog("mix: the transition could not be rendered (${renderMs} ms): plain transition this time")
      mixSkippedPair = plan.currentId to plan.nextId
      scope.launch { scheduleCrossfade() }
      return
    }
    automixLog("mix: rendered in ${renderMs} ms: ${blend.report}")
    // The player stays at 1x: the render is played one frame per frame it hands over.
    val playerSpeed = player.playbackParameters.speed
    if (kotlin.math.abs(playerSpeed - 1f) > 0.001f) {
      automixLog("mix: the player is at ${playerSpeed}x, plain transition this time")
      mixSkippedPair = plan.currentId to plan.nextId
      scope.launch { scheduleCrossfade() }
      return
    }
    // Last check: the song may have been seeked while the transition was rendered; the player must
    // still be before the blend to be joined to the render.
    if (player.currentMediaItem?.mediaId != outgoingId || plan.triggerTimeMs - player.currentPosition < MIX_ARM_MARGIN_MS) {
      automixLog(
        "mix: not armed, the blend point is ${plan.triggerTimeMs - player.currentPosition} ms away " +
          "(pos ${player.currentPosition}, mix at ${plan.triggerTimeMs})",
      )
      // Too late for this pair: its fade, not another render that comes too late again.
      if (isAutomixPlanCurrent(plan)) mixSkippedPair = plan.currentId to plan.nextId
      scope.launch { scheduleCrossfade() }
      return
    }
    mixDecoder?.stop()
    mixDecoder = null
    sink.clearJoin()
    val hold = NormalizationHold(plan.currentId, plan.nextId)
    normalizationHold = hold
    var handedOver = false
    if (!automixEnabled || !coroutineContext.isActive) return
    synchronized(engine) {
      mixBlendArmed = true
      engine.armRendered(plan.currentId, plan.nextId, t, blend)
      engine.setLevels(1f, 1f)
      sink.setNextGain(blend.nextLevel)
      sink.markOutgoingStream()
    }
    if (blendRender?.key == renderKey) blendRender = null
    activeAutomixPlan = plan
    isAutomixing.value = plan.isBeatMatch && blend.synced
    automixDebugInfo.value =
      automixDebugInfo.value?.copy(status = if (blend.synced) "mix rendered, beats checked" else "mix rendered (no common beat)")
    automixLog("mix armed: ${plan.transition.reason}, at ${plan.triggerTimeMs} ms for ${plan.overlapMs} ms, next from ${plan.incomingStartMs} ms")
    // Rendered well ahead now: the look-ahead goes on until the blend is near.
    if (plan.triggerTimeMs - player.currentPosition > MIX_QUIET_LEAD_MS) analysisQueue.suspended = false
    val nextMeta = runCatching { player.getMediaItemAt(nextIndex).mediaMetadata }.getOrNull()
    mixStatus.value =
      MixStatus(
        outgoingId = outgoingId.orEmpty(),
        nextTitle = nextMeta?.title?.toString(),
        nextArtist = nextMeta?.artist?.toString(),
        nextArtworkUri = nextMeta?.artworkUri?.toString(),
        triggerMs = plan.triggerTimeMs,
        overlapMs = plan.overlapMs,
        bpm = automixDebugInfo.value?.outBpm,
      )
    // The blend's progress for the screen, a few times a second (not at the engine's pace).
    fun publishBlend() {
      val (state, progress) = synchronized(engine) { engine.state to engine.blendProgress }
      val blending =
        state != echo.music.iad1tya.playback.mix.MixEngine.State.WAITING &&
          state != echo.music.iad1tya.playback.mix.MixEngine.State.IDLE
      val current = mixStatus.value ?: return
      val p = progress.toFloat().coerceIn(0f, 1f)
      if (current.blending != blending || kotlin.math.abs(current.progress - p) >= 0.02f) {
        mixStatus.value = current.copy(blending = blending, progress = if (blending) p else 0f)
      }
    }
    var shown = false
    try {
      // The engine mixes on its own; a few bars in, the player moves to the next song.
      while (true) {
        val state = synchronized(engine) { engine.state }
        if (state == echo.music.iad1tya.playback.mix.MixEngine.State.IDLE) {
          automixLog("mix: cancelled (${engine.note})")
          return
        }
        // The engine laid both songs over and is done without a hand-over (its own decode of the
        // outgoing song could not be matched): nothing would ever move the player. Leaving the wait
        // is what clears the shown song and lets the next transition be scheduled.
        if (state == echo.music.iad1tya.playback.mix.MixEngine.State.DONE) {
          automixLog("mix: the engine finished without a hand-over (${engine.note})")
          return
        }
        if (state == echo.music.iad1tya.playback.mix.MixEngine.State.BLENDING) {
          automixDebugInfo.value = automixDebugInfo.value?.copy(status = "mixing (one clock)")
        }
        // Another song was put next while the blend waits: it would play the one planned and then
        // move the player to the other.
        if (
          state == echo.music.iad1tya.playback.mix.MixEngine.State.WAITING &&
            player.currentMediaItem?.mediaId == outgoingId &&
            (!isAutomixPlanCurrent(plan) || sleepTimer.pauseWhenSongEnd)
        ) {
          automixLog("mix: the next song changed (or the sleep timer ends with this one), planning again")
          synchronized(engine) { engine.reset() }
          return
        }
        if (!analysisQueue.suspended && plan.triggerTimeMs - player.currentPosition <= MIX_QUIET_LEAD_MS) {
          quietAnalysis()
        }
        // Halfway through the blend the screen shows the next song (the player moves later).
        if (!shown && synchronized(engine) { engine.blendProgress } >= MIX_SHOW_NEXT_AT) {
          shown = true
          plannedIndex(plan)?.let { showMixedNext(it, sink) }
        }
        publishBlend()
        if (synchronized(engine) { engine.handoverDue }) break
        // Safety only, when the outgoing song is about to end: the engine asks for the hand-over a
        // few seconds after the blend (it eases the next song to its own tempo first), and moving the
        // player before that is heard as a lag at the end of the blend. But if the song ends first,
        // the player jumps to the next one from its start, so here it is moved.
        if (
          state != echo.music.iad1tya.playback.mix.MixEngine.State.WAITING &&
            player.duration > 0 &&
            player.currentPosition > player.duration - 1_500
        ) {
          automixLog("mix: the song is about to end, the player is moved now (${engine.note})")
          break
        }
        if (player.currentMediaItem?.mediaId != outgoingId) {
          automixLog("mix: the song changed before the handover (${engine.note})")
          return
        }
        delay(10)
      }
      val frame = synchronized(engine) { engine.handoverFrame ?: engine.incomingPositionFrame } ?: return
      // Where the song being heard is now: the queue may have changed during the blend.
      val handoverIndex = plannedIndex(plan)
      if (handoverIndex == null) {
        automixLog("mix: the next song is no longer in the queue, the mix is dropped")
        synchronized(engine) { engine.reset() }
        return
      }
      // How far ahead the player must land is measured at every hand-over (its seek, the new
      // stream's resolution and its decoder): a fixed lead was a guess, and when the phone took
      // longer the blend ran out of audio right as the real track took over.
      val leadMs = sink.handoverLeadMs
      val targetMs =
        (frame * 1000 / echo.music.iad1tya.playback.mix.MixAudioSink.MIX_RATE) + leadMs
      automixLog("mix: the player moves to the next song at $targetMs ms (engine frame $frame, lead $leadMs ms)")
      sink.expectHandover()
      handedOver = true
      // The player tells its listeners of the seek before it returns.
      mixHandingOver = true
      try {
        player.seekTo(handoverIndex, targetMs)
      } finally {
        mixHandingOver = false
      }
      // The rest of the blend runs in the output; wait for it, for the log and the tempo.
      val until = android.os.SystemClock.elapsedRealtime() + plan.overlapMs + 10_000
      while (android.os.SystemClock.elapsedRealtime() < until) {
        if (sink.joinHeard()) releaseNormalizationHold(hold)
        publishBlend()
        val state = synchronized(engine) { engine.state }
        if (state == echo.music.iad1tya.playback.mix.MixEngine.State.DONE) {
          // What was heard, not what was planned: how long both songs actually sounded together.
          val heardMs = engine.bothAudibleMs
          // An echo out lays nothing over: its repeats ring over the next song by design.
          // Nor does a cut or a roll: one song after the other, on the beat.
          val style = plan.transition.style
          val echo = style == AutomixPlanner.Style.ECHO_OUT || style == AutomixPlanner.Style.CUT || style == AutomixPlanner.Style.LOOP_ROLL
          val whole = echo || heardMs >= plan.overlapMs / 2
          reportVerdict(
            (if (!whole) "FALLBACK cut short: " else if (echo) "$style ok: " else if (plan.isBeatMatch) "BEAT MATCH ok (one clock): " else "SMOOTH mix (one clock): ") +
              "both songs heard together %.1f s of a %.1f s blend; ${engine.note}".format(heardMs / 1000.0, plan.overlapMs / 1000.0),
            when {
              !whole -> AutomixDebugInfo.VERDICT_FALLBACK
              plan.isBeatMatch -> AutomixDebugInfo.VERDICT_BEAT_MATCH
              else -> AutomixDebugInfo.VERDICT_SMOOTH
            },
          )
          return
        }
        if (state == echo.music.iad1tya.playback.mix.MixEngine.State.IDLE) break
        delay(50)
      }
      reportVerdict("FALLBACK the player did not take over in time: ${engine.note}", AutomixDebugInfo.VERDICT_FALLBACK)
    } finally {
      // The shown song goes before anything else can throw: a leftover show keeps the screen and
      // the car on a song that is not the one playing.
      clearMixedNext()
      mixStatus.value = null
      activeAutomixPlan = null
      isAutomixing.value = false
      if (!handedOver) {
        // Cancelled before the hand-over (a seek, a skip): there is no join to wait for.
        releaseNormalizationHold(hold)
      } else if (normalizationHold === hold) {
        // The engine is done when the player's audio is written, a second before it is heard.
        scope.launch {
          val until = android.os.SystemClock.elapsedRealtime() + 3_000
          while (
            normalizationHold === hold &&
              !sink.joinHeard() &&
              android.os.SystemClock.elapsedRealtime() < until
          ) delay(10)
          releaseNormalizationHold(hold)
        }
      }
      // How far apart the beats really were in the blend just mixed: the one measure of the result.
      val check = runCatching { synchronized(engine) { engine.takeBlendCheck() } }.getOrNull()
      if (check != null) {
        val checked = plan
        scope.launch(Dispatchers.Default) { logBlendCheck(checked, check) }
      }
      // Plan the next transition once this one is over (scheduling waits while a mix runs).
      val self = mixJob
      scope.launch {
        self?.join()
        scheduleCrossfade()
      }
    }
    } finally {
      mixBlendArmed = false
      mixWaitingUnanalyzed = false
      // Whatever happened (an early return, an abort), the analysis starts again.
      analysisQueue.suspended = false
    }
  }

  /** The queue position of the song [plan] mixes into, the nearest to come; null when it is gone. */
  private fun plannedIndex(plan: AutomixPlan): Int? {
    // Repeat one mixes a song into itself; turned on during a mix into another, that one still comes.
    if (player.repeatMode == REPEAT_MODE_ONE && player.currentMediaItem?.mediaId == plan.nextId) {
      return player.currentMediaItemIndex
    }
    val next = player.nextMediaItemIndex
    if (next != C.INDEX_UNSET && player.getMediaItemAt(next).mediaId == plan.nextId) return next
    return upcomingIndices(BEST_NEXT_SCAN).firstOrNull { player.getMediaItemAt(it).mediaId == plan.nextId }
  }

  /** Leaves the phone to the blend: no new song is analyzed, and the one being so is put off. */
  private fun quietAnalysis() {
    analysisQueue.suspended = true
    val pair = currentAutomixPair()
    synchronized(beatAnalysisJobs) {
      val ahead =
        beatAnalysisJobs.filter { (id, handle) ->
          handle.startedAs == BeatAnalysisPriority.LOOKAHEAD && id != pair?.currentId && id != pair?.nextId
        }
      for ((id, handle) in ahead) {
        beatAnalysisJobs.remove(id)
        handle.job.cancel()
      }
    }
  }

  private fun isManualSkipFadeEnabled(): Boolean =
    crossfadeEnabled &&
      crossfadeManualSkip &&
      !isCrossfading.value &&
      castConnectionHandler?.isCasting?.value != true

  /** The volume the player should be at right now (mute and focus ducking included). */
  private fun skipFadeTargetVolume(): Float =
    when {
      isMuted.value -> 0f
      lastAudioFocusState == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK ->
        playerVolume.value * 0.2f
      else -> playerVolume.value
    }

  /**
   * Runs a manual skip (Next/Previous) with a short fade: the current song fades out quickly,
   * then [skip] runs and the next song fades in once it is actually playing. Unlike the end-of-song
   * crossfade there is no overlap, so the skip still responds immediately. Skips right away (no
   * fade-out) when the option is off, nothing is playing, or a fade is already in progress, so
   * repeated presses still skip every time; with the option on, the new song still fades in.
   */
  fun runWithSkipFade(towardNext: Boolean, skip: () -> Unit) {
    // A skip still waiting on its fade-out goes first, so this one starts from where it lands.
    settlePendingSkip()
    if (!isManualSkipFadeEnabled() || !player.isPlaying || skipFadeJob?.isActive == true) {
      runOwnSkip(skip)
      // Restarts a running fade-in too, so this song gets its own wait and full ramp.
      if (isManualSkipFadeEnabled()) fadeInAfterSkip()
      return
    }
    pendingSkip = skip
    skipFadePendingNext = towardNext
    skipFadePendingTarget = if (towardNext) player.nextMediaItemIndex else C.INDEX_UNSET
    skipFadeJob = scope.launch {
      val start = player.volume
      try {
        for (step in 1..SKIP_FADE_STEPS) {
          // `start` shapes the fade; the cap keeps a mute or focus duck effective mid-fade.
          player.volume =
            minOf(start * (1f - step.toFloat() / SKIP_FADE_STEPS), skipFadeTargetVolume())
          delay(SKIP_FADE_OUT_MS / SKIP_FADE_STEPS)
        }
      } finally {
        // Never leave the old song silent if this was cancelled before the skip.
        if (!isActive) {
          if (pendingSkip === skip) pendingSkip = null
          player.volume = skipFadeTargetVolume()
        }
      }
      pendingSkip = null
      runOwnSkip(skip)
      // Crossfade was held off during the fade; re-arm it for whatever is playing now (track
      // changes re-arm it too, this covers a skip that had nowhere to go).
      scheduleCrossfade()
      awaitPlayingThenFadeIn()
    }
  }

  /**
   * Runs a skip still waiting on its fade-out right now, so a command that follows (Previous
   * deciding whether to restart, another skip) sees where it lands and isn't undone by it later.
   */
  fun settlePendingSkip() {
    val skip = pendingSkip ?: return
    pendingSkip = null
    if (skipFadeJob?.isActive != true) return
    skipFadeJob?.cancel()
    runOwnSkip(skip)
    scheduleCrossfade()
    fadeInAfterSkip()
  }

  /** Runs [skip] marked as ours, so the transition it causes isn't taken for a queue pick. */
  private fun runOwnSkip(skip: () -> Unit) {
    inOwnSkip = true
    try {
      skip()
    } finally {
      inOwnSkip = false
    }
  }

  private fun fadeInAfterSkip() {
    // Cancel right away so a pending fade-out can't still run its skip before this starts.
    val previous = skipFadeJob?.also { it.cancel() }
    skipFadeJob = scope.launch {
      // Let the cancelled job finish its cleanup before this fade-in takes over the volume.
      previous?.join()
      awaitPlayingThenFadeIn()
    }
  }

  /** Holds the new song silent until it really plays, then ramps up; always restores volume. */
  private suspend fun awaitPlayingThenFadeIn() {
    try {
      player.volume = 0f
      var waited = 0L
      while (
        !(player.isPlaying && player.playbackState == Player.STATE_READY) &&
          waited < SKIP_FADE_MAX_WAIT_MS
      ) {
        delay(50L)
        waited += 50L
      }
      for (step in 1..SKIP_FADE_STEPS) {
        player.volume = skipFadeTargetVolume() * step / SKIP_FADE_STEPS
        delay(SKIP_FADE_IN_MS / SKIP_FADE_STEPS)
      }
    } finally {
      player.volume = skipFadeTargetVolume()
    }
  }

  private fun scheduleCrossfade() {
    // A mix running on the engine is not interrupted: it schedules the next one when done.
    if (mixJob?.isActive == true) return
    crossfadeTriggerJob?.cancel()
    crossfadeTriggerJob = null
    releasePrebuffered()
    if (pauseAtEndOwner != null && pauseAtEndOwner === currentQueue) return
    if (
      !(crossfadeEnabled || automixEnabled) ||
        player.duration == C.TIME_UNSET ||
        player.duration <= crossfadeDuration
    )
      return
    // Fading would cut speech, and the swap would skip an episode's resume and speed.
    if (isCurrentEpisode || isNextItemEpisode()) return
    if (!automixEnabled && crossfadeGapless && isNextItemGapless()) return
    if (!player.hasNextMediaItem() && player.repeatMode != REPEAT_MODE_ONE) return

    val baseTriggerTime = player.duration - crossfadeDuration.toLong()
    if (baseTriggerTime - player.currentPosition <= 0) return

    val targetMediaId = player.currentMediaItem?.mediaId
    val trackDuration = player.duration

    crossfadeTriggerJob = scope.launch {
      if (!automixEnabled) automixDebugInfo.value = null
      // Choosing the next song changes the pair: before any planning.
      if (automixEnabled && pickBestNextSong()) {
        scheduleCrossfade()
        return@launch
      }
      // Plan first: it enqueues analysis for current+next, which must not wait
      // behind slower far-queue lookahead fetches.
      val planResult =
        if (automixEnabled) {
          computeAutomixPlan(trackDuration)
        } else {
          AutomixPlanResult(plan = null, pairAnalyzed = false)
        }
      if (automixEnabled) analyzeUpcomingTracks()
      // A mix source: the transition runs on the one-clock engine, inside this player's output.
      val mixSink = playerMixSinks[player]
      // With the sleep timer stopping at the end of this song there is no next one to mix into.
      if (automixEnabled && sleepTimer.pauseWhenSongEnd) return@launch
      val mixPlan = planResult.plan
      // The mix could not run this time: a long fade at its point instead of the quick crossfade at
      // the very end (on a techno record that came a few beats from the end and sounded awful).
      var fallbackFade: Pair<Long, Long>? = null
      if (mixPlan != null && automixEnabled && mixSink != null) {
        if (mixSkippedPair == mixPlan.currentId to mixPlan.nextId) {
          fallbackFade = fallbackFadeFor(mixPlan.triggerTimeMs, trackDuration)
          // A plain crossfade is coming: say why, or the log looks like the mix ignored the pair.
          if (mixSkipReported != mixSkippedPair) {
            mixSkipReported = mixSkippedPair
            automixLog("mix: ${mixPlan.currentId} is not mixed this time (reloaded, or the next song was not ready)")
          }
          // Nor may the screen advertise a mix that will not run.
          automixDebugInfo.value =
            automixDebugInfo.value?.copy(
              status = "not mixed this time (the song was reloaded from YouTube, or the next one was not ready)",
              triggerTimeMs = null,
              incomingStartMs = null,
              tempoRatio = null,
            )
        } else if (mixSink.isMixFormat) {
          mixJob = scope.launch { runMix(mixPlan, mixSink, targetMediaId, planResult.pairAnalyzed) }
          return@launch
        } else {
          automixLog("mix: this song started before the mix was on, plain crossfade this time")
          fallbackFade = fallbackFadeFor(mixPlan.triggerTimeMs, trackDuration)
        }
      } else if (mixPlan == null && automixEnabled && !crossfadeEnabled) {
        // No plan, e.g. this song is not analyzed yet: with the crossfade off nothing was played
        // and the songs changed with a cut. Its analysis landing later schedules the mix again.
        fallbackFade = fallbackFadeFor(trackDuration, trackDuration, MIX_UNPLANNED_FADE_MS)
      }
      if (!crossfadeEnabled && fallbackFade == null) return@launch
      fallbackFade?.let { (at, fade) -> automixLog("mix: a ${fade / 1000} s fade instead, at $at ms") }
      // Two players: a plain fade (the beat mix runs on the engine, above).
      val triggerTime = fallbackFade?.first ?: baseTriggerTime
      if (triggerTime - player.currentPosition <= 0) return@launch
      // Poll playback position instead of a wall-clock delay: position freezes on
      // pause, so the trigger can't misfire while paused and get lost.
      var prebufferStarted = false
      while (isActive) {
        if (player.currentMediaItem?.mediaId != targetMediaId) return@launch
        val remaining = triggerTime - player.currentPosition
        if (remaining <= 0) break
        if (!prebufferStarted && remaining <= preArmManager.currentLeadTimeMs) {
          prebufferStarted = true
          prebufferSecondaryPlayer(null)
        }
        delay(minOf(remaining, 100L))
      }
      // A manual skip fade owns the volume right now: wait for it to finish instead of dropping
      // the trigger, then recheck below that the same song is still playing.
      while (isActive) {
        val fade = skipFadeJob?.takeIf { it.isActive } ?: break
        fade.join()
      }
      if (
        isActive &&
          // The fade standing in for a mix plays with the crossfade off too (its default).
          (crossfadeEnabled || fallbackFade != null) &&
          player.isPlaying &&
          player.currentMediaItem?.mediaId == targetMediaId &&
          !sleepTimer.pauseWhenSongEnd
      ) {
        crossfadeFadeOverrideMs = fallbackFade?.second
        startCrossfade(null)
      }
    }
  }

  /** The length of the next two-player fade when it is not the user's crossfade (a mix fallback). */
  private var crossfadeFadeOverrideMs: Long? = null

  /**
   * Where and how long a mix that could not run fades instead: at its planned point, over up to
   * [maxFadeMs], ending a second before the song does; later when the point has passed.
   */
  private fun fallbackFadeFor(
    mixAtMs: Long,
    durationMs: Long,
    maxFadeMs: Long = MIX_FALLBACK_FADE_MS,
  ): Pair<Long, Long>? {
    if (durationMs <= 0) return null
    val pos = player.currentPosition
    val fade = minOf(maxFadeMs, durationMs - 1_000 - pos - 1_000)
    if (fade < 4_000) return null
    val latest = durationMs - 1_000 - fade
    val at = if (mixAtMs in (pos + 1_000)..latest) mixAtMs else latest
    return if (at < pos + 1_000) null else at to fade
  }

  /**
   * Plans the transition from the beat analysis of the outgoing and incoming tracks (see
   * [AutomixPlanner]): a beat-matched blend when both have a clear beat at close tempos, else a
   * smooth crossfade placed at musical points. Returns no plan (plain crossfade) only while the
   * outgoing track has no analysis yet; kicks off the analysis in that case.
   */
  private suspend fun computeAutomixPlan(trackDuration: Long): AutomixPlanResult {
    val pair = currentAutomixPair() ?: return AutomixPlanResult(plan = null, pairAnalyzed = false)
    val currentId = pair.currentId
    val nextId = pair.nextId

    val (outBeat, inBeat) =
      withContext(Dispatchers.IO) { database.beatInfo(currentId) to database.beatInfo(nextId) }
    if (outBeat == null) maybeAnalyzeBeat(currentId, BeatAnalysisPriority.IMMEDIATE)
    if (inBeat == null && nextId != currentId)
      maybeAnalyzeBeat(nextId, BeatAnalysisPriority.IMMEDIATE)
    dropStaleAnalyses(pair)
    val partialDebug =
      AutomixDebugInfo(
        status = "",
        lastVerdict = lastTransitionVerdict?.first,
        lastVerdictLevel = lastTransitionVerdict?.second ?: AutomixDebugInfo.VERDICT_SMOOTH,
        outBpm = outBeat?.bpm,
        outConfidence = outBeat?.confidence,
        outMixOutMs = outBeat?.mixOutPointMs,
        inBpm = inBeat?.bpm,
        inConfidence = inBeat?.confidence,
        inMixInMs = inBeat?.mixInPointMs,
      )
    if (
      outBeat != null &&
        outBeat.bpm > 0f &&
        outBeat.tailAnchorMs == null &&
        outBeat.lastSoundMs == null &&
        !currentId.isLocalMediaId() &&
        !streamIsLossless(currentId) &&
        tailRetried.add(currentId)
    ) {
      // Analyzed ahead (a lookahead fetch can fall short): now that it plays, measure its end.
      automixLog("plan $currentId: its end was never measured, analyzing it again")
      partiallyAnalyzed.remove(currentId)
      maybeAnalyzeBeat(currentId, BeatAnalysisPriority.IMMEDIATE, force = true)
    }
    if (outBeat == null) {
      automixDebugInfo.value = partialDebug.copy(status = "fallback: analysis pending (current)")
      automixLog("plan $currentId -> $nextId: plain crossfade, current song not analyzed yet")
      return AutomixPlanResult(plan = null, pairAnalyzed = false)
    }

    // A lossless file plays a different encode than the one analyzed (YouTube's): measure its
    // start and end from what the cache already holds before trusting the beat positions.
    var replanAtMs: Long? = null
    // The stream can end before the length the player reports (its container's estimate): the blend
    // must fit in the shorter of the two, or the song ends inside the blend and the player jumps to
    // the next one from its start — the next song "restarted" that way.
    val analysedMs = outBeat.analyzedDurationMs?.takeIf { it > 0 }
    val safeDuration =
      listOfNotNull(trackDuration.takeIf { it > 0 }, analysedMs).minOrNull() ?: trackDuration
    val outTrack = automixTrack(outBeat, safeDuration, currentId, tail = true)
    if (outTrack.durationMs > 0 && trackDuration > 0 && kotlin.math.abs(outTrack.durationMs - trackDuration) > 3_000) {
      automixLog("plan $currentId: analysis says ${outTrack.durationMs} ms long, player $trackDuration ms")
    }
    if (!outTrack.gridTrusted && streamIsLossless(currentId)) {
      // The tail is usually cached a little later: plan again before the blend.
      replanAtMs = (trackDuration - 45_000).coerceAtLeast(player.currentPosition + 5_000)
    }
    val inTrack =
      inBeat?.let { entity ->
        val nextIndex = player.nextMediaItemIndex
        val metadataDuration =
          if (nextIndex == C.INDEX_UNSET) null
          else player.getMediaItemAt(nextIndex).metadata?.duration?.takeIf { it > 0 }?.times(1000L)
        val duration = entity.analyzedDurationMs?.takeIf { it > 0 } ?: metadataDuration ?: 0L
        automixTrack(entity, duration, nextId, tail = false)
      }

    // The engine moves the player only once it has eased the next song back to its own tempo and
    // faded the outgoing floor (up to [AutomixPlanner.TAIL_FILL_MS]): the blend must end that long
    // before the stream does, or the song ends under the blend, the player jumps to the next one
    // from its start and the mixer gives up ("mix dropped", the next song "restarting").
    val outBeatMs = if (outBeat.bpm > 0f) 60_000.0 / outBeat.bpm else 500.0
    val handoverRoom =
      maxOf(MIX_TAIL_ROOM_MS, (maxOf(MIX_EASE_BEATS * outBeatMs, AutomixPlanner.TAIL_FILL_MS.toDouble()) + 1_500).toLong())
    // Smart Crossmix: "Auto" is this planner's own choice; any other style is the listener's, over
    // the length preset, placed and beat-aligned by the same planner and rendered by the engine.
    val flavour = crossmixFlavour()
    AutomixPlanner.specialEffects = dataStore.get(echo.music.iad1tya.constants.AutomixSpecialEffectsKey, false)
    val transition =
      if (flavour == AutomixPlanner.Flavour.NONE) {
        AutomixPlanner.plan(
          out = outTrack,
          incoming = inTrack,
          positionMs = player.currentPosition,
          fadeMs = crossfadeDuration.toLong(),
          beatSync = AUTOMIX_BEAT_SYNC,
          // Room for the engine's hand-over: it eases the next song back to its tempo after the blend.
          tailRoomMs = handoverRoom,
          // The length preset applies to the automatic mix too (a target: the longest that fits).
          length = AutomixPlanner.lengthOf(dataStore.get(CrossmixLengthKey, CrossmixLength.MEDIUM.name)),
        )
      } else {
        AutomixPlanner.planStyled(
          out = outTrack,
          incoming = inTrack,
          positionMs = player.currentPosition,
          fadeMs = crossfadeDuration.toLong(),
          flavour = flavour,
          lengthBeats = AutomixPlanner.beatsForLength(dataStore.get(CrossmixLengthKey, CrossmixLength.MEDIUM.name)),
          beatSync = AUTOMIX_BEAT_SYNC,
          tailRoomMs = handoverRoom,
        )
      }
    if (transition == null) {
      automixDebugInfo.value = partialDebug.copy(status = "fallback: trigger out of range")
      automixLog("plan $currentId -> $nextId: plain crossfade, too late to plan (pos ${player.currentPosition})")
      return AutomixPlanResult(plan = null, pairAnalyzed = inBeat != null)
    }
    val incomingAssumedYouTube =
      inBeat != null && !nextId.isLocalMediaId() && !streamIsLossless(nextId)
    val plan =
      AutomixPlan(currentId, nextId, transition, userPlaybackParameters(), incomingAssumedYouTube)
    fun describe(t: AutomixPlanner.Track?): String =
      t?.let {
        "%.2f bpm conf %.2f tailBar %s headBar %s mixIn %s mixOut %s end %s dur %d %s, %s".format(
          it.bpm,
          it.confidence,
          it.tailAnchorMs,
          it.headAnchorMs,
          it.mixInMs,
          it.mixOutMs,
          it.lastSoundMs,
          it.durationMs,
          if (it.gridTrusted) "grid ok" else "grid NOT measured on this stream",
          // The entry point the plan can use: a drop, else the end of the intro, else the first bar.
          (if (it.sections == null) "no sections" else "sections ${it.sections?.size ?: 0}") +
            (it.parts?.let { p -> ", parts " + p.joinToString(" ") { q -> "${q.startMs / 1000}-${q.endMs / 1000}:${q.repeat}" } } ?: ", no parts"),
        )
      } ?: "not analyzed"
    val planKey = "$currentId>$nextId:$transition:$incomingAssumedYouTube"
    if (planKey != lastLoggedPlan) {
    lastLoggedPlan = planKey
    automixLog(
      "plan $currentId -> $nextId: ${transition.reason} | mix at %d ms (pos %d) for %d ms, next from %d ms, speed x%.4f, bass swap at %.2f, filters %s | out: %s | in: %s%s"
        .format(
          plan.triggerTimeMs,
          player.currentPosition,
          plan.overlapMs,
          plan.incomingStartMs,
          transition.incomingSpeed,
          transition.bassSwapAt,
          transition.filters,
          describe(outTrack),
          describe(inTrack),
          if (incomingAssumedYouTube) " | next assumed YouTube" else "",
        )
    )
    }
    automixDebugInfo.value =
      partialDebug.copy(
        status = "plan ready: ${transition.reason}",
        triggerTimeMs = plan.triggerTimeMs,
        incomingStartMs = plan.incomingStartMs,
        tempoRatio = transition.incomingSpeed,
      )
    return AutomixPlanResult(plan = plan, pairAnalyzed = inBeat != null, replanAtMs = replanAtMs)
  }

  /**
   * "Pick the best next song": moves the song of the queue that mixes best with this one (same
   * tempo, compatible key) up to play next, when it mixes clearly better than the one queued. The
   * whole queue is looked at, not the few songs after this one: a radio of hundreds has its tempo
   * neighbours far down, and what the setting promises is the transition, not the order. Once per
   * song (and again as the analysis lands, see [reconsiderBestNext]); waits for the next song's
   * analysis until a minute and a half before the end. Returns true when it moved a song.
   */
  private suspend fun pickBestNextSong(): Boolean {
    if (!automixPickBestNext) return false
    val currentId = player.currentMediaItem?.mediaId ?: return false
    if (bestNextPickedFor == currentId) return false
    // Shuffle is no reason to skip it: the queue is already in random order, so choosing among it
    // the song that mixes best keeps the listening random and still mixes.
    if (player.repeatMode == REPEAT_MODE_ONE) {
      bestNextPickedFor = currentId
      automixLog("best next for $currentId: skipped, repeat one")
      return false
    }
    if (isCurrentEpisode || isNextItemEpisode()) return false
    val toCome = upcomingIndices(BEST_NEXT_SCAN)
    if (toCome.size < 2) return false
    val ids = toCome.map { player.getMediaItemAt(it).mediaId }
    val (outBeat, candidates) =
      withContext(Dispatchers.IO) {
        val rows =
          ids.chunked(500).flatMap { database.beatInfos(it) }.associateBy { it.songId }
        database.beatInfo(currentId) to ids.map { rows[it] }
      }
    // The queue may have changed meanwhile: what was scored is not what is there. Next time.
    // The positions are read again: a song removed before this one moves them, not the songs to come.
    val toComeNow = upcomingIndices(BEST_NEXT_SCAN)
    if (
      player.currentMediaItem?.mediaId != currentId ||
        toComeNow.map { player.getMediaItemAt(it).mediaId } != ids
    ) {
      return false
    }
    val decideBy = player.duration.takeIf { it > 0 }?.minus(90_000) ?: 0L
    if (outBeat == null || candidates[0] == null) {
      if (player.currentPosition < decideBy) return false // analysis still coming
    }
    bestNextPickedFor = currentId
    if (outBeat == null) {
      automixLog("best next for $currentId: skipped, current song not analyzed")
      return false
    }
    val outTrack = trackFromEntity(outBeat, player.duration)
    val tracks = candidates.map { it?.let { e -> trackFromEntity(e, 0L) } }
    if (tracks.all { it == null }) {
      automixLog("best next for $currentId: skipped, none of the next ${ids.size} songs analyzed")
      return false
    }
    val scored = ids.indices.filter { tracks[it] != null }
    // Tier: 2 beat-matched transition placed, 1 tempos close but none placed, 0 neither.
    val tierOf = scored.associateWith { AutomixPlanner.mixTier(outTrack, tracks[it]) }
    fun describe(i: Int) = "${ids[i]} " + "%.0f bpm t%d %.1f".format(tracks[i]!!.bpm, tierOf[i] ?: 0, AutomixPlanner.mixScore(outTrack, tracks[i]))
    val scores =
      scored.sortedWith(compareByDescending<Int> { tierOf[it] ?: 0 }.thenByDescending { AutomixPlanner.mixScore(outTrack, tracks[it]) })
        .take(4).joinToString(", ") { describe(it) }
    val best = AutomixPlanner.pickBestNext(outTrack, tracks)
    if (best == null) {
      automixLog(
        "best next for $currentId (%.0f bpm) out of ${ids.size}: order kept [%s]".format(outTrack.bpm, scores),
      )
      return false
    }
    automixLog(
      "best next for $currentId (%.0f bpm): ${ids[best]} moved up to play next from #${best + 1} [%s]"
        .format(outTrack.bpm, scores),
    )
    playNext(toComeNow[best])
    return true
  }

  /** The queue positions of the next songs, at most [most], in the order they will play. */
  private fun upcomingIndices(most: Int): List<Int> {
    val timeline = player.currentTimeline
    if (timeline.isEmpty || player.currentMediaItemIndex == C.INDEX_UNSET) return emptyList()
    val order = ArrayList<Int>()
    var index = player.currentMediaItemIndex
    while (order.size < most) {
      index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled)
      if (index == C.INDEX_UNSET) break
      order += index
    }
    return order
  }

  /** Makes the song at [index] the next one: with shuffle on that is a place in its order. */
  private fun playNext(index: Int) {
    val current = player.currentMediaItemIndex
    if (!player.shuffleModeEnabled) {
      player.moveMediaItem(index, if (index > current) current + 1 else current)
      return
    }
    val timeline = player.currentTimeline
    val order = ArrayList<Int>(timeline.windowCount)
    var i = timeline.getFirstWindowIndex(true)
    while (i != C.INDEX_UNSET && order.size < timeline.windowCount) {
      order += i
      i = timeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, true)
    }
    if (order.size != timeline.windowCount) return
    order.remove(index)
    order.add(order.indexOf(current) + 1, index)
    player.setShuffleOrder(
      androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder(
        order.toIntArray(),
        System.currentTimeMillis(),
      ),
    )
  }

  /** Whether [mediaId] plays (or will play, its start prefetched) from an addon's lossless file. */
  private fun streamIsLossless(mediaId: String): Boolean =
    isPlayingFromAddon(mediaId) ||
      runCatching {
          // The key the song is actually read under: a mix's own key never holds a FLAC.
          StreamReliabilityPolicy.isLosslessSourceTag(
            playerCache.getContentMetadata(mediaId).get(CACHE_SOURCE_KEY, null as String?),
          )
        }
        .getOrDefault(false)

  /**
   * The planner's view of a track. For a lossless stream the beat positions come from measuring
   * that stream's cached start ([tail] false) or end ([tail] true); without that measurement only
   * the tempo is kept, and the mix points too when the two encodes have the same length.
   */
  private suspend fun automixTrack(
    entity: BeatInfoEntity,
    durationMs: Long,
    mediaId: String,
    tail: Boolean,
  ): AutomixPlanner.Track {
    val base = trackFromEntity(entity, durationMs)
    if (mediaId.isLocalMediaId() || !streamIsLossless(mediaId) || entity.bpm <= 0f) return base
    return measuredTrack(base, entity, durationMs, mediaId, tail)
  }

  private fun trackFromEntity(entity: BeatInfoEntity, durationMs: Long): AutomixPlanner.Track {
    fun Long?.valid(): Long? = this?.takeIf { it >= 0 }
    return AutomixPlanner.Track(
        bpm = entity.bpm,
        confidence = entity.confidence,
        firstBeatOffsetMs = entity.firstBeatOffsetMs,
        durationMs = durationMs.takeIf { it > 0 } ?: entity.analyzedDurationMs ?: 0L,
        downbeatOffsetMs = entity.downbeatOffsetMs,
        headAnchorMs = entity.headAnchorMs,
        tailAnchorMs = entity.tailAnchorMs,
        mixInMs = entity.mixInPointMs.valid(),
        mixOutMs = entity.mixOutPointMs.valid(),
        firstSoundMs = entity.firstSoundMs,
        lastSoundMs = entity.lastSoundMs,
        keyPitchClass = entity.keyPitchClass,
        keyIsMinor = entity.keyIsMinor,
        firstVocalMs = entity.firstVocalMs,
        lastVocalMs = entity.lastVocalMs,
        sections = echo.music.iad1tya.playback.audio.SongStructure.decode(entity.sections),
        parts = echo.music.iad1tya.playback.audio.SongStructure.decodeParts(entity.sections),
        drumsInMs = echo.music.iad1tya.playback.audio.SongStructure.decodeDrumsIn(entity.sections),
      )
  }

  private suspend fun measuredTrack(
    base: AutomixPlanner.Track,
    entity: BeatInfoEntity,
    durationMs: Long,
    mediaId: String,
    tail: Boolean,
  ): AutomixPlanner.Track {
    val probe = probeLosslessStream(mediaId, entity.bpm, tail, if (tail) durationMs else 0L)
    val anchor = if (tail) probe?.tailAnchorMs else probe?.headAnchorMs
    // A file whose header misstates its length (a stream without a sample count) would put the
    // end mid-song: such a probe is not believed.
    val lengthAgrees =
      !tail || durationMs <= 0 || probe == null || kotlin.math.abs(probe.durationMs - durationMs) <= 3_000
    if (!lengthAgrees) {
      automixLog("lossless $mediaId: file says ${probe?.durationMs} ms long, player $durationMs ms: not used")
    }
    if (probe != null && anchor != null && lengthAgrees) {
      automixLog("lossless $mediaId: ${if (tail) "end" else "start"} measured from cache, bar at $anchor ms; ${probe.phaseNote}")
      return if (tail) {
        base.copy(
          tailAnchorMs = anchor,
          downbeatOffsetMs = null,
          mixOutMs = probe.mixOutPointMs,
          lastSoundMs = probe.lastSoundMs,
          durationMs = durationMs.takeIf { it > 0 } ?: probe.durationMs,
        )
      } else {
        base.copy(
          headAnchorMs = anchor,
          downbeatOffsetMs = null,
          mixInMs = probe.mixInPointMs,
          firstSoundMs = probe.firstSoundMs,
        )
      }
    }
    automixLog("lossless $mediaId: ${if (tail) "end" else "start"} not measurable from cache yet, beat sync off")
    val analyzed = entity.analyzedDurationMs
    val sameEdit = analyzed != null && durationMs > 0 && kotlin.math.abs(analyzed - durationMs) <= 1_500
    return if (sameEdit) {
      base.copy(gridTrusted = false)
    } else {
      base.copy(
        gridTrusted = false,
        mixInMs = null,
        mixOutMs = null,
        firstSoundMs = null,
        lastSoundMs = null,
      )
    }
  }

  /**
   * Measures the start or end of a lossless stream from the cache alone, never the network. A
   * failure is tried again after a while, as more of the file gets cached.
   */
  private suspend fun probeLosslessStream(
    mediaId: String,
    bpm: Float,
    tail: Boolean,
    durationHintMs: Long = 0L,
  ): BeatAnalyzer.Result? {
    val key = "$mediaId:${if (tail) "tail" else "head"}"
    val now = System.currentTimeMillis()
    streamProbes[key]?.let { (at, result) ->
      if (result != null || now - at < 20_000) return result
    }
    val result =
      withContext(Dispatchers.IO) {
        runCatching {
            val cache =
              if (downloadCache.getCachedSpans(mediaId).isNotEmpty()) downloadCache else playerCache
            val source = CacheMediaDataSource(cache, mediaId)
            if (!source.isUsable) {
              null
            } else {
              source.use {
                BeatAnalyzer.probe(it, bpm, head = !tail, tail = tail, durationHintMs = durationHintMs)
              }
            }
          }
          .getOrNull()
      }
    streamProbes[key] = now to result
    return result
  }

  /**
   * Analysis ahead of playback for a Mix: every song still to come in the queue, the next one first,
   * one at a time in the background (see [echo.music.iad1tya.playback.mix.AnalysisQueue]), so each
   * transition finds both songs analyzed. The fetch goes through the player's own cache, so the next
   * songs are buffered for the mixer too.
   */
  private val analysisQueue by lazy {
    echo.music.iad1tya.playback.mix.AnalysisQueue(
      isReady = { id -> withContext(Dispatchers.IO) { isAnalysisReady(id) } },
      analyze = { id ->
        maybeAnalyzeBeat(id, BeatAnalysisPriority.LOOKAHEAD)
        beatAnalysisJobs[id]?.job?.join()
        withContext(Dispatchers.IO) { isAnalysisReady(id) }
      },
      limits = ::analysisLimits,
      log = { automixLog(it) },
      paused = ::hasActiveImmediateAnalysis,
      interTrackDelayMs = { lim -> if (lim.plugged) 0L else ANALYSIS_BATTERY_PAUSE_MS },
      shouldCountFailure = { id -> !preemptedLookahead.remove(id) },
    )
  }
  private var analysisQueueJob: Job? = null

  /** What the look-ahead is doing, for the queue sheet: songs analyzed out of those to come. */
  val analysisProgress: kotlinx.coroutines.flow.StateFlow<
      echo.music.iad1tya.playback.mix.AnalysisQueue.Progress
    >
    get() = analysisQueue.progress

  /**
   * The analysis version expected for a song: Beat This!'s grids (the ones the PC bench mixes on)
   * once the model is loaded, the stored one otherwise. A grid from the onset statistics (the model
   * was off) is measured again, so the whole queue ends up on the model's grids.
   */
  private val expectedAnalysisVersion: Int
    get() =
      if (BeatAnalyzer.tracker != null || beatModelLoadJob?.isActive == true) {
        BeatAnalyzer.TRACKED_VERSION
      } else {
        BeatAnalyzer.VERSION
      }

  private fun isAnalysisReady(mediaId: String): Boolean {
    val row = database.beatInfo(mediaId) ?: return false
    // A song whose fetch was cut short has a grid, but a partial one: it counts as analysed only
    // for the stored version, so the look-ahead fetches it again and measures it whole. It used to
    // count as ready ("cutShort"), so the mix planned on a grid measured from a piece of the song.
    return echo.music.iad1tya.playback.mix.AnalysisQueue.analysisIsReady(
      analysisVersion = row.analysisVersion,
      bpm = row.bpm,
      currentVersion = expectedAnalysisVersion,
      cutShort = false,
    )
  }

  /**
   * Low battery or battery saver, mobile data: the queue analyzes less ahead. The app's own
   * background-data restriction is not a reason: the Mix fetches inside the foreground playback
   * service, and analyzing the songs still to come is what makes its transitions beat-matched and
   * its "best next" choice possible. On this phone a per-app "restrict background data" made
   * `restrictBackgroundStatus` report data saver on, and the look-ahead stopped at one song.
   */
  private fun analysisLimits(): echo.music.iad1tya.playback.mix.AnalysisQueue.Limits {
    val battery =
      runCatching {
          registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        }
        .getOrNull()
    val level = battery?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100) ?: 100
    val plugged = (battery?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    val pm = getSystemService(android.os.PowerManager::class.java)
    val powerSave = pm?.isPowerSaveMode == true
    val thermalStatus =
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        runCatching { pm?.currentThermalStatus ?: android.os.PowerManager.THERMAL_STATUS_NONE }
          .getOrDefault(android.os.PowerManager.THERMAL_STATUS_NONE)
      } else {
        android.os.PowerManager.THERMAL_STATUS_NONE
      }
    val cm = getSystemService(android.net.ConnectivityManager::class.java)
    val metered = runCatching { cm?.isActiveNetworkMetered == true }.getOrDefault(false)
    return MixAnalysisPolicy.limits(
      batteryLevel = level,
      batteryScale = scale,
      plugged = plugged,
      powerSave = powerSave,
      metered = metered,
      thermalStatus = thermalStatus,
      lowBatteryPercent = ANALYSIS_LOW_BATTERY_PERCENT,
      memoryConstrained = isMemoryConstrained(),
    )
  }

  /** Starts or stops the analysis queue with the Mix, and gives it the songs to come. */
  /** Whether the grids measured without Beat This! have already been dropped this run. */
  private var staleAnalysesPruned = false

  /**
   * Drops the grids measured by the onset statistics once the model is there. Two grids for the
   * same song are what made a blend land a fraction of a beat off: a song is either analysed by
   * Beat This! — the same analysis the PC bench mixes on — or not analysed, and it is measured
   * again. It happens once per run, and only for the Mix.
   */
  private fun pruneStaleAnalyses() {
    if (staleAnalysesPruned || BeatAnalyzer.tracker == null) return
    staleAnalysesPruned = true
    // The songs known to be analyzed were, by the old measure.
    analysisQueue.forgetReady()
    scope.launch(Dispatchers.IO) {
      val removed =
        runCatching { database.deleteBeatInfoBelow(BeatAnalyzer.TRACKED_VERSION) }
          .getOrElse {
            reportException(it)
            staleAnalysesPruned = false // tried again the next time
            return@launch
          }
      if (removed > 0) {
        automixLog(
          "analysis: $removed grids from the onset statistics dropped (they are measured again with Beat This!)",
        )
      }
    }
  }

  private var idleAnalysisJob: Job? = null

  /** What is wrong with a decode for a render (not a number, silent), or null when it sounds. */
  private fun decodeProblem(pcm: FloatArray): String? {
    var sum = 0.0
    var n = 0
    var i = 0
    while (i < pcm.size) {
      val v = pcm[i]
      if (!v.isFinite() || kotlin.math.abs(v) > 8f) return "not audio (values out of range)"
      sum += v * v
      n++
      i += 7
    }
    if (n == 0 || kotlin.math.sqrt(sum / n) < 1e-4) return "silent"
    return null
  }

  /**
   * Nothing playing (paused, stopped): the look-ahead starts no new song, and after a minute the
   * one being analysed is dropped too. It was still fetching and decoding songs in the background
   * after the user had stopped listening, on the battery. Play resumes it where it was.
   */
  private fun pauseAnalysisWhileIdle(playing: Boolean) {
    analysisQueue.idle = !playing
    idleAnalysisJob?.cancel()
    idleAnalysisJob = null
    if (playing) return
    idleAnalysisJob = scope.launch {
      delay(ANALYSIS_IDLE_GRACE_MS)
      if (player.playWhenReady) return@launch
      val running = synchronized(beatAnalysisJobs) { beatAnalysisJobs.values.map { it.job } }
      if (running.isNotEmpty()) automixLog("analysis: nothing playing for a minute, ${running.size} analysis stopped")
      running.forEach { it.cancel() }
    }
  }

  private fun analyzeUpcomingTracks() {
    analysisQueue.idle = !player.playWhenReady
    if (!automixEnabled) {
      analysisQueueJob?.cancel()
      analysisQueueJob = null
      idleAnalysisJob?.cancel()
      idleAnalysisJob = null
      cancelAllBeatAnalysisJobs()
      analysisQueue.setUpcoming(emptyList())
      return
    }
    pruneStaleAnalyses()
    if (analysisQueueJob?.isActive != true) {
      analysisQueueJob = scope.launch(Dispatchers.IO) { analysisQueue.run() }
    }
    val timeline = player.currentTimeline
    val ids = ArrayList<String>()
    if (!timeline.isEmpty && player.currentMediaItemIndex != C.INDEX_UNSET) {
      var index = player.currentMediaItemIndex
      while (ids.size < ANALYSIS_QUEUE_MAX) {
        index = timeline.getNextWindowIndex(index, REPEAT_MODE_OFF, player.shuffleModeEnabled)
        if (index == C.INDEX_UNSET) break
        ids += player.getMediaItemAt(index).mediaId
      }
    }
    analysisQueue.setUpcoming(ids)
    analysisQueue.wake()
  }

  /**
   * Lazy per-track beat analysis; fetches audio through the playback data-source chain
   * (cache-first, network otherwise) and stores the result permanently. Serialized so lookahead
   * doesn't stack up parallel downloads.
   */
  private fun maybeAnalyzeBeat(
    mediaId: String,
    priority: BeatAnalysisPriority = BeatAnalysisPriority.IMMEDIATE,
    /** Analyze again even when a current analysis is stored. */
    force: Boolean = false,
  ) {
    synchronized(beatAnalysisJobs) {
      val existing = beatAnalysisJobs[mediaId]
      if (existing != null) {
        // A fetch is already running for this track. Never cancel-and-restart it:
        // that throws away the bytes already downloaded (often megabytes) right when
        // the track is about to be needed. Promote its priority in place instead so
        // the in-flight download finishes and its result is reused.
        if (
          priority == BeatAnalysisPriority.IMMEDIATE &&
            existing.priority == BeatAnalysisPriority.LOOKAHEAD
        ) {
          Timber.tag(TAG).d("Beat analysis priority promoted in place for %s", mediaId)
          beatAnalysisJobs[mediaId] = existing.copy(priority = BeatAnalysisPriority.IMMEDIATE)
        }
        return
      }
      if (priority == BeatAnalysisPriority.LOOKAHEAD && (!automixEnabled || shouldYieldLookahead(mediaId))) {
        if (automixEnabled) preemptedLookahead.add(mediaId)
        return
      }

      val job =
        scope.launch(analysisDispatcher) {
          try {
            beatAnalysisMutex.withLock {
              runBeatAnalysis(mediaId, priority, force)
            }
          } catch (e: kotlinx.coroutines.CancellationException) {
            Timber.tag(TAG).d("Beat analysis cancelled for %s (%s)", mediaId, priority)
            throw e
          } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Beat analysis failed for $mediaId")
          } finally {
            var wakeLookahead = false
            val myJob = coroutineContext[Job]
            synchronized(beatAnalysisJobs) {
              val current = beatAnalysisJobs[mediaId]
              if (current != null && current.job == myJob) {
                beatAnalysisJobs.remove(mediaId)
                wakeLookahead = current.priority == BeatAnalysisPriority.IMMEDIATE
              }
            }
            if (wakeLookahead && automixEnabled && !hasActiveImmediateAnalysis()) {
              analysisQueue.wake()
            }
            if (!automixEnabled && mixStartPending == null) releaseBeatModels()
          }
        }
      beatAnalysisJobs[mediaId] = BeatAnalysisHandle(priority, job)
    }
  }

  private suspend fun runBeatAnalysis(
    mediaId: String,
    priority: BeatAnalysisPriority,
    force: Boolean = false,
  ) {
    if (!automixEnabled) return
    val startedAt = android.os.SystemClock.elapsedRealtime()
    val analysisContext = coroutineContext
    fun timedOutOrCancelled(): Boolean =
      !analysisContext.isActive ||
        !automixEnabled ||
        android.os.SystemClock.elapsedRealtime() - startedAt > beatAnalysisTimeoutMs(priority) ||
        shouldYieldLookahead(mediaId)
    if (timedOutOrCancelled()) {
      if (shouldYieldLookahead(mediaId)) preemptedLookahead.add(mediaId)
      return
    }
    if (automixEnabled) ensureBeatModelsLoaded()?.join()
    if (timedOutOrCancelled()) {
      if (shouldYieldLookahead(mediaId)) preemptedLookahead.add(mediaId)
      return
    }
    val existing = database.beatInfo(mediaId)
    // Rows of an older analysis are redone once: they lack the bars measured at the edges. A row
    // with no tempo is a stored failure, whatever version it claims: rows written before the
    // failure was kept one version behind stayed at the current version with bpm = 0, and every
    // later analysis returned here, so those songs were never analyzed again.
    if (
      !force &&
        existing != null &&
        existing.bpm > 0f &&
        existing.analysisVersion >= expectedAnalysisVersion
    ) {
      return
    }
    // A stored failure is retried, but a transition must not start it on every state change. The
    // look-ahead queue has its own retry cooldown (one song at a time) and gets the attempt.
    if (
      !force &&
        priority == BeatAnalysisPriority.IMMEDIATE &&
        existing != null &&
        existing.bpm <= 0f &&
        System.currentTimeMillis() - existing.analyzedAt < ANALYSIS_RETRY_FAILED_MS
    ) {
      return
    }
    // Analyzed from a file cut short already in this session: wait for a later one.
    if (existing != null && mediaId in partiallyAnalyzed) return
    Timber.tag(TAG).d("Beat analysis starting for %s (%s)", mediaId, priority)
    automixLog("analysis $mediaId: starting ($priority)")

    val result: BeatAnalyzer.Result?
    val dataComplete: Boolean
    if (mediaId.isLocalMediaId()) {
      result =
        BeatAnalyzer.analyzeUri(
          this@MusicService,
          android.net.Uri.parse(mediaId),
          shouldCancel = ::timedOutOrCancelled,
        )
      dataComplete = true
    } else if (!hasYouTubeFallback(mediaId)) {
      // A song only an addon has: the analysis reads YouTube's encode, which does not exist for it,
      // and pulling its whole FLAC ahead from the addon host is what earned 429s. Its beat grid
      // stays unknown, so its transitions are smooth rather than beat-matched.
      automixLog("analysis $mediaId: no YouTube encode (addon-only), beat grid not measured")
      return
    } else {
      // A downloaded song is on the phone: its whole file is read, not the network's 12 MB cap.
      // A 6-minute 24-bit FLAC is ~100 MB, and cut at 12 MB it had no end, no last voice and no
      // sections ("complete false; no data at 204997 ms; sections none"): its transitions could
      // only use the head grid.
      val localLength =
        androidx.media3.datasource.cache.ContentMetadata.getContentLength(
          downloadCache.getContentMetadata(mediaId)
        )
      val downloaded = localLength > 0 && downloadCache.isCached(mediaId, 0, localLength)
      val fetched =
        BeatAnalyzer.analyzeStream(
          analysisDataSourceFactory,
          mediaId,
          cacheDir,
          shouldCancel = { !analysisContext.isActive || timedOutOrCancelled() },
          maxBytes = if (downloaded) MAX_LOCAL_ANALYSIS_BYTES else MAX_FETCH_BYTES_FOR_ANALYSIS,
        )
          ?: run {
            if (!analysisContext.isActive) throw kotlinx.coroutines.CancellationException("dropped")
            if (shouldYieldLookahead(mediaId)) {
              preemptedLookahead.add(mediaId)
              return
            }
            if (!automixEnabled) return
            // Visible in release builds too (the Timber lines are not): a song whose stream could
            // not be resolved is never analyzed, and its transitions fall back for no visible reason.
            automixLog("analysis $mediaId: its stream could not be resolved, not analyzed")
            return // retry on a later transition
          }
      result = fetched.result
      dataComplete = fetched.complete
    }
    // Dropped or yielded meanwhile: what it got so far is neither a failure nor a song cut short.
    if (!analysisContext.isActive) throw kotlinx.coroutines.CancellationException("dropped")
    if (shouldYieldLookahead(mediaId)) {
      preemptedLookahead.add(mediaId)
      return
    }
    if (timedOutOrCancelled()) return
    automixLog(
      "analysis $mediaId: " +
        (result?.let {
          "%.2f bpm conf %.2f beat %d bar %s headBar %s tailBar %s mixIn %s mixOut %s sound %s..%s dur %d key %s%s complete %s; %s; sections %s"
            .format(
              it.bpm,
              it.confidence,
              it.firstBeatOffsetMs,
              it.downbeatOffsetMs,
              it.headAnchorMs,
              it.tailAnchorMs,
              it.mixInPointMs,
              it.mixOutPointMs,
              it.firstSoundMs,
              it.lastSoundMs,
              it.durationMs,
              it.keyPitchClass,
              if (it.keyIsMinor == true) "m" else "",
              dataComplete,
              it.phaseNote,
              it.sections ?: "none",
            )
        } ?: "failed (complete=$dataComplete)")
    )
    if (!dataComplete) partiallyAnalyzed.add(mediaId)
    if (result == null && !dataComplete) return // partial data; retry when fully cached

    val entity =
      result?.let {
        BeatInfoEntity(
          mediaId,
          it.bpm,
          it.firstBeatOffsetMs,
          it.confidence,
          mixInPointMs = it.mixInPointMs ?: -1L, // -1 sentinel: scanned, none found
          mixOutPointMs = it.mixOutPointMs ?: -1L,
          keyPitchClass = it.keyPitchClass,
          keyIsMinor = it.keyIsMinor,
          // A file cut short has no real end measured: analyze it again when it comes back. A grid
          // found by Beat This! is marked as its own version: it is the one the PC bench mixes on,
          // and a grid from the onset statistics is measured again once the model is back.
          analysisVersion =
            when {
              !dataComplete -> BeatAnalyzer.TRACKED_VERSION - 2
              it.tracked -> BeatAnalyzer.TRACKED_VERSION
              else -> BeatAnalyzer.VERSION
            },
          downbeatOffsetMs = it.downbeatOffsetMs,
          headAnchorMs = it.headAnchorMs,
          tailAnchorMs = it.tailAnchorMs,
          firstSoundMs = it.firstSoundMs,
          lastSoundMs = it.lastSoundMs,
          analyzedDurationMs = it.durationMs.takeIf { d -> d > 0 },
          firstVocalMs = it.firstVocalMs,
          lastVocalMs = it.lastVocalMs,
          sections = it.sections,
        )
      }
        ?: BeatInfoEntity(
          mediaId,
          0f,
          0L,
          0f,
          mixInPointMs = -1L,
          mixOutPointMs = -1L,
          // Not an analysis: one version behind, so the song is tried again (see isAnalysisReady
          // and the cooldown in runBeatAnalysis) instead of counting as analyzed with no tempo.
          analysisVersion = BeatAnalyzer.VERSION - 1,
        )
    withContext(Dispatchers.IO) { database.upsert(entity) }

    // Fresh data may unlock a beat-aligned plan for the ongoing transition:
    // re-arm the scheduler if this track is the current or next item.
    withContext(Dispatchers.Main) {
      val currentId = player.currentMediaItem?.mediaId
      val nextIndex = player.nextMediaItemIndex
      val nextId =
        if (nextIndex != C.INDEX_UNSET) player.getMediaItemAt(nextIndex).mediaId else null
      val isCandidate =
        automixPickBestNext &&
          upcomingIndices(BEST_NEXT_SCAN).any { player.getMediaItemAt(it).mediaId == mediaId }
      when {
        mediaId == currentId || mediaId == nextId -> {
          // A blend still waiting on a plan made without this analysis: planned again now, or the
          // whole transition stays the short fade it had before the analysis landed.
          // Or one already rendered as the plain fade, while its blend is still far enough to render
          // it again: on a new playlist the first songs were never mixed, their analysis landing a
          // minute after the fade was rendered.
          val armed = activeAutomixPlan
          val sink = playerMixSinks[player]
          val replanArmed =
            armed != null && sink != null &&
              synchronized(sink.engine) { sink.engine.state == echo.music.iad1tya.playback.mix.MixEngine.State.WAITING } &&
              armed.triggerTimeMs - player.currentPosition > MIX_REPLAN_ARMED_MS
          if (mixJob?.isActive == true && mixWaitingUnanalyzed && (armed == null || replanArmed)) {
            automixLog("mix: $mediaId was just analyzed, planning the transition again" + if (armed != null) " (the fade rendered is dropped)" else "")
            if (armed != null) synchronized(sink!!.engine) { sink.engine.reset() }
            mixJob?.cancel()
            mixJob = null
          }
          scheduleCrossfade()
        }
        // A candidate just analysed may be a better next song than the one queued: choose again, so
        // the queue follows the analysis instead of freezing what it knew when the song began.
        isCandidate -> reconsiderBestNext(analysedId = mediaId, currentId = currentId)
      }
    }
  }

  /** How many times per song the next song may be chosen again as the analysis lands. */
  private var bestNextRechecks = 0
  private var bestNextRechecksFor: String? = null

  /**
   * Chooses the next song again once a candidate has been analysed. Bounded per song, and never
   * while a blend is armed or running: by then the pair is fixed (the hand-over reads the queue).
   * The decision comes first: a re-check that changes nothing must not touch the mix already lined
   * up for this song — cancelling it put the outgoing song back on screen for a moment.
   */
  private suspend fun reconsiderBestNext(analysedId: String, currentId: String?) {
    if (currentId == null) return
    if (bestNextRechecksFor != currentId) {
      bestNextRechecksFor = currentId
      bestNextRechecks = 0
    }
    if (bestNextRechecks >= MAX_BEST_NEXT_RECHECKS) return
    if (isAutomixing.value || activeAutomixPlan != null) return
    // Near the end of the song a new next one could not be rendered in time (the look-ahead now runs
    // up to 25 s before a blend): it is left for the transition after, unless the next song is not
    // analyzed either, and would only be faded into anyway.
    val left = player.duration.takeIf { it != C.TIME_UNSET }?.minus(player.currentPosition)
    if (left != null && left < BEST_NEXT_LATEST_MS) {
      val nextIndex = player.nextMediaItemIndex
      val nextId = if (nextIndex == C.INDEX_UNSET) null else player.getMediaItemAt(nextIndex).mediaId
      if (nextId != null && withContext(Dispatchers.IO) { isAnalysisReady(nextId) }) return
    }
    bestNextRechecks++
    automixLog("best next for $currentId: looking again, $analysedId was just analyzed")
    bestNextPickedFor = null
    if (!pickBestNextSong()) return
    // The queue moved: the blend lined up for the old next song is planned again for the new one.
    mixJob?.cancel()
    scheduleCrossfade()
  }

  private fun isNextItemGapless(): Boolean {
    val currentMediaItem = player.currentMediaItem ?: return false
    if (currentMediaItem.mediaId.isLocalMediaId()) {
      return false // Allow crossfade/automix for local media
    }
    val current = currentMediaItem.mediaMetadata
    val nextIndex = player.nextMediaItemIndex
    if (nextIndex == C.INDEX_UNSET) return false
    val next = player.getMediaItemAt(nextIndex).mediaMetadata
    return current.albumTitle != null && current.albumTitle == next.albumTitle
  }

  private fun releasePrebuffered() {
    val pb = prebuffered ?: return
    prebuffered = null
    playerDuckProcessors.remove(pb.player)
    playerMixSinks.remove(pb.player)
    playerSilenceProcessors.remove(pb.player)
    playerStereoWideners.remove(pb.player)
    playerEqProcessors.remove(pb.player)?.let { dspController.removeAudioProcessor(it) }
    try {
      pb.player.removeListener(secondaryPlayerListener)
      pb.player.stop()
      pb.player.clearMediaItems()
      pb.player.release()
    } catch (e: Exception) {
      Timber.tag(TAG).d(e, "Failed to release prebuffered crossfade player")
    }
  }

  /**
   * Builds and prepares the secondary player ahead of the actual trigger, muted and not yet
   * playing, so the blend doesn't have to cold-start a fresh decode/buffer right when it needs to
   * be audible. Adopted by [startCrossfade] if it's still valid by then.
   */
  private fun prebufferSecondaryPlayer(plan: AutomixPlan?) {
    if (isCrossfading.value || secondaryPlayer != null || prebuffered != null) return

    val savedRepeatMode = player.repeatMode
    val savedShuffleEnabled = player.shuffleModeEnabled
    if (
      isBitPerfectEnabled &&
        usbDacManager.activeDacFlow.value is echo.music.usbaudio.DacDeviceState.Connected
    ) {
      return
    }
    val targetIndex =
      if (savedRepeatMode == REPEAT_MODE_ONE) {
        player.currentMediaItemIndex
      } else {
        player.nextMediaItemIndex
      }
    if (targetIndex == C.INDEX_UNSET) return
    val targetMediaId = player.getMediaItemAt(targetIndex).mediaId

    val startTime = android.os.SystemClock.elapsedRealtime()
    val secPlayer = createExoPlayer()
    secPlayer.addListener(secondaryPlayerListener)
    secPlayer.addListener(
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_READY) {
            val bufferTime = android.os.SystemClock.elapsedRealtime() - startTime
            if (bufferTime > 0) {
              preArmManager.recordPreparationDuration(bufferTime)
            }
            secPlayer.removeListener(this)
          }
        }
      },
    )

    val itemCount = player.mediaItemCount
    val items = mutableListOf<MediaItem>()
    for (i in 0 until itemCount) items.add(player.getMediaItemAt(i))
    secPlayer.setMediaItems(items)

    val startMs = plan?.incomingStartMs ?: 0L
    secPlayer.seekTo(targetIndex, startMs)
    if (plan != null) {
      val base =
        try {
          player.playbackParameters
        } catch (e: Exception) {
          PlaybackParameters.DEFAULT
        }
      if (base != PlaybackParameters.DEFAULT) secPlayer.playbackParameters = base
      // A plan carries the user's speed plus the stretch to the outgoing tempo.
      secPlayer.playbackParameters = plan.incomingParameters
    }
    secPlayer.volume = 0f
    secPlayer.repeatMode = savedRepeatMode
    secPlayer.shuffleModeEnabled = savedShuffleEnabled
    secPlayer.prepare() // playWhenReady left false: buffers ahead without playing.

    prebuffered = PrebufferedTransition(secPlayer, plan, targetMediaId, startTime, startMs)
  }

  private fun startCrossfade(plan: AutomixPlan? = null) {
    if (isCrossfading.value) return
    automixLog(
      "start: plain crossfade at pos ${player.currentPosition}"
    )
    // Safety net only: the trigger above already waits for a manual skip fade to finish.
    if (skipFadeJob?.isActive == true) return
    if (
      isBitPerfectEnabled &&
        usbDacManager.activeDacFlow.value is echo.music.usbaudio.DacDeviceState.Connected
    ) {
      return
    }

    val savedRepeatMode = player.repeatMode
    val savedShuffleEnabled = player.shuffleModeEnabled

    val targetIndex =
      if (savedRepeatMode == REPEAT_MODE_ONE) {
        player.currentMediaItemIndex
      } else {
        player.nextMediaItemIndex
      }
    if (targetIndex == C.INDEX_UNSET) return
    val targetMediaId = player.getMediaItemAt(targetIndex).mediaId

    activeAutomixPlan = plan

    val pb = prebuffered
    val secPlayer: ExoPlayer
    if (pb != null && pb.targetMediaId == targetMediaId) {
      // Already buffered ahead of time — adopt it instead of cold-starting a new one.
      secPlayer = pb.player
      activeAutomixPlan = pb.plan
      prebuffered = null
    } else {
      releasePrebuffered() // stale — buffered for a track that's no longer next.

      secPlayer = createExoPlayer()
      secPlayer.addListener(secondaryPlayerListener)

      val itemCount = player.mediaItemCount
      val items = mutableListOf<MediaItem>()
      for (i in 0 until itemCount) items.add(player.getMediaItemAt(i))
      secPlayer.setMediaItems(items)

      // Beat-aligned: start the incoming track on its first downbeat.
      secPlayer.seekTo(targetIndex, plan?.incomingStartMs ?: 0)
      if (plan != null) {
        val base =
          try {
            player.playbackParameters
          } catch (e: Exception) {
            PlaybackParameters.DEFAULT
          }
        if (base != PlaybackParameters.DEFAULT) secPlayer.playbackParameters = base
        // A plan carries the user's speed plus the stretch to the outgoing tempo.
        secPlayer.playbackParameters = plan.incomingParameters
      }
      secPlayer.volume = 0f
      secPlayer.repeatMode = savedRepeatMode
      secPlayer.shuffleModeEnabled = savedShuffleEnabled
      secPlayer.prepare()
    }

    secondaryPlayer = secPlayer
    secPlayer.playWhenReady = true

    performCrossfadeSwap()

    if (savedShuffleEnabled && savedRepeatMode != REPEAT_MODE_ONE) {
      val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
      applyShuffleOrder(player.currentMediaItemIndex, player.mediaItemCount, shufflePlaylistFirst)
    }
  }

  private fun performCrossfadeSwap() {
    isCrossfading.value = true
    isAutomixing.value = activeAutomixPlan?.isBeatMatch == true
    if (activeAutomixPlan != null) {
      automixDebugInfo.value = automixDebugInfo.value?.copy(status = "automixing now")
    }
    val nextPlayer = secondaryPlayer ?: return
    val currentPlayer = player

    fadingPlayer = currentPlayer
    player = nextPlayer
    player.playlistMetadata = currentPlayer.playlistMetadata
    player.pauseAtEndOfMediaItems = pauseAtEndOwner != null && pauseAtEndOwner === currentQueue
    _playerFlow.value = player
    secondaryPlayer = null

    currentPlayer.removeListener(this)
    currentPlayer.removeListener(sleepTimer)

    // The outgoing player keeps its full playlist and keeps advancing in real time
    // while it fades out. If it reaches its own natural end before cleanupCrossfade
    // stops it (trigger-time math off, or the fade loop lagging behind due to a
    // scheduling hiccup), it would auto-advance on its own — playing the next track
    // a second time, or wrapping to track 1 on repeat-all. Truncate its playlist so
    // it has nowhere to advance to; worst case it just stops.
    try {
      val idx = currentPlayer.currentMediaItemIndex
      if (idx != C.INDEX_UNSET && idx + 1 < currentPlayer.mediaItemCount) {
        currentPlayer.removeMediaItems(idx + 1, currentPlayer.mediaItemCount)
      }
      currentPlayer.repeatMode = REPEAT_MODE_OFF
    } catch (e: Exception) {
      Timber.tag(TAG).d(e, "Failed to truncate fading player's playlist")
    }

    player.addListener(
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          if (isPlaying) {
            consecutiveRadioSkips = 0
          }
          syncFadingPlayerState(isPlaying)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
          syncFadingPlayerState(player.isPlaying)
        }

        private fun syncFadingPlayerState(isPlaying: Boolean) {
          if (isCrossfading.value && fadingPlayer != null) {
            try {
              if (isPlaying) {
                fadingPlayer?.play()
              } else if (
                !player.playWhenReady ||
                  player.playbackSuppressionReason !=
                    androidx.media3.common.Player.PLAYBACK_SUPPRESSION_REASON_NONE
              ) {
                fadingPlayer?.pause()
              }
            } catch (e: Exception) {
              Timber.tag(TAG).e(e, "Error syncing fadingPlayer play state")
            }
          } else {
            player.removeListener(this)
          }
        }
      },
    )

    nextPlayer.removeListener(secondaryPlayerListener)
    nextPlayer.addListener(this)
    nextPlayer.addListener(sleepTimer)

    sleepTimer.player = player

    try {
      ((mediaSession as MediaSession).player as? SessionArtworkPlayer)?.detachMixDisplay()
      (mediaSession as MediaSession).player =
        SessionArtworkPlayer(
          this,
          player,
          sessionLyricInfo,
          ::runWithSkipFade,
          ::settlePendingSkip,
          ::carTags,
        )
    } catch (e: Exception) {
      timber.log.Timber.e(e, "Failed to swap player in MediaSession")
    }

    trackedMediaItem = player.currentMediaItem
    trackedDurationMs =
      player.duration.takeIf { it > 0 && it != C.TIME_UNSET }
        ?: (player.currentMediaItem?.metadata?.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L)
    trackedAccumulatedPlayMs = 0L
    trackedPlayStartTs = if (player.isPlaying) System.currentTimeMillis() else 0L

    // The crossfade swap moves playback to a brand-new ExoPlayer with its own
    // audio session id, but this player's listener was attached after the
    // seek/prepare already happened, so no EVENT_MEDIA_ITEM_TRANSITION fires for
    // it. Without this, the LoudnessEnhancer and system-EQ session stay bound to
    // the outgoing (soon-to-be-released) session, so the incoming track plays
    // without normalization/EQ.
    currentMediaMetadata.value = player.currentMetadata
    resetInstantSilenceSkip()
    // Same reason: no transition fires for the incoming player, so warm the
    // covers of what follows it here.
    prefetchQueueArtwork()
    val oldSessionId = fadingPlayer?.audioSessionId
    // Keep the current enhancer (still bound to the outgoing session) alive and attached
    // through the fade instead of releasing it, so the outgoing track stays normalized
    // while it fades out. A fresh enhancer for the incoming session is created below.
    // cleanupCrossfade releases this once the fade is done.
    try {
      fadingLoudnessEnhancer?.release()
    } catch (e: Exception) {
      Timber.tag(TAG).d(e, "Failed releasing stale fading enhancer")
    }
    fadingLoudnessEnhancer = loudnessEnhancer
    loudnessEnhancer = null
    if (isAudioEffectSessionOpened) {
      if (oldSessionId != null && oldSessionId != C.AUDIO_SESSION_ID_UNSET && oldSessionId > 0) {
        sendBroadcast(
          Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, oldSessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
          },
        )
      }
      isAudioEffectSessionOpened = false
      openAudioEffectSession()
    } else {
      setupLoudnessEnhancer()
    }

    val fadeOverride = crossfadeFadeOverrideMs
    crossfadeFadeOverrideMs = null
    crossfadeJob = scope.launch {
      val duration = fadeOverride ?: crossfadeDuration.toLong()
      // Fine-grained ramp: aim for ~15ms per volume step so each gain increment is
      // below the threshold of audibility. Coarse steps (the old 100ms) make the fade
      // a stepped "zipper"/click; at 15ms the ramp sounds continuous. Volume writes are
      // near-free, so the extra steps cost nothing meaningful.
      val steps = (duration / 15L).toInt().coerceIn(50, 800)
      val stepTime = duration / steps
      val startVolume =
        try {
          fadingPlayer?.volume ?: 1f
        } catch (e: Exception) {
          1f
        }

      fun waitWhilePaused(): Boolean = !player.isPlaying &&
        player.playerError == null &&
        fadingPlayer?.playbackState != Player.STATE_ENDED

      fun outgoingGone(): Boolean =
        fadingPlayer?.playbackState == Player.STATE_ENDED ||
          fadingPlayer?.playbackState == Player.STATE_IDLE

      try {
        run {
          for (i in 0..steps) {
            if (!isActive) break
            while (isActive && waitWhilePaused()) delay(15)
            if (!isActive || player.playerError != null) break
            if (outgoingGone()) {
              player.volume = startVolume
              break
            }
            val gains =
              echo.music.iad1tya.playback.crossfade.EqualPowerCurve.calculateGains(
                (i / steps.toFloat()).coerceIn(0f, 1f)
              )
            try {
              player.volume = startVolume * gains.incomingGain
              fadingPlayer?.volume = startVolume * gains.outgoingGain
            } catch (e: Exception) {
              break
            }
            delay(stepTime)
          }
        }
      } finally {
        try {
          fadingPlayer?.volume = 0f
          player.volume = startVolume
        } catch (e: Exception) {
          Timber.tag(TAG).d(e, "Crossfade volume reset skipped, player likely released")
        }
        cleanupCrossfade()
        activeAutomixPlan = null
      }
    }
  }

  private fun cleanupCrossfade() {
    try {
      fadingLoudnessEnhancer?.release()
    } catch (e: Exception) {
      Timber.tag(TAG).d(e, "Failed releasing fading enhancer")
    } finally {
      fadingLoudnessEnhancer = null
    }
    fadingPlayer?.let { playerDuckProcessors.remove(it) }
    fadingPlayer?.let { playerMixSinks.remove(it) }
    fadingPlayer?.let { playerStereoWideners.remove(it) }
    fadingPlayer?.let {
      playerEqProcessors.remove(it)?.let { eq -> dspController.removeAudioProcessor(eq) }
    }
    fadingPlayer?.stop()
    fadingPlayer?.clearMediaItems()
    fadingPlayer?.release()
    fadingPlayer = null
    isCrossfading.value = false
    isAutomixing.value = false
    if (isRunning) sleepTimer.notifySongTransition()
  }

  companion object {
    /** Android Auto controllers (systemui is left out: on phones it is always connected). */
    private val AUTOMOTIVE_PACKAGES =
      setOf("com.google.android.projection.gearhead", "com.google.android.gms.car")

    /** Songs left in a page-less queue at which related songs are appended. */
    private const val QUEUE_EXTEND_THRESHOLD = 3
    private const val SKIP_FADE_OUT_MS = 100L
    private const val SKIP_FADE_IN_MS = 180L
    private const val SKIP_FADE_STEPS = 10
    private const val SKIP_FADE_MAX_WAIT_MS = 5_000L
    /** Throughput from which an addon's lossless stream is used (matches AdaptiveAbrPolicy). */
    private const val LOSSLESS_MIN_BITRATE = 2_500_000L
    /** Below this, "Auto" takes YouTube's low quality. */
    private const val YOUTUBE_HIGH_MIN_BITRATE = 250_000L
    /** How long lossless pauses after playback stalled on it. */
    private const val ADDON_STALL_COOLDOWN_MS = 5 * 60_000L
    /** How long a song whose addon stream failed plays from YouTube. */
    private const val ADDON_FALLBACK_MS = 3 * 60_000L
    /** 429/503 retries for one song before it counts as failed, and the base backoff. */
    private const val MAX_RATE_LIMIT_RETRIES = 4
    private const val RATE_LIMIT_BACKOFF_MS = 3_000L
    /** While the host paces us, prefetching stays off and playback waits instead of re-fetching. */
    private const val RATE_LIMIT_COOLDOWN_MS = 2 * 60_000L
    /**
     * How much of an upcoming lossless file is pulled ahead. A four-minute FLAC is ~40 MB, so
     * caching whole files for several upcoming songs was what got the host to answer 429; 8 MB is
     * roughly a minute of audio, enough for an instant start.
     */
    private const val ADDON_PREFETCH_MAX_BYTES = 8L * 1024L * 1024L
    /** Waiting for data this soon after a seek or a track change is not a stall. */
    private const val STALL_GRACE_MS = 3_000L
    private const val CACHE_SOURCE_KEY = "echo-source"
    /** The mix engine starts decoding the next song this long before the blend. */
    /**
   * How long before the blend the preparation starts: fetching the next song's first megabytes and
   * decoding both songs' windows to line the beats up takes seconds (measured ~25 s on the phone).
   * With 25 s of lead the blend was armed too late and skipped every time. The whole render (both
   * decodes, Beat This! on both, up to five checked tries) took 20-67 s on the phone, and with 70 s
   * two blends in an evening were still rendering when they came ("could not be rendered").
   */
  private const val MIX_DECODE_LEAD_MS = 150_000L
  /** The render stops refining this long before the blend and keeps its best try. */
  private const val MIX_RENDER_FINISH_MS = 6_000L
  /**
   * After the render the look-ahead may run again while the blend is further than this: one
   * analysis takes 12-20 s on the phone now, and none may still be running in the blend. 75 s left
   * a song of two minutes about one analysis, and the queue fell behind after a re-analysis; 25 s
   * still covers the longest one started just before it.
   */
  private const val MIX_QUIET_LEAD_MS = 25_000L
  /** The next song, analyzed, is not chosen again once the song playing has less than this left. */
  private const val BEST_NEXT_LATEST_MS = 90_000L
  /** The fade when a mix could not be rendered: long, not the quick crossfade at the very end. */
  private const val MIX_FALLBACK_FADE_MS = 16_000L
  /** The fade at the end of a song that could not be planned: nothing is known about its voices. */
  private const val MIX_UNPLANNED_FADE_MS = 8_000L
  /** With less than this before the blend, lining the beats up is skipped (it takes seconds). */
  private const val MIX_ALIGN_MIN_LEAD_MS = 3_000L

  /** Without its beats lined up, a blend longer than this drifts: it is not run (a short one holds). */
  private const val MIX_UNALIGNED_MAX_OVERLAP_MS = 16_000L
    /** Beats after the blend over which the engine brings the next song back to its own tempo. */
    private const val MIX_EASE_BEATS = 8
    private const val ANALYSIS_QUEUE_MAX = 300
    private const val ANALYSIS_IDLE_GRACE_MS = 15_000L
    private const val ANALYSIS_BATTERY_PAUSE_MS = 2_000L
    private const val ANALYSIS_LOW_MEMORY_PAUSE_MS = 60_000L
    const val PERSISTENT_MIX_FILE = "persistent_mix.data"
    /** A song whose analysis failed (no tempo stored) is tried again after this. */
    private const val ANALYSIS_RETRY_FAILED_MS = 10 * 60_000L
    /** Resolution of the stream the analysis reads: a resolution that hangs must not freeze it. */
    private const val ANALYSIS_RESOLVE_TIMEOUT_MS = 20_000L
    /** The head of the next song fetched for a blend the prefetcher had not reached yet. */
    private const val MIX_PREFETCH_BYTES = 6L * 1024 * 1024
    /** The end of a song fetched for a blend: a WebM's cues, which its decoder reads first. */
    private const val MIX_TAIL_BYTES = 512L * 1024
    private const val MIN_BEST_PART_FREE_DISK_BYTES = 1_536L * 1024L * 1024L // 1.5 GB
    /** An armed render is planned again on a new analysis only this far from its blend (a render takes ~20 s). */
    private const val MIX_REPLAN_ARMED_MS = 45_000L
    /** The outgoing song fetched for its render: its blend is near its end, past what the player buffered. */
    private const val MIX_OUTGOING_FETCH_BYTES = 24L * 1024 * 1024
    /** How long a blend waits for those bytes before falling back to a plain transition. */
    private const val MIX_PREPARE_TIMEOUT_MS = 20_000L
    /** Decodes of a song for a render before the transition goes plain. */
    private const val MIX_DECODE_TRIES = 3
    /** How much of a song is fetched for its analysis when it is not downloaded (network). */
    private const val MAX_FETCH_BYTES_FOR_ANALYSIS = 12L * 1024 * 1024
    /** A downloaded song is read from the phone: its whole file, whatever its size. */
    private const val MAX_LOCAL_ANALYSIS_BYTES = 512L * 1024 * 1024
    /** How long a Mix press waits for its queue to start. */
    private const val MIX_PENDING_MS = 10_000L
    private const val ANALYSIS_LOW_BATTERY_PERCENT = 20
    /** Blend progress from which the screen shows the next song. */
    private const val MIX_SHOW_NEXT_AT = 0.5f
    /** Room after the blend (the tempo ramp, the player taking over) before the outgoing song ends. */
    /**
   * Room the blend keeps before the outgoing stream ends. Enough for a stream that proves a little
   * shorter than the length the player reports: with less, the song ended inside the blend, the
   * player jumped to the next one from its start and the mixer gave up ("mix dropped").
   */
  private const val MIX_TAIL_ROOM_MS = 4_000L
    /** Beat-matched blends between the two players (off: filtered blends only). */
    private const val AUTOMIX_BEAT_SYNC = true
    /** How many of the next songs "Pick the best next song" chooses from. */
    /** How much of the queue "pick the best next song" looks at: all of a normal one, up to this. */
    private const val BEST_NEXT_SCAN = 200
    /** Times per song the next song may be chosen again as the analysis lands. */
    private const val MAX_BEST_NEXT_RECHECKS = 4
    /** A death this soon after a track call is taken for a crash inside Beat This!, not the system. */
    private const val TRACKER_CRASH_WINDOW_MS = 60_000L
    /** Deaths inside the model after which it is left off (it would kill the app every time). */
    private const val MAX_TRACKER_CRASHES = 3
    /**
     * How far before the blend point the engine must still be to arm: less and the decoder's start
     * lands past it, which left the engine no hand-over to ask for and started the next song at 0:00.
     */
    private const val MIX_ARM_MARGIN_MS = 1_500L
    /** How long the song a mix showed may stay up while the player catches up with it. */
    private const val MIX_DISPLAY_SETTLE_MS = 1_500L
    private const val CACHE_SOURCE_ADDON = "addon"
    private const val CACHE_SOURCE_YOUTUBE = "youtube"
    private const val YT_LOW_BITRATE_FALLBACK_BPS = 200_000
    private const val CACHE_QUALITY_KEY = "echo-quality"
    private const val CACHE_MIME_KEY = "echo-mime"
    private const val CACHE_ITAG_KEY = "echo-itag"
    private const val CACHE_LENGTH_KEY = "echo-content-length"
    private const val CACHE_VERSION_KEY = "echo-cache-version"
    // Manual cache schema version (1..99). Bump ONLY when on-disk cache format becomes incompatible.
    // Values >= 100 represent legacy BuildConfig.VERSION_CODE stamps and remain valid.
    internal const val CACHE_SCHEMA_VERSION = 1L

    /**
     * Preserves valid cached songs across normal app updates.
     * - Rejects untagged entries (`<= 0L`).
     * - Accepts current schema version (`1L..99L` matching [currentSchemaVersion]).
     * - Accepts legacy `BuildConfig.VERSION_CODE` tags (`>= 100L`) so existing cached songs survive.
     */
    internal fun isCacheVersionCompatible(
      recordedVersion: Long,
      currentSchemaVersion: Long = CACHE_SCHEMA_VERSION,
    ): Boolean =
      when {
        recordedVersion <= 0L -> false
        recordedVersion >= 100L -> true
        else -> recordedVersion == currentSchemaVersion
      }

    /**
     * Cached YouTube bytes are stale when they were stored at another quality tier (or untagged).
     */
    internal fun isYoutubeCacheStale(recordedTier: String?, wantedTier: String): Boolean =
      recordedTier == null || recordedTier != wantedTier
    /** A saved episode position is applied only while the episode is still at its start. */
    private const val RESUME_START_WINDOW_MS = 5_000L
    private const val PODCAST_SAVE_INTERVAL_MS = 5_000L
    private const val EPISODE_REPORT_INTERVAL_MS = 30_000L
    private const val EPISODE_REPORT_RETRY_MS = 60_000L
    private const val QUEUE_RESTORE_WAIT_MS = 8_000L
    private const val ARTWORK_WARM_TIMEOUT_MS = 2_000L
    private const val NEXT_EPISODE_MAX_PAGES = 20

    private val YOUTUBE_VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")

    /** Upcoming queue items whose covers are kept ready for the car. */
    private const val ARTWORK_PREFETCH_COUNT = 2
    const val ROOT = "root"
    const val SONG = "song"
    const val ARTIST = "artist"
    const val ALBUM = "album"
    const val PLAYLIST = "playlist"
    const val YOUTUBE_PLAYLIST = "youtube_playlist"
    const val YOUTUBE_ARTIST = "youtube_artist"
    const val HOME = "home"
    const val HOME_SECTION = "home_section"
    const val LIBRARY = "library"
    const val HISTORY = "history"
    const val PODCAST = "podcast"
    const val SEARCH = "search"
    const val SHUFFLE_ACTION = "__shuffle__"

    const val CHANNEL_ID = "music_channel_01"
    const val NOTIFICATION_ID = 888
    const val ERROR_CODE_NO_STREAM = 1000001
    const val CHUNK_LENGTH = 512 * 1024L
    const val PERSISTENT_QUEUE_FILE = "persistent_queue.data"
    const val PERSISTENT_QUEUE_META_FILE = "persistent_queue_meta.json"
    const val PERSISTENT_AUTOMIX_FILE = "persistent_automix.data"
    const val PERSISTENT_PLAYER_STATE_FILE = "persistent_player_state.data"
    const val MAX_CONSECUTIVE_ERR = 5
    const val MAX_RETRY_COUNT = 10

    // Wide enough for AGGRESSIVE preset (+700mB) stacked on top of positive
    // loudness-normalization gain, without letting the two combine into distortion.
    private const val MAX_GAIN_MB = 1000
    private const val MIN_GAIN_MB = -1500

    /** Fixed side-channel boost applied when the spatial-audio toggle is on. */
    private const val SPATIAL_AUDIO_WIDTH = 1.4f

    private const val TAG = "MusicService"

    @Volatile
    var isRunning = false
      private set

    /** The running service, held weakly so the companion can't leak it. */
    @Volatile private var instanceRef: java.lang.ref.WeakReference<MusicService>? = null

    fun currentInstance(): MusicService? = instanceRef?.get()

    /** Timestamp of the last genuine cold Bluetooth / headset playback button press. */
    @Volatile private var coldMediaButtonWakeAtMs: Long = 0L
    private const val COLD_MEDIA_BUTTON_WAKE_WINDOW_MS = 15_000L

    fun markColdMediaButtonWake() {
      coldMediaButtonWakeAtMs = android.os.SystemClock.elapsedRealtime()
    }

    fun isWithinColdMediaButtonWake(): Boolean {
      val at = coldMediaButtonWakeAtMs
      return at > 0L && (android.os.SystemClock.elapsedRealtime() - at) in 0..COLD_MEDIA_BUTTON_WAKE_WINDOW_MS
    }

    /**
     * True when a media button can immediately act on an active queue. Cold presses are also
     * permitted by [EchoMediaButtonReceiver] via [markColdMediaButtonWake].
     */
    fun canHandleMediaButton(): Boolean {
      if (!isRunning) return false
      val service = instanceRef?.get() ?: return false
      return runCatching { service.player.mediaItemCount > 0 }.getOrDefault(false)
    }
  }

  private var preloadJob: kotlinx.coroutines.Job? = null
  private val preferredAddonCacheLock = Any()
  private val preferredAddonGeneration = java.util.concurrent.atomic.AtomicLong(0L)

  private fun isPreferredAddonGenerationCurrent(generation: Long): Boolean =
    synchronized(preferredAddonCacheLock) { preferredAddonGeneration.get() == generation }

  /**
   * Per-song invalidation counter for [songUrlCache]. Clearing a song's URLs bumps it, so a
   * resolution that started before the clear can't write its (possibly refused) URL back in.
   */
  private val songUrlGenerations = java.util.concurrent.ConcurrentHashMap<String, Long>()

  // Read under the same lock as invalidateSongUrls so a read can't interleave with a clear.
  // The lock is reentrant, so cacheStreamIfCurrentPreferredAddonGeneration can call this too.
  private fun songUrlGeneration(mediaId: String): Long =
    synchronized(preferredAddonCacheLock) { songUrlGenerations[mediaId] ?: 0L }

  /** Drops every cached URL of [mediaId], whatever quality it was cached under. */
  private fun invalidateSongUrls(mediaId: String) {
    synchronized(preferredAddonCacheLock) {
      songUrlGenerations.merge(mediaId, 1L, Long::plus)
      songUrlCache.keys.filter { it.startsWith("${mediaId}_") }.forEach { songUrlCache.remove(it) }
    }
  }

  /**
   * Caches [stream] unless the preferred addon changed during resolution (returns false). When
   * [mediaId]'s URLs were invalidated after [mediaGeneration] was taken, the stale result is simply
   * not cached; that is not an error, so it still returns true.
   */
  private fun cacheStreamIfCurrentPreferredAddonGeneration(
    generation: Long,
    cacheKey: String,
    stream: ResolvedStream,
    mediaId: String? = null,
    mediaGeneration: Long = 0L,
  ): Boolean =
    synchronized(preferredAddonCacheLock) {
      if (preferredAddonGeneration.get() != generation) {
        false
      } else {
        if (mediaId == null || songUrlGeneration(mediaId) == mediaGeneration) {
          songUrlCache[cacheKey] = stream
          val currentId = currentMediaMetadata.value?.id
          if (currentId != null && (mediaId == currentId || cacheKey.startsWith("${currentId}_"))) {
            syncActiveAddonState(currentId)
          }
        }
        true
      }
    }

  /**
   * Pulls the head of [stream] into the player cache so the song starts without waiting, bounded to
   * [maxBytes]. The bound matters for lossless: a four-minute FLAC is ~40 MB, and caching whole
   * files for the next songs on every track change is what got the CDN to answer 429 — which then
   * failed playback of the song already playing. A 429/503 here marks the host as pacing, so
   * prefetching pauses instead of extending the window.
   */
  private suspend fun prefetchStreamBytes(stream: ResolvedStream, mediaId: String, maxBytes: Long): Boolean {
    try {
      // Unbounded, and stopped after [maxBytes]: a bounded request never tells the cache the
      // file's length, and without it a FLAC with no seek table cannot be seeked.
      val dataSpec =
        DataSpec.Builder()
          .setUri(stream.url.toUri())
          .setHttpRequestHeaders(stream.headers)
          // The key the player reads under: a mix's own, so these YouTube bytes do not land in
          // (or get answered from) the downloaded file's cache entry.
          .setKey(mediaId)
          .build()
      val source = createWritablePlayerCacheDataSource().createDataSource()
      try {
        source.open(dataSpec)
        val buffer = ByteArray(64 * 1024)
        var read = 0L
        while (read < maxBytes) {
          kotlinx.coroutines.yield()
          val n = source.read(buffer, 0, buffer.size)
          if (n == C.RESULT_END_OF_INPUT) break
          read += n
        }
      } finally {
        runCatching { source.close() }
      }
      Timber.tag(TAG).d("Prefetched the first $maxBytes bytes of $mediaId")
      return true
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (e: Exception) {
      val paced =
        e is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException &&
          (e.responseCode == 429 || e.responseCode == 503)
      if (paced) {
        lastAddonRateLimitAtMs = android.os.SystemClock.elapsedRealtime()
        Timber.tag(TAG).i("Host paced the prefetch of $mediaId (429/503): pausing prefetch")
        automixLog("mix: the host paced the prefetch of $mediaId (429/503)")
      } else {
        Timber.tag(TAG).e(e, "Prefetching bytes failed for $mediaId")
        // In the release log too: a prefetch that fails in milliseconds is an expired link, and
        // without this line it only shows up as "the next song could not be buffered in time".
        automixLog(
          "mix: prefetching $mediaId failed (${e.javaClass.simpleName}: ${e.message})",
        )
      }
      return false
    }
  }

  /**
   * Fetches the first seconds of the next song into the player's cache, for a blend that is about
   * to be armed: the mixer decodes the bytes the player will play, and a song the prefetcher has
   * not reached yet would otherwise leave it nothing to decode (a plain crossfade).
   */
  private suspend fun prepareNextForMix(mediaId: String, bytes: Long = MIX_PREFETCH_BYTES) {
    if (mediaId.isLocalMediaId()) return
    if (!hasYouTubeFallback(mediaId)) return
    val quality = getEffectiveAudioQuality()
    val key = "${mediaId}_${quality.name}"
    suspend fun resolveNow(): ResolvedStream? =
      withContext(Dispatchers.IO) {
        echo.music.iad1tya.utils.YTPlayerUtils.playerResponseForPlayback(
            videoId = mediaId,
            audioQuality = quality,
            connectivityManager = connectivityManager,
          )
          .getOrNull()
          ?.let(ResolvedStream::from)
      }
    val cached =
      songUrlCache[key]?.takeIf {
        it.expiresAtMs > System.currentTimeMillis() && !it.isFromExtension
      }
    val resolutionGeneration = preferredAddonGeneration.get()
    val urlGeneration = songUrlGeneration(mediaId)
    val resolved =
      cached
        ?: run {
          val playback =
            withContext(Dispatchers.IO) {
                echo.music.iad1tya.utils.YTPlayerUtils.playerResponseForPlayback(
                  videoId = mediaId,
                  audioQuality = quality,
                  connectivityManager = connectivityManager,
                )
              }
              .getOrNull() ?: return
          val srcTag =
            StreamReliabilityPolicy.computeSourceTag(
              fromAddon = false,
              mimeType = playback.format.mimeType,
              bitrate = playback.format.bitrate,
              quality = quality,
            )
          ResolvedStream.from(playback, sourceTag = srcTag).also {
            cacheStreamIfCurrentPreferredAddonGeneration(
              generation = resolutionGeneration,
              cacheKey = key,
              stream = it,
              mediaId = mediaId,
              mediaGeneration = urlGeneration,
            )
          }
        }
    automixLog(
      "mix: fetching the first ${bytes / (1024 * 1024)} MB of $mediaId for the blend",
    )
    // The reads block: off the main thread (runMix runs on the service's main scope).
    val ok = withContext(Dispatchers.IO) { prefetchStreamBytes(resolved, mediaId, bytes) }
    // A link kept from an earlier resolution can be expired, and YouTube answers it with a 403 at
    // once: the player would resolve it again anyway, so this is done once here too.
    val fetched = ok || resolveNow()?.let { fresh ->
      automixLog("mix: fetching $mediaId again on a fresh link, the cached one was refused")
      withContext(Dispatchers.IO) { prefetchStreamBytes(fresh, mediaId, bytes) }
    } == true
    // The end of the file too: a WebM keeps its index (its cues) at its end, and the decoder reads it
    // before any audio. A song longer than the bytes fetched could not be opened ("Failed to
    // instantiate extractor"): 15 club blends of an evening turned into plain fades for it.
    if (fetched) withContext(Dispatchers.IO) { prefetchStreamTail(resolved, mediaId) }
  }

  /** The last [MIX_TAIL_BYTES] of a song already started in the player's cache (see prepareNextForMix). */
  private fun prefetchStreamTail(stream: ResolvedStream, mediaId: String) {
    val length = androidx.media3.datasource.cache.ContentMetadata.getContentLength(playerCache.getContentMetadata(mediaId))
    if (length <= 0) return
    val from = maxOf(0L, length - MIX_TAIL_BYTES)
    if (playerCache.isCached(mediaId, from, length - from)) return
    try {
      val source = createWritablePlayerCacheDataSource().createDataSource()
      try {
        source.open(
          DataSpec.Builder().setUri(stream.url.toUri()).setHttpRequestHeaders(stream.headers).setKey(mediaId).setPosition(from).build(),
        )
        val buffer = ByteArray(64 * 1024)
        while (source.read(buffer, 0, buffer.size) != C.RESULT_END_OF_INPUT) Unit
      } finally {
        runCatching { source.close() }
      }
    } catch (e: Exception) {
      automixLog("mix: fetching the end of $mediaId failed (${e.javaClass.simpleName}: ${e.message})")
    }
  }

  data class BestPartPrefetchRequest(
    val mediaId: String,
    val durationMs: Long,
    val lyricsText: String? = null,
    val isActive: Boolean = false,
  )

  private var bestPartPrefetchJob: Job? = null

  fun cancelBestPartPrefetches() {
    bestPartPrefetchJob?.cancel()
    bestPartPrefetchJob = null
  }

  /**
   * Byte-smart Best-Part prefetch for Music Flow: warms the active song first, then up to the
   * next 3 songs into the unified `media_store` [playerCache] under `key = mediaId` with exact
   * [claimPlayerCache] metadata tags so playback AND `0:00` full-song expansion reuse every byte.
   */
  fun prefetchBestPartWindow(requests: List<BestPartPrefetchRequest>) {
    if (isServiceDestroyed || requests.isEmpty()) return
    if (!scope.isActive) return
    val prioritized =
      requests
        .filter { it.mediaId.isNotBlank() && !it.mediaId.isLocalMediaId() }
        .distinctBy { it.mediaId }
        .sortedByDescending { it.isActive }
        .take(4)
    if (prioritized.isEmpty()) return

    cancelBestPartPrefetches()
    bestPartPrefetchJob =
      scope.launch(Dispatchers.IO) {
        val quality = getEffectiveAudioQuality()
        val mediaStoreDir = filesDir.resolve("media_store")
        for (req in prioritized) {
          if (!isActive) break
          if (!canRunBestPartPrefetch(mediaStoreDir)) break

          // 0-byte fast skip: already fully downloaded or completely cached.
          if (com.music.echo.playback.ProgressiveTrackBufferer.isMarkedComplete(playerCache, req.mediaId)) {
            continue
          }
          val downloadedLen =
            androidx.media3.datasource.cache.ContentMetadata.getContentLength(
              downloadCache.getContentMetadata(req.mediaId),
            )
          if (downloadedLen > 0L && downloadCache.isCached(req.mediaId, 0L, downloadedLen)) {
            continue
          }
          if (!com.music.echo.playback.ProgressiveTrackBufferer.tryAcquireFlight(req.mediaId)) {
            continue
          }
          try {
            prefetchSingleBestPart(req, quality, mediaStoreDir)
          } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
          } catch (e: Exception) {
            Timber.tag(TAG).d(e, "Best-part prefetch skipped for ${req.mediaId}")
          } finally {
            com.music.echo.playback.ProgressiveTrackBufferer.releaseFlight(req.mediaId)
          }
        }
      }
  }

  private fun canRunBestPartPrefetch(mediaStoreDir: java.io.File): Boolean {
    if (dataSaverEnabledSnapshot) return false
    if (echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) return false
    if (isRateLimitedRecently()) return false
    val perf = echo.music.iad1tya.utils.DevicePerformanceGovernor.state.value
    if (perf.isPowerSaveMode || perf.isThermallyThrottled || perf.isUnderMemoryPressure) return false
    val freeBytes =
      runCatching { android.os.StatFs(mediaStoreDir.path).availableBytes }.getOrDefault(-1L)
    if (freeBytes in 0L until MIN_BEST_PART_FREE_DISK_BYTES) return false
    return true
  }

  private suspend fun resolveBestPartStream(
    mediaId: String,
    quality: echo.music.iad1tya.constants.AudioQuality,
    forceFresh: Boolean,
  ): ResolvedStream? {
    val cacheKey = "${mediaId}_${quality.name}"
    if (!forceFresh) {
      songUrlCache[cacheKey]?.takeIf {
        it.expiresAtMs > System.currentTimeMillis() && !it.isFromExtension
      }?.let { return it }
    } else {
      songUrlCache.remove(cacheKey)
    }
    if (!hasYouTubeFallback(mediaId)) return null
    val resolutionGeneration = preferredAddonGeneration.get()
    val urlGeneration = songUrlGeneration(mediaId)
    val sfKey =
      "$mediaId:${quality.name}:${echo.music.iad1tya.data.sources.TrackSourceOverrideStore.get(mediaId)?.mode?.name ?: "AUTO"}"
    val flight =
      if (forceFresh) {
        scope.async(Dispatchers.IO) {
          echo.music.iad1tya.utils.YTPlayerUtils.playerResponseForPlayback(
            videoId = mediaId,
            audioQuality = youtubeQualityFor(quality),
            connectivityManager = connectivityManager,
          )
        }
      } else {
        inFlightResolutions[sfKey]
          ?: scope.async(Dispatchers.IO) {
            try {
              echo.music.iad1tya.utils.YTPlayerUtils.playerResponseForPlayback(
                videoId = mediaId,
                audioQuality = youtubeQualityFor(quality),
                connectivityManager = connectivityManager,
              )
            } finally {
              inFlightResolutions.remove(sfKey)
            }
          }.also { inFlightResolutions.putIfAbsent(sfKey, it) }
      }
    val playback = flight.await().getOrNull() ?: return null
    val srcTag =
      StreamReliabilityPolicy.computeSourceTag(
        fromAddon = false,
        mimeType = playback.format.mimeType,
        bitrate = playback.format.bitrate,
        quality = quality,
      )
    val stream = ResolvedStream.from(playback, isFromExtension = false, sourceTag = srcTag)
    cacheStreamIfCurrentPreferredAddonGeneration(
      generation = resolutionGeneration,
      cacheKey = cacheKey,
      stream = stream,
      mediaId = mediaId,
      mediaGeneration = urlGeneration,
    )
    claimPlayerCache(
      mediaId = mediaId,
      fromAddon = false,
      savedCodec = database.format(mediaId).firstOrNull()?.codecs,
      quality = quality,
      itag = playback.format.itag,
      contentLength = playback.format.contentLength,
      sourceTag = srcTag,
      mimeType = playback.format.mimeType,
    )
    return stream
  }

  private suspend fun prefetchSingleBestPart(
    req: BestPartPrefetchRequest,
    quality: echo.music.iad1tya.constants.AudioQuality,
    mediaStoreDir: java.io.File,
  ) {
    var stream = resolveBestPartStream(req.mediaId, quality, forceFresh = false) ?: return
    var retriedAfter403 = false
    while (true) {
      val durationMs =
        stream.approxDurationMs?.takeIf { it > 0L } ?: req.durationMs.coerceAtLeast(0L)
      val window =
        echo.music.iad1tya.musicflow.BestPartResolver.resolveBestPart(
          durationMs = durationMs,
          lyricsText = req.lyricsText,
        )
      val ranges =
        BestPartRangeCalculator.planRanges(
          url = stream.url,
          mimeType = stream.mimeType,
          contentLength = stream.contentLength,
          durationMs = durationMs,
          bitrateBps = stream.bitrate,
          initRangeEnd = stream.initRangeEnd,
          indexRangeStart = stream.indexRangeStart,
          indexRangeEnd = stream.indexRangeEnd,
          windowStartMs = window?.startMs,
          windowEndMs = window?.endMs,
        )
      if (ranges.isEmpty()) return

      val cacheDataSource = createWritablePlayerCacheDataSource().createDataSource()
      var retryFresh = false
      for (range in ranges) {
        if (!kotlinx.coroutines.currentCoroutineContext().isActive) return
        if (!canRunBestPartPrefetch(mediaStoreDir)) return
        if (playerCache.isCached(req.mediaId, range.start, range.length)) continue
        val dataSpec =
          DataSpec.Builder()
            .setUri(stream.url.toUri())
            .setHttpRequestHeaders(stream.headers)
            .setKey(req.mediaId)
            .setPosition(range.start)
            .setLength(range.length)
            .build()
        try {
          CacheWriter(cacheDataSource, dataSpec, ByteArray(64 * 1024), null).cache()
        } catch (ce: kotlinx.coroutines.CancellationException) {
          throw ce
        } catch (e: androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) {
          when (e.responseCode) {
            429, 503 -> {
              lastAddonRateLimitAtMs = android.os.SystemClock.elapsedRealtime()
              Timber.tag(TAG).i("Best-part prefetch paced (${e.responseCode}) on ${req.mediaId}")
              return
            }
            403 -> {
              if (!retriedAfter403) {
                retriedAfter403 = true
                retryFresh = true
                break
              }
              return
            }
            else -> {
              Timber.tag(TAG).d("Best-part range failed (${e.responseCode}) on ${req.mediaId}")
              return
            }
          }
        }
      }
      if (retryFresh) {
        stream = resolveBestPartStream(req.mediaId, quality, forceFresh = true) ?: return
      } else {
        return
      }
    }
  }

  private fun preloadUpcomingItems() {
    val preloadEnabled = cachedPreloadEnabled
    if (!preloadEnabled) return

    val preloadLimit = cachedPreloadLimit
    val preloadLyrics = cachedPreloadLyrics

    val currentIndex = player.currentMediaItemIndex
    if (currentIndex == androidx.media3.common.C.INDEX_UNSET) return
    val playingMediaId = player.currentMediaItem?.mediaId

    // The songs that play next, in play order: with shuffle on they are not the ones after
    // the current song in the list, and preloading those fetched songs that never played.
    val upcomingMediaIds = mutableListOf<String>()
    val timeline = player.currentTimeline
    var index = currentIndex
    while (upcomingMediaIds.size < preloadLimit && !timeline.isEmpty) {
      index = timeline.getNextWindowIndex(index, REPEAT_MODE_OFF, player.shuffleModeEnabled)
      if (index == C.INDEX_UNSET || index == currentIndex) break
      val upcomingId = player.getMediaItemAt(index).mediaId
      // A repeat of the playing song shares its cache key, so it must not be preloaded.
      if (upcomingId != playingMediaId) upcomingMediaIds.add(upcomingId)
    }
    if (upcomingMediaIds.isEmpty()) {
      // A job still waiting for the old list must not run against a queue that has moved on.
      preloadJob?.cancel()
      return
    }

    preloadJob?.cancel()
    preloadJob =
      scope.launch(kotlinx.coroutines.Dispatchers.IO) {
        // Wait until active track has a healthy >= 15s buffer (or is cached) instead of a blind 8s timer.
        var waitedMs = 0L
        while (waitedMs < 20_000L) {
          val activeHealthy =
            kotlinx.coroutines.withContext(Dispatchers.Main) {
              if (!playerInitialized.value) return@withContext false
              val curId = player.currentMediaItem?.mediaId ?: return@withContext false
              if (curId.isLocalMediaId() || downloadUtil.isFullyCachedInMediaStore(curId)) return@withContext true
              (player.bufferedPosition - player.currentPosition) >= 15_000L
            }
          if (activeHealthy) break
          kotlinx.coroutines.delay(1_500L)
          waitedMs += 1_500L
        }
        if (bandwidthMeter.bitrateEstimate in 1L until 250_000L) {
          Timber.tag(TAG).d("Skipping N+1 prefetch on weak throughput (${bandwidthMeter.bitrateEstimate / 1000} kbps)")
          return@launch
        }
        for (mediaId in upcomingMediaIds) {
          if (isRateLimitedRecently()) {
            // The host is pacing us: asking for more files now would only extend the window,
            // and YouTube bytes fetched here would be dropped anyway if the song plays as FLAC.
            Timber.tag(TAG).d("Skipping prefetch of $mediaId: the stream host is pacing requests")
            continue
          }
          val resolutionGeneration = preferredAddonGeneration.get()
          val urlGeneration = songUrlGeneration(mediaId)
          val isFullyDownloaded = downloadUtil.isFullyCachedInMediaStore(mediaId)
          val effectivePreloadQuality = getEffectiveAudioQuality()
          val cachedPreload = songUrlCache["${mediaId}_${effectivePreloadQuality.name}"]

          if (
            !mediaId.isLocalMediaId() &&
              (cachedPreload == null || !cachedPreload.isFromExtension) &&
              !isFullyDownloaded
          ) {
            Timber.tag(TAG).d("Preloading stream for $mediaId")
            kotlin.runCatching {
              val preferExtensionAudio = runCatching {
                dataStore.get(PreferExtensionAudioKey, true)
              }
                .getOrDefault(true)
              val isDataSaver = runCatching {
                dataStore.get(echo.music.iad1tya.constants.DataSaverEnabledKey, false)
              }
                .getOrDefault(false)
              val canUseAddon =
                !isDataSaver &&
                  (preferExtensionAudio || effectivePreloadQuality.permitsAddons()) &&
                  addonAllowedFor(mediaId) &&
                  losslessFitsNetwork(effectivePreloadQuality)
              val saavnPreload = dataStore.get(JioSaavnSourceEnabledKey, true)
              val hasEnabledAddons = extensionManager.hasEnabledAddons() || saavnPreload

              // Resolve metadata once so both JioSaavn-first and YouTube <200 kbps fallback share it.
              val queueItem = runCatching {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                  player.findNextMediaItemById(mediaId)
                    ?: player.mediaItems.find { it.mediaId == mediaId }
                }
              }
                .getOrNull()
              val queueMeta = queueItem?.metadata
              val queueMediaMetadata = queueItem?.mediaMetadata
              val dbSongForAddon = database.song(mediaId).firstOrNull()
              val addonTitle =
                dbSongForAddon?.song?.title
                  ?: queueMeta?.title?.takeIf { it.isNotBlank() }
                  ?: queueMediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
              val addonArtist =
                dbSongForAddon
                  ?.artists
                  ?.joinToString(", ") { artist -> artist.name }
                  ?.replace(" - Topic", "")
                  ?: queueMeta
                    ?.artists
                    ?.joinToString(", ") { it.name }
                    ?.takeIf { it.isNotBlank() }
                  ?: queueMediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() }
              val addonDuration =
                dbSongForAddon?.song?.duration?.let { if (it > 0) it * 1000L else null }
                  ?: queueMeta?.duration?.takeIf { it > 0 }?.times(1000L)
              val isPodcastPreload =
                PodcastProgress.get(mediaId) != null ||
                  (queueMeta != null && PodcastProgress.isPodcastPlayback(queueMeta, addonDuration ?: 0L))

              // Prefer JioSaavn AAC 320 by default (never skip blindly based on a 24h YT Premium flag).
              var saavnAttemptedPreload = false
              var fallbackNon320Preload: com.music.echo.extensions.AddonStreamResponse? = null
              var extStream: com.music.echo.extensions.AddonStreamResponse? = null
              if (canUseAddon && hasEnabledAddons && !extensionManager.isPacing() && !isPodcastPreload) {
                val addonCandidate =
                  if (extensionManager.hasEnabledAddons()) {
                    extensionManager.resolveStream(
                      addonTitle,
                      addonArtist,
                      addonDuration,
                      mediaId,
                      dataStore.get(PreferredAudioAddonIdKey, "").takeIf { it.isNotBlank() },
                    )
                  } else null
                if (addonCandidate != null) {
                  extStream = addonCandidate
                } else if (saavnPreload && !echo.music.iad1tya.data.sources.TrackSourceOverrideStore.isForceYouTube(mediaId)) {
                  saavnAttemptedPreload = true
                  val saavnCandidate =
                    ExtraAudioSources.resolveAsAddonStream(
                      title = addonTitle,
                      artist = addonArtist,
                      durationMs = addonDuration,
                      enableJioSaavn = true,
                      pinnedSaavnId =
                        echo.music.iad1tya.data.sources.TrackSourceOverrideStore.getPinnedSaavnId(
                          mediaId,
                        ),
                    )
                  if (isSaavn320(saavnCandidate)) {
                    extStream = saavnCandidate
                  } else {
                    fallbackNon320Preload = saavnCandidate
                  }
                }
                // A pacing host pauses this prefetch too: the next song's head would only keep it
                // pacing, and the song plays from YouTube meanwhile.
                if (extStream == null && fallbackNon320Preload == null && extensionManager.isPacing()) {
                  noteAddonPacing()
                  return@runCatching
                }
              }

              if (extStream != null) {
                val playback = addonStreamToPlaybackData(extStream)
                val srcTag =
                  StreamReliabilityPolicy.computeSourceTag(
                    fromAddon = true,
                    mimeType = playback.format.mimeType,
                    bitrate = playback.format.bitrate,
                    quality = effectivePreloadQuality,
                    explicitProviderTag = extStream.sourceTag,
                  )
                val stream = ResolvedStream.from(playback, isFromExtension = true, sourceTag = srcTag)
                if (
                  !cacheStreamIfCurrentPreferredAddonGeneration(
                    resolutionGeneration,
                    "${mediaId}_${effectivePreloadQuality.name}",
                    stream,
                    mediaId,
                    urlGeneration,
                  )
                )
                  return@runCatching
                claimPlayerCache(
                  mediaId = mediaId,
                  fromAddon = true,
                  savedCodec = database.format(mediaId).firstOrNull()?.codecs,
                  sourceTag = srcTag,
                  mimeType = playback.format.mimeType,
                )
                Timber.tag(TAG).d("Preloaded addon stream for $mediaId")

                if (!isPreferredAddonGenerationCurrent(resolutionGeneration)) return@runCatching
                prefetchStreamBytes(stream, mediaId, ADDON_PREFETCH_MAX_BYTES)
                return@runCatching
              }

              if (!hasYouTubeFallback(mediaId)) {
                return@runCatching
              }

              // Fallback to YouTube Music prefetch (single-flight shared with active playback)
              val sfKey = "$mediaId:${effectivePreloadQuality.name}:${echo.music.iad1tya.data.sources.TrackSourceOverrideStore.get(mediaId)?.mode?.name ?: "AUTO"}"
              val flight =
                inFlightResolutions[sfKey]
                  ?: scope.async(Dispatchers.IO) {
                    try {
                      echo.music.iad1tya.utils.YTPlayerUtils.playerResponseForPlayback(
                        videoId = mediaId,
                        audioQuality = youtubeQualityFor(effectivePreloadQuality),
                        connectivityManager = connectivityManager,
                      )
                    } finally {
                      inFlightResolutions.remove(sfKey)
                    }
                  }.also { inFlightResolutions.putIfAbsent(sfKey, it) }
              val playbackData = flight.await()

              val ytPreload = playbackData.getOrNull()
              val upgradedSaavnPreload =
                if (
                  ytPreload != null &&
                    !YTPlayerUtils.isHighTierAudioFormat(ytPreload.format.itag, ytPreload.format.bitrate) &&
                    ytPreload.format.bitrate < YT_LOW_BITRATE_FALLBACK_BPS &&
                    !saavnAttemptedPreload &&
                    !isDataSaver &&
                    saavnPreload &&
                    !isPodcastPreload &&
                    !echo.music.iad1tya.data.sources.TrackSourceOverrideStore.isForceYouTube(mediaId)
                ) {
                  ExtraAudioSources.resolveAsAddonStream(
                    title = addonTitle,
                    artist = addonArtist,
                    durationMs = addonDuration,
                    enableJioSaavn = true,
                    pinnedSaavnId =
                      echo.music.iad1tya.data.sources.TrackSourceOverrideStore.getPinnedSaavnId(
                        mediaId,
                      ),
                  )?.takeIf { isSaavn320(it) }
                } else null

              val chosenPreloadAddon = upgradedSaavnPreload ?: if (ytPreload == null) fallbackNon320Preload else null
              if (chosenPreloadAddon != null) {
                val playback = addonStreamToPlaybackData(chosenPreloadAddon)
                val srcTag =
                  StreamReliabilityPolicy.computeSourceTag(
                    fromAddon = true,
                    mimeType = playback.format.mimeType,
                    bitrate = playback.format.bitrate,
                    quality = effectivePreloadQuality,
                    explicitProviderTag = chosenPreloadAddon.sourceTag,
                  )
                val stream = ResolvedStream.from(playback, isFromExtension = true, sourceTag = srcTag)
                if (
                  !cacheStreamIfCurrentPreferredAddonGeneration(
                    resolutionGeneration,
                    "${mediaId}_${effectivePreloadQuality.name}",
                    stream,
                    mediaId,
                    urlGeneration,
                  )
                )
                  return@runCatching
                claimPlayerCache(
                  mediaId = mediaId,
                  fromAddon = true,
                  savedCodec = database.format(mediaId).firstOrNull()?.codecs,
                  sourceTag = srcTag,
                  mimeType = playback.format.mimeType,
                )
                Timber.tag(TAG).d("Preloaded JioSaavn fallback stream for $mediaId")

                if (!isPreferredAddonGenerationCurrent(resolutionGeneration)) return@runCatching
                prefetchStreamBytes(stream, mediaId, ADDON_PREFETCH_MAX_BYTES)
                return@runCatching
              }

              ytPreload?.let { playback ->
                val srcTag =
                  StreamReliabilityPolicy.computeSourceTag(
                    fromAddon = false,
                    mimeType = playback.format.mimeType,
                    bitrate = playback.format.bitrate,
                    quality = effectivePreloadQuality,
                  )
                val stream = ResolvedStream.from(playback, isFromExtension = false, sourceTag = srcTag)
                if (
                  !cacheStreamIfCurrentPreferredAddonGeneration(
                    resolutionGeneration,
                    "${mediaId}_${effectivePreloadQuality.name}",
                    stream,
                    mediaId,
                    urlGeneration,
                  )
                )
                  return@runCatching
                claimPlayerCache(
                  mediaId = mediaId,
                  fromAddon = false,
                  savedCodec = database.format(mediaId).firstOrNull()?.codecs,
                  quality = effectivePreloadQuality,
                  itag = playback.format.itag,
                  contentLength = playback.format.contentLength,
                  sourceTag = srcTag,
                  mimeType = playback.format.mimeType,
                )
                Timber.tag(TAG).d("Preloaded stream for $mediaId")

                if (!isPreferredAddonGenerationCurrent(resolutionGeneration)) return@runCatching
                // Single-flight bounded N+1 prefetch: NEVER run unbounded CacheWriter (which used
                // to download entire 2-hour YouTube podcast episodes into playerCache!).
                if (!com.music.echo.playback.ProgressiveTrackBufferer.tryAcquireFlight(mediaId)) {
                  return@runCatching
                }
                try {
                  val headBytes = if (isPodcastPreload) 256L * 1024L else 512L * 1024L
                  val ok = prefetchStreamBytes(stream, mediaId, headBytes)
                  if (ok && !isPodcastPreload) {
                    prefetchStreamTail(stream, mediaId)
                  }
                } finally {
                  com.music.echo.playback.ProgressiveTrackBufferer.releaseFlight(mediaId)
                }
              }
            }
            // A cancelled prefetch is not a failure to report: the job must stop here.
            .onFailure { e ->
              if (e is kotlinx.coroutines.CancellationException) throw e
            }
          }

          if (preloadLyrics) {
            val dbLyrics = database.lyrics(mediaId).firstOrNull()
            if (dbLyrics == null) {
              Timber.tag(TAG).d("Preloading lyrics for $mediaId")
              val dbSong = database.song(mediaId).firstOrNull()
              if (dbSong != null) {
                kotlin.runCatching {
                  val metadata =
                    echo.music.iad1tya.models.MediaMetadata(
                      id = dbSong.song.id,
                      title = dbSong.song.title,
                      artists =
                        dbSong.artists.map { artist ->
                          echo.music.iad1tya.models.MediaMetadata.Artist(artist.id, artist.name)
                        },
                      duration = dbSong.song.duration,
                      thumbnailUrl = dbSong.thumbnailUrl,
                    )
                  val lyricsResult = lyricsHelper.getLyrics(metadata)
                  if (!lyricsResult.isTransientFailure) {
                    database.query {
                      upsert(
                        echo.music.iad1tya.db.entities.LyricsEntity(
                          id = mediaId,
                          lyrics = lyricsResult.lyrics ?: "",
                        ),
                      )
                    }
                  }
                  Timber.tag(TAG).d("Preloaded lyrics for $mediaId")
                }
              }
            }
          }
        }
      }
  }

  private fun checkAndSubmitListenBrainzFinished() {
    if (dataStore.get(PauseListenHistoryKey, false)) return
    listenBrainzCurrentMediaId?.let { mediaId ->
      val startTs = listenBrainzCurrentStartTs
      if (startTs > 0) {
        scope.launch {
          val mediaMetadata = player.mediaItems.find { it.mediaId == mediaId }?.metadata
          val dbSong = if (mediaMetadata == null) database.song(mediaId).firstOrNull() else null

          val title = mediaMetadata?.title ?: dbSong?.song?.title ?: return@launch
          val artistNames =
            mediaMetadata?.artists?.joinToString(" & ") { it.name }
              ?: dbSong?.artists?.joinToString(" & ") { it.name }
              ?: ""
          val releaseName = mediaMetadata?.album?.title ?: dbSong?.album?.title ?: ""
          val durationMs =
            mediaMetadata?.duration?.takeIf { it != -1 }?.times(1000L)
              ?: dbSong?.song?.duration?.takeIf { it != -1 }?.times(1000L)
              ?: 0L

          updateListenBrainz(
            title,
            artistNames,
            releaseName,
            durationMs,
            isFinished = true,
            startMs = startTs,
            endMs = System.currentTimeMillis(),
          )
        }
      }
    }
    listenBrainzCurrentStartTs = 0L
    listenBrainzCurrentMediaId = null
  }

  private fun checkAndSubmitListenBrainzPlayingNow(mediaId: String) {
    if (dataStore.get(PauseListenHistoryKey, false)) return
    scope.launch {
      val mediaMetadata = player.mediaItems.find { it.mediaId == mediaId }?.metadata
      val dbSong = if (mediaMetadata == null) database.song(mediaId).firstOrNull() else null

      val title = mediaMetadata?.title ?: dbSong?.song?.title ?: return@launch
      val artistNames =
        mediaMetadata?.artists?.joinToString(" & ") { it.name }
          ?: dbSong?.artists?.joinToString(" & ") { it.name }
          ?: ""
      val releaseName = mediaMetadata?.album?.title ?: dbSong?.album?.title ?: ""
      val durationMs =
        mediaMetadata?.duration?.takeIf { it != -1 }?.times(1000L)
          ?: dbSong?.song?.duration?.takeIf { it != -1 }?.times(1000L)
          ?: 0L

      updateListenBrainz(title, artistNames, releaseName, durationMs, isFinished = false)
    }
  }
}
