package echo.music.iad1tya.ui.screens.musicflow

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import echo.music.iad1tya.ui.utils.resize
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalExpandPlayer
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.LocalSyncUtils
import echo.music.iad1tya.R
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.LyricsEntity
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.db.entities.SongEntity
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.models.toSongEntity
import echo.music.iad1tya.musicflow.MusicFlowFeedError
import echo.music.iad1tya.musicflow.BestPartResolver
import echo.music.iad1tya.musicflow.MusicFlowItem
import echo.music.iad1tya.musicflow.MusicFlowPlaybackStatus
import echo.music.iad1tya.musicflow.MusicFlowUiState
import echo.music.iad1tya.musicflow.TakeoverBlock
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.musicflow.MusicFlowArtistsSheet
import echo.music.iad1tya.ui.component.musicflow.MusicFlowPage
import echo.music.iad1tya.ui.component.musicflow.MusicFlowPageActions
import echo.music.iad1tya.ui.component.musicflow.MusicFlowPagePlaceholder
import echo.music.iad1tya.ui.component.musicflow.MusicFlowTopMenu
import echo.music.iad1tya.ui.menu.AddToPlaylistDialog
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.player.CanvasPreloader
import echo.music.iad1tya.ui.player.CanvasTrackRef
import echo.music.iad1tya.ui.player.InlineLyricsView
import echo.music.iad1tya.utils.SyncUtils
import echo.music.iad1tya.viewmodels.MusicFlowViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun MusicFlowScreen(
  navController: NavController,
  viewModel: MusicFlowViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val openShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  val feedbackSnackbar = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val feedbackScope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current ?: return
  val database = LocalDatabase.current
  val syncUtils = LocalSyncUtils.current
  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val menuState = LocalMenuState.current
  val expandPlayer = LocalExpandPlayer.current
  val scope = rememberCoroutineScope()

  val appContext = context.applicationContext
  val canvasPreloader = remember { CanvasPreloader() }
  val canvasPool =
    remember(appContext) {
      echo.music.iad1tya.ui.player.CanvasPlayerPool(
        context = appContext,
        downloadCache = echo.music.iad1tya.playback.OfflineCanvasCache.peek(),
        maxPlayers = 1,
      )
    }
  val poolStateVersion by canvasPool.stateVersion.collectAsStateWithLifecycle()
  LaunchedEffect(appContext, downloadUtil) {
    val cache =
      echo.music.iad1tya.playback.OfflineCanvasCache.getAsync(
        appContext,
        downloadUtil.databaseProvider,
      )
    canvasPool.attachCache(cache)
  }
  DisposableEffect(playerConnection) {
    viewModel.attach(playerConnection)
    onDispose {
      canvasPreloader.dispose()
      canvasPool.dispose()
      viewModel.detach()
    }
  }
  KeepLightSystemBarIcons()

  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val preferences by viewModel.preferences.collectAsStateWithLifecycle()
  val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
  val artistMetaMap by viewModel.artistMetaMap.collectAsStateWithLifecycle()
  val seededCanvasMap by viewModel.seededCanvasBySongId.collectAsStateWithLifecycle()
  val canvasMap by canvasPreloader.canvasMap.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
  val currentMediaId = mediaMetadata?.id

  var isAppResumed by remember { mutableStateOf(true) }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          isAppResumed = true
          viewModel.onScreenResumed()
        }
        Lifecycle.Event.ON_PAUSE -> {
          isAppResumed = false
          canvasPool.pauseAll()
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val perfState by echo.music.iad1tya.utils.DevicePerformanceGovernor.state.collectAsStateWithLifecycle()
  val reduceMotion = remember { context.isReducedMotion() }
  // Auto-enable Canvas in For You whenever Data Saver, Reduce Motion & Performance allow.
  val showCanvas = !preferences.dataSaver && !reduceMotion && perfState.allowCanvas
  val allowArtPrefetch =
    remember(preferences) {
      !preferences.dataSaver && (preferences.cellularPrefetch || !context.isActiveNetworkMetered())
    }

  var progress by remember(currentMediaId) { mutableFloatStateOf(0f) }
  var positionMs by remember(currentMediaId) { mutableLongStateOf(0L) }
  var durationMs by remember(currentMediaId) { mutableLongStateOf(0L) }

  var lastBestPartSeekId by remember { mutableStateOf<String?>(null) }
  var lastLoopTriggerMs by remember { mutableLongStateOf(0L) }
  val activeLyricsForWindow = if (currentLyrics.isUsableFor(currentMediaId)) currentLyrics?.lyrics else null
  val activeBestPartWindow =
    remember(currentMediaId, durationMs, activeLyricsForWindow, state.bestPartEnabled) {
      if (!state.bestPartEnabled || currentMediaId == null || durationMs <= 25_000L) null
      else BestPartResolver.resolveBestPart(durationMs = durationMs, lyricsText = activeLyricsForWindow)
    }

  LaunchedEffect(state.selectedIndex, activeLyricsForWindow) {
    viewModel.prefetchBestPartAround(state.selectedIndex, activeLyricsForWindow)
  }

  LaunchedEffect(playerConnection, currentMediaId, state.bestPartEnabled, isPlaying, isAppResumed, activeBestPartWindow) {
    if (!isAppResumed) return@LaunchedEffect
    val (initialPos, initialDur) = playerConnection.positionAndDuration()
    positionMs = initialPos
    durationMs = initialDur
    progress =
      if (state.bestPartEnabled && activeBestPartWindow != null) {
        val span = (activeBestPartWindow.endMs - activeBestPartWindow.startMs).coerceAtLeast(1L)
        ((initialPos - activeBestPartWindow.startMs).toFloat() / span).coerceIn(0f, 1f)
      } else {
        if (initialDur > 0) initialPos.toFloat() / initialDur else 0f
      }
    if (!isPlaying) return@LaunchedEffect

    while (isActive) {
      val (position, duration) = playerConnection.positionAndDuration()
      positionMs = position
      durationMs = duration

      var nextDelayMs = ACTIVE_POSITION_POLL_MS
      val window = if (state.bestPartEnabled && currentMediaId != null) activeBestPartWindow else null
      if (window != null) {
        val nowMs = System.currentTimeMillis()
        if (lastBestPartSeekId != currentMediaId) {
          lastBestPartSeekId = currentMediaId
          lastLoopTriggerMs = nowMs
          viewModel.loopToBestPart(window.startMs)
          positionMs = window.startMs
          progress = 0f
        } else if (position >= window.endMs && (nowMs - lastLoopTriggerMs) > 1_200L) {
          lastLoopTriggerMs = nowMs
          viewModel.loopToBestPart(window.startMs)
          positionMs = window.startMs
          progress = 0f
        } else {
          val span = (window.endMs - window.startMs).coerceAtLeast(1L)
          progress = ((position - window.startMs).toFloat() / span).coerceIn(0f, 1f)
          if (position in (window.endMs - 1_500L)..window.endMs) {
            nextDelayMs = BOUNDARY_POSITION_POLL_MS
          }
        }
      } else {
        progress = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
      }
      delay(nextDelayMs)
    }
  }

  val lyricsReady = currentLyrics.isUsableFor(currentMediaId)

  var lyricsExpanded by rememberSaveable { mutableStateOf(false) }
  var playlistTarget by remember { mutableStateOf<SongItem?>(null) }
  var artistsSheetTarget by remember { mutableStateOf<List<com.music.innertube.models.Artist>?>(null) }
  // Strict Back priority: Artists Sheet -> Lyrics -> Close For You
  BackHandler(enabled = artistsSheetTarget != null) {
    artistsSheetTarget = null
  }
  PredictiveBackHandler(enabled = lyricsExpanded && artistsSheetTarget == null) { progressFlow ->
    try {
      progressFlow.collect { /* track system gesture smoothly */ }
      lyricsExpanded = false
    } catch (_: CancellationException) {
      // User cancelled back gesture; keep lyrics expanded.
    }
  }

  val items = state.items
  // Pre-warm high-res album art for the next 2 cards so swiping never flashes blank artwork.
  LaunchedEffect(state.selectedIndex, items.size, allowArtPrefetch) {
    if (!allowArtPrefetch || items.isEmpty()) return@LaunchedEffect
    val loader = SingletonImageLoader.get(context)
    listOf(state.selectedIndex + 1, state.selectedIndex + 2)
      .filter { it in items.indices }
      .forEach { idx ->
        val thumb = items[idx].song.thumbnail.resize(720, 720)
        if (thumb.isNotBlank()) {
          echo.music.iad1tya.utils.ArtworkCacheKey.request(
            context = context,
            rawUrl = thumb,
            sizePx = 720,
            tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.HERO,
          )?.let { loader.enqueue(it) }
        }
      }
  }
  // Preload Canvas artwork for previous 1 + current + next 2 cards in parallel using existing CanvasPreloader.
  LaunchedEffect(state.selectedIndex, items.size, showCanvas) {
    if (!showCanvas || items.isEmpty()) return@LaunchedEffect
    val window =
      ((state.selectedIndex - 1)..(state.selectedIndex + 2))
        .filter { it in items.indices }
        .map { idx ->
          val s = items[idx].song
          CanvasTrackRef(
            mediaId = s.id,
            title = s.title,
            artist = s.artists.joinToString(", ") { it.name },
            album = s.album?.name.orEmpty(),
          )
        }
    canvasPreloader.prefetch(context, window)
  }
  val hasTrailingPage =
    items.isNotEmpty() && (state.isLoadingMore || !state.hasMore || state.error != null)
  val pageCount = items.size + if (hasTrailingPage) 1 else 0
  val pagerState = rememberPagerState(initialPage = state.selectedIndex) { pageCount }

  val activeSettledItem = items.getOrNull(pagerState.settledPage)
  val activeCanvasArtwork =
    activeSettledItem?.songId?.let { seededCanvasMap[it] ?: canvasMap[it] }
  val canPlayActiveCanvas =
    showCanvas &&
      isAppResumed &&
      !lyricsExpanded &&
      artistsSheetTarget == null &&
      isPlaying &&
      activeSettledItem != null
  LaunchedEffect(activeSettledItem?.songId, activeCanvasArtwork?.preferredAnimationUrl, canPlayActiveCanvas) {
    val songId = activeSettledItem?.songId
    val primary = activeCanvasArtwork?.animated ?: activeCanvasArtwork?.preferredAnimationUrl
    val fallback = activeCanvasArtwork?.videoUrl
    if (!canPlayActiveCanvas || songId == null || (primary.isNullOrBlank() && fallback.isNullOrBlank())) {
      canvasPool.pauseAll()
      return@LaunchedEffect
    }
    canvasPool.prepare(
      mediaId = songId,
      primaryUrl = primary,
      fallbackUrl = fallback,
      playWhenReady = true,
    )
  }

  LaunchedEffect(pagerState) {
    snapshotFlow { pagerState.settledPage }.distinctUntilChanged().collect { settled ->
      if (settled != state.selectedIndex) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      }
      viewModel.onPageSettled(settled)
    }
  }
  var shownItemCount by remember { mutableIntStateOf(items.size) }
  LaunchedEffect(state.selectedIndex, items.size) {
    val settled = pagerState.settledPage
    val wasOnTrailingPage = shownItemCount > 0 && settled >= shownItemCount
    shownItemCount = items.size
    if (pagerState.isScrollInProgress || items.isEmpty()) return@LaunchedEffect
    if (wasOnTrailingPage && settled in items.indices) {
      viewModel.onPageSettled(settled)
      return@LaunchedEffect
    }
    val target = state.selectedIndex
    if (target < pageCount && settled != target) {
      if (reduceMotion) pagerState.scrollToPage(target) else pagerState.animateScrollToPage(target)
    }
  }

  val selectedItem = items.getOrNull(state.selectedIndex)
  val previousLabel = stringResource(R.string.music_flow_previous)
  val nextLabel = stringResource(R.string.music_flow_next)

  // Lift & batch DB/download collectors above VerticalPager instead of spawning 3 flows per page.
  val downloadsMap by downloadUtil.downloads.collectAsStateWithLifecycle()
  val followedArtistIds by
    remember(database) {
        database.artistsBookmarkedByCreateDateAsc().map { list -> list.mapTo(HashSet()) { it.id } }
      }
      .collectAsStateWithLifecycle(initialValue = emptySet())
  val windowSongIds by
    remember(items, state.selectedIndex) {
      derivedStateOf {
        if (items.isEmpty()) emptyList()
        else {
          val lo = (pagerState.currentPage - 1).coerceAtLeast(0)
          val hi = (pagerState.currentPage + 2).coerceAtMost(items.lastIndex)
          buildList {
            for (i in lo..hi) add(items[i].songId)
            items.getOrNull(state.selectedIndex)?.songId?.let { id ->
              if (id !in this) add(id)
            }
          }
        }
      }
    }
  val windowSongsById by
    remember(database, windowSongIds) {
        if (windowSongIds.isEmpty()) flowOf(emptyMap())
        else database.getSongsByIdsFlow(windowSongIds).map { list -> list.associateBy { it.id } }
      }
      .collectAsStateWithLifecycle(initialValue = emptyMap())

  Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
    when {
      items.isEmpty() && state.error != null && !state.isInitialLoading ->
        FeedMessage(
          message = stringResource(state.error!!.messageRes()),
          action = stringResource(R.string.retry),
          onAction = viewModel::retryFeed,
        )
      items.isEmpty() -> MusicFlowPagePlaceholder()
      else ->
        VerticalPager(
          state = pagerState,
          contentPadding = PaddingValues(bottom = if (lyricsExpanded) 0.dp else 28.dp),
          pageSpacing = 10.dp,
          beyondViewportPageCount = 1,
          userScrollEnabled = !lyricsExpanded,
          key = { page -> items.getOrNull(page)?.songId ?: "music_flow_trailing_$page" },
          modifier =
            Modifier.fillMaxSize().navigationBarsPadding().semantics {
              customActions =
                listOf(
                  CustomAccessibilityAction(previousLabel) {
                    viewModel.previous()
                    true
                  },
                  CustomAccessibilityAction(nextLabel) {
                    viewModel.next()
                    true
                  },
                )
            },
        ) { page ->
          val item = items.getOrNull(page)
          when {
            item != null -> {
              val librarySong = windowSongsById[item.songId]
              val download = downloadsMap[item.songId]
              val primaryArtistId = item.song.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() }
              val isPrimaryArtistFollowed = primaryArtistId != null && primaryArtistId in followedArtistIds
              val isCurrent = item.songId == currentMediaId
              val currentLyricsText = if (isCurrent) currentLyrics?.lyrics else null
              val songDuration = remember(item.song.duration) { (item.song.duration ?: 0) * 1000L }

              val isActiveCanvasPage = page == pagerState.settledPage && showCanvas
              val pooledPlayer =
                remember(poolStateVersion, item.songId, isActiveCanvasPage) {
                  if (isActiveCanvasPage) canvasPool.getPlayer(item.songId) else null
                }
              val isPooledReady =
                remember(poolStateVersion, item.songId, isActiveCanvasPage) {
                  isActiveCanvasPage && canvasPool.isReady(item.songId) && !canvasPool.hasFailed(item.songId)
                }

              MusicFlowPage(
                item = item,
                isCurrentPlayback = isCurrent,
                isActivePage = page == state.selectedIndex,
                isCanvasPlaying =
                  isAppResumed &&
                    !lyricsExpanded &&
                    artistsSheetTarget == null &&
                    page == pagerState.settledPage,
                isPlaying = isPlaying,
                isLiked = librarySong?.song?.liked == true,
                downloadState = download?.state,
                showCanvas = isActiveCanvasPage,
                canvasArtwork = seededCanvasMap[item.songId] ?: canvasMap[item.songId],
                pooledCanvasPlayer = pooledPlayer,
                isPooledCanvasReady = isPooledReady,
                topCornerRadiusDp = if (page > 0) 20f else 0f,
                artistMetaMap = artistMetaMap,
                isPrimaryArtistFollowed = isPrimaryArtistFollowed,
                lyricsAvailable = isCurrent && lyricsReady,
                showLyrics = isCurrent && preferences.lyrics,
                lyricsText = currentLyricsText,
                progress = { progress },
                position = { if (isCurrent) positionMs else 0L },
                duration = { if (isCurrent && durationMs > 0) durationMs else songDuration },
                actions =
                  MusicFlowPageActions(
                    onTogglePlay = viewModel::togglePlayPause,
                    onPlayFullSong = {
                      viewModel.playFullSongFromStart()
                      navController.navigateUp()
                      expandPlayer()
                    },
                    onLike = {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      toggleLike(database, syncUtils, item.song, librarySong)
                    },
                    onAddToPlaylist = { playlistTarget = item.song },
                    onLyrics = { lyricsExpanded = true },
                    onShare = {
                      if (openShareSheet != null) {
                        openShareSheet(
                          echo.music.iad1tya.ui.component.CadenceShareTarget.Song(
                            id = item.song.id,
                            title = item.song.title,
                            subtitle = item.song.artists.joinToString { it.name },
                            thumbnailUrl = item.song.thumbnail,
                            durationMs = (item.song.duration ?: 0) * 1000L,
                          ),
                        )
                      } else {
                        context.shareSong(item.song)
                      }
                    },
                    onDownload = { toggleDownload(downloadCoordinator, item.song, download?.state) },
                    onMore = {
                      menuState.show {
                        Column(modifier = Modifier.fillMaxWidth()) {
                          YouTubeSongMenu(
                            song = item.song,
                            navController = navController,
                            onDismiss = menuState::dismiss,
                            showSongHeader = true,
                          )
                          androidx.compose.material3.HorizontalDivider(
                            modifier = Modifier.fillMaxWidth(),
                            thickness = 0.5.dp,
                            color = echo.music.iad1tya.ui.theme.CadenceTokens.borderSubtle,
                          )
                          if (isCurrent && lyricsReady) {
                            UnifiedMenuRow(
                              icon = R.drawable.lyrics,
                              label = stringResource(R.string.lyrics),
                              onClick = {
                                menuState.dismiss()
                                lyricsExpanded = true
                              },
                            )
                          }
                          UnifiedMenuRow(
                            icon = R.drawable.expand_less,
                            label = stringResource(R.string.music_flow_open_player),
                            onClick = {
                              menuState.dismiss()
                              viewModel.playFullSongFromStart()
                              navController.navigateUp()
                              expandPlayer()
                            },
                          )
                          if (state.canRestorePreviousQueue) {
                            UnifiedMenuRow(
                              icon = R.drawable.history,
                              label = stringResource(R.string.music_flow_restore_queue),
                              onClick = {
                                menuState.dismiss()
                                val restored = viewModel.restorePreviousQueue()
                                echo.music.iad1tya.ui.component.showCadenceFeedback(
                                  message =
                                    context.getString(
                                      if (restored) R.string.music_flow_queue_restored
                                      else R.string.music_flow_queue_restore_unavailable,
                                    ),
                                  snackbarHostState = feedbackSnackbar,
                                  scope = feedbackScope,
                                  context = context,
                                )
                              },
                            )
                          }
                          UnifiedMenuRow(
                            icon = R.drawable.close,
                            label = stringResource(R.string.music_flow_not_interested),
                            onClick = {
                              menuState.dismiss()
                              viewModel.notInterested(item, false)
                              echo.music.iad1tya.ui.component.showCadenceFeedback(
                                message = context.getString(R.string.music_flow_feedback_saved),
                                snackbarHostState = feedbackSnackbar,
                                scope = feedbackScope,
                                context = context,
                              )
                            },
                          )
                          UnifiedMenuRow(
                            icon = R.drawable.remove,
                            label = stringResource(R.string.music_flow_less_like_this),
                            onClick = {
                              menuState.dismiss()
                              viewModel.lessLikeThis(item)
                              echo.music.iad1tya.ui.component.showCadenceFeedback(
                                message = context.getString(R.string.music_flow_feedback_saved),
                                snackbarHostState = feedbackSnackbar,
                                scope = feedbackScope,
                                context = context,
                              )
                            },
                          )
                          UnifiedMenuRow(
                            icon = R.drawable.settings,
                            label = stringResource(R.string.settings),
                            onClick = {
                              menuState.dismiss()
                              viewModel.markNavigatingToChild()
                              navController.navigate("settings/music_flow")
                            },
                          )
                          Spacer(Modifier.height(12.dp))
                        }
                      }
                    },
                    onArtist = {
                      viewModel.markNavigatingToChild()
                      navController.navigate("artist/$it")
                    },
                    onOpenArtistsSheet = {
                      viewModel.prefetchArtistsForWindow(items, state.selectedIndex)
                      artistsSheetTarget = item.song.artists
                    },
                    onToggleFollowPrimary = { artistId, artistName ->
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      viewModel.toggleFollowArtist(artistId, artistName)
                    },
                    onSeek = { fraction ->
                      val (_, duration) = playerConnection.positionAndDuration()
                      if (duration > 0) {
                        progress = fraction
                        playerConnection.seekTo((duration * fraction).toLong())
                      }
                    },
                    onPrevious = viewModel::previous,
                    onNext = viewModel::next,
                  ),
              )
            }
            state.isLoadingMore -> MusicFlowPagePlaceholder()
            state.error != null ->
              FeedMessage(
                message = stringResource(state.error!!.messageRes()),
                action = stringResource(R.string.retry),
                onAction = viewModel::loadMoreIfNeeded,
              )
            else ->
              FeedMessage(
                message = stringResource(R.string.music_flow_end),
                action = stringResource(R.string.music_flow_start_over),
                onAction = viewModel::retryFeed,
              )
          }
        }
    }

    TopBar(
      state = state,
      selectedItem = selectedItem,
      isMuted = isMuted,
      reduceMotion = reduceMotion,
      onToggleMute = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.toggleMute()
      },
      onBack = navController::navigateUp,
      onStatusAction = viewModel::claimQueueNow,
      onRetryPlayback = viewModel::retryPlayback,
      onSkip = viewModel::next,
      hasPlaybackError =
        playerConnection.error.collectAsStateWithLifecycle().value != null &&
          selectedItem?.songId == currentMediaId,
    )

    AnimatedVisibility(visible = lyricsExpanded, enter = fadeIn(), exit = fadeOut()) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
      ) {
        InlineLyricsView(
          mediaMetadata = mediaMetadata,
          showLyrics = true,
          modifier =
            Modifier.fillMaxSize().padding(top = 64.dp, start = 16.dp, end = 16.dp, bottom = 24.dp),
          positionProvider = { playerConnection.player.currentPosition },
        )
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(16.dp)
              .size(40.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.12f))
              .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
              .clickable(role = Role.Button, onClickLabel = stringResource(R.string.close)) {
                lyricsExpanded = false
              },
        ) {
          Icon(
            painter = painterResource(R.drawable.close),
            contentDescription = stringResource(R.string.close),
            tint = Color.White,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }

  playlistTarget?.let { song ->
    AddToPlaylistDialog(
      isVisible = true,
      targetSongIds = listOf(song.id),
      targetMetadata = song.toMediaMetadata(),
      onGetSong = { playlist ->
        database.withTransaction { insert(song.toMediaMetadata()) }
        scope.launch(Dispatchers.IO) {
          playlist.playlist.browseId?.let { browseId -> YouTube.addToPlaylist(browseId, song.id) }
        }
        listOf(song.id)
      },
      onDismiss = { playlistTarget = null },
    )
  }

  artistsSheetTarget?.let { artists ->
    MusicFlowArtistsSheet(
      artists = artists,
      artistMetaMap = artistMetaMap,
      onArtistClick = { artistId ->
        viewModel.markNavigatingToChild()
        navController.navigate("artist/$artistId")
      },
      onToggleFollow = { artistId, artistName ->
        viewModel.toggleFollowArtist(artistId, artistName)
      },
      onDismiss = { artistsSheetTarget = null },
    )
  }
}

@Composable
private fun TopBar(
  state: MusicFlowUiState,
  selectedItem: MusicFlowItem?,
  isMuted: Boolean,
  reduceMotion: Boolean,
  onToggleMute: () -> Unit,
  onBack: () -> Unit,
  onStatusAction: () -> Unit,
  onRetryPlayback: () -> Unit,
  onSkip: () -> Unit,
  hasPlaybackError: Boolean,
) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .background(
          Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.55f),
            1f to Color.Transparent,
          ),
        )
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .clip(CircleShape)
              .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.back_button_desc),
                onClick = onBack,
              ),
        ) {
          Icon(
            painter = painterResource(R.drawable.arrow_back),
            contentDescription = stringResource(R.string.back_button_desc),
            tint = Color.White,
            modifier = Modifier.size(22.dp),
          )
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        ) {
          if (state.items.size > 1) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(bottom = 4.dp),
            ) {
              val activeDot = state.selectedIndex % 4
              repeat(4) { dotIdx ->
                val isSelected = dotIdx == activeDot
                val targetWidth = if (isSelected) 20.dp else 6.dp
                val targetColor = if (isSelected) Color.White else Color.White.copy(alpha = 0.38f)
                val dotWidth by
                  animateDpAsState(
                    targetValue = targetWidth,
                    animationSpec =
                      if (reduceMotion) snap() else spring(dampingRatio = 0.85f, stiffness = 420f),
                    label = "pager_dash_width_$dotIdx",
                  )
                val dotColor by
                  animateColorAsState(
                    targetValue = targetColor,
                    animationSpec = if (reduceMotion) snap() else spring(),
                    label = "pager_dash_color_$dotIdx",
                  )
                Box(
                  modifier =
                    Modifier.width(dotWidth)
                      .height(3.dp)
                      .clip(CircleShape)
                      .background(dotColor),
                )
              }
            }
          }
          Text(
            text = state.seedTitle ?: stringResource(R.string.music_flow),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
          )
          if (state.isOfflineFeed) {
            Text(
              text = stringResource(R.string.music_flow_offline_banner),
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.72f),
            )
          }
        }

        val muteLabel = stringResource(if (isMuted) R.string.music_flow_unmute else R.string.music_flow_mute)
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .clip(CircleShape)
              .clickable(
                role = Role.Button,
                onClickLabel = muteLabel,
                onClick = onToggleMute,
              ),
        ) {
          Icon(
            painter = painterResource(if (isMuted) R.drawable.volume_off else R.drawable.volume_up),
            contentDescription = muteLabel,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      val status = statusMessage(state, hasPlaybackError)
      AnimatedVisibility(
        visible = status != null,
        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier =
            Modifier.clip(RoundedCornerShape(24.dp))
              .background(Color.White.copy(alpha = 0.16f))
              .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
              .clickable(
                enabled =
                  state.playbackStatus == MusicFlowPlaybackStatus.ExternalOverride &&
                    !hasPlaybackError,
                onClick = onStatusAction,
              )
              .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
          Text(
            text = status.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
          )
          if (hasPlaybackError) {
            TextButton(onClick = onRetryPlayback) {
              Text(stringResource(R.string.retry), color = Color.White)
            }
            TextButton(onClick = onSkip) {
              Text(stringResource(R.string.music_flow_skip), color = Color.White)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun statusMessage(state: MusicFlowUiState, hasPlaybackError: Boolean): String? {
  if (state.items.isEmpty() || state.isInitialLoading) return null
  val status = state.playbackStatus
  return when {
    hasPlaybackError -> stringResource(R.string.music_flow_playback_error)
    status is MusicFlowPlaybackStatus.Blocked ->
      stringResource(
        when (status.reason) {
          TakeoverBlock.CASTING -> R.string.music_flow_blocked_casting
          TakeoverBlock.LISTEN_TOGETHER_GUEST -> R.string.music_flow_blocked_listen_together
        },
      )
    status == MusicFlowPlaybackStatus.ExternalOverride ->
      stringResource(R.string.music_flow_external)
    status == MusicFlowPlaybackStatus.Switching -> stringResource(R.string.music_flow_buffering)
    else -> null
  }
}

@Composable
private fun FeedMessage(message: String, action: String, onAction: () -> Unit) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = Modifier.fillMaxSize().padding(32.dp),
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.titleMedium,
      color = Color.White,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(20.dp))
    Button(
      onClick = onAction,
      shape = RoundedCornerShape(24.dp),
      colors =
        ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
      elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
    ) {
      Text(action)
    }
  }
}

@Composable
private fun KeepLightSystemBarIcons() {
  val view = LocalView.current
  DisposableEffect(view) {
    val window = (view.context as? Activity)?.window
    val controller = window?.let { WindowCompat.getInsetsController(it, view) }
    val previousStatus = controller?.isAppearanceLightStatusBars
    val previousNavigation = controller?.isAppearanceLightNavigationBars
    controller?.isAppearanceLightStatusBars = false
    controller?.isAppearanceLightNavigationBars = false
    onDispose {
      previousStatus?.let { controller.isAppearanceLightStatusBars = it }
      previousNavigation?.let { controller.isAppearanceLightNavigationBars = it }
    }
  }
}

private fun MusicFlowFeedError.messageRes() =
  when (this) {
    MusicFlowFeedError.OFFLINE -> R.string.music_flow_offline
    MusicFlowFeedError.EMPTY -> R.string.music_flow_empty
    MusicFlowFeedError.FAILED -> R.string.music_flow_failed
  }

private fun LyricsEntity?.isUsableFor(mediaId: String?): Boolean =
  this != null &&
    mediaId != null &&
    id == mediaId &&
    lyrics.isNotBlank() &&
    lyrics != LyricsEntity.LYRICS_NOT_FOUND

private fun toggleLike(
  database: MusicDatabase,
  syncUtils: SyncUtils,
  song: SongItem,
  librarySong: Song?,
) {
  database.transaction {
    val updated: SongEntity =
      if (librarySong == null) {
        val meta = song.toMediaMetadata()
        insert(meta)
        meta.toSongEntity().localToggleLike().also(::update)
      } else {
        librarySong.song.localToggleLike().also(::update)
      }
    syncUtils.likeSong(updated)
  }
}

private fun toggleDownload(
  downloadCoordinator: echo.music.iad1tya.playback.DownloadCoordinator,
  song: SongItem,
  state: Int?,
) {
  when (state) {
    Download.STATE_COMPLETED,
    Download.STATE_QUEUED,
    Download.STATE_DOWNLOADING ->
      downloadCoordinator.removeTrackDownloads(listOf(song.id))
    else -> {
      downloadCoordinator.enqueueTrackItems(listOf(song))
    }
  }
}

private fun Context.shareSong(song: SongItem) {
  val intent =
    Intent().apply {
      action = Intent.ACTION_SEND
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, song.shareLink)
    }
  startActivity(Intent.createChooser(intent, null))
}

private fun PlayerConnection.positionAndDuration(): Pair<Long, Long> {
  val castHandler = service.castConnectionHandler
  return if (castHandler?.isCasting?.value == true) {
    castHandler.castPosition.value to castHandler.castDuration.value
  } else {
    player.currentPosition to player.duration
  }
}

private fun Context.isReducedMotion(): Boolean =
  Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

private fun Context.isActiveNetworkMetered(): Boolean =
  (getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)?.isActiveNetworkMetered
    ?: true

@Composable
private fun UnifiedMenuRow(
  icon: Int,
  label: String,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 13.dp),
  ) {
    Icon(
      painter = painterResource(icon),
      contentDescription = null,
      tint = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary.copy(alpha = 0.88f),
      modifier = Modifier.size(22.dp),
    )
    Spacer(Modifier.width(14.dp))
    Text(
      text = label,
      color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary.copy(alpha = 0.94f),
      style = MaterialTheme.typography.bodyLarge,
      maxLines = 1,
      overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
    )
  }
}

private const val ACTIVE_POSITION_POLL_MS = 200L
private const val BOUNDARY_POSITION_POLL_MS = 100L
