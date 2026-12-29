package echo.music.iad1tya.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.data.sources.extra.ExtraAudioSources
import echo.music.iad1tya.echomusic.updater.CadenceBrandPalette
import echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig
import echo.music.iad1tya.playback.MusicService
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.utils.DebugReportBuilder
import echo.music.iad1tya.utils.DiagnosticCategory
import echo.music.iad1tya.utils.DiagnosticKind
import echo.music.iad1tya.utils.DiagnosticReportClient
import echo.music.iad1tya.utils.DiagnosticReportResult
import echo.music.iad1tya.utils.DiagnosticSeverity
import echo.music.iad1tya.utils.DiagnosticStore
import echo.music.iad1tya.utils.DiagnosticUploadWorker
import echo.music.iad1tya.utils.InnerTubeXResolver
import echo.music.iad1tya.utils.ProcessExitReporter
import echo.music.iad1tya.utils.ProcessExitSummary
import echo.music.iad1tya.utils.YTPlayerUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Hidden owner-only local diagnostics inspector unlocked by tapping the app version 7× in About.
 * Zero admin tokens or server secrets are stored in the APK.
 */
@Composable
fun DiagnosticsInspectorDialog(
  context: Context,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var busy by remember { mutableStateOf(false) }
  var statusMsg by remember { mutableStateOf<String?>(null) }
  var rateState by remember { mutableStateOf(DiagnosticStore.readRateState(context)) }
  var hasLastCrash by remember { mutableStateOf(DiagnosticStore.readLastCrashJson(context) != null) }
  var recentExits by remember { mutableStateOf<List<ProcessExitSummary>>(emptyList()) }

  LaunchedEffect(Unit) {
    withContext(Dispatchers.IO) {
      val rs = DiagnosticStore.readRateState(context)
      val crash = DiagnosticStore.readLastCrashJson(context) != null
      val exits = ProcessExitReporter.readRecentExitsSummary(context, 6)
      withContext(Dispatchers.Main) {
        rateState = rs
        hasLastCrash = crash
        recentExits = exits
      }
    }
  }

  val cfg = CadenceRemoteConfig.current
  val svc = runCatching { MusicService.currentInstance() }.getOrNull()
  val trace = svc?.activeStreamTrace?.value
  val timeFmt = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.US) }

  DefaultDialog(
    onDismiss = { if (!busy) onDismiss() },
    title = {
      Text(
        text = "Diagnostics Inspector",
        color = CadenceBrandPalette.TextPrimary,
        fontWeight = FontWeight.Bold,
      )
    },
    buttons = {
      TextButton(enabled = !busy, onClick = onDismiss) {
        Text("Close", color = CadenceBrandPalette.TextMuted)
      }
      OutlinedButton(
        enabled = !busy,
        onClick = {
          busy = true
          statusMsg = "Flushing queued reports…"
          scope.launch {
            val sent =
              withContext(Dispatchers.IO) {
                ProcessExitReporter.collectAndReport(context)
                val flushed = DiagnosticReportClient.flushPendingCrashAndQueue(context)
                val hb = DiagnosticReportClient.sendDailyHeartbeatIfDue(context)
                DiagnosticUploadWorker.enqueue(context)
                flushed to hb
              }
            rateState = withContext(Dispatchers.IO) { DiagnosticStore.readRateState(context) }
            hasLastCrash = withContext(Dispatchers.IO) { DiagnosticStore.readLastCrashJson(context) != null }
            statusMsg = "Flushed ${sent.first} report(s) · heartbeat=${if (sent.second) "sent" else "up-to-date"}"
            busy = false
          }
        },
      ) {
        Text("Force flush", color = CadenceBrandPalette.TextPrimary)
      }
      Button(
        enabled = !busy,
        colors = ButtonDefaults.buttonColors(
          containerColor = CadenceBrandPalette.Mint,
          contentColor = CadenceBrandPalette.OnMint,
        ),
        onClick = {
          busy = true
          statusMsg = "Sending test debug report…"
          scope.launch {
            val res =
              withContext(Dispatchers.IO) {
                val payload =
                  DebugReportBuilder.buildStructuredPayload(
                    context = context,
                    kind = DiagnosticKind.USER_REPORT,
                    severity = DiagnosticSeverity.WARN,
                    category = DiagnosticCategory.OTHER,
                    summaryOverride = "Inspector test ping",
                    userNote = "Sent from 7-tap Diagnostics Inspector",
                  )
                DiagnosticReportClient.sendNow(context, payload.jsonString, payload.fingerprint, ignoreDedup = true)
              }
            statusMsg =
              when (res) {
                is DiagnosticReportResult.Sent -> "Test sent · #${res.reportId}"
                DiagnosticReportResult.QueuedOffline -> "Queued offline"
                is DiagnosticReportResult.RateLimited -> res.reason
                is DiagnosticReportResult.Disabled -> res.reason
                is DiagnosticReportResult.Failed -> res.reason
              }
            rateState = withContext(Dispatchers.IO) { DiagnosticStore.readRateState(context) }
            busy = false
          }
        },
      ) {
        Text("Test report")
      }
    },
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
    ) {
      statusMsg?.let { msg ->
        Text(text = msg, color = CadenceBrandPalette.Mint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
      }

      InspectorBox(title = "Upload Queue & Budgets") {
        Text(
          text =
            "Pending offline: ${rateState.pendingPayloads.size} · Unsent crash: ${if (hasLastCrash) "YES" else "no"}\n" +
              "Sent today: ${rateState.dailySentCount}/${cfg.diagnosticsNonFatalMaxReportsPerDay} non-fatal · " +
              "${rateState.fatalDailySentCount}/${cfg.diagnosticsFatalMaxReportsPerDay} fatal\n" +
              "Heartbeat: ${if (cfg.diagnosticsHeartbeatEnabled) "ON" else "OFF"} (last=${rateState.lastHeartbeatDayKey.ifBlank { "never" }})\n" +
              "Remote cfg v${cfg.configVersion} · auto=${cfg.diagnosticsAutoUploadEnabled} · sample=${(cfg.diagnosticsSampleRate * 100).toInt()}%",
          color = CadenceBrandPalette.TextMuted,
          fontSize = 11.5.sp,
          fontFamily = FontFamily.Monospace,
        )
      }

      InspectorBox(title = "Live Stream & Cooldowns") {
        val saavnSec = runCatching { ExtraAudioSources.saavnCooldownRemainingMs() / 1000L }.getOrDefault(0L)
        val pipedSec = runCatching { YTPlayerUtils.pipedCooldownRemainingMs() / 1000L }.getOrDefault(0L)
        val qjsSec = runCatching { InnerTubeXResolver.quickJsCooldownRemainingMs() / 1000L }.getOrDefault(0L)
        val addonRlSec = (svc?.addonRateLimitRemainingMs() ?: 0L) / 1000L
        val addonStallSec = (svc?.addonStallCooldownRemainingMs() ?: 0L) / 1000L
        val chain = trace?.fallbackChain?.joinToString(" → ").orEmpty().ifBlank { "idle" }
        Text(
          text =
            "Source: ${trace?.activeSource ?: svc?.activeTrackSourceSnapshot ?: "idle"} (${trace?.cacheState ?: "?"})\n" +
              "Format: ${trace?.mimeType.orEmpty().ifBlank { "-" }} · ${trace?.bitrate ?: 0}bps · itag=${trace?.itag ?: 0}\n" +
              "Cooldowns(s): saavn=$saavnSec piped=$pipedSec qjs=$qjsSec addonRl=$addonRlSec stall=$addonStallSec\n" +
              "Chain: $chain",
          color = CadenceBrandPalette.TextMuted,
          fontSize = 11.sp,
          fontFamily = FontFamily.Monospace,
        )
      }

      InspectorBox(title = "Recent Process Exits (API 30+)") {
        if (recentExits.isEmpty()) {
          Text(
            text = "No recent exit records",
            color = CadenceBrandPalette.TextMuted,
            fontSize = 11.5.sp,
          )
        } else {
          Text(
            text =
              recentExits.joinToString("\n") { ex ->
                "${timeFmt.format(Date(ex.timestampMs))} ${ex.reasonLabel} imp=${ex.importance} ${ex.pssMb}MB${if (ex.shouldReport) " *" else ""}"
              },
            color = CadenceBrandPalette.TextMuted,
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Monospace,
          )
        }
      }
      Spacer(Modifier.height(4.dp))
    }
  }
}

@Composable
private fun InspectorBox(
  title: String,
  content: @Composable () -> Unit,
) {
  Surface(
    color = CadenceBrandPalette.ObsidianBase,
    border = BorderStroke(1.dp, CadenceBrandPalette.Hairline),
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Text(
        text = title,
        color = CadenceBrandPalette.TextPrimary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
      )
      Spacer(Modifier.height(4.dp))
      content()
    }
  }
}
