package echo.music.iad1tya.ui.screens.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.utils.YouTubeUrlParser
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.PauseSearchHistoryKey
import echo.music.iad1tya.constants.SuggestionItemHeight
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.models.toSongEntity
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.YouTubeListItem
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.getGroupedShape
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.viewmodels.OnlineSearchSuggestionViewModel
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalComposeUiApi::class,
  ExperimentalMaterial3Api::class,
  FlowPreview::class,
)
@Composable
fun OnlineSearchScreen(
  query: String,
  onQueryChange: (TextFieldValue) -> Unit,
  navController: NavController,
  onSearch: (String) -> Unit,
  onDismiss: () -> Unit,
  pureBlack: Boolean,
  podcastSearchMode: Boolean = false,
  viewModel: OnlineSearchSuggestionViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return

  val scope = rememberCoroutineScope()

  val haptic = LocalHapticFeedback.current
  val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val coroutineScope = rememberCoroutineScope()
  val viewState by viewModel.viewState.collectAsStateWithLifecycle()
  val savingItemIds = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
  var showClearConfirm by remember { mutableStateOf(false) }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text(stringResource(R.string.clear_search_history)) },
      text = { Text(stringResource(R.string.clear_search_history_confirm)) },
      confirmButton = {
        TextButton(
          onClick = {
            showClearConfirm = false
            RecentSearchOpenedStore.clearAll(context)
          },
        ) {
          Text("Clear")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) {
          Text("Cancel")
        }
      },
    )
  }

  val lazyListState = rememberLazyListState()
  val liveChannelsState =
    remember { androidx.compose.runtime.mutableStateOf<List<com.music.innertube.NewPipeChannelSearchItem>>(emptyList()) }
  // Subscribe once instead of re-querying Room on every keystroke.
  val liveLibraryPlaylists by
    remember(database) {
      database.playlistsByCreateDateAsc()
    }.collectAsStateWithLifecycle(initialValue = emptyList())
  val matchedLibraryPlaylists =
    remember(liveLibraryPlaylists, query) {
      val q = query.trim().lowercase()
      if (q.length < 2) emptyList()
      else liveLibraryPlaylists.filter { it.playlist.name.lowercase().contains(q) }.take(2)
    }

  val livePodcastItemsState =
    remember { androidx.compose.runtime.mutableStateOf<List<YTItem>>(emptyList()) }

  LaunchedEffect(query, podcastSearchMode) {
    val trimmed = query.trim()
    if (podcastSearchMode && trimmed.length >= 2 && !YouTubeUrlParser.isYouTubeUrl(trimmed)) {
      kotlinx.coroutines.delay(180L)
      val found = echo.music.iad1tya.podcast.PodcastContentRepository.searchChannels(trimmed)
      val normQ = trimmed.lowercase().replace(Regex("""\s+"""), "")
      val tokens = trimmed.lowercase().split(Regex("""\s+""")).filter { it.length >= 2 }
      liveChannelsState.value =
        found.filter { ch ->
          val chLower = ch.name.trim().lowercase()
          val normName = chLower.replace(Regex("""\s+"""), "")
          !ch.name.trim().endsWith("- Topic", ignoreCase = true) &&
            (normName.contains(normQ) || normQ.contains(normName) || tokens.any { chLower.contains(it) })
        }.take(10)

      val podResults =
        runCatching {
          com.music.innertube.YouTube.search(trimmed, com.music.innertube.YouTube.SearchFilter.FILTER_PODCAST)
            .getOrNull()?.items.orEmpty()
        }.getOrDefault(emptyList())
      val epResults =
        if (podResults.size < 4) {
          runCatching {
            com.music.innertube.YouTube.search(trimmed, com.music.innertube.YouTube.SearchFilter.FILTER_EPISODE)
              .getOrNull()?.items.orEmpty()
          }.getOrDefault(emptyList())
        } else {
          emptyList()
        }
      livePodcastItemsState.value = (podResults + epResults).distinctBy { it.id }.take(12)
    } else {
      liveChannelsState.value = emptyList()
      livePodcastItemsState.value = emptyList()
    }
  }

  LaunchedEffect(Unit) {
    snapshotFlow { lazyListState.firstVisibleItemScrollOffset }
      .drop(1)
      .collect { keyboardController?.hide() }
  }

  LaunchedEffect(query) {
    if (YouTubeUrlParser.isYouTubeUrl(query)) {
      viewModel.query.value = query
    } else {
      // Short: a request for every few letters, and none cancels the one before it.
      kotlinx.coroutines.delay(100L)
      viewModel.query.value = query
    }
  }

  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val canvasBg =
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
    modifier = Modifier.fillMaxSize().background(canvasBg),
  ) {
    if (query.isBlank()) {
      if (viewState.recentItems.isNotEmpty()) {
        item(key = "recents_header") {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 10.dp)
                .animateItem(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = if (isNothing) "RECENTS" else "Recents",
              style =
                if (isNothing) NothingTextStyles.sectionHeader
                else
                  MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.35).sp,
                  ),
              color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface,
            )
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showClearConfirm = true
                  }
                  .padding(horizontal = 8.dp),
            ) {
              Text(
                text = if (isNothing) "CLEAR ALL" else "Clear all",
                style =
                  if (isNothing) NothingTextStyles.monoBadge
                  else
                    MaterialTheme.typography.labelLarge.copy(
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Medium,
                    ),
                color =
                  if (isNothing) nothingTokens.textSecondary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        items(
          items = viewState.recentItems,
          key = { "recent_${it.id}" },
          contentType = { "recent_item" },
        ) { item ->
          val isActive =
            when (item) {
              is SongItem -> mediaMetadata?.id == item.id
              is AlbumItem -> mediaMetadata?.album?.id == item.id
              else -> false
            }
          val dbSong by
            remember(item.id) {
                if (item is SongItem) database.song(item.id) else flowOf(null)
              }
              .collectAsStateWithLifecycle(initialValue = null)
          val dbAlbum by
            remember(item.id) {
                if (item is AlbumItem) database.album(item.id) else flowOf(null)
              }
              .collectAsStateWithLifecycle(initialValue = null)
          val dbPlaylist by
            remember(item.id) {
                if (item is PlaylistItem) database.playlistByBrowseId(item.id) else flowOf(null)
              }
              .collectAsStateWithLifecycle(initialValue = null)
          val dbArtist by
            remember(item.id) {
                if (item is ArtistItem) database.artist(item.id) else flowOf(null)
              }
              .collectAsStateWithLifecycle(initialValue = null)
          val isSaved =
            when (item) {
              is SongItem -> dbSong?.song?.liked == true
              is AlbumItem -> dbAlbum?.album?.bookmarkedAt != null
              is PlaylistItem -> dbPlaylist?.playlist?.bookmarkedAt != null
              is ArtistItem -> dbArtist?.artist?.bookmarkedAt != null
            }
          val showSavedInSheet = androidx.compose.runtime.remember(item.id) { androidx.compose.runtime.mutableStateOf(false) }

          if (showSavedInSheet.value && item is SongItem) {
            echo.music.iad1tya.ui.menu.AddToPlaylistDialog(
              isVisible = true,
              targetSongIds = listOf(item.id),
              targetMetadata = item.toMediaMetadata(),
              onGetSong = { _ ->
                val media = item.toMediaMetadata()
                database.query { insert(media) }
                listOf(item.id)
              },
              onDismiss = { showSavedInSheet.value = false },
            )
          }

          val recentRowContent: @Composable () -> Unit = {
            SpotifyRecentItemRow(
              item = item,
              isActive = isActive,
              isLiked = isSaved,
              accentColor = echo.music.iad1tya.ui.theme.CadenceTokens.accent,
              onClick = {
              if (!pauseSearchHistory) {
                RecentSearchOpenedStore.record(context, item)
              }
              when (item) {
                is SongItem -> {
                  if (item.id == mediaMetadata?.id) {
                    playerConnection.togglePlayPause()
                  } else if (item.isPodcastEpisode || echo.music.iad1tya.utils.PodcastProgress.isPodcastPlayback(item.toMediaMetadata(), (item.duration ?: 0) * 1000L)) {
                    val resumePos = echo.music.iad1tya.utils.PodcastProgress.get(item.id)?.takeIf { !it.finished }?.positionMs ?: 0L
                    onDismiss()
                    playerConnection.playQueue(
                      echo.music.iad1tya.playback.queues.ListQueue(
                        title = item.title,
                        items = listOf(item.toMediaMetadata().toMediaItem()),
                        startIndex = 0,
                        position = resumePos,
                      ),
                    )
                  } else {
                    onDismiss()
                    playerConnection.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
                  }
                }
                is AlbumItem -> {
                  navController.navigate("album/${item.id}")
                  onDismiss()
                }
                is ArtistItem -> {
                  navController.navigate("artist/${item.id}")
                  onDismiss()
                }
                is PlaylistItem -> {
                  echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
                    navController = navController,
                    rawId = item.id,
                    linkedChannelId = item.author?.id,
                    seedShow = if (item.isPodcast) item else null,
                  )
                  onDismiss()
                }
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
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                  is AlbumItem ->
                    YouTubeAlbumMenu(
                      albumItem = item,
                      navController = navController,
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                  is ArtistItem ->
                    YouTubeArtistMenu(
                      artist = item,
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                  is PlaylistItem ->
                    YouTubePlaylistMenu(
                      playlist = item,
                      coroutineScope = coroutineScope,
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                }
              }
            },
            onToggleLike =
              when (item) {
                is SongItem -> {
                  {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (!isSaved) {
                      echo.music.iad1tya.utils.CadenceBackgroundScope.io.launch {
                        val isEp =
                          echo.music.iad1tya.utils.PodcastProgress.isPodcastPlayback(
                            metadata = item.toMediaMetadata(),
                            durationMs = (item.duration ?: 0) * 1000L,
                          )
                        val saveResult =
                          echo.music.iad1tya.utils.runSuspendCatching {
                            if (isEp) {
                              echo.music.iad1tya.utils.SavedEpisodesStore.setSavedInRoomAndPrefs(
                                context = context,
                                database = database,
                                metadata = item.toMediaMetadata(),
                                saved = true,
                                autoDownload = true,
                                syncWatchLater = true,
                              )
                            } else {
                              val existing = dbSong?.song
                              if (existing != null) {
                                database.query {
                                  update(
                                    existing.copy(
                                      liked = true,
                                      likedDate = existing.likedDate ?: LocalDateTime.now(),
                                      inLibrary = existing.inLibrary ?: LocalDateTime.now(),
                                    ),
                                  )
                                }
                              } else {
                                val media = item.toMediaMetadata()
                                database.insert(media)
                                database.query {
                                  update(
                                    media.toSongEntity().copy(
                                      liked = true,
                                      likedDate = LocalDateTime.now(),
                                      inLibrary = LocalDateTime.now(),
                                    ),
                                  )
                                }
                              }
                              echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                                context = context,
                                kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_SONG,
                                targetId = item.id,
                                desiredSaved = true,
                              )
                            }
                          }
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                          echo.music.iad1tya.ui.component.showCadenceFeedback(
                            message =
                              when {
                                !saveResult.isSuccess -> "Couldn't save item. Please try again."
                                isEp -> "Saved to Your Episodes"
                                else -> "Added to Liked Songs"
                              },
                            context = context,
                          )
                        }
                      }
                    }
                    showSavedInSheet.value = true
                  }
                }
                is AlbumItem, is PlaylistItem, is ArtistItem -> {
                  {
                    if (savingItemIds[item.id] != true) {
                      savingItemIds[item.id] = true
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      echo.music.iad1tya.utils.CadenceBackgroundScope.io.launch {
                        try {
                          val outcome = toggleSaveLibraryItemResult(database, item)
                          kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            val msg =
                              when (outcome) {
                                SaveLibraryResult.Saved ->
                                  if (item is ArtistItem) "Following ${item.title}"
                                  else "Added to Your Library"
                                SaveLibraryResult.Removed ->
                                  if (item is ArtistItem) "Unfollowed ${item.title}"
                                  else "Removed from Your Library"
                                is SaveLibraryResult.Failed -> outcome.message
                              }
                            echo.music.iad1tya.ui.component.showCadenceFeedback(
                              message = msg,
                              context = context,
                            )
                          }
                        } finally {
                          withContext(kotlinx.coroutines.Dispatchers.Main) {
                            savingItemIds.remove(item.id)
                          }
                        }
                      }
                    }
                  }
                }
              },
            onRemove = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              RecentSearchOpenedStore.dismiss(context, item.id)
            },
            modifier = if (item is SongItem) Modifier.fillMaxWidth() else Modifier.animateItem(),
          )
          }
          if (item is SongItem) {
            echo.music.iad1tya.ui.component.SwipeToSongBox(
              mediaItem = item.toMediaItem(),
              modifier = Modifier.animateItem(),
            ) {
              recentRowContent()
            }
          } else {
            recentRowContent()
          }
        }
      } else {
        item(key = "recents_empty") {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 56.dp),
          ) {
            Text(
              text = "No recent plays yet",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text = "Songs, artists and albums you open show up here",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    if (query.isNotBlank() && !podcastSearchMode && viewState.suggestions.isNotEmpty()) {
      itemsIndexed(
        items = viewState.suggestions,
        key = { idx, s -> "suggest_q_${idx}_$s" },
      ) { _, suggestion ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .height(48.dp)
              .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSearch(suggestion)
                onDismiss()
              }
              .padding(start = 16.dp, end = 8.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.search),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(16.dp))
          Text(
            text = suggestion,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = {
              onQueryChange(TextFieldValue(suggestion, TextRange(suggestion.length)))
            },
          ) {
            Icon(
              painter = painterResource(R.drawable.arrow_top_left),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }

    if (query.isNotBlank() && podcastSearchMode && liveChannelsState.value.isNotEmpty()) {
      items(
        count = liveChannelsState.value.size,
        key = { idx -> "live_ch_${liveChannelsState.value[idx].channelId}" },
      ) { idx ->
        val ch = liveChannelsState.value[idx]
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clickable {
                onDismiss()
                navController.navigate("podcast_channel/${android.net.Uri.encode(ch.channelId)}")
              }
              .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
          AsyncImage(
            model = ch.avatarUrl,
            contentDescription = ch.name,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = ch.name,
              style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Podcast & Creator",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        }
      }
    }

    if (query.isNotBlank() && podcastSearchMode && livePodcastItemsState.value.isNotEmpty()) {
      item(key = "live_pod_header") {
        Text(
          text = "Shows & Episodes",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
        )
      }
      itemsIndexed(
        items = livePodcastItemsState.value,
        key = { _, it -> "live_pod_${it.id}" },
      ) { index, item ->
        YouTubeListItem(
          item = item,
          isActive = item is SongItem && mediaMetadata?.id == item.id,
          isPlaying = isPlaying,
          shape = listItemShape(index, livePodcastItemsState.value.size),
          modifier =
            Modifier.clickable {
              when (item) {
                is SongItem -> {
                  val resumePos = echo.music.iad1tya.utils.PodcastProgress.get(item.id)?.takeIf { !it.finished }?.positionMs ?: 0L
                  playerConnection.playQueue(
                    echo.music.iad1tya.playback.queues.ListQueue(
                      title = item.title,
                      items = listOf(item.toMediaMetadata().copy(musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE").toMediaItem()),
                      startIndex = 0,
                      position = resumePos,
                    ),
                  )
                  onDismiss()
                }
                is PlaylistItem -> {
                  echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(navController, item.id)
                  onDismiss()
                }
                is ArtistItem -> {
                  echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(navController, item.id)
                  onDismiss()
                }
                else -> Unit
              }
            },
        )
      }
    }

    if (query.isNotBlank() && !podcastSearchMode && viewState.items.isNotEmpty()) {
      item(key = "search_divider") {
        Text(
          text =
            stringResource(
              if (viewState.isFromLink) R.string.parsed_from_link else R.string.top_result,
            ),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(start = 16.dp, top = 8.dp).animateItem(),
        )
      }
      item(key = "search_divider_spacer") { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (query.isNotBlank() && !podcastSearchMode) itemsIndexed(viewState.items, key = { _, it -> "item_${it.id}" }) { index, item ->
      YouTubeListItem(
        item = item,
        isActive =
          when (item) {
            is SongItem -> mediaMetadata?.id == item.id
            is AlbumItem -> mediaMetadata?.album?.id == item.id
            else -> false
          },
        isPlaying = isPlaying,
        shape = listItemShape(index, viewState.items.size),
        trailingContent = {
          IconButton(
            onClick = {
              menuState.show {
                when (item) {
                  is SongItem ->
                    YouTubeSongMenu(
                      song = item,
                      navController = navController,
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                  is AlbumItem ->
                    YouTubeAlbumMenu(
                      albumItem = item,
                      navController = navController,
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                  is ArtistItem ->
                    YouTubeArtistMenu(
                      artist = item,
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                  is PlaylistItem ->
                    YouTubePlaylistMenu(
                      playlist = item,
                      coroutineScope = scope,
                      onDismiss = {
                        menuState.dismiss()
                        onDismiss()
                      },
                    )
                }
              }
            },
          ) {
            Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
          }
        },
        modifier =
          Modifier.combinedClickable(
              onClick = {
                if (!pauseSearchHistory) {
                  RecentSearchOpenedStore.record(context, item)
                }
                when (item) {
                  is SongItem -> {
                    if (item.id == mediaMetadata?.id) {
                      playerConnection.togglePlayPause()
                    } else {
                      playerConnection.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
                      onDismiss()
                    }
                  }
                  is AlbumItem -> {
                    navController.navigate("album/${item.id}") { launchSingleTop = true }
                    onDismiss()
                  }
                  is ArtistItem -> {
                    navController.navigate("artist/${item.id}") { launchSingleTop = true }
                    onDismiss()
                  }
                  is PlaylistItem -> {
                    navController.navigate("online_playlist/${item.id}") { launchSingleTop = true }
                    onDismiss()
                  }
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
                        onDismiss = {
                          menuState.dismiss()
                          onDismiss()
                        },
                      )
                    is AlbumItem ->
                      YouTubeAlbumMenu(
                        albumItem = item,
                        navController = navController,
                        onDismiss = {
                          menuState.dismiss()
                          onDismiss()
                        },
                      )
                    is ArtistItem ->
                      YouTubeArtistMenu(
                        artist = item,
                        onDismiss = {
                          menuState.dismiss()
                          onDismiss()
                        },
                      )
                    is PlaylistItem ->
                      YouTubePlaylistMenu(
                        playlist = item,
                        coroutineScope = coroutineScope,
                        onDismiss = {
                          menuState.dismiss()
                          onDismiss()
                        },
                      )
                  }
                }
              },
            )
            .background(
              when {
                isNothing -> nothingTokens.surface1
                pureBlack -> Color.Black
                else -> MaterialTheme.colorScheme.surface
              },
            )
            .animateItem(),
      )
    }
  }
}

@Composable
private fun SpotifyRecentItemRow(
  item: YTItem,
  isActive: Boolean,
  isLiked: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onToggleLike: (() -> Unit)?,
  onRemove: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isArtist = item is ArtistItem
  val thumbShape = if (isArtist) CircleShape else RoundedCornerShape(4.dp)
  val thumbUrl = item.thumbnail
  val thumbModel =
    remember(thumbUrl) {
      thumbUrl?.takeIf { it.isNotBlank() }?.let {
        ImageRequest.Builder(context).data(it).size(144).build()
      }
    }
  val subtitle =
    remember(item) {
      when (item) {
        is SongItem -> {
          val type = if (item.isPodcastEpisode) "Episode" else if (item.isVideoSong) "Video" else "Song"
          val artists = item.artists.joinToString(", ") { it.name }
          echo.music.iad1tya.ui.component.CadenceSubtitleFormatter.format(
            type,
            artists,
            rowTitle = item.title,
          )
        }
        is ArtistItem -> "Artist"
        is AlbumItem -> {
          val artists = item.artists.orEmpty().joinToString(", ") { it.name }
          echo.music.iad1tya.ui.component.CadenceSubtitleFormatter.format(
            "Album",
            artists,
            rowTitle = item.title,
          )
        }
        is PlaylistItem -> {
          val type = if (item.isPodcast) "Podcast" else "Playlist"
          echo.music.iad1tya.ui.component.CadenceSubtitleFormatter.format(
            type,
            item.author?.name,
            rowTitle = item.title,
          )
        }
      }
    }
  val isVideo = item is SongItem && item.isVideoSong

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(48.dp)
          .clip(if (isArtist) CircleShape else RoundedCornerShape(4.dp))
          .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      if (thumbModel != null) {
        AsyncImage(
          model = thumbModel,
          contentDescription = item.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          imageVector = if (isArtist) Icons.Rounded.Person else Icons.Rounded.MusicNote,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    Spacer(Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
      Text(
        text = item.title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Medium,
        color = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (isVideo) {
          Icon(
            imageVector = Icons.Rounded.SmartDisplay,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(12.dp),
          )
        }
        if (item.explicit) {
          echo.music.iad1tya.ui.component.Icon.Explicit(
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            trailingSpacing = 0.dp,
          )
        }
        Text(
          text = subtitle,
          fontSize = 12.5.sp,
          lineHeight = 16.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Spacer(Modifier.width(4.dp))

    if (isArtist && onToggleLike != null) {
      val pillBorder =
        if (isLiked) accentColor.copy(alpha = 0.8f)
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onToggleLike),
      ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.heightIn(min = 32.dp)
                .clip(CircleShape)
                .border(1.dp, pillBorder, CircleShape)
                .padding(horizontal = 14.dp, vertical = 4.dp),
          ) {
            Text(
              text = if (isLiked) "Following" else "Follow",
              style = MaterialTheme.typography.labelMedium,
              color = if (isLiked) accentColor else MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
            )
          }
      }
    } else if (onToggleLike != null) {
      IconButton(onClick = onToggleLike, modifier = Modifier.size(48.dp)) {
        if (isLiked) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(20.dp)
                .clip(CircleShape)
                .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
          ) {
            Icon(
              painter = painterResource(R.drawable.check),
              contentDescription = "Saved",
              tint = Color.Black,
              modifier = Modifier.size(13.dp),
            )
          }
        } else {
          Icon(
            imageVector = Icons.Outlined.AddCircleOutline,
            contentDescription = "Add to library",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }

    Spacer(Modifier.width(4.dp))

    IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
      Icon(
        imageVector = Icons.Rounded.Close,
        contentDescription = "Remove from Recents",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

internal sealed interface SaveLibraryResult {
  data object Saved : SaveLibraryResult
  data object Removed : SaveLibraryResult
  data class Failed(val message: String) : SaveLibraryResult
}

/** Shared Spotify-style save/unsave helper for Albums and Playlists in Search screens. */
internal suspend fun toggleSaveLibraryItem(
  database: echo.music.iad1tya.db.MusicDatabase,
  item: YTItem,
): Boolean = toggleSaveLibraryItemResult(database, item) is SaveLibraryResult.Saved

internal suspend fun toggleSaveLibraryItemResult(
  database: echo.music.iad1tya.db.MusicDatabase,
  item: YTItem,
): SaveLibraryResult {
  return echo.music.iad1tya.utils.runSuspendCatching {
      when (item) {
        is AlbumItem -> {
          val existing = database.album(item.id).firstOrNull()?.album
          if (existing != null) {
            database.query { update(existing.toggleLike()) }
            if (existing.bookmarkedAt == null) SaveLibraryResult.Saved
            else SaveLibraryResult.Removed
          } else {
            val albumResult = com.music.innertube.YouTube.album(item.id)
            val albumPage = albumResult.getOrNull()
            if (albumPage != null) {
              database.transaction { insert(albumPage) }
              val inserted = database.album(item.id).firstOrNull()?.album
              if (inserted != null && inserted.bookmarkedAt == null) {
                database.query { update(inserted.toggleLike()) }
              }
              SaveLibraryResult.Saved
            } else {
              val err = albumResult.exceptionOrNull()
              SaveLibraryResult.Failed(
                if (err != null) echo.music.iad1tya.utils.AppError.from(err).userMessage
                else "Couldn't save album right now. Please try again.",
              )
            }
          }
        }
        is PlaylistItem -> {
          val isPodcastTarget =
            item.isPodcast ||
              echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelOrHandle(item.id) ||
              echo.music.iad1tya.podcast.PodcastIdNormalizer.isShowBrowsePrefix(item.id)
          if (isPodcastTarget) {
            val ctx = runCatching { echo.music.iad1tya.utils.AppContextHolder.appContext }.getOrNull()
            if (ctx != null) {
              val currentlyFollowed =
                echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(
                  echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.value,
                  echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.value,
                  item.id,
                  item.author?.id,
                )
              val nextFollow = !currentlyFollowed
              echo.music.iad1tya.podcast.PodcastFollowRepository.setFollowing(
                context = ctx,
                database = database,
                targetId = item.id,
                follow = nextFollow,
                displayName = item.title,
                thumbnailUrl = item.thumbnail,
                linkedChannelId = item.author?.id,
              )
              if (nextFollow) SaveLibraryResult.Saved else SaveLibraryResult.Removed
            } else {
              SaveLibraryResult.Failed("Couldn't save podcast right now.")
            }
          } else {
            val existing = database.playlistByBrowseId(item.id).firstOrNull()?.playlist
            if (existing != null) {
              database.query { update(existing.toggleLike()) }
              if (existing.bookmarkedAt == null) SaveLibraryResult.Saved
              else SaveLibraryResult.Removed
            } else {
              database.query {
                insert(
                  echo.music.iad1tya.db.entities.PlaylistEntity(
                    name = item.title,
                    browseId = item.id,
                    thumbnailUrl = item.thumbnail,
                    isEditable = false,
                    bookmarkedAt = LocalDateTime.now(),
                  ),
                )
              }
              SaveLibraryResult.Saved
            }
          }
        }
        is ArtistItem -> {
          val existing = database.artist(item.id).firstOrNull()?.artist
          if (existing != null) {
            val nextFollowed = existing.bookmarkedAt == null
            database.query { update(existing.toggleLike()) }
            if (nextFollowed) SaveLibraryResult.Saved else SaveLibraryResult.Removed
          } else {
            val entity =
              echo.music.iad1tya.db.entities.ArtistEntity(
                id = item.id,
                name = item.title,
                thumbnailUrl = item.thumbnail,
                channelId = item.channelId,
                bookmarkedAt = null,
                lastUpdateTime = LocalDateTime.now(),
              ).toggleLike()
            database.query { insert(entity) }
            SaveLibraryResult.Saved
          }
        }
        else -> SaveLibraryResult.Failed("Couldn't save this item.")
      }
    }
    .getOrElse { err ->
      SaveLibraryResult.Failed(echo.music.iad1tya.utils.AppError.from(err).userMessage)
    }
}

@Composable
fun SuggestionItem(
  modifier: Modifier = Modifier,
  query: String,
  online: Boolean,
  shape: Shape,
  onClick: () -> Unit,
  onDelete: () -> Unit = {},
  onFillTextField: () -> Unit,
  pureBlack: Boolean,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .padding(horizontal = 16.dp, vertical = 1.dp)
        .fillMaxWidth()
        .height(SuggestionItemHeight)
        // On the background like the other lists; the shape still rounds the touch ripple.
        .clip(shape)
        .clickable(onClick = onClick)
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
  ) {
    Icon(
      painterResource(if (online) R.drawable.search else R.drawable.history),
      contentDescription = null,
      modifier = Modifier.padding(horizontal = 16.dp).alpha(0.5f),
    )

    Text(
      text = query,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )

    if (!online) {
      IconButton(
        onClick = onDelete,
        modifier = Modifier.alpha(0.5f),
      ) {
        Icon(
          painter = painterResource(R.drawable.close),
          contentDescription = null,
        )
      }
    }

    IconButton(
      onClick = onFillTextField,
      modifier = Modifier.alpha(0.5f),
    ) {
      Icon(
        painter = painterResource(R.drawable.arrow_top_left),
        contentDescription = null,
      )
    }
  }
}
