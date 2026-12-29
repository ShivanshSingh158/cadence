package echo.music.iad1tya.ui.screens.settings

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.music.echo.spotify.SpotifyHomeSectionsCache
import com.music.echo.spotify.SpotifyTwoWaySyncManager
import com.music.innertube.YouTube
import com.music.innertube.utils.parseCookieString
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AccountChannelHandleKey
import echo.music.iad1tya.constants.AccountCustomLabelsKey
import echo.music.iad1tya.constants.AccountEmailKey
import echo.music.iad1tya.constants.AccountNameKey
import echo.music.iad1tya.constants.DataSyncIdKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.SavedAccountsKey
import echo.music.iad1tya.constants.SpotifyAccessTokenExpiresAtKey
import echo.music.iad1tya.constants.SpotifyAccessTokenKey
import echo.music.iad1tya.constants.SpotifyAccountAvatarUrlKey
import echo.music.iad1tya.constants.SpotifyAccountNameKey
import echo.music.iad1tya.constants.SpotifyCustomNameKey
import echo.music.iad1tya.constants.SpotifyCustomSubtitleKey
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.constants.SpotifySpKeyKey
import echo.music.iad1tya.constants.UseLoginForBrowse
import echo.music.iad1tya.constants.VisitorDataKey
import echo.music.iad1tya.constants.YtmSyncKey
import echo.music.iad1tya.models.AccountData
import echo.music.iad1tya.models.isSameAccount
import echo.music.iad1tya.models.stableKey
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.EchoSwitch
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.screens.home.AccountAvatar
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.YTPlayerUtils
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.AccountSettingsViewModel
import echo.music.iad1tya.viewmodels.HomeViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val SpotifyGreen: Color
  @Composable get() = echo.music.iad1tya.ui.theme.CadenceTokens.accent

@Serializable
private data class AccountLabelOverride(
  val name: String = "",
  val subtitle: String = "",
)

private sealed class EditLabelTarget {
  data class Google(
    val stableKey: String,
    val originalName: String,
    val originalSubtitle: String,
    val currentCustomName: String,
    val currentCustomSubtitle: String,
  ) : EditLabelTarget()

  data class Spotify(
    val originalName: String,
    val currentCustomName: String,
    val currentCustomSubtitle: String,
  ) : EditLabelTarget()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSettingsScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null,
) {
  val scrollState = rememberScrollState()
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  // Google / YouTube Music preferences
  val (accountNamePref, _) = rememberPreference(AccountNameKey, "")
  val (accountEmail, _) = rememberPreference(AccountEmailKey, "")
  val (accountChannelHandle, _) = rememberPreference(AccountChannelHandleKey, "")
  val (innerTubeCookie, onInnerTubeCookieChange) = rememberPreference(InnerTubeCookieKey, "")
  val (visitorData, _) = rememberPreference(VisitorDataKey, "")
  val (dataSyncId, _) = rememberPreference(DataSyncIdKey, "")
  val (savedAccountsJson, onSavedAccountsJsonChange) = rememberPreference(SavedAccountsKey, "[]")
  val (customLabelsJson, onCustomLabelsJsonChange) = rememberPreference(AccountCustomLabelsKey, "{}")
  val (useLoginForBrowse, onUseLoginForBrowseChange) = rememberPreference(UseLoginForBrowse, true)
  val (ytmSync, onYtmSyncChange) = rememberPreference(YtmSyncKey, true)

  // Spotify preferences
  val (spotifySpDc, onSpotifySpDcChange) = rememberPreference(SpotifySpDcKey, "")
  val (_, onSpotifySpKeyChange) = rememberPreference(SpotifySpKeyKey, "")
  val (spotifyAccountName, onSpotifyAccountNameChange) = rememberPreference(SpotifyAccountNameKey, "")
  val (spotifyAccountAvatarUrl, onSpotifyAccountAvatarUrlChange) =
    rememberPreference(SpotifyAccountAvatarUrlKey, "")
  val (_, onSpotifyAccessTokenChange) = rememberPreference(SpotifyAccessTokenKey, "")
  val (_, onSpotifyTokenExpiresChange) = rememberPreference(SpotifyAccessTokenExpiresAtKey, 0L)
  val (spotifyCustomName, onSpotifyCustomNameChange) = rememberPreference(SpotifyCustomNameKey, "")
  val (spotifyCustomSubtitle, onSpotifyCustomSubtitleChange) =
    rememberPreference(SpotifyCustomSubtitleKey, "")
  val (spotifyTwoWaySync, onSpotifyTwoWaySyncChange) =
    rememberPreference(SpotifyTwoWaySyncManager.SpotifyTwoWaySyncKey, true)

  val isLoggedIn = remember(innerTubeCookie) { "SAPISID" in parseCookieString(innerTubeCookie) }
  val isSpotifyConnected = spotifySpDc.isNotBlank()

  val homeViewModel: HomeViewModel = echo.music.iad1tya.LocalHomeViewModel.current ?: hiltViewModel()
  val accountSettingsViewModel: AccountSettingsViewModel = hiltViewModel()
  val accountName by homeViewModel.accountName.collectAsStateWithLifecycle()
  val accountImageUrl by homeViewModel.accountImageUrl.collectAsStateWithLifecycle()
  val ytPremiumStatus by YTPlayerUtils.ytPremiumStatus.collectAsStateWithLifecycle()
  val spotifySyncStatus by SpotifyTwoWaySyncManager.syncStatus.collectAsStateWithLifecycle()
  val accountScope = androidx.compose.runtime.rememberCoroutineScope()

  LaunchedEffect(isLoggedIn, innerTubeCookie) {
    if (isLoggedIn) {
      YTPlayerUtils.checkAccountMenuPremium()
    }
  }
  LaunchedEffect(isSpotifyConnected) {
    if (isSpotifyConnected) {
      SpotifyTwoWaySyncManager.flushPendingRetries(context)
    }
  }

  var showLogoutDialog by remember { mutableStateOf(false) }
  var showSpotifyDisconnectDialog by remember { mutableStateOf(false) }
  var showGoogleMenu by remember { mutableStateOf(false) }
  var showSpotifyMenu by remember { mutableStateOf(false) }
  var accountPendingRemoval by remember { mutableStateOf<AccountData?>(null) }
  var editTarget by remember { mutableStateOf<EditLabelTarget?>(null) }
  var isSwitchingAccount by remember { mutableStateOf(false) }

  val customLabels =
    remember(customLabelsJson) {
      runCatching { Json.decodeFromString<Map<String, AccountLabelOverride>>(customLabelsJson) }
        .getOrDefault(emptyMap())
    }

  val savedAccounts =
    remember(savedAccountsJson) {
      try {
        Json.decodeFromString<List<AccountData>>(savedAccountsJson).distinctBy { it.stableKey() }
      } catch (_: Exception) {
        emptyList()
      }
    }

  val resolvedName =
    remember(accountNamePref, accountName) {
      when {
        accountNamePref.isNotBlank() && !accountNamePref.equals("Guest", ignoreCase = true) ->
          accountNamePref
        accountName.isNotBlank() && !accountName.equals("Guest", ignoreCase = true) ->
          accountName
        else -> ""
      }
    }

  val activeGoogleKey =
    remember(dataSyncId, accountEmail, innerTubeCookie, resolvedName) {
      AccountData(
        name = resolvedName,
        email = accountEmail,
        channelHandle = accountChannelHandle,
        cookie = innerTubeCookie,
        visitorData = visitorData,
        dataSyncId = dataSyncId,
        avatarUrl = accountImageUrl.orEmpty(),
      ).stableKey()
    }
  val activeOverride = customLabels[activeGoogleKey]
  val displayedActiveName =
    activeOverride?.name?.takeIf { it.isNotBlank() } ?: resolvedName.ifBlank { "YouTube Music" }
  val displayedActiveSubtitle =
    activeOverride?.subtitle?.takeIf { it.isNotBlank() }
      ?: accountEmail.ifBlank { accountChannelHandle }

  val displayedSpotifyName =
    spotifyCustomName.takeIf { it.isNotBlank() }
      ?: spotifyAccountName.takeIf { it.isNotBlank() }
      ?: "Spotify"
  val displayedSpotifySubtitle =
    spotifyCustomSubtitle.takeIf { it.isNotBlank() }
      ?: if (spotifyTwoWaySync) {
        when (spotifySyncStatus) {
          SpotifyTwoWaySyncManager.SyncStatus.SYNCING -> "Connected · Syncing…"
          SpotifyTwoWaySyncManager.SyncStatus.PENDING_RETRY -> "Connected · Pending retry"
          SpotifyTwoWaySyncManager.SyncStatus.SYNCED -> "Connected · Synced ✓"
          SpotifyTwoWaySyncManager.SyncStatus.IDLE -> "Connected · Two-way sync"
        }
      } else {
        "Connected"
      }

  // Keep the active account entry fresh in SavedAccountsKey.
  LaunchedEffect(isLoggedIn, innerTubeCookie, accountImageUrl, resolvedName, accountEmail, dataSyncId) {
    if (!isLoggedIn || resolvedName.isBlank()) return@LaunchedEffect

    val currentEntry =
      AccountData(
        name = resolvedName,
        email = accountEmail,
        channelHandle = accountChannelHandle,
        cookie = innerTubeCookie,
        visitorData = visitorData,
        dataSyncId = dataSyncId,
        avatarUrl = accountImageUrl.orEmpty(),
      )

    val mutableAccounts = savedAccounts.toMutableList()
    val index =
      mutableAccounts.indexOfFirst { it.isSameAccount(dataSyncId, accountEmail, innerTubeCookie) }

    val changed =
      if (index == -1) {
        mutableAccounts.add(currentEntry)
        true
      } else {
        val existing = mutableAccounts[index]
        val updated =
          existing.copy(
            name = resolvedName,
            email = accountEmail.ifBlank { existing.email },
            channelHandle = accountChannelHandle.ifBlank { existing.channelHandle },
            cookie =
              if ("SAPISID" in parseCookieString(innerTubeCookie)) innerTubeCookie
              else existing.cookie,
            visitorData = visitorData.ifBlank { existing.visitorData },
            dataSyncId = dataSyncId.ifBlank { existing.dataSyncId },
            avatarUrl = accountImageUrl?.takeIf { it.isNotBlank() } ?: existing.avatarUrl,
          )
        if (updated != existing) {
          mutableAccounts[index] = updated
          true
        } else {
          false
        }
      }

    if (changed) {
      onSavedAccountsJsonChange(Json.encodeToString(mutableAccounts))
    }
  }

  val otherAccounts =
    remember(savedAccounts, dataSyncId, accountEmail, innerTubeCookie) {
      savedAccounts.filterNot { it.isSameAccount(dataSyncId, accountEmail, innerTubeCookie) }
    }

  val onSurface = MaterialTheme.colorScheme.onSurface
  val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

  Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
      modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
      containerColor = CadenceTokens.canvas,
      topBar = {
        TopAppBar(
          title = {
            Text(
              text = stringResource(R.string.account),
              fontSize = 18.sp,
              fontWeight = FontWeight.SemiBold,
            )
          },
          navigationIcon = {
            IconButton(
              onClick = navController::navigateUp,
              onLongClick = navController::backToMain,
            ) {
              Icon(
                painter = painterResource(R.drawable.arrow_back),
                contentDescription = "Back",
              )
            }
          },
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = CadenceTokens.canvas,
              scrolledContainerColor = CadenceTokens.surfaceCard,
            ),
          scrollBehavior = scrollBehavior,
        )
      },
    ) { padding ->
      Column(
        modifier =
          Modifier.fillMaxSize()
            .padding(padding)
            .windowInsetsPadding(
              LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal),
            )
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp),
      ) {
        Spacer(Modifier.height(4.dp))

        // ── 1. YouTube Music / Google (ultra-clean, zero pills) ───────────────
        SectionLabel(text = "YouTube Music")
        Spacer(Modifier.height(6.dp))

        val premiumText =
          when (ytPremiumStatus) {
            YTPlayerUtils.YtPremiumStatus.PREMIUM -> "Premium"
            YTPlayerUtils.YtPremiumStatus.FREE -> "Free"
            YTPlayerUtils.YtPremiumStatus.CHECKING,
            YTPlayerUtils.YtPremiumStatus.UNKNOWN -> "Checking…"
            YTPlayerUtils.YtPremiumStatus.SIGNED_OUT -> ""
          }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = CadenceTokens.surfaceCard,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
          ) {
            AccountAvatar(
              name = if (isLoggedIn) displayedActiveName else "Guest",
              imageUrl = if (isLoggedIn) accountImageUrl else null,
              size = 48.dp,
              showActiveRing = isLoggedIn,
              seed = accountEmail.ifBlank { dataSyncId.ifBlank { resolvedName } },
            )

            Spacer(Modifier.width(14.dp))

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = if (isLoggedIn) displayedActiveName else "Sign in",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val subtitleText =
                if (isLoggedIn) {
                  listOfNotNull(
                    displayedActiveSubtitle.takeIf { it.isNotBlank() },
                    premiumText.takeIf { it.isNotBlank() },
                  ).joinToString(" · ")
                } else {
                  "Sync playlists, likes & mixes"
                }
              if (subtitleText.isNotBlank()) {
                Text(
                  text = subtitleText,
                  fontSize = 12.5.sp,
                  color =
                    if (isLoggedIn && ytPremiumStatus == YTPlayerUtils.YtPremiumStatus.PREMIUM) {
                      SpotifyGreen
                    } else {
                      onSurfaceVariant
                    },
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            if (isLoggedIn) {
              Box {
                CompactIconCircleButton(
                  icon = Icons.Rounded.MoreVert,
                  contentDescription = "Account options",
                  onClick = { showGoogleMenu = true },
                )
                DropdownMenu(
                  expanded = showGoogleMenu,
                  onDismissRequest = { showGoogleMenu = false },
                  containerColor = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated,
                ) {
                  DropdownMenuItem(
                    text = { Text("Edit name") },
                    onClick = {
                      showGoogleMenu = false
                      editTarget =
                        EditLabelTarget.Google(
                          stableKey = activeGoogleKey,
                          originalName = resolvedName.ifBlank { "YouTube Music" },
                          originalSubtitle = accountEmail.ifBlank { accountChannelHandle },
                          currentCustomName = activeOverride?.name.orEmpty(),
                          currentCustomSubtitle = activeOverride?.subtitle.orEmpty(),
                        )
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Re-check Premium") },
                    onClick = {
                      showGoogleMenu = false
                      accountScope.launch {
                        val isPremium = YTPlayerUtils.checkAccountMenuPremium()
                        Toast.makeText(
                            context,
                            if (isPremium) "Music Premium detected ✓" else "Free account",
                            Toast.LENGTH_SHORT,
                          )
                          .show()
                      }
                    },
                  )
                  DropdownMenuItem(
                    text = {
                      Text(
                        stringResource(R.string.action_logout),
                        color = MaterialTheme.colorScheme.error,
                      )
                    },
                    onClick = {
                      showGoogleMenu = false
                      showLogoutDialog = true
                    },
                  )
                }
              }
            } else {
              TextButton(
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  navController.navigate("login")
                },
              ) {
                Text(
                  text = "Log in",
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = SpotifyGreen,
                )
              }
            }
          }
        }

        // ── 2. Spotify (ultra-clean, zero pills, zero inner dividers) ─────────
        Spacer(Modifier.height(18.dp))
        SectionLabel(text = "Spotify")
        Spacer(Modifier.height(6.dp))

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = CadenceTokens.surfaceCard,
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (isSpotifyConnected) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
              AccountAvatar(
                name = displayedSpotifyName,
                imageUrl = spotifyAccountAvatarUrl.ifBlank { null },
                size = 46.dp,
                showActiveRing = true,
                seed = "spotify_${spotifyAccountName}",
              )
              Spacer(Modifier.width(14.dp))
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = displayedSpotifyName,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = displayedSpotifySubtitle,
                  fontSize = 12.5.sp,
                  color = onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Box {
                CompactIconCircleButton(
                  icon = Icons.Rounded.MoreVert,
                  contentDescription = "Spotify options",
                  onClick = { showSpotifyMenu = true },
                )
                DropdownMenu(
                  expanded = showSpotifyMenu,
                  onDismissRequest = { showSpotifyMenu = false },
                  containerColor = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated,
                ) {
                  DropdownMenuItem(
                    text = { Text("Edit name") },
                    onClick = {
                      showSpotifyMenu = false
                      editTarget =
                        EditLabelTarget.Spotify(
                          originalName = spotifyAccountName.ifBlank { "Spotify" },
                          currentCustomName = spotifyCustomName,
                          currentCustomSubtitle = spotifyCustomSubtitle,
                        )
                    },
                  )
                  DropdownMenuItem(
                    text = {
                      Text(
                        if (spotifyTwoWaySync) "Disable two-way sync"
                        else "Enable two-way sync",
                      )
                    },
                    onClick = {
                      showSpotifyMenu = false
                      onSpotifyTwoWaySyncChange(!spotifyTwoWaySync)
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Refresh feed") },
                    onClick = {
                      showSpotifyMenu = false
                      scope.launch {
                        SpotifyHomeSectionsCache.clearAll(context)
                        homeViewModel.refresh()
                        Toast.makeText(context, "Refreshing Spotify feed…", Toast.LENGTH_SHORT).show()
                      }
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Open library") },
                    onClick = {
                      showSpotifyMenu = false
                      navController.navigate("library")
                    },
                  )
                  DropdownMenuItem(
                    text = {
                      Text(
                        "Disconnect",
                        color = MaterialTheme.colorScheme.error,
                      )
                    },
                    onClick = {
                      showSpotifyMenu = false
                      showSpotifyDisconnectDialog = true
                    },
                  )
                }
              }
            }
          } else {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    navController.navigate("settings/spotify_login")
                  }
                  .padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Connect Spotify",
                  fontSize = 15.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = onSurface,
                )
                Text(
                  text = "Sync mixes, playlists & Liked Songs",
                  fontSize = 12.5.sp,
                  color = onSurfaceVariant,
                )
              }
              Text(
                text = "Connect",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = SpotifyGreen,
                modifier = Modifier.padding(horizontal = 8.dp),
              )
            }
          }
        }

        // ── 3. Switch Google Account List ─────────────────────────────────────
        if (isLoggedIn || otherAccounts.isNotEmpty()) {
          Spacer(Modifier.height(20.dp))
          SectionLabel(text = if (otherAccounts.isNotEmpty()) "Switch Google account" else "Google accounts")
          Spacer(Modifier.height(4.dp))

          otherAccounts.forEach { account ->
            val key = account.stableKey()
            val override = customLabels[key]
            val rowName = override?.name?.takeIf { it.isNotBlank() } ?: account.name
            val rowSub = override?.subtitle?.takeIf { it.isNotBlank() } ?: account.email
            val rowInteraction = remember(key) { MutableInteractionSource() }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .cadencePressScale(rowInteraction, pressedScale = 0.985f)
                  .clickable(interactionSource = rowInteraction) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    isSwitchingAccount = true
                    YTPlayerUtils.resetPremiumCheck(clearActiveFlag = true)
                    echo.music.iad1tya.utils.InnerTubeXResolver.onSessionChanged()
                    accountSettingsViewModel.saveTokenAndRestart(
                      context = context,
                      cookie = account.cookie,
                      visitorData = account.visitorData,
                      dataSyncId = account.dataSyncId,
                      accountName = account.name,
                      accountEmail = account.email,
                      accountChannelHandle = account.channelHandle,
                    )
                  }
                  .padding(horizontal = 4.dp, vertical = 8.dp),
            ) {
              AccountAvatar(
                name = rowName,
                imageUrl = account.avatarUrl,
                size = 38.dp,
                seed = account.email.ifBlank { account.dataSyncId.ifBlank { account.name } },
              )
              Spacer(Modifier.width(12.dp))
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
              ) {
                Text(
                  text = rowName,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Medium,
                  color = onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (rowSub.isNotBlank()) {
                  Text(
                    text = rowSub,
                    fontSize = 12.sp,
                    color = onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              CompactIconCircleButton(
                icon = Icons.Rounded.Edit,
                contentDescription = "Edit account name",
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  editTarget =
                    EditLabelTarget.Google(
                      stableKey = key,
                      originalName = account.name,
                      originalSubtitle = account.email,
                      currentCustomName = override?.name.orEmpty(),
                      currentCustomSubtitle = override?.subtitle.orEmpty(),
                    )
                },
              )
              CompactIconCircleButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Remove account",
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  accountPendingRemoval = account
                },
              )
            }
          }

          val addInteraction = remember { MutableInteractionSource() }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .cadencePressScale(addInteraction, pressedScale = 0.985f)
                .clickable(interactionSource = addInteraction) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  navController.navigate("login")
                }
                .padding(horizontal = 4.dp, vertical = 9.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(38.dp)
                  .clip(CircleShape)
                  .background(CadenceTokens.surfaceElevated),
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = onSurface,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(Modifier.width(12.dp))
            Text(
              text = "Add another account",
              fontSize = 14.sp,
              fontWeight = FontWeight.Medium,
              color = onSurface,
            )
          }
        }

        // ── 4. Preferences (Spotify green switches) ───────────────────────────
        if (isLoggedIn) {
          Spacer(Modifier.height(20.dp))
          SectionLabel(text = "Preferences")
          Spacer(Modifier.height(4.dp))

          CompactToggleRow(
            icon = Icons.Rounded.AddCircleOutline,
            title = stringResource(R.string.more_content),
            subtitle = "Use account for browse & mixes",
            checked = useLoginForBrowse,
            isHighlighted = highlightKey == stringResource(R.string.more_content),
            onCheckedChange = { enabled ->
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              YouTube.useLoginForBrowse = enabled
              onUseLoginForBrowseChange(enabled)
            },
          )

          CompactToggleRow(
            icon = Icons.Rounded.Sync,
            title = stringResource(R.string.yt_sync),
            subtitle = "Sync likes & playlists",
            checked = ytmSync,
            isHighlighted = highlightKey == stringResource(R.string.yt_sync),
            onCheckedChange = { enabled ->
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onYtmSyncChange(enabled)
            },
          )
        }

        // ── 5. Quick Access ───────────────────────────────────────────────────
        Spacer(Modifier.height(20.dp))
        SectionLabel(text = "Connected apps")
        Spacer(Modifier.height(4.dp))

        QuickAccessRow(
          iconRes = R.drawable.sync,
          title = "Last.fm & ListenBrainz",
          subtitle = "Scrobble plays and sync likes automatically",
          onClick = { navController.navigate("settings/lastfm") },
        )
        QuickAccessRow(
          iconRes = R.drawable.info,
          title = "Discord Rich Presence",
          subtitle = "Show listening status on Discord (unofficial)",
          onClick = { navController.navigate("settings/discord") },
        )

        Spacer(Modifier.height(16.dp))
        SectionLabel(text = "Shortcuts")
        Spacer(Modifier.height(4.dp))

        QuickAccessRow(
          iconRes = R.drawable.trending_up,
          title = "Listening stats",
          subtitle = "Music & podcast listening insights",
          onClick = { navController.navigate("stats") },
        )
        QuickAccessRow(
          iconRes = R.drawable.backup,
          title = "Backup & restore",
          subtitle = "Export or restore your library",
          onClick = { navController.navigate("settings/backup_restore") },
        )

        Spacer(Modifier.height(24.dp))
        Spacer(
          Modifier.windowInsetsPadding(
            LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom),
          ),
        )
      }
    }

    // Subtle switching overlay
    AnimatedVisibility(
      visible = isSwitchingAccount,
      enter = fadeIn(tween(180)),
      exit = fadeOut(tween(180)),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = CadenceTokens.surfaceSheet,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
          ) {
            CircularProgressIndicator(
              strokeWidth = 2.5.dp,
              color = SpotifyGreen,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "Switching account…",
              fontSize = 14.sp,
              fontWeight = FontWeight.Medium,
              color = onSurface,
            )
          }
        }
      }
    }
  }

  // Edit display name / label dialog (safe local override — never touches tokens)
  editTarget?.let { target ->
    val (title, defaultName, defaultSubtitle, initName, initSubtitle) =
      when (target) {
        is EditLabelTarget.Google ->
          FiveTuple(
            "Edit Google account",
            target.originalName,
            target.originalSubtitle,
            target.currentCustomName,
            target.currentCustomSubtitle,
          )
        is EditLabelTarget.Spotify ->
          FiveTuple(
            "Edit Spotify account",
            target.originalName,
            "Connected",
            target.currentCustomName,
            target.currentCustomSubtitle,
          )
      }
    EditAccountLabelDialog(
      title = title,
      originalName = defaultName,
      originalSubtitle = defaultSubtitle,
      initialName = initName,
      initialSubtitle = initSubtitle,
      onDismiss = { editTarget = null },
      onReset = {
        when (target) {
          is EditLabelTarget.Google -> {
            val next = customLabels.toMutableMap().apply { remove(target.stableKey) }
            onCustomLabelsJsonChange(Json.encodeToString(next))
          }
          is EditLabelTarget.Spotify -> {
            onSpotifyCustomNameChange("")
            onSpotifyCustomSubtitleChange("")
          }
        }
        editTarget = null
      },
      onSave = { newName, newSubtitle ->
        when (target) {
          is EditLabelTarget.Google -> {
            val next = customLabels.toMutableMap()
            if (newName.isBlank() && newSubtitle.isBlank()) {
              next.remove(target.stableKey)
            } else {
              next[target.stableKey] = AccountLabelOverride(newName.trim(), newSubtitle.trim())
            }
            onCustomLabelsJsonChange(Json.encodeToString(next))
          }
          is EditLabelTarget.Spotify -> {
            onSpotifyCustomNameChange(newName.trim())
            onSpotifyCustomSubtitleChange(newSubtitle.trim())
          }
        }
        editTarget = null
      },
    )
  }

  // Spotify disconnect dialog (asks: Keep offline snapshot vs Remove synced items; never clears Google cookies)
  if (showSpotifyDisconnectDialog) {
    val spotifyDisconnectDb = echo.music.iad1tya.LocalDatabase.current
    DefaultDialog(
      onDismiss = { showSpotifyDisconnectDialog = false },
      title = { Text("Disconnect Spotify?") },
      buttons = {
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = {
              onSpotifyCustomNameChange("")
              onSpotifyCustomSubtitleChange("")
              scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                echo.music.iad1tya.spotify.SpotifySessionManager.clearSession(
                  context = context,
                  markNeedsReauth = false,
                  removeSyncedMirrors = false,
                  database = spotifyDisconnectDb,
                )
              }
              showSpotifyDisconnectDialog = false
              Toast.makeText(context, "Spotify disconnected · snapshot kept", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Keep offline snapshot (read-only)")
          }
          FilledTonalButton(
            onClick = {
              onSpotifyCustomNameChange("")
              onSpotifyCustomSubtitleChange("")
              scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                echo.music.iad1tya.spotify.SpotifySessionManager.clearSession(
                  context = context,
                  markNeedsReauth = false,
                  removeSyncedMirrors = true,
                  database = spotifyDisconnectDb,
                )
              }
              showSpotifyDisconnectDialog = false
              Toast.makeText(context, "Spotify disconnected · synced items removed", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
            colors =
              ButtonDefaults.filledTonalButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
              ),
          ) {
            Text("Remove synced Spotify items")
          }
          TextButton(
            onClick = { showSpotifyDisconnectDialog = false },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(stringResource(android.R.string.cancel))
          }
        }
      },
    ) {
      Text(
        text = "Your Google / YouTube Music account, downloads, and local playlists stay untouched.",
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }

  // Google logout dialog
  if (showLogoutDialog) {
    DefaultDialog(
      onDismiss = { showLogoutDialog = false },
      title = { Text(stringResource(R.string.logout_dialog_title)) },
      buttons = {
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = {
              YTPlayerUtils.resetPremiumCheck(clearActiveFlag = true)
              accountSettingsViewModel.logoutKeepData(context, onInnerTubeCookieChange)
              showLogoutDialog = false
              navController.navigateUp()
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(stringResource(R.string.logout_keep_data))
          }

          FilledTonalButton(
            onClick = {
              YTPlayerUtils.resetPremiumCheck(clearActiveFlag = true)
              accountSettingsViewModel.logoutAndClearSyncedContent(
                context,
                onInnerTubeCookieChange,
              )
              showLogoutDialog = false
              navController.navigateUp()
            },
            modifier = Modifier.fillMaxWidth(),
            colors =
              ButtonDefaults.filledTonalButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
              ),
          ) {
            Text(stringResource(R.string.logout_clear_data))
          }

          TextButton(
            onClick = { showLogoutDialog = false },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(stringResource(android.R.string.cancel))
          }
        }
      },
    ) {
      Text(
        text = stringResource(R.string.logout_dialog_message),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(bottom = 8.dp),
      )
    }
  }

  // Remove saved Google account confirmation dialog
  accountPendingRemoval?.let { pending ->
    DefaultDialog(
      onDismiss = { accountPendingRemoval = null },
      title = { Text("Remove account?") },
      buttons = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = { accountPendingRemoval = null }) {
            Text(stringResource(android.R.string.cancel))
          }
          Spacer(Modifier.width(8.dp))
          FilledTonalButton(
            onClick = {
              val updated = savedAccounts.filterNot { it.isSameAccount(pending) }
              onSavedAccountsJsonChange(Json.encodeToString(updated))
              accountPendingRemoval = null
            },
            colors =
              ButtonDefaults.filledTonalButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
              ),
          ) {
            Text("Remove")
          }
        }
      },
    ) {
      Text(
        text = "Remove \"${pending.name}\" from quick account switching?",
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}

private data class FiveTuple<A, B, C, D, E>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
  val fifth: E,
)

@Composable
private fun EditAccountLabelDialog(
  title: String,
  originalName: String,
  originalSubtitle: String,
  initialName: String,
  initialSubtitle: String,
  onDismiss: () -> Unit,
  onReset: () -> Unit,
  onSave: (String, String) -> Unit,
) {
  var name by remember { mutableStateOf(initialName) }
  var subtitle by remember { mutableStateOf(initialSubtitle) }

  DefaultDialog(
    onDismiss = onDismiss,
    title = { Text(title, fontWeight = FontWeight.Bold) },
    buttons = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(onClick = onReset) {
          Text("Reset", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onDismiss) {
          Text(stringResource(android.R.string.cancel))
        }
        Spacer(Modifier.width(6.dp))
        Button(
          onClick = { onSave(name, subtitle) },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = SpotifyGreen,
              contentColor = Color.Black,
            ),
          shape = CircleShape,
        ) {
          Text("Save", fontWeight = FontWeight.Bold)
        }
      }
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Display name") },
        placeholder = { Text(originalName) },
        singleLine = true,
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = SpotifyGreen,
            focusedLabelColor = SpotifyGreen,
            cursorColor = SpotifyGreen,
          ),
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = subtitle,
        onValueChange = { subtitle = it },
        label = { Text("Label / ID note (optional)") },
        placeholder = { Text(originalSubtitle.ifBlank { "e.g. Main, Work, Car" }) },
        singleLine = true,
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = SpotifyGreen,
            focusedLabelColor = SpotifyGreen,
            cursorColor = SpotifyGreen,
          ),
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
private fun StatusPill(text: String, color: Color) {
  Surface(
    shape = CircleShape,
    color = color.copy(alpha = 0.14f),
  ) {
    Text(
      text = text,
      fontSize = 11.sp,
      fontWeight = FontWeight.SemiBold,
      color = color,
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
    )
  }
}

@Composable
private fun CompactIconCircleButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(34.dp)
        .clip(CircleShape)
        .clickable(onClick = onClick),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(18.dp),
    )
  }
}

@Composable
private fun SectionLabel(text: String) {
  Text(
    text = text,
    fontSize = 13.sp,
    fontWeight = FontWeight.SemiBold,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
  )
}

@Composable
private fun CompactToggleRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  isHighlighted: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(
          if (isHighlighted) SpotifyGreen.copy(alpha = 0.16f)
          else Color.Transparent,
        )
        .cadencePressScale(interactionSource, pressedScale = 0.99f)
        .clickable(interactionSource = interactionSource) { onCheckedChange(!checked) }
        .padding(horizontal = 4.dp, vertical = 8.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
      modifier = Modifier.size(21.dp),
    )
    Spacer(Modifier.width(14.dp))
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
      Text(
        text = title,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.width(8.dp))
    EchoSwitch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.scale(0.86f),
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = Color.Black,
          checkedTrackColor = SpotifyGreen,
        ),
      thumbContent = {
        Icon(
          painter = painterResource(id = if (checked) R.drawable.check else R.drawable.close),
          contentDescription = null,
          modifier = Modifier.size(SwitchDefaults.IconSize),
        )
      },
    )
  }
}

@Composable
private fun QuickAccessRow(
  iconRes: Int,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .cadencePressScale(interactionSource, pressedScale = 0.99f)
        .clickable(interactionSource = interactionSource, onClick = onClick)
        .padding(horizontal = 4.dp, vertical = 10.dp),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
      modifier = Modifier.size(21.dp),
    )
    Spacer(Modifier.width(14.dp))
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
      Text(
        text = title,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp),
    )
  }
}
