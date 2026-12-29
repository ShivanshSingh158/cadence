package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.pages.BrowseResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.constants.HideYoutubeShortsKey
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import echo.music.iad1tya.utils.reportException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class YouTubeBrowseViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  savedStateHandle: SavedStateHandle,
) : ViewModel() {
  private val browseId =
    savedStateHandle.get<String>("browseId")?.let { android.net.Uri.decode(it) }.orEmpty()
  private val params =
    savedStateHandle.get<String>("params")?.let { android.net.Uri.decode(it) }

  val result = MutableStateFlow<BrowseResult?>(null)
  val isLoading = MutableStateFlow(true)
  val errorMessage = MutableStateFlow<String?>(null)

  init {
    load()
  }

  fun load() {
    if (browseId.isBlank()) {
      isLoading.value = false
      errorMessage.value = "This section isn't available right now."
      return
    }
    viewModelScope.launch {
      isLoading.value = true
      errorMessage.value = null
      val hideExplicit = context.dataStore.get(HideExplicitKey, false)
      val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
      val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
      YouTube.browse(browseId, params)
        .onSuccess {
          var resolved = it
          if (resolved.items.all { sec -> sec.items.isEmpty() }) {
            val playlistId =
              when {
                browseId == "RDPN" || browseId == "SE" -> browseId
                browseId.startsWith("VL") -> browseId.removePrefix("VL")
                com.music.innertube.pages.PodcastPage.isShowBrowseId(browseId) ->
                  com.music.innertube.pages.PodcastPage.showId(browseId)
                else -> null
              }
            if (!playlistId.isNullOrBlank()) {
              val fallbackPage =
                if (com.music.innertube.pages.PodcastPage.isShowBrowseId(browseId)) {
                  YouTube.podcast(playlistId).getOrNull()
                } else {
                  YouTube.playlist(playlistId).getOrNull()
                    ?.takeIf { page -> page.songs.isNotEmpty() }
                    ?: YouTube.podcast(playlistId).getOrNull()
                }
              if (fallbackPage != null && fallbackPage.songs.isNotEmpty()) {
                resolved =
                  BrowseResult(
                    title = resolved.title?.takeIf { t -> t.isNotBlank() } ?: fallbackPage.playlist.title,
                    items = listOf(BrowseResult.Item(title = null, items = fallbackPage.songs)),
                  )
              }
            }
          }
          val filtered =
            resolved
              .filterExplicit(hideExplicit)
              .filterVideoSongs(hideVideoSongs)
              .filterYoutubeShorts(hideYoutubeShorts)
          result.value = filtered
          if (filtered.items.all { sec -> sec.items.isEmpty() }) {
            errorMessage.value = "No items found in this section."
          }
        }
        .onFailure {
          reportException(it)
          errorMessage.value = "Couldn't load this section right now."
        }
      isLoading.value = false
    }
  }
}
