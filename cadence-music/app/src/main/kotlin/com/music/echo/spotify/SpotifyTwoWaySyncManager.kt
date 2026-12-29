package com.music.echo.spotify

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.spotify.SpotifySessionManager
import echo.music.iad1tya.utils.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Opt-in two-way write sync to the user's real Spotify account.
 * Includes live [syncStatus] state and a persistent offline retry queue so likes never silently drop.
 */
object SpotifyTwoWaySyncManager {
  private const val TAG = "SpotifyTwoWaySync"
  private const val RETRY_PREFS = "spotify_sync_retry_queue"
  private const val KEY_PENDING_LIKES = "pending_likes"
  private const val KEY_PENDING_PLAYLIST_SAVES = "pending_playlist_saves"
  private const val KEY_PENDING_PLAYLIST_ADDS = "pending_playlist_adds"
  private const val KEY_PENDING_METADATA_LIKES = "pending_metadata_likes"
  private const val MAX_PLAYLIST_SAVE_ATTEMPTS = 5
  private const val MAX_IDEMPOTENCY_KEYS = 200
  private const val IDEMPOTENCY_TTL_MS = 30_000L
  private val retryMutex = Mutex()
  private val queueLock = Any()
  private val recentMutationKeys = LinkedHashMap<String, Long>(64, 0.75f, true)

  /**
   * Bounded TTL idempotency guard so rapid double-taps or network retries never
   * dispatch duplicate write mutations to Spotify playlists.
   * Returns true if this key should execute, false if it was already seen inside [IDEMPOTENCY_TTL_MS].
   */
  internal fun claimIdempotencyKey(key: String, nowMs: Long = System.currentTimeMillis()): Boolean =
    synchronized(queueLock) {
      val iterator = recentMutationKeys.entries.iterator()
      while (iterator.hasNext()) {
        if (nowMs - iterator.next().value > IDEMPOTENCY_TTL_MS) {
          iterator.remove()
        }
      }
      val existing = recentMutationKeys[key]
      if (existing != null && nowMs - existing <= IDEMPOTENCY_TTL_MS) {
        return false
      }
      while (recentMutationKeys.size >= MAX_IDEMPOTENCY_KEYS) {
        val oldest = recentMutationKeys.entries.iterator()
        if (!oldest.hasNext()) break
        oldest.next()
        oldest.remove()
      }
      recentMutationKeys[key] = nowMs
      true
    }

  internal fun clearIdempotencyKey(key: String) =
    synchronized(queueLock) {
      recentMutationKeys.remove(key)
    }

  enum class SyncStatus {
    IDLE,
    SYNCING,
    SYNCED,
    PENDING_RETRY,
  }

  sealed interface PlaylistSyncResult {
    data object Synced : PlaylistSyncResult
    data object SkippedDisconnected : PlaylistSyncResult
    data object QueuedRetry : PlaylistSyncResult
    data class DeviceOnly(val statusCode: Int, val reason: String) : PlaylistSyncResult
  }

  private val _syncStatus = MutableStateFlow(SyncStatus.IDLE)
  val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

  /** Enabled by default whenever Spotify is connected; users can still turn OFF in Settings. */
  val SpotifyTwoWaySyncKey = booleanPreferencesKey("spotify_two_way_sync")

  private fun retryPrefs(context: Context) =
    context.applicationContext.getSharedPreferences(RETRY_PREFS, Context.MODE_PRIVATE)

  private fun enqueueLikeRetry(context: Context, spotifyTrackId: String, liked: Boolean) {
    synchronized(queueLock) {
      val prefs = retryPrefs(context)
      val current = prefs.getStringSet(KEY_PENDING_LIKES, emptySet()).orEmpty().toMutableSet()
      current.removeAll { it.startsWith("$spotifyTrackId|") }
      current.add("$spotifyTrackId|${if (liked) 1 else 0}")
      prefs.edit().putStringSet(KEY_PENDING_LIKES, current).apply()
    }
    _syncStatus.value = SyncStatus.PENDING_RETRY
  }

  private fun removeSucceededRetry(context: Context, entry: String) {
    synchronized(queueLock) {
      val prefs = retryPrefs(context)
      val current = prefs.getStringSet(KEY_PENDING_LIKES, emptySet()).orEmpty().toMutableSet()
      if (current.remove(entry)) {
        prefs.edit().putStringSet(KEY_PENDING_LIKES, current).apply()
      }
    }
  }

  private fun enqueuePlaylistSaveRetry(
    context: Context,
    playlistId: String,
    saved: Boolean,
    attempts: Int = 1,
  ) {
    val cleanId = playlistId.substringAfterLast(":").trim()
    synchronized(queueLock) {
      val prefs = retryPrefs(context)
      val current = prefs.getStringSet(KEY_PENDING_PLAYLIST_SAVES, emptySet()).orEmpty().toMutableSet()
      current.removeAll { it.startsWith("$cleanId|") }
      if (attempts <= MAX_PLAYLIST_SAVE_ATTEMPTS) {
        current.add("$cleanId|${if (saved) 1 else 0}|$attempts")
      }
      prefs.edit().putStringSet(KEY_PENDING_PLAYLIST_SAVES, current).apply()
    }
    _syncStatus.value = if (hasPendingRetries(context)) SyncStatus.PENDING_RETRY else SyncStatus.IDLE
  }

  private fun clearPlaylistSaveRetry(context: Context, playlistId: String) {
    val cleanId = playlistId.substringAfterLast(":").trim()
    synchronized(queueLock) {
      val prefs = retryPrefs(context)
      val current = prefs.getStringSet(KEY_PENDING_PLAYLIST_SAVES, emptySet()).orEmpty().toMutableSet()
      if (current.removeAll { it.startsWith("$cleanId|") }) {
        prefs.edit().putStringSet(KEY_PENDING_PLAYLIST_SAVES, current).apply()
      }
    }
  }

  private fun removeSucceededPlaylistSaveRetry(context: Context, entry: String) {
    synchronized(queueLock) {
      val prefs = retryPrefs(context)
      val current = prefs.getStringSet(KEY_PENDING_PLAYLIST_SAVES, emptySet()).orEmpty().toMutableSet()
      if (current.remove(entry)) {
        prefs.edit().putStringSet(KEY_PENDING_PLAYLIST_SAVES, current).apply()
      }
    }
  }

  fun clearPendingRetries(context: Context) {
    synchronized(queueLock) {
      retryPrefs(context).edit().clear().apply()
      recentMutationKeys.clear()
    }
    _syncStatus.value = SyncStatus.IDLE
  }

  /** Returns playlist IDs with a pending remote save (`saved = true`) so sync never wipes them. */
  fun pendingSavedPlaylistIds(context: Context): Set<String> =
    synchronized(queueLock) {
      retryPrefs(context)
        .getStringSet(KEY_PENDING_PLAYLIST_SAVES, emptySet())
        .orEmpty()
        .mapNotNull { entry ->
          val parts = entry.split("|")
          if (parts.size >= 2 && parts[1] == "1") parts[0].trim().takeIf { it.isNotBlank() } else null
        }
        .toSet()
    }

  private fun hasPendingRetries(context: Context): Boolean =
    synchronized(queueLock) {
      val prefs = retryPrefs(context)
      prefs.getStringSet(KEY_PENDING_LIKES, emptySet()).orEmpty().isNotEmpty() ||
        prefs.getStringSet(KEY_PENDING_PLAYLIST_SAVES, emptySet()).orEmpty().isNotEmpty() ||
        prefs.getStringSet(KEY_PENDING_PLAYLIST_ADDS, emptySet()).orEmpty().isNotEmpty() ||
        prefs.getStringSet(KEY_PENDING_METADATA_LIKES, emptySet()).orEmpty().isNotEmpty()
    }

  private fun enqueuePlaylistAddRetry(context: Context, playlistId: String, trackIds: List<String>) {
    val cleanId = playlistId.substringAfterLast(":").trim()
    val ids = trackIds.filter { it.isNotBlank() }.distinct()
    if (cleanId.isBlank() || ids.isEmpty()) return
    synchronized(queueLock) {
      val prefs = retryPrefs(context)
      val current = prefs.getStringSet(KEY_PENDING_PLAYLIST_ADDS, emptySet()).orEmpty().toMutableSet()
      ids.forEach { tid -> current.add("$cleanId|$tid") }
      prefs.edit().putStringSet(KEY_PENDING_PLAYLIST_ADDS, current).apply()
    }
    _syncStatus.value = SyncStatus.PENDING_RETRY
  }

  private fun enqueueMetadataLikeRetry(context: Context, title: String, artist: String, liked: Boolean) {
    val cleanTitle = title.trim()
    if (cleanTitle.isBlank()) return
    val keyPrefix = "${cleanTitle.lowercase()}|${artist.trim().lowercase()}|"
    synchronized(queueLock) {
      val prefs = retryPrefs(context)
      val current = prefs.getStringSet(KEY_PENDING_METADATA_LIKES, emptySet()).orEmpty().toMutableSet()
      current.removeAll { it.startsWith(keyPrefix) }
      current.add("$cleanTitle|${artist.trim()}|${if (liked) 1 else 0}")
      prefs.edit().putStringSet(KEY_PENDING_METADATA_LIKES, current).apply()
    }
    _syncStatus.value = SyncStatus.PENDING_RETRY
  }

  fun pendingRetryCount(context: Context): Int =
    synchronized(queueLock) {
      val prefs = retryPrefs(context)
      prefs.getStringSet(KEY_PENDING_LIKES, emptySet()).orEmpty().size +
        prefs.getStringSet(KEY_PENDING_PLAYLIST_SAVES, emptySet()).orEmpty().size +
        prefs.getStringSet(KEY_PENDING_PLAYLIST_ADDS, emptySet()).orEmpty().size +
        prefs.getStringSet(KEY_PENDING_METADATA_LIKES, emptySet()).orEmpty().size
    }

  suspend fun flushPendingRetries(context: Context) =
    withContext(Dispatchers.IO) {
      if (!isEnabled(context)) return@withContext
      retryMutex.withLock {
        val likeSnapshot =
          synchronized(queueLock) {
            retryPrefs(context).getStringSet(KEY_PENDING_LIKES, emptySet()).orEmpty().toList()
          }
        val playlistSnapshot =
          synchronized(queueLock) {
            retryPrefs(context).getStringSet(KEY_PENDING_PLAYLIST_SAVES, emptySet()).orEmpty().toList()
          }
        if (likeSnapshot.isEmpty() && playlistSnapshot.isEmpty()) return@withLock
        _syncStatus.value = SyncStatus.SYNCING
        for (entry in likeSnapshot) {
          val parts = entry.split("|")
          if (parts.size != 2) {
            removeSucceededRetry(context, entry)
            continue
          }
          val trackId = parts[0]
          val liked = parts[1] == "1"
          val res = setTrackLiked(context, trackId, liked, enqueueOnFailure = false)
          if (res.isSuccess) {
            removeSucceededRetry(context, entry)
          }
        }
        for (entry in playlistSnapshot) {
          val parts = entry.split("|")
          if (parts.size < 2) {
            removeSucceededPlaylistSaveRetry(context, entry)
            continue
          }
          val plId = parts[0]
          val saved = parts[1] == "1"
          val attempts = parts.getOrNull(2)?.toIntOrNull() ?: 1
          when (setPlaylistSaved(context, plId, saved, enqueueOnFailure = false)) {
            is PlaylistSyncResult.Synced,
            is PlaylistSyncResult.DeviceOnly,
            is PlaylistSyncResult.SkippedDisconnected,
            -> removeSucceededPlaylistSaveRetry(context, entry)
            is PlaylistSyncResult.QueuedRetry -> {
              if (attempts + 1 <= MAX_PLAYLIST_SAVE_ATTEMPTS) {
                enqueuePlaylistSaveRetry(context, plId, saved, attempts + 1)
              }
            }
          }
        }
        val addSnapshot =
          synchronized(queueLock) {
            retryPrefs(context).getStringSet(KEY_PENDING_PLAYLIST_ADDS, emptySet()).orEmpty().toList()
          }
        for (entry in addSnapshot) {
          val parts = entry.split("|")
          if (parts.size != 2) {
            synchronized(queueLock) {
              val cur = retryPrefs(context).getStringSet(KEY_PENDING_PLAYLIST_ADDS, emptySet()).orEmpty().toMutableSet()
              if (cur.remove(entry)) retryPrefs(context).edit().putStringSet(KEY_PENDING_PLAYLIST_ADDS, cur).apply()
            }
            continue
          }
          val res = addTracksToPlaylist(context, parts[0], listOf(parts[1]), enqueueOnFailure = false)
          if (res.isSuccess) {
            synchronized(queueLock) {
              val cur = retryPrefs(context).getStringSet(KEY_PENDING_PLAYLIST_ADDS, emptySet()).orEmpty().toMutableSet()
              if (cur.remove(entry)) retryPrefs(context).edit().putStringSet(KEY_PENDING_PLAYLIST_ADDS, cur).apply()
            }
          }
        }
        val metaLikeSnapshot =
          synchronized(queueLock) {
            retryPrefs(context).getStringSet(KEY_PENDING_METADATA_LIKES, emptySet()).orEmpty().toList()
          }
        for (entry in metaLikeSnapshot) {
          val parts = entry.split("|")
          if (parts.size != 3) continue
          val res = setSongLikedByMetadata(context, parts[0], parts[1], parts[2] == "1", enqueueOnFailure = false)
          if (res.isSuccess) {
            synchronized(queueLock) {
              val cur = retryPrefs(context).getStringSet(KEY_PENDING_METADATA_LIKES, emptySet()).orEmpty().toMutableSet()
              if (cur.remove(entry)) retryPrefs(context).edit().putStringSet(KEY_PENDING_METADATA_LIKES, cur).apply()
            }
          }
        }
        _syncStatus.value = if (hasPendingRetries(context)) SyncStatus.PENDING_RETRY else SyncStatus.SYNCED
      }
    }

  suspend fun isEnabled(context: Context): Boolean =
    withContext(Dispatchers.IO) {
      val prefs = context.dataStore.data.first()
      prefs[SpotifyTwoWaySyncKey] != false && !prefs[SpotifySpDcKey].isNullOrBlank()
    }

  suspend fun setTrackLiked(
    context: Context,
    spotifyTrackId: String,
    liked: Boolean,
    enqueueOnFailure: Boolean = true,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isEnabled(context)) return@withContext Result.success(Unit)
      if (spotifyTrackId.isBlank()) return@withContext Result.success(Unit)
      _syncStatus.value = SyncStatus.SYNCING
      val prevToken = SpotifySessionManager.getValidAccessToken(context)
      val uri =
        if (spotifyTrackId.startsWith("spotify:")) spotifyTrackId
        else "spotify:track:$spotifyTrackId"
      var res =
        if (liked) Spotify.addToLibrary(listOf(uri))
        else Spotify.removeFromLibrary(listOf(uri))
      // Retry once after refreshing token on HTTP 401.
      if ((res.exceptionOrNull() as? Spotify.SpotifyException)?.statusCode == 401) {
        val refreshed = SpotifySessionManager.forceRefreshAccessToken(context, previousToken = prevToken)
        if (!refreshed.isNullOrBlank()) {
          res =
            if (liked) Spotify.addToLibrary(listOf(uri))
            else Spotify.removeFromLibrary(listOf(uri))
        }
      }
      res.onSuccess {
        _syncStatus.value = SyncStatus.SYNCED
      }.onFailure {
        Timber.tag(TAG).w(it, "Failed syncing like=$liked for $uri")
        if (enqueueOnFailure) {
          enqueueLikeRetry(context, spotifyTrackId, liked)
        } else {
          _syncStatus.value = SyncStatus.PENDING_RETRY
        }
      }
    }

  suspend fun setPlaylistSaved(
    context: Context,
    playlistId: String,
    saved: Boolean,
    enqueueOnFailure: Boolean = true,
  ): PlaylistSyncResult =
    withContext(Dispatchers.IO) {
      if (!isEnabled(context) || playlistId.isBlank() || playlistId == "liked") {
        return@withContext PlaylistSyncResult.SkippedDisconnected
      }
      _syncStatus.value = SyncStatus.SYNCING
      val prevToken = SpotifySessionManager.getValidAccessToken(context)
      val cleanId = playlistId.substringAfterLast(":").trim()
      var res =
        if (saved) Spotify.followPlaylist(cleanId)
        else Spotify.unfollowPlaylist(cleanId)
      // Retry once after refreshing token on HTTP 401.
      if ((res.exceptionOrNull() as? Spotify.SpotifyException)?.statusCode == 401) {
        val refreshed = SpotifySessionManager.forceRefreshAccessToken(context, previousToken = prevToken)
        if (!refreshed.isNullOrBlank()) {
          res =
            if (saved) Spotify.followPlaylist(cleanId)
            else Spotify.unfollowPlaylist(cleanId)
        }
      }
      if (res.isSuccess) {
        clearPlaylistSaveRetry(context, cleanId)
        _syncStatus.value = if (hasPendingRetries(context)) SyncStatus.PENDING_RETRY else SyncStatus.SYNCED
        PlaylistSyncResult.Synced
      } else {
        val err = res.exceptionOrNull()
        val statusCode = (err as? Spotify.SpotifyException)?.statusCode
        val isPermanent = statusCode == 400 || statusCode == 403 || statusCode == 404
        Timber.tag(TAG).w(err, "Failed syncing playlist saved=$saved for $cleanId (status=$statusCode, permanent=$isPermanent)")
        if (isPermanent) {
          clearPlaylistSaveRetry(context, cleanId)
          _syncStatus.value = if (hasPendingRetries(context)) SyncStatus.PENDING_RETRY else SyncStatus.IDLE
          PlaylistSyncResult.DeviceOnly(
            statusCode = statusCode ?: -1,
            reason = err?.message.orEmpty(),
          )
        } else {
          if (enqueueOnFailure) {
            enqueuePlaylistSaveRetry(context, cleanId, saved, attempts = 1)
          } else {
            _syncStatus.value = SyncStatus.PENDING_RETRY
          }
          PlaylistSyncResult.QueuedRetry
        }
      }
    }

  private fun normalizeForMatch(raw: String): String =
    raw.lowercase()
      .replace(Regex("[^a-z0-9\\s]"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()

  /** Saves/unsaves a Spotify album (`spotify:album:<id>`) with offline retry queue. */
  suspend fun setAlbumSaved(
    context: Context,
    spotifyAlbumId: String,
    saved: Boolean,
  ): Result<Unit> =
    setTrackLiked(
      context = context,
      spotifyTrackId =
        if (spotifyAlbumId.startsWith("spotify:")) spotifyAlbumId else "spotify:album:$spotifyAlbumId",
      liked = saved,
    )

  /** Follows/unfollows a Spotify artist (`spotify:artist:<id>`) with offline retry queue. */
  suspend fun setArtistFollowed(
    context: Context,
    spotifyArtistId: String,
    followed: Boolean,
  ): Result<Unit> =
    setTrackLiked(
      context = context,
      spotifyTrackId =
        if (spotifyArtistId.startsWith("spotify:")) spotifyArtistId else "spotify:artist:$spotifyArtistId",
      liked = followed,
    )

  /**
   * Resolves a local/YouTube Music song by title + artist and mirrors its Like status
   * straight into the connected user's real Spotify Liked Songs.
   * When offline/lookup fails, queues retry if [enqueueOnFailure] is true.
   */
  suspend fun setSongLikedByMetadata(
    context: Context,
    title: String,
    artist: String,
    liked: Boolean,
    enqueueOnFailure: Boolean = true,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isEnabled(context)) return@withContext Result.success(Unit)
      val cleanTitle = title.trim()
      if (cleanTitle.isBlank()) return@withContext Result.success(Unit)
      SpotifySessionManager.getValidAccessToken(context)
      val query = listOf(cleanTitle, artist.trim()).filter { it.isNotBlank() }.joinToString(" ")
      val normTitle = normalizeForMatch(cleanTitle)
      val normArtists =
        artist.split(",", "&", "feat.", "ft.", "x")
          .map { normalizeForMatch(it) }
          .filter { it.length >= 2 }
      val candidates =
        runCatching {
          Spotify.search(query = query, types = listOf("track"), limit = 5)
            .getOrNull()
            ?.tracks
            ?.items
            .orEmpty()
        }.getOrDefault(emptyList())
      val match =
        candidates.firstOrNull { candidate ->
          val cTitle = normalizeForMatch(candidate.name)
          val titleOk = cTitle == normTitle || cTitle.startsWith(normTitle) || normTitle.startsWith(cTitle)
          val artistOk =
            normArtists.isEmpty() ||
              candidate.artists.any { ca ->
                val nca = normalizeForMatch(ca.name)
                normArtists.any { na -> nca.contains(na) || na.contains(nca) }
              }
          titleOk && artistOk
        } ?: run {
          if (enqueueOnFailure) enqueueMetadataLikeRetry(context, cleanTitle, artist, liked)
          return@withContext Result.failure(IllegalStateException("Matching track not found on Spotify"))
        }
      setTrackLiked(context = context, spotifyTrackId = match.id, liked = liked, enqueueOnFailure = enqueueOnFailure)
    }

  suspend fun addTracksToPlaylist(
    context: Context,
    playlistId: String,
    trackIds: List<String>,
    idempotencyKey: String? = null,
    enqueueOnFailure: Boolean = true,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isEnabled(context) || playlistId.isBlank() || trackIds.isEmpty()) {
        return@withContext Result.success(Unit)
      }
      val resolvedKey = idempotencyKey ?: "add:$playlistId:${trackIds.sorted().joinToString(",")}"
      if (!claimIdempotencyKey(resolvedKey)) {
        Timber.tag(TAG).d("Skipped duplicate addTracksToPlaylist mutation for $playlistId")
        return@withContext Result.success(Unit)
      }
      SpotifySessionManager.getValidAccessToken(context)
      val uris = trackIds.map { if (it.startsWith("spotify:")) it else "spotify:track:$it" }
      Spotify.addTracksToPlaylist(playlistId, uris)
        .onFailure {
          // Release key on failure so an explicit retry can execute immediately.
          clearIdempotencyKey(resolvedKey)
          if (enqueueOnFailure) enqueuePlaylistAddRetry(context, playlistId, trackIds)
          Timber.tag(TAG).w(it, "Failed adding tracks to Spotify playlist $playlistId")
        }
    }

  suspend fun removeTracksFromPlaylist(
    context: Context,
    playlistId: String,
    items: List<Spotify.PlaylistItemRef>,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isEnabled(context) || playlistId.isBlank() || items.isEmpty()) {
        return@withContext Result.success(Unit)
      }
      SpotifySessionManager.getValidAccessToken(context)
      Spotify.removeTracksFromPlaylist(playlistId, items)
        .onFailure { Timber.tag(TAG).w(it, "Failed removing tracks from Spotify playlist $playlistId") }
    }

  suspend fun moveItemInPlaylist(
    context: Context,
    playlistId: String,
    uids: List<String>,
    beforeUid: String?,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isEnabled(context) || playlistId.isBlank() || uids.isEmpty()) {
        return@withContext Result.success(Unit)
      }
      SpotifySessionManager.getValidAccessToken(context)
      Spotify.moveItemsInPlaylist(
          playlistId = playlistId,
          uids = uids,
          beforeUid = beforeUid,
        )
        .onFailure { Timber.tag(TAG).w(it, "Failed moving item in Spotify playlist $playlistId") }
    }

  suspend fun renamePlaylist(
    context: Context,
    playlistId: String,
    newName: String,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isEnabled(context) || playlistId.isBlank() || newName.isBlank()) {
        return@withContext Result.success(Unit)
      }
      SpotifySessionManager.getValidAccessToken(context)
      Spotify.editPlaylistAttributes(playlistId = playlistId, newName = newName.trim())
        .onFailure { Timber.tag(TAG).w(it, "Failed renaming Spotify playlist $playlistId") }
    }
}
