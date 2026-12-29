package echo.music.iad1tya.viewmodels

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.pages.HistoryPage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.constants.HistorySource
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.EventWithSong
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.playback.queues.PlaybackContext
import echo.music.iad1tya.ui.screens.library.LibraryActivitySnapshot
import echo.music.iad1tya.ui.screens.library.LibraryActivityStore
import echo.music.iad1tya.ui.screens.library.LibraryClassifier
import echo.music.iad1tya.utils.EpisodeProgress
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.PodcastShowStore
import echo.music.iad1tya.utils.SavedEpisodeRecord
import echo.music.iad1tya.utils.SavedEpisodesStore
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.reportException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class RecentsCategory(val label: String) {
  ALL("All"),
  MUSIC("Music"),
  PODCASTS("Podcasts"),
}

enum class RecentsSubFilter(val label: String) {
  ALL("All"),
  SAVED("Saved"),
  PLAYED("Played"),
}

sealed interface RecentsEntry {
  val key: String
  val timestampMs: Long
  val isPodcast: Boolean
  val isSaved: Boolean

  /** Context-mapped played songs grouped per day (e.g. Liked Songs, Cheema Y Mix, Do Pall). */
  data class PlayedContextGroup(
    override val key: String,
    override val timestampMs: Long,
    val contextType: String,
    val contextId: String?,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val route: String?,
    val isLikedSongs: Boolean,
    val isArtist: Boolean,
    override val isPodcast: Boolean,
    val events: List<EventWithSong>,
  ) : RecentsEntry {
    override val isSaved: Boolean = false
  }

  /** Legacy or standalone songs without a playlist/album context ("1 song played" / "3 songs played"). */
  data class UnnamedSongsGroup(
    override val key: String,
    override val timestampMs: Long,
    val events: List<EventWithSong>,
  ) : RecentsEntry {
    override val isPodcast: Boolean = false
    override val isSaved: Boolean = false
  }

  /** Daily rollup of songs added to Liked Songs (song cover + purple heart badge). */
  data class SavedLikedSongsGroup(
    override val key: String,
    override val timestampMs: Long,
    val songs: List<Song>,
  ) : RecentsEntry {
    override val isPodcast: Boolean = false
    override val isSaved: Boolean = true
  }

  /** Saved playlist, album/single, artist, or followed podcast show (navigates via >). */
  data class SavedCollectionItem(
    override val key: String,
    override val timestampMs: Long,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val route: String,
    val isCircular: Boolean,
    override val isPodcast: Boolean,
  ) : RecentsEntry {
    override val isSaved: Boolean = true
  }

  /** Played/in-progress podcast episode with green progress bar and remaining time. */
  data class PodcastEpisodePlayedItem(
    override val key: String,
    override val timestampMs: Long,
    val progress: EpisodeProgress,
    val showRoute: String?,
  ) : RecentsEntry {
    override val isPodcast: Boolean = true
    override val isSaved: Boolean = false
  }

  /** Daily rollup of episodes saved to Your Episodes (cover + green bookmark badge). */
  data class SavedYourEpisodesGroup(
    override val key: String,
    override val timestampMs: Long,
    val episodes: List<SavedEpisodeRecord>,
  ) : RecentsEntry {
    override val isPodcast: Boolean = true
    override val isSaved: Boolean = true
  }
}

private data class LibrarySavedBundle(
  val events: List<EventWithSong>,
  val likedSongs: List<Song>,
  val playlists: List<Playlist>,
  val albums: List<Album>,
  val artists: List<Artist>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  val database: MusicDatabase,
  private val savedEpisodesStore: SavedEpisodesStore,
  private val podcastShowStore: PodcastShowStore,
  private val libraryActivityStore: LibraryActivityStore,
) : ViewModel() {
  var historySource = MutableStateFlow(HistorySource.LOCAL)
  val historyPage = MutableStateFlow<HistoryPage?>(null)

  val rawEvents: StateFlow<List<EventWithSong>> =
    context.dataStore.data
      .map {
        try {
          it[HideVideoSongsKey] ?: false
        } catch (_: Exception) {
          false
        }
      }
      .distinctUntilChanged()
      .flatMapLatest { hideVideoSongs ->
        database.events().map { list ->
          list.filter { !hideVideoSongs || !it.song.song.isVideo }
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val savedBundle =
    combine(
      rawEvents,
      database.likedSongsByCreateDateAsc(),
      database.playlistsByCreateDateAsc(),
      database.albumsLikedByCreateDateAsc(),
      database.artistsBookmarkedByCreateDateAsc(),
    ) { events, likedSongs, playlists, albums, artists ->
      LibrarySavedBundle(
        events = events,
        likedSongs = likedSongs,
        playlists = playlists,
        albums = albums,
        artists = artists,
      )
    }

  /** Complete chronological Recents timeline grouped per day (newest first). */
  val timelineByDate: StateFlow<Map<DateAgo, List<RecentsEntry>>> =
    combine(
      savedBundle,
      PodcastProgress.entries,
      savedEpisodesStore.records,
      podcastShowStore.ids,
      libraryActivityStore.snapshot,
    ) { bundle, episodeProgress, savedEpisodes, prefShowIds, activity ->
      buildTimelineByDate(
        bundle = bundle,
        episodeProgress = episodeProgress,
        savedEpisodes = savedEpisodes,
        prefShowIds = prefShowIds,
        activity = activity,
      )
    }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

  init {
    fetchRemoteHistory()
    viewModelScope.launch(Dispatchers.IO) {
      val missingProgressIds = PodcastProgress.entries.value.values.filter { it.needsMetadata }.map { it.id }
      if (missingProgressIds.isNotEmpty()) {
        PodcastProgress.hydrateMissingMetadata(missingProgressIds, database)
      }
      savedEpisodesStore.hydrateMissingMetadata(database)
    }
  }

  fun fetchRemoteHistory() {
    viewModelScope.launch(Dispatchers.IO) {
      YouTube.musicHistory().onSuccess { historyPage.value = it }.onFailure { reportException(it) }
    }
  }

  private fun buildTimelineByDate(
    bundle: LibrarySavedBundle,
    episodeProgress: Map<String, EpisodeProgress>,
    savedEpisodes: Map<String, SavedEpisodeRecord>,
    prefShowIds: Set<String>,
    activity: LibraryActivitySnapshot,
  ): Map<DateAgo, List<RecentsEntry>> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    val allEntries = mutableListOf<Pair<LocalDate, RecentsEntry>>()

    val playlistsById = bundle.playlists.associateBy { it.playlist.id }
    val playlistsByBrowseId =
      bundle.playlists.mapNotNull { pl -> pl.playlist.browseId?.let { it to pl } }.toMap()
    val albumsById = bundle.albums.associateBy { it.album.id }
    val artistsById = bundle.artists.associateBy { it.artist.id }

    // 1. Played music / context-mapped events grouped per (day, contextKey)
    val eventsByDay =
      bundle.events.groupBy { it.event.timestamp.toLocalDate() }

    eventsByDay.forEach { (date, dayEvents) ->
      val distinctBySongAndCtx = mutableListOf<EventWithSong>()
      val seenPairs = HashSet<String>()
      for (ev in dayEvents) {
        val ctxKey =
          if (!ev.event.contextType.isNullOrBlank()) {
            "${ev.event.contextType}:${ev.event.contextId.orEmpty()}"
          } else {
            "UNNAMED"
          }
        val dedupeKey = "${ev.song.id}|$ctxKey"
        if (seenPairs.add(dedupeKey)) {
          distinctBySongAndCtx.add(ev)
        }
      }

      val (withContext, unnamed) =
        distinctBySongAndCtx.partition { !it.event.contextType.isNullOrBlank() }

      // Group named contexts
      withContext
        .groupBy { "${it.event.contextType}:${it.event.contextId.orEmpty()}" }
        .forEach { (ctxKey, groupEvents) ->
          val first = groupEvents.first()
          val type = first.event.contextType.orEmpty()
          val rawId = first.event.contextId
          val latestTs = groupEvents.maxOf { it.event.timestamp.toEpochMs(zone) }
          val count = groupEvents.size
          val countText = if (count == 1) "1 song played" else "$count songs played"

          val resolved =
            resolveContextDisplay(
              type = type,
              rawId = rawId,
              storedTitle = first.event.contextTitle,
              storedSubtitle = first.event.contextSubtitle,
              storedThumb = first.event.contextThumbnailUrl,
              fallbackThumb = first.song.song.thumbnailUrl,
              playlistsById = playlistsById,
              playlistsByBrowseId = playlistsByBrowseId,
              albumsById = albumsById,
              artistsById = artistsById,
              prefShowIds = prefShowIds,
            )

          // Avoid duplicating podcast shows played if PodcastProgress already tracks individual episodes
          if (type == PlaybackContext.TYPE_PODCAST_SHOW) {
            return@forEach
          }

          val subtitle =
            listOfNotNull(
              countText,
              resolved.subtitle.takeIf { it.isNotBlank() },
            ).joinToString(" • ")

          allEntries +=
            date to
              RecentsEntry.PlayedContextGroup(
                key = "played_${date}_$ctxKey",
                timestampMs = latestTs,
                contextType = type,
                contextId = rawId,
                title = resolved.title,
                subtitle = subtitle,
                thumbnailUrl = resolved.thumbnailUrl,
                route = resolved.route,
                isLikedSongs = type == PlaybackContext.TYPE_LIKED_SONGS,
                isArtist = type == PlaybackContext.TYPE_ARTIST,
                isPodcast = false,
                events = groupEvents,
              )
        }

      // Group unnamed/legacy events into Spotify stacked card ("1 song played" / "3 songs played")
      if (unnamed.isNotEmpty()) {
        val latestTs = unnamed.maxOf { it.event.timestamp.toEpochMs(zone) }
        allEntries +=
          date to
            RecentsEntry.UnnamedSongsGroup(
              key = "unnamed_${date}",
              timestampMs = latestTs,
              events = unnamed,
            )
      }
    }

    // 2. Saved/Added to Liked Songs (grouped per day with latest cover + purple heart badge)
    bundle.likedSongs
      .filter { it.song.liked && it.song.likedDate != null }
      .groupBy { it.song.likedDate!!.toLocalDate() }
      .forEach { (date, daySongs) ->
        val sortedSongs = daySongs.sortedByDescending { it.song.likedDate }
        val latestTs = sortedSongs.first().song.likedDate!!.toEpochMs(zone)
        allEntries +=
          date to
            RecentsEntry.SavedLikedSongsGroup(
              key = "saved_liked_$date",
              timestampMs = latestTs,
              songs = sortedSongs,
            )
      }

    // 3. Saved playlists & followed podcast shows
    // Synced remote Spotify items only appear in Recents when the user actually opened/played/saved them
    // in-app (recorded in LibraryActivityStore), never because a background sync stamped bookmarkedAt = now.
    bundle.playlists.forEach { pl ->
      val entity = pl.playlist
      if (LibraryClassifier.isSystemSpecial(entity)) return@forEach
      if (LibraryClassifier.isSpotifyYourEpisodes(entity)) return@forEach
      val isPodcast = LibraryClassifier.isPodcastShow(entity, prefShowIds)
      val count = maxOf(pl.songCount, entity.remoteSongCount ?: 0)
      if (!entity.isLocal && !entity.isEditable && !isPodcast && count == 0) return@forEach

      val activityMs = activity.lastActivity("playlist:${entity.id}")
      val timestampMs: Long
      val date: LocalDate
      if (LibraryClassifier.isSpotifyPlaylist(entity)) {
        if (activityMs <= 0L) return@forEach
        timestampMs = activityMs
        date = Instant.ofEpochMilli(activityMs).atZone(zone).toLocalDate()
      } else {
        val savedAt = entity.bookmarkedAt ?: entity.createdAt ?: return@forEach
        timestampMs = if (activityMs > 0L) maxOf(activityMs, savedAt.toEpochMs(zone)) else savedAt.toEpochMs(zone)
        date = Instant.ofEpochMilli(timestampMs).atZone(zone).toLocalDate()
      }
      val sourceSubtitle =
        when {
          isPodcast -> "Podcast"
          LibraryClassifier.isSpotifyPlaylist(entity) -> "Playlist • Spotify"
          LibraryClassifier.isEditablePlaylist(entity, prefShowIds) -> "Playlist"
          !entity.browseId.isNullOrBlank() -> "Playlist • YT Music"
          else -> "Playlist"
        }
      val route = LibraryClassifier.playlistRoute(entity, prefShowIds)
      allEntries +=
        date to
          RecentsEntry.SavedCollectionItem(
            key = "saved_pl_${entity.id}",
            timestampMs = timestampMs,
            title = entity.name,
            subtitle = sourceSubtitle,
            thumbnailUrl = entity.thumbnailUrl ?: pl.thumbnails.firstOrNull(),
            route = route,
            isCircular = false,
            isPodcast = isPodcast,
          )
    }

    // 4. Saved albums & singles
    bundle.albums.forEach { alb ->
      val entity = alb.album
      val activityMs = activity.lastActivity("album:${entity.id}")
      val timestampMs: Long
      if (LibraryClassifier.isSpotifyAlbum(entity.id)) {
        if (activityMs <= 0L) return@forEach
        timestampMs = activityMs
      } else {
        val savedAt = entity.bookmarkedAt ?: entity.inLibrary ?: return@forEach
        timestampMs = if (activityMs > 0L) maxOf(activityMs, savedAt.toEpochMs(zone)) else savedAt.toEpochMs(zone)
      }
      val kind = if (entity.songCount in 1..3) "Single" else "Album"
      val artistsLabel = alb.artists.joinToString(", ") { it.name }.takeIf { it.isNotBlank() }
      val subtitle = listOfNotNull(kind, artistsLabel).joinToString(" • ")
      val date = Instant.ofEpochMilli(timestampMs).atZone(zone).toLocalDate()
      allEntries +=
        date to
          RecentsEntry.SavedCollectionItem(
            key = "saved_alb_${entity.id}",
            timestampMs = timestampMs,
            title = entity.title,
            subtitle = subtitle,
            thumbnailUrl = entity.thumbnailUrl,
            route = LibraryClassifier.albumRoute(entity.id),
            isCircular = false,
            isPodcast = false,
          )
    }

    // 5. Saved / followed artists
    bundle.artists.forEach { art ->
      val entity = art.artist
      val activityMs = activity.lastActivity("artist:${entity.id}")
      val timestampMs: Long
      if (LibraryClassifier.isSpotifyArtist(entity.id)) {
        if (activityMs <= 0L) return@forEach
        timestampMs = activityMs
      } else {
        val savedAt = entity.bookmarkedAt ?: return@forEach
        timestampMs = if (activityMs > 0L) maxOf(activityMs, savedAt.toEpochMs(zone)) else savedAt.toEpochMs(zone)
      }
      val date = Instant.ofEpochMilli(timestampMs).atZone(zone).toLocalDate()
      allEntries +=
        date to
          RecentsEntry.SavedCollectionItem(
            key = "saved_art_${entity.id}",
            timestampMs = timestampMs,
            title = entity.name,
            subtitle = "Artist",
            thumbnailUrl = entity.thumbnailUrl,
            route = LibraryClassifier.artistRoute(entity.id, entity.name),
            isCircular = true,
            isPodcast = false,
          )
    }

    // 6. Played / in-progress podcast episodes
    episodeProgress.values
      .filter {
        it.updatedAt > 0L &&
          it.title.isNotBlank() &&
          !it.title.equals("Saved episode", ignoreCase = true) &&
          !it.thumbnailUrl.isNullOrBlank()
      }
      .forEach { ep ->
        val date = Instant.ofEpochMilli(ep.updatedAt).atZone(zone).toLocalDate()
        val showRoute =
          ep.showBrowseId?.takeIf { it.isNotBlank() }?.let { bId ->
            if (bId.startsWith("UC") || bId.startsWith("@")) {
              "podcast_channel/${Uri.encode(bId)}"
            } else {
              "online_playlist/${bId.removePrefix("MPSP")}"
            }
          }
        allEntries +=
          date to
            RecentsEntry.PodcastEpisodePlayedItem(
              key = "pod_ep_${ep.id}",
              timestampMs = ep.updatedAt,
              progress = ep,
              showRoute = showRoute,
            )
      }

    // 7. Saved podcast episodes grouped per day into "Your Episodes"
    savedEpisodes.values
      .groupBy { Instant.ofEpochMilli(it.savedAtMs).atZone(zone).toLocalDate() }
      .forEach { (date, records) ->
        val sorted = records.sortedByDescending { it.savedAtMs }
        allEntries +=
          date to
            RecentsEntry.SavedYourEpisodesGroup(
              key = "saved_your_episodes_$date",
              timestampMs = sorted.first().savedAtMs,
              episodes = sorted,
            )
      }

    return allEntries
      .groupBy { it.first }
      .toSortedMap(compareByDescending { it })
      .entries
      .associate { (date, pairs) ->
        val daysAgo = ChronoUnit.DAYS.between(date, today).toInt()
        val dateAgo =
          when (daysAgo) {
            0 -> DateAgo.Today
            1 -> DateAgo.Yesterday
            else -> DateAgo.Other(date)
          }
        dateAgo to pairs.map { it.second }.sortedByDescending { it.timestampMs }
      }
  }

  private data class ResolvedContext(
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val route: String?,
  )

  private fun nonBlank(value: String?): String? =
    if (value != null && value.isNotBlank()) value else null

  private fun resolveContextDisplay(
    type: String,
    rawId: String?,
    storedTitle: String?,
    storedSubtitle: String?,
    storedThumb: String?,
    fallbackThumb: String?,
    playlistsById: Map<String, Playlist>,
    playlistsByBrowseId: Map<String, Playlist>,
    albumsById: Map<String, Album>,
    artistsById: Map<String, Artist>,
    prefShowIds: Set<String>,
  ): ResolvedContext {
    val cleanId = nonBlank(rawId)
    val cleanStoredTitle = nonBlank(storedTitle)
    val cleanStoredSubtitle = nonBlank(storedSubtitle)
    val defaultThumb = storedThumb ?: fallbackThumb

    if (type == PlaybackContext.TYPE_LIKED_SONGS) {
      return ResolvedContext("Liked Songs", "Playlist", null, "auto_playlist/liked")
    }
    if (type == PlaybackContext.TYPE_DOWNLOADS) {
      return ResolvedContext("Downloaded", "Playlist", defaultThumb, "auto_playlist/downloaded")
    }
    if (type == PlaybackContext.TYPE_TOP_50) {
      return ResolvedContext(cleanStoredTitle ?: "My top 50", "Playlist", defaultThumb, "top_playlist/50")
    }
    if (type == PlaybackContext.TYPE_PLAYLIST_SPOTIFY) {
      val dbPl = if (cleanId != null) playlistsById[LibraryClassifier.spotifyPlaylistDbId(cleanId)] else null
      val title = if (dbPl != null) dbPl.playlist.name else (cleanStoredTitle ?: "Spotify Playlist")
      val thumb = (if (dbPl != null) (dbPl.playlist.thumbnailUrl ?: dbPl.thumbnails.firstOrNull()) else null) ?: defaultThumb
      val route =
        if (cleanId != null) {
          "spotify_playlist/${Uri.encode(cleanId)}?title=${Uri.encode(title)}&cover=${Uri.encode(thumb.orEmpty())}"
        } else null
      return ResolvedContext(title, "Playlist • Spotify", thumb, route)
    }
    if (type == PlaybackContext.TYPE_PLAYLIST_YT) {
      val dbPl = if (cleanId != null) (playlistsByBrowseId[cleanId] ?: playlistsById[cleanId]) else null
      val title = if (dbPl != null) dbPl.playlist.name else (cleanStoredTitle ?: "Playlist")
      val thumb = (if (dbPl != null) (dbPl.playlist.thumbnailUrl ?: dbPl.thumbnails.firstOrNull()) else null) ?: defaultThumb
      val route = if (cleanId != null) "online_playlist/$cleanId" else null
      return ResolvedContext(title, cleanStoredSubtitle ?: "Playlist • YT Music", thumb, route)
    }
    if (type == PlaybackContext.TYPE_PLAYLIST_LOCAL) {
      val dbPl = if (cleanId != null) playlistsById[cleanId] else null
      val title = if (dbPl != null) dbPl.playlist.name else (cleanStoredTitle ?: "Playlist")
      val thumb = (if (dbPl != null) (dbPl.playlist.thumbnailUrl ?: dbPl.thumbnails.firstOrNull()) else null) ?: defaultThumb
      val route =
        if (dbPl != null) LibraryClassifier.playlistRoute(dbPl.playlist, prefShowIds)
        else if (cleanId != null) "local_playlist/$cleanId"
        else null
      return ResolvedContext(title, "Playlist", thumb, route)
    }
    if (type == PlaybackContext.TYPE_SPOTIFY_ALBUM || type == PlaybackContext.TYPE_SPOTIFY_SINGLE) {
      val dbAlb = if (cleanId != null) albumsById[LibraryClassifier.spotifyAlbumDbId(cleanId)] else null
      val title = if (dbAlb != null) dbAlb.album.title else (cleanStoredTitle ?: "Album")
      val thumb = (if (dbAlb != null) dbAlb.album.thumbnailUrl else null) ?: defaultThumb
      val kind = if (type == PlaybackContext.TYPE_SPOTIFY_SINGLE) "Single" else "Album"
      val route =
        if (cleanId != null) {
          "spotify_album/${Uri.encode(cleanId)}?title=${Uri.encode(title)}&cover=${Uri.encode(thumb.orEmpty())}"
        } else null
      return ResolvedContext(title, cleanStoredSubtitle ?: "$kind • Spotify", thumb, route)
    }
    if (type == PlaybackContext.TYPE_ALBUM || type == PlaybackContext.TYPE_SINGLE) {
      val dbAlb = if (cleanId != null) albumsById[cleanId] else null
      val title = if (dbAlb != null) dbAlb.album.title else (cleanStoredTitle ?: "Album")
      val thumb = (if (dbAlb != null) dbAlb.album.thumbnailUrl else null) ?: defaultThumb
      val kind = if (type == PlaybackContext.TYPE_SINGLE) "Single" else "Album"
      val artist = if (dbAlb != null) nonBlank(dbAlb.artists.joinToString(", ") { it.name }) else null
      val subtitle = cleanStoredSubtitle ?: listOfNotNull(kind, artist).joinToString(" • ")
      val route = if (cleanId != null) "album/$cleanId" else null
      return ResolvedContext(title, subtitle, thumb, route)
    }
    if (type == PlaybackContext.TYPE_ARTIST) {
      val dbArt = if (cleanId != null) artistsById[cleanId] else null
      val title = if (dbArt != null) dbArt.artist.name else (cleanStoredTitle ?: "Artist")
      val thumb = (if (dbArt != null) dbArt.artist.thumbnailUrl else null) ?: defaultThumb
      val route = if (cleanId != null) LibraryClassifier.artistRoute(cleanId, title) else null
      return ResolvedContext(title, "Artist", thumb, route)
    }
    if (type == PlaybackContext.TYPE_RADIO) {
      val route = if (cleanId != null && !cleanId.startsWith("RD")) "online_playlist/$cleanId" else null
      return ResolvedContext(
        cleanStoredTitle ?: "Radio",
        cleanStoredSubtitle ?: "Radio • YT Music",
        defaultThumb,
        route,
      )
    }
    return ResolvedContext(
      cleanStoredTitle ?: "Playlist",
      cleanStoredSubtitle.orEmpty(),
      defaultThumb,
      null,
    )
  }

  private fun LocalDateTime.toEpochMs(zone: ZoneId): Long =
    this.atZone(zone).toInstant().toEpochMilli()
}

sealed class DateAgo {
  data object Today : DateAgo()

  data object Yesterday : DateAgo()

  data object ThisWeek : DateAgo()

  data object LastWeek : DateAgo()

  class Other(
    val date: LocalDate,
  ) : DateAgo() {
    override fun equals(other: Any?): Boolean {
      if (other is Other) return date == other.date
      return super.equals(other)
    }

    override fun hashCode(): Int = date.hashCode()
  }
}
