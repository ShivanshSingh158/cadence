package echo.music.iad1tya.ui.screens.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import echo.music.iad1tya.podcast.PodcastFollowRepository
import echo.music.iad1tya.podcast.PodcastIdNormalizer
import echo.music.iad1tya.podcast.ShowChannelLinkStore
import echo.music.iad1tya.utils.PodcastShowStore

/** Source filter shown inside the Library header chip (replaces the broken `SPOTIFY` redirect). */
enum class LibrarySourceFilter(val label: String) {
  ALL("All sources"),
  ON_DEVICE("On device"),
  YOUTUBE_MUSIC("YouTube Music"),
  SPOTIFY("Spotify"),
}

/** Dedicated DataStore keys for Library filtering, visibility toggles, and independent Mix view mode. */
object LibraryFilterPrefs {
  val LibrarySourceFilterKey = stringPreferencesKey("library_source_filter_v1")
  val ShowSpotifyPlaylistsKey = booleanPreferencesKey("library_show_spotify_playlists_v1")
  val ShowYouTubePlaylistsKey = booleanPreferencesKey("library_show_yt_playlists_v1")
  /** Decoupled from `AlbumViewTypeKey` so toggling List/Grid in `All` never mutates `Albums`! */
  val MixViewTypeKey = stringPreferencesKey("library_mix_view_type_v1")
}

/** Pure source filter predicate for playlists inside `LibraryMixScreen`. */
fun matchesPlaylistSource(
  playlist: echo.music.iad1tya.db.entities.Playlist,
  prefShowIds: Set<String>,
  sourceFilter: LibrarySourceFilter,
  showSpotifyPlaylists: Boolean,
  showYouTubePlaylists: Boolean,
): Boolean {
  val e = playlist.playlist
  val count = maxOf(playlist.songCount, e.remoteSongCount ?: 0)
  val isRemoteEmptyGhost =
    !e.isLocal && !e.isEditable && count == 0 && !LibraryClassifier.isPodcastShow(e, prefShowIds)
  if (
    LibraryClassifier.isYourEpisodes(e) ||
      LibraryClassifier.isNewEpisodes(e) ||
      LibraryClassifier.isSpotifyYourEpisodes(e) ||
      isRemoteEmptyGhost
  ) {
    return false
  }
  val isSp = LibraryClassifier.isSpotifyPlaylist(e)
  val isYt = !isSp && !e.isLocal && !e.browseId.isNullOrBlank()
  val isLocal = e.isLocal || e.browseId.isNullOrBlank()
  val visibilityOk =
    when {
      isSp -> showSpotifyPlaylists
      isYt -> showYouTubePlaylists
      else -> true
    }
  val sourceOk =
    when (sourceFilter) {
      LibrarySourceFilter.ALL -> true
      LibrarySourceFilter.ON_DEVICE -> isLocal
      LibrarySourceFilter.YOUTUBE_MUSIC -> isYt
      LibrarySourceFilter.SPOTIFY -> isSp
    }
  return visibilityOk && sourceOk
}

/** Pure source filter predicate for artists inside `LibraryMixScreen`. */
fun matchesArtistSource(
  artist: echo.music.iad1tya.db.entities.Artist,
  sourceFilter: LibrarySourceFilter,
): Boolean {
  val isSp = LibraryClassifier.isSpotifyArtist(artist.id)
  val isLocal = artist.artist.isLocal
  val isYt = !isSp && !isLocal
  return when (sourceFilter) {
    LibrarySourceFilter.ALL -> true
    LibrarySourceFilter.ON_DEVICE -> isLocal
    LibrarySourceFilter.YOUTUBE_MUSIC -> isYt
    LibrarySourceFilter.SPOTIFY -> isSp
  }
}

/** Pure source filter predicate for albums inside `LibraryMixScreen`. */
fun matchesAlbumSource(
  album: echo.music.iad1tya.db.entities.Album,
  sourceFilter: LibrarySourceFilter,
): Boolean {
  val isSp = LibraryClassifier.isSpotifyAlbum(album.id)
  val isLocal = album.album.isLocal
  val isYt = !isSp && !isLocal
  return when (sourceFilter) {
    LibrarySourceFilter.ALL -> true
    LibrarySourceFilter.ON_DEVICE -> isLocal
    LibrarySourceFilter.YOUTUBE_MUSIC -> isYt
    LibrarySourceFilter.SPOTIFY -> isSp
  }
}

/**
 * Shared canonical podcast show ID set used across `LibraryMixScreen`, `LibraryPlaylistsScreen`,
 * `LibraryPodcastsScreen`, and `LibraryDownloadedScreen` (replaces 3 copy-pasted loaders).
 */
@Composable
fun rememberPrefShowIds(): Set<String> {
  val context = LocalContext.current
  val store = remember(context) { PodcastShowStore.currentInstance() }
  val storeIds =
    store?.ids?.collectAsStateWithLifecycle()?.value ?: emptySet()
  val followedKeys by PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
  val links by ShowChannelLinkStore.showToChannel.collectAsStateWithLifecycle()
  return remember(storeIds, followedKeys, links) {
    buildSet {
      (storeIds + followedKeys).forEach { raw ->
        val clean = PodcastIdNormalizer.canonicalKey(raw)
        if (clean.isNotBlank()) {
          add(raw)
          add(clean)
          addAll(ShowChannelLinkStore.relatedKeys(clean, snapshot = links))
        }
      }
    }
  }
}
