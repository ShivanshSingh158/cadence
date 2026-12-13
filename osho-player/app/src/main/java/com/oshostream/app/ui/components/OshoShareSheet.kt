package com.oshostream.app.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.data.remote.SharedPlaylistPreview
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoRadius
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.QuoteCardSharer
import com.oshostream.app.ui.util.ShareLinkBuilder
import com.oshostream.app.ui.util.ShareTarget
import com.oshostream.app.ui.util.cleanEditorialTitle
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatNonRepeatingSubtitle

@Composable
fun OshoShareSheet(
    target: ShareTarget,
    resolvedUrl: String,
    isPreparingLink: Boolean,
    onDismiss: () -> Unit,
    onCopiedMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val epTarget = target as? ShareTarget.EpisodeTarget
    val plTarget = target as? ShareTarget.PlaylistTarget
    val canTimestamp = epTarget != null && epTarget.currentPositionMs >= 5_000L
    // Do not expose listening timestamp by default unless opted in.
    var includeTimestamp by remember(target) { mutableStateOf(false) }

    val activeUrl = remember(target, resolvedUrl, includeTimestamp) {
        if (epTarget != null) {
            ShareLinkBuilder.buildEpisodeShareUrl(epTarget, includeTimestamp = includeTimestamp)
        } else {
            resolvedUrl
        }
    }

    val previewCreator = remember(target) {
        when (target) {
            is ShareTarget.PlaylistTarget -> listOfNotNull(
                "${target.tracks.size} talk${if (target.tracks.size == 1) "" else "s"}",
                target.creator.takeIf { it.isNotBlank() && it != "Cadence Listener" }
            ).joinToString(" • ")
            is ShareTarget.MixTarget -> "${target.seedSlugs.size} curated series"
            else -> target.creator.ifBlank { "Cadence" }
        }
    }

    val shareTextBody = remember(target, activeUrl) {
        val cleanTitle = cleanEditorialTitle(target.title)
        val cleanCreator = target.creator.trim()
        buildString {
            append(cleanTitle)
            if (cleanCreator.isNotBlank() && !cleanCreator.equals(cleanTitle, ignoreCase = true)) {
                append(" — ")
                append(cleanCreator)
            }
            if (epTarget != null && includeTimestamp && epTarget.currentPositionMs >= 5_000L) {
                append(" (at ${formatDuration(epTarget.currentPositionMs)})")
            }
            append("\nListen on Cadence:\n")
            append(activeUrl)
        }
    }

    OshoBottomSheet(
        title = "Share",
        subtitle = "Opens directly inside Cadence",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = OshoColors.SurfaceCardL1,
                shape = RoundedCornerShape(OshoRadius.Card),
                border = BorderStroke(0.8.dp, OshoColors.DividerHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (target.imageUrls.filterNotNull().distinct().size >= 2) {
                        OshoCollageArtwork(
                            imageUrls = target.imageUrls,
                            fallbackTitle = target.title,
                            sourceType = target.sourceType,
                            modifier = Modifier.size(60.dp),
                            cornerRadius = 10
                        )
                    } else {
                        DiscourseArtwork(
                            imageUrl = target.imageUrls.firstOrNull(),
                            sourceType = target.sourceType,
                            fallbackTitle = target.title,
                            modifier = Modifier.size(60.dp),
                            cornerRadius = 10
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = target.kindLabel,
                            color = OshoColors.AccentGlow,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp
                        )
                        Text(
                            text = cleanEditorialTitle(target.title),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = previewCreator,
                            style = OshoTypography.meta,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (canTimestamp && epTarget != null) {
                Surface(
                    color = OshoColors.SurfaceControlTint,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .toggleable(
                            value = includeTimestamp,
                            role = Role.Switch,
                            onValueChange = { includeTimestamp = it }
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Start at current position",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Jumps directly to ${formatDuration(epTarget.currentPositionMs)} on tap",
                                style = OshoTypography.meta
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = includeTimestamp,
                            onCheckedChange = null,
                            colors = oshoSwitchColors()
                        )
                    }
                }
            }

            Surface(
                color = OshoColors.SurfaceControlTint.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = null,
                        tint = OshoColors.AccentGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isPreparingLink) "Preparing shareable link..." else activeUrl,
                        color = OshoColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (!isPreparingLink && plTarget != null && plTarget.tracks.size > 20 && activeUrl.contains("d=")) {
                Text(
                    text = "Portable fallback link includes the first 20 of ${plTarget.tracks.size} talks (sign in or try again for a full snapshot).",
                    color = OshoColors.TextSecondary,
                    fontSize = 11.5.sp
                )
            }

            OshoPrimaryButton(
                label = "Share Link via...",
                leadingIcon = Icons.Default.Share,
                enabled = !isPreparingLink && activeUrl.isNotBlank(),
                onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, cleanEditorialTitle(target.title))
                        putExtra(Intent.EXTRA_TEXT, shareTextBody)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share via Cadence"))
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OshoActionPill(
                    label = "Copy Link",
                    icon = Icons.Default.ContentCopy,
                    filled = false,
                    enabled = !isPreparingLink && activeUrl.isNotBlank(),
                    onClick = {
                        clipboard.setText(AnnotatedString(activeUrl))
                        onCopiedMessage("Link copied to clipboard")
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                if (epTarget != null) {
                    OshoActionPill(
                        label = "Quote Card",
                        icon = Icons.Default.FormatQuote,
                        filled = false,
                        onClick = {
                            val snippet = epTarget.initialQuoteSnippet.ifBlank { cleanEditorialTitle(epTarget.title) }
                            val sub = if (includeTimestamp && epTarget.currentPositionMs >= 5_000L) {
                                "${epTarget.creator} • ${formatDuration(epTarget.currentPositionMs)}"
                            } else {
                                epTarget.creator
                            }
                            QuoteCardSharer.shareQuoteImage(
                                context = context,
                                quote = snippet,
                                episodeTitle = cleanEditorialTitle(epTarget.title),
                                seriesTitle = sub,
                                creatorName = epTarget.creator.ifBlank { "Cadence" },
                                shareUrl = activeUrl
                            )
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
fun SharedPlaylistPreviewSheet(
    preview: SharedPlaylistPreview,
    onDismiss: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onShufflePlay: () -> Unit,
    onSaveToLibrary: () -> Unit
) {
    val collageUrls = remember(preview) {
        val urls = preview.tracks.mapNotNull { it.imageUrl?.takeIf(String::isNotBlank) }.distinct()
        if (urls.isNotEmpty()) urls.take(4) else listOfNotNull(preview.coverUrl?.takeIf(String::isNotBlank))
    }
    OshoBottomSheet(
        title = cleanEditorialTitle(preview.title),
        subtitle = "Shared playlist by ${preview.creatorLabel} • ${preview.tracks.size} talks",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OshoCollageArtwork(
                    imageUrls = collageUrls,
                    fallbackTitle = preview.title,
                    cornerRadius = 10,
                    modifier = Modifier.size(64.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (preview.description.isNotBlank()) {
                        Text(
                            text = preview.description,
                            color = OshoColors.TextSecondary,
                            fontSize = 12.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (preview.isFromCloud) "Synced cloud snapshot" else "Compact portable playlist link",
                        color = OshoColors.TextTertiary,
                        fontSize = 11.5.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OshoActionPill(
                    label = "Play",
                    icon = Icons.Default.PlayArrow,
                    filled = true,
                    onClick = { onPlayTrack(0) }
                )
                OshoActionPill(
                    label = "Shuffle",
                    icon = Icons.Default.Shuffle,
                    filled = false,
                    onClick = onShufflePlay
                )
                OshoActionPill(
                    label = "Save",
                    icon = Icons.Default.LibraryAdd,
                    filled = false,
                    onClick = onSaveToLibrary
                )
            }

            if (preview.tracks.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp)
                ) {
                    itemsIndexed(
                        items = preview.tracks,
                        key = { idx, ep -> "${idx}_${ep.slug}" }
                    ) { idx, ep ->
                        OshoListBMixedRow(
                            title = ep.title,
                            subtitle = formatNonRepeatingSubtitle(
                                ep.title,
                                ep.seriesTitle,
                                "Talk",
                                if (ep.durationMs > 0L) formatDuration(ep.durationMs) else ep.durationText
                            ),
                            imageUrl = ep.imageUrl ?: ep.channelAvatarUrl,
                            sourceType = inferSourceTypeFromSlug(ep.slug, ep.sourceType),
                            trailingIcon = Icons.Default.PlayArrow,
                            onClick = { onPlayTrack(idx) },
                            onTrailingClick = { onPlayTrack(idx) }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
