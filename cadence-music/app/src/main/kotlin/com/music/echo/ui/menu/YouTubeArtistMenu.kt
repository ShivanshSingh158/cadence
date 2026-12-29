package echo.music.iad1tya.ui.menu

import android.content.Intent
import android.content.res.Configuration
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.innertube.models.ArtistItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.db.entities.SpeedDialItem
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.Material3MenuGroup
import echo.music.iad1tya.ui.component.Material3MenuItemData
import echo.music.iad1tya.ui.component.NewAction
import echo.music.iad1tya.ui.component.NewActionGrid
import echo.music.iad1tya.ui.component.YouTubeListItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeArtistMenu(
  artist: ArtistItem,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val libraryArtist by database.artist(artist.id).collectAsStateWithLifecycle(initialValue = null)
  val listenTogetherManager = LocalListenTogetherManager.current
  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true
  val isPinned by database.speedDialDao.isPinned(artist.id).collectAsStateWithLifecycle(initialValue = false)
  val localShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  val coroutineScope = rememberCoroutineScope()

  SpotifyTwoStageSheet(
    artworkUrl = artist.thumbnail,
    title = artist.title,
    subtitle = "",
    artworkShape = CircleShape,
  ) {
    item {
      NewActionGrid(
        actions =
          buildList {
            if (!isGuest) {
              artist.radioEndpoint?.let { watchEndpoint ->
                add(
                  NewAction(
                    icon = {
                      Icon(
                        painter = painterResource(R.drawable.radio),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    },
                    text = stringResource(R.string.start_an_radio),
                    onClick = {
                      playerConnection.playQueue(YouTubeQueue(watchEndpoint))
                      onDismiss()
                    },
                  ),
                )
              }
            }

            add(
              NewAction(
                icon = {
                  Icon(
                    painter = painterResource(if (isPinned) R.drawable.remove else R.drawable.add),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                },
                text = if (isPinned) "Unpin" else "Pin",
                onClick = {
                  coroutineScope.launch(Dispatchers.IO) {
                    if (isPinned) {
                      database.speedDialDao.delete(artist.id)
                    } else {
                      database.speedDialDao.insert(SpeedDialItem.fromYTItem(artist))
                    }
                  }
                  onDismiss()
                },
              ),
            )

            add(
              NewAction(
                icon = {
                  Icon(
                    painter = painterResource(R.drawable.share),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                },
                text = stringResource(R.string.share),
                onClick = {
                  onDismiss()
                  val openShare = localShareSheet
                  if (openShare != null) {
                    openShare(
                      echo.music.iad1tya.ui.component.CadenceShareTarget.Artist(
                        id = artist.id,
                        title = artist.title,
                        thumbnailUrl = artist.thumbnail,
                        fallbackUrl = artist.shareLink,
                      ),
                    )
                  } else {
                    val intent =
                      Intent().apply {
                        action = Intent.ACTION_SEND
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, artist.shareLink)
                      }
                    context.startActivity(Intent.createChooser(intent, null))
                  }
                },
              ),
            )
          },
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
        columns = if (isGuest) 1 else 3,
      )
    }

    item {
      Material3MenuGroup(
        items =
          listOf(
            Material3MenuItemData(
              title = {
                Text(
                  text =
                    if (libraryArtist?.artist?.bookmarkedAt != null)
                      stringResource(R.string.subscribed)
                    else stringResource(R.string.subscribe),
                )
              },
              icon = {
                Icon(
                  painter =
                    painterResource(
                      if (libraryArtist?.artist?.bookmarkedAt != null) {
                        R.drawable.subscribed
                      } else {
                        R.drawable.subscribe
                      },
                    ),
                  contentDescription = null,
                )
              },
              onClick = {
                val current = libraryArtist?.artist
                val willSubscribe = current?.bookmarkedAt == null
                database.query {
                  if (current != null) {
                    update(
                      current.copy(
                        bookmarkedAt = if (willSubscribe) java.time.LocalDateTime.now() else null,
                      ),
                    )
                  } else {
                    insert(
                      ArtistEntity(
                        id = artist.id,
                        name = artist.title,
                        channelId = artist.channelId,
                        thumbnailUrl = artist.thumbnail,
                        bookmarkedAt = java.time.LocalDateTime.now(),
                      ),
                    )
                  }
                }
                val chId = current?.channelId ?: artist.channelId
                if (!chId.isNullOrBlank()) {
                  echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                    context = context,
                    kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_SUBSCRIBE_ARTIST,
                    targetId = chId,
                    desiredSaved = willSubscribe,
                  )
                }
                if (willSubscribe) {
                  echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
                    context = context,
                    key = "artist:${artist.id}",
                  )
                } else {
                  echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
                    context = context,
                    key = "artist:${artist.id}",
                  )
                }
                echo.music.iad1tya.ui.component.showLibraryFeedback(
                  message =
                    if (willSubscribe) "Added to Your Library" else "Removed from Your Library",
                  snackbarHostState = null,
                  scope = coroutineScope,
                  context = context,
                )
              },
            ),
          ),
      )
    }
  }
}
