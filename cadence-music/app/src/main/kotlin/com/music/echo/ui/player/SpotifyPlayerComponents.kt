package echo.music.iad1tya.ui.player

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.pages.ArtistPage
import dagger.hilt.android.EntryPointAccessors
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.db.entities.LyricsEntity
import echo.music.iad1tya.lyrics.LyricsUtils.parseLyrics
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.ui.component.shimmer.TextPlaceholder
import echo.music.iad1tya.ui.theme.CadenceTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object ArtistInfoCacheStore {
  val cache = android.util.LruCache<String, ArtistPage>(32)

  init {
    echo.music.iad1tya.utils.DevicePerformanceGovernor.registerTrimListener {
      cache.evictAll()
    }
  }
}

private val artistInfoCache get() = ArtistInfoCacheStore.cache

/**
 * Extracts a rich, readable Spotify-style card color from a track's artwork palette.
 */
fun extractSpotifyLyricsCardColor(palette: Palette, fallback: Color = Color(0xFF243249)): Color {
  val raw =
    palette.vibrantSwatch?.rgb
      ?: palette.darkVibrantSwatch?.rgb
      ?: palette.mutedSwatch?.rgb
      ?: palette.darkMutedSwatch?.rgb
      ?: palette.dominantSwatch?.rgb
      ?: return fallback

  val hsl = FloatArray(3)
  ColorUtils.colorToHSL(raw, hsl)
  // Keep hue subtly echoed yet deep & muted to match Cadence Quiet Premium dark surfaces
  hsl[1] = hsl[1].coerceIn(0.18f, 0.36f)
  hsl[2] = hsl[2].coerceIn(0.12f, 0.19f)
  return Color(ColorUtils.HSLToColor(hsl))
}

/**
 * Always-present Spotify-style dynamic colored Lyrics card peeking beneath the player controls.
 */
@Composable
fun SpotifyLyricsCard(
  mediaMetadata: MediaMetadata,
  accentColor: Color,
  positionProvider: () -> Long,
  onOpenFullLyrics: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
  val context = LocalContext.current
  val database = LocalDatabase.current
  val coroutineScope = rememberCoroutineScope()

  // Animate background smoothly when switching tracks
  val topCardColor by
    animateColorAsState(
      targetValue = accentColor,
      animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.colorCrossfadeSpec(),
      label = "lyricsCardTopColor",
    )
  val bottomCardColor by
    animateColorAsState(
      targetValue =
        Color(
          ColorUtils.blendARGB(
            accentColor.toArgb(),
            Color.Black.toArgb(),
            0.34f,
          ),
        ),
      animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.colorCrossfadeSpec(),
      label = "lyricsCardBottomColor",
    )

  // Auto-fetch lyrics in the background so the card fills automatically (cancelled cleanly on track change)
  LaunchedEffect(mediaMetadata.id, currentLyrics) {
    if (currentLyrics == null) {
      delay(350)
      withContext(Dispatchers.IO) {
        try {
          val existing = database.lyrics(mediaMetadata.id).firstOrNull()
          if (existing != null) return@withContext
          val entryPoint =
            EntryPointAccessors.fromApplication(
              context.applicationContext,
              echo.music.iad1tya.di.LyricsHelperEntryPoint::class.java,
            )
          val lyricsHelper = entryPoint.lyricsHelper()
          val fetched = lyricsHelper.getLyrics(mediaMetadata)
          if (!fetched.isTransientFailure) {
            database.query {
              upsert(
                LyricsEntity(
                  mediaMetadata.id,
                  fetched.lyrics ?: "",
                  fetched.providerName,
                ),
              )
            }
          }
        } catch (_: Exception) {
          // Ignore network errors silently; card stays visible with clean empty state
        }
      }
    }
  }

  val lyricsText = remember(currentLyrics) { currentLyrics?.lyrics?.trim() }
  val isLoading = currentLyrics == null
  val isNotFound =
    lyricsText.isNullOrEmpty() || lyricsText == LyricsEntity.LYRICS_NOT_FOUND
  val syncedLines =
    remember(lyricsText) {
      if (lyricsText.isNullOrEmpty() || lyricsText == LyricsEntity.LYRICS_NOT_FOUND) {
        emptyList()
      } else {
        parseLyrics(lyricsText).filter { it.text.isNotBlank() }
      }
    }
  val hasSyncedTimestamps =
    remember(syncedLines) { syncedLines.any { it.time > 0L } }
  val plainLines =
    remember(lyricsText, hasSyncedTimestamps) {
      if (lyricsText.isNullOrEmpty() || lyricsText == LyricsEntity.LYRICS_NOT_FOUND || hasSyncedTimestamps) {
        emptyList()
      } else {
        lyricsText.lines().map { it.trim() }.filter { it.isNotEmpty() }
      }
    }

  val budget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
  val isCardPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()
  var currentPosition by remember { mutableLongStateOf(0L) }
  LaunchedEffect(
    mediaMetadata.id,
    hasSyncedTimestamps,
    budget.isPlayerSheetOpen,
    budget.isLifecycleStarted,
    isCardPlaying,
  ) {
    if (!hasSyncedTimestamps || !budget.isPlayerSheetOpen || !budget.isLifecycleStarted) {
      return@LaunchedEffect
    }
    currentPosition = positionProvider()
    if (!isCardPlaying) return@LaunchedEffect
    while (isActive) {
      currentPosition = positionProvider()
      delay(200L)
    }
  }

  val activeLineIndex =
    remember(currentPosition, syncedLines, hasSyncedTimestamps) {
      if (!hasSyncedTimestamps || syncedLines.isEmpty()) 0
      else syncedLines.indexOfLast { it.time <= currentPosition }.coerceAtLeast(0)
    }

  val listState = rememberLazyListState()
  LaunchedEffect(activeLineIndex, mediaMetadata.id, hasSyncedTimestamps) {
    if (hasSyncedTimestamps && syncedLines.isNotEmpty()) {
      runCatching {
        listState.animateScrollToItem(
          index = (activeLineIndex - 1).coerceAtLeast(0),
        )
      }
    }
  }

  val openShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  val shareSnippet = {
    val activeText =
      if (hasSyncedTimestamps) syncedLines.getOrNull(activeLineIndex)?.text
      else plainLines.firstOrNull()
    val artistNames = mediaMetadata.artists.joinToString(", ") { it.name }
    if (openShareSheet != null) {
      openShareSheet(
        echo.music.iad1tya.ui.component.CadenceShareTarget.Song(
          id = mediaMetadata.id,
          title = mediaMetadata.title,
          subtitle = artistNames,
          thumbnailUrl = mediaMetadata.thumbnailUrl,
          quoteSnippet = activeText.orEmpty(),
          durationMs = mediaMetadata.duration * 1000L,
          openInQuoteMode = !activeText.isNullOrBlank(),
        ),
      )
    } else {
      val shareBody =
        if (!activeText.isNullOrBlank()) {
          "\"$activeText\"\n— ${mediaMetadata.title}${if (artistNames.isNotBlank()) " • $artistNames" else ""}"
        } else {
          "${mediaMetadata.title}${if (artistNames.isNotBlank()) " — $artistNames" else ""}"
        }
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, shareBody)
        }
      context.startActivity(Intent.createChooser(intent, "Share lyrics"))
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(
          Brush.verticalGradient(
            0f to topCardColor,
            1f to bottomCardColor,
          ),
        )
        .clickable(onClick = onOpenFullLyrics),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Header bar designed to sit cleanly in the peeking slice above the nav bar
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Lyrics",
          color = Color.White,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Expand to full-screen lyrics
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.24f))
                .clickable(onClick = onOpenFullLyrics),
          ) {
            Icon(
              imageVector = Icons.Rounded.OpenInFull,
              contentDescription = "Expand lyrics",
              tint = Color.White,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }

      // Lyrics body with soft top & bottom gradient fades
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(272.dp),
      ) {
        when {
          isLoading -> {
            val lyricBrush = echo.music.iad1tya.ui.component.rememberCadenceShimmerBrush()
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              listOf(0.72f to 22.dp, 0.88f to 22.dp, 0.64f to 26.dp, 0.82f to 22.dp, 0.55f to 22.dp).forEach { (w, h) ->
                Box(
                  modifier = Modifier.fillMaxWidth(w).height(h).clip(RoundedCornerShape(6.dp)).background(lyricBrush),
                )
              }
            }
          }

          isNotFound -> {
            Column(
              modifier =
                Modifier.fillMaxSize()
                  .padding(horizontal = 18.dp, vertical = 24.dp),
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = "Lyrics aren't available for this track yet.",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 25.sp,
              )
              Spacer(Modifier.height(6.dp))
              Text(
                text = "Tap to open lyrics view",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }

          hasSyncedTimestamps && syncedLines.isNotEmpty() -> {
            LazyColumn(
              state = listState,
              contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 26.dp, bottom = 36.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxSize(),
            ) {
              itemsIndexed(
                items = syncedLines,
                key = { index, item -> "${index}-${item.time}" },
                contentType = { _, _ -> "spotify_lyric_line" },
              ) { index, entry ->
                val isActive = index == activeLineIndex
                val lineColor by
                  animateColorAsState(
                    targetValue =
                      when {
                        isActive -> Color.White
                        index < activeLineIndex -> Color.White.copy(alpha = 0.56f)
                        else -> Color.White.copy(alpha = 0.52f)
                      },
                    animationSpec = tween(220),
                    label = "lyricLineColor",
                  )
                Text(
                  text = entry.text,
                  color = lineColor,
                  fontSize = if (isActive) 21.sp else 19.sp,
                  fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                  lineHeight = if (isActive) 27.sp else 25.sp,
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(8.dp))
                      .clickable {
                        playerConnection.player.seekTo(entry.time)
                      }
                      .padding(vertical = 2.dp),
                )
              }
            }
          }

          else -> {
            Column(
              modifier =
                Modifier.fillMaxSize()
                  .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 24.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              plainLines.take(8).forEachIndexed { idx, line ->
                Text(
                  text = line,
                  color = if (idx == 0) Color.White else Color.White.copy(alpha = 0.72f),
                  fontSize = 19.sp,
                  fontWeight = FontWeight.Bold,
                  lineHeight = 25.sp,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        // Top soft fade into card color
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(28.dp)
              .align(Alignment.TopCenter)
              .background(
                Brush.verticalGradient(
                  0f to topCardColor,
                  1f to Color.Transparent,
                ),
              ),
        )
        // Bottom soft fade into deeper card color
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(42.dp)
              .align(Alignment.BottomCenter)
              .background(
                Brush.verticalGradient(
                  0f to Color.Transparent,
                  1f to bottomCardColor,
                ),
              ),
        )
      }
    }
  }
}

/**
 * Clean Spotify-style Sleep Timer bottom sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifySleepTimerSheet(
  isTimerActive: Boolean,
  onSelectMinutes: (Int) -> Unit,
  onSelectEndOfTrack: () -> Unit,
  onClearTimer: () -> Unit,
  onDismiss: () -> Unit,
  onSelectEndOfChapter: (() -> Unit)? = null,
  endOfTrackLabel: String = "End of track",
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    dragHandle = null,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
      Text(
        text = "Sleep timer",
        color = Color.White,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp),
      )
      Spacer(Modifier.height(4.dp))

      val presets =
        listOf(
          5 to "5 minutes",
          10 to "10 minutes",
          15 to "15 minutes",
          30 to "30 minutes",
          45 to "45 minutes",
          60 to "1 hour",
        )
      presets.forEach { (minutes, label) ->
        Text(
          text = label,
          color = Color.White.copy(alpha = 0.94f),
          fontSize = 16.sp,
          fontWeight = FontWeight.Medium,
          modifier =
            Modifier.fillMaxWidth()
              .clickable {
                onSelectMinutes(minutes)
                onDismiss()
              }
              .padding(horizontal = 24.dp, vertical = 16.dp),
        )
      }

      if (onSelectEndOfChapter != null) {
        Text(
          text = "End of chapter",
          color = Color.White.copy(alpha = 0.94f),
          fontSize = 16.sp,
          fontWeight = FontWeight.Medium,
          modifier =
            Modifier.fillMaxWidth()
              .clickable {
                onSelectEndOfChapter()
                onDismiss()
              }
              .padding(horizontal = 24.dp, vertical = 16.dp),
        )
      }

      Text(
        text = endOfTrackLabel,
        color = Color.White.copy(alpha = 0.94f),
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        modifier =
          Modifier.fillMaxWidth()
            .clickable {
              onSelectEndOfTrack()
              onDismiss()
            }
            .padding(horizontal = 24.dp, vertical = 16.dp),
      )

      if (isTimerActive) {
        HorizontalDivider(
          color = Color.White.copy(alpha = 0.08f),
          modifier = Modifier.padding(vertical = 4.dp),
        )
        Text(
          text = "Turn off timer",
          color = echo.music.iad1tya.ui.theme.CadenceTokens.negative,
          fontSize = 16.sp,
          fontWeight = FontWeight.SemiBold,
          modifier =
            Modifier.fillMaxWidth()
              .clickable {
                onClearTimer()
                onDismiss()
              }
              .padding(horizontal = 24.dp, vertical = 16.dp),
        )
      }
    }
  }
}

/**
 * Clean Spotify-style top bar floating over the player: [âŒ„]   Playing Song   [â‹®]
 */
@Composable
fun SpotifyPlayerTopBar(
  visible: Boolean,
  subtitle: String,
  onCollapse: () -> Unit,
  onOpenMenu: () -> Unit,
  onToggleSplitPanel: (() -> Unit)? = null,
  onOpenVideoSettings: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier = modifier.fillMaxWidth(),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            Brush.verticalGradient(
              0f to Color.Black.copy(alpha = 0.76f),
              0.55f to Color.Black.copy(alpha = 0.38f),
              1f to Color.Transparent,
            ),
          )
          .statusBarsPadding()
          .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.align(Alignment.CenterStart),
      ) {
        if (onToggleSplitPanel != null) {
          IconButton(onClick = onToggleSplitPanel) {
            echo.music.iad1tya.ui.adaptive.SpotifySplitToggleIcon(
              isPanelOpen = false,
              tint = Color.White,
              size = 20.dp,
            )
          }
        } else {
          IconButton(onClick = onCollapse) {
            Icon(
              imageVector = Icons.Filled.KeyboardArrowDown,
              contentDescription = "Collapse player",
              tint = Color.White,
              modifier = Modifier.size(30.dp),
            )
          }
        }
      }
      Text(
        text = subtitle,
        color = Color.White.copy(alpha = 0.92f),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.Center),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.align(Alignment.CenterEnd),
      ) {
        if (onOpenVideoSettings != null) {
          IconButton(onClick = onOpenVideoSettings) {
            Icon(
              painter = painterResource(R.drawable.settings),
              contentDescription = "Video settings",
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        IconButton(onClick = onOpenMenu) {
          Icon(
            imageVector = Icons.Filled.MoreVert,
            contentDescription = "More options",
            tint = Color.White,
            modifier = Modifier.size(24.dp),
          )
        }
      }
    }
  }
}

/**
 * Sticky mini player header that covers the status bar safe area cleanly when scrolled up.
 */
@Composable
fun SpotifyPlayerMiniHeader(
  visible: Boolean,
  title: String,
  artist: String,
  isLiked: Boolean,
  isPlaying: Boolean,
  progress: Float,
  onToggleLike: () -> Unit,
  onTogglePlay: () -> Unit,
  onTapHeader: () -> Unit,
  modifier: Modifier = Modifier,
  backgroundColor: Color = CadenceTokens.surfaceSheet,
  contentColor: Color = CadenceTokens.mediaOverlayText,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(tween(110)) + slideInVertically(tween(120)) { -it / 5 },
    exit = fadeOut(tween(80)) + slideOutVertically(tween(100)) { -it / 5 },
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .background(backgroundColor)
          .statusBarsPadding()
          .clickable(onClick = onTapHeader),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(
            text = title,
            color = contentColor,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (artist.isNotBlank()) {
            Text(
              text = artist,
              color = contentColor.copy(alpha = 0.72f),
              fontSize = 12.5.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        IconButton(onClick = onToggleLike, modifier = Modifier.size(40.dp)) {
          Icon(
            imageVector =
              if (isLiked) Icons.Filled.CheckCircle else Icons.Filled.AddCircleOutline,
            contentDescription = if (isLiked) "Saved" else "Save",
            tint = if (isLiked) MaterialTheme.colorScheme.primary else contentColor,
            modifier = Modifier.size(25.dp),
          )
        }
        IconButton(onClick = onTogglePlay, modifier = Modifier.size(40.dp)) {
          Icon(
            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = contentColor,
            modifier = Modifier.size(28.dp),
          )
        }
      }
      LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        color = contentColor,
        trackColor = contentColor.copy(alpha = 0.18f),
        modifier = Modifier.fillMaxWidth().height(2.dp),
      )
    }
  }
}

private fun splitArtistNames(raw: String): List<String> =
  raw
    .split(Regex("\\s*(?:,|&|;|•|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\s+x\\s+)\\s*", RegexOption.IGNORE_CASE))
    .map { it.trim() }
    .filter { it.isNotBlank() }
    .distinctBy { it.lowercase() }

/**
 * Spotify-style "About the artist" hero card + "Credits" card below the player controls.
 *
 * Data priority:
 * 1. Spotify `queryArtistOverview` (when connected) — hero photo, monthly listeners, verified badge, bio, links.
 * 2. YouTube Music `YouTube.artist(...)` — fallback & native Follow/channel navigation ID.
 * 3. Fixed Wikipedia REST (`User-Agent` set) -> Wikidata (`origin`, `activeSinceYear`, official links).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpotifyAboutArtistAndCredits(
  mediaMetadata: MediaMetadata,
  onOpenArtist: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val expandedArtists =
    remember(mediaMetadata.artists) {
      val list = mutableListOf<MediaMetadata.Artist>()
      mediaMetadata.artists.forEach { entry ->
        val parts = splitArtistNames(entry.name)
        if (parts.size > 1 && entry.id.isNullOrBlank()) {
          parts.forEach { name -> list.add(MediaMetadata.Artist(id = null, name = name)) }
        } else {
          list.add(entry)
        }
      }
      list.distinctBy { it.name.lowercase() }
    }
  val primaryArtist =
    expandedArtists.firstOrNull { !it.id.isNullOrBlank() }
      ?: expandedArtists.firstOrNull()
  val primaryArtistName =
    remember(primaryArtist) {
      primaryArtist?.name?.let { splitArtistNames(it).firstOrNull() ?: it.trim() }.orEmpty()
    }
  var resolvedPrimaryArtistId by remember(mediaMetadata.id, primaryArtist?.id) {
    mutableStateOf(primaryArtist?.id?.takeIf { it.isNotBlank() })
  }
  val artistNamesJoined =
    remember(expandedArtists) {
      expandedArtists.joinToString(", ") { it.name }
    }

  var artistPage by remember(resolvedPrimaryArtistId, primaryArtistName) {
    mutableStateOf(resolvedPrimaryArtistId?.let { artistInfoCache.get(it) })
  }
  var spotifyOverview by
    remember(primaryArtistName) {
      mutableStateOf<echo.music.iad1tya.spotify.models.SpotifyArtistOverview?>(null)
    }
  var fallbackWikiBio by remember(primaryArtistName) { mutableStateOf<String?>(null) }
  var fallbackWikiTitle by remember(primaryArtistName) { mutableStateOf<String?>(null) }
  var trackMeta by
    remember(mediaMetadata.id) {
      mutableStateOf<echo.music.iad1tya.data.sources.metadata.VerifiedTrackMetadata?>(null)
    }
  var artistFacts by
    remember(primaryArtistName) {
      mutableStateOf<echo.music.iad1tya.data.sources.metadata.VerifiedArtistFacts?>(null)
    }
  var bioExpanded by remember(primaryArtistName) { mutableStateOf(false) }

  LaunchedEffect(mediaMetadata.id, primaryArtistName) {
    // 0. If primary artist came without an ID (e.g. JioSaavn / combined string), resolve YT artist ID
    var effectiveArtistId = resolvedPrimaryArtistId
    if (effectiveArtistId.isNullOrBlank() && primaryArtistName.isNotBlank()) {
      val searchedId =
        withContext(Dispatchers.IO) {
          runCatching {
            YouTube.search(primaryArtistName, YouTube.SearchFilter.FILTER_ARTIST)
              .getOrNull()
              ?.items
              ?.filterIsInstance<com.music.innertube.models.ArtistItem>()
              ?.firstOrNull {
                it.title.equals(primaryArtistName, ignoreCase = true) ||
                  it.title.contains(primaryArtistName, ignoreCase = true)
              }?.id
          }.getOrNull()
        }
      if (!searchedId.isNullOrBlank()) {
        effectiveArtistId = searchedId
        resolvedPrimaryArtistId = searchedId
      }
    }

    // 1. Spotify-first rich artist overview (when Spotify is connected)
    val spOverview =
      if (primaryArtistName.isNotBlank()) {
        withContext(Dispatchers.IO) {
          echo.music.iad1tya.spotify.Spotify.findArtistOverviewByName(primaryArtistName)
        }
      } else {
        null
      }
    if (spOverview != null) {
      spotifyOverview = spOverview
    }

    // 2. YouTube Music artist fallback (still needed for YT subscriber count / native ID)
    val fetchedArtist =
      if (!effectiveArtistId.isNullOrBlank() && artistPage == null) {
        withContext(Dispatchers.IO) {
          runCatching { YouTube.artist(effectiveArtistId).getOrNull() }.getOrNull()
        }?.also {
          artistInfoCache.put(effectiveArtistId, it)
          artistPage = it
        }
      } else {
        artistPage
      }

    // 3. Verified MusicBrainz + JioSaavn + iTunes track credits (forward any known Spotify ISRC!)
    val knownIsrc =
      echo.music.iad1tya.data.sources.metadata.MetadataEnrichmentRepository.getKnownIsrc(
        mediaMetadata.id,
      )
    val mbMeta =
      echo.music.iad1tya.data.sources.metadata.MetadataEnrichmentRepository.getTrackMetadata(
        songId = mediaMetadata.id,
        title = mediaMetadata.title,
        artist = artistNamesJoined.ifBlank { primaryArtistName },
        durationMs = mediaMetadata.duration.takeIf { it > 0 }?.times(1000L),
        isrc = knownIsrc,
      )
    trackMeta = mbMeta

    // 4. Wikipedia bio fallback (now sends proper User-Agent!) + title for verified Wikidata Q-ID
    val targetArtistName =
      spOverview?.name?.takeIf { it.isNotBlank() }
        ?: fetchedArtist?.artist?.title?.takeIf { it.isNotBlank() }
        ?: primaryArtistName
    val needsBio =
      spOverview?.biography.isNullOrBlank() && fetchedArtist?.description.isNullOrBlank()
    var wikiTitle = fallbackWikiTitle
    if (targetArtistName.isNotBlank() && (needsBio || wikiTitle == null)) {
      val wikiSummary =
        withContext(Dispatchers.IO) {
          runCatching { echo.music.iad1tya.utils.Wikipedia.fetchArtistBio(targetArtistName) }.getOrNull()
        }
      if (wikiSummary != null) {
        if (needsBio) {
          fallbackWikiBio = wikiSummary.extract?.takeIf { it.isNotBlank() }
        }
        wikiTitle = wikiSummary.title?.takeIf { it.isNotBlank() }
        fallbackWikiTitle = wikiTitle
      }
    }

    // 5. Verified Wikidata facts (origin, active since year, official social links)
    var resolvedFacts: echo.music.iad1tya.data.sources.metadata.VerifiedArtistFacts? = null
    val factsCacheId = effectiveArtistId ?: "name:${targetArtistName.lowercase()}"
    if (!wikiTitle.isNullOrBlank() || !mbMeta?.artistMbid.isNullOrBlank()) {
      resolvedFacts =
        echo.music.iad1tya.data.sources.metadata.MetadataEnrichmentRepository.getArtistFacts(
          artistId = factsCacheId,
          wikipediaPageTitle = wikiTitle,
          artistMbid = mbMeta?.artistMbid,
        )
    }

    // 6. Optional Last.fm artist bio & top tags fallback (only if user configured Last.fm key)
    if (
      targetArtistName.isNotBlank() &&
        echo.music.iad1tya.utils.lastfm.LastFM.getApiKey().isNotBlank() &&
        ((needsBio && fallbackWikiBio.isNullOrBlank()) || resolvedFacts?.tags.isNullOrEmpty())
    ) {
      val lfm =
        withContext(Dispatchers.IO) {
          echo.music.iad1tya.utils.lastfm.LastFM.fetchArtistInfo(targetArtistName)
        }
      if (lfm != null) {
        if (needsBio && fallbackWikiBio.isNullOrBlank() && !lfm.bio.isNullOrBlank()) {
          fallbackWikiBio = lfm.bio
        }
        if (lfm.tags.isNotEmpty()) {
          resolvedFacts =
            (resolvedFacts ?: echo.music.iad1tya.data.sources.metadata.VerifiedArtistFacts()).copy(
              tags = lfm.tags,
            )
        }
      }
    }
    if (resolvedFacts != null) {
      artistFacts = resolvedFacts
    }
  }

  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    if (primaryArtist != null) {
      val primaryArtistId = resolvedPrimaryArtistId
      val dbArtist by
        remember(primaryArtistId) {
            if (!primaryArtistId.isNullOrBlank()) database.artist(primaryArtistId)
            else kotlinx.coroutines.flow.flowOf(null)
          }
          .collectAsStateWithLifecycle(initialValue = null)
      val isFollowed = dbArtist?.artist?.bookmarkedAt != null
      val photoUrl =
        spotifyOverview?.headerImageUrl?.takeIf { it.isNotBlank() }
          ?: spotifyOverview?.avatarUrl?.takeIf { it.isNotBlank() }
          ?: artistPage?.artist?.thumbnail
          ?: mediaMetadata.thumbnailUrl
      val spotifyMonthlyFormatted =
        spotifyOverview?.monthlyListeners?.takeIf { it > 0L }?.let { count ->
          echo.music.iad1tya.utils.ListenerFormatUtils.formatMonthlyListeners(count.toString())
            ?: "${echo.music.iad1tya.utils.ListenerFormatUtils.formatIndianNumber(count)} monthly listeners"
        }
      val rawMonthly = artistPage?.monthlyListenerCount?.trim()?.takeIf { it.isNotBlank() }
      val rawSubscribers = artistPage?.subscriberCountText?.trim()?.takeIf { it.isNotBlank() }
      val formattedMonthly =
        spotifyMonthlyFormatted
          ?: echo.music.iad1tya.utils.ListenerFormatUtils.formatMonthlyListeners(rawMonthly)
      val formattedSubscribers =
        echo.music.iad1tya.utils.ListenerFormatUtils.formatSubscribers(rawSubscribers)
      val listenersLabel =
        when {
          spotifyMonthlyFormatted != null -> spotifyMonthlyFormatted
          formattedMonthly != null && formattedSubscribers != null ->
            "$formattedMonthly • $formattedSubscribers"
          formattedMonthly != null -> formattedMonthly
          formattedSubscribers != null -> formattedSubscribers
          else -> null
        }
      val bio =
        (spotifyOverview?.biography?.takeIf { it.isNotBlank() }
          ?: artistPage?.description?.trim()?.takeIf { it.isNotBlank() }
          ?: fallbackWikiBio.orEmpty())
          .let { echo.music.iad1tya.utils.HtmlEntityDecoder.decode(it) }
      val isVerified = (spotifyOverview?.verified == true) || !primaryArtistId.isNullOrBlank()
      val displayArtistName =
        spotifyOverview?.name?.takeIf { it.isNotBlank() }
          ?: artistPage?.artist?.title?.takeIf { it.isNotBlank() }
          ?: primaryArtistName.ifBlank { primaryArtist.name }
      val factsMetaLine =
        remember(artistFacts) {
          buildList {
            artistFacts?.origin?.takeIf { it.isNotBlank() }?.let { add("From $it") }
            artistFacts?.activeSinceYear?.let { add("Since $it") }
          }.joinToString(" • ").takeIf { it.isNotBlank() }
        }

      // About the artist card
      Surface(
        color = Color(0xFF18181D),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !primaryArtistId.isNullOrBlank()) {
              primaryArtistId?.let(onOpenArtist)
            },
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Box(modifier = Modifier.fillMaxWidth().height(196.dp)) {
            AsyncImage(
              model = photoUrl,
              contentDescription = primaryArtist.name,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxWidth().height(196.dp),
            )
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(196.dp)
                  .background(
                    Brush.verticalGradient(
                      0f to Color.Black.copy(alpha = 0.50f),
                      0.42f to Color.Transparent,
                      0.78f to Color(0xFF18181D).copy(alpha = 0.65f),
                      1f to Color(0xFF18181D),
                    ),
                  ),
            )
            Text(
              text = "About the artist",
              color = Color.White,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
            )
          }

          Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = displayArtistName,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (isVerified) {
                    Icon(
                      imageVector = Icons.Filled.Verified,
                      contentDescription = null,
                      tint = Color(0xFF8DB7FF),
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
                if (listenersLabel != null) {
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = listenersLabel,
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 13.sp,
                  )
                }
                if (factsMetaLine != null) {
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = factsMetaLine,
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              if (!primaryArtistId.isNullOrBlank()) {
                Surface(
                  color = if (isFollowed) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                  shape = CircleShape,
                  border =
                    BorderStroke(
                      1.dp,
                      if (isFollowed) Color.White.copy(alpha = 0.3f)
                      else Color.White.copy(alpha = 0.55f),
                    ),
                  modifier =
                    Modifier.clip(CircleShape).clickable {
                      database.query {
                        val existing = dbArtist?.artist
                        if (existing != null) {
                          update(existing.toggleLike())
                        } else {
                          insert(
                            ArtistEntity(
                              id = primaryArtistId,
                              name = artistPage?.artist?.title ?: primaryArtist.name,
                              thumbnailUrl = photoUrl,
                            ).toggleLike(),
                          )
                        }
                      }
                    },
                ) {
                  Text(
                    text = if (isFollowed) "Following" else "Follow",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                  )
                }
              }
            }

            if (bio.isNotBlank()) {
              Spacer(modifier = Modifier.height(12.dp))
              Text(
                text = bio,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                maxLines = if (bioExpanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { bioExpanded = !bioExpanded },
              )
              if (bio.length > 130) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = if (bioExpanded) "Show less" else "see more",
                  color = Color.White,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.clickable { bioExpanded = !bioExpanded },
                )
              }
            } else if (!primaryArtistId.isNullOrBlank()) {
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = "Tap to explore top songs, albums, and related artists.",
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 13.sp,
                lineHeight = 18.sp,
              )
            }

            val genreTags = artistFacts?.tags.orEmpty().take(4)
            if (genreTags.isNotEmpty()) {
              Spacer(modifier = Modifier.height(10.dp))
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                genreTags.forEach { tag ->
                  Surface(
                    color = Color(0xFF74D6A6).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp),
                  ) {
                    Text(
                      text = tag,
                      color = Color(0xFF74D6A6),
                      fontSize = 11.5.sp,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                  }
                }
              }
            }

            val officialLinks =
              remember(spotifyOverview, artistFacts) {
                val spLinks =
                  spotifyOverview?.externalLinks.orEmpty().map {
                    echo.music.iad1tya.data.sources.metadata.VerifiedSocialLink(it.label, it.url)
                  }
                val wdLinks = artistFacts?.officialLinks.orEmpty()
                (spLinks + wdLinks).distinctBy { it.label.lowercase() }.take(4)
              }
            if (officialLinks.isNotEmpty()) {
              Spacer(modifier = Modifier.height(12.dp))
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                officialLinks.forEach { link ->
                  Surface(
                    color = Color.White.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(999.dp),
                    modifier =
                      Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                        runCatching {
                          context.startActivity(
                            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link.url)),
                          )
                        }
                      },
                  ) {
                    Text(
                      text = link.label,
                      color = Color.White.copy(alpha = 0.90f),
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Medium,
                      maxLines = 1,
                      modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Credits card
    if (mediaMetadata.artists.isNotEmpty()) {
      Surface(
        color = Color(0xFF18181D),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Credits",
              color = Color.White,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
            )
            if (!resolvedPrimaryArtistId.isNullOrBlank()) {
              Text(
                text = "View artist",
                color = Color(0xFF74D6A6),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier =
                  Modifier.clip(RoundedCornerShape(8.dp))
                    .clickable { resolvedPrimaryArtistId?.let(onOpenArtist) }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
              )
            }
          }

          expandedArtists.forEachIndexed { idx, artistItem ->
            val artistId = artistItem.id
            val dbEntry by
              remember(artistId) {
                  if (!artistId.isNullOrBlank()) database.artist(artistId)
                  else kotlinx.coroutines.flow.flowOf(null)
                }
                .collectAsStateWithLifecycle(initialValue = null)
            val followed = dbEntry?.artist?.bookmarkedAt != null

            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable(enabled = !artistId.isNullOrBlank()) {
                    artistId?.let(onOpenArtist)
                  }
                  .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = artistItem.name,
                  color = Color.White,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = if (idx == 0) "Main Artist" else "Featured Artist",
                  color = Color.White.copy(alpha = 0.62f),
                  fontSize = 12.5.sp,
                )
              }
              if (!artistId.isNullOrBlank()) {
                Surface(
                  color = if (followed) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                  shape = CircleShape,
                  border =
                    BorderStroke(
                      1.dp,
                      if (followed) Color.White.copy(alpha = 0.3f)
                      else Color.White.copy(alpha = 0.5f),
                    ),
                  modifier =
                    Modifier.clip(CircleShape).clickable {
                      database.query {
                        val existing = dbEntry?.artist
                        if (existing != null) {
                          update(existing.toggleLike())
                        } else {
                          insert(
                            ArtistEntity(
                              id = artistId,
                              name = artistItem.name,
                            ).toggleLike(),
                          )
                        }
                      }
                    },
                ) {
                  Text(
                    text = if (followed) "Following" else "Follow",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                  )
                }
              }
            }
          }

          val creditDetails =
            remember(trackMeta, artistFacts, artistNamesJoined) {
              val mainNorm = artistNamesJoined.lowercase().trim()
              val allFields =
                buildList {
                  trackMeta?.songwriters?.takeIf { it.isNotEmpty() }?.let {
                    add("Written by" to it.joinToString(", "))
                  }
                  trackMeta?.composers?.takeIf { it.isNotEmpty() }?.let {
                    add("Composed by" to it.joinToString(", "))
                  }
                  trackMeta?.lyricists?.takeIf { it.isNotEmpty() }?.let {
                    add("Lyricist" to it.joinToString(", "))
                  }
                  trackMeta?.producers?.takeIf { it.isNotEmpty() }?.let {
                    add("Produced by" to it.joinToString(", "))
                  }
                }
              val dedupedRoles =
                if (allFields.size > 1) {
                  allFields.filterNot { (role, v) ->
                    role == "Composed by" && v.lowercase().trim() == mainNorm
                  }
                } else {
                  allFields
                }
              buildList {
                addAll(dedupedRoles)
                trackMeta?.recordLabel?.takeIf { it.isNotBlank() }?.let {
                  add("Label" to it)
                }
                trackMeta?.releaseDate?.takeIf { it.isNotBlank() }?.let {
                  add("Released" to it)
                }
                val verifiedTags =
                  artistFacts?.tags.orEmpty()
                    .map { it.trim() }
                    .filter { it.isNotBlank() && !it.equals("worldwide", ignoreCase = true) }
                    .distinctBy { it.lowercase() }
                    .take(2)
                val cleanGenre =
                  trackMeta?.genre?.trim()?.takeIf {
                    it.isNotBlank() && !it.equals("worldwide", ignoreCase = true)
                  }
                val styleMeta =
                  when {
                    verifiedTags.isNotEmpty() -> verifiedTags.joinToString(" • ")
                    else ->
                      listOfNotNull(
                        cleanGenre,
                        trackMeta?.language?.takeIf { it.isNotBlank() },
                      ).distinctBy { it.lowercase() }.joinToString(" • ")
                  }
                if (styleMeta.isNotBlank()) {
                  add("Style" to styleMeta)
                }
              }
            }
          if (creditDetails.isNotEmpty()) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.75.dp)
            creditDetails.forEach { (role, value) ->
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = role,
                  color = Color.White.copy(alpha = 0.58f),
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = value,
                  color = Color.White,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Medium,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            val badges = trackMeta?.sourceBadges.orEmpty()
            if (badges.isNotEmpty()) {
              Text(
                text = "Sources: ${badges.joinToString(" • ")}",
                color = Color.White.copy(alpha = 0.42f),
                fontSize = 11.5.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
              )
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}
