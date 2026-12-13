package com.oshostream.app.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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

@Composable
fun CadenceSkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = CadenceTheme.shapes.artwork,
    tone: Color = CadenceTheme.colors.skeletonSurface
) {
    Box(
        modifier = modifier
            .clearAndSetSemantics {}
            .clip(shape)
            .background(tone)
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
    showProgress: Boolean = false
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val artModifier = when (variant) {
        SkeletonMediaVariant.TALK -> Modifier.size(56.dp)
        SkeletonMediaVariant.QUEUE -> Modifier.size(52.dp)
        SkeletonMediaVariant.VIDEO -> Modifier.size(width = 64.dp, height = 40.dp)
        SkeletonMediaVariant.CHANNEL -> Modifier.size(54.dp)
    }
    val artShape = if (variant == SkeletonMediaVariant.CHANNEL) CircleShape else CadenceTheme.shapes.artwork
    val primaryFrac = if (lineIndex % 2 == 0) 0.78f else 0.64f
    val secondaryTitleFrac = if (lineIndex % 2 == 0) 0.46f else 0.36f
    val metaFrac = if (lineIndex % 2 == 0) 0.48f else 0.54f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {}
            .padding(horizontal = spacing.space16, vertical = spacing.space8),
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
                height = 15.dp,
                widthFraction = primaryFrac,
                tone = colors.skeletonTextPrimary
            )
            CadenceSkeletonText(
                height = 14.dp,
                widthFraction = secondaryTitleFrac,
                tone = colors.skeletonTextPrimary.copy(alpha = 0.72f)
            )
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
                        .height(3.dp),
                    shape = CircleShape,
                    tone = colors.divider
                )
            }
        }
        if (showActionSlot) {
            Spacer(modifier = Modifier.width(spacing.space8))
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                CadenceSkeletonBox(
                    modifier = Modifier.size(20.dp),
                    shape = CircleShape,
                    tone = colors.skeletonTextSecondary.copy(alpha = 0.55f)
                )
            }
        }
    }
}

@Composable
fun CadenceSkeletonMediaList(
    count: Int = 6,
    modifier: Modifier = Modifier,
    variant: SkeletonMediaVariant = SkeletonMediaVariant.TALK,
    showActionSlot: Boolean = true,
    showProgress: Boolean = false
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading"
            },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(count) { idx ->
            CadenceSkeletonMediaRow(
                variant = variant,
                lineIndex = idx,
                showActionSlot = showActionSlot,
                showProgress = showProgress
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
    isChannel: Boolean = false
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading shelf"
            }
    ) {
        CadenceSkeletonText(
            height = 18.dp,
            widthFraction = 0.44f,
            tone = colors.skeletonTextPrimary,
            modifier = Modifier.padding(horizontal = spacing.space16, vertical = spacing.space8)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.space16),
            horizontalArrangement = Arrangement.spacedBy(spacing.space12),
            userScrollEnabled = false
        ) {
            items(cardCount) { idx ->
                Column(
                    modifier = Modifier
                        .width(cardWidth)
                        .clearAndSetSemantics {}
                ) {
                    CadenceSkeletonArtwork(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio),
                        shape = if (isChannel) CircleShape else CadenceTheme.shapes.artwork
                    )
                    Spacer(modifier = Modifier.height(spacing.space12))
                    CadenceSkeletonText(
                        height = 14.dp,
                        widthFraction = if (idx % 2 == 0) 0.9f else 0.78f,
                        tone = colors.skeletonTextPrimary
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    CadenceSkeletonText(
                        height = 13.dp,
                        widthFraction = 0.56f,
                        tone = colors.skeletonTextPrimary.copy(alpha = 0.7f)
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

@Composable
fun CadenceSkeletonHero(
    variant: SkeletonHeroVariant,
    modifier: Modifier = Modifier,
    includeRows: Boolean = true,
    rowCount: Int = 6
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val artSize = when (variant) {
        SkeletonHeroVariant.SERIES -> 176.dp
        SkeletonHeroVariant.PLAYLIST -> 184.dp
        SkeletonHeroVariant.MIX -> 172.dp
        SkeletonHeroVariant.CHANNEL -> 136.dp
    }
    val artShape = if (variant == SkeletonHeroVariant.CHANNEL) CircleShape else CadenceTheme.shapes.collection

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading details"
            }
            .padding(top = spacing.space24),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CadenceSkeletonArtwork(
            modifier = Modifier.size(artSize),
            shape = artShape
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
                height = 22.dp,
                widthFraction = 0.68f,
                tone = colors.skeletonTextPrimary
            )
            CadenceSkeletonText(
                height = 20.dp,
                widthFraction = 0.44f,
                tone = colors.skeletonTextPrimary.copy(alpha = 0.72f)
            )
            CadenceSkeletonText(
                height = 13.dp,
                widthFraction = 0.52f,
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
                    .height(48.dp),
                shape = CircleShape,
                tone = colors.skeletonSurface
            )
            CadenceSkeletonBox(
                modifier = Modifier
                    .weight(0.75f)
                    .height(48.dp),
                shape = CircleShape,
                tone = colors.skeletonSurface.copy(alpha = 0.85f)
            )
        }
        if (includeRows) {
            Spacer(modifier = Modifier.height(spacing.space24))
            CadenceSkeletonMediaList(
                count = rowCount,
                variant = if (variant == SkeletonHeroVariant.SERIES) SkeletonMediaVariant.TALK else SkeletonMediaVariant.TALK
            )
        }
    }
}

@Composable
fun CadenceSkeletonHome(modifier: Modifier = Modifier) {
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

/**
 * Home skeleton matching the Listening Journal geometry: continuation rows, 16:10 editorial,
 * roomy series cards, pace rows, and 2:3 book covers. It avoids a full-screen spinner and a
 * false layout jump when real content arrives.
 */
@Composable
fun CadenceSkeletonListeningJournal(modifier: Modifier = Modifier) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = false) {
                contentDescription = "Loading Home feed"
            },
        verticalArrangement = Arrangement.spacedBy(spacing.space20)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space16),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CadenceSkeletonText(
                height = 18.dp,
                widthFraction = 0.42f,
                tone = colors.skeletonTextPrimary
            )
        }
        CadenceSkeletonMediaList(
            count = 2,
            variant = SkeletonMediaVariant.TALK,
            showProgress = true
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space16),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CadenceSkeletonText(
                height = 18.dp,
                widthFraction = 0.34f,
                tone = colors.skeletonTextPrimary
            )
            CadenceSkeletonArtwork(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f),
                shape = CadenceTheme.shapes.artwork
            )
            CadenceSkeletonText(
                height = 10.dp,
                widthFraction = 0.2f,
                tone = colors.skeletonTextSecondary
            )
            CadenceSkeletonText(
                height = 22.dp,
                widthFraction = 0.82f,
                tone = colors.skeletonTextPrimary
            )
            CadenceSkeletonText(
                height = 13.dp,
                widthFraction = 0.5f,
                tone = colors.skeletonTextSecondary
            )
        }
        CadenceSkeletonShelf(
            cardCount = 3,
            cardWidth = 220.dp,
            aspectRatio = 16f / 10f
        )
        CadenceSkeletonMediaList(
            count = 2,
            variant = SkeletonMediaVariant.TALK,
            showProgress = true
        )
        CadenceSkeletonShelf(
            cardCount = 3,
            cardWidth = 132.dp,
            aspectRatio = 2f / 3f
        )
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
