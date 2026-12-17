package com.oshostream.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncDao {
  @Query("SELECT * FROM sync_outbox ORDER BY updatedAt ASC")
  suspend fun getPendingOutbox(): List<SyncOutboxEntity>

  @Query("SELECT COUNT(*) FROM sync_outbox") fun observePendingOutboxCount(): Flow<Int>

  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertOutbox(item: SyncOutboxEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertOutboxList(items: List<SyncOutboxEntity>)

  @Query("DELETE FROM sync_outbox WHERE outboxKey IN (:keys)")
  suspend fun deleteOutboxKeysRaw(keys: List<String>)

  suspend fun deleteOutboxKeys(keys: List<String>) {
    if (keys.isEmpty()) return
    keys.distinct().chunked(SQLITE_IN_BATCH_SIZE).forEach { batch -> deleteOutboxKeysRaw(batch) }
  }

  @Query("DELETE FROM sync_outbox") suspend fun clearOutbox()

  @Query("SELECT * FROM series_playback_prefs")
  suspend fun getAllSeriesPlaybackPrefsList(): List<SeriesPlaybackPrefsEntity>

  @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, positionOrder ASC")
  suspend fun getAllPlaylistTracksList(): List<PlaylistTrackEntity>

  @Query("SELECT * FROM disliked_recommendations")
  suspend fun getDislikedEntitiesList(): List<DislikedRecommendationEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProgressList(items: List<PlaybackProgressEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun saveSeriesList(items: List<SavedSeriesEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun followChannelList(items: List<FollowedChannelEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBookmarks(items: List<BookmarkEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPlaylists(items: List<CustomPlaylistEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun pinItems(items: List<PinnedLibraryItemEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSeriesPlaybackPrefsList(items: List<SeriesPlaybackPrefsEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertUserGenreWeights(items: List<UserGenreWeightEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun dismissRecommendationList(items: List<DislikedRecommendationEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSearchHistoryList(items: List<SearchHistoryEntity>)

  @Query("DELETE FROM playback_progress") suspend fun clearAllProgress()

  @Query("DELETE FROM saved_series") suspend fun clearSavedSeries()

  @Query("DELETE FROM followed_channels") suspend fun clearFollowedChannels()

  @Query("DELETE FROM bookmarks") suspend fun clearAllBookmarks()

  @Query("DELETE FROM playlist_tracks") suspend fun clearPlaylistTracks()

  @Query("DELETE FROM custom_playlists") suspend fun clearCustomPlaylists()

  @Query("DELETE FROM pinned_library_items") suspend fun clearPinnedItems()

  @Query("DELETE FROM user_genre_weights") suspend fun clearUserGenreWeights()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun enqueueYouTubeFeedback(item: YouTubeFeedbackQueueEntity): Long

  @Query("SELECT * FROM youtube_feedback_queue ORDER BY createdAt ASC LIMIT :limit")
  suspend fun getPendingYouTubeFeedback(limit: Int = 25): List<YouTubeFeedbackQueueEntity>

  @Query("DELETE FROM youtube_feedback_queue WHERE id IN (:ids)")
  suspend fun deleteYouTubeFeedbackByIdsRaw(ids: List<Long>)

  suspend fun deleteYouTubeFeedbackByIds(ids: List<Long>) {
    if (ids.isEmpty()) return
    ids.distinct().chunked(SQLITE_IN_BATCH_SIZE).forEach { batch ->
      deleteYouTubeFeedbackByIdsRaw(batch)
    }
  }

  @Query("UPDATE youtube_feedback_queue SET attempts = attempts + 1 WHERE id = :id")
  suspend fun incrementYouTubeFeedbackAttempt(id: Long)

  @Query("DELETE FROM youtube_feedback_queue") suspend fun clearYouTubeFeedbackQueue()
}
