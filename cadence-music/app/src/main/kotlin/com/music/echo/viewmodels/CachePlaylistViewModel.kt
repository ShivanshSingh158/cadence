package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.datasource.cache.SimpleCache
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.di.DownloadCache
import echo.music.iad1tya.di.PlayerCache
import echo.music.iad1tya.extensions.filterExplicit
import echo.music.iad1tya.extensions.filterVideoSongs
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CachePlaylistViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  @PlayerCache private val playerCache: SimpleCache,
  @DownloadCache private val downloadCache: SimpleCache,
) : ViewModel() {

  private data class CacheSnapshot(
    val songs: List<Song> = emptyList(),
    val hasLoaded: Boolean = false,
  )

  private val refreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

  // Lifecycle-aware poll: refreshes every 15s ONLY while actively collected (never polls in background).
  private val cacheState: StateFlow<CacheSnapshot> =
    refreshTrigger
      .onStart { emit(Unit) }
      .flatMapLatest {
        flow {
          while (true) {
            emit(loadCacheSnapshot())
            delay(POLL_INTERVAL_MS)
          }
        }
      }
      .flowOn(Dispatchers.IO)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CacheSnapshot())

  val cachedSongs: StateFlow<List<Song>> =
    cacheState
      .map { it.songs }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val hasLoaded: StateFlow<Boolean> =
    cacheState
      .map { it.hasLoaded }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

  private suspend fun loadCacheSnapshot(): CacheSnapshot {
    val hideExplicit = context.dataStore.get(HideExplicitKey, false)
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val cachedIds = playerCache.keys.toSet()
    val pinnedIds =
      runCatching { database.pinnedDownloadDao.getAllIdsBlocking().toSet() }
        .getOrDefault(emptySet())
    val pureCacheIds = cachedIds.subtract(pinnedIds)

    val songs =
      if (pureCacheIds.isNotEmpty()) {
        database.getSongsByIds(pureCacheIds.toList())
      } else {
        emptyList()
      }

    val completeSongs =
      songs.filter { song ->
        val contentLength =
          androidx.media3.datasource.cache.ContentMetadata.getContentLength(
            playerCache.getContentMetadata(song.song.id),
          ).takeIf { it > 0L } ?: song.format?.contentLength
        contentLength != null && contentLength > 0L && playerCache.isCached(song.song.id, 0, contentLength)
      }

    return CacheSnapshot(
      songs =
        completeSongs
          .sortedByDescending { it.song.dateModified ?: it.song.dateDownload ?: java.time.LocalDateTime.MIN }
          .filterExplicit(hideExplicit)
          .filterVideoSongs(hideVideoSongs),
      hasLoaded = true,
    )
  }

  fun removeSongFromCache(songId: String) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching { playerCache.removeResource(songId) }
      refreshTrigger.tryEmit(Unit)
    }
  }

  private companion object {
    const val POLL_INTERVAL_MS = 15_000L
  }
}
