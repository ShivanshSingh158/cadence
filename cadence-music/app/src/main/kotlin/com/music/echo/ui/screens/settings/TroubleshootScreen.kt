package echo.music.iad1tya.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AccountEmailKey
import echo.music.iad1tya.constants.AccountNameKey
import echo.music.iad1tya.constants.DataSyncIdKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.constants.VisitorDataKey
import echo.music.iad1tya.echomusic.updater.AppLinksStatus
import echo.music.iad1tya.echomusic.updater.AppLinksVerifier
import echo.music.iad1tya.echomusic.updater.CadenceBrandPalette
import echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalSnackbarHostState
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.DebugReportBuilder
import echo.music.iad1tya.utils.DiagnosticCategory
import echo.music.iad1tya.utils.DiagnosticKind
import echo.music.iad1tya.utils.DiagnosticReportClient
import echo.music.iad1tya.utils.DiagnosticReportResult
import echo.music.iad1tya.utils.DiagnosticSeverity
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One-tap playback & session troubleshooting screen inspired by Echo v1.4.13,
 * styled natively in Cadence Music's Violet-Obsidian + Cyan-Mint theme.
 * Every recovery action preserves local playlists, liked songs, and offline downloads.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TroubleshootScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = LocalSnackbarHostState.current

  val ytCookie by rememberPreference(InnerTubeCookieKey, "")
  val spotifyCookie by rememberPreference(SpotifySpDcKey, "")
  val remoteConfig by CadenceRemoteConfig.state.collectAsStateWithLifecycle()
  val appLinksStatus = remember { AppLinksVerifier.checkStatus(context) }

  var isOnline by remember { mutableStateOf(checkIsOnline(context)) }
  var showResetDialog by remember { mutableStateOf(false) }

  if (showResetDialog) {
    echo.music.iad1tya.ui.component.DefaultDialog(
      onDismiss = { showResetDialog = false },
      horizontalAlignment = Alignment.Start,
      title = {
        Text(
          "Reset stale sign-in?",
          color = CadenceBrandPalette.TextPrimary,
          fontWeight = FontWeight.Bold,
        )
      },
      buttons = {
        TextButton(onClick = { showResetDialog = false }) {
          Text("Cancel", color = CadenceBrandPalette.TextMuted)
        }
        Button(
          onClick = {
            showResetDialog = false
            scope.launch(Dispatchers.IO) {
              echo.music.iad1tya.App.forgetAccount(context)
              withContext(Dispatchers.Main) {
                val launch =
                  context.packageManager.getLaunchIntentForPackage(context.packageName)
                launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                context.startActivity(launch)
              }
            }
          },
          shape = CircleShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = CadenceBrandPalette.Mint,
              contentColor = CadenceBrandPalette.OnMint,
            ),
        ) {
          Text("Reset & restart", fontWeight = FontWeight.Bold)
        }
      },
    ) {
      Text(
        "Clears your YouTube Music session token and restarts Cadence to fix stuck playback. Your local library, playlists, liked songs, and offline downloads stay completely intact.",
        color = CadenceBrandPalette.TextMuted,
        fontSize = 14.sp,
      )
    }
  }

  Box(modifier = Modifier.fillMaxSize().background(echo.music.iad1tya.ui.theme.CadenceTokens.canvas)) {
    Column(
      modifier =
        Modifier
          .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal))
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Spacer(
        Modifier.windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top),
        ),
      )
      Spacer(Modifier.height(64.dp))

      // Live Health Snapshot
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = CadenceBrandPalette.SurfaceStrong,
        border = BorderStroke(1.dp, CadenceBrandPalette.Hairline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Health checks",
            color = CadenceBrandPalette.Lavender,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
          )
          StatusRow("Network", if (isOnline) "Connected" else "Offline", isOnline)
          StatusRow(
            "YouTube Music session",
            if (ytCookie.contains("SAPISID")) "Signed in" else "Guest mode",
            ytCookie.contains("SAPISID"),
          )
          StatusRow(
            "Spotify session",
            if (spotifyCookie.isNotBlank()) "Connected" else "Not connected",
            spotifyCookie.isNotBlank(),
          )
          StatusRow(
            "App Links",
            AppLinksVerifier.statusSubtitle(appLinksStatus),
            appLinksStatus == AppLinksStatus.VERIFIED || appLinksStatus == AppLinksStatus.SELECTED,
          )
          StatusRow(
            "Remote Config OTA",
            if (remoteConfig.syncedFromServer) "Synced (v${remoteConfig.configVersion})" else "Using built-in defaults",
            remoteConfig.syncedFromServer,
          )
        }
      }

      // Safe Recovery Actions
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = CadenceBrandPalette.SurfaceStrong,
        border = BorderStroke(1.dp, CadenceBrandPalette.Hairline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          TroubleshootActionRow(
            icon = Icons.Outlined.CloudSync,
            title = "Refresh live config & network",
            subtitle = "Pull latest flags, provider priorities & podcast defaults",
            onClick = {
              isOnline = checkIsOnline(context)
              scope.launch {
                val ok = CadenceRemoteConfig.refresh(context)
                showCadenceFeedback(
                  message = if (ok) "Remote config refreshed" else "Couldn't reach config server",
                  snackbarHostState = snackbarHostState,
                  scope = scope,
                  context = context,
                )
              }
            },
          )
          TroubleshootDivider()
          TroubleshootActionRow(
            icon = Icons.Outlined.CleaningServices,
            title = "Clear temporary cache",
            subtitle = "Clears stale artwork & HTTP cache (keeps downloads)",
            onClick = {
              scope.launch(Dispatchers.IO) {
                runCatching { context.cacheDir.deleteRecursively() }
                withContext(Dispatchers.Main) {
                  showCadenceFeedback(
                    message = "Temporary cache cleared",
                    snackbarHostState = snackbarHostState,
                    scope = scope,
                    context = context,
                  )
                }
              }
            },
          )
          TroubleshootDivider()
          TroubleshootActionRow(
            icon = Icons.Outlined.RestartAlt,
            title = "Reset stale sign-in & restart",
            subtitle = "Fixes stuck streams while keeping library & downloads safe",
            onClick = { showResetDialog = true },
          )
          TroubleshootDivider()
          TroubleshootActionRow(
            icon = Icons.Outlined.CloudUpload,
            title = "Send diagnostic report",
            subtitle = "Send redacted device & error logs directly to the developer",
            onClick = {
              scope.launch {
                val payload =
                  withContext(Dispatchers.IO) {
                    DebugReportBuilder.buildStructuredPayload(
                      context = context,
                      kind = DiagnosticKind.USER_REPORT,
                      severity = DiagnosticSeverity.WARN,
                      category = DiagnosticCategory.OTHER,
                    )
                  }
                val result = DiagnosticReportClient.sendNow(context, payload.jsonString, payload.fingerprint)
                val msg =
                  when (result) {
                    is DiagnosticReportResult.Sent -> "Report sent · ID #${result.reportId}"
                    DiagnosticReportResult.QueuedOffline -> "Saved offline — will send when online"
                    is DiagnosticReportResult.RateLimited -> result.reason
                    is DiagnosticReportResult.Disabled -> result.reason
                    is DiagnosticReportResult.Failed -> result.reason
                  }
                showCadenceFeedback(
                  message = msg,
                  snackbarHostState = snackbarHostState,
                  scope = scope,
                  context = context,
                )
              }
            },
          )
          TroubleshootDivider()
          TroubleshootActionRow(
            icon = Icons.Outlined.BugReport,
            title = "Copy debug report",
            subtitle = "Copy device, audio & version details",
            onClick = {
              scope.launch {
                val reportResult = echo.music.iad1tya.utils.runSuspendCatching { DebugReportBuilder.build(context) }
                val report =
                  reportResult.getOrElse { err ->
                    val appErr = echo.music.iad1tya.utils.AppError.from(err)
                    timber.log.Timber.tag("Troubleshoot").w(err, "DebugReportBuilder failed [%s]", appErr.diagnosticCode)
                    "Cadence Music diagnostics (partial — ${appErr.diagnosticCode}: ${appErr.userMessage})"
                  }
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Cadence Debug Report", report))
                val feedbackMsg =
                  reportResult.fold(
                    onSuccess = { "Debug report copied" },
                    onFailure = { err ->
                      val code = echo.music.iad1tya.utils.AppError.from(err).diagnosticCode
                      "Couldn't build full report ($code). Copied basic info."
                    },
                  )
                showCadenceFeedback(
                  message = feedbackMsg,
                  snackbarHostState = snackbarHostState,
                  scope = scope,
                  context = context,
                )
              }
            },
          )
          TroubleshootDivider()
          TroubleshootActionRow(
            icon = Icons.Outlined.NetworkCheck,
            title = "Service status",
            subtitle = "Check live reachability for music and lyrics services",
            onClick = { navController.navigate("uptime") },
          )
        }
      }

      Spacer(Modifier.height(24.dp))
      Spacer(
        Modifier.windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom),
        ),
      )
    }

    TopAppBar(
      title = {
        Text(
          "Troubleshoot playback",
          color = CadenceBrandPalette.TextPrimary,
          fontWeight = FontWeight.Bold,
        )
      },
      navigationIcon = {
        IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
          Icon(
            painterResource(R.drawable.arrow_back),
            contentDescription = "Back",
            tint = CadenceBrandPalette.TextPrimary,
          )
        }
      },
      colors =
        TopAppBarDefaults.topAppBarColors(
          containerColor = CadenceBrandPalette.ObsidianBase.copy(alpha = 0.92f),
        ),
    )
  }
}

@Composable
private fun StatusRow(label: String, value: String, healthy: Boolean) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Icon(
      imageVector = if (healthy) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
      contentDescription = null,
      tint = if (healthy) CadenceBrandPalette.Mint else CadenceBrandPalette.TextMuted,
      modifier = Modifier.size(18.dp),
    )
    Text(
      text = label,
      color = CadenceBrandPalette.TextPrimary,
      fontSize = 13.5.sp,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = value,
      color = if (healthy) CadenceBrandPalette.Mint else CadenceBrandPalette.TextMuted,
      fontSize = 12.5.sp,
    )
  }
}

@Composable
private fun TroubleshootActionRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 14.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(CadenceBrandPalette.SurfaceElevated),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = CadenceBrandPalette.Lavender,
        modifier = Modifier.size(19.dp),
      )
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        color = CadenceBrandPalette.TextPrimary,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = subtitle,
        color = CadenceBrandPalette.TextMuted,
        fontSize = 12.5.sp,
      )
    }
  }
}

@Composable
private fun TroubleshootDivider() {
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(1.dp)
        .background(CadenceBrandPalette.Hairline),
  )
}

private fun checkIsOnline(context: Context): Boolean =
  runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }.getOrDefault(false)
