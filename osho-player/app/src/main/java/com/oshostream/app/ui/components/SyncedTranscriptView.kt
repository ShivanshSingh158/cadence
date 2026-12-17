package com.oshostream.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oshostream.app.data.model.SyncLine
import com.oshostream.app.data.model.SyncedTranscript
import com.oshostream.app.player.PlaybackTickState
import com.oshostream.app.ui.theme.*
import com.oshostream.app.ui.util.formatDuration
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal fun findActiveLineIndex(lines: List<SyncLine>, posMs: Long): Int {
    if (lines.isEmpty()) return -1
    var low = 0
    var high = lines.lastIndex
    var ans = 0
    while (low <= high) {
        val mid = (low + high) ushr 1
        val line = lines[mid]
        if (posMs < line.startMs) {
            high = mid - 1
        } else if (posMs <= line.endMs) {
            return mid
        } else {
            ans = mid
            low = mid + 1
        }
    }
    return ans
}

/**
 * Resolves the exact active single-line caption phrase for [posMs], breaking long cues cleanly
 * at word/punctuation boundaries so live overlay captions fit one line without truncation.
 */
internal fun resolveSingleLineLiveCaption(
    lines: List<SyncLine>,
    posMs: Long,
    maxChars: Int = 34
): String? {
    if (lines.isEmpty()) return null
    val idx = findActiveLineIndex(lines, posMs)
    if (idx !in lines.indices) return null
    val line = lines[idx]
    if (posMs < line.startMs - 200L || posMs > line.endMs + 1200L) return null

    var cleanText = line.text.replace(Regex("\\s+"), " ").trim()
    if (cleanText.isBlank()) return null

    // Defensive deduplication if an already-cached rolling line repeated the previous line
    if (idx > 0) {
        val prevWords = lines[idx - 1].text.replace(Regex("\\s+"), " ").trim().split(' ').filter { it.isNotBlank() }
        val curWords = cleanText.split(' ').filter { it.isNotBlank() }
        val maxOverlap = minOf(prevWords.size, curWords.size)
        var overlap = 0
        for (k in maxOverlap downTo 2) {
            var matches = true
            for (j in 0 until k) {
                if (!prevWords[prevWords.size - k + j].equals(curWords[j], ignoreCase = true)) {
                    matches = false
                    break
                }
            }
            if (matches) {
                overlap = k
                break
            }
        }
        if (overlap in 2 until curWords.size) {
            cleanText = curWords.drop(overlap).joinToString(" ")
        }
    }
    if (cleanText.length <= maxChars) return cleanText

    // Word-timed live phrase selection
    val liveWords = line.words
    if (liveWords.isNotEmpty()) {
        val wordChunks = mutableListOf<Pair<String, LongRange>>()
        val cur = mutableListOf<com.oshostream.app.data.model.SyncWord>()
        var len = 0
        for (w in liveWords) {
            val add = if (cur.isEmpty()) w.text.length else w.text.length + 1
            val endsClause = cur.lastOrNull()?.text?.lastOrNull() in setOf('.', '?', '!', '।', ',', ';', ':')
            if (cur.isNotEmpty() && (len + add > maxChars || (len >= 16 && endsClause))) {
                wordChunks.add(cur.joinToString(" ") { it.text } to (cur.first().startMs..cur.last().endMs))
                cur.clear()
                len = 0
            }
            cur.add(w)
            len += if (cur.size == 1) w.text.length else w.text.length + 1
        }
        if (cur.isNotEmpty()) {
            wordChunks.add(cur.joinToString(" ") { it.text } to (cur.first().startMs..cur.last().endMs))
        }
        val activeWordIdx = wordChunks.indexOfLast { posMs >= it.second.first }.coerceAtLeast(0)
        return wordChunks[activeWordIdx].first
    }

    // Proportional single-line chunk selection
    val tokens = cleanText.split(' ').filter { it.isNotBlank() }
    if (tokens.isEmpty()) return null
    val chunks = mutableListOf<String>()
    val buf = StringBuilder()
    for (tok in tokens) {
        val add = if (buf.isEmpty()) tok.length else tok.length + 1
        val curStr = buf.toString()
        val endsClause = curStr.lastOrNull() in setOf('.', '?', '!', '।', ',', ';', ':')
        if (buf.isNotEmpty() && (buf.length + add > maxChars || (buf.length >= 16 && endsClause))) {
            chunks.add(curStr)
            buf.clear()
        }
        if (buf.isNotEmpty()) buf.append(' ')
        buf.append(tok)
    }
    if (buf.isNotEmpty()) chunks.add(buf.toString())
    if (chunks.size == 1) return chunks[0]

    val totalChars = chunks.sumOf { it.length.coerceAtLeast(1) }.toFloat()
    val frac = ((posMs - line.startMs).toFloat() / (line.endMs - line.startMs).coerceAtLeast(1L)).coerceIn(0f, 0.999f)
    val targetChar = frac * totalChars
    var acc = 0f
    for (chunk in chunks) {
        acc += chunk.length.coerceAtLeast(1)
        if (targetChar <= acc) return chunk
    }
    return chunks.last()
}

@Composable
fun SyncedTranscriptView(
    transcript: SyncedTranscript?,
    isLoading: Boolean,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
    positionMs: Long = 0L,
    playbackTicks: StateFlow<PlaybackTickState>? = null,
    onSeekToLine: (Long) -> Unit,
    onCalibrateLine: (Int) -> Unit,
    onShareLineQuote: (String) -> Unit = {},
    onShareStyledLineQuote: ((quote: String, accentTopHex: Int, accentGlowHex: Int) -> Unit)? = null,
    onGenerateAiTranscript: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var autoScrollEnabled by remember { mutableStateOf(true) }
    var selectQuoteMode by remember { mutableStateOf(false) }
    var transcriptFilterQuery by remember { mutableStateOf("") }
    var showTranscriptFilter by remember { mutableStateOf(false) }
    val selectedLineIndices = remember { mutableStateListOf<Int>() }
    var quoteThemeIndex by remember { mutableIntStateOf(0) }
    val quoteThemes = remember {
        listOf(
            Triple("Obsidian", 0xFF161818.toInt(), 0xFF5EEAD4.toInt()),
            Triple("Teal", 0xFF113533.toInt(), 0xFF14B8A6.toInt()),
            Triple("Dawn", 0xFF2B1C18.toInt(), 0xFFF5B041.toInt())
        )
    }
    val tickPos: Long? = null
    val effectivePosMs = positionMs

    // Detect manual user scroll so we don't fight their finger while reading ahead
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            autoScrollEnabled = false
        }
    }

    val activeIndex by produceState(
        initialValue = remember(transcript, positionMs) {
            findActiveLineIndex(transcript?.lines ?: emptyList(), positionMs)
        },
        key1 = transcript,
        key2 = playbackTicks
    ) {
        val lines = transcript?.lines ?: emptyList()
        if (lines.isEmpty()) {
            value = -1
            return@produceState
        }
        if (playbackTicks != null) {
            playbackTicks
                .map { findActiveLineIndex(lines, it.positionMs) }
                .distinctUntilChanged()
                .collect { value = it }
        } else {
            value = findActiveLineIndex(lines, positionMs)
        }
    }
    LaunchedEffect(positionMs, transcript, playbackTicks) {
        if (playbackTicks == null) {
            // Active index refreshes automatically via snapshot state when ticks are null
        }
    }

    val displayedLines = remember(transcript?.lines, transcriptFilterQuery) {
        val lines = transcript?.lines ?: emptyList()
        val q = transcriptFilterQuery.trim()
        if (q.isBlank()) lines.mapIndexed { idx, line -> idx to line }
        else lines.mapIndexedNotNull { idx, line ->
            if (line.text.contains(q, ignoreCase = true)) idx to line else null
        }
    }

    var didInitialScroll by remember(transcript?.episodeSlug) { mutableStateOf(false) }

    LaunchedEffect(activeIndex, autoScrollEnabled, displayedLines, transcriptFilterQuery, selectQuoteMode) {
        val shouldFollow = autoScrollEnabled &&
            transcriptFilterQuery.isBlank() &&
            !selectQuoteMode &&
            activeIndex >= 0
        if (shouldFollow) {
            val visibleIdx = displayedLines.indexOfFirst { it.first == activeIndex }
            if (visibleIdx >= 0) {
                val targetIdx = (visibleIdx - 1).coerceAtLeast(0)
                runCatching {
                    if (!didInitialScroll) {
                        didInitialScroll = true
                        listState.scrollToItem(index = targetIdx)
                    } else {
                        listState.animateScrollToItem(index = targetIdx)
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            isLoading -> {
                if (rememberDelayedSkeletonVisible(pending = true)) {
                    CadenceSkeletonTranscriptLines(count = 6)
                }
            }
            !errorMessage.isNullOrBlank() && (transcript == null || transcript.lines.isEmpty()) -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = errorMessage,
                            color = TextSecondary,
                            fontSize = 14.sp
                        )
                        if (onRetry != null) {
                            Surface(
                                color = OshoColors.AccentPrimary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onRetry() }
                            ) {
                                Text(
                                    text = "Retry",
                                    color = OshoColors.CanvasObsidian,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
            transcript == null || transcript.lines.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Transcript unavailable • No verified captions or notes yet.",
                            color = TextSecondary,
                            fontSize = 14.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (onRetry != null) {
                                Surface(
                                    color = OshoColors.SurfaceControlTint,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(0.75.dp, OshoColors.DividerHairline, CircleShape)
                                        .clickable { onRetry() }
                                ) {
                                    Text(
                                        text = "Retry",
                                        color = OshoColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                    )
                                }
                            }
                            if (onGenerateAiTranscript != null) {
                                Surface(
                                    color = OshoColors.AccentGlowSoft,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(0.75.dp, OshoColors.AccentPrimary.copy(alpha = 0.55f), CircleShape)
                                        .clickable { onGenerateAiTranscript() }
                                ) {
                                    Text(
                                        text = "Generate Offline Transcript",
                                        color = GlacierSky,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Status header badge
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val prov = transcript.provenance
                        Surface(
                            color = (if (prov.isVerified) SpotifyGreen else AccentAmber).copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                text = when (prov) {
                                    com.oshostream.app.data.model.TranscriptProvenance.WORD_ALIGNED -> prov.badgeLabel
                                    com.oshostream.app.data.model.TranscriptProvenance.OFFICIAL_CAPTIONS -> prov.badgeLabel
                                    com.oshostream.app.data.model.TranscriptProvenance.GENERATED_NOTES -> prov.badgeLabel
                                },
                                color = if (prov.isVerified) SpotifyGreen else AccentAmber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = if (showTranscriptFilter) OshoColors.AccentPrimary else OshoColors.SurfaceControlTint,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        showTranscriptFilter = !showTranscriptFilter
                                        if (!showTranscriptFilter) transcriptFilterQuery = ""
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Find inside captions",
                                        tint = if (showTranscriptFilter) OshoColors.CanvasObsidian else GlacierSky,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Surface(
                                color = if (selectQuoteMode) OshoColors.AccentPrimary else OshoColors.SurfaceControlTint,
                                shape = CircleShape,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        selectQuoteMode = !selectQuoteMode
                                        if (!selectQuoteMode) selectedLineIndices.clear()
                                    }
                            ) {
                                Text(
                                    text = if (selectQuoteMode) "Done" else "Quote",
                                    color = if (selectQuoteMode) OshoColors.CanvasObsidian else GlacierSky,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    if (showTranscriptFilter) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(OshoColors.SurfaceControlTint)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(15.dp))
                            BasicTextField(
                                value = transcriptFilterQuery,
                                onValueChange = { transcriptFilterQuery = it },
                                singleLine = true,
                                cursorBrush = SolidColor(Color.White),
                                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                                modifier = Modifier.weight(1f),
                                decorationBox = { inner ->
                                    if (transcriptFilterQuery.isEmpty()) {
                                        Text("Find phrase in talk...", color = TextSecondary, fontSize = 13.sp)
                                    }
                                    inner()
                                }
                            )
                            if (transcriptFilterQuery.isNotBlank()) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "Clear filter",
                                    tint = TextSecondary,
                                    modifier = Modifier
                                        .size(15.dp)
                                        .clickable { transcriptFilterQuery = "" }
                                )
                            }
                        }
                    }

                    if (displayedLines.isEmpty() && transcriptFilterQuery.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "No matching lines",
                                    color = TextSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Surface(
                                    color = OshoColors.SurfaceControlTint,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(0.75.dp, OshoColors.DividerHairline, CircleShape)
                                        .clickable { transcriptFilterQuery = "" }
                                ) {
                                    Text(
                                        text = "Clear",
                                        color = OshoColors.TextPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 36.dp)
                        ) {
                        itemsIndexed(displayedLines, key = { _, pair -> "${pair.first}_${pair.second.startMs}" }) { _, (index, line) ->
                            val isActive = index == activeIndex
                            val isPast = index < activeIndex
                            val isSelectedLine = selectedLineIndices.contains(index)
                            val scale = 1f
                            val alpha = when {
                                selectQuoteMode && isSelectedLine -> 1f
                                isActive -> 1f
                                isPast -> 0.48f
                                else -> 0.72f
                            }

                            TranscriptLineRow(
                                line = line,
                                isActive = isActive,
                                isSelectedForQuote = isSelectedLine,
                                isWordAligned = transcript.isWordAligned,
                                highlightQuery = transcriptFilterQuery.trim(),
                                positionMs = positionMs,
                                playbackTicks = if (isActive) playbackTicks else null,
                                alpha = alpha,
                                scale = scale,
                                onSeek = {
                                    if (selectQuoteMode) {
                                        if (isSelectedLine) selectedLineIndices.remove(index)
                                        else if (selectedLineIndices.size < 4) selectedLineIndices.add(index)
                                    } else {
                                        onSeekToLine(line.startMs)
                                    }
                                },
                                onCalibrate = {
                                    onCalibrateLine(index)
                                    autoScrollEnabled = true
                                },
                                onShareQuote = { onShareLineQuote(line.text) }
                            )
                        }
                    }
                    }
                }

                if (selectQuoteMode && selectedLineIndices.isNotEmpty()) {
                    val activeQuoteTheme = quoteThemes[quoteThemeIndex.coerceIn(0, quoteThemes.lastIndex)]
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .border(0.7.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .clip(CircleShape)
                            .background(OshoColors.SurfaceSheetL3)
                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quoteThemes.forEachIndexed { tIdx, (_, topHex, glowHex) ->
                            val isChosen = tIdx == quoteThemeIndex
                            Box(
                                modifier = Modifier
                                    .size(if (isChosen) 22.dp else 18.dp)
                                    .clip(CircleShape)
                                    .background(Color(topHex))
                                    .border(
                                        width = if (isChosen) 2.dp else 1.dp,
                                        color = if (isChosen) Color(glowHex) else Color.White.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                                    .clickable { quoteThemeIndex = tIdx }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(OshoColors.AccentPrimary)
                                .clickable {
                                    val combined = selectedLineIndices.sorted()
                                        .mapNotNull { transcript.lines.getOrNull(it)?.text }
                                        .joinToString(" ")
                                    if (combined.isNotBlank()) {
                                        val themed = onShareStyledLineQuote
                                        if (themed != null) {
                                            themed(combined, activeQuoteTheme.second, activeQuoteTheme.third)
                                        } else {
                                            onShareLineQuote(combined)
                                        }
                                    }
                                    selectQuoteMode = false
                                    selectedLineIndices.clear()
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = OshoColors.CanvasObsidian, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Share ${selectedLineIndices.size} Selected Line(s)",
                                color = OshoColors.CanvasObsidian,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else if (!autoScrollEnabled && activeIndex >= 0 && transcriptFilterQuery.isBlank()) {
                    val activeVisibleIdx = displayedLines.indexOfFirst { it.first == activeIndex }
                    if (activeVisibleIdx >= 0) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp)
                                .border(0.6.dp, OshoColors.DividerHairline, CircleShape)
                                .clip(CircleShape)
                                .background(OshoColors.SurfaceElevatedL2)
                                .clickable {
                                    autoScrollEnabled = true
                                    scope.launch {
                                        listState.animateScrollToItem((activeVisibleIdx - 1).coerceAtLeast(0))
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, tint = OshoColors.AccentGlow, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Follow audio", color = OshoColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TranscriptLineRow(
    line: SyncLine,
    isActive: Boolean,
    isSelectedForQuote: Boolean = false,
    isWordAligned: Boolean,
    highlightQuery: String = "",
    positionMs: Long,
    playbackTicks: StateFlow<PlaybackTickState>? = null,
    alpha: Float,
    scale: Float,
    onSeek: () -> Unit,
    onCalibrate: () -> Unit,
    onShareQuote: () -> Unit
) {
    val liveWordPos = if (isActive && playbackTicks != null) {
        playbackTicks.collectAsStateWithLifecycle().value.positionMs
    } else positionMs
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(alpha)
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    isSelectedForQuote -> OshoColors.AccentGlowSoft
                    isActive -> OshoColors.SurfaceElevatedL2
                    else -> OshoColors.SurfaceCardL1
                }
            )
            .combinedClickable(
                onClick = onSeek,
                onLongClick = onShareQuote
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (isWordAligned && isActive && line.words.isNotEmpty()) {
                val annotated = buildAnnotatedString {
                    line.words.forEachIndexed { idx, w ->
                        val spoken = liveWordPos >= w.startMs
                        val activeWord = liveWordPos in w.startMs..w.endMs
                        val color = when {
                            activeWord -> GlacierSky
                            spoken -> TextPrimary
                            else -> GlacierIce.copy(alpha = 0.52f)
                        }
                        withStyle(
                            SpanStyle(
                                color = color,
                                background = if (activeWord) GlacierSky.copy(alpha = 0.16f) else Color.Transparent,
                                fontWeight = if (activeWord || spoken) FontWeight.Bold else FontWeight.Medium
                            )
                        ) {
                            append(w.text)
                        }
                        if (idx != line.words.lastIndex) append(" ")
                    }
                }
                Text(text = annotated, fontSize = 18.sp, lineHeight = 27.sp)
            } else if (isActive && line.text.contains(' ') && line.endMs > line.startMs) {
                // Smooth SimpMusic-style proportional word sweep even for line-timed WebVTT/Osho transcripts
                val words = remember(line.text) { line.text.split(Regex("\\s+")).filter { it.isNotBlank() } }
                val totalChars = remember(words) { words.sumOf { it.length }.coerceAtLeast(1) }
                val progress = ((liveWordPos - line.startMs).toFloat() / (line.endMs - line.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                val litCharBudget = (progress * totalChars).toInt()
                val annotated = buildAnnotatedString {
                    var cursorChars = 0
                    words.forEachIndexed { idx, word ->
                        val wEnd = cursorChars + word.length
                        val spoken = cursorChars <= litCharBudget
                        val isCurrentWord = litCharBudget in cursorChars until wEnd
                        withStyle(
                            SpanStyle(
                                color = when {
                                    isCurrentWord -> GlacierSky
                                    spoken -> GlacierWhite
                                    else -> GlacierIce.copy(alpha = 0.56f)
                                },
                                fontWeight = if (isCurrentWord || spoken) FontWeight.Bold else FontWeight.Medium
                            )
                        ) {
                            append(word)
                        }
                        if (idx != words.lastIndex) append(" ")
                        cursorChars = wEnd
                    }
                }
                Text(text = annotated, fontSize = 18.sp, lineHeight = 27.sp)
            } else {
                val baseColor = if (isActive) GlacierWhite else GlacierWhite.copy(alpha = 0.85f)
                if (highlightQuery.isNotBlank()) {
                    val annotatedMatch = remember(line.text, highlightQuery, baseColor) {
                        buildAnnotatedString {
                            val lower = line.text.lowercase()
                            val needle = highlightQuery.lowercase()
                            var start = 0
                            while (true) {
                                val hit = lower.indexOf(needle, startIndex = start)
                                if (hit < 0) {
                                    withStyle(SpanStyle(color = baseColor)) { append(line.text.substring(start)) }
                                    break
                                }
                                if (hit > start) {
                                    withStyle(SpanStyle(color = baseColor)) { append(line.text.substring(start, hit)) }
                                }
                                withStyle(
                                    SpanStyle(
                                        color = OshoColors.CanvasObsidian,
                                        background = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                ) {
                                    append(line.text.substring(hit, hit + needle.length))
                                }
                                start = hit + needle.length
                            }
                        }
                    }
                    Text(
                        text = annotatedMatch,
                        fontSize = if (isActive) 18.sp else 16.sp,
                        lineHeight = if (isActive) 27.sp else 24.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                    )
                } else {
                    Text(
                        text = line.text,
                        color = baseColor,
                        fontSize = if (isActive) 18.sp else 16.sp,
                        lineHeight = if (isActive) 27.sp else 24.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatDuration(line.startMs),
                color = if (isActive) AccentAmber else TextSecondary,
                fontSize = 11.sp
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            CadenceIconButton(
                icon = Icons.Default.Share,
                contentDescription = "Share Quote Card",
                onClick = onShareQuote,
                tint = TextSecondary,
                iconSize = 16.dp
            )
            if (!isWordAligned) {
                CadenceIconButton(
                    icon = Icons.Default.Sync,
                    contentDescription = "Sync this line to current time",
                    onClick = onCalibrate,
                    tint = TextSecondary,
                    iconSize = 16.dp
                )
            }
        }
    }
}
