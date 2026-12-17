package com.oshostream.app.player

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import coil.compose.AsyncImage
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.cleanEditorialTitle
import com.oshostream.app.ui.util.formatDuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Renders an OxygenOS 15-compatible Dynamic Island floating capsule around the top
 * camera punch-hole that expands on tap into a Spotify-style control & quick-switch card.
 */
class LiveCapsuleOverlayController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private var rootFrame: TouchInterceptFrame? = null
    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val expandedState = mutableStateOf(false)
    private var observerJob: Job? = null

    internal data class CutoutGeometry(
        val hasCenteredCutout: Boolean,
        val cutoutWidthDp: Dp,
        val pillHeightDp: Dp,
        val collapsedTopPx: Int,
        val expandedTopPx: Int,
        val expandedWidthPx: Int
    )

    private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

        fun resume() {
            savedStateController.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun destroy() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
    }

    private class TouchInterceptFrame(
        context: Context,
        private val onOutsideTouch: () -> Unit
    ) : FrameLayout(context) {
        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                onOutsideTouch()
            }
            return super.dispatchTouchEvent(ev)
        }
    }

    fun start() {
        if (observerJob?.isActive == true) return
        observerJob = scope.launch {
            combine(LiveCapsuleBridge.shouldShowFlow, LiveCapsuleBridge.permissionPulse) { shouldShow, _ ->
                shouldShow && canDrawOverlays()
            }.collectLatest { visibleNow ->
                if (visibleNow) {
                    attachOverlayIfNeeded()
                } else {
                    detachOverlay()
                }
            }
        }
    }

    fun canDrawOverlays(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }

    private fun computeCutoutGeometry(): CutoutGeometry {
        val wm = windowManager
        val dm = context.resources.displayMetrics
        val density = dm.density.coerceAtLeast(1f)
        val screenW = dm.widthPixels.coerceAtLeast(720)
        val fallbackStatusPx = runCatching {
            val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (resId > 0) context.resources.getDimensionPixelSize(resId) else (32f * density).roundToInt()
        }.getOrDefault((32f * density).roundToInt())

        var centeredCutout = false
        var cutoutW = 0f
        var collapsedTop = (6f * density).roundToInt()
        var pillH = 30f
        var statusTop = fallbackStatusPx

        if (wm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val metrics = wm.maximumWindowMetrics
                val insets = metrics.windowInsets
                val statusInsets = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars())
                if (statusInsets.top > 0) statusTop = statusInsets.top
                val cutout = insets.displayCutout
                if (cutout != null && cutout.boundingRects.isNotEmpty()) {
                    val topCenterRect = cutout.boundingRects.firstOrNull { rect ->
                        rect.top <= statusTop + (12 * density) &&
                            abs(rect.centerX() - (metrics.bounds.width() / 2f)) < metrics.bounds.width() * 0.16f
                    }
                    if (topCenterRect != null) {
                        centeredCutout = true
                        cutoutW = (topCenterRect.width() / density).coerceIn(18f, 56f)
                        val rectH = (topCenterRect.height() / density).coerceIn(22f, 40f)
                        pillH = (rectH + 4f).coerceIn(28f, 36f)
                        val extraH = ((pillH * density) - topCenterRect.height()).coerceAtLeast(0f)
                        collapsedTop = (topCenterRect.top - extraH * 0.5f).roundToInt().coerceAtLeast((2f * density).roundToInt())
                    }
                }
            }
        }

        val expandedW = minOf((screenW * 0.94f).roundToInt(), (388f * density).roundToInt())
        val expandedTop = statusTop + (6f * density).roundToInt()

        return CutoutGeometry(
            hasCenteredCutout = centeredCutout,
            cutoutWidthDp = if (centeredCutout) cutoutW.dp else 0.dp,
            pillHeightDp = pillH.dp,
            collapsedTopPx = collapsedTop,
            expandedTopPx = expandedTop,
            expandedWidthPx = expandedW
        )
    }

    private fun baseWindowFlags(expanded: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (expanded) {
            flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        }
        return flags
    }

    private fun attachOverlayIfNeeded() {
        val wm = windowManager ?: return
        if (rootFrame != null) return

        expandedState.value = false
        val geo = computeCutoutGeometry()
        val owner = OverlayLifecycleOwner()
        owner.resume()

        val frame = TouchInterceptFrame(context) {
            if (expandedState.value) {
                expandedState.value = false
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            baseWindowFlags(expanded = false),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = geo.collapsedTopPx
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val cv = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val snap by LiveCapsuleBridge.snapshot.collectAsStateWithLifecycle()
                val isExpanded by expandedState
                LaunchedEffect(isExpanded) {
                    updateWindowLayout(isExpanded)
                }
                LiveCapsuleOverlayRoot(
                    snapshot = snap,
                    geometry = geo,
                    isExpanded = isExpanded,
                    onExpand = { expandedState.value = true },
                    onCollapse = { expandedState.value = false },
                    onDismissPill = {
                        expandedState.value = false
                        LiveCapsuleBridge.dismissForCurrentEpisode()
                    },
                    onOpenApp = {
                        expandedState.value = false
                        LiveCapsuleBridge.openNowPlaying(context)
                    },
                    onTogglePlayPause = {
                        val del = LiveCapsuleBridge.getDelegate()
                        if (del != null) {
                            del.togglePlayPause()
                        } else {
                            OshoPlaybackService.activeExoPlayer?.let { p ->
                                if (p.isPlaying || p.playWhenReady) p.pause() else p.play()
                            }
                        }
                    },
                    onSeekTo = { pos ->
                        val del = LiveCapsuleBridge.getDelegate()
                        if (del != null) {
                            del.seekTo(pos)
                        } else {
                            OshoPlaybackService.activeExoPlayer?.seekTo(pos)
                        }
                    },
                    onSkipBack = {
                        val del = LiveCapsuleBridge.getDelegate()
                        if (del != null) del.skipBackward()
                        else OshoPlaybackService.activeExoPlayer?.seekBack()
                    },
                    onSkipForward = {
                        val del = LiveCapsuleBridge.getDelegate()
                        if (del != null) del.skipForward()
                        else OshoPlaybackService.activeExoPlayer?.seekForward()
                    },
                    onCycleSpeed = { LiveCapsuleBridge.getDelegate()?.cycleSpeed() },
                    onSaveBookmark = { LiveCapsuleBridge.getDelegate()?.saveQuickBookmark() },
                    onPlayTile = { ep ->
                        LiveCapsuleBridge.getDelegate()?.playQuickTile(ep)
                    }
                )
            }
        }

        frame.setViewTreeLifecycleOwner(owner)
        frame.setViewTreeSavedStateRegistryOwner(owner)
        frame.addView(
            cv,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        runCatching {
            wm.addView(frame, params)
            rootFrame = frame
            composeView = cv
            lifecycleOwner = owner
            layoutParams = params
        }.onFailure {
            runCatching { owner.destroy() }
        }
    }

    private fun updateWindowLayout(expanded: Boolean) {
        val wm = windowManager ?: return
        val frame = rootFrame ?: return
        val params = layoutParams ?: return
        val geo = computeCutoutGeometry()
        params.width = if (expanded) geo.expandedWidthPx else WindowManager.LayoutParams.WRAP_CONTENT
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        params.y = if (expanded) geo.expandedTopPx else geo.collapsedTopPx
        params.flags = baseWindowFlags(expanded)
        runCatching { wm.updateViewLayout(frame, params) }
    }

    private fun detachOverlay() {
        expandedState.value = false
        val frame = rootFrame ?: return
        rootFrame = null
        val cv = composeView
        composeView = null
        val owner = lifecycleOwner
        lifecycleOwner = null
        layoutParams = null

        runCatching { cv?.disposeComposition() }
        runCatching { owner?.destroy() }
        runCatching {
            if (frame.isAttachedToWindow) {
                windowManager?.removeViewImmediate(frame)
            }
        }
    }

    fun destroy() {
        observerJob?.cancel()
        observerJob = null
        detachOverlay()
    }
}

@Composable
private fun LiveCapsuleOverlayRoot(
    snapshot: LiveCapsuleBridge.Snapshot,
    geometry: LiveCapsuleOverlayController.CutoutGeometry,
    isExpanded: Boolean,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onDismissPill: () -> Unit,
    onOpenApp: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipBack: () -> Unit,
    onSkipForward: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSaveBookmark: () -> Unit,
    onPlayTile: (com.oshostream.app.data.model.DiscourseEpisode) -> Unit
) {
    if (snapshot.episode == null) return

    Box(
        modifier = Modifier.padding(bottom = 8.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedContent(
            targetState = isExpanded,
            transitionSpec = {
                if (targetState) {
                    (fadeIn(tween(160, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 0.86f,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                        )) togetherWith fadeOut(tween(110))
                } else {
                    (fadeIn(tween(150)) +
                        scaleIn(
                            initialScale = 1.06f,
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium)
                        )) togetherWith (fadeOut(tween(110)) + scaleOut(targetScale = 0.88f, animationSpec = tween(110)))
                }
            },
            label = "live_capsule_morph"
        ) { expanded ->
            if (!expanded) {
                CollapsedPunchHolePill(
                    snapshot = snapshot,
                    cutoutWidthDp = geometry.cutoutWidthDp,
                    hasCenteredCutout = geometry.hasCenteredCutout,
                    pillHeightDp = geometry.pillHeightDp,
                    onTap = onExpand,
                    onSwipeDismiss = onDismissPill
                )
            } else {
                ExpandedSpotifyLiveCard(
                    snapshot = snapshot,
                    onCollapse = onCollapse,
                    onOpenApp = onOpenApp,
                    onTogglePlayPause = onTogglePlayPause,
                    onSeekTo = onSeekTo,
                    onSkipBack = onSkipBack,
                    onSkipForward = onSkipForward,
                    onCycleSpeed = onCycleSpeed,
                    onSaveBookmark = onSaveBookmark,
                    onPlayTile = onPlayTile
                )
            }
        }
    }
}

@Composable
private fun CollapsedPunchHolePill(
    snapshot: LiveCapsuleBridge.Snapshot,
    cutoutWidthDp: Dp,
    hasCenteredCutout: Boolean,
    pillHeightDp: Dp,
    onTap: () -> Unit,
    onSwipeDismiss: () -> Unit
) {
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val animatedX by animateFloatAsState(
        targetValue = dragOffsetX,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "pill_drag_x"
    )
    val dismissAlpha = (1f - (abs(animatedX) / 140f)).coerceIn(0.35f, 1f)

    Surface(
        shape = CircleShape,
        color = Color(0xFF090A0D),
        border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.18f)),
        shadowElevation = 10.dp,
        modifier = Modifier
            .height(pillHeightDp)
            .offset { IntOffset(animatedX.roundToInt(), 0) }
            .alpha(dismissAlpha)
            .pointerInput(snapshot.episode?.slug) {
                detectTapGestures(onTap = { onTap() })
            }
            .pointerInput(snapshot.episode?.slug) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        dragOffsetX += dragAmount
                    },
                    onDragEnd = {
                        if (abs(dragOffsetX) > 110f) {
                            onSwipeDismiss()
                        }
                        dragOffsetX = 0f
                    },
                    onDragCancel = { dragOffsetX = 0f }
                )
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size((pillHeightDp - 8.dp).coerceAtLeast(18.dp))
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                if (!snapshot.artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = snapshot.artworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            if (hasCenteredCutout && cutoutWidthDp > 0.dp) {
                // Leave crisp clearance directly over the selfie camera lens
                Spacer(modifier = Modifier.width(cutoutWidthDp + 14.dp))
            } else {
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = cleanEditorialTitle(snapshot.title).take(16),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 96.dp)
                )
                Spacer(modifier = Modifier.width(7.dp))
            }

            CapsuleEqualizerBars(isPlaying = snapshot.isPlaying)
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = formatDuration(snapshot.positionMs),
                color = if (snapshot.isPlaying) Color.White else Color.White.copy(alpha = 0.65f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                style = OshoTypography.tabular,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(3.dp))
        }
    }
}

@Composable
private fun CapsuleEqualizerBars(isPlaying: Boolean) {
    val barColor = if (isPlaying) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.55f)
    if (!isPlaying) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(12.dp)
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(2.2.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }
        return
    }

    val inf = rememberInfiniteTransition(label = "capsule_eq")
    val b1 by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val b2 by inf.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(360, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val b3 by inf.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(490, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq3"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(12.dp)
    ) {
        listOf(b1, b2, b3).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.2.dp)
                    .height((11f * frac).dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun ExpandedSpotifyLiveCard(
    snapshot: LiveCapsuleBridge.Snapshot,
    onCollapse: () -> Unit,
    onOpenApp: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipBack: () -> Unit,
    onSkipForward: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSaveBookmark: () -> Unit,
    onPlayTile: (com.oshostream.app.data.model.DiscourseEpisode) -> Unit
) {
    val dur = snapshot.durationMs.coerceAtLeast(1L)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFrac by remember { mutableFloatStateOf(0f) }
    val liveFrac = (snapshot.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    val shownFrac = if (isScrubbing) scrubFrac else liveFrac
    val shownPosMs = (shownFrac.toDouble() * dur.toDouble()).toLong().coerceIn(0L, dur)
    val remainingMs = (dur - shownPosMs).coerceAtLeast(0L)

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color(0xFF141519),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 22.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF1C1E26),
                            Color(0xFF121318)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Header: Artwork + Title/Speaker + Output badge & Collapse
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenApp() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!snapshot.artworkUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = snapshot.artworkUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Headphones,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = cleanEditorialTitle(snapshot.title),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, velocity = 28.dp)
                        )
                        Text(
                            text = snapshot.subtitle.ifBlank { "Cadence" },
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onCollapse() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Collapse capsule",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // 2. Scrubbing progress bar + timestamps
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Slider(
                    value = shownFrac,
                    onValueChange = { next ->
                        isScrubbing = true
                        scrubFrac = next.coerceIn(0f, 1f)
                    },
                    onValueChangeFinished = {
                        onSeekTo((scrubFrac.toDouble() * dur.toDouble()).toLong().coerceIn(0L, dur))
                        isScrubbing = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDuration(shownPosMs),
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 11.sp,
                        style = OshoTypography.tabular
                    )
                    Text(
                        text = "-${formatDuration(remainingMs)}",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 11.sp,
                        style = OshoTypography.tabular
                    )
                }
            }

            // 3. 5-Button Transport Bar (matching Spotify Live Alerts controls)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Speed cycle / Output route quick chip
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onCycleSpeed() }
                ) {
                    val speedStr = if (abs(snapshot.playbackSpeed - snapshot.playbackSpeed.roundToInt()) < 0.01f) {
                        "${snapshot.playbackSpeed.roundToInt()}.0×"
                    } else {
                        "${snapshot.playbackSpeed}×"
                    }
                    Text(
                        text = speedStr,
                        color = if (abs(snapshot.playbackSpeed - 1.0f) > 0.02f) OshoColors.AccentGlow else Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        style = OshoTypography.tabular,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSkipBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Replay10,
                        contentDescription = "Skip back",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { onTogglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    if (snapshot.isBuffering && !snapshot.isPlaying && snapshot.positionMs == 0L) {
                        CircularProgressIndicator(
                            color = Color(0xFF101114),
                            strokeWidth = 2.4.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (snapshot.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (snapshot.isPlaying) "Pause" else "Play",
                            tint = Color(0xFF101114),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSkipForward() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Forward30,
                        contentDescription = "Skip forward",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (snapshot.isSavedMoment) OshoColors.AccentGlow.copy(alpha = 0.22f)
                            else Color.White.copy(alpha = 0.08f)
                        )
                        .clickable { onSaveBookmark() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (snapshot.isSavedMoment) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = "Save bookmark",
                        tint = if (snapshot.isSavedMoment) OshoColors.AccentGlow else Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // 4. Quick-Switch 4 Recommendation / Up-Next Tiles (matching Spotify card row)
            if (snapshot.quickTiles.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tiles = snapshot.quickTiles.take(4)
                    tiles.forEach { tile ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.07f))
                                .clickable { onPlayTile(tile.episode) }
                        ) {
                            if (!tile.imageUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = tile.imageUrl,
                                    contentDescription = tile.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Speaker,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .size(22.dp)
                                        .align(Alignment.Center)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Transparent,
                                                Color.Black.copy(alpha = 0.84f)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 5.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = tile.label,
                                    color = Color.White,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    // Keep slot symmetry when < 4 recommendations exist yet
                    repeat((4 - tiles.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
