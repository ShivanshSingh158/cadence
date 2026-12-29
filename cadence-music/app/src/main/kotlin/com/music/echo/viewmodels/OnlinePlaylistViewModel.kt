package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.Artist
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.pages.PodcastPage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.PodcastShowStore
import echo.music.iad1tya.utils.SavedEpisodesStore
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import echo.music.iad1tya.utils.reportException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class OnlinePlaylistViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  savedStateHandle: SavedStateHandle,
  private val database: MusicDatabase,
  private val podcastShows: PodcastShowStore,
  private val savedEpisodesStore: SavedEpisodesStore,
) : ViewModel() {
  val savedEpisodeIds = savedEpisodesStore.ids

  fun toggleSavedEpisode(
    episodeId: String,
    title: String? = null,
    showTitle: String? = null,
    showBrowseId: String? = null,
    thumbnailUrl: String? = null,
    durationMs: Long = 0L,
  ) {
    val willSave = episodeId !in savedEpisodesStore.ids.value
    val meta =
      echo.music.iad1tya.models.MediaMetadata(
        id = episodeId,
        title = title?.takeIf { it.isNotBlank() } ?: episodeId,
        artists =
          listOfNotNull(
            showTitle?.takeIf { it.isNotBlank() }?.let {
              echo.music.iad1tya.models.MediaMetadata.Artist(id = showBrowseId, name = it)
            },
          ),
        duration = (durationMs / 1000L).toInt().coerceAtLeast(0),
        thumbnailUrl = thumbnailUrl,
      )
    viewModelScope.launch(Dispatchers.IO) {
      SavedEpisodesStore.setSavedInRoomAndPrefs(
        context = context,
        database = database,
        metadata = meta,
        saved = willSave,
        showTitle = showTitle,
        showBrowseId = showBrowseId,
      )
    }
  }

  fun toggleFollowShow() {
    val show = playlist.value ?: return
    val linkedUc =
      show.author?.id?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) }
        ?: echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(playlistId)
    viewModelScope.launch(Dispatchers.IO) {
      echo.music.iad1tya.podcast.ShowChannelLinkStore.ensureLoaded(context)
      val currentlyFollowed =
        echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(
          echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.value,
          echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.value,
          playlistId,
          linkedUc,
        )
      val targetFollow = !currentlyFollowed
      echo.music.iad1tya.podcast.PodcastFollowRepository.setFollowing(
        context = context,
        database = database,
        podcastShows = podcastShows,
        targetId = playlistId,
        follow = targetFollow,
        displayName = show.title,
        thumbnailUrl = show.thumbnail,
        linkedChannelId = linkedUc,
      )
    }
  }
  private val playlistId = savedStateHandle.get<String>("playlistId")!!
  private val canonicalPlaylistId = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(playlistId)

  val playlist = MutableStateFlow<PlaylistItem?>(null)
  val playlistSongs = MutableStateFlow<List<SongItem>>(emptyList())
  val relatedItems = MutableStateFlow<List<YTItem>>(emptyList())

  private val _isLoading = MutableStateFlow(true)
  val isLoading = _isLoading.asStateFlow()

  private val _error = MutableStateFlow<String?>(null)
  val error = _error.asStateFlow()

  private val _isLoadingMore = MutableStateFlow(false)
  val isLoadingMore = _isLoadingMore.asStateFlow()

  val dbPlaylist =
    database.playlistByBrowseId(playlistId).stateIn(viewModelScope, SharingStarted.Lazily, null)

  val notifyMutedIds = podcastShows.notifyMutedIds

  fun setNotifyEnabled(enabled: Boolean) {
    val linkedUc = echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(playlistId)
    val key = linkedUc ?: canonicalPlaylistId.ifBlank { playlistId }
    podcastShows.setNotifyEnabled(key, enabled)
    if (key != playlistId) podcastShows.setNotifyEnabled(playlistId, enabled)
  }

  var continuation: String? = null
    private set

  private var proactiveLoadJob: Job? = null
  private var fetchJob: Job? = null

  init {
    fetchInitialPlaylistData()
  }

  private fun fetchInitialPlaylistData() {
    fetchJob?.cancel()
    // 0 ms cache-first hydration from PodcastShowDiskCache or nav header seed!
    val isEpisodeAutoPlaylist = playlistId == "RDPN" || playlistId == "SE"
    val cachedShow =
      if (!isEpisodeAutoPlaylist) echo.music.iad1tya.podcast.PodcastShowDiskCache.read(playlistId, context)
      else null
    val headerSeed =
      if (!isEpisodeAutoPlaylist) echo.music.iad1tya.podcast.PodcastShowDiskCache.consumeHeaderSeed(playlistId)
      else null
    if (cachedShow != null) {
      playlist.value = cachedShow.toPlaylistItem()
      playlistSongs.value = cachedShow.toSongItems()
      _isLoading.value = false
    } else if (headerSeed != null) {
      playlist.value = headerSeed
      _isLoading.value = false
    } else {
      _isLoading.value = true
    }

    fetchJob =
      viewModelScope.launch(Dispatchers.IO) {
        _error.value = null
        continuation = null
        proactiveLoadJob?.cancel()

      if (isEpisodeAutoPlaylist) {
        podcastShows.removeKnownShowType(playlistId)
        podcastShows.remove(playlistId)
      }
      val playlistResult = YouTube.playlist(playlistId)
      val result =
        if (isEpisodeAutoPlaylist) {
          playlistResult
        } else {
          playlistResult.takeIf { it.isSuccess && (it.getOrNull()?.songs?.isNotEmpty() == true) }
            ?: YouTube.podcast(playlistId)
        }
      result
        .onSuccess { playlistPage ->
          playlist.value = playlistPage.playlist
          if (playlistPage.playlist.isPodcast && !isEpisodeAutoPlaylist) {
            // Separate type metadata from follow intent: opening NEVER follows a show!
            podcastShows.markKnownShowType(playlistId)
            val authorId = playlistPage.playlist.author?.id
            if (echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(authorId)) {
              echo.music.iad1tya.podcast.ShowChannelLinkStore.link(playlistId, authorId, context)
            }
          }
          val filteredSongs = applySongFilters(playlistPage.songs)
          playlistSongs.value = filteredSongs
          relatedItems.value = playlistPage.related ?: emptyList()
          continuation = playlistPage.songsContinuation
          _isLoading.value = false
          if (playlistPage.playlist.isPodcast && !isEpisodeAutoPlaylist && filteredSongs.isNotEmpty()) {
            echo.music.iad1tya.podcast.PodcastShowDiskCache.write(
              echo.music.iad1tya.podcast.CachedPodcastShowSnapshot.fromShow(
                rawId = playlistId,
                playlist = playlistPage.playlist,
                songs = filteredSongs,
              ),
              context = context,
            )
          }
          // Cache accurate remote song/episode total in Room DB (never overwrite with page-1 size when more pages exist)
          val existing = dbPlaylist.value ?: database.playlistByBrowseId(playlistId).first()
          val parsedTotalCount =
            playlistPage.playlist.songCountText?.let {
              Regex("""\d[\d,]*""").find(it)?.value?.replace(",", "")?.toIntOrNull()?.takeIf { n -> n > 0 }
            }
          val authoritativeCount =
            parsedTotalCount
              ?: filteredSongs.size.takeIf { it > 0 && continuation == null }
          if (existing != null && authoritativeCount != null && existing.playlist.remoteSongCount != authoritativeCount) {
            runCatching {
              database.query {
                update(existing.playlist.copy(remoteSongCount = authoritativeCount))
              }
            }
          }
          if (continuation != null) {
            startProactiveBackgroundLoading()
          }
        }
        .onFailure { throwable ->
          if (throwable is kotlinx.coroutines.CancellationException) throw throwable
          if (cachedShow == null && headerSeed == null) {
            _error.value = echo.music.iad1tya.utils.AppError.from(throwable).userMessage
          }
          _isLoading.value = false
          reportException(throwable)
        }
    }
  }

  /**
   * Loads further pages in the background, but only up to [PROACTIVE_LOAD_LIMIT] songs: personal
   * mixes are practically endless, and loading them whole made the list (and any queue started from
   * it) grow to thousands of songs. Beyond the limit, pages load as the list is scrolled
   * ([loadMoreSongs]).
   */
  private fun startProactiveBackgroundLoading() {
    proactiveLoadJob?.cancel()
    proactiveLoadJob =
      viewModelScope.launch(Dispatchers.IO) {
        var currentProactiveToken = continuation
        while (
          currentProactiveToken != null &&
            isActive &&
            playlistSongs.value.size < PROACTIVE_LOAD_LIMIT
        ) {

          if (_isLoadingMore.value) {

            break
          }

          YouTube.playlistContinuation(currentProactiveToken)
            .onSuccess { playlistContinuationPage ->
              val currentSongs = playlistSongs.value.toMutableList()
              currentSongs.addAll(playlistContinuationPage.songs)
              playlistSongs.value = applySongFilters(currentSongs)
              currentProactiveToken = playlistContinuationPage.continuation

              this@OnlinePlaylistViewModel.continuation = currentProactiveToken
            }
            .onFailure { throwable ->
              reportException(throwable)
              currentProactiveToken = null
            }
        }
      }
  }

  fun loadMoreSongs() {
    if (_isLoadingMore.value) return

    val tokenForManualLoad = continuation ?: return

    proactiveLoadJob?.cancel()
    _isLoadingMore.value = true

    viewModelScope.launch(Dispatchers.IO) {
      YouTube.playlistContinuation(tokenForManualLoad)
        .onSuccess { playlistContinuationPage ->
          val currentSongs = playlistSongs.value.toMutableList()
          currentSongs.addAll(playlistContinuationPage.songs)
          playlistSongs.value = applySongFilters(currentSongs)
          continuation = playlistContinuationPage.continuation
        }
        .onFailure { throwable -> reportException(throwable) }
        .also {
          _isLoadingMore.value = false
          // This load cancelled the proactive one; resume it if still below the limit.
          if (continuation != null && playlistSongs.value.size < PROACTIVE_LOAD_LIMIT) {
            startProactiveBackgroundLoading()
          }
        }
    }
  }

  /**
   * Loads the remaining pages, up to [FULL_LOAD_LIMIT] songs, for what needs the whole playlist
   * rather than the part loaded so far: search, save, download.
   */
  suspend fun loadAllSongs(): List<SongItem> =
    withContext(Dispatchers.IO) {
      proactiveLoadJob?.cancel()
      _isLoadingMore.first { !it }
      while (playlistSongs.value.size < FULL_LOAD_LIMIT) {
        val token = continuation ?: break
        val result = YouTube.playlistContinuation(token)
        val page = result.getOrNull()
        if (page == null) {
          result.exceptionOrNull()?.let(::reportException)
          break
        }
        playlistSongs.value = applySongFilters(playlistSongs.value + page.songs)
        continuation = page.continuation
      }
      playlistSongs.value
    }

  fun retry() {
    proactiveLoadJob?.cancel()
    fetchInitialPlaylistData()
  }

  private fun applySongFilters(songs: List<SongItem>): List<SongItem> {
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val uniqueSongs = songs.distinctBy { it.id }.withPodcastShow()
    if (!hideVideoSongs) return uniqueSongs

    val filtered = uniqueSongs.filterVideoSongs(true)
    // If filtering hides everything, keep original list to avoid false "empty playlist" UX.
    return if (filtered.isEmpty() && uniqueSongs.isNotEmpty()) uniqueSongs else filtered
  }

  /** Episodes on later show pages do not name their show; credit it to this one. */
  private fun List<SongItem>.withPodcastShow(): List<SongItem> {
    val show = playlist.value?.takeIf { it.isPodcast } ?: return this
    val showArtist = Artist(name = show.title, id = PodcastPage.showBrowseId(show.id))
    val attributed = map { if (it.artists.isEmpty()) it.copy(artists = listOf(showArtist)) else it }
    attributed.forEach(PodcastProgress::mergeRemote)
    return attributed
  }

  override fun onCleared() {
    super.onCleared()
    proactiveLoadJob?.cancel()
  }

  private companion object {
    /** Songs loaded without the user scrolling; enough for typical playlists and shuffle. */
    const val PROACTIVE_LOAD_LIMIT = 200
    /** Cap for [loadAllSongs], as personal mixes never run out of pages. */
    const val FULL_LOAD_LIMIT = 5000
  }
}
