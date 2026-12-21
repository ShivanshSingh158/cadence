package com.oshostream.app.ui.components

import android.content.res.Configuration
import android.graphics.RuntimeShader
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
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
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.linc.audiowaveform.AudioWaveform
import com.oshostream.app.data.local.BookmarkEntity
import com.oshostream.app.data.local.CustomPlaylistEntity
import com.oshostream.app.data.local.OshoGenreTaxonomy
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.SyncedTranscript
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.player.AudioEngineTelemetry
import com.oshostream.app.player.AutoEqRepository
import com.oshostream.app.player.ClarityPreset
import com.oshostream.app.player.EqPresets
import com.oshostream.app.player.LoudnessMode
import com.oshostream.app.player.PlaybackTickState
import com.oshostream.app.player.PlayerUiState
import com.oshostream.app.player.QueueRepeatMode
import com.oshostream.app.player.TrimSilenceMode
import com.oshostream.app.ui.design.CadenceMotion
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.LocalReducedMotion
import com.oshostream.app.ui.design.cadenceBoundedWidth
import com.oshostream.app.ui.design.rememberCadenceWindowMetrics
import com.oshostream.app.ui.theme.*
import com.oshostream.app.ui.util.DisplayMetaFormatter
import com.oshostream.app.ui.util.cleanEditorialTitle
import com.oshostream.app.ui.util.cleanEpisodeNotes
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatMediaDuration
import com.oshostream.app.ui.util.formatNonRepeatingSubtitle
import com.oshostream.app.ui.viewmodel.EpisodeAboutState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val TITLE_SPLIT_REGEX = Regex("[\\s\\-–—|:]+")
private val CHANNEL_ART_BRUSHES =
  listOf(
    Brush.linearGradient(listOf(Color(0xFF115E59), Color(0xFF0B0C0C))),
    Brush.linearGradient(listOf(Color(0xFF143836), Color(0xFF0E1414))),
    Brush.linearGradient(listOf(Color(0xFF1B2E2D), Color(0xFF0B0C0C))),
    Brush.linearGradient(listOf(Color(0xFF282012), Color(0xFF0B0C0C))),
  )
private val VIDEO_ART_BRUSH = Brush.linearGradient(listOf(Color(0xFF191B22), Color(0xFF0E1015)))
private val OSHO_ART_BRUSH = Brush.linearGradient(listOf(GlacierOcean, GlacierAbyss))
private val OSHO_ART_VIGNETTE_BRUSH =
  Brush.radialGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f)))
private val OSHO_BORDER_STROKE_COLOR = Color.White.copy(alpha = 0.10f)
private val JACKET_SPINE_COLORS =
  arrayOf(Color(0xFF1C2D33), Color(0xFF282334), Color(0xFF2B2620), Color(0xFF1A2923))

private enum class PlayerDetailsTab {
  UP_NEXT,
  TRANSCRIPT,
  ABOUT,
}

private enum class PlayerInlineTray {
  NONE,
  SPEED,
  SLEEP,
}

@Composable
fun DiscourseArtwork(
  imageUrl: String?,
  modifier: Modifier = Modifier,
  cornerRadius: Int = 8,
  contentScale: ContentScale = ContentScale.Crop,
  sourceType: ContentSource = ContentSource.OSHO_WORLD,
  fallbackTitle: String? = null,
  targetSizePx: Int = 280,
) {
  val normalizedInput = imageUrl?.trim()?.let { if (it.startsWith("//")) "https:$it" else it }
  val effectiveUrl =
    normalizedInput?.takeIf { it.isNotBlank() && !it.contains("no_thumbnail", ignoreCase = true) }
  var isErrorImage by remember(effectiveUrl) { mutableStateOf(false) }
  val placeholderIcon =
    when (sourceType) {
      ContentSource.YOUTUBE_CHANNEL -> Icons.Default.Podcasts
      ContentSource.YOUTUBE_VIDEO,
      ContentSource.YOUTUBE_PLAYLIST -> Icons.AutoMirrored.Filled.MenuBook
      ContentSource.OSHO_WORLD -> Icons.Default.SelfImprovement
    }
  val initials =
    remember(fallbackTitle, sourceType) {
      if (fallbackTitle.isNullOrBlank()) ""
      else {
        val parts =
          fallbackTitle.trim().split(TITLE_SPLIT_REGEX).mapNotNull { seg ->
            seg.filter { ch -> ch.isLetterOrDigit() }.takeIf { it.isNotBlank() }
          }
        when {
          parts.size >= 2 ->
            "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
          parts.size == 1 -> parts[0].take(2).uppercase()
          else -> ""
        }
      }
    }
  val bgBrush =
    when (sourceType) {
      ContentSource.YOUTUBE_CHANNEL ->
        CHANNEL_ART_BRUSHES[abs((fallbackTitle ?: "").hashCode()) % CHANNEL_ART_BRUSHES.size]
      ContentSource.YOUTUBE_VIDEO,
      ContentSource.YOUTUBE_PLAYLIST -> VIDEO_ART_BRUSH
      ContentSource.OSHO_WORLD -> OSHO_ART_BRUSH
    }
  val artShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius.dp) }
  val showFallbackArtwork = effectiveUrl == null || isErrorImage
  Box(modifier = modifier.clip(artShape).background(bgBrush), contentAlignment = Alignment.Center) {
    if (showFallbackArtwork) {
      val mayShowClothJacket =
        sourceType != ContentSource.OSHO_WORLD &&
          sourceType != ContentSource.YOUTUBE_CHANNEL &&
          !fallbackTitle.isNullOrBlank()
      if (mayShowClothJacket) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          val boxWidth = this.maxWidth
          if (boxWidth >= 72.dp) {
            val cleanTitle = remember(fallbackTitle) { cleanEditorialTitle(fallbackTitle.orEmpty()) }
            val parts =
              remember(cleanTitle) {
                cleanTitle.split(" — ", " | ", " by ").map { it.trim() }.filter { it.isNotBlank() }
              }
            val jacketTitle = parts.firstOrNull().orEmpty().ifBlank { cleanTitle }
            val jacketSub = parts.getOrNull(1)
            val spineHue =
              remember(jacketTitle) {
                JACKET_SPINE_COLORS[abs(jacketTitle.hashCode()) % JACKET_SPINE_COLORS.size]
              }
            val jacketBrush =
              remember(spineHue) {
                Brush.linearGradient(colors = listOf(spineHue, Color(0xFF111318), Color(0xFF0B0C10)))
              }
            Box(modifier = Modifier.fillMaxSize().background(jacketBrush)) {
              Box(
                modifier =
                  Modifier.align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(4.dp)
                    .background(Color.White.copy(alpha = 0.14f))
              )
              Box(
                modifier =
                  Modifier.fillMaxSize()
                    .padding(6.dp)
                    .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
              )
              Column(
                modifier =
                  Modifier.fillMaxSize()
                    .padding(start = 11.dp, end = 9.dp, top = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = if (sourceType == ContentSource.YOUTUBE_PLAYLIST) "BOOK" else "EDITION",
                  color = Color.White.copy(alpha = 0.55f),
                  fontSize = 8.5.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 1.1.sp,
                  maxLines = 1,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = jacketTitle,
                    color = GlacierWhite.copy(alpha = 0.94f),
                    fontSize = if (boxWidth >= 120.dp) 12.5.sp else 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = if (boxWidth >= 120.dp) 15.5.sp else 13.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (!jacketSub.isNullOrBlank() && boxWidth >= 110.dp) {
                    Text(
                      text = jacketSub,
                      color = GlacierIce,
                      fontSize = 9.5.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                Box(
                  modifier =
                    Modifier.width(18.dp)
                      .height(1.5.dp)
                      .background(CadenceTheme.colors.accent.copy(alpha = 0.65f))
                )
              }
            }
          } else if (initials.isNotBlank()) {
            Text(
              text = initials,
              color = GlacierWhite.copy(alpha = 0.85f),
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.6.sp,
            )
          } else {
            Icon(
              imageVector = placeholderIcon,
              contentDescription = null,
              tint = GlacierIce.copy(alpha = 0.72f),
              modifier = Modifier.fillMaxSize(0.40f),
            )
          }
        }
      } else if (initials.isNotBlank()) {
        Text(
          text = initials,
          color = GlacierWhite.copy(alpha = 0.85f),
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.6.sp,
        )
      } else {
        Icon(
          imageVector = placeholderIcon,
          contentDescription = null,
          tint = GlacierIce.copy(alpha = 0.72f),
          modifier = Modifier.fillMaxSize(0.40f),
        )
      }
    }
    if (effectiveUrl != null) {
      val ctx = LocalContext.current
      val request =
        remember(effectiveUrl, targetSizePx) {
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
            .crossfade(false)
            .build()
        }
      val isLetterboxed4x3 =
        remember(effectiveUrl) {
          val lower = effectiveUrl.lowercase()
          lower.contains("/hqdefault.") || lower.contains("/sddefault.")
        }
      AsyncImage(
        model = request,
        contentDescription = fallbackTitle,
        contentScale = contentScale,
        onLoading = { isErrorImage = false },
        onSuccess = { isErrorImage = false },
        onError = { isErrorImage = true },
        modifier =
          Modifier.fillMaxSize()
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
            ),
      )
      if (sourceType == ContentSource.OSHO_WORLD && contentScale == ContentScale.Crop) {
        Box(modifier = Modifier.matchParentSize().background(OSHO_ART_VIGNETTE_BRUSH))
      }
      if (cornerRadius > 0) {
        Box(
          modifier =
            Modifier.matchParentSize()
              .border(width = 0.75.dp, color = OSHO_BORDER_STROKE_COLOR, shape = artShape)
        )
      }
    }
  }
}

/**
 * Solid Matte Floating Mini-Player:
 * - Rubber-band vertical drag-up to expand and horizontal swipe left/right to skip Next / Previous
 *   talk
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
  onSkipForward: () -> Unit = {},
  onSetVideoMode: (Boolean) -> Unit = {},
  onQuickBookmark: () -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onSwipeSelectTrack: ((DiscourseEpisode) -> Unit)? = null,
  onExpand: () -> Unit,
  modifier: Modifier = Modifier,
  allowVideoSurface: Boolean = true,
  largerVideoPreview: Boolean = false,
  playbackTicks: StateFlow<PlaybackTickState> = remember { MutableStateFlow(PlaybackTickState()) },
) {
  val ep = state.currentEpisode ?: return

  val scope = rememberCoroutineScope()
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  val expandThresholdPx = with(density) { 44.dp.toPx() }
  val skipThresholdPx = with(density) { 54.dp.toPx() }
  val verticalStartDeadzonePx = with(density) { 12.dp.toPx() }
  val dragOffsetY = remember { Animatable(0f) }
  val dragOffsetX = remember { Animatable(0f) }
  var skipHapticFired by remember { mutableStateOf(false) }

  val reducedMotion = LocalReducedMotion.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val motion = CadenceTheme.motion
  val pressScale by
    animateFloatAsState(
      targetValue = if (!reducedMotion && isPressed) 0.985f else 1f,
      animationSpec =
        tween(
          durationMillis = if (reducedMotion) 0 else motion.pressMs,
          easing = OshoMotion.CrispEase,
        ),
      label = "mini_press_scale",
    )
  val playBtnInteraction = remember { MutableInteractionSource() }
  val playBtnPressed by playBtnInteraction.collectIsPressedAsState()
  val playBtnScale by
    animateFloatAsState(
      targetValue = if (!reducedMotion && playBtnPressed) 0.92f else 1f,
      animationSpec =
        tween(
          durationMillis = if (reducedMotion) 0 else motion.pressMs,
          easing = OshoMotion.CrispEase,
        ),
      label = "mini_play_scale",
    )

  // Shared Spotify-style gestures: the floating pill stays anchored horizontally while the inner
  // track title/meta smoothly slides & fades with a crisp haptic detent at skip threshold; pulling
  // up lifts the pill subtly and opens the full Now Playing sheet.
  val sharedMiniGestures =
    Modifier.pointerInput(ep.slug, reducedMotion) {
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
                val nextY =
                  (dragOffsetY.value + dragAmount * 0.65f).coerceIn(-expandThresholdPx * 1.3f, 0f)
                dragOffsetY.snapTo(nextY)
              }
            }
          },
          onDragEnd = {
            scope.launch {
              val pulledUp = dragOffsetY.value <= -expandThresholdPx
              dragOffsetY.animateTo(0f, CadenceMotion.gestureFloatSpec(reducedMotion))
              if (pulledUp) onExpand()
            }
          },
          onDragCancel = { scope.launch { dragOffsetY.snapTo(0f) } },
        )
      }
      .pointerInput(ep.slug, reducedMotion) {
        var horizAccum = 0f
        var horizLocked = false
        detectHorizontalDragGestures(
          onDragStart = {
            horizAccum = 0f
            horizLocked = false
            skipHapticFired = false
          },
          onHorizontalDrag = { change, dragAmount ->
            horizAccum += dragAmount
            if (!horizLocked && kotlin.math.abs(horizAccum) < verticalStartDeadzonePx * 1.5f) {
              return@detectHorizontalDragGestures
            }
            horizLocked = true
            change.consume()
            val damped = (dragOffsetX.value + dragAmount * 0.72f).coerceIn(
              -skipThresholdPx * 1.45f,
              skipThresholdPx * 1.45f,
            )
            if (!skipHapticFired && kotlin.math.abs(damped) >= skipThresholdPx) {
              skipHapticFired = true
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else if (skipHapticFired && kotlin.math.abs(damped) < skipThresholdPx * 0.85f) {
              skipHapticFired = false
            }
            scope.launch { dragOffsetX.snapTo(damped) }
          },
          onDragEnd = {
            scope.launch {
              val x = dragOffsetX.value
              val dir =
                when {
                  x <= -skipThresholdPx -> -1
                  x >= skipThresholdPx -> 1
                  else -> 0
                }
              if (dir != 0 && !reducedMotion) {
                val exitTarget = if (dir < 0) -skipThresholdPx * 2.1f else skipThresholdPx * 2.1f
                dragOffsetX.animateTo(exitTarget, tween(110, easing = CadenceMotion.ExitEase))
                if (dir < 0) onNext() else onPrevious()
                dragOffsetX.snapTo(-exitTarget * 0.55f)
                dragOffsetX.animateTo(0f, CadenceMotion.gestureFloatSpec(false))
              } else {
                dragOffsetX.animateTo(0f, CadenceMotion.gestureFloatSpec(reducedMotion))
                if (dir < 0) onNext() else if (dir > 0) onPrevious()
              }
              skipHapticFired = false
            }
          },
          onDragCancel = {
            skipHapticFired = false
            scope.launch { dragOffsetX.animateTo(0f, CadenceMotion.gestureFloatSpec(reducedMotion)) }
          },
        )
      }

  val pillGradientBrush =
    Brush.horizontalGradient(
      listOf(CadenceTheme.colors.surfaceGlassTop, CadenceTheme.colors.surfaceGlassBottom)
    )
  val miniWindowMetrics = rememberCadenceWindowMetrics()
  val swipeContentGraphics =
    Modifier.graphicsLayer {
      val dx = dragOffsetX.value
      translationX = dx
      val progress = (kotlin.math.abs(dx) / (skipThresholdPx * 1.6f)).coerceIn(0f, 1f)
      alpha = 1f - (progress * 0.65f)
    }

  if (miniWindowMetrics.useNavigationRail) {
    val tabletPillShape = RoundedCornerShape(16.dp)
    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .height(66.dp)
          .graphicsLayer {
            translationY = dragOffsetY.value
            scaleX = pressScale
            scaleY = pressScale
          }
          .clip(tabletPillShape)
          .background(pillGradientBrush)
          .border(0.75.dp, CadenceTheme.colors.borderSubtle, tabletPillShape)
          .clickable(interactionSource = interactionSource, indication = null) {
            if (!state.errorMessage.isNullOrBlank()) onRetryPlayback() else onExpand()
          }
          .then(sharedMiniGestures)
    ) {
      Row(
        modifier = Modifier.fillMaxSize().padding(start = 0.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Left: Edge-to-edge live video preview or artwork + episode title/meta
        Row(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (state.isVideoMode && state.hasVideoStreams && allowVideoSurface) {
            Box(
              modifier =
                Modifier.fillMaxHeight()
                  .aspectRatio(16f / 9f)
                  .background(Color.Black)
            ) {
              OshoVideoTextureBox(
                zoomFill = true,
                isPlaying = state.isPlaying,
                isVideoActive = true,
                modifier = Modifier.fillMaxSize(),
              )
            }
          } else {
            val miniArtworkLandscape = isLandscapeVideoMedia(ep.sourceType, ep.slug, ep.imageUrl)
            CadenceMediaAspectFrame(
              imageUrl = ep.imageUrl,
              sourceType = ep.sourceType,
              fallbackTitle = ep.seriesTitle.ifBlank { ep.title },
              isContainerLandscape = miniArtworkLandscape,
              slug = ep.slug,
              cornerRadius = 0.dp,
              showHairline = false,
              modifier =
                if (miniArtworkLandscape) Modifier.fillMaxHeight().aspectRatio(16f / 9f)
                else Modifier.fillMaxHeight().aspectRatio(1f),
            )
          }
          Column(modifier = Modifier.weight(1f).clipToBounds().then(swipeContentGraphics)) {
            Text(
              text = DisplayMetaFormatter.sanitizeTitle(ep.title),
              color = CadenceTheme.colors.textPrimary,
              style = CadenceTheme.typography.mediaTitle,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            MiniPlayerStatusSubtitle(
              seriesTitle =
                formatNonRepeatingSubtitle(
                  title = ep.title,
                  seriesTitle = ep.seriesTitle,
                  fallbackCreator =
                    when (ep.sourceType) {
                      ContentSource.OSHO_WORLD -> "Discourse"
                      ContentSource.YOUTUBE_PLAYLIST -> "Playlist"
                      ContentSource.YOUTUBE_CHANNEL -> "Podcast"
                      ContentSource.YOUTUBE_VIDEO -> "Video"
                    },
                ),
              playbackSourceLabel = state.playbackSourceLabel,
              activeRouteKey = state.activeRouteKey,
              nextUpTitle =
                state.queue.dropWhile { it.slug != ep.slug }.drop(1).firstOrNull()?.title
                  ?: state.recommendedQueue.firstOrNull()?.title,
              sleepAtEndOfEpisode = state.sleepAtEndOfEpisode,
              sleepAtEndOfChapter = state.sleepAtEndOfChapter,
              playbackTicks = playbackTicks,
            )
          }
        }

        // Center: Skip Back / Play-Pause / Skip Forward
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          IconButton(onClick = onSkipBack, modifier = Modifier.size(40.dp)) {
            Icon(
              imageVector = Icons.Default.Replay10,
              contentDescription = "Back 10s",
              tint = CadenceTheme.colors.textSecondary,
              modifier = Modifier.size(22.dp),
            )
          }
          Box(
            modifier =
              Modifier.size(42.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(interactionSource = playBtnInteraction, indication = null) {
                  onTogglePlay()
                },
            contentAlignment = Alignment.Center,
          ) {
            if (
              state.isBuffering && !state.isPlaying && state.positionMs == 0L && !state.isVideoMode
            ) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = Color.Black,
                strokeWidth = 2.dp,
              )
            } else {
              OshoPlayPauseMorphIcon(isPlaying = state.isPlaying, color = Color.Black, size = 24.dp)
            }
          }
          IconButton(onClick = onSkipForward, modifier = Modifier.size(40.dp)) {
            Icon(
              imageVector = Icons.Default.Forward30,
              contentDescription = "Forward 30s",
              tint = CadenceTheme.colors.textSecondary,
              modifier = Modifier.size(22.dp),
            )
          }
        }

        // Right: Inline Audio | Video quick switch + Bookmark + Expand
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (state.hasVideoStreams) {
            Row(
              modifier =
                Modifier.clip(CircleShape)
                  .background(CadenceTheme.colors.surface2)
                  .border(1.dp, CadenceTheme.colors.divider, CircleShape)
                  .padding(2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Audio",
                color = if (!state.isVideoMode) Color.Black else CadenceTheme.colors.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier =
                  Modifier.clip(CircleShape)
                    .background(if (!state.isVideoMode) Color.White else Color.Transparent)
                    .clickable { onSetVideoMode(false) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
              )
              Text(
                text = "Video",
                color = if (state.isVideoMode) Color.Black else CadenceTheme.colors.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier =
                  Modifier.clip(CircleShape)
                    .background(if (state.isVideoMode) Color.White else Color.Transparent)
                    .clickable { onSetVideoMode(true) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
          IconButton(onClick = onQuickBookmark, modifier = Modifier.size(38.dp)) {
            Icon(
              imageVector = Icons.Default.BookmarkBorder,
              contentDescription = "Bookmark",
              tint = CadenceTheme.colors.textSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(onClick = onExpand, modifier = Modifier.size(38.dp)) {
            Icon(
              imageVector = Icons.Default.KeyboardArrowUp,
              contentDescription = "Expand player",
              tint = CadenceTheme.colors.textPrimary,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
      // Edge-to-edge bottom progress line clipped seamlessly by tablet pill
      Box(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
        MiniPlayerProgressStrip(
          playbackTicks = playbackTicks,
          fallbackPosMs = state.positionMs,
          fallbackDurMs = state.durationMs,
        )
      }
    }
    return
  }

  // Phone floating rounded bar — edge-to-edge video/artwork thumb & bottom progress bar clipped
  // cleanly by the rounded silhouette, Play/Pause ONLY + Spotify-style anchored swipe gestures.
  val phonePillShape = RoundedCornerShape(16.dp)
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 4.dp)
        .height(60.dp)
        .graphicsLayer {
          translationY = dragOffsetY.value
          scaleX = pressScale
          scaleY = pressScale
        }
        .clip(phonePillShape)
        .background(pillGradientBrush)
        .border(0.75.dp, CadenceTheme.colors.borderSubtle, phonePillShape)
        .clickable(interactionSource = interactionSource, indication = null) {
          if (!state.errorMessage.isNullOrBlank()) onRetryPlayback() else onExpand()
        }
        .then(sharedMiniGestures)
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(start = 0.dp, end = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier =
          Modifier.weight(1f).fillMaxHeight().clickable(
            interactionSource = interactionSource,
            indication = null,
          ) {
            if (!state.errorMessage.isNullOrBlank()) {
              onRetryPlayback()
            } else {
              onExpand()
            }
          },
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (state.isVideoMode && state.hasVideoStreams && allowVideoSurface) {
          Box(
            modifier =
              Modifier.fillMaxHeight()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
          ) {
            OshoVideoTextureBox(
              zoomFill = true,
              isPlaying = state.isPlaying,
              isVideoActive = true,
              modifier = Modifier.fillMaxSize(),
            )
          }
        } else {
          val miniArtworkLandscape = isLandscapeVideoMedia(ep.sourceType, ep.slug, ep.imageUrl)
          CadenceMediaAspectFrame(
            imageUrl = ep.imageUrl,
            sourceType = ep.sourceType,
            fallbackTitle = ep.seriesTitle.ifBlank { ep.title },
            isContainerLandscape = miniArtworkLandscape,
            slug = ep.slug,
            cornerRadius = 0.dp,
            showHairline = false,
            modifier =
              if (miniArtworkLandscape) {
                Modifier.fillMaxHeight().aspectRatio(16f / 9f)
              } else {
                Modifier.fillMaxHeight().aspectRatio(1f)
              },
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
          modifier =
            Modifier.weight(1f).padding(end = 8.dp).clipToBounds().then(swipeContentGraphics)
        ) {
          Text(
            text = DisplayMetaFormatter.sanitizeTitle(ep.title),
            color = CadenceTheme.colors.textPrimary,
            style = CadenceTheme.typography.mediaTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.cadenceSlowMarquee(!reducedMotion),
          )
          Spacer(modifier = Modifier.height(1.dp))
          val errMsg = state.errorMessage?.takeIf { it.isNotBlank() }
          if (errMsg != null) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = CadenceTheme.colors.error,
                modifier = Modifier.size(12.dp),
              )
              Text(
                text = "$errMsg • Tap retry",
                color = CadenceTheme.colors.error,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          } else {
            MiniPlayerStatusSubtitle(
              seriesTitle =
                formatNonRepeatingSubtitle(
                  title = ep.title,
                  seriesTitle = ep.seriesTitle,
                  fallbackCreator =
                    when (ep.sourceType) {
                      ContentSource.OSHO_WORLD -> "Discourse"
                      ContentSource.YOUTUBE_PLAYLIST -> "Playlist"
                      ContentSource.YOUTUBE_CHANNEL -> "Podcast"
                      ContentSource.YOUTUBE_VIDEO -> "Video"
                    },
                ),
              playbackSourceLabel = state.playbackSourceLabel,
              activeRouteKey = state.activeRouteKey,
              nextUpTitle =
                state.queue.dropWhile { it.slug != ep.slug }.drop(1).firstOrNull()?.title
                  ?: state.recommendedQueue.firstOrNull()?.title,
              sleepAtEndOfEpisode = state.sleepAtEndOfEpisode,
              sleepAtEndOfChapter = state.sleepAtEndOfChapter,
              playbackTicks = playbackTicks,
            )
          }
        }
      }
      Spacer(modifier = Modifier.width(4.dp))
      Box(
        modifier =
          Modifier.size(44.dp)
            .graphicsLayer {
              scaleX = playBtnScale
              scaleY = playBtnScale
            }
            .semantics(mergeDescendants = true) {
              role = Role.Button
              contentDescription =
                when {
                  state.isBuffering -> "Buffering ${ep.title}"
                  state.isPlaying -> "Pause ${ep.title}"
                  else -> "Play ${ep.title}"
                }
            }
            .clip(CircleShape)
            .background(CadenceTheme.colors.primaryCta)
            .clickable(interactionSource = playBtnInteraction, indication = null) {
              onTogglePlay()
            },
        contentAlignment = Alignment.Center,
      ) {
        if (
          state.isBuffering && !state.isPlaying && state.positionMs == 0L && !state.isVideoMode
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            color = CadenceTheme.colors.onPrimaryCta,
            strokeWidth = 2.dp,
          )
        } else {
          OshoPlayPauseMorphIcon(
            isPlaying = state.isPlaying,
            color = CadenceTheme.colors.onPrimaryCta,
            size = 24.dp,
          )
        }
      }
    }
    // Edge-to-edge bottom progress line clipped seamlessly by the rounded bar
    Box(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
      MiniPlayerProgressStrip(
        playbackTicks = playbackTicks,
        fallbackPosMs = state.positionMs,
        fallbackDurMs = state.durationMs,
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
  playbackTicks: StateFlow<PlaybackTickState>,
) {
  val ticks by playbackTicks.collectAsStateWithLifecycle()
  val dur = ticks.durationMs
  val remaining = if (dur > 0L) (dur - ticks.positionMs) else Long.MAX_VALUE
  val showNextPeek = !nextUpTitle.isNullOrBlank() && remaining in 1L..30_000L
  val routeIcon =
    when (activeRouteKey) {
      "car_bt" -> Icons.Default.BluetoothAudio
      "headphones" -> Icons.Default.Headphones
      else -> null
    }
  val statusTag =
    when {
      ticks.sleepTimerRemainingMs != null ->
        " • Sleep ${formatDuration(ticks.sleepTimerRemainingMs!!)}"
      sleepAtEndOfChapter -> " • Sleep End of Ch"
      sleepAtEndOfEpisode -> " • Sleep End"
      playbackSourceLabel == "OFFLINE" -> " • Offline"
      playbackSourceLabel == "MASTERED" -> " • Mastered"
      else -> ""
    }
  val displayText =
    if (showNextPeek) {
      "Up next: ${cleanEditorialTitle(nextUpTitle!!)}"
    } else {
      "$seriesTitle$statusTag"
    }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (routeIcon != null && !showNextPeek) {
      Icon(
        imageVector = routeIcon,
        contentDescription = activeRouteKey,
        tint = GlacierSky,
        modifier = Modifier.size(11.dp),
      )
    }
    Text(
      text = displayText,
      color = if (showNextPeek) GlacierSky else Color.White.copy(alpha = 0.74f),
      fontSize = 11.5.sp,
      fontWeight = if (showNextPeek) FontWeight.SemiBold else FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun MiniPlayerProgressStrip(
  playbackTicks: StateFlow<PlaybackTickState>,
  fallbackPosMs: Long,
  fallbackDurMs: Long,
) {
  val ticks by playbackTicks.collectAsStateWithLifecycle()
  val dur = if (ticks.durationMs > 0L) ticks.durationMs else fallbackDurMs
  val pos = if (ticks.positionMs > 0L) ticks.positionMs else fallbackPosMs
  val progress = if (dur > 0L) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f

  Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.16f))) {
    Spacer(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            scaleX = progress
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
          }
          .background(Color.White.copy(alpha = 0.94f))
    )
  }
}

@Composable
private fun AudioSectionLabel(text: String) {
  Text(
    text = text,
    color = OshoColors.TextSecondary,
    fontSize = 11.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.5.sp,
  )
}

@Composable
private fun ListeningModeCard(
  preset: ClarityPreset,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(12.dp)
  Surface(
    color = if (selected) OshoColors.AccentGlowSoft else OshoColors.SurfaceCardL1,
    shape = shape,
    border =
      androidx.compose.foundation.BorderStroke(
        0.75.dp,
        if (selected) OshoColors.AccentPrimary.copy(alpha = 0.7f) else OshoColors.DividerHairline,
      ),
    modifier = modifier.heightIn(min = 76.dp).clip(shape).clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier.padding(top = 2.dp)
            .size(16.dp)
            .clip(CircleShape)
            .border(
              1.25.dp,
              if (selected) OshoColors.AccentPrimary else OshoColors.TextTertiary,
              CircleShape,
            ),
        contentAlignment = Alignment.Center,
      ) {
        if (selected) {
          Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(OshoColors.AccentPrimary))
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = preset.label,
          color = OshoColors.TextPrimary,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = preset.description,
          color = OshoColors.TextSecondary,
          fontSize = 12.sp,
          lineHeight = 16.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun AudioToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        color = OshoColors.TextPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
      )
      Spacer(Modifier.height(2.dp))
      Text(text = subtitle, color = OshoColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange, colors = oshoSwitchColors())
  }
}

@Composable
private fun CalmAudioSettingsBody(
  state: PlayerUiState,
  showCustomEq: Boolean,
  onShowCustomEq: (Boolean) -> Unit,
  onSelectClarityPreset: (ClarityPreset) -> Unit,
  onSetTrimSilenceMode: (TrimSilenceMode) -> Unit,
  onSetLoudnessMode: (LoudnessMode) -> Unit,
  onToggleCenteredMono: () -> Unit,
  onSetCustomEq: (String, List<Float>) -> Unit,
  onApplyAutoEqProfile: (String, List<Float>) -> Unit,
  onOpenAudioTrack: (() -> Unit)? = null,
) {
  if (showCustomEq) {
    val context = LocalContext.current
    var autoEqQuery by remember { mutableStateOf("") }
    val autoEqProfiles = remember(context) { AutoEqRepository.getProfiles(context) }
    val matchingAutoEq =
      remember(autoEqProfiles, autoEqQuery) {
        AutoEqRepository.searchProfiles(autoEqProfiles, autoEqQuery)
      }

    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier =
          Modifier.clip(RoundedCornerShape(8.dp))
            .clickable { onShowCustomEq(false) }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Default.ChevronLeft,
          contentDescription = null,
          tint = OshoColors.TextSecondary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "All audio settings",
          color = OshoColors.TextSecondary,
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
        )
      }

      if (autoEqProfiles.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          AudioSectionLabel("HEADPHONES")
          OutlinedTextField(
            value = autoEqQuery,
            onValueChange = { autoEqQuery = it },
            placeholder = { Text("Search headphones (Sony XM5, AirPods...)", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = OshoColors.AccentPrimary,
                unfocusedBorderColor = OshoColors.DividerHairline,
                focusedTextColor = OshoColors.TextPrimary,
                unfocusedTextColor = OshoColors.TextPrimary,
              ),
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
        matchingAutoEq.take(12),
        key = { it.name },
        contentType = { "autoeq_preset" },
      ) { hp ->
              val selected = state.autoEqDeviceName == hp.name || state.eqPresetName == hp.name
              Surface(
                color = if (selected) OshoColors.AccentGlowSoft else OshoColors.SurfaceCardL1,
                shape = CircleShape,
                border =
                  androidx.compose.foundation.BorderStroke(
                    0.75.dp,
                    if (selected) OshoColors.AccentPrimary else OshoColors.DividerHairline,
                  ),
                modifier =
                  Modifier.clip(CircleShape).clickable { onApplyAutoEqProfile(hp.name, hp.bands10) },
              ) {
                Text(
                  text = hp.name,
                  color = if (selected) OshoColors.AccentGlow else OshoColors.TextSecondary,
                  fontSize = 12.sp,
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
              }
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AudioSectionLabel("10-BAND EQUALIZER")
        val presetEntries = remember { EqPresets.PRESETS.entries.toList() }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(presetEntries, key = { it.key }, contentType = { "eq_preset" }) { (name, values) ->
            OshoSelectableChip(
              label = name,
              selected = state.eqPresetName == name,
              onClick = { onSetCustomEq(name, values) },
            )
          }
        }
        val normalized10 = remember(state.eqBandsDb) { EqPresets.normalizeBands10(state.eqBandsDb) }
        EqPresets.BAND_LABELS.forEachIndexed { index, bandLabel ->
          val value = normalized10.getOrElse(index) { 0f }
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = bandLabel,
              color = OshoColors.TextSecondary,
              fontSize = 11.sp,
              modifier = Modifier.width(36.dp),
            )
            Slider(
              value = value,
              onValueChange = { next ->
                val bands = normalized10.toMutableList()
                bands[index] = next
                onSetCustomEq("Custom", bands)
              },
              valueRange = -9f..9f,
              colors =
                SliderDefaults.colors(
                  thumbColor = OshoColors.AccentGlow,
                  activeTrackColor = OshoColors.AccentPrimary,
                ),
              modifier = Modifier.weight(1f).height(28.dp),
            )
            Text(
              text = "%+.1fdB".format(value),
              color = OshoColors.AccentGlow,
              fontSize = 11.sp,
              style = OshoTypography.tabular,
              textAlign = TextAlign.End,
              modifier = Modifier.width(48.dp),
            )
          }
        }
      }
    }
    return
  }

  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AudioSectionLabel("LISTENING MODE")
        if (state.clarityPreset != ClarityPreset.OFF) {
          CadenceTextButton(
            label = "Reset",
            onClick = { onSelectClarityPreset(ClarityPreset.OFF) },
            color = CadenceTheme.colors.accent,
          )
        }
      }
      ClarityPreset.entries.chunked(2).forEach { pair ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          pair.forEach { preset ->
            ListeningModeCard(
              preset = preset,
              selected = state.clarityPreset == preset,
              onClick = { onSelectClarityPreset(preset) },
              modifier = Modifier.weight(1f),
            )
          }
          if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
      AudioSectionLabel("SMART ENHANCEMENTS")

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Skip silence",
          color = OshoColors.TextPrimary,
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TrimSilenceMode.entries.forEach { mode ->
            OshoSelectableChip(
              label = mode.label,
              selected = state.trimSilenceMode == mode,
              onClick = { onSetTrimSilenceMode(mode) },
            )
          }
        }
      }

      AudioToggleRow(
        title = "Even volume",
        subtitle = "Balance quiet and loud voices",
        checked = state.loudnessMode != LoudnessMode.OFF,
        onCheckedChange = { enabled ->
          onSetLoudnessMode(if (enabled) LoudnessMode.NORMAL else LoudnessMode.OFF)
        },
      )

      AudioToggleRow(
        title = "Fix old recordings",
        subtitle = "Balance uneven left/right audio",
        checked = state.centeredMonoEnabled,
        onCheckedChange = { onToggleCenteredMono() },
      )

      if (onOpenAudioTrack != null && state.availableAudioTracks.size > 1) {
        val activeTrack =
          state.availableAudioTracks.firstOrNull { it.trackKey == state.activeAudioTrackKey }
            ?: state.availableAudioTracks.first()
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onOpenAudioTrack)
              .padding(vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Audio track",
              color = OshoColors.TextPrimary,
              fontSize = 14.sp,
              fontWeight = FontWeight.Medium,
            )
            Text(text = activeTrack.label, color = OshoColors.TextSecondary, fontSize = 12.sp)
          }
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Choose audio track",
            tint = OshoColors.TextSecondary,
          )
        }
      }
    }

    HorizontalDivider(color = OshoColors.DividerHairline)

    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .clickable { onShowCustomEq(true) }
          .padding(vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(OshoColors.SurfaceElevatedL2),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Default.GraphicEq,
          contentDescription = null,
          tint = OshoColors.TextPrimary,
          modifier = Modifier.size(20.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Custom Equalizer & Headphones",
          color = OshoColors.TextPrimary,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "10-band EQ • ${state.eqPresetName}",
          color = OshoColors.TextSecondary,
          fontSize = 12.sp,
        )
      }
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = "Open custom equalizer",
        tint = OshoColors.TextSecondary,
      )
    }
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
  pipEnabled: Boolean = true,
  onToggleVideoSubtitles: () -> Unit = {},
  onSetLoudnessMode: (LoudnessMode) -> Unit = {},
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
  onSelectClarityPreset: (ClarityPreset) -> Unit,
  onSelectAudioTrack: (String) -> Unit = {},
  onSetVideoMode: (Boolean) -> Unit = {},
  onSetVideoQualityCap: (Int) -> Unit = {},
  isInPipMode: Boolean = false,
  isFullscreenRequested: Boolean = false,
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
  onLoadMoreRecommendedQueue: () -> Unit = {},
  onShuffleQueue: () -> Unit = {},
  onToggleRepeatMode: () -> Unit = {},
  onToggleAutoPlayRecommended: () -> Unit = {},
  onReverseQueue: () -> Unit = {},
  onClearQueue: () -> Unit = {},
  onClearQueueHistory: () -> Unit = {},
  onSortQueueUpcoming: (String) -> Unit = {},
  onSeedRadioFromEpisode: (DiscourseEpisode) -> Unit = {},
  onNotInterestedEpisode: (DiscourseEpisode) -> Unit = {},
  onEnterFocusMode: () -> Unit,
  onRequestTranscript: (userInitiated: Boolean) -> Unit,
  onRequestAbout: (userInitiated: Boolean) -> Unit = {},
  onToggleFollowOrSaveCreator: () -> Unit = {},
  onOpenCreatorSeries: (String) -> Unit = {},
  onCalibrateTranscriptLine: (Int) -> Unit,
  playbackTicks: StateFlow<PlaybackTickState> = remember { MutableStateFlow(PlaybackTickState()) },
  dspTelemetry: StateFlow<AudioEngineTelemetry> = remember {
    MutableStateFlow(AudioEngineTelemetry())
  },
  onRefreshDspTelemetry: () -> Unit = {},
  onHoldSpeedActive: (Boolean) -> Unit = {},
  onExploreGenreOrEntity: (String, Boolean) -> Unit = { _, _ -> },
  transcriptError: String? = null,
  openTranscriptRequestTick: Int = 0,
  openTranscriptTargetSlug: String = "",
  onAddBookmarkAt: (String, DiscourseEpisode?, Long?) -> Unit = { note, _, _ ->
    onAddBookmark(note)
  },
  isSheetExpanded: Boolean = true,
  isSheetVisible: Boolean = isSheetExpanded,
  isSheetSettled: Boolean = true,
) {
  val ep = state.currentEpisode ?: return
  val appCtx = LocalContext.current
  LaunchedEffect(ep.imageUrl, isSheetExpanded) {
    if (isSheetExpanded) {
      com.oshostream.app.ui.theme.prewarmDynamicArtworkColors(appCtx, ep.imageUrl)
    }
  }

  var activeInlineTray by remember { mutableStateOf(PlayerInlineTray.NONE) }
  var showClarityDialog by remember { mutableStateOf(false) }
  var showAudioTrackDialog by remember { mutableStateOf(false) }
  var showBookmarkDialog by remember { mutableStateOf(false) }
  var bookmarkDraftTarget by remember { mutableStateOf<Pair<DiscourseEpisode, Long>?>(null) }
  var playerDetailsTab by remember(ep.slug) { mutableStateOf(PlayerDetailsTab.UP_NEXT) }
  var showQueueDialog by remember { mutableStateOf(false) }
  LaunchedEffect(openTranscriptRequestTick, openTranscriptTargetSlug, ep.slug) {
    if (openTranscriptRequestTick > 0 && openTranscriptTargetSlug == ep.slug) {
      playerDetailsTab = PlayerDetailsTab.TRANSCRIPT
      showQueueDialog = true
      onRequestTranscript(false)
    }
  }
  var showChaptersDialog by remember { mutableStateOf(false) }
  var showStopDownloadDialog by remember { mutableStateOf(false) }
  var showAddToPlaylistSheet by remember { mutableStateOf(false) }
  var showVideoQualitySheet by remember { mutableStateOf(false) }
  var showVideoSettingsSheet by remember { mutableStateOf(false) }
  var showPlayerOptionsSheet by remember { mutableStateOf(false) }
  var expandAboutEpisode by remember(ep.slug) { mutableStateOf(false) }
  var expandAboutCreator by remember(ep.slug) { mutableStateOf(false) }

  // Transcript & About are loaded on-demand when the user opens their tab or CC button.

  val isEpOsho =
    ep.sourceType == ContentSource.OSHO_WORLD &&
      !ep.slug.startsWith("yt") &&
      !ep.seriesSlug.startsWith("yt") &&
      !ep.audioUrl.startsWith("ytv:")
  val matchingTranscript = transcript?.takeIf { it.episodeSlug == ep.slug && it.lines.isNotEmpty() }
  val hasTextContent = matchingTranscript != null
  val isSpotifyVideoMode = state.isVideoMode && state.hasVideoStreams
  val activeStageMode = if (isSpotifyVideoMode) "video" else "art"
  var belowCardQueueTab by remember(ep.slug) { mutableIntStateOf(0) }
  val playerLayoutMetrics = rememberCadenceWindowMetrics()
  val currentQueueIndex =
    remember(state.queue, ep.slug) { state.queue.indexOfFirst { it.slug == ep.slug } }
  val manualUpcoming =
    remember(state.queue, currentQueueIndex, ep.slug) {
      if (currentQueueIndex >= 0) {
        state.queue.drop(currentQueueIndex + 1).filter { it.slug != ep.slug }
      } else {
        state.queue.filter { it.slug != ep.slug }
      }
    }
  val recommendedUpcoming =
    remember(state.recommendedQueue, manualUpcoming, ep.slug) {
      val seen = (manualUpcoming.map { it.slug } + ep.slug).toHashSet()
      state.recommendedQueue.filter { seen.add(it.slug) }
    }
  val peekNextEpisode = manualUpcoming.firstOrNull() ?: recommendedUpcoming.firstOrNull()

  var isScrubbing by remember { mutableStateOf(false) }
  var scrubPosition by remember { mutableFloatStateOf(0f) }

  val reducedMotion = LocalReducedMotion.current
  val effectiveArt = if (isSheetExpanded) ep.imageUrl?.takeIf { it.isNotBlank() } else null
  val paletteColors = rememberDynamicArtworkColors(effectiveArt)
  val topBg by
    animateColorAsState(
      paletteColors[0],
      animationSpec = tween(if (reducedMotion) 0 else 240),
      label = "topBg",
    )

  val artScale by
    animateFloatAsState(
      targetValue = if (reducedMotion || state.isPlaying) 1f else 0.98f,
      animationSpec =
        tween(
          durationMillis = if (reducedMotion) 0 else CadenceTheme.motion.stateMs,
          easing = OshoMotion.CrispEase,
        ),
      label = "art_playing_scale",
    )

  val scope = rememberCoroutineScope()
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val dismissThresholdPx = with(density) { 120.dp.toPx() }
  val sheetDragY = remember { Animatable(0f) }
  val listState = rememberLazyListState()
  LaunchedEffect(isSheetExpanded, isSheetVisible) {
    if (!isSheetVisible && sheetDragY.value != 0f) {
      sheetDragY.snapTo(0f)
    } else if (isSheetExpanded && sheetDragY.value != 0f) {
      sheetDragY.snapTo(0f)
    } else if (!isSheetExpanded && isSheetVisible && sheetDragY.value > 0f) {
      sheetDragY.animateTo(
        0f,
        tween(durationMillis = 220, easing = androidx.compose.animation.core.FastOutSlowInEasing),
      )
    }
  }

  val dragDenominatorPx = (dismissThresholdPx * 2.2f).coerceAtLeast(1f)
  val sheetPullConnection = remember {
    object : NestedScrollConnection {
      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (
          source == NestedScrollSource.UserInput &&
            available.y > 0f &&
            listState.firstVisibleItemIndex == 0 &&
            listState.firstVisibleItemScrollOffset == 0
        ) {
          scope.launch { sheetDragY.snapTo((sheetDragY.value + available.y).coerceAtLeast(0f)) }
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
        if (
          sheetDragY.value > dismissThresholdPx ||
            (sheetDragY.value > dismissThresholdPx * 0.65f && available.y > 1600f)
        ) {
          onDismiss()
        } else if (sheetDragY.value > 0f) {
          sheetDragY.animateTo(0f, OshoMotion.DetentSpring)
        }
        return Velocity.Zero
      }
    }
  }

  val configuration = LocalConfiguration.current
  // On tablets, never hijack landscape orientation into fullscreen video automatically — only
  // enter FullscreenLandscapeVideoOverlay when the user explicitly taps Fullscreen (or PiP).
  val isLandscapeVideo =
    isInPipMode ||
      (state.isVideoMode &&
        state.hasVideoStreams &&
        if (playerLayoutMetrics.isTablet) {
          isFullscreenRequested
        } else {
          configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        })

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
      isPipEligible = pipEnabled,
      onToggleSubtitles = {
        onToggleVideoSubtitles()
        if (!videoSubtitlesEnabled) onRequestTranscript(true)
      },
    )

    if (showVideoSettingsSheet) {
      VideoSettingsBottomSheet(
        subtitlesEnabled = videoSubtitlesEnabled,
        hasCaptions = hasTextContent,
        activeResolutionHeight = state.activeVideoResolutionHeight,
        selectedCapHeight = state.selectedVideoMaxHeight,
        onToggleSubtitles = {
          onToggleVideoSubtitles()
          if (!videoSubtitlesEnabled) onRequestTranscript(true)
        },
        onOpenQuality = {
          showVideoSettingsSheet = false
          showVideoQualitySheet = true
        },
        onDismiss = { showVideoSettingsSheet = false },
      )
    }

    if (showVideoQualitySheet) {
      VideoQualityBottomSheet(
        availableTracks = state.availableVideoTracks,
        selectedCapHeight = state.selectedVideoMaxHeight,
        activeHeight = state.activeVideoResolutionHeight,
        onSelectCap = onSetVideoQualityCap,
        onDismiss = { showVideoQualitySheet = false },
      )
    }
    return
  }

  Surface(
    color = AppBlackBase,
    modifier =
      Modifier.fillMaxSize()
        .graphicsLayer {
          val rawY = sheetDragY.value
          val dp = (rawY / dragDenominatorPx).coerceIn(0f, 1f)
          val sc = 1f - (dp * 0.04f)
          translationY = rawY
          scaleX = sc
          scaleY = sc
          alpha = 1f - (dp * 0.14f)
          if (dp > 0.005f) {
            shape = RoundedCornerShape(topStart = 28.dp * dp, topEnd = 28.dp * dp)
            clip = true
          } else {
            shape = androidx.compose.ui.graphics.RectangleShape
            clip = false
          }
        }
        .nestedScroll(sheetPullConnection),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(
                lerp(CadenceTheme.colors.canvas, topBg, 0.14f),
                CadenceTheme.colors.canvas,
                CadenceTheme.colors.canvas,
              )
            )
          )
    ) {
      var isScrolledPastHero by remember(isSpotifyVideoMode, ep.slug) { mutableStateOf(false) }
      LaunchedEffect(listState, isSpotifyVideoMode, ep.slug) {
        val enterPx = with(density) { (if (isSpotifyVideoMode) 72.dp else 185.dp).roundToPx() }
        val exitPx = with(density) { (if (isSpotifyVideoMode) 36.dp else 140.dp).roundToPx() }
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
          .collect { (idx, off) ->
            val pastEnter = idx > 0 || off > enterPx
            val beforeExit = idx == 0 && off < exitPx
            if (!isScrolledPastHero && pastEnter) {
              isScrolledPastHero = true
            } else if (isScrolledPastHero && beforeExit) {
              isScrolledPastHero = false
            }
          }
      }
      val stickyCreatorLabel =
        episodeAbout?.creatorName?.takeIf { it.isNotBlank() }
          ?: cleanEditorialTitle(ep.seriesTitle).takeIf { it.isNotBlank() }
          ?: if (isEpOsho) "Discourse" else "Podcast"


      Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        // Swipe-down Drag Handle + Unified Single-Row Header + Sticky Pinned Video / Mini-Bar
        Column(
          modifier =
            Modifier.fillMaxWidth().pointerInput(Unit) {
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
                onDragCancel = { scope.launch { sheetDragY.animateTo(0f) } },
              )
            },
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(
            modifier =
              Modifier.padding(top = 6.dp, bottom = 2.dp)
                .width(36.dp)
                .height(3.5.dp)
                .graphicsLayer {
                  val dp = (sheetDragY.value / dragDenominatorPx).coerceIn(0f, 1f)
                  alpha = (0.24f + dp * 0.25f).coerceAtMost(0.55f)
                }
                .clip(RoundedCornerShape(50))
                .background(Color.White)
          )
          val modeItems = buildList {
            add("art" to "Audio")
            if (state.hasVideoStreams) add("video" to "Video")
          }
          val playingFromLabel =
            if (isEpOsho) "PLAYING FROM DISCOURSES" else "PLAYING FROM PODCASTS"
          val morphToCompactHeader =
            isScrolledPastHero && !isSpotifyVideoMode && !playerLayoutMetrics.useTabletSplitPlayer
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier =
                Modifier.let { m ->
                    if (playerLayoutMetrics.useTabletSplitPlayer) m.fillMaxWidth()
                    else m.widthIn(max = 1080.dp).fillMaxWidth()
                  }
                  .height(52.dp)
                  .padding(horizontal = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              CadenceIconButton(
                icon = Icons.Default.KeyboardArrowDown,
                contentDescription = "Collapse player",
                onClick = onDismiss,
              )
              AnimatedContent(
                targetState = morphToCompactHeader,
                transitionSpec = {
                  if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                  } else {
                    (fadeIn(tween(180, easing = CadenceMotion.CrispEase)) +
                      slideInVertically(tween(200, easing = CadenceMotion.CrispEase)) {
                        if (targetState) it / 4 else -it / 4
                      }) togetherWith
                      (fadeOut(tween(120)) +
                        slideOutVertically(tween(140)) {
                          if (targetState) -it / 4 else it / 4
                        })
                  }
                },
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                label = "player_header_morph",
              ) { isCompact ->
                if (isCompact) {
                  val stickyTicks by playbackTicks.collectAsStateWithLifecycle()
                  val sPos =
                    if (stickyTicks.positionMs > 0L) stickyTicks.positionMs else state.positionMs
                  val sDur =
                    (if (stickyTicks.durationMs > 0L) stickyTicks.durationMs else state.durationMs)
                      .coerceAtLeast(1L)
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { scope.launch { listState.animateScrollToItem(0) } }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    OshoSmartFrame(
                      imageUrl = ep.imageUrl,
                      sourceType = ep.sourceType,
                      fallbackTitle = stickyCreatorLabel,
                      cornerRadius = 6.dp,
                      modifier = Modifier.size(34.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = cleanEditorialTitle(ep.title),
                        color = CadenceTheme.colors.textPrimary,
                        style = CadenceTheme.typography.mediaTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "$stickyCreatorLabel • ${formatDuration(sPos)} / ${formatDuration(sDur)}",
                        color = CadenceTheme.colors.textSecondary,
                        style = CadenceTheme.typography.numericClock,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Box(
                      modifier =
                        Modifier.size(34.dp)
                          .clip(CircleShape)
                          .background(CadenceTheme.colors.primaryCta)
                          .clickable { onTogglePlay() },
                      contentAlignment = Alignment.Center,
                    ) {
                      OshoPlayPauseMorphIcon(
                        isPlaying = state.isPlaying,
                        color = CadenceTheme.colors.onPrimaryCta,
                        size = 19.dp,
                      )
                    }
                  }
                } else {
                  Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (modeItems.size > 1) {
                      PlayerStageModeSwitch(
                        items = modeItems,
                        selectedKey = activeStageMode,
                        onSelect = { modeKey ->
                          when (modeKey) {
                            "art" -> if (state.isVideoMode) onSetVideoMode(false)
                            "video" -> if (!state.isVideoMode) onSetVideoMode(true)
                          }
                        },
                      )
                    } else {
                      Text(
                        text = playingFromLabel,
                        style = CadenceTheme.typography.metadata,
                        color = CadenceTheme.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                      )
                    }
                  }
                }
              }
              Box(contentAlignment = Alignment.Center) {
                if (downloadProgress != null) {
                  CircularProgressIndicator(
                    progress = { downloadProgress.coerceIn(0.08f, 1f) },
                    modifier = Modifier.size(30.dp),
                    color = CadenceTheme.colors.textPrimary,
                    trackColor = CadenceTheme.colors.textPrimary.copy(alpha = 0.16f),
                    strokeWidth = 2.dp,
                  )
                }
                CadenceOverflowButton(
                  itemTitle = cleanEditorialTitle(ep.title),
                  onClick = { showPlayerOptionsSheet = true },
                )
              }
            }
            androidx.compose.animation.AnimatedVisibility(
              visible = morphToCompactHeader,
              enter = fadeIn(tween(if (reducedMotion) 0 else 150)),
              exit = fadeOut(tween(if (reducedMotion) 0 else 110)),
            ) {
              MiniPlayerProgressStrip(
                playbackTicks = playbackTicks,
                fallbackPosMs = state.positionMs,
                fallbackDurMs = state.durationMs,
              )
            }
          }

          // Pinned Sticky Video Stage (keep video box stable during Full <-> Mini sheet slide;
          // only expand/shrink height when user toggles Audio <-> Video inside the sheet)
          AnimatedVisibility(
            visible = isSpotifyVideoMode && !playerLayoutMetrics.useTabletSplitPlayer,
            enter =
              if (reducedMotion) fadeIn(tween(0))
              else expandVertically(tween(220, easing = OshoMotion.CrispEase)) + fadeIn(tween(200)),
            exit =
              if (reducedMotion) fadeOut(tween(0))
              else shrinkVertically(tween(220, easing = OshoMotion.CrispEase)) + fadeOut(tween(150)),
          ) {
            Column(
              modifier =
                Modifier.cadenceBoundedWidth(playerLayoutMetrics.playerPortraitMaxWidth)
                  .fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (isSheetVisible || isInPipMode) {
                  PortraitVideoStageWithCaptions(
                    state = state,
                    matchingTranscript = matchingTranscript,
                    fallbackPositionMs = state.positionMs,
                    videoSubtitlesEnabled = videoSubtitlesEnabled,
                    subtitleTextSizeSp = subtitleTextSizeSp,
                    pipEnabled = pipEnabled,
                    playbackTicks = playbackTicks,
                    onTogglePlay = onTogglePlay,
                    onSkipBack = onSkipBack,
                    onSkipForward = onSkipForward,
                    onToggleFullscreen = onToggleFullscreen,
                    onEnterPip = onEnterPip,
                    onOpenQualitySheet = { showVideoQualitySheet = true },
                    onToggleSubtitles = {
                      onToggleVideoSubtitles()
                      if (!videoSubtitlesEnabled) onRequestTranscript(true)
                    },
                    onOpenVideoSettings = { showVideoSettingsSheet = true },
                    onHoldSpeedActive = onHoldSpeedActive,
                  )
                } else {
                  Spacer(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                }
              }
              androidx.compose.animation.AnimatedVisibility(
                visible = isScrolledPastHero,
                enter =
                  if (reducedMotion) fadeIn(tween(0))
                  else
                    expandVertically(tween(180, easing = CadenceMotion.CrispEase)) +
                      fadeIn(tween(150)),
                exit =
                  if (reducedMotion) fadeOut(tween(0))
                  else
                    shrinkVertically(tween(150, easing = CadenceMotion.CrispEase)) +
                      fadeOut(tween(110)),
              ) {
                val vidTicks by playbackTicks.collectAsStateWithLifecycle()
                val vPos = if (vidTicks.positionMs > 0L) vidTicks.positionMs else state.positionMs
                val vDur =
                  (if (vidTicks.durationMs > 0L) vidTicks.durationMs else state.durationMs)
                    .coerceAtLeast(1L)
                Column(modifier = Modifier.fillMaxWidth().background(CadenceTheme.colors.canvas)) {
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clickable { scope.launch { listState.animateScrollToItem(0) } }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = cleanEditorialTitle(ep.title),
                        color = CadenceTheme.colors.textPrimary,
                        style = CadenceTheme.typography.mediaTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "$stickyCreatorLabel • ${formatDuration(vPos)} / ${formatDuration(vDur)}",
                        color = CadenceTheme.colors.textSecondary,
                        style = CadenceTheme.typography.numericClock,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Box(
                      modifier =
                        Modifier.size(34.dp)
                          .clip(CircleShape)
                          .background(CadenceTheme.colors.primaryCta)
                          .clickable { onTogglePlay() },
                      contentAlignment = Alignment.Center,
                    ) {
                      OshoPlayPauseMorphIcon(
                        isPlaying = state.isPlaying,
                        color = CadenceTheme.colors.onPrimaryCta,
                        size = 19.dp,
                      )
                    }
                  }
                  MiniPlayerProgressStrip(
                    playbackTicks = playbackTicks,
                    fallbackPosMs = state.positionMs,
                    fallbackDurMs = state.durationMs,
                  )
                  HorizontalDivider(
                    color = CadenceTheme.colors.borderSubtle,
                    thickness = 0.6.dp,
                  )
                }
              }
            }
          }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
          val tabletPaneViewportHeight = maxHeight
          LazyColumn(
            state = listState,
            userScrollEnabled = !playerLayoutMetrics.useTabletSplitPlayer,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding =
              PaddingValues(
                top =
                  if (isSpotifyVideoMode || playerLayoutMetrics.useTabletSplitPlayer) 0.dp
                  else 4.dp,
                bottom = if (playerLayoutMetrics.useTabletSplitPlayer) 0.dp else 14.dp,
              ),
          ) {
            // Primary Player Stage sized (~98.5% height) for spacious art, zero cut-off About card,
            // and clean scroll reveal
            item(key = "player_stage") {
              // Swipeable Queue Artwork Carousel framed proportionally
              val pagerQueue =
                remember(state.queue, state.recommendedQueue, state.autoPlayRecommended, ep.slug) {
                  val curIdx = state.queue.indexOfFirst { it.slug == ep.slug }
                  val head = if (curIdx >= 0) state.queue.take(curIdx + 1) else listOf(ep)
                  val manualTail =
                    if (curIdx >= 0) state.queue.drop(curIdx + 1)
                    else state.queue.filter { it.slug != ep.slug }
                  val seen =
                    HashSet<String>().apply {
                      head.forEach { add(it.slug) }
                      manualTail.forEach { add(it.slug) }
                    }
                  val recs =
                    if (state.autoPlayRecommended) {
                      state.recommendedQueue.filter { seen.add(it.slug) }
                    } else emptyList()
                  (head + manualTail + recs).take(15)
                }
              val activeQueueIndex = pagerQueue.indexOfFirst { it.slug == ep.slug }.coerceAtLeast(0)
              val artPagerState =
                rememberPagerState(initialPage = activeQueueIndex, pageCount = { pagerQueue.size })
              val latestQueue by rememberUpdatedState(pagerQueue)
              val latestQueueIdx by rememberUpdatedState(activeQueueIndex)
              val latestOnPlayQueueItem by rememberUpdatedState(onPlayQueueItem)
              var isProgrammaticScroll by remember { mutableStateOf(false) }
              var sawUserDrag by remember { mutableStateOf(false) }
              LaunchedEffect(ep.slug, activeQueueIndex, pagerQueue.size) {
                if (
                  activeQueueIndex in pagerQueue.indices &&
                    artPagerState.currentPage != activeQueueIndex
                ) {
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
                    Triple(
                      artPagerState.settledPage,
                      artPagerState.isScrollInProgress,
                      isProgrammaticScroll,
                    )
                  }
                  .collect { (settled, scrolling, programmatic) ->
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
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    val boxMaxWidth = maxWidth
                    val squareSize = (boxMaxWidth * 0.72f).coerceIn(190.dp, 260.dp)
                    val wideWidth = (boxMaxWidth * 0.92f).coerceAtMost(360.dp)
                    HorizontalPager(
                      state = artPagerState,
                      beyondViewportPageCount = if (isSheetSettled) 1 else 0,
                      userScrollEnabled = pagerQueue.size > 1,
                      flingBehavior =
                        PagerDefaults.flingBehavior(
                          state = artPagerState,
                          snapPositionalThreshold = 0.42f,
                        ),
                      pageSpacing = 14.dp,
                      contentPadding =
                        PaddingValues(horizontal = if (pagerQueue.size > 1) 10.dp else 0.dp),
                      modifier = Modifier.fillMaxWidth(),
                    ) { page ->
                      val episode = pagerQueue[page]
                      val pageOffset =
                        kotlin.math
                          .abs(
                            (artPagerState.currentPage - page) +
                              artPagerState.currentPageOffsetFraction
                          )
                          .coerceIn(0f, 1f)
                      val pagerScale = 1f - (0.09f * pageOffset)
                      val pageAlpha = 1f - (0.38f * pageOffset)
                      val isCurrentArtPage = page == activeQueueIndex
                      val playScaleFactor = if (isCurrentArtPage) artScale else 0.94f
                      val isOshoTalk =
                        episode.sourceType == ContentSource.OSHO_WORLD &&
                          !episode.slug.startsWith("yt") &&
                          !episode.seriesSlug.startsWith("yt") &&
                          !episode.audioUrl.startsWith("ytv:")

                      val targetAspect =
                        if (isOshoTalk) {
                          1f
                        } else if (
                          episode.sourceType == ContentSource.YOUTUBE_VIDEO ||
                            episode.slug.startsWith("ytv:") ||
                            episode.audioUrl.startsWith("ytv:")
                        ) {
                          16f / 9f
                        } else {
                          1f
                        }
                      val isWideCard = targetAspect > 1.25f
                      val cardModifier =
                        if (isWideCard) {
                          Modifier.width(wideWidth).aspectRatio(targetAspect)
                        } else {
                          Modifier.size(squareSize)
                        }
                      val artShape = RoundedCornerShape(16.dp)

                      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(
                          shape = artShape,
                          color = OshoColors.SurfaceCardL1,
                          border =
                            androidx.compose.foundation.BorderStroke(
                              0.75.dp,
                              Color.White.copy(alpha = 0.08f),
                            ),
                          shadowElevation = 0.dp,
                          modifier =
                            cardModifier.graphicsLayer {
                              val combined = pagerScale * playScaleFactor
                              scaleX = combined
                              scaleY = combined
                              alpha = pageAlpha
                            },
                        ) {
                          Box(modifier = Modifier.fillMaxSize()) {
                            if (isOshoTalk) {
                              DiscourseArtwork(
                                imageUrl = episode.imageUrl,
                                contentScale = ContentScale.Crop,
                                sourceType = ContentSource.OSHO_WORLD,
                                fallbackTitle = episode.seriesTitle.ifBlank { episode.title },
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 16,
                                targetSizePx = 900,
                              )
                            } else {
                              val ctx = LocalContext.current
                              val ytUrl = episode.imageUrl?.takeIf { it.isNotBlank() }
                              val isChFallback =
                                episode.sourceType == ContentSource.YOUTUBE_CHANNEL ||
                                  ytUrl == episode.channelAvatarUrl
                              Box(
                                modifier =
                                  Modifier.fillMaxSize().background(OshoColors.SurfaceCardL1),
                                contentAlignment = Alignment.Center,
                              ) {
                                if (ytUrl != null && !isChFallback) {
                                  val req =
                                    remember(ytUrl) {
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
                                    modifier = Modifier.fillMaxSize(),
                                  )
                                } else {
                                  OshoSmartFrame(
                                    imageUrl = ytUrl,
                                    sourceType = episode.sourceType,
                                    fallbackTitle = episode.seriesTitle.ifBlank { episode.title },
                                    cornerRadius = 16.dp,
                                    modifier = Modifier.fillMaxSize(),
                                  )
                                }
                              }
                            }
                          }
                        }
                      }
                    }
                  }

                  // Borderless soft live caption (isolated tick scope so HorizontalPager never
                  // recomposes 4x/sec)
                  if (videoSubtitlesEnabled && matchingTranscript != null) {
                    AudioLiveCaptionPill(
                      transcript = matchingTranscript,
                      fallbackPositionMs = state.positionMs,
                      playbackTicks = playbackTicks,
                      subtitleTextSizeSp = subtitleTextSizeSp,
                      onClick = {
                        onRequestTranscript(true)
                        playerDetailsTab = PlayerDetailsTab.TRANSCRIPT
                        showQueueDialog = true
                      },
                    )
                  }
                }
              }

              val playerControlsColumn: @Composable () -> Unit = {
                val edgeGutter = 20.dp
                val creatorSlug =
                  episodeAbout?.creatorSeriesSlug?.takeIf { it.isNotBlank() } ?: ep.seriesSlug
                val creatorDisplayName =
                  episodeAbout?.creatorName?.takeIf { it.isNotBlank() }
                    ?: cleanEditorialTitle(ep.seriesTitle).takeIf { it.isNotBlank() }
                    ?: "Speaker"
                val audioSubtitle =
                  formatNonRepeatingSubtitle(
                    title = ep.title,
                    seriesTitle = if (!isEpOsho) creatorDisplayName else ep.seriesTitle,
                    fallbackCreator = if (isEpOsho) "Discourse" else creatorDisplayName,
                  )
                val sortedHeatMarkers =
                  remember(state.heatMarkers) { state.heatMarkers.sortedBy { it.startMs } }

                val renderScrubberBlock: @Composable (Boolean) -> Unit = { flushVideoRim ->
                  val ticks by playbackTicks.collectAsStateWithLifecycle()
                  val livePos = if (ticks.positionMs > 0L) ticks.positionMs else state.positionMs
                  val dur =
                    (if (ticks.durationMs > 0L) ticks.durationMs else state.durationMs)
                      .coerceAtLeast(1L)
                  val sliderVal =
                    if (isScrubbing) scrubPosition else (livePos.toFloat() / dur).coerceIn(0f, 1f)
                  val displayPos = if (isScrubbing) (scrubPosition * dur).toLong() else livePos
                  val trackHeight by
                    animateDpAsState(
                      targetValue = if (isScrubbing) 6.dp else 3.dp,
                      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                      label = "spotify_track_height",
                    )
                  var barWidthPx by remember { mutableFloatStateOf(1f) }
                  val activeChapterIdx =
                    remember(displayPos, state.chapters) {
                      if (state.chapters.size < 2) -1
                      else
                        state.chapters
                          .indexOfLast { it.startPositionMs <= displayPos }
                          .coerceAtLeast(0)
                    }
                  val hoveredChapter =
                    remember(scrubPosition, isScrubbing, state.chapters, dur) {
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
                  val useRealWaveform =
                    !flushVideoRim && waveformScrubberEnabled && state.waveformPeaks.isNotEmpty()
                  val horizontalInset = if (flushVideoRim) 0.dp else edgeGutter
                  val labelInset = edgeGutter

                  Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                      visible = hoveredChapter != null,
                      enter = fadeIn(tween(120)),
                      exit = fadeOut(tween(120)),
                    ) {
                      hoveredChapter?.let { ch ->
                        Surface(
                          color = OshoColors.SurfaceSheetL3,
                          shape = CircleShape,
                          modifier =
                            Modifier.padding(start = labelInset, end = labelInset, bottom = 6.dp)
                              .border(0.7.dp, OshoColors.DividerHairline, CircleShape),
                        ) {
                          Text(
                            text = "${formatDuration(ch.startPositionMs)} • ${ch.title}",
                            color = GlacierWhite,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                          )
                        }
                      }
                    }

                    val scrubChapTitle =
                      remember(state.chapters, displayPos) {
                        state.chapters
                          .lastOrNull { displayPos >= it.startPositionMs }
                          ?.title
                          ?.takeIf { it.isNotBlank() }
                      }
                    StoryboardScrubPreviewBox(
                      visible = isScrubbing,
                      storyboardSpec = state.storyboardSpec,
                      positionMs = displayPos,
                      durationMs = dur,
                      chapterTitle = scrubChapTitle,
                      heatMarkers = sortedHeatMarkers,
                      modifier =
                        Modifier.fillMaxWidth()
                          .padding(horizontal = horizontalInset, vertical = 4.dp),
                    )

                    Box(
                      modifier =
                        Modifier.fillMaxWidth()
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
                      contentAlignment =
                        if (flushVideoRim) Alignment.TopStart else Alignment.CenterStart,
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
                          progressBrush =
                            Brush.horizontalGradient(
                              listOf(OshoColors.AccentPrimary, OshoColors.AccentGlow)
                            ),
                          spikeWidth = 2.5.dp,
                          spikePadding = 1.5.dp,
                          spikeRadius = 2.dp,
                          modifier = Modifier.fillMaxWidth().height(24.dp),
                        )
                      } else {
                        val scrubThumbRadius by
                          animateDpAsState(
                            targetValue =
                              when {
                                isScrubbing -> 7.5.dp
                                flushVideoRim -> 4.dp
                                else -> 5.dp
                              },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "scrubber_dot_radius",
                          )
                        val chapterFractions =
                          remember(state.chapters, dur) {
                            if (state.chapters.size >= 2 && dur > 0L) {
                              state.chapters.drop(1).map {
                                (it.startPositionMs.toFloat() / dur.toFloat()).coerceIn(
                                  0.02f,
                                  0.98f,
                                )
                              }
                            } else emptyList()
                          }
                        val sponsorFractions =
                          remember(state.sponsorSegments, dur) {
                            if (dur > 0L) {
                              state.sponsorSegments.map {
                                (it.startMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f) to
                                  (it.endMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                              }
                            } else emptyList()
                          }
                        val bookmarkFractions =
                          remember(bookmarks, ep.slug, dur) {
                            if (dur > 0L) {
                              bookmarks
                                .filter { it.episodeSlug == ep.slug }
                                .map {
                                  (it.timestampMs.toFloat() / dur.toFloat()).coerceIn(0.01f, 0.99f)
                                }
                            } else emptyList()
                          }
                        Canvas(
                          modifier =
                            Modifier.fillMaxSize()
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
                                  onDragCancel = { isScrubbing = false },
                                )
                              }
                        ) {
                          val trackH = trackHeight.toPx()
                          val cy =
                            if (flushVideoRim) (trackH / 2f + 2.dp.toPx()) else size.height / 2f
                          val w = size.width.coerceAtLeast(1f)
                          val thumbR = scrubThumbRadius.toPx()
                          val activeX = (w * sliderVal).coerceIn(0f, w)
                          val strokeCap =
                            if (flushVideoRim) {
                              androidx.compose.ui.graphics.StrokeCap.Butt
                            } else {
                              androidx.compose.ui.graphics.StrokeCap.Round
                            }

                          if (sortedHeatMarkers.isNotEmpty() && !flushVideoRim) {
                            drawYouTubeHeatmapSilhouette(
                              markers = sortedHeatMarkers,
                              durationMs = dur,
                              baselineY = cy - (trackH * 0.6f),
                              maxCurveHeightPx = 11.dp.toPx(),
                              activeFraction = sliderVal,
                            )
                          }
                          drawLine(
                            color = Color.White.copy(alpha = 0.22f),
                            start = Offset(0f, cy),
                            end = Offset(w, cy),
                            strokeWidth = trackH,
                            cap = strokeCap,
                          )
                          if (activeX > 0f) {
                            drawLine(
                              color = Color.White,
                              start = Offset(0f, cy),
                              end = Offset(activeX, cy),
                              strokeWidth = trackH,
                              cap = strokeCap,
                            )
                          }
                          sponsorFractions.forEach { (sFrac, eFrac) ->
                            val sx = w * sFrac
                            val ex = (w * eFrac).coerceAtLeast(sx + 3f)
                            drawLine(
                              color = com.oshostream.app.ui.design.DarkCadenceColors.warning.copy(alpha = 0.85f),
                              start = Offset(sx, cy),
                              end = Offset(ex, cy),
                              strokeWidth = (trackH + 1.5f),
                              cap = strokeCap,
                            )
                          }
                          val gapHalf = 1.4.dp.toPx()
                          chapterFractions.forEach { cFrac ->
                            val cx = w * cFrac
                            drawLine(
                              color = OshoColors.CanvasObsidian,
                              start = Offset((cx - gapHalf).coerceAtLeast(0f), cy),
                              end = Offset((cx + gapHalf).coerceAtMost(w), cy),
                              strokeWidth = trackH + 2.5f,
                            )
                          }
                          bookmarkFractions.forEach { bFrac ->
                            val bx = w * bFrac
                            drawCircle(
                              color = GlacierSky.copy(alpha = 0.92f),
                              radius = 2.5.dp.toPx(),
                              center = Offset(bx, (cy - trackH * 1.15f).coerceAtLeast(3f)),
                            )
                          }
                          if (isScrubbing) {
                            drawCircle(
                              color = Color.White.copy(alpha = 0.25f),
                              radius = thumbR * 1.75f,
                              center = Offset(activeX, cy),
                            )
                          }
                          drawCircle(
                            color = Color.White,
                            radius = thumbR,
                            center = Offset(activeX, cy),
                          )
                        }
                      }
                      if (
                        useRealWaveform &&
                          state.sponsorSegments.isNotEmpty() &&
                          dur > 0L &&
                          barWidthPx > 0f
                      ) {
                        state.sponsorSegments.forEach { seg ->
                          val startFrac = (seg.startMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                          val endFrac =
                            (seg.endMs.toFloat() / dur.toFloat()).coerceIn(startFrac, 1f)
                          val xPx = (barWidthPx * startFrac).roundToInt()
                          val wDp =
                            with(density) {
                              ((endFrac - startFrac) * barWidthPx).coerceAtLeast(3f).toDp()
                            }
                          Box(
                            modifier =
                              Modifier.offset { IntOffset(xPx, 0) }
                                .size(width = wDp, height = 4.dp)
                                .clip(CircleShape)
                                .background(CadenceTheme.colors.warning.copy(alpha = 0.85f))
                          )
                        }
                      }
                      if (
                        useRealWaveform && state.chapters.size >= 2 && dur > 0L && barWidthPx > 0f
                      ) {
                        state.chapters.drop(1).forEach { chap ->
                          val frac =
                            (chap.startPositionMs.toFloat() / dur.toFloat()).coerceIn(0.02f, 0.98f)
                          val tickX = (barWidthPx * frac).roundToInt()
                          Box(
                            modifier =
                              Modifier.offset { IntOffset(tickX, 0) }
                                .size(width = 2.dp, height = 7.dp)
                                .background(OshoColors.CanvasObsidian.copy(alpha = 0.78f))
                          )
                        }
                      }
                    }

                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = labelInset),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = formatDuration(displayPos),
                        color =
                          if (isScrubbing) OshoColors.TextPrimary else OshoColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (isScrubbing) FontWeight.SemiBold else FontWeight.Medium,
                        style = OshoTypography.tabular,
                      )
                      if (state.chapters.size >= 2 && activeChapterIdx in state.chapters.indices) {
                        val curChap = state.chapters[activeChapterIdx]
                        Row(
                          modifier =
                            Modifier.weight(1f)
                              .padding(horizontal = 10.dp)
                              .clip(RoundedCornerShape(6.dp))
                              .clickable { showChaptersDialog = true }
                              .padding(horizontal = 4.dp, vertical = 2.dp),
                          horizontalArrangement = Arrangement.Center,
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Text(
                            text = "Ch. ${curChap.index} • ${cleanEditorialTitle(curChap.title)}",
                            color = OshoColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                          )
                          Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "All chapters",
                            tint = CadenceTheme.colors.textMuted,
                            modifier = Modifier.size(14.dp),
                          )
                        }
                      }
                      Text(
                        text = "-${formatDuration((dur - displayPos).coerceAtLeast(0L))}",
                        color =
                          if (isScrubbing) OshoColors.TextPrimary else OshoColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (isScrubbing) FontWeight.SemiBold else FontWeight.Medium,
                        style = OshoTypography.tabular,
                      )
                    }

                    AnimatedVisibility(
                      visible = state.skippedSponsorBanner != null,
                      enter = fadeIn(tween(if (reducedMotion) 0 else 150)),
                      exit = fadeOut(tween(if (reducedMotion) 0 else 120)),
                    ) {
                      state.skippedSponsorBanner?.let { seg ->
                        val skippedSec = ((seg.endMs - seg.startMs) / 1000L).coerceAtLeast(1)
                        Surface(
                          color = CadenceTheme.colors.surface2,
                          shape = CadenceTheme.shapes.control,
                          border =
                            androidx.compose.foundation.BorderStroke(
                              0.75.dp,
                              CadenceTheme.colors.warning.copy(alpha = 0.55f),
                            ),
                          modifier =
                            Modifier.fillMaxWidth()
                              .padding(start = labelInset, end = labelInset, top = 6.dp)
                              .defaultMinSize(minHeight = 48.dp)
                              .semantics { liveRegion = LiveRegionMode.Polite },
                        ) {
                          Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                          ) {
                            Text(
                              text = "Skipped ${seg.label} (${skippedSec}s)",
                              style = CadenceTheme.typography.metadata,
                              color = CadenceTheme.colors.textPrimary,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                              modifier = Modifier.weight(1f),
                            )
                            CadenceTextButton(
                              label = "Undo",
                              onClick = onUndoSponsorSkip,
                              color = CadenceTheme.colors.accent,
                            )
                          }
                        }
                      }
                    }
                  }
                }

                val renderTitleRow: @Composable (Boolean) -> Unit = { showAudioSeriesSub ->
                  Column(modifier = Modifier.fillMaxWidth().padding(horizontal = edgeGutter)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text(
                        text = cleanEditorialTitle(ep.title),
                        color = CadenceTheme.colors.textPrimary,
                        fontFamily = PlusJakartaDisplayFamily,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.sp,
                        lineHeight = 26.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).cadenceSlowMarquee(!reducedMotion),
                      )
                      CadenceIconButton(
                        icon = Icons.Outlined.BookmarkAdd,
                        contentDescription = "Bookmark current position",
                        onClick = {
                          val capturedMs =
                            playbackTicks.value.positionMs.takeIf { it > 0L } ?: state.positionMs
                          bookmarkDraftTarget = ep to capturedMs
                          showBookmarkDialog = true
                        },
                        tint =
                          if (bookmarks.any { it.episodeSlug == ep.slug }) {
                            CadenceTheme.colors.accent
                          } else {
                            CadenceTheme.colors.textSecondary
                          },
                        iconSize = 19.dp,
                      )
                    }
                    if (showAudioSeriesSub) {
                      Row(
                        modifier =
                          Modifier.defaultMinSize(minHeight = 28.dp)
                            .clip(CadenceTheme.shapes.control)
                            .clickable(enabled = creatorSlug.isNotBlank()) {
                              onOpenCreatorSeries(creatorSlug)
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Text(
                          text = audioSubtitle,
                          color = CadenceTheme.colors.textSecondary,
                          fontSize = 13.5.sp,
                          fontWeight = FontWeight.Medium,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f, fill = false),
                        )
                        if (creatorSlug.isNotBlank()) {
                          Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open channel or series",
                            tint = CadenceTheme.colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                          )
                        }
                      }
                    }
                  }
                }

                val pressDurationMs = CadenceTheme.motion.pressMs
                val playInteraction = remember { MutableInteractionSource() }
                val playPressed by playInteraction.collectIsPressedAsState()
                val playScale by
                  animateFloatAsState(
                    targetValue = if (!reducedMotion && playPressed) 0.97f else 1f,
                    animationSpec =
                      tween(
                        durationMillis = if (reducedMotion) 0 else pressDurationMs,
                        easing = OshoMotion.CrispEase,
                      ),
                    label = "play_bounce",
                  )
                val replayInteraction = remember { MutableInteractionSource() }
                val replayPressed by replayInteraction.collectIsPressedAsState()
                val replayScale by
                  animateFloatAsState(
                    targetValue = if (!reducedMotion && replayPressed) 0.97f else 1f,
                    animationSpec =
                      tween(
                        durationMillis = if (reducedMotion) 0 else pressDurationMs,
                        easing = OshoMotion.CrispEase,
                      ),
                    label = "replay_scale",
                  )
                val forwardInteraction = remember { MutableInteractionSource() }
                val forwardPressed by forwardInteraction.collectIsPressedAsState()
                val forwardScale by
                  animateFloatAsState(
                    targetValue = if (!reducedMotion && forwardPressed) 0.97f else 1f,
                    animationSpec =
                      tween(
                        durationMillis = if (reducedMotion) 0 else pressDurationMs,
                        easing = OshoMotion.CrispEase,
                      ),
                    label = "forward_scale",
                  )
                val speedChanged = kotlin.math.abs(state.playbackSpeed - 1.0f) > 0.01f
                val hasTranscriptAvailable = matchingTranscript != null
                val audioFiltersActive =
                  state.clarityPreset != ClarityPreset.OFF ||
                    state.centeredMonoEnabled ||
                    state.skipSilenceEnabled ||
                    state.loudnessMode != LoudnessMode.OFF

                val renderTransportAndUtilities: @Composable () -> Unit = {
                  Spacer(modifier = Modifier.height(9.dp))
                  // Centered 5-Slot Transport: [Speed] · [Rewind] · [Play/Pause] · [Forward] ·
                  // [Sleep]
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = edgeGutter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    val isSpeedOpen = activeInlineTray == PlayerInlineTray.SPEED
                    Box(
                      modifier =
                        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                          .clip(CircleShape)
                          .background(
                            if (isSpeedOpen) CadenceTheme.colors.accent.copy(alpha = 0.14f)
                            else Color.Transparent
                          )
                          .semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription = "Playback speed ${state.playbackSpeed}x"
                          }
                          .clickable {
                            activeInlineTray =
                              if (isSpeedOpen) PlayerInlineTray.NONE else PlayerInlineTray.SPEED
                          }
                          .padding(horizontal = 8.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      val speedStr =
                        if (abs(state.playbackSpeed - 1f) < 0.01f) "1.0×"
                        else "${state.playbackSpeed}×"
                      Text(
                        text = speedStr,
                        color =
                          if (speedChanged || isSpeedOpen) CadenceTheme.colors.accent
                          else CadenceTheme.colors.textSecondary,
                        style = CadenceTheme.typography.numeric,
                        fontWeight =
                          if (speedChanged || isSpeedOpen) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                      )
                    }

                    Box(
                      modifier =
                        Modifier.size(52.dp)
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
                      contentAlignment = Alignment.Center,
                    ) {
                      OshoSkipIcon(
                        isForward = false,
                        seconds = state.skipBackSec,
                        tint = CadenceTheme.colors.textPrimary,
                        size = 28.dp,
                      )
                    }

                    Box(
                      modifier =
                        Modifier.size(62.dp)
                          .graphicsLayer {
                            scaleX = playScale
                            scaleY = playScale
                          }
                          .semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription =
                              when {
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
                      contentAlignment = Alignment.Center,
                    ) {
                      if (
                        state.isBuffering &&
                          !isSpotifyVideoMode &&
                          state.positionMs == 0L &&
                          !state.isPlaying
                      ) {
                        CircularProgressIndicator(
                          color = CadenceTheme.colors.onPrimaryCta,
                          modifier = Modifier.size(24.dp),
                          strokeWidth = 2.5.dp,
                        )
                      } else {
                        OshoPlayPauseMorphIcon(
                          isPlaying = state.isPlaying,
                          color = CadenceTheme.colors.onPrimaryCta,
                          size = 30.dp,
                        )
                      }
                    }

                    Box(
                      modifier =
                        Modifier.size(52.dp)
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
                      contentAlignment = Alignment.Center,
                    ) {
                      OshoSkipIcon(
                        isForward = true,
                        seconds = state.skipForwardSec,
                        tint = CadenceTheme.colors.textPrimary,
                        size = 28.dp,
                      )
                    }

                    val renderSleepSlot: @Composable () -> Unit = {
                      val sleepTicks by playbackTicks.collectAsStateWithLifecycle()
                      val liveSleepRemMs =
                        sleepTicks.sleepTimerRemainingMs ?: state.sleepTimerRemainingMs
                      val sleepActive =
                        liveSleepRemMs != null ||
                          state.sleepAtEndOfEpisode ||
                          state.sleepAtEndOfChapter
                      val isSleepOpen = activeInlineTray == PlayerInlineTray.SLEEP
                      Box(
                        modifier =
                          Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                            .clip(CircleShape)
                            .background(
                              if (isSleepOpen) CadenceTheme.colors.accent.copy(alpha = 0.14f)
                              else Color.Transparent
                            )
                            .semantics(mergeDescendants = true) {
                              role = Role.Button
                              contentDescription =
                                if (sleepActive) "Sleep timer active" else "Sleep timer"
                            }
                            .clickable {
                              activeInlineTray =
                                if (isSleepOpen) PlayerInlineTray.NONE else PlayerInlineTray.SLEEP
                            }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                      ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                          Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            tint =
                              if (sleepActive || isSleepOpen) CadenceTheme.colors.accent
                              else CadenceTheme.colors.textSecondary,
                            modifier = Modifier.size(20.dp),
                          )
                          val sleepBadgeText =
                            when {
                              liveSleepRemMs != null -> formatDuration(liveSleepRemMs)
                              state.sleepAtEndOfEpisode || state.sleepAtEndOfChapter -> "End"
                              else -> null
                            }
                          if (sleepBadgeText != null) {
                            Text(
                              text = sleepBadgeText,
                              color = CadenceTheme.colors.accent,
                              fontSize = 9.5.sp,
                              fontWeight = FontWeight.Bold,
                              style = OshoTypography.tabular,
                              maxLines = 1,
                            )
                          }
                        }
                      }
                    }
                    renderSleepSlot()
                  }

                  // Shared Inline Morphing Tray (Speed & Sleep Timer with Sliding Highlight &
                  // Auto-Collapse)
                  val hasActiveSleep =
                    state.sleepTimerRemainingMs != null ||
                      state.sleepAtEndOfEpisode ||
                      state.sleepAtEndOfChapter
                  val activeMinutes =
                    state.sleepTimerRemainingMs?.let { ((it + 30_000L) / 60_000L).toInt() }
                  androidx.compose.animation.AnimatedVisibility(
                    visible = activeInlineTray != PlayerInlineTray.NONE,
                    enter =
                      expandVertically(
                        tween(if (reducedMotion) 0 else 240, easing = FastOutSlowInEasing)
                      ) + fadeIn(tween(if (reducedMotion) 0 else 180)),
                    exit =
                      shrinkVertically(
                        tween(if (reducedMotion) 0 else 180, easing = FastOutSlowInEasing)
                      ) + fadeOut(tween(if (reducedMotion) 0 else 140)),
                  ) {
                    Box(
                      modifier =
                        Modifier.fillMaxWidth()
                          .padding(horizontal = edgeGutter)
                          .padding(top = 12.dp)
                          .clip(RoundedCornerShape(16.dp))
                          .background(Color.White.copy(alpha = 0.045f))
                          .padding(4.dp)
                    ) {
                      AnimatedContent(
                        targetState = activeInlineTray,
                        transitionSpec = {
                          fadeIn(tween(if (reducedMotion) 0 else 180)) togetherWith
                            fadeOut(tween(if (reducedMotion) 0 else 120))
                        },
                        label = "inline_tray_morph",
                      ) { tray ->
                        when (tray) {
                          PlayerInlineTray.SPEED -> {
                            val speedOptions = listOf(0.8f, 1.0f, 1.2f, 1.5f, 1.8f, 2.0f)
                            val selectedIdx =
                              speedOptions
                                .indexOfFirst { abs(state.playbackSpeed - it) < 0.06f }
                                .let { if (it >= 0) it else speedOptions.indexOf(1.0f) }
                            SlidingRailSelector(
                              labels =
                                speedOptions.map { sp -> if (sp == 1.0f) "1.0×" else "${sp}×" },
                              selectedIndex = selectedIdx,
                              reducedMotion = reducedMotion,
                              onSelect = { idx ->
                                onChangeSpeed(speedOptions[idx])
                                scope.launch {
                                  delay(230L)
                                  if (activeInlineTray == PlayerInlineTray.SPEED) {
                                    activeInlineTray = PlayerInlineTray.NONE
                                  }
                                }
                              },
                            )
                          }
                          PlayerInlineTray.SLEEP -> {
                            val sleepOptions =
                              listOf(
                                0 to "Off",
                                15 to "15m",
                                30 to "30m",
                                45 to "45m",
                                60 to "1h",
                                -1 to "End",
                              )
                            val selectedIdx =
                              when {
                                !hasActiveSleep -> 0
                                state.sleepAtEndOfEpisode || state.sleepAtEndOfChapter -> 5
                                activeMinutes != null ->
                                  sleepOptions
                                    .indexOfFirst { (m, _) -> m > 0 && abs(activeMinutes - m) <= 4 }
                                    .coerceAtLeast(1)
                                else -> 0
                              }
                            SlidingRailSelector(
                              labels = sleepOptions.map { it.second },
                              selectedIndex = selectedIdx,
                              reducedMotion = reducedMotion,
                              onSelect = { idx ->
                                val chosen = sleepOptions[idx].first
                                when {
                                  chosen == 0 -> onSetSleepMinutes(null)
                                  chosen < 0 -> onSetSleepEndOfEpisode(true)
                                  else -> onSetSleepMinutes(chosen)
                                }
                                scope.launch {
                                  delay(230L)
                                  if (activeInlineTray == PlayerInlineTray.SLEEP) {
                                    activeInlineTray = PlayerInlineTray.NONE
                                  }
                                }
                              },
                            )
                          }
                          PlayerInlineTray.NONE -> Unit
                        }
                      }
                    }
                  }

                  Spacer(modifier = Modifier.height(8.dp))
                  // Unboxed Quiet 5-Action Utility Row (Zero borders, Zero boxes)
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    UnboxedPlayerUtilityItem(
                      icon = Icons.AutoMirrored.Filled.QueueMusic,
                      label = "Queue",
                      active = false,
                      onClick = {
                        playerDetailsTab = PlayerDetailsTab.UP_NEXT
                        showQueueDialog = true
                      },
                    )
                    UnboxedPlayerUtilityItem(
                      icon = Icons.Default.GraphicEq,
                      label = "Audio",
                      active = audioFiltersActive,
                      onClick = { showClarityDialog = true },
                    )
                    UnboxedPlayerUtilityItem(
                      icon = null,
                      badgeText = "CC",
                      label = "Captions",
                      active = videoSubtitlesEnabled && hasTranscriptAvailable,
                      enabled = hasTranscriptAvailable,
                      onClick = {
                        if (hasTranscriptAvailable) {
                          onToggleVideoSubtitles()
                        }
                      },
                    )
                    UnboxedPlayerUtilityItem(
                      icon = Icons.Default.CenterFocusStrong,
                      label = "Focus",
                      active = false,
                      onClick = onEnterFocusMode,
                    )
                    UnboxedPlayerUtilityItem(
                      icon = Icons.Default.Share,
                      label = "Share",
                      active = false,
                      onClick = onShareEpisodeLink,
                    )
                  }
                }

                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                  Spacer(modifier = Modifier.height(if (isSpotifyVideoMode) 8.dp else 6.dp))
                  renderTitleRow(true)
                  Spacer(modifier = Modifier.height(4.dp))
                  renderScrubberBlock(false)

                  if (!state.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                      color = OshoColors.BannerOfflineBg,
                      shape = RoundedCornerShape(10.dp),
                      border =
                        androidx.compose.foundation.BorderStroke(
                          0.5.dp,
                          OshoColors.OfflineAmber.copy(alpha = 0.35f),
                        ),
                      modifier = Modifier.fillMaxWidth().padding(horizontal = edgeGutter),
                    ) {
                      Row(
                        modifier =
                          Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Icon(
                          Icons.Default.ErrorOutline,
                          contentDescription = null,
                          tint = OshoColors.OfflineAmber,
                          modifier = Modifier.size(16.dp),
                        )
                        Text(
                          text = state.errorMessage,
                          color = CadenceTheme.colors.warning,
                          fontSize = 12.sp,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f),
                        )
                        CadenceTextButton(
                          label = "Retry",
                          onClick = onRetryPlayback,
                          color = OshoColors.OfflineAmber,
                        )
                        CadenceIconButton(
                          icon = Icons.Default.Clear,
                          contentDescription = "Dismiss playback error",
                          onClick = onClearError,
                          tint = OshoColors.OfflineAmber,
                          iconSize = 16.dp,
                        )
                      }
                    }
                  }

                  renderTransportAndUtilities()
                }
              }

              val playerWindowMetrics = rememberCadenceWindowMetrics()
              BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
              ) {
                val useLandscapeSplit =
                  !playerLayoutMetrics.useTabletSplitPlayer &&
                    !isSpotifyVideoMode &&
                    ((maxWidth >= 720.dp && maxWidth > maxHeight) ||
                      (maxWidth >= 560.dp && maxHeight < 520.dp))
                if (playerLayoutMetrics.useTabletSplitPlayer) {
                  val hasTranscriptTab = matchingTranscript != null || isLoadingTranscript
                  val hasChaptersTab = state.chapters.size >= 2
                  val studioTabs =
                    remember(hasTranscriptTab, hasChaptersTab) {
                      buildList {
                        add("up_next" to "Up Next")
                        if (hasTranscriptTab) add("transcript" to "Transcript")
                        if (hasChaptersTab) add("chapters" to "Chapters")
                        add("about" to "About")
                      }
                    }
                  var studioPaneKey by remember(ep.slug) { mutableStateOf("up_next") }
                  val effectiveTabKey =
                    if (studioTabs.any { it.first == studioPaneKey }) studioPaneKey else "up_next"
                  LaunchedEffect(studioTabs, studioPaneKey) {
                    if (studioTabs.none { it.first == studioPaneKey }) studioPaneKey = "up_next"
                  }
                  val combinedUpNext =
                    remember(manualUpcoming, recommendedUpcoming) {
                      (manualUpcoming + recommendedUpcoming).distinctBy { it.slug }.take(30)
                    }
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .height(tabletPaneViewportHeight)
                        .padding(end = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    // LEFT PANE: Exact Mobile APK proportions & controls (edge-to-edge 16:9 video
                    // or centered mobile artworkCarousel + exact mobile playerControlsColumn).
                    Column(
                      modifier =
                        Modifier.weight(if (isSpotifyVideoMode) 1.22f else 1.04f)
                          .fillMaxHeight()
                          .verticalScroll(rememberScrollState()),
                      verticalArrangement =
                        if (isSpotifyVideoMode) Arrangement.Top else Arrangement.Center,
                      horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                      if (isSpotifyVideoMode) {
                        Box(
                          modifier =
                            Modifier.fillMaxWidth()
                              .padding(horizontal = 12.dp)
                              .clip(RoundedCornerShape(14.dp)),
                          contentAlignment = Alignment.Center,
                        ) {
                          if (isSheetVisible || isInPipMode) {
                            PortraitVideoStageWithCaptions(
                              state = state,
                              matchingTranscript = matchingTranscript,
                              fallbackPositionMs = state.positionMs,
                              videoSubtitlesEnabled = videoSubtitlesEnabled,
                              subtitleTextSizeSp = subtitleTextSizeSp,
                              pipEnabled = pipEnabled,
                              playbackTicks = playbackTicks,
                              onTogglePlay = onTogglePlay,
                              onSkipBack = onSkipBack,
                              onSkipForward = onSkipForward,
                              onToggleFullscreen = onToggleFullscreen,
                              onEnterPip = onEnterPip,
                              onOpenQualitySheet = { showVideoQualitySheet = true },
                              onToggleSubtitles = {
                                onToggleVideoSubtitles()
                                if (!videoSubtitlesEnabled) {
                                  if (hasTranscriptTab) studioPaneKey = "transcript"
                                  onRequestTranscript(true)
                                }
                              },
                              onOpenVideoSettings = { showVideoSettingsSheet = true },
                              onHoldSpeedActive = onHoldSpeedActive,
                            )
                          } else {
                            Spacer(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                          }
                        }
                      } else {
                        Box(
                          modifier =
                            Modifier.widthIn(max = 460.dp)
                              .fillMaxWidth()
                              .padding(horizontal = 24.dp, vertical = 6.dp),
                          contentAlignment = Alignment.Center,
                        ) {
                          artworkCarousel()
                        }
                      }
                      playerControlsColumn()
                      Spacer(modifier = Modifier.height(10.dp))
                    }

                    // RIGHT PANE: Seamless studio panel whose tabs auto-hide when empty
                    // (4 tabs with Transcript+Chapters -> 3 if one missing -> 2 if both missing).
                    Column(
                      modifier =
                        Modifier.weight(1f)
                          .fillMaxHeight()
                          .clip(RoundedCornerShape(20.dp))
                          .background(CadenceTheme.colors.surface1.copy(alpha = 0.56f))
                          .border(
                            0.6.dp,
                            CadenceTheme.colors.borderSubtle,
                            RoundedCornerShape(20.dp),
                          )
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                      ) {
                        studioTabs.forEach { (tabKey, label) ->
                          val selected = effectiveTabKey == tabKey
                          val tabColor by
                            animateColorAsState(
                              targetValue =
                                if (selected) CadenceTheme.colors.textPrimary
                                else CadenceTheme.colors.textSecondary,
                              animationSpec = CadenceMotion.stateSpec(reducedMotion),
                              label = "studio_tab_color",
                            )
                          val indicatorW by
                            animateDpAsState(
                              targetValue = if (selected) 36.dp else 0.dp,
                              animationSpec = CadenceMotion.indicatorDpSpec(reducedMotion),
                              label = "studio_tab_indicator_w",
                            )
                          Column(
                            modifier =
                              Modifier.weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                  studioPaneKey = tabKey
                                  if (tabKey == "transcript") onRequestTranscript(true)
                                  if (tabKey == "about") onRequestAbout(true)
                                }
                                .padding(top = 13.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                          ) {
                            Text(
                              text = label,
                              style = CadenceTheme.typography.tabLabel,
                              color = tabColor,
                              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                              maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(9.dp))
                            Box(
                              modifier =
                                Modifier.width(indicatorW)
                                  .height(2.2.dp)
                                  .clip(CircleShape)
                                  .background(
                                    if (selected) CadenceTheme.colors.accent else Color.Transparent
                                  )
                            )
                          }
                        }
                      }
                      HorizontalDivider(
                        color = CadenceTheme.colors.borderSubtle,
                        thickness = 0.6.dp,
                      )

                      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AnimatedContent(
                          targetState = effectiveTabKey,
                          transitionSpec = {
                            if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            else {
                              val oldIdx = studioTabs.indexOfFirst { it.first == initialState }
                              val newIdx = studioTabs.indexOfFirst { it.first == targetState }
                              val dir = if (newIdx >= oldIdx) 1 else -1
                              (fadeIn(tween(190, easing = OshoMotion.CrispEase)) +
                                androidx.compose.animation.slideInHorizontally(
                                  tween(210, easing = OshoMotion.CrispEase)
                                ) { it / 16 * dir }) togetherWith
                                (fadeOut(tween(120)) +
                                  androidx.compose.animation.slideOutHorizontally(tween(140)) {
                                    -it / 20 * dir
                                  })
                            }
                          },
                          label = "studio_pane_content",
                        ) { activeKey ->
                          when (activeKey) {
                            "up_next" -> {
                              LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding =
                                  PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                              ) {
                                item(key = "studio_upnext_header") {
                                  Row(
                                    modifier =
                                      Modifier.fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                  ) {
                                    Text(
                                      text = "Playing next · ${combinedUpNext.size}",
                                      color = CadenceTheme.colors.textSecondary,
                                      fontSize = 11.5.sp,
                                      fontWeight = FontWeight.SemiBold,
                                      letterSpacing = 0.2.sp,
                                    )
                                    Text(
                                      text = "Open queue",
                                      color = CadenceTheme.colors.accent,
                                      fontSize = 11.5.sp,
                                      fontWeight = FontWeight.SemiBold,
                                      modifier =
                                        Modifier.clip(RoundedCornerShape(6.dp))
                                          .clickable {
                                            playerDetailsTab = PlayerDetailsTab.UP_NEXT
                                            showQueueDialog = true
                                          }
                                          .padding(horizontal = 6.dp, vertical = 3.dp),
                                    )
                                  }
                                }
                                itemsIndexed(
                                  combinedUpNext,
                                  key = { _, it -> it.slug },
                                  contentType = { _, _ -> "up_next_row" },
                                ) { idx, item ->
                                  Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                      modifier =
                                        Modifier.fillMaxWidth()
                                          .clip(RoundedCornerShape(10.dp))
                                          .clickable { onPlayQueueItem(item) }
                                          .padding(horizontal = 6.dp, vertical = 9.dp),
                                      verticalAlignment = Alignment.CenterVertically,
                                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                      val isVidThumb =
                                        isLandscapeVideoMedia(
                                          item.sourceType,
                                          item.slug,
                                          item.imageUrl,
                                        )
                                      CadenceMediaAspectFrame(
                                        imageUrl = item.imageUrl,
                                        sourceType = item.sourceType,
                                        fallbackTitle = item.seriesTitle.ifBlank { item.title },
                                        isContainerLandscape = isVidThumb,
                                        slug = item.slug,
                                        cornerRadius = 7.dp,
                                        showHairline = false,
                                        modifier =
                                          if (isVidThumb) Modifier.width(68.dp).aspectRatio(16f / 9f)
                                          else Modifier.size(44.dp),
                                      )
                                      Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                          text = DisplayMetaFormatter.sanitizeTitle(item.title),
                                          color = CadenceTheme.colors.textPrimary,
                                          fontSize = 13.5.sp,
                                          fontWeight = FontWeight.Medium,
                                          maxLines = 1,
                                          overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                          text =
                                            listOfNotNull(
                                                item.seriesTitle.takeIf { it.isNotBlank() },
                                                item.durationText.takeIf { it.isNotBlank() },
                                              )
                                              .joinToString(" • "),
                                          color = CadenceTheme.colors.textSecondary,
                                          fontSize = 11.5.sp,
                                          maxLines = 1,
                                          overflow = TextOverflow.Ellipsis,
                                        )
                                      }
                                      Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Play ${item.title}",
                                        tint = Color.White.copy(alpha = 0.65f),
                                        modifier = Modifier.size(18.dp),
                                      )
                                    }
                                    if (idx < combinedUpNext.lastIndex) {
                                      HorizontalDivider(
                                        color = Color.White.copy(alpha = 0.045f),
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(start = 6.dp, end = 6.dp),
                                      )
                                    }
                                  }
                                }
                              }
                            }
                            "transcript" -> {
                              Box(
                                modifier =
                                  Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 4.dp)
                              ) {
                                SyncedTranscriptView(
                                  transcript = matchingTranscript,
                                  isLoading = isLoadingTranscript,
                                  errorMessage = transcriptError,
                                  onRetry = { onRequestTranscript(true) },
                                  positionMs = state.positionMs,
                                  playbackTicks = playbackTicks,
                                  onSeekToLine = onSeek,
                                  onCalibrateLine = onCalibrateTranscriptLine,
                                  onShareLineQuote = { quote ->
                                    onShareQuote(quote, ep.title, ep.seriesTitle)
                                  },
                                  onGenerateAiTranscript = onGenerateAiTranscript,
                                  modifier = Modifier.fillMaxSize(),
                                )
                              }
                            }
                            "chapters" -> {
                              LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding =
                                  PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                              ) {
                                itemsIndexed(
                                  items = state.chapters,
                                  key = { idx, ch -> "ch_tab_${idx}_${ch.startPositionMs}" },
                                  contentType = { _, _ -> "chapter_row" },
                                ) { idx, ch ->
                                  Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                      modifier =
                                        Modifier.fillMaxWidth()
                                          .clip(RoundedCornerShape(10.dp))
                                          .clickable { onSeek(ch.startPositionMs) }
                                          .padding(horizontal = 8.dp, vertical = 12.dp),
                                      verticalAlignment = Alignment.CenterVertically,
                                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                      Text(
                                        text = formatDuration(ch.startPositionMs),
                                        color = CadenceTheme.colors.accent,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        style = OshoTypography.tabular,
                                      )
                                      Text(
                                        text = DisplayMetaFormatter.sanitizeTitle(ch.title),
                                        color = CadenceTheme.colors.textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                      )
                                    }
                                    if (idx < state.chapters.lastIndex) {
                                      HorizontalDivider(
                                        color = Color.White.copy(alpha = 0.045f),
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                      )
                                    }
                                  }
                                }
                              }
                            }
                            else -> {
                              val rawDesc =
                                episodeAbout?.episodeDescription?.takeIf { it.isNotBlank() }
                                  ?: ep.description.takeIf { it.isNotBlank() }
                                  ?: ""
                              val cleanDesc =
                                remember(rawDesc) {
                                  sanitizeDecorativeBoxArt(rawDesc)
                                    .ifBlank { "Description unavailable for this episode." }
                                }
                              val cleanBio =
                                remember(episodeAbout?.creatorBio) {
                                  sanitizeDecorativeBoxArt(episodeAbout?.creatorBio.orEmpty())
                                }
                              Column(
                                modifier =
                                  Modifier.fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                              ) {
                                Text(
                                  text =
                                    episodeAbout?.creatorName?.ifBlank { stickyCreatorLabel }
                                      ?: stickyCreatorLabel,
                                  color = CadenceTheme.colors.textPrimary,
                                  fontSize = 17.sp,
                                  fontWeight = FontWeight.Bold,
                                )
                                Text(
                                  text = cleanDesc,
                                  color = CadenceTheme.colors.textSecondary,
                                  fontSize = 13.5.sp,
                                  lineHeight = 21.sp,
                                )
                                if (cleanBio.isNotBlank()) {
                                  HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                                  Text(
                                    text = cleanBio,
                                    color = CadenceTheme.colors.textSecondary,
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                  )
                                }
                              }
                            }
                          }
                        }
                        // Bottom soft fade scrim so scrolled rows melt smoothly
                        Box(
                          modifier =
                            Modifier.align(Alignment.BottomCenter)
                              .fillMaxWidth()
                              .height(22.dp)
                              .background(
                                Brush.verticalGradient(
                                  listOf(
                                    Color.Transparent,
                                    CadenceTheme.colors.canvas.copy(alpha = 0.65f),
                                  )
                                )
                              )
                        )
                      }
                    }
                  }
                } else if (useLandscapeSplit) {
                  Row(
                    modifier =
                      Modifier.widthIn(max = 1080.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Box(
                      modifier = Modifier.weight(0.46f).padding(vertical = 8.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      artworkCarousel()
                    }
                    Column(
                      modifier = Modifier.weight(0.54f),
                      verticalArrangement = Arrangement.Center,
                    ) {
                      playerControlsColumn()
                    }
                  }
                } else {
                  Column(
                    modifier =
                      Modifier.cadenceBoundedWidth(playerWindowMetrics.playerPortraitMaxWidth),
                    horizontalAlignment = Alignment.CenterHorizontally,
                  ) {
                    AnimatedVisibility(
                      visible = !isSpotifyVideoMode,
                      enter =
                        if (reducedMotion) fadeIn(tween(0))
                        else
                          expandVertically(tween(220, easing = OshoMotion.CrispEase)) +
                            fadeIn(tween(200)),
                      exit =
                        if (reducedMotion) fadeOut(tween(0))
                        else
                          shrinkVertically(tween(220, easing = OshoMotion.CrispEase)) +
                            fadeOut(tween(150)),
                    ) {
                      Box(
                        modifier =
                          Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                      ) {
                        artworkCarousel()
                      }
                    }
                    playerControlsColumn()
                  }
                }
              }
            }

            val belowSectionModifier =
              if (playerLayoutMetrics.isTablet) {
                Modifier.widthIn(max = 640.dp).fillMaxWidth()
              } else {
                Modifier.fillMaxWidth()
              }

            // Seamless unboxed vertical flow for phone & tablet portrait:
            // Up Next -> Chapters (auto-scrolls single-line list) -> Transcript -> About -> Bookmarks.
            // Tablet landscape keeps its side-by-side tabbed studio pane above.
            if (
              !playerLayoutMetrics.useTabletSplitPlayer &&
                (manualUpcoming.isNotEmpty() || recommendedUpcoming.isNotEmpty())
            ) {
              item(key = "below_up_next_card", contentType = "below_up_next") {
                val allUpcoming =
                  remember(manualUpcoming, recommendedUpcoming) {
                    (manualUpcoming.map { it to true } + recommendedUpcoming.map { it to false })
                      .distinctBy { it.first.slug }
                  }
                val shown = allUpcoming.take(4)
                Column(modifier = belowSectionModifier) {
                  HorizontalDivider(
                    color = CadenceTheme.colors.borderSubtle,
                    thickness = 0.6.dp,
                  )
                  Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text = "Up Next",
                        color = CadenceTheme.colors.textPrimary,
                        style = CadenceTheme.typography.sectionTitle,
                      )
                      Row(
                        modifier =
                          Modifier.clip(RoundedCornerShape(6.dp))
                            .clickable {
                              playerDetailsTab = PlayerDetailsTab.UP_NEXT
                              showQueueDialog = true
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Text(
                          text = "Open queue",
                          color = CadenceTheme.colors.accent,
                          style = CadenceTheme.typography.chipLabel,
                        )
                        Icon(
                          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                          contentDescription = null,
                          tint = CadenceTheme.colors.accent,
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    }

                    Column {
                      shown.forEachIndexed { idx, (item, isManual) ->
                        val isVidThumb =
                          isLandscapeVideoMedia(item.sourceType, item.slug, item.imageUrl)
                        Row(
                          modifier =
                            Modifier.fillMaxWidth()
                              .clip(RoundedCornerShape(10.dp))
                              .clickable {
                                if (isManual) onPlayQueueItem(item)
                                else onPlayRecommendedQueueItem(item)
                              }
                              .padding(vertical = 8.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                          CadenceMediaAspectFrame(
                            imageUrl = item.imageUrl,
                            sourceType = item.sourceType,
                            fallbackTitle = item.seriesTitle.ifBlank { item.title },
                            isContainerLandscape = isVidThumb,
                            slug = item.slug,
                            cornerRadius = 7.dp,
                            showHairline = false,
                            modifier =
                              if (isVidThumb) Modifier.width(64.dp).aspectRatio(16f / 9f)
                              else Modifier.size(44.dp),
                          )
                          Column(modifier = Modifier.weight(1f)) {
                            Text(
                              text = DisplayMetaFormatter.sanitizeTitle(item.title),
                              color = CadenceTheme.colors.textPrimary,
                              style = CadenceTheme.typography.mediaTitle,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                            val durText = formatMediaDuration(item.durationText, item.durationMs)
                            val sub =
                              listOfNotNull(
                                  cleanEditorialTitle(item.seriesTitle).takeIf { it.isNotBlank() },
                                  durText.takeIf { it.isNotBlank() },
                                )
                                .joinToString(" • ")
                            if (sub.isNotBlank()) {
                              Text(
                                text = sub,
                                color = CadenceTheme.colors.textSecondary,
                                style = CadenceTheme.typography.metadata,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                              )
                            }
                          }
                          Icon(
                            imageVector =
                              if (idx == 0) Icons.Default.PlayArrow
                              else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = if (idx == 0) "Play Next" else null,
                            tint =
                              if (idx == 0) CadenceTheme.colors.accent
                              else CadenceTheme.colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                          )
                        }
                        if (idx < shown.lastIndex) {
                          HorizontalDivider(
                            modifier = Modifier.padding(start = if (isVidThumb) 76.dp else 56.dp),
                            color = CadenceTheme.colors.borderSubtle.copy(alpha = 0.55f),
                            thickness = 0.5.dp,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }

            // Section 2: Full single-line auto-scrolling Chapters directly below Up Next
            if (!playerLayoutMetrics.useTabletSplitPlayer && state.chapters.size >= 2) {
              item(key = "below_chapters_card", contentType = "below_chapters") {
                val canvasBase = CadenceTheme.colors.canvas
                val ticks by playbackTicks.collectAsStateWithLifecycle()
                val liveChapterPos =
                  if (ticks.positionMs > 0L) ticks.positionMs else state.positionMs
                val activeIdx =
                  remember(state.chapters, liveChapterPos) {
                    state.chapters
                      .indexOfLast { liveChapterPos >= it.startPositionMs }
                      .coerceAtLeast(0)
                  }
                val isScrollable = state.chapters.size > 4
                val inlineChaptersState =
                  rememberLazyListState(
                    initialFirstVisibleItemIndex = (activeIdx - 1).coerceAtLeast(0)
                  )
                var autoFollowChapters by remember(ep.slug) { mutableStateOf(true) }
                LaunchedEffect(inlineChaptersState.isScrollInProgress) {
                  if (inlineChaptersState.isScrollInProgress) {
                    autoFollowChapters = false
                  }
                }
                LaunchedEffect(activeIdx, ep.slug, autoFollowChapters) {
                  if (isScrollable && autoFollowChapters && activeIdx in state.chapters.indices) {
                    runCatching {
                      val targetIdx = (activeIdx - 1).coerceAtLeast(0)
                      if (reducedMotion) inlineChaptersState.scrollToItem(targetIdx)
                      else inlineChaptersState.animateScrollToItem(targetIdx)
                    }
                  }
                }

                Column(modifier = belowSectionModifier) {
                  HorizontalDivider(
                    color = CadenceTheme.colors.borderSubtle,
                    thickness = 0.6.dp,
                  )
                  Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Text(
                          text = "Chapters",
                          color = CadenceTheme.colors.textPrimary,
                          style = CadenceTheme.typography.sectionTitle,
                        )
                        Text(
                          text = "${state.chapters.size}",
                          color = CadenceTheme.colors.textMuted,
                          style = CadenceTheme.typography.numericClock,
                        )
                      }
                      Row(
                        modifier =
                          Modifier.clip(RoundedCornerShape(6.dp))
                            .clickable { showChaptersDialog = true }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Text(
                          text = "Open chapters",
                          color = CadenceTheme.colors.accent,
                          style = CadenceTheme.typography.chipLabel,
                        )
                        Icon(
                          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                          contentDescription = null,
                          tint = CadenceTheme.colors.accent,
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    }

                    if (isScrollable) {
                      Box(
                        modifier =
                          Modifier.fillMaxWidth()
                            .height(216.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CadenceTheme.colors.surface1.copy(alpha = 0.45f))
                      ) {
                        LazyColumn(
                          state = inlineChaptersState,
                          modifier = Modifier.fillMaxSize(),
                          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                          verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                          itemsIndexed(
                            items = state.chapters,
                            key = { idx, ch -> "inline_ch_${idx}_${ch.startPositionMs}" },
                            contentType = { _, _ -> "inline_chapter_row" },
                          ) { idx, chap ->
                            val isCurrent = idx == activeIdx
                            Row(
                              modifier =
                                Modifier.fillMaxWidth()
                                  .height(42.dp)
                                  .clip(RoundedCornerShape(9.dp))
                                  .background(
                                    if (isCurrent) CadenceTheme.colors.accentMuted.copy(alpha = 0.6f)
                                    else Color.Transparent
                                  )
                                  .clickable {
                                    autoFollowChapters = true
                                    onSeek(chap.startPositionMs)
                                  }
                                  .padding(horizontal = 10.dp),
                              verticalAlignment = Alignment.CenterVertically,
                              horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                              Text(
                                text = formatDuration(chap.startPositionMs),
                                color =
                                  if (isCurrent) CadenceTheme.colors.accent
                                  else CadenceTheme.colors.textMuted,
                                style = CadenceTheme.typography.numericClock,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.width(50.dp),
                              )
                              Text(
                                text = DisplayMetaFormatter.sanitizeTitle(chap.title),
                                color =
                                  if (isCurrent) CadenceTheme.colors.textPrimary
                                  else CadenceTheme.colors.textSecondary,
                                style = CadenceTheme.typography.body,
                                fontWeight =
                                  if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                              )
                              if (isCurrent && state.isPlaying) {
                                AnimatedEqualizerBars(
                                  isPlaying = true,
                                  color = CadenceTheme.colors.accent,
                                  modifier = Modifier.size(12.dp),
                                )
                              }
                            }
                          }
                        }
                        Box(
                          modifier =
                            Modifier.align(Alignment.TopCenter)
                              .fillMaxWidth()
                              .height(14.dp)
                              .background(
                                Brush.verticalGradient(
                                  listOf(canvasBase.copy(alpha = 0.72f), Color.Transparent)
                                )
                              )
                        )
                        Box(
                          modifier =
                            Modifier.align(Alignment.BottomCenter)
                              .fillMaxWidth()
                              .height(16.dp)
                              .background(
                                Brush.verticalGradient(
                                  listOf(Color.Transparent, canvasBase.copy(alpha = 0.72f))
                                )
                              )
                        )
                        if (!autoFollowChapters) {
                          Surface(
                            color = CadenceTheme.colors.surface2.copy(alpha = 0.94f),
                            shape = CircleShape,
                            border =
                              androidx.compose.foundation.BorderStroke(
                                0.7.dp,
                                CadenceTheme.colors.accent.copy(alpha = 0.55f),
                              ),
                            modifier =
                              Modifier.align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                                .clip(CircleShape)
                                .clickable { autoFollowChapters = true },
                          ) {
                            Text(
                              text = "Follow current",
                              color = CadenceTheme.colors.accent,
                              style = CadenceTheme.typography.chipLabel,
                              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                          }
                        }
                      }
                    } else {
                      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        state.chapters.forEachIndexed { idx, chap ->
                          val isCurrent = idx == activeIdx
                          Row(
                            modifier =
                              Modifier.fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                  if (isCurrent) CadenceTheme.colors.accentMuted.copy(alpha = 0.6f)
                                  else Color.Transparent
                                )
                                .clickable { onSeek(chap.startPositionMs) }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                          ) {
                            Text(
                              text = formatDuration(chap.startPositionMs),
                              color =
                                if (isCurrent) CadenceTheme.colors.accent
                                else CadenceTheme.colors.textMuted,
                              style = CadenceTheme.typography.numericClock,
                              fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                              maxLines = 1,
                              modifier = Modifier.width(50.dp),
                            )
                            Text(
                              text = DisplayMetaFormatter.sanitizeTitle(chap.title),
                              color =
                                if (isCurrent) CadenceTheme.colors.textPrimary
                                else CadenceTheme.colors.textSecondary,
                              style = CadenceTheme.typography.body,
                              fontWeight =
                                if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                              modifier = Modifier.weight(1f),
                            )
                            if (isCurrent && state.isPlaying) {
                              AnimatedEqualizerBars(
                                isPlaying = true,
                                color = CadenceTheme.colors.accent,
                                modifier = Modifier.size(12.dp),
                              )
                            }
                          }
                        }
                      }
                    }
                  }
                }
              }
            }

            // Section 2: Seamless unboxed Transcript band (auto-hidden when unavailable)
            if (!playerLayoutMetrics.useTabletSplitPlayer && matchingTranscript != null) {
              item(key = "below_transcript_card", contentType = "below_transcript") {
                val transcriptMaskBase = CadenceTheme.colors.canvas
                val ticks by playbackTicks.collectAsStateWithLifecycle()
                val liveTranscriptPos =
                  if (ticks.positionMs > 0L) ticks.positionMs else state.positionMs
                val activeLineIdx =
                  remember(matchingTranscript, liveTranscriptPos) {
                    findActiveLineIndex(matchingTranscript.lines, liveTranscriptPos)
                      .coerceAtLeast(0)
                  }
                val previewListState =
                  rememberLazyListState(
                    initialFirstVisibleItemIndex = (activeLineIdx - 1).coerceAtLeast(0)
                  )
                LaunchedEffect(activeLineIdx, matchingTranscript.episodeSlug) {
                  if (activeLineIdx in matchingTranscript.lines.indices) {
                    runCatching {
                      previewListState.animateScrollToItem((activeLineIdx - 1).coerceAtLeast(0))
                    }
                  }
                }

                Column(modifier = belowSectionModifier) {
                  HorizontalDivider(
                    color = CadenceTheme.colors.borderSubtle,
                    thickness = 0.6.dp,
                  )
                  Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Text(
                          text = "Transcript",
                          color = CadenceTheme.colors.textPrimary,
                          style = CadenceTheme.typography.sectionTitle,
                        )
                        Box(
                          modifier =
                            Modifier.size(6.dp)
                              .clip(CircleShape)
                              .background(CadenceTheme.colors.accent)
                        )
                      }
                      Row(
                        modifier =
                          Modifier.clip(RoundedCornerShape(6.dp))
                            .clickable {
                              playerDetailsTab = PlayerDetailsTab.TRANSCRIPT
                              showQueueDialog = true
                              onRequestTranscript(true)
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Text(
                          text = "Expand",
                          color = CadenceTheme.colors.accent,
                          style = CadenceTheme.typography.chipLabel,
                        )
                        Icon(
                          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                          contentDescription = null,
                          tint = CadenceTheme.colors.accent,
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    }

                    Box(
                      modifier =
                        Modifier.fillMaxWidth()
                          .height(156.dp)
                          .clip(RoundedCornerShape(12.dp))
                          .background(
                            Brush.verticalGradient(
                              listOf(
                                lerp(transcriptMaskBase, topBg, 0.14f).copy(alpha = 0.55f),
                                Color.White.copy(alpha = 0.02f),
                              )
                            )
                          )
                    ) {
                      LazyColumn(
                        state = previewListState,
                        userScrollEnabled = false,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        itemsIndexed(
                          items = matchingTranscript.lines,
                          key = { idx, line -> "prev_tr_${idx}_${line.startMs}" },
                          contentType = { _, _ -> "preview_transcript_line" },
                        ) { idx, line ->
                          val isActiveLine = idx == activeLineIdx
                          Text(
                            text = line.text,
                            color =
                              if (isActiveLine) CadenceTheme.colors.textPrimary
                              else CadenceTheme.colors.textSecondary.copy(alpha = 0.62f),
                            style = CadenceTheme.typography.captionLive,
                            fontWeight =
                              if (isActiveLine) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                              Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                  if (isActiveLine) CadenceTheme.colors.surface2.copy(alpha = 0.65f)
                                  else Color.Transparent
                                )
                                .clickable { onSeek(line.startMs) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                          )
                        }
                      }
                      Box(
                        modifier =
                          Modifier.align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(18.dp)
                            .background(
                              Brush.verticalGradient(
                                listOf(transcriptMaskBase.copy(alpha = 0.78f), Color.Transparent)
                              )
                            )
                      )
                      Box(
                        modifier =
                          Modifier.align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(20.dp)
                            .background(
                              Brush.verticalGradient(
                                listOf(Color.Transparent, transcriptMaskBase.copy(alpha = 0.78f))
                              )
                            )
                      )
                    }
                  }
                }
              }
            }

            // Section 3: Seamless unboxed About Speaker / Episode
            if (!playerLayoutMetrics.useTabletSplitPlayer) {
              item(key = "below_about_card", contentType = "below_about") {
                val creatorName =
                  episodeAbout?.creatorName?.takeIf { it.isNotBlank() }
                    ?: cleanEditorialTitle(ep.seriesTitle).ifBlank { "Speaker" }
                val creatorSlug =
                  episodeAbout?.creatorSeriesSlug?.takeIf { it.isNotBlank() } ?: ep.seriesSlug
                val rawDesc =
                  episodeAbout?.episodeDescription?.takeIf { it.isNotBlank() }
                    ?: ep.description.takeIf { it.isNotBlank() }
                    ?: ""
                val notes =
                  remember(rawDesc, ep.title, creatorName, episodeAbout?.isLoading) {
                    sanitizeDecorativeBoxArt(cleanEpisodeNotes(rawDesc)).ifBlank {
                      if (episodeAbout?.isLoading == true) {
                        "Loading episode notes..."
                      } else {
                        "A full-length talk from $creatorName exploring ${cleanEditorialTitle(ep.title)}."
                      }
                    }
                  }
                val meta =
                  episodeAbout?.publishedOrMeta?.takeIf { it.isNotBlank() }
                    ?: formatMediaDuration(ep.durationText, ep.durationMs)
                val topicChip = OshoGenreTaxonomy.shortLabelForGenreId(ep.primaryGenreId).trim()
                Column(modifier = belowSectionModifier) {
                  HorizontalDivider(
                    color = CadenceTheme.colors.borderSubtle,
                    thickness = 0.6.dp,
                  )
                  Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      OshoSmartFrame(
                        imageUrl = episodeAbout?.creatorAvatarUrl ?: ep.imageUrl,
                        sourceType =
                          if (isEpOsho) ContentSource.OSHO_WORLD
                          else ContentSource.YOUTUBE_CHANNEL,
                        fallbackTitle = creatorName,
                        cornerRadius = if (isEpOsho) 10.dp else 22.dp,
                        modifier = Modifier.size(44.dp),
                      )
                      Column(
                        modifier =
                          Modifier.weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = creatorSlug.isNotBlank()) {
                              onOpenCreatorSeries(creatorSlug)
                            }
                            .padding(vertical = 2.dp)
                      ) {
                        Text(
                          text = if (isEpOsho) "ABOUT THE SERIES" else "ABOUT THE CHANNEL",
                          color = CadenceTheme.colors.textMuted,
                          style = CadenceTheme.typography.microLabel,
                          maxLines = 1,
                        )
                        Text(
                          text = creatorName,
                          color = CadenceTheme.colors.textPrimary,
                          style = CadenceTheme.typography.sectionTitle,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      Surface(
                        color =
                          if (isCreatorFollowedOrSaved) CadenceTheme.colors.accentMuted
                          else Color.Transparent,
                        shape = CircleShape,
                        border =
                          androidx.compose.foundation.BorderStroke(
                            0.75.dp,
                            if (isCreatorFollowedOrSaved)
                              CadenceTheme.colors.accent.copy(alpha = 0.55f)
                            else CadenceTheme.colors.borderSubtle,
                          ),
                        modifier =
                          Modifier.defaultMinSize(minHeight = 36.dp).clip(CircleShape).clickable {
                            onToggleFollowOrSaveCreator()
                          },
                      ) {
                        Box(
                          modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                          contentAlignment = Alignment.Center,
                        ) {
                          Text(
                            text = if (isCreatorFollowedOrSaved) "Following" else "Follow",
                            color =
                              if (isCreatorFollowedOrSaved) CadenceTheme.colors.accent
                              else CadenceTheme.colors.textPrimary,
                            style = CadenceTheme.typography.chipLabel,
                          )
                        }
                      }
                    }
                    Text(
                      text = notes,
                      color = CadenceTheme.colors.textSecondary,
                      style = CadenceTheme.typography.body,
                      maxLines = if (expandAboutEpisode) 24 else 4,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      val subMeta =
                        listOfNotNull(
                            topicChip.takeIf { it.isNotBlank() },
                            meta.takeIf { it.isNotBlank() },
                          )
                          .joinToString(" • ")
                      Text(
                        text = subMeta,
                        color = CadenceTheme.colors.textMuted,
                        style = CadenceTheme.typography.numericClock,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                          Modifier.weight(1f)
                            .then(
                              if (topicChip.isNotBlank()) {
                                Modifier.clickable { onExploreGenreOrEntity(topicChip, false) }
                              } else Modifier
                            ),
                      )
                      if (notes.length > 150) {
                        Text(
                          text = if (expandAboutEpisode) "Show less" else "Read more",
                          color = CadenceTheme.colors.textPrimary,
                          style = CadenceTheme.typography.chipLabel,
                          modifier =
                            Modifier.clip(RoundedCornerShape(8.dp))
                              .clickable { expandAboutEpisode = !expandAboutEpisode }
                              .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                      }
                    }
                  }
                }
              }
            }

            // Section 4: Unboxed Bookmarks in this talk (phone & tablet portrait only)
            if (!playerLayoutMetrics.useTabletSplitPlayer) {
            item(key = "below_bookmarks_card", contentType = "below_bookmarks") {
              Column(modifier = belowSectionModifier) {
                HorizontalDivider(
                  color = CadenceTheme.colors.borderSubtle,
                  thickness = 0.6.dp,
                )
                Column(
                  modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "Bookmarks in this talk",
                      color = CadenceTheme.colors.textPrimary,
                      style = CadenceTheme.typography.sectionTitle,
                    )
                    Text(
                      text = "+ Add",
                      color = CadenceTheme.colors.accent,
                      style = CadenceTheme.typography.chipLabel,
                      modifier =
                        Modifier.clip(RoundedCornerShape(6.dp))
                          .clickable {
                            val capturedMs =
                              playbackTicks.value.positionMs.takeIf { it > 0L } ?: state.positionMs
                            bookmarkDraftTarget = ep to capturedMs
                            showBookmarkDialog = true
                          }
                          .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                  }

                  if (bookmarks.isNotEmpty()) {
                    Column {
                      bookmarks.forEachIndexed { bmIdx, bm ->
                        Row(
                          modifier =
                            Modifier.fillMaxWidth()
                              .clip(RoundedCornerShape(8.dp))
                              .clickable { onSeek(bm.timestampMs) }
                              .padding(vertical = 7.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                          Text(
                            text = formatDuration(bm.timestampMs),
                            color = OshoColors.AccentGlow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            style = OshoTypography.tabular,
                          )
                          Text(
                            text = bm.note.ifBlank { "Saved bookmark" },
                            color = OshoColors.TextPrimary,
                            fontSize = 13.5.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                          )
                          IconButton(
                            onClick = { onShareQuote(bm.note, bm.episodeTitle, bm.seriesTitle) },
                            modifier = Modifier.size(32.dp),
                          ) {
                            Icon(
                              Icons.Default.Share,
                              contentDescription = "Share quote card",
                              tint = OshoColors.TextSecondary,
                              modifier = Modifier.size(16.dp),
                            )
                          }
                          IconButton(
                            onClick = { onDeleteBookmark(bm.id) },
                            modifier = Modifier.size(32.dp),
                          ) {
                            Icon(
                              Icons.Default.DeleteOutline,
                              contentDescription = "Delete",
                              tint = OshoColors.TextSecondary,
                              modifier = Modifier.size(16.dp),
                            )
                          }
                        }
                        if (bmIdx < bookmarks.lastIndex) {
                          HorizontalDivider(
                            color = Color.White.copy(alpha = 0.05f),
                            thickness = 0.5.dp,
                          )
                        }
                      }
                    }
                  } else {
                    Text(
                      text = "Save memorable lines or timestamps while you listen.",
                      color = OshoColors.TextSecondary,
                      fontSize = 12.5.sp,
                    )
                  }
                }
              }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
            }
          }
          // Soft Obsidian Fade Scrim below pinned header so scrolled lines never slice abruptly
          val showTopFadeScrim by remember {
            derivedStateOf {
              !playerLayoutMetrics.useTabletSplitPlayer &&
                (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 18)
            }
          }
          androidx.compose.animation.AnimatedVisibility(
            visible = showTopFadeScrim && !isScrolledPastHero,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.TopCenter),
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(20.dp)
                  .background(
                    Brush.verticalGradient(
                      listOf(
                        CadenceTheme.colors.canvas,
                        CadenceTheme.colors.canvas.copy(alpha = 0.62f),
                        Color.Transparent,
                      )
                    )
                  )
            )
          }

        }
      }
    }
  }

  if (showStopDownloadDialog) {
    OshoConfirmSheet(
      title = "Stop Download?",
      message = "\"${ep.title}\" is currently downloading. Do you want to stop it?",
      confirmLabel = "Stop Download",
      onConfirm = onToggleDownload,
      onDismiss = { showStopDownloadDialog = false },
    )
  }

  if (showPlayerOptionsSheet) {
    GlacierModalSheet(title = "More", onDismiss = { showPlayerOptionsSheet = false }) {
      val dlLabel =
        when {
          downloadProgress != null ->
            "Downloading offline (${(downloadProgress * 100).toInt()}%) • Cancel"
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
        },
      )
      OshoSheetOptionRow(
        label = "Add to playlist",
        icon = Icons.AutoMirrored.Filled.PlaylistAdd,
        onClick = {
          showPlayerOptionsSheet = false
          showAddToPlaylistSheet = true
        },
      )
      OshoSheetOptionRow(
        label = "Focus & meditation mode",
        icon = Icons.Default.CenterFocusStrong,
        onClick = {
          showPlayerOptionsSheet = false
          onEnterFocusMode()
        },
      )
      OshoSheetOptionRow(
        label = "Audio settings",
        subtitle = "Listening mode, clarity & equalizer",
        icon = Icons.Default.GraphicEq,
        isSelected =
          state.clarityPreset != ClarityPreset.OFF ||
            state.centeredMonoEnabled ||
            state.skipSilenceEnabled ||
            state.loudnessMode != LoudnessMode.OFF,
        onClick = {
          showPlayerOptionsSheet = false
          showClarityDialog = true
        },
      )
      OshoSheetOptionRow(
        label = "Share",
        icon = Icons.Default.Share,
        onClick = {
          showPlayerOptionsSheet = false
          onShareEpisodeLink()
        },
      )
    }
  }

  if (showVideoSettingsSheet) {
    VideoSettingsBottomSheet(
      subtitlesEnabled = videoSubtitlesEnabled,
      hasCaptions = hasTextContent,
      activeResolutionHeight = state.activeVideoResolutionHeight,
      selectedCapHeight = state.selectedVideoMaxHeight,
      onToggleSubtitles = {
        onToggleVideoSubtitles()
        if (!videoSubtitlesEnabled) onRequestTranscript(true)
      },
      onOpenQuality = {
        showVideoSettingsSheet = false
        showVideoQualitySheet = true
      },
      onDismiss = { showVideoSettingsSheet = false },
    )
  }

  if (showVideoQualitySheet) {
    VideoQualityBottomSheet(
      availableTracks = state.availableVideoTracks,
      selectedCapHeight = state.selectedVideoMaxHeight,
      activeHeight = state.activeVideoResolutionHeight,
      onSelectCap = onSetVideoQualityCap,
      onDismiss = { showVideoQualitySheet = false },
    )
  }

  if (showClarityDialog) {
    var showCustomEq by remember { mutableStateOf(false) }
    GlacierModalSheet(
      title = "Audio settings",
      onDismiss = {
        showClarityDialog = false
        showCustomEq = false
      },
    ) {
      CalmAudioSettingsBody(
        state = state,
        showCustomEq = showCustomEq,
        onShowCustomEq = { showCustomEq = it },
        onSelectClarityPreset = onSelectClarityPreset,
        onSetTrimSilenceMode = onSetTrimSilenceMode,
        onSetLoudnessMode = onSetLoudnessMode,
        onToggleCenteredMono = onToggleCenteredMono,
        onSetCustomEq = onSetCustomEq,
        onApplyAutoEqProfile = onApplyAutoEqProfile,
        onOpenAudioTrack =
          if (state.availableAudioTracks.size > 1) {
            {
              showClarityDialog = false
              showAudioTrackDialog = true
            }
          } else {
            null
          },
      )
    }
  }

  if (showAudioTrackDialog) {
    GlacierModalSheet(
      title = "Audio language & track",
      onDismiss = { showAudioTrackDialog = false },
    ) {
      Text(
        text =
          "Original creator audio plays first by default. Switch tracks below if an AI-dubbed or alternate language stream is available.",
        style = OshoTypography.meta,
        color = OshoColors.TextSecondary,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
      )
      Spacer(Modifier.height(4.dp))
      state.availableAudioTracks.forEach { track ->
        val selected =
          track.trackKey ==
            (state.activeAudioTrackKey ?: state.availableAudioTracks.firstOrNull()?.trackKey)
        val rowShape = RoundedCornerShape(OshoRadius.Control)
        Surface(
          color = if (selected) OshoColors.AccentGlowSoft else OshoColors.SurfaceGroupRow,
          shape = rowShape,
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 4.dp)
              .border(
                0.6.dp,
                if (selected) OshoColors.AccentPrimary.copy(alpha = 0.65f)
                else OshoColors.DividerHairline.copy(alpha = 0.72f),
                rowShape,
              )
              .clip(rowShape)
              .clickable {
                onSelectAudioTrack(track.trackKey)
                showAudioTrackDialog = false
              },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = track.label,
                color = if (selected) OshoColors.AccentGlow else OshoColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
              )
              Text(
                text =
                  when {
                    track.isOriginal -> "Original creator voice"
                    track.isAutoDubbed -> "YouTube AI auto-dubbed track"
                    else -> "Alternate / dubbed audio track"
                  },
                style = OshoTypography.meta,
              )
            }
            if (selected) {
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = OshoColors.AccentGlow,
                modifier = Modifier.size(20.dp),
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
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
      }
    }
  }

  if (showBookmarkDialog) {
    val (capturedEp, capturedPos) =
      bookmarkDraftTarget
        ?: (ep to (playbackTicks.value.positionMs.takeIf { it > 0L } ?: state.positionMs))
    var noteText by remember(capturedEp.slug, capturedPos) { mutableStateOf("") }
    GlacierModalSheet(
      title = "Bookmark at ${formatDuration(capturedPos)}",
      onDismiss = {
        showBookmarkDialog = false
        bookmarkDraftTarget = null
      },
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it },
          placeholder = { Text("Add a note (optional)", color = GlacierIce.copy(alpha = 0.7f)) },
          singleLine = false,
          maxLines = 3,
          shape = RoundedCornerShape(12.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = OshoColors.SurfaceGroupRow,
              unfocusedContainerColor = OshoColors.SurfaceCardL1,
              focusedTextColor = OshoColors.TextPrimary,
              unfocusedTextColor = OshoColors.TextPrimary,
              focusedBorderColor = OshoColors.AccentGlow,
              unfocusedBorderColor = OshoColors.DividerHairline.copy(alpha = 0.72f),
            ),
          modifier = Modifier.fillMaxWidth(),
        )
        OshoPrimaryButton(
          label = "Bookmark",
          onClick = {
            onAddBookmarkAt(noteText, capturedEp, capturedPos)
            showBookmarkDialog = false
            bookmarkDraftTarget = null
          },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }

  if (showQueueDialog) {
    val queueListState = rememberLazyListState()
    val historyListState = rememberLazyListState()
    var clearedHistorySlugs by remember { mutableStateOf<Set<String>>(emptySet()) }
    val visibleHistory =
      remember(state.playedHistory, clearedHistorySlugs) {
        state.playedHistory.filterNot { it.slug in clearedHistorySlugs }.distinctBy { it.slug }
      }
    var showQueueHistory by remember { mutableStateOf(false) }
    var isEditMode by remember { mutableStateOf(false) }
    var showInlineSleepTray by remember { mutableStateOf(false) }
    var lastQueuedUndoTarget by remember { mutableStateOf<DiscourseEpisode?>(null) }
    LaunchedEffect(lastQueuedUndoTarget?.slug) {
      if (lastQueuedUndoTarget != null) {
        delay(3800L)
        lastQueuedUndoTarget = null
      }
    }
    val currentQueueIdx =
      remember(state.queue, ep.slug) {
        state.queue.indexOfFirst { it.slug == ep.slug }.coerceAtLeast(0)
      }
    val upcomingQueue =
      remember(state.queue, currentQueueIdx, ep.slug) {
        val rawNext =
          if (currentQueueIdx in state.queue.indices) {
            state.queue.drop(currentQueueIdx + 1)
          } else {
            state.queue.filter { it.slug != ep.slug }
          }
        rawNext.filter { it.slug != ep.slug }.distinctBy { it.slug }.take(14)
      }
    val displayedRecQueue =
      remember(state.recommendedQueue, upcomingQueue.size) {
        val recLimit = (14 - upcomingQueue.size).coerceIn(4, 14)
        state.recommendedQueue.distinctBy { it.slug }.take(recLimit)
      }
    val ticksSnapshot by playbackTicks.collectAsStateWithLifecycle()
    val sleepRemMs = ticksSnapshot.sleepTimerRemainingMs ?: state.sleepTimerRemainingMs
    val hasSleepTimer = sleepRemMs != null || state.sleepAtEndOfEpisode || state.sleepAtEndOfChapter
    val timerDockLabel =
      when {
        state.sleepAtEndOfEpisode -> "End Ep"
        state.sleepAtEndOfChapter -> "End Ch"
        sleepRemMs != null -> formatDuration(sleepRemMs)
        else -> "Timer"
      }

    LaunchedEffect(showQueueDialog) {
      if (showQueueDialog && state.recommendedQueue.isEmpty() && !state.isLoadingRecommendedQueue) {
        onRefreshRecommendedQueue(state.queueVibeFilter)
      }
    }
    LaunchedEffect(visibleHistory.size) {
      if (visibleHistory.isEmpty() && showQueueHistory) {
        showQueueHistory = false
      }
    }

    val queueSheetMaxWidth =
      if (playerLayoutMetrics.sheetMaxWidth == androidx.compose.ui.unit.Dp.Unspecified) 640.dp
      else playerLayoutMetrics.sheetMaxWidth
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showQueueDialog = false },
      sheetState = sheetState,
      sheetMaxWidth = queueSheetMaxWidth,
      containerColor = CadenceTheme.colors.surface3,
      contentColor = CadenceTheme.colors.textPrimary,
      scrimColor = CadenceTheme.colors.scrim,
      shape = CadenceTheme.shapes.sheetTop,
      dragHandle = {
        Box(
          modifier =
            Modifier.padding(top = 12.dp, bottom = 4.dp)
              .width(36.dp)
              .height(4.dp)
              .clip(CircleShape)
              .background(CadenceTheme.colors.textMuted.copy(alpha = 0.55f))
        )
      },
    ) {
      Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) {
        if (playerDetailsTab == PlayerDetailsTab.UP_NEXT) {
          // Minimalist Header: Queue | History (N) tab switch left + clean Reorder/Done action
          // right
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
              Column(
                modifier =
                  Modifier.clip(RoundedCornerShape(6.dp))
                    .clickable { showQueueHistory = false }
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "Queue",
                  color = if (!showQueueHistory) Color.White else OshoColors.TextTertiary,
                  fontSize = 19.sp,
                  fontWeight = if (!showQueueHistory) FontWeight.Bold else FontWeight.Medium,
                )
                Box(
                  modifier =
                    Modifier.width(24.dp)
                      .height(2.dp)
                      .clip(CircleShape)
                      .background(
                        if (!showQueueHistory) OshoColors.AccentGlow else Color.Transparent
                      )
                )
              }
              if (visibleHistory.isNotEmpty()) {
                Column(
                  modifier =
                    Modifier.clip(RoundedCornerShape(6.dp))
                      .clickable {
                        showQueueHistory = true
                        isEditMode = false
                        showInlineSleepTray = false
                      }
                      .padding(vertical = 6.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = "History (${visibleHistory.size})",
                    color = if (showQueueHistory) Color.White else OshoColors.TextTertiary,
                    fontSize = 19.sp,
                    fontWeight = if (showQueueHistory) FontWeight.Bold else FontWeight.Medium,
                  )
                  Box(
                    modifier =
                      Modifier.width(24.dp)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(
                          if (showQueueHistory) OshoColors.AccentGlow else Color.Transparent
                        )
                  )
                }
              }
            }
            if (!showQueueHistory && upcomingQueue.isNotEmpty()) {
              Text(
                text = if (isEditMode) "Done" else "Reorder",
                color = if (isEditMode) OshoColors.AccentGlow else OshoColors.TextSecondary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier =
                  Modifier.clip(RoundedCornerShape(8.dp))
                    .clickable { isEditMode = !isEditMode }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
              )
            }
          }

          if (showQueueHistory) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(text = "Recently played", color = OshoColors.TextSecondary, fontSize = 12.sp)
              TextButton(
                onClick = {
                  clearedHistorySlugs = clearedHistorySlugs + visibleHistory.map { it.slug }
                  onClearQueueHistory()
                }
              ) {
                Text(
                  "Clear",
                  color = OshoColors.DestructiveCoral,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
            LazyColumn(
              state = historyListState,
              modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 440.dp),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            ) {
              items(
        visibleHistory,
        key = { h -> "hist_${h.slug}" },
        contentType = { "history_queue_row" },
      ) { hEp ->
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .animateItem()
                      .clip(RoundedCornerShape(8.dp))
                      .clickable {
                        onPlayQueueItem(hEp)
                        showQueueDialog = false
                      }
                      .padding(vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  OshoSmartFrame(
                    imageUrl = hEp.imageUrl ?: hEp.channelAvatarUrl,
                    sourceType = inferSourceTypeFromSlug(hEp.slug, hEp.sourceType),
                    fallbackTitle = hEp.seriesTitle.ifBlank { hEp.title },
                    cornerRadius = 6.dp,
                    modifier = Modifier.width(52.dp).height(36.dp),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = DisplayMetaFormatter.sanitizeTitle(hEp.title),
                      color = Color.White,
                      fontSize = 14.sp,
                      fontWeight = FontWeight.Medium,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text =
                        formatNonRepeatingSubtitle(
                          hEp.title,
                          hEp.seriesTitle,
                          "Talk",
                          formatMediaDuration(hEp.durationText, hEp.durationMs),
                        ),
                      color = OshoColors.TextSecondary,
                      fontSize = 12.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                HorizontalDivider(
                  modifier = Modifier.padding(start = 64.dp),
                  color = OshoColors.DividerHairline.copy(alpha = 0.45f),
                  thickness = 0.6.dp,
                )
              }
            }
          } else {
            // Minimalist Compact Playing Now Strip (animated equalizer over thumbnail, understated
            // toggle)
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(width = 52.dp, height = 36.dp).clip(RoundedCornerShape(6.dp))
              ) {
                OshoSmartFrame(
                  imageUrl = ep.imageUrl ?: ep.channelAvatarUrl,
                  sourceType = inferSourceTypeFromSlug(ep.slug, ep.sourceType),
                  fallbackTitle = ep.seriesTitle.ifBlank { ep.title },
                  cornerRadius = 6.dp,
                  modifier = Modifier.fillMaxSize(),
                )
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .background(OshoColors.CanvasObsidian.copy(alpha = 0.54f)),
                  contentAlignment = Alignment.Center,
                ) {
                  AnimatedEqualizerBars(isPlaying = state.isPlaying, color = OshoColors.AccentGlow)
                }
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "PLAYING NOW",
                  color = OshoColors.AccentGlow,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.7.sp,
                )
                Text(
                  text = DisplayMetaFormatter.sanitizeTitle(ep.title),
                  color = Color.White,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    formatNonRepeatingSubtitle(
                      ep.title,
                      ep.seriesTitle,
                      "Talk",
                      formatMediaDuration(ep.durationText, ep.durationMs),
                    ),
                  color = OshoColors.TextSecondary,
                  fontSize = 12.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              CadenceIconButton(
                icon = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription =
                  if (state.isPlaying) "Pause ${cleanEditorialTitle(ep.title)}"
                  else "Play ${cleanEditorialTitle(ep.title)}",
                onClick = onTogglePlay,
                tint = Color.White,
                iconSize = 22.dp,
              )
            }

            HorizontalDivider(
              color = OshoColors.DividerHairline.copy(alpha = 0.55f),
              thickness = 0.6.dp,
              modifier = Modifier.padding(top = 4.dp),
            )

            AnimatedVisibility(
              visible = lastQueuedUndoTarget != null,
              enter = expandVertically(tween(180)) + fadeIn(tween(150)),
              exit = shrinkVertically(tween(150)) + fadeOut(tween(120)),
            ) {
              lastQueuedUndoTarget?.let { added ->
                Surface(
                  color = OshoColors.SurfaceElevatedL2,
                  shape = RoundedCornerShape(8.dp),
                  border =
                    androidx.compose.foundation.BorderStroke(
                      0.6.dp,
                      OshoColors.AccentPrimary.copy(alpha = 0.45f),
                    ),
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "Queued · ${DisplayMetaFormatter.sanitizeTitle(added.title)}",
                      color = Color.White,
                      fontSize = 12.5.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                      text = "Undo",
                      color = OshoColors.AccentGlow,
                      fontSize = 12.5.sp,
                      fontWeight = FontWeight.Bold,
                      modifier =
                        Modifier.clip(RoundedCornerShape(6.dp))
                          .clickable {
                            onRemoveQueueItem(added.slug)
                            lastQueuedUndoTarget = null
                          }
                          .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
              }
            }

            LazyColumn(
              state = queueListState,
              modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 440.dp),
              contentPadding = PaddingValues(top = 8.dp, bottom = 10.dp),
            ) {
              if (upcomingQueue.isNotEmpty()) {
                val totalUpcomingMs = upcomingQueue.sumOf { it.durationMs.coerceAtLeast(0L) }
                item(key = "header_next_in_queue") {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                      modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text =
                          "Next in Queue" +
                            if (totalUpcomingMs > 0L) " • ${formatDuration(totalUpcomingMs)}"
                            else "",
                        color = OshoColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                      )
                      if (isEditMode) {
                        Text(
                          text = "Clear all",
                          color = OshoColors.DestructiveCoral,
                          fontSize = 12.5.sp,
                          fontWeight = FontWeight.SemiBold,
                          modifier =
                            Modifier.clip(RoundedCornerShape(6.dp))
                              .clickable { onClearQueue() }
                              .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                      }
                    }
                    if (isEditMode && upcomingQueue.size >= 2) {
                      LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        val sortModes =
                          listOf(
                            "short" to "Shortest",
                            "series" to "By Series",
                            "diverse" to "Diverse",
                          )
                        items(sortModes, key = { it.first }, contentType = { "queue_sort_chip" }) { (mode, label) ->
                          Surface(
                            color = OshoColors.SurfaceControlTint,
                            shape = RoundedCornerShape(8.dp),
                            modifier =
                              Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                                onSortQueueUpcoming(mode)
                              },
                          ) {
                            Text(
                              text = label,
                              color = Color.White,
                              fontSize = 11.5.sp,
                              fontWeight = FontWeight.Medium,
                              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                          }
                        }
                      }
                    }
                  }
                }
                itemsIndexed(
        items = upcomingQueue,
        key = { _, item -> "up_${item.slug}" },
        contentType = { _, _ -> "upcoming_queue_row" },
      ) {
                  upIdx,
                  qEp ->
                  val actualQueueIndex =
                    remember(state.queue, qEp.slug) {
                      state.queue.indexOfFirst { it.slug == qEp.slug }
                    }
                  var isDraggingRow by remember(qEp.slug) { mutableStateOf(false) }
                  var showQueueRowMenu by remember(qEp.slug) { mutableStateOf(false) }
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .animateItem()
                        .background(
                          if (isDraggingRow) OshoColors.SurfaceElevatedL2 else Color.Transparent
                        )
                        .clickable {
                          onPlayQueueItem(qEp)
                          showQueueDialog = false
                        }
                        .padding(horizontal = 20.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    OshoSmartFrame(
                      imageUrl = qEp.imageUrl ?: qEp.channelAvatarUrl,
                      sourceType = inferSourceTypeFromSlug(qEp.slug, qEp.sourceType),
                      fallbackTitle = qEp.seriesTitle.ifBlank { qEp.title },
                      cornerRadius = 6.dp,
                      modifier = Modifier.width(56.dp).height(38.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = DisplayMetaFormatter.sanitizeTitle(qEp.title),
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                      val baseSub =
                        formatNonRepeatingSubtitle(
                          qEp.title,
                          qEp.seriesTitle,
                          "Talk",
                          formatMediaDuration(qEp.durationText, qEp.durationMs),
                        )
                      Text(
                        text =
                          if (qEp.slug in state.manualQueueSlugs) "Queued • $baseSub" else baseSub,
                        color = OshoColors.TextSecondary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    if (isEditMode) {
                      var dragAccumPx by remember { mutableFloatStateOf(0f) }
                      var dragIdx by
                        remember(actualQueueIndex) { mutableIntStateOf(actualQueueIndex) }
                      Box(
                        modifier =
                          Modifier.size(48.dp).pointerInput(qEp.slug, state.queue.size) {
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
                                if (
                                  dragAccumPx >= stepPx && dragIdx in 1 until state.queue.lastIndex
                                ) {
                                  onMoveQueueItem(dragIdx, dragIdx + 1)
                                  dragIdx += 1
                                  dragAccumPx -= stepPx
                                } else if (dragAccumPx <= -stepPx && dragIdx > 1) {
                                  onMoveQueueItem(dragIdx, dragIdx - 1)
                                  dragIdx -= 1
                                  dragAccumPx += stepPx
                                }
                              },
                            )
                          },
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          imageVector = Icons.Default.DragHandle,
                          contentDescription = "Drag to reorder ${cleanEditorialTitle(qEp.title)}",
                          tint = OshoColors.TextSecondary,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                      if (upIdx > 0 && actualQueueIndex > 1) {
                        CadenceIconButton(
                          icon = Icons.Default.KeyboardArrowUp,
                          contentDescription = "Move ${cleanEditorialTitle(qEp.title)} up",
                          onClick = { onMoveQueueItem(actualQueueIndex, actualQueueIndex - 1) },
                          tint = Color.White,
                          iconSize = 20.dp,
                        )
                      }
                      if (actualQueueIndex in 0 until state.queue.lastIndex) {
                        CadenceIconButton(
                          icon = Icons.Default.KeyboardArrowDown,
                          contentDescription = "Move ${cleanEditorialTitle(qEp.title)} down",
                          onClick = { onMoveQueueItem(actualQueueIndex, actualQueueIndex + 1) },
                          tint = Color.White,
                          iconSize = 20.dp,
                        )
                      }
                      CadenceIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Remove ${cleanEditorialTitle(qEp.title)}",
                        onClick = { onRemoveQueueItem(qEp.slug) },
                        tint = OshoColors.DestructiveCoral,
                        iconSize = 18.dp,
                      )
                    } else {
                      Box {
                        CadenceOverflowButton(
                          itemTitle = cleanEditorialTitle(qEp.title),
                          expanded = showQueueRowMenu,
                          onClick = { showQueueRowMenu = true },
                        )
                        DropdownMenu(
                          expanded = showQueueRowMenu,
                          onDismissRequest = { showQueueRowMenu = false },
                          containerColor = OshoColors.SurfaceElevatedL2,
                        ) {
                          DropdownMenuItem(
                            text = { Text("Manage order", color = Color.White, fontSize = 13.sp) },
                            onClick = {
                              showQueueRowMenu = false
                              isEditMode = true
                            },
                          )
                          DropdownMenuItem(
                            text = {
                              Text("Seed Radio from Talk", color = Color.White, fontSize = 13.sp)
                            },
                            onClick = {
                              showQueueRowMenu = false
                              onSeedRadioFromEpisode(qEp)
                            },
                          )
                          DropdownMenuItem(
                            text = {
                              Text(
                                "Not Interested",
                                color = OshoColors.DestructiveCoral,
                                fontSize = 13.sp,
                              )
                            },
                            onClick = {
                              showQueueRowMenu = false
                              onRemoveQueueItem(qEp.slug)
                              onNotInterestedEpisode(qEp)
                            },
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
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(top = if (upcomingQueue.isNotEmpty()) 12.dp else 4.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Up Next",
                        color = OshoColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                      )
                      if (state.queueRecommendationReason.isNotBlank()) {
                        Text(
                          text = state.queueRecommendationReason,
                          color = OshoColors.TextTertiary,
                          fontSize = 11.5.sp,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      modifier =
                        Modifier.clip(RoundedCornerShape(8.dp))
                          .clickable { onToggleAutoPlayRecommended() }
                          .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                      Text(
                        text = "Autoplay",
                        color =
                          if (state.autoPlayRecommended) Color.White else OshoColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                      )
                      Box(
                        modifier =
                          Modifier.width(34.dp)
                            .height(19.dp)
                            .clip(CircleShape)
                            .background(
                              if (state.autoPlayRecommended) OshoColors.AccentGlow
                              else Color.White.copy(alpha = 0.14f)
                            )
                            .padding(2.dp),
                        contentAlignment =
                          if (state.autoPlayRecommended) Alignment.CenterEnd
                          else Alignment.CenterStart,
                      ) {
                        Box(
                          modifier =
                            Modifier.size(15.dp)
                              .clip(CircleShape)
                              .background(
                                if (state.autoPlayRecommended) OshoColors.CanvasObsidian
                                else OshoColors.TextSecondary
                              )
                        )
                      }
                    }
                  }

                  // Vibe Filter Chips (clean lightweight pills)
                  LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    val vibeOptions =
                      listOf(
                        "best" to "For You",
                        "same_speaker" to "Same Speaker",
                        "short" to "Quick <25m",
                        "deep" to "Deep 45m+",
                      )
                    items(vibeOptions, key = { it.first }, contentType = { "vibe_chip" }) { (key, label) ->
                      val selected = state.queueVibeFilter == key
                      Surface(
                        color =
                          if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                        shape = CircleShape,
                        border =
                          androidx.compose.foundation.BorderStroke(
                            width = 0.75.dp,
                            color =
                              if (selected) Color.White.copy(alpha = 0.65f)
                              else OshoColors.DividerHairline,
                          ),
                        modifier =
                          Modifier.clip(CircleShape).clickable { onRefreshRecommendedQueue(key) },
                      ) {
                        Text(
                          text = label,
                          color = if (selected) Color.White else OshoColors.TextSecondary,
                          fontSize = 11.5.sp,
                          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                          modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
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
                      showActionSlot = true,
                    )
                  } else {
                    Spacer(modifier = Modifier.height(120.dp))
                  }
                }
              } else if (state.recommendedQueue.isEmpty()) {
                item(key = "rec_empty") {
                  Column(
                    modifier =
                      Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Text(
                      text =
                        state.queueRecommendationReason.ifBlank {
                          "No matching talks found for this filter yet."
                        },
                      color = OshoColors.TextSecondary,
                      fontSize = 13.sp,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      if (state.queueVibeFilter != "best") {
                        OshoActionPill(
                          label = "Switch to For You",
                          filled = true,
                          onClick = { onRefreshRecommendedQueue("best") },
                        )
                      }
                      OshoActionPill(
                        label = "Refresh",
                        filled = false,
                        icon = Icons.Default.Refresh,
                        onClick = { onRefreshRecommendedQueue(state.queueVibeFilter) },
                      )
                    }
                  }
                }
              } else {
                itemsIndexed(
        items = displayedRecQueue,
        key = { _, r -> "rec_${r.slug}" },
        contentType = { _, _ -> "recommended_queue_row" },
      ) {
                  _,
                  recEp ->
                  var showRecMenu by remember(recEp.slug) { mutableStateOf(false) }
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .animateItem()
                        .clickable {
                          onPlayRecommendedQueueItem(recEp)
                          showQueueDialog = false
                        }
                        .padding(horizontal = 20.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    OshoSmartFrame(
                      imageUrl = recEp.imageUrl ?: recEp.channelAvatarUrl,
                      sourceType = inferSourceTypeFromSlug(recEp.slug, recEp.sourceType),
                      fallbackTitle = recEp.seriesTitle.ifBlank { recEp.title },
                      cornerRadius = 6.dp,
                      modifier = Modifier.width(56.dp).height(38.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = DisplayMetaFormatter.sanitizeTitle(recEp.title),
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text =
                          formatNonRepeatingSubtitle(
                            recEp.title,
                            recEp.seriesTitle,
                            "Talk",
                            formatMediaDuration(recEp.durationText, recEp.durationMs),
                          ),
                        color = OshoColors.TextSecondary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    CadenceIconButton(
                      icon = Icons.Default.Add,
                      contentDescription = "Add ${cleanEditorialTitle(recEp.title)} to queue",
                      onClick = {
                        onPromoteRecommendedToQueue(recEp)
                        lastQueuedUndoTarget = recEp
                      },
                      tint = Color.White,
                      iconSize = 20.dp,
                    )
                    if (isEditMode) {
                      CadenceIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Dismiss ${cleanEditorialTitle(recEp.title)}",
                        onClick = { onDismissRecommendedFromQueue(recEp) },
                        tint = OshoColors.TextTertiary,
                        iconSize = 18.dp,
                      )
                    } else {
                      Box {
                        CadenceOverflowButton(
                          itemTitle = cleanEditorialTitle(recEp.title),
                          expanded = showRecMenu,
                          onClick = { showRecMenu = true },
                        )
                        DropdownMenu(
                          expanded = showRecMenu,
                          onDismissRequest = { showRecMenu = false },
                          containerColor = OshoColors.SurfaceElevatedL2,
                        ) {
                          DropdownMenuItem(
                            text = {
                              Text("Seed Radio from Talk", color = Color.White, fontSize = 13.sp)
                            },
                            onClick = {
                              showRecMenu = false
                              onSeedRadioFromEpisode(recEp)
                            },
                          )
                          DropdownMenuItem(
                            text = {
                              Text("Share Talk Link", color = Color.White, fontSize = 13.sp)
                            },
                            onClick = {
                              showRecMenu = false
                              onShareEpisode(recEp)
                            },
                          )
                          DropdownMenuItem(
                            text = {
                              Text(
                                "Not Interested",
                                color = OshoColors.DestructiveCoral,
                                fontSize = 13.sp,
                              )
                            },
                            onClick = {
                              showRecMenu = false
                              onDismissRecommendedFromQueue(recEp)
                            },
                          )
                        }
                      }
                    }
                  }
                }
                if (state.recommendedQueue.isNotEmpty()) {
                  item(key = "load_more_recommended_footer") {
                    Box(
                      modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      Surface(
                        color = OshoColors.SurfaceCardL1,
                        shape = CircleShape,
                        border =
                          androidx.compose.foundation.BorderStroke(
                            0.7.dp,
                            OshoColors.DividerHairline,
                          ),
                        modifier =
                          Modifier.clip(CircleShape).clickable(
                            enabled = !state.isLoadingRecommendedQueue
                          ) {
                            onLoadMoreRecommendedQueue()
                          },
                      ) {
                        Text(
                          text =
                            if (state.isLoadingRecommendedQueue) "Loading more talks..."
                            else "Load more Up Next",
                          color = OshoColors.TextSecondary,
                          fontSize = 12.sp,
                          fontWeight = FontWeight.Medium,
                          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                      }
                    }
                  }
                }
              }
            }

            // Expandable Inline Sleep Timer Strip (never closes Queue sheet)
            HorizontalDivider(
              color = OshoColors.DividerHairline.copy(alpha = 0.65f),
              thickness = 0.6.dp,
            )
            AnimatedVisibility(
              visible = showInlineSleepTray,
              enter = expandVertically(tween(200)) + fadeIn(tween(160)),
              exit = shrinkVertically(tween(160)) + fadeOut(tween(130)),
            ) {
              val activeMin = sleepRemMs?.let { ((it + 30_000L) / 60_000L).toInt() }
              val timerOpts =
                listOf(
                  0 to "Off",
                  15 to "15m",
                  30 to "30m",
                  45 to "45m",
                  60 to "1h",
                  -1 to "End Ep",
                )
              LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.03f)),
              ) {
                items(timerOpts, key = { it.first }, contentType = { "sleep_timer_chip" }) { (mins, label) ->
                  val selected =
                    when {
                      mins == 0 -> !hasSleepTimer
                      mins < 0 -> state.sleepAtEndOfEpisode || state.sleepAtEndOfChapter
                      else ->
                        !state.sleepAtEndOfEpisode &&
                          !state.sleepAtEndOfChapter &&
                          activeMin != null &&
                          kotlin.math.abs(activeMin - mins) <= 4
                    }
                  Surface(
                    color = if (selected) OshoColors.AccentGlowSoft else Color.Transparent,
                    shape = CircleShape,
                    border =
                      androidx.compose.foundation.BorderStroke(
                        0.75.dp,
                        if (selected) OshoColors.AccentPrimary.copy(alpha = 0.7f)
                        else OshoColors.DividerHairline,
                      ),
                    modifier =
                      Modifier.clip(CircleShape).clickable {
                        when {
                          mins == 0 -> onSetSleepMinutes(null)
                          mins < 0 -> onSetSleepEndOfEpisode(true)
                          else -> onSetSleepMinutes(mins)
                        }
                        showInlineSleepTray = false
                      },
                  ) {
                    Text(
                      text = label,
                      color = if (selected) OshoColors.AccentGlow else Color.White,
                      fontSize = 12.sp,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                  }
                }
              }
            }

            // Minimalist Unboxed Utility Strip (Shuffle · Repeat · Timer)
            val repeatIcon =
              if (state.repeatMode == QueueRepeatMode.ONE) {
                Icons.Default.RepeatOne
              } else {
                Icons.Default.Repeat
              }
            val repeatLabel =
              when (state.repeatMode) {
                QueueRepeatMode.OFF -> "Repeat"
                QueueRepeatMode.ALL -> "Repeat All"
                QueueRepeatMode.ONE -> "Repeat 1"
              }
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              QueueUtilityAction(
                icon = Icons.Default.Shuffle,
                label = "Shuffle",
                active = state.isQueueShuffled,
                onClick = onShuffleQueue,
                modifier = Modifier.weight(1f),
              )
              QueueUtilityAction(
                icon = repeatIcon,
                label = repeatLabel,
                active = state.repeatMode != QueueRepeatMode.OFF,
                onClick = onToggleRepeatMode,
                modifier = Modifier.weight(1f),
              )
              QueueUtilityAction(
                icon = Icons.Outlined.Timer,
                label = timerDockLabel,
                active = hasSleepTimer || showInlineSleepTray,
                onClick = { showInlineSleepTray = !showInlineSleepTray },
                modifier = Modifier.weight(1f),
              )
            }
          }
        } else if (playerDetailsTab == PlayerDetailsTab.TRANSCRIPT) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 360.dp, max = 520.dp)
                .padding(horizontal = 16.dp)
          ) {
            SyncedTranscriptView(
              transcript = matchingTranscript,
              isLoading = isLoadingTranscript,
              errorMessage = transcriptError,
              onRetry = { onRequestTranscript(true) },
              positionMs = state.positionMs,
              playbackTicks = playbackTicks,
              onSeekToLine = onSeek,
              onCalibrateLine = onCalibrateTranscriptLine,
              onShareLineQuote = { quote -> onShareQuote(quote, ep.title, ep.seriesTitle) },
              onGenerateAiTranscript = onGenerateAiTranscript,
              modifier = Modifier.fillMaxSize(),
            )
          }
        } else {
          val isOshoTalk =
            ep.sourceType == ContentSource.OSHO_WORLD &&
              !ep.slug.startsWith("yt") &&
              !ep.seriesSlug.startsWith("yt") &&
              !ep.audioUrl.startsWith("ytv:")
          val creatorName =
            episodeAbout?.creatorName?.takeIf { it.isNotBlank() }
              ?: cleanEditorialTitle(ep.seriesTitle).ifBlank { "Speaker" }
          val creatorSlug =
            episodeAbout?.creatorSeriesSlug?.takeIf { it.isNotBlank() } ?: ep.seriesSlug
          val rawDescription =
            episodeAbout?.episodeDescription?.takeIf { it.isNotBlank() }
              ?: ep.description.takeIf { it.isNotBlank() }
              ?: if (episodeAbout?.isLoading == true) "Loading episode notes..." else ""
          val notes =
            remember(rawDescription, ep.title, creatorName) {
              cleanEpisodeNotes(rawDescription).ifBlank {
                if (episodeAbout?.isLoading == true) {
                  "Loading episode notes..."
                } else {
                  "A full-length talk from $creatorName exploring ${cleanEditorialTitle(ep.title)}."
                }
              }
            }
          val meta =
            episodeAbout?.publishedOrMeta?.takeIf { it.isNotBlank() }
              ?: formatDuration(ep.durationMs).takeIf { it.isNotBlank() }
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = if (isOshoTalk) "About the discourse" else "About the episode",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
              )
              if (!meta.isNullOrBlank()) {
                Text(
                  text = meta,
                  color = OshoColors.TextSecondary,
                  fontSize = 12.sp,
                  style = OshoTypography.tabular,
                )
              }
            }
            Text(
              text = notes,
              color = OshoColors.TextSecondary,
              fontSize = 14.sp,
              lineHeight = 21.sp,
            )
            HorizontalDivider(color = OshoColors.DividerHairline)
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              OshoSmartFrame(
                imageUrl = episodeAbout?.creatorAvatarUrl ?: ep.imageUrl,
                sourceType =
                  if (isOshoTalk) ContentSource.OSHO_WORLD else ContentSource.YOUTUBE_CHANNEL,
                fallbackTitle = creatorName,
                cornerRadius = if (isOshoTalk) 10.dp else 24.dp,
                modifier = Modifier.size(44.dp),
              )
              Column(
                modifier =
                  Modifier.weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = creatorSlug.isNotBlank()) {
                      onOpenCreatorSeries(creatorSlug)
                    }
                    .padding(vertical = 4.dp)
              ) {
                Text(
                  text = creatorName,
                  color = Color.White,
                  fontSize = 14.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = if (isOshoTalk) "Open series" else "Open channel",
                  color = OshoColors.TextSecondary,
                  fontSize = 12.sp,
                  maxLines = 1,
                )
              }
              CadenceFollowButton(
                channelName = creatorName,
                isFollowed = isCreatorFollowedOrSaved,
                onClick = onToggleFollowOrSaveCreator,
              )
            }
            OshoActionPill(
              label = "Share episode",
              icon = Icons.Default.Share,
              filled = false,
              onClick = {
                val snippet = notes.take(180).ifBlank { cleanEditorialTitle(ep.title) }
                onShareQuote(
                  snippet,
                  cleanEditorialTitle(ep.title),
                  cleanEditorialTitle(ep.seriesTitle),
                )
              },
              modifier = Modifier.fillMaxWidth(),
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
      onDismiss = { showAddToPlaylistSheet = false },
    )
  }

  if (showChaptersDialog && state.chapters.size >= 2) {
    val ticks by playbackTicks.collectAsStateWithLifecycle()
    val liveChapterPos = if (ticks.positionMs > 0L) ticks.positionMs else state.positionMs
    val episodeTotalMs = if (ticks.durationMs > 0L) ticks.durationMs else state.durationMs
    val activeChapterIdx =
      remember(state.chapters, liveChapterPos) {
        state.chapters.indexOfLast { liveChapterPos >= it.startPositionMs }.coerceAtLeast(0)
      }
    val chaptersListState = rememberLazyListState()
    var autoFollowDialogChapters by remember(showChaptersDialog) { mutableStateOf(true) }
    LaunchedEffect(chaptersListState.isScrollInProgress) {
      if (chaptersListState.isScrollInProgress) {
        autoFollowDialogChapters = false
      }
    }
    LaunchedEffect(showChaptersDialog) {
      if (showChaptersDialog && activeChapterIdx >= 0) {
        runCatching {
          chaptersListState.scrollToItem((activeChapterIdx - 1).coerceAtLeast(0))
        }
      }
    }
    LaunchedEffect(activeChapterIdx, autoFollowDialogChapters, showChaptersDialog) {
      if (showChaptersDialog && autoFollowDialogChapters && activeChapterIdx >= 0) {
        runCatching {
          val targetIdx = (activeChapterIdx - 1).coerceAtLeast(0)
          if (reducedMotion) chaptersListState.scrollToItem(targetIdx)
          else chaptersListState.animateScrollToItem(targetIdx)
        }
      }
    }
    OshoBottomSheet(
      title = "Chapters",
      subtitle = "${state.chapters.size} chapters",
      onDismiss = { showChaptersDialog = false },
    ) {
      val chapterMetaCache =
        remember(state.chapters, episodeTotalMs) {
          state.chapters.mapIndexed { index, chap ->
            val nextStart =
              state.chapters.getOrNull(index + 1)?.startPositionMs
                ?: episodeTotalMs.takeIf { it > chap.startPositionMs }
                ?: Long.MAX_VALUE
            val chapterDurMs =
              when {
                chap.durationMs > 0L -> chap.durationMs
                nextStart != Long.MAX_VALUE -> (nextStart - chap.startPositionMs).coerceAtLeast(0L)
                else -> 0L
              }
            val chapterLenLabel = formatMediaDuration(chap.durationText, chapterDurMs)
            val meta = buildString {
              if (chapterLenLabel.isNotBlank()) append(chapterLenLabel)
              val startLabel = formatDuration(chap.startPositionMs)
              if (isNotEmpty()) append(" • ")
              append(startLabel)
            }
            nextStart to meta
          }
        }
      LazyColumn(
        state = chaptersListState,
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        itemsIndexed(
          items = state.chapters,
          key = { idx, item -> "chap_${idx}_${item.startPositionMs}" },
          contentType = { _, _ -> "chapter_dialog_row" },
        ) { index, chap ->
          val (nextStart, chapterMeta) = chapterMetaCache[index]
          val isCurrentChapter =
            liveChapterPos >= chap.startPositionMs && liveChapterPos < nextStart
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isCurrentChapter) OshoColors.AccentGlowSoft else Color.Transparent)
                .clickable {
                  onSeek(chap.startPositionMs)
                  showChaptersDialog = false
                }
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier.size(width = 64.dp, height = 38.dp).clip(RoundedCornerShape(6.dp))
            ) {
              DiscourseArtwork(
                imageUrl = chap.imageUrl ?: state.currentEpisode?.imageUrl,
                sourceType = state.currentEpisode?.sourceType ?: ContentSource.YOUTUBE_VIDEO,
                fallbackTitle = chap.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 6,
              )
              if (isCurrentChapter) {
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .background(OshoColors.CanvasObsidian.copy(alpha = 0.56f)),
                  contentAlignment = Alignment.Center,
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
                lineHeight = 19.sp,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = chapterMeta,
                color =
                  if (isCurrentChapter) OshoColors.AccentGlow.copy(alpha = 0.85f)
                  else OshoColors.TextSecondary,
                fontSize = 12.sp,
                style = OshoTypography.tabular,
                maxLines = 1,
              )
            }
            Icon(
              imageVector =
                if (isCurrentChapter && state.isPlaying) Icons.Default.GraphicEq
                else Icons.Default.PlayArrow,
              contentDescription = "Jump to chapter",
              tint = if (isCurrentChapter) OshoColors.AccentGlow else OshoColors.TextTertiary,
              modifier = Modifier.size(18.dp),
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
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxHeight().clickable(onClick = onClick).padding(horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Text(
      text = label,
      color = if (active) Color.White else OshoColors.TextSecondary,
      fontSize = 12.sp,
      fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
      style = OshoTypography.tabular,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
    )
    if (active) {
      Spacer(modifier = Modifier.height(3.dp))
      Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(Color.White))
    }
  }
}

@Composable
private fun NowPlayingSleepButton(
  playbackTicks: StateFlow<PlaybackTickState>,
  sleepAtEndOfEpisode: Boolean,
  shakeExtendArmed: Boolean,
  onClick: () -> Unit,
) {
  val ticks by playbackTicks.collectAsStateWithLifecycle()
  val rem = ticks.sleepTimerRemainingMs
  val sleepActive = rem != null || sleepAtEndOfEpisode || shakeExtendArmed
  Box(
    modifier =
      Modifier.sizeIn(minWidth = 48.dp, minHeight = 40.dp)
        .clip(CircleShape)
        .background(if (sleepActive) OshoColors.AccentGlowSoft else Color.Transparent)
        .then(
          if (sleepActive)
            Modifier.border(0.7.dp, OshoColors.AccentPrimary.copy(alpha = 0.55f), CircleShape)
          else Modifier
        )
        .oshoPressClickable(pressedScale = 0.90f, onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 6.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.Timer,
        contentDescription = "Sleep Timer",
        tint = if (sleepActive) OshoColors.AccentGlow else OshoColors.TextPrimary,
        modifier = Modifier.size(25.dp),
      )
      if (sleepActive) {
        val sleepBadge =
          when {
            rem != null -> formatDuration(rem)
            sleepAtEndOfEpisode -> "End"
            else -> "On"
          }
        Text(
          text = sleepBadge,
          color = OshoColors.AccentGlow,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          style = OshoTypography.tabular,
        )
      }
    }
  }
}

private fun formatFocusSpeed(speed: Float): String {
  val rounded = kotlin.math.round(speed * 100f) / 100f
  return when {
    rounded == rounded.toInt().toFloat() -> "${rounded.toInt()}.0×"
    (rounded * 10f) == (rounded * 10f).toInt().toFloat() ->
      "${String.format(java.util.Locale.US, "%.1f", rounded)}×"
    else -> "${String.format(java.util.Locale.US, "%.2f", rounded)}×"
  }
}

private suspend fun playSoftMeditationChime() {
  kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    runCatching {
      val sampleRate = 44100
      val durationSec = 2.6
      val numSamples = (sampleRate * durationSec).toInt()
      val pcm = ShortArray(numSamples)
      // Warm Tibetan singing-bowl harmonic profile (fundamental + gentle partials)
      val freqs = doubleArrayOf(396.0, 792.4, 1189.2, 1584.0)
      val amps = doubleArrayOf(0.55, 0.24, 0.13, 0.06)
      val decays = doubleArrayOf(1.45, 2.30, 3.30, 4.40)
      val attackSamples = (sampleRate * 0.022).toInt().coerceAtLeast(1)

      for (i in 0 until numSamples) {
        val t = i.toDouble() / sampleRate
        val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
        var sample = 0.0
        for (h in freqs.indices) {
          sample +=
            amps[h] *
              kotlin.math.exp(-t * decays[h]) *
              kotlin.math.sin(2.0 * kotlin.math.PI * freqs[h] * t)
        }
        val gentleTail = if (i > numSamples - 2205) (numSamples - i) / 2205.0 else 1.0
        val value = (sample * attack * gentleTail * 0.28 * Short.MAX_VALUE)
        pcm[i] = value.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
      }

      val track =
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(sampleRate)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(pcm.size * 2)
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()
      try {
        track.write(pcm, 0, pcm.size)
        track.play()
        kotlinx.coroutines.delay((durationSec * 1000).toLong() + 180L)
      } finally {
        runCatching { track.stop() }
        runCatching { track.release() }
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
  onSeek: (Long) -> Unit = {},
  onChangeSpeed: (Float) -> Unit = {},
  onSetSleepMinutes: (Int?) -> Unit = {},
  onSetSleepEndOfChapter: () -> Unit = {},
  onSetSleepEndOfEpisode: (Boolean) -> Unit = {},
  onToggleSkipSilence: () -> Unit = {},
  onPrevious: () -> Unit = {},
  onNext: () -> Unit = {},
  transcript: SyncedTranscript? = null,
  playbackTicks: StateFlow<PlaybackTickState> = remember { MutableStateFlow(PlaybackTickState()) },
) {
  val ep = state.currentEpisode ?: return
  val colors = CadenceTheme.colors
  val typography = CadenceTheme.typography
  val reducedMotion = LocalReducedMotion.current
  val haptics = LocalHapticFeedback.current
  val view = LocalView.current
  val lifecycleState by
    androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
  val isResumed = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
  val config = LocalConfiguration.current
  val isCompactHeight = config.screenHeightDp < 700
  val ringSize = if (isCompactHeight) 204.dp else 242.dp

  val ticks by playbackTicks.collectAsStateWithLifecycle()
  val livePos = if (ticks.positionMs > 0L) ticks.positionMs else state.positionMs
  val liveDur =
    (if (ticks.durationMs > 0L) ticks.durationMs else state.durationMs).coerceAtLeast(1L)

  // Focus Mode local preferences/state
  var bellIntervalMin by remember { mutableIntStateOf(0) }
  var keepScreenAwake by remember { mutableStateOf(true) }
  var autoDimEnabled by remember { mutableStateOf(true) }
  var showCaptionLine by remember { mutableStateOf(true) }
  var isLocked by remember { mutableStateOf(false) }
  var showOptionsSheet by remember { mutableStateOf(false) }
  var showSpeedSheet by remember { mutableStateOf(false) }
  var showSleepSheet by remember { mutableStateOf(false) }

  // Interaction & idle auto-dim state
  var lastTouchTick by remember { mutableIntStateOf(0) }
  var isDimmed by remember { mutableStateOf(false) }
  var markedPosMs by remember { mutableStateOf<Long?>(null) }

  // Ring drag-to-seek state
  var isScrubbingRing by remember { mutableStateOf(false) }
  var scrubPreviewMs by remember { mutableLongStateOf(0L) }
  val displayPos = if (isScrubbingRing) scrubPreviewMs else livePos
  val remaining = (liveDur - displayPos).coerceAtLeast(0L)
  val progress = (displayPos.toFloat() / liveDur).coerceIn(0f, 1f)

  // Tap-lock hold-to-unlock state
  val unlockProgress = remember { Animatable(0f) }
  var lockHintPulse by remember { mutableIntStateOf(0) }

  // Keep screen awake safely restored on exit
  DisposableEffect(view, keepScreenAwake) {
    val previous = view.keepScreenOn
    view.keepScreenOn = keepScreenAwake
    onDispose { view.keepScreenOn = previous }
  }

  // Idle auto-dim timer (OLED care)
  LaunchedEffect(autoDimEnabled, state.isPlaying, lastTouchTick, showOptionsSheet, showSpeedSheet, showSleepSheet, isScrubbingRing) {
    isDimmed = false
    if (
      autoDimEnabled &&
        state.isPlaying &&
        !showOptionsSheet &&
        !showSpeedSheet &&
        !showSleepSheet &&
        !isScrubbingRing
    ) {
      kotlinx.coroutines.delay(20_000L)
      isDimmed = true
    }
  }

  // Reset bookmark confirmation badge after 1.8s
  LaunchedEffect(markedPosMs) {
    if (markedPosMs != null) {
      kotlinx.coroutines.delay(1_800L)
      markedPosMs = null
    }
  }

  // Subtle ambient halo tinted from current episode artwork (fallback BlueAccent)
  val artworkColors = rememberDynamicArtworkColors(ep.imageUrl)
  val rawAmbient = artworkColors.firstOrNull() ?: colors.accent
  val ambientAccent = remember(rawAmbient, colors.accent) { lerp(rawAmbient, colors.accent, 0.42f) }

  val haloAlpha =
    if (state.isPlaying && !reducedMotion && isResumed) {
      val breatheTransition = rememberInfiniteTransition(label = "focus_breathe")
      val animAlpha by
        breatheTransition.animateFloat(
          initialValue = 0.08f,
          targetValue = 0.16f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(3200, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "focus_halo_alpha",
        )
      animAlpha
    } else {
      0.09f
    }

  // Gentle ±4dp OLED pixel drift while dimmed & playing
  val driftTransition = rememberInfiniteTransition(label = "focus_oled_drift")
  val driftPhase by
    driftTransition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * kotlin.math.PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(42_000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "focus_drift_phase",
    )
  val driftX = if (autoDimEnabled && isDimmed && !reducedMotion) (kotlin.math.sin(driftPhase) * 4f) else 0f
  val driftY = if (autoDimEnabled && isDimmed && !reducedMotion) (kotlin.math.cos(driftPhase * 0.7f) * 3f) else 0f

  val chromeAlpha by
    animateFloatAsState(
      targetValue = if (isDimmed) 0.34f else 1f,
      animationSpec = tween(durationMillis = if (reducedMotion) 0 else 700, easing = CadenceMotion.CrispEase),
      label = "focus_dim_alpha",
    )
  val ringAlpha by
    animateFloatAsState(
      targetValue = if (isDimmed) 0.58f else 1f,
      animationSpec = tween(durationMillis = if (reducedMotion) 0 else 700, easing = CadenceMotion.CrispEase),
      label = "focus_ring_dim_alpha",
    )

  // Soft Tibetan singing-bowl interval chime (zero harsh ToneGenerator beep)
  LaunchedEffect(bellIntervalMin, state.isPlaying) {
    if (bellIntervalMin > 0 && state.isPlaying) {
      while (true) {
        kotlinx.coroutines.delay(bellIntervalMin * 60_000L)
        playSoftMeditationChime()
      }
    }
  }

  // Chapter & optional live caption resolution
  val currentChapter =
    remember(state.chapters, displayPos) {
      if (state.chapters.isEmpty()) null
      else state.chapters.lastOrNull { it.startPositionMs <= displayPos + 500L } ?: state.chapters.first()
    }
  val activeCaptionLine =
    remember(transcript, ep.slug, displayPos, showCaptionLine) {
      if (!showCaptionLine) null
      else {
        val matching = transcript?.takeIf { it.episodeSlug == ep.slug && it.lines.isNotEmpty() }
        matching?.lines?.lastOrNull { it.startMs <= displayPos + 250L && it.endMs >= displayPos - 400L }?.text?.trim()
          ?.takeIf { it.isNotEmpty() }
      }
    }

  val sleepRem = ticks.sleepTimerRemainingMs
  val hasSleepTimer = sleepRem != null || state.sleepAtEndOfChapter || state.sleepAtEndOfEpisode
  val sleepLabel =
    when {
      sleepRem != null -> formatDuration(sleepRem)
      state.sleepAtEndOfChapter -> "End Ch"
      state.sleepAtEndOfEpisode -> "End Ep"
      else -> "Sleep"
    }

  val focusDragY = remember { Animatable(0f) }
  val focusScope = rememberCoroutineScope()
  val focusDensity = LocalDensity.current
  val focusDismissPx = with(focusDensity) { 130.dp.toPx() }
  val focusDragDenomPx = (focusDismissPx * 2f).coerceAtLeast(1f)

  val playInteraction = remember { MutableInteractionSource() }
  val playPressed by playInteraction.collectIsPressedAsState()
  val playScale by
    animateFloatAsState(
      targetValue = if (!reducedMotion && playPressed) 0.96f else 1f,
      animationSpec =
        tween(
          durationMillis = if (reducedMotion) 0 else CadenceTheme.motion.pressMs,
          easing = CadenceMotion.CrispEase,
        ),
      label = "focus_play_scale",
    )

  fun wake() {
    lastTouchTick++
  }

  fun handlePrevChapterOrEpisode() {
    wake()
    if (state.chapters.isNotEmpty()) {
      val idx = state.chapters.indexOfLast { it.startPositionMs <= livePos + 500L }
      if (idx >= 0) {
        val currentChap = state.chapters[idx]
        when {
          livePos - currentChap.startPositionMs > 4_000L -> onSeek(currentChap.startPositionMs)
          idx > 0 -> onSeek(state.chapters[idx - 1].startPositionMs)
          else -> onPrevious()
        }
        return
      }
    }
    onPrevious()
  }

  fun handleNextChapterOrEpisode() {
    wake()
    if (state.chapters.isNotEmpty()) {
      val nextChap = state.chapters.firstOrNull { it.startPositionMs > livePos + 1_500L }
      if (nextChap != null) {
        onSeek(nextChap.startPositionMs)
        return
      }
    }
    onNext()
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .graphicsLayer {
          if (!reducedMotion) {
            val rawY = focusDragY.value
            val fdp = (rawY / focusDragDenomPx).coerceIn(0f, 1f)
            translationY = rawY
            alpha = 1f - (fdp * 0.22f)
          }
        }
        .background(colors.canvas)
        .pointerInput(reducedMotion, isLocked) {
          if (!isLocked) {
            detectVerticalDragGestures(
              onVerticalDrag = { _, dragAmount ->
                wake()
                focusScope.launch {
                  focusDragY.snapTo((focusDragY.value + dragAmount).coerceAtLeast(0f))
                }
              },
              onDragEnd = {
                focusScope.launch {
                  if (focusDragY.value >= focusDismissPx) {
                    onExitFocus()
                  } else {
                    focusDragY.animateTo(0f, if (reducedMotion) tween(0) else OshoMotion.DetentSpring)
                  }
                }
              },
              onDragCancel = { focusScope.launch { focusDragY.snapTo(0f) } },
            )
          }
        }
        .pointerInput(isLocked) {
          detectTapGestures(
            onTap = {
              if (isLocked) {
                lockHintPulse++
              } else {
                wake()
              }
            }
          )
        }
  ) {
    // Subtle Quiet Premium Obsidian vertical wash tinted with episode artwork
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(
                lerp(colors.canvas, ambientAccent, 0.14f),
                colors.canvas,
                colors.canvas,
              )
            )
          )
    )

    // Delicate ambient breathing halo behind the centerpiece ring
    if (state.isPlaying && !reducedMotion && isResumed) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shaderTimeState =
          rememberInfiniteTransition(label = "agsl_time")
            .animateFloat(
              initialValue = 0f,
              targetValue = 6.283185f,
              animationSpec =
                infiniteRepeatable(
                  animation = tween(12_000, easing = LinearEasing),
                  repeatMode = RepeatMode.Restart,
                ),
              label = "shader_t",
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
                    float2 p = uv - float2(0.5, 0.45);
                    float d = length(p);
                    float wave = 0.5 + 0.5 * sin(uTime + p.x * 2.8 + p.y * 2.2);
                    float glow = exp(-d * 3.6) * (0.14 + 0.10 * wave);
                    return half4(uColor * glow, glow);
                }
                """
                  .trimIndent()
              )
            }
            .getOrNull()
        }
        val fluidBrush = remember(fluidShader) { fluidShader?.let(::ShaderBrush) }
        if (fluidShader != null && fluidBrush != null) {
          Box(
            modifier =
              Modifier.fillMaxSize().graphicsLayer { alpha = ringAlpha }.drawBehind {
                fluidShader.setFloatUniform(
                  "uRes",
                  size.width.coerceAtLeast(1f),
                  size.height.coerceAtLeast(1f),
                )
                fluidShader.setFloatUniform("uTime", shaderTimeState.value)
                fluidShader.setFloatUniform(
                  "uColor",
                  ambientAccent.red,
                  ambientAccent.green,
                  ambientAccent.blue,
                )
                drawRect(brush = fluidBrush)
              }
          )
        }
      } else {
        Box(
          modifier =
            Modifier.align(Alignment.Center)
              .size(340.dp)
              .graphicsLayer { alpha = ringAlpha }
              .background(
                Brush.radialGradient(
                  listOf(ambientAccent.copy(alpha = haloAlpha), Color.Transparent)
                )
              )
        )
      }
    }

    // Centered bounded column (feels calm on both phone and landscape tablet)
    Box(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding(),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier =
          Modifier.fillMaxHeight()
            .fillMaxWidth()
            .widthIn(max = 540.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .graphicsLayer {
              translationX = with(focusDensity) { driftX.dp.toPx() }
              translationY = with(focusDensity) { driftY.dp.toPx() }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        // Ultra-clean top bar: Status | Lock • Options • Exit
        Row(
          modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = chromeAlpha },
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier.size(7.dp)
                  .clip(CircleShape)
                  .background(
                    if (state.isPlaying) colors.accent else colors.textMuted
                  )
            )
            Text(
              text = "FOCUS MODE",
              color = colors.textPrimary.copy(alpha = 0.88f),
              style = typography.microLabel,
              letterSpacing = 1.4.sp,
            )
            if (bellIntervalMin > 0) {
              Surface(
                color = colors.accentMuted.copy(alpha = 0.7f),
                shape = CircleShape,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.NotificationsNone,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(11.dp),
                  )
                  Text(
                    text = "${bellIntervalMin}m",
                    color = colors.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = typography.numeric,
                  )
                }
              }
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = {
                wake()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                isLocked = true
              },
              enabled = !isLocked,
              modifier = Modifier.size(44.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Lock controls",
                tint = colors.textSecondary,
                modifier = Modifier.size(19.dp),
              )
            }
            IconButton(
              onClick = {
                wake()
                showOptionsSheet = true
              },
              enabled = !isLocked,
              modifier = Modifier.size(44.dp),
            ) {
              Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Focus options",
                tint = colors.textSecondary,
                modifier = Modifier.size(21.dp),
              )
            }
            Row(
              modifier =
                Modifier.defaultMinSize(minHeight = 44.dp)
                  .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = "Exit focus mode"
                  }
                  .clip(RoundedCornerShape(10.dp))
                  .clickable(enabled = !isLocked) { onExitFocus() }
                  .padding(horizontal = 10.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(20.dp),
              )
              Text(
                "Exit",
                color = colors.textPrimary,
                style = typography.tabLabel,
              )
            }
          }
        }

        // Centerpiece: Creator + Title + Single Interactive Progress Ring + Chapter + Optional Live Caption
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        ) {
          Text(
            text = ep.seriesTitle.ifBlank { "Cadence" },
            color = colors.textSecondary,
            style = typography.metadata,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer { alpha = chromeAlpha },
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = ep.title,
            color = colors.textPrimary,
            style = typography.playerTitle,
            fontSize = if (isCompactHeight) 20.sp else 23.sp,
            lineHeight = if (isCompactHeight) 26.sp else 29.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer { alpha = chromeAlpha.coerceAtLeast(0.45f) },
          )
          Spacer(modifier = Modifier.height(if (isCompactHeight) 22.dp else 30.dp))

          // Interactive circular progress ring (drag anywhere along the ring to seek)
          Box(
            modifier =
              Modifier.size(ringSize)
                .graphicsLayer { alpha = ringAlpha }
                .semantics {
                  contentDescription = "Playback progress ${formatDuration(displayPos)} of ${formatDuration(liveDur)}"
                  progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                }
                .pointerInput(liveDur, isLocked) {
                  if (isLocked || liveDur <= 1L) return@pointerInput
                  fun positionToMs(offset: Offset): Long {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val dx = offset.x - cx
                    val dy = offset.y - cy
                    var angle = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())) + 90.0
                    if (angle < 0.0) angle += 360.0
                    val frac = (angle / 360.0).toFloat().coerceIn(0f, 1f)
                    return (frac * liveDur).toLong().coerceIn(0L, liveDur)
                  }
                  detectDragGestures(
                    onDragStart = { start ->
                      val cx = size.width / 2f
                      val cy = size.height / 2f
                      val r = kotlin.math.hypot(start.x - cx, start.y - cy)
                      val maxR = size.width / 2f
                      if (r >= maxR * 0.48f) {
                        wake()
                        isScrubbingRing = true
                        scrubPreviewMs = positionToMs(start)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      }
                    },
                    onDrag = { change, _ ->
                      if (isScrubbingRing) {
                        change.consume()
                        wake()
                        scrubPreviewMs = positionToMs(change.position)
                      }
                    },
                    onDragEnd = {
                      if (isScrubbingRing) {
                        isScrubbingRing = false
                        onSeek(scrubPreviewMs)
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      }
                    },
                    onDragCancel = { isScrubbingRing = false },
                  )
                },
            contentAlignment = Alignment.Center,
          ) {
            val trackColor = colors.borderSubtle.copy(alpha = 0.22f)
            val arcStart = colors.accent
            val arcEnd = colors.textPrimary
            val innerFill = colors.surface1.copy(alpha = 0.52f)
            val strokePx = with(focusDensity) { (if (isScrubbingRing) 6.dp else 4.5.dp).toPx() }
            val thumbRadiusPx = with(focusDensity) { (if (isScrubbingRing) 8.5.dp else 6.dp).toPx() }

            Canvas(modifier = Modifier.fillMaxSize()) {
              val pad = with(focusDensity) { 12.dp.toPx() }
              val diameter = size.minDimension - pad * 2f
              val radius = diameter / 2f
              val center = Offset(size.width / 2f, size.height / 2f)
              val topLeft = Offset(center.x - radius, center.y - radius)
              val arcSize = androidx.compose.ui.geometry.Size(diameter, diameter)

              // Soft dark glass disc inside ring
              drawCircle(
                color = innerFill,
                radius = radius - strokePx * 1.9f,
                center = center,
              )
              // Hairline track circle
              drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
              )
              // Progress arc
              val sweep = (progress * 360f).coerceIn(0f, 360f)
              if (sweep > 0.4f) {
                drawArc(
                  brush = Brush.sweepGradient(
                    0f to arcStart,
                    0.55f to lerp(arcStart, arcEnd, 0.45f),
                    1f to arcStart,
                  ),
                  startAngle = -90f,
                  sweepAngle = sweep,
                  useCenter = false,
                  topLeft = topLeft,
                  size = arcSize,
                  style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
              }
              // Subtle scrubber thumb dot at tip of arc
              val angleRad = Math.toRadians((sweep - 90f).toDouble())
              val tip = Offset(
                center.x + (radius * kotlin.math.cos(angleRad)).toFloat(),
                center.y + (radius * kotlin.math.sin(angleRad)).toFloat(),
              )
              drawCircle(
                color = arcStart.copy(alpha = if (isScrubbingRing) 0.45f else 0.25f),
                radius = thumbRadiusPx * 1.9f,
                center = tip,
              )
              drawCircle(
                color = arcEnd,
                radius = thumbRadiusPx,
                center = tip,
              )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = formatDuration(displayPos),
                color = colors.textPrimary,
                fontSize = if (isCompactHeight) 34.sp else 40.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
                style = typography.numeric,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "-${formatDuration(remaining)} left",
                color = colors.textSecondary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                style = typography.numeric,
              )
              val statusCue =
                when {
                  isScrubbingRing -> "Release to seek"
                  state.isBuffering -> "Buffering…"
                  isLocked -> "Locked"
                  !state.isPlaying -> "Paused"
                  else -> null
                }
              if (statusCue != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = statusCue,
                  color = if (isScrubbingRing || state.isBuffering) colors.accent else colors.textMuted,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  letterSpacing = 0.4.sp,
                )
              }
            }
          }

          // Chapter name (auto-hides if episode has no chapters)
          if (currentChapter != null) {
            Spacer(modifier = Modifier.height(18.dp))
            Text(
              text = currentChapter.title,
              color = colors.textSecondary,
              style = typography.tabLabel,
              textAlign = TextAlign.Center,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 16.dp).graphicsLayer { alpha = chromeAlpha },
            )
          }

          // Optional single live-caption line (auto-hides if empty or toggled off)
          AnimatedVisibility(
            visible = activeCaptionLine != null,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(180)),
          ) {
            Box(
              modifier =
                Modifier.padding(top = 12.dp, start = 14.dp, end = 14.dp)
                  .heightIn(min = 38.dp)
                  .graphicsLayer { alpha = chromeAlpha },
              contentAlignment = Alignment.Center,
            ) {
              AnimatedContent(
                targetState = activeCaptionLine.orEmpty(),
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "focus_caption_line",
              ) { line ->
                Text(
                  text = line,
                  color = colors.textPrimary.copy(alpha = 0.86f),
                  style = typography.captionLive,
                  textAlign = TextAlign.Center,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        // Bottom cluster: 5-button transport row + sleek 3-pill strip
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(22.dp),
          modifier =
            Modifier.fillMaxWidth()
              .padding(bottom = 8.dp)
              .graphicsLayer { alpha = if (isLocked) 0.16f else chromeAlpha },
        ) {
          // Balanced 5-button transport row
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = { handlePrevChapterOrEpisode() },
              enabled = !isLocked,
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = if (state.chapters.isNotEmpty()) "Previous chapter" else "Previous",
                tint = colors.textSecondary,
                modifier = Modifier.size(28.dp),
              )
            }

            Box(
              modifier =
                Modifier.size(54.dp)
                  .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = "Rewind ${state.skipBackSec} seconds"
                  }
                  .clip(CircleShape)
                  .clickable(enabled = !isLocked) {
                    wake()
                    onSkipBack()
                  },
              contentAlignment = Alignment.Center,
            ) {
              OshoSkipIcon(
                isForward = false,
                seconds = state.skipBackSec,
                tint = colors.textPrimary.copy(alpha = 0.92f),
                size = 34.dp,
              )
            }

            Box(
              modifier =
                Modifier.size(68.dp)
                  .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                  }
                  .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription =
                      when {
                        state.isBuffering -> "Buffering ${ep.title}"
                        state.isPlaying -> "Pause ${ep.title}"
                        else -> "Play ${ep.title}"
                      }
                  }
                  .clip(CircleShape)
                  .background(colors.primaryCta)
                  .clickable(
                    enabled = !isLocked,
                    interactionSource = playInteraction,
                    indication = null,
                  ) {
                    wake()
                    onTogglePlay()
                  },
              contentAlignment = Alignment.Center,
            ) {
              OshoPlayPauseMorphIcon(
                isPlaying = state.isPlaying,
                color = colors.onPrimaryCta,
                size = 34.dp,
              )
            }

            Box(
              modifier =
                Modifier.size(54.dp)
                  .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = "Forward ${state.skipForwardSec} seconds"
                  }
                  .clip(CircleShape)
                  .clickable(enabled = !isLocked) {
                    wake()
                    onSkipForward()
                  },
              contentAlignment = Alignment.Center,
            ) {
              OshoSkipIcon(
                isForward = true,
                seconds = state.skipForwardSec,
                tint = colors.textPrimary.copy(alpha = 0.92f),
                size = 34.dp,
              )
            }

            IconButton(
              onClick = { handleNextChapterOrEpisode() },
              enabled = !isLocked,
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = if (state.chapters.isNotEmpty()) "Next chapter" else "Next",
                tint = colors.textSecondary,
                modifier = Modifier.size(28.dp),
              )
            }
          }

          // Sleek 3-pill utility strip: Mark • time | Speed | Sleep
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val isMarked = markedPosMs != null
            Surface(
              color = if (isMarked) colors.accentMuted else colors.pillFill,
              shape = CircleShape,
              border =
                androidx.compose.foundation.BorderStroke(
                  0.75.dp,
                  if (isMarked) colors.accent.copy(alpha = 0.45f) else colors.borderSubtle,
                ),
              modifier =
                Modifier.clip(CircleShape).clickable(enabled = !isLocked) {
                  wake()
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  markedPosMs = livePos
                  onQuickBookmark()
                },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = if (isMarked) Icons.Default.Check else Icons.Outlined.BookmarkAdd,
                  contentDescription = null,
                  tint = colors.accent,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text =
                    if (isMarked) "Marked • ${formatDuration(markedPosMs ?: livePos)}"
                    else "Mark • ${formatDuration(livePos)}",
                  color = if (isMarked) colors.accent else colors.textPrimary,
                  style = typography.chipLabel,
                  maxLines = 1,
                )
              }
            }

            val isCustomSpeed = kotlin.math.abs(state.playbackSpeed - 1.0f) > 0.01f
            Surface(
              color = if (isCustomSpeed) colors.accentMuted else colors.pillFill,
              shape = CircleShape,
              border =
                androidx.compose.foundation.BorderStroke(
                  0.75.dp,
                  if (isCustomSpeed) colors.accent.copy(alpha = 0.45f) else colors.borderSubtle,
                ),
              modifier =
                Modifier.clip(CircleShape).clickable(enabled = !isLocked) {
                  wake()
                  showSpeedSheet = true
                },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = formatFocusSpeed(state.playbackSpeed),
                  color = if (isCustomSpeed) colors.accent else colors.textPrimary,
                  style = typography.chipLabel,
                  maxLines = 1,
                )
              }
            }

            Surface(
              color = if (hasSleepTimer) colors.accentMuted else colors.pillFill,
              shape = CircleShape,
              border =
                androidx.compose.foundation.BorderStroke(
                  0.75.dp,
                  if (hasSleepTimer) colors.accent.copy(alpha = 0.45f) else colors.borderSubtle,
                ),
              modifier =
                Modifier.clip(CircleShape).clickable(enabled = !isLocked) {
                  wake()
                  showSleepSheet = true
                },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Timer,
                  contentDescription = null,
                  tint = if (hasSleepTimer) colors.accent else colors.textSecondary,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = sleepLabel,
                  color = if (hasSleepTimer) colors.accent else colors.textPrimary,
                  style = typography.chipLabel,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }

      // Tap-lock overlay: absorbs accidental touches, shows "Hold to unlock" pill
      if (isLocked) {
        val hintFlash by
          animateFloatAsState(
            targetValue = if (lockHintPulse % 2 == 1) 1f else 0.92f,
            animationSpec = tween(220),
            label = "lock_hint_flash",
          )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .pointerInput(Unit) {
                detectTapGestures(onTap = { lockHintPulse++ })
              },
          contentAlignment = Alignment.BottomCenter,
        ) {
          Box(
            modifier =
              Modifier.navigationBarsPadding()
                .padding(bottom = 32.dp)
                .graphicsLayer { alpha = hintFlash }
                .clip(CircleShape)
                .background(colors.surfaceGlassTop)
                .border(0.75.dp, colors.borderSubtle, CircleShape)
                .pointerInput(Unit) {
                  detectTapGestures(
                    onPress = {
                      val job =
                        focusScope.launch {
                          unlockProgress.animateTo(
                            1f,
                            animationSpec = tween(750, easing = LinearEasing),
                          )
                          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                          isLocked = false
                          unlockProgress.snapTo(0f)
                          wake()
                        }
                      tryAwaitRelease()
                      if (job.isActive) {
                        job.cancel()
                        focusScope.launch { unlockProgress.animateTo(0f, tween(160)) }
                      }
                    }
                  )
                },
            contentAlignment = Alignment.Center,
          ) {
            // Smooth horizontal hold-progress fill
            Box(
              modifier =
                Modifier.matchParentSize()
                  .clip(CircleShape)
                  .drawBehind {
                    drawRect(
                      color = colors.accent.copy(alpha = 0.28f),
                      size = androidx.compose.ui.geometry.Size(
                        size.width * unlockProgress.value,
                        size.height,
                      ),
                    )
                  }
            )
            Row(
              modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Hold to unlock",
                color = colors.textPrimary,
                style = typography.buttonLabel,
                fontSize = 13.sp,
              )
            }
          }
        }
      }
    }
  }

  // Focus Options Sheet (Meditation Chime, Keep Awake, Auto-Dim, Skip Silence, Live Caption)
  if (showOptionsSheet) {
    OshoBottomSheet(
      title = "Focus Options",
      subtitle = "Tailor your listening space",
      onDismiss = {
        showOptionsSheet = false
        wake()
      },
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Soft Tibetan bowl interval chime
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Interval chime",
              color = colors.textPrimary,
              style = typography.mediaTitle,
            )
            Text(
              text = "Preview",
              color = colors.accent,
              style = typography.chipLabel,
              modifier =
                Modifier.clip(RoundedCornerShape(8.dp))
                  .clickable {
                    focusScope.launch { playSoftMeditationChime() }
                  }
                  .padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(0, 5, 10, 15, 30).forEach { mins ->
              val selected = bellIntervalMin == mins
              Surface(
                color = if (selected) colors.accentMuted else colors.surface2,
                shape = CircleShape,
                border =
                  androidx.compose.foundation.BorderStroke(
                    0.75.dp,
                    if (selected) colors.accent.copy(alpha = 0.5f) else colors.borderSubtle,
                  ),
                modifier =
                  Modifier.weight(1f).clip(CircleShape).clickable {
                    bellIntervalMin = mins
                    if (mins > 0) focusScope.launch { playSoftMeditationChime() }
                  },
              ) {
                Box(
                  modifier = Modifier.padding(vertical = 10.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = if (mins == 0) "Off" else "${mins}m",
                    color = if (selected) colors.accent else colors.textPrimary,
                    style = typography.chipLabel,
                  )
                }
              }
            }
          }
        }

        HorizontalDivider(color = colors.divider)

        FocusOptionToggleRow(
          title = "Keep screen awake",
          subtitle = "Prevent the display from locking during Focus Mode",
          checked = keepScreenAwake,
          onCheckedChange = { keepScreenAwake = it },
        )
        FocusOptionToggleRow(
          title = "Auto-dim (OLED care)",
          subtitle = "Softly dim controls and drift gently after 20s idle",
          checked = autoDimEnabled,
          onCheckedChange = { autoDimEnabled = it },
        )
        FocusOptionToggleRow(
          title = "Skip silence",
          subtitle = "Tighten long pauses for smoother spoken flow",
          checked = state.skipSilenceEnabled,
          onCheckedChange = { onToggleSkipSilence() },
        )
        FocusOptionToggleRow(
          title = "Live caption line",
          subtitle = "Show the current spoken line when captions are loaded",
          checked = showCaptionLine,
          onCheckedChange = { showCaptionLine = it },
        )
      }
    }
  }

  // Speed Picker Sheet
  if (showSpeedSheet) {
    OshoBottomSheet(
      title = "Playback speed",
      onDismiss = {
        showSpeedSheet = false
        wake()
      },
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { speed ->
          val selected = kotlin.math.abs(state.playbackSpeed - speed) < 0.02f
          OshoSheetOptionRow(
            label = formatFocusSpeed(speed),
            isSelected = selected,
            onClick = {
              onChangeSpeed(speed)
              showSpeedSheet = false
              wake()
            },
          )
        }
      }
    }
  }

  // Sleep Timer Sheet
  if (showSleepSheet) {
    OshoBottomSheet(
      title = "Sleep timer",
      onDismiss = {
        showSleepSheet = false
        wake()
      },
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        OshoSheetOptionRow(
          label = "Off",
          isSelected = !hasSleepTimer,
          onClick = {
            onSetSleepMinutes(null)
            showSleepSheet = false
            wake()
          },
        )
        listOf(15, 30, 45, 60).forEach { mins ->
          OshoSheetOptionRow(
            label = "$mins minutes",
            isSelected = false,
            onClick = {
              onSetSleepMinutes(mins)
              showSleepSheet = false
              wake()
            },
          )
        }
        if (state.chapters.size >= 2) {
          OshoSheetOptionRow(
            label = "End of chapter",
            isSelected = state.sleepAtEndOfChapter,
            onClick = {
              onSetSleepEndOfChapter()
              showSleepSheet = false
              wake()
            },
          )
        }
        OshoSheetOptionRow(
          label = "End of episode",
          isSelected = state.sleepAtEndOfEpisode,
          onClick = {
            onSetSleepEndOfEpisode(true)
            showSleepSheet = false
            wake()
          },
        )
      }
    }
  }
}

@Composable
private fun FocusOptionToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  val colors = CadenceTheme.colors
  val typography = CadenceTheme.typography
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable { onCheckedChange(!checked) }
        .padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(text = title, color = colors.textPrimary, style = typography.mediaTitle)
      Spacer(modifier = Modifier.height(2.dp))
      Text(text = subtitle, color = colors.textSecondary, style = typography.metadata)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = colors.onPrimaryCta,
          checkedTrackColor = colors.accent,
          uncheckedThumbColor = colors.textSecondary,
          uncheckedTrackColor = colors.surface2,
          uncheckedBorderColor = colors.borderSubtle,
        ),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlacierModalSheet(
  title: String,
  onDismiss: () -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) {
  OshoBottomSheet(title = title, onDismiss = onDismiss, content = content)
}

@Composable
private fun GlacierModalRow(
  label: String,
  isSelected: Boolean,
  accentText: Boolean = false,
  onClick: () -> Unit,
) {
  OshoSheetOptionRow(
    label = label,
    isSelected = isSelected,
    destructive = accentText,
    onClick = onClick,
  )
}

@Composable
private fun TopModeSegment(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val segBg by
    animateColorAsState(
      targetValue = if (selected) OshoColors.SurfaceElevatedL2 else Color.Transparent,
      animationSpec = tween(220, easing = OshoMotion.CrispEase),
      label = "seg_bg",
    )
  val segTextColor by
    animateColorAsState(
      targetValue = if (selected) OshoColors.TextPrimary else OshoColors.TextSecondary,
      animationSpec = tween(200),
      label = "seg_txt",
    )
  Row(
    modifier =
      Modifier.fillMaxHeight()
        .clip(CircleShape)
        .background(segBg)
        .then(
          if (selected) Modifier.border(0.6.dp, OshoColors.DividerHairline, CircleShape)
          else Modifier
        )
        .oshoPressClickable(pressedScale = 0.94f) { onClick() }
        .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = segTextColor,
      modifier = Modifier.size(14.dp),
    )
    Text(
      text = label,
      color = segTextColor,
      fontSize = 12.5.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
    )
  }
}

@Composable
private fun PlayerUtilityPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  isActive: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bgColor by
    animateColorAsState(
      targetValue = if (isActive) OshoColors.AccentGlowSoft else OshoColors.SurfaceCardL1,
      animationSpec = tween(180),
      label = "pill_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue =
        if (isActive) OshoColors.AccentPrimary.copy(alpha = 0.65f)
        else OshoColors.DividerHairline.copy(alpha = 0.72f),
      animationSpec = tween(180),
      label = "pill_border",
    )
  val iconTint by
    animateColorAsState(
      targetValue = if (isActive) GlacierSky else GlacierWhite,
      animationSpec = tween(180),
      label = "pill_icon",
    )
  val textColor by
    animateColorAsState(
      targetValue = if (isActive) GlacierWhite else GlacierIce,
      animationSpec = tween(180),
      label = "pill_text",
    )
  val shape = RoundedCornerShape(14.dp)

  Row(
    modifier =
      modifier
        .height(44.dp)
        .clip(shape)
        .background(bgColor)
        .border(width = if (isActive) 1.dp else 0.8.dp, color = borderColor, shape = shape)
        .clickable { onClick() }
        .padding(horizontal = 6.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = iconTint,
      modifier = Modifier.size(19.dp),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = label,
      color = textColor,
      fontSize = 11.5.sp,
      fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun MiniPlayerBarPreview() {
  CadenceTheme {
    MiniPlayerBar(
      state =
        PlayerUiState(
          currentEpisode =
            com.oshostream.app.data.model.DiscourseEpisode(
              "sample-discourse-01",
              "sample-series",
              "Sample Discourse",
              "Inner Silence 01",
              1,
              "01:39:34",
              5_974_000L,
              "",
              null,
            ),
          isPlaying = true,
          positionMs = 1_800_000L,
          durationMs = 5_974_000L,
          sleepTimerRemainingMs = 900_000L,
        ),
      onTogglePlay = {},
      onQuickBookmark = {},
      onPrevious = {},
      onNext = {},
      onExpand = {},
    )
  }
}

private fun Modifier.cadenceSlowMarquee(enabled: Boolean): Modifier =
  if (!enabled) this
  else
    basicMarquee(
      iterations = Int.MAX_VALUE,
      initialDelayMillis = 1_600,
      repeatDelayMillis = 2_400,
      spacing = MarqueeSpacing(44.dp),
      velocity = 22.dp,
    )

@Composable
private fun QueueUtilityAction(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tint = if (active) OshoColors.AccentGlow else OshoColors.TextSecondary
  Row(
    modifier =
      modifier
        .defaultMinSize(minHeight = 44.dp)
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = tint,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = label,
      color = tint,
      fontSize = 12.5.sp,
      fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
      maxLines = 1,
    )
  }
}

@Composable
private fun PlayerStageModeSwitch(
  items: List<Pair<String, String>>,
  selectedKey: String,
  onSelect: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (items.isEmpty()) return
  val reducedMotion = LocalReducedMotion.current
  val selectedIdx = items.indexOfFirst { it.first == selectedKey }.coerceAtLeast(0)
  val cellWidth = 68.dp
  val thumbOffset by
    animateDpAsState(
      targetValue = cellWidth * selectedIdx,
      animationSpec =
        if (reducedMotion) tween(0) else spring(dampingRatio = 0.90f, stiffness = 480f),
      label = "stage_mode_thumb",
    )
  Surface(
    color = Color.White.copy(alpha = 0.06f),
    shape = CircleShape,
    modifier = modifier.height(32.dp),
  ) {
    Box(modifier = Modifier.padding(3.dp).width(cellWidth * items.size).fillMaxHeight()) {
      Box(
        modifier =
          Modifier.offset(x = thumbOffset)
            .width(cellWidth)
            .fillMaxHeight()
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
      )
      Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        items.forEach { (key, label) ->
          val isSelected = key == selectedKey
          Box(
            modifier =
              Modifier.width(cellWidth).fillMaxHeight().clip(CircleShape).clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
              ) {
                onSelect(key)
              },
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = label,
              color = if (isSelected) Color.White else OshoColors.TextSecondary,
              fontSize = 12.sp,
              fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SlidingRailSelector(
  labels: List<String>,
  selectedIndex: Int,
  reducedMotion: Boolean,
  onSelect: (Int) -> Unit,
) {
  if (labels.isEmpty()) return
  val clampedIndex = selectedIndex.coerceIn(0, labels.lastIndex)
  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val cellWidth = maxWidth / labels.size
    val thumbOffset by
      animateDpAsState(
        targetValue = cellWidth * clampedIndex,
        animationSpec =
          if (reducedMotion) tween(0) else spring(dampingRatio = 0.88f, stiffness = 460f),
        label = "sliding_rail_thumb",
      )
    Box(
      modifier =
        Modifier.offset(x = thumbOffset)
          .width(cellWidth)
          .height(36.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(CadenceTheme.colors.accent.copy(alpha = 0.16f))
          .border(0.8.dp, CadenceTheme.colors.accent.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
    )
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      labels.forEachIndexed { idx, label ->
        val isSelected = idx == clampedIndex
        Box(
          modifier =
            Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(12.dp)).clickable {
              onSelect(idx)
            },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            color =
              if (isSelected) CadenceTheme.colors.accent else CadenceTheme.colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            style = OshoTypography.tabular,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun UnboxedPlayerUtilityItem(
  icon: androidx.compose.ui.graphics.vector.ImageVector?,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  badgeText: String? = null,
  enabled: Boolean = true,
) {
  val tintColor =
    when {
      !enabled -> OshoColors.TextSecondary.copy(alpha = 0.35f)
      active -> CadenceTheme.colors.accent
      else -> OshoColors.TextSecondary
    }
  Column(
    modifier =
      Modifier.defaultMinSize(minWidth = 54.dp, minHeight = 48.dp)
        .clip(RoundedCornerShape(10.dp))
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = tintColor,
        modifier = Modifier.size(19.dp),
      )
    } else if (badgeText != null) {
      Text(
        text = badgeText,
        color = tintColor,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
      )
    }
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = label,
      color = tintColor,
      fontSize = 10.sp,
      fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
      maxLines = 1,
    )
    Spacer(modifier = Modifier.height(3.dp))
    Box(
      modifier =
        Modifier.size(4.dp)
          .clip(CircleShape)
          .background(if (active && enabled) CadenceTheme.colors.accent else Color.Transparent)
    )
  }
}

@Composable
private fun PortraitVideoStageWithCaptions(
  state: PlayerUiState,
  matchingTranscript: SyncedTranscript?,
  fallbackPositionMs: Long,
  videoSubtitlesEnabled: Boolean,
  subtitleTextSizeSp: Float,
  pipEnabled: Boolean,
  playbackTicks: StateFlow<PlaybackTickState>,
  onTogglePlay: () -> Unit,
  onSkipBack: () -> Unit,
  onSkipForward: () -> Unit,
  onToggleFullscreen: () -> Unit,
  onEnterPip: () -> Unit,
  onOpenQualitySheet: () -> Unit,
  onToggleSubtitles: () -> Unit,
  onOpenVideoSettings: () -> Unit,
  onHoldSpeedActive: (Boolean) -> Unit,
) {
  val captionLine =
    if (videoSubtitlesEnabled && matchingTranscript != null) {
      val liveTicks by playbackTicks.collectAsStateWithLifecycle()
      val pos = if (liveTicks.positionMs > 0L) liveTicks.positionMs else fallbackPositionMs
      remember(pos, matchingTranscript) {
        resolveSingleLineLiveCaption(matchingTranscript.lines, pos, maxChars = 34)
      }
    } else null
  PortraitVideoCardOverlay(
    state = state,
    onTogglePlay = onTogglePlay,
    onSkipBack = onSkipBack,
    onSkipForward = onSkipForward,
    onToggleFullscreen = onToggleFullscreen,
    onEnterPip = onEnterPip,
    onOpenQualitySheet = onOpenQualitySheet,
    cornerRadius = 0.dp,
    subtitlesEnabled = videoSubtitlesEnabled,
    activeCaptionLine = captionLine,
    subtitleTextSizeSp = subtitleTextSizeSp,
    hasTranscript = matchingTranscript != null,
    isPipEligible = pipEnabled,
    playbackTicks = playbackTicks,
    onToggleSubtitles = onToggleSubtitles,
    onOpenVideoSettings = onOpenVideoSettings,
    onHoldSpeedActive = onHoldSpeedActive,
  )
}

@Composable
private fun AudioLiveCaptionPill(
  transcript: SyncedTranscript,
  fallbackPositionMs: Long,
  playbackTicks: StateFlow<PlaybackTickState>,
  subtitleTextSizeSp: Float,
  onClick: () -> Unit,
) {
  val liveTicks by playbackTicks.collectAsStateWithLifecycle()
  val pos = if (liveTicks.positionMs > 0L) liveTicks.positionMs else fallbackPositionMs
  val audioLiveCaption =
    remember(pos, transcript) { resolveSingleLineLiveCaption(transcript.lines, pos, maxChars = 38) }
  AnimatedVisibility(
    visible = !audioLiveCaption.isNullOrBlank(),
    enter = fadeIn(tween(150)),
    exit = fadeOut(tween(120)),
  ) {
    val liveCap = audioLiveCaption.orEmpty()
    val allowMultiLine = LocalDensity.current.fontScale > 1.25f
    Box(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "\"$liveCap\"",
        color = Color.White.copy(alpha = 0.88f),
        style =
          TextStyle(
            fontSize = subtitleTextSizeSp.coerceIn(12f, 14.5f).sp,
            fontWeight = FontWeight.Medium,
            lineHeight = (subtitleTextSizeSp.coerceIn(12f, 14.5f) + 4f).sp,
          ),
        textAlign = TextAlign.Center,
        maxLines = if (allowMultiLine) 2 else 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
          Modifier.clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
      )
    }
  }
}

private val BOX_ART_CHARS_REGEX = Regex("""[█▓▒░▄▀■□▪▫▬▮▯▁▂▃▅▆▇▉▊▋▌▍▎▏┌┐└┘├┤┬┴┼│─═║╔╗╚╝╠╣╦╩╬┏┓┗┛┃━╭╮╯╰▲▼◄►◀▶◆◇◈◢◣◤◥╳※░]+""")

/** Removes decorative Unicode box-drawing / block-art dividers from creator descriptions. */
private fun sanitizeDecorativeBoxArt(raw: String): String {
  if (raw.isBlank()) return ""
  return raw.lines()
    .mapNotNull { line ->
      val stripped = line.replace(BOX_ART_CHARS_REGEX, " ").replace(Regex("""\s{2,}"""), " ").trim()
      if (stripped.isBlank()) null
      else if (stripped.none { it.isLetterOrDigit() }) null
      else stripped
    }
    .joinToString("\n")
    .replace(Regex("""\n{3,}"""), "\n\n")
    .trim()
}
