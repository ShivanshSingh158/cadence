package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.filterExplicit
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
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class NewReleaseViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  database: MusicDatabase,
) : ViewModel() {
  private val _newReleaseAlbums = MutableStateFlow<List<AlbumItem>>(emptyList())
  val newReleaseAlbums = _newReleaseAlbums.asStateFlow()

  init {
    viewModelScope.launch(Dispatchers.IO) {
      YouTube.newReleaseAlbums()
        .onSuccess { albums ->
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
          _newReleaseAlbums.value =
            albums
              .sortedBy { album ->
                album.artists.orEmpty().firstNotNullOfOrNull { artist ->
                  val artistId = artist.id ?: return@firstNotNullOfOrNull null
                  favouriteArtistRankById[artistId] ?: artistRankById[artistId]
                } ?: Int.MAX_VALUE
              }
              .filterExplicit(hideExplicit)
        }
        .onFailure { reportException(it) }
    }
  }
}
