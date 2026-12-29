package echo.music.iad1tya.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import echo.music.iad1tya.R
import echo.music.iad1tya.canvas.CanvasArtwork
import echo.music.iad1tya.ui.component.rememberCadenceSkeletonPulse
import echo.music.iad1tya.ui.player.CanvasPlayerPool
import echo.music.iad1tya.ui.player.CanvasPooledTextureView
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.LocalMotionBudget
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.utils.ArtworkCacheKey
import echo.music.iad1tya.utils.DevicePerformanceGovernor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Spotify-style "Picked for you" tall portrait reel shelf placed immediately below the 2x4
 * QuickResume grid on Home -> All tab.
 *
 * Multi-card Canvas discipline:
 * - Up to 3 visible cards play muted looping Spotify Canvas simultaneously on BALANCED/HIGH tier
 *   phones (auto-scaling to 1 on LOW-RAM / Battery Saver / thermal MODERATE+).
 * - Every offscreen card pauses IMMEDIATELY via [CanvasPlayerPool.resumeActive].
 * - Pre-warms the next 2 adjacent offscreen cards' direct Spotify Canvas URLs so scrolling left
 *   or right starts them instantaneously.
 * - Fixed-height calm shimmer skeleton while cold-start Spotify feed arrives (zero layout jump!).
 */
@Composable
fun PickedForYouRow(
  items: List<PickedForYouItem>,
  isLoading: Boolean,
  canvasPool: CanvasPlayerPool,
  canvasMap: Map<String, CanvasArtwork?>,
  leadTracksByKey: Map<String, LeadTrackRef>,
  allowLiveCanvas: Boolean,
  onVisibleCardsChanged: (visible: List<PickedForYouItem>, prewarm: List<PickedForYouItem>) -> Unit,
  onCardClick: (PickedForYouItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (items.isEmpty() && !isLoading) return

  val context = LocalContext.current
  val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
  val cardWidth = ((screenWidthDp - 52.dp) / 2.68f).coerceIn(122.dp, 136.dp)
  val cardShape = remember { RoundedCornerShape(CadenceTokens.radiusLg) }
  val rowState = rememberLazyListState()
  val budget = LocalMotionBudget.current
  val perfState by DevicePerformanceGovernor.state.collectAsStateWithLifecycle()
  val maxLiveCards =
    if (perfState.tier == DevicePerformanceGovernor.PerformanceTier.LOW) 1 else 3
  val canvasAllowedNow = allowLiveCanvas && budget.allowCanvas && !budget.isReducedMotion
  val poolStateVersion by canvasPool.stateVersion.collectAsStateWithLifecycle()

  // Compute all currently visible cards (>= 40% viewport width) + next 2 offscreen lookahead cards.
  val viewportWindow by
    remember(items, maxLiveCards) {
      derivedStateOf {
        if (items.isEmpty()) return@derivedStateOf (emptyList<String>() to emptyList<String>())
        val info = rowState.layoutInfo
        val viewportStart = info.viewportStartOffset
        val viewportEnd = info.viewportEndOffset
        val visibleInfos =
          info.visibleItemsInfo.filter { itemInfo ->
            val visibleStart = maxOf(itemInfo.offset, viewportStart)
            val visibleEnd = minOf(itemInfo.offset + itemInfo.size, viewportEnd)
            val visibleWidth = (visibleEnd - visibleStart).coerceAtLeast(0)
            itemInfo.size > 0 && visibleWidth.toFloat() / itemInfo.size.toFloat() >= 0.40f
          }
        val visibleIndices =
          visibleInfos.map { it.index }.filter { it in items.indices }.ifEmpty {
            listOfNotNull(items.indices.firstOrNull())
          }
        val activeKeys = visibleIndices.take(maxLiveCards).map { items[it].key }
        val minIdx = visibleIndices.minOrNull() ?: 0
        val maxIdx = visibleIndices.maxOrNull() ?: 0
        val prewarmIndices =
          listOf(minIdx - 1, maxIdx + 1, maxIdx + 2)
            .filter { it in items.indices && it !in visibleIndices }
            .distinct()
        activeKeys to prewarmIndices.map { items[it].key }
      }
    }

  var activeKeys by remember { mutableStateOf<List<String>>(emptyList()) }

  // Immediately kick off resolution for visible + next 2 cards on load/pool upgrade without scroll.
  LaunchedEffect(items, canvasAllowedNow, maxLiveCards) {
    if (items.isEmpty()) {
      activeKeys = emptyList()
      canvasPool.pauseAll()
      return@LaunchedEffect
    }
    if (!canvasAllowedNow) {
      activeKeys = emptyList()
      canvasPool.pauseAll()
      return@LaunchedEffect
    }
    val initialActive = items.take(maxLiveCards)
    val initialPrewarm = items.drop(maxLiveCards).take(2)
    activeKeys = initialActive.map { it.key }
    onVisibleCardsChanged(initialActive, initialPrewarm)
  }

  // On scroll: immediately swap offscreen cards off; after brief 160ms settle prepare & pre-warm.
  LaunchedEffect(rowState, viewportWindow, canvasAllowedNow) {
    if (!canvasAllowedNow) {
      activeKeys = emptyList()
      canvasPool.pauseAll()
      return@LaunchedEffect
    }
    snapshotFlow { rowState.isScrollInProgress to viewportWindow }
      .distinctUntilChanged()
      .collect { (scrolling, window) ->
        val (visKeys, preKeys) = window
        // Update active keys immediately so newly visible cards engage and offscreen ones pause.
        activeKeys = visKeys
        if (!scrolling) {
          delay(160L)
          val byKey = items.associateBy { it.key }
          val visItems = visKeys.mapNotNull { byKey[it] }
          val preItems = preKeys.mapNotNull { byKey[it] }
          if (visItems.isNotEmpty() || preItems.isNotEmpty()) {
            onVisibleCardsChanged(visItems, preItems)
          }
        }
      }
  }

  // Resolve (cardKey -> canvasKey, primaryUrl, fallbackUrl) for active cards only.
  val activeCanvasSpecs =
    remember(activeKeys, leadTracksByKey, canvasMap, canvasAllowedNow) {
      if (!canvasAllowedNow) return@remember emptyMap()
      buildMap {
        for (cardKey in activeKeys) {
          val lead = leadTracksByKey[cardKey] ?: continue
          val cKey =
            lead.spotifyTrackId?.takeIf { it.isNotBlank() }?.let { "sp_track:$it" }
              ?: lead.mediaId?.takeIf { it.isNotBlank() }
              ?: continue
          val directUrl = lead.canvasUrl?.takeIf { it.isNotBlank() }
          val fallbackArt = canvasMap[cKey]
          val primaryUrl =
            directUrl ?: fallbackArt?.animated ?: fallbackArt?.preferredAnimationUrl
          val fallbackUrl = if (directUrl != null) null else fallbackArt?.videoUrl
          if (!primaryUrl.isNullOrBlank() || !fallbackUrl.isNullOrBlank()) {
            put(cardKey, Triple(cKey, primaryUrl, fallbackUrl))
          }
        }
      }
    }

  LaunchedEffect(canvasAllowedNow, activeCanvasSpecs) {
    if (!canvasAllowedNow || activeCanvasSpecs.isEmpty()) {
      canvasPool.pauseAll()
      return@LaunchedEffect
    }
    val playingIds = HashSet<String>(activeCanvasSpecs.size)
    for ((_, spec) in activeCanvasSpecs) {
      val (cKey, primary, fallback) = spec
      playingIds.add(cKey)
      canvasPool.prepare(
        mediaId = cKey,
        primaryUrl = primary,
        fallbackUrl = fallback,
        playWhenReady = true,
      )
    }
    // Pause every offscreen / evicted card immediately.
    canvasPool.resumeActive(
      mediaIds = playingIds,
      isPlayingCurrent = true,
      currentId = null,
    )
  }

  DisposableEffect(canvasPool) {
    onDispose { canvasPool.pauseAll() }
  }

  Column(modifier = modifier.fillMaxWidth()) {
    Text(
      text = stringResource(R.string.picked_for_you),
      color = CadenceTokens.textPrimary,
      fontSize = 20.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = (-0.35).sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )

    AnimatedContent(
      targetState = items.isEmpty() && isLoading,
      transitionSpec = {
        fadeIn(tween(240)).togetherWith(fadeOut(tween(180)))
      },
      label = "picked_for_you_content_swap",
    ) { showSkeleton ->
      if (showSkeleton) {
        val pulse = rememberCadenceSkeletonPulse()
        LazyRow(
          userScrollEnabled = false,
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        ) {
          items(count = 3) {
            Box(
              modifier =
                Modifier.width(cardWidth)
                  .aspectRatio(9f / 14f)
                  .clip(cardShape)
                  .background(CadenceTokens.surfaceCard)
                  .graphicsLayer { alpha = pulse.value },
            )
          }
        }
      } else {
        LazyRow(
          state = rowState,
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        ) {
          itemsIndexed(
            items = items,
            key = { _, item -> item.key },
            contentType = { _, _ -> "picked_for_you_card" },
          ) { _, item ->
            val lead = leadTracksByKey[item.key]
            val posterUrl = lead?.albumArtUrl?.takeIf { it.isNotBlank() } ?: item.coverUrl
            val spec = activeCanvasSpecs[item.key]
            val itemCanvasKey = spec?.first
            val isActiveCard = canvasAllowedNow && itemCanvasKey != null
            val pooledPlayer =
              remember(poolStateVersion, itemCanvasKey, isActiveCard) {
                if (isActiveCard && itemCanvasKey != null) canvasPool.getPlayer(itemCanvasKey)
                else null
              }
            val isCanvasReady =
              remember(poolStateVersion, itemCanvasKey, isActiveCard) {
                isActiveCard &&
                  itemCanvasKey != null &&
                  canvasPool.isReady(itemCanvasKey) &&
                  !canvasPool.hasFailed(itemCanvasKey)
              }
            val canvasAlpha by
              animateFloatAsState(
                targetValue = if (isCanvasReady && pooledPlayer != null) 1f else 0f,
                animationSpec = tween(durationMillis = 280),
                label = "picked_card_canvas_alpha",
              )
            val interactionSource = remember { MutableInteractionSource() }
            val cardA11y = stringResource(R.string.picked_for_you_open_cd, item.title)

            Box(
              modifier =
                Modifier.width(cardWidth)
                  .aspectRatio(9f / 14f)
                  .cadencePressScale(interactionSource, pressedScale = 0.96f)
                  .clip(cardShape)
                  .background(CadenceTokens.surfaceCard)
                  .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = cardA11y,
                    onClick = { onCardClick(item) },
                  )
                  .semantics { contentDescription = cardA11y },
            ) {
              // Base crisp artwork (lead song cover first, playlist cover second).
              if (!posterUrl.isNullOrBlank()) {
                AsyncImage(
                  model =
                    remember(posterUrl) {
                      ArtworkCacheKey.request(
                        context = context,
                        rawUrl = posterUrl,
                        sizePx = 420,
                        tier = ArtworkCacheKey.Tier.CARD,
                      )
                    },
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.fillMaxSize()
                      .background(
                        Brush.linearGradient(
                          listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            CadenceTokens.surfaceSheet,
                          ),
                        ),
                      ),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.6f),
                  )
                }
              }

              // Muted looping Spotify Canvas crossfading cleanly over poster art.
              if (pooledPlayer != null && isActiveCard) {
                CanvasPooledTextureView(
                  exoPlayer = pooledPlayer,
                  isReady = isCanvasReady,
                  modifier = Modifier.fillMaxSize().graphicsLayer { alpha = canvasAlpha },
                )
              }

              // Subtle bottom gradient scrim so bold white label stays readable on bright covers.
              Box(
                modifier =
                  Modifier.fillMaxSize()
                    .background(
                      Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.52f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.78f),
                      ),
                    ),
              )

              Text(
                text = item.title,
                color = Color.White,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
              )
            }
          }
        }
      }
    }
  }
}
