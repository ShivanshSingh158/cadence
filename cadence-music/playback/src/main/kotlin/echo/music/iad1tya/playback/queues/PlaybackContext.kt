package echo.music.iad1tya.playback.queues

/**
 * Snapshot of where a playback queue was started from, persisted with each [Event] so Recents
 * can accurately display playlists, Spotify mixes, albums/singles, Liked Songs, artists, and
 * podcast shows instead of guessing by artist.
 */
data class PlaybackContext(
  val type: String,
  val id: String? = null,
  val title: String? = null,
  val subtitle: String? = null,
  val thumbnailUrl: String? = null,
) {
  companion object {
    const val TYPE_LIKED_SONGS = "LIKED_SONGS"
    const val TYPE_PLAYLIST_LOCAL = "PLAYLIST_LOCAL"
    const val TYPE_PLAYLIST_YT = "PLAYLIST_YT"
    const val TYPE_PLAYLIST_SPOTIFY = "PLAYLIST_SPOTIFY"
    const val TYPE_ALBUM = "ALBUM"
    const val TYPE_SINGLE = "SINGLE"
    const val TYPE_SPOTIFY_ALBUM = "SPOTIFY_ALBUM"
    const val TYPE_SPOTIFY_SINGLE = "SPOTIFY_SINGLE"
    const val TYPE_ARTIST = "ARTIST"
    const val TYPE_PODCAST_SHOW = "PODCAST_SHOW"
    const val TYPE_RADIO = "RADIO"
    const val TYPE_LOCAL_FILES = "LOCAL_FILES"
    const val TYPE_DOWNLOADS = "DOWNLOADS"
    const val TYPE_TOP_50 = "TOP_50"
  }
}
