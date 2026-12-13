package com.oshostream.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Replay30
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.DarkCadenceColors
import com.oshostream.app.ui.design.LocalReducedMotion
import com.oshostream.app.ui.design.rememberCadenceScreenGutter
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.data.local.MadeForYouMix
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoMotion
import com.oshostream.app.ui.theme.OshoRadius
import com.oshostream.app.ui.theme.OshoSpacing
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.theme.rememberDynamicArtworkColors
import com.oshostream.app.ui.util.cleanEditorialTitle

private class OshoPressScaleNode(
    private val interactionSource: InteractionSource,
    private val pressedScale: Float,
    private val hapticOnTap: Boolean
) : Modifier.Node(), LayoutModifierNode, CompositionLocalConsumerModifierNode {

    private val scaleAnim = Animatable(1f)
    private var pendingPressJob: Job? = null

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        pendingPressJob?.cancel()
                        pendingPressJob = coroutineScope.launch {
                            // Brief stabilization avoids twitchy squishes/haptics during scroll touches
                            delay(45L)
                            if (hapticOnTap) {
                                currentValueOf(LocalHapticFeedback).performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            scaleAnim.animateTo(pressedScale, tween(110, easing = OshoMotion.CrispEase))
                        }
                    }
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        pendingPressJob?.cancel()
                        pendingPressJob = null
                        if (scaleAnim.value != 1f) {
                            scaleAnim.animateTo(1f, OshoMotion.PressSpring)
                        }
                    }
                }
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeRelativeWithLayer(0, 0) {
                val s = scaleAnim.value
                if (s != 1f) {
                    scaleX = s
                    scaleY = s
                }
            }
        }
    }
}

private data class OshoPressScaleIndication(
    private val pressedScale: Float,
    private val hapticOnTap: Boolean
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode {
        return OshoPressScaleNode(interactionSource, pressedScale, hapticOnTap)
    }
}

/**
 * Shared zero-composition Modifier.Node press-scale clickable modifier respecting reduced motion.
 */
@Composable
fun Modifier.oshoPressClickable(
    pressedScale: Float = 0.98f,
    enabled: Boolean = true,
    hapticOnTap: Boolean = false,
    onClick: () -> Unit
): Modifier {
    val reducedMotion = LocalReducedMotion.current
    val effectiveScale = if (reducedMotion) 1f else pressedScale.coerceIn(0.97f, 1f)
    return this.clickable(
        interactionSource = null,
        indication = OshoPressScaleIndication(effectiveScale, hapticOnTap && !reducedMotion),
        enabled = enabled,
        onClick = onClick
    )
}

@Composable
fun rememberOshoShimmerBrush(): Brush {
    // Part 1 / Part 2: Static opaque tonal skeleton fill (no moving shimmer highlight).
    val tone = CadenceTheme.colors.skeletonSurface
    return remember(tone) { SolidColor(tone) }
}

object OshoHaptics {
    fun detent(haptic: androidx.compose.ui.hapticfeedback.HapticFeedback) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun action(haptic: androidx.compose.ui.hapticfeedback.HapticFeedback) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalOshoSharedScope = compositionLocalOf<SharedTransitionScope?> { null }

val LocalOshoAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.oshoSharedElement(key: String): Modifier {
    val sharedScope = LocalOshoSharedScope.current ?: return this
    val animatedScope = LocalOshoAnimatedScope.current ?: return this
    return with(sharedScope) {
        this@oshoSharedElement.sharedElement(
            state = rememberSharedContentState(key = key),
            animatedVisibilityScope = animatedScope
        )
    }
}

@Composable
fun OshoStickyTopScrim(
    modifier: Modifier = Modifier,
    height: Dp = 14.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.verticalGradient(
                    listOf(
                        OshoColors.CanvasObsidian.copy(alpha = 0.92f),
                        OshoColors.CanvasObsidian.copy(alpha = 0.35f),
                        Color.Transparent
                    )
                )
            )
    )
}

@Composable
fun OshoPlayCircleButton(
    isPlaying: Boolean,
    isCurrent: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = OshoRadius.PlayButton
) {
    val reducedMotion = LocalReducedMotion.current
    val cornerRadius = if (isPlaying && !reducedMotion) size * 0.34f else size / 2f
    val label = if (isPlaying) "Pause" else "Play"
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = label
            }
            .oshoPressClickable(pressedScale = 0.98f, hapticOnTap = false, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .background(if (isCurrent) OshoColors.AccentGlow else OshoColors.AccentPrimary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = null,
                tint = OshoColors.OnPrimaryTeal,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
fun OshoTrackRowSkeletonList(
    count: Int = 6,
    modifier: Modifier = Modifier
) {
    CadenceSkeletonMediaList(
        count = count,
        modifier = modifier,
        variant = SkeletonMediaVariant.TALK,
        showActionSlot = true
    )
}

@Composable
fun OshoSeriesHeroSkeleton(modifier: Modifier = Modifier) {
    CadenceSkeletonHero(
        variant = SkeletonHeroVariant.SERIES,
        modifier = modifier.padding(top = 60.dp)
    )
}

/**
 * Geometric Canvas Play <-> Pause morph with zero swap pop.
 */
@Composable
fun OshoPlayPauseMorphIcon(
    isPlaying: Boolean,
    color: Color,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(180, easing = OshoMotion.CrispEase),
        label = "play_pause_morph"
    )
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (progress <= 0.02f) {
            val path = Path().apply {
                moveTo(w * 0.27f, h * 0.16f)
                lineTo(w * 0.85f, h * 0.50f)
                lineTo(w * 0.27f, h * 0.84f)
                close()
            }
            drawPath(path, color = color)
        } else if (progress >= 0.98f) {
            val barW = w * 0.22f
            val barH = h * 0.64f
            val top = h * 0.18f
            val r = CornerRadius(barW * 0.35f, barW * 0.35f)
            drawRoundRect(color, topLeft = Offset(w * 0.22f, top), size = Size(barW, barH), cornerRadius = r)
            drawRoundRect(color, topLeft = Offset(w * 0.56f, top), size = Size(barW, barH), cornerRadius = r)
        } else {
            val top = h * 0.17f
            val barH = h * 0.66f
            // Left bar/half morphs from left half of triangle -> left pause bar
            val leftW = w * (0.28f + (-0.06f * progress))
            val leftX = w * (0.27f + (-0.05f * progress))
            val rightTopY = h * (0.33f * (1f - progress) + 0.17f * progress)
            val rightBotY = h * (0.67f * (1f - progress) + 0.83f * progress)
            val rightX = w * (0.52f + 0.04f * progress)
            val rightW = w * (0.28f * (1f - progress) + 0.22f * progress)
            val r = CornerRadius(w * 0.06f, w * 0.06f)
            drawRoundRect(color, topLeft = Offset(leftX, top), size = Size(leftW, barH), cornerRadius = r)
            drawRoundRect(
                color,
                topLeft = Offset(rightX, rightTopY),
                size = Size(rightW, (rightBotY - rightTopY).coerceAtLeast(barH * 0.35f)),
                cornerRadius = r
            )
        }
    }
}

/**
 * Displays the matching skip icon for [seconds] (5/10/30 use crisp built-in glyphs; custom
 * intervals render a neutral arrow + numeric badge so labels never contradict user settings).
 */
@Composable
fun OshoSkipIcon(
    isForward: Boolean,
    seconds: Int,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val exactVec = when {
        !isForward && seconds == 5 -> Icons.Default.Replay5
        !isForward && seconds == 10 -> Icons.Default.Replay10
        !isForward && seconds == 30 -> Icons.Default.Replay30
        isForward && seconds == 5 -> Icons.Default.Forward5
        isForward && seconds == 10 -> Icons.Default.Forward10
        isForward && seconds == 30 -> Icons.Default.Forward30
        else -> null
    }
    if (exactVec != null) {
        Icon(
            imageVector = exactVec,
            contentDescription = null,
            tint = tint,
            modifier = modifier.size(size)
        )
    } else {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isForward) Icons.Default.Refresh else Icons.Default.Replay,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = OshoColors.CanvasObsidian.copy(alpha = 0.85f),
                shape = CircleShape,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = seconds.toString(),
                    color = tint,
                    fontSize = (size.value * 0.34f).coerceIn(8f, 12f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 3.dp)
                )
            }
        }
    }
}

/**
 * Compact 3-bar organic audio level indicator for currently playing items.
 */
@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    color: Color = OshoColors.AccentGlow,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val heights = if (isPlaying && !reducedMotion) {
        val inf = rememberInfiniteTransition(label = "eq_bars")
        val bar1 by inf.animateFloat(
            initialValue = 0.28f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(410, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "eq1"
        )
        val bar2 by inf.animateFloat(
            initialValue = 0.92f,
            targetValue = 0.34f,
            animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "eq2"
        )
        val bar3 by inf.animateFloat(
            initialValue = 0.42f,
            targetValue = 0.88f,
            animationSpec = infiniteRepeatable(tween(360, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "eq3"
        )
        listOf(bar1, bar2, bar3)
    } else if (isPlaying) {
        listOf(0.55f, 0.88f, 0.65f)
    } else {
        listOf(0.32f, 0.56f, 0.38f)
    }
    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .graphicsLayer {
                        scaleY = frac
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

/**
 * Unified Apple-style Top Header across Home, Search, and Library.
 */
@Composable
fun OshoTopTabHeader(
    title: String,
    modifier: Modifier = Modifier,
    leadingAvatarUrl: String? = null,
    subtitle: String? = null,
    trailingActions: @Composable RowScope.() -> Unit = {}
) {
    CadenceTopBar(
        title = title,
        modifier = modifier,
        leadingAvatarUrl = leadingAvatarUrl,
        subtitle = subtitle,
        trailingActions = trailingActions
    )
}

@Composable
fun OshoHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    CadenceIconButton(
        icon = icon,
        contentDescription = contentDescription,
        active = active,
        onClick = onClick
    )
}

@Composable
fun OshoFilterChipRow(
    items: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    tintedSecondary: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = OshoSpacing.ScreenGutter),
        horizontalArrangement = Arrangement.spacedBy(OshoSpacing.Space8)
    ) {
        items.forEach { (key, label) ->
            OshoFilterChip(
                label = label,
                selected = selectedKey == key,
                tintedSecondary = tintedSecondary,
                onClick = { onSelect(key) }
            )
        }
    }
}

@Composable
fun OshoFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tintedSecondary: Boolean = false
) {
    CadenceFilterChip(
        label = label,
        selected = selected,
        onClick = onClick
    )
}

@Composable
fun OshoSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    showActionChevron: Boolean = true
) {
    val gutter = rememberCadenceScreenGutter()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = gutter),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = CadenceTheme.typography.sectionTitle,
            color = CadenceTheme.colors.textPrimary,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(CircleShape)
                    .semantics(mergeDescendants = true) { role = Role.Button }
                    .clickable { onActionClick() }
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = CadenceTheme.typography.buttonLabel,
                    color = CadenceTheme.colors.accent
                )
                if (showActionChevron) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = CadenceTheme.colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Canonical Rounded-Square Cover Card for Playlists, Discourse Series, and Audiobooks.
 */
@Composable
fun OshoSeriesCoverCard(
    series: DiscourseSeries,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 140.dp,
    badgeText: String? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false
) {
    val effectiveSource = inferSourceTypeFromSlug(series.slug, series.sourceType)
    val isWideBook = effectiveSource == ContentSource.YOUTUBE_VIDEO
    val isChannel = effectiveSource == ContentSource.YOUTUBE_CHANNEL
    val cardWidth = when {
        isWideBook && width <= 156.dp -> 224.dp
        width <= 156.dp -> 136.dp
        else -> width
    }
    val coverHeight = if (isWideBook) {
        if (width <= 156.dp) 126.dp else (cardWidth * 9f / 16f)
    } else {
        cardWidth
    }
    val coverShape = if (isChannel) CircleShape else RoundedCornerShape(OshoRadius.Card)
    val cornerDp = if (isChannel) 999 else 12

    Column(
        modifier = modifier
            .width(cardWidth)
            .oshoPressClickable(pressedScale = 0.94f, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .width(cardWidth)
                .height(coverHeight)
                .clip(coverShape)
                .background(OshoColors.SurfaceCardL1)
                .border(
                    width = if (isCurrent) 1.5.dp else 0.6.dp,
                    color = if (isCurrent) OshoColors.AccentPrimary.copy(alpha = if (isPlaying) 0.95f else 0.65f)
                    else OshoColors.DividerHairline,
                    shape = coverShape
                )
        ) {
            DiscourseArtwork(
                imageUrl = series.imageUrl,
                sourceType = effectiveSource,
                fallbackTitle = series.title,
                targetSizePx = 280,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = cornerDp
            )
            if (isCurrent) {
                Surface(
                    color = Color(0xCC0B0C0C),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    AnimatedEqualizerBars(
                        isPlaying = isPlaying,
                        color = OshoColors.AccentGlow,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(CadenceTheme.spacing.cardPadding))
        Text(
            text = series.title,
            style = CadenceTheme.typography.mediaTitle,
            color = if (isCurrent) CadenceTheme.colors.accent else CadenceTheme.colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(CadenceTheme.spacing.metadataToTitle))
        Text(
            text = subtitle,
            style = CadenceTheme.typography.metadata.merge(CadenceTheme.typography.numeric),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Editorial Featured Spotlight Card (Audiobooks & Featured Series).
 */
@Composable
fun OshoSpotlightHeroCard(
    series: DiscourseSeries,
    badgeLabel: String,
    metaLine: String,
    isSaved: Boolean,
    ctaLabel: String = "Listen Now",
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false
) {
    val effectiveSource = inferSourceTypeFromSlug(series.slug, series.sourceType)
    val isWideBook = effectiveSource == ContentSource.YOUTUBE_VIDEO
    val isChannel = effectiveSource == ContentSource.YOUTUBE_CHANNEL
    val artWidth = if (isWideBook) 148.dp else 96.dp
    val artHeight = if (isWideBook) 83.dp else 96.dp
    val artShape = if (isChannel) CircleShape else RoundedCornerShape(OshoRadius.Card)
    val artCornerDp = if (isChannel) 999 else 12
    val shape = CadenceTheme.shapes.collection
    val colors = CadenceTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = rememberCadenceScreenGutter())
            .clip(shape)
            .background(colors.surface1)
            .border(
                width = if (isCurrent) 1.25.dp else 0.75.dp,
                color = if (isCurrent) colors.accent else colors.divider,
                shape = shape
            )
            .oshoPressClickable(pressedScale = 0.98f, onClick = onOpen)
    ) {
        Column(modifier = Modifier.padding(OshoSpacing.HeroPad)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(artWidth)
                        .height(artHeight)
                        .clip(artShape)
                        .border(0.6.dp, OshoColors.DividerHairline, artShape)
                ) {
                    DiscourseArtwork(
                        imageUrl = series.imageUrl,
                        sourceType = effectiveSource,
                        fallbackTitle = series.title,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = artCornerDp
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isCurrent) (if (isPlaying) "NOW PLAYING" else "PAUSED") else badgeLabel,
                            style = OshoTypography.microBadge,
                            color = OshoColors.AccentGlow
                        )
                        if (isCurrent) {
                            AnimatedEqualizerBars(isPlaying = isPlaying, color = OshoColors.AccentGlow)
                        }
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = series.title,
                        color = OshoColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 22.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = metaLine,
                        style = OshoTypography.meta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OshoActionPill(
                    label = when {
                        isPlaying -> "Pause"
                        isCurrent -> "Resume"
                        else -> ctaLabel
                    },
                    icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    filled = true,
                    onClick = onPlay
                )
                CadenceIconButton(
                    icon = if (isSaved) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,
                    contentDescription = if (isSaved) "Remove ${series.title} from saved" else "Save ${series.title}",
                    tint = if (isSaved) CadenceTheme.colors.accent else CadenceTheme.colors.textSecondary,
                    iconSize = 24.dp,
                    onClick = onToggleSave
                )
            }
        }
    }
}

/**
 * Canonical Podcast Channel Card — enforces true CircleShape Avatar + unified Follow pill
 * across Home Carousel, Home 2-Col Grid, Search Results, and Library.
 */
@Composable
fun OshoPodcastChannelCard(
    name: String,
    subtitle: String,
    avatarUrl: String?,
    isFollowed: Boolean,
    onOpen: () -> Unit,
    onToggleFollow: () -> Unit,
    modifier: Modifier = Modifier,
    verticalLayout: Boolean = true,
    badgeTag: String? = null
) {
    val resolvedSubtitle = if (!badgeTag.isNullOrBlank()) {
        val formattedTag = badgeTag.lowercase().replaceFirstChar { it.uppercase() }
        if (subtitle.isNotBlank()) "$formattedTag • $subtitle" else formattedTag
    } else subtitle
    Surface(
        color = if (verticalLayout) CadenceTheme.colors.surface1 else Color.Transparent,
        shape = CadenceTheme.shapes.card,
        modifier = modifier
            .clip(CadenceTheme.shapes.card)
            .padding(horizontal = if (verticalLayout) 0.dp else 4.dp)
    ) {
        Box(modifier = Modifier.padding(if (verticalLayout) CadenceTheme.spacing.cardPadding else 4.dp)) {
            CadenceChannelCard(
                name = name,
                metadata = resolvedSubtitle,
                avatarUrl = avatarUrl,
                isFollowed = isFollowed,
                onOpen = onOpen,
                onToggleFollow = onToggleFollow,
                verticalLayout = verticalLayout
            )
        }
    }
}

@Composable
fun OshoFollowPill(
    isFollowed: Boolean,
    onClick: () -> Unit,
    channelName: String = "channel"
) {
    CadenceFollowButton(
        channelName = channelName,
        isFollowed = isFollowed,
        onClick = onClick
    )
}

/**
 * Canonical Wide Card for Trending Podcasts & Featured Channel Episodes.
 */
@Composable
fun OshoTrendingEpisodeCard(
    title: String,
    channelName: String,
    channelAvatarUrl: String?,
    coverImageUrl: String?,
    durationLabel: String?,
    badgeLabel: String,
    sourceType: ContentSource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    progressFraction: Float? = null
) {
    val shape = RoundedCornerShape(OshoRadius.Card)
    Surface(
        color = OshoColors.SurfaceCardL1,
        shape = shape,
        border = androidx.compose.foundation.BorderStroke(
            width = if (isCurrent) 1.2.dp else 0.6.dp,
            color = if (isCurrent) OshoColors.AccentPrimary.copy(alpha = if (isPlaying) 0.90f else 0.55f)
            else OshoColors.DividerHairline
        ),
        modifier = modifier
            .width(224.dp)
            .clip(shape)
            .oshoPressClickable(pressedScale = 0.95f, onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .background(OshoColors.SurfaceElevatedL2)
            ) {
                DiscourseArtwork(
                    imageUrl = coverImageUrl,
                    sourceType = sourceType,
                    fallbackTitle = title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp),
                    cornerRadius = 0
                )
                if (isCurrent) {
                    Surface(
                        color = Color(0xD90B0C0C),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            AnimatedEqualizerBars(isPlaying = isPlaying, color = OshoColors.AccentGlow)
                            Text(
                                text = if (isPlaying) "Playing" else "Paused",
                                color = OshoColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                if (progressFraction != null && progressFraction > 0.01f) {
                    OshoCapsuleProgress(
                        progress = progressFraction,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(OshoSpacing.CardPad)) {
                Text(
                    text = title,
                    style = OshoTypography.cardTitle,
                    color = if (isCurrent) OshoColors.AccentGlow else OshoColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                    ) {
                        DiscourseArtwork(
                            imageUrl = channelAvatarUrl,
                            sourceType = ContentSource.YOUTUBE_CHANNEL,
                            fallbackTitle = channelName,
                            modifier = Modifier.size(20.dp),
                            cornerRadius = 10
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = channelName,
                        style = OshoTypography.meta,
                        color = OshoColors.AccentGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val metaRight = listOfNotNull(
                        badgeLabel.trim().takeIf { it.isNotBlank() },
                        durationLabel?.trim()?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (metaRight.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = metaRight,
                            style = OshoTypography.meta.merge(OshoTypography.tabular),
                            color = OshoColors.TextTertiary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

enum class PlayCircleVariant(val size: Dp, val iconSize: Dp) {
    SmallList34(34.dp, 19.dp),
    CardCorner40(40.dp, 22.dp),
    SheetHero64(64.dp, 32.dp)
}

/**
 * Standardized Teal Mint Luxury Play/Pause Circle with squircle shape morph when actively playing on Hero CTAs.
 */
@Composable
fun OshoPlayActionCircle(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: PlayCircleVariant = PlayCircleVariant.CardCorner40,
    useTealSurface: Boolean = false
) {
    val reducedMotion = LocalReducedMotion.current
    val cornerRadius = if (variant == PlayCircleVariant.SheetHero64 && isPlaying && !reducedMotion) {
        18.dp
    } else {
        variant.size / 2f
    }
    val bgColor = when {
        isPlaying && useTealSurface -> CadenceTheme.colors.accent
        useTealSurface -> CadenceTheme.colors.primaryCta
        else -> CadenceTheme.colors.primaryCta
    }
    val iconColor = CadenceTheme.colors.onPrimaryCta
    val touchSize = variant.size.coerceAtLeast(48.dp)
    Box(
        modifier = modifier
            .size(touchSize)
            .clip(CircleShape)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = if (isPlaying) "Pause" else "Play"
            }
            .oshoPressClickable(pressedScale = 0.98f, hapticOnTap = false, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = bgColor,
            shape = RoundedCornerShape(cornerRadius),
            modifier = Modifier.size(variant.size)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(variant.iconSize)
                )
            }
        }
    }
}

/**
 * Draw-only 120fps linear capsule progress bar using Teal -> Mint gradient over #2B3030 track.
 */
@Composable
fun OshoCapsuleProgress(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    val trackColor = OshoColors.DividerHairline
    val glowMint = OshoColors.AccentGlow
    Box(
        modifier = modifier
            .clip(CircleShape)
            .drawBehind {
                drawRect(color = trackColor)
                if (clamped > 0.002f) {
                    val fillW = size.width * clamped
                    drawRect(
                        color = glowMint,
                        size = Size(fillW, size.height)
                    )
                }
            }
    )
}

/**
 * Canonical List Row Card for Search Results, Catalog Items, Library Saved Talks, and Downloads.
 */
@Composable
fun OshoUnifiedMediaRow(
    title: String,
    subtitle: String,
    imageUrl: String?,
    sourceType: ContentSource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    isCurrent: Boolean = isPlaying,
    progressFraction: Float? = null,
    badgeLabel: String? = null,
    preserveArtworkAspect: Boolean = false,
    uniformSurface: Boolean = false,
    compactRow: Boolean = false,
    titleMaxLines: Int = 2,
    artworkSlug: String = "",
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val activeRow = isCurrent || isPlaying
    val landscapeArtwork = isLandscapeVideoMedia(sourceType, artworkSlug, imageUrl)
    val shape = CadenceTheme.shapes.control
    Surface(
        color = when {
            uniformSurface -> colors.surface1
            activeRow -> colors.surface2
            else -> Color.Transparent
        },
        shape = shape,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (compactRow) 64.dp else spacing.rowMinHeight)
            .clip(shape)
            .semantics {
                if (activeRow) {
                    selected = true
                    stateDescription = if (isPlaying) "Playing" else "Paused"
                }
            }
            .oshoPressClickable(pressedScale = 0.98f, hapticOnTap = false, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space8, vertical = spacing.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (preserveArtworkAspect) {
                CadenceMediaAspectFrame(
                    imageUrl = imageUrl,
                    sourceType = sourceType,
                    fallbackTitle = title,
                    isContainerLandscape = landscapeArtwork,
                    slug = artworkSlug,
                    cornerRadius = CadenceTheme.shapes.artworkRadius,
                    isPlaying = isPlaying,
                    isCurrent = activeRow,
                    modifier = if (landscapeArtwork) {
                        Modifier
                            .width(64.dp)
                            .height(36.dp)
                    } else {
                        Modifier.size(48.dp)
                    }
                )
            } else {
                OshoSmartFrame(
                    imageUrl = imageUrl,
                    sourceType = sourceType,
                    fallbackTitle = title,
                    cornerRadius = CadenceTheme.shapes.artworkRadius,
                    isPlaying = isPlaying,
                    isCurrent = activeRow,
                    modifier = Modifier.size(if (compactRow) 48.dp else 56.dp)
                )
            }
            Spacer(modifier = Modifier.width(if (compactRow) 10.dp else spacing.artworkToText))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.metadataToTitle)
            ) {
                Text(
                    text = cleanEditorialTitle(title),
                    style = CadenceTheme.typography.mediaTitle,
                    color = if (activeRow) colors.accent else colors.textPrimary,
                    fontWeight = if (activeRow) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = titleMaxLines,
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
                                text = badgeLabel.uppercase(),
                                style = CadenceTheme.typography.microLabel,
                                color = colors.accent,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                    Text(
                        text = subtitle,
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
            Spacer(modifier = Modifier.width(spacing.textToAction))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                content = trailingContent
            )
        }
    }
}

@Composable
fun OshoActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = true,
    destructive: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val colors = CadenceTheme.colors
    val active = enabled && !loading
    val bgColor = when {
        destructive -> colors.error.copy(alpha = if (active) 0.16f else 0.08f)
        filled -> colors.primaryCta.copy(alpha = if (active) 1f else 0.36f)
        else -> colors.surface2.copy(alpha = if (active) 1f else 0.5f)
    }
    val borderColor = when {
        destructive -> colors.error.copy(alpha = if (active) 0.45f else 0.2f)
        filled -> Color.Transparent
        else -> colors.divider.copy(alpha = if (active) 1f else 0.45f)
    }
    val fgColor = when {
        destructive -> colors.error.copy(alpha = if (active) 1f else 0.45f)
        filled -> colors.onPrimaryCta.copy(alpha = if (active) 1f else 0.55f)
        else -> colors.textPrimary.copy(alpha = if (active) 1f else 0.45f)
    }
    Surface(
        color = bgColor,
        shape = CircleShape,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!active) disabled()
                if (loading) stateDescription = "Working"
            }
            .then(if (borderColor != Color.Transparent) Modifier.border(0.75.dp, borderColor, CircleShape) else Modifier)
            .clip(CircleShape)
            .oshoPressClickable(enabled = active, pressedScale = 0.98f, hapticOnTap = false, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = fgColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = CadenceTheme.typography.buttonLabel,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OshoInlineSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    containerColor: Color = OshoColors.SurfaceElevatedL2,
    onSubmit: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = OshoColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = OshoColors.TextTertiary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    maxLines = 1,
                    textStyle = TextStyle(
                        color = OshoColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(OshoColors.AccentGlow),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            onSubmit()
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                CadenceIconButton(
                    icon = Icons.Default.Clear,
                    contentDescription = "Clear search",
                    tint = CadenceTheme.colors.textSecondary,
                    iconSize = 18.dp,
                    onClick = { onValueChange("") }
                )
            }
        }
    }
}

@Composable
fun OshoEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(OshoRadius.Card)
    Surface(
        color = OshoColors.SurfaceCardL1,
        shape = shape,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = OshoSpacing.ScreenGutter)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(OshoColors.AccentGlowSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = OshoColors.AccentGlow,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                color = OshoColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = OshoTypography.meta,
                textAlign = TextAlign.Center
            )
            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                Spacer(modifier = Modifier.height(16.dp))
                OshoActionPill(label = actionLabel, onClick = onActionClick)
            }
        }
    }
}

/**
 * Opaque Modal Bottom Sheet adapter delegating to CadenceScaffoldSheet.
 */
@Composable
fun OshoBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    scrollableBody: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    CadenceScaffoldSheet(
        title = title,
        subtitle = subtitle,
        scrollableBody = scrollableBody,
        footer = footer,
        onDismiss = onDismiss,
        content = content
    )
}

@Composable
fun OshoSheetOptionRow(
    label: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    subtitle: String? = null,
    isSelected: Boolean = false,
    destructive: Boolean = false
) {
    CadenceActionRow(
        label = label,
        onClick = onClick,
        icon = icon,
        subtitle = subtitle,
        isSelected = isSelected,
        destructive = destructive
    )
}

/**
 * Confirmation Sheet with sticky footer: swipe/Back/scrim always cancels, never commits.
 */
@Composable
fun OshoConfirmSheet(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true
) {
    CadenceScaffoldSheet(
        title = title,
        subtitle = null,
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CadenceSecondaryButton(
                    label = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                if (destructive) {
                    CadenceDestructiveButton(
                        label = confirmLabel,
                        onClick = {
                            onConfirm()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    CadencePrimaryButton(
                        label = confirmLabel,
                        onClick = {
                            onConfirm()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    ) {
        Text(
            text = message,
            style = CadenceTheme.typography.body,
            color = CadenceTheme.colors.textSecondary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
        )
    }
}

/**
 * Spotify-style swipe-right gesture revealing "+ Queue" with haptic detent.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OshoSwipeToQueueBox(
    onAddToQueue: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    swipeContainerColor: Color = OshoColors.CanvasObsidian,
    content: @Composable () -> Unit
) {
    if (!enabled) {
        content()
        return
    }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val revealStartPx = with(density) { 28.dp.toPx() }
    val minConfirmPx = with(density) { 120.dp.toPx() }
    var isLaidOut by remember { mutableStateOf(false) }
    var lastObservedDragPx by remember { mutableStateOf(0f) }
    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * 0.44f },
        confirmValueChange = { value ->
            // Require deliberate horizontal distance (>= 120dp) so quick scroll flicks never queue accidentally
            if (value == SwipeToDismissBoxValue.StartToEnd && lastObservedDragPx >= minConfirmPx) {
                onAddToQueue()
            }
            false // Always snap row back cleanly
        }
    )
    val dragOffsetPx by remember(dismissState) {
        derivedStateOf {
            if (!isLaidOut) 0f
            else runCatching { dismissState.requireOffset() }.getOrDefault(0f)
        }
    }
    lastObservedDragPx = dragOffsetPx
    val isDraggingRight = dragOffsetPx > revealStartPx
    val showSwipeBackdrop = dragOffsetPx > revealStartPx

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.onSizeChanged { if (!isLaidOut) isLaidOut = true },
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = false,
        backgroundContent = {
            if (showSwipeBackdrop) {
                val active = dragOffsetPx >= minConfirmPx
                val bg by animateColorAsState(
                    targetValue = if (active) Color.White else OshoColors.SurfaceElevatedL2,
                    animationSpec = tween(160),
                    label = "swipe_queue_bg"
                )
                val inkColor = if (active) OshoColors.CanvasObsidian else Color.White
                val revealAlpha = ((dragOffsetPx - revealStartPx) / 72f).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .graphicsLayer { alpha = revealAlpha }
                        .background(bg, RoundedCornerShape(10.dp))
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = "Add to Queue",
                            tint = inkColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (active) "Release to Queue" else "Add to Queue",
                            color = inkColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isDraggingRight) swipeContainerColor else Color.Transparent)
        ) {
            content()
        }
    }
}

/**
 * Floating dark Spotify-style Undo Snackbar banner rendered cleanly above the MiniPlayer.
 */
@Composable
fun OshoUndoSnackbarBanner(
    message: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    CadenceFeedbackBanner(
        message = message,
        actionLabel = actionLabel,
        onAction = onAction,
        onDismiss = onDismiss,
        modifier = modifier
    )
}

/**
 * Unified 2x2 Spotify-style Cover Collage for Custom Playlists and Made-For-You Mixes.
 * Automatically falls back to a crisp single cover when fewer than 2 distinct images exist.
 */
@Composable
fun OshoCollageArtwork(
    imageUrls: List<String?>,
    fallbackTitle: String,
    modifier: Modifier = Modifier,
    sourceType: ContentSource = ContentSource.OSHO_WORLD,
    cornerRadius: Int = 8
) {
    val distinctUrls = remember(imageUrls) {
        imageUrls.mapNotNull { it?.takeIf(String::isNotBlank) }.distinct().take(4)
    }
    if (distinctUrls.size < 2) {
        DiscourseArtwork(
            imageUrl = distinctUrls.firstOrNull(),
            sourceType = sourceType,
            fallbackTitle = fallbackTitle,
            modifier = modifier,
            cornerRadius = cornerRadius
        )
        return
    }
    val padded = List(4) { idx -> distinctUrls[idx % distinctUrls.size] }
    val shape = RoundedCornerShape(cornerRadius.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(OshoColors.SurfaceCardL1)
            .border(0.6.dp, OshoColors.DividerHairline, shape)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                DiscourseArtwork(
                    imageUrl = padded[0],
                    sourceType = sourceType,
                    fallbackTitle = fallbackTitle,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    cornerRadius = 0
                )
                DiscourseArtwork(
                    imageUrl = padded[1],
                    sourceType = sourceType,
                    fallbackTitle = fallbackTitle,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    cornerRadius = 0
                )
            }
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                DiscourseArtwork(
                    imageUrl = padded[2],
                    sourceType = sourceType,
                    fallbackTitle = fallbackTitle,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    cornerRadius = 0
                )
                DiscourseArtwork(
                    imageUrl = padded[3],
                    sourceType = sourceType,
                    fallbackTitle = fallbackTitle,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    cornerRadius = 0
                )
            }
        }
    }
}

/**
 * Unified Offline Connection Banner shared across Home & Library so both tabs look identical.
 */
@Composable
fun OshoOfflineBanner(
    subtitle: String = "Playing downloaded talks & local cache",
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = OshoColors.BannerOfflineBg,
        shape = RoundedCornerShape(OshoRadius.Card),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, OshoColors.OfflineAmber.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = OshoSpacing.ScreenGutter, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.CloudOff,
                contentDescription = null,
                tint = OshoColors.OfflineAmber,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = subtitle,
                color = Color(0xFFFFD8A8),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onRetry != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Reconnect",
                    color = OshoColors.OfflineAmber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onRetry() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }
}

/**
 * Unified Playlist Picker Sheet with inline "+ New Playlist" creation.
 */
@Composable
fun OshoAddToPlaylistSheet(
    playlists: List<com.oshostream.app.data.local.CustomPlaylistEntity>,
    onSelectPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit,
    existingPlaylistIds: Set<String> = emptySet(),
    multiToggleMode: Boolean = false
) {
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var filterText by remember { mutableStateOf("") }
    val visiblePlaylists = remember(playlists, filterText) {
        val q = filterText.trim().lowercase()
        if (q.isBlank()) playlists
        else playlists.filter { it.name.lowercase().contains(q) || it.description.lowercase().contains(q) }
    }
    OshoBottomSheet(
        title = "Add to Playlist",
        subtitle = if (playlists.isEmpty()) "Create your first custom collection" else "${playlists.size} playlists available",
        onDismiss = onDismiss,
        footer = if (multiToggleMode && playlists.isNotEmpty()) {
            {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    CadencePrimaryButton(
                        label = "Done",
                        icon = Icons.Filled.Check,
                        onClick = onDismiss
                    )
                }
            }
        } else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (creating) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OshoInlineSearchField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = "Playlist name (e.g. Morning Clarity)",
                        modifier = Modifier.weight(1f)
                    )
                    OshoActionPill(
                        label = "Create",
                        filled = true,
                        onClick = {
                            if (newName.isNotBlank()) {
                                onCreatePlaylist(newName.trim())
                                creating = false
                                newName = ""
                                onDismiss()
                            }
                        }
                    )
                }
            } else {
                OshoSheetOptionRow(
                    label = "New Playlist",
                    subtitle = "Save straight into a brand-new playlist",
                    icon = Icons.Filled.Add,
                    onClick = { creating = true }
                )
            }
            if (playlists.size > 4 && !creating) {
                OshoInlineSearchField(
                    value = filterText,
                    onValueChange = { filterText = it },
                    placeholder = "Filter your playlists..."
                )
            }
            visiblePlaylists.forEach { pl ->
                val isAlreadyIn = pl.playlistId in existingPlaylistIds
                OshoSheetOptionRow(
                    label = pl.name,
                    subtitle = if (isAlreadyIn) "In this playlist • Tap to toggle" else pl.description.ifBlank { "Tap to add" },
                    icon = Icons.Filled.LibraryMusic,
                    isSelected = isAlreadyIn,
                    onClick = {
                        onSelectPlaylist(pl.playlistId)
                        if (!multiToggleMode) onDismiss()
                    }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * Unified Edge-to-Edge Smart Frame:
 * - Single clean rounded container (no nested inner boxes, no circle-inside-rectangle mismatch).
 * - Fills identically across 16:9 YouTube, 1:1 Osho/Books, and Channel logos via ContentScale.Crop.
 */
private val OSHO_SMART_FRAME_SCRIM_BRUSH = androidx.compose.ui.graphics.Brush.verticalGradient(
    0.0f to Color.Transparent,
    0.55f to Color.Transparent,
    1.0f to OshoColors.CanvasObsidian.copy(alpha = 0.42f)
)
private val OSHO_SMART_FRAME_ZERO_SHAPE = RoundedCornerShape(0.dp)

@Composable
fun OshoSmartFrame(
    imageUrl: String?,
    sourceType: ContentSource,
    fallbackTitle: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = OshoRadius.Thumb,
    badgeText: String? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    showBorder: Boolean = false,
    targetSizePx: Int = 280
) {
    val shape = remember(cornerRadius) {
        if (cornerRadius == 0.dp) OSHO_SMART_FRAME_ZERO_SHAPE else RoundedCornerShape(cornerRadius)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(OshoColors.SurfaceElevatedL2)
            .then(
                if (isCurrent) Modifier.border(1.2.dp, Color.White.copy(alpha = 0.78f), shape)
                else if (showBorder) Modifier.border(0.6.dp, OshoColors.DividerHairline, shape)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        DiscourseArtwork(
            imageUrl = imageUrl,
            sourceType = sourceType,
            fallbackTitle = fallbackTitle,
            contentScale = ContentScale.Crop,
            cornerRadius = 0,
            targetSizePx = targetSizePx,
            modifier = Modifier.fillMaxSize()
        )

        if (!isCurrent && sourceType != ContentSource.OSHO_WORLD) {
            // Subtle Obsidian bottom scrim keeps bright external YouTube covers calm and readable
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(OSHO_SMART_FRAME_SCRIM_BRUSH)
            )
        }

        if (isCurrent) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(OshoColors.CanvasObsidian.copy(alpha = 0.50f)),
                contentAlignment = Alignment.Center
            ) {
                AnimatedEqualizerBars(isPlaying = isPlaying, color = Color.White)
            }
        } else if (!badgeText.isNullOrBlank()) {
            Surface(
                color = OshoColors.CanvasObsidian.copy(alpha = 0.82f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                Text(
                    text = badgeText,
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = OshoTypography.tabular,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * Pure Crisp White Hero/Compact Squircle Play Button (#FFFFFF fill, #0B0B0D icon).
 */
@Composable
fun OshoSquirclePlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 40.dp,
    height: Dp = 36.dp,
    cornerPlaying: Dp = 12.dp,
    cornerPaused: Dp = 12.dp,
    iconSize: Dp = 20.dp
) {
    val radius by animateDpAsState(
        targetValue = if (isPlaying) cornerPlaying else cornerPaused,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "squircle_play_radius"
    )
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(Color.White)
            .oshoPressClickable(pressedScale = 0.97f, hapticOnTap = false, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = OshoColors.CanvasObsidian,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Concentric Grouped Modular Container (#16161A surface with subtle #232329 hairline).
 */
@Composable
fun OshoGroupedContainer(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = OshoRadius.Card,
    backgroundColor: Color = OshoColors.SurfaceCardL1,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        color = backgroundColor,
        shape = shape,
        border = androidx.compose.foundation.BorderStroke(0.8.dp, OshoColors.DividerHairline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

/**
 * Calm Obsidian Segmented Control (10.dp outer track, subtle elevated active plate without glowing white ovals).
 */
@Composable
fun OshoSegmentedPillSwitch(
    items: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = OshoColors.SurfaceCardL1,
        shape = RoundedCornerShape(9.dp),
        modifier = modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (key, label) ->
                val isSelected = key == selectedKey
                val itemShape = RoundedCornerShape(7.dp)
                Surface(
                    color = if (isSelected) OshoColors.SurfaceControlTint else Color.Transparent,
                    shape = itemShape,
                    modifier = Modifier
                        .fillMaxHeight()
                        .semantics(mergeDescendants = true) {
                            role = Role.Tab
                            this.selected = isSelected
                        }
                        .clip(itemShape)
                        .oshoPressClickable(pressedScale = 0.97f, hapticOnTap = false) { onSelect(key) }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.White else OshoColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Flush Full-Bleed Grid Card (1 single card box, edge-to-edge top cover with zero nested border box).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OshoSmartGridCard(
    title: String,
    subtitle: String,
    imageUrl: String?,
    sourceType: ContentSource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    badgeText: String? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    progressFraction: Float? = null
) {
    val cardShape = RoundedCornerShape(14.dp)
    Surface(
        color = if (isCurrent) OshoColors.SurfaceElevatedL2 else OshoColors.SurfaceCardL1,
        shape = cardShape,
        border = androidx.compose.foundation.BorderStroke(
            width = if (isCurrent) 1.dp else 0.7.dp,
            color = if (isCurrent) Color.White.copy(alpha = 0.65f) else OshoColors.DividerHairline
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column {
            OshoSmartFrame(
                imageUrl = imageUrl,
                sourceType = sourceType,
                fallbackTitle = title,
                cornerRadius = 0.dp,
                badgeText = badgeText,
                isCurrent = isCurrent,
                isPlaying = isPlaying,
                showBorder = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.42f)
            )
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                Text(
                    text = cleanEditorialTitle(title),
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 17.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = OshoColors.TextSecondary,
                    fontSize = 11.5.sp,
                    style = OshoTypography.tabular,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (progressFraction != null && progressFraction > 0.01f) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OshoCapsuleProgress(
                        progress = progressFraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                    )
                }
            }
        }
    }
}

/**
 * List-B Mixed-Media Row: identical 68x48 (4:3) Smart Frame on left + single 34x34 squircle action on right.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OshoListBMixedRow(
    title: String,
    subtitle: String,
    imageUrl: String?,
    sourceType: ContentSource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    progressFraction: Float? = null,
    trailingIcon: ImageVector = Icons.Default.PlayArrow,
    onTrailingClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isCurrent) OshoColors.SurfaceElevatedL2 else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OshoSmartFrame(
            imageUrl = imageUrl,
            sourceType = sourceType,
            fallbackTitle = title,
            cornerRadius = 8.dp,
            isCurrent = isCurrent,
            isPlaying = isPlaying,
            targetSizePx = 160,
            modifier = Modifier.size(54.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = cleanEditorialTitle(title),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = if (isCurrent) OshoColors.IceCyanTint else OshoColors.TextSecondary,
                fontSize = 12.sp,
                style = OshoTypography.tabular,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (progressFraction != null && progressFraction > 0.01f) {
                Spacer(modifier = Modifier.height(5.dp))
                OshoCapsuleProgress(
                    progress = progressFraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (onTrailingClick != null) {
            val btnShape = RoundedCornerShape(OshoRadius.RowAction)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription = if (isPlaying && isCurrent) "Pause $title" else "Play $title"
                    }
                    .clip(btnShape)
                    .oshoPressClickable(pressedScale = 0.97f, hapticOnTap = false, onClick = onTrailingClick),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(btnShape)
                        .background(if (isCurrent) Color.White else OshoColors.SurfaceControlTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        tint = if (isCurrent) OshoColors.CanvasObsidian else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (onMoreClick != null) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More options for $title",
                    tint = OshoColors.TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

/**
 * List-A Chapter Row: for grouped #16161A Series/Book lists.
 * Active row shows 3.dp white left bar + bright title + inline progress + single 10.dp squircle action + overflow.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OshoListAChapterRow(
    indexLabel: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    isCompleted: Boolean = false,
    progressFraction: Float? = null,
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isCurrent) OshoColors.SurfaceElevatedL2 else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(start = 0.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                .background(if (isCurrent) Color.White else Color.Transparent)
        )
        Box(
            modifier = Modifier.width(38.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                isCurrent && isPlaying -> AnimatedEqualizerBars(isPlaying = true, color = Color.White)
                isCompleted -> Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Completed",
                    tint = OshoColors.TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                else -> Text(
                    text = indexLabel,
                    color = if (isCurrent) Color.White else OshoColors.TextSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    style = OshoTypography.tabular
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = cleanEditorialTitle(title),
                color = when {
                    isCurrent -> Color.White
                    isCompleted -> OshoColors.TextSecondary
                    else -> OshoColors.IceCyanTint
                },
                fontSize = 14.5.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = OshoColors.TextSecondary,
                fontSize = 12.sp,
                style = OshoTypography.tabular,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (progressFraction != null && progressFraction > 0.01f && !isCompleted) {
                Spacer(modifier = Modifier.height(6.dp))
                OshoCapsuleProgress(
                    progress = progressFraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            content = trailingContent
        )
    }
}

@Composable
fun oshoSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = OshoColors.CanvasObsidian,
    checkedTrackColor = Color.White,
    uncheckedThumbColor = OshoColors.TextSecondary,
    uncheckedTrackColor = OshoColors.SurfaceControlTint,
    uncheckedBorderColor = OshoColors.DividerHairline
)

@Composable
fun OshoPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    val ink = if (enabled) OshoColors.CanvasObsidian else OshoColors.TextTertiary
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = OshoColors.CanvasObsidian,
            disabledContainerColor = OshoColors.SurfaceControlTint,
            disabledContentColor = OshoColors.TextTertiary
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.height(50.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = ink, modifier = Modifier.size(17.dp))
            }
            Text(
                text = label,
                color = ink,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingIcon != null) {
                Icon(trailingIcon, contentDescription = null, tint = ink, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
fun OshoSelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tabular: Boolean = false
) {
    CadenceFilterChip(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        tabular = tabular
    )
}

@Composable
fun OshoSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(OshoRadius.Card)
    Surface(
        color = OshoColors.SurfaceCardL1,
        shape = shape,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, OshoColors.DividerHairline),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            content = content
        )
    }
}

// =========================================================================================
// CADENCE MEDIA GEOMETRY SYSTEM & EDITORIAL SPOTIFY-DISCIPLINE CARDS (Obsidian + Glacier)
// =========================================================================================

private val CADENCE_MINT_ACCENT = DarkCadenceColors.accent

/**
 * Determines whether a card's raw thumbnail is natively 16:9 landscape (YouTube talks & YT book videos)
 * vs square/portrait (Osho albums, Mix collages, Channels).
 */
fun isLandscapeVideoMedia(
    sourceType: ContentSource,
    slug: String = "",
    imageUrl: String? = null
): Boolean {
    if (!imageUrl.isNullOrBlank()) {
        val lower = imageUrl.lowercase()
        if (lower.contains("ytimg.com")) return true
        if (lower.contains("yt3.ggpht.com") || lower.contains("yt3.googleusercontent.com")) return false
    }
    if (sourceType == ContentSource.YOUTUBE_CHANNEL || slug.startsWith("ytch:")) return false
    if (sourceType == ContentSource.YOUTUBE_VIDEO || slug.startsWith("ytv:") || slug.startsWith("ytc_ep:")) return true
    return false
}

/**
 * Aggressively shortens long YouTube/Audiobook titles ONLY for compact 58.dp Quick-Jump tiles
 * so two crisp lines read meaningfully without cutting words awkwardly at trailing ellipses.
 */
fun formatQuickJumpTitle(rawTitle: String): String {
    val clean = cleanEditorialTitle(rawTitle)
        .replace(Regex("\\s*\\((?:Hindi|English|Full Audiobook|Unabridged|Audio Book)[^)]*\\)", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s*\\|\\s*(?:Full Audiobook|Hindi Audiobook|Summary|Podcast|Episode).*$", RegexOption.IGNORE_CASE), "")
        .trim()
    val head = clean.split(" — ", " | ", " : ").firstOrNull()?.trim().orEmpty()
    return if (head.length in 10..42) head else clean
}

/**
 * Core of Cadence's MediaGeometrySystem: guarantees uniform container height across a shelf while
 * preventing 44% horizontal slicing on 16:9 YouTube thumbnails OR vertical head slicing on 1:1 Osho covers.
 */
@Composable
fun BlurredAuraMatteFrame(
    imageUrl: String?,
    sourceType: ContentSource,
    fallbackTitle: String?,
    isContainerLandscape: Boolean,
    modifier: Modifier = Modifier,
    slug: String = "",
    cornerRadius: Dp = 8.dp,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    showHairline: Boolean = true
) {
    CadenceMediaAspectFrame(
        imageUrl = imageUrl,
        sourceType = sourceType,
        fallbackTitle = fallbackTitle,
        isContainerLandscape = isContainerLandscape,
        modifier = modifier,
        slug = slug,
        cornerRadius = cornerRadius,
        isCurrent = isCurrent,
        isPlaying = isPlaying,
        showHairline = showHairline
    )
}

/**
 * Uniform-height horizontal carousel card used across "Because you listened", "More talks on",
 * and "Real Books" so mixed sources share clean alignment and never clip edge titles.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CadenceUniformMediaCard(
    title: String,
    subtitle: String,
    imageUrl: String?,
    sourceType: ContentSource,
    slug: String,
    isShelfLandscape: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false
) {
    val cardWidth = if (isShelfLandscape) 224.dp else 148.dp
    val artHeight = if (isShelfLandscape) 126.dp else 148.dp
    Column(
        modifier = modifier
            .width(cardWidth)
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        BlurredAuraMatteFrame(
            imageUrl = imageUrl,
            sourceType = sourceType,
            fallbackTitle = title,
            slug = slug,
            isContainerLandscape = isShelfLandscape,
            cornerRadius = 10.dp,
            isCurrent = isCurrent,
            isPlaying = isPlaying,
            modifier = Modifier
                .fillMaxWidth()
                .height(artHeight)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = cleanEditorialTitle(title),
            color = if (isCurrent) CADENCE_MINT_ACCENT else Color.White,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 17.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = OshoColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Cadence's signature architectural Obsidian Mix Cover (`148.dp x 148.dp`),
 * intentionally calm and collector-grade instead of bright pop stickers.
 */
@Composable
fun ObsidianMixCoverTile(
    mix: MadeForYouMix,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 148.dp,
    isCurrent: Boolean = false
) {
    val coverShape = RoundedCornerShape(10.dp)
    val palette = rememberDynamicArtworkColors(mix.imageUrl)
    val accentColors = remember(mix.id) {
        when {
            mix.id.contains("morning") -> DarkCadenceColors.accent
            mix.id.contains("evening") -> DarkCadenceColors.accent
            mix.id.contains("stoic") -> DarkCadenceColors.warning
            mix.id.contains("hindi") -> DarkCadenceColors.success
            mix.id.contains("jung") -> DarkCadenceColors.accent
            else -> DarkCadenceColors.accent
        }
    }
    val leadSeries = mix.seriesList.firstOrNull { !it.imageUrl.isNullOrBlank() } ?: mix.seriesList.firstOrNull()
    val leadSource = leadSeries?.let { inferSourceTypeFromSlug(it.slug, it.sourceType) } ?: ContentSource.OSHO_WORLD
    val collageItems = remember(mix) {
        mix.seriesList.filter { !it.imageUrl.isNullOrBlank() }.distinctBy { it.imageUrl }.take(4)
    }

    Column(
        modifier = modifier
            .width(width)
            .oshoPressClickable(pressedScale = 0.95f, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(width)
                .clip(coverShape)
                .background(
                    Brush.linearGradient(
                        listOf(palette.first(), Color(0xFF13151B), Color(0xFF0C0D12))
                    )
                )
                .border(
                    width = if (isCurrent) 1.3.dp else 0.75.dp,
                    color = if (isCurrent) accentColors.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.09f),
                    shape = coverShape
                )
        ) {
            if (collageItems.size >= 4) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        collageItems.take(2).forEach { item ->
                            BlurredAuraMatteFrame(
                                imageUrl = item.imageUrl,
                                sourceType = inferSourceTypeFromSlug(item.slug, item.sourceType),
                                fallbackTitle = item.title,
                                slug = item.slug,
                                isContainerLandscape = false,
                                cornerRadius = 0.dp,
                                showHairline = false,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        collageItems.drop(2).take(2).forEach { item ->
                            BlurredAuraMatteFrame(
                                imageUrl = item.imageUrl,
                                sourceType = inferSourceTypeFromSlug(item.slug, item.sourceType),
                                fallbackTitle = item.title,
                                slug = item.slug,
                                isContainerLandscape = false,
                                cornerRadius = 0.dp,
                                showHairline = false,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                }
            } else {
                BlurredAuraMatteFrame(
                    imageUrl = mix.imageUrl ?: leadSeries?.imageUrl,
                    sourceType = leadSource,
                    fallbackTitle = mix.title,
                    slug = leadSeries?.slug.orEmpty(),
                    isContainerLandscape = false,
                    cornerRadius = 0.dp,
                    showHairline = false,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.18f to Color.Transparent,
                            0.62f to Color(0x990A0B0E),
                            1.0f to Color(0xEC0A0B0E)
                        )
                    )
            )
            // Left architectural spine accent (Cadence signature)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(4.dp)
                    .background(accentColors.copy(alpha = 0.90f))
            )
            Text(
                text = mix.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, end = 10.dp, bottom = 10.dp)
            )
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = cleanEditorialTitle(mix.subtitle),
            color = OshoColors.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 15.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Zone 2: Header with creator avatar ("Fresh pick from [Creator]") + horizontal 120.dp dynamic tinted card.
 */
@Composable
fun CadenceNewReleaseSpotlightCard(
    overline: String,
    creatorName: String,
    creatorAvatarUrl: String?,
    artworkUrl: String?,
    sourceType: ContentSource,
    slug: String,
    metaLabel: String,
    title: String,
    subtitle: String,
    isPlaying: Boolean,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onPlayClick: () -> Unit,
    onSaveClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    val palette = rememberDynamicArtworkColors(artworkUrl)
    val cardShape = RoundedCornerShape(14.dp)
    val tintedTop = androidx.compose.ui.graphics.lerp(colors.surface1, palette.first(), 0.24f)
    val cardBg = remember(tintedTop, colors.surface1) {
        Brush.verticalGradient(listOf(tintedTop, colors.surface1))
    }
    val isLandscape = remember(sourceType, slug, artworkUrl) {
        isLandscapeVideoMedia(sourceType, slug, artworkUrl)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(CadenceTheme.shapes.control)
                .clickable(onClick = onOpen)
        ) {
            DiscourseArtwork(
                imageUrl = creatorAvatarUrl ?: artworkUrl,
                sourceType = if (!creatorAvatarUrl.isNullOrBlank()) ContentSource.YOUTUBE_CHANNEL else sourceType,
                fallbackTitle = creatorName,
                cornerRadius = 999,
                targetSizePx = 120,
                modifier = Modifier
                    .size(36.dp)
                    .border(0.75.dp, colors.divider, CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = overline,
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1
                )
                Text(
                    text = cleanEditorialTitle(creatorName),
                    color = colors.textPrimary,
                    fontSize = 17.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Surface(
            color = Color.Transparent,
            shape = cardShape,
            border = androidx.compose.foundation.BorderStroke(0.75.dp, colors.divider),
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardBg)
                .clickable(onClick = onOpen)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    OshoSmartFrame(
                        imageUrl = artworkUrl,
                        sourceType = sourceType,
                        fallbackTitle = cleanEditorialTitle(title),
                        cornerRadius = 10.dp,
                        modifier = if (isLandscape) {
                            Modifier
                                .width(136.dp)
                                .aspectRatio(16f / 9f)
                        } else {
                            Modifier.size(92.dp)
                        }
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = metaLabel,
                                color = colors.textSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            CadenceOverflowButton(
                                itemTitle = cleanEditorialTitle(title),
                                onClick = onMoreClick
                            )
                        }
                        Text(
                            text = cleanEditorialTitle(title),
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 20.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = cleanEditorialTitle(subtitle),
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(CadenceTheme.shapes.pill)
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                contentDescription = if (isSaved) {
                                    "Remove ${cleanEditorialTitle(title)} from saved"
                                } else {
                                    "Save ${cleanEditorialTitle(title)}"
                                }
                            }
                            .clickable(onClick = onSaveClick)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,
                            contentDescription = null,
                            tint = if (isSaved) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isSaved) "Saved" else "Save",
                            color = if (isSaved) colors.accent else colors.textSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    OshoPlayCircleButton(
                        isPlaying = isPlaying,
                        isCurrent = isPlaying,
                        onClick = onPlayClick,
                        size = 40.dp
                    )
                }
            }
        }
    }
}

/**
 * Zone 4: Artwork-tinted "More like [Seed]" featured mix/series highlight card with inline preview toggle.
 */
@Composable
fun CadenceTintedHighlightCard(
    seedTitle: String,
    mix: MadeForYouMix,
    isPlaying: Boolean,
    isPreviewActive: Boolean,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onPreviewClick: () -> Unit,
    onSaveClick: () -> Unit,
    onPlayClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberDynamicArtworkColors(mix.imageUrl)
    val leadSeries = mix.seriesList.firstOrNull { !it.imageUrl.isNullOrBlank() } ?: mix.seriesList.firstOrNull()
    val leadSource = leadSeries?.let { inferSourceTypeFromSlug(it.slug, it.sourceType) } ?: ContentSource.OSHO_WORLD
    val cardShape = RoundedCornerShape(14.dp)
    val surfaceGradient = remember(palette) {
        Brush.verticalGradient(
            listOf(palette.first(), Color(0xFF15161D))
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Text(
                text = "More like",
                color = OshoColors.TextSecondary,
                fontSize = 12.sp
            )
            Text(
                text = cleanEditorialTitle(seedTitle),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            color = Color.Transparent,
            shape = cardShape,
            border = androidx.compose.foundation.BorderStroke(0.75.dp, Color.White.copy(alpha = 0.09f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(surfaceGradient)
                .clickable(onClick = onOpen)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BlurredAuraMatteFrame(
                        imageUrl = mix.imageUrl ?: leadSeries?.imageUrl,
                        sourceType = leadSource,
                        fallbackTitle = mix.title,
                        slug = leadSeries?.slug.orEmpty(),
                        isContainerLandscape = false,
                        cornerRadius = 8.dp,
                        modifier = Modifier.size(86.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mix.title,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 20.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Cadence Mix • ${mix.seriesList.size} sources",
                            color = Color.White.copy(alpha = 0.70f),
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                    CadenceOverflowButton(
                        itemTitle = mix.title,
                        onClick = onMoreClick
                    )
                }
                Text(
                    text = cleanEditorialTitle(mix.subtitle),
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (isPreviewActive) CADENCE_MINT_ACCENT.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.36f),
                        shape = CircleShape,
                        border = androidx.compose.foundation.BorderStroke(
                            0.75.dp,
                            if (isPreviewActive) CADENCE_MINT_ACCENT else Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onPreviewClick)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isPreviewActive) Icons.AutoMirrored.Filled.VolumeUp else Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = if (isPreviewActive) CADENCE_MINT_ACCENT else Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isPreviewActive) "Listening preview" else "Preview sample",
                                color = if (isPreviewActive) CADENCE_MINT_ACCENT else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CadenceIconButton(
                            icon = if (isSaved) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,
                            contentDescription = if (isSaved) "Remove ${mix.title} from saved" else "Save ${mix.title}",
                            tint = if (isSaved) CadenceTheme.colors.accent else CadenceTheme.colors.textSecondary,
                            iconSize = 22.dp,
                            onClick = onSaveClick
                        )
                        OshoPlayCircleButton(
                            isPlaying = isPlaying,
                            isCurrent = isPlaying,
                            onClick = onPlayClick,
                            size = 38.dp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Zone 5: Full-Width 16:9 Editorial Episode Spotlight Card (uncropped landscape artwork,
 * clean floating action cluster on artwork, scannable avatar + 2-line title + muted meta below).
 */
@Composable
fun CadenceEpisodeSpotlightCard(
    episode: DiscourseEpisode,
    isPlaying: Boolean,
    isPreviewActive: Boolean,
    isSaved: Boolean,
    onPlayClick: () -> Unit,
    onPreviewToggle: () -> Unit,
    onSaveClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onPlayClick),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            BlurredAuraMatteFrame(
                imageUrl = episode.imageUrl,
                sourceType = episode.sourceType,
                fallbackTitle = episode.title,
                slug = episode.slug,
                isContainerLandscape = true,
                cornerRadius = 14.dp,
                isCurrent = isPlaying,
                isPlaying = isPlaying,
                modifier = Modifier.fillMaxSize()
            )
            if (isPreviewActive) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Previewing",
                        color = CADENCE_MINT_ACCENT,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            DiscourseArtwork(
                imageUrl = episode.channelAvatarUrl ?: episode.imageUrl,
                sourceType = if (!episode.channelAvatarUrl.isNullOrBlank()) ContentSource.YOUTUBE_CHANNEL else episode.sourceType,
                fallbackTitle = episode.seriesTitle.ifBlank { episode.title },
                cornerRadius = 8,
                targetSizePx = 120,
                modifier = Modifier
                    .size(40.dp)
                    .border(0.6.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cleanEditorialTitle(episode.title),
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 19.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val metaParts = buildList {
                    if (episode.seriesTitle.isNotBlank()) add(cleanEditorialTitle(episode.seriesTitle))
                    if (episode.publishedDate.isNotBlank()) add(episode.publishedDate)
                    if (episode.durationText.isNotBlank()) add(episode.durationText)
                }
                Text(
                    text = metaParts.joinToString(" • ").ifBlank { episode.recommendationReason.ifBlank { "Spoken Talk" } },
                    color = OshoColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CadenceOverflowButton(
                itemTitle = cleanEditorialTitle(episode.title),
                onClick = onMoreClick
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CadenceFilterChip(
                    label = if (isPreviewActive) "Listening preview" else "Preview",
                    selected = isPreviewActive,
                    onClick = onPreviewToggle
                )
                CadenceIconButton(
                    icon = if (isSaved) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,
                    contentDescription = if (isSaved) "Remove ${cleanEditorialTitle(episode.title)} from saved" else "Save ${cleanEditorialTitle(episode.title)}",
                    tint = if (isSaved) CadenceTheme.colors.accent else CadenceTheme.colors.textSecondary,
                    iconSize = 22.dp,
                    onClick = onSaveClick
                )
            }
            OshoPlayCircleButton(
                isPlaying = isPlaying,
                isCurrent = isPlaying,
                onClick = onPlayClick,
                size = 40.dp
            )
        }
    }
}

/**
 * Zone 9: Split-Backdrop Portrait Discovery Card (`160.dp x 204.dp`) that displays 16:9 YouTube
 * art cleanly uncropped in its upper stage while fading seamlessly into an artwork-tinted bottom canvas.
 */
@Composable
fun CadenceExpandDiscoveryCard(
    label: String,
    subtitle: String,
    imageUrl: String?,
    sourceType: ContentSource,
    slug: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val palette = rememberDynamicArtworkColors(imageUrl)
    val baseColor = palette.first()
    val isLandscape = isLandscapeVideoMedia(sourceType, slug, imageUrl)
    val cardW = if (isLandscape) 216.dp else 160.dp
    Box(
        modifier = modifier
            .size(width = cardW, height = 204.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(baseColor, Color(0xFF101218))
                )
            )
            .border(0.75.dp, Color.White.copy(alpha = 0.09f), shape)
            .oshoPressClickable(pressedScale = 0.95f, onClick = onClick)
    ) {
        if (isLandscape) {
            // Exact 16:9 stage (216x121.5) so left/right guest names and numbers never crop
            DiscourseArtwork(
                imageUrl = imageUrl,
                sourceType = sourceType,
                fallbackTitle = label,
                contentScale = ContentScale.Crop,
                cornerRadius = 0,
                targetSizePx = 432,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(
                        Brush.verticalGradient(
                            0.45f to Color.Transparent,
                            0.85f to baseColor.copy(alpha = 0.55f),
                            1.0f to baseColor
                        )
                    )
            )
        } else {
            DiscourseArtwork(
                imageUrl = imageUrl,
                sourceType = sourceType,
                fallbackTitle = label,
                contentScale = ContentScale.Crop,
                cornerRadius = 0,
                targetSizePx = 320,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.35f to Color.Transparent,
                            0.85f to Color(0xD90A0B0E),
                            1.0f to Color(0xF20A0B0E)
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.74f),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
