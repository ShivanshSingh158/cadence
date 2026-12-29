package echo.music.iad1tya.ui.screens.playlist

import android.content.Context
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.music.echo.spotify.SpotifyPlaybackResolver
import com.music.echo.spotify.SpotifyQueue
import com.music.innertube.models.SongItem
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.PlaylistEntity
import java.time.LocalDateTime
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.PlaybackContext
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.spotify.SpotifyMapper
import echo.music.iad1tya.spotify.models.SpotifyPlaylist
import echo.music.iad1tya.spotify.models.SpotifyTrack
import echo.music.iad1tya.spotifyimport.SpotifyImportRepository
import echo.music.iad1tya.utils.reportException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class SpotifyPlaylistDetailUiState(
  val playlistId: String = "",
  val title: String = "",
  val coverUrl: String? = null,
  val tracks: List<SpotifyTrack> = emptyList(),
  val totalCount: Int = 0,
  val isLoading: Boolean = false,
  val resolvingTrackId: String? = null,
  val error: String? = null,
  val relatedPlaylists: List<RelatedPlaylistCardData> = emptyList(),
  val isLoadingRelated: Boolean = true,
  val isSavedToLibrary: Boolean = false,
  val downloadProgress: Float? = null,
  val isDownloaded: Boolean = false,
)

@HiltViewModel
class SpotifyPlaylistDetailViewModel
@Inject
constructor(
  @ApplicationContext private val appContext: Context,
  savedStateHandle: SavedStateHandle,
  private val spotifyImportRepository: SpotifyImportRepository,
  private val spotifyPlaybackResolver: SpotifyPlaybackResolver,
  private val database: MusicDatabase,
  val downloadUtil: echo.music.iad1tya.playback.DownloadUtil,
  val downloadCoordinator: echo.music.iad1tya.playback.DownloadCoordinator,
) : ViewModel() {

  val playlistId: String = savedStateHandle.get<String>("playlistId").orEmpty()
  val collectionDownloadKey: String get() = "SP_$playlistId"
  private val initialTitle: String = savedStateHandle.get<String>("title") ?: "Playlist"
  private val initialCover: String? =
    savedStateHandle.get<String>("cover")?.takeIf { it.isNotBlank() }

  private val activeAccountKey: String
    get() = echo.music.iad1tya.spotify.SpotifyAccountScope.activeOwnerKey(appContext)
  private var relatedJob: Job? = null
  private var downloadJob: Job? = null
  private var fetchTracksJob: Job? = null
  private var playTrackJob: Job? = null
  private var playTrackGeneration: Long = 0L
  private val saveMutex = Mutex()

  private val _resolvedTrackIdMap = MutableStateFlow<Map<String, String>>(emptyMap())
  val resolvedTrackIdMap: StateFlow<Map<String, String>> = _resolvedTrackIdMap.asStateFlow()

  private val _uiState =
    MutableStateFlow(
      SpotifyPlaylistDetailUiState(
        playlistId = playlistId,
        title = initialTitle,
        coverUrl = initialCover,
        isLoading = true,
        isLoadingRelated = playlistId != "liked",
        isSavedToLibrary =
          playlistId == "liked" ||
            echo.music.iad1tya.spotify.SpotifyAccountScope.readSavedIds(appContext, activeAccountKey)
              .contains(playlistId),
      ),
    )
  val uiState: StateFlow<SpotifyPlaylistDetailUiState> = _uiState.asStateFlow()

  private val _syncNotice = MutableSharedFlow<String>(extraBufferCapacity = 2)
  val syncNotice: SharedFlow<String> = _syncNotice.asSharedFlow()

  init {
    if (playlistId != "liked") {
      viewModelScope.launch {
        database.playlist("SP_$playlistId").collect { entity ->
          val savedInDb = entity != null && entity.playlist.bookmarkedAt != null
          _uiState.update { it.copy(isSavedToLibrary = savedInDb) }
        }
      }
      val initialSeed = cleanPlaylistSeed(initialTitle)
      if (initialSeed.isNotBlank()) {
        loadRelatedPlaylists(listOf(initialSeed))
      }
    }
    loadTracks()
  }

  fun refresh() {
    loadTracks()
  }

  fun loadTracks() {
    if (fetchTracksJob?.isActive == true) return
    fetchTracksJob =
      viewModelScope.launch {
        fetchTracks()
      }
  }

  suspend fun refreshAndAwait(): Boolean = fetchTracks()

  private suspend fun fetchTracks(): Boolean =
    withContext(Dispatchers.IO) {
      _uiState.update { it.copy(isLoading = true, error = null) }
      try {
        spotifyImportRepository.restoreSession()

        val tracksList = mutableListOf<SpotifyTrack>()
        var total = 0

        if (playlistId == "liked") {
          val result = Spotify.likedSongs(limit = 50, offset = 0)
          val page = result.getOrThrow()
          tracksList.addAll(page.items.map { it.track })
          total = page.total
        } else {
          val result = Spotify.playlistTracks(playlistId = playlistId, limit = 50, offset = 0)
          val page = result.getOrThrow()
          tracksList.addAll(page.items.mapNotNull { it.track })
          total = page.total
        }

        _uiState.update {
          it.copy(
            tracks = tracksList,
            totalCount = total,
            isLoading = false,
            error = null,
          )
        }
        if (playlistId != "liked" && tracksList.isNotEmpty()) {
          val resolvedCount = total.coerceAtLeast(tracksList.size)
          val existing = database.playlist("SP_$playlistId").firstOrNull()
          if (existing != null && existing.playlist.remoteSongCount != resolvedCount) {
            database.transaction {
              update(existing.playlist.copy(remoteSongCount = resolvedCount))
            }
          }
        }
        if (playlistId != "liked" && _uiState.value.isSavedToLibrary && tracksList.isNotEmpty()) {
          com.music.echo.spotify.SpotifyPlaylistCache.save(
            context = appContext,
            playlistId = playlistId,
            title = _uiState.value.title.ifBlank { initialTitle },
            coverUrl = _uiState.value.coverUrl ?: initialCover,
            totalCount = total,
            tracks = tracksList,
          )
        }
        prewarmTracks(tracksList)
        if (playlistId != "liked") {
          val topArtists =
            tracksList
              .flatMap { it.artists }
              .groupingBy { it.name.trim() }
              .eachCount()
              .filterKeys { it.isNotBlank() }
              .entries
              .sortedByDescending { it.value }
              .map { it.key }
              .take(2)
          val seeds =
            if (topArtists.isNotEmpty()) topArtists
            else listOf(cleanPlaylistSeed(initialTitle)).filter { it.isNotBlank() }
          if (seeds.isNotEmpty() && _uiState.value.relatedPlaylists.isEmpty()) {
            loadRelatedPlaylists(seeds)
          }
        }
        true
      } catch (ce: kotlinx.coroutines.CancellationException) {
        throw ce
      } catch (e: Exception) {
        reportException(e)
        val cached =
          if (playlistId != "liked") {
            com.music.echo.spotify.SpotifyPlaylistCache.read(appContext, playlistId)
          } else null
        if (cached != null && cached.tracks.isNotEmpty()) {
          _uiState.update {
            it.copy(
              title = cached.title.ifBlank { it.title },
              coverUrl = cached.coverUrl ?: it.coverUrl,
              tracks = cached.tracks,
              totalCount = cached.totalCount.coerceAtLeast(cached.tracks.size),
              isLoading = false,
              error = echo.music.iad1tya.utils.AppError.from(e).userMessage,
            )
          }
          true
        } else {
          _uiState.update {
            it.copy(
              isLoading = false,
              error = echo.music.iad1tya.utils.AppError.from(e).userMessage,
            )
          }
          false
        }
      }
    }

  private fun cleanPlaylistSeed(title: String): String =
    title
      .removePrefix("This Is ")
      .removePrefix("This is ")
      .removePrefix("Mix ")
      .removeSuffix(" Mix")
      .trim()

  private fun loadRelatedPlaylists(seeds: List<String>) {
    if (seeds.isEmpty() || relatedJob?.isActive == true) return
    relatedJob =
      viewModelScope.launch(Dispatchers.IO) {
        _uiState.update { it.copy(isLoadingRelated = true) }
        try {
          val merged = LinkedHashMap<String, SpotifyPlaylist>()
          for (seed in seeds) {
            val found =
              Spotify.search(
                  query = seed,
                  types = listOf("playlist"),
                  limit = 12,
                )
                .getOrNull()
                ?.playlists
                ?.items
                .orEmpty()
            for (pl in found) {
              if (pl.id.isNotBlank() && pl.id != playlistId && pl.name.isNotBlank()) {
                merged.putIfAbsent(pl.id, pl)
              }
            }
          }
          val (official, community) =
            merged.values.partition {
              it.owner?.displayName.equals("Spotify", ignoreCase = true) ||
                it.owner?.id.equals("spotify", ignoreCase = true)
            }
          val cards =
            (official + community).take(6).map { pl ->
              val desc =
                pl.description
                  ?.takeIf { it.isNotBlank() }
                  ?.let { raw ->
                    android.text.Html.fromHtml(
                        raw.replace(Regex("<[^>]*>"), ""),
                        android.text.Html.FROM_HTML_MODE_LEGACY,
                      )
                      .toString()
                      .trim()
                  }
              RelatedPlaylistCardData(
                id = pl.id,
                title = pl.name,
                subtitle = desc,
                coverUrl = SpotifyMapper.getPlaylistThumbnail(pl),
              )
            }
          _uiState.update { it.copy(relatedPlaylists = cards, isLoadingRelated = false) }
        } catch (e: Exception) {
          reportException(e)
          _uiState.update { it.copy(isLoadingRelated = false) }
        }
      }
  }

  fun toggleSaveToLibrary(): Boolean {
    if (playlistId == "liked") return true
    val ownerKey = activeAccountKey
    val current = echo.music.iad1tya.spotify.SpotifyAccountScope.readSavedIds(appContext, ownerKey).toMutableSet()
    val unsaved = echo.music.iad1tya.spotify.SpotifyAccountScope.readUnsavedIds(appContext, ownerKey).toMutableSet()
    val state = _uiState.value
    val dbId = "SP_$playlistId"
    val previousSaved = state.isSavedToLibrary
    val nowSaved = !previousSaved
    if (nowSaved) {
      current.add(playlistId)
      unsaved.remove(playlistId)
    } else {
      current.remove(playlistId)
      unsaved.add(playlistId)
    }
    echo.music.iad1tya.spotify.SpotifyAccountScope.writeScopedSets(appContext, ownerKey, current, unsaved)
    _uiState.update { it.copy(isSavedToLibrary = nowSaved) }
    viewModelScope.launch(Dispatchers.IO) {
      saveMutex.withLock {
        val dbOk =
          echo.music.iad1tya.utils.runSuspendCatching {
              val now = LocalDateTime.now()
              database.transaction {
                val existing = getPlaylistByIdBlocking(dbId)?.playlist
                if (nowSaved) {
                  if (existing == null) {
                    insert(
                      PlaylistEntity(
                        id = dbId,
                        name = state.title.ifBlank { "Spotify Playlist" },
                        browseId = "spotify:$playlistId",
                        thumbnailUrl = state.coverUrl,
                        remoteSongCount = state.tracks.size.takeIf { it > 0 },
                        bookmarkedAt = now,
                        lastUpdateTime = now,
                        isEditable = false,
                        isLocal = false,
                      ),
                    )
                  } else {
                    update(
                      existing.copy(
                        name = state.title.ifBlank { existing.name },
                        browseId = "spotify:$playlistId",
                        thumbnailUrl = state.coverUrl ?: existing.thumbnailUrl,
                        remoteSongCount = state.tracks.size.takeIf { it > 0 } ?: existing.remoteSongCount,
                        bookmarkedAt = now,
                        lastUpdateTime = now,
                        isEditable = false,
                        isLocal = false,
                      ),
                    )
                  }
                } else if (existing != null) {
                  update(existing.copy(bookmarkedAt = null, lastUpdateTime = now))
                }
              }
            }
            .onFailure { reportException(it) }
            .isSuccess
        if (!dbOk) {
          val revertIds = echo.music.iad1tya.spotify.SpotifyAccountScope.readSavedIds(appContext, ownerKey).toMutableSet()
          val revertUnsaved = echo.music.iad1tya.spotify.SpotifyAccountScope.readUnsavedIds(appContext, ownerKey).toMutableSet()
          if (previousSaved) {
            revertIds.add(playlistId)
            revertUnsaved.remove(playlistId)
          } else {
            revertIds.remove(playlistId)
            revertUnsaved.add(playlistId)
          }
          echo.music.iad1tya.spotify.SpotifyAccountScope.writeScopedSets(appContext, ownerKey, revertIds, revertUnsaved)
          _uiState.update { it.copy(isSavedToLibrary = previousSaved) }
          _syncNotice.tryEmit("Couldn't update library right now. Please try again.")
          return@withLock
        }
        if (nowSaved) {
          if (state.tracks.isNotEmpty()) {
            com.music.echo.spotify.SpotifyPlaylistCache.save(
              context = appContext,
              playlistId = playlistId,
              title = state.title.ifBlank { initialTitle },
              coverUrl = state.coverUrl ?: initialCover,
              totalCount = state.totalCount.coerceAtLeast(state.tracks.size),
              tracks = state.tracks,
            )
          }
        } else {
          com.music.echo.spotify.SpotifyPlaylistCache.remove(appContext, playlistId)
        }
        val syncResult =
          com.music.echo.spotify.SpotifyTwoWaySyncManager.setPlaylistSaved(
            context = appContext,
            playlistId = playlistId,
            saved = nowSaved,
          )
        if (nowSaved && syncResult is com.music.echo.spotify.SpotifyTwoWaySyncManager.PlaylistSyncResult.DeviceOnly) {
          _syncNotice.tryEmit("Saved on device (Spotify sync unavailable)")
        }
      }
    }
    return nowSaved
  }

  fun downloadPlaylist(context: Context, onFinished: ((Int, Int) -> Unit)? = null) {
    val state = _uiState.value
    val tracks = state.tracks
    if (tracks.isEmpty()) return
    downloadCoordinator.enqueueSpotifyPlaylist(
      playlistId = playlistId,
      title = state.title.ifBlank { initialTitle },
      coverUrl = state.coverUrl ?: initialCover,
      tracks = tracks,
      resolver = spotifyPlaybackResolver,
      onTrackResolved = { spId, ytId ->
        _resolvedTrackIdMap.update { it + (spId to ytId) }
      },
    )
    onFinished?.invoke(tracks.size, 0)
  }

  private fun seedResolvedMap(tracks: List<SpotifyTrack>) {
    if (tracks.isEmpty()) return
    val found = mutableMapOf<String, String>()
    tracks.forEach { t ->
      spotifyPlaybackResolver.getCached(t.id)?.let { found[t.id] = it.id }
    }
    if (found.isNotEmpty()) {
      _resolvedTrackIdMap.update { it + found }
    }
  }

  private fun prewarmTracks(tracks: List<SpotifyTrack>) {
    seedResolvedMap(tracks)
    viewModelScope.launch(Dispatchers.IO) {
      val toPrewarm = tracks.take(30)
      for (t in toPrewarm) {
        if (!isActive) break
        val cached = spotifyPlaybackResolver.getCached(t.id)
        if (cached != null) {
          _resolvedTrackIdMap.update { if (it[t.id] == cached.id) it else it + (t.id to cached.id) }
          continue
        }
        val resolved = spotifyPlaybackResolver.resolveTrack(t)
        if (resolved != null) {
          _resolvedTrackIdMap.update { it + (t.id to resolved.id) }
        }
      }
    }
  }

  fun playTrack(
    track: SpotifyTrack,
    tracks: List<SpotifyTrack> = _uiState.value.tracks,
    startIndex: Int? = null,
    onQueueReady: (SpotifyQueue) -> Unit,
    onError: () -> Unit = {},
  ) {
    val effectiveIndex = startIndex ?: tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
    playTrackJob?.cancel()
    val gen = ++playTrackGeneration
    playTrackJob =
      viewModelScope.launch {
        _uiState.update { it.copy(resolvingTrackId = track.id) }
        val resolved: SongItem? =
          try {
            withContext(Dispatchers.IO) {
              spotifyPlaybackResolver.resolveTrack(track)
            }
          } finally {
            if (playTrackGeneration == gen) {
              _uiState.update { it.copy(resolvingTrackId = null) }
            }
          }
        if (playTrackGeneration != gen) return@launch

        if (resolved != null) {
          val resolvedTitle = _uiState.value.title.ifBlank { initialTitle }
          val resolvedCover = _uiState.value.coverUrl
          val queue =
            SpotifyQueue(
              title = resolvedTitle,
              tracks = tracks,
              startIndex = effectiveIndex,
              preloadItem = resolved.toMediaMetadata(),
              resolver = spotifyPlaybackResolver,
              sourceKey = "spotify-playlist:$playlistId",
              playbackContext =
                PlaybackContext(
                  type = PlaybackContext.TYPE_PLAYLIST_SPOTIFY,
                  id = playlistId,
                  title = resolvedTitle,
                  subtitle = "Playlist • Spotify",
                  thumbnailUrl = resolvedCover,
                ),
            )
          onQueueReady(queue)

          // Prewarm adjacent tracks strictly AFTER playback starts (never blocks the tapped song).
          val nextTrack = tracks.getOrNull(effectiveIndex + 1)
          val prevTrack = if (effectiveIndex > 0) tracks.getOrNull(effectiveIndex - 1) else null
          viewModelScope.launch(Dispatchers.IO) {
            if (nextTrack != null && spotifyPlaybackResolver.getCached(nextTrack.id) == null) {
              echo.music.iad1tya.utils.runSuspendCatching { spotifyPlaybackResolver.resolveTrack(nextTrack) }
            }
            if (prevTrack != null && spotifyPlaybackResolver.getCached(prevTrack.id) == null) {
              echo.music.iad1tya.utils.runSuspendCatching { spotifyPlaybackResolver.resolveTrack(prevTrack) }
            }
          }
        } else {
          onError()
        }
      }
  }

  fun playTrack(
    track: SpotifyTrack,
    onSuccess: (SongItem) -> Unit,
    onError: () -> Unit = {},
  ) {
    playTrackJob?.cancel()
    val gen = ++playTrackGeneration
    playTrackJob =
      viewModelScope.launch {
        _uiState.update { it.copy(resolvingTrackId = track.id) }
        val resolved =
          try {
            withContext(Dispatchers.IO) {
              spotifyPlaybackResolver.resolveTrack(track)
            }
          } finally {
            if (playTrackGeneration == gen) {
              _uiState.update { it.copy(resolvingTrackId = null) }
            }
          }
        if (playTrackGeneration != gen) return@launch

        if (resolved != null) {
          onSuccess(resolved)
        } else {
          onError()
        }
      }
  }
}
