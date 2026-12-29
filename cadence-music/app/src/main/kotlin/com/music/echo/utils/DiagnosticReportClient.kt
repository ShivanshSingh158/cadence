package echo.music.iad1tya.utils

import android.content.Context
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.constants.SHARE_ANONYMOUS_REPORTS_DEFAULT
import echo.music.iad1tya.constants.ShareAnonymousReportsKey
import echo.music.iad1tya.echomusic.updater.CadenceLinks
import echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig
import echo.music.iad1tya.net.CadenceHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

sealed interface DiagnosticReportResult {
  data class Sent(val reportId: String, val status: String) : DiagnosticReportResult
  data object QueuedOffline : DiagnosticReportResult
  data class RateLimited(val reason: String) : DiagnosticReportResult
  data class Disabled(val reason: String) : DiagnosticReportResult
  data class Failed(val reason: String) : DiagnosticReportResult
}

/**
 * Privacy-first, zero-SDK HTTP reporter for `POST https://cadenceplay.vercel.app/api/report`.
 *
 * Guardrails:
 * - Automatic background uploads are OFF by default (`SHARE_ANONYMOUS_REPORTS_DEFAULT = false`);
 *   no daily background health ping is sent. Users opt in from Settings → Content & privacy
 *   or via the one-time consent dialog.
 * - Remote kill switch & sample rate via `CadenceRemoteConfig.current`.
 * - Per-bug fingerprint dedup (default 24h) + daily cap (default 5/day).
 * - Hard 20 KB payload limit & tight 4s/4s/6s timeout (never stalls playback or UI).
 * - Both release and debug builds report automatically (tagged with `buildType`).
 */
object DiagnosticReportClient {
  private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
  private val httpClient: OkHttpClient by lazy {
    CadenceHttpClient.base
      .newBuilder()
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(4, TimeUnit.SECONDS)
      .writeTimeout(4, TimeUnit.SECONDS)
      .callTimeout(6, TimeUnit.SECONDS)
      .retryOnConnectionFailure(false)
      .build()
  }

  /**
   * Fire-and-forget helper for terminal errors (playback, download, update, backup/restore).
   * Strictly non-blocking and swallows all failures so callers are never affected.
   */
  fun autoReportEvent(
    context: Context,
    kind: DiagnosticKind,
    severity: DiagnosticSeverity = DiagnosticSeverity.ERROR,
    category: DiagnosticCategory,
    throwable: Throwable? = null,
    summary: String? = null,
  ) {
    val appContext = context.applicationContext
    backgroundScope.launch {
      runCatching {
        if (!summary.isNullOrBlank()) {
          DiagnosticErrorLog.recordEvent(
            tag = kind.name,
            summary = summary,
            level = if (severity == DiagnosticSeverity.FATAL) "E" else "W",
            category = category,
            throwable = throwable,
          )
        }
        val payload =
          DebugReportBuilder.buildStructuredPayload(
            context = appContext,
            kind = kind,
            severity = severity,
            category = category,
            throwable = throwable,
          )
        maybeSendAuto(appContext, payload)
      }
    }
  }

  /**
   * Sends an automatic background report when user hasn't opted out AND remote config allows it.
   */
  suspend fun maybeSendAuto(
    context: Context,
    payload: DiagnosticPayload,
  ): DiagnosticReportResult {
    val isFatal =
      payload.severity == DiagnosticSeverity.FATAL ||
        payload.kind == DiagnosticKind.CRASH ||
        payload.kind == DiagnosticKind.ANR ||
        payload.kind == DiagnosticKind.NATIVE_CRASH
    return maybeSendAutoRaw(context, payload.jsonString, payload.fingerprint, isFatal = isFatal)
  }

  suspend fun maybeSendAutoRaw(
    context: Context,
    payloadJson: String,
    fingerprint: String,
    isFatal: Boolean? = null,
  ): DiagnosticReportResult =
    withContext(Dispatchers.IO) {
      val cfg = CadenceRemoteConfig.current
      if (!cfg.diagnosticsEnabled || !cfg.diagnosticsAutoUploadEnabled) {
        return@withContext DiagnosticReportResult.Disabled("Diagnostics disabled remotely")
      }
      if (BuildConfig.VERSION_CODE < cfg.diagnosticsMinVersionCode) {
        return@withContext DiagnosticReportResult.Disabled("Version below min diagnostics threshold")
      }
      val resolvedFatal =
        isFatal ?: runCatching {
          val obj = JSONObject(payloadJson)
          obj.optString("severity") == "FATAL" ||
            obj.optString("kind") in setOf("CRASH", "ANR", "NATIVE_CRASH")
        }.getOrDefault(false)
      if (!resolvedFatal && cfg.diagnosticsSampleRate < 1.0 && Random.nextDouble() > cfg.diagnosticsSampleRate) {
        return@withContext DiagnosticReportResult.Disabled("Skipped by remote sample rate")
      }
      val enabled =
        runCatching {
          context.applicationContext.dataStore.data.first()[ShareAnonymousReportsKey]
            ?: SHARE_ANONYMOUS_REPORTS_DEFAULT
        }.getOrDefault(SHARE_ANONYMOUS_REPORTS_DEFAULT)
      if (!enabled) {
        return@withContext DiagnosticReportResult.Disabled("Auto-reporting is turned off")
      }
      val cap = if (resolvedFatal) cfg.diagnosticsFatalMaxReportsPerDay else cfg.diagnosticsNonFatalMaxReportsPerDay
      sendInternal(
        context = context,
        payloadJson = payloadJson,
        fingerprint = fingerprint,
        endpointUrl = CadenceLinks.API_REPORT,
        client = httpClient,
        dedupWindowHours = cfg.diagnosticsDedupWindowHours,
        maxReportsPerDay = cap,
        maxPayloadBytes = cfg.diagnosticsMaxPayloadKb * 1024,
        ignoreDedup = false,
        isFatal = resolvedFatal,
      )
    }

  /**
   * Explicit user-initiated "Send diagnostic report" action (always allowed regardless of auto toggle).
   */
  suspend fun sendNow(
    context: Context,
    payloadJson: String,
    fingerprint: String,
    ignoreDedup: Boolean = true,
  ): DiagnosticReportResult =
    withContext(Dispatchers.IO) {
      val cfg = CadenceRemoteConfig.current
      if (!cfg.diagnosticsEnabled) {
        return@withContext DiagnosticReportResult.Disabled("Reporting is temporarily paused")
      }
      sendInternal(
        context = context,
        payloadJson = payloadJson,
        fingerprint = fingerprint,
        endpointUrl = CadenceLinks.API_REPORT,
        client = httpClient,
        dedupWindowHours = cfg.diagnosticsDedupWindowHours,
        maxReportsPerDay = maxOf(cfg.diagnosticsMaxReportsPerDay, 5),
        maxPayloadBytes = cfg.diagnosticsMaxPayloadKb * 1024,
        ignoreDedup = ignoreDedup,
      )
    }

  /**
   * Flushes any unsent crash report (`last_crash.json`) saved by `CrashHandler` and any queued
   * offline error reports when the app starts or returns to foreground.
   */
  suspend fun flushPendingCrashAndQueue(context: Context): Int =
    withContext(Dispatchers.IO) {
      var sentCount = 0
      val lastCrash = DiagnosticStore.readLastCrashJson(context)
      if (!lastCrash.isNullOrBlank()) {
        val fp = runCatching { JSONObject(lastCrash).optString("fingerprint") }.getOrDefault("")
        if (fp.isBlank()) {
          DiagnosticStore.clearLastCrashJson(context)
        } else {
          when (val res = maybeSendAutoRaw(context, lastCrash, fp, isFatal = true)) {
            is DiagnosticReportResult.Sent -> {
              DiagnosticStore.clearLastCrashJson(context)
              sentCount++
            }
            is DiagnosticReportResult.Failed -> {
              // Drop only on explicit permanent schema reject (HTTP 400/413) or after max retries/age
              val isPermanentReject =
                res.reason.contains("HTTP 400") || res.reason.contains("HTTP 413") || res.reason.contains("too large")
              if (isPermanentReject) {
                DiagnosticStore.clearLastCrashJson(context)
              } else {
                DiagnosticStore.markLastCrashRetry(context)
              }
            }
            is DiagnosticReportResult.RateLimited,
            DiagnosticReportResult.QueuedOffline,
            is DiagnosticReportResult.Disabled,
            -> Unit // NEVER drop fatal crash on 429, offline, or temporary disable
          }
        }
      }
      if (DiagnosticStore.pendingQueueCount(context) > 0) {
        sentCount += flushPending(context)
      }
      sentCount
    }

  /** Flushes queued offline reports when the app returns to foreground with connectivity. */
  suspend fun flushPending(context: Context): Int =
    withContext(Dispatchers.IO) {
      val cfg = CadenceRemoteConfig.current
      if (!cfg.diagnosticsEnabled) return@withContext 0
      val state = DiagnosticStore.readRateState(context)
      if (state.pendingPayloads.isEmpty()) return@withContext 0
      val remaining = mutableListOf<String>()
      var sentCount = 0
      for (item in state.pendingPayloads) {
        val fp = runCatching { JSONObject(item).optString("fingerprint") }.getOrDefault("")
        if (fp.isBlank()) continue
        when (
          sendInternal(
            context = context,
            payloadJson = item,
            fingerprint = fp,
            endpointUrl = CadenceLinks.API_REPORT,
            client = httpClient,
            dedupWindowHours = cfg.diagnosticsDedupWindowHours,
            maxReportsPerDay = cfg.diagnosticsNonFatalMaxReportsPerDay,
            maxPayloadBytes = cfg.diagnosticsMaxPayloadKb * 1024,
            ignoreDedup = false,
            enqueueOnFailure = false,
            isFatal = runCatching {
              val obj = JSONObject(item)
              obj.optString("severity") == "FATAL" || obj.optString("kind") in setOf("CRASH", "ANR", "NATIVE_CRASH")
            }.getOrDefault(false),
          )
        ) {
          is DiagnosticReportResult.Sent -> sentCount++
          is DiagnosticReportResult.QueuedOffline,
          is DiagnosticReportResult.RateLimited,
          -> remaining.add(item)
          else -> Unit // Drop permanently on 4xx/413/invalid
        }
      }
      DiagnosticStore.updateRateState(context) { it.copy(pendingPayloads = remaining) }
      sentCount
    }

  /**
   * Disabled for open-source privacy trust: diagnostics are strictly crash/error-only (opt-in).
   * No daily background health ping heartbeat is transmitted.
   */
  suspend fun sendDailyHeartbeatIfDue(context: Context): Boolean = false

  internal fun sendInternal(
    context: Context,
    payloadJson: String,
    fingerprint: String,
    endpointUrl: String,
    client: OkHttpClient,
    dedupWindowHours: Int,
    maxReportsPerDay: Int,
    maxPayloadBytes: Int,
    ignoreDedup: Boolean,
    enqueueOnFailure: Boolean = true,
    isFatal: Boolean = false,
    nowMs: Long = System.currentTimeMillis(),
  ): DiagnosticReportResult {
    val bytes = payloadJson.toByteArray(Charsets.UTF_8)
    if (bytes.size > maxPayloadBytes) {
      return DiagnosticReportResult.Failed("Report too large (${bytes.size / 1024} KB)")
    }
    if (!ignoreDedup) {
      val state = DiagnosticStore.readRateState(context)
      val (allowed, reason) =
        DiagnosticStore.canSend(state, fingerprint, nowMs, dedupWindowHours, maxReportsPerDay, isFatal = isFatal)
      if (!allowed) {
        return DiagnosticReportResult.RateLimited(reason ?: "Skipped duplicate report")
      }
    }

    val request =
      Request.Builder()
        .url(endpointUrl)
        .header("Content-Type", "application/json; charset=utf-8")
        .header("User-Agent", "CadenceMusic/${BuildConfig.VERSION_NAME}")
        .post(payloadJson.toRequestBody(jsonMediaType))
        .build()

    return try {
      client.newCall(request).execute().use { resp ->
        val bodyStr = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
        when (resp.code) {
          in 200..299 -> {
            val obj = runCatching { JSONObject(bodyStr) }.getOrNull()
            val id = obj?.optString("id")?.takeIf { it.isNotBlank() } ?: "ok"
            val status = obj?.optString("status")?.takeIf { it.isNotBlank() } ?: "grouped"
            DiagnosticStore.updateRateState(context) {
              DiagnosticStore.recordSentState(it, fingerprint, nowMs, isFatal = isFatal)
            }
            DiagnosticReportResult.Sent(reportId = id, status = status)
          }
          429 -> {
            val retryAfter = resp.header("Retry-After")?.trim()
            val msg = if (!retryAfter.isNullOrBlank()) "Rate limited (retry in ${retryAfter}s)" else "Too many reports right now"
            DiagnosticReportResult.RateLimited(msg)
          }
          in 500..599 -> {
            if (enqueueOnFailure) {
              DiagnosticStore.updateRateState(context) {
                DiagnosticStore.enqueuePendingState(it, payloadJson, fingerprint)
              }
            }
            DiagnosticReportResult.QueuedOffline
          }
          else -> DiagnosticReportResult.Failed("Server rejected report (HTTP ${resp.code})")
        }
      }
    } catch (_: IOException) {
      if (enqueueOnFailure) {
        DiagnosticStore.updateRateState(context) {
          DiagnosticStore.enqueuePendingState(it, payloadJson, fingerprint)
        }
      }
      DiagnosticReportResult.QueuedOffline
    } catch (e: Exception) {
      DiagnosticReportResult.Failed(e.message ?: "Failed to send report")
    }
  }
}
