package com.oshostream.app.ui.design

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.oshostream.app.data.model.ContentSource

/**
 * Shared icon family and source-specific iconography helpers.
 */
@Immutable
object CadenceIcons {
    val Back: ImageVector = Icons.AutoMirrored.Filled.ArrowBack
    val Close: ImageVector = Icons.Default.Close
    val More: ImageVector = Icons.Default.MoreVert
    val Play: ImageVector = Icons.Default.PlayArrow
    val Pause: ImageVector = Icons.Default.Pause

    fun forSource(sourceType: ContentSource, isBook: Boolean = false): ImageVector = when {
        isBook -> Icons.Default.Book
        sourceType == ContentSource.YOUTUBE_VIDEO -> Icons.Default.SmartDisplay
        sourceType == ContentSource.YOUTUBE_CHANNEL -> Icons.Default.Podcasts
        else -> Icons.Default.GraphicEq
    }
}
