package com.oshostream.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.util.DisplayMetaFormatter

/**
 * Canonical discovery shelf card (artwork + text on canvas, 12 dp art-to-title gap,
 * 2-line title, 1-line metadata, optional single 48 dp More slot when actionable).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CadenceShelfCard(
    title: String,
    metadata: String,
    imageUrl: String?,
    sourceType: ContentSource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 156.dp,
    aspectRatio: Float = 1f,
    isChannel: Boolean = sourceType == ContentSource.YOUTUBE_CHANNEL,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    preserveArtworkAspect: Boolean = false,
    containArtwork: Boolean = false,
    artworkSlug: String = "",
    onMoreClick: (() -> Unit)? = null,
    moreExpanded: Boolean = false
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val cleanedTitle = DisplayMetaFormatter.sanitizeTitle(title)
    val artShape = if (isChannel) CadenceTheme.shapes.person else CadenceTheme.shapes.artwork
    val corner = if (isChannel) 999.dp else CadenceTheme.shapes.artworkRadius

    Column(
        modifier = modifier
            .width(width)
            .clip(CadenceTheme.shapes.card)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onMoreClick
            )
    ) {
        if (preserveArtworkAspect) {
            CadenceMediaAspectFrame(
                imageUrl = imageUrl,
                sourceType = sourceType,
                fallbackTitle = cleanedTitle,
                isContainerLandscape = aspectRatio > 1.15f,
                slug = artworkSlug,
                fitContent = containArtwork,
                cornerRadius = corner,
                isCurrent = isCurrent,
                isPlaying = isPlaying,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio)
            )
        } else {
            CadenceArtwork(
                imageUrl = imageUrl,
                sourceType = sourceType,
                fallbackTitle = cleanedTitle,
                shape = artShape,
                cornerRadius = corner,
                isCurrent = isCurrent,
                isPlaying = isPlaying,
                targetSizePx = if (aspectRatio > 1.2f) 420 else 320,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio)
            )
        }
        Spacer(modifier = Modifier.height(spacing.cardPadding))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.metadataToTitle)
            ) {
                Text(
                    text = cleanedTitle,
                    style = CadenceTheme.typography.mediaTitle,
                    color = if (isCurrent) colors.accent else colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metadata,
                    style = CadenceTheme.typography.metadata.merge(CadenceTheme.typography.numeric),
                    color = colors.textSecondary,
                    minLines = 1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onMoreClick != null) {
                CadenceOverflowButton(
                    itemTitle = cleanedTitle,
                    expanded = moreExpanded,
                    onClick = onMoreClick,
                    flushEnd = true
                )
            }
        }
    }
}

/**
 * Canonical Channel discovery card / row with circular avatar, 2-line name, 1-line provider/handle,
 * and single Follow toggle (no More or Play on discovery cards).
 */
@Composable
fun CadenceChannelCard(
    name: String,
    metadata: String,
    avatarUrl: String?,
    isFollowed: Boolean,
    onOpen: () -> Unit,
    onToggleFollow: () -> Unit,
    modifier: Modifier = Modifier,
    verticalLayout: Boolean = true,
    isFollowLoading: Boolean = false
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val cleanedName = DisplayMetaFormatter.sanitizeTitle(name)

    if (verticalLayout) {
        Surface(
            color = colors.surface1,
            shape = CadenceTheme.shapes.card,
            border = BorderStroke(0.75.dp, colors.divider),
            modifier = modifier
                .clip(CadenceTheme.shapes.card)
                .clickable(onClick = onOpen)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CadencePersonAvatar(
                    imageUrl = avatarUrl,
                    name = cleanedName,
                    modifier = Modifier.size(72.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = cleanedName,
                    style = CadenceTheme.typography.mediaTitle,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = metadata.ifBlank { "Channel" },
                    style = CadenceTheme.typography.metadata,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                CadenceFollowButton(
                    channelName = cleanedName,
                    isFollowed = isFollowed,
                    isLoading = isFollowLoading,
                    onClick = onToggleFollow
                )
            }
        }
    } else {
        Box(
            modifier = modifier
                .clip(CadenceTheme.shapes.card)
                .clickable(onClick = onOpen)
                .padding(vertical = spacing.space12)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CadencePersonAvatar(
                    imageUrl = avatarUrl,
                    name = cleanedName,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.width(spacing.artworkToText))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.metadataToTitle)
                ) {
                    Text(
                        text = cleanedName,
                        style = CadenceTheme.typography.mediaTitle,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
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
                Spacer(modifier = Modifier.width(spacing.textToAction))
                CadenceFollowButton(
                    channelName = cleanedName,
                    isFollowed = isFollowed,
                    isLoading = isFollowLoading,
                    onClick = onToggleFollow
                )
            }
        }
    }
}
