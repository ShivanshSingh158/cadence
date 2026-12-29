package echo.music.iad1tya.utils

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
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.music.innertube.YouTube
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import echo.music.iad1tya.MainActivity
import echo.music.iad1tya.R
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.PodcastFeedItemEntity
import echo.music.iad1tya.podcast.PodcastContentRepository
import echo.music.iad1tya.podcast.SpokenContentPurityGate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import timber.log.Timber

/**
 * Checks followed podcast shows via real YouTube `UULF` Atom RSS (with YT Music fallback for
 * legacy podcast playlists), caches newest episodes + real YouTube `relatedVideos` into Room
 * `podcast_feed_items` for instant 0 ms Podcasts tab startup, and sends notifications only for
 * shows where the user kept the bell toggle enabled.
 */
class NewEpisodesWorker(appContext: Context, workerParams: WorkerParameters) :
  CoroutineWorker(appContext, workerParams) {

  @EntryPoint
  @InstallIn(SingletonComponent::class)
  interface Dependencies {
    fun database(): MusicDatabase

    fun podcastShows(): PodcastShowStore
  }

  override suspend fun doWork(): Result {
    val dependencies =
      EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
    // Hydrate YouTube auth cookies directly from DataStore in case WorkManager woke a cold headless process.
    if (YouTube.cookie.isNullOrBlank()) {
      runCatching {
        val prefs = applicationContext.dataStore.data.first()
        val cookie = prefs[echo.music.iad1tya.constants.InnerTubeCookieKey]
        val syncId = prefs[echo.music.iad1tya.constants.DataSyncIdKey]
        val visitor = prefs[echo.music.iad1tya.constants.VisitorDataKey]
        if (!cookie.isNullOrBlank()) {
          YouTube.cookie = cookie
          YouTube.dataSyncId = echo.music.iad1tya.App.parseDataSyncId(syncId)
          if (!visitor.isNullOrBlank()) YouTube.visitorData = visitor
          echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.setAccountAndLocale(
            context = applicationContext,
            cookie = cookie,
            dataSyncId = syncId,
            gl = YouTube.locale.gl,
            hl = YouTube.locale.hl,
          )
          SavedEpisodesStore.setActiveAccountHash(
            applicationContext,
            echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.currentAccountHash(),
          )
        }
      }
    }
    val db = dependencies.database()
    val podcastDao = db.podcastIntelligenceDao
    val podcastStore = dependencies.podcastShows()
    echo.music.iad1tya.podcast.PodcastFollowRepository.ensureHydrated(
      context = applicationContext,
      database = db,
      podcastShows = podcastStore,
    )
    val showIds = echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.value
    val roomPlaylistNames =
      runCatching {
        db.playlistsByCreateDateAsc().first().mapNotNull { pl ->
          val bid = pl.playlist.browseId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val key = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(bid)
          pl.playlist.name.takeIf { it.isNotBlank() }?.let { key to it }
        }.toMap()
      }.getOrDefault(emptyMap())
    val hiddenChannels = podcastDao.getHiddenChannelKeysOnce().toHashSet()
    val nowMs = System.currentTimeMillis()
    val seen = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var retryableFailures = 0
    var succeeded = 0
    val cachedItems = mutableListOf<PodcastFeedItemEntity>()

    // 1. Followed real UC... channels via UULF Atom RSS (strictly newest -> oldest, zero Shorts)
    val followedChannels = showIds.filter { it.startsWith("UC") && it.length >= 16 }.take(20)
    followedChannels.forEach { channelId ->
      val uploads =
        runCatching { PodcastContentRepository.fetchLatestUploadsWithFallback(channelId, maxItems = 8) }
          .onFailure { err ->
            if (err is kotlinx.coroutines.CancellationException) throw err
            Timber.tag("NewEpisodesWorker").w(err, "Latest uploads sync failed for $channelId")
            retryableFailures++
          }
          .getOrDefault(emptyList())
      if (uploads.isEmpty()) return@forEach
      succeeded++
      val newestUploads = uploads.filter { it.durationSec == null || it.durationSec!! >= 360 }.take(8)
      // Prefer Room PlaylistEntity name (survives Backup & Restore), then prefs fallback.
      val channelDisplayName =
        roomPlaylistNames[channelId]
          ?: seen.getString("name_$channelId", null)?.takeIf { it.isNotBlank() }
          ?: "New episode"

      newestUploads.forEach { v ->
        val publishedMs =
          echo.music.iad1tya.utils.EpisodeDateFormatter.parseEpochMs(
            rawDate = v.uploadDate,
            timestampMs = v.uploadTimestampMs,
            nowMs = nowMs,
          ) ?: 0L
        cachedItems.add(
          PodcastFeedItemEntity(
            videoId = v.id,
            channelId = channelId,
            channelName = channelDisplayName,
            channelAvatarUrl = "",
            title = v.title,
            durationSec = v.durationSec ?: 0,
            thumbnailUrl = v.thumbnailUrl ?: "https://i.ytimg.com/vi/${v.id}/hqdefault.jpg",
            publishedAtMs = publishedMs,
            publishedLabel = v.uploadDate.orEmpty(),
            feedBucket = PodcastFeedItemEntity.BUCKET_FOLLOWED,
            seedEpisodeTitle = "",
            isVideoCandidate = true,
            languageHint = SpokenContentPurityGate.detectLanguageHint(v.title),
            cachedAtMs = nowMs,
          ),
        )
      }

      if (podcastStore.isNotifyEnabled(channelId)) {
        val ids = newestUploads.map { it.id }
        val known = seen.getStringSet(channelId, null)
        if (known == null) {
          seen.edit { putStringSet(channelId, ids.toSet()) }
        } else {
          val latest = newestUploads.firstOrNull { it.id !in known }
          if (latest != null && notifyNewEpisode(channelId, channelDisplayName, latest.title)) {
            seen.edit { putStringSet(channelId, known + ids) }
          }
        }
      }
    }

    // 2. Followed podcast playlists (`MPSP...` / `PL...`) via podcast -> playlist -> PL Atom RSS fallback
    val followed =
      db.playlistsByCreateDateAsc().first().filter { pl ->
        val rawBid = pl.playlist.browseId ?: return@filter false
        val key = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(rawBid)
        pl.playlist.bookmarkedAt != null &&
          key in showIds &&
          !echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(key)
      }
    followed.forEach { show ->
      val showId = show.playlist.browseId ?: return@forEach
      val episodes =
        runCatching {
          PodcastContentRepository.fetchPlaylistUpdatesWithFallback(
            playlistId = showId,
            showNameFallback = show.playlist.name,
            maxItems = 6,
          )
        }.getOrElse { err ->
          if (err is kotlinx.coroutines.CancellationException) throw err
          val appErr = echo.music.iad1tya.utils.AppError.from(err)
          Timber.tag("NewEpisodesWorker")
            .w(err, "Failed checking show=$showId [%s]", appErr.diagnosticCode)
          if (appErr.isRetryable) retryableFailures++
          return@forEach
        }
      if (episodes.isEmpty()) return@forEach
      succeeded++

      episodes.take(6).forEach { ep ->
        val publishedMs =
          echo.music.iad1tya.utils.EpisodeDateFormatter.parseEpochMs(
            rawDate = ep.publishedText,
            nowMs = nowMs,
          ) ?: 0L
        cachedItems.add(
          PodcastFeedItemEntity(
            videoId = ep.id,
            channelId = showId,
            channelName = show.playlist.name,
            channelAvatarUrl = show.playlist.thumbnailUrl.orEmpty(),
            title = ep.title,
            durationSec = ep.duration ?: 0,
            thumbnailUrl = ep.thumbnail.ifBlank { "https://i.ytimg.com/vi/${ep.id}/hqdefault.jpg" },
            publishedAtMs = publishedMs,
            publishedLabel = ep.publishedText.orEmpty(),
            feedBucket = PodcastFeedItemEntity.BUCKET_FOLLOWED,
            seedEpisodeTitle = "",
            isVideoCandidate = true,
            languageHint = SpokenContentPurityGate.detectLanguageHint(ep.title),
            cachedAtMs = nowMs,
          ),
        )
      }

      if (!podcastStore.isNotifyEnabled(showId)) return@forEach
      val ids = episodes.map { it.id }
      // Key seen notifications by canonical linked UC... channel (or stripped show ID) so MPSP & UC aliases never double-notify.
      val canonicalNotifyKey =
        echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(showId)
          ?: echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(showId)
      val known = seen.getStringSet(canonicalNotifyKey, null)
      if (known == null) {
        if (ids.isNotEmpty()) seen.edit { putStringSet(canonicalNotifyKey, ids.toSet()) }
        return@forEach
      }
      val latest = episodes.firstOrNull { it.id !in known } ?: return@forEach
      if (notifyNewEpisode(canonicalNotifyKey, show.playlist.name, latest.title)) {
        seen.edit { putStringSet(canonicalNotifyKey, known + ids) }
      }
    }

    // 3. Lightweight YouTube collaborative graph — skip heavy NewPipe scrapes on metered cellular!
    val isUnmetered =
      echo.music.iad1tya.podcast.AdaptiveAbrPolicy.isOnWifiOrUnmetered(applicationContext)
    val seenRelatedIds = cachedItems.map { it.videoId }.toHashSet()
    if (isUnmetered) {
      val followedSeedPairs =
        cachedItems
          .filter { it.feedBucket == PodcastFeedItemEntity.BUCKET_FOLLOWED }
          .distinctBy { it.channelId.ifBlank { it.channelName } }
          .take(4)
          .map { it.videoId to "Because you follow ${it.channelName.ifBlank { "this show" }}" }
      val playedSeedPairs =
        PodcastProgress.entries.value.values
          .filter { !it.isMislabelled && (it.positionMs >= 5 * 60_000L || it.finished) }
          .sortedByDescending { it.updatedAt }
          .take(3)
          .map { it.id to it.title }
      val seedPairs = (followedSeedPairs + playedSeedPairs).distinctBy { it.first }
      seedPairs.forEach { (seedId, seedLabel) ->
        val related =
          runCatching {
            PodcastContentRepository.loadRelatedVideos(videoId = seedId, maxItems = 10)
          }.getOrDefault(emptyList())
        related
          .filter { it.id.isNotBlank() && seenRelatedIds.add(it.id) }
          .filter { ep ->
            val artistName = ep.artists.firstOrNull()?.name.orEmpty()
            val artistId = ep.artists.firstOrNull()?.id.orEmpty()
            val chKey = artistId.ifBlank { artistName.lowercase() }
            chKey !in hiddenChannels && artistName.lowercase() !in hiddenChannels
          }
          .filter { ep ->
            SpokenContentPurityGate.evaluateEpisode(
              title = ep.title,
              description = ep.description.orEmpty(),
              durationSec = ep.duration,
            ).isClean
          }
          .take(10)
          .forEachIndexed { idx, ep ->
            cachedItems.add(
              PodcastFeedItemEntity(
                videoId = ep.id,
                channelId = ep.artists.firstOrNull()?.id.orEmpty(),
                channelName = ep.artists.firstOrNull()?.name.orEmpty(),
                channelAvatarUrl = "",
                title = ep.title,
                durationSec = ep.duration ?: 0,
                thumbnailUrl = ep.thumbnail.ifBlank { "https://i.ytimg.com/vi/${ep.id}/hqdefault.jpg" },
                publishedAtMs = nowMs - idx * 30_000L,
                publishedLabel = ep.publishedText.orEmpty(),
                feedBucket = PodcastFeedItemEntity.BUCKET_RELATED,
                seedEpisodeTitle = seedLabel,
                isVideoCandidate = true,
                languageHint = SpokenContentPurityGate.detectLanguageHint(ep.title),
                cachedAtMs = nowMs,
              ),
            )
          }
      }
    }

    if (cachedItems.isNotEmpty()) {
      podcastDao.upsertFeedItems(cachedItems)
      podcastDao.pruneStaleFeedItems(nowMs - 14L * 24 * 60 * 60_000L)
    }

    // 4. Piggyback background delta-sync (Wi-Fi + mobile data, skip optional warm in Battery Saver)
    val isPowerSave =
      runCatching {
        applicationContext.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true
      }.getOrDefault(false)
    if (!isPowerSave && !com.music.innertube.YouTube.cookie.isNullOrBlank()) {
      runCatching { SavedEpisodesStore.flushPendingWatchLaterOps(applicationContext) }
      runCatching {
        com.music.innertube.YouTube.subscriptionFeed(maxItems = 20, minDurationSec = 360).getOrNull()?.let { subRes ->
          val syncState = echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.readSyncState(applicationContext)
          val headId = subRes.items.firstOrNull()?.id
          if (subRes.items.isNotEmpty() && headId != syncState.feSubsHeadVideoId) {
            val subEntities =
              subRes.items.mapIndexed { idx, ep ->
                PodcastFeedItemEntity(
                  videoId = ep.id,
                  channelId = ep.artists.firstOrNull()?.id.orEmpty(),
                  channelName = ep.artists.firstOrNull()?.name.orEmpty(),
                  title = ep.title,
                  durationSec = ep.duration ?: 0,
                  thumbnailUrl = ep.thumbnail.ifBlank { "https://i.ytimg.com/vi/${ep.id}/hqdefault.jpg" },
                  publishedAtMs =
                    echo.music.iad1tya.utils.EpisodeDateFormatter.parseEpochMs(ep.publishedText, nowMs = nowMs)
                      ?: (nowMs - idx * 30_000L),
                  publishedLabel = ep.publishedText.orEmpty(),
                  feedBucket = PodcastFeedItemEntity.BUCKET_RELATED,
                  seedEpisodeTitle = "From your YouTube subscriptions",
                  isVideoCandidate = true,
                  languageHint = SpokenContentPurityGate.detectLanguageHint(ep.title),
                  cachedAtMs = nowMs,
                )
              }
            podcastDao.upsertFeedItems(subEntities)
            // Write ONLY worker-owned FeedSyncState so we never clobber user's scroll/filter/pin!
            echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.writeSyncState(
              context = applicationContext,
              state =
                syncState.copy(
                  feSubsHeadVideoId = headId,
                  feSubsContinuationToken = subRes.continuationToken,
                  lastDeltaCheckMs = nowMs,
                ),
            )
          }
        }
      }
      runCatching {
        com.music.innertube.YouTube.watchLaterVideos(maxItems = 150, minDurationSec = 360).getOrNull()?.let { wlRes ->
          if (wlRes.items.isNotEmpty()) {
            SavedEpisodesStore.mergeRemoteWatchLaterStatic(applicationContext, wlRes.items)
          }
        }
      }
    }
    // Pre-warm metadata JSON for the top 3 newest followed episodes on unmetered Wi-Fi only
    if (!isPowerSave && isUnmetered) {
      cachedItems
        .filter { it.feedBucket == PodcastFeedItemEntity.BUCKET_FOLLOWED }
        .sortedByDescending { it.publishedAtMs }
        .take(3)
        .forEach { ep ->
          runCatching {
            if (PodcastOfflineCache.read(applicationContext, ep.videoId) == null) {
              PodcastContentRepository.loadEnrichment(ep.videoId, ep.durationSec * 1000L)?.let { bundle ->
                PodcastOfflineCache.write(applicationContext, bundle)
              }
            }
          }
        }
    }

    return if (succeeded == 0 && retryableFailures > 0 && runAttemptCount < 3) {
      Result.retry()
    } else {
      Result.success()
    }
  }

  private fun notifyNewEpisode(showId: String, showName: String, episodeTitle: String): Boolean {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
          applicationContext,
          Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED
    ) {
      return false
    }
    val manager = applicationContext.getSystemService(NotificationManager::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      echo.music.iad1tya.playback.CadenceNotificationChannels.init(applicationContext)
    }
    val deepLinkUri =
      if (showId.startsWith("UC") && showId.length >= 16) {
        "https://cadenceplay.vercel.app/s/ch/$showId".toUri()
      } else {
        "https://music.youtube.com/playlist?list=$showId".toUri()
      }
    val intent =
      Intent(
        Intent.ACTION_VIEW,
        deepLinkUri,
        applicationContext,
        MainActivity::class.java,
      )
    val pending =
      PendingIntent.getActivity(
        applicationContext,
        showId.hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    manager.notify(
      showId.hashCode(),
      NotificationCompat.Builder(applicationContext, CHANNEL_ID)
        .setSmallIcon(echo.music.iad1tya.utils.IconUtils.getActiveNotificationIconRes(applicationContext))
        .setContentTitle(showName)
        .setContentText(episodeTitle)
        .setContentIntent(pending)
        .setAutoCancel(true)
        .build(),
    )
    return true
  }

  companion object {
    private const val WORK_NAME = "NewEpisodesWorker"
    private const val PREFS_NAME = "podcast_known_episodes"
    private const val CHANNEL_ID = echo.music.iad1tya.playback.CadenceNotificationChannels.NEW_EPISODES

    fun schedule(context: Context) {
      try {
        val request =
          PeriodicWorkRequestBuilder<NewEpisodesWorker>(6, TimeUnit.HOURS)
            .setInitialDelay(10, TimeUnit.MINUTES)
            .setConstraints(
              Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build(),
            )
            .setBackoffCriteria(
              androidx.work.BackoffPolicy.EXPONENTIAL,
              15,
              TimeUnit.MINUTES,
            )
            .build()
        WorkManager.getInstance(context)
          .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
      } catch (e: Exception) {
        Timber.e(e, "Failed to schedule NewEpisodesWorker")
      }
    }
  }
}
