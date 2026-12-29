package echo.music.iad1tya.generate

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import echo.music.iad1tya.constants.SmartShuffleHistoryBackfilledKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.SongPlayStatsEntity
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * One-time, idempotent backfill from the existing `event` table into `song_play_stats`.
 *
 * Gives Smart Shuffle immediate warm-start personalization using old listening history with
 * zero Room schema migration risk.
 */
@Singleton
class TasteHistoryBackfill
@Inject
constructor(
  private val database: MusicDatabase,
  private val songPlayStatsRepository: SongPlayStatsRepository,
  private val dataStore: DataStore<Preferences>,
) {
  private val mutex = Mutex()

  suspend fun runIfNeeded() =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        try {
          val alreadyDone =
            runCatching { dataStore.data.first()[SmartShuffleHistoryBackfilledKey] ?: false }
              .getOrDefault(false)
          if (alreadyDone) return@withLock

          val events = database.events().firstOrNull().orEmpty()
          if (events.isNotEmpty()) {
            val zone = ZoneId.systemDefault()
            val grouped = HashMap<String, SongPlayStatsEntity>()

            for (entry in events) {
              val song = entry.song.song
              val title = song.title.trim()
              if (title.isBlank()) continue
              val artist = entry.song.artists.joinToString(", ") { it.name }.trim()
              val key = trackKeyOf(title, artist)
              val playTimeMs = entry.event.playTime.coerceAtLeast(0L)
              val playedAtMs =
                runCatching { entry.event.timestamp.atZone(zone).toInstant().toEpochMilli() }
                  .getOrDefault(0L)
              val countsAsPlay = playTimeMs >= COMPLETED_EVENT_MIN_MS

              val prev = grouped[key]
              grouped[key] =
                if (prev != null) {
                  prev.copy(
                    videoId = prev.videoId ?: song.id.takeIf { it.isNotBlank() },
                    artworkUrl = prev.artworkUrl ?: song.thumbnailUrl,
                    totalPlayTimeMs = prev.totalPlayTimeMs + playTimeMs,
                    playCount = prev.playCount + if (countsAsPlay) 1 else 0,
                    lastPlayedAtMillis = maxOf(prev.lastPlayedAtMillis, playedAtMs),
                  )
                } else {
                  SongPlayStatsEntity(
                    trackKey = key,
                    title = title,
                    artist = artist,
                    videoId = song.id.takeIf { it.isNotBlank() },
                    artworkUrl = song.thumbnailUrl,
                    totalPlayTimeMs = playTimeMs,
                    playCount = if (countsAsPlay) 1 else 0,
                    skipCount = 0,
                    lastPlayedAtMillis = playedAtMs,
                  )
                }
            }

            if (grouped.isNotEmpty()) {
              songPlayStatsRepository.mergeBackfilledStats(grouped.values.toList())
              Timber.i("TasteHistoryBackfill merged %d tracks from event history", grouped.size)
            }
          }

          dataStore.edit { prefs -> prefs[SmartShuffleHistoryBackfilledKey] = true }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Timber.w(e, "TasteHistoryBackfill failed; will retry on next launch")
        }
      }
    }

  private companion object {
    const val COMPLETED_EVENT_MIN_MS = 60_000L
  }
}
