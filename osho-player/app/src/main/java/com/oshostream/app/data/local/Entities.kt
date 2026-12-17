package com.oshostream.app.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

const val LISTEN_LATER_PLAYLIST_ID = "listen_later"

@Immutable
@Entity(
    tableName = "playback_progress",
    indices = [
        Index(value = ["seriesSlug"]),
        Index(value = ["lastPlayedAt"]),
        Index(value = ["seriesSlug", "isCompleted", "lastPlayedAt"], name = "index_playback_progress_comp_series")
    ]
)
data class PlaybackProgressEntity(
    @PrimaryKey val episodeSlug: String,
    val seriesSlug: String,
    val seriesTitle: String,
    val episodeTitle: String,
    val imageUrl: String?,
    val audioUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val playbackSpeed: Float = 1.0f,
    val lastPlayedAt: Long = System.currentTimeMillis(),
    val isCompleted: Boolean = false,
    val sourcePlaylistSlug: String = "",
    val sourcePlaylistTitle: String = "",
    val lastHourBucket: Int = -1
)

@Immutable
@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["episodeSlug"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeSlug: String,
    val episodeTitle: String,
    val seriesTitle: String,
    val timestampMs: Long,
    val note: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "downloads",
    indices = [Index(value = ["seriesSlug"])]
)
data class DownloadEntity(
    @PrimaryKey val episodeSlug: String,
    val seriesSlug: String,
    val seriesTitle: String,
    val episodeTitle: String,
    val audioUrl: String,
    val localPath: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val imageUrl: String?,
    val downloadedAt: Long = System.currentTimeMillis(),
    val localVideoPath: String? = null,
    val waveformPeaksCsv: String? = null
)

@Immutable
@Entity(tableName = "series_cache")
data class SeriesCacheEntity(
    @PrimaryKey val slug: String,
    val title: String,
    val language: String,
    val episodeCount: Int,
    val imageUrl: String?,
    val synopsis: String = "",
    val lastSyncedAt: Long = System.currentTimeMillis(),
    val sourceType: String = "OSHO_WORLD",
    val channelHandle: String = "",
    val canonicalChannelId: String = "",
    val subscriberCount: Long = -1L,
    val totalCatalogCount: Int = 0,
    val topVideoId: String = "",
    val feedEtag: String = "",
    val continuationJson: String = "",
    val relatedPlaylistsJson: String = "",
    val lastOpenedAtMs: Long = 0L
)

@Immutable
@Entity(
    tableName = "episode_cache",
    indices = [
        Index(value = ["seriesSlug"]),
        Index(value = ["durationMs", "cachedAt"], name = "index_episode_cache_dur_ts")
    ]
)
data class EpisodeCacheEntity(
    @PrimaryKey val slug: String,
    val seriesSlug: String,
    val seriesTitle: String,
    val title: String,
    val episodeIndex: Int,
    val durationText: String,
    val durationMs: Long,
    val audioUrl: String,
    val imageUrl: String?,
    val description: String = "",
    val language: String = "hindi",
    val cachedAt: Long = System.currentTimeMillis(),
    val audioBitrateKbps: Int = 0,
    val qualityScore: Float = 0f,
    val primaryGenreId: String = "",
    val subGenresCsv: String = "",
    val tagsCsv: String = "",
    val youtubeCategory: String = "",
    val likeRatio: Float = 0f,
    val spokenFormat: String = "",
    val sourceType: String = "OSHO_WORLD",
    val publishedDate: String = "",
    val publishedEpochSec: Long = 0L,
    val channelAvatarUrl: String? = null,
    val heatMarkersJson: String = "",
    val storyboardSpec: String = ""
)

@Fts4(contentEntity = EpisodeCacheEntity::class)
@Entity(tableName = "episode_cache_fts")
data class EpisodeCacheFts(
    val title: String,
    val seriesTitle: String,
    val description: String,
    val tagsCsv: String
)

@Immutable
@Entity(tableName = "saved_series")
data class SavedSeriesEntity(
    @PrimaryKey val seriesSlug: String,
    val title: String,
    val language: String,
    val episodeCount: Int,
    val imageUrl: String?,
    val savedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val queryText: String,
    val searchedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "listening_events",
    indices = [
        Index(value = ["seriesSlug"]),
        Index(value = ["recordedAt"])
    ]
)
data class ListeningEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeSlug: String,
    val seriesSlug: String,
    val language: String,
    val hourOfDay: Int,
    val durationMs: Long,
    val listenedMs: Long,
    val completed: Boolean,
    val recordedAt: Long = System.currentTimeMillis(),
    val signalType: String = "PLAY",
    val playbackSpeed: Float = 1.0f,
    val isVideoMode: Boolean = false,
    val outputRoute: String = "speaker",
    val rewindCount: Int = 0,
    val forwardJumpCount: Int = 0,
    val creatorKey: String = ""
)

@Entity(tableName = "transcript_cache")
data class TranscriptCacheEntity(
    @PrimaryKey val episodeSlug: String,
    val episodeTitle: String,
    val seriesSlug: String,
    val seriesTitle: String,
    val fullText: String,
    val linesJson: String,
    val isWordAligned: Boolean,
    val cachedAt: Long = System.currentTimeMillis(),
    val sourceOrigin: String = "GENERATED_NOTES"
)

@Fts4(contentEntity = TranscriptCacheEntity::class)
@Entity(tableName = "transcript_cache_fts")
data class TranscriptCacheFts(
    val episodeTitle: String,
    val seriesTitle: String,
    val fullText: String
)

@Immutable
@Entity(tableName = "followed_channels")
data class FollowedChannelEntity(
    @PrimaryKey val channelId: String,
    val channelName: String,
    val channelUrl: String,
    val avatarUrl: String?,
    val followedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "home_feed_cache")
data class HomeFeedCacheEntity(
    @PrimaryKey val cacheKey: String,
    val payloadJson: String,
    val cachedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "custom_playlists")
data class CustomPlaylistEntity(
    @PrimaryKey val playlistId: String,
    val name: String,
    val description: String = "",
    val coverImageUrl: String? = null,
    val sortOrderMode: String = "custom",
    val lastPlayedAt: Long = 0L,
    val isRoutineGenerated: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "playlist_tracks",
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["playlistId", "episodeSlug"], unique = true)
    ]
)
data class PlaylistTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: String,
    val episodeSlug: String,
    val seriesSlug: String,
    val seriesTitle: String,
    val episodeTitle: String,
    val durationText: String,
    val durationMs: Long,
    val audioUrl: String,
    val imageUrl: String?,
    val language: String = "hindi",
    val sourceType: String = "OSHO_WORLD",
    val creatorName: String = "",
    val positionOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "pinned_library_items")
data class PinnedLibraryItemEntity(
    @PrimaryKey val itemKey: String,
    val itemType: String, // "series" | "channel" | "playlist"
    val pinnedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "series_playback_prefs")
data class SeriesPlaybackPrefsEntity(
    @PrimaryKey val seriesSlug: String,
    val customSpeed: Float? = null,
    val introSkipSec: Int = 0,
    val outroSkipSec: Int = 0,
    val autoDownloadNext: Boolean = false,
    val autoDeleteCompleted: Boolean = false,
    val notifyNewEpisodes: Boolean = false
)

@Immutable
@Entity(
    tableName = "channel_feed_items",
    indices = [
        Index(value = ["channelId"]),
        Index(value = ["discoveredAt"])
    ]
)
data class ChannelFeedItemEntity(
    @PrimaryKey val videoId: String,
    val channelId: String,
    val channelName: String,
    val channelAvatarUrl: String?,
    val title: String,
    val durationText: String,
    val durationMs: Long,
    val thumbnailUrl: String?,
    val publishedLabel: String = "",
    val discoveredAt: Long = System.currentTimeMillis(),
    val isSeen: Boolean = false
)

@Immutable
@Entity(tableName = "disliked_recommendations")
data class DislikedRecommendationEntity(
    @PrimaryKey val targetKey: String,
    val kind: String = "series",
    val dismissedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "youtube_related_graph",
    indices = [
        Index(value = ["sourceVideoId"]),
        Index(value = ["discoveredAt"])
    ]
)
data class YouTubeRelatedEntity(
    @PrimaryKey val edgeKey: String, // "${sourceVideoId}_${targetId}"
    val sourceVideoId: String,
    val targetId: String,
    val targetType: String = "video", // "video" | "playlist"
    val title: String,
    val uploaderName: String,
    val uploaderHandle: String? = null,
    val thumbUrl: String? = null,
    val avatarUrl: String? = null,
    val durationMs: Long = 0L,
    val viewCount: Long = 0L,
    val languageHint: String = "all",
    val discoveredAt: Long = System.currentTimeMillis(),
    val primaryGenreId: String = "",
    val tagsCsv: String = ""
)

@Immutable
@Entity(tableName = "recommendation_impressions",
    indices = [
        Index(value = ["itemKey"]),
        Index(value = ["shelfId"]),
        Index(value = ["cooldownUntilAt"])
    ]
)
data class RecommendationImpressionEntity(
    @PrimaryKey val impressionKey: String, // "${shelfId}::${itemKey}"
    val itemKey: String,
    val shelfId: String,
    val impressionCount: Int = 1,
    val lastSessionEpoch: Int = 0,
    val lastShownAt: Long = System.currentTimeMillis(),
    val engagedAt: Long? = null,
    val cooldownUntilAt: Long? = null
)

@Immutable
@Entity(
    tableName = "discovered_channels",
    indices = [
        Index(value = ["language"]),
        Index(value = ["lastCheckedAt"])
    ]
)
data class DiscoveredChannelEntity(
    @PrimaryKey val channelHandle: String,
    val channelName: String,
    val avatarUrl: String? = null,
    val subscriberCount: Long = 0L,
    val medianDurationMs: Long = 0L,
    val slopScore: Float = 0f,
    val language: String = "all",
    val themeTagsCsv: String = "",
    val lastCheckedAt: Long = System.currentTimeMillis(),
    val primaryGenreId: String = "",
    val subGenresCsv: String = "",
    val avgLikeRatio: Float = 0f,
    val podcastPlaylistCount: Int = 0
)

@Immutable
@Entity(
    tableName = "entity_edges",
    indices = [
        Index(value = ["itemKey"]),
        Index(value = ["entityKey"])
    ]
)
data class EntityEdgeEntity(
    @PrimaryKey val edgeKey: String, // "${itemKey}::${entityKey}"
    val itemKey: String,
    val entityKey: String,
    val entityLabel: String,
    val entityType: String, // "guest" | "thinker" | "hashtag" | "topic"
    val confidence: Float = 1.0f,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "user_genre_weights")
data class UserGenreWeightEntity(
    @PrimaryKey val genreId: String,
    val preferenceMode: String = "NORMAL", // "BOOST" | "NORMAL" | "MUTE"
    val explicitWeight: Float = 1.0f,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "genre_discovery_cursors")
data class GenreDiscoveryCursorEntity(
    @PrimaryKey val genreId: String,
    val lastCrawledAt: Long = 0L,
    val crawledCount: Int = 0,
    val sampleQueriesUsed: String = ""
)

@Immutable
@Entity(
    tableName = "sync_outbox",
    indices = [Index(value = ["updatedAt"])]
)
data class SyncOutboxEntity(
    @PrimaryKey val outboxKey: String, // "${entityType}::${entityKey}"
    val entityType: String,
    val entityKey: String,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "listening_transitions",
    indices = [
        Index(value = ["fromKey"]),
        Index(value = ["toKey"])
    ]
)
data class ListeningTransitionEntity(
    @PrimaryKey val edgeKey: String, // "${fromKey}::${toKey}"
    val fromKey: String,
    val toKey: String,
    val transitionKind: String = "series", // "series" | "genre" | "creator"
    val count: Int = 1,
    val lastAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "book_cover_overrides")
data class BookCoverOverrideEntity(
    @PrimaryKey val normalizedBookKey: String,
    val title: String,
    val author: String,
    val coverUrl: String,
    val fetchedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "discovered_shows",
    indices = [
        Index(value = ["parentChannelSlug"]),
        Index(value = ["language"]),
        Index(value = ["affinityScore"])
    ]
)
data class DiscoveredShowEntity(
    @PrimaryKey val playlistSlug: String,       // "ytp:<id>"
    val parentChannelSlug: String,              // "ytch:@handle"
    val parentChannelName: String,
    val title: String,
    val language: String = "hindi",
    val episodeCount: Int = 0,
    val imageUrl: String? = null,
    val topicTagsCsv: String = "",
    val affinityScore: Float = 0.5f,
    val lastUpdatedAtMs: Long = System.currentTimeMillis()
)

fun DiscoveredShowEntity.toDiscourseSeries(): com.oshostream.app.data.model.DiscourseSeries =
    com.oshostream.app.data.model.DiscourseSeries(
        slug = playlistSlug,
        title = title,
        language = language,
        episodeCount = episodeCount,
        imageUrl = imageUrl,
        sourceType = com.oshostream.app.data.model.ContentSource.YOUTUBE_PLAYLIST,
        channelId = parentChannelSlug.removePrefix("ytch:"),
        channelName = parentChannelName,
        tags = topicTagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
    )

fun PlaylistTrackEntity.toDiscourseEpisode(): com.oshostream.app.data.model.DiscourseEpisode {
    val parsedSource = runCatching {
        com.oshostream.app.data.model.ContentSource.valueOf(sourceType)
    }.getOrDefault(com.oshostream.app.data.model.ContentSource.OSHO_WORLD)
    return com.oshostream.app.data.model.DiscourseEpisode(
        slug = episodeSlug,
        seriesSlug = seriesSlug,
        seriesTitle = seriesTitle.ifBlank { creatorName },
        title = episodeTitle,
        index = positionOrder + 1,
        durationText = durationText,
        durationMs = durationMs,
        audioUrl = audioUrl,
        imageUrl = imageUrl,
        language = language,
        sourceType = parsedSource,
        creatorHandle = if (seriesSlug.startsWith("ytch:")) seriesSlug.removePrefix("ytch:") else ""
    )
}

fun ChannelFeedItemEntity.toDiscourseEpisode(): com.oshostream.app.data.model.DiscourseEpisode {
    val cleanId = videoId.removePrefix("ytv:")
    return com.oshostream.app.data.model.DiscourseEpisode(
        slug = "ytv:$cleanId",
        seriesSlug = "ytch:$channelId",
        seriesTitle = channelName,
        title = title,
        index = 0,
        durationText = durationText,
        durationMs = durationMs,
        audioUrl = "",
        imageUrl = thumbnailUrl,
        publishedDate = publishedLabel,
        channelAvatarUrl = channelAvatarUrl,
        language = "all",
        sourceType = com.oshostream.app.data.model.ContentSource.YOUTUBE_CHANNEL,
        creatorHandle = channelId
    )
}

@Immutable
@Entity(tableName = "creator_bandit_stats")
data class CreatorBanditStatsEntity(
    @PrimaryKey val creatorKey: String,
    val alpha: Float = 2.0f,
    val beta: Float = 1.0f,
    val totalWatchVideoMs: Long = 0L,
    val totalAudioListenMs: Long = 0L,
    val avgCompletionRatio: Float = 0.5f,
    val lastInteractedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "user_topic_vectors")
data class UserTopicVectorEntity(
    @PrimaryKey val topicId: String,
    val dayAffinity: Float = 0f,
    val nightAffinity: Float = 0f,
    val skipPenalty: Float = 0f,
    val preferredDurationMs: Long = 1_800_000L,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "episode_retention_metrics")
data class EpisodeRetentionMetricEntity(
    @PrimaryKey val slug: String,
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val durationMs: Long = 0L,
    val surgeRatio: Float = 1.0f,
    val mostReplayedPeakScore: Float = 0.5f,
    val chapterCount: Int = 0,
    val retentionScore: Float = 0.5f,
    val fetchedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "youtube_feedback_queue",
    indices = [
        Index(value = ["createdAt"])
    ]
)
data class YouTubeFeedbackQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val actionType: String, // "FEEDBACK" | "WATCHTIME" | "LIKE" | "DISLIKE" | "SUBSCRIBE" | "PLAYLIST_ADD"
    val targetKey: String,
    val payload: String,
    val attempts: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
