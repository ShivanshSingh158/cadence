package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.R
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.LyricsEntity
import echo.music.iad1tya.db.entities.RecommendationExclusionEntity
import echo.music.iad1tya.lyrics.LyricsHelper
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.musicflow.MusicFlowArtistMeta
import echo.music.iad1tya.musicflow.MusicFlowCoordinator
import echo.music.iad1tya.musicflow.MusicFlowItem
import echo.music.iad1tya.musicflow.MusicFlowPlaybackStatus
import echo.music.iad1tya.musicflow.MusicFlowPreferences
import echo.music.iad1tya.musicflow.MusicFlowSeed
import echo.music.iad1tya.musicflow.MusicFlowSeedBus
import echo.music.iad1tya.musicflow.MusicFlowSession
import echo.music.iad1tya.musicflow.MusicFlowSource
import echo.music.iad1tya.musicflow.MusicFlowUiState
import echo.music.iad1tya.musicflow.PlayerConnectionMusicFlowPlayer
import echo.music.iad1tya.musicflow.toMusicFlowSongItem
import echo.music.iad1tya.musicflow.trackKey
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.utils.dataStore
import com.music.innertube.YouTube
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PlaybackRequest(
  val requestId: Long,
  val songId: String,
  val playWhenReady: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MusicFlowViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val session: MusicFlowSession,
  private val database: MusicDatabase,
  private val lyricsHelper: LyricsHelper,
) : ViewModel() {

  val preferences: StateFlow<MusicFlowPreferences> =
    context.dataStore.data
      .map(MusicFlowPreferences::from)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MusicFlowPreferences())

  private val playbackStatus =
    MutableStateFlow<MusicFlowPlaybackStatus>(MusicFlowPlaybackStatus.Idle)
  private val canRestore = MutableStateFlow(false)
  private val requests = MutableStateFlow<PlaybackRequest?>(null)
  private val bestPartEnabled = MutableStateFlow(true)
  private var committedFullSong = false
  private var isNavigatingToChild = false

  fun markNavigatingToChild() {
    isNavigatingToChild = true
  }

  fun onScreenResumed() {
    isNavigatingToChild = false
  }

  private val _isMuted = MutableStateFlow(false)
  val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

  private val _artistMetaMap = MutableStateFlow<Map<String, MusicFlowArtistMeta>>(emptyMap())
  val artistMetaMap: StateFlow<Map<String, MusicFlowArtistMeta>> = _artistMetaMap.asStateFlow()
  private val _seededCanvasBySongId =
    MutableStateFlow<Map<String, echo.music.iad1tya.canvas.CanvasArtwork>>(emptyMap())
  val seededCanvasBySongId: StateFlow<Map<String, echo.music.iad1tya.canvas.CanvasArtwork>> =
    _seededCanvasBySongId.asStateFlow()
  private val inFlightArtistIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

  val uiState: StateFlow<MusicFlowUiState> =
    combine(session.state, playbackStatus, canRestore, bestPartEnabled) { feed, status, restorable, bestPart ->
        MusicFlowUiState(
          items = feed.items,
          selectedIndex = feed.selectedIndex,
          isInitialLoading = feed.isInitialLoading,
          isLoadingMore = feed.isLoadingMore,
          error = feed.error,
          hasMore = feed.hasMore,
          playbackStatus = status,
          canRestorePreviousQueue = restorable,
          isOfflineFeed = feed.isOffline,
          seedTitle = feed.activeSeed.displayTitle,
          bestPartEnabled = bestPart,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MusicFlowUiState())

  fun loopToBestPart(startMs: Long) {
    flowPlayer?.fadeAndSeekTo(startMs, 250L)
  }

  fun playFullSongFromStart() {
    committedFullSong = true
    bestPartEnabled.value = false
    connection?.service?.cancelBestPartPrefetches()
    flowPlayer?.switchToFullSongFromStart()
  }

  fun setBestPartEnabled(enabled: Boolean) {
    bestPartEnabled.value = enabled
  }

  fun prefetchBestPartAround(index: Int, activeLyricsText: String? = null) {
    val service = connection?.service ?: return
    val items = session.state.value.items
    if (items.isEmpty() || index !in items.indices) return
    val windowIndices = (index..(index + 3)).filter { it in items.indices }
    val requests =
      windowIndices.map { idx ->
        val item = items[idx]
        echo.music.iad1tya.playback.MusicService.BestPartPrefetchRequest(
          mediaId = item.songId,
          durationMs = (item.song.duration ?: 0) * 1000L,
          lyricsText = if (idx == index) activeLyricsText else null,
          isActive = idx == index,
        )
      }
    service.prefetchBestPartWindow(requests)
  }

  private var connection: PlayerConnection? = null
  private var coordinator: MusicFlowCoordinator? = null
  private var flowPlayer: PlayerConnectionMusicFlowPlayer? = null
  private val attachedJobs = mutableListOf<Job>()
  private var consecutiveFailures = 0

  fun attach(playerConnection: PlayerConnection) {
    if (connection === playerConnection) return
    detach()
    connection = playerConnection
    val playerAdapter =
      PlayerConnectionMusicFlowPlayer(
        playerConnection,
        session,
        context.getString(R.string.music_flow),
      )
    flowPlayer = playerAdapter
    val flowCoordinator = MusicFlowCoordinator(session, playerAdapter)
    coordinator = flowCoordinator

    attachedJobs += viewModelScope.launch { enter(playerConnection, flowCoordinator) }

    attachedJobs += viewModelScope.launch {
      requests.filterNotNull().collectLatest { request ->
        delay(SETTLE_DEBOUNCE_MS)
        playbackStatus.value =
          flowCoordinator.select(
            requestId = request.requestId,
            songId = request.songId,
            playWhenReady = request.playWhenReady,
            autoNext = preferences.value.autoNext,
          )
        refreshStatus(playerConnection.player.currentMediaItem?.mediaId, flowCoordinator)
        canRestore.value = flowCoordinator.canRestorePreviousQueue()
      }
    }

    attachedJobs += viewModelScope.launch {
      playerConnection.mediaMetadata
        .map { it?.id }
        .distinctUntilChanged()
        .collect { mediaId -> onActiveMediaChanged(mediaId, flowCoordinator) }
    }

    attachedJobs += viewModelScope.launch {
      playerConnection.service.activeQueue.collect {
        flowCoordinator.invalidateIfSuperseded()
        canRestore.value = flowCoordinator.canRestorePreviousQueue()
        refreshStatus(playerConnection.player.currentMediaItem?.mediaId, flowCoordinator)
      }
    }

    attachedJobs += viewModelScope.launch {
      preferences.map { it.autoNext }.distinctUntilChanged().collect(flowCoordinator::applyAutoNext)
    }

    attachedJobs += viewModelScope.launch {
      combine(
          playerConnection.mediaMetadata.distinctUntilChangedBy { it?.id },
          preferences.map { it.lyrics && !it.dataSaver }.distinctUntilChanged(),
        ) { metadata, enabled ->
          metadata.takeIf { enabled }
        }
        .collectLatest { metadata -> metadata?.let { fetchLyricsIfMissing(it) } }
    }

    attachedJobs += viewModelScope.launch {
      playerConnection.isPlaying.collect { isPlaying ->
        if (isPlaying) consecutiveFailures = 0
      }
    }

    attachedJobs += viewModelScope.launch {
      playerConnection.error.collectLatest { error ->
        if (error == null) return@collectLatest
        val failedId = playerConnection.player.currentMediaItem?.mediaId ?: return@collectLatest
        if (!flowCoordinator.ownsPlayback() || failedId != uiState.value.selectedSongId)
          return@collectLatest
        delay(ERROR_GRACE_MS)
        val player = playerConnection.player
        val gaveUp =
          player.playbackState == Player.STATE_IDLE &&
            player.playerError != null &&
            player.currentMediaItem?.mediaId == failedId
        if (!gaveUp || consecutiveFailures >= MAX_AUTO_ADVANCES) return@collectLatest
        consecutiveFailures++
        session.hide(failedId)
        advanceFrom(session.indexOf(failedId))
      }
    }
  }

  fun detach() {
    connection?.service?.cancelBestPartPrefetches()
    val activeCoordinator = coordinator
    if (!committedFullSong && !isNavigatingToChild) {
      if (activeCoordinator?.canRestorePreviousQueue() == true) {
        activeCoordinator.restorePreviousQueue()
      } else {
        bestPartEnabled.value = false
        activeCoordinator?.clearPauseAtEnd()
      }
    } else if (committedFullSong) {
      activeCoordinator?.clearPauseAtEnd()
    }
    flowPlayer?.dispose()
    _isMuted.value = false
    attachedJobs.forEach(Job::cancel)
    attachedJobs.clear()
    requests.value = null
    flowPlayer = null
    coordinator = null
    connection = null
  }

  fun toggleMute() {
    val next = !_isMuted.value
    _isMuted.value = next
    flowPlayer?.setMuted(next)
  }

  fun claimQueueNow() {
    val flowCoordinator = coordinator ?: return
    val selected = uiState.value.selectedSongId ?: return
    playbackStatus.value =
      flowCoordinator.claimOwnership(
        songId = selected,
        playWhenReady = true,
        autoNext = preferences.value.autoNext,
      )
    canRestore.value = flowCoordinator.canRestorePreviousQueue()
  }

  fun prefetchArtistsForWindow(items: List<MusicFlowItem>, selectedIndex: Int) {
    val targetIds =
      listOf(selectedIndex, selectedIndex + 1)
        .filter { it in items.indices }
        .flatMap { idx -> items[idx].song.artists }
        .mapNotNull { artist ->
          val id = artist.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          id to artist.name
        }
        .distinctBy { it.first }
        .filter { (id, _) -> id !in _artistMetaMap.value && inFlightArtistIds.add(id) }
    if (targetIds.isEmpty()) return

    targetIds.forEach { (id, fallbackName) ->
      viewModelScope.launch(Dispatchers.IO) {
        try {
          val page =
            withTimeoutOrNull(5_000L) {
              runCatching { YouTube.artist(id).getOrNull() }.getOrNull()
            }
          val local = runCatching { database.artist(id).first() }.getOrNull()
          val meta =
            MusicFlowArtistMeta(
              id = id,
              name = page?.artist?.title?.takeIf { it.isNotBlank() } ?: local?.artist?.name ?: fallbackName,
              avatarUrl = page?.artist?.thumbnail ?: local?.artist?.thumbnailUrl,
              followerCountText = page?.subscriberCountText?.takeIf { it.isNotBlank() },
              channelId = page?.artist?.channelId ?: local?.artist?.channelId,
            )
          _artistMetaMap.update { it + (id to meta) }
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          // Leave uncached so a retry later can succeed cleanly.
        } finally {
          inFlightArtistIds.remove(id)
        }
      }
    }
  }

  /** Reuses Cadence's existing Artist follow pipeline (Room bookmarkedAt + LibrarySyncQueue). */
  fun toggleFollowArtist(artistId: String, artistName: String) {
    if (artistId.isBlank()) return
    val cachedMeta = _artistMetaMap.value[artistId]
    viewModelScope.launch(Dispatchers.IO) {
      val existing = runCatching { database.artist(artistId).first()?.artist }.getOrNull()
      val willFollow = existing?.bookmarkedAt == null
      val targetChannelId = existing?.channelId ?: cachedMeta?.channelId
      if (!targetChannelId.isNullOrBlank()) {
        echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
          context = context,
          kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_SUBSCRIBE_ARTIST,
          targetId = targetChannelId,
          desiredSaved = willFollow,
        )
      }
      if (willFollow) {
        echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
          context = context,
          key = "artist:$artistId",
        )
      } else {
        echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
          context = context,
          key = "artist:$artistId",
        )
      }
      database.transaction {
        if (existing != null) {
          update(existing.copy(bookmarkedAt = if (willFollow) java.time.LocalDateTime.now() else null))
        } else {
          insert(
            ArtistEntity(
              id = artistId,
              name = cachedMeta?.name ?: artistName,
              channelId = targetChannelId,
              thumbnailUrl = cachedMeta?.avatarUrl,
              bookmarkedAt = java.time.LocalDateTime.now(),
            ),
          )
        }
      }
    }
  }

  private suspend fun enter(
    playerConnection: PlayerConnection,
    flowCoordinator: MusicFlowCoordinator,
  ) {
    isNavigatingToChild = false
    val pendingSeed = MusicFlowSeedBus.consume()
    val currentId = playerConnection.player.currentMediaItem?.mediaId
    // Returning from a child screen (e.g. Artist / Settings): keep exact song, position & queue.
    if (pendingSeed == null && session.isStarted && flowCoordinator.ownsPlayback() && currentId != null) {
      val playingIndex = session.indexOf(currentId)
      if (playingIndex >= 0) session.select(playingIndex)
      canRestore.value = flowCoordinator.canRestorePreviousQueue()
      refreshStatus(currentId, flowCoordinator)
      prefetchBestPartAround(session.state.value.selectedIndex, null)
      return
    }

    committedFullSong = false
    bestPartEnabled.value = true
    _seededCanvasBySongId.value = emptyMap()
    if (pendingSeed != null) {
      session.start(nowPlaying = null, seed = pendingSeed)
      val leadCanvasUrl = (pendingSeed as? MusicFlowSeed.Playlist)?.leadTrack?.canvasUrl
      val firstSong = session.state.value.items.firstOrNull()
      if (!leadCanvasUrl.isNullOrBlank() && firstSong != null) {
        _seededCanvasBySongId.value =
          mapOf(
            firstSong.songId to
              echo.music.iad1tya.canvas.CanvasArtwork(
                name = firstSong.song.title,
                artist = firstSong.song.artists.joinToString(", ") { it.name },
                animated = leadCanvasUrl,
              ),
          )
      }
    } else {
      val nowPlaying =
        playerConnection.mediaMetadata.value
          ?.takeIf { playerConnection.player.mediaItemCount > 0 }
          ?.let { MusicFlowItem(it.toMusicFlowSongItem(), MusicFlowSource.NOW_PLAYING) }
      session.start(nowPlaying)
    }

    val playingIndex = session.indexOf(currentId)
    if (flowCoordinator.ownsPlayback() && playingIndex >= 0) {
      session.select(playingIndex)
    }
    canRestore.value = flowCoordinator.canRestorePreviousQueue()
    refreshStatus(currentId, flowCoordinator)

    val selected = uiState.value.selectedSongId ?: return
    val prefs = preferences.first()
    val shouldAutoPlay =
      prefs.autoplay ||
        pendingSeed?.isExploreSeed == true ||
        playerConnection.isPlaying.value
    // Always claim ownership immediately so "For You" never gets stuck showing "Playing from another queue".
    playbackStatus.value =
      flowCoordinator.claimOwnership(
        songId = selected,
        playWhenReady = shouldAutoPlay,
        autoNext = prefs.autoNext,
      )
    canRestore.value = flowCoordinator.canRestorePreviousQueue()
    prefetchIfNeeded()
    prefetchBestPartAround(session.state.value.selectedIndex, null)
    prefetchUpcomingLyrics(session.state.value.items, session.state.value.selectedIndex + 1)
    prefetchArtistsForWindow(session.state.value.items, session.state.value.selectedIndex)
  }

  fun onPageSettled(index: Int) {
    val items = session.state.value.items
    val item = items.getOrNull(index)
    if (item == null) {
      if (items.isNotEmpty()) prefetchIfNeeded()
      return
    }
    if (index == session.state.value.selectedIndex) return
    session.select(index)
    request(item.songId, playWhenReady = preferences.value.autoplay)
    prefetchIfNeeded()
    prefetchBestPartAround(index, null)
    prefetchUpcomingLyrics(items, index + 1)
    prefetchArtistsForWindow(items, index)
  }

  fun togglePlayPause() {
    val playerConnection = connection ?: return
    val selected = uiState.value.selectedSongId ?: return
    if (playerConnection.player.currentMediaItem?.mediaId == selected) {
      playerConnection.togglePlayPause()
    } else {
      request(selected, playWhenReady = true)
    }
  }

  fun next() = moveBy(1)

  fun previous() = moveBy(-1)

  private fun moveBy(delta: Int) {
    val target = session.state.value.selectedIndex + delta
    if (target in session.state.value.items.indices) onPageSettled(target)
  }

  fun retryPlayback() {
    consecutiveFailures = 0
    val selected = uiState.value.selectedSongId ?: return
    connection?.play()
    request(selected, playWhenReady = true)
  }

  fun retryFeed() {
    viewModelScope.launch {
      val playerConnection = connection
      val nowPlaying =
        playerConnection
          ?.mediaMetadata
          ?.value
          ?.takeIf { playerConnection.player.mediaItemCount > 0 }
          ?.let { MusicFlowItem(it.toMusicFlowSongItem(), MusicFlowSource.NOW_PLAYING) }
      session.reset(nowPlaying)
    }
  }

  fun loadMoreIfNeeded() = prefetchIfNeeded()

  fun notInterested(item: MusicFlowItem, persist: Boolean) {
    session.hide(item.songId)
    if (persist) {
      viewModelScope.launch {
        database.recommendationExclusionDao.upsert(
          RecommendationExclusionEntity(
            trackKey = item.trackKey,
            excludedAtMillis = System.currentTimeMillis(),
            trackName = item.song.title,
            artistName = item.song.artists.joinToString(", ") { it.name },
          ),
        )
      }
    }
    if (item.songId == uiState.value.selectedSongId) advanceFrom(uiState.value.selectedIndex)
  }

  fun lessLikeThis(item: MusicFlowItem) = session.lessLikeThis(item)

  fun restorePreviousQueue(): Boolean {
    val restored = coordinator?.restorePreviousQueue() == true
    canRestore.value = coordinator?.canRestorePreviousQueue() == true
    if (restored) playbackStatus.value = MusicFlowPlaybackStatus.ExternalOverride
    return restored
  }

  private fun advanceFrom(index: Int) {
    val items = session.state.value.items
    val next = (index + 1 until items.size).firstOrNull { !session.isHidden(items[it].songId) }
    if (next != null) {
      session.select(next)
      request(items[next].songId, playWhenReady = true)
      prefetchIfNeeded()
    } else {
      prefetchIfNeeded()
    }
  }

  private fun request(songId: String, playWhenReady: Boolean) {
    val flowCoordinator = coordinator ?: return
    playbackStatus.value = MusicFlowPlaybackStatus.Switching
    requests.value = PlaybackRequest(flowCoordinator.nextRequestId(), songId, playWhenReady)
  }

  private fun onActiveMediaChanged(mediaId: String?, flowCoordinator: MusicFlowCoordinator) {
    if (mediaId != null && flowCoordinator.ownsPlayback()) {
      val index = session.indexOf(mediaId)
      val pending = requests.value
      val awaitingOtherSong =
        pending != null &&
          pending.songId != mediaId &&
          playbackStatus.value == MusicFlowPlaybackStatus.Switching
      if (index >= 0 && index != session.state.value.selectedIndex && !awaitingOtherSong) {
        session.select(index)
        prefetchIfNeeded()
      }
    }
    refreshStatus(mediaId, flowCoordinator)
  }

  private fun refreshStatus(mediaId: String?, flowCoordinator: MusicFlowCoordinator) {
    val selected = uiState.value.selectedSongId
    val current = playbackStatus.value
    val owns = flowCoordinator.ownsPlayback()
    playbackStatus.value =
      when {
        selected != null && mediaId == selected && owns -> MusicFlowPlaybackStatus.Synced
        current is MusicFlowPlaybackStatus.Blocked -> current
        current == MusicFlowPlaybackStatus.Switching && owns -> current
        mediaId == null -> MusicFlowPlaybackStatus.Idle
        else -> MusicFlowPlaybackStatus.ExternalOverride
      }
  }

  private fun prefetchIfNeeded() {
    val state = session.state.value
    if (!state.hasMore || state.isLoadingMore || state.isInitialLoading) return
    if (state.items.size - state.selectedIndex > MusicFlowSession.PREFETCH_THRESHOLD) return
    val generation = session.generation
    viewModelScope.launch {
      val appended = session.loadMore()
      if (session.generation == generation) coordinator?.appendIfOwned(appended)
    }
  }

  private suspend fun fetchLyricsIfMissing(metadata: MediaMetadata) =
    withContext(Dispatchers.IO) {
      if (database.lyrics(metadata.id).first() != null) return@withContext
      val result =
        try {
          lyricsHelper.getLyrics(metadata)
        } catch (e: Exception) {
          if (e is CancellationException) throw e
          return@withContext
        }
      if (!result.isTransientFailure) {
        database.query {
          upsert(LyricsEntity(metadata.id, result.lyrics.orEmpty(), result.providerName))
        }
      }
    }

  private fun prefetchUpcomingLyrics(items: List<MusicFlowItem>, nextIndex: Int) {
    val prefs = preferences.value
    if (!prefs.lyrics || prefs.dataSaver) return
    val nextItem = items.getOrNull(nextIndex) ?: return
    viewModelScope.launch(Dispatchers.IO) {
      if (database.lyrics(nextItem.songId).first() == null) {
        try {
          val metadata = nextItem.song.toMediaMetadata()
          val result = lyricsHelper.getLyrics(metadata)
          if (!result.isTransientFailure) {
            database.query {
              upsert(LyricsEntity(metadata.id, result.lyrics.orEmpty(), result.providerName))
            }
          }
        } catch (e: Exception) {
          if (e is CancellationException) throw e
        }
      }
    }
  }

  override fun onCleared() {
    detach()
    super.onCleared()
  }

  private companion object {
    const val SETTLE_DEBOUNCE_MS = 180L
    const val ERROR_GRACE_MS = 8_000L
    const val MAX_AUTO_ADVANCES = 3
  }
}
