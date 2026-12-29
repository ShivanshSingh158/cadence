package echo.music.iad1tya.ui.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.SavedEpisodesStore

/**
 * Shared saved-state check used by Main Player, MiniPlayer, Tablet Dock, Side Panel & menus:
 * - Podcast episodes: true when saved in the active account's [SavedEpisodesStore] partition
 *   (SSOT — never leaks Account A's episodes from Room into Account B!).
 * - Music tracks: callers check `song.liked`.
 */
@Composable
fun rememberIsEpisodeSavedInYourEpisodes(
  episodeId: String,
  isEpisode: Boolean,
): Boolean {
  val context = LocalContext.current
  if (!isEpisode || episodeId.isBlank()) return false
  val prefIds by
    remember(context) { SavedEpisodesStore.observeIdsStatic(context) }
      .collectAsStateWithLifecycle(initialValue = emptySet())
  return episodeId in prefIds
}

/**
 * Single canonical "Saved in" sheet shared across Main Player, MiniPlayer, Menus, Search, and Queue.
 * Delegates straight to unified [SaveToCollectionSheet] with strict entity mode isolation:
 * - Podcast episodes -> [SaveCollectionMode.PODCAST_EPISODE] (`Your Episodes`, NEVER `Liked Songs`!)
 * - Music tracks -> [SaveCollectionMode.SONG] (`Liked Songs` + editable Local/YT/Spotify playlists!)
 */
@Composable
fun SavedInCurrentMediaSheet(
  isVisible: Boolean,
  mediaMetadata: MediaMetadata?,
  durationMs: Long,
  launchedFromPodcast: Boolean = false,
  onDismiss: () -> Unit,
) {
  if (!isVisible) return
  val effectiveDurationMs =
    when {
      durationMs > 0L -> durationMs
      (mediaMetadata?.duration ?: 0) > 0 -> (mediaMetadata?.duration ?: 0) * 1000L
      else -> 0L
    }
  val isEpisode =
    remember(
      mediaMetadata?.id,
      mediaMetadata?.title,
      mediaMetadata?.duration,
      mediaMetadata?.musicVideoType,
      effectiveDurationMs,
      launchedFromPodcast,
    ) {
      mediaMetadata != null &&
        PodcastProgress.isPodcastPlayback(
          metadata = mediaMetadata,
          durationMs = effectiveDurationMs,
          launchedFromPodcast = launchedFromPodcast,
        )
    }

  SaveToCollectionSheet(
    isVisible = true,
    mode = if (isEpisode) SaveCollectionMode.PODCAST_EPISODE else SaveCollectionMode.SONG,
    targetIds = mediaMetadata?.id?.let(::listOf).orEmpty(),
    targetMetadatas = mediaMetadata?.let(::listOf).orEmpty(),
    headerTitle = mediaMetadata?.title,
    headerSubtitle = mediaMetadata?.artists?.joinToString(", ") { it.name },
    headerThumbnailUrl = mediaMetadata?.thumbnailUrl,
    onDismiss = onDismiss,
  )
}
