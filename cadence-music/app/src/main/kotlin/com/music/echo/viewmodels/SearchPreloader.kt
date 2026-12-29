package echo.music.iad1tya.viewmodels

import com.music.innertube.YouTube
import com.music.innertube.models.YTItem
import com.music.innertube.models.YouTubeLocale
import com.music.innertube.pages.SearchResult
import com.music.innertube.pages.SearchSummaryPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * Shared in-memory TTL cache & preloader for Search:
 * - Typing suggestions (`get_search_suggestions`)
 * - All-results summary (`searchSummary`)
 * - Per-filter search results (`search(query, filter)`)
 *
 * Keyed by `(query, locale, blockedArtists, dislikedSongs, useLoginForBrowse)` so account or
 * region changes never serve stale entries.
 */
object SearchPreloader {
  private const val KEPT = 16
  private const val KEPT_FILTERED = 32
  private const val FRESH_MS = 5 * 60_000L

  private class Page(val result: Deferred<Result<SearchSummaryPage>>, val at: Long)
  private class FilteredPage(val result: SearchResult, val at: Long)

  data class SuggestionResult(
    val queries: List<String>,
    val items: List<YTItem>,
  )

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val pages = LinkedHashMap<Key, Page>()
  private val filteredPages = LinkedHashMap<FilterKey, FilteredPage>()
  private val suggestions = LinkedHashMap<Key, SuggestionResult>()

  /** An answer holds for the words and for what shaped it: language, country, login, hidden items. */
  private data class Key(
    val words: String,
    val locale: YouTubeLocale,
    val blockedArtists: Set<String>,
    val dislikedSongs: Set<String>,
    val useLoginForBrowse: Boolean,
  )

  private data class FilterKey(
    val base: Key,
    val filterValue: String,
  )

  private fun key(query: String) =
    Key(
      words = query.trim().lowercase(),
      locale = YouTube.locale,
      blockedArtists = YouTube.blockedArtists,
      dislikedSongs = YouTube.dislikedSongs,
      useLoginForBrowse = YouTube.useLoginForBrowse,
    )

  /** Clears all cached search state (e.g. on account logout). */
  fun clear() {
    synchronized(pages) { pages.clear() }
    synchronized(filteredPages) { filteredPages.clear() }
    synchronized(suggestions) { suggestions.clear() }
  }

  /** The results for [query]: the ones already asked for, unless they failed or are old. */
  fun results(query: String): Deferred<Result<SearchSummaryPage>> =
    synchronized(pages) {
      val now = System.currentTimeMillis()
      val key = key(query)
      pages[key]
        ?.takeIf { now - it.at < FRESH_MS && !(it.result.isCompleted && it.failed()) }
        ?.let {
          return it.result
        }
      val page = Page(scope.async { YouTube.searchSummary(query.trim()) }, now)
      pages.remove(key)
      pages[key] = page
      while (pages.size > KEPT) pages.remove(pages.keys.first())
      page.result
    }

  fun cachedFilterResult(query: String, filterValue: String): SearchResult? =
    synchronized(filteredPages) {
      val fk = FilterKey(key(query), filterValue)
      val entry = filteredPages[fk] ?: return null
      if (System.currentTimeMillis() - entry.at >= FRESH_MS) {
        filteredPages.remove(fk)
        return null
      }
      entry.result
    }

  fun putFilterResult(query: String, filterValue: String, result: SearchResult) {
    synchronized(filteredPages) {
      val fk = FilterKey(key(query), filterValue)
      filteredPages.remove(fk)
      filteredPages[fk] = FilteredPage(result, System.currentTimeMillis())
      while (filteredPages.size > KEPT_FILTERED) filteredPages.remove(filteredPages.keys.first())
    }
  }

  @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
  private fun Page.failed(): Boolean =
    result.isCancelled || result.getCompletionExceptionOrNull() != null || result.getCompleted().isFailure

  fun suggested(query: String): SuggestionResult? = synchronized(suggestions) { suggestions[key(query)] }

  /** The suggestions for [query], kept under the settings they were asked with. */
  suspend fun suggestions(query: String): SuggestionResult? {
    val key = key(query)
    synchronized(suggestions) { suggestions[key] }?.let {
      return it
    }
    val response = YouTube.searchSuggestions(query).getOrNull() ?: return null
    val result =
      SuggestionResult(
        queries = response.queries.distinct(),
        items = response.recommendedItems.distinctBy { it.id },
      )
    synchronized(suggestions) {
      suggestions.remove(key)
      suggestions[key] = result
      while (suggestions.size > KEPT * 4) suggestions.remove(suggestions.keys.first())
    }
    return result
  }
}
