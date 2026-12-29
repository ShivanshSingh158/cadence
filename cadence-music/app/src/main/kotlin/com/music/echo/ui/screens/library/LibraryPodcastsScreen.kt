package echo.music.iad1tya.ui.screens.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.utils.PodcastShowStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.music.innertube.models.PlaylistItem
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.CONTENT_TYPE_HEADER
import echo.music.iad1tya.constants.CONTENT_TYPE_PLAYLIST
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.NavigationTitle
import echo.music.iad1tya.ui.component.YouTubeListItem
import echo.music.iad1tya.ui.component.continueListening
import echo.music.iad1tya.ui.component.rememberEpisodesInProgress
import echo.music.iad1tya.ui.component.toSongItem
import echo.music.iad1tya.viewmodels.PodcastsViewModel

/** Saved podcast shows; opening one shows its episodes. */
@Composable
fun LibraryPodcastsScreen(
  navController: NavController,
  onDeselect: () -> Unit,
  searchQuery: String = "",
  viewModel: PodcastsViewModel = hiltViewModel(),
) {
  val podcasts by viewModel.podcasts.collectAsStateWithLifecycle()
  val episodesInProgress = rememberEpisodesInProgress(limit = 10)
  val context = LocalContext.current
  val database = LocalDatabase.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  var selectedPodcast by remember { mutableStateOf<Playlist?>(null) }
  var selectedEpisode by remember { mutableStateOf<echo.music.iad1tya.utils.EpisodeProgress?>(null) }
  val allDbPlaylists by
    remember { database.playlists(echo.music.iad1tya.constants.PlaylistSortType.NAME, false) }
      .collectAsStateWithLifecycle(initialValue = emptyList())
  val yourEpisodesPlaylist =
    remember(allDbPlaylists) {
      allDbPlaylists.firstOrNull { LibraryClassifier.isYourEpisodes(it.playlist) }
    }
  val newEpisodesPlaylist =
    remember(allDbPlaylists) {
      allDbPlaylists.firstOrNull { LibraryClassifier.isNewEpisodes(it.playlist) }
    }
  val downloadUtil = echo.music.iad1tya.LocalDownloadUtil.current
  val liveDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()
  val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
  val downloadedSongs by
    remember(database) {
      database.downloadedSongs(echo.music.iad1tya.constants.SongSortType.CREATE_DATE, true)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
  val downloadedEpisodeCount =
    remember(downloadedSongs, liveDownloads, livePinnedIds) {
      downloadedSongs.count { s ->
        val isEp =
          echo.music.iad1tya.utils.PodcastProgress.isPodcastPlayback(
            echo.music.iad1tya.models.MediaMetadata(
              id = s.id,
              title = s.song.title,
              artists = s.artists.map { echo.music.iad1tya.models.MediaMetadata.Artist(it.id, it.name) },
              duration = s.song.duration,
              thumbnailUrl = s.thumbnailUrl,
            ),
            s.song.duration * 1000L,
          )
        isEp &&
          (s.id in livePinnedIds ||
            liveDownloads[s.id]?.state == androidx.media3.exoplayer.offline.Download.STATE_COMPLETED)
      }
    }
  val normalizedQuery = searchQuery.trim()
  val filteredPodcasts =
    remember(podcasts, normalizedQuery) {
      if (normalizedQuery.isEmpty()) podcasts
      else podcasts.filter { it.playlist.name.contains(normalizedQuery, ignoreCase = true) }
    }

  val snackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val lazyListState = rememberLazyListState()
  androidx.compose.runtime.LaunchedEffect(normalizedQuery) {
    if (lazyListState.firstVisibleItemIndex > 0) lazyListState.scrollToItem(0)
  }
  val headerItemCount =
    (if (normalizedQuery.isEmpty() && yourEpisodesPlaylist != null) 1 else 0) +
      (if (normalizedQuery.isEmpty() && newEpisodesPlaylist != null) 1 else 0) +
      (if (normalizedQuery.isEmpty() && downloadedEpisodeCount > 0) 1 else 0) +
      (if (episodesInProgress.isNotEmpty()) episodesInProgress.size + 1 else 0) +
      (if (filteredPodcasts.isNotEmpty() && episodesInProgress.isNotEmpty()) 1 else 0)
  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      state = lazyListState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      // Pinned podcast collections: Your Episodes & New Episodes
      if (normalizedQuery.isEmpty()) {
        yourEpisodesPlaylist?.let { ye ->
          val epCount = maxOf(ye.songCount, ye.playlist.remoteSongCount ?: 0)
          item(key = "podcast_your_episodes") {
            SpotifySmartCollectionRow(
              title = "Your Episodes",
              subtitle = if (epCount == 1) "1 episode" else if (epCount > 1) "$epCount episodes" else "Saved episodes",
              iconRes = R.drawable.playlist_play,
              gradientColors = listOf(androidx.compose.ui.graphics.Color(0xFF006450), echo.music.iad1tya.ui.theme.CadenceTokens.accent),
              isPinned = true,
              onClick = { navController.navigate("your_episodes") },
            )
          }
        }
        newEpisodesPlaylist?.let { ne ->
          val epCount = maxOf(ne.songCount, ne.playlist.remoteSongCount ?: 0)
          item(key = "podcast_new_episodes") {
            SpotifySmartCollectionRow(
              title = "New Episodes",
              subtitle = if (epCount == 1) "1 episode" else if (epCount > 1) "$epCount episodes" else "Latest from followed shows",
              iconRes = R.drawable.radio,
              gradientColors = listOf(androidx.compose.ui.graphics.Color(0xFF7C3AED), androidx.compose.ui.graphics.Color(0xFFEC4899)),
              isPinned = false,
              onClick = { navController.navigate(LibraryClassifier.playlistRoute(ne.playlist)) },
            )
          }
        }
        if (downloadedEpisodeCount > 0) {
          item(key = "podcast_downloaded_episodes") {
            SpotifySmartCollectionRow(
              title = "Downloaded Episodes",
              subtitle =
                if (downloadedEpisodeCount == 1) "1 episode offline"
                else "$downloadedEpisodeCount episodes offline",
              iconRes = R.drawable.offline,
              gradientColors =
                listOf(
                  androidx.compose.ui.graphics.Color(0xFF0E4D2F),
                  echo.music.iad1tya.ui.theme.CadenceTokens.positive,
                ),
              isPinned = false,
              onClick = { navController.navigate("downloaded_hub?filter=episodes") },
            )
          }
        }
      }

      continueListening(
        episodesInProgress,
        keyPrefix = "library",
        onEpisodeClick = { selectedEpisode = it },
      )

      if (filteredPodcasts.isNotEmpty() && episodesInProgress.isNotEmpty()) {
        item(key = "podcasts_title") {
          NavigationTitle(title = stringResource(R.string.filter_podcasts))
        }
      }

      if (filteredPodcasts.isEmpty() && episodesInProgress.isEmpty() && yourEpisodesPlaylist == null && newEpisodesPlaylist == null) {
        item(key = "empty_placeholder") {
          EmptyPlaceholder(
            icon = R.drawable.radio,
            text = stringResource(R.string.library_podcast_empty),
            modifier = Modifier.animateItem(),
          )
        }
      } else if (filteredPodcasts.isEmpty() && normalizedQuery.isNotEmpty()) {
        item(key = "empty_search") {
          EmptyPlaceholder(
            icon = R.drawable.search,
            text = "No podcasts match \"$normalizedQuery\"",
            modifier = Modifier.animateItem(),
          )
        }
      }

      items(items = filteredPodcasts, key = { it.id }, contentType = { CONTENT_TYPE_PLAYLIST }) { podcast ->
        val showId = podcast.playlist.browseId ?: return@items
        // Always from YouTube: shows saved by older builds also have a stale local copy.
        YouTubeListItem(
          item =
            PlaylistItem(
              id = showId,
              title = podcast.playlist.name,
              author = null,
              songCountText = "Podcast",
              thumbnail = podcast.playlist.thumbnailUrl ?: podcast.thumbnails.firstOrNull(),
              playEndpoint = null,
              shuffleEndpoint = null,
              radioEndpoint = null,
              isPodcast = true,
            ),
          isSwipeable = false,
          modifier =
            Modifier.animateItem().combinedClickable(
              onClick = {
                echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
                  navController = navController,
                  rawId = showId,
                )
              },
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                selectedPodcast = podcast
              },
            ),
        )
      }
    }

    SpotifyFastScroller(
      lazyListState = lazyListState,
      itemCount = filteredPodcasts.size,
      headerItemCount = headerItemCount,
      resetKey = normalizedQuery,
      labelForIndex = { idx ->
        filteredPodcasts.getOrNull(idx)?.playlist?.name?.firstOrNull()?.uppercaseChar()?.toString()
      },
    )
  }

  selectedEpisode?.let { ep ->
    echo.music.iad1tya.ui.screens.podcast.PodcastEpisodeDetailsSheet(
      episode = ep.toSongItem(),
      navController = navController,
      showTitle = ep.show,
      showBrowseId = ep.showBrowseId,
      onDismiss = { selectedEpisode = null },
    )
  }

  selectedPodcast?.let { podcast ->
    val showId = podcast.playlist.browseId
    val pinKey = "playlist:${podcast.id}"
    var isPinnedUnified by remember(pinKey) { mutableStateOf(false) }
    LaunchedEffect(pinKey) {
      isPinnedUnified =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
          LibraryActivityStore.isPinnedStatic(context, pinKey)
        }
    }
    LibraryPodcastActionSheet(
      title = podcast.playlist.name,
      subtitle = "Podcast",
      thumbnailUrl = podcast.playlist.thumbnailUrl ?: podcast.thumbnails.firstOrNull(),
      isPinned = isPinnedUnified,
      onStopFollowing = {
        val removedEntity = podcast.playlist
        val targetId = showId ?: podcast.id
        LibraryActivityStore.removeStatic(context, pinKey)
        scope.launch(Dispatchers.IO) {
          echo.music.iad1tya.podcast.PodcastFollowRepository.setFollowing(
            context = context,
            database = database,
            targetId = targetId,
            follow = false,
            displayName = removedEntity.name,
            thumbnailUrl = removedEntity.thumbnailUrl,
            deferRemoteMs = 4_000L,
            deferSpeedDialDbId = podcast.id,
          )
        }
        snackbarHostState?.let { host ->
          scope.launch {
            val res =
              host.showSnackbar(
                message = "Unfollowed ${removedEntity.name}",
                actionLabel = "Undo",
                duration = androidx.compose.material3.SnackbarDuration.Short,
              )
            if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
              scope.launch(Dispatchers.IO) {
                echo.music.iad1tya.podcast.PodcastFollowRepository.setFollowing(
                  context = context,
                  database = database,
                  targetId = targetId,
                  follow = true,
                  displayName = removedEntity.name,
                  thumbnailUrl = removedEntity.thumbnailUrl,
                )
              }
            }
          }
        }
      },
      onTogglePin = {
        val toggled = LibraryActivityStore.togglePinStatic(context, pinKey)
        if (!toggled && !isPinnedUnified) {
          echo.music.iad1tya.ui.component.showCadenceFeedback(
            message = "You can pin up to ${LibraryActivityStore.MAX_PINS} items",
            snackbarHostState = snackbarHostState,
            scope = scope,
            context = context,
          )
        }
      },
      onDismiss = { selectedPodcast = null },
    )
  }
}
