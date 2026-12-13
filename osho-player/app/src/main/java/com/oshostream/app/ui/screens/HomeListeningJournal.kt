package com.oshostream.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.CadenceMediaAspectFrame
import com.oshostream.app.ui.components.CadenceOverflowButton
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.util.cleanEditorialTitle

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
                    .clip(CadenceTheme.shapes.control)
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
    isPlaying: Boolean,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onMore: () -> Unit
) {
    val colors = CadenceTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CadenceTheme.shapes.card)
            .clickable(onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CadenceMediaAspectFrame(
            imageUrl = imageUrl,
            sourceType = sourceType,
            fallbackTitle = title,
            isContainerLandscape = true,
            slug = slug,
            cornerRadius = CadenceTheme.shapes.artworkRadius,
            isCurrent = isPlaying,
            isPlaying = isPlaying,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        )
        Text(
            text = badge.uppercase(),
            style = CadenceTheme.typography.microLabel,
            color = colors.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = cleanEditorialTitle(title),
            style = CadenceTheme.typography.pageTitle.copy(fontSize = 18.sp, lineHeight = 22.sp),
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = listOf(creator, metadata)
                .filter { it.isNotBlank() }
                .joinToString("  ·  "),
            style = CadenceTheme.typography.metadata,
            color = colors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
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
                contentDescription = if (isSaved) "Remove from saved" else "Save for later",
                tint = if (isSaved) colors.accent else colors.textSecondary,
                active = isSaved,
                onClick = onSave
            )
            CadenceOverflowButton(
                itemTitle = cleanEditorialTitle(title),
                onClick = onMore
            )
        }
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
                    text = cleanEditorialTitle(title),
                    style = CadenceTheme.typography.mediaTitle,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = CadenceTheme.typography.metadata,
                    color = colors.textSecondary,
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
            text = cleanEditorialTitle(title),
            style = CadenceTheme.typography.mediaTitle,
            color = if (isPlaying) colors.accent else colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = CadenceTheme.typography.metadata,
            color = colors.textSecondary,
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
    val colors = CadenceTheme.colors
    Surface(
        color = colors.surface1,
        shape = CadenceTheme.shapes.card,
        border = BorderStroke(0.75.dp, colors.divider),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 76.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CadenceMediaAspectFrame(
            imageUrl = imageUrl,
            sourceType = sourceType,
            fallbackTitle = title,
            isContainerLandscape = false,
            slug = slug,
            cornerRadius = 8.dp,
            isCurrent = isCurrent,
            isPlaying = isPlaying,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = cleanEditorialTitle(title),
                style = CadenceTheme.typography.mediaTitle,
                color = if (isCurrent) colors.accent else colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = colors.surface2,
                    shape = CadenceTheme.shapes.control
                ) {
                    Text(
                        text = badge.uppercase(),
                        style = CadenceTheme.typography.microLabel,
                        color = colors.accent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = metadata,
                    style = CadenceTheme.typography.metadata,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        CadenceIconButton(
            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlaying) "Pause $title" else "Play $title",
            onClick = onPlay
        )
    }
}
