package echo.music.iad1tya.ui.screens.discovery

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import echo.music.iad1tya.ui.component.rememberCadenceShimmerBrush
import echo.music.iad1tya.ui.theme.CadenceTokens
import kotlin.math.abs

private val discoveryAccentPalette =
  listOf(
    Color(0xFF147566),
    Color(0xFF0E6B4F),
    Color(0xFF1E4E79),
    Color(0xFF7C3AED),
    Color(0xFFBA1E9B),
    Color(0xFFB91C1C),
    Color(0xFF0F766E),
    Color(0xFF4338CA),
    Color(0xFFD97706),
    Color(0xFF1D4ED8),
  )

/**
 * Deterministic accent color resolver shared across ALL Discovery & Browse screens.
 * Uses Spotify's hex color when supplied; otherwise derives a rich, consistent color per title.
 */
fun resolveDiscoveryAccent(hex: String?, seedTitle: String): Color {
  if (!hex.isNullOrBlank()) {
    val parsed =
      runCatching {
        val clean = if (hex.startsWith("#")) hex else "#$hex"
        Color(android.graphics.Color.parseColor(clean))
      }.getOrNull()
    if (parsed != null) return parsed
  }
  val idx = abs(seedTitle.lowercase().hashCode()) % discoveryAccentPalette.size
  return discoveryAccentPalette[idx]
}

/** Smooth, seamless multi-stop ambient gradient behind every Discovery & Browse header (no hard edge). */
@Composable
fun CadenceDiscoveryBackdrop(
  accentColor: Color,
  modifier: Modifier = Modifier,
  height: Dp = 380.dp,
) {
  val bg = MaterialTheme.colorScheme.background
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(height)
        .background(
          Brush.verticalGradient(
            0.00f to accentColor.copy(alpha = 0.68f),
            0.22f to accentColor.copy(alpha = 0.46f),
            0.46f to accentColor.copy(alpha = 0.24f),
            0.70f to accentColor.copy(alpha = 0.10f),
            0.88f to accentColor.copy(alpha = 0.03f),
            1.00f to bg.copy(alpha = 0.0f),
          ),
        ),
  )
}

/** Collapsing Spotify-style top chrome: transparent over hero, smoothly tinted when scrolled. */
@Composable
fun CadenceDiscoveryTopBar(
  title: String,
  accentColor: Color,
  collapsed: Boolean,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  onShare: (() -> Unit)? = null,
  trailingContent: (@Composable () -> Unit)? = null,
) {
  val barBg by
    animateColorAsState(
      targetValue = if (collapsed) accentColor.copy(alpha = 0.94f) else Color.Transparent,
      animationSpec = tween(durationMillis = 180),
      label = "discovery_topbar_bg",
    )
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      modifier
        .fillMaxWidth()
        .background(barBg)
        .statusBarsPadding()
        .padding(horizontal = 4.dp, vertical = 6.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f),
    ) {
      IconButton(onClick = onBack) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = Color.White,
        )
      }
      if (collapsed) {
        Text(
          text = title,
          color = Color.White,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      trailingContent?.invoke()
      if (onShare != null) {
        IconButton(onClick = onShare) {
          Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = "Share $title",
            tint = Color.White,
            modifier = Modifier.size(21.dp),
          )
        }
      }
    }
  }
}

/**
 * Bold Spotify-style hero header supporting either a full-bleed artwork banner or rich gradient.
 * Always reserves `statusBarsPadding() + 56.dp` top clearance so titles NEVER collide with the
 * Back icon on any screen.
 */
@Composable
fun CadenceDiscoveryHeroHeader(
  title: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  imageUrl: String? = null,
) {
  val bgColor = MaterialTheme.colorScheme.background
  val hasBanner = !imageUrl.isNullOrBlank()
  Box(
    modifier = modifier.fillMaxWidth(),
  ) {
    if (hasBanner) {
      CadenceArtworkTile(
        imageUrl = imageUrl,
        title = title,
        shape = RoundedCornerShape(0.dp),
        modifier = Modifier.matchParentSize(),
      )
      Box(
        modifier =
          Modifier.matchParentSize()
            .background(
              Brush.verticalGradient(
                0.00f to Color.Black.copy(alpha = 0.42f),
                0.35f to accentColor.copy(alpha = 0.28f),
                0.68f to bgColor.copy(alpha = 0.65f),
                0.90f to bgColor.copy(alpha = 0.92f),
                1.00f to bgColor,
              ),
            ),
      )
    }
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .statusBarsPadding()
          .padding(
            start = 16.dp,
            end = 16.dp,
            top = if (hasBanner) 128.dp else 58.dp,
            bottom = 16.dp,
          ),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = title,
        color = Color.White,
        fontSize = 30.sp,
        lineHeight = 35.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          color = Color.White.copy(alpha = 0.78f),
          style = MaterialTheme.typography.bodySmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

/**
 * Artwork image with deterministic gradient + crisp music icon/initial fallback.
 * Guarantees ZERO blank grey squares anywhere across Discovery & Browse screens.
 */
@Composable
fun CadenceArtworkTile(
  imageUrl: String?,
  title: String,
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(10.dp),
  contentScale: ContentScale = ContentScale.Crop,
) {
  val accent = resolveDiscoveryAccent(null, title)
  val fallbackContent: @Composable () -> Unit = {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.linearGradient(
              listOf(
                accent.copy(alpha = 0.92f),
                accent.copy(alpha = 0.48f),
              ),
            ),
          ),
    ) {
      val initial = title.trim().firstOrNull()?.uppercaseChar()
      if (initial != null && initial.isLetterOrDigit()) {
        Text(
          text = initial.toString(),
          color = Color.White.copy(alpha = 0.88f),
          fontSize = 26.sp,
          fontWeight = FontWeight.ExtraBold,
        )
      } else {
        Icon(
          imageVector = Icons.Rounded.MusicNote,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.84f),
          modifier = Modifier.size(28.dp),
        )
      }
    }
  }

  Box(modifier = modifier.clip(shape)) {
    if (imageUrl.isNullOrBlank()) {
      fallbackContent()
    } else {
      SubcomposeAsyncImage(
        model = imageUrl,
        contentDescription = title,
        contentScale = contentScale,
        loading = { fallbackContent() },
        error = { fallbackContent() },
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

/** Unified shimmer skeleton matching 2-column Discovery & Browse card grids. */
@Composable
fun CadenceDiscoveryGridSkeleton(
  modifier: Modifier = Modifier,
  rows: Int = 4,
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
) {
  val brush = rememberCadenceShimmerBrush()
  val skeletonCols =
    echo.music.iad1tya.ui.adaptive.adaptiveGridColumns(
      paneWidthDp = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current,
      minTileWidth = 156.dp,
      minColumns = 2,
      maxColumns = 5,
      horizontalPadding = 32.dp,
      spacing = 12.dp,
    )
  Column(
    verticalArrangement = Arrangement.spacedBy(16.dp),
    modifier = modifier.fillMaxWidth().padding(contentPadding),
  ) {
    repeat(rows) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        repeat(skeletonCols) {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .aspectRatio(1f)
                  .clip(RoundedCornerShape(10.dp))
                  .background(brush),
            )
            Box(
              modifier =
                Modifier.fillMaxWidth(0.76f)
                  .height(14.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(brush),
            )
            Box(
              modifier =
                Modifier.fillMaxWidth(0.52f)
                  .height(11.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(brush),
            )
          }
        }
      }
    }
    Spacer(Modifier.height(12.dp))
  }
}

/** Unified empty / error state with an optional positive green Retry pill button. */
@Composable
fun CadenceDiscoveryEmptyState(
  message: String,
  modifier: Modifier = Modifier,
  actionLabel: String = "Retry",
  onAction: (() -> Unit)? = null,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 56.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(56.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      Icon(
        imageVector = Icons.Rounded.MusicNote,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(28.dp),
      )
    }
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (onAction != null) {
      Button(
        onClick = onAction,
        shape = CircleShape,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = CadenceTokens.positive,
            contentColor = Color.Black,
          ),
      ) {
        Text(text = actionLabel, fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

/**
 * Shared branded share action for all Discovery / Genre / Browse screens.
 * Opens the existing [echo.music.iad1tya.ui.component.CadenceShareSheet]
 * (`CadenceShareTarget.Playlist`) instead of raw duplicate plain-text intents.
 */
@Composable
fun rememberDiscoveryShareAction(
  title: String,
  thumbnailUrl: String? = null,
  spotifyUri: String? = null,
  subtitle: String = "Collection on Cadence Music",
): () -> Unit {
  val context = androidx.compose.ui.platform.LocalContext.current
  val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
  return {
    val effectiveTitle = title.trim().ifBlank { "Discover" }
    val shareUrl =
      spotifyUri?.takeIf { it.startsWith("spotify:") }?.let {
        "https://open.spotify.com/${it.removePrefix("spotify:").replace(":", "/")}"
      }
    val shareId =
      spotifyUri?.substringAfterLast(':')?.takeIf { it.isNotBlank() }
        ?: effectiveTitle.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "discover" }
    if (openShare != null) {
      openShare(
        echo.music.iad1tya.ui.component.CadenceShareTarget.Playlist(
          id = shareId,
          title = effectiveTitle,
          subtitle = subtitle,
          thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
          fallbackUrl = shareUrl,
        ),
      )
    } else {
      val shareText =
        if (!shareUrl.isNullOrBlank()) "$effectiveTitle\n$shareUrl"
        else "$effectiveTitle on Cadence Music"
      val intent =
        android.content.Intent(android.content.Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(android.content.Intent.EXTRA_SUBJECT, effectiveTitle)
          putExtra(android.content.Intent.EXTRA_TEXT, shareText)
        }
      runCatching {
        context.startActivity(android.content.Intent.createChooser(intent, "Share $effectiveTitle"))
      }
    }
  }
}
