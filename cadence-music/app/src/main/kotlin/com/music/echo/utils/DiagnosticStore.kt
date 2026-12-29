package echo.music.iad1tya.utils

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure, testable core state for deduplication, daily rate limiting, and offline queuing.
 */
data class DiagnosticsRateState(
  val dayKey: String = "",
  val dailySentCount: Int = 0,
  val fatalDailySentCount: Int = 0,
  val sentFingerprints: Map<String, Long> = emptyMap(),
  val pendingPayloads: List<String> = emptyList(),
  val suppressedCounts: Map<String, Int> = emptyMap(),
  val lastHeartbeatDayKey: String = "",
  val hadCrashToday: Boolean = false,
  val hadAnrToday: Boolean = false,
  val lastCrashRetryCount: Int = 0,
  val lastCrashSavedAtMs: Long = 0L,
)

data class DiagnosticBreadcrumb(
  val ts: String,
  val level: String,
  val category: String,
  val tag: String,
  val msg: String,
  val host: String? = null,
  val httpStatus: Int? = null,
  val elapsedMs: Long? = null,
) {
  fun toJson(): JSONObject =
    JSONObject()
      .put("ts", ts)
      .put("level", level)
      .put("category", category)
      .put("tag", tag.take(40))
      .put("msg", msg.take(220))
      .apply {
        if (!host.isNullOrBlank()) put("host", host.take(80))
        if (httpStatus != null && httpStatus > 0) put("httpStatus", httpStatus)
        if (elapsedMs != null && elapsedMs >= 0L) put("elapsedMs", elapsedMs)
      }

  fun toLogLine(): String =
    buildString {
      append("[$ts] $tag/$level ($category): $msg")
      if (!host.isNullOrBlank()) append(" host=$host")
      if (httpStatus != null && httpStatus > 0) append(" http=$httpStatus")
      if (elapsedMs != null && elapsedMs >= 0L) append(" ${elapsedMs}ms")
    }
}

/**
 * Cross-process-safe atomic storage under `filesDir/diagnostics/` (survives `cacheDir` clears
 * and bridges the main process -> `:crash` process boundary).
 */
object DiagnosticStore {
  const val DIR_NAME = "diagnostics"
  const val BREADCRUMBS_FILE = "breadcrumbs.log"
  const val LAST_CRASH_JSON_FILE = "last_crash.json"
  const val REPORT_STATE_FILE = "report_state.json"
  const val STATE_LOCK_FILE = "state.lock"
  const val PREFS_NAME = "cadence_diagnostics"
  private const val KEY_INSTALL_ID = "install_id"
  private const val KEY_LAST_EXIT_TS = "last_processed_exit_ts"
  const val MAX_PENDING_QUEUE = 8
  const val MAX_PENDING_TOTAL_BYTES = 128 * 1024
  const val MAX_LAST_CRASH_AGE_MS = 7L * 24L * 3_600_000L
  const val MAX_LAST_CRASH_RETRIES = 6
  private const val MAX_DEDUP_ENTRIES = 100
  private const val MAX_BREADCRUMBS_PERSISTED = 150

  private val stateLock = Any()

  private inline fun <T> withCrossProcessLock(context: Context, block: () -> T): T {
    synchronized(stateLock) {
      val lockFile = File(diagnosticsDir(context), STATE_LOCK_FILE)
      var raf: java.io.RandomAccessFile? = null
      var fileLock: java.nio.channels.FileLock? = null
      try {
        raf = java.io.RandomAccessFile(lockFile, "rw")
        fileLock = runCatching { raf.channel.lock() }.getOrNull()
        return block()
      } finally {
        runCatching { fileLock?.release() }
        runCatching { raf?.close() }
      }
    }
  }

  fun getLastProcessedExitTs(context: Context): Long =
    context.applicationContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getLong(KEY_LAST_EXIT_TS, 0L)

  fun setLastProcessedExitTs(context: Context, tsMs: Long) {
    context.applicationContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putLong(KEY_LAST_EXIT_TS, tsMs)
      .apply()
  }

  fun diagnosticsDir(context: Context): File =
    File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

  fun getOrCreateInstallId(context: Context): String {
    val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val existing = sp.getString(KEY_INSTALL_ID, null)?.takeIf { it.isNotBlank() }
    if (existing != null) return existing
    val created = UUID.randomUUID().toString()
    sp.edit().putString(KEY_INSTALL_ID, created).apply()
    return created
  }

  /** Atomic write via same-directory temp file + fsync + rename (never leaves 0-byte corrupt JSON). */
  fun atomicWriteText(target: File, content: String): Boolean {
    return runCatching {
      target.parentFile?.mkdirs()
      val tmp = File(target.parentFile, "${target.name}.tmp")
      FileOutputStream(tmp).use { out ->
        out.write(content.toByteArray(Charsets.UTF_8))
        out.flush()
        runCatching { out.fd.sync() }
      }
      if (!tmp.renameTo(target)) {
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
          target.writeText(content)
          tmp.delete()
        }
      }
      true
    }.getOrDefault(false)
  }

  fun persistBreadcrumbs(context: Context, items: List<DiagnosticBreadcrumb>) {
    val dir = diagnosticsDir(context)
    val bounded = items.takeLast(MAX_BREADCRUMBS_PERSISTED)
    val arr = JSONArray()
    bounded.forEach { arr.put(it.toJson()) }
    atomicWriteText(File(dir, BREADCRUMBS_FILE), arr.toString())
  }

  fun readBreadcrumbs(context: Context, limit: Int = 50): List<DiagnosticBreadcrumb> =
    readBreadcrumbsFromFile(File(diagnosticsDir(context), BREADCRUMBS_FILE), limit)

  internal fun readBreadcrumbsFromFile(file: File, limit: Int = 50): List<DiagnosticBreadcrumb> {
    if (!file.exists() || !file.isFile || file.length() == 0L) return emptyList()
    return runCatching {
      val arr = JSONArray(file.readText())
      val start = (arr.length() - limit).coerceAtLeast(0)
      buildList {
        for (i in start until arr.length()) {
          val o = arr.optJSONObject(i) ?: continue
          add(
            DiagnosticBreadcrumb(
              ts = o.optString("ts", "00:00:00"),
              level = o.optString("level", "W"),
              category = o.optString("category", "OTHER"),
              tag = o.optString("tag", "Cadence"),
              msg = SecretRedactor.redact(o.optString("msg", "")).take(220),
              host = o.optString("host").takeIf { it.isNotBlank() },
              httpStatus = o.optInt("httpStatus", 0).takeIf { it > 0 },
              elapsedMs = if (o.has("elapsedMs")) o.optLong("elapsedMs", -1L).takeIf { it >= 0L } else null,
            ),
          )
        }
      }
    }.getOrElse {
      runCatching { file.delete() }
      emptyList()
    }
  }

  fun persistLastCrashJson(context: Context, payloadJson: String) {
    withCrossProcessLock(context) {
      atomicWriteText(File(diagnosticsDir(context), LAST_CRASH_JSON_FILE), payloadJson)
      val file = File(diagnosticsDir(context), REPORT_STATE_FILE)
      val now = System.currentTimeMillis()
      val cur = readRateStateFromFile(file)
      val today = utcDayKey(now)
      writeRateStateToFile(
        file,
        cur.copy(
          dayKey = today,
          dailySentCount = if (cur.dayKey == today) cur.dailySentCount else 0,
          fatalDailySentCount = if (cur.dayKey == today) cur.fatalDailySentCount else 0,
          hadCrashToday = true,
          lastCrashRetryCount = 0,
          lastCrashSavedAtMs = now,
        ),
      )
    }
  }

  fun readLastCrashJson(context: Context): String? =
    withCrossProcessLock(context) {
      runCatching {
        val f = File(diagnosticsDir(context), LAST_CRASH_JSON_FILE)
        if (f.exists() && f.isFile && f.length() > 0L) f.readText() else null
      }.getOrNull()
    }

  fun clearLastCrashJson(context: Context) {
    withCrossProcessLock(context) {
      runCatching { File(diagnosticsDir(context), LAST_CRASH_JSON_FILE).delete() }
      val file = File(diagnosticsDir(context), REPORT_STATE_FILE)
      val cur = readRateStateFromFile(file)
      if (cur.lastCrashRetryCount != 0 || cur.lastCrashSavedAtMs != 0L) {
        writeRateStateToFile(file, cur.copy(lastCrashRetryCount = 0, lastCrashSavedAtMs = 0L))
      }
    }
  }

  fun markLastCrashRetry(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean =
    withCrossProcessLock(context) {
      val file = File(diagnosticsDir(context), REPORT_STATE_FILE)
      val cur = readRateStateFromFile(file)
      val nextRetries = cur.lastCrashRetryCount + 1
      val ageMs = if (cur.lastCrashSavedAtMs > 0L) nowMs - cur.lastCrashSavedAtMs else 0L
      if (nextRetries > MAX_LAST_CRASH_RETRIES || ageMs > MAX_LAST_CRASH_AGE_MS) {
        runCatching { File(diagnosticsDir(context), LAST_CRASH_JSON_FILE).delete() }
        writeRateStateToFile(file, cur.copy(lastCrashRetryCount = 0, lastCrashSavedAtMs = 0L))
        false
      } else {
        writeRateStateToFile(file, cur.copy(lastCrashRetryCount = nextRetries))
        true
      }
    }

  fun utcDayKey(epochMs: Long = System.currentTimeMillis()): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
      timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Date(epochMs))
  }

  internal fun readRateStateFromFile(file: File): DiagnosticsRateState {
    if (!file.exists() || !file.isFile || file.length() == 0L) return DiagnosticsRateState()
    return runCatching {
      val o = JSONObject(file.readText())
      val fpObj = o.optJSONObject("sentFingerprints")
      val fps =
        if (fpObj != null) {
          buildMap {
            val keys = fpObj.keys()
            while (keys.hasNext()) {
              val k = keys.next()
              put(k, fpObj.optLong(k, 0L))
            }
          }
        } else {
          emptyMap()
        }
      val qArr = o.optJSONArray("pendingPayloads")
      val queue =
        if (qArr != null) {
          buildList {
            for (i in 0 until qArr.length()) {
              val item = qArr.optString(i)
              if (item.isNotBlank()) add(item)
            }
          }
        } else {
          emptyList()
        }
      val supObj = o.optJSONObject("suppressedCounts")
      val suppressed =
        if (supObj != null) {
          buildMap {
            val keys = supObj.keys()
            while (keys.hasNext()) {
              val k = keys.next()
              val c = supObj.optInt(k, 0)
              if (c > 0) put(k, c)
            }
          }
        } else {
          emptyMap()
        }
      DiagnosticsRateState(
        dayKey = o.optString("dayKey", ""),
        dailySentCount = o.optInt("dailySentCount", 0).coerceAtLeast(0),
        fatalDailySentCount = o.optInt("fatalDailySentCount", 0).coerceAtLeast(0),
        sentFingerprints = fps,
        pendingPayloads = queue,
        suppressedCounts = suppressed,
        lastHeartbeatDayKey = o.optString("lastHeartbeatDayKey", ""),
        hadCrashToday = o.optBoolean("hadCrashToday", false),
        hadAnrToday = o.optBoolean("hadAnrToday", false),
        lastCrashRetryCount = o.optInt("lastCrashRetryCount", 0).coerceAtLeast(0),
        lastCrashSavedAtMs = o.optLong("lastCrashSavedAtMs", 0L).coerceAtLeast(0L),
      )
    }.getOrElse {
      runCatching { file.delete() }
      DiagnosticsRateState()
    }
  }

  internal fun writeRateStateToFile(file: File, state: DiagnosticsRateState) {
    val fpObj = JSONObject()
    state.sentFingerprints.forEach { (k, v) -> fpObj.put(k, v) }
    val qArr = JSONArray()
    state.pendingPayloads.forEach { qArr.put(it) }
    val supObj = JSONObject()
    state.suppressedCounts.forEach { (k, v) -> if (v > 0) supObj.put(k, v) }
    val root =
      JSONObject()
        .put("dayKey", state.dayKey)
        .put("dailySentCount", state.dailySentCount)
        .put("fatalDailySentCount", state.fatalDailySentCount)
        .put("sentFingerprints", fpObj)
        .put("pendingPayloads", qArr)
        .put("suppressedCounts", supObj)
        .put("lastHeartbeatDayKey", state.lastHeartbeatDayKey)
        .put("hadCrashToday", state.hadCrashToday)
        .put("hadAnrToday", state.hadAnrToday)
        .put("lastCrashRetryCount", state.lastCrashRetryCount)
        .put("lastCrashSavedAtMs", state.lastCrashSavedAtMs)
    atomicWriteText(file, root.toString())
  }

  /**
   * Checks client-side dedup (1x per bug per window) and daily send cap.
   * Pure function for easy deterministic unit testing.
   */
  internal fun canSend(
    state: DiagnosticsRateState,
    fingerprint: String,
    nowMs: Long,
    dedupWindowHours: Int,
    maxReportsPerDay: Int,
    isFatal: Boolean = false,
  ): Pair<Boolean, String?> {
    val today = utcDayKey(nowMs)
    if (isFatal) {
      val fatalToday = if (state.dayKey == today) state.fatalDailySentCount else 0
      if (fatalToday >= maxReportsPerDay) {
        return false to "Daily crash report limit reached ($maxReportsPerDay/day)"
      }
      val lastSent = state.sentFingerprints[fingerprint]
      val fatalWindowMs = minOf(dedupWindowHours, 6).coerceAtLeast(1) * 3_600_000L
      if (lastSent != null && nowMs >= lastSent && (nowMs - lastSent) < fatalWindowMs) {
        return false to "Already sent this crash recently"
      }
      return true to null
    }
    val sentToday = if (state.dayKey == today) state.dailySentCount else 0
    if (sentToday >= maxReportsPerDay) {
      return false to "Daily report limit reached ($maxReportsPerDay/day)"
    }
    val lastSent = state.sentFingerprints[fingerprint]
    val windowMs = dedupWindowHours.coerceAtLeast(1) * 3_600_000L
    if (lastSent != null && nowMs >= lastSent && (nowMs - lastSent) < windowMs) {
      return false to "Already sent this issue recently"
    }
    return true to null
  }

  internal fun recordSentState(
    state: DiagnosticsRateState,
    fingerprint: String,
    nowMs: Long,
    isFatal: Boolean = false,
  ): DiagnosticsRateState {
    val today = utcDayKey(nowMs)
    val sameDay = state.dayKey == today
    val newNonFatal = if (isFatal) (if (sameDay) state.dailySentCount else 0) else (if (sameDay) state.dailySentCount + 1 else 1)
    val newFatal = if (isFatal) (if (sameDay) state.fatalDailySentCount + 1 else 1) else (if (sameDay) state.fatalDailySentCount else 0)
    val merged =
      (state.sentFingerprints + (fingerprint to nowMs))
        .entries
        .sortedByDescending { it.value }
        .take(MAX_DEDUP_ENTRIES)
        .associate { it.key to it.value }
    return state.copy(
      dayKey = today,
      dailySentCount = newNonFatal,
      fatalDailySentCount = newFatal,
      sentFingerprints = merged,
      suppressedCounts = state.suppressedCounts - fingerprint,
    )
  }

  fun incrementSuppressedCount(context: Context, fingerprint: String) {
    updateRateState(context) { cur ->
      val prev = cur.suppressedCounts[fingerprint] ?: 0
      val nextMap =
        (cur.suppressedCounts + (fingerprint to (prev + 1).coerceAtMost(9_999)))
          .entries
          .sortedByDescending { it.value }
          .take(MAX_DEDUP_ENTRIES)
          .associate { it.key to it.value }
      cur.copy(suppressedCounts = nextMap)
    }
  }

  fun getSuppressedCount(context: Context, fingerprint: String): Int =
    readRateState(context).suppressedCounts[fingerprint] ?: 0

  fun markAnrToday(context: Context, nowMs: Long = System.currentTimeMillis()) {
    val today = utcDayKey(nowMs)
    updateRateState(context) { cur ->
      cur.copy(
        dayKey = today,
        dailySentCount = if (cur.dayKey == today) cur.dailySentCount else 0,
        fatalDailySentCount = if (cur.dayKey == today) cur.fatalDailySentCount else 0,
        hadAnrToday = true,
      )
    }
  }

  internal fun enqueuePendingState(
    state: DiagnosticsRateState,
    payloadJson: String,
    fingerprint: String,
  ): DiagnosticsRateState {
    val deduped =
      state.pendingPayloads.filterNot {
        runCatching { JSONObject(it).optString("fingerprint") == fingerprint }.getOrDefault(false)
      }
    val next = (deduped + payloadJson).takeLast(MAX_PENDING_QUEUE).toMutableList()
    while (next.size > 1 && next.sumOf { it.toByteArray(Charsets.UTF_8).size } > MAX_PENDING_TOTAL_BYTES) {
      next.removeAt(0)
    }
    return state.copy(pendingPayloads = next)
  }

  fun readRateState(context: Context): DiagnosticsRateState =
    withCrossProcessLock(context) {
      readRateStateFromFile(File(diagnosticsDir(context), REPORT_STATE_FILE))
    }

  fun updateRateState(
    context: Context,
    transform: (DiagnosticsRateState) -> DiagnosticsRateState,
  ): DiagnosticsRateState =
    withCrossProcessLock(context) {
      val file = File(diagnosticsDir(context), REPORT_STATE_FILE)
      val updated = transform(readRateStateFromFile(file))
      writeRateStateToFile(file, updated)
      updated
    }

  fun pendingQueueCount(context: Context): Int = readRateState(context).pendingPayloads.size

  fun clearPendingQueue(context: Context) {
    updateRateState(context) { it.copy(pendingPayloads = emptyList()) }
  }
}
