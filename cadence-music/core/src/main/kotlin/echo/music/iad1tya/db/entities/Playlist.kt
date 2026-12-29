package echo.music.iad1tya.db.entities

import androidx.compose.runtime.Immutable
import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

@Immutable
data class Playlist(
  @Embedded val playlist: PlaylistEntity,
  val songCount: Int,
  @Relation(
    entity = SongEntity::class,
    entityColumn = "id",
    parentColumn = "id",
    projection = ["thumbnailUrl"],
    associateBy =
      Junction(
        value = PlaylistSongMapPreview::class,
        parentColumn = "playlistId",
        entityColumn = "songId",
      ),
  )
  val songThumbnails: List<String?>,
) : LocalItem() {
  override val id: String
    get() = playlist.id

  override val title: String
    get() = playlist.name

  override val thumbnailUrl: String?
    get() = null

  val thumbnails: List<String>
    get() {
      val explicit = playlist.thumbnailUrl?.takeIf { it.isNotBlank() }
      val fromSongs = songThumbnails.filterNotNull().filter { it.isNotBlank() }.distinct()
      return when {
        explicit != null -> listOf(explicit)
        fromSongs.isNotEmpty() -> fromSongs.take(4)
        else -> emptyList()
      }
    }
}
