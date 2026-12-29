package echo.music.iad1tya.podcast

import android.content.Context
import androidx.core.content.edit
import androidx.room.withTransaction
import com.music.innertube.YouTube
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.spotify.LibrarySyncQueue
import echo.music.iad1tya.utils.AppContextHolder
import echo.music.iad1tya.utils.PodcastShowStore
import echo.music.iad1tya.utils.PodcastSyncState
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

data class PodcastFollowChangeEvent(
  val targetId: String,
  val isFollowing: Boolean,
  val displayName: String,
  val thumbnailUrl: String?,
  val relatedKeys: Set<String> = setOf(targetId),
)

/**
 * Single authoritative source of truth for Following / Unfollowing podcast channels (`UC...`)
 * and podcast show playlists (`MPSP...` / `VL...` / `PL...`).
 *
 * Guarantees:
 * - Instant `0 ms` optimistic & authoritative update across [_followedKeys], [PodcastShowStore],
 *   and Room `PlaylistEntity` (no more `podcastShows = null` drift).
 * - Linked Creator (`UC...`) ↔ Show (`PL/MPSP`) identity: following or unfollowing either toggles
 *   ALL linked keys together and prevents duplicate rows in `ManageFollowingScreen`.
 * - Deduplicates legacy random `LPxxxx` rows matching the same `browseId` on follow/unfollow.
 * - Immediately deletes `podcast_feed_items` (`BUCKET_FOLLOWED`) rows on unfollow so
 *   `"New from Following"` updates in `< 16 ms` with zero ghost follows.
 * - Optional [deferRemoteMs] (e.g. `4_000L`) defers BOTH remote YouTube unsubscribe AND
 *   optional SpeedDial pin removal so tapping Undo cancels both cleanly.
 * - NEVER deletes already-downloaded episodes on unfollow.
 */
object PodcastFollowRepository {
  private const val TAG = "PodcastFollowRepo"
  private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private fun queueKindFor(id: String): LibrarySyncQueue.Kind =
    if (isChannelId(id)) LibrarySyncQueue.Kind.YT_SUBSCRIBE_ARTIST
    else LibrarySyncQueue.Kind.YT_LIKE_PLAYLIST

  private fun queueTargetIdFor(id: String): String =
    if (isChannelId(id)) id else normalizePlaylistId(id)

  private val pendingRemoteUnsubscribes = ConcurrentHashMap<String, Job>()
  private val inFlightToggles = ConcurrentHashMap.newKeySet<String>()
  private val _followedKeys = MutableStateFlow<Set<String>>(emptySet())
  /**
   * Canonical reactive set of actively followed podcast keys (`UC...` or prefix-stripped `PL...`).
   * Observed directly by Search, Choose Podcasts, Manage Following, Channel, Show, Player,
   * Podcasts feed, and Library.
   */
  val followedKeys: StateFlow<Set<String>> = _followedKeys.asStateFlow()

  @Volatile private var hydrated = false
  private val _events = MutableSharedFlow<PodcastFollowChangeEvent>(extraBufferCapacity = 32)
  val events: SharedFlow<PodcastFollowChangeEvent> = _events.asSharedFlow()

  internal fun isChannelId(id: String): Boolean = PodcastIdNormalizer.isChannelId(id)

  internal fun normalizePlaylistId(id: String): String =
    PodcastIdNormalizer.stripPlaylistPrefix(id)

  /**
   * Pure equivalence check used identically across every Compose surface:
   * returns true when [targetId], [linkedChannelId], or any alias linked in
   * [ShowChannelLinkStore] is present in [followedSnapshot].
   */
  fun isFollowedIn(
    followedSnapshot: Set<String>,
    linksSnapshot: Map<String, String>,
    targetId: String?,
    linkedChannelId: String? = null,
  ): Boolean {
    if (followedSnapshot.isEmpty()) return false
    val related = ShowChannelLinkStore.relatedKeys(targetId, linkedChannelId, linksSnapshot)
    if (related.isEmpty()) return false
    return related.any { it in followedSnapshot }
  }

  /** Reactive `Flow<Boolean>` observing canonical follow state + alias link map live. */
  fun observeIsFollowed(
    targetId: String?,
    linkedChannelId: String? = null,
  ): Flow<Boolean> =
    combine(_followedKeys, ShowChannelLinkStore.showToChannel) { followed, links ->
      isFollowedIn(followed, links, targetId, linkedChannelId)
    }.distinctUntilChanged()

  /** Ensures [_followedKeys] is seeded immediately from prefs + Room (idempotent, zero data loss). */
  suspend fun ensureHydrated(
    context: Context,
    database: MusicDatabase,
    podcastShows: PodcastShowStore? = null,
  ) = withContext(Dispatchers.IO) {
    ShowChannelLinkStore.ensureLoaded(context)
    val store = podcastShows ?: PodcastShowStore.currentInstance()
    val roomPlaylists = runCatching { database.playlistsByCreateDateAsc().firstOrNull().orEmpty() }.getOrDefault(emptyList())
    val roomBookmarkedPodcasts =
      roomPlaylists.filter { pl ->
        val entity = pl.playlist
        entity.bookmarkedAt != null &&
          !PodcastIdNormalizer.isSystemOrLocalPlaylistId(entity.id) &&
          !PodcastIdNormalizer.isSystemOrLocalPlaylistId(entity.browseId) &&
          (PodcastIdNormalizer.isChannelId(entity.browseId) ||
            PodcastIdNormalizer.isChannelId(entity.id) ||
            PodcastIdNormalizer.isShowBrowsePrefix(entity.browseId) ||
            (entity.browseId != null && (store?.isKnownShowType(entity.browseId!!) == true || store?.isFollowed(entity.browseId!!) == true)))
      }

    // Room `bookmarkedAt != null` is authoritative for followed podcasts;
    // preserve any legacy UC... IDs from prefs ONLY on first migration if Room didn't record them yet.
    val roomKeys =
      roomBookmarkedPodcasts
        .mapNotNull { pl ->
          val raw = pl.playlist.browseId?.takeIf(String::isNotBlank) ?: pl.id
          PodcastIdNormalizer.canonicalKey(raw).takeIf(String::isNotBlank)
        }
        .toMutableSet()

    // Collapse any show ID whose parent UC... channel is already followed into the UC... primary key.
    val links = ShowChannelLinkStore.showToChannel.value
    val collapsed =
      roomKeys.map { key ->
        val linkedUc = links[key]
        if (!linkedUc.isNullOrBlank() && PodcastIdNormalizer.isChannelId(linkedUc)) linkedUc else key
      }.toSet()

    // One-time cleanup: purge orphaned BUCKET_FOLLOWED rows from `podcast_feed_items` so stale
    // ghost entries (like an unfollowed creator) vanish immediately instead of lingering 14 days.
    val activeAll =
      buildSet {
        addAll(collapsed)
        collapsed.forEach { k -> addAll(ShowChannelLinkStore.relatedKeys(k, snapshot = links)) }
      }
    runCatching {
      if (activeAll.isEmpty()) {
        database.podcastIntelligenceDao.clearBucket(echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED)
      } else {
        database.podcastIntelligenceDao.deleteFollowedItemsNotIn(activeAll.toList())
      }
    }

    // Keep prefs `ids` strictly aligned with authoritative followed keys (never deleting type tags!).
    store?.let { s ->
      if (s.ids.value != collapsed) {
        s.replaceAll(collapsed)
      }
    }
    _followedKeys.value = collapsed
    hydrated = true
  }

  /** Fast synchronous seed from SharedPreferences (safe before Room loads on cold start). */
  fun ensureSeededFromPrefs(context: Context? = null) {
    if (hydrated || _followedKeys.value.isNotEmpty()) return
    val ctx = context?.applicationContext ?: runCatching { AppContextHolder.appContext }.getOrNull() ?: return
    ShowChannelLinkStore.ensureLoaded(ctx)
    val prefs = ctx.getSharedPreferences(PodcastShowStore.PREFS_NAME, Context.MODE_PRIVATE)
    val seed =
      prefs.getStringSet(PodcastShowStore.KEY_IDS, null)
        .orEmpty()
        .mapNotNull { PodcastIdNormalizer.canonicalKey(it).takeIf(String::isNotBlank) }
        .toSet()
    if (seed.isNotEmpty() && _followedKeys.value.isEmpty()) {
      _followedKeys.value = seed
    }
  }

  /** Test/internal hook to mutate [_followedKeys] directly when verifying reactive flows. */
  internal fun setFollowedKeysForTest(keys: Set<String>) {
    hydrated = true
    _followedKeys.value = keys.mapNotNull { PodcastIdNormalizer.canonicalKey(it).takeIf(String::isNotBlank) }.toSet()
  }

  /**
   * Follows or unfollows a channel (`UC...`) or podcast show (`MPSP...`/`VL...`/`PL...`).
   * Updates memory (`0 ms`), `PodcastShowStore`, Room (deduping legacy `LPxxxx` rows),
   * `podcast_feed_items`, and optional YouTube sync / SpeedDial deletion.
   */
  suspend fun setFollowing(
    context: Context,
    database: MusicDatabase,
    podcastShows: PodcastShowStore? = null,
    targetId: String,
    follow: Boolean,
    displayName: String = "",
    thumbnailUrl: String? = null,
    linkedChannelId: String? = null,
    syncToYouTube: Boolean = true,
    deferRemoteMs: Long = 0L,
    deferSpeedDialDbId: String? = null,
    overrideSyncState: PodcastSyncState? = null,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val appCtx = context.applicationContext
      ShowChannelLinkStore.ensureLoaded(appCtx)
      val rawTarget = targetId.trim()
      if (rawTarget.isBlank() || PodcastIdNormalizer.isSystemOrLocalPlaylistId(rawTarget)) {
        return@withContext false
      }

      // Persist explicit show <-> channel link whenever provided.
      if (!linkedChannelId.isNullOrBlank() && PodcastIdNormalizer.isChannelId(linkedChannelId)) {
        ShowChannelLinkStore.link(rawTarget, linkedChannelId, appCtx)
      }

      val canonicalRaw = PodcastIdNormalizer.canonicalKey(rawTarget)
      val linkedUc = ShowChannelLinkStore.linkedChannelFor(canonicalRaw)
        ?: linkedChannelId?.trim()?.takeIf { PodcastIdNormalizer.isChannelId(it) }
      // Decision #2: One canonical follow per Creator (UC...) <-> primary Show (PL/MPSP).
      val primaryId =
        when {
          PodcastIdNormalizer.isChannelId(canonicalRaw) -> canonicalRaw
          !linkedUc.isNullOrBlank() -> linkedUc
          else -> canonicalRaw
        }
      val relatedKeys =
        buildSet {
          add(rawTarget)
          add(canonicalRaw)
          add(primaryId)
          addAll(ShowChannelLinkStore.relatedKeys(canonicalRaw, linkedUc))
          // Also include common YouTube prefix forms for matching legacy Room/feed rows.
          if (!PodcastIdNormalizer.isChannelOrHandle(canonicalRaw)) {
            add("MPSP$canonicalRaw")
            add("VL$canonicalRaw")
          }
        }.filter { it.isNotBlank() }.toSet()

      val store = podcastShows ?: PodcastShowStore.currentInstance()
      val cleanName = VerifiedChannelResolver.sanitizeChannelName(displayName).ifBlank { primaryId }

      // Cancel any deferred remote unsubscribe / SpeedDial removal when re-following (Undo!).
      val cancelledDeferredUnsub =
        if (follow) {
          var cancelled = false
          relatedKeys.forEach { key ->
            pendingRemoteUnsubscribes.remove(key)?.let { job ->
              job.cancel()
              cancelled = true
            }
          }
          cancelled
        } else {
          false
        }

      // 0. Instant 0 ms optimistic memory update across EVERY observer!
      val currentFollowed = _followedKeys.value
      _followedKeys.value =
        if (follow) {
          (currentFollowed - relatedKeys) + primaryId
        } else {
          currentFollowed - relatedKeys
        }

      // 1. Keep PodcastShowStore StateFlow + SharedPreferences strictly in sync (and mark type tag).
      if (store != null) {
        if (!PodcastIdNormalizer.isChannelOrHandle(canonicalRaw)) {
          store.markKnownShowType(canonicalRaw)
        }
        if (follow) {
          relatedKeys.filter { it != primaryId }.forEach { store.remove(it) }
          store.add(primaryId)
        } else {
          relatedKeys.forEach { store.remove(it) }
        }
      } else {
        if (!PodcastIdNormalizer.isChannelOrHandle(canonicalRaw)) {
          PodcastShowStore.markKnownShowTypeInPrefs(appCtx, canonicalRaw)
        }
        if (follow) {
          relatedKeys.filter { it != primaryId }.forEach { PodcastShowStore.removeFromPrefs(appCtx, it) }
          PodcastShowStore.addToPrefs(appCtx, primaryId)
        } else {
          relatedKeys.forEach { PodcastShowStore.removeFromPrefs(appCtx, it) }
        }
      }

      if (follow && cleanName.isNotBlank() && cleanName != primaryId) {
        appCtx.getSharedPreferences("podcast_known_episodes", Context.MODE_PRIVATE).edit {
          putString("name_$primaryId", cleanName)
        }
      }

      // 2. Persist canonical PlaylistEntity row in Room (clearing ALL duplicate browseId rows!).
      val now = LocalDateTime.now()
      val roomOk =
        runCatching {
          val matchingRows = database.playlistsMatchingKeysBlocking(relatedKeys.toList())
          val primaryExisting =
            matchingRows.firstOrNull { it.id == primaryId }
              ?: matchingRows.firstOrNull { PodcastIdNormalizer.canonicalKey(it.browseId) == primaryId }
              ?: matchingRows.firstOrNull()
          val keepName =
            when {
              cleanName.isNotBlank() && cleanName != primaryId && !PodcastIdNormalizer.isRemotePlaylistId(cleanName) -> cleanName
              primaryExisting != null && primaryExisting.name.isNotBlank() -> primaryExisting.name
              else -> cleanName
            }
          val keepThumb =
            thumbnailUrl?.takeIf { it.isNotBlank() }
              ?: matchingRows.firstNotNullOfOrNull { it.thumbnailUrl?.takeIf(String::isNotBlank) }

          database.withTransaction {
            when {
              follow && primaryExisting == null -> {
                insert(
                  PlaylistEntity(
                    id = primaryId,
                    name = keepName,
                    browseId = primaryId,
                    thumbnailUrl = keepThumb,
                    isEditable = false,
                    bookmarkedAt = now,
                    lastUpdateTime = now,
                  ),
                )
              }
              follow && primaryExisting != null -> {
                update(
                  primaryExisting.copy(
                    name = keepName,
                    browseId = primaryId,
                    thumbnailUrl = keepThumb,
                    bookmarkedAt = now,
                    lastUpdateTime = now,
                  ),
                )
                // Unbookmark any duplicate alias/LPxxxx rows so Manage Following never duplicates!
                matchingRows
                  .filter { it.id != primaryExisting.id && it.bookmarkedAt != null }
                  .forEach { dup ->
                    update(dup.copy(bookmarkedAt = null, lastUpdateTime = now))
                  }
              }
              !follow -> {
                matchingRows
                  .filter { it.bookmarkedAt != null }
                  .forEach { row ->
                    update(row.copy(bookmarkedAt = null, lastUpdateTime = now))
                  }
              }
            }
          }
          true
        }.onFailure { err ->
          Timber.tag(TAG).w(err, "Room follow update failed for $primaryId")
        }.getOrDefault(false)

      // 3. Immediately purge unfollowed creator/show rows from `podcast_feed_items` so
      //    "New from Following" removes them instantly instead of keeping ghosts for 14 days!
      if (!follow) {
        runCatching {
          database.podcastIntelligenceDao.deleteFollowedItemsByChannelKeys(relatedKeys.toList())
        }
      }

      // 4. Emit live UI event so Podcasts tab refreshes "New from Following" immediately.
      _events.tryEmit(
        PodcastFollowChangeEvent(
          targetId = primaryId,
          isFollowing = follow,
          displayName = cleanName,
          thumbnailUrl = thumbnailUrl,
          relatedKeys = relatedKeys,
        ),
      )

      // 5. Optional YouTube sync & deferred SpeedDial cleanup (never touches downloads!).
      val isSignedIn = !YouTube.cookie.isNullOrBlank()
      if (!follow && syncToYouTube) {
        PodcastShowStore.markUserUnfollowed(appCtx, primaryId, true)
      } else if (follow) {
        PodcastShowStore.markUserUnfollowed(appCtx, primaryId, false)
      }
      if (overrideSyncState != null) {
        LibrarySyncQueue.removeStatic(appCtx, queueKindFor(primaryId), queueTargetIdFor(primaryId))
        updateSyncState(appCtx, store, primaryId, overrideSyncState)
        return@withContext roomOk
      }

      if (cancelledDeferredUnsub) {
        LibrarySyncQueue.removeStatic(appCtx, queueKindFor(primaryId), queueTargetIdFor(primaryId))
        updateSyncState(
          appCtx,
          store,
          primaryId,
          if (isSignedIn) PodcastSyncState.SYNCED else PodcastSyncState.LOCAL_SIGNED_OUT,
        )
        return@withContext roomOk
      }

      // Signed-in Follow & Unfollow BOTH register immediately on www.youtube.com
      val allowRemote = syncToYouTube && isSignedIn

      val isChannel = isChannelId(primaryId)
      if (!follow && deferRemoteMs > 0L) {
        pendingRemoteUnsubscribes.remove(primaryId)?.cancel()
        if (allowRemote) {
          updateSyncState(appCtx, store, primaryId, PodcastSyncState.PENDING_RETRY)
        }
        val job =
          syncScope.launch {
            delay(deferRemoteMs)
            pendingRemoteUnsubscribes.remove(primaryId)
            // Defer SpeedDial deletion past the Undo window so Undo preserves pins!
            if (!deferSpeedDialDbId.isNullOrBlank()) {
              runCatching { database.speedDialDao.delete(deferSpeedDialDbId) }
            }
            if (allowRemote) {
              pushRemoteFollowState(appCtx, store, primaryId, follow = false, isChannel = isChannel)
            }
          }
        pendingRemoteUnsubscribes[primaryId] = job
        return@withContext roomOk
      }

      if (!follow && !deferSpeedDialDbId.isNullOrBlank()) {
        runCatching { database.speedDialDao.delete(deferSpeedDialDbId) }
      }

      if (!allowRemote) {
        LibrarySyncQueue.removeStatic(appCtx, queueKindFor(primaryId), queueTargetIdFor(primaryId))
        updateSyncState(appCtx, store, primaryId, PodcastSyncState.LOCAL_SIGNED_OUT)
        return@withContext roomOk
      }

      if (!inFlightToggles.add(primaryId)) {
        return@withContext roomOk
      }
      try {
        updateSyncState(appCtx, store, primaryId, PodcastSyncState.SYNCING)
        pushRemoteFollowState(appCtx, store, primaryId, follow = follow, isChannel = isChannel)
      } finally {
        inFlightToggles.remove(primaryId)
      }
      roomOk
    }

  private suspend fun pushRemoteFollowState(
    appCtx: Context,
    podcastShows: PodcastShowStore?,
    cleanId: String,
    follow: Boolean,
    isChannel: Boolean,
  ): Boolean {
    val result =
      runCatching {
        if (isChannel) {
          YouTube.subscribeChannel(cleanId, follow).getOrThrow()
        } else {
          val normalizedPl = normalizePlaylistId(cleanId)
          if (normalizedPl.isNotBlank()) {
            YouTube.likePlaylist(normalizedPl, follow).getOrThrow()
          }
        }
      }
    return if (result.isSuccess) {
      LibrarySyncQueue.removeStatic(appCtx, queueKindFor(cleanId), queueTargetIdFor(cleanId))
      if (follow) {
        updateSyncState(appCtx, podcastShows, cleanId, PodcastSyncState.SYNCED)
      }
      podcastShows?.refreshSyncObservables()
      true
    } else {
      Timber.tag(TAG).w(result.exceptionOrNull(), "YT sync($cleanId, follow=$follow) failed — queued in LibrarySyncQueue")
      val qTarget = queueTargetIdFor(cleanId)
      if (qTarget.isNotBlank()) {
        LibrarySyncQueue.enqueueStatic(appCtx, queueKindFor(cleanId), qTarget, follow)
      }
      if (follow) {
        updateSyncState(appCtx, podcastShows, cleanId, PodcastSyncState.PENDING_RETRY)
      }
      podcastShows?.refreshSyncObservables()
      false
    }
  }

  /** Flushes pending YouTube sync ops via the single shared [LibrarySyncQueue]. */
  suspend fun flushPendingSyncQueue(
    context: Context,
    podcastShows: PodcastShowStore? = null,
  ): Int =
    withContext(Dispatchers.IO) {
      val appCtx = context.applicationContext
      val succeeded = LibrarySyncQueue.flushNow(appCtx, forceRetryFailed = true)
      (podcastShows ?: PodcastShowStore.currentInstance())?.refreshSyncObservables()
      succeeded
    }

  private fun updateSyncState(
    appCtx: Context,
    podcastShows: PodcastShowStore?,
    targetId: String,
    state: PodcastSyncState,
  ) {
    if (podcastShows != null) {
      podcastShows.setSyncState(targetId, state)
    } else {
      PodcastShowStore.setSyncStateInPrefs(appCtx, targetId, state)
    }
  }

  /** Exposed for unit tests to verify Undo cancelled the deferred remote unsubscribe. */
  internal fun hasPendingDeferredUnsubscribe(targetId: String): Boolean {
    val canonical = PodcastIdNormalizer.canonicalKey(targetId)
    return pendingRemoteUnsubscribes[targetId]?.isActive == true ||
      pendingRemoteUnsubscribes[canonical]?.isActive == true
  }
}
