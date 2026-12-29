package echo.music.iad1tya.ui.screens.settings

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.constants.DislikedSongsKey
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun DislikedSongsScreen(navController: NavController) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val scope = rememberCoroutineScope()
  val (dislikedSongs) = rememberPreference(DislikedSongsKey, defaultValue = emptySet())
  val entries = remember(dislikedSongs) { dislikedSongs.sorted() }

  CadenceSettingsScaffold(
    title = "Disliked songs",
    navController = navController,
  ) {
    if (entries.isEmpty()) {
      item(key = "empty") {
        SettingsInfoBanner("No disliked songs. Songs you dislike stay out of Quick Picks.")
      }
    } else {
      item(key = "songs_card") {
        SettingsGroupCard(title = "${entries.size} disliked") {
          entries.forEachIndexed { idx, entry ->
            val parts = entry.split(":", limit = 4)
            val id = parts.getOrNull(0).orEmpty()
            val title = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Unknown song"
            val artist = parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Unknown artist"
            val thumb = parts.getOrNull(3)?.takeIf { it.isNotBlank() }
            SettingsNavRow(
              title = title,
              subtitle = artist,
              showChevron = false,
              onClick = {},
              trailingContent = {
                OutlinedButton(
                  shape = RoundedCornerShape(CadenceTokens.radiusPill),
                  onClick = {
                    scope.launch(Dispatchers.IO) {
                      context.dataStore.edit { prefs ->
                        val updated = (prefs[DislikedSongsKey] ?: emptySet()).toMutableSet()
                        updated.remove(entry)
                        prefs[DislikedSongsKey] = updated
                      }
                      if (id.isNotBlank()) {
                        database.query {
                          getSongByIdBlocking(id)?.let { song ->
                            update(song.song.copy(hideFromQuickPicks = false))
                          }
                        }
                      }
                    }
                  },
                ) {
                  Text("Restore")
                }
              },
            )
            if (thumb != null) {
              // Keeps Coil thumbnail pre-warm reference out of row misalignment; rendered simply via SettingsNavRow.
              Unit
            }
            if (idx < entries.lastIndex) SettingsGroupDivider()
          }
        }
      }
    }
  }
}
