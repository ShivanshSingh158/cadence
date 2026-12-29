package echo.music.iad1tya.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import dagger.hilt.android.lifecycle.HiltViewModel
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.utils.AppleMusicAboutAlbum
import echo.music.iad1tya.utils.Wikipedia
import echo.music.iad1tya.utils.reportException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AlbumViewModel
@Inject
constructor(
  database: MusicDatabase,
  savedStateHandle: SavedStateHandle,
) : ViewModel() {
  val albumId = savedStateHandle.get<String>("albumId")!!
  val playlistId = MutableStateFlow("")
  val albumWithSongs =
    database.albumWithSongs(albumId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
  var otherVersions = MutableStateFlow<List<AlbumItem>>(emptyList())
  var releasesForYou = MutableStateFlow<List<AlbumItem>>(emptyList())
  var relatedVideos = MutableStateFlow<List<SongItem>>(emptyList())
  var relatedPlaylists = MutableStateFlow<List<PlaylistItem>>(emptyList())
  var copyrightLines = MutableStateFlow<List<String>>(emptyList())
  var description = MutableStateFlow<String?>(null)
  var descriptionRuns = MutableStateFlow<List<com.music.innertube.models.Run>?>(null)

  init {
    viewModelScope.launch {
      val album = database.album(albumId).first()
      if (album?.description != null) {
        description.value = album.description
      }
      if (albumId.startsWith("LOCAL_ALBUM_") || album?.album?.isLocal == true) {
        return@launch
      }
      YouTube.album(albumId)
        .onSuccess {
          playlistId.value = it.album.playlistId
          otherVersions.value = it.otherVersions
          releasesForYou.value = it.releasesForYou
          if (it.description != null) {
            description.value = it.description
          }
          descriptionRuns.value = it.descriptionRuns
          database.transaction {
            if (album == null) {
              insert(it)
            } else {
              update(album.album, it, album.artists)
            }
          }

          val albumArtists = it.album.artists
          val primaryArtistName =
            albumArtists?.firstOrNull()?.name
              ?: album?.artists?.firstOrNull()?.name
              ?: database.albumWithSongs(albumId).first()?.artists?.firstOrNull()?.name
          val albumTitle = it.album.title

          // Fetch missing artist thumbnails for ALL album artists so overlapping avatars render cleanly
          albumArtists?.take(3)?.forEach { artist ->
            artist.id?.let { artistId ->
              viewModelScope.launch(Dispatchers.IO) {
                val artistEntity = database.getArtistById(artistId)
                if (artistEntity?.thumbnailUrl == null) {
                  YouTube.artist(artistId).onSuccess { artistPage ->
                    database.query {
                      getArtistById(artistId)?.let { currentArtist ->
                        update(currentArtist, artistPage)
                      }
                    }
                  }
                }
              }
            }
          }

          // Parse © / ℗ lines if present in YouTube album description
          val parsedCopyright =
            it.description
              ?.lineSequence()
              ?.map { line -> line.trim() }
              ?.filter { line -> line.startsWith("©") || line.startsWith("℗") || line.startsWith("(C)") || line.startsWith("(P)") }
              ?.distinct()
              ?.toList()
              .orEmpty()
          if (parsedCopyright.isNotEmpty()) {
            copyrightLines.value = parsedCopyright
          } else {
            val firstSong = it.songs.firstOrNull()
            if (firstSong != null && !primaryArtistName.isNullOrBlank()) {
              viewModelScope.launch(Dispatchers.IO) {
                val mb =
                  echo.music.iad1tya.data.sources.metadata.MetadataEnrichmentRepository.getTrackMetadata(
                    songId = firstSong.id,
                    title = firstSong.title,
                    artist = primaryArtistName,
                    durationMs = firstSong.duration?.takeIf { d -> d > 0 }?.times(1000L),
                  )
                val label = mb?.recordLabel?.takeIf { l -> l.isNotBlank() }
                val year = mb?.releaseDate?.take(4)?.takeIf { y -> y.length == 4 && y.all(Char::isDigit) }
                if (label != null && copyrightLines.value.isEmpty()) {
                  copyrightLines.value =
                    listOf(
                      if (year != null) "℗ $year $label" else "℗ $label",
                    )
                }
              }
            }
          }

          // Fetch related music videos & YouTube Music mixes/playlists for Spotify-style bottom shelves
          if (!primaryArtistName.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
              val videoQuery = "$primaryArtistName $albumTitle official video"
              YouTube.search(videoQuery, YouTube.SearchFilter.FILTER_VIDEO)
                .onSuccess { res ->
                  val albumSongIds = it.songs.map { s -> s.id }.toSet()
                  val videos =
                    res.items
                      .filterIsInstance<SongItem>()
                      .distinctBy { v -> v.id }
                      .sortedByDescending { v -> v.id in albumSongIds }
                      .take(8)
                  relatedVideos.value = videos
                }
                .onFailure { err -> reportException(err) }
            }

            viewModelScope.launch(Dispatchers.IO) {
              val playlistQuery = "$primaryArtistName mix playlist"
              val featured =
                YouTube.search(playlistQuery, YouTube.SearchFilter.FILTER_FEATURED_PLAYLIST)
                  .getOrNull()
                  ?.items
                  ?.filterIsInstance<PlaylistItem>()
                  .orEmpty()
              val community =
                YouTube.search("$primaryArtistName $albumTitle", YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST)
                  .getOrNull()
                  ?.items
                  ?.filterIsInstance<PlaylistItem>()
                  .orEmpty()
              val combined =
                (featured + community)
                  .filter { p -> p.id != it.album.playlistId }
                  .distinctBy { p -> p.id }
                  .take(10)
              relatedPlaylists.value = combined
            }
          }

          if (description.value == null && descriptionRuns.value == null) {
            viewModelScope.launch(Dispatchers.IO) {
              val artistName =
                album?.artists?.firstOrNull()?.name
                  ?: database.albumWithSongs(albumId).first()?.artists?.firstOrNull()?.name
              val wikiDescription = Wikipedia.fetchAlbumInfo(it.album.title, artistName)
              if (wikiDescription != null) {
                description.value = wikiDescription
                val currentAlbum = database.album(albumId).first()
                if (currentAlbum != null) {
                  database.query { update(currentAlbum.album.copy(description = wikiDescription)) }
                }
              } else {
                val appleDescription =
                  AppleMusicAboutAlbum.fetchAlbumDescription(it.album.title, artistName)
                if (appleDescription != null) {
                  description.value = appleDescription
                  val currentAlbum = database.album(albumId).first()
                  if (currentAlbum != null) {
                    database.query {
                      update(currentAlbum.album.copy(description = appleDescription))
                    }
                  }
                }
              }
            }
          }
        }
        .onFailure {
          reportException(it)
          val appErr = echo.music.iad1tya.utils.AppError.from(it)
          if (appErr is echo.music.iad1tya.utils.AppError.HttpClientError && appErr.code == 404) {
            val albumToDelete = album?.album
            if (albumToDelete != null) {
              database.query { delete(albumToDelete) }
            }
          }
        }
    }
  }
}
