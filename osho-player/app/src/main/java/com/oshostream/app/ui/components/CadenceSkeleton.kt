package com.oshostream.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.oshostream.app.ui.design.CadenceTheme
import kotlinx.coroutines.delay

enum class SkeletonMediaVariant {
    TALK,
    VIDEO,
    SHOW,
    CHANNEL,
    QUEUE
}

enum class SkeletonHeroVariant {
    SERIES,
    PLAYLIST,
    MIX,
    CHANNEL
}

/**
 * Prevents skeleton flash on warm/fast loads under [delayMs] (180 ms default per Part 2).
 */
@Composable
fun rememberDelayedSkeletonVisible(
    pending: Boolean,
    delayMs: Long = 180L
): Boolean {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(pending, delayMs) {
        if (!pending) {
            visible = false
        } else {
            delay(delayMs)
            visible = true
        }
    }
    return pending && visible
}

private val LocalSkeletonPulseAlpha = compositionLocalOf { 0.78f }

@Composable
fun ProvideSkeletonShimmerClock(content: @Composable () -> Unit) {
    val reducedMotion = com.oshostream.app.ui.design.LocalReducedMotion.current
    val pulseAlpha = if (reducedMotion) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "cadence_skeleton_shared_pulse")
        transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cadence_skeleton_shared_alpha"
        ).value
    }
    CompositionLocalProvider(LocalSkeletonPulseAlpha provides pulseAlpha, content = content)
}

@Composable
fun CadenceSkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = CadenceTheme.shapes.artwork,
    tone: Color = CadenceTheme.colors.skeletonSurface
) {
    val pulseAlpha = LocalSkeletonPulseAlpha.current
    Box(
        modifier = modifier
            .clearAndSetSemantics {}
            .clip(shape)
            .background(tone.copy(alpha = tone.alpha * pulseAlpha))
    )
}

@Composable
fun CadenceSkeletonText(
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    widthFraction: Float = 0.7f,
    tone: Color = CadenceTheme.colors.skeletonTextPrimary
) {
    Box(
        modifier = modifier
            .clearAndSetSemantics {}
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(tone)
    )
}

@Composable
fun CadenceSkeletonArtwork(
    modifier: Modifier = Modifier,
    shape: Shape = CadenceTheme.shapes.artwork
) {
    CadenceSkeletonBox(
        modifier = modifier,
        shape = shape,
        tone = CadenceTheme.colors.skeletonSurface
    )
}

@Composable
fun CadenceSkeletonMediaRow(
    modifier: Modifier = Modifier,
    variant: SkeletonMediaVariant = SkeletonMediaVariant.TALK,
    lineIndex: Int = 0,
    showActionSlot: Boolean = true,
    showProgress: Boolean = false,
    showDivider: Boolean = true
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val artModifier = when (variant) {
        SkeletonMediaVariant.TALK -> Modifier.size(48.dp)
        SkeletonMediaVariant.QUEUE -> Modifier.size(48.dp)
        SkeletonMediaVariant.VIDEO -> Modifier.size(width = 112.dp, height = 63.dp)
        SkeletonMediaVariant.SHOW -> Modifier.size(width = 108.dp, height = 61.dp)
        SkeletonMediaVariant.CHANNEL -> Modifier.size(52.dp)
    }
    val dividerStartPad = when (variant) {
        SkeletonMediaVariant.VIDEO -> 124.dp
        SkeletonMediaVariant.SHOW -> 120.dp
        else -> 64.dp
    }
    val artShape = when (variant) {
        SkeletonMediaVariant.CHANNEL -> CircleShape
        SkeletonMediaVariant.VIDEO, SkeletonMediaVariant.SHOW -> RoundedCornerShape(6.dp)
        else -> RoundedCornerShape(6.dp)
    }
    val primaryFrac = if (lineIndex % 2 == 0) 0.82f else 0.68f
    val secondaryTitleFrac = if (lineIndex % 2 == 0) 0.48f else 0.36f
    val metaFrac = if (lineIndex % 2 == 0) 0.50f else 0.56f

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {}
                .padding(horizontal = spacing.space16, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CadenceSkeletonArtwork(
                modifier = artModifier,
                shape = artShape
            )
            Spacer(modifier = Modifier.width(spacing.space12))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                CadenceSkeletonText(
                    height = 14.5.dp,
                    widthFraction = primaryFrac,
                    tone = colors.skeletonTextPrimary
                )
                if (variant != SkeletonMediaVariant.CHANNEL) {
                    CadenceSkeletonText(
                        height = 13.dp,
                        widthFraction = secondaryTitleFrac,
                        tone = colors.skeletonTextPrimary.copy(alpha = 0.72f)
                    )
                }
                CadenceSkeletonText(
                    height = 11.dp,
                    widthFraction = metaFrac,
                    tone = colors.skeletonTextSecondary
                )
                if (showProgress) {
                    CadenceSkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                            .height(2.5.dp),
                        shape = CircleShape,
                        tone = colors.divider
                    )
                }
            }
            if (showActionSlot) {
                Spacer(modifier = Modifier.width(spacing.space8))
                if (variant == SkeletonMediaVariant.CHANNEL) {
                    CadenceSkeletonBox(
                        modifier = Modifier.size(width = 74.dp, height = 30.dp),
                        shape = CircleShape,
                        tone = colors.skeletonSurface
                    )
                } else {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CadenceSkeletonBox(
                            modifier = Modifier.size(16.dp),
                            shape = CircleShape,
                            tone = colors.skeletonTextSecondary.copy(alpha = 0.45f)
                        )
                    }
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = dividerStartPad, end = spacing.space16),
                color = colors.divider.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
fun CadenceSkeletonMediaList(
    count: Int = 6,
    modifier: Modifier = Modifier,
    variant: SkeletonMediaVariant = SkeletonMediaVariant.TALK,
    showActionSlot: Boolean = true,
    showProgress: Boolean = false,
    showDividers: Boolean = true
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading"
            }
    ) {
        repeat(count) { idx ->
            CadenceSkeletonMediaRow(
                variant = variant,
                lineIndex = idx,
                showActionSlot = showActionSlot,
                showProgress = showProgress,
                showDivider = showDividers
            )
        }
    }
}

@Composable
fun CadenceSkeletonShelf(
    modifier: Modifier = Modifier,
    cardCount: Int = 3,
    cardWidth: Dp = 152.dp,
    aspectRatio: Float = 1f,
    isChannel: Boolean = false,
    showActionLabel: Boolean = true
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val artShape = if (isChannel) CircleShape else RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading shelf"
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space16, vertical = spacing.space8),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CadenceSkeletonText(
                height = 17.dp,
                widthFraction = 0.42f,
                tone = colors.skeletonTextPrimary
            )
            if (showActionLabel) {
                CadenceSkeletonBox(
                    modifier = Modifier.size(width = 42.dp, height = 12.dp),
                    shape = RoundedCornerShape(4.dp),
                    tone = colors.skeletonTextSecondary.copy(alpha = 0.65f)
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.space16),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = false
        ) {
            items(cardCount) { idx ->
                if (isChannel) {
                    Column(
                        modifier = Modifier
                            .width(136.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface1)
                            .border(BorderStroke(0.75.dp, colors.divider), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .clearAndSetSemantics {},
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        CadenceSkeletonArtwork(
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape
                        )
                        CadenceSkeletonText(height = 13.dp, widthFraction = 0.8f, tone = colors.skeletonTextPrimary)
                        CadenceSkeletonText(height = 11.dp, widthFraction = 0.56f, tone = colors.skeletonTextSecondary)
                        CadenceSkeletonBox(
                            modifier = Modifier.size(width = 76.dp, height = 28.dp),
                            shape = CircleShape,
                            tone = colors.skeletonSurface
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .width(cardWidth)
                            .clearAndSetSemantics {}
                    ) {
                        CadenceSkeletonArtwork(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(aspectRatio),
                            shape = artShape
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        CadenceSkeletonText(
                            height = 13.5.dp,
                            widthFraction = if (idx % 2 == 0) 0.90f else 0.78f,
                            tone = colors.skeletonTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        CadenceSkeletonText(
                            height = 12.5.dp,
                            widthFraction = 0.54f,
                            tone = colors.skeletonTextPrimary.copy(alpha = 0.72f)
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        CadenceSkeletonText(
                            height = 11.dp,
                            widthFraction = 0.64f,
                            tone = colors.skeletonTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CadenceSkeletonChannelEpisodeCard(
    modifier: Modifier = Modifier,
    lineIndex: Int = 0
) {
    val colors = CadenceTheme.colors
    val titleFrac = if (lineIndex % 2 == 0) 0.92f else 0.78f
    val secondFrac = if (lineIndex % 2 == 0) 0.66f else 0.54f
    val metaWidth = if (lineIndex % 2 == 0) 138.dp else 112.dp
    val cardShape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {}
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(cardShape)
            .background(colors.surface1)
            .padding(start = 12.dp, end = 10.dp, top = 12.dp, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CadenceSkeletonArtwork(
                modifier = Modifier.size(width = 108.dp, height = 68.dp),
                shape = RoundedCornerShape(10.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                CadenceSkeletonText(
                    height = 14.dp,
                    widthFraction = titleFrac,
                    tone = colors.skeletonTextPrimary
                )
                CadenceSkeletonText(
                    height = 14.dp,
                    widthFraction = secondFrac,
                    tone = colors.skeletonTextPrimary.copy(alpha = 0.78f)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        CadenceSkeletonBox(
            modifier = Modifier
                .width(metaWidth)
                .height(11.dp),
            shape = RoundedCornerShape(4.dp),
            tone = colors.skeletonTextSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                repeat(4) {
                    CadenceSkeletonBox(
                        modifier = Modifier.size(20.dp),
                        shape = RoundedCornerShape(6.dp),
                        tone = colors.skeletonTextSecondary.copy(alpha = 0.65f)
                    )
                }
            }
            CadenceSkeletonBox(
                modifier = Modifier.size(34.dp),
                shape = CircleShape,
                tone = colors.skeletonSurface
            )
        }
    }
}

@Composable
fun CadenceSkeletonEditorialControlsAndList(
    isChannel: Boolean,
    modifier: Modifier = Modifier,
    includeCtaRow: Boolean = true,
    rowCount: Int = 5
) {
    val colors = CadenceTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {}
    ) {
        if (includeCtaRow) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CadenceSkeletonBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    shape = CircleShape,
                    tone = colors.skeletonTextPrimary.copy(alpha = 0.85f)
                )
                CadenceSkeletonBox(
                    modifier = Modifier.size(46.dp),
                    shape = CircleShape,
                    tone = colors.skeletonSurface
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
        // 4-tab strip (Episodes | Shows | About | Similar) matching SeriesDetailScreen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CadenceSkeletonBox(
                    modifier = Modifier.size(width = 62.dp, height = 14.dp),
                    shape = RoundedCornerShape(4.dp),
                    tone = colors.skeletonTextPrimary
                )
                CadenceSkeletonBox(
                    modifier = Modifier.size(width = 62.dp, height = 2.dp),
                    shape = CircleShape,
                    tone = colors.accent.copy(alpha = 0.65f)
                )
            }
            listOf(44.dp, 40.dp, 46.dp).forEach { w ->
                CadenceSkeletonBox(
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .size(width = w, height = 14.dp),
                    shape = RoundedCornerShape(4.dp),
                    tone = colors.skeletonTextSecondary
                )
            }
        }
        HorizontalDivider(color = colors.divider.copy(alpha = 0.55f))
        // Filter & sort bar (All | Unplayed ... Jump | Newest)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CadenceSkeletonBox(
                    modifier = Modifier.size(width = 44.dp, height = 28.dp),
                    shape = CircleShape,
                    tone = colors.skeletonSurface
                )
                CadenceSkeletonBox(
                    modifier = Modifier.size(width = 62.dp, height = 13.dp),
                    shape = RoundedCornerShape(4.dp),
                    tone = colors.skeletonTextSecondary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CadenceSkeletonBox(
                    modifier = Modifier.size(width = 44.dp, height = 13.dp),
                    shape = RoundedCornerShape(4.dp),
                    tone = colors.skeletonTextSecondary
                )
                CadenceSkeletonBox(
                    modifier = Modifier.size(width = 56.dp, height = 13.dp),
                    shape = RoundedCornerShape(4.dp),
                    tone = colors.skeletonTextSecondary
                )
            }
        }
        if (isChannel) {
            repeat(rowCount.coerceAtLeast(1)) { idx ->
                CadenceSkeletonChannelEpisodeCard(lineIndex = idx)
            }
        } else {
            CadenceSkeletonMediaList(
                count = rowCount,
                variant = SkeletonMediaVariant.TALK
            )
        }
    }
}

@Composable
fun CadenceSkeletonHero(
    variant: SkeletonHeroVariant,
    modifier: Modifier = Modifier,
    includeRows: Boolean = true,
    rowCount: Int = 5
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing

    if (variant == SkeletonHeroVariant.CHANNEL || variant == SkeletonHeroVariant.SERIES) {
        val isChannel = variant == SkeletonHeroVariant.CHANNEL
        val artSize = if (isChannel) 76.dp else 84.dp
        val artShape = if (isChannel) CircleShape else RoundedCornerShape(14.dp)
        Column(
            modifier = modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = false) {
                    contentDescription = "Loading details"
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CadenceSkeletonArtwork(
                    modifier = Modifier.size(artSize),
                    shape = artShape
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    CadenceSkeletonText(
                        height = 20.dp,
                        widthFraction = 0.78f,
                        tone = colors.skeletonTextPrimary
                    )
                    CadenceSkeletonText(
                        height = 13.dp,
                        widthFraction = 0.60f,
                        tone = colors.skeletonTextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                CadenceSkeletonBox(
                    modifier = Modifier.size(width = 76.dp, height = 34.dp),
                    shape = CircleShape,
                    tone = colors.skeletonSurface
                )
            }
            if (includeRows) {
                CadenceSkeletonEditorialControlsAndList(
                    isChannel = isChannel,
                    includeCtaRow = true,
                    rowCount = rowCount
                )
            }
        }
        return
    }

    val artSize = when (variant) {
        SkeletonHeroVariant.PLAYLIST -> 154.dp
        SkeletonHeroVariant.MIX -> 168.dp
        else -> 154.dp
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading details"
            }
            .padding(top = spacing.space20),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CadenceSkeletonArtwork(
            modifier = Modifier.size(artSize),
            shape = CadenceTheme.shapes.collection
        )
        Spacer(modifier = Modifier.height(spacing.space16))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space24),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CadenceSkeletonText(
                height = 20.dp,
                widthFraction = 0.62f,
                tone = colors.skeletonTextPrimary
            )
            CadenceSkeletonText(
                height = 13.dp,
                widthFraction = 0.44f,
                tone = colors.skeletonTextSecondary
            )
        }
        Spacer(modifier = Modifier.height(spacing.space16))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space24),
            horizontalArrangement = Arrangement.spacedBy(spacing.space12)
        ) {
            CadenceSkeletonBox(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                shape = CircleShape,
                tone = colors.skeletonSurface
            )
            CadenceSkeletonBox(
                modifier = Modifier.size(46.dp),
                shape = CircleShape,
                tone = colors.skeletonSurface.copy(alpha = 0.85f)
            )
        }
        if (includeRows) {
            Spacer(modifier = Modifier.height(spacing.space20))
            CadenceSkeletonMediaList(
                count = rowCount,
                variant = SkeletonMediaVariant.TALK
            )
        }
    }
}

@Composable
fun CadenceSkeletonHome(modifier: Modifier = Modifier) {
    ProvideSkeletonShimmerClock {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading Home feed"
            }
            .padding(vertical = spacing.space8),
        verticalArrangement = Arrangement.spacedBy(spacing.space20)
    ) {
        // Quick jump 2x2 grid at final 58 dp tile geometry
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space16),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(2) {
                        CadenceSkeletonBox(
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp),
                            shape = CadenceTheme.shapes.control,
                            tone = colors.skeletonSurface
                        )
                    }
                }
            }
        }
        // Lead release spotlight card matching final spotlight geometry
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space16),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CadenceSkeletonArtwork(
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CadenceSkeletonText(height = 11.dp, widthFraction = 0.34f, tone = colors.skeletonTextSecondary)
                    CadenceSkeletonText(height = 15.dp, widthFraction = 0.56f, tone = colors.skeletonTextPrimary)
                }
            }
            CadenceSkeletonBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(122.dp),
                shape = CadenceTheme.shapes.card,
                tone = colors.skeletonSurface
            )
        }
        // Horizontal shelf
        CadenceSkeletonShelf(cardCount = 3, cardWidth = 148.dp, aspectRatio = 1f)
        // Continuation media rows
        CadenceSkeletonMediaList(count = 2, variant = SkeletonMediaVariant.TALK, showProgress = true)
    }
    }
}

/**
 * Home skeleton matching the edge-to-edge editorial Listening Journal layout:
 * full-bleed 16:9 stage + creator attribution row, 16:9 Watch & Listen rail,
 * 2:3 Bookshelf covers, 16:9 Curated Shows, Thinkers & Channels, and unboxed endless rows.
 */
@Composable
fun CadenceSkeletonListeningJournal(modifier: Modifier = Modifier) {
    ProvideSkeletonShimmerClock {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading Home feed"
            },
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Edge-to-edge full-bleed Featured stage + creator footer row
        Column(modifier = Modifier.fillMaxWidth()) {
            CadenceSkeletonArtwork(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
                shape = RoundedCornerShape(0.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.space16, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CadenceSkeletonArtwork(
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(6.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CadenceSkeletonText(height = 16.dp, widthFraction = 0.84f, tone = colors.skeletonTextPrimary)
                    CadenceSkeletonText(height = 12.dp, widthFraction = 0.46f, tone = colors.skeletonTextSecondary)
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = spacing.space16),
                color = colors.divider.copy(alpha = 0.45f)
            )
        }

        // Watch & listen (16:9 cards)
        CadenceSkeletonShelf(
            cardCount = 3,
            cardWidth = 210.dp,
            aspectRatio = 16f / 9f
        )

        // Bookshelf (2:3 vertical portrait books)
        CadenceSkeletonShelf(
            cardCount = 3,
            cardWidth = 112.dp,
            aspectRatio = 2f / 3f
        )

        // Series & curated shows (16:9 cards)
        CadenceSkeletonShelf(
            cardCount = 3,
            cardWidth = 216.dp,
            aspectRatio = 16f / 9f
        )

        // Thinkers and channels
        CadenceSkeletonShelf(
            cardCount = 3,
            cardWidth = 136.dp,
            aspectRatio = 1f,
            isChannel = true
        )

        // Keep exploring unboxed endless rows
        Column(modifier = Modifier.fillMaxWidth()) {
            CadenceSkeletonText(
                height = 17.dp,
                widthFraction = 0.36f,
                tone = colors.skeletonTextPrimary,
                modifier = Modifier.padding(horizontal = spacing.space16, vertical = spacing.space8)
            )
            CadenceSkeletonMediaList(
                count = 3,
                variant = SkeletonMediaVariant.VIDEO,
                showDividers = true
            )
        }
    }
    }
}

@Composable
fun CadenceSkeletonTranscriptLines(
    count: Int = 6,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading transcript"
            }
            .padding(horizontal = spacing.space16, vertical = spacing.space12),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        repeat(count) { idx ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {},
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                CadenceSkeletonBox(
                    modifier = Modifier.size(width = 42.dp, height = 14.dp),
                    shape = RoundedCornerShape(4.dp),
                    tone = colors.skeletonTextSecondary
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CadenceSkeletonText(
                        height = 15.dp,
                        widthFraction = if (idx % 2 == 0) 0.94f else 0.86f,
                        tone = colors.skeletonTextPrimary
                    )
                    CadenceSkeletonText(
                        height = 15.dp,
                        widthFraction = if (idx % 3 == 0) 0.72f else 0.82f,
                        tone = colors.skeletonTextPrimary.copy(alpha = 0.75f)
                    )
                    if (idx % 2 == 0) {
                        CadenceSkeletonText(
                            height = 15.dp,
                            widthFraction = 0.48f,
                            tone = colors.skeletonTextSecondary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Unboxed 16:9 list skeleton matching redesigned "Series & Curated Shows" and "Watch & Listen" views.
 */
@Composable
fun CadenceShowGridSkeleton(
    rows: Int = 5,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading curated shows"
            }
    ) {
        repeat(rows) { idx ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {}
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CadenceSkeletonArtwork(
                    modifier = Modifier.size(width = 108.dp, height = 61.dp),
                    shape = RoundedCornerShape(6.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CadenceSkeletonText(
                        height = 14.dp,
                        widthFraction = if (idx % 2 == 0) 0.88f else 0.72f,
                        tone = colors.skeletonTextPrimary
                    )
                    CadenceSkeletonText(
                        height = 12.dp,
                        widthFraction = 0.54f,
                        tone = colors.skeletonTextSecondary
                    )
                }
                CadenceSkeletonBox(
                    modifier = Modifier.size(18.dp),
                    shape = CircleShape,
                    tone = colors.skeletonTextSecondary.copy(alpha = 0.45f)
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 120.dp),
                color = colors.divider.copy(alpha = 0.45f)
            )
        }
    }
}

/**
 * Aligned 3-column unboxed book grid skeleton matching Bookshelf "See all".
 */
@Composable
fun CadenceBookGridSkeleton(
    rows: Int = 2,
    cols: Int = 3,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading books"
            },
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {},
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(cols) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CadenceSkeletonArtwork(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f),
                            shape = RoundedCornerShape(6.dp)
                        )
                        CadenceSkeletonText(height = 12.dp, widthFraction = 0.90f, tone = colors.skeletonTextPrimary)
                        CadenceSkeletonText(height = 11.dp, widthFraction = 0.62f, tone = colors.skeletonTextSecondary)
                    }
                }
            }
        }
    }
}

/**
 * Search results skeleton matching the redesigned Top Result card, unboxed channel row, and unboxed talk rows.
 */
@Composable
fun CadenceSkeletonSearchResults(modifier: Modifier = Modifier) {
    ProvideSkeletonShimmerClock {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Searching spoken catalog"
            },
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space16),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CadenceSkeletonText(height = 15.dp, widthFraction = 0.28f, tone = colors.skeletonTextPrimary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CadenceTheme.shapes.card)
                    .background(colors.surface1)
                    .border(BorderStroke(0.65.dp, colors.divider), CadenceTheme.shapes.card)
                    .padding(14.dp)
                    .clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CadenceSkeletonArtwork(
                    modifier = Modifier.size(64.dp),
                    shape = RoundedCornerShape(10.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CadenceSkeletonText(height = 10.dp, widthFraction = 0.34f, tone = colors.skeletonTextSecondary)
                    CadenceSkeletonText(height = 16.dp, widthFraction = 0.82f, tone = colors.skeletonTextPrimary)
                    CadenceSkeletonText(height = 12.dp, widthFraction = 0.52f, tone = colors.skeletonTextSecondary)
                }
                CadenceSkeletonBox(
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                    tone = colors.skeletonSurface
                )
            }
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            CadenceSkeletonText(
                height = 15.dp,
                widthFraction = 0.42f,
                tone = colors.skeletonTextPrimary,
                modifier = Modifier.padding(horizontal = spacing.space16, vertical = 4.dp)
            )
            CadenceSkeletonMediaRow(
                variant = SkeletonMediaVariant.CHANNEL,
                lineIndex = 0,
                showDivider = true
            )
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            CadenceSkeletonText(
                height = 15.dp,
                widthFraction = 0.48f,
                tone = colors.skeletonTextPrimary,
                modifier = Modifier.padding(horizontal = spacing.space16, vertical = 4.dp)
            )
            CadenceSkeletonMediaList(
                count = 5,
                variant = SkeletonMediaVariant.TALK,
                showDividers = true
            )
        }
    }
    }
}
