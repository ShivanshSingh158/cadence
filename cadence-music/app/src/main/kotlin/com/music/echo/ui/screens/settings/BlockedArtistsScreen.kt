package echo.music.iad1tya.ui.screens.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import echo.music.iad1tya.constants.BlockedArtistsKey
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.launch

@Composable
fun BlockedArtistsScreen(navController: NavController) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val (blockedArtists) = rememberPreference(BlockedArtistsKey, defaultValue = emptySet())
  val entries = remember(blockedArtists) { blockedArtists.sorted() }

  CadenceSettingsScaffold(
    title = "Blocked artists",
    navController = navController,
  ) {
    if (entries.isEmpty()) {
      item(key = "empty") {
        SettingsInfoBanner("No blocked artists yet. Artists you block will stay out of recommendations.")
      }
    } else {
      item(key = "artists_card") {
        SettingsGroupCard(title = "${entries.size} blocked") {
          entries.forEachIndexed { idx, entry ->
            val parts = entry.split(":", limit = 2)
            val name = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Unknown artist"
            SettingsNavRow(
              title = name,
              subtitle = "Hidden from recommendations",
              showChevron = false,
              onClick = {},
              trailingContent = {
                OutlinedButton(
                  shape = RoundedCornerShape(CadenceTokens.radiusPill),
                  onClick = {
                    scope.launch {
                      context.dataStore.edit { prefs ->
                        val updated = (prefs[BlockedArtistsKey] ?: emptySet()).toMutableSet()
                        updated.remove(entry)
                        prefs[BlockedArtistsKey] = updated
                      }
                    }
                  },
                  modifier = Modifier.padding(vertical = 2.dp),
                ) {
                  Text("Unblock")
                }
              },
            )
            if (idx < entries.lastIndex) SettingsGroupDivider()
          }
        }
      }
    }
  }
}
