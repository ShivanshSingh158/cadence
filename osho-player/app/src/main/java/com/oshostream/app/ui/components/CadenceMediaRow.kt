package com.oshostream.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.util.cleanEditorialTitle

/**
 * Canonical media row enforcing Part 1 layout, optical alignment, and accessibility contracts:
 * - 72 dp min height (84 dp preferred for 2-line titles)
 * - 56 x 56 dp audio or 64 x 40 dp 16:9 video artwork on shared left edge
 * - 12 dp artwork-to-text gap, 2-line title, 1-line metadata
 * - Optional 2 dp progress line aligned to the text block (never under artwork or action slot)
 * - 8 dp text-to-action gap + shared 48 dp trailing action slot
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CadenceMediaRow(
    title: String,
    metadata: String,
    imageUrl: String?,
    sourceType: ContentSource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isVideoAspect: Boolean = false,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    progressFraction: Float? = null,
    badgeLabel: String? = null,
    onMoreClick: (() -> Unit)? = null,
    moreExpanded: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onPressDown: (() -> Unit)? = null,
    trailingAction: (@Composable RowScope.() -> Unit)? = null
) {
    val currentOnPressDown by rememberUpdatedState(onPressDown)
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val active = isCurrent || isPlaying
    val cleanedTitle = cleanEditorialTitle(title)
    val artModifier = if (isVideoAspect) {
        Modifier.size(width = 64.dp, height = 40.dp)
    } else {
        Modifier.size(56.dp)
    }

    Surface(
        color = if (active) colors.surface2 else Color.Transparent,
        shape = CadenceTheme.shapes.control,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = spacing.rowMinHeight)
            .clip(CadenceTheme.shapes.control)
            .semantics {
                if (active) {
                    selected = true
                    stateDescription = if (isPlaying) "Playing" else "Paused"
                }
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .let { baseMod ->
                if (onPressDown == null) {
                    baseMod
                } else {
                    baseMod.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            currentOnPressDown?.invoke()
                        }
                    }
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space8, vertical = spacing.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CadenceArtwork(
                imageUrl = imageUrl,
                sourceType = sourceType,
                fallbackTitle = cleanedTitle,
                shape = CadenceTheme.shapes.artwork,
                cornerRadius = CadenceTheme.shapes.artworkRadius,
                isCurrent = active,
                isPlaying = isPlaying,
                modifier = artModifier
            )
            Spacer(modifier = Modifier.width(spacing.artworkToText))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.metadataToTitle)
            ) {
                Text(
                    text = cleanedTitle,
                    style = CadenceTheme.typography.mediaTitle,
                    color = if (active) colors.accent else colors.textPrimary,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!badgeLabel.isNullOrBlank()) {
                        Surface(
                            color = colors.surface2,
                            shape = CadenceTheme.shapes.control
                        ) {
                            Text(
                                text = badgeLabel,
                                style = CadenceTheme.typography.microLabel,
                                color = colors.accent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = metadata,
                        style = CadenceTheme.typography.metadata.merge(CadenceTheme.typography.numeric),
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (progressFraction != null && progressFraction > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                            .height(2.dp)
                            .clip(CadenceTheme.shapes.pill)
                            .background(colors.divider)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                                .height(2.dp)
                                .background(colors.accent)
                        )
                    }
                }
            }
            if (trailingAction != null || onMoreClick != null) {
                Spacer(modifier = Modifier.width(spacing.textToAction))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    if (trailingAction != null) {
                        trailingAction()
                    }
                    if (onMoreClick != null) {
                        CadenceOverflowButton(
                            itemTitle = cleanedTitle,
                            expanded = moreExpanded,
                            onClick = onMoreClick
                        )
                    }
                }
            }
        }
    }
}
