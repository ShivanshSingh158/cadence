package com.oshostream.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import android.content.res.Configuration
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import com.linc.audiowaveform.AudioWaveform
import com.oshostream.app.player.AutoEqRepository
import com.oshostream.app.player.TrimSilenceMode
import ir.mahozad.multiplatform.wavyslider.WaveDirection
import ir.mahozad.multiplatform.wavyslider.material3.WavySlider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.oshostream.app.data.local.BookmarkEntity
import com.oshostream.app.data.local.CustomPlaylistEntity
import com.oshostream.app.data.local.OshoGenreClassifier
import com.oshostream.app.data.local.OshoGenreTaxonomy
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.SyncedTranscript
import com.oshostream.app.data.model.extractDescriptionTimestamps
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.data.model.toEditorialSentenceCase
import com.oshostream.app.player.AudioEngineTelemetry
import com.oshostream.app.player.ClarityPreset
import com.oshostream.app.player.EqPresets
import com.oshostream.app.player.LoudnessMode
import com.oshostream.app.player.PlaybackTickState
import com.oshostream.app.player.PlayerUiState
import com.oshostream.app.player.QueueRepeatMode
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.LocalReducedMotion
import com.oshostream.app.ui.theme.*
import com.oshostream.app.ui.util.cleanEditorialTitle
import com.oshostream.app.ui.util.cleanEpisodeNotes
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatNonRepeatingSubtitle
import com.oshostream.app.ui.viewmodel.EpisodeAboutState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private val TITLE_SPLIT_REGEX = Regex("[\\s\\-–—|:]+")
private val CHANNEL_ART_BRUSHES = listOf(
    Brush.linearGradient(listOf(Color(0xFF115E59), Color(0xFF0B0C0C))),
    Brush.linearGradient(listOf(Color(0xFF143836), Color(0xFF0E1414))),
    Brush.linearGradient(listOf(Color(0xFF1B2E2D), Color(0xFF0B0C0C))),
    Brush.linearGradient(listOf(Color(0xFF282012), Color(0xFF0B0C0C)))
)
private val VIDEO_ART_BRUSH = Brush.linearGradient(listOf(Color(0xFF132625), Color(0xFF0B0C0C)))
private val OSHO_ART_BRUSH = Brush.linearGradient(listOf(GlacierOcean, GlacierAbyss))
private val OSHO_ART_VIGNETTE_BRUSH = Brush.radialGradient(
    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f))
)
private val OSHO_BORDER_STROKE_COLOR = Color.White.copy(alpha = 0.10f)

@Composable
fun DiscourseArtwork(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Int = 8,
    contentScale: ContentScale = ContentScale.Crop,
    sourceType: ContentSource = ContentSource.OSHO_WORLD,
    fallbackTitle: String? = null,
    targetSizePx: Int = 280
) {
    val normalizedInput = imageUrl?.trim()?.let { if (it.startsWith("//")) "https:$it" else it }
    val effectiveUrl = normalizedInput?.takeIf { it.isNotBlank() }
    val placeholderIcon = when (sourceType) {
        ContentSource.YOUTUBE_CHANNEL -> Icons.Default.Podcasts
        ContentSource.YOUTUBE_VIDEO, ContentSource.YOUTUBE_PLAYLIST -> Icons.AutoMirrored.Filled.MenuBook
        ContentSource.OSHO_WORLD -> Icons.Default.SelfImprovement
    }
    val initials = remember(fallbackTitle, sourceType) {
        if (fallbackTitle.isNullOrBlank()) ""
        else {
            val parts = fallbackTitle.trim()
                .split(TITLE_SPLIT_REGEX)
                .mapNotNull { seg -> seg.filter { ch -> ch.isLetterOrDigit() }.takeIf { it.isNotBlank() } }
            when {
                parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> ""
            }
        }
    }
    val bgBrush = when (sourceType) {
        ContentSource.YOUTUBE_CHANNEL -> CHANNEL_ART_BRUSHES[abs((fallbackTitle ?: "").hashCode()) % CHANNEL_ART_BRUSHES.size]
        ContentSource.YOUTUBE_VIDEO, ContentSource.YOUTUBE_PLAYLIST -> VIDEO_ART_BRUSH
        ContentSource.OSHO_WORLD -> OSHO_ART_BRUSH
    }
    val artShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius.dp) }
    BoxWithConstraints(
        modifier = modifier
            .clip(artShape)
            .background(bgBrush),
        contentAlignment = Alignment.Center
    ) {
        val boxWidth = this.maxWidth
        val showClothJacket = sourceType != ContentSource.OSHO_WORLD &&
            sourceType != ContentSource.YOUTUBE_CHANNEL &&
            !fallbackTitle.isNullOrBlank() &&
            boxWidth >= 72.dp
        if (showClothJacket) {
            val cleanTitle = cleanEditorialTitle(fallbackTitle.orEmpty())
            val parts = cleanTitle.split(" — ", " | ", " by ").map { it.trim() }.filter { it.isNotBlank() }
            val jacketTitle = parts.firstOrNull().orEmpty().ifBlank { cleanTitle }
            val jacketSub = parts.getOrNull(1)
            val spineHue = remember(jacketTitle) {
                listOf(
                    Color(0xFF1C2D33),
                    Color(0xFF282334),
                    Color(0xFF2B2620),
                    Color(0xFF1A2923)
                )[abs(jacketTitle.hashCode()) % 4]
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(spineHue, Color(0xFF111318), Color(0xFF0B0C10))
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .width(4.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                        .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 11.dp, end = 9.dp, top = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (sourceType == ContentSource.YOUTUBE_PLAYLIST) "BOOK" else "EDITION",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        maxLines = 1
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = jacketTitle,
                            color = GlacierWhite.copy(alpha = 0.94f),
                            fontSize = if (boxWidth >= 120.dp) 12.5.sp else 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = if (boxWidth >= 120.dp) 15.5.sp else 13.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!jacketSub.isNullOrBlank() && boxWidth >= 110.dp) {
                            Text(
                                text = jacketSub,
                                color = GlacierIce,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(1.5.dp)
                            .background(CadenceTheme.colors.accent.copy(alpha = 0.65f))
                    )
                }
            }
        } else if (initials.isNotBlank()) {
            Text(
                text = initials,
                color = GlacierWhite.copy(alpha = 0.90f),
                fontSize = if (boxWidth >= 72.dp) 18.sp else 13.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
        } else {
            Icon(
                imageVector = placeholderIcon,
                contentDescription = null,
                tint = GlacierIce.copy(alpha = 0.78f),
                modifier = Modifier.fillMaxSize(0.40f)
            )
        }
        if (effectiveUrl != null) {
            val ctx = LocalContext.current
            val request = remember(effectiveUrl, targetSizePx) {
                ImageRequest.Builder(ctx)
                    .data(effectiveUrl)
                    .size(targetSizePx)
                    .precision(Precision.INEXACT)
                    .memoryCacheKey("${effectiveUrl}_$targetSizePx")
                    .diskCacheKey(effectiveUrl)
                    .apply {
                        if (targetSizePx > 280) {
                            placeholderMemoryCacheKey("${effectiveUrl}_280")
                        }
                    }
                    .crossfade(if (targetSizePx > 360) 80 else 0)
                    .build()
            }
            val isLetterboxed4x3 = remember(effectiveUrl) {
                val lower = effectiveUrl.lowercase()
                lower.contains("/hqdefault.") || lower.contains("/sddefault.")
            }
            AsyncImage(
                model = request,
                contentDescription = fallbackTitle,
                contentScale = contentScale,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        when {
                            // Slight zoom trims baked-in white/red scanner borders on OshoWorld covers.
                            sourceType == ContentSource.OSHO_WORLD && contentScale == ContentScale.Crop -> {
                                Modifier.graphicsLayer {
                                    scaleX = 1.10f
                                    scaleY = 1.10f
                                }
                            }
                            isLetterboxed4x3 && contentScale == ContentScale.Crop -> {
                                Modifier.graphicsLayer {
                                    scaleX = 1.07f
                                    scaleY = 1.07f
                                }
                            }
                            else -> Modifier
                        }
                    )
            )
            if (sourceType == ContentSource.OSHO_WORLD && contentScale == ContentScale.Crop) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(OSHO_ART_VIGNETTE_BRUSH)
                )
            }
            if (cornerRadius > 0) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(
                            width = 0.75.dp,
                            color = OSHO_BORDER_STROKE_COLOR,
                            shape = artShape
                        )
                )
            }
        }
    }
}

/**
 * Solid Matte Floating Mini-Player:
 * - Rubber-band vertical drag-up to expand and horizontal swipe left/right to skip Next / Previous talk
 * - Press-to-scale spring feedback + smooth directional track transitions
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiniPlayerBar(
    state: PlayerUiState,
    onTogglePlay: () -> Unit,
    onRetryPlayback: () -> Unit = onTogglePlay,
    onClearError: () -> Unit = {},
    onSkipBack: () -> Unit = {},
    onQuickBookmark: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSwipeSelectTrack: ((DiscourseEpisode) -> Unit)? = null,
    onExpand: () -> Unit,
    onOpenOutputSwitcher: () -> Unit = {},
    modifier: Modifier = Modifier,
    allowVideoSurface: Boolean = true,
    largerVideoPreview: Boolean = false,
    playbackTicks: StateFlow<PlaybackTickState> = remember { MutableStateFlow(PlaybackTickState()) }
) {
    val ep = state.currentEpisode ?: return

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val expandThresholdPx = with(density) { 48.dp.toPx() }
    val verticalStartDeadzonePx = with(density) { 14.dp.toPx() }
    val dragOffsetY = remember { Animatable(0f) }

    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val motion = CadenceTheme.motion
    val pressScale by animateFloatAsState(
        targetValue = if (!reducedMotion && isPressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else motion.pressMs, easing = OshoMotion.CrispEase),
        label = "mini_press_scale"
    )
    val playBtnInteraction = remember { MutableInteractionSource() }
    val playBtnPressed by playBtnInteraction.collectIsPressedAsState()
    val playBtnScale by animateFloatAsState(
        targetValue = if (!reducedMotion && playBtnPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else motion.pressMs, easing = OshoMotion.CrispEase),
        label = "mini_play_scale"
    )

    val cardShape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 6.dp)
            .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(cardShape)
            .border(0.8.dp, OshoColors.DividerHairline, cardShape)
            .background(OshoColors.SurfaceCardL1)
            .clickable(interactionSource = interactionSource, indication = null) {
                if (!state.errorMessage.isNullOrBlank()) onRetryPlayback() else onExpand()
            }
            .pointerInput(ep.slug, reducedMotion) {
                var verticalAccum = 0f
                var verticalLocked = false
                detectVerticalDragGestures(
                    onDragStart = {
                        verticalAccum = 0f
                        verticalLocked = false
                    },
                    onVerticalDrag = { change, dragAmount ->
                        verticalAccum += dragAmount
                        if (!verticalLocked && kotlin.math.abs(verticalAccum) < verticalStartDeadzonePx) {
                            return@detectVerticalDragGestures
                        }
                        if (dragAmount < 0f || dragOffsetY.value < 0f) {
                            verticalLocked = true
                            change.consume()
                            scope.launch {
                                val nextY = (dragOffsetY.value + dragAmount * 0.7f)
                                    .coerceIn(-expandThresholdPx * 1.35f, 0f)
                                dragOffsetY.snapTo(nextY)
                            }
                        }
                    },
                    onDragEnd = {
                        scope.launch {
                            val pulledUp = dragOffsetY.value <= -expandThresholdPx
                            dragOffsetY.animateTo(
                                0f,
                                if (reducedMotion) tween(0) else OshoMotion.DetentSpring
                            )
                            if (pulledUp) onExpand()
                        }
                    },
                    onDragCancel = {
                        scope.launch { dragOffsetY.snapTo(0f) }
                    }
                )
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) {
                            if (!state.errorMessage.isNullOrBlank()) {
                                onRetryPlayback()
                            } else {
                                onExpand()
                            }
                        }
                        .padding(start = 8.dp, top = 7.dp, bottom = 7.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.isVideoMode && state.hasVideoStreams && allowVideoSurface) {
                        val miniW = if (largerVideoPreview) 92.dp else 64.dp
                        val miniH = if (largerVideoPreview) 52.dp else 36.dp
                        Box(
                            modifier = Modifier
                                .size(width = miniW, height = miniH)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black)
                        ) {
                            OshoVideoTextureBox(
                                zoomFill = true,
                                isPlaying = state.isPlaying,
                                isVideoActive = true,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        OshoSmartFrame(
                            imageUrl = ep.imageUrl,
                            sourceType = ep.sourceType,
                            fallbackTitle = ep.seriesTitle.ifBlank { ep.title },
                            cornerRadius = 6.dp,
                            targetSizePx = 144,
                            modifier = Modifier
                                .size(44.dp)
                                .oshoSharedElement("mini_art_${ep.slug}")
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f).clipToBounds()) {
                        Text(
                            text = cleanEditorialTitle(ep.title),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        val errMsg = state.errorMessage?.takeIf { it.isNotBlank() }
                        if (errMsg != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = OshoColors.DestructiveCoral,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "$errMsg • Tap retry",
                                    color = OshoColors.DestructiveCoral,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            MiniPlayerStatusSubtitle(
                                seriesTitle = formatNonRepeatingSubtitle(
                                    title = ep.title,
                                    seriesTitle = ep.seriesTitle,
                                    fallbackCreator = "Speaker"
                                ),
                                playbackSourceLabel = state.playbackSourceLabel,
                                activeRouteKey = state.activeRouteKey,
                                nextUpTitle = state.queue.dropWhile { it.slug != ep.slug }.drop(1).firstOrNull()?.title
                                    ?: state.recommendedQueue.firstOrNull()?.title,
                                sleepAtEndOfEpisode = state.sleepAtEndOfEpisode,
                                sleepAtEndOfChapter = state.sleepAtEndOfChapter,
                                playbackTicks = playbackTicks
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            scaleX = playBtnScale
                            scaleY = playBtnScale
                        }
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription = when {
                                state.isBuffering -> "Buffering ${ep.title}"
                                state.isPlaying -> "Pause ${ep.title}"
                                else -> "Play ${ep.title}"
                            }
                        }
                        .clip(CircleShape)
                        .clickable(interactionSource = playBtnInteraction, indication = null) {
                            onTogglePlay()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        OshoPlayPauseMorphIcon(
                            isPlaying = state.isPlaying,
                            color = Color.White,
                            size = 26.dp
                        )
                    }
                }
            }

            MiniPlayerProgressStrip(
                playbackTicks = playbackTicks,
                fallbackPosMs = state.positionMs,
                fallbackDurMs = state.durationMs
            )
        }
    }
}

@Composable
private fun MiniPlayerStatusSubtitle(
    seriesTitle: String,
    playbackSourceLabel: String,
    activeRouteKey: String = "speaker",
    nextUpTitle: String? = null,
    sleepAtEndOfEpisode: Boolean,
    sleepAtEndOfChapter: Boolean = false,
    playbackTicks: StateFlow<PlaybackTickState>
) {
    val ticks by playbackTicks.collectAsStateWithLifecycle()
    val dur = ticks.durationMs
    val remaining = if (dur > 0L) (dur - ticks.positionMs) else Long.MAX_VALUE
    val showNextPeek = !nextUpTitle.isNullOrBlank() && remaining in 1L..30_000L
    val routeIcon = when (activeRouteKey) {
        "car_bt" -> Icons.Default.BluetoothAudio
        "headphones" -> Icons.Default.Headphones
        else -> null
    }
    val statusTag = when {
        ticks.sleepTimerRemainingMs != null -> " • ⏱ ${formatDuration(ticks.sleepTimerRemainingMs!!)}"
        sleepAtEndOfChapter -> " • ⏱ End of Ch"
        sleepAtEndOfEpisode -> " • ⏱ End"
        playbackSourceLabel == "OFFLINE" -> " • Offline"
        playbackSourceLabel == "MASTERED" -> " • Mastered"
        else -> ""
    }
    val displayText = if (showNextPeek) {
        "Up next: ${cleanEditorialTitle(nextUpTitle!!)}"
    } else {
        "$seriesTitle$statusTag"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (routeIcon != null && !showNextPeek) {
            Icon(
                imageVector = routeIcon,
                contentDescription = activeRouteKey,
                tint = GlacierSky,
                modifier = Modifier.size(11.dp)
            )
        }
        Text(
            text = displayText,
            color = if (showNextPeek) GlacierSky else Color.White.copy(alpha = 0.74f),
            fontSize = 11.5.sp,
            fontWeight = if (showNextPeek) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniPlayerProgressStrip(
    playbackTicks: StateFlow<PlaybackTickState>,
    fallbackPosMs: Long,
    fallbackDurMs: Long
) {
    val ticks by playbackTicks.collectAsStateWithLifecycle()
    val dur = if (ticks.durationMs > 0L) ticks.durationMs else fallbackDurMs
    val pos = if (ticks.positionMs > 0L) ticks.positionMs else fallbackPosMs
    val progress = if (dur > 0L) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(Color.White.copy(alpha = 0.16f))
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = progress
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                }
                .background(Color.White.copy(alpha = 0.94f))
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingSheet(
    state: PlayerUiState,
    bookmarks: List<BookmarkEntity>,
    transcript: SyncedTranscript?,
    isLoadingTranscript: Boolean,
    episodeAbout: EpisodeAboutState? = null,
    isCreatorFollowedOrSaved: Boolean = false,
    isDownloaded: Boolean,
    downloadProgress: Float?,
    customPlaylists: List<CustomPlaylistEntity> = emptyList(),
    existingPlaylistIdsForCurrentEpisode: Set<String> = emptySet(),
    onAddToPlaylist: (String, DiscourseEpisode) -> Unit = { _, _ -> },
    onCreatePlaylistWithEpisode: (String, DiscourseEpisode) -> Unit = { _, _ -> },
    onSetCustomEq: (String, List<Float>) -> Unit = { _, _ -> },
    onApplyAutoEqProfile: (String, List<Float>) -> Unit = { _, _ -> },
    onSetTrimSilenceMode: (TrimSilenceMode) -> Unit = {},
    onUndoSponsorSkip: () -> Unit = {},
    onDismissSponsorSkip: () -> Unit = {},
    onGenerateAiTranscript: () -> Unit = {},
    onSaveOfflineVideo: () -> Unit = {},
    waveformScrubberEnabled: Boolean = true,
    videoSubtitlesEnabled: Boolean = false,
    subtitleTextSizeSp: Float = 15f,
    largerMiniPlayerVideo: Boolean = false,
    pipEnabled: Boolean = true,
    onToggleVideoSubtitles: () -> Unit = {},
    onSetLargerMiniPlayerVideo: (Boolean) -> Unit = {},
    onSetPipEnabled: (Boolean) -> Unit = {},
    onSetLoudnessMode: (LoudnessMode) -> Unit = {},
    onSetLoopPointA: () -> Unit = {},
    onSetLoopPointB: () -> Unit = {},
    onClearABLoop: () -> Unit = {},
    onOpenOutputSwitcher: () -> Unit = {},
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onRetryPlayback: () -> Unit = onTogglePlay,
    onClearError: () -> Unit = {},
    onSeek: (Long) -> Unit,
    onScrubPreviewSeek: (Long) -> Unit = {},
    onWarmChapters: () -> Unit = {},
    onSkipBack: () -> Unit,
    onSkipForward: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onChangeSpeed: (Float) -> Unit,
    onSetSleepMinutes: (Int?) -> Unit,
    onSetSleepEndOfEpisode: (Boolean) -> Unit,
    onSetSleepEndOfChapter: () -> Unit = {},
    onSelectClarityPreset: (ClarityPreset) -> Unit,
    onSelectAudioTrack: (String) -> Unit = {},
    onSetVideoMode: (Boolean) -> Unit = {},
    onSetVideoQualityCap: (Int) -> Unit = {},
    isInPipMode: Boolean = false,
    onEnterPip: () -> Unit = {},
    onToggleFullscreen: () -> Unit = {},
    onExitFullscreen: () -> Unit = {},
    onToggleSkipSilence: () -> Unit,
    onToggleCenteredMono: () -> Unit,
    onAddBookmark: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onShareQuote: (quote: String, episodeTitle: String, seriesTitle: String) -> Unit,
    onShareEpisodeLink: () -> Unit = {},
    onShareEpisode: (DiscourseEpisode) -> Unit = {},
    onToggleDownload: () -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (String) -> Unit,
    onPlayQueueItem: (DiscourseEpisode) -> Unit,
    onPlayRecommendedQueueItem: (DiscourseEpisode) -> Unit = onPlayQueueItem,
    onPromoteRecommendedToQueue: (DiscourseEpisode) -> Unit = {},
    onDismissRecommendedFromQueue: (DiscourseEpisode) -> Unit = {},
    onRefreshRecommendedQueue: (String) -> Unit = {},
    onShuffleQueue: () -> Unit = {},
    onToggleRepeatMode: () -> Unit = {},
    onToggleAutoPlayRecommended: () -> Unit = {},
    onReverseQueue: () -> Unit = {},
    onClearQueue: () -> Unit = {},
    onSortQueueUpcoming: (String) -> Unit = {},
    onSeedRadioFromEpisode: (DiscourseEpisode) -> Unit = {},
    onNotInterestedEpisode: (DiscourseEpisode) -> Unit = {},
    onEnterFocusMode: () -> Unit,
    onRequestTranscript: () -> Unit,
    onRequestAbout: () -> Unit = {},
    onToggleFollowOrSaveCreator: () -> Unit = {},
    onOpenCreatorSeries: (String) -> Unit = {},
    onCalibrateTranscriptLine: (Int) -> Unit,
    playbackTicks: StateFlow<PlaybackTickState> = remember { MutableStateFlow(PlaybackTickState()) },
    dspTelemetry: StateFlow<AudioEngineTelemetry> = remember { MutableStateFlow(AudioEngineTelemetry()) },
    onRefreshDspTelemetry: () -> Unit = {},
    onHoldSpeedActive: (Boolean) -> Unit = {},
    onExploreGenreOrEntity: (String, Boolean) -> Unit = { _, _ -> },
    shakeSleepEnabled: Boolean = true,
    sleepChimeEnabled: Boolean = true,
    onToggleShakeSleep: (Boolean) -> Unit = {},
    onToggleSleepChime: (Boolean) -> Unit = {},
    transcriptError: String? = null,
    openTranscriptRequestTick: Int = 0,
    openTranscriptTargetSlug: String = "",
    onAddBookmarkAt: (String, DiscourseEpisode?, Long?) -> Unit = { note, _, _ -> onAddBookmark(note) }
) {
    val ep = state.currentEpisode ?: return

    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showClarityDialog by remember { mutableStateOf(false) }
    var showAudioTrackDialog by remember { mutableStateOf(false) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var bookmarkDraftTarget by remember { mutableStateOf<Pair<DiscourseEpisode, Long>?>(null) }
    var showCaptionsSheet by remember(ep.slug) {
        mutableStateOf(openTranscriptRequestTick > 0 && openTranscriptTargetSlug == ep.slug)
    }
    LaunchedEffect(openTranscriptRequestTick, openTranscriptTargetSlug, ep.slug) {
        if (openTranscriptRequestTick > 0 && openTranscriptTargetSlug == ep.slug) {
            showCaptionsSheet = true
            onRequestTranscript()
        }
    }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showChaptersDialog by remember { mutableStateOf(false) }
    var showStopDownloadDialog by remember { mutableStateOf(false) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }
    var showLoopControls by remember { mutableStateOf(false) }
    var showVideoQualitySheet by remember { mutableStateOf(false) }
    var showVideoSettingsSheet by remember { mutableStateOf(false) }
    var showPlayerOptionsSheet by remember { mutableStateOf(false) }
    var expandAboutEpisode by remember(ep.slug) { mutableStateOf(false) }
    var expandAboutCreator by remember(ep.slug) { mutableStateOf(false) }

    LaunchedEffect(ep.slug) {
        onRequestTranscript()
        onRequestAbout()
    }

    val isEpOsho = ep.sourceType == ContentSource.OSHO_WORLD &&
        !ep.slug.startsWith("yt") &&
        !ep.seriesSlug.startsWith("yt") &&
        !ep.audioUrl.startsWith("ytv:")
    val matchingTranscript = transcript?.takeIf { it.episodeSlug == ep.slug && it.lines.isNotEmpty() }
    val hasTextContent = matchingTranscript != null
    val isSpotifyVideoMode = state.isVideoMode && state.hasVideoStreams
    val activeStageMode = if (isSpotifyVideoMode) "video" else "art"

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableFloatStateOf(0f) }

    val reducedMotion = LocalReducedMotion.current
    val effectiveArt = ep.imageUrl?.takeIf { it.isNotBlank() }
    val paletteColors = rememberDynamicArtworkColors(effectiveArt)
    val topBg by animateColorAsState(paletteColors[0], animationSpec = tween(if (reducedMotion) 0 else 420), label = "topBg")

    val artScale by animateFloatAsState(
        targetValue = if (reducedMotion || state.isPlaying) 1f else 0.98f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else CadenceTheme.motion.stateMs, easing = OshoMotion.CrispEase),
        label = "art_playing_scale"
    )

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val sheetDragY = remember { Animatable(0f) }
    val listState = rememberLazyListState()

    val dragProgress = (sheetDragY.value / (dismissThresholdPx * 2.2f)).coerceIn(0f, 1f)
    val dragScale = 1f - (dragProgress * 0.04f)
    val dragCornerDp = (dragProgress * 28f).dp
    val sheetPullConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f &&
                    listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                ) {
                    scope.launch {
                        sheetDragY.snapTo((sheetDragY.value + available.y).coerceAtLeast(0f))
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (sheetDragY.value > 0f && available.y < 0f) {
                    val newY = (sheetDragY.value + available.y).coerceAtLeast(0f)
                    val delta = sheetDragY.value - newY
                    scope.launch { sheetDragY.snapTo(newY) }
                    return Offset(0f, -delta)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (sheetDragY.value > dismissThresholdPx || (sheetDragY.value > dismissThresholdPx * 0.65f && available.y > 1600f)) {
                    onDismiss()
                } else if (sheetDragY.value > 0f) {
                    sheetDragY.animateTo(0f, OshoMotion.DetentSpring)
                }
                return Velocity.Zero
            }
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscapeVideo = isInPipMode ||
        (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE && state.isVideoMode && state.hasVideoStreams)

    if (isLandscapeVideo) {
        FullscreenLandscapeVideoOverlay(
            state = state,
            transcript = matchingTranscript,
            isInPipMode = isInPipMode,
            playbackTicks = playbackTicks,
            onTogglePlay = onTogglePlay,
            onSeek = onSeek,
            onSkipBack = onSkipBack,
            onSkipForward = onSkipForward,
            onExitFullscreen = onExitFullscreen,
            onSwitchToAudio = {
                onSetVideoMode(false)
                onExitFullscreen()
            },
            onOpenQualitySheet = { showVideoQualitySheet = true },
            onEnterPip = onEnterPip,
            subtitlesEnabled = videoSubtitlesEnabled,
            subtitleTextSizeSp = subtitleTextSizeSp,
            isPipEligible = pipEnabled && state.isPlaying,
            onToggleSubtitles = {
                onToggleVideoSubtitles()
                if (!videoSubtitlesEnabled) onRequestTranscript()
            }
        )

    if (showVideoSettingsSheet) {
        VideoSettingsBottomSheet(
            subtitlesEnabled = videoSubtitlesEnabled,
            hasCaptions = hasTextContent,
            activeResolutionHeight = state.activeVideoResolutionHeight,
            selectedCapHeight = state.selectedVideoMaxHeight,
            largerMiniPlayerVideo = largerMiniPlayerVideo,
            pipEnabled = pipEnabled,
            onToggleSubtitles = {
                onToggleVideoSubtitles()
                if (!videoSubtitlesEnabled) onRequestTranscript()
            },
            onOpenQuality = {
                showVideoSettingsSheet = false
                showVideoQualitySheet = true
            },
            onToggleLargerMiniVideo = onSetLargerMiniPlayerVideo,
            onTogglePip = onSetPipEnabled,
            onDismiss = { showVideoSettingsSheet = false }
        )
    }

    if (showVideoQualitySheet) {
            VideoQualityBottomSheet(
                availableTracks = state.availableVideoTracks,
                selectedCapHeight = state.selectedVideoMaxHeight,
                activeHeight = state.activeVideoResolutionHeight,
                onSelectCap = onSetVideoQualityCap,
                onDismiss = { showVideoQualitySheet = false }
            )
        }
        return
    }

    Surface(
        color = AppBlackBase,
        shape = RoundedCornerShape(topStart = dragCornerDp, topEnd = dragCornerDp),
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, sheetDragY.value.roundToInt()) }
            .nestedScroll(sheetPullConnection)
            .graphicsLayer {
                scaleX = dragScale
                scaleY = dragScale
                alpha = 1f - (dragProgress * 0.14f)
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            lerp(CadenceTheme.colors.canvas, topBg, 0.14f),
                            CadenceTheme.colors.canvas,
                            CadenceTheme.colors.canvas
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Swipe-down Drag Handle + Unified Quiet 3-Slot Header Bar + Segmented Stage Switcher
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { _, dragAmount ->
                                    scope.launch {
                                        sheetDragY.snapTo((sheetDragY.value + dragAmount).coerceAtLeast(0f))
                                    }
                                },
                                onDragEnd = {
                                    scope.launch {
                                        if (sheetDragY.value > dismissThresholdPx) {
                                            onDismiss()
                                        } else {
                                            sheetDragY.animateTo(0f, OshoMotion.DetentSpring)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { sheetDragY.animateTo(0f) }
                                }
                            )
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp, bottom = 4.dp)
                            .width(36.dp)
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = (0.28f + dragProgress * 0.25f).coerceAtMost(0.6f)))
                    )
                    val headerSeriesSlug = episodeAbout?.creatorSeriesSlug?.takeIf { it.isNotBlank() } ?: ep.seriesSlug
                    val modeItems = buildList {
                        add("art" to "Audio")
                        if (state.hasVideoStreams) add("video" to "Video")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CadenceIconButton(
                            icon = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Collapse player",
                            onClick = onDismiss
                        )
                        Text(
                            text = cleanEditorialTitle(ep.seriesTitle.ifBlank { ep.title }),
                            style = CadenceTheme.typography.metadata,
                            color = CadenceTheme.colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(horizontal = 8.dp)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(CadenceTheme.shapes.control)
                                .clickable(enabled = headerSeriesSlug.isNotBlank()) {
                                    onOpenCreatorSeries(headerSeriesSlug)
                                }
                                .padding(horizontal = 10.dp, vertical = 14.dp)
                        )
                        Box(contentAlignment = Alignment.Center) {
                            if (downloadProgress != null) {
                                CircularProgressIndicator(
                                    progress = { downloadProgress.coerceIn(0.08f, 1f) },
                                    modifier = Modifier.size(30.dp),
                                    color = CadenceTheme.colors.textPrimary,
                                    trackColor = CadenceTheme.colors.textPrimary.copy(alpha = 0.16f),
                                    strokeWidth = 2.dp
                                )
                            }
                            CadenceOverflowButton(
                                itemTitle = cleanEditorialTitle(ep.title),
                                onClick = { showPlayerOptionsSheet = true }
                            )
                        }
                    }
                    if (modeItems.size > 1) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            OshoSegmentedPillSwitch(
                                items = modeItems,
                                selectedKey = activeStageMode,
                                onSelect = { modeKey ->
                                    when (modeKey) {
                                        "art" -> if (state.isVideoMode) onSetVideoMode(false)
                                        "video" -> if (!state.isVideoMode) onSetVideoMode(true)
                                    }
                                }
                            )
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = if (isSpotifyVideoMode) 0.dp else 4.dp, bottom = 14.dp)
                ) {
                    // Primary Player Stage sized (~98.5% height) for spacious art, zero cut-off About card, and clean scroll reveal
                    item(key = "player_stage") {
                        // Swipeable Queue Artwork Carousel framed proportionally
                        val pagerQueue = remember(state.queue, state.recommendedQueue, state.autoPlayRecommended, ep.slug) {
                            val curIdx = state.queue.indexOfFirst { it.slug == ep.slug }
                            val head = if (curIdx >= 0) state.queue.take(curIdx + 1) else listOf(ep)
                            val manualTail = if (curIdx >= 0) state.queue.drop(curIdx + 1) else state.queue.filter { it.slug != ep.slug }
                            val seen = HashSet<String>().apply {
                                head.forEach { add(it.slug) }
                                manualTail.forEach { add(it.slug) }
                            }
                            val recs = if (state.autoPlayRecommended) {
                                state.recommendedQueue.filter { seen.add(it.slug) }
                            } else emptyList()
                            (head + manualTail + recs).take(15)
                        }
                        val activeQueueIndex = pagerQueue.indexOfFirst { it.slug == ep.slug }.coerceAtLeast(0)
                        val artPagerState = rememberPagerState(
                            initialPage = activeQueueIndex,
                            pageCount = { pagerQueue.size }
                        )
                        val latestQueue by rememberUpdatedState(pagerQueue)
                        val latestQueueIdx by rememberUpdatedState(activeQueueIndex)
                        val latestOnPlayQueueItem by rememberUpdatedState(onPlayQueueItem)
                        var isProgrammaticScroll by remember { mutableStateOf(false) }
                        var sawUserDrag by remember { mutableStateOf(false) }
                        LaunchedEffect(ep.slug, activeQueueIndex, pagerQueue.size) {
                            if (activeQueueIndex in pagerQueue.indices && artPagerState.currentPage != activeQueueIndex) {
                                try {
                                    isProgrammaticScroll = true
                                    sawUserDrag = false
                                    if (kotlin.math.abs(artPagerState.currentPage - activeQueueIndex) > 1) {
                                        artPagerState.scrollToPage(activeQueueIndex)
                                    } else {
                                        artPagerState.animateScrollToPage(activeQueueIndex)
                                    }
                                } finally {
                                    isProgrammaticScroll = false
                                }
                            }
                        }
                        LaunchedEffect(artPagerState) {
                            snapshotFlow {
                                Triple(artPagerState.settledPage, artPagerState.isScrollInProgress, isProgrammaticScroll)
                            }.collect { (settled, scrolling, programmatic) ->
                                if (scrolling && !programmatic) {
                                    sawUserDrag = true
                                } else if (!scrolling && !programmatic && sawUserDrag) {
                                    sawUserDrag = false
                                    val q = latestQueue
                                    if (settled != latestQueueIdx && settled in q.indices) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        latestOnPlayQueueItem(q[settled])
                                    }
                                }
                            }
                        }

                        val artworkCarousel: @Composable () -> Unit = {
                            val swapMs = if (reducedMotion) 0 else CadenceTheme.motion.tabSwitchMs
                            AnimatedContent(
                                targetState = activeStageMode,
                                transitionSpec = {
                                    fadeIn(tween(swapMs, easing = OshoMotion.CrispEase)) togetherWith
                                        fadeOut(tween(swapMs, easing = OshoMotion.ExitEase))
                                },
                                label = "audio_video_stage"
                            ) { stageMode ->
                            if (stageMode == "video") {
                                val captionLine = if (videoSubtitlesEnabled && matchingTranscript != null) {
                                    val liveTicks by playbackTicks.collectAsStateWithLifecycle()
                                    val pos = if (liveTicks.positionMs > 0L) liveTicks.positionMs else state.positionMs
                                    remember(pos, matchingTranscript) {
                                        resolveSingleLineLiveCaption(matchingTranscript.lines, pos, maxChars = 34)
                                    }
                                } else null
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PortraitVideoCardOverlay(
                                        state = state,
                                        onTogglePlay = onTogglePlay,
                                        onSkipBack = onSkipBack,
                                        onSkipForward = onSkipForward,
                                        onToggleFullscreen = onToggleFullscreen,
                                        onEnterPip = onEnterPip,
                                        onOpenQualitySheet = { showVideoQualitySheet = true },
                                        cornerRadius = 0.dp,
                                        subtitlesEnabled = videoSubtitlesEnabled,
                                        activeCaptionLine = captionLine,
                                        subtitleTextSizeSp = subtitleTextSizeSp,
                                        onToggleSubtitles = {
                                            onToggleVideoSubtitles()
                                            if (!videoSubtitlesEnabled) onRequestTranscript()
                                        },
                                        onOpenVideoSettings = { showVideoSettingsSheet = true },
                                        onHoldSpeedActive = onHoldSpeedActive
                                    )
                                }
                            } else {
                            val audioLiveCaption = if (videoSubtitlesEnabled && matchingTranscript != null) {
                                val liveTicks by playbackTicks.collectAsStateWithLifecycle()
                                val pos = if (liveTicks.positionMs > 0L) liveTicks.positionMs else state.positionMs
                                remember(pos, matchingTranscript) {
                                    resolveSingleLineLiveCaption(matchingTranscript.lines, pos, maxChars = 34)
                                }
                            } else null
                            BoxWithConstraints(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                val boxMaxWidth = maxWidth
                                val squareSize = (minOf(boxMaxWidth, maxHeight) * 0.90f).coerceAtLeast(160.dp)
                                HorizontalPager(
                                    state = artPagerState,
                                    beyondViewportPageCount = 1,
                                    userScrollEnabled = pagerQueue.size > 1,
                                    flingBehavior = PagerDefaults.flingBehavior(
                                        state = artPagerState,
                                        snapPositionalThreshold = 0.42f
                                    ),
                                    pageSpacing = 14.dp,
                                    contentPadding = PaddingValues(horizontal = if (pagerQueue.size > 1) 10.dp else 0.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) { page ->
                                    val episode = pagerQueue[page]
                                    val pageOffset = kotlin.math.abs(
                                        (artPagerState.currentPage - page) + artPagerState.currentPageOffsetFraction
                                    ).coerceIn(0f, 1f)
                                    val pagerScale = 1f - (0.09f * pageOffset)
                                    val pageAlpha = 1f - (0.38f * pageOffset)
                                    val isCurrentArtPage = page == activeQueueIndex
                                    val playScaleFactor = if (isCurrentArtPage) artScale else 0.94f
                                    val isOshoTalk = episode.sourceType == ContentSource.OSHO_WORLD &&
                                        !episode.slug.startsWith("yt") &&
                                        !episode.seriesSlug.startsWith("yt") &&
                                        !episode.audioUrl.startsWith("ytv:")

                                    // Default YouTube videos/channels with landscape thumbs to 16:9 until image intrinsic ratio confirms square vs widescreen;
                                    // Always keep Osho discourses cleanly 1:1 full square.
                                    var detectedAspect by remember(episode.slug, episode.imageUrl) {
                                        mutableStateOf<Float?>(null)
                                    }
                                    val targetAspect = if (isOshoTalk) {
                                        1f
                                    } else {
                                        val loadedRatio = detectedAspect
                                        when {
                                            loadedRatio != null && loadedRatio > 1.28f -> 16f / 9f
                                            loadedRatio != null -> 1f
                                            episode.sourceType == ContentSource.YOUTUBE_VIDEO ||
                                                episode.slug.startsWith("ytv:") ||
                                                episode.audioUrl.startsWith("ytv:") -> 16f / 9f
                                            else -> 1f
                                        }
                                    }
                                    val animatedAspect by animateFloatAsState(
                                        targetValue = targetAspect,
                                        animationSpec = tween(180),
                                        label = "art_aspect_ratio"
                                    )
                                    val isWideCard = animatedAspect > 1.25f
                                    val wideWidth = (boxMaxWidth * 0.98f).coerceAtMost(maxHeight * (16f / 9f) * 0.94f)
                                    val cardModifier = if (isWideCard) {
                                        Modifier
                                            .width(wideWidth)
                                            .aspectRatio(animatedAspect)
                                    } else {
                                        Modifier.size(squareSize)
                                    }
                                    val artShape = RoundedCornerShape(16.dp)

                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = artShape,
                                            color = OshoColors.SurfaceCardL1,
                                            shadowElevation = 14.dp,
                                            border = androidx.compose.foundation.BorderStroke(
                                                0.8.dp,
                                                OshoColors.TopSpecularRim
                                            ),
                                            modifier = cardModifier
                                                .then(
                                                    if (isCurrentArtPage) Modifier.oshoSharedElement("mini_art_${episode.slug}")
                                                    else Modifier
                                                )
                                                .graphicsLayer {
                                                    val combined = pagerScale * playScaleFactor
                                                    scaleX = combined
                                                    scaleY = combined
                                                    alpha = pageAlpha
                                                }
                                        ) {
                                            if (isOshoTalk) {
                                                DiscourseArtwork(
                                                    imageUrl = episode.imageUrl,
                                                    contentScale = ContentScale.Crop,
                                                    sourceType = ContentSource.OSHO_WORLD,
                                                    fallbackTitle = episode.seriesTitle.ifBlank { episode.title },
                                                    modifier = Modifier.fillMaxSize(),
                                                    cornerRadius = 16,
                                                    targetSizePx = 900
                                                )
                                            } else {
                                                val ctx = LocalContext.current
                                                val ytUrl = episode.imageUrl?.takeIf { it.isNotBlank() }
                                                val isChFallback = episode.sourceType == ContentSource.YOUTUBE_CHANNEL || ytUrl == episode.channelAvatarUrl
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(OshoColors.SurfaceCardL1),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (ytUrl != null && !isChFallback) {
                                                        val req = remember(ytUrl) {
                                                            ImageRequest.Builder(ctx)
                                                                .data(ytUrl)
                                                                .size(960)
                                                                .precision(Precision.INEXACT)
                                                                .diskCacheKey(ytUrl)
                                                                .placeholderMemoryCacheKey("${ytUrl}_280")
                                                                .crossfade(false)
                                                                .build()
                                                        }
                                                        AsyncImage(
                                                            model = req,
                                                            contentDescription = episode.title,
                                                            contentScale = ContentScale.Crop,
                                                            onSuccess = { success ->
                                                                val s = success.result.drawable
                                                                if (s.intrinsicWidth > 0 && s.intrinsicHeight > 0) {
                                                                    detectedAspect = s.intrinsicWidth.toFloat() / s.intrinsicHeight.toFloat()
                                                                }
                                                            },
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        OshoSmartFrame(
                                                            imageUrl = ytUrl,
                                                            sourceType = episode.sourceType,
                                                            fallbackTitle = episode.seriesTitle.ifBlank { episode.title },
                                                            cornerRadius = 16.dp,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (videoSubtitlesEnabled) {
                                    val liveCap = audioLiveCaption
                                    val showFallbackPrompt = liveCap.isNullOrBlank() && matchingTranscript != null && state.positionMs < (matchingTranscript.lines.firstOrNull()?.startMs ?: 0L)
                                    if (!liveCap.isNullOrBlank() || showFallbackPrompt) {
                                        val allowMultiLine = LocalDensity.current.fontScale > 1.25f
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.24f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(start = 12.dp, end = 48.dp, bottom = 6.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    onRequestTranscript()
                                                    showCaptionsSheet = true
                                                }
                                        ) {
                                            Text(
                                                text = liveCap ?: "Captions ready • Tap to read",
                                                color = Color.White,
                                                style = TextStyle(
                                                    fontSize = subtitleTextSizeSp.coerceIn(12f, 15f).sp,
                                                    fontWeight = FontWeight.Medium,
                                                    lineHeight = (subtitleTextSizeSp.coerceIn(12f, 15f) + 4f).sp,
                                                    shadow = Shadow(
                                                        color = Color.Black.copy(alpha = 0.92f),
                                                        offset = Offset(0f, 1.5f),
                                                        blurRadius = 6f
                                                    )
                                                ),
                                                textAlign = TextAlign.Center,
                                                maxLines = if (allowMultiLine) 2 else 1,
                                                overflow = if (allowMultiLine) TextOverflow.Ellipsis else TextOverflow.Clip,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(CircleShape)
                                        .semantics(mergeDescendants = true) {
                                            role = Role.Button
                                            contentDescription = if (videoSubtitlesEnabled) "Turn captions off" else "Turn captions on"
                                        }
                                        .clickable {
                                            onToggleVideoSubtitles()
                                            if (!videoSubtitlesEnabled) onRequestTranscript()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        color = if (videoSubtitlesEnabled) OshoColors.AccentPrimary.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.20f),
                                        shape = CircleShape,
                                        border = androidx.compose.foundation.BorderStroke(
                                            0.5.dp,
                                            if (videoSubtitlesEnabled) OshoColors.AccentGlow.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f)
                                        ),
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Subtitles,
                                                contentDescription = null,
                                                tint = if (videoSubtitlesEnabled) OshoColors.AccentGlow.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.68f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            }
                            }
                        }

                        val playerControlsColumn: @Composable () -> Unit = {
                            val edgeGutter = 20.dp
                            val ticks by playbackTicks.collectAsStateWithLifecycle()
                            val livePos = if (ticks.positionMs > 0L) ticks.positionMs else state.positionMs
                            val dur = (if (ticks.durationMs > 0L) ticks.durationMs else state.durationMs).coerceAtLeast(1L)
                            val sliderVal = if (isScrubbing) scrubPosition else (livePos.toFloat() / dur).coerceIn(0f, 1f)
                            val displayPos = if (isScrubbing) (scrubPosition * dur).toLong() else livePos
                            val trackHeight by animateDpAsState(
                                targetValue = if (isScrubbing) 6.dp else 3.dp,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "spotify_track_height"
                            )
                            var barWidthPx by remember { mutableFloatStateOf(1f) }
                            val activeChapterIdx = remember(displayPos, state.chapters) {
                                if (state.chapters.size < 2) -1
                                else state.chapters.indexOfLast { it.startPositionMs <= displayPos }.coerceAtLeast(0)
                            }
                            val hoveredChapter = remember(scrubPosition, isScrubbing, state.chapters, dur) {
                                if (!isScrubbing || state.chapters.size < 2 || dur <= 0L) null
                                else {
                                    val pos = (scrubPosition * dur).toLong()
                                    state.chapters.lastOrNull { it.startPositionMs <= pos }
                                }
                            }
                            LaunchedEffect(hoveredChapter?.slug) {
                                if (isScrubbing && hoveredChapter != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }

                            val creatorSlug = episodeAbout?.creatorSeriesSlug?.takeIf { it.isNotBlank() } ?: ep.seriesSlug
                            val creatorDisplayName = episodeAbout?.creatorName?.takeIf { it.isNotBlank() }
                                ?: cleanEditorialTitle(ep.seriesTitle).takeIf { it.isNotBlank() }
                                ?: "Speaker"
                            val audioSubtitle = formatNonRepeatingSubtitle(
                                title = ep.title,
                                seriesTitle = if (!isEpOsho) creatorDisplayName else ep.seriesTitle,
                                fallbackCreator = if (isEpOsho) "Discourse" else creatorDisplayName
                            )

                            val renderScrubberBlock: @Composable (Boolean) -> Unit = { flushVideoRim ->
                                val useRealWaveform = !flushVideoRim && waveformScrubberEnabled && state.waveformPeaks.isNotEmpty()
                                val horizontalInset = if (flushVideoRim) 0.dp else edgeGutter
                                val labelInset = edgeGutter

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    AnimatedVisibility(
                                        visible = hoveredChapter != null,
                                        enter = fadeIn(tween(120)),
                                        exit = fadeOut(tween(120))
                                    ) {
                                        hoveredChapter?.let { ch ->
                                            Surface(
                                                color = OshoColors.SurfaceSheetL3,
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .padding(start = labelInset, end = labelInset, bottom = 6.dp)
                                                    .border(0.7.dp, OshoColors.DividerHairline, CircleShape)
                                            ) {
                                                Text(
                                                    text = "${formatDuration(ch.startPositionMs)} • ${ch.title}",
                                                    color = GlacierWhite,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    AnimatedVisibility(
                                        visible = isScrubbing,
                                        enter = fadeIn(tween(110)) + scaleIn(initialScale = 0.92f),
                                        exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.92f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = horizontalInset, vertical = 3.dp)
                                    ) {
                                        val scrubChapTitle = remember(state.chapters, displayPos) {
                                            state.chapters.lastOrNull { displayPos >= it.startPositionMs }?.title?.takeIf { it.isNotBlank() }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Surface(
                                                color = OshoColors.SurfaceElevatedL2,
                                                shape = CircleShape,
                                                border = androidx.compose.foundation.BorderStroke(0.75.dp, Color.White.copy(alpha = 0.35f))
                                            ) {
                                                Text(
                                                    text = buildString {
                                                        append(formatDuration(displayPos))
                                                        if (!scrubChapTitle.isNullOrBlank()) {
                                                            append(" • ")
                                                            append(scrubChapTitle)
                                                        }
                                                    },
                                                    color = Color.White,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    style = OshoTypography.tabular,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .widthIn(max = 260.dp)
                                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = horizontalInset)
                                            .height(if (flushVideoRim) 22.dp else 30.dp)
                                            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                                            .semantics(mergeDescendants = true) {
                                                contentDescription = "Playback scrubber"
                                                progressBarRangeInfo = ProgressBarRangeInfo(sliderVal, 0f..1f)
                                                setProgress { targetFrac ->
                                                    if (dur > 0L) {
                                                        onSeek((targetFrac.coerceIn(0f, 1f) * dur).toLong())
                                                        true
                                                    } else false
                                                }
                                            },
                                        contentAlignment = if (flushVideoRim) Alignment.TopStart else Alignment.CenterStart
                                    ) {
                                        if (useRealWaveform) {
                                            AudioWaveform(
                                                amplitudes = state.waveformPeaks,
                                                progress = sliderVal,
                                                onProgressChange = { frac ->
                                                    isScrubbing = true
                                                    scrubPosition = frac.coerceIn(0f, 1f)
                                                    onScrubPreviewSeek((scrubPosition * dur).toLong())
                                                },
                                                onProgressChangeFinished = {
                                                    onSeek((scrubPosition * dur).toLong())
                                                    isScrubbing = false
                                                },
                                                waveformBrush = SolidColor(Color.White.copy(alpha = 0.24f)),
                                                progressBrush = Brush.horizontalGradient(listOf(OshoColors.AccentPrimary, OshoColors.AccentGlow)),
                                                spikeWidth = 2.5.dp,
                                                spikePadding = 1.5.dp,
                                                spikeRadius = 2.dp,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(24.dp)
                                            )
                                        } else {
                                            val scrubThumbRadius by animateDpAsState(
                                                targetValue = when {
                                                    isScrubbing -> 7.5.dp
                                                    flushVideoRim -> 4.dp
                                                    else -> 5.dp
                                                },
                                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                                label = "scrubber_dot_radius"
                                            )
                                            val chapterFractions = remember(state.chapters, dur) {
                                                if (state.chapters.size >= 2 && dur > 0L) {
                                                    state.chapters.drop(1).map {
                                                        (it.startPositionMs.toFloat() / dur.toFloat()).coerceIn(0.02f, 0.98f)
                                                    }
                                                } else emptyList()
                                            }
                                            val sponsorFractions = remember(state.sponsorSegments, dur) {
                                                if (dur > 0L) {
                                                    state.sponsorSegments.map {
                                                        (it.startMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f) to
                                                            (it.endMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                                                    }
                                                } else emptyList()
                                            }
                                            val bookmarkFractions = remember(bookmarks, ep.slug, dur) {
                                                if (dur > 0L) {
                                                    bookmarks.filter { it.episodeSlug == ep.slug }.map {
                                                        (it.timestampMs.toFloat() / dur.toFloat()).coerceIn(0.01f, 0.99f)
                                                    }
                                                } else emptyList()
                                            }
                                            Canvas(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .pointerInput(dur) {
                                                        detectTapGestures { offset ->
                                                            val w = size.width.toFloat().coerceAtLeast(1f)
                                                            val frac = (offset.x / w).coerceIn(0f, 1f)
                                                            onSeek((frac * dur).toLong())
                                                        }
                                                    }
                                                    .pointerInput(dur) {
                                                        detectHorizontalDragGestures(
                                                            onDragStart = { offset ->
                                                                val w = size.width.toFloat().coerceAtLeast(1f)
                                                                isScrubbing = true
                                                                scrubPosition = (offset.x / w).coerceIn(0f, 1f)
                                                                onScrubPreviewSeek((scrubPosition * dur).toLong())
                                                            },
                                                            onHorizontalDrag = { change, _ ->
                                                                change.consume()
                                                                val w = size.width.toFloat().coerceAtLeast(1f)
                                                                scrubPosition = (change.position.x / w).coerceIn(0f, 1f)
                                                                onScrubPreviewSeek((scrubPosition * dur).toLong())
                                                            },
                                                            onDragEnd = {
                                                                onSeek((scrubPosition * dur).toLong())
                                                                isScrubbing = false
                                                            },
                                                            onDragCancel = {
                                                                isScrubbing = false
                                                            }
                                                        )
                                                    }
                                            ) {
                                                val trackH = trackHeight.toPx()
                                                val cy = if (flushVideoRim) (trackH / 2f + 2.dp.toPx()) else size.height / 2f
                                                val w = size.width.coerceAtLeast(1f)
                                                val thumbR = scrubThumbRadius.toPx()
                                                val activeX = (w * sliderVal).coerceIn(0f, w)
                                                val strokeCap = if (flushVideoRim) {
                                                    androidx.compose.ui.graphics.StrokeCap.Butt
                                                } else {
                                                    androidx.compose.ui.graphics.StrokeCap.Round
                                                }

                                                drawLine(
                                                    color = Color.White.copy(alpha = 0.22f),
                                                    start = Offset(0f, cy),
                                                    end = Offset(w, cy),
                                                    strokeWidth = trackH,
                                                    cap = strokeCap
                                                )
                                                if (activeX > 0f) {
                                                    drawLine(
                                                        color = Color.White,
                                                        start = Offset(0f, cy),
                                                        end = Offset(activeX, cy),
                                                        strokeWidth = trackH,
                                                        cap = strokeCap
                                                    )
                                                }
                                                sponsorFractions.forEach { (sFrac, eFrac) ->
                                                    val sx = w * sFrac
                                                    val ex = (w * eFrac).coerceAtLeast(sx + 3f)
                                                    drawLine(
                                                        color = Color(0xFFF59E0B).copy(alpha = 0.85f),
                                                        start = Offset(sx, cy),
                                                        end = Offset(ex, cy),
                                                        strokeWidth = (trackH + 1.5f),
                                                        cap = strokeCap
                                                    )
                                                }
                                                val gapHalf = 1.4.dp.toPx()
                                                chapterFractions.forEach { cFrac ->
                                                    val cx = w * cFrac
                                                    drawLine(
                                                        color = OshoColors.CanvasObsidian,
                                                        start = Offset((cx - gapHalf).coerceAtLeast(0f), cy),
                                                        end = Offset((cx + gapHalf).coerceAtMost(w), cy),
                                                        strokeWidth = trackH + 2.5f
                                                    )
                                                }
                                                bookmarkFractions.forEach { bFrac ->
                                                    val bx = w * bFrac
                                                    drawCircle(
                                                        color = GlacierSky.copy(alpha = 0.92f),
                                                        radius = 2.5.dp.toPx(),
                                                        center = Offset(bx, (cy - trackH * 1.15f).coerceAtLeast(3f))
                                                    )
                                                }
                                                if (isScrubbing) {
                                                    drawCircle(
                                                        color = Color.White.copy(alpha = 0.25f),
                                                        radius = thumbR * 1.75f,
                                                        center = Offset(activeX, cy)
                                                    )
                                                }
                                                drawCircle(
                                                    color = Color.White,
                                                    radius = thumbR,
                                                    center = Offset(activeX, cy)
                                                )
                                            }
                                        }
                                        if (useRealWaveform && state.sponsorSegments.isNotEmpty() && dur > 0L && barWidthPx > 0f) {
                                            state.sponsorSegments.forEach { seg ->
                                                val startFrac = (seg.startMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                                                val endFrac = (seg.endMs.toFloat() / dur.toFloat()).coerceIn(startFrac, 1f)
                                                val xPx = (barWidthPx * startFrac).roundToInt()
                                                val wDp = with(density) { ((endFrac - startFrac) * barWidthPx).coerceAtLeast(3f).toDp() }
                                                Box(
                                                    modifier = Modifier
                                                        .offset { IntOffset(xPx, 0) }
                                                        .size(width = wDp, height = 4.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFFF59E0B).copy(alpha = 0.85f))
                                                )
                                            }
                                        }
                                        if (useRealWaveform && state.chapters.size >= 2 && dur > 0L && barWidthPx > 0f) {
                                            state.chapters.drop(1).forEach { chap ->
                                                val frac = (chap.startPositionMs.toFloat() / dur.toFloat()).coerceIn(0.02f, 0.98f)
                                                val tickX = (barWidthPx * frac).roundToInt()
                                                Box(
                                                    modifier = Modifier
                                                        .offset { IntOffset(tickX, 0) }
                                                        .size(width = 2.dp, height = 7.dp)
                                                        .background(OshoColors.CanvasObsidian.copy(alpha = 0.78f))
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = labelInset),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = formatDuration(displayPos),
                                            color = if (isScrubbing) OshoColors.TextPrimary else OshoColors.TextSecondary,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isScrubbing) FontWeight.SemiBold else FontWeight.Medium,
                                            style = OshoTypography.tabular
                                        )
                                        if (state.chapters.size >= 2 && activeChapterIdx in state.chapters.indices) {
                                            val curChap = state.chapters[activeChapterIdx]
                                            Text(
                                                text = curChap.title,
                                                color = OshoColors.TextSecondary.copy(alpha = 0.92f),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(horizontal = 10.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .clickable { showChaptersDialog = true }
                                            )
                                        }
                                        Text(
                                            text = "-${formatDuration((dur - displayPos).coerceAtLeast(0L))}",
                                            color = if (isScrubbing) OshoColors.TextPrimary else OshoColors.TextSecondary,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isScrubbing) FontWeight.SemiBold else FontWeight.Medium,
                                            style = OshoTypography.tabular
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = state.skippedSponsorBanner != null,
                                        enter = fadeIn(tween(if (reducedMotion) 0 else 150)),
                                        exit = fadeOut(tween(if (reducedMotion) 0 else 120))
                                    ) {
                                        state.skippedSponsorBanner?.let { seg ->
                                            val skippedSec = ((seg.endMs - seg.startMs) / 1000L).coerceAtLeast(1)
                                            Surface(
                                                color = CadenceTheme.colors.surface2,
                                                shape = CadenceTheme.shapes.control,
                                                border = androidx.compose.foundation.BorderStroke(0.75.dp, CadenceTheme.colors.warning.copy(alpha = 0.55f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = labelInset, end = labelInset, top = 6.dp)
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .semantics { liveRegion = LiveRegionMode.Polite }
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 14.dp, end = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "Skipped ${seg.label} (${skippedSec}s)",
                                                        style = CadenceTheme.typography.metadata,
                                                        color = CadenceTheme.colors.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    CadenceTextButton(
                                                        label = "Undo",
                                                        onClick = onUndoSponsorSkip,
                                                        color = CadenceTheme.colors.accent
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    AnimatedVisibility(visible = showLoopControls || state.loopPointAMs != null) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = labelInset, end = labelInset, top = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = if (state.loopPointAMs != null) Color.White else Color.White.copy(alpha = 0.1f),
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { onSetLoopPointA() }
                                            ) {
                                                Text(
                                                    text = if (state.loopPointAMs != null) "A: ${formatDuration(state.loopPointAMs)}" else "Set A",
                                                    color = if (state.loopPointAMs != null) OshoColors.CanvasObsidian else Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                            Surface(
                                                color = if (state.loopPointBMs != null) OshoColors.SuccessEmerald else Color.White.copy(alpha = 0.1f),
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { onSetLoopPointB() }
                                            ) {
                                                Text(
                                                    text = if (state.loopPointBMs != null) "B: ${formatDuration(state.loopPointBMs)}" else "Set B",
                                                    color = if (state.loopPointBMs != null) Color(0xFF0A0A0A) else Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                            if (state.loopPointAMs != null || state.loopPointBMs != null) {
                                                Text(
                                                    text = "Clear Loop",
                                                    color = OshoColors.DestructiveCoral,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable {
                                                            onClearABLoop()
                                                            showLoopControls = false
                                                        }
                                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            val renderTitleRow: @Composable (Boolean) -> Unit = { showAudioSeriesSub ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = edgeGutter)
                                ) {
                                    Text(
                                        text = cleanEditorialTitle(ep.title),
                                        color = CadenceTheme.colors.textPrimary,
                                        fontFamily = PlusJakartaDisplayFamily,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.sp,
                                        lineHeight = 27.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (showAudioSeriesSub) {
                                        Row(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(CadenceTheme.shapes.control)
                                                .clickable(enabled = creatorSlug.isNotBlank()) {
                                                    onOpenCreatorSeries(creatorSlug)
                                                }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            if (isDownloaded) {
                                                Icon(
                                                    imageVector = Icons.Default.OfflinePin,
                                                    contentDescription = "Offline ready",
                                                    tint = CadenceTheme.colors.textPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            Text(
                                                text = audioSubtitle,
                                                color = CadenceTheme.colors.textSecondary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (creatorSlug.isNotBlank()) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = "Open channel or series",
                                                    tint = CadenceTheme.colors.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            val pressDurationMs = CadenceTheme.motion.pressMs
                            val playInteraction = remember { MutableInteractionSource() }
                            val playPressed by playInteraction.collectIsPressedAsState()
                            val playScale by animateFloatAsState(
                                targetValue = if (!reducedMotion && playPressed) 0.97f else 1f,
                                animationSpec = tween(durationMillis = if (reducedMotion) 0 else pressDurationMs, easing = OshoMotion.CrispEase),
                                label = "play_bounce"
                            )
                            val replayInteraction = remember { MutableInteractionSource() }
                            val replayPressed by replayInteraction.collectIsPressedAsState()
                            val replayScale by animateFloatAsState(
                                targetValue = if (!reducedMotion && replayPressed) 0.97f else 1f,
                                animationSpec = tween(durationMillis = if (reducedMotion) 0 else pressDurationMs, easing = OshoMotion.CrispEase),
                                label = "replay_scale"
                            )
                            val forwardInteraction = remember { MutableInteractionSource() }
                            val forwardPressed by forwardInteraction.collectIsPressedAsState()
                            val forwardScale by animateFloatAsState(
                                targetValue = if (!reducedMotion && forwardPressed) 0.97f else 1f,
                                animationSpec = tween(durationMillis = if (reducedMotion) 0 else pressDurationMs, easing = OshoMotion.CrispEase),
                                label = "forward_scale"
                            )
                            val speedChanged = kotlin.math.abs(state.playbackSpeed - 1.0f) > 0.01f

                            val renderTransportAndUtilities: @Composable () -> Unit = {
                                Spacer(modifier = Modifier.height(12.dp))
                                // Centered 3-Slot Transport: [Rewind 52 dp] · [Play/Pause 64 dp] · [Forward 52 dp]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = edgeGutter),
                                    horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .graphicsLayer {
                                                scaleX = replayScale
                                                scaleY = replayScale
                                            }
                                            .semantics(mergeDescendants = true) {
                                                role = Role.Button
                                                contentDescription = "Rewind ${state.skipBackSec} seconds"
                                            }
                                            .clip(CircleShape)
                                            .clickable(interactionSource = replayInteraction, indication = null) {
                                                onSkipBack()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        OshoSkipIcon(
                                            isForward = false,
                                            seconds = state.skipBackSec,
                                            tint = CadenceTheme.colors.textPrimary,
                                            size = 28.dp
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .graphicsLayer {
                                                scaleX = playScale
                                                scaleY = playScale
                                            }
                                            .semantics(mergeDescendants = true) {
                                                role = Role.Button
                                                contentDescription = when {
                                                    state.isBuffering -> "Buffering ${ep.title}"
                                                    state.isPlaying -> "Pause ${ep.title}"
                                                    else -> "Play ${ep.title}"
                                                }
                                            }
                                            .clip(CircleShape)
                                            .background(CadenceTheme.colors.primaryCta)
                                            .clickable(interactionSource = playInteraction, indication = null) {
                                                onTogglePlay()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (state.isBuffering) {
                                            CircularProgressIndicator(
                                                color = CadenceTheme.colors.onPrimaryCta,
                                                modifier = Modifier.size(24.dp),
                                                strokeWidth = 2.5.dp
                                            )
                                        } else {
                                            OshoPlayPauseMorphIcon(
                                                isPlaying = state.isPlaying,
                                                color = CadenceTheme.colors.onPrimaryCta,
                                                size = 30.dp
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .graphicsLayer {
                                                scaleX = forwardScale
                                                scaleY = forwardScale
                                            }
                                            .semantics(mergeDescendants = true) {
                                                role = Role.Button
                                                contentDescription = "Forward ${state.skipForwardSec} seconds"
                                            }
                                            .clip(CircleShape)
                                            .clickable(interactionSource = forwardInteraction, indication = null) {
                                                onSkipForward()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        OshoSkipIcon(
                                            isForward = true,
                                            seconds = state.skipForwardSec,
                                            tint = CadenceTheme.colors.textPrimary,
                                            size = 28.dp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // 3 Restrained Utility Buttons (48 dp touch targets): [Speed] · [Chapters] · [Queue]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = edgeGutter),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(CadenceTheme.shapes.control)
                                            .semantics(mergeDescendants = true) {
                                                role = Role.Button
                                                contentDescription = "Playback speed ${state.playbackSpeed}x"
                                            }
                                            .clickable { showSpeedDialog = true }
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Speed,
                                            contentDescription = null,
                                            tint = if (speedChanged) CadenceTheme.colors.textPrimary else CadenceTheme.colors.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "${state.playbackSpeed}x",
                                            color = if (speedChanged) CadenceTheme.colors.textPrimary else CadenceTheme.colors.textSecondary,
                                            style = CadenceTheme.typography.numeric
                                        )
                                    }

                                    val hasChapters = state.chapters.size >= 2
                                    Row(
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(CadenceTheme.shapes.control)
                                            .semantics(mergeDescendants = true) {
                                                role = Role.Button
                                                contentDescription = if (hasChapters) "Chapters (${state.chapters.size})" else "No chapters"
                                            }
                                            .clickable(enabled = hasChapters) { showChaptersDialog = true }
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                            contentDescription = null,
                                            tint = if (hasChapters) CadenceTheme.colors.textSecondary else CadenceTheme.colors.textMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Chapters",
                                            color = if (hasChapters) CadenceTheme.colors.textSecondary else CadenceTheme.colors.textMuted,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }

                                    val hasUpNext = state.queue.size > 1 || state.recommendedQueue.isNotEmpty()
                                    Row(
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(CadenceTheme.shapes.control)
                                            .semantics(mergeDescendants = true) {
                                                role = Role.Button
                                                contentDescription = "Queue"
                                            }
                                            .clickable { showQueueDialog = true }
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                            contentDescription = null,
                                            tint = if (hasUpNext) CadenceTheme.colors.textPrimary else CadenceTheme.colors.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Queue",
                                            color = if (hasUpNext) CadenceTheme.colors.textPrimary else CadenceTheme.colors.textSecondary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                if (isSpotifyVideoMode) {
                                    // Video Mode: Breathing room -> Title -> Quiet Creator link -> Scrubber -> Transport
                                    Spacer(modifier = Modifier.height(14.dp))
                                    renderTitleRow(false)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = edgeGutter)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(CadenceTheme.shapes.control)
                                            .clickable(enabled = creatorSlug.isNotBlank()) {
                                                onOpenCreatorSeries(creatorSlug)
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isDownloaded) {
                                            Icon(
                                                imageVector = Icons.Default.OfflinePin,
                                                contentDescription = "Offline ready",
                                                tint = CadenceTheme.colors.textPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = creatorDisplayName,
                                            color = CadenceTheme.colors.textSecondary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (creatorSlug.isNotBlank()) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = "Open channel or series",
                                                tint = CadenceTheme.colors.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    renderScrubberBlock(false)

                                    if (!state.errorMessage.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Surface(
                                            color = OshoColors.BannerOfflineBg,
                                            shape = RoundedCornerShape(10.dp),
                                            border = androidx.compose.foundation.BorderStroke(0.5.dp, OshoColors.OfflineAmber.copy(alpha = 0.35f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = edgeGutter)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = OshoColors.OfflineAmber, modifier = Modifier.size(16.dp))
                                                Text(
                                                    text = state.errorMessage,
                                                    color = Color(0xFFFFD8A8),
                                                    fontSize = 12.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                CadenceTextButton(
                                                    label = "Retry",
                                                    onClick = onRetryPlayback,
                                                    color = OshoColors.OfflineAmber
                                                )
                                                CadenceIconButton(
                                                    icon = Icons.Default.Clear,
                                                    contentDescription = "Dismiss playback error",
                                                    onClick = onClearError,
                                                    tint = OshoColors.OfflineAmber,
                                                    iconSize = 16.dp
                                                )
                                            }
                                        }
                                    }

                                    renderTransportAndUtilities()
                                } else {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    renderTitleRow(true)
                                    if (state.chapters.size >= 2) {
                                        val audioTicks by playbackTicks.collectAsStateWithLifecycle()
                                        val audioLivePos = if (audioTicks.positionMs > 0L) audioTicks.positionMs else state.positionMs
                                        val activeAudioChapter = remember(state.chapters, audioLivePos) {
                                            state.chapters.lastOrNull { audioLivePos >= it.startPositionMs } ?: state.chapters.first()
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = edgeGutter)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(CadenceTheme.shapes.control)
                                                .background(CadenceTheme.colors.surface1)
                                                .clickable { showChaptersDialog = true }
                                                .padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                                contentDescription = "Chapters",
                                                tint = CadenceTheme.colors.textSecondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Ch. ${activeAudioChapter.index} • ${cleanEditorialTitle(activeAudioChapter.title)}",
                                                color = CadenceTheme.colors.textSecondary,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = CadenceTheme.colors.textMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    renderScrubberBlock(false)

                                    if (!state.errorMessage.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Surface(
                                            color = OshoColors.BannerOfflineBg,
                                            shape = RoundedCornerShape(10.dp),
                                            border = androidx.compose.foundation.BorderStroke(0.5.dp, OshoColors.OfflineAmber.copy(alpha = 0.35f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = edgeGutter)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = OshoColors.OfflineAmber, modifier = Modifier.size(16.dp))
                                                Text(
                                                    text = state.errorMessage,
                                                    color = Color(0xFFFFD8A8),
                                                    fontSize = 12.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                CadenceTextButton(
                                                    label = "Retry",
                                                    onClick = onRetryPlayback,
                                                    color = OshoColors.OfflineAmber
                                                )
                                                CadenceIconButton(
                                                    icon = Icons.Default.Clear,
                                                    contentDescription = "Dismiss playback error",
                                                    onClick = onClearError,
                                                    tint = OshoColors.OfflineAmber,
                                                    iconSize = 16.dp
                                                )
                                            }
                                        }
                                    }

                                    renderTransportAndUtilities()
                                }
                            }
                        }

                        BoxWithConstraints(
                            modifier = if (isSpotifyVideoMode) {
                                Modifier.fillMaxWidth()
                            } else {
                                Modifier
                                    .fillParentMaxHeight(0.955f)
                                    .fillMaxWidth()
                            }
                        ) {
                            if (maxWidth >= 560.dp) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 20.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(0.44f)
                                            .fillMaxHeight()
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) { artworkCarousel() }
                                    Column(
                                        modifier = Modifier
                                            .weight(0.56f)
                                            .fillMaxHeight(),
                                        verticalArrangement = Arrangement.Center
                                    ) { playerControlsColumn() }
                                }
                            } else if (isSpotifyVideoMode) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    artworkCarousel()
                                    playerControlsColumn()
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) { artworkCarousel() }
                                    playerControlsColumn()
                                }
                            }
                        }
                    }

                    // Inline Next Recommended Talk (Play or Promote without opening full queue sheet)
                    val inlineUpNext = state.recommendedQueue.firstOrNull { it.slug != ep.slug }
                    if (inlineUpNext != null) {
                        item(key = "inline_up_next_rec") {
                            val cardShape = RoundedCornerShape(OshoRadius.Card)
                            Surface(
                                color = OshoColors.SurfaceCardL1,
                                shape = cardShape,
                                border = androidx.compose.foundation.BorderStroke(0.7.dp, OshoColors.DividerHairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = OshoSpacing.ScreenGutter, vertical = 6.dp)
                                    .clip(cardShape)
                                    .clickable { onPlayRecommendedQueueItem(inlineUpNext) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OshoSmartFrame(
                                        imageUrl = inlineUpNext.imageUrl,
                                        sourceType = inlineUpNext.sourceType,
                                        fallbackTitle = inlineUpNext.title,
                                        cornerRadius = 8.dp,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        val recBadge = inlineUpNext.recommendationReason.ifBlank {
                                            OshoGenreTaxonomy.shortLabelForGenreId(inlineUpNext.primaryGenreId).ifBlank { "UP NEXT RECOMMENDED" }
                                        }
                                        Text(
                                            text = recBadge.uppercase(),
                                            color = OshoColors.IceCyanTint,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.6.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = cleanEditorialTitle(inlineUpNext.title),
                                            color = Color.White,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = cleanEditorialTitle(inlineUpNext.seriesTitle),
                                            color = OshoColors.TextSecondary,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        color = Color.White,
                                        shape = CircleShape,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = "Play Up Next",
                                                tint = OshoColors.CanvasObsidian,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ONE Unified Calm About Card (topics + notes + timestamps + series/channel link)
                    item(key = "about_unified_card") {
                        val isOshoItem = ep.sourceType == ContentSource.OSHO_WORLD && !ep.slug.startsWith("yt")
                        val rawTopicNotes = episodeAbout?.episodeDescription ?: ep.description
                        val genreClassification = remember(ep.slug, rawTopicNotes) {
                            OshoGenreClassifier.classify(
                                title = ep.title,
                                description = "${ep.seriesTitle} $rawTopicNotes",
                                tags = ep.tags,
                                youtubeCategory = ep.youtubeCategory,
                                isOshoSource = isOshoItem
                            )
                        }
                        val genreIds = remember(ep.slug, ep.primaryGenreId, ep.subGenres, genreClassification) {
                            (listOf(ep.primaryGenreId) + ep.subGenres + listOf(genreClassification.primaryL2Id) + genreClassification.orderedSubGenres)
                                .filter { it.isNotBlank() }
                                .distinct()
                                .take(3)
                        }
                        val extractedEntities = remember(ep.slug, rawTopicNotes) {
                            OshoGenreClassifier.extractSpokenEntities(ep.title, rawTopicNotes, ep.tags).take(4)
                        }
                        val isOshoTalk = ep.sourceType == ContentSource.OSHO_WORLD &&
                            !ep.slug.startsWith("yt") &&
                            !ep.seriesSlug.startsWith("yt") &&
                            !ep.audioUrl.startsWith("ytv:")
                        val aboutHeading = if (isOshoTalk) "About the discourse" else "About the episode"
                        val creatorName = episodeAbout?.creatorName?.takeIf { it.isNotBlank() }
                            ?: cleanEditorialTitle(ep.seriesTitle).ifBlank { "Speaker" }
                        val creatorSlug = episodeAbout?.creatorSeriesSlug?.takeIf { it.isNotBlank() } ?: ep.seriesSlug
                        val rawAboutDesc = episodeAbout?.episodeDescription?.takeIf { it.isNotBlank() }
                            ?: ep.description.takeIf { it.isNotBlank() }
                            ?: if (episodeAbout?.isLoading == true) "Loading episode notes..." else ""
                        val cleanNotes = remember(rawAboutDesc, ep.title, creatorName) {
                            cleanEpisodeNotes(rawAboutDesc).ifBlank {
                                if (episodeAbout?.isLoading == true) {
                                    "Loading episode notes..."
                                } else {
                                    "A full-length discourse from $creatorName exploring ${cleanEditorialTitle(ep.title)}."
                                }
                            }
                        }
                        val aboutDateOrMeta = episodeAbout?.publishedOrMeta?.takeIf { it.isNotBlank() }
                            ?: formatDuration(ep.durationMs)
                        val creatorBioRaw = episodeAbout?.creatorBio?.takeIf { it.isNotBlank() }
                        val cleanCreatorBio = remember(creatorBioRaw) {
                            creatorBioRaw?.let { cleanEpisodeNotes(it) } ?: ""
                        }
                        val followLabel = when {
                            episodeAbout?.creatorId != null -> if (isCreatorFollowedOrSaved) "Following" else "Follow"
                            else -> if (isCreatorFollowedOrSaved) "Saved" else "Save"
                        }

                        Surface(
                            color = OshoColors.SurfaceCardL1,
                            shape = RoundedCornerShape(OshoRadius.Card),
                            border = androidx.compose.foundation.BorderStroke(0.7.dp, OshoColors.DividerHairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = OshoSpacing.ScreenGutter, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = aboutHeading,
                                            color = Color.White,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (aboutDateOrMeta.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = aboutDateOrMeta,
                                                color = OshoColors.TextSecondary,
                                                fontSize = 12.sp,
                                                style = OshoTypography.tabular
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .oshoPressClickable(pressedScale = 0.88f, hapticOnTap = true) {
                                                val snippet = cleanNotes.takeIf { it.isNotBlank() }?.take(180) ?: cleanEditorialTitle(ep.title)
                                                onShareQuote(snippet, cleanEditorialTitle(ep.title), cleanEditorialTitle(ep.seriesTitle))
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = "Share Episode Card",
                                            tint = OshoColors.TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                if (genreIds.isNotEmpty() || extractedEntities.isNotEmpty()) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(bottom = 10.dp)
                                    ) {
                                        items(genreIds, key = { "np_g_$it" }) { gId ->
                                            val gLabel = OshoGenreTaxonomy.shortLabelForGenreId(gId)
                                            if (gLabel.isNotBlank()) {
                                                Surface(
                                                    color = OshoColors.SurfaceElevatedL2,
                                                    shape = CircleShape,
                                                    border = androidx.compose.foundation.BorderStroke(0.7.dp, OshoColors.DividerHairline),
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .clickable { onExploreGenreOrEntity(gId, true) }
                                                ) {
                                                    Text(
                                                        text = gLabel,
                                                        color = Color.White,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                        items(extractedEntities, key = { "np_e_${it.key}" }) { ent ->
                                            Surface(
                                                color = OshoColors.SurfaceControlTint,
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { onExploreGenreOrEntity(ent.label, false) }
                                            ) {
                                                Text(
                                                    text = "#${ent.label}",
                                                    color = OshoColors.IceCyanTint,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = cleanNotes,
                                    color = OshoColors.TextSecondary,
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp,
                                    maxLines = if (expandAboutEpisode) 30 else 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val canExpandNotes = cleanNotes.length > 105 || cleanNotes.lines().size > 3
                                val parsedAboutTimestamps = remember(rawAboutDesc) {
                                    extractDescriptionTimestamps(rawAboutDesc)
                                }
                                if (expandAboutEpisode && parsedAboutTimestamps.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(parsedAboutTimestamps, key = { "${it.first}_${it.second}" }) { (tsMs, label) ->
                                            Surface(
                                                color = OshoColors.SurfaceControlTint,
                                                shape = CircleShape,
                                                border = androidx.compose.foundation.BorderStroke(0.6.dp, OshoColors.DividerHairline),
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { onSeek(tsMs) }
                                            ) {
                                                Text(
                                                    text = if (label.isNotBlank()) "${formatDuration(tsMs)} • $label" else formatDuration(tsMs),
                                                    color = Color.White,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .widthIn(max = 220.dp)
                                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (canExpandNotes || parsedAboutTimestamps.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (expandAboutEpisode) "Show less" else "See more",
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { expandAboutEpisode = !expandAboutEpisode }
                                            .padding(vertical = 2.dp, horizontal = 2.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))
                                HorizontalDivider(color = OshoColors.DividerHairline, thickness = 0.7.dp)
                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .oshoPressClickable(pressedScale = 0.97f, enabled = creatorSlug.isNotBlank()) {
                                                onOpenCreatorSeries(creatorSlug)
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OshoSmartFrame(
                                            imageUrl = episodeAbout?.creatorAvatarUrl ?: ep.imageUrl,
                                            sourceType = if (isOshoTalk) ContentSource.OSHO_WORLD else ContentSource.YOUTUBE_CHANNEL,
                                            fallbackTitle = creatorName,
                                            cornerRadius = if (isOshoTalk) 10.dp else 22.dp,
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = creatorName,
                                                color = Color.White,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (creatorSlug.isNotBlank()) {
                                                Text(
                                                    text = if (isOshoTalk) "Open series" else "Open channel",
                                                    color = OshoColors.TextSecondary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                        if (creatorSlug.isNotBlank()) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = "Open channel or series",
                                                tint = OshoColors.TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    CadenceFollowButton(
                                        channelName = episodeAbout?.creatorName ?: ep.seriesTitle,
                                        isFollowed = isCreatorFollowedOrSaved,
                                        onClick = onToggleFollowOrSaveCreator
                                    )
                                }

                                if (cleanCreatorBio.isNotBlank() && cleanCreatorBio != cleanNotes) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = cleanCreatorBio,
                                        color = OshoColors.TextSecondary,
                                        fontSize = 12.5.sp,
                                        lineHeight = 17.sp,
                                        maxLines = if (expandAboutCreator) 20 else 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (cleanCreatorBio.length > 90) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = if (expandAboutCreator) "Show less" else "Read more",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { expandAboutCreator = !expandAboutCreator }
                                                .padding(vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (bookmarks.isNotEmpty()) {
                        item {
                            Text(
                                "Bookmarks in this talk",
                                color = OshoColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter, vertical = 6.dp)
                            )
                        }
                        items(bookmarks, key = { it.id }) { bm ->
                            val bmShape = RoundedCornerShape(OshoRadius.Card)
                            Surface(
                                color = OshoColors.SurfaceCardL1,
                                shape = bmShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = OshoSpacing.ScreenGutter, vertical = 4.dp)
                                    .border(0.6.dp, OshoColors.DividerHairline.copy(alpha = 0.72f), bmShape)
                                    .clip(bmShape)
                                    .clickable { onSeek(bm.timestampMs) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = OshoColors.AccentGlowSoft,
                                        shape = CircleShape,
                                        modifier = Modifier.defaultMinSize(minWidth = 58.dp)
                                    ) {
                                        Text(
                                            text = formatDuration(bm.timestampMs),
                                            color = OshoColors.AccentGlow,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            style = OshoTypography.tabular,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = bm.note.ifBlank { "Saved bookmark" },
                                        color = OshoColors.TextPrimary,
                                        fontSize = 14.sp,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(
                                        onClick = { onShareQuote(bm.note, bm.episodeTitle, bm.seriesTitle) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share quote card", tint = OshoColors.AccentGlow, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeleteBookmark(bm.id) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = OshoColors.TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (showSpeedDialog) {
        val speeds = listOf(
            Triple(0.75f, "0.75x", "Calm & Reflective"),
            Triple(1.0f, "1.0x", "Natural Pace"),
            Triple(1.25f, "1.25x", "Focused Listening"),
            Triple(1.5f, "1.5x", "Brisk Study"),
            Triple(1.75f, "1.75x", "Fast Review"),
            Triple(2.0f, "2.0x", "Double Speed")
        )
        OshoBottomSheet(
            title = "Playback speed",
            onDismiss = { showSpeedDialog = false }
        ) {
            speeds.forEach { (spd, label, desc) ->
                OshoSheetOptionRow(
                    label = label,
                    subtitle = desc,
                    isSelected = state.playbackSpeed == spd,
                    onClick = {
                        onChangeSpeed(spd)
                        showSpeedDialog = false
                    }
                )
            }
        }
    }

    if (showStopDownloadDialog) {
        OshoConfirmSheet(
            title = "Stop Download?",
            message = "\"${ep.title}\" is currently downloading. Do you want to stop it?",
            confirmLabel = "Stop Download",
            onConfirm = onToggleDownload,
            onDismiss = { showStopDownloadDialog = false }
        )
    }

    if (showSleepDialog) {
        val options = listOf(
            5 to "5 minutes",
            10 to "10 minutes",
            15 to "15 minutes",
            30 to "30 minutes",
            45 to "45 minutes",
            60 to "1 hour"
        )
        val hasActiveTimer = state.sleepTimerRemainingMs != null || state.sleepAtEndOfEpisode
        var customMinutesText by remember { mutableStateOf("") }
        GlacierModalSheet(
            title = "Sleep timer",
            onDismiss = { showSleepDialog = false }
        ) {
            if (state.shakeExtendArmed) {
                Surface(
                    color = GlacierRoyal.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Shake-to-extend is armed — gently shake your phone to add +15 min",
                        color = GlacierSky,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
            options.forEach { (mins, label) ->
                GlacierModalRow(
                    label = label,
                    isSelected = false,
                    onClick = {
                        onSetSleepMinutes(mins)
                        showSleepDialog = false
                    }
                )
            }
            if (state.chapters.size >= 2) {
                GlacierModalRow(
                    label = "End of current chapter",
                    isSelected = state.sleepAtEndOfChapter,
                    onClick = {
                        onSetSleepEndOfChapter()
                        showSleepDialog = false
                    }
                )
            }
            GlacierModalRow(
                label = "End of talk",
                isSelected = state.sleepAtEndOfEpisode,
                onClick = {
                    onSetSleepEndOfEpisode(true)
                    showSleepDialog = false
                }
            )
            // Custom minutes row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { v -> customMinutesText = v.filter { it.isDigit() }.take(3) },
                    placeholder = { Text("Custom minutes (e.g. 90)", color = GlacierIce.copy(alpha = 0.6f), fontSize = 13.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = OshoColors.SurfaceGroupRow,
                        unfocusedContainerColor = OshoColors.SurfaceCardL1,
                        focusedTextColor = OshoColors.TextPrimary,
                        unfocusedTextColor = OshoColors.TextPrimary,
                        focusedBorderColor = OshoColors.AccentGlow,
                        unfocusedBorderColor = OshoColors.DividerHairline.copy(alpha = 0.72f)
                    ),
                    modifier = Modifier.weight(1f)
                )
                OshoPrimaryButton(
                    label = "Set",
                    enabled = (customMinutesText.toIntOrNull() ?: 0) > 0,
                    onClick = {
                        val mins = customMinutesText.toIntOrNull()
                        if (mins != null && mins > 0) {
                            onSetSleepMinutes(mins)
                            showSleepDialog = false
                        }
                    },
                    modifier = Modifier.height(48.dp)
                )
            }
            HorizontalDivider(
                color = OshoColors.DividerHairline,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleShakeSleep(!shakeSleepEnabled) }
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Shake to extend (+15m)", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("Shake gently while audio fades to add time", color = OshoColors.TextSecondary, fontSize = 11.5.sp)
                }
                Switch(checked = shakeSleepEnabled, onCheckedChange = onToggleShakeSleep, colors = oshoSwitchColors())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleSleepChime(!sleepChimeEnabled) }
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Soft meditation bell chime", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("Play calm chime when timer pauses", color = OshoColors.TextSecondary, fontSize = 11.5.sp)
                }
                Switch(checked = sleepChimeEnabled, onCheckedChange = onToggleSleepChime, colors = oshoSwitchColors())
            }
            if (hasActiveTimer) {
                HorizontalDivider(
                    color = GlacierIce.copy(alpha = 0.14f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                GlacierModalRow(
                    label = "Turn off timer",
                    isSelected = false,
                    accentText = true,
                    onClick = {
                        onSetSleepMinutes(null)
                        showSleepDialog = false
                    }
                )
            }
        }
    }

    if (showPlayerOptionsSheet) {
        GlacierModalSheet(
            title = "Player options",
            onDismiss = { showPlayerOptionsSheet = false }
        ) {
            val dlLabel = when {
                downloadProgress != null -> "Downloading offline (${(downloadProgress * 100).toInt()}%) • Cancel"
                isDownloaded -> "Downloaded offline • Tap to remove"
                else -> "Download for offline listening"
            }
            OshoSheetOptionRow(
                label = dlLabel,
                icon = if (isDownloaded) Icons.Default.OfflinePin else Icons.Outlined.DownloadForOffline,
                isSelected = isDownloaded || downloadProgress != null,
                onClick = {
                    showPlayerOptionsSheet = false
                    if (downloadProgress != null) showStopDownloadDialog = true else onToggleDownload()
                }
            )
            OshoSheetOptionRow(
                label = "Add to playlist",
                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                onClick = {
                    showPlayerOptionsSheet = false
                    showAddToPlaylistSheet = true
                }
            )
            OshoSheetOptionRow(
                label = "Audio output (${state.activeOutputDeviceLabel.ifBlank { "Phone" }})",
                icon = when (state.activeRouteKey) {
                    "car_bt" -> Icons.Default.BluetoothAudio
                    "headphones" -> Icons.Default.Headphones
                    else -> Icons.Default.Speaker
                },
                onClick = {
                    showPlayerOptionsSheet = false
                    onOpenOutputSwitcher()
                }
            )
            OshoSheetOptionRow(
                label = "Bookmark current position",
                icon = Icons.Outlined.BookmarkAdd,
                onClick = {
                    showPlayerOptionsSheet = false
                    val capturedMs = playbackTicks.value.positionMs.takeIf { it > 0L } ?: state.positionMs
                    bookmarkDraftTarget = ep to capturedMs
                    showBookmarkDialog = true
                }
            )
            if (state.hasVideoStreams) {
                OshoSheetOptionRow(
                    label = if (isSpotifyVideoMode) "Switch to audio mode" else "Switch to video mode",
                    icon = if (isSpotifyVideoMode) Icons.Default.GraphicEq else Icons.Default.OndemandVideo,
                    onClick = {
                        showPlayerOptionsSheet = false
                        onSetVideoMode(!isSpotifyVideoMode)
                    }
                )
                if (pipEnabled && state.isPlaying) {
                    OshoSheetOptionRow(
                        label = "Picture-in-picture",
                        icon = Icons.Default.PictureInPictureAlt,
                        onClick = {
                            showPlayerOptionsSheet = false
                            onEnterPip()
                        }
                    )
                }
                OshoSheetOptionRow(
                    label = "Video settings & quality",
                    icon = Icons.Default.Tune,
                    onClick = {
                        showPlayerOptionsSheet = false
                        showVideoSettingsSheet = true
                    }
                )
            }
            OshoSheetOptionRow(
                label = if (videoSubtitlesEnabled) "Captions on" else "Captions off",
                icon = Icons.Default.Subtitles,
                isSelected = videoSubtitlesEnabled,
                onClick = {
                    showPlayerOptionsSheet = false
                    onToggleVideoSubtitles()
                    if (!videoSubtitlesEnabled) onRequestTranscript()
                }
            )
            OshoSheetOptionRow(
                label = "View full captions",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                onClick = {
                    showPlayerOptionsSheet = false
                    onRequestTranscript()
                    showCaptionsSheet = true
                }
            )
            OshoSheetOptionRow(
                label = "Focus meditation mode",
                icon = Icons.Default.CenterFocusStrong,
                onClick = {
                    showPlayerOptionsSheet = false
                    onEnterFocusMode()
                }
            )
            if (state.chapters.size >= 2) {
                OshoSheetOptionRow(
                    label = "Chapters (${state.chapters.size})",
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    onClick = {
                        showPlayerOptionsSheet = false
                        showChaptersDialog = true
                    }
                )
            }
            OshoSheetOptionRow(
                label = if (state.loopPointAMs != null || showLoopControls) "Hide A–B repeat loop" else "A–B repeat loop",
                icon = Icons.Default.Repeat,
                isSelected = state.loopPointBMs != null || state.loopPointAMs != null,
                onClick = {
                    showPlayerOptionsSheet = false
                    showLoopControls = !showLoopControls
                }
            )
            if (state.availableAudioTracks.size > 1) {
                OshoSheetOptionRow(
                    label = "Audio language track (${state.availableAudioTracks.size})",
                    icon = Icons.Default.Translate,
                    onClick = {
                        showPlayerOptionsSheet = false
                        showAudioTrackDialog = true
                    }
                )
            }
            OshoSheetOptionRow(
                label = "Audio settings",
                icon = Icons.Default.GraphicEq,
                onClick = {
                    showPlayerOptionsSheet = false
                    showClarityDialog = true
                }
            )
            OshoSheetOptionRow(
                label = if (state.sleepTimerRemainingMs != null) "Sleep timer (${formatDuration(state.sleepTimerRemainingMs)})" else if (state.sleepAtEndOfEpisode || state.sleepAtEndOfChapter) "Sleep timer (Active)" else "Sleep timer",
                icon = Icons.Outlined.Timer,
                isSelected = state.sleepTimerRemainingMs != null || state.sleepAtEndOfEpisode || state.sleepAtEndOfChapter,
                onClick = {
                    showPlayerOptionsSheet = false
                    showSleepDialog = true
                }
            )
            OshoSheetOptionRow(
                label = "Share",
                icon = Icons.Default.Share,
                onClick = {
                    showPlayerOptionsSheet = false
                    onShareEpisodeLink()
                }
            )
            val optionCreatorSlug = episodeAbout?.creatorSeriesSlug?.takeIf { it.isNotBlank() } ?: ep.seriesSlug
            val followOptionLabel = when {
                episodeAbout?.creatorId != null -> if (isCreatorFollowedOrSaved) "Following creator" else "Follow creator"
                else -> if (isCreatorFollowedOrSaved) "Saved to Library" else "Save to Library"
            }
            OshoSheetOptionRow(
                label = followOptionLabel,
                icon = if (isCreatorFollowedOrSaved) Icons.Default.Check else Icons.Default.Add,
                isSelected = isCreatorFollowedOrSaved,
                onClick = {
                    showPlayerOptionsSheet = false
                    onToggleFollowOrSaveCreator()
                }
            )
            if (optionCreatorSlug.isNotBlank()) {
                OshoSheetOptionRow(
                    label = if (isEpOsho) "Open discourse series" else "Open podcast / channel",
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    onClick = {
                        showPlayerOptionsSheet = false
                        onOpenCreatorSeries(optionCreatorSlug)
                    }
                )
            }
        }
    }

    if (showCaptionsSheet) {
        OshoBottomSheet(
            title = "Captions",
            subtitle = cleanEditorialTitle(ep.title),
            scrollableBody = false,
            onDismiss = { showCaptionsSheet = false }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.74f)
                    .padding(horizontal = 16.dp)
            ) {
                SyncedTranscriptView(
                    transcript = matchingTranscript,
                    isLoading = isLoadingTranscript,
                    errorMessage = transcriptError,
                    onRetry = onRequestTranscript,
                    positionMs = state.positionMs,
                    playbackTicks = playbackTicks,
                    onSeekToLine = onSeek,
                    onCalibrateLine = onCalibrateTranscriptLine,
                    onShareLineQuote = { quote -> onShareQuote(quote, ep.title, ep.seriesTitle) },
                    onGenerateAiTranscript = onGenerateAiTranscript,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showVideoSettingsSheet) {
        VideoSettingsBottomSheet(
            subtitlesEnabled = videoSubtitlesEnabled,
            hasCaptions = hasTextContent,
            activeResolutionHeight = state.activeVideoResolutionHeight,
            selectedCapHeight = state.selectedVideoMaxHeight,
            largerMiniPlayerVideo = largerMiniPlayerVideo,
            pipEnabled = pipEnabled,
            onToggleSubtitles = {
                onToggleVideoSubtitles()
                if (!videoSubtitlesEnabled) onRequestTranscript()
            },
            onOpenQuality = {
                showVideoSettingsSheet = false
                showVideoQualitySheet = true
            },
            onToggleLargerMiniVideo = onSetLargerMiniPlayerVideo,
            onTogglePip = onSetPipEnabled,
            onDismiss = { showVideoSettingsSheet = false }
        )
    }

    if (showVideoQualitySheet) {
        VideoQualityBottomSheet(
            availableTracks = state.availableVideoTracks,
            selectedCapHeight = state.selectedVideoMaxHeight,
            activeHeight = state.activeVideoResolutionHeight,
            onSelectCap = onSetVideoQualityCap,
            onDismiss = { showVideoQualitySheet = false }
        )
    }

    if (showClarityDialog) {
        LaunchedEffect(showClarityDialog, state.isPlaying) {
            onRefreshDspTelemetry()
            while (isActive && state.isPlaying) {
                delay(250L)
                onRefreshDspTelemetry()
            }
        }
        GlacierModalSheet(
            title = "Audio settings",
            onDismiss = { showClarityDialog = false }
        ) {
            var clarityTab by remember { mutableStateOf("clarity") }
            OshoFilterChipRow(
                items = listOf(
                    "clarity" to "Sound & Loudness",
                    "eq" to "Equalizer (${state.eqPresetName})"
                ),
                selectedKey = clarityTab,
                onSelect = { clarityTab = it }
            )
            Spacer(Modifier.height(6.dp))
            if (clarityTab == "clarity") {
            val dsp by dspTelemetry.collectAsStateWithLifecycle()
            val hasCustomEq = state.eqBandsDb.any { abs(it) >= 0.1f }
            val dspRunning = state.clarityPreset != ClarityPreset.OFF ||
                state.centeredMonoEnabled ||
                state.loudnessMode != LoudnessMode.OFF ||
                hasCustomEq
            val anyFxOrSkipActive = dspRunning || state.skipSilenceEnabled
            val srText = if (dsp.sampleRateHz > 0) {
                "${"%.1f".format(dsp.sampleRateHz / 1000f)} kHz"
            } else {
                "Waiting"
            }
            val pipeText = when {
                !dspRunning && dsp.isOffloadMode -> "Hardware Offload Raw"
                !dspRunning -> "Bit-Exact Raw Bypass"
                dsp.isFloatPipeline -> "32-bit Float DSP"
                else -> "16-bit Studio DSP"
            }
            val levelNorm = ((dsp.outputLevelDb + 48f) / 48f).coerceIn(0f, 1f)
            var showAudioAdvanced by remember { mutableStateOf(false) }
            if (anyFxOrSkipActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    CadenceTextButton(
                        label = "Reset audio effects",
                        onClick = {
                            if (state.clarityPreset != ClarityPreset.OFF) onSelectClarityPreset(ClarityPreset.OFF)
                            if (state.centeredMonoEnabled) onToggleCenteredMono()
                            if (state.skipSilenceEnabled) onToggleSkipSilence()
                            if (state.loudnessMode != LoudnessMode.OFF) onSetLoudnessMode(LoudnessMode.OFF)
                            if (hasCustomEq) {
                                onSetCustomEq("Flat", EqPresets.PRESETS["Flat"] ?: listOf(0f, 0f, 0f, 0f, 0f))
                            }
                        },
                        color = CadenceTheme.colors.accent
                    )
                }
            }
            OshoSheetOptionRow(
                label = if (showAudioAdvanced) "Hide advanced engine details" else "Advanced engine details",
                icon = Icons.Default.Tune,
                onClick = { showAudioAdvanced = !showAudioAdvanced }
            )
            if (showAudioAdvanced) {
            Surface(
                color = OshoColors.SurfaceGroupRow,
                shape = RoundedCornerShape(OshoRadius.Control),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .border(0.6.dp, OshoColors.DividerHairline.copy(alpha = 0.72f), RoundedCornerShape(OshoRadius.Control))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${dsp.routeLabel} • $srText",
                            style = OshoTypography.meta,
                            color = OshoColors.TextSecondary
                        )
                        Text(
                            text = pipeText,
                            color = if (dspRunning) OshoColors.AccentGlow else OshoColors.TextTertiary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(OshoColors.DividerHairline.copy(alpha = 0.5f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(levelNorm)
                                    .height(4.dp)
                                    .background(if (dspRunning) OshoColors.AccentPrimary else OshoColors.TextTertiary)
                            )
                        }
                        Text(
                            text = if (dspRunning) {
                                "GR -${"%.1f".format(dsp.gainReductionDb)} dB"
                            } else {
                                "Raw Original"
                            },
                            style = OshoTypography.meta,
                            color = if (dspRunning) OshoColors.TextPrimary else OshoColors.SuccessEmerald
                        )
                    }
                }
            }
            }
            Spacer(Modifier.height(4.dp))
            ClarityPreset.entries.forEach { preset ->
                val selected = state.clarityPreset == preset
                val rowShape = RoundedCornerShape(OshoRadius.Control)
                Surface(
                    color = if (selected) OshoColors.AccentGlowSoft else OshoColors.SurfaceGroupRow,
                    shape = rowShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .border(
                            0.6.dp,
                            if (selected) OshoColors.AccentPrimary.copy(alpha = 0.65f) else OshoColors.DividerHairline.copy(alpha = 0.72f),
                            rowShape
                        )
                        .clip(rowShape)
                        .clickable { onSelectClarityPreset(preset) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.label,
                                color = if (selected) OshoColors.AccentGlow else OshoColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            )
                            Text(
                                text = preset.description,
                                style = OshoTypography.meta
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = OshoColors.AccentGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            if (state.availableAudioTracks.isNotEmpty()) {
                val activeTrack = state.availableAudioTracks.firstOrNull {
                    it.trackKey == state.activeAudioTrackKey
                } ?: state.availableAudioTracks.first()
                HorizontalDivider(
                    color = GlacierIce.copy(alpha = 0.14f),
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showClarityDialog = false
                            showAudioTrackDialog = true
                        }
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Audio language / track",
                            color = GlacierWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = activeTrack.label + if (state.availableAudioTracks.size > 1) " (${state.availableAudioTracks.size} available)" else "",
                            color = OshoColors.AccentGlow,
                            fontSize = 12.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Change language track",
                        tint = OshoColors.TextSecondary
                    )
                }
            }
            HorizontalDivider(
                color = GlacierIce.copy(alpha = 0.14f),
                modifier = Modifier.padding(vertical = 6.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleCenteredMono() }
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Centered Mono (Old Tapes)",
                        color = GlacierWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Center uneven left/right 1970s/80s cassette hiss",
                        color = GlacierIce.copy(alpha = 0.72f),
                        fontSize = 12.sp
                    )
                }
                Switch(
                    checked = state.centeredMonoEnabled,
                    onCheckedChange = { onToggleCenteredMono() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = GlacierWhite,
                        checkedTrackColor = GlacierRoyal,
                        uncheckedThumbColor = GlacierIce,
                        uncheckedTrackColor = GlacierAbyss
                    )
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val trimEnabled = state.trimSilenceMode != TrimSilenceMode.OFF
                val trimPausedForVideo = trimEnabled && state.isVideoMode && state.hasVideoStreams
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Adaptive Trim Silence",
                            color = GlacierWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (trimPausedForVideo) {
                                "Paused during video playback to keep audio & video in sync"
                            } else {
                                state.trimSilenceMode.description
                            },
                            color = if (trimPausedForVideo) OshoColors.AccentGlow else GlacierIce.copy(alpha = 0.72f),
                            fontSize = 11.5.sp
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (dsp.trimmedSilenceMs >= 1000L) {
                            Text(
                                text = "Saved ${formatDuration(dsp.trimmedSilenceMs)}",
                                color = OshoColors.SuccessEmerald,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                style = OshoTypography.tabular
                            )
                        }
                        Switch(
                            checked = trimEnabled,
                            onCheckedChange = { on ->
                                onSetTrimSilenceMode(if (on) TrimSilenceMode.GENTLE else TrimSilenceMode.OFF)
                            },
                            colors = oshoSwitchColors()
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    TrimSilenceMode.entries.forEach { mode ->
                        OshoSelectableChip(
                            label = mode.label,
                            selected = state.trimSilenceMode == mode,
                            onClick = { onSetTrimSilenceMode(mode) }
                        )
                    }
                }
            }
            } else {
            val eqContext = LocalContext.current
            var autoEqQuery by remember { mutableStateOf("") }
            val autoEqProfiles = remember(eqContext) { AutoEqRepository.getProfiles(eqContext) }
            val matchingAutoEq = remember(autoEqProfiles, autoEqQuery) {
                AutoEqRepository.searchProfiles(autoEqProfiles, autoEqQuery)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Loudness Normalization",
                    color = GlacierWhite,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoudnessMode.entries.forEach { mode ->
                        OshoSelectableChip(
                            label = mode.label,
                            selected = state.loudnessMode == mode,
                            onClick = { onSetLoudnessMode(mode) }
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "10-Band EQ • ${state.eqPresetName}",
                    color = GlacierWhite,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EqPresets.PRESETS.entries.toList(), key = { it.key }) { (name, vals) ->
                        OshoSelectableChip(
                            label = name,
                            selected = state.eqPresetName == name,
                            onClick = { onSetCustomEq(name, vals) }
                        )
                    }
                }
                if (autoEqProfiles.isNotEmpty()) {
                    OutlinedTextField(
                        value = autoEqQuery,
                        onValueChange = { autoEqQuery = it },
                        placeholder = { Text("Search headphones (AutoEq: Sony XM5, AirPods...)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OshoColors.AccentPrimary,
                            unfocusedBorderColor = OshoColors.DividerHairline,
                            focusedTextColor = GlacierWhite,
                            unfocusedTextColor = GlacierWhite
                        )
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(matchingAutoEq.take(12), key = { it.name }) { hp ->
                            val sel = state.autoEqDeviceName == hp.name || state.eqPresetName == hp.name
                            Surface(
                                color = if (sel) OshoColors.AccentGlowSoft else OshoColors.SurfaceGroupRow,
                                shape = CircleShape,
                                border = androidx.compose.foundation.BorderStroke(
                                    0.6.dp,
                                    if (sel) OshoColors.AccentPrimary else OshoColors.DividerHairline
                                ),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onApplyAutoEqProfile(hp.name, hp.bands10) }
                            ) {
                                Text(
                                    text = hp.name,
                                    color = if (sel) GlacierSky else GlacierIce,
                                    fontSize = 11.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
                val normalized10 = EqPresets.normalizeBands10(state.eqBandsDb)
                EqPresets.BAND_LABELS.forEachIndexed { idx, bandLabel ->
                    val valDb = normalized10.getOrElse(idx) { 0f }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bandLabel,
                            color = GlacierIce.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            modifier = Modifier.width(34.dp)
                        )
                        Slider(
                            value = valDb,
                            onValueChange = { next ->
                                val mutable = normalized10.toMutableList()
                                mutable[idx] = next
                                onSetCustomEq("Custom", mutable)
                            },
                            valueRange = -9f..9f,
                            colors = SliderDefaults.colors(
                                thumbColor = OshoColors.AccentGlow,
                                activeTrackColor = OshoColors.AccentPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp)
                        )
                        Text(
                            text = "%+.1fdB".format(valDb),
                            color = GlacierSky,
                            fontSize = 10.5.sp,
                            style = OshoTypography.tabular,
                            modifier = Modifier.width(44.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
            }
        }
    }

    if (showAudioTrackDialog) {
        GlacierModalSheet(
            title = "Audio language & track",
            onDismiss = { showAudioTrackDialog = false }
        ) {
            Text(
                text = "Original creator audio plays first by default. Switch tracks below if an AI-dubbed or alternate language stream is available.",
                style = OshoTypography.meta,
                color = OshoColors.TextSecondary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(4.dp))
            state.availableAudioTracks.forEach { track ->
                val selected = track.trackKey == (state.activeAudioTrackKey ?: state.availableAudioTracks.firstOrNull()?.trackKey)
                val rowShape = RoundedCornerShape(OshoRadius.Control)
                Surface(
                    color = if (selected) OshoColors.AccentGlowSoft else OshoColors.SurfaceGroupRow,
                    shape = rowShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .border(
                            0.6.dp,
                            if (selected) OshoColors.AccentPrimary.copy(alpha = 0.65f) else OshoColors.DividerHairline.copy(alpha = 0.72f),
                            rowShape
                        )
                        .clip(rowShape)
                        .clickable {
                            onSelectAudioTrack(track.trackKey)
                            showAudioTrackDialog = false
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.label,
                                color = if (selected) OshoColors.AccentGlow else OshoColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            )
                            Text(
                                text = when {
                                    track.isOriginal -> "Original creator voice"
                                    track.isAutoDubbed -> "YouTube AI auto-dubbed track"
                                    else -> "Alternate / dubbed audio track"
                                },
                                style = OshoTypography.meta
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = OshoColors.AccentGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            if (state.availableAudioTracks.size <= 1) {
                Text(
                    text = "Only one audio track was provided by YouTube for this episode.",
                    style = OshoTypography.meta,
                    color = OshoColors.TextTertiary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }
    }

    if (showBookmarkDialog) {
        val (capturedEp, capturedPos) = bookmarkDraftTarget ?: (ep to (playbackTicks.value.positionMs.takeIf { it > 0L } ?: state.positionMs))
        var noteText by remember(capturedEp.slug, capturedPos) { mutableStateOf("") }
        GlacierModalSheet(
            title = "Bookmark at ${formatDuration(capturedPos)}",
            onDismiss = {
                showBookmarkDialog = false
                bookmarkDraftTarget = null
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = { Text("Add a note (optional)", color = GlacierIce.copy(alpha = 0.7f)) },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = OshoColors.SurfaceGroupRow,
                        unfocusedContainerColor = OshoColors.SurfaceCardL1,
                        focusedTextColor = OshoColors.TextPrimary,
                        unfocusedTextColor = OshoColors.TextPrimary,
                        focusedBorderColor = OshoColors.AccentGlow,
                        unfocusedBorderColor = OshoColors.DividerHairline.copy(alpha = 0.72f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OshoPrimaryButton(
                    label = "Bookmark",
                    onClick = {
                        onAddBookmarkAt(noteText, capturedEp, capturedPos)
                        showBookmarkDialog = false
                        bookmarkDraftTarget = null
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showQueueDialog) {
        val queueListState = rememberLazyListState()
        val historyListState = rememberLazyListState()
        var clearedHistorySlugs by remember { mutableStateOf<Set<String>>(emptySet()) }
        val visibleHistory = remember(state.playedHistory, clearedHistorySlugs) {
            state.playedHistory.filterNot { it.slug in clearedHistorySlugs }
        }
        var showQueueHistory by remember { mutableStateOf(false) }
        var isEditMode by remember { mutableStateOf(false) }
        val currentQueueIdx = remember(state.queue, ep.slug) {
            state.queue.indexOfFirst { it.slug == ep.slug }.coerceAtLeast(0)
        }
        val upcomingQueue = remember(state.queue, currentQueueIdx, ep.slug) {
            val rawNext = if (currentQueueIdx in state.queue.indices) {
                state.queue.drop(currentQueueIdx + 1)
            } else {
                state.queue.filter { it.slug != ep.slug }
            }
            rawNext.filter { it.slug != ep.slug }.take(14)
        }
        val displayedRecQueue = remember(state.recommendedQueue, upcomingQueue.size) {
            val recLimit = (14 - upcomingQueue.size).coerceIn(4, 14)
            state.recommendedQueue.take(recLimit)
        }
        val ticksSnapshot by playbackTicks.collectAsStateWithLifecycle()
        val sleepRemMs = ticksSnapshot.sleepTimerRemainingMs ?: state.sleepTimerRemainingMs
        val hasSleepTimer = sleepRemMs != null || state.sleepAtEndOfEpisode || state.sleepAtEndOfChapter
        val timerDockLabel = when {
            state.sleepAtEndOfEpisode -> "End Ep"
            state.sleepAtEndOfChapter -> "End Ch"
            sleepRemMs != null -> formatDuration(sleepRemMs)
            else -> "Timer"
        }

        LaunchedEffect(showQueueDialog) {
            if (state.recommendedQueue.isEmpty()) {
                onRefreshRecommendedQueue(state.queueVibeFilter)
            }
        }
        LaunchedEffect(visibleHistory.size) {
            if (visibleHistory.isEmpty() && showQueueHistory) {
                showQueueHistory = false
            }
        }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQueueDialog = false },
            sheetState = sheetState,
            containerColor = Color(0xFF121215),
            contentColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 6.dp)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f))
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            ) {
                // Header: "Queue" left + History/Edit pill right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (showQueueHistory) "Previously Played" else "Queue",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (visibleHistory.isNotEmpty()) {
                            Surface(
                                color = if (showQueueHistory) Color.White else OshoColors.SurfaceControlTint,
                                shape = CircleShape,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        showQueueHistory = !showQueueHistory
                                        if (showQueueHistory) isEditMode = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = "Previously played",
                                        tint = if (showQueueHistory) OshoColors.CanvasObsidian else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "History",
                                        color = if (showQueueHistory) OshoColors.CanvasObsidian else Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        if (!showQueueHistory) {
                            Surface(
                                color = if (isEditMode) Color.White else OshoColors.SurfaceControlTint,
                                shape = CircleShape,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .clickable { isEditMode = !isEditMode }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isEditMode) "Done" else "Manage order",
                                        color = if (isEditMode) OshoColors.CanvasObsidian else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                if (showQueueHistory) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${visibleHistory.size} recently played talks",
                            color = OshoColors.TextSecondary,
                            fontSize = 12.5.sp
                        )
                        TextButton(
                            onClick = { clearedHistorySlugs = clearedHistorySlugs + visibleHistory.map { it.slug } }
                        ) {
                            Text("Clear", color = OshoColors.DestructiveCoral, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    LazyColumn(
                        state = historyListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp, max = 420.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(visibleHistory, key = { idx, h -> "hist_${idx}_${h.slug}" }) { _, hEp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onPlayQueueItem(hEp)
                                        showQueueDialog = false
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OshoSmartFrame(
                                    imageUrl = hEp.imageUrl ?: hEp.channelAvatarUrl,
                                    sourceType = inferSourceTypeFromSlug(hEp.slug, hEp.sourceType),
                                    fallbackTitle = hEp.seriesTitle.ifBlank { hEp.title },
                                    cornerRadius = 6.dp,
                                    modifier = Modifier
                                        .width(56.dp)
                                        .height(38.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cleanEditorialTitle(hEp.title),
                                        color = Color.White,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatNonRepeatingSubtitle(hEp.title, hEp.seriesTitle, "Talk", hEp.durationText),
                                        color = OshoColors.TextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Now Playing Section
                    Text(
                        text = "Now Playing",
                        color = OshoColors.TextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OshoSmartFrame(
                            imageUrl = ep.imageUrl ?: ep.channelAvatarUrl,
                            sourceType = inferSourceTypeFromSlug(ep.slug, ep.sourceType),
                            fallbackTitle = ep.seriesTitle.ifBlank { ep.title },
                            cornerRadius = 6.dp,
                            modifier = Modifier
                                .width(56.dp)
                                .height(38.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cleanEditorialTitle(ep.title),
                                color = OshoColors.AccentGlow,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatNonRepeatingSubtitle(ep.title, ep.seriesTitle, "Talk", ep.durationText),
                                color = OshoColors.TextSecondary,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .semantics(mergeDescendants = true) {
                                    role = Role.Button
                                    contentDescription = if (state.isPlaying) "Pause ${cleanEditorialTitle(ep.title)}" else "Play ${cleanEditorialTitle(ep.title)}"
                                }
                                .clip(CircleShape)
                                .clickable { onTogglePlay() },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = Color.White,
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = OshoColors.CanvasObsidian,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        color = OshoColors.DividerHairline,
                        thickness = 0.7.dp,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    LazyColumn(
                        state = queueListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp, max = 440.dp),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 10.dp)
                    ) {
                        if (upcomingQueue.isNotEmpty()) {
                            val totalUpcomingMs = upcomingQueue.sumOf { it.durationMs.coerceAtLeast(0L) }
                            item(key = "header_next_in_queue") {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Next in Queue" +
                                                if (totalUpcomingMs > 0L) " • ${formatDuration(totalUpcomingMs)}" else "",
                                            color = OshoColors.TextSecondary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (isEditMode) {
                                            Text(
                                                text = "Clear all",
                                                color = OshoColors.DestructiveCoral,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable { onClearQueue() }
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (isEditMode && upcomingQueue.size >= 2) {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            val sortModes = listOf(
                                                "short" to "Shortest",
                                                "series" to "By Series",
                                                "diverse" to "Diverse"
                                            )
                                            items(sortModes, key = { it.first }) { (mode, label) ->
                                                Surface(
                                                    color = OshoColors.SurfaceControlTint,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable { onSortQueueUpcoming(mode) }
                                                ) {
                                                    Text(
                                                        text = label,
                                                        color = Color.White,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            itemsIndexed(
                                items = upcomingQueue,
                                key = { idx, item -> "up_${idx}_${item.slug}" }
                            ) { upIdx, qEp ->
                                val actualQueueIndex = remember(state.queue, qEp.slug) {
                                    state.queue.indexOfFirst { it.slug == qEp.slug }
                                }
                                var isDraggingRow by remember(qEp.slug) { mutableStateOf(false) }
                                var showQueueRowMenu by remember(qEp.slug) { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem()
                                        .background(if (isDraggingRow) OshoColors.SurfaceElevatedL2 else Color.Transparent)
                                        .clickable {
                                            onPlayQueueItem(qEp)
                                            showQueueDialog = false
                                        }
                                        .padding(horizontal = 20.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OshoSmartFrame(
                                        imageUrl = qEp.imageUrl ?: qEp.channelAvatarUrl,
                                        sourceType = inferSourceTypeFromSlug(qEp.slug, qEp.sourceType),
                                        fallbackTitle = qEp.seriesTitle.ifBlank { qEp.title },
                                        cornerRadius = 6.dp,
                                        modifier = Modifier
                                            .width(56.dp)
                                            .height(38.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cleanEditorialTitle(qEp.title),
                                            color = Color.White,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val baseSub = formatNonRepeatingSubtitle(qEp.title, qEp.seriesTitle, "Talk", qEp.durationText)
                                        Text(
                                            text = if (qEp.slug in state.manualQueueSlugs) "Queued • $baseSub" else baseSub,
                                            color = OshoColors.TextSecondary,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isEditMode) {
                                        var dragAccumPx by remember { mutableFloatStateOf(0f) }
                                        var dragIdx by remember(actualQueueIndex) { mutableIntStateOf(actualQueueIndex) }
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .pointerInput(qEp.slug, state.queue.size) {
                                                    detectVerticalDragGestures(
                                                        onDragStart = {
                                                            dragAccumPx = 0f
                                                            isDraggingRow = true
                                                        },
                                                        onDragEnd = { isDraggingRow = false },
                                                        onDragCancel = { isDraggingRow = false },
                                                        onVerticalDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragAccumPx += dragAmount
                                                            val stepPx = 110f
                                                            if (dragAccumPx >= stepPx && dragIdx in 1 until state.queue.lastIndex) {
                                                                onMoveQueueItem(dragIdx, dragIdx + 1)
                                                                dragIdx += 1
                                                                dragAccumPx -= stepPx
                                                            } else if (dragAccumPx <= -stepPx && dragIdx > 1) {
                                                                onMoveQueueItem(dragIdx, dragIdx - 1)
                                                                dragIdx -= 1
                                                                dragAccumPx += stepPx
                                                            }
                                                        }
                                                    )
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DragHandle,
                                                contentDescription = "Drag to reorder ${cleanEditorialTitle(qEp.title)}",
                                                tint = OshoColors.TextSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        if (upIdx > 0 && actualQueueIndex > 1) {
                                            CadenceIconButton(
                                                icon = Icons.Default.KeyboardArrowUp,
                                                contentDescription = "Move ${cleanEditorialTitle(qEp.title)} up",
                                                onClick = { onMoveQueueItem(actualQueueIndex, actualQueueIndex - 1) },
                                                tint = Color.White,
                                                iconSize = 20.dp
                                            )
                                        }
                                        if (actualQueueIndex in 0 until state.queue.lastIndex) {
                                            CadenceIconButton(
                                                icon = Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Move ${cleanEditorialTitle(qEp.title)} down",
                                                onClick = { onMoveQueueItem(actualQueueIndex, actualQueueIndex + 1) },
                                                tint = Color.White,
                                                iconSize = 20.dp
                                            )
                                        }
                                        CadenceIconButton(
                                            icon = Icons.Default.Close,
                                            contentDescription = "Remove ${cleanEditorialTitle(qEp.title)}",
                                            onClick = { onRemoveQueueItem(qEp.slug) },
                                            tint = OshoColors.DestructiveCoral,
                                            iconSize = 18.dp
                                        )
                                    } else {
                                        Box {
                                            CadenceOverflowButton(
                                                itemTitle = cleanEditorialTitle(qEp.title),
                                                expanded = showQueueRowMenu,
                                                onClick = { showQueueRowMenu = true }
                                            )
                                            DropdownMenu(
                                                expanded = showQueueRowMenu,
                                                onDismissRequest = { showQueueRowMenu = false },
                                                containerColor = OshoColors.SurfaceElevatedL2
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Manage order", color = Color.White, fontSize = 13.sp) },
                                                    onClick = {
                                                        showQueueRowMenu = false
                                                        isEditMode = true
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Seed Radio from Talk", color = Color.White, fontSize = 13.sp) },
                                                    onClick = {
                                                        showQueueRowMenu = false
                                                        onSeedRadioFromEpisode(qEp)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Not Interested", color = OshoColors.DestructiveCoral, fontSize = 13.sp) },
                                                    onClick = {
                                                        showQueueRowMenu = false
                                                        onRemoveQueueItem(qEp.slug)
                                                        onNotInterestedEpisode(qEp)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Recommended Up Next Section (Spotify + YouTube Smart Queue)
                        item(key = "header_recommended_up_next") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (upcomingQueue.isNotEmpty()) 12.dp else 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Up Next • Recommended",
                                            color = OshoColors.TextSecondary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (state.queueRecommendationReason.isNotBlank()) {
                                            Text(
                                                text = state.queueRecommendationReason,
                                                color = OshoColors.TextTertiary,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Surface(
                                        color = if (state.autoPlayRecommended) Color.White.copy(alpha = 0.14f) else OshoColors.SurfaceControlTint,
                                        shape = CircleShape,
                                        border = androidx.compose.foundation.BorderStroke(
                                            0.75.dp,
                                            if (state.autoPlayRecommended) Color.White.copy(alpha = 0.45f) else OshoColors.DividerHairline
                                        ),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onToggleAutoPlayRecommended() }
                                    ) {
                                        Text(
                                            text = if (state.autoPlayRecommended) "Autoplay ON" else "Autoplay OFF",
                                            color = if (state.autoPlayRecommended) Color.White else OshoColors.TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                // Vibe Filter Chips
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val vibeOptions = listOf(
                                        "best" to "For You",
                                        "same_speaker" to "Same Speaker",
                                        "short" to "Quick <25m",
                                        "deep" to "Deep 45m+"
                                    )
                                    items(vibeOptions, key = { it.first }) { (key, label) ->
                                        val selected = state.queueVibeFilter == key
                                        Surface(
                                            color = if (selected) Color.White else OshoColors.SurfaceControlTint,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onRefreshRecommendedQueue(key) }
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (selected) OshoColors.CanvasObsidian else OshoColors.TextSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.isLoadingRecommendedQueue && state.recommendedQueue.isEmpty()) {
                            item(key = "rec_loading") {
                                if (rememberDelayedSkeletonVisible(pending = true)) {
                                    CadenceSkeletonMediaList(
                                        count = 3,
                                        variant = SkeletonMediaVariant.QUEUE,
                                        showActionSlot = true
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(120.dp))
                                }
                            }
                        } else if (state.recommendedQueue.isEmpty()) {
                            item(key = "rec_empty") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = state.queueRecommendationReason.ifBlank {
                                            "No matching talks found for this filter yet."
                                        },
                                        color = OshoColors.TextSecondary,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (state.queueVibeFilter != "best") {
                                            OshoActionPill(
                                                label = "Switch to For You",
                                                filled = true,
                                                onClick = { onRefreshRecommendedQueue("best") }
                                            )
                                        }
                                        OshoActionPill(
                                            label = "Refresh",
                                            filled = false,
                                            icon = Icons.Default.Refresh,
                                            onClick = { onRefreshRecommendedQueue(state.queueVibeFilter) }
                                        )
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = displayedRecQueue,
                                key = { idx, r -> "rec_${idx}_${r.slug}" }
                            ) { _, recEp ->
                                var showRecMenu by remember(recEp.slug) { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onPlayRecommendedQueueItem(recEp)
                                            showQueueDialog = false
                                        }
                                        .padding(horizontal = 20.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OshoSmartFrame(
                                        imageUrl = recEp.imageUrl ?: recEp.channelAvatarUrl,
                                        sourceType = inferSourceTypeFromSlug(recEp.slug, recEp.sourceType),
                                        fallbackTitle = recEp.seriesTitle.ifBlank { recEp.title },
                                        cornerRadius = 6.dp,
                                        modifier = Modifier
                                            .width(56.dp)
                                            .height(38.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cleanEditorialTitle(recEp.title),
                                            color = Color.White,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatNonRepeatingSubtitle(recEp.title, recEp.seriesTitle, "Talk", recEp.durationText),
                                            color = OshoColors.TextSecondary,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    CadenceIconButton(
                                        icon = Icons.Default.Add,
                                        contentDescription = "Add ${cleanEditorialTitle(recEp.title)} to queue",
                                        onClick = { onPromoteRecommendedToQueue(recEp) },
                                        tint = Color.White,
                                        iconSize = 20.dp
                                    )
                                    if (isEditMode) {
                                        CadenceIconButton(
                                            icon = Icons.Default.Close,
                                            contentDescription = "Dismiss ${cleanEditorialTitle(recEp.title)}",
                                            onClick = { onDismissRecommendedFromQueue(recEp) },
                                            tint = OshoColors.TextTertiary,
                                            iconSize = 18.dp
                                        )
                                    } else {
                                        Box {
                                            CadenceOverflowButton(
                                                itemTitle = cleanEditorialTitle(recEp.title),
                                                expanded = showRecMenu,
                                                onClick = { showRecMenu = true }
                                            )
                                            DropdownMenu(
                                                expanded = showRecMenu,
                                                onDismissRequest = { showRecMenu = false },
                                                containerColor = OshoColors.SurfaceElevatedL2
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Seed Radio from Talk", color = Color.White, fontSize = 13.sp) },
                                                    onClick = {
                                                        showRecMenu = false
                                                        onSeedRadioFromEpisode(recEp)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Share Talk Link", color = Color.White, fontSize = 13.sp) },
                                                    onClick = {
                                                        showRecMenu = false
                                                        onShareEpisode(recEp)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Not Interested", color = OshoColors.DestructiveCoral, fontSize = 13.sp) },
                                                    onClick = {
                                                        showRecMenu = false
                                                        onDismissRecommendedFromQueue(recEp)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom 3-Button Action Dock (Shuffle · Repeat · Timer)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QueueBottomDockTile(
                            icon = Icons.Default.Shuffle,
                            label = "Shuffle",
                            active = state.isQueueShuffled,
                            onClick = onShuffleQueue,
                            modifier = Modifier.weight(1f)
                        )
                        val repeatIcon = if (state.repeatMode == QueueRepeatMode.ONE) {
                            Icons.Default.RepeatOne
                        } else {
                            Icons.Default.Repeat
                        }
                        val repeatLabel = when (state.repeatMode) {
                            QueueRepeatMode.OFF -> "Repeat"
                            QueueRepeatMode.ALL -> "Repeat All"
                            QueueRepeatMode.ONE -> "Repeat 1"
                        }
                        QueueBottomDockTile(
                            icon = repeatIcon,
                            label = repeatLabel,
                            active = state.repeatMode != QueueRepeatMode.OFF,
                            onClick = onToggleRepeatMode,
                            modifier = Modifier.weight(1f)
                        )
                        QueueBottomDockTile(
                            icon = Icons.Outlined.Timer,
                            label = timerDockLabel,
                            active = hasSleepTimer,
                            onClick = {
                                showQueueDialog = false
                                showSleepDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showAddToPlaylistSheet) {
        OshoAddToPlaylistSheet(
            playlists = customPlaylists,
            existingPlaylistIds = existingPlaylistIdsForCurrentEpisode,
            multiToggleMode = true,
            onSelectPlaylist = { pid -> onAddToPlaylist(pid, ep) },
            onCreatePlaylist = { name -> onCreatePlaylistWithEpisode(name, ep) },
            onDismiss = { showAddToPlaylistSheet = false }
        )
    }

    if (showChaptersDialog && state.chapters.size >= 2) {
        val ticks by playbackTicks.collectAsStateWithLifecycle()
        val liveChapterPos = if (ticks.positionMs > 0L) ticks.positionMs else state.positionMs
        val episodeTotalMs = if (ticks.durationMs > 0L) ticks.durationMs else state.durationMs
        val activeChapterIdx = remember(state.chapters, liveChapterPos) {
            state.chapters.indexOfLast { liveChapterPos >= it.startPositionMs }.coerceAtLeast(0)
        }
        val chaptersListState = rememberLazyListState()
        LaunchedEffect(showChaptersDialog) {
            if (activeChapterIdx > 1) {
                runCatching { chaptersListState.scrollToItem((activeChapterIdx - 1).coerceAtLeast(0)) }
            }
        }
        OshoBottomSheet(
            title = "Chapters",
            subtitle = "${state.chapters.size} chapters",
            onDismiss = { showChaptersDialog = false }
        ) {
            LazyColumn(
                state = chaptersListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(
                    items = state.chapters,
                    key = { idx, item -> "chap_${idx}_${item.startPositionMs}" }
                ) { index, chap ->
                    val nextStart = state.chapters.getOrNull(index + 1)?.startPositionMs
                        ?: episodeTotalMs.takeIf { it > chap.startPositionMs }
                        ?: Long.MAX_VALUE
                    val isCurrentChapter = liveChapterPos >= chap.startPositionMs && liveChapterPos < nextStart
                    val chapterDurMs = when {
                        chap.durationMs > 0L -> chap.durationMs
                        nextStart != Long.MAX_VALUE -> (nextStart - chap.startPositionMs).coerceAtLeast(0L)
                        else -> 0L
                    }
                    val chapterLenLabel = when {
                        chapterDurMs >= 3_600_000L -> "${chapterDurMs / 3_600_000L}h ${(chapterDurMs % 3_600_000L) / 60_000L}m"
                        chapterDurMs >= 60_000L -> "${(chapterDurMs / 60_000L).coerceAtLeast(1)}min"
                        chapterDurMs >= 1_000L -> "${chapterDurMs / 1_000L}sec"
                        chap.durationText.isNotBlank() -> chap.durationText
                        else -> ""
                    }
                    val chapterMeta = buildString {
                        if (chapterLenLabel.isNotBlank()) append(chapterLenLabel)
                        val startLabel = formatDuration(chap.startPositionMs)
                        if (isNotEmpty()) append(" • ")
                        append(startLabel)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isCurrentChapter) OshoColors.AccentGlowSoft else Color.Transparent)
                            .clickable {
                                onSeek(chap.startPositionMs)
                                showChaptersDialog = false
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 64.dp, height = 38.dp)
                                .clip(RoundedCornerShape(6.dp))
                        ) {
                            DiscourseArtwork(
                                imageUrl = chap.imageUrl ?: state.currentEpisode?.imageUrl,
                                sourceType = state.currentEpisode?.sourceType ?: ContentSource.YOUTUBE_VIDEO,
                                fallbackTitle = chap.title,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 6
                            )
                            if (isCurrentChapter) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(OshoColors.CanvasObsidian.copy(alpha = 0.56f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AnimatedEqualizerBars(isPlaying = state.isPlaying, color = OshoColors.AccentGlow)
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chap.title,
                                color = if (isCurrentChapter) OshoColors.AccentGlow else OshoColors.TextPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = if (isCurrentChapter) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 19.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = chapterMeta,
                                color = if (isCurrentChapter) OshoColors.AccentGlow.copy(alpha = 0.85f) else OshoColors.TextSecondary,
                                fontSize = 12.sp,
                                style = OshoTypography.tabular,
                                maxLines = 1
                            )
                        }
                        Icon(
                            imageVector = if (isCurrentChapter && state.isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
                            contentDescription = "Jump to chapter",
                            tint = if (isCurrentChapter) OshoColors.AccentGlow else OshoColors.TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleDockCell(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            color = if (active) Color.White else OshoColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            style = OshoTypography.tabular,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        if (active) {
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

@Composable
private fun NowPlayingSleepButton(
    playbackTicks: StateFlow<PlaybackTickState>,
    sleepAtEndOfEpisode: Boolean,
    shakeExtendArmed: Boolean,
    onClick: () -> Unit
) {
    val ticks by playbackTicks.collectAsStateWithLifecycle()
    val rem = ticks.sleepTimerRemainingMs
    val sleepActive = rem != null || sleepAtEndOfEpisode || shakeExtendArmed
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 40.dp)
            .clip(CircleShape)
            .background(if (sleepActive) OshoColors.AccentGlowSoft else Color.Transparent)
            .then(
                if (sleepActive) Modifier.border(0.7.dp, OshoColors.AccentPrimary.copy(alpha = 0.55f), CircleShape)
                else Modifier
            )
            .oshoPressClickable(pressedScale = 0.90f, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Timer,
                contentDescription = "Sleep Timer",
                tint = if (sleepActive) OshoColors.AccentGlow else OshoColors.TextPrimary,
                modifier = Modifier.size(25.dp)
            )
            if (sleepActive) {
                val sleepBadge = when {
                    rem != null -> formatDuration(rem)
                    sleepAtEndOfEpisode -> "End"
                    else -> "On"
                }
                Text(
                    text = sleepBadge,
                    color = OshoColors.AccentGlow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    style = OshoTypography.tabular
                )
            }
        }
    }
}

@Composable
fun FocusModeOverlay(
    state: PlayerUiState,
    onTogglePlay: () -> Unit,
    onRetryPlayback: () -> Unit = onTogglePlay,
    onClearError: () -> Unit = {},
    onSkipBack: () -> Unit,
    onSkipForward: () -> Unit,
    onQuickBookmark: () -> Unit,
    onExitFocus: () -> Unit,
    playbackTicks: StateFlow<PlaybackTickState> = remember { MutableStateFlow(PlaybackTickState()) }
) {
    val ep = state.currentEpisode ?: return
    val reducedMotion = LocalReducedMotion.current
    val ticks by playbackTicks.collectAsStateWithLifecycle()
    val livePos = if (ticks.positionMs > 0L) ticks.positionMs else state.positionMs
    val liveDur = (if (ticks.durationMs > 0L) ticks.durationMs else state.durationMs).coerceAtLeast(1L)
    val dur = liveDur
    val remaining = (dur - livePos).coerceAtLeast(0L)
    val progress = (livePos.toFloat() / dur).coerceIn(0f, 1f)

    val effectiveArt = ep.imageUrl?.takeIf { it.isNotBlank() }
    val paletteColors = rememberDynamicArtworkColors(effectiveArt)
    val ambientBg by animateColorAsState(
        targetValue = paletteColors[0],
        animationSpec = tween(if (reducedMotion) 0 else 420),
        label = "focusBg"
    )

    val haloAlpha = if (state.isPlaying && !reducedMotion) {
        val breatheTransition = rememberInfiniteTransition(label = "focus_breathe")
        val animAlpha by breatheTransition.animateFloat(
            initialValue = 0.08f,
            targetValue = 0.16f,
            animationSpec = infiniteRepeatable(
                animation = tween(2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "focus_halo_alpha"
        )
        animAlpha
    } else {
        0.10f
    }
    var bellIntervalMin by remember { mutableIntStateOf(0) }
    LaunchedEffect(bellIntervalMin, state.isPlaying) {
        if (bellIntervalMin > 0 && state.isPlaying) {
            while (true) {
                kotlinx.coroutines.delay(bellIntervalMin * 60_000L)
                runCatching {
                    val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 38)
                    tg.startTone(android.media.ToneGenerator.TONE_PROP_BEEP2, 260)
                }
            }
        }
    }

    val focusDragY = remember { Animatable(0f) }
    val focusScope = rememberCoroutineScope()
    val focusDensity = LocalDensity.current
    val focusDismissPx = with(focusDensity) { 130.dp.toPx() }
    val focusDragProgress = (focusDragY.value / (focusDismissPx * 2f)).coerceIn(0f, 1f)

    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (!reducedMotion && playPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else CadenceTheme.motion.pressMs, easing = OshoMotion.CrispEase),
        label = "focus_play_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, if (reducedMotion) 0 else focusDragY.value.roundToInt()) }
            .graphicsLayer {
                if (!reducedMotion) {
                    alpha = 1f - (focusDragProgress * 0.22f)
                }
            }
            .background(OshoColors.CanvasObsidian)
            .pointerInput(reducedMotion) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        focusScope.launch {
                            focusDragY.snapTo((focusDragY.value + dragAmount).coerceAtLeast(0f))
                        }
                    },
                    onDragEnd = {
                        focusScope.launch {
                            if (focusDragY.value >= focusDismissPx) {
                                onExitFocus()
                            } else {
                                focusDragY.animateTo(
                                    0f,
                                    if (reducedMotion) tween(0) else OshoMotion.DetentSpring
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        focusScope.launch { focusDragY.snapTo(0f) }
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            lerp(CadenceTheme.colors.canvas, ambientBg, 0.16f),
                            CadenceTheme.colors.canvas,
                            CadenceTheme.colors.canvas
                        )
                    )
                )
        )
        if (state.isPlaying && !reducedMotion) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                var auraSizePx by remember { mutableStateOf(androidx.compose.ui.unit.IntSize(800, 1200)) }
                val shaderTime by rememberInfiniteTransition(label = "agsl_time").animateFloat(
                    initialValue = 0f,
                    targetValue = 6.283185f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(11_000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "shader_t"
                )
                val fluidShader = remember {
                    runCatching {
                        RuntimeShader(
                            """
                            uniform float2 uRes;
                            uniform float uTime;
                            uniform float3 uColor;
                            half4 main(float2 fragCoord) {
                                float2 uv = fragCoord / max(uRes, float2(1.0));
                                float2 p = uv - float2(0.5, 0.48);
                                float d = length(p);
                                float wave = 0.5 + 0.5 * sin(uTime + p.x * 3.1 + p.y * 2.4);
                                float glow = exp(-d * 3.8) * (0.20 + 0.14 * wave);
                                return half4(uColor * glow, glow);
                            }
                            """.trimIndent()
                        )
                    }.getOrNull()
                }
                if (fluidShader != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { auraSizePx = it }
                            .background(
                                brush = run {
                                    fluidShader.setFloatUniform(
                                        "uRes",
                                        auraSizePx.width.toFloat().coerceAtLeast(1f),
                                        auraSizePx.height.toFloat().coerceAtLeast(1f)
                                    )
                                    fluidShader.setFloatUniform("uTime", shaderTime)
                                    fluidShader.setFloatUniform(
                                        "uColor",
                                        GlacierSky.red,
                                        GlacierSky.green,
                                        GlacierSky.blue
                                    )
                                    ShaderBrush(fluidShader)
                                }
                            )
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(280.dp)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    GlacierSky.copy(alpha = haloAlpha),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Clean Unboxed Spotify Header for Focus Mode
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state.isPlaying) OshoColors.AccentGlow else Color.White.copy(alpha = 0.4f))
                    )
                    Text(
                        text = "FOCUS MODE",
                        color = Color.White.copy(alpha = 0.88f),
                        style = OshoTypography.microBadge,
                        letterSpacing = 1.4.sp
                    )
                }

                val sleepRem = ticks.sleepTimerRemainingMs
                val sleepTag = when {
                    sleepRem != null -> formatDuration(sleepRem)
                    state.sleepAtEndOfChapter -> "End of Ch"
                    state.sleepAtEndOfEpisode -> "End of Ep"
                    else -> null
                }
                if (sleepTag != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Outlined.Timer, contentDescription = null, tint = OshoColors.AccentGlow, modifier = Modifier.size(16.dp))
                        Text(
                            text = sleepTag,
                            color = OshoColors.AccentGlow,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = OshoTypography.tabular
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription = "Exit focus mode"
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onExitFocus() }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Text("Exit", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Typography-first centerpiece with slim hairline timer bar
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
            ) {
                Text(
                    text = ep.seriesTitle.ifBlank { "Cadence" },
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = ep.title,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = 31.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(20.dp))
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .border(1.5.dp, OshoColors.IceCyanTint.copy(alpha = if (state.isPlaying) 0.42f else 0.18f), CircleShape)
                        .padding(8.dp)
                        .border(1.dp, OshoColors.AccentGlow.copy(alpha = if (state.isPlaying) 0.75f else 0.30f), CircleShape)
                        .background(OshoColors.AccentGlowSoft.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formatDuration(livePos),
                            color = OshoColors.MintFrost,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            style = OshoTypography.tabular
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "-${formatDuration(remaining)} left",
                            color = OshoColors.IceCyanTint.copy(alpha = 0.82f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            style = OshoTypography.tabular
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(OshoColors.DividerHairline)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(OshoColors.AccentPrimary, OshoColors.AccentGlow)
                                )
                            )
                    )
                }
            }

            // Proportional borderless controls (matching NowPlayingSheet, no heavy 2019 circles)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(0.84f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                contentDescription = "Rewind ${state.skipBackSec} seconds"
                            }
                            .clip(CircleShape)
                            .clickable { onSkipBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        OshoSkipIcon(
                            isForward = false,
                            seconds = state.skipBackSec,
                            tint = Color.White.copy(alpha = 0.92f),
                            size = 38.dp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .graphicsLayer {
                                scaleX = playScale
                                scaleY = playScale
                            }
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                contentDescription = when {
                                    state.isBuffering -> "Buffering ${ep.title}"
                                    state.isPlaying -> "Pause ${ep.title}"
                                    else -> "Play ${ep.title}"
                                }
                            }
                            .clip(CircleShape)
                            .background(GlacierWhite)
                            .clickable(interactionSource = playInteraction, indication = null) {
                                onTogglePlay()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        OshoPlayPauseMorphIcon(
                            isPlaying = state.isPlaying,
                            color = OshoColors.CanvasObsidian,
                            size = 34.dp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                contentDescription = "Forward ${state.skipForwardSec} seconds"
                            }
                            .clip(CircleShape)
                            .clickable { onSkipForward() },
                        contentAlignment = Alignment.Center
                    ) {
                        OshoSkipIcon(
                            isForward = true,
                            seconds = state.skipForwardSec,
                            tint = Color.White.copy(alpha = 0.92f),
                            size = 38.dp
                        )
                    }
                }

                // Clean Unboxed Bookmark + Meditation Interval Bell Actions
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onQuickBookmark()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, tint = GlacierSky, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Mark Moment • ${formatDuration(state.positionMs)}",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                    Surface(
                        color = if (bellIntervalMin > 0) Color.White.copy(alpha = 0.16f) else OshoColors.SurfaceControlTint,
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                bellIntervalMin = when (bellIntervalMin) {
                                    0 -> 5
                                    5 -> 10
                                    10 -> 15
                                    else -> 0
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsNone,
                                contentDescription = "Interval chime",
                                tint = if (bellIntervalMin > 0) Color.White else OshoColors.TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (bellIntervalMin > 0) "Bell ${bellIntervalMin}m" else "Bell Off",
                                color = if (bellIntervalMin > 0) Color.White else OshoColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlacierModalSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    OshoBottomSheet(
        title = title,
        onDismiss = onDismiss,
        content = content
    )
}

@Composable
private fun GlacierModalRow(
    label: String,
    isSelected: Boolean,
    accentText: Boolean = false,
    onClick: () -> Unit
) {
    OshoSheetOptionRow(
        label = label,
        isSelected = isSelected,
        destructive = accentText,
        onClick = onClick
    )
}

@Composable
private fun TopModeSegment(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val segBg by animateColorAsState(
        targetValue = if (selected) OshoColors.SurfaceElevatedL2 else Color.Transparent,
        animationSpec = tween(220, easing = OshoMotion.CrispEase),
        label = "seg_bg"
    )
    val segTextColor by animateColorAsState(
        targetValue = if (selected) OshoColors.TextPrimary else OshoColors.TextSecondary,
        animationSpec = tween(200),
        label = "seg_txt"
    )
    Row(
        modifier = Modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .background(segBg)
            .then(
                if (selected) Modifier.border(0.6.dp, OshoColors.DividerHairline, CircleShape)
                else Modifier
            )
            .oshoPressClickable(pressedScale = 0.94f) { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = segTextColor,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = segTextColor,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun PlayerUtilityPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isActive) OshoColors.AccentGlowSoft else OshoColors.SurfaceCardL1,
        animationSpec = tween(180),
        label = "pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) OshoColors.AccentPrimary.copy(alpha = 0.65f) else OshoColors.DividerHairline.copy(alpha = 0.72f),
        animationSpec = tween(180),
        label = "pill_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) GlacierSky else GlacierWhite,
        animationSpec = tween(180),
        label = "pill_icon"
    )
    val textColor by animateColorAsState(
        targetValue = if (isActive) GlacierWhite else GlacierIce,
        animationSpec = tween(180),
        label = "pill_text"
    )
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(bgColor)
            .border(width = if (isActive) 1.dp else 0.8.dp, color = borderColor, shape = shape)
            .clickable { onClick() }
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = textColor,
            fontSize = 11.5.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun MiniPlayerBarPreview() {
    CadenceTheme {
        MiniPlayerBar(
            state = PlayerUiState(
                currentEpisode = com.oshostream.app.data.model.DiscourseEpisode(
                    "sample-discourse-01",
                    "sample-series",
                    "Sample Discourse",
                    "Inner Silence 01",
                    1,
                    "01:39:34",
                    5_974_000L,
                    "",
                    null
                ),
                isPlaying = true,
                positionMs = 1_800_000L,
                durationMs = 5_974_000L,
                sleepTimerRemainingMs = 900_000L
            ),
            onTogglePlay = {},
            onQuickBookmark = {},
            onPrevious = {},
            onNext = {},
            onExpand = {}
        )
    }
}

@Composable
private fun QueueBottomDockTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (active) Color.White else Color(0xFF1D1D22),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) OshoColors.CanvasObsidian else Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                color = if (active) OshoColors.CanvasObsidian else Color.White,
                fontSize = 11.5.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
