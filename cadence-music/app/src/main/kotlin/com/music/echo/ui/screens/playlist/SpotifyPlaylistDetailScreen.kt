package echo.music.iad1tya.ui.screens.playlist

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import echo.music.iad1tya.ui.component.CadenceCollectionHeader
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AppBarHeight
import echo.music.iad1tya.constants.ListThumbnailSize
import echo.music.iad1tya.constants.ThumbnailCornerRadius
import echo.music.iad1tya.spotify.SpotifyMapper
import echo.music.iad1tya.spotify.models.SpotifyTrack
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.ListItem
import echo.music.iad1tya.ui.component.OnlineBlur
import echo.music.iad1tya.ui.component.PlayingIndicator
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.joinByBullet
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyPlaylistDetailScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  playlistId: String,
  playlistTitle: String,
  playlistCover: String,
  viewModel: SpotifyPlaylistDetailViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val playerConnection = LocalPlayerConnection.current
  val resolvedTrackIdMap by viewModel.resolvedTrackIdMap.collectAsStateWithLifecycle()
  val liveDownloads by viewModel.downloadUtil.downloads.collectAsStateWithLifecycle()
  val livePinnedIds by viewModel.downloadUtil.pinnedIds.collectAsStateWithLifecycle()
  val liveDownloadJobs by viewModel.downloadCoordinator.jobs.collectAsStateWithLifecycle()
  val downloadAggregate =
    remember(
      viewModel.collectionDownloadKey,
      uiState.tracks,
      resolvedTrackIdMap,
      liveDownloads,
      livePinnedIds,
      liveDownloadJobs,
    ) {
      val knownIds = uiState.tracks.mapNotNull { resolvedTrackIdMap[it.id] }
      viewModel.downloadCoordinator.aggregateFor(
        collectionId = viewModel.collectionDownloadKey,
        songIds = knownIds,
        downloads = liveDownloads,
        pinnedIds = livePinnedIds,
        expectedTotalCount = uiState.tracks.size,
      )
    }

  val mediaMetadata by
    playerConnection?.mediaMetadata?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) }
  val isPlaying by
    playerConnection?.isEffectivelyPlaying?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

  val coroutineScope = rememberCoroutineScope()
  val globalSnackbar = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val snackbarHostState = globalSnackbar ?: remember { SnackbarHostState() }
  val lazyListState = rememberLazyListState()
  var savedInMeta by remember { mutableStateOf<echo.music.iad1tya.models.MediaMetadata?>(null) }
  val savedInDb = echo.music.iad1tya.LocalDatabase.current
  val rootSnackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val rootShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  savedInMeta?.let { targetMeta ->
    echo.music.iad1tya.ui.menu.AddToPlaylistDialog(
      isVisible = true,
      targetSongIds = listOf(targetMeta.id),
      targetMetadata = targetMeta,
      onGetSong = { _ ->
        savedInDb.query { insert(targetMeta) }
        listOf(targetMeta.id)
      },
      onDismiss = { savedInMeta = null },
    )
  }
  val context = LocalContext.current

  LaunchedEffect(viewModel) {
    viewModel.syncNotice.collect { message ->
      echo.music.iad1tya.ui.component.showLibraryFeedback(
        message = message,
        snackbarHostState = rootSnackbarHostState ?: snackbarHostState,
        scope = coroutineScope,
        context = context,
      )
    }
  }

  var isSearching by rememberSaveable { mutableStateOf(false) }
  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) {
      mutableStateOf(TextFieldValue())
    }
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(isSearching) {
    if (isSearching) {
      focusRequester.requestFocus()
    }
  }

  if (isSearching) {
    BackHandler {
      isSearching = false
      query = TextFieldValue()
    }
  }

  val refreshRotation = remember { Animatable(0f) }
  var spinRequested by remember { mutableStateOf(false) }
  LaunchedEffect(uiState.isLoading, spinRequested) {
    if (uiState.isLoading || spinRequested) {
      while (uiState.isLoading || spinRequested) {
        spinRequested = false
        refreshRotation.animateTo(
          targetValue = refreshRotation.value + 360f,
          animationSpec = tween(durationMillis = 700, easing = LinearEasing),
        )
      }
      refreshRotation.snapTo(refreshRotation.value % 360f)
    }
  }

  val filteredTracks =
    remember(uiState.tracks, query) {
      if (query.text.isEmpty()) {
        uiState.tracks
      } else {
        uiState.tracks.filter { track ->
          track.name.contains(query.text, ignoreCase = true) ||
            track.artists.any { it.name.contains(query.text, ignoreCase = true) }
        }
      }
    }
  val displayedTracks = if (isSearching) filteredTracks else uiState.tracks
  val displayedTrackKeys =
    remember(displayedTracks) {
      val seenTrackIds = HashMap<String, Int>(displayedTracks.size)
      displayedTracks.map { t ->
        val occ = seenTrackIds.getOrDefault(t.id, 0)
        seenTrackIds[t.id] = occ + 1
        if (occ == 0) t.id else "${t.id}#$occ"
      }
    }
  var selectedTrackForSheet by remember { mutableStateOf<SpotifyTrack?>(null) }
  val openQueue = echo.music.iad1tya.ui.component.LocalOpenQueue.current
  val localDb = echo.music.iad1tya.LocalDatabase.current
  val likedSongsList by
    remember(localDb) { localDb.likedSongsByRowIdAsc() }.collectAsStateWithLifecycle(initialValue = emptyList())
  val likedTrackKeys =
    remember(likedSongsList) {
      likedSongsList.mapTo(HashSet()) { song ->
        val t = song.song.title.trim().lowercase()
        val a = song.artists.firstOrNull()?.name.orEmpty().trim().lowercase()
        "$t|$a"
      }
    }

  val effectiveTitle = uiState.title.ifBlank { playlistTitle }
  val effectiveCover = uiState.coverUrl ?: playlistCover
  var topBarDominantColor by remember(effectiveCover) { mutableStateOf<Color?>(null) }
  LaunchedEffect(effectiveCover) {
    if (effectiveCover.isNullOrBlank()) {
      topBarDominantColor = null
      return@LaunchedEffect
    }
    val entry =
      echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getOrExtract(
        context = context,
        url = effectiveCover,
        fallbackColor = Color(0xFF1A1A1A),
      )
    topBarDominantColor =
      entry?.let {
        Color(
          it.palette.getDominantColor(
            it.palette.getDarkVibrantColor(it.palette.getDarkMutedColor(0xFF1A1A1A.toInt())),
          ),
        )
      }
  }

  val isPlaylistCurrent =
    remember(uiState.tracks, mediaMetadata?.title) {
      uiState.tracks.any {
        it.name.equals(mediaMetadata?.title, ignoreCase = true)
      }
    }
  val isPlaylistPlaying = isPlaying && isPlaylistCurrent

  val isLikedCollection =
    playlistId.equals("liked", ignoreCase = true) ||
      effectiveTitle.equals("Liked Songs", ignoreCase = true)
  val isYourEpisodes =
    playlistId.contains("EPISODES", ignoreCase = true) ||
      effectiveTitle.equals("Your Episodes", ignoreCase = true)

  val transparentAppBar by remember {
    derivedStateOf {
      lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 150
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    val contentState =
      when {
        uiState.isLoading && uiState.tracks.isEmpty() -> 0
        !uiState.error.isNullOrBlank() && uiState.tracks.isEmpty() -> 1
        else -> 2
      }
    androidx.compose.animation.Crossfade(
      targetState = contentState,
      animationSpec = androidx.compose.animation.core.tween(200),
      label = "spotify_playlist_content_fade",
    ) { stateIdx ->
      if (stateIdx == 0) {
        echo.music.iad1tya.ui.component.CadenceDetailHeroSkeleton(
          showDownloadButton = true,
          trackCount = 7,
          modifier = Modifier.fillMaxSize().padding(top = 88.dp),
        )
      } else if (stateIdx == 1) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
      ) {
        Icon(
          painter = painterResource(R.drawable.error),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(42.dp),
        )
        Text(
          text = "Couldn't load playlist",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = uiState.error.orEmpty(),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        androidx.compose.material3.Button(
          onClick = { viewModel.refresh() },
          shape = CircleShape,
        ) {
          Text(text = stringResource(R.string.retry), fontWeight = FontWeight.SemiBold)
        }
      }
    } else {
      LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding =
          LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues(),
      ) {
        // Playlist Header Hero Section
        if (!isSearching) {
          item(key = "header", contentType = "header") {
            val onArtistClick =
              rememberArtistNavigator(
                navController = navController,
                snackbarHostState = snackbarHostState,
              )
            SpotifyPlaylistHeader(
              title = effectiveTitle,
              coverUrl = effectiveCover,
              tracks = uiState.tracks,
              totalCount = if (uiState.totalCount > 0) uiState.totalCount else uiState.tracks.size,
              isPlaylistPlaying = isPlaylistPlaying,
              isSavedToLibrary = uiState.isSavedToLibrary,
              downloadAggregate = downloadAggregate,
              onToggleSave = {
                val saved = viewModel.toggleSaveToLibrary()
                val activityKey = "playlist:SP_$playlistId"
                if (saved) {
                  echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(context, activityKey)
                } else {
                  echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(context, activityKey)
                }
                echo.music.iad1tya.ui.component.showLibraryFeedback(
                  message = if (saved) "Added to Your Library" else "Removed from Your Library",
                  snackbarHostState = rootSnackbarHostState ?: snackbarHostState,
                  scope = coroutineScope,
                  context = context,
                  actionLabel = if (!saved) "Undo" else null,
                  onAction =
                    if (!saved) {
                      {
                        val restored = viewModel.toggleSaveToLibrary()
                        if (restored) {
                          echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
                            context,
                            activityKey,
                          )
                        }
                      }
                    } else null,
                )
              },
              onDownloadClick = {
                viewModel.downloadPlaylist(context) { queued, _ ->
                  coroutineScope.launch {
                    snackbarHostState.showSnackbar("Downloading $queued songs")
                  }
                }
              },
              onPauseDownload = { viewModel.downloadCoordinator.pauseAll() },
              onResumeDownload = { viewModel.downloadCoordinator.resumeAll() },
              onCancelPendingDownload = {
                val ids =
                  (liveDownloadJobs[viewModel.collectionDownloadKey]?.songIds.orEmpty() +
                    uiState.tracks.mapNotNull { resolvedTrackIdMap[it.id] })
                    .distinct()
                val cancelled =
                  viewModel.downloadCoordinator.cancelPendingForCollection(
                    collectionId = viewModel.collectionDownloadKey,
                    songIds = ids,
                  )
                coroutineScope.launch {
                  snackbarHostState.showSnackbar(
                    if (cancelled > 0) "Cancelled pending downloads" else "No pending downloads to cancel",
                  )
                }
              },
              onRetryFailedDownload = {
                viewModel.downloadPlaylist(context) { queued, _ ->
                  coroutineScope.launch {
                    snackbarHostState.showSnackbar("Matching & downloading $queued songs…")
                  }
                }
              },
              onConfirmRemoveDownloads = {
                val ids =
                  (liveDownloadJobs[viewModel.collectionDownloadKey]?.songIds.orEmpty() +
                    uiState.tracks.mapNotNull { resolvedTrackIdMap[it.id] })
                    .distinct()
                val removed =
                  viewModel.downloadCoordinator.removeCollectionDownloads(
                    collectionId = viewModel.collectionDownloadKey,
                    songIds = ids,
                  )
                coroutineScope.launch {
                  snackbarHostState.showSnackbar(
                    if (removed > 0) "Removed $removed download${if (removed == 1) "" else "s"}"
                    else "No downloads removed",
                  )
                }
              },
              onArtistClick = onArtistClick,
              onPlayClick = {
                if (isPlaylistCurrent) {
                  playerConnection?.togglePlayPause()
                } else {
                  uiState.tracks.firstOrNull()?.let { firstTrack ->
                    viewModel.playTrack(
                      track = firstTrack,
                      tracks = uiState.tracks,
                      startIndex = 0,
                      onQueueReady = { queue ->
                        playerConnection?.playQueue(queue)
                      },
                      onError = {
                        coroutineScope.launch {
                          snackbarHostState.showSnackbar(if (echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) "You're offline. Reconnect or download to play." else "Couldn't find a playable stream right now. Tap to retry.")
                        }
                      },
                    )
                  }
                }
              },
              onShuffle = {
                val shuffled = uiState.tracks.shuffled()
                shuffled.firstOrNull()?.let { firstTrack ->
                  viewModel.playTrack(
                    track = firstTrack,
                    tracks = shuffled,
                    startIndex = 0,
                    onQueueReady = { queue ->
                      playerConnection?.playShuffledQueue(queue)
                    },
                    onError = {
                      coroutineScope.launch {
                        snackbarHostState.showSnackbar(if (echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) "You're offline. Reconnect or download to play." else "Couldn't find a playable stream right now. Tap to retry.")
                      }
                    },
                  )
                }
              },
              onShare = {
                val openShare = rootShareSheet
                val shareUrl =
                  if (playlistId == "liked") {
                    "https://open.spotify.com/collection/tracks"
                  } else {
                    "https://cadenceplay.vercel.app/playlist?list=$playlistId"
                  }
                if (openShare != null) {
                  openShare(
                    echo.music.iad1tya.ui.component.CadenceShareTarget.Playlist(
                      id = playlistId,
                      title = effectiveTitle,
                      subtitle = "Playlist on Cadence Music",
                      thumbnailUrl = effectiveCover,
                      fallbackUrl = shareUrl,
                      previewTracks =
                        uiState.tracks.take(4).map { tr ->
                          echo.music.iad1tya.ui.component.SharePreviewTrack(
                            title = tr.name,
                            artist = tr.artists.joinToString { it.name },
                            thumbnailUrl = tr.album?.images?.firstOrNull()?.url ?: effectiveCover,
                          )
                        },
                    ),
                  )
                } else {
                  val intent =
                    Intent().apply {
                      action = Intent.ACTION_SEND
                      type = "text/plain"
                      putExtra(Intent.EXTRA_TEXT, "$effectiveTitle: $shareUrl")
                    }
                  context.startActivity(Intent.createChooser(intent, null))
                }
              },
            )
          }
        }

        if (isSearching && displayedTracks.isEmpty()) {
          item(key = "empty_search", contentType = "empty_search") {
            EmptyPlaceholder(
              icon = R.drawable.search,
              text = stringResource(R.string.no_results_found),
              modifier = Modifier.padding(top = 64.dp),
            )
          }
        }

        // Track List Items (or exact Spotify 16:9 Episode Cards for "Your Episodes")
        itemsIndexed(
          items = displayedTracks,
          key = { index, _ -> displayedTrackKeys[index] },
          contentType = { _, _ -> if (isYourEpisodes) "spotify_episode" else "spotify_track" },
        ) { index, track ->
          val currentMediaTitle = mediaMetadata?.title
          val isCurrentSong =
            currentMediaTitle.equals(track.name, ignoreCase = true) ||
              (currentMediaTitle != null &&
                SpotifyMapper.titleSimilarity(track.name, currentMediaTitle) >= 0.7)
          val isResolving = uiState.resolvingTrackId == track.id
          val coverUrl = SpotifyMapper.getTrackThumbnail(track)
          val durationText =
            if (track.durationMs > 0) makeTimeString(track.durationMs.toLong()) else null
          val artistsText = track.artists.joinToString(", ") { it.name }
          val onTrackClick: () -> Unit = {
            if (isCurrentSong) {
              playerConnection?.togglePlayPause()
            } else {
              viewModel.playTrack(
                track = track,
                tracks = displayedTracks,
                startIndex = index,
                onQueueReady = { queue ->
                  playerConnection?.playQueue(queue)
                },
                onError = {
                  coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                      "Could not match \"${track.name}\" to a playable stream",
                    )
                  }
                },
              )
            }
          }
          val onTrackShare: () -> Unit = {
            if (rootShareSheet != null) {
              rootShareSheet(
                echo.music.iad1tya.ui.component.CadenceShareTarget.Song(
                  id = track.id,
                  title = track.name,
                  subtitle = track.artists.joinToString { it.name },
                  thumbnailUrl = track.album?.images?.firstOrNull()?.url ?: effectiveCover,
                  durationMs = track.durationMs.toLong(),
                ),
              )
            } else {
              val trackUrl = "https://cadenceplay.vercel.app/watch?v=${track.id}"
              val intent =
                Intent().apply {
                  action = Intent.ACTION_SEND
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, "${track.name}: $trackUrl")
                }
              context.startActivity(Intent.createChooser(intent, null))
            }
          }

          if (isYourEpisodes) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable(onClick = onTrackClick)
                  .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
              ) {
                Icon(
                  painter = painterResource(R.drawable.library_music_filled),
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                  modifier = Modifier.size(26.dp),
                )
                if (!coverUrl.isNullOrBlank()) {
                  AsyncImage(
                    model = coverUrl,
                    contentDescription = track.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
                if (isResolving) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
                  ) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(20.dp),
                      strokeWidth = 2.dp,
                      color = Color.White,
                    )
                  }
                }
              }
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = track.name,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color =
                    if (isCurrentSong) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                val epMeta = joinByBullet(artistsText, durationText)
                if (epMeta.isNotBlank()) {
                  Spacer(Modifier.height(2.dp))
                  Text(
                    text = epMeta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              Spacer(Modifier.width(4.dp))
              IconButton(onClick = onTrackShare) {
                Icon(
                  painter = painterResource(R.drawable.more_vert),
                  contentDescription = "More",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
              }
              Surface(
                onClick = onTrackClick,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp),
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                  Icon(
                    painter =
                      painterResource(
                        if (isCurrentSong && isPlaying) R.drawable.pause else R.drawable.play,
                      ),
                    contentDescription = if (isCurrentSong && isPlaying) "Pause" else "Play",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          } else {
            val dummyMediaItem =
              remember(track.id) {
                androidx.media3.common.MediaItem.Builder().setMediaId(track.id).build()
              }
            val dbLocal = echo.music.iad1tya.LocalDatabase.current
            val openQueue = echo.music.iad1tya.ui.component.LocalOpenQueue.current
            echo.music.iad1tya.ui.component.SwipeToSongBox(
              mediaItem = dummyMediaItem,
              onSwipeRightOverride = {
                viewModel.playTrack(
                  track = track,
                  onSuccess = { resolved ->
                    val mediaItem = resolved.toMediaItem()
                    val receipt = playerConnection?.addToQueueWithReceipt(listOf(mediaItem))
                    val hasUndo = receipt != null && receipt.uids.isNotEmpty()
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message = "Added to Queue",
                      snackbarHostState = snackbarHostState,
                      scope = coroutineScope,
                      context = context,
                      durationMs = 2000L,
                      actionLabel =
                        when {
                          openQueue != null -> "Open"
                          hasUndo -> context.getString(R.string.undo)
                          else -> null
                        },
                      priority = true,
                      onAction = {
                        when {
                          openQueue != null -> openQueue()
                          hasUndo && receipt != null -> playerConnection?.undoQueueInsert(receipt)
                        }
                      },
                    )
                  },
                  onError = {
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message = if (echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) "You're offline. Reconnect or download to play." else "Couldn't find a playable stream right now. Tap to retry.",
                      snackbarHostState = snackbarHostState,
                      scope = coroutineScope,
                      context = context,
                    )
                  },
                )
              },
              onSwipeLeftOverride = {
                viewModel.playTrack(
                  track = track,
                  onSuccess = { resolved ->
                    val meta = resolved.toMediaMetadata()
                    savedInMeta = meta
                    coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                      val existing = dbLocal.song(resolved.id).firstOrNull()
                      if (existing == null) {
                        dbLocal.query { insert(meta) { song -> song.toggleLike() } }
                      } else if (!existing.song.liked) {
                        dbLocal.query { update(existing.song.toggleLike()) }
                      }
                      com.music.echo.spotify.SpotifyTwoWaySyncManager.setTrackLiked(
                        context = context,
                        spotifyTrackId = track.id,
                        liked = true,
                      )
                    }
                    echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                      context = context,
                      kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_SONG,
                      targetId = resolved.id,
                      desiredSaved = true,
                    )
                    echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
                      context = context,
                      key = "smart:liked",
                    )
                    echo.music.iad1tya.ui.component.showLibraryFeedback(
                      message = "Added to Liked Songs",
                      snackbarHostState = rootSnackbarHostState ?: snackbarHostState,
                      scope = coroutineScope,
                      context = context,
                    )
                  },
                  onError = {
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message = if (echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) "You're offline. Reconnect or download to play." else "Couldn't find a playable stream right now. Tap to retry.",
                      snackbarHostState = snackbarHostState,
                      scope = coroutineScope,
                      context = context,
                    )
                  },
                )
              },
            ) {
              ListItem(
              title = track.name,
              subtitle = {
                val resolvedYtId = resolvedTrackIdMap[track.id]
                val rowDownload = resolvedYtId?.let { liveDownloads[it] }
                val rowIsPinned = resolvedYtId != null && resolvedYtId in livePinnedIds
                val artistsText =
                  remember(track.artists, durationText) {
                    val names =
                      track.artists.mapNotNull { it.name.trim().takeIf(String::isNotEmpty) }
                        .joinToString(", ")
                    listOfNotNull(names.takeIf(String::isNotEmpty), durationText)
                      .joinToString(" • ")
                  }
                Row(verticalAlignment = Alignment.CenterVertically) {
                  if (rowIsPinned || rowDownload != null) {
                    echo.music.iad1tya.ui.component.Icon.Download(
                      state = rowDownload?.state,
                      percentDownloaded = rowDownload?.percentDownloaded ?: -1f,
                      isPinned = rowIsPinned,
                    )
                  }
                  if (track.explicit) {
                    echo.music.iad1tya.ui.component.Icon.Explicit(
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (artistsText.isNotEmpty()) {
                    Text(
                      text = artistsText,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              },
              thumbnailContent = {
                Box(
                  modifier = Modifier.size(ListThumbnailSize),
                  contentAlignment = Alignment.Center,
                ) {
                  AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                      Modifier.fillMaxSize()
                        .clip(RoundedCornerShape(ThumbnailCornerRadius))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                  )

                  if (isResolving) {
                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .clip(RoundedCornerShape(ThumbnailCornerRadius))
                          .background(Color.Black.copy(alpha = 0.5f)),
                      contentAlignment = Alignment.Center,
                    ) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                      )
                    }
                  } else if (isCurrentSong) {
                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .clip(RoundedCornerShape(ThumbnailCornerRadius))
                          .background(Color.Black.copy(alpha = 0.5f)),
                      contentAlignment = Alignment.Center,
                    ) {
                      if (isPlaying) {
                        PlayingIndicator(
                          color = Color.White,
                          modifier = Modifier.height(20.dp),
                        )
                      } else {
                        Icon(
                          painter = painterResource(R.drawable.play),
                          contentDescription = null,
                          tint = Color.White,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                    }
                  }
                }
              },
              trailingContent = {
                val rowKey =
                  "${track.name.trim().lowercase()}|${track.artists.firstOrNull()?.name.orEmpty().trim().lowercase()}"
                val isLikedRow = rowKey in likedTrackKeys
                Row(verticalAlignment = Alignment.CenterVertically) {
                  if (isLikedRow) {
                    IconButton(
                      onClick = {
                        coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                          com.music.echo.spotify.SpotifyTwoWaySyncManager.setTrackLiked(
                            context = context,
                            spotifyTrackId = track.id,
                            liked = false,
                          )
                        }
                        viewModel.playTrack(
                          track = track,
                          onSuccess = { resolved ->
                            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                              val existing = localDb.song(resolved.id).firstOrNull()
                              if (existing != null) {
                                localDb.query { update(existing.song.toggleLike()) }
                              }
                            }
                            echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                              context = context,
                              kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_SONG,
                              targetId = resolved.id,
                              desiredSaved = false,
                            )
                            echo.music.iad1tya.ui.component.showLibraryFeedback(
                              message = "Removed from Liked Songs",
                              snackbarHostState = rootSnackbarHostState ?: snackbarHostState,
                              scope = coroutineScope,
                              context = context,
                            )
                          },
                          onError = {
                            echo.music.iad1tya.ui.component.showLibraryFeedback(
                              message = "Could not update Liked Songs",
                              snackbarHostState = rootSnackbarHostState ?: snackbarHostState,
                              scope = coroutineScope,
                              context = context,
                            )
                          },
                        )
                      },
                    ) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                          Modifier.size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                      ) {
                        Icon(
                          painter = painterResource(R.drawable.check),
                          contentDescription = "Liked",
                          tint = MaterialTheme.colorScheme.onPrimary,
                          modifier = Modifier.size(14.dp),
                        )
                      }
                    }
                  }
                  IconButton(onClick = { selectedTrackForSheet = track }) {
                    Icon(
                      painter = painterResource(R.drawable.more_vert),
                      contentDescription = "More",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                  }
                }
              },
              shape = listItemShape(index, displayedTracks.size),
              isActive = isCurrentSong,
              modifier = Modifier.fillMaxWidth().clickable(onClick = onTrackClick),
              )
            }
          }
        }

        if (query.text.isBlank() && playlistId != "liked") {
          item(key = "you_might_also_like", contentType = "recommendations") {
            RelatedPlaylistsSection(
              items = uiState.relatedPlaylists,
              isLoading = uiState.isLoadingRelated,
              onItemClick = { card ->
                val titleEnc = android.net.Uri.encode(card.title)
                val coverEnc = android.net.Uri.encode(card.coverUrl.orEmpty())
                navController.navigate(
                  "spotify_playlist/${card.id}?title=$titleEnc&cover=$coverEnc",
                )
              },
            )
          }
        }
      }
    }
    }

    // Transparent TopAppBar overlaid directly inside Box over the LazyColumn
    TopAppBar(
      title = {
        if (isSearching) {
          TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
              Text(
                text = stringResource(R.string.search),
                style = MaterialTheme.typography.titleLarge,
              )
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors =
              TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
              ),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
          )
        } else {
          AnimatedVisibility(
            visible = !transparentAppBar,
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            Text(
              text = effectiveTitle,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      },
      navigationIcon = {
        IconButton(
          onClick = {
            if (isSearching) {
              isSearching = false
              query = TextFieldValue()
            } else {
              navController.navigateUp()
            }
          },
          modifier =
            Modifier.playlistTopBarIconPill(if (transparentAppBar) 0f else 1f),
        ) {
          Icon(
            painter = painterResource(R.drawable.arrow_back),
            contentDescription = "Back",
          )
        }
      },
      actions = {
        if (isSearching) {
          if (query.text.isNotEmpty()) {
            IconButton(onClick = { query = TextFieldValue() }) {
              Icon(
                painter = painterResource(R.drawable.close),
                contentDescription = "Clear search",
              )
            }
          }
        } else {
          StickyPlaylistPlayButton(
            visible = lazyListState.firstVisibleItemIndex > 0 && displayedTracks.isNotEmpty(),
            isPlaying = isPlaylistPlaying,
            onClick = {
              if (isPlaylistPlaying) {
                playerConnection?.togglePlayPause()
              } else {
                val first = displayedTracks.firstOrNull() ?: return@StickyPlaylistPlayButton
                viewModel.playTrack(
                  track = first,
                  tracks = displayedTracks,
                  startIndex = 0,
                  onQueueReady = { queue -> playerConnection?.playQueue(queue) },
                  onError = {
                    coroutineScope.launch {
                      snackbarHostState.showSnackbar("Could not start playlist")
                    }
                  },
                )
              }
            },
          )
          IconButton(
            onClick = { isSearching = true },
            modifier =
              Modifier.background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                CircleShape,
              ),
          ) {
            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = stringResource(R.string.search),
            )
          }
        }
      },
      colors =
        TopAppBarDefaults.topAppBarColors(
          containerColor =
            if (transparentAppBar && !isSearching) Color.Transparent
            else (topBarDominantColor?.copy(alpha = 0.88f) ?: MaterialTheme.colorScheme.surface),
        ),
      scrollBehavior = scrollBehavior,
    )

    if (globalSnackbar == null) {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
      )
    }

    selectedTrackForSheet?.let { track ->
      val artistsText = track.artists.joinToString(", ") { it.name }
      val coverUrl = SpotifyMapper.getTrackThumbnail(track)
      echo.music.iad1tya.ui.component.CadenceModalSheet(
        onDismissRequest = { selectedTrackForSheet = null },
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
          ) {
            AsyncImage(
              model = coverUrl,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(48.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = track.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (artistsText.isNotBlank()) {
                Text(
                  text = artistsText,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
          androidx.compose.material3.HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
          )
          val sheetRow: @Composable (Int, String, () -> Unit) -> Unit = { iconRes, label, onClick ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable(onClick = onClick)
                  .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
              Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
              )
              Spacer(Modifier.width(16.dp))
              Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
          sheetRow(R.drawable.playlist_play, stringResource(R.string.play_next)) {
            selectedTrackForSheet = null
            viewModel.playTrack(
              track = track,
              onSuccess = { resolved ->
                playerConnection?.playNext(resolved.toMediaItem())
                echo.music.iad1tya.ui.component.showCadenceFeedback(
                  message = "Playing \"${track.name}\" next",
                  snackbarHostState = snackbarHostState,
                  scope = coroutineScope,
                  context = context,
                  durationMs = 2000L,
                  actionLabel = if (openQueue != null) "Open" else null,
                  priority = openQueue != null,
                  onAction = { openQueue?.invoke() },
                )
              },
              onError = {},
            )
          }
          sheetRow(R.drawable.queue_music, stringResource(R.string.add_to_queue)) {
            selectedTrackForSheet = null
            viewModel.playTrack(
              track = track,
              onSuccess = { resolved ->
                val receipt = playerConnection?.addToQueueWithReceipt(listOf(resolved.toMediaItem()))
                val hasUndo = receipt != null && receipt.uids.isNotEmpty()
                echo.music.iad1tya.ui.component.showCadenceFeedback(
                  message = "Added to Queue",
                  snackbarHostState = snackbarHostState,
                  scope = coroutineScope,
                  context = context,
                  durationMs = 2000L,
                  actionLabel =
                    when {
                      openQueue != null -> "Open"
                      hasUndo -> context.getString(R.string.undo)
                      else -> null
                    },
                  priority = true,
                  onAction = {
                    when {
                      openQueue != null -> openQueue()
                      hasUndo && receipt != null -> playerConnection?.undoQueueInsert(receipt)
                    }
                  },
                )
              },
              onError = {},
            )
          }
          sheetRow(R.drawable.queue_music, "Go to Queue") {
            selectedTrackForSheet = null
            openQueue?.invoke()
          }
          val sheetRowKey =
            "${track.name.trim().lowercase()}|${track.artists.firstOrNull()?.name.orEmpty().trim().lowercase()}"
          val isTrackLiked = sheetRowKey in likedTrackKeys
          sheetRow(
            if (isTrackLiked) R.drawable.favorite else R.drawable.favorite_border,
            if (isTrackLiked) "Remove from Liked Songs" else "Save to Liked Songs",
          ) {
            selectedTrackForSheet = null
            viewModel.playTrack(
              track = track,
              onSuccess = { resolved ->
                coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                  val meta = resolved.toMediaMetadata()
                  val existing = localDb.song(resolved.id).firstOrNull()
                  val nowLiked =
                    if (existing != null) {
                      localDb.query { update(existing.song.toggleLike()) }
                      !existing.song.liked
                    } else {
                      localDb.query { insert(meta) { s -> s.toggleLike() } }
                      true
                    }
                  com.music.echo.spotify.SpotifyTwoWaySyncManager.setTrackLiked(
                    context = context,
                    spotifyTrackId = track.id,
                    liked = nowLiked,
                  )
                  echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                    context = context,
                    kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_SONG,
                    targetId = resolved.id,
                    desiredSaved = nowLiked,
                  )
                  if (nowLiked) {
                    echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
                      context = context,
                      key = "smart:liked",
                    )
                  }
                  echo.music.iad1tya.ui.component.showLibraryFeedback(
                    message =
                      if (nowLiked) "Added to Liked Songs"
                      else "Removed from Liked Songs",
                    snackbarHostState = rootSnackbarHostState ?: snackbarHostState,
                    scope = coroutineScope,
                    context = context,
                  )
                }
              },
              onError = {
                echo.music.iad1tya.ui.component.showLibraryFeedback(
                  message = "Could not match track to save",
                  snackbarHostState = rootSnackbarHostState ?: snackbarHostState,
                  scope = coroutineScope,
                  context = context,
                )
              },
            )
          }
          sheetRow(R.drawable.radio, "Go to song radio") {
            selectedTrackForSheet = null
            viewModel.playTrack(
              track = track,
              onSuccess = { resolved ->
                playerConnection?.playQueue(
                  echo.music.iad1tya.playback.queues.YouTubeQueue.radio(resolved.toMediaMetadata()),
                )
              },
              onError = {},
            )
          }
          if (artistsText.isNotBlank()) {
            sheetRow(R.drawable.artist, "Go to artist") {
              val firstArtist = track.artists.firstOrNull()?.name?.trim().orEmpty()
              selectedTrackForSheet = null
              if (firstArtist.isNotBlank()) {
                coroutineScope.launch {
                  val ytId =
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                      com.music.innertube.YouTube.search(
                          query = firstArtist,
                          filter = com.music.innertube.YouTube.SearchFilter.FILTER_ARTIST,
                        )
                        .getOrNull()
                        ?.items
                        ?.filterIsInstance<com.music.innertube.models.ArtistItem>()
                        ?.firstOrNull()
                        ?.id
                    }
                  if (!ytId.isNullOrBlank()) {
                    navController.navigate("artist/$ytId")
                  }
                }
              }
            }
          }
          sheetRow(R.drawable.share, stringResource(R.string.share)) {
            selectedTrackForSheet = null
            if (rootShareSheet != null) {
              rootShareSheet(
                echo.music.iad1tya.ui.component.CadenceShareTarget.Song(
                  id = track.id,
                  title = track.name,
                  subtitle = track.artists.joinToString { it.name },
                  thumbnailUrl = track.album?.images?.firstOrNull()?.url ?: effectiveCover,
                  durationMs = track.durationMs.toLong(),
                ),
              )
            } else {
              val intent =
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, "${track.name}: https://cadenceplay.vercel.app/watch?v=${track.id}")
                }
              context.startActivity(Intent.createChooser(intent, null))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SpotifyPlaylistHeader(
  title: String,
  coverUrl: String?,
  tracks: List<SpotifyTrack>,
  totalCount: Int,
  isPlaylistPlaying: Boolean,
  isSavedToLibrary: Boolean,
  downloadAggregate: echo.music.iad1tya.playback.CollectionDownloadAggregate,
  onToggleSave: () -> Unit,
  onDownloadClick: () -> Unit,
  onPauseDownload: () -> Unit,
  onResumeDownload: () -> Unit,
  onCancelPendingDownload: () -> Unit,
  onRetryFailedDownload: () -> Unit,
  onConfirmRemoveDownloads: () -> Unit,
  onArtistClick: (PlaylistArtistLink) -> Unit,
  onPlayClick: () -> Unit,
  onShuffle: () -> Unit,
  onShare: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isLikedCollection = title.equals("Liked Songs", ignoreCase = true)
  val isYourEpisodes = title.equals("Your Episodes", ignoreCase = true)
  val isEditorialMix =
    title.contains("Mix", ignoreCase = true) ||
      title.startsWith("This Is ", ignoreCase = true) ||
      title.contains("Daily", ignoreCase = true)

  val totalDurationMs = remember(tracks) { tracks.sumOf { it.durationMs.toLong() } }
  val featuredArtistLinks =
    remember(tracks) {
      tracks
        .flatMap { it.artists }
        .groupingBy { it.name.trim() }
        .eachCount()
        .filterKeys { it.isNotBlank() }
        .entries
        .sortedByDescending { it.value }
        .take(3)
        .map { PlaylistArtistLink(name = it.key) }
    }
  val countAndDurationText =
    remember(totalCount, totalDurationMs, isYourEpisodes) {
      formatPlaylistMeta(
        songCount = totalCount,
        totalDurationMs = totalDurationMs,
        isEpisodes = isYourEpisodes,
      )
    }

  Column(modifier = modifier.fillMaxWidth()) {
    PlaylistHeroHeader(
      title = title,
      metaText = countAndDurationText,
      coverUrl = coverUrl,
      isPlaying = isPlaylistPlaying,
      onPlayClick = onPlayClick,
      onShuffleClick = if (isYourEpisodes) null else onShuffle,
      metaContent = {
        if (!isYourEpisodes && !isLikedCollection && featuredArtistLinks.isNotEmpty()) {
          ClickablePlaylistArtistsText(
            artists = featuredArtistLinks,
            onArtistClick = onArtistClick,
            color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
            underline = true,
            naturalList = true,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
          )
        }
        if (isEditorialMix) {
          PlaylistMadeForYouRow()
        }
        Text(
          text = countAndDurationText,
          style = MaterialTheme.typography.bodyMedium,
          color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      leftActions = {
        echo.music.iad1tya.ui.component.SaveToggleButton(
          saved = isSavedToLibrary,
          onClick = onToggleSave,
          iconSize = 24.dp,
          touchSize = 40.dp,
          unsavedTint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
        )
        echo.music.iad1tya.ui.component.SmartDownloadButton(
          title = title,
          aggregate = downloadAggregate,
          iconSize = 22.dp,
          touchSize = 40.dp,
          idleTint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
          onStartDownload = onDownloadClick,
          onPauseAll = onPauseDownload,
          onResumeAll = onResumeDownload,
          onCancelPending = onCancelPendingDownload,
          onRetryFailed = onRetryFailedDownload,
          onConfirmRemoveAll = onConfirmRemoveDownloads,
        )
        IconButton(onClick = onShare) {
          Icon(
            painter = painterResource(R.drawable.share),
            contentDescription = stringResource(R.string.share),
            tint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
            modifier = Modifier.size(21.dp),
          )
        }
      },
    )

    if (isYourEpisodes) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.tune),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = "All • Recently added",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}
