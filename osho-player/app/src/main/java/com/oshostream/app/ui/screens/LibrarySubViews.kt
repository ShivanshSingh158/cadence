package com.oshostream.app.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import com.oshostream.app.ui.design.CadenceTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oshostream.app.data.local.BookmarkEntity
import com.oshostream.app.data.local.DownloadEntity
import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.local.SavedSeriesEntity
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.player.PlaybackTickState
import com.oshostream.app.ui.components.AnimatedEqualizerBars
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.CadenceOverflowButton
import com.oshostream.app.ui.components.DiscourseArtwork
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.OshoBottomSheet
import com.oshostream.app.ui.components.OshoEmptyState
import com.oshostream.app.ui.components.OshoFilterChipRow
import com.oshostream.app.ui.components.OshoPlayCircleButton
import com.oshostream.app.ui.components.OshoSheetOptionRow
import com.oshostream.app.ui.components.OshoSwipeToQueueBox
import com.oshostream.app.ui.components.OshoUnifiedMediaRow
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoRadius
import com.oshostream.app.ui.theme.OshoSpacing
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.DisplayMetaFormatter
import com.oshostream.app.ui.util.QuoteCardSharer
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatRemaining
import com.oshostream.app.ui.util.formatSpokenItemSubtitle
import kotlinx.coroutines.flow.StateFlow

internal fun sourceFromSlug(slug: String, audioUrl: String): ContentSource =
  when {
    slug.startsWith("ytch:") || slug.startsWith("rss:") -> ContentSource.YOUTUBE_CHANNEL
    slug.startsWith("ytp:") || slug.startsWith("ytpl:") || slug.startsWith("yts:") ->
      ContentSource.YOUTUBE_PLAYLIST
    YouTubeSpokenClient.isYouTubeSlug(slug) || audioUrl.startsWith("ytv:") ->
      ContentSource.YOUTUBE_VIDEO
    else -> ContentSource.OSHO_WORLD
  }

internal fun formatSavedMeta(s: SavedSeriesEntity, src: ContentSource): String =
  when (src) {
    ContentSource.YOUTUBE_CHANNEL -> "Followed Channel"
    ContentSource.YOUTUBE_PLAYLIST ->
      if (s.seriesSlug.startsWith("yts:")) "Audiobook Editions"
      else "Series • ${s.episodeCount.coerceAtLeast(1)} videos"
    ContentSource.YOUTUBE_VIDEO -> "Audiobook"
    ContentSource.OSHO_WORLD -> "${s.language.uppercase()} • ${s.episodeCount} talks"
  }

internal fun LazyListScope.libraryDownloadsItems(
  downloads: List<DownloadEntity>,
  filteredDownloads: List<DownloadEntity>,
  groupedDownloads: Map<String, List<DownloadEntity>>,
  downloadProgressMap: Map<String, Float>,
  continueListening: List<PlaybackProgressEntity>,
  completedDownloadCount: Int,
  expandedSeriesGroups: MutableMap<String, Boolean>,
  activeEpisodeSlug: String?,
  isPlayerPlaying: Boolean,
  onPlayOfflineAll: (shuffle: Boolean) -> Unit,
  onCleanupCompletedDownloads: () -> Unit,
  onCancelAllDownloads: () -> Unit,
  onRequestStopActiveDownload: (episodeSlug: String) -> Unit,
  onRequestDeleteSeriesDownloads: (seriesTitle: String, episodeSlugs: List<String>) -> Unit,
  onAddToQueueNext: (DiscourseEpisode) -> Unit,
  onTogglePlayPause: () -> Unit,
  onPlayDownload: (DiscourseEpisode) -> Unit,
  onDeleteDownload: (episodeSlug: String) -> Unit,
) {
  if (downloads.isNotEmpty()) {
    item(key = "dl_actions_bar") {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OshoActionPill(
          label = "Play Offline",
          icon = Icons.Default.PlayArrow,
          filled = true,
          onClick = { onPlayOfflineAll(false) },
        )
        OshoActionPill(
          label = "Shuffle",
          icon = Icons.Default.Shuffle,
          filled = false,
          onClick = { onPlayOfflineAll(true) },
        )
        if (completedDownloadCount > 0) {
          OshoActionPill(
            label = "Clean ($completedDownloadCount)",
            icon = Icons.Default.CleaningServices,
            filled = false,
            onClick = onCleanupCompletedDownloads,
          )
        }
      }
    }
  }

  if (downloadProgressMap.isNotEmpty()) {
    item(key = "active_dl_header") {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "ACTIVE DOWNLOADS (${downloadProgressMap.size})",
          style = OshoTypography.microBadge,
          color = OshoColors.TextSecondary,
        )
        Text(
          text = "Cancel All",
          color = OshoColors.DestructiveCoral,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          modifier =
            Modifier.clip(RoundedCornerShape(6.dp))
              .clickable { onCancelAllDownloads() }
              .padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }
    items(downloadProgressMap.entries.toList(), key = { "active_dl_${it.key}" }) { (slug, pct) ->
      val titleHint =
        continueListening.firstOrNull { it.episodeSlug == slug }?.episodeTitle
          ?: slug.removePrefix("ytv:").replace("-", " ")
      val dlShape = RoundedCornerShape(OshoRadius.Card)
      Surface(
        color = OshoColors.AccentGlowSoft,
        shape = dlShape,
        modifier = Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CircularProgressIndicator(
            progress = { pct.coerceIn(0.05f, 1f) },
            modifier = Modifier.size(22.dp),
            color = OshoColors.AccentGlow,
            trackColor = Color.White.copy(alpha = 0.14f),
            strokeWidth = 2.5.dp,
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              titleHint,
              style = OshoTypography.cardTitle,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              "Downloading ${(pct * 100).toInt()}%",
              style = OshoTypography.meta.merge(OshoTypography.tabular),
              color = OshoColors.AccentGlow,
            )
          }
          CadenceIconButton(
            icon = Icons.Default.Stop,
            contentDescription = "Stop download $titleHint",
            onClick = { onRequestStopActiveDownload(slug) },
            tint = OshoColors.DestructiveCoral,
            iconSize = 18.dp,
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
        subtitle =
          "Download talks, audiobooks, or podcast episodes to listen cleanly without internet.",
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
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = OshoSpacing.ScreenGutter)
            .clip(grpShape),
      ) {
        Column {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable { expandedSeriesGroups[seriesKey] = !isExpanded }
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            DiscourseArtwork(
              imageUrl = firstDl.imageUrl,
              sourceType = groupSrc,
              fallbackTitle = seriesTitle,
              modifier = Modifier.size(48.dp),
              cornerRadius = 8,
            )
            Spacer(modifier = Modifier.width(12.dp))
            val sourceTag =
              when {
                firstDl.seriesSlug.startsWith("rss:") -> "Podcast RSS"
                groupSrc == ContentSource.YOUTUBE_CHANNEL -> "Channel"
                groupSrc == ContentSource.YOUTUBE_PLAYLIST -> "Book/Series"
                groupSrc == ContentSource.YOUTUBE_VIDEO -> "Talk"
                else -> "Discourse"
              }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                seriesTitle,
                style = OshoTypography.cardTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                "$sourceTag • ${eps.size} offline • %.1f MB".format(groupMb),
                style = OshoTypography.meta.merge(OshoTypography.tabular),
                color = OshoColors.AccentGlow,
              )
            }
            IconButton(
              onClick = {
                onRequestDeleteSeriesDownloads(seriesTitle, eps.map { it.episodeSlug })
              },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                Icons.Default.DeleteSweep,
                contentDescription = "Remove folder offline",
                tint = OshoColors.TextSecondary,
                modifier = Modifier.size(19.dp),
              )
            }
            Icon(
              imageVector =
                if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
              contentDescription = null,
              tint = OshoColors.TextSecondary,
            )
          }

          if (isExpanded) {
            eps.forEach { dl ->
              val mb = "%.1f MB".format(dl.fileSizeBytes / (1024f * 1024f))
              val dlSrc = sourceFromSlug(dl.episodeSlug, dl.audioUrl)
              val isDlCurrent = dl.episodeSlug == activeEpisodeSlug
              val dlEpisode =
                DiscourseEpisode(
                  slug = dl.episodeSlug,
                  seriesSlug = dl.seriesSlug,
                  seriesTitle = dl.seriesTitle,
                  title = dl.episodeTitle,
                  index = 1,
                  durationText = "",
                  durationMs = dl.durationMs,
                  audioUrl = dl.audioUrl,
                  imageUrl = dl.imageUrl,
                  sourceType = dlSrc,
                )
              HorizontalDivider(
                color = OshoColors.DividerHairline,
                modifier = Modifier.padding(horizontal = 12.dp),
              )
              OshoSwipeToQueueBox(
                onAddToQueue = { onAddToQueueNext(dlEpisode) },
                swipeContainerColor = OshoColors.SurfaceCardL1,
              ) {
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .background(
                        if (isDlCurrent) OshoColors.SurfaceElevatedL2 else OshoColors.SurfaceCardL1
                      )
                      .clickable {
                        if (isDlCurrent) onTogglePlayPause() else onPlayDownload(dlEpisode)
                      }
                      .padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(modifier = Modifier.size(40.dp)) {
                    DiscourseArtwork(
                      imageUrl = dl.imageUrl,
                      sourceType = dlSrc,
                      fallbackTitle = dl.episodeTitle,
                      modifier = Modifier.size(40.dp),
                      cornerRadius = 8,
                    )
                    if (isDlCurrent) {
                      Box(
                        modifier =
                          Modifier.matchParentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CadenceTheme.colors.mediaOverlayScrim),
                        contentAlignment = Alignment.Center,
                      ) {
                        AnimatedEqualizerBars(
                          isPlaying = isPlayerPlaying,
                          color = OshoColors.AccentGlow,
                        )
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
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      mb,
                      style = OshoTypography.meta.merge(OshoTypography.tabular),
                    )
                  }
                  IconButton(
                    onClick = { onDeleteDownload(dl.episodeSlug) },
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(
                      Icons.Default.DeleteOutline,
                      contentDescription = "Delete",
                      tint = OshoColors.TextSecondary,
                      modifier = Modifier.size(18.dp),
                    )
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

internal fun LazyListScope.libraryHistoryAndMomentsItems(
  activeMode: String,
  onSelectMode: (String) -> Unit,
  activeProgress: List<PlaybackProgressEntity>,
  completedProgress: List<PlaybackProgressEntity>,
  staleProgress: List<PlaybackProgressEntity>,
  bookmarks: List<BookmarkEntity>,
  filteredBookmarks: List<BookmarkEntity>,
  bookmarkSubFilter: String,
  onSelectBookmarkSubFilter: (String) -> Unit,
  activeEpisodeSlug: String?,
  isPlayerPlaying: Boolean,
  playbackTicks: StateFlow<PlaybackTickState>,
  onArchiveStaleProgress: () -> Unit,
  onAddToQueueNext: (DiscourseEpisode) -> Unit,
  onTogglePlayPause: () -> Unit,
  onResumeProgress: (PlaybackProgressEntity) -> Unit,
  onMarkProgressCompleted: (PlaybackProgressEntity) -> Unit,
  onRemoveProgress: (String) -> Unit,
  onOpenSeries: (DiscourseSeries) -> Unit,
  onPlayBookmark: (BookmarkEntity) -> Unit,
  onEditBookmark: (BookmarkEntity) -> Unit,
  onDeleteBookmark: (Long) -> Unit,
  onShareBookmarkQuote: ((BookmarkEntity) -> Unit)?,
  context: Context,
  clipboard: ClipboardManager,
) {
  item(key = "history_moments_mode_strip") {
    val chips = buildList {
      add("active" to "Resume (${activeProgress.size})")
      add("moments" to "Moments (${bookmarks.size})")
      add("finished" to "Finished (${completedProgress.size})")
      if (staleProgress.isNotEmpty() || activeMode == "earlier") {
        add("earlier" to "Earlier (${staleProgress.size})")
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OshoFilterChipRow(
        items = chips,
        selectedKey = activeMode,
        onSelect = onSelectMode,
        tintedSecondary = true,
        modifier = Modifier.weight(1f),
      )
      if (activeMode == "earlier" && staleProgress.isNotEmpty()) {
        Text(
          text = "Clean",
          color = OshoColors.DestructiveCoral,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          modifier =
            Modifier.clip(RoundedCornerShape(6.dp))
              .clickable { onArchiveStaleProgress() }
              .padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
    }
  }

  if (activeMode == "moments") {
    if (bookmarks.isNotEmpty()) {
      item(key = "bm_sub_filters") {
        OshoFilterChipRow(
          items =
            listOf(
              "all" to "All (${bookmarks.size})",
              "osho" to "Discourses",
              "audiobooks" to "Audiobooks",
              "podcasts" to "Podcasts",
            ),
          selectedKey = bookmarkSubFilter,
          onSelect = onSelectBookmarkSubFilter,
          tintedSecondary = true,
        )
      }
    }
    if (filteredBookmarks.isEmpty()) {
      item(key = "empty_bookmarks") {
        OshoEmptyState(
          icon = Icons.Default.Bookmark,
          title = "No wisdom bookmarks yet",
          subtitle =
            "Tap Bookmark inside Now Playing or Focus Mode to capture meaningful insights with exact timestamps.",
        )
      }
    }
    items(
      filteredBookmarks,
      key = { "bm_${it.id}" },
      contentType = { "library_bookmark" },
    ) { bm ->
      val bmShape = RoundedCornerShape(OshoRadius.Card)
      val isBmCurrent = bm.episodeSlug == activeEpisodeSlug
      Surface(
        color = if (isBmCurrent) OshoColors.SurfaceElevatedL2 else OshoColors.SurfaceCardL1,
        shape = bmShape,
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = OshoSpacing.ScreenGutter)
            .clip(bmShape)
            .clickable { onPlayBookmark(bm) },
      ) {
        Row(modifier = Modifier.padding(OshoSpacing.CardPad).height(IntrinsicSize.Min)) {
          Box(
            modifier =
              Modifier.width(3.dp)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(OshoColors.AccentGlow)
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              bm.note,
              style = OshoTypography.body,
              maxLines = 4,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "${bm.episodeTitle} • ${bm.seriesTitle}",
              style = OshoTypography.meta,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                color = OshoColors.AccentGlowSoft,
                shape = CircleShape,
                modifier = Modifier.defaultMinSize(minWidth = 64.dp).height(28.dp),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                ) {
                  if (isBmCurrent) {
                    AnimatedEqualizerBars(
                      isPlaying = isPlayerPlaying,
                      color = OshoColors.AccentGlow,
                    )
                  } else {
                    Icon(
                      Icons.Default.PlayArrow,
                      contentDescription = null,
                      tint = OshoColors.AccentGlow,
                      modifier = Modifier.size(14.dp),
                    )
                  }
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    formatDuration(bm.timestampMs),
                    color = OshoColors.AccentGlow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    style = OshoTypography.tabular,
                  )
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                  onClick = { onEditBookmark(bm) },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    Icons.Default.Edit,
                    contentDescription = "Edit Note",
                    tint = OshoColors.TextSecondary,
                    modifier = Modifier.size(17.dp),
                  )
                }
                IconButton(
                  onClick = {
                    clipboard.setText(
                      AnnotatedString(
                        "\"${bm.note}\" — ${bm.episodeTitle} (${formatDuration(bm.timestampMs)})"
                      )
                    )
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    Icons.Default.ContentCopy,
                    contentDescription = "Copy",
                    tint = OshoColors.TextSecondary,
                    modifier = Modifier.size(17.dp),
                  )
                }
                IconButton(
                  onClick = {
                    if (onShareBookmarkQuote != null) {
                      onShareBookmarkQuote(bm)
                    } else {
                      QuoteCardSharer.shareQuoteImage(
                        context,
                        bm.note,
                        bm.episodeTitle,
                        bm.seriesTitle,
                      )
                    }
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    Icons.Default.Share,
                    contentDescription = "Share Quote Card",
                    tint = OshoColors.TextSecondary,
                    modifier = Modifier.size(17.dp),
                  )
                }
                IconButton(
                  onClick = { onDeleteBookmark(bm.id) },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Delete",
                    tint = OshoColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  } else {
    val displayed =
      when (activeMode) {
        "finished" -> completedProgress
        "earlier" -> staleProgress
        else -> activeProgress
      }
    if (displayed.isNotEmpty()) {
      inProgressLibraryItems(
        items = displayed,
        keyPrefix = "prog_$activeMode",
        historyMode = activeMode == "finished",
        activeEpisodeSlug = activeEpisodeSlug,
        isPlayerPlaying = isPlayerPlaying,
        playbackTicks = playbackTicks,
        onAddToQueueNext = onAddToQueueNext,
        onTogglePlayPause = onTogglePlayPause,
        onResumeProgress = onResumeProgress,
        onMarkProgressCompleted = onMarkProgressCompleted,
        onRemoveProgress = onRemoveProgress,
        onOpenSeries = onOpenSeries,
      )
    } else {
      item(key = "empty_inprog") {
        OshoEmptyState(
          icon = if (activeMode == "finished") Icons.Default.History else Icons.Default.PlayArrow,
          title =
            when (activeMode) {
              "finished" -> "No finished talks yet"
              "earlier" -> "No older unfinished talks"
              else -> "Nothing to resume"
            },
          subtitle =
            when (activeMode) {
              "finished" -> "Talks, books, and podcasts you finish appear here cleanly."
              "earlier" ->
                "Older incomplete taps stay tucked away here instead of crowding your Library."
              else -> "Recent talks paused mid-way appear here so you can pick right back up."
            },
        )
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
  onOpenSeries: () -> Unit,
) {
  var showMenu by remember { mutableStateOf(false) }
  val staticRatio =
    if (prog.durationMs > 0) (prog.positionMs.toFloat() / prog.durationMs).coerceIn(0f, 1f) else 0f
  val liveRatio =
    if (isCurrent) {
      val ticks by playbackTicks.collectAsStateWithLifecycle()
      if (ticks.durationMs > 0L) (ticks.positionMs.toFloat() / ticks.durationMs).coerceIn(0f, 1f)
      else staticRatio
    } else staticRatio

  val src = sourceFromSlug(prog.episodeSlug, prog.audioUrl)
  val resolvedThumb =
    remember(prog.imageUrl, prog.episodeSlug, prog.audioUrl) {
      prog.imageUrl?.takeIf { it.isNotBlank() }
        ?: run {
          val ytCandidate = prog.audioUrl.ifBlank { prog.episodeSlug }
          if (ytCandidate.startsWith("ytv:")) {
            val vid = ytCandidate.removePrefix("ytv:").substringBefore(":")
            "https://i.ytimg.com/vi/$vid/hqdefault.jpg"
          } else null
        }
    }
  val subText =
    if (isHistoryItem) {
      formatSpokenItemSubtitle(
        slug = prog.episodeSlug,
        audioUrl = prog.audioUrl,
        seriesTitle = prog.seriesTitle,
        episodeTitle = prog.episodeTitle,
        tailMetric = "Finished",
      )
    } else {
      formatSpokenItemSubtitle(
        slug = prog.episodeSlug,
        audioUrl = prog.audioUrl,
        seriesTitle = prog.seriesTitle,
        episodeTitle = prog.episodeTitle,
        tailMetric = formatRemaining(prog.positionMs, prog.durationMs),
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
            OshoPlayCircleButton(isPlaying = isPlaying, isCurrent = true, onClick = onResume)
          }
          CadenceOverflowButton(itemTitle = prog.episodeTitle, onClick = { showMenu = true })
        },
      )
    }
  }

  if (showMenu) {
    OshoBottomSheet(
      title = prog.episodeTitle,
      subtitle = prog.seriesTitle,
      onDismiss = { showMenu = false },
    ) {
      OshoSheetOptionRow(
        label = "Open Series / Channel",
        icon = Icons.Default.LibraryMusic,
        onClick = {
          showMenu = false
          onOpenSeries()
        },
      )
      if (!isHistoryItem) {
        OshoSheetOptionRow(
          label = "Mark as Completed",
          icon = Icons.Default.CheckCircle,
          onClick = {
            showMenu = false
            onMarkCompleted()
          },
        )
      }
      OshoSheetOptionRow(
        label = if (isHistoryItem) "Remove from History" else "Remove from In Progress",
        icon = Icons.Default.DeleteOutline,
        destructive = true,
        onClick = {
          showMenu = false
          onRemove()
        },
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
  onOpenSeries: (DiscourseSeries) -> Unit,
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
            sourceType = sourceFromSlug(prog.episodeSlug, prog.audioUrl),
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
            sourceType = src,
          )
        )
      },
    )
  }
}
