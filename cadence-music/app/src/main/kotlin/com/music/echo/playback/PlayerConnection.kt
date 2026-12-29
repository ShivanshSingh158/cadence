package echo.music.iad1tya.playback

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM
import androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
import androidx.media3.common.Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.STATE_ENDED
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.ExoPlayer
import echo.music.iad1tya.constants.SponsorBlockEnabledKey
import echo.music.iad1tya.data.SponsorBlockRepository
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.extensions.currentMetadata
import echo.music.iad1tya.extensions.getCurrentQueueIndex
import echo.music.iad1tya.extensions.getQueueWindows
import echo.music.iad1tya.extensions.metadata
import echo.music.iad1tya.extensions.togglePlayPause
import echo.music.iad1tya.models.SponsorBlockSegment
import echo.music.iad1tya.playback.MusicService.MusicBinder
import echo.music.iad1tya.playback.queues.Queue
import echo.music.iad1tya.utils.PlaybackLogLevel
import echo.music.iad1tya.utils.PlaybackLogManager
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.reportException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerConnection(
  context: Context,
  binder: MusicBinder,
  val database: MusicDatabase,
  val scope: CoroutineScope,
) : Player.Listener {
  val context: Context = context.applicationContext

  private companion object {
    private const val TAG = "PlayerConnection"
    private const val PLAYER_INIT_TIMEOUT_MS = 5000L
  }

  val service = binder.service
  private val playerReadinessFlow = service.isPlayerReady

  private fun getPlayerSafe(): ExoPlayer {
    return try {
      if (!playerReadinessFlow.value) {
        Timber.tag(TAG)
          .w(
            "Player accessed before service initialization complete; returning best-effort reference",
          )
      }
      service.player
    } catch (e: UninitializedPropertyAccessException) {
      Timber.tag(TAG).e(e, "Fatal: player property accessed but not initialized")
      throw IllegalStateException(
        "MusicService.player not initialized; possible race condition in service startup",
        e,
      )
    }
  }

  val player: ExoPlayer
    get() = getPlayerSafe()

  private val isPlayerInitialized = MutableStateFlow(service.isPlayerReady.value)

  val playbackState: MutableStateFlow<Int>
  private val playWhenReady: MutableStateFlow<Boolean>
  val isPlaying: kotlinx.coroutines.flow.StateFlow<Boolean>

  init {
    Timber.tag(TAG).d("PlayerConnection init: playerReady=${playerReadinessFlow.value}")

    val initialState =
      try {
        val initialPlayer = getPlayerSafe()
        Triple(
          initialPlayer.playbackState,
          initialPlayer.playWhenReady,
          initialPlayer.playWhenReady && initialPlayer.playbackState != STATE_ENDED,
        )
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Error during PlayerConnection initialization, using defaults")
        Triple(Player.STATE_IDLE, false, false)
      }

    playbackState = MutableStateFlow(initialState.first)
    playWhenReady = MutableStateFlow(initialState.second)
    isPlaying =
      combine(playbackState, playWhenReady) { state, ready -> ready && state != STATE_ENDED }
        .stateIn(scope, SharingStarted.Lazily, initialState.third)

    scope.launch {
      playerReadinessFlow.collect { ready ->
        isPlayerInitialized.value = ready
        if (ready) {
          Timber.tag(TAG).d("Service player initialization detected by PlayerConnection")
        }
      }
    }

    Timber.tag(TAG).d("PlayerConnection state flows initialized successfully")
  }

  val lanSync: echo.music.iad1tya.lansync.LanSyncManager by lazy {
    echo.music.iad1tya.lansync.LanSyncManager.getInstance(this.context)
  }

  val isEffectivelyPlaying =
    combine(
        isPlaying,
        service.castConnectionHandler?.isCasting ?: MutableStateFlow(false),
        service.castConnectionHandler?.castIsPlaying ?: MutableStateFlow(false),
        lanSync.isRemoteControlling,
        lanSync.remotePlaying,
      ) { localPlaying, isCasting, castPlaying, isLanRemote, lanPlaying ->
        when {
          isCasting -> castPlaying
          isLanRemote -> lanPlaying
          else -> localPlaying
        }
      }
      .stateIn(
        scope,
        SharingStarted.Lazily,
        player.playbackState != STATE_ENDED && player.playWhenReady,
      )

  val mediaMetadata = MutableStateFlow(player.currentMetadata)

  /**
   * The song a mix shows before the player moves to it: only while it still is the song about to
   * play. A show left over from a mix that is over (or one whose next item changed) must never
   * replace what the player is doing: a stale item kept one length on screen for every song, and a
   * position that ran past it.
   */
  private fun mixShownItem(): MediaItem? {
    val shown = MixDisplay.item ?: return null
    val currentId = runCatching { player.currentMediaItem?.mediaId }.getOrNull() ?: return null
    if (shown.mediaId == currentId) return null
    val nextIndex =
      runCatching { player.nextMediaItemIndex }
        .getOrDefault(androidx.media3.common.C.INDEX_UNSET)
    if (nextIndex == androidx.media3.common.C.INDEX_UNSET) return null
    val nextId = runCatching { player.getMediaItemAt(nextIndex).mediaId }.getOrNull()
    return shown.takeIf { it.mediaId == nextId }
  }

  /** The position the screen shows: during a mix, the next song's once it is shown (see MixDisplay). */
  val displayPosition: Long
    get() = mixShownItem()?.let { MixDisplay.positionMs() } ?: player.currentPosition

  /** The length the screen shows, likewise. */
  val displayDuration: Long
    get() {
      mixShownItem()?.let { item ->
        item.mediaMetadata.durationMs?.takeIf { it > 0 }?.let { return it }
        item.metadata?.duration?.takeIf { it > 0 }?.let { return it * 1000L }
      }
      return player.duration
    }
  val currentSong = mediaMetadata.flatMapLatest { database.song(it?.id) }
  val currentLyrics = mediaMetadata.flatMapLatest { mediaMetadata ->
    database.lyrics(mediaMetadata?.id)
  }
  val currentFormat = mediaMetadata.flatMapLatest { mediaMetadata ->
    database.format(mediaMetadata?.id)
  }

  val duration: kotlinx.coroutines.flow.StateFlow<Long> =
    combine(mediaMetadata, playbackState) { meta, _ ->
        val playerDur =
          try {
            player.duration
          } catch (_: Exception) {
            androidx.media3.common.C.TIME_UNSET
          }
        // Metadata of another track (e.g. while skipping quickly) must not set this one's length.
        val currentId =
          try {
            player.currentMediaItem?.mediaId
          } catch (_: Exception) {
            null
          }
        echo.music.iad1tya.playback.PlaybackCutoffGuard.computeDisplayDuration(
          meta?.takeIf { it.id == currentId }?.duration,
          playerDur,
        )
      }
      .stateIn(scope, SharingStarted.Lazily, 0L)

  val queueTitle = MutableStateFlow<String?>(null)
  val queueWindows = MutableStateFlow<List<Timeline.Window>>(emptyList())
  val currentMediaItemIndex = MutableStateFlow(-1)
  val currentWindowIndex = MutableStateFlow(-1)

  val shuffleModeEnabled = MutableStateFlow(false)
  val smartShuffleEnabled: kotlinx.coroutines.flow.StateFlow<Boolean>
    get() = service.smartShuffleEnabledFlow
  val smartShuffleLoading: kotlinx.coroutines.flow.StateFlow<Boolean>
    get() = service.smartShuffleLoadingFlow
  val recommendedQueueUids: kotlinx.coroutines.flow.StateFlow<Set<String>>
    get() = service.recommendedQueueUidsFlow

  fun cycleShuffleMode() {
    service.cycleShuffleMode()
  }

  fun dismissRecommendedTrack(uidString: String) {
    service.dismissRecommendedTrack(uidString)
  }

  val repeatMode = MutableStateFlow(REPEAT_MODE_OFF)

  val canSkipPrevious = MutableStateFlow(true)
  val canSkipNext = MutableStateFlow(true)

  /** Songs the Mix has analyzed out of those still to come, for the queue sheet. */
  val analysisProgress: kotlinx.coroutines.flow.StateFlow<
      echo.music.iad1tya.playback.mix.AnalysisQueue.Progress
    >
    get() = service.analysisProgress

  val error = MutableStateFlow<PlaybackException?>(null)
  val isMuted = service.isMuted

  val waitingForNetworkConnection = service.waitingForNetworkConnection
  val isCrossfading: kotlinx.coroutines.flow.StateFlow<Boolean> = service.isCrossfading
  val isAutomixing: kotlinx.coroutines.flow.StateFlow<Boolean> = service.isAutomixing
  val automixDebugInfo: kotlinx.coroutines.flow.StateFlow<MusicService.AutomixDebugInfo?> =
    service.automixDebugInfo

  var shouldBlockPlaybackChanges: (() -> Boolean)? = null

  @Volatile var allowInternalSync: Boolean = false

  var onSkipPrevious: (() -> Unit)? = null
  var onSkipNext: (() -> Unit)? = null

  private var attachedPlayer: Player? = null

  private val sponsorBlockRepository = SponsorBlockRepository()
  private var sponsorBlockJob: Job? = null
  private val sponsorBlockSegments =
    MutableStateFlow(TrackSponsorBlockSegments(videoId = null, segments = emptyList()))

  init {
    try {

      scope.launch {
        service.playerFlow.collect { newPlayer ->
          if (newPlayer != null && newPlayer != attachedPlayer) {
            updateAttachedPlayer(newPlayer)
          }
        }
      }

      scope.launch {
        service.currentMediaMetadata.collect { newMeta ->
          if (newMeta != null) {
            mediaMetadata.value = newMeta
          }
        }
      }

      scope.launch {
        service.watchdogError.collect { wErr ->
          if (wErr != null) {
            error.value = wErr
          }
        }
      }

      if (attachedPlayer == null && service.isPlayerReady.value) {
        updateAttachedPlayer(player)
      }

      Timber.tag(TAG).d("PlayerConnection flow observer registered")
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Failed to initialize PlayerConnection listener or state")

      throw e
    }
  }

  private fun updateAttachedPlayer(newPlayer: Player) {
    attachedPlayer?.removeListener(this)
    attachedPlayer = newPlayer
    newPlayer.addListener(this)

    playbackState.value = newPlayer.playbackState
    playWhenReady.value = newPlayer.playWhenReady
    mediaMetadata.value = newPlayer.currentMetadata
    queueTitle.value = service.queueTitle
    queueWindows.value = newPlayer.getQueueWindows()
    currentWindowIndex.value = newPlayer.getCurrentQueueIndex()
    currentMediaItemIndex.value = newPlayer.currentMediaItemIndex
    shuffleModeEnabled.value = newPlayer.shuffleModeEnabled
    repeatMode.value = newPlayer.repeatMode

    Timber.tag(TAG).d("Attached to new player instance: $newPlayer")

    startSponsorBlockPolling()
  }

  /** Optional UI hook registered by MainActivity to open the main player sheet on new playback. */
  var onPlayQueueExpandRequested: (() -> Unit)? = null

  fun playQueue(queue: Queue, expandPlayer: Boolean = true) {
    if (!playerReadinessFlow.value) {
      Timber.tag(TAG).w("playQueue called before player ready; delegating to service")
    }
    try {
      service.playQueue(queue)
      if (expandPlayer && shouldBlockPlaybackChanges?.invoke() != true) {
        onPlayQueueExpandRequested?.invoke()
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in playQueue")
      throw e
    }
  }

  /**
   * Starts a queue with ExoPlayer shuffle enabled immediately AND automatically engages Smart
   * Shuffle (when eligible & enabled by user/remote config) so playlist/album Shuffle buttons
   * behave like Spotify Smart Shuffle from the very first song.
   */
  fun playShuffledQueue(queue: Queue, expandPlayer: Boolean = true) {
    if (!playerReadinessFlow.value) {
      Timber.tag(TAG).w("playShuffledQueue called before player ready; delegating to service")
    }
    try {
      service.playQueue(queue, startShuffled = true)
      if (expandPlayer && shouldBlockPlaybackChanges?.invoke() != true) {
        onPlayQueueExpandRequested?.invoke()
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in playShuffledQueue")
      throw e
    }
  }

  fun startRadioSeamlessly() {

    if (shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("startRadioSeamlessly blocked - Listen Together guest")
      return
    }
    if (!playerReadinessFlow.value) {
      Timber.tag(TAG).w("startRadioSeamlessly called before player ready; delegating to service")
    }
    try {
      service.startRadioSeamlessly()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in startRadioSeamlessly")
      throw e
    }
  }

  fun playNext(item: MediaItem) = playNext(listOf(item))

  fun playNext(items: List<MediaItem>) {

    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("playNext blocked - Listen Together guest")
      return
    }
    try {
      service.playNext(items)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in playNext")
      throw e
    }
  }

  fun addToQueue(item: MediaItem) = addToQueue(listOf(item))

  fun addToQueue(items: List<MediaItem>) {

    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("addToQueue blocked - Listen Together guest")
      return
    }
    try {
      service.addToQueue(items)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in addToQueue")
      throw e
    }
  }

  fun playNextWithReceipt(items: List<MediaItem>): MusicService.QueueInsertReceipt? {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("playNextWithReceipt blocked - Listen Together guest")
      return null
    }
    return try {
      service.playNextWithReceipt(items)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in playNextWithReceipt")
      throw e
    }
  }

  fun addToQueueWithReceipt(items: List<MediaItem>): MusicService.QueueInsertReceipt? {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("addToQueueWithReceipt blocked - Listen Together guest")
      return null
    }
    return try {
      service.addToQueueWithReceipt(items)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in addToQueueWithReceipt")
      throw e
    }
  }

  val flacUpgradedMediaId: kotlinx.coroutines.flow.StateFlow<String?>
    get() = service.flacUpgradedMediaIdFlow

  val manualQueueUids: kotlinx.coroutines.flow.StateFlow<List<String>>
    get() = service.manualQueueUidsFlow

  val queueOrderRevision: kotlinx.coroutines.flow.StateFlow<Int>
    get() = service.queueOrderRevisionFlow

  fun moveToTopOfQueue(targetUidStrings: List<String>) {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) return
    try {
      service.moveToTopOfQueue(targetUidStrings)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in moveToTopOfQueue")
    }
  }

  fun reorderQueueItem(fromUidString: String, toUidString: String, afterTarget: Boolean) {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) return
    try {
      service.reorderQueueItem(fromUidString, toUidString, afterTarget)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in reorderQueueItem")
    }
  }

  fun removeQueueItemByUid(uidString: String): Pair<Int, MediaItem>? {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) return null
    return try {
      service.removeQueueItemByUid(uidString)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in removeQueueItemByUid")
      null
    }
  }

  fun restoreQueueItem(item: MediaItem, preferredTimelineIdx: Int, afterUidString: String?) {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) return
    try {
      service.restoreQueueItem(item, preferredTimelineIdx, afterUidString)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in restoreQueueItem")
    }
  }

  fun clearManualQueue() {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) return
    try {
      service.clearManualQueue()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in clearManualQueue")
    }
  }

  fun undoQueueInsert(receipt: MusicService.QueueInsertReceipt) {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) return
    try {
      service.undoQueueInsert(receipt)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in undoQueueInsert")
    }
  }

  fun clearQueue(): MusicService.ClearedQueueState? {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("clearQueue blocked - Listen Together guest")
      return null
    }
    return try {
      service.clearQueue()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in clearQueue")
      null
    }
  }

  fun restoreQueue(state: MusicService.ClearedQueueState) {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("restoreQueue blocked - Listen Together guest")
      return
    }
    try {
      service.restoreQueue(state)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in restoreQueue")
    }
  }

  fun toggleLike() {
    try {
      service.toggleLike()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in toggleLike")
    }
  }

  fun toggleMute() {
    service.toggleMute()
  }

  fun setMuted(muted: Boolean) {
    service.setMuted(muted)
  }

  fun toggleLibrary() {
    try {
      service.toggleLibrary()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in toggleLibrary")
    }
  }

  fun togglePlayPause() {
    try {
      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        if (castHandler.castIsPlaying.value) {
          castHandler.pause()
        } else {
          castHandler.play()
        }
      } else if (lanSync.isRemoteControlling.value) {
        lanSync.togglePlayRemote()
      } else {
        if (player.playWhenReady) {
          service.pauseWithFade()
        } else {
          if (player.playbackState == Player.STATE_IDLE) {
            player.prepare()
          }
          service.playWithFade(fromUser = true)
        }
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in togglePlayPause")
    }
  }

  fun play() {
    try {
      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.play()
      } else if (lanSync.isRemoteControlling.value) {
        lanSync.playRemote()
      } else {
        if (player.playbackState == Player.STATE_IDLE) {
          player.prepare()
        }
        service.playWithFade(fromUser = true)
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in play")
    }
  }

  fun pause() {
    try {
      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.pause()
      } else if (lanSync.isRemoteControlling.value) {
        lanSync.pauseRemote()
      } else {
        service.pauseWithFade()
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in pause")
    }
  }

  /**
   * Seeks the song on screen, which during a mix can be the next one already. [onShownItem] false
   * for a position that comes from another device: it was told the player's song, not the one shown.
   */
  fun seekTo(position: Long, onShownItem: Boolean = true) {
    try {
      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.seekTo(position)
      } else if (lanSync.isRemoteControlling.value) {
        lanSync.seekRemote(position)
      } else if (onShownItem && mixShownItem() != null) {
        // The bar is the next song's, shown during a mix before the player is on it.
        player.seekTo(player.nextMediaItemIndex, position)
      } else {
        player.seekTo(position)
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in seekTo")
    }
  }

  fun seekToNext() {
    try {

      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.skipToNext()
        return
      }
      if (lanSync.isRemoteControlling.value) {
        lanSync.nextRemote()
        return
      }
      // Spotify behavior: manually skipping Next while on Repeat One steps down to Repeat All
      // so the next song doesn't loop forever unexpectedly.
      if (player.repeatMode == Player.REPEAT_MODE_ONE) {
        player.repeatMode = Player.REPEAT_MODE_ALL
      }
      service.cancelVolumeRampAndRestore()
      service.runWithSkipFade(towardNext = true) { player.seekToNext() }
      if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
        player.prepare()
      }
      // Preserve current play/pause state across manual skip (paused stays paused)
      onSkipNext?.invoke()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in seekToNext")
    }
  }

  var onRestartSong: (() -> Unit)? = null

  fun seekToPrevious() {
    try {

      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.skipToPrevious()
        return
      }
      if (lanSync.isRemoteControlling.value) {
        lanSync.previousRemote()
        return
      }
      // A Next still fading out happens first, so it can't run after this and undo it.
      service.cancelVolumeRampAndRestore()
      service.settlePendingSkip()

      if (player.currentPosition > 3000 || !player.hasPreviousMediaItem()) {
        player.seekTo(0)
        if (
          player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED
        ) {
          player.prepare()
        }
        onRestartSong?.invoke()
      } else {
        // Spotify behavior: manually skipping Previous to the prior track steps Repeat One -> Repeat All.
        if (player.repeatMode == Player.REPEAT_MODE_ONE) {
          player.repeatMode = Player.REPEAT_MODE_ALL
        }
        fadeToPreviousItem()
        if (
          player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED
        ) {
          player.prepare()
        }
        onSkipPrevious?.invoke()
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in seekToPrevious")
    }
  }

  /**
   * Fades to the previous song, picked now: the song ending on its own or the queue being edited
   * during the short fade-out must not change where Previous lands.
   */
  private fun fadeToPreviousItem() {
    val target = player.previousMediaItemIndex
    if (target == C.INDEX_UNSET || target == player.currentMediaItemIndex) {
      service.runWithSkipFade(towardNext = false) { player.seekToPreviousMediaItem() }
      return
    }
    val targetUid = player.windowUidAt(target)
    service.runWithSkipFade(towardNext = false) {
      val index = player.queueIndexOf(targetUid, target)
      when {
        index != C.INDEX_UNSET -> player.seekToDefaultPosition(index)
        // That song was removed meanwhile: go to whatever is before the current song now.
        player.hasPreviousMediaItem() -> player.seekToPreviousMediaItem()
      }
    }
  }

  fun skipToPreviousItem() {
    try {
      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.skipToPrevious()
        return
      }
      if (lanSync.isRemoteControlling.value) {
        lanSync.previousRemote()
        return
      }
      service.settlePendingSkip()
      if (!player.hasPreviousMediaItem()) return
      fadeToPreviousItem()
      if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
        player.prepare()
      }
      onSkipPrevious?.invoke()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in skipToPreviousItem")
    }
  }

  override fun onPlaybackStateChanged(state: Int) {
    playbackState.value = state
    error.value = player.playerError
    if (mediaMetadata.value == null) {
      mediaMetadata.value = player.currentMetadata
    }
    updateCanSkipPreviousAndNext()
  }

  override fun onPlayWhenReadyChanged(
    newPlayWhenReady: Boolean,
    reason: Int,
  ) {
    playWhenReady.value = newPlayWhenReady
  }

  override fun onPositionDiscontinuity(
    oldPosition: Player.PositionInfo,
    newPosition: Player.PositionInfo,
    reason: Int,
  ) {
    val meta = player.currentMetadata
    if (meta != null) {
      mediaMetadata.value = meta
    }
    currentMediaItemIndex.value = player.currentMediaItemIndex
    currentWindowIndex.value = player.getCurrentQueueIndex()
    updateCanSkipPreviousAndNext()
  }

  override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) {
    val meta = player.currentMetadata
    if (meta != null) {
      this.mediaMetadata.value = meta
    }
  }

  override fun onMediaItemTransition(
    mediaItem: MediaItem?,
    reason: Int,
  ) {
    sponsorBlockSegments.value =
      resolveSponsorBlockSegmentsForTransition(
        sponsorBlockSegments.value,
        mediaItem?.mediaId ?: player.currentMediaItem?.mediaId,
      )
    mediaMetadata.value = mediaItem?.metadata ?: player.currentMetadata
    currentMediaItemIndex.value = player.currentMediaItemIndex
    currentWindowIndex.value = player.getCurrentQueueIndex()
    updateCanSkipPreviousAndNext()
  }

  override fun onTimelineChanged(
    timeline: Timeline,
    reason: Int,
  ) {
    mediaMetadata.value = player.currentMediaItem?.metadata ?: player.currentMetadata
    queueWindows.value = player.getQueueWindows()
    queueTitle.value = service.queueTitle
    currentMediaItemIndex.value = player.currentMediaItemIndex
    currentWindowIndex.value = player.getCurrentQueueIndex()
    updateCanSkipPreviousAndNext()
  }

  override fun onShuffleModeEnabledChanged(enabled: Boolean) {
    shuffleModeEnabled.value = enabled
    queueWindows.value = player.getQueueWindows()
    currentWindowIndex.value = player.getCurrentQueueIndex()
    updateCanSkipPreviousAndNext()
  }

  override fun onRepeatModeChanged(mode: Int) {
    repeatMode.value = mode
    updateCanSkipPreviousAndNext()
  }

  override fun onPlayerErrorChanged(playbackError: PlaybackException?) {
    if (playbackError != null) {
      reportException(playbackError)
      PlaybackLogManager.log(PlaybackLogLevel.ERROR, "Player Error", playbackError.message)
    }
    error.value = playbackError
  }

  private fun updateCanSkipPreviousAndNext() {
    if (
      !player.currentTimeline.isEmpty &&
        player.currentMediaItemIndex != androidx.media3.common.C.INDEX_UNSET &&
        player.currentMediaItemIndex >= 0 &&
        player.currentMediaItemIndex < player.currentTimeline.windowCount
    ) {
      val window = player.currentTimeline.getWindow(player.currentMediaItemIndex, Timeline.Window())
      canSkipPrevious.value =
        player.isCommandAvailable(COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) ||
          !window.isLive ||
          player.isCommandAvailable(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
      canSkipNext.value =
        window.isLive && window.isDynamic ||
          player.isCommandAvailable(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
    } else {
      canSkipPrevious.value = false
      canSkipNext.value = false
    }
  }

  private fun startSponsorBlockPolling() {
    sponsorBlockJob?.cancel()
    sponsorBlockJob = scope.launch {
      val sponsorBlockEnabledFlow =
        context.dataStore.data.map {
          (try {
            it[SponsorBlockEnabledKey]
          } catch (e: Exception) {
            null
          }) ?: false
        }

      launch {
        combine(mediaMetadata, sponsorBlockEnabledFlow) { metadata, enabled ->
            Pair(metadata, enabled)
          }
          .distinctUntilChanged { old, new ->
            old.first?.id == new.first?.id && old.second == new.second
          }
          .collectLatest { (metadata, enabled) ->
            sponsorBlockSegments.value = TrackSponsorBlockSegments(videoId = null, segments = emptyList())
            if (enabled && metadata != null) {
              val videoId = metadata.id
              val fetched = sponsorBlockRepository.getSkipSegments(videoId)
              sponsorBlockSegments.value = TrackSponsorBlockSegments(videoId, fetched)
              if (fetched.isNotEmpty()) {
                val skippedKeys = mutableSetOf<String>()
                while (true) {
                  if (player.isPlaying) {
                    val match =
                      findNextSponsorBlockSkip(
                        trackSegments = sponsorBlockSegments.value,
                        currentMediaId = player.currentMediaItem?.mediaId,
                        currentPositionMs = player.currentPosition,
                        alreadySkippedKeys = skippedKeys,
                      )
                    if (match != null) {
                      skippedKeys.add(match.key)
                      Timber.d("SponsorBlock: seeking to ${match.targetMs}ms for $videoId (${match.key})")
                      player.seekTo(match.targetMs)
                    }
                  }
                  delay(500)
                }
              }
            }
          }
      }
    }
  }

  fun dispose() {
    try {
      sponsorBlockJob?.cancel()
      attachedPlayer?.removeListener(this)
      attachedPlayer = null
      Timber.tag(TAG).d("PlayerConnection disposed successfully")
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error during PlayerConnection disposal")
    }
  }
}

internal data class TrackSponsorBlockSegments(
  val videoId: String?,
  val segments: List<SponsorBlockSegment>,
)

internal data class SponsorBlockSkipMatch(
  val key: String,
  val targetMs: Long,
)

internal fun resolveSponsorBlockSegmentsForTransition(
  current: TrackSponsorBlockSegments,
  nextMediaId: String?,
): TrackSponsorBlockSegments =
  if (nextMediaId != null && current.videoId == nextMediaId) {
    current
  } else {
    TrackSponsorBlockSegments(videoId = null, segments = emptyList())
  }

internal fun findNextSponsorBlockSkip(
  trackSegments: TrackSponsorBlockSegments,
  currentMediaId: String?,
  currentPositionMs: Long,
  alreadySkippedKeys: Set<String> = emptySet(),
): SponsorBlockSkipMatch? {
  val segmentVideoId = trackSegments.videoId ?: return null
  if (segmentVideoId != currentMediaId || trackSegments.segments.isEmpty()) return null
  val currentPosSec = currentPositionMs / 1000f
  for ((index, segment) in trackSegments.segments.withIndex()) {
    if (segment.segment.size >= 2 && currentPosSec >= segment.segment[0] && currentPosSec < segment.segment[1]) {
      val key = "${segment.category}:${segment.segment[0]}:${segment.segment[1]}:$index"
      if (key in alreadySkippedKeys) continue
      return SponsorBlockSkipMatch(key = key, targetMs = (segment.segment[1] * 1000).toLong())
    }
  }
  return null
}

internal fun findSponsorBlockSkipTargetMs(
  trackSegments: TrackSponsorBlockSegments,
  currentMediaId: String?,
  currentPositionMs: Long,
): Long? =
  findNextSponsorBlockSkip(trackSegments, currentMediaId, currentPositionMs)?.targetMs
