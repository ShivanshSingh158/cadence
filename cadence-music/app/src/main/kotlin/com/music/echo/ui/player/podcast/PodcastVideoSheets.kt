@file:OptIn(ExperimentalMaterial3Api::class)

package echo.music.iad1tya.ui.player.podcast

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import kotlinx.coroutines.launch
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.makeTimeString
import kotlinx.coroutines.delay

/**
 * Shared "Video settings" bottom sheet used in both inline portrait mode and landscape fullscreen.
 * Matches Spotify-style clarity: Subtitles, Video quality, and Larger video in now playing bar.
 */
@Composable
fun PodcastVideoSettingsSheet(
  state: PodcastVideoUiState,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
    ) {
      Text(
        text = "Video settings",
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = CadenceTokens.textPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
      )
      Spacer(Modifier.height(4.dp))

      VideoSettingsRow(
        icon = Icons.Rounded.ClosedCaption,
        title = "Subtitles",
        subtitle = state.subtitleSummary,
        onClick = {
          onDismiss()
          state.showSubtitlePickerSheet = true
        },
      )

      VideoSettingsRow(
        icon = Icons.Rounded.SmartDisplay,
        title = "Video quality",
        subtitle = state.qualitySummary,
        onClick = {
          onDismiss()
          state.showQualityPickerSheet = true
        },
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .clickable { state.largerVideoInMiniPlayer = !state.largerVideoInMiniPlayer }
            .padding(horizontal = 20.dp, vertical = 14.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.OpenInFull,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.9f),
          modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Larger video in now playing bar",
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White,
          )
          Text(
            text = "Show a bigger video when browsing within the app.",
            fontSize = 12.5.sp,
            color = Color.White.copy(alpha = 0.65f),
            lineHeight = 16.sp,
          )
        }
        Spacer(Modifier.width(12.dp))
        echo.music.iad1tya.ui.component.EchoSwitch(
          checked = state.largerVideoInMiniPlayer,
          onCheckedChange = { state.largerVideoInMiniPlayer = it },
        )
      }
    }
  }
}

@Composable
private fun VideoSettingsRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 14.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = Color.White.copy(alpha = 0.9f),
      modifier = Modifier.size(22.dp),
    )
    Spacer(Modifier.width(16.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        color = Color.White,
      )
      Text(
        text = subtitle,
        fontSize = 12.5.sp,
        color = Color.White.copy(alpha = 0.65f),
      )
    }
    Icon(
      imageVector = Icons.Rounded.ChevronRight,
      contentDescription = null,
      tint = Color.White.copy(alpha = 0.55f),
      modifier = Modifier.size(20.dp),
    )
  }
}

/** Subtitle language/toggle picker sheet. */
@Composable
fun PodcastSubtitlePickerSheet(
  state: PodcastVideoUiState,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
      Text(
        text = "Subtitles",
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = CadenceTokens.textPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
      )
      Spacer(Modifier.height(4.dp))

      val options = listOf("Off" to false, "English (auto-generated)" to true)
      options.forEach { (label, enabled) ->
        val selected =
          if (!enabled) !state.subtitlesEnabled
          else state.subtitlesEnabled && state.subtitleLanguageLabel == label
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clickable {
                state.subtitlesEnabled = enabled
                if (enabled) state.subtitleLanguageLabel = label
                state.subtitleToastMessage =
                  if (enabled) "Subtitles (auto-generated) on" else "Subtitles off"
                onDismiss()
              }
              .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
          Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) CadenceTokens.accent else CadenceTokens.textPrimary,
            modifier = Modifier.weight(1f),
          )
          if (selected) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = "Selected",
              tint = CadenceTokens.accent,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}

/** Video quality picker sheet. */
@Composable
fun PodcastQualityPickerSheet(
  state: PodcastVideoUiState,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val labels = listOf("Auto") + state.tracks.map { it.label }.distinct()

  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
      Text(
        text = "Video quality",
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = CadenceTokens.textPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
      )
      Spacer(Modifier.height(4.dp))

      labels.forEach { label ->
        val selected = state.qualityPreference == label
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clickable {
                state.selectQuality(label)
                onDismiss()
              }
              .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
          Text(
            text =
              if (label == "Auto" && state.activeQualityLabel != null) "Auto • ${state.activeQualityLabel}"
              else label,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) CadenceTokens.accent else CadenceTokens.textPrimary,
            modifier = Modifier.weight(1f),
          )
          if (selected) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = "Selected",
              tint = CadenceTokens.accent,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}

/** Shared "More options" (⋮) sheet matching the screenshot design. */
@Composable
fun PodcastMoreOptionsSheet(
  title: String,
  showName: String,
  thumbnailUrl: String?,
  isSaved: Boolean,
  subtitleSummary: String,
  onShare: () -> Unit,
  onToggleSubtitles: () -> Unit,
  onToggleSave: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
      // Header with art + title + show name
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      ) {
        AsyncImage(
          model = thumbnailUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(48.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(CadenceTokens.surfaceCard),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = CadenceTokens.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = showName,
            fontSize = 13.sp,
            color = CadenceTokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(Modifier.height(4.dp))
      Spacer(Modifier.height(4.dp))

      MoreOptionRow(
        icon = Icons.Rounded.Share,
        label = "Share",
        onClick = {
          onDismiss()
          onShare()
        },
      )
      MoreOptionRow(
        icon = Icons.Rounded.ClosedCaption,
        label = "Subtitles • $subtitleSummary",
        onClick = {
          onToggleSubtitles()
          onDismiss()
        },
      )
      MoreOptionRow(
        icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
        label = if (isSaved) "Added to Your Episodes" else "Add to Your Episodes",
        tint = if (isSaved) CadenceTokens.accent else CadenceTokens.textPrimary,
        onClick = {
          onToggleSave()
          onDismiss()
        },
      )
      MoreOptionRow(
        icon = Icons.Rounded.AddCircleOutline,
        label = "Add to playlist",
        onClick = {
          onDismiss()
          onAddToPlaylist()
        },
      )
    }
  }
}

@Composable
private fun MoreOptionRow(
  icon: ImageVector,
  label: String,
  tint: Color = CadenceTokens.textPrimary,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 14.dp),
  ) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
    Spacer(Modifier.width(16.dp))
    Text(
      text = label,
      fontSize = 16.sp,
      fontWeight = FontWeight.Normal,
      color = CadenceTokens.textPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/** "Show all" Chapters modal bottom sheet. */
@Composable
fun PodcastChaptersSheet(
  chapters: List<PodcastChapterItem>,
  currentPositionMs: Long,
  onSeekTo: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val activeIdx = findActiveChapterIndex(chapters, currentPositionMs)

  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Text(
        text = "Chapters",
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = CadenceTokens.textPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
      )
      Spacer(Modifier.height(4.dp))

      LazyColumn(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        itemsIndexed(
          items = chapters,
          key = { idx, ch -> "${idx}-${ch.startMs}" },
          contentType = { _, _ -> "podcast_chapter" },
        ) { idx, ch ->
          val isActive = idx == activeIdx
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .background(if (isActive) CadenceTokens.accent.copy(alpha = 0.12f) else Color.Transparent)
                .clickable {
                  onSeekTo(ch.startMs)
                  onDismiss()
                }
                .padding(horizontal = 18.dp, vertical = 10.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.width(56.dp)
                  .height(34.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(Color.White.copy(alpha = 0.08f)),
            ) {
              if (!ch.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                  model = ch.thumbnailUrl,
                  contentDescription = ch.title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.matchParentSize(),
                )
              } else {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = null,
                  tint = if (isActive) CadenceTokens.positive else Color.White.copy(alpha = 0.7f),
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (isActive) "... ${ch.title}" else ch.title,
                fontSize = 14.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isActive) CadenceTokens.positive else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  if (ch.durationMs > 0L) "${makeTimeString(ch.startMs)} • ${ch.durationMs / 60_000L}min"
                  else makeTimeString(ch.startMs),
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.6f),
              )
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size(32.dp).clip(CircleShape),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

/** High-contrast bottom toast banner for subtitle toggle confirmations. */
@Composable
fun PodcastSubtitleToast(
  message: String?,
  onDismissed: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LaunchedEffect(message) {
    if (message != null) {
      delay(2_200L)
      onDismissed()
    }
  }

  AnimatedVisibility(
    visible = message != null,
    enter = slideInVertically(tween(180)) { it / 2 } + fadeIn(tween(160)),
    exit = slideOutVertically(tween(160)) { it / 2 } + fadeOut(tween(140)),
    modifier = modifier,
  ) {
    Surface(
      color = Color.White,
      shape = RoundedCornerShape(10.dp),
      shadowElevation = 6.dp,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
      Text(
        text = message.orEmpty(),
        color = Color(0xFF121212),
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      )
    }
  }
}

/**
 * Full-screen Spotify-style Read along transcript sheet with auto-scroll,
 * timestamp + speaker cues, tap-to-seek, Share quote pill, and ↺15 / ▶ / ↻15 mini-controls.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PodcastFullTranscriptSheet(
  showName: String,
  episodeTitle: String,
  lines: List<PodcastTranscriptLine>,
  currentPositionMs: Long,
  isPlaying: Boolean,
  backgroundColor: Color = Color(0xFF1F1F23),
  onSeekTo: (Long) -> Unit,
  onSeekBy: (Long) -> Unit,
  onTogglePlayPause: () -> Unit,
  onShareQuote: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val activeIdx =
    remember(lines, currentPositionMs) {
      findActiveTranscriptIndex(lines, currentPositionMs).coerceAtLeast(0)
    }

  var isSearchOpen by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var autoFollow by remember { mutableStateOf(true) }
  val primaryColor = MaterialTheme.colorScheme.primary

  val trimmedQuery = searchQuery.trim()
  val displayedEntries =
    remember(lines, trimmedQuery) {
      if (trimmedQuery.isBlank()) {
        lines.mapIndexed { idx, line -> idx to line }
      } else {
        lines.mapIndexedNotNull { idx, line ->
          if (line.text.contains(trimmedQuery, ignoreCase = true) ||
            line.speaker?.contains(trimmedQuery, ignoreCase = true) == true
          ) idx to line else null
        }
      }
    }

  // Pause auto-scroll immediately when the user drags the transcript manually.
  LaunchedEffect(listState) {
    listState.interactionSource.interactions.collect { interaction ->
      if (interaction is androidx.compose.foundation.interaction.DragInteraction.Start) {
        autoFollow = false
      }
    }
  }

  LaunchedEffect(activeIdx, autoFollow, trimmedQuery) {
    if (autoFollow && trimmedQuery.isBlank() && lines.isNotEmpty()) {
      val target = (activeIdx - 2).coerceAtLeast(0)
      listState.animateScrollToItem(target)
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(backgroundColor)
          .statusBarsPadding()
          .navigationBarsPadding(),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Header: ↓ collapse · Show name / Episode title · Search toggle
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss),
          ) {
            Icon(
              imageVector = Icons.Rounded.KeyboardArrowDown,
              contentDescription = "Close transcript",
              tint = Color.White,
              modifier = Modifier.size(28.dp),
            )
          }
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
          ) {
            Text(
              text = showName,
              color = Color.White,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = episodeTitle,
              color = Color.White.copy(alpha = 0.72f),
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(40.dp)
                .clip(CircleShape)
                .clickable {
                  isSearchOpen = !isSearchOpen
                  if (!isSearchOpen) searchQuery = ""
                },
          ) {
            Icon(
              imageVector = if (isSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
              contentDescription = if (isSearchOpen) "Close search" else "Search transcript",
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }

        // Optional inline keyword search bar (ported from osho-player SyncedTranscriptView)
        androidx.compose.animation.AnimatedVisibility(visible = isSearchOpen) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.65f),
              modifier = Modifier.size(18.dp),
            )
            androidx.compose.foundation.text.BasicTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              singleLine = true,
              textStyle =
                androidx.compose.ui.text.TextStyle(
                  color = Color.White,
                  fontSize = 14.5.sp,
                ),
              cursorBrush = androidx.compose.ui.graphics.SolidColor(primaryColor),
              decorationBox = { inner ->
                if (searchQuery.isEmpty()) {
                  Text(
                    text = "Search transcript…",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 14.5.sp,
                  )
                }
                inner()
              },
              modifier = Modifier.weight(1f),
            )
            if (trimmedQuery.isNotBlank()) {
              Text(
                text = "${displayedEntries.size}",
                color = primaryColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }

        // Auto-scrolling transcript list
        LazyColumn(
          state = listState,
          verticalArrangement = Arrangement.spacedBy(18.dp),
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .padding(horizontal = 22.dp),
        ) {
          item { Spacer(Modifier.height(12.dp)) }
          if (displayedEntries.isEmpty() && trimmedQuery.isNotBlank()) {
            item {
              Text(
                text = "No matching lines for \"$trimmedQuery\"",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 24.dp),
              )
            }
          } else {
            itemsIndexed(
              displayedEntries,
              key = { _, entry -> "${entry.first}_${entry.second.startMs}" },
            ) { _, (originalIdx, line) ->
              val isActive = originalIdx == activeIdx
              val isPast = originalIdx < activeIdx
              val annotatedText =
                remember(line.text, trimmedQuery, primaryColor) {
                  if (trimmedQuery.isBlank()) {
                    androidx.compose.ui.text.AnnotatedString(line.text)
                  } else {
                    androidx.compose.ui.text.buildAnnotatedString {
                      val lower = line.text.lowercase()
                      val needle = trimmedQuery.lowercase()
                      var start = 0
                      while (start < line.text.length) {
                        val hit = lower.indexOf(needle, start)
                        if (hit == -1) {
                          append(line.text.substring(start))
                          break
                        }
                        append(line.text.substring(start, hit))
                        pushStyle(
                          androidx.compose.ui.text.SpanStyle(
                            background = primaryColor.copy(alpha = 0.35f),
                            color = Color.White,
                          ),
                        )
                        append(line.text.substring(hit, hit + needle.length))
                        pop()
                        start = hit + needle.length
                      }
                    }
                  }
                }
              Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .combinedClickable(
                      onClick = {
                        onSeekTo(line.startMs)
                        autoFollow = true
                      },
                      onLongClick = {
                        onShareQuote("\"${line.text}\" — ${makeTimeString(line.startMs)} • $showName")
                      },
                    )
                    .padding(vertical = 4.dp),
              ) {
                val meta =
                  buildString {
                    append(makeTimeString(line.startMs))
                    if (!line.speaker.isNullOrBlank()) {
                      append(" • ")
                      append(line.speaker)
                    }
                  }
                Text(
                  text = meta,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  color =
                    when {
                      isActive -> primaryColor
                      else -> Color.White.copy(alpha = 0.48f)
                    },
                )
                Text(
                  text = annotatedText,
                  fontSize = 22.sp,
                  lineHeight = 30.sp,
                  fontWeight = FontWeight.Bold,
                  color =
                    when {
                      isActive -> Color.White
                      isPast -> Color.White.copy(alpha = 0.58f)
                      trimmedQuery.isNotBlank() -> Color.White.copy(alpha = 0.85f)
                      else -> Color.White.copy(alpha = 0.36f)
                    },
                )
              }
            }
          }
          item { Spacer(Modifier.height(140.dp)) }
        }
      }

      // Floating "Jump to current" pill when user scrolls away from active line
      androidx.compose.animation.AnimatedVisibility(
        visible = !autoFollow && trimmedQuery.isBlank() && lines.isNotEmpty(),
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(),
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(),
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 128.dp),
      ) {
        Surface(
          color = primaryColor,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          shape = CircleShape,
          shadowElevation = 6.dp,
          modifier =
            Modifier.clip(CircleShape).clickable {
              autoFollow = true
              coroutineScope.launch {
                listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
              }
            },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.MyLocation,
              contentDescription = "Jump to current",
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "Sync",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      // Bottom Share pill + ↺15 / ▶ / ↻15 mini-controls
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(
              androidx.compose.ui.graphics.Brush.verticalGradient(
                0f to Color.Transparent,
                0.35f to backgroundColor.copy(alpha = 0.90f),
                1f to backgroundColor,
              ),
            )
            .padding(top = 18.dp, bottom = 18.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
        ) {
          Surface(
            color = Color.White.copy(alpha = 0.14f),
            shape = CircleShape,
            modifier =
              Modifier.clip(CircleShape).clickable {
                val quote = lines.getOrNull(activeIdx)?.text ?: episodeTitle
                onShareQuote(quote)
              },
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Share",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(28.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(top = 6.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .clickable { onSeekBy(-15_000L) },
          ) {
            Icon(
              painter = painterResource(echo.music.iad1tya.R.drawable.ic_replay_15),
              contentDescription = "Back 15 seconds",
              tint = Color.White,
              modifier = Modifier.size(30.dp),
            )
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(64.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = onTogglePlayPause),
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = Color.Black,
              modifier = Modifier.size(34.dp),
            )
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .clickable { onSeekBy(15_000L) },
          ) {
            Icon(
              painter = painterResource(echo.music.iad1tya.R.drawable.ic_forward_15),
              contentDescription = "Forward 15 seconds",
              tint = Color.White,
              modifier = Modifier.size(30.dp),
            )
          }
        }
      }
    }
  }
}
