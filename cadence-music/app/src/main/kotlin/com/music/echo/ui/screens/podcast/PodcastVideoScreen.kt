package echo.music.iad1tya.ui.screens.podcast

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.ui.player.podcast.PodcastChaptersSheet
import echo.music.iad1tya.ui.player.podcast.PodcastFullscreenVideoOverlay
import echo.music.iad1tya.ui.player.podcast.PodcastMediaMode
import echo.music.iad1tya.ui.player.podcast.PodcastQualityPickerSheet
import echo.music.iad1tya.ui.player.podcast.PodcastVideoSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Unified Podcast Video Screen — directly hosts Cadence Podcast's ported
 * [PodcastFullscreenVideoOverlay] (replaces legacy Echo Music sideways fullscreen video UI).
 */
@Composable
fun PodcastVideoScreen(navController: NavController) {
  val context = LocalContext.current
  val localShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()

  val meta = mediaMetadata
  if (meta == null) {
    LaunchedEffect(Unit) { navController.popBackStack() }
    return
  }

  val videoState = remember { PodcastVideoSession.state }
  LaunchedEffect(meta.id) {
    videoState.mode = PodcastMediaMode.VIDEO
  }
  var positionMs by remember(meta.id) { mutableLongStateOf(playerConnection.player.currentPosition.coerceAtLeast(0L)) }
  val videoDb = echo.music.iad1tya.LocalDatabase.current
  val videoScope = rememberCoroutineScope()
  val savedEpisodeIds by
    remember(context) {
      echo.music.iad1tya.utils.SavedEpisodesStore.observeIdsStatic(context)
    }.collectAsStateWithLifecycle(initialValue = emptySet())
  val isSaved = meta.id in savedEpisodeIds

  LaunchedEffect(isPlaying, meta.id) {
    while (true) {
      positionMs = playerConnection.player.currentPosition.coerceAtLeast(0L)
      delay(if (isPlaying) 250L else 800L)
    }
  }

  PodcastFullscreenVideoOverlay(
    videoId = meta.id,
    title = meta.title,
    showName = meta.artists.joinToString { it.name }.ifBlank { "Podcast" },
    thumbnailUrl = meta.thumbnailUrl,
    isPlaying = isPlaying,
    isSaved = isSaved,
    currentPositionMs = positionMs,
    durationMs = maxOf(playerConnection.displayDuration, meta.duration * 1000L, 1L),
    chapters = videoState.chapters,
    videoState = videoState,
    onTogglePlayPause = { playerConnection.togglePlayPause() },
    onSeekBy = { delta ->
      val target = (playerConnection.player.currentPosition + delta).coerceAtLeast(0L)
      playerConnection.player.seekTo(target)
      positionMs = target
    },
    onSeekTo = { targetMs ->
      val safe = targetMs.coerceAtLeast(0L)
      playerConnection.player.seekTo(safe)
      positionMs = safe
    },
    onSyncAudioMute = {
      // Single-Audio Lock: MusicService is ALWAYS the sole audible audio player.
      playerConnection.player.volume = 1f
    },
    onShare = {
      val target =
        echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
          id = meta.id,
          title = meta.title,
          subtitle = meta.artists.joinToString { it.name }.ifBlank { "Podcast" },
          thumbnailUrl = meta.thumbnailUrl,
          positionMs = positionMs,
          quoteSnippet = videoState.activeCaptionAt(positionMs).orEmpty(),
          durationMs = maxOf(playerConnection.displayDuration, meta.duration * 1000L, 1L),
        )
      if (localShareSheet != null) {
        localShareSheet(target)
      } else {
        val sendIntent =
          Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, target.baseUrl)
          }
        context.startActivity(Intent.createChooser(sendIntent, null))
      }
    },
    onToggleSave = {
      val willSave = !isSaved
      videoScope.launch(kotlinx.coroutines.Dispatchers.IO) {
        echo.music.iad1tya.utils.SavedEpisodesStore.setSavedInRoomAndPrefs(
          context = context,
          database = videoDb,
          metadata = meta,
          saved = willSave,
        )
      }
    },
    onExitFullscreen = { navController.popBackStack() },
    onSwitchToAudio = {
      videoState.mode = PodcastMediaMode.AUDIO
      navController.popBackStack()
    },
  )

  if (videoState.showQualityPickerSheet) {
    PodcastQualityPickerSheet(
      state = videoState,
      onDismiss = { videoState.showQualityPickerSheet = false },
    )
  }

  if (videoState.showChaptersSheet && videoState.chapters.isNotEmpty()) {
    PodcastChaptersSheet(
      chapters = videoState.chapters,
      currentPositionMs = positionMs,
      onSeekTo = { targetMs ->
        playerConnection.player.seekTo(targetMs)
        positionMs = targetMs
      },
      onDismiss = { videoState.showChaptersSheet = false },
    )
  }
}
