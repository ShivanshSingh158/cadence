package echo.music.iad1tya.db.entities

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Cached podcast/long-form video feed item for instant 0 ms Podcasts tab startup.
 * Populated silently by [NewEpisodesWorker] and on-demand refreshes from:
 * - `FOLLOWED`: chronological `UULF` Atom RSS uploads from followed `UC...` channels
 * - `RELATED`: YouTube's real `raw.relatedVideos` graph seeded by recent plays (≥ 5 min) or saves
 * - `DISCOVER`: purity-filtered cold-start / topic discovery items
 */
@Immutable
@Entity(
  tableName = "podcast_feed_items",
  indices = [
    Index(value = ["feedBucket", "publishedAtMs"]),
    Index(value = ["channelId"]),
  ],
)
data class PodcastFeedItemEntity(
  @PrimaryKey val videoId: String,
  @ColumnInfo(defaultValue = "") val channelId: String = "",
  @ColumnInfo(defaultValue = "") val channelName: String = "",
  @ColumnInfo(defaultValue = "") val channelAvatarUrl: String = "",
  @ColumnInfo(defaultValue = "") val title: String = "",
  @ColumnInfo(defaultValue = "0") val durationSec: Int = 0,
  @ColumnInfo(defaultValue = "") val thumbnailUrl: String = "",
  @ColumnInfo(defaultValue = "0") val publishedAtMs: Long = 0L,
  @ColumnInfo(defaultValue = "") val publishedLabel: String = "",
  @ColumnInfo(defaultValue = BUCKET_DISCOVER) val feedBucket: String = BUCKET_DISCOVER,
  @ColumnInfo(defaultValue = "") val seedEpisodeTitle: String = "",
  @ColumnInfo(defaultValue = "1") val isVideoCandidate: Boolean = true,
  @ColumnInfo(defaultValue = "mixed") val languageHint: String = "mixed",
  @ColumnInfo(defaultValue = "0") val cachedAtMs: Long = System.currentTimeMillis(),
) {
  companion object {
    const val BUCKET_FOLLOWED = "FOLLOWED"
    const val BUCKET_RELATED = "RELATED"
    const val BUCKET_DISCOVER = "DISCOVER"
  }
}

/**
 * Explicit user "Hide channel / Not interested" exclusion for discovery & related feeds.
 * Never inferred from accidental taps or short skips.
 */
@Immutable
@Entity(tableName = "hidden_podcast_channels")
data class HiddenPodcastChannelEntity(
  @PrimaryKey val channelKey: String,
  @ColumnInfo(defaultValue = "") val channelName: String = "",
  @ColumnInfo(defaultValue = "0") val hiddenAtMs: Long = System.currentTimeMillis(),
)
