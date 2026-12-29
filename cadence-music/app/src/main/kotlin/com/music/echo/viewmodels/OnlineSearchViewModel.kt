package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.models.filterYoutubeShorts
import com.music.innertube.pages.SearchRanking
import com.music.innertube.pages.SearchSummaryPage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.constants.HideYoutubeShortsKey
import echo.music.iad1tya.models.ItemsPage
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import echo.music.iad1tya.utils.reportException
import java.net.URLDecoder
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@HiltViewModel
class OnlineSearchViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  savedStateHandle: SavedStateHandle,
  val extensionManager: com.music.echo.extensions.ExtensionManager,
) : ViewModel() {
  val query =
    try {
      URLDecoder.decode(savedStateHandle.get<String>("query").orEmpty(), "UTF-8")
    } catch (e: IllegalArgumentException) {
      savedStateHandle.get<String>("query").orEmpty()
    }
  val filter = MutableStateFlow<YouTube.SearchFilter?>(null)
  var summaryPage by mutableStateOf<SearchSummaryPage?>(null)
  /** The page shown is only what was suggested while typing, the results are still coming. */
  var summaryLoading by mutableStateOf(false)
  /** Whether [summaryPage] holds the results: after a failure, coming back to All asks again. */
  private var summaryComplete = false
  val viewStateMap = mutableStateMapOf<String, ItemsPage?>()
  val isLoadingMoreMap = mutableStateMapOf<String, Boolean>()
  val filterErrors = mutableStateMapOf<String, String?>()

  init {
    viewModelScope.launch {
      filter.collectLatest { filter ->
        if (filter == null) {
          if (!summaryComplete) {
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
            val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)

            // No separate Addons section: a YouTube song plays from the addon when it has it,
            // so a second list of the same songs only made it look like the addon had to be
            // picked by hand.
            fun SearchSummaryPage.allowed() =
              filterExplicit(hideExplicit)
                .filterVideoSongs(hideVideoSongs)
                .filterYoutubeShorts(hideYoutubeShorts)
            val results = SearchPreloader.results(query)
            summaryLoading = true
            try {
              if (!results.isCompleted) {
                SearchPreloader.suggested(query)
                  ?.let { SearchSummaryPage(emptyList(), it.items).allowed() }
                  ?.takeIf { it.ranked.isNotEmpty() }
                  ?.let { summaryPage = it }
              }
              results
                .await()
                .onSuccess {
                  summaryPage = it.allowed()
                  summaryComplete = true
                }
                .onFailure {
                  if (it is kotlinx.coroutines.CancellationException) throw it
                  reportException(it)
                }
            } finally {
              summaryLoading = false
            }
          }
        } else {
          if (viewStateMap[filter.value] == null) {
            filterErrors.remove(filter.value)
            YouTube.search(query, filter)
              .onSuccess { result ->
                val hideExplicit = context.dataStore.get(HideExplicitKey, false)
                val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
                val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
                viewStateMap[filter.value] =
                  ItemsPage(
                    result.items.distinctBy { it.id }
                      .filterExplicit(
                        hideExplicit,
                      )
                      .let { items ->
                        if (filter.value == YouTube.SearchFilter.FILTER_VIDEO.value) items
                        else items.filterVideoSongs(hideVideoSongs)
                      }
                      .filterYoutubeShorts(hideYoutubeShorts),
                    result.continuation,
                  )
              }
              .onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                filterErrors[filter.value] = echo.music.iad1tya.utils.AppError.from(it).userMessage
                reportException(it)
              }
          }
        }
      }
    }
  }

  fun loadMore() {
    val filter = filter.value?.value ?: return
    if (isLoadingMoreMap[filter] == true) return
    val viewState = viewStateMap[filter] ?: return
    val continuation = viewState.continuation ?: return
    isLoadingMoreMap[filter] = true
    viewModelScope.launch {
      try {
        val searchResult = YouTube.searchContinuation(continuation).getOrNull() ?: return@launch
        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
        val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
        val newItems =
          searchResult.items
            .filterExplicit(hideExplicit)
            .let { items ->
              if (filter == YouTube.SearchFilter.FILTER_VIDEO.value) items
              else items.filterVideoSongs(hideVideoSongs)
            }
            .filterYoutubeShorts(hideYoutubeShorts)
        viewStateMap[filter] =
          ItemsPage((viewState.items + newItems).distinctBy { it.id }, searchResult.continuation)
      } finally {
        isLoadingMoreMap[filter] = false
      }
    }
  }
}
