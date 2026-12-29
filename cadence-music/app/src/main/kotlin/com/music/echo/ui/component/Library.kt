package echo.music.iad1tya.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavController
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.R
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.ui.menu.AlbumMenu
import echo.music.iad1tya.ui.menu.ArtistMenu
import echo.music.iad1tya.ui.menu.PlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.utils.libraryPlaylistRoute
import kotlinx.coroutines.CoroutineScope

@Composable
fun LibraryArtistListItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  artist: Artist,
  modifier: Modifier = Modifier,
) =
  ArtistListItem(
    artist = artist,
    trailingContent = {
      androidx.compose.material3.IconButton(
        onClick = {
          menuState.show {
            ArtistMenu(
              originalArtist = artist,
              coroutineScope = coroutineScope,
              onDismiss = menuState::dismiss,
            )
          }
        },
      ) {
        Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
      }
    },
    modifier =
      modifier.fillMaxWidth().clickable {
        navController.navigate(
          echo.music.iad1tya.ui.screens.library.LibraryClassifier.artistRoute(
            artist.id,
            artist.artist.name,
          ),
        )
      },
  )

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryArtistGridItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  artist: Artist,
  modifier: Modifier = Modifier,
) =
  ArtistGridItem(
    artist = artist,
    fillMaxWidth = true,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(
          onClick = {
            navController.navigate(
              echo.music.iad1tya.ui.screens.library.LibraryClassifier.artistRoute(
                artist.id,
                artist.artist.name,
              ),
            )
          },
          onLongClick = {
            menuState.show {
              ArtistMenu(
                originalArtist = artist,
                coroutineScope = coroutineScope,
                onDismiss = menuState::dismiss,
              )
            }
          },
        ),
  )

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryAlbumListItem(
  modifier: Modifier = Modifier,
  navController: NavController,
  menuState: MenuState,
  album: Album,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  showTrailingMenu: Boolean = false,
) =
  AlbumListItem(
    album = album,
    isActive = isActive,
    isPlaying = isPlaying,
    subtitleOverride =
      album.artists.joinToString { it.name }.takeIf { it.isNotBlank() }?.let { "Album • $it" }
        ?: "Album",
    trailingContent = {
      if (showTrailingMenu) {
        androidx.compose.material3.IconButton(
          onClick = {
            menuState.show {
              AlbumMenu(
                originalAlbum = album,
                navController = navController,
                onDismiss = menuState::dismiss,
              )
            }
          },
        ) {
          Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
        }
      }
    },
    modifier =
      modifier.fillMaxWidth().combinedClickable(
        onClick = {
          val route =
            if (album.id.startsWith("SP_ALB_")) {
              "spotify_album/${album.id.removePrefix("SP_ALB_")}"
            } else {
              "album/${album.id}"
            }
          navController.navigate(route)
        },
        onLongClick = {
          menuState.show {
            AlbumMenu(
              originalAlbum = album,
              navController = navController,
              onDismiss = menuState::dismiss,
            )
          }
        },
      ),
  )

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryAlbumGridItem(
  modifier: Modifier = Modifier,
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  album: Album,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
) =
  AlbumGridItem(
    album = album,
    isActive = isActive,
    isPlaying = isPlaying,
    coroutineScope = coroutineScope,
    fillMaxWidth = true,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(
          onClick = {
          val route =
            if (album.id.startsWith("SP_ALB_")) {
              "spotify_album/${album.id.removePrefix("SP_ALB_")}"
            } else {
              "album/${album.id}"
            }
          navController.navigate(route)
        },
          onLongClick = {
            menuState.show {
              AlbumMenu(
                originalAlbum = album,
                navController = navController,
                onDismiss = menuState::dismiss,
              )
            }
          },
        ),
  )

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryPlaylistListItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  playlist: Playlist,
  modifier: Modifier = Modifier,
  subtitleOverride: String? = null,
  showTrailingMenu: Boolean = false,
) {
  val openMenu: () -> Unit = {
    menuState.show {
      if (playlist.playlist.isEditable || playlist.songCount != 0) {
        PlaylistMenu(
          playlist = playlist,
          coroutineScope = coroutineScope,
          onDismiss = menuState::dismiss,
        )
      } else {
        playlist.playlist.browseId?.let { browseId ->
          YouTubePlaylistMenu(
            playlist =
              PlaylistItem(
                id = browseId,
                title = playlist.playlist.name,
                author = null,
                songCountText = null,
                thumbnail = playlist.thumbnails.getOrNull(0) ?: "",
                playEndpoint =
                  WatchEndpoint(
                    playlistId = browseId,
                    params = playlist.playlist.playEndpointParams,
                  ),
                shuffleEndpoint =
                  WatchEndpoint(
                    playlistId = browseId,
                    params = playlist.playlist.shuffleEndpointParams,
                  ),
                radioEndpoint =
                  WatchEndpoint(
                    playlistId = "RDAMPL$browseId",
                    params = playlist.playlist.radioEndpointParams,
                  ),
                isEditable = false,
              ),
            coroutineScope = coroutineScope,
            onDismiss = menuState::dismiss,
          )
        }
      }
    }
  }
  val resolvedSubtitle =
    subtitleOverride
      ?: echo.music.iad1tya.ui.screens.library.LibraryClassifier.playlistSubtitle(playlist)
  PlaylistListItem(
    playlist = playlist,
    subtitleOverride = resolvedSubtitle,
    trailingContent = {
      if (showTrailingMenu) {
        androidx.compose.material3.IconButton(onClick = openMenu) {
          Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
        }
      }
    },
    modifier =
      modifier.fillMaxWidth().combinedClickable(
        onClick = {
          navController.navigate(
            echo.music.iad1tya.ui.screens.library.LibraryClassifier.playlistRoute(playlist.playlist),
          )
        },
        onLongClick = openMenu,
      ),
  )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryPlaylistGridItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  playlist: Playlist,
  modifier: Modifier = Modifier,
  subtitleOverride: String? = null,
) =
  PlaylistGridItem(
    playlist = playlist,
    subtitleOverride =
      subtitleOverride
        ?: echo.music.iad1tya.ui.screens.library.LibraryClassifier.playlistSubtitle(playlist),
    fillMaxWidth = true,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(
          onClick = {
            navController.navigate(
              echo.music.iad1tya.ui.screens.library.LibraryClassifier.playlistRoute(playlist.playlist),
            )
          },
          onLongClick = {
            menuState.show {
              if (playlist.playlist.isEditable || playlist.songCount != 0) {
                PlaylistMenu(
                  playlist = playlist,
                  coroutineScope = coroutineScope,
                  onDismiss = menuState::dismiss,
                )
              } else {
                playlist.playlist.browseId?.let { browseId ->
                  YouTubePlaylistMenu(
                    playlist =
                      PlaylistItem(
                        id = browseId,
                        title = playlist.playlist.name,
                        author = null,
                        songCountText = null,
                        thumbnail = playlist.thumbnails.getOrNull(0) ?: "",
                        playEndpoint =
                          WatchEndpoint(
                            playlistId = browseId,
                            params = playlist.playlist.playEndpointParams,
                          ),
                        shuffleEndpoint =
                          WatchEndpoint(
                            playlistId = browseId,
                            params = playlist.playlist.shuffleEndpointParams,
                          ),
                        radioEndpoint =
                          WatchEndpoint(
                            playlistId = "RDAMPL$browseId",
                            params = playlist.playlist.radioEndpointParams,
                          ),
                        isEditable = false,
                      ),
                    coroutineScope = coroutineScope,
                    onDismiss = menuState::dismiss,
                  )
                }
              }
            }
          },
        ),
  )
