package com.oshostream.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

internal const val SQLITE_IN_BATCH_SIZE = 500

@Dao
interface ProgressDao {
  @Query("SELECT * FROM playback_progress ORDER BY lastPlayedAt DESC LIMIT 100")
  fun observeContinueListening(): Flow<List<PlaybackProgressEntity>>

  @Query("SELECT * FROM playback_progress")
  fun observeAllProgress(): Flow<List<PlaybackProgressEntity>>

  @Query("SELECT * FROM playback_progress ORDER BY lastPlayedAt DESC")
  suspend fun getAllProgressList(): List<PlaybackProgressEntity>

  @Query("SELECT * FROM playback_progress WHERE episodeSlug = :slug LIMIT 1")
  suspend fun getProgress(slug: String): PlaybackProgressEntity?

  @Query("SELECT * FROM playback_progress ORDER BY lastPlayedAt DESC LIMIT 1")
  suspend fun getMostRecentProgress(): PlaybackProgressEntity?

  @Query("SELECT * FROM playback_progress ORDER BY lastPlayedAt DESC LIMIT :limit")
  suspend fun getRecentProgress(limit: Int): List<PlaybackProgressEntity>

  @Query("SELECT EXISTS(SELECT 1 FROM playback_progress LIMIT 1)")
  suspend fun hasAnyProgress(): Boolean

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProgress(progress: PlaybackProgressEntity)

  @Query("DELETE FROM playback_progress WHERE episodeSlug = :slug")
  suspend fun deleteProgress(slug: String)

  @Query("SELECT * FROM bookmarks WHERE episodeSlug = :slug ORDER BY timestampMs ASC")
  fun observeBookmarksForEpisode(slug: String): Flow<List<BookmarkEntity>>

  @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
  fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

  @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
  suspend fun getAllBookmarksList(): List<BookmarkEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBookmark(bookmark: BookmarkEntity)

  @Query("DELETE FROM bookmarks WHERE id = :id") suspend fun deleteBookmark(id: Long)

  @Query("UPDATE bookmarks SET note = :note WHERE id = :id")
  suspend fun updateBookmarkNote(id: Long, note: String)

  @Query("SELECT * FROM downloads ORDER BY downloadedAt DESC")
  fun observeAllDownloads(): Flow<List<DownloadEntity>>

  @Query("SELECT * FROM downloads WHERE episodeSlug = :slug LIMIT 1")
  suspend fun getDownload(slug: String): DownloadEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDownload(download: DownloadEntity)

  @Query("UPDATE downloads SET waveformPeaksCsv = :peaksCsv WHERE episodeSlug = :slug")
  suspend fun updateDownloadWaveform(slug: String, peaksCsv: String)

  @Query("UPDATE downloads SET localVideoPath = :videoPath WHERE episodeSlug = :slug")
  suspend fun updateDownloadVideoPath(slug: String, videoPath: String?)

  @Query("DELETE FROM downloads WHERE episodeSlug = :slug") suspend fun deleteDownload(slug: String)

  @Query(
    "SELECT * FROM downloads WHERE episodeTitle LIKE '%' || :q || '%' OR seriesTitle LIKE '%' || :q || '%' ORDER BY downloadedAt DESC LIMIT 25"
  )
  suspend fun searchDownloadsForAuto(q: String): List<DownloadEntity>

  @Query("SELECT * FROM downloads ORDER BY downloadedAt DESC")
  suspend fun getAllDownloadsList(): List<DownloadEntity>
}
