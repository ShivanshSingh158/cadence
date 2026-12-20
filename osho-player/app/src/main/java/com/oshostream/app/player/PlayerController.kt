package com.oshostream.app.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.oshostream.app.NetworkStatus
import com.oshostream.app.OshoStreamApp
import com.oshostream.app.data.local.BookmarkEntity
import com.oshostream.app.data.local.LecturePreviewCard
import com.oshostream.app.data.local.ListeningEventEntity
import com.oshostream.app.data.local.ListeningTransitionEntity
import com.oshostream.app.data.local.MediaProcessingUtils
import com.oshostream.app.data.local.OshoDao
import com.oshostream.app.data.local.OshoPreferences
import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.local.RecommendationScoringBrain
import com.oshostream.app.data.local.SeriesPlaybackPrefsEntity
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.EpisodeHeatmapPoint
import com.oshostream.app.data.remote.AudioTrackOption
import com.oshostream.app.data.remote.OshoWorldClient
import com.oshostream.app.data.remote.SponsorBlockClient
import com.oshostream.app.data.remote.SponsorSegment
import com.oshostream.app.data.remote.VideoTrackOption
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.data.remote.YouTubeStreamResolver
import com.oshostream.app.widget.OshoWidgetProvider
import java.io.File
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Immutable
data class AudioEngineTelemetry(
  val preset: ClarityPreset = ClarityPreset.OFF,
  val routeLabel: String = "Phone Speaker",
  val sampleRateHz: Int = 0,
  val channelCount: Int = 2,
  val isFloatPipeline: Boolean = true,
  val gainReductionDb: Float = 0f,
  val outputLevelDb: Float = -60f,
  val processedFrames: Long = 0L,
  val isOffloadMode: Boolean = false,
  val trimmedSilenceMs: Long = 0L,
)

@Immutable
data class PlaybackTickState(
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val previewProgress: Float = 0f,
  val previewPositionMs: Long = 0L,
  val sleepTimerRemainingMs: Long? = null,
)

enum class QueueRepeatMode {
  OFF,
  ALL,
  ONE,
}

@Immutable
data class PlayerUiState(
  val currentEpisode: DiscourseEpisode? = null,
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val playbackSpeed: Float = 1.0f,
  val sleepTimerRemainingMs: Long? = null,
  val sleepAtEndOfEpisode: Boolean = false,
  val sleepAtEndOfChapter: Boolean = false,
  val shakeExtendArmed: Boolean = false,
  val clarityPreset: ClarityPreset = ClarityPreset.OFF,
  val skipSilenceEnabled: Boolean = false,
  val centeredMonoEnabled: Boolean = false,
  val availableAudioTracks: List<AudioTrackOption> = emptyList(),
  val activeAudioTrackKey: String? = null,
  val playbackSourceLabel: String = "STREAM",
  val queue: List<DiscourseEpisode> = emptyList(),
  val playedHistory: List<DiscourseEpisode> = emptyList(),
  val isQueueShuffled: Boolean = false,
  val queueSourceSlug: String? = null,
  val queueHasMore: Boolean = false,
  val chapters: List<DiscourseEpisode> = emptyList(),
  val previewEpisodeSlug: String? = null,
  val isPreviewPlaying: Boolean = false,
  val previewProgress: Float = 0f,
  val previewPositionMs: Long = 0L,
  val loopPointAMs: Long? = null,
  val loopPointBMs: Long? = null,
  val eqPresetName: String = "Flat",
  val eqBandsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
  val loudnessMode: LoudnessMode = LoudnessMode.OFF,
  val activeRouteKey: String = "speaker",
  val activeOutputDeviceLabel: String = "Phone Speaker",
  val crossfadeSeconds: Int = 0,
  val sleepFadeOutSeconds: Int = 15,
  val errorMessage: String? = null,
  val isVideoMode: Boolean = false,
  val hasVideoStreams: Boolean = false,
  val availableVideoTracks: List<VideoTrackOption> = emptyList(),
  val selectedVideoMaxHeight: Int = 0, // 0 = Auto ABR
  val activeVideoResolutionHeight: Int = 0,
  val warmedChapterIndices: Set<Int> = emptySet(),
  val isChapterWarming: Boolean = false,
  val sponsorSegments: List<SponsorSegment> = emptyList(),
  val skippedSponsorBanner: SponsorSegment? = null,
  val trimSilenceMode: TrimSilenceMode = TrimSilenceMode.OFF,
  val autoEqDeviceName: String? = null,
  val waveformPeaks: List<Int> = emptyList(),
  val hasOfflineVideo: Boolean = false,
  val isCastAvailable: Boolean = false,
  val isCasting: Boolean = false,
  val castDeviceName: String? = null,
  val manualQueueSlugs: Set<String> = emptySet(),
  val recommendedQueue: List<DiscourseEpisode> = emptyList(),
  val isLoadingRecommendedQueue: Boolean = false,
  val queueRecommendationReason: String = "",
  val queueVibeFilter: String = "best",
  val repeatMode: QueueRepeatMode = QueueRepeatMode.OFF,
  val autoPlayRecommended: Boolean = true,
  val skipBackSec: Int = 10,
  val skipForwardSec: Int = 30,
  val heatMarkers: List<EpisodeHeatmapPoint> = emptyList(),
  val storyboardSpec: String = "",
)

object QueueShaper {
  const val MAX_UPCOMING_QUEUE_SIZE = 24
  const val MAX_TOTAL_QUEUE_SIZE = 25

  fun isOrderedCollectionContext(episode: DiscourseEpisode, sourceSlug: String?): Boolean {
    val effectiveSlug = sourceSlug?.takeIf { it.isNotBlank() } ?: episode.seriesSlug
    if (
      effectiveSlug.startsWith("playlist:") ||
        effectiveSlug.startsWith("mix:") ||
        effectiveSlug.startsWith("routine:") ||
        effectiveSlug == "downloads:all" ||
        effectiveSlug.startsWith("ytp:") ||
        effectiveSlug.startsWith("yts:")
    ) {
      return true
    }
    if (
      effectiveSlug.startsWith("ytch:") ||
        effectiveSlug.startsWith("ytv:") ||
        episode.sourceType == ContentSource.YOUTUBE_CHANNEL ||
        episode.sourceType == ContentSource.YOUTUBE_VIDEO
    ) {
      return false
    }
    return episode.sourceType == ContentSource.OSHO_WORLD ||
      episode.sourceType == ContentSource.YOUTUBE_PLAYLIST
  }

  fun shapePlayQueue(
    episode: DiscourseEpisode,
    suppliedQueue: List<DiscourseEpisode>,
    existingQueue: List<DiscourseEpisode>,
    manualQueueSlugs: Set<String>,
    sourceSlug: String?,
    explicitCollectionPlay: Boolean = false,
  ): List<DiscourseEpisode> {
    val pinnedManual =
      existingQueue
        .filter { it.slug in manualQueueSlugs && it.slug != episode.slug }
        .distinctBy { it.slug }
        .take(MAX_UPCOMING_QUEUE_SIZE)

    if (suppliedQueue.isEmpty()) {
      return (listOf(episode) + pinnedManual).distinctBy { it.slug }.take(MAX_TOTAL_QUEUE_SIZE)
    }

    val isNavigatingWithinCurrentQueue = suppliedQueue === existingQueue
    val isOrdered = explicitCollectionPlay || isOrderedCollectionContext(episode, sourceSlug)
    if (!isOrdered && !isNavigatingWithinCurrentQueue) {
      return (listOf(episode) + pinnedManual).distinctBy { it.slug }.take(MAX_TOTAL_QUEUE_SIZE)
    }

    val idx = suppliedQueue.indexOfFirst { it.slug == episode.slug }
    val forwardTail =
      if (idx >= 0) {
        suppliedQueue.drop(idx + 1)
      } else {
        suppliedQueue.filter { it.slug != episode.slug }
      }
    return (listOf(episode) + pinnedManual + forwardTail)
      .distinctBy { it.slug }
      .take(MAX_TOTAL_QUEUE_SIZE)
  }
}

class PlayerController(
  private val context: Context,
  private val dao: OshoDao,
  private val client: OshoWorldClient,
  private val youtubeClient: YouTubeSpokenClient,
  private val prefs: OshoPreferences,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private var controller: MediaController? = null
  private var previewPlayer: ExoPlayer? = null
  private var tickerJob: Job? = null
  private var previewTickerJob: Job? = null
  private var previewGeneration: Long = 0L
  private var sleepTimerJob: Job? = null
  private var shakeWindowJob: Job? = null
  private var prefetchJob: Job? = null
  private var scrubPrewarmJob: Job? = null
  private var lookaheadPacketJob: Job? = null
  private var chapterWarmJob: Job? = null
  private var playJob: Job? = null
  private var postPlayEnrichmentJob: Job? = null
  private var bufferingDelayJob: Job? = null
  private var playGeneration: Long = 0L
  private val startupGate = PlaybackPriorityGate()
  private var restoreJob: Job? = null

  private fun scheduleDelayedBuffering(delayMs: Long = 250L) {
    bufferingDelayJob?.cancel()
    bufferingDelayJob =
      scope.launch {
        delay(delayMs)
        val st = _uiState.value
        if (!st.isPlaying && st.errorMessage.isNullOrBlank()) {
          _uiState.update { it.copy(isBuffering = true) }
        }
      }
  }

  private fun clearBufferingImmediately() {
    bufferingDelayJob?.cancel()
    if (_uiState.value.isBuffering) {
      _uiState.update { it.copy(isBuffering = false) }
    }
  }

  @Volatile private var lastExplicitPlaySlug: String? = null
  @Volatile private var lastExplicitPlayAtMs: Long = 0L
  private var videoSwitchJob: Job? = null
  private var videoModeCmdJob: Job? = null
  private var recommendedQueueJob: Job? = null
  private var volumeRampJob: Job? = null
  private var errorNoticeJob: Job? = null
  @Volatile private var serviceRecoveringStream: Boolean = false
  private var isFadingToPause = false
  private var preShuffleQueue: List<DiscourseEpisode>? = null
  private var consecutiveQueueSkips = 0
  private var queueRefreshNonce = 0
  private var lastRecommendedSeedSlug: String? = null
  private val queueJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }
  private val selectedTrackByEpisode = ConcurrentHashMap<String, String>()
  private val activeTrackByEpisode = ConcurrentHashMap<String, AudioTrackOption>()
  private val videoTracksByEpisode = ConcurrentHashMap<String, List<VideoTrackOption>>()
  private val dualMpdLoadedSlugs = ConcurrentHashMap.newKeySet<String>()
  private var userWantsVideoMode: Boolean = prefs.preferVideoMode
  private val streamUrlByEpisode = ConcurrentHashMap<String, String>()
  private val cacheKeyByEpisode = ConcurrentHashMap<String, String>()
  private val ignoredSponsorUuidsByEpisode = ConcurrentHashMap<String, MutableSet<String>>()
  private var sponsorBannerClearJob: Job? = null
  private val castBridge = CastBridge(context)
  private var lastLookaheadSlotBySlug: Pair<String, Long>? = null
  private var lastLookaheadCheckAtMs = 0L
  private var lastUrlRefreshCheckAtMs = 0L
  private var lastSaveTimeMs = 0L
  private var lastWatchtimePingAtMs = 0L

  private data class ResolvedEpisodeMedia(
    val episode: DiscourseEpisode,
    val uri: Uri,
    val sourceLabel: String,
    val cacheKey: String,
    val mediaItem: MediaItem,
    val saved: PlaybackProgressEntity?,
    val audioTracks: List<AudioTrackOption> = emptyList(),
    val activeTrackKey: String? = null,
    val rawStreamUrl: String = "",
    val activeTrack: AudioTrackOption? = null,
    val videoTracks: List<VideoTrackOption> = emptyList(),
    val waveformPeaks: List<Int> = emptyList(),
    val offlineVideoPath: String? = null,
    val seriesPrefs: SeriesPlaybackPrefsEntity? = null,
    val fastRungCacheKey: String? = null,
    val resolverWinner: String = "local",
    val needsUnthrottledUpgrade: Boolean = false,
  )

  private var lastPausedAtMs = 0L
  private var sessionStartPositionMs = 0L
  private var episodeSessionStartWallMs = 0L
  private var sessionRewindCount = 0
  private var sessionForwardJumpCount = 0
  private var onAutoDownloadTrigger: ((DiscourseEpisode, List<DiscourseEpisode>) -> Unit)? = null
  private var onAutoCleanupTrigger: ((String) -> Unit)? = null
  private var onContinuousRadioTrigger: ((DiscourseEpisode) -> Unit)? = null
  private var onNeedMoreQueueTrigger: (suspend (String) -> Pair<List<DiscourseEpisode>, Boolean>)? =
    null
  private var onLoadRecommendedQueueTrigger:
    (suspend (DiscourseEpisode, Set<String>, String, Int, Boolean) -> Pair<
        List<DiscourseEpisode>,
        String,
      >)? =
    null
  private var onLoadRecommendedFastSeedTrigger:
    (suspend (DiscourseEpisode, Set<String>, String) -> Pair<List<DiscourseEpisode>, String>)? =
    null
  private var onDismissRecommendedTrigger: ((DiscourseEpisode) -> Unit)? = null
  private var onCloudMutationTrigger: ((String, String, Boolean) -> Unit)? = null
  private var onFlushCloudProgressTrigger: (() -> Unit)? = null
  private var isFetchingMoreQueue = false

  private var sensorManager: SensorManager? = null
  private var shakeListener: SensorEventListener? = null
  private var lastShakeTimeMs = 0L
  private var activeSeriesOutroSkipSec = 0
  private var outroTriggeredForSlug: String? = null

  private val _uiState =
    MutableStateFlow(
      PlayerUiState(
        clarityPreset =
          if (prefs.outputAwareClarityEnabled) {
            prefs.getPresetForRoute("speaker")
          } else {
            prefs.lastClarityPreset
          },
        centeredMonoEnabled = prefs.centeredMonoEnabled,
        eqPresetName = prefs.eqPresetName,
        eqBandsDb = prefs.eqBandsDb10,
        autoEqDeviceName = prefs.autoEqDeviceName,
        trimSilenceMode =
          runCatching { TrimSilenceMode.valueOf(prefs.trimSilenceMode.uppercase()) }
            .getOrDefault(TrimSilenceMode.OFF),
        skipSilenceEnabled = prefs.trimSilenceMode != "off",
        loudnessMode =
          runCatching { LoudnessMode.valueOf(prefs.loudnessMode.uppercase()) }
            .getOrDefault(LoudnessMode.OFF),
        crossfadeSeconds = prefs.crossfadeSeconds,
        sleepFadeOutSeconds = prefs.sleepFadeOutSeconds,
        autoPlayRecommended = prefs.continuousPlayEnabled,
        skipBackSec = prefs.skipBackSec,
        skipForwardSec = prefs.skipForwardSec,
      )
    )
  val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

  private val _playbackTicks = MutableStateFlow(PlaybackTickState())
  val playbackTicks: StateFlow<PlaybackTickState> = _playbackTicks.asStateFlow()

  private val _autoOpenPlayerEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 8)
  val autoOpenPlayerEvents: SharedFlow<Boolean> = _autoOpenPlayerEvents.asSharedFlow()

  private val _dspTelemetry =
    MutableStateFlow(AudioEngineTelemetry(preset = _uiState.value.clarityPreset))
  val dspTelemetry: StateFlow<AudioEngineTelemetry> = _dspTelemetry.asStateFlow()

  val currentPositionMs: Long
    get() = _playbackTicks.value.positionMs

  val currentDurationMs: Long
    get() = _playbackTicks.value.durationMs.takeIf { it > 0L } ?: _uiState.value.durationMs

  init {
    LiveCapsuleBridge.setSettingEnabled(prefs.liveCapsuleEnabled)
    LiveCapsuleBridge.registerDelegate(
      object : LiveCapsuleBridge.ActionDelegate {
        override fun togglePlayPause() = this@PlayerController.togglePlayPause()

        override fun seekTo(positionMs: Long) = this@PlayerController.seekTo(positionMs)

        override fun skipBackward() = this@PlayerController.skipBackward()

        override fun skipForward() = this@PlayerController.skipForward()

        override fun cycleSpeed() {
          val steps = listOf(0.85f, 1.0f, 1.25f, 1.5f, 2.0f)
          val cur = _uiState.value.playbackSpeed
          val idx = steps.indexOfFirst { kotlin.math.abs(it - cur) < 0.04f }
          val next = steps[((if (idx < 0) 1 else idx) + 1) % steps.size]
          setPlaybackSpeed(next)
        }

        override fun toggleVideoMode(context: Context) {
          val enable = !_uiState.value.isVideoMode
          setVideoModeEnabled(enable)
          if (enable) LiveCapsuleBridge.openNowPlaying(context)
        }

        override fun saveQuickBookmark() {
          val ep = _uiState.value.currentEpisode ?: return
          addBookmark("Quick bookmark", currentPositionMs, ep)
          LiveCapsuleBridge.markSavedMoment(ep.slug)
        }

        override fun playQuickTile(episode: DiscourseEpisode) {
          playEpisode(episode, (_uiState.value.queue + episode).distinctBy { it.slug })
        }
      }
    )
    scope.launch {
      uiState.collect { st ->
        val ep = st.currentEpisode
        if (ep == null) {
          LiveCapsuleBridge.updateSnapshot(LiveCapsuleBridge.Snapshot())
        } else {
          val curIdx = st.queue.indexOfFirst { it.slug == ep.slug }
          val upcoming = if (curIdx >= 0) st.queue.drop(curIdx + 1) else st.queue
          val candidatePool =
            (upcoming + st.recommendedQueue + st.playedHistory)
              .filter { it.slug != ep.slug }
              .distinctBy { it.slug }
              .take(4)
          val tiles =
            candidatePool.map { item ->
              val rawLabel = item.seriesTitle.ifBlank { item.title }
              LiveCapsuleBridge.QuickTile(
                episode = item,
                label = com.oshostream.app.ui.util.cleanEditorialTitle(rawLabel),
                imageUrl = item.imageUrl ?: item.channelAvatarUrl,
              )
            }
          val curSlug = ep.slug
          val prevSnap = LiveCapsuleBridge.snapshot.value
          LiveCapsuleBridge.updateSnapshot(
            LiveCapsuleBridge.Snapshot(
              episode = ep,
              title = ep.title,
              subtitle = ep.seriesTitle.ifBlank { "Cadence" },
              artworkUrl = ep.imageUrl ?: ep.channelAvatarUrl,
              positionMs = _playbackTicks.value.positionMs.takeIf { it > 0L } ?: st.positionMs,
              durationMs = _playbackTicks.value.durationMs.takeIf { it > 0L } ?: st.durationMs,
              isPlaying = st.isPlaying,
              isBuffering = st.isBuffering,
              isVideoMode = st.isVideoMode,
              hasVideoStreams = st.hasVideoStreams,
              playbackSpeed = st.playbackSpeed,
              outputLabel = st.activeOutputDeviceLabel,
              isSavedMoment = prevSnap.episode?.slug == curSlug && prevSnap.isSavedMoment,
              skipBackSec = st.skipBackSec,
              skipForwardSec = st.skipForwardSec,
              quickTiles = tiles,
            )
          )
        }
      }
    }
    connectController()
    restoreLastPlayedPreview()
    startProactiveUrlRefreshLoop()
    preconnectStreamHosts()
    scope.launch {
      castBridge.isCastAvailable.collect { avail ->
        _uiState.update { it.copy(isCastAvailable = avail) }
      }
    }
    scope.launch {
      castBridge.isCasting.collect { casting -> _uiState.update { it.copy(isCasting = casting) } }
    }
    scope.launch {
      castBridge.castDeviceName.collect { dev -> _uiState.update { it.copy(castDeviceName = dev) } }
    }
    scope.launch {
      OshoPlaybackService.firstVideoFrameMediaIdFlow.collect { mediaId ->
        if (!mediaId.isNullOrBlank()) {
          startupGate.onVideoFirstFrameRendered(mediaId)
        }
      }
    }
  }

  /** Called by UI or service when a video frame renders for [episodeSlug]. */
  fun notifyVideoFirstFrameRendered(episodeSlug: String) {
    if (episodeSlug.isNotBlank()) {
      startupGate.onVideoFirstFrameRendered(episodeSlug)
    }
  }

  /** Immediate gate bypass when the user explicitly opens Transcript / CC / Retry. */
  fun bypassTranscriptPriorityGate(episodeSlug: String) {
    if (_uiState.value.currentEpisode?.slug == episodeSlug) {
      startupGate.bypassFeature(PlaybackPriorityGate.FEATURE_TRANSCRIPT)
    }
  }

  /** Immediate gate bypass when the user explicitly expands About / Chapters / Creator details. */
  fun bypassAboutPriorityGate(episodeSlug: String) {
    if (_uiState.value.currentEpisode?.slug == episodeSlug) {
      startupGate.bypassFeature(PlaybackPriorityGate.FEATURE_ABOUT)
    }
  }

  /** Reactive playback phase stream for UI/ViewModel deferral without polling loops. */
  val playbackPhase: StateFlow<PlaybackPriorityGate.PlaybackPhase> = startupGate.phaseFlow

  /** True only when idle or buffered >=10s in STEADY_C so prewarms never starve active playback. */
  fun canRunSpeculativePrewarm(): Boolean = startupGate.canRunSpeculativePrewarm()

  /** Suspends passive Wave A metadata (About) reactively until audio starts or user bypasses. */
  suspend fun awaitWaveAOrBypass(episodeSlug: String, feature: String): Boolean {
    if (episodeSlug.isBlank()) return true
    val matched =
      startupGate.stateFlow.first { snap ->
        val curSlug = _uiState.value.currentEpisode?.slug
        when {
          curSlug != null && curSlug != episodeSlug -> true
          snap.episodeSlug != episodeSlug -> true
          snap.isFeatureBypassed(feature) || startupGate.canRunWaveA(snap.generation) -> true
          else -> false
        }
      }
    val curSlug = _uiState.value.currentEpisode?.slug
    if (curSlug != null && curSlug != episodeSlug) return false
    if (matched.episodeSlug != episodeSlug) return curSlug == null
    return true
  }

  /** Suspends passive Wave B metadata (Transcript) reactively until STEADY_B or user bypasses. */
  suspend fun awaitWaveBOrBypass(episodeSlug: String, feature: String): Boolean {
    if (episodeSlug.isBlank()) return true
    val matched =
      startupGate.stateFlow.first { snap ->
        val curSlug = _uiState.value.currentEpisode?.slug
        when {
          curSlug != null && curSlug != episodeSlug -> true
          snap.episodeSlug != episodeSlug -> true
          snap.isFeatureBypassed(feature) || startupGate.canRunWaveB(snap.generation) -> true
          else -> false
        }
      }
    val curSlug = _uiState.value.currentEpisode?.slug
    if (curSlug != null && curSlug != episodeSlug) return false
    if (matched.episodeSlug != episodeSlug) return curSlug == null
    return true
  }

  private fun preconnectStreamHosts() {
    scope.launch(Dispatchers.IO) {
      runCatching { ExoCacheProvider.getCache(context) }
      runCatching { youtubeClient.sessionManager.getOrFetchVisitorData() }
      listOf(
          "https://www.youtube.com/generate_204",
          "https://i.ytimg.com/vi/dQw4w9WgXcQ/default.jpg",
          "https://oshoworld.com",
        )
        .forEach { url ->
          runCatching {
            val req = okhttp3.Request.Builder().url(url).head().build()
            client.httpClient.newCall(req).execute().close()
          }
        }
    }
  }

  private fun startProactiveUrlRefreshLoop() {
    scope.launch(Dispatchers.IO) {
      while (isActive) {
        delay(120_000L)
        val state = _uiState.value
        val ep = state.currentEpisode ?: continue
        if (!isYouTubeEpisode(ep)) continue
        val curUrl = streamUrlByEpisode[ep.slug] ?: continue
        val expSec =
          runCatching { Uri.parse(curUrl).getQueryParameter("expire")?.toLongOrNull() }.getOrNull()
            ?: continue
        val nowSec = System.currentTimeMillis() / 1000L
        if (nowSec >= expSec - 600L) {
          val trackKey = selectedTrackByEpisode[ep.slug] ?: state.activeAudioTrackKey
          val refreshed =
            runCatching {
                youtubeClient.resolveAudioStreamUrl(
                  videoIdOrSlug = ep.audioUrl.ifBlank { ep.slug },
                  dataSaver = shouldUseDataSaver(),
                  forceRefresh = true,
                  preferredTrackKey = trackKey,
                )
              }
              .getOrNull()
          if (!refreshed.isNullOrBlank()) {
            val cKey = cacheKeyByEpisode[ep.slug]
            if (!cKey.isNullOrBlank()) {
              ExoCacheProvider.registerStreamCacheKey(refreshed, cKey)
            }
            streamUrlByEpisode[ep.slug] = refreshed
          }
        }
      }
    }
  }

  fun attachAutomationHooks(
    onWifiAutoDownload: (DiscourseEpisode, List<DiscourseEpisode>) -> Unit,
    onCleanupCompleted: (String) -> Unit,
    onContinuousRadio: (DiscourseEpisode) -> Unit = {},
    onNeedMoreQueue: (suspend (String) -> Pair<List<DiscourseEpisode>, Boolean>)? = null,
    onLoadRecommendedQueue:
      (suspend (DiscourseEpisode, Set<String>, String, Int, Boolean) -> Pair<
          List<DiscourseEpisode>,
          String,
        >)? =
      null,
    onDismissRecommended: ((DiscourseEpisode) -> Unit)? = null,
    onLoadRecommendedFastSeed:
      (suspend (DiscourseEpisode, Set<String>, String) -> Pair<List<DiscourseEpisode>, String>)? =
      null,
  ) {
    onAutoDownloadTrigger = onWifiAutoDownload
    onAutoCleanupTrigger = onCleanupCompleted
    onContinuousRadioTrigger = onContinuousRadio
    onNeedMoreQueueTrigger = onNeedMoreQueue
    onLoadRecommendedQueueTrigger = onLoadRecommendedQueue
    onLoadRecommendedFastSeedTrigger = onLoadRecommendedFastSeed
    onDismissRecommendedTrigger = onDismissRecommended
    if (
      _uiState.value.currentEpisode != null &&
        _uiState.value.recommendedQueue.isEmpty() &&
        startupGate.canRunWaveB(playGeneration)
    ) {
      refreshRecommendedQueue()
    }
  }

  fun updateChaptersForEpisode(slug: String, chapters: List<DiscourseEpisode>) {
    if (chapters.size < 2) return
    var matchedCurrent = false
    _uiState.update { state ->
      if (state.currentEpisode?.slug == slug) {
        matchedCurrent = true
        state.copy(chapters = chapters, warmedChapterIndices = emptySet(), isChapterWarming = false)
      } else {
        state
      }
    }
    if (matchedCurrent) {
      refreshAndMaybeAutoWarmChapters(allowNetworkWarm = startupGate.canRunWaveC(playGeneration))
    }
  }

  private fun connectController() {
    scope.launch {
      try {
        val token = SessionToken(context, ComponentName(context, OshoPlaybackService::class.java))
        val mc =
          MediaController.Builder(context, token)
            .setListener(
              object : MediaController.Listener {
                override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
                  applyServiceTelemetry(extras)
                }
              }
            )
            .buildAsync()
            .await()
        controller = mc
        applyServiceTelemetry(mc.sessionExtras)
        attachPlayerListener(mc)
        reconcileUiWithLiveController(mc)
        startPositionTicker()
        refreshDspTelemetry()
      } catch (_: Exception) {}
    }
  }

  private suspend fun reconcileUiWithLiveController(mc: MediaController) {
    val activeMediaId = mc.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() }
    val mcPlaying = mc.isPlaying || (mc.playWhenReady && mc.playbackState == Player.STATE_BUFFERING)
    val mcBuffering = mc.playbackState == Player.STATE_BUFFERING
    if (activeMediaId == null) {
      if (_uiState.value.isPlaying != mcPlaying || _uiState.value.isBuffering != mcBuffering) {
        _uiState.update { it.copy(isPlaying = mcPlaying, isBuffering = mcBuffering) }
      }
      return
    }
    val curEp = _uiState.value.currentEpisode
    val pos = mc.currentPosition.coerceAtLeast(0L)
    val dur = mc.duration.takeIf { it > 0L } ?: 0L
    if (curEp?.slug == activeMediaId) {
      _uiState.update {
        it.copy(
          isPlaying = mcPlaying,
          isBuffering = mcBuffering,
          positionMs = pos,
          durationMs = if (dur > 0L) dur else it.durationMs,
        )
      }
      _playbackTicks.update {
        it.copy(positionMs = pos, durationMs = if (dur > 0L) dur else it.durationMs)
      }
      return
    }
    if (
      playJob?.isActive == true &&
        lastExplicitPlaySlug != null &&
        lastExplicitPlaySlug != activeMediaId
    ) {
      return
    }
    val matchedFromMemory =
      _uiState.value.queue.firstOrNull { it.slug == activeMediaId }
        ?: _uiState.value.recommendedQueue.firstOrNull { it.slug == activeMediaId }
        ?: _uiState.value.playedHistory.firstOrNull { it.slug == activeMediaId }
    val resolvedEp =
      matchedFromMemory
        ?: withContext(Dispatchers.IO) {
          dao.getProgress(activeMediaId)?.let { recent ->
            val isYt =
              YouTubeSpokenClient.isYouTubeSlug(recent.episodeSlug) ||
                YouTubeSpokenClient.isYouTubeSlug(recent.seriesSlug) ||
                recent.audioUrl.startsWith("ytv:")
            DiscourseEpisode(
              slug = recent.episodeSlug,
              seriesSlug = recent.seriesSlug,
              seriesTitle = recent.seriesTitle,
              title = recent.episodeTitle,
              index = 1,
              durationText = "",
              durationMs = dur.takeIf { it > 0L } ?: recent.durationMs,
              audioUrl = recent.audioUrl,
              imageUrl = recent.imageUrl,
              sourceType =
                when {
                  recent.seriesSlug.startsWith("ytch:") -> ContentSource.YOUTUBE_CHANNEL
                  isYt -> ContentSource.YOUTUBE_VIDEO
                  else -> ContentSource.OSHO_WORLD
                },
            )
          }
        }
        ?: mc.currentMediaItem?.let { item ->
          val meta = item.mediaMetadata
          val title = meta.title?.toString().orEmpty().ifBlank { activeMediaId }
          val artist = meta.artist?.toString().orEmpty()
          val artUri = meta.artworkUri?.toString()
          val isYt = YouTubeSpokenClient.isYouTubeSlug(activeMediaId)
          DiscourseEpisode(
            slug = activeMediaId,
            seriesSlug = activeMediaId,
            seriesTitle = artist,
            title = title,
            index = 1,
            durationText = "",
            durationMs = dur,
            audioUrl = activeMediaId,
            imageUrl = artUri,
            sourceType = if (isYt) ContentSource.YOUTUBE_VIDEO else ContentSource.OSHO_WORLD,
          )
        }
        ?: return

    val effectiveDur = dur.takeIf { it > 0L } ?: resolvedEp.durationMs
    _uiState.update { st ->
      st.copy(
        currentEpisode = resolvedEp,
        positionMs = pos,
        durationMs = effectiveDur,
        isPlaying = mcPlaying,
        isBuffering = mcBuffering,
        errorMessage = null,
      )
    }
    _playbackTicks.update { it.copy(positionMs = pos, durationMs = effectiveDur) }
  }

  private fun applyServiceTelemetry(extras: Bundle) {
    if (extras.isEmpty) return
    val presetName = extras.getString(OshoPlaybackService.EXTRA_ACTIVE_PRESET)
    val syncedPreset =
      presetName?.let { runCatching { ClarityPreset.valueOf(it) }.getOrNull() }
        ?: _uiState.value.clarityPreset
    val routeKey =
      extras.getString(OshoPlaybackService.EXTRA_ROUTE_KEY) ?: _uiState.value.activeRouteKey
    val routeLabel =
      extras.getString(OshoPlaybackService.EXTRA_BT_DEVICE_NAME)
        ?: extras.getString(OshoPlaybackService.EXTRA_ROUTE_LABEL)
        ?: _uiState.value.activeOutputDeviceLabel
    val loudness =
      extras.getString(OshoPlaybackService.EXTRA_LOUDNESS_MODE)?.let {
        runCatching { LoudnessMode.valueOf(it) }.getOrNull()
      } ?: _uiState.value.loudnessMode

    val videoActive =
      extras.getBoolean(OshoPlaybackService.EXTRA_VIDEO_ACTIVE, _uiState.value.isVideoMode)
    val videoFallback = extras.getBoolean(OshoPlaybackService.EXTRA_VIDEO_FALLBACK, false)
    val recoveredMediaId = extras.getString(OshoPlaybackService.EXTRA_RECOVERED_MEDIA_ID).orEmpty()
    val recoveredAudioUrl = extras.getString(OshoPlaybackService.EXTRA_RECOVERED_AUDIO_URL).orEmpty()
    if (recoveredMediaId.isNotBlank() && recoveredAudioUrl.isNotBlank()) {
      val prevUrl = streamUrlByEpisode[recoveredMediaId]
      if (prevUrl != recoveredAudioUrl) {
        streamUrlByEpisode[recoveredMediaId] = recoveredAudioUrl
        activeTrackByEpisode[recoveredMediaId]?.let { prevTrack ->
          activeTrackByEpisode[recoveredMediaId] = prevTrack.copy(streamUrl = recoveredAudioUrl)
        }
      }
      if (videoActive) {
        val refreshedVids = youtubeClient.getCachedVideoTracks(recoveredMediaId)
        if (refreshedVids.isNotEmpty()) {
          videoTracksByEpisode[recoveredMediaId] = refreshedVids
        }
      } else {
        dualMpdLoadedSlugs.remove(recoveredMediaId)
        videoTracksByEpisode.remove(recoveredMediaId)
      }
    } else if (videoFallback && !videoActive) {
      _uiState.value.currentEpisode?.slug?.let { curSlug ->
        dualMpdLoadedSlugs.remove(curSlug)
        videoTracksByEpisode.remove(curSlug)
      }
    }
    serviceRecoveringStream = extras.getBoolean(OshoPlaybackService.EXTRA_RECOVERING, false)
    val videoHeight =
      extras.getInt(
        OshoPlaybackService.EXTRA_VIDEO_HEIGHT,
        _uiState.value.activeVideoResolutionHeight,
      )
    val trimmedMs =
      extras.getLong(
        OshoPlaybackService.EXTRA_DSP_TRIM_SAVED_MS,
        _dspTelemetry.value.trimmedSilenceMs,
      )
    val trimMode =
      extras.getString(OshoPlaybackService.EXTRA_TRIM_MODE)?.let {
        runCatching { TrimSilenceMode.valueOf(it) }.getOrNull()
      } ?: _uiState.value.trimSilenceMode

    _uiState.update {
      it.copy(
        clarityPreset = syncedPreset,
        activeRouteKey = routeKey,
        activeOutputDeviceLabel = routeLabel,
        loudnessMode = loudness,
        isVideoMode = if (videoFallback && !videoActive) false else it.isVideoMode,
        activeVideoResolutionHeight = if (videoActive) videoHeight else 0,
        trimSilenceMode = trimMode,
        skipSilenceEnabled = trimMode != TrimSilenceMode.OFF,
      )
    }
    _dspTelemetry.value =
      AudioEngineTelemetry(
        preset = syncedPreset,
        routeLabel = routeLabel,
        sampleRateHz = extras.getInt(OshoPlaybackService.EXTRA_DSP_SAMPLE_RATE, 0),
        channelCount = extras.getInt(OshoPlaybackService.EXTRA_DSP_CHANNELS, 2),
        isFloatPipeline = extras.getBoolean(OshoPlaybackService.EXTRA_DSP_FLOAT, true),
        gainReductionDb = extras.getFloat(OshoPlaybackService.EXTRA_DSP_GR_DB, 0f),
        outputLevelDb = extras.getFloat(OshoPlaybackService.EXTRA_DSP_LEVEL_DB, -60f),
        processedFrames = extras.getLong(OshoPlaybackService.EXTRA_DSP_FRAMES, 0L),
        isOffloadMode = extras.getBoolean(OshoPlaybackService.EXTRA_OFFLOAD_MODE, false),
        trimmedSilenceMs = trimmedMs,
      )
  }

  fun refreshDspTelemetry() {
    val mc = controller ?: return
    scope.launch {
      runCatching {
        val result =
          mc
            .sendCustomCommand(
              SessionCommand(OshoPlaybackService.CMD_GET_DSP_TELEMETRY, Bundle.EMPTY),
              Bundle.EMPTY,
            )
            .await()
        applyServiceTelemetry(result.extras)
      }
    }
  }

  @OptIn(UnstableApi::class)
  private fun attachPlayerListener(mc: MediaController) {
    mc.addListener(
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          startupGate.onIsPlayingChanged(playGeneration, isPlaying, mc.playWhenReady)
          if (isPlaying) {
            errorNoticeJob?.cancel()
            val activeMediaId = mc.currentMediaItem?.mediaId
            val curEpSlug = _uiState.value.currentEpisode?.slug
            if (
              !activeMediaId.isNullOrBlank() &&
                curEpSlug != activeMediaId &&
                (playJob?.isActive != true || lastExplicitPlaySlug == activeMediaId)
            ) {
              scope.launch { reconcileUiWithLiveController(mc) }
            }
            _uiState.update { it.copy(isPlaying = true, errorMessage = null) }
            stopPreview()
            isFadingToPause = false
            if (volumeRampJob?.isActive != true) {
              mc.volume = 1.0f
            }
            sessionStartPositionMs = mc.currentPosition.coerceAtLeast(0L)
          } else {
            val intentionallyBuffering =
              mc.playWhenReady && mc.playbackState == Player.STATE_BUFFERING
            if (!intentionallyBuffering) {
              _uiState.update { it.copy(isPlaying = false) }
              lastPausedAtMs = System.currentTimeMillis()
              recordListeningDelta(completed = false)
              saveCurrentProgress()
              onFlushCloudProgressTrigger?.invoke()
            }
          }
          OshoWidgetProvider.requestUpdate(context)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
          if (!playWhenReady) {
            clearBufferingImmediately()
            _uiState.update { it.copy(isPlaying = false) }
          } else if (mc.playbackState == Player.STATE_BUFFERING) {
            _uiState.update { it.copy(isPlaying = true) }
          }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_READY) {
            val bufAhead = (mc.bufferedPosition - mc.currentPosition).coerceAtLeast(0L)
            startupGate.onPlaybackStateReady(
              generation = playGeneration,
              isPlaying = mc.isPlaying,
              playWhenReady = mc.playWhenReady,
              bufferedAheadMs = bufAhead,
            )
            serviceRecoveringStream = false
            errorNoticeJob?.cancel()
            clearBufferingImmediately()
            _uiState.update { it.copy(isPlaying = mc.playWhenReady, errorMessage = null) }
          } else if (playbackState == Player.STATE_BUFFERING) {
            startupGate.onBufferingChanged(playGeneration, true)
            if (mc.playWhenReady) {
              _uiState.update { it.copy(isPlaying = true) }
              scheduleDelayedBuffering(450L)
            } else {
              clearBufferingImmediately()
              _uiState.update { it.copy(isPlaying = false) }
            }
          } else {
            clearBufferingImmediately()
            _uiState.update { it.copy(isPlaying = false) }
          }
          if (playbackState == Player.STATE_ENDED) {
            onEpisodeEnded()
          }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
          errorNoticeJob?.cancel()
          clearBufferingImmediately()
          errorNoticeJob =
            scope.launch {
              // Allow OshoPlaybackService multi-client recovery to finish without flashing a false
              // error banner
              delay(2_200L)
              var waitedMs = 2_200L
              while (serviceRecoveringStream && waitedMs < 9_000L) {
                delay(450L)
                waitedMs += 450L
              }
              val cur = controller ?: return@launch
              if (
                !cur.isPlaying &&
                  cur.playbackState != Player.STATE_READY &&
                  cur.playbackState != Player.STATE_BUFFERING
              ) {
                val causes = generateSequence<Throwable>(error) { it.cause }.take(8).toList()
                val causeChainText =
                  causes
                    .joinToString(" ") { "${it::class.java.simpleName} ${it.message.orEmpty()}" }
                    .lowercase()
                val epUrl = _uiState.value.currentEpisode?.audioUrl.orEmpty()
                val isOshoWorld = epUrl.contains("oshoworld.com", ignoreCase = true)
                val friendlyDetail =
                  when {
                    causeChainText.contains("sockettimeoutexception") ||
                      causeChainText.contains("timed out") ->
                      if (isOshoWorld) "OshoWorld server timed out"
                      else "Server connection timed out"
                    causeChainText.contains("unknownhostexception") ||
                      causeChainText.contains("connectexception") ->
                      if (isOshoWorld) "OshoWorld server is unreachable right now"
                      else "Check your internet connection"
                    Regex("""\b(403|404|500|502|503|504)\b""").containsMatchIn(causeChainText) ||
                      causeChainText.contains("response code: 50") -> "Stream unavailable right now"
                    else -> "Check internet and tap Retry"
                  }
                _uiState.update {
                  it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = "Couldn't play discourse — $friendlyDetail",
                  )
                }
              }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
          if (
            (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
              reason != Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) || mediaItem == null
          )
            return
          val state = _uiState.value
          val prevEp = state.currentEpisode
          if (prevEp != null && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
            markEpisodeCompleted(prevEp)
          }
          var nextEp = state.queue.firstOrNull { it.slug == mediaItem.mediaId }
          if (nextEp == null) {
            val recMatch =
              state.recommendedQueue.firstOrNull { it.slug == mediaItem.mediaId } ?: return
            nextEp = recMatch
            _uiState.update { st ->
              st.copy(
                queue =
                  (st.queue.filterNot { it.slug == recMatch.slug } + recMatch).distinctBy {
                    it.slug
                  },
                recommendedQueue = st.recommendedQueue.filterNot { it.slug == recMatch.slug },
                manualQueueSlugs = st.manualQueueSlugs - recMatch.slug,
              )
            }
            persistQueueSnapshot()
            refreshRecommendedQueue(force = _uiState.value.recommendedQueue.size < 4)
          }
          scope.launch {
            val tuple =
              withContext(Dispatchers.IO) {
                val dl = dao.getDownload(nextEp.slug)
                val masterExists =
                  File(context.getExternalFilesDir(null), "mastered/${nextEp.slug}.mp3").exists() ||
                    File(context.filesDir, "mastered/${nextEp.slug}.mp3").exists()
                val label =
                  when {
                    masterExists -> "MASTERED"
                    dl != null && File(dl.localPath).exists() -> "OFFLINE"
                    else -> "STREAMING"
                  }
                val hasOfflineVid = dl?.localVideoPath?.let { File(it).exists() } == true
                val prog = dao.getProgress(nextEp.slug)
                val chaps =
                  if (isYouTubeEpisode(nextEp)) youtubeClient.getCachedChapters(nextEp.slug)
                  else emptyList()
                val sp = dao.getSeriesPlaybackPrefs(nextEp.seriesSlug)
                listOf(label, prog, chaps, sp, hasOfflineVid)
              }
            val sourceLabel = tuple[0] as String
            val saved = tuple[1] as? PlaybackProgressEntity
            @Suppress("UNCHECKED_CAST") val chapters = tuple[2] as List<DiscourseEpisode>
            val seriesPrefs = tuple[3] as? SeriesPlaybackPrefsEntity
            val hasNextOfflineVid = tuple[4] as Boolean
            val isNextYt = isYouTubeEpisode(nextEp)
            val canNextHaveVideo = isNextYt && (hasNextOfflineVid || !prefs.offlineModeEnabled)
            val speed =
              saved?.playbackSpeed
                ?: (if (prefs.rememberPerSeriesSpeed) seriesPrefs?.customSpeed else null)
                ?: state.playbackSpeed
            mc.setPlaybackSpeed(speed)
            val introMs = ((seriesPrefs?.introSkipSec ?: 0) * 1000L).coerceAtLeast(0L)
            activeSeriesOutroSkipSec = seriesPrefs?.outroSkipSec ?: 0
            outroTriggeredForSlug = null
            val startPos =
              when {
                saved != null && !saved.isCompleted && saved.positionMs > 1000L -> saved.positionMs
                introMs > 0L -> introMs
                else -> 0L
              }
            if (startPos > 0L && mc.currentMediaItem?.mediaId == nextEp.slug) {
              mc.seekTo(startPos)
            }
            if (prefs.crossfadeSeconds > 0) {
              rampVolume(mc, 0.15f, 1.0f, (prefs.crossfadeSeconds * 450L).coerceIn(150L, 2500L))
            }
            sessionStartPositionMs = startPos
            val nextTracks =
              if (isYouTubeEpisode(nextEp)) {
                youtubeClient.getCachedAudioTracks(
                  nextEp.audioUrl.ifBlank { nextEp.slug },
                  dataSaver = shouldUseDataSaver(),
                )
              } else emptyList()
            val nextTrackKey =
              selectedTrackByEpisode[nextEp.slug] ?: nextTracks.firstOrNull()?.trackKey
            _uiState.update { st ->
              val updatedHist =
                if (prevEp != null) {
                  (listOf(prevEp) + st.playedHistory.filterNot { it.slug == prevEp.slug }).take(25)
                } else st.playedHistory
              st.copy(
                currentEpisode = nextEp,
                positionMs = startPos,
                durationMs = nextEp.durationMs,
                playbackSpeed = speed,
                playbackSourceLabel = sourceLabel,
                availableAudioTracks = nextTracks,
                activeAudioTrackKey = nextTrackKey,
                chapters = chapters,
                hasVideoStreams = canNextHaveVideo,
                hasOfflineVideo = hasNextOfflineVid,
                isVideoMode = if (!canNextHaveVideo) false else st.isVideoMode,
                activeVideoResolutionHeight =
                  if (!canNextHaveVideo) 0 else st.activeVideoResolutionHeight,
                playedHistory = updatedHist,
                loopPointAMs = null,
                loopPointBMs = null,
                isBuffering = false,
                errorMessage = null,
              )
            }
            if (prefs.preferVideoMode && canNextHaveVideo) {
              userWantsVideoMode = true
              if (dualMpdLoadedSlugs.contains(nextEp.slug)) {
                sendVideoModeCommand(
                  enabled = true,
                  maxHeight = effectiveVideoMaxHeight(_uiState.value.selectedVideoMaxHeight),
                  reopenOffload = false,
                )
              }
            } else if (!canNextHaveVideo) {
              userWantsVideoMode = false
              sendVideoModeCommand(enabled = false, maxHeight = effectiveVideoMaxHeight(0))
            }
            _playbackTicks.update { it.copy(positionMs = startPos, durationMs = nextEp.durationMs) }
            OshoWidgetProvider.requestUpdate(context)
            val gaplessGen = ++playGeneration
            postPlayEnrichmentJob?.cancel()
            val wantGaplessVideo = prefs.preferVideoMode && canNextHaveVideo
            startupGate.beginGeneration(
              generation = gaplessGen,
              episodeSlug = nextEp.slug,
              isLocalOrHeadCached = true,
              requireVideoFrame = wantGaplessVideo,
              startPositionMs = startPos,
            )
            startupGate.onPlaybackStateReady(
              generation = gaplessGen,
              isPlaying = mc.isPlaying,
              playWhenReady = mc.playWhenReady,
              bufferedAheadMs = (mc.bufferedPosition - startPos).coerceAtLeast(0L),
            )
            if (OshoPlaybackService.firstVideoFrameMediaIdFlow.value == nextEp.slug) {
              startupGate.onVideoFirstFrameRendered(nextEp.slug)
            }
            val latestQueue = _uiState.value.queue
            postPlayEnrichmentJob =
              scope.launch {
                startupGate.stateFlow.first { snap ->
                  gaplessGen != playGeneration || startupGate.canRunWaveC(gaplessGen) || !isActive
                }
                if (!isActive || gaplessGen != playGeneration) return@launch
                prefetchNextInQueue(nextEp, latestQueue)
                maybeExtendPaginatedQueue(nextEp, latestQueue)
                maybeTriggerWifiAutoDownload(nextEp, latestQueue)
              }
          }
        }
      }
    )
  }

  fun attachCloudMutationHook(
    onMutation: (entityType: String, entityKey: String, isDeleted: Boolean) -> Unit,
    onFlushPendingProgress: (() -> Unit)? = null,
  ) {
    onCloudMutationTrigger = onMutation
    onFlushCloudProgressTrigger = onFlushPendingProgress
  }

  fun refreshRestoredStateFromPrefs() {
    restoreLastPlayedPreview(forceIfNotPlaying = true)
  }

  private fun restoreLastPlayedPreview(forceIfNotPlaying: Boolean = false) {
    restoreJob?.cancel()
    restoreJob =
      scope.launch {
        if (playJob?.isActive == true || _uiState.value.isPlaying) return@launch
        val mcOnEntry = controller
        if (
          mcOnEntry != null &&
            (mcOnEntry.isPlaying || mcOnEntry.playbackState == Player.STATE_BUFFERING)
        ) {
          return@launch
        }
        val (recent, dlPreview) =
          withContext(Dispatchers.IO) {
            val r = dao.getMostRecentProgress() ?: return@withContext null to null
            val d = dao.getDownload(r.episodeSlug)
            r to d
          }
        if (recent == null) return@launch
        if (playJob?.isActive == true || _uiState.value.isPlaying) return@launch
        val mcAfterDb = controller
        if (
          mcAfterDb != null &&
            (mcAfterDb.isPlaying || mcAfterDb.playbackState == Player.STATE_BUFFERING)
        ) {
          return@launch
        }
        val existingEp = _uiState.value.currentEpisode
        val activeMcMediaId = mcAfterDb?.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() }
        val allowOverwrite =
          when {
            existingEp == null -> activeMcMediaId == null || activeMcMediaId == recent.episodeSlug
            forceIfNotPlaying && !_uiState.value.isPlaying -> {
              // Never clobber an active local/explicit episode with an older local row from
              // saveCurrentProgress()
              recent.episodeSlug != existingEp.slug &&
                recent.lastPlayedAt > lastExplicitPlayAtMs + 2_000L &&
                (activeMcMediaId == null || activeMcMediaId == recent.episodeSlug)
            }
            else -> false
          }
        if (allowOverwrite && playJob?.isActive != true) {
          lastPausedAtMs = recent.lastPlayedAt
          val isYt =
            YouTubeSpokenClient.isYouTubeSlug(recent.episodeSlug) ||
              YouTubeSpokenClient.isYouTubeSlug(recent.seriesSlug) ||
              recent.audioUrl.startsWith("ytv:")
          val hasOfflineVid = dlPreview?.localVideoPath?.let { File(it).exists() } == true
          val canPreviewHaveVideo = isYt && (hasOfflineVid || !prefs.offlineModeEnabled)
          val inferredSource =
            when {
              recent.seriesSlug.startsWith("ytch:") -> ContentSource.YOUTUBE_CHANNEL
              isYt -> ContentSource.YOUTUBE_VIDEO
              else -> ContentSource.OSHO_WORLD
            }
          val fallbackArt =
            if (isYt && recent.imageUrl.isNullOrBlank()) {
              val vid =
                recent.episodeSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
              "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
            } else recent.imageUrl
          val restoredEp =
            DiscourseEpisode(
              slug = recent.episodeSlug,
              seriesSlug = recent.seriesSlug,
              seriesTitle = recent.seriesTitle,
              title = recent.episodeTitle,
              index = 1,
              durationText = "",
              durationMs = recent.durationMs,
              audioUrl = recent.audioUrl,
              imageUrl = fallbackArt,
              sourceType = inferredSource,
            )
          val savedQueue =
            runCatching {
                val raw = prefs.savedQueueJson
                if (raw.isBlank()) emptyList()
                else queueJson.decodeFromString<List<DiscourseEpisode>>(raw)
              }
              .getOrDefault(emptyList())
          val restoredManual =
            prefs.savedManualQueueSlugsCsv
              .split(',')
              .map { it.trim() }
              .filter { it.isNotBlank() }
              .toSet()
          val lastSavedSourceSlug = prefs.lastActiveSourcePlaylistSlug
          val mergedQueue =
            QueueShaper.shapePlayQueue(
              episode = restoredEp,
              suppliedQueue = savedQueue,
              existingQueue = savedQueue,
              manualQueueSlugs = restoredManual,
              sourceSlug = lastSavedSourceSlug,
              explicitCollectionPlay = false,
            )
          val restoredRepeat =
            runCatching { QueueRepeatMode.valueOf(prefs.savedRepeatMode.uppercase()) }
              .getOrDefault(QueueRepeatMode.OFF)
          _uiState.update {
            it.copy(
              currentEpisode = restoredEp,
              queue = mergedQueue,
              manualQueueSlugs = restoredManual,
              repeatMode = restoredRepeat,
              positionMs = recent.positionMs,
              durationMs = recent.durationMs,
              playbackSpeed = recent.playbackSpeed,
              hasVideoStreams = canPreviewHaveVideo,
              hasOfflineVideo = hasOfflineVid,
            )
          }
          _playbackTicks.update {
            it.copy(positionMs = recent.positionMs, durationMs = recent.durationMs)
          }
          OshoWidgetProvider.requestUpdate(context)
        }
      }
  }

  private fun startPositionTicker() {
    tickerJob?.cancel()
    tickerJob =
      scope.launch {
        while (isActive) {
          val mc = controller
          val state = _uiState.value
          val curEp = state.currentEpisode
          if (mc != null && curEp != null && mc.currentMediaItem?.mediaId == curEp.slug) {
            val pos = mc.currentPosition.coerceAtLeast(0L)
            val bufAhead = (mc.bufferedPosition - pos).coerceAtLeast(0L)
            startupGate.onProgressSample(playGeneration, pos, bufAhead, mc.isPlaying)
            val mcDur = mc.duration.takeIf { it > 0L } ?: 0L
            val dur =
              when {
                mcDur > 0L -> mcDur
                else -> state.durationMs
              }
            _playbackTicks.update { it.copy(positionMs = pos, durationMs = dur) }
            LiveCapsuleBridge.updatePlaybackTicks(
              positionMs = pos,
              durationMs = dur,
              isPlaying = state.isPlaying,
              isBuffering = state.isBuffering,
            )
            if (dur > 0L && state.durationMs != dur) {
              _uiState.update { it.copy(durationMs = dur) }
            }

            // A-B Segment Loop check
            val loopA = state.loopPointAMs
            val loopB = state.loopPointBMs
            if (
              mc.isPlaying && loopA != null && loopB != null && loopB > loopA + 500L && pos >= loopB
            ) {
              mc.seekTo(loopA)
            }

            // Per-series Outro Auto-Skip check
            if (
              mc.isPlaying &&
                activeSeriesOutroSkipSec > 0 &&
                outroTriggeredForSlug != curEp.slug &&
                dur > (activeSeriesOutroSkipSec + 12) * 1000L &&
                pos >= dur - activeSeriesOutroSkipSec * 1000L
            ) {
              outroTriggeredForSlug = curEp.slug
              playNextInQueue()
            }

            // SponsorBlock auto-skip check (reads in-memory cache; never hits SharedPreferences in
            // 200ms loop)
            // Never auto-jump away from opening speech on intro segments near 0:00
            if (mc.isPlaying && prefs.sponsorBlockEnabled && state.sponsorSegments.isNotEmpty()) {
              val ignored = ignoredSponsorUuidsByEpisode[curEp.slug].orEmpty()
              val hitSeg = SponsorBlockClient.findActiveSegment(state.sponsorSegments, pos, ignored)
              val skipAllowed = hitSeg != null && !(hitSeg.category == "intro" && pos < 10_000L)
              if (skipAllowed && hitSeg != null) {
                ignoredSponsorUuidsByEpisode
                  .getOrPut(curEp.slug) { ConcurrentHashMap.newKeySet() }
                  .add(hitSeg.uuid)
                mc.seekTo(hitSeg.endMs)
                _playbackTicks.update { it.copy(positionMs = hitSeg.endMs) }
                _uiState.update { it.copy(skippedSponsorBanner = hitSeg) }
                sponsorBannerClearJob?.cancel()
                sponsorBannerClearJob =
                  scope.launch {
                    delay(8_000L)
                    _uiState.update { st ->
                      if (st.skippedSponsorBanner?.uuid == hitSeg.uuid)
                        st.copy(skippedSponsorBanner = null)
                      else st
                    }
                  }
              }
            }

            // Smooth optional crossfade pre-ramp near episode end
            val xfadeSec = prefs.crossfadeSeconds
            if (
              mc.isPlaying &&
                xfadeSec > 0 &&
                !state.sleepAtEndOfEpisode &&
                state.sleepTimerRemainingMs == null &&
                dur > 25_000L
            ) {
              val remMs = (dur - pos).coerceAtLeast(0L)
              val xfadeMs = xfadeSec * 1000L
              if (remMs in 200L..xfadeMs) {
                mc.volume = (remMs.toFloat() / xfadeMs.toFloat()).coerceIn(0.15f, 1.0f)
              }
            }

            val now = System.currentTimeMillis()
            if (mc.isPlaying && now - lastLookaheadCheckAtMs >= 1_000L) {
              lastLookaheadCheckAtMs = now
              scheduleLookaheadPacketWarm(curEp, pos, dur)
            }
            if (
              isYouTubeEpisode(curEp) &&
                _uiState.value.playbackSourceLabel == "STREAMING" &&
                now - lastUrlRefreshCheckAtMs >= 30_000L
            ) {
              lastUrlRefreshCheckAtMs = now
              proactivelyRefreshExpiringUrlIfNeeded(curEp)
            }
            if (mc.isPlaying && now - lastSaveTimeMs > 30_000L) {
              lastSaveTimeMs = now
              saveCurrentProgress()
            }
            if (
              mc.isPlaying &&
                isYouTubeEpisode(curEp) &&
                prefs.youtubeSyncWriteEnabled &&
                youtubeClient.sessionManager.isAccountLinked() &&
                now - lastWatchtimePingAtMs >= 30_000L
            ) {
              lastWatchtimePingAtMs = now
              val vid =
                curEp.slug
                  .removePrefix("ytv_t:")
                  .removePrefix("ytv_orig:")
                  .removePrefix("ytv:")
                  .removePrefix("ytc_ep:")
                  .substringBefore(":")
              scope.launch(Dispatchers.IO) {
                youtubeClient.innerTube.pingWatchTimeStats(
                  videoId = vid,
                  positionSec = pos / 1000L,
                  durationSec = (dur / 1000L).coerceAtLeast(1L),
                  isInitialPlayback = false,
                  isPlaying = mc.isPlaying,
                )
              }
            }
          }
          delay(if (mc?.isPlaying == true) 200L else 600L)
        }
      }
  }

  @OptIn(UnstableApi::class)
  private fun proactivelyRefreshExpiringUrlIfNeeded(episode: DiscourseEpisode) {
    val currentUrl = streamUrlByEpisode[episode.slug] ?: return
    val expSec = Uri.parse(currentUrl).getQueryParameter("expire")?.toLongOrNull() ?: return
    val nowSec = System.currentTimeMillis() / 1000L
    if (nowSec < expSec - 600L) return
    scope.launch(Dispatchers.IO) {
      runCatching {
        val tracks =
          youtubeClient.resolveAudioTracks(
            videoIdOrSlug = episode.audioUrl.ifBlank { episode.slug },
            dataSaver = shouldUseDataSaver(),
            forceRefresh = true,
          )
        val preferredKey = selectedTrackByEpisode[episode.slug]
        val chosen =
          tracks.firstOrNull { it.trackKey == preferredKey }
            ?: tracks.firstOrNull()
            ?: return@runCatching
        val cKey = cacheKeyByEpisode[episode.slug] ?: return@runCatching
        streamUrlByEpisode[episode.slug] = chosen.streamUrl
        activeTrackByEpisode[episode.slug] = chosen
        ExoCacheProvider.registerStreamCacheKey(chosen.streamUrl, cKey)
      }
    }
  }

  fun setTemporaryPlaybackSpeed(speed: Float) {
    controller?.setPlaybackSpeed(speed.coerceIn(0.5f, 2.5f))
  }

  fun restoreConfiguredPlaybackSpeed() {
    controller?.setPlaybackSpeed(_uiState.value.playbackSpeed.coerceIn(0.5f, 2.5f))
  }

  private fun shouldUseDataSaver(): Boolean {
    return when (prefs.streamQualityMode) {
      "saver" -> true
      "high" -> false
      else -> {
        val app = context.applicationContext as? OshoStreamApp ?: return false
        app.networkStatus.value == NetworkStatus.METERED
      }
    }
  }

  private fun isYouTubeEpisode(episode: DiscourseEpisode): Boolean {
    if (episode.slug.startsWith("rss_ep:")) return false
    return YouTubeSpokenClient.isYouTubeSlug(episode.slug) ||
      episode.audioUrl.startsWith("ytv:") ||
      episode.sourceType != ContentSource.OSHO_WORLD
  }

  @OptIn(UnstableApi::class)
  private suspend fun resolveEpisodeMedia(
    episode: DiscourseEpisode,
    fetchProgress: Boolean,
    forceRefreshStreams: Boolean = false,
  ): ResolvedEpisodeMedia? = coroutineScope {
    val isYouTube = isYouTubeEpisode(episode)
    val resDef =
      async(Dispatchers.IO) {
        if (!isYouTube && episode.audioUrl.isBlank()) {
          client
            .fetchEpisodeDetail(
              episode.slug,
              episode.seriesSlug,
              episode.seriesTitle,
              episode.index,
            )
            .let { fetched ->
              if (fetched.imageUrl.isNullOrBlank()) fetched.copy(imageUrl = episode.imageUrl)
              else fetched
            }
        } else {
          episode
        }
      }
    val dlDef = async(Dispatchers.IO) { dao.getDownload(episode.slug) }
    val progDef =
      if (fetchProgress) async(Dispatchers.IO) { dao.getProgress(episode.slug) } else null
    val prefsDef =
      if (fetchProgress) async(Dispatchers.IO) { dao.getSeriesPlaybackPrefs(episode.seriesSlug) }
      else null

    val resolved = resDef.await()
    val downloaded = dlDef.await()
    val saved = progDef?.await()
    val seriesPrefs = prefsDef?.await()

    if (!isYouTube && resolved.audioUrl.isBlank()) {
      return@coroutineScope null
    }

    val masteredExt = File(context.getExternalFilesDir(null), "mastered/${resolved.slug}.mp3")
    val masteredInt = File(context.filesDir, "mastered/${resolved.slug}.mp3")
    val masteredFile =
      when {
        masteredExt.exists() -> masteredExt
        masteredInt.exists() -> masteredInt
        else -> null
      }

    var resolvedTracks: List<AudioTrackOption> = emptyList()
    var chosenTrackKey: String? = null
    var chosenTrackOption: AudioTrackOption? = null
    var bundledVideoTracks: List<VideoTrackOption> = emptyList()
    var resolverWinner = "local"
    var needsUnthrottledUpgrade = false
    val dataSaver = shouldUseDataSaver()
    ExoCacheProvider.setSaverPacketMode(dataSaver)

    val offlineLocked = prefs.offlineModeEnabled
    val (uri, sourceLabel) =
      when {
        masteredFile != null -> Uri.fromFile(masteredFile) to "MASTERED"
        downloaded != null && File(downloaded.localPath).exists() ->
          Uri.fromFile(File(downloaded.localPath)) to "OFFLINE"
        offlineLocked ->
          throw IllegalStateException("Offline Mode is enabled — download this talk first")
        isYouTube -> {
          val ytRef = resolved.audioUrl.ifBlank { resolved.slug }
          val preferredKey = selectedTrackByEpisode[resolved.slug]
          val bundle =
            withContext(Dispatchers.IO) {
              youtubeClient.resolvePlaybackBundleHedged(
                videoIdOrSlug = ytRef,
                dataSaver = dataSaver,
                forceRefresh = forceRefreshStreams,
                preferredTrackKey = preferredKey,
              )
            }
          resolvedTracks = bundle.audioTracks.ifEmpty { listOfNotNull(bundle.audioTrack) }
          chosenTrackOption = bundle.audioTrack
          chosenTrackKey = chosenTrackOption?.trackKey
          bundledVideoTracks = bundle.videoTracks
          resolverWinner = bundle.winnerSource
          needsUnthrottledUpgrade = bundle.needsUnthrottledUpgrade
          val freshUrl =
            chosenTrackOption?.streamUrl
              ?: throw IllegalStateException("No playable audio stream found for $ytRef")
          Uri.parse(freshUrl) to "STREAMING"
        }
        else -> Uri.parse(resolved.audioUrl.trim().replace(" ", "%20")) to "STREAMING"
      }

    val effectiveArt =
      resolved.imageUrl?.takeIf { it.isNotBlank() && !it.contains("no_image", ignoreCase = true) }

    val metadata =
      MediaMetadata.Builder()
        .setTitle(resolved.title)
        .setArtist(resolved.seriesTitle.ifBlank { "Cadence" })
        .setAlbumTitle(resolved.seriesTitle)
        .apply { if (effectiveArt != null) setArtworkUri(Uri.parse(effectiveArt)) }
        .build()

    val cacheKey =
      if (isYouTube) {
        val ytId =
          resolved.slug
            .removePrefix("ytv_t:")
            .removePrefix("ytv_orig:")
            .removePrefix("ytv:")
            .removePrefix("ytc_ep:")
            .substringBefore(":")
        "ytv_t:$ytId:${chosenTrackKey ?: "orig"}"
      } else {
        "osho:${resolved.slug}"
      }

    val rawStreamUrl = uri.toString()
    if (sourceLabel == "STREAMING") {
      if (chosenTrackOption != null) {
        ExoCacheProvider.registerAudioAbrCacheKeys(cacheKey, chosenTrackOption)
        activeTrackByEpisode[resolved.slug] = chosenTrackOption
      } else {
        ExoCacheProvider.registerStreamCacheKey(rawStreamUrl, cacheKey)
      }
      streamUrlByEpisode[resolved.slug] = rawStreamUrl
      cacheKeyByEpisode[resolved.slug] = cacheKey
    }

    val effectiveDurationMs =
      resolved.durationMs.takeIf { it > 0L } ?: (chosenTrackOption?.durationMs ?: 0L)
    // Always use DASH MPD whenever container ranges allow it so Audio carries an ABR ladder
    // (lowest rung instant start -> seamless HQ upgrade) and dormant Video stays ready for
    // zero-reload Audio <-> Video toggles (0 video bytes fetched in Audio mode).
    val useDashMpd =
      sourceLabel == "STREAMING" &&
        chosenTrackOption != null &&
        DashManifestBuilder.supportsDashSeek(chosenTrackOption, effectiveDurationMs)
    val dashUri =
      if (useDashMpd) {
        DashManifestBuilder.buildDataUri(chosenTrackOption!!, effectiveDurationMs)
      } else null

    val fastRungCacheKey =
      if (isYouTube && sourceLabel == "STREAMING") {
        ExoCacheProvider.fastRungCacheKeyFor(cacheKey, chosenTrackOption)
      } else null
    val ytRef = if (isYouTube) resolved.audioUrl.ifBlank { resolved.slug } else ""
    val cachedVideoTracks =
      if (sourceLabel == "STREAMING" && isYouTube) {
        bundledVideoTracks
          .ifEmpty { youtubeClient.getCachedVideoTracks(resolved.slug) }
          .ifEmpty { youtubeClient.getCachedVideoTracks(ytRef) }
      } else emptyList()
    // Audio-First invariant: NEVER block tap-to-play on a second network round-trip for video
    // tracks when the winning bundle already carries audio + video atomically from the same call.
    val videoTracks =
      if (sourceLabel == "STREAMING" && isYouTube && cachedVideoTracks.isNotEmpty()) {
        cachedVideoTracks.also { list ->
          videoTracksByEpisode[resolved.slug] = list
          list.forEach { vt ->
            ExoCacheProvider.registerUncachedVideoUrl(vt.streamUrl)
            ExoCacheProvider.registerVideoEpisodeKey(vt.streamUrl, resolved.slug)
          }
        }
      } else emptyList()

    val hasMixedVideoContainer =
      chosenTrackOption != null &&
        videoTracks.isNotEmpty() &&
        ((chosenTrackOption.mimeType == "audio/webm") !=
          videoTracks.any { it.mimeType == "video/webm" })

    val separateVideoMpdUri =
      if (
        sourceLabel == "STREAMING" &&
          isYouTube &&
          videoTracks.isNotEmpty() &&
          (!useDashMpd || hasMixedVideoContainer)
      ) {
        DashManifestBuilder.buildVideoDataUri(videoTracks, effectiveDurationMs)
      } else null

    val effectiveMetadata =
      if (isYouTube && sourceLabel == "STREAMING") {
        val extras =
          Bundle(metadata.extras ?: Bundle.EMPTY).apply {
            putString(OshoPlaybackService.EXTRA_AUDIO_CACHE_KEY, cacheKey)
            if (!fastRungCacheKey.isNullOrBlank()) {
              putString(OshoPlaybackService.EXTRA_FAST_RUNG_CACHE_KEY, fastRungCacheKey)
            }
            if (separateVideoMpdUri != null) {
              putString(
                OshoPlaybackService.EXTRA_SEPARATE_VIDEO_MPD_URI,
                separateVideoMpdUri.toString(),
              )
            }
          }
        metadata.buildUpon().setExtras(extras).build()
      } else {
        metadata
      }

    val dualMpdUri =
      if (
        sourceLabel == "STREAMING" &&
          useDashMpd &&
          !hasMixedVideoContainer &&
          chosenTrackOption != null &&
          videoTracks.isNotEmpty()
      ) {
        DashManifestBuilder.buildDualDataUri(chosenTrackOption, videoTracks, effectiveDurationMs)
      } else null

    val mediaItem =
      MediaItem.Builder()
        .setMediaId(resolved.slug)
        .setMediaMetadata(effectiveMetadata)
        .apply {
          when {
            dualMpdUri != null -> {
              setUri(dualMpdUri)
              setMimeType(MimeTypes.APPLICATION_MPD)
            }
            dashUri != null -> {
              setUri(dashUri)
              setMimeType(MimeTypes.APPLICATION_MPD)
            }
            else -> {
              setUri(uri)
              setCustomCacheKey(cacheKey)
            }
          }
        }
        .build()
    val offlineVideoPath = downloaded?.localVideoPath?.takeIf { File(it).exists() }
    // Defer waveform CSV decoding until after mc.play() so first-audible startup is unblocked
    val waveformPeaks = emptyList<Int>()

    ResolvedEpisodeMedia(
      episode = resolved,
      uri = uri,
      sourceLabel = sourceLabel,
      cacheKey = cacheKey,
      mediaItem = mediaItem,
      saved = saved,
      audioTracks = resolvedTracks,
      activeTrackKey = chosenTrackKey,
      rawStreamUrl = rawStreamUrl,
      activeTrack = chosenTrackOption,
      videoTracks = videoTracks,
      waveformPeaks = waveformPeaks,
      offlineVideoPath = offlineVideoPath,
      seriesPrefs = seriesPrefs,
      fastRungCacheKey = fastRungCacheKey,
      resolverWinner = resolverWinner,
      needsUnthrottledUpgrade = needsUnthrottledUpgrade,
    )
  }

  private fun rampVolume(
    mc: MediaController,
    from: Float,
    to: Float,
    durationMs: Long = 90L,
    onEnd: (() -> Unit)? = null,
  ) {
    volumeRampJob?.cancel()
    volumeRampJob =
      scope.launch {
        val steps = 16
        val stepDelay = (durationMs / steps).coerceAtLeast(10L)
        mc.volume = from
        for (i in 1..steps) {
          delay(stepDelay)
          val t = i.toFloat() / steps
          mc.volume = from + (to - from) * t
        }
        mc.volume = to
        onEnd?.invoke()
      }
  }

  private fun trimUpcomingMediaItems() {
    val mc = controller ?: return
    val nextIdx = mc.currentMediaItemIndex + 1
    if (nextIdx in 1 until mc.mediaItemCount) {
      mc.removeMediaItems(nextIdx, mc.mediaItemCount)
    }
  }

  private fun syncGaplessNextTrack() {
    trimUpcomingMediaItems()
    val state = _uiState.value
    val cur = state.currentEpisode ?: return
    if (!state.sleepAtEndOfEpisode) {
      prefetchNextInQueue(cur, state.queue)
    }
  }

  val isPlaybackStartingOrPlaying: Boolean
    get() = playJob?.isActive == true || _uiState.value.isBuffering || _uiState.value.isPlaying

  @OptIn(UnstableApi::class)
  fun playEpisode(
    episode: DiscourseEpisode,
    queue: List<DiscourseEpisode> = emptyList(),
    sourceSlug: String? = null,
    hasMoreInSource: Boolean? = null,
    sourceTitle: String? = null,
    isExplicitPlay: Boolean = true,
    forceStartPosition: Boolean = false,
    forceRefreshStreams: Boolean = false,
  ) {
    stopPreview()
    restoreJob?.cancel()
    volumeRampJob?.cancel()
    chapterWarmJob?.cancel()
    recommendedQueueJob?.cancel()
    prefetchJob?.cancel()
    batchPrewarmJob?.cancel()
    lookaheadPacketJob?.cancel()
    scrubPrewarmJob?.cancel()
    postPlayEnrichmentJob?.cancel()
    PlaybackNetworkModule.cancelSpeculativePrewarms()
    isFadingToPause = false
    playJob?.cancel()
    bufferingDelayJob?.cancel()
    val myGen = ++playGeneration
    val tapElapsedMs = android.os.SystemClock.elapsedRealtime()
    startupGate.beginGeneration(
      generation = myGen,
      episodeSlug = episode.slug,
      isLocalOrHeadCached = false,
      requireVideoFrame = prefs.preferVideoMode && isYouTubeEpisode(episode) && !prefs.offlineModeEnabled,
      startPositionMs = episode.startPositionMs,
    )
    videoSwitchJob?.cancel()
    lastExplicitPlaySlug = episode.slug
    lastExplicitPlayAtMs = System.currentTimeMillis()
    if (queue.isNotEmpty()) {
      preShuffleQueue = null
    }
    val previousEp = _uiState.value.currentEpisode?.takeIf { it.slug != episode.slug }
    val prevSnapState = if (previousEp != null) _uiState.value else null
    val prevSnapPos = if (previousEp != null) currentPositionMs else 0L
    val prevSnapDur =
      if (previousEp != null) (currentDurationMs.takeIf { it > 0L } ?: previousEp.durationMs)
      else 0L
    val prevSessionStartPos = sessionStartPositionMs
    val prevWallStartMs = episodeSessionStartWallMs
    val prevExplicitAtMs = lastExplicitPlayAtMs
    if (previousEp != null && prevSnapState != null) {
      recordListeningDelta(completed = false, overrideEpisode = previousEp)
      scope.launch(Dispatchers.IO) {
        val prevPosDelta = (prevSnapPos - prevSessionStartPos).coerceAtLeast(0L)
        val prevWallDelta =
          if (prevWallStartMs > 0L) {
            (prevExplicitAtMs - prevWallStartMs).coerceAtLeast(0L)
          } else 0L
        saveProgressSnapshot(
          ep = previousEp,
          posMs = prevSnapPos,
          durMs = prevSnapDur,
          speed = prevSnapState.playbackSpeed,
          sourcePlaylistSlug = prevSnapState.queueSourceSlug,
          lastPlayedAtMs = (prevExplicitAtMs - 5_000L).coerceAtLeast(0L),
        )
        if (prevPosDelta >= 45_000L || prevWallDelta >= 45_000L || prevSnapPos >= 90_000L) {
          val fromSeries = previousEp.seriesSlug.ifBlank { previousEp.slug }
          val toSeries = episode.seriesSlug.ifBlank { episode.slug }
          val fromCreator = resolveCreatorKeyForTelemetry(previousEp)
          val toCreator = resolveCreatorKeyForTelemetry(episode)
          val nowMs = System.currentTimeMillis()
          if (fromSeries != toSeries) {
            val sKey = "$fromSeries::$toSeries"
            val existingSeries = runCatching { dao.getTransition(sKey) }.getOrNull()
            runCatching {
              dao.upsertTransition(
                ListeningTransitionEntity(
                  edgeKey = sKey,
                  fromKey = fromSeries,
                  toKey = toSeries,
                  transitionKind = "series",
                  count = (existingSeries?.count ?: 0) + 1,
                  lastAt = nowMs,
                )
              )
            }
          }
          if (fromCreator.isNotBlank() && toCreator.isNotBlank() && fromCreator != toCreator) {
            val cKey = "cr:$fromCreator::cr:$toCreator"
            val existingCreator = runCatching { dao.getTransition(cKey) }.getOrNull()
            runCatching {
              dao.upsertTransition(
                ListeningTransitionEntity(
                  edgeKey = cKey,
                  fromKey = "cr:$fromCreator",
                  toKey = "cr:$toCreator",
                  transitionKind = "creator",
                  count = (existingCreator?.count ?: 0) + 1,
                  lastAt = nowMs,
                )
              )
            }
          }
        }
      }
    }
    sessionRewindCount = 0
    sessionForwardJumpCount = 0
    episodeSessionStartWallMs = System.currentTimeMillis()
    val resolvedOriginSlug = sourceSlug?.takeIf { it.isNotBlank() } ?: episode.seriesSlug
    val resolvedOriginTitle = sourceTitle?.takeIf { it.isNotBlank() } ?: episode.seriesTitle
    scope.launch(Dispatchers.IO) {
      prefs.lastActiveSourcePlaylistSlug = resolvedOriginSlug
      prefs.lastActiveSourcePlaylistTitle = resolvedOriginTitle
    }
    val currentState = _uiState.value
    val manualSlugsRemaining = currentState.manualQueueSlugs - episode.slug
    val optimisticQueue =
      QueueShaper.shapePlayQueue(
        episode = episode,
        suppliedQueue = queue,
        existingQueue = currentState.queue,
        manualQueueSlugs = manualSlugsRemaining,
        sourceSlug = sourceSlug,
        explicitCollectionPlay =
          sourceSlug?.startsWith("shuffle:") == true ||
            sourceSlug?.startsWith("mix:") == true ||
            sourceSlug?.startsWith("playlist:") == true ||
            sourceSlug == "downloads:all",
      )
    val initialDur = episode.durationMs.coerceAtLeast(0L)
    _playbackTicks.update { it.copy(positionMs = 0L, durationMs = initialDur) }
    val trackChanged = previousEp?.slug != episode.slug
    if (trackChanged) {
      queueRefreshNonce = 0
      lastRecommendedSeedSlug = null
      // Duck outgoing audio cleanly while next track resolves instead of hard-silencing during
      // network fetch
      controller?.let { mc ->
        if (mc.isPlaying) {
          mc.volume = 0.25f
        }
      }
    }
    val canPossessVideo = isYouTubeEpisode(episode) && !prefs.offlineModeEnabled
    val optimisticVideo = prefs.preferVideoMode && canPossessVideo
    _uiState.update { st ->
      val updatedHist =
        if (previousEp != null) {
          (listOf(previousEp) + st.playedHistory.filterNot { it.slug == previousEp.slug }).take(25)
        } else st.playedHistory
      st.copy(
        currentEpisode = episode,
        positionMs = 0L,
        durationMs = initialDur,
        isBuffering = false,
        isPlaying = false,
        errorMessage = null,
        playbackSourceLabel = if (trackChanged) "" else st.playbackSourceLabel,
        availableAudioTracks = emptyList(),
        activeAudioTrackKey = null,
        availableVideoTracks = if (trackChanged) emptyList() else st.availableVideoTracks,
        chapters = if (trackChanged) emptyList() else st.chapters,
        waveformPeaks = if (trackChanged) emptyList() else st.waveformPeaks,
        heatMarkers = if (trackChanged) emptyList() else st.heatMarkers,
        storyboardSpec = if (trackChanged) "" else st.storyboardSpec,
        hasOfflineVideo = if (trackChanged) false else st.hasOfflineVideo,
        hasVideoStreams = if (trackChanged) canPossessVideo else st.hasVideoStreams,
        isVideoMode = if (trackChanged) optimisticVideo else st.isVideoMode,
        queue = optimisticQueue,
        playedHistory = updatedHist,
        manualQueueSlugs =
          manualSlugsRemaining.filter { slug -> optimisticQueue.any { it.slug == slug } }.toSet(),
        recommendedQueue =
          if (trackChanged) emptyList()
          else
            st.recommendedQueue.filterNot {
              it.slug == episode.slug || optimisticQueue.any { q -> q.slug == it.slug }
            },
        queueRecommendationReason = if (trackChanged) "" else st.queueRecommendationReason,
        loopPointAMs = null,
        loopPointBMs = null,
        isQueueShuffled = if (queue.isNotEmpty()) false else st.isQueueShuffled,
        warmedChapterIndices = emptySet(),
        isChapterWarming = false,
        sponsorSegments = emptyList(),
        skippedSponsorBanner = null,
      )
    }
    scheduleDelayedBuffering(250L)
    if (isExplicitPlay) {
      val wantVideoOnStart = prefs.preferVideoMode && isYouTubeEpisode(episode)
      when (prefs.autoOpenPlayerBehavior) {
        "always" -> _autoOpenPlayerEvents.tryEmit(wantVideoOnStart)
        "video_only" -> if (wantVideoOnStart) _autoOpenPlayerEvents.tryEmit(true)
      }
    }
    playJob =
      scope.launch {
        try {
          val controllerDeferred =
            if (controller == null) {
              async {
                val token =
                  SessionToken(context, ComponentName(context, OshoPlaybackService::class.java))
                MediaController.Builder(context, token).buildAsync().await().also { mc ->
                  controller = mc
                  attachPlayerListener(mc)
                  startPositionTicker()
                }
              }
            } else null

          val mediaResult =
            resolveEpisodeMedia(
              episode,
              fetchProgress = true,
              forceRefreshStreams = forceRefreshStreams,
            )
          val urlReadyElapsedMs = android.os.SystemClock.elapsedRealtime()
          if (mediaResult == null) {
            controller?.volume = 1.0f
            _uiState.update {
              it.copy(
                isBuffering = false,
                isPlaying = false,
                isVideoMode = false,
                hasVideoStreams = false,
                errorMessage = "Audio URL unavailable for this discourse",
              )
            }
            return@launch
          }

          val resolved = mediaResult.episode
          val saved = mediaResult.saved
          val isYouTube = isYouTubeEpisode(resolved)
          val seriesPrefs = mediaResult.seriesPrefs

          val introMs = ((seriesPrefs?.introSkipSec ?: 0) * 1000L).coerceAtLeast(0L)
          activeSeriesOutroSkipSec = seriesPrefs?.outroSkipSec ?: 0
          outroTriggeredForSlug = null

          val authorDurMs =
            mediaResult.activeTrack?.durationMs?.takeIf { it > 0L }
              ?: resolved.durationMs.takeIf { it > 0L }
              ?: 0L
          val resolvedWithDur =
            if (authorDurMs > 0L && resolved.durationMs != authorDurMs) {
              resolved.copy(durationMs = authorDurMs)
            } else resolved

          var resumePos =
            when {
              forceStartPosition && resolvedWithDur.startPositionMs > 0L ->
                resolvedWithDur.startPositionMs
              saved != null && !saved.isCompleted && saved.positionMs > 1000L -> saved.positionMs
              resolvedWithDur.startPositionMs > 0L -> resolvedWithDur.startPositionMs
              introMs > 0L -> introMs
              else -> 0L
            }
          if (authorDurMs > 0L && resumePos >= authorDurMs) {
            resumePos = 0L
          }
          if (
            saved != null &&
              authorDurMs > 0L &&
              kotlin.math.abs(saved.durationMs - authorDurMs) > 5_000L
          ) {
            scope.launch(Dispatchers.IO) {
              dao.upsertProgress(
                saved.copy(
                  positionMs = resumePos,
                  durationMs = authorDurMs,
                  isCompleted = resumePos >= authorDurMs - 5000L,
                )
              )
            }
          }

          // Smart Rewind on Resume: if paused > 10 minutes, rewind 7 seconds to catch context
          if (
            resumePos > 10_000L &&
              saved != null &&
              prefs.smartRewindEnabled &&
              System.currentTimeMillis() - saved.lastPlayedAt > 10 * 60_000L
          ) {
            resumePos = (resumePos - 7_000L).coerceAtLeast(introMs)
          }

          val contentTypeSpeed =
            if (isYouTube && !resolvedWithDur.title.contains("meditation", true)) {
              prefs.podcastDefaultSpeed
            } else {
              prefs.oshoDefaultSpeed
            }
          val speed =
            saved?.playbackSpeed
              ?: (if (prefs.rememberPerSeriesSpeed) seriesPrefs?.customSpeed else null)
              ?: (if (kotlin.math.abs(prefs.defaultPlaybackSpeed - 1.0f) > 0.01f)
                prefs.defaultPlaybackSpeed
              else contentTypeSpeed)

          val mc = controller ?: controllerDeferred?.await() ?: return@launch
          val canHaveVideo =
            isYouTube &&
              (mediaResult.offlineVideoPath != null ||
                mediaResult.videoTracks.isNotEmpty() ||
                !prefs.offlineModeEnabled)
          mediaResult.activeTrack?.let { activeTrackByEpisode[resolved.slug] = it }
          if (mediaResult.videoTracks.isNotEmpty()) {
            videoTracksByEpisode[resolved.slug] = mediaResult.videoTracks
          }
          val wantVideo = prefs.preferVideoMode && canHaveVideo
          userWantsVideoMode = wantVideo
          dualMpdLoadedSlugs.remove(resolved.slug)
          val effectiveCap = effectiveVideoMaxHeight(_uiState.value.selectedVideoMaxHeight)
          var directVideoPrepared = false
          var initialMediaItem = mediaResult.mediaItem
          val offlineVidFile =
            mediaResult.offlineVideoPath?.let { File(it) }?.takeIf { it.exists() }
          if (wantVideo && offlineVidFile != null) {
            initialMediaItem =
              MediaItem.Builder()
                .setMediaId(resolved.slug)
                .setMediaMetadata(mediaResult.mediaItem.mediaMetadata)
                .setUri(Uri.fromFile(offlineVidFile))
                .build()
            directVideoPrepared = true
          } else if (
            mediaResult.sourceLabel == "STREAMING" &&
              mediaResult.videoTracks.isNotEmpty() &&
              mediaResult.mediaItem.mediaMetadata.extras?.getString(
                OshoPlaybackService.EXTRA_SEPARATE_VIDEO_MPD_URI
              ) != null
          ) {
            dualMpdLoadedSlugs.add(resolved.slug)
            directVideoPrepared = wantVideo
          } else if (mediaResult.activeTrack != null && mediaResult.videoTracks.isNotEmpty()) {
            val dualXml =
              DashManifestBuilder.buildDualAudioVideoMpdXml(
                  mediaResult.activeTrack,
                  mediaResult.videoTracks,
                  authorDurMs,
                )
                ?.takeIf { it.contains("""contentType="video"""") }
            val dualUri =
              dualXml?.let { Uri.parse(DashManifestBuilder.encodeHierarchicalMpdUriString(it)) }
            if (dualUri != null) {
              dualMpdLoadedSlugs.add(resolved.slug)
              initialMediaItem =
                MediaItem.Builder()
                  .setMediaId(resolved.slug)
                  .setMediaMetadata(mediaResult.mediaItem.mediaMetadata)
                  .setUri(dualUri)
                  .setMimeType(MimeTypes.APPLICATION_MPD)
                  .build()
              directVideoPrepared = wantVideo
            }
          }
          if (myGen != playGeneration) return@launch
          // Check BOTH lowest fast-start ABR rung slot and HQ base key so prewarmed DASH heads
          // actually activate the 80ms fast-start path.
          val headHit =
            if (mediaResult.sourceLabel != "STREAMING") {
              ExoCacheProvider.HeadCacheHit.HQ_HEAD_HIT
            } else {
              withContext(Dispatchers.IO) {
                ExoCacheProvider.inspectHeadCache(
                  context = context,
                  baseCacheKey = mediaResult.cacheKey,
                  fastRungCacheKey = mediaResult.fastRungCacheKey,
                )
              }
            }
          val hasHeadCached = headHit != ExoCacheProvider.HeadCacheHit.NONE
          val cacheHitLabel =
            if (mediaResult.sourceLabel != "STREAMING") mediaResult.sourceLabel
            else headHit.name
          // When HQ audio head isn't cached yet and not in Data Saver, constrain audio bitrate to
          // the lowest ABR rung until buffer >= 2.5s so first PCM sample arrives immediately.
          val fastStartTrack = mediaResult.activeTrack
          val fastStartMaxBps =
            if (
              !shouldUseDataSaver() &&
                mediaResult.sourceLabel == "STREAMING" &&
                fastStartTrack != null &&
                fastStartTrack.abrRungs.size >= 2 &&
                !hasHeadCached
            ) {
              val lowBps =
                YouTubeStreamResolver.normalizeBitrateBps(
                  fastStartTrack.abrRungs.minOf { it.bitrateBps }
                )
              val highBps =
                YouTubeStreamResolver.normalizeBitrateBps(
                  fastStartTrack.abrRungs.maxOf { it.bitrateBps }
                )
              if (lowBps < highBps && highBps > 64_000) {
                val minFloor = 56_000.coerceAtMost(highBps - 1)
                val ceil = (highBps - 1).coerceAtLeast(minFloor)
                (lowBps * 1.25f).toInt().coerceIn(minFloor, ceil)
              } else {
                Int.MAX_VALUE
              }
            } else {
              Int.MAX_VALUE
            }
          startupGate.updateEpisodeMode(
            generation = myGen,
            isLocalOrHeadCached = hasHeadCached,
            requireVideoFrame = directVideoPrepared,
            startPositionMs = resumePos,
          )
          startupGate.markPreparing(myGen)
          if (OshoPlaybackService.firstVideoFrameMediaIdFlow.value == resolved.slug) {
            startupGate.onVideoFirstFrameRendered(resolved.slug)
          }
          if (prefs.crossfadeSeconds > 0) {
            mc.volume = 0.15f
          } else {
            mc.volume = 1.0f
          }
          // Single atomic IPC bundle replaces 6 sequential Binder round-trips.
          // Service ALWAYS starts audio-first (TRACK_TYPE_VIDEO disabled, audioLoadControl active)
          // and flips video ON seamlessly the millisecond audible playback begins (reloads=0).
          val startExtras = initialMediaItem.mediaMetadata.extras
          val startArgs =
            Bundle().apply {
              putString(OshoPlaybackService.ARG_MEDIA_ID, resolved.slug)
              putString(
                OshoPlaybackService.ARG_MEDIA_URI,
                initialMediaItem.localConfiguration?.uri?.toString().orEmpty(),
              )
              initialMediaItem.localConfiguration?.mimeType?.let {
                putString(OshoPlaybackService.ARG_MEDIA_MIME_TYPE, it)
              }
              putString(OshoPlaybackService.ARG_MEDIA_CACHE_KEY, mediaResult.cacheKey)
              mediaResult.fastRungCacheKey?.let {
                putString(OshoPlaybackService.ARG_FAST_RUNG_CACHE_KEY, it)
              }
              putString(
                OshoPlaybackService.ARG_MEDIA_TITLE,
                initialMediaItem.mediaMetadata.title?.toString().orEmpty(),
              )
              putString(
                OshoPlaybackService.ARG_MEDIA_ARTIST,
                initialMediaItem.mediaMetadata.artist?.toString().orEmpty(),
              )
              putString(
                OshoPlaybackService.ARG_MEDIA_ALBUM,
                initialMediaItem.mediaMetadata.albumTitle?.toString().orEmpty(),
              )
              initialMediaItem.mediaMetadata.artworkUri?.toString()?.let {
                putString(OshoPlaybackService.ARG_MEDIA_ARTWORK_URI, it)
              }
              startExtras?.getString(OshoPlaybackService.EXTRA_SEPARATE_VIDEO_MPD_URI)?.let {
                putString(OshoPlaybackService.ARG_SEPARATE_VIDEO_MPD_URI, it)
              }
              startExtras?.getString(OshoPlaybackService.EXTRA_MUXED_VIDEO_FALLBACK_URL)?.let {
                putString(OshoPlaybackService.ARG_MUXED_VIDEO_FALLBACK_URL, it)
              }
              putLong(OshoPlaybackService.ARG_START_POSITION_MS, resumePos)
              putFloat(OshoPlaybackService.ARG_PLAYBACK_SPEED, speed)
              putBoolean(OshoPlaybackService.ARG_WANT_VIDEO_AFTER_AUDIBLE, directVideoPrepared)
              putInt(OshoPlaybackService.ARG_VIDEO_HEIGHT, effectiveCap)
              putBoolean(
                OshoPlaybackService.ARG_PIN_EXACT_VIDEO,
                _uiState.value.selectedVideoMaxHeight > 0,
              )
              putInt(OshoPlaybackService.ARG_MAX_AUDIO_BITRATE, fastStartMaxBps)
              putBoolean(OshoPlaybackService.ARG_IS_HEAD_CACHED, hasHeadCached)
              putLong(OshoPlaybackService.ARG_PERF_GEN, myGen)
              putLong(OshoPlaybackService.ARG_PERF_TAP_ELAPSED_MS, tapElapsedMs)
              putString(OshoPlaybackService.ARG_PERF_CACHE_LABEL, cacheHitLabel)
              putString(OshoPlaybackService.ARG_PERF_WINNER, mediaResult.resolverWinner)
            }
          val atomicOk =
            runCatching {
                mc
                  .sendCustomCommand(
                    SessionCommand(OshoPlaybackService.CMD_START_PLAYBACK_BUNDLE, Bundle.EMPTY),
                    startArgs,
                  )
                  .await()
                true
              }
              .getOrDefault(false)
          if (!atomicOk) {
            mc.setMediaItem(initialMediaItem, resumePos)
            mc.setPlaybackSpeed(speed)
            mc.prepare()
            mc.play()
          }
          val exoPlayElapsedMs = android.os.SystemClock.elapsedRealtime()
          android.util.Log.i(
            "CadencePlayPerf",
            "gen=$myGen slug=${resolved.slug} src=${mediaResult.sourceLabel} cache=$cacheHitLabel winner=${mediaResult.resolverWinner} videoAfterAudible=$directVideoPrepared tap->url=${urlReadyElapsedMs - tapElapsedMs}ms tap->play=${exoPlayElapsedMs - tapElapsedMs}ms",
          )
          // Local SQLite / disk updates only during startup; JSON persistence & all network
          // enrichment run strictly after playback confirmation inside schedulePostPlayEnrichment().
          scope.launch(Dispatchers.IO) {
            if (myGen != playGeneration) return@launch
            val dlWaveform = dao.getDownload(resolved.slug)?.waveformPeaksCsv
            val decodedPeaks = MediaProcessingUtils.decodeWaveformCsv(dlWaveform)
            if (decodedPeaks.isNotEmpty() && myGen == playGeneration) {
              _uiState.update { st ->
                if (st.currentEpisode?.slug == resolved.slug) st.copy(waveformPeaks = decodedPeaks)
                else st
              }
            }
          }
          if (prefs.crossfadeSeconds > 0) {
            val fadeInMs = (prefs.crossfadeSeconds * 450L).coerceIn(150L, 2500L)
            rampVolume(mc, 0.15f, 1.0f, fadeInMs)
          }

          sessionStartPositionMs = resumePos
          episodeSessionStartWallMs = System.currentTimeMillis()
          sessionRewindCount = 0
          sessionForwardJumpCount = 0
          // Reuse already-shaped optimisticQueue instead of invoking QueueShaper a second time.
          val activeQueue =
            optimisticQueue.map { q -> if (q.slug == resolvedWithDur.slug) resolvedWithDur else q }
          val isOrderedCollection =
            QueueShaper.isOrderedCollectionContext(resolvedWithDur, sourceSlug)
          val effectiveSourceSlug =
            when {
              !isOrderedCollection -> null
              sourceSlug != null -> sourceSlug
              queue.isNotEmpty() -> resolved.seriesSlug.takeIf { it.isNotBlank() }
              else -> _uiState.value.queueSourceSlug
            }
          val effectiveHasMore =
            when {
              !isOrderedCollection -> false
              hasMoreInSource != null -> hasMoreInSource
              queue.isNotEmpty() -> false
              else -> _uiState.value.queueHasMore
            }
          val cachedChapters =
            if (isYouTube) youtubeClient.getCachedChapters(resolvedWithDur.slug) else emptyList()
          _uiState.update {
            it.copy(
              currentEpisode = resolvedWithDur,
              positionMs = resumePos,
              durationMs = authorDurMs,
              playbackSpeed = speed,
              playbackSourceLabel = mediaResult.sourceLabel,
              availableAudioTracks = mediaResult.audioTracks,
              activeAudioTrackKey = mediaResult.activeTrackKey,
              queue = activeQueue,
              queueSourceSlug = effectiveSourceSlug,
              queueHasMore = effectiveHasMore,
              chapters = cachedChapters,
              isVideoMode = directVideoPrepared,
              hasVideoStreams = canHaveVideo,
              availableVideoTracks = mediaResult.videoTracks,
              activeVideoResolutionHeight = 0,
              waveformPeaks = mediaResult.waveformPeaks,
              hasOfflineVideo = mediaResult.offlineVideoPath != null,
              heatMarkers = if (trackChanged || !isYouTube) emptyList() else it.heatMarkers,
              storyboardSpec = if (trackChanged || !isYouTube) "" else it.storyboardSpec,
            )
          }
          // NEVER call setVideoModeEnabled(true) right after mc.play() — that caused the
          // start -> stop -> re-probe -> reload loop!
          _playbackTicks.update { it.copy(positionMs = resumePos, durationMs = authorDurMs) }
          if (resumePos >= 60_000L || saved != null) {
            saveProgressSnapshot(
              ep = resolvedWithDur,
              posMs = resumePos,
              durMs = authorDurMs,
              speed = speed,
              sourcePlaylistSlug = effectiveSourceSlug,
              lastPlayedAtMs = System.currentTimeMillis(),
            )
          }
          OshoWidgetProvider.requestUpdate(context)

          if (myGen != playGeneration) return@launch
          schedulePostPlayEnrichment(
            myGen = myGen,
            resolved = resolvedWithDur,
            mediaResult = mediaResult,
            activeQueue = activeQueue,
            previousEp = previousEp,
            resumePos = resumePos,
            authorDurMs = authorDurMs,
            directVideoPrepared = directVideoPrepared,
            wantVideo = wantVideo,
            tapElapsedMs = tapElapsedMs,
          )
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          clearBufferingImmediately()
          if (myGen != playGeneration) return@launch
          controller?.volume = 1.0f
          if (
            e.cause is kotlinx.coroutines.CancellationException ||
              e.message?.contains("cancel", ignoreCase = true) == true
          ) {
            _uiState.update { it.copy(isBuffering = false) }
          } else {
            _uiState.update {
              it.copy(
                isBuffering = false,
                isPlaying = false,
                isVideoMode = false,
                hasVideoStreams = false,
                errorMessage = e.message ?: "Playback failed",
              )
            }
          }
        }
      }
  }

  @OptIn(UnstableApi::class)
  fun togglePreviewClip(card: LecturePreviewCard) {
    val ep = card.episode
    if (_uiState.value.previewEpisodeSlug == ep.slug && _uiState.value.isPreviewPlaying) {
      stopPreview()
      return
    }

    // Pause main playback so clips never overlap
    if (controller?.isPlaying == true) {
      controller?.pause()
    }
    stopPreview()
    val myPreviewGen = ++previewGeneration
    scope.launch {
      val isYt = YouTubeSpokenClient.isYouTubeSlug(ep.slug) || ep.audioUrl.startsWith("ytv:")
      var previewTrackKey: String? = null
      val streamUrl =
        if (isYt) {
          runCatching {
              val tracks =
                youtubeClient.resolveAudioTracks(
                  ep.audioUrl.ifBlank { ep.slug },
                  dataSaver = shouldUseDataSaver(),
                )
              previewTrackKey = tracks.firstOrNull()?.trackKey
              tracks.firstOrNull()?.streamUrl ?: ""
            }
            .getOrDefault("")
        } else {
          val resolved =
            if (ep.audioUrl.isBlank()) {
              runCatching {
                  client.fetchEpisodeDetail(ep.slug, ep.seriesSlug, ep.seriesTitle, ep.index)
                }
                .getOrDefault(ep)
            } else ep
          resolved.audioUrl
        }
      if (streamUrl.isBlank() || myPreviewGen != previewGeneration) return@launch

      val cacheFactory = ExoCacheProvider.buildDataSourceFactory(context, client.httpClient)
      val player =
        ExoPlayer.Builder(context)
          .setMediaSourceFactory(DefaultMediaSourceFactory(cacheFactory))
          .build()
      previewPlayer = player

      val startMs = card.previewStartMs
      val endMs = startMs + card.previewDurationMs
      val previewKey =
        if (isYt) {
          val ytId =
            ep.slug
              .removePrefix("ytv_t:")
              .removePrefix("ytv_orig:")
              .removePrefix("ytv:")
              .removePrefix("ytc_ep:")
              .substringBefore(":")
          "ytv_t:$ytId:${previewTrackKey ?: "orig"}"
        } else {
          "osho:${ep.slug}"
        }
      val item =
        MediaItem.Builder()
          .setUri(streamUrl)
          .setCustomCacheKey(previewKey)
          .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
              .setStartPositionMs(startMs)
              .setEndPositionMs(endMs)
              .build()
          )
          .build()

      player.addListener(
        object : Player.Listener {
          override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
              stopPreview()
            }
          }
        }
      )
      player.setMediaItem(item)
      player.prepare()
      player.play()

      _uiState.update { it.copy(previewEpisodeSlug = ep.slug, isPreviewPlaying = true) }
      _playbackTicks.update { it.copy(previewProgress = 0f, previewPositionMs = startMs) }

      previewTickerJob?.cancel()
      previewTickerJob =
        scope.launch {
          while (isActive && previewPlayer != null) {
            val pos = player.currentPosition.coerceAtLeast(0L)
            val pct = (pos.toFloat() / card.previewDurationMs).coerceIn(0f, 1f)
            _playbackTicks.update {
              it.copy(previewProgress = pct, previewPositionMs = startMs + pos)
            }
            delay(200L)
          }
        }
    }
  }

  fun stopPreview() {
    previewGeneration++
    previewTickerJob?.cancel()
    previewTickerJob = null
    previewPlayer?.release()
    previewPlayer = null
    _uiState.update { it.copy(previewEpisodeSlug = null, isPreviewPlaying = false) }
    _playbackTicks.update { it.copy(previewProgress = 0f) }
  }

  private fun isWifiConnected(): Boolean {
    return (context.applicationContext as? OshoStreamApp)?.isUnmetered ?: false
  }

  private fun maybeTriggerWifiAutoDownload(
    current: DiscourseEpisode,
    queue: List<DiscourseEpisode>,
  ) {
    if (!prefs.wifiAutoDownloadNext2) return
    if (isWifiConnected()) {
      onAutoDownloadTrigger?.invoke(current, queue)
    }
  }

  /**
   * Executes non-playback metadata, recommendations, and speculative prewarmers strictly in
   * prioritized waves after [startupGate] confirms that real audio/video playback has begun.
   */
  @OptIn(UnstableApi::class)
  private fun schedulePostPlayEnrichment(
    myGen: Long,
    resolved: DiscourseEpisode,
    mediaResult: ResolvedEpisodeMedia,
    activeQueue: List<DiscourseEpisode>,
    previousEp: DiscourseEpisode?,
    resumePos: Long,
    authorDurMs: Long,
    directVideoPrepared: Boolean,
    wantVideo: Boolean,
    tapElapsedMs: Long,
  ) {
    postPlayEnrichmentJob?.cancel()
    val isYouTube = isYouTubeEpisode(resolved)
    val ytId =
      if (isYouTube) {
        resolved.slug
          .removePrefix("ytv_t:")
          .removePrefix("ytv_orig:")
          .removePrefix("ytv:")
          .removePrefix("ytc_ep:")
          .substringBefore(":")
      } else ""

    postPlayEnrichmentJob =
      scope.launch {
        try {
          // 1. Reactive wait for audio-first confirmation (no delay polling loops!)
          startupGate.stateFlow.first {
            !isActive || myGen != playGeneration || startupGate.canRunWaveA(myGen)
          }
          if (!isActive || myGen != playGeneration) return@launch

          val waveAMs = android.os.SystemClock.elapsedRealtime() - tapElapsedMs
          android.util.Log.i(
            "CadencePlayPerf",
            "gen=$myGen slug=${resolved.slug} waveA_start (+${waveAMs}ms, reason=${startupGate.state.confirmReason ?: "paused_settle"})",
          )

          // Wave A: Zero-network persistence + lightweight SponsorBlock (<1 KB, non-YouTube host)
          persistQueueSnapshot()
          if (
            mediaResult.sourceLabel == "STREAMING" &&
              !isYouTube &&
              prefs.autoNormalizeSources &&
              prefs.loudnessMode == "off" &&
              _uiState.value.loudnessMode == LoudnessMode.OFF
          ) {
            setLoudnessMode(LoudnessMode.NORMAL)
          }
          refreshAndMaybeAutoWarmChapters(allowNetworkWarm = false)

          if (isYouTube && prefs.sponsorBlockEnabled) {
            scope.launch(Dispatchers.IO) {
              if (myGen != playGeneration) return@launch
              val persistedIgnored = prefs.getIgnoredSponsorUuids(resolved.slug)
              if (persistedIgnored.isNotEmpty()) {
                ignoredSponsorUuidsByEpisode
                  .getOrPut(resolved.slug) { ConcurrentHashMap.newKeySet() }
                  .addAll(persistedIgnored)
              }
              val segs =
                SponsorBlockClient.fetchSegments(
                  httpClient = client.httpClient,
                  videoId = ytId,
                  categories = prefs.sponsorBlockCategories,
                )
              if (segs.isNotEmpty() && myGen == playGeneration) {
                _uiState.update { st ->
                  if (st.currentEpisode?.slug == resolved.slug) st.copy(sponsorSegments = segs)
                  else st
                }
              }
            }
          }

          // 2. Reactive wait for STEADY_B (>=4s buffered ahead + 600ms post-audible hysteresis)
          startupGate.stateFlow.first {
            !isActive || myGen != playGeneration || startupGate.canRunWaveB(myGen)
          }
          if (!isActive || myGen != playGeneration) return@launch

          val waveBMs = android.os.SystemClock.elapsedRealtime() - tapElapsedMs
          android.util.Log.i(
            "CadencePlayPerf",
            "gen=$myGen slug=${resolved.slug} waveB_start (+${waveBMs}ms, buf=${startupGate.state.bufferedAheadMs}ms)",
          )

          // If instant startup won with a PoToken-gated native URL (ANDROID_VR/IOS), silently
          // resolve an unthrottled ciphered URL in background so long talks never hit HTTP 403.
          if (isYouTube && mediaResult.sourceLabel == "STREAMING" && mediaResult.needsUnthrottledUpgrade) {
            scope.launch(Dispatchers.IO) {
              if (myGen != playGeneration) return@launch
              runCatching {
                val upgraded =
                  youtubeClient.resolveFreshPlaybackBundle(
                    videoIdOrSlug = resolved.audioUrl.ifBlank { resolved.slug },
                    dataSaver = shouldUseDataSaver(),
                    preferredTrackKey = mediaResult.activeTrackKey,
                    preferWebCipher = true,
                  )
                val upAudio = upgraded.audioTrack
                if (
                  upAudio != null &&
                    !YouTubeStreamResolver.isPoTokenGatedClientUrl(upAudio.streamUrl) &&
                    myGen == playGeneration
                ) {
                  activeTrackByEpisode[resolved.slug] = upAudio
                  streamUrlByEpisode[resolved.slug] = upAudio.streamUrl
                  ExoCacheProvider.registerAudioAbrCacheKeys(mediaResult.cacheKey, upAudio)
                  if (upgraded.videoTracks.isNotEmpty()) {
                    videoTracksByEpisode[resolved.slug] = upgraded.videoTracks
                    upgraded.videoTracks.forEach { vt ->
                      ExoCacheProvider.registerUncachedVideoUrl(vt.streamUrl)
                      ExoCacheProvider.registerVideoEpisodeKey(vt.streamUrl, resolved.slug)
                    }
                  }
                }
              }
            }
          }

          // Wave B staggered step 1: Up Next recommendations (warms shared InnerTube /next cache!)
          if (
            lastRecommendedSeedSlug != resolved.slug ||
              (_uiState.value.recommendedQueue.isEmpty() && recommendedQueueJob?.isActive != true)
          ) {
            refreshRecommendedQueue(
              force = previousEp != null || _uiState.value.recommendedQueue.size < 10,
              triggerBatchPrewarm = false,
            )
          }
          maybeExtendPaginatedQueue(resolved, activeQueue)

          // Wave B staggered step 2: Heatmap/Storyboard (reuses shared /next cache!), Chapters &
          // watchtime ping — deferred cleanly off Wave A so startup never bursts.
          if (isYouTube && mediaResult.sourceLabel == "STREAMING") {
            scope.launch(Dispatchers.IO) {
              if (myGen != playGeneration) return@launch
              val (markers, spec) = youtubeClient.fetchVideoHeatmapAndStoryboard(resolved.slug)
              if ((markers.isNotEmpty() || spec.isNotBlank()) && myGen == playGeneration) {
                _uiState.update { st ->
                  if (st.currentEpisode?.slug == resolved.slug) {
                    st.copy(heatMarkers = markers, storyboardSpec = spec)
                  } else st
                }
              }
              if (myGen != playGeneration) return@launch
              val extractedChapters = youtubeClient.prefetchChaptersAndAboutIfNeeded(resolved.slug)
              if (extractedChapters.size >= 2 && myGen == playGeneration) {
                _uiState.update { st ->
                  if (st.currentEpisode?.slug == resolved.slug && st.chapters.size < 2) {
                    st.copy(
                      chapters = extractedChapters,
                      warmedChapterIndices = emptySet(),
                      isChapterWarming = false,
                    )
                  } else st
                }
              }
              if (prefs.youtubeSyncWriteEnabled && youtubeClient.sessionManager.isAccountLinked()) {
                lastWatchtimePingAtMs = System.currentTimeMillis()
                youtubeClient.innerTube.pingWatchTimeStats(
                  videoId = ytId,
                  positionSec = resumePos / 1000L,
                  durationSec = (authorDurMs / 1000L).coerceAtLeast(1L),
                  isInitialPlayback = true,
                  isPlaying = true,
                )
              }
            }
          }

          // 3. Reactive wait for STEADY_C (>=10s buffered ahead) before heavy prewarm / DL
          startupGate.stateFlow.first {
            !isActive || myGen != playGeneration || startupGate.canRunWaveC(myGen)
          }
          if (!isActive || myGen != playGeneration) return@launch

          val waveCMs = android.os.SystemClock.elapsedRealtime() - tapElapsedMs
          android.util.Log.i(
            "CadencePlayPerf",
            "gen=$myGen slug=${resolved.slug} waveC_start (+${waveCMs}ms, buf=${startupGate.state.bufferedAheadMs}ms)",
          )

          if (mediaResult.sourceLabel == "STREAMING") {
            scope.launch(Dispatchers.IO) {
              if (myGen == playGeneration) {
                // Warm the REAL ExoPlayer PlaybackCdnPool ConnectionPool!
                ExoCacheProvider.prewarmPlaybackCdnHost(
                  mediaResult.rawStreamUrl,
                  requestTag = PlaybackNetworkModule.TAG_PREWARM,
                )
              }
            }
            refreshAndMaybeAutoWarmChapters(allowNetworkWarm = true)
            if (!wantVideo && !directVideoPrepared && !shouldUseDataSaver()) {
              selectPreferredPrewarmVideo(mediaResult.videoTracks)?.let { targetVid ->
                scope.launch(Dispatchers.IO) {
                  if (myGen == playGeneration) {
                    ExoCacheProvider.prewarmVideoHead(
                      PlaybackNetworkModule.playbackHttpClient,
                      targetVid.streamUrl,
                      targetVid.indexEnd,
                      requestTag = PlaybackNetworkModule.TAG_PREWARM,
                    )
                  }
                }
              }
            }
          }
          prefetchNextInQueue(resolved, activeQueue)
          val toWarm = _uiState.value.recommendedQueue.take(2)
          if (toWarm.isNotEmpty()) {
            prewarmEpisodesBatch(toWarm, maxCount = 2)
          }
          maybeTriggerWifiAutoDownload(resolved, activeQueue)
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          android.util.Log.w("PlayerController", "postPlayEnrichment error: ${e.message}")
        }
      }
  }

  /**
   * Checks disk-cached 256 KB chapter start packets immediately, and on 25+ min (1–3 hr) chaptered
   * talks automatically warms chapter entry packets over Wi-Fi when [allowNetworkWarm] is permitted.
   */
  private fun refreshAndMaybeAutoWarmChapters(allowNetworkWarm: Boolean = true) {
    val state = _uiState.value
    val ep = state.currentEpisode ?: return
    if (state.chapters.size < 2 || state.playbackSourceLabel != "STREAMING") return
    val durMs =
      state.durationMs.takeIf { it > 0L } ?: (activeTrackByEpisode[ep.slug]?.durationMs ?: 0L)
    val shouldAutoWarm = allowNetworkWarm && durMs >= 25L * 60_000L && isWifiConnected()
    launchChapterWarm(
      episode = ep,
      chapters = state.chapters,
      cacheOnlyScanOnly = !shouldAutoWarm,
      maxChapters = 48,
    )
  }

  /**
   * One-Tap Chapter Pre-Warming: warms the first 256 KB packet at every chapter start timestamp
   * into `exo_audio_cache` so tapping any chapter seeks in <100 ms.
   */
  fun warmAllChapters(forceOnCellular: Boolean = true) {
    val state = _uiState.value
    val ep = state.currentEpisode ?: return
    if (state.chapters.size < 2 || state.playbackSourceLabel != "STREAMING") return
    if (!forceOnCellular && !isWifiConnected()) return
    launchChapterWarm(
      episode = ep,
      chapters = state.chapters,
      cacheOnlyScanOnly = false,
      maxChapters = state.chapters.size,
    )
  }

  @OptIn(UnstableApi::class)
  private fun launchChapterWarm(
    episode: DiscourseEpisode,
    chapters: List<DiscourseEpisode>,
    cacheOnlyScanOnly: Boolean,
    maxChapters: Int,
  ) {
    val url = streamUrlByEpisode[episode.slug] ?: return
    val cacheKey = cacheKeyByEpisode[episode.slug] ?: return
    val track = activeTrackByEpisode[episode.slug]
    val durMs = _uiState.value.durationMs.takeIf { it > 0L } ?: (track?.durationMs ?: 0L)
    val bitrate = track?.bitrateBps ?: 128_000
    val indexStart = track?.indexStart ?: -1
    val indexEnd = track?.indexEnd ?: -1
    val starts = chapters.map { it.startPositionMs }

    chapterWarmJob?.cancel()
    chapterWarmJob =
      scope.launch(Dispatchers.IO) {
        try {
          val alreadyWarmed =
            ExoCacheProvider.measureCachedChapterIndices(
              context = context,
              cacheKey = cacheKey,
              chapterStartsMs = starts,
              durationMs = durMs,
              bitrateBps = bitrate,
              indexStart = indexStart,
              indexEnd = indexEnd,
            )
          _uiState.update { st ->
            if (st.currentEpisode?.slug == episode.slug) {
              st.copy(
                warmedChapterIndices = alreadyWarmed,
                isChapterWarming =
                  !cacheOnlyScanOnly && alreadyWarmed.size < chapters.size.coerceAtMost(maxChapters),
              )
            } else st
          }
          if (cacheOnlyScanOnly) return@launch

          ExoCacheProvider.warmChapterPackets(
            context = context,
            okHttpClient = client.httpClient,
            url = url,
            cacheKey = cacheKey,
            chapterStartsMs = starts,
            durationMs = durMs,
            bitrateBps = bitrate,
            indexStart = indexStart,
            indexEnd = indexEnd,
            maxChapters = maxChapters,
            shouldContinue = { isActive && _uiState.value.currentEpisode?.slug == episode.slug },
          ) { warmedIdx ->
            _uiState.update { st ->
              if (st.currentEpisode?.slug == episode.slug) {
                st.copy(warmedChapterIndices = st.warmedChapterIndices + warmedIdx)
              } else st
            }
          }
        } finally {
          _uiState.update { st ->
            if (st.currentEpisode?.slug == episode.slug) st.copy(isChapterWarming = false) else st
          }
        }
      }
  }

  @OptIn(UnstableApi::class)
  private fun prewarmYouTubeAudioFastStart(
    episode: DiscourseEpisode,
    track: AudioTrackOption,
    baseKey: String,
    savedPosMs: Long,
    dataSaver: Boolean,
  ) {
    ExoCacheProvider.registerAudioAbrCacheKeys(baseKey, track)
    val dur = episode.durationMs.takeIf { it > 0L } ?: track.durationMs
    if (!dataSaver && track.abrRungs.size >= 2 && savedPosMs <= 1_000L) {
      val fastRung = track.abrRungs.minBy { it.bitrateBps }
      val fastKey =
        if (fastRung.itag > 0) "$baseKey:r${fastRung.itag}"
        else "$baseKey:b${fastRung.bitrateBps / 1000}"
      ExoCacheProvider.prewarmEpisodeAtPosition(
        context = context,
        okHttpClient = PlaybackNetworkModule.playbackHttpClient,
        url = fastRung.streamUrl,
        cacheKey = fastKey,
        positionMs = 0L,
        durationMs = dur,
        bitrateBps = fastRung.bitrateBps,
        indexEnd = fastRung.indexEnd,
        requestTag = PlaybackNetworkModule.TAG_PREWARM,
      )
      ExoCacheProvider.prewarmInitAndIndex(
        context = context,
        okHttpClient = PlaybackNetworkModule.playbackHttpClient,
        url = track.streamUrl,
        cacheKey = baseKey,
        indexEnd = track.indexEnd,
        requestTag = PlaybackNetworkModule.TAG_PREWARM,
      )
    } else {
      ExoCacheProvider.prewarmEpisodeAtPosition(
        context = context,
        okHttpClient = PlaybackNetworkModule.playbackHttpClient,
        url = track.streamUrl,
        cacheKey = baseKey,
        positionMs = savedPosMs,
        durationMs = dur,
        bitrateBps = track.bitrateBps,
        indexEnd = track.indexEnd,
        requestTag = PlaybackNetworkModule.TAG_PREWARM,
      )
    }
  }

  @OptIn(UnstableApi::class)
  fun prewarmEpisode(episode: DiscourseEpisode) {
    scope.launch(Dispatchers.IO) {
      runCatching {
        val dataSaver = shouldUseDataSaver()
        ExoCacheProvider.setSaverPacketMode(dataSaver)
        val savedPos = dao.getProgress(episode.slug)?.takeIf { !it.isCompleted }?.positionMs ?: 0L
        val isYt =
          YouTubeSpokenClient.isYouTubeSlug(episode.slug) ||
            episode.audioUrl.startsWith("ytv:") ||
            episode.sourceType != ContentSource.OSHO_WORLD
        if (isYt) {
          val ytRef = episode.audioUrl.ifBlank { episode.slug }
          val tracks = youtubeClient.resolveAudioTracks(ytRef, dataSaver = dataSaver)
          val first = tracks.firstOrNull() ?: return@runCatching
          val ytId =
            episode.slug
              .removePrefix("ytv_t:")
              .removePrefix("ytv_orig:")
              .removePrefix("ytv:")
              .removePrefix("ytc_ep:")
              .substringBefore(":")
          val key = "ytv_t:$ytId:${first.trackKey}"
          prewarmYouTubeAudioFastStart(episode, first, key, savedPos, dataSaver)
        } else {
          val resolved =
            if (episode.audioUrl.isBlank()) {
              client.fetchEpisodeDetail(
                episode.slug,
                episode.seriesSlug,
                episode.seriesTitle,
                episode.index,
              )
            } else episode
          if (resolved.audioUrl.isNotBlank()) {
            ExoCacheProvider.prewarmEpisodeAtPosition(
              context = context,
              okHttpClient = client.httpClient,
              url = resolved.audioUrl,
              cacheKey = "osho:${resolved.slug}",
              positionMs = savedPos,
              durationMs = resolved.durationMs,
              bitrateBps = 128_000,
            )
          }
        }
      }
    }
  }

  private var batchPrewarmJob: Job? = null

  @OptIn(UnstableApi::class)
  fun prewarmEpisodesBatch(episodes: List<DiscourseEpisode>, maxCount: Int = 3) {
    if (episodes.isEmpty() || prefs.offlineModeEnabled) return
    // Yield completely while an active playback tap is resolving, preparing, or building buffer.
    if (!startupGate.canRunSpeculativePrewarm()) return
    val targets =
      episodes
        .distinctBy { it.slug }
        .filter { it.slug != _uiState.value.currentEpisode?.slug }
        .take(maxCount.coerceIn(1, 5))
    if (targets.isEmpty()) return
    batchPrewarmJob?.cancel()
    batchPrewarmJob =
      scope.launch(Dispatchers.IO) {
        val dataSaver = shouldUseDataSaver()
        ExoCacheProvider.setSaverPacketMode(dataSaver)
        targets.forEach { ep ->
          if (!isActive || !startupGate.canRunSpeculativePrewarm()) return@launch
          runCatching {
            val savedPos = dao.getProgress(ep.slug)?.takeIf { !it.isCompleted }?.positionMs ?: 0L
            val isYt =
              YouTubeSpokenClient.isYouTubeSlug(ep.slug) ||
                ep.audioUrl.startsWith("ytv:") ||
                ep.sourceType != ContentSource.OSHO_WORLD
            if (isYt) {
              val ytRef = ep.audioUrl.ifBlank { ep.slug }
              val tracks = youtubeClient.resolveAudioTracks(ytRef, dataSaver = dataSaver)
              if (!startupGate.canRunSpeculativePrewarm()) return@launch
              val first = tracks.firstOrNull() ?: return@runCatching
              val ytId =
                ep.slug
                  .removePrefix("ytv_t:")
                  .removePrefix("ytv_orig:")
                  .removePrefix("ytv:")
                  .removePrefix("ytc_ep:")
                  .substringBefore(":")
              val key = "ytv_t:$ytId:${first.trackKey}"
              prewarmYouTubeAudioFastStart(ep, first, key, savedPos, dataSaver)
              val vTracks = youtubeClient.getCachedVideoTracks(ep.slug)
              val fastStartVid = selectPreferredPrewarmVideo(vTracks)
              if (fastStartVid != null) {
                ExoCacheProvider.prewarmVideoHead(
                  PlaybackNetworkModule.playbackHttpClient,
                  fastStartVid.streamUrl,
                  fastStartVid.indexEnd,
                  requestTag = PlaybackNetworkModule.TAG_PREWARM,
                )
              }
            } else {
              val resolved =
                if (ep.audioUrl.isBlank()) {
                  client.fetchEpisodeDetail(ep.slug, ep.seriesSlug, ep.seriesTitle, ep.index)
                } else ep
              if (resolved.audioUrl.isNotBlank()) {
                ExoCacheProvider.prewarmEpisodeAtPosition(
                  context = context,
                  okHttpClient = PlaybackNetworkModule.playbackHttpClient,
                  url = resolved.audioUrl.trim().replace(" ", "%20"),
                  cacheKey = "osho:${resolved.slug}",
                  positionMs = savedPos,
                  durationMs = resolved.durationMs,
                  bitrateBps = 128_000,
                  requestTag = PlaybackNetworkModule.TAG_PREWARM,
                )
              }
            }
          }
        }
      }
  }

  @OptIn(UnstableApi::class)
  private fun prefetchNextInQueue(current: DiscourseEpisode, queue: List<DiscourseEpisode>) {
    prefetchJob?.cancel()
    if (_uiState.value.sleepAtEndOfEpisode) return
    val idx = queue.indexOfFirst { it.slug == current.slug }
    val nextEp = if (idx in 0 until queue.lastIndex) queue[idx + 1] else null
    val gaplessTarget =
      nextEp
        ?: if (_uiState.value.autoPlayRecommended) _uiState.value.recommendedQueue.firstOrNull()
        else null
    if (gaplessTarget == null) return

    prefetchJob =
      scope.launch(Dispatchers.IO) {
        delay(300L)
        runCatching {
          val nextMedia = resolveEpisodeMedia(gaplessTarget, fetchProgress = false)
          if (nextMedia != null) {
            if (nextMedia.sourceLabel == "STREAMING") {
              val nextTrack = nextMedia.activeTrack
              if (isYouTubeEpisode(nextMedia.episode) && nextTrack != null) {
                prewarmYouTubeAudioFastStart(
                  episode = nextMedia.episode,
                  track = nextTrack,
                  baseKey = nextMedia.cacheKey,
                  savedPosMs = 0L,
                  dataSaver = shouldUseDataSaver(),
                )
              } else {
                val estDur =
                  nextMedia.episode.durationMs.takeIf { it > 0L }
                    ?: (nextTrack?.durationMs ?: 0L)
                ExoCacheProvider.prewarmEpisodeAtPosition(
                  context = context,
                  okHttpClient = PlaybackNetworkModule.playbackHttpClient,
                  url = nextMedia.rawStreamUrl,
                  cacheKey = nextMedia.cacheKey,
                  positionMs = 0L,
                  durationMs = estDur,
                  bitrateBps = nextTrack?.bitrateBps ?: 128_000,
                  indexEnd = nextTrack?.indexEnd ?: -1,
                  requestTag = PlaybackNetworkModule.TAG_PREWARM,
                )
              }
            }
            if (
              nextEp != null &&
                !isYouTubeEpisode(nextMedia.episode) &&
                nextMedia.episode.audioUrl.isNotBlank()
            ) {
              _uiState.update { state ->
                val updated =
                  state.queue.map {
                    if (it.slug == nextMedia.episode.slug) nextMedia.episode else it
                  }
                state.copy(queue = updated)
              }
            }
            withContext(Dispatchers.Main) {
              if (_uiState.value.sleepAtEndOfEpisode) return@withContext
              val mc = controller ?: return@withContext
              if (mc.currentMediaItem?.mediaId != current.slug) return@withContext
              OshoPlaybackService.preloadNextItems(listOf(nextMedia.mediaItem to 0L))
              val nextIdx = mc.currentMediaItemIndex + 1
              if (mc.mediaItemCount > nextIdx) {
                if (mc.getMediaItemAt(nextIdx).mediaId != nextMedia.episode.slug) {
                  mc.removeMediaItems(nextIdx, mc.mediaItemCount)
                  mc.addMediaItem(nextMedia.mediaItem)
                }
              } else {
                mc.addMediaItem(nextMedia.mediaItem)
              }
            }
            selectPreferredPrewarmVideo(nextMedia.videoTracks)?.let { targetVid ->
              ExoCacheProvider.prewarmVideoHead(
                PlaybackNetworkModule.playbackHttpClient,
                targetVid.streamUrl,
                targetVid.indexEnd,
                requestTag = PlaybackNetworkModule.TAG_PREWARM,
              )
            }
          }
        }
      }
  }

  private fun maybeExtendPaginatedQueue(current: DiscourseEpisode, queue: List<DiscourseEpisode>) {
    val srcSlug = _uiState.value.queueSourceSlug ?: return
    if (srcSlug.startsWith("ytch:") || queue.size >= QueueShaper.MAX_TOTAL_QUEUE_SIZE) return
    val hasMore = _uiState.value.queueHasMore
    val loader = onNeedMoreQueueTrigger ?: return
    if (!hasMore || isFetchingMoreQueue) return
    val idx = queue.indexOfFirst { it.slug == current.slug }
    if (idx < (queue.lastIndex - 3).coerceAtLeast(0)) return

    isFetchingMoreQueue = true
    scope.launch {
      try {
        val (newEps, moreLeft) = loader(srcSlug)
        appendEpisodesToQueue(newEps, moreLeft)
      } catch (_: Exception) {} finally {
        isFetchingMoreQueue = false
      }
    }
  }

  fun appendEpisodesToQueue(newEpisodes: List<DiscourseEpisode>, hasMore: Boolean) {
    val wasAtEndOfQueue =
      _uiState.value.let { state ->
        val curSlug = state.currentEpisode?.slug
        curSlug != null && state.queue.lastOrNull()?.slug == curSlug
      }
    _uiState.update { state ->
      val roomLeft = (QueueShaper.MAX_TOTAL_QUEUE_SIZE - state.queue.size).coerceAtLeast(0)
      val seen = state.queue.map { it.slug }.toHashSet()
      val uniqueNew = newEpisodes.filter { seen.add(it.slug) }.take(roomLeft)
      state.copy(
        queue = state.queue + uniqueNew,
        queueHasMore =
          hasMore && (state.queue.size + uniqueNew.size < QueueShaper.MAX_TOTAL_QUEUE_SIZE),
      )
    }
    if (wasAtEndOfQueue && newEpisodes.isNotEmpty()) {
      val latest = _uiState.value
      latest.currentEpisode?.let { prefetchNextInQueue(it, latest.queue) }
    }
  }

  fun retryPlayback() {
    val ep = _uiState.value.currentEpisode ?: return
    val resumeAt = currentPositionMs.coerceAtLeast(0L)
    youtubeClient.sessionManager.invalidateGuestSession()
    _uiState.update { it.copy(errorMessage = null, isBuffering = false) }
    playEpisode(
      episode = if (resumeAt > 2_000L) ep.copy(startPositionMs = resumeAt) else ep,
      queue = _uiState.value.queue.ifEmpty { listOf(ep) },
      sourceSlug = _uiState.value.queueSourceSlug,
      sourceTitle = ep.seriesTitle,
      forceStartPosition = resumeAt > 2_000L,
      forceRefreshStreams = true,
    )
  }

  fun togglePlayPause() {
    val mc = controller
    val ep = _uiState.value.currentEpisode ?: return
    if (mc == null || mc.mediaItemCount == 0) {
      playEpisode(ep, _uiState.value.queue)
      return
    }
    if ((mc.isPlaying || mc.playWhenReady) && !isFadingToPause) {
      saveCurrentProgress()
      clearBufferingImmediately()
      _uiState.update { it.copy(isPlaying = false) }
      if (prefs.crossfadeSeconds > 0) {
        isFadingToPause = true
        val currentVol = mc.volume.coerceIn(0.05f, 1.0f)
        rampVolume(mc, currentVol, 0.0f, 70L) {
          isFadingToPause = false
          mc.pause()
          mc.volume = 1.0f
        }
      } else {
        volumeRampJob?.cancel()
        mc.pause()
        mc.volume = 1.0f
      }
    } else {
      isFadingToPause = false
      volumeRampJob?.cancel()
      _uiState.update { it.copy(isPlaying = true) }
      // Smart Rewind if paused > 10 minutes
      if (
        prefs.smartRewindEnabled &&
          lastPausedAtMs > 0L &&
          System.currentTimeMillis() - lastPausedAtMs > 10 * 60_000L
      ) {
        val rewound = (mc.currentPosition - 7_000L).coerceAtLeast(0L)
        mc.seekTo(rewound)
      }
      mc.volume = 1.0f
      mc.play()
    }
  }

  @OptIn(UnstableApi::class)
  fun prewarmSeekTarget(positionMs: Long) {
    val ep = _uiState.value.currentEpisode ?: return
    if (_uiState.value.playbackSourceLabel != "STREAMING") return
    val url = streamUrlByEpisode[ep.slug] ?: return
    val cacheKey = cacheKeyByEpisode[ep.slug] ?: return
    val track = activeTrackByEpisode[ep.slug]
    val dur = currentDurationMs.takeIf { it > 0L } ?: (track?.durationMs ?: 0L)
    val clamped = positionMs.coerceAtLeast(0L)
    scrubPrewarmJob?.cancel()
    scrubPrewarmJob =
      scope.launch(Dispatchers.IO) {
        delay(150L)
        ExoCacheProvider.prewarmEpisodeAtPosition(
          context = context,
          okHttpClient = client.httpClient,
          url = url,
          cacheKey = cacheKey,
          positionMs = clamped,
          durationMs = dur,
          bitrateBps = track?.bitrateBps ?: 128_000,
          indexEnd = track?.indexEnd ?: -1,
        )
      }
  }

  @OptIn(UnstableApi::class)
  private fun scheduleLookaheadPacketWarm(episode: DiscourseEpisode, posMs: Long, durMs: Long) {
    if (posMs < 3_000L) return
    if (_uiState.value.playbackSourceLabel != "STREAMING") return
    val url = streamUrlByEpisode[episode.slug] ?: return
    val cacheKey = cacheKeyByEpisode[episode.slug] ?: return
    val track = activeTrackByEpisode[episode.slug]
    val bitrate = track?.bitrateBps ?: 128_000
    val indexFloor = (track?.indexEnd ?: -1).let { if (it > 0) it + 1L else 0L }
    val packetSize = ExoCacheProvider.currentPacketSizeBytes()
    val estByte =
      PacketRangePlanner.estimateByteOffsetForPosition(
        positionMs = posMs,
        durationMs = durMs,
        bitrateBps = bitrate,
        minStartByte = indexFloor,
      )
    val nextPacketOffset =
      PacketRangePlanner.alignToPacketBoundary(estByte, packetSize) + packetSize
    val marker = episode.slug to nextPacketOffset
    if (lastLookaheadSlotBySlug == marker) return
    lastLookaheadSlotBySlug = marker
    lookaheadPacketJob?.cancel()
    lookaheadPacketJob =
      scope.launch(Dispatchers.IO) {
        ExoCacheProvider.prewarmPacketAtOffset(
          context = context,
          okHttpClient = client.httpClient,
          url = url,
          cacheKey = cacheKey,
          byteOffset = nextPacketOffset,
          lengthBytes = packetSize,
        )
      }
  }

  fun seekTo(positionMs: Long) {
    val prevPos = currentPositionMs
    val clamped = positionMs.coerceAtLeast(0L)
    if (clamped <= prevPos - 3_000L) {
      sessionRewindCount += 1
    } else if (clamped >= prevPos + 15_000L) {
      sessionForwardJumpCount += 1
    }
    scrubPrewarmJob?.cancel()
    controller?.seekTo(clamped)
    _playbackTicks.update { it.copy(positionMs = clamped) }
    saveCurrentProgress()
    val ep = _uiState.value.currentEpisode
    if (ep != null && _uiState.value.playbackSourceLabel == "STREAMING") {
      val url = streamUrlByEpisode[ep.slug]
      val cacheKey = cacheKeyByEpisode[ep.slug]
      val track = activeTrackByEpisode[ep.slug]
      if (!url.isNullOrBlank() && !cacheKey.isNullOrBlank()) {
        val dur = currentDurationMs.takeIf { it > 0L } ?: (track?.durationMs ?: 0L)
        scope.launch(Dispatchers.IO) {
          ExoCacheProvider.prewarmEpisodeAtPosition(
            context = context,
            okHttpClient = client.httpClient,
            url = url,
            cacheKey = cacheKey,
            positionMs = clamped,
            durationMs = dur,
            bitrateBps = track?.bitrateBps ?: 128_000,
            indexEnd = track?.indexEnd ?: -1,
          )
        }
      }
    }
  }

  fun skipForward(ms: Long = prefs.skipForwardSec * 1000L) {
    val dur = currentDurationMs
    val next = (currentPositionMs + ms).let { if (dur > 0) it.coerceAtMost(dur) else it }
    seekTo(next)
  }

  fun skipBackward(ms: Long = prefs.skipBackSec * 1000L) {
    seekTo((currentPositionMs - ms).coerceAtLeast(0L))
  }

  fun syncSkipIntervals(backSec: Int, forwardSec: Int) {
    _uiState.update {
      it.copy(skipBackSec = backSec.coerceIn(5, 120), skipForwardSec = forwardSec.coerceIn(5, 120))
    }
  }

  fun triggerAutoOpenPlayer(isVideo: Boolean = false) {
    _autoOpenPlayerEvents.tryEmit(isVideo)
  }

  fun setPlaybackSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.5f, 2.5f)
    controller?.setPlaybackSpeed(clamped)
    _uiState.update { it.copy(playbackSpeed = clamped) }
    saveCurrentProgress()
    val seriesSlug = _uiState.value.currentEpisode?.seriesSlug
    if (prefs.rememberPerSeriesSpeed && !seriesSlug.isNullOrBlank()) {
      scope.launch(Dispatchers.IO) {
        val existing = dao.getSeriesPlaybackPrefs(seriesSlug)
        dao.upsertSeriesPlaybackPrefs(
          (existing ?: SeriesPlaybackPrefsEntity(seriesSlug = seriesSlug)).copy(
            customSpeed = clamped
          )
        )
      }
    }
  }

  fun setCustomEq(presetName: String, bandsDb: List<Float>) {
    applyEqBandsInternal(presetName, bandsDb, autoEqDevice = null)
  }

  fun applyAutoEqProfile(deviceName: String, bandsDb10: List<Float>) {
    applyEqBandsInternal(deviceName, bandsDb10, autoEqDevice = deviceName)
  }

  private fun applyEqBandsInternal(
    presetName: String,
    bandsDb: List<Float>,
    autoEqDevice: String?,
  ) {
    val normalized =
      when {
        bandsDb.size >= 10 -> bandsDb.take(10).map { it.coerceIn(-12f, 12f) }
        bandsDb.size == 5 -> OshoPreferences.interpolate5To10Bands(bandsDb)
        else -> (bandsDb + List(10) { 0f }).take(10).map { it.coerceIn(-12f, 12f) }
      }
    prefs.eqPresetName = presetName
    prefs.eqBandsDb10 = normalized
    prefs.autoEqDeviceName = autoEqDevice
    _uiState.update {
      it.copy(eqPresetName = presetName, eqBandsDb = normalized, autoEqDeviceName = autoEqDevice)
    }
    val mc = controller ?: return
    val args =
      Bundle().apply {
        putString(OshoPlaybackService.ARG_EQ_PRESET, presetName)
        putFloatArray(OshoPlaybackService.ARG_EQ_BANDS, normalized.toFloatArray())
      }
    scope.launch {
      runCatching {
        val result =
          mc
            .sendCustomCommand(
              SessionCommand(OshoPlaybackService.CMD_SET_EQ_BANDS, Bundle.EMPTY),
              args,
            )
            .await()
        applyServiceTelemetry(result.extras)
      }
    }
  }

  fun setLoudnessMode(mode: LoudnessMode) {
    prefs.loudnessMode = mode.name.lowercase()
    _uiState.update { it.copy(loudnessMode = mode) }
    val mc = controller ?: return
    val args = Bundle().apply { putString(OshoPlaybackService.ARG_LOUDNESS_MODE, mode.name) }
    scope.launch {
      runCatching {
        val result =
          mc
            .sendCustomCommand(
              SessionCommand(OshoPlaybackService.CMD_SET_LOUDNESS_MODE, Bundle.EMPTY),
              args,
            )
            .await()
        applyServiceTelemetry(result.extras)
      }
    }
  }

  fun setCrossfadeSeconds(seconds: Int) {
    val clamped = seconds.coerceIn(0, 8)
    prefs.crossfadeSeconds = clamped
    _uiState.update { it.copy(crossfadeSeconds = clamped) }
  }

  fun setSleepFadeOutSeconds(seconds: Int) {
    val clamped = seconds.coerceIn(0, 30)
    prefs.sleepFadeOutSeconds = clamped
    _uiState.update { it.copy(sleepFadeOutSeconds = clamped) }
  }

  fun setLoopPointA() {
    val pos = currentPositionMs
    _uiState.update {
      val clearB = it.loopPointBMs != null && it.loopPointBMs <= pos + 500L
      it.copy(loopPointAMs = pos, loopPointBMs = if (clearB) null else it.loopPointBMs)
    }
  }

  fun setLoopPointB() {
    val pos = currentPositionMs
    _uiState.update {
      val a = it.loopPointAMs ?: 0L
      if (pos > a + 500L) it.copy(loopPointAMs = a, loopPointBMs = pos)
      else it.copy(loopPointAMs = pos, loopPointBMs = null)
    }
  }

  fun clearABLoop() {
    _uiState.update { it.copy(loopPointAMs = null, loopPointBMs = null) }
  }

  fun openSystemOutputSwitcher() {
    runCatching {
      val intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_VOLUME)
          } else {
            Intent(Settings.ACTION_SOUND_SETTINGS)
          }
          .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
      context.startActivity(intent)
    }
  }

  fun setClarityPreset(preset: ClarityPreset) {
    prefs.lastClarityPreset = preset
    _uiState.update { it.copy(clarityPreset = preset) }
    _dspTelemetry.update { it.copy(preset = preset) }
    val mc = controller ?: return
    val args = Bundle().apply { putString(OshoPlaybackService.ARG_PRESET, preset.name) }
    scope.launch {
      runCatching {
        val result =
          mc
            .sendCustomCommand(
              SessionCommand(OshoPlaybackService.CMD_SET_CLARITY_PRESET, Bundle.EMPTY),
              args,
            )
            .await()
        applyServiceTelemetry(result.extras)
      }
    }
  }

  fun undoSponsorSkip() {
    val banner = _uiState.value.skippedSponsorBanner ?: return
    val ep = _uiState.value.currentEpisode ?: return
    ignoredSponsorUuidsByEpisode.getOrPut(ep.slug) { mutableSetOf() }.add(banner.uuid)
    prefs.addIgnoredSponsorUuid(ep.slug, banner.uuid)
    sponsorBannerClearJob?.cancel()
    _uiState.update { it.copy(skippedSponsorBanner = null) }
    seekTo(banner.startMs)
  }

  fun dismissSponsorSkipBanner() {
    sponsorBannerClearJob?.cancel()
    _uiState.update { it.copy(skippedSponsorBanner = null) }
  }

  fun setTrimSilenceMode(mode: TrimSilenceMode) {
    prefs.trimSilenceMode = mode.name.lowercase()
    _uiState.update {
      it.copy(trimSilenceMode = mode, skipSilenceEnabled = mode != TrimSilenceMode.OFF)
    }
    val mc = controller ?: return
    val args = Bundle().apply { putString(OshoPlaybackService.ARG_TRIM_MODE, mode.name) }
    scope.launch {
      runCatching {
        val result =
          mc
            .sendCustomCommand(
              SessionCommand(OshoPlaybackService.CMD_SET_TRIM_SILENCE_MODE, Bundle.EMPTY),
              args,
            )
            .await()
        applyServiceTelemetry(result.extras)
      }
    }
  }

  fun toggleSkipSilence() {
    val next =
      if (_uiState.value.trimSilenceMode == TrimSilenceMode.OFF) TrimSilenceMode.GENTLE
      else TrimSilenceMode.OFF
    setTrimSilenceMode(next)
  }

  fun toggleCenteredMono() {
    val next = !_uiState.value.centeredMonoEnabled
    prefs.centeredMonoEnabled = next
    _uiState.update { it.copy(centeredMonoEnabled = next) }
    val mc = controller ?: return
    val args = Bundle().apply { putBoolean(OshoPlaybackService.ARG_ENABLED, next) }
    scope.launch {
      runCatching {
        val result =
          mc
            .sendCustomCommand(
              SessionCommand(OshoPlaybackService.CMD_SET_CENTERED_MONO, Bundle.EMPTY),
              args,
            )
            .await()
        applyServiceTelemetry(result.extras)
      }
    }
  }

  @OptIn(UnstableApi::class)
  fun selectAudioTrack(trackKey: String) {
    val ep = _uiState.value.currentEpisode ?: return
    if (!isYouTubeEpisode(ep)) return
    val currentTrack = _uiState.value.activeAudioTrackKey
    if (currentTrack == trackKey) return

    selectedTrackByEpisode[ep.slug] = trackKey
    val resumePos = currentPositionMs.coerceAtLeast(0L)
    val mc = controller
    val wasPlaying =
      (mc?.playWhenReady == true) || (mc?.isPlaying == true) || _uiState.value.isPlaying
    _uiState.update { it.copy(isBuffering = false, activeAudioTrackKey = trackKey) }
    scheduleDelayedBuffering(250L)

    scope.launch {
      try {
        val ytRef = ep.audioUrl.ifBlank { ep.slug }
        val tracks =
          withContext(Dispatchers.IO) {
            youtubeClient.resolveAudioTracks(ytRef, dataSaver = shouldUseDataSaver())
          }
        val targetTrack =
          tracks.firstOrNull { it.trackKey == trackKey } ?: tracks.firstOrNull() ?: return@launch
        val ytId =
          ep.slug
            .removePrefix("ytv_t:")
            .removePrefix("ytv_orig:")
            .removePrefix("ytv:")
            .removePrefix("ytc_ep:")
            .substringBefore(":")
        val newCacheKey = "ytv_t:$ytId:${targetTrack.trackKey}"
        ExoCacheProvider.registerStreamCacheKey(targetTrack.streamUrl, newCacheKey)
        streamUrlByEpisode[ep.slug] = targetTrack.streamUrl
        cacheKeyByEpisode[ep.slug] = newCacheKey
        activeTrackByEpisode[ep.slug] = targetTrack

        val activeMc = controller ?: return@launch
        val existingMeta =
          activeMc.currentMediaItem?.mediaMetadata
            ?: MediaMetadata.Builder()
              .setTitle(ep.title)
              .setArtist(ep.seriesTitle)
              .setAlbumTitle(ep.seriesTitle)
              .build()
        val effectiveDur = ep.durationMs.takeIf { it > 0L } ?: targetTrack.durationMs
        val videoDesired = _uiState.value.isVideoMode
        val cachedVidTracks =
          if (videoDesired) {
            videoTracksByEpisode[ep.slug]?.takeIf { it.isNotEmpty() }
              ?: withContext(Dispatchers.IO) { youtubeClient.resolveVideoTracks(ytRef) }
                .also { if (it.isNotEmpty()) videoTracksByEpisode[ep.slug] = it }
          } else emptyList()
        val dashUri =
          if (cachedVidTracks.isNotEmpty()) {
            cachedVidTracks.forEach {
              ExoCacheProvider.registerUncachedVideoUrl(it.streamUrl)
              ExoCacheProvider.registerVideoEpisodeKey(it.streamUrl, ep.slug)
            }
            DashManifestBuilder.buildDualDataUri(targetTrack, cachedVidTracks, effectiveDur)?.also {
              dualMpdLoadedSlugs.add(ep.slug)
            }
          } else {
            dualMpdLoadedSlugs.remove(ep.slug)
            DashManifestBuilder.buildDataUri(targetTrack, effectiveDur)
          }
        val newItem =
          MediaItem.Builder()
            .setMediaId(ep.slug)
            .setMediaMetadata(existingMeta)
            .apply {
              if (dashUri != null) {
                setUri(dashUri)
                setMimeType(MimeTypes.APPLICATION_MPD)
              } else {
                setUri(targetTrack.streamUrl)
                setCustomCacheKey(newCacheKey)
              }
            }
            .build()

        val effectiveCap = effectiveVideoMaxHeight(_uiState.value.selectedVideoMaxHeight)
        applyVideoModeCommandSync(
          enabled = videoDesired && cachedVidTracks.isNotEmpty(),
          maxHeight = effectiveCap,
          reopenOffload = false,
        )
        activeMc.setMediaItem(newItem, resumePos)
        activeMc.prepare()
        if (wasPlaying) {
          activeMc.play()
        }
        _uiState.update {
          it.copy(
            isBuffering = false,
            availableAudioTracks = tracks,
            activeAudioTrackKey = targetTrack.trackKey,
            availableVideoTracks = cachedVidTracks.ifEmpty { it.availableVideoTracks },
            hasVideoStreams = if (cachedVidTracks.isNotEmpty()) true else it.hasVideoStreams,
            warmedChapterIndices = emptySet(),
            isChapterWarming = false,
          )
        }
        refreshAndMaybeAutoWarmChapters()
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: Exception) {
        _uiState.update {
          it.copy(isBuffering = false, errorMessage = e.message ?: "Could not switch audio track")
        }
      }
    }
  }

  // Live Up Next Queue Operations
  fun addToQueueNext(episode: DiscourseEpisode) {
    _uiState.update { state ->
      val filtered = state.queue.filterNot { it.slug == episode.slug }
      val curIdx = filtered.indexOfFirst { it.slug == state.currentEpisode?.slug }
      val insertIdx = if (curIdx >= 0) curIdx + 1 else filtered.size
      val mutable = filtered.toMutableList()
      mutable.add(insertIdx.coerceIn(0, mutable.size), episode)
      state.copy(
        queue = mutable.take(QueueShaper.MAX_TOTAL_QUEUE_SIZE),
        manualQueueSlugs = state.manualQueueSlugs + episode.slug,
        recommendedQueue = state.recommendedQueue.filterNot { it.slug == episode.slug },
      )
    }
    syncGaplessNextTrack()
    persistQueueSnapshot()
  }

  fun promoteRecommendedToQueue(episode: DiscourseEpisode) {
    addToQueueNext(episode)
    // Silently top up recommendations only when running low, instead of wiping the list on every
    // '+' tap
    if (_uiState.value.recommendedQueue.size < 3) {
      refreshRecommendedQueue(force = false)
    }
  }

  fun dismissRecommendedFromQueue(episode: DiscourseEpisode) {
    onDismissRecommendedTrigger?.invoke(episode)
    consecutiveQueueSkips++
    _uiState.update { state ->
      state.copy(recommendedQueue = state.recommendedQueue.filterNot { it.slug == episode.slug })
    }
    val activeVibe = _uiState.value.queueVibeFilter
    val shouldRetryWithinVibe = consecutiveQueueSkips >= 2
    if (shouldRetryWithinVibe) consecutiveQueueSkips = 0
    if (shouldRetryWithinVibe || _uiState.value.recommendedQueue.size < 4) {
      refreshRecommendedQueue(vibeFilter = activeVibe, force = true)
    }
  }

  fun seedRadioFromEpisode(episode: DiscourseEpisode) {
    val loader = onLoadRecommendedQueueTrigger ?: return
    recommendedQueueJob?.cancel()
    val nonce = ++queueRefreshNonce
    _uiState.update {
      it.copy(
        isLoadingRecommendedQueue = true,
        queueVibeFilter = "best",
        recommendedQueue = emptyList(),
      )
    }
    recommendedQueueJob =
      scope.launch {
        try {
          val snap = _uiState.value
          val exclude = buildSet {
            snap.currentEpisode?.slug?.let(::add)
            snap.queue.forEach { add(it.slug) }
            snap.playedHistory.forEach { add(it.slug) }
          }
          val (items, _) =
            runCatching { loader.invoke(episode, exclude, "best", nonce, false) }
              .getOrDefault(emptyList<DiscourseEpisode>() to "")
          val curQueueSlugs = _uiState.value.queue.map { it.slug }.toHashSet()
          val curSlug = _uiState.value.currentEpisode?.slug
          val filtered = items.filter { it.slug != curSlug && it.slug !in curQueueSlugs }
          _uiState.update { st ->
            st.copy(
              recommendedQueue = filtered,
              queueRecommendationReason = "Radio seeded from ${episode.title.take(36)}",
              isLoadingRecommendedQueue = false,
            )
          }
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (_: Exception) {
          _uiState.update { it.copy(isLoadingRecommendedQueue = false) }
        }
      }
  }

  /**
   * Pulls the next continuation page from `/youtubei/v1/next` (and re-runs recommendation ranking)
   * so Up Next infinite scroll never stalls when items run low.
   */
  fun loadMoreRecommendedQueue() {
    val st = _uiState.value
    val cur = st.currentEpisode ?: return
    if (st.isLoadingRecommendedQueue) return
    _uiState.update { it.copy(isLoadingRecommendedQueue = true) }
    scope.launch {
      try {
        val nonce = ++queueRefreshNonce
        val snap = _uiState.value
        val exclude = buildSet {
          add(cur.slug)
          snap.queue.forEach { add(it.slug) }
          snap.recommendedQueue.forEach { add(it.slug) }
          snap.playedHistory.forEach { add(it.slug) }
        }
        val loader = onLoadRecommendedQueueTrigger
        val (items, reason) =
          if (loader != null) {
            runCatching { loader.invoke(cur, exclude, snap.queueVibeFilter, nonce, true) }
              .getOrDefault(emptyList<DiscourseEpisode>() to "")
          } else {
            emptyList<DiscourseEpisode>() to ""
          }
        _uiState.update { curSt ->
          if (curSt.currentEpisode?.slug != cur.slug) curSt
          else {
            val existing =
              (curSt.queue.map { it.slug } + curSt.recommendedQueue.map { it.slug } + cur.slug)
                .toHashSet()
            val appended = items.filter { it.slug !in existing }
            curSt.copy(
              recommendedQueue = (curSt.recommendedQueue + appended).take(32),
              queueRecommendationReason = curSt.queueRecommendationReason.ifBlank { reason },
              isLoadingRecommendedQueue = false,
            )
          }
        }
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (_: Exception) {
        _uiState.update { it.copy(isLoadingRecommendedQueue = false) }
      }
    }
  }

  fun sortUpcomingQueue(mode: String) {
    preShuffleQueue = null
    _uiState.update { state ->
      val cur = state.currentEpisode ?: return@update state
      val curIdx = state.queue.indexOfFirst { it.slug == cur.slug }
      if (curIdx < 0 || curIdx >= state.queue.lastIndex) return@update state
      val head = state.queue.take(curIdx + 1)
      val tail = state.queue.drop(curIdx + 1)
      val sortedTail =
        when (mode) {
          "short" -> tail.sortedBy { if (it.durationMs > 0L) it.durationMs else Long.MAX_VALUE }
          "series" -> tail.sortedWith(compareBy({ it.seriesSlug }, { it.index }, { it.title }))
          "diverse" -> {
            val grouped =
              tail
                .groupBy { it.seriesTitle.ifBlank { it.seriesSlug } }
                .values
                .map { it.toMutableList() }
                .toMutableList()
            val interleaved = mutableListOf<DiscourseEpisode>()
            while (grouped.isNotEmpty()) {
              val it = grouped.iterator()
              while (it.hasNext()) {
                val bucket = it.next()
                if (bucket.isNotEmpty()) interleaved.add(bucket.removeAt(0))
                if (bucket.isEmpty()) it.remove()
              }
            }
            interleaved
          }
          else -> tail
        }
      state.copy(queue = head + sortedTail, isQueueShuffled = false)
    }
    syncGaplessNextTrack()
    persistQueueSnapshot()
  }

  fun refreshRecommendedQueue(
    vibeFilter: String = _uiState.value.queueVibeFilter,
    force: Boolean = false,
    triggerBatchPrewarm: Boolean = true,
  ) {
    val state = _uiState.value
    val cur = state.currentEpisode ?: return
    val loader = onLoadRecommendedQueueTrigger ?: return
    val fastLoader = onLoadRecommendedFastSeedTrigger
    val seedChanged = cur.slug != lastRecommendedSeedSlug
    val tabSwitched = vibeFilter != state.queueVibeFilter
    if (!seedChanged && !force && !tabSwitched && state.recommendedQueue.size >= 10) return
    recommendedQueueJob?.cancel()
    if (seedChanged) {
      queueRefreshNonce = 0
      lastRecommendedSeedSlug = cur.slug
    }
    val nonce = if (!seedChanged && force) ++queueRefreshNonce else queueRefreshNonce
    val shouldSeedFastFirst =
      fastLoader != null && (seedChanged || tabSwitched || state.recommendedQueue.isEmpty())
    _uiState.update { st ->
      st.copy(
        queueVibeFilter = vibeFilter,
        isLoadingRecommendedQueue =
          if (tabSwitched || seedChanged || st.recommendedQueue.isEmpty()) true
          else st.isLoadingRecommendedQueue,
        recommendedQueue = if (tabSwitched || seedChanged) emptyList() else st.recommendedQueue,
        queueRecommendationReason =
          if (tabSwitched || seedChanged) "" else st.queueRecommendationReason,
      )
    }
    recommendedQueueJob =
      scope.launch {
        try {
          if (shouldSeedFastFirst && fastLoader != null) {
            val fastSnap = _uiState.value
            val fastExclude = buildSet {
              add(cur.slug)
              fastSnap.queue.forEach { add(it.slug) }
              fastSnap.playedHistory.forEach { add(it.slug) }
            }
            val (fastItems, fastReason) =
              runCatching { fastLoader.invoke(cur, fastExclude, vibeFilter) }
                .onFailure { err ->
                  android.util.Log.w("PlayerController", "Fast Up Next seed failed: ${err.message}")
                }
                .getOrDefault(emptyList<DiscourseEpisode>() to "")
            if (fastItems.isNotEmpty()) {
              _uiState.update { st ->
                if (st.currentEpisode?.slug != cur.slug || st.queueVibeFilter != vibeFilter) {
                  st
                } else {
                  val curQueueSlugs = st.queue.map { it.slug }.toHashSet()
                  val filteredFast =
                    fastItems
                      .filter { it.slug != cur.slug && it.slug !in curQueueSlugs }
                      .take(QueueShaper.MAX_UPCOMING_QUEUE_SIZE)
                  st.copy(
                    recommendedQueue = filteredFast,
                    queueRecommendationReason = fastReason.ifBlank { st.queueRecommendationReason },
                    isLoadingRecommendedQueue =
                      if (filteredFast.isNotEmpty()) false else st.isLoadingRecommendedQueue,
                  )
                }
              }
            }
          }

          val snap = _uiState.value
          val exclude = buildSet {
            add(cur.slug)
            snap.queue.forEach { add(it.slug) }
            snap.playedHistory.forEach { add(it.slug) }
          }
          val (items, reason) =
            runCatching { loader.invoke(cur, exclude, vibeFilter, nonce, false) }
              .onFailure { err ->
                android.util.Log.w(
                  "PlayerController",
                  "Live Up Next refresh failed: ${err.message}",
                )
              }
              .getOrDefault(emptyList<DiscourseEpisode>() to "")
          var gaplessNeedsRecSync = false
          _uiState.update { st ->
            if (st.currentEpisode?.slug != cur.slug || st.queueVibeFilter != vibeFilter) {
              st
            } else {
              val curQueueSlugs = st.queue.map { it.slug }.toHashSet()
              val filteredLive = items.filter { it.slug != cur.slug && it.slug !in curQueueSlugs }
              val merged =
                when {
                  filteredLive.isEmpty() -> st.recommendedQueue
                  !seedChanged && force && !tabSwitched ->
                    filteredLive.take(QueueShaper.MAX_UPCOMING_QUEUE_SIZE)
                  st.recommendedQueue.size >= 4 -> {
                    val anchored = st.recommendedQueue.take(3)
                    val anchoredSlugs = anchored.map { it.slug }.toHashSet()
                    (anchored +
                        filteredLive.filter { it.slug !in anchoredSlugs } +
                        st.recommendedQueue)
                      .distinctBy { it.slug }
                      .take(QueueShaper.MAX_UPCOMING_QUEUE_SIZE)
                  }
                  else -> filteredLive.take(QueueShaper.MAX_UPCOMING_QUEUE_SIZE)
                }
              val curIdx = st.queue.indexOfFirst { it.slug == cur.slug }
              gaplessNeedsRecSync =
                st.autoPlayRecommended &&
                  (curIdx < 0 || curIdx >= st.queue.lastIndex) &&
                  merged.isNotEmpty()
              st.copy(
                recommendedQueue = merged,
                queueRecommendationReason = reason.ifBlank { st.queueRecommendationReason },
                isLoadingRecommendedQueue = false,
              )
            }
          }
          if (gaplessNeedsRecSync) {
            syncGaplessNextTrack()
          }
          if (triggerBatchPrewarm && startupGate.canRunWaveC(playGeneration)) {
            val toWarm = _uiState.value.recommendedQueue.take(2)
            if (toWarm.isNotEmpty()) {
              prewarmEpisodesBatch(toWarm, maxCount = 2)
            }
          }
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          android.util.Log.w("PlayerController", "refreshRecommendedQueue error: ${e.message}")
          _uiState.update { it.copy(isLoadingRecommendedQueue = false) }
        }
      }
  }

  fun toggleRepeatMode() {
    _uiState.update { state ->
      val next =
        when (state.repeatMode) {
          QueueRepeatMode.OFF -> QueueRepeatMode.ALL
          QueueRepeatMode.ALL -> QueueRepeatMode.ONE
          QueueRepeatMode.ONE -> QueueRepeatMode.OFF
        }
      state.copy(repeatMode = next)
    }
    persistQueueSnapshot()
  }

  fun toggleAutoPlayRecommended() {
    val next = !_uiState.value.autoPlayRecommended
    prefs.continuousPlayEnabled = next
    _uiState.update { it.copy(autoPlayRecommended = next) }
    if (next && _uiState.value.recommendedQueue.isEmpty()) {
      refreshRecommendedQueue(force = true)
    }
  }

  fun moveQueueItem(fromIdx: Int, toIdx: Int) {
    _uiState.update { state ->
      val q = state.queue.toMutableList()
      if (fromIdx !in q.indices || toIdx !in q.indices) return@update state
      val item = q.removeAt(fromIdx)
      q.add(toIdx, item)
      state.copy(queue = q)
    }
    syncGaplessNextTrack()
    persistQueueSnapshot()
  }

  fun removeFromQueue(slug: String) {
    _uiState.update { state ->
      state.copy(
        queue = state.queue.filterNot { it.slug == slug },
        manualQueueSlugs = state.manualQueueSlugs - slug,
      )
    }
    syncGaplessNextTrack()
    persistQueueSnapshot()
  }

  fun shuffleQueueRemaining() {
    _uiState.update { state ->
      val cur = state.currentEpisode ?: return@update state
      val curIdx = state.queue.indexOfFirst { it.slug == cur.slug }
      val tail =
        if (curIdx >= 0 && curIdx < state.queue.lastIndex) state.queue.drop(curIdx + 1)
        else emptyList()
      if (tail.size < 2) {
        val nextShuffled = !state.isQueueShuffled
        val nextRec =
          if (state.recommendedQueue.size >= 2) {
            state.recommendedQueue.shuffled()
          } else {
            state.recommendedQueue
          }
        return@update state.copy(recommendedQueue = nextRec, isQueueShuffled = nextShuffled)
      }
      val savedOriginal = preShuffleQueue
      if (savedOriginal != null) {
        val origCurIdx = savedOriginal.indexOfFirst { it.slug == cur.slug }
        val restored =
          if (origCurIdx >= 0) {
            val existingSlugs = state.queue.map { it.slug }.toHashSet()
            val head = state.queue.take(curIdx + 1)
            val origTail = savedOriginal.drop(origCurIdx + 1).filter { it.slug in existingSlugs }
            val extras =
              state.queue.drop(curIdx + 1).filter { e -> origTail.none { it.slug == e.slug } }
            head + origTail + extras
          } else {
            state.queue
          }
        preShuffleQueue = null
        state.copy(queue = restored, isQueueShuffled = false)
      } else {
        preShuffleQueue = state.queue
        val head = state.queue.take(curIdx + 1)
        state.copy(
          queue = head + tail.shuffled(),
          recommendedQueue =
            if (state.recommendedQueue.size >= 2) state.recommendedQueue.shuffled()
            else state.recommendedQueue,
          isQueueShuffled = true,
        )
      }
    }
    syncGaplessNextTrack()
    persistQueueSnapshot()
  }

  fun reverseQueueRemaining() {
    preShuffleQueue = null
    _uiState.update { state ->
      val cur = state.currentEpisode ?: return@update state
      val curIdx = state.queue.indexOfFirst { it.slug == cur.slug }
      if (curIdx < 0 || curIdx >= state.queue.lastIndex) return@update state
      val head = state.queue.take(curIdx + 1)
      val tail = state.queue.drop(curIdx + 1).reversed()
      state.copy(queue = head + tail, isQueueShuffled = false)
    }
    syncGaplessNextTrack()
    persistQueueSnapshot()
  }

  fun clearQueueRemaining() {
    preShuffleQueue = null
    _uiState.update { state ->
      val cur =
        state.currentEpisode
          ?: return@update state.copy(
            queue = emptyList(),
            manualQueueSlugs = emptySet(),
            queueHasMore = false,
            isQueueShuffled = false,
          )
      state.copy(
        queue = listOf(cur),
        manualQueueSlugs = emptySet(),
        queueHasMore = false,
        isQueueShuffled = false,
      )
    }
    trimUpcomingMediaItems()
    persistQueueSnapshot()
  }

  fun clearQueueHistory() {
    _uiState.update { it.copy(playedHistory = emptyList()) }
  }

  private fun persistQueueSnapshot() {
    val state = _uiState.value
    val cur = state.currentEpisode
    val trimmedQueue =
      if (cur != null) {
        val curIdx = state.queue.indexOfFirst { it.slug == cur.slug }.coerceAtLeast(0)
        state.queue.drop(curIdx).take(15)
      } else {
        state.queue.take(15)
      }
    val slugsCsv = state.manualQueueSlugs.joinToString(",")
    val repeatName = state.repeatMode.name
    scope.launch(Dispatchers.Default) {
      runCatching {
        prefs.savedQueueJson = queueJson.encodeToString(trimmedQueue)
        prefs.savedManualQueueSlugsCsv = slugsCsv
        prefs.savedRepeatMode = repeatName
      }
      onCloudMutationTrigger?.invoke(
        com.oshostream.app.data.local.CloudSyncEngine.TYPE_PLAYER_SNAPSHOT,
        "global",
        false,
      )
    }
  }

  fun playNextInQueue() {
    val state = _uiState.value
    val cur = state.currentEpisode ?: return
    val q = state.queue
    val idx = q.indexOfFirst { it.slug == cur.slug }
    if (idx in 0 until q.lastIndex) {
      playEpisode(q[idx + 1], q, isExplicitPlay = false)
    } else if (
      state.queueHasMore && state.queueSourceSlug != null && onNeedMoreQueueTrigger != null
    ) {
      scope.launch {
        val (newEps, moreLeft) =
          runCatching { onNeedMoreQueueTrigger!!.invoke(state.queueSourceSlug) }
            .getOrDefault(emptyList<DiscourseEpisode>() to false)
        appendEpisodesToQueue(newEps, moreLeft)
        val updated = _uiState.value.queue
        val newIdx = updated.indexOfFirst { it.slug == cur.slug }
        if (newIdx in 0 until updated.lastIndex) {
          playEpisode(updated[newIdx + 1], updated, isExplicitPlay = false)
        } else {
          playNextRecommendedOrLoop(cur)
        }
      }
    } else {
      playNextRecommendedOrLoop(cur)
    }
  }

  fun playRecommendedEpisodeNow(episode: DiscourseEpisode, isExplicitPlay: Boolean = false) {
    val state = _uiState.value
    val cur = state.currentEpisode
    val manualKeep =
      if (cur != null) {
        state.queue.filter {
          it.slug != episode.slug && it.slug != cur.slug && it.slug in state.manualQueueSlugs
        }
      } else emptyList()
    val remainingRecs = state.recommendedQueue.filterNot { it.slug == episode.slug }
    _uiState.update {
      it.copy(
        recommendedQueue = remainingRecs,
        manualQueueSlugs = it.manualQueueSlugs - episode.slug,
      )
    }
    playEpisode(
      episode = episode,
      queue =
        (listOf(episode) + manualKeep)
          .distinctBy { it.slug }
          .take(QueueShaper.MAX_TOTAL_QUEUE_SIZE),
      sourceSlug = null,
      hasMoreInSource = false,
      isExplicitPlay = isExplicitPlay,
    )
  }

  private fun playNextRecommendedOrLoop(cur: DiscourseEpisode) {
    val state = _uiState.value
    if (state.repeatMode == QueueRepeatMode.ALL && state.queue.size > 1) {
      playEpisode(state.queue.first(), state.queue, isExplicitPlay = false)
      return
    }
    val nextRec = state.recommendedQueue.firstOrNull { it.slug != cur.slug }
    if (nextRec != null) {
      playRecommendedEpisodeNow(nextRec, isExplicitPlay = false)
    } else if (state.autoPlayRecommended) {
      onContinuousRadioTrigger?.invoke(cur)
    }
  }

  fun playPreviousInQueue() {
    val cur = _uiState.value.currentEpisode ?: return
    if (currentPositionMs > 5000L) {
      seekTo(0L)
      return
    }
    val state = _uiState.value
    val q = state.queue
    val idx = q.indexOfFirst { it.slug == cur.slug }
    if (idx > 0) {
      playEpisode(q[idx - 1], q, isExplicitPlay = false)
    } else {
      val prevHistoryEp = state.playedHistory.firstOrNull { it.slug != cur.slug }
      if (prevHistoryEp != null) {
        playEpisode(
          prevHistoryEp,
          listOf(prevHistoryEp) + q.take(QueueShaper.MAX_UPCOMING_QUEUE_SIZE),
          isExplicitPlay = false,
        )
      }
    }
  }

  fun setSleepTimerMinutes(minutes: Int?) {
    sleepTimerJob?.cancel()
    shakeWindowJob?.cancel()
    volumeRampJob?.cancel()
    isFadingToPause = false
    unregisterShakeSensor()
    controller?.volume = 1.0f
    if (minutes == null || minutes <= 0) {
      _uiState.update {
        it.copy(
          sleepTimerRemainingMs = null,
          sleepAtEndOfEpisode = false,
          sleepAtEndOfChapter = false,
          shakeExtendArmed = false,
        )
      }
      _playbackTicks.update { it.copy(sleepTimerRemainingMs = null) }
      return
    }
    val totalMs = minutes * 60_000L
    _uiState.update {
      it.copy(
        sleepTimerRemainingMs = totalMs,
        sleepAtEndOfEpisode = false,
        sleepAtEndOfChapter = false,
        shakeExtendArmed = false,
      )
    }
    _playbackTicks.update { it.copy(sleepTimerRemainingMs = totalMs) }
    sleepTimerJob =
      scope.launch {
        var remaining = totalMs
        while (remaining > 0 && isActive) {
          delay(500L)
          remaining -= 500L
          _playbackTicks.update { it.copy(sleepTimerRemainingMs = remaining.coerceAtLeast(0L)) }
          if (remaining <= 30_000L && prefs.shakeToExtendSleepEnabled) {
            armShakeToExtend()
          }
          val fadeMs = (prefs.sleepFadeOutSeconds * 1000L).coerceAtLeast(1000L)
          if (remaining in 1L..fadeMs) {
            val vol = (remaining / fadeMs.toFloat()).coerceIn(0.04f, 1.0f)
            controller?.volume = vol
          }
        }
        if (isActive) {
          completeSleepTimer()
        }
      }
  }

  fun setSleepAtEndOfChapter() {
    val pos = currentPositionMs
    val nextChap = _uiState.value.chapters.firstOrNull { it.startPositionMs > pos + 1500L }
    if (nextChap == null) {
      setSleepAtEndOfEpisode(true)
      return
    }
    sleepTimerJob?.cancel()
    shakeWindowJob?.cancel()
    volumeRampJob?.cancel()
    isFadingToPause = false
    unregisterShakeSensor()
    controller?.volume = 1.0f

    val targetPosMs = nextChap.startPositionMs
    val initRemaining = (targetPosMs - pos).coerceAtLeast(1000L)
    _uiState.update {
      it.copy(
        sleepTimerRemainingMs = initRemaining,
        sleepAtEndOfEpisode = false,
        sleepAtEndOfChapter = true,
        shakeExtendArmed = false,
      )
    }
    _playbackTicks.update { it.copy(sleepTimerRemainingMs = initRemaining) }
    sleepTimerJob =
      scope.launch {
        while (isActive) {
          delay(350L)
          val cur = controller?.currentPosition ?: currentPositionMs
          val remMediaMs = (targetPosMs - cur).coerceAtLeast(0L)
          val spd = (_uiState.value.playbackSpeed).coerceAtLeast(0.5f)
          val remWallMs = (remMediaMs / spd).toLong()
          _playbackTicks.update { it.copy(sleepTimerRemainingMs = remWallMs) }
          if (remWallMs <= 30_000L && prefs.shakeToExtendSleepEnabled) {
            armShakeToExtend()
          }
          val fadeMs = (prefs.sleepFadeOutSeconds * 1000L).coerceAtLeast(1000L)
          if (remWallMs in 1L..fadeMs) {
            controller?.volume = (remWallMs / fadeMs.toFloat()).coerceIn(0.04f, 1.0f)
          }
          if (remMediaMs <= 300L) break
        }
        if (isActive) {
          _uiState.update { it.copy(sleepAtEndOfChapter = false) }
          completeSleepTimer()
        }
      }
  }

  private fun completeSleepTimer() {
    controller?.pause()
    controller?.volume = 1.0f
    saveCurrentProgress()
    if (prefs.sleepChimeEnabled) {
      playSoftMeditationChime()
    }
    _uiState.update { it.copy(sleepTimerRemainingMs = null, sleepAtEndOfChapter = false) }
    _playbackTicks.update { it.copy(sleepTimerRemainingMs = null) }
    if (prefs.shakeToExtendSleepEnabled) {
      shakeWindowJob =
        scope.launch {
          delay(45_000L)
          unregisterShakeSensor()
          _uiState.update { it.copy(shakeExtendArmed = false) }
        }
    }
  }

  private fun armShakeToExtend() {
    if (_uiState.value.shakeExtendArmed) return
    val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
    val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
    sensorManager = sm
    _uiState.update { it.copy(shakeExtendArmed = true) }

    val listener =
      object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
          val x = event.values[0]
          val y = event.values[1]
          val z = event.values[2]
          val mag = sqrt(x * x + y * y + z * z)
          val now = System.currentTimeMillis()
          if (mag > 14.5f && now - lastShakeTimeMs > 2500L) {
            lastShakeTimeMs = now
            extendSleepAfterShake()
          }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
      }
    shakeListener = listener
    sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
  }

  private fun extendSleepAfterShake() {
    scope.launch {
      setSleepTimerMinutes(15)
      val mc = controller
      if (mc != null && !mc.isPlaying) {
        mc.volume = 1.0f
        mc.play()
      }
    }
  }

  private fun unregisterShakeSensor() {
    shakeListener?.let { sensorManager?.unregisterListener(it) }
    shakeListener = null
  }

  private fun playSoftMeditationChime() {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    if (
      am?.mode == AudioManager.MODE_IN_CALL ||
        am?.mode == AudioManager.MODE_IN_COMMUNICATION ||
        am?.isMusicActive == true
    ) {
      return
    }
    scope.launch(Dispatchers.IO) {
      runCatching {
        val sampleRate = 22050
        val durationSec = 1.6
        val numSamples = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
          val t = i.toDouble() / sampleRate
          val env = exp(-2.8 * t) * (1.0 - exp(-40.0 * t))
          val wave = 0.65 * sin(2.0 * PI * 432.0 * t) + 0.35 * sin(2.0 * PI * 864.0 * t)
          pcm[i] = (wave * env * 0.22 * Short.MAX_VALUE).toInt().toShort()
        }
        val track =
          AudioTrack.Builder()
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            )
            .setAudioFormat(
              AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        delay(1700L)
        track.release()
      }
    }
  }

  fun setSleepAtEndOfEpisode(enabled: Boolean) {
    sleepTimerJob?.cancel()
    volumeRampJob?.cancel()
    isFadingToPause = false
    unregisterShakeSensor()
    controller?.volume = 1.0f
    _uiState.update {
      it.copy(
        sleepTimerRemainingMs = null,
        sleepAtEndOfEpisode = enabled,
        sleepAtEndOfChapter = false,
        shakeExtendArmed = false,
      )
    }
    _playbackTicks.update { it.copy(sleepTimerRemainingMs = null) }
    if (enabled) {
      trimUpcomingMediaItems()
    } else {
      val state = _uiState.value
      state.currentEpisode?.let { prefetchNextInQueue(it, state.queue) }
    }
  }

  fun addBookmark(
    note: String,
    overridePositionMs: Long? = null,
    overrideEpisode: DiscourseEpisode? = null,
  ) {
    val ep = overrideEpisode ?: _uiState.value.currentEpisode ?: return
    val pos = overridePositionMs ?: currentPositionMs
    scope.launch(Dispatchers.IO) {
      dao.insertBookmark(
        BookmarkEntity(
          episodeSlug = ep.slug,
          episodeTitle = ep.title,
          seriesTitle = ep.seriesTitle,
          timestampMs = pos,
          note = note.ifBlank { "Bookmark" },
        )
      )
      onCloudMutationTrigger?.invoke(
        com.oshostream.app.data.local.CloudSyncEngine.TYPE_BOOKMARK,
        com.oshostream.app.data.local.CloudSyncEngine.bookmarkKey(ep.slug, pos),
        false,
      )
    }
  }

  fun deleteBookmark(id: Long) {
    scope.launch(Dispatchers.IO) {
      val target = dao.getAllBookmarksList().firstOrNull { it.id == id }
      dao.deleteBookmark(id)
      if (target != null) {
        onCloudMutationTrigger?.invoke(
          com.oshostream.app.data.local.CloudSyncEngine.TYPE_BOOKMARK,
          com.oshostream.app.data.local.CloudSyncEngine.bookmarkKey(
            target.episodeSlug,
            target.timestampMs,
          ),
          true,
        )
      }
    }
  }

  private fun markEpisodeCompleted(ep: DiscourseEpisode) {
    recordListeningDelta(completed = true)
    scope.launch(Dispatchers.IO) {
      val curHourBucket =
        RecommendationScoringBrain.bucketForHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
      dao.upsertProgress(
        PlaybackProgressEntity(
          episodeSlug = ep.slug,
          seriesSlug = ep.seriesSlug,
          seriesTitle = ep.seriesTitle,
          episodeTitle = ep.title,
          imageUrl = ep.imageUrl,
          audioUrl = ep.audioUrl,
          positionMs = currentDurationMs,
          durationMs = currentDurationMs,
          playbackSpeed = _uiState.value.playbackSpeed,
          isCompleted = true,
          sourcePlaylistSlug =
            _uiState.value.queueSourceSlug?.takeIf { it.isNotBlank() }
              ?: prefs.lastActiveSourcePlaylistSlug.ifBlank { ep.seriesSlug },
          sourcePlaylistTitle = prefs.lastActiveSourcePlaylistTitle.ifBlank { ep.seriesTitle },
          lastHourBucket = curHourBucket,
        )
      )
      onCloudMutationTrigger?.invoke(
        com.oshostream.app.data.local.CloudSyncEngine.TYPE_PROGRESS,
        ep.slug,
        false,
      )
      if (prefs.autoCleanupCompletedDownloads) {
        onAutoCleanupTrigger?.invoke(ep.slug)
      }
    }
  }

  private fun onEpisodeEnded() {
    val ep = _uiState.value.currentEpisode ?: return
    markEpisodeCompleted(ep)
    val state = _uiState.value
    if (state.sleepAtEndOfEpisode) {
      _uiState.update { it.copy(sleepAtEndOfEpisode = false, isPlaying = false) }
    } else if (state.repeatMode == QueueRepeatMode.ONE) {
      seekTo(0L)
      controller?.play()
    } else {
      val q = state.queue
      val idx = q.indexOfFirst { it.slug == ep.slug }
      if (idx in 0 until q.lastIndex) {
        playEpisode(q[idx + 1], q, isExplicitPlay = false)
      } else if (
        state.queueHasMore && state.queueSourceSlug != null && onNeedMoreQueueTrigger != null
      ) {
        scope.launch {
          val (newEps, moreLeft) =
            runCatching { onNeedMoreQueueTrigger!!.invoke(state.queueSourceSlug) }
              .getOrDefault(emptyList<DiscourseEpisode>() to false)
          appendEpisodesToQueue(newEps, moreLeft)
          val updated = _uiState.value.queue
          val newIdx = updated.indexOfFirst { it.slug == ep.slug }
          if (newIdx in 0 until updated.lastIndex) {
            playEpisode(updated[newIdx + 1], updated, isExplicitPlay = false)
          } else if (state.repeatMode == QueueRepeatMode.ALL && updated.isNotEmpty()) {
            playEpisode(updated.first(), updated, isExplicitPlay = false)
          } else if (state.autoPlayRecommended) {
            playNextRecommendedOrLoop(ep)
          }
        }
      } else if (state.repeatMode == QueueRepeatMode.ALL && q.isNotEmpty()) {
        playEpisode(q.first(), q, isExplicitPlay = false)
      } else if (state.autoPlayRecommended) {
        playNextRecommendedOrLoop(ep)
      }
    }
  }

  private fun resolveCreatorKeyForTelemetry(ep: DiscourseEpisode): String {
    val raw =
      when {
        ep.seriesSlug.startsWith("ytch:") -> ep.seriesSlug.removePrefix("ytch:")
        ep.language.startsWith("@") || ep.language.startsWith("UC") -> ep.language
        ep.seriesSlug.isNotBlank() && !ep.seriesSlug.startsWith("ytv:") -> ep.seriesSlug
        ep.seriesTitle.isNotBlank() -> ep.seriesTitle
        else -> ep.slug
      }
    return raw.lowercase().trim()
  }

  private fun recordListeningDelta(completed: Boolean, overrideEpisode: DiscourseEpisode? = null) {
    val state = _uiState.value
    val ep = overrideEpisode ?: state.currentEpisode ?: return
    val curPos = currentPositionMs
    val curDur = currentDurationMs
    val posDelta = (curPos - sessionStartPositionMs).coerceAtLeast(0L)
    val wallDelta =
      if (episodeSessionStartWallMs > 0L) {
        (System.currentTimeMillis() - episodeSessionStartWallMs).coerceAtLeast(0L)
      } else posDelta
    val effectiveListenedMs = if (posDelta > 0L) posDelta else wallDelta.coerceAtMost(20_000L)
    val isSwitchSkip = overrideEpisode != null && !completed
    if (!completed && !isSwitchSkip && effectiveListenedMs < 1_500L) return

    val signalType =
      when {
        completed -> "COMPLETE"
        isSwitchSkip && effectiveListenedMs < 10_000L -> "SKIP_INSTANT"
        isSwitchSkip && effectiveListenedMs < 45_000L -> "SKIP_EARLY"
        sessionForwardJumpCount >= 3 && effectiveListenedMs < 180_000L -> "IMPATIENT_SEEK"
        sessionRewindCount > 0 && effectiveListenedMs >= 30_000L -> "REPLAY_MOMENT"
        else -> "PLAY"
      }
    val rewinds = sessionRewindCount
    val forwardJumps = sessionForwardJumpCount
    val speed = state.playbackSpeed
    val isVideo = state.isVideoMode
    val route = state.activeRouteKey
    val bitrateKbps = (activeTrackByEpisode[ep.slug]?.bitrateBps ?: 0) / 1000
    val creatorKey = resolveCreatorKeyForTelemetry(ep)

    sessionStartPositionMs = curPos
    episodeSessionStartWallMs = System.currentTimeMillis()
    sessionRewindCount = 0
    sessionForwardJumpCount = 0

    if (signalType == "SKIP_INSTANT" || signalType == "SKIP_EARLY") {
      consecutiveQueueSkips++
      if (consecutiveQueueSkips >= 2) {
        consecutiveQueueSkips = 0
        refreshRecommendedQueue(vibeFilter = state.queueVibeFilter, force = true)
      }
    } else if (completed || signalType == "REPLAY_MOMENT" || effectiveListenedMs >= 90_000L) {
      consecutiveQueueSkips = 0
    }

    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val recordedAtMs = System.currentTimeMillis()
    scope.launch(Dispatchers.IO) {
      dao.insertListeningEvent(
        ListeningEventEntity(
          episodeSlug = ep.slug,
          seriesSlug = ep.seriesSlug,
          language = ep.language,
          hourOfDay = hour,
          durationMs = curDur,
          listenedMs = effectiveListenedMs,
          completed = completed,
          recordedAt = recordedAtMs,
          signalType = signalType,
          playbackSpeed = speed,
          isVideoMode = isVideo,
          outputRoute = route,
          rewindCount = rewinds,
          forwardJumpCount = forwardJumps,
          creatorKey = creatorKey,
        )
      )
      onCloudMutationTrigger?.invoke(
        com.oshostream.app.data.local.CloudSyncEngine.TYPE_EVENT,
        com.oshostream.app.data.local.CloudSyncEngine.eventUid(recordedAtMs, ep.slug),
        false,
      )
      if (bitrateKbps > 0) {
        val qualityScore = (bitrateKbps / 160f).coerceIn(0.25f, 1.0f)
        runCatching { dao.updateEpisodeAudioQuality(ep.slug, bitrateKbps, qualityScore) }
      }
      runCatching {
        com.oshostream.app.data.local.SelfLearningBanditEngine.applyPlaybackSignal(
          dao = dao,
          creatorKey = creatorKey.ifBlank { ep.seriesSlug.removePrefix("ytch:") },
          primaryGenreId = ep.primaryGenreId,
          titleText = "${ep.title} ${ep.seriesTitle}",
          listenedMs = effectiveListenedMs,
          durationMs = curDur,
          completed = completed,
          isVideoMode = isVideo,
          signalType = signalType,
          nowMs = recordedAtMs,
        )
      }
      if (completed || effectiveListenedMs >= 120_000L || curPos >= 120_000L) {
        dao.markImpressionEngaged(ep.slug)
        dao.markImpressionEngaged(ep.seriesSlug)
        prefs.markRecommendationsDirty()
      } else if (effectiveListenedMs < 45_000L || signalType == "SKIP_INSTANT") {
        prefs.markRecommendationsDirty()
      }
    }
  }

  private fun currentAbrNetworkClass(): AdaptiveAbrPolicy.NetworkClass {
    if (shouldUseDataSaver()) return AdaptiveAbrPolicy.NetworkClass.DATA_SAVER
    return if (isWifiConnected()) AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED
    else AdaptiveAbrPolicy.NetworkClass.CELLULAR_FAST
  }

  private fun currentAbrEstimateBps(netClass: AdaptiveAbrPolicy.NetworkClass): Long =
    AdaptiveAbrPolicy.estimateInitialBitrateBps(
      networkClass = netClass,
      persistedEmaBps =
        if (netClass == AdaptiveAbrPolicy.NetworkClass.WIFI_UNMETERED) {
          prefs.lastWifiBandwidthBps
        } else {
          prefs.lastCellularBandwidthBps
        },
    )

  private fun selectPreferredPrewarmVideo(tracks: List<VideoTrackOption>): VideoTrackOption? {
    val netClass = currentAbrNetworkClass()
    val estBps = currentAbrEstimateBps(netClass)
    return AdaptiveAbrPolicy.selectStartupPrewarmTrack(
      videoTracks = tracks,
      networkClass = netClass,
      estimatedBitrateBps = estBps,
      userCapHeight = _uiState.value.selectedVideoMaxHeight,
    )
  }

  private fun effectiveVideoMaxHeight(requestedCap: Int): Int {
    if (requestedCap > 0) return requestedCap
    val dm = context.resources.displayMetrics
    val shortSidePx = minOf(dm.widthPixels, dm.heightPixels)
    return AdaptiveAbrPolicy.computeAutoMaxVideoHeight(currentAbrNetworkClass(), shortSidePx)
  }

  private fun sendVideoModeCommand(
    enabled: Boolean,
    maxHeight: Int,
    qualityOnly: Boolean = false,
    reopenOffload: Boolean = true,
    pinExact: Boolean = _uiState.value.selectedVideoMaxHeight > 0,
  ) {
    val mc = controller ?: return
    val cmdName =
      if (qualityOnly) OshoPlaybackService.CMD_SET_VIDEO_QUALITY
      else OshoPlaybackService.CMD_SET_VIDEO_MODE
    val args =
      Bundle().apply {
        putBoolean(OshoPlaybackService.ARG_ENABLED, enabled)
        putInt(OshoPlaybackService.ARG_VIDEO_HEIGHT, maxHeight)
        putBoolean(OshoPlaybackService.ARG_REOPEN_OFFLOAD, reopenOffload)
        putBoolean(OshoPlaybackService.ARG_PIN_EXACT_VIDEO, pinExact)
        _uiState.value.currentEpisode?.slug?.takeIf { it.isNotBlank() }?.let {
          putString(OshoPlaybackService.ARG_MEDIA_ID, it)
        }
      }
    videoModeCmdJob?.cancel()
    videoModeCmdJob =
      scope.launch {
        runCatching {
          val res = mc.sendCustomCommand(SessionCommand(cmdName, Bundle.EMPTY), args).await()
          applyServiceTelemetry(res.extras)
        }
      }
  }

  private suspend fun applyVideoModeCommandSync(
    enabled: Boolean,
    maxHeight: Int,
    reopenOffload: Boolean = false,
    pinExact: Boolean = _uiState.value.selectedVideoMaxHeight > 0,
  ) {
    val mc = controller ?: return
    val args =
      Bundle().apply {
        putBoolean(OshoPlaybackService.ARG_ENABLED, enabled)
        putInt(OshoPlaybackService.ARG_VIDEO_HEIGHT, maxHeight)
        putBoolean(OshoPlaybackService.ARG_REOPEN_OFFLOAD, reopenOffload)
        putBoolean(OshoPlaybackService.ARG_PIN_EXACT_VIDEO, pinExact)
        _uiState.value.currentEpisode?.slug?.takeIf { it.isNotBlank() }?.let {
          putString(OshoPlaybackService.ARG_MEDIA_ID, it)
        }
      }
    runCatching {
      val res =
        mc
          .sendCustomCommand(
            SessionCommand(OshoPlaybackService.CMD_SET_VIDEO_MODE, Bundle.EMPTY),
            args,
          )
          .await()
      applyServiceTelemetry(res.extras)
    }
  }

  private suspend fun probeStreamRangePlayable(
    streamUrl: String,
    offsetBytes: Long,
  ): Boolean =
    withContext(Dispatchers.IO) {
      if (streamUrl.isBlank()) return@withContext false
      val parsedUri = Uri.parse(streamUrl)
      val clen = parsedUri.getQueryParameter("clen")?.toLongOrNull()
      val clampedOffset =
        if (clen != null && clen > 2048L) offsetBytes.coerceAtMost(clen - 2048L) else offsetBytes
      val start = clampedOffset.coerceAtLeast(0L)
      val end = start + 1023L
      val ua = ExoCacheProvider.userAgentForStreamUrl(streamUrl)
      val cParam = Regex("""(?:[?&])c=([^&#]+)""", RegexOption.IGNORE_CASE)
        .find(streamUrl)
        ?.groupValues
        ?.getOrNull(1)
        ?.uppercase()
      val reqBuilder =
        okhttp3.Request.Builder()
          .url(streamUrl)
          .header("User-Agent", ua)
          .header("Range", "bytes=$start-$end")
      if (cParam == "WEB" || cParam == "MWEB" || cParam == "WEB_REMIX" || cParam == "WEB_EMBEDDED_PLAYER") {
        reqBuilder.header("Origin", "https://www.youtube.com").header("Referer", "https://www.youtube.com/")
      }
      runCatching {
          val probeClient =
            client.httpClient
              .newBuilder()
              .connectTimeout(2500, TimeUnit.MILLISECONDS)
              .readTimeout(2500, TimeUnit.MILLISECONDS)
              .callTimeout(3000, TimeUnit.MILLISECONDS)
              .build()
          probeClient.newCall(reqBuilder.build()).execute().use { resp ->
            resp.code == 200 || resp.code == 206 || resp.code == 416
          }
        }
        .getOrDefault(false)
    }

  @OptIn(UnstableApi::class)
  fun setVideoModeEnabled(enabled: Boolean) {
    val ep = _uiState.value.currentEpisode ?: return
    if (!isYouTubeEpisode(ep) && enabled) return
    videoSwitchJob?.cancel()
    videoModeCmdJob?.cancel()
    userWantsVideoMode = enabled
    prefs.preferVideoMode = enabled
    val effectiveCap = effectiveVideoMaxHeight(_uiState.value.selectedVideoMaxHeight)

    if (!enabled) {
      _uiState.update { it.copy(isVideoMode = false, activeVideoResolutionHeight = 0) }
      sendVideoModeCommand(enabled = false, maxHeight = effectiveCap, reopenOffload = false)
      return
    }

    val existingAudioUrl = activeTrackByEpisode[ep.slug]?.streamUrl ?: streamUrlByEpisode[ep.slug].orEmpty()
    val existingVideoList = videoTracksByEpisode[ep.slug].orEmpty()
    val existingVideoUrl = existingVideoList.firstOrNull()?.streamUrl
    val existingVideoExpSec =
      existingVideoUrl?.let { u ->
        runCatching { Uri.parse(u).getQueryParameter("expire")?.toLongOrNull() }.getOrNull()
      }
    val videoUrlNearExpiry =
      existingVideoExpSec != null &&
        (System.currentTimeMillis() / 1000L) >= existingVideoExpSec - 180L
    val hasPoTokenRestrictedCachedUrl =
      YouTubeStreamResolver.isPoTokenGatedClientUrl(existingAudioUrl) ||
        existingVideoList.any { YouTubeStreamResolver.isPoTokenGatedClientUrl(it.streamUrl) }
    // Fast zero-reload path: whenever dual-MPD / MergingMediaSource is already loaded for this
    // episode (even if ExoPlayer is still finishing MPD manifest parse), simply toggle the video
    // track without tearing down AudioTrack or running blocking HTTP probes!
    if (
      !videoUrlNearExpiry &&
        !hasPoTokenRestrictedCachedUrl &&
        dualMpdLoadedSlugs.contains(ep.slug)
    ) {
      _uiState.update { it.copy(isVideoMode = true) }
      sendVideoModeCommand(enabled = true, maxHeight = effectiveCap, reopenOffload = false)
      return
    }
    dualMpdLoadedSlugs.remove(ep.slug)

    // Do not optimistically flip isVideoMode before a video track is confirmed ready
    // (prevents premature requestedOrientation changes in MainActivity).
    _uiState.update { it.copy(isBuffering = false) }
    if (controller?.isPlaying != true) {
      scheduleDelayedBuffering(250L)
    }
    videoSwitchJob =
      scope.launch {
        try {
          // Offline muxed MP4 takes priority (zero network bytes on airplane/offline playback)
          val dlEntity = withContext(Dispatchers.IO) { dao.getDownload(ep.slug) }
          if (_uiState.value.currentEpisode?.slug != ep.slug) return@launch
          val offlineVidFile = dlEntity?.localVideoPath?.let { File(it) }?.takeIf { it.exists() }
          if (offlineVidFile != null) {
            val mc = controller ?: return@launch
            val mcMatchesEp = mc.currentMediaItem?.mediaId == ep.slug
            val mcPos = if (mcMatchesEp) mc.currentPosition.coerceAtLeast(0L) else 0L
            val resumePos = maxOf(mcPos, currentPositionMs)
            val wasPlaying = mc.playWhenReady || mc.isPlaying || _uiState.value.isPlaying
            val meta =
              (if (mcMatchesEp) mc.currentMediaItem?.mediaMetadata else null)
                ?: MediaMetadata.Builder().setTitle(ep.title).setArtist(ep.seriesTitle).build()
            val localVidItem =
              MediaItem.Builder()
                .setMediaId(ep.slug)
                .setMediaMetadata(meta)
                .setUri(Uri.fromFile(offlineVidFile))
                .build()
            applyVideoModeCommandSync(
              enabled = true,
              maxHeight = effectiveCap,
              reopenOffload = false,
            )
            mc.setMediaItem(localVidItem, resumePos)
            mc.prepare()
            mc.playWhenReady = wasPlaying
            if (wasPlaying) mc.play() else mc.pause()
            _uiState.update {
              it.copy(
                isVideoMode = true,
                isPlaying = wasPlaying,
                isBuffering = false,
                hasOfflineVideo = true,
              )
            }
            return@launch
          }

          val ytRef = ep.audioUrl.ifBlank { ep.slug }
          val cachedVid =
            if (videoUrlNearExpiry || hasPoTokenRestrictedCachedUrl) null
            else videoTracksByEpisode[ep.slug]?.takeIf { it.isNotEmpty() }
          var vidTracks = cachedVid.orEmpty()
          var audioTrack =
            if (videoUrlNearExpiry || hasPoTokenRestrictedCachedUrl) null
            else activeTrackByEpisode[ep.slug]
          if (
            vidTracks.isEmpty() ||
              audioTrack == null ||
              YouTubeStreamResolver.isPoTokenGatedClientUrl(audioTrack.streamUrl) ||
              vidTracks.any { YouTubeStreamResolver.isPoTokenGatedClientUrl(it.streamUrl) }
          ) {
            val freshBundle =
              withContext(Dispatchers.IO) {
                if (videoUrlNearExpiry || hasPoTokenRestrictedCachedUrl) {
                  youtubeClient.resolveFreshPlaybackBundle(
                    videoIdOrSlug = ytRef,
                    dataSaver = shouldUseDataSaver(),
                    preferredTrackKey = activeTrackByEpisode[ep.slug]?.trackKey,
                    preferWebCipher = true,
                  )
                } else {
                  youtubeClient.resolvePlaybackBundleHedged(
                    videoIdOrSlug = ytRef,
                    dataSaver = shouldUseDataSaver(),
                    preferredTrackKey = activeTrackByEpisode[ep.slug]?.trackKey,
                    forceRefresh = false,
                  )
                }
              }
            if (_uiState.value.currentEpisode?.slug != ep.slug) return@launch
            if (freshBundle.videoTracks.isNotEmpty()) {
              vidTracks = freshBundle.videoTracks
            }
            if (freshBundle.audioTrack != null) {
              audioTrack = freshBundle.audioTrack
            }
          }

          // Only probe range playability when URLs are near expiry or PoToken-gated — otherwise
          // skip the 2x 3s blocking round-trips and let ExoPlayer's fastFailoverPolicy recover
          // any unexpected 403/404 in <150ms.
          if ((videoUrlNearExpiry || hasPoTokenRestrictedCachedUrl) && audioTrack != null) {
            val probePosMs = maxOf(controller?.currentPosition ?: 0L, currentPositionMs)
            val probeVidCandidate =
              vidTracks.firstOrNull { effectiveCap == 0 || it.height <= effectiveCap }
                ?: vidTracks.firstOrNull()
            val probeAudCandidate = audioTrack
            val probeOffsetV =
              if (probePosMs > 5_000L && probeVidCandidate != null) {
                ((probePosMs / 1000L) * (probeVidCandidate.bitrateBps / 8L)).coerceAtLeast(1024L)
              } else 0L
            val probeOffsetA =
              if (probePosMs > 5_000L && probeAudCandidate != null) {
                ((probePosMs / 1000L) * (probeAudCandidate.bitrateBps / 8L)).coerceAtLeast(1024L)
              } else 0L
            val probeOk =
              if (probeVidCandidate != null && probeAudCandidate != null) {
                coroutineScope {
                  val vidOkDeferred = async {
                    probeStreamRangePlayable(probeVidCandidate.streamUrl, probeOffsetV)
                  }
                  val audOkDeferred = async {
                    probeStreamRangePlayable(probeAudCandidate.streamUrl, probeOffsetA)
                  }
                  vidOkDeferred.await() && audOkDeferred.await()
                }
              } else false

            if (!probeOk) {
              val forcedBundle =
                withContext(Dispatchers.IO) {
                  youtubeClient.resolveFreshPlaybackBundle(
                    videoIdOrSlug = ytRef,
                    dataSaver = shouldUseDataSaver(),
                    preferredTrackKey = audioTrack?.trackKey,
                    preferWebCipher = true,
                  )
                }
              if (_uiState.value.currentEpisode?.slug != ep.slug) return@launch
              if (forcedBundle.videoTracks.isNotEmpty()) vidTracks = forcedBundle.videoTracks
              if (forcedBundle.audioTrack != null) audioTrack = forcedBundle.audioTrack
            }
          }

          if (audioTrack != null) {
            activeTrackByEpisode[ep.slug] = audioTrack
            streamUrlByEpisode[ep.slug] = audioTrack.streamUrl
          }
          if (vidTracks.isNotEmpty()) {
            videoTracksByEpisode[ep.slug] = vidTracks
            vidTracks.forEach {
              ExoCacheProvider.registerUncachedVideoUrl(it.streamUrl)
              ExoCacheProvider.registerVideoEpisodeKey(it.streamUrl, ep.slug)
            }
          }
          val ytId =
            ep.slug
              .removePrefix("ytv_t:")
              .removePrefix("ytv_orig:")
              .removePrefix("ytv:")
              .removePrefix("ytc_ep:")
              .substringBefore(":")
          val resolvedCacheKey =
            audioTrack?.let {
              val cKey = cacheKeyByEpisode[ep.slug] ?: "ytv_t:$ytId:${it.trackKey}"
              cacheKeyByEpisode[ep.slug] = cKey
              ExoCacheProvider.registerAudioAbrCacheKeys(cKey, it)
              cKey
            } ?: cacheKeyByEpisode[ep.slug]
          val effDur =
            (audioTrack?.durationMs ?: 0L).takeIf { it > 0L }
              ?: ep.durationMs.takeIf { it > 0L }
              ?: currentDurationMs
          val hasMixedContainer =
            audioTrack != null &&
              vidTracks.isNotEmpty() &&
              ((audioTrack.mimeType == "audio/webm") !=
                vidTracks.any { it.mimeType == "video/webm" })
          val sepVideoUri =
            if (audioTrack != null && vidTracks.isNotEmpty() && hasMixedContainer) {
              DashManifestBuilder.buildVideoDataUri(vidTracks, effDur)
            } else null
          val dualXml =
            if (audioTrack != null && vidTracks.isNotEmpty() && !hasMixedContainer) {
              DashManifestBuilder.buildDualAudioVideoMpdXml(audioTrack, vidTracks, effDur)?.takeIf {
                it.contains("""contentType="video"""")
              }
            } else null
          val dualUri =
            dualXml?.let { Uri.parse(DashManifestBuilder.encodeHierarchicalMpdUriString(it)) }
          val muxedFallbackUrl =
            if (dualUri == null && sepVideoUri == null && audioTrack != null) {
              youtubeClient.resolveMuxedVideoStreamUrl(ytRef)?.also {
                ExoCacheProvider.registerUncachedVideoUrl(it)
                ExoCacheProvider.registerVideoEpisodeKey(it, ep.slug)
              }
            } else null
          if (_uiState.value.currentEpisode?.slug != ep.slug) return@launch

          if (dualUri == null && sepVideoUri == null && muxedFallbackUrl.isNullOrBlank()) {
            userWantsVideoMode = false
            prefs.preferVideoMode = false
            _uiState.update {
              it.copy(
                isVideoMode = false,
                isBuffering = false,
                hasVideoStreams = false,
              )
            }
            return@launch
          }

          val mc = controller ?: return@launch
          val mcMatchesEp = mc.currentMediaItem?.mediaId == ep.slug
          val mcPos = if (mcMatchesEp) mc.currentPosition.coerceAtLeast(0L) else 0L
          val resumePos =
            maxOf(mcPos, currentPositionMs).let { raw ->
              if (effDur > 0L && raw >= effDur) 0L else raw
            }
          val wasPlaying = mc.playWhenReady || mc.isPlaying || _uiState.value.isPlaying
          val meta =
            (if (mcMatchesEp) mc.currentMediaItem?.mediaMetadata else null)
              ?: MediaMetadata.Builder().setTitle(ep.title).setArtist(ep.seriesTitle).build()
          val baseCleanExtras =
            Bundle(meta.extras ?: Bundle.EMPTY).apply {
              remove(OshoPlaybackService.EXTRA_SEPARATE_VIDEO_MPD_URI)
              remove(OshoPlaybackService.EXTRA_MUXED_VIDEO_FALLBACK_URL)
              if (!resolvedCacheKey.isNullOrBlank()) {
                putString(OshoPlaybackService.EXTRA_AUDIO_CACHE_KEY, resolvedCacheKey)
              }
            }
          val videoItem =
            when {
              dualUri != null -> {
                dualMpdLoadedSlugs.add(ep.slug)
                MediaItem.Builder()
                  .setMediaId(ep.slug)
                  .setMediaMetadata(meta.buildUpon().setExtras(baseCleanExtras).build())
                  .setUri(dualUri)
                  .setMimeType(MimeTypes.APPLICATION_MPD)
                  .build()
              }
              sepVideoUri != null -> {
                dualMpdLoadedSlugs.add(ep.slug)
                val audioDashUri = DashManifestBuilder.buildDataUri(audioTrack!!, effDur)
                val sepExtras =
                  Bundle(baseCleanExtras).apply {
                    putString(
                      OshoPlaybackService.EXTRA_SEPARATE_VIDEO_MPD_URI,
                      sepVideoUri.toString(),
                    )
                  }
                val sepMeta = meta.buildUpon().setExtras(sepExtras).build()
                MediaItem.Builder()
                  .setMediaId(ep.slug)
                  .setMediaMetadata(sepMeta)
                  .apply {
                    if (audioDashUri != null) {
                      setUri(audioDashUri)
                      setMimeType(MimeTypes.APPLICATION_MPD)
                    } else {
                      setUri(Uri.parse(audioTrack.streamUrl))
                      setCustomCacheKey(resolvedCacheKey)
                    }
                  }
                  .build()
              }
              else -> {
                // Preserve HQ adaptive audio stream while taking ONLY video frames from muxed
                // fallback
                val audioDashUri = DashManifestBuilder.buildDataUri(audioTrack!!, effDur)
                val muxExtras =
                  Bundle(baseCleanExtras).apply {
                    putString(
                      OshoPlaybackService.EXTRA_MUXED_VIDEO_FALLBACK_URL,
                      muxedFallbackUrl!!,
                    )
                  }
                val muxMeta = meta.buildUpon().setExtras(muxExtras).build()
                MediaItem.Builder()
                  .setMediaId(ep.slug)
                  .setMediaMetadata(muxMeta)
                  .apply {
                    if (audioDashUri != null) {
                      setUri(audioDashUri)
                      setMimeType(MimeTypes.APPLICATION_MPD)
                    } else {
                      setUri(Uri.parse(audioTrack.streamUrl))
                      setCustomCacheKey(resolvedCacheKey)
                    }
                  }
                  .build()
              }
            }
          val sentAtomically =
            if (wasPlaying) {
              val uriStr = videoItem.localConfiguration?.uri?.toString().orEmpty()
              val itemExtras = videoItem.mediaMetadata.extras
              val startArgs =
                Bundle().apply {
                  putString(OshoPlaybackService.ARG_MEDIA_ID, ep.slug)
                  putString(OshoPlaybackService.ARG_MEDIA_URI, uriStr)
                  videoItem.localConfiguration?.mimeType?.let {
                    putString(OshoPlaybackService.ARG_MEDIA_MIME_TYPE, it)
                  }
                  if (!resolvedCacheKey.isNullOrBlank()) {
                    putString(OshoPlaybackService.ARG_MEDIA_CACHE_KEY, resolvedCacheKey)
                  }
                  putString(OshoPlaybackService.ARG_MEDIA_TITLE, ep.title)
                  putString(OshoPlaybackService.ARG_MEDIA_ARTIST, ep.seriesTitle)
                  putString(OshoPlaybackService.ARG_MEDIA_ALBUM, ep.seriesTitle)
                  meta.artworkUri?.toString()?.let {
                    putString(OshoPlaybackService.ARG_MEDIA_ARTWORK_URI, it)
                  }
                  itemExtras?.getString(OshoPlaybackService.EXTRA_SEPARATE_VIDEO_MPD_URI)?.let {
                    putString(OshoPlaybackService.ARG_SEPARATE_VIDEO_MPD_URI, it)
                  }
                  itemExtras?.getString(OshoPlaybackService.EXTRA_MUXED_VIDEO_FALLBACK_URL)?.let {
                    putString(OshoPlaybackService.ARG_MUXED_VIDEO_FALLBACK_URL, it)
                  }
                  putLong(OshoPlaybackService.ARG_START_POSITION_MS, resumePos)
                  putFloat(OshoPlaybackService.ARG_PLAYBACK_SPEED, mc.playbackParameters.speed)
                  putBoolean(OshoPlaybackService.ARG_WANT_VIDEO_AFTER_AUDIBLE, true)
                  putInt(OshoPlaybackService.ARG_VIDEO_HEIGHT, effectiveCap)
                }
              runCatching {
                mc.sendCustomCommand(
                  SessionCommand(OshoPlaybackService.CMD_START_PLAYBACK_BUNDLE, Bundle.EMPTY),
                  startArgs,
                )
              }.isSuccess
            } else {
              false
            }
          if (!sentAtomically) {
            applyVideoModeCommandSync(
              enabled = true,
              maxHeight = effectiveCap,
              reopenOffload = false,
            )
            mc.setMediaItem(videoItem, resumePos)
            mc.prepare()
            mc.playWhenReady = wasPlaying
            if (wasPlaying) mc.play() else mc.pause()
          }
          if (effDur > 0L) {
            _playbackTicks.update { it.copy(positionMs = resumePos, durationMs = effDur) }
          }
          _uiState.update {
            it.copy(
              currentEpisode =
                if (effDur > 0L && ep.durationMs != effDur) ep.copy(durationMs = effDur) else ep,
              durationMs = if (effDur > 0L) effDur else it.durationMs,
              isVideoMode = true,
              isPlaying = wasPlaying,
              isBuffering = false,
              hasVideoStreams = true,
              availableVideoTracks = vidTracks,
            )
          }
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (_: Exception) {
          controller?.volume = 1.0f
          if (_uiState.value.currentEpisode?.slug == ep.slug) {
            _uiState.update { it.copy(isVideoMode = false, isBuffering = false) }
          }
        }
      }
  }

  fun clearError() {
    _uiState.update { it.copy(errorMessage = null) }
  }

  fun setVideoQualityCap(maxHeight: Int) {
    val clean = maxHeight.coerceAtLeast(0)
    _uiState.update { it.copy(selectedVideoMaxHeight = clean) }
    sendVideoModeCommand(
      enabled = _uiState.value.isVideoMode,
      maxHeight = effectiveVideoMaxHeight(clean),
      qualityOnly = true,
      pinExact = clean > 0,
    )
  }

  fun onAppBackgroundStateChanged(isBackground: Boolean, inPip: Boolean) {
    if (isBackground) {
      saveCurrentProgress()
      onFlushCloudProgressTrigger?.invoke()
    }
    if (!userWantsVideoMode) return
    val effectiveCap = effectiveVideoMaxHeight(_uiState.value.selectedVideoMaxHeight)
    if (isBackground && !inPip) {
      if (_uiState.value.isVideoMode) {
        _uiState.update { it.copy(isVideoMode = false) }
        sendVideoModeCommand(enabled = false, maxHeight = effectiveCap)
      }
    } else if (!isBackground) {
      if (!_uiState.value.isVideoMode && userWantsVideoMode && _uiState.value.hasVideoStreams) {
        _uiState.update { it.copy(isVideoMode = true) }
        sendVideoModeCommand(enabled = true, maxHeight = effectiveCap)
      }
    }
  }

  private fun saveCurrentProgress() {
    val state = _uiState.value
    val ep = state.currentEpisode ?: return
    if (ep.audioUrl.isBlank()) return
    val mc = controller
    if (mc != null && mc.currentMediaItem != null && mc.currentMediaItem?.mediaId != ep.slug) return
    val curPos = currentPositionMs
    val curDur = currentDurationMs.takeIf { it > 0L } ?: ep.durationMs
    saveProgressSnapshot(
      ep = ep,
      posMs = curPos,
      durMs = curDur,
      speed = state.playbackSpeed,
      sourcePlaylistSlug = state.queueSourceSlug,
      lastPlayedAtMs = System.currentTimeMillis(),
    )
  }

  private fun saveProgressSnapshot(
    ep: DiscourseEpisode,
    posMs: Long,
    durMs: Long,
    speed: Float,
    sourcePlaylistSlug: String?,
    lastPlayedAtMs: Long = System.currentTimeMillis(),
  ) {
    if (ep.audioUrl.isBlank()) return
    scope.launch(Dispatchers.IO) {
      val completed = durMs > 0 && posMs >= durMs - 5000L
      if (!completed && posMs < 60_000L && dao.getProgress(ep.slug) == null) {
        return@launch
      }
      if (completed || posMs >= 120_000L) {
        dao.markImpressionEngaged(ep.slug)
        dao.markImpressionEngaged(ep.seriesSlug)
      }
      val curHourBucket =
        RecommendationScoringBrain.bucketForHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
      dao.upsertProgress(
        PlaybackProgressEntity(
          episodeSlug = ep.slug,
          seriesSlug = ep.seriesSlug,
          seriesTitle = ep.seriesTitle,
          episodeTitle = ep.title,
          imageUrl = ep.imageUrl,
          audioUrl = ep.audioUrl,
          positionMs = posMs,
          durationMs = durMs,
          playbackSpeed = speed,
          lastPlayedAt = lastPlayedAtMs,
          isCompleted = completed,
          sourcePlaylistSlug =
            sourcePlaylistSlug?.takeIf { it.isNotBlank() }
              ?: prefs.lastActiveSourcePlaylistSlug.ifBlank { ep.seriesSlug },
          sourcePlaylistTitle = prefs.lastActiveSourcePlaylistTitle.ifBlank { ep.seriesTitle },
          lastHourBucket = curHourBucket,
        )
      )
      onCloudMutationTrigger?.invoke(
        com.oshostream.app.data.local.CloudSyncEngine.TYPE_PROGRESS,
        ep.slug,
        false,
      )
    }
  }

  fun releaseForProfileSwitch() {
    runCatching { stopPreview() }
    runCatching {
      tickerJob?.cancel()
      playJob?.cancel()
      videoSwitchJob?.cancel()
      recommendedQueueJob?.cancel()
      sleepTimerJob?.cancel()
      controller?.pause()
      controller?.stop()
      controller?.clearMediaItems()
      controller?.release()
      controller = null
    }
    runCatching { scope.coroutineContext[Job]?.cancel() }
  }
}
