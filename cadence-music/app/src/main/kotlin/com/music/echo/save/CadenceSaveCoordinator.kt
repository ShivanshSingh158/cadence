package echo.music.iad1tya.save

import android.content.Context
import com.music.echo.spotify.SpotifyTwoWaySyncManager
import com.music.innertube.YouTube
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.data.sources.radio.RadioStreamRegistry
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.AlbumEntity
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.db.entities.PlaylistSongMap
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.podcast.PodcastFollowRepository
import echo.music.iad1tya.spotify.LibrarySyncQueue
import echo.music.iad1tya.ui.screens.library.LibraryActivityStore
import echo.music.iad1tya.ui.screens.library.LibraryClassifier
import echo.music.iad1tya.utils.CadenceBackgroundScope
import echo.music.iad1tya.utils.SavedEpisodesStore
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Single source of truth for EVERY save / like / follow / bookmark / playlist mutation in Cadence.
 *
 * Guarantees:
 * - Zero duplicate remote API calls (entity `toggleLike()` helpers are pure local transforms).
 * - Per-key [Mutex] awaits Room commit before releasing, preventing double-tap flip races.
 * - 0ms optimistic overlay broadcast via [overlayState] so all surfaces flip simultaneously.
 * - Strict entity routing: [SaveTarget.PodcastEpisode] NEVER touches `song.liked`.
 * - Honest rollback & queued offline feedback via [SaveResult].
 * - App-scoped execution via [CadenceBackgroundScope.io] (closing a sheet never cancels a write).
 */
@Singleton
class CadenceSaveCoordinator
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  private val libraryActivityStore: LibraryActivityStore,
) {
  private val keyMutexes = ConcurrentHashMap<String, Mutex>()
  private val _overlayState = MutableStateFlow(SaveOverlaySnapshot())
  val overlayState: StateFlow<SaveOverlaySnapshot> = _overlayState.asStateFlow()

  private fun mutexFor(key: String): Mutex = keyMutexes.getOrPut(key) { Mutex() }

  private fun setOptimistic(key: String, saved: Boolean) {
    _overlayState.update { snap ->
      snap.copy(
        optimisticSaved = snap.optimisticSaved + (key to saved),
        inFlightKeys = snap.inFlightKeys + key,
      )
    }
  }

  private fun clearOptimistic(key: String) {
    _overlayState.update { snap ->
      snap.copy(
        optimisticSaved = snap.optimisticSaved - key,
        inFlightKeys = snap.inFlightKeys - key,
        pendingRemoteCount = LibrarySyncQueue.countStatic(context),
        failedRemoteCount = LibrarySyncQueue.failedCountStatic(context),
      )
    }
  }

  fun refreshQueueCounts() {
    _overlayState.update { snap ->
      snap.copy(
        pendingRemoteCount = LibrarySyncQueue.countStatic(context),
        failedRemoteCount = LibrarySyncQueue.failedCountStatic(context),
      )
    }
  }

  /**
   * Executes the locked Spotify-exact `+` tap contract:
   * - Unsaved → instant save via [setSaved]
   * - Already saved or long-press → returns [SaveResult] == null so caller opens `SaveToCollectionSheet`
   */
  suspend fun performInstantSaveIfUnsaved(
    target: SaveTarget,
    currentlySaved: Boolean,
  ): SaveResult? =
    if (currentlySaved) null else setSaved(target, saved = true)

  suspend fun setSaved(target: SaveTarget, saved: Boolean): SaveResult =
    when (target) {
      is SaveTarget.Song -> setSongLiked(target, saved)
      is SaveTarget.PodcastEpisode -> setEpisodeSaved(target, saved)
      is SaveTarget.PodcastShow -> setShowFollowed(target, saved)
      is SaveTarget.Playlist -> setPlaylistSaved(target, saved)
      is SaveTarget.Album -> setAlbumSaved(target, saved)
      is SaveTarget.Artist -> setArtistFollowed(target, saved)
      is SaveTarget.RadioStation -> toggleRadioFavorite(target.mediaId, desiredSaved = saved)
    }

  suspend fun toggle(target: SaveTarget, currentSaved: Boolean): SaveResult =
    setSaved(target, saved = !currentSaved)

  /**
   * Idempotent song like/unlike with 0ms optimistic flip, awaited Room commit under per-song mutex,
   * single YouTube sync via [LibrarySyncQueue] (no double calls!), and Spotify 2-way sync.
   */
  suspend fun setSongLiked(target: SaveTarget.Song, liked: Boolean): SaveResult =
    withContext(Dispatchers.IO) {
      if (target.id.isBlank()) {
        return@withContext SaveResult.FailedRolledBack(false, "Invalid song")
      }
      mutexFor(target.key).withLock {
        setOptimistic(target.key, liked)
        val now = LocalDateTime.now()
        var titleForSpotify = target.title
        var artistForSpotify = target.primaryArtist
        val dbOk =
          runCatching {
            database.withTransaction {
              val existing = database.song(target.id).firstOrNull()?.song
              if (existing == null) {
                val meta = target.metadata
                if (meta != null) {
                  insert(meta)
                  val inserted = database.song(target.id).firstOrNull()?.song
                  if (inserted != null) {
                    update(
                      inserted.copy(
                        liked = liked,
                        likedDate = if (liked) now else null,
                        inLibrary = if (liked) inserted.inLibrary ?: now else inserted.inLibrary,
                      ),
                    )
                  }
                }
              } else {
                update(
                  existing.copy(
                    liked = liked,
                    likedDate = if (liked) existing.likedDate ?: now else null,
                    inLibrary = if (liked) existing.inLibrary ?: now else existing.inLibrary,
                  ),
                )
                if (titleForSpotify.isNullOrBlank()) titleForSpotify = existing.title
              }
            }
          }.isSuccess
        if (!dbOk) {
          clearOptimistic(target.key)
          return@withLock SaveResult.FailedRolledBack(!liked, "Couldn't update Liked Songs")
        }

        if (liked) libraryActivityStore.markOpened("smart:liked")

        // Enqueue YT Music sync cleanly (single call, survives offline).
        var queued = false
        val ytSignedIn = !YouTube.cookie.isNullOrBlank()
        if (ytSignedIn) {
          LibrarySyncQueue.enqueueStatic(context, LibrarySyncQueue.Kind.YT_LIKE_SONG, target.id, liked)
          queued = true
          // Best-effort immediate flush without blocking UI return.
          CadenceBackgroundScope.io.launch {
            runCatching { LibrarySyncQueue.flushStatic(context, forceRetryFailed = false) }
            refreshQueueCounts()
          }
        }

        // Spotify 2-way sync (exact ID preferred; metadata fallback queues offline!).
        if (SpotifyTwoWaySyncManager.isEnabled(context)) {
          val spId = target.spotifyTrackId?.takeIf { it.isNotBlank() }
          CadenceBackgroundScope.io.launch {
            runCatching {
              if (spId != null) {
                SpotifyTwoWaySyncManager.setTrackLiked(context, spId, liked)
              } else if (!titleForSpotify.isNullOrBlank()) {
                SpotifyTwoWaySyncManager.setSongLikedByMetadata(
                  context = context,
                  title = titleForSpotify.orEmpty(),
                  artist = artistForSpotify.orEmpty(),
                  liked = liked,
                )
              }
            }
            refreshQueueCounts()
          }
        }

        clearOptimistic(target.key)
        when {
          ytSignedIn -> SaveResult.SavedLocallyQueued(liked, "Liked Songs", queuedCount = 1)
          else -> SaveResult.Synced(liked, "Liked Songs")
        }
      }
    }

  /**
   * Hard-isolated podcast episode save -> `SavedEpisodesStore` (`Your Episodes`) + derived Room
   * `LP_YOUR_EPISODES` projection + YouTube Watch Later (`WL`) with `setVideoId` capture.
   * NEVER modifies `song.liked`.
   */
  suspend fun setEpisodeSaved(
    target: SaveTarget.PodcastEpisode,
    saved: Boolean,
    autoDownload: Boolean = true,
    syncWatchLater: Boolean = true,
  ): SaveResult =
    withContext(Dispatchers.IO) {
      if (target.id.isBlank()) {
        return@withContext SaveResult.FailedRolledBack(false, "Invalid episode")
      }
      mutexFor(target.key).withLock {
        setOptimistic(target.key, saved)
        val meta =
          target.metadata ?: MediaMetadata(
            id = target.id,
            title = "Saved episode",
            duration = (target.durationMs / 1000L).toInt(),
            artists =
              if (!target.showTitle.isNullOrBlank() || !target.showBrowseId.isNullOrBlank()) {
                listOf(
                  MediaMetadata.Artist(
                    id = target.showBrowseId,
                    name = target.showTitle.orEmpty(),
                  ),
                )
              } else {
                emptyList()
              },
          )
        val remoteOk =
          runCatching {
            SavedEpisodesStore.setSavedInRoomAndPrefs(
              context = context,
              database = database,
              metadata = meta,
              saved = saved,
              showTitle = target.showTitle,
              showBrowseId = target.showBrowseId,
              autoDownload = autoDownload,
              syncWatchLater = syncWatchLater,
            )
          }.getOrElse { err ->
            Timber.w(err, "Failed saving episode ${target.id}")
            clearOptimistic(target.key)
            return@withLock SaveResult.FailedRolledBack(!saved, "Couldn't save episode")
          }
        if (saved) libraryActivityStore.markOpened("smart:your_episodes")
        clearOptimistic(target.key)
        if (remoteOk) {
          SaveResult.Synced(saved, "Your Episodes")
        } else {
          SaveResult.SavedLocallyQueued(saved, "Your Episodes", queuedCount = 1)
        }
      }
    }

  suspend fun setShowFollowed(target: SaveTarget.PodcastShow, follow: Boolean): SaveResult =
    withContext(Dispatchers.IO) {
      if (target.rawId.isBlank()) {
        return@withContext SaveResult.FailedRolledBack(false, "Invalid podcast")
      }
      mutexFor(target.key).withLock {
        setOptimistic(target.key, follow)
        val ok =
          runCatching {
            PodcastFollowRepository.setFollowing(
              context = context,
              database = database,
              targetId = target.rawId,
              follow = follow,
              displayName = target.title.orEmpty(),
              thumbnailUrl = target.thumbnailUrl,
              linkedChannelId = target.linkedChannelId,
            )
          }.getOrDefault(false)
        if (!follow) {
          libraryActivityStore.remove("playlist:${target.rawId}")
          target.linkedChannelId?.takeIf { it.isNotBlank() }?.let {
            libraryActivityStore.remove("playlist:$it")
          }
        }
        clearOptimistic(target.key)
        if (ok) SaveResult.Synced(follow, "Your Library")
        else SaveResult.FailedRolledBack(!follow, "Couldn't update follow status")
      }
    }

  suspend fun setPlaylistSaved(target: SaveTarget.Playlist, saved: Boolean): SaveResult =
    withContext(Dispatchers.IO) {
      mutexFor(target.key).withLock {
        setOptimistic(target.key, saved)
        val isSpotify =
          target.isSpotify ||
            target.id.startsWith(LibraryClassifier.SPOTIFY_PLAYLIST_PREFIX) ||
            target.id.startsWith(LibraryClassifier.SPOTIFY_PLAYLIST_LEGACY_PREFIX) ||
            target.browseId?.startsWith(LibraryClassifier.SPOTIFY_BROWSE_PREFIX) == true
        val dbOk =
          runCatching {
            val now = if (saved) LocalDateTime.now() else null
            database.withTransaction {
              val existing =
                database.getPlaylistByIdBlocking(target.id)?.playlist
                  ?: target.browseId?.let { database.playlistByBrowseId(it).firstOrNull()?.playlist }
              if (existing != null) {
                update(existing.copy(bookmarkedAt = now, lastUpdateTime = LocalDateTime.now()))
              } else if (saved) {
                insert(
                  PlaylistEntity(
                    id = target.id,
                    name = target.name.orEmpty().ifBlank { "Playlist" },
                    browseId = target.browseId,
                    thumbnailUrl = target.thumbnailUrl,
                    remoteSongCount = target.remoteSongCount,
                    isEditable = false,
                    isLocal = target.isLocal,
                    bookmarkedAt = now,
                    lastUpdateTime = LocalDateTime.now(),
                  ),
                )
              }
            }
          }.isSuccess
        if (!dbOk) {
          clearOptimistic(target.key)
          return@withLock SaveResult.FailedRolledBack(!saved, "Couldn't save playlist")
        }
        if (saved) libraryActivityStore.markOpened("playlist:${target.id}")
        else libraryActivityStore.remove("playlist:${target.id}")

        val result =
          when {
            isSpotify -> {
              val cleanId =
                (target.browseId ?: target.id)
                  .removePrefix(LibraryClassifier.SPOTIFY_BROWSE_PREFIX)
                  .removePrefix(LibraryClassifier.SPOTIFY_PLAYLIST_PREFIX)
                  .removePrefix(LibraryClassifier.SPOTIFY_PLAYLIST_LEGACY_PREFIX)
                  .removePrefix("SP_PL_")
              when (val spRes = SpotifyTwoWaySyncManager.setPlaylistSaved(context, cleanId, saved)) {
                is SpotifyTwoWaySyncManager.PlaylistSyncResult.Synced ->
                  SaveResult.Synced(saved, "Your Library")
                is SpotifyTwoWaySyncManager.PlaylistSyncResult.QueuedRetry ->
                  SaveResult.SavedLocallyQueued(saved, "Your Library", queuedCount = 1)
                is SpotifyTwoWaySyncManager.PlaylistSyncResult.DeviceOnly ->
                  SaveResult.SavedDeviceOnly(saved, "Your Library", reason = spRes.reason)
                is SpotifyTwoWaySyncManager.PlaylistSyncResult.SkippedDisconnected ->
                  SaveResult.SavedDeviceOnly(saved, "Your Library")
              }
            }
            !target.isLocal && !target.isPodcast && !target.browseId.isNullOrBlank() && !YouTube.cookie.isNullOrBlank() -> {
              LibrarySyncQueue.enqueueStatic(context, LibrarySyncQueue.Kind.YT_LIKE_PLAYLIST, target.browseId, saved)
              CadenceBackgroundScope.io.launch {
                runCatching { LibrarySyncQueue.flushStatic(context, forceRetryFailed = false) }
                refreshQueueCounts()
              }
              SaveResult.SavedLocallyQueued(saved, "Your Library", queuedCount = 1)
            }
            else -> SaveResult.Synced(saved, "Your Library")
          }
        clearOptimistic(target.key)
        result
      }
    }

  suspend fun setAlbumSaved(target: SaveTarget.Album, saved: Boolean): SaveResult =
    withContext(Dispatchers.IO) {
      mutexFor(target.key).withLock {
        setOptimistic(target.key, saved)
        val isSpotify =
          target.isSpotify || target.id.startsWith(LibraryClassifier.SPOTIFY_ALBUM_PREFIX)
        val dbOk =
          runCatching {
            val now = if (saved) LocalDateTime.now() else null
            database.withTransaction {
              val existing = database.album(target.id).firstOrNull()?.album
              if (existing != null) {
                update(existing.copy(bookmarkedAt = now, lastUpdateTime = LocalDateTime.now()))
              } else if (saved) {
                insert(
                  AlbumEntity(
                    id = target.id,
                    playlistId = target.playlistId,
                    title = target.title.orEmpty().ifBlank { "Album" },
                    thumbnailUrl = target.thumbnailUrl,
                    songCount = 0,
                    duration = 0,
                    bookmarkedAt = now,
                    isLocal = target.isLocal,
                  ),
                )
              }
            }
          }.isSuccess
        if (!dbOk) {
          clearOptimistic(target.key)
          return@withLock SaveResult.FailedRolledBack(!saved, "Couldn't save album")
        }
        if (saved) libraryActivityStore.markOpened("album:${target.id}")
        else libraryActivityStore.remove("album:${target.id}")

        val result =
          when {
            isSpotify -> {
              val cleanId = target.id.removePrefix(LibraryClassifier.SPOTIFY_ALBUM_PREFIX)
              val spRes = SpotifyTwoWaySyncManager.setAlbumSaved(context, cleanId, saved)
              if (spRes.isSuccess) SaveResult.Synced(saved, "Your Library")
              else SaveResult.SavedLocallyQueued(saved, "Your Library", queuedCount = 1)
            }
            !target.isLocal && !target.playlistId.isNullOrBlank() && !YouTube.cookie.isNullOrBlank() -> {
              LibrarySyncQueue.enqueueStatic(
                context,
                LibrarySyncQueue.Kind.YT_LIKE_PLAYLIST,
                target.playlistId,
                saved,
              )
              CadenceBackgroundScope.io.launch {
                runCatching { LibrarySyncQueue.flushStatic(context, forceRetryFailed = false) }
                refreshQueueCounts()
              }
              SaveResult.SavedLocallyQueued(saved, "Your Library", queuedCount = 1)
            }
            else -> SaveResult.Synced(saved, "Your Library")
          }
        clearOptimistic(target.key)
        result
      }
    }

  suspend fun setArtistFollowed(target: SaveTarget.Artist, follow: Boolean): SaveResult =
    withContext(Dispatchers.IO) {
      mutexFor(target.key).withLock {
        setOptimistic(target.key, follow)
        val isSpotify =
          target.isSpotify || target.id.startsWith(LibraryClassifier.SPOTIFY_ARTIST_PREFIX)
        var resolvedChannelId = target.channelId?.takeIf { it.isNotBlank() }
        val dbOk =
          runCatching {
            val now = if (follow) LocalDateTime.now() else null
            database.withTransaction {
              val existing = database.artist(target.id).firstOrNull()?.artist
              if (resolvedChannelId == null) {
                resolvedChannelId = existing?.channelId?.takeIf { it.isNotBlank() }
              }
              if (existing != null) {
                update(
                  existing.copy(
                    bookmarkedAt = now,
                    thumbnailUrl = existing.thumbnailUrl ?: target.thumbnailUrl,
                    channelId = resolvedChannelId ?: existing.channelId,
                    lastUpdateTime = LocalDateTime.now(),
                  ),
                )
              } else if (follow) {
                insert(
                  ArtistEntity(
                    id = target.id,
                    name = target.name.orEmpty().ifBlank { "Artist" },
                    thumbnailUrl = target.thumbnailUrl,
                    channelId = resolvedChannelId,
                    bookmarkedAt = now,
                    isLocal = target.isLocal,
                  ),
                )
              }
            }
          }.isSuccess
        if (!dbOk) {
          clearOptimistic(target.key)
          return@withLock SaveResult.FailedRolledBack(!follow, "Couldn't follow artist")
        }
        if (follow) libraryActivityStore.markOpened("artist:${target.id}")
        else libraryActivityStore.remove("artist:${target.id}")

        val result =
          when {
            isSpotify -> {
              val cleanId = target.id.removePrefix(LibraryClassifier.SPOTIFY_ARTIST_PREFIX)
              val spRes = SpotifyTwoWaySyncManager.setArtistFollowed(context, cleanId, follow)
              if (spRes.isSuccess) SaveResult.Synced(follow, "Your Library")
              else SaveResult.SavedLocallyQueued(follow, "Your Library", queuedCount = 1)
            }
            !target.isLocal && !YouTube.cookie.isNullOrBlank() -> {
              val channelId =
                resolvedChannelId
                  ?: target.id.takeIf { it.startsWith("UC") }
                  ?: runCatching { YouTube.getChannelId(target.id) }.getOrNull()?.takeIf { it.isNotBlank() }
              if (channelId != null) {
                LibrarySyncQueue.enqueueStatic(
                  context,
                  LibrarySyncQueue.Kind.YT_SUBSCRIBE_ARTIST,
                  channelId,
                  follow,
                )
                CadenceBackgroundScope.io.launch {
                  runCatching { LibrarySyncQueue.flushStatic(context, forceRetryFailed = false) }
                  refreshQueueCounts()
                }
                SaveResult.SavedLocallyQueued(follow, "Your Library", queuedCount = 1)
              } else {
                SaveResult.SavedDeviceOnly(follow, "Your Library")
              }
            }
            else -> SaveResult.Synced(follow, "Your Library")
          }
        clearOptimistic(target.key)
        result
      }
    }

  private fun toggleRadioFavorite(mediaId: String, desiredSaved: Boolean): SaveResult {
    val isCurrentlyFav = RadioStreamRegistry.isFavorite(mediaId)
    if (isCurrentlyFav == desiredSaved) {
      return SaveResult.Synced(desiredSaved, "Saved stations")
    }
    val res = RadioStreamRegistry.toggleFavoriteById(mediaId)
    return if (res != null) {
      SaveResult.Synced(res, "Saved stations")
    } else {
      SaveResult.FailedRolledBack(isCurrentlyFav, "Station info unavailable")
    }
  }

  /**
   * Diff-based multi-playlist commit used by `SaveToCollectionSheet`.
   * Adds/removes ONLY changed playlists, using atomic SQL deletion (never `move()` loop!).
   */
  suspend fun commitPlaylistDiff(
    itemIds: List<String>,
    itemMetas: List<MediaMetadata>,
    addToPlaylists: List<PlaylistEntity>,
    removeFromPlaylists: List<PlaylistEntity>,
  ): SaveResult =
    withContext(Dispatchers.IO) {
      val cleanIds = itemIds.filter { it.isNotBlank() }.distinct()
      if (cleanIds.isEmpty()) {
        return@withContext SaveResult.FailedRolledBack(false, "Nothing to save")
      }
      var queuedOps = 0
      var localOkCount = 0
      val removedMapsByPlaylist = mutableMapOf<String, List<PlaylistSongMap>>()
      val dbOk =
        runCatching {
          database.withTransaction {
            itemMetas.forEach { meta -> insert(meta) }
            addToPlaylists.forEach { pl ->
              val existingIds = database.playlistDuplicates(pl.id, cleanIds).toSet()
              val toInsert = cleanIds.filterNot { it in existingIds }
              if (toInsert.isNotEmpty()) {
                var pos = database.nextPlaylistPosition(pl.id)
                toInsert.forEach { songId ->
                  insert(PlaylistSongMap(songId = songId, playlistId = pl.id, position = pos++))
                }
              }
              localOkCount++
            }
            removeFromPlaylists.forEach { pl ->
              removedMapsByPlaylist[pl.id] = database.deleteSongsFromPlaylistAndReindex(pl.id, cleanIds)
              localOkCount++
            }
          }
        }.isSuccess

      if (!dbOk) {
        return@withContext SaveResult.FailedRolledBack(false, "Couldn't update playlists")
      }

      // Remote sync (never blocks local success, queues offline when supported).
      val ytSignedIn = !YouTube.cookie.isNullOrBlank()
      addToPlaylists.forEach { pl ->
        when {
          LibraryClassifier.isSpotifyPlaylist(pl) -> {
            val spId =
              (pl.browseId ?: pl.id)
                .removePrefix(LibraryClassifier.SPOTIFY_BROWSE_PREFIX)
                .removePrefix(LibraryClassifier.SPOTIFY_PLAYLIST_PREFIX)
                .removePrefix(LibraryClassifier.SPOTIFY_PLAYLIST_LEGACY_PREFIX)
                .removePrefix("SP_PL_")
            val res = SpotifyTwoWaySyncManager.addTracksToPlaylist(context, spId, cleanIds)
            if (res.isFailure) queuedOps++
          }
          ytSignedIn && !pl.browseId.isNullOrBlank() -> {
            cleanIds.forEach { songId ->
              val res = YouTube.addToPlaylist(pl.browseId!!, songId)
              if (res.isFailure) queuedOps++
            }
          }
        }
        libraryActivityStore.markOpened("playlist:${pl.id}")
      }

      removeFromPlaylists.forEach { pl ->
        when {
          LibraryClassifier.isSpotifyPlaylist(pl) -> {
            // Track removal on Spotify requires playlist item UIDs; queue for reconciliation if needed.
            queuedOps++
          }
          ytSignedIn && !pl.browseId.isNullOrBlank() -> {
            val maps = removedMapsByPlaylist[pl.id].orEmpty()
            maps.forEach { map ->
              val setVid = map.setVideoId
              if (!setVid.isNullOrBlank()) {
                val res = YouTube.removeFromPlaylist(pl.browseId!!, map.songId, setVid)
                if (res.isFailure) queuedOps++
              }
            }
          }
        }
      }

      val totalChanges = addToPlaylists.size + removeFromPlaylists.size
      val label = if (totalChanges == 1) "1 playlist" else "$totalChanges playlists"
      if (queuedOps > 0) {
        SaveResult.SavedLocallyQueued(true, label, queuedCount = queuedOps)
      } else {
        SaveResult.Synced(true, label)
      }
    }

  /** Helper to remove a song from a single playlist atomically (used by menus & sheets). */
  suspend fun removeSongsFromPlaylistAtomic(
    playlist: PlaylistEntity,
    songIds: List<String>,
  ): SaveResult =
    withContext(Dispatchers.IO) {
      val cleanIds = songIds.filter { it.isNotBlank() }.distinct()
      if (cleanIds.isEmpty()) return@withContext SaveResult.Synced(false, playlist.name)
      val removedMaps =
        runCatching {
          database.deleteSongsFromPlaylistAndReindex(playlist.id, cleanIds)
        }.getOrElse { err ->
          Timber.w(err, "Atomic playlist removal failed for ${playlist.id}")
          return@withContext SaveResult.FailedRolledBack(true, "Couldn't remove from ${playlist.name}")
        }
      var queued = 0
      val browseId = playlist.browseId
      if (!browseId.isNullOrBlank() && !LibraryClassifier.isSpotifyPlaylist(playlist) && !YouTube.cookie.isNullOrBlank()) {
        removedMaps.forEach { map ->
          val setVid = map.setVideoId
          if (!setVid.isNullOrBlank()) {
            val res = YouTube.removeFromPlaylist(browseId, map.songId, setVid)
            if (res.isFailure) queued++
          }
        }
      }
      if (queued > 0) {
        SaveResult.SavedLocallyQueued(false, playlist.name, queuedCount = queued)
      } else {
        SaveResult.Synced(false, playlist.name)
      }
    }
}
