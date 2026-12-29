package com.music.echo.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import echo.music.iad1tya.ui.component.DefaultDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.music.echo.extensions.AddonEndpoint
import com.music.echo.extensions.ExtensionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.constants.JioSaavnSourceEnabledKey
import echo.music.iad1tya.constants.PreferExtensionAudioKey
import echo.music.iad1tya.data.sources.extra.ExtraAudioSources
import echo.music.iad1tya.data.sources.extra.SourceHealthResult
import echo.music.iad1tya.ui.component.EchoSwitch
import echo.music.iad1tya.utils.rememberPreference
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AudioSourcesHubViewModel
@Inject
constructor(
  val extensionManager: ExtensionManager,
) : ViewModel() {
  private val _addons = MutableStateFlow<List<AddonEndpoint>>(emptyList())
  val addons: StateFlow<List<AddonEndpoint>> = _addons

  init {
    refreshAddons()
  }

  fun refreshAddons() {
    viewModelScope.launch { _addons.value = extensionManager.getAddons() }
  }

  fun addAddonWithFallbacks(name: String, primaryUrl: String, fallbackRaw: String) {
    val cleanPrimary = primaryUrl.trim()
    if (cleanPrimary.isBlank()) return
    val fallbacks =
      fallbackRaw
        .lines()
        .map { it.trim() }
        .filter { it.startsWith("http://") || it.startsWith("https://") }
        .distinct()
    viewModelScope.launch {
      extensionManager.addAddon(
        AddonEndpoint(
          id = UUID.randomUUID().toString(),
          name = name.trim(),
          url = cleanPrimary,
          enabled = true,
          fallbackUrls = fallbacks,
        ),
      )
      refreshAddons()
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSourcesHubScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior? = null,
  viewModel: AudioSourcesHubViewModel = hiltViewModel(),
) {
  val scope = rememberCoroutineScope()
  val addons by viewModel.addons.collectAsStateWithLifecycle()

  val (preferExtensionAudio, onPreferExtensionAudioChange) =
    rememberPreference(key = PreferExtensionAudioKey, defaultValue = true)
  val (jioSaavnEnabled, onJioSaavnEnabledChange) =
    rememberPreference(key = JioSaavnSourceEnabledKey, defaultValue = true)

  var isTesting by remember { mutableStateOf(false) }
  val healthByUrl = remember { mutableStateMapOf<String, SourceHealthResult>() }
  var saavnStatus by remember { mutableStateOf<String?>(null) }
  var showAddAddonDialog by remember { mutableStateOf(false) }

  val runHealthCheck: () -> Unit = {
    if (!isTesting) {
      isTesting = true
      scope.launch {
        addons.filter { it.enabled }.forEach { addon ->
          val res = viewModel.extensionManager.testEndpoint(addon.url)
          healthByUrl[res.target] = res
        }

        val jioRes = ExtraAudioSources.testJioSaavn()
        saavnStatus = jioRes.fold(onSuccess = { "OK • AAC 320" }, onFailure = { it.message ?: "Error" })
        isTesting = false
      }
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Lossless & audio sources", fontWeight = FontWeight.SemiBold) },
        navigationIcon = {
          IconButton(onClick = { navController.navigateUp() }) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          TextButton(enabled = !isTesting, onClick = runHealthCheck) {
            if (isTesting) {
              CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            } else {
              Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Test all")
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Column(
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(top = innerPadding.calculateTopPadding() + 8.dp)
          .padding(horizontal = 16.dp)
          .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom))
          .padding(bottom = 28.dp),
    ) {
      // Card 1: Tier 1 — Personal Music Server (Subsonic / Navidrome / Jellyfin)
      SourceTierCard(
        tierLabel = "TIER 1",
        title = "Personal music server",
        subtitle = "Paused while we add encrypted credential storage (coming in a future update)",
        icon = Icons.Rounded.CloudQueue,
      ) {
        Text(
          text =
            "Subsonic/Navidrome and Jellyfin sign-in are temporarily hidden so passwords and access tokens are never stored unencrypted.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Card 2: Optional custom audio servers (multi-URL fallback + health)
      SourceTierCard(
        tierLabel = "OPTIONAL",
        title = "Custom audio servers",
        subtitle = "Optional HTTPS FLAC / high-bitrate servers with automatic fallbacks",
        icon = Icons.Rounded.Extension,
        trailing = {
          EchoSwitch(checked = preferExtensionAudio, onCheckedChange = onPreferExtensionAudioChange)
        },
      ) {
        if (addons.isEmpty()) {
          Text(
            text = "No custom servers configured. Optional — fallback sources below work automatically.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          addons.forEach { addon ->
            val clean = addon.url.trimEnd('/')
            val h =
              healthByUrl[clean]
                ?: if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
                  healthByUrl["https://$clean"]
                } else {
                  null
                }
            HealthRow(
              label = addon.name.ifBlank { addon.url },
              sub =
                buildString {
                  append(addon.url)
                  if (addon.fallbackUrls.isNotEmpty()) append(" (+${addon.fallbackUrls.size} fallback)")
                },
              health = h,
            )
          }
        }
        Spacer(Modifier.height(4.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedButton(onClick = { showAddAddonDialog = true }, modifier = Modifier.weight(1f)) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add server", maxLines = 1, fontSize = 12.5.sp)
          }
          TextButton(onClick = { navController.navigate("settings/extensions") }) {
            Text("Manage all", fontSize = 12.5.sp)
          }
        }
      }

      // Card 3: Built-in Fallbacks
      SourceTierCard(
        tierLabel = "FALLBACKS",
        title = "Built-in sources",
        subtitle = "Used automatically when custom servers are unavailable",
        icon = Icons.Rounded.Speed,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("JioSaavn (AAC • 320 kbps)", fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(
              text = saavnStatus ?: "High-bitrate regional fallback",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          EchoSwitch(checked = jioSaavnEnabled, onCheckedChange = onJioSaavnEnabledChange)
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("YouTube Music (Opus / AAC)", fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(
              text = "Always active default playback source",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Icon(
            Icons.Rounded.CheckCircle,
            contentDescription = "Always active",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      // Last playback diagnostic
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text(
            text = "LAST RESOLUTION",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.8.sp,
          )
          Spacer(Modifier.height(4.dp))
          Text(
            text = ExtraAudioSources.lastDiagnostic,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }

  if (showAddAddonDialog) {
    var nameInput by remember { mutableStateOf("") }
    var primaryInput by remember { mutableStateOf("") }
    var fallbacksInput by remember { mutableStateOf("") }
    DefaultDialog(
      onDismiss = { showAddAddonDialog = false },
      title = { Text("Add audio server") },
      horizontalAlignment = Alignment.Start,
      buttons = {
        TextButton(onClick = { showAddAddonDialog = false }) { Text("Cancel") }
        Button(
          onClick = {
            viewModel.addAddonWithFallbacks(nameInput, primaryInput, fallbacksInput)
            showAddAddonDialog = false
          },
        ) { Text("Save") }
      },
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedTextField(
          value = nameInput,
          onValueChange = { nameInput = it },
          label = { Text("Name (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = primaryInput,
          onValueChange = { primaryInput = it },
          label = { Text("Primary URL (https://...)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = fallbacksInput,
          onValueChange = { fallbacksInput = it },
          label = { Text("Fallback URLs (one per line)") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun SourceTierCard(
  tierLabel: String,
  title: String,
  subtitle: String,
  icon: ImageVector,
  trailing: (@Composable () -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier =
      Modifier.fillMaxWidth()
        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f), RoundedCornerShape(16.dp)),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(38.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = tierLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
          )
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (trailing != null) trailing()
      }
      content()
    }
  }
}

@Composable
private fun HealthRow(
  label: String,
  sub: String,
  health: SourceHealthResult?,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    val dotColor =
      when {
        health == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        health.ok -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
      }
    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
    Column(modifier = Modifier.weight(1f)) {
      Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(
        sub,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (health != null) {
      Text(
        text = health.detail,
        style = MaterialTheme.typography.labelSmall,
        color = if (health.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
      )
    }
  }
}
