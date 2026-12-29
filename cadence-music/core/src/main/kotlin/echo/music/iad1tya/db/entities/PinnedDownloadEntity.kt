package echo.music.iad1tya.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Durable pin registry for Cadence's unified `media_store` cache.
 *
 * Playing a song writes its bytes into the shared LRU `SimpleCache`. Tapping Download simply
 * inserts a row here in < 1 ms (zero bytes copied, zero network calls). [PinAwareLruCacheEvictor]
 * exempts every pinned `mediaId` from LRU eviction and free-space trimming.
 */
@Entity(
  tableName = "pinned_download",
  indices =
    [
      Index(value = ["pinnedAtMs"]),
      Index(value = ["needsQualityUpgrade", "pinnedAtMs"]),
    ],
)
data class PinnedDownloadEntity(
  @PrimaryKey val mediaId: String,
  @ColumnInfo(defaultValue = "SONG") val collectionType: String = TYPE_SONG,
  @ColumnInfo(defaultValue = "youtube") val source: String = SOURCE_YOUTUBE,
  @ColumnInfo(defaultValue = "0") val pinnedBitrateBps: Int = 0,
  @ColumnInfo(defaultValue = "HIGH") val targetQuality: String = "HIGH",
  @ColumnInfo(defaultValue = "0") val needsQualityUpgrade: Boolean = false,
  @ColumnInfo(defaultValue = "0") val contentLength: Long = 0L,
  @ColumnInfo(defaultValue = "0") val pinnedAtMs: Long = System.currentTimeMillis(),
  @ColumnInfo(defaultValue = "0") val isAutoDownload: Boolean = false,
  @ColumnInfo(defaultValue = "0") val downloadOrder: Int = 0,
) {
  companion object {
    const val TYPE_SONG = "SONG"
    const val TYPE_PODCAST = "PODCAST"
    const val SOURCE_JIOSAAVN = "jiosaavn"
    const val SOURCE_YOUTUBE = "youtube"
    const val SOURCE_LOCAL = "local"
  }
}
