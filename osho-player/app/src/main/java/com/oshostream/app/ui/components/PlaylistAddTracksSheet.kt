package com.oshostream.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoRadius
import com.oshostream.app.ui.theme.OshoSpacing
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.cleanEditorialTitle
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatSpokenItemSubtitle
import kotlinx.coroutines.delay

@Composable
fun PlaylistAddTracksSheet(
    playlistName: String,
    existingSlugs: Set<String>,
    suggestedTracks: List<DiscourseEpisode>,
    recentTracks: List<DiscourseEpisode>,
    savedAndOfflineTracks: List<DiscourseEpisode>,
    oshoArchiveTracks: List<DiscourseEpisode>,
    onSearchTracks: suspend (String) -> List<DiscourseEpisode>,
    onToggleEpisode: (DiscourseEpisode) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeBucket by remember { mutableStateOf("suggested") }
    var searchResults by remember { mutableStateOf<List<DiscourseEpisode>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableStateOf(0) }

    LaunchedEffect(searchQuery, retryTick) {
        val clean = searchQuery.trim()
        if (clean.length < 2) {
            searchResults = emptyList()
            isSearching = false
            searchError = null
            return@LaunchedEffect
        }
        isSearching = true
        searchError = null
        delay(260L)
        val res = runCatching { onSearchTracks(clean) }
        res.onSuccess { list ->
            searchResults = list
        }.onFailure {
            searchResults = emptyList()
            searchError = "Could not search talks right now."
        }
        isSearching = false
    }

    val displayedTracks = remember(
        searchQuery,
        searchResults,
        activeBucket,
        suggestedTracks,
        recentTracks,
        savedAndOfflineTracks,
        oshoArchiveTracks
    ) {
        if (searchQuery.trim().length >= 2) {
            searchResults
        } else {
            when (activeBucket) {
                "recent" -> recentTracks
                "saved" -> savedAndOfflineTracks
                "osho" -> oshoArchiveTracks
                else -> suggestedTracks
            }
        }
    }

    OshoBottomSheet(
        title = "Add to $playlistName",
        subtitle = "${existingSlugs.size} talk${if (existingSlugs.size == 1) "" else "s"} in playlist",
        scrollableBody = false,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                CadencePrimaryButton(
                    label = "Done",
                    icon = Icons.Default.Check,
                    onClick = onDismiss
                )
            }
        },
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OshoInlineSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Search talks, books or speakers...",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            if (searchQuery.trim().length == 1) {
                Text(
                    text = "Type at least 2 characters to search",
                    color = OshoColors.TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }

            if (searchQuery.trim().length < 2) {
                OshoFilterChipRow(
                    items = listOf(
                        "suggested" to "Suggested",
                        "recent" to "Recent",
                        "saved" to "Downloads",
                        "osho" to "Discourses"
                    ),
                    selectedKey = activeBucket,
                    onSelect = { activeBucket = it },
                    tintedSecondary = true
                )
            }

            when {
                isSearching -> {
                    if (rememberDelayedSkeletonVisible(pending = true)) {
                        CadenceSkeletonMediaList(
                            count = 5,
                            variant = SkeletonMediaVariant.TALK,
                            showActionSlot = true
                        )
                    } else {
                        Spacer(modifier = Modifier.height(220.dp))
                    }
                }

                searchError != null -> {
                    OshoEmptyState(
                        icon = Icons.Default.Search,
                        title = "Search failed",
                        subtitle = searchError ?: "Could not search talks right now.",
                        actionLabel = "Retry",
                        onActionClick = { retryTick++ }
                    )
                }

                displayedTracks.isEmpty() -> {
                    OshoEmptyState(
                        icon = Icons.Default.Search,
                        title = if (searchQuery.trim().length >= 2) "No talks found" else "Nothing here yet",
                        subtitle = if (searchQuery.trim().length >= 2) {
                            "Try a different speaker, book title, or topic."
                        } else {
                            "Use the search bar above to find any discourse, audiobook, or podcast."
                        }
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(displayedTracks, key = { "pick_${it.slug}" }) { ep ->
                            val isAdded = ep.slug in existingSlugs
                            val durLabel = if (ep.durationMs > 0L) formatDuration(ep.durationMs) else ep.durationText
                            val subtitle = formatSpokenItemSubtitle(
                                slug = ep.slug,
                                audioUrl = ep.audioUrl,
                                seriesTitle = ep.seriesTitle,
                                creatorName = ep.seriesTitle,
                                episodeTitle = ep.title,
                                tailMetric = durLabel
                            )
                            val rowShape = RoundedCornerShape(OshoRadius.Card)
                            Surface(
                                color = if (isAdded) OshoColors.SurfaceElevatedL2 else OshoColors.SurfaceCardL1,
                                shape = rowShape,
                                border = if (isAdded) {
                                    BorderStroke(0.75.dp, OshoColors.AccentGlow.copy(alpha = 0.45f))
                                } else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .clickable { onToggleEpisode(ep) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DiscourseArtwork(
                                        imageUrl = ep.imageUrl,
                                        sourceType = ep.sourceType,
                                        fallbackTitle = ep.seriesTitle.ifBlank { ep.title },
                                        modifier = Modifier.size(44.dp),
                                        cornerRadius = 8
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cleanEditorialTitle(ep.title),
                                            color = if (isAdded) OshoColors.AccentGlow else OshoColors.TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = subtitle,
                                            style = OshoTypography.meta,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(if (isAdded) OshoColors.AccentPrimary else OshoColors.SurfaceControlTint),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isAdded) Icons.Default.Check else Icons.Default.Add,
                                            contentDescription = if (isAdded) "Added" else "Add to playlist",
                                            tint = if (isAdded) OshoColors.OnPrimaryTeal else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(12.dp)) }
                    }
                }
            }
        }
    }
}
