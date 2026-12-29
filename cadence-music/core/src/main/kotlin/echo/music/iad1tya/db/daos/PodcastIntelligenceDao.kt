package echo.music.iad1tya.db.daos

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import echo.music.iad1tya.db.entities.HiddenPodcastChannelEntity
import echo.music.iad1tya.db.entities.PodcastFeedItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PodcastIntelligenceDao {
  @Query(
    """
    SELECT * FROM podcast_feed_items
    ORDER BY publishedAtMs DESC, cachedAtMs DESC
    LIMIT :limit
    """,
  )
  fun observeFeedItems(limit: Int = 120): Flow<List<PodcastFeedItemEntity>>

  @Query(
    """
    SELECT * FROM podcast_feed_items
    WHERE feedBucket = 'FOLLOWED'
    ORDER BY publishedAtMs DESC, cachedAtMs DESC
    LIMIT :limit
    """,
  )
  fun observeFollowedFeedItems(limit: Int = 60): Flow<List<PodcastFeedItemEntity>>

  @Query(
    """
    SELECT * FROM podcast_feed_items
    WHERE feedBucket = 'RELATED'
    ORDER BY cachedAtMs DESC, publishedAtMs DESC
    LIMIT :limit
    """,
  )
  fun observeRelatedFeedItems(limit: Int = 40): Flow<List<PodcastFeedItemEntity>>

  @Query(
    """
    SELECT * FROM podcast_feed_items
    WHERE feedBucket = 'DISCOVER'
    ORDER BY publishedAtMs DESC, cachedAtMs DESC
    LIMIT :limit
    """,
  )
  fun observeDiscoverFeedItems(limit: Int = 40): Flow<List<PodcastFeedItemEntity>>

  @Query("SELECT * FROM podcast_feed_items ORDER BY publishedAtMs DESC LIMIT :limit")
  suspend fun getFeedItemsOnce(limit: Int = 120): List<PodcastFeedItemEntity>

  @Query("SELECT channelKey FROM hidden_podcast_channels")
  fun observeHiddenChannelKeys(): Flow<List<String>>

  @Query("SELECT channelKey FROM hidden_podcast_channels")
  suspend fun getHiddenChannelKeysOnce(): List<String>

  @Query("SELECT * FROM hidden_podcast_channels ORDER BY hiddenAtMs DESC")
  fun observeHiddenChannels(): Flow<List<HiddenPodcastChannelEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFeedItems(items: List<PodcastFeedItemEntity>)

  @Query("DELETE FROM podcast_feed_items WHERE feedBucket = :bucket")
  suspend fun clearBucket(bucket: String)

  @Query("DELETE FROM podcast_feed_items WHERE feedBucket = 'FOLLOWED' AND channelId IN (:channelKeys)")
  suspend fun deleteFollowedItemsByChannelKeys(channelKeys: List<String>)

  @Query("DELETE FROM podcast_feed_items WHERE feedBucket = 'FOLLOWED' AND channelId NOT IN (:activeKeys)")
  suspend fun deleteFollowedItemsNotIn(activeKeys: List<String>)

  @Query("DELETE FROM podcast_feed_items WHERE cachedAtMs < :cutoffMs")
  suspend fun pruneStaleFeedItems(cutoffMs: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun hideChannel(entity: HiddenPodcastChannelEntity)

  @Query("DELETE FROM hidden_podcast_channels WHERE channelKey = :channelKey")
  suspend fun unhideChannel(channelKey: String)
}
