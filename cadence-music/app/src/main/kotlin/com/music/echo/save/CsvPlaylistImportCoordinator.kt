package echo.music.iad1tya.save

import com.music.innertube.YouTube
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_SONG
import com.music.innertube.models.SongItem
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.utils.runSuspendCatching
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Result summary for CSV / external playlist import (never fakes 100% success!). */
data class CsvImportSummary(
  val totalRows: Int,
  val matchedCount: Int,
  val unmatchedCount: Int,
) {
  fun toastMessage(destinationLabel: String): String =
    when {
      matchedCount == 0 -> "No matching songs found ($totalRows skipped)"
      unmatchedCount > 0 -> "Imported $matchedCount/$totalRows songs to $destinationLabel ($unmatchedCount unmatched)"
      else -> "Imported $matchedCount songs to $destinationLabel"
    }
}

/**
 * Extracted from legacy `AddToPlaylistDialogOnline.kt` specifically for `.csv` playlist imports
 * in `BackupAndRestore.kt`. Fixes silent `0/N` fake toasts and prevents clobbering existing
 * Room `SongEntity` metadata on like.
 */
object CsvPlaylistImportCoordinator {
  suspend fun importSongsToPlaylist(
    database: MusicDatabase,
    songs: List<Song>,
    targetPlaylist: Playlist,
    onProgress: (Int) -> Unit = {},
  ): CsvImportSummary =
    withContext(Dispatchers.IO) {
      if (songs.isEmpty()) return@withContext CsvImportSummary(0, 0, 0)
      var matched = 0
      var unmatched = 0
      val matchedIds = mutableListOf<String>()

      songs.forEachIndexed { idx, song ->
        val query = "${song.song.title} ${song.artists.joinToString(" ") { it.name }}".trim()
        val found =
          runSuspendCatching {
            val res = YouTube.search(query, FILTER_SONG).getOrNull()
            res?.items?.filterIsInstance<SongItem>()?.firstOrNull()
          }.getOrNull()

        if (found != null) {
          val meta = found.toMediaMetadata()
          runCatching {
            database.withTransaction { insert(meta) }
            matchedIds.add(found.id)
            matched++
          }.onFailure {
            Timber.w(it, "CSV import insert failed for ${found.id}")
            unmatched++
          }
        } else {
          unmatched++
        }
        onProgress(((idx + 1) * 100) / songs.size)
      }

      if (matchedIds.isNotEmpty()) {
        runCatching {
          database.addSongToPlaylist(targetPlaylist, matchedIds)
        }.onFailure {
          Timber.w(it, "CSV import addSongToPlaylist failed")
        }
      }
      CsvImportSummary(songs.size, matched, unmatched)
    }

  suspend fun importSongsToLiked(
    database: MusicDatabase,
    songs: List<Song>,
    onProgress: (Int) -> Unit = {},
  ): CsvImportSummary =
    withContext(Dispatchers.IO) {
      if (songs.isEmpty()) return@withContext CsvImportSummary(0, 0, 0)
      var matched = 0
      var unmatched = 0
      val now = LocalDateTime.now()

      songs.forEachIndexed { idx, song ->
        val query = "${song.song.title} ${song.artists.joinToString(" ") { it.name }}".trim()
        val found =
          runSuspendCatching {
            val res = YouTube.search(query, FILTER_SONG).getOrNull()
            res?.items?.filterIsInstance<SongItem>()?.firstOrNull()
          }.getOrNull()

        if (found != null) {
          val meta = found.toMediaMetadata()
          runCatching {
            database.withTransaction {
              val existing = database.song(found.id).firstOrNull()?.song
              if (existing == null) {
                insert(meta)
                database.song(found.id).firstOrNull()?.song?.let { ins ->
                  update(ins.copy(liked = true, likedDate = now, inLibrary = ins.inLibrary ?: now))
                }
              } else {
                // Safe copy — never clobbers totalPlayTime, isDownloaded, lyricsOffset, etc.!
                update(
                  existing.copy(
                    liked = true,
                    likedDate = existing.likedDate ?: now,
                    inLibrary = existing.inLibrary ?: now,
                  ),
                )
              }
            }
            matched++
          }.onFailure {
            Timber.w(it, "CSV liked import failed for ${found.id}")
            unmatched++
          }
        } else {
          unmatched++
        }
        onProgress(((idx + 1) * 100) / songs.size)
      }
      CsvImportSummary(songs.size, matched, unmatched)
    }
}
