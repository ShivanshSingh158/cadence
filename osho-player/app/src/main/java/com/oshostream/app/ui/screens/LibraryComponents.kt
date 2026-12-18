package com.oshostream.app.ui.screens

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.data.local.BookmarkEntity
import com.oshostream.app.data.local.CustomPlaylistEntity
import com.oshostream.app.data.local.DownloadEntity
import com.oshostream.app.data.local.FollowedChannelEntity
import com.oshostream.app.data.local.LISTEN_LATER_PLAYLIST_ID
import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.local.PlaylistTrackEntity
import com.oshostream.app.data.local.SavedSeriesEntity
import com.oshostream.app.data.local.toDiscourseEpisode
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.ui.components.AnimatedEqualizerBars
import com.oshostream.app.ui.components.CadenceOverflowButton
import com.oshostream.app.ui.components.DiscourseArtwork
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.OshoBottomSheet
import com.oshostream.app.ui.components.OshoCollageArtwork
import com.oshostream.app.ui.components.OshoPlayCircleButton
import com.oshostream.app.ui.components.OshoPrimaryButton
import com.oshostream.app.ui.components.OshoSelectableChip
import com.oshostream.app.ui.components.OshoSheetOptionRow
import com.oshostream.app.ui.components.oshoPressClickable
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.rememberCadenceScreenGutter
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.DisplayMetaFormatter
import com.oshostream.app.ui.util.QuoteCardSharer
import com.oshostream.app.ui.util.formatDuration

internal enum class LibrarySortMode(
  val key: String,
  val shortLabel: String,
  val fullLabel: String,
) {
  RECENT("recent", "Recents", "Recently Updated & Played"),
  TITLE("title", "A–Z", "Alphabetical (A–Z)"),
  SOURCE("source", "Creator", "Creator / Source"),
  WEIGHT("weight", "Size", "Episode Count / Duration");

  companion object {
    fun fromKey(key: String): LibrarySortMode =
      when (key.lowercase()) {
        "creator" -> SOURCE
        else -> entries.firstOrNull { it.key == key } ?: RECENT
      }
  }
}

internal enum class LibraryItemKind {
  CHANNEL,
  PLAYLIST,
  SERIES,
}

internal data class LibraryCollectionEntry(
  val slug: String,
  val title: String,
  val subtitle: String,
  val imageUrl: String?,
  val sourceType: ContentSource,
  val addedAt: Long,
  val weight: Int,
  val kind: LibraryItemKind,
  val series: DiscourseSeries? = null,
  val followedChannel: FollowedChannelEntity? = null,
  val playlist: CustomPlaylistEntity? = null,
  val playlistTracks: List<PlaylistTrackEntity> = emptyList(),
)

internal data class LibraryDerivedLists(
  val activeProgress: List<PlaybackProgressEntity> = emptyList(),
  val staleProgress: List<PlaybackProgressEntity> = emptyList(),
  val completedProgress: List<PlaybackProgressEntity> = emptyList(),
  val completedSlugs: Set<String> = emptySet(),
  val unifiedCollection: List<LibraryCollectionEntry> = emptyList(),
  val filteredDownloads: List<DownloadEntity> = emptyList(),
  val completedDownloadCount: Int = 0,
  val groupedDownloads: Map<String, List<DownloadEntity>> = emptyMap(),
  val filteredBookmarks: List<BookmarkEntity> = emptyList(),
)

internal fun normalizeLibraryFilterKey(raw: String): String =
  when (raw) {
    "all" -> "all"
    "channels" -> "channels"
    "playlists_series", "playlists", "saved" -> "playlists_series"
    "downloads", "offline" -> "downloads"
    "history_moments", "progress", "moments", "bookmarks" -> "history_moments"
    else -> "all"
  }

internal fun buildUnifiedLibraryEntries(
  followedChannels: List<FollowedChannelEntity>,
  customPlaylists: List<CustomPlaylistEntity>,
  tracksByPlaylist: Map<String, List<PlaylistTrackEntity>>,
  savedSeries: List<SavedSeriesEntity>,
  pinnedItemKeys: Set<String>,
  filterKey: String,
  query: String,
  sortMode: LibrarySortMode,
  sortDescending: Boolean,
): List<LibraryCollectionEntry> {
  val q = query.trim().lowercase()
  val normalizedFilter = normalizeLibraryFilterKey(filterKey)
  val followedChannelSlugs =
    followedChannels.mapTo(HashSet()) { ch ->
      if (ch.channelId.startsWith("rss:")) ch.channelId else "ytch:${ch.channelId}"
    }
  val entriesBySlug = LinkedHashMap<String, LibraryCollectionEntry>()

  if (normalizedFilter == "all" || normalizedFilter == "channels") {
    followedChannels.forEach { ch ->
      val isRss = ch.channelId.startsWith("rss:")
      val chSlug = if (isRss) ch.channelId else "ytch:${ch.channelId}"
      val subtitle = if (isRss) "Podcast RSS" else "Followed Channel"
      if (q.isBlank() || ch.channelName.lowercase().contains(q) || subtitle.lowercase().contains(q)) {
        val chSeries =
          DiscourseSeries(
            slug = chSlug,
            title = ch.channelName,
            language = if (isRss) "Podcast RSS" else "channel",
            episodeCount = 0,
            imageUrl = ch.avatarUrl,
            sourceType = ContentSource.YOUTUBE_CHANNEL,
            channelId = ch.channelId,
            channelName = ch.channelName,
          )
        entriesBySlug[chSlug] =
          LibraryCollectionEntry(
            slug = chSlug,
            title = ch.channelName,
            subtitle = subtitle,
            imageUrl = ch.avatarUrl,
            sourceType = ContentSource.YOUTUBE_CHANNEL,
            addedAt = ch.followedAt,
            weight = 1000,
            kind = LibraryItemKind.CHANNEL,
            series = chSeries,
            followedChannel = ch,
          )
      }
    }
  }

  if (normalizedFilter == "all" || normalizedFilter == "playlists_series") {
    customPlaylists.forEach { pl ->
      if (pl.playlistId == LISTEN_LATER_PLAYLIST_ID) return@forEach
      val tracks = tracksByPlaylist[pl.playlistId].orEmpty()
      if (
        q.isBlank() ||
          pl.name.lowercase().contains(q) ||
          pl.description.lowercase().contains(q)
      ) {
        val totalMs = tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
        val talkUnit = if (tracks.size == 1) "talk" else "talks"
        val metaParts = buildList {
          add("Playlist")
          add("${tracks.size} $talkUnit")
          if (totalMs > 0L) add(formatDuration(totalMs))
          else if (pl.description.isNotBlank()) add(pl.description)
        }
        val slug = "pl:${pl.playlistId}"
        entriesBySlug[slug] =
          LibraryCollectionEntry(
            slug = slug,
            title = pl.name,
            subtitle = metaParts.joinToString(" • "),
            imageUrl = pl.coverImageUrl,
            sourceType = ContentSource.OSHO_WORLD,
            addedAt = maxOf(pl.lastPlayedAt, pl.updatedAt),
            weight = tracks.size.coerceAtLeast(1),
            kind = LibraryItemKind.PLAYLIST,
            playlist = pl,
            playlistTracks = tracks,
          )
      }
    }

    savedSeries.forEach { s ->
      if (entriesBySlug.containsKey(s.seriesSlug) || followedChannelSlugs.contains(s.seriesSlug)) {
        return@forEach
      }
      if (
        q.isBlank() || s.title.lowercase().contains(q) || s.language.lowercase().contains(q)
      ) {
        val src = sourceFromSlug(s.seriesSlug, "")
        val seriesObj =
          DiscourseSeries(
            slug = s.seriesSlug,
            title = s.title,
            language = s.language,
            episodeCount = s.episodeCount,
            imageUrl = s.imageUrl,
            sourceType = src,
          )
        entriesBySlug[s.seriesSlug] =
          LibraryCollectionEntry(
            slug = s.seriesSlug,
            title = s.title,
            subtitle = formatSavedMeta(s, src),
            imageUrl = s.imageUrl,
            sourceType = src,
            addedAt = s.savedAt,
            weight = s.episodeCount,
            kind = LibraryItemKind.SERIES,
            series = seriesObj,
          )
      }
    }
  }

  val baseList = entriesBySlug.values.toList()
  val sorted =
    when (sortMode) {
      LibrarySortMode.TITLE -> baseList.sortedBy { it.title.lowercase() }
      LibrarySortMode.SOURCE ->
        baseList.sortedWith(
          compareBy<LibraryCollectionEntry> { it.kind.ordinal }
            .thenBy { it.sourceType.ordinal }
            .thenBy { it.title.lowercase() }
        )
      LibrarySortMode.WEIGHT -> baseList.sortedByDescending { it.weight }
      LibrarySortMode.RECENT -> baseList.sortedByDescending { it.addedAt }
    }.let { if (sortDescending) it.reversed() else it }

  val pinned = sorted.filter { pinnedItemKeys.contains(it.slug) }
  val unpinned = sorted.filterNot { pinnedItemKeys.contains(it.slug) }
  return pinned + unpinned
}

internal fun isCollectionActive(
  entry: LibraryCollectionEntry,
  activeEpisodeSlug: String?,
  activeSeriesSlug: String?,
): Boolean {
  if (activeSeriesSlug == null && activeEpisodeSlug == null) return false
  return when (entry.kind) {
    LibraryItemKind.PLAYLIST ->
      entry.playlistTracks.any { it.episodeSlug == activeEpisodeSlug }
    LibraryItemKind.CHANNEL,
    LibraryItemKind.SERIES ->
      activeSeriesSlug == entry.slug ||
        (activeEpisodeSlug != null && activeEpisodeSlug.startsWith("${entry.slug}/"))
  }
}

@Composable
internal fun LibraryPinnedSystemRow(
  title: String,
  subtitle: String,
  icon: ImageVector,
  badgeBrush: Brush,
  imageUrl: String? = null,
  pinned: Boolean = true,
  isCurrent: Boolean = false,
  isPlaying: Boolean = false,
  onClick: () -> Unit,
  trailingAction: (@Composable () -> Unit)? = null,
) {
  val colors = CadenceTheme.colors
  val spacing = CadenceTheme.spacing
  val gutter = rememberCadenceScreenGutter()
  Surface(
    color = if (isCurrent) colors.surface2 else Color.Transparent,
    shape = CadenceTheme.shapes.control,
    modifier =
      Modifier.fillMaxWidth()
        .defaultMinSize(minHeight = spacing.rowMinHeight)
        .padding(horizontal = gutter)
        .clip(CadenceTheme.shapes.control)
        .oshoPressClickable(pressedScale = 0.985f, onClick = onClick),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth().padding(horizontal = spacing.space8, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(56.dp)
            .clip(CadenceTheme.shapes.artwork)
            .background(badgeBrush),
        contentAlignment = Alignment.Center,
      ) {
        if (!imageUrl.isNullOrBlank()) {
          DiscourseArtwork(
            imageUrl = imageUrl,
            sourceType = ContentSource.OSHO_WORLD,
            fallbackTitle = title,
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 8,
          )
        } else {
          Icon(
            icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(25.dp),
          )
        }
        if (isCurrent) {
          Box(
            modifier = Modifier.matchParentSize().background(colors.canvas.copy(alpha = 0.56f)),
            contentAlignment = Alignment.Center,
          ) {
            AnimatedEqualizerBars(isPlaying = isPlaying, color = colors.accent)
          }
        }
      }
      Spacer(modifier = Modifier.width(spacing.artworkToText))
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(spacing.metadataToTitle),
      ) {
        Text(
          text = title,
          style = CadenceTheme.typography.mediaTitle,
          color = if (isCurrent) colors.accent else colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          if (pinned) {
            Icon(
              Icons.Default.PushPin,
              contentDescription = "Pinned",
              tint = colors.accent,
              modifier = Modifier.size(12.dp),
            )
          }
          Text(
            text = subtitle,
            style = CadenceTheme.typography.metadata,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Spacer(modifier = Modifier.width(spacing.textToAction))
      if (trailingAction != null) {
        trailingAction()
      } else {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = null,
          tint = colors.textSecondary,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun UnifiedCollectionRow(
  entry: LibraryCollectionEntry,
  isCurrent: Boolean,
  isPlaying: Boolean,
  isPinned: Boolean = false,
  onOpen: () -> Unit,
  onPlayToggle: () -> Unit,
  onLongPress: () -> Unit,
) {
  val colors = CadenceTheme.colors
  val spacing = CadenceTheme.spacing
  val gutter = rememberCadenceScreenGutter()
  val isChannel = entry.kind == LibraryItemKind.CHANNEL
  val corner = if (isChannel) 28 else 8

  Surface(
    color = if (isCurrent) colors.surface2 else Color.Transparent,
    shape = CadenceTheme.shapes.control,
    modifier =
      Modifier.fillMaxWidth()
        .defaultMinSize(minHeight = spacing.rowMinHeight)
        .padding(horizontal = gutter)
        .clip(CadenceTheme.shapes.control)
        .combinedClickable(onClick = onOpen, onLongClick = onLongPress),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth().padding(horizontal = spacing.space8, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(56.dp)
            .clip(if (isChannel) CircleShape else CadenceTheme.shapes.artwork)
            .background(colors.surface1),
        contentAlignment = Alignment.Center,
      ) {
        if (entry.kind == LibraryItemKind.PLAYLIST) {
          val collageUrls =
            entry.playlistTracks
              .mapNotNull { it.imageUrl?.takeIf(String::isNotBlank) }
              .distinct()
              .take(4)
          when {
            !entry.imageUrl.isNullOrBlank() && collageUrls.size < 4 -> {
              DiscourseArtwork(
                imageUrl = entry.imageUrl,
                fallbackTitle = entry.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 8,
              )
            }
            collageUrls.isNotEmpty() -> {
              OshoCollageArtwork(
                imageUrls = collageUrls,
                fallbackTitle = entry.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 8,
              )
            }
            else -> {
              Icon(
                Icons.AutoMirrored.Filled.PlaylistPlay,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(26.dp),
              )
            }
          }
        } else {
          DiscourseArtwork(
            imageUrl = entry.imageUrl,
            sourceType = entry.sourceType,
            fallbackTitle = entry.title,
            modifier = Modifier.size(56.dp),
            cornerRadius = corner,
          )
        }
        if (isCurrent) {
          Box(
            modifier = Modifier.matchParentSize().background(colors.canvas.copy(alpha = 0.56f)),
            contentAlignment = Alignment.Center,
          ) {
            AnimatedEqualizerBars(isPlaying = isPlaying, color = colors.accent)
          }
        }
      }
      Spacer(modifier = Modifier.width(spacing.artworkToText))
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(spacing.metadataToTitle),
      ) {
        Text(
          text = DisplayMetaFormatter.sanitizeTitle(entry.title),
          style = CadenceTheme.typography.mediaTitle,
          color = if (isCurrent) colors.accent else colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          if (isPinned) {
            Icon(
              Icons.Default.PushPin,
              contentDescription = "Pinned",
              tint = colors.accent,
              modifier = Modifier.size(12.dp),
            )
          }
          Text(
            text = entry.subtitle,
            style = CadenceTheme.typography.metadata,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Spacer(modifier = Modifier.width(spacing.textToAction))
      if (isCurrent) {
        OshoPlayCircleButton(isPlaying = isPlaying, isCurrent = true, onClick = onPlayToggle)
      }
      CadenceOverflowButton(itemTitle = entry.title, onClick = onLongPress)
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
internal fun LazyListScope.unifiedCollectionGridItems(
  keyPrefix: String,
  entries: List<LibraryCollectionEntry>,
  columns: Int,
  pinnedItemKeys: Set<String> = emptySet(),
  activeEpisodeSlug: String?,
  activeSeriesSlug: String?,
  isPlayerPlaying: Boolean,
  onOpen: (LibraryCollectionEntry) -> Unit,
  onLongPress: (LibraryCollectionEntry) -> Unit,
) {
  val safeCols = columns.coerceAtLeast(1)
  val chunkedRows = entries.chunked(safeCols)
  items(
    items = chunkedRows,
    key = { row -> "${keyPrefix}_${row.joinToString("_") { it.slug }}" },
    contentType = { "collection_grid_row" },
  ) { rowEntries ->
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val gutter = rememberCadenceScreenGutter()
    Row(
      horizontalArrangement = Arrangement.spacedBy(spacing.space12),
      modifier = Modifier.fillMaxWidth().padding(horizontal = gutter),
    ) {
      rowEntries.forEach { entry ->
        val isCh = entry.kind == LibraryItemKind.CHANNEL
        val isPinned = pinnedItemKeys.contains(entry.slug)
        val isItemActive = isCollectionActive(entry, activeEpisodeSlug, activeSeriesSlug)
        val isItemPlaying = isItemActive && isPlayerPlaying
        val artShape = if (isCh) CircleShape else CadenceTheme.shapes.artwork
        Column(
          modifier =
            Modifier.weight(1f)
              .combinedClickable(
                onClick = { onOpen(entry) },
                onLongClick = { onLongPress(entry) },
              )
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .aspectRatio(1f)
                .clip(artShape)
                .background(colors.surface1)
                .then(
                  if (isItemActive) {
                    Modifier.border(1.25.dp, colors.accent, artShape)
                  } else Modifier
                ),
            contentAlignment = Alignment.Center,
          ) {
            if (entry.kind == LibraryItemKind.PLAYLIST) {
              val collageUrls =
                entry.playlistTracks
                  .mapNotNull { it.imageUrl?.takeIf(String::isNotBlank) }
                  .distinct()
                  .take(4)
              when {
                !entry.imageUrl.isNullOrBlank() && collageUrls.size < 4 -> {
                  DiscourseArtwork(
                    imageUrl = entry.imageUrl,
                    fallbackTitle = entry.title,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 8,
                  )
                }
                collageUrls.isNotEmpty() -> {
                  OshoCollageArtwork(
                    imageUrls = collageUrls,
                    fallbackTitle = entry.title,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 8,
                  )
                }
                else -> {
                  Icon(
                    Icons.AutoMirrored.Filled.PlaylistPlay,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(34.dp),
                  )
                }
              }
            } else {
              DiscourseArtwork(
                imageUrl = entry.imageUrl,
                sourceType = entry.sourceType,
                fallbackTitle = entry.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = if (isCh) 180 else 8,
              )
            }
            if (isPinned) {
              Surface(
                color = colors.canvas.copy(alpha = 0.85f),
                shape = CircleShape,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.PushPin,
                  contentDescription = "Pinned",
                  tint = colors.accent,
                  modifier = Modifier.padding(6.dp).size(13.dp),
                )
              }
            }
            if (isItemActive) {
              Surface(
                color = colors.canvas.copy(alpha = 0.85f),
                shape = CircleShape,
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
              ) {
                AnimatedEqualizerBars(
                  isPlaying = isItemPlaying,
                  color = colors.accent,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(spacing.cardPadding))
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(spacing.metadataToTitle),
            ) {
              Text(
                text = DisplayMetaFormatter.sanitizeTitle(entry.title),
                style = CadenceTheme.typography.mediaTitle,
                color = if (isItemActive) colors.accent else colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = entry.subtitle,
                style = CadenceTheme.typography.metadata,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            CadenceOverflowButton(itemTitle = entry.title, onClick = { onLongPress(entry) })
          }
        }
      }
      repeat(safeCols - rowEntries.size) { Spacer(modifier = Modifier.weight(1f)) }
    }
  }
}

@Composable
internal fun LibrarySortSheet(
  sortMode: LibrarySortMode,
  sortDescending: Boolean,
  onSelectSortMode: (LibrarySortMode) -> Unit,
  onToggleDescending: () -> Unit,
  onDismiss: () -> Unit,
) {
  OshoBottomSheet(title = "Sort Library By", onDismiss = onDismiss) {
    LibrarySortMode.entries.forEach { mode ->
      OshoSheetOptionRow(
        label = mode.fullLabel,
        icon = Icons.Default.SwapVert,
        isSelected = sortMode == mode,
        onClick = {
          onSelectSortMode(mode)
          onDismiss()
        },
      )
    }
    HorizontalDivider(
      color = OshoColors.DividerHairline,
      modifier = Modifier.padding(vertical = 4.dp),
    )
    OshoSheetOptionRow(
      label =
        if (sortDescending) "Order: Reverse / Oldest / Z–A" else "Order: Default / Newest / A–Z",
      subtitle = "Tap to flip sort direction",
      icon = if (sortDescending) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
      isSelected = sortDescending,
      onClick = {
        onToggleDescending()
        onDismiss()
      },
    )
  }
}

@Composable
internal fun LibraryCollectionContextSheet(
  entry: LibraryCollectionEntry,
  isPinned: Boolean,
  onTogglePin: () -> Unit,
  onPlay: (DiscourseSeries) -> Unit,
  onOpen: (DiscourseSeries) -> Unit,
  onDownloadNext: (DiscourseSeries) -> Unit,
  onShare: (DiscourseSeries) -> Unit,
  onRequestUnfollowChannel: (FollowedChannelEntity) -> Unit,
  onUnsaveSeries: (DiscourseSeries) -> Unit,
  onDismiss: () -> Unit,
) {
  val series = entry.series ?: return
  val isCh = entry.followedChannel != null
  OshoBottomSheet(
    title = entry.title,
    subtitle = entry.subtitle,
    onDismiss = onDismiss,
  ) {
    OshoSheetOptionRow(
      label = if (isPinned) "Unpin from Top" else "Pin to Top of Library",
      icon = Icons.Default.PushPin,
      isSelected = isPinned,
      onClick = {
        onTogglePin()
        onDismiss()
      },
    )
    OshoSheetOptionRow(
      label = "Play / Resume",
      icon = Icons.Default.PlayArrow,
      onClick = {
        onPlay(series)
        onDismiss()
      },
    )
    OshoSheetOptionRow(
      label = "Open Full Episode List",
      icon = Icons.Default.LibraryMusic,
      onClick = {
        onOpen(series)
        onDismiss()
      },
    )
    OshoSheetOptionRow(
      label = "Download Next 5 Unplayed",
      icon = Icons.Outlined.DownloadForOffline,
      onClick = {
        onDownloadNext(series)
        onDismiss()
      },
    )
    OshoSheetOptionRow(
      label = if (isCh) "Share Channel" else "Share Series",
      icon = Icons.Default.Share,
      onClick = {
        onShare(series)
        onDismiss()
      },
    )
    OshoSheetOptionRow(
      label = if (isCh) "Unfollow Channel" else "Unfollow Show",
      icon = Icons.Default.DeleteOutline,
      destructive = true,
      onClick = {
        onDismiss()
        if (entry.followedChannel != null) {
          onRequestUnfollowChannel(entry.followedChannel)
        } else {
          onUnsaveSeries(series)
        }
      },
    )
  }
}

@Composable
internal fun LibraryEditBookmarkSheet(
  bookmark: BookmarkEntity,
  onShareBookmarkQuote: ((BookmarkEntity) -> Unit)?,
  onEditBookmarkNote: (Long, String) -> Unit,
  context: Context,
  clipboard: ClipboardManager,
  onDismiss: () -> Unit,
) {
  var draft by remember(bookmark.id) { mutableStateOf(bookmark.note) }
  OshoBottomSheet(
    title = "Edit Wisdom Note",
    subtitle = "${bookmark.episodeTitle} • ${formatDuration(bookmark.timestampMs)}",
    onDismiss = onDismiss,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Surface(
        color = OshoColors.SurfaceControlTint,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        BasicTextField(
          value = draft,
          onValueChange = { draft = it },
          textStyle =
            TextStyle(color = OshoColors.TextPrimary, fontSize = 15.sp, lineHeight = 22.sp),
          cursorBrush = SolidColor(OshoColors.AccentGlow),
          modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp, max = 180.dp).padding(14.dp),
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OshoActionPill(
          label = "Share Card",
          icon = Icons.Default.Share,
          filled = false,
          onClick = {
            val cleanNote = draft.ifBlank { bookmark.note }
            if (onShareBookmarkQuote != null) {
              onShareBookmarkQuote(bookmark.copy(note = cleanNote))
            } else {
              val src = sourceFromSlug(bookmark.episodeSlug, "")
              QuoteCardSharer.shareQuoteImage(
                context = context,
                quote = cleanNote,
                episodeTitle = bookmark.episodeTitle,
                seriesTitle =
                  "${
                    bookmark.seriesTitle.ifBlank {
                      if (src == ContentSource.OSHO_WORLD) "Spoken Discourse" else "Spoken Insight"
                    }
                  } • ${formatDuration(bookmark.timestampMs)}",
                creatorName = bookmark.seriesTitle.ifBlank { "Cadence" },
              )
            }
          },
        )
        OshoActionPill(
          label = "Copy",
          icon = Icons.Default.ContentCopy,
          filled = false,
          onClick = {
            clipboard.setText(
              AnnotatedString(
                "${bookmark.episodeTitle} (${formatDuration(bookmark.timestampMs)})\n\"${draft}\""
              )
            )
          },
        )
        OshoActionPill(
          label = "Save",
          icon = Icons.Default.Check,
          onClick = {
            onEditBookmarkNote(bookmark.id, draft)
            onDismiss()
          },
        )
      }
    }
  }
}

@Composable
internal fun LibraryCreateMenuSheet(
  onNewPlaylist: () -> Unit,
  onAddPodcastLink: () -> Unit,
  onDismiss: () -> Unit,
) {
  OshoBottomSheet(
    title = "Add to Library",
    subtitle = "Create a playlist or follow a podcast",
    onDismiss = onDismiss,
  ) {
    OshoSheetOptionRow(
      label = "New Playlist",
      subtitle = "Group talks, books & episodes in one place",
      icon = Icons.AutoMirrored.Filled.PlaylistPlay,
      onClick = {
        onDismiss()
        onNewPlaylist()
      },
    )
    OshoSheetOptionRow(
      label = "Add Podcast Link",
      subtitle = "Paste a podcast link or import your podcast list",
      icon = Icons.Default.Podcasts,
      onClick = {
        onDismiss()
        onAddPodcastLink()
      },
    )
  }
}

@Composable
internal fun LibraryCreatePlaylistSheet(
  onCreatePlaylist: (name: String, desc: String, starterMode: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var plName by remember { mutableStateOf("") }
  var plDesc by remember { mutableStateOf("") }
  var starterMode by remember { mutableStateOf("empty") }
  OshoBottomSheet(
    title = "New Playlist",
    subtitle = "Name it — next you'll open the full playlist to add talks",
    onDismiss = onDismiss,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      OutlinedTextField(
        value = plName,
        onValueChange = { plName = it },
        label = { Text("Playlist name") },
        placeholder = { Text("e.g. Morning Meditation", color = OshoColors.TextSecondary) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedTextColor = OshoColors.TextPrimary,
            unfocusedTextColor = OshoColors.TextPrimary,
            focusedBorderColor = OshoColors.AccentGlow,
            unfocusedBorderColor = OshoColors.DividerHairline,
            focusedLabelColor = OshoColors.AccentGlow,
            unfocusedLabelColor = OshoColors.TextSecondary,
          ),
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = plDesc,
        onValueChange = { plDesc = it },
        label = { Text("Short note (optional)") },
        placeholder = { Text("What is this playlist for?", color = OshoColors.TextSecondary) },
        singleLine = false,
        maxLines = 3,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedTextColor = OshoColors.TextPrimary,
            unfocusedTextColor = OshoColors.TextPrimary,
            focusedBorderColor = OshoColors.AccentGlow,
            unfocusedBorderColor = OshoColors.DividerHairline,
            focusedLabelColor = OshoColors.AccentGlow,
            unfocusedLabelColor = OshoColors.TextSecondary,
          ),
        modifier = Modifier.fillMaxWidth(),
      )
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("START WITH", style = OshoTypography.microBadge, color = OshoColors.TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("empty" to "Empty", "recent" to "Recent Talks", "saved" to "Suggested").forEach {
            (modeKey, modeLabel) ->
            OshoSelectableChip(
              label = modeLabel,
              selected = starterMode == modeKey,
              onClick = { starterMode = modeKey },
            )
          }
        }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        OshoPrimaryButton(
          label = "Create Playlist",
          leadingIcon = Icons.Default.Check,
          enabled = plName.isNotBlank(),
          onClick = {
            if (plName.isNotBlank()) {
              onCreatePlaylist(plName.trim(), plDesc.trim(), starterMode)
              onDismiss()
            }
          },
          modifier = Modifier.fillMaxWidth().height(46.dp),
        )
      }
    }
  }
}

@Composable
internal fun LibraryManagePlaylistSheet(
  playlist: CustomPlaylistEntity,
  tracks: List<PlaylistTrackEntity>,
  isPinned: Boolean,
  onOpenPlaylist: () -> Unit,
  onPlayPlaylist: () -> Unit,
  onUpdatePlaylistDetails: (name: String, desc: String) -> Unit,
  onSharePlaylist: (List<DiscourseEpisode>) -> Unit,
  onDownloadAll: () -> Unit,
  onTogglePin: () -> Unit,
  onDuplicate: () -> Unit,
  onRequestDelete: () -> Unit,
  onDismiss: () -> Unit,
) {
  var draft by remember(playlist.playlistId) { mutableStateOf(playlist.name) }
  var draftDesc by remember(playlist.playlistId) { mutableStateOf(playlist.description) }
  var showRenameFields by remember(playlist.playlistId) { mutableStateOf(false) }

  OshoBottomSheet(
    title = playlist.name,
    subtitle = "${tracks.size} talks",
    onDismiss = onDismiss,
  ) {
    if (showRenameFields) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = draft,
          onValueChange = { draft = it },
          label = { Text("Playlist title") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = OshoColors.TextPrimary,
              unfocusedTextColor = OshoColors.TextPrimary,
              focusedBorderColor = OshoColors.AccentGlow,
              unfocusedBorderColor = OshoColors.DividerHairline,
              focusedLabelColor = OshoColors.AccentGlow,
              unfocusedLabelColor = OshoColors.TextSecondary,
            ),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = draftDesc,
          onValueChange = { draftDesc = it },
          label = { Text("Description (optional)") },
          singleLine = false,
          maxLines = 3,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = OshoColors.TextPrimary,
              unfocusedTextColor = OshoColors.TextPrimary,
              focusedBorderColor = OshoColors.AccentGlow,
              unfocusedBorderColor = OshoColors.DividerHairline,
              focusedLabelColor = OshoColors.AccentGlow,
              unfocusedLabelColor = OshoColors.TextSecondary,
            ),
          modifier = Modifier.fillMaxWidth(),
        )
        OshoActionPill(
          label = "Save Details",
          icon = Icons.Default.Check,
          enabled = draft.isNotBlank(),
          onClick = {
            if (draft.isNotBlank()) {
              onUpdatePlaylistDetails(draft.trim(), draftDesc.trim())
              onDismiss()
            }
          },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    } else {
      OshoSheetOptionRow(
        label = "Open Playlist",
        icon = Icons.AutoMirrored.Filled.PlaylistPlay,
        onClick = {
          onDismiss()
          onOpenPlaylist()
        },
      )
      if (tracks.isNotEmpty()) {
        OshoSheetOptionRow(
          label = "Play Playlist",
          icon = Icons.Default.PlayArrow,
          onClick = {
            onDismiss()
            onPlayPlaylist()
          },
        )
      }
      OshoSheetOptionRow(
        label = "Edit Name & Description",
        icon = Icons.Default.Edit,
        onClick = { showRenameFields = true },
      )
      OshoSheetOptionRow(
        label = "Share Playlist",
        icon = Icons.Default.Share,
        onClick = {
          val episodes = tracks.sortedBy { it.positionOrder }.map { it.toDiscourseEpisode() }
          onSharePlaylist(episodes)
          onDismiss()
        },
      )
      OshoSheetOptionRow(
        label = "Download all",
        icon = Icons.Outlined.DownloadForOffline,
        onClick = {
          onDownloadAll()
          onDismiss()
        },
      )
      OshoSheetOptionRow(
        label = if (isPinned) "Unpin from Top" else "Pin Playlist to Top",
        icon = Icons.Default.PushPin,
        isSelected = isPinned,
        onClick = {
          onTogglePin()
          onDismiss()
        },
      )
      OshoSheetOptionRow(
        label = "Duplicate Playlist",
        icon = Icons.Default.FileCopy,
        onClick = {
          onDuplicate()
          onDismiss()
        },
      )
      OshoSheetOptionRow(
        label = "Delete Playlist",
        icon = Icons.Default.DeleteOutline,
        destructive = true,
        onClick = {
          onDismiss()
          onRequestDelete()
        },
      )
    }
  }
}

@Composable
internal fun LibraryRssSheet(
  onSubscribePodcastRssOrOpml: (String, (Boolean, String?) -> Unit) -> Unit,
  onDismiss: () -> Unit,
) {
  var rssInput by remember { mutableStateOf("") }
  var isSubscribingRss by remember { mutableStateOf(false) }
  var rssErrorText by remember { mutableStateOf<String?>(null) }

  OshoBottomSheet(
    title = "Add Podcast RSS or OPML",
    subtitle = "Paste a podcast RSS feed URL or OPML XML export",
    onDismiss = { if (!isSubscribingRss) onDismiss() },
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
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
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Color.White,
            unfocusedBorderColor = OshoColors.DividerHairline,
            errorBorderColor = OshoColors.DestructiveCoral,
          ),
        modifier = Modifier.fillMaxWidth(),
      )
      rssErrorText?.let { errMsg ->
        Text(text = errMsg, color = OshoColors.DestructiveCoral, fontSize = 12.sp)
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
                  onDismiss()
                } else {
                  rssErrorText = err ?: "Could not validate RSS feed or OPML"
                }
              }
            }
          },
          modifier = Modifier.weight(1f).height(46.dp),
        )
        OshoActionPill(
          label = "Cancel",
          filled = false,
          enabled = !isSubscribingRss,
          onClick = onDismiss,
          modifier = Modifier.height(46.dp),
        )
      }
    }
  }
}
