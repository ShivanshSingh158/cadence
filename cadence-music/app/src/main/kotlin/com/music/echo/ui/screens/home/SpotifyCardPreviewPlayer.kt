package echo.music.iad1tya.ui.screens.home

import android.content.Context
import android.net.ConnectivityManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.musicflow.BestPartResolver
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.spotify.SpotifyMapper
import echo.music.iad1tya.spotify.SpotifySessionManager
import android.util.LruCache
import echo.music.iad1tya.utils.YTPlayerUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Lightweight single shared ExoPlayer controller for Spotify-style inline Home Featured Card
 * playlist previews:
 * - Fetches top 3 tracks from the tapped Spotify playlist (cached in memory).
 * - Resolves each track's audio stream lazily and jumps straight to its **Best Part** hook
 *   (`BestPartResolver.resolveWindow`, ~32% of track duration, 28s loop).
 * - Auto-cycles cleanly across up to 3 tracks with smooth volume fade-in/fade-out and exposes
 *   the active `"Artist - Song"` label for the pill marquee + animated equalizer bars.
 * - Pauses Cadence's main player while active and restores it on stop/scroll/dispose.
 */
@OptIn(UnstableApi::class)
class SpotifyCardPreviewPlayer(
  private val context: Context,
  private val onRequestPauseMainPlayer: () -> Unit,
  private val onRequestResumeMainPlayer: () -> Unit,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val connectivityManager =
    context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

  private var exoPlayer: ExoPlayer? = null
  private var previewJob: Job? = null
  private val playlistTracksCache = LruCache<String, List<PreviewTrack>>(32)

  private val _activePlaylistId = MutableStateFlow<String?>(null)
  val activePlaylistId: StateFlow<String?> = _activePlaylistId.asStateFlow()

  private val _currentTrackLabel = MutableStateFlow<String?>(null)
  val currentTrackLabel: StateFlow<String?> = _currentTrackLabel.asStateFlow()

  private val _isBuffering = MutableStateFlow(false)
  val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private data class PreviewTrack(
    val label: String,
    val videoId: String,
    val durationMs: Long,
  )

  private fun ensurePlayer(): ExoPlayer {
    exoPlayer?.let { return it }
    return ExoPlayer.Builder(context.applicationContext)
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(C.USAGE_MEDIA)
          .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
          .build(),
        false,
      )
      .build()
      .also { player ->
        player.addListener(
          object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
              _isBuffering.value = playbackState == Player.STATE_BUFFERING
              _isPlaying.value = playbackState == Player.STATE_READY && player.playWhenReady
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
              _isPlaying.value = isPlaying
            }
          },
        )
        exoPlayer = player
      }
  }

  fun togglePreview(playlistId: String) {
    if (playlistId.isBlank()) return
    if (_activePlaylistId.value == playlistId) {
      stop(resumeMain = true)
      return
    }
    startPreview(playlistId)
  }

  private fun startPreview(playlistId: String) {
    val wasAlreadyPreviewing = _activePlaylistId.value != null
    previewJob?.cancel()
    _activePlaylistId.value = playlistId
    _currentTrackLabel.value = null
    _isBuffering.value = true
    _isPlaying.value = false
    if (!wasAlreadyPreviewing) {
      onRequestPauseMainPlayer()
    }

    previewJob =
      scope.launch {
        try {
          val tracks = resolveTopPreviewTracks(playlistId)
          if (tracks.isEmpty() || !isActive || _activePlaylistId.value != playlistId) {
            if (_activePlaylistId.value == playlistId) stop(resumeMain = true)
            return@launch
          }
          val player = ensurePlayer()
          var idx = 0
          while (isActive && _activePlaylistId.value == playlistId) {
            val track = tracks[idx % tracks.size]
            _currentTrackLabel.value = track.label
            _isBuffering.value = true

            val streamData =
              withContext(Dispatchers.IO) {
                runCatching {
                  YTPlayerUtils.playerResponseForPlayback(
                    videoId = track.videoId,
                    audioQuality = AudioQuality.LOW,
                    connectivityManager = connectivityManager,
                  ).getOrNull()
                }.getOrNull()
              }
            if (!isActive || _activePlaylistId.value != playlistId) break
            if (streamData == null || streamData.streamUrl.isBlank()) {
              idx++
              if (idx >= tracks.size * 2) {
                stop(resumeMain = true)
                break
              }
              continue
            }

            val totalMs =
              streamData.format.approxDurationMs
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
                ?: track.durationMs
            val window = BestPartResolver.resolveWindow(totalMs)
            val startMs = window?.first ?: 0L
            val playDurationMs = window?.let { (it.last - it.first).coerceIn(12_000L, 28_000L) } ?: 24_000L

            player.volume = 0f
            player.setMediaItem(MediaItem.fromUri(streamData.streamUrl))
            player.prepare()
            if (startMs > 0L) player.seekTo(startMs)
            player.playWhenReady = true

            // Gentle fade-in over ~450ms
            for (step in 1..6) {
              if (!isActive || _activePlaylistId.value != playlistId) break
              player.volume = step / 6f
              delay(75L)
            }

            delay((playDurationMs - 900L).coerceAtLeast(6_000L))

            // Gentle fade-out over ~400ms before advancing to next track's best part
            for (step in 5 downTo 0) {
              if (!isActive || _activePlaylistId.value != playlistId) break
              player.volume = step / 6f
              delay(65L)
            }
            idx++
          }
        } catch (ce: kotlinx.coroutines.CancellationException) {
          throw ce
        } catch (e: Exception) {
          Timber.tag(TAG).w("Inline preview failed for $playlistId: ${e.message}")
          if (_activePlaylistId.value == playlistId) stop(resumeMain = true)
        }
      }
  }

  private suspend fun resolveTopPreviewTracks(playlistId: String): List<PreviewTrack> =
    withContext(Dispatchers.IO) {
      playlistTracksCache.get(playlistId)?.takeIf { it.isNotEmpty() }?.let { return@withContext it }
      SpotifySessionManager.getValidAccessToken(context)
      val spotifyTracks =
        runCatching { Spotify.playlistTracks(playlistId = playlistId, limit = 8, offset = 0).getOrNull()?.items.orEmpty() }
          .getOrDefault(emptyList())
          .mapNotNull { it.track }
          .filter { it.name.isNotBlank() }
          .take(4)

      val resolved =
        spotifyTracks.mapNotNull { tr ->
          val artistName = tr.artists.joinToString(", ") { it.name }.trim()
          val query = SpotifyMapper.buildSearchQuery(tr).ifBlank { "$artistName ${tr.name}".trim() }
          val ytSong =
            runCatching {
              YouTube.search(query, YouTube.SearchFilter.FILTER_SONG, setLogin = false)
                .getOrNull()
                ?.items
                ?.filterIsInstance<SongItem>()
                ?.firstOrNull()
            }.getOrNull() ?: return@mapNotNull null
          val label =
            if (artistName.isNotBlank()) "$artistName - ${tr.name}"
            else tr.name
          PreviewTrack(
            label = label,
            videoId = ytSong.id,
            durationMs = (ytSong.duration?.toLong() ?: (tr.durationMs / 1000L)) * 1000L,
          )
        }.take(3)

      if (resolved.isNotEmpty()) {
        playlistTracksCache.put(playlistId, resolved)
      }
      resolved
    }

  fun stop(resumeMain: Boolean = true) {
    val wasActive = _activePlaylistId.value != null
    previewJob?.cancel()
    previewJob = null
    _activePlaylistId.value = null
    _currentTrackLabel.value = null
    _isBuffering.value = false
    _isPlaying.value = false
    exoPlayer?.run {
      playWhenReady = false
      stop()
      clearMediaItems()
    }
    if (wasActive && resumeMain) {
      onRequestResumeMainPlayer()
    }
  }

  fun release() {
    stop(resumeMain = false)
    exoPlayer?.release()
    exoPlayer = null
    playlistTracksCache.evictAll()
    scope.cancel()
  }

  companion object {
    private const val TAG = "SpotifyCardPreview"
  }
}
