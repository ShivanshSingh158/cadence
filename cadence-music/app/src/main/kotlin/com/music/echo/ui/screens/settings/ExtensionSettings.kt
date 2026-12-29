package com.music.echo.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.music.echo.extensions.AddonEndpoint
import com.music.echo.extensions.ExtensionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import echo.music.iad1tya.constants.JioSaavnSourceEnabledKey
import echo.music.iad1tya.constants.PreferExtensionAudioKey
import echo.music.iad1tya.constants.PreferredAudioAddonIdKey
import echo.music.iad1tya.data.sources.extra.ExtraAudioSources
import echo.music.iad1tya.ui.component.CadenceSheetDefaults
import echo.music.iad1tya.ui.component.TextFieldDialog
import echo.music.iad1tya.ui.screens.settings.CadenceSettingsScaffold
import echo.music.iad1tya.ui.screens.settings.CadenceSwitch
import echo.music.iad1tya.ui.screens.settings.SettingsGroupCard
import echo.music.iad1tya.ui.screens.settings.SettingsGroupDivider
import echo.music.iad1tya.ui.screens.settings.SettingsNavRow
import echo.music.iad1tya.ui.screens.settings.SettingsSwitchRow
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.rememberPreference
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ExtensionSettingsViewModel
@Inject
constructor(
  private val extensionManager: ExtensionManager,
) : ViewModel() {
  private val _addons = MutableStateFlow<List<AddonEndpoint>>(emptyList())
  val addons: StateFlow<List<AddonEndpoint>> = _addons

  init {
    loadAddons()
  }

  private fun loadAddons() {
    viewModelScope.launch {
      _addons.value = extensionManager.getAddons()
    }
  }

  fun addAddon(name: String, url: String) {
    viewModelScope.launch {
      extensionManager.addAddon(AddonEndpoint(UUID.randomUUID().toString(), name, url))
      loadAddons()
    }
  }

  fun toggleAddon(id: String, enabled: Boolean) {
    viewModelScope.launch {
      extensionManager.toggleAddon(id, enabled)
      loadAddons()
    }
  }

  fun removeAddon(id: String) {
    viewModelScope.launch {
      extensionManager.removeAddon(id)
      loadAddons()
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionSettingsScreen(
  navController: NavController? = null,
  scrollBehavior: TopAppBarScrollBehavior? = null,
  viewModel: ExtensionSettingsViewModel = hiltViewModel(),
) {
  val addons by viewModel.addons.collectAsStateWithLifecycle()
  var showDialog by remember { mutableStateOf(false) }
  val (preferExtensionAudio, onPreferExtensionAudioChange) =
    rememberPreference(key = PreferExtensionAudioKey, defaultValue = true)
  val (preferredAddonId, onPreferredAddonIdChange) =
    rememberPreference(key = PreferredAudioAddonIdKey, defaultValue = "")
  val (jioSaavnEnabled, onJioSaavnEnabledChange) =
    rememberPreference(key = JioSaavnSourceEnabledKey, defaultValue = true)
  val extraScope = rememberCoroutineScope()
  var extraSourceStatus by remember { mutableStateOf("Tap to test JioSaavn reachability") }
  var preferredAddonMenuExpanded by remember { mutableStateOf(false) }
  val selectedAddon = addons.firstOrNull { it.id == preferredAddonId && it.enabled }

  if (navController != null) {
    CadenceSettingsScaffold(
      title = "Extra audio sources",
      navController = navController,
    ) {
      item(key = "priority") {
        SettingsGroupCard(title = "Playback priority") {
          SettingsSwitchRow(
            title = "Use extra audio sources",
            description = "Check configured audio sources before YouTube Music",
            checked = preferExtensionAudio,
            onCheckedChange = onPreferExtensionAudioChange,
          )
          SettingsGroupDivider()
          SettingsSwitchRow(
            title = "JioSaavn (AAC 320 kbps)",
            description = "Fallback source for Indian & international tracks, no account needed",
            checked = jioSaavnEnabled,
            onCheckedChange = onJioSaavnEnabledChange,
          )
          SettingsGroupDivider()
          SettingsNavRow(
            icon = Icons.Outlined.Sync,
            title = "Test JioSaavn",
            subtitle = extraSourceStatus,
            onClick = {
              extraSourceStatus = "Testing JioSaavn…"
              extraScope.launch {
                val saavn = ExtraAudioSources.testJioSaavn()
                extraSourceStatus = saavn.getOrElse { "JioSaavn: ${it.message ?: "offline"}" }
              }
            },
          )
        }
      }

      if (addons.any { it.enabled }) {
        item(key = "preferred") {
          SettingsGroupCard(title = "Preferred source") {
            Box {
              SettingsNavRow(
                icon = Icons.Outlined.Extension,
                title = "Preferred audio server",
                subtitle = selectedAddon?.name ?: "Automatic — first available source",
                onClick = { preferredAddonMenuExpanded = true },
              )
              DropdownMenu(
                expanded = preferredAddonMenuExpanded,
                shape = CadenceSheetDefaults.MenuShape,
                containerColor = CadenceTokens.surfaceElevated,
                onDismissRequest = { preferredAddonMenuExpanded = false },
              ) {
                DropdownMenuItem(
                  text = { Text("Automatic") },
                  onClick = {
                    onPreferredAddonIdChange("")
                    preferredAddonMenuExpanded = false
                  },
                )
                addons.filter { it.enabled }.forEach { addon ->
                  DropdownMenuItem(
                    text = { Text(addon.name) },
                    onClick = {
                      onPreferredAddonIdChange(addon.id)
                      preferredAddonMenuExpanded = false
                    },
                  )
                }
              }
            }
          }
        }
      }

      if (addons.isNotEmpty()) {
        item(key = "installed") {
          SettingsGroupCard(title = "Configured servers") {
            addons.forEachIndexed { idx, addon ->
              SettingsNavRow(
                icon = Icons.Outlined.Extension,
                title = addon.name.ifBlank { addon.url },
                subtitle = addon.url,
                showChevron = false,
                onClick = { viewModel.toggleAddon(addon.id, !addon.enabled) },
                trailingContent = {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    CadenceSwitch(
                      checked = addon.enabled,
                      onCheckedChange = { viewModel.toggleAddon(addon.id, it) },
                    )
                    IconButton(
                      onClick = { viewModel.removeAddon(addon.id) },
                      modifier = Modifier.size(36.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remove",
                        modifier = Modifier.size(20.dp),
                        tint = CadenceTokens.textSecondary,
                      )
                    }
                  }
                },
              )
              if (idx < addons.lastIndex) SettingsGroupDivider(insetStartDp = 52)
            }
          }
        }
      }

      item(key = "add_custom") {
        SettingsGroupCard(title = "Custom audio server") {
          SettingsNavRow(
            icon = Icons.Outlined.Add,
            title = "Add custom server",
            subtitle = "Optional HTTPS audio source URL for advanced users",
            onClick = { showDialog = true },
          )
        }
      }
    }
  }

  if (showDialog) {
    var name by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue("")) }
    var url by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue("")) }

    TextFieldDialog(
      title = { Text("Add audio server") },
      textFields = listOf("Name" to name, "Server URL (https://)" to url),
      onTextFieldsChange = { index, value ->
        if (index == 0) name = value
        if (index == 1) url = value
      },
      onDismiss = { showDialog = false },
      onDoneMultiple = { inputs ->
        val finalName = inputs.getOrNull(0)?.trim() ?: ""
        val finalUrl = inputs.getOrNull(1)?.trim() ?: ""
        if (finalUrl.isNotBlank()) {
          viewModel.addAddon(finalName, finalUrl)
          showDialog = false
        }
      },
    )
  }
}
