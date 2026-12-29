@file:OptIn(ExperimentalMaterial3Api::class)

package echo.music.iad1tya.ui.screens.podcast

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import com.music.innertube.pages.PodcastPage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.db.entities.PlaylistSongMap
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.PlaybackContext
import echo.music.iad1tya.ui.component.CadenceModalSheet
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.ui.menu.SpotifySheetDivider
import echo.music.iad1tya.ui.menu.SpotifySheetRow
import echo.music.iad1tya.ui.menu.YourEpisodesTile
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.SavedEpisodeRecord
import echo.music.iad1tya.utils.SavedEpisodesStore
import echo.music.iad1tya.utils.joinByBullet
import echo.music.iad1tya.utils.makeTimeString
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class YourEpisodeEntry(
  val song: SongItem,
  val savedAtMs: Long,
  val showTitle: String?,
  val showBrowseId: String?,
)

@HiltViewModel
class YourEpisodesViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  private val savedEpisodesStore: SavedEpisodesStore,
) : ViewModel() {

  val episodes: StateFlow<List<YourEpisodeEntry>> =
    combine(
      savedEpisodesStore.records,
      database.playlistSongs(PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID),
      PodcastProgress.entries,
    ) { storeRecords, roomSongs, progressMap ->
      val merged = linkedMapOf<String, YourEpisodeEntry>()

      // 1. Add Room LP_YOUR_EPISODES rows (deduplicated by song id)
      roomSongs.forEach { ps ->
        val s = ps.song.song
        if (s.id in merged) return@forEach
        val rec = storeRecords[s.id]
        val prog = progressMap[s.id]
        val showName =
          rec?.showTitle?.takeIf { it.isNotBlank() }
            ?: ps.song.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() }
            ?: prog?.show?.takeIf { it.isNotBlank() }
        val showId =
          rec?.showBrowseId?.takeIf { it.isNotBlank() }
            ?: ps.song.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() }
            ?: prog?.showBrowseId?.takeIf { it.isNotBlank() }
        val title =
          rec?.title?.takeIf { it.isNotBlank() }
            ?: s.title.takeIf { it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true) }
            ?: prog?.title?.takeIf { it.isNotBlank() }
            ?: showName
            ?: s.id
        val thumb =
          rec?.thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: s.thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: prog?.thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: ""
        val durationSec =
          when {
            (rec?.durationMs ?: 0L) > 0L -> ((rec?.durationMs ?: 0L) / 1000L).toInt()
            s.duration > 0 -> s.duration
            (prog?.durationMs ?: 0L) > 0L -> ((prog?.durationMs ?: 0L) / 1000L).toInt()
            else -> null
          }
        val savedAt =
          rec?.savedAtMs
            ?: ps.song.song.inLibrary?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
            ?: (ps.map.position.toLong() * 1000L)
        merged[s.id] =
          YourEpisodeEntry(
            song =
              SongItem(
                id = s.id,
                title = title,
                artists = listOfNotNull(showName?.let { Artist(name = it, id = showId) }),
                duration = durationSec,
                thumbnail = thumb,
                musicVideoType = MUSIC_VIDEO_TYPE_PODCAST_EPISODE,
              ),
            savedAtMs = savedAt,
            showTitle = showName,
            showBrowseId = showId,
          )
      }

      // 2. Add/enrich any SavedEpisodesStore records not yet in Room
      storeRecords.values.forEach { rec ->
        if (rec.id in merged) {
          val existing = merged[rec.id]!!
          if (rec.savedAtMs > existing.savedAtMs) {
            merged[rec.id] = existing.copy(savedAtMs = rec.savedAtMs)
          }
          return@forEach
        }
        val prog = progressMap[rec.id]
        val showName =
          rec.showTitle?.takeIf { it.isNotBlank() } ?: prog?.show?.takeIf { it.isNotBlank() }
        val showId =
          rec.showBrowseId?.takeIf { it.isNotBlank() }
            ?: prog?.showBrowseId?.takeIf { it.isNotBlank() }
        val title =
          rec.title?.takeIf { it.isNotBlank() }
            ?: prog?.title?.takeIf { it.isNotBlank() }
            ?: showName
            ?: rec.id
        val thumb =
          rec.thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: prog?.thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: ""
        val durationSec =
          when {
            rec.durationMs > 0L -> (rec.durationMs / 1000L).toInt()
            (prog?.durationMs ?: 0L) > 0L -> ((prog?.durationMs ?: 0L) / 1000L).toInt()
            else -> null
          }
        merged[rec.id] =
          YourEpisodeEntry(
            song =
              SongItem(
                id = rec.id,
                title = title,
                artists = listOfNotNull(showName?.let { Artist(name = it, id = showId) }),
                duration = durationSec,
                thumbnail = thumb,
                musicVideoType = MUSIC_VIDEO_TYPE_PODCAST_EPISODE,
              ),
            savedAtMs = rec.savedAtMs,
            showTitle = showName,
            showBrowseId = showId,
          )
      }

      merged.values.sortedByDescending { it.savedAtMs }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

  init {
    reconcileAndDedupe()
  }

  private fun reconcileAndDedupe() {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        // SavedEpisodesStore (account-scoped prefs) is the SSOT for Your Episodes membership.
        // Rebuild Room LP_YOUR_EPISODES strictly from the active account partition so switching
        // Google/YouTube accounts NEVER leaks Account A's episodes into Account B!
        SavedEpisodesStore.rebuildRoomProjection(context, database)
        savedEpisodesStore.hydrateMissingMetadata(database)
      }
    }
  }

  fun removeEpisode(episodeId: String) {
    viewModelScope.launch(Dispatchers.IO) {
      val rec = savedEpisodesStore.records.value[episodeId]
      val meta =
        echo.music.iad1tya.models.MediaMetadata(
          id = episodeId,
          title = rec?.title ?: "Saved episode",
          artists = emptyList(),
          duration = ((rec?.durationMs ?: 0L) / 1000L).toInt(),
          thumbnailUrl = rec?.thumbnailUrl,
        )
      SavedEpisodesStore.setSavedInRoomAndPrefs(
        context = context,
        database = database,
        metadata = meta,
        saved = false,
        autoDownload = false,
        syncWatchLater = true,
      )
    }
  }
}

@Composable
fun YourEpisodesScreen(
  navController: NavController,
  viewModel: YourEpisodesViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val playerConnection = LocalPlayerConnection.current ?: return

  val allEntries by viewModel.episodes.collectAsStateWithLifecycle()
  val episodeProgress by PodcastProgress.entries.collectAsStateWithLifecycle()
  val downloads by downloadUtil.downloads.collectAsStateWithLifecycle()
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val currentMediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  var oldestFirst by rememberSaveable { mutableStateOf(false) }
  var unplayedOnly by rememberSaveable { mutableStateOf(false) }
  var downloadedOnly by rememberSaveable { mutableStateOf(false) }
  var isSearching by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }

  var actionSheetEntry by remember { mutableStateOf<YourEpisodeEntry?>(null) }
  var detailsSheetEntry by remember { mutableStateOf<YourEpisodeEntry?>(null) }

  BackHandler(enabled = isSearching) {
    isSearching = false
    searchQuery = ""
  }

  val visibleEntries =
    remember(allEntries, oldestFirst, unplayedOnly, downloadedOnly, searchQuery, episodeProgress, downloads) {
      val ordered = if (oldestFirst) allEntries.asReversed() else allEntries
      val q = searchQuery.trim()
      ordered.filter { entry ->
        val progress = episodeProgress[entry.song.id]
        val isDownloaded = downloads[entry.song.id]?.state == Download.STATE_COMPLETED
        val matchesUnplayed = !unplayedOnly || progress?.finished != true
        val matchesDownloaded = !downloadedOnly || isDownloaded
        val matchesQuery =
          q.isEmpty() ||
            entry.song.title.contains(q, ignoreCase = true) ||
            (entry.showTitle?.contains(q, ignoreCase = true) == true)
        matchesUnplayed && matchesDownloaded && matchesQuery
      }
    }

  val totalRemainingMs =
    remember(allEntries, episodeProgress) {
      allEntries.sumOf { entry ->
        val p = episodeProgress[entry.song.id]
        when {
          p?.finished == true -> 0L
          p?.remainingMs != null -> p.remainingMs ?: 0L
          else -> (entry.song.duration ?: 0) * 1000L
        }
      }
    }

  val lazyListState = rememberLazyListState()
  val isCollapsed by
    remember {
      derivedStateOf {
        lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 220
      }
    }

  val playOrResumeEntry: (YourEpisodeEntry, Boolean) -> Unit = { entry, openVideo ->
    val ep = entry.song
    val isCurrent = currentMediaMetadata?.id == ep.id
    if (isCurrent && !openVideo) {
      playerConnection.togglePlayPause()
    } else {
      val resumePos = PodcastProgress.get(ep.id)?.takeIf { !it.finished }?.positionMs ?: 0L
      val queueSongs = visibleEntries.map { it.song }
      val startIdx = queueSongs.indexOfFirst { it.id == ep.id }.coerceAtLeast(0)
      playerConnection.playQueue(
        ListQueue(
          title = "Your Episodes",
          items = queueSongs.map { it.toMediaMetadata().toMediaItem() },
          startIndex = startIdx,
          position = resumePos,
          playbackContext =
            PlaybackContext(
              type = PlaybackContext.TYPE_PLAYLIST_LOCAL,
              id = PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID,
              title = "Your Episodes",
              subtitle = "Podcasts",
              thumbnailUrl = ep.thumbnail.ifBlank { null },
            ),
        ),
      )
      if (openVideo) {
        navController.navigate("podcast_video")
      }
    }
  }

  val toggleDownloadEpisode: (SongItem) -> Unit = { ep ->
    val state = downloads[ep.id]?.state
    if (
      state == Download.STATE_COMPLETED ||
        state == Download.STATE_DOWNLOADING ||
        state == Download.STATE_QUEUED
    ) {
      downloadCoordinator.removeTrackDownloads(listOf(ep.id))
    } else {
      downloadCoordinator.enqueueTrackItems(
        listOf(ep),
        collectionType = echo.music.iad1tya.db.entities.PinnedDownloadEntity.TYPE_PODCAST,
      )
    }
  }

  val emeraldTop = Color(0xFF006450)
  val topBarBg by
    animateColorAsState(
      targetValue = if (isCollapsed) Color(0xFF0D2B24) else Color.Transparent,
      animationSpec = tween(220),
      label = "ye_topbar_bg",
    )

  Box(modifier = Modifier.fillMaxSize().background(CadenceTokens.canvas)) {
    LazyColumn(
      state = lazyListState,
      contentPadding =
        PaddingValues(
          bottom =
            LocalPlayerAwareWindowInsets.current
              .only(WindowInsetsSides.Bottom)
              .asPaddingValues()
              .calculateBottomPadding() + 24.dp,
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      // Hero header with emerald-to-canvas gradient + YourEpisodesTile
      item(key = "ye_hero") {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier =
            Modifier.fillMaxWidth()
              .background(
                Brush.verticalGradient(
                  colors =
                    listOf(
                      emeraldTop.copy(alpha = 0.85f),
                      emeraldTop.copy(alpha = 0.32f),
                      CadenceTokens.canvas,
                    ),
                ),
              )
              .statusBarsPadding()
              .padding(top = 56.dp, start = 20.dp, end = 20.dp, bottom = 12.dp),
        ) {
          YourEpisodesTile(sizeDp = 196)
          Spacer(Modifier.height(20.dp))
          Text(
            text = "Your Episodes",
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = CadenceTokens.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(Modifier.height(6.dp))
          val countLabel =
            when (allEntries.size) {
              0 -> "No saved episodes"
              1 -> "1 episode"
              else -> "${allEntries.size} episodes"
            }
          val metaLabel =
            joinByBullet(
              countLabel,
              totalRemainingMs.takeIf { it > 0L }?.let { "${makeTimeString(it)} left" },
            )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = metaLabel,
              fontSize = 13.5.sp,
              color = CadenceTokens.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
            val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
            val liveJobs by downloadCoordinator.jobs.collectAsStateWithLifecycle()
            val yeCollectionId = echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID
            val yeDownloadAggregate =
              remember(yeCollectionId, allEntries, downloads, livePinnedIds, liveJobs) {
                downloadCoordinator.aggregateFor(
                  collectionId = yeCollectionId,
                  songIds = allEntries.map { it.song.id },
                  downloads = downloads,
                  pinnedIds = livePinnedIds,
                )
              }
            if (allEntries.isNotEmpty()) {
              echo.music.iad1tya.ui.component.SmartDownloadButton(
                title = "Your Episodes",
                aggregate = yeDownloadAggregate,
                iconSize = 22.dp,
                touchSize = 44.dp,
                idleTint = CadenceTokens.textSecondary,
                onStartDownload = {
                  downloadCoordinator.enqueueOnlinePlaylist(
                    playlistId = yeCollectionId,
                    title = "Your Episodes",
                    thumbnailUrl = allEntries.firstOrNull()?.song?.thumbnail,
                    initialSongs = allEntries.map { it.song },
                    isPodcast = true,
                    skipEnsurePlaylistRow = true,
                  )
                },
                onPauseAll = { downloadCoordinator.pauseAll() },
                onResumeAll = { downloadCoordinator.resumeAll() },
                onCancelPending = {
                  downloadCoordinator.cancelPendingForCollection(
                    collectionId = yeCollectionId,
                    songIds = liveJobs[yeCollectionId]?.songIds ?: allEntries.map { it.song.id },
                  )
                },
                onRetryFailed = {
                  downloadCoordinator.enqueueOnlinePlaylist(
                    playlistId = yeCollectionId,
                    title = "Your Episodes",
                    thumbnailUrl = allEntries.firstOrNull()?.song?.thumbnail,
                    initialSongs = allEntries.map { it.song },
                    isPodcast = true,
                    skipEnsurePlaylistRow = true,
                  )
                },
                onConfirmRemoveAll = {
                  downloadCoordinator.removeCollectionDownloads(
                    collectionId = yeCollectionId,
                    songIds = liveJobs[yeCollectionId]?.songIds ?: allEntries.map { it.song.id },
                  )
                },
              )
              Spacer(Modifier.width(8.dp))
            }
            val isQueuePlaying =
              isPlaying && visibleEntries.any { it.song.id == currentMediaMetadata?.id }
            val playEnabled = visibleEntries.isNotEmpty()
            Surface(
              shape = CircleShape,
              color =
                if (playEnabled) Color.White
                else Color.White.copy(alpha = 0.32f),
              modifier =
                Modifier.size(50.dp)
                  .clip(CircleShape)
                  .clickable(enabled = playEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val target =
                      visibleEntries.firstOrNull {
                        val p = episodeProgress[it.song.id]
                        p != null && !p.finished && p.positionMs > 0L
                      } ?: visibleEntries.firstOrNull()
                    target?.let { playOrResumeEntry(it, false) }
                  },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isQueuePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (isQueuePlaying) "Pause" else "Play",
                  tint = Color.Black,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
          }
        }
      }

      // Filter chips (only when there are saved episodes or an active filter/search)
      if (allEntries.isNotEmpty() || unplayedOnly || downloadedOnly || searchQuery.isNotBlank()) {
        item(key = "ye_filters") {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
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
      }

      // Inline search bar
      item(key = "ye_search") {
        AnimatedVisibility(
          visible = isSearching,
          enter = expandVertically() + fadeIn(),
          exit = shrinkVertically() + fadeOut(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.09f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = CadenceTokens.textSecondary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
              if (searchQuery.isEmpty()) {
                Text(
                  text = "Search Your Episodes",
                  color = CadenceTokens.textSecondary,
                  fontSize = 14.sp,
                )
              }
              BasicTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                textStyle = TextStyle(color = CadenceTokens.textPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(CadenceTokens.positive),
                modifier = Modifier.fillMaxWidth(),
              )
            }
            if (searchQuery.isNotEmpty()) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Clear",
                tint = CadenceTokens.textSecondary,
                modifier = Modifier.size(18.dp).clickable { searchQuery = "" },
              )
            }
          }
        }
      }

      // Episode list or clean empty state
      if (visibleEntries.isEmpty()) {
        item(key = "ye_empty") {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 64.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(72.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(emeraldTop.copy(alpha = 0.25f)),
            ) {
              Icon(
                imageVector = Icons.Rounded.Bookmark,
                contentDescription = null,
                tint = CadenceTokens.positive,
                modifier = Modifier.size(34.dp),
              )
            }
            Spacer(Modifier.height(18.dp))
            Text(
              text =
                if (allEntries.isEmpty()) "No saved episodes yet"
                else "No episodes match these filters",
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = CadenceTokens.textPrimary,
              textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
              text =
                if (allEntries.isEmpty()) "Tap + on any podcast episode to save it for later."
                else "Try clearing your search or filters to see all saved episodes.",
              fontSize = 14.sp,
              lineHeight = 20.sp,
              color = CadenceTokens.textSecondary,
              textAlign = TextAlign.Center,
            )
          }
        }
      } else {
        itemsIndexed(
          items = visibleEntries,
          key = { _, entry -> "ye_ep_${entry.song.id}" },
        ) { idx, entry ->
          val ep = entry.song
          val progress = episodeProgress[ep.id]
          val dl = downloads[ep.id]
          val isCurrentActive = currentMediaMetadata?.id == ep.id
          val isCurrentPlaying = isCurrentActive && isPlaying

          PodcastEpisodeCard(
            episode = ep,
            progressFraction = progress?.fraction,
            remainingMs = progress?.remainingMs,
            isFinished = progress?.finished == true,
            isSaved = true,
            downloadState = dl?.state,
            downloadPercent = dl?.percentDownloaded,
            isCurrentPlaying = isCurrentPlaying,
            isCurrentActive = isCurrentActive,
            onCardClick = { detailsSheetEntry = entry },
            onPlayClick = { playOrResumeEntry(entry, false) },
            onToggleSave = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              viewModel.removeEpisode(ep.id)
              showCadenceFeedback(
                message = "Removed from Your Episodes",
                context = context,
                durationMs = 2000L,
              )
            },
            onToggleDownload = { toggleDownloadEpisode(ep) },
            onMoreClick = { actionSheetEntry = entry },
            showDivider = idx < visibleEntries.lastIndex,
          )
        }
      }
    }

    // Sticky collapsing TopAppBar
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .background(topBarBg)
          .statusBarsPadding()
          .height(56.dp)
          .padding(horizontal = 4.dp),
    ) {
      IconButton(onClick = { navController.navigateUp() }) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = Color.White,
        )
      }
      if (isCollapsed) {
        Text(
          text = "Your Episodes",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
      } else {
        Spacer(Modifier.weight(1f))
      }
      if (allEntries.isNotEmpty()) {
        IconButton(
          onClick = {
            isSearching = !isSearching
            if (!isSearching) searchQuery = ""
          },
        ) {
          Icon(
            imageVector = if (isSearching) Icons.Rounded.Close else Icons.Rounded.Search,
            contentDescription = "Search episodes",
            tint = Color.White,
          )
        }
      }
      if (isCollapsed && visibleEntries.isNotEmpty()) {
        val isQueuePlaying =
          isPlaying && visibleEntries.any { it.song.id == currentMediaMetadata?.id }
        Surface(
          shape = CircleShape,
          color = Color.White,
          modifier =
            Modifier.padding(end = 8.dp)
              .size(36.dp)
              .clip(CircleShape)
              .clickable {
                val target =
                  visibleEntries.firstOrNull {
                    val p = episodeProgress[it.song.id]
                    p != null && !p.finished && p.positionMs > 0L
                  } ?: visibleEntries.firstOrNull()
                target?.let { playOrResumeEntry(it, false) }
              },
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isQueuePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isQueuePlaying) "Pause" else "Play",
              tint = Color.Black,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }

  // Action Sheet (⋮)
  actionSheetEntry?.let { entry ->
    val ep = entry.song
    val cleanShowId =
      entry.showBrowseId?.let { raw ->
        if (PodcastPage.isShowBrowseId(raw)) PodcastPage.showId(raw) else raw.removePrefix("MPSP")
      }?.takeIf { it.isNotBlank() }

    CadenceModalSheet(
      onDismissRequest = { actionSheetEntry = null },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
      ) {
        Text(
          text = ep.title,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = CadenceTokens.textPrimary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
        SpotifySheetDivider()
        SpotifySheetRow(
          iconRes = R.drawable.playlist_play,
          label = "Play next",
          onClick = {
            actionSheetEntry = null
            playerConnection.playNext(listOf(ep.toMediaMetadata().toMediaItem()))
            showCadenceFeedback(message = "Playing next", context = context, durationMs = 2000L)
          },
        )
        SpotifySheetRow(
          iconRes = R.drawable.queue_music,
          label = "Add to Queue",
          onClick = {
            actionSheetEntry = null
            playerConnection.addToQueue(listOf(ep.toMediaMetadata().toMediaItem()))
            showCadenceFeedback(message = "Added to Queue", context = context, durationMs = 2000L)
          },
        )
        SpotifySheetRow(
          iconRes = R.drawable.play,
          label = "Watch video",
          onClick = {
            actionSheetEntry = null
            playOrResumeEntry(entry, true)
          },
        )
        SpotifySheetRow(
          iconRes = R.drawable.info,
          label = "Go to episode",
          onClick = {
            actionSheetEntry = null
            detailsSheetEntry = entry
          },
        )
        if (!cleanShowId.isNullOrBlank()) {
          SpotifySheetRow(
            iconRes = R.drawable.radio,
            label = "Go to show",
            onClick = {
              actionSheetEntry = null
              val route =
                if (cleanShowId.startsWith("UC")) "podcast_channel/$cleanShowId"
                else "online_playlist/$cleanShowId"
              navController.navigate(route)
            },
          )
        }
        SpotifySheetDivider()
        SpotifySheetRow(
          iconRes = R.drawable.close,
          label = "Remove from Your Episodes",
          onClick = {
            actionSheetEntry = null
            viewModel.removeEpisode(ep.id)
            showCadenceFeedback(
              message = "Removed from Your Episodes",
              context = context,
              durationMs = 2000L,
            )
          },
        )
      }
    }
  }

  // Shared Episode Details Bottom Sheet
  detailsSheetEntry?.let { entry ->
    PodcastEpisodeDetailsSheet(
      episode = entry.song,
      navController = navController,
      showTitle = entry.showTitle,
      showBrowseId = entry.showBrowseId,
      isSavedOverride = true,
      onToggleSave = {
        viewModel.removeEpisode(entry.song.id)
        detailsSheetEntry = null
        showCadenceFeedback(
          message = "Removed from Your Episodes",
          context = context,
          durationMs = 2000L,
        )
      },
      onPlayOrResume = { _, openVideo -> playOrResumeEntry(entry, openVideo) },
      onToggleDownload = toggleDownloadEpisode,
      onDismiss = { detailsSheetEntry = null },
    )
  }
}
