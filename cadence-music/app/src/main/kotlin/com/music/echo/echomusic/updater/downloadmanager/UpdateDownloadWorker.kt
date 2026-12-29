package echo.music.iad1tya.echomusic.updater.downloadmanager

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.R
import echo.music.iad1tya.echomusic.updater.ApkDeltaPatcher
import echo.music.iad1tya.echomusic.updater.autoClearOldApks
import echo.music.iad1tya.echomusic.updater.getDownloadedApksDir
import echo.music.iad1tya.echomusic.updater.getRetryDelayMs
import echo.music.iad1tya.echomusic.updater.getUpdateApkFile
import echo.music.iad1tya.echomusic.updater.parseContentRangeStartAndTotal
import echo.music.iad1tya.echomusic.updater.validateDownloadedApk
import echo.music.iad1tya.utils.SecretRedactor
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

/**
 * Resilient in-app APK downloader powered by OkHttp with:
 * - Delta-patch-first (`CADPAT01`, ~2–6 MB) with seamless fallback to full APK on any mismatch/error
 * - HTTP Range resume (keeps .part on flaky mobile data drops; deletes on explicit Cancel/invalid)
 * - Smoothed rolling speed (bytes/sec) and ETA (seconds)
 * - Optional silent background mode with indefinite smart backoff retry (`15s -> 30m` cap)
 * - Atomic .part writes, SHA-256 verification, and pre-install PackageManager archive validation.
 */
class UpdateDownloadWorker(private val context: Context, workerParams: WorkerParameters) :
  CoroutineWorker(context, workerParams) {

  companion object {
    private const val TAG = "UpdateDownload"

    const val KEY_APK_URL = "apk_url"
    const val KEY_VERSION = "version"
    const val KEY_VERSION_CODE = "version_code"
    const val KEY_FILE_SIZE = "file_size"
    const val KEY_SHA256 = "sha256"
    const val KEY_SILENT = "silent"
    const val KEY_INFINITE_RETRY = "infinite_retry"
    const val KEY_PATCH_URL = "patch_url"
    const val KEY_PATCH_SHA256 = "patch_sha256"
    const val KEY_PATCH_BASE_CODE = "patch_base_code"
    const val KEY_PATCH_BASE_SHA256 = "patch_base_sha256"
    const val KEY_FILE_PATH = "file_path"
    const val KEY_PROGRESS = "progress"
    const val KEY_DOWNLOADED_BYTES = "downloaded_bytes"
    const val KEY_TOTAL_BYTES = "total_bytes"
    const val KEY_SPEED_BPS = "speed_bps"
    const val KEY_ETA_SECONDS = "eta_seconds"
    const val KEY_ERROR = "error"

    private const val BUFFER_SIZE = 64 * 1024
    private const val MAX_RETRY_ATTEMPTS = 3
    private const val MAX_PATCH_RETRY_ATTEMPTS = 2
    private const val MAX_ZIP_EXTRACTED_BYTES = 200L * 1024L * 1024L
    private const val SPEED_SAMPLE_INTERVAL_MS = 500L
    private const val EMA_ALPHA = 0.25
    private const val PREFS_PATCH_RETRIES = "cadence_update_patch_retries"
    private val HEX_64_REGEX = Regex("^[0-9a-f]{64}$")
    private val ALLOWED_RELEASE_HOSTS =
      setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
      )

    internal fun isTrustedUpdateUrl(rawUrl: String): Boolean {
      if (!rawUrl.startsWith("https://", ignoreCase = true)) return false
      if (BuildConfig.DEBUG) return true
      val uri = runCatching { java.net.URI(rawUrl.trim()) }.getOrNull() ?: return false
      val host = uri.host?.lowercase() ?: return false
      if (host !in ALLOWED_RELEASE_HOSTS) return false
      if (host == "github.com") {
        val path = uri.rawPath.orEmpty()
        return path.startsWith("/ShivanshSingh158/cadence/releases/download/", ignoreCase = true)
      }
      return true
    }

    private val httpClient: OkHttpClient by lazy {
      OkHttpClient.Builder()
        .fastFallback(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()
    }
  }

  private sealed class FetchOutcome {
    data class Ok(val file: File) : FetchOutcome()
    data class Retryable(val reason: String) : FetchOutcome()
    data class PermanentFail(val reason: String, val httpCode: Int = 0) : FetchOutcome()
    object Cancelled : FetchOutcome()
  }

  override suspend fun doWork(): Result =
    withContext(Dispatchers.IO) {
      val apkUrl = inputData.getString(KEY_APK_URL).orEmpty().trim()
      val version = inputData.getString(KEY_VERSION).orEmpty().ifBlank { "latest" }
      val expectedVersionCode = inputData.getInt(KEY_VERSION_CODE, 0)
      val fileSize = inputData.getString(KEY_FILE_SIZE).orEmpty()
      val expectedSha256 = inputData.getString(KEY_SHA256).orEmpty().trim().lowercase()
      val silent = inputData.getBoolean(KEY_SILENT, false)
      val infiniteRetry = inputData.getBoolean(KEY_INFINITE_RETRY, silent)
      val patchUrl = inputData.getString(KEY_PATCH_URL).orEmpty().trim()
      val patchSha256 = inputData.getString(KEY_PATCH_SHA256).orEmpty().trim().lowercase()
      val patchBaseCode = inputData.getInt(KEY_PATCH_BASE_CODE, 0)
      val patchBaseSha256 = inputData.getString(KEY_PATCH_BASE_SHA256).orEmpty().trim().lowercase()

      DownloadNotificationManager.initialize(context)
      Timber.tag(TAG).i(
        "Starting download v$version (code=$expectedVersionCode, silent=$silent, retryInf=$infiniteRetry, attempt=$runAttemptCount)",
      )

      if (!isTrustedUpdateUrl(apkUrl)) {
        val reason = "Untrusted or invalid download URL."
        if (!silent) DownloadNotificationManager.showDownloadFailed(version, reason, context)
        return@withContext Result.failure(workDataOf(KEY_ERROR to reason, KEY_VERSION to version))
      }

      if (!silent) {
        runCatching {
          val startingNotification =
            DownloadNotificationManager.getDownloadStartingNotification(version, fileSize)
          val foregroundInfo =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              ForegroundInfo(
                DownloadNotificationManager.NOTIFICATION_ID,
                startingNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
              )
            } else {
              ForegroundInfo(DownloadNotificationManager.NOTIFICATION_ID, startingNotification)
            }
          setForeground(foregroundInfo)
        }
      }

      val downloadDir = getDownloadedApksDir(context)
      if (!downloadDir.exists() && !downloadDir.mkdirs()) {
        val reason = "Could not prepare download folder."
        if (!silent) DownloadNotificationManager.showDownloadFailed(version, reason, context)
        return@withContext Result.failure(workDataOf(KEY_ERROR to reason, KEY_VERSION to version))
      }

      val declaredBytes =
        fileSize.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { (it * 1024.0 * 1024.0).toLong() } ?: 0L
      val requiredBytes = maxOf(64L * 1024L * 1024L, (declaredBytes * 5L) / 2L)
      val availableBytes =
        runCatching { android.os.StatFs(downloadDir.path).availableBytes }
          .getOrDefault(Long.MAX_VALUE)
      if (availableBytes < requiredBytes) {
        val neededMb = (requiredBytes / (1024L * 1024L)).coerceAtLeast(64L)
        val reason = "Not enough free storage space (need at least ${neededMb} MB free)."
        if (!silent) DownloadNotificationManager.showDownloadFailed(version, reason, context)
        return@withContext Result.failure(workDataOf(KEY_ERROR to reason, KEY_VERSION to version))
      }

      val targetApkFile = getUpdateApkFile(context, version)
      autoClearOldApks(context, keepFileName = targetApkFile.name)

      val patchRetryPrefs = context.getSharedPreferences(PREFS_PATCH_RETRIES, Context.MODE_PRIVATE)
      val patchRetryKey = "retries_v$expectedVersionCode"
      val patchAttempts = patchRetryPrefs.getInt(patchRetryKey, 0)

      // Step A: Try compact binary delta patch (~2–10 MB) first when configured & SHA is valid
      val patchShaValid =
        if (BuildConfig.DEBUG) patchSha256.isEmpty() || HEX_64_REGEX.matches(patchSha256)
        else HEX_64_REGEX.matches(patchSha256)
      if (
        isTrustedUpdateUrl(patchUrl) &&
          patchBaseCode > 0 &&
          patchShaValid &&
          patchAttempts < MAX_PATCH_RETRY_ATTEMPTS
      ) {
        val patchPart = File(downloadDir, "${targetApkFile.name}.cadpat.part")
        val patchOutcome =
          fetchWithResume(
            url = patchUrl,
            tempFile = patchPart,
            version = version,
            silent = silent,
            allowResume = true,
          )
        when (patchOutcome) {
          FetchOutcome.Cancelled ->
            return@withContext Result.failure(
              workDataOf(KEY_ERROR to "Download paused.", KEY_VERSION to version),
            )
          is FetchOutcome.Retryable -> {
            val nextAttempts = patchAttempts + 1
            patchRetryPrefs.edit().putInt(patchRetryKey, nextAttempts).apply()
            Timber.tag(TAG).w(
              "Patch download retryable (${patchOutcome.reason}); patchAttempt=$nextAttempts/$MAX_PATCH_RETRY_ATTEMPTS",
            )
            if (nextAttempts < MAX_PATCH_RETRY_ATTEMPTS) {
              return@withContext Result.retry()
            }
            // Fall through to full APK after MAX_PATCH_RETRY_ATTEMPTS — never loop forever!
            Timber.tag(TAG).w("Patch retry cap reached; falling back to full APK")
            patchPart.delete()
            patchRetryPrefs.edit().remove("if_range_${patchPart.name}").apply()
          }
          is FetchOutcome.PermanentFail -> {
            Timber.tag(TAG).w("Patch unavailable (${patchOutcome.reason}); falling back to full APK")
            patchRetryPrefs.edit().putInt(patchRetryKey, MAX_PATCH_RETRY_ATTEMPTS).apply()
            patchPart.delete()
          }
          is FetchOutcome.Ok -> {
            val shaOk =
              (BuildConfig.DEBUG && patchSha256.isEmpty()) ||
                (HEX_64_REGEX.matches(patchSha256) && verifySha256(patchOutcome.file, patchSha256))
            if (!shaOk) {
              Timber.tag(TAG).w("Patch SHA-256 mismatch; falling back to full APK")
              patchRetryPrefs.edit().putInt(patchRetryKey, MAX_PATCH_RETRY_ATTEMPTS).apply()
              patchOutcome.file.delete()
            } else {
              val baseApk = File(context.applicationInfo.sourceDir)
              val patchResult =
                ApkDeltaPatcher.applyPatch(
                  baseFile = baseApk,
                  patchFile = patchOutcome.file,
                  outputFile = targetApkFile,
                  expectedBaseVersionCode = patchBaseCode,
                  expectedTargetVersionCode = expectedVersionCode,
                  expectedBaseSha256Hex = patchBaseSha256.ifBlank { null },
                  expectedTargetSha256Hex = expectedSha256.ifBlank { null },
                )
              patchOutcome.file.delete()
              when (patchResult) {
                is ApkDeltaPatcher.PatchResult.Success -> {
                  val validationError =
                    validateDownloadedApk(context, targetApkFile, expectedVersionCode)
                  if (validationError == null) {
                    patchRetryPrefs.edit().remove(patchRetryKey).apply()
                    Timber.tag(TAG).i("Delta patch applied & verified: ${targetApkFile.name}")
                    DownloadNotificationManager.showDownloadComplete(
                      version,
                      targetApkFile.absolutePath,
                      context,
                    )
                    return@withContext Result.success(
                      workDataOf(
                        KEY_FILE_PATH to targetApkFile.absolutePath,
                        KEY_VERSION to version,
                        KEY_VERSION_CODE to expectedVersionCode,
                      ),
                    )
                  }
                  Timber.tag(TAG).w("Patched APK failed validation ($validationError); falling back to full APK")
                  patchRetryPrefs.edit().putInt(patchRetryKey, MAX_PATCH_RETRY_ATTEMPTS).apply()
                  targetApkFile.delete()
                }
                is ApkDeltaPatcher.PatchResult.FallbackToFull -> {
                  Timber.tag(TAG).w("Delta patch fallback: ${patchResult.reason}")
                  patchRetryPrefs.edit().putInt(patchRetryKey, MAX_PATCH_RETRY_ATTEMPTS).apply()
                }
              }
            }
          }
        }
      }

      // Step B: Full APK download (direct or seamless patch fallback) with HTTP Range resume
      val isZip = apkUrl.contains("nightly.link") || apkUrl.endsWith(".zip", ignoreCase = true)
      val tempFile =
        if (isZip) File(downloadDir, "cadence-music-v$version.zip.part")
        else File(downloadDir, "${targetApkFile.name}.part")

      when (
        val outcome =
          fetchWithResume(
            url = apkUrl,
            tempFile = tempFile,
            version = version,
            silent = silent,
            allowResume = !isZip,
          )
      ) {
        FetchOutcome.Cancelled ->
          return@withContext Result.failure(
            workDataOf(KEY_ERROR to "Download cancelled.", KEY_VERSION to version),
          )
        is FetchOutcome.Retryable -> {
          val fullRetryKey = "full_retries_v$expectedVersionCode"
          val fullAttempt = patchRetryPrefs.getInt(fullRetryKey, 0) + 1
          patchRetryPrefs.edit().putInt(fullRetryKey, fullAttempt).apply()
          Timber.tag(TAG).w(
            "Full APK retryable (${outcome.reason}); fullAttempt=$fullAttempt/$MAX_RETRY_ATTEMPTS, infinite=$infiniteRetry, nextDelay=${getRetryDelayMs(runAttemptCount)}ms",
          )
          if (infiniteRetry || fullAttempt < MAX_RETRY_ATTEMPTS) {
            return@withContext Result.retry()
          }
          if (!silent) DownloadNotificationManager.showDownloadFailed(version, outcome.reason, context)
          echo.music.iad1tya.utils.DiagnosticReportClient.autoReportEvent(
            context = context,
            kind = echo.music.iad1tya.utils.DiagnosticKind.UPDATE_ERROR,
            category = echo.music.iad1tya.utils.DiagnosticCategory.NETWORK,
            summary = "Update v$version retry exhausted: ${outcome.reason}",
          )
          return@withContext Result.failure(
            workDataOf(KEY_ERROR to outcome.reason, KEY_VERSION to version),
          )
        }
        is FetchOutcome.PermanentFail -> {
          if (infiniteRetry && outcome.httpCode in setOf(408, 429, 500, 502, 503, 504)) {
            return@withContext Result.retry()
          }
          if (!silent) DownloadNotificationManager.showDownloadFailed(version, outcome.reason, context)
          echo.music.iad1tya.utils.DiagnosticReportClient.autoReportEvent(
            context = context,
            kind = echo.music.iad1tya.utils.DiagnosticKind.UPDATE_ERROR,
            category =
              if (outcome.httpCode in 400..499) echo.music.iad1tya.utils.DiagnosticCategory.HTTP_4XX
              else if (outcome.httpCode >= 500) echo.music.iad1tya.utils.DiagnosticCategory.HTTP_5XX
              else echo.music.iad1tya.utils.DiagnosticCategory.INTEGRITY,
            summary = "Update v$version permanent fail (HTTP ${outcome.httpCode}): ${outcome.reason}",
          )
          return@withContext Result.failure(
            workDataOf(KEY_ERROR to outcome.reason, KEY_VERSION to version),
          )
        }
        is FetchOutcome.Ok -> Unit
      }

      if (tempFile.length() <= 0L) {
        tempFile.delete()
        val reason = "Downloaded file is empty."
        if (!silent) DownloadNotificationManager.showDownloadFailed(version, reason, context)
        return@withContext Result.failure(workDataOf(KEY_ERROR to reason, KEY_VERSION to version))
      }

      val apkTempFile = File(downloadDir, "${targetApkFile.name}.extract.part")
      val readyFile =
        if (isZip) {
          var extracted = false
          try {
            ZipInputStream(tempFile.inputStream()).use { zis ->
              var entry = zis.nextEntry
              while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                  FileOutputStream(apkTempFile).use { fos ->
                    val zBuf = ByteArray(BUFFER_SIZE)
                    var written = 0L
                    while (true) {
                      val r = zis.read(zBuf)
                      if (r < 0) break
                      written += r
                      if (written > MAX_ZIP_EXTRACTED_BYTES) {
                        throw IOException("Update archive exceeds maximum allowed size.")
                      }
                      fos.write(zBuf, 0, r)
                    }
                    fos.fd.sync()
                  }
                  extracted = true
                  break
                }
                entry = zis.nextEntry
              }
            }
          } catch (ce: CancellationException) {
            throw ce
          } catch (e: Exception) {
            tempFile.delete()
            apkTempFile.delete()
            val reason = e.message ?: "Failed to extract update archive."
            if (!silent) DownloadNotificationManager.showDownloadFailed(version, reason, context)
            return@withContext Result.failure(
              workDataOf(KEY_ERROR to reason, KEY_VERSION to version),
            )
          } finally {
            tempFile.delete()
          }
          if (!extracted) {
            apkTempFile.delete()
            val reason = "Could not find APK inside update archive."
            if (!silent) DownloadNotificationManager.showDownloadFailed(version, reason, context)
            return@withContext Result.failure(
              workDataOf(KEY_ERROR to reason, KEY_VERSION to version),
            )
          }
          apkTempFile
        } else {
          tempFile
        }

      val apkShaValid =
        if (BuildConfig.DEBUG) expectedSha256.isEmpty() || HEX_64_REGEX.matches(expectedSha256)
        else HEX_64_REGEX.matches(expectedSha256)
      if (!apkShaValid) {
        readyFile.delete()
        val reason = "Missing or invalid security checksum in release metadata."
        Timber.tag(TAG).e("Invalid/missing SHA-256 for v$version")
        if (!silent) DownloadNotificationManager.showDownloadFailed(version, reason, context)
        return@withContext Result.failure(workDataOf(KEY_ERROR to reason, KEY_VERSION to version))
      }
      if (expectedSha256.isNotEmpty() && !verifySha256(readyFile, expectedSha256)) {
        readyFile.delete()
        val reason = "Security check (SHA-256) failed. Download from the website."
        Timber.tag(TAG).e("SHA-256 mismatch for v$version")
        if (infiniteRetry && runAttemptCount < 2) {
          return@withContext Result.retry()
        }
        if (!silent) DownloadNotificationManager.showDownloadFailed(version, reason, context)
        return@withContext Result.failure(workDataOf(KEY_ERROR to reason, KEY_VERSION to version))
      }

      val bakApkFile = File(downloadDir, "${targetApkFile.name}.bak")
      if (targetApkFile.exists()) {
        runCatching { bakApkFile.delete() }
        echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(targetApkFile, bakApkFile)
      }
      val committed =
        if (readyFile.renameTo(targetApkFile)) {
          true
        } else {
          val copyFree =
            runCatching { android.os.StatFs(downloadDir.path).availableBytes }
              .getOrDefault(Long.MAX_VALUE)
          if (copyFree < readyFile.length() + (8L * 1024L * 1024L)) {
            if (bakApkFile.exists() && !targetApkFile.exists()) {
              echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(bakApkFile, targetApkFile)
            }
            readyFile.delete()
            val reason = "Not enough free storage space to finish update."
            if (!silent) DownloadNotificationManager.showDownloadFailed(version, reason, context)
            return@withContext Result.failure(workDataOf(KEY_ERROR to reason, KEY_VERSION to version))
          }
          runCatching {
            FileOutputStream(targetApkFile).use { fos ->
              readyFile.inputStream().use { fis -> fis.copyTo(fos) }
              fos.flush()
              runCatching { fos.fd.sync() }
            }
            readyFile.delete()
            true
          }.getOrDefault(false)
        }
      if (!committed) {
        if (bakApkFile.exists() && !targetApkFile.exists()) {
          echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(bakApkFile, targetApkFile)
        }
        readyFile.delete()
        val reason = "Could not finalize downloaded APK."
        if (!silent) DownloadNotificationManager.showDownloadFailed(version, reason, context)
        return@withContext Result.failure(workDataOf(KEY_ERROR to reason, KEY_VERSION to version))
      }
      runCatching { bakApkFile.delete() }
      patchRetryPrefs.edit()
        .remove(patchRetryKey)
        .remove("full_retries_v$expectedVersionCode")
        .remove("if_range_${tempFile.name}")
        .apply()

      val validationError = validateDownloadedApk(context, targetApkFile, expectedVersionCode)
      if (validationError != null) {
        targetApkFile.delete()
        Timber.tag(TAG).e("APK validation failed: $validationError")
        if (!silent) DownloadNotificationManager.showDownloadFailed(version, validationError, context)
        return@withContext Result.failure(
          workDataOf(KEY_ERROR to validationError, KEY_VERSION to version),
        )
      }

      Timber.tag(TAG).i("Download verified & ready: ${targetApkFile.name}")
      DownloadNotificationManager.showDownloadComplete(version, targetApkFile.absolutePath, context)

      Result.success(
        workDataOf(
          KEY_FILE_PATH to targetApkFile.absolutePath,
          KEY_VERSION to version,
          KEY_VERSION_CODE to expectedVersionCode,
        ),
      )
    }

  private fun verifySha256(file: File, expectedLowerHex: String): Boolean {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { stream ->
      val shaBuffer = ByteArray(BUFFER_SIZE)
      while (true) {
        val read = stream.read(shaBuffer)
        if (read < 0) break
        digest.update(shaBuffer, 0, read)
      }
    }
    val actual = digest.digest().joinToString("") { "%02x".format(it) }
    return actual == expectedLowerHex
  }

  private suspend fun fetchWithResume(
    url: String,
    tempFile: File,
    version: String,
    silent: Boolean,
    allowResume: Boolean,
  ): FetchOutcome {
    var call: okhttp3.Call? = null
    try {
      val initialExisting =
        if (allowResume && tempFile.exists() && tempFile.length() > 0L) tempFile.length() else 0L
      setProgress(
        workDataOf(
          KEY_PROGRESS to -1f,
          KEY_DOWNLOADED_BYTES to initialExisting,
          KEY_TOTAL_BYTES to -1L,
          KEY_SPEED_BPS to -1L,
          KEY_ETA_SECONDS to -1L,
          KEY_VERSION to version,
        ),
      )

      var resumed = false
      var rangeRetried = false
      var downloadedBytes = 0L
      var totalBytes = -1L

      while (true) {
        val resumeOffset =
          if (allowResume && !rangeRetried && tempFile.exists() && tempFile.length() > 0L) {
            tempFile.length()
          } else {
            0L
          }

        val resumePrefs = context.getSharedPreferences(PREFS_PATCH_RETRIES, Context.MODE_PRIVATE)
        val ifRangeKey = "if_range_${tempFile.name}"
        val savedIfRange = resumePrefs.getString(ifRangeKey, null)?.takeIf { it.isNotBlank() }

        val requestBuilder =
          Request.Builder()
            .url(url)
            .header("Accept-Encoding", "identity")
            .header("User-Agent", "CadenceMusic/${BuildConfig.VERSION_NAME}")
        if (resumeOffset > 0L) {
          requestBuilder.header("Range", "bytes=$resumeOffset-")
          if (savedIfRange != null) {
            requestBuilder.header("If-Range", savedIfRange)
          }
          Timber.tag(TAG).i("Attempting HTTP Range resume from $resumeOffset bytes (${SecretRedactor.redactUrl(url)})")
        }

        call = httpClient.newCall(requestBuilder.build())
        val activeCall = call
        var shouldRestartWithoutRange = false

        activeCall.execute().use { response ->
          Timber.tag(TAG).i("HTTP ${response.code} from ${SecretRedactor.redactUrl(response.request.url.toString())}")

          if (response.code == 416 && resumeOffset > 0L && !rangeRetried) {
            Timber.tag(TAG).w("HTTP 416 on resume; restarting download from 0")
            tempFile.delete()
            rangeRetried = true
            shouldRestartWithoutRange = true
            return@use
          }

          if (!response.isSuccessful) {
            val reason = context.getString(R.string.server_error, response.code)
            return if (response.code >= 500 || response.code == 429 || response.code == 408) {
              FetchOutcome.Retryable(reason)
            } else {
              FetchOutcome.PermanentFail(reason, response.code)
            }
          }

          val body = response.body
          val contentRange = parseContentRangeStartAndTotal(response.header("Content-Range"))
          val freshValidator =
            response.header("ETag")?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("W/") }
              ?: response.header("Last-Modified")?.trim()?.takeIf { it.isNotBlank() }
          if (response.code == 206 && resumeOffset > 0L && contentRange != null &&
            contentRange.first == resumeOffset
          ) {
            resumed = true
            downloadedBytes = resumeOffset
            totalBytes = contentRange.second
            Timber.tag(TAG).i("Resumed cleanly at $downloadedBytes / $totalBytes bytes")
          } else {
            resumed = false
            downloadedBytes = 0L
            totalBytes = body.contentLength()
            if (tempFile.exists()) tempFile.delete()
            if (freshValidator != null) {
              resumePrefs.edit().putString(ifRangeKey, freshValidator).apply()
            } else {
              resumePrefs.edit().remove(ifRangeKey).apply()
            }
          }

          val buffer = ByteArray(BUFFER_SIZE)
          var lastPct = -1
          var lastUiUpdateMs = 0L
          var lastNotificationMs = 0L
          var loggedFirstChunk = false

          var speedSampleStartMs = System.currentTimeMillis()
          var bytesSinceSample = 0L
          var smoothedSpeedBps = -1.0

          body.byteStream().use { input ->
            FileOutputStream(tempFile, /* append = */ resumed).use { output ->
              while (true) {
                if (isStopped) {
                  // Preserve tempFile so OS/Doze/constraint stops resume cleanly via HTTP Range!
                  // Explicit user cancel deletes .part via cancelUpdateDownload(..., clearPartForVersion).
                  activeCall.cancel()
                  runCatching { output.fd.sync() }
                  return FetchOutcome.Cancelled
                }
                val read = input.read(buffer)
                if (read < 0) break
                if (!loggedFirstChunk) {
                  loggedFirstChunk = true
                  Timber.tag(TAG).i("Receiving stream (resumed=$resumed, totalBytes=$totalBytes)")
                }
                output.write(buffer, 0, read)
                downloadedBytes += read
                bytesSinceSample += read

                val now = System.currentTimeMillis()
                val sampleElapsedMs = now - speedSampleStartMs
                if (sampleElapsedMs >= SPEED_SAMPLE_INTERVAL_MS && bytesSinceSample > 0L) {
                  val instantBps = (bytesSinceSample * 1000.0) / sampleElapsedMs.coerceAtLeast(1L)
                  smoothedSpeedBps =
                    if (smoothedSpeedBps <= 0.0) instantBps
                    else (EMA_ALPHA * instantBps) + ((1.0 - EMA_ALPHA) * smoothedSpeedBps)
                  speedSampleStartMs = now
                  bytesSinceSample = 0L
                }

                val pct =
                  if (totalBytes > 0L) {
                    ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                  } else {
                    -1
                  }
                val speedOut = if (smoothedSpeedBps > 0.0) smoothedSpeedBps.toLong() else -1L
                val etaOut =
                  if (totalBytes > 0L && smoothedSpeedBps > 0.0) {
                    val remaining = (totalBytes - downloadedBytes).coerceAtLeast(0L)
                    (remaining / smoothedSpeedBps).toLong().coerceAtLeast(1L)
                  } else {
                    -1L
                  }

                if (
                  (pct != lastPct && now - lastUiUpdateMs >= 100L) ||
                    now - lastUiUpdateMs >= 300L
                ) {
                  lastPct = pct
                  lastUiUpdateMs = now
                  setProgress(
                    workDataOf(
                      KEY_PROGRESS to if (pct >= 0) pct / 100f else -1f,
                      KEY_DOWNLOADED_BYTES to downloadedBytes,
                      KEY_TOTAL_BYTES to totalBytes,
                      KEY_SPEED_BPS to speedOut,
                      KEY_ETA_SECONDS to etaOut,
                      KEY_VERSION to version,
                    ),
                  )
                }
                if (!silent && pct >= 0 && now - lastNotificationMs >= 900L) {
                  lastNotificationMs = now
                  DownloadNotificationManager.updateProgress(pct, version, context)
                }
              }
              output.fd.sync()
            }
          }
        }

        if (shouldRestartWithoutRange) continue
        break
      }

      if (totalBytes > 0L && downloadedBytes != totalBytes) {
        return FetchOutcome.Retryable("Download paused early. Tap Resume to continue.")
      }
      return FetchOutcome.Ok(tempFile)
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: IOException) {
      return FetchOutcome.Retryable(
        e.message?.takeIf { it.isNotBlank() } ?: "Connection lost. Tap Resume to continue.",
      )
    } catch (e: Exception) {
      return FetchOutcome.PermanentFail(
        e.message?.takeIf { it.isNotBlank() } ?: context.getString(R.string.download_failed),
      )
    } finally {
      call?.cancel()
    }
  }
}
