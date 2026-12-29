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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.SheetValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.utils.parseCookieString
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AddToPlaylistSortDescendingKey
import echo.music.iad1tya.constants.AddToPlaylistSortTypeKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.PlaylistSortType
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.ui.component.CreatePlaylistDialog
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.PlaylistsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistDialog(
  isVisible: Boolean,
  allowSyncing: Boolean = true,
  initialTextFieldValue: String? = null,
  targetSongIds: List<String>? = null,
  targetMetadata: echo.music.iad1tya.models.MediaMetadata? = null,
  onGetSong: suspend (Playlist) -> List<String>,
  onDismiss: () -> Unit,
  viewModel: PlaylistsViewModel = hiltViewModel(),
) {
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val (sortType, onSortTypeChange) =
    rememberEnumPreference(AddToPlaylistSortTypeKey, PlaylistSortType.NAME)
  val (sortDescending, onSortDescendingChange) =
    rememberPreference(AddToPlaylistSortDescendingKey, false)
  val playlists by viewModel.allPlaylists.collectAsStateWithLifecycle()
  val (innerTubeCookie) = rememberPreference(InnerTubeCookieKey, "")
  @Suppress("UNUSED_VARIABLE")
  val isLoggedIn = remember(innerTubeCookie) { "SAPISID" in parseCookieString(innerTubeCookie) }
  var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }

  var songIds by remember { mutableStateOf<List<String>?>(null) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var isSearchFocused by remember { mutableStateOf(false) }
  var showSortSheet by remember { mutableStateOf(false) }
  val addedPlaylistIds = remember { mutableStateMapOf<String, Boolean>() }
  val togglingPlaylistIds = remember { mutableStateMapOf<String, Boolean>() }
  val focusManager = LocalFocusManager.current

  val currentSong = playerConnection?.currentSong?.collectAsStateWithLifecycle(initialValue = null)?.value
  val isCurrentSongLiked = currentSong?.song?.liked == true
  val likedSongsCount by database.likedSongsCount().collectAsStateWithLifecycle(initialValue = 0)
  val rootSnackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current

  val editablePlaylists =
    remember(playlists) {
      playlists.filter { pl ->
        echo.music.iad1tya.ui.screens.library.LibraryClassifier.isEditablePlaylist(pl.playlist)
      }
    }

  val resolvedSongIds = targetSongIds ?: songIds
  val singleTargetSongId =
    resolvedSongIds?.takeIf { it.size == 1 }?.firstOrNull()?.takeIf { it.isNotBlank() }
      ?: targetMetadata?.id?.takeIf { it.isNotBlank() && targetSongIds == null }
  val targetSong by
    remember(singleTargetSongId) {
        if (!singleTargetSongId.isNullOrBlank()) database.song(singleTargetSongId)
        else kotlinx.coroutines.flow.flowOf(null)
      }
      .collectAsStateWithLifecycle(initialValue = null)
  val isSingleTarget = !singleTargetSongId.isNullOrBlank()
  val isTargetSongLiked =
    when {
      isSingleTarget -> targetSong?.song?.liked == true
      resolvedSongIds == null && playerConnection != null -> isCurrentSongLiked
      else -> false
    }
  val showLikedSongsRow =
    isSingleTarget || (resolvedSongIds == null && playerConnection != null)

  LaunchedEffect(isVisible) {
    if (!isVisible) {
      addedPlaylistIds.clear()
      searchQuery = ""
      songIds = null
      isSearchFocused = false
    }
  }

  // Resolve song IDs for legacy callers that did not pass targetSongIds (avoiding unnecessary
  // calls to onGetSong(playlists.first()) which can trigger side effects at some call sites).
  LaunchedEffect(isVisible, targetSongIds, editablePlaylists) {
    if (!isVisible) return@LaunchedEffect
    if (targetSongIds != null) {
      songIds = targetSongIds
      return@LaunchedEffect
    }
    val fallbackPlaylist = editablePlaylists.firstOrNull() ?: return@LaunchedEffect
    if (songIds != null) return@LaunchedEffect
    val ids =
      withContext(Dispatchers.IO) {
        runCatching { onGetSong(fallbackPlaylist) }.getOrDefault(emptyList())
      }
    if (ids.isNotEmpty()) {
      songIds = ids
    }
  }

  // Pre-check which editable playlists already contain the target song(s).
  LaunchedEffect(isVisible, editablePlaylists, resolvedSongIds) {
    if (!isVisible || editablePlaylists.isEmpty()) return@LaunchedEffect
    val ids = resolvedSongIds?.takeIf { it.isNotEmpty() } ?: return@LaunchedEffect
    val existingIds =
      withContext(Dispatchers.IO) {
        editablePlaylists.mapNotNull { pl ->
          val dupes = runCatching { database.playlistDuplicates(pl.id, ids) }.getOrDefault(emptyList())
          if (dupes.isNotEmpty()) pl.id else null
        }
      }
    existingIds.forEach { plId -> addedPlaylistIds[plId] = true }
  }

  val filteredPlaylists =
    remember(editablePlaylists, searchQuery, sortType, sortDescending, addedPlaylistIds.toMap()) {
      val base =
        if (searchQuery.isBlank()) editablePlaylists
        else editablePlaylists.filter { it.playlist.name.contains(searchQuery, ignoreCase = true) }
      val sorted =
        when (sortType) {
          PlaylistSortType.NAME -> base.sortedBy { it.playlist.name.lowercase() }
          PlaylistSortType.SONG_COUNT -> base.sortedBy { maxOf(it.songCount, it.playlist.remoteSongCount ?: 0) }
          PlaylistSortType.CREATE_DATE -> base.sortedBy { it.playlist.createdAt }
          PlaylistSortType.LAST_UPDATED -> base.sortedBy { it.playlist.lastUpdateTime }
        }
      val ordered = if (sortDescending) sorted.reversed() else sorted
      // Pin playlists that already contain this song right below "Liked Songs" so you see them at first glance.
      val (alreadyIn, others) = ordered.partition { addedPlaylistIds[it.id] == true }
      alreadyIn + others
    }

  val accentGreen = echo.music.iad1tya.ui.theme.CadenceTokens.accent
  val sheetBg = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet

  val hasReadOnlyPlaylists = playlists.size > editablePlaylists.size

  if (isVisible) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val isExpanded =
      sheetState.targetValue == SheetValue.Expanded || sheetState.currentValue == SheetValue.Expanded
    val useFullScreenLayout =
      isSearchFocused || searchQuery.isNotEmpty() || (editablePlaylists.size >= 5 && isExpanded)
    echo.music.iad1tya.ui.component.CadenceModalSheet(
      onDismissRequest = onDismiss,
      sheetState = sheetState,
      containerColor = sheetBg,
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
          // Expanded full-screen Cancel / Done header row (only shown in full-screen/search mode)
          if (useFullScreenLayout) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .statusBarsPadding()
                  .padding(horizontal = 20.dp, vertical = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Cancel",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier =
                  Modifier.clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
              )
              Text(
                text = "Done",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier =
                  Modifier.clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
              )
            }
          }

          // Header: "Saved in" + "New playlist" (only "New playlist" is clickable; drag sheet to resize)
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Saved in",
              color = Color.White,
              fontSize = 20.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "New playlist",
              color = accentGreen,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.SemiBold,
              modifier =
                Modifier.clip(RoundedCornerShape(8.dp))
                  .clickable { showCreatePlaylistDialog = true }
                  .padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }

          // Top Liked Songs row (exact Spotify signature tile) targeting the actual song(s)
          if (showLikedSongsRow) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    if (isSingleTarget && singleTargetSongId != null) {
                      val targetId = singleTargetSongId
                      echo.music.iad1tya.utils.CadenceBackgroundScope.io.launch {
                        val existing = database.song(targetId).firstOrNull()
                        val nextLiked: Boolean
                        val syncTitle: String
                        val syncArtist: String
                        if (existing != null) {
                          nextLiked = !existing.song.liked
                          database.query { update(existing.song.localToggleLike()) }
                          syncTitle = existing.song.title
                          syncArtist =
                            existing.artists.joinToString(" ") { it.name }.ifBlank {
                              targetMetadata?.artists?.joinToString(" ") { it.name }.orEmpty()
                            }
                        } else if (targetMetadata != null) {
                          nextLiked = true
                          database.query { insert(targetMetadata) { s -> s.localToggleLike() } }
                          syncTitle = targetMetadata.title
                          syncArtist = targetMetadata.artists.joinToString(" ") { it.name }
                        } else {
                          return@launch
                        }
                        if (!YouTube.cookie.isNullOrBlank()) {
                          echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                            context = context,
                            kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_SONG,
                            targetId = targetId,
                            desiredSaved = nextLiked,
                          )
                        }
                        if (nextLiked) {
                          echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
                            context = context,
                            key = "smart:liked",
                          )
                        }
                        withContext(Dispatchers.Main) {
                          echo.music.iad1tya.ui.component.showLibraryFeedback(
                            message =
                              if (nextLiked) "Added to Liked Songs"
                              else "Removed from Liked Songs",
                            snackbarHostState = rootSnackbarHostState,
                            scope = coroutineScope,
                            context = context,
                          )
                        }
                        com.music.echo.spotify.SpotifyTwoWaySyncManager.setSongLikedByMetadata(
                          context = context,
                          title = syncTitle,
                          artist = syncArtist,
                          liked = nextLiked,
                        )
                      }
                    } else if (playerConnection != null) {
                      // MusicService.toggleLike() already handles Room + LibrarySyncQueue + SpotifyTwoWaySyncManager + podcast/radio guard!
                      val willLike = !isCurrentSongLiked
                      playerConnection.toggleLike()
                      if (willLike) {
                        echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
                          context = context,
                          key = "smart:liked",
                        )
                      }
                      echo.music.iad1tya.ui.component.showLibraryFeedback(
                        message = if (willLike) "Added to Liked Songs" else "Removed from Liked Songs",
                        snackbarHostState = rootSnackbarHostState,
                        scope = coroutineScope,
                        context = context,
                      )
                    }
                  }
                  .padding(horizontal = 20.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                      Brush.linearGradient(
                        listOf(Color(0xFF5340FF), Color(0xFFB39DFF), Color(0xFFD7E9F7)),
                      ),
                    ),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.Favorite,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(22.dp),
                )
              }
              Spacer(Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Liked Songs",
                  color = Color.White,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = if (likedSongsCount == 1) "1 song" else "$likedSongsCount songs",
                  color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
                  fontSize = 13.sp,
                )
              }
              echo.music.iad1tya.ui.component.SaveToggleIcon(
                saved = isTargetSongLiked,
                size = 26.dp,
                unsavedTint = Color.White.copy(alpha = 0.68f),
                savedTint = accentGreen,
                contentDescription = if (isTargetSongLiked) "Liked" else "Like",
              )
            }
          }

          // Search bar + Sort button (expands search and hides Sort when focused, like Spotify)
          if (editablePlaylists.isNotEmpty()) {
            val searchActive = isSearchFocused || searchQuery.isNotEmpty()
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (searchActive) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = "Back",
                  tint = Color.White,
                  modifier =
                    Modifier.size(34.dp)
                      .clip(CircleShape)
                      .clickable {
                        searchQuery = ""
                        isSearchFocused = false
                        focusManager.clearFocus()
                      }
                      .padding(6.dp),
                )
              }

              Surface(
                color = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).height(40.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(Modifier.width(8.dp))
                  Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty() && !isSearchFocused) {
                      Text(
                        text = "Find playlist",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                      )
                    }
                    BasicTextField(
                      value = searchQuery,
                      onValueChange = { searchQuery = it },
                      singleLine = true,
                      textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                      cursorBrush = SolidColor(accentGreen),
                      modifier =
                        Modifier.fillMaxWidth()
                          .onFocusChanged { state ->
                            isSearchFocused = state.isFocused
                            if (state.isFocused) {
                              coroutineScope.launch { sheetState.expand() }
                            }
                          },
                    )
                  }
                }
              }

              if (!searchActive) {
                Surface(
                  color = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated,
                  shape = RoundedCornerShape(8.dp),
                  modifier =
                    Modifier.height(40.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .clickable { showSortSheet = true },
                ) {
                  Box(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = "Sort",
                      color = Color.White,
                      fontSize = 13.5.sp,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }
              }
            }
          } else {
            HorizontalDivider(
              color = Color.White.copy(alpha = 0.08f),
              modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 24.dp)
                  .padding(top = 20.dp, bottom = if (useFullScreenLayout) 24.dp else 84.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Box(
                modifier =
                  Modifier.size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.MusicNote,
                  contentDescription = null,
                  tint = Color.White.copy(alpha = 0.6f),
                  modifier = Modifier.size(26.dp),
                )
              }
              Spacer(Modifier.height(12.dp))
              Text(
                text =
                  if (hasReadOnlyPlaylists) "No editable playlists yet"
                  else "No playlists yet",
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text =
                  if (hasReadOnlyPlaylists) {
                    "Spotify & read-only playlists can't be edited here. Tap New playlist above."
                  } else {
                    "Tap New playlist above to organize your music."
                  },
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
              )
            }
          }

          if (filteredPlaylists.isEmpty() && searchQuery.isNotEmpty()) {
            Text(
              text = stringResource(R.string.no_results_found),
              color = Color.White.copy(alpha = 0.6f),
              fontSize = 14.sp,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            )
          }

          LazyColumn(
            modifier =
              Modifier.fillMaxWidth()
                .then(
                  if (useFullScreenLayout) Modifier.weight(1f)
                  else Modifier.heightIn(max = 420.dp),
                ),
            contentPadding =
              PaddingValues(
                top = 2.dp,
                bottom = if (useFullScreenLayout) 20.dp else 80.dp,
              ),
          ) {
            items(filteredPlaylists, key = { it.id }) { playlist ->
              val isAdded = addedPlaylistIds[playlist.id] == true
              val thumbUrl = playlist.thumbnails.firstOrNull()
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable {
                      if (togglingPlaylistIds[playlist.id] == true) return@clickable
                      togglingPlaylistIds[playlist.id] = true
                      val wasAdded = addedPlaylistIds[playlist.id] == true
                      // Optimistic instant Spotify-style toggle — never pops up "Already in playlist" or closes the sheet.
                      addedPlaylistIds[playlist.id] = !wasAdded
                      echo.music.iad1tya.utils.CadenceBackgroundScope.io.launch {
                        try {
                          val ids =
                            if (wasAdded) {
                              resolvedSongIds
                                ?: echo.music.iad1tya.utils.runSuspendCatching { onGetSong(playlist) }
                                  .getOrDefault(emptyList())
                            } else if (targetMetadata != null) {
                              database.query { insert(targetMetadata) }
                              resolvedSongIds?.takeIf { it.isNotEmpty() } ?: listOf(targetMetadata.id)
                            } else {
                              echo.music.iad1tya.utils.runSuspendCatching { onGetSong(playlist) }
                                .getOrDefault(resolvedSongIds.orEmpty())
                            }
                          if (ids.isEmpty()) {
                            withContext(Dispatchers.Main) {
                              addedPlaylistIds[playlist.id] = wasAdded
                              echo.music.iad1tya.ui.component.showCadenceFeedback(
                                message = "Couldn't update ${playlist.playlist.name}. Please try again.",
                                snackbarHostState = rootSnackbarHostState,
                                scope = coroutineScope,
                                context = context,
                              )
                            }
                            return@launch
                          }
                          withContext(Dispatchers.Main) { songIds = ids }
                          if (wasAdded) {
                            val maps = database.deleteSongsFromPlaylistAndReindex(playlist.id, ids)
                            playlist.playlist.browseId?.let { browseId ->
                              maps.forEach { map ->
                                map.setVideoId?.let { setVideoId ->
                                  YouTube.removeFromPlaylist(browseId, map.songId, setVideoId)
                                }
                              }
                            }
                            withContext(Dispatchers.Main) {
                              echo.music.iad1tya.ui.component.showCadenceFeedback(
                                message = "Removed from ${playlist.playlist.name}",
                                snackbarHostState = rootSnackbarHostState,
                                scope = coroutineScope,
                                context = context,
                              )
                            }
                          } else {
                            database.addSongToPlaylist(playlist, ids)
                            playlist.playlist.browseId?.let { plist ->
                              ids.forEach { YouTube.addToPlaylist(plist, it) }
                            }
                            withContext(Dispatchers.Main) {
                              echo.music.iad1tya.ui.component.showCadenceFeedback(
                                message = context.getString(R.string.added_to_playlist, playlist.playlist.name),
                                snackbarHostState = rootSnackbarHostState,
                                scope = coroutineScope,
                                context = context,
                              )
                            }
                          }
                        } catch (ce: kotlinx.coroutines.CancellationException) {
                          throw ce
                        } catch (e: Exception) {
                          withContext(Dispatchers.Main) {
                            addedPlaylistIds[playlist.id] = wasAdded
                            echo.music.iad1tya.ui.component.showCadenceFeedback(
                              message = echo.music.iad1tya.utils.AppError.from(e).userMessage,
                              snackbarHostState = rootSnackbarHostState,
                              scope = coroutineScope,
                              context = context,
                            )
                          }
                        } finally {
                          withContext(Dispatchers.Main) {
                            togglingPlaylistIds.remove(playlist.id)
                          }
                        }
                      }
                    }
                    .padding(horizontal = 20.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (!thumbUrl.isNullOrBlank()) {
                  AsyncImage(
                    model = thumbUrl,
                    contentDescription = playlist.playlist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(6.dp)),
                  )
                } else {
                  Box(
                    modifier =
                      Modifier.size(46.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.MusicNote,
                      contentDescription = null,
                      tint = Color.White.copy(alpha = 0.55f),
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = playlist.playlist.name,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val displayCount =
                    maxOf(playlist.songCount, playlist.playlist.remoteSongCount ?: 0)
                  Text(
                    text =
                      when {
                        displayCount == 0 -> "Empty"
                        displayCount == 1 -> "1 song"
                        else -> "$displayCount songs"
                      },
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                  )
                }
                Icon(
                  imageVector =
                    if (isAdded) Icons.Filled.CheckCircle else Icons.Filled.AddCircleOutline,
                  contentDescription = if (isAdded) "Added" else "Add",
                  tint = if (isAdded) accentGreen else Color.White.copy(alpha = 0.68f),
                  modifier = Modifier.size(24.dp),
                )
              }
            }
          }
        }

        // Subtle bottom fade + floating Spotify-green "Done" pill (compact mode only — no duplicate Done)
        if (!useFullScreenLayout) {
          Box(
            modifier =
              Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(Color.Transparent, sheetBg.copy(alpha = 0.92f), sheetBg),
                  ),
                )
                .padding(top = 18.dp, bottom = 14.dp),
            contentAlignment = Alignment.Center,
          ) {
            Button(
              onClick = onDismiss,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = accentGreen,
                  contentColor = Color.Black,
                ),
              shape = CircleShape,
              contentPadding = PaddingValues(horizontal = 36.dp, vertical = 11.dp),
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

  // Spotify-style "Sort by" bottom sheet
  if (showSortSheet) {
    val sortSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    echo.music.iad1tya.ui.component.CadenceModalSheet(
      onDismissRequest = { showSortSheet = false },
      sheetState = sortSheetState,
      containerColor = Color(0xFF212121),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      ) {
        Text(
          text = "Sort by",
          color = Color.White,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        listOf(
          PlaylistSortType.LAST_UPDATED to "Recently updated",
          PlaylistSortType.CREATE_DATE to "Recently added",
          PlaylistSortType.NAME to "Alphabetical",
          PlaylistSortType.SONG_COUNT to "Song count",
        ).forEach { (type, label) ->
          val selected = sortType == type
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable {
                  if (selected) onSortDescendingChange(!sortDescending)
                  else onSortTypeChange(type)
                  showSortSheet = false
                }
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = label,
              color = if (selected) accentGreen else Color.White,
              fontSize = 16.sp,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
            if (selected) {
              Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = accentGreen,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
  }

  if (showCreatePlaylistDialog) {
    CreatePlaylistDialog(
      onDismiss = { showCreatePlaylistDialog = false },
      initialTextFieldValue = initialTextFieldValue,
      allowSyncing = allowSyncing,
    )
  }
}
