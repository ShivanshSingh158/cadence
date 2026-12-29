package echo.music.iad1tya.utils

import android.content.Context
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Central background reporter wired to `CrashUtils.exceptionReporter` (all 112 `reportException()`
 * sites across the app) plus suppressed OS/network anomaly hooks.
 *
 * Guardrails:
 * - Never reports `CancellationException` (direct or wrapped in cause chain).
 * - Deduplicates repeated silent errors per fingerprint for 24h in RAM + disk state,
 *   tracking `suppressedCount` so bursts are visible without flooding Admin Studio.
 * - Rolling 5-minute counter turns repeated background socket drops (on validated internet)
 *   or `ForegroundServiceStartNotAllowedException` into 1 clean `SILENT_ANOMALY` report.
 */
object SilentFailureReporter {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val ramLastReportedMs = ConcurrentHashMap<String, Long>()
  private val socketFailureWindowStartMs = AtomicLong(0L)
  private val socketFailureCount = java.util.concurrent.atomic.AtomicInteger(0)
  private val lastFgsReportMs = AtomicLong(0L)

  private const val DEDUP_WINDOW_MS = 24L * 3_600_000L
  private const val SOCKET_WINDOW_MS = 5L * 60_000L
  private const val SOCKET_SPIKE_THRESHOLD = 5
  private const val FGS_COOLDOWN_MS = 6L * 3_600_000L

  fun isCancellation(throwable: Throwable): Boolean {
    val visited = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Throwable, Boolean>())
    var cur: Throwable? = throwable
    while (cur != null && visited.add(cur)) {
      if (cur is CancellationException) return true
      cur = cur.cause
    }
    return false
  }

  fun reportNonFatal(
    context: Context,
    throwable: Throwable,
    category: DiagnosticCategory = DiagnosticErrorLog.classifyThrowable(throwable, throwable.message.orEmpty()),
    kind: DiagnosticKind = DiagnosticKind.NON_FATAL,
    severity: DiagnosticSeverity = DiagnosticSeverity.ERROR,
    summary: String? = null,
  ) {
    if (isCancellation(throwable)) return
    val appContext = context.applicationContext
    val errClass = throwable.javaClass.simpleName.ifBlank { "Exception" }
    val primaryFrame =
      throwable.stackTrace
        .firstOrNull {
          it.className.startsWith("echo.music.") || it.className.startsWith("com.music.")
        }
        ?.let { "${it.className.substringAfterLast('.')}.${it.methodName}" }
        ?: throwable.stackTrace.firstOrNull()?.let { "${it.className.substringAfterLast('.')}.${it.methodName}" }
        ?: kind.name
    val fp = DebugReportBuilder.computeFingerprint(category, errClass, primaryFrame)

    val now = System.currentTimeMillis()
    val lastRam = ramLastReportedMs[fp] ?: 0L
    if (lastRam > 0L && now >= lastRam && (now - lastRam) < DEDUP_WINDOW_MS) {
      DiagnosticStore.incrementSuppressedCount(appContext, fp)
      return
    }
    // Reserve slot immediately to coalesce simultaneous threads
    if (ramLastReportedMs.size > 120) ramLastReportedMs.clear()
    ramLastReportedMs[fp] = now

    scope.launch {
      runCatching {
        DiagnosticErrorLog.recordEvent(
          tag = "SilentError",
          summary = summary ?: "${errClass}: ${throwable.message?.take(120).orEmpty()}",
          level = "E",
          category = category,
          throwable = throwable,
        )
        DiagnosticErrorLog.flushBreadcrumbs(appContext)
        val suppressed = DiagnosticStore.getSuppressedCount(appContext, fp)
        val payload =
          DebugReportBuilder.buildStructuredPayload(
            context = appContext,
            kind = kind,
            severity = severity,
            category = category,
            throwable = throwable,
            summaryOverride = summary,
            suppressedCount = suppressed,
          )
        val res = DiagnosticReportClient.maybeSendAuto(appContext, payload)
        if (res == DiagnosticReportResult.QueuedOffline) {
          DiagnosticUploadWorker.enqueue(appContext)
        }
      }
    }
  }

  /**
   * Tracks suppressed background socket/DNS/timeout exceptions from [CrashHandler].
   * Emits 1 `SILENT_ANOMALY` report if >= 5 drops happen within 5 minutes while online.
   */
  fun onSuppressedNetworkFailure(context: Context, threadName: String, throwable: Throwable) {
    val now = System.currentTimeMillis()
    val winStart = socketFailureWindowStartMs.get()
    val expired = winStart == 0L || now < winStart || (now - winStart) > SOCKET_WINDOW_MS
    val count =
      if (expired && socketFailureWindowStartMs.compareAndSet(winStart, now)) {
        socketFailureCount.set(1)
        1
      } else {
        socketFailureCount.incrementAndGet()
      }

    if (count == SOCKET_SPIKE_THRESHOLD) {
      val offline = runCatching { OfflineModeController.isEffectivelyOffline.value }.getOrDefault(false)
      if (offline) return
      reportNonFatal(
        context = context,
        throwable = throwable,
        category = DiagnosticCategory.NETWORK,
        kind = DiagnosticKind.SILENT_ANOMALY,
        severity = DiagnosticSeverity.WARN,
        summary = "Socket spike: $count dropped background requests in 5m (thread=$threadName)",
      )
    }
  }

  /**
   * Tracks `ForegroundServiceStartNotAllowedException` suppressed inside `App.startForegroundService`.
   */
  fun onForegroundServiceBlocked(context: Context, action: String?, throwable: Throwable) {
    val now = System.currentTimeMillis()
    val prev = lastFgsReportMs.get()
    if (prev > 0L && now >= prev && (now - prev) < FGS_COOLDOWN_MS) return
    if (!lastFgsReportMs.compareAndSet(prev, now)) return
    reportNonFatal(
      context = context,
      throwable = throwable,
      category = DiagnosticCategory.OS_LIFECYCLE,
      kind = DiagnosticKind.SILENT_ANOMALY,
      severity = DiagnosticSeverity.ERROR,
      summary = "ForegroundServiceStartNotAllowed (action=${action.orEmpty().take(60)})",
    )
  }
}
