package echo.music.iad1tya.ui.screens.settings

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ArrowCircleDown
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AccountNameKey
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.constants.AudioQualityCellularKey
import echo.music.iad1tya.constants.AudioQualityKey
import echo.music.iad1tya.constants.AudioQualityWifiKey
import echo.music.iad1tya.constants.DataSaverEnabledKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.PauseListenHistoryKey
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout
import echo.music.iad1tya.ui.component.CadenceModalSheet
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.LocalSnackbarHostState
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.YTPlayerUtils
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private data class SettingsRootRow(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
  val isHighlighted: Boolean = false,
  val onClick: () -> Unit,
)

/**
 * Clean 7-category Cadence Music Settings hub backed exclusively by [CadenceTokens].
 * Matches Home's pinned sticky header scrim fade, LazyColumn scroll feel, and bottom insets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = LocalSnackbarHostState.current
  val layout = LocalCadenceWindowLayout.current

  var isSearching by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var showSignOutSheet by remember { mutableStateOf(false) }
  var showAudioQualitySheet by remember { mutableStateOf(false) }
  val searchLower = searchQuery.trim().lowercase()
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(isSearching) {
    if (isSearching) focusRequester.requestFocus()
  }
  if (isSearching) {
    BackHandler {
      isSearching = false
      searchQuery = ""
    }
  }

  val (dataSaverEnabled, onDataSaverEnabledChange) =
    rememberPreference(key = DataSaverEnabledKey, defaultValue = false)
  val (_, onAudioQualityChange) =
    rememberEnumPreference(AudioQualityKey, defaultValue = AudioQuality.AUTO)
  val (audioQualityWifi, onAudioQualityWifiChange) =
    rememberEnumPreference(AudioQualityWifiKey, defaultValue = AudioQuality.AUTO)
  val (audioQualityCellular, onAudioQualityCellularChange) =
    rememberEnumPreference(AudioQualityCellularKey, defaultValue = AudioQuality.AUTO)
  val (pauseListenHistory, onPauseListenHistoryChange) =
    rememberPreference(key = PauseListenHistoryKey, defaultValue = false)
  val isMetered = rememberIsMeteredNetwork()
  val activeNetworkQuality = if (isMetered) audioQualityCellular else audioQualityWifi
  val activeNetworkLabel = if (isMetered) "Mobile data" else "Wi-Fi"
  val (innerTubeCookie) = rememberPreference(key = InnerTubeCookieKey, defaultValue = "")
  val (accountName) = rememberPreference(key = AccountNameKey, defaultValue = "")
  val (spotifySpDc) = rememberPreference(key = SpotifySpDcKey, defaultValue = "")
  val ytPremiumStatus by YTPlayerUtils.ytPremiumStatus.collectAsStateWithLifecycle()

  val isYtSignedIn = innerTubeCookie.contains("SAPISID")
  val isSpotifyConnected = spotifySpDc.isNotBlank()
  val isSignedInAny = isYtSignedIn || isSpotifyConnected

  val accountSubtitle =
    when {
      isYtSignedIn && isSpotifyConnected -> {
        val tier = if (ytPremiumStatus == YTPlayerUtils.YtPremiumStatus.PREMIUM) "Premium" else "Free"
        "${accountName.ifBlank { "YouTube Music" }} ($tier) • Spotify connected"
      }
      isYtSignedIn -> {
        val tier = if (ytPremiumStatus == YTPlayerUtils.YtPremiumStatus.PREMIUM) "Premium" else "Free"
        "${accountName.ifBlank { "YouTube Music" }} • $tier"
      }
      isSpotifyConnected -> "Spotify connected • Sign in to YouTube Music"
      else -> "Sign in to sync likes & playlists"
    }

  val audioQualityLabel =
    if (dataSaverEnabled) {
      "Low (Saver)"
    } else {
      when (activeNetworkQuality) {
        AudioQuality.AUTO -> "Auto"
        AudioQuality.LOSSLESS -> "Best"
        AudioQuality.HIGH -> "High"
        AudioQuality.OPUS, AudioQuality.MEDIUM -> "Normal"
        AudioQuality.LOW -> "Low"
      }
    }

  val topLevelRows =
    listOf(
      SettingsRootRow(
        title = "Account",
        subtitle = accountSubtitle,
        icon = Icons.Outlined.AccountCircle,
        isHighlighted = highlightKey.equals("Account", ignoreCase = true),
        onClick = { navController.navigate("settings/account") },
      ),
      SettingsRootRow(
        title = "Playback & audio",
        subtitle = "Quality, crossfade, equalizer & haptics",
        icon = Icons.AutoMirrored.Outlined.VolumeUp,
        isHighlighted =
          highlightKey in setOf("Playback", "Playback & audio", "Playback & sound", "Media quality"),
        onClick = { navController.navigate("settings/player") },
      ),
      SettingsRootRow(
        title = "Appearance & display",
        subtitle = "Theme, pure black, Canvas & lyrics",
        icon = Icons.Outlined.Palette,
        isHighlighted =
          highlightKey in setOf("Appearance & display", "Display & lyrics", "Appearance"),
        onClick = { navController.navigate("settings/appearance") },
      ),
      SettingsRootRow(
        title = "Content & privacy",
        subtitle = "Language, filters, history & crash reports",
        icon = Icons.Outlined.Lock,
        isHighlighted = highlightKey in setOf("Content & privacy", "Privacy"),
        onClick = { navController.navigate("settings/content") },
      ),
      SettingsRootRow(
        title = "Podcasts & discovery",
        subtitle = "For You, video previews & Home feed",
        icon = Icons.Outlined.Explore,
        isHighlighted = highlightKey in setOf("Podcasts & discovery", "For You", "Music Flow"),
        onClick = { navController.navigate("settings/music_flow") },
      ),
      SettingsRootRow(
        title = "Storage, downloads & backup",
        subtitle = "Downloads, caches, import & backups",
        icon = Icons.Outlined.ArrowCircleDown,
        isHighlighted = highlightKey in setOf("Storage, downloads & backup", "Storage & backups"),
        onClick = { navController.navigate("settings/storage") },
      ),
      SettingsRootRow(
        title = "About & updates",
        subtitle = "Version ${BuildConfig.VERSION_NAME} • Updates, GPLv3 & support",
        icon = Icons.Outlined.Info,
        isHighlighted = highlightKey in setOf("About & updates", "About"),
        onClick = { navController.navigate("settings/about") },
      ),
    ) +
      listOfNotNull(
        echo.music.iad1tya.playback.CadenceNotificationChannels.detectOemBatteryTip()?.let { tip ->
          SettingsRootRow(
            title = tip.title,
            subtitle = tip.description,
            icon = Icons.Outlined.Shield,
            isHighlighted = highlightKey == tip.title,
            onClick = {
              echo.music.iad1tya.playback.CadenceNotificationChannels.openAppBatterySettings(context)
            },
          )
        },
      )

  val listState = rememberLazyListState()
  val bg = CadenceTokens.canvas
  val scrimBrush =
    remember(bg) {
      Brush.verticalGradient(0.0f to bg, 0.80f to bg.copy(alpha = 0.96f), 1.0f to Color.Transparent)
    }
  val scrimAlpha by remember {
    derivedStateOf {
      if (listState.firstVisibleItemIndex > 0) 1f
      else (listState.firstVisibleItemScrollOffset / 48f).coerceIn(0f, 1f)
    }
  }
  val headerHeight = CadenceTokens.appBarHeight
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val bottomInset =
    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  val allSearchableSettings = getAllSearchableSettings()
  val searchResults =
    remember(allSearchableSettings, topLevelRows, searchLower, navController) {
      if (searchLower.isEmpty()) emptyList()
      else {
        val topHits =
          topLevelRows.filter {
            it.title.lowercase().contains(searchLower) || it.subtitle.lowercase().contains(searchLower)
          }
        val subHits =
          allSearchableSettings
            .filter {
              it.titleLower.contains(searchLower) ||
                it.descriptionLower.contains(searchLower) ||
                it.aliasesLower.any { a -> a.contains(searchLower) }
            }
            .map { setting ->
              SettingsRootRow(
                title = setting.title,
                subtitle =
                  if (!setting.description.isNullOrBlank()) "${setting.category} • ${setting.description}"
                  else setting.category,
                icon = Icons.Outlined.Search,
                onClick = {
                  val targetKey = setting.highlightKey ?: setting.title
                  val encoded = Uri.encode(targetKey)
                  val finalRoute =
                    if (setting.route.contains("?")) "${setting.route}&highlightKey=$encoded"
                    else "${setting.route}?highlightKey=$encoded"
                  navController.navigate(finalRoute)
                },
              )
            }
        topHits + subHits
      }
    }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(bg)
        .windowInsetsPadding(
          WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal),
        ),
  ) {
    LazyColumn(
      state = listState,
      horizontalAlignment = Alignment.CenterHorizontally,
      contentPadding =
        PaddingValues(
          top = statusTop + headerHeight + CadenceTokens.spaceSm,
          bottom = bottomInset + CadenceTokens.spaceXl,
          start = CadenceTokens.screenPadH,
          end = CadenceTokens.screenPadH,
        ),
      verticalArrangement = Arrangement.spacedBy(CadenceTokens.spaceMd),
      modifier =
        Modifier.fillMaxSize()
          .let { m ->
            if (layout.isCompactPhone) m
            else m.widthIn(max = CadenceTokens.readingMaxWidth).align(Alignment.TopCenter)
          },
    ) {
      if (searchQuery.isNotBlank()) {
        if (searchResults.isEmpty()) {
          item(key = "search_empty") {
            Text(
              text = "No settings found for \"$searchQuery\"",
              color = CadenceTokens.textSecondary,
              fontSize = 15.sp,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
            )
          }
        } else {
          item(key = "search_results_card") {
            SettingsGroupCard {
              searchResults.forEachIndexed { idx, row ->
                SettingsNavRow(
                  icon = row.icon,
                  title = row.title,
                  subtitle = row.subtitle,
                  isHighlighted = row.isHighlighted,
                  onClick = row.onClick,
                )
                if (idx < searchResults.lastIndex) SettingsGroupDivider(insetStartDp = 52)
              }
            }
          }
        }
      } else {
        item(key = "quick_tiles") {
          Row(
            horizontalArrangement = Arrangement.spacedBy(CadenceTokens.spaceSm),
            modifier = Modifier.fillMaxWidth(),
          ) {
            SettingsQuickTile(
              icon = Icons.Outlined.Equalizer,
              title = "Data saver",
              status = if (dataSaverEnabled) "On" else "Off",
              isActive = dataSaverEnabled,
              onClick = {
                val next = !dataSaverEnabled
                onDataSaverEnabledChange(next)
                showCadenceFeedback(
                  message = if (next) "Data saver on — streaming set to Low" else "Data saver off",
                  snackbarHostState = snackbarHostState,
                  scope = scope,
                  context = context,
                  durationMs = 2000L,
                )
              },
              modifier = Modifier.weight(1f),
            )
            SettingsQuickTile(
              icon = Icons.Outlined.GraphicEq,
              title = "Audio quality",
              status = audioQualityLabel,
              isActive =
                !dataSaverEnabled &&
                  (activeNetworkQuality == AudioQuality.LOSSLESS ||
                    activeNetworkQuality == AudioQuality.HIGH),
              onClick = { showAudioQualitySheet = true },
              modifier = Modifier.weight(1f),
            )
            SettingsQuickTile(
              icon = Icons.Outlined.HistoryToggleOff,
              title = "Pause history",
              status = if (pauseListenHistory) "On" else "Off",
              isActive = pauseListenHistory,
              onClick = {
                val next = !pauseListenHistory
                onPauseListenHistoryChange(next)
                showCadenceFeedback(
                  message =
                    if (next) "Listening history & scrobbling paused"
                    else "Listening history resumed",
                  snackbarHostState = snackbarHostState,
                  scope = scope,
                  context = context,
                  durationMs = 2000L,
                )
              },
              modifier = Modifier.weight(1f),
            )
          }
        }

        item(key = "categories_card") {
          SettingsGroupCard {
            topLevelRows.forEachIndexed { idx, row ->
              SettingsNavRow(
                icon = row.icon,
                title = row.title,
                subtitle = row.subtitle,
                isHighlighted = row.isHighlighted,
                onClick = row.onClick,
              )
              if (idx < topLevelRows.lastIndex) SettingsGroupDivider(insetStartDp = 52)
            }
          }
        }

        if (isSignedInAny) {
          item(key = "logout_pill") {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.fillMaxWidth().padding(top = CadenceTokens.spaceSm),
            ) {
              SettingsPillButton(
                text = "Log out",
                onClick = { showSignOutSheet = true },
              )
            }
          }
        }
      }
    }

    // GPU-only scroll-phase sticky header matching HomeStickyHeader
    Box(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
      Box(
        modifier =
          Modifier.matchParentSize()
            .graphicsLayer { alpha = scrimAlpha }
            .background(scrimBrush),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .statusBarsPadding()
            .height(headerHeight)
            .padding(horizontal = CadenceTokens.spaceXs),
      ) {
        if (isSearching) {
          IconButton(
            onClick = {
              isSearching = false
              searchQuery = ""
            },
            modifier = Modifier.size(CadenceTokens.touchTarget),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = CadenceTokens.textPrimary)
          }
          TextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
              Text("Search settings", color = CadenceTokens.textSecondary, fontSize = 16.sp)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = CadenceTokens.textPrimary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors =
              TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = CadenceTokens.accent,
              ),
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
          )
          if (searchQuery.isNotEmpty()) {
            IconButton(
              onClick = { searchQuery = "" },
              modifier = Modifier.size(CadenceTokens.touchTarget),
            ) {
              Icon(Icons.Outlined.Clear, "Clear search", tint = CadenceTokens.textPrimary)
            }
          }
        } else {
          IconButton(
            onClick = { navController.navigateUp() },
            modifier = Modifier.size(CadenceTokens.touchTarget),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = CadenceTokens.textPrimary)
          }
          Text(
            text = stringResource(R.string.settings),
            color = CadenceTokens.textPrimary,
            style =
              MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
              ),
            modifier = Modifier.weight(1f).padding(horizontal = CadenceTokens.spaceSm),
          )
          IconButton(
            onClick = { isSearching = true },
            modifier = Modifier.size(CadenceTokens.touchTarget),
          ) {
            Icon(Icons.Outlined.Search, "Search settings", tint = CadenceTokens.textPrimary)
          }
        }
      }
    }
  }

  if (showAudioQualitySheet) {
    val qualityOptions =
      remember {
        listOf(
          Triple(AudioQuality.AUTO, "Auto", "Standard on mobile data, higher on Wi-Fi"),
          Triple(AudioQuality.LOW, "Low", "~64 kbps · saves data"),
          Triple(AudioQuality.MEDIUM, "Normal", "~160 kbps · everyday clarity"),
          Triple(AudioQuality.HIGH, "High", "Highest YouTube stream · ~256 kbps"),
          Triple(
            AudioQuality.LOSSLESS,
            "Best available",
            "FLAC via audio servers/add-ons; YouTube uses Opus/AAC",
          ),
        )
      }
    CadenceModalSheet(
      onDismissRequest = { showAudioQualitySheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = CadenceTokens.surfaceSheet,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
          Text(
            text = "Audio quality ($activeNetworkLabel)",
            color = CadenceTokens.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
          )
          Spacer(Modifier.height(2.dp))
          Text(
            text = "Applies on next track for this network type.",
            color = CadenceTokens.textSecondary,
            fontSize = 13.sp,
          )
        }
        if (dataSaverEnabled) {
          Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            SettingsInfoBanner("Data saver is on — streaming stays at Low until turned off.")
          }
          Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            SettingsPillButton(
              text = "Turn off Data saver",
              containerColor = CadenceTokens.accent,
              contentColor = CadenceTokens.onAccent,
              onClick = { onDataSaverEnabledChange(false) },
            )
          }
        }
        Spacer(Modifier.height(4.dp))
        qualityOptions.forEach { (value, label, desc) ->
          SettingsRadioRow(
            label = label,
            description = desc,
            selected = activeNetworkQuality == value,
            enabled = !dataSaverEnabled,
            onClick = {
              if (isMetered) onAudioQualityCellularChange(value)
              else onAudioQualityWifiChange(value)
              onAudioQualityChange(value)
              showAudioQualitySheet = false
              showCadenceFeedback(
                message = "$activeNetworkLabel quality set to $label (next track)",
                snackbarHostState = snackbarHostState,
                scope = scope,
                context = context,
                durationMs = 2000L,
              )
            },
          )
        }
        SettingsGroupDivider()
        SettingsNavRow(
          title = "All streaming & download quality",
          subtitle = "Configure Wi-Fi, mobile data & downloads",
          onClick = {
            showAudioQualitySheet = false
            navController.navigate("settings/media_quality")
          },
        )
      }
    }
  }

  var pendingSignOutService by remember { mutableStateOf<String?>(null) }

  if (showSignOutSheet) {
    CadenceModalSheet(
      onDismissRequest = { showSignOutSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = CadenceTokens.surfaceSheet,
    ) {
      Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        Text(
          text = "Log out",
          color = CadenceTokens.textPrimary,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
        )
        Text(
          text = "Your local playlists and downloaded songs stay on this device.",
          color = CadenceTokens.textSecondary,
          fontSize = 13.sp,
          modifier = Modifier.padding(horizontal = 8.dp).padding(bottom = 12.dp),
        )
        if (isYtSignedIn) {
          ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = {
              Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = CadenceTokens.textPrimary)
            },
            headlineContent = { Text("Sign out of YouTube Music", color = CadenceTokens.textPrimary) },
            supportingContent = {
              Text(accountName.ifBlank { "Active account" }, color = CadenceTokens.textSecondary)
            },
            modifier =
              Modifier.clip(RoundedCornerShape(CadenceTokens.radiusMd)).clickable {
                showSignOutSheet = false
                pendingSignOutService = "youtube"
              },
          )
        }
        if (isSpotifyConnected) {
          ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = {
              Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = CadenceTokens.textPrimary)
            },
            headlineContent = { Text("Disconnect Spotify", color = CadenceTokens.textPrimary) },
            supportingContent = { Text("Remove Spotify session", color = CadenceTokens.textSecondary) },
            modifier =
              Modifier.clip(RoundedCornerShape(CadenceTokens.radiusMd)).clickable {
                showSignOutSheet = false
                pendingSignOutService = "spotify"
              },
          )
        }
      }
    }
  }

  pendingSignOutService?.let { service ->
    val isYt = service == "youtube"
    val settingsDb = LocalDatabase.current
    DefaultDialog(
      onDismiss = { pendingSignOutService = null },
      title = { Text(if (isYt) "Sign out of YouTube Music?" else "Disconnect Spotify?") },
      buttons = {
        if (isYt) {
          TextButton(onClick = { pendingSignOutService = null }) {
            Text(stringResource(android.R.string.cancel))
          }
          TextButton(
            onClick = {
              pendingSignOutService = null
              scope.launch(Dispatchers.IO) { echo.music.iad1tya.App.forgetAccount(context) }
              showCadenceFeedback(
                message = "Signed out of YouTube Music",
                snackbarHostState = snackbarHostState,
                scope = scope,
                context = context,
                durationMs = 1800L,
              )
            },
          ) {
            Text(text = "Sign out", color = CadenceTokens.negative)
          }
        } else {
          Column(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                pendingSignOutService = null
                scope.launch(Dispatchers.IO) {
                  echo.music.iad1tya.spotify.SpotifySessionManager.clearSession(
                    context = context,
                    markNeedsReauth = false,
                    removeSyncedMirrors = false,
                    database = settingsDb,
                  )
                }
                showCadenceFeedback(
                  message = "Spotify disconnected · snapshot kept",
                  snackbarHostState = snackbarHostState,
                  scope = scope,
                  context = context,
                  durationMs = 2000L,
                )
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Keep offline snapshot (read-only)")
            }
            FilledTonalButton(
              onClick = {
                pendingSignOutService = null
                scope.launch(Dispatchers.IO) {
                  echo.music.iad1tya.spotify.SpotifySessionManager.clearSession(
                    context = context,
                    markNeedsReauth = false,
                    removeSyncedMirrors = true,
                    database = settingsDb,
                  )
                }
                showCadenceFeedback(
                  message = "Spotify disconnected · synced items removed",
                  snackbarHostState = snackbarHostState,
                  scope = scope,
                  context = context,
                  durationMs = 2000L,
                )
              },
              colors = ButtonDefaults.filledTonalButtonColors(contentColor = CadenceTokens.negative),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Remove synced Spotify items")
            }
            TextButton(
              onClick = { pendingSignOutService = null },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(stringResource(android.R.string.cancel))
            }
          }
        }
      },
    ) {
      Text(
        text =
          if (isYt) "Your downloaded songs and local playlists stay on this device. Spotify stays connected."
          else "Your downloaded songs and YouTube Music account stay on this device.",
        style = MaterialTheme.typography.bodyMedium,
        color = CadenceTokens.textSecondary,
      )
    }
  }
}

@Composable
private fun rememberIsMeteredNetwork(): Boolean {
  val context = LocalContext.current
  val cm =
    remember(context) {
      context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
  val isMeteredState =
    remember(cm) {
      mutableStateOf(runCatching { cm?.isActiveNetworkMetered == true }.getOrDefault(false))
    }
  DisposableEffect(cm) {
    val manager = cm ?: return@DisposableEffect onDispose {}
    val callback =
      object : ConnectivityManager.NetworkCallback() {
        private fun refresh() {
          isMeteredState.value = runCatching { manager.isActiveNetworkMetered }.getOrDefault(false)
        }

        override fun onAvailable(network: Network) = refresh()
        override fun onLost(network: Network) = refresh()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = refresh()
      }
    val registered =
      runCatching {
        manager.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
        true
      }.getOrDefault(false)
    onDispose {
      if (registered) runCatching { manager.unregisterNetworkCallback(callback) }
    }
  }
  return isMeteredState.value
}
