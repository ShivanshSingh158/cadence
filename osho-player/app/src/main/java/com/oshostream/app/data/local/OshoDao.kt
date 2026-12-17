package com.oshostream.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OshoDao {
    // Playback Progress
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: PlaybackProgressEntity)

    @Query("DELETE FROM playback_progress WHERE episodeSlug = :slug")
    suspend fun deleteProgress(slug: String)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE episodeSlug = :slug ORDER BY timestampMs ASC")
    fun observeBookmarksForEpisode(slug: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    suspend fun getAllBookmarksList(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    @Query("UPDATE bookmarks SET note = :note WHERE id = :id")
    suspend fun updateBookmarkNote(id: Long, note: String)

    // Downloads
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

    @Query("DELETE FROM downloads WHERE episodeSlug = :slug")
    suspend fun deleteDownload(slug: String)

    // Series & Episode Metadata Cache (eliminates repeat scraping)
    @Query("SELECT * FROM series_cache WHERE slug = :slug LIMIT 1")
    suspend fun getSeriesCache(slug: String): SeriesCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSeriesCache(series: SeriesCacheEntity)

    @Query("SELECT * FROM episode_cache WHERE seriesSlug = :seriesSlug ORDER BY episodeIndex ASC")
    suspend fun getEpisodesForSeries(seriesSlug: String): List<EpisodeCacheEntity>

    @Query("SELECT * FROM episode_cache WHERE seriesSlug = :seriesSlug ORDER BY episodeIndex ASC LIMIT :limit")
    suspend fun getEpisodesForSeriesLimited(seriesSlug: String, limit: Int = 300): List<EpisodeCacheEntity>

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
    suspend fun searchEpisodesInSeriesFts(seriesSlug: String, ftsQuery: String, limit: Int = 80): List<EpisodeCacheEntity>

    @Query(
        """
        SELECT ep.* FROM episode_cache ep
        JOIN episode_cache_fts fts ON ep.rowid = fts.docid
        WHERE episode_cache_fts MATCH :ftsQuery
        ORDER BY ep.cachedAt DESC
        LIMIT :limit
        """
    )
    suspend fun searchAllCachedEpisodesFts(ftsQuery: String, limit: Int = 40): List<EpisodeCacheEntity>

    @Query("UPDATE series_cache SET lastOpenedAtMs = :openedAtMs WHERE slug = :slug")
    suspend fun updateSeriesLastOpened(slug: String, openedAtMs: Long)

    @Query("UPDATE series_cache SET continuationJson = :continuationJson, episodeCount = :episodeCount WHERE slug = :slug")
    suspend fun updateSeriesContinuation(slug: String, continuationJson: String, episodeCount: Int)

    @Query("UPDATE episode_cache SET episodeIndex = episodeIndex + :shift WHERE seriesSlug = :seriesSlug")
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

    @Query("SELECT * FROM episode_cache WHERE durationMs >= 360000 ORDER BY cachedAt DESC LIMIT :limit")
    suspend fun getRecentSpokenCachedEpisodes(limit: Int = 80): List<EpisodeCacheEntity>

    @Query("SELECT * FROM episode_cache WHERE durationMs BETWEEN :minMs AND :maxMs ORDER BY cachedAt DESC LIMIT :limit")
    suspend fun getCachedEpisodesByDurationRange(minMs: Long, maxMs: Long, limit: Int = 80): List<EpisodeCacheEntity>

    @Query("SELECT * FROM episode_cache WHERE seriesSlug = :seriesSlug OR (:creatorQuery != '' AND lower(seriesTitle) LIKE '%' || lower(:creatorQuery) || '%') ORDER BY episodeIndex ASC, cachedAt DESC LIMIT :limit")
    suspend fun getCachedEpisodesByCreator(seriesSlug: String, creatorQuery: String, limit: Int = 50): List<EpisodeCacheEntity>

    @Query("UPDATE episode_cache SET audioBitrateKbps = :bitrateKbps, qualityScore = :qualityScore WHERE slug = :slug")
    suspend fun updateEpisodeAudioQuality(slug: String, bitrateKbps: Int, qualityScore: Float)

    @Query("SELECT * FROM episode_cache WHERE title LIKE '%' || :q || '%' OR seriesTitle LIKE '%' || :q || '%' ORDER BY cachedAt DESC LIMIT 25")
    suspend fun searchCachedEpisodesForAuto(q: String): List<EpisodeCacheEntity>

    @Query("SELECT * FROM downloads WHERE episodeTitle LIKE '%' || :q || '%' OR seriesTitle LIKE '%' || :q || '%' ORDER BY downloadedAt DESC LIMIT 25")
    suspend fun searchDownloadsForAuto(q: String): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEpisodes(episodes: List<EpisodeCacheEntity>)

    // Saved Series Shelf
    @Query("SELECT * FROM saved_series ORDER BY savedAt DESC")
    fun observeSavedSeries(): Flow<List<SavedSeriesEntity>>

    @Query("SELECT * FROM saved_series ORDER BY savedAt DESC")
    suspend fun getSavedSeriesList(): List<SavedSeriesEntity>

    @Query("SELECT * FROM saved_series WHERE seriesSlug = :slug LIMIT 1")
    suspend fun getSavedSeries(slug: String): SavedSeriesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSeries(series: SavedSeriesEntity)

    @Query("DELETE FROM saved_series WHERE seriesSlug = :slug")
    suspend fun unsaveSeries(slug: String)

    // Search History
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 12")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 12")
    suspend fun getSearchHistoryList(): List<SearchHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchHistory(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE queryText = :queryText")
    suspend fun deleteSearchHistory(queryText: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    @Query("DELETE FROM search_history WHERE length(trim(queryText)) < 3")
    suspend fun pruneShortSearchHistory()

    // Listening Telemetry for On-Device Recommendation Engine & Stats
    @Query("SELECT * FROM listening_events ORDER BY recordedAt DESC LIMIT 300")
    fun observeListeningEvents(): Flow<List<ListeningEventEntity>>

    @Query("SELECT * FROM listening_events ORDER BY recordedAt DESC LIMIT 300")
    suspend fun getListeningEvents(): List<ListeningEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListeningEvent(event: ListeningEventEntity)

    // Transcript Cache & Full-Text Quote Search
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

    // Followed YouTube Spoken / Audiobook Channels (e.g. Think School)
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

    // Disk-First Home Feed Cache
    @Query("SELECT * FROM home_feed_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getHomeFeedCache(key: String): HomeFeedCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHomeFeedCache(cache: HomeFeedCacheEntity)

    // Persistent Open Library Book Cover Overrides
    @Query("SELECT * FROM book_cover_overrides WHERE normalizedBookKey = :normalizedKey LIMIT 1")
    suspend fun getBookCoverOverride(normalizedKey: String): BookCoverOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookCoverOverride(entry: BookCoverOverrideEntity)

    // Custom Playlists
    @Query("SELECT * FROM custom_playlists ORDER BY updatedAt DESC")
    fun observePlaylists(): Flow<List<CustomPlaylistEntity>>

    @Query("SELECT * FROM custom_playlists ORDER BY updatedAt DESC")
    suspend fun getAllPlaylistsList(): List<CustomPlaylistEntity>

    @Query("SELECT * FROM custom_playlists WHERE playlistId = :playlistId LIMIT 1")
    suspend fun getPlaylistById(playlistId: String): CustomPlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: CustomPlaylistEntity)

    @Query("DELETE FROM custom_playlists WHERE playlistId = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deletePlaylistTracks(playlistId: String)

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY positionOrder ASC, addedAt ASC")
    fun observeTracksForPlaylist(playlistId: String): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY positionOrder ASC, addedAt ASC")
    suspend fun getTracksForPlaylist(playlistId: String): List<PlaylistTrackEntity>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, positionOrder ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(track: PlaylistTrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(tracks: List<PlaylistTrackEntity>)

    @Query("DELETE FROM playlist_tracks WHERE id = :id")
    suspend fun deletePlaylistTrackById(id: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND episodeSlug = :episodeSlug")
    suspend fun deleteTrackFromPlaylistBySlug(playlistId: String, episodeSlug: String)

    @Query("UPDATE playlist_tracks SET positionOrder = :order WHERE id = :id")
    suspend fun updatePlaylistTrackOrder(id: Long, order: Int)

    @Query("UPDATE custom_playlists SET updatedAt = :updatedAt WHERE playlistId = :playlistId")
    suspend fun touchPlaylistUpdatedAt(playlistId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE custom_playlists SET lastPlayedAt = :playedAt WHERE playlistId = :playlistId")
    suspend fun updatePlaylistLastPlayed(playlistId: String, playedAt: Long = System.currentTimeMillis())

    @Query("UPDATE custom_playlists SET sortOrderMode = :sortOrderMode, updatedAt = :updatedAt WHERE playlistId = :playlistId")
    suspend fun updatePlaylistSortMode(
        playlistId: String,
        sortOrderMode: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    // Pinned Library Favorites (Spotify up-to-4 pins)
    @Query("SELECT * FROM pinned_library_items ORDER BY pinnedAt DESC")
    fun observePinnedItems(): Flow<List<PinnedLibraryItemEntity>>

    @Query("SELECT * FROM pinned_library_items ORDER BY pinnedAt DESC")
    suspend fun getPinnedItemsList(): List<PinnedLibraryItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun pinItem(item: PinnedLibraryItemEntity)

    @Query("DELETE FROM pinned_library_items WHERE itemKey = :itemKey")
    suspend fun unpinItem(itemKey: String)

    // Per-Series Playback Rules (Speed memory, Intro/Outro Trim, Auto-Download, Notifications)
    @Query("SELECT * FROM series_playback_prefs")
    fun observeAllSeriesPlaybackPrefs(): Flow<List<SeriesPlaybackPrefsEntity>>

    @Query("SELECT * FROM series_playback_prefs WHERE seriesSlug = :seriesSlug LIMIT 1")
    suspend fun getSeriesPlaybackPrefs(seriesSlug: String): SeriesPlaybackPrefsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSeriesPlaybackPrefs(prefs: SeriesPlaybackPrefsEntity)

    // Followed Channel Release Feed ("What's New")
    @Query("SELECT * FROM channel_feed_items ORDER BY discoveredAt DESC LIMIT 120")
    fun observeChannelFeedItems(): Flow<List<ChannelFeedItemEntity>>

    @Query("SELECT COUNT(*) FROM channel_feed_items WHERE isSeen = 0")
    fun observeUnseenFeedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChannelFeedItems(items: List<ChannelFeedItemEntity>)

    @Query("UPDATE channel_feed_items SET isSeen = 1")
    suspend fun markAllFeedItemsSeen()

    @Query("UPDATE channel_feed_items SET isSeen = 1 WHERE channelId = :channelId")
    suspend fun markChannelFeedSeen(channelId: String)

    @Query("DELETE FROM channel_feed_items WHERE channelId = :channelId")
    suspend fun deleteFeedForChannel(channelId: String)

    // Dismissed / Disliked Recommendations
    @Query("SELECT * FROM disliked_recommendations")
    fun observeDislikedRecommendations(): Flow<List<DislikedRecommendationEntity>>

    @Query("SELECT targetKey FROM disliked_recommendations")
    suspend fun getDislikedKeys(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun dismissRecommendation(item: DislikedRecommendationEntity)

    @Query("DELETE FROM disliked_recommendations WHERE targetKey = :targetKey")
    suspend fun restoreRecommendation(targetKey: String)

    @Query("DELETE FROM disliked_recommendations")
    suspend fun clearDislikedRecommendations()

    // Live YouTube Related Graph Edges
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRelatedEdges(edges: List<YouTubeRelatedEntity>)

    @Query("SELECT * FROM youtube_related_graph WHERE sourceVideoId IN (:sourceVideoIds) ORDER BY discoveredAt DESC, viewCount DESC LIMIT :limit")
    suspend fun getRelatedEdgesForSources(sourceVideoIds: List<String>, limit: Int = 80): List<YouTubeRelatedEntity>

    @Query("SELECT * FROM youtube_related_graph ORDER BY discoveredAt DESC, viewCount DESC LIMIT :limit")
    suspend fun getAllRelatedEdges(limit: Int = 140): List<YouTubeRelatedEntity>

    @Query("SELECT COUNT(*) FROM youtube_related_graph WHERE sourceVideoId = :sourceVideoId")
    suspend fun countRelatedEdgesForSource(sourceVideoId: String): Int

    // Recommendation Sticky Lifecycle & Impressions
    @Query("SELECT * FROM recommendation_impressions")
    suspend fun getAllImpressions(): List<RecommendationImpressionEntity>

    @Query("SELECT * FROM recommendation_impressions WHERE shelfId = :shelfId")
    suspend fun getImpressionsForShelf(shelfId: String): List<RecommendationImpressionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImpressions(items: List<RecommendationImpressionEntity>)

    @Query("UPDATE recommendation_impressions SET engagedAt = :engagedAt, cooldownUntilAt = NULL WHERE itemKey = :itemKey")
    suspend fun markImpressionEngaged(itemKey: String, engagedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM home_feed_cache")
    suspend fun clearHomeFeedCache()

    // Vetted Non-Slop Discovered YouTube Channels Cache
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiscoveredChannels(channels: List<DiscoveredChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiscoveredChannel(channel: DiscoveredChannelEntity)

    @Query("SELECT * FROM discovered_channels WHERE channelHandle = :handle LIMIT 1")
    suspend fun getDiscoveredChannelByHandle(handle: String): DiscoveredChannelEntity?

    @Query("SELECT * FROM discovered_channels")
    suspend fun getAllDiscoveredChannels(): List<DiscoveredChannelEntity>

    @Query("SELECT * FROM discovered_channels WHERE slopScore <= :maxSlopScore ORDER BY subscriberCount DESC, lastCheckedAt DESC LIMIT :limit")
    suspend fun getCleanDiscoveredChannels(maxSlopScore: Float = 0.25f, limit: Int = 40): List<DiscoveredChannelEntity>

    @Query("DELETE FROM discovered_channels WHERE channelHandle IN (:handles)")
    suspend fun deleteDiscoveredChannelsByHandles(handles: List<String>)

    @Query("DELETE FROM youtube_related_graph WHERE edgeKey IN (:edgeKeys)")
    suspend fun deleteRelatedEdgesByKeys(edgeKeys: List<String>)

    @Query("DELETE FROM entity_edges WHERE entityLabel LIKE '%geeta%' COLLATE NOCASE OR entityLabel LIKE '%rashifal%' COLLATE NOCASE OR entityLabel LIKE '%horoscope%' COLLATE NOCASE OR entityLabel LIKE '%bhakti%' COLLATE NOCASE")
    suspend fun purgeNoisyEntityEdges()

    @Query("SELECT * FROM discovered_channels WHERE channelName LIKE '%' || :q || '%' OR channelHandle LIKE '%' || :q || '%' ORDER BY subscriberCount DESC LIMIT :limit")
    suspend fun searchDiscoveredChannels(q: String, limit: Int = 8): List<DiscoveredChannelEntity>

    @Query("SELECT * FROM episode_cache WHERE seriesSlug IN (:seriesSlugs)")
    suspend fun getEpisodesForSeriesList(seriesSlugs: List<String>): List<EpisodeCacheEntity>

    @Query("SELECT * FROM episode_cache WHERE primaryGenreId != '' ORDER BY cachedAt DESC LIMIT :limit")
    suspend fun getGenreTaggedEpisodes(limit: Int = 180): List<EpisodeCacheEntity>

    @Query("SELECT * FROM episode_cache WHERE slug = :slug LIMIT 1")
    suspend fun getEpisodeCacheBySlug(slug: String): EpisodeCacheEntity?

    // Entity Graph (Guests, Thinkers, Books, Topics)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntityEdges(edges: List<EntityEdgeEntity>)

    @Query("SELECT * FROM entity_edges WHERE itemKey IN (:itemKeys)")
    suspend fun getEntitiesForItems(itemKeys: List<String>): List<EntityEdgeEntity>

    @Query("SELECT * FROM entity_edges WHERE entityKey IN (:entityKeys) ORDER BY confidence DESC, updatedAt DESC LIMIT :limit")
    suspend fun getItemsForEntities(entityKeys: List<String>, limit: Int = 80): List<EntityEdgeEntity>

    @Query("SELECT * FROM entity_edges ORDER BY updatedAt DESC LIMIT :limit")
    suspend fun getRecentEntityEdges(limit: Int = 200): List<EntityEdgeEntity>

    // User Explicit Genre Sliders (Boost / Normal / Mute)
    @Query("SELECT * FROM user_genre_weights")
    fun observeUserGenreWeights(): Flow<List<UserGenreWeightEntity>>

    @Query("SELECT * FROM user_genre_weights")
    suspend fun getUserGenreWeightsList(): List<UserGenreWeightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserGenreWeight(item: UserGenreWeightEntity)

    @Query("DELETE FROM user_genre_weights WHERE genreId = :genreId")
    suspend fun deleteUserGenreWeight(genreId: String)

    // Genre Background Crawl Cursors
    @Query("SELECT * FROM genre_discovery_cursors")
    suspend fun getGenreCursors(): List<GenreDiscoveryCursorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGenreCursor(cursor: GenreDiscoveryCursorEntity)

    // Cloud Sync Outbox, Tombstones & Batch Restore Helpers
    @Query("SELECT * FROM sync_outbox ORDER BY updatedAt ASC")
    suspend fun getPendingOutbox(): List<SyncOutboxEntity>

    @Query("SELECT COUNT(*) FROM sync_outbox")
    fun observePendingOutboxCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOutbox(item: SyncOutboxEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOutboxList(items: List<SyncOutboxEntity>)

    @Query("DELETE FROM sync_outbox WHERE outboxKey IN (:keys)")
    suspend fun deleteOutboxKeys(keys: List<String>)

    @Query("DELETE FROM sync_outbox")
    suspend fun clearOutbox()

    @Query("SELECT * FROM downloads ORDER BY downloadedAt DESC")
    suspend fun getAllDownloadsList(): List<DownloadEntity>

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

    @Query("SELECT * FROM listening_events ORDER BY recordedAt DESC LIMIT :limit")
    suspend fun getListeningEventsExpanded(limit: Int = 1000): List<ListeningEventEntity>

    @Query("SELECT * FROM channel_feed_items ORDER BY discoveredAt DESC LIMIT :limit")
    suspend fun getChannelFeedItemsList(limit: Int = 80): List<ChannelFeedItemEntity>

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

    @Query("SELECT * FROM listening_transitions WHERE edgeKey = :edgeKey LIMIT 1")
    suspend fun getTransition(edgeKey: String): ListeningTransitionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransition(item: ListeningTransitionEntity)

    @Query("SELECT * FROM listening_transitions WHERE fromKey IN (:fromKeys) ORDER BY count DESC, lastAt DESC LIMIT :limit")
    suspend fun getTransitionsFrom(fromKeys: List<String>, limit: Int = 40): List<ListeningTransitionEntity>

    @Query("SELECT * FROM listening_transitions ORDER BY count DESC, lastAt DESC LIMIT :limit")
    suspend fun getRecentTransitions(limit: Int = 80): List<ListeningTransitionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListeningEvents(items: List<ListeningEventEntity>)

    // Discovered Multi-Part Shows & Playlists (organic, non-hardcoded channel shows)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiscoveredShows(items: List<DiscoveredShowEntity>)

    @Query("SELECT * FROM discovered_shows ORDER BY affinityScore DESC, lastUpdatedAtMs DESC LIMIT :limit")
    suspend fun getDiscoveredShows(limit: Int = 80): List<DiscoveredShowEntity>

    @Query("SELECT * FROM discovered_shows WHERE parentChannelSlug = :channelSlug ORDER BY episodeCount DESC")
    suspend fun getShowsForChannel(channelSlug: String): List<DiscoveredShowEntity>

    @Query("SELECT * FROM discovered_shows WHERE title LIKE '%' || :query || '%' OR topicTagsCsv LIKE '%' || :query || '%' OR parentChannelName LIKE '%' || :query || '%' ORDER BY affinityScore DESC LIMIT :limit")
    suspend fun searchDiscoveredShows(query: String, limit: Int = 20): List<DiscoveredShowEntity>

    @Query("DELETE FROM discovered_shows WHERE playlistSlug IN (:slugs)")
    suspend fun deleteDiscoveredShowsBySlugs(slugs: List<String>)

    // Self-Learning Thompson Sampling Bandits, Topic Vectors & Episode Retention Metrics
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
    suspend fun getEpisodeRetentionMetrics(slugs: List<String>): List<EpisodeRetentionMetricEntity>

    @Query("SELECT * FROM episode_retention_metrics ORDER BY retentionScore DESC, fetchedAt DESC LIMIT :limit")
    suspend fun getTopEpisodeRetentionMetrics(limit: Int = 100): List<EpisodeRetentionMetricEntity>

    // Episode Heatmap & Storyboard Cache + Rate-Limited Tier-4 YouTube Feedback Outbox
    @Query("UPDATE episode_cache SET heatMarkersJson = :heatMarkersJson, storyboardSpec = :storyboardSpec WHERE slug = :slug")
    suspend fun updateEpisodeHeatmapAndStoryboard(slug: String, heatMarkersJson: String, storyboardSpec: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueYouTubeFeedback(item: YouTubeFeedbackQueueEntity): Long

    @Query("SELECT * FROM youtube_feedback_queue ORDER BY createdAt ASC LIMIT :limit")
    suspend fun getPendingYouTubeFeedback(limit: Int = 25): List<YouTubeFeedbackQueueEntity>

    @Query("DELETE FROM youtube_feedback_queue WHERE id IN (:ids)")
    suspend fun deleteYouTubeFeedbackByIds(ids: List<Long>)

    @Query("UPDATE youtube_feedback_queue SET attempts = attempts + 1 WHERE id = :id")
    suspend fun incrementYouTubeFeedbackAttempt(id: Long)

    @Query("DELETE FROM youtube_feedback_queue")
    suspend fun clearYouTubeFeedbackQueue()
}
