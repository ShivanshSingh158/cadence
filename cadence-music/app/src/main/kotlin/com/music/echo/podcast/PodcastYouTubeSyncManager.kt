package echo.music.iad1tya.podcast

import android.content.Context
import com.music.innertube.YouTube
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.utils.PodcastShowStore
import echo.music.iad1tya.utils.PodcastSyncState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import timber.log.Timber

data class YouTubeSubCandidate(
  val channelId: String,
  val name: String,
  val thumbnailUrl: String?,
  val isLikelyPodcast: Boolean,
)

data class PodcastYouTubeSyncResult(
  val importedShowCount: Int,
  val flushedPendingCount: Int,
  val candidates: List<YouTubeSubCandidate>,
  val errorMessage: String? = null,
  val authState: YouTube.YouTubeAuthState = YouTube.YouTubeAuthState.OK,
  val feChannelsStatus: Int? = null,
  val feChannelsCount: Int = 0,
)

/**
 * 2-way YouTube sync coordinator for Podcasts:
 * - Auto-imports official YouTube Music podcast shows (`MPSP`/`PL`) without deleting local-only follows.
 * - Pulls YouTube subscribed channels (`FEchannels`) into a smart checklist picker with likely
 *   podcast/talk channels pre-checked so music labels & vloggers don't pollute the Podcasts feed.
 */
object PodcastYouTubeSyncManager {
  private const val TAG = "PodcastYTSync"

  private val PODCAST_CHANNEL_KEYWORDS =
    listOf(
      "podcast",
      "podcasts",
      "show",
      "talks",
      "talk ",
      "interview",
      "conversation",
      "unfiltered",
      "raw & real",
      "raw and real",
      "clips",
      "diary of a ceo",
      "huberman",
      "radio",
      "stories",
      "storyteller",
      "audio",
      "lectures",
      "decoded",
      "explained",
      "deep dive",
      "founder",
      "journal",
    )

  private val NON_PODCAST_NOISE_PATTERNS =
    listOf(
      "- topic",
      "vevo",
      "records",
      "music",
      "official music",
      "t-series",
      "sony music",
      "zee music",
      "saregama",
      "yrf",
      "gaming",
      "gamer",
      "plays",
      "vlogs",
      "vlog",
      "shorts",
    )

  /** Heuristic used strictly to pre-check boxes in the Smart Import checklist (never hides channels). */
  internal fun isLikelyPodcastChannel(
    channelName: String,
    knownPodcastChannelIds: Set<String> = emptySet(),
    channelId: String = "",
  ): Boolean {
    if (channelId.isNotBlank() && channelId in knownPodcastChannelIds) return true
    val lower = channelName.trim().lowercase()
    if (lower.isEmpty()) return false
    if (NON_PODCAST_NOISE_PATTERNS.any { lower.contains(it) }) return false
    return PODCAST_CHANNEL_KEYWORDS.any { lower.contains(it) }
  }

  suspend fun syncOfficialPodcastShowsAndFetchCandidates(
    context: Context,
    database: MusicDatabase,
    podcastShows: PodcastShowStore,
    followedIds: Set<String>,
  ): PodcastYouTubeSyncResult =
    withContext(Dispatchers.IO) {
      if (YouTube.cookie.isNullOrBlank()) {
        return@withContext PodcastYouTubeSyncResult(
          importedShowCount = 0,
          flushedPendingCount = 0,
          candidates = emptyList(),
          errorMessage = "Sign in to YouTube to sync your shows and channels.",
        )
      }

      // 1. Flush any queued follow/unfollow ops first so YouTube reflects latest Cadence actions.
      val flushed = PodcastFollowRepository.flushPendingSyncQueue(context, podcastShows)

      // 2. Pull & auto-import official YT Music podcast shows (never deleting local-only follows).
      ShowChannelLinkStore.ensureLoaded(context)
      val linksSnapshot = ShowChannelLinkStore.showToChannel.value
      var importedShows = 0
      val knownFollowed =
        buildSet {
          addAll(PodcastFollowRepository.followedKeys.value.map { PodcastIdNormalizer.canonicalKey(it) })
          addAll(followedIds.map { PodcastIdNormalizer.canonicalKey(it) })
        }.filter { it.isNotBlank() }.toMutableSet()
      val showsResult = YouTube.subscribedPodcastShows()
      val hiddenShowKeys =
        runCatching { database.podcastIntelligenceDao.getHiddenChannelKeysOnce().toHashSet() }
          .getOrDefault(emptySet())
      val unfollowedShowKeys = PodcastShowStore.getUserUnfollowedIds(context)
      showsResult.onSuccess { remoteShows ->
        remoteShows.forEach { show ->
          val cleanId = PodcastIdNormalizer.canonicalKey(show.id)
          val alreadyFollowed =
            cleanId.isNotBlank() &&
              PodcastFollowRepository.isFollowedIn(knownFollowed, linksSnapshot, cleanId)
          val isHiddenOrUnfollowed =
            cleanId in hiddenShowKeys ||
              cleanId in unfollowedShowKeys ||
              show.title.trim().lowercase() in hiddenShowKeys ||
              PodcastFollowRepository.isFollowedIn(hiddenShowKeys, linksSnapshot, cleanId) ||
              PodcastFollowRepository.isFollowedIn(unfollowedShowKeys, linksSnapshot, cleanId)
          if (cleanId.isNotBlank() && !alreadyFollowed && !isHiddenOrUnfollowed) {
            PodcastFollowRepository.setFollowing(
              context = context,
              database = database,
              podcastShows = podcastShows,
              targetId = cleanId,
              follow = true,
              displayName = show.title,
              thumbnailUrl = show.thumbnail,
              syncToYouTube = false,
              overrideSyncState = PodcastSyncState.SYNCED,
            )
            knownFollowed += cleanId
            importedShows += 1
          } else if (alreadyFollowed) {
            val primary = ShowChannelLinkStore.linkedChannelFor(cleanId, linksSnapshot) ?: cleanId
            podcastShows.setSyncState(primary, PodcastSyncState.SYNCED)
          }
        }
      }.onFailure { err ->
        Timber.tag(TAG).w(err, "subscribedPodcastShows() failed")
      }

      // 3. Pull YouTube subscribed channels (`FEchannels`) via authenticated WEB_YOUTUBE.
      val feedChannelIds =
        runCatching {
          database.podcastIntelligenceDao.getFeedItemsOnce(120).map { it.channelId }.toSet()
        }.getOrDefault(emptySet())

      val channelsResult = YouTube.subscribedChannelsWithAuth(maxChannels = 200)
      val channelsPayload = channelsResult.getOrNull()
      val remoteChannels = channelsPayload?.channels.orEmpty()
      val resolvedAuthState =
        when {
          channelsPayload?.authState == YouTube.YouTubeAuthState.SESSION_EXPIRED ->
            YouTube.YouTubeAuthState.SESSION_EXPIRED
          channelsPayload?.authState == YouTube.YouTubeAuthState.SIGNED_OUT ->
            YouTube.YouTubeAuthState.SIGNED_OUT
          showsResult.isFailure && (channelsResult.isFailure || channelsPayload?.authState == YouTube.YouTubeAuthState.SYNC_DEGRADED) ->
            YouTube.YouTubeAuthState.SYNC_DEGRADED
          else -> channelsPayload?.authState ?: YouTube.YouTubeAuthState.SYNC_DEGRADED
        }

      val candidates =
        remoteChannels
          .filter { ch -> ch.id.startsWith("UC") && ch.id !in knownFollowed }
          .distinctBy { it.id }
          .map { ch ->
            YouTubeSubCandidate(
              channelId = ch.id,
              name = VerifiedChannelResolver.sanitizeChannelName(ch.title).ifBlank { ch.title },
              thumbnailUrl = ch.thumbnail,
              isLikelyPodcast = isLikelyPodcastChannel(ch.title, feedChannelIds, ch.id),
            )
          }
          .sortedWith(compareByDescending<YouTubeSubCandidate> { it.isLikelyPodcast }.thenBy { it.name.lowercase() })

      // Mark already-followed channels that exist on YouTube as SYNCED.
      val remoteChannelIds = remoteChannels.map { it.id }.toHashSet()
      if (remoteChannelIds.isNotEmpty()) {
        followedIds.filter { it in remoteChannelIds }.forEach { id ->
          podcastShows.setSyncState(id, PodcastSyncState.SYNCED)
        }
      }

      val nowMs = System.currentTimeMillis()
      PodcastShowStore.setLastYtSyncAttemptMsInPrefs(context, nowMs)
      val realSuccess =
        resolvedAuthState == YouTube.YouTubeAuthState.OK &&
          (remoteChannels.isNotEmpty() || showsResult.getOrNull().orEmpty().isNotEmpty() || importedShows > 0)
      if (realSuccess) {
        podcastShows.recordYtSyncTimestamp(nowMs)
        PodcastShowStore.setLastYtSyncFailureCountInPrefs(context, 0)
      } else {
        val nextFailures = PodcastShowStore.getLastYtSyncFailureCountFromPrefs(context) + 1
        PodcastShowStore.setLastYtSyncFailureCountInPrefs(context, nextFailures)
        Timber.tag(TAG).w(
          "YT sync incomplete (auth=$resolvedAuthState, http=${channelsPayload?.httpStatus}, channels=${remoteChannels.size}, shows=${showsResult.getOrNull()?.size ?: -1}, failures=$nextFailures) — short backoff instead of 6h lockout",
        )
      }

      val errMsg =
        when (resolvedAuthState) {
          YouTube.YouTubeAuthState.SESSION_EXPIRED ->
            "YouTube session expired — sign in again to sync subscriptions."
          YouTube.YouTubeAuthState.SIGNED_OUT ->
            "Sign in to YouTube to sync your shows and channels."
          YouTube.YouTubeAuthState.SYNC_DEGRADED ->
            "Couldn't reach YouTube right now. Retrying shortly."
          YouTube.YouTubeAuthState.OK -> null
        }

      PodcastYouTubeSyncResult(
        importedShowCount = importedShows,
        flushedPendingCount = flushed,
        candidates = candidates,
        errorMessage = errMsg,
        authState = resolvedAuthState,
        feChannelsStatus = channelsPayload?.httpStatus,
        feChannelsCount = remoteChannels.size,
      )
    }

  suspend fun importSelectedChannels(
    context: Context,
    database: MusicDatabase,
    podcastShows: PodcastShowStore,
    selected: List<YouTubeSubCandidate>,
  ): Int =
    withContext(Dispatchers.IO) {
      var count = 0
      selected.forEach { candidate ->
        PodcastFollowRepository.setFollowing(
          context = context,
          database = database,
          podcastShows = podcastShows,
          targetId = candidate.channelId,
          follow = true,
          displayName = candidate.name,
          thumbnailUrl = candidate.thumbnailUrl,
          syncToYouTube = false,
          overrideSyncState = PodcastSyncState.SYNCED,
        )
        count += 1
      }
      count
    }

  private const val AUTO_SYNC_INTERVAL_MS = 6L * 60 * 60 * 1000L
  private const val PROBE_CACHE_PREFS = "podcast_channel_probe_cache"
  private const val PROBE_TTL_MS = 7L * 24 * 60 * 60 * 1000L
  private const val MAX_AMBIGUOUS_PROBES = 15

  internal fun autoSyncBackoffMs(failureCount: Int): Long =
    when {
      failureCount <= 1 -> 10L * 60_000L
      failureCount == 2 -> 20L * 60_000L
      else -> 60L * 60_000L
    }

  internal fun shouldRunAutoSync(
    nowMs: Long,
    lastSuccessMs: Long,
    lastAttemptMs: Long,
    failureCount: Int,
    force: Boolean,
  ): Boolean {
    if (force) return true
    if (nowMs < lastSuccessMs || nowMs < lastAttemptMs) return true // clock skew guard
    if (failureCount > 0 && lastAttemptMs > 0L) {
      return (nowMs - lastAttemptMs) >= autoSyncBackoffMs(failureCount)
    }
    if (lastSuccessMs <= 0L) return true
    return (nowMs - lastSuccessMs) >= AUTO_SYNC_INTERVAL_MS
  }

  /**
   * Silent background sync invoked by [echo.music.iad1tya.viewmodels.PodcastsViewModel]:
   * - Auto-imports official YT Music podcast shows (`MPSP`/`PL`)
   * - Auto-imports likely spoken/podcast `FEchannels` subscriptions (name keywords +
   *   bounded long-form `>= 20 min` upload probe cached for 7 days for ambiguous names)
   * - Never re-imports channels in `hidden_podcast_channels` or `unfollowed_by_user_ids`
   * - Uses short backoff (`10m -> 20m -> 60m`) on failure instead of a 6h lockout.
   */
  suspend fun autoSyncPodcastsIfStale(
    context: Context,
    database: MusicDatabase,
    podcastShows: PodcastShowStore,
    followedIds: Set<String>,
    force: Boolean = false,
  ): PodcastYouTubeSyncResult =
    withContext(Dispatchers.IO) {
      if (YouTube.cookie.isNullOrBlank()) {
        return@withContext PodcastYouTubeSyncResult(0, 0, emptyList(), authState = YouTube.YouTubeAuthState.SIGNED_OUT)
      }
      val now = System.currentTimeMillis()
      val shouldRun =
        shouldRunAutoSync(
          nowMs = now,
          lastSuccessMs = PodcastShowStore.getLastYtSyncMsFromPrefs(context),
          lastAttemptMs = PodcastShowStore.getLastYtSyncAttemptMsFromPrefs(context),
          failureCount = PodcastShowStore.getLastYtSyncFailureCountFromPrefs(context),
          force = force,
        )
      if (!shouldRun) {
        return@withContext PodcastYouTubeSyncResult(0, 0, emptyList(), authState = YouTube.YouTubeAuthState.OK)
      }
      val hiddenKeys =
        runCatching { database.podcastIntelligenceDao.getHiddenChannelKeysOnce().toHashSet() }
          .getOrDefault(emptySet())
      val userUnfollowed = PodcastShowStore.getUserUnfollowedIds(context)
      val syncResult =
        syncOfficialPodcastShowsAndFetchCandidates(
          context = context,
          database = database,
          podcastShows = podcastShows,
          followedIds = followedIds,
        )
      val eligible =
        syncResult.candidates.filter { candidate ->
          candidate.channelId !in hiddenKeys &&
            candidate.channelId !in userUnfollowed &&
            candidate.name.trim().lowercase() !in hiddenKeys
        }

      // 1) Direct keyword matches
      val directMatches = eligible.filter { it.isLikelyPodcast }

      // 2) Bounded long-form upload probe (`>= 3` uploads `>= 20 min`) for ambiguous creators
      //    (e.g. "Raj Shamani", "Nikhil Kamath", "Think School") — cached 7 days per channelId.
      val probePrefs = context.getSharedPreferences(PROBE_CACHE_PREFS, Context.MODE_PRIVATE)
      val ambiguous =
        eligible
          .filter { candidate ->
            !candidate.isLikelyPodcast &&
              NON_PODCAST_NOISE_PATTERNS.none { noise -> candidate.name.lowercase().contains(noise) }
          }
          .take(MAX_AMBIGUOUS_PROBES)
      val probedMatches = mutableListOf<YouTubeSubCandidate>()
      if (ambiguous.isNotEmpty() && syncResult.authState == YouTube.YouTubeAuthState.OK) {
        val sem = kotlinx.coroutines.sync.Semaphore(4)
        coroutineScope {
          ambiguous.map { candidate ->
            async(Dispatchers.IO) {
              val cachedKey = "v_${candidate.channelId}"
              val cachedRaw = probePrefs.getString(cachedKey, null)
              val cachedVerdict =
                cachedRaw?.split("|")?.let { parts ->
                  val ts = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                  if (now >= ts && now - ts < PROBE_TTL_MS) parts.getOrNull(0) == "1" else null
                }
              val isLongFormTalk =
                cachedVerdict ?: sem.acquire().let {
                  try {
                    val uploads =
                      kotlinx.coroutines.withTimeoutOrNull(4_000L) {
                        runCatching {
                          PodcastContentRepository.fetchLatestUploadsWithFallback(
                            channelId = candidate.channelId,
                            maxItems = 5,
                            allowHeavyScrape = false,
                          )
                        }.getOrDefault(emptyList())
                      }.orEmpty()
                    val longCount = uploads.count { (it.durationSec ?: 0) >= 20 * 60 }
                    val verdict = longCount >= 3
                    probePrefs.edit().putString(cachedKey, "${if (verdict) "1" else "0"}|$now").apply()
                    verdict
                  } finally {
                    sem.release()
                  }
                }
              if (isLongFormTalk) candidate.copy(isLikelyPodcast = true) else null
            }
          }.awaitAll().filterNotNull().also { probedMatches.addAll(it) }
        }
      }

      val toImport = (directMatches + probedMatches).distinctBy { it.channelId }
      val importedChannels =
        if (toImport.isNotEmpty()) {
          importSelectedChannels(context, database, podcastShows, toImport)
        } else {
          0
        }
      val total = syncResult.importedShowCount + importedChannels
      if (total > 0) {
        Timber.tag(TAG).d(
          "Auto-synced ${syncResult.importedShowCount} YT shows + $importedChannels podcast channels (${probedMatches.size} via long-form probe)",
        )
      }
      syncResult.copy(importedShowCount = total)
    }
}
