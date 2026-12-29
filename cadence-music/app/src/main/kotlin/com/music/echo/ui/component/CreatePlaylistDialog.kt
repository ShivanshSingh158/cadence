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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.music.innertube.YouTube
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.extensions.isSyncEnabled
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.rememberPreference
import java.time.LocalDateTime
import java.util.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePlaylistDialog(
  onDismiss: () -> Unit,
  initialTextFieldValue: String? = null,
  allowSyncing: Boolean = true,
  isLocal: Boolean = false,
  onPlaylistCreated: ((String) -> Unit)? = null,
) {
  val database = LocalDatabase.current
  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = LocalSnackbarHostState.current
  var syncedPlaylist by remember { mutableStateOf(false) }
  var playlistNameField by remember {
    mutableStateOf(TextFieldValue(initialTextFieldValue ?: ""))
  }
  var isCreating by remember { mutableStateOf(false) }
  val context = LocalContext.current
  val focusRequester = remember { FocusRequester() }

  val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
  val isSignedIn = innerTubeCookie.isNotEmpty()

  LaunchedEffect(Unit) {
    delay(220)
    runCatching { focusRequester.requestFocus() }
  }

  val createAction: () -> Unit = {
    val playlistName = playlistNameField.text.trim()
    if (playlistName.isNotEmpty() && !isCreating) {
      isCreating = true
      coroutineScope.launch(Dispatchers.IO) {
        val browseId =
          if (syncedPlaylist && isSignedIn) {
            val result = runCatching { YouTube.createPlaylistSuspend(playlistName) }
            if (result.isFailure) {
              withContext(Dispatchers.Main) {
                showCadenceFeedback(
                  message = context.getString(R.string.sync_failed),
                  snackbarHostState = snackbarHostState,
                  scope = coroutineScope,
                  context = context,
                )
              }
            }
            result.getOrNull()
          } else if (syncedPlaylist) {
            Logger.getLogger("CreatePlaylistDialog").warning("Not signed in")
            withContext(Dispatchers.Main) { isCreating = false }
            return@launch
          } else null

        val playlistEntity =
          PlaylistEntity(
            name = playlistName,
            browseId = browseId,
            bookmarkedAt = LocalDateTime.now(),
            isEditable = true,
            isLocal = isLocal,
          )

        database.query { insert(playlistEntity) }

        withContext(Dispatchers.Main) {
          isCreating = false
          onDismiss()
          onPlaylistCreated?.invoke(playlistEntity.id)
        }
      }
    }
  }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  CadenceModalSheet(
    onDismissRequest = { if (!isCreating) onDismiss() },
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = stringResource(R.string.create_playlist),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = CadenceTokens.textPrimary,
      )

      OutlinedTextField(
        value = playlistNameField,
        onValueChange = { playlistNameField = it },
        singleLine = true,
        label = { Text("Playlist name") },
        placeholder = { Text("My playlist") },
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { createAction() }),
        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
      )

      if (allowSyncing) {
        val toggleSync = {
          if (!isSignedIn && !syncedPlaylist) {
            showCadenceFeedback(
              message = context.getString(R.string.not_logged_in_youtube),
              snackbarHostState = snackbarHostState,
              scope = coroutineScope,
              context = context,
            )
          } else {
            coroutineScope.launch {
              val isYtmSyncEnabled = withContext(Dispatchers.IO) { context.isSyncEnabled() }
              if (!isYtmSyncEnabled) {
                showCadenceFeedback(
                  message = context.getString(R.string.sync_disabled),
                  snackbarHostState = snackbarHostState,
                  scope = coroutineScope,
                  context = context,
                )
              } else {
                syncedPlaylist = !syncedPlaylist
              }
            }
          }
        }
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clickable { toggleSync() }
              .padding(vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
              text = stringResource(R.string.sync_playlist),
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
              color = CadenceTokens.textPrimary,
            )
            Text(
              text = stringResource(R.string.allows_for_sync_witch_youtube),
              style = MaterialTheme.typography.bodySmall,
              color = CadenceTokens.textSecondary,
            )
          }
          EchoSwitch(
            checked = syncedPlaylist,
            onCheckedChange = { toggleSync() },
          )
        }
      }

      Spacer(Modifier.height(2.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = onDismiss,
          enabled = !isCreating,
        ) {
          Text(stringResource(android.R.string.cancel))
        }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = createAction,
          enabled = playlistNameField.text.isNotBlank() && !isCreating,
          shape = CircleShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = CadenceTokens.accent,
              contentColor = CadenceTokens.onAccent,
            ),
        ) {
          Text(
            text = if (isCreating) "Creating…" else "Create",
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}
