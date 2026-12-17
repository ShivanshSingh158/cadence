package com.oshostream.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
  @Query("SELECT * FROM series_cache WHERE slug = :slug LIMIT 1")
  suspend fun getSeriesCache(slug: String): SeriesCacheEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSeriesCache(series: SeriesCacheEntity)

  @Query("SELECT * FROM episode_cache WHERE seriesSlug = :seriesSlug ORDER BY episodeIndex ASC")
  suspend fun getEpisodesForSeries(seriesSlug: String): List<EpisodeCacheEntity>

  @Query(
    "SELECT * FROM episode_cache WHERE seriesSlug = :seriesSlug ORDER BY episodeIndex ASC LIMIT :limit"
  )
  suspend fun getEpisodesForSeriesLimited(
    seriesSlug: String,
    limit: Int = 300,
  ): List<EpisodeCacheEntity>

  @Query("SELECT COUNT(*) FROM episode_cache WHERE seriesSlug = :seriesSlug")
  suspend fun countEpisodesForSeries(seriesSlug: String): Int

  @Query(
    """
        SELECT ep.* FROM episode_cache ep
        JOIN episode_cache_fts fts ON ep.rowid = fts.docid
        WHERE ep.seriesSlug = :seriesSlug AND episode_cache_fts MATCH :ftsQuery
        ORDER BY ep.publishedEpochSec DESC, ep.episodeIndex ASC
        LIMIT :limit
        """
  )
  suspend fun searchEpisodesInSeriesFts(
    seriesSlug: String,
    ftsQuery: String,
    limit: Int = 80,
  ): List<EpisodeCacheEntity>

  @Query(
    """
        SELECT ep.* FROM episode_cache ep
        JOIN episode_cache_fts fts ON ep.rowid = fts.docid
        WHERE episode_cache_fts MATCH :ftsQuery
        ORDER BY ep.cachedAt DESC
        LIMIT :limit
        """
  )
  suspend fun searchAllCachedEpisodesFts(
    ftsQuery: String,
    limit: Int = 40,
  ): List<EpisodeCacheEntity>

  @Query("UPDATE series_cache SET lastOpenedAtMs = :openedAtMs WHERE slug = :slug")
  suspend fun updateSeriesLastOpened(slug: String, openedAtMs: Long)

  @Query(
    "UPDATE series_cache SET continuationJson = :continuationJson, episodeCount = :episodeCount WHERE slug = :slug"
  )
  suspend fun updateSeriesContinuation(slug: String, continuationJson: String, episodeCount: Int)

  @Query(
    "UPDATE episode_cache SET episodeIndex = episodeIndex + :shift WHERE seriesSlug = :seriesSlug"
  )
  suspend fun shiftSeriesEpisodeIndices(seriesSlug: String, shift: Int)

  @Query(
    """
        DELETE FROM episode_cache
        WHERE cachedAt < :cutoffMs
          AND seriesSlug NOT IN (SELECT seriesSlug FROM saved_series)
          AND seriesSlug NOT IN (SELECT 'ytch:' || channelId FROM followed_channels)
          AND seriesSlug NOT IN (SELECT DISTINCT seriesSlug FROM playback_progress)
        """
  )
  suspend fun pruneStaleUnpinnedEpisodeCaches(cutoffMs: Long)

  @Query(
    """
        DELETE FROM series_cache
        WHERE lastOpenedAtMs > 0 AND lastOpenedAtMs < :cutoffMs
          AND slug NOT IN (SELECT seriesSlug FROM saved_series)
          AND slug NOT IN (SELECT 'ytch:' || channelId FROM followed_channels)
          AND slug NOT IN (SELECT DISTINCT seriesSlug FROM playback_progress)
        """
  )
  suspend fun pruneOrphanSeriesCaches(cutoffMs: Long)

  @Query("SELECT * FROM episode_cache WHERE slug = :slug LIMIT 1")
  suspend fun getEpisodeCache(slug: String): EpisodeCacheEntity?

  suspend fun getEpisodeCacheBySlug(slug: String): EpisodeCacheEntity? = getEpisodeCache(slug)

  @Query(
    "SELECT * FROM episode_cache WHERE durationMs >= 360000 ORDER BY cachedAt DESC LIMIT :limit"
  )
  suspend fun getRecentSpokenCachedEpisodes(limit: Int = 80): List<EpisodeCacheEntity>

  @Query(
    "SELECT * FROM episode_cache WHERE durationMs BETWEEN :minMs AND :maxMs ORDER BY cachedAt DESC LIMIT :limit"
  )
  suspend fun getCachedEpisodesByDurationRange(
    minMs: Long,
    maxMs: Long,
    limit: Int = 80,
  ): List<EpisodeCacheEntity>

  @Query(
    "SELECT * FROM episode_cache WHERE seriesSlug = :seriesSlug OR (:creatorQuery != '' AND lower(seriesTitle) LIKE '%' || lower(:creatorQuery) || '%') ORDER BY episodeIndex ASC, cachedAt DESC LIMIT :limit"
  )
  suspend fun getCachedEpisodesByCreator(
    seriesSlug: String,
    creatorQuery: String,
    limit: Int = 50,
  ): List<EpisodeCacheEntity>

  @Query(
    "UPDATE episode_cache SET audioBitrateKbps = :bitrateKbps, qualityScore = :qualityScore WHERE slug = :slug"
  )
  suspend fun updateEpisodeAudioQuality(slug: String, bitrateKbps: Int, qualityScore: Float)

  @Query(
    """
        SELECT ec.* FROM episode_cache ec
        JOIN episode_cache_fts fts ON ec.rowid = fts.docid
        WHERE episode_cache_fts MATCH :ftsQuery
        ORDER BY ec.cachedAt DESC
        LIMIT 25
        """
  )
  suspend fun searchCachedEpisodesForAutoFts(ftsQuery: String): List<EpisodeCacheEntity>

  @Query(
    "SELECT * FROM episode_cache WHERE title LIKE '%' || :q || '%' OR seriesTitle LIKE '%' || :q || '%' ORDER BY cachedAt DESC LIMIT 25"
  )
  suspend fun searchCachedEpisodesForAuto(q: String): List<EpisodeCacheEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertEpisodes(episodes: List<EpisodeCacheEntity>)

  @Query("SELECT * FROM episode_cache WHERE seriesSlug IN (:seriesSlugs)")
  suspend fun getEpisodesForSeriesListRaw(seriesSlugs: List<String>): List<EpisodeCacheEntity>

  suspend fun getEpisodesForSeriesList(seriesSlugs: List<String>): List<EpisodeCacheEntity> {
    if (seriesSlugs.isEmpty()) return emptyList()
    if (seriesSlugs.size <= SQLITE_IN_BATCH_SIZE) return getEpisodesForSeriesListRaw(seriesSlugs)
    return seriesSlugs.distinct().chunked(SQLITE_IN_BATCH_SIZE).flatMap { batch ->
      getEpisodesForSeriesListRaw(batch)
    }
  }

  @Query(
    "SELECT * FROM episode_cache WHERE primaryGenreId != '' ORDER BY cachedAt DESC LIMIT :limit"
  )
  suspend fun getGenreTaggedEpisodes(limit: Int = 180): List<EpisodeCacheEntity>

  @Query(
    "UPDATE episode_cache SET heatMarkersJson = :heatMarkersJson, storyboardSpec = :storyboardSpec WHERE slug = :slug"
  )
  suspend fun updateEpisodeHeatmapAndStoryboard(
    slug: String,
    heatMarkersJson: String,
    storyboardSpec: String,
  )

  @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 12")
  fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

  @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 12")
  suspend fun getSearchHistoryList(): List<SearchHistoryEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSearchHistory(entry: SearchHistoryEntity)

  @Query("DELETE FROM search_history WHERE queryText = :queryText")
  suspend fun deleteSearchHistory(queryText: String)

  @Query("DELETE FROM search_history") suspend fun clearSearchHistory()

  @Query("DELETE FROM search_history WHERE length(trim(queryText)) < 3")
  suspend fun pruneShortSearchHistory()

  @Query("SELECT * FROM transcript_cache WHERE episodeSlug = :slug LIMIT 1")
  suspend fun getTranscriptCache(slug: String): TranscriptCacheEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTranscriptCache(cache: TranscriptCacheEntity)

  @Query(
    """
        SELECT tc.* FROM transcript_cache tc
        JOIN transcript_cache_fts fts ON tc.rowid = fts.docid
        WHERE tc.sourceOrigin IN ('WORD_ALIGNED', 'OFFICIAL_CAPTIONS')
          AND transcript_cache_fts MATCH :ftsQuery
        ORDER BY tc.cachedAt DESC
        LIMIT 40
        """
  )
  suspend fun searchTranscriptQuotesFts(ftsQuery: String): List<TranscriptCacheEntity>

  @Query(
    """
        SELECT * FROM transcript_cache
        WHERE sourceOrigin IN ('WORD_ALIGNED', 'OFFICIAL_CAPTIONS')
          AND fullText LIKE '%' || :keyword || '%'
        ORDER BY cachedAt DESC
        LIMIT 40
        """
  )
  suspend fun searchTranscriptQuotes(keyword: String): List<TranscriptCacheEntity>

  @Query(
    """
        SELECT episodeSlug, episodeTitle, seriesSlug, seriesTitle,
               substr(fullText, 1, 2000) AS fullText,
               '' AS linesJson,
               isWordAligned, cachedAt, sourceOrigin
        FROM transcript_cache
        ORDER BY cachedAt DESC
        LIMIT :limit
        """
  )
  suspend fun getTranscriptCachesList(limit: Int = 30): List<TranscriptCacheEntity>

  @Query("SELECT * FROM book_cover_overrides WHERE normalizedBookKey = :normalizedKey LIMIT 1")
  suspend fun getBookCoverOverride(normalizedKey: String): BookCoverOverrideEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBookCoverOverride(entry: BookCoverOverrideEntity)
}
