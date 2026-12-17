package com.oshostream.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.CadenceMediaAspectFrame
import com.oshostream.app.ui.components.CadenceOverflowButton
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.isLandscapeVideoMedia
import com.oshostream.app.ui.components.oshoPressClickable
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.util.DisplayMetaFormatter
import com.oshostream.app.ui.util.cleanEpisodeNotes

@Composable
internal fun HomeJournalSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = CadenceTheme.typography.sectionTitle,
            color = CadenceTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(CadenceTheme.shapes.pill)
                    .semantics(mergeDescendants = true) { role = Role.Button }
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionLabel,
                    style = CadenceTheme.typography.buttonLabel,
                    color = CadenceTheme.colors.accent,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun HomeJournalEditorialFeature(
    badge: String,
    title: String,
    creator: String,
    metadata: String,
    imageUrl: String?,
    sourceType: ContentSource,
    modifier: Modifier = Modifier,
    slug: String = "",
    channelAvatarUrl: String? = null,
    horizontalGutter: Dp = 16.dp,
    isPlaying: Boolean,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onMore: () -> Unit
) {
    val colors = CadenceTheme.colors
    val windowMetrics = com.oshostream.app.ui.design.rememberCadenceWindowMetrics()
    val hasRealVideoVisual = isLandscapeVideoMedia(sourceType, slug, imageUrl) &&
        !imageUrl.isNullOrBlank() &&
        sourceType != ContentSource.OSHO_WORLD
    val cleanTitle = DisplayMetaFormatter.sanitizeTitle(title)
    val metaLine = listOf(creator, metadata)
        .filter { it.isNotBlank() }
        .joinToString("  ·  ")

    if (hasRealVideoVisual && windowMetrics.isTablet) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalGutter)
                .clickable(onClick = onOpen),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CadenceMediaAspectFrame(
                    imageUrl = imageUrl,
                    sourceType = sourceType,
                    fallbackTitle = cleanTitle,
                    isContainerLandscape = true,
                    slug = slug,
                    cornerRadius = 6.dp,
                    isCurrent = isPlaying,
                    isPlaying = isPlaying,
                    modifier = Modifier
                        .width(340.dp)
                        .aspectRatio(16f / 9f)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = badge.uppercase(),
                        style = CadenceTheme.typography.microLabel,
                        color = colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = cleanTitle,
                        style = CadenceTheme.typography.heroTitle,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            style = CadenceTheme.typography.metadata,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HomeJournalEditorialActions(
                        isPlaying = isPlaying,
                        isSaved = isSaved,
                        itemTitle = cleanTitle,
                        onPlay = onPlay,
                        onSave = onSave,
                        onMore = onMore
                    )
                }
            }
        }
    } else if (hasRealVideoVisual) {
        // Full-bleed edge-to-edge unboxed video card (no card border, no side inset on 16:9 media)
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                CadenceMediaAspectFrame(
                    imageUrl = imageUrl,
                    sourceType = sourceType,
                    fallbackTitle = cleanTitle,
                    isContainerLandscape = true,
                    slug = slug,
                    cornerRadius = 0.dp,
                    isCurrent = isPlaying,
                    isPlaying = isPlaying,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.25f),
                                0.45f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.60f)
                            )
                        )
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = badge.uppercase(),
                        style = CadenceTheme.typography.microLabel,
                        color = colors.accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.52f))
                            .oshoPressClickable(pressedScale = 0.90f, onClick = onSave),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,
                            contentDescription = if (isSaved) "Saved" else "Save",
                            tint = if (isSaved) colors.accent else Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .oshoPressClickable(pressedScale = 0.90f, hapticOnTap = true, onClick = onPlay),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color(0xFF0B0B0D),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalGutter, vertical = 12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CadenceMediaAspectFrame(
                    imageUrl = channelAvatarUrl ?: imageUrl,
                    sourceType = sourceType,
                    fallbackTitle = creator.ifBlank { cleanTitle },
                    isContainerLandscape = false,
                    slug = slug,
                    cornerRadius = 6.dp,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(38.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = cleanTitle,
                        style = CadenceTheme.typography.mediaTitle,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            style = CadenceTheme.typography.metadata,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                CadenceOverflowButton(
                    itemTitle = cleanTitle,
                    onClick = onMore
                )
            }
        }
    } else {
        // Audio-only hero pick: crisp unboxed editorial layout (no fake video frame!)
        val isBookCover = slug.startsWith("yts:") || imageUrl.orEmpty().contains("openlibrary", ignoreCase = true) ||
            imageUrl.orEmpty().contains("archive.org", ignoreCase = true)
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalGutter, vertical = 4.dp)
                .clickable(onClick = onOpen),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CadenceMediaAspectFrame(
                    imageUrl = imageUrl,
                    sourceType = sourceType,
                    fallbackTitle = cleanTitle,
                    isContainerLandscape = false,
                    slug = slug,
                    cornerRadius = 6.dp,
                    isCurrent = isPlaying,
                    isPlaying = isPlaying,
                    modifier = if (isBookCover) Modifier.width(82.dp).height(120.dp) else Modifier.size(98.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = badge.uppercase(),
                        style = CadenceTheme.typography.microLabel,
                        color = colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = cleanTitle,
                        style = CadenceTheme.typography.heroTitle,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            style = CadenceTheme.typography.metadata,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            HomeJournalEditorialActions(
                isPlaying = isPlaying,
                isSaved = isSaved,
                itemTitle = cleanTitle,
                onPlay = onPlay,
                onSave = onSave,
                onMore = onMore
            )
        }
    }
}

/**
 * Full-bleed edge-to-edge unboxed Video episode card for the endless feed.
 * Only invoked when an episode actually has video artwork!
 */
@Composable
internal fun HomeEndlessVideoCard(
    title: String,
    creator: String,
    metadata: String,
    durationBadge: String,
    description: String,
    imageUrl: String?,
    avatarUrl: String?,
    sourceType: ContentSource,
    slug: String,
    horizontalGutter: Dp,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    val cleanTitle = DisplayMetaFormatter.sanitizeTitle(title)
    val cleanSnippet = cleanEpisodeNotes(description)
        .replace('\n', ' ')
        .trim()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            CadenceMediaAspectFrame(
                imageUrl = imageUrl,
                sourceType = sourceType,
                fallbackTitle = cleanTitle,
                isContainerLandscape = true,
                slug = slug,
                cornerRadius = 0.dp,
                isCurrent = isCurrent,
                isPlaying = isPlaying,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.22f),
                            0.45f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.65f)
                        )
                    )
            )
            if (durationBadge.isNotBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = durationBadge,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            if (cleanSnippet.isNotBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.62f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 12.dp, end = 64.dp)
                ) {
                    Text(
                        text = cleanSnippet,
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 11.5.sp,
                        lineHeight = 15.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .oshoPressClickable(pressedScale = 0.90f, onClick = onSave),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkAdd,
                        contentDescription = if (isSaved) "Saved" else "Save",
                        tint = if (isSaved) colors.accent else Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isCurrent) colors.accent else Color.White)
                        .oshoPressClickable(pressedScale = 0.90f, hapticOnTap = true, onClick = onPlay),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color(0xFF0B0B0D),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalGutter, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CadenceMediaAspectFrame(
                imageUrl = avatarUrl ?: imageUrl,
                sourceType = sourceType,
                fallbackTitle = creator.ifBlank { cleanTitle },
                isContainerLandscape = false,
                slug = slug,
                cornerRadius = 6.dp,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(36.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = cleanTitle,
                    style = CadenceTheme.typography.mediaTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isCurrent) colors.accent else colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metadata,
                    style = CadenceTheme.typography.metadata,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CadenceOverflowButton(
                itemTitle = cleanTitle,
                onClick = onMore
            )
        }
    }
}

/**
 * Unboxed audio episode/discourse row for endless Home discovery when an episode has no video.
 */
@Composable
internal fun HomeEndlessAudioRow(
    title: String,
    metadata: String,
    description: String,
    imageUrl: String?,
    sourceType: ContentSource,
    slug: String,
    horizontalGutter: Dp,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onQueue: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    val cleanTitle = DisplayMetaFormatter.sanitizeTitle(title)
    val cleanSummary = cleanEpisodeNotes(description)
        .replace('\n', ' ')
        .trim()
    val hasThumb = !imageUrl.isNullOrBlank()
    val isLandscapeThumb = hasThumb && isLandscapeVideoMedia(sourceType, slug, imageUrl)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = horizontalGutter, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (hasThumb) {
                CadenceMediaAspectFrame(
                    imageUrl = imageUrl,
                    sourceType = sourceType,
                    fallbackTitle = cleanTitle,
                    isContainerLandscape = isLandscapeThumb,
                    slug = slug,
                    cornerRadius = 5.dp,
                    isCurrent = isCurrent,
                    isPlaying = isPlaying,
                    modifier = if (isLandscapeThumb) Modifier.width(88.dp).height(50.dp) else Modifier.size(54.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = cleanTitle,
                    style = CadenceTheme.typography.mediaTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isCurrent) colors.accent else colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (metadata.isNotBlank()) {
                    Text(
                        text = metadata,
                        style = CadenceTheme.typography.metadata,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (cleanSummary.isNotBlank()) {
            Text(
                text = cleanSummary,
                style = CadenceTheme.typography.metadata,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onSave, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkAdd,
                        contentDescription = if (isSaved) "Remove from Listen Later" else "Save to Listen Later",
                        tint = if (isSaved) colors.accent else colors.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onQueue, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = "Add to queue",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onMore, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More options",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isCurrent) colors.accent else Color.White.copy(alpha = 0.09f))
                    .oshoPressClickable(pressedScale = 0.90f, hapticOnTap = true, onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = if (isCurrent) Color(0xFF0B0B0D) else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        HorizontalDivider(color = colors.divider.copy(alpha = 0.55f))
    }
}

@Composable
private fun HomeJournalEditorialActions(
    isPlaying: Boolean,
    isSaved: Boolean,
    itemTitle: String,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onMore: () -> Unit
) {
    val colors = CadenceTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OshoActionPill(
            label = if (isPlaying) "Pause" else "Play",
            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            onClick = onPlay
        )
        Spacer(modifier = Modifier.weight(1f))
        CadenceIconButton(
            icon = if (isSaved) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,
            contentDescription = if (isSaved) "Unfollow show" else "Follow show",
            tint = if (isSaved) colors.accent else colors.textSecondary,
            active = isSaved,
            onClick = onSave
        )
        CadenceOverflowButton(
            itemTitle = itemTitle,
            onClick = onMore
        )
    }
}

@Composable
internal fun HomeJournalPathCard(
    title: String,
    subtitle: String,
    badge: String,
    imageUrl: String?,
    sourceType: ContentSource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    Surface(
        color = colors.surface1,
        shape = CadenceTheme.shapes.card,
        border = BorderStroke(0.75.dp, colors.divider),
        modifier = modifier
            .width(272.dp)
            .clip(CadenceTheme.shapes.card)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = badge.uppercase(),
                    style = CadenceTheme.typography.microLabel,
                    color = colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = DisplayMetaFormatter.sanitizeTitle(title),
                    style = CadenceTheme.typography.mediaTitle,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = CadenceTheme.typography.metadata,
                    color = colors.textSecondary,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CadenceMediaAspectFrame(
                imageUrl = imageUrl,
                sourceType = sourceType,
                fallbackTitle = title,
                isContainerLandscape = false,
                cornerRadius = 8.dp,
                modifier = Modifier.size(72.dp)
            )
        }
    }
}

@Composable
internal fun HomeJournalVideoCard(
    title: String,
    subtitle: String,
    imageUrl: String?,
    sourceType: ContentSource,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    Column(
        modifier = modifier
            .width(248.dp)
            .clip(CadenceTheme.shapes.card)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CadenceMediaAspectFrame(
            imageUrl = imageUrl,
            sourceType = sourceType,
            fallbackTitle = title,
            isContainerLandscape = true,
            cornerRadius = CadenceTheme.shapes.artworkRadius,
            isCurrent = isPlaying,
            isPlaying = isPlaying,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        )
        Text(
            text = DisplayMetaFormatter.sanitizeTitle(title),
            style = CadenceTheme.typography.mediaTitle,
            color = if (isPlaying) colors.accent else colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = CadenceTheme.typography.metadata,
            color = colors.textSecondary,
            minLines = 1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun HomeJournalConceptBridgeCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        content = content
    )
}

@Composable
internal fun HomeJournalBridgeRow(
    title: String,
    badge: String,
    metadata: String,
    imageUrl: String?,
    sourceType: ContentSource,
    slug: String,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit
) {
    val colors = CadenceTheme.colors
    val fullMeta = listOf(badge, metadata).filter { it.isNotBlank() }.joinToString("  ·  ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CadenceMediaAspectFrame(
            imageUrl = imageUrl,
            sourceType = sourceType,
            fallbackTitle = title,
            isContainerLandscape = false,
            slug = slug,
            cornerRadius = 5.dp,
            isCurrent = isCurrent,
            isPlaying = isPlaying,
            modifier = Modifier.size(50.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = DisplayMetaFormatter.sanitizeTitle(title),
                style = CadenceTheme.typography.mediaTitle,
                color = if (isCurrent) colors.accent else colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = fullMeta,
                style = CadenceTheme.typography.metadata,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        CadenceIconButton(
            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlaying) "Pause $title" else "Play $title",
            onClick = onPlay
        )
    }
}
