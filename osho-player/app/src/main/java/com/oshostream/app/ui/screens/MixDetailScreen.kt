package com.oshostream.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.data.local.MadeForYouMix
import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.ui.components.CadenceActionItem
import com.oshostream.app.ui.components.CadenceDetailTopBar
import com.oshostream.app.ui.components.CadenceOverflowDropdown
import com.oshostream.app.ui.components.CadenceSkeletonMediaList
import com.oshostream.app.ui.components.OshoEmptyState
import com.oshostream.app.ui.components.SkeletonMediaVariant
import com.oshostream.app.ui.components.rememberDelayedSkeletonVisible
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.OshoCollageArtwork
import com.oshostream.app.ui.components.OshoListBMixedRow
import com.oshostream.app.ui.components.OshoSwipeToQueueBox
import com.oshostream.app.ui.components.OshoTrackRowSkeletonList
import com.oshostream.app.ui.components.oshoPressClickable
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.LocalBottomDockInset
import com.oshostream.app.ui.design.LocalReducedMotion
import com.oshostream.app.ui.design.cadenceBoundedWidth
import com.oshostream.app.ui.design.rememberCadenceWindowMetrics
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoMotion
import com.oshostream.app.ui.theme.OshoRadius
import com.oshostream.app.ui.theme.OshoSpacing
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.cleanEditorialTitle
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatNonRepeatingSubtitle
import com.oshostream.app.ui.util.formatRemaining
import com.oshostream.app.ui.util.formatSmartEpisodeDate
import com.oshostream.app.ui.viewmodel.MixDetailState

@Composable
fun MixDetailScreen(
    state: MixDetailState?,
    currentEpisodeSlug: String?,
    currentQueueSourceSlug: String? = null,
    isPlayingCurrent: Boolean,
    progressMap: Map<String, PlaybackProgressEntity>,
    onBack: () -> Unit,
    onPlayAll: (List<DiscourseEpisode>, Boolean) -> Unit,
    onPlayTrack: (List<DiscourseEpisode>, Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onAddToQueueNext: (DiscourseEpisode) -> Unit,
    onSaveAsPlaylist: (MixDetailState) -> Unit,
    onPrewarmEpisodes: (List<DiscourseEpisode>) -> Unit = {},
    onShareMix: (MadeForYouMix) -> Unit = {}
) {
    val mix = state?.mix ?: return
    val tracks = state.tracks
    LaunchedEffect(mix.id, tracks.size) {
        if (tracks.isNotEmpty()) {
            onPrewarmEpisodes(tracks.take(3))
        }
    }
    val isMixTrackActive = if (!currentQueueSourceSlug.isNullOrBlank()) {
        currentQueueSourceSlug == "mix:${mix.id}"
    } else {
        currentEpisodeSlug != null && tracks.any { it.slug == currentEpisodeSlug }
    }
    val cleanSeriesNames = remember(mix.seriesList) {
        mix.seriesList.map { cleanEditorialTitle(it.title) }.filter { it.isNotBlank() }.distinct()
    }
    val heroSummary = remember(cleanSeriesNames, mix.subtitle) {
        when {
            cleanSeriesNames.size > 3 -> "${cleanSeriesNames.take(3).joinToString(" • ")} +${cleanSeriesNames.size - 3} more"
            cleanSeriesNames.isNotEmpty() -> cleanSeriesNames.joinToString(" • ")
            else -> cleanEditorialTitle(mix.subtitle)
        }
    }

    val listState = rememberLazyListState()
    var heroHeightPx by remember { mutableIntStateOf(640) }
    val heroCollapseProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset.toFloat() / heroHeightPx.coerceAtLeast(1).toFloat())
                .coerceIn(0f, 1f)
        }
    }
    val isScrolledPastHero by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 ||
                listState.firstVisibleItemScrollOffset > (heroHeightPx - 180).coerceAtLeast(140)
        }
    }
    val topBarBg by animateColorAsState(
        targetValue = if (isScrolledPastHero) OshoColors.CanvasObsidian.copy(alpha = 0.96f) else Color.Transparent,
        animationSpec = tween(220, easing = OshoMotion.CrispEase),
        label = "mix_top_bar_bg"
    )

    val reducedMotion = LocalReducedMotion.current
    var showOverflowMenu by remember { mutableStateOf(false) }
    val windowMetrics = rememberCadenceWindowMetrics()
    val mixDockPad = LocalBottomDockInset.current + CadenceTheme.spacing.bottomBreathingRoom

    val mixHeroContent: @Composable (Boolean) -> Unit = { includeStatusPad ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { heroHeightPx = it.size.height }
                .background(
                    Brush.verticalGradient(
                        listOf(
                            OshoColors.SurfaceCardL1,
                            OshoColors.CanvasObsidian
                        )
                    )
                )
                .then(if (includeStatusPad) Modifier.statusBarsPadding().padding(top = 62.dp, bottom = 18.dp) else Modifier.padding(top = 12.dp, bottom = 18.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = OshoSpacing.ScreenGutter),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(if (windowMetrics.isTablet) 172.dp else 148.dp)
                        .clip(RoundedCornerShape(OshoRadius.Hero))
                        .border(0.8.dp, OshoColors.DividerHairline, RoundedCornerShape(OshoRadius.Hero))
                ) {
                    OshoCollageArtwork(
                        imageUrls = mix.seriesList.map { it.imageUrl }.ifEmpty { listOf(mix.imageUrl) },
                        fallbackTitle = mix.title,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 20
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = mix.badge.ifBlank { "CURATED MIX" }.uppercase(),
                    color = OshoColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = cleanEditorialTitle(mix.title),
                    style = OshoTypography.pageTitle,
                    color = Color.White,
                    fontSize = 21.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (heroSummary.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = heroSummary,
                        color = OshoColors.TextSecondary,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (state.isLoading) "Curating tracks..." else "${tracks.size} talks • ${mix.seriesList.size} shows",
                    style = OshoTypography.meta.merge(OshoTypography.tabular),
                    color = OshoColors.TextTertiary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OshoActionPill(
                        label = when {
                            isMixTrackActive && isPlayingCurrent -> "Pause Mix"
                            isMixTrackActive -> "Resume Mix"
                            else -> "Play Mix"
                        },
                        icon = if (isMixTrackActive && isPlayingCurrent) Icons.Default.Pause else Icons.Default.PlayArrow,
                        filled = true,
                        modifier = Modifier.alpha(if (tracks.isNotEmpty()) 1f else 0.45f),
                        onClick = {
                            if (tracks.isNotEmpty()) {
                                if (isMixTrackActive) onTogglePlayPause()
                                else onPlayAll(tracks, false)
                            }
                        }
                    )
                    OshoActionPill(
                        label = "Shuffle",
                        icon = Icons.Default.Shuffle,
                        filled = false,
                        modifier = Modifier.alpha(if (tracks.isNotEmpty()) 1f else 0.45f),
                        onClick = {
                            if (tracks.isNotEmpty()) onPlayAll(tracks, true)
                        }
                    )
                }
            }
        }
    }

    val mixOverflowMenuItems = buildList {
        add(
            CadenceActionItem(
                label = "Share mix",
                icon = Icons.Default.Share,
                onClick = { onShareMix(mix) }
            )
        )
        if (tracks.isNotEmpty()) {
            add(
                CadenceActionItem(
                    label = "Save as playlist",
                    icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                    onClick = { onSaveAsPlaylist(state) }
                )
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CadenceTheme.colors.canvas),
        contentAlignment = Alignment.TopCenter
    ) {
        if (windowMetrics.useTwoPane) {
            Row(
                modifier = Modifier
                    .cadenceBoundedWidth(windowMetrics.contentMaxWidth)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = mixDockPad)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        CadenceDetailTopBar(
                            title = cleanEditorialTitle(mix.title),
                            showCollapsedTitle = false,
                            onBack = onBack,
                            moreExpanded = showOverflowMenu,
                            onMoreClick = { showOverflowMenu = true }
                        )
                        Box(modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 12.dp, top = 48.dp)) {
                            CadenceOverflowDropdown(
                                expanded = showOverflowMenu,
                                onDismiss = { showOverflowMenu = false },
                                items = mixOverflowMenuItems
                            )
                        }
                    }
                    mixHeroContent(false)
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 24.dp, bottom = mixDockPad)
                ) {
                    if (state.isLoading && tracks.isEmpty()) {
                        item(key = "mix_loading") {
                            if (rememberDelayedSkeletonVisible(pending = true)) {
                                CadenceSkeletonMediaList(count = 6, variant = SkeletonMediaVariant.TALK)
                            }
                        }
                    } else if (tracks.isEmpty()) {
                        item(key = "mix_empty") {
                            OshoEmptyState(
                                icon = Icons.Default.MusicNote,
                                title = "No tracks available for this mix",
                                subtitle = "This mix could not gather tracks from its source channels right now."
                            )
                        }
                    } else {
                        val uniqueTracks = tracks.distinctBy { it.slug }
                        itemsIndexed(uniqueTracks, key = { _, ep -> ep.slug }) { idx, ep ->
                            val isCur = ep.slug == currentEpisodeSlug
                            val isPlaying = isCur && isPlayingCurrent
                            val p = progressMap[ep.slug]
                            val smartDate = formatSmartEpisodeDate(ep.publishedDate)
                            val timePart = if (p != null && !p.isCompleted && p.positionMs > 0L && p.durationMs > 0L) {
                                formatRemaining(p.positionMs, p.durationMs)
                            } else {
                                if (ep.durationMs > 0L) formatDuration(ep.durationMs) else ep.durationText
                            }
                            val subtitle = formatNonRepeatingSubtitle(
                                title = ep.title,
                                seriesTitle = ep.seriesTitle,
                                fallbackCreator = "Speaker",
                                smartDate,
                                timePart
                            )
                            val progFrac = if (p != null && !p.isCompleted && p.durationMs > 0L) {
                                (p.positionMs.toFloat() / p.durationMs).coerceIn(0f, 1f)
                            } else null
                            val rowShape = RoundedCornerShape(
                                topStart = if (idx == 0) OshoRadius.Card else 0.dp,
                                topEnd = if (idx == 0) OshoRadius.Card else 0.dp,
                                bottomStart = if (idx == uniqueTracks.lastIndex) OshoRadius.Card else 0.dp,
                                bottomEnd = if (idx == uniqueTracks.lastIndex) OshoRadius.Card else 0.dp
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem()
                                    .padding(horizontal = OshoSpacing.ScreenGutter)
                                    .clip(rowShape)
                                    .background(OshoColors.SurfaceCardL1)
                            ) {
                                OshoSwipeToQueueBox(
                                    onAddToQueue = { onAddToQueueNext(ep) },
                                    swipeContainerColor = OshoColors.SurfaceCardL1
                                ) {
                                    OshoListBMixedRow(
                                        title = ep.title,
                                        subtitle = subtitle,
                                        imageUrl = ep.imageUrl,
                                        sourceType = ep.sourceType,
                                        isCurrent = isCur,
                                        isPlaying = isPlaying,
                                        progressFraction = progFrac,
                                        trailingIcon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        onClick = {
                                            if (isCur) onTogglePlayPause()
                                            else onPlayTrack(uniqueTracks, idx)
                                        },
                                        onTrailingClick = {
                                            if (isCur) onTogglePlayPause()
                                            else onPlayTrack(uniqueTracks, idx)
                                        }
                                    )
                                }
                                if (idx < uniqueTracks.lastIndex) {
                                    HorizontalDivider(
                                        color = OshoColors.DividerHairline,
                                        thickness = 0.7.dp,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
        Box(
            modifier = Modifier
                .cadenceBoundedWidth(windowMetrics.contentMaxWidth)
                .fillMaxHeight()
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = mixDockPad)
        ) {
            item(key = "mix_hero") {
                mixHeroContent(true)
            }

            if (state.isLoading && tracks.isEmpty()) {
                item(key = "mix_loading") {
                    if (rememberDelayedSkeletonVisible(pending = true)) {
                        CadenceSkeletonMediaList(count = 6, variant = SkeletonMediaVariant.TALK)
                    }
                }
            } else if (tracks.isEmpty()) {
                item(key = "mix_empty") {
                    OshoEmptyState(
                        icon = Icons.Default.MusicNote,
                        title = "No tracks available for this mix",
                        subtitle = "This mix could not gather tracks from its source channels right now."
                    )
                }
            } else {
                val uniqueTracks = tracks.distinctBy { it.slug }
                itemsIndexed(uniqueTracks, key = { _, ep -> ep.slug }) { idx, ep ->
                    val isCur = ep.slug == currentEpisodeSlug
                    val isPlaying = isCur && isPlayingCurrent
                    val p = progressMap[ep.slug]
                    val smartDate = formatSmartEpisodeDate(ep.publishedDate)
                    val timePart = if (p != null && !p.isCompleted && p.positionMs > 0L && p.durationMs > 0L) {
                        formatRemaining(p.positionMs, p.durationMs)
                    } else {
                        if (ep.durationMs > 0L) formatDuration(ep.durationMs) else ep.durationText
                    }
                    val subtitle = formatNonRepeatingSubtitle(
                        title = ep.title,
                        seriesTitle = ep.seriesTitle,
                        fallbackCreator = "Speaker",
                        smartDate,
                        timePart
                    )
                    val progFrac = if (p != null && !p.isCompleted && p.durationMs > 0L) {
                        (p.positionMs.toFloat() / p.durationMs).coerceIn(0f, 1f)
                    } else null
                    val rowShape = RoundedCornerShape(
                        topStart = if (idx == 0) OshoRadius.Card else 0.dp,
                        topEnd = if (idx == 0) OshoRadius.Card else 0.dp,
                        bottomStart = if (idx == uniqueTracks.lastIndex) OshoRadius.Card else 0.dp,
                        bottomEnd = if (idx == uniqueTracks.lastIndex) OshoRadius.Card else 0.dp
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .padding(horizontal = OshoSpacing.ScreenGutter)
                            .clip(rowShape)
                            .background(OshoColors.SurfaceCardL1)
                    ) {
                        OshoSwipeToQueueBox(
                            onAddToQueue = { onAddToQueueNext(ep) },
                            swipeContainerColor = OshoColors.SurfaceCardL1
                        ) {
                            OshoListBMixedRow(
                                title = ep.title,
                                subtitle = subtitle,
                                imageUrl = ep.imageUrl,
                                sourceType = ep.sourceType,
                                isCurrent = isCur,
                                isPlaying = isPlaying,
                                progressFraction = progFrac,
                                trailingIcon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                onClick = {
                                    if (isCur) onTogglePlayPause()
                                    else onPlayTrack(uniqueTracks, idx)
                                },
                                onTrailingClick = {
                                    if (isCur) onTogglePlayPause()
                                    else onPlayTrack(uniqueTracks, idx)
                                }
                            )
                        }
                        if (idx < uniqueTracks.lastIndex) {
                            HorizontalDivider(
                                color = OshoColors.DividerHairline,
                                thickness = 0.7.dp,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3-slot detail top bar (48 dp Back, collapsed title, 48 dp More)
        Box(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
            CadenceDetailTopBar(
                title = cleanEditorialTitle(mix.title),
                showCollapsedTitle = isScrolledPastHero,
                onBack = onBack,
                moreExpanded = showOverflowMenu,
                onMoreClick = { showOverflowMenu = true }
            )
            Box(modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 12.dp, top = 48.dp)) {
                CadenceOverflowDropdown(
                    expanded = showOverflowMenu,
                    onDismiss = { showOverflowMenu = false },
                    items = mixOverflowMenuItems
                )
            }
        }
        }
        }
    }
}
