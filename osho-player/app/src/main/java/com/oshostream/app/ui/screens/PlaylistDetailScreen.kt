package com.oshostream.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.data.local.CustomPlaylistEntity
import com.oshostream.app.data.local.DownloadEntity
import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.local.PlaylistTrackEntity
import com.oshostream.app.data.local.toDiscourseEpisode
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.ui.components.CadenceDetailTopBar
import com.oshostream.app.ui.components.CadenceFilterChip
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.CadenceSkeletonHero
import com.oshostream.app.ui.components.DiscourseArtwork
import com.oshostream.app.ui.components.SkeletonHeroVariant
import com.oshostream.app.ui.components.rememberDelayedSkeletonVisible
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.LocalBottomDockInset
import com.oshostream.app.ui.design.LocalReducedMotion
import com.oshostream.app.ui.design.cadenceBoundedWidth
import com.oshostream.app.ui.design.rememberCadenceWindowMetrics
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.OshoBottomSheet
import com.oshostream.app.ui.components.OshoCollageArtwork
import com.oshostream.app.ui.components.OshoConfirmSheet
import com.oshostream.app.ui.components.OshoInlineSearchField
import com.oshostream.app.ui.components.OshoListBMixedRow
import com.oshostream.app.ui.components.OshoPrimaryButton
import com.oshostream.app.ui.components.OshoSectionHeader
import com.oshostream.app.ui.components.OshoSheetOptionRow
import com.oshostream.app.ui.components.OshoSwipeToQueueBox
import com.oshostream.app.ui.components.PlaylistAddTracksSheet
import com.oshostream.app.ui.components.oshoPressClickable
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoMotion
import com.oshostream.app.ui.theme.OshoRadius
import com.oshostream.app.ui.theme.OshoSpacing
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.cleanEditorialTitle
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatRemaining
import com.oshostream.app.ui.util.formatSpokenItemSubtitle

@Composable
fun PlaylistDetailScreen(
    playlist: CustomPlaylistEntity?,
    orderedTracks: List<PlaylistTrackEntity>,
    progressMap: Map<String, PlaybackProgressEntity>,
    downloadsMap: Map<String, DownloadEntity>,
    isPinned: Boolean,
    activeEpisodeSlug: String?,
    activeSeriesSlug: String?,
    activeQueueSourceSlug: String? = null,
    isPlayingCurrent: Boolean,
    recommendedForPlaylist: List<DiscourseEpisode>,
    recentEpisodes: List<DiscourseEpisode>,
    savedAndOfflineEpisodes: List<DiscourseEpisode>,
    oshoArchiveEpisodes: List<DiscourseEpisode>,
    onSearchPickerTracks: suspend (String) -> List<DiscourseEpisode>,
    onBack: () -> Unit,
    onPlayAll: (Boolean, Int, String?) -> Unit,
    onTogglePlayPause: () -> Unit,
    onAddToQueueNext: (DiscourseEpisode) -> Unit,
    onToggleEpisodeMembership: (DiscourseEpisode) -> Unit,
    onRemoveTrack: (Long) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onMoveTrackById: (Long, Long) -> Unit = { _, _ -> },
    onUpdateDetails: (String, String) -> Unit,
    onChangeSortMode: (String) -> Unit,
    onDownloadAll: () -> Unit,
    onDownloadSingle: (DiscourseEpisode) -> Unit,
    onTogglePin: () -> Unit,
    onDuplicatePlaylist: () -> Unit,
    onDeletePlaylist: () -> Unit,
    onOpenSeries: (DiscourseSeries) -> Unit,
    onSharePlaylist: () -> Unit = {},
    onShareTrack: (DiscourseEpisode) -> Unit = {}
) {
    val pl = playlist
    if (pl == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CadenceTheme.colors.canvas)
                .statusBarsPadding()
        ) {
            CadenceDetailTopBar(
                title = "Playlist",
                showCollapsedTitle = true,
                onBack = onBack
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 60.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (rememberDelayedSkeletonVisible(pending = true)) {
                    CadenceSkeletonHero(variant = SkeletonHeroVariant.PLAYLIST)
                }
            }
        }
        return
    }
    val existingSlugs = remember(orderedTracks) { orderedTracks.map { it.episodeSlug }.toSet() }
    val isPlaylistPlayingNow = (activeQueueSourceSlug ?: activeSeriesSlug) == "playlist:${pl.playlistId}"
    val totalDurationMs = remember(orderedTracks) { orderedTracks.sumOf { it.durationMs.coerceAtLeast(0L) } }
    val allDownloaded = remember(orderedTracks, downloadsMap) {
        orderedTracks.isNotEmpty() && orderedTracks.all { downloadsMap.containsKey(it.episodeSlug) }
    }

    var filterQuery by remember { mutableStateOf("") }
    var showFilterBar by remember { mutableStateOf(false) }
    var isReorderMode by remember { mutableStateOf(false) }
    var showAddTracksSheet by remember { mutableStateOf(false) }
    var showEditDetailsSheet by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var trackMenuTarget by remember { mutableStateOf<PlaylistTrackEntity?>(null) }

    val displayedTracks = remember(orderedTracks, filterQuery) {
        val q = filterQuery.trim().lowercase()
        if (q.isBlank()) orderedTracks
        else orderedTracks.filter {
            it.episodeTitle.lowercase().contains(q) ||
                it.seriesTitle.lowercase().contains(q) ||
                it.creatorName.lowercase().contains(q)
        }
    }

    val listState = rememberLazyListState()
    var heroHeightPx by remember { mutableIntStateOf(620) }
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
                listState.firstVisibleItemScrollOffset > (heroHeightPx - 160).coerceAtLeast(140)
        }
    }
    val topBarBg by animateColorAsState(
        targetValue = if (isScrolledPastHero) OshoColors.CanvasObsidian.copy(alpha = 0.96f) else Color.Transparent,
        animationSpec = tween(220, easing = OshoMotion.CrispEase),
        label = "playlist_top_bar_bg"
    )

    val reducedMotion = LocalReducedMotion.current
    val windowMetrics = rememberCadenceWindowMetrics()
    val dockPad = LocalBottomDockInset.current + CadenceTheme.spacing.bottomBreathingRoom

    val plHeroBlock: @Composable (Boolean) -> Unit = { includeStatusPad ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { heroHeightPx = it.size.height }
                .background(
                    Brush.verticalGradient(
                        0.0f to OshoColors.AccentGlow.copy(alpha = 0.14f),
                        0.45f to OshoColors.SurfaceCardL1,
                        1.0f to OshoColors.CanvasObsidian
                    )
                )
                .then(
                    if (includeStatusPad) {
                        Modifier
                            .statusBarsPadding()
                            .padding(top = 60.dp, bottom = 18.dp)
                    } else {
                        Modifier.padding(top = 12.dp, bottom = 18.dp)
                    }
                )
        ) {
            val collageUrls = remember(orderedTracks, pl.coverImageUrl) {
                val urls = orderedTracks.mapNotNull { it.imageUrl?.takeIf(String::isNotBlank) }.distinct()
                if (urls.isNotEmpty()) urls.take(4)
                else listOfNotNull(pl.coverImageUrl?.takeIf(String::isNotBlank))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = OshoSpacing.ScreenGutter),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(if (windowMetrics.isTablet) 172.dp else 154.dp)
                        .clip(RoundedCornerShape(OshoRadius.Hero))
                        .background(OshoColors.SurfaceElevatedL2)
                        .border(0.8.dp, OshoColors.DividerHairline, RoundedCornerShape(OshoRadius.Hero)),
                    contentAlignment = Alignment.Center
                ) {
                    if (collageUrls.isNotEmpty()) {
                        OshoCollageArtwork(
                            imageUrls = collageUrls,
                            fallbackTitle = pl.name,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 20
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = OshoColors.AccentGlow,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (pl.isRoutineGenerated) "SAVED MIX PLAYLIST" else "PERSONAL PLAYLIST",
                    color = OshoColors.AccentGlow,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = pl.name,
                    style = OshoTypography.pageTitle,
                    color = Color.White,
                    fontSize = 22.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showEditDetailsSheet = true }
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
                Text(
                    text = pl.description.ifBlank { "Tap to add a short note or theme" },
                    color = if (pl.description.isNotBlank()) OshoColors.TextSecondary else OshoColors.TextTertiary,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showEditDetailsSheet = true }
                        .padding(horizontal = 12.dp, vertical = 3.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                val talkLabel = "${orderedTracks.size} talk${if (orderedTracks.size == 1) "" else "s"}"
                val runtimeLabel = if (totalDurationMs > 0L) " • ${formatDuration(totalDurationMs)}" else ""
                Text(
                    text = "$talkLabel$runtimeLabel",
                    style = OshoTypography.meta.merge(OshoTypography.tabular),
                    color = OshoColors.TextTertiary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OshoActionPill(
                        label = when {
                            isPlaylistPlayingNow && isPlayingCurrent -> "Pause"
                            isPlaylistPlayingNow -> "Resume"
                            else -> "Play"
                        },
                        icon = if (isPlaylistPlayingNow && isPlayingCurrent) Icons.Default.Pause else Icons.Default.PlayArrow,
                        filled = true,
                        modifier = Modifier.alpha(if (orderedTracks.isNotEmpty()) 1f else 0.45f),
                        onClick = {
                            if (orderedTracks.isNotEmpty()) {
                                if (isPlaylistPlayingNow) onTogglePlayPause() else onPlayAll(false, 0, null)
                            } else {
                                showAddTracksSheet = true
                            }
                        }
                    )
                    OshoActionPill(
                        label = "Shuffle",
                        icon = Icons.Default.Shuffle,
                        filled = false,
                        modifier = Modifier.alpha(if (orderedTracks.isNotEmpty()) 1f else 0.45f),
                        onClick = {
                            if (orderedTracks.isNotEmpty()) onPlayAll(true, 0, null)
                        }
                    )
                    if (orderedTracks.isEmpty()) {
                        OshoActionPill(
                            label = "Add talks",
                            icon = Icons.Default.Add,
                            filled = false,
                            onClick = { showAddTracksSheet = true }
                        )
                    }
                }
                if (orderedTracks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CadenceFilterChip(
                            label = if (showFilterBar) "Hide filter" else "Filter",
                            selected = showFilterBar || filterQuery.isNotBlank(),
                            onClick = {
                                showFilterBar = !showFilterBar
                                if (!showFilterBar) filterQuery = ""
                            }
                        )
                        CadenceFilterChip(
                            label = when (pl.sortOrderMode) {
                                "title" -> "Sort: A–Z"
                                "duration" -> "Sort: Duration"
                                "added_desc" -> "Sort: Newest"
                                "unplayed_first" -> "Sort: Unplayed"
                                else -> "Sort: Custom"
                            },
                            selected = pl.sortOrderMode != "custom",
                            onClick = { showSortSheet = true }
                        )
                        if (orderedTracks.size > 1) {
                            CadenceFilterChip(
                                label = if (isReorderMode) "Done" else "Reorder",
                                selected = isReorderMode,
                                onClick = {
                                    if (!isReorderMode) {
                                        filterQuery = ""
                                        showFilterBar = false
                                        if (pl.sortOrderMode != "custom") onChangeSortMode("custom")
                                    }
                                    isReorderMode = !isReorderMode
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CadenceTheme.colors.canvas),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .cadenceBoundedWidth(windowMetrics.contentMaxWidth)
                .fillMaxHeight()
        ) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (windowMetrics.useTwoPane) {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = dockPad)
                ) {
                    CadenceDetailTopBar(
                        title = pl.name,
                        showCollapsedTitle = false,
                        onBack = onBack,
                        moreExpanded = showMenuSheet,
                        onMoreClick = { showMenuSheet = true }
                    )
                    plHeroBlock(false)
                }
            }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(
                top = if (windowMetrics.useTwoPane) 24.dp else 0.dp,
                bottom = dockPad
            )
        ) {
            if (!windowMetrics.useTwoPane) {
                item(key = "pl_hero") {
                    plHeroBlock(true)
                }
            }

            item(key = "pl_filter_bar") {
                AnimatedVisibility(
                    visible = showFilterBar,
                    enter = expandVertically(OshoMotion.LayoutSizeSpring) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                ) {
                    OshoInlineSearchField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        placeholder = "Filter talks inside playlist...",
                        modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter, vertical = 8.dp)
                    )
                }
            }

            if (orderedTracks.isEmpty()) {
                item(key = "pl_builder_empty") {
                    Surface(
                        color = OshoColors.SurfaceCardL1,
                        shape = RoundedCornerShape(OshoRadius.Card),
                        border = BorderStroke(0.7.dp, OshoColors.DividerHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OshoSpacing.ScreenGutter, vertical = 6.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Let's populate this playlist",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Search discourses, audiobooks, or podcasts—or tap + on suggestions below.",
                                color = OshoColors.TextSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                            OshoPrimaryButton(
                                label = "Add Talks & Episodes",
                                leadingIcon = Icons.Default.Add,
                                onClick = { showAddTracksSheet = true },
                                modifier = Modifier.fillMaxWidth().height(44.dp)
                            )
                        }
                    }
                }
            } else if (displayedTracks.isEmpty()) {
                item(key = "pl_filter_empty") {
                    Text(
                        text = "No matching talks inside \"${pl.name}\"",
                        style = OshoTypography.body,
                        color = OshoColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp)
                    )
                }
            } else {
                itemsIndexed(displayedTracks, key = { _, tr -> "pltr_${tr.id}" }) { idx, track ->
                    val ep = track.toDiscourseEpisode()
                    val isCur = ep.slug == activeEpisodeSlug
                    val isPlaying = isCur && isPlayingCurrent
                    val p = progressMap[ep.slug]
                    val timePart = when {
                        p != null && !p.isCompleted && p.positionMs > 0L && p.durationMs > 0L ->
                            formatRemaining(p.positionMs, p.durationMs)
                        ep.durationMs > 0L -> formatDuration(ep.durationMs)
                        else -> ep.durationText
                    }
                    val subtitle = formatSpokenItemSubtitle(
                        slug = ep.slug,
                        audioUrl = ep.audioUrl,
                        seriesTitle = track.seriesTitle,
                        creatorName = track.creatorName,
                        episodeTitle = ep.title,
                        tailMetric = timePart
                    )
                    val progFrac = if (p != null && !p.isCompleted && p.durationMs > 0L) {
                        (p.positionMs.toFloat() / p.durationMs).coerceIn(0f, 1f)
                    } else null
                    val rowShape = RoundedCornerShape(
                        topStart = if (idx == 0) OshoRadius.Card else 0.dp,
                        topEnd = if (idx == 0) OshoRadius.Card else 0.dp,
                        bottomStart = if (idx == displayedTracks.lastIndex) OshoRadius.Card else 0.dp,
                        bottomEnd = if (idx == displayedTracks.lastIndex) OshoRadius.Card else 0.dp
                    )
                    var dragAcc by remember(track.id) { mutableFloatStateOf(0f) }
                    var measuredRowHeightPx by remember(track.id) { mutableFloatStateOf(168f) }
                    var isDragging by remember(track.id) { mutableStateOf(false) }
                    val dragScale by animateFloatAsState(
                        targetValue = if (isDragging) 1.03f else 1f,
                        animationSpec = OshoMotion.PressSpring,
                        label = "pl_row_drag_scale"
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(placementSpec = OshoMotion.ListSpring)
                            .graphicsLayer {
                                scaleX = dragScale
                                scaleY = dragScale
                                translationY = dragAcc.coerceIn(-40f, 40f)
                            }
                            .padding(horizontal = OshoSpacing.ScreenGutter)
                            .clip(rowShape)
                            .background(OshoColors.SurfaceCardL1)
                    ) {
                        if (isReorderMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { sz ->
                                        if (sz.height > 40) measuredRowHeightPx = sz.height.toFloat()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragHandle,
                                    contentDescription = "Reorder ${cleanEditorialTitle(track.episodeTitle)}",
                                    tint = if (isDragging) OshoColors.AccentGlow else OshoColors.TextSecondary,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .padding(4.dp)
                                        .pointerInput(track.id, idx, displayedTracks.size) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { isDragging = true },
                                                onDragEnd = {
                                                    isDragging = false
                                                    dragAcc = 0f
                                                },
                                                onDragCancel = {
                                                    isDragging = false
                                                    dragAcc = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragAcc += dragAmount.y
                                                    val stepPx = measuredRowHeightPx.coerceIn(72f, 220f) * 0.72f
                                                    if (dragAcc > stepPx && idx < displayedTracks.lastIndex) {
                                                        dragAcc = 0f
                                                        onMoveTrackById(track.id, displayedTracks[idx + 1].id)
                                                    } else if (dragAcc < -stepPx && idx > 0) {
                                                        dragAcc = 0f
                                                        onMoveTrackById(track.id, displayedTracks[idx - 1].id)
                                                    }
                                                }
                                            )
                                        }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                DiscourseArtwork(
                                    imageUrl = track.imageUrl,
                                    sourceType = ep.sourceType,
                                    fallbackTitle = track.seriesTitle,
                                    modifier = Modifier.size(40.dp),
                                    cornerRadius = 6
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cleanEditorialTitle(track.episodeTitle),
                                        color = OshoColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = subtitle,
                                        style = OshoTypography.meta,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { if (idx > 0) onMoveTrackById(track.id, displayedTracks[idx - 1].id) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowUpward,
                                        contentDescription = "Move ${cleanEditorialTitle(track.episodeTitle)} up",
                                        tint = if (idx > 0) OshoColors.TextSecondary else OshoColors.TextTertiary.copy(alpha = 0.35f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { if (idx < displayedTracks.lastIndex) onMoveTrackById(track.id, displayedTracks[idx + 1].id) },
                                    enabled = idx < displayedTracks.lastIndex,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDownward,
                                        contentDescription = "Move ${cleanEditorialTitle(track.episodeTitle)} down",
                                        tint = if (idx < displayedTracks.lastIndex) OshoColors.TextSecondary else OshoColors.TextTertiary.copy(alpha = 0.35f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveTrack(track.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Remove ${cleanEditorialTitle(track.episodeTitle)} from playlist",
                                        tint = OshoColors.DestructiveCoral,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else {
                            OshoSwipeToQueueBox(
                                onAddToQueue = { onAddToQueueNext(ep) },
                                swipeContainerColor = OshoColors.SurfaceCardL1
                            ) {
                                OshoListBMixedRow(
                                    title = cleanEditorialTitle(ep.title),
                                    subtitle = subtitle,
                                    imageUrl = ep.imageUrl,
                                    sourceType = ep.sourceType,
                                    progressFraction = progFrac,
                                    isCurrent = isCur,
                                    isPlaying = isPlaying,
                                    onClick = {
                                        if (isCur) onTogglePlayPause()
                                        else onPlayAll(false, idx, ep.slug)
                                    },
                                    onLongClick = { trackMenuTarget = track },
                                    onMoreClick = { trackMenuTarget = track }
                                )
                            }
                        }
                        if (idx < displayedTracks.lastIndex) {
                            HorizontalDivider(
                                color = OshoColors.DividerHairline.copy(alpha = 0.45f),
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }

            if (recommendedForPlaylist.isNotEmpty() && !isReorderMode) {
                item(key = "pl_rec_spacer") { Spacer(modifier = Modifier.height(22.dp)) }
                item(key = "pl_rec_header") {
                    OshoSectionHeader(
                        title = "Recommended for this playlist",
                        actionLabel = "Search more",
                        onActionClick = { showAddTracksSheet = true }
                    )
                }
                itemsIndexed(recommendedForPlaylist, key = { _, recEp -> "plrec_${recEp.slug}" }) { _, recEp ->
                    val durLabel = if (recEp.durationMs > 0L) formatDuration(recEp.durationMs) else recEp.durationText
                    val sub = formatSpokenItemSubtitle(
                        slug = recEp.slug,
                        audioUrl = recEp.audioUrl,
                        seriesTitle = recEp.seriesTitle,
                        creatorName = recEp.seriesTitle,
                        episodeTitle = recEp.title,
                        tailMetric = durLabel
                    )
                    Surface(
                        color = OshoColors.SurfaceCardL1,
                        shape = RoundedCornerShape(OshoRadius.Card),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OshoSpacing.ScreenGutter, vertical = 4.dp)
                            .clip(RoundedCornerShape(OshoRadius.Card))
                            .clickable { onToggleEpisodeMembership(recEp) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DiscourseArtwork(
                                imageUrl = recEp.imageUrl,
                                sourceType = recEp.sourceType,
                                fallbackTitle = recEp.seriesTitle,
                                modifier = Modifier.size(44.dp),
                                cornerRadius = 8
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cleanEditorialTitle(recEp.title),
                                    color = OshoColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = sub,
                                    style = OshoTypography.meta,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(OshoColors.SurfaceControlTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add to playlist",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        // 3-slot detail top bar (48 dp Back, collapsed title, 48 dp More)
        if (!windowMetrics.useTwoPane) {
            CadenceDetailTopBar(
                title = pl.name,
                showCollapsedTitle = isScrolledPastHero,
                onBack = onBack,
                moreExpanded = showMenuSheet,
                onMoreClick = { showMenuSheet = true },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
        }
    }

    if (showAddTracksSheet) {
        PlaylistAddTracksSheet(
            playlistName = pl.name,
            existingSlugs = existingSlugs,
            suggestedTracks = recommendedForPlaylist,
            recentTracks = recentEpisodes,
            savedAndOfflineTracks = savedAndOfflineEpisodes,
            oshoArchiveTracks = oshoArchiveEpisodes,
            onSearchTracks = onSearchPickerTracks,
            onToggleEpisode = onToggleEpisodeMembership,
            onDismiss = { showAddTracksSheet = false }
        )
    }

    if (showEditDetailsSheet) {
        var draftName by remember(pl.playlistId) { mutableStateOf(pl.name) }
        var draftDesc by remember(pl.playlistId) { mutableStateOf(pl.description) }
        OshoBottomSheet(
            title = "Edit Playlist Details",
            onDismiss = { showEditDetailsSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OshoInlineSearchField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    placeholder = "Playlist name"
                )
                OshoInlineSearchField(
                    value = draftDesc,
                    onValueChange = { draftDesc = it },
                    placeholder = "Description or listening theme"
                )
                OshoPrimaryButton(
                    label = "Save Changes",
                    leadingIcon = Icons.Default.Check,
                    enabled = draftName.isNotBlank(),
                    onClick = {
                        onUpdateDetails(draftName.trim(), draftDesc.trim())
                        showEditDetailsSheet = false
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                )
            }
        }
    }

    if (showSortSheet) {
        OshoBottomSheet(
            title = "Sort Playlist Tracks",
            onDismiss = { showSortSheet = false }
        ) {
            listOf(
                "custom" to "Manage order",
                "added_desc" to "Recently Added",
                "title" to "Alphabetical (A–Z)",
                "duration" to "Shortest First",
                "unplayed_first" to "Unplayed Talks First"
            ).forEach { (key, label) ->
                OshoSheetOptionRow(
                    label = label,
                    icon = Icons.Default.SwapVert,
                    isSelected = pl.sortOrderMode == key,
                    onClick = {
                        onChangeSortMode(key)
                        showSortSheet = false
                    }
                )
            }
        }
    }

    if (showMenuSheet) {
        val talkWord = if (orderedTracks.size == 1) "talk" else "talks"
        OshoBottomSheet(
            title = pl.name,
            subtitle = "${orderedTracks.size} $talkWord",
            onDismiss = { showMenuSheet = false }
        ) {
            if (orderedTracks.isNotEmpty()) {
                Text(
                    text = "PLAYBACK",
                    style = CadenceTheme.typography.microLabel,
                    color = CadenceTheme.colors.textMuted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                OshoSheetOptionRow(
                    label = "Play all",
                    icon = Icons.Default.PlayArrow,
                    onClick = {
                        showMenuSheet = false
                        onPlayAll(false, 0, null)
                    }
                )
                OshoSheetOptionRow(
                    label = "Shuffle",
                    icon = Icons.Default.Shuffle,
                    onClick = {
                        showMenuSheet = false
                        onPlayAll(true, 0, null)
                    }
                )
                HorizontalDivider(color = CadenceTheme.colors.divider, thickness = 0.75.dp, modifier = Modifier.padding(vertical = 4.dp))
            }
            Text(
                text = "EDIT",
                style = CadenceTheme.typography.microLabel,
                color = CadenceTheme.colors.textMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
            OshoSheetOptionRow(
                label = "Add talks",
                icon = Icons.Default.Add,
                onClick = {
                    showMenuSheet = false
                    showAddTracksSheet = true
                }
            )
            OshoSheetOptionRow(
                label = "Edit details",
                icon = Icons.Default.Edit,
                onClick = {
                    showMenuSheet = false
                    showEditDetailsSheet = true
                }
            )
            if (orderedTracks.size > 1) {
                OshoSheetOptionRow(
                    label = if (isReorderMode) "Done reordering" else "Manage order",
                    icon = Icons.Default.DragHandle,
                    isSelected = isReorderMode,
                    onClick = {
                        isReorderMode = !isReorderMode
                        showMenuSheet = false
                    }
                )
            }
            OshoSheetOptionRow(
                label = if (isPinned) "Unpin from Library" else "Pin to Library",
                icon = Icons.Default.PushPin,
                isSelected = isPinned,
                onClick = {
                    onTogglePin()
                    showMenuSheet = false
                }
            )
            HorizontalDivider(color = CadenceTheme.colors.divider, thickness = 0.75.dp, modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = "OFFLINE & SHARING",
                style = CadenceTheme.typography.microLabel,
                color = CadenceTheme.colors.textMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
            OshoSheetOptionRow(
                label = "Download all",
                icon = Icons.Outlined.DownloadForOffline,
                onClick = {
                    onDownloadAll()
                    showMenuSheet = false
                }
            )
            OshoSheetOptionRow(
                label = "Share playlist",
                subtitle = "Copy link or share to open in Cadence",
                icon = Icons.Default.Share,
                onClick = {
                    showMenuSheet = false
                    onSharePlaylist()
                }
            )
            OshoSheetOptionRow(
                label = "Duplicate playlist",
                icon = Icons.Default.FileCopy,
                onClick = {
                    onDuplicatePlaylist()
                    showMenuSheet = false
                }
            )
            HorizontalDivider(color = CadenceTheme.colors.divider, thickness = 0.75.dp, modifier = Modifier.padding(vertical = 4.dp))
            OshoSheetOptionRow(
                label = "Delete playlist",
                icon = Icons.Default.DeleteOutline,
                destructive = true,
                onClick = {
                    showMenuSheet = false
                    confirmDelete = true
                }
            )
        }
    }

    trackMenuTarget?.let { track ->
        val ep = track.toDiscourseEpisode()
        OshoBottomSheet(
            title = cleanEditorialTitle(track.episodeTitle),
            subtitle = track.creatorName.ifBlank { track.seriesTitle },
            onDismiss = { trackMenuTarget = null }
        ) {
            OshoSheetOptionRow(
                label = "Play Next in Queue",
                icon = Icons.Default.PlayArrow,
                onClick = {
                    onAddToQueueNext(ep)
                    trackMenuTarget = null
                }
            )
            if (!downloadsMap.containsKey(ep.slug)) {
                OshoSheetOptionRow(
                    label = "Download Offline",
                    icon = Icons.Outlined.DownloadForOffline,
                    onClick = {
                        onDownloadSingle(ep)
                        trackMenuTarget = null
                    }
                )
            }
            if (track.seriesSlug.isNotBlank()) {
                OshoSheetOptionRow(
                    label = "Open Series / Channel",
                    icon = Icons.Default.LibraryMusic,
                    onClick = {
                        trackMenuTarget = null
                        onOpenSeries(
                            DiscourseSeries(
                                slug = track.seriesSlug,
                                title = track.seriesTitle.ifBlank { track.creatorName },
                                language = track.language,
                                episodeCount = 0,
                                imageUrl = track.imageUrl,
                                sourceType = ep.sourceType
                            )
                        )
                    }
                )
            }
            OshoSheetOptionRow(
                label = "Share Talk",
                icon = Icons.Default.Share,
                onClick = {
                    trackMenuTarget = null
                    onShareTrack(ep)
                }
            )
            OshoSheetOptionRow(
                label = "Remove from Playlist",
                icon = Icons.Default.DeleteOutline,
                destructive = true,
                onClick = {
                    onRemoveTrack(track.id)
                    trackMenuTarget = null
                }
            )
        }
    }

    if (confirmDelete) {
        OshoConfirmSheet(
            title = "Delete Playlist?",
            message = "Remove \"${pl.name}\" and its track list? You can tap Undo right after.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmDelete = false
                onDeletePlaylist()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}
