package com.oshostream.app.data.local

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.oshostream.app.OshoStreamApp
import com.oshostream.app.R
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode

class DownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val slug = inputData.getString(KEY_EPISODE_SLUG).orEmpty()
        if (slug.isBlank()) return Result.failure()

        val title = inputData.getString(KEY_EPISODE_TITLE).orEmpty().ifBlank { "Audio" }
        val episode = DiscourseEpisode(
            slug = slug,
            seriesSlug = inputData.getString(KEY_SERIES_SLUG).orEmpty(),
            seriesTitle = inputData.getString(KEY_SERIES_TITLE).orEmpty(),
            title = title,
            index = inputData.getInt(KEY_INDEX, 1),
            durationText = inputData.getString(KEY_DURATION_TEXT).orEmpty(),
            durationMs = inputData.getLong(KEY_DURATION_MS, 0L),
            audioUrl = inputData.getString(KEY_AUDIO_URL).orEmpty(),
            imageUrl = inputData.getString(KEY_IMAGE_URL),
            language = inputData.getString(KEY_LANGUAGE).orEmpty().ifBlank { "hindi" },
            sourceType = runCatching {
                ContentSource.valueOf(inputData.getString(KEY_SOURCE_TYPE).orEmpty())
            }.getOrDefault(ContentSource.OSHO_WORLD)
        )

        runCatching { setForeground(createForegroundInfo(title)) }

        val app = applicationContext as OshoStreamApp
        val outcome = app.downloadHelper.performDownloadSync(episode)
        return when (outcome) {
            DownloadHelper.DownloadOutcome.SUCCESS -> Result.success()
            DownloadHelper.DownloadOutcome.RETRY -> if (runAttemptCount < 2) Result.retry() else Result.failure()
            DownloadHelper.DownloadOutcome.FAILED -> Result.failure()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val title = inputData.getString(KEY_EPISODE_TITLE).orEmpty().ifBlank { "Downloading audio" }
        return createForegroundInfo(title)
    }

    private fun createForegroundInfo(title: String): ForegroundInfo {
        val mgr = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Offline Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background audio download progress"
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_osho)
            .setContentTitle("Downloading for offline")
            .setContentText(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(0, 0, true)
            .build()

        val notifId = inputData.getString(KEY_EPISODE_SLUG).orEmpty().hashCode().let { h ->
            41000 + (h and 0x0FFF)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notifId, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "osho_downloads"

        const val KEY_EPISODE_SLUG = "episode_slug"
        const val KEY_SERIES_SLUG = "series_slug"
        const val KEY_SERIES_TITLE = "series_title"
        const val KEY_EPISODE_TITLE = "episode_title"
        const val KEY_IMAGE_URL = "image_url"
        const val KEY_AUDIO_URL = "audio_url"
        const val KEY_DURATION_TEXT = "duration_text"
        const val KEY_DURATION_MS = "duration_ms"
        const val KEY_INDEX = "index"
        const val KEY_LANGUAGE = "language"
        const val KEY_SOURCE_TYPE = "source_type"

        fun buildInputData(episode: DiscourseEpisode): Data {
            return Data.Builder()
                .putString(KEY_EPISODE_SLUG, episode.slug)
                .putString(KEY_SERIES_SLUG, episode.seriesSlug)
                .putString(KEY_SERIES_TITLE, episode.seriesTitle)
                .putString(KEY_EPISODE_TITLE, episode.title)
                .putString(KEY_IMAGE_URL, episode.imageUrl)
                .putString(KEY_AUDIO_URL, episode.audioUrl)
                .putString(KEY_DURATION_TEXT, episode.durationText)
                .putLong(KEY_DURATION_MS, episode.durationMs)
                .putInt(KEY_INDEX, episode.index)
                .putString(KEY_LANGUAGE, episode.language)
                .putString(KEY_SOURCE_TYPE, episode.sourceType.name)
                .build()
        }
    }
}
