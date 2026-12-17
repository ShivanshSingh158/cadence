package com.oshostream.app.ui.components

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.data.model.EpisodeHeatmapPoint
import com.oshostream.app.data.remote.StoryboardResolver
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.formatDuration
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private val sharedStoryboardOkHttp: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .dns(com.oshostream.app.data.remote.ResilientDns)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()
}

private val reusableHeatmapPath = Path()

/**
 * Draws YouTube's subtle Most-Replayed engagement curve directly above the seekbar baseline so
 * peak moments are visible at a glance without cluttering minimalist controls.
 */
fun DrawScope.drawYouTubeHeatmapSilhouette(
    markers: List<EpisodeHeatmapPoint>,
    durationMs: Long,
    baselineY: Float,
    maxCurveHeightPx: Float,
    activeFraction: Float
) {
    if (markers.size < 4 || durationMs <= 0L) return
    val w = size.width.coerceAtLeast(1f)
    reusableHeatmapPath.reset()
    reusableHeatmapPath.moveTo(0f, baselineY)
    var peakPt: EpisodeHeatmapPoint? = null
    for (idx in markers.indices) {
        val pt = markers[idx]
        if (peakPt == null || pt.intensity > peakPt.intensity) peakPt = pt
        val frac = (pt.startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        val x = w * frac
        val h = (pt.intensity.coerceIn(0.04f, 1f) * maxCurveHeightPx)
        val y = (baselineY - h).coerceAtLeast(0f)
        if (idx == 0) {
            reusableHeatmapPath.lineTo(x, baselineY)
            reusableHeatmapPath.lineTo(x, y)
        } else {
            val prevPt = markers[idx - 1]
            val prevFrac = (prevPt.startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            val prevX = w * prevFrac
            val prevY = (baselineY - prevPt.intensity.coerceIn(0.04f, 1f) * maxCurveHeightPx).coerceAtLeast(0f)
            val midX = (prevX + x) * 0.5f
            reusableHeatmapPath.cubicTo(midX, prevY, midX, y, x, y)
        }
    }
    reusableHeatmapPath.lineTo(w, baselineY)
    reusableHeatmapPath.close()
    drawPath(
        path = reusableHeatmapPath,
        color = Color.White.copy(alpha = 0.16f)
    )
    if (peakPt != null && peakPt.intensity >= 0.78f) {
        val peakFrac = (peakPt.startMs.toFloat() / durationMs.toFloat()).coerceIn(0.04f, 0.96f)
        val px = w * peakFrac
        val py = (baselineY - peakPt.intensity * maxCurveHeightPx).coerceAtLeast(2f)
        drawCircle(
            color = if (activeFraction >= peakFrac) Color.White else Color.White.copy(alpha = 0.65f),
            radius = 2.dp.toPx(),
            center = Offset(px, py)
        )
    }
}

/**
 * Floating scrub preview card rendering the cropped sprite tile from `playerStoryboardSpecRenderer`,
 * timestamp, chapter title, and "Most replayed" indicator when scrubbing over peak moments.
 */
@Composable
fun StoryboardScrubPreviewBox(
    visible: Boolean,
    storyboardSpec: String,
    positionMs: Long,
    durationMs: Long,
    chapterTitle: String?,
    heatMarkers: List<EpisodeHeatmapPoint>,
    modifier: Modifier = Modifier
) {
    val frame = remember(storyboardSpec, positionMs, durationMs) {
        if (storyboardSpec.isBlank() || durationMs <= 0L) null
        else StoryboardResolver.resolveFrameForSpec(storyboardSpec, positionMs, durationMs)
    }
    var sheetBitmap by remember(frame?.sheetUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(frame?.sheetUrl) {
        val url = frame?.sheetUrl
        sheetBitmap = if (url.isNullOrBlank()) null
        else StoryboardResolver.loadSheetBitmap(sharedStoryboardOkHttp, url)
    }
    val cachedImageBmp = remember(sheetBitmap) { sheetBitmap?.asImageBitmap() }
    val isMostReplayed = remember(heatMarkers, positionMs) {
        if (heatMarkers.isEmpty()) false
        else heatMarkers.any { pt ->
            pt.intensity >= 0.78f && kotlin.math.abs(pt.startMs - positionMs) <= 25_000L
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (frame != null && cachedImageBmp != null) {
                Surface(
                    color = Color.Black,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.32f)),
                    modifier = Modifier.size(width = 132.dp, height = 74.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))) {
                        val safeX = frame.srcX.coerceIn(0, (cachedImageBmp.width - 1).coerceAtLeast(0))
                        val safeY = frame.srcY.coerceIn(0, (cachedImageBmp.height - 1).coerceAtLeast(0))
                        val safeW = frame.tileWidth.coerceAtMost((cachedImageBmp.width - safeX).coerceAtLeast(1))
                        val safeH = frame.tileHeight.coerceAtMost((cachedImageBmp.height - safeY).coerceAtLeast(1))
                        drawImage(
                            image = cachedImageBmp,
                            srcOffset = IntOffset(safeX, safeY),
                            srcSize = IntSize(safeW, safeH),
                            dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
                        )
                    }
                }
            }

            Surface(
                color = OshoColors.SurfaceElevatedL2,
                shape = CircleShape,
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isMostReplayed) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(OshoColors.AccentGlow)
                        )
                        Text(
                            text = "Most replayed",
                            color = OshoColors.AccentGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = buildString {
                            append(formatDuration(positionMs))
                            if (!chapterTitle.isNullOrBlank()) {
                                append(" • ")
                                append(chapterTitle)
                            }
                        },
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = OshoTypography.tabular,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(if (chapterTitle.isNullOrBlank()) 64.dp else 180.dp)
                    )
                }
            }
        }
    }
}
