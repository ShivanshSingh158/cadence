package echo.music.iad1tya.musicflow

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class SeedLeadTrack(
  val spotifyTrackId: String? = null,
  val youtubeVideoId: String? = null,
  val title: String,
  val artist: String,
  val album: String = "",
  val coverUrl: String? = null,
  val durationMs: Int = 0,
  val canvasUrl: String? = null,
)

/**
 * Defines how a Music Flow ("For You") session is seeded when launched.
 */
sealed interface MusicFlowSeed {
  data object Global : MusicFlowSeed

  enum class PlaylistSource {
    SPOTIFY,
    YOUTUBE,
    LOCAL,
    AUTO_LIKED,
    AUTO_DOWNLOADED,
  }

  data class Playlist(
    val source: PlaylistSource,
    val playlistId: String,
    val title: String,
    val coverUrl: String? = null,
    val fallbackVideoId: String? = null,
    val shuffle: Boolean = true,
    val leadTrack: SeedLeadTrack? = null,
  ) : MusicFlowSeed

  data class ArtistSongs(
    val artistId: String?,
    val artistName: String,
    val fallbackVideoId: String? = null,
  ) : MusicFlowSeed

  data class SimilarToArtist(
    val artistId: String?,
    val artistName: String,
    val fallbackVideoId: String? = null,
  ) : MusicFlowSeed

  data class SimilarToSong(
    val videoId: String,
    val songTitle: String,
    val artistName: String,
  ) : MusicFlowSeed

  val isExploreSeed: Boolean
    get() = this !is Global

  val displayTitle: String?
    get() =
      when (this) {
        Global -> null
        is Playlist -> title
        is ArtistSongs -> artistName
        is SimilarToArtist -> "Similar to $artistName"
        is SimilarToSong -> "Similar to $songTitle"
      }
}

/**
 * Lightweight in-process handoff bus for launching MusicFlowScreen with a specific seed
 * without URL-encoding arbitrary track/artist strings into Navigation routes.
 */
object MusicFlowSeedBus {
  private val _pending = MutableStateFlow<MusicFlowSeed?>(null)
  val pending: StateFlow<MusicFlowSeed?> = _pending.asStateFlow()

  fun set(seed: MusicFlowSeed) {
    _pending.value = seed
  }

  fun consume(): MusicFlowSeed? {
    val current = _pending.value
    _pending.value = null
    return current
  }
}
