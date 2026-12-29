package echo.music.iad1tya.ui.screens.artist

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.innertube.models.ArtistItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AppBarHeight
import echo.music.iad1tya.constants.BlockedArtistsKey
import echo.music.iad1tya.constants.CONTENT_TYPE_HEADER
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.DownloadUtil
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.spotify.LibrarySyncQueue
import echo.music.iad1tya.ui.component.Icon as CadenceIcon
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.LocalSnackbarHostState
import echo.music.iad1tya.ui.component.showLibraryFeedback
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.screens.library.LibraryActivityStore
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.PlayerColorExtractor
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.ListenerFormatUtils
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.viewmodels.ArtistSongsViewModel
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ArtistSongsScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: ArtistSongsViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val menuState = LocalMenuState.current
  val snackbarHostState = LocalSnackbarHostState.current
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val coroutineScope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current ?: return
  val listenTogetherManager = LocalListenTogetherManager.current
  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val isShuffleOn by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()

  val artist by viewModel.artist.collectAsStateWithLifecycle()
  val songs by viewModel.songs.collectAsStateWithLifecycle()
  val resolvedAlbumNames by viewModel.resolvedAlbumNames.collectAsStateWithLifecycle()
  val artistPage = viewModel.artistPage.value

  val artistName =
    artist?.artist?.name?.takeIf { it.isNotBlank() }
      ?: artistPage?.artist?.title?.takeIf { it.isNotBlank() }
      ?: songs.firstOrNull()?.artists?.firstOrNull()?.name
      ?: ""
  val artistThumbnail =
    artist?.artist?.thumbnailUrl?.takeIf { it.isNotBlank() }
      ?: artistPage?.artist?.thumbnail?.takeIf { it.isNotBlank() }
  val gradientSourceUrl = artistThumbnail ?: songs.firstOrNull()?.thumbnailUrl

  val isSubscribed = artist?.artist?.bookmarkedAt != null
  val blockedArtists by
    context.dataStore.data
      .map { it[BlockedArtistsKey] ?: emptySet() }
      .collectAsStateWithLifecycle(initialValue = emptySet())
  val isBlocked =
    blockedArtists.contains(viewModel.artistId) ||
      blockedArtists.any { it.startsWith("${viewModel.artistId}||") }

  val onToggleFollow: () -> Unit = {
    val willSubscribe = !isSubscribed
    val currentEntity = artist?.artist
    val targetChannelId = currentEntity?.channelId ?: artistPage?.artist?.channelId
    val targetId = currentEntity?.id ?: artistPage?.artist?.id ?: viewModel.artistId
    if (!targetChannelId.isNullOrBlank()) {
      LibrarySyncQueue.enqueueStatic(
        context = context,
        kind = LibrarySyncQueue.Kind.YT_SUBSCRIBE_ARTIST,
        targetId = targetChannelId,
        desiredSaved = willSubscribe,
      )
    }
    if (targetId.isNotBlank()) {
      if (willSubscribe) {
        LibraryActivityStore.markOpenedStatic(context = context, key = "artist:$targetId")
      } else {
        LibraryActivityStore.removeStatic(context = context, key = "artist:$targetId")
      }
    }
    database.transaction {
      if (currentEntity != null) {
        update(
          currentEntity.copy(
            bookmarkedAt = if (willSubscribe) LocalDateTime.now() else null,
          ),
        )
      } else if (artistPage?.artist != null) {
        val item = artistPage.artist
        insert(
          ArtistEntity(
            id = item.id,
            name = item.title,
            channelId = item.channelId,
            thumbnailUrl = item.thumbnail,
            bookmarkedAt = LocalDateTime.now(),
          ),
        )
      }
    }
    showLibraryFeedback(
      message = if (willSubscribe) "Added to Your Library" else "Removed from Your Library",
      snackbarHostState = snackbarHostState,
      scope = coroutineScope,
      context = context,
    )
  }

  val onToggleBlock: () -> Unit = {
    coroutineScope.launch {
      context.dataStore.edit { prefs ->
        val current = prefs[BlockedArtistsKey] ?: emptySet()
        if (isBlocked) {
          val toRemove =
            current.filter {
              it == viewModel.artistId || it.startsWith("${viewModel.artistId}||")
            }
          prefs[BlockedArtistsKey] = current - toRemove.toSet()
        } else {
          val name = artistName.ifBlank { "Unknown Artist" }
          prefs[BlockedArtistsKey] = current + "${viewModel.artistId}||$name"
        }
      }
    }
  }

  // Unified app-scoped SmartDownloadButton state (matches Spotify / Album / Playlists)
  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val liveDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()
  val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
  val liveJobs by downloadCoordinator.jobs.collectAsStateWithLifecycle()
  val collectionId = "artist_${viewModel.artistId}"
  val downloadAggregate =
    remember(collectionId, songs, liveDownloads, livePinnedIds, liveJobs) {
      downloadCoordinator.aggregateFor(
        collectionId = collectionId,
        songIds = songs.map { it.id },
        downloads = liveDownloads,
        pinnedIds = livePinnedIds,
      )
    }
  val downloadState =
    remember(songs, liveDownloads) {
      DownloadUtil.computeDownloadState(songs.map { it.id }, liveDownloads)
    }

  val onStartDownloadAll: () -> Unit = {
    if (songs.isNotEmpty()) {
      downloadCoordinator.enqueueSongs(
        collectionId = collectionId,
        title = artistName.ifBlank { "Artist" },
        songs = songs,
        artworkUrl = artistThumbnail,
      )
    }
  }

  val onToggleDownload: () -> Unit = {
    if (songs.isNotEmpty()) {
      when (downloadAggregate.status) {
        echo.music.iad1tya.playback.CollectionDownloadStatus.COMPLETED -> {
          downloadCoordinator.removeCollectionDownloads(collectionId, songs.map { it.id })
        }
        else -> onStartDownloadAll()
      }
    }
  }

  val songIds = remember(songs) { songs.mapTo(HashSet()) { it.id } }
  val isCurrentArtistActive = mediaMetadata?.id != null && songIds.contains(mediaMetadata?.id)
  val isCurrentArtistPlaying = isPlaying && isCurrentArtistActive

  val onPlayPauseArtist: () -> Unit = {
    if (songs.isNotEmpty()) {
      when {
        isCurrentArtistPlaying -> playerConnection.player.pause()
        isCurrentArtistActive -> playerConnection.player.play()
        else -> {
          playerConnection.playQueue(
            ListQueue(
              title = artistName.ifBlank { context.getString(R.string.queue_all_songs) },
              items = songs.map { it.toMediaItem() },
              startIndex = 0,
            ),
          )
        }
      }
    }
  }

  val onShuffleArtist: () -> Unit = {
    if (songs.isNotEmpty()) {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      val nextShuffle = !isShuffleOn
      playerConnection.player.shuffleModeEnabled = nextShuffle
      if (nextShuffle || !isCurrentArtistActive) {
        playerConnection.playShuffledQueue(
          ListQueue(
            title = artistName.ifBlank { context.getString(R.string.queue_all_songs) },
            items = songs.shuffled().map { it.toMediaItem() },
          ),
        )
      }
    }
  }

  // Ambient artwork-matched gradient (exact AlbumScreen pattern)
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val backgroundColor =
    if (isNothing) nothingTokens.canvas else MaterialTheme.colorScheme.background
  val fallbackColorInt = MaterialTheme.colorScheme.surfaceVariant.toArgb()

  var rawDominantColor by remember { mutableStateOf<Color?>(null) }
  LaunchedEffect(gradientSourceUrl, fallbackColorInt) {
    if (!gradientSourceUrl.isNullOrBlank()) {
      val entry =
        echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getOrExtract(
          context = context,
          url = gradientSourceUrl,
          fallbackColor = Color(fallbackColorInt),
        )
      rawDominantColor =
        entry?.let {
          PlayerColorExtractor.extractGradientColors(
            palette = it.palette,
            fallbackColor = fallbackColorInt,
          ).firstOrNull()
        }
    } else {
      rawDominantColor = null
    }
  }

  val dominantColor by
    animateColorAsState(
      targetValue = rawDominantColor ?: backgroundColor,
      animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.colorCrossfadeSpec(),
      label = "artist_songs_dominant_color",
    )

  val lazyListState = rememberLazyListState()
  val systemBarsTopPadding = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
  val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
  val topBarCollapseRangePx = with(density) { 108.dp.toPx() }
  val actionRowTriggerPx = with(density) { 96.dp.toPx() }

  val topBarCollapseProgress: () -> Float =
    remember(lazyListState, topBarCollapseRangePx) {
      {
        if (lazyListState.firstVisibleItemIndex > 0) 1f
        else (lazyListState.firstVisibleItemScrollOffset / topBarCollapseRangePx).coerceIn(0f, 1f)
      }
    }

  val showStickyPlayButton by remember {
    derivedStateOf {
      lazyListState.firstVisibleItemIndex > 0 ||
        lazyListState.firstVisibleItemScrollOffset >= actionRowTriggerPx
    }
  }

  val stickyTargetColor =
    remember(isNothing, nothingTokens.canvas, backgroundColor, dominantColor) {
      if (isNothing) nothingTokens.canvas else lerp(backgroundColor, dominantColor, 0.36f)
    }

  val heroGradientBrush =
    remember(dominantColor, backgroundColor) {
      Brush.verticalGradient(
        0.0f to dominantColor.copy(alpha = 0.85f),
        0.45f to dominantColor.copy(alpha = 0.42f),
        0.82f to backgroundColor.copy(alpha = 0.90f),
        1.0f to backgroundColor,
      )
    }

  val accentGreen =
    if (isNothing) nothingTokens.textPrimary else CadenceTokens.positive
  val accentOnGreen =
    if (isNothing) nothingTokens.canvas else Color.Black

  var showArtistOptionsSheet by rememberSaveable { mutableStateOf(false) }

  val relatedArtists =
    remember(artistPage) {
      artistPage?.sections
        ?.flatMap { it.items }
        ?.filterIsInstance<ArtistItem>()
        ?.distinctBy { it.id }
        .orEmpty()
    }

  Box(modifier = Modifier.fillMaxSize().background(backgroundColor)) {
    LazyColumn(
      state = lazyListState,
      contentPadding = PaddingValues(bottom = bottomInset + 24.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      item(key = "header", contentType = CONTENT_TYPE_HEADER) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .then(
                if (isNothing) Modifier
                else Modifier.background(heroGradientBrush),
              ),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .padding(top = systemBarsTopPadding + AppBarHeight + 10.dp)
                .padding(horizontal = 16.dp),
          ) {
            Text(
              text = artistName,
              color =
                if (isNothing) nothingTokens.textPrimary
                else MaterialTheme.colorScheme.onSurface,
              fontSize = 32.sp,
              lineHeight = 36.sp,
              fontWeight = FontWeight.ExtraBold,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(18.dp))

            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            ) {
              // Follow / Following pill (wired identically to ArtistScreen)
              Surface(
                shape = CircleShape,
                color =
                  if (isSubscribed) Color.White.copy(alpha = 0.14f)
                  else Color.Transparent,
                border =
                  BorderStroke(
                    1.dp,
                    if (isSubscribed) Color.White.copy(alpha = 0.32f)
                    else Color.White.copy(alpha = 0.50f),
                  ),
                modifier = Modifier.heightIn(min = 34.dp).semantics { role = Role.Button },
                onClick = onToggleFollow,
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                ) {
                  Text(
                    text =
                      if (isSubscribed) stringResource(R.string.following_state)
                      else stringResource(R.string.follow_action),
                    style =
                      MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                      ),
                    color =
                      if (isNothing) nothingTokens.textPrimary
                      else Color.White,
                    maxLines = 1,
                  )
                }
              }

              Spacer(Modifier.width(6.dp))

              // Unified Spotify-style 4-state Download button
              echo.music.iad1tya.ui.component.SmartDownloadButton(
                title = artistName.ifBlank { "Artist" },
                aggregate = downloadAggregate,
                iconSize = 22.dp,
                touchSize = 44.dp,
                idleTint = Color.White.copy(alpha = if (songs.isNotEmpty()) 0.78f else 0.34f),
                onStartDownload = onStartDownloadAll,
                onPauseAll = { downloadCoordinator.pauseAll() },
                onResumeAll = { downloadCoordinator.resumeAll() },
                onCancelPending = {
                  downloadCoordinator.cancelPendingForCollection(
                    collectionId = collectionId,
                    songIds = liveJobs[collectionId]?.songIds ?: songs.map { it.id },
                  )
                },
                onRetryFailed = {
                  downloadCoordinator.retryFailedForCollection(collectionId, songs)
                },
                onConfirmRemoveAll = {
                  downloadCoordinator.removeCollectionDownloads(
                    collectionId = collectionId,
                    songIds = liveJobs[collectionId]?.songIds ?: songs.map { it.id },
                  )
                },
              )

              // Artist three-dots options sheet
              MaterialIconButton(
                onClick = { showArtistOptionsSheet = true },
                modifier = Modifier.size(44.dp),
              ) {
                Icon(
                  painter = painterResource(R.drawable.more_vert),
                  contentDescription = stringResource(R.string.more_options),
                  tint = Color.White.copy(alpha = 0.78f),
                  modifier = Modifier.size(22.dp),
                )
              }

              Spacer(Modifier.weight(1f))

              if (!isGuest && songs.isNotEmpty()) {
                // Shuffle toggle
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(44.dp)
                      .clip(CircleShape)
                      .clickable(onClick = onShuffleArtist),
                ) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.shuffle),
                      contentDescription = stringResource(R.string.shuffle),
                      tint =
                        if (isShuffleOn) accentGreen
                        else Color.White.copy(alpha = 0.85f),
                      modifier = Modifier.size(23.dp),
                    )
                    if (isShuffleOn) {
                      Spacer(Modifier.height(2.dp))
                      Box(
                        modifier =
                          Modifier.size(4.dp)
                            .clip(CircleShape)
                            .background(accentGreen),
                      )
                    }
                  }
                }

                Spacer(Modifier.width(8.dp))

                // Green circular Play / Pause button
                Surface(
                  onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlayPauseArtist()
                  },
                  shape = CircleShape,
                  color = accentGreen,
                  contentColor = accentOnGreen,
                  modifier = Modifier.size(52.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      painter =
                        painterResource(
                          if (isCurrentArtistPlaying) R.drawable.pause else R.drawable.play,
                        ),
                      contentDescription =
                        stringResource(
                          if (isCurrentArtistPlaying) R.string.pause else R.string.play,
                        ),
                      modifier = Modifier.size(24.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      itemsIndexed(
        items = songs,
        key = { _, item -> item.id },
        contentType = { _, _ -> "artist_song" },
      ) { index, song ->
        val subtitleText =
          song.album?.title?.takeIf { it.isNotBlank() }
            ?: song.song.albumName?.takeIf { it.isNotBlank() }
            ?: resolvedAlbumNames[song.id]?.takeIf { it.isNotBlank() }
            ?: song.artists.joinToString { it.name }.ifBlank { artistName }

        val rowDownload = liveDownloads[song.id]
        ArtistCleanTrackRow(
          song = song,
          subtitle = subtitleText,
          isActive = song.id == mediaMetadata?.id,
          activeColor = accentGreen,
          downloadState = rowDownload?.state,
          downloadPercent = rowDownload?.percentDownloaded ?: -1f,
          isPinned = song.id in livePinnedIds,
          onClick = {
            if (song.id == mediaMetadata?.id) {
              playerConnection.togglePlayPause()
            } else {
              playerConnection.playQueue(
                ListQueue(
                  title = artistName.ifBlank { context.getString(R.string.queue_all_songs) },
                  items = songs.map { it.toMediaItem() },
                  startIndex = index,
                ),
              )
            }
          },
          onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            menuState.show {
              SongMenu(
                originalSong = song,
                navController = navController,
                onDismiss = menuState::dismiss,
              )
            }
          },
          onMoreClick = {
            menuState.show {
              SongMenu(
                originalSong = song,
                navController = navController,
                onDismiss = menuState::dismiss,
              )
            }
          },
          modifier = Modifier.animateItem(),
        )
      }
    }

    // Collapsing sticky top bar (tinted backdrop drawn in draw phase — 0 recomposition)
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .drawBehind {
            val a = topBarCollapseProgress()
            if (a > 0.005f) {
              drawRect(color = stickyTargetColor.copy(alpha = a))
            }
          }
          .statusBarsPadding()
          .height(AppBarHeight),
    ) {
      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = navController::navigateUp,
          onLongClick = navController::backToMain,
        ) {
          Icon(
            painterResource(R.drawable.arrow_back),
            contentDescription = "Back",
            tint = Color.White,
          )
        }

        Spacer(Modifier.width(4.dp))

        Text(
          text = artistName,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier =
            Modifier.weight(1f)
              .padding(end = 76.dp)
              .graphicsLayer {
                alpha = ((topBarCollapseProgress() - 0.55f) / 0.45f).coerceIn(0f, 1f)
              },
        )
      }
    }

    // Subtle hairline divider under collapsed sticky top bar
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .padding(top = systemBarsTopPadding + AppBarHeight)
          .height(0.5.dp)
          .drawBehind {
            val p = topBarCollapseProgress()
            if (p > 0.85f) {
              drawRect(color = Color.White.copy(alpha = 0.08f * ((p - 0.85f) / 0.15f)))
            }
          },
    )

    // Overlapping circular green Play/Pause FAB settling on sticky top bar seam
    if (!isGuest && songs.isNotEmpty()) {
      val stickyPlayAlpha by
        animateFloatAsState(
          targetValue = if (showStickyPlayButton) 1f else 0f,
          animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
          label = "artist_songs_sticky_play_alpha",
        )
      if (stickyPlayAlpha > 0.01f) {
        Surface(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPlayPauseArtist()
          },
          shape = CircleShape,
          color = accentGreen,
          contentColor = accentOnGreen,
          shadowElevation = 8.dp,
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(top = systemBarsTopPadding + AppBarHeight - 24.dp, end = 20.dp)
              .size(48.dp)
              .graphicsLayer {
                alpha = stickyPlayAlpha
                val s = 0.78f + (0.22f * stickyPlayAlpha)
                scaleX = s
                scaleY = s
              },
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              painter =
                painterResource(
                  if (isCurrentArtistPlaying) R.drawable.pause else R.drawable.play,
                ),
              contentDescription =
                stringResource(
                  if (isCurrentArtistPlaying) R.string.pause else R.string.play,
                ),
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
    }
  }

  if (showArtistOptionsSheet) {
    val sheetMonthly =
      ListenerFormatUtils.formatMonthlyListeners(
        artistPage?.monthlyListenerCount,
        stringResource(R.string.monthly_listeners),
      ) ?: ListenerFormatUtils.formatSubscribers(
        artistPage?.subscriberCountText,
        stringResource(R.string.subscribers),
      )
    ArtistOptionsBottomSheet(
      artistId = viewModel.artistId,
      artistName = artistName.ifBlank { "Artist" },
      artistThumbnail = artistThumbnail,
      shareLink = artistPage?.artist?.shareLink,
      isFollowing = isSubscribed,
      isBlocked = isBlocked,
      hasRadio = artistPage?.artist?.radioEndpoint != null || songs.isNotEmpty(),
      monthlyListenersText = sheetMonthly,
      description = artistPage?.description,
      relatedArtists = relatedArtists,
      onDismiss = { showArtistOptionsSheet = false },
      onToggleFollow = onToggleFollow,
      onToggleBlock = onToggleBlock,
      onStartJam = { navController.navigate("listen_together_from_topbar") },
      onGoToRadio = {
        val radioEndpoint = artistPage?.artist?.radioEndpoint
        if (radioEndpoint != null) {
          playerConnection.playQueue(YouTubeQueue(radioEndpoint))
        } else if (songs.isNotEmpty()) {
          playerConnection.playShuffledQueue(
            ListQueue(
              title = "${artistName.ifBlank { "Artist" }} Radio",
              items = songs.shuffled().map { it.toMediaItem() },
            ),
          )
        }
      },
      onOpenRelatedArtist = { related ->
        navController.navigate("artist/${related.id}")
      },
      downloadState = downloadState,
      onToggleDownload = if (songs.isNotEmpty()) onToggleDownload else null,
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtistCleanTrackRow(
  song: Song,
  subtitle: String,
  isActive: Boolean,
  activeColor: Color,
  downloadState: Int? = null,
  downloadPercent: Float = -1f,
  isPinned: Boolean = false,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(start = 16.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
  ) {
    AsyncImage(
      model = song.thumbnailUrl,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(50.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant),
    )

    Spacer(Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = song.song.title,
        color = if (isActive) activeColor else MaterialTheme.colorScheme.onSurface,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        CadenceIcon.Download(
          state = downloadState,
          percentDownloaded = downloadPercent,
          isPinned = isPinned,
        )
        if (song.song.explicit) {
          CadenceIcon.Explicit(
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            trailingSpacing = 5.dp,
          )
        }
        Text(
          text = subtitle,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 13.5.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    MaterialIconButton(
      onClick = onMoreClick,
      modifier = Modifier.size(44.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.more_vert),
        contentDescription = stringResource(R.string.more_options),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}
