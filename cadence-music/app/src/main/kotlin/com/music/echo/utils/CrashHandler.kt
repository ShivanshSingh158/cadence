package echo.music.iad1tya.utils

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.StatFs
import com.music.innertube.YouTube
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.ui.screens.CrashActivity
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess
import timber.log.Timber

class CrashHandler private constructor(private val applicationContext: Context) :
  Thread.UncaughtExceptionHandler {

  private val defaultHandler: Thread.UncaughtExceptionHandler? =
    Thread.getDefaultUncaughtExceptionHandler()
  private val handlingCrash = AtomicBoolean(false)

  override fun uncaughtException(thread: Thread, throwable: Throwable) {
    if (thread != android.os.Looper.getMainLooper().thread && isTransientNetworkFailure(throwable)) {
      // A connection dropped mid-request on a background thread (e.g. Wi-Fi/data switch).
      // TLS/SSLException is intentionally NOT suppressed because cert/clock failures need triage.
      Timber.w(throwable, "Suppressed uncaught network failure on thread ${thread.name}")
      DiagnosticErrorLog.record(
        "CrashHandler",
        "Suppressed network failure on ${thread.name}",
        throwable,
      )
      runCatching {
        SilentFailureReporter.onSuppressedNetworkFailure(applicationContext, thread.name, throwable)
      }
      return
    }

    if (!handlingCrash.compareAndSet(false, true)) {
      defaultHandler?.uncaughtException(thread, throwable)
      return
    }

    try {
      DiagnosticErrorLog.recordEvent(
        tag = "CrashHandler",
        summary = "Fatal crash on ${thread.name}",
        level = "E",
        category = DiagnosticCategory.CRASH,
        throwable = throwable,
      )
      if (throwable !is OutOfMemoryError) {
        runCatching { DiagnosticErrorLog.flushBreadcrumbs(applicationContext) }
        runCatching {
          val structured =
            DebugReportBuilder.buildStructuredPayload(
              context = applicationContext,
              kind = DiagnosticKind.CRASH,
              severity = DiagnosticSeverity.FATAL,
              category = DiagnosticCategory.CRASH,
              throwable = throwable,
            )
          DiagnosticStore.persistLastCrashJson(applicationContext, structured.jsonString)
        }
      }
      val crashLog = buildCrashLog(applicationContext, thread.name, throwable)
      persistCrashReport(applicationContext, crashLog)
      runCatching { Timber.e(throwable, "App crashed") }

      val intent =
        Intent(applicationContext, CrashActivity::class.java).apply {
          // Pass only a bounded snippet over Binder to avoid TransactionTooLargeException.
          putExtra(EXTRA_CRASH_LOG, crashLog.take(MAX_INTENT_CHARS))
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
      applicationContext.startActivity(intent)

      android.os.Process.killProcess(android.os.Process.myPid())
      exitProcess(1)
    } catch (e: Throwable) {
      runCatching { Timber.e(e, "Error handling crash") }
      defaultHandler?.uncaughtException(thread, throwable)
    }
  }

  companion object {
    const val EXTRA_CRASH_LOG = "crash_log"
    const val DIAGNOSTICS_DIR = "diagnostics"
    const val LAST_CRASH_FILE = "last_crash.txt"
    private const val MAX_REPORT_CHARS = 60_000
    private const val MAX_INTENT_CHARS = 16_000
    private const val MAX_PERSISTED_CRASH_FILES = 3

    /**
     * True if [throwable] or one of its causes is a dropped socket / DNS / timeout error.
     * Deliberately excludes [javax.net.ssl.SSLException] so TLS errors remain visible.
     */
    internal fun isTransientNetworkFailure(throwable: Throwable): Boolean {
      val visited = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Throwable, Boolean>())
      var current: Throwable? = throwable
      while (current != null && visited.add(current)) {
        if (
          current is java.net.SocketException ||
            current is java.net.SocketTimeoutException ||
            current is java.net.UnknownHostException
        ) {
          return true
        }
        current = current.cause
      }
      return false
    }

    fun install(context: Context) {
      val handler = CrashHandler(context.applicationContext)
      Thread.setDefaultUncaughtExceptionHandler(handler)
      Timber.d("CrashHandler installed")
    }

    internal fun buildCrashLog(
      context: Context,
      threadName: String,
      throwable: Throwable,
    ): String {
      val rawStack =
        StringWriter().apply { throwable.printStackTrace(PrintWriter(this)) }.toString()
      val redactedStack = SecretRedactor.redact(rawStack).take(32_000)
      val causeSummary = SecretRedactor.formatThrowableSummary(throwable, maxFrames = 5, maxMsgLen = 200)
      val env = collectEnvironmentSnapshot(context)
      val breadcrumbs = DiagnosticErrorLog.snapshotNewestFirst().take(60)
      val ts =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
          .apply { timeZone = TimeZone.getTimeZone("UTC") }
          .format(Date())

      return buildString {
        appendLine("Cadence Music Crash Report")
        appendLine("=".repeat(50))
        appendLine("Timestamp: $ts")
        appendLine("Thread: $threadName")
        appendLine("App: ${BuildConfig.VERSION_NAME} (code=${BuildConfig.VERSION_CODE}, type=${BuildConfig.BUILD_TYPE}, arch=${BuildConfig.ARCHITECTURE})")
        appendLine("Device: ${Build.MANUFACTURER} / ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
        appendLine(env)
        appendLine("Summary: $causeSummary")
        appendLine()
        appendLine("=".repeat(50))
        appendLine("Stacktrace (redacted):")
        appendLine("=".repeat(50))
        appendLine(redactedStack)
        if (breadcrumbs.isNotEmpty()) {
          appendLine()
          appendLine("=".repeat(50))
          appendLine("Recent Breadcrumbs (newest first, redacted):")
          appendLine("=".repeat(50))
          breadcrumbs.forEach { appendLine(it) }
        }
      }.take(MAX_REPORT_CHARS)
    }

    private fun collectEnvironmentSnapshot(context: Context): String {
      val rt = Runtime.getRuntime()
      val heapUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
      val heapMaxMb = rt.maxMemory() / (1024 * 1024)
      val ramLine =
        runCatching {
          val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
          val info = ActivityManager.MemoryInfo()
          am?.getMemoryInfo(info)
          "FreeRAM=${info.availMem / (1024 * 1024)}MB/${info.totalMem / (1024 * 1024)}MB lowMem=${info.lowMemory}"
        }.getOrDefault("FreeRAM=n/a")
      val diskLine =
        runCatching {
          val stat = StatFs(context.filesDir.absolutePath)
          "FreeDisk=${stat.availableBytes / (1024 * 1024)}MB"
        }.getOrDefault("FreeDisk=n/a")
      val netLine =
        runCatching {
          val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
          val active = cm?.activeNetwork
          val caps = active?.let { cm.getNetworkCapabilities(it) }
          val transport =
            when {
              caps == null -> "none"
              caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
              caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
              caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
              caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
              else -> "other"
            }
          val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
          "Net=$transport validated=$validated proxy=${YouTube.proxy != null}"
        }.getOrDefault("Net=n/a proxy=${YouTube.proxy != null}")
      val offlineLine =
        runCatching {
          val offline = OfflineModeController.state.value
          "OfflineMode=${offline.manualOfflineMode} conn=${offline.connectivity.name}"
        }.getOrDefault("OfflineMode=n/a")
      return "Heap=${heapUsedMb}MB/${heapMaxMb}MB | $ramLine | $diskLine\n$netLine | $offlineLine"
    }

    internal fun persistCrashReport(context: Context, crashLog: String) {
      runCatching {
        val dir = File(context.filesDir, DIAGNOSTICS_DIR).apply { mkdirs() }
        val tmp = File(dir, "$LAST_CRASH_FILE.tmp")
        val target = File(dir, LAST_CRASH_FILE)
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val archive = File(dir, "crash_$ts.txt")
        val bounded = crashLog.take(MAX_REPORT_CHARS)
        tmp.writeText(bounded)
        if (!tmp.renameTo(target)) {
          target.writeText(bounded)
          tmp.delete()
        }
        archive.writeText(bounded)
        dir
          .listFiles { f -> f.isFile && f.name.startsWith("crash_") && f.name.endsWith(".txt") }
          ?.sortedByDescending { it.lastModified() }
          ?.drop(MAX_PERSISTED_CRASH_FILES)
          ?.forEach { it.delete() }
      }
    }

    fun readLastCrashReport(context: Context): String? =
      runCatching {
        val f = File(File(context.filesDir, DIAGNOSTICS_DIR), LAST_CRASH_FILE)
        if (f.exists() && f.isFile && f.length() > 0L) f.readText().take(MAX_REPORT_CHARS) else null
      }.getOrNull()
  }
}
