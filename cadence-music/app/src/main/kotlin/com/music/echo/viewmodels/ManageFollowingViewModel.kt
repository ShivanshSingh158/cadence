package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.HiddenPodcastChannelEntity
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.podcast.PodcastFollowRepository
import echo.music.iad1tya.podcast.PodcastYouTubeSyncManager
import echo.music.iad1tya.podcast.YouTubeSubCandidate
import echo.music.iad1tya.ui.screens.library.LibraryClassifier
import echo.music.iad1tya.utils.PodcastShowStore
import echo.music.iad1tya.utils.PodcastSyncState
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ManageFollowingTab(val label: String) {
  FOLLOWING("Following"),
  CHOICES("Choices & Hidden"),
  YOUTUBE_SYNC("YouTube Sync"),
}

data class ManagedFollowItem(
  val targetId: String,
  val dbId: String,
  val name: String,
  val thumbnailUrl: String?,
  val isChannel: Boolean,
  val isNotifyEnabled: Boolean,
  val defaultPlayNext: Boolean,
  val syncState: PodcastSyncState,
)

data class ManageFollowingUiState(
  val activeTab: ManageFollowingTab = ManageFollowingTab.FOLLOWING,
  val searchQuery: String = "",
  val followedItems: List<ManagedFollowItem> = emptyList(),
  val hiddenChannels: List<HiddenPodcastChannelEntity> = emptyList(),
  val blockedTopics: Set<String> = PodcastShowStore.DEFAULT_BLOCKED_TOPICS,
  val podcastRegionOverride: String = PodcastShowStore.REGION_AUTO,
  val preferredLanguage: String = "both",
  val selectionMode: Boolean = false,
  val selectedIds: Set<String> = emptySet(),
  val isSignedIn: Boolean = false,
  val syncUnfollowsToYouTube: Boolean = true,
  val lastYtSyncMs: Long = 0L,
  val pendingSyncCount: Int = 0,
  val isSyncing: Boolean = false,
  val syncMessage: String? = null,
  val ytCandidates: List<YouTubeSubCandidate> = emptyList(),
  val checkedCandidateIds: Set<String> = emptySet(),
  val isImportingCandidates: Boolean = false,
)

@HiltViewModel
class ManageFollowingViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  private val podcastShowStore: PodcastShowStore,
) : ViewModel() {

  private val _uiState =
    MutableStateFlow(
      ManageFollowingUiState(
        isSignedIn = !YouTube.cookie.isNullOrBlank(),
        syncUnfollowsToYouTube = podcastShowStore.syncUnfollowsToYouTube.value,
        lastYtSyncMs = podcastShowStore.lastYtSyncMs.value,
        pendingSyncCount = podcastShowStore.pendingSyncCount.value,
      ),
    )
  val uiState: StateFlow<ManageFollowingUiState> = _uiState.asStateFlow()

  // Local revision bump for non-Flow SharedPreferences edits (notify / queue default).
  private val prefRevision = MutableStateFlow(0)

  init {
    podcastShowStore.refreshSyncObservables()
    viewModelScope.launch(Dispatchers.IO) {
      PodcastFollowRepository.ensureHydrated(context, database, podcastShowStore)
    }
    viewModelScope.launch(Dispatchers.IO) {
      combine(
        database.playlistsByCreateDateAsc(),
        combine(
          podcastShowStore.knownShowTypeIds,
          PodcastFollowRepository.followedKeys,
          echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel,
        ) { typeIds, followedKeys, links -> Triple(typeIds, followedKeys, links) },
        database.podcastIntelligenceDao.observeHiddenChannels(),
        podcastShowStore.preferredLanguage,
        combine(
          podcastShowStore.syncStates,
          podcastShowStore.syncUnfollowsToYouTube,
          podcastShowStore.lastYtSyncMs,
          podcastShowStore.pendingSyncCount,
          podcastShowStore.defaultPlayNextMap,
        ) { states, syncUnsubs, lastSync, pending, queueDefaults ->
          SyncSnapshot(states, syncUnsubs, lastSync, pending, queueDefaults)
        },
      ) { playlists, idTriple, hidden, lang, syncSnap ->
        val (typeIds, followedKeys, links) = idTriple
        val showTypeSet = typeIds + followedKeys
        val seenPrimary = HashSet<String>()
        val managed =
          playlists
            .filter { pl -> isFollowedPodcast(pl, showTypeSet) }
            .sortedByDescending { pl ->
              val raw = pl.playlist.browseId?.takeIf(String::isNotBlank) ?: pl.id
              if (echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(raw)) 1 else 0
            }
            .mapNotNull { pl ->
              val rawTarget = pl.playlist.browseId?.takeIf(String::isNotBlank) ?: pl.id
              val canonical = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(rawTarget)
              val linkedUc = echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(canonical, links)
              val primaryId = linkedUc ?: canonical
              if (primaryId.isBlank() || !seenPrimary.add(primaryId)) return@mapNotNull null
              val isChannel = echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(primaryId)
              val defaultSync =
                if (!YouTube.cookie.isNullOrBlank()) {
                  syncSnap.states[primaryId] ?: PodcastSyncState.PENDING_RETRY
                } else {
                  PodcastSyncState.LOCAL_SIGNED_OUT
                }
              ManagedFollowItem(
                targetId = primaryId,
                dbId = pl.id,
                name = pl.playlist.name.ifBlank { primaryId },
                thumbnailUrl = pl.playlist.thumbnailUrl ?: pl.thumbnails.firstOrNull(),
                isChannel = isChannel,
                isNotifyEnabled = podcastShowStore.isNotifyEnabled(primaryId),
                defaultPlayNext = syncSnap.queueDefaults[primaryId] ?: podcastShowStore.isDefaultPlayNext(primaryId),
                syncState = defaultSync,
              )
            }
            .sortedWith(compareByDescending<ManagedFollowItem> { it.isChannel }.thenBy { it.name.lowercase() })

        Triple(managed, hidden, lang) to syncSnap
      }.collect { (data, syncSnap) ->
        val (managed, hidden, lang) = data
        val validIds = managed.map { it.targetId }.toHashSet()
        _uiState.update { state ->
          state.copy(
            followedItems = managed,
            hiddenChannels = hidden,
            blockedTopics = podcastShowStore.blockedTopics.value,
            podcastRegionOverride = podcastShowStore.podcastRegionOverride.value,
            preferredLanguage = lang,
            selectedIds = state.selectedIds.filter { it in validIds }.toSet(),
            isSignedIn = !YouTube.cookie.isNullOrBlank(),
            syncUnfollowsToYouTube = syncSnap.syncUnsubs,
            lastYtSyncMs = syncSnap.lastSyncMs,
            pendingSyncCount = syncSnap.pendingCount,
          )
        }
      }
    }
  }

  fun refreshAuthState() {
    podcastShowStore.refreshSyncObservables()
    _uiState.update { it.copy(isSignedIn = !YouTube.cookie.isNullOrBlank()) }
  }

  private fun isFollowedPodcast(pl: Playlist, showIds: Set<String>): Boolean {
    if (pl.playlist.bookmarkedAt == null) return false
    return LibraryClassifier.isPodcastShow(pl.playlist, showIds)
  }

  fun selectTab(tab: ManageFollowingTab) {
    _uiState.update { it.copy(activeTab = tab, syncMessage = null) }
    if (
      tab == ManageFollowingTab.YOUTUBE_SYNC &&
        _uiState.value.isSignedIn &&
        _uiState.value.ytCandidates.isEmpty() &&
        !_uiState.value.isSyncing
    ) {
      syncWithYouTube()
    }
  }

  fun updateSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun toggleSelectionMode() {
    _uiState.update { state ->
      val next = !state.selectionMode
      state.copy(selectionMode = next, selectedIds = if (next) state.selectedIds else emptySet())
    }
  }

  fun toggleItemSelection(targetId: String) {
    _uiState.update { state ->
      val next =
        if (targetId in state.selectedIds) state.selectedIds - targetId
        else state.selectedIds + targetId
      state.copy(selectedIds = next)
    }
  }

  fun toggleNotify(targetId: String) {
    val current = podcastShowStore.isNotifyEnabled(targetId)
    podcastShowStore.setNotifyEnabled(targetId, !current)
    prefRevision.update { it + 1 }
  }

  fun toggleDefaultPlayNext(targetId: String) {
    val current = podcastShowStore.isDefaultPlayNext(targetId)
    podcastShowStore.setDefaultPlayNext(targetId, !current)
    prefRevision.update { it + 1 }
  }

  fun setPreferredLanguage(lang: String) {
    podcastShowStore.setPreferredLanguage(lang)
  }

  fun toggleSyncUnfollows(enabled: Boolean) {
    podcastShowStore.setSyncUnfollowsToYouTube(enabled)
  }

  fun unfollowWithUndo(item: ManagedFollowItem) {
    viewModelScope.launch(Dispatchers.IO) {
      PodcastFollowRepository.setFollowing(
        context = context,
        database = database,
        podcastShows = podcastShowStore,
        targetId = item.targetId,
        follow = false,
        displayName = item.name,
        thumbnailUrl = item.thumbnailUrl,
        syncToYouTube = _uiState.value.syncUnfollowsToYouTube,
        deferRemoteMs = UNDO_WINDOW_MS,
        deferSpeedDialDbId = item.dbId,
      )
    }
  }

  fun undoUnfollow(items: List<ManagedFollowItem>) {
    viewModelScope.launch(Dispatchers.IO) {
      items.forEach { item ->
        PodcastFollowRepository.setFollowing(
          context = context,
          database = database,
          podcastShows = podcastShowStore,
          targetId = item.targetId,
          follow = true,
          displayName = item.name,
          thumbnailUrl = item.thumbnailUrl,
          syncToYouTube = true,
        )
      }
    }
  }

  fun bulkUnfollowSelected(): List<ManagedFollowItem> {
    val ids = _uiState.value.selectedIds
    val removed = _uiState.value.followedItems.filter { it.targetId in ids }
    if (removed.isEmpty()) return emptyList()
    _uiState.update { it.copy(selectionMode = false, selectedIds = emptySet()) }
    viewModelScope.launch(Dispatchers.IO) {
      removed.forEach { item ->
        PodcastFollowRepository.setFollowing(
          context = context,
          database = database,
          podcastShows = podcastShowStore,
          targetId = item.targetId,
          follow = false,
          displayName = item.name,
          thumbnailUrl = item.thumbnailUrl,
          syncToYouTube = _uiState.value.syncUnfollowsToYouTube,
          deferRemoteMs = UNDO_WINDOW_MS,
          deferSpeedDialDbId = item.dbId,
        )
      }
    }
    return removed
  }

  fun unhideChannel(channelKey: String) {
    viewModelScope.launch(Dispatchers.IO) {
      database.podcastIntelligenceDao.unhideChannel(channelKey)
    }
  }

  fun unhideAllChannels() {
    val keys = _uiState.value.hiddenChannels.map { it.channelKey }
    if (keys.isEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
      keys.forEach { database.podcastIntelligenceDao.unhideChannel(it) }
    }
  }

  fun syncWithYouTube() {
    if (_uiState.value.isSyncing) return
    viewModelScope.launch(Dispatchers.IO) {
      _uiState.update { it.copy(isSyncing = true, syncMessage = null) }
      val followedIds = PodcastFollowRepository.followedKeys.value + _uiState.value.followedItems.map { it.targetId }.toSet()
      val result =
        PodcastYouTubeSyncManager.syncOfficialPodcastShowsAndFetchCandidates(
          context = context,
          database = database,
          podcastShows = podcastShowStore,
          followedIds = followedIds,
        )
      val prechecked =
        result.candidates.filter { it.isLikelyPodcast }.map { it.channelId }.toSet()
      val message =
        result.errorMessage
          ?: buildString {
            if (result.importedShowCount > 0) append("Imported ${result.importedShowCount} show(s)")
            if (result.flushedPendingCount > 0) {
              if (isNotEmpty()) append(" · ")
              append("Synced ${result.flushedPendingCount} pending change(s)")
            }
            if (isEmpty()) append("Up to date with YouTube")
          }
      _uiState.update {
        it.copy(
          isSyncing = false,
          ytCandidates = result.candidates,
          checkedCandidateIds = prechecked,
          syncMessage = message,
          lastYtSyncMs = podcastShowStore.lastYtSyncMs.value,
          pendingSyncCount = podcastShowStore.pendingSyncCount.value,
        )
      }
    }
  }

  fun toggleCandidate(channelId: String) {
    _uiState.update { state ->
      val next =
        if (channelId in state.checkedCandidateIds) state.checkedCandidateIds - channelId
        else state.checkedCandidateIds + channelId
      state.copy(checkedCandidateIds = next)
    }
  }

  fun selectAllCandidates(selectAll: Boolean) {
    _uiState.update { state ->
      state.copy(
        checkedCandidateIds =
          if (selectAll) state.ytCandidates.map { it.channelId }.toSet() else emptySet(),
      )
    }
  }

  fun importCheckedCandidates() {
    val state = _uiState.value
    if (state.isImportingCandidates) return
    val chosen = state.ytCandidates.filter { it.channelId in state.checkedCandidateIds }
    if (chosen.isEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
      _uiState.update { it.copy(isImportingCandidates = true) }
      val imported =
        PodcastYouTubeSyncManager.importSelectedChannels(
          context = context,
          database = database,
          podcastShows = podcastShowStore,
          selected = chosen,
        )
      val chosenIds = chosen.map { it.channelId }.toHashSet()
      _uiState.update {
        it.copy(
          isImportingCandidates = false,
          ytCandidates = it.ytCandidates.filterNot { c -> c.channelId in chosenIds },
          checkedCandidateIds = emptySet(),
          syncMessage = "Added $imported channel(s) to Following",
        )
      }
    }
  }

  fun addBlockedTopic(topic: String) {
    podcastShowStore.addBlockedTopic(topic)
    _uiState.update { it.copy(blockedTopics = podcastShowStore.blockedTopics.value) }
  }

  fun removeBlockedTopic(topic: String) {
    podcastShowStore.removeBlockedTopic(topic)
    _uiState.update { it.copy(blockedTopics = podcastShowStore.blockedTopics.value) }
  }

  fun resetBlockedTopics() {
    podcastShowStore.resetBlockedTopicsToDefault()
    _uiState.update { it.copy(blockedTopics = podcastShowStore.blockedTopics.value) }
  }

  fun setPodcastRegionOverride(region: String) {
    podcastShowStore.setPodcastRegionOverride(region)
    _uiState.update { it.copy(podcastRegionOverride = podcastShowStore.podcastRegionOverride.value) }
  }

  fun retryPendingSync() {
    viewModelScope.launch(Dispatchers.IO) {
      PodcastFollowRepository.flushPendingSyncQueue(context, podcastShowStore)
    }
  }

  private data class SyncSnapshot(
    val states: Map<String, PodcastSyncState>,
    val syncUnsubs: Boolean,
    val lastSyncMs: Long,
    val pendingCount: Int,
    val queueDefaults: Map<String, Boolean>,
  )

  private companion object {
    const val UNDO_WINDOW_MS = 4_000L
  }
}
