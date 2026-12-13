package com.oshostream.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.rememberCadenceScreenGutter
import com.oshostream.app.ui.util.cleanEditorialTitle

/**
 * Shared collection header contract across Series, Channel, Playlist, and Mix detail screens.
 * Primary CTA (Play/Resume) is always first; optional secondary action (Follow/Shuffle) sits beside it
 * or wraps cleanly on narrow/200% font viewports. Share/Download/Delete stay in page-level More.
 */
@Composable
fun CadenceCollectionHeader(
    typeLabel: String,
    title: String,
    metadata: String,
    imageUrl: String?,
    sourceType: ContentSource,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimaryPlaying: Boolean = false,
    isChannelAvatar: Boolean = sourceType == ContentSource.YOUTUBE_CHANNEL,
    secondaryContent: (@Composable () -> Unit)? = null,
    artworkOverride: (@Composable () -> Unit)? = null
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val gutter = rememberCadenceScreenGutter()
    val widthDp = LocalConfiguration.current.screenWidthDp
    val artSize = when {
        widthDp < 360 -> 160.dp
        widthDp < 600 -> 192.dp
        else -> 224.dp
    }
    val cleanedTitle = cleanEditorialTitle(title)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = gutter, vertical = spacing.space16),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (artworkOverride != null) {
            artworkOverride()
        } else if (isChannelAvatar) {
            CadencePersonAvatar(
                imageUrl = imageUrl,
                name = cleanedTitle,
                modifier = Modifier.size(96.dp),
                targetSizePx = 280
            )
        } else {
            CadenceArtwork(
                imageUrl = imageUrl,
                sourceType = sourceType,
                fallbackTitle = cleanedTitle,
                shape = CadenceTheme.shapes.collection,
                cornerRadius = CadenceTheme.shapes.collectionRadius,
                targetSizePx = 420,
                modifier = Modifier.size(artSize)
            )
        }

        Spacer(modifier = Modifier.height(spacing.space16))

        if (typeLabel.isNotBlank()) {
            Text(
                text = typeLabel.uppercase(),
                style = CadenceTheme.typography.microLabel,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(spacing.space4))
        }

        Text(
            text = cleanedTitle,
            style = CadenceTheme.typography.display,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 520.dp)
        )

        if (metadata.isNotBlank()) {
            Spacer(modifier = Modifier.height(spacing.space8))
            Text(
                text = metadata,
                style = CadenceTheme.typography.metadata.merge(CadenceTheme.typography.numeric),
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(spacing.space16))

        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CadencePrimaryButton(
                label = primaryLabel,
                icon = if (isPrimaryPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                onClick = onPrimaryClick
            )
            if (secondaryContent != null) {
                secondaryContent()
            }
        }
    }
}

@Composable
fun CadenceShuffleSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    CadenceSecondaryButton(
        label = "Shuffle",
        icon = Icons.Default.Shuffle,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
    )
}
