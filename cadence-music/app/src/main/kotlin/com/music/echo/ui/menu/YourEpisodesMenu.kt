package echo.music.iad1tya.ui.menu

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadCoordinator
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.db.entities.PlaylistSong
import echo.music.iad1tya.db.entities.SpeedDialItem
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.SavedEpisodesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Dedicated Episode Saver action sheet for "Your Episodes".
 * Reuses existing Room `playlistSongs`, [SavedEpisodesStore], [PodcastProgress],
 * [DownloadCoordinator.enqueueTrackItems], [ListQueue], and `speedDialDao`.
 */
@Composable
fun YourEpisodesMenu(
  playlistId: String,
  coroutineScope: CoroutineScope,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current
  val downloadCoordinator = LocalDownloadCoordinator.current
  val playlistSongs by
    database.playlistSongs(playlistId).collectAsStateWithLifecycle(initialValue = emptyList())
  val isPinned by
    database.speedDialDao.isPinned(playlistId).collectAsStateWithLifecycle(initialValue = false)

  val songs = playlistSongs.map(PlaylistSong::song)
  val count = songs.size
  val subtitle = if (count == 1) "1 episode" else "$count episodes"

  fun toEpisodeSongItems(list: List<echo.music.iad1tya.db.entities.Song>): List<SongItem> =
    list.map { s ->
      SongItem(
        id = s.id,
        title = s.song.title,
        artists = s.artists.map { Artist(name = it.name, id = it.id) },
        duration = s.song.duration.takeIf { it > 0 },
        thumbnail = s.song.thumbnailUrl.orEmpty(),
        musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
      )
    }

  Column(
    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
      YourEpisodesTile(sizeDp = 48)
      Spacer(Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Your Episodes",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
      }
    }

    HorizontalDivider(
      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
      modifier = Modifier.padding(bottom = 6.dp),
    )

    YourEpisodesActionRow(
      iconRes = R.drawable.play,
      label = "Play all",
      enabled = songs.isNotEmpty(),
      onClick = {
        onDismiss()
        playerConnection?.playQueue(
          queue =
            ListQueue(
              title = "Your Episodes",
              items = songs.map { it.toMediaMetadata().toMediaItem() },
            ),
          expandPlayer = true,
        )
      },
    )

    YourEpisodesActionRow(
      iconRes = R.drawable.shuffle,
      label = "Shuffle",
      enabled = songs.isNotEmpty(),
      onClick = {
        onDismiss()
        playerConnection?.playQueue(
          queue =
            ListQueue(
              title = "Your Episodes",
              items = songs.shuffled().map { it.toMediaMetadata().toMediaItem() },
            ),
          expandPlayer = true,
        )
      },
    )

    YourEpisodesActionRow(
      iconRes = R.drawable.download,
      label = "Download all",
      enabled = songs.isNotEmpty(),
      onClick = {
        onDismiss()
        downloadCoordinator.enqueueTrackItems(items = toEpisodeSongItems(songs))
      },
    )

    YourEpisodesActionRow(
      iconRes = R.drawable.ic_push_pin,
      label = if (isPinned) "Unpin from Home" else "Pin to Home",
      onClick = {
        onDismiss()
        coroutineScope.launch(Dispatchers.IO) {
          if (isPinned) {
            database.speedDialDao.delete(playlistId)
          } else {
            database.speedDialDao.insert(
              SpeedDialItem(
                id = playlistId,
                secondaryId = null,
                title = "Your Episodes",
                subtitle = subtitle,
                thumbnailUrl = songs.firstOrNull()?.song?.thumbnailUrl,
                type = "PLAYLIST",
              ),
            )
          }
        }
      },
    )

    YourEpisodesActionRow(
      iconRes = R.drawable.delete,
      label = "Clear played episodes",
      enabled = songs.isNotEmpty(),
      onClick = {
        onDismiss()
        val played = playlistSongs.filter { PodcastProgress.get(it.song.id)?.finished == true }
        if (played.isNotEmpty()) {
          echo.music.iad1tya.utils.CadenceBackgroundScope.io.launch {
            played.forEach { ps ->
              SavedEpisodesStore.setSavedInRoomAndPrefs(
                context = context,
                database = database,
                metadata =
                  echo.music.iad1tya.models.MediaMetadata(
                    id = ps.song.id,
                    title = ps.song.song.title,
                    artists = emptyList(),
                    duration = ps.song.song.duration,
                    thumbnailUrl = ps.song.song.thumbnailUrl,
                  ),
                saved = false,
                autoDownload = false,
                syncWatchLater = true,
              )
            }
          }
        }
        val msg =
          if (played.isEmpty()) "No finished episodes to clear"
          else "Cleared ${played.size} played episode${if (played.size == 1) "" else "s"}"
        showCadenceFeedback(
          message = msg,
          snackbarHostState = null,
          scope = coroutineScope,
          context = context,
        )
      },
    )

    YourEpisodesActionRow(
      iconRes = R.drawable.share,
      label = "Share",
      enabled = songs.isNotEmpty(),
      onClick = {
        onDismiss()
        val body =
          songs.take(15).joinToString("\n") { s ->
            val artist = s.artists.firstOrNull()?.name
            "• ${s.song.title}${if (!artist.isNullOrBlank()) " — $artist" else ""}"
          }
        val intent =
          Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Your Episodes")
            putExtra(Intent.EXTRA_TEXT, "Your Episodes ($subtitle)\n\n$body")
          }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share Your Episodes")) }
      },
    )
  }
}

@Composable
private fun YourEpisodesActionRow(
  iconRes: Int,
  label: String,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Start,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 14.dp),
  ) {
    val alpha = if (enabled) 1f else 0.4f
    Icon(
      painter = painterResource(iconRes),
      contentDescription = label,
      tint = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
      modifier = Modifier.size(22.dp),
    )
    Spacer(Modifier.width(16.dp))
    Text(
      text = label,
      fontSize = 15.5.sp,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
