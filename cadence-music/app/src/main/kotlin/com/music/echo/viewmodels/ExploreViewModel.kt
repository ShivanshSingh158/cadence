package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.filterExplicit
import com.music.innertube.pages.ExplorePage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import echo.music.iad1tya.utils.reportException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class ExploreViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  val database: MusicDatabase,
) : ViewModel() {
  val explorePage = MutableStateFlow<ExplorePage?>(null)

  private suspend fun load() {
    YouTube.explore()
      .onSuccess { page ->
        val artistRankById = HashMap<String, Int>()
        val favouriteArtistRankById = HashMap<String, Int>()
        database.allArtistsByPlayTime().first().let { list ->
          var favIndex = 0
          for ((artistsIndex, artist) in list.withIndex()) {
            artistRankById.putIfAbsent(artist.id, artistsIndex)
            if (artist.artist.bookmarkedAt != null) {
              favouriteArtistRankById.putIfAbsent(artist.id, favIndex)
              favIndex++
            }
          }
        }
        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
        explorePage.value =
          page.copy(
            newReleaseAlbums =
              page.newReleaseAlbums
                .sortedBy { album ->
                  album.artists.orEmpty().firstNotNullOfOrNull { artist ->
                    val artistId = artist.id ?: return@firstNotNullOfOrNull null
                    favouriteArtistRankById[artistId] ?: artistRankById[artistId]
                  } ?: Int.MAX_VALUE
                }
                .filterExplicit(hideExplicit),
          )
      }
      .onFailure { reportException(it) }
  }

  init {
    viewModelScope.launch(Dispatchers.IO) { load() }
  }
}
