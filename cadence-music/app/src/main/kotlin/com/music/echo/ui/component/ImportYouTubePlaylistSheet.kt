package echo.music.iad1tya.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.music.innertube.YouTube
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.R
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.db.entities.PlaylistSongMap
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.onlinePlaylistIdFromUrl
import echo.music.iad1tya.utils.onlinePlaylistRoute
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Unified CadenceModalSheet for importing a YouTube Music playlist URL into Your Library.
 * Fetches tracks and saves a local copy with inline progress, with an "Open only" fallback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportYouTubePlaylistSheet(
  onDismiss: () -> Unit,
  onOpenOnline: (String) -> Unit,
  onImportedLocal: (String) -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val focusRequester = remember { FocusRequester() }

  var urlField by remember { mutableStateOf(TextFieldValue("")) }
  var saveAsLocalCopy by remember { mutableStateOf(true) }
  var isImporting by remember { mutableStateOf(false) }
  var progressText by remember { mutableStateOf<String?>(null) }
  var progressFraction by remember { mutableFloatStateOf(0f) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  // Auto-fill if clipboard already holds a valid YouTube Music playlist link
  LaunchedEffect(Unit) {
    val clipText = runCatching { clipboard.getText()?.text.orEmpty() }.getOrDefault("")
    if (onlinePlaylistIdFromUrl(clipText) != null) {
      urlField = TextFieldValue(clipText.trim())
    }
    delay(220)
    runCatching { focusRequester.requestFocus() }
  }

  val parsedId = remember(urlField.text) { onlinePlaylistIdFromUrl(urlField.text) }

  val startImport: () -> Unit = {
    val targetId = parsedId
    if (targetId == null) {
      errorMessage = context.getString(R.string.invalid_playlist_url)
    } else if (!isImporting) {
      if (!saveAsLocalCopy) {
        val route = onlinePlaylistRoute(targetId)
        if (route != null) {
          onDismiss()
          onOpenOnline(route)
        }
      } else {
        isImporting = true
        errorMessage = null
        progressText = "Fetching playlist details…"
        progressFraction = 0.15f
        scope.launch(Dispatchers.IO) {
          val pageResult = runCatching { YouTube.playlist(targetId).getOrThrow() }
          pageResult.fold(
            onSuccess = { page ->
              val allSongs = page.songs.toMutableList()
              var continuation = page.songsContinuation
              var pages = 0
              while (!continuation.isNullOrBlank() && pages < 5) {
                pages++
                withContext(Dispatchers.Main) {
                  progressText = "Loading tracks (${allSongs.size} loaded)…"
                  progressFraction = (0.25f + pages * 0.1f).coerceAtMost(0.75f)
                }
                val contResult = runCatching {
                  YouTube.playlistContinuation(continuation).getOrNull()
                }.getOrNull() ?: break
                allSongs.addAll(contResult.songs)
                continuation = contResult.continuation
              }

              withContext(Dispatchers.Main) {
                progressText = "Saving ${allSongs.size} tracks to Your Library…"
                progressFraction = 0.85f
              }

              val now = LocalDateTime.now()
              val playlistEntity =
                PlaylistEntity(
                  name = page.playlist.title.ifBlank { "Imported Playlist" },
                  browseId = null, // Owned local copy survives account logout
                  bookmarkedAt = now,
                  lastUpdateTime = now,
                  thumbnailUrl = page.playlist.thumbnail,
                  isEditable = true,
                  isLocal = true,
                )
              database.query {
                insert(playlistEntity)
                allSongs.forEachIndexed { idx, songItem ->
                  insert(songItem.toMediaMetadata())
                  insert(
                    PlaylistSongMap(
                      playlistId = playlistEntity.id,
                      songId = songItem.id,
                      position = idx,
                    ),
                  )
                }
              }

              withContext(Dispatchers.Main) {
                isImporting = false
                progressFraction = 1f
                onDismiss()
                onImportedLocal(playlistEntity.id)
              }
            },
            onFailure = { err ->
              withContext(Dispatchers.Main) {
                isImporting = false
                progressText = null
                progressFraction = 0f
                errorMessage =
                  err.message?.takeIf { it.isNotBlank() }
                    ?: "Couldn't import playlist. Check your connection or tap Open only."
              }
            },
          )
        }
      }
    }
  }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  CadenceModalSheet(
    onDismissRequest = { if (!isImporting) onDismiss() },
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = stringResource(R.string.import_youtube_music_playlist_title),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = CadenceTokens.textPrimary,
        )
        Text(
          text = stringResource(R.string.import_youtube_music_playlist_desc),
          style = MaterialTheme.typography.bodySmall,
          color = CadenceTokens.textSecondary,
        )
      }

      OutlinedTextField(
        value = urlField,
        onValueChange = {
          urlField = it
          errorMessage = null
        },
        enabled = !isImporting,
        singleLine = true,
        label = { Text("YouTube Music playlist URL") },
        placeholder = { Text("https://music.youtube.com/playlist?list=…") },
        isError = errorMessage != null,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { startImport() }),
        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
      )

      if (errorMessage != null) {
        Text(
          text = errorMessage.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      if (isImporting) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          LinearProgressIndicator(
            progress = { progressFraction },
            color = CadenceTokens.accent,
            modifier = Modifier.fillMaxWidth(),
          )
          Text(
            text = progressText.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = CadenceTokens.textSecondary,
          )
        }
      } else {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clickable { saveAsLocalCopy = !saveAsLocalCopy }
              .padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
              text = "Save as editable copy",
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
              color = CadenceTokens.textPrimary,
            )
            Text(
              text = "Keeps songs in Your Library even if you sign out",
              style = MaterialTheme.typography.bodySmall,
              color = CadenceTokens.textSecondary,
            )
          }
          EchoSwitch(
            checked = saveAsLocalCopy,
            onCheckedChange = { saveAsLocalCopy = it },
          )
        }
      }

      Spacer(Modifier.height(2.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          enabled = parsedId != null && !isImporting,
          onClick = {
            onlinePlaylistRoute(parsedId)?.let { route ->
              onDismiss()
              onOpenOnline(route)
            }
          },
        ) {
          Text("Open only")
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          TextButton(
            onClick = onDismiss,
            enabled = !isImporting,
          ) {
            Text(stringResource(android.R.string.cancel))
          }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = startImport,
            enabled = parsedId != null && !isImporting,
            shape = CircleShape,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = CadenceTokens.accent,
                contentColor = CadenceTokens.onAccent,
              ),
          ) {
            Text(
              text = if (isImporting) "Importing…" else if (saveAsLocalCopy) "Import" else "Open",
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}
