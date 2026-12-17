package com.oshostream.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.data.remote.SharedPlaylistPreview
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.theme.rememberDynamicArtworkColors
import com.oshostream.app.ui.util.ShareCardAspect
import com.oshostream.app.ui.util.ShareCardExporter
import com.oshostream.app.ui.util.ShareCardMode
import com.oshostream.app.ui.util.ShareCardTheme
import com.oshostream.app.ui.util.ShareLinkBuilder
import com.oshostream.app.ui.util.ShareTarget
import com.oshostream.app.ui.util.cleanEditorialTitle
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatNonRepeatingSubtitle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OshoShareSheet(
    target: ShareTarget,
    resolvedUrl: String,
    isPreparingLink: Boolean,
    initialMode: ShareCardMode = ShareCardMode.COVER,
    onDismiss: () -> Unit,
    onCopiedMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val colors = CadenceTheme.colors

    val epTarget = target as? ShareTarget.EpisodeTarget
    val plTarget = target as? ShareTarget.PlaylistTarget
    val canQuote = epTarget != null
    val canTimestamp = epTarget != null && epTarget.currentPositionMs >= 5_000L

    var cardMode by remember(target, initialMode) {
        mutableStateOf(if (canQuote && initialMode == ShareCardMode.QUOTE) ShareCardMode.QUOTE else ShareCardMode.COVER)
    }
    var cardTheme by remember(target) { mutableStateOf(ShareCardTheme.ARTWORK) }
    var includeTimestamp by remember(target) { mutableStateOf(false) }
    var isExportingCard by remember { mutableStateOf(false) }

    val primaryImage = remember(target) { target.imageUrls.firstOrNull { !it.isNullOrBlank() } }
    val artworkPalette = rememberDynamicArtworkColors(primaryImage)

    val activeUrl = remember(resolvedUrl, epTarget, includeTimestamp) {
        if (epTarget != null) {
            ShareLinkBuilder.withTimestamp(
                baseUrl = resolvedUrl.ifBlank { ShareLinkBuilder.buildEpisodeShareUrl(epTarget, includeTimestamp = false) },
                positionMs = epTarget.currentPositionMs,
                includeTimestamp = includeTimestamp
            )
        } else {
            resolvedUrl
        }
    }

    val cleanTitle = remember(target) { cleanEditorialTitle(target.title) }
    val previewCreator = remember(target) {
        when (target) {
            is ShareTarget.PlaylistTarget -> listOfNotNull(
                "${target.tracks.size} talk${if (target.tracks.size == 1) "" else "s"}",
                target.creator.takeIf { it.isNotBlank() && it != "Cadence Listener" }
            ).joinToString(" • ").ifBlank { "Curated Playlist" }
            is ShareTarget.MixTarget -> "${target.seedSlugs.size} curated series"
            else -> target.creator.ifBlank { "Cadence" }
        }
    }

    val artworkTop = artworkPalette.getOrElse(0) { Color(ShareCardTheme.ARTWORK.topHex) }
    val artworkMid = artworkPalette.getOrElse(1) { Color(ShareCardTheme.ARTWORK.midHex) }
    val artworkBot = artworkPalette.getOrElse(2) { Color(ShareCardTheme.ARTWORK.bottomHex) }

    val animTop by animateColorAsState(
        targetValue = if (cardTheme == ShareCardTheme.ARTWORK) artworkTop else Color(cardTheme.topHex),
        animationSpec = tween(240),
        label = "shareCardTop"
    )
    val animMid by animateColorAsState(
        targetValue = if (cardTheme == ShareCardTheme.ARTWORK) artworkMid else Color(cardTheme.midHex),
        animationSpec = tween(240),
        label = "shareCardMid"
    )
    val animBot by animateColorAsState(
        targetValue = if (cardTheme == ShareCardTheme.ARTWORK) artworkBot else Color(cardTheme.bottomHex),
        animationSpec = tween(240),
        label = "shareCardBot"
    )
    val cardFg = Color(cardTheme.fgHex)
    val cardSec = Color(cardTheme.secondaryHex)
    val cardAccent = Color(cardTheme.accentHex)
    val cardHairline = if (cardTheme.isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.12f)

    val displayShortUrl = remember(activeUrl, isPreparingLink) {
        if (isPreparingLink && activeUrl.isBlank()) "Shortening link..."
        else activeUrl.removePrefix("https://").removePrefix("http://")
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface1,
        contentColor = colors.textPrimary,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Minimal centered sheet handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.textPrimary.copy(alpha = 0.18f))
            )

            // Compact Header: Share + Cover/Quote switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Share",
                    color = colors.textPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                if (canQuote) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.surface2)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ShareModeTab(
                            label = "Cover",
                            selected = cardMode == ShareCardMode.COVER,
                            onClick = { cardMode = ShareCardMode.COVER }
                        )
                        ShareModeTab(
                            label = "Quote",
                            selected = cardMode == ShareCardMode.QUOTE,
                            onClick = { cardMode = ShareCardMode.QUOTE }
                        )
                    }
                }
            }

            val isWideArtwork = remember(target) {
                when (target) {
                    is ShareTarget.EpisodeTarget ->
                        target.sourceType != ContentSource.OSHO_WORLD ||
                            target.episodeSlug.startsWith("yt")
                    is ShareTarget.SeriesTarget ->
                        target.sourceType == ContentSource.YOUTUBE_VIDEO ||
                            target.sourceType == ContentSource.YOUTUBE_PLAYLIST ||
                            target.seriesSlug.startsWith("ytp:")
                    else -> false
                }
            }

            // Centerpiece Live Artwork-Tinted Share Card Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(18.dp, RoundedCornerShape(22.dp), spotColor = Color.Black.copy(alpha = 0.55f))
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(animTop, animMid, animBot)))
                    .border(
                        width = 0.8.dp,
                        color = if (cardTheme.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ShareCardSoundBars(color = cardAccent)
                            Text(
                                text = "CADENCE",
                                color = cardAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (cardTheme.isLight) Color.Black.copy(alpha = 0.06f)
                                    else Color.White.copy(alpha = 0.09f)
                                )
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (cardMode == ShareCardMode.QUOTE) "QUOTE CARD" else target.kindLabel,
                                color = cardFg.copy(alpha = 0.78f),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }

                    if (cardMode == ShareCardMode.QUOTE && epTarget != null) {
                        val quoteSnippet = remember(epTarget, cleanTitle) {
                            epTarget.initialQuoteSnippet.ifBlank { cleanTitle }.trim().take(240)
                        }
                        Text(
                            text = "“$quoteSnippet”",
                            color = cardFg,
                            fontSize = if (quoteSnippet.length > 140) 15.5.sp else 18.sp,
                            lineHeight = if (quoteSnippet.length > 140) 22.sp else 25.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Serif
                        )
                        HorizontalDivider(color = cardHairline, thickness = 0.8.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ShareTargetArtwork(
                                target = target,
                                modifier = Modifier.size(44.dp),
                                cornerRadius = 8
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cleanTitle,
                                    color = cardFg,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = previewCreator,
                                    color = cardSec,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ShareTargetArtwork(
                                target = target,
                                modifier = if (isWideArtwork) {
                                    Modifier
                                        .width(220.dp)
                                        .height(124.dp)
                                        .shadow(14.dp, RoundedCornerShape(12.dp))
                                } else {
                                    Modifier
                                        .size(136.dp)
                                        .shadow(14.dp, RoundedCornerShape(12.dp))
                                },
                                cornerRadius = 12
                            )
                            Spacer(modifier = Modifier.height(13.dp))
                            Text(
                                text = cleanTitle,
                                color = cardFg,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 21.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val metaLine = remember(previewCreator, epTarget) {
                                val durText = epTarget?.takeIf { it.durationMs > 0L }?.let { formatDuration(it.durationMs) }
                                if (durText != null) "$previewCreator · $durText" else previewCreator
                            }
                            Text(
                                text = metaLine,
                                color = cardSec,
                                fontSize = 12.5.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = canTimestamp && includeTimestamp,
                        enter = fadeIn(tween(160)) + expandHorizontally(),
                        exit = fadeOut(tween(140)) + shrinkHorizontally()
                    ) {
                        if (epTarget != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (cardTheme.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.16f))
                                        .padding(horizontal = 11.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "Starts at ${formatDuration(epTarget.currentPositionMs)}",
                                        color = cardFg,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Theme Swatches + Inline Timestamp Toggle Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShareCardTheme.entries.forEach { option ->
                        val dotColor = if (option == ShareCardTheme.ARTWORK) artworkTop else Color(option.topHex)
                        val selected = option == cardTheme
                        Box(
                            modifier = Modifier
                                .size(25.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .then(
                                    if (selected) Modifier.border(2.dp, colors.textPrimary, CircleShape)
                                    else Modifier.border(0.8.dp, colors.divider, CircleShape)
                                )
                                .clickable { cardTheme = option }
                        )
                    }
                }

                if (canTimestamp) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.surface2)
                            .toggleable(
                                value = includeTimestamp,
                                role = Role.Switch,
                                onValueChange = { includeTimestamp = it }
                            )
                            .padding(start = 11.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "At ${formatDuration(epTarget!!.currentPositionMs)}",
                            color = if (includeTimestamp) colors.textPrimary else colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = includeTimestamp,
                            onCheckedChange = null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onPrimaryCta,
                                checkedTrackColor = colors.accent,
                                uncheckedThumbColor = colors.textPrimary,
                                uncheckedTrackColor = colors.surface3
                            )
                        )
                    }
                }
            }

            // Tappable Compact Link Capsule
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .border(0.7.dp, colors.divider.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .clickable(enabled = !isPreparingLink && activeUrl.isNotBlank()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        clipboard.setText(AnnotatedString(activeUrl))
                        onCopiedMessage("Share link copied")
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = displayShortUrl,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy",
                    tint = colors.textMuted,
                    modifier = Modifier.size(14.dp)
                )
            }

            if (!isPreparingLink && plTarget != null && plTarget.tracks.size > 20 && activeUrl.contains("d=")) {
                Text(
                    text = "Offline fallback includes first 20 of ${plTarget.tracks.size} talks; reconnect for full short playlist link.",
                    color = colors.textMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Spotify-Style Horizontal Action Rail with Real Platform Brand Icons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ShareDestinationButton(
                    icon = Icons.Default.ContentCopy,
                    label = "Copy link",
                    circleColor = colors.primaryCta,
                    iconColor = colors.onPrimaryCta,
                    enabled = !isPreparingLink && activeUrl.isNotBlank(),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        clipboard.setText(AnnotatedString(activeUrl))
                        onCopiedMessage("Short link copied")
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                ShareBrandDestinationButton(
                    label = "WhatsApp",
                    circleBrush = Brush.linearGradient(listOf(Color(0xFF25D366), Color(0xFF1EBE5D))),
                    enabled = !isPreparingLink && activeUrl.isNotBlank(),
                    onClick = {
                        val msg = ShareCardExporter.buildCleanShareMessage(target, activeUrl, includeTimestamp)
                        ShareCardExporter.shareLinkToWhatsApp(context, msg)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    WhatsAppBrandLogo(modifier = Modifier.size(26.dp))
                }
                ShareBrandDestinationButton(
                    label = "Stories",
                    circleBrush = Brush.linearGradient(
                        listOf(
                            Color(0xFFF58529),
                            Color(0xFFDD2A7B),
                            Color(0xFF8134AF),
                            Color(0xFF515BD4)
                        )
                    ),
                    enabled = !isExportingCard && activeUrl.isNotBlank(),
                    onClick = {
                        isExportingCard = true
                        scope.launch {
                            ShareCardExporter.shareVisualCard(
                                context = context,
                                target = target,
                                mode = cardMode,
                                theme = cardTheme,
                                aspect = ShareCardAspect.STORY,
                                shortUrl = activeUrl,
                                includeTimestamp = includeTimestamp,
                                customTopHex = animTop.toArgb(),
                                customBottomHex = animBot.toArgb(),
                                preferInstagramStory = true
                            )
                            isExportingCard = false
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    InstagramBrandLogo(modifier = Modifier.size(23.dp))
                }
                ShareDestinationButton(
                    icon = Icons.Default.Download,
                    label = "Save card",
                    circleColor = colors.surface2,
                    iconColor = colors.textPrimary,
                    enabled = !isExportingCard && activeUrl.isNotBlank(),
                    onClick = {
                        isExportingCard = true
                        scope.launch {
                            val ok = ShareCardExporter.saveCardToPhotos(
                                context = context,
                                target = target,
                                mode = cardMode,
                                theme = cardTheme,
                                shortUrl = activeUrl,
                                includeTimestamp = includeTimestamp,
                                customTopHex = animTop.toArgb(),
                                customBottomHex = animBot.toArgb()
                            )
                            isExportingCard = false
                            onCopiedMessage(if (ok) "Saved Share Card to Pictures/Cadence" else "Could not save Share Card")
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                ShareDestinationButton(
                    icon = Icons.Default.Share,
                    label = "More",
                    circleColor = colors.surface2,
                    iconColor = colors.textPrimary,
                    enabled = !isPreparingLink && activeUrl.isNotBlank(),
                    onClick = {
                        val msg = ShareCardExporter.buildCleanShareMessage(target, activeUrl, includeTimestamp)
                        ShareCardExporter.shareTextViaChooser(context, cleanTitle, msg)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ShareModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = CadenceTheme.colors
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.primaryCta else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) colors.onPrimaryCta else colors.textSecondary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ShareCardSoundBars(color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(12.dp)
    ) {
        Box(modifier = Modifier.width(2.dp).height(6.dp).clip(CircleShape).background(color))
        Box(modifier = Modifier.width(2.dp).height(12.dp).clip(CircleShape).background(color))
        Box(modifier = Modifier.width(2.dp).height(8.dp).clip(CircleShape).background(color))
    }
}

@Composable
private fun ShareTargetArtwork(
    target: ShareTarget,
    modifier: Modifier,
    cornerRadius: Int
) {
    if (target.imageUrls.filterNotNull().distinct().size >= 2) {
        OshoCollageArtwork(
            imageUrls = target.imageUrls,
            fallbackTitle = target.title,
            sourceType = target.sourceType,
            modifier = modifier,
            cornerRadius = cornerRadius
        )
    } else {
        DiscourseArtwork(
            imageUrl = target.imageUrls.firstOrNull(),
            sourceType = target.sourceType,
            fallbackTitle = target.title,
            modifier = modifier,
            cornerRadius = cornerRadius,
            targetSizePx = 480
        )
    }
}

@Composable
private fun ShareDestinationButton(
    icon: ImageVector,
    label: String,
    circleColor: Color,
    iconColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (enabled) circleColor else circleColor.copy(alpha = 0.45f))
                .then(
                    if (circleColor == colors.surface2) {
                        Modifier.border(0.7.dp, colors.divider.copy(alpha = 0.55f), CircleShape)
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) iconColor else iconColor.copy(alpha = 0.5f),
                modifier = Modifier.size(21.dp)
            )
        }
        Text(
            text = label,
            color = if (enabled) colors.textSecondary else colors.textMuted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShareBrandDestinationButton(
    label: String,
    circleBrush: Brush,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    logo: @Composable () -> Unit
) {
    val colors = CadenceTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(circleBrush, alpha = if (enabled) 1f else 0.45f),
            contentAlignment = Alignment.Center
        ) {
            logo()
        }
        Text(
            text = label,
            color = if (enabled) colors.textSecondary else colors.textMuted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WhatsAppBrandLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val strokeW = 1.9f * u

        // Outer speech bubble with bottom-left pointed tail
        val bubble = Path().apply {
            moveTo(12.05f * u, 3.0f * u)
            cubicTo(7.15f * u, 3.0f * u, 3.18f * u, 6.94f * u, 3.18f * u, 11.8f * u)
            cubicTo(3.18f * u, 13.48f * u, 3.66f * u, 15.05f * u, 4.48f * u, 16.38f * u)
            lineTo(3.05f * u, 20.95f * u)
            lineTo(7.78f * u, 19.58f * u)
            cubicTo(9.06f * u, 20.28f * u, 10.51f * u, 20.66f * u, 12.05f * u, 20.66f * u)
            cubicTo(16.95f * u, 20.66f * u, 20.92f * u, 16.72f * u, 20.92f * u, 11.86f * u)
            cubicTo(20.92f * u, 6.94f * u, 16.95f * u, 3.0f * u, 12.05f * u, 3.0f * u)
            close()
        }
        drawPath(
            path = bubble,
            color = Color.White,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Classic WhatsApp white telephone handset silhouette inside bubble
        val handset = Path().apply {
            moveTo(9.65f * u, 8.2f * u)
            cubicTo(9.35f * u, 7.62f * u, 8.85f * u, 7.64f * u, 8.48f * u, 7.86f * u)
            cubicTo(8.02f * u, 8.15f * u, 7.55f * u, 8.78f * u, 7.62f * u, 9.65f * u)
            cubicTo(7.74f * u, 11.12f * u, 8.75f * u, 12.82f * u, 10.25f * u, 14.2f * u)
            cubicTo(11.68f * u, 15.5f * u, 13.38f * u, 16.32f * u, 14.72f * u, 16.36f * u)
            cubicTo(15.58f * u, 16.38f * u, 16.25f * u, 15.88f * u, 16.52f * u, 15.32f * u)
            cubicTo(16.74f * u, 14.86f * u, 16.74f * u, 14.42f * u, 16.28f * u, 14.15f * u)
            lineTo(14.55f * u, 13.28f * u)
            cubicTo(14.18f * u, 13.1f * u, 13.9f * u, 13.22f * u, 13.66f * u, 13.52f * u)
            lineTo(13.12f * u, 14.18f * u)
            cubicTo(12.28f * u, 13.86f * u, 11.24f * u, 12.92f * u, 10.56f * u, 11.82f * u)
            lineTo(11.08f * u, 11.2f * u)
            cubicTo(11.35f * u, 10.88f * u, 11.42f * u, 10.56f * u, 11.24f * u, 10.18f * u)
            lineTo(9.65f * u, 8.2f * u)
            close()
        }
        drawPath(path = handset, color = Color.White)
    }
}

@Composable
private fun InstagramBrandLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val strokeW = 2.0f * u
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(3.0f * u, 3.0f * u),
            size = Size(18.0f * u, 18.0f * u),
            cornerRadius = CornerRadius(5.2f * u, 5.2f * u),
            style = Stroke(width = strokeW)
        )
        drawCircle(
            color = Color.White,
            radius = 4.3f * u,
            center = Offset(12.0f * u, 12.0f * u),
            style = Stroke(width = strokeW)
        )
        drawCircle(
            color = Color.White,
            radius = 1.25f * u,
            center = Offset(17.2f * u, 6.8f * u)
        )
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
    val colors = CadenceTheme.colors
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
                            color = colors.textSecondary,
                            fontSize = 12.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (preview.isFromCloud) "Synced cloud snapshot" else "Compact portable playlist link",
                        color = colors.textMuted,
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
