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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ArtistSongSortType
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.SpeedDialItem
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.ArtistListItem
import echo.music.iad1tya.ui.component.Material3MenuGroup
import echo.music.iad1tya.ui.component.Material3MenuItemData
import echo.music.iad1tya.ui.component.NewAction
import echo.music.iad1tya.ui.component.NewActionGrid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ArtistMenu(
  originalArtist: Artist,
  coroutineScope: CoroutineScope,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val listenTogetherManager = LocalListenTogetherManager.current
  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true
  val artistState = database.artist(originalArtist.id).collectAsStateWithLifecycle(initialValue = originalArtist)
  val artist = artistState.value ?: originalArtist
  val isPinned by database.speedDialDao.isPinned(artist.id).collectAsStateWithLifecycle(initialValue = false)
  val localShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current

  SpotifyTwoStageSheet(
    artworkUrl = artist.artist.thumbnailUrl,
    title = artist.artist.name,
    subtitle = if (artist.songCount > 0) "${artist.songCount} songs" else "",
    artworkShape = CircleShape,
  ) {
    item {
      NewActionGrid(
        actions =
          buildList {
            if (!isGuest) {
              if (artist.songCount > 0) {
                add(
                  NewAction(
                    icon = {
                      Icon(
                        painter = painterResource(R.drawable.play),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    },
                    text = stringResource(R.string.play),
                    onClick = {
                      coroutineScope.launch {
                        val songs =
                          withContext(Dispatchers.IO) {
                            database
                              .artistSongs(artist.id, ArtistSongSortType.CREATE_DATE, true)
                              .first()
                              .map { it.toMediaItem() }
                          }
                        playerConnection.playQueue(
                          ListQueue(
                            title = artist.artist.name,
                            items = songs,
                          ),
                        )
                      }
                      onDismiss()
                    },
                  ),
                )

                add(
                  NewAction(
                    icon = {
                      Icon(
                        painter = painterResource(R.drawable.shuffle),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    },
                    text = stringResource(R.string.shuffle),
                    onClick = {
                      coroutineScope.launch {
                        val songs =
                          withContext(Dispatchers.IO) {
                            database
                              .artistSongs(artist.id, ArtistSongSortType.CREATE_DATE, true)
                              .first()
                              .map { it.toMediaItem() }
                              .shuffled()
                          }
                        playerConnection.playQueue(
                          ListQueue(
                            title = artist.artist.name,
                            items = songs,
                          ),
                        )
                      }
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
                      database.speedDialDao.insert(
                        SpeedDialItem(
                          id = artist.id,
                          title = artist.artist.name,
                          subtitle = null,
                          thumbnailUrl = artist.artist.thumbnailUrl,
                          type = "ARTIST",
                        ),
                      )
                    }
                  }
                  onDismiss()
                },
              ),
            )

            if (artist.artist.isYouTubeArtist) {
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
                          title = artist.artist.name,
                          thumbnailUrl = artist.artist.thumbnailUrl,
                        ),
                      )
                    } else {
                      val intent =
                        Intent().apply {
                          action = Intent.ACTION_SEND
                          type = "text/plain"
                          putExtra(
                            Intent.EXTRA_TEXT,
                            "https://cadenceplay.vercel.app/artist/${artist.id}",
                          )
                        }
                      context.startActivity(Intent.createChooser(intent, null))
                    }
                  },
                ),
              )
            }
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
                    if (artist.artist.bookmarkedAt != null) stringResource(R.string.subscribed)
                    else stringResource(R.string.subscribe),
                )
              },
              icon = {
                Icon(
                  painter =
                    painterResource(
                      if (artist.artist.bookmarkedAt != null) R.drawable.subscribed
                      else R.drawable.subscribe,
                    ),
                  contentDescription = null,
                )
              },
              onClick = {
                val willSubscribe = artist.artist.bookmarkedAt == null
                database.transaction {
                  update(
                    artist.artist.copy(
                      bookmarkedAt = if (willSubscribe) java.time.LocalDateTime.now() else null,
                    ),
                  )
                }
                val isSpArtist = echo.music.iad1tya.ui.screens.library.LibraryClassifier.isSpotifyArtist(artist.id)
                if (isSpArtist) {
                  val spId = artist.id.removePrefix(echo.music.iad1tya.ui.screens.library.LibraryClassifier.SPOTIFY_ARTIST_PREFIX)
                  echo.music.iad1tya.utils.CadenceBackgroundScope.io.launch {
                    com.music.echo.spotify.SpotifyTwoWaySyncManager.setArtistFollowed(context, spId, willSubscribe)
                  }
                } else {
                  artist.artist.channelId?.takeIf { it.isNotBlank() }?.let { chId ->
                    echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                      context = context,
                      kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_SUBSCRIBE_ARTIST,
                      targetId = chId,
                      desiredSaved = willSubscribe,
                    )
                  }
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
