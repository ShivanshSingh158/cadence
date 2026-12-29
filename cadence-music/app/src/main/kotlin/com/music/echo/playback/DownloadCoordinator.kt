package echo.music.iad1tya.playback

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.DownloadQuality
import echo.music.iad1tya.constants.DownloadQualityKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.db.entities.PinnedDownloadEntity
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.db.entities.PlaylistSongMap
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.db.entities.SongArtistMap
import echo.music.iad1tya.db.entities.SongEntity
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

data class CollectionDownloadJob(
  val collectionId: String,
  val title: String,
  val songIds: List<String>,
  val isPreparing: Boolean = false,
  val isPaused: Boolean = false,
  val unavailableCount: Int = 0,
  val expectedTotalCount: Int = 0,
  val matchedCount: Int = 0,
  val collectionKind: String = "playlist",
  val thumbnailUrl: String? = null,
)

/**
 * App-scoped download orchestrator that NEVER cancels when a user navigates back or closes a
 * screen.
 *
 * Key responsibilities:
 * - Persists full metadata (`PlaylistEntity`, `SongEntity`, `ArtistEntity`, HD artwork) BEFORE
 *   dispatching downloads so `"Unknown" / 0:00` rows never occur.
 * - Checks unified `media_store` first for **instant `< 1 ms` pinning** (0 bytes copied, 0 network
 *   requests!) and queues silent background quality upgrades when target quality is higher.
 * - Journals active collection jobs in `filesDir/collection_download_jobs.json` so progress
 *   survives process death.
 * - Safe `cancelPendingForCollection`: removes ONLY queued/failed items; NEVER deletes completed
 *   downloads unless the user confirms via `removeCollectionDownloads`.
 */
@Singleton
class DownloadCoordinator
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  private val downloadUtil: DownloadUtil,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val jobsFile = File(context.filesDir, "collection_download_jobs.json")
  private val manualPinsFile = File(context.filesDir, "manual_pin_ids.json")
  private val _jobs = MutableStateFlow<Map<String, CollectionDownloadJob>>(emptyMap())
  val jobs: StateFlow<Map<String, CollectionDownloadJob>> = _jobs.asStateFlow()
  private val manualPinnedIds = ConcurrentHashMap.newKeySet<String>()
  private val preparingIds = ConcurrentHashMap.newKeySet<String>()
  private val activeCoroutines = ConcurrentHashMap<String, kotlinx.coroutines.Job>()
  private val collectionGenerations = ConcurrentHashMap<String, Long>()

  private fun nextGeneration(collectionId: String): Long =
    collectionGenerations.compute(collectionId) { _, prev -> (prev ?: 0L) + 1L } ?: 1L

  private fun clearPreparingFlag(collectionId: String) {
    _jobs.update { map ->
      val current = map[collectionId] ?: return@update map
      if (!current.isPreparing) map
      else map + (collectionId to current.copy(isPreparing = false))
    }
    persistJobs()
  }

  init {
    scope.launch {
      restoreManualPins()
      restoreJobs()
    }
  }

  /**
   * Unified single/multi-track download helper for 3-dot menus & track buttons.
   * Marks tracks as standalone manual pins (protected from playlist removal ref-counting),
   * persists full metadata payload, instant-pins cached tracks, and dispatches missing bytes.
   */
  fun enqueueTracks(
    songs: List<Song>,
    collectionType: String = PinnedDownloadEntity.TYPE_SONG,
  ) {
    if (songs.isEmpty()) return
    scope.launch {
      val targetQuality =
        runCatching { DownloadQuality.valueOf(context.dataStore.get(DownloadQualityKey, "HIGH")) }
          .getOrDefault(DownloadQuality.HIGH)
      var sentForeground = false
      var manualChanged = false
      for (song in songs) {
        if (song.song.isLocal) continue
        if (manualPinnedIds.add(song.id)) manualChanged = true
        val payload =
          DownloadTrackPayload(
            title = song.song.title,
            artist = song.artists.joinToString(", ") { it.name },
            durationSec = song.song.duration,
            thumbnailUrl = song.thumbnailUrl,
            albumName = song.album?.title ?: song.song.albumName,
            explicit = song.song.explicit,
          )
        if (downloadUtil.isFullyCachedInMediaStore(song.id)) {
          val cachedBitrate = song.format?.bitrate ?: 0
          val needsUpgrade =
            targetQuality == DownloadQuality.HIGH && cachedBitrate in 1 until 180_000
          downloadUtil.pinAlreadyCached(song.id, payload, needsUpgrade, collectionType)
          if (needsUpgrade) {
            dispatchDownload(song.id, payload, foreground = !sentForeground)
            sentForeground = true
          }
          continue
        }
        val state = downloadUtil.downloads.value[song.id]?.state
        if (state == Download.STATE_QUEUED || state == Download.STATE_DOWNLOADING || state == Download.STATE_COMPLETED) {
          continue
        }
        dispatchDownload(song.id, payload, foreground = !sentForeground)
        sentForeground = true
      }
      if (manualChanged) persistManualPins()
    }
  }

  /** Unified metadata-preserving download helper for [SongItem] / podcast episodes / YT menus. */
  fun enqueueTrackItems(
    items: List<SongItem>,
    collectionType: String = PinnedDownloadEntity.TYPE_SONG,
  ) {
    if (items.isEmpty()) return
    scope.launch {
      val targetQuality =
        runCatching { DownloadQuality.valueOf(context.dataStore.get(DownloadQualityKey, "HIGH")) }
          .getOrDefault(DownloadQuality.HIGH)
      var sentForeground = false
      var manualChanged = false
      for (item in items) {
        if (manualPinnedIds.add(item.id)) manualChanged = true
        database.withTransaction {
          insert(
            SongEntity(
              id = item.id,
              title = item.title,
              duration = item.duration ?: -1,
              thumbnailUrl = item.thumbnail,
              albumName = item.album?.name,
              explicit = item.explicit,
            ),
          )
          item.artists.forEachIndexed { idx, ar ->
            val artistId =
              ar.id?.takeIf { it.isNotBlank() }
                ?: "LA_${UUID.nameUUIDFromBytes(ar.name.toByteArray())}"
            insert(ArtistEntity(id = artistId, name = ar.name))
            insert(SongArtistMap(songId = item.id, artistId = artistId, position = idx))
          }
        }
        val payload =
          DownloadTrackPayload(
            title = item.title,
            artist = item.artists.joinToString(", ") { it.name },
            durationSec = item.duration ?: -1,
            thumbnailUrl = item.thumbnail,
            albumName = item.album?.name,
            explicit = item.explicit,
          )
        if (downloadUtil.isFullyCachedInMediaStore(item.id)) {
          val existingFormat = runCatching { database.getSongByIdBlocking(item.id)?.format }.getOrNull()
          val needsUpgrade =
            targetQuality == DownloadQuality.HIGH &&
              (existingFormat?.bitrate ?: 0) in 1 until 180_000
          downloadUtil.pinAlreadyCached(item.id, payload, needsUpgrade, collectionType)
          if (needsUpgrade) {
            dispatchDownload(item.id, payload, foreground = !sentForeground)
            sentForeground = true
          }
          continue
        }
        val state = downloadUtil.downloads.value[item.id]?.state
        if (state == Download.STATE_QUEUED || state == Download.STATE_DOWNLOADING || state == Download.STATE_COMPLETED) {
          continue
        }
        dispatchDownload(item.id, payload, foreground = !sentForeground)
        sentForeground = true
      }
      if (manualChanged) persistManualPins()
    }
  }

  /** Unified metadata-preserving download helper for [echo.music.iad1tya.models.MediaMetadata]. */
  fun enqueueMediaMetadata(
    items: List<echo.music.iad1tya.models.MediaMetadata>,
    collectionType: String = PinnedDownloadEntity.TYPE_SONG,
  ) {
    if (items.isEmpty()) return
    scope.launch {
      val targetQuality =
        runCatching { DownloadQuality.valueOf(context.dataStore.get(DownloadQualityKey, "HIGH")) }
          .getOrDefault(DownloadQuality.HIGH)
      var sentForeground = false
      var manualChanged = false
      for (meta in items) {
        if (meta.id.startsWith("content://") || meta.id.startsWith("file://")) continue
        if (manualPinnedIds.add(meta.id)) manualChanged = true
        database.transaction { insert(meta) }
        val payload =
          DownloadTrackPayload(
            title = meta.title,
            artist = meta.artists.joinToString(", ") { it.name },
            durationSec = meta.duration,
            thumbnailUrl = meta.thumbnailUrl,
            albumName = meta.album?.title,
            explicit = meta.explicit,
          )
        if (downloadUtil.isFullyCachedInMediaStore(meta.id)) {
          val existingFormat = runCatching { database.getSongByIdBlocking(meta.id)?.format }.getOrNull()
          val needsUpgrade =
            targetQuality == DownloadQuality.HIGH &&
              (existingFormat?.bitrate ?: 0) in 1 until 180_000
          downloadUtil.pinAlreadyCached(meta.id, payload, needsUpgrade, collectionType)
          if (needsUpgrade) {
            dispatchDownload(meta.id, payload, foreground = !sentForeground)
            sentForeground = true
          }
          continue
        }
        val state = downloadUtil.downloads.value[meta.id]?.state
        if (state == Download.STATE_QUEUED || state == Download.STATE_DOWNLOADING || state == Download.STATE_COMPLETED) {
          continue
        }
        dispatchDownload(meta.id, payload, foreground = !sentForeground)
        sentForeground = true
      }
      if (manualChanged) persistManualPins()
    }
  }

  /**
   * Explicitly removes download(s) for specific track ID(s) (e.g. user tapped "Remove download"
   * on a song menu). Handles BOTH DownloadManager entries and instantly-pinned `media_store` tracks.
   */
  fun removeTrackDownloads(songIds: Collection<String>) {
    val ids = songIds.distinct()
    if (ids.isEmpty()) return
    var manualChanged = false
    ids.forEach { if (manualPinnedIds.remove(it)) manualChanged = true }
    if (manualChanged) persistManualPins()
    scope.launch {
      ids.forEach { id ->
        downloadUtil.unpinMedia(id)
        if (downloadUtil.downloads.value[id] != null) {
          runCatching {
            DownloadService.sendRemoveDownload(context, ExoDownloadService::class.java, id, false)
          }
        }
      }
    }
  }

  /** Enqueues a local `Song` collection (Album, Local Playlist, Artist Songs, Downloads). */
  fun enqueueSongs(
    collectionId: String,
    title: String,
    songs: List<Song>,
    artworkUrl: String? = null,
    collectionType: String = PinnedDownloadEntity.TYPE_SONG,
    preserveExistingJobIds: Boolean = false,
  ) {
    if (songs.isEmpty()) return
    if (!preparingIds.add(collectionId)) return
    val gen = nextGeneration(collectionId)
    val task = scope.launch {
      try {
        artworkUrl?.takeIf { it.isNotBlank() }?.let {
          OfflineArtworkStore.pin(context, "collection:$collectionId", it)
        }
        val existingJob = _jobs.value[collectionId]
        val allIds =
          if (preserveExistingJobIds && existingJob != null) {
            (existingJob.songIds + songs.map { it.id }).distinct()
          } else {
            songs.map { it.id }.distinct()
          }
        updateJob(
          CollectionDownloadJob(
            collectionId = collectionId,
            title = title,
            songIds = allIds,
            isPreparing = false,
            unavailableCount = if (preserveExistingJobIds) existingJob?.unavailableCount ?: 0 else 0,
            expectedTotalCount =
              if (preserveExistingJobIds) maxOf(existingJob?.expectedTotalCount ?: 0, allIds.size)
              else allIds.size,
            matchedCount =
              if (preserveExistingJobIds) maxOf(existingJob?.matchedCount ?: 0, allIds.size)
              else allIds.size,
            collectionKind =
              if (preserveExistingJobIds && existingJob != null) existingJob.collectionKind
              else if (collectionType == PinnedDownloadEntity.TYPE_PODCAST) "podcast"
              else "playlist",
            thumbnailUrl = artworkUrl ?: existingJob?.thumbnailUrl,
          ),
        )

        val targetQuality =
          runCatching { DownloadQuality.valueOf(context.dataStore.get(DownloadQualityKey, "HIGH")) }
            .getOrDefault(DownloadQuality.HIGH)

        var sentForeground = false
        for (song in songs) {
          if (collectionGenerations[collectionId] != gen) return@launch
          val payload =
            DownloadTrackPayload(
              title = song.song.title,
              artist = song.artists.joinToString(", ") { it.name },
              durationSec = song.song.duration,
              thumbnailUrl = song.thumbnailUrl,
              albumName = song.album?.title ?: song.song.albumName,
              explicit = song.song.explicit,
            )
          if (downloadUtil.isFullyCachedInMediaStore(song.id)) {
            val cachedBitrate = song.format?.bitrate ?: 0
            val needsUpgrade =
              targetQuality == DownloadQuality.HIGH && cachedBitrate in 1 until 180_000
            downloadUtil.pinAlreadyCached(song.id, payload, needsUpgrade, collectionType)
            if (needsUpgrade) {
              dispatchDownload(song.id, payload, foreground = !sentForeground)
              sentForeground = true
            }
            continue
          }
          if (song.id in downloadUtil.pinnedIds.value) continue
          val state = downloadUtil.downloads.value[song.id]?.state
          if (state == Download.STATE_QUEUED || state == Download.STATE_DOWNLOADING || state == Download.STATE_COMPLETED) {
            continue
          }
          dispatchDownload(song.id, payload, foreground = !sentForeground)
          sentForeground = true
        }
      } catch (e: kotlinx.coroutines.CancellationException) {
        Timber.tag(TAG).i("Cancelled enqueueSongs for $collectionId")
        throw e
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Failed enqueueSongs for $collectionId")
      } finally {
        clearPreparingFlag(collectionId)
        preparingIds.remove(collectionId)
        activeCoroutines.remove(collectionId)
      }
    }
    activeCoroutines[collectionId] = task
  }

  /**
   * Enqueues an online YouTube Music playlist/album inside the app-scoped coroutine so pressing
   * Back immediately after tapping Download NEVER cancels pagination or queuing.
   */
  fun enqueueOnlinePlaylist(
    playlistId: String,
    title: String,
    thumbnailUrl: String?,
    initialSongs: List<SongItem>,
    initialContinuation: String? = null,
    isPodcast: Boolean = false,
    skipEnsurePlaylistRow: Boolean = false,
  ) {
    if (!preparingIds.add(playlistId)) return
    val gen = nextGeneration(playlistId)
    val task = scope.launch {
      try {
        updateJob(
          CollectionDownloadJob(
            collectionId = playlistId,
            title = title,
            songIds = initialSongs.map { it.id },
            isPreparing = true,
            expectedTotalCount = initialSongs.size,
            matchedCount = initialSongs.size,
          ),
        )
        thumbnailUrl?.takeIf { it.isNotBlank() }?.let {
          OfflineArtworkStore.pin(context, "collection:$playlistId", it)
        }

        // Persist playlist row so offline Library can open it even if user didn't tap '+'
        val dbPlaylistId =
          if (skipEnsurePlaylistRow) playlistId
          else ensurePlaylistInRoom(playlistId, title, thumbnailUrl)

        val collected = LinkedHashMap<String, SongItem>()
        initialSongs.forEach { collected[it.id] = it }
        var sentForeground = false
        var position = 0

        if (collectionGenerations[playlistId] != gen) return@launch
        position =
          persistAndQueueBatch(
            items = initialSongs,
            dbPlaylistId = dbPlaylistId,
            startPosition = position,
            isPodcast = isPodcast,
            sentForeground = sentForeground,
            collectionId = playlistId,
            gen = gen,
          ).also { sentForeground = sentForeground || it.first }.second

        var token = initialContinuation
        while (token != null && collected.size < MAX_ONLINE_SONGS) {
          if (collectionGenerations[playlistId] != gen) return@launch
          val page = YouTube.playlistContinuation(token).getOrNull() ?: break
          if (collectionGenerations[playlistId] != gen) return@launch
          val newSongs = page.songs.filter { collected.putIfAbsent(it.id, it) == null }
          if (newSongs.isNotEmpty()) {
            val res =
              persistAndQueueBatch(
                items = newSongs,
                dbPlaylistId = dbPlaylistId,
                startPosition = position,
                isPodcast = isPodcast,
                sentForeground = sentForeground,
                collectionId = playlistId,
                gen = gen,
              )
            sentForeground = sentForeground || res.first
            position = res.second
          }
          token = page.continuation
          if (collectionGenerations[playlistId] != gen) return@launch
          updateJob(
            CollectionDownloadJob(
              collectionId = playlistId,
              title = title,
              songIds = collected.keys.toList(),
              isPreparing = token != null,
              expectedTotalCount = collected.size,
              matchedCount = collected.size,
              thumbnailUrl = thumbnailUrl,
            ),
          )
        }

        if (collectionGenerations[playlistId] != gen) return@launch
        updateJob(
          CollectionDownloadJob(
            collectionId = playlistId,
            title = title,
            songIds = collected.keys.toList(),
            isPreparing = false,
            expectedTotalCount = collected.size,
            matchedCount = collected.size,
            thumbnailUrl = thumbnailUrl,
          ),
        )
      } catch (e: kotlinx.coroutines.CancellationException) {
        Timber.tag(TAG).i("Cancelled preparing online playlist $playlistId")
        throw e
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Failed enqueueing online playlist $playlistId")
      } finally {
        clearPreparingFlag(playlistId)
        preparingIds.remove(playlistId)
        activeCoroutines.remove(playlistId)
      }
    }
    activeCoroutines[playlistId] = task
  }

  private suspend fun persistAndQueueBatch(
    items: List<SongItem>,
    dbPlaylistId: String,
    startPosition: Int,
    isPodcast: Boolean,
    sentForeground: Boolean,
    collectionId: String,
    gen: Long,
  ): Pair<Boolean, Int> {
    var pos = startPosition
    var fgUsed = sentForeground
    val targetQuality =
      runCatching { DownloadQuality.valueOf(context.dataStore.get(DownloadQualityKey, "HIGH")) }
        .getOrDefault(DownloadQuality.HIGH)

    // Persist full SongEntity + ArtistEntity + PlaylistSongMap BEFORE downloading!
    database.withTransaction {
      items.forEach { item ->
        insert(
          SongEntity(
            id = item.id,
            title = item.title,
            duration = item.duration ?: -1,
            thumbnailUrl = item.thumbnail,
            albumName = item.album?.name,
            explicit = item.explicit,
          ),
        )
        item.artists.forEachIndexed { idx, ar ->
          val artistId =
            ar.id?.takeIf { it.isNotBlank() }
              ?: "LA_${UUID.nameUUIDFromBytes(ar.name.toByteArray())}"
          insert(ArtistEntity(id = artistId, name = ar.name))
          insert(SongArtistMap(songId = item.id, artistId = artistId, position = idx))
        }
        insert(PlaylistSongMap(songId = item.id, playlistId = dbPlaylistId, position = pos++))
      }
    }

    val colType = if (isPodcast) PinnedDownloadEntity.TYPE_PODCAST else PinnedDownloadEntity.TYPE_SONG
    items.forEach { item ->
      if (collectionGenerations[collectionId] != gen) return fgUsed to pos
      val payload =
        DownloadTrackPayload(
          title = item.title,
          artist = item.artists.joinToString(", ") { it.name },
          durationSec = item.duration ?: -1,
          thumbnailUrl = item.thumbnail,
          albumName = item.album?.name,
          explicit = item.explicit,
        )
      if (downloadUtil.isFullyCachedInMediaStore(item.id)) {
        val existingFormat = runCatching { database.getSongByIdBlocking(item.id)?.format }.getOrNull()
        val needsUpgrade =
          targetQuality == DownloadQuality.HIGH &&
            (existingFormat?.bitrate ?: 0) in 1 until 180_000
        downloadUtil.pinAlreadyCached(item.id, payload, needsUpgrade, colType)
        if (needsUpgrade) {
          dispatchDownload(item.id, payload, foreground = !fgUsed)
          fgUsed = true
        }
        return@forEach
      }
      if (item.id in downloadUtil.pinnedIds.value) return@forEach
      val st = downloadUtil.downloads.value[item.id]?.state
      if (st == Download.STATE_QUEUED || st == Download.STATE_DOWNLOADING || st == Download.STATE_COMPLETED) {
        return@forEach
      }
      dispatchDownload(item.id, payload, foreground = !fgUsed)
      fgUsed = true
    }
    return fgUsed to pos
  }

  /**
   * App-scoped Spotify playlist download orchestrator.
   * Persists `SP_$playlistId` into Room AND [com.music.echo.spotify.SpotifyPlaylistCache] so
   * reopening the playlist offline always works, counts unmatched tracks as `unavailableCount`
   * (so `49 downloaded + 1 skipped` still turns **solid green**!), and never cancels on Back.
   */
  fun enqueueSpotifyPlaylist(
    playlistId: String,
    title: String,
    coverUrl: String?,
    tracks: List<echo.music.iad1tya.spotify.models.SpotifyTrack>,
    resolver: com.music.echo.spotify.SpotifyPlaybackResolver,
    onTrackResolved: ((spotifyTrackId: String, ytVideoId: String) -> Unit)? = null,
  ) {
    if (tracks.isEmpty()) return
    val collectionKey = "SP_$playlistId"
    if (!preparingIds.add(collectionKey)) return
    val gen = nextGeneration(collectionKey)
    val task = scope.launch {
      try {
        coverUrl?.takeIf { it.isNotBlank() }?.let {
          OfflineArtworkStore.pin(context, "collection:$collectionKey", it)
        }
        // Save full Spotify playlist metadata locally for instant offline reopen.
        runCatching {
          com.music.echo.spotify.SpotifyPlaylistCache.save(
            context = context,
            playlistId = playlistId,
            title = title,
            coverUrl = coverUrl,
            totalCount = tracks.size,
            tracks = tracks,
          )
        }
        val dbPlaylistId = ensureSpotifyPlaylistInRoom(collectionKey, playlistId, title, coverUrl, tracks.size)
        updateJob(
          CollectionDownloadJob(
            collectionId = collectionKey,
            title = title,
            songIds = emptyList(),
            isPreparing = true,
            expectedTotalCount = tracks.size,
            matchedCount = 0,
            collectionKind = "spotify_playlist",
            thumbnailUrl = coverUrl,
          ),
        )

        val resolvedIds = mutableListOf<String>()
        var unavailable = 0
        var processed = 0
        var sentForeground = false
        var pos = 0

        val targetQuality =
          runCatching { DownloadQuality.valueOf(context.dataStore.get(DownloadQualityKey, "HIGH")) }
            .getOrDefault(DownloadQuality.HIGH)

        for (track in tracks) {
          if (collectionGenerations[collectionKey] != gen) return@launch
          kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.let { job ->
            if (!job.isActive) throw kotlinx.coroutines.CancellationException()
          }
          processed++
          val resolved =
            try {
              resolver.resolveTrack(track)
            } catch (ce: kotlinx.coroutines.CancellationException) {
              throw ce
            } catch (_: Exception) {
              null
            }
          if (collectionGenerations[collectionKey] != gen) return@launch
          if (resolved == null) {
            unavailable++
            updateJob(
              CollectionDownloadJob(
                collectionId = collectionKey,
                title = title,
                songIds = resolvedIds.toList(),
                isPreparing = true,
                unavailableCount = unavailable,
                expectedTotalCount = tracks.size,
                matchedCount = processed,
                collectionKind = "spotify_playlist",
                thumbnailUrl = coverUrl,
              ),
            )
            continue
          }
          onTrackResolved?.invoke(track.id, resolved.id)
          if (resolved.id !in resolvedIds) {
            resolvedIds += resolved.id
          }
          database.withTransaction {
            insert(
              SongEntity(
                id = resolved.id,
                title = resolved.title.ifBlank { track.name },
                duration = resolved.duration ?: (track.durationMs / 1000).takeIf { it > 0 } ?: -1,
                thumbnailUrl = resolved.thumbnail.ifBlank { track.album?.images?.firstOrNull()?.url.orEmpty() },
                albumName = resolved.album?.name ?: track.album?.name,
                explicit = resolved.explicit || track.explicit,
              ),
            )
            resolved.artists.forEachIndexed { idx, ar ->
              val artistId =
                ar.id?.takeIf { it.isNotBlank() }
                  ?: "LA_${UUID.nameUUIDFromBytes(ar.name.toByteArray())}"
              insert(ArtistEntity(id = artistId, name = ar.name))
              insert(SongArtistMap(songId = resolved.id, artistId = artistId, position = idx))
            }
            insert(PlaylistSongMap(songId = resolved.id, playlistId = dbPlaylistId, position = pos++))
          }

          val payload =
            DownloadTrackPayload(
              title = resolved.title.ifBlank { track.name },
              artist = resolved.artists.joinToString(", ") { it.name }.ifBlank {
                track.artists.joinToString(", ") { it.name }
              },
              durationSec = resolved.duration ?: (track.durationMs / 1000).takeIf { it > 0 } ?: -1,
              thumbnailUrl = resolved.thumbnail.ifBlank { track.album?.images?.firstOrNull()?.url },
              albumName = resolved.album?.name ?: track.album?.name,
              explicit = resolved.explicit || track.explicit,
            )

          if (downloadUtil.isFullyCachedInMediaStore(resolved.id)) {
            val existingFormat = runCatching { database.getSongByIdBlocking(resolved.id)?.format }.getOrNull()
            val needsUpgrade =
              targetQuality == DownloadQuality.HIGH &&
                (existingFormat?.bitrate ?: 0) in 1 until 180_000
            downloadUtil.pinAlreadyCached(resolved.id, payload, needsUpgrade, PinnedDownloadEntity.TYPE_SONG)
            if (needsUpgrade) {
              dispatchDownload(resolved.id, payload, foreground = !sentForeground)
              sentForeground = true
            }
          } else if (resolved.id !in downloadUtil.pinnedIds.value) {
            val st = downloadUtil.downloads.value[resolved.id]?.state
            if (st != Download.STATE_QUEUED && st != Download.STATE_DOWNLOADING && st != Download.STATE_COMPLETED) {
              dispatchDownload(resolved.id, payload, foreground = !sentForeground)
              sentForeground = true
            }
          }

          if (collectionGenerations[collectionKey] != gen) return@launch
          updateJob(
            CollectionDownloadJob(
              collectionId = collectionKey,
              title = title,
              songIds = resolvedIds.toList(),
              isPreparing = true,
              unavailableCount = unavailable,
              expectedTotalCount = tracks.size,
              matchedCount = processed,
              collectionKind = "spotify_playlist",
              thumbnailUrl = coverUrl,
            ),
          )
        }

        if (collectionGenerations[collectionKey] != gen) return@launch
        updateJob(
          CollectionDownloadJob(
            collectionId = collectionKey,
            title = title,
            songIds = resolvedIds.toList(),
            isPreparing = false,
            unavailableCount = unavailable,
            expectedTotalCount = tracks.size,
            matchedCount = tracks.size,
            collectionKind = "spotify_playlist",
            thumbnailUrl = coverUrl,
          ),
        )
      } catch (e: kotlinx.coroutines.CancellationException) {
        Timber.tag(TAG).i("Cancelled preparing Spotify playlist $playlistId")
        throw e
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Failed enqueueing Spotify playlist $playlistId")
      } finally {
        clearPreparingFlag(collectionKey)
        preparingIds.remove(collectionKey)
        activeCoroutines.remove(collectionKey)
      }
    }
    activeCoroutines[collectionKey] = task
  }

  private suspend fun ensureSpotifyPlaylistInRoom(
    dbId: String,
    spotifyPlaylistId: String,
    title: String,
    coverUrl: String?,
    remoteSongCount: Int,
  ): String {
    val existing = runCatching { database.getPlaylistByIdBlocking(dbId)?.playlist }.getOrNull()
    val now = java.time.LocalDateTime.now()
    if (existing != null) {
      database.update(
        existing.copy(
          name = title.ifBlank { existing.name },
          thumbnailUrl = coverUrl ?: existing.thumbnailUrl,
          remoteSongCount = remoteSongCount.takeIf { it > 0 } ?: existing.remoteSongCount,
          lastUpdateTime = now,
        ),
      )
      return existing.id
    }
    database.insert(
      PlaylistEntity(
        id = dbId,
        name = title.ifBlank { "Spotify Playlist" },
        browseId = "spotify:$spotifyPlaylistId",
        thumbnailUrl = coverUrl,
        remoteSongCount = remoteSongCount.takeIf { it > 0 },
        lastUpdateTime = now,
        isEditable = false,
        isLocal = false,
      ),
    )
    return dbId
  }

  private suspend fun ensurePlaylistInRoom(
    browseId: String,
    title: String,
    thumbnailUrl: String?,
  ): String {
    val existing = runCatching { database.playlistByBrowseId(browseId).first()?.playlist }.getOrNull()
    if (existing != null) return existing.id
    val entity =
      PlaylistEntity(
        name = title,
        browseId = browseId,
        thumbnailUrl = thumbnailUrl,
        isEditable = false,
      )
    database.insert(entity)
    return entity.id
  }

  private fun dispatchDownload(
    songId: String,
    payload: DownloadTrackPayload,
    foreground: Boolean,
  ) {
    val req =
      DownloadRequest.Builder(songId, songId.toUri())
        .setCustomCacheKey(songId)
        .setData(DownloadUtil.encodePayload(payload))
        .build()
    runCatching {
      DownloadService.sendAddDownload(context, ExoDownloadService::class.java, req, foreground)
    }.onFailure {
      runCatching {
        DownloadService.sendAddDownload(context, ExoDownloadService::class.java, req, false)
      }
    }
  }

  fun pauseAll() {
    runCatching { DownloadService.sendPauseDownloads(context, ExoDownloadService::class.java, false) }
    _jobs.update { map ->
      map.mapValues { (_, job) -> job.copy(isPaused = true) }
    }
    persistJobs()
  }

  fun resumeAll() {
    runCatching { DownloadService.sendResumeDownloads(context, ExoDownloadService::class.java, false) }
    _jobs.update { map ->
      map.mapValues { (_, job) -> job.copy(isPaused = false) }
    }
    persistJobs()
  }

  /**
   * Cancels ANY running preparing coroutine AND removes queued/failed downloads from ExoPlayer.
   * NEVER deletes completed offline songs!
   */
  fun cancelPendingForCollection(collectionId: String, songIds: List<String>): Int {
    nextGeneration(collectionId)
    val activeJob = activeCoroutines.remove(collectionId)
    val wasPreparing = activeJob != null
    activeJob?.cancel()
    preparingIds.remove(collectionId)

    val jobIds = _jobs.value[collectionId]?.songIds.orEmpty()
    val allIds = (jobIds + songIds).distinct()
    val downloads = downloadUtil.downloads.value
    val pendingIds =
      allIds.filter { id ->
        val st = downloads[id]?.state
        st == Download.STATE_QUEUED ||
          st == Download.STATE_DOWNLOADING ||
          st == Download.STATE_FAILED ||
          st == Download.STATE_STOPPED ||
          st == Download.STATE_RESTARTING
      }
    _jobs.update { it - collectionId }
    scope.launch {
      pendingIds.forEach { id ->
        runCatching {
          DownloadService.sendRemoveDownload(context, ExoDownloadService::class.java, id, false)
        }
      }
      persistJobs()
    }
    return pendingIds.size + if (wasPreparing && pendingIds.isEmpty()) 1 else 0
  }

  fun retryFailedForCollection(
    collectionId: String,
    songs: List<Song>,
    title: String? = null,
    onResult: ((Int) -> Unit)? = null,
  ) {
    if (collectionId in preparingIds) {
      onResult?.invoke(0)
      return
    }
    val downloads = downloadUtil.downloads.value
    val toRetry =
      songs.filter { song ->
        val fullyCached = downloadUtil.isFullyCachedInMediaStore(song.id)
        val pinnedAndComplete = song.id in downloadUtil.pinnedIds.value && fullyCached
        !pinnedAndComplete &&
          downloads[song.id]?.state != Download.STATE_COMPLETED &&
          downloads[song.id]?.state != Download.STATE_DOWNLOADING
      }
    if (toRetry.isNotEmpty()) {
      enqueueSongs(
        collectionId = collectionId,
        title = title ?: _jobs.value[collectionId]?.title ?: "Downloads",
        songs = toRetry,
        preserveExistingJobIds = true,
      )
    }
    onResult?.invoke(toRetry.size)
  }

  /**
   * Called ONLY after user confirms removal dialog.
   * Reference-counts every track against other active downloaded collections AND standalone
   * manual pins so removing Playlist A NEVER deletes songs still owned by Playlist B!
   */
  fun removeCollectionDownloads(collectionId: String, songIds: List<String>): Int {
    val removeGen = nextGeneration(collectionId)
    activeCoroutines.remove(collectionId)?.cancel()
    preparingIds.remove(collectionId)
    val jobIds = _jobs.value[collectionId]?.songIds.orEmpty()
    val allIds = (jobIds + songIds).distinct()
    val otherOwnedIds =
      _jobs.value
        .filterKeys { it != collectionId }
        .values
        .flatMap { it.songIds }
        .toSet()
    val idsToDelete =
      if (collectionId == "__all__") allIds
      else allIds.filter { it !in otherOwnedIds && it !in manualPinnedIds }
    val pinned = downloadUtil.pinnedIds.value
    val downloadsNow = downloadUtil.downloads.value
    val removableCount =
      idsToDelete.count { id -> id in pinned || downloadsNow[id] != null }
    _jobs.update { it - collectionId }
    scope.launch {
      idsToDelete.forEach { id ->
        if (collectionGenerations[collectionId] != removeGen) return@launch
        downloadUtil.unpinMedia(id)
        if (downloadUtil.downloads.value[id] != null) {
          runCatching {
            DownloadService.sendRemoveDownload(context, ExoDownloadService::class.java, id, false)
          }
        }
      }
      if (collectionGenerations[collectionId] == removeGen) {
        OfflineArtworkStore.unpin(context, "collection:$collectionId")
        persistJobs()
      }
    }
    return removableCount
  }

  /** Safely clears ALL downloaded collections, manual pins, active prepare loops, and media_store pins. */
  fun clearAllDownloads(extraSongIds: Collection<String> = emptyList()) {
    _jobs.value.keys.toList().forEach { nextGeneration(it) }
    activeCoroutines.values.forEach { it.cancel() }
    activeCoroutines.clear()
    preparingIds.clear()
    val jobIds = _jobs.value.values.flatMap { it.songIds }
    val allIds = (jobIds + extraSongIds + manualPinnedIds).distinct()
    val collectionIds = _jobs.value.keys.toList()
    _jobs.value = emptyMap()
    manualPinnedIds.clear()
    persistJobs()
    persistManualPins()
    scope.launch {
      val pinned =
        runCatching { database.pinnedDownloadDao.getAllIdsBlocking().toSet() }
          .getOrDefault(emptySet())
      val unionIds = (allIds + pinned).distinct()
      runCatching { database.pinnedDownloadDao.clear() }
      unionIds.forEach { id ->
        runCatching { database.updateDownloadedInfo(id, false, null) }
        OfflineArtworkStore.unpin(context, "song:$id")
      }
      collectionIds.forEach { colId ->
        OfflineArtworkStore.unpin(context, "collection:$colId")
      }
      downloadUtil.clearAllPinsMemory()
      runCatching {
        DownloadService.sendRemoveAllDownloads(context, ExoDownloadService::class.java, false)
      }
    }
  }

  fun aggregateFor(
    collectionId: String,
    songIds: List<String>,
    downloads: Map<String, Download>,
    pinnedIds: Set<String>,
    expectedTotalCount: Int = 0,
  ): CollectionDownloadAggregate {
    val job = _jobs.value[collectionId]
    val effectiveIds =
      if (job != null && job.songIds.isNotEmpty()) {
        (job.songIds + songIds).distinct()
      } else {
        songIds.distinct()
      }
    return DownloadUtil.computeAggregate(
      songIds = effectiveIds,
      downloads = downloads,
      pinnedIds = pinnedIds,
      isPreparing = job?.isPreparing == true,
      isPaused = job?.isPaused == true,
      unavailableCount = job?.unavailableCount ?: 0,
      hasActiveJob = job != null,
      expectedTotalCount = maxOf(expectedTotalCount, job?.expectedTotalCount ?: 0),
      matchedCount = job?.matchedCount ?: 0,
    )
  }

  private fun updateJob(job: CollectionDownloadJob) {
    _jobs.update { it + (job.collectionId to job) }
    persistJobs()
  }

  private fun persistManualPins() {
    runCatching {
      val arr = JSONArray(manualPinnedIds.toList())
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(manualPinsFile, arr.toString())
    }
  }

  private fun restoreManualPins() {
    runCatching {
      if (!manualPinsFile.isFile) return
      val arr = JSONArray(manualPinsFile.readText())
      for (i in 0 until arr.length()) {
        arr.optString(i).takeIf { it.isNotBlank() }?.let { manualPinnedIds.add(it) }
      }
    }
  }

  private fun persistJobs() {
    runCatching {
      val arr = JSONArray()
      _jobs.value.values.forEach { job ->
        arr.put(
          JSONObject()
            .put("id", job.collectionId)
            .put("title", job.title)
            .put("paused", job.isPaused)
            .put("unavailable", job.unavailableCount)
            .put("expectedTotal", job.expectedTotalCount)
            .put("matched", job.matchedCount)
            .put("kind", job.collectionKind)
            .put("thumb", job.thumbnailUrl.orEmpty())
            .put("ids", JSONArray(job.songIds)),
        )
      }
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(jobsFile, arr.toString())
    }
  }

  private fun restoreJobs() {
    runCatching {
      if (!jobsFile.isFile) return
      val arr = JSONArray(jobsFile.readText())
      val restored = mutableMapOf<String, CollectionDownloadJob>()
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
        val idsArr = o.optJSONArray("ids") ?: continue
        val ids = buildList {
          for (j in 0 until idsArr.length()) idsArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
        }
        restored[id] =
          CollectionDownloadJob(
            collectionId = id,
            title = o.optString("title"),
            songIds = ids,
            isPreparing = false,
            isPaused = o.optBoolean("paused", false),
            unavailableCount = o.optInt("unavailable", 0),
            expectedTotalCount = o.optInt("expectedTotal", 0),
            matchedCount = o.optInt("matched", 0),
            collectionKind = o.optString("kind", "playlist"),
            thumbnailUrl = o.optString("thumb").takeIf { it.isNotBlank() },
          )
      }
      _jobs.value = restored
    }
  }

  companion object {
    private const val TAG = "DownloadCoordinator"
    private const val MAX_ONLINE_SONGS = 5000
  }
}
