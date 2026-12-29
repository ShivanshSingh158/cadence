package echo.music.iad1tya.ui.adaptive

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import echo.music.iad1tya.R
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.ui.theme.CadenceTokens

/**
 * Inline SongDNA card matching Screenshot 8 (scrolled tablet Fullscreen Player).
 * Uses ONLY real song metadata from [MediaMetadata] and opens Cadence's existing SongDnaBottomSheet.
 */
@Composable
fun InlineSongDnaCard(
  mediaMetadata: MediaMetadata,
  onExploreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val artists = mediaMetadata.artists
  val displayArtists = artists.take(2)
  val isTablet = !LocalCadenceWindowLayout.current.isCompactPhone
  val avatarSize = if (isTablet) 168.dp else 96.dp
  val contributorLabel =
    when {
      artists.size > 1 -> "${artists.size} contributors"
      artists.size == 1 -> "1 contributor"
      else -> "Credits & story"
    }

  val bgBrush =
    Brush.verticalGradient(
      colors = listOf(Color(0xFF1D3552), Color(0xFF111C2A)),
    )

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(bgBrush)
        .clickable(onClick = onExploreClick)
        .padding(horizontal = 20.dp, vertical = 18.dp),
  ) {
    // Header: SongDNA + Beta badge
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.music_note),
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = "SongDNA",
        color = Color.White,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
      )
      Surface(
        color = CadenceTokens.spotifyBrand,
        shape = RoundedCornerShape(4.dp),
      ) {
        Text(
          text = "Beta",
          color = Color.Black,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }

    Spacer(Modifier.height(22.dp))

    // Large centered circular artist portraits (Image 8 parity)
    if (displayArtists.isNotEmpty()) {
      Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
      ) {
        displayArtists.forEachIndexed { idx, artist ->
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
          ) {
            AsyncImage(
              model = mediaMetadata.thumbnailUrl,
              contentDescription = artist.name,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier
                  .size(avatarSize)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.08f)),
            )
            Spacer(Modifier.height(12.dp))
            Text(
              text = artist.name,
              color = Color.White,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.Center,
            )
            Text(
              text = if (idx == 0 && artists.size > 2) "Main Artist + ${artists.size - 2} more" else "Main Artist",
              color = Color.White.copy(alpha = 0.68f),
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }

    Spacer(Modifier.height(22.dp))

    // Footer: Track title + contributor count + Explore pill
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
        Text(
          text = mediaMetadata.title,
          color = Color.White,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = contributorLabel,
          color = Color.White.copy(alpha = 0.72f),
          fontSize = 13.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "Discover the people behind the song.",
          color = Color.White.copy(alpha = 0.56f),
          fontSize = 12.sp,
        )
      }
      Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
        modifier =
          Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onExploreClick),
      ) {
        Text(
          text = "Explore",
          color = Color.White,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        )
      }
    }
  }
}
