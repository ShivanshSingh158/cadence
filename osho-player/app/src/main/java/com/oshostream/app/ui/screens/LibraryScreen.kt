package com.oshostream.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.oshostream.app.data.local.BookmarkEntity
import com.oshostream.app.data.local.CustomPlaylistEntity
import com.oshostream.app.data.local.DownloadEntity
import com.oshostream.app.data.local.FollowedChannelEntity
import com.oshostream.app.data.local.ListeningStats
import com.oshostream.app.data.local.OshoGenreTaxonomy
import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.local.PlaylistTrackEntity
import com.oshostream.app.data.local.RoutinePlaylistSuggestion
import com.oshostream.app.data.local.SavedSeriesEntity
import com.oshostream.app.data.local.UserGenreWeightEntity
import com.oshostream.app.data.local.toDiscourseEpisode
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.player.PlaybackTickState
import com.oshostream.app.ui.components.AnimatedEqualizerBars
import com.oshostream.app.ui.components.CadenceDestructiveButton
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.CadenceOverflowButton
import com.oshostream.app.ui.components.CadenceSecondaryButton
import com.oshostream.app.ui.components.DiscourseArtwork
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.cadenceBoundedWidth
import com.oshostream.app.ui.design.rememberCadenceWindowMetrics
import com.oshostream.app.ui.design.LocalBottomDockInset
import com.oshostream.app.ui.design.rememberCadenceScreenGutter
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.OshoBottomSheet
import com.oshostream.app.ui.components.OshoCapsuleProgress
import com.oshostream.app.ui.components.OshoCollageArtwork
import com.oshostream.app.ui.components.OshoConfirmSheet
import com.oshostream.app.ui.components.OshoEmptyState
import com.oshostream.app.ui.components.OshoFilterChipRow
import com.oshostream.app.ui.components.OshoHeaderIconButton
import com.oshostream.app.ui.components.OshoInlineSearchField
import com.oshostream.app.ui.components.OshoOfflineBanner
import com.oshostream.app.ui.components.OshoPlayCircleButton
import com.oshostream.app.ui.components.OshoPodcastChannelCard
import com.oshostream.app.ui.components.OshoPrimaryButton
import com.oshostream.app.ui.components.OshoSectionHeader
import com.oshostream.app.ui.components.OshoSegmentedPillSwitch
import com.oshostream.app.ui.components.OshoSelectableChip
import com.oshostream.app.ui.components.OshoSheetOptionRow
import com.oshostream.app.ui.components.OshoStickyTopScrim
import com.oshostream.app.ui.components.OshoSurfaceCard
import com.oshostream.app.ui.components.OshoSwipeToQueueBox
import com.oshostream.app.ui.components.OshoTopTabHeader
import com.oshostream.app.ui.components.OshoUnifiedMediaRow
import com.oshostream.app.ui.components.oshoPressClickable
import com.oshostream.app.ui.components.oshoSwitchColors
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoMotion
import com.oshostream.app.ui.theme.OshoRadius
import com.oshostream.app.ui.theme.OshoSpacing
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.DisplayMetaFormatter
import com.oshostream.app.ui.util.QuoteCardSharer
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatRemaining
import com.oshostream.app.ui.util.formatSpokenItemSubtitle
import com.oshostream.app.ui.viewmodel.AppSettingsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private enum class LibrarySortMode(val key: String, val shortLabel: String, val fullLabel: String) {
    RECENT("recent", "Recent", "Recently Played & Added"),
    TITLE("title", "A–Z", "Alphabetical (A–Z)"),
    SOURCE("source", "Creator / Source", "Group by Channels, Books & Discourses"),
    WEIGHT("weight", "Remaining / Size", "Most Remaining / Largest File");

    companion object {
        fun fromKey(key: String): LibrarySortMode = entries.firstOrNull { it.key == key } ?: RECENT
    }
}

private data class LibraryCollectionEntry(
    val slug: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val sourceType: ContentSource,
    val addedAt: Long,
    val weight: Int,
    val series: DiscourseSeries,
    val followedChannel: FollowedChannelEntity? = null
)

private data class LibraryDerivedLists(
    val activeProgress: List<PlaybackProgressEntity> = emptyList(),
    val staleProgress: List<PlaybackProgressEntity> = emptyList(),
    val completedProgress: List<PlaybackProgressEntity> = emptyList(),
    val completedSlugs: Set<String> = emptySet(),
    val filteredChannels: List<FollowedChannelEntity> = emptyList(),
    val filteredSaved: List<SavedSeriesEntity> = emptyList(),
    val filteredPlaylists: List<CustomPlaylistEntity> = emptyList(),
    val unifiedCollection: List<LibraryCollectionEntry> = emptyList(),
    val filteredDownloads: List<DownloadEntity> = emptyList(),
    val completedDownloadCount: Int = 0,
    val groupedDownloads: Map<String, List<DownloadEntity>> = emptyMap(),
    val filteredBookmarks: List<BookmarkEntity> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
    onSubscribePodcastRssOrOpml: (String, (Boolean, String?) -> Unit) -> Unit = { _, done -> done(true, null) },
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
    openSettingsTick: Int = 0
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val sortMode = LibrarySortMode.fromKey(sortKey)
    val tabItems = remember {
        listOf(
            "all" to "All",
            "playlists" to "Playlists",
            "saved" to "Shows & Books",
            "downloads" to "Downloads",
            "moments" to "Moments",
            "progress" to "History"
        )
    }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showInsightsSheet by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var sortDescending by remember { mutableStateOf(false) }
    var showCreateMenuSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistSheet by remember { mutableStateOf(false) }
    var showRssGlobalSheet by remember { mutableStateOf(false) }
    var managePlaylistTarget by remember { mutableStateOf<CustomPlaylistEntity?>(null) }
    var showSearchBar by remember { mutableStateOf(false) }
    var libraryQuery by remember { mutableStateOf("") }

    var historySubMode by rememberSaveable { mutableStateOf("active") }
    var savedChannelMode by rememberSaveable { mutableStateOf("all") }
    var bookmarkSubFilter by remember { mutableStateOf("all") }

    val normalizedTabKey = when (selectedTabKey) {
        "channels" -> "saved"
        "bookmarks" -> "moments"
        "offline" -> "downloads"
        else -> if (tabItems.any { it.first == selectedTabKey }) selectedTabKey else "all"
    }
    LaunchedEffect(selectedTabKey) {
        when (selectedTabKey) {
            "channels" -> savedChannelMode = "channels"
            "saved" -> savedChannelMode = "all"
        }
    }
    LaunchedEffect(openSettingsTick) {
        if (openSettingsTick > 0) showSettingsSheet = true
    }

    var contextCollectionEntry by remember { mutableStateOf<LibraryCollectionEntry?>(null) }
    var editingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
    var unfollowCandidate by remember { mutableStateOf<FollowedChannelEntity?>(null) }
    var deleteGroupCandidate by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var deletePlaylistCandidate by remember { mutableStateOf<CustomPlaylistEntity?>(null) }
    var stopActiveDownloadSlug by remember { mutableStateOf<String?>(null) }

    val tracksByPlaylist = remember(allPlaylistTracks) {
        allPlaylistTracks.groupBy { it.playlistId }
    }

    val downloadsTotalMb = remember(downloads) {
        downloads.sumOf { it.fileSizeBytes } / (1024f * 1024f)
    }
    val streamCacheMb = streamCacheBytes / (1024f * 1024f)

    BackHandler(enabled = showSearchBar) {
        showSearchBar = false
        libraryQuery = ""
    }

    val q = libraryQuery.trim().lowercase()

    val derivedLists by produceState(
        initialValue = LibraryDerivedLists(),
        continueListening,
        followedChannels,
        savedSeries,
        customPlaylists,
        pinnedItemKeys,
        downloads,
        bookmarks,
        bookmarkSubFilter,
        q,
        sortMode,
        sortDescending
    ) {
        value = withContext(Dispatchers.Default) {
            val now = System.currentTimeMillis()
            val resumeCutoff = now - java.util.concurrent.TimeUnit.DAYS.toMillis(21L)
            val incompleteBase = continueListening.filter {
                !it.isCompleted && (q.isBlank() || it.episodeTitle.lowercase().contains(q) || it.seriesTitle.lowercase().contains(q))
            }
            val activeBase = incompleteBase.filter { p ->
                val remMs = if (p.durationMs > 0L) (p.durationMs - p.positionMs) else Long.MAX_VALUE
                p.positionMs >= 60_000L && remMs > 45_000L && p.lastPlayedAt >= resumeCutoff
            }
            val staleBase = incompleteBase.filter { it !in activeBase }
            val activeSorted = when (sortMode) {
                LibrarySortMode.TITLE -> activeBase.sortedBy { it.episodeTitle.lowercase() }
                LibrarySortMode.WEIGHT -> activeBase.sortedByDescending { (it.durationMs - it.positionMs).coerceAtLeast(0L) }
                LibrarySortMode.SOURCE -> activeBase.sortedBy { sourceFromSlug(it.seriesSlug, it.audioUrl).ordinal }
                LibrarySortMode.RECENT -> activeBase
            }.let { if (sortDescending) it.reversed() else it }

            val compBase = continueListening.filter {
                it.isCompleted && (q.isBlank() || it.episodeTitle.lowercase().contains(q) || it.seriesTitle.lowercase().contains(q))
            }
            val compSorted = when (sortMode) {
                LibrarySortMode.TITLE -> compBase.sortedBy { it.episodeTitle.lowercase() }
                LibrarySortMode.SOURCE -> compBase.sortedBy { sourceFromSlug(it.seriesSlug, it.audioUrl).ordinal }
                else -> compBase
            }

            val compSlugs = continueListening.filter { it.isCompleted }.map { it.episodeSlug }.toSet()

            val chBase = followedChannels.filter { q.isBlank() || it.channelName.lowercase().contains(q) }
            val chSorted = when (sortMode) {
                LibrarySortMode.TITLE -> chBase.sortedBy { it.channelName.lowercase() }
                else -> chBase
            }

            val savedBase = savedSeries.filter { s ->
                q.isBlank() || s.title.lowercase().contains(q) || s.language.lowercase().contains(q)
            }
            val savedSorted = when (sortMode) {
                LibrarySortMode.TITLE -> savedBase.sortedBy { it.title.lowercase() }
                LibrarySortMode.WEIGHT -> savedBase.sortedByDescending { it.episodeCount }
                LibrarySortMode.SOURCE -> savedBase.sortedBy { sourceFromSlug(it.seriesSlug, "").ordinal }
                LibrarySortMode.RECENT -> savedBase
            }

            val plFiltered = customPlaylists.filter {
                q.isBlank() || it.name.lowercase().contains(q) || it.description.lowercase().contains(q)
            }
            val plSorted = when (sortMode) {
                LibrarySortMode.TITLE -> plFiltered.sortedBy { it.name.lowercase() }
                else -> plFiltered.sortedByDescending { maxOf(it.lastPlayedAt, it.updatedAt) }
            }.let { if (sortDescending) it.reversed() else it }
                .sortedByDescending { pinnedItemKeys.contains("pl:${it.playlistId}") }

            val unifiedMap = LinkedHashMap<String, LibraryCollectionEntry>()
            chSorted.forEach { ch ->
                val chSlug = if (ch.channelId.startsWith("rss:")) ch.channelId else "ytch:${ch.channelId}"
                val chSeries = DiscourseSeries(
                    slug = chSlug,
                    title = ch.channelName,
                    language = if (ch.channelId.startsWith("rss:")) "Podcast RSS" else "channel",
                    episodeCount = 0,
                    imageUrl = ch.avatarUrl,
                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                    channelId = ch.channelId,
                    channelName = ch.channelName
                )
                unifiedMap[chSeries.slug] = LibraryCollectionEntry(
                    slug = chSeries.slug,
                    title = ch.channelName,
                    subtitle = if (ch.channelId.startsWith("rss:")) "Podcast RSS" else "Followed Channel",
                    imageUrl = ch.avatarUrl,
                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                    addedAt = ch.followedAt,
                    weight = 1000,
                    series = chSeries,
                    followedChannel = ch
                )
            }
            savedSeries.filter {
                q.isBlank() || it.title.lowercase().contains(q) || it.language.lowercase().contains(q)
            }.forEach { s ->
                val src = sourceFromSlug(s.seriesSlug, "")
                val seriesObj = DiscourseSeries(
                    slug = s.seriesSlug,
                    title = s.title,
                    language = s.language,
                    episodeCount = s.episodeCount,
                    imageUrl = s.imageUrl,
                    sourceType = src
                )
                if (!unifiedMap.containsKey(s.seriesSlug)) {
                    unifiedMap[s.seriesSlug] = LibraryCollectionEntry(
                        slug = s.seriesSlug,
                        title = s.title,
                        subtitle = formatSavedMeta(s, src),
                        imageUrl = s.imageUrl,
                        sourceType = src,
                        addedAt = s.savedAt,
                        weight = s.episodeCount,
                        series = seriesObj
                    )
                }
            }
            val unifiedList = unifiedMap.values.toList()
            val unifiedSorted = when (sortMode) {
                LibrarySortMode.TITLE -> unifiedList.sortedBy { it.title.lowercase() }
                LibrarySortMode.SOURCE -> unifiedList.sortedWith(compareBy<LibraryCollectionEntry> { it.sourceType.ordinal }.thenBy { it.title.lowercase() })
                LibrarySortMode.WEIGHT -> unifiedList.sortedByDescending { it.weight }
                LibrarySortMode.RECENT -> unifiedList.sortedByDescending { it.addedAt }
            }.let { if (sortDescending) it.reversed() else it }
                .sortedByDescending { pinnedItemKeys.contains(it.slug) }

            val dlBase = downloads.filter {
                q.isBlank() || it.episodeTitle.lowercase().contains(q) || it.seriesTitle.lowercase().contains(q)
            }
            val dlSorted = when (sortMode) {
                LibrarySortMode.TITLE -> dlBase.sortedBy { it.episodeTitle.lowercase() }
                LibrarySortMode.WEIGHT -> dlBase.sortedByDescending { it.fileSizeBytes }
                LibrarySortMode.SOURCE -> dlBase.sortedBy { sourceFromSlug(it.seriesSlug, it.audioUrl).ordinal }
                LibrarySortMode.RECENT -> dlBase
            }.let { if (sortDescending) it.reversed() else it }

            val completedDlCount = downloads.count { it.episodeSlug in compSlugs }
            val dlGrouped = dlSorted.groupBy { it.seriesSlug.ifBlank { it.seriesTitle } }

            val bmBase = bookmarks.filter { bm ->
                val src = sourceFromSlug(bm.episodeSlug, "")
                val subMatch = when (bookmarkSubFilter) {
                    "osho" -> src == ContentSource.OSHO_WORLD
                    "audiobooks" -> src == ContentSource.YOUTUBE_VIDEO || src == ContentSource.YOUTUBE_PLAYLIST
                    "podcasts" -> src == ContentSource.YOUTUBE_CHANNEL || bm.episodeSlug.startsWith("ytc_ep:")
                    else -> true
                }
                subMatch && (q.isBlank() || bm.note.lowercase().contains(q) || bm.episodeTitle.lowercase().contains(q) || bm.seriesTitle.lowercase().contains(q))
            }
            val bmSorted = when (sortMode) {
                LibrarySortMode.TITLE -> bmBase.sortedBy { it.episodeTitle.lowercase() }
                else -> bmBase
            }.let { if (sortDescending) it.reversed() else it }

            LibraryDerivedLists(
                activeProgress = activeSorted,
                staleProgress = staleBase,
                completedProgress = compSorted,
                completedSlugs = compSlugs,
                filteredChannels = chSorted,
                filteredSaved = savedSorted,
                filteredPlaylists = plSorted,
                unifiedCollection = unifiedSorted,
                filteredDownloads = dlSorted,
                completedDownloadCount = completedDlCount,
                groupedDownloads = dlGrouped,
                filteredBookmarks = bmSorted
            )
        }
    }
    val activeProgress = derivedLists.activeProgress
    val staleProgress = derivedLists.staleProgress
    val completedProgress = derivedLists.completedProgress
    val completedSlugs = derivedLists.completedSlugs
    val filteredChannels = derivedLists.filteredChannels
    val filteredSaved = derivedLists.filteredSaved
    val filteredPlaylists = derivedLists.filteredPlaylists
    val unifiedCollection = derivedLists.unifiedCollection
    val filteredDownloads = derivedLists.filteredDownloads
    val completedDownloadCount = derivedLists.completedDownloadCount
    val groupedDownloads = derivedLists.groupedDownloads
    val filteredBookmarks = derivedLists.filteredBookmarks
    val expandedSeriesGroups = remember { mutableStateMapOf<String, Boolean>() }

    val libraryWindowMetrics = rememberCadenceWindowMetrics()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OshoColors.CanvasObsidian)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .cadenceBoundedWidth(libraryWindowMetrics.contentMaxWidth)
                .fillMaxHeight()
        ) {
        Spacer(modifier = Modifier.height(10.dp))
        OshoTopTabHeader(
            title = "Your Library",
            trailingActions = {
                OshoHeaderIconButton(
                    icon = Icons.Default.Add,
                    contentDescription = "Create playlist or add RSS",
                    onClick = { showCreateMenuSheet = true }
                )
                OshoHeaderIconButton(
                    icon = if (showSearchBar) Icons.Default.Clear else Icons.Default.Search,
                    contentDescription = "Search library",
                    active = showSearchBar,
                    onClick = {
                        showSearchBar = !showSearchBar
                        if (!showSearchBar) libraryQuery = ""
                    }
                )
                OshoHeaderIconButton(
                    icon = Icons.Default.Settings,
                    contentDescription = "Settings",
                    onClick = { showSettingsSheet = true }
                )
            }
        )

        if (settings.offlineMode) {
            OshoOfflineBanner(
                subtitle = "Offline Mode ON • Showing downloaded talks",
                onRetry = { onUpdateSettings { it.copy(offlineMode = false) } }
            )
        }

        AnimatedVisibility(
            visible = showSearchBar,
            enter = expandVertically(OshoMotion.LayoutSizeSpring) + fadeIn(tween(220, easing = OshoMotion.CrispEase)),
            exit = shrinkVertically(tween(200, easing = OshoMotion.ExitEase)) + fadeOut(tween(150))
        ) {
            OshoInlineSearchField(
                value = libraryQuery,
                onValueChange = { libraryQuery = it },
                placeholder = "Search your library...",
                modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter, vertical = 10.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        OshoFilterChipRow(
            items = tabItems,
            selectedKey = normalizedTabKey,
            onSelect = onSelectTabKey
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Unified Toolbar Row: Sort + View Toggle + Listening & Taste Insights
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OshoSpacing.ScreenGutter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = OshoColors.SurfaceControlTint,
                    shape = CircleShape,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(CircleShape)
                        .oshoPressClickable(pressedScale = 0.94f) { showSortSheet = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.SwapVert, contentDescription = "Sort", tint = Color.White, modifier = Modifier.size(15.dp))
                        Text(
                            text = sortMode.shortLabel,
                            color = OshoColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (sortDescending) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                            contentDescription = if (sortDescending) "Descending" else "Ascending",
                            tint = OshoColors.TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .oshoPressClickable(pressedScale = 0.92f) { onToggleGridView() },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = if (isGridView) Color.White else OshoColors.SurfaceControlTint,
                        shape = CircleShape,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                contentDescription = "Switch view",
                                tint = if (isGridView) OshoColors.CanvasObsidian else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                color = OshoColors.SurfaceControlTint,
                shape = CircleShape,
                modifier = Modifier
                    .clip(CircleShape)
                    .oshoPressClickable(pressedScale = 0.95f) { showInsightsSheet = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Default.Insights, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Text(
                        text = "Taste & Stats",
                        color = OshoColors.TextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val reducedMotion = com.oshostream.app.ui.design.LocalReducedMotion.current
        Box(modifier = Modifier.weight(1f)) {
        val libSwapMs = if (reducedMotion) 0 else CadenceTheme.motion.tabSwitchMs
        AnimatedContent(
            targetState = Triple(normalizedTabKey, isGridView, historySubMode),
            transitionSpec = {
                fadeIn(tween(libSwapMs, easing = OshoMotion.CrispEase)) togetherWith
                    fadeOut(tween(libSwapMs, easing = OshoMotion.ExitEase))
            },
            label = "library_view_transition"
        ) { (activeTabKey, gridMode, activeHistoryMode) ->
            val listState = rememberSaveable(activeTabKey, gridMode, saver = androidx.compose.foundation.lazy.LazyListState.Saver) {
                androidx.compose.foundation.lazy.LazyListState()
            }
            LaunchedEffect(scrollToTopTick) {
                if (scrollToTopTick > 0) {
                    runCatching { listState.animateScrollToItem(0) }
                }
            }
            val libDockPad = LocalBottomDockInset.current + CadenceTheme.spacing.bottomBreathingRoom
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 2.dp, bottom = libDockPad)
            ) {
                when (activeTabKey) {
                    "playlists" -> {
                        item(key = "pl_create_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = OshoSpacing.ScreenGutter),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${customPlaylists.size} Custom Playlists",
                                    color = OshoColors.TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                OshoActionPill(
                                    label = "New Playlist",
                                    icon = Icons.Default.Add,
                                    filled = true,
                                    onClick = { showCreatePlaylistSheet = true }
                                )
                            }
                        }
                        if (customPlaylists.isEmpty()) {
                            item(key = "empty_playlists") {
                                OshoEmptyState(
                                    icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                    title = "No custom playlists yet",
                                    subtitle = "Bundle favorite discourses, book chapters & podcasts into personal playlists.",
                                    actionLabel = "Create First Playlist",
                                    onActionClick = { showCreatePlaylistSheet = true }
                                )
                            }
                        } else {
                            items(
                                filteredPlaylists,
                                key = { "pl_${it.playlistId}" },
                                contentType = { "library_playlist" }
                            ) { pl ->
                                val isPlActive = activeSeriesSlug == "playlist:${pl.playlistId}"
                                LibraryPlaylistRow(
                                    playlist = pl,
                                    tracks = tracksByPlaylist[pl.playlistId].orEmpty(),
                                    isPinned = pinnedItemKeys.contains("pl:${pl.playlistId}"),
                                    isCurrent = isPlActive,
                                    isPlaying = isPlActive && isPlayerPlaying,
                                    onOpen = { onOpenPlaylist(pl.playlistId) },
                                    onLongPress = { managePlaylistTarget = pl },
                                    onPlay = {
                                        if (isPlActive) onTogglePlayPause() else onPlayPlaylist(pl.playlistId, false)
                                    }
                                )
                            }
                        }
                    }

                    "all" -> {
                        // Rule of One: Compact Smart Collections (Zero duplicate hero cards or 19-row unfinished dumps)
                        val resumePick = activeProgress.firstOrNull { it.episodeSlug != activeEpisodeSlug }
                            ?: activeProgress.firstOrNull()
                        val listenLaterList = tracksByPlaylist[com.oshostream.app.data.local.LISTEN_LATER_PLAYLIST_ID].orEmpty()
                        val showSmartBlock = resumePick != null || listenLaterList.isNotEmpty() || bookmarks.isNotEmpty() || downloads.isNotEmpty() || downloadProgressMap.isNotEmpty()
                        if (showSmartBlock) {
                            item(key = "all_smart_folders") {
                                val smartTiles = buildList<@Composable (Modifier) -> Unit> {
                                    if (listenLaterList.isNotEmpty()) {
                                        add { mod ->
                                            CompactSmartTile(
                                                title = "Listen Later",
                                                subtitle = "${listenLaterList.size} saved",
                                                icon = Icons.Default.Bookmark,
                                                accentBg = Color(0xFF1F3347),
                                                onClick = { onOpenPlaylist(com.oshostream.app.data.local.LISTEN_LATER_PLAYLIST_ID) },
                                                modifier = mod
                                            )
                                        }
                                    }
                                    if (resumePick != null) {
                                        val isResumeCurrent = resumePick.episodeSlug == activeEpisodeSlug
                                        val remText = formatRemaining(resumePick.positionMs, resumePick.durationMs)
                                        val resumeSub = if (!isResumeCurrent && remText.isNotBlank()) remText else "${activeProgress.size} active"
                                        add { mod ->
                                            CompactSmartTile(
                                                title = "Continue",
                                                subtitle = resumeSub,
                                                icon = Icons.Default.History,
                                                accentBg = Color(0xFF1F3A3D),
                                                isCurrent = isResumeCurrent,
                                                onClick = { onSelectTabKey("progress") },
                                                onQuickAction = {
                                                    if (isResumeCurrent) onTogglePlayPause() else onResumeProgress(resumePick)
                                                },
                                                modifier = mod
                                            )
                                        }
                                    }
                                    if (bookmarks.isNotEmpty()) {
                                        add { mod ->
                                            CompactSmartTile(
                                                title = "Moments",
                                                subtitle = "${bookmarks.size} saved",
                                                icon = Icons.Default.Bookmark,
                                                accentBg = Color(0xFF2B2444),
                                                onClick = { onSelectTabKey("moments") },
                                                modifier = mod
                                            )
                                        }
                                    }
                                    if (downloads.isNotEmpty() || downloadProgressMap.isNotEmpty()) {
                                        val dlSub = if (downloadProgressMap.isNotEmpty()) {
                                            "${downloadProgressMap.size} active"
                                        } else {
                                            "${downloads.size} • %.0f MB".format(downloadsTotalMb)
                                        }
                                        add { mod ->
                                            CompactSmartTile(
                                                title = "Downloads",
                                                subtitle = dlSub,
                                                icon = Icons.Default.DownloadDone,
                                                accentBg = Color(0xFF1A3A2B),
                                                onClick = { onSelectTabKey("downloads") },
                                                modifier = mod
                                            )
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val smartCols = libraryWindowMetrics.gridColumns.coerceAtMost(4)
                                    smartTiles.chunked(smartCols).forEach { rowTiles ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            rowTiles.forEach { renderTile ->
                                                renderTile(Modifier.weight(1f))
                                            }
                                            repeat(smartCols - rowTiles.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val allTabPlaylists = filteredPlaylists.filterNot {
                            it.playlistId == com.oshostream.app.data.local.LISTEN_LATER_PLAYLIST_ID
                        }
                        if (allTabPlaylists.isNotEmpty()) {
                            item(key = "hdr_all_playlists") {
                                OshoSectionHeader(
                                    title = "Playlists (${allTabPlaylists.size})",
                                    actionLabel = if (allTabPlaylists.size > 4) "See all" else "+ New",
                                    onActionClick = {
                                        if (allTabPlaylists.size > 4) onSelectTabKey("playlists")
                                        else showCreatePlaylistSheet = true
                                    }
                                )
                            }
                            items(
                                allTabPlaylists.take(4),
                                key = { "all_pl_${it.playlistId}" },
                                contentType = { "library_playlist" }
                            ) { pl ->
                                val isPlActive = activeSeriesSlug == "playlist:${pl.playlistId}"
                                LibraryPlaylistRow(
                                    playlist = pl,
                                    tracks = tracksByPlaylist[pl.playlistId].orEmpty(),
                                    isPinned = pinnedItemKeys.contains("pl:${pl.playlistId}"),
                                    isCurrent = isPlActive,
                                    isPlaying = isPlActive && isPlayerPlaying,
                                    onOpen = { onOpenPlaylist(pl.playlistId) },
                                    onLongPress = { managePlaylistTarget = pl },
                                    onPlay = {
                                        if (isPlActive) onTogglePlayPause() else onPlayPlaylist(pl.playlistId, false)
                                    }
                                )
                            }
                        }

                        val allTabChannels = unifiedCollection.filter { it.followedChannel != null }
                        val allTabBooks = unifiedCollection.filter {
                            it.followedChannel == null &&
                                (it.slug.startsWith("yts:") || it.slug.startsWith("audiobook:") || it.title.contains("audiobook", ignoreCase = true))
                        }
                        val allTabSeries = unifiedCollection.filter {
                            it.followedChannel == null &&
                                !(it.slug.startsWith("yts:") || it.slug.startsWith("audiobook:") || it.title.contains("audiobook", ignoreCase = true))
                        }

                        if (allTabChannels.isNotEmpty()) {
                            item(key = "hdr_all_channels") {
                                OshoSectionHeader(
                                    title = "Followed Channels",
                                    actionLabel = if (allTabChannels.size > 4) "See all" else null,
                                    onActionClick = {
                                        savedChannelMode = "channels"
                                        onSelectTabKey("saved")
                                    }
                                )
                            }
                            item(key = "all_channels_strip") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = OshoSpacing.ScreenGutter),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(allTabChannels, key = { "ch_strip_${it.slug}" }) { entry ->
                                        Column(
                                            modifier = Modifier
                                                .width(76.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .combinedClickable(
                                                    onClick = { onOpenSeries(entry.series) },
                                                    onLongClick = { contextCollectionEntry = entry }
                                                )
                                                .padding(vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .clip(CircleShape)
                                                    .background(OshoColors.SurfaceCardL1)
                                            ) {
                                                DiscourseArtwork(
                                                    imageUrl = entry.imageUrl,
                                                    sourceType = entry.sourceType,
                                                    fallbackTitle = entry.title,
                                                    modifier = Modifier.fillMaxSize(),
                                                    cornerRadius = 180
                                                )
                                            }
                                            Text(
                                                text = entry.title,
                                                color = OshoColors.TextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                lineHeight = 15.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (allTabBooks.isNotEmpty()) {
                            item(key = "hdr_all_books") {
                                OshoSectionHeader(
                                    title = "Saved Books (${allTabBooks.size})",
                                    actionLabel = if (allTabBooks.size > 4) "See all" else null,
                                    onActionClick = {
                                        savedChannelMode = "books"
                                        onSelectTabKey("saved")
                                    }
                                )
                            }
                            item(key = "all_books_strip") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = OshoSpacing.ScreenGutter),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(allTabBooks, key = { "book_strip_${it.slug}" }) { entry ->
                                        Column(
                                            modifier = Modifier
                                                .width(114.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .combinedClickable(
                                                    onClick = { onOpenSeries(entry.series) },
                                                    onLongClick = { contextCollectionEntry = entry }
                                                ),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            DiscourseArtwork(
                                                imageUrl = entry.imageUrl,
                                                sourceType = entry.sourceType,
                                                fallbackTitle = entry.title,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(2f / 3f),
                                                cornerRadius = 8
                                            )
                                            Text(
                                                text = DisplayMetaFormatter.sanitizeTitle(entry.title),
                                                color = OshoColors.TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 16.sp
                                            )
                                            Text(
                                                text = entry.subtitle,
                                                color = OshoColors.TextSecondary,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (allTabSeries.isNotEmpty()) {
                            item(key = "hdr_all_series") {
                                OshoSectionHeader(
                                    title = "Saved Series & Shows (${allTabSeries.size})",
                                    actionLabel = if (allTabSeries.size > 4) "See all" else null,
                                    onActionClick = {
                                        savedChannelMode = "series"
                                        onSelectTabKey("saved")
                                    }
                                )
                            }
                            if (gridMode) {
                                item(key = "all_collection_grid") {
                                    UnifiedCollectionGrid(
                                        entries = allTabSeries,
                                        pinnedItemKeys = pinnedItemKeys,
                                        activeEpisodeSlug = activeEpisodeSlug,
                                        activeSeriesSlug = activeSeriesSlug,
                                        isPlayerPlaying = isPlayerPlaying,
                                        onOpen = { onOpenSeries(it.series) },
                                        onPlayToggle = { entry ->
                                            if (isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)) onTogglePlayPause()
                                            else onPlaySeriesDirect(entry.series)
                                        },
                                        onLongPress = { contextCollectionEntry = it }
                                    )
                                }
                            } else {
                                items(allTabSeries, key = { "col_${it.slug}" }) { entry ->
                                    val isItemActive = isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)
                                    UnifiedCollectionRow(
                                        entry = entry,
                                        isCurrent = isItemActive,
                                        isPlaying = isItemActive && isPlayerPlaying,
                                        isPinned = pinnedItemKeys.contains(entry.slug),
                                        onOpen = { onOpenSeries(entry.series) },
                                        onPlayToggle = {
                                            if (isItemActive) onTogglePlayPause() else onPlaySeriesDirect(entry.series)
                                        },
                                        onLongPress = { contextCollectionEntry = entry }
                                    )
                                }
                            }
                        }

                        val hasNoVisibleAllContent = allTabPlaylists.isEmpty() && unifiedCollection.isEmpty() && !showSmartBlock
                        if (hasNoVisibleAllContent && q.isNotBlank()) {
                            item(key = "empty_all_search") {
                                OshoEmptyState(
                                    icon = Icons.Default.Search,
                                    title = "No matching items",
                                    subtitle = "Try another keyword or clear your Library filter."
                                )
                            }
                        } else if (hasNoVisibleAllContent && customPlaylists.isEmpty() && activeProgress.isEmpty() && downloads.isEmpty() && bookmarks.isEmpty()) {
                            item(key = "empty_all_library") {
                                OshoSurfaceCard(
                                    modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter, vertical = 6.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(CircleShape)
                                                .background(OshoColors.SurfaceElevatedL2),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                                        }
                                        Text(
                                            text = "Build Your Listening Library",
                                            color = Color.White,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Create playlists, follow channels & podcasts, or save books to listen anytime.",
                                            color = OshoColors.TextSecondary,
                                            fontSize = 13.sp,
                                            lineHeight = 18.sp,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OshoPrimaryButton(
                                                label = "New Playlist",
                                                leadingIcon = Icons.Default.Add,
                                                onClick = { showCreatePlaylistSheet = true },
                                                modifier = Modifier.weight(1f).height(44.dp)
                                            )
                                            OshoActionPill(
                                                label = "Add Podcast",
                                                icon = Icons.Default.Podcasts,
                                                filled = false,
                                                onClick = { showRssGlobalSheet = true },
                                                modifier = Modifier.height(44.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "progress" -> {
                        item(key = "progress_mode_strip") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = OshoSpacing.ScreenGutter),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OshoFilterChipRow(
                                    items = listOf(
                                        "active" to "Resume (${activeProgress.size})",
                                        "finished" to "Finished (${completedProgress.size})",
                                        "earlier" to "Earlier (${staleProgress.size})"
                                    ),
                                    selectedKey = activeHistoryMode,
                                    onSelect = { historySubMode = it },
                                    tintedSecondary = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (activeHistoryMode == "earlier" && staleProgress.isNotEmpty()) {
                                    Text(
                                        text = "Clean",
                                        color = OshoColors.DestructiveCoral,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onArchiveStaleProgress() }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        val displayed = when (activeHistoryMode) {
                            "finished" -> completedProgress
                            "earlier" -> staleProgress
                            else -> activeProgress
                        }
                        if (displayed.isNotEmpty()) {
                            inProgressLibraryItems(
                                items = displayed,
                                keyPrefix = "prog_$activeHistoryMode",
                                historyMode = activeHistoryMode == "finished",
                                activeEpisodeSlug = activeEpisodeSlug,
                                isPlayerPlaying = isPlayerPlaying,
                                playbackTicks = playbackTicks,
                                onAddToQueueNext = onAddToQueueNext,
                                onTogglePlayPause = onTogglePlayPause,
                                onResumeProgress = onResumeProgress,
                                onMarkProgressCompleted = onMarkProgressCompleted,
                                onRemoveProgress = onRemoveProgress,
                                onOpenSeries = onOpenSeries
                            )
                        } else {
                            item(key = "empty_inprog") {
                                OshoEmptyState(
                                    icon = if (activeHistoryMode == "finished") Icons.Default.History else Icons.Default.PlayArrow,
                                    title = when (activeHistoryMode) {
                                        "finished" -> "No finished talks yet"
                                        "earlier" -> "No older unfinished talks"
                                        else -> "Nothing to resume"
                                    },
                                    subtitle = when (activeHistoryMode) {
                                        "finished" -> "Talks, books, and podcasts you finish appear here cleanly."
                                        "earlier" -> "Older incomplete taps stay tucked away here instead of crowding your Library."
                                        else -> "Recent talks paused mid-way appear here so you can pick right back up."
                                    }
                                )
                            }
                        }
                    }

                    "saved" -> {
                        val booksList = filteredSaved.filter {
                            it.seriesSlug.startsWith("yts:") ||
                                it.seriesSlug.startsWith("audiobook:") ||
                                it.title.contains("audiobook", ignoreCase = true)
                        }
                        val seriesAndShowsList = filteredSaved.filterNot { it in booksList }
                        item(key = "saved_sub_filters") {
                            OshoFilterChipRow(
                                items = listOf(
                                    "all" to "All (${unifiedCollection.size})",
                                    "channels" to "Channels (${followedChannels.size})",
                                    "series" to "Series & Shows (${seriesAndShowsList.size})",
                                    "books" to "Books (${booksList.size})"
                                ),
                                selectedKey = savedChannelMode,
                                onSelect = { savedChannelMode = it },
                                tintedSecondary = true
                            )
                        }
                        if (savedChannelMode == "all") {
                            if (unifiedCollection.isNotEmpty()) {
                                if (gridMode) {
                                    item(key = "saved_all_grid") {
                                        UnifiedCollectionGrid(
                                            entries = unifiedCollection,
                                            pinnedItemKeys = pinnedItemKeys,
                                            activeEpisodeSlug = activeEpisodeSlug,
                                            activeSeriesSlug = activeSeriesSlug,
                                            isPlayerPlaying = isPlayerPlaying,
                                            onOpen = { onOpenSeries(it.series) },
                                            onPlayToggle = { entry ->
                                                if (isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)) onTogglePlayPause()
                                                else onPlaySeriesDirect(entry.series)
                                            },
                                            onLongPress = { contextCollectionEntry = it }
                                        )
                                    }
                                } else {
                                    items(unifiedCollection, key = { "saved_all_${it.slug}" }) { entry ->
                                        val isItemActive = isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)
                                        UnifiedCollectionRow(
                                            entry = entry,
                                            isCurrent = isItemActive,
                                            isPlaying = isItemActive && isPlayerPlaying,
                                            isPinned = pinnedItemKeys.contains(entry.slug),
                                            onOpen = { onOpenSeries(entry.series) },
                                            onPlayToggle = {
                                                if (isItemActive) onTogglePlayPause() else onPlaySeriesDirect(entry.series)
                                            },
                                            onLongPress = { contextCollectionEntry = entry }
                                        )
                                    }
                                }
                            } else {
                                item(key = "empty_saved_all") {
                                    OshoEmptyState(
                                        icon = Icons.Default.Bookmark,
                                        title = "No shows or books saved yet",
                                        subtitle = "Follow thinkers & podcasts or save books and discourse series to keep them here."
                                    )
                                }
                            }
                        } else if (savedChannelMode == "books" || savedChannelMode == "series" || savedChannelMode == "shows") {
                        val subTarget = if (savedChannelMode == "books") booksList else seriesAndShowsList
                        if (subTarget.isNotEmpty()) {
                            val entries = subTarget.map { s ->
                                val src = sourceFromSlug(s.seriesSlug, "")
                                val seriesObj = DiscourseSeries(
                                    slug = s.seriesSlug,
                                    title = s.title,
                                    language = s.language,
                                    episodeCount = s.episodeCount,
                                    imageUrl = s.imageUrl,
                                    sourceType = src
                                )
                                LibraryCollectionEntry(
                                    slug = s.seriesSlug,
                                    title = s.title,
                                    subtitle = formatSavedMeta(s, src),
                                    imageUrl = s.imageUrl,
                                    sourceType = src,
                                    addedAt = s.savedAt,
                                    weight = s.episodeCount,
                                    series = seriesObj
                                )
                            }
                            if (gridMode) {
                                item(key = "saved_grid") {
                                    UnifiedCollectionGrid(
                                        entries = entries,
                                        pinnedItemKeys = pinnedItemKeys,
                                        activeEpisodeSlug = activeEpisodeSlug,
                                        activeSeriesSlug = activeSeriesSlug,
                                        isPlayerPlaying = isPlayerPlaying,
                                        onOpen = { onOpenSeries(it.series) },
                                        onPlayToggle = { entry ->
                                            if (isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)) onTogglePlayPause()
                                            else onPlaySeriesDirect(entry.series)
                                        },
                                        onLongPress = { contextCollectionEntry = it }
                                    )
                                }
                            } else {
                                items(entries, key = { "saved_${it.slug}" }) { entry ->
                                    val isSavedActive = isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = OshoSpacing.ScreenGutter)
                                            .combinedClickable(
                                                onClick = { onOpenSeries(entry.series) },
                                                onLongClick = { contextCollectionEntry = entry }
                                            )
                                    ) {
                                        OshoUnifiedMediaRow(
                                            title = entry.title,
                                            subtitle = entry.subtitle,
                                            imageUrl = entry.imageUrl,
                                            sourceType = entry.sourceType,
                                            isCurrent = isSavedActive,
                                            isPlaying = isSavedActive && isPlayerPlaying,
                                            badgeLabel = if (entry.sourceType == ContentSource.YOUTUBE_VIDEO || entry.slug.startsWith("yts:")) "BOOK" else null,
                                            onClick = { onOpenSeries(entry.series) },
                                            trailingContent = {
                                                OshoPlayCircleButton(
                                                    isPlaying = isSavedActive && isPlayerPlaying,
                                                    isCurrent = isSavedActive,
                                                    onClick = {
                                                        if (isSavedActive) onTogglePlayPause() else onPlaySeriesDirect(entry.series)
                                                    }
                                                )
                                                CadenceOverflowButton(
                                                    itemTitle = entry.title,
                                                    onClick = { contextCollectionEntry = entry }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        } else {
                            item(key = "empty_saved") {
                                OshoEmptyState(
                                    icon = Icons.Default.Bookmark,
                                    title = "No saved shows or books",
                                    subtitle = "Tap Follow on any show, audiobook, or discourse series to keep it in your library."
                                )
                            }
                        }
                        } else {
                        if (filteredChannels.isNotEmpty()) {
                            val chEntries = filteredChannels.map { ch ->
                                val chSlug = if (ch.channelId.startsWith("rss:")) ch.channelId else "ytch:${ch.channelId}"
                                val chSeries = DiscourseSeries(
                                    slug = chSlug,
                                    title = ch.channelName,
                                    language = if (ch.channelId.startsWith("rss:")) "Podcast RSS" else "channel",
                                    episodeCount = 0,
                                    imageUrl = ch.avatarUrl,
                                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                                    channelId = ch.channelId,
                                    channelName = ch.channelName
                                )
                                LibraryCollectionEntry(
                                    slug = chSeries.slug,
                                    title = ch.channelName,
                                    subtitle = if (ch.channelId.startsWith("rss:")) "Podcast RSS" else "Podcast & Channel",
                                    imageUrl = ch.avatarUrl,
                                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                                    addedAt = ch.followedAt,
                                    weight = 1000,
                                    series = chSeries,
                                    followedChannel = ch
                                )
                            }
                            if (gridMode) {
                                item(key = "channels_grid") {
                                    UnifiedCollectionGrid(
                                        entries = chEntries,
                                        pinnedItemKeys = pinnedItemKeys,
                                        activeEpisodeSlug = activeEpisodeSlug,
                                        activeSeriesSlug = activeSeriesSlug,
                                        isPlayerPlaying = isPlayerPlaying,
                                        onOpen = { onOpenSeries(it.series) },
                                        onPlayToggle = { entry ->
                                            if (isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)) onTogglePlayPause()
                                            else onPlaySeriesDirect(entry.series)
                                        },
                                        onLongPress = { contextCollectionEntry = it }
                                    )
                                }
                            } else {
                                items(chEntries, key = { "ch_row_${it.slug}" }) { entry ->
                                    val ch = entry.followedChannel!!
                                    val isChActive = isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = OshoSpacing.ScreenGutter)
                                            .combinedClickable(
                                                onClick = { onOpenSeries(entry.series) },
                                                onLongClick = { contextCollectionEntry = entry }
                                            ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            OshoPodcastChannelCard(
                                                name = ch.channelName,
                                                subtitle = "Podcast & Channel",
                                                avatarUrl = ch.avatarUrl,
                                                isFollowed = true,
                                                verticalLayout = false,
                                                onOpen = { onOpenSeries(entry.series) },
                                                onToggleFollow = { unfollowCandidate = ch }
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        OshoPlayCircleButton(
                                            isPlaying = isChActive && isPlayerPlaying,
                                            isCurrent = isChActive,
                                            onClick = {
                                                if (isChActive) onTogglePlayPause() else onPlaySeriesDirect(entry.series)
                                            }
                                        )
                                    }
                                }
                            }
                        } else {
                            item(key = "empty_channels") {
                                OshoEmptyState(
                                    icon = Icons.Default.Podcasts,
                                    title = "No followed channels yet",
                                    subtitle = "Follow any channel in Home or Search, or add an RSS feed, to keep your podcasts here."
                                )
                            }
                        }
                        }
                    }

                    "downloads" -> {
                        if (downloads.isNotEmpty()) {
                            item(key = "dl_actions_bar") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = OshoSpacing.ScreenGutter),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OshoActionPill(
                                        label = "Play Offline",
                                        icon = Icons.Default.PlayArrow,
                                        filled = true,
                                        onClick = { onPlayOfflineAll(false) }
                                    )
                                    OshoActionPill(
                                        label = "Shuffle",
                                        icon = Icons.Default.Shuffle,
                                        filled = false,
                                        onClick = { onPlayOfflineAll(true) }
                                    )
                                    if (completedDownloadCount > 0) {
                                        OshoActionPill(
                                            label = "Clean ($completedDownloadCount)",
                                            icon = Icons.Default.CleaningServices,
                                            filled = false,
                                            onClick = onCleanupCompletedDownloads
                                        )
                                    }
                                }
                            }
                        }

                        if (downloadProgressMap.isNotEmpty()) {
                            item(key = "active_dl_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = OshoSpacing.ScreenGutter),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "ACTIVE DOWNLOADS (${downloadProgressMap.size})",
                                        style = OshoTypography.microBadge,
                                        color = OshoColors.TextSecondary
                                    )
                                    Text(
                                        text = "Cancel All",
                                        color = OshoColors.DestructiveCoral,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onCancelAllDownloads() }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            items(downloadProgressMap.entries.toList(), key = { "active_dl_${it.key}" }) { (slug, pct) ->
                                val titleHint = continueListening.firstOrNull { it.episodeSlug == slug }?.episodeTitle
                                    ?: slug.removePrefix("ytv:").replace("-", " ")
                                val dlShape = RoundedCornerShape(OshoRadius.Card)
                                Surface(
                                    color = OshoColors.AccentGlowSoft,
                                    shape = dlShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = OshoSpacing.ScreenGutter)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            progress = { pct.coerceIn(0.05f, 1f) },
                                            modifier = Modifier.size(22.dp),
                                            color = OshoColors.AccentGlow,
                                            trackColor = Color.White.copy(alpha = 0.14f),
                                            strokeWidth = 2.5.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(titleHint, style = OshoTypography.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "Downloading ${(pct * 100).toInt()}%",
                                                style = OshoTypography.meta.merge(OshoTypography.tabular),
                                                color = OshoColors.AccentGlow
                                            )
                                        }
                                        CadenceIconButton(
                                            icon = Icons.Default.Stop,
                                            contentDescription = "Stop download $titleHint",
                                            onClick = { stopActiveDownloadSlug = slug },
                                            tint = OshoColors.DestructiveCoral,
                                            iconSize = 18.dp
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredDownloads.isEmpty() && downloadProgressMap.isEmpty()) {
                            item(key = "empty_downloads") {
                                OshoEmptyState(
                                    icon = Icons.Default.DownloadDone,
                                    title = "No offline downloads yet",
                                    subtitle = "Download talks, audiobooks, or podcast episodes to listen cleanly without internet."
                                )
                            }
                        }

                        groupedDownloads.forEach { (seriesKey, eps) ->
                            val firstDl = eps.first()
                            val seriesTitle = firstDl.seriesTitle.ifBlank { seriesKey }
                            val isExpanded = expandedSeriesGroups[seriesKey] ?: true
                            val groupMb = eps.sumOf { it.fileSizeBytes } / (1024f * 1024f)
                            val groupSrc = sourceFromSlug(firstDl.seriesSlug, firstDl.audioUrl)

                            item(key = "dl_grp_$seriesKey") {
                                val grpShape = RoundedCornerShape(OshoRadius.Card)
                                Surface(
                                    color = OshoColors.SurfaceCardL1,
                                    shape = grpShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = OshoSpacing.ScreenGutter)
                                        .clip(grpShape)
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { expandedSeriesGroups[seriesKey] = !isExpanded }
                                                .padding(horizontal = 12.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            DiscourseArtwork(
                                                imageUrl = firstDl.imageUrl,
                                                sourceType = groupSrc,
                                                fallbackTitle = seriesTitle,
                                                modifier = Modifier.size(48.dp),
                                                cornerRadius = 8
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            val sourceTag = when {
                                                firstDl.seriesSlug.startsWith("rss:") -> "Podcast RSS"
                                                groupSrc == ContentSource.YOUTUBE_CHANNEL -> "Channel"
                                                groupSrc == ContentSource.YOUTUBE_PLAYLIST -> "Book/Series"
                                                groupSrc == ContentSource.YOUTUBE_VIDEO -> "Talk"
                                                else -> "Discourse"
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(seriesTitle, style = OshoTypography.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "$sourceTag • ${eps.size} offline • %.1f MB".format(groupMb),
                                                    style = OshoTypography.meta.merge(OshoTypography.tabular),
                                                    color = OshoColors.AccentGlow
                                                )
                                            }
                                            IconButton(
                                                onClick = { deleteGroupCandidate = seriesTitle to eps.map { it.episodeSlug } },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Default.DeleteSweep, contentDescription = "Remove folder offline", tint = OshoColors.TextSecondary, modifier = Modifier.size(19.dp))
                                            }
                                            Icon(
                                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = null,
                                                tint = OshoColors.TextSecondary
                                            )
                                        }

                                        if (isExpanded) {
                                            eps.forEach { dl ->
                                                val mb = "%.1f MB".format(dl.fileSizeBytes / (1024f * 1024f))
                                                val dlSrc = sourceFromSlug(dl.episodeSlug, dl.audioUrl)
                                                val isDlCurrent = dl.episodeSlug == activeEpisodeSlug
                                                val dlEpisode = DiscourseEpisode(
                                                    slug = dl.episodeSlug,
                                                    seriesSlug = dl.seriesSlug,
                                                    seriesTitle = dl.seriesTitle,
                                                    title = dl.episodeTitle,
                                                    index = 1,
                                                    durationText = "",
                                                    durationMs = dl.durationMs,
                                                    audioUrl = dl.audioUrl,
                                                    imageUrl = dl.imageUrl,
                                                    sourceType = dlSrc
                                                )
                                                HorizontalDivider(color = OshoColors.DividerHairline, modifier = Modifier.padding(horizontal = 12.dp))
                                                OshoSwipeToQueueBox(
                                                    onAddToQueue = { onAddToQueueNext(dlEpisode) },
                                                    swipeContainerColor = OshoColors.SurfaceCardL1
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(if (isDlCurrent) OshoColors.SurfaceElevatedL2 else OshoColors.SurfaceCardL1)
                                                            .clickable {
                                                                if (isDlCurrent) onTogglePlayPause() else onPlayDownload(dlEpisode)
                                                            }
                                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                    Box(modifier = Modifier.size(40.dp)) {
                                                        DiscourseArtwork(
                                                            imageUrl = dl.imageUrl,
                                                            sourceType = dlSrc,
                                                            fallbackTitle = dl.episodeTitle,
                                                            modifier = Modifier.size(40.dp),
                                                            cornerRadius = 8
                                                        )
                                                        if (isDlCurrent) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .matchParentSize()
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .background(Color(0x99070A0F)),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                AnimatedEqualizerBars(isPlaying = isPlayerPlaying, color = OshoColors.AccentGlow)
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            DisplayMetaFormatter.sanitizeTitle(dl.episodeTitle),
                                                            color = if (isDlCurrent) OshoColors.AccentGlow else OshoColors.TextPrimary,
                                                            fontWeight = FontWeight.Medium,
                                                            fontSize = 13.5.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(mb, style = OshoTypography.meta.merge(OshoTypography.tabular))
                                                    }
                                                    IconButton(onClick = { onDeleteDownload(dl.episodeSlug) }, modifier = Modifier.size(48.dp)) {
                                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = OshoColors.TextSecondary, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "moments" -> {
                        if (bookmarks.isNotEmpty()) {
                            item(key = "bm_sub_filters") {
                                OshoFilterChipRow(
                                    items = listOf(
                                        "all" to "All (${bookmarks.size})",
                                        "osho" to "Discourses",
                                        "audiobooks" to "Audiobooks",
                                        "podcasts" to "Podcasts"
                                    ),
                                    selectedKey = bookmarkSubFilter,
                                    onSelect = { bookmarkSubFilter = it },
                                    tintedSecondary = true
                                )
                            }
                        }
                        if (filteredBookmarks.isEmpty()) {
                            item(key = "empty_bookmarks") {
                                OshoEmptyState(
                                    icon = Icons.Default.Bookmark,
                                    title = "No wisdom bookmarks yet",
                                    subtitle = "Tap Bookmark inside Now Playing or Focus Mode to capture meaningful insights with exact timestamps."
                                )
                            }
                        }
                        items(
                            filteredBookmarks,
                            key = { "bm_${it.id}" },
                            contentType = { "library_bookmark" }
                        ) { bm ->
                            val bmShape = RoundedCornerShape(OshoRadius.Card)
                            val isBmCurrent = bm.episodeSlug == activeEpisodeSlug
                            Surface(
                                color = if (isBmCurrent) OshoColors.SurfaceElevatedL2 else OshoColors.SurfaceCardL1,
                                shape = bmShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = OshoSpacing.ScreenGutter)
                                    .clip(bmShape)
                                    .clickable { onPlayBookmark(bm) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(OshoSpacing.CardPad)
                                        .height(IntrinsicSize.Min)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(OshoColors.AccentGlow)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.note, style = OshoTypography.body, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "${bm.episodeTitle} • ${bm.seriesTitle}",
                                            style = OshoTypography.meta,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = OshoColors.AccentGlowSoft,
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 64.dp)
                                                    .height(28.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    if (isBmCurrent) {
                                                        AnimatedEqualizerBars(isPlaying = isPlayerPlaying, color = OshoColors.AccentGlow)
                                                    } else {
                                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = OshoColors.AccentGlow, modifier = Modifier.size(14.dp))
                                                    }
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        formatDuration(bm.timestampMs),
                                                        color = OshoColors.AccentGlow,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        style = OshoTypography.tabular
                                                    )
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                IconButton(
                                                    onClick = { editingBookmark = bm },
                                                    modifier = Modifier.size(48.dp)
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit Note", tint = OshoColors.TextSecondary, modifier = Modifier.size(17.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString("\"${bm.note}\" — ${bm.episodeTitle} (${formatDuration(bm.timestampMs)})"))
                                                    },
                                                    modifier = Modifier.size(48.dp)
                                                ) {
                                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = OshoColors.TextSecondary, modifier = Modifier.size(17.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        if (onShareBookmarkQuote != null) {
                                                            onShareBookmarkQuote(bm)
                                                        } else {
                                                            QuoteCardSharer.shareQuoteImage(context, bm.note, bm.episodeTitle, bm.seriesTitle)
                                                        }
                                                    },
                                                    modifier = Modifier.size(48.dp)
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = "Share Quote Card", tint = OshoColors.TextSecondary, modifier = Modifier.size(17.dp))
                                                }
                                                IconButton(
                                                    onClick = { onDeleteBookmark(bm.id) },
                                                    modifier = Modifier.size(48.dp)
                                                ) {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = OshoColors.TextSecondary, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        OshoStickyTopScrim(modifier = Modifier.align(Alignment.TopCenter))
        }
    }
    }

    // ─── Modals & Sheets ─────────────────────────────────────────────────────────────────────────────

    if (showSortSheet) {
        OshoBottomSheet(
            title = "Sort Library By",
            onDismiss = { showSortSheet = false }
        ) {
            LibrarySortMode.entries.forEach { mode ->
                OshoSheetOptionRow(
                    label = mode.fullLabel,
                    icon = Icons.Default.SwapVert,
                    isSelected = sortMode == mode,
                    onClick = {
                        onSelectSortKey(mode.key)
                        showSortSheet = false
                    }
                )
            }
            HorizontalDivider(color = OshoColors.DividerHairline, modifier = Modifier.padding(vertical = 4.dp))
            OshoSheetOptionRow(
                label = if (sortDescending) "Order: Reverse / Oldest / Z–A" else "Order: Default / Newest / A–Z",
                subtitle = "Tap to flip sort direction",
                icon = if (sortDescending) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                isSelected = sortDescending,
                onClick = {
                    sortDescending = !sortDescending
                    showSortSheet = false
                }
            )
        }
    }

    if (showInsightsSheet) {
        OshoBottomSheet(
            title = "Listening Insights & Storage",
            onDismiss = { showInsightsSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SanctuaryInsightsCard(
                    stats = stats,
                    offlineMb = downloadsTotalMb,
                    streamCacheMb = streamCacheMb,
                    trimmedSilenceMinutes = trimmedSilenceMinutes,
                    showManageButton = false,
                    onManageStorage = {
                        showInsightsSheet = false
                        showSettingsSheet = true
                    },
                    onClearCache = onClearStreamCache
                )
                // Taste & Genre DNA + Exploration Controls + Interactive Boost/Mute
                val dnaShape = RoundedCornerShape(OshoRadius.Card)
                val weightsById = remember(userGenreWeights) { userGenreWeights.associateBy { it.genreId } }
                val topDist = remember(genreDistribution) {
                    genreDistribution.entries
                        .sortedByDescending { it.value }
                        .take(6)
                }
                val tunableGenres = remember(topDist, userGenreWeights) {
                    val ids = (topDist.map { it.key } + userGenreWeights.map { it.genreId } + OshoGenreTaxonomy.ALL_L2_GENRES.take(8).map { it.id })
                        .distinct()
                        .take(10)
                    ids.mapNotNull { id -> OshoGenreTaxonomy.L2_BY_ID[id] }
                }
                Surface(
                    color = OshoColors.SurfaceCardL1,
                    shape = dnaShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = OshoSpacing.ScreenGutter)
                        .border(0.7.dp, OshoColors.DividerHairline, dnaShape)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("TASTE & GENRE DNA", style = OshoTypography.microBadge)
                        if (topDist.isNotEmpty()) {
                            topDist.forEach { (gId, frac) ->
                                val pct = (frac * 100f).toInt().coerceIn(1, 100)
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = OshoGenreTaxonomy.titleForGenreId(gId),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$pct%",
                                            color = OshoColors.TextSecondary,
                                            fontSize = 11.5.sp,
                                            style = OshoTypography.tabular
                                        )
                                    }
                                    OshoCapsuleProgress(
                                        progress = frac.coerceIn(0.05f, 1f),
                                        modifier = Modifier.fillMaxWidth().height(4.dp)
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Listen across discourses & podcasts to map your top spoken genres.",
                                color = OshoColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Text("EXPLORATION RATIO", style = OshoTypography.microBadge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("familiar" to "Familiar", "balanced" to "Balanced", "adventurous" to "Adventurous").forEach { (k, label) ->
                                val active = explorationMode == k
                                Surface(
                                    color = if (active) Color.White else OshoColors.SurfaceElevatedL2,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .clickable { onSetExplorationMode(k) }
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) OshoColors.CanvasObsidian else OshoColors.TextSecondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (tunableGenres.isNotEmpty()) {
                            Text("BOOST OR MUTE GENRES", style = OshoTypography.microBadge)
                            tunableGenres.forEach { g ->
                                val pref = weightsById[g.id]?.preferenceMode ?: "NORMAL"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = g.shortLabel,
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = if (pref == "BOOST") Color.White else OshoColors.SurfaceElevatedL2,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onSetGenrePreference(g.id, if (pref == "BOOST") "NORMAL" else "BOOST") }
                                    ) {
                                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Icon(Icons.Default.ThumbUp, contentDescription = "Boost", tint = if (pref == "BOOST") OshoColors.CanvasObsidian else OshoColors.TextSecondary, modifier = Modifier.size(11.dp))
                                            Text("Boost", color = if (pref == "BOOST") OshoColors.CanvasObsidian else OshoColors.TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Surface(
                                        color = if (pref == "MUTE") OshoColors.DestructiveCoral else OshoColors.SurfaceElevatedL2,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onSetGenrePreference(g.id, if (pref == "MUTE") "NORMAL" else "MUTE") }
                                    ) {
                                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "Mute", tint = if (pref == "MUTE") Color.White else OshoColors.TextSecondary, modifier = Modifier.size(11.dp))
                                            Text("Mute", color = if (pref == "MUTE") Color.White else OshoColors.TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                        if (routinePlaylists.isNotEmpty()) {
                            Text("DETECTED ROUTINES", style = OshoTypography.microBadge)
                            routinePlaylists.take(3).forEach { rt ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(OshoColors.SurfaceElevatedL2)
                                        .clickable {
                                            showInsightsSheet = false
                                            onResumeRoutinePlaylist(rt)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Schedule, contentDescription = null, tint = OshoColors.IceCyanTint, modifier = Modifier.size(15.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rt.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${rt.badge} • ${rt.leftOffLabel}", color = OshoColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                if (downloads.isNotEmpty()) {
                    val oshoAudioMb = remember(downloads) {
                        downloads.filter { !it.episodeSlug.startsWith("yt") }.sumOf { it.fileSizeBytes } / (1024f * 1024f)
                    }
                    val ytAudioMb = remember(downloads) {
                        downloads.filter { it.episodeSlug.startsWith("yt") }.sumOf { it.fileSizeBytes } / (1024f * 1024f)
                    }
                    val videoDownloadsCount = remember(downloads) {
                        downloads.count { !it.localVideoPath.isNullOrBlank() }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OshoSpacing.ScreenGutter),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("STORAGE BY SOURCE", style = OshoTypography.microBadge)
                        Text(
                            text = "Discourses: %.1f MB  •  Podcasts & Books: %.1f MB  •  Offline Videos: %d".format(
                                oshoAudioMb,
                                ytAudioMb,
                                videoDownloadsCount
                            ),
                            color = OshoColors.TextSecondary,
                            fontSize = 12.sp,
                            style = OshoTypography.tabular
                        )
                    }
                    val perSeriesStats = downloads.groupBy { it.seriesSlug.ifBlank { it.seriesTitle } }
                        .map { (_, list) ->
                            Triple(
                                list.first().seriesTitle,
                                list.sumOf { it.fileSizeBytes } / (1024f * 1024f),
                                list.map { it.episodeSlug }
                            )
                        }
                        .sortedByDescending { it.second }
                        .take(8)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OshoSpacing.ScreenGutter),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("OFFLINE STORAGE BY SERIES", style = OshoTypography.microBadge)
                        perSeriesStats.forEach { (title, mb, slugs) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$title (${slugs.size})",
                                    color = OshoColors.TextPrimary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "%.1f MB".format(mb),
                                    color = OshoColors.TextSecondary,
                                    fontSize = 12.sp,
                                    style = OshoTypography.tabular
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Clear",
                                    color = OshoColors.DestructiveCoral,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            showInsightsSheet = false
                                            deleteGroupCandidate = title to slugs
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                OshoSheetOptionRow(
                    label = "Export Notes & Progress Backup",
                    subtitle = "Save bookmarks & listening history as Markdown",
                    icon = Icons.Default.Share,
                    onClick = {
                        showInsightsSheet = false
                        onExportNotes()
                    }
                )
                OshoSheetOptionRow(
                    label = "Audio & Playback Settings",
                    icon = Icons.Default.Settings,
                    onClick = {
                        showInsightsSheet = false
                        showSettingsSheet = true
                    }
                )
            }
        }
    }

    contextCollectionEntry?.let { entry ->
        val isCh = entry.followedChannel != null
        val isPinned = pinnedItemKeys.contains(entry.slug)
        OshoBottomSheet(
            title = entry.title,
            subtitle = entry.subtitle,
            onDismiss = { contextCollectionEntry = null }
        ) {
            OshoSheetOptionRow(
                label = if (isPinned) "Unpin from Top" else "Pin to Top of Library",
                icon = Icons.Default.PushPin,
                isSelected = isPinned,
                onClick = {
                    onTogglePinItem(entry.slug, if (isCh) "channel" else "series")
                    contextCollectionEntry = null
                }
            )
            OshoSheetOptionRow(
                label = "Play / Resume",
                icon = Icons.Default.PlayArrow,
                onClick = {
                    onPlaySeriesDirect(entry.series)
                    contextCollectionEntry = null
                }
            )
            OshoSheetOptionRow(
                label = "Open Full Episode List",
                icon = Icons.Default.LibraryMusic,
                onClick = {
                    onOpenSeries(entry.series)
                    contextCollectionEntry = null
                }
            )
            OshoSheetOptionRow(
                label = "Download Next 5 Unplayed",
                icon = Icons.Outlined.DownloadForOffline,
                onClick = {
                    onDownloadNextForSeries(entry.series)
                    contextCollectionEntry = null
                }
            )
            OshoSheetOptionRow(
                label = if (isCh) "Share Channel" else "Share Series",
                icon = Icons.Default.Share,
                onClick = {
                    onShareSeries(entry.series)
                    contextCollectionEntry = null
                }
            )
            OshoSheetOptionRow(
                label = if (isCh) "Unfollow Channel" else "Unfollow Show",
                icon = Icons.Default.DeleteOutline,
                destructive = true,
                onClick = {
                    val target = entry
                    contextCollectionEntry = null
                    if (target.followedChannel != null) {
                        unfollowCandidate = target.followedChannel
                    } else {
                        onUnsaveSeries(target.series)
                    }
                }
            )
        }
    }

    editingBookmark?.let { bm ->
        var draft by remember(bm.id) { mutableStateOf(bm.note) }
        OshoBottomSheet(
            title = "Edit Wisdom Note",
            subtitle = "${bm.episodeTitle} • ${formatDuration(bm.timestampMs)}",
            onDismiss = { editingBookmark = null }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = OshoColors.SurfaceControlTint,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        textStyle = TextStyle(
                            color = OshoColors.TextPrimary,
                            fontSize = 15.sp,
                            lineHeight = 22.sp
                        ),
                        cursorBrush = SolidColor(OshoColors.AccentGlow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp, max = 180.dp)
                            .padding(14.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OshoActionPill(
                        label = "Share Card",
                        icon = Icons.Default.Share,
                        filled = false,
                        onClick = {
                            val cleanNote = draft.ifBlank { bm.note }
                            if (onShareBookmarkQuote != null) {
                                onShareBookmarkQuote(bm.copy(note = cleanNote))
                            } else {
                                val src = sourceFromSlug(bm.episodeSlug, "")
                                QuoteCardSharer.shareQuoteImage(
                                    context = context,
                                    quote = cleanNote,
                                    episodeTitle = bm.episodeTitle,
                                    seriesTitle = "${
                                        bm.seriesTitle.ifBlank {
                                            if (src == ContentSource.OSHO_WORLD) "Spoken Discourse" else "Spoken Insight"
                                        }
                                    } • ${formatDuration(bm.timestampMs)}",
                                    creatorName = bm.seriesTitle.ifBlank { "Cadence" }
                                )
                            }
                        }
                    )
                    OshoActionPill(
                        label = "Copy",
                        icon = Icons.Default.ContentCopy,
                        filled = false,
                        onClick = {
                            clipboard.setText(AnnotatedString("${bm.episodeTitle} (${formatDuration(bm.timestampMs)})\n\"${draft}\""))
                        }
                    )
                    OshoActionPill(
                        label = "Save",
                        icon = Icons.Default.Check,
                        onClick = {
                            onEditBookmarkNote(bm.id, draft)
                            editingBookmark = null
                        }
                    )
                }
            }
        }
    }

    unfollowCandidate?.let { ch ->
        OshoConfirmSheet(
            title = "Unfollow Channel?",
            message = "Remove ${ch.channelName} from your followed channels?",
            confirmLabel = "Unfollow",
            onConfirm = { onToggleFollowChannel(ch.channelId, ch.channelName, ch.avatarUrl) },
            onDismiss = { unfollowCandidate = null }
        )
    }

    stopActiveDownloadSlug?.let { slug ->
        OshoConfirmSheet(
            title = "Stop Download?",
            message = "Stop this active offline download now?",
            confirmLabel = "Stop Download",
            onConfirm = { onCancelDownload(slug) },
            onDismiss = { stopActiveDownloadSlug = null }
        )
    }

    deleteGroupCandidate?.let { (seriesTitle, slugs) ->
        OshoConfirmSheet(
            title = "Remove All Offline Files?",
            message = "Delete all ${slugs.size} downloaded files from \"$seriesTitle\"?",
            confirmLabel = "Delete All",
            onConfirm = { onDeleteSeriesDownloads(slugs) },
            onDismiss = { deleteGroupCandidate = null }
        )
    }

    if (showCreateMenuSheet) {
        OshoBottomSheet(
            title = "Add to Library",
            subtitle = "Create a playlist or follow a podcast",
            onDismiss = { showCreateMenuSheet = false }
        ) {
            OshoSheetOptionRow(
                label = "New Playlist",
                subtitle = "Group talks, books & episodes in one place",
                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                onClick = {
                    showCreateMenuSheet = false
                    showCreatePlaylistSheet = true
                }
            )
            OshoSheetOptionRow(
                label = "Add Podcast Link",
                subtitle = "Paste a podcast link or import your podcast list",
                icon = Icons.Default.Podcasts,
                onClick = {
                    showCreateMenuSheet = false
                    showRssGlobalSheet = true
                }
            )
        }
    }

    if (showCreatePlaylistSheet) {
        var plName by remember { mutableStateOf("") }
        var plDesc by remember { mutableStateOf("") }
        var starterMode by remember { mutableStateOf("empty") }
        OshoBottomSheet(
            title = "New Playlist",
            subtitle = "Name it — next you'll open the full playlist to add talks",
            onDismiss = { showCreatePlaylistSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = plName,
                    onValueChange = { plName = it },
                    label = { Text("Playlist name") },
                    placeholder = { Text("e.g. Morning Meditation", color = OshoColors.TextSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = OshoColors.TextPrimary,
                        unfocusedTextColor = OshoColors.TextPrimary,
                        focusedBorderColor = OshoColors.AccentGlow,
                        unfocusedBorderColor = OshoColors.DividerHairline,
                        focusedLabelColor = OshoColors.AccentGlow,
                        unfocusedLabelColor = OshoColors.TextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = plDesc,
                    onValueChange = { plDesc = it },
                    label = { Text("Short note (optional)") },
                    placeholder = { Text("What is this playlist for?", color = OshoColors.TextSecondary) },
                    singleLine = false,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = OshoColors.TextPrimary,
                        unfocusedTextColor = OshoColors.TextPrimary,
                        focusedBorderColor = OshoColors.AccentGlow,
                        unfocusedBorderColor = OshoColors.DividerHairline,
                        focusedLabelColor = OshoColors.AccentGlow,
                        unfocusedLabelColor = OshoColors.TextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("START WITH", style = OshoTypography.microBadge, color = OshoColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "empty" to "Empty",
                            "recent" to "Recent Talks",
                            "saved" to "Suggested"
                        ).forEach { (modeKey, modeLabel) ->
                            OshoSelectableChip(
                                label = modeLabel,
                                selected = starterMode == modeKey,
                                onClick = { starterMode = modeKey }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OshoPrimaryButton(
                        label = "Create Playlist",
                        leadingIcon = Icons.Default.Check,
                        enabled = plName.isNotBlank(),
                        onClick = {
                            if (plName.isNotBlank()) {
                                onCreatePlaylist(plName.trim(), plDesc.trim(), starterMode)
                                showCreatePlaylistSheet = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    )
                }
            }
        }
    }

    managePlaylistTarget?.let { pl ->
        var draft by remember(pl.playlistId) { mutableStateOf(pl.name) }
        var draftDesc by remember(pl.playlistId) { mutableStateOf(pl.description) }
        var showRenameFields by remember(pl.playlistId) { mutableStateOf(false) }
        val isPinned = pinnedItemKeys.contains("pl:${pl.playlistId}")
        OshoBottomSheet(
            title = pl.name,
            subtitle = "${tracksByPlaylist[pl.playlistId]?.size ?: 0} talks",
            onDismiss = { managePlaylistTarget = null }
        ) {
            if (showRenameFields) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("Playlist title") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = OshoColors.TextPrimary,
                            unfocusedTextColor = OshoColors.TextPrimary,
                            focusedBorderColor = OshoColors.AccentGlow,
                            unfocusedBorderColor = OshoColors.DividerHairline,
                            focusedLabelColor = OshoColors.AccentGlow,
                            unfocusedLabelColor = OshoColors.TextSecondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftDesc,
                        onValueChange = { draftDesc = it },
                        label = { Text("Description (optional)") },
                        singleLine = false,
                        maxLines = 3,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = OshoColors.TextPrimary,
                            unfocusedTextColor = OshoColors.TextPrimary,
                            focusedBorderColor = OshoColors.AccentGlow,
                            unfocusedBorderColor = OshoColors.DividerHairline,
                            focusedLabelColor = OshoColors.AccentGlow,
                            unfocusedLabelColor = OshoColors.TextSecondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OshoActionPill(
                        label = "Save Details",
                        icon = Icons.Default.Check,
                        enabled = draft.isNotBlank(),
                        onClick = {
                            if (draft.isNotBlank()) {
                                onUpdatePlaylistDetails(pl.playlistId, draft.trim(), draftDesc.trim())
                                managePlaylistTarget = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                OshoSheetOptionRow(
                    label = "Open Playlist",
                    icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                    onClick = {
                        managePlaylistTarget = null
                        onOpenPlaylist(pl.playlistId)
                    }
                )
                OshoSheetOptionRow(
                    label = "Edit Name & Description",
                    icon = Icons.Default.Edit,
                    onClick = { showRenameFields = true }
                )
                OshoSheetOptionRow(
                    label = "Share Playlist",
                    icon = Icons.Default.Share,
                    onClick = {
                        val tracks = allPlaylistTracks
                            .filter { it.playlistId == pl.playlistId }
                            .sortedBy { it.positionOrder }
                            .map { it.toDiscourseEpisode() }
                        onSharePlaylist(pl, tracks)
                        managePlaylistTarget = null
                    }
                )
                OshoSheetOptionRow(
                    label = "Download all",
                    icon = Icons.Outlined.DownloadForOffline,
                    onClick = {
                        onDownloadAllInPlaylist(pl.playlistId)
                        managePlaylistTarget = null
                    }
                )
                OshoSheetOptionRow(
                    label = if (isPinned) "Unpin from Top" else "Pin Playlist to Top",
                    icon = Icons.Default.PushPin,
                    isSelected = isPinned,
                    onClick = {
                        onTogglePinItem("pl:${pl.playlistId}", "playlist")
                        managePlaylistTarget = null
                    }
                )
                OshoSheetOptionRow(
                    label = "Duplicate Playlist",
                    icon = Icons.Default.FileCopy,
                    onClick = {
                        onDuplicatePlaylist(pl.playlistId)
                        managePlaylistTarget = null
                    }
                )
                OshoSheetOptionRow(
                    label = "Delete Playlist",
                    icon = Icons.Default.DeleteOutline,
                    destructive = true,
                    onClick = {
                        deletePlaylistCandidate = pl
                        managePlaylistTarget = null
                    }
                )
            }
        }
    }

    deletePlaylistCandidate?.let { targetPl ->
        OshoConfirmSheet(
            title = "Delete Playlist?",
            message = "Delete \"${targetPl.name}\" from your Library? Saved talks stay in your history.",
            confirmLabel = "Delete Playlist",
            destructive = true,
            onConfirm = { onDeletePlaylist(targetPl.playlistId) },
            onDismiss = { deletePlaylistCandidate = null }
        )
    }

    if (showRssGlobalSheet) {
        var rssInput by remember { mutableStateOf("") }
        var isSubscribingRss by remember { mutableStateOf(false) }
        var rssErrorText by remember { mutableStateOf<String?>(null) }
        OshoBottomSheet(
            title = "Add Podcast RSS or OPML",
            subtitle = "Paste a podcast RSS feed URL or OPML XML export",
            onDismiss = { if (!isSubscribingRss) showRssGlobalSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = rssInput,
                    onValueChange = {
                        rssInput = it
                        rssErrorText = null
                    },
                    label = { Text("https://...feed.xml or <opml>...") },
                    isError = rssErrorText != null,
                    enabled = !isSubscribingRss,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = OshoColors.DividerHairline,
                        errorBorderColor = OshoColors.DestructiveCoral
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                rssErrorText?.let { errMsg ->
                    Text(
                        text = errMsg,
                        color = OshoColors.DestructiveCoral,
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OshoPrimaryButton(
                        label = if (isSubscribingRss) "Validating..." else "Subscribe",
                        leadingIcon = Icons.Default.Check,
                        enabled = rssInput.trim().isNotBlank() && !isSubscribingRss,
                        onClick = {
                            val clean = rssInput.trim()
                            if (clean.isNotBlank() && !isSubscribingRss) {
                                isSubscribingRss = true
                                rssErrorText = null
                                onSubscribePodcastRssOrOpml(clean) { success, err ->
                                    isSubscribingRss = false
                                    if (success) {
                                        showRssGlobalSheet = false
                                    } else {
                                        rssErrorText = err ?: "Could not validate RSS feed or OPML"
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(46.dp)
                    )
                    OshoActionPill(
                        label = "Cancel",
                        filled = false,
                        enabled = !isSubscribingRss,
                        onClick = { showRssGlobalSheet = false },
                        modifier = Modifier.height(46.dp)
                    )
                }
            }
        }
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
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OshoAppSettingsSheet(
    settings: AppSettingsState,
    streamCacheMb: Float,
    downloadsTotalMb: Float,
    explorationMode: String = "balanced",
    onUpdateSettings: ((AppSettingsState) -> AppSettingsState) -> Unit,
    onSetExplorationMode: (String) -> Unit = {},
    onClearStreamCache: () -> Unit,
    onExportNotes: () -> Unit,
    onRetakeOnboarding: () -> Unit = {},
    onExportBackupUri: (android.net.Uri) -> Unit = {},
    onRestoreBackupOrOpmlUri: (android.net.Uri) -> Unit = {},
    onOpenCloudConfig: (() -> Unit)? = null,
    onLinkYouTubeAccount: (cookieHeader: String, label: String) -> Unit = { _, _ -> },
    onDisconnectYouTubeAccount: () -> Unit = {},
    onSyncYouTubeLibrary: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val colors = CadenceTheme.colors
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var settingsQuery by remember { mutableStateOf("") }
    var expandedPicker by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmResetDefaults by remember { mutableStateOf(false) }
    var confirmYouTubeDisconnect by remember { mutableStateOf(false) }
    var showYouTubeAuthSheet by remember { mutableStateOf(false) }
    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(onExportBackupUri) }
    val backupOrOpmlImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onRestoreBackupOrOpmlUri) }

    val sq = settingsQuery.trim()
    fun matches(vararg terms: String): Boolean =
        sq.isBlank() || terms.any { it.contains(sq, ignoreCase = true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler {
            when {
                searchOpen -> {
                    searchOpen = false
                    settingsQuery = ""
                }
                else -> onDismiss()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Minimalist top app bar (zero clipped tabs)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary
                        )
                    }
                    Text(
                        text = "Settings",
                        color = colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) settingsQuery = ""
                    }
                ) {
                    Icon(
                        imageVector = if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = if (searchOpen) "Close search" else "Search settings",
                        tint = if (searchOpen) colors.accent else colors.textSecondary
                    )
                }
            }
            HorizontalDivider(color = colors.divider, thickness = 0.6.dp)

            AnimatedVisibility(visible = searchOpen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.canvas)
                ) {
                    OshoInlineSearchField(
                        value = settingsQuery,
                        onValueChange = { settingsQuery = it },
                        placeholder = "Filter settings (speed, cache, youtube...)",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                    HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. ACCOUNT
                val showAccount = matches("youtube", "account", "sign in", "subscriptions", "history", "sync", "likes")
                if (showAccount) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        SettingsSectionLabel("ACCOUNT")
                        SettingsGroupSurface {
                            if (!settings.youtubeAccountLinked) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "YouTube Account",
                                            color = colors.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = "Optional • Sync subscriptions & history ad-free",
                                            color = colors.textSecondary,
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp
                                        )
                                    }
                                    Surface(
                                        color = colors.accentMuted,
                                        shape = CircleShape,
                                        border = androidx.compose.foundation.BorderStroke(
                                            0.8.dp,
                                            colors.accent.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { showYouTubeAuthSheet = true }
                                    ) {
                                        Text(
                                            text = "Sign in",
                                            color = colors.accent,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = settings.youtubeAccountLabel.ifBlank { "YouTube Account" },
                                                color = colors.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Surface(
                                                color = colors.success.copy(alpha = 0.14f),
                                                shape = CircleShape
                                            ) {
                                                Text(
                                                    text = "Connected",
                                                    color = colors.success,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Ad-free direct streams • Encrypted on device",
                                            color = colors.textSecondary,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                    Text(
                                        text = "Sync",
                                        color = colors.accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable(onClick = onSyncYouTubeLibrary)
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                                HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                SettingsCleanSwitchRow(
                                    title = "Import Subscriptions & History",
                                    subtitle = "Hide talks already watched on YouTube",
                                    checked = settings.youtubeSyncReadEnabled
                                ) { v -> onUpdateSettings { it.copy(youtubeSyncReadEnabled = v) } }
                                HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                SettingsCleanSwitchRow(
                                    title = "Sync Likes & Progress Back",
                                    checked = settings.youtubeSyncWriteEnabled
                                ) { v -> onUpdateSettings { it.copy(youtubeSyncWriteEnabled = v) } }
                                HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (!confirmYouTubeDisconnect) {
                                                confirmYouTubeDisconnect = true
                                            } else {
                                                confirmYouTubeDisconnect = false
                                                onDisconnectYouTubeAccount()
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (confirmYouTubeDisconnect) "Tap again to confirm Disconnect" else "Disconnect YouTube Account",
                                        color = colors.error,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. PLAYBACK & VIDEO
                val showAutoPlay = matches("auto-play", "autoplay", "next talk", "continuous", "queue")
                val showSponsor = matches("skip", "intro", "sponsor", "ad")
                val showSmartRewind = matches("smart rewind", "rewind", "pause")
                val showSpeed = matches("speed", "default speed", "0.85x", "1.0x", "1.25x", "1.5x")
                val showSkipIntervals = matches("skip", "interval", "10s", "15s", "30s", "back", "forward")
                val showPip = matches("pip", "picture-in-picture", "picture in picture", "floating", "video")
                val showLiveCapsule = matches("live capsule", "capsule", "dynamic island", "live alert", "island", "floating", "cutout")
                val showCaptions = matches("captions", "subtitles", "video")
                val playbackRows = listOf(showAutoPlay, showSponsor, showSmartRewind, showSpeed, showSkipIntervals, showPip, showLiveCapsule, showCaptions)
                if (playbackRows.any { it }) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        SettingsSectionLabel("PLAYBACK & VIDEO")
                        SettingsGroupSurface {
                            var needsDivider = false
                            if (showAutoPlay) {
                                needsDivider = true
                                SettingsCleanSwitchRow(
                                    title = "Auto-play next talk",
                                    subtitle = "Continue with related talks after queue ends",
                                    checked = settings.continuousPlay
                                ) { v -> onUpdateSettings { it.copy(continuousPlay = v) } }
                            }
                            if (showSponsor) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                SettingsCleanSwitchRow(
                                    title = "Skip intros & sponsors",
                                    subtitle = "Auto-jump baked-in reads with Undo",
                                    checked = settings.sponsorBlockEnabled
                                ) { v -> onUpdateSettings { it.copy(sponsorBlockEnabled = v) } }
                            }
                            if (showSmartRewind) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                SettingsCleanSwitchRow(
                                    title = "Smart Rewind",
                                    subtitle = "Step back 7s when resuming after a pause",
                                    checked = settings.smartRewind
                                ) { v -> onUpdateSettings { it.copy(smartRewind = v) } }
                            }
                            if (showSpeed) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                val speedLabel = if (settings.defaultSpeed % 1f == 0f) "${settings.defaultSpeed.toInt()}.0x" else "${settings.defaultSpeed}x"
                                SettingsExpandablePickerRow(
                                    title = "Default Speed",
                                    valueLabel = speedLabel,
                                    expanded = expandedPicker == "speed",
                                    onToggleExpand = { expandedPicker = if (expandedPicker == "speed") null else "speed" }
                                ) {
                                    listOf(0.85f, 1.0f, 1.15f, 1.25f, 1.5f).forEach { spd ->
                                        val lbl = if (spd == 1.0f) "1.0x" else "${spd}x"
                                        SettingsQuietChip(
                                            label = lbl,
                                            selected = kotlin.math.abs(settings.defaultSpeed - spd) < 0.01f,
                                            onClick = {
                                                onUpdateSettings { it.copy(defaultSpeed = spd) }
                                                expandedPicker = null
                                            }
                                        )
                                    }
                                }
                            }
                            if (showSkipIntervals) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                SettingsExpandablePickerRow(
                                    title = "Skip Intervals",
                                    valueLabel = "-${settings.skipBackSec}s / +${settings.skipForwardSec}s",
                                    expanded = expandedPicker == "skip",
                                    onToggleExpand = { expandedPicker = if (expandedPicker == "skip") null else "skip" }
                                ) {
                                    listOf(10 to 30, 15 to 30, 10 to 15, 15 to 15).forEach { (b, f) ->
                                        SettingsQuietChip(
                                            label = "-${b}s / +${f}s",
                                            selected = settings.skipBackSec == b && settings.skipForwardSec == f,
                                            onClick = {
                                                onUpdateSettings { it.copy(skipBackSec = b, skipForwardSec = f) }
                                                expandedPicker = null
                                            }
                                        )
                                    }
                                }
                            }
                            if (showPip) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                SettingsCleanSwitchRow(
                                    title = "Picture-in-Picture",
                                    subtitle = "Keep video floating when switching apps",
                                    checked = settings.pipEnabled
                                ) { v -> onUpdateSettings { it.copy(pipEnabled = v) } }
                            }
                            if (showLiveCapsule) {
                                val settingsContext = androidx.compose.ui.platform.LocalContext.current
                                val settingsLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
                                var canOverlay by remember {
                                    mutableStateOf(
                                        android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M ||
                                            android.provider.Settings.canDrawOverlays(settingsContext)
                                    )
                                }
                                DisposableEffect(settingsLifecycle) {
                                    val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
                                        if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                                            canOverlay = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M ||
                                                android.provider.Settings.canDrawOverlays(settingsContext)
                                            com.oshostream.app.player.LiveCapsuleBridge.notifyPermissionChanged()
                                        }
                                    }
                                    settingsLifecycle.lifecycle.addObserver(obs)
                                    onDispose { settingsLifecycle.lifecycle.removeObserver(obs) }
                                }
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                SettingsCleanSwitchRow(
                                    title = "Live Capsule (Dynamic Island)",
                                    subtitle = when {
                                        !settings.liveCapsuleEnabled -> "Floating cutout pill & quick-switch card outside Cadence"
                                        !canOverlay -> "Permission required: tap 'Allow Display over other apps' below"
                                        else -> "Active outside Cadence • Swipe pill left/right to hide"
                                    },
                                    checked = settings.liveCapsuleEnabled
                                ) { v ->
                                    onUpdateSettings { it.copy(liveCapsuleEnabled = v) }
                                    if (v && !canOverlay && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                                        runCatching {
                                            settingsContext.startActivity(
                                                android.content.Intent(
                                                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                    android.net.Uri.parse("package:${settingsContext.packageName}")
                                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                }
                                if (settings.liveCapsuleEnabled) {
                                    val hasActive = com.oshostream.app.player.LiveCapsuleBridge.snapshot.collectAsStateWithLifecycle().value.episode != null
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 14.dp, bottom = 11.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (!canOverlay && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                                            SettingsQuietChip(
                                                label = "Allow Display over other apps",
                                                selected = true,
                                                onClick = {
                                                    runCatching {
                                                        settingsContext.startActivity(
                                                            android.content.Intent(
                                                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                                android.net.Uri.parse("package:${settingsContext.packageName}")
                                                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        )
                                                    }
                                                }
                                            )
                                        } else if (hasActive) {
                                            SettingsQuietChip(
                                                label = "Preview Live Capsule",
                                                selected = false,
                                                onClick = {
                                                    com.oshostream.app.player.LiveCapsuleBridge.triggerPreviewWindow(15_000L)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            if (showCaptions) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                SettingsCleanSwitchRow(
                                    title = "Show captions by default",
                                    checked = settings.videoSubtitlesEnabled
                                ) { v -> onUpdateSettings { it.copy(videoSubtitlesEnabled = v) } }
                            }
                        }
                    }
                }

                // 3. OFFLINE & STORAGE
                val showOffline = matches("offline", "downloaded")
                val showQuality = matches("quality", "audio quality", "streaming", "download", "saver", "high")
                val showAutoDl = matches("auto-download", "download next", "wifi", "wi-fi")
                val showCleanup = matches("remove", "finished", "downloads", "cleanup")
                val showCache = matches("cache", "temporary", "storage", "clear")
                if (listOf(showOffline, showQuality, showAutoDl, showCleanup, showCache).any { it }) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        SettingsSectionLabel("OFFLINE & STORAGE")
                        SettingsGroupSurface {
                            var needsDivider = false
                            if (showOffline) {
                                needsDivider = true
                                SettingsCleanSwitchRow(
                                    title = "Offline Mode",
                                    subtitle = "Play downloaded talks only",
                                    checked = settings.offlineMode
                                ) { v -> onUpdateSettings { it.copy(offlineMode = v) } }
                            }
                            if (showQuality) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                val qualityLabel = when (settings.streamQualityMode) {
                                    "saver" -> "Data Saver"
                                    "high" -> "High"
                                    else -> "Auto"
                                }
                                SettingsExpandablePickerRow(
                                    title = "Audio Quality",
                                    valueLabel = qualityLabel,
                                    expanded = expandedPicker == "quality",
                                    onToggleExpand = { expandedPicker = if (expandedPicker == "quality") null else "quality" }
                                ) {
                                    listOf("auto" to "Auto", "saver" to "Data Saver", "high" to "High").forEach { (k, lbl) ->
                                        SettingsQuietChip(
                                            label = lbl,
                                            selected = settings.streamQualityMode == k,
                                            onClick = {
                                                onUpdateSettings { it.copy(streamQualityMode = k) }
                                                expandedPicker = null
                                            }
                                        )
                                    }
                                }
                            }
                            if (showAutoDl) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                SettingsCleanSwitchRow(
                                    title = "Auto-download next 2 on Wi-Fi",
                                    checked = settings.wifiAutoDlNext2
                                ) { v -> onUpdateSettings { it.copy(wifiAutoDlNext2 = v) } }
                            }
                            if (showCleanup) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                SettingsCleanSwitchRow(
                                    title = "Remove finished downloads",
                                    checked = settings.autoCleanupCompleted
                                ) { v -> onUpdateSettings { it.copy(autoCleanupCompleted = v) } }
                            }
                            if (showCache) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Audio Cache",
                                            color = colors.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = "%.1f MB cached • %.1f MB downloaded".format(streamCacheMb, downloadsTotalMb),
                                            color = colors.textSecondary,
                                            fontSize = 11.5.sp,
                                            style = OshoTypography.tabular
                                        )
                                    }
                                    Text(
                                        text = "Clear",
                                        color = colors.accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable(onClick = onClearStreamCache)
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. DISCOVERY & DATA
                val showDiscoveryBalance = matches("discovery", "feed", "familiar", "balanced", "discover")
                val showInterests = matches("interests", "languages", "onboarding", "topics")
                val showSaveBackup = matches("save backup", "backup", "json")
                val showRestore = matches("restore", "import", "opml")
                val showExportNotes = matches("export", "notes", "bookmarks", "highlights", "progress")
                if (listOf(showDiscoveryBalance, showInterests, showSaveBackup, showRestore, showExportNotes).any { it }) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        SettingsSectionLabel("DISCOVERY & DATA")
                        SettingsGroupSurface {
                            var needsDivider = false
                            if (showDiscoveryBalance) {
                                needsDivider = true
                                val balanceLabel = when (explorationMode) {
                                    "familiar" -> "Familiar"
                                    "adventurous" -> "Discover New"
                                    else -> "Balanced"
                                }
                                SettingsExpandablePickerRow(
                                    title = "Discovery Balance",
                                    valueLabel = balanceLabel,
                                    expanded = expandedPicker == "discovery",
                                    onToggleExpand = { expandedPicker = if (expandedPicker == "discovery") null else "discovery" }
                                ) {
                                    listOf("familiar" to "Familiar", "balanced" to "Balanced", "adventurous" to "Discover New").forEach { (k, lbl) ->
                                        SettingsQuietChip(
                                            label = lbl,
                                            selected = explorationMode == k,
                                            onClick = {
                                                onSetExplorationMode(k)
                                                expandedPicker = null
                                            }
                                        )
                                    }
                                }
                            }
                            if (showInterests) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                SettingsChevronRow(title = "Update Interests & Languages", onClick = onRetakeOnboarding)
                            }
                            if (showSaveBackup) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                SettingsChevronRow(title = "Save Backup") {
                                    backupExportLauncher.launch("cadence_backup.json")
                                }
                            }
                            if (showRestore) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                needsDivider = true
                                SettingsChevronRow(title = "Restore or Import OPML") {
                                    backupOrOpmlImportLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                }
                            }
                            if (showExportNotes) {
                                if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                                SettingsChevronRow(title = "Export Notes & Highlights", onClick = onExportNotes)
                            }
                        }
                    }
                }

                // 5. QUIET RESET FOOTER
                if (sq.isBlank() || matches("reset", "defaults")) {
                    if (!confirmResetDefaults) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Reset Playback & Audio Defaults",
                                color = colors.error.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { confirmResetDefaults = true }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    } else {
                        Surface(
                            color = colors.surface1,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                0.7.dp,
                                colors.error.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Reset playback speed, skip intervals, and toggles to defaults? Your library and downloads stay intact.",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CadenceSecondaryButton(
                                        label = "Cancel",
                                        onClick = { confirmResetDefaults = false },
                                        modifier = Modifier.weight(1f)
                                    )
                                    CadenceDestructiveButton(
                                        label = "Reset",
                                        onClick = {
                                            confirmResetDefaults = false
                                            onUpdateSettings { cur ->
                                                AppSettingsState(
                                                    youtubeAccountLinked = cur.youtubeAccountLinked,
                                                    youtubeAccountLabel = cur.youtubeAccountLabel,
                                                    youtubeSyncReadEnabled = cur.youtubeSyncReadEnabled,
                                                    youtubeSyncWriteEnabled = cur.youtubeSyncWriteEnabled,
                                                    youtubeLastSyncAtMs = cur.youtubeLastSyncAtMs
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showYouTubeAuthSheet) {
            com.oshostream.app.ui.components.YouTubeAuthSheet(
                onCookiesCaptured = onLinkYouTubeAccount,
                onDismiss = { showYouTubeAuthSheet = false }
            )
        }
    }
}

@Composable
private fun SettingsSectionLabel(title: String) {
    Text(
        text = title,
        color = CadenceTheme.colors.textMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.7.sp,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SettingsGroupSurface(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = CadenceTheme.colors.surface1,
        shape = RoundedCornerShape(15.dp),
        border = androidx.compose.foundation.BorderStroke(0.6.dp, CadenceTheme.colors.divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingsCleanSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val colors = CadenceTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onToggle
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = oshoSwitchColors()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsExpandablePickerRow(
    title: String,
    valueLabel: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    chips: @Composable FlowRowScope.() -> Unit
) {
    val colors = CadenceTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = valueLabel,
                    color = colors.accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = OshoTypography.tabular
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandMore else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                content = chips
            )
        }
    }
}

@Composable
private fun SettingsQuietChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = CadenceTheme.colors
    Surface(
        color = if (selected) colors.accentMuted else colors.surface2,
        shape = RoundedCornerShape(9.dp),
        border = androidx.compose.foundation.BorderStroke(
            0.7.dp,
            if (selected) colors.accent.copy(alpha = 0.45f) else colors.divider
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) colors.accent else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            style = OshoTypography.tabular,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SettingsChevronRow(
    title: String,
    onClick: () -> Unit
) {
    val colors = CadenceTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun CompactSmartTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentBg: Color,
    isCurrent: Boolean = false,
    onClick: () -> Unit,
    onQuickAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(OshoRadius.Thumb)
    Surface(
        color = OshoColors.SurfaceCardL1,
        shape = shape,
        border = androidx.compose.foundation.BorderStroke(
            0.7.dp,
            if (isCurrent) OshoColors.AccentGlow else OshoColors.DividerHairline.copy(alpha = 0.72f)
        ),
        modifier = modifier
            .height(56.dp)
            .clip(shape)
            .oshoPressClickable(pressedScale = 0.96f, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(OshoRadius.Thumb))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (isCurrent) OshoColors.AccentGlow else OshoColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = OshoTypography.meta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onQuickAction != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onQuickAction() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(OshoColors.SurfaceControlTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = OshoColors.TextPrimary, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

private fun isCollectionActive(
    entry: LibraryCollectionEntry,
    activeEpisodeSlug: String?,
    activeSeriesSlug: String?
): Boolean {
    if (activeSeriesSlug != null && entry.slug == activeSeriesSlug) return true
    if (activeEpisodeSlug != null && entry.slug == activeEpisodeSlug) return true
    val chId = entry.followedChannel?.channelId ?: entry.series.channelId
    return !chId.isNullOrBlank() && (activeSeriesSlug == "ytch:$chId" || activeSeriesSlug == chId)
}

@Composable
private fun SmartPinnedLibraryRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentBg: Color,
    imageUrl: String? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    onClick: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(OshoRadius.Thumb)
    Surface(
        color = if (isCurrent) OshoColors.SurfaceElevatedL2 else OshoColors.SurfaceCardL1,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .oshoPressClickable(pressedScale = 0.98f, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                if (!imageUrl.isNullOrBlank()) {
                    DiscourseArtwork(
                        imageUrl = imageUrl,
                        sourceType = ContentSource.OSHO_WORLD,
                        fallbackTitle = title,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 8
                    )
                } else {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color(0x99070A0F)),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedEqualizerBars(isPlaying = isPlaying, color = OshoColors.AccentGlow)
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (isCurrent) OshoColors.AccentGlow else OshoColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = OshoTypography.meta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailingAction != null) {
                Spacer(modifier = Modifier.width(8.dp))
                trailingAction()
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = OshoColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UnifiedCollectionRow(
    entry: LibraryCollectionEntry,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isPinned: Boolean = false,
    onOpen: () -> Unit,
    onPlayToggle: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val gutter = rememberCadenceScreenGutter()
    val isChannel = entry.sourceType == ContentSource.YOUTUBE_CHANNEL
    val corner = if (isChannel) 28 else 8
    Surface(
        color = if (isCurrent) colors.surface2 else Color.Transparent,
        shape = CadenceTheme.shapes.control,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = spacing.rowMinHeight)
            .padding(horizontal = gutter)
            .clip(CadenceTheme.shapes.control)
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onLongPress
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space8, vertical = spacing.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(if (isChannel) CircleShape else CadenceTheme.shapes.artwork)
                    .background(colors.surface1)
            ) {
                DiscourseArtwork(
                    imageUrl = entry.imageUrl,
                    sourceType = entry.sourceType,
                    fallbackTitle = entry.title,
                    modifier = Modifier.size(56.dp),
                    cornerRadius = corner
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(colors.canvas.copy(alpha = 0.56f)),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedEqualizerBars(isPlaying = isPlaying, color = colors.accent)
                    }
                }
            }
            Spacer(modifier = Modifier.width(spacing.artworkToText))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.metadataToTitle)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isPinned) {
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = colors.accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = DisplayMetaFormatter.sanitizeTitle(entry.title),
                        style = CadenceTheme.typography.mediaTitle,
                        color = if (isCurrent) colors.accent else colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = entry.subtitle,
                    style = CadenceTheme.typography.metadata,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(spacing.textToAction))
            if (isCurrent) {
                OshoPlayCircleButton(
                    isPlaying = isPlaying,
                    isCurrent = true,
                    onClick = onPlayToggle
                )
            }
            CadenceOverflowButton(
                itemTitle = entry.title,
                onClick = onLongPress
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UnifiedCollectionGrid(
    entries: List<LibraryCollectionEntry>,
    pinnedItemKeys: Set<String> = emptySet(),
    activeEpisodeSlug: String?,
    activeSeriesSlug: String?,
    isPlayerPlaying: Boolean,
    onOpen: (LibraryCollectionEntry) -> Unit,
    onPlayToggle: (LibraryCollectionEntry) -> Unit = {},
    onLongPress: (LibraryCollectionEntry) -> Unit
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val gutter = rememberCadenceScreenGutter()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = gutter)
    ) {
        val columns = when {
            maxWidth < 360.dp -> 1
            maxWidth < 600.dp -> 2
            maxWidth < 840.dp -> 3
            else -> 4
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.space16),
            modifier = Modifier.fillMaxWidth()
        ) {
            entries.chunked(columns).forEach { rowEntries ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.space12),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowEntries.forEach { entry ->
                        val isCh = entry.sourceType == ContentSource.YOUTUBE_CHANNEL
                        val isPinned = pinnedItemKeys.contains(entry.slug)
                        val isItemActive = isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)
                        val isItemPlaying = isItemActive && isPlayerPlaying
                        val artShape = if (isCh) CircleShape else CadenceTheme.shapes.artwork
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .combinedClickable(
                                    onClick = { onOpen(entry) },
                                    onLongClick = { onLongPress(entry) }
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(artShape)
                                    .background(colors.surface1)
                                    .then(
                                        if (isItemActive) {
                                            Modifier.border(1.25.dp, colors.accent, artShape)
                                        } else Modifier
                                    )
                            ) {
                                DiscourseArtwork(
                                    imageUrl = entry.imageUrl,
                                    sourceType = entry.sourceType,
                                    fallbackTitle = entry.title,
                                    modifier = Modifier.fillMaxSize(),
                                    cornerRadius = if (isCh) 180 else 8
                                )
                                if (isPinned) {
                                    Surface(
                                        color = colors.canvas.copy(alpha = 0.85f),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PushPin,
                                            contentDescription = "Pinned",
                                            tint = colors.accent,
                                            modifier = Modifier
                                                .padding(6.dp)
                                                .size(13.dp)
                                        )
                                    }
                                }
                                if (isItemActive) {
                                    Surface(
                                        color = colors.canvas.copy(alpha = 0.85f),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                    ) {
                                        AnimatedEqualizerBars(
                                            isPlaying = isItemPlaying,
                                            color = colors.accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(spacing.cardPadding))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(spacing.metadataToTitle)
                                ) {
                                    Text(
                                        text = entry.title,
                                        style = CadenceTheme.typography.mediaTitle,
                                        color = if (isItemActive) colors.accent else colors.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.subtitle,
                                        style = CadenceTheme.typography.metadata,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                CadenceOverflowButton(
                                    itemTitle = entry.title,
                                    onClick = { onLongPress(entry) }
                                )
                            }
                        }
                    }
                    repeat(columns - rowEntries.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SanctuaryInsightsCard(
    stats: ListeningStats,
    offlineMb: Float,
    streamCacheMb: Float,
    trimmedSilenceMinutes: Long = 0L,
    showManageButton: Boolean,
    onManageStorage: () -> Unit,
    onClearCache: () -> Unit
) {
    val totalMb = (offlineMb + streamCacheMb).coerceAtLeast(0f)
    val offlineRatio = (offlineMb / 512f).coerceIn(0f, 1f)
    val cacheRatio = ((offlineMb + streamCacheMb) / 512f).coerceIn(offlineRatio, 1f)
    val cardShape = RoundedCornerShape(OshoRadius.Card)

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = OshoSpacing.ScreenGutter)
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    listOf(OshoColors.SurfaceElevatedL2, OshoColors.SurfaceCardL1)
                )
            )
    ) {
        Column(modifier = Modifier.padding(OshoSpacing.HeroPad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                InsightStat("Listened", "%.1f hrs".format(stats.totalMinutes / 60f))
                InsightStat("Daily Streak", "${stats.streakDays}d")
                InsightStat("Completed", "${stats.completedTalks}")
                if (trimmedSilenceMinutes > 0L) {
                    InsightStat("Silence Saved", "${trimmedSilenceMinutes}m")
                }
            }
            if (stats.dailyMinutes7d.size == 7) {
                val maxMin = (stats.dailyMinutes7d.maxOrNull() ?: 1).coerceAtLeast(15)
                val weekTotal = stats.dailyMinutes7d.sum()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Last 7 Days", style = OshoTypography.meta)
                        Text(
                            text = "${weekTotal}m",
                            color = OshoColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = OshoTypography.tabular
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        stats.dailyMinutes7d.forEachIndexed { idx, mins ->
                            val ratio = (mins.toFloat() / maxMin.toFloat()).coerceIn(0f, 1f)
                            val barHeight = (4f + 22f * ratio).dp
                            val isToday = idx == 6
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(barHeight)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        when {
                                            mins > 0 && isToday -> OshoColors.AccentGlow
                                            mins > 0 -> OshoColors.AccentPrimary
                                            else -> OshoColors.SurfaceControlTint
                                        }
                                    )
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = OshoColors.DividerHairline)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Storage • %.0f MB offline + %.0f MB cached".format(offlineMb, streamCacheMb),
                        style = OshoTypography.meta.merge(OshoTypography.tabular)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { if (showManageButton) onManageStorage() else onClearCache() }
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = if (showManageButton) "Manage" else "Clear Cache",
                            color = OshoColors.AccentGlow,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (showManageButton) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = OshoColors.AccentGlow,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    val activeOfflineFrac = offlineRatio.coerceIn(0f, 1f)
                    val cacheOnlyFrac = (cacheRatio - offlineRatio).coerceAtLeast(0f).coerceIn(0f, 1f - activeOfflineFrac)
                    if (activeOfflineFrac > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(activeOfflineFrac)
                                .fillMaxHeight()
                                .background(OshoColors.AccentPrimary)
                        )
                    }
                    if (cacheOnlyFrac > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(cacheOnlyFrac / (1f - activeOfflineFrac).coerceAtLeast(0.01f))
                                .fillMaxHeight()
                                .background(OshoColors.SuccessEmerald)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(OshoColors.AccentPrimary))
                        Text("Offline %.0f MB".format(offlineMb), style = OshoTypography.meta)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(OshoColors.SuccessEmerald))
                        Text("Cache %.0f MB".format(streamCacheMb), style = OshoTypography.meta)
                    }
                }
                if (totalMb > 0f) {
                    Text(
                        text = "%.0f MB total local audio footprint".format(totalMb),
                        color = OshoColors.TextTertiary,
                        fontSize = 11.sp,
                        style = OshoTypography.tabular
                    )
                }
            }
        }
    }
}

@Composable
private fun InProgressLibraryRow(
    prog: PlaybackProgressEntity,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    isHistoryItem: Boolean = false,
    playbackTicks: StateFlow<PlaybackTickState>,
    onAddToQueue: () -> Unit = {},
    onResume: () -> Unit,
    onMarkCompleted: () -> Unit,
    onRemove: () -> Unit,
    onOpenSeries: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val staticRatio = if (prog.durationMs > 0) (prog.positionMs.toFloat() / prog.durationMs).coerceIn(0f, 1f) else 0f
    val liveRatio = if (isCurrent) {
        val ticks by playbackTicks.collectAsStateWithLifecycle()
        if (ticks.durationMs > 0L) (ticks.positionMs.toFloat() / ticks.durationMs).coerceIn(0f, 1f) else staticRatio
    } else staticRatio

    val src = sourceFromSlug(prog.episodeSlug, prog.audioUrl)
    val resolvedThumb = remember(prog.imageUrl, prog.episodeSlug, prog.audioUrl) {
        prog.imageUrl?.takeIf { it.isNotBlank() } ?: run {
            val ytCandidate = prog.audioUrl.ifBlank { prog.episodeSlug }
            if (ytCandidate.startsWith("ytv:")) {
                val vid = ytCandidate.removePrefix("ytv:").substringBefore(":")
                "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
            } else null
        }
    }
    val subText = if (isHistoryItem) {
        formatSpokenItemSubtitle(
            slug = prog.episodeSlug,
            audioUrl = prog.audioUrl,
            seriesTitle = prog.seriesTitle,
            episodeTitle = prog.episodeTitle,
            tailMetric = "Finished"
        )
    } else {
        formatSpokenItemSubtitle(
            slug = prog.episodeSlug,
            audioUrl = prog.audioUrl,
            seriesTitle = prog.seriesTitle,
            episodeTitle = prog.episodeTitle,
            tailMetric = formatRemaining(prog.positionMs, prog.durationMs)
        )
    }

    Box(modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter)) {
        OshoSwipeToQueueBox(onAddToQueue = onAddToQueue) {
        OshoUnifiedMediaRow(
            title = prog.episodeTitle,
            subtitle = subText,
            imageUrl = resolvedThumb,
            sourceType = src,
            isCurrent = isCurrent,
            isPlaying = isPlaying,
            progressFraction = if (isHistoryItem) null else liveRatio,
            onClick = onResume,
            trailingContent = {
                if (isCurrent) {
                    OshoPlayCircleButton(
                        isPlaying = isPlaying,
                        isCurrent = true,
                        onClick = onResume
                    )
                }
                CadenceOverflowButton(
                    itemTitle = prog.episodeTitle,
                    onClick = { showMenu = true }
                )
            }
        )
        }
    }

    if (showMenu) {
        OshoBottomSheet(
            title = prog.episodeTitle,
            subtitle = prog.seriesTitle,
            onDismiss = { showMenu = false }
        ) {
            OshoSheetOptionRow(
                label = "Open Series / Channel",
                icon = Icons.Default.LibraryMusic,
                onClick = {
                    showMenu = false
                    onOpenSeries()
                }
            )
            if (!isHistoryItem) {
                OshoSheetOptionRow(
                    label = "Mark as Completed",
                    icon = Icons.Default.CheckCircle,
                    onClick = {
                        showMenu = false
                        onMarkCompleted()
                    }
                )
            }
            OshoSheetOptionRow(
                label = if (isHistoryItem) "Remove from History" else "Remove from In Progress",
                icon = Icons.Default.DeleteOutline,
                destructive = true,
                onClick = {
                    showMenu = false
                    onRemove()
                }
            )
        }
    }
}

private fun sourceFromSlug(slug: String, audioUrl: String): ContentSource = when {
    slug.startsWith("ytch:") || slug.startsWith("rss:") || slug.startsWith("rss_ep:") -> ContentSource.YOUTUBE_CHANNEL
    slug.startsWith("ytp:") || slug.startsWith("yts:") -> ContentSource.YOUTUBE_PLAYLIST
    YouTubeSpokenClient.isYouTubeSlug(slug) || audioUrl.startsWith("ytv:") -> ContentSource.YOUTUBE_VIDEO
    else -> ContentSource.OSHO_WORLD
}

private fun formatSavedMeta(s: SavedSeriesEntity, src: ContentSource): String = when (src) {
    ContentSource.YOUTUBE_CHANNEL -> "Followed Channel"
    ContentSource.YOUTUBE_PLAYLIST -> if (s.seriesSlug.startsWith("yts:")) "Audiobook Editions" else "Audio Series • ${s.episodeCount.coerceAtLeast(1)} episodes"
    ContentSource.YOUTUBE_VIDEO -> "Audiobook"
    ContentSource.OSHO_WORLD -> "${s.language.uppercase()} • ${s.episodeCount} talks"
}

@Composable
private fun InsightStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = OshoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, style = OshoTypography.tabular)
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, color = OshoColors.TextSecondary, fontSize = 11.5.sp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryPlaylistRow(
    playlist: CustomPlaylistEntity,
    tracks: List<PlaylistTrackEntity>,
    isPinned: Boolean,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onPlay: () -> Unit
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val gutter = rememberCadenceScreenGutter()
    Surface(
        color = if (isCurrent) colors.surface2 else Color.Transparent,
        shape = CadenceTheme.shapes.control,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = spacing.rowMinHeight)
            .padding(horizontal = gutter)
            .clip(CadenceTheme.shapes.control)
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onLongPress
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space8, vertical = spacing.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CadenceTheme.shapes.artwork)
                    .background(colors.surface1),
                contentAlignment = Alignment.Center
            ) {
                val collageUrls = tracks.mapNotNull { it.imageUrl?.takeIf(String::isNotBlank) }.distinct().take(4)
                when {
                    !playlist.coverImageUrl.isNullOrBlank() && collageUrls.size < 4 -> {
                        DiscourseArtwork(
                            imageUrl = playlist.coverImageUrl,
                            fallbackTitle = playlist.name,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 8
                        )
                    }
                    collageUrls.isNotEmpty() -> {
                        OshoCollageArtwork(
                            imageUrls = collageUrls,
                            fallbackTitle = playlist.name,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 8
                        )
                    }
                    else -> {
                        Icon(
                            Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(colors.canvas.copy(alpha = 0.56f)),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedEqualizerBars(isPlaying = isPlaying, color = colors.accent)
                    }
                }
            }
            Spacer(modifier = Modifier.width(spacing.artworkToText))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.metadataToTitle)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isPinned) {
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = colors.accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = playlist.name,
                        style = CadenceTheme.typography.mediaTitle,
                        color = if (isCurrent) colors.accent else colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val totalMs = remember(tracks) { tracks.sumOf { it.durationMs.coerceAtLeast(0L) } }
                val talkUnit = if (tracks.size == 1) "talk" else "talks"
                val metaParts = buildList {
                    add("${tracks.size} $talkUnit")
                    if (totalMs > 0L) add(formatDuration(totalMs))
                    else if (playlist.description.isNotBlank()) add(playlist.description)
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    style = CadenceTheme.typography.metadata.merge(CadenceTheme.typography.numeric),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(spacing.textToAction))
            if (isCurrent && tracks.isNotEmpty()) {
                OshoPlayCircleButton(
                    isPlaying = isPlaying,
                    isCurrent = true,
                    onClick = onPlay
                )
            }
            CadenceOverflowButton(
                itemTitle = playlist.name,
                onClick = onLongPress
            )
        }
    }
}

private fun LazyListScope.inProgressLibraryItems(
    items: List<PlaybackProgressEntity>,
    keyPrefix: String,
    historyMode: Boolean,
    activeEpisodeSlug: String?,
    isPlayerPlaying: Boolean,
    playbackTicks: StateFlow<PlaybackTickState>,
    onAddToQueueNext: (DiscourseEpisode) -> Unit,
    onTogglePlayPause: () -> Unit,
    onResumeProgress: (PlaybackProgressEntity) -> Unit,
    onMarkProgressCompleted: (PlaybackProgressEntity) -> Unit,
    onRemoveProgress: (String) -> Unit,
    onOpenSeries: (DiscourseSeries) -> Unit
) {
    items(items, key = { "${keyPrefix}_${it.episodeSlug}" }) { prog ->
        val isCurrent = prog.episodeSlug == activeEpisodeSlug
        InProgressLibraryRow(
            prog = prog,
            isCurrent = isCurrent,
            isPlaying = isCurrent && isPlayerPlaying,
            isHistoryItem = historyMode,
            playbackTicks = playbackTicks,
            onAddToQueue = {
                onAddToQueueNext(
                    DiscourseEpisode(
                        slug = prog.episodeSlug,
                        seriesSlug = prog.seriesSlug,
                        seriesTitle = prog.seriesTitle,
                        title = prog.episodeTitle,
                        index = 1,
                        durationText = "",
                        durationMs = prog.durationMs,
                        audioUrl = prog.audioUrl,
                        imageUrl = prog.imageUrl,
                        sourceType = sourceFromSlug(prog.episodeSlug, prog.audioUrl)
                    )
                )
            },
            onResume = { if (isCurrent) onTogglePlayPause() else onResumeProgress(prog) },
            onMarkCompleted = { onMarkProgressCompleted(prog) },
            onRemove = { onRemoveProgress(prog.episodeSlug) },
            onOpenSeries = {
                val src = sourceFromSlug(prog.seriesSlug, prog.audioUrl)
                onOpenSeries(
                    DiscourseSeries(
                        slug = prog.seriesSlug,
                        title = prog.seriesTitle,
                        language = "",
                        episodeCount = 0,
                        imageUrl = prog.imageUrl,
                        sourceType = src
                    )
                )
            }
        )
    }
}
