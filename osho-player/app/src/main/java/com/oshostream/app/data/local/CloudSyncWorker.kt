package com.oshostream.app.data.local

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.oshostream.app.OshoStreamApp
import java.util.concurrent.TimeUnit

/**
 * Guaranteed offline-resilient background cloud sync worker.
 * Automatically drains Room `sync_outbox` and merges remote updates as soon as any network is connected.
 */
class CloudSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? OshoStreamApp ?: return Result.failure()
        val authState = app.authSessionManager.authState.value
        if (authState.status != AuthStatus.SIGNED_IN || !authState.isConfigured) {
            return Result.success()
        }
        val outcome = app.cloudSyncEngine.syncNow(
            forceFullPull = false,
            enqueueWorkerOnFailure = false
        )
        return when {
            outcome.success -> Result.success()
            runAttemptCount < 5 -> Result.retry()
            else -> Result.success()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "oshostream_cloud_sync_oneshot"
        private const val UNIQUE_PERIODIC_NAME = "oshostream_cloud_sync_periodic"

        fun enqueueOneShot(context: Context) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val req = OneTimeWorkRequestBuilder<CloudSyncWorker>()
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP, req)
            }
        }

        fun schedulePeriodic(context: Context) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val req = PeriodicWorkRequestBuilder<CloudSyncWorker>(2, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniquePeriodicWork(
                        UNIQUE_PERIODIC_NAME,
                        ExistingPeriodicWorkPolicy.KEEP,
                        req
                    )
            }
        }
    }
}
