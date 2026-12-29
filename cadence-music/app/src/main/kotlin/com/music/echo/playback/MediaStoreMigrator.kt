package echo.music.iad1tya.playback

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.SimpleCache
import echo.music.iad1tya.constants.MediaStoreMigratedKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.PinnedDownloadEntity
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Idempotent, crash-safe migration from legacy two-folder cache (`filesDir/exoplayer` +
 * `filesDir/download`) into the unified `filesDir/media_store` + Room `pinned_download` registry.
 *
 * Also pins HD artwork for already-downloaded songs and schedules [OfflineMetadataHealerWorker] so
 * legacy `"Unknown" / 0:00` rows repair automatically without re-downloading audio bytes.
 */
object MediaStoreMigrator {
  private const val TAG = "MediaStoreMigrator"
  private const val PIN_MIRROR_FILE = "_pinned_ids.txt"

  fun readPinnedMirror(mediaStoreDir: File): Set<String> =
    runCatching {
      // Prefer the new location outside media_store/ so quarantine never orphans the mirror.
      val filesDir = mediaStoreDir.parentFile
      val primary = filesDir?.let { File(it, PIN_MIRROR_FILE) }
      val legacy = File(mediaStoreDir, PIN_MIRROR_FILE)
      val source =
        when {
          primary?.isFile == true -> primary
          legacy.isFile -> legacy
          else -> return emptySet()
        }
      source.readLines().mapNotNull { it.trim().takeIf(String::isNotEmpty) }.toSet()
    }.getOrDefault(emptySet())

  fun writePinnedMirror(context: Context, ids: Set<String>) {
    runCatching {
      val target = File(context.applicationContext.filesDir, PIN_MIRROR_FILE)
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(target, ids.joinToString("\n"))
    }
  }

  suspend fun runIfNeeded(
    context: Context,
    database: MusicDatabase,
    mediaStore: SimpleCache,
    onPinnedSetUpdated: (Set<String>) -> Unit,
  ) = withContext(Dispatchers.IO) {
    // Always sync pin mirror from Room on cold start so evictor stays exact.
    val existingPinned = runCatching { database.pinnedDownloadDao.getAllIdsBlocking().toSet() }.getOrDefault(emptySet())
    if (existingPinned.isNotEmpty()) {
      writePinnedMirror(context, existingPinned)
      onPinnedSetUpdated(existingPinned)
    }

    val alreadyMigrated = context.dataStore.get(MediaStoreMigratedKey, false)
    if (alreadyMigrated) {
      OfflineMetadataHealerWorker.enqueue(context)
      return@withContext
    }

    Timber.tag(TAG).i("Running one-time unified media_store migration")
    val legacyDownloadSongs =
      runCatching { database.downloadedSongsByCreateDateAsc().first() }.getOrDefault(emptyList())

    val newPins = mutableListOf<PinnedDownloadEntity>()
    val now = System.currentTimeMillis()
    legacyDownloadSongs.forEachIndexed { idx, song ->
      val length =
        ContentMetadata.getContentLength(mediaStore.getContentMetadata(song.id))
          .takeIf { it > 0L }
          ?: song.format?.contentLength
          ?: 0L
      newPins.add(
        PinnedDownloadEntity(
          mediaId = song.id,
          collectionType = PinnedDownloadEntity.TYPE_SONG,
          source = PinnedDownloadEntity.SOURCE_YOUTUBE,
          pinnedBitrateBps = song.format?.bitrate ?: 0,
          targetQuality = "HIGH",
          needsQualityUpgrade = false,
          contentLength = length,
          pinnedAtMs = now,
          isAutoDownload = false,
          downloadOrder = idx,
        ),
      )
      song.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { thumb ->
        OfflineArtworkStore.pin(context, "song:${song.id}", thumb)
      }
    }

    if (newPins.isNotEmpty()) {
      runCatching { database.pinnedDownloadDao.upsertAll(newPins) }
      val merged = existingPinned + newPins.map { it.mediaId }
      writePinnedMirror(context, merged)
      onPinnedSetUpdated(merged)
    }

    context.dataStore.edit { it[MediaStoreMigratedKey] = true }
    OfflineMetadataHealerWorker.enqueue(context)
    Timber.tag(TAG).i("Unified media_store migration done (pins=${newPins.size})")
  }
}
