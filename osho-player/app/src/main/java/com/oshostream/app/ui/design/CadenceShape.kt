package com.oshostream.app.ui.design

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Canonical shape families from Part 1: consistent across outer clip, image clip, border, and overlay.
 */
@Immutable
data class CadenceShapeScale(
    val controlRadius: Dp = 8.dp,
    val artworkRadius: Dp = 8.dp,
    val cardRadius: Dp = 12.dp,
    val collectionRadius: Dp = 16.dp,
    val sheetTopRadius: Dp = 24.dp,
    val hairlineStroke: Dp = 0.75.dp,
    val activeStroke: Dp = 1.25.dp,
    val control: Shape = RoundedCornerShape(8.dp),
    val artwork: Shape = RoundedCornerShape(8.dp),
    val card: Shape = RoundedCornerShape(12.dp),
    val collection: Shape = RoundedCornerShape(16.dp),
    val person: Shape = CircleShape,
    val pill: Shape = CircleShape,
    val sheetTop: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
)

val DefaultCadenceShapes = CadenceShapeScale()

val LocalCadenceShapes = staticCompositionLocalOf { DefaultCadenceShapes }
