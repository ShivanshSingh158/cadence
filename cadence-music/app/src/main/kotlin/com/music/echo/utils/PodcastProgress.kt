package echo.music.iad1tya.utils

import android.content.Context
import androidx.core.content.edit
import com.music.innertube.YouTube
import com.music.innertube.models.PODCAST_BROWSE_PREFIX
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import com.music.innertube.pages.HomePage
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.models.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** How far an episode was listened, plus what is needed to show it without loading it again. */
data class EpisodeProgress(
  val id: String,
  val positionMs: Long,
  val durationMs: Long,
  val finished: Boolean,
  val updatedAt: Long,
  val title: String,
  val show: String?,
  val showBrowseId: String?,
  val thumbnailUrl: String?,
  /** Removed by the user from Continue listening; playing it again brings it back. */
  val dismissed: Boolean = false,
) {
  /** Played fraction in 0..1, or null when the duration is unknown. */
  val fraction: Float?
    get() =
      when {
        finished -> 1f
        durationMs > 0 -> (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
        else -> null
      }

  val remainingMs: Long?
    get() = if (durationMs > 0) (durationMs - positionMs).coerceAtLeast(0) else null

  val isInProgress: Boolean
    get() = !finished && positionMs > 0

  fun asPlayed() = copy(positionMs = 0L, finished = true)

  /** Mislabelled music saved by older builds: short, and not linked to a show or UC channel. */
  val isMislabelled: Boolean
    get() =
      durationMs in 1 until 6 * 60_000L &&
        showBrowseId?.startsWith(PODCAST_BROWSE_PREFIX) != true &&
        showBrowseId?.startsWith("UC") != true

  val needsMetadata: Boolean
    get() =
      title.isBlank() ||
        title == id ||
        title.equals("Saved episode", ignoreCase = true) ||
        thumbnailUrl.isNullOrBlank()
}

/**
 * Listening progress of podcast episodes: where each one was left (to resume it and draw its
 * progress bar) and which ones were played to the end.
 */
object PodcastProgress {
  private const val PREFS_NAME = "podcast_progress"
  /** Positions this early are not worth resuming. */
  private const val MIN_POSITION_MS = 30_000L
  /** Closer than 5% of its length to the end (1 to 3 minutes) counts as played. */
  private const val END_MARGIN_MIN_MS = 60_000L
  private const val END_MARGIN_MAX_MS = 180_000L

  internal fun isNearEnd(positionMs: Long, durationMs: Long): Boolean =
    durationMs > 0 &&
      durationMs - positionMs < (durationMs / 20).coerceIn(END_MARGIN_MIN_MS, END_MARGIN_MAX_MS)

  private const val MAX_ENTRIES = 500
  /** Shorter items count as episodes only when they link to their show. */
  internal const val MIN_UNLINKED_EPISODE_MS = 10 * 60_000L
  /** YouTube's percentage from which an episode counts as played. */
  const val REMOTE_PLAYED_PERCENT = 95
  /** YouTube's percentage is coarse: only a clear lead over this device's position counts. */
  private const val REMOTE_AHEAD_MARGIN_MS = 60_000L

  private val prefs by lazy {
    AppContextHolder.appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  }

  private val _entries by lazy {
    val stored = prefs.all.mapNotNull { (id, value) -> (value as? String)?.let { parse(id, it) } }
    val (mislabelled, episodes) = stored.partition { it.isMislabelled }
    if (mislabelled.isNotEmpty()) prefs.edit { mislabelled.forEach { remove(it.id) } }
    // Left near the end by an older build, which counted a smaller margin as played.
    MutableStateFlow(
      episodes
        .map {
          if (it.isInProgress && isNearEnd(it.positionMs, it.durationMs)) it.asPlayed() else it
        }
        .associateBy { it.id },
    )
  }

  val entries: StateFlow<Map<String, EpisodeProgress>>
    get() = _entries.asStateFlow()

  fun get(id: String): EpisodeProgress? = _entries.value[id]

  /** Episodes started but not finished, most recently listened first. */
  fun inProgress(entries: Map<String, EpisodeProgress> = _entries.value): List<EpisodeProgress> =
    entries.values.filter { it.isInProgress && !it.dismissed }.sortedByDescending { it.updatedAt }

  /**
   * Whether [metadata] is a podcast episode. YouTube also labels some music uploads as episodes, so
   * the label alone is not enough: the item must link to its show or be episode-length.
   */
  fun isEpisode(metadata: MediaMetadata, durationMs: Long): Boolean =
    metadata.musicVideoType == MUSIC_VIDEO_TYPE_PODCAST_EPISODE &&
      (metadata.artists.any { it.id?.startsWith(PODCAST_BROWSE_PREFIX) == true } ||
        durationMs >= MIN_UNLINKED_EPISODE_MS)

  internal const val MIN_SPOKEN_FALLBACK_MS = 15 * 60_000L
  /** Long-form non-music uploads (>= 30 min) are reliably podcast/talk episodes (e.g. "Vedika Pinto On Musafir Cafe", 2:23:06). */
  internal const val MIN_LONG_FORM_EPISODE_MS = 30 * 60_000L

  private val MUSIC_TITLE_OR_ARTIST_RE =
    Regex(
      """\b(qawwali|qawali|ghazal|gazal|classical|raga|bhajan|naat|kalam|hamd|ost|soundtrack|jukebox|lyrical|official\s+audio|official\s+video|music\s+video|full\s+song|full\s+album|coke\s+studio|unplugged|live\s+performance|album|remix|mashup|cover|medley|symphony|concert|dj\s+set|boiler\s+room|lo-?fi|study\s+beats|sleep\s+music|meditation\s+music|ambient\s+music|instrumental|non-?stop\s+(songs|hits|mix)|playlist|hits\s+of|best\s+of|retro\s+hits)\b""",
      RegexOption.IGNORE_CASE,
    )

  private val SPOKEN_WORD_RE =
    Regex(
      """\b(podcast|episode|interview|conversation|talk\s+show|audiobook|lecture|keynote|debates|wtf\s+is|figuring\s+out|trs|q\s*&\s*a|ep\.?|ft\.?|feat\.?|with|on|vs\.?|explains?|unfiltered|decoded)\b""",
      RegexOption.IGNORE_CASE,
    )

  /**
   * Single shared classifier used across Player, PlayerMenu, MiniPlayer, MusicService, Thumbnail,
   * AmbientCanvasBackground, and Library Downloads.
   *
   * - Never misclassifies music uploads (Qawwali, Jukebox, DJ set, Concert, Lo-fi, `- Topic`,
   *   Official Music Video, Full Song) even if queued inside a podcast session.
   * - Always opens the Podcast player for non-music videos launched from the Podcasts tab
   *   ([launchedFromPodcast]), stamped with [MUSIC_VIDEO_TYPE_PODCAST_EPISODE], or from a
   *   followed `UC...` / `MPSP...` creator — regardless of duration (e.g. `4:28` news explainers).
   * - Recognizes long-form spoken-word video episodes >= 30 min even without the word "Podcast"
   *   (fixes `"Vedika Pinto On Musafir Cafe"`, `2:23:06`, opening as `Playing Song`).
   */
  fun isPodcastPlayback(
    metadata: MediaMetadata,
    durationMs: Long,
    savedProgress: EpisodeProgress? = get(metadata.id),
    launchedFromPodcast: Boolean = false,
  ): Boolean {
    val isTopicMusic = metadata.artists.any { it.name.trim().endsWith("- Topic", ignoreCase = true) }
    val hasShowLink = metadata.artists.any { it.id?.startsWith(PODCAST_BROWSE_PREFIX) == true }
    val hasUcArtistId =
      metadata.artists.any { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it.id) }
    val cachedVerified = echo.music.iad1tya.podcast.VerifiedChannelResolver.getCached(metadata.id)
    val followedKeys = echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.value
    val linkMap = echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.value
    val isFromFollowedPodcast =
      (cachedVerified != null &&
        echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(
          followedKeys,
          linkMap,
          cachedVerified.channelId,
        )) ||
        metadata.artists.any {
          echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(
            followedKeys,
            linkMap,
            it.id,
          )
        }

    val combinedText =
      buildString {
        append(metadata.title)
        append(' ')
        metadata.artists.forEach { append(it.name).append(' ') }
      }
    val looksLikeMusic = isTopicMusic || MUSIC_TITLE_OR_ARTIST_RE.containsMatchIn(combinedText)

    // Strong explicit podcast signals always win (unless clearly flagged as music without a show link).
    if (hasShowLink) return true
    if (launchedFromPodcast && !looksLikeMusic) return true
    if (metadata.musicVideoType == MUSIC_VIDEO_TYPE_PODCAST_EPISODE && !looksLikeMusic) {
      return true
    }
    if (savedProgress != null && savedProgress.showBrowseId?.startsWith(PODCAST_BROWSE_PREFIX) == true) {
      return true
    }
    if (savedProgress != null && !looksLikeMusic && !savedProgress.isMislabelled && durationMs >= MIN_UNLINKED_EPISODE_MS) {
      return true
    }
    if (isFromFollowedPodcast && !looksLikeMusic) {
      return true
    }
    if (looksLikeMusic) return false

    // Long-form non-music uploads (>= 30 min, or >= 15 min with spoken-word cue or UC channel ID)
    // reliably represent video podcasts / interviews / conversations.
    if (durationMs >= MIN_LONG_FORM_EPISODE_MS) return true
    if (durationMs >= MIN_SPOKEN_FALLBACK_MS && (SPOKEN_WORD_RE.containsMatchIn(metadata.title) || hasUcArtistId)) {
      return true
    }
    return false
  }

  /** Takes an episode out of Continue listening; its progress stays. */
  fun dismiss(id: String) {
    val existing = get(id) ?: return
    save(existing.copy(dismissed = true))
  }

  /** Called when an episode starts playing again. */
  fun restore(id: String) {
    val existing = get(id) ?: return
    if (existing.dismissed) save(existing.copy(dismissed = false))
  }

  const val SKIP_BACK_MS = 15_000L
  const val SKIP_FORWARD_MS = 15_000L
  private val SPEEDS = listOf(1f, 1.25f, 1.5f, 1.75f, 2f, 0.75f)
  private const val SPEED_KEY = "speed"

  private val settings by lazy {
    AppContextHolder.appContext.getSharedPreferences("podcast_settings", Context.MODE_PRIVATE)
  }

  private val _speed by lazy { MutableStateFlow(settings.getFloat(SPEED_KEY, 1f)) }

  /** The speed of every podcast episode, kept apart from the one used for music. */
  val speed: StateFlow<Float>
    get() = _speed.asStateFlow()

  /** Moves to the next speed, wrapping around. */
  fun cycleSpeed() {
    val next = SPEEDS[(SPEEDS.indexOf(_speed.value) + 1) % SPEEDS.size]
    _speed.value = next
    settings.edit { putFloat(SPEED_KEY, next) }
  }

  fun speedLabel(speed: Float): String =
    (if (speed % 1f == 0f) speed.toInt().toString() else speed.toString().trimEnd('0')) + "x"

  /**
   * Takes in what YouTube reports for the account, so episodes listened elsewhere resume from there
   * here too. The furthest position wins. Entries from YouTube sort behind what was listened on
   * this device, as their time is unknown.
   */
  fun mergeRemote(episode: SongItem): Boolean {
    val percent = episode.playedPercent?.takeIf { it > 0 } ?: return false
    val finished = percent >= REMOTE_PLAYED_PERCENT
    val durationMs =
      episode.duration?.times(1000L)?.takeIf { it > 0 } ?: if (finished) 0L else return false
    val positionMs = if (finished) 0L else durationMs * percent / 100
    val existing = get(episode.id)
    when {
      existing == null ->
        save(
          EpisodeProgress(
            id = episode.id,
            positionMs = positionMs,
            durationMs = durationMs,
            finished = finished,
            updatedAt = 0L,
            title = episode.title,
            show = episode.artists.firstOrNull()?.name,
            showBrowseId = episode.artists.firstOrNull()?.id,
            thumbnailUrl = episode.thumbnail,
          ),
        )
      existing.finished ->
        if (existing.needsMetadata && episode.title.isNotBlank()) {
          save(
            existing.copy(
              title = episode.title,
              show = episode.artists.firstOrNull()?.name ?: existing.show,
              showBrowseId = episode.artists.firstOrNull()?.id ?: existing.showBrowseId,
              thumbnailUrl = episode.thumbnail.takeIf { it.isNotBlank() } ?: existing.thumbnailUrl,
            ),
          )
        }
      finished || positionMs > existing.positionMs + REMOTE_AHEAD_MARGIN_MS ->
        save(
          existing.copy(
            positionMs = positionMs,
            finished = finished,
            title =
              if (existing.needsMetadata && episode.title.isNotBlank()) episode.title
              else existing.title,
            show = episode.artists.firstOrNull()?.name ?: existing.show,
            showBrowseId = episode.artists.firstOrNull()?.id ?: existing.showBrowseId,
            thumbnailUrl = episode.thumbnail.takeIf { it.isNotBlank() } ?: existing.thumbnailUrl,
          ),
        )
      existing.needsMetadata && episode.title.isNotBlank() ->
        save(
          existing.copy(
            title = episode.title,
            show = episode.artists.firstOrNull()?.name ?: existing.show,
            showBrowseId = episode.artists.firstOrNull()?.id ?: existing.showBrowseId,
            thumbnailUrl = episode.thumbnail.takeIf { it.isNotBlank() } ?: existing.thumbnailUrl,
          ),
        )
    }
    return true
  }

  /**
   * Takes YouTube's own "continue listening" shelf out of [sections], merging its episodes in, so
   * only one such list shows. It is told by its title, or by every episode being in progress.
   */
  fun withoutContinueShelf(
    sections: List<HomePage.Section>,
    title: String,
  ): List<HomePage.Section> = sections.filterNot { section ->
    val episodes = section.items.filterIsInstance<SongItem>().filter { it.isPodcastEpisode }
    val isContinueShelf =
      episodes.isNotEmpty() &&
        (section.title.equals(title, ignoreCase = true) ||
          (episodes.size == section.items.size &&
            episodes.all { (it.playedPercent ?: 0) in 1 until REMOTE_PLAYED_PERCENT }))
    // Removed only when every episode made it into the app's list, so none disappears.
    isContinueShelf && episodes.map(::mergeRemote).all { it }
  }

  /** Records the position of the playing episode [metadata]. */
  fun update(
    metadata: MediaMetadata,
    positionMs: Long,
    durationMs: Long,
    fallbackShowBrowseId: String? = null,
  ) {
    val existing = get(metadata.id)
    if (positionMs < MIN_POSITION_MS && existing == null) return
    val duration = durationMs.takeIf { it > 0 } ?: existing?.durationMs ?: 0L
    // Never create a brand-new progress entry without a known duration (avoids stale near-end seeks on replay).
    if (duration <= 0L && existing == null) return
    val finished = isNearEnd(positionMs, duration)
    val incomingTitle =
      metadata.title.takeIf { it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true) }
    val resolvedTitle =
      incomingTitle
        ?: existing?.title?.takeIf { it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true) }
        ?: metadata.title
    val resolvedThumb =
      metadata.thumbnailUrl?.takeIf { it.isNotBlank() } ?: existing?.thumbnailUrl
    val resolvedShowBrowseId =
      metadata.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() }
        ?: echo.music.iad1tya.podcast.VerifiedChannelResolver.getCached(metadata.id)?.channelId?.takeIf { it.isNotBlank() }
        ?: fallbackShowBrowseId?.takeIf { it.isNotBlank() }
        ?: existing?.showBrowseId
    save(
      EpisodeProgress(
        id = metadata.id,
        positionMs = if (finished) 0L else positionMs,
        durationMs = duration,
        finished = finished || (existing?.finished == true && positionMs < MIN_POSITION_MS),
        updatedAt = System.currentTimeMillis(),
        title = resolvedTitle,
        show = metadata.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() } ?: existing?.show,
        showBrowseId = resolvedShowBrowseId,
        thumbnailUrl = resolvedThumb,
        dismissed = existing?.dismissed == true,
      ),
    )
  }

  /** Marks an episode that played to its end. */
  fun markFinished(id: String) {
    val existing = get(id) ?: return
    save(existing.copy(positionMs = 0L, finished = true, updatedAt = System.currentTimeMillis()))
  }

  /** Marks an episode as finished even if no progress entry exists yet. */
  fun markFinished(metadata: MediaMetadata, durationMs: Long) {
    val existing = get(metadata.id)
    save(
      EpisodeProgress(
        id = metadata.id,
        positionMs = 0L,
        durationMs = maxOf(durationMs, existing?.durationMs ?: 0L),
        finished = true,
        updatedAt = System.currentTimeMillis(),
        title = metadata.title.ifBlank { existing?.title ?: metadata.id },
        show = metadata.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() } ?: existing?.show,
        showBrowseId = metadata.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() } ?: existing?.showBrowseId,
        thumbnailUrl = metadata.thumbnailUrl ?: existing?.thumbnailUrl,
        dismissed = true,
      ),
    )
  }

  /** Resets an episode to unplayed / not started (position = 0, finished = false). */
  fun markUnplayed(id: String) {
    val existing = get(id) ?: return
    save(existing.copy(positionMs = 0L, finished = false, dismissed = true, updatedAt = System.currentTimeMillis()))
  }

  /** Merges podcast progress received from a LAN peer (e.g. Echo Music Desktop). */
  fun mergeLanEpisode(
    id: String,
    positionMs: Long,
    durationMs: Long,
    finished: Boolean,
    updatedAt: Long,
    title: String?,
    show: String?,
    thumbnailUrl: String?,
  ): Boolean {
    if (id.isBlank()) return false
    val existing = get(id)
    val shouldReplace =
      when {
        existing == null -> positionMs >= MIN_POSITION_MS || finished
        finished && !existing.finished -> true
        existing.finished && !finished -> false
        updatedAt > 0L && existing.updatedAt > 0L && updatedAt != existing.updatedAt ->
          updatedAt > existing.updatedAt
        else -> positionMs > existing.positionMs
      }
    if (!shouldReplace) return false
    val resolvedDuration = durationMs.takeIf { it > 0L } ?: existing?.durationMs ?: 0L
    val isFin = finished || isNearEnd(positionMs, resolvedDuration)
    save(
      EpisodeProgress(
        id = id,
        positionMs = if (isFin) 0L else positionMs,
        durationMs = resolvedDuration,
        finished = isFin,
        updatedAt = updatedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
        title = title?.takeIf { it.isNotBlank() } ?: existing?.title ?: id,
        show = show?.takeIf { it.isNotBlank() } ?: existing?.show,
        showBrowseId = existing?.showBrowseId,
        thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() } ?: existing?.thumbnailUrl,
        dismissed = existing?.dismissed == true,
      ),
    )
    return true
  }

  /** Hydrates missing title, show, thumbnail, and duration for older/LAN-synced entries. */
  suspend fun hydrateMissingMetadata(ids: List<String>, database: MusicDatabase) =
    withContext(Dispatchers.IO) {
      val remainingIds = mutableListOf<String>()
      for (id in ids.distinct()) {
        val existing = get(id) ?: continue
        if (!existing.needsMetadata) continue
        val dbSong = database.song(id).firstOrNull()
        if (dbSong != null && dbSong.song.title.isNotBlank() && !dbSong.song.title.equals("Saved episode", ignoreCase = true)) {
          val resolvedDuration =
            existing.durationMs.takeIf { it > 0L }
              ?: dbSong.song.duration.takeIf { it > 0 }?.times(1000L)
              ?: 0L
          val updated =
            existing.copy(
              title = dbSong.song.title,
              show = dbSong.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() } ?: existing.show,
              showBrowseId = dbSong.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() } ?: existing.showBrowseId,
              thumbnailUrl =
                dbSong.song.thumbnailUrl?.takeIf { it.isNotBlank() } ?: existing.thumbnailUrl,
              durationMs = resolvedDuration,
            )
          if (updated.isMislabelled) {
            removeEntry(id)
          } else {
            save(updated)
            if (updated.needsMetadata) remainingIds += id
          }
        } else {
          remainingIds += id
        }
      }

      if (remainingIds.isEmpty()) return@withContext

      remainingIds.chunked(25).forEach { chunk ->
        val fetched = YouTube.queue(videoIds = chunk).getOrNull().orEmpty()
        fetched.forEach { song ->
          val existing = get(song.id) ?: return@forEach
          val resolvedDuration =
            existing.durationMs.takeIf { it > 0L }
              ?: song.duration?.takeIf { it > 0 }?.times(1000L)
              ?: 0L
          val updated =
            existing.copy(
              title = song.title.takeIf { it.isNotBlank() } ?: existing.title,
              show = song.artists.firstOrNull()?.name ?: existing.show,
              showBrowseId = song.artists.firstOrNull()?.id ?: existing.showBrowseId,
              thumbnailUrl = song.thumbnail.takeIf { it.isNotBlank() } ?: existing.thumbnailUrl,
              durationMs = resolvedDuration,
            )
          if (updated.isMislabelled) {
            removeEntry(song.id)
          } else {
            save(updated)
          }
        }
      }
    }

  /** Removes a stale/mislabelled progress entry so music tracks always start cleanly at 0:00. */
  fun clear(id: String) = removeEntry(id)

  @Synchronized
  private fun removeEntry(id: String) {
    _entries.value = _entries.value - id
    prefs.edit { remove(id) }
  }

  @Synchronized
  private fun save(entry: EpisodeProgress) {
    _entries.value = _entries.value + (entry.id to entry)
    prefs.edit { putString(entry.id, entry.toJson()) }
    trim()
  }

  @Synchronized
  private fun trim() {
    val all = _entries.value
    if (all.size <= MAX_ENTRIES) return
    val oldest = all.values.sortedBy { it.updatedAt }.take(all.size - MAX_ENTRIES).map { it.id }
    _entries.value = all - oldest.toSet()
    prefs.edit { oldest.forEach { remove(it) } }
  }

  private fun EpisodeProgress.toJson(): String =
    JSONObject()
      .put("position", positionMs)
      .put("duration", durationMs)
      .put("finished", finished)
      .put("updatedAt", updatedAt)
      .put("title", title)
      .putOpt("show", show)
      .putOpt("showBrowseId", showBrowseId)
      .putOpt("thumbnail", thumbnailUrl)
      .put("dismissed", dismissed)
      .toString()

  private fun parse(id: String, json: String): EpisodeProgress? =
    try {
      val o = JSONObject(json)
      EpisodeProgress(
        id = id,
        positionMs = o.optLong("position"),
        durationMs = o.optLong("duration"),
        finished = o.optBoolean("finished"),
        updatedAt = o.optLong("updatedAt"),
        title = o.optString("title"),
        show = o.optString("show").takeIf { it.isNotEmpty() },
        showBrowseId = o.optString("showBrowseId").takeIf { it.isNotEmpty() },
        thumbnailUrl = o.optString("thumbnail").takeIf { it.isNotEmpty() },
        dismissed = o.optBoolean("dismissed"),
      )
    } catch (e: Exception) {
      null
    }
}
