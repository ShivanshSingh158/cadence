package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.NewPipeChannelSearchItem
import com.music.innertube.YouTube
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_ALBUM
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_ARTIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_COMMUNITY_PLAYLIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_EPISODE
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_FEATURED_PLAYLIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_PODCAST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_SONG
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_VIDEO
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterPodcasts
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.models.filterYoutubeShorts
import com.music.innertube.pages.SearchRanking
import com.music.innertube.pages.SearchResult
import com.music.innertube.pages.SearchSummaryPage
import com.music.innertube.utils.YouTubeUrlParser
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.DislikedSongsKey
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.constants.HideYoutubeShortsKey
import echo.music.iad1tya.podcast.PodcastContentRepository
import echo.music.iad1tya.ui.screens.search.RecentSearchOpenedStore
import echo.music.iad1tya.utils.AppError
import echo.music.iad1tya.utils.OfflineModeController
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import echo.music.iad1tya.utils.reportException
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchMode {
  MUSIC,
  PODCAST,
}

enum class UnifiedSearchTab(val label: String) {
  ALL("All"),
  SONGS("Songs"),
  ARTISTS("Artists"),
  PODCASTS("Podcasts"),
  EPISODES("Episodes"),
  CHANNELS("Channels"),
  ALBUMS("Albums"),
  PLAYLISTS("Playlists"),
  VIDEOS("Videos"),
  ;

  companion object {
    val MUSIC_TABS = listOf(ALL, SONGS, ARTISTS, ALBUMS, PLAYLISTS, VIDEOS)
    val PODCAST_TABS = listOf(PODCASTS, EPISODES, CHANNELS)

    fun tabsFor(mode: SearchMode): List<UnifiedSearchTab> =
      when (mode) {
        SearchMode.MUSIC -> MUSIC_TABS
        SearchMode.PODCAST -> PODCAST_TABS
      }

    fun modeFor(tab: UnifiedSearchTab): SearchMode =
      if (tab in PODCAST_TABS) SearchMode.PODCAST else SearchMode.MUSIC
  }
}

enum class UnifiedSearchStage {
  IDLE_DISCOVER,
  RECENTS,
  TYPING,
  SUBMITTED,
}

sealed interface SearchTabState {
  data object Idle : SearchTabState
  data object Loading : SearchTabState
  data class Success(
    val items: List<YTItem>,
    val continuation: String? = null,
    val isLoadingMore: Boolean = false,
  ) : SearchTabState
  data object Empty : SearchTabState
  data class Error(val message: String) : SearchTabState
}

data class UnifiedSearchUiState(
  val query: String = "",
  val submittedQuery: String = "",
  val stage: UnifiedSearchStage = UnifiedSearchStage.IDLE_DISCOVER,
  val searchMode: SearchMode = SearchMode.MUSIC,
  val activeTab: UnifiedSearchTab = UnifiedSearchTab.ALL,
  val recentItems: List<YTItem> = emptyList(),
  val querySuggestions: List<String> = emptyList(),
  val typingTopItems: List<YTItem> = emptyList(),
  val typingChannels: List<NewPipeChannelSearchItem> = emptyList(),
  val isTypingLoading: Boolean = false,
  val isFromLink: Boolean = false,
  val tabStates: Map<UnifiedSearchTab, SearchTabState> = emptyMap(),
  val matchedChannels: List<NewPipeChannelSearchItem> = emptyList(),
  val channelsLoading: Boolean = false,
  val channelsError: String? = null,
  val isOffline: Boolean = false,
)

/**
 * Single source of truth for Cadence's unified Music + Podcasts + Channels + Offline search.
 *
 * Concurrency guarantees:
 * - Single `160 ms` debounce (no stacked `100 + 180 ms` delays).
 * - Monotonic [activeGen] token drops every late/out-of-order response (e.g. `"old"` returning
 *   after `"old school"`, or after clearing back to empty and typing `"a"`).
 * - Clearing to empty immediately cancels every in-flight suggestion, channel, preload, and
 *   pagination coroutine.
 * - Explicit [SearchTabState.Error] replaces infinite skeleton shimmers on HTTP errors.
 */
@HiltViewModel
class UnifiedSearchViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
) : ViewModel() {

  private val _uiState = MutableStateFlow(UnifiedSearchUiState())
  val uiState: StateFlow<UnifiedSearchUiState> = _uiState.asStateFlow()

  private val activeGen = AtomicLong(0L)
  private var debounceJob: Job? = null
  private var suggestJob: Job? = null
  private var podcastSuggestJob: Job? = null
  private var preloadJob: Job? = null
  private var submitJob: Job? = null
  private var filterJob: Job? = null
  private var channelLoadJob: Job? = null
  private var loadMoreJob: Job? = null
  private var lastSuggestedItems: List<YTItem> = emptyList()
  private var lastSummaryPage: SearchSummaryPage? = null
  private var lastSummaryQuery: String = ""
  private var allRecentItems: List<YTItem> = emptyList()

  // Instant 0 ms mode-flip caches (Music <-> Podcast/YouTube) for the current session.
  private val channelResultCache = LinkedHashMap<String, List<NewPipeChannelSearchItem>>()
  private val typingChannelCache = LinkedHashMap<String, List<NewPipeChannelSearchItem>>()
  private val typingSuggestionCache = LinkedHashMap<String, List<String>>()
  private val tabStateCache = LinkedHashMap<String, MutableMap<UnifiedSearchTab, SearchTabState>>()

  private fun isPodcastItem(item: YTItem): Boolean =
    when (item) {
      is SongItem -> item.isPodcastEpisode
      is PlaylistItem -> item.isPodcast || item.id.startsWith("UC") || item.id.startsWith("MPSP")
      else -> false
    }

  private fun recentsForMode(mode: SearchMode): List<YTItem> =
    allRecentItems.filter { if (mode == SearchMode.PODCAST) isPodcastItem(it) else !isPodcastItem(it) }

  private fun <V> putBounded(map: LinkedHashMap<String, V>, key: String, value: V, maxSize: Int = 30) {
    map.remove(key)
    map[key] = value
    while (map.size > maxSize) {
      val firstKey = map.keys.firstOrNull() ?: break
      map.remove(firstKey)
    }
  }

  init {
    RecentSearchOpenedStore.ensureLoaded(context)

    viewModelScope.launch {
      combine(
        RecentSearchOpenedStore.entriesFlow,
        RecentSearchOpenedStore.dismissedIdsFlow,
        context.dataStore.data.map { prefs ->
          prefs[DislikedSongsKey]
            .orEmpty()
            .mapNotNull { it.split("||").getOrNull(1)?.trim()?.lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
        },
      ) { opened, dismissed, dislikedTitles ->
        val seen = HashSet<String>()
        val merged = ArrayList<YTItem>(MAX_RECENTS)
        for (item in opened) {
          if (merged.size >= MAX_RECENTS) break
          if (item.id in dismissed) continue
          if (!seen.add(item.id)) continue
          val tLower = item.title.trim().lowercase()
          if (dislikedTitles.isNotEmpty() && tLower in dislikedTitles) continue
          merged.add(item)
        }
        merged
      }.collect { recents ->
        allRecentItems = recents
        _uiState.update { state ->
          state.copy(recentItems = recentsForMode(state.searchMode))
        }
      }
    }

    viewModelScope.launch {
      OfflineModeController.isEffectivelyOffline.collect { offline ->
        _uiState.update { it.copy(isOffline = offline) }
      }
    }
  }

  fun openSearch(initialTab: UnifiedSearchTab = UnifiedSearchTab.ALL) {
    val nextMode = UnifiedSearchTab.modeFor(initialTab)
    _uiState.update { state ->
      val nextStage =
        when {
          state.query.isBlank() -> UnifiedSearchStage.RECENTS
          state.stage == UnifiedSearchStage.SUBMITTED -> UnifiedSearchStage.SUBMITTED
          else -> UnifiedSearchStage.TYPING
        }
      state.copy(
        stage = nextStage,
        searchMode = nextMode,
        activeTab = initialTab,
        recentItems = recentsForMode(nextMode),
        typingTopItems = if (nextMode == SearchMode.PODCAST) emptyList() else state.typingTopItems,
        typingChannels = if (nextMode == SearchMode.MUSIC) emptyList() else state.typingChannels,
        matchedChannels = if (nextMode == SearchMode.MUSIC) emptyList() else state.matchedChannels,
      )
    }
  }

  /** Toggle cleanly between pure Music Search and Podcast/YouTube Search, keeping the current query. */
  fun toggleSearchMode() {
    val current = _uiState.value
    val nextMode = if (current.searchMode == SearchMode.MUSIC) SearchMode.PODCAST else SearchMode.MUSIC
    val nextTab =
      if (nextMode == SearchMode.PODCAST) UnifiedSearchTab.PODCASTS else UnifiedSearchTab.ALL
    val activeQuery =
      if (current.stage == UnifiedSearchStage.SUBMITTED && current.submittedQuery.isNotBlank()) {
        current.submittedQuery.trim()
      } else {
        current.query.trim()
      }
    val qKey = activeQuery.lowercase()

    cancelAllInFlight()
    val gen = activeGen.incrementAndGet()

    // Hydrate instantly from in-memory mode caches (0 ms flip with zero extra network call).
    val cachedTabs = if (qKey.isNotEmpty()) tabStateCache[qKey]?.toMap().orEmpty() else emptyMap()
    val cachedChannels =
      if (nextMode == SearchMode.PODCAST && qKey.isNotEmpty()) channelResultCache[qKey].orEmpty()
      else emptyList()
    val cachedTypingChannels =
      if (nextMode == SearchMode.PODCAST && qKey.isNotEmpty()) typingChannelCache[qKey].orEmpty()
      else emptyList()
    val cachedSuggestions =
      if (qKey.isNotEmpty()) typingSuggestionCache["${nextMode.name}|$qKey"].orEmpty()
      else emptyList()
    val cachedTopItems =
      if (nextMode == SearchMode.MUSIC && qKey.isNotEmpty()) {
        SearchPreloader.suggested(activeQuery)?.items?.filterPodcasts().orEmpty()
      } else {
        emptyList()
      }

    _uiState.update {
      it.copy(
        searchMode = nextMode,
        activeTab = nextTab,
        recentItems = recentsForMode(nextMode),
        querySuggestions = cachedSuggestions,
        typingTopItems = cachedTopItems,
        typingChannels = cachedTypingChannels,
        matchedChannels = cachedChannels,
        channelsLoading = false,
        channelsError = null,
        tabStates = cachedTabs,
      )
    }

    if (activeQuery.isEmpty() || current.isOffline) return

    when (current.stage) {
      UnifiedSearchStage.SUBMITTED -> {
        _uiState.update {
          it.copy(
            query = activeQuery,
            submittedQuery = activeQuery,
            channelsLoading = nextMode == SearchMode.PODCAST && activeQuery.length >= 2 && cachedChannels.isEmpty(),
          )
        }
        if (nextMode == SearchMode.PODCAST && cachedChannels.isEmpty()) {
          loadChannelsForQuery(activeQuery, gen)
        }
        val existing = cachedTabs[nextTab]
        if (existing == null || existing is SearchTabState.Idle || existing is SearchTabState.Loading || existing is SearchTabState.Error) {
          loadTab(activeQuery, nextTab, gen, forceRefresh = false)
        }
      }
      UnifiedSearchStage.TYPING -> {
        val hasWarmTyping =
          if (nextMode == SearchMode.PODCAST) cachedTypingChannels.isNotEmpty() || cachedSuggestions.isNotEmpty()
          else cachedTopItems.isNotEmpty() || cachedSuggestions.isNotEmpty()
        if (!hasWarmTyping) {
          _uiState.update { it.copy(isTypingLoading = true) }
        }
        scheduleTypingFetch(activeQuery, nextMode, gen, immediate = true)
      }
      else -> Unit
    }
  }

  fun dismissToDiscover() {
    cancelAllInFlight()
    activeGen.incrementAndGet()
    lastSuggestedItems = emptyList()
    lastSummaryPage = null
    lastSummaryQuery = ""
    _uiState.update {
      it.copy(
        query = "",
        submittedQuery = "",
        stage = UnifiedSearchStage.IDLE_DISCOVER,
        searchMode = SearchMode.MUSIC,
        activeTab = UnifiedSearchTab.ALL,
        recentItems = recentsForMode(SearchMode.MUSIC),
        querySuggestions = emptyList(),
        typingTopItems = emptyList(),
        typingChannels = emptyList(),
        isTypingLoading = false,
        isFromLink = false,
        tabStates = emptyMap(),
        matchedChannels = emptyList(),
        channelsLoading = false,
        channelsError = null,
      )
    }
  }

  fun clearQuery() {
    cancelAllInFlight()
    activeGen.incrementAndGet()
    lastSuggestedItems = emptyList()
    _uiState.update {
      it.copy(
        query = "",
        submittedQuery = "",
        stage = UnifiedSearchStage.RECENTS,
        querySuggestions = emptyList(),
        typingTopItems = emptyList(),
        typingChannels = emptyList(),
        isTypingLoading = false,
        isFromLink = false,
        tabStates = emptyMap(),
        matchedChannels = emptyList(),
        channelsLoading = false,
        channelsError = null,
      )
    }
  }

  fun onBackFromResultsToRecents() {
    cancelAllInFlight()
    activeGen.incrementAndGet()
    _uiState.update { state ->
      if (state.query.isNotBlank()) {
        state.copy(stage = UnifiedSearchStage.TYPING)
      } else {
        state.copy(stage = UnifiedSearchStage.RECENTS)
      }
    }
  }

  fun onQueryChange(rawQuery: String) {
    val current = _uiState.value
    if (rawQuery == current.query && current.stage != UnifiedSearchStage.IDLE_DISCOVER) return

    if (rawQuery.isBlank()) {
      clearQuery()
      return
    }

    val gen = activeGen.incrementAndGet()
    cancelAllInFlight()

    val trimmed = rawQuery.trim()
    val parsedUrl = YouTubeUrlParser.parse(trimmed)

    _uiState.update {
      it.copy(
        query = rawQuery,
        stage = UnifiedSearchStage.TYPING,
        isTypingLoading = !it.isOffline && trimmed.isNotEmpty(),
        isFromLink = parsedUrl != null,
      )
    }

    if (_uiState.value.isOffline) return

    if (parsedUrl != null) {
      suggestJob =
        viewModelScope.launch {
          val resolved = fetchParsedUrlItem(parsedUrl)
          if (gen != activeGen.get()) return@launch
          _uiState.update {
            it.copy(
              querySuggestions = emptyList(),
              typingTopItems = listOfNotNull(resolved),
              typingChannels = emptyList(),
              isTypingLoading = false,
              isFromLink = true,
            )
          }
        }
      return
    }

    val mode = _uiState.value.searchMode
    scheduleTypingFetch(trimmed, mode, gen, immediate = false)

    if (mode == SearchMode.MUSIC && trimmed.length >= MIN_PRELOAD_LENGTH) {
      preloadJob =
        viewModelScope.launch {
          delay(PRELOAD_AFTER_MS)
          if (gen != activeGen.get()) return@launch
          SearchPreloader.results(trimmed)
        }
    }
  }

  private fun scheduleTypingFetch(
    trimmed: String,
    mode: SearchMode,
    gen: Long,
    immediate: Boolean,
  ) {
    debounceJob =
      viewModelScope.launch {
        if (!immediate) delay(DEBOUNCE_MS)
        if (gen != activeGen.get()) return@launch

        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)

        if (mode == SearchMode.MUSIC) {
          suggestJob =
            launch(Dispatchers.IO) {
              val result = SearchPreloader.suggestions(trimmed)
              if (gen != activeGen.get()) return@launch
              if (result != null) {
                val queries = result.queries.take(5)
                putBounded(typingSuggestionCache, "${mode.name}|${trimmed.lowercase()}", queries, maxSize = 60)
                val filteredItems =
                  result.items
                    .filterPodcasts()
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs)
                lastSuggestedItems = filteredItems
                _uiState.update { state ->
                  if (gen != activeGen.get()) state
                  else {
                    state.copy(
                      querySuggestions = queries,
                      typingTopItems = filteredItems,
                      typingChannels = emptyList(),
                      isTypingLoading = false,
                      isFromLink = false,
                    )
                  }
                }
              } else {
                _uiState.update { state ->
                  if (gen != activeGen.get()) state else state.copy(isTypingLoading = false)
                }
              }
            }
        } else {
          // True standard YouTube suggestions + real YouTube channels (zero YT Music bias).
          suggestJob =
            launch(Dispatchers.IO) {
              val ytSuggestions =
                runCatching { PodcastContentRepository.searchSuggestions(trimmed) }
                  .getOrDefault(emptyList())
                  .take(6)
              if (gen != activeGen.get()) return@launch
              putBounded(typingSuggestionCache, "${mode.name}|${trimmed.lowercase()}", ytSuggestions, maxSize = 60)
              _uiState.update { state ->
                if (gen != activeGen.get()) state
                else {
                  state.copy(
                    querySuggestions = ytSuggestions,
                    typingTopItems = emptyList(),
                    isTypingLoading = false,
                    isFromLink = false,
                  )
                }
              }
            }

          if (trimmed.length >= 2) {
            podcastSuggestJob =
              launch(Dispatchers.IO) {
                val cached = typingChannelCache[trimmed.lowercase()]
                val found =
                  cached
                    ?: runCatching { PodcastContentRepository.searchChannels(trimmed) }
                      .getOrDefault(emptyList())
                      .filter { PodcastContentRepository.matchesChannelQuery(it.name, trimmed) }
                      .take(6)
                      .also { list ->
                        if (list.isNotEmpty()) putBounded(typingChannelCache, trimmed.lowercase(), list, maxSize = 40)
                      }
                if (gen != activeGen.get()) return@launch
                _uiState.update { state ->
                  if (gen != activeGen.get()) state else state.copy(typingChannels = found, isTypingLoading = false)
                }
              }
          }
        }
      }
  }

  /** Used by deep-link `search/{query}` aliases and Voice Search. */
  fun seedExternalQuery(rawQuery: String, initialTab: UnifiedSearchTab = UnifiedSearchTab.ALL) {
    val clean = rawQuery.trim()
    if (clean.isEmpty()) {
      openSearch(initialTab)
      return
    }
    _uiState.update { it.copy(query = clean, activeTab = initialTab) }
    submitSearch(clean, initialTab)
  }

  fun submitSearch(
    rawQuery: String = _uiState.value.query,
    targetTab: UnifiedSearchTab = _uiState.value.activeTab,
  ) {
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) return

    val current = _uiState.value
    // Guard against double-Enter spamming duplicate requests for the same active query & tab.
    if (
      current.stage == UnifiedSearchStage.SUBMITTED &&
        current.submittedQuery.equals(trimmed, ignoreCase = true) &&
        current.activeTab == targetTab &&
        current.tabStates[targetTab] is SearchTabState.Loading
    ) {
      return
    }

    val nextMode = UnifiedSearchTab.modeFor(targetTab)
    val sameQuery = current.submittedQuery.equals(trimmed, ignoreCase = true)
    if (sameQuery && current.stage == UnifiedSearchStage.SUBMITTED && current.searchMode == nextMode) {
      selectTab(targetTab)
      return
    }

    val gen = activeGen.incrementAndGet()
    cancelAllInFlight()

    val preservedSuggested =
      if (nextMode == SearchMode.MUSIC && current.query.trim().equals(trimmed, ignoreCase = true)) {
        lastSuggestedItems
      } else if (nextMode == SearchMode.MUSIC) {
        SearchPreloader.suggested(trimmed)?.items?.filterPodcasts().orEmpty()
      } else {
        emptyList()
      }
    lastSuggestedItems = preservedSuggested

    val qKey = trimmed.lowercase()
    val cachedTabs = tabStateCache[qKey]?.toMap().orEmpty()
    val cachedChannels =
      if (nextMode == SearchMode.PODCAST) channelResultCache[qKey].orEmpty() else emptyList()

    _uiState.update {
      it.copy(
        query = trimmed,
        submittedQuery = trimmed,
        stage = UnifiedSearchStage.SUBMITTED,
        searchMode = nextMode,
        activeTab = targetTab,
        recentItems = recentsForMode(nextMode),
        tabStates = cachedTabs,
        matchedChannels =
          when {
            nextMode != SearchMode.PODCAST -> emptyList()
            cachedChannels.isNotEmpty() -> cachedChannels
            it.query.trim().equals(trimmed, ignoreCase = true) -> it.matchedChannels
            else -> emptyList()
          },
        channelsLoading = nextMode == SearchMode.PODCAST && !it.isOffline && trimmed.length >= 2 && cachedChannels.isEmpty(),
        channelsError = null,
      )
    }

    if (_uiState.value.isOffline) return

    if (nextMode == SearchMode.PODCAST && cachedChannels.isEmpty()) {
      loadChannelsForQuery(trimmed, gen)
    }
    if (cachedTabs[targetTab] !is SearchTabState.Success) {
      loadTab(trimmed, targetTab, gen, forceRefresh = false)
    }
    if (nextMode == SearchMode.MUSIC && targetTab != UnifiedSearchTab.ALL && cachedTabs[UnifiedSearchTab.ALL] !is SearchTabState.Success) {
      loadTab(trimmed, UnifiedSearchTab.ALL, gen, forceRefresh = false)
    }
  }

  fun selectTab(tab: UnifiedSearchTab) {
    val state = _uiState.value
    if (state.activeTab == tab && state.tabStates[tab] != null && state.tabStates[tab] !is SearchTabState.Idle) {
      return
    }
    _uiState.update { it.copy(activeTab = tab) }
    val q = state.submittedQuery.trim()
    if (state.stage != UnifiedSearchStage.SUBMITTED || q.isEmpty() || state.isOffline) return

    val gen = activeGen.get()
    val existing = state.tabStates[tab]
    if (tab == UnifiedSearchTab.CHANNELS) {
      if (state.matchedChannels.isEmpty() && !state.channelsLoading) {
        loadChannelsForQuery(q, gen)
      }
      return
    }
    if (existing == null || existing is SearchTabState.Idle) {
      loadTab(q, tab, gen, forceRefresh = false)
    }
  }

  fun retryActiveTab() {
    val state = _uiState.value
    val q = state.submittedQuery.trim()
    if (q.isEmpty()) return
    val gen = activeGen.get()
    if (state.activeTab == UnifiedSearchTab.CHANNELS) {
      loadChannelsForQuery(q, gen)
    } else {
      loadTab(q, state.activeTab, gen, forceRefresh = true)
    }
  }

  fun loadMore() {
    val state = _uiState.value
    val tab = state.activeTab
    val q = state.submittedQuery.trim()
    if (q.isEmpty() || tab == UnifiedSearchTab.ALL || tab == UnifiedSearchTab.CHANNELS || tab == UnifiedSearchTab.PLAYLISTS) {
      return
    }
    val tabState = state.tabStates[tab] as? SearchTabState.Success ?: return
    val cont = tabState.continuation ?: return
    if (tabState.isLoadingMore) return

    val gen = activeGen.get()
    loadMoreJob?.cancel()
    setTabState(tab, tabState.copy(isLoadingMore = true))

    loadMoreJob =
      viewModelScope.launch(Dispatchers.IO) {
        val result = YouTube.searchContinuation(cont).getOrNull()
        if (gen != activeGen.get()) return@launch
        if (result == null) {
          setTabState(tab, tabState.copy(isLoadingMore = false, continuation = null))
          return@launch
        }
        val filtered = filterItems(result.items, includeVideos = tab == UnifiedSearchTab.VIDEOS)
        setTabState(
          tab,
          SearchTabState.Success(
            items = (tabState.items + filtered).distinctBy { it.id },
            continuation = result.continuation,
            isLoadingMore = false,
          ),
        )
      }
  }

  private fun loadChannelsForQuery(query: String, gen: Long) {
    if (query.length < 2) return
    val qKey = query.trim().lowercase()
    channelResultCache[qKey]?.let { cached ->
      if (cached.isNotEmpty()) {
        _uiState.update {
          it.copy(matchedChannels = cached, channelsLoading = false, channelsError = null)
        }
        return
      }
    }
    channelLoadJob?.cancel()
    _uiState.update { it.copy(channelsLoading = true, channelsError = null) }
    channelLoadJob =
      viewModelScope.launch(Dispatchers.IO) {
        try {
          val channels =
            PodcastContentRepository.searchChannels(query)
              .filter { PodcastContentRepository.matchesChannelQuery(it.name, query) }
              .take(10)
          if (channels.isNotEmpty()) {
            putBounded(channelResultCache, qKey, channels, maxSize = 40)
          }
          if (gen != activeGen.get()) return@launch
          _uiState.update {
            if (gen != activeGen.get()) it
            else it.copy(matchedChannels = channels, channelsLoading = false, channelsError = null)
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (e: Exception) {
          if (gen != activeGen.get()) return@launch
          reportException(e)
          _uiState.update {
            if (gen != activeGen.get()) it
            else it.copy(channelsLoading = false, channelsError = AppError.from(e).userMessage)
          }
        }
      }
  }

  private fun loadTab(
    query: String,
    tab: UnifiedSearchTab,
    gen: Long,
    forceRefresh: Boolean,
  ) {
    if (tab == UnifiedSearchTab.CHANNELS) return

    if (tab == UnifiedSearchTab.ALL) {
      submitJob?.cancel()
      submitJob =
        viewModelScope.launch(Dispatchers.IO) {
          // Serve cached summary immediately if fresh and matching.
          if (!forceRefresh && lastSummaryQuery.equals(query, ignoreCase = true) && lastSummaryPage != null) {
            val blended = blendAll(query, lastSummaryPage!!)
            setTabState(tab, if (blended.isEmpty()) SearchTabState.Empty else SearchTabState.Success(blended))
            return@launch
          }
          setTabState(tab, SearchTabState.Loading)
          try {
            val deferred = SearchPreloader.results(query)
            if (!deferred.isCompleted && lastSuggestedItems.isNotEmpty()) {
              val preview = filterItems(lastSuggestedItems, includeVideos = false)
              if (preview.isNotEmpty() && gen == activeGen.get()) {
                setTabState(tab, SearchTabState.Success(preview))
              }
            }
            deferred
              .await()
              .onSuccess { summary ->
                if (gen != activeGen.get()) return@onSuccess
                lastSummaryQuery = query
                lastSummaryPage = summary
                val blended = blendAll(query, summary)
                setTabState(
                  tab,
                  if (blended.isEmpty()) SearchTabState.Empty else SearchTabState.Success(blended),
                )
              }
              .onFailure { err ->
                if (err is CancellationException) throw err
                if (gen != activeGen.get()) return@onFailure
                reportException(err)
                val fallback = filterItems(lastSuggestedItems, includeVideos = false)
                if (fallback.isNotEmpty()) {
                  setTabState(tab, SearchTabState.Success(fallback))
                } else {
                  setTabState(tab, SearchTabState.Error(AppError.from(err).userMessage))
                }
              }
          } catch (ce: CancellationException) {
            throw ce
          } catch (e: Exception) {
            if (gen != activeGen.get()) return@launch
            reportException(e)
            setTabState(tab, SearchTabState.Error(AppError.from(e).userMessage))
          }
        }
      return
    }

    filterJob?.cancel()
    filterJob =
      viewModelScope.launch(Dispatchers.IO) {
        if (tab == UnifiedSearchTab.PLAYLISTS) {
          val cacheKey = "PLAYLISTS_MERGED"
          if (!forceRefresh) {
            SearchPreloader.cachedFilterResult(query, cacheKey)?.let { cached ->
              val items = filterItems(cached.items, includeVideos = false)
              setTabState(
                tab,
                if (items.isEmpty()) SearchTabState.Empty else SearchTabState.Success(items, cached.continuation),
              )
              return@launch
            }
          }
          setTabState(tab, SearchTabState.Loading)
          try {
            val (communityRes, featuredRes) =
              coroutineScope {
                val c = async { YouTube.search(query, FILTER_COMMUNITY_PLAYLIST) }
                val f = async { YouTube.search(query, FILTER_FEATURED_PLAYLIST) }
                c.await() to f.await()
              }
            if (gen != activeGen.get()) return@launch
            val combinedErr = communityRes.exceptionOrNull() ?: featuredRes.exceptionOrNull()
            val merged =
              (featuredRes.getOrNull()?.items.orEmpty() + communityRes.getOrNull()?.items.orEmpty())
                .distinctBy { it.id }
            if (merged.isEmpty() && communityRes.isFailure && featuredRes.isFailure && combinedErr != null) {
              if (combinedErr is CancellationException) throw combinedErr
              reportException(combinedErr)
              setTabState(tab, SearchTabState.Error(AppError.from(combinedErr).userMessage))
              return@launch
            }
            SearchPreloader.putFilterResult(query, cacheKey, SearchResult(merged, null))
            val items = filterItems(merged, includeVideos = false)
            setTabState(tab, if (items.isEmpty()) SearchTabState.Empty else SearchTabState.Success(items))
          } catch (ce: CancellationException) {
            throw ce
          } catch (e: Exception) {
            if (gen != activeGen.get()) return@launch
            reportException(e)
            setTabState(tab, SearchTabState.Error(AppError.from(e).userMessage))
          }
          return@launch
        }

        val ytFilter = tab.toSearchFilter() ?: return@launch
        if (!forceRefresh) {
          SearchPreloader.cachedFilterResult(query, ytFilter.value)?.let { cached ->
            val items = filterItems(cached.items, includeVideos = tab == UnifiedSearchTab.VIDEOS)
            setTabState(
              tab,
              if (items.isEmpty()) SearchTabState.Empty else SearchTabState.Success(items, cached.continuation),
            )
            return@launch
          }
        }

        setTabState(tab, SearchTabState.Loading)
        YouTube.search(query, ytFilter)
          .onSuccess { res ->
            if (gen != activeGen.get()) return@onSuccess
            SearchPreloader.putFilterResult(query, ytFilter.value, res)
            val items = filterItems(res.items.distinctBy { it.id }, includeVideos = tab == UnifiedSearchTab.VIDEOS)
            setTabState(
              tab,
              if (items.isEmpty()) SearchTabState.Empty
              else SearchTabState.Success(items, res.continuation),
            )
          }
          .onFailure { err ->
            if (err is CancellationException) throw err
            if (gen != activeGen.get()) return@onFailure
            reportException(err)
            setTabState(tab, SearchTabState.Error(AppError.from(err).userMessage))
          }
      }
  }

  private suspend fun blendAll(query: String, summary: SearchSummaryPage): List<YTItem> {
    val hideExplicit = context.dataStore.get(HideExplicitKey, false)
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
    val allowedSummary =
      summary
        .filterExplicit(hideExplicit)
        .filterVideoSongs(hideVideoSongs)
        .filterYoutubeShorts(hideYoutubeShorts)
    val allowedSuggested =
      lastSuggestedItems
        .filterExplicit(hideExplicit)
        .filterVideoSongs(hideVideoSongs)
        .filterYoutubeShorts(hideYoutubeShorts)
    return SearchRanking.blendTopResults(
      query = query,
      suggestedItems = allowedSuggested,
      summary = allowedSummary,
      maxPlaylistsInAll = 3,
    ).filterPodcasts()
  }

  private suspend fun filterItems(items: List<YTItem>, includeVideos: Boolean): List<YTItem> {
    val hideExplicit = context.dataStore.get(HideExplicitKey, false)
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
    return items
      .filterExplicit(hideExplicit)
      .let { if (includeVideos) it else it.filterVideoSongs(hideVideoSongs) }
      .filterYoutubeShorts(hideYoutubeShorts)
  }

  private fun setTabState(tab: UnifiedSearchTab, tabState: SearchTabState) {
    val qKey = _uiState.value.submittedQuery.trim().lowercase()
    if (qKey.isNotEmpty() && (tabState is SearchTabState.Success || tabState is SearchTabState.Empty)) {
      val map = tabStateCache.getOrPut(qKey) { mutableMapOf() }
      map[tab] = tabState
      while (tabStateCache.size > 25) {
        val oldest = tabStateCache.keys.firstOrNull() ?: break
        tabStateCache.remove(oldest)
      }
    }
    _uiState.update { it.copy(tabStates = it.tabStates + (tab to tabState)) }
  }

  private fun cancelAllInFlight() {
    debounceJob?.cancel()
    suggestJob?.cancel()
    podcastSuggestJob?.cancel()
    preloadJob?.cancel()
    submitJob?.cancel()
    filterJob?.cancel()
    channelLoadJob?.cancel()
    loadMoreJob?.cancel()
  }

  private suspend fun fetchParsedUrlItem(parsedUrl: YouTubeUrlParser.ParsedUrl): YTItem? =
    try {
      when (parsedUrl) {
        is YouTubeUrlParser.ParsedUrl.Video -> YouTube.queue(listOf(parsedUrl.id)).getOrNull()?.firstOrNull()
        is YouTubeUrlParser.ParsedUrl.Artist -> YouTube.artist(parsedUrl.id).getOrNull()?.artist
      }
    } catch (ce: CancellationException) {
      throw ce
    } catch (_: Exception) {
      null
    }

  private fun UnifiedSearchTab.toSearchFilter(): YouTube.SearchFilter? =
    when (this) {
      UnifiedSearchTab.SONGS -> FILTER_SONG
      UnifiedSearchTab.ARTISTS -> FILTER_ARTIST
      UnifiedSearchTab.PODCASTS -> FILTER_PODCAST
      UnifiedSearchTab.EPISODES -> FILTER_EPISODE
      UnifiedSearchTab.ALBUMS -> FILTER_ALBUM
      UnifiedSearchTab.VIDEOS -> FILTER_VIDEO
      UnifiedSearchTab.ALL, UnifiedSearchTab.CHANNELS, UnifiedSearchTab.PLAYLISTS -> null
    }

  private companion object {
    const val DEBOUNCE_MS = 160L
    const val PRELOAD_AFTER_MS = 350L
    const val MIN_PRELOAD_LENGTH = 3
    const val MAX_RECENTS = 25
  }
}
