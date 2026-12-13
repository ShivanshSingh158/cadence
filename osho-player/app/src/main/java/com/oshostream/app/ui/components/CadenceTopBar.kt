package com.oshostream.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oshostream.app.ui.design.CadenceIcons
import com.oshostream.app.ui.design.CadenceMotion
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.rememberCadenceScreenGutter

/**
 * Root tab top header (56-64 dp content height, shared gutter, consistent title baseline).
 */
@Composable
fun CadenceTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingAvatarUrl: String? = null,
    trailingActions: @Composable RowScope.() -> Unit = {}
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val gutter = rememberCadenceScreenGutter()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = gutter, vertical = spacing.space8),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (!leadingAvatarUrl.isNullOrBlank()) {
                CadencePersonAvatar(
                    imageUrl = leadingAvatarUrl,
                    name = title.ifBlank { "Cadence" },
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.width(spacing.space12))
            }
            Column {
                Text(
                    text = title,
                    style = CadenceTheme.typography.pageTitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = CadenceTheme.typography.metadata,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.space4),
            verticalAlignment = Alignment.CenterVertically,
            content = trailingActions
        )
    }
}

/** Compact detail top bar with back, collapsed title, optional search, and overflow. */
@Composable
fun CadenceDetailTopBar(
    title: String,
    showCollapsedTitle: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSearchClick: (() -> Unit)? = null,
    searchExpanded: Boolean = false,
    onMoreClick: (() -> Unit)? = null,
    moreExpanded: Boolean = false
) {
    val colors = CadenceTheme.colors
    val motion = CadenceTheme.motion
    val gutter = rememberCadenceScreenGutter()
    val titleAlpha by animateFloatAsState(
        targetValue = if (showCollapsedTitle) 1f else 0f,
        animationSpec = tween(durationMillis = motion.stateMs, easing = CadenceMotion.CrispEase),
        label = "detail_topbar_title_alpha"
    )
    val bgAlpha by animateFloatAsState(
        targetValue = if (showCollapsedTitle) 1f else 0f,
        animationSpec = tween(durationMillis = motion.stateMs, easing = CadenceMotion.CrispEase),
        label = "detail_topbar_bg_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.canvas.copy(alpha = bgAlpha))
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = (gutter - 8.dp).coerceAtLeast(8.dp), vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CadenceIconButton(
                icon = CadenceIcons.Back,
                contentDescription = "Navigate back",
                onClick = onBack
            )
            Text(
                text = title,
                style = CadenceTheme.typography.sectionTitle,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .alpha(titleAlpha)
            )
            if (onSearchClick != null) {
                CadenceIconButton(
                    icon = if (searchExpanded) CadenceIcons.Close else Icons.Default.Search,
                    contentDescription = if (searchExpanded) "Close search" else "Search this collection",
                    active = searchExpanded,
                    onClick = onSearchClick
                )
            }
            if (onMoreClick != null) {
                CadenceOverflowButton(
                    itemTitle = title,
                    expanded = moreExpanded,
                    onClick = onMoreClick
                )
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }
        }
        if (showCollapsedTitle) {
            HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
        }
    }
}
