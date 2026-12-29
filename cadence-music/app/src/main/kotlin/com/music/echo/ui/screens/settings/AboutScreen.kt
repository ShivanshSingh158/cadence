package echo.music.iad1tya.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.echomusic.updater.AppLinksStatus
import echo.music.iad1tya.echomusic.updater.AppLinksVerifier
import echo.music.iad1tya.echomusic.updater.CadenceLinks
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.LocalSnackbarHostState
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.DebugReportBuilder
import echo.music.iad1tya.utils.DiagnosticCategory
import echo.music.iad1tya.utils.DiagnosticKind
import echo.music.iad1tya.utils.DiagnosticReportClient
import echo.music.iad1tya.utils.DiagnosticReportResult
import echo.music.iad1tya.utils.DiagnosticSeverity
import echo.music.iad1tya.utils.DiagnosticStore
import echo.music.iad1tya.utils.IconUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Unified About & updates screen (Category 7) backed exclusively by [CadenceTokens].
 * Fixes Light-mode white-on-light dialog bug, removes duplicate telemetry toggle (links cleanly
 * to Content & privacy), refreshes App Links status on ON_RESUME, and protects URI opens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior? = null,
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val uriHandler = LocalUriHandler.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = LocalSnackbarHostState.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val listState = rememberLazyListState()

  var appLinksStatus by remember { mutableStateOf(AppLinksVerifier.checkStatus(context)) }
  var pendingCount by remember {
    mutableIntStateOf(runCatching { DiagnosticStore.readRateState(context).pendingPayloads.size }.getOrDefault(0))
  }
  var notificationsEnabled by remember {
    mutableStateOf(echo.music.iad1tya.playback.CadenceNotificationChannels.canPostNotifications(context))
  }
  var versionTapCount by remember { mutableIntStateOf(0) }
  var showInspector by remember { mutableStateOf(false) }
  var showSendDialog by remember { mutableStateOf(false) }
  var userNote by remember { mutableStateOf("") }
  var sending by remember { mutableStateOf(false) }

  DisposableEffect(lifecycleOwner) {
    val obs = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        appLinksStatus = AppLinksVerifier.checkStatus(context)
        notificationsEnabled =
          echo.music.iad1tya.playback.CadenceNotificationChannels.canPostNotifications(context)
        pendingCount =
          runCatching { DiagnosticStore.readRateState(context).pendingPayloads.size }.getOrDefault(0)
      }
    }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }

  fun safeOpen(url: String) {
    runCatching { uriHandler.openUri(url) }.onFailure {
      showCadenceFeedback(
        message = "No browser available to open link",
        snackbarHostState = snackbarHostState,
        scope = scope,
        context = context,
        durationMs = 2000L,
      )
    }
  }

  if (showInspector) {
    DiagnosticsInspectorDialog(context = context, onDismiss = { showInspector = false })
  }

  if (showSendDialog) {
    DefaultDialog(
      onDismiss = { if (!sending) showSendDialog = false },
      title = {
        Text(
          text = "Send diagnostic report",
          color = CadenceTokens.textPrimary,
          fontWeight = FontWeight.Bold,
        )
      },
      buttons = {
        TextButton(enabled = !sending, onClick = { showSendDialog = false }) {
          Text("Cancel", color = CadenceTokens.textSecondary)
        }
        TextButton(
          enabled = !sending,
          onClick = {
            sending = true
            scope.launch {
              val payload =
                withContext(Dispatchers.IO) {
                  DebugReportBuilder.buildStructuredPayload(
                    context = context,
                    kind = DiagnosticKind.USER_REPORT,
                    severity = DiagnosticSeverity.WARN,
                    category = DiagnosticCategory.OTHER,
                    userNote = userNote.trim().take(280).ifBlank { null },
                  )
                }
              val result =
                DiagnosticReportClient.sendNow(
                  context = context,
                  payloadJson = payload.jsonString,
                  fingerprint = payload.fingerprint,
                  ignoreDedup = true,
                )
              sending = false
              showSendDialog = false
              userNote = ""
              val msg =
                when (result) {
                  is DiagnosticReportResult.Sent -> "Report sent — thank you!"
                  DiagnosticReportResult.QueuedOffline -> "Saved offline — will retry later"
                  is DiagnosticReportResult.RateLimited -> result.reason
                  is DiagnosticReportResult.Disabled -> result.reason
                  is DiagnosticReportResult.Failed -> result.reason
                }
              showCadenceFeedback(
                message = msg,
                snackbarHostState = snackbarHostState,
                scope = scope,
                context = context,
                durationMs = 2500L,
              )
            }
          },
        ) {
          Text(if (sending) "Sending…" else "Send", color = CadenceTokens.positive)
        }
      },
    ) {
      Column {
        Text(
          text =
            "Sends app version, device details, network type, and recent redacted error logs. Never includes cookies, tokens, emails, file paths, or song history.",
          color = CadenceTokens.textSecondary,
          fontSize = 13.sp,
          lineHeight = 18.sp,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
          value = userNote,
          onValueChange = { if (it.length <= 280) userNote = it },
          label = { Text("Describe what happened (optional)") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }

  CadenceSettingsScaffold(
    title = "About & updates",
    navController = navController,
    listState = listState,
  ) {
    item(key = "hero") {
      Surface(
        color = CadenceTokens.surfaceCard,
        shape = RoundedCornerShape(CadenceTokens.radiusLg),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp, horizontal = 16.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(CadenceTokens.accentContainer),
          ) {
            Image(
              painter = painterResource(IconUtils.getActiveLogoForegroundRes(context)),
              contentDescription = null,
              colorFilter = ColorFilter.tint(CadenceTokens.onAccentContainer),
              modifier = Modifier.size(38.dp),
            )
          }
          Spacer(Modifier.height(12.dp))
          Text(
            text = IconUtils.getActiveAppName(context),
            color = CadenceTokens.textPrimary,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          )
          Spacer(Modifier.height(4.dp))
          Text(
            text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            color = CadenceTokens.textSecondary,
            fontSize = 13.sp,
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .clickable {
                  versionTapCount++
                  if (versionTapCount >= 7) {
                    versionTapCount = 0
                    showInspector = true
                  } else if (versionTapCount >= 4) {
                    showCadenceFeedback(
                      message = "${7 - versionTapCount} taps to open diagnostics inspector",
                      snackbarHostState = snackbarHostState,
                      scope = scope,
                      context = context,
                      durationMs = 1200L,
                    )
                  }
                }
                .padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
    }

    item(key = "updates_group") {
      SettingsGroupCard(title = "Updates") {
        SettingsNavRow(
          icon = Icons.Outlined.SystemUpdate,
          title = "Check for updates",
          subtitle = "Silent background updates & SHA-256 verification",
          onClick = { navController.navigate("settings/update") },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.History,
          title = "Release changelog",
          subtitle = "cadenceplay.vercel.app/changelog",
          onClick = { safeOpen(CadenceLinks.CHANGELOG) },
        )
      }
    }

    item(key = "permissions_links") {
      SettingsGroupCard(title = "App & links") {
        SettingsNavRow(
          icon = Icons.Outlined.Notifications,
          title = "Notifications",
          subtitle =
            if (notificationsEnabled) "Enabled · Playback, downloads & updates"
            else "Off · Tap to enable controls & alerts",
          onClick = {
            echo.music.iad1tya.playback.CadenceNotificationChannels.openNotificationSettings(context)
          },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.VerifiedUser,
          title = "Verify & App Links",
          subtitle = AppLinksVerifier.statusSubtitle(appLinksStatus),
          onClick = {
            if (appLinksStatus == AppLinksStatus.NOT_VERIFIED) {
              runCatching {
                context.startActivity(
                  Intent(
                    Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                  ),
                )
              }.onFailure { safeOpen(CadenceLinks.VERIFY) }
            } else {
              safeOpen(CadenceLinks.VERIFY)
            }
          },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Language,
          title = "Website",
          subtitle = "cadenceplay.vercel.app",
          onClick = { safeOpen(CadenceLinks.WEBSITE) },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Policy,
          title = "Privacy policy",
          subtitle = "No ads, no tracking, opt-in crash reports only",
          onClick = { safeOpen("https://github.com/ShivanshSingh158/cadence/blob/main/PRIVACY_POLICY.md") },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Code,
          title = "Open source licenses & credits",
          subtitle = "GPLv3 source, Echo Music & Metrolist attributions",
          onClick = { navController.navigate("settings/licenses") },
        )
      }
    }

    item(key = "support_group") {
      SettingsGroupCard(title = "Support & diagnostics") {
        SettingsNavRow(
          icon = Icons.Outlined.Build,
          title = "Troubleshoot playback",
          subtitle = "Health checks, service status, cache & sign-in fix",
          onClick = { navController.navigate("settings/troubleshoot") },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Shield,
          title = "Crash reporting preference",
          subtitle = "Manage opt-in crash logs in Content & privacy",
          onClick = { navController.navigate("settings/content?highlightKey=crash") },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.BugReport,
          title = "Report an issue",
          subtitle = "Open GitHub Issues for bugs or ideas",
          onClick = { safeOpen(CadenceLinks.GITHUB_ISSUES) },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.BugReport,
          title = "Send diagnostic report",
          subtitle = "Send redacted device & error logs now",
          onClick = { showSendDialog = true },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.ContentCopy,
          title = "Copy debug report",
          subtitle = "Copy device, audio & version details",
          onClick = {
            scope.launch {
              val report =
                withContext(Dispatchers.IO) {
                  runCatching { DebugReportBuilder.build(context) }.getOrDefault("Report unavailable")
                }
              val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              cm?.setPrimaryClip(ClipData.newPlainText("Cadence debug report", report))
              showCadenceFeedback(
                message = "Debug report copied",
                snackbarHostState = snackbarHostState,
                scope = scope,
                context = context,
                durationMs = 1800L,
              )
            }
          },
        )
        if (pendingCount > 0) {
          SettingsGroupDivider(insetStartDp = 52)
          SettingsDestructiveRow(
            title = "Clear queued offline reports ($pendingCount)",
            subtitle = "Remove reports waiting for a connection",
            onClick = {
              scope.launch(Dispatchers.IO) {
                DiagnosticStore.updateRateState(context) { it.copy(pendingPayloads = emptyList()) }
                withContext(Dispatchers.Main) { pendingCount = 0 }
              }
            },
          )
        }
      }
    }

    item(key = "footer") {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      ) {
        Text(
          text = "Free & open-source under GNU GPLv3",
          color = CadenceTokens.textSecondary,
          fontSize = 12.sp,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text = "Made by Shivansh",
          color = CadenceTokens.textTertiary,
          fontSize = 12.sp,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}
