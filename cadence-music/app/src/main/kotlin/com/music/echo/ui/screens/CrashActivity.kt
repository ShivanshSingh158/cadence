package echo.music.iad1tya.ui.screens

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.echomusicTheme
import echo.music.iad1tya.utils.CrashHandler
import echo.music.iad1tya.utils.DebugReportBuilder
import echo.music.iad1tya.utils.DiagnosticCategory
import echo.music.iad1tya.utils.DiagnosticKind
import echo.music.iad1tya.utils.DiagnosticReportClient
import echo.music.iad1tya.utils.DiagnosticReportResult
import echo.music.iad1tya.utils.DiagnosticSeverity
import echo.music.iad1tya.utils.DiagnosticStore
import echo.music.iad1tya.utils.SecretRedactor
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import org.json.JSONObject

class CrashActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )

    val crashLog =
      CrashHandler.readLastCrashReport(this)
        ?: intent.getStringExtra(CrashHandler.EXTRA_CRASH_LOG)
        ?: getString(R.string.crash_no_log)
    val persistedCrashJson = DiagnosticStore.readLastCrashJson(this)

    setContent {
      val (darkMode) =
        echo.music.iad1tya.utils.rememberEnumPreference(
          echo.music.iad1tya.constants.DarkModeKey,
          echo.music.iad1tya.ui.screens.settings.DarkMode.ON,
        )
      val (pureBlack) =
        echo.music.iad1tya.utils.rememberPreference(
          echo.music.iad1tya.constants.PureBlackKey,
          defaultValue = true,
        )
      val (isNothingTheme) =
        echo.music.iad1tya.utils.rememberPreference(
          echo.music.iad1tya.constants.IsNothingThemeKey,
          defaultValue = false,
        )
      val systemDark = isSystemInDarkTheme()
      val darkTheme =
        when (darkMode) {
          echo.music.iad1tya.ui.screens.settings.DarkMode.ON -> true
          echo.music.iad1tya.ui.screens.settings.DarkMode.OFF -> false
          echo.music.iad1tya.ui.screens.settings.DarkMode.AUTO -> systemDark
        }
      androidx.compose.runtime.LaunchedEffect(darkTheme) {
        enableEdgeToEdge(
          statusBarStyle =
            if (darkTheme) androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
          navigationBarStyle =
            if (darkTheme) androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
      }
      echomusicTheme(
        darkTheme = darkTheme,
        pureBlack = pureBlack,
        isNothingTheme = isNothingTheme,
      ) {
        CrashScreen(
          crashLog = crashLog,
          persistedCrashJson = persistedCrashJson,
          onClose = { finishAffinity() },
          onShare = { shareCrashLog(crashLog) },
          onCopy = { copyToClipboard(crashLog) },
          onAutoSend = {
            if (!persistedCrashJson.isNullOrBlank()) {
              val fp = runCatching { JSONObject(persistedCrashJson).optString("fingerprint") }.getOrDefault("crash")
              val res = DiagnosticReportClient.maybeSendAutoRaw(this, persistedCrashJson, fp, isFatal = true)
              if (res is DiagnosticReportResult.Sent) {
                DiagnosticStore.clearLastCrashJson(this)
              }
              res
            } else {
              null
            }
          },
          onSendReport = { userNote ->
            val cleanNote = userNote.trim().takeIf { it.isNotEmpty() }?.let { SecretRedactor.redact(it).take(280) }
            val (jsonStr, fp) =
              if (!persistedCrashJson.isNullOrBlank()) {
                val obj = runCatching { JSONObject(persistedCrashJson) }.getOrNull()
                if (obj != null) {
                  if (cleanNote != null) obj.put("userNote", cleanNote)
                  obj.toString() to obj.optString("fingerprint", "crash")
                } else {
                  val built =
                    DebugReportBuilder.buildStructuredPayload(
                      context = this,
                      kind = DiagnosticKind.CRASH,
                      severity = DiagnosticSeverity.FATAL,
                      category = DiagnosticCategory.CRASH,
                      userNote = cleanNote,
                    )
                  built.jsonString to built.fingerprint
                }
              } else {
                val built =
                  DebugReportBuilder.buildStructuredPayload(
                    context = this,
                    kind = DiagnosticKind.CRASH,
                    severity = DiagnosticSeverity.FATAL,
                    category = DiagnosticCategory.CRASH,
                    userNote = cleanNote,
                  )
                built.jsonString to built.fingerprint
              }
            val res = DiagnosticReportClient.sendNow(this, jsonStr, fp, ignoreDedup = true)
            if (res is DiagnosticReportResult.Sent) {
              DiagnosticStore.clearLastCrashJson(this)
            }
            res
          },
        )
      }
    }
  }

  private fun showCrashFeedback(message: String) {
    runOnUiThread {
      android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show()
    }
  }

  private fun copyToClipboard(crashLog: String) {
    val cm =
      getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as android.content.ClipboardManager
    val clip = android.content.ClipData.newPlainText("CrashLog", crashLog)
    cm.setPrimaryClip(clip)
    showCrashFeedback(getString(R.string.copied_to_clipboard))
  }

  private fun shareCrashLog(crashLog: String) {
    try {
      cacheDir
        .listFiles { f -> f.isFile && f.name.startsWith("cadence_music_crash_") && f.name.endsWith(".txt") }
        ?.sortedByDescending { it.lastModified() }
        ?.drop(2)
        ?.forEach { it.delete() }

      val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
      val fileName = "cadence_music_crash_$timestamp.txt"
      val crashFile = File(cacheDir, fileName)
      crashFile.writeText(crashLog)

      val uri = FileProvider.getUriForFile(this, "${packageName}.FileProvider", crashFile)

      val shareIntent =
        Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, getString(R.string.crash_report_subject))
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

      startActivity(Intent.createChooser(shareIntent, getString(R.string.crash_share_title)))
    } catch (e: Exception) {
      try {
        val shareIntent =
          Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, crashLog.take(60_000))
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.crash_report_subject))
          }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.crash_share_title)))
      } catch (_: android.content.ActivityNotFoundException) {
        copyToClipboard(crashLog)
      } catch (_: Exception) {
        copyToClipboard(crashLog)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrashScreen(
  crashLog: String,
  persistedCrashJson: String? = null,
  onClose: () -> Unit,
  onShare: () -> Unit,
  onCopy: () -> Unit,
  onAutoSend: (suspend () -> DiagnosticReportResult?)? = null,
  onSendReport: (suspend (String) -> DiagnosticReportResult)? = null,
) {
  val scope = rememberCoroutineScope()
  var userNote by remember { mutableStateOf("") }
  var isSending by remember { mutableStateOf(false) }
  var sendStatus by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(persistedCrashJson) {
    val res = onAutoSend?.invoke() ?: return@LaunchedEffect
    if (sendStatus == null) {
      sendStatus =
        when (res) {
          is DiagnosticReportResult.Sent -> "Report sent automatically — we're on it ✓"
          DiagnosticReportResult.QueuedOffline -> "Saved — will send automatically when back online"
          else -> null
        }
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.crash_title),
            style = MaterialTheme.typography.headlineSmall,
          )
        },
        actions = {
          IconButton(onClick = onCopy) {
            Icon(
              painter = painterResource(R.drawable.content_copy),
              contentDescription = stringResource(R.string.copy_logs),
            )
          }
          IconButton(onClick = onClose) {
            Icon(
              painter = painterResource(R.drawable.close),
              contentDescription = stringResource(R.string.crash_close),
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
      )
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = onShare,
        icon = { Icon(painter = painterResource(R.drawable.share), contentDescription = null) },
        text = { Text(stringResource(R.string.crash_share_logs)) },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { paddingValues ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(paddingValues)
          .imePadding()
          .padding(horizontal = 16.dp)
          .verticalScroll(rememberScrollState()),
    ) {
      Text(
        text = stringResource(R.string.crash_description),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (onSendReport != null) {
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
          value = userNote,
          onValueChange = { if (it.length <= 280) userNote = it },
          label = { Text("What were you doing? (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Button(
            enabled = !isSending,
            onClick = {
              isSending = true
              sendStatus = "Sending…"
              scope.launch {
                try {
                  val result = onSendReport(userNote)
                  sendStatus =
                    when (result) {
                      is DiagnosticReportResult.Sent -> "Sent · ID #${result.reportId}"
                      DiagnosticReportResult.QueuedOffline -> "Saved offline — will send when online"
                      is DiagnosticReportResult.RateLimited -> result.reason
                      is DiagnosticReportResult.Disabled -> result.reason
                      is DiagnosticReportResult.Failed -> result.reason
                    }
                } catch (ce: kotlinx.coroutines.CancellationException) {
                  throw ce
                } catch (e: Exception) {
                  sendStatus = "Couldn't send right now. Please try again."
                } finally {
                  isSending = false
                }
              }
            },
          ) {
            Text(if (isSending) "Sending…" else "Send to developer")
          }
        }
        sendStatus?.let { status ->
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = status,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(echo.music.iad1tya.ui.theme.CadenceTokens.radiusLg))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp),
      ) {
        Text(
          text = crashLog,
          style =
            MaterialTheme.typography.bodySmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 11.sp,
              lineHeight = 16.sp,
            ),
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
      }

      Spacer(modifier = Modifier.height(88.dp))
    }
  }
}
