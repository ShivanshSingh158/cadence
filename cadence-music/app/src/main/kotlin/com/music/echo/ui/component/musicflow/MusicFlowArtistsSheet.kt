package echo.music.iad1tya.ui.component.musicflow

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.innertube.models.Artist
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.musicflow.MusicFlowArtistMeta
import echo.music.iad1tya.ui.theme.CadenceTokens

/**
 * Spotify-style dark Artists / Creators sheet opened from the MusicFlow creator avatar row.
 * Reuses Cadence's existing `ArtistEntity.bookmarkedAt` follow state and `artist/{id}` navigation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicFlowArtistsSheet(
  artists: List<Artist>,
  artistMetaMap: Map<String, MusicFlowArtistMeta>,
  onArtistClick: (String) -> Unit,
  onToggleFollow: (artistId: String, artistName: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val database = LocalDatabase.current

  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = Color(0xFF1A1A1A),
    contentColor = Color.White,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      artists.distinctBy { it.id ?: it.name.lowercase() }.forEach { artist ->
        val artistId = artist.id?.takeIf { it.isNotBlank() }
        val meta = artistId?.let { artistMetaMap[it] }
        val artistFlow =
          remember(artistId) { artistId?.let { database.artist(it) } }
        val dbArtist =
          artistFlow?.collectAsStateWithLifecycle(initialValue = null)?.value?.artist
        val isFollowing = dbArtist?.bookmarkedAt != null
        val displayName = meta?.name?.takeIf { it.isNotBlank() } ?: artist.name
        val avatarUrl = meta?.avatarUrl ?: dbArtist?.thumbnailUrl
        val followerText = meta?.followerCountText

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .then(
                if (artistId != null) {
                  Modifier.clickable(role = Role.Button) {
                    onDismiss()
                    onArtistClick(artistId)
                  }
                } else {
                  Modifier
                },
              )
              .padding(vertical = 6.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f)),
          ) {
            if (!avatarUrl.isNullOrBlank()) {
              AsyncImage(
                model = avatarUrl,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(CircleShape),
              )
            } else {
              Text(
                text = displayName.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
              )
            }
          }

          Spacer(Modifier.width(14.dp))

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = displayName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (!followerText.isNullOrBlank()) {
              Text(
                text = followerText,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (artistId != null) {
            Spacer(Modifier.width(10.dp))
            OutlinedButton(
              onClick = { onToggleFollow(artistId, displayName) },
              shape = CircleShape,
              border =
                if (isFollowing) BorderStroke(1.dp, CadenceTokens.positive)
                else BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  containerColor =
                    if (isFollowing) CadenceTokens.positive.copy(alpha = 0.16f)
                    else Color.Transparent,
                  contentColor = if (isFollowing) CadenceTokens.positive else Color.White,
                ),
              contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
              modifier = Modifier.height(34.dp),
            ) {
              Text(
                text = if (isFollowing) "Following" else "Follow",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }
    }
  }
}
