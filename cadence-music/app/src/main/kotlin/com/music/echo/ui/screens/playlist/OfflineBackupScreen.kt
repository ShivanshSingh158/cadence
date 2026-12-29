package echo.music.iad1tya.ui.screens.playlist

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.datasource.cache.ContentMetadata
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import echo.music.iad1tya.ui.theme.PlayerColorExtractor
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AppBarHeight
import echo.music.iad1tya.constants.OfflineBackupPinnedKey
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.Icon as CadenceIcon
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.LocalSnackbarHostState
import echo.music.iad1tya.ui.component.showLibraryFeedback
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class OfflineFilterChip(val label: String) {
  ALL("All"),
  DOWNLOADED("Downloaded"),
  PLAYED("Played"),
  CHILL("Chill"),
  ENERGETIC("Energetic"),
  VIDEO("Video"),
  EXPLICIT("Explicit"),
}

/**
 * Spotify-exact `Offline Backup` screen combining all pinned Downloads AND 100%-cached played
 * songs from the unified `media_store` cache. Includes `+` (pin to Library), Shuffle, green Play,
 * real data-derived smart filter chips (BPM mood from `BeatInfoEntity` when analyzed), and ultra-
 * clean rows with zero clutter.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun OfflineBackupScreen(
  navController: NavController,
  artistIdFilter: String? = null,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val menuState = LocalMenuState.current
  val snackbarHostState = LocalSnackbarHostState.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val pinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
  val (isPinnedToLibrary, onPinToLibraryChange) =
    rememberPreference(OfflineBackupPinnedKey, defaultValue = false)

  var allOfflineSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
  var bpmBySongId by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
  var artistTitle by remember { mutableStateOf<String?>(null) }
  var artistThumbnailUrl by remember { mutableStateOf<String?>(null) }
  var selectedChip by remember { mutableStateOf(OfflineFilterChip.ALL) }

  LaunchedEffect(pinnedIds, artistIdFilter) {
    withContext(Dispatchers.IO) {
      val mediaStore = downloadUtil.playerCache
      val cachedKeys = runCatching { mediaStore.keys.toSet() }.getOrDefault(emptySet())
      val completeCached =
        cachedKeys.filter { key ->
          val len = ContentMetadata.getContentLength(mediaStore.getContentMetadata(key))
          (len > 0L && mediaStore.isCached(key, 0L, len)) ||
            com.music.echo.playback.ProgressiveTrackBufferer.isMarkedComplete(mediaStore, key)
        }.toSet()
      val candidateIds = (pinnedIds + completeCached).toList()
      val fetched =
        if (candidateIds.isNotEmpty()) {
          runCatching { database.getSongsByIds(candidateIds) }.getOrDefault(emptyList())
        } else emptyList()
      val filtered =
        if (artistIdFilter.isNullOrBlank()) fetched
        else fetched.filter { song -> song.artists.any { it.id == artistIdFilter } }
      val ordered =
        filtered.sortedWith(
          compareByDescending<Song> { it.id in pinnedIds }
            .thenByDescending { it.song.dateDownload ?: it.song.dateModified ?: java.time.LocalDateTime.MIN },
        )
      allOfflineSongs = ordered

      if (!artistIdFilter.isNullOrBlank()) {
        val matchedArtist = ordered.firstOrNull()?.artists?.firstOrNull { it.id == artistIdFilter }
        artistTitle = matchedArtist?.name
        artistThumbnailUrl = matchedArtist?.thumbnailUrl
      }

      val ids = ordered.map { it.id }
      if (ids.isNotEmpty()) {
        val beats = runCatching { database.beatInfos(ids) }.getOrDefault(emptyList())
        bpmBySongId = beats.associate { it.songId to it.bpm }
      }
    }
  }

  val availableChips =
    remember(allOfflineSongs, pinnedIds, bpmBySongId) {
      buildList {
        if (allOfflineSongs.any { it.id in pinnedIds }) add(OfflineFilterChip.DOWNLOADED)
        if (allOfflineSongs.any { it.id !in pinnedIds }) add(OfflineFilterChip.PLAYED)
        if (bpmBySongId.values.any { it > 0f && it < 105f }) add(OfflineFilterChip.CHILL)
        if (bpmBySongId.values.any { it >= 118f }) add(OfflineFilterChip.ENERGETIC)
        if (allOfflineSongs.any { it.song.isVideo }) add(OfflineFilterChip.VIDEO)
        if (allOfflineSongs.any { it.song.explicit }) add(OfflineFilterChip.EXPLICIT)
      }
    }

  val visibleSongs =
    remember(allOfflineSongs, selectedChip, pinnedIds, bpmBySongId) {
      when (selectedChip) {
        OfflineFilterChip.ALL -> allOfflineSongs
        OfflineFilterChip.DOWNLOADED -> allOfflineSongs.filter { it.id in pinnedIds }
        OfflineFilterChip.PLAYED -> allOfflineSongs.filter { it.id !in pinnedIds }
        OfflineFilterChip.CHILL -> allOfflineSongs.filter { (bpmBySongId[it.id] ?: 0f) in 1f..104.9f }
        OfflineFilterChip.ENERGETIC -> allOfflineSongs.filter { (bpmBySongId[it.id] ?: 0f) >= 118f }
        OfflineFilterChip.VIDEO -> allOfflineSongs.filter { it.song.isVideo }
        OfflineFilterChip.EXPLICIT -> allOfflineSongs.filter { it.song.explicit }
      }
    }

  val totalSec = remember(visibleSongs) { visibleSongs.sumOf { it.song.duration.coerceAtLeast(0).toLong() } }
  val durationText =
    remember(totalSec) {
      val hrs = totalSec / 3600
      val mins = (totalSec % 3600) / 60
      if (hrs > 0) "${hrs}h ${mins}min" else "${mins}min"
    }

  val isArtistMode = !artistIdFilter.isNullOrBlank()
  val bg = MaterialTheme.colorScheme.background
  val heroNavy = Color(0xFF1A2559)
  val green = CadenceTokens.positive
  val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
  val topInset = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
  val listState = rememberLazyListState()
  val density = LocalDensity.current
  val fallbackColorInt = MaterialTheme.colorScheme.surfaceVariant.toArgb()

  // Extract artwork-driven dominant color for artist offline mode (exact same gradient as Liked songs!)
  val gradientSourceUrl =
    if (isArtistMode) artistThumbnailUrl ?: allOfflineSongs.firstOrNull()?.thumbnailUrl
    else null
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
      targetValue = rawDominantColor ?: bg,
      animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
      label = "offline_artist_dominant_color",
    )
  val stickyTargetColor =
    remember(isArtistMode, bg, dominantColor, heroNavy) {
      if (isArtistMode) lerp(bg, dominantColor, 0.36f) else lerp(bg, heroNavy, 0.65f)
    }
  val topBarCollapseRangePx = with(density) { 108.dp.toPx() }
  val topBarCollapseProgress: () -> Float =
    remember(listState, topBarCollapseRangePx) {
      {
        if (listState.firstVisibleItemIndex > 0) 1f
        else (listState.firstVisibleItemScrollOffset / topBarCollapseRangePx).coerceIn(0f, 1f)
      }
    }

  val isCurrentPlaying =
    isPlaying && mediaMetadata?.id != null && visibleSongs.any { it.id == mediaMetadata?.id }

  Box(modifier = Modifier.fillMaxSize().background(bg)) {
    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(bottom = bottomInset + 24.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      item(key = "hero", contentType = "hero") {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .background(
                if (isArtistMode) {
                  Brush.verticalGradient(
                    0.0f to dominantColor.copy(alpha = 0.85f),
                    0.45f to dominantColor.copy(alpha = 0.42f),
                    0.82f to bg.copy(alpha = 0.90f),
                    1.0f to bg,
                  )
                } else {
                  Brush.verticalGradient(
                    0f to heroNavy,
                    0.65f to Color(0xFF12172E),
                    1f to bg,
                  )
                },
              )
              .padding(top = topInset + AppBarHeight + 8.dp, start = 16.dp, end = 16.dp, bottom = 12.dp),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            if (!isArtistMode) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.align(Alignment.CenterHorizontally)
                    .size(196.dp)
                    .shadow(16.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                      Brush.linearGradient(
                        listOf(Color(0xFF1B2358), Color(0xFF15193B)),
                      ),
                    ),
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Icon(
                    painter = painterResource(R.drawable.ic_offline_backup),
                    contentDescription = null,
                    tint = Color(0xFF7BF2B7),
                    modifier = Modifier.size(96.dp),
                  )
                  Spacer(Modifier.height(10.dp))
                  Text(
                    text = "Offline Backup",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                  )
                }
              }
              Spacer(Modifier.height(18.dp))
              Text(
                text = "Lose connection without missing a beat.",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.5.sp,
              )
            } else {
              Text(
                text = artistTitle ?: "Offline Songs",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Spacer(Modifier.height(4.dp))
            Text(
              text = "${visibleSongs.size} songs • $durationText",
              color = Color.White.copy(alpha = 0.65f),
              fontSize = 13.sp,
            )

            Spacer(Modifier.height(14.dp))

            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (!isArtistMode) {
                MaterialIconButton(
                  onClick = {
                    val next = !isPinnedToLibrary
                    onPinToLibraryChange(next)
                    showLibraryFeedback(
                      message = if (next) "Offline Backup added to Your Library" else "Removed from Your Library",
                      snackbarHostState = snackbarHostState,
                      scope = scope,
                      context = context,
                    )
                  },
                ) {
                  Icon(
                    painter = painterResource(if (isPinnedToLibrary) R.drawable.check else R.drawable.add_circle),
                    contentDescription = if (isPinnedToLibrary) "In Library" else "Add to Library",
                    tint = if (isPinnedToLibrary) green else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(26.dp),
                  )
                }
              }

              Spacer(Modifier.weight(1f))

              if (visibleSongs.isNotEmpty()) {
                MaterialIconButton(
                  onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    playerConnection.playShuffledQueue(
                      ListQueue(
                        title = if (isArtistMode) (artistTitle ?: "Offline") else "Offline Backup",
                        items = visibleSongs.shuffled().map { it.toMediaItem() },
                      ),
                    )
                  },
                ) {
                  Icon(
                    painter = painterResource(R.drawable.shuffle),
                    contentDescription = "Shuffle",
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(24.dp),
                  )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                  onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (isCurrentPlaying) {
                      playerConnection.player.pause()
                    } else {
                      playerConnection.playQueue(
                        ListQueue(
                          title = if (isArtistMode) (artistTitle ?: "Offline") else "Offline Backup",
                          items = visibleSongs.map { it.toMediaItem() },
                          startIndex = 0,
                        ),
                      )
                    }
                  },
                  shape = CircleShape,
                  color = green,
                  contentColor = Color.Black,
                  modifier = Modifier.size(52.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      painter = painterResource(if (isCurrentPlaying) R.drawable.pause else R.drawable.play),
                      contentDescription = "Play",
                      modifier = Modifier.size(24.dp),
                    )
                  }
                }
              }
            }

            if (availableChips.isNotEmpty()) {
              Spacer(Modifier.height(12.dp))
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
              ) {
                availableChips.forEach { chip ->
                  val active = selectedChip == chip
                  Surface(
                    shape = CircleShape,
                    color = if (active) green else Color.White.copy(alpha = 0.11f),
                    border = if (active) null else BorderStroke(0.5.dp, Color.White.copy(alpha = 0.12f)),
                    onClick = {
                      selectedChip = if (active) OfflineFilterChip.ALL else chip
                    },
                  ) {
                    Text(
                      text = chip.label,
                      color = if (active) Color.Black else Color.White,
                      fontSize = 13.sp,
                      fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      if (visibleSongs.isEmpty()) {
        item(key = "empty", contentType = "empty_state") {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp, horizontal = 24.dp),
          ) {
            Text(
              text = "Play or download songs while online and they'll appear here ready for offline listening.",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 14.sp,
            )
          }
        }
      } else {
        itemsIndexed(
          items = visibleSongs,
          key = { _, s -> s.id },
          contentType = { _, _ -> "offline_song" },
        ) { idx, song ->
          val active = song.id == mediaMetadata?.id
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .combinedClickable(
                  onClick = {
                    if (active) playerConnection.togglePlayPause()
                    else {
                      playerConnection.playQueue(
                        ListQueue(
                          title = if (isArtistMode) (artistTitle ?: "Offline") else "Offline Backup",
                          items = visibleSongs.map { it.toMediaItem() },
                          startIndex = idx,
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
              modifier = Modifier.size(50.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF1F1F24)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = song.song.title,
                color = if (active) green else MaterialTheme.colorScheme.onSurface,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(2.dp))
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (song.id in pinnedIds) {
                  CadenceIcon.Download(
                    state = androidx.media3.exoplayer.offline.Download.STATE_COMPLETED,
                    percentDownloaded = 100f,
                    isPinned = true,
                  )
                }
                if (song.song.explicit) {
                  CadenceIcon.Explicit(tint = MaterialTheme.colorScheme.onSurfaceVariant, trailingSpacing = 5.dp)
                }
                Text(
                  text = song.artists.joinToString(", ") { it.name }.ifBlank { song.song.albumName.orEmpty() },
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 13.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            MaterialIconButton(
              onClick = {
                menuState.show {
                  SongMenu(
                    originalSong = song,
                    navController = navController,
                    onDismiss = menuState::dismiss,
                  )
                }
              },
              modifier = Modifier.size(44.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = "More options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }

    // Collapsing sticky top bar (matches ArtistSongsScreen Liked songs!)
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .drawBehind {
            val a = topBarCollapseProgress()
            if (a > 0.005f) {
              drawRect(color = stickyTargetColor.copy(alpha = a))
            }
          }
          .statusBarsPadding()
          .height(AppBarHeight)
          .padding(horizontal = 4.dp),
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
        text = if (isArtistMode) artistTitle.orEmpty() else "Offline Backup",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
          Modifier.weight(1f)
            .padding(end = 16.dp)
            .graphicsLayer {
              alpha = ((topBarCollapseProgress() - 0.55f) / 0.45f).coerceIn(0f, 1f)
            },
      )
    }
  }
}
