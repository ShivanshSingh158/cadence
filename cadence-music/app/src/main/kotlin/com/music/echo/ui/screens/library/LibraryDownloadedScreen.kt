package echo.music.iad1tya.ui.screens.library

import android.text.format.Formatter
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadCoordinator
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.SongSortType
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.CollectionDownloadAggregate
import echo.music.iad1tya.playback.CollectionDownloadJob
import echo.music.iad1tya.playback.CollectionDownloadStatus
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.Icon as CadenceIcon
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.PlaylistThumbnail
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.viewmodels.LibraryMixViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class DownloadedCollectionEntry(
  val job: CollectionDownloadJob,
  val aggregate: CollectionDownloadAggregate,
  val route: String,
  val thumbnails: List<String>,
  val subtitle: String,
)

private enum class DownloadedSubFilter(val label: String) {
  ALL("All"),
  PLAYLISTS("Playlists"),
  SONGS("Songs"),
  EPISODES("Episodes"),
  AUTO("Auto"),
  CACHED("Cached"),
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryDownloadedScreen(
  navController: NavController,
  searchQuery: String = "",
  initialFilter: String? = null,
  mixViewModel: LibraryMixViewModel = hiltViewModel(),
  cacheViewModel: echo.music.iad1tya.viewmodels.CachePlaylistViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = LocalDownloadCoordinator.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val downloads by downloadUtil.downloads.collectAsStateWithLifecycle()
  val pinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
  val pinnedEntities by
    remember(database) { database.pinnedDownloadDao.observeAll() }
      .collectAsStateWithLifecycle(initialValue = emptyList())
  val autoDownloadedIds =
    remember(pinnedEntities) {
      pinnedEntities.filter { it.isAutoDownload }.map { it.mediaId }.toSet()
    }
  val cachedSongs by cacheViewModel.cachedSongs.collectAsStateWithLifecycle()
  var subFilter by remember(initialFilter) {
    mutableStateOf(
      when (initialFilter?.lowercase()) {
        "episodes" -> DownloadedSubFilter.EPISODES
        "playlists" -> DownloadedSubFilter.PLAYLISTS
        "songs" -> DownloadedSubFilter.SONGS
        "auto" -> DownloadedSubFilter.AUTO
        "cached" -> DownloadedSubFilter.CACHED
        else -> DownloadedSubFilter.ALL
      },
    )
  }
  val dlListState = androidx.compose.foundation.lazy.rememberLazyListState()
  LaunchedEffect(subFilter, searchQuery) {
    if (dlListState.firstVisibleItemIndex > 0) dlListState.scrollToItem(0)
  }
  val jobs by downloadCoordinator.jobs.collectAsStateWithLifecycle()
  val playlists by mixViewModel.playlists.collectAsStateWithLifecycle()
  val albums by mixViewModel.albums.collectAsStateWithLifecycle()

  val allDownloadedSongs by
    remember(database) {
      database.downloadedSongs(SongSortType.CREATE_DATE, true)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

  val allOfflineIds =
    remember(allDownloadedSongs, pinnedIds, downloads) {
      buildSet {
        allDownloadedSongs.forEach { add(it.id) }
        addAll(pinnedIds)
        downloads.values
          .filter { it.state == Download.STATE_COMPLETED }
          .forEach { add(it.request.id) }
      }
    }

  val allOfflineSongs by
    remember(allOfflineIds) {
      database.getSongsByIdsFlow(allOfflineIds.toList())
    }.collectAsStateWithLifecycle(initialValue = allDownloadedSongs)

  val normalizedQuery = searchQuery.trim()
  val filteredCachedSongs =
    remember(cachedSongs, normalizedQuery) {
      if (normalizedQuery.isBlank()) cachedSongs
      else cachedSongs.filter { song ->
        song.song.title.contains(normalizedQuery, ignoreCase = true) ||
          song.artists.any { it.name.contains(normalizedQuery, ignoreCase = true) }
      }
    }
  val visibleSongs =
    remember(allOfflineSongs, autoDownloadedIds, subFilter, normalizedQuery) {
      val base =
        allOfflineSongs.sortedByDescending { it.song.dateDownload ?: java.time.LocalDateTime.MIN }
      val scoped =
        when (subFilter) {
          DownloadedSubFilter.AUTO -> base.filter { it.id in autoDownloadedIds }
          DownloadedSubFilter.SONGS -> base.filter { it.id !in autoDownloadedIds }
          DownloadedSubFilter.EPISODES ->
            base.filter { s ->
              val durationMs = s.song.duration * 1000L
              if (durationMs in 1 until 10 * 60_000L && s.artists.none { it.id.startsWith("UC") }) {
                false
              } else {
                echo.music.iad1tya.utils.PodcastProgress.get(s.id) != null ||
                  s.artists.any { it.id.startsWith("UC") && durationMs >= 10 * 60_000L } ||
                  echo.music.iad1tya.utils.PodcastProgress.isPodcastPlayback(
                    echo.music.iad1tya.models.MediaMetadata(
                      id = s.id,
                      title = s.song.title,
                      artists = s.artists.map { echo.music.iad1tya.models.MediaMetadata.Artist(it.id, it.name) },
                      duration = s.song.duration,
                      thumbnailUrl = s.thumbnailUrl,
                    ),
                    durationMs,
                  )
              }
            }
          DownloadedSubFilter.PLAYLISTS,
          DownloadedSubFilter.CACHED,
          -> emptyList()
          DownloadedSubFilter.ALL -> base
        }
      if (normalizedQuery.isBlank()) scoped
      else {
        scoped.filter { song ->
          song.song.title.contains(normalizedQuery, ignoreCase = true) ||
            song.artists.any { it.name.contains(normalizedQuery, ignoreCase = true) }
        }
      }
    }

  var offlineBytes by remember { mutableLongStateOf(0L) }
  LaunchedEffect(allOfflineIds) {
    offlineBytes =
      withContext(Dispatchers.IO) {
        downloadUtil.totalOfflineBytes(allOfflineIds)
  
    }
  }

  val liveKnownShowTypes by
    remember {
      echo.music.iad1tya.utils.PodcastShowStore.currentInstance()?.knownShowTypeIds
        ?: kotlinx.coroutines.flow.flowOf(emptySet())
    }.collectAsStateWithLifecycle(initialValue = emptySet())
  val liveFollowedShowKeys by
    echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
  var fallbackPrefShowIds by remember { mutableStateOf<Set<String>>(emptySet()) }
  LaunchedEffect(liveKnownShowTypes, liveFollowedShowKeys) {
    if (liveKnownShowTypes.isEmpty() && liveFollowedShowKeys.isEmpty()) {
      fallbackPrefShowIds =
        withContext(Dispatchers.IO) {
          val prefs =
            context.getSharedPreferences("podcast_shows", android.content.Context.MODE_PRIVATE)
          buildSet {
            addAll(prefs.getStringSet("known_show_type_ids", emptySet()).orEmpty())
            addAll(prefs.getStringSet("ids", emptySet()).orEmpty())
          }
        }
    }
  }
  val prefShowIds =
    remember(liveKnownShowTypes, liveFollowedShowKeys, fallbackPrefShowIds) {
      if (liveKnownShowTypes.isNotEmpty() || liveFollowedShowKeys.isNotEmpty()) {
        liveKnownShowTypes + liveFollowedShowKeys
      } else {
        fallbackPrefShowIds
      }
    }

  val collectionEntries =
    remember(jobs, downloads, pinnedIds, playlists, albums, normalizedQuery) {
      val playlistMap = playlists.associateBy { it.id }
      val playlistBrowseMap =
        playlists.mapNotNull { pl -> pl.playlist.browseId?.let { it to pl } }.toMap()
      val albumMap = albums.associateBy { it.id }
      jobs.values
        .mapNotNull { job ->
          val agg =
            downloadCoordinator.aggregateFor(
              collectionId = job.collectionId,
              songIds = job.songIds,
              downloads = downloads,
              pinnedIds = pinnedIds,
            )
          if (
            agg.status == CollectionDownloadStatus.IDLE &&
              agg.completedCount == 0 &&
              agg.queuedCount == 0
          ) {
            return@mapNotNull null
          }
          if (normalizedQuery.isNotBlank() && !job.title.contains(normalizedQuery, ignoreCase = true)) {
            return@mapNotNull null
          }
          val matchedPlaylist =
            playlistMap[job.collectionId]
              ?: playlistBrowseMap[job.collectionId]
              ?: playlistBrowseMap["spotify:${job.collectionId.removePrefix("SP_")}"]
          val matchedAlbum = albumMap[job.collectionId]

          val route =
            when {
              job.collectionKind == "spotify_playlist" || job.collectionId.startsWith("SP_") -> {
                val spId = job.collectionId.removePrefix("SP_")
                val encTitle = android.net.Uri.encode(job.title)
                val encCover = android.net.Uri.encode(job.thumbnailUrl.orEmpty())
                "spotify_playlist/$spId?title=$encTitle&cover=$encCover"
              }
              matchedAlbum != null -> LibraryClassifier.albumRoute(matchedAlbum.id)
              matchedPlaylist != null -> LibraryClassifier.playlistRoute(matchedPlaylist.playlist, prefShowIds)
              job.collectionId.startsWith("auto_") -> {
                val type = job.collectionId.removePrefix("auto_").lowercase()
                "auto_playlist/$type"
              }
              else -> "online_playlist/${job.collectionId}"
            }

          val thumbs =
            matchedPlaylist?.thumbnails?.takeIf { it.isNotEmpty() }
              ?: listOfNotNull(matchedAlbum?.album?.thumbnailUrl ?: job.thumbnailUrl)

          val kindLabel =
            when {
              matchedAlbum != null -> "Album"
              job.collectionKind == "podcast" -> "Podcast"
              else -> "Playlist"
            }
          val subtitle =
            when (agg.status) {
              CollectionDownloadStatus.PREPARING -> "$kindLabel • Preparing…"
              CollectionDownloadStatus.DOWNLOADING ->
                "$kindLabel • Downloading ${agg.completedCount}/${agg.totalCount}"
              CollectionDownloadStatus.PAUSED ->
                "$kindLabel • Paused ${agg.completedCount}/${agg.totalCount}"
              CollectionDownloadStatus.PARTIAL_OR_FAILED ->
                "$kindLabel • ${agg.completedCount}/${agg.totalCount} ready"
              else -> "$kindLabel • ${agg.completedCount} songs"
            }
          DownloadedCollectionEntry(
            job = job,
            aggregate = agg,
            route = route,
            thumbnails = thumbs,
            subtitle = subtitle,
          )
        }
        .sortedByDescending {
          when (it.aggregate.status) {
            CollectionDownloadStatus.DOWNLOADING,
            CollectionDownloadStatus.PREPARING -> 2
            CollectionDownloadStatus.PAUSED,
            CollectionDownloadStatus.PARTIAL_OR_FAILED -> 1
            else -> 0
          }
        }
    }

  val activeJobs =
    remember(collectionEntries) {
      collectionEntries.filter {
        it.aggregate.status == CollectionDownloadStatus.DOWNLOADING ||
          it.aggregate.status == CollectionDownloadStatus.PREPARING ||
          it.aggregate.status == CollectionDownloadStatus.PAUSED
      }
    }
  val activeCompletedSum = activeJobs.sumOf { it.aggregate.completedCount }
  val activeTotalSum = activeJobs.sumOf { it.aggregate.totalCount }.coerceAtLeast(1)
  val activeAnyPaused = activeJobs.any { it.aggregate.status == CollectionDownloadStatus.PAUSED }
  val activeProgress =
    if (activeJobs.isEmpty()) 0f
    else activeJobs.map { it.aggregate.progressFraction }.average().toFloat().coerceIn(0f, 1f)

  var pendingRemoveCollection by remember { mutableStateOf<DownloadedCollectionEntry?>(null) }
  var showClearAllDialog by remember { mutableStateOf(false) }

  val bottomPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
  val isEmpty = collectionEntries.isEmpty() && allOfflineSongs.isEmpty() && cachedSongs.isEmpty()
  val showCollectionsSection =
    (subFilter == DownloadedSubFilter.ALL || subFilter == DownloadedSubFilter.PLAYLISTS) &&
      collectionEntries.isNotEmpty()
  val showSongsSection =
    (subFilter == DownloadedSubFilter.ALL ||
      subFilter == DownloadedSubFilter.SONGS ||
      subFilter == DownloadedSubFilter.EPISODES ||
      subFilter == DownloadedSubFilter.AUTO) &&
      visibleSongs.isNotEmpty()
  val showCachedSection = subFilter == DownloadedSubFilter.CACHED
  val green = CadenceTokens.positive

  if (isEmpty) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.fillMaxSize().padding(bottom = bottomPadding),
    ) {
      EmptyPlaceholder(
        icon = R.drawable.download,
        text = "No downloaded music yet",
      )

    }
  } else {
    Box(modifier = Modifier.fillMaxSize()) {
      LazyColumn(
        state = dlListState,
        contentPadding = PaddingValues(top = 0.dp, bottom = bottomPadding + 24.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
      // Borderless Spotify-style Downloaded Music header (smooth eased emerald glow, no hard cut)
      item(key = "offline_summary") {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                  0.00f to Color.Transparent,
                  0.18f to green.copy(alpha = 0.10f),
                  0.45f to green.copy(alpha = 0.08f),
                  0.75f to green.copy(alpha = 0.03f),
                  1.00f to Color.Transparent,
                ),
              )
              .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size(40.dp).clip(CircleShape).background(green),
            ) {
              Icon(
                painter = painterResource(R.drawable.download),
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Downloaded Music",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
              )
              val countLabel =
                pluralStringResource(R.plurals.n_song, allOfflineIds.size, allOfflineIds.size)
              val sizeLabel =
                if (offlineBytes > 0L) " • ${Formatter.formatShortFileSize(context, offlineBytes)}"
                else ""
              Text(
                text = "$countLabel$sizeLabel",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
              )
            }
            if (allOfflineIds.isNotEmpty()) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { showClearAllDialog = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.delete),
                    contentDescription = "Clear downloads",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                  )
                  Text(
                    text = "Clear",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.5.sp,
                  )
                }
              }
            }
          }

          if (visibleSongs.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = {
                  playerConnection.playQueue(
                    ListQueue(
                      title = "Downloaded Songs",
                      items = visibleSongs.map { it.toMediaItem() },
                    ),
                  )
                },
                colors = ButtonDefaults.buttonColors(containerColor = green, contentColor = Color.Black),
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 0.dp),
                modifier = Modifier.weight(1f).height(42.dp),
              ) {
                Icon(
                  painter = painterResource(R.drawable.play),
                  contentDescription = null,
                  modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text("Play", fontWeight = FontWeight.Bold, fontSize = 14.sp)
              }
              Button(
                onClick = {
                  playerConnection.playShuffledQueue(
                    ListQueue(
                      title = "Downloaded Songs",
                      items = visibleSongs.shuffled().map { it.toMediaItem() },
                    ),
                  )
                },
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                  ),
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 0.dp),
                modifier = Modifier.weight(1f).height(42.dp),
              ) {
                Icon(
                  painter = painterResource(R.drawable.shuffle),
                  contentDescription = null,
                  modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text("Shuffle", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              }
            }
          }
        }
      }

      // Contextual sub-filter chips: All · Playlists · Songs · Auto · Cached
      item(key = "downloaded_sub_chips") {
        androidx.compose.foundation.lazy.LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          items(DownloadedSubFilter.entries, key = { it.name }) { chip ->
            val selected = subFilter == chip
            androidx.compose.material3.FilterChip(
              selected = selected,
              onClick = { subFilter = chip },
              label = {
                Text(
                  text = chip.label,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
              },
              shape = CircleShape,
              colors =
                androidx.compose.material3.FilterChipDefaults.filterChipColors(
                  selectedContainerColor = green,
                  selectedLabelColor = Color.Black,
                ),
            )
          }
        }
      }

      // Live active downloads banner (only visible while downloading / preparing / paused)
      if (activeJobs.isNotEmpty()) {
        item(key = "active_downloads_banner") {
          Surface(
            color = green.copy(alpha = 0.12f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text =
                    if (activeAnyPaused) "Paused · $activeCompletedSum of $activeTotalSum"
                    else "Downloading · $activeCompletedSum of $activeTotalSum",
                  color = MaterialTheme.colorScheme.onSurface,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.weight(1f),
                )
                TextButton(
                  onClick = {
                    if (activeAnyPaused) downloadCoordinator.resumeAll()
                    else downloadCoordinator.pauseAll()
                  },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                  Text(
                    text = if (activeAnyPaused) "Resume" else "Pause",
                    color = green,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                  )
                }
                TextButton(
                  onClick = {
                    activeJobs.forEach { entry ->
                      downloadCoordinator.cancelPendingForCollection(
                        entry.job.collectionId,
                        entry.job.songIds,
                      )
                    }
                  },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                  Text(
                    text = "Cancel",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                  )
                }
              }
              LinearProgressIndicator(
                progress = { activeProgress },
                color = green,
                trackColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
              )
            }
          }
        }
      }

      // Playlists & Albums section
      if (showCollectionsSection) {
        item(key = "collections_header", contentType = "section_header") {
          Text(
            text = "Playlists & Albums",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          )
        }
        items(
          items = collectionEntries,
          key = { "col_${it.job.collectionId}" },
          contentType = { "collection_row" },
        ) { entry ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .combinedClickable(
                  onClick = { navController.navigate(entry.route) },
                  onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    pendingRemoveCollection = entry
                  },
                )
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
          ) {
            PlaylistThumbnail(
              thumbnails = entry.thumbnails,
              size = 54.dp,
              shape = RoundedCornerShape(6.dp),
              placeHolder = {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.fillMaxSize().background(CadenceTokens.surfaceElevated),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.music_note),
                    contentDescription = null,
                    tint = CadenceTokens.textSecondary,
                    modifier = Modifier.size(22.dp),
                  )
                }
              },
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = entry.job.title,
                color = CadenceTokens.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(2.dp))
              Row(verticalAlignment = Alignment.CenterVertically) {
                CadenceIcon.Download(
                  state =
                    when (entry.aggregate.status) {
                      CollectionDownloadStatus.COMPLETED -> Download.STATE_COMPLETED
                      CollectionDownloadStatus.DOWNLOADING,
                      CollectionDownloadStatus.PREPARING -> Download.STATE_DOWNLOADING
                      else -> Download.STATE_QUEUED
                    },
                  percentDownloaded = entry.aggregate.progressFraction * 100f,
                  isPinned = entry.aggregate.status == CollectionDownloadStatus.COMPLETED,
                )
                Text(
                  text = entry.subtitle,
                  color = CadenceTokens.textSecondary,
                  fontSize = 13.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            IconButton(onClick = { pendingRemoveCollection = entry }) {
              Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = stringResource(R.string.more_options),
                tint = CadenceTokens.textSecondary,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }

      // Songs / Auto-downloaded section
      if (showSongsSection) {
        item(key = "songs_header", contentType = "section_header") {
          Text(
            text = if (subFilter == DownloadedSubFilter.AUTO) "Auto-downloaded" else "Songs",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
          )
        }
        itemsIndexed(
          items = visibleSongs,
          key = { _, song -> "song_${song.id}" },
          contentType = { _, _ -> "downloaded_song" },
        ) { index, song ->
          val isActive = song.id == mediaMetadata?.id
          val rowDl = downloads[song.id]
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .combinedClickable(
                  onClick = {
                    if (isActive) {
                      playerConnection.togglePlayPause()
                    } else {
                      playerConnection.playQueue(
                        ListQueue(
                          title = "Downloaded Songs",
                          items = visibleSongs.map { it.toMediaItem() },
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
                )
                .padding(start = 16.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
          ) {
            AsyncImage(
              model = song.thumbnailUrl,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(48.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = song.song.title,
                color = if (isActive && isPlaying) green else if (isActive) green else CadenceTokens.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(2.dp))
              Row(verticalAlignment = Alignment.CenterVertically) {
                CadenceIcon.Download(
                  state = rowDl?.state ?: Download.STATE_COMPLETED,
                  percentDownloaded = rowDl?.percentDownloaded ?: 100f,
                  isPinned = song.id in pinnedIds || rowDl?.state == Download.STATE_COMPLETED,
                )
                if (song.song.explicit) {
                  CadenceIcon.Explicit(tint = CadenceTokens.textSecondary)
                }
                Text(
                  text = song.artists.joinToString(", ") { it.name },
                  color = CadenceTokens.textSecondary,
                  fontSize = 13.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            IconButton(
              onClick = {
                menuState.show {
                  SongMenu(
                    originalSong = song,
                    navController = navController,
                    onDismiss = menuState::dismiss,
                  )
                }
              },
            ) {
              Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = stringResource(R.string.more_options),
                tint = CadenceTokens.textSecondary,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
      if (showCachedSection) {
        item(key = "cached_header", contentType = "section_header") {
          Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
              text = "Temporary Cache",
              color = MaterialTheme.colorScheme.onSurface,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Recently played songs stored temporarily — safe to clear in Storage Settings.",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 12.5.sp,
            )
          }
        }
        if (filteredCachedSongs.isEmpty()) {
          item(key = "cached_empty", contentType = "empty_state") {
            Text(
              text = "No temporary cached songs right now.",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 14.sp,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
            )
          }
        } else {
          itemsIndexed(
            items = filteredCachedSongs,
            key = { _, song -> "cached_${song.id}" },
            contentType = { _, _ -> "cached_song" },
          ) { index, song ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .combinedClickable(
                    onClick = {
                      playerConnection.playQueue(
                        ListQueue(
                          title = "Cached Songs",
                          items = filteredCachedSongs.map { it.toMediaItem() },
                          startIndex = index,
                        ),
                      )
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
                  )
                  .padding(start = 16.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            ) {
              AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                  Modifier.size(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = song.song.title,
                  color = CadenceTokens.textPrimary,
                  fontSize = 15.5.sp,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "Temporary cache • ${song.artists.joinToString(", ") { it.name }}",
                  color = CadenceTokens.textSecondary,
                  fontSize = 13.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = {
                  menuState.show {
                    SongMenu(
                      originalSong = song,
                      navController = navController,
                      onDismiss = menuState::dismiss,
                    )
                  }
                },
              ) {
                Icon(
                  painter = painterResource(R.drawable.more_vert),
                  contentDescription = stringResource(R.string.more_options),
                  tint = CadenceTokens.textSecondary,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    }
      SpotifyFastScroller(
        lazyListState = dlListState,
        itemCount = if (subFilter == DownloadedSubFilter.CACHED) filteredCachedSongs.size else visibleSongs.size,
        headerItemCount = 2,
        resetKey = Pair(subFilter, normalizedQuery),
        labelForIndex = { idx ->
          if (subFilter == DownloadedSubFilter.CACHED) {
            filteredCachedSongs.getOrNull(idx)?.song?.title?.firstOrNull()?.uppercaseChar()?.toString()
          } else {
            visibleSongs.getOrNull(idx)?.song?.title?.firstOrNull()?.uppercaseChar()?.toString()
          }
        },
      )
    }
  }

  pendingRemoveCollection?.let { entry ->
    DefaultDialog(
      onDismiss = { pendingRemoveCollection = null },
      title = { Text("Remove downloads?", fontWeight = FontWeight.SemiBold) },
      buttons = {
        TextButton(onClick = { pendingRemoveCollection = null }) { Text("Cancel") }
        TextButton(
          onClick = {
            downloadCoordinator.removeCollectionDownloads(
              collectionId = entry.job.collectionId,
              songIds = entry.job.songIds,
            )
            pendingRemoveCollection = null
          },
        ) {
          Text("Remove", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
        }
      },
    ) {
      Text(
        text = "Remove downloaded songs for \"${entry.job.title}\"? You can still stream it online.",
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

    }
  }

  if (showClearAllDialog) {
    DefaultDialog(
      onDismiss = { showClearAllDialog = false },
      title = { Text("Clear all downloads?", fontWeight = FontWeight.SemiBold) },
      buttons = {
        TextButton(onClick = { showClearAllDialog = false }) { Text("Cancel") }
        TextButton(
          onClick = {
            downloadCoordinator.clearAllDownloads(allOfflineIds)
            showClearAllDialog = false
          },
        ) {
          Text("Clear all", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
        }
      },
    ) {
      Text(
        text = "Remove all ${allOfflineIds.size} downloaded song(s) from this device?",
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

    }
  }
}
