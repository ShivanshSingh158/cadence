package echo.music.iad1tya.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.PlaybackContext
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.spotify.SpotifyMapper
import echo.music.iad1tya.spotify.SpotifySessionManager
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.ui.screens.home.SpotifyHomeFeedCard
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.viewmodels.HomeViewModel
import com.music.innertube.models.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shared tap handler for Spotify Home cards across both the Home shelf rows and the
 * 2-column "Show all" grid screen.
 */
fun openSpotifyHomeItem(
  item: SpotifyHomeFeedItem,
  navController: NavController,
  context: Context,
  scope: CoroutineScope,
) {
  when (item) {
    is SpotifyHomeFeedItem.Playlist -> {
      val encTitle = Uri.encode(item.name)
      val encCover = Uri.encode(item.imageUrl.orEmpty())
      navController.navigate("spotify_playlist/${item.id}?title=$encTitle&cover=$encCover")
    }
    is SpotifyHomeFeedItem.Album -> {
      val query =
        listOf(item.name, item.artists.joinToString(" ") { it.name })
          .filter { it.isNotBlank() }
          .joinToString(" ")
      val encTitle = Uri.encode(item.name)
      val encCover = Uri.encode(item.imageUrl.orEmpty())
      scope.launch {
        val ytAlbumId =
          withContext(Dispatchers.IO) {
            runCatching {
              YouTube.search(query, YouTube.SearchFilter.FILTER_ALBUM)
                .getOrNull()
                ?.items
                ?.filterIsInstance<AlbumItem>()
                ?.firstOrNull()
                ?.id
            }.getOrNull()
          }
        if (!ytAlbumId.isNullOrBlank()) {
          // Open in Cadence's native AlbumScreen for full tracklist, credits & swipe actions.
          navController.navigate("album/$ytAlbumId")
        } else {
          // Fallback to Spotify album screen only if YouTube Music has no matching album.
          navController.navigate("spotify_album/${item.id}?title=$encTitle&cover=$encCover")
        }
      }
    }
    is SpotifyHomeFeedItem.Artist -> {
      val query = item.name.trim()
      if (query.isBlank()) return
      scope.launch {
        val artistId =
          withContext(Dispatchers.IO) {
            runCatching {
              YouTube.search(query, YouTube.SearchFilter.FILTER_ARTIST)
                .getOrNull()
                ?.items
                ?.filterIsInstance<ArtistItem>()
                ?.firstOrNull()
                ?.id
            }.getOrNull()
          }
        if (!artistId.isNullOrBlank()) {
          navController.navigate("artist/$artistId")
        } else {
          showCadenceFeedback(message = "Couldn't open artist", context = context)
        }
      }
    }
    is SpotifyHomeFeedItem.Track -> {
      val query =
        listOf(item.name, item.artists.joinToString(" ") { it.name })
          .filter { it.isNotBlank() }
          .joinToString(" ")
      if (query.isBlank()) return
      navController.navigate("search/${Uri.encode(query)}")
    }
    is SpotifyHomeFeedItem.Generic -> {
      val rawUri = item.actionUri ?: item.uri
      when {
        rawUri.startsWith("spotify:playlist:") -> {
          val id = rawUri.substringAfterLast(":")
          navController.navigate(
            "spotify_playlist/$id?title=${Uri.encode(item.name)}&cover=${Uri.encode(item.imageUrl.orEmpty())}",
          )
        }
        rawUri.startsWith("spotify:album:") -> {
          val id = rawUri.substringAfterLast(":")
          navController.navigate(
            "spotify_album/$id?title=${Uri.encode(item.name)}&cover=${Uri.encode(item.imageUrl.orEmpty())}",
          )
        }
        rawUri.startsWith("spotify:artist:") -> {
          val query = item.name.trim()
          if (query.isNotBlank()) navController.navigate("search/${Uri.encode(query)}")
        }
        rawUri.startsWith("spotify:genre:") || rawUri.startsWith("spotify:page:") -> {
          navController.navigate("spotify_mood/${Uri.encode(item.name)}?uri=${Uri.encode(rawUri)}")
        }
        item.name.isNotBlank() -> {
          navController.navigate("search/${Uri.encode(item.name)}")
        }
      }
    }
  }
}

/**
 * Resolves a Spotify Home playlist's top tracks and starts playback directly on the main
 * `PlayerConnection` (matching Spotify's white circular Play button on Featured Preview Cards).
 */
fun playSpotifyPlaylistDirectly(
  playlist: SpotifyHomeFeedItem.Playlist,
  playerConnection: PlayerConnection?,
  context: Context,
  scope: CoroutineScope,
  onLoadingChanged: (Boolean) -> Unit = {},
  onStarted: () -> Unit = {},
) {
  if (playerConnection == null || playlist.id.isBlank()) return
  onLoadingChanged(true)
  scope.launch {
    val resolvedItems =
      withContext(Dispatchers.IO) {
        runCatching {
          SpotifySessionManager.getValidAccessToken(context)
          val spotifyTracks =
            Spotify.playlistTracks(playlistId = playlist.id, limit = 15, offset = 0)
              .getOrNull()
              ?.items
              .orEmpty()
              .mapNotNull { it.track }
              .filter { it.name.isNotBlank() }
              .take(8)
          if (spotifyTracks.isEmpty()) return@runCatching emptyList()
          coroutineScope {
            spotifyTracks.map { tr ->
              async {
                val query =
                  SpotifyMapper.buildSearchQuery(tr)
                    .ifBlank { "${tr.name} ${tr.artists.joinToString(" ") { it.name }}".trim() }
                runCatching {
                  YouTube.search(query, YouTube.SearchFilter.FILTER_SONG, setLogin = false)
                    .getOrNull()
                    ?.items
                    ?.filterIsInstance<SongItem>()
                    ?.firstOrNull()
                    ?.toMediaMetadata()
                    ?.toMediaItem()
                }.getOrNull()
              }
            }.awaitAll().filterNotNull()
          }
        }.getOrDefault(emptyList())
      }
    onLoadingChanged(false)
    if (resolvedItems.isNotEmpty()) {
      playerConnection.playQueue(
        ListQueue(
          title = playlist.name,
          items = resolvedItems,
          startIndex = 0,
          sourceKey = "spotify-playlist:${playlist.id}",
          playbackContext =
            PlaybackContext(
              type = PlaybackContext.TYPE_PLAYLIST_SPOTIFY,
              id = playlist.id,
              title = playlist.name,
              subtitle = playlist.ownerName?.takeIf { it.isNotBlank() } ?: "Spotify",
              thumbnailUrl = playlist.imageUrl,
            ),
        ),
      )
      onStarted()
    } else {
      showCadenceFeedback(message = "Couldn't load playlist tracks", context = context)
    }
  }
}

/**
 * Full 2-column "Show all" grid view for any Spotify Home music section (Mixes, Playlists,
 * Radios, Made for you, Your top artists, New releases).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyHomeSectionScreen(
  navController: NavController,
  sectionKey: String,
  viewModel: HomeViewModel = echo.music.iad1tya.LocalHomeViewModel.current ?: hiltViewModel(),
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sections by viewModel.spotifyHomeSections.collectAsStateWithLifecycle()
  val genreSections by viewModel.selectedGenreSections.collectAsStateWithLifecycle()

  val section =
    remember(sections, genreSections, sectionKey) {
      (sections + genreSections).firstOrNull {
        it.sectionUri == sectionKey || it.title.orEmpty().equals(sectionKey, ignoreCase = true)
      } ?: viewModel.spotifyBrowseRepository.findCachedSectionByKey(sectionKey)
    }

  val bottomPadding =
    LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
  val titleText = section?.title?.takeIf { it.isNotBlank() } ?: "Discover"
  val accentColor =
    remember(section, titleText) {
      val firstHex =
        section?.items
          ?.filterIsInstance<SpotifyHomeFeedItem.Playlist>()
          ?.firstOrNull { !it.extractedColorHex.isNullOrBlank() }
          ?.extractedColorHex
      echo.music.iad1tya.ui.screens.discovery.resolveDiscoveryAccent(firstHex, titleText)
    }
  val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
  val collapsed by remember {
    androidx.compose.runtime.derivedStateOf {
      gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 90
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryBackdrop(accentColor = accentColor)
    if (section == null || section.items.isEmpty()) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().padding(bottom = bottomPadding),
      ) {
        echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryEmptyState(
          message = "Nothing to show here yet. Pull to refresh Home after connecting Spotify.",
        )
      }
    } else {
      val paneW = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current
      val sectionCols =
        echo.music.iad1tya.ui.adaptive.adaptiveGridColumns(
          paneWidthDp = paneW,
          minTileWidth = 156.dp,
          minColumns = 2,
          maxColumns = 6,
          horizontalPadding = 24.dp,
          spacing = 12.dp,
        )
      LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(sectionCols),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item(
          key = "home_sec_hero",
          span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
        ) {
          echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryHeroHeader(
            title = titleText,
            subtitle = "${section.items.size} items",
            accentColor = accentColor,
          )
        }
        items(
          count = section.items.size,
          key = { idx ->
            val it = section.items[idx]
            "${idx}_${it.uri.ifBlank { it::class.simpleName.orEmpty() }}"
          },
        ) { idx ->
          val item = section.items[idx]
          Box(modifier = Modifier.padding(horizontal = 4.dp)) {
            SpotifyHomeFeedCard(
              item = item,
              onClick = { openSpotifyHomeItem(item, navController, context, scope) },
            )
          }
        }
      }
    }
    val onShare =
      echo.music.iad1tya.ui.screens.discovery.rememberDiscoveryShareAction(
        title = titleText,
        thumbnailUrl =
          section?.items.orEmpty()
            .asSequence()
            .mapNotNull { item ->
              when (item) {
                is echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Playlist -> item.imageUrl
                is echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Album -> item.imageUrl
                is echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Artist -> item.imageUrl
                is echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Track -> item.imageUrl
                else -> null
              }?.takeIf { it.isNotBlank() }
            }
            .firstOrNull(),
      )
    echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryTopBar(
      title = titleText,
      accentColor = accentColor,
      collapsed = collapsed,
      onBack = { navController.navigateUp() },
      onShare = onShare,
    )
  }
}
