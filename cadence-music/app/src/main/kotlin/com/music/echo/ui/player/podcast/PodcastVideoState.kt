package echo.music.iad1tya.ui.player.podcast

import androidx.annotation.OptIn
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.music.innertube.models.SongItem
import echo.music.iad1tya.podcast.VideoTrackOption

enum class PodcastMediaMode {
  AUDIO,
  VIDEO,
}

data class PodcastChapterItem(
  val title: String,
  val startMs: Long,
  val durationMs: Long = 0L,
  val thumbnailUrl: String? = null,
)

data class PodcastTranscriptLine(
  val startMs: Long,
  val endMs: Long,
  val text: String,
  val speaker: String? = null,
)

/**
 * Shared state for the unified inline Audio/Video Podcast Player inside BottomSheetPlayer.
 * Keeps Audio <-> Video switching, subtitles, quality, larger mini-player video, and opt-in
 * fullscreen synchronized without route jumps or lost playback position.
 */
@Stable
class PodcastVideoUiState {
  var mode by mutableStateOf(PodcastMediaMode.AUDIO)
  var isManualFullscreen by mutableStateOf(false)

  var tracks by mutableStateOf<List<VideoTrackOption>>(emptyList())
  var selectedTrack by mutableStateOf<VideoTrackOption?>(null)
  var activeVideoHeight by mutableIntStateOf(0)
  var qualityPreference by mutableStateOf("Auto")
  var isResolvingTracks by mutableStateOf(false)
  var isFirstFrameReady by mutableStateOf(false)
  var resolveError by mutableStateOf<String?>(null)
  var isAudioOnlyRescue by mutableStateOf(false)
  var audioRescueCue by mutableStateOf<String?>(null)

  var subtitlesEnabled by mutableStateOf(false)
  var subtitleLanguageLabel by mutableStateOf("English (auto-generated)")
  var subtitleToastMessage by mutableStateOf<String?>(null)

  var largerVideoInMiniPlayer by mutableStateOf(false)
  var zoomFill by mutableStateOf(false)
  var playbackSpeed by mutableFloatStateOf(1f)
  private val episodeSpeeds = LinkedHashMap<String, Float>()
  private var episodeSpeedsLoaded = false

  private fun ensureEpisodeSpeedsLoaded() {
    if (episodeSpeedsLoaded) return
    episodeSpeedsLoaded = true
    runCatching {
      val sp =
        echo.music.iad1tya.utils.AppContextHolder.appContext
          .getSharedPreferences(SPEED_PREFS_NAME, android.content.Context.MODE_PRIVATE)
      val raw = sp.getString(EPISODE_SPEEDS_KEY, null) ?: return@runCatching
      val obj = org.json.JSONObject(raw)
      val keys = obj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val v = obj.optDouble(k, 1.0).toFloat()
        if (k.isNotBlank() && v in MIN_PLAYBACK_SPEED..MAX_PLAYBACK_SPEED) {
          episodeSpeeds[k] = snapSpeedToStep(v)
        }
      }
    }
  }

  private fun persistEpisodeSpeeds() {
    runCatching {
      while (episodeSpeeds.size > MAX_SAVED_EPISODE_SPEEDS) {
        val oldest = episodeSpeeds.keys.firstOrNull() ?: break
        episodeSpeeds.remove(oldest)
      }
      val obj = org.json.JSONObject()
      episodeSpeeds.forEach { (k, v) -> obj.put(k, v.toDouble()) }
      echo.music.iad1tya.utils.AppContextHolder.appContext
        .getSharedPreferences(SPEED_PREFS_NAME, android.content.Context.MODE_PRIVATE)
        .edit()
        .putString(EPISODE_SPEEDS_KEY, obj.toString())
        .apply()
    }
  }

  fun savedSpeedForEpisodeOrNull(episodeId: String): Float? {
    ensureEpisodeSpeedsLoaded()
    return episodeSpeeds[episodeId]
  }

  fun speedForEpisode(episodeId: String): Float {
    ensureEpisodeSpeedsLoaded()
    return episodeSpeeds[episodeId] ?: 1f
  }

  fun setSpeedForEpisode(episodeId: String, speed: Float) {
    val snapped = snapSpeedToStep(speed)
    ensureEpisodeSpeedsLoaded()
    episodeSpeeds.remove(episodeId)
    episodeSpeeds[episodeId] = snapped
    playbackSpeed = snapped
    persistEpisodeSpeeds()
  }

  var showSpeedSheet by mutableStateOf(false)
  var showVideoSettingsSheet by mutableStateOf(false)
  var showQualityPickerSheet by mutableStateOf(false)
  var showSubtitlePickerSheet by mutableStateOf(false)
  var showMoreOptionsSheet by mutableStateOf(false)
  var showChaptersSheet by mutableStateOf(false)
  var showFullTranscriptSheet by mutableStateOf(false)

  // Live auto-fetched enrichment data (Chapters, Read along, About, Related videos)
  var transcriptLines by mutableStateOf<List<PodcastTranscriptLine>>(emptyList())
  var chapters by mutableStateOf<List<PodcastChapterItem>>(emptyList())
  var episodeDescription by mutableStateOf<String?>(null)
  var episodeDateLabel by mutableStateOf<String?>(null)
  var showNameOverride by mutableStateOf<String?>(null)
  var showAvatarUrl by mutableStateOf<String?>(null)
  var showChannelId by mutableStateOf<String?>(null)
  var showChannelUrl by mutableStateOf<String?>(null)
  var creatorEpisodes by mutableStateOf<List<SongItem>>(emptyList())
  var relatedVideos by mutableStateOf<List<SongItem>>(emptyList())
  var isEnriching by mutableStateOf(false)

  /**
   * Preserves pre-seeded launch state (e.g. `mode = VIDEO` & verified `showChannelId` set by
   * `PodcastsScreen` / `PodcastChannelScreen` right before `playQueue(...)`) so the subsequent
   * `LaunchedEffect(mediaMetadata?.id)` does NOT wipe it back to AUDIO/null!
   */
  private var pendingSeedVideoId: String? = null

  fun seedForLaunch(
    videoId: String,
    mode: PodcastMediaMode = PodcastMediaMode.VIDEO,
    showName: String? = null,
    showChannelId: String? = null,
    showAvatarUrl: String? = null,
  ) {
    pendingSeedVideoId = videoId
    this.mode = mode
    this.isManualFullscreen = false
    if (!showName.isNullOrBlank()) this.showNameOverride = showName
    if (!showChannelId.isNullOrBlank()) this.showChannelId = showChannelId
    if (!showAvatarUrl.isNullOrBlank()) this.showAvatarUrl = showAvatarUrl
  }

  fun activeCaptionAt(positionMs: Long): String? {
    if (transcriptLines.isEmpty()) return null
    val idx = findActiveTranscriptIndex(transcriptLines, positionMs)
    val line = transcriptLines.getOrNull(idx) ?: return null
    return if (positionMs in (line.startMs - 250L)..(line.endMs + 900L)) line.text else null
  }

  /** Snaps aspect-cropped heights (e.g. 718 -> 720) to standard video resolution labels. */
  val activeQualityLabel: String?
    get() =
      when {
        activeVideoHeight > 0 -> "${normalizeResolutionLabel(activeVideoHeight)}p"
        selectedTrack != null -> selectedTrack?.label
        else -> null
      }

  val qualitySummary: String
    get() {
      val activeLabel = activeQualityLabel
      return when {
        qualityPreference == "Auto" && !activeLabel.isNullOrBlank() -> "Auto • $activeLabel"
        qualityPreference == "Auto" -> "Auto"
        else -> qualityPreference
      }
    }

  val subtitleSummary: String
    get() = if (subtitlesEnabled) subtitleLanguageLabel else "Off"

  fun toggleMode() {
    mode = if (mode == PodcastMediaMode.AUDIO) PodcastMediaMode.VIDEO else PodcastMediaMode.AUDIO
    if (mode == PodcastMediaMode.AUDIO) {
      isFirstFrameReady = false
      isManualFullscreen = false
    }
  }

  fun toggleSubtitles() {
    subtitlesEnabled = !subtitlesEnabled
    subtitleToastMessage =
      if (subtitlesEnabled) "Subtitles (auto-generated) on" else "Subtitles off"
  }

  fun selectQuality(label: String) {
    qualityPreference = label
    val hasDashAbr =
      tracks.any { echo.music.iad1tya.podcast.DashManifestBuilder.hasValidRanges(it) }
    // For DASH ABR streams, keep the active player/source intact and let TrackSelector
    // dynamically constrain resolution without tearing down the player or dropping buffer.
    if (!hasDashAbr) {
      selectedTrack =
        if (label == "Auto") {
          tracks.firstOrNull { it.height in 360..480 }
            ?: tracks.firstOrNull { it.height in 480..720 }
            ?: tracks.firstOrNull()
        } else {
          tracks.firstOrNull { it.label == label } ?: selectedTrack
        }
    }
    showQualityPickerSheet = false
  }

  fun resetForNewMedia(newVideoId: String? = null) {
    val preserveSeed =
      !newVideoId.isNullOrBlank() && pendingSeedVideoId == newVideoId
    if (preserveSeed) {
      pendingSeedVideoId = null
      zoomFill = false
      tracks = emptyList()
      selectedTrack = null
      activeVideoHeight = 0
      isResolvingTracks = false
      isFirstFrameReady = false
      resolveError = null
      isAudioOnlyRescue = false
      audioRescueCue = null
      transcriptLines = emptyList()
      chapters = emptyList()
      episodeDescription = null
      episodeDateLabel = null
      showChannelUrl = null
      creatorEpisodes = emptyList()
      relatedVideos = emptyList()
      isEnriching = false
      playbackSpeed = 1f
      PodcastVideoSession.releaseSharedPlayer(force = true)
      return
    }
    pendingSeedVideoId = null
    mode = PodcastMediaMode.AUDIO
    isManualFullscreen = false
    zoomFill = false
    tracks = emptyList()
    selectedTrack = null
    activeVideoHeight = 0
    isResolvingTracks = false
    isFirstFrameReady = false
    resolveError = null
    isAudioOnlyRescue = false
    audioRescueCue = null
    transcriptLines = emptyList()
    chapters = emptyList()
    episodeDescription = null
    episodeDateLabel = null
    showNameOverride = null
    showAvatarUrl = null
    showChannelId = null
    showChannelUrl = null
    creatorEpisodes = emptyList()
    relatedVideos = emptyList()
    isEnriching = false
    playbackSpeed = 1f
    PodcastVideoSession.releaseSharedPlayer(force = true)
  }
}

/**
 * Process-wide holder so both the expanded BottomSheetPlayer, inline portrait surface,
 * and fullscreen landscape overlay share the exact same [PodcastVideoUiState] AND the
 * exact same [ExoPlayer] instance — zero re-buffering, zero black flash, and zero
 * competing decoders during fullscreen transitions.
 */
@OptIn(UnstableApi::class)
object PodcastVideoSession {
  val state: PodcastVideoUiState = PodcastVideoUiState()

  internal var sharedPlayer: ExoPlayer? = null
  internal var sharedTrackSelector: DefaultTrackSelector? = null
  internal var sharedListener: Player.Listener? = null
  internal var attachedVideoId: String? = null
  internal var attachedTrackUrl: String? = null
  internal var activeOwners: Int = 0
  internal var onSyncAudioMute: ((Boolean) -> Unit)? = null
  internal var onSeekToLastPos: ((Long) -> Unit)? = null

  /**
   * Returns true if the current [sharedPlayer] can be reused without tearing down the decoder.
   */
  fun canReusePlayer(videoId: String, trackUrl: String, hasDashAbr: Boolean): Boolean {
    val player = sharedPlayer ?: return false
    if (player.playbackState == Player.STATE_IDLE && attachedVideoId != videoId) return false
    if (attachedVideoId != videoId) return false
    return hasDashAbr || attachedTrackUrl == trackUrl
  }

  fun releaseSharedPlayer(force: Boolean = false, seekAudioToLastPos: Boolean = !force) {
    if (!force && activeOwners > 0) return
    val p = sharedPlayer
    val lastPos = p?.currentPosition?.coerceAtLeast(0L) ?: 0L
    onSyncAudioMute?.invoke(false)
    // Never seek a NEW episode to the PREVIOUS episode's timestamp when force-releasing on media change.
    if (seekAudioToLastPos && lastPos > 0L) onSeekToLastPos?.invoke(lastPos)
    if (p != null) {
      sharedListener?.let { p.removeListener(it) }
      p.release()
    }
    sharedPlayer = null
    sharedTrackSelector = null
    sharedListener = null
    attachedVideoId = null
    attachedTrackUrl = null
    onSyncAudioMute = null
    onSeekToLastPos = null
    if (force) activeOwners = 0
    state.isFirstFrameReady = false
  }
}

fun findActiveChapterIndex(chapters: List<PodcastChapterItem>, positionMs: Long): Int {
  if (chapters.isEmpty()) return -1
  var match = 0
  for (i in chapters.indices) {
    if (chapters[i].startMs <= positionMs) match = i else break
  }
  return match
}

fun findActiveTranscriptIndex(lines: List<PodcastTranscriptLine>, positionMs: Long): Int {
  if (lines.isEmpty()) return -1
  var low = 0
  var high = lines.lastIndex
  var ans = 0
  while (low <= high) {
    val mid = (low + high) ushr 1
    val line = lines[mid]
    when {
      positionMs < line.startMs -> high = mid - 1
      positionMs <= line.endMs -> return mid
      else -> {
        ans = mid
        low = mid + 1
      }
    }
  }
  return ans
}

/** Snaps aspect-cropped video heights (e.g. 718 -> 720, 1076 -> 1080) to standard labels. */
fun normalizeResolutionLabel(height: Int): Int =
  when (height) {
    in 1..180 -> 144
    in 181..300 -> 240
    in 301..420 -> 360
    in 421..600 -> 480
    in 601..900 -> 720
    in 901..1260 -> 1080
    in 1261..1800 -> 1440
    else -> 2160
  }

const val MIN_PLAYBACK_SPEED = 0.5f
const val MAX_PLAYBACK_SPEED = 3.0f
const val PLAYBACK_SPEED_STEP = 0.05f
private const val SPEED_PREFS_NAME = "podcast_settings"
private const val EPISODE_SPEEDS_KEY = "episode_speeds_json"
private const val MAX_SAVED_EPISODE_SPEEDS = 200

/** Snaps any raw float speed into [0.5f, 3.0f] at exact 0.05f increments. */
fun snapSpeedToStep(raw: Float): Float {
  val clamped = raw.coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
  val steps = kotlin.math.round((clamped - MIN_PLAYBACK_SPEED) / PLAYBACK_SPEED_STEP).toInt()
  return (MIN_PLAYBACK_SPEED + steps * PLAYBACK_SPEED_STEP).coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
}

/** Crisp Spotify-style speed label (e.g. "1.0×", "0.5×", "1.25×", "1.5×", "2.05×", "3.0×"). */
fun formatPlaybackSpeed(speed: Float): String {
  val snapped = snapSpeedToStep(speed)
  val hundredths = kotlin.math.round(snapped * 100f).toInt()
  val whole = hundredths / 100
  val frac = hundredths % 100
  val num =
    when {
      frac == 0 -> "$whole.0"
      frac % 10 == 0 -> "$whole.${frac / 10}"
      else -> "$whole.${frac.toString().padStart(2, '0')}"
    }
  return "${num}×"
}

/** Compact pill/row speed label (e.g. "1×", "1.25×", "1.5×", "2×", "3×"). */
fun formatCompactPlaybackSpeed(speed: Float): String {
  val snapped = snapSpeedToStep(speed)
  val hundredths = kotlin.math.round(snapped * 100f).toInt()
  val whole = hundredths / 100
  val frac = hundredths % 100
  val num =
    when {
      frac == 0 -> "$whole"
      frac % 10 == 0 -> "$whole.${frac / 10}"
      else -> "$whole.${frac.toString().padStart(2, '0')}"
    }
  return "${num}×"
}
