package echo.music.iad1tya.ui.screens

import echo.music.iad1tya.extensions.toMediaItem

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachIndexed
import androidx.compose.ui.util.fastForEachReversed
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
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
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AlbumCanvasEnabledKey
import echo.music.iad1tya.constants.AppBarHeight
import echo.music.iad1tya.constants.DataSaverEnabledKey
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.playback.DownloadUtil
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.LocalAlbumRadio
import echo.music.iad1tya.ui.component.ExpandableText
import echo.music.iad1tya.ui.component.HeartBurstIcon
import echo.music.iad1tya.ui.component.IconButton as EchoIconButton
import echo.music.iad1tya.ui.component.LinkSegment
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.NavigationTitle
import echo.music.iad1tya.ui.component.NothingArtworkFrame
import echo.music.iad1tya.ui.component.YouTubeGridItem
import echo.music.iad1tya.ui.menu.AlbumMenu
import echo.music.iad1tya.ui.menu.SelectionSongMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.utils.makeTimeString
import com.music.innertube.models.SongItem
import com.music.innertube.models.PlaylistItem
import echo.music.iad1tya.ui.player.CanvasArtworkPlayer
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.PlayerColorExtractor
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.AlbumViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun AlbumScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: AlbumViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val database = LocalDatabase.current
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val playerConnection = LocalPlayerConnection.current ?: return

  val scope = androidx.compose.runtime.rememberCoroutineScope()

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val playlistId by viewModel.playlistId.collectAsStateWithLifecycle()
  val albumWithSongs by viewModel.albumWithSongs.collectAsStateWithLifecycle()
  val otherVersions by viewModel.otherVersions.collectAsStateWithLifecycle()
  val releasesForYou by viewModel.releasesForYou.collectAsStateWithLifecycle()
  val relatedVideos by viewModel.relatedVideos.collectAsStateWithLifecycle()
  val relatedPlaylists by viewModel.relatedPlaylists.collectAsStateWithLifecycle()
  val copyrightLines by viewModel.copyrightLines.collectAsStateWithLifecycle()
  val description by viewModel.description.collectAsStateWithLifecycle()
  val descriptionRuns by viewModel.descriptionRuns.collectAsStateWithLifecycle()
  val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)
  val dataSaverEnabled by rememberPreference(key = DataSaverEnabledKey, defaultValue = false)
  val hideVideoSongsPref by rememberPreference(key = HideVideoSongsKey, defaultValue = false)
  val hideVideoSongs = if (dataSaverEnabled) true else hideVideoSongsPref
  val albumCanvasEnabledPref by rememberPreference(key = AlbumCanvasEnabledKey, defaultValue = false)
  val albumCanvasEnabled = if (dataSaverEnabled) false else albumCanvasEnabledPref

  val canvasArtwork =
    rememberAlbumCanvas(
      albumTitle = albumWithSongs?.album?.title,
      artistName = albumWithSongs?.artists?.firstOrNull()?.name,
      firstSongTitle = albumWithSongs?.songs?.firstOrNull()?.song?.title,
    )

  val filteredSongs =
    remember(albumWithSongs, hideExplicit, hideVideoSongs) {
      var songs = albumWithSongs?.songs ?: emptyList()
      if (hideExplicit) songs = songs.filter { !it.song.explicit }
      if (hideVideoSongs) songs = songs.filter { !it.song.isVideo }
      songs
    }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = remember { mutableStateListOf<String>() }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }
  if (inSelectMode) {
    BackHandler(onBack = onExitSelectionMode)
  }

  LaunchedEffect(filteredSongs) {
    selection.fastForEachReversed { songId ->
      if (filteredSongs.find { it.id == songId } == null) {
        selection.remove(songId)
      }
    }
  }

  val downloadUtil = LocalDownloadUtil.current
  val liveDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()
  val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
  val downloadState =
    remember(albumWithSongs, liveDownloads) {
      val songs = albumWithSongs?.songs?.map { it.id }
      if (songs.isNullOrEmpty()) Download.STATE_STOPPED
      else DownloadUtil.computeDownloadState(songs, liveDownloads)
    }

  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val backgroundColor = if (isNothing) nothingTokens.canvas else MaterialTheme.colorScheme.background
  val fallbackColorInt = MaterialTheme.colorScheme.surfaceVariant.toArgb()

  // Extract dominant color from album cover via shared 96x96 LRU cache
  var rawDominantColor by remember { mutableStateOf<Color?>(null) }
  val thumbUrl = albumWithSongs?.album?.thumbnailUrl
  LaunchedEffect(thumbUrl, fallbackColorInt) {
    if (thumbUrl != null) {
      val entry =
        echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getOrExtract(
          context = context,
          url = thumbUrl,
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
      label = "album_dominant_color",
    )

  val lazyListState = rememberLazyListState()
  val isTablet = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current > 600.dp
  val coverSizeDp = if (isTablet) 260.dp else 228.dp
  val coverSizePx = with(density) { coverSizeDp.toPx() }
  val topBarCollapseRangePx = with(density) { 260.dp.toPx() }
  val actionRowTriggerPx = with(density) { (coverSizeDp + 190.dp).toPx() }

  // 0f at top, 1f when scrolled past artwork & title (read inside draw/graphicsLayer only!)
  val topBarCollapseProgress: () -> Float =
    remember(lazyListState, topBarCollapseRangePx) {
      {
        if (lazyListState.firstVisibleItemIndex > 0) 1f
        else (lazyListState.firstVisibleItemScrollOffset / topBarCollapseRangePx).coerceIn(0f, 1f)
      }
    }

  // Smoothly reveals the floating circular Play/Pause button on the sticky top bar seam
  val showStickyPlayButton by remember {
    derivedStateOf {
      when {
        lazyListState.firstVisibleItemIndex > 0 -> true
        else -> lazyListState.firstVisibleItemScrollOffset >= actionRowTriggerPx
      }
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
        0.38f to dominantColor.copy(alpha = 0.56f),
        0.72f to dominantColor.copy(alpha = 0.22f),
        0.94f to backgroundColor.copy(alpha = 0.96f),
        1.0f to backgroundColor,
      )
    }

  val currentAlbum = albumWithSongs
  val isCurrentAlbumPlaying = isPlaying && mediaMetadata?.album?.id == currentAlbum?.album?.id
  val onPlayPauseAlbum: () -> Unit = {
    currentAlbum?.let { album ->
      if (isPlaying && mediaMetadata?.album?.id == album.album.id) {
        playerConnection.player.pause()
      } else if (mediaMetadata?.album?.id == album.album.id) {
        playerConnection.player.play()
      } else {
        playerConnection.service.getAutomix(playlistId)
        playerConnection.playQueue(LocalAlbumRadio(album))
      }
    }
  }

  val systemBarsTopPadding = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
  val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

  Box(
    modifier = Modifier.fillMaxSize().background(backgroundColor),
  ) {
    LazyColumn(
      state = lazyListState,
      contentPadding = PaddingValues(bottom = bottomInset + 28.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      val album = albumWithSongs
      if (album != null && album.songs.isNotEmpty()) {
        // 1. Spotify-style Ambient Gradient Header + Centered Cover + Left-Aligned Meta + Action Bar
        item(key = "album_hero", contentType = "album_hero") {
          val hasExplicitContent = remember(album) { album.album.explicit }
          val metadataText = remember(album) {
            buildString {
              append("Album")
              if (album.album.year != null) append(" • ${album.album.year}")
              append(" • ${album.songs.size} tracks")
              val totalDuration = album.songs.sumOf { it.song.duration }
              val hours = totalDuration / 3600
              val minutes = (totalDuration % 3600) / 60
              if (hours > 0) append(" • ${hours}h ${minutes}m")
              else if (minutes > 0) append(" • ${minutes}m")
            }
          }

          Box(
            modifier =
              Modifier.fillMaxWidth()
                .then(
                  if (!isNothing) {
                    Modifier.background(heroGradientBrush)
                  } else {
                    Modifier
                  },
                ),
          ) {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(top = systemBarsTopPadding + AppBarHeight + 6.dp)
                  .padding(horizontal = 16.dp),
            ) {
              // Centered square album artwork with subtle GPU scroll-scale & fade
              Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
              ) {
                val artworkModifier =
                  Modifier.size(coverSizeDp).graphicsLayer {
                    val scrollOffset =
                      if (lazyListState.firstVisibleItemIndex == 0) {
                        lazyListState.firstVisibleItemScrollOffset.toFloat()
                      } else {
                        coverSizePx
                      }
                    val fraction = (scrollOffset / (coverSizePx * 1.15f)).coerceIn(0f, 1f)
                    val scale = 1f - (0.14f * fraction)
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - (0.85f * fraction)
                    translationY = scrollOffset * 0.18f
                  }

                if (isNothing) {
                  NothingArtworkFrame(
                    cornerRadius = 16.dp,
                    showCropMarks = true,
                    modifier = artworkModifier,
                  ) {
                    val heroImgModel =
                      remember(album.album.thumbnailUrl, coverSizePx) {
                        coil3.request.ImageRequest.Builder(context)
                          .data(album.album.thumbnailUrl)
                          .size(coverSizePx.toInt().coerceAtLeast(360))
                          .build()
                      }
                    AsyncImage(
                      model = heroImgModel,
                      contentDescription = album.album.title,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                } else {
                  Box(
                    modifier =
                      artworkModifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                  ) {
                    val heroImgModel =
                      remember(album.album.thumbnailUrl, coverSizePx) {
                        coil3.request.ImageRequest.Builder(context)
                          .data(album.album.thumbnailUrl)
                          .size(coverSizePx.toInt().coerceAtLeast(360))
                          .build()
                      }
                    AsyncImage(
                      model = heroImgModel,
                      contentDescription = album.album.title,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                    if (albumCanvasEnabled && canvasArtwork != null) {
                      CanvasArtworkPlayer(
                        primaryUrl = canvasArtwork.animated,
                        fallbackUrl = canvasArtwork.videoUrl,
                        isPlaying = true,
                        modifier = Modifier.fillMaxSize(),
                      )
                    }
                  }
                }
              }

              Spacer(Modifier.height(24.dp))

              // Left-aligned Album Title
              Text(
                text = if (isNothing) album.album.title.uppercase() else album.album.title,
                style =
                  if (isNothing) NothingTextStyles.screenTitle.copy(fontSize = 22.sp)
                  else
                    MaterialTheme.typography.headlineSmall.copy(
                      fontSize = 24.sp,
                      lineHeight = 30.sp,
                      fontWeight = FontWeight.Bold,
                      letterSpacing = (-0.4).sp,
                    ),
                color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )

              Spacer(Modifier.height(10.dp))

              // Artist Row (single artist with circular avatar, or clickable multi-artist links)
              if (album.artists.size == 1) {
                val artist = album.artists.first()
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier =
                    Modifier.clip(RoundedCornerShape(8.dp))
                      .combinedClickable(onClick = { navController.navigate("artist/${artist.id}") })
                      .padding(vertical = 2.dp),
                ) {
                  AsyncImage(
                    model = artist.thumbnailUrl,
                    contentDescription = artist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(24.dp).clip(CircleShape),
                  )
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = artist.name,
                    style =
                      if (isNothing) NothingTextStyles.body
                      else MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              } else if (album.artists.size > 1) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(vertical = 2.dp),
                ) {
                  // Overlapping circular artist avatars (Spotify style)
                  val avatarArtists = album.artists.take(3)
                  Box(
                    modifier =
                      Modifier.width((24 + (avatarArtists.size - 1) * 16).dp).height(24.dp),
                  ) {
                    avatarArtists.fastForEachIndexed { index, artist ->
                      AsyncImage(
                        model = artist.thumbnailUrl,
                        contentDescription = artist.name,
                        contentScale = ContentScale.Crop,
                        modifier =
                          Modifier.size(24.dp)
                            .graphicsLayer { translationX = with(density) { (index * 16).dp.toPx() } }
                            .clip(CircleShape)
                            .border(1.5.dp, dominantColor.copy(alpha = 0.65f), CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                      )
                    }
                  }
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text =
                      buildAnnotatedString {
                        album.artists.fastForEachIndexed { index, artist ->
                          withLink(
                            LinkAnnotation.Clickable(artist.id) {
                              navController.navigate("artist/${artist.id}")
                            },
                          ) {
                            append(artist.name)
                          }
                          if (index != album.artists.lastIndex) append(" • ")
                        }
                      },
                    style =
                      if (isNothing) NothingTextStyles.body
                      else MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                }
              }

              Spacer(Modifier.height(6.dp))

              // Subtle Album Metadata Line
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = if (isNothing) metadataText.uppercase() else metadataText,
                  style =
                    if (isNothing) NothingTextStyles.monoIndex
                    else MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                  color =
                    if (isNothing) nothingTokens.textSecondary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (hasExplicitContent) {
                  Spacer(Modifier.width(6.dp))
                  echo.music.iad1tya.ui.component.Icon.Explicit(
                    tint =
                      if (isNothing) nothingTokens.textSecondary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              Spacer(Modifier.height(14.dp))

              // Spacious Spotify-style Action Bar
              Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                // Left utility icons: Save/Like, Download, Share, More
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  val isSavedAlbum = album.album.bookmarkedAt != null
                  val rootSnackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
                  echo.music.iad1tya.ui.component.SaveToggleButton(
                    saved = isSavedAlbum,
                    iconSize = 24.dp,
                    touchSize = 44.dp,
                    unsavedTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                      val willSave = !isSavedAlbum
                      database.query { update(album.album.localToggleLike()) }
                      album.album.playlistId?.takeIf { it.isNotBlank() }?.let { plId ->
                        echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                          context = context,
                          kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_PLAYLIST,
                          targetId = plId,
                          desiredSaved = willSave,
                        )
                      }
                      if (willSave) {
                        echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
                          context = context,
                          key = "album:${album.album.id}",
                        )
                      } else {
                        echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
                          context = context,
                          key = "album:${album.album.id}",
                        )
                      }
                      echo.music.iad1tya.ui.component.showLibraryFeedback(
                        message = if (willSave) "Added to Your Library" else "Removed from Your Library",
                        snackbarHostState = rootSnackbarHostState,
                        scope = scope,
                        context = context,
                      )
                    },
                  )

                  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
                  val liveJobs by downloadCoordinator.jobs.collectAsStateWithLifecycle()
                  val albumAggregate =
                    remember(album.album.id, album.songs, liveDownloads, livePinnedIds, liveJobs) {
                      downloadCoordinator.aggregateFor(
                        collectionId = album.album.id,
                        songIds = album.songs.map { it.id },
                        downloads = liveDownloads,
                        pinnedIds = livePinnedIds,
                      )
                    }
                  echo.music.iad1tya.ui.component.SmartDownloadButton(
                    title = album.album.title,
                    aggregate = albumAggregate,
                    iconSize = 22.dp,
                    touchSize = 44.dp,
                    idleTint =
                      if (isNothing) nothingTokens.textSecondary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    onStartDownload = {
                      downloadCoordinator.enqueueSongs(
                        collectionId = album.album.id,
                        title = album.album.title,
                        songs = album.songs,
                        artworkUrl = album.album.thumbnailUrl,
                      )
                    },
                    onPauseAll = { downloadCoordinator.pauseAll() },
                    onResumeAll = { downloadCoordinator.resumeAll() },
                    onCancelPending = {
                      downloadCoordinator.cancelPendingForCollection(
                        collectionId = album.album.id,
                        songIds = (liveJobs[album.album.id]?.songIds.orEmpty() + album.songs.map { it.id }).distinct(),
                      )
                    },
                    onRetryFailed = {
                      downloadCoordinator.retryFailedForCollection(
                        collectionId = album.album.id,
                        songs = album.songs,
                      )
                    },
                    onConfirmRemoveAll = {
                      downloadCoordinator.removeCollectionDownloads(
                        collectionId = album.album.id,
                        songIds = (liveJobs[album.album.id]?.songIds.orEmpty() + album.songs.map { it.id }).distinct(),
                      )
                    },
                  )

                  val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
                  IconButton(
                    onClick = {
                      if (openShare != null) {
                        openShare(
                          echo.music.iad1tya.ui.component.CadenceShareTarget.Album(
                            id = album.album.id,
                            title = album.album.title,
                            subtitle = album.artists.joinToString { it.name }.ifBlank { "Album" },
                            thumbnailUrl = album.album.thumbnailUrl,
                            spotifyId = album.album.id.takeIf { it.startsWith("SP_ALB_") }?.removePrefix("SP_ALB_"),
                            previewTracks =
                              album.songs.take(4).map { s ->
                                echo.music.iad1tya.ui.component.SharePreviewTrack(
                                  title = s.song.title,
                                  artist = s.artists.joinToString { it.name },
                                  thumbnailUrl = s.song.thumbnailUrl ?: album.album.thumbnailUrl,
                                )
                              },
                          ),
                        )
                      } else {
                        val intent =
                          Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                              Intent.EXTRA_TEXT,
                              "https://cadenceplay.vercel.app/playlist?list=${album.album.playlistId}",
                            )
                          }
                        context.startActivity(Intent.createChooser(intent, null))
                      }
                    },
                    modifier = Modifier.size(44.dp),
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.ios_share),
                      contentDescription = stringResource(R.string.share),
                      modifier = Modifier.size(21.dp),
                      tint =
                        if (isNothing) nothingTokens.textSecondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }

                  IconButton(
                    onClick = {
                      menuState.show {
                        AlbumMenu(
                          originalAlbum = Album(album.album, album.artists),
                          navController = navController,
                          onDismiss = menuState::dismiss,
                        )
                      }
                    },
                    modifier = Modifier.size(44.dp),
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.more_vert),
                      contentDescription = stringResource(R.string.more_options),
                      modifier = Modifier.size(22.dp),
                      tint =
                        if (isNothing) nothingTokens.textSecondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                Spacer(Modifier.weight(1f))

                // Right playback controls: Shuffle + prominent Circular Play/Pause button
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  IconButton(
                    onClick = {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      playerConnection.service.getAutomix(playlistId)
                      playerConnection.playShuffledQueue(
                        LocalAlbumRadio(album.copy(songs = album.songs.shuffled())),
                      )
                    },
                    modifier = Modifier.size(44.dp),
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.shuffle),
                      contentDescription = stringResource(R.string.shuffle_label),
                      modifier = Modifier.size(23.dp),
                      tint =
                        if (isNothing) nothingTokens.textSecondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }

                  Surface(
                    onClick = {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      onPlayPauseAlbum()
                    },
                    shape = CircleShape,
                    color =
                      if (isNothing) nothingTokens.textPrimary
                      else MaterialTheme.colorScheme.primary,
                    contentColor =
                      if (isNothing) nothingTokens.canvas
                      else MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(54.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        painter =
                          painterResource(
                            if (isCurrentAlbumPlaying) R.drawable.pause else R.drawable.play,
                          ),
                        contentDescription =
                          stringResource(if (isCurrentAlbumPlaying) R.string.pause else R.string.play),
                        modifier = Modifier.size(24.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // 2. Clean Spacious Tracklist (no repeated album thumbnails!)
        if (filteredSongs.isNotEmpty()) {
          itemsIndexed(
            items = filteredSongs,
            key = { _, song -> song.id },
            contentType = { _, _ -> "album_track" },
          ) { index, song ->
            val onCheckedChange: (Boolean) -> Unit = { checked ->
              if (checked) selection.add(song.id) else selection.remove(song.id)
            }
            val download = liveDownloads[song.id]
            val isActive = song.id == mediaMetadata?.id

            echo.music.iad1tya.ui.component.SwipeToSongBox(
              mediaItem = remember(song.id) { song.toMediaItem() },
              modifier = Modifier.animateItem(),
            ) {
              AlbumTrackRow(
                song = song,
                isActive = isActive,
                isPlaying = isPlaying,
                downloadState = download?.state,
                percentDownloaded = download?.percentDownloaded ?: -1f,
                isPinned = song.id in livePinnedIds,
                inSelectMode = inSelectMode,
                isSelected = song.id in selection,
                onCheckedChange = onCheckedChange,
                onClick = {
                  if (inSelectMode) {
                    onCheckedChange(song.id !in selection)
                  } else if (isActive) {
                    playerConnection.togglePlayPause()
                  } else {
                    playerConnection.service.getAutomix(playlistId)
                    playerConnection.playQueue(LocalAlbumRadio(album, startIndex = index))
                  }
                },
                onLongClick = {
                  if (!inSelectMode) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    inSelectMode = true
                    onCheckedChange(true)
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
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }

        // 2b. Track count & duration summary (e.g. "10 songs · 22 min")
        item(key = "album_summary", contentType = "album_summary") {
          val totalDurationSec = remember(album) { album.songs.sumOf { it.song.duration } }
          val summaryText =
            remember(album, totalDurationSec) {
              val hours = totalDurationSec / 3600
              val minutes = (totalDurationSec % 3600) / 60
              val songWord = if (album.songs.size == 1) "song" else "songs"
              buildString {
                append("${album.songs.size} $songWord")
                if (hours > 0) append(" · ${hours} hr ${minutes} min")
                else if (minutes > 0) append(" · ${minutes} min")
              }
            }
          Text(
            text = summaryText,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color =
              if (isNothing) nothingTokens.textSecondary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
          )
        }

        // 2c. Related music videos (16:9 horizontal shelf)
        if (relatedVideos.isNotEmpty()) {
          item(key = "related_videos_title", contentType = "section_title") {
            Text(
              text = "Related music videos",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
              color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
            )
          }
          item(key = "related_videos_list", contentType = "horizontal_carousel") {
            LazyRow(
              contentPadding = PaddingValues(horizontal = 20.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              items(items = relatedVideos, key = { it.id }, contentType = { "related_video" }) { video ->
                AlbumRelatedVideoCard(
                  video = video,
                  onClick = {
                    playerConnection.playQueue(YouTubeQueue.radio(video.toMediaMetadata()))
                  },
                  onMoreClick = {
                    menuState.show {
                      YouTubeSongMenu(
                        song = video,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                      )
                    }
                  },
                )
              }
            }
          }
        }

        // 2d. You might also like (YouTube Music mixes & playlists)
        if (relatedPlaylists.isNotEmpty()) {
          item(key = "you_might_like_title", contentType = "section_title") {
            Text(
              text = "You might also like",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
              color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp),
            )
          }
          item(key = "you_might_like_list", contentType = "horizontal_carousel") {
            LazyRow(
              contentPadding = PaddingValues(horizontal = 20.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              items(items = relatedPlaylists, key = { it.id }, contentType = { "related_playlist" }) { playlist ->
                AlbumMixCard(
                  playlist = playlist,
                  onClick = { navController.navigate("online_playlist/${playlist.id}") },
                  onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuState.show {
                      YouTubePlaylistMenu(
                        playlist = playlist,
                        coroutineScope = scope,
                        onDismiss = menuState::dismiss,
                      )
                    }
                  },
                )
              }
            }
          }
        }

        // 3. About Album section gracefully below discovery shelves
        item(key = "about_album", contentType = "about_album") {
          val staticDescription =
            remember(album) {
              "${album.album.title} is an album by ${album.artists.joinToString { it.name }}${
                if (album.album.year != null) ", released in ${album.album.year}" else ""
              }. This collection features ${album.songs.size} tracks."
            }

          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 28.dp),
          ) {
            Text(
              text = stringResource(R.string.about_album),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(bottom = 8.dp),
            )
            ExpandableText(
              text = description ?: staticDescription,
              runs =
                descriptionRuns?.map {
                  LinkSegment(text = it.text, url = it.navigationEndpoint?.urlEndpoint?.url)
                },
              collapsedMaxLines = 3,
            )
          }
        }

        // 4. Other Versions & Releases For You
        if (otherVersions.isNotEmpty()) {
          item(key = "other_versions_title", contentType = "section_title") {
            NavigationTitle(
              title = stringResource(R.string.other_versions),
              modifier = Modifier.padding(top = 12.dp).animateItem(),
            )
          }
          item(key = "other_versions_list", contentType = "horizontal_carousel") {
            LazyRow(
              contentPadding =
                WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues(),
            ) {
              items(items = otherVersions.distinctBy { it.id }, key = { it.id }, contentType = { "other_version" }) { item ->
                YouTubeGridItem(
                  item = item,
                  isActive = mediaMetadata?.album?.id == item.id,
                  isPlaying = isPlaying,
                  coroutineScope = scope,
                  modifier =
                    Modifier.combinedClickable(
                        onClick = { navController.navigate("album/${item.id}") },
                        onLongClick = {
                          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                          menuState.show {
                            YouTubeAlbumMenu(
                              albumItem = item,
                              navController = navController,
                              onDismiss = menuState::dismiss,
                            )
                          }
                        },
                      )
                      .animateItem(),
                )
              }
            }
          }
        }

        if (releasesForYou.isNotEmpty()) {
          item(key = "releases_for_you_title", contentType = "section_title") {
            NavigationTitle(
              title = stringResource(R.string.releases_for_you),
              modifier = Modifier.padding(top = 8.dp).animateItem(),
            )
          }
          item(key = "releases_for_you_list", contentType = "horizontal_carousel") {
            LazyRow(
              contentPadding =
                WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues(),
            ) {
              items(items = releasesForYou.distinctBy { it.id }, key = { it.id }, contentType = { "release_for_you" }) { item ->
                YouTubeGridItem(
                  item = item,
                  isActive = mediaMetadata?.album?.id == item.id,
                  isPlaying = isPlaying,
                  coroutineScope = scope,
                  modifier =
                    Modifier.combinedClickable(
                        onClick = { navController.navigate("album/${item.id}") },
                        onLongClick = {
                          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                          menuState.show {
                            YouTubeAlbumMenu(
                              albumItem = item,
                              navController = navController,
                              onDismiss = menuState::dismiss,
                            )
                          }
                        },
                      )
                      .animateItem(),
                )
              }
            }
          }
        }

        // 5. © / ℗ Copyright & label lines (Spotify style)
        item(key = "album_copyright", contentType = "album_copyright") {
          val resolvedLines =
            remember(copyrightLines, album) {
              if (copyrightLines.isNotEmpty()) {
                copyrightLines
              } else {
                val year = album.album.year
                val primaryArtist = album.artists.firstOrNull()?.name.orEmpty()
                if (year != null && primaryArtist.isNotBlank()) {
                  listOf("© $year $primaryArtist", "℗ $year $primaryArtist")
                } else if (primaryArtist.isNotBlank()) {
                  listOf("© $primaryArtist")
                } else {
                  emptyList()
                }
              }
            }
          if (resolvedLines.isNotEmpty()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              resolvedLines.forEach { line ->
                Text(
                  text = line,
                  style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                  color =
                    if (isNothing) nothingTokens.textSecondary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        item(key = "bottom_spacer", contentType = "spacer") { Spacer(Modifier.height(48.dp)) }
      } else {
        item(key = "loading", contentType = "loading") {
          echo.music.iad1tya.ui.component.CadenceDetailHeroSkeleton(
            showDownloadButton = true,
            trackCount = 6,
            coverSizeOverride = coverSizeDp,
            modifier =
              Modifier.fillMaxWidth()
                .padding(top = systemBarsTopPadding + AppBarHeight + 16.dp),
          )
        }
      }
    }

    // Smooth Collapsing Sticky Top Bar (tinted backdrop drawn in draw phase — 0 recomposition!)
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
        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (inSelectMode) {
          IconButton(onClick = onExitSelectionMode) {
            Icon(painter = painterResource(R.drawable.close), contentDescription = "Exit selection")
          }
          Text(
            text = pluralStringResource(R.plurals.n_selected, selection.size, selection.size),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
          )
          Checkbox(
            checked = selection.size == filteredSongs.size && selection.isNotEmpty(),
            onCheckedChange = {
              if (selection.size == filteredSongs.size) {
                selection.clear()
              } else {
                selection.clear()
                selection.addAll(filteredSongs.map { it.id })
              }
            },
          )
          IconButton(
            enabled = selection.isNotEmpty(),
            onClick = {
              menuState.show {
                SelectionSongMenu(
                  songSelection =
                    selection.mapNotNull { songId -> filteredSongs.find { it.id == songId } },
                  onDismiss = menuState::dismiss,
                  clearAction = onExitSelectionMode,
                )
              }
            },
          ) {
            Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
          }
        } else {
          // Back button: subtle dark circle when over gradient, seamlessly bare once top bar fills in (0 recomposition!)
          EchoIconButton(
            onClick = { navController.navigateUp() },
            onLongClick = { navController.backToMain() },
            modifier =
              Modifier.size(40.dp)
                .drawBehind {
                  if (isNothing) {
                    drawCircle(color = nothingTokens.surface1.copy(alpha = 0.9f))
                  } else {
                    val backScrimAlpha = ((1f - topBarCollapseProgress()) * 0.38f).coerceIn(0f, 0.38f)
                    if (backScrimAlpha > 0.005f) {
                      drawCircle(color = Color.Black.copy(alpha = backScrimAlpha))
                    }
                  }
                }
                .then(
                  if (isNothing) Modifier.border(1.dp, nothingTokens.border, CircleShape)
                  else Modifier,
                ),
          ) {
            Icon(
              painter = painterResource(R.drawable.arrow_back_ios),
              contentDescription = null,
              tint =
                if (isNothing) MaterialTheme.colorScheme.onSurface
                else androidx.compose.ui.graphics.lerp(Color.White, MaterialTheme.colorScheme.onSurface, topBarCollapseProgress()),
              modifier = Modifier.size(20.dp),
            )
          }

          Spacer(Modifier.width(8.dp))

          // Album title fades in smoothly once scrolled past the hero title (0 recomposition!)
          Text(
            text = currentAlbum?.album?.title.orEmpty(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
              Modifier.weight(1f)
                .padding(end = 8.dp)
                .graphicsLayer {
                  alpha = ((topBarCollapseProgress() - 0.55f) / 0.45f).coerceIn(0f, 1f)
                },
          )

          // Top-right translucent circular three-dots button (Spotify style)
          if (currentAlbum != null) {
            EchoIconButton(
              onClick = {
                menuState.show {
                  AlbumMenu(
                    originalAlbum = Album(currentAlbum.album, currentAlbum.artists),
                    navController = navController,
                    onDismiss = menuState::dismiss,
                  )
                }
              },
              onLongClick = {},
              modifier =
                Modifier.size(40.dp)
                  .drawBehind {
                    if (isNothing) {
                      drawCircle(color = nothingTokens.surface1.copy(alpha = 0.9f))
                    } else {
                      val scrimAlpha = ((1f - topBarCollapseProgress()) * 0.38f).coerceIn(0f, 0.38f)
                      if (scrimAlpha > 0.005f) {
                        drawCircle(color = Color.Black.copy(alpha = scrimAlpha))
                      }
                    }
                  }
                  .then(
                    if (isNothing) Modifier.border(1.dp, nothingTokens.border, CircleShape)
                    else Modifier,
                  ),
            ) {
              Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = stringResource(R.string.more_options),
                tint =
                  if (isNothing) MaterialTheme.colorScheme.onSurface
                  else androidx.compose.ui.graphics.lerp(Color.White, MaterialTheme.colorScheme.onSurface, topBarCollapseProgress()),
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }

    // Subtle hairline bottom border on sticky bar once fully collapsed (0 recomposition!)
    if (!inSelectMode) {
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
    }

    // Floating circular Play/Pause FAB settling cleanly on the sticky top bar seam (Spotify style)
    if (!inSelectMode && currentAlbum != null) {
      val stickyPlayAlpha by
        androidx.compose.animation.core.animateFloatAsState(
          targetValue = if (showStickyPlayButton) 1f else 0f,
          animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
          label = "sticky_play_alpha",
        )
      if (stickyPlayAlpha > 0.01f) {
        Surface(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPlayPauseAlbum()
          },
          shape = CircleShape,
          color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.primary,
          contentColor = if (isNothing) nothingTokens.canvas else MaterialTheme.colorScheme.onPrimary,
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
                painterResource(if (isCurrentAlbumPlaying) R.drawable.pause else R.drawable.play),
              contentDescription =
                stringResource(if (isCurrentAlbumPlaying) R.string.pause else R.string.play),
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumTrackRow(
  song: Song,
  isActive: Boolean,
  isPlaying: Boolean,
  downloadState: Int?,
  percentDownloaded: Float,
  isPinned: Boolean,
  inSelectMode: Boolean,
  isSelected: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val artistsText = remember(song) { song.artists.joinToString(", ") { it.name } }
  val titleColor =
    when {
      isActive && isNothing -> NothingRed
      isActive -> MaterialTheme.colorScheme.primary
      isNothing -> nothingTokens.textPrimary
      else -> MaterialTheme.colorScheme.onSurface
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(start = 20.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Text(
        text = song.song.title,
        style =
          MaterialTheme.typography.bodyLarge.copy(
            fontSize = 16.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
          ),
        color = titleColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (song.song.explicit) {
          echo.music.iad1tya.ui.component.Icon.Explicit(
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        echo.music.iad1tya.ui.component.Icon.Download(
          state = downloadState,
          percentDownloaded = percentDownloaded,
          isPinned = isPinned,
        )
        if (song.song.isVideo) {
          Icon(
            painter = painterResource(R.drawable.play),
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "Video •",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
        if (isActive && isPlaying) {
          Text(
            text = "Playing",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary,
            maxLines = 1,
          )
          Text(
            text = "•",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = artistsText,
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
          color =
            if (isNothing) nothingTokens.textSecondary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    if (inSelectMode) {
      Checkbox(
        checked = isSelected,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.padding(end = 8.dp),
      )
    } else {
      IconButton(
        onClick = onMoreClick,
        modifier = Modifier.size(44.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.more_vert),
          contentDescription = stringResource(R.string.more_options),
          modifier = Modifier.size(20.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun AlbumRelatedVideoCard(
  video: SongItem,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val durationText = remember(video.duration) { video.duration?.let { makeTimeString(it * 1000L) } }
  val subtitle = remember(video.artists) { video.artists.joinToString(", ") { it.name } }

  Column(
    modifier = Modifier.width(248.dp),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(140.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .combinedClickable(onClick = onClick, onLongClick = onMoreClick),
    ) {
      AsyncImage(
        model = video.thumbnail,
        contentDescription = video.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      if (!durationText.isNullOrBlank()) {
        Surface(
          color = Color.Black.copy(alpha = 0.68f),
          shape = RoundedCornerShape(6.dp),
          modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
        ) {
          Text(
            text = durationText,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
      Surface(
        color = Color.White.copy(alpha = 0.92f),
        shape = CircleShape,
        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(34.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            painter = painterResource(R.drawable.play),
            contentDescription = stringResource(R.string.play),
            tint = Color.Black,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = video.title,
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
          color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color =
              if (isNothing) nothingTokens.textSecondary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      IconButton(onClick = onMoreClick, modifier = Modifier.size(36.dp)) {
        Icon(
          painter = painterResource(R.drawable.more_vert),
          contentDescription = stringResource(R.string.more_options),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumMixCard(
  playlist: PlaylistItem,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val subtitle = remember(playlist.author, playlist.songCountText) {
    listOfNotNull(playlist.author?.name, playlist.songCountText).joinToString(" • ")
  }

  Column(
    modifier =
      Modifier.width(148.dp)
        .clip(RoundedCornerShape(10.dp))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick),
  ) {
    AsyncImage(
      model = playlist.thumbnail,
      contentDescription = playlist.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(148.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant),
    )
    Spacer(Modifier.height(8.dp))
    Text(
      text = playlist.title,
      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
      color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (subtitle.isNotBlank()) {
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
        color =
          if (isNothing) nothingTokens.textSecondary
          else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
