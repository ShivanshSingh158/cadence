package echo.music.iad1tya.ui.menu

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.echo.spotify.SpotifyTwoWaySyncManager
import com.music.innertube.YouTube
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.R
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.db.entities.PlaylistSongMap
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.ui.component.CreatePlaylistDialog
import echo.music.iad1tya.ui.component.LocalSnackbarHostState
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.ui.screens.library.LibraryActivityStore
import echo.music.iad1tya.ui.screens.library.LibraryClassifier
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.CadenceBackgroundScope
import echo.music.iad1tya.utils.SavedEpisodesStore
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SaveCollectionMode {
  SONG,
  PODCAST_EPISODE,
}

/**
 * Single unified `Save to...` sheet replacing `AddToPlaylistDialog`, `AddToPlaylistDialogOnline`,
 * and `SavedInEpisodeSheet`.
 *
 * Guarantees:
 * - **Song mode:** Pinned Row 1 = `Liked Songs` (green ✓ if all selected liked, dash if mixed).
 * - **Podcast Episode mode:** Pinned Row 1 = `Your Episodes` (`Liked Songs` is NEVER shown!).
 * - Grouped clean sections: `Your playlists` (local), `YouTube Music`, `Spotify` (editable only:
 *   user-owned or collaborative; editorial/algorithmic playlists collapsed in a `Read-only` footer).
 * - Inline `+ New playlist` auto-checks the newly created playlist immediately.
 * - Diff-based `Save` button commits ONLY changed rows atomically on `CadenceBackgroundScope.io`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToCollectionSheet(
  isVisible: Boolean,
  mode: SaveCollectionMode,
  targetIds: List<String>,
  targetMetadatas: List<MediaMetadata>,
  headerTitle: String? = null,
  headerSubtitle: String? = null,
  headerThumbnailUrl: String? = null,
  allowCreatePlaylist: Boolean = true,
  allowSyncing: Boolean = true,
  initialPlaylistName: String? = null,
  onDismiss: () -> Unit,
) {
  if (!isVisible) return

  val context = LocalContext.current
  val database = LocalDatabase.current
  val snackbarHostState = LocalSnackbarHostState.current
  val scope = androidx.compose.runtime.rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val cleanIds = remember(targetIds) { targetIds.filter { it.isNotBlank() }.distinct() }
  val isSingleTarget = cleanIds.size == 1
  val primaryMeta = targetMetadatas.firstOrNull()
  val resolvedTitle =
    headerTitle ?: primaryMeta?.title ?: if (cleanIds.size > 1) "${cleanIds.size} items" else "Save to..."
  val resolvedSubtitle =
    headerSubtitle
      ?: primaryMeta?.artists?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() }
      ?: if (mode == SaveCollectionMode.PODCAST_EPISODE) "Podcast episode" else "Song"
  val resolvedThumb = headerThumbnailUrl ?: primaryMeta?.thumbnailUrl

  val allPlaylists by
    database.playlistsByCreateDateAsc().collectAsStateWithLifecycle(initialValue = emptyList())
  val likedCount by database.likedSongsCount().collectAsStateWithLifecycle(initialValue = 0)
  val savedEpisodeIds by
    remember(context) { SavedEpisodesStore.observeIdsStatic(context) }
      .collectAsStateWithLifecycle(initialValue = emptySet())

  // Classify playlists strictly into editable groups vs read-only editorial footer.
  val localPlaylists =
    remember(allPlaylists) {
      allPlaylists.filter { pl ->
        val e = pl.playlist
        !LibraryClassifier.isSystemSpecial(e) &&
          !LibraryClassifier.isPodcastShow(e) &&
          !LibraryClassifier.isSpotifyPlaylist(e) &&
          e.isEditable &&
          e.browseId.isNullOrBlank()
      }
    }
  val ytPlaylists =
    remember(allPlaylists) {
      allPlaylists.filter { pl ->
        val e = pl.playlist
        !LibraryClassifier.isSystemSpecial(e) &&
          !LibraryClassifier.isPodcastShow(e) &&
          !LibraryClassifier.isSpotifyPlaylist(e) &&
          e.isEditable &&
          !e.browseId.isNullOrBlank()
      }
    }
  val spotifyEditablePlaylists =
    remember(allPlaylists, mode) {
      if (mode == SaveCollectionMode.PODCAST_EPISODE) {
        // Music-only Spotify playlists do not accept podcast episodes here.
        emptyList()
      } else {
        allPlaylists.filter { pl ->
          val e = pl.playlist
          LibraryClassifier.isSpotifyPlaylist(e) &&
            !LibraryClassifier.isSpotifyYourEpisodes(e) &&
            e.isEditable
        }
      }
    }
  val readOnlySpotifyPlaylists =
    remember(allPlaylists, mode) {
      if (mode == SaveCollectionMode.PODCAST_EPISODE) {
        emptyList()
      } else {
        allPlaylists.filter { pl ->
          val e = pl.playlist
          LibraryClassifier.isSpotifyPlaylist(e) &&
            !LibraryClassifier.isSpotifyYourEpisodes(e) &&
            !e.isEditable
        }
      }
    }

  val totalEditableCount = localPlaylists.size + ytPlaylists.size + spotifyEditablePlaylists.size

  // Snapshot initial membership for diff-based commit (re-keyed strictly on cleanIds!).
  var initialPrimarySaved by remember(cleanIds, mode) { mutableStateOf(false) }
  var primaryPartial by remember(cleanIds, mode) { mutableStateOf(false) }
  var stagedPrimarySaved by remember(cleanIds, mode) { mutableStateOf(false) }
  val initialMembership = remember(cleanIds) { mutableStateMapOf<String, Boolean>() }
  val stagedMembership = remember(cleanIds) { mutableStateMapOf<String, Boolean>() }
  val partialMembership = remember(cleanIds) { mutableStateMapOf<String, Boolean>() }
  var hydratedMembership by remember(cleanIds) { mutableStateOf(false) }

  LaunchedEffect(cleanIds, mode, allPlaylists.size) {
    if (cleanIds.isEmpty()) {
      hydratedMembership = true
      return@LaunchedEffect
    }
    withContext(Dispatchers.IO) {
      val primaryAll: Boolean
      val primarySome: Boolean
      if (mode == SaveCollectionMode.PODCAST_EPISODE) {
        val currentSaved = SavedEpisodesStore.loadRecordsStatic(context).map { it.id }.toSet()
        val matched = cleanIds.count { it in currentSaved }
        primaryAll = matched == cleanIds.size
        primarySome = matched in 1 until cleanIds.size
      } else {
        val matched =
          cleanIds.count { id -> database.song(id).firstOrNull()?.song?.liked == true }
        primaryAll = matched == cleanIds.size
        primarySome = matched in 1 until cleanIds.size
      }
      val initMap = mutableMapOf<String, Boolean>()
      val partMap = mutableMapOf<String, Boolean>()
      (localPlaylists + ytPlaylists + spotifyEditablePlaylists).forEach { pl ->
        val dupes = database.playlistDuplicates(pl.id, cleanIds)
        initMap[pl.id] = dupes.size == cleanIds.size
        partMap[pl.id] = dupes.isNotEmpty() && dupes.size < cleanIds.size
      }
      withContext(Dispatchers.Main) {
        if (!hydratedMembership) {
          initialPrimarySaved = primaryAll
          stagedPrimarySaved = primaryAll
          primaryPartial = primarySome
        }
        initMap.forEach { (id, v) ->
          initialMembership[id] = v
          if (!hydratedMembership || id !in stagedMembership) {
            stagedMembership[id] = v
          }
        }
        partMap.forEach { (id, v) -> partialMembership[id] = v }
        hydratedMembership = true
      }
    }
  }

  var searchQuery by remember { mutableStateOf("") }
  var showReadOnly by remember { mutableStateOf(false) }
  var showCreateDialog by remember { mutableStateOf(false) }
  var isSaving by remember { mutableStateOf(false) }

  val matchesQuery: (Playlist) -> Boolean = { pl ->
    searchQuery.isBlank() || pl.playlist.name.contains(searchQuery.trim(), ignoreCase = true)
  }

  val changedPrimary = hydratedMembership && (stagedPrimarySaved != initialPrimarySaved)
  val playlistsToAdd =
    (localPlaylists + ytPlaylists + spotifyEditablePlaylists).filter { pl ->
      val wasIn = initialMembership[pl.id] == true
      val nowIn = stagedMembership[pl.id] == true
      !wasIn && nowIn
    }
  val playlistsToRemove =
    (localPlaylists + ytPlaylists + spotifyEditablePlaylists).filter { pl ->
      val wasIn = initialMembership[pl.id] == true
      val nowIn = stagedMembership[pl.id] == true
      wasIn && !nowIn
    }
  val totalChanges =
    (if (changedPrimary) 1 else 0) + playlistsToAdd.size + playlistsToRemove.size

  if (showCreateDialog) {
    CreatePlaylistDialog(
      onDismiss = { showCreateDialog = false },
      initialTextFieldValue = initialPlaylistName,
      allowSyncing = allowSyncing,
    )
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = CadenceTokens.surfaceSheet,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Header: Art + Title + Entity Badge
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
      ) {
        AsyncImage(
          model = resolvedThumb,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(48.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(CadenceTokens.surfaceElevated),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = resolvedTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = resolvedSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = CadenceTokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(Modifier.width(8.dp))
        Box(
          modifier =
            Modifier.clip(CircleShape)
              .background(CadenceTokens.surfaceElevated)
              .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Text(
            text =
              when {
                mode == SaveCollectionMode.PODCAST_EPISODE -> "Episode"
                cleanIds.size > 1 -> "${cleanIds.size} songs"
                else -> "Song"
              },
            style = MaterialTheme.typography.labelSmall,
            color = CadenceTokens.textSecondary,
          )
        }
      }

      Spacer(Modifier.height(8.dp))

      // Smart search bar when > 8 editable playlists
      if (totalEditableCount > 8) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search playlists…") },
          singleLine = true,
          leadingIcon = {
            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          },
          shape = RoundedCornerShape(12.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = CadenceTokens.surfaceCard,
              unfocusedContainerColor = CadenceTokens.surfaceCard,
              focusedBorderColor = CadenceTokens.positive,
              unfocusedBorderColor = Color.Transparent,
            ),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
      }

      LazyColumn(
        contentPadding = PaddingValues(vertical = 4.dp),
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
      ) {
        // Pinned Row 1: Liked Songs (Song mode) OR Your Episodes (Podcast Episode mode — NEVER Liked Songs!)
        item(key = "primary_collection_row") {
          val isChecked = stagedPrimarySaved
          val isPartial = !isChecked && primaryPartial && !changedPrimary
          val label =
            if (mode == SaveCollectionMode.PODCAST_EPISODE) "Your Episodes" else "Liked Songs"
          val countText =
            if (mode == SaveCollectionMode.PODCAST_EPISODE) {
              val n = savedEpisodeIds.size
              if (n == 1) "1 episode" else "$n episodes"
            } else {
              if (likedCount == 1) "1 song" else "$likedCount songs"
            }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clickable {
                  primaryPartial = false
                  stagedPrimarySaved = !stagedPrimarySaved
                }
                .padding(horizontal = 20.dp, vertical = 10.dp),
          ) {
            if (mode == SaveCollectionMode.PODCAST_EPISODE) {
              YourEpisodesTile(sizeDp = 44)
            } else {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(
                  androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(Color(0xFF450AF5), Color(0xFF8E8EE5), Color(0xFFC4EFD9)),
                  ),
                ),
              ) {
                Icon(
                  painter = painterResource(R.drawable.favorite),
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
              )
              Text(
                text =
                  if (mode == SaveCollectionMode.PODCAST_EPISODE && !YouTube.cookie.isNullOrBlank()) {
                    "$countText • Syncs with Watch Later"
                  } else {
                    countText
                  },
                style = MaterialTheme.typography.bodySmall,
                color = CadenceTokens.textSecondary,
              )
            }
            SaveCheckIndicator(checked = isChecked, partial = isPartial)
          }
          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            color = CadenceTokens.hairline,
          )
        }

        // Inline New playlist button
        if (allowCreatePlaylist) {
          item(key = "new_playlist_row") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { showCreateDialog = true }
                  .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(CadenceTokens.surfaceElevated),
              ) {
                Icon(
                  painter = painterResource(R.drawable.add),
                  contentDescription = null,
                  tint = CadenceTokens.textPrimary,
                  modifier = Modifier.size(22.dp),
                )
              }
              Spacer(Modifier.width(14.dp))
              Text(
                text = "New playlist",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }

        // Section: Your playlists (Local)
        val filteredLocal = localPlaylists.filter(matchesQuery)
        if (filteredLocal.isNotEmpty()) {
          item(key = "hdr_local") {
            SectionHeaderLabel("YOUR PLAYLISTS")
          }
          items(filteredLocal, key = { "loc_${it.id}" }) { pl ->
            PlaylistCheckRow(
              playlist = pl,
              sourceLabel = "On device",
              itemUnit = if (mode == SaveCollectionMode.PODCAST_EPISODE) "item" else "song",
              checked = stagedMembership[pl.id] == true,
              partial = (stagedMembership[pl.id] != true) && (partialMembership[pl.id] == true) && (initialMembership[pl.id] == stagedMembership[pl.id]),
              onToggle = {
                partialMembership[pl.id] = false
                stagedMembership[pl.id] = !(stagedMembership[pl.id] == true)
              },
            )
          }
        }

        // Section: YouTube Music
        val filteredYt = ytPlaylists.filter(matchesQuery)
        if (filteredYt.isNotEmpty()) {
          item(key = "hdr_yt") {
            SectionHeaderLabel("YOUTUBE MUSIC")
          }
          items(filteredYt, key = { "yt_${it.id}" }) { pl ->
            PlaylistCheckRow(
              playlist = pl,
              sourceLabel = "YouTube Music",
              itemUnit = if (mode == SaveCollectionMode.PODCAST_EPISODE) "item" else "song",
              checked = stagedMembership[pl.id] == true,
              partial = (stagedMembership[pl.id] != true) && (partialMembership[pl.id] == true) && (initialMembership[pl.id] == stagedMembership[pl.id]),
              onToggle = {
                partialMembership[pl.id] = false
                stagedMembership[pl.id] = !(stagedMembership[pl.id] == true)
              },
            )
          }
        }

        // Section: Spotify (editable only: user-owned or collaborative!)
        val filteredSp = spotifyEditablePlaylists.filter(matchesQuery)
        if (filteredSp.isNotEmpty()) {
          item(key = "hdr_sp") {
            SectionHeaderLabel("SPOTIFY")
          }
          items(filteredSp, key = { "sp_${it.id}" }) { pl ->
            PlaylistCheckRow(
              playlist = pl,
              sourceLabel = "Spotify",
              itemUnit = "song",
              checked = stagedMembership[pl.id] == true,
              partial = (stagedMembership[pl.id] != true) && (partialMembership[pl.id] == true) && (initialMembership[pl.id] == stagedMembership[pl.id]),
              onToggle = {
                partialMembership[pl.id] = false
                stagedMembership[pl.id] = !(stagedMembership[pl.id] == true)
              },
            )
          }
        }

        // Footnote for episodes
        if (mode == SaveCollectionMode.PODCAST_EPISODE) {
          item(key = "ep_footnote") {
            Text(
              text = "Episodes save to Your Episodes & custom playlists.",
              style = MaterialTheme.typography.bodySmall,
              color = CadenceTokens.textSecondary,
              modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
          }
        }

        // Collapsed Read-only Editorial Spotify playlists footer (Discover Weekly / Daily Mix / Radio)
        if (readOnlySpotifyPlaylists.isNotEmpty()) {
          item(key = "readonly_footer") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { showReadOnly = !showReadOnly }
                  .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.lock),
                contentDescription = null,
                tint = CadenceTokens.textSecondary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = "Read-only Spotify playlists (${readOnlySpotifyPlaylists.size})",
                style = MaterialTheme.typography.bodySmall,
                color = CadenceTokens.textSecondary,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = if (showReadOnly) "Hide" else "Show",
                style = MaterialTheme.typography.labelSmall,
                color = CadenceTokens.positive,
              )
            }
            AnimatedVisibility(visible = showReadOnly) {
              Column {
                readOnlySpotifyPlaylists.forEach { pl ->
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                      Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                  ) {
                    AsyncImage(
                      model = pl.playlist.thumbnailUrl,
                      contentDescription = null,
                      contentScale = ContentScale.Crop,
                      modifier =
                        Modifier.size(36.dp)
                          .clip(RoundedCornerShape(6.dp))
                          .background(CadenceTokens.surfaceElevated),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = pl.playlist.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CadenceTokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "Read-only • Editorial playlist",
                        style = MaterialTheme.typography.labelSmall,
                        color = CadenceTokens.textTertiary,
                      )
                    }
                    Icon(
                      painter = painterResource(R.drawable.lock),
                      contentDescription = "Read-only",
                      tint = CadenceTokens.textTertiary,
                      modifier = Modifier.size(15.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      HorizontalDivider(color = CadenceTokens.hairline)

      // Bottom action bar: Cancel + Diff-based Save button
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      ) {
        TextButton(onClick = onDismiss) {
          Text("Cancel", color = CadenceTokens.textSecondary)
        }
        Button(
          enabled = !isSaving,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = CadenceTokens.positive,
              contentColor = Color.Black,
            ),
          shape = CircleShape,
          onClick = {
            if (totalChanges == 0) {
              onDismiss()
              return@Button
            }
            isSaving = true
            onDismiss()
            val primaryMetaSnapshot = primaryMeta
            val metasSnapshot = targetMetadatas.toList()
            val addSnapshot = playlistsToAdd.map { it.playlist }
            val removeSnapshot = playlistsToRemove.map { it.playlist }
            val shouldUpdatePrimary = changedPrimary
            val nextPrimarySaved = stagedPrimarySaved
            CadenceBackgroundScope.io.launch {
              val msg =
                commitSaveToCollectionDiff(
                  context = context,
                  database = database,
                  mode = mode,
                  cleanIds = cleanIds,
                  metasSnapshot = metasSnapshot,
                  primaryMetaSnapshot = primaryMetaSnapshot,
                  resolvedTitle = resolvedTitle,
                  resolvedThumb = resolvedThumb,
                  shouldUpdatePrimary = shouldUpdatePrimary,
                  nextPrimarySaved = nextPrimarySaved,
                  addSnapshot = addSnapshot,
                  removeSnapshot = removeSnapshot,
                  totalChanges = totalChanges,
                )
              withContext(Dispatchers.Main) {
                showCadenceFeedback(
                  message = msg,
                  snackbarHostState = snackbarHostState,
                  scope = scope,
                  context = context,
                )
              }
            }
          },
        ) {
          Text(
            text =
              if (totalChanges == 0) "Done"
              else "Save ($totalChanges)",
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

private suspend fun commitSaveToCollectionDiff(
  context: android.content.Context,
  database: echo.music.iad1tya.db.MusicDatabase,
  mode: SaveCollectionMode,
  cleanIds: List<String>,
  metasSnapshot: List<MediaMetadata>,
  primaryMetaSnapshot: MediaMetadata?,
  resolvedTitle: String,
  resolvedThumb: String?,
  shouldUpdatePrimary: Boolean,
  nextPrimarySaved: Boolean,
  addSnapshot: List<PlaylistEntity>,
  removeSnapshot: List<PlaylistEntity>,
  totalChanges: Int,
): String {
  var queuedCount = 0
  var anyError = false
  val now = LocalDateTime.now()

  if (shouldUpdatePrimary) {
    if (mode == SaveCollectionMode.PODCAST_EPISODE) {
      cleanIds.forEach { epId ->
        val meta =
          metasSnapshot.firstOrNull { it.id == epId }
            ?: MediaMetadata(
              id = epId,
              title = resolvedTitle,
              artists = emptyList(),
              duration = 0,
              thumbnailUrl = resolvedThumb,
            )
        val ok =
          SavedEpisodesStore.setSavedInRoomAndPrefs(
            context = context,
            database = database,
            metadata = meta,
            saved = nextPrimarySaved,
            autoDownload = nextPrimarySaved,
            syncWatchLater = true,
          )
        if (!ok) queuedCount++
      }
      if (nextPrimarySaved) {
        LibraryActivityStore.markOpenedStatic(context, "smart:your_episodes")
      }
    } else {
      runCatching {
        database.withTransaction {
          cleanIds.forEach { songId ->
            val meta = metasSnapshot.firstOrNull { it.id == songId } ?: primaryMetaSnapshot
            val existing = database.song(songId).firstOrNull()?.song
            if (existing == null && meta != null) {
              insert(meta)
              database.song(songId).firstOrNull()?.song?.let { ins ->
                update(
                  ins.copy(
                    liked = nextPrimarySaved,
                    likedDate = if (nextPrimarySaved) now else null,
                    inLibrary = if (nextPrimarySaved) ins.inLibrary ?: now else ins.inLibrary,
                  ),
                )
              }
            } else if (existing != null) {
              update(
                existing.copy(
                  liked = nextPrimarySaved,
                  likedDate = if (nextPrimarySaved) existing.likedDate ?: now else null,
                  inLibrary = if (nextPrimarySaved) existing.inLibrary ?: now else existing.inLibrary,
                ),
              )
            }
          }
        }
      }.onFailure { anyError = true }

      if (!YouTube.cookie.isNullOrBlank()) {
        cleanIds.forEach { songId ->
          echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
            context,
            echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_SONG,
            songId,
            nextPrimarySaved,
          )
          queuedCount++
        }
      }
      if (SpotifyTwoWaySyncManager.isEnabled(context)) {
        cleanIds.forEach { songId ->
          val meta = metasSnapshot.firstOrNull { it.id == songId }
          if (meta != null) {
            val spRes =
              SpotifyTwoWaySyncManager.setSongLikedByMetadata(
                context = context,
                title = meta.title,
                artist = meta.artists.firstOrNull()?.name.orEmpty(),
                liked = nextPrimarySaved,
              )
            if (spRes.isFailure) queuedCount++
          }
        }
      }
      if (nextPrimarySaved) {
        LibraryActivityStore.markOpenedStatic(context, "smart:liked")
      }
    }
  }

  if (addSnapshot.isNotEmpty() || removeSnapshot.isNotEmpty()) {
    val removedMapsByPl = mutableMapOf<String, List<PlaylistSongMap>>()
    runCatching {
      database.withTransaction {
        metasSnapshot.forEach { meta -> insert(meta) }
        addSnapshot.forEach { pl ->
          val existingIds = database.playlistDuplicates(pl.id, cleanIds).toSet()
          val toInsert = cleanIds.filterNot { it in existingIds }
          var pos = database.nextPlaylistPosition(pl.id)
          toInsert.forEach { songId ->
            insert(PlaylistSongMap(songId = songId, playlistId = pl.id, position = pos++))
          }
        }
        removeSnapshot.forEach { pl ->
          removedMapsByPl[pl.id] =
            database.deleteSongsFromPlaylistAndReindex(pl.id, cleanIds)
        }
      }
    }.onFailure { anyError = true }

    val ytSignedIn = !YouTube.cookie.isNullOrBlank()
    addSnapshot.forEach { pl ->
      when {
        LibraryClassifier.isSpotifyPlaylist(pl) -> {
          val spId =
            (pl.browseId ?: pl.id)
              .removePrefix(LibraryClassifier.SPOTIFY_BROWSE_PREFIX)
              .removePrefix(LibraryClassifier.SPOTIFY_PLAYLIST_PREFIX)
              .removePrefix(LibraryClassifier.SPOTIFY_PLAYLIST_LEGACY_PREFIX)
              .removePrefix("SP_PL_")
          val res = SpotifyTwoWaySyncManager.addTracksToPlaylist(context, spId, cleanIds)
          if (res.isFailure) queuedCount++
        }
        ytSignedIn && !pl.browseId.isNullOrBlank() -> {
          cleanIds.forEach { songId ->
            val res = YouTube.addToPlaylist(pl.browseId!!, songId)
            if (res.isFailure) queuedCount++
          }
        }
      }
      LibraryActivityStore.markOpenedStatic(context, "playlist:${pl.id}")
    }
    removeSnapshot.forEach { pl ->
      if (ytSignedIn && !pl.browseId.isNullOrBlank() && !LibraryClassifier.isSpotifyPlaylist(pl)) {
        removedMapsByPl[pl.id].orEmpty().forEach { map ->
          val setVid = map.setVideoId
          if (!setVid.isNullOrBlank()) {
            val res = YouTube.removeFromPlaylist(pl.browseId!!, map.songId, setVid)
            if (res.isFailure) queuedCount++
          }
        }
      }
    }
  }

  return when {
    anyError -> "Some changes couldn't be saved"
    queuedCount > 0 -> "Saved ($totalChanges) · Will sync online"
    else -> "Saved $totalChanges change${if (totalChanges == 1) "" else "s"}"
  }
}

@Composable
private fun SectionHeaderLabel(title: String) {
  Text(
    text = title,
    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
    fontWeight = FontWeight.SemiBold,
    color = CadenceTokens.textSecondary,
    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
  )
}

@Composable
private fun PlaylistCheckRow(
  playlist: Playlist,
  sourceLabel: String,
  itemUnit: String,
  checked: Boolean,
  partial: Boolean,
  onToggle: () -> Unit,
) {
  val count = maxOf(playlist.songCount, playlist.playlist.remoteSongCount ?: 0)
  val countStr = if (count == 1) "1 $itemUnit" else "$count ${itemUnit}s"
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onToggle)
        .padding(horizontal = 20.dp, vertical = 8.dp),
  ) {
    AsyncImage(
      model = playlist.playlist.thumbnailUrl ?: playlist.thumbnails.firstOrNull(),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(44.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(CadenceTokens.surfaceElevated),
    )
    Spacer(Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = playlist.playlist.name,
        style = MaterialTheme.typography.bodyLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "$sourceLabel • $countStr",
        style = MaterialTheme.typography.bodySmall,
        color = CadenceTokens.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    SaveCheckIndicator(checked = checked, partial = partial)
  }
}

@Composable
private fun SaveCheckIndicator(checked: Boolean, partial: Boolean = false) {
  when {
    checked -> {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(24.dp).clip(CircleShape).background(CadenceTokens.positive),
      ) {
        Icon(
          painter = painterResource(R.drawable.check),
          contentDescription = "Selected",
          tint = Color.Black,
          modifier = Modifier.size(15.dp),
        )
      }
    }
    partial -> {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(24.dp)
            .clip(CircleShape)
            .background(CadenceTokens.positive.copy(alpha = 0.25f)),
      ) {
        Box(
          modifier =
            Modifier.size(width = 10.dp, height = 2.dp)
              .background(CadenceTokens.positive, CircleShape),
        )
      }
    }
    else -> {
      Icon(
        painter = painterResource(R.drawable.ic_player_add_circle),
        contentDescription = "Not selected",
        tint = CadenceTokens.textSecondary,
        modifier = Modifier.size(24.dp),
      )
    }
  }
}
