package com.oshostream.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.ui.components.oshoPressClickable
import com.oshostream.app.data.local.BookmarkEntity
import com.oshostream.app.data.local.CustomPlaylistEntity
import com.oshostream.app.data.local.DownloadEntity
import com.oshostream.app.data.local.FollowedChannelEntity
import com.oshostream.app.data.local.LISTEN_LATER_PLAYLIST_ID
import com.oshostream.app.data.local.ListeningStats
import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.local.PlaylistTrackEntity
import com.oshostream.app.data.local.RoutinePlaylistSuggestion
import com.oshostream.app.data.local.SavedSeriesEntity
import com.oshostream.app.data.local.UserGenreWeightEntity
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.player.PlaybackTickState
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.OshoConfirmSheet
import com.oshostream.app.ui.components.OshoEmptyState
import com.oshostream.app.ui.components.OshoFilterChipRow
import com.oshostream.app.ui.components.OshoHeaderIconButton
import com.oshostream.app.ui.components.OshoInlineSearchField
import com.oshostream.app.ui.components.OshoOfflineBanner
import com.oshostream.app.ui.components.OshoPlayCircleButton
import com.oshostream.app.ui.components.OshoStickyTopScrim
import com.oshostream.app.ui.components.OshoTopTabHeader
import com.oshostream.app.ui.design.LocalBottomDockInset
import com.oshostream.app.ui.design.cadenceBoundedWidth
import com.oshostream.app.ui.design.rememberCadenceWindowMetrics
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoMotion
import com.oshostream.app.ui.theme.OshoSpacing
import com.oshostream.app.ui.viewmodel.AppSettingsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
  continueListening: List<PlaybackProgressEntity>,
  savedSeries: List<SavedSeriesEntity>,
  followedChannels: List<FollowedChannelEntity> = emptyList(),
  customPlaylists: List<CustomPlaylistEntity> = emptyList(),
  allPlaylistTracks: List<PlaylistTrackEntity> = emptyList(),
  pinnedItemKeys: Set<String> = emptySet(),
  downloads: List<DownloadEntity>,
  downloadProgressMap: Map<String, Float> = emptyMap(),
  bookmarks: List<BookmarkEntity>,
  stats: ListeningStats,
  streamCacheBytes: Long,
  trimmedSilenceMinutes: Long = 0L,
  settings: AppSettingsState,
  selectedTabKey: String = "all",
  isGridView: Boolean = false,
  sortKey: String = "recent",
  scrollToTopTick: Int = 0,
  activeEpisodeSlug: String? = null,
  activeSeriesSlug: String? = null,
  isPlayerPlaying: Boolean = false,
  playbackTicks: StateFlow<PlaybackTickState> = remember { MutableStateFlow(PlaybackTickState()) },
  onSelectTabKey: (String) -> Unit = {},
  onToggleGridView: () -> Unit = {},
  onSelectSortKey: (String) -> Unit = {},
  onTogglePinItem: (String, String) -> Unit = { _, _ -> },
  onOpenPlaylist: (String) -> Unit = {},
  onCreatePlaylist: (String, String, String) -> Unit = { _, _, _ -> },
  onUpdatePlaylistDetails: (String, String, String) -> Unit = { _, _, _ -> },
  onDuplicatePlaylist: (String) -> Unit = {},
  onDownloadAllInPlaylist: (String) -> Unit = {},
  onDeletePlaylist: (String) -> Unit = {},
  onPlayPlaylist: (String, Boolean) -> Unit = { _, _ -> },
  onArchiveStaleProgress: () -> Unit = {},
  onAddToQueueNext: (DiscourseEpisode) -> Unit = {},
  onResumeProgress: (PlaybackProgressEntity) -> Unit,
  onTogglePlayPause: () -> Unit = {},
  onRemoveProgress: (String) -> Unit = {},
  onMarkProgressCompleted: (PlaybackProgressEntity) -> Unit = {},
  onOpenSeries: (DiscourseSeries) -> Unit,
  onPlaySeriesDirect: (DiscourseSeries) -> Unit = { onOpenSeries(it) },
  onDownloadNextForSeries: (DiscourseSeries) -> Unit = {},
  onUnsaveSeries: (DiscourseSeries) -> Unit = {},
  onToggleFollowChannel: (String, String, String?) -> Unit = { _, _, _ -> },
  onPlayDownload: (DiscourseEpisode) -> Unit,
  onPlayOfflineAll: (Boolean) -> Unit = {},
  onCleanupCompletedDownloads: () -> Unit = {},
  onDeleteDownload: (String) -> Unit,
  onDeleteSeriesDownloads: (List<String>) -> Unit = {},
  onCancelDownload: (String) -> Unit = {},
  onPlayBookmark: (BookmarkEntity) -> Unit,
  onEditBookmarkNote: (Long, String) -> Unit = { _, _ -> },
  onDeleteBookmark: (Long) -> Unit,
  onClearStreamCache: () -> Unit,
  onExportNotes: () -> Unit,
  onSubscribePodcastRssOrOpml: (String, (Boolean, String?) -> Unit) -> Unit = { _, done ->
    done(true, null)
  },
  onCancelAllDownloads: () -> Unit = {},
  onUpdateSettings: ((AppSettingsState) -> AppSettingsState) -> Unit,
  genreDistribution: Map<String, Float> = emptyMap(),
  userGenreWeights: List<UserGenreWeightEntity> = emptyList(),
  explorationMode: String = "balanced",
  routinePlaylists: List<RoutinePlaylistSuggestion> = emptyList(),
  onSetGenrePreference: (String, String) -> Unit = { _, _ -> },
  onSetExplorationMode: (String) -> Unit = {},
  onResumeRoutinePlaylist: (RoutinePlaylistSuggestion) -> Unit = {},
  onTuneTasteSeeds: () -> Unit = {},
  onExportBackupUri: (android.net.Uri) -> Unit = {},
  onRestoreBackupOrOpmlUri: (android.net.Uri) -> Unit = {},
  onShareSeries: (DiscourseSeries) -> Unit = {},
  onSharePlaylist: (CustomPlaylistEntity, List<DiscourseEpisode>) -> Unit = { _, _ -> },
  onShareBookmarkQuote: ((BookmarkEntity) -> Unit)? = null,
  onLinkYouTubeAccount: (cookieHeader: String, label: String) -> Unit = { _, _ -> },
  onDisconnectYouTubeAccount: () -> Unit = {},
  onSyncYouTubeLibrary: () -> Unit = {},
  openSettingsTick: Int = 0,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current

  val sortMode = LibrarySortMode.fromKey(sortKey)
  val activeFilterKey = normalizeLibraryFilterKey(selectedTabKey)
  val tracksByPlaylist = remember(allPlaylistTracks) { allPlaylistTracks.groupBy { it.playlistId } }
  val listenLaterTracks = tracksByPlaylist[LISTEN_LATER_PLAYLIST_ID].orEmpty()

  val filterPills =
    remember {
      listOf(
        "all" to "All",
        "channels" to "Channels",
        "playlists_series" to "Playlists & Series",
        "downloads" to "Downloads",
        "history_moments" to "History & Moments",
      )
    }

  var searchOpen by rememberSaveable { mutableStateOf(false) }
  var libraryQuery by rememberSaveable { mutableStateOf("") }
  var sortDescending by rememberSaveable { mutableStateOf(false) }
  var historyAndMomentsMode by rememberSaveable {
    mutableStateOf(if (selectedTabKey == "moments") "moments" else "active")
  }
  var bookmarkSubFilter by rememberSaveable { mutableStateOf("all") }

  var showSettingsSheet by remember { mutableStateOf(false) }
  var showInsightsSheet by remember { mutableStateOf(false) }
  var showSortSheet by remember { mutableStateOf(false) }
  var showRssGlobalSheet by remember { mutableStateOf(false) }
  var showCreateMenuSheet by remember { mutableStateOf(false) }
  var showCreatePlaylistSheet by remember { mutableStateOf(false) }
  var managePlaylistTarget by remember { mutableStateOf<CustomPlaylistEntity?>(null) }
  var deletePlaylistCandidate by remember { mutableStateOf<CustomPlaylistEntity?>(null) }
  var unfollowCandidate by remember { mutableStateOf<FollowedChannelEntity?>(null) }
  var editingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
  var contextCollectionEntry by remember { mutableStateOf<LibraryCollectionEntry?>(null) }
  var deleteGroupCandidate by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
  var stopActiveDownloadSlug by remember { mutableStateOf<String?>(null) }
  val expandedSeriesGroups = remember { mutableStateMapOf<String, Boolean>() }

  LaunchedEffect(selectedTabKey) {
    if (selectedTabKey == "moments") historyAndMomentsMode = "moments"
  }
  LaunchedEffect(openSettingsTick) { if (openSettingsTick > 0) showSettingsSheet = true }

  val windowMetrics = rememberCadenceWindowMetrics()
  val screenWidthDp = LocalConfiguration.current.screenWidthDp
  val gridColumns =
    when {
      screenWidthDp < 360 -> 1
      screenWidthDp < 600 -> 2
      screenWidthDp < 840 -> 3
      else -> 4
    }

  BackHandler(enabled = searchOpen) {
    libraryQuery = ""
    searchOpen = false
  }

  val q = libraryQuery.trim().lowercase()
  val completedSlugs by
    produceState<Set<String>>(initialValue = emptySet(), continueListening) {
      value =
        withContext(Dispatchers.Default) {
          continueListening.filter { it.isCompleted }.mapTo(HashSet()) { it.episodeSlug }
        }
    }
  val progressDerived by
    produceState(
      initialValue = Triple(
        emptyList<com.oshostream.app.data.local.PlaybackProgressEntity>(),
        emptyList<com.oshostream.app.data.local.PlaybackProgressEntity>(),
        emptyList<com.oshostream.app.data.local.PlaybackProgressEntity>(),
      ),
      continueListening,
      q,
      sortMode,
      sortDescending,
    ) {
      value =
        withContext(Dispatchers.Default) {
          val now = System.currentTimeMillis()
          val resumeCutoff = now - java.util.concurrent.TimeUnit.DAYS.toMillis(21L)
          val incompleteBase =
            continueListening.filter {
              !it.isCompleted &&
                (q.isBlank() ||
                  it.episodeTitle.lowercase().contains(q) ||
                  it.seriesTitle.lowercase().contains(q))
            }
          val activeBase =
            incompleteBase.filter { p ->
              val remMs = if (p.durationMs > 0L) (p.durationMs - p.positionMs) else Long.MAX_VALUE
              p.positionMs >= 60_000L && remMs > 45_000L && p.lastPlayedAt >= resumeCutoff
            }
          val activeSlugs = activeBase.mapTo(HashSet()) { it.episodeSlug }
          val staleBase = incompleteBase.filter { it.episodeSlug !in activeSlugs }
          val activeSorted =
            when (sortMode) {
              LibrarySortMode.TITLE -> activeBase.sortedBy { it.episodeTitle.lowercase() }
              LibrarySortMode.WEIGHT ->
                activeBase.sortedByDescending { (it.durationMs - it.positionMs).coerceAtLeast(0L) }
              LibrarySortMode.SOURCE ->
                activeBase.sortedBy { sourceFromSlug(it.seriesSlug, it.audioUrl).ordinal }
              LibrarySortMode.RECENT -> activeBase
            }.let { if (sortDescending) it.reversed() else it }

          val compBase =
            continueListening.filter {
              it.isCompleted &&
                (q.isBlank() ||
                  it.episodeTitle.lowercase().contains(q) ||
                  it.seriesTitle.lowercase().contains(q))
            }
          val compSorted =
            when (sortMode) {
              LibrarySortMode.TITLE -> compBase.sortedBy { it.episodeTitle.lowercase() }
              LibrarySortMode.SOURCE ->
                compBase.sortedBy { sourceFromSlug(it.seriesSlug, it.audioUrl).ordinal }
              else -> compBase
            }.let { if (sortDescending) it.reversed() else it }

          Triple(activeSorted, staleBase, compSorted)
        }
    }

  val unifiedCollection by
    produceState(
      initialValue = emptyList<LibraryCollectionEntry>(),
      followedChannels,
      customPlaylists,
      tracksByPlaylist,
      savedSeries,
      pinnedItemKeys,
      activeFilterKey,
      q,
      sortMode,
      sortDescending,
    ) {
      value =
        withContext(Dispatchers.Default) {
          buildUnifiedLibraryEntries(
            followedChannels = followedChannels,
            customPlaylists = customPlaylists,
            tracksByPlaylist = tracksByPlaylist,
            savedSeries = savedSeries,
            pinnedItemKeys = pinnedItemKeys,
            filterKey = activeFilterKey,
            query = q,
            sortMode = sortMode,
            sortDescending = sortDescending,
          )
        }
    }

  val downloadsDerived by
    produceState(
      initialValue = Triple(
        emptyList<com.oshostream.app.data.local.DownloadEntity>(),
        0,
        emptyMap<String, List<com.oshostream.app.data.local.DownloadEntity>>(),
      ),
      downloads,
      completedSlugs,
      q,
      sortMode,
      sortDescending,
    ) {
      value =
        withContext(Dispatchers.Default) {
          val dlBase =
            downloads.filter {
              q.isBlank() ||
                it.episodeTitle.lowercase().contains(q) ||
                it.seriesTitle.lowercase().contains(q)
            }
          val dlSorted =
            when (sortMode) {
              LibrarySortMode.TITLE -> dlBase.sortedBy { it.episodeTitle.lowercase() }
              LibrarySortMode.WEIGHT -> dlBase.sortedByDescending { it.fileSizeBytes }
              LibrarySortMode.SOURCE ->
                dlBase.sortedBy { sourceFromSlug(it.seriesSlug, it.audioUrl).ordinal }
              LibrarySortMode.RECENT -> dlBase
            }.let { if (sortDescending) it.reversed() else it }
          val completedDlCount = downloads.count { it.episodeSlug in completedSlugs }
          val dlGrouped = dlSorted.groupBy { it.seriesSlug.ifBlank { it.seriesTitle } }
          Triple(dlSorted, completedDlCount, dlGrouped)
        }
    }

  val filteredBookmarks by
    produceState(
      initialValue = emptyList<com.oshostream.app.data.local.BookmarkEntity>(),
      bookmarks,
      bookmarkSubFilter,
      q,
      sortMode,
      sortDescending,
    ) {
      value =
        withContext(Dispatchers.Default) {
          val bmBase =
            bookmarks.filter { bm ->
              val src = sourceFromSlug(bm.episodeSlug, "")
              val subMatch =
                when (bookmarkSubFilter) {
                  "osho" -> src == ContentSource.OSHO_WORLD
                  "audiobooks" ->
                    src == ContentSource.YOUTUBE_VIDEO || src == ContentSource.YOUTUBE_PLAYLIST
                  "podcasts" ->
                    src == ContentSource.YOUTUBE_CHANNEL || bm.episodeSlug.startsWith("ytc_ep:")
                  else -> true
                }
              subMatch &&
                (q.isBlank() ||
                  bm.note.lowercase().contains(q) ||
                  bm.episodeTitle.lowercase().contains(q) ||
                  bm.seriesTitle.lowercase().contains(q))
            }
          when (sortMode) {
            LibrarySortMode.TITLE -> bmBase.sortedBy { it.episodeTitle.lowercase() }
            else -> bmBase
          }.let { if (sortDescending) it.reversed() else it }
        }
    }

  val activeProgress = progressDerived.first
  val staleProgress = progressDerived.second
  val completedProgress = progressDerived.third
  val filteredDownloads = downloadsDerived.first
  val completedDownloadCount = downloadsDerived.second
  val groupedDownloads = downloadsDerived.third

  val downloadsTotalMb = remember(downloads) { downloads.sumOf { it.fileSizeBytes } / (1024f * 1024f) }
  val streamCacheMb = streamCacheBytes / (1024f * 1024f)
  val isUnifiedGridCapable =
    activeFilterKey == "all" || activeFilterKey == "channels" || activeFilterKey == "playlists_series"

  val listState = rememberLazyListState()
  LaunchedEffect(scrollToTopTick) {
    if (scrollToTopTick > 0) listState.animateScrollToItem(0)
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(OshoColors.CanvasObsidian)
        .statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier.cadenceBoundedWidth(windowMetrics.contentMaxWidth).fillMaxHeight()
    ) {
      Spacer(modifier = Modifier.height(6.dp))
      OshoTopTabHeader(
        title = "Your Library",
        trailingActions = {
          OshoHeaderIconButton(
            icon = Icons.Default.Add,
            contentDescription = "Create playlist or add podcast",
            onClick = { showCreateMenuSheet = true },
          )
          OshoHeaderIconButton(
            icon = Icons.Default.Insights,
            contentDescription = "Listening Insights & Storage",
            onClick = { showInsightsSheet = true },
          )
          OshoHeaderIconButton(
            icon = if (searchOpen) Icons.Default.Clear else Icons.Default.Search,
            contentDescription = "Search Library",
            active = searchOpen || libraryQuery.isNotBlank(),
            onClick = {
              if (searchOpen) {
                libraryQuery = ""
                searchOpen = false
              } else {
                searchOpen = true
              }
            },
          )
          OshoHeaderIconButton(
            icon = Icons.Default.Settings,
            contentDescription = "Audio & Playback Settings",
            onClick = { showSettingsSheet = true },
          )
        },
      )

      AnimatedVisibility(
        visible = searchOpen,
        enter =
          expandVertically(OshoMotion.LayoutSizeSpring) +
            fadeIn(tween(220, easing = OshoMotion.CrispEase)),
        exit = shrinkVertically(tween(200, easing = OshoMotion.ExitEase)) + fadeOut(tween(150)),
      ) {
        OshoInlineSearchField(
          value = libraryQuery,
          onValueChange = { libraryQuery = it },
          placeholder = "Filter channels, playlists, books or notes...",
          modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter).padding(bottom = 10.dp),
        )
      }

      OshoFilterChipRow(
        items = filterPills,
        selectedKey = activeFilterKey,
        onSelect = { key ->
          if (key == "history_moments" && activeFilterKey != "history_moments") {
            historyAndMomentsMode = if (activeProgress.isNotEmpty()) "active" else "moments"
          }
          onSelectTabKey(key)
        },
        modifier = Modifier.padding(bottom = 6.dp),
      )

      // Minimal Spotify-style toolbar: Sort pill on the left, single View toggle on the right.
      Row(
        modifier =
          Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = Color.Transparent,
          shape = CircleShape,
          modifier =
            Modifier.height(34.dp)
              .clip(CircleShape)
              .clickable { showSortSheet = true },
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              Icons.Default.SwapVert,
              contentDescription = "Sort library",
              tint = OshoColors.TextPrimary,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = sortMode.shortLabel,
              color = OshoColors.TextPrimary,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
            )
            if (sortDescending) {
              Icon(
                Icons.Default.ArrowDownward,
                contentDescription = "Reversed order",
                tint = OshoColors.AccentGlow,
                modifier = Modifier.size(13.dp),
              )
            }
          }
        }

        if (isUnifiedGridCapable) {
          Box(
            modifier =
              Modifier.size(40.dp).clip(CircleShape).oshoPressClickable(pressedScale = 0.92f) {
                onToggleGridView()
              },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector =
                if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
              contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
              tint = OshoColors.TextPrimary,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      if (settings.offlineMode && activeFilterKey != "downloads") {
        OshoOfflineBanner(
          subtitle = "Offline Mode ON • Showing downloaded talks",
          onRetry = { onUpdateSettings { it.copy(offlineMode = false) } },
        )
      }

      val bottomDockInset = LocalBottomDockInset.current
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        AnimatedContent(
          targetState = activeFilterKey,
          transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
          label = "library_tab_content",
        ) { currentTab ->
          LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 6.dp, bottom = bottomDockInset + 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            when (currentTab) {
              "all" -> {
                val showListenLater = q.isBlank() || "listen later".contains(q)
                val showDownloadsRow =
                  (downloads.isNotEmpty() || downloadProgressMap.isNotEmpty()) &&
                    (q.isBlank() || "downloads".contains(q) || "offline".contains(q))
                val showMomentsRow =
                  bookmarks.isNotEmpty() &&
                    (q.isBlank() || "moments".contains(q) || "notes".contains(q) || "bookmarks".contains(q))
                val showHistoryRow =
                  continueListening.isNotEmpty() &&
                    (q.isBlank() || "history".contains(q) || "resume".contains(q) || "listening".contains(q))

                if (showListenLater) {
                  item(key = "sys_listen_later") {
                    val isLlActive = listenLaterTracks.any { it.episodeSlug == activeEpisodeSlug }
                    val talkUnit = if (listenLaterTracks.size == 1) "talk" else "talks"
                    LibraryPinnedSystemRow(
                      title = "Listen Later",
                      subtitle = "Playlist • ${listenLaterTracks.size} $talkUnit",
                      icon = Icons.Default.Bookmark,
                      badgeBrush = Brush.linearGradient(listOf(Color(0xFF4236B0), Color(0xFF7B90FF))),
                      imageUrl = listenLaterTracks.firstOrNull()?.imageUrl,
                      isCurrent = isLlActive,
                      isPlaying = isLlActive && isPlayerPlaying,
                      onClick = { onOpenPlaylist(LISTEN_LATER_PLAYLIST_ID) },
                      trailingAction =
                        if (listenLaterTracks.isNotEmpty()) {
                          {
                            OshoPlayCircleButton(
                              isPlaying = isLlActive && isPlayerPlaying,
                              isCurrent = isLlActive,
                              onClick = {
                                if (isLlActive) onTogglePlayPause()
                                else onPlayPlaylist(LISTEN_LATER_PLAYLIST_ID, false)
                              },
                            )
                          }
                        } else null,
                    )
                  }
                }

                if (showDownloadsRow) {
                  item(key = "sys_downloads") {
                    val dlMeta =
                      if (downloadProgressMap.isNotEmpty() && downloads.isEmpty()) {
                        "Downloading ${downloadProgressMap.size}..."
                      } else {
                        "Offline • ${downloads.size} files • ${"%.1f".format(downloadsTotalMb)} MB"
                      }
                    LibraryPinnedSystemRow(
                      title = "Downloads",
                      subtitle = dlMeta,
                      icon = Icons.Default.DownloadDone,
                      badgeBrush = Brush.linearGradient(listOf(Color(0xFF125A48), Color(0xFF28967B))),
                      onClick = { onSelectTabKey("downloads") },
                    )
                  }
                }

                if (showMomentsRow) {
                  item(key = "sys_moments") {
                    LibraryPinnedSystemRow(
                      title = "Saved Moments",
                      subtitle = "Highlights & notes • ${bookmarks.size}",
                      icon = Icons.Default.Bookmark,
                      badgeBrush = Brush.linearGradient(listOf(Color(0xFF6B4718), Color(0xFFC0862E))),
                      onClick = {
                        historyAndMomentsMode = "moments"
                        onSelectTabKey("history_moments")
                      },
                    )
                  }
                }

                if (showHistoryRow) {
                  item(key = "sys_history") {
                    val historyMeta =
                      buildList {
                          if (activeProgress.isNotEmpty()) add("${activeProgress.size} in progress")
                          if (completedProgress.isNotEmpty()) add("${completedProgress.size} finished")
                        }
                        .ifEmpty { listOf("${continueListening.size} played") }
                        .joinToString(" • ")
                    LibraryPinnedSystemRow(
                      title = "Listening History",
                      subtitle = historyMeta,
                      icon = Icons.Default.History,
                      badgeBrush = Brush.linearGradient(listOf(Color(0xFF243456), Color(0xFF44629B))),
                      onClick = {
                        historyAndMomentsMode =
                          if (activeProgress.isNotEmpty()) "active" else "finished"
                        onSelectTabKey("history_moments")
                      },
                    )
                  }
                }

                if (unifiedCollection.isNotEmpty()) {
                  if (isGridView) {
                    unifiedCollectionGridItems(
                      keyPrefix = "all_col",
                      entries = unifiedCollection,
                      columns = gridColumns,
                      pinnedItemKeys = pinnedItemKeys,
                      activeEpisodeSlug = activeEpisodeSlug,
                      activeSeriesSlug = activeSeriesSlug,
                      isPlayerPlaying = isPlayerPlaying,
                      onOpen = { entry ->
                        val pl = entry.playlist
                        if (pl != null) onOpenPlaylist(pl.playlistId)
                        else entry.series?.let(onOpenSeries)
                      },
                      onLongPress = { entry ->
                        val pl = entry.playlist
                        if (pl != null) managePlaylistTarget = pl
                        else contextCollectionEntry = entry
                      },
                    )
                  } else {
                    items(
        unifiedCollection,
        key = { "all_row_${it.slug}" },
        contentType = { "library_all_row" },
      ) { entry ->
                      val isItemActive =
                        isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)
                      UnifiedCollectionRow(
                        entry = entry,
                        isCurrent = isItemActive,
                        isPlaying = isItemActive && isPlayerPlaying,
                        isPinned = pinnedItemKeys.contains(entry.slug),
                        onOpen = {
                          val pl = entry.playlist
                          if (pl != null) onOpenPlaylist(pl.playlistId)
                          else entry.series?.let(onOpenSeries)
                        },
                        onPlayToggle = {
                          if (isItemActive) {
                            onTogglePlayPause()
                          } else {
                            val pl = entry.playlist
                            if (pl != null) onPlayPlaylist(pl.playlistId, false)
                            else entry.series?.let(onPlaySeriesDirect)
                          }
                        },
                        onLongPress = {
                          val pl = entry.playlist
                          if (pl != null) managePlaylistTarget = pl
                          else contextCollectionEntry = entry
                        },
                      )
                    }
                  }
                } else if (
                  !showDownloadsRow && !showMomentsRow && !showHistoryRow &&
                    (!showListenLater || q.isNotBlank())
                ) {
                  item(key = "empty_all_library") {
                    OshoEmptyState(
                      icon = Icons.Default.LibraryMusic,
                      title =
                        if (q.isNotBlank()) "No matches in Your Library"
                        else "Your Library is quiet",
                      subtitle =
                        if (q.isNotBlank()) "Try another channel, playlist, book, or topic name."
                        else "Follow channels, save series, or create playlists to build your sanctuary.",
                    )
                  }
                }
              }

              "channels" -> {
                if (unifiedCollection.isEmpty()) {
                  item(key = "empty_channels") {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      OshoEmptyState(
                        icon = Icons.Default.Podcasts,
                        title = "No followed channels yet",
                        subtitle = "Follow podcasts, teachers, or RSS feeds and they appear here.",
                      )
                      OshoActionPill(
                        label = "Add Podcast RSS",
                        icon = Icons.Default.Add,
                        onClick = { showRssGlobalSheet = true },
                      )
                    }
                  }
                } else if (isGridView) {
                  unifiedCollectionGridItems(
                    keyPrefix = "ch_grid",
                    entries = unifiedCollection,
                    columns = gridColumns,
                    pinnedItemKeys = pinnedItemKeys,
                    activeEpisodeSlug = activeEpisodeSlug,
                    activeSeriesSlug = activeSeriesSlug,
                    isPlayerPlaying = isPlayerPlaying,
                    onOpen = { entry -> entry.series?.let(onOpenSeries) },
                    onLongPress = { contextCollectionEntry = it },
                  )
                } else {
                  items(
        unifiedCollection,
        key = { "ch_row_${it.slug}" },
        contentType = { "library_channel_row" },
      ) { entry ->
                    val isItemActive = isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)
                    UnifiedCollectionRow(
                      entry = entry,
                      isCurrent = isItemActive,
                      isPlaying = isItemActive && isPlayerPlaying,
                      isPinned = pinnedItemKeys.contains(entry.slug),
                      onOpen = { entry.series?.let(onOpenSeries) },
                      onPlayToggle = {
                        if (isItemActive) onTogglePlayPause()
                        else entry.series?.let(onPlaySeriesDirect)
                      },
                      onLongPress = { contextCollectionEntry = entry },
                    )
                  }
                }
              }

              "playlists_series" -> {
                if (unifiedCollection.isEmpty()) {
                  item(key = "empty_pl_series") {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      OshoEmptyState(
                        icon = Icons.Default.LibraryMusic,
                        title = "No playlists or saved series yet",
                        subtitle =
                          "Create a custom playlist or follow a series or audiobook to keep it here.",
                      )
                      OshoActionPill(
                        label = "Create Playlist",
                        icon = Icons.Default.Add,
                        onClick = { showCreatePlaylistSheet = true },
                      )
                    }
                  }
                } else if (isGridView) {
                  unifiedCollectionGridItems(
                    keyPrefix = "pls_grid",
                    entries = unifiedCollection,
                    columns = gridColumns,
                    pinnedItemKeys = pinnedItemKeys,
                    activeEpisodeSlug = activeEpisodeSlug,
                    activeSeriesSlug = activeSeriesSlug,
                    isPlayerPlaying = isPlayerPlaying,
                    onOpen = { entry ->
                      val pl = entry.playlist
                      if (pl != null) onOpenPlaylist(pl.playlistId)
                      else entry.series?.let(onOpenSeries)
                    },
                    onLongPress = { entry ->
                      val pl = entry.playlist
                      if (pl != null) managePlaylistTarget = pl
                      else contextCollectionEntry = entry
                    },
                  )
                } else {
                  items(
        unifiedCollection,
        key = { "pls_row_${it.slug}" },
        contentType = { "library_playlist_row" },
      ) { entry ->
                    val isItemActive = isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)
                    UnifiedCollectionRow(
                      entry = entry,
                      isCurrent = isItemActive,
                      isPlaying = isItemActive && isPlayerPlaying,
                      isPinned = pinnedItemKeys.contains(entry.slug),
                      onOpen = {
                        val pl = entry.playlist
                        if (pl != null) onOpenPlaylist(pl.playlistId)
                        else entry.series?.let(onOpenSeries)
                      },
                      onPlayToggle = {
                        if (isItemActive) {
                          onTogglePlayPause()
                        } else {
                          val pl = entry.playlist
                          if (pl != null) onPlayPlaylist(pl.playlistId, false)
                          else entry.series?.let(onPlaySeriesDirect)
                        }
                      },
                      onLongPress = {
                        val pl = entry.playlist
                        if (pl != null) managePlaylistTarget = pl
                        else contextCollectionEntry = entry
                      },
                    )
                  }
                }
              }

              "downloads" -> {
                libraryDownloadsItems(
                  downloads = downloads,
                  filteredDownloads = filteredDownloads,
                  groupedDownloads = groupedDownloads,
                  downloadProgressMap = downloadProgressMap,
                  continueListening = continueListening,
                  completedDownloadCount = completedDownloadCount,
                  expandedSeriesGroups = expandedSeriesGroups,
                  activeEpisodeSlug = activeEpisodeSlug,
                  isPlayerPlaying = isPlayerPlaying,
                  onPlayOfflineAll = onPlayOfflineAll,
                  onCleanupCompletedDownloads = onCleanupCompletedDownloads,
                  onCancelAllDownloads = onCancelAllDownloads,
                  onRequestStopActiveDownload = { stopActiveDownloadSlug = it },
                  onRequestDeleteSeriesDownloads = { title, slugs ->
                    deleteGroupCandidate = title to slugs
                  },
                  onAddToQueueNext = onAddToQueueNext,
                  onTogglePlayPause = onTogglePlayPause,
                  onPlayDownload = onPlayDownload,
                  onDeleteDownload = onDeleteDownload,
                )
              }

              "history_moments" -> {
                libraryHistoryAndMomentsItems(
                  activeMode = historyAndMomentsMode,
                  onSelectMode = { historyAndMomentsMode = it },
                  activeProgress = activeProgress,
                  completedProgress = completedProgress,
                  staleProgress = staleProgress,
                  bookmarks = bookmarks,
                  filteredBookmarks = filteredBookmarks,
                  bookmarkSubFilter = bookmarkSubFilter,
                  onSelectBookmarkSubFilter = { bookmarkSubFilter = it },
                  activeEpisodeSlug = activeEpisodeSlug,
                  isPlayerPlaying = isPlayerPlaying,
                  playbackTicks = playbackTicks,
                  onArchiveStaleProgress = onArchiveStaleProgress,
                  onAddToQueueNext = onAddToQueueNext,
                  onTogglePlayPause = onTogglePlayPause,
                  onResumeProgress = onResumeProgress,
                  onMarkProgressCompleted = onMarkProgressCompleted,
                  onRemoveProgress = onRemoveProgress,
                  onOpenSeries = onOpenSeries,
                  onPlayBookmark = onPlayBookmark,
                  onEditBookmark = { editingBookmark = it },
                  onDeleteBookmark = onDeleteBookmark,
                  onShareBookmarkQuote = onShareBookmarkQuote,
                  context = context,
                  clipboard = clipboard,
                )
              }
            }
          }
        }
        OshoStickyTopScrim(modifier = Modifier.align(Alignment.TopCenter))
      }
    }
  }

  if (showSortSheet) {
    LibrarySortSheet(
      sortMode = sortMode,
      sortDescending = sortDescending,
      onSelectSortMode = { onSelectSortKey(it.key) },
      onToggleDescending = { sortDescending = !sortDescending },
      onDismiss = { showSortSheet = false },
    )
  }

  if (showInsightsSheet) {
    LibraryInsightsSheet(
      stats = stats,
      downloadsTotalMb = downloadsTotalMb,
      streamCacheMb = streamCacheMb,
      trimmedSilenceMinutes = trimmedSilenceMinutes,
      downloads = downloads,
      genreDistribution = genreDistribution,
      userGenreWeights = userGenreWeights,
      explorationMode = explorationMode,
      routinePlaylists = routinePlaylists,
      onSetExplorationMode = onSetExplorationMode,
      onSetGenrePreference = onSetGenrePreference,
      onResumeRoutinePlaylist = onResumeRoutinePlaylist,
      onClearStreamCache = onClearStreamCache,
      onExportNotes = onExportNotes,
      onOpenSettings = { showSettingsSheet = true },
      onRequestDeleteSeriesDownloads = { title, slugs -> deleteGroupCandidate = title to slugs },
      onDismiss = { showInsightsSheet = false },
    )
  }

  contextCollectionEntry?.let { entry ->
    val itemType = if (entry.followedChannel != null) "channel" else "series"
    LibraryCollectionContextSheet(
      entry = entry,
      isPinned = pinnedItemKeys.contains(entry.slug),
      onTogglePin = { onTogglePinItem(entry.slug, itemType) },
      onPlay = onPlaySeriesDirect,
      onOpen = onOpenSeries,
      onDownloadNext = onDownloadNextForSeries,
      onShare = onShareSeries,
      onRequestUnfollowChannel = { unfollowCandidate = it },
      onUnsaveSeries = onUnsaveSeries,
      onDismiss = { contextCollectionEntry = null },
    )
  }

  editingBookmark?.let { bm ->
    LibraryEditBookmarkSheet(
      bookmark = bm,
      onShareBookmarkQuote = onShareBookmarkQuote,
      onEditBookmarkNote = onEditBookmarkNote,
      context = context,
      clipboard = clipboard,
      onDismiss = { editingBookmark = null },
    )
  }

  unfollowCandidate?.let { ch ->
    OshoConfirmSheet(
      title = "Unfollow Channel?",
      message = "Remove ${ch.channelName} from your followed channels?",
      confirmLabel = "Unfollow",
      onConfirm = { onToggleFollowChannel(ch.channelId, ch.channelName, ch.avatarUrl) },
      onDismiss = { unfollowCandidate = null },
    )
  }

  stopActiveDownloadSlug?.let { slug ->
    OshoConfirmSheet(
      title = "Stop Download?",
      message = "Stop this active offline download now?",
      confirmLabel = "Stop Download",
      onConfirm = { onCancelDownload(slug) },
      onDismiss = { stopActiveDownloadSlug = null },
    )
  }

  deleteGroupCandidate?.let { (seriesTitle, slugs) ->
    OshoConfirmSheet(
      title = "Remove All Offline Files?",
      message = "Delete all ${slugs.size} downloaded files from \"$seriesTitle\"?",
      confirmLabel = "Delete All",
      onConfirm = { onDeleteSeriesDownloads(slugs) },
      onDismiss = { deleteGroupCandidate = null },
    )
  }

  if (showCreateMenuSheet) {
    LibraryCreateMenuSheet(
      onNewPlaylist = { showCreatePlaylistSheet = true },
      onAddPodcastLink = { showRssGlobalSheet = true },
      onDismiss = { showCreateMenuSheet = false },
    )
  }

  if (showCreatePlaylistSheet) {
    LibraryCreatePlaylistSheet(
      onCreatePlaylist = onCreatePlaylist,
      onDismiss = { showCreatePlaylistSheet = false },
    )
  }

  managePlaylistTarget?.let { pl ->
    val tracks = tracksByPlaylist[pl.playlistId].orEmpty()
    LibraryManagePlaylistSheet(
      playlist = pl,
      tracks = tracks,
      isPinned = pinnedItemKeys.contains("pl:${pl.playlistId}"),
      onOpenPlaylist = { onOpenPlaylist(pl.playlistId) },
      onPlayPlaylist = { onPlayPlaylist(pl.playlistId, false) },
      onUpdatePlaylistDetails = { name, desc -> onUpdatePlaylistDetails(pl.playlistId, name, desc) },
      onSharePlaylist = { episodes -> onSharePlaylist(pl, episodes) },
      onDownloadAll = { onDownloadAllInPlaylist(pl.playlistId) },
      onTogglePin = { onTogglePinItem("pl:${pl.playlistId}", "playlist") },
      onDuplicate = { onDuplicatePlaylist(pl.playlistId) },
      onRequestDelete = { deletePlaylistCandidate = pl },
      onDismiss = { managePlaylistTarget = null },
    )
  }

  deletePlaylistCandidate?.let { targetPl ->
    OshoConfirmSheet(
      title = "Delete Playlist?",
      message = "Delete \"${targetPl.name}\" from your Library? Saved talks stay in your history.",
      confirmLabel = "Delete Playlist",
      destructive = true,
      onConfirm = { onDeletePlaylist(targetPl.playlistId) },
      onDismiss = { deletePlaylistCandidate = null },
    )
  }

  if (showRssGlobalSheet) {
    LibraryRssSheet(
      onSubscribePodcastRssOrOpml = onSubscribePodcastRssOrOpml,
      onDismiss = { showRssGlobalSheet = false },
    )
  }

  if (showSettingsSheet) {
    OshoAppSettingsSheet(
      settings = settings,
      streamCacheMb = streamCacheMb,
      downloadsTotalMb = downloadsTotalMb,
      explorationMode = explorationMode,
      onUpdateSettings = onUpdateSettings,
      onSetExplorationMode = onSetExplorationMode,
      onClearStreamCache = onClearStreamCache,
      onExportNotes = {
        showSettingsSheet = false
        onExportNotes()
      },
      onRetakeOnboarding = {
        showSettingsSheet = false
        onTuneTasteSeeds()
      },
      onExportBackupUri = onExportBackupUri,
      onRestoreBackupOrOpmlUri = onRestoreBackupOrOpmlUri,
      onLinkYouTubeAccount = onLinkYouTubeAccount,
      onDisconnectYouTubeAccount = onDisconnectYouTubeAccount,
      onSyncYouTubeLibrary = onSyncYouTubeLibrary,
      onDismiss = { showSettingsSheet = false },
    )
  }
}
