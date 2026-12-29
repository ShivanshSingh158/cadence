package echo.music.iad1tya.db.entities

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDateTime

@Immutable
@Entity(
  tableName = "event",
  indices = [Index(value = ["timestamp", "songId"])],
  foreignKeys =
    [
      ForeignKey(
        entity = SongEntity::class,
        parentColumns = ["id"],
        childColumns = ["songId"],
        onDelete = ForeignKey.CASCADE,
      ),
    ],
)
data class Event(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  @ColumnInfo(index = true) val songId: String,
  @ColumnInfo(index = true) val timestamp: LocalDateTime,
  val playTime: Long,
  @ColumnInfo(defaultValue = "NULL") val contextType: String? = null,
  @ColumnInfo(defaultValue = "NULL") val contextId: String? = null,
  @ColumnInfo(defaultValue = "NULL") val contextTitle: String? = null,
  @ColumnInfo(defaultValue = "NULL") val contextSubtitle: String? = null,
  @ColumnInfo(defaultValue = "NULL") val contextThumbnailUrl: String? = null,
)
