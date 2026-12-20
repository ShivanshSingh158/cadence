package com.oshostream.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

@Database(
  entities =
    [
      PlaybackProgressEntity::class,
      BookmarkEntity::class,
      DownloadEntity::class,
      SeriesCacheEntity::class,
      EpisodeCacheEntity::class,
      SavedSeriesEntity::class,
      SearchHistoryEntity::class,
      ListeningEventEntity::class,
      TranscriptCacheEntity::class,
      FollowedChannelEntity::class,
      HomeFeedCacheEntity::class,
      CustomPlaylistEntity::class,
      PlaylistTrackEntity::class,
      PinnedLibraryItemEntity::class,
      SeriesPlaybackPrefsEntity::class,
      ChannelFeedItemEntity::class,
      DislikedRecommendationEntity::class,
      YouTubeRelatedEntity::class,
      RecommendationImpressionEntity::class,
      DiscoveredChannelEntity::class,
      EntityEdgeEntity::class,
      UserGenreWeightEntity::class,
      GenreDiscoveryCursorEntity::class,
      SyncOutboxEntity::class,
      ListeningTransitionEntity::class,
      BookCoverOverrideEntity::class,
      DiscoveredShowEntity::class,
      CreatorBanditStatsEntity::class,
      UserTopicVectorEntity::class,
      EpisodeRetentionMetricEntity::class,
      YouTubeFeedbackQueueEntity::class,
      EpisodeCacheFts::class,
      TranscriptCacheFts::class,
    ],
  version = 23,
  exportSchema = true,
)
abstract class OshoDatabase : RoomDatabase() {
  abstract fun oshoDao(): OshoDao

  companion object {
    private val instances = ConcurrentHashMap<String, OshoDatabase>()
    private val dbExecutors = ConcurrentHashMap<String, Pair<ExecutorService, ExecutorService>>()

    private val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `series_cache` (
                        `slug` TEXT NOT NULL, `title` TEXT NOT NULL, `language` TEXT NOT NULL,
                        `episodeCount` INTEGER NOT NULL, `imageUrl` TEXT, `synopsis` TEXT NOT NULL,
                        `lastSyncedAt` INTEGER NOT NULL, PRIMARY KEY(`slug`)
                    )"""
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `episode_cache` (
                        `slug` TEXT NOT NULL, `seriesSlug` TEXT NOT NULL, `seriesTitle` TEXT NOT NULL,
                        `title` TEXT NOT NULL, `episodeIndex` INTEGER NOT NULL, `durationText` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL, `audioUrl` TEXT NOT NULL, `imageUrl` TEXT,
                        `description` TEXT NOT NULL, `language` TEXT NOT NULL, `cachedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`slug`)
                    )"""
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `saved_series` (
                        `seriesSlug` TEXT NOT NULL, `title` TEXT NOT NULL, `language` TEXT NOT NULL,
                        `episodeCount` INTEGER NOT NULL, `imageUrl` TEXT, `savedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`seriesSlug`)
                    )"""
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `search_history` (
                        `queryText` TEXT NOT NULL, `searchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`queryText`)
                    )"""
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `listening_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `episodeSlug` TEXT NOT NULL,
                        `seriesSlug` TEXT NOT NULL, `language` TEXT NOT NULL, `hourOfDay` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL, `listenedMs` INTEGER NOT NULL,
                        `completed` INTEGER NOT NULL, `recordedAt` INTEGER NOT NULL
                    )"""
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `transcript_cache` (
                        `episodeSlug` TEXT NOT NULL, `episodeTitle` TEXT NOT NULL,
                        `seriesSlug` TEXT NOT NULL, `seriesTitle` TEXT NOT NULL,
                        `fullText` TEXT NOT NULL, `linesJson` TEXT NOT NULL,
                        `isWordAligned` INTEGER NOT NULL, `cachedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`episodeSlug`)
                    )"""
          )
        }
      }

    private val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `followed_channels` (
                        `channelId` TEXT NOT NULL, `channelName` TEXT NOT NULL,
                        `channelUrl` TEXT NOT NULL, `avatarUrl` TEXT,
                        `followedAt` INTEGER NOT NULL, PRIMARY KEY(`channelId`)
                    )"""
          )
        }
      }

    private val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_playback_progress_seriesSlug` ON `playback_progress` (`seriesSlug`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_playback_progress_lastPlayedAt` ON `playback_progress` (`lastPlayedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_bookmarks_episodeSlug` ON `bookmarks` (`episodeSlug`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_downloads_seriesSlug` ON `downloads` (`seriesSlug`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_episode_cache_seriesSlug` ON `episode_cache` (`seriesSlug`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_listening_events_seriesSlug` ON `listening_events` (`seriesSlug`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_listening_events_recordedAt` ON `listening_events` (`recordedAt`)"
          )
        }
      }

    private val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `home_feed_cache` (
                        `cacheKey` TEXT NOT NULL, `payloadJson` TEXT NOT NULL, `cachedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )"""
          )
        }
      }

    private val MIGRATION_5_6 =
      object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `custom_playlists` (
                        `playlistId` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL,
                        `coverImageUrl` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`)
                    )"""
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `playlist_tracks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` TEXT NOT NULL,
                        `episodeSlug` TEXT NOT NULL, `seriesSlug` TEXT NOT NULL, `seriesTitle` TEXT NOT NULL,
                        `episodeTitle` TEXT NOT NULL, `durationText` TEXT NOT NULL, `durationMs` INTEGER NOT NULL,
                        `audioUrl` TEXT NOT NULL, `imageUrl` TEXT, `language` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL, `positionOrder` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL
                    )"""
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId` ON `playlist_tracks` (`playlistId`)"
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `pinned_library_items` (
                        `itemKey` TEXT NOT NULL, `itemType` TEXT NOT NULL, `pinnedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`itemKey`)
                    )"""
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `series_playback_prefs` (
                        `seriesSlug` TEXT NOT NULL, `customSpeed` REAL, `introSkipSec` INTEGER NOT NULL,
                        `outroSkipSec` INTEGER NOT NULL, `autoDownloadNext` INTEGER NOT NULL,
                        `autoDeleteCompleted` INTEGER NOT NULL, `notifyNewEpisodes` INTEGER NOT NULL,
                        PRIMARY KEY(`seriesSlug`)
                    )"""
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `channel_feed_items` (
                        `videoId` TEXT NOT NULL, `channelId` TEXT NOT NULL, `channelName` TEXT NOT NULL,
                        `channelAvatarUrl` TEXT, `title` TEXT NOT NULL, `durationText` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL, `thumbnailUrl` TEXT, `publishedLabel` TEXT NOT NULL,
                        `discoveredAt` INTEGER NOT NULL, `isSeen` INTEGER NOT NULL,
                        PRIMARY KEY(`videoId`)
                    )"""
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_channel_feed_items_channelId` ON `channel_feed_items` (`channelId`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_channel_feed_items_discoveredAt` ON `channel_feed_items` (`discoveredAt`)"
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `disliked_recommendations` (
                        `targetKey` TEXT NOT NULL, `kind` TEXT NOT NULL, `dismissedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`targetKey`)
                    )"""
          )
        }
      }

    private val MIGRATION_6_7 =
      object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `youtube_related_graph` (
                        `edgeKey` TEXT NOT NULL,
                        `sourceVideoId` TEXT NOT NULL,
                        `targetId` TEXT NOT NULL,
                        `targetType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `uploaderName` TEXT NOT NULL,
                        `uploaderHandle` TEXT,
                        `thumbUrl` TEXT,
                        `avatarUrl` TEXT,
                        `durationMs` INTEGER NOT NULL,
                        `viewCount` INTEGER NOT NULL,
                        `languageHint` TEXT NOT NULL,
                        `discoveredAt` INTEGER NOT NULL,
                        PRIMARY KEY(`edgeKey`)
                    )"""
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_youtube_related_graph_sourceVideoId` ON `youtube_related_graph` (`sourceVideoId`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_youtube_related_graph_discoveredAt` ON `youtube_related_graph` (`discoveredAt`)"
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `recommendation_impressions` (
                        `impressionKey` TEXT NOT NULL,
                        `itemKey` TEXT NOT NULL,
                        `shelfId` TEXT NOT NULL,
                        `impressionCount` INTEGER NOT NULL,
                        `lastSessionEpoch` INTEGER NOT NULL,
                        `lastShownAt` INTEGER NOT NULL,
                        `engagedAt` INTEGER,
                        `cooldownUntilAt` INTEGER,
                        PRIMARY KEY(`impressionKey`)
                    )"""
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_recommendation_impressions_itemKey` ON `recommendation_impressions` (`itemKey`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_recommendation_impressions_shelfId` ON `recommendation_impressions` (`shelfId`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_recommendation_impressions_cooldownUntilAt` ON `recommendation_impressions` (`cooldownUntilAt`)"
          )
        }
      }

    private val MIGRATION_7_8 =
      object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE `downloads` ADD COLUMN `localVideoPath` TEXT")
          db.execSQL("ALTER TABLE `downloads` ADD COLUMN `waveformPeaksCsv` TEXT")
        }
      }

    private val MIGRATION_8_9 =
      object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `listening_events` ADD COLUMN `signalType` TEXT NOT NULL DEFAULT 'PLAY'"
          )
          db.execSQL(
            "ALTER TABLE `listening_events` ADD COLUMN `playbackSpeed` REAL NOT NULL DEFAULT 1.0"
          )
          db.execSQL(
            "ALTER TABLE `listening_events` ADD COLUMN `isVideoMode` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            "ALTER TABLE `listening_events` ADD COLUMN `outputRoute` TEXT NOT NULL DEFAULT 'speaker'"
          )
          db.execSQL(
            "ALTER TABLE `listening_events` ADD COLUMN `rewindCount` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            "ALTER TABLE `listening_events` ADD COLUMN `forwardJumpCount` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            "ALTER TABLE `listening_events` ADD COLUMN `creatorKey` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `episode_cache` ADD COLUMN `audioBitrateKbps` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            "ALTER TABLE `episode_cache` ADD COLUMN `qualityScore` REAL NOT NULL DEFAULT 0.0"
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `discovered_channels` (
                        `channelHandle` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `avatarUrl` TEXT,
                        `subscriberCount` INTEGER NOT NULL,
                        `medianDurationMs` INTEGER NOT NULL,
                        `slopScore` REAL NOT NULL,
                        `language` TEXT NOT NULL,
                        `themeTagsCsv` TEXT NOT NULL,
                        `lastCheckedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`channelHandle`)
                    )"""
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_discovered_channels_language` ON `discovered_channels` (`language`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_discovered_channels_lastCheckedAt` ON `discovered_channels` (`lastCheckedAt`)"
          )
        }
      }

    private val MIGRATION_9_10 =
      object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `playback_progress` ADD COLUMN `sourcePlaylistSlug` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `playback_progress` ADD COLUMN `sourcePlaylistTitle` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `playback_progress` ADD COLUMN `lastHourBucket` INTEGER NOT NULL DEFAULT -1"
          )
          db.execSQL(
            "ALTER TABLE `episode_cache` ADD COLUMN `primaryGenreId` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `episode_cache` ADD COLUMN `subGenresCsv` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL("ALTER TABLE `episode_cache` ADD COLUMN `tagsCsv` TEXT NOT NULL DEFAULT ''")
          db.execSQL(
            "ALTER TABLE `episode_cache` ADD COLUMN `youtubeCategory` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL("ALTER TABLE `episode_cache` ADD COLUMN `likeRatio` REAL NOT NULL DEFAULT 0.0")
          db.execSQL(
            "ALTER TABLE `episode_cache` ADD COLUMN `spokenFormat` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `youtube_related_graph` ADD COLUMN `primaryGenreId` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `youtube_related_graph` ADD COLUMN `tagsCsv` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `discovered_channels` ADD COLUMN `primaryGenreId` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `discovered_channels` ADD COLUMN `subGenresCsv` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `discovered_channels` ADD COLUMN `avgLikeRatio` REAL NOT NULL DEFAULT 0.0"
          )
          db.execSQL(
            "ALTER TABLE `discovered_channels` ADD COLUMN `podcastPlaylistCount` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `entity_edges` (
                        `edgeKey` TEXT NOT NULL,
                        `itemKey` TEXT NOT NULL,
                        `entityKey` TEXT NOT NULL,
                        `entityLabel` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `confidence` REAL NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`edgeKey`)
                    )"""
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_entity_edges_itemKey` ON `entity_edges` (`itemKey`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_entity_edges_entityKey` ON `entity_edges` (`entityKey`)"
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `user_genre_weights` (
                        `genreId` TEXT NOT NULL,
                        `preferenceMode` TEXT NOT NULL,
                        `explicitWeight` REAL NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`genreId`)
                    )"""
          )
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `genre_discovery_cursors` (
                        `genreId` TEXT NOT NULL,
                        `lastCrawledAt` INTEGER NOT NULL,
                        `crawledCount` INTEGER NOT NULL,
                        `sampleQueriesUsed` TEXT NOT NULL,
                        PRIMARY KEY(`genreId`)
                    )"""
          )
        }
      }

    private val MIGRATION_10_11 =
      object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `series_cache` ADD COLUMN `sourceType` TEXT NOT NULL DEFAULT 'OSHO_WORLD'"
          )
          db.execSQL(
            "ALTER TABLE `series_cache` ADD COLUMN `channelHandle` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `series_cache` ADD COLUMN `canonicalChannelId` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `series_cache` ADD COLUMN `subscriberCount` INTEGER NOT NULL DEFAULT -1"
          )
          db.execSQL(
            "ALTER TABLE `series_cache` ADD COLUMN `totalCatalogCount` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL("ALTER TABLE `series_cache` ADD COLUMN `topVideoId` TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE `series_cache` ADD COLUMN `feedEtag` TEXT NOT NULL DEFAULT ''")
          db.execSQL(
            "ALTER TABLE `series_cache` ADD COLUMN `continuationJson` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `series_cache` ADD COLUMN `relatedPlaylistsJson` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `series_cache` ADD COLUMN `lastOpenedAtMs` INTEGER NOT NULL DEFAULT 0"
          )

          db.execSQL(
            "ALTER TABLE `episode_cache` ADD COLUMN `sourceType` TEXT NOT NULL DEFAULT 'OSHO_WORLD'"
          )
          db.execSQL(
            "ALTER TABLE `episode_cache` ADD COLUMN `publishedDate` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "ALTER TABLE `episode_cache` ADD COLUMN `publishedEpochSec` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL("ALTER TABLE `episode_cache` ADD COLUMN `channelAvatarUrl` TEXT")

          db.execSQL(
            "CREATE VIRTUAL TABLE IF NOT EXISTS `episode_cache_fts` USING FTS4(`title` TEXT NOT NULL, `seriesTitle` TEXT NOT NULL, `description` TEXT NOT NULL, `tagsCsv` TEXT NOT NULL, content=`episode_cache`)"
          )
          db.execSQL(
            "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_episode_cache_fts_BEFORE_UPDATE` BEFORE UPDATE ON `episode_cache` BEGIN DELETE FROM `episode_cache_fts` WHERE `docid`=OLD.`rowid`; END"
          )
          db.execSQL(
            "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_episode_cache_fts_BEFORE_DELETE` BEFORE DELETE ON `episode_cache` BEGIN DELETE FROM `episode_cache_fts` WHERE `docid`=OLD.`rowid`; END"
          )
          db.execSQL(
            "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_episode_cache_fts_AFTER_UPDATE` AFTER UPDATE ON `episode_cache` BEGIN INSERT INTO `episode_cache_fts`(`docid`, `title`, `seriesTitle`, `description`, `tagsCsv`) VALUES (NEW.`rowid`, NEW.`title`, NEW.`seriesTitle`, NEW.`description`, NEW.`tagsCsv`); END"
          )
          db.execSQL(
            "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_episode_cache_fts_AFTER_INSERT` AFTER INSERT ON `episode_cache` BEGIN INSERT INTO `episode_cache_fts`(`docid`, `title`, `seriesTitle`, `description`, `tagsCsv`) VALUES (NEW.`rowid`, NEW.`title`, NEW.`seriesTitle`, NEW.`description`, NEW.`tagsCsv`); END"
          )
          db.execSQL("INSERT INTO `episode_cache_fts`(`episode_cache_fts`) VALUES ('rebuild')")
        }
      }

    private val MIGRATION_11_12 =
      object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `sync_outbox` (
                        `outboxKey` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityKey` TEXT NOT NULL,
                        `isDeleted` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`outboxKey`)
                    )"""
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_sync_outbox_updatedAt` ON `sync_outbox` (`updatedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_playback_progress_comp_series` ON `playback_progress` (`seriesSlug`, `isCompleted`, `lastPlayedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_episode_cache_dur_ts` ON `episode_cache` (`durationMs`, `cachedAt`)"
          )
        }
      }

    private val MIGRATION_12_13 =
      object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("DELETE FROM home_feed_cache")
          db.execSQL(
            """DELETE FROM entity_edges WHERE lower(entityLabel) IN ('geeta', 'gita', 'bhakti', 'rashifal', 'horoscope', 'astro', 'astrology')"""
          )
          db.execSQL(
            """DELETE FROM discovered_channels WHERE slopScore >= 0.25
                         OR lower(channelName) LIKE '%bhakti%'
                         OR lower(channelName) LIKE '%rashifal%'
                         OR lower(channelName) LIKE '%astro%'
                         OR lower(channelName) LIKE '%horoscope%'
                         OR lower(channelName) LIKE '%abhiandniyu%'
                         OR lower(channelName) LIKE '%chamatkar%'"""
          )
          db.execSQL(
            """DELETE FROM youtube_related_graph WHERE durationMs > 0 AND durationMs < 360000
                         OR lower(title || ' ' || uploaderName) LIKE '%rashifal%'
                         OR lower(title || ' ' || uploaderName) LIKE '%horoscope%'
                         OR lower(title || ' ' || uploaderName) LIKE '%bhakti%'
                         OR lower(title || ' ' || uploaderName) LIKE '%astro%'
                         OR lower(title) LIKE '%राशिफल%'
                         OR lower(title) LIKE '%देवियाँ%'
                         OR lower(title) LIKE '%बहू%'
                         OR lower(title) LIKE '%सास%'"""
          )
        }
      }

    private val MIGRATION_13_14 =
      object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `custom_playlists` ADD COLUMN `sortOrderMode` TEXT NOT NULL DEFAULT 'custom'"
          )
          db.execSQL(
            "ALTER TABLE `custom_playlists` ADD COLUMN `lastPlayedAt` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            "ALTER TABLE `custom_playlists` ADD COLUMN `isRoutineGenerated` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            "ALTER TABLE `playlist_tracks` ADD COLUMN `creatorName` TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            """DELETE FROM `playlist_tracks` WHERE `id` NOT IN (
                          SELECT MIN(`id`) FROM `playlist_tracks` GROUP BY `playlistId`, `episodeSlug`
                      )"""
          )
          db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId_episodeSlug` ON `playlist_tracks` (`playlistId`, `episodeSlug`)"
          )
        }
      }

    private val MIGRATION_14_15 =
      object : Migration(14, 15) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """CREATE TABLE IF NOT EXISTS `listening_transitions` (
                          `edgeKey` TEXT NOT NULL,
                          `fromKey` TEXT NOT NULL,
                          `toKey` TEXT NOT NULL,
                          `transitionKind` TEXT NOT NULL DEFAULT 'series',
                          `count` INTEGER NOT NULL DEFAULT 1,
                          `lastAt` INTEGER NOT NULL DEFAULT 0,
                          PRIMARY KEY(`edgeKey`)
                      )"""
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_listening_transitions_fromKey` ON `listening_transitions` (`fromKey`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_listening_transitions_toKey` ON `listening_transitions` (`toKey`)"
          )
        }
      }

    private val MIGRATION_22_23 =
      object : Migration(22, 23) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_episode_cache_cachedAt` ON `episode_cache` (`cachedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_episode_cache_primaryGenreId` ON `episode_cache` (`primaryGenreId`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_downloads_downloadedAt` ON `downloads` (`downloadedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_saved_series_savedAt` ON `saved_series` (`savedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_search_history_searchedAt` ON `search_history` (`searchedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_transcript_cache_cachedAt` ON `transcript_cache` (`cachedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_transcript_cache_sourceOrigin` ON `transcript_cache` (`sourceOrigin`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_followed_channels_followedAt` ON `followed_channels` (`followedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_custom_playlists_updatedAt` ON `custom_playlists` (`updatedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_discovered_channels_slopScore_subscriberCount` ON `discovered_channels` (`slopScore`, `subscriberCount`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_listening_transitions_count_lastAt` ON `listening_transitions` (`count`, `lastAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_creator_bandit_stats_lastInteractedAt` ON `creator_bandit_stats` (`lastInteractedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_user_topic_vectors_updatedAt` ON `user_topic_vectors` (`updatedAt`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_episode_retention_metrics_retentionScore` ON `episode_retention_metrics` (`retentionScore`)"
          )
        }
      }

    fun getInstance(context: Context, dbName: String = "osho_stream.db"): OshoDatabase {
      val resolvedName = dbName.ifBlank { "osho_stream.db" }
      instances[resolvedName]?.let { existing -> if (existing.isOpen) return existing }
      return synchronized(this) {
        val existing = instances[resolvedName]
        if (existing != null && existing.isOpen) {
          existing
        } else {
          val txExecutor = Executors.newFixedThreadPool(2)
          val queryExecutor = Executors.newFixedThreadPool(4)
          dbExecutors.put(resolvedName, txExecutor to queryExecutor)?.let { (oldTx, oldQuery) ->
            runCatching { oldTx.shutdown() }
            runCatching { oldQuery.shutdown() }
          }
          Room.databaseBuilder(context.applicationContext, OshoDatabase::class.java, resolvedName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .setTransactionExecutor(txExecutor)
            .setQueryExecutor(queryExecutor)
            .addCallback(
              object : Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                  super.onOpen(db)
                  runCatching {
                    db.query("PRAGMA busy_timeout = 5000").close()
                    db.query("PRAGMA cache_size = -16000").close()
                    db.query("PRAGMA wal_autocheckpoint = 1000").close()
                    db.query("PRAGMA synchronous = NORMAL").close()
                    db.query("PRAGMA temp_store = MEMORY").close()
                  }
                }
              }
            )
            .addMigrations(
              MIGRATION_1_2,
              MIGRATION_2_3,
              MIGRATION_3_4,
              MIGRATION_4_5,
              MIGRATION_5_6,
              MIGRATION_6_7,
              MIGRATION_7_8,
              MIGRATION_8_9,
              MIGRATION_9_10,
              MIGRATION_10_11,
              MIGRATION_11_12,
              MIGRATION_12_13,
              MIGRATION_13_14,
              MIGRATION_14_15,
              object : Migration(15, 16) {
                override fun migrate(db: SupportSQLiteDatabase) {
                  db.execSQL(
                    "ALTER TABLE `transcript_cache` ADD COLUMN `sourceOrigin` TEXT NOT NULL DEFAULT 'GENERATED_NOTES'"
                  )
                }
              },
              object : Migration(16, 17) {
                override fun migrate(db: SupportSQLiteDatabase) {
                  // Refresh cached YouTube VTT captions so fixed deduplication & single-line
                  // splitting take effect
                  db.execSQL(
                    "DELETE FROM `transcript_cache` WHERE `sourceOrigin` = 'OFFICIAL_CAPTIONS'"
                  )
                }
              },
              object : Migration(17, 18) {
                override fun migrate(db: SupportSQLiteDatabase) {
                  db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `transcript_cache_fts` USING FTS4(`episodeTitle` TEXT NOT NULL, `seriesTitle` TEXT NOT NULL, `fullText` TEXT NOT NULL, content=`transcript_cache`)"
                  )
                  db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_transcript_cache_fts_BEFORE_UPDATE` BEFORE UPDATE ON `transcript_cache` BEGIN DELETE FROM `transcript_cache_fts` WHERE `docid`=OLD.`rowid`; END"
                  )
                  db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_transcript_cache_fts_BEFORE_DELETE` BEFORE DELETE ON `transcript_cache` BEGIN DELETE FROM `transcript_cache_fts` WHERE `docid`=OLD.`rowid`; END"
                  )
                  db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_transcript_cache_fts_AFTER_UPDATE` AFTER UPDATE ON `transcript_cache` BEGIN INSERT INTO `transcript_cache_fts`(`docid`, `episodeTitle`, `seriesTitle`, `fullText`) VALUES (NEW.`rowid`, NEW.`episodeTitle`, NEW.`seriesTitle`, NEW.`fullText`); END"
                  )
                  db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS `room_fts_content_sync_transcript_cache_fts_AFTER_INSERT` AFTER INSERT ON `transcript_cache` BEGIN INSERT INTO `transcript_cache_fts`(`docid`, `episodeTitle`, `seriesTitle`, `fullText`) VALUES (NEW.`rowid`, NEW.`episodeTitle`, NEW.`seriesTitle`, NEW.`fullText`); END"
                  )
                  // Remove synthetic description/VAD fallback rows before building verified FTS
                  // index
                  db.execSQL(
                    "DELETE FROM `transcript_cache` WHERE `sourceOrigin` = 'GENERATED_NOTES' OR `fullText` LIKE 'Spoken passage %'"
                  )
                  db.execSQL(
                    "INSERT INTO `transcript_cache_fts`(`transcript_cache_fts`) VALUES ('rebuild')"
                  )
                }
              },
              object : Migration(18, 19) {
                override fun migrate(db: SupportSQLiteDatabase) {
                  db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `book_cover_overrides` (
                                            `normalizedBookKey` TEXT NOT NULL,
                                            `title` TEXT NOT NULL,
                                            `author` TEXT NOT NULL,
                                            `coverUrl` TEXT NOT NULL,
                                            `fetchedAt` INTEGER NOT NULL,
                                            PRIMARY KEY(`normalizedBookKey`)
                                        )"""
                  )
                }
              },
              object : Migration(19, 20) {
                override fun migrate(db: SupportSQLiteDatabase) {
                  db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `discovered_shows` (
                                            `playlistSlug` TEXT NOT NULL,
                                            `parentChannelSlug` TEXT NOT NULL,
                                            `parentChannelName` TEXT NOT NULL,
                                            `title` TEXT NOT NULL,
                                            `language` TEXT NOT NULL,
                                            `episodeCount` INTEGER NOT NULL,
                                            `imageUrl` TEXT,
                                            `topicTagsCsv` TEXT NOT NULL,
                                            `affinityScore` REAL NOT NULL,
                                            `lastUpdatedAtMs` INTEGER NOT NULL,
                                            PRIMARY KEY(`playlistSlug`)
                                        )"""
                  )
                  db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_discovered_shows_parentChannelSlug` ON `discovered_shows` (`parentChannelSlug`)"
                  )
                  db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_discovered_shows_language` ON `discovered_shows` (`language`)"
                  )
                  db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_discovered_shows_affinityScore` ON `discovered_shows` (`affinityScore`)"
                  )
                }
              },
              object : Migration(20, 21) {
                override fun migrate(db: SupportSQLiteDatabase) {
                  db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `creator_bandit_stats` (
                                            `creatorKey` TEXT NOT NULL,
                                            `alpha` REAL NOT NULL,
                                            `beta` REAL NOT NULL,
                                            `totalWatchVideoMs` INTEGER NOT NULL,
                                            `totalAudioListenMs` INTEGER NOT NULL,
                                            `avgCompletionRatio` REAL NOT NULL,
                                            `lastInteractedAt` INTEGER NOT NULL,
                                            PRIMARY KEY(`creatorKey`)
                                        )"""
                  )
                  db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `user_topic_vectors` (
                                            `topicId` TEXT NOT NULL,
                                            `dayAffinity` REAL NOT NULL,
                                            `nightAffinity` REAL NOT NULL,
                                            `skipPenalty` REAL NOT NULL,
                                            `preferredDurationMs` INTEGER NOT NULL,
                                            `updatedAt` INTEGER NOT NULL,
                                            PRIMARY KEY(`topicId`)
                                        )"""
                  )
                  db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `episode_retention_metrics` (
                                            `slug` TEXT NOT NULL,
                                            `viewCount` INTEGER NOT NULL,
                                            `likeCount` INTEGER NOT NULL,
                                            `commentCount` INTEGER NOT NULL,
                                            `durationMs` INTEGER NOT NULL,
                                            `surgeRatio` REAL NOT NULL,
                                            `mostReplayedPeakScore` REAL NOT NULL,
                                            `chapterCount` INTEGER NOT NULL,
                                            `retentionScore` REAL NOT NULL,
                                            `fetchedAt` INTEGER NOT NULL,
                                            PRIMARY KEY(`slug`)
                                        )"""
                  )
                }
              },
              object : Migration(21, 22) {
                override fun migrate(db: SupportSQLiteDatabase) {
                  db.execSQL(
                    "ALTER TABLE `episode_cache` ADD COLUMN `heatMarkersJson` TEXT NOT NULL DEFAULT ''"
                  )
                  db.execSQL(
                    "ALTER TABLE `episode_cache` ADD COLUMN `storyboardSpec` TEXT NOT NULL DEFAULT ''"
                  )
                  db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `youtube_feedback_queue` (
                                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                            `actionType` TEXT NOT NULL,
                                            `targetKey` TEXT NOT NULL,
                                            `payload` TEXT NOT NULL,
                                            `attempts` INTEGER NOT NULL,
                                            `createdAt` INTEGER NOT NULL
                                        )"""
                  )
                  db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_youtube_feedback_queue_createdAt` ON `youtube_feedback_queue` (`createdAt`)"
                  )
                }
              },
              MIGRATION_22_23,
            )
            .build()
            .also { instances[resolvedName] = it }
        }
      }
    }

    fun closeInstance(dbName: String) {
      val resolvedName = dbName.ifBlank { "osho_stream.db" }
      synchronized(this) {
        instances.remove(resolvedName)?.let { db -> runCatching { if (db.isOpen) db.close() } }
        dbExecutors.remove(resolvedName)?.let { (txExec, queryExec) ->
          runCatching { txExec.shutdown() }
          runCatching { queryExec.shutdown() }
        }
      }
    }
  }
}
