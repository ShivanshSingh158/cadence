package echo.music.iad1tya.save

import echo.music.iad1tya.data.sources.radio.isLiveRadioId
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.utils.PodcastProgress

/**
 * Single entity-type contract for every `+`, checkmark, heart, follow, bookmark, and
 * `Save to...` action across `cadence-music`.
 *
 * **Hard Isolation Guarantee:**
 * [PodcastEpisode] can NEVER route into `song.liked` (`Liked Songs`).
 * [Song] can NEVER route into `SavedEpisodesStore` (`Your Episodes`).
 */
sealed interface SaveTarget {
  val key: String

  data class Song(
    val id: String,
    val metadata: MediaMetadata? = null,
    val title: String? = metadata?.title,
    val primaryArtist: String? = metadata?.artists?.firstOrNull()?.name,
    val spotifyTrackId: String? = null,
  ) : SaveTarget {
    override val key: String get() = "song:$id"
  }

  data class PodcastEpisode(
    val id: String,
    val metadata: MediaMetadata? = null,
    val showTitle: String? = metadata?.artists?.firstOrNull()?.name,
    val showBrowseId: String? = metadata?.artists?.firstOrNull()?.id,
    val durationMs: Long = metadata?.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L,
  ) : SaveTarget {
    override val key: String get() = "episode:$id"
  }

  data class PodcastShow(
    val rawId: String,
    val title: String? = null,
    val thumbnailUrl: String? = null,
    val linkedChannelId: String? = null,
  ) : SaveTarget {
    override val key: String get() = "show:$rawId"
  }

  data class Playlist(
    val id: String,
    val browseId: String? = null,
    val name: String? = null,
    val thumbnailUrl: String? = null,
    val isSpotify: Boolean = false,
    val isLocal: Boolean = false,
    val isPodcast: Boolean = false,
    val remoteSongCount: Int? = null,
  ) : SaveTarget {
    override val key: String get() = "playlist:$id"
  }

  data class Album(
    val id: String,
    val playlistId: String? = null,
    val title: String? = null,
    val thumbnailUrl: String? = null,
    val isSpotify: Boolean = false,
    val isLocal: Boolean = false,
  ) : SaveTarget {
    override val key: String get() = "album:$id"
  }

  data class Artist(
    val id: String,
    val channelId: String? = null,
    val name: String? = null,
    val thumbnailUrl: String? = null,
    val isSpotify: Boolean = false,
    val isLocal: Boolean = false,
  ) : SaveTarget {
    override val key: String get() = "artist:$id"
  }

  data class RadioStation(
    val mediaId: String,
  ) : SaveTarget {
    override val key: String get() = "radio:$mediaId"
  }
}

/** Honest outcome returned by every [CadenceSaveCoordinator] mutation. */
sealed interface SaveResult {
  data class Synced(val saved: Boolean, val targetLabel: String) : SaveResult

  data class SavedLocallyQueued(
    val saved: Boolean,
    val targetLabel: String,
    val queuedCount: Int = 1,
    val reason: String? = null,
  ) : SaveResult

  data class SavedDeviceOnly(
    val saved: Boolean,
    val targetLabel: String,
    val reason: String? = null,
  ) : SaveResult

  data class FailedRolledBack(
    val saved: Boolean,
    val reason: String,
  ) : SaveResult

  val isSuccess: Boolean
    get() = this !is FailedRolledBack

  fun snackbarMessage(isOffline: Boolean = false): String =
    when (this) {
      is Synced ->
        if (saved) "Added to $targetLabel" else "Removed from $targetLabel"
      is SavedLocallyQueued -> {
        val suffix = if (isOffline || !reason.isNullOrBlank()) " · Will sync online" else " · Queued to sync"
        if (saved) "Added to $targetLabel$suffix" else "Removed from $targetLabel$suffix"
      }
      is SavedDeviceOnly ->
        if (saved) "Saved on this device" else "Removed from this device"
      is FailedRolledBack ->
        reason.ifBlank { "Couldn't save — try again" }
    }
}

/**
 * Shared 0ms optimistic overlay snapshot emitted by [CadenceSaveCoordinator].
 * Any surface combines its Room/Store truth with `optimisticState[target.key]` so every
 * `+` ↔ green `CircleShape` checkmark flips in `< 16ms` across the entire app simultaneously.
 */
data class SaveOverlaySnapshot(
  val optimisticSaved: Map<String, Boolean> = emptyMap(),
  val inFlightKeys: Set<String> = emptySet(),
  val pendingRemoteCount: Int = 0,
  val failedRemoteCount: Int = 0,
) {
  fun resolve(key: String, backedSaved: Boolean): Boolean =
    optimisticSaved[key] ?: backedSaved
}

/**
 * Canonical Spotify-exact tap action returned for `+` / green-checkmark buttons:
 * - Unsaved: [InstantSave] (1-tap saves immediately + `"Change"` snackbar)
 * - Already saved (green checked): [OpenSheet] (never accidentally unlikes on 2nd tap!)
 * - Long-press: always [OpenSheet]
 */
sealed interface PrimarySaveTapAction {
  data class InstantSave(val target: SaveTarget) : PrimarySaveTapAction
  data class OpenSheet(val target: SaveTarget) : PrimarySaveTapAction
}

/**
 * Single shared media classifier used by `Player`, `MiniPlayer`, `PlayerMenu`,
 * `NowPlayingSidePanel`, `TabletFloatingBottomDock`, `DynamicIsland`, and `MusicService`.
 */
fun classifyMediaTarget(
  metadata: MediaMetadata?,
  durationMs: Long,
  isPodcastQueueContext: Boolean = false,
  restoredPodcastSnapshotMatches: Boolean = false,
  spotifyTrackId: String? = null,
): SaveTarget? {
  val meta = metadata ?: return null
  if (meta.id.isBlank()) return null
  if (meta.id.isLiveRadioId()) {
    return SaveTarget.RadioStation(meta.id)
  }
  val effectiveDurationMs =
    when {
      durationMs > 0L -> durationMs
      meta.duration > 0 -> meta.duration * 1000L
      else -> 0L
    }
  val isEpisode =
    PodcastProgress.isPodcastPlayback(
      metadata = meta,
      durationMs = effectiveDurationMs,
      launchedFromPodcast = isPodcastQueueContext || restoredPodcastSnapshotMatches,
    )
  return if (isEpisode) {
    SaveTarget.PodcastEpisode(
      id = meta.id,
      metadata = meta,
      showTitle = meta.artists.firstOrNull()?.name,
      showBrowseId = meta.artists.firstOrNull()?.id,
      durationMs = effectiveDurationMs,
    )
  } else {
    SaveTarget.Song(
      id = meta.id,
      metadata = meta,
      title = meta.title,
      primaryArtist = meta.artists.firstOrNull()?.name,
      spotifyTrackId = spotifyTrackId,
    )
  }
}

/** Pure decision helper for the locked Spotify-exact `+` tap contract (A1). */
fun resolvePrimarySaveTap(
  target: SaveTarget,
  currentlySaved: Boolean,
  isLongPress: Boolean = false,
): PrimarySaveTapAction {
  if (isLongPress) return PrimarySaveTapAction.OpenSheet(target)
  return if (currentlySaved) {
    PrimarySaveTapAction.OpenSheet(target)
  } else {
    PrimarySaveTapAction.InstantSave(target)
  }
}
