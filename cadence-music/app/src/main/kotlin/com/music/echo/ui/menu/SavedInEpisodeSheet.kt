package echo.music.iad1tya.ui.menu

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.R
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.db.entities.PlaylistSongMap
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.ui.component.CadenceModalSheet
import echo.music.iad1tya.ui.component.CreatePlaylistDialog
import echo.music.iad1tya.ui.screens.library.LibraryClassifier
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Green rounded bookmark tile matching Spotify's "Your Episodes" row. */
@Composable
fun YourEpisodesTile(modifier: Modifier = Modifier, sizeDp: Int = 48) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(sizeDp.dp)
        .clip(RoundedCornerShape(if (sizeDp >= 40) 8.dp else 4.dp))
        .background(Color(0xFF006450)),
  ) {
    Icon(
      imageVector = Icons.Rounded.Bookmark,
      contentDescription = null,
      tint = SpotifyGreenAccent,
      modifier = Modifier.size((sizeDp * 0.52f).dp),
    )
  }
}

/**
 * Spotify-style "Saved in" sheet for podcast episodes:
 * Pinned "Your Episodes" row (keeps the episode as an episode, NOT a song),
 * search bar ("Find playlist"), editable user playlists with + / green check toggle,
 * "New playlist" creation, compact auto-sizing, and a single Done control.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedInEpisodeSheet(
  episode: SongItem,
  isSavedInYourEpisodes: Boolean,
  savedEpisodesCount: Int,
  onToggleYourEpisodes: () -> Unit,
  onDismiss: () -> Unit,
) {
  val database = LocalDatabase.current
  val scope = rememberCoroutineScope()
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val sheetBg =
    when {
      isNothing -> nothingTokens.surface1
      MaterialTheme.colorScheme.background == Color.White -> MaterialTheme.colorScheme.surfaceContainerLow
      else -> echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet
    }
  val textPrimary = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface
  val textSecondary =
    if (isNothing) nothingTokens.textSecondary else MaterialTheme.colorScheme.onSurfaceVariant

  val playlists by
    database.playlistsByCreateDateAsc().collectAsStateWithLifecycle(initialValue = emptyList())
  var searchQuery by remember { mutableStateOf("") }
  var isSearchFocused by remember { mutableStateOf(false) }
  var showCreatePlaylist by remember { mutableStateOf(false) }
  val addedPlaylistIds = remember { mutableStateMapOf<String, Boolean>() }

  if (showCreatePlaylist) {
    CreatePlaylistDialog(onDismiss = { showCreatePlaylist = false })
  }

  val editablePlaylists =
    remember(playlists) {
      playlists.filter { pl -> LibraryClassifier.isEditablePlaylist(pl.playlist) }
    }
  val hasReadOnlyPlaylists = playlists.size > editablePlaylists.size

  // Single pre-check query instead of collecting a Room Flow per playlist row.
  LaunchedEffect(editablePlaylists, episode.id) {
    if (editablePlaylists.isEmpty()) return@LaunchedEffect
    val existingIds =
      withContext(Dispatchers.IO) {
        editablePlaylists.mapNotNull { pl ->
          val dupes =
            runCatching { database.playlistDuplicates(pl.id, listOf(episode.id)) }
              .getOrDefault(emptyList())
          if (dupes.isNotEmpty()) pl.id else null
        }
      }
    existingIds.forEach { plId -> addedPlaylistIds[plId] = true }
  }

  val filteredPlaylists =
    remember(editablePlaylists, searchQuery) {
      if (searchQuery.isBlank()) editablePlaylists
      else editablePlaylists.filter { it.playlist.name.contains(searchQuery.trim(), ignoreCase = true) }
    }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
  val isExpanded =
    sheetState.targetValue == SheetValue.Expanded || sheetState.currentValue == SheetValue.Expanded
  val useFullScreenLayout =
    isSearchFocused || searchQuery.isNotEmpty() || (editablePlaylists.size >= 5 && isExpanded)

  CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetBg,
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Expanded Cancel / Done row only in full-screen/search mode (no duplicate Done button)
        if (useFullScreenLayout) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier =
              Modifier.fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp),
          ) {
            Text(
              text = "Cancel",
              color = textSecondary,
              fontSize = 15.sp,
              modifier = Modifier.clickable(onClick = onDismiss).padding(vertical = 6.dp),
            )
            Text(
              text = "Done",
              color = textPrimary,
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.clickable(onClick = onDismiss).padding(vertical = 6.dp),
            )
          }
        }

        // "Saved in" + green "New playlist"
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
          Text(
            text = "Saved in",
            color = textPrimary,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "New playlist",
            color = SpotifyGreenAccent,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .clickable { showCreatePlaylist = true }
                .padding(horizontal = 6.dp, vertical = 4.dp),
          )
        }

        // Pinned "Your Episodes" row — delegates cleanly to caller (no duplicate Room transaction!)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clickable { onToggleYourEpisodes() }
              .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
          YourEpisodesTile(sizeDp = 48)
          Spacer(Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Your Episodes",
              color = textPrimary,
              fontSize = 16.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (savedEpisodesCount == 1) "1 episode"
                else "$savedEpisodesCount episodes",
              color = textSecondary,
              fontSize = 13.sp,
            )
          }
          Icon(
            imageVector =
              if (isSavedInYourEpisodes) Icons.Rounded.CheckCircle
              else Icons.Rounded.AddCircleOutline,
            contentDescription = null,
            tint = if (isSavedInYourEpisodes) SpotifyGreenAccent else textSecondary,
            modifier = Modifier.size(26.dp),
          )
        }

        HorizontalDivider(
          color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
          thickness = 0.6.dp,
          modifier = Modifier.padding(vertical = 8.dp),
        )

        if (editablePlaylists.isNotEmpty()) {
          // "Find playlist" search box
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = textSecondary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
              if (searchQuery.isEmpty() && !isSearchFocused) {
                Text(
                  text = "Find playlist",
                  color = textSecondary,
                  fontSize = 14.sp,
                )
              }
              BasicTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                textStyle = TextStyle(color = textPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(SpotifyGreenAccent),
                modifier =
                  Modifier.fillMaxWidth()
                    .onFocusChanged { state ->
                      isSearchFocused = state.isFocused
                      if (state.isFocused) {
                        scope.launch { runCatching { sheetState.expand() } }
                      }
                    },
              )
            }
          }

          Spacer(Modifier.height(6.dp))

          if (filteredPlaylists.isEmpty()) {
            Text(
              text = "No matching playlists",
              color = textSecondary,
              fontSize = 14.sp,
              textAlign = TextAlign.Center,
              modifier =
                Modifier.fillMaxWidth()
                  .padding(vertical = 24.dp, horizontal = 20.dp)
                  .padding(bottom = if (useFullScreenLayout) 0.dp else 72.dp),
            )
          } else {
            LazyColumn(
              modifier =
                Modifier.fillMaxWidth()
                  .then(
                    if (useFullScreenLayout) Modifier.weight(1f)
                    else Modifier.heightIn(max = 360.dp),
                  ),
              contentPadding = PaddingValues(bottom = if (useFullScreenLayout) 20.dp else 80.dp),
            ) {
              items(filteredPlaylists, key = { it.id }) { pl ->
                val isInPlaylist = addedPlaylistIds[pl.id] == true
                val thumb = pl.thumbnails.firstOrNull()
                val displayCount = maxOf(pl.songCount, pl.playlist.remoteSongCount ?: 0)
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier =
                    Modifier.fillMaxWidth()
                      .clickable {
                        val wasAdded = addedPlaylistIds[pl.id] == true
                        addedPlaylistIds[pl.id] = !wasAdded
                        scope.launch(Dispatchers.IO) {
                          runCatching {
                            if (wasAdded) {
                              val maps =
                                database.playlistSongMaps(pl.id, 0).filter {
                                  it.songId == episode.id
                                }
                              database.transaction {
                                maps.forEach { map ->
                                  move(map.playlistId, map.position, Int.MAX_VALUE)
                                  delete(map.copy(position = Int.MAX_VALUE))
                                }
                              }
                              pl.playlist.browseId?.let { browseId ->
                                maps.forEach { map ->
                                  map.setVideoId?.let { setVideoId ->
                                    YouTube.removeFromPlaylist(browseId, map.songId, setVideoId)
                                  }
                                }
                              }
                            } else {
                              database.transaction {
                                insert(episode.toMediaMetadata())
                                insert(
                                  PlaylistSongMap(
                                    songId = episode.id,
                                    playlistId = pl.id,
                                    position = nextPlaylistPosition(pl.id),
                                  ),
                                )
                              }
                              pl.playlist.browseId?.let { browseId ->
                                YouTube.addToPlaylist(browseId, episode.id)
                              }
                            }
                          }
                        }
                      }
                      .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                  if (!thumb.isNullOrBlank()) {
                    AsyncImage(
                      model = thumb,
                      contentDescription = pl.playlist.name,
                      contentScale = ContentScale.Crop,
                      modifier =
                        Modifier.size(46.dp)
                          .clip(RoundedCornerShape(6.dp))
                          .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    )
                  } else {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.size(46.dp)
                          .clip(RoundedCornerShape(6.dp))
                          .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                      Icon(
                        painter = painterResource(R.drawable.music_note),
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                  Spacer(Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = pl.playlist.name,
                      color = textPrimary,
                      fontSize = 15.5.sp,
                      fontWeight = FontWeight.Medium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text =
                        when (displayCount) {
                          0 -> "Empty"
                          1 -> "1 song"
                          else -> "$displayCount songs"
                        },
                      color = textSecondary,
                      fontSize = 12.5.sp,
                    )
                  }
                  Icon(
                    imageVector =
                      if (isInPlaylist) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                    contentDescription = null,
                    tint = if (isInPlaylist) SpotifyGreenAccent else textSecondary,
                    modifier = Modifier.size(24.dp),
                  )
                }
              }
            }
          }
        } else {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp, bottom = if (useFullScreenLayout) 24.dp else 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(52.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)),
            ) {
              Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = textSecondary,
                modifier = Modifier.size(24.dp),
              )
            }
            Spacer(Modifier.height(10.dp))
            Text(
              text =
                if (hasReadOnlyPlaylists) "No editable playlists yet"
                else "No playlists yet",
              color = textPrimary,
              fontSize = 15.5.sp,
              fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text =
                if (hasReadOnlyPlaylists) {
                  "Spotify & read-only playlists can't be edited here. Tap New playlist above."
                } else {
                  "Tap New playlist above to organize your episodes."
                },
              color = textSecondary,
              fontSize = 13.sp,
              textAlign = TextAlign.Center,
            )
          }
        }
      }

      // Single floating green "Done" pill in compact mode only
      if (!useFullScreenLayout) {
        Surface(
          onClick = onDismiss,
          shape = CircleShape,
          color = SpotifyGreenAccent,
          contentColor = Color.Black,
          shadowElevation = 6.dp,
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .padding(bottom = 14.dp)
              .height(44.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
          ) {
            Text(
              text = "Done",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}
