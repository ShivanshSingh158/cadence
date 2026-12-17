package com.oshostream.app.data.local

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.oshostream.app.MainActivity
import com.oshostream.app.OshoStreamApp
import com.oshostream.app.R
import com.oshostream.app.data.remote.PodcastRssClient
import java.util.concurrent.TimeUnit

import kotlinx.coroutines.flow.first

class ChannelSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as OshoStreamApp
        val dao = app.database.oshoDao()
        if (app.preferences.offlineModeEnabled) return Result.success()

        val followed = runCatching { dao.getFollowedChannelsList() }.getOrDefault(emptyList())
        val existingIds = runCatching {
            dao.observeChannelFeedItems().first().map { it.videoId }.toHashSet()
        }.getOrDefault(emptySet())
        val newItemsForNotify = mutableListOf<ChannelFeedItemEntity>()
        val itemsToInsert = mutableListOf<ChannelFeedItemEntity>()

        if (followed.isNotEmpty()) {
            val ytFollowed = followed.filterNot { it.channelId.startsWith("rss:") }
            val rssFollowed = followed.filter { it.channelId.startsWith("rss:") }
            val targetHandles = ytFollowed.take(16).map { it.channelId }
            val rssEpisodes = if (targetHandles.isNotEmpty()) {
                runCatching {
                    app.youtubeClient.fetchChannelFeedViaRss(targetHandles, perChannel = 5)
                }.getOrDefault(emptyList())
            } else emptyList()

            val followedByHandle = ytFollowed.associateBy { it.channelId }
            for (ep in rssEpisodes) {
                val handle = ep.language.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                val ch = followedByHandle[handle] ?: continue
                if (!SpokenContentPurityGate.evaluateEpisode(ep).isClean) continue
                val rawVid = ep.slug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
                if (rawVid.isNotBlank() && !existingIds.contains(rawVid)) {
                    val prefs = runCatching { dao.getSeriesPlaybackPrefs("ytch:${ch.channelId}") }.getOrNull()
                    val shouldNotify = prefs?.notifyNewEpisodes == true
                    val item = ChannelFeedItemEntity(
                        videoId = rawVid,
                        channelId = ch.channelId,
                        channelName = ch.channelName,
                        channelAvatarUrl = ch.avatarUrl ?: ep.channelAvatarUrl,
                        title = ep.title,
                        durationText = ep.durationText,
                        durationMs = ep.durationMs,
                        thumbnailUrl = ep.imageUrl,
                        publishedLabel = ep.publishedDate
                    )
                    itemsToInsert.add(item)
                    if (shouldNotify) newItemsForNotify.add(item)
                }
            }
            if (rssFollowed.isNotEmpty()) {
                val rssClient = PodcastRssClient(app.oshoClient.httpClient)
                for (ch in rssFollowed.take(10)) {
                    val feedDetail = runCatching { rssClient.fetchPodcastFeed(ch.channelUrl) }.getOrNull() ?: continue
                    val prefs = runCatching { dao.getSeriesPlaybackPrefs(ch.channelId) }.getOrNull()
                    val shouldNotify = prefs?.notifyNewEpisodes == true
                    for (ep in feedDetail.episodes.take(5)) {
                        if (!SpokenContentPurityGate.evaluateEpisode(ep).isClean) continue
                        if (!existingIds.contains(ep.slug)) {
                            val item = ChannelFeedItemEntity(
                                videoId = ep.slug,
                                channelId = ch.channelId,
                                channelName = ch.channelName,
                                channelAvatarUrl = ch.avatarUrl ?: ep.imageUrl,
                                title = ep.title,
                                durationText = ep.durationText,
                                durationMs = ep.durationMs,
                                thumbnailUrl = ep.imageUrl,
                                publishedLabel = ep.publishedDate
                            )
                            itemsToInsert.add(item)
                            if (shouldNotify) newItemsForNotify.add(item)
                        }
                    }
                }
            }
        }

        // Background-seed YouTube relatedItems graph for up to 2 recent un-graphed plays
        val recentYtVids = runCatching {
            dao.getAllProgressList()
                .map { it.episodeSlug }
                .filter { it.startsWith("ytv:") || it.startsWith("ytc_ep:") }
                .map { it.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":") }
                .distinct()
                .take(4)
        }.getOrDefault(emptyList())
        var seededCount = 0
        for (vid in recentYtVids) {
            if (seededCount >= 2) break
            val existing = runCatching { dao.countRelatedEdgesForSource(vid) }.getOrDefault(0)
            if (existing == 0) {
                seededCount++
                runCatching { app.youtubeClient.fetchRelatedGraphForVideo(vid) }
            }
        }
        // Depth-2 collaborative graph walk: expand one 1st-hop related video into 2nd-hop neighbors
        runCatching {
            val depth1Edges = dao.getAllRelatedEdges(30)
            for (edge in depth1Edges) {
                if (edge.targetId.startsWith("ytv:")) {
                    val hopVid = edge.targetId.removePrefix("ytv:").substringBefore(":")
                    if (hopVid.isNotBlank() && dao.countRelatedEdgesForSource(hopVid) == 0) {
                        app.youtubeClient.fetchRelatedGraphForVideo(hopVid)
                        break
                    }
                }
            }
        }

        val followedShows = runCatching {
            dao.getSavedSeriesList().filter { it.seriesSlug.startsWith("ytp:") }
        }.getOrDefault(emptyList())
        for (show in followedShows.take(10)) {
            val detail = runCatching { app.youtubeClient.fetchDetail(show.seriesSlug) }.getOrNull() ?: continue
            val prefs = runCatching { dao.getSeriesPlaybackPrefs(show.seriesSlug) }.getOrNull()
            val shouldNotify = prefs?.notifyNewEpisodes == true
            for (ep in detail.episodes.take(5)) {
                if (!SpokenContentPurityGate.evaluateEpisode(ep).isClean) continue
                val rawVid = ep.slug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
                if (rawVid.isNotBlank() && !existingIds.contains(rawVid)) {
                    val item = ChannelFeedItemEntity(
                        videoId = rawVid,
                        channelId = show.seriesSlug,
                        channelName = show.title,
                        channelAvatarUrl = show.imageUrl ?: ep.imageUrl,
                        title = ep.title,
                        durationText = ep.durationText,
                        durationMs = ep.durationMs,
                        thumbnailUrl = ep.imageUrl,
                        publishedLabel = ep.publishedDate
                    )
                    itemsToInsert.add(item)
                    if (shouldNotify) newItemsForNotify.add(item)
                }
            }
        }

        // Unmetered Wi-Fi YouTube Spoken Genre Crawler & Weekly Channel Health Re-Auditor
        if (app.preferences.wifiGenreSweepsEnabled && app.isUnmetered) {
            runCatching {
                val now = System.currentTimeMillis()
                val existingCursors = dao.getGenreCursors().associateBy { it.genreId }
                val candidates = OshoGenreTaxonomy.ALL_L2_GENRES
                    .sortedBy { g -> existingCursors[g.id]?.lastCrawledAt ?: 0L }
                    .take(2)
                for (genre in candidates) {
                    val harvested = app.youtubeClient.fetchGenreDiscoveryBatch(
                        genre = genre,
                        languageFilter = "all",
                        limitPerGenre = 10
                    )
                    if (harvested.isNotEmpty()) {
                        dao.upsertGenreCursor(
                            GenreDiscoveryCursorEntity(
                                genreId = genre.id,
                                lastCrawledAt = now,
                                crawledCount = (existingCursors[genre.id]?.crawledCount ?: 0) + harvested.size,
                                sampleQueriesUsed = "${genre.searchSeedEn} | ${genre.searchSeedHi}"
                            )
                        )
                    }
                }
            }
            // Pillar 11: Weekly multi-sample re-audit of oldest unfollowed discovered_channels
            runCatching {
                val staleCutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7L)
                val staleChannels = dao.getAllDiscoveredChannels()
                    .filter { it.lastCheckedAt < staleCutoff }
                    .sortedBy { it.lastCheckedAt }
                    .take(4)
                for (ch in staleChannels) {
                    app.youtubeClient.auditChannelHealth(
                        channelHandleOrId = ch.channelHandle,
                        uploaderName = ch.channelName,
                        subsHint = ch.subscriberCount
                    )
                }
            }
            // Pillar 11: Pre-hydrate clean Open Podcast RSS & LibriVox Classics feeds
            runCatching {
                val rssClient = PodcastRssClient(app.oshoClient.httpClient)
                rssClient.fetchCuratedPodcastDrops(perFeedLimit = 3)
                rssClient.fetchLibriVoxClassics(limit = 10)
            }
        }

        if (itemsToInsert.isNotEmpty()) {
            runCatching { dao.insertChannelFeedItems(itemsToInsert) }
        }
        if (newItemsForNotify.isNotEmpty()) {
            postNewEpisodeNotification(newItemsForNotify.first())
        }
        return Result.success()
    }

    private fun postNewEpisodeNotification(item: ChannelFeedItemEntity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channelId = "osho_channel_updates"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    "New Channel Releases",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when followed channels post new talks"
                }
            )
        }
        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_whats_new", true)
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            item.videoId.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_stat_osho)
            .setContentTitle("${item.channelName} uploaded a new talk")
            .setContentText(item.title)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        nm.notify(item.videoId.hashCode(), notif)
    }

    companion object {
        private const val UNIQUE_NAME = "oshostream_channel_feed_sync"

        fun schedulePeriodic(context: Context) {
            val req = PeriodicWorkRequestBuilder<ChannelSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
