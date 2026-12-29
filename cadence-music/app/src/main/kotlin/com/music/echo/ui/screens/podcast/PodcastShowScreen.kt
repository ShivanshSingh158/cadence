@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package echo.music.iad1tya.ui.screens.podcast

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.core.net.toUri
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
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.joinByBullet
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.viewmodels.OnlinePlaylistViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

private enum class ShowTab(val label: String) {
  EPISODES("Episodes"),
  ABOUT("About"),
  MORE("More like this"),
}

/**
 * Dedicated Spotify-style Podcast Show screen — visually distinct from music playlists.
 * Zero unsupported clutter: NO Share button, NO fake rankings/ratings, NO Bell/Gear, NO Shuffle.
 */
@Composable
fun PodcastShowScreen(
  navController: NavController,
  viewModel: OnlinePlaylistViewModel,
  playlist: PlaylistItem,
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val playerConnection = LocalPlayerConnection.current ?: return

  val songs by viewModel.playlistSongs.collectAsStateWithLifecycle()
  val dbPlaylist by viewModel.dbPlaylist.collectAsStateWithLifecycle()
  val relatedItems by viewModel.relatedItems.collectAsStateWithLifecycle()
  val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
  val savedEpisodeIds by viewModel.savedEpisodeIds.collectAsStateWithLifecycle()
  val episodeProgress by PodcastProgress.entries.collectAsStateWithLifecycle()
  val downloads by downloadUtil.downloads.collectAsStateWithLifecycle()

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val currentMediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val followedKeysLive by echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
  val showChannelLinksLive by echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.collectAsStateWithLifecycle()
  val notifyMutedIds by viewModel.notifyMutedIds.collectAsStateWithLifecycle()
  val linkedChannelId =
    playlist.author?.id?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) }
      ?: echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(playlist.id, showChannelLinksLive)
  val isFollowed =
    remember(followedKeysLive, showChannelLinksLive, playlist.id, linkedChannelId) {
      echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(
        followedSnapshot = followedKeysLive,
        linksSnapshot = showChannelLinksLive,
        targetId = playlist.id,
        linkedChannelId = linkedChannelId,
      )
    }
  val notifyKey =
    echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(linkedChannelId ?: playlist.id)
  val isNotifyEnabled = notifyKey !in notifyMutedIds && playlist.id !in notifyMutedIds
  val rootShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  val relatedShows = remember(relatedItems) { relatedItems.filterIsInstance<PlaylistItem>() }

  var selectedTab by rememberSaveable { mutableStateOf(ShowTab.EPISODES) }
  var oldestFirst by rememberSaveable { mutableStateOf(false) }
  var unplayedOnly by rememberSaveable { mutableStateOf(false) }
  var downloadedOnly by rememberSaveable { mutableStateOf(false) }
  var isSearching by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }

  var actionSheetEpisode by remember { mutableStateOf<SongItem?>(null) }
  var detailsSheetEpisode by remember { mutableStateOf<SongItem?>(null) }
  var savedInSheetEpisode by remember { mutableStateOf<SongItem?>(null) }
  val hostScope = androidx.compose.runtime.rememberCoroutineScope()

  // Close inline search first on back press
  BackHandler(enabled = isSearching) {
    isSearching = false
    searchQuery = ""
  }

  // Extract subtle adaptive tint from the show's cover art via shared 96x96 LRU cache
  var headerTint by remember(playlist.thumbnail) { mutableStateOf(Color(0xFF1E3230)) }
  LaunchedEffect(playlist.thumbnail) {
    val url = playlist.thumbnail ?: return@LaunchedEffect
    val entry =
      echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getOrExtract(
        context = context,
        url = url,
        fallbackColor = Color(0xFF1E3230),
      ) ?: return@LaunchedEffect
    val palette = entry.palette
    val raw =
      palette.darkVibrantSwatch?.rgb
        ?: palette.mutedSwatch?.rgb
        ?: palette.dominantSwatch?.rgb
        ?: return@LaunchedEffect
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(raw, hsl)
    hsl[1] = hsl[1].coerceIn(0.18f, 0.45f)
    hsl[2] = hsl[2].coerceIn(0.16f, 0.28f)
    headerTint = Color(ColorUtils.HSLToColor(hsl))
  }
  val animatedHeaderTint by
    animateColorAsState(targetValue = headerTint, animationSpec = tween(420), label = "showTint")

  LaunchedEffect(oldestFirst, isSearching) {
    if (oldestFirst || isSearching) viewModel.loadAllSongs()
  }

  val lazyListState = rememberLazyListState()
  val isCollapsed by
    remember {
      derivedStateOf {
        lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 220
      }
    }

  LaunchedEffect(lazyListState) {
    snapshotFlow {
      val info = lazyListState.layoutInfo
      val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
      (info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 5) to songs.size
    }
      .distinctUntilChanged()
      .collect { (nearEnd, _) -> if (nearEnd) viewModel.loadMoreSongs() }
  }

  val visibleEpisodes =
    remember(songs, oldestFirst, unplayedOnly, downloadedOnly, searchQuery, episodeProgress, downloads) {
      val ordered = if (oldestFirst) songs.asReversed() else songs
      ordered.filter { ep ->
        val progress = episodeProgress[ep.id]
        val isDownloaded = downloads[ep.id]?.state == Download.STATE_COMPLETED
        val matchesUnplayed = !unplayedOnly || progress?.finished != true
        val matchesDownloaded = !downloadedOnly || isDownloaded
        val q = searchQuery.trim()
        val matchesQuery =
          q.isEmpty() ||
            ep.title.contains(q, ignoreCase = true) ||
            (ep.description?.contains(q, ignoreCase = true) == true)
        matchesUnplayed && matchesDownloaded && matchesQuery
      }
    }

  val totalDurationMs =
    remember(songs) { songs.sumOf { (it.duration ?: 0) * 1000L } }

  val playOrResumeEpisode: (SongItem, Boolean) -> Unit = { ep, openVideo ->
    val isCurrent = currentMediaMetadata?.id == ep.id
    if (isCurrent && !openVideo) {
      playerConnection.togglePlayPause()
    } else {
      echo.music.iad1tya.podcast.PodcastPlayerLauncher.openEpisode(
        playerConnection = playerConnection,
        item = ep,
        mode =
          if (openVideo) echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO
          else echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.AUDIO,
        queueItems = visibleEpisodes.ifEmpty { listOf(ep) },
        queueTitle = playlist.title,
        showBrowseId = playlist.id,
        showTitle = playlist.title,
      )
    }
  }

  val playOrResumeShow: () -> Unit = {
    val inProgress =
      songs.firstOrNull {
        val p = episodeProgress[it.id]
        p != null && !p.finished && p.positionMs > 0L
      }
    val nextUnplayed =
      (if (oldestFirst) songs.asReversed() else songs).firstOrNull {
        episodeProgress[it.id]?.finished != true
      }
    val target = inProgress ?: nextUnplayed ?: songs.firstOrNull()
    if (target != null) {
      playOrResumeEpisode(target, true)
    }
  }

  val toggleDownloadEpisode: (SongItem) -> Unit = { ep ->
    val state = downloads[ep.id]?.state
    if (state == Download.STATE_COMPLETED || state == Download.STATE_DOWNLOADING || state == Download.STATE_QUEUED) {
      downloadCoordinator.removeTrackDownloads(listOf(ep.id))
    } else {
      downloadCoordinator.enqueueTrackItems(
        listOf(ep),
        collectionType = echo.music.iad1tya.db.entities.PinnedDownloadEntity.TYPE_PODCAST,
      )
    }
  }

  val tabs =
    remember(relatedShows.isNotEmpty()) {
      buildList {
        add(ShowTab.EPISODES)
        add(ShowTab.ABOUT)
        if (relatedShows.isNotEmpty()) add(ShowTab.MORE)
      }
    }

  val showMetaLine =
    remember(songs.size) {
      when {
        songs.size == 1 -> "1 episode"
        songs.isNotEmpty() -> "${songs.size} episodes"
        else -> ""
      }
    }

  val moreCols =
    echo.music.iad1tya.ui.adaptive.adaptiveGridColumns(
      paneWidthDp = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current,
      minTileWidth = 148.dp,
      minColumns = 2,
      maxColumns = 5,
      horizontalPadding = 32.dp,
      spacing = 12.dp,
    )
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(CadenceTokens.canvas),
  ) {
    LazyColumn(
      state = lazyListState,
      contentPadding =
        PaddingValues(
          bottom =
            LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
              .asPaddingValues()
              .calculateBottomPadding() + 28.dp,
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      // Adaptive Gradient Hero Header (compact left art + right title/host + Follow/Play row)
      item(key = "show_hero", contentType = "show_hero") {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .background(
                Brush.verticalGradient(
                  0f to animatedHeaderTint,
                  0.78f to animatedHeaderTint.copy(alpha = 0.35f),
                  1f to CadenceTokens.canvas,
                ),
              )
              .statusBarsPadding()
              .padding(top = 56.dp, start = 16.dp, end = 16.dp, bottom = 14.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            AsyncImage(
              model = playlist.thumbnail,
              contentDescription = playlist.title,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(86.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(CadenceTokens.surfaceCard),
            )
            Spacer(Modifier.width(14.dp))
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Text(
                text = playlist.title,
                fontSize = 21.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              playlist.author?.name?.takeIf { it.isNotBlank() }?.let { host ->
                val authorId = playlist.author?.id
                Text(
                  text = host,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = Color.White.copy(alpha = 0.92f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier =
                    Modifier.clip(RoundedCornerShape(4.dp))
                      .clickable {
                        val resolvedUc =
                          authorId?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) }
                            ?: echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(playlist.id, showChannelLinksLive)
                        if (!resolvedUc.isNullOrBlank()) {
                          echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
                            navController = navController,
                            rawId = resolvedUc,
                          )
                        } else {
                          val firstEpId = songs.firstOrNull()?.id
                          echo.music.iad1tya.podcast.PodcastNavigation.openVerifiedCreatorForEpisode(
                            navController = navController,
                            scope = hostScope,
                            videoId = firstEpId,
                            fallbackShowId = null,
                            onResolved = { resolved ->
                              echo.music.iad1tya.podcast.ShowChannelLinkStore.link(
                                playlist.id,
                                resolved.channelId,
                                context,
                              )
                            },
                          )
                        }
                      }
                      .padding(vertical = 2.dp),
                )
              }
              if (showMetaLine.isNotBlank()) {
                Text(
                  text = showMetaLine,
                  fontSize = 12.sp,
                  color = Color.White.copy(alpha = 0.65f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          Spacer(Modifier.height(16.dp))

          // Clean action row: Follow + Bell (when following) + Share | Download + Play/Resume
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FollowToggleButton(
                targetId = playlist?.id,
                linkedChannelId = playlist?.author?.id,
                onToggle = { viewModel.toggleFollowShow() },
              )

              if (isFollowed) {
                IconButton(
                  onClick = {
                    val next = !isNotifyEnabled
                    viewModel.setNotifyEnabled(next)
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message = if (next) "Notifications on for new episodes" else "Notifications muted",
                      context = context,
                    )
                  },
                  modifier =
                    Modifier.size(36.dp)
                      .clip(CircleShape)
                      .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                ) {
                  Icon(
                    imageVector =
                      if (isNotifyEnabled) Icons.Rounded.NotificationsActive
                      else Icons.Rounded.NotificationsOff,
                    contentDescription = "Notify on new episodes",
                    tint = if (isNotifyEnabled) CadenceTokens.positive else Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp),
                  )
                }
              }

              IconButton(
                onClick = {
                  val targetId = linkedChannelId ?: playlist.id
                  if (rootShareSheet != null) {
                    rootShareSheet(
                      echo.music.iad1tya.ui.component.CadenceShareTarget.PodcastShow(
                        id = targetId,
                        title = playlist.title,
                        subtitle = playlist.author?.name ?: "Podcast",
                        thumbnailUrl = playlist.thumbnail,
                      ),
                    )
                  } else {
                    val shareUrl =
                      if (echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(targetId)) {
                        "https://cadenceplay.vercel.app/s/ch/$targetId"
                      } else {
                        "https://music.youtube.com/playlist?list=${echo.music.iad1tya.podcast.PodcastIdNormalizer.stripPlaylistPrefix(targetId)}"
                      }
                    context.startActivity(
                      android.content.Intent.createChooser(
                        android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                          type = "text/plain"
                          putExtra(android.content.Intent.EXTRA_TEXT, "${playlist.title}\n$shareUrl")
                        },
                        "Share show",
                      ),
                    )
                  }
                },
                modifier = Modifier.size(36.dp).clip(CircleShape),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Share,
                  contentDescription = "Share show",
                  tint = Color.White.copy(alpha = 0.85f),
                  modifier = Modifier.size(18.dp),
                )
              }
            }

            val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
            val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
            val liveJobs by downloadCoordinator.jobs.collectAsStateWithLifecycle()
            val showCollectionId = playlist.id
            val showDownloadAggregate =
              remember(showCollectionId, songs, downloads, livePinnedIds, liveJobs) {
                downloadCoordinator.aggregateFor(
                  collectionId = showCollectionId,
                  songIds = songs.map { it.id },
                  downloads = downloads,
                  pinnedIds = livePinnedIds,
                )
              }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (songs.isNotEmpty()) {
                echo.music.iad1tya.ui.component.SmartDownloadButton(
                  title = playlist.title,
                  aggregate = showDownloadAggregate,
                  iconSize = 22.dp,
                  touchSize = 44.dp,
                  idleTint = Color.White.copy(alpha = 0.85f),
                  onStartDownload = {
                    downloadCoordinator.enqueueOnlinePlaylist(
                      playlistId = showCollectionId,
                      title = playlist.title,
                      thumbnailUrl = playlist.thumbnail,
                      initialSongs = songs,
                      isPodcast = true,
                    )
                  },
                  onPauseAll = { downloadCoordinator.pauseAll() },
                  onResumeAll = { downloadCoordinator.resumeAll() },
                  onCancelPending = {
                    downloadCoordinator.cancelPendingForCollection(
                      collectionId = showCollectionId,
                      songIds = liveJobs[showCollectionId]?.songIds ?: songs.map { it.id },
                    )
                  },
                  onRetryFailed = {
                    downloadCoordinator.enqueueOnlinePlaylist(
                      playlistId = showCollectionId,
                      title = playlist.title,
                      thumbnailUrl = playlist.thumbnail,
                      initialSongs = songs,
                      isPodcast = true,
                    )
                  },
                  onConfirmRemoveAll = {
                    downloadCoordinator.removeCollectionDownloads(
                      collectionId = showCollectionId,
                      songIds = liveJobs[showCollectionId]?.songIds ?: songs.map { it.id },
                    )
                  },
                )
              }

              // Primary white circular Play / Resume button
              val playInteraction = remember { MutableInteractionSource() }
              val hasCurrentShowPlaying =
                songs.any { it.id == currentMediaMetadata?.id } && isPlaying
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(46.dp)
                    .cadencePressScale(playInteraction, pressedScale = 0.9f)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(
                      interactionSource = playInteraction,
                      indication = null,
                    ) {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      playOrResumeShow()
                    },
              ) {
                Icon(
                  imageVector = if (hasCurrentShowPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (hasCurrentShowPlaying) "Pause" else "Play",
                  tint = Color.Black,
                  modifier = Modifier.size(26.dp),
                )
              }
            }
          }
        }
      }

      // Tabs row (Episodes / About / More like this)
      item(key = "show_tabs", contentType = "show_tabs") {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            tabs.forEach { tab ->
              val selected = selectedTab == tab
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                  Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                  ) {
                    selectedTab = tab
                  }
                    .padding(vertical = 8.dp),
              ) {
                Text(
                  text = tab.label,
                  fontSize = 14.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  color = if (selected) CadenceTokens.textPrimary else CadenceTokens.textSecondary,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                  modifier =
                    Modifier.width(if (selected) 36.dp else 0.dp)
                      .height(2.5.dp)
                      .clip(CircleShape)
                      .background(if (selected) CadenceTokens.positive else Color.Transparent),
                )
              }
            }
          }
          HorizontalDivider(
            thickness = 0.5.dp,
            color = Color.White.copy(alpha = 0.08f),
          )
        }
      }

      when (selectedTab) {
        ShowTab.EPISODES -> {
          // Sort & Filter chip row
          item(key = "episode_filters", contentType = "episode_filters") {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .horizontalScroll(rememberScrollState())
                  .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
              ShowFilterChip(
                label = if (oldestFirst) "Oldest" else "Newest",
                selected = false,
                leadingIcon = Icons.Rounded.SwapVert,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  oldestFirst = !oldestFirst
                },
              )
              ShowFilterChip(
                label = "Unplayed",
                selected = unplayedOnly,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  unplayedOnly = !unplayedOnly
                },
              )
              ShowFilterChip(
                label = "Downloaded",
                selected = downloadedOnly,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  downloadedOnly = !downloadedOnly
                },
              )
            }
          }

          if (visibleEpisodes.isEmpty()) {
            item(key = "episodes_empty", contentType = "empty_state") {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
              ) {
                Text(
                  text =
                    when {
                      searchQuery.isNotBlank() -> "No episodes match \"$searchQuery\""
                      downloadedOnly -> "No downloaded episodes yet"
                      unplayedOnly -> "You're all caught up on this show!"
                      else -> "No episodes available"
                    },
                  fontSize = 14.sp,
                  color = CadenceTokens.textSecondary,
                )
              }
            }
          } else {
            itemsIndexed(
              items = visibleEpisodes,
              key = { _, ep -> "ep_${ep.id}" },
              contentType = { _, _ -> "podcast_episode" },
            ) { index, ep ->
              val progress = episodeProgress[ep.id]
              val download = downloads[ep.id]
              val isCurrent = currentMediaMetadata?.id == ep.id
              PodcastEpisodeCard(
                episode = ep,
                progressFraction = progress?.fraction,
                remainingMs =
                  progress?.let {
                    if (!it.finished && it.durationMs > it.positionMs) {
                      it.durationMs - it.positionMs
                    } else null
                  },
                isFinished = progress?.finished == true,
                isSaved = ep.id in savedEpisodeIds,
                downloadState = download?.state,
                downloadPercent = download?.percentDownloaded,
                isCurrentPlaying = isCurrent && isPlaying,
                isCurrentActive = isCurrent,
                onCardClick = { detailsSheetEpisode = ep },
                onPlayClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  playOrResumeEpisode(ep, true)
                },
                onToggleSave = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  if (ep.id in savedEpisodeIds) {
                    savedInSheetEpisode = ep
                  } else {
                    viewModel.toggleSavedEpisode(
                      episodeId = ep.id,
                      title = ep.title,
                      showTitle = playlist.title,
                      showBrowseId = playlist.id,
                      thumbnailUrl = ep.thumbnail,
                      durationMs = (ep.duration ?: 0) * 1000L,
                    )
                  }
                },
                onToggleDownload = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  toggleDownloadEpisode(ep)
                },
                onMoreClick = { actionSheetEpisode = ep },
                showDivider = index < visibleEpisodes.lastIndex,
              )
            }
          }

          if (isLoadingMore) {
            item(key = "episodes_loading_more", contentType = "loading_more") {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth().padding(20.dp),
              ) {
                echo.music.iad1tya.ui.component.CadenceSoundwaveLoader(
                  barCount = 4,
                  maxBarHeight = 20.dp,
                )
              }
            }
          }
        }

        ShowTab.ABOUT -> {
          item(key = "show_about", contentType = "show_about") {
            Column(
              verticalArrangement = Arrangement.spacedBy(14.dp),
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
            ) {
              Text(
                text = "About this show",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = CadenceTokens.textPrimary,
              )
              playlist.author?.name?.takeIf { it.isNotBlank() }?.let { host ->
                Text(
                  text = "Hosted by $host",
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Medium,
                  color = CadenceTokens.textSecondary,
                )
              }
              if (showMetaLine.isNotBlank()) {
                Text(
                  text = showMetaLine,
                  fontSize = 13.sp,
                  color = CadenceTokens.textSecondary,
                )
              }
              val latestDesc = songs.firstOrNull { !it.description.isNullOrBlank() }?.description
              if (!latestDesc.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                  text = "Latest episode overview",
                  fontSize = 14.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = CadenceTokens.textPrimary,
                )
                Text(
                  text = latestDesc,
                  fontSize = 13.5.sp,
                  lineHeight = 20.sp,
                  color = CadenceTokens.textSecondary,
                )
              }
            }
          }
        }

        ShowTab.MORE -> {
          item(key = "show_more_grid", contentType = "show_more_grid") {
            Column(
              verticalArrangement = Arrangement.spacedBy(14.dp),
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
              relatedShows.chunked(moreCols).forEach { rowItems ->
                Row(
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  rowItems.forEach { rel ->
                    val interaction = remember(rel.id) { MutableInteractionSource() }
                    Column(
                      modifier =
                        Modifier.weight(1f)
                          .cadencePressScale(interaction, pressedScale = 0.96f)
                          .clickable(
                            interactionSource = interaction,
                            indication = null,
                          ) {
                            echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
                              navController = navController,
                              rawId = rel.id,
                              linkedChannelId = rel.author?.id,
                              seedShow = rel,
                            )
                          },
                    ) {
                      AsyncImage(
                        model = rel.thumbnail,
                        contentDescription = rel.title,
                        contentScale = ContentScale.Crop,
                        modifier =
                          Modifier.fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CadenceTokens.surfaceCard),
                      )
                      Spacer(Modifier.height(6.dp))
                      Text(
                        text = rel.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CadenceTokens.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                      rel.author?.name?.takeIf { it.isNotBlank() }?.let { author ->
                        Text(
                          text = author,
                          fontSize = 12.sp,
                          color = CadenceTokens.textSecondary,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                  if (rowItems.size < moreCols) {
                    repeat(moreCols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                  }
                }
              }
            }
          }
        }
      }
    }

    // Collapsing Sticky Top Bar (Back | Title when scrolled / Inline Search | Search icon) + Sticky Tabs
    val barBg by
      animateColorAsState(
        targetValue = if (isCollapsed || isSearching) animatedHeaderTint else Color.Transparent,
        animationSpec = tween(220),
        label = "stickyTopBarBg",
      )

    Column(
      modifier =
        Modifier.fillMaxWidth()
          .background(barBg)
          .statusBarsPadding(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 6.dp),
      ) {
        IconButton(
          onClick = {
            if (isSearching) {
              isSearching = false
              searchQuery = ""
            } else {
              navController.navigateUp()
            }
          },
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = Color.White,
          )
        }

        if (isSearching) {
          Box(
            contentAlignment = Alignment.CenterStart,
            modifier =
              Modifier.weight(1f)
                .height(36.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black.copy(alpha = 0.28f))
                .padding(horizontal = 14.dp),
          ) {
            if (searchQuery.isEmpty()) {
              Text(
                text = "Search episodes",
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.65f),
              )
            }
            BasicTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              singleLine = true,
              textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
              cursorBrush = SolidColor(Color.White),
              modifier = Modifier.fillMaxWidth(),
            )
          }
          IconButton(
            onClick = {
              if (searchQuery.isNotEmpty()) searchQuery = "" else isSearching = false
            },
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Clear",
              tint = Color.White,
            )
          }
        } else {
          AnimatedVisibility(
            visible = isCollapsed,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.weight(1f),
          ) {
            Text(
              text = playlist.title,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(end = 8.dp),
            )
          }
          if (!isCollapsed) Spacer(Modifier.weight(1f))
          IconButton(
            onClick = {
              selectedTab = ShowTab.EPISODES
              isSearching = true
            },
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = "Search episodes",
              tint = Color.White,
            )
          }
        }
      }

      // Sticky Spotify-style tabs bar under pinned title bar when scrolled (Episodes / More)
      AnimatedVisibility(
        visible = isCollapsed && !isSearching && tabs.size > 1,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(120)),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          ) {
            tabs.forEach { tab ->
              val selected = selectedTab == tab
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                  Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                  ) {
                    selectedTab = tab
                  }
                    .padding(top = 6.dp),
              ) {
                Text(
                  text = tab.label,
                  fontSize = 14.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  color = if (selected) Color.White else Color.White.copy(alpha = 0.68f),
                )
                Spacer(Modifier.height(6.dp))
                Box(
                  modifier =
                    Modifier.width(if (selected) 36.dp else 0.dp)
                      .height(2.5.dp)
                      .clip(CircleShape)
                      .background(if (selected) androidx.compose.material3.MaterialTheme.colorScheme.primary else Color.Transparent),
                )
              }
            }
          }
          HorizontalDivider(
            thickness = 0.5.dp,
            color = Color.White.copy(alpha = 0.10f),
          )
        }
      }
    }
  }

  // Spotify-style Episode 3-dots menu (two-stage #1A1A1A sheet)
  actionSheetEpisode?.let { ep ->
    val isSaved = ep.id in savedEpisodeIds
    val dlState = downloads[ep.id]?.state
    val isFinished = episodeProgress[ep.id]?.finished == true
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetSubtitle =
      listOfNotNull(
        playlist.title.takeIf { it.isNotBlank() },
        playlist.author?.name?.takeIf { it.isNotBlank() }?.let { "By $it" },
      ).joinToString(" • ")

    echo.music.iad1tya.ui.component.CadenceModalSheet(
      onDismissRequest = { actionSheetEpisode = null },
      sheetState = sheetState,
      containerColor = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet,
    ) {
      echo.music.iad1tya.ui.menu.SpotifyTwoStageSheet(
        artworkUrl = ep.thumbnail,
        title = ep.title,
        subtitle = sheetSubtitle,
      ) {
        // 1. Share
        item(key = "epm_share") {
          val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
          echo.music.iad1tya.ui.menu.SpotifySheetRow(
            iconRes = R.drawable.share,
            label = "Share",
            onClick = {
              actionSheetEpisode = null
              if (openShare != null) {
                openShare(
                  echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
                    id = ep.id,
                    title = ep.title,
                    subtitle = ep.artists.joinToString { it.name }.ifBlank { playlist.title },
                    thumbnailUrl = ep.thumbnail,
                    durationMs = (ep.duration ?: 0) * 1000L,
                  ),
                )
              } else {
                context.startActivity(
                  android.content.Intent.createChooser(
                    android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                      type = "text/plain"
                      putExtra(
                        android.content.Intent.EXTRA_TEXT,
                        "${ep.title}\nhttps://cadenceplay.vercel.app/e/v/${ep.id}",
                      )
                    },
                    "Share episode",
                  ),
                )
              }
            },
          )
        }
        // 2. Add to Your Episodes (green bookmark tile)
        item(key = "epm_your_episodes") {
          echo.music.iad1tya.ui.menu.SpotifySheetRowCustomIcon(
            label = if (isSaved) "Remove from Your Episodes" else "Add to Your Episodes",
            leading = { echo.music.iad1tya.ui.menu.YourEpisodesTile(sizeDp = 24) },
            onClick = {
              actionSheetEpisode = null
              viewModel.toggleSavedEpisode(
                episodeId = ep.id,
                title = ep.title,
                showTitle = playlist.title,
                showBrowseId = playlist.id,
                thumbnailUrl = ep.thumbnail,
                durationMs = (ep.duration ?: 0) * 1000L,
              )
            },
          )
        }
        // 3. Add to playlist (opens "Saved in" sheet)
        item(key = "epm_add_playlist") {
          echo.music.iad1tya.ui.menu.SpotifySheetRow(
            iconRes = R.drawable.playlist_add,
            label = "Add to playlist",
            onClick = {
              actionSheetEpisode = null
              savedInSheetEpisode = ep
            },
          )
        }
        // 4. Download
        item(key = "epm_download") {
          echo.music.iad1tya.ui.menu.SpotifySheetRow(
            iconRes = if (dlState == Download.STATE_COMPLETED) R.drawable.offline else R.drawable.download,
            label =
              when (dlState) {
                Download.STATE_COMPLETED -> "Remove download"
                Download.STATE_DOWNLOADING, Download.STATE_QUEUED -> "Cancel download"
                else -> "Download"
              },
            iconTint =
              if (dlState == Download.STATE_COMPLETED) echo.music.iad1tya.ui.menu.SpotifyGreenAccent
              else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = {
              actionSheetEpisode = null
              toggleDownloadEpisode(ep)
            },
          )
        }
        // 5. Mark as finished
        item(key = "epm_finished") {
          echo.music.iad1tya.ui.menu.SpotifySheetRow(
            iconRes = R.drawable.check,
            label = if (isFinished) "Mark as unfinished" else "Mark as finished",
            onClick = {
              actionSheetEpisode = null
              if (isFinished) PodcastProgress.dismiss(ep.id)
              else PodcastProgress.markFinished(ep.toMediaMetadata(), (ep.duration ?: 0) * 1000L)
            },
          )
        }
        // 6. Mark as not started
        item(key = "epm_not_started") {
          echo.music.iad1tya.ui.menu.SpotifySheetRow(
            iconRes = R.drawable.close,
            label = "Mark as not started",
            onClick = {
              actionSheetEpisode = null
              PodcastProgress.dismiss(ep.id)
            },
          )
        }
        // 7. Add to Queue
        item(key = "epm_add_queue") {
          echo.music.iad1tya.ui.menu.SpotifySheetRow(
            iconRes = R.drawable.queue_music,
            label = "Add to Queue",
            onClick = {
              actionSheetEpisode = null
              playerConnection.addToQueue(listOf(ep.toMediaMetadata().toMediaItem()))
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = context.getString(R.string.add_to_queue),
                context = context,
              )
            },
          )
        }
        // 8. Go to Queue
        item(key = "epm_go_queue") {
          val openQueue = echo.music.iad1tya.ui.component.LocalOpenQueue.current
          echo.music.iad1tya.ui.menu.SpotifySheetRow(
            iconRes = R.drawable.queue_music,
            label = "Go to Queue",
            onClick = {
              actionSheetEpisode = null
              openQueue?.invoke()
            },
          )
        }
        // 9. Go to episode
        item(key = "epm_details") {
          echo.music.iad1tya.ui.menu.SpotifySheetRow(
            iconRes = R.drawable.info,
            label = "Go to episode",
            onClick = {
              actionSheetEpisode = null
              detailsSheetEpisode = ep
            },
          )
        }
        // Extras
        item(key = "epm_divider") { echo.music.iad1tya.ui.menu.SpotifySheetDivider() }
        item(key = "epm_watch") {
          echo.music.iad1tya.ui.menu.SpotifySheetRow(
            iconRes = R.drawable.play,
            label = "Watch video",
            onClick = {
              actionSheetEpisode = null
              playOrResumeEpisode(ep, true)
            },
          )
        }
        item(key = "epm_play_next") {
          echo.music.iad1tya.ui.menu.SpotifySheetRow(
            iconRes = R.drawable.playlist_play,
            label = "Play next",
            onClick = {
              actionSheetEpisode = null
              playerConnection.playNext(listOf(ep.toMediaMetadata().toMediaItem()))
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = context.getString(R.string.play_next),
                context = context,
              )
            },
          )
        }
      }
    }
  }

  savedInSheetEpisode?.let { ep ->
    echo.music.iad1tya.ui.menu.SavedInEpisodeSheet(
      episode = ep,
      isSavedInYourEpisodes = ep.id in savedEpisodeIds,
      savedEpisodesCount = savedEpisodeIds.size,
      onToggleYourEpisodes = {
        viewModel.toggleSavedEpisode(
          episodeId = ep.id,
          title = ep.title,
          showTitle = playlist.title,
          showBrowseId = playlist.id,
          thumbnailUrl = ep.thumbnail,
          durationMs = (ep.duration ?: 0) * 1000L,
        )
      },
      onDismiss = { savedInSheetEpisode = null },
    )
  }

  // Episode Details Bottom Sheet (NO Share button)
  detailsSheetEpisode?.let { ep ->
    PodcastEpisodeDetailsSheet(
      episode = ep,
      navController = navController,
      showTitle = playlist.title,
      showBrowseId = playlist.id,
      isSavedOverride = ep.id in savedEpisodeIds,
      onToggleSave = { target ->
        viewModel.toggleSavedEpisode(
          episodeId = target.id,
          title = target.title,
          showTitle = playlist.title,
          showBrowseId = playlist.id,
          thumbnailUrl = target.thumbnail,
          durationMs = (target.duration ?: 0) * 1000L,
        )
      },
      onPlayOrResume = playOrResumeEpisode,
      onToggleDownload = toggleDownloadEpisode,
      onDismiss = { detailsSheetEpisode = null },
    )
  }
}

@Composable
internal fun PodcastEpisodeCard(
  episode: SongItem,
  progressFraction: Float?,
  remainingMs: Long?,
  isFinished: Boolean,
  isSaved: Boolean,
  downloadState: Int?,
  downloadPercent: Float?,
  isCurrentPlaying: Boolean,
  isCurrentActive: Boolean,
  onCardClick: () -> Unit,
  onPlayClick: () -> Unit,
  onToggleSave: () -> Unit,
  onToggleDownload: () -> Unit,
  onMoreClick: () -> Unit,
  showDivider: Boolean,
) {
  val dateAndDuration =
    remember(episode.publishedText, episode.duration, remainingMs, isFinished) {
      val durPart =
        when {
          isFinished -> "Played"
          remainingMs != null && remainingMs > 0L -> "${makeTimeString(remainingMs)} left"
          (episode.duration ?: 0) > 0 -> makeTimeString((episode.duration ?: 0) * 1000L)
          else -> null
        }
      joinByBullet(episode.publishedText, durPart)
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onCardClick)
        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = if (showDivider) 10.dp else 14.dp),
  ) {
    // Top row: 16:9 thumbnail + 2-line bold title
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.width(92.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(CadenceTokens.surfaceCard),
      ) {
        AsyncImage(
          model = episode.thumbnail,
          contentDescription = episode.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        if (isCurrentActive) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
          ) {
            if (isCurrentPlaying) {
              echo.music.iad1tya.ui.component.PlayingIndicator(
                color = Color.White,
                isPlaying = true,
                bars = 3,
                barWidth = 3.dp,
                barSpacing = 2.dp,
                modifier = Modifier.height(16.dp),
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }
      }
      Spacer(Modifier.width(12.dp))
      Text(
        text = episode.title,
        fontSize = 14.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Bold,
        color = if (isCurrentActive) CadenceTokens.positive else CadenceTokens.textPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
    }

    // 2-line description preview
    episode.description?.takeIf { it.isNotBlank() }?.let { desc ->
      Spacer(Modifier.height(8.dp))
      Text(
        text = desc,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        color = CadenceTokens.textSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }

    // Date • Duration / time left + thin green progress bar
    if (dateAndDuration.isNotBlank() || (progressFraction != null && progressFraction > 0f) || isFinished) {
      Spacer(Modifier.height(8.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (isFinished) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = CadenceTokens.positive,
            modifier = Modifier.size(14.dp),
          )
        }
        if (dateAndDuration.isNotBlank()) {
          Text(
            text = dateAndDuration,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (isFinished) CadenceTokens.positive else CadenceTokens.textSecondary,
            maxLines = 1,
          )
        }
        if (isFinished || (progressFraction != null && progressFraction > 0f)) {
          val fraction = if (isFinished) 1f else (progressFraction ?: 0f).coerceIn(0.05f, 1f)
          Box(
            modifier =
              Modifier.width(78.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f)),
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth(fraction)
                  .fillMaxHeight()
                  .background(CadenceTokens.positive),
            )
          }
        }
      }
    }

    Spacer(Modifier.height(6.dp))

    // Unified bottom action bar: ⋮  |  ↓  |  + / ✓  ────────▶  ( ▶ / ⏸ )  [NO Share]
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        IconButton(onClick = onMoreClick, modifier = Modifier.size(38.dp)) {
          Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = "More options",
            tint = CadenceTokens.textSecondary,
            modifier = Modifier.size(20.dp),
          )
        }

        IconButton(onClick = onToggleDownload, modifier = Modifier.size(38.dp)) {
          when (downloadState) {
            Download.STATE_COMPLETED -> {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(20.dp).clip(CircleShape).background(CadenceTokens.positive),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ArrowDownward,
                  contentDescription = "Downloaded",
                  tint = Color.Black,
                  modifier = Modifier.size(13.dp),
                )
              }
            }
            Download.STATE_DOWNLOADING, Download.STATE_QUEUED -> {
              CircularProgressIndicator(
                progress = { ((downloadPercent ?: 0f) / 100f).coerceIn(0.08f, 1f) },
                strokeWidth = 2.dp,
                color = CadenceTokens.positive,
                modifier = Modifier.size(19.dp),
              )
            }
            else -> {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(20.dp)
                    .border(1.4.dp, CadenceTokens.textSecondary, CircleShape),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ArrowDownward,
                  contentDescription = "Download",
                  tint = CadenceTokens.textSecondary,
                  modifier = Modifier.size(12.dp),
                )
              }
            }
          }
        }

        IconButton(onClick = onToggleSave, modifier = Modifier.size(38.dp)) {
          Icon(
            imageVector = if (isSaved) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
            contentDescription = if (isSaved) "Saved" else "Save episode",
            tint = if (isSaved) Color.White else CadenceTokens.textSecondary,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      Spacer(Modifier.weight(1f))

      // Flush-right white circular Play / Pause button
      val playInteraction = remember { MutableInteractionSource() }
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(36.dp)
            .cadencePressScale(playInteraction, pressedScale = 0.88f)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(
              interactionSource = playInteraction,
              indication = null,
              onClick = onPlayClick,
            ),
      ) {
        Icon(
          imageVector = if (isCurrentPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (isCurrentPlaying) "Pause" else "Play",
          tint = Color.Black,
          modifier = Modifier.size(22.dp),
        )
      }
    }
  }

  if (showDivider) {
    HorizontalDivider(
      thickness = 0.5.dp,
      color = Color.White.copy(alpha = 0.08f),
      modifier = Modifier.padding(horizontal = 16.dp),
    )
  }
}

@Composable
internal fun ShowFilterChip(
  label: String,
  selected: Boolean,
  leadingIcon: ImageVector? = null,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = if (selected) CadenceTokens.positive else CadenceTokens.surfaceSheet,
    modifier =
      Modifier.height(32.dp)
        .clip(RoundedCornerShape(999.dp))
        .clickable(onClick = onClick),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier = Modifier.padding(horizontal = 13.dp),
    ) {
      if (leadingIcon != null) {
        Icon(
          imageVector = leadingIcon,
          contentDescription = null,
          tint = if (selected) Color.Black else CadenceTokens.textPrimary,
          modifier = Modifier.size(15.dp),
        )
      }
      Text(
        text = label,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (selected) Color.Black else CadenceTokens.textPrimary,
      )
    }
  }
}

@Composable
private fun SheetActionRow(
  icon: ImageVector,
  label: String,
  tint: Color = CadenceTokens.textPrimary,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .height(50.dp)
        .clickable(onClick = onClick)
        .padding(horizontal = 20.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(22.dp),
    )
    Spacer(Modifier.width(16.dp))
    Text(
      text = label,
      fontSize = 15.sp,
      fontWeight = FontWeight.Medium,
      color = tint,
    )
  }
}

private fun formatTotalDuration(durationMs: Long): String {
  val totalMinutes = (durationMs / 60_000L).coerceAtLeast(1L)
  val hours = totalMinutes / 60L
  val minutes = totalMinutes % 60L
  return when {
    hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
    hours > 0 -> "${hours}h"
    else -> "${minutes}m"
  }
}
