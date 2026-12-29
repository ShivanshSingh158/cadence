package echo.music.iad1tya.ui.screens.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.CONTENT_TYPE_LIST
import echo.music.iad1tya.constants.ListItemHeight
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.AlbumListItem
import echo.music.iad1tya.ui.component.ArtistListItem
import echo.music.iad1tya.ui.component.ChipsRow
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.PlaylistListItem
import echo.music.iad1tya.ui.component.SongListItem
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.viewmodels.LocalFilter
import echo.music.iad1tya.viewmodels.LocalSearchViewModel
import kotlinx.coroutines.flow.drop

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LocalSearchScreen(
  query: String,
  navController: NavController,
  onDismiss: () -> Unit,
  isFromCache: Boolean = false,
  pureBlack: Boolean,
  isPodcastMode: Boolean? = null,
  viewModel: LocalSearchViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val searchFilter by viewModel.filter.collectAsStateWithLifecycle()
  val result by viewModel.result.collectAsStateWithLifecycle()

  val lazyListState = rememberLazyListState()

  LaunchedEffect(Unit) {
    snapshotFlow { lazyListState.firstVisibleItemScrollOffset }
      .drop(1)
      .collect { keyboardController?.hide() }
  }

  LaunchedEffect(query) { viewModel.query.value = query }
  LaunchedEffect(isPodcastMode) {
    viewModel.isPodcastMode.value = isPodcastMode
    if (isPodcastMode == true && (viewModel.filter.value == LocalFilter.ALBUM || viewModel.filter.value == LocalFilter.ARTIST)) {
      viewModel.filter.value = LocalFilter.ALL
    }
  }

  val configuration = LocalWindowInfo.current
  val isLandscape = configuration.containerSize.width > configuration.containerSize.height

  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val searchCanvasBg =
    when {
      isNothing -> nothingTokens.canvas
      pureBlack -> Color.Black
      else -> MaterialTheme.colorScheme.background
    }

  LazyColumn(
    state = lazyListState,
    contentPadding =
      LocalPlayerAwareWindowInsets.current
        .only(WindowInsetsSides.Bottom)
        .union(WindowInsets.ime)
        .asPaddingValues(),
    modifier =
      Modifier.fillMaxSize().background(searchCanvasBg).let { base ->
        if (isLandscape) {
          base.windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
        } else base
      },
  ) {
    stickyHeader {
      Box(
        modifier = Modifier.fillMaxWidth().background(searchCanvasBg),
      ) {
        ChipsRow(
          chips =
            if (isPodcastMode == true) {
              listOf(
                LocalFilter.ALL to stringResource(R.string.filter_all),
                LocalFilter.SONG to stringResource(R.string.filter_episodes),
                LocalFilter.PLAYLIST to stringResource(R.string.filter_podcasts),
              )
            } else {
              listOf(
                LocalFilter.ALL to stringResource(R.string.filter_all),
                LocalFilter.SONG to stringResource(R.string.filter_songs),
                LocalFilter.ALBUM to stringResource(R.string.filter_albums),
                LocalFilter.ARTIST to stringResource(R.string.filter_artists),
                LocalFilter.PLAYLIST to stringResource(R.string.filter_playlists),
              )
            },
          currentValue = searchFilter,
          onValueUpdate = { viewModel.filter.value = it },
        )
      }
    }

    result.map.forEach { (filter, items) ->
      if (result.filter == LocalFilter.ALL) {
        item(key = filter) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .height(ListItemHeight)
                .clickable { viewModel.filter.value = filter }
                .padding(start = 12.dp, end = 18.dp),
          ) {
            val sectionTitle =
              when (filter) {
                LocalFilter.SONG ->
                  stringResource(
                    if (isPodcastMode == true) R.string.filter_episodes else R.string.filter_songs,
                  )
                LocalFilter.ALBUM -> stringResource(R.string.filter_albums)
                LocalFilter.ARTIST -> stringResource(R.string.filter_artists)
                LocalFilter.PLAYLIST ->
                  stringResource(
                    if (isPodcastMode == true) R.string.filter_podcasts else R.string.filter_playlists,
                  )
                LocalFilter.ALL -> error("")
              }
            Text(
              text = if (isNothing) sectionTitle.uppercase() else sectionTitle,
              style =
                if (isNothing) NothingTextStyles.sectionHeader
                else MaterialTheme.typography.titleLarge,
              color =
                if (isNothing) nothingTokens.textPrimary
                else androidx.compose.material3.LocalContentColor.current,
              modifier = Modifier.weight(1f),
            )

            Icon(
              painter = painterResource(R.drawable.navigate_next),
              contentDescription = null,
              tint =
                if (isNothing) nothingTokens.textSecondary
                else androidx.compose.material3.LocalContentColor.current,
            )
          }
        }
      }

      val distinctItems = items.distinctBy { "${it::class.java.simpleName}_${it.id}" }
      itemsIndexed(
        items = distinctItems,
        key = { _, it -> "${it::class.java.simpleName}_${it.id}" },
        contentType = { _, _ -> CONTENT_TYPE_LIST },
      ) { idx, item ->
        when (item) {
          is Song ->
            SongListItem(
              song = item,
              showInLibraryIcon = true,
              isActive = item.id == mediaMetadata?.id,
              isPlaying = isPlaying,
              shape = listItemShape(idx, distinctItems.size),
              trailingContent = {
                IconButton(
                  onClick = {
                    menuState.show {
                      SongMenu(
                        originalSong = item,
                        navController = navController,
                        onDismiss = {
                          onDismiss()
                          menuState.dismiss()
                        },
                        isFromCache = isFromCache,
                      )
                    }
                  },
                ) {
                  Icon(
                    painter = painterResource(R.drawable.more_vert),
                    contentDescription = null,
                  )
                }
              },
              modifier =
                Modifier.combinedClickable(
                    onClick = {
                      if (item.id == mediaMetadata?.id) {
                        playerConnection.togglePlayPause()
                      } else {
                        val songs =
                          result.map
                            .getOrDefault(LocalFilter.SONG, emptyList())
                            .filterIsInstance<Song>()
                            .map { it.toMediaItem() }
                        playerConnection.playQueue(
                          ListQueue(
                            title = context.getString(R.string.queue_searched_songs),
                            items = songs,
                            startIndex = songs.indexOfFirst { it.mediaId == item.id }.coerceAtLeast(0),
                          ),
                        )
                      }
                    },
                    onLongClick = {
                      menuState.show {
                        SongMenu(
                          originalSong = item,
                          navController = navController,
                          onDismiss = {
                            onDismiss()
                            menuState.dismiss()
                          },
                          isFromCache = isFromCache,
                        )
                      }
                    },
                  )
                  .animateItem(),
            )
          is Album ->
            AlbumListItem(
              album = item,
              isActive = item.id == mediaMetadata?.album?.id,
              isPlaying = isPlaying,
              modifier =
                Modifier.clickable {
                    onDismiss()
                    navController.navigate(
                      echo.music.iad1tya.ui.screens.library.LibraryClassifier.albumRoute(item.id),
                    ) { launchSingleTop = true }
                  }
                  .animateItem(),
            )
          is Artist ->
            ArtistListItem(
              artist = item,
              modifier =
                Modifier.clickable {
                    onDismiss()
                    navController.navigate(
                      echo.music.iad1tya.ui.screens.library.LibraryClassifier.artistRoute(
                        item.id,
                        item.artist.name,
                      ),
                    ) { launchSingleTop = true }
                  }
                  .animateItem(),
            )
          is Playlist ->
            PlaylistListItem(
              playlist = item,
              modifier =
                Modifier.clickable {
                    onDismiss()
                    navController.navigate(
                      echo.music.iad1tya.ui.screens.library.LibraryClassifier.playlistRoute(
                        item.playlist,
                      ),
                    ) { launchSingleTop = true }
                  }
                  .animateItem(),
            )
        }
      }
    }

    if (result.query.isNotEmpty() && result.map.isEmpty()) {
      item(key = "no_result") {
        EmptyPlaceholder(
          icon = R.drawable.search,
          text = stringResource(R.string.no_results_found),
        )
      }
    }
  }
}
