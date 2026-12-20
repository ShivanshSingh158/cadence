package com.oshostream.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BanditDao {
  @Query("SELECT * FROM home_feed_cache WHERE cacheKey = :key LIMIT 1")
  suspend fun getHomeFeedCache(key: String): HomeFeedCacheEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertHomeFeedCache(cache: HomeFeedCacheEntity)

  @Query("DELETE FROM home_feed_cache") suspend fun clearHomeFeedCache()

  @Query("SELECT * FROM listening_events ORDER BY recordedAt DESC LIMIT 300")
  fun observeListeningEvents(): Flow<List<ListeningEventEntity>>

  @Query("SELECT * FROM listening_events ORDER BY recordedAt DESC LIMIT 300")
  suspend fun getListeningEvents(): List<ListeningEventEntity>

  @Query("SELECT EXISTS(SELECT 1 FROM listening_events LIMIT 1)")
  suspend fun hasAnyListeningEvent(): Boolean

  @Query("SELECT * FROM listening_events ORDER BY recordedAt DESC LIMIT :limit")
  suspend fun getRecentListeningEvents(limit: Int): List<ListeningEventEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertListeningEvent(event: ListeningEventEntity)

  @Query("SELECT * FROM listening_events ORDER BY recordedAt DESC LIMIT :limit")
  suspend fun getListeningEventsExpanded(limit: Int = 1000): List<ListeningEventEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertListeningEvents(items: List<ListeningEventEntity>)

  @Query("SELECT * FROM disliked_recommendations")
  fun observeDislikedRecommendations(): Flow<List<DislikedRecommendationEntity>>

  @Query("SELECT targetKey FROM disliked_recommendations")
  suspend fun getDislikedKeys(): List<String>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun dismissRecommendation(item: DislikedRecommendationEntity)

  @Query("DELETE FROM disliked_recommendations WHERE targetKey = :targetKey")
  suspend fun restoreRecommendation(targetKey: String)

  @Query("DELETE FROM disliked_recommendations") suspend fun clearDislikedRecommendations()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertRelatedEdges(edges: List<YouTubeRelatedEntity>)

  @Query(
    "SELECT * FROM youtube_related_graph WHERE sourceVideoId IN (:sourceVideoIds) ORDER BY discoveredAt DESC, viewCount DESC LIMIT :limit"
  )
  suspend fun getRelatedEdgesForSourcesRaw(
    sourceVideoIds: List<String>,
    limit: Int = 80,
  ): List<YouTubeRelatedEntity>

  suspend fun getRelatedEdgesForSources(
    sourceVideoIds: List<String>,
    limit: Int = 80,
  ): List<YouTubeRelatedEntity> {
    if (sourceVideoIds.isEmpty()) return emptyList()
    if (sourceVideoIds.size <= SQLITE_IN_BATCH_SIZE) {
      return getRelatedEdgesForSourcesRaw(sourceVideoIds, limit)
    }
    return sourceVideoIds
      .distinct()
      .chunked(SQLITE_IN_BATCH_SIZE)
      .flatMap { batch -> getRelatedEdgesForSourcesRaw(batch, limit) }
      .sortedWith(
        compareByDescending<YouTubeRelatedEntity> { it.discoveredAt }
          .thenByDescending { it.viewCount }
      )
      .take(limit)
  }

  @Query(
    "SELECT * FROM youtube_related_graph ORDER BY discoveredAt DESC, viewCount DESC LIMIT :limit"
  )
  suspend fun getAllRelatedEdges(limit: Int = 140): List<YouTubeRelatedEntity>

  @Query("SELECT COUNT(*) FROM youtube_related_graph WHERE sourceVideoId = :sourceVideoId")
  suspend fun countRelatedEdgesForSource(sourceVideoId: String): Int

  @Query("DELETE FROM youtube_related_graph WHERE edgeKey IN (:edgeKeys)")
  suspend fun deleteRelatedEdgesByKeysRaw(edgeKeys: List<String>)

  suspend fun deleteRelatedEdgesByKeys(edgeKeys: List<String>) {
    if (edgeKeys.isEmpty()) return
    edgeKeys.distinct().chunked(SQLITE_IN_BATCH_SIZE).forEach { batch ->
      deleteRelatedEdgesByKeysRaw(batch)
    }
  }

  @Query("SELECT * FROM recommendation_impressions LIMIT 2000")
  suspend fun getAllImpressions(): List<RecommendationImpressionEntity>

  @Query("SELECT * FROM recommendation_impressions WHERE shelfId = :shelfId LIMIT 500")
  suspend fun getImpressionsForShelf(shelfId: String): List<RecommendationImpressionEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertImpressions(items: List<RecommendationImpressionEntity>)

  @Query(
    "UPDATE recommendation_impressions SET engagedAt = :engagedAt, cooldownUntilAt = NULL WHERE itemKey = :itemKey"
  )
  suspend fun markImpressionEngaged(itemKey: String, engagedAt: Long = System.currentTimeMillis())

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertEntityEdges(edges: List<EntityEdgeEntity>)

  @Query("SELECT * FROM entity_edges WHERE itemKey IN (:itemKeys)")
  suspend fun getEntitiesForItemsRaw(itemKeys: List<String>): List<EntityEdgeEntity>

  suspend fun getEntitiesForItems(itemKeys: List<String>): List<EntityEdgeEntity> {
    if (itemKeys.isEmpty()) return emptyList()
    if (itemKeys.size <= SQLITE_IN_BATCH_SIZE) return getEntitiesForItemsRaw(itemKeys)
    return itemKeys.distinct().chunked(SQLITE_IN_BATCH_SIZE).flatMap { batch ->
      getEntitiesForItemsRaw(batch)
    }
  }

  @Query(
    "SELECT * FROM entity_edges WHERE entityKey IN (:entityKeys) ORDER BY confidence DESC, updatedAt DESC LIMIT :limit"
  )
  suspend fun getItemsForEntitiesRaw(
    entityKeys: List<String>,
    limit: Int = 80,
  ): List<EntityEdgeEntity>

  suspend fun getItemsForEntities(
    entityKeys: List<String>,
    limit: Int = 80,
  ): List<EntityEdgeEntity> {
    if (entityKeys.isEmpty()) return emptyList()
    if (entityKeys.size <= SQLITE_IN_BATCH_SIZE) return getItemsForEntitiesRaw(entityKeys, limit)
    return entityKeys
      .distinct()
      .chunked(SQLITE_IN_BATCH_SIZE)
      .flatMap { batch -> getItemsForEntitiesRaw(batch, limit) }
      .sortedWith(
        compareByDescending<EntityEdgeEntity> { it.confidence }.thenByDescending { it.updatedAt }
      )
      .take(limit)
  }

  @Query("SELECT * FROM entity_edges ORDER BY updatedAt DESC LIMIT :limit")
  suspend fun getRecentEntityEdges(limit: Int = 200): List<EntityEdgeEntity>

  @Query(
    "DELETE FROM entity_edges WHERE entityLabel LIKE '%geeta%' COLLATE NOCASE OR entityLabel LIKE '%rashifal%' COLLATE NOCASE OR entityLabel LIKE '%horoscope%' COLLATE NOCASE OR entityLabel LIKE '%bhakti%' COLLATE NOCASE"
  )
  suspend fun purgeNoisyEntityEdges()

  @Query("SELECT * FROM user_genre_weights")
  fun observeUserGenreWeights(): Flow<List<UserGenreWeightEntity>>

  @Query("SELECT * FROM user_genre_weights")
  suspend fun getUserGenreWeightsList(): List<UserGenreWeightEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertUserGenreWeight(item: UserGenreWeightEntity)

  @Query("DELETE FROM user_genre_weights WHERE genreId = :genreId")
  suspend fun deleteUserGenreWeight(genreId: String)

  @Query("SELECT * FROM genre_discovery_cursors")
  suspend fun getGenreCursors(): List<GenreDiscoveryCursorEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertGenreCursor(cursor: GenreDiscoveryCursorEntity)

  @Query("SELECT * FROM listening_transitions WHERE edgeKey = :edgeKey LIMIT 1")
  suspend fun getTransition(edgeKey: String): ListeningTransitionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTransition(item: ListeningTransitionEntity)

  @Query(
    "SELECT * FROM listening_transitions WHERE fromKey IN (:fromKeys) ORDER BY count DESC, lastAt DESC LIMIT :limit"
  )
  suspend fun getTransitionsFromRaw(
    fromKeys: List<String>,
    limit: Int = 40,
  ): List<ListeningTransitionEntity>

  suspend fun getTransitionsFrom(
    fromKeys: List<String>,
    limit: Int = 40,
  ): List<ListeningTransitionEntity> {
    if (fromKeys.isEmpty()) return emptyList()
    if (fromKeys.size <= SQLITE_IN_BATCH_SIZE) return getTransitionsFromRaw(fromKeys, limit)
    return fromKeys
      .distinct()
      .chunked(SQLITE_IN_BATCH_SIZE)
      .flatMap { batch -> getTransitionsFromRaw(batch, limit) }
      .sortedWith(
        compareByDescending<ListeningTransitionEntity> { it.count }.thenByDescending { it.lastAt }
      )
      .take(limit)
  }

  @Query("SELECT * FROM listening_transitions ORDER BY count DESC, lastAt DESC LIMIT :limit")
  suspend fun getRecentTransitions(limit: Int = 80): List<ListeningTransitionEntity>

  @Query("SELECT * FROM creator_bandit_stats ORDER BY lastInteractedAt DESC LIMIT :limit")
  suspend fun getCreatorBanditStats(limit: Int = 200): List<CreatorBanditStatsEntity>

  @Query("SELECT * FROM creator_bandit_stats WHERE creatorKey = :creatorKey LIMIT 1")
  suspend fun getCreatorBanditStat(creatorKey: String): CreatorBanditStatsEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCreatorBanditStat(item: CreatorBanditStatsEntity)

  @Query("SELECT * FROM user_topic_vectors ORDER BY updatedAt DESC LIMIT :limit")
  suspend fun getUserTopicVectors(limit: Int = 64): List<UserTopicVectorEntity>

  @Query("SELECT * FROM user_topic_vectors WHERE topicId = :topicId LIMIT 1")
  suspend fun getUserTopicVector(topicId: String): UserTopicVectorEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertUserTopicVector(item: UserTopicVectorEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertEpisodeRetentionMetrics(items: List<EpisodeRetentionMetricEntity>)

  @Query("SELECT * FROM episode_retention_metrics WHERE slug IN (:slugs)")
  suspend fun getEpisodeRetentionMetricsRaw(slugs: List<String>): List<EpisodeRetentionMetricEntity>

  suspend fun getEpisodeRetentionMetrics(slugs: List<String>): List<EpisodeRetentionMetricEntity> {
    if (slugs.isEmpty()) return emptyList()
    if (slugs.size <= SQLITE_IN_BATCH_SIZE) return getEpisodeRetentionMetricsRaw(slugs)
    return slugs.distinct().chunked(SQLITE_IN_BATCH_SIZE).flatMap { batch ->
      getEpisodeRetentionMetricsRaw(batch)
    }
  }

  @Query(
    "SELECT * FROM episode_retention_metrics ORDER BY retentionScore DESC, fetchedAt DESC LIMIT :limit"
  )
  suspend fun getTopEpisodeRetentionMetrics(limit: Int = 100): List<EpisodeRetentionMetricEntity>
}
