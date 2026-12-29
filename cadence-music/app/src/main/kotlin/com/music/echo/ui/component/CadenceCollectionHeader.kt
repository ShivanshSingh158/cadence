package echo.music.iad1tya.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.theme.NothingTextStyles

/**
 * Shared compact Spotify-proportioned header for Album and Playlist detail screens.
 * Keeps hero height tight so 3–4 track rows appear above the fold on phone screens.
 */
@Composable
fun CadenceCollectionHeader(
  title: String,
  subtitle: String?,
  metaLine: String?,
  artworkUrl: String?,
  isSaved: Boolean,
  onToggleSave: (() -> Unit)?,
  onPlayClick: () -> Unit,
  onShuffleClick: (() -> Unit)? = null,
  onDownloadClick: (() -> Unit)? = null,
  isDownloaded: Boolean = false,
  accentWash: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
  showArtwork: Boolean = true,
  modifier: Modifier = Modifier,
  extraActions: @Composable RowScope.() -> Unit = {},
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val bg = if (isNothing) nothingTokens.canvas else MaterialTheme.colorScheme.background
  val primary = if (isNothing) nothingTokens.accentRed else MaterialTheme.colorScheme.primary
  val onPrimary = if (isNothing) Color.White else MaterialTheme.colorScheme.onPrimary
  val artShape = RoundedCornerShape(if (isNothing) 8.dp else CadenceTokens.radiusMd)

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .background(
          if (isNothing) Brush.verticalGradient(listOf(bg, bg))
          else
            Brush.verticalGradient(
              0.0f to accentWash,
              0.38f to accentWash.copy(alpha = accentWash.alpha * 0.62f),
              0.72f to accentWash.copy(alpha = accentWash.alpha * 0.24f),
              0.94f to bg.copy(alpha = 0.96f),
              1.0f to bg,
            ),
        )
        .padding(horizontal = CadenceTokens.spaceLg, vertical = CadenceTokens.spaceMd),
  ) {
    if (showArtwork) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = artShape,
          color = if (isNothing) nothingTokens.surface1 else MaterialTheme.colorScheme.surfaceContainer,
          border = if (isNothing) BorderStroke(1.dp, nothingTokens.border) else null,
          modifier = Modifier.size(112.dp),
        ) {
          if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
              model = artworkUrl,
              contentDescription = title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().clip(artShape),
            )
          } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
              Icon(
                painter = painterResource(R.drawable.music_note),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
              )
            }
          }
        }

        Spacer(Modifier.width(CadenceTokens.spaceLg))

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          if (!subtitle.isNullOrBlank()) {
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (!metaLine.isNullOrBlank()) {
            Text(
              text = metaLine,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    } else {
      Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.headlineLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (!metaLine.isNullOrBlank()) {
          Text(
            text = metaLine,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    Spacer(Modifier.height(CadenceTokens.spaceMd))

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CadenceTokens.spaceSm),
      ) {
        if (onToggleSave != null) {
          val saveInteraction = androidx.compose.runtime.remember { MutableInteractionSource() }
          Surface(
            onClick = onToggleSave,
            interactionSource = saveInteraction,
            shape = CircleShape,
            color = if (isSaved) primary.copy(alpha = 0.16f) else Color.Transparent,
            border =
              BorderStroke(
                width = 1.dp,
                color = if (isSaved) primary else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier =
              Modifier.heightIn(min = 34.dp).cadencePressScale(saveInteraction, pressedScale = 0.95f),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
              Text(
                text = if (isSaved) stringResource(R.string.saved) else stringResource(R.string.save),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (isSaved) primary else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        if (onDownloadClick != null) {
          IconButton(onClick = onDownloadClick) {
            Icon(
              painter =
                painterResource(
                  if (isDownloaded) R.drawable.offline else R.drawable.download,
                ),
              contentDescription =
                if (isDownloaded) stringResource(R.string.filter_downloaded)
                else stringResource(R.string.action_download),
              tint = if (isDownloaded) primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(22.dp),
            )
          }
        }

        extraActions()
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CadenceTokens.spaceXs),
      ) {
        if (onShuffleClick != null) {
          IconButton(onClick = onShuffleClick) {
            Icon(
              painter = painterResource(R.drawable.shuffle),
              contentDescription = stringResource(R.string.shuffle),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(22.dp),
            )
          }
        }

        val playLabel = stringResource(R.string.play)
        val playInteraction = androidx.compose.runtime.remember { MutableInteractionSource() }
        Surface(
          onClick = onPlayClick,
          interactionSource = playInteraction,
          shape = CircleShape,
          color = primary,
          modifier =
            Modifier.size(48.dp)
              .cadencePressScale(playInteraction, pressedScale = 0.94f)
              .semantics {
                contentDescription = playLabel
              },
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              painter = painterResource(R.drawable.play),
              contentDescription = null,
              tint = onPrimary,
              modifier = Modifier.size(26.dp),
            )
          }
        }
      }
    }
  }
}
