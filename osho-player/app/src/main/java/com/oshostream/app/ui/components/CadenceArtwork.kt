package com.oshostream.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.ui.design.CadenceTheme

/**
 * Canonical artwork container with deterministic fallback, optional current indicator,
 * and opaque graphite stage when aspect ratios differ (no blur, glass, or glow).
 */
@Composable
fun CadenceArtwork(
    imageUrl: String?,
    sourceType: ContentSource,
    fallbackTitle: String?,
    modifier: Modifier = Modifier,
    shape: Shape = CadenceTheme.shapes.artwork,
    cornerRadius: Dp = CadenceTheme.shapes.artworkRadius,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    badgeText: String? = null,
    targetSizePx: Int = 280,
    showHairline: Boolean = true
) {
    val colors = CadenceTheme.colors
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surface1)
            .then(
                when {
                    isCurrent -> Modifier.border(1.25.dp, colors.accent, shape)
                    showHairline -> Modifier.border(0.75.dp, colors.divider, shape)
                    else -> Modifier
                }
            )
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        DiscourseArtwork(
            imageUrl = imageUrl,
            sourceType = sourceType,
            fallbackTitle = null,
            contentScale = ContentScale.Crop,
            cornerRadius = cornerRadius.value.toInt(),
            targetSizePx = targetSizePx,
            modifier = Modifier.fillMaxSize()
        )
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(colors.canvas.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center
            ) {
                AnimatedEqualizerBars(
                    isPlaying = isPlaying,
                    color = colors.accent
                )
            }
        } else if (!badgeText.isNullOrBlank()) {
            Surface(
                color = colors.canvas.copy(alpha = 0.86f),
                shape = CadenceTheme.shapes.control,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                Text(
                    text = badgeText,
                    style = CadenceTheme.typography.microLabel,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * Canonical circular channel or profile avatar with consistent hairline and monogram fallback.
 */
@Composable
fun CadencePersonAvatar(
    imageUrl: String?,
    name: String,
    modifier: Modifier = Modifier,
    sourceType: ContentSource = ContentSource.YOUTUBE_CHANNEL,
    targetSizePx: Int = 180
) {
    val colors = CadenceTheme.colors
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(colors.surface1)
            .border(0.75.dp, colors.divider, CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        DiscourseArtwork(
            imageUrl = imageUrl,
            sourceType = sourceType,
            fallbackTitle = name,
            contentScale = ContentScale.Crop,
            cornerRadius = 999,
            targetSizePx = targetSizePx,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Aspect-preserving opaque matte stage for cards whose container ratio differs from source media.
 */
@Composable
fun CadenceMediaAspectFrame(
    imageUrl: String?,
    sourceType: ContentSource,
    fallbackTitle: String?,
    isContainerLandscape: Boolean,
    modifier: Modifier = Modifier,
    slug: String = "",
    fitContent: Boolean = false,
    cornerRadius: Dp = CadenceTheme.shapes.artworkRadius,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    showHairline: Boolean = true
) {
    val colors = CadenceTheme.colors
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val contentIsLandscape = isLandscapeVideoMedia(sourceType, slug, imageUrl) && !imageUrl.isNullOrBlank()
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surface1)
            .then(
                when {
                    isCurrent -> Modifier.border(1.25.dp, colors.accent, shape)
                    showHairline -> Modifier.border(0.75.dp, colors.divider, shape)
                    else -> Modifier
                }
            )
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        when {
            fitContent -> {
                DiscourseArtwork(
                    imageUrl = imageUrl,
                    sourceType = sourceType,
                    fallbackTitle = fallbackTitle,
                    contentScale = ContentScale.Fit,
                    cornerRadius = 0,
                    targetSizePx = if (isContainerLandscape) 480 else 360,
                    modifier = Modifier.fillMaxSize()
                )
            }
            isContainerLandscape == contentIsLandscape -> {
                DiscourseArtwork(
                    imageUrl = imageUrl,
                    sourceType = sourceType,
                    fallbackTitle = fallbackTitle,
                    contentScale = ContentScale.Crop,
                    cornerRadius = 0,
                    targetSizePx = if (isContainerLandscape) 480 else 320,
                    modifier = Modifier.fillMaxSize()
                )
            }
            isContainerLandscape && !contentIsLandscape -> {
                DiscourseArtwork(
                    imageUrl = imageUrl,
                    sourceType = sourceType,
                    fallbackTitle = fallbackTitle,
                    contentScale = ContentScale.Crop,
                    cornerRadius = 8,
                    targetSizePx = 280,
                    modifier = Modifier
                        .fillMaxHeight(0.86f)
                        .aspectRatio(1f)
                        .border(0.75.dp, colors.divider, CadenceTheme.shapes.artwork)
                )
            }
            else -> {
                DiscourseArtwork(
                    imageUrl = imageUrl,
                    sourceType = sourceType,
                    fallbackTitle = fallbackTitle,
                    contentScale = ContentScale.Crop,
                    cornerRadius = 8,
                    targetSizePx = 360,
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .aspectRatio(16f / 9f)
                        .border(0.75.dp, colors.divider, CadenceTheme.shapes.artwork)
                )
            }
        }
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(colors.canvas.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center
            ) {
                AnimatedEqualizerBars(isPlaying = isPlaying, color = colors.accent)
            }
        }
    }
}
