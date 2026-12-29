package echo.music.iad1tya.spotify

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.AlbumEntity
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.spotifyimport.SpotifyImportRepository
import echo.music.iad1tya.ui.screens.library.LibraryClassifier
import echo.music.iad1tya.utils.reportException
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Mirrors authenticated Spotify saved playlists & albums into Room DB using canonical
 * `SP_<id>` and `SP_ALB_<id>` IDs so they appear seamlessly inside Your Library alongside
 * local and YouTube Music items.
 *
 * Safe against offline/auth failures: never deletes existing Room items on network error.
 */
@Singleton
class SpotifyLibrarySyncManager
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  private val spotifyImportRepository: SpotifyImportRepository,
  private val librarySyncQueue: LibrarySyncQueue,
) {
  private val mutex = Mutex()
  @Volatile private var lastSyncAtMs: Long = 0L
  @Volatile private var hasSyncedThisSession: Boolean = false

  suspend fun syncIfNeeded(force: Boolean = false): Boolean =
    withContext(Dispatchers.IO) {
      val nowMs = System.currentTimeMillis()
      val effectiveForce = force || !hasSyncedThisSession
      if (!effectiveForce && nowMs - lastSyncAtMs < SYNC_COOLDOWN_MS) return@withContext false

      mutex.withLock {
        val lockedForce = force || !hasSyncedThisSession
        if (!lockedForce && System.currentTimeMillis() - lastSyncAtMs < SYNC_COOLDOWN_MS) {
          return@withContext false
        }
        // 0. Always flush pending offline-queued YT Music mutations first.
        runCatching { librarySyncQueue.flush() }

        var updatedAny = false
        // 0a. Immediately heal locally-saved SP_ rows from active account's scoped prefs even if offline.
        runCatching {
          val currentOwner = SpotifyAccountScope.activeOwnerKey(context)
          val unsavedIds = SpotifyAccountScope.readUnsavedIds(context, currentOwner)
          val savedIds =
            SpotifyAccountScope.readSavedIds(context, currentOwner).filter { id ->
              id.isNotBlank() && id !in unsavedIds && id != "37i9dQZF1FgnTBfUlzkeKt"
            }
          if (savedIds.isNotEmpty()) {
            val healNow = LocalDateTime.now()
            val dbRows =
              database.getPlaylistEntitiesByIds(
                savedIds.map { LibraryClassifier.spotifyPlaylistDbId(it) },
              )
            val toHeal =
              dbRows.filter {
                it.bookmarkedAt == null && !LibraryClassifier.isSpotifyYourEpisodes(it)
              }
            if (toHeal.isNotEmpty()) {
              database.query {
                toHeal.forEach { entity -> update(entity.copy(bookmarkedAt = healNow)) }
              }
              updatedAny = true
            }
          }
        }.onFailure { reportException(it) }

        val session = runCatching { spotifyImportRepository.restoreSession() }.getOrNull()
        if (session == null || !session.isAuthenticated) {
          return@withContext updatedAny
        }

        val activeSpDc = runCatching { SpotifySessionManager.getSession(context)?.spDc.orEmpty() }.getOrDefault("")
        if (activeSpDc.isBlank()) {
          return@withContext updatedAny
        }
        val accountKey = SpotifyAccountScope.accountKeyFor(activeSpDc)
        val previousOwner = SpotifyAccountScope.activeOwnerKey(context)
        if (previousOwner.isNotBlank() && previousOwner != accountKey) {
          // Account A -> Account B switch: clear A's synced Spotify mirrors and pending write retries
          // so zero ghost data or queued likes/playlist saves bleed into B!
          runCatching { SpotifyAccountScope.clearSyncedMirrors(context, database) }
          runCatching { com.music.echo.spotify.SpotifyTwoWaySyncManager.clearPendingRetries(context) }
          SpotifyAccountScope.clearAccountPrefs(context, previousOwner)
          updatedAny = true
        }
        SpotifyAccountScope.migrateLegacyPrefsIfNeeded(context, accountKey)
        SpotifyAccountScope.setActiveOwnerKey(context, accountKey)

        val now = LocalDateTime.now()

        // 0b. Refresh live Spotify Liked Songs count
        runCatching {
          val likedTotal = Spotify.likedSongs(limit = 1, offset = 0).getOrNull()?.total
          if (likedTotal != null && likedTotal >= 0) {
            context
              .getSharedPreferences("spotify_library_meta", Context.MODE_PRIVATE)
              .edit()
              .putInt("liked_songs_count", likedTotal)
              .apply()
          }
        }

        // 1. Sync ALL saved Spotify playlists (paginated) -> Room SP_<id> (single batched lookup, zero N+1)
        runCatching {
          val playlists = mutableListOf<echo.music.iad1tya.spotify.models.SpotifyPlaylist>()
          var offset = 0
          val pageSize = 50
          var fetchedFullList = false
          while (offset < 500) {
            val page = Spotify.myPlaylists(limit = pageSize, offset = offset).getOrNull() ?: break
            val items = page.items
            if (items.isEmpty()) {
              fetchedFullList = true
              break
            }
            playlists.addAll(items)
            offset += items.size
            if (items.size < pageSize || (page.total > 0 && offset >= page.total)) {
              fetchedFullList = true
              break
            }
          }
          val currentSpotifyUserId =
            runCatching { Spotify.me().getOrNull()?.id?.takeIf { it.isNotBlank() } }.getOrNull()
          val unsavedIds = SpotifyAccountScope.readUnsavedIds(context, accountKey)
          val mirroredIds = SpotifyAccountScope.readSavedIds(context, accountKey).toMutableSet()
          val eligiblePlaylists =
            playlists.distinctBy { it.id }.filter { pl ->
              pl.id.isNotBlank() &&
                pl.id !in unsavedIds &&
                pl.id != "37i9dQZF1FgnTBfUlzkeKt"
            }
          val existingPlaylistsById =
            if (eligiblePlaylists.isEmpty()) {
              emptyMap()
            } else {
              database
                .getPlaylistEntitiesByIds(eligiblePlaylists.map { LibraryClassifier.spotifyPlaylistDbId(it.id) })
                .associateBy { it.id }
            }

          if (eligiblePlaylists.isNotEmpty()) {
            database.query {
              eligiblePlaylists.forEach { pl ->
                val dbId = LibraryClassifier.spotifyPlaylistDbId(pl.id)
                val existing = existingPlaylistsById[dbId]
                val cover = pl.images.firstOrNull()?.url ?: existing?.thumbnailUrl
                // Keep exact remote count including 0 so emptied playlists stop showing stale counts!
                val trackCount = pl.tracks?.total ?: existing?.remoteSongCount
                val ownerId = pl.owner?.id.orEmpty()
                val isEditorial =
                  ownerId.equals("spotify", ignoreCase = true) ||
                    pl.id.startsWith("37i9dQZF")
                val editable =
                  !isEditorial &&
                    (pl.collaborative || (currentSpotifyUserId != null && ownerId == currentSpotifyUserId))
                if (existing == null) {
                  insert(
                    PlaylistEntity(
                      id = dbId,
                      name = pl.name.ifBlank { "Spotify Playlist" },
                      browseId = "${LibraryClassifier.SPOTIFY_BROWSE_PREFIX}${pl.id}",
                      thumbnailUrl = cover,
                      remoteSongCount = trackCount,
                      bookmarkedAt = now,
                      lastUpdateTime = now,
                      isEditable = editable,
                      isLocal = false,
                    ),
                  )
                } else {
                  update(
                    existing.copy(
                      name = pl.name.ifBlank { existing.name },
                      thumbnailUrl = cover,
                      remoteSongCount = trackCount,
                      bookmarkedAt = existing.bookmarkedAt ?: now,
                      isEditable = editable,
                      isLocal = false,
                    ),
                  )
                }
                mirroredIds.add(pl.id)
                updatedAny = true
              }
            }
          }
          // Safe remote un-save reconciliation ONLY when the complete playlist list was fetched.
          // Never wipe playlists that have a pending local save waiting to sync to Spotify.
          if (fetchedFullList) {
            val remoteIds = eligiblePlaylists.map { it.id }.toSet()
            val pendingLocalSaves =
              com.music.echo.spotify.SpotifyTwoWaySyncManager.pendingSavedPlaylistIds(context)
            val removedIds = mirroredIds - remoteIds - pendingLocalSaves
            if (removedIds.isNotEmpty()) {
              database.query {
                removedIds.forEach { spId ->
                  val dbId = LibraryClassifier.spotifyPlaylistDbId(spId)
                  getPlaylistByIdBlocking(dbId)?.playlist?.let { existing ->
                    if (existing.bookmarkedAt != null) {
                      update(existing.copy(bookmarkedAt = null, lastUpdateTime = now))
                    }
                  }
                }
              }
            }
            mirroredIds.retainAll(remoteIds + pendingLocalSaves)
          }
          SpotifyAccountScope.writeScopedSets(context, accountKey, mirroredIds, unsavedIds)
        }.onFailure { reportException(it) }

        // 2. Sync ALL saved Spotify albums (paginated) -> Room SP_ALB_<id> (single batched lookup, zero N+1)
        runCatching {
          val savedAlbums = mutableListOf<echo.music.iad1tya.spotify.models.SpotifyAlbum>()
          var offset = 0
          val pageSize = 30
          while (offset < 300) {
            val page = Spotify.savedAlbums(limit = pageSize, offset = offset).getOrNull() ?: break
            val items = page.items.map { it.album }.filter { it.id.isNotBlank() }
            if (items.isEmpty()) break
            savedAlbums.addAll(items)
            offset += page.items.size
            if (page.items.size < pageSize || (page.total > 0 && offset >= page.total)) break
          }
          val uniqueAlbums = savedAlbums.distinctBy { it.id }
          if (uniqueAlbums.isNotEmpty()) {
            val existingAlbumsById =
              database
                .getAlbumEntitiesByIds(uniqueAlbums.map { LibraryClassifier.spotifyAlbumDbId(it.id) })
                .associateBy { it.id }
            database.query {
              uniqueAlbums.forEach { alb ->
                val dbId = LibraryClassifier.spotifyAlbumDbId(alb.id)
                val year = alb.releaseDate?.take(4)?.toIntOrNull()
                val cover = alb.images.firstOrNull()?.url
                val trackCount = alb.tracks?.items?.size?.takeIf { it > 0 } ?: alb.totalTracks
                val existing = existingAlbumsById[dbId]
                if (existing == null) {
                  insert(
                    AlbumEntity(
                      id = dbId,
                      title = alb.name.ifBlank { "Album" },
                      year = year,
                      thumbnailUrl = cover,
                      songCount = trackCount,
                      duration = 0,
                      bookmarkedAt = now,
                      lastUpdateTime = now,
                    ),
                  )
                } else {
                  update(
                    existing.copy(
                      title = alb.name.ifBlank { existing.title },
                      year = year ?: existing.year,
                      thumbnailUrl = cover ?: existing.thumbnailUrl,
                      songCount = if (trackCount > 0) trackCount else existing.songCount,
                      bookmarkedAt = existing.bookmarkedAt ?: now,
                    ),
                  )
                }
                updatedAny = true
              }
            }
          }
        }.onFailure { reportException(it) }

        // 2b. Sync ALL followed Spotify artists (paginated) -> Room SP_ART_<id> (single batched lookup, zero N+1)
        runCatching {
          val artists = mutableListOf<echo.music.iad1tya.spotify.models.SpotifyArtist>()
          var offset = 0
          val pageSize = 40
          while (offset < 300) {
            val page = Spotify.myArtists(limit = pageSize, offset = offset).getOrNull() ?: break
            val items = page.items.filter { it.id.isNotBlank() }
            if (items.isEmpty()) break
            artists.addAll(items)
            offset += items.size
            if (items.size < pageSize || (page.total > 0 && offset >= page.total)) break
          }
          val uniqueArtists = artists.distinctBy { it.id }
          if (uniqueArtists.isNotEmpty()) {
            val existingArtistsById =
              database
                .getArtistEntitiesByIds(uniqueArtists.map { LibraryClassifier.spotifyArtistDbId(it.id) })
                .associateBy { it.id }
            database.query {
              uniqueArtists.forEach { artist ->
                val dbId = LibraryClassifier.spotifyArtistDbId(artist.id)
                val existing = existingArtistsById[dbId]
                val thumb = artist.images.firstOrNull()?.url ?: existing?.thumbnailUrl
                if (existing == null) {
                  insert(
                    ArtistEntity(
                      id = dbId,
                      name = artist.name.ifBlank { "Artist" },
                      thumbnailUrl = thumb,
                      bookmarkedAt = now,
                      lastUpdateTime = now,
                    ),
                  )
                } else {
                  update(
                    existing.copy(
                      name = artist.name.ifBlank { existing.name },
                      thumbnailUrl = thumb,
                      bookmarkedAt = existing.bookmarkedAt ?: now,
                      lastUpdateTime = now,
                    ),
                  )
                }
                updatedAny = true
              }
            }
          }
        }.onFailure { reportException(it) }

        // 3. Clean up legacy lowercase "sp_pl_<id>" pins in SpeedDial if present
        runCatching {
          val allPins = database.speedDialDao.getAll().firstOrNull().orEmpty()
          allPins
            .filter { it.id.startsWith(LibraryClassifier.SPOTIFY_PLAYLIST_LEGACY_PREFIX) }
            .forEach { oldPin ->
              val canonicalId = LibraryClassifier.spotifyPlaylistDbId(oldPin.id)
              database.speedDialDao.delete(oldPin.id)
              database.speedDialDao.insert(oldPin.copy(id = canonicalId))
            }
        }

        lastSyncAtMs = System.currentTimeMillis()
        hasSyncedThisSession = true
        runCatching {
          context
            .getSharedPreferences("spotify_library_meta", Context.MODE_PRIVATE)
            .edit()
            .putLong("last_sync_at_ms", lastSyncAtMs)
            .apply()
        }
        updatedAny
      }
    }

  fun lastSyncedAt(): Long = lastSyncAtMs

  companion object {
    private const val SYNC_COOLDOWN_MS = 60_000L
  }
}
