package echo.music.iad1tya.ui.player

import android.content.Context
import androidx.media3.common.MediaItem
import echo.music.iad1tya.applecanvas.AppleMusicCanvasProvider
import echo.music.iad1tya.canvas.CanvasArtwork
import echo.music.iad1tya.canvas.TidalCanvasProvider
import echo.music.iad1tya.spotify.Spotify
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class CanvasTrackRef(
  val mediaId: String,
  val title: String,
  val artist: String,
  val album: String = "",
) {
  companion object {
    fun fromMediaItem(item: MediaItem?): CanvasTrackRef? {
      item ?: return null
      val id = item.mediaId.takeIf { it.isNotBlank() } ?: return null
      val title = item.mediaMetadata.title?.toString().orEmpty()
      val artist = item.mediaMetadata.artist?.toString().orEmpty()
      val album = item.mediaMetadata.albumTitle?.toString().orEmpty()
      if (title.isBlank()) return null
      return CanvasTrackRef(mediaId = id, title = title, artist = artist, album = album)
    }
  }
}

/**
 * Pre-fetches Canvas looping artwork for the current, previous, and next queue tracks
 * in parallel on Dispatchers.IO so adjacent Canvas videos are ready before the user swipes.
 */
class CanvasPreloader {
  private companion object {
    const val MAX_CANVAS_MAP_ENTRIES = 64
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var activeJob: Job? = null
  private val inFlight: MutableSet<String> = ConcurrentHashMap.newKeySet()

  private val _canvasMap = MutableStateFlow<Map<String, CanvasArtwork?>>(emptyMap())
  val canvasMap: StateFlow<Map<String, CanvasArtwork?>> = _canvasMap.asStateFlow()

  private fun putAllBounded(
    current: Map<String, CanvasArtwork?>,
    updates: Map<String, CanvasArtwork?>,
  ): Map<String, CanvasArtwork?> {
    if (updates.isEmpty()) return current
    val next = LinkedHashMap<String, CanvasArtwork?>(current.size + updates.size)
    next.putAll(current)
    for ((k, v) in updates) {
      next.remove(k)
      next[k] = v
    }
    while (next.size > MAX_CANVAS_MAP_ENTRIES) {
      val iterator = next.entries.iterator()
      if (!iterator.hasNext()) break
      iterator.next()
      iterator.remove()
    }
    return next
  }

  fun prefetch(context: Context, tracks: List<CanvasTrackRef>) {
    val valid = tracks.filter { it.mediaId.isNotBlank() }.distinctBy { it.mediaId }
    if (valid.isEmpty()) return

    val appContext = context.applicationContext
    val currentKnown = _canvasMap.value

    // Emit any memory-cached entries immediately on the calling thread.
    val immediateUpdates = mutableMapOf<String, CanvasArtwork?>()
    val toFetch = mutableListOf<CanvasTrackRef>()
    for (track in valid) {
      val mem = CanvasArtworkPlaybackCache.get(track.mediaId)
      if (mem != null) {
        if (currentKnown[track.mediaId] != mem) {
          immediateUpdates[track.mediaId] = mem
        }
      } else if (!currentKnown.containsKey(track.mediaId) && !inFlight.contains(track.mediaId)) {
        toFetch.add(track)
      }
    }
    if (immediateUpdates.isNotEmpty()) {
      _canvasMap.update { putAllBounded(it, immediateUpdates) }
    }
    if (toFetch.isEmpty()) return

    activeJob?.cancel()
    activeJob =
      scope.launch {
        supervisorScope {
          toFetch
            .map { track ->
              async {
                if (!markInFlight(track.mediaId)) return@async
                try {
                  val artwork = fetchForTrack(appContext, track)
                  if (artwork != null) {
                    CanvasArtworkPlaybackCache.put(track.mediaId, artwork)
                  }
                  _canvasMap.update { putAllBounded(it, mapOf(track.mediaId to artwork)) }
                } catch (e: CancellationException) {
                  throw e
                } catch (_: Exception) {
                  // Leave uncached on transient network failure so retry is possible.
                } finally {
                  unmarkInFlight(track.mediaId)
                }
              }
            }
            .awaitAll()
        }
      }
  }

  fun putKnown(mediaId: String, artwork: CanvasArtwork?) {
    if (mediaId.isBlank()) return
    if (artwork != null) {
      CanvasArtworkPlaybackCache.put(mediaId, artwork)
    }
    _canvasMap.update { putAllBounded(it, mapOf(mediaId to artwork)) }
  }

  fun cancel() {
    activeJob?.cancel()
    activeJob = null
  }

  fun dispose() {
    cancel()
    inFlight.clear()
    scope.cancel()
  }

  private fun markInFlight(mediaId: String): Boolean = inFlight.add(mediaId)

  private fun unmarkInFlight(mediaId: String) {
    inFlight.remove(mediaId)
  }

  private suspend fun fetchForTrack(context: Context, track: CanvasTrackRef): CanvasArtwork? =
    withContext(Dispatchers.IO) {
      // 1. Check disk cache
      try {
        val file = File(context.filesDir, "canvas_${track.mediaId}.json")
        if (file.exists()) {
          return@withContext Json.decodeFromString<CanvasArtwork>(file.readText())
        }
      } catch (_: Exception) {
        // Ignore corrupted cache file
      }

      val storefront =
        Locale.getDefault().country.lowercase(Locale.ROOT).takeIf { it.length == 2 } ?: "us"
      val requestedTitle = track.title
      val requestedArtist = track.artist
      val requestedAlbum = track.album

      val s = normalizeCanvasSongTitle(requestedTitle)
      val a = normalizeCanvasArtistName(requestedArtist)

      val fetched =
        linkedSetOf(
            s to a,
            requestedTitle to a,
            s to requestedArtist,
            requestedTitle to requestedArtist,
          )
          .filter { (song, artist) -> song.isNotBlank() && artist.isNotBlank() }
          .firstNotNullOfOrNull { (song, artist) ->
            if (requestedAlbum.isNotBlank()) {
              AppleMusicCanvasProvider.getByAlbumArtist(
                  album = requestedAlbum,
                  artist = artist,
                  storefront = storefront,
                )
                ?.takeIf { !it.preferredAnimationUrl.isNullOrBlank() }
                ?.let {
                  return@firstNotNullOfOrNull it
                }
            }

            Spotify.getCanvasForSong(title = song, artist = artist)?.let { spotifyUrl ->
              return@firstNotNullOfOrNull CanvasArtwork(
                name = song,
                artist = artist,
                animated = spotifyUrl,
              )
            }

            AppleMusicCanvasProvider.getBySongArtist(
                song = song,
                artist = artist,
                album = requestedAlbum,
                storefront = storefront,
              )
              ?.takeIf { !it.preferredAnimationUrl.isNullOrBlank() }
              ?: TidalCanvasProvider.getBySongArtist(
                  song = song,
                  artist = artist,
                  album = requestedAlbum,
                )
                ?.takeIf { !it.preferredAnimationUrl.isNullOrBlank() }
          }

      fetched?.let { artwork ->
        if (artwork.isYouTubeSnippet) return@let artwork
        val localArtists = splitAndNormalizeArtists(requestedArtist)
        val returnedArtists = splitAndNormalizeArtists(artwork.artist ?: "")
        val artistMatches =
          localArtists.isNotEmpty() &&
            returnedArtists.isNotEmpty() &&
            localArtists.any { local ->
              returnedArtists.any { it.equals(local, ignoreCase = true) }
            }
        if (artistMatches) artwork else null
      }
    }
}
