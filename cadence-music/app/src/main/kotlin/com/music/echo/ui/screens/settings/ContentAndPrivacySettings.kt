package echo.music.iad1tya.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AppLanguageKey
import echo.music.iad1tya.constants.ContentCountryKey
import echo.music.iad1tya.constants.ContentLanguageKey
import echo.music.iad1tya.constants.CountryCodeToName
import echo.music.iad1tya.constants.DisableScreenshotKey
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.constants.HideYoutubeShortsKey
import echo.music.iad1tya.constants.LanguageCodeToName
import echo.music.iad1tya.constants.PauseListenHistoryKey
import echo.music.iad1tya.constants.PauseSearchHistoryKey
import echo.music.iad1tya.constants.SyncYouTubeWatchHistoryKey
import echo.music.iad1tya.constants.SHARE_ANONYMOUS_REPORTS_DEFAULT
import echo.music.iad1tya.constants.SYSTEM_DEFAULT
import echo.music.iad1tya.constants.ShareAnonymousReportsKey
import echo.music.iad1tya.constants.SponsorBlockEnabledKey
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.rememberPreference

/**
 * Unified Content & privacy screen (Category 4).
 * Rescues App language & SponsorBlock from orphaned ContentSettings.kt and hosts the
 * single canonical opt-in crash reporting toggle (matching PRIVACY_POLICY.md).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContentAndPrivacySettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior? = null,
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val listState = rememberLazyListState()
  val activeHighlight =
    rememberSettingsHighlightPulse(
      highlightKey = highlightKey,
      listState = listState,
      keyToItemIndex =
        remember {
          mapOf(
            "App language" to 0,
            "Content language" to 0,
            "Content region" to 0,
            "Hide explicit" to 1,
            "Hide video" to 1,
            "Hide YouTube Shorts" to 1,
            "SponsorBlock" to 1,
            "Pause listen" to 2,
            "Clear listen" to 2,
            "Pause search" to 2,
            "Clear search" to 2,
            "screenshot" to 2,
            "Blocked" to 3,
            "Disliked" to 3,
            "crash" to 4,
            "telemetry" to 4,
            "Share anonymous" to 4,
          )
        },
    )

  val (appLanguage, onAppLanguageChange) =
    rememberPreference(AppLanguageKey, defaultValue = SYSTEM_DEFAULT)
  val (contentLanguage, onContentLanguageChange) =
    rememberPreference(ContentLanguageKey, defaultValue = SYSTEM_DEFAULT)
  val (contentCountry, onContentCountryChange) =
    rememberPreference(ContentCountryKey, defaultValue = SYSTEM_DEFAULT)
  val (hideExplicit, onHideExplicitChange) =
    rememberPreference(HideExplicitKey, defaultValue = false)
  val (hideVideoSongs, onHideVideoSongsChange) =
    rememberPreference(HideVideoSongsKey, defaultValue = false)
  val (hideShorts, onHideShortsChange) =
    rememberPreference(HideYoutubeShortsKey, defaultValue = false)
  val (sponsorBlockEnabled, onSponsorBlockEnabledChange) =
    rememberPreference(SponsorBlockEnabledKey, defaultValue = false)
  val (pauseListenHistory, onPauseListenHistoryChange) =
    rememberPreference(PauseListenHistoryKey, defaultValue = false)
  val (accountName, _) = rememberPreference(echo.music.iad1tya.constants.AccountNameKey, defaultValue = "")
  val (accountEmail, _) = rememberPreference(echo.music.iad1tya.constants.AccountEmailKey, defaultValue = "")
  val (musicCookie, _) = rememberPreference(echo.music.iad1tya.constants.InnerTubeCookieKey, defaultValue = "")
  val (syncYouTubeHistory, onSyncYouTubeHistoryChange) =
    rememberPreference(SyncYouTubeWatchHistoryKey, defaultValue = true)
  val videoHubAuthState by echo.music.iad1tya.videohub.VideoHubRepository.authState.collectAsState()
  var showVideoHubSheet by remember { mutableStateOf(false) }
  val (pauseSearchHistory, onPauseSearchHistoryChange) =
    rememberPreference(PauseSearchHistoryKey, defaultValue = false)
  val (disableScreenshot, onDisableScreenshotChange) =
    rememberPreference(DisableScreenshotKey, defaultValue = false)
  val (shareAnonymousReports, onShareAnonymousReportsChange) =
    rememberPreference(ShareAnonymousReportsKey, defaultValue = SHARE_ANONYMOUS_REPORTS_DEFAULT)

  var showAppLanguageDialog by remember { mutableStateOf(false) }
  var showLanguageDialog by remember { mutableStateOf(false) }
  var showCountryDialog by remember { mutableStateOf(false) }
  var showClearListenDialog by remember { mutableStateOf(false) }
  var showClearSearchDialog by remember { mutableStateOf(false) }

  if (showAppLanguageDialog) {
    val options = remember {
      listOf(SYSTEM_DEFAULT to "System default") +
        LanguageCodeToName.entries.map { it.key to it.value }.sortedBy { it.second }
    }
    SimplePickerDialog(
      title = "App language",
      options = options,
      selectedKey = appLanguage,
      onSelect = {
        onAppLanguageChange(it)
        showAppLanguageDialog = false
      },
      onDismiss = { showAppLanguageDialog = false },
    )
  }

  if (showLanguageDialog) {
    val options = remember {
      listOf(SYSTEM_DEFAULT to "System default") +
        LanguageCodeToName.entries.map { it.key to it.value }.sortedBy { it.second }
    }
    SimplePickerDialog(
      title = "Content language",
      options = options,
      selectedKey = contentLanguage,
      onSelect = {
        onContentLanguageChange(it)
        showLanguageDialog = false
      },
      onDismiss = { showLanguageDialog = false },
    )
  }

  if (showCountryDialog) {
    val options = remember {
      listOf(SYSTEM_DEFAULT to "System default") +
        CountryCodeToName.entries.map { it.key to it.value }.sortedBy { it.second }
    }
    SimplePickerDialog(
      title = "Content region",
      options = options,
      selectedKey = contentCountry,
      onSelect = {
        onContentCountryChange(it)
        showCountryDialog = false
      },
      onDismiss = { showCountryDialog = false },
    )
  }

  if (showClearListenDialog) {
    DefaultDialog(
      onDismiss = { showClearListenDialog = false },
      content = {
        Text(
          text = stringResource(R.string.clear_listen_history_confirm),
          color = CadenceTokens.textSecondary,
          modifier = Modifier.padding(horizontal = 18.dp),
        )
      },
      buttons = {
        TextButton(onClick = { showClearListenDialog = false }) {
          Text(text = stringResource(android.R.string.cancel))
        }
        TextButton(
          onClick = {
            showClearListenDialog = false
            database.query { clearListenHistory() }
          },
        ) {
          Text(text = "Clear", color = CadenceTokens.negative)
        }
      },
    )
  }

  if (showClearSearchDialog) {
    DefaultDialog(
      onDismiss = { showClearSearchDialog = false },
      content = {
        Text(
          text = stringResource(R.string.clear_search_history_confirm),
          color = CadenceTokens.textSecondary,
          modifier = Modifier.padding(horizontal = 18.dp),
        )
      },
      buttons = {
        TextButton(onClick = { showClearSearchDialog = false }) {
          Text(text = stringResource(android.R.string.cancel))
        }
        TextButton(
          onClick = {
            showClearSearchDialog = false
            database.query { clearSearchHistory() }
          },
        ) {
          Text(text = "Clear", color = CadenceTokens.negative)
        }
      },
    )
  }

  val appLanguageLabel =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Open system language settings"
    else if (appLanguage == SYSTEM_DEFAULT) "System default"
    else LanguageCodeToName[appLanguage] ?: appLanguage
  val languageLabel =
    if (contentLanguage == SYSTEM_DEFAULT) "System default"
    else LanguageCodeToName[contentLanguage] ?: contentLanguage
  val countryLabel =
    if (contentCountry == SYSTEM_DEFAULT) "System default"
    else CountryCodeToName[contentCountry] ?: contentCountry

  if (showVideoHubSheet) {
    echo.music.iad1tya.videohub.VideoHubSignInSheet(
      onDismiss = { showVideoHubSheet = false },
      musicSignedIn = !com.music.innertube.YouTube.cookie.isNullOrBlank(),
      onOpenMusicLogin = { navController.navigate("login") },
    )
  }

  CadenceSettingsScaffold(
    title = "Content & privacy",
    navController = navController,
    listState = listState,
  ) {
    item(key = "language_region") {
      SettingsGroupCard(title = "Language & region") {
        SettingsNavRow(
          icon = Icons.Outlined.Translate,
          title = "App language",
          subtitle = appLanguageLabel,
          isHighlighted = activeHighlight?.contains("App language", ignoreCase = true) == true,
          onClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              runCatching {
                context.startActivity(
                  Intent(
                    Settings.ACTION_APP_LOCALE_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                  ),
                )
              }.onFailure { showAppLanguageDialog = true }
            } else {
              showAppLanguageDialog = true
            }
          },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Language,
          title = "Content language",
          subtitle = languageLabel,
          isHighlighted = activeHighlight?.contains("Content language", ignoreCase = true) == true,
          onClick = { showLanguageDialog = true },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Public,
          title = "Content region",
          subtitle = countryLabel,
          isHighlighted = activeHighlight?.contains("region", ignoreCase = true) == true,
          onClick = { showCountryDialog = true },
        )
      }
    }

    item(key = "content_filters") {
      SettingsGroupCard(title = "Content filters") {
        SettingsSwitchRow(
          title = "Hide explicit tracks",
          description = "Filter explicit songs from recommendations and playlists",
          checked = hideExplicit,
          isHighlighted = activeHighlight?.contains("explicit", ignoreCase = true) == true,
          onCheckedChange = onHideExplicitChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Hide music videos",
          description = "Prefer studio audio tracks over music videos",
          checked = hideVideoSongs,
          isHighlighted = activeHighlight?.contains("video", ignoreCase = true) == true,
          onCheckedChange = onHideVideoSongsChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Hide YouTube Shorts",
          description = "Keep vertical short clips out of Home and search",
          checked = hideShorts,
          isHighlighted = activeHighlight?.contains("Shorts", ignoreCase = true) == true,
          onCheckedChange = onHideShortsChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Skip sponsors & intros",
          description = "Use SponsorBlock to skip non-music segments in videos",
          checked = sponsorBlockEnabled,
          isHighlighted = activeHighlight?.contains("Sponsor", ignoreCase = true) == true,
          onCheckedChange = onSponsorBlockEnabledChange,
        )
      }
    }

    item(key = "history_privacy") {
      val hasMusicSession = musicCookie.contains("SAPISID") || !com.music.innertube.YouTube.cookie.isNullOrBlank()
      val videoHubStatus =
        when (val st = videoHubAuthState) {
          is echo.music.iad1tya.videohub.VideoHubAuthState.SignedIn -> {
            val vhEmail = st.selectedAccount.email?.trim().orEmpty()
            val vhName = st.selectedAccount.name.trim()
            val mismatch =
              hasMusicSession &&
                when {
                  accountEmail.isNotBlank() && vhEmail.isNotBlank() ->
                    !accountEmail.trim().equals(vhEmail, ignoreCase = true)
                  accountName.isNotBlank() && vhName.isNotBlank() ->
                    !accountName.trim().equals(vhName, ignoreCase = true)
                  else -> false
                }
            if (mismatch) {
              "Signed in as ${st.selectedAccount.name} (differs from Music account — Home feed still uses Music)"
            } else {
              "Signed in as ${st.selectedAccount.name}"
            }
          }
          is echo.music.iad1tya.videohub.VideoHubAuthState.TokenExpired -> "Session expired — tap to reconnect"
          is echo.music.iad1tya.videohub.VideoHubAuthState.Pairing -> "Waiting for activation code…"
          is echo.music.iad1tya.videohub.VideoHubAuthState.SignedOut ->
            if (hasMusicSession) "Using Music login for Home feed (TV OAuth optional for watch-history sync)"
            else "Not signed in (separate from YouTube Music)"
        }
      SettingsGroupCard(title = "History & safety") {
        SettingsNavRow(
          icon = Icons.Outlined.Public,
          title = "YouTube Video Hub (OAuth)",
          subtitle = videoHubStatus,
          onClick = { showVideoHubSheet = true },
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Sync watch history to YouTube",
          description =
            if (pauseListenHistory) "Paused by global Pause listening history"
            else "Updates your YouTube History & resume bar from Video Hub plays",
          checked = syncYouTubeHistory && !pauseListenHistory,
          enabled = !pauseListenHistory,
          onCheckedChange = onSyncYouTubeHistoryChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Pause listening history",
          description = "Stops recording plays and pauses scrobbling",
          checked = pauseListenHistory,
          isHighlighted = activeHighlight?.contains("listen", ignoreCase = true) == true,
          onCheckedChange = onPauseListenHistoryChange,
        )
        SettingsGroupDivider()
        SettingsDestructiveRow(
          icon = Icons.Outlined.DeleteOutline,
          title = "Clear listening history",
          subtitle = "Remove recently played songs from this device",
          onClick = { showClearListenDialog = true },
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Pause search history",
          description = "Stops saving queries you search for",
          checked = pauseSearchHistory,
          isHighlighted = activeHighlight?.contains("search", ignoreCase = true) == true,
          onCheckedChange = onPauseSearchHistoryChange,
        )
        SettingsGroupDivider()
        SettingsDestructiveRow(
          icon = Icons.Outlined.DeleteOutline,
          title = "Clear search history",
          subtitle = "Remove saved search queries from this device",
          onClick = { showClearSearchDialog = true },
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Block screenshots",
          description = "Hide Cadence from screenshots and the Recents preview",
          checked = disableScreenshot,
          isHighlighted = activeHighlight?.contains("screenshot", ignoreCase = true) == true,
          onCheckedChange = onDisableScreenshotChange,
        )
      }
    }

    item(key = "blocked_disliked") {
      SettingsGroupCard(title = "Blocked & disliked") {
        SettingsNavRow(
          icon = Icons.Outlined.Block,
          title = "Blocked artists",
          subtitle = "Manage artists hidden from recommendations",
          isHighlighted = activeHighlight?.contains("Blocked", ignoreCase = true) == true,
          onClick = { navController.navigate("blocked_artists") },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.ThumbDown,
          title = "Disliked songs",
          subtitle = "Review and restore songs you disliked",
          isHighlighted = activeHighlight?.contains("Disliked", ignoreCase = true) == true,
          onClick = { navController.navigate("disliked_songs") },
        )
      }
    }

    item(key = "diagnostics_opt_in") {
      SettingsGroupCard(
        title = "Diagnostics (opt-in)",
        footer =
          "Off by default. When enabled, Cadence sends redacted crash logs only — no daily tracking ping, and never cookies, tokens, emails, file paths, or listening history.",
      ) {
        SettingsSwitchRow(
          title = "Share anonymous crash reports",
          description =
            "Sends app version, device model, Android version, network type, and a random install ID hashed on the server",
          checked = shareAnonymousReports,
          isHighlighted =
            activeHighlight?.contains("crash", ignoreCase = true) == true ||
              activeHighlight?.contains("anonymous", ignoreCase = true) == true ||
              activeHighlight?.contains("telemetry", ignoreCase = true) == true,
          onCheckedChange = onShareAnonymousReportsChange,
        )
      }
    }
  }
}

@Composable
private fun SimplePickerDialog(
  title: String,
  options: List<Pair<String, String>>,
  selectedKey: String,
  onSelect: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  DefaultDialog(
    onDismiss = onDismiss,
    horizontalAlignment = Alignment.Start,
    title = {
      Text(text = title, color = CadenceTokens.textPrimary, fontWeight = FontWeight.Bold)
    },
    buttons = {
      TextButton(onClick = onDismiss) {
        Text("Close", color = CadenceTokens.textSecondary)
      }
    },
  ) {
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
      items(options, key = { it.first }) { (code, label) ->
        val isSelected = code == selectedKey
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clickable { onSelect(code) }
              .padding(vertical = 12.dp, horizontal = 4.dp),
        ) {
          Text(
            text = label,
            color = if (isSelected) CadenceTokens.positive else CadenceTokens.textPrimary,
            fontSize = 15.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
          )
        }
      }
    }
  }
}
