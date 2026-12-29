package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.Album
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.pages.SearchRanking
import com.music.innertube.utils.YouTubeUrlParser
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.DislikedSongsKey
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.SearchHistory
import echo.music.iad1tya.ui.screens.search.RecentSearchOpenedStore
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OnlineSearchSuggestionViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  database: MusicDatabase,
) : ViewModel() {
  val query = MutableStateFlow("")
  private val _viewState = MutableStateFlow(SearchSuggestionViewState())
  val viewState = _viewState.asStateFlow()

  // Before init, which may use them at once.
  @Volatile private var newest = ""
  private var asked = 0
  private var shown = 0
  private val running = ArrayDeque<Job>()
  private var suggestDebounceJob: Job? = null
  private var preload: Job? = null

  init {
    RecentSearchOpenedStore.ensureLoaded(context)
    viewModelScope.launch {
      combine(query, context.dataStore.data.map { it[DislikedSongsKey].orEmpty() }) { q, disliked ->
          q to
            disliked
              .mapNotNull { it.split("||").getOrNull(1)?.trim()?.lowercase() }
              .filter { it.isNotBlank() }
              .toSet()
        }
        .flatMapLatest { (query, dislikedTitles) ->
          newest = query
          if (query.isEmpty()) {
            // Strictly manual Search Recents: only Songs, Artists, Albums & Playlists the user
            // tapped/opened from Search. Autoplayed/background playback events are never shown.
            combine(
              RecentSearchOpenedStore.entriesFlow,
              RecentSearchOpenedStore.dismissedIdsFlow,
            ) { opened, dismissed ->
              val seen = HashSet<String>()
              val merged = ArrayList<YTItem>(MAX_RECENTS)
              for (item in opened) {
                if (merged.size >= MAX_RECENTS) break
                if (item.id in dismissed) continue
                if (!seen.add(item.id)) continue
                val tLower = item.title.trim().lowercase()
                if (dislikedTitles.isNotEmpty() && dislikedTitles.any { d -> d == tLower }) {
                  continue
                }
                merged.add(item)
              }
              SearchSuggestionViewState(recentItems = merged)
            }
          } else {
            val parsedUrl = YouTubeUrlParser.parse(query)
            if (parsedUrl != null) {
              // What was asked for before the link must not replace what it points to.
              shown = ++asked
              preload?.cancel()
              flowOf(
                SearchSuggestionViewState(
                  items = listOfNotNull(fetchParsedUrlItem(parsedUrl)),
                  isFromLink = true,
                ),
              )
            } else {
              suggest(query)
              emptyFlow()
            }
          }
        }
        .collect { _viewState.value = it }
    }
  }

  /**
   * Asks for the suggestions of [query] after a crisp [SUGGEST_DEBOUNCE_MS] pause so rapid typing
   * doesn't spam YouTube Music API on every keystroke. Empty queries (Recents) and pasted URLs
   * bypass this path and remain instant.
   */
  private fun suggest(query: String) {
    suggestDebounceJob?.cancel()
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return

    suggestDebounceJob =
      viewModelScope.launch {
        delay(SUGGEST_DEBOUNCE_MS)
        val number = ++asked
        running.removeAll { !it.isActive }
        while (running.size >= MAX_RUNNING) running.removeFirst().cancel()
        running +=
          viewModelScope.launch {
            val result = SearchPreloader.suggestions(trimmed) ?: return@launch
            // Nothing for these letters: what was found for the ones before stays.
            if (
              number < shown ||
                newest.isEmpty() ||
                (result.items.isEmpty() && result.queries.isEmpty() && trimmed != newest.trim())
            ) {
              return@launch
            }
            shown = number
            // Show YouTube Music's autocomplete query suggestions (e.g. "kya baat ae", "ifyk jaggi")
            // AND recommended items in exact YouTube Music order.
            _viewState.value =
              SearchSuggestionViewState(
                suggestions = result.queries.take(4),
                items =
                  result.items
                    .filterExplicit(context.dataStore.get(HideExplicitKey, false))
                    .filterVideoSongs(context.dataStore.get(HideVideoSongsKey, false)),
              )
          }
      }
    // The results page, asked for when the typing pauses (see SearchPreloader).
    preload?.cancel()
    if (trimmed.length >= MIN_PRELOAD_LENGTH) {
      preload =
        viewModelScope.launch {
          delay(PRELOAD_AFTER_MS)
          SearchPreloader.results(trimmed)
        }
    }
  }

  private companion object {
    const val MAX_RUNNING = 4
    const val MIN_PRELOAD_LENGTH = 3
    const val SUGGEST_DEBOUNCE_MS = 180L
    const val PRELOAD_AFTER_MS = 350L
    const val MAX_RECENTS = 25
  }

  private suspend fun fetchParsedUrlItem(parsedUrl: YouTubeUrlParser.ParsedUrl): YTItem? {
    return try {
      when (parsedUrl) {
        is YouTubeUrlParser.ParsedUrl.Video -> {
          YouTube.queue(listOf(parsedUrl.id)).getOrNull()?.firstOrNull()
        }
        is YouTubeUrlParser.ParsedUrl.Artist -> {
          YouTube.artist(parsedUrl.id).getOrNull()?.artist
        }
      }
    } catch (ce: kotlinx.coroutines.CancellationException) {
      throw ce
    } catch (e: Exception) {
      null
    }
  }
}

data class SearchSuggestionViewState(
  val recentItems: List<YTItem> = emptyList(),
  val history: List<SearchHistory> = emptyList(),
  val suggestions: List<String> = emptyList(),
  val items: List<YTItem> = emptyList(),
  val isFromLink: Boolean = false,
)
