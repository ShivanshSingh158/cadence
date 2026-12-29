package echo.music.iad1tya.ui.screens.artist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.GridItemSize
import echo.music.iad1tya.constants.GridItemsSizeKey
import echo.music.iad1tya.constants.GridThumbnailHeight
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.YouTubeGridItem
import echo.music.iad1tya.ui.component.YouTubeListItem
import echo.music.iad1tya.ui.component.shimmer.GridItemPlaceHolder
import echo.music.iad1tya.ui.component.shimmer.ListItemPlaceHolder
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.viewmodels.ArtistItemsViewModel

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ArtistItemsScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: ArtistItemsViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val lazyListState = rememberLazyListState()
  val lazyGridState = rememberLazyGridState()
  val coroutineScope = rememberCoroutineScope()
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)

  val title by viewModel.title.collectAsStateWithLifecycle()
  val itemsPage by viewModel.itemsPage.collectAsStateWithLifecycle()
  val spotifyPlayCounts by viewModel.spotifyPlayCounts.collectAsStateWithLifecycle()

  LaunchedEffect(lazyListState) {
    snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.any { it.key == "loading" } }
      .collect { shouldLoadMore ->
        if (!shouldLoadMore) return@collect
        viewModel.loadMore()
      }
  }

  LaunchedEffect(lazyGridState) {
    snapshotFlow { lazyGridState.layoutInfo.visibleItemsInfo.any { it.key == "loading" } }
      .collect { shouldLoadMore ->
        if (!shouldLoadMore) return@collect
        viewModel.loadMore()
      }
  }

  if (itemsPage == null) {
    echo.music.iad1tya.ui.component.CadenceListShimmer(
      count = 8,
      modifier = Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current),
    )
  }

  if (itemsPage?.items?.firstOrNull() is SongItem) {
    val songItems =
      remember(itemsPage) { itemsPage?.items.orEmpty().distinctBy { it.id } }
    LazyColumn(
      state = lazyListState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      itemsIndexed(
        items = songItems,
        key = { _, it -> it.id },
      ) { index, item ->
        if (item is SongItem) {
          val isCurrent = mediaMetadata?.id == item.id
          val normTitle =
            remember(item.title) {
              echo.music.iad1tya.spotify.Spotify.normalizeTrackTitleForPlayCount(item.title)
            }
          val exactSpotifyCount =
            spotifyPlayCounts[normTitle]
              ?: spotifyPlayCounts[
                echo.music.iad1tya.spotify.Spotify.normalizeTrackTitleForPlayCount(
                  item.title.substringBefore("(").substringBefore(" - "),
                ),
              ]
          val countDisplay =
            remember(exactSpotifyCount, item.playsText) {
              when {
                exactSpotifyCount != null ->
                  echo.music.iad1tya.spotify.Spotify.formatExactPlayCount(exactSpotifyCount)
                !item.playsText.isNullOrBlank() -> item.playsText
                else -> null
              }
            }
          androidx.compose.foundation.layout.Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable {
                  if (item.id == mediaMetadata?.id) {
                    playerConnection.togglePlayPause()
                  } else {
                    playerConnection.playQueue(
                      YouTubeQueue(
                        item.endpoint ?: WatchEndpoint(videoId = item.id),
                        item.toMediaMetadata(),
                      ),
                    )
                  }
                }
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
          ) {
            Text(
              text = "${index + 1}",
              color =
                if (isCurrent) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp),
              fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
              textAlign = androidx.compose.ui.text.style.TextAlign.Center,
              modifier = Modifier.width(26.dp),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
            coil3.compose.AsyncImage(
              model = item.thumbnail,
              contentDescription = item.title,
              contentScale = androidx.compose.ui.layout.ContentScale.Crop,
              modifier =
                Modifier.size(48.dp)
                  .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
            androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
              Text(
                text = item.title,
                color =
                  if (isCurrent) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurface,
                fontSize = androidx.compose.ui.unit.TextUnit(15.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
              )
              androidx.compose.foundation.layout.Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp),
              ) {
                if (item.explicit) {
                  echo.music.iad1tya.ui.component.Icon.Explicit(
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    trailingSpacing = 0.dp,
                  )
                }
                if (item.isVideoSong) {
                  Text(
                    text = "Video •",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = androidx.compose.ui.unit.TextUnit(12.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                    maxLines = 1,
                  )
                }
                Text(
                  text = countDisplay ?: item.artists.joinToString(", ") { it.name },
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp),
                  maxLines = 1,
                  overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
              }
            }
            IconButton(
              onClick = {
                menuState.show {
                  YouTubeSongMenu(
                    song = item,
                    navController = navController,
                    onDismiss = menuState::dismiss,
                  )
                }
              },
            ) {
              Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      if (itemsPage?.continuation != null) {
        item(key = "loading") {
          echo.music.iad1tya.ui.component.CadenceListShimmer(count = 3)
        }
      }
    }
  } else {
    LazyVerticalGrid(
      state = lazyGridState,
      columns =
        GridCells.Adaptive(
          minSize = GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp,
        ),
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      items(items = itemsPage?.items.orEmpty().distinctBy { it.id }, key = { it.id }) { item ->
        YouTubeGridItem(
          item = item,
          isActive =
            when (item) {
              is SongItem -> mediaMetadata?.id == item.id
              is AlbumItem -> mediaMetadata?.album?.id == item.id
              else -> false
            },
          isPlaying = isPlaying,
          fillMaxWidth = true,
          coroutineScope = coroutineScope,
          modifier =
            Modifier.combinedClickable(
                onClick = {
                  when (item) {
                    is SongItem ->
                      playerConnection.playQueue(
                        YouTubeQueue(
                          item.endpoint ?: WatchEndpoint(videoId = item.id),
                          item.toMediaMetadata(),
                        ),
                      )
                    is AlbumItem -> navController.navigate("album/${item.id}")
                    is ArtistItem -> navController.navigate("artist/${item.id}")
                    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
                  }
                },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    when (item) {
                      is SongItem ->
                        YouTubeSongMenu(
                          song = item,
                          navController = navController,
                          onDismiss = menuState::dismiss,
                        )
                      is AlbumItem ->
                        YouTubeAlbumMenu(
                          albumItem = item,
                          navController = navController,
                          onDismiss = menuState::dismiss,
                        )
                      is ArtistItem ->
                        YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
                      is PlaylistItem ->
                        YouTubePlaylistMenu(
                          playlist = item,
                          coroutineScope = coroutineScope,
                          onDismiss = menuState::dismiss,
                        )
                    }
                  }
                },
              )
              .animateItem(),
        )
      }

      if (itemsPage?.continuation != null) {
        item(key = "loading", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
          echo.music.iad1tya.ui.component.CadenceGridShimmer(
            rows = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).animateItem(),
          )
        }
      }
    }
  }

  TopAppBar(
    title = { Text(title) },
    navigationIcon = {
      IconButton(
        onClick = navController::navigateUp,
        onLongClick = navController::backToMain,
      ) {
        Icon(
          painterResource(R.drawable.arrow_back),
          contentDescription = "Back",
        )
      }
    },
  )
}
