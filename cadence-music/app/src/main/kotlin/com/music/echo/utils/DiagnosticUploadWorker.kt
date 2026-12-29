package echo.music.iad1tya.utils

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Guaranteed background flush worker for unsent fatal crashes, offline diagnostic queue,
 * and once-daily anonymous health heartbeat (Crash-Free Users % & Version Adoption %).
 */
class DiagnosticUploadWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    return runCatching {
      DiagnosticReportClient.flushPendingCrashAndQueue(applicationContext)
      DiagnosticReportClient.sendDailyHeartbeatIfDue(applicationContext)
      val stillPending =
        DiagnosticStore.readLastCrashJson(applicationContext) != null ||
          DiagnosticStore.pendingQueueCount(applicationContext) > 0
      if (stillPending && runAttemptCount < 4) Result.retry() else Result.success()
    }.getOrElse {
      if (runAttemptCount < 4) Result.retry() else Result.success()
    }
  }

  companion object {
    const val WORK_NAME = "cadence_diagnostic_upload"

    fun enqueue(context: Context, initialDelaySec: Long = 30L) {
      runCatching {
        val constraints =
          Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val req =
          OneTimeWorkRequestBuilder<DiagnosticUploadWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .setInitialDelay(initialDelaySec.coerceAtLeast(30L), TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext)
          .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, req)
      }
    }
  }
}
