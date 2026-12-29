package echo.music.iad1tya.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.YTItem
import dagger.hilt.android.lifecycle.HiltViewModel
import echo.music.iad1tya.utils.reportException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class BrowseViewModel @Inject constructor(savedStateHandle: SavedStateHandle) : ViewModel() {
  private val browseId: String? =
    savedStateHandle.get<String>("browseId")?.let { android.net.Uri.decode(it) }

  val items = MutableStateFlow<List<YTItem>?>(emptyList())
  val title = MutableStateFlow<String?>("")
  val isLoading = MutableStateFlow(true)
  val errorMessage = MutableStateFlow<String?>(null)

  init {
    load()
  }

  fun load() {
    val targetId = browseId?.takeIf { it.isNotBlank() }
    if (targetId == null) {
      isLoading.value = false
      errorMessage.value = "This section isn't available right now."
      items.value = emptyList()
      return
    }
    viewModelScope.launch {
      isLoading.value = true
      errorMessage.value = null
      YouTube.browse(targetId, null)
        .onSuccess { result ->
          var resolvedTitle = result.title
          var allItems = result.items.flatMap { it.items }

          if (allItems.isEmpty()) {
            val playlistId =
              when {
                targetId == "RDPN" || targetId == "SE" -> targetId
                targetId.startsWith("VL") -> targetId.removePrefix("VL")
                com.music.innertube.pages.PodcastPage.isShowBrowseId(targetId) ->
                  com.music.innertube.pages.PodcastPage.showId(targetId)
                else -> null
              }
            if (!playlistId.isNullOrBlank()) {
              val fallbackPage =
                if (com.music.innertube.pages.PodcastPage.isShowBrowseId(targetId)) {
                  YouTube.podcast(playlistId).getOrNull()
                } else {
                  YouTube.playlist(playlistId).getOrNull()
                    ?.takeIf { it.songs.isNotEmpty() }
                    ?: YouTube.podcast(playlistId).getOrNull()
                }
              if (fallbackPage != null && fallbackPage.songs.isNotEmpty()) {
                resolvedTitle = resolvedTitle?.takeIf { it.isNotBlank() } ?: fallbackPage.playlist.title
                allItems = fallbackPage.songs
              }
            }
          }

          title.value = resolvedTitle
          items.value = allItems
          if (allItems.isEmpty()) {
            errorMessage.value = "No items found in this section."
          }
        }
        .onFailure {
          reportException(it)
          errorMessage.value = "Couldn't load this section right now."
          items.value = emptyList()
        }
      isLoading.value = false
    }
  }
}
