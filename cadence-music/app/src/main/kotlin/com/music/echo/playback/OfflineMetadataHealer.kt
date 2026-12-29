package echo.music.iad1tya.playback

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.music.innertube.YouTube
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.db.entities.SongArtistMap
import echo.music.iad1tya.ui.utils.resize
import echo.music.iad1tya.utils.YTPlayerUtils
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Self-healing WorkManager job that automatically repairs downloaded or pinned songs stuck with
 * `"Unknown"` titles, `0:00` durations, missing artwork, or missing artist links — **without
 * re-downloading a single byte of audio**.
 */
class OfflineMetadataHealerWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  @EntryPoint
  @InstallIn(SingletonComponent::class)
  interface HealerEntryPoint {
    fun database(): MusicDatabase
  }

  override suspend fun doWork(): Result {
    val db =
      runCatching {
        EntryPointAccessors.fromApplication(applicationContext, HealerEntryPoint::class.java)
          .database()
      }.getOrNull() ?: return Result.retry()

    return echo.music.iad1tya.utils.runSuspendCatching {
      OfflineMetadataHealer.healNow(applicationContext, db)
      Result.success()
    }.getOrElse { err ->
      Timber.tag(TAG).w(err, "OfflineMetadataHealerWorker failed (attempt=$runAttemptCount)")
      if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
    }
  }

  companion object {
    private const val TAG = "OfflineMetadataHealer"
    private const val MAX_RETRY_ATTEMPTS = 3
    private const val UNIQUE_WORK_NAME = "offline_metadata_healer"

    fun enqueue(context: Context) {
      runCatching {
        val req =
          OneTimeWorkRequestBuilder<OfflineMetadataHealerWorker>()
            .setInitialDelay(2, java.util.concurrent.TimeUnit.MINUTES)
            .setConstraints(
              Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresBatteryNotLow(true)
                .build(),
            )
            .build()
        WorkManager.getInstance(context.applicationContext)
          .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP, req)
      }
    }
  }
}

object OfflineMetadataHealer {
  private const val TAG = "OfflineMetadataHealer"
  private const val BATCH_SIZE = 20

  suspend fun healNow(context: Context, database: MusicDatabase): Int =
    withContext(Dispatchers.IO) {
      val downloadedSongs = runCatching { database.downloadedSongsByCreateDateAsc().first() }.getOrNull().orEmpty()
      val broken =
        downloadedSongs.filter { s ->
          !s.song.isLocal &&
            (s.song.title.isBlank() ||
              s.song.title.equals("Unknown", ignoreCase = true) ||
              s.song.duration <= 0 ||
              s.song.thumbnailUrl.isNullOrBlank() ||
              s.artists.isEmpty())
        }
      if (broken.isEmpty()) return@withContext 0

      Timber.tag(TAG).i("Healing ${broken.size} downloaded songs missing metadata")
      var healedCount = 0

      broken.chunked(BATCH_SIZE).forEach { batch ->
        val ids = batch.map { it.id }
        val resolvedById =
          YouTube.queue(videoIds = ids).getOrNull()?.associateBy { it.id }.orEmpty()

        for (song in batch) {
          val item = resolvedById[song.id]
          if (item != null) {
            val cleanTitle =
              item.title.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }
                ?: song.song.title
            val cleanDuration =
              item.duration?.takeIf { it > 0 } ?: song.song.duration
            val cleanThumb =
              item.thumbnail.takeIf { it.isNotBlank() }?.resize(1200, 1200)
                ?: song.song.thumbnailUrl
            val cleanAlbum =
              item.album?.name?.takeIf { it.isNotBlank() } ?: song.song.albumName
            val cleanExplicit = song.song.explicit || item.explicit

            database.transaction {
              update(
                song.song.copy(
                  title = cleanTitle,
                  duration = cleanDuration,
                  thumbnailUrl = cleanThumb,
                  albumName = cleanAlbum,
                  explicit = cleanExplicit,
                ),
              )
              if (song.artists.isEmpty() && item.artists.isNotEmpty()) {
                item.artists.forEachIndexed { idx, ar ->
                  val artistId = ar.id?.takeIf { it.isNotBlank() } ?: "LA_${UUID.nameUUIDFromBytes(ar.name.toByteArray())}"
                  insert(ArtistEntity(id = artistId, name = ar.name))
                  insert(SongArtistMap(songId = song.id, artistId = artistId, position = idx))
                }
              }
            }
            if (!cleanThumb.isNullOrBlank()) {
              OfflineArtworkStore.pin(context, "song:${song.id}", cleanThumb)
            }
            healedCount++
          } else {
            // Single-item fallback via playerResponseForMetadata when queue() omits a videoId
            val details =
              YTPlayerUtils.playerResponseForMetadata(song.id, null)
                .getOrNull()
                ?.videoDetails ?: continue
            val cleanTitle =
              details.title?.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }
                ?: song.song.title
            val cleanDuration =
              details.lengthSeconds?.toIntOrNull()?.takeIf { it > 0 } ?: song.song.duration
            val cleanThumb =
              details.thumbnail?.thumbnails?.lastOrNull()?.url?.resize(1200, 1200)
                ?: song.song.thumbnailUrl
            database.transaction {
              update(
                song.song.copy(
                  title = cleanTitle,
                  duration = cleanDuration,
                  thumbnailUrl = cleanThumb,
                ),
              )
              val author = details.author?.takeIf { it.isNotBlank() }
              if (song.artists.isEmpty() && author != null) {
                val artistId =
                  details.channelId?.takeIf { it.isNotBlank() }
                    ?: "LA_${UUID.nameUUIDFromBytes(author.toByteArray())}"
                insert(ArtistEntity(id = artistId, name = author))
                insert(SongArtistMap(songId = song.id, artistId = artistId, position = 0))
              }
            }
            if (!cleanThumb.isNullOrBlank()) {
              OfflineArtworkStore.pin(context, "song:${song.id}", cleanThumb)
            }
            healedCount++
          }
        }
      }
      Timber.tag(TAG).i("Healed $healedCount / ${broken.size} downloaded songs")

      // Fallback: fill stubborn missing album names via MusicBrainz v2 (capped per run, rate-limited 1.1s)
      val maxMbLookups =
        echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.current.maxHealerLookupsPerRun
      if (maxMbLookups > 0 && echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.current.enableMusicBrainz) {
        val missingAlbum =
          downloadedSongs
            .filter { s ->
              !s.song.isLocal &&
                s.album?.title.isNullOrBlank() &&
                s.song.albumName.isNullOrBlank() &&
                s.song.title.isNotBlank() &&
                !s.song.title.equals("Unknown", ignoreCase = true) &&
                s.artists.isNotEmpty()
            }
            .take(maxMbLookups)
        for (song in missingAlbum) {
          val mb =
            echo.music.iad1tya.data.sources.metadata.MetadataEnrichmentRepository.getTrackMetadata(
              songId = song.id,
              title = song.song.title,
              artist = song.artists.joinToString(", ") { it.name },
              durationMs = song.song.duration.takeIf { it > 0 }?.times(1000L),
              isLocal = song.song.isLocal,
            ) ?: continue
          val albumTitle = mb.albumTitle?.takeIf { it.isNotBlank() } ?: continue
          database.transaction {
            update(song.song.copy(albumName = albumTitle))
          }
          healedCount++
        }
      }

      healedCount
    }
}
