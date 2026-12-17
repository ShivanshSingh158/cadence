package com.oshostream.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChannelFeedDao {
  @Query("SELECT * FROM followed_channels ORDER BY followedAt DESC")
  fun observeFollowedChannels(): Flow<List<FollowedChannelEntity>>

  @Query("SELECT * FROM followed_channels ORDER BY followedAt DESC")
  suspend fun getFollowedChannelsList(): List<FollowedChannelEntity>

  @Query("SELECT * FROM followed_channels WHERE channelId = :channelId LIMIT 1")
  suspend fun getFollowedChannel(channelId: String): FollowedChannelEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun followChannel(channel: FollowedChannelEntity)

  @Query("DELETE FROM followed_channels WHERE channelId = :channelId")
  suspend fun unfollowChannel(channelId: String)

  @Query("SELECT * FROM channel_feed_items ORDER BY discoveredAt DESC LIMIT 120")
  fun observeChannelFeedItems(): Flow<List<ChannelFeedItemEntity>>

  @Query("SELECT COUNT(*) FROM channel_feed_items WHERE isSeen = 0")
  fun observeUnseenFeedCount(): Flow<Int>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertChannelFeedItems(items: List<ChannelFeedItemEntity>)

  @Query("UPDATE channel_feed_items SET isSeen = 1") suspend fun markAllFeedItemsSeen()

  @Query("UPDATE channel_feed_items SET isSeen = 1 WHERE channelId = :channelId")
  suspend fun markChannelFeedSeen(channelId: String)

  @Query("DELETE FROM channel_feed_items WHERE channelId = :channelId")
  suspend fun deleteFeedForChannel(channelId: String)

  @Query("SELECT * FROM channel_feed_items ORDER BY discoveredAt DESC LIMIT :limit")
  suspend fun getChannelFeedItemsList(limit: Int = 80): List<ChannelFeedItemEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDiscoveredChannels(channels: List<DiscoveredChannelEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDiscoveredChannel(channel: DiscoveredChannelEntity)

  @Query("SELECT * FROM discovered_channels WHERE channelHandle = :handle LIMIT 1")
  suspend fun getDiscoveredChannelByHandle(handle: String): DiscoveredChannelEntity?

  @Query("SELECT * FROM discovered_channels LIMIT 1000")
  suspend fun getAllDiscoveredChannels(): List<DiscoveredChannelEntity>

  @Query(
    "SELECT * FROM discovered_channels WHERE slopScore <= :maxSlopScore ORDER BY subscriberCount DESC, lastCheckedAt DESC LIMIT :limit"
  )
  suspend fun getCleanDiscoveredChannels(
    maxSlopScore: Float = 0.25f,
    limit: Int = 40,
  ): List<DiscoveredChannelEntity>

  @Query("DELETE FROM discovered_channels WHERE channelHandle IN (:handles)")
  suspend fun deleteDiscoveredChannelsByHandlesRaw(handles: List<String>)

  suspend fun deleteDiscoveredChannelsByHandles(handles: List<String>) {
    if (handles.isEmpty()) return
    handles.distinct().chunked(SQLITE_IN_BATCH_SIZE).forEach { batch ->
      deleteDiscoveredChannelsByHandlesRaw(batch)
    }
  }

  @Query(
    "SELECT * FROM discovered_channels WHERE channelName LIKE '%' || :q || '%' OR channelHandle LIKE '%' || :q || '%' ORDER BY subscriberCount DESC LIMIT :limit"
  )
  suspend fun searchDiscoveredChannels(q: String, limit: Int = 8): List<DiscoveredChannelEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDiscoveredShows(items: List<DiscoveredShowEntity>)

  @Query(
    "SELECT * FROM discovered_shows ORDER BY affinityScore DESC, lastUpdatedAtMs DESC LIMIT :limit"
  )
  suspend fun getDiscoveredShows(limit: Int = 80): List<DiscoveredShowEntity>

  @Query(
    "SELECT * FROM discovered_shows WHERE parentChannelSlug = :channelSlug ORDER BY episodeCount DESC"
  )
  suspend fun getShowsForChannel(channelSlug: String): List<DiscoveredShowEntity>

  @Query(
    "SELECT * FROM discovered_shows WHERE title LIKE '%' || :query || '%' OR topicTagsCsv LIKE '%' || :query || '%' OR parentChannelName LIKE '%' || :query || '%' ORDER BY affinityScore DESC LIMIT :limit"
  )
  suspend fun searchDiscoveredShows(query: String, limit: Int = 20): List<DiscoveredShowEntity>

  @Query("DELETE FROM discovered_shows WHERE playlistSlug IN (:slugs)")
  suspend fun deleteDiscoveredShowsBySlugsRaw(slugs: List<String>)

  suspend fun deleteDiscoveredShowsBySlugs(slugs: List<String>) {
    if (slugs.isEmpty()) return
    slugs.distinct().chunked(SQLITE_IN_BATCH_SIZE).forEach { batch ->
      deleteDiscoveredShowsBySlugsRaw(batch)
    }
  }
}
