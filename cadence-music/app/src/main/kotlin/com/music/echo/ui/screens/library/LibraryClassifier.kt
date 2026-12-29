package echo.music.iad1tya.ui.screens.library

import com.music.innertube.pages.PodcastPage
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.PlaylistEntity

/**
 * Single canonical rule set for classifying, routing, naming, and guarding every item in
 * Your Library (Playlists, Podcasts, Your Episodes, New Episodes, Spotify & YT Music).
 *
 * Zero hardcoded creator names and zero duplicate ID conventions.
 */
object LibraryClassifier {
  const val SPOTIFY_PLAYLIST_PREFIX = "SP_"
  const val SPOTIFY_PLAYLIST_LEGACY_PREFIX = "sp_pl_"
  const val SPOTIFY_ALBUM_PREFIX = "SP_ALB_"
  const val SPOTIFY_ARTIST_PREFIX = "SP_ART_"
  const val SPOTIFY_BROWSE_PREFIX = "spotify:"

  fun spotifyPlaylistDbId(spotifyId: String): String =
    if (spotifyId.startsWith(SPOTIFY_PLAYLIST_PREFIX)) spotifyId
    else "$SPOTIFY_PLAYLIST_PREFIX${spotifyId.removePrefix(SPOTIFY_PLAYLIST_LEGACY_PREFIX)}"

  fun spotifyAlbumDbId(spotifyId: String): String =
    if (spotifyId.startsWith(SPOTIFY_ALBUM_PREFIX)) spotifyId
    else "$SPOTIFY_ALBUM_PREFIX$spotifyId"

  fun spotifyArtistDbId(spotifyId: String): String =
    if (spotifyId.startsWith(SPOTIFY_ARTIST_PREFIX)) spotifyId
    else "$SPOTIFY_ARTIST_PREFIX$spotifyId"

  fun isSpotifyArtist(artistId: String): Boolean =
    artistId.startsWith(SPOTIFY_ARTIST_PREFIX)

  fun isSpotifyPlaylist(entity: PlaylistEntity): Boolean =
    entity.id.startsWith(SPOTIFY_PLAYLIST_PREFIX) ||
      entity.id.startsWith("SP_PL_") ||
      entity.id.startsWith(SPOTIFY_PLAYLIST_LEGACY_PREFIX) ||
      entity.browseId?.startsWith(SPOTIFY_BROWSE_PREFIX) == true

  fun isSpotifyAlbum(albumId: String): Boolean =
    albumId.startsWith(SPOTIFY_ALBUM_PREFIX)

  fun spotifyRawPlaylistId(entity: PlaylistEntity): String? =
    when {
      entity.browseId?.startsWith(SPOTIFY_BROWSE_PREFIX) == true ->
        entity.browseId!!.removePrefix(SPOTIFY_BROWSE_PREFIX)
      entity.id.startsWith("SP_PL_") ->
        entity.id.removePrefix("SP_PL_")
      entity.id.startsWith(SPOTIFY_PLAYLIST_PREFIX) ->
        entity.id.removePrefix(SPOTIFY_PLAYLIST_PREFIX)
      entity.id.startsWith(SPOTIFY_PLAYLIST_LEGACY_PREFIX) ->
        entity.id.removePrefix(SPOTIFY_PLAYLIST_LEGACY_PREFIX)
      else -> null
    }

  fun isYourEpisodes(entity: PlaylistEntity): Boolean =
    entity.id == PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID

  /** True ONLY for Spotify's canonical "Your Episodes" playlist (never hides a user playlist by name!). */
  fun isSpotifyYourEpisodes(entity: PlaylistEntity): Boolean =
    entity.id == "SP_37i9dQZF1FgnTBfUlzkeKt" ||
      entity.browseId == "spotify:37i9dQZF1FgnTBfUlzkeKt"

  fun isNewEpisodes(entity: PlaylistEntity): Boolean =
    entity.browseId == "SE" ||
      entity.browseId == "RDPN"

  fun isSystemSpecial(entity: PlaylistEntity): Boolean =
    entity.id == PlaylistEntity.LIKED_PLAYLIST_ID ||
      entity.id == PlaylistEntity.DOWNLOADED_PLAYLIST_ID ||
      isYourEpisodes(entity) ||
      isSpotifyYourEpisodes(entity) ||
      isNewEpisodes(entity)

  /**
   * True when [entity] represents a podcast show (channel or official show playlist).
   * Resilient against cleared SharedPreferences by checking canonical browseId/id prefixes too.
   */
  fun isPodcastShow(entity: PlaylistEntity, prefShowIds: Set<String> = emptySet()): Boolean {
    if (isSpotifyPlaylist(entity) || isYourEpisodes(entity) || isNewEpisodes(entity)) return false
    val bId = entity.browseId.orEmpty()
    val normBid = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(bId)
    val normId = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(entity.id)
    return (bId.isNotEmpty() && (PodcastPage.isShowBrowseId(bId) || bId in prefShowIds || normBid in prefShowIds)) ||
      entity.id in prefShowIds ||
      normId in prefShowIds ||
      bId.startsWith("UC") ||
      entity.id.startsWith("UC") ||
      bId.startsWith("MPSP") ||
      bId.startsWith("MPED")
  }

  /** True for user-created, YT Music, or Spotify playlists (excludes podcasts & system lists). */
  fun isRegularPlaylist(entity: PlaylistEntity, prefShowIds: Set<String> = emptySet()): Boolean =
    !isSystemSpecial(entity) && !isPodcastShow(entity, prefShowIds)

  /** True ONLY when the user can add/remove songs inside [entity]. */
  fun isEditablePlaylist(entity: PlaylistEntity, prefShowIds: Set<String> = emptySet()): Boolean =
    entity.isEditable && !isSpotifyPlaylist(entity) && isRegularPlaylist(entity, prefShowIds)

  /** Canonical navigation route for any saved album (Spotify or YouTube Music). */
  fun albumRoute(albumId: String): String =
    if (isSpotifyAlbum(albumId)) {
      "spotify_album/${albumId.removePrefix(SPOTIFY_ALBUM_PREFIX)}"
    } else {
      "album/$albumId"
    }

  /** Safe route helper for Spotify-mirrored vs YouTube Music artists. */
  fun artistRoute(artistId: String, artistName: String): String =
    if (isSpotifyArtist(artistId)) {
      "search/${android.net.Uri.encode(artistName.ifBlank { artistId.removePrefix(SPOTIFY_ARTIST_PREFIX) })}"
    } else {
      "artist/$artistId"
    }

  /** Canonical navigation route for any saved playlist or podcast show. */
  fun playlistRoute(entity: PlaylistEntity, prefShowIds: Set<String> = emptySet()): String {
    if (isYourEpisodes(entity)) {
      return "your_episodes"
    }
    if (isSpotifyPlaylist(entity)) {
      val rawId = spotifyRawPlaylistId(entity).orEmpty()
      val encTitle = android.net.Uri.encode(entity.name.ifBlank { "Playlist" })
      val encCover = android.net.Uri.encode(entity.thumbnailUrl.orEmpty())
      return "spotify_playlist/$rawId?title=$encTitle&cover=$encCover"
    }
    val bId = entity.browseId
    if (isPodcastShow(entity, prefShowIds) && !bId.isNullOrBlank()) {
      val linkedUc = echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(bId)
      return echo.music.iad1tya.podcast.PodcastIdNormalizer.resolveSafeRoute(
        rawId = bId,
        linkedChannelId = linkedUc,
        encode = { android.net.Uri.encode(it) },
      ) ?: "online_playlist/${android.net.Uri.encode(bId)}"
    }
    return if (entity.isLocal || bId.isNullOrBlank() || isEditablePlaylist(entity, prefShowIds)) {
      "local_playlist/${entity.id}"
    } else {
      "online_playlist/$bId"
    }
  }

  /** Clean subtitle describing both origin and real count (no mojibake). */
  fun playlistSubtitle(playlist: Playlist, prefShowIds: Set<String> = emptySet()): String {
    val entity = playlist.playlist
    val count = maxOf(playlist.songCount, entity.remoteSongCount ?: 0)
    if (isYourEpisodes(entity) || isNewEpisodes(entity)) {
      return when {
        count == 1 -> "1 episode"
        count > 1 -> "$count episodes"
        else -> "Podcast episodes"
      }
    }
    if (isPodcastShow(entity, prefShowIds)) {
      return when {
        count == 1 -> "Podcast • 1 episode"
        count > 1 -> "Podcast • $count episodes"
        else -> "Podcast"
      }
    }
    val sourceLabel =
      when {
        isSpotifyPlaylist(entity) -> "Spotify"
        isEditablePlaylist(entity, prefShowIds) -> "You"
        !entity.browseId.isNullOrBlank() -> "YT Music"
        else -> "You"
      }
    val countLabel =
      when {
        count == 1 -> "1 song"
        count > 1 -> "$count songs"
        else -> null
      }
    return if (countLabel != null) "Playlist • $sourceLabel • $countLabel" else "Playlist • $sourceLabel"
  }

  /** Safe local-only bookmark toggle when entity is not a regular YouTube Music playlist. */
  fun shouldUseLocalBookmarkToggle(entity: PlaylistEntity, prefShowIds: Set<String> = emptySet()): Boolean =
    isSpotifyPlaylist(entity) ||
      isSystemSpecial(entity) ||
      entity.isLocal ||
      entity.browseId.isNullOrBlank() ||
      entity.browseId!!.startsWith("UC") ||
      isPodcastShow(entity, prefShowIds)
}
