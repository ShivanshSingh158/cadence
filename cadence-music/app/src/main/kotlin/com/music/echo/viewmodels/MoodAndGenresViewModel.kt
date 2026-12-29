package echo.music.iad1tya.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.pages.MoodAndGenres
import dagger.hilt.android.lifecycle.HiltViewModel
import echo.music.iad1tya.utils.reportException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@HiltViewModel
class MoodAndGenresViewModel @Inject constructor() : ViewModel() {
  val moodAndGenres = MutableStateFlow<List<MoodAndGenres>?>(null)

  /** Cover per category params, borrowed from the category's first playlist. */
  private val _artwork = MutableStateFlow<Map<String, String>>(snapshotArtworkCache())
  val artwork = _artwork.asStateFlow()

  private val artworkSemaphore = Semaphore(3)

  init {
    viewModelScope.launch {
      YouTube.moodAndGenres()
        .onSuccess { moodAndGenres.value = it }
        .onFailure { reportException(it) }
    }
  }

  /**
   * YouTube's moods list has only a colour per category: fetch the category page once to use its
   * first playlist cover on the Discover card. Throttled to 3 concurrent requests so fast flings
   * never flood YouTube Music. Failures just leave the coloured tile.
   */
  fun loadArtwork(browseId: String, params: String) {
    val cached = synchronized(cacheLock) { artworkCache[params] != null }
    if (cached || !markRequested(params)) return
    viewModelScope.launch {
      artworkSemaphore.withPermit {
        YouTube.browse(browseId, params)
          .onSuccess { result ->
            result.artworkUrl?.let { url ->
              synchronized(cacheLock) { artworkCache[params] = url }
              _artwork.update { it + (params to url) }
            }
          }
          .onFailure { synchronized(cacheLock) { requested.remove(params) } }
      }
    }
  }

  private companion object {
    const val MAX_ARTWORK_CACHE = 64
    const val MAX_REQUESTED_KEYS = 128
    val cacheLock = Any()

    // Bounded LRU kept for the process so the grid does not refetch on every visit or grow unbounded.
    val artworkCache =
      object : LinkedHashMap<String, String>(MAX_ARTWORK_CACHE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
          size > MAX_ARTWORK_CACHE
      }
    val requested =
      object : LinkedHashMap<String, Boolean>(MAX_REQUESTED_KEYS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean =
          size > MAX_REQUESTED_KEYS
      }

    fun snapshotArtworkCache(): Map<String, String> = synchronized(cacheLock) { HashMap(artworkCache) }

    fun markRequested(params: String): Boolean =
      synchronized(cacheLock) {
        if (requested.containsKey(params)) false
        else {
          requested[params] = true
          true
        }
      }
  }
}
