package echo.music.iad1tya.ui.screens.library

import android.content.Context
import android.text.format.DateUtils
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.echo.spotify.SpotifyTwoWaySyncManager
import echo.music.iad1tya.R
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.spotify.SpotifySessionManager
import echo.music.iad1tya.spotify.models.SpotifyArtist
import echo.music.iad1tya.spotify.models.SpotifyTrack
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.viewmodels.LibraryMixViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SpotifyStatsRange(val apiValue: String, val label: String) {
  SHORT("short_term", "4 weeks"),
  MEDIUM("medium_term", "6 months"),
  LONG("long_term", "All time"),
}

private enum class SpotifyStatsTab(val label: String) {
  TRACKS("Top Tracks"),
  ARTISTS("Top Artists"),
}

/**
 * Focused Spotify Stats & Sync Health modal content.
 * Replaces duplicating the entire playlist/album/artist grid inside a bottom sheet.
 */
@Composable
fun SpotifyStatsSheetContent(
  navController: NavController,
  onDismiss: () -> Unit,
  mixViewModel: LibraryMixViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val syncStatus by SpotifyTwoWaySyncManager.syncStatus.collectAsStateWithLifecycle()
  val isRefreshing by mixViewModel.isRefreshing.collectAsStateWithLifecycle()

  var isConnected by remember { mutableStateOf<Boolean?>(null) }
  var accountName by remember { mutableStateOf<String?>(null) }
  var selectedRange by remember { mutableStateOf(SpotifyStatsRange.SHORT) }
  var selectedTab by remember { mutableStateOf(SpotifyStatsTab.TRACKS) }
  var topTracks by remember { mutableStateOf<List<SpotifyTrack>>(emptyList()) }
  var topArtists by remember { mutableStateOf<List<SpotifyArtist>>(emptyList()) }
  var isLoadingStats by remember { mutableStateOf(false) }
  var statsError by remember { mutableStateOf<String?>(null) }

  val metaPrefs = remember(context) {
    context.getSharedPreferences("spotify_library_meta", Context.MODE_PRIVATE)
  }
  val likedCount = remember(isRefreshing) { metaPrefs.getInt("liked_songs_count", 0) }
  val lastSyncAtMs = remember(isRefreshing) { metaPrefs.getLong("last_sync_at_ms", 0L) }
  val lastSyncText =
    if (lastSyncAtMs > 0L) {
      "Last synced ${DateUtils.getRelativeTimeSpanString(lastSyncAtMs, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)}"
    } else {
      "Not synced yet"
    }

  LaunchedEffect(Unit) {
    val session = withContext(Dispatchers.IO) { SpotifySessionManager.getSession(context) }
    isConnected = session != null && session.spDc.isNotBlank()
    accountName = session?.accountName
  }

  LaunchedEffect(isConnected, selectedRange) {
    if (isConnected != true) return@LaunchedEffect
    isLoadingStats = true
    statsError = null
    withContext(Dispatchers.IO) {
      val tracksRes = Spotify.topTracks(timeRange = selectedRange.apiValue, limit = 20)
      val artistsRes = Spotify.topArtists(timeRange = selectedRange.apiValue, limit = 20)
      withContext(Dispatchers.Main) {
        topTracks = tracksRes.getOrNull()?.items.orEmpty()
        topArtists = artistsRes.getOrNull()?.items.orEmpty()
        if (tracksRes.isFailure && artistsRes.isFailure) {
          statsError = "Couldn't load Spotify stats right now."
        }
        isLoadingStats = false
      }
    }
  }

  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        painter = painterResource(R.drawable.ic_spotify),
        contentDescription = null,
        tint = CadenceTokens.spotifyBrand,
        modifier = Modifier.size(22.dp),
      )
      Spacer(Modifier.width(10.dp))
      Text(
        text = "Spotify Stats & Sync",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = CadenceTokens.textPrimary,
      )
    }

    // Sync Health Card
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            val statusLabel =
              when {
                isConnected == false -> "Not connected"
                syncStatus == SpotifyTwoWaySyncManager.SyncStatus.SYNCING || isRefreshing -> "Syncing…"
                syncStatus == SpotifyTwoWaySyncManager.SyncStatus.PENDING_RETRY -> "Connected • Pending retry"
                else -> accountName?.takeIf { it.isNotBlank() }?.let { "Connected • $it" } ?: "Connected"
              }
            Text(
              text = statusLabel,
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.SemiBold,
              color = CadenceTokens.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val detailText =
              buildString {
                append(lastSyncText)
                if (likedCount > 0) append(" • $likedCount liked")
              }
            Text(
              text = detailText,
              style = MaterialTheme.typography.bodySmall,
              color = CadenceTokens.textSecondary,
            )
          }

          if (isConnected == true) {
            OutlinedButton(
              enabled = !isRefreshing,
              onClick = {
                scope.launch {
                  mixViewModel.syncSpotifyNow()
                }
              },
              shape = CircleShape,
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) {
              Text(if (isRefreshing) "Syncing" else "Sync now", fontSize = 12.5.sp)
            }
          }
        }

        if (isConnected == false) {
          Button(
            onClick = {
              onDismiss()
              navController.navigate("settings/spotify_import")
            },
            shape = CircleShape,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = CadenceTokens.spotifyBrand,
                contentColor = Color.Black,
              ),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Connect Spotify", fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }

    if (isConnected == true) {
      // Tab pills: Top Tracks / Top Artists
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SpotifyStatsTab.entries.forEach { tab ->
          val selected = selectedTab == tab
          FilterChip(
            selected = selected,
            onClick = { selectedTab = tab },
            label = {
              Text(
                text = tab.label,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
              )
            },
            shape = CircleShape,
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = CadenceTokens.accent,
                selectedLabelColor = Color.Black,
              ),
          )
        }
      }

      // Range pills: 4 weeks / 6 months / All time
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SpotifyStatsRange.entries.forEach { range ->
          val selected = selectedRange == range
          FilterChip(
            selected = selected,
            onClick = { selectedRange = range },
            label = { Text(range.label, fontSize = 12.sp) },
            shape = CircleShape,
          )
        }
      }

      when {
        isLoadingStats -> {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().height(200.dp),
          ) {
            CircularProgressIndicator(color = CadenceTokens.accent)
          }
        }
        statsError != null -> {
          Text(
            text = statsError.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = CadenceTokens.textSecondary,
            modifier = Modifier.padding(vertical = 24.dp),
          )
        }
        selectedTab == SpotifyStatsTab.TRACKS -> {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            contentPadding = PaddingValues(bottom = 12.dp),
          ) {
            itemsIndexed(topTracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
              val artistText = track.artists.joinToString(", ") { it.name }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                      onDismiss()
                      val q = "${track.name} $artistText".trim()
                      navController.navigate("search/${android.net.Uri.encode(q)}")
                    }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
              ) {
                Text(
                  text = "${idx + 1}",
                  style = MaterialTheme.typography.labelLarge,
                  color = CadenceTokens.textSecondary,
                  modifier = Modifier.width(26.dp),
                )
                AsyncImage(
                  model = track.album?.images?.firstOrNull()?.url,
                  contentDescription = track.name,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.size(44.dp)
                      .clip(RoundedCornerShape(6.dp))
                      .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = track.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = CadenceTokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (artistText.isNotBlank()) {
                    Text(
                      text = artistText,
                      style = MaterialTheme.typography.bodySmall,
                      color = CadenceTokens.textSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }
        else -> {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            contentPadding = PaddingValues(bottom = 12.dp),
          ) {
            itemsIndexed(topArtists, key = { idx, a -> "${a.id}_$idx" }) { idx, artist ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                      onDismiss()
                      navController.navigate("search/${android.net.Uri.encode(artist.name)}")
                    }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
              ) {
                Text(
                  text = "${idx + 1}",
                  style = MaterialTheme.typography.labelLarge,
                  color = CadenceTokens.textSecondary,
                  modifier = Modifier.width(26.dp),
                )
                AsyncImage(
                  model = artist.images.firstOrNull()?.url,
                  contentDescription = artist.name,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.size(44.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = artist.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = CadenceTokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (artist.genres.isNotEmpty()) {
                    Text(
                      text = artist.genres.take(2).joinToString(" • "),
                      style = MaterialTheme.typography.bodySmall,
                      color = CadenceTokens.textSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
