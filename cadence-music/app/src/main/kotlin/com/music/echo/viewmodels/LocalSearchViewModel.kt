package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.LocalItem
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.ui.screens.library.LibraryClassifier
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.PodcastShowStore
import echo.music.iad1tya.utils.SavedEpisodesStore
import echo.music.iad1tya.utils.dataStore
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LocalSearchViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  private val podcastShowStore: PodcastShowStore,
  private val savedEpisodesStore: SavedEpisodesStore,
) : ViewModel() {
  val query = MutableStateFlow("")
  val filter = MutableStateFlow(LocalFilter.ALL)
  /** `null` = unfiltered, `false` = music only, `true` = podcasts/episodes only. */
  val isPodcastMode = MutableStateFlow<Boolean?>(null)

  private fun isPodcastEpisodeSong(song: Song, savedIds: Set<String>): Boolean =
    song.id in savedIds || PodcastProgress.get(song.id) != null

  private fun isPodcastPlaylist(playlist: Playlist, showIds: Set<String>): Boolean =
    LibraryClassifier.isPodcastShow(playlist.playlist, showIds) ||
      LibraryClassifier.isYourEpisodes(playlist.playlist) ||
      LibraryClassifier.isNewEpisodes(playlist.playlist)

  val result =
    combine(
        query,
        filter,
        isPodcastMode,
        context.dataStore.data
          .map {
            (try {
              it[HideVideoSongsKey]
            } catch (e: Exception) {
              null
            }) ?: false
          }
          .distinctUntilChanged(),
        combine(podcastShowStore.ids, savedEpisodesStore.ids) { showIds, savedIds ->
          showIds to savedIds
        },
      ) { query, filter, podcastMode, hideVideoSongs, (showIds, savedIds) ->
        SearchParams(query, filter, podcastMode, hideVideoSongs, showIds, savedIds)
      }
      .flatMapLatest { (query, filter, podcastMode, hideVideoSongs, showIds, savedIds) ->
        if (query.isEmpty()) {
          flowOf(LocalSearchResult("", filter, emptyMap()))
        } else {
          val filterSongs: (List<Song>) -> List<Song> = { songs ->
            songs.filter { song ->
              val isPod = isPodcastEpisodeSong(song, savedIds)
              val allowedByMode =
                when (podcastMode) {
                  true -> isPod
                  false -> !isPod
                  null -> true
                }
              allowedByMode && (!hideVideoSongs || !song.song.isVideo || isPod)
            }
          }
          val filterPlaylists: (List<Playlist>) -> List<Playlist> = { playlists ->
            playlists.filter { pl ->
              val isPod = isPodcastPlaylist(pl, showIds)
              when (podcastMode) {
                true -> isPod
                false -> !isPod
                null -> true
              }
            }
          }

          when (filter) {
            LocalFilter.ALL ->
              if (podcastMode == true) {
                combine(
                  database.searchSongs(query, PREVIEW_SIZE * 2),
                  database.searchPlaylists(query, PREVIEW_SIZE * 2),
                ) { songs, playlists ->
                  filterSongs(songs).take(PREVIEW_SIZE) + filterPlaylists(playlists).take(PREVIEW_SIZE)
                }
              } else {
                combine(
                  database.searchSongs(query, PREVIEW_SIZE),
                  database.searchAlbums(query, PREVIEW_SIZE),
                  database.searchArtists(query, PREVIEW_SIZE),
                  database.searchPlaylists(query, PREVIEW_SIZE),
                ) { songs, albums, artists, playlists ->
                  filterSongs(songs) + albums + artists + filterPlaylists(playlists)
                }
              }
            LocalFilter.SONG ->
              database.searchSongs(query).map(filterSongs)
            LocalFilter.ALBUM ->
              if (podcastMode == true) flowOf(emptyList()) else database.searchAlbums(query)
            LocalFilter.ARTIST ->
              if (podcastMode == true) flowOf(emptyList()) else database.searchArtists(query)
            LocalFilter.PLAYLIST ->
              database.searchPlaylists(query).map(filterPlaylists)
          }.map { list ->
            LocalSearchResult(
              query = query,
              filter = filter,
              map =
                list.groupBy {
                  when (it) {
                    is Song -> LocalFilter.SONG
                    is Album -> LocalFilter.ALBUM
                    is Artist -> LocalFilter.ARTIST
                    is Playlist -> LocalFilter.PLAYLIST
                  }
                },
            )
          }
        }
      }
      .stateIn(
        viewModelScope,
        SharingStarted.Lazily,
        LocalSearchResult("", filter.value, emptyMap()),
      )

  private data class SearchParams(
    val query: String,
    val filter: LocalFilter,
    val podcastMode: Boolean?,
    val hideVideoSongs: Boolean,
    val showIds: Set<String>,
    val savedIds: Set<String>,
  )

  companion object {
    const val PREVIEW_SIZE = 3
  }
}

enum class LocalFilter {
  ALL,
  SONG,
  ALBUM,
  ARTIST,
  PLAYLIST,
}

data class LocalSearchResult(
  val query: String,
  val filter: LocalFilter,
  val map: Map<LocalFilter, List<LocalItem>>,
)
