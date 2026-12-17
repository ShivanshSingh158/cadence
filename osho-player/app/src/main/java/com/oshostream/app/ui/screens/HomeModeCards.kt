package com.oshostream.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oshostream.app.data.local.SpokenContentPurityGate
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.ui.components.CadenceArtwork
import com.oshostream.app.ui.components.CadenceMediaAspectFrame
import com.oshostream.app.ui.components.CadenceOverflowButton
import com.oshostream.app.ui.components.isLandscapeVideoMedia
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.util.DisplayMetaFormatter

@Composable
internal fun HomeModeContextStrip(
    modeLabel: String,
    activeDetailLabel: String,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    Surface(
        color = colors.surface1,
        shape = CadenceTheme.shapes.pill,
        modifier = modifier
            .fillMaxWidth()
            .border(0.75.dp, colors.divider, CadenceTheme.shapes.pill)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$modeLabel  ·  $activeDetailLabel",
                style = CadenceTheme.typography.metadata,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                    .clip(CadenceTheme.shapes.pill)
                    .clickable(onClick = onResetFilters)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear filter",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Clear",
                        style = CadenceTheme.typography.chipLabel,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

/**
 * Tailored card for Osho & contemplative YouTube discourses inside the Discourses mode.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeDiscourseTalkCard(
    episode: DiscourseEpisode,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    val cleanedTitle = DisplayMetaFormatter.sanitizeTitle(episode.title)
    val speakerName = DisplayMetaFormatter.sanitizeTitle(episode.seriesTitle).ifBlank {
        if (SpokenContentPurityGate.isOshoMentioned(episode.title)) "Osho" else "Osho Discourse"
    }
    val metaLine = DisplayMetaFormatter.formatDiscourseMeta(
        speaker = speakerName,
        language = episode.language,
        durationText = episode.durationText,
        durationMs = episode.durationMs,
        isSeries = false
    )

    Column(
        modifier = modifier
            .width(264.dp)
            .clip(CadenceTheme.shapes.card)
            .background(colors.surface1)
            .border(
                width = if (isCurrent) 1.dp else 0.75.dp,
                color = if (isCurrent) colors.accent else colors.divider,
                shape = CadenceTheme.shapes.card
            )
            .combinedClickable(
                onClick = onPlay,
                onLongClick = onMoreClick
            )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            CadenceMediaAspectFrame(
                imageUrl = episode.imageUrl,
                sourceType = inferSourceTypeFromSlug(episode.slug, episode.sourceType),
                fallbackTitle = cleanedTitle,
                isContainerLandscape = true,
                slug = episode.slug,
                cornerRadius = 0.dp,
                isCurrent = isCurrent,
                isPlaying = isPlaying,
                showHairline = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            )
            Surface(
                color = colors.canvas.copy(alpha = 0.86f),
                shape = CadenceTheme.shapes.pill,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Discourse",
                    style = CadenceTheme.typography.microLabel,
                    color = colors.accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!episode.channelAvatarUrl.isNullOrBlank()) {
                    CadenceArtwork(
                        imageUrl = episode.channelAvatarUrl,
                        sourceType = ContentSource.YOUTUBE_CHANNEL,
                        fallbackTitle = speakerName,
                        shape = CircleShape,
                        cornerRadius = 999.dp,
                        targetSizePx = 96,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = speakerName,
                    style = CadenceTheme.typography.microLabel,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = cleanedTitle,
                style = CadenceTheme.typography.mediaTitle,
                color = if (isCurrent) colors.accent else colors.textPrimary,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = metaLine.ifBlank { "Spoken talk" },
                    style = CadenceTheme.typography.metadata,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                CadenceOverflowButton(
                    itemTitle = cleanedTitle,
                    onClick = onMoreClick,
                    flushEnd = true
                )
            }
        }
    }
}

/**
 * Fresh podcaster drop card highlighting the host channel, upload recency, and clean play CTA.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomePodcastDropCard(
    episode: DiscourseEpisode,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onMoreClick: () -> Unit,
    isTrending: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    val cleanedTitle = DisplayMetaFormatter.sanitizeTitle(episode.title)
    val channelName = DisplayMetaFormatter.sanitizeTitle(episode.seriesTitle).ifBlank { "Podcast" }
    val freshness = SpokenContentPurityGate.formatRelativeFreshness(episode.publishedDate)
    val isVeryFresh = (SpokenContentPurityGate.parseAgeDays(episode.publishedDate) ?: 999L) <= 7L
    val footerMeta = DisplayMetaFormatter.formatPodcastMeta(
        creator = channelName,
        publishedDate = episode.publishedDate,
        durationText = episode.durationText,
        durationMs = episode.durationMs,
        viewCount = episode.viewCount,
        isTrending = isTrending
    )

    Column(
        modifier = modifier
            .width(284.dp)
            .clip(CadenceTheme.shapes.card)
            .background(colors.surface1)
            .border(
                width = if (isCurrent) 1.dp else 0.75.dp,
                color = if (isCurrent) colors.accent else colors.divider,
                shape = CadenceTheme.shapes.card
            )
            .combinedClickable(
                onClick = onPlay,
                onLongClick = onMoreClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CadenceArtwork(
                imageUrl = episode.channelAvatarUrl ?: episode.imageUrl,
                sourceType = ContentSource.YOUTUBE_CHANNEL,
                fallbackTitle = channelName,
                shape = CircleShape,
                cornerRadius = 999.dp,
                targetSizePx = 120,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = channelName,
                style = CadenceTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!freshness.isNullOrBlank()) {
                Surface(
                    color = if (isVeryFresh) colors.accentMuted else colors.surface2,
                    shape = CadenceTheme.shapes.pill
                ) {
                    Text(
                        text = freshness,
                        style = CadenceTheme.typography.microLabel,
                        color = if (isVeryFresh) colors.accent else colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        CadenceMediaAspectFrame(
            imageUrl = episode.imageUrl,
            sourceType = inferSourceTypeFromSlug(episode.slug, episode.sourceType),
            fallbackTitle = cleanedTitle,
            isContainerLandscape = true,
            slug = episode.slug,
            cornerRadius = 0.dp,
            isCurrent = isCurrent,
            isPlaying = isPlaying,
            showHairline = false,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        )
        Column(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = cleanedTitle,
                style = CadenceTheme.typography.mediaTitle,
                color = if (isCurrent) colors.accent else colors.textPrimary,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 6.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = footerMeta.ifBlank { "Episode" },
                    style = CadenceTheme.typography.metadata,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onPlay),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = colors.primaryCta,
                            shape = CircleShape,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isCurrent && isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isCurrent && isPlaying) "Pause $cleanedTitle" else "Play $cleanedTitle",
                                    tint = colors.onPrimaryCta,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    CadenceOverflowButton(
                        itemTitle = cleanedTitle,
                        onClick = onMoreClick,
                        flushEnd = true
                    )
                }
            }
        }
    }
}

/**
 * Clean 2:3 book cover card for Audiobooks & Complete Book Series with author & language metadata.
 */
internal fun isTruePortraitBookCover(book: DiscourseSeries): Boolean {
    val u = book.imageUrl.orEmpty()
    return u.contains("covers.openlibrary.org", ignoreCase = true) ||
        u.contains("books.google.com", ignoreCase = true) ||
        u.contains("googleusercontent.com", ignoreCase = true)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeBookCoverCard(
    book: DiscourseSeries,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    usePortraitRatio: Boolean? = null
) {
    val colors = CadenceTheme.colors
    val cleanedTitle = DisplayMetaFormatter.sanitizeTitle(book.title)
        .substringBefore("—")
        .substringBefore(" - ")
        .trim()
        .ifBlank { DisplayMetaFormatter.sanitizeTitle(book.title) }
    val rawAuthor = book.channelName
        ?.substringBefore('•')
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.let { DisplayMetaFormatter.sanitizeTitle(it) }
        ?: "Audiobook"
    val metaLine = DisplayMetaFormatter.formatBookMeta(
        author = "",
        episodeCount = book.episodeCount,
        language = book.language
    )

    val effectiveSource = inferSourceTypeFromSlug(book.slug, book.sourceType)
    val nativePortrait = isTruePortraitBookCover(book)
    val isPortraitBook = usePortraitRatio ?: (nativePortrait || book.imageUrl.isNullOrBlank())
    val cardWidth = if (isPortraitBook) 144.dp else 216.dp
    val frameAspect = if (isPortraitBook) 2f / 3f else 16f / 9f

    Column(
        modifier = modifier
            .width(cardWidth)
            .clip(CadenceTheme.shapes.card)
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onMoreClick
            )
    ) {
        CadenceMediaAspectFrame(
            imageUrl = book.imageUrl,
            sourceType = effectiveSource,
            fallbackTitle = cleanedTitle,
            isContainerLandscape = !isPortraitBook,
            slug = book.slug,
            fitContent = !isPortraitBook && nativePortrait,
            cornerRadius = CadenceTheme.shapes.artworkRadius,
            isCurrent = isCurrent,
            isPlaying = isPlaying,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(frameAspect)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = cleanedTitle,
            style = CadenceTheme.typography.mediaTitle,
            color = if (isCurrent) colors.accent else colors.textPrimary,
            minLines = 1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = rawAuthor,
            style = CadenceTheme.typography.metadata,
            color = colors.textSecondary,
            minLines = 1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = metaLine,
                style = CadenceTheme.typography.microLabel,
                color = colors.textMuted,
                minLines = 1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            CadenceOverflowButton(
                itemTitle = cleanedTitle,
                onClick = onMoreClick,
                flushEnd = true
            )
        }
    }
}
