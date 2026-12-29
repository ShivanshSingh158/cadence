package echo.music.iad1tya.podcast

import com.music.innertube.models.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Live YouTube-powered Up-Next auto-queue engine strictly scoped to podcast/video playback.
 *
 * Design guarantees:
 * - **Zero impact on music Smart Shuffle:** never called for music tracks.
 * - **Bounded single-flight:** at most 1 in-flight related fetch; cancels immediately on rapid skip.
 * - **Strict dedupe + purity firewall:** excludes already-queued, finished, hidden-channel,
 *   dismissed, Shorts, and music-video items.
 * - **Live cache:** exposes [relatedForCurrent] so `PodcastRelatedVideosCard` reuses the exact
 *   same fetched list with zero duplicate network requests.
 */
object PodcastUpNextEngine {
  private const val TAG = "PodcastUpNext"
  const val EXTRA_PODCAST_UP_NEXT = "cadence_podcast_up_next"
  const val TRIGGER_REMAINING_ITEMS = 2
  const val DEFAULT_MAX_APPEND = 8

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val jobLock = Any()
  @Volatile private var inFlightJob: Job? = null
  @Volatile private var activeSeedId: String? = null
  @Volatile private var lastCompletedSeedId: String? = null

  private val _relatedForCurrent = MutableStateFlow<List<SongItem>>(emptyList())
  val relatedForCurrent: StateFlow<List<SongItem>> = _relatedForCurrent.asStateFlow()

  private val _activeVideoId = MutableStateFlow<String?>(null)
  val activeVideoId: StateFlow<String?> = _activeVideoId.asStateFlow()

  /** Pure filter helper exposed for JVM unit tests. */
  fun filterCandidates(
    candidates: List<SongItem>,
    seedVideoId: String,
    existingQueuedIds: Set<String>,
    finishedIds: Set<String>,
    hiddenChannelKeys: Set<String>,
    dismissedEpisodeIds: Set<String>,
    blockedTopics: Set<String>,
    maxAppend: Int = DEFAULT_MAX_APPEND,
  ): List<SongItem> {
    if (candidates.isEmpty() || maxAppend <= 0) return emptyList()
    val seen = HashSet<String>(existingQueuedIds.size + 4)
    seen.add(seedVideoId)
    seen.addAll(existingQueuedIds)
    val result = ArrayList<SongItem>(minOf(candidates.size, maxAppend))
    for (item in candidates) {
      if (item.id.isBlank() || !seen.add(item.id)) continue
      if (item.id in finishedIds || item.id in dismissedEpisodeIds) continue
      val dur = item.duration ?: 0
      if (dur in 1 until SpokenContentPurityGate.MIN_SPOKEN_SEC) continue // skip Shorts / clips under 6 min
      val channelId = item.artists.firstOrNull()?.id.orEmpty()
      val channelName = item.artists.firstOrNull()?.name.orEmpty()
      if (hiddenChannelKeys.isNotEmpty()) {
        val chKey = PodcastIdNormalizer.canonicalKey(channelId)
        val chNameNorm = channelName.trim().lowercase()
        if (
          (chKey.isNotBlank() && hiddenChannelKeys.any { PodcastIdNormalizer.canonicalKey(it) == chKey }) ||
          (chNameNorm.isNotBlank() && hiddenChannelKeys.any { it.trim().lowercase() == chNameNorm })
        ) {
          continue
        }
      }
      if (
        blockedTopics.isNotEmpty() &&
          SpokenContentPurityGate.matchesBlockedTopics(
            title = item.title,
            sectionTitle = channelName,
            blockedTopics = blockedTopics,
          )
      ) {
        continue
      }
      val verdict =
        SpokenContentPurityGate.evaluateEpisode(
          title = item.title,
          channelName = channelName,
          durationSec = item.duration,
          isFollowedChannel = false,
        )
      if (!verdict.isClean) continue
      result.add(item)
      if (result.size >= maxAppend) break
    }
    return result
  }

  /** Pure trigger predicate exposed for JVM unit tests. */
  fun shouldFetchMore(
    isPodcast: Boolean,
    mediaItemCount: Int,
    currentIndex: Int,
    triggerRemaining: Int = TRIGGER_REMAINING_ITEMS,
  ): Boolean {
    if (!isPodcast || mediaItemCount <= 0 || currentIndex < 0) return false
    val remaining = (mediaItemCount - 1) - currentIndex
    return remaining <= triggerRemaining || mediaItemCount < 3
  }

  /** Cancels any pending related-video fetch (e.g. when switching back to a music track). */
  fun cancelForNonPodcast() {
    synchronized(jobLock) {
      inFlightJob?.cancel()
      inFlightJob = null
      activeSeedId = null
      lastCompletedSeedId = null
    }
    _activeVideoId.value = null
    _relatedForCurrent.value = emptyList()
  }

  /**
   * Evaluates whether more YouTube related episodes should be appended for [seedVideoId].
   * Calls [onAppend] on the IO dispatcher (caller must hop to Main thread before mutating Player).
   */
  fun maybePopulate(
    seedVideoId: String,
    isPodcast: Boolean,
    mediaItemCount: Int,
    currentIndex: Int,
    existingQueuedIds: Set<String>,
    finishedIds: Set<String>,
    hiddenChannelKeys: Set<String>,
    dismissedEpisodeIds: Set<String>,
    blockedTopics: Set<String>,
    sessionPlayedIds: Set<String> = emptySet(),
    onAppend: (seedId: String, items: List<SongItem>) -> Unit,
  ) {
    if (!isPodcast || seedVideoId.isBlank()) {
      cancelForNonPodcast()
      return
    }
    if (!shouldFetchMore(isPodcast, mediaItemCount, currentIndex)) return
    synchronized(jobLock) {
      if (activeSeedId == seedVideoId && (inFlightJob?.isActive == true || lastCompletedSeedId == seedVideoId)) {
        return
      }
      inFlightJob?.cancel()
      activeSeedId = seedVideoId
      _activeVideoId.value = seedVideoId
      inFlightJob =
        scope.launch {
          try {
            val raw =
              PodcastContentRepository.loadRelatedVideos(
                videoId = seedVideoId,
                maxItems = 14,
              )
            val filtered =
              filterCandidates(
                candidates = raw,
                seedVideoId = seedVideoId,
                existingQueuedIds = existingQueuedIds + sessionPlayedIds,
                finishedIds = finishedIds,
                hiddenChannelKeys = hiddenChannelKeys,
                dismissedEpisodeIds = dismissedEpisodeIds,
                blockedTopics = blockedTopics,
              )
            if (activeSeedId != seedVideoId) return@launch
            lastCompletedSeedId = seedVideoId
            _relatedForCurrent.value = filtered
            if (filtered.isNotEmpty()) {
              Timber.tag(TAG).d("Auto-appending ${filtered.size} podcast Up-Next items for $seedVideoId")
              onAppend(seedVideoId, filtered)
            }
          } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
          } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Failed populating podcast Up-Next for $seedVideoId")
          }
        }
    }
  }
}
