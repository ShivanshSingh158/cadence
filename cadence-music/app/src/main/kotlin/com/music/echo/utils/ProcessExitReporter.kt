package echo.music.iad1tya.utils

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.BufferedReader
import java.io.InputStreamReader
import org.json.JSONObject

data class ProcessExitSummary(
  val timestampMs: Long,
  val reasonCode: Int,
  val reasonLabel: String,
  val importance: Int,
  val pssMb: Long,
  val description: String,
  val shouldReport: Boolean,
)

/**
 * Android 11+ (API 30+) historical process-exit collector.
 * Captures ANRs, native crashes, foreground OOM/LMK kills, excessive resource kills,
 * and initialization failures that never hit `Thread.UncaughtExceptionHandler`.
 */
object ProcessExitReporter {
  private const val MAX_TRACE_BYTES = 10 * 1024

  internal fun shouldReportExit(
    reason: Int,
    importance: Int,
  ): Boolean {
    return when (reason) {
      ApplicationExitInfo.REASON_ANR,
      ApplicationExitInfo.REASON_CRASH_NATIVE,
      ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
      ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE,
      -> true
      ApplicationExitInfo.REASON_LOW_MEMORY ->
        importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE
      else -> false
    }
  }

  internal fun reasonLabel(reason: Int): String =
    when (reason) {
      ApplicationExitInfo.REASON_ANR -> "ANR"
      ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE_CRASH"
      ApplicationExitInfo.REASON_CRASH -> "CRASH"
      ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
      ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE"
      ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE"
      ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_STOP"
      ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
      ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
      else -> "OTHER_$reason"
    }

  fun readRecentExitsSummary(context: Context, maxItems: Int = 8): List<ProcessExitSummary> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
    return runCatching {
      val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return emptyList()
      am.getHistoricalProcessExitReasons(context.packageName, 0, maxItems)
        .filter { !it.processName.endsWith(":crash") }
        .map { info ->
          ProcessExitSummary(
            timestampMs = info.timestamp,
            reasonCode = info.reason,
            reasonLabel = reasonLabel(info.reason),
            importance = info.importance,
            pssMb = info.pss / 1024L,
            description = SecretRedactor.redact(info.description.orEmpty()).take(180),
            shouldReport = shouldReportExit(info.reason, info.importance),
          )
        }
    }.getOrDefault(emptyList())
  }

  suspend fun collectAndReport(context: Context): Int {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0
    val appContext = context.applicationContext
    val lastSeenTs = DiagnosticStore.getLastProcessedExitTs(appContext)
    var maxSeenTs = lastSeenTs
    var queued = 0

    runCatching {
      val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0
      val reasons =
        am.getHistoricalProcessExitReasons(appContext.packageName, 0, 10)
          .filter { !it.processName.endsWith(":crash") && it.timestamp > lastSeenTs }
          .sortedBy { it.timestamp }

      // On first run after install/update, baseline older exits without spamming historic kills
      if (lastSeenTs == 0L && reasons.isNotEmpty()) {
        val cutoff = System.currentTimeMillis() - 12L * 3_600_000L
        val baselineTs = reasons.last().timestamp
        DiagnosticStore.setLastProcessedExitTs(appContext, baselineTs)
        val recent = reasons.filter { it.timestamp >= cutoff && shouldReportExit(it.reason, it.importance) }
        if (recent.isEmpty()) return 0
        for (info in recent.takeLast(2)) {
          if (reportSingleExit(appContext, info)) queued++
        }
        return queued
      }

      for (info in reasons) {
        if (info.timestamp > maxSeenTs) maxSeenTs = info.timestamp
        if (shouldReportExit(info.reason, info.importance)) {
          if (reportSingleExit(appContext, info)) queued++
        }
      }
      if (maxSeenTs > lastSeenTs) {
        DiagnosticStore.setLastProcessedExitTs(appContext, maxSeenTs)
      }
    }
    return queued
  }

  private suspend fun reportSingleExit(context: Context, info: ApplicationExitInfo): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    val label = reasonLabel(info.reason)
    val kind =
      when (info.reason) {
        ApplicationExitInfo.REASON_ANR -> DiagnosticKind.ANR
        ApplicationExitInfo.REASON_CRASH_NATIVE -> DiagnosticKind.NATIVE_CRASH
        else -> DiagnosticKind.OS_KILL
      }
    val severity =
      if (info.reason == ApplicationExitInfo.REASON_ANR || info.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
        DiagnosticSeverity.FATAL
      } else {
        DiagnosticSeverity.ERROR
      }
    if (info.reason == ApplicationExitInfo.REASON_ANR) {
      DiagnosticStore.markAnrToday(context)
    }

    val traceSnippet =
      runCatching {
        info.traceInputStream?.use { stream ->
          BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { br ->
            val buf = CharArray(MAX_TRACE_BYTES)
            val read = br.read(buf)
            if (read > 0) SecretRedactor.redact(String(buf, 0, read)).take(3_500) else ""
          }
        }.orEmpty()
      }.getOrDefault("")

    val exitObj =
      JSONObject()
        .put("reason", label)
        .put("importance", info.importance)
        .put("pssMb", info.pss / 1024L)
        .put("rssMb", info.rss / 1024L)
        .put("description", SecretRedactor.redact(info.description.orEmpty()).take(200))
        .put("processName", info.processName.take(64))
        .apply {
          if (traceSnippet.isNotBlank()) put("traceSnippet", traceSnippet)
        }

    val payload =
      DebugReportBuilder.buildStructuredPayload(
        context = context,
        kind = kind,
        severity = severity,
        category = DiagnosticCategory.OS_LIFECYCLE,
        exitInfo = exitObj,
        summaryOverride = "$label (importance=${info.importance}, pss=${info.pss / 1024L}MB): ${info.description.orEmpty().take(120)}",
      )
    val result = DiagnosticReportClient.maybeSendAuto(context, payload)
    if (result == DiagnosticReportResult.QueuedOffline) {
      DiagnosticUploadWorker.enqueue(context)
    }
    return result is DiagnosticReportResult.Sent || result == DiagnosticReportResult.QueuedOffline
  }
}
