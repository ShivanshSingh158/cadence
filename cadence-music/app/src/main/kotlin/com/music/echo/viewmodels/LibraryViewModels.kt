@file:OptIn(ExperimentalCoroutinesApi::class)

package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.core.content.edit
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.Artist
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.pages.HomePage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.AlbumFilter
import echo.music.iad1tya.constants.AlbumFilterKey
import echo.music.iad1tya.constants.AlbumSortDescendingKey
import echo.music.iad1tya.constants.AlbumSortType
import echo.music.iad1tya.constants.AlbumSortTypeKey
import echo.music.iad1tya.constants.ArtistFilter
import echo.music.iad1tya.constants.ArtistFilterKey
import echo.music.iad1tya.constants.ArtistSongSortDescendingKey
import echo.music.iad1tya.constants.ArtistSongSortType
import echo.music.iad1tya.constants.ArtistSongSortTypeKey
import echo.music.iad1tya.constants.ArtistSortDescendingKey
import echo.music.iad1tya.constants.ArtistSortType
import echo.music.iad1tya.constants.ArtistSortTypeKey
import echo.music.iad1tya.constants.ExportedSongIdsKey
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.constants.HideYoutubeShortsKey
import echo.music.iad1tya.constants.LibraryFilter
import echo.music.iad1tya.constants.PlaylistSortDescendingKey
import echo.music.iad1tya.constants.PlaylistSortType
import echo.music.iad1tya.constants.PlaylistSortTypeKey
import echo.music.iad1tya.constants.SongFilter
import echo.music.iad1tya.constants.SongFilterKey
import echo.music.iad1tya.constants.SongSortDescendingKey
import echo.music.iad1tya.constants.SongSortType
import echo.music.iad1tya.constants.SongSortTypeKey
import echo.music.iad1tya.constants.TopSize
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.extensions.filterExplicit
import echo.music.iad1tya.extensions.filterExplicitAlbums
import echo.music.iad1tya.extensions.filterVideoSongs
import echo.music.iad1tya.extensions.filterYoutubeShorts
import echo.music.iad1tya.extensions.toEnum
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.DownloadUtil
import echo.music.iad1tya.utils.EpisodeDates
import echo.music.iad1tya.utils.EpisodeProgress
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.PodcastShowStore
import echo.music.iad1tya.utils.SavedEpisodesStore
import echo.music.iad1tya.utils.SyncUtils
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.reportException
import java.time.Duration
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class LibrarySongsViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  downloadUtil: DownloadUtil,
  private val syncUtils: SyncUtils,
) : ViewModel() {
  val allSongs =
    context.dataStore.data
      .map {
        Triple(
          Triple(
            (try {
                it[SongFilterKey]
              } catch (e: Exception) {
                null
              })
              .toEnum(SongFilter.LIKED),
            (try {
                it[SongSortTypeKey]
              } catch (e: Exception) {
                null
              })
              .toEnum(SongSortType.CREATE_DATE),
            ((try {
              it[SongSortDescendingKey]
            } catch (e: Exception) {
              null
            }) ?: true),
          ),
          (try {
            it[ExportedSongIdsKey]
          } catch (e: Exception) {
            null
          }) ?: "",
          Pair(
            (try {
              it[HideExplicitKey]
            } catch (e: Exception) {
              null
            }) ?: false,
            (try {
              it[HideVideoSongsKey]
            } catch (e: Exception) {
              null
            }) ?: false,
          ),
        )
      }
      .distinctUntilChanged()
      .flatMapLatest { (filterSort, exportedSongIds, hideConfig) ->
        val (filter, sortType, descending) = filterSort
        val (hideExplicit, hideVideoSongs) = hideConfig
        when (filter) {
          SongFilter.LIBRARY ->
            database.songs(sortType, descending).map {
              it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs)
            }
          SongFilter.LIKED ->
            database.likedSongs(sortType, descending).map {
              it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs)
            }
          SongFilter.DOWNLOADED ->
            database.downloadedSongs(sortType, descending).map {
              it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs)
            }
          SongFilter.UPLOADED ->
            database.uploadedSongs(sortType, descending).map {
              it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs)
            }
          SongFilter.EXPORTED -> {
            val ids = exportedSongIds.split(",").filter { it.isNotBlank() }
            database.getSongsByIdsFlow(ids).map {
              it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs)
            }
          }
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun syncLikedSongs() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncLikedSongs() }
  }

  fun syncLibrarySongs() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncLibrarySongs() }
  }

  fun syncUploadedSongs() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncUploadedSongs() }
  }
}

@HiltViewModel
class LibraryArtistsViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  private val syncUtils: SyncUtils,
) : ViewModel() {
  val allArtists =
    context.dataStore.data
      .map {
        Triple(
          (try {
              it[ArtistFilterKey]
            } catch (e: Exception) {
              null
            })
            .toEnum(ArtistFilter.LIKED),
          (try {
              it[ArtistSortTypeKey]
            } catch (e: Exception) {
              null
            })
            .toEnum(ArtistSortType.CREATE_DATE),
          (try {
            it[ArtistSortDescendingKey]
          } catch (e: Exception) {
            null
          }) ?: true,
        )
      }
      .distinctUntilChanged()
      .flatMapLatest { (filter, sortType, descending) ->
        when (filter) {
          ArtistFilter.LIKED -> database.artistsBookmarked(sortType, descending)
          ArtistFilter.LIBRARY -> database.artists(sortType, descending)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun sync() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncArtistsSubscriptions() }
  }

  init {
    viewModelScope.launch(Dispatchers.IO) {
      kotlinx.coroutines.delay(15_000L)
      val filter =
        context.dataStore.data
          .map {
            (try {
                it[ArtistFilterKey]
              } catch (e: Exception) {
                null
              })
              .toEnum(ArtistFilter.LIKED)
          }
          .first()
      val artistsSnapshot =
        when (filter) {
          ArtistFilter.LIKED -> database.artistsBookmarked(ArtistSortType.CREATE_DATE, true).first()
          ArtistFilter.LIBRARY -> database.artists(ArtistSortType.CREATE_DATE, true).first()
        }
      val staleArtists =
        artistsSnapshot
          .map { it.artist }
          .filter {
            !it.isLocal &&
              !it.id.startsWith("LOCAL_ARTIST_") &&
              !echo.music.iad1tya.ui.screens.library.LibraryClassifier.isSpotifyArtist(it.id) &&
              (it.thumbnailUrl == null ||
                Duration.between(it.lastUpdateTime, LocalDateTime.now()) > Duration.ofDays(10))
          }
          .take(10)
      val updates =
        staleArtists.mapNotNull { artist ->
          YouTube.artist(artist.id).getOrNull()?.let { artistPage -> artist to artistPage }
        }
      if (updates.isNotEmpty()) {
        database.transaction {
          updates.forEach { (artist, artistPage) -> update(artist, artistPage) }
        }
      }
    }
  }
}

@HiltViewModel
class LibraryAlbumsViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  private val syncUtils: SyncUtils,
) : ViewModel() {
  val allAlbums =
    context.dataStore.data
      .map {
        Pair(
          Triple(
            (try {
                it[AlbumFilterKey]
              } catch (e: Exception) {
                null
              })
              .toEnum(AlbumFilter.LIKED),
            (try {
                it[AlbumSortTypeKey]
              } catch (e: Exception) {
                null
              })
              .toEnum(AlbumSortType.CREATE_DATE),
            (try {
              it[AlbumSortDescendingKey]
            } catch (e: Exception) {
              null
            }) ?: true,
          ),
          (try {
            it[HideExplicitKey]
          } catch (e: Exception) {
            null
          }) ?: false,
        )
      }
      .distinctUntilChanged()
      .flatMapLatest { (filterSort, hideExplicit) ->
        val (filter, sortType, descending) = filterSort
        when (filter) {
          AlbumFilter.LIKED ->
            database.albumsLiked(sortType, descending).map { it.filterExplicitAlbums(hideExplicit) }
          AlbumFilter.LIBRARY ->
            database.albums(sortType, descending).map { it.filterExplicitAlbums(hideExplicit) }
          AlbumFilter.UPLOADED ->
            database.albumsUploaded(sortType, descending).map {
              it.filterExplicitAlbums(hideExplicit)
            }
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun sync() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncLikedAlbums() }
  }

  init {
    viewModelScope.launch(Dispatchers.IO) {
      kotlinx.coroutines.delay(15_000L)
      val filter =
        context.dataStore.data
          .map {
            (try {
                it[AlbumFilterKey]
              } catch (e: Exception) {
                null
              })
              .toEnum(AlbumFilter.LIKED)
          }
          .first()
      val albumsSnapshot =
        when (filter) {
          AlbumFilter.LIKED -> database.albumsLiked(AlbumSortType.CREATE_DATE, true).first()
          AlbumFilter.LIBRARY -> database.albums(AlbumSortType.CREATE_DATE, true).first()
          AlbumFilter.UPLOADED -> database.albumsUploaded(AlbumSortType.CREATE_DATE, true).first()
        }
      val incompleteAlbums =
        albumsSnapshot
          .filter {
            !it.album.isLocal &&
              !it.id.startsWith("LOCAL_ALBUM_") &&
              !echo.music.iad1tya.ui.screens.library.LibraryClassifier.isSpotifyAlbum(it.id) &&
              it.album.songCount == 0
          }
          .take(10)
      val toUpdate = mutableListOf<Pair<echo.music.iad1tya.db.entities.Album, com.music.innertube.pages.AlbumPage>>()
      val toDelete = mutableListOf<echo.music.iad1tya.db.entities.AlbumEntity>()
      incompleteAlbums.forEach { album ->
        YouTube.album(album.id)
          .onSuccess { albumPage -> toUpdate.add(album to albumPage) }
          .onFailure {
            reportException(it)
            val appErr = echo.music.iad1tya.utils.AppError.from(it)
            if (appErr is echo.music.iad1tya.utils.AppError.HttpClientError && appErr.code == 404) {
              toDelete.add(album.album)
            }
          }
      }
      if (toUpdate.isNotEmpty() || toDelete.isNotEmpty()) {
        database.transaction {
          toUpdate.forEach { (album, albumPage) -> update(album.album, albumPage, album.artists) }
          toDelete.forEach { delete(it) }
        }
      }
    }
  }
}

@HiltViewModel
class LibraryPlaylistsViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  private val syncUtils: SyncUtils,
  private val spotifyLibrarySyncManager: echo.music.iad1tya.spotify.SpotifyLibrarySyncManager,
) : ViewModel() {
  val allPlaylists =
    context.dataStore.data
      .map {
        Triple(
          (try {
              it[PlaylistSortTypeKey]
            } catch (e: Exception) {
              null
            })
            .toEnum(PlaylistSortType.CREATE_DATE),
          (try {
            it[PlaylistSortDescendingKey]
          } catch (e: Exception) {
            null
          }) ?: true,
          (try {
            it[HideYoutubeShortsKey]
          } catch (e: Exception) {
            null
          }) ?: false,
        )
      }
      .distinctUntilChanged()
      .flatMapLatest { (sortType, descending, hideYoutubeShorts) ->
        database.playlists(sortType, descending).map { it.filterYoutubeShorts(hideYoutubeShorts) }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun sync() {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching { syncUtils.syncSavedPlaylists() }
      runCatching { spotifyLibrarySyncManager.syncIfNeeded(force = false) }
    }
  }

  val topValue =
    context.dataStore.data
      .map {
        (try {
          it[TopSize]
        } catch (e: Exception) {
          null
        }) ?: "50"
      }
      .distinctUntilChanged()
}

/** Reactive filter chips for the unified YouTube Video & Podcast Hub (7 locked pills). */
enum class PodcastFeedFilter(val label: String) {
  ALL("All"),
  PODCASTS("Podcasts"),
  SUBSCRIPTIONS("Subscriptions"),
  SAVED("Watch Later"),
  FOLLOWING("Following"),
  DOWNLOADED("Downloaded"),
  UNPLAYED("Unplayed"),
}

/**
 * Sanitizes raw YouTube Music discovery section titles so ambiguous labels like `"History"` never
 * masquerade as the user's own listening history and clickbait `"Films"` shelves are dropped.
 */
internal fun sanitizeDiscoverySectionTitle(rawTitle: String): String? {
  val clean = rawTitle.trim()
  if (clean.isEmpty()) return null
  return when (clean.lowercase()) {
    "history" -> "Topic · History & Culture"
    "films", "movies" -> null
    "politics", "us news", "world news" -> "Topic · $clean"
    else ->
      if (clean.startsWith("More from ", ignoreCase = true)) {
        val rest = clean.removePrefix("More from ").trim()
        val inner = sanitizeDiscoverySectionTitle(rest) ?: return null
        if (inner.startsWith("Topic · ")) "More in ${inner.removePrefix("Topic · ")}" else "More in $inner"
      } else {
        clean
      }
  }
}

/** Structured feed blocks rendered on the Spotify-style Podcast screen. */
sealed interface PodcastFeedBlock {
  val key: String

  data class HeroEpisodeCard(
    override val key: String,
    val sectionTitle: String,
    val item: SongItem,
    val isVideoCandidate: Boolean = true,
  ) : PodcastFeedBlock

  data class HorizontalCarousel(
    override val key: String,
    val title: String,
    val label: String? = null,
    val items: List<YTItem>,
    val endpoint: BrowseEndpoint? = null,
  ) : PodcastFeedBlock
}

/**
 * Followed podcast shows (saved playlists known as shows, see [PodcastShowStore]) and a
 * calm, finite, Room-cached YouTube-first podcast feed:
 * - Followed `UC...` channels via chronological `UULF` Atom RSS (never algorithmically hidden)
 * - Real YouTube `raw.relatedVideos` graph from recent episodes played >= 5 min (or saved)
 * - Lightweight discovery-only `SpokenContentPurityGate` + explicit `hidden_podcast_channels`
 */
@HiltViewModel
class PodcastsViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  private val podcastShows: PodcastShowStore,
  private val savedEpisodesStore: SavedEpisodesStore,
  private val loadSpotifyRecommendationsUseCase: com.music.echo.spotify.LoadSpotifyRecommendationsUseCase,
) : ViewModel() {
  val spotifyPodcastSections = loadSpotifyRecommendationsUseCase.podcastSections
  val preferredLanguage = podcastShows.preferredLanguage
  val blockedTopics = podcastShows.blockedTopics
  val dismissedEpisodeIds = podcastShows.dismissedEpisodeIds
  val activeFilter = MutableStateFlow(PodcastFeedFilter.ALL)

  fun dismissEpisode(episodeId: String) {
    podcastShows.dismissEpisode(episodeId)
  }

  fun restoreEpisode(episodeId: String) {
    podcastShows.restoreDismissedEpisode(episodeId)
  }
  val isCaughtUp = MutableStateFlow(false)
  val isOfflineCachedFeed = MutableStateFlow(false)
  val authBannerState = MutableStateFlow(YouTube.YouTubeAuthState.OK)
  val partialTimeoutCount = MutableStateFlow(0)
  private val homeBlocks = MutableStateFlow<List<PodcastFeedBlock>>(emptyList())

  fun blockTopic(topic: String) {
    podcastShows.addBlockedTopic(topic)
  }

  fun unblockTopic(topic: String) {
    podcastShows.removeBlockedTopic(topic)
  }
  private val _verifiedChannels =
    MutableStateFlow<Map<String, echo.music.iad1tya.podcast.VerifiedChannel>>(emptyMap())
  val verifiedChannels = _verifiedChannels.asStateFlow()
  private val hiddenChannelKeys =
    database.podcastIntelligenceDao
      .observeHiddenChannelKeys()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
  private val cachedFeedEntities =
    combine(
      database.podcastIntelligenceDao.observeFollowedFeedItems(limit = 200),
      database.podcastIntelligenceDao.observeRelatedFeedItems(limit = 200),
      database.podcastIntelligenceDao.observeDiscoverFeedItems(limit = 40),
    ) { followedRows, relatedRows, discoverRows ->
      // Merge per-bucket streams so high-volume FEsubscriptions rows never evict followed creators.
      (followedRows + relatedRows + discoverRows).distinctBy { it.videoId }
    }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  private val followed =
    combine(
      database.playlists(PlaylistSortType.NAME, false),
      podcastShows.knownShowTypeIds,
      echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys,
      echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel,
    ) { playlists, typeIds, followedKeys, links ->
      val allKnownTypes = typeIds + followedKeys
      val seenPrimary = HashSet<String>()
      playlists
        .filter { pl ->
          pl.playlist.bookmarkedAt != null &&
            echo.music.iad1tya.ui.screens.library.LibraryClassifier.isPodcastShow(pl.playlist, allKnownTypes)
        }
        .sortedByDescending { pl ->
          val raw = pl.playlist.browseId?.takeIf(String::isNotBlank) ?: pl.id
          if (echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(raw)) 1 else 0
        }
        .filter { pl ->
          val raw = pl.playlist.browseId?.takeIf(String::isNotBlank) ?: pl.id
          val canonical = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(raw)
          val primary = echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(canonical, links) ?: canonical
          seenPrimary.add(primary)
        }
    }

  val podcasts = followed.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun setFeedFilter(filter: PodcastFeedFilter) {
    activeFilter.value = filter
    rebuildFeedBlocksFromCache()
  }

  fun setPreferredLanguage(lang: String) {
    podcastShows.setPreferredLanguage(lang)
  }

  /** Explicit user "Hide channel / Not interested" — persisted in Room (with Undo). */
  fun hideChannel(channelKey: String, channelName: String) {
    val key = channelKey.ifBlank { channelName.trim().lowercase() }
    if (key.isBlank()) return
    viewModelScope.launch(Dispatchers.IO) {
      database.podcastIntelligenceDao.hideChannel(
        echo.music.iad1tya.db.entities.HiddenPodcastChannelEntity(
          channelKey = key,
          channelName = channelName,
          hiddenAtMs = System.currentTimeMillis(),
        ),
      )
    }
  }

  fun unhideChannel(channelKey: String) {
    if (channelKey.isBlank()) return
    viewModelScope.launch(Dispatchers.IO) {
      database.podcastIntelligenceDao.unhideChannel(channelKey)
    }
  }

  private fun toSongItem(entity: echo.music.iad1tya.db.entities.PodcastFeedItemEntity): SongItem =
    SongItem(
      id = entity.videoId,
      title = entity.title,
      artists =
        listOfNotNull(
          entity.channelName.takeIf { it.isNotBlank() }?.let {
            Artist(name = it, id = entity.channelId.takeIf { cid -> cid.isNotBlank() })
          },
        ),
      thumbnail = entity.thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/${entity.videoId}/hqdefault.jpg" },
      duration = entity.durationSec.takeIf { it > 0 },
      explicit = false,
      publishedText = entity.publishedLabel.takeIf { it.isNotBlank() },
      musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
    )

  /**
   * Assembles the Hybrid YouTube-native feed immediately from Room `podcast_feed_items` (0 ms!)
   * plus Tier 3 YouTube Music Podcast Home blocks below:
   * - Tier 1: Followed `UC...` long-form uploads (`UULF` >= 6m) + `MPSP`/`PL` playlist updates
   * - Tier 2: Collaborative graph (`loadRelatedVideos`: "Because you follow <Channel>" + watched >= 5m)
   * - Tier 3: `FEmusic_home` Podcast chip discovery baseline (deduped against Tiers 1 & 2)
   */
  private fun rebuildFeedBlocksFromCache(
    entities: List<echo.music.iad1tya.db.entities.PodcastFeedItemEntity> = cachedFeedEntities.value,
    filter: PodcastFeedFilter = activeFilter.value,
    hidden: Set<String> = hiddenChannelKeys.value.toHashSet(),
    langPref: String = preferredLanguage.value,
    tier3Blocks: List<PodcastFeedBlock> = homeBlocks.value,
    blockedTopicSet: Set<String> = blockedTopics.value,
    dismissedIds: Set<String> = dismissedEpisodeIds.value,
  ) {
    if (filter == PodcastFeedFilter.DOWNLOADED || filter == PodcastFeedFilter.SAVED) {
      // Rendered directly from live DownloadUtil / SavedEpisodesStore inside PodcastsScreen (100% offline!).
      feedBlocks.value = emptyList()
      isCaughtUp.value = false
      return
    }
    var filteredByPurity = 0
    var filteredByTopic = 0
    var filteredByHidden = 0
    val progressEntries = PodcastProgress.entries.value
    val filteredEntities =
      entities.filter { item ->
        val chKey = item.channelId.ifBlank { item.channelName.trim().lowercase() }
        val isFollowed =
          item.feedBucket == echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED
        if (item.videoId in dismissedIds) {
          filteredByHidden += 1
          return@filter false
        }
        if (!isFollowed && (chKey in hidden || item.channelName.trim().lowercase() in hidden)) {
          filteredByHidden += 1
          return@filter false
        }
        if (!isFollowed && !echo.music.iad1tya.podcast.SpokenContentPurityGate.matchesLanguagePreference(item.languageHint, langPref)) {
          filteredByPurity += 1
          return@filter false
        }
        if (
          !isFollowed &&
            echo.music.iad1tya.podcast.SpokenContentPurityGate.matchesBlockedTopics(
              title = item.title,
              sectionTitle = item.seedEpisodeTitle,
              blockedTopics = blockedTopicSet,
            )
        ) {
          filteredByTopic += 1
          return@filter false
        }
        if (
          !isFollowed &&
            !echo.music.iad1tya.podcast.SpokenContentPurityGate.evaluateEpisode(
              title = item.title,
              durationSec = item.durationSec.takeIf { it > 0 },
              channelName = item.channelName,
            ).isClean
        ) {
          filteredByPurity += 1
          return@filter false
        }
        when (filter) {
          PodcastFeedFilter.ALL,
          PodcastFeedFilter.PODCASTS -> true
          PodcastFeedFilter.UNPLAYED -> progressEntries[item.videoId]?.finished != true
          PodcastFeedFilter.FOLLOWING ->
            isFollowed || item.seedEpisodeTitle.startsWith("Because you follow ")
          PodcastFeedFilter.SUBSCRIPTIONS,
          PodcastFeedFilter.DOWNLOADED,
          PodcastFeedFilter.SAVED -> false
        }
      }

    val followedSnapshot = echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.value
    val linksSnapshot = echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.value
    val followedItems =
      filteredEntities
        .filter { item ->
          item.feedBucket == echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED &&
            (followedSnapshot.isEmpty() ||
              echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(
                followedSnapshot,
                linksSnapshot,
                item.channelId,
              ))
        }
        .sortedByDescending { it.publishedAtMs }
    val relatedItems =
      filteredEntities
        .filter { it.feedBucket == echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_RELATED }
        .sortedByDescending { it.publishedAtMs }
    val discoverItems =
      filteredEntities
        .filter { it.feedBucket == echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_DISCOVER }

    val blocks = mutableListOf<PodcastFeedBlock>()
    val usedIds = mutableSetOf<String>()
    val isSignedInWithPersonalFeed =
      !shouldUseGenericHomeDiscovery(
        isSignedIn = !YouTube.cookie.isNullOrBlank(),
        followedCount = followedItems.size,
        subscriptionItemCount =
          relatedItems.count { it.seedEpisodeTitle.startsWith("From your YouTube") },
      )

    // 1. Pinned newest episode from your followed shows as the top Hero card + "New from Following" shelf
    //    Freeze pinnedTopHeroVideoId while user is scrolled down so background arrivals never yank scroll!
    val followedHero =
      selectPinnedHero(
        followedItems = followedItems,
        pinnedVideoId = pinnedTopHeroVideoId,
        isUserScrolledDown = isUserScrolledDown.value,
      )?.takeIf { usedIds.add(it.videoId) }
    if (followedHero != null) {
      pinnedTopHeroVideoId = followedHero.videoId
      blocks +=
        PodcastFeedBlock.HeroEpisodeCard(
          key = "followed_hero_${followedHero.videoId}",
          sectionTitle =
            followedHero.channelName.takeIf { it.isNotBlank() }?.let { "Latest from $it" }
              ?: "Latest from Following",
          item = toSongItem(followedHero),
          isVideoCandidate = followedHero.isVideoCandidate,
        )
    }
    val followedCarousel = followedItems.filter { usedIds.add(it.videoId) }.take(15)
    if (followedCarousel.isNotEmpty()) {
      blocks +=
        PodcastFeedBlock.HorizontalCarousel(
          key = "followed_new",
          title = "New from Following",
          items = followedCarousel.map(::toSongItem),
        )
    }

    // 2. Collaborative Graph & Subscriptions: chunk large groups so ALL FEsubscriptions & related
    //    items flow into an endless interleaved Hero + Carousel feed (never crushed to 1 + 12!).
    //    Interleave per channel inside each seed group so high-volume news channels never flood a screen.
    val relatedRemaining = relatedItems.filter { usedIds.add(it.videoId) }
    val groupedBySeed = relatedRemaining.groupBy { it.seedEpisodeTitle.ifBlank { "Recommended for you" } }
    var emittedRelatedBlocks = 0
    val maxRelatedBlocks = (relatedDisplayLimit * 2).coerceAtLeast(8)
    groupedBySeed.entries.forEachIndexed { groupIdx, (seedTitle, rawGroup) ->
      if (emittedRelatedBlocks >= maxRelatedBlocks) return@forEachIndexed
      val group = interleaveByChannel(rawGroup, maxPerWindow = 2)
      val baseTitle =
        if (
          seedTitle.startsWith("Because you follow ") ||
          seedTitle.startsWith("From your YouTube") ||
          seedTitle == "Recommended for you"
        ) seedTitle
        else "More like $seedTitle"
      val carouselTitle =
        when {
          seedTitle.startsWith("From your YouTube") -> "More from your subscriptions"
          seedTitle.startsWith("Because you follow ") -> "More from your graph"
          else -> "Up next"
        }
      group.chunked(7).forEachIndexed { chunkIdx, chunk ->
        if (emittedRelatedBlocks >= maxRelatedBlocks) return@forEachIndexed
        val hero = chunk.firstOrNull()
        if (hero != null) {
          blocks +=
            PodcastFeedBlock.HeroEpisodeCard(
              key = "rel_hero_${groupIdx}_${chunkIdx}_${hero.videoId}",
              sectionTitle = if (chunkIdx == 0) baseTitle else carouselTitle,
              item = toSongItem(hero),
              isVideoCandidate = hero.isVideoCandidate,
            )
          emittedRelatedBlocks += 1
        }
        val rest = chunk.drop(1)
        if (rest.size >= 2) {
          blocks +=
            PodcastFeedBlock.HorizontalCarousel(
              key = "rel_carousel_${groupIdx}_${chunkIdx}_${seedTitle.hashCode()}",
              title = if (chunkIdx == 0) carouselTitle else "More episodes",
              items = rest.map(::toSongItem),
            )
          emittedRelatedBlocks += 1
        } else if (rest.size == 1) {
          val extra = rest.first()
          blocks +=
            PodcastFeedBlock.HeroEpisodeCard(
              key = "rel_hero_tail_${groupIdx}_${chunkIdx}_${extra.videoId}",
              sectionTitle = carouselTitle,
              item = toSongItem(extra),
              isVideoCandidate = extra.isVideoCandidate,
            )
          emittedRelatedBlocks += 1
        }
      }
    }

    // 2.5 Personal "By Topic" shelves clustered strictly from user's own follows, subs & related graph.
    val topicUsedIds = HashSet(usedIds)
    if (filter != PodcastFeedFilter.FOLLOWING && isSignedInWithPersonalFeed) {
      val personalPool = (followedItems + relatedItems).distinctBy { it.videoId }.map(::toSongItem)
      val topicShelves =
        echo.music.iad1tya.podcast.PersonalPodcastTopicClusterer.cluster(
          items = personalPool,
          minItemsPerShelf = 3,
          maxShelves = 5,
          maxItemsPerShelf = 10,
          excludeVideoIds = usedIds.toSet(),
        )
      topicShelves.forEachIndexed { idx, shelf ->
        val fresh = shelf.items.filter { it.id !in dismissedIds }
        if (fresh.size >= 3) {
          fresh.forEach { topicUsedIds.add(it.id) }
          blocks +=
            PodcastFeedBlock.HorizontalCarousel(
              key = "personal_topic_${idx}_${shelf.topic.hashCode()}",
              title = shelf.topic,
              items = fresh,
            )
        }
      }
    }

    // 2.75 Never silently drop leftover followed / subscription episodes that didn't fit a strict
    //      topic shelf or the first 15-item "New from Following" carousel!
    val leftoverFollowed =
      followedItems
        .filter { it.videoId !in topicUsedIds && usedIds.add(it.videoId) }
        .take((relatedDisplayLimit * 8).coerceAtLeast(16))
    if (leftoverFollowed.isNotEmpty()) {
      leftoverFollowed.chunked(7).forEachIndexed { chunkIdx, chunk ->
        val hero = chunk.firstOrNull() ?: return@forEachIndexed
        val chLabel = hero.channelName.takeIf { it.isNotBlank() }?.let { "From $it" } ?: "More from Following"
        blocks +=
          PodcastFeedBlock.HeroEpisodeCard(
            key = "followed_more_hero_${chunkIdx}_${hero.videoId}",
            sectionTitle = chLabel,
            item = toSongItem(hero),
            isVideoCandidate = hero.isVideoCandidate,
          )
        val rest = chunk.drop(1)
        if (rest.size >= 2) {
          blocks +=
            PodcastFeedBlock.HorizontalCarousel(
              key = "followed_more_carousel_${chunkIdx}",
              title = "More from Following",
              items = rest.map(::toSongItem),
            )
        } else if (rest.size == 1) {
          val extra = rest.first()
          blocks +=
            PodcastFeedBlock.HeroEpisodeCard(
              key = "followed_more_tail_${chunkIdx}_${extra.videoId}",
              sectionTitle = extra.channelName.takeIf { it.isNotBlank() }?.let { "From $it" } ?: "More from Following",
              item = toSongItem(extra),
              isVideoCandidate = extra.isVideoCandidate,
            )
        }
      }
    }

    // 3. Tier 3: Taste-, topic-, and language-filtered YT Music Podcast discovery.
    //    Disabled completely when signed in with follows/subscriptions (100% direct YouTube!).
    var tier3Added = 0
    if (filter != PodcastFeedFilter.FOLLOWING && !isSignedInWithPersonalFeed && tier3Blocks.isNotEmpty()) {
      val followedNamesLower =
        followedItems.map { it.channelName.trim().lowercase() }.filter { it.isNotBlank() }.toHashSet()
      for (block in tier3Blocks) {
        if (tier3Added >= tier3DisplayLimit) break
        when (block) {
          is PodcastFeedBlock.HeroEpisodeCard -> {
            val sectionLower = block.sectionTitle.trim().lowercase()
            val matchesFollow = followedNamesLower.any { sectionLower.contains(it) }
            val ep = block.item
            val chName = ep.artists.firstOrNull()?.name.orEmpty().trim().lowercase()
            val chId = ep.artists.firstOrNull()?.id.orEmpty()
            if ((chId.isNotBlank() && chId in hidden) || (chName.isNotBlank() && chName in hidden)) {
              filteredByHidden += 1
              continue
            }
            if (
              !matchesFollow &&
                echo.music.iad1tya.podcast.SpokenContentPurityGate.matchesBlockedTopics(
                  title = ep.title,
                  sectionTitle = block.sectionTitle,
                  blockedTopics = blockedTopicSet,
                )
            ) {
              filteredByTopic += 1
              continue
            }
            val langHint =
              echo.music.iad1tya.podcast.SpokenContentPurityGate.detectLanguageHint(
                "${ep.title} ${ep.artists.firstOrNull()?.name.orEmpty()}",
              )
            if (!echo.music.iad1tya.podcast.SpokenContentPurityGate.matchesLanguagePreference(langHint, langPref)) {
              filteredByPurity += 1
              continue
            }
            if (
              !echo.music.iad1tya.podcast.SpokenContentPurityGate.evaluateEpisode(
                title = ep.title,
                durationSec = ep.duration,
                channelName = ep.artists.firstOrNull()?.name.orEmpty(),
              ).isClean
            ) {
              filteredByPurity += 1
              continue
            }
            if (ep.id in dismissedIds) {
              filteredByHidden += 1
              continue
            }
            val unplayedOk = filter != PodcastFeedFilter.UNPLAYED || progressEntries[ep.id]?.finished != true
            if (unplayedOk && usedIds.add(ep.id)) {
              blocks += block
              tier3Added += 1
            }
          }
          is PodcastFeedBlock.HorizontalCarousel -> {
            val sectionLower = block.title.trim().lowercase()
            val matchesFollow = followedNamesLower.any { sectionLower.contains(it) }
            if (
              !matchesFollow &&
                echo.music.iad1tya.podcast.SpokenContentPurityGate.matchesBlockedTopics(
                  title = "",
                  sectionTitle = block.title,
                  blockedTopics = blockedTopicSet,
                )
            ) {
              filteredByTopic += block.items.size
              continue
            }
            val filteredItems =
              block.items.filter { yt ->
                when (yt) {
                  is SongItem -> {
                    val chName = yt.artists.firstOrNull()?.name.orEmpty().trim().lowercase()
                    val chId = yt.artists.firstOrNull()?.id.orEmpty()
                    if ((chId.isNotBlank() && chId in hidden) || (chName.isNotBlank() && chName in hidden)) {
                      filteredByHidden += 1
                      return@filter false
                    }
                    if (
                      !matchesFollow &&
                        echo.music.iad1tya.podcast.SpokenContentPurityGate.matchesBlockedTopics(
                          title = yt.title,
                          sectionTitle = block.title,
                          blockedTopics = blockedTopicSet,
                        )
                    ) {
                      filteredByTopic += 1
                      return@filter false
                    }
                    if (
                      !echo.music.iad1tya.podcast.SpokenContentPurityGate.evaluateEpisode(
                        title = yt.title,
                        durationSec = yt.duration,
                        channelName = yt.artists.firstOrNull()?.name.orEmpty(),
                      ).isClean
                    ) {
                      filteredByPurity += 1
                      return@filter false
                    }
                    val langHint =
                      echo.music.iad1tya.podcast.SpokenContentPurityGate.detectLanguageHint(
                        "${yt.title} ${yt.artists.firstOrNull()?.name.orEmpty()}",
                      )
                    if (!echo.music.iad1tya.podcast.SpokenContentPurityGate.matchesLanguagePreference(langHint, langPref)) {
                      filteredByPurity += 1
                      return@filter false
                    }
                    val unplayedOk = filter != PodcastFeedFilter.UNPLAYED || progressEntries[yt.id]?.finished != true
                    unplayedOk && usedIds.add(yt.id)
                  }
                  else -> {
                    if (
                      !matchesFollow &&
                        echo.music.iad1tya.podcast.SpokenContentPurityGate.matchesBlockedTopics(
                          title = yt.title,
                          sectionTitle = block.title,
                          blockedTopics = blockedTopicSet,
                        )
                    ) {
                      filteredByTopic += 1
                      return@filter false
                    }
                    usedIds.add(yt.id)
                  }
                }
              }
            if (filteredItems.size >= 2) {
              blocks += block.copy(items = filteredItems)
              tier3Added += 1
            }
          }
        }
      }
    }

    lastDiagnostics =
      lastDiagnostics.copy(
        tier1Count = followedItems.size,
        tier2Count = relatedItems.size,
        tier3Count = tier3Added,
        filteredByPurity = filteredByPurity,
        filteredByTopic = filteredByTopic,
        filteredByHidden = filteredByHidden,
        cacheAccountMatch =
          echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.activeAccountMatches(
            YouTube.cookie,
            YouTube.dataSyncId,
          ),
      )

    // 4. Cold-start / offline fallback items from Room only if Tiers 1-3 are empty
    if (blocks.isEmpty()) {
      val discoverRemaining = discoverItems.filter { usedIds.add(it.videoId) }
      discoverRemaining.take(2).forEach { d ->
        blocks +=
          PodcastFeedBlock.HeroEpisodeCard(
            key = "disc_hero_${d.videoId}",
            sectionTitle = "Discover podcasts",
            item = toSongItem(d),
            isVideoCandidate = d.isVideoCandidate,
          )
      }
    }

    feedBlocks.value = blocks
    isCaughtUp.value = filter == PodcastFeedFilter.FOLLOWING && blocks.isNotEmpty()
  }

  init {
    // Hydrate single canonical Follow SSOT & purge orphaned BUCKET_FOLLOWED ghost rows on startup.
    viewModelScope.launch(Dispatchers.IO) {
      echo.music.iad1tya.podcast.PodcastFollowRepository.ensureHydrated(context, database, podcastShows)
    }

    // 0 ms instant startup from Room cache + reactive updates off the Main thread (zero regex/clustering jank)
    viewModelScope.launch(Dispatchers.Default) {
      combine(
        cachedFeedEntities,
        activeFilter,
        hiddenChannelKeys,
        preferredLanguage,
        combine(
          homeBlocks,
          blockedTopics,
          dismissedEpisodeIds,
          echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys,
          PodcastProgress.entries.map { map -> map.filterValues { it.finished }.keys }.distinctUntilChanged(),
        ) { t3, topics, dismissed, _, _ -> Triple(t3, topics, dismissed) },
      ) { entities, filter, hidden, lang, extra ->
        if (entities.isNotEmpty() || extra.first.isNotEmpty() || filter == PodcastFeedFilter.DOWNLOADED || filter == PodcastFeedFilter.SAVED) {
          rebuildFeedBlocksFromCache(entities, filter, hidden.toHashSet(), lang, extra.first, extra.second, extra.third)
        }
      }.collect {}
    }

    // Immediate 0 ms hydration of account- & locale-scoped Tier 3 disk snapshot + persisted UI/sync state.
    viewModelScope.launch(Dispatchers.IO) {
      val uiState = echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.readUiState(context)
      val syncState = echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.readSyncState(context)
      if (syncState.hasFreshContinuation()) {
        feSubsContinuation = syncState.feSubsContinuationToken
        feSubsHeadVideoId = syncState.feSubsHeadVideoId
        feSubsExhausted = false
      } else if (uiState.savedAtMs > 0L) {
        feSubsHeadVideoId = syncState.feSubsHeadVideoId ?: uiState.feSubsHeadVideoId
      }
      if (uiState.savedAtMs > 0L) {
        // Cold launch always opens at the top on the "All" pill (Following + Continue listening visible).
        // Scroll position and selected pill are still preserved in-memory within the same session.
        pinnedTopHeroVideoId = uiState.pinnedTopHeroVideoId
      }
      if (homeBlocks.value.isEmpty() && YouTube.cookie.isNullOrBlank()) {
        val cachedSections =
          echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.read(
            context = context,
            gl = YouTube.locale.gl,
            hl = YouTube.locale.hl,
            langPref = preferredLanguage.value,
          )
        if (cachedSections.isNotEmpty()) {
          cachedSections.forEach { seenSectionTitles.add(it.title) }
          exploreSections.value = cachedSections
          homeBlocks.value = buildBlocksFromSections(cachedSections)
          Timber.tag("PodcastPerf").d("Hydrated ${cachedSections.size} scoped Tier 3 sections from disk")
        }
      }
    }

    // Immediate feed sync whenever ANY screen follows/unfollows a channel or playlist
    viewModelScope.launch(Dispatchers.IO) {
      echo.music.iad1tya.podcast.PodcastFollowRepository.events.collect { event ->
        newEpisodesFor = null
        echo.music.iad1tya.utils.PodcastShowStore.setLastFeedSyncMsInPrefs(context, 0L)
        // Immediately rebuild cached feed so unfollowed creators vanish in < 16 ms before network!
        rebuildFeedBlocksFromCache()
        if (event.isFollowing) {
          syncFeedToRoom(force = false, allowHeavyScrape = false)
          loadNewEpisodes()
        }
      }
    }
  }

  private val _channelAvatars = MutableStateFlow<Map<String, String>>(emptyMap())
  val channelAvatars = _channelAvatars.asStateFlow()
  private val avatarRequestedKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

  /**
   * Authoritatively resolves a podcast episode's REAL YouTube uploader channel (`UC...`, clean
   * name, real avatar) strictly via [VerifiedChannelResolver] (keyed by `videoId`!).
   * NEVER fuzzy-searches by playlist/series name (`"Stories"`, `"Economy & Your Finance"`).
   */
  fun resolveChannelAvatar(item: SongItem) {
    val videoId = item.id
    if (videoId.isBlank()) return
    // Fast synchronous memory/disk cache hit
    echo.music.iad1tya.podcast.VerifiedChannelResolver.getCached(videoId)?.let { cached ->
      if (!_verifiedChannels.value.containsKey(videoId)) {
        _verifiedChannels.update { it + (videoId to cached) }
      }
      if (!cached.avatarUrl.isNullOrBlank() && !_channelAvatars.value.containsKey(videoId)) {
        _channelAvatars.update { it + (videoId to cached.avatarUrl!!) }
      }
      return
    }
    // Defer uncached avatar network calls until Wave 1 feed stops loading (avoid OkHttp contention).
    if (isLoading.value) return
    if (!avatarRequestedKeys.add(videoId)) return

    viewModelScope.launch(Dispatchers.IO) {
      try {
        val rawArtist = item.artists.firstOrNull()
        val knownCid = rawArtist?.id?.takeIf { it.startsWith("UC") && it.length >= 16 }
        val resolved =
          echo.music.iad1tya.podcast.VerifiedChannelResolver.resolve(
            videoId = videoId,
            knownChannelId = knownCid,
            knownName = if (knownCid != null) rawArtist.name else null,
          )
        if (resolved != null) {
          _verifiedChannels.update { it + (videoId to resolved) }
          if (!resolved.avatarUrl.isNullOrBlank() && resolved.avatarUrl != item.thumbnail) {
            _channelAvatars.update { it + (videoId to resolved.avatarUrl!!) }
          }
        }
      } catch (_: Exception) {
        // Keep clean initials fallback — NEVER guess a wrong logo by searching playlist name!
      }
    }
  }

  private fun isStrictChannelMatch(query: String, candidate: String): Boolean {
    fun normalize(value: String): String =
      value
        .lowercase()
        .replace(Regex("[^a-z0-9 ]"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")
        .removeSuffix(" podcast")
        .removeSuffix(" show")
        .removeSuffix(" official")
        .trim()

    val q = normalize(query)
    val c = normalize(candidate)
    return q.isNotBlank() && c == q
  }

  // ---- Discover / Follow ("Choose podcasts") ----
  val discoverShows = MutableStateFlow<List<PlaylistItem>>(emptyList())
  val discoverLoading = MutableStateFlow(false)
  val discoverQuery = MutableStateFlow("")
  val selectedDiscoverCategory = MutableStateFlow<String?>(null)

  fun loadDiscoverShows(categoryQuery: String? = null, categoryLabel: String? = null) {
    selectedDiscoverCategory.value = categoryLabel
    viewModelScope.launch(Dispatchers.IO) {
      discoverLoading.value = true
      try {
        val searchTerm =
          when {
            !categoryQuery.isNullOrBlank() -> "$categoryQuery podcast show"
            else -> "popular podcasts hindi english full show"
          }
        val items = fetchDiscoverPlaylistItems(searchTerm)
        discoverShows.value = items
      } catch (e: Exception) {
        reportException(e)
      } finally {
        discoverLoading.value = false
      }
    }
  }

  fun searchDiscoverShows(query: String) {
    discoverQuery.value = query
    selectedDiscoverCategory.value = null
    if (query.isBlank()) {
      loadDiscoverShows()
      return
    }
    viewModelScope.launch(Dispatchers.IO) {
      discoverLoading.value = true
      try {
        val items = fetchDiscoverPlaylistItems("$query podcast")
        discoverShows.value = items
      } catch (e: Exception) {
        reportException(e)
      } finally {
        discoverLoading.value = false
      }
    }
  }

  private suspend fun fetchDiscoverPlaylistItems(query: String): List<PlaylistItem> {
    val langPref = preferredLanguage.value
    val podcastResults =
      YouTube.search(query, YouTube.SearchFilter.FILTER_PODCAST)
        .getOrNull()
        ?.items
        ?.filterIsInstance<PlaylistItem>()
        .orEmpty()
    val playlistResults =
      if (podcastResults.size < 8) {
        YouTube.search(query, YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST)
          .getOrNull()
          ?.items
          ?.filterIsInstance<PlaylistItem>()
          .orEmpty()
      } else {
        emptyList()
      }
    return (podcastResults + playlistResults)
      .distinctBy { it.id }
      .filter { item ->
        echo.music.iad1tya.podcast.SpokenContentPurityGate.isCleanPodcastShow(
          title = item.title,
          subtitle = item.author?.name.orEmpty(),
        )
      }
      .filter { item ->
        val hint =
          echo.music.iad1tya.podcast.SpokenContentPurityGate.detectLanguageHint(
            "${item.title} ${item.author?.name.orEmpty()}",
          )
        echo.music.iad1tya.podcast.SpokenContentPurityGate.matchesLanguagePreference(hint, langPref)
      }
      .sortedByDescending { if (it.id.startsWith("UC")) 1 else 0 }
      .take(24)
  }

  private val toggleFollowInFlight = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

  fun toggleFollowShow(item: PlaylistItem, onResult: ((Boolean) -> Unit)? = null) {
    val rawId = item.id.trim()
    val canonicalKey = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(rawId)
    if (canonicalKey.isBlank() || !toggleFollowInFlight.add(canonicalKey)) return
    viewModelScope.launch(Dispatchers.IO) {
      try {
        echo.music.iad1tya.podcast.ShowChannelLinkStore.ensureLoaded(context)
        val currentlyFollowed =
          echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(
            echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.value,
            echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.value,
            canonicalKey,
            item.author?.id,
          )
        val targetFollow = !currentlyFollowed
        val ok =
          echo.music.iad1tya.podcast.PodcastFollowRepository.setFollowing(
            context = context,
            database = database,
            podcastShows = podcastShows,
            targetId = canonicalKey,
            follow = targetFollow,
            displayName = item.title,
            thumbnailUrl = item.thumbnail,
            linkedChannelId = item.author?.id,
          )
        newEpisodesFor = null // Force unread/new episodes refresh
        if (ok) onResult?.invoke(targetFollow)
      } catch (e: Exception) {
        reportException(e)
      } finally {
        toggleFollowInFlight.remove(canonicalKey)
      }
    }
  }

  val savedEpisodeIds = savedEpisodesStore.ids
  val savedEpisodeRecords = savedEpisodesStore.records

  private val saveToggleInFlight = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

  fun toggleSavedEpisode(
    episodeId: String,
    title: String? = null,
    showTitle: String? = null,
    showBrowseId: String? = null,
    thumbnailUrl: String? = null,
    durationMs: Long = 0L,
    onRemoteSyncFailed: (() -> Unit)? = null,
  ) {
    if (episodeId.isBlank() || !saveToggleInFlight.add(episodeId)) return
    val willSave = episodeId !in savedEpisodesStore.ids.value
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val meta =
          SongItem(
            id = episodeId,
            title = title?.takeIf { it.isNotBlank() } ?: episodeId,
            artists =
              listOfNotNull(
                showTitle?.takeIf { it.isNotBlank() }?.let { Artist(name = it, id = showBrowseId) },
              ),
            duration = (durationMs / 1000L).toInt().takeIf { it > 0 },
            thumbnail = thumbnailUrl.orEmpty(),
            musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
          ).toMediaMetadata()
        val remoteOk =
          SavedEpisodesStore.setSavedInRoomAndPrefs(
            context = context,
            database = database,
            metadata = meta,
            saved = willSave,
            showTitle = showTitle,
            showBrowseId = showBrowseId,
            autoDownload = true,
            syncWatchLater = true,
          )
        if (!remoteOk) {
          onRemoteSyncFailed?.invoke()
        }
      } finally {
        saveToggleInFlight.remove(episodeId)
      }
    }
  }

  val isUserScrolledDown = MutableStateFlow(false)
  @Volatile var savedScrollIndex: Int = 0
  @Volatile var savedScrollOffset: Int = 0
  private var pinnedTopHeroVideoId: String? = null
  private var feSubsHeadVideoId: String? = null
  private var lastUiStatePersistMs: Long = 0L

  fun setUserScrolledDown(scrolled: Boolean, firstIndex: Int = 0, firstOffset: Int = 0) {
    isUserScrolledDown.value = scrolled
    savedScrollIndex = firstIndex.coerceAtLeast(0)
    savedScrollOffset = firstOffset.coerceAtLeast(0)
    val now = System.currentTimeMillis()
    if (now - lastUiStatePersistMs >= 1_500L) {
      persistFeedUiState(now)
    }
  }

  fun persistFeedUiStateNow() {
    persistFeedUiState(System.currentTimeMillis())
  }

  private fun persistFeedUiState(nowMs: Long = System.currentTimeMillis()) {
    lastUiStatePersistMs = nowMs
    val filterName = activeFilter.value.name
    val scrollIdx = savedScrollIndex
    val scrollOff = savedScrollOffset
    val pinHero = pinnedTopHeroVideoId
    val feCont = feSubsContinuation
    val feHead = feSubsHeadVideoId
    viewModelScope.launch(Dispatchers.IO) {
      val lastSyncMs = echo.music.iad1tya.utils.PodcastShowStore.getLastFeedSyncMsFromPrefs(context)
      echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.writeUiState(
        context = context,
        state =
          echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.FeedUiState(
            savedAtMs = if (lastSyncMs > 0L) lastSyncMs else nowMs,
            activeFilterName = filterName,
            savedScrollIndex = scrollIdx,
            savedScrollOffset = scrollOff,
            pinnedTopHeroVideoId = pinHero,
          ),
      )
      echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.writeSyncState(
        context = context,
        state =
          echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.FeedSyncState(
            feSubsContinuationToken = feCont,
            feSubsHeadVideoId = feHead,
            lastDeltaCheckMs = nowMs,
          ),
      )
    }
  }

  val exploreSections = MutableStateFlow<List<HomePage.Section>>(emptyList())
  val feedBlocks = MutableStateFlow<List<PodcastFeedBlock>>(emptyList())
  val unreadShowIds = MutableStateFlow<Set<String>>(emptySet())
  val isLoading = MutableStateFlow(false)
  val isRefreshing = MutableStateFlow(false)
  val isLoadingMore = MutableStateFlow(false)
  val loadMoreError = MutableStateFlow(false)
  val paginationExhausted = MutableStateFlow(false)

  fun retryLoadMore() {
    loadMoreError.value = false
    paginationExhausted.value = false
    feSubsRetryAfterMs = 0L
    loadMorePodcastSections()
  }

  @Volatile private var continuation: String? = null
  @Volatile private var homeContinuationsDone = false
  @Volatile private var feSubsContinuation: String? = null
  @Volatile private var feSubsExhausted = false
  @Volatile private var feSubsRetryAfterMs: Long = 0L
  @Volatile private var feSubsFailureCount: Int = 0
  private var relatedDisplayLimit = 6
  private var tier3DisplayLimit = 4
  private val exhaustedRelatedSeeds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
  private var personalizedSeedsDone = false
  private var topicCursor = 0
  private var topicRound = 1
  private var blockCounter = 0
  private val seenItemIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
  private val seenSectionTitles = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

  private fun nextBlockKey(prefix: String, id: String): String {
    blockCounter += 1
    return "${prefix}_${blockCounter}_${id}"
  }

  private fun buildBlocksFromSections(
    sections: List<HomePage.Section>,
  ): List<PodcastFeedBlock> {
    val result = mutableListOf<PodcastFeedBlock>()
    for (section in sections) {
      val cleanTitle = sanitizeDiscoverySectionTitle(section.title) ?: continue
      val uniqueItems = section.items.filter { seenItemIds.add(it.id) }
      if (uniqueItems.isEmpty()) continue
      val episodes = uniqueItems.filterIsInstance<SongItem>()
      val playlists = uniqueItems.filterIsInstance<PlaylistItem>()

      if (episodes.isNotEmpty()) {
        // Feature the first 1-2 episodes as rich 16:9 Spotify-style hero cards
        val heroCount = if (episodes.size >= 3 && playlists.isEmpty()) 2 else 1
        episodes.take(heroCount).forEachIndexed { idx, ep ->
          result +=
            PodcastFeedBlock.HeroEpisodeCard(
              key = nextBlockKey("hero", ep.id),
              sectionTitle = if (idx == 0) cleanTitle else "",
              item = ep,
              isVideoCandidate = false,
            )
        }
        val remaining = episodes.drop(heroCount) + playlists
        if (remaining.size >= 2) {
          val moreLabel =
            if (cleanTitle.startsWith("Topic · ")) "More in ${cleanTitle.removePrefix("Topic · ")}"
            else "More in $cleanTitle"
          result +=
            PodcastFeedBlock.HorizontalCarousel(
              key = nextBlockKey("carousel", cleanTitle),
              title = if (heroCount > 0) moreLabel else cleanTitle,
              label = section.label,
              items = remaining,
              endpoint = section.endpoint,
            )
        } else if (remaining.size == 1 && remaining.first() is SongItem) {
          val extra = remaining.first() as SongItem
          result +=
            PodcastFeedBlock.HeroEpisodeCard(
              key = nextBlockKey("hero", extra.id),
              sectionTitle = cleanTitle,
              item = extra,
              isVideoCandidate = false,
            )
        }
      } else if (playlists.isNotEmpty()) {
        result +=
          PodcastFeedBlock.HorizontalCarousel(
            key = nextBlockKey("carousel", cleanTitle),
            title = cleanTitle,
            label = section.label,
            items = playlists,
            endpoint = section.endpoint,
          )
      }
    }
    return result
  }

  private fun filterPodcastSections(sections: List<HomePage.Section>?): List<HomePage.Section> =
    sections?.mapNotNull { section ->
      val filtered =
        section.items.filter {
          (it is SongItem && it.isPodcastEpisode) ||
            (it is PlaylistItem && it.isPodcast) ||
            (it is PlaylistItem)
        }
      filtered.takeIf { it.isNotEmpty() }?.let { section.copy(items = it) }
    } ?: emptyList()

  private suspend fun fetchAndCachePodcastHome(forceChipRefresh: Boolean = false) {
    val cachedEndpoint =
      if (!forceChipRefresh) {
        echo.music.iad1tya.utils.PodcastShowStore.getCachedPodcastChipEndpoint(context)
      } else null

    val sectionsRes =
      if (cachedEndpoint != null) {
        val fast =
          withTimeoutOrNull(5_000L) {
            YouTube.home(browseId = cachedEndpoint.first, params = cachedEndpoint.second).getOrNull()
          }
        if (fast != null && !fast.sections.isNullOrEmpty()) {
          fast
        } else {
          fetchPodcastHomeDiscoveringChip()
        }
      } else {
        fetchPodcastHomeDiscoveringChip()
      } ?: return

    continuation = sectionsRes.continuation
    if (continuation == null) homeContinuationsDone = true
    val sections = filterPodcastSections(sectionsRes.sections)
    if (sections.isNotEmpty()) {
      sections.forEach { seenSectionTitles.add(it.title) }
      exploreSections.value = sections
      homeBlocks.value = buildBlocksFromSections(sections)
      echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.write(
        context = context,
        sections = sections,
        gl = YouTube.locale.gl,
        hl = YouTube.locale.hl,
        langPref = preferredLanguage.value,
      )
    }
  }

  private suspend fun fetchPodcastHomeDiscoveringChip(): HomePage? {
    val homeRes = withTimeoutOrNull(4_500L) { YouTube.home().getOrNull() } ?: return null
    val chip = homeRes.chips?.firstOrNull { it.title.contains("podcast", ignoreCase = true) }
    val browseId = chip?.endpoint?.browseId ?: "FEmusic_home"
    val params = chip?.endpoint?.params
    echo.music.iad1tya.utils.PodcastShowStore.saveCachedPodcastChipEndpoint(context, browseId, params)
    return withTimeoutOrNull(5_000L) {
      YouTube.home(browseId = browseId, params = params).getOrNull()
    }
  }

  fun loadPodcastSections() {
    viewModelScope.launch(Dispatchers.IO) {
      val startedAt = System.currentTimeMillis()
      val offline = echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value
      isOfflineCachedFeed.value = offline
      if (cachedFeedEntities.value.isNotEmpty() || homeBlocks.value.isNotEmpty()) {
        rebuildFeedBlocksFromCache()
      }
      if (offline) {
        isLoading.value = false
        return@launch
      }

      // 15-minute sync TTL: instant 0 ms open when cached feed is still fresh,
      // BUT never skip if BUCKET_FOLLOWED is empty while follows exist or clock skewed backward!
      val lastSyncMs = echo.music.iad1tya.utils.PodcastShowStore.getLastFeedSyncMsFromPrefs(context)
      val hasFollows = echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.value.isNotEmpty()
      val hasFollowedRows =
        cachedFeedEntities.value.any {
          it.feedBucket == echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED
        }
      val clockOk = startedAt >= lastSyncMs
      val cacheFresh =
        lastSyncMs > 0L &&
          clockOk &&
          (startedAt - lastSyncMs) < FEED_SYNC_TTL_MS &&
          (cachedFeedEntities.value.isNotEmpty() || homeBlocks.value.isNotEmpty()) &&
          (!hasFollows || hasFollowedRows)
      if (cacheFresh) {
        Timber.tag("PodcastPerf").d("Cache fresh (${(startedAt - lastSyncMs) / 1000}s old) — skipping refetch")
        isLoading.value = false
        return@launch
      }

      isLoading.value = feedBlocks.value.isEmpty()
      try {
        // Wave 1 (parallel): Followed UULF RSS + live FEsubscriptions.
        // Only fall back to generic FEmusic_home when signed out OR zero follows/subs!
        coroutineScope {
          val wave1Followed = syncFollowedWave1(allowHeavyScrape = false)
          val hasPersonalFeed =
            !YouTube.cookie.isNullOrBlank() &&
              (wave1Followed.isNotEmpty() ||
                cachedFeedEntities.value.any {
                  it.feedBucket == echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED ||
                    it.seedEpisodeTitle.startsWith("From your YouTube")
                })
          if (!hasPersonalFeed) {
            fetchAndCachePodcastHome(forceChipRefresh = false)
          }
          rebuildFeedBlocksFromCache()
          isLoading.value = false
          Timber.tag("PodcastPerf").d(
            "Wave 1 rendered in ${System.currentTimeMillis() - startedAt}ms (followed=${wave1Followed.size}, personal=$hasPersonalFeed)",
          )

          // Wave 2 (non-blocking background): auto-sync YT podcast subscriptions + Watch Later + top 6 related seeds
          launch(Dispatchers.IO) {
            val currentFollowedIds =
              followed.first().mapNotNull { it.playlist.browseId }.toSet()
            val syncRes =
              echo.music.iad1tya.podcast.PodcastYouTubeSyncManager.autoSyncPodcastsIfStale(
                context = context,
                database = database,
                podcastShows = podcastShows,
                followedIds = currentFollowedIds,
                force = false,
              )
            authBannerState.value = syncRes.authState
            // Flush queued offline Watch Later ops & merge paginated Watch Later (VLWL)
            if (!YouTube.cookie.isNullOrBlank()) {
              runCatching { SavedEpisodesStore.flushPendingWatchLaterOps(context) }
              withTimeoutOrNull(8_000L) {
                YouTube.watchLaterVideos(maxItems = 150, minDurationSec = MIN_VIDEO_EPISODE_SECONDS).getOrNull()
              }?.let { wlRes ->
                if (wlRes.items.isNotEmpty()) {
                  savedEpisodesStore.mergeRemoteWatchLater(wlRes.items)
                }
              }
            }
            val seedsSource =
              if (syncRes.importedShowCount > 0) syncFollowedWave1(allowHeavyScrape = false) else wave1Followed
            syncRelatedWave2(seedsSource, force = false)
            echo.music.iad1tya.utils.PodcastShowStore.setLastFeedSyncMsInPrefs(
              context,
              System.currentTimeMillis(),
            )
            persistFeedUiState()
            lastDiagnostics =
              lastDiagnostics.copy(
                authState = syncRes.authState.name,
                feChannelsStatus = syncRes.feChannelsStatus,
                feChannelsCount = syncRes.feChannelsCount,
                elapsedMs = System.currentTimeMillis() - startedAt,
              )
            Timber.tag("PodcastPerf").d("Wave 2 finished at ${System.currentTimeMillis() - startedAt}ms (autoImported=${syncRes.importedShowCount}, auth=${syncRes.authState})")
          }
        }
      } catch (e: Exception) {
        reportException(e)
      } finally {
        isLoading.value = false
      }
    }
  }

  /**
   * True YouTube-style endless pagination across 3 live sources on every scroll trigger:
   * 1. Next page of real Gmail `FEsubscriptions` (when `feSubsContinuation` is available)
   * 2. Deeper `loadRelatedVideos()` recommendation graph hops from unseen followed/watched seeds
   * 3. Next `FEmusic_home` discovery continuation page (filtered uniformly, no 4-block dead cap!)
   */
  fun loadMorePodcastSections() {
    if (isLoadingMore.value || isLoading.value || paginationExhausted.value) return
    val filter = activeFilter.value
    if (filter == PodcastFeedFilter.DOWNLOADED || filter == PodcastFeedFilter.SAVED) return
    if (echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) return
    viewModelScope.launch(Dispatchers.IO) {
      isLoadingMore.value = true
      loadMoreError.value = false
      var addedAnything = false
      var stageAFailed = false
      var stageBFailed = false
      try {
        val dao = database.podcastIntelligenceDao
        val nowMs = System.currentTimeMillis()
        val hidden = hiddenChannelKeys.value.toHashSet()
        val blockedTopicSet = blockedTopics.value
        val existingIds = cachedFeedEntities.value.map { it.videoId }.toMutableSet()

        // Stage A: Paginate real Gmail FEsubscriptions next page (transient backoff instead of permanent lock!)
        val nextSubsToken = feSubsContinuation
        if (!feSubsExhausted && !nextSubsToken.isNullOrBlank() && nowMs >= feSubsRetryAfterMs) {
          val pageRes =
            withTimeoutOrNull(8_000L) {
              YouTube.subscriptionFeedPage(
                continuationToken = nextSubsToken,
                maxItems = 25,
                minDurationSec = MIN_VIDEO_EPISODE_SECONDS,
              ).getOrNull()
            }
          if (pageRes != null && pageRes.authState == YouTube.YouTubeAuthState.OK) {
            feSubsFailureCount = 0
            feSubsRetryAfterMs = 0L
            feSubsContinuation = pageRes.continuationToken?.takeIf { it != nextSubsToken }
            if (feSubsContinuation == null) feSubsExhausted = true
            val followedKeySet =
              echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.value
                .map { echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(it) }
                .toHashSet()
            val links = echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.value
            val newSubs =
              pageRes.items.mapIndexedNotNull { idx, ep ->
                if (!existingIds.add(ep.id)) return@mapIndexedNotNull null
                val chId = ep.artists.firstOrNull()?.id.orEmpty()
                val chName = ep.artists.firstOrNull()?.name.orEmpty()
                val isFollowedSub =
                  chId.isNotBlank() &&
                    echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(followedKeySet, links, chId)
                echo.music.iad1tya.db.entities.PodcastFeedItemEntity(
                  videoId = ep.id,
                  channelId = chId,
                  channelName = chName,
                  title = ep.title,
                  durationSec = ep.duration ?: 0,
                  thumbnailUrl = ep.thumbnail.ifBlank { "https://i.ytimg.com/vi/${ep.id}/hqdefault.jpg" },
                  publishedAtMs = EpisodeDates.parse(ep.publishedText, nowMs) ?: (nowMs - 10_000_000L - idx * 30_000L),
                  publishedLabel = ep.publishedText.orEmpty(),
                  feedBucket =
                    if (isFollowedSub) echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED
                    else echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_RELATED,
                  seedEpisodeTitle = if (isFollowedSub) "" else "From your YouTube subscriptions",
                  isVideoCandidate = true,
                  languageHint = echo.music.iad1tya.podcast.SpokenContentPurityGate.detectLanguageHint(ep.title),
                  cachedAtMs = nowMs,
                )
              }
            if (newSubs.isNotEmpty()) {
              dao.upsertFeedItems(newSubs)
              relatedDisplayLimit += 4
              addedAnything = true
            }
          } else if (pageRes?.authState == YouTube.YouTubeAuthState.SESSION_EXPIRED) {
            authBannerState.value = YouTube.YouTubeAuthState.SESSION_EXPIRED
            feSubsExhausted = true
          } else {
            stageAFailed = true
            feSubsFailureCount += 1
            feSubsRetryAfterMs = nowMs + minOf(feSubsFailureCount * 15_000L, 120_000L)
          }
        }

        // Stage B: Deeper real YouTube recommendation graph hops from unseen episodes
        val candidateSeeds =
          cachedFeedEntities.value
            .filter { it.videoId.isNotBlank() && it.videoId !in exhaustedRelatedSeeds }
            .sortedByDescending {
              if (it.feedBucket == echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED) 1 else 0
            }
            .distinctBy { it.channelId.ifBlank { it.videoId } }
            .take(2)
        if (candidateSeeds.isNotEmpty()) {
          val hopBatches =
            coroutineScope {
              candidateSeeds.map { seed ->
                async(Dispatchers.IO) {
                  val items =
                    withTimeoutOrNull(4_500L) {
                      runCatching {
                        echo.music.iad1tya.podcast.PodcastContentRepository.loadRelatedVideos(
                          videoId = seed.videoId,
                          maxItems = 12,
                        )
                      }.getOrNull()
                    }
                  if (items != null) {
                    exhaustedRelatedSeeds.add(seed.videoId)
                  }
                  seed to items
                }
              }.awaitAll()
            }
          if (hopBatches.all { it.second == null }) {
            stageBFailed = true
          }
          val hopEntities = mutableListOf<echo.music.iad1tya.db.entities.PodcastFeedItemEntity>()
          hopBatches.forEach { (seed, itemsOrNull) ->
            val items = itemsOrNull ?: return@forEach
            val seedLabel =
              seed.channelName.takeIf { it.isNotBlank() }?.let { "Because you follow $it" }
                ?: seed.title.take(40)
            items
              .filter { ep -> ep.id.isNotBlank() && existingIds.add(ep.id) }
              .filter { ep ->
                val chName = ep.artists.firstOrNull()?.name.orEmpty()
                val chId = ep.artists.firstOrNull()?.id.orEmpty()
                val chKey = chId.ifBlank { chName.trim().lowercase() }
                chKey !in hidden && chName.trim().lowercase() !in hidden
              }
              .filter { ep ->
                !echo.music.iad1tya.podcast.SpokenContentPurityGate.matchesBlockedTopics(
                  title = ep.title,
                  blockedTopics = blockedTopicSet,
                ) &&
                  echo.music.iad1tya.podcast.SpokenContentPurityGate.evaluateEpisode(
                    title = ep.title,
                    description = ep.description.orEmpty(),
                    durationSec = ep.duration,
                    channelName = ep.artists.firstOrNull()?.name.orEmpty(),
                  ).isClean
              }
              .take(8)
              .forEachIndexed { idx, ep ->
                hopEntities +=
                  echo.music.iad1tya.db.entities.PodcastFeedItemEntity(
                    videoId = ep.id,
                    channelId = ep.artists.firstOrNull()?.id.orEmpty(),
                    channelName = ep.artists.firstOrNull()?.name.orEmpty(),
                    title = ep.title,
                    durationSec = ep.duration ?: 0,
                    thumbnailUrl = ep.thumbnail.ifBlank { "https://i.ytimg.com/vi/${ep.id}/hqdefault.jpg" },
                    publishedAtMs = nowMs - 20_000_000L - idx * 30_000L,
                    publishedLabel = ep.publishedText.orEmpty(),
                    feedBucket = echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_RELATED,
                    seedEpisodeTitle = seedLabel,
                    isVideoCandidate = true,
                    languageHint = echo.music.iad1tya.podcast.SpokenContentPurityGate.detectLanguageHint(ep.title),
                    cachedAtMs = nowMs,
                  )
              }
          }
          if (hopEntities.isNotEmpty()) {
            dao.upsertFeedItems(hopEntities)
            relatedDisplayLimit += 3
            addedAnything = true
          }
        }

        // Stage C: Generic FEmusic_home fallback ONLY when signed out or zero personal feed.
        val allowGenericHome =
          shouldUseGenericHomeDiscovery(
            isSignedIn = !YouTube.cookie.isNullOrBlank(),
            followedCount =
              cachedFeedEntities.value.count {
                it.feedBucket == echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED
              },
            subscriptionItemCount =
              cachedFeedEntities.value.count {
                it.seedEpisodeTitle.startsWith("From your YouTube")
              },
          )
        if (filter != PodcastFeedFilter.FOLLOWING && allowGenericHome) {
          val prevLimit = tier3DisplayLimit
          if (homeBlocks.value.size > prevLimit) {
            tier3DisplayLimit = prevLimit + 6
            addedAnything = true
          }
          if (!homeContinuationsDone && continuation != null) {
            val cont = continuation ?: return@launch
            val nextHome = withTimeoutOrNull(6_000L) { YouTube.home(cont).getOrNull() }
            continuation = nextHome?.continuation
            if (continuation == null) homeContinuationsDone = true
            val newSections =
              filterPodcastSections(nextHome?.sections).filter { seenSectionTitles.add(it.title) }
            if (newSections.isNotEmpty()) {
              exploreSections.update { it + newSections }
              homeBlocks.update { it + buildBlocksFromSections(newSections) }
              tier3DisplayLimit += 6
              addedAnything = true
            }
          }
        }

        if (!addedAnything) {
          val totalCached = cachedFeedEntities.value.size
          val currentCap = (relatedDisplayLimit * 8).coerceAtLeast(16)
          if (totalCached > currentCap / 2 && relatedDisplayLimit < 120) {
            relatedDisplayLimit += 4
            addedAnything = true
          }
        }
        if (addedAnything) {
          loadMoreError.value = false
          paginationExhausted.value = false
          rebuildFeedBlocksFromCache()
        } else {
          val hasUnseenSeeds =
            cachedFeedEntities.value.any {
              it.videoId.isNotBlank() && it.videoId !in exhaustedRelatedSeeds
            }
          val canFetchSubs =
            !YouTube.cookie.isNullOrBlank() && !feSubsExhausted && !feSubsContinuation.isNullOrBlank()
          val canFetchHome = allowGenericHome && !homeContinuationsDone && continuation != null
          when {
            stageAFailed || stageBFailed -> {
              loadMoreError.value = true
              paginationExhausted.value = false
            }
            !canFetchSubs && !hasUnseenSeeds && !canFetchHome -> {
              paginationExhausted.value = true
              loadMoreError.value = false
            }
            else -> {
              loadMoreError.value = true
            }
          }
        }
      } catch (e: Exception) {
        loadMoreError.value = true
        reportException(e)
      } finally {
        isLoadingMore.value = false
      }
    }
  }

  /**
   * Syncs Tier 1 & Tier 2 into Room `podcast_feed_items`:
   * 1. Followed `UC...` channels via chronological `UULF` Atom RSS (>= 6 min, zero Shorts)
   *    AND followed `MPSP...`/`PL...` playlists via `podcast -> playlist -> PL Atom RSS` fallback.
   * 2. Lightweight YouTube `loadRelatedVideos()` graph seeded from followed channels
   *    ("Because you follow <Channel>") + last 3 episodes played >= 5 min or saved.
   * 3. Lightweight purity-filtered discovery fallback only for cold-start empty libraries.
   */
  private suspend fun syncFollowedWave1(
    allowHeavyScrape: Boolean,
    bypassNegativeCache: Boolean = false,
  ): List<echo.music.iad1tya.db.entities.PodcastFeedItemEntity> {
    val dao = database.podcastIntelligenceDao
    val nowMs = System.currentTimeMillis()
    val followedList = followed.first()
    val showIds = followedList.mapNotNull { it.playlist.browseId }.distinct().take(MAX_SHOWS)
    val followedKeySet =
      echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.value
        .map { echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(it) }
        .toHashSet()
    val links = echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.value

    val uulfOkCounter = java.util.concurrent.atomic.AtomicInteger(0)
    val uulfTimeoutCounter = java.util.concurrent.atomic.AtomicInteger(0)
    val allResults = java.util.Collections.synchronizedList(mutableListOf<echo.music.iad1tya.db.entities.PodcastFeedItemEntity>())

    // 1. Live Gmail YouTube FEsubscriptions feed in parallel with per-channel UULF RSS
    val feSubsJob =
      coroutineScope {
        val subsDeferred =
          if (!YouTube.cookie.isNullOrBlank()) {
            async(Dispatchers.IO) {
              withTimeoutOrNull(8_000L) {
                YouTube.subscriptionFeed(maxItems = 35, maxPages = 2, minDurationSec = MIN_VIDEO_EPISODE_SECONDS).getOrNull()
              }
            }
          } else null

        val sem = kotlinx.coroutines.sync.Semaphore(6)
        showIds
          .map { id ->
            async(Dispatchers.IO) {
              sem.acquire()
              try {
                val batch =
                  withTimeoutOrNull(8_000L) {
                    val showName =
                      followedList.firstOrNull { it.playlist.browseId == id }?.playlist?.name.orEmpty()
                    val showThumb =
                      followedList.firstOrNull { it.playlist.browseId == id }?.playlist?.thumbnailUrl.orEmpty()
                    if (id.startsWith("UC") && id.length >= 16) {
                      val uploads =
                        runCatching {
                          echo.music.iad1tya.podcast.PodcastContentRepository.fetchLatestUploadsWithFallback(
                            channelId = id,
                            maxItems = PER_SHOW + 2,
                            allowHeavyScrape = allowHeavyScrape,
                            bypassNegativeCache = bypassNegativeCache,
                          )
                        }
                          .getOrDefault(emptyList())
                          .filter { it.durationSec == null || it.durationSec!! >= MIN_VIDEO_EPISODE_SECONDS }
                          .take(PER_SHOW)
                      uploads.map { v ->
                        echo.music.iad1tya.db.entities.PodcastFeedItemEntity(
                          videoId = v.id,
                          channelId = id,
                          channelName = echo.music.iad1tya.podcast.VerifiedChannelResolver.sanitizeChannelName(showName).ifBlank { "Show" },
                          channelAvatarUrl = showThumb,
                          title = v.title,
                          durationSec = v.durationSec ?: 0,
                          thumbnailUrl = v.thumbnailUrl ?: "https://i.ytimg.com/vi/${v.id}/hqdefault.jpg",
                          publishedAtMs = v.uploadTimestampMs ?: nowMs,
                          publishedLabel = v.uploadDate.orEmpty(),
                          feedBucket = echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED,
                          isVideoCandidate = true,
                          languageHint = echo.music.iad1tya.podcast.SpokenContentPurityGate.detectLanguageHint(v.title),
                          cachedAtMs = nowMs,
                        )
                      }
                    } else {
                      val eps =
                        echo.music.iad1tya.podcast.PodcastContentRepository.fetchPlaylistUpdatesWithFallback(
                          playlistId = id,
                          showNameFallback = showName,
                          maxItems = PER_SHOW,
                          allowHeavyScrape = allowHeavyScrape,
                        )
                      eps.mapIndexed { idx, ep ->
                        val cleanName =
                          echo.music.iad1tya.podcast.VerifiedChannelResolver.sanitizeChannelName(
                            showName.ifBlank { ep.artists.firstOrNull()?.name.orEmpty() },
                          )
                        echo.music.iad1tya.db.entities.PodcastFeedItemEntity(
                          videoId = ep.id,
                          channelId = id,
                          channelName = cleanName,
                          channelAvatarUrl = showThumb,
                          title = ep.title,
                          durationSec = ep.duration ?: 0,
                          thumbnailUrl = ep.thumbnail.ifBlank { "https://i.ytimg.com/vi/${ep.id}/hqdefault.jpg" },
                          publishedAtMs = EpisodeDates.parse(ep.publishedText, nowMs) ?: (nowMs - idx * 60_000L),
                          publishedLabel = ep.publishedText.orEmpty(),
                          feedBucket = echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED,
                          isVideoCandidate = true,
                          languageHint = echo.music.iad1tya.podcast.SpokenContentPurityGate.detectLanguageHint(ep.title),
                          cachedAtMs = nowMs,
                        )
                      }
                    }
                  }
                if (batch == null) {
                  uulfTimeoutCounter.incrementAndGet()
                } else if (batch.isNotEmpty()) {
                  uulfOkCounter.incrementAndGet()
                  // Progressive write: fast channels render immediately without waiting on slow peers.
                  dao.upsertFeedItems(batch)
                  allResults.addAll(batch)
                }
              } finally {
                sem.release()
              }
            }
          }
          .awaitAll()

        subsDeferred?.await()
      }

    // Merge real Gmail FEsubscriptions long-form videos (followed -> Tier 1, other spoken subs -> Tier 2)
    val subEntities = mutableListOf<echo.music.iad1tya.db.entities.PodcastFeedItemEntity>()
    if (feSubsJob != null) {
      authBannerState.value = feSubsJob.authState
      feSubsContinuation = feSubsJob.continuationToken?.takeIf { it.isNotBlank() }
      feSubsExhausted = feSubsContinuation == null
      val newHeadId = feSubsJob.items.firstOrNull()?.id
      val alreadyCachedSubs =
        cachedFeedEntities.value.any { it.seedEpisodeTitle.startsWith("From your YouTube") }
      val deltaUnchanged =
        !bypassNegativeCache &&
          !newHeadId.isNullOrBlank() &&
          newHeadId == feSubsHeadVideoId &&
          alreadyCachedSubs
      feSubsHeadVideoId = newHeadId
      if (!deltaUnchanged) {
        feSubsJob.items.forEachIndexed { idx, ep ->
          val chId = ep.artists.firstOrNull()?.id.orEmpty()
          val chName = ep.artists.firstOrNull()?.name.orEmpty()
          val isFollowedSub =
            chId.isNotBlank() &&
              echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(followedKeySet, links, chId)
          val bucket =
            if (isFollowedSub) echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED
            else echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_RELATED
          val seed =
            if (isFollowedSub) "" else "From your YouTube subscriptions"
          subEntities +=
            echo.music.iad1tya.db.entities.PodcastFeedItemEntity(
              videoId = ep.id,
              channelId = chId,
              channelName = chName,
              title = ep.title,
              durationSec = ep.duration ?: 0,
              thumbnailUrl = ep.thumbnail.ifBlank { "https://i.ytimg.com/vi/${ep.id}/hqdefault.jpg" },
              publishedAtMs = EpisodeDates.parse(ep.publishedText, nowMs) ?: (nowMs - idx * 30_000L),
              publishedLabel = ep.publishedText.orEmpty(),
              feedBucket = bucket,
              seedEpisodeTitle = seed,
              isVideoCandidate = true,
              languageHint = echo.music.iad1tya.podcast.SpokenContentPurityGate.detectLanguageHint(ep.title),
              cachedAtMs = nowMs,
            )
        }
        if (subEntities.isNotEmpty()) {
          dao.upsertFeedItems(subEntities)
          allResults.addAll(subEntities)
        }
      }
      lastDiagnostics =
        lastDiagnostics.copy(
          feSubsStatus = feSubsJob.httpStatus,
          feSubsCount = feSubsJob.items.size,
          authState = feSubsJob.authState.name,
        )
    }

    partialTimeoutCount.value = uulfTimeoutCounter.get()
    // Derive unread dots directly from Wave 1 Room results so cold open avoids a duplicate 20-channel RSS storm.
    if (allResults.isNotEmpty()) {
      val progressEntries = PodcastProgress.entries.value
      val unread =
        allResults
          .filter { it.feedBucket == echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_FOLLOWED }
          .groupBy { it.channelId }
          .mapNotNull { (chId, eps) ->
            val latest = eps.maxByOrNull { it.publishedAtMs } ?: return@mapNotNull null
            if (progressEntries[latest.videoId]?.finished != true) chId else null
          }
          .toSet()
      unreadShowIds.value = unread
      newEpisodesFor = showIds.toSet()
      newEpisodesAtMs = nowMs
    }
    lastDiagnostics =
      lastDiagnostics.copy(
        uulfOk = uulfOkCounter.get(),
        uulfTimeout = uulfTimeoutCounter.get(),
      )

    return allResults.distinctBy { it.videoId }
  }

  private suspend fun syncRelatedWave2(
    followedItems: List<echo.music.iad1tya.db.entities.PodcastFeedItemEntity>,
    force: Boolean,
  ) {
    val dao = database.podcastIntelligenceDao
    val nowMs = System.currentTimeMillis()
    val hidden = dao.getHiddenChannelKeysOnce().toHashSet()
    val seenIds = followedItems.map { it.videoId }.toMutableSet()
    val toUpsert = mutableListOf<echo.music.iad1tya.db.entities.PodcastFeedItemEntity>()

    // Seed from ALL followed shows (UC... channels + MPSP/PL shows!) plus recent played/saved episodes
    val followedSeeds =
      followedItems
        .distinctBy { it.channelId.ifBlank { it.channelName } }
        .take(4)
        .map { it.videoId to "Because you follow ${it.channelName.ifBlank { "this show" }}" }
    val savedIds = savedEpisodeIds.value
    val playedSeeds =
      PodcastProgress.entries.value.values
        .filter { !it.isMislabelled && (it.positionMs >= 5 * 60_000L || it.finished || it.id in savedIds) }
        .sortedByDescending { it.updatedAt }
        .take(2)
        .map { it.id to it.title }
    val seedPairs = (followedSeeds + playedSeeds).distinctBy { it.first }.take(6)

    val relatedBatches =
      coroutineScope {
        seedPairs
          .map { (seedId, seedLabel) ->
            async(Dispatchers.IO) {
              val items =
                withTimeoutOrNull(4_000L) {
                  runCatching {
                    echo.music.iad1tya.podcast.PodcastContentRepository.loadRelatedVideos(
                      videoId = seedId,
                      maxItems = 10,
                    )
                  }.getOrDefault(emptyList())
                }.orEmpty()
              seedLabel to items
            }
          }
          .awaitAll()
      }

    relatedBatches.forEach { (seedLabel, related) ->
      related
        .filter { ep -> ep.id.isNotBlank() && seenIds.add(ep.id) }
        .filter { ep ->
          val chName = ep.artists.firstOrNull()?.name.orEmpty()
          val chId = ep.artists.firstOrNull()?.id.orEmpty()
          val chKey = chId.ifBlank { chName.trim().lowercase() }
          chKey !in hidden && chName.trim().lowercase() !in hidden
        }
        .filter { ep ->
          echo.music.iad1tya.podcast.SpokenContentPurityGate.evaluateEpisode(
            title = ep.title,
            description = ep.description.orEmpty(),
            durationSec = ep.duration,
            channelName = ep.artists.firstOrNull()?.name.orEmpty(),
          ).isClean
        }
        .take(10)
        .forEachIndexed { idx, ep ->
          toUpsert +=
            echo.music.iad1tya.db.entities.PodcastFeedItemEntity(
              videoId = ep.id,
              channelId = ep.artists.firstOrNull()?.id.orEmpty(),
              channelName = ep.artists.firstOrNull()?.name.orEmpty(),
              title = ep.title,
              durationSec = ep.duration ?: 0,
              thumbnailUrl = ep.thumbnail.ifBlank { "https://i.ytimg.com/vi/${ep.id}/hqdefault.jpg" },
              publishedAtMs = nowMs - idx * 30_000L,
              publishedLabel = ep.publishedText.orEmpty(),
              feedBucket = echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_RELATED,
              seedEpisodeTitle = seedLabel,
              isVideoCandidate = true,
              languageHint = echo.music.iad1tya.podcast.SpokenContentPurityGate.detectLanguageHint(ep.title),
              cachedAtMs = nowMs,
            )
        }
    }

    if ((followedItems.size + toUpsert.size) < 4 || force) {
      val langQuery =
        when (preferredLanguage.value) {
          "hindi" -> "hindi podcast full episode conversation"
          "english" -> "long form podcast full episode interview"
          else -> "best podcast full episode hindi english"
        }
      val searchItems =
        withTimeoutOrNull(4_000L) {
          YouTube.search(langQuery, YouTube.SearchFilter.FILTER_VIDEO)
            .getOrNull()
            ?.items
            ?.filterIsInstance<SongItem>()
            .orEmpty()
        }.orEmpty()
      searchItems
        .filter { ep -> ep.id.isNotBlank() && seenIds.add(ep.id) }
        .filter { ep ->
          val chName = ep.artists.firstOrNull()?.name.orEmpty()
          val chId = ep.artists.firstOrNull()?.id.orEmpty()
          val chKey = chId.ifBlank { chName.trim().lowercase() }
          chKey !in hidden && chName.trim().lowercase() !in hidden
        }
        .filter { ep ->
          echo.music.iad1tya.podcast.SpokenContentPurityGate.evaluateEpisode(
            title = ep.title,
            description = ep.description.orEmpty(),
            durationSec = ep.duration,
            channelName = ep.artists.firstOrNull()?.name.orEmpty(),
          ).isClean
        }
        .take(12)
        .forEachIndexed { idx, ep ->
          toUpsert +=
            echo.music.iad1tya.db.entities.PodcastFeedItemEntity(
              videoId = ep.id,
              channelId = ep.artists.firstOrNull()?.id.orEmpty(),
              channelName = ep.artists.firstOrNull()?.name.orEmpty(),
              title = ep.title,
              durationSec = ep.duration ?: 0,
              thumbnailUrl = ep.thumbnail.ifBlank { "https://i.ytimg.com/vi/${ep.id}/hqdefault.jpg" },
              publishedAtMs = nowMs - 1_000_000L - idx * 60_000L,
              publishedLabel = ep.publishedText.orEmpty(),
              feedBucket = echo.music.iad1tya.db.entities.PodcastFeedItemEntity.BUCKET_DISCOVER,
              isVideoCandidate = true,
              languageHint = echo.music.iad1tya.podcast.SpokenContentPurityGate.detectLanguageHint(ep.title),
              cachedAtMs = nowMs,
            )
        }
    }

    if (toUpsert.isNotEmpty()) {
      dao.upsertFeedItems(toUpsert)
      dao.pruneStaleFeedItems(nowMs - 14L * 24 * 60 * 60_000L)
      rebuildFeedBlocksFromCache()
    }
  }

  private suspend fun syncFeedToRoom(force: Boolean, allowHeavyScrape: Boolean = force) {
    val wave1 = syncFollowedWave1(allowHeavyScrape = allowHeavyScrape)
    syncRelatedWave2(wave1, force = force)
    echo.music.iad1tya.utils.PodcastShowStore.setLastFeedSyncMsInPrefs(
      context,
      System.currentTimeMillis(),
    )
  }

  private fun resetPaginationState() {
    continuation = null
    homeContinuationsDone = false
    feSubsContinuation = null
    feSubsExhausted = false
    feSubsFailureCount = 0
    feSubsRetryAfterMs = 0L
    loadMoreError.value = false
    paginationExhausted.value = false
    relatedDisplayLimit = 6
    tier3DisplayLimit = 4
    exhaustedRelatedSeeds.clear()
    personalizedSeedsDone = false
    topicCursor = 0
    topicRound = 1
    seenItemIds.clear()
    seenSectionTitles.clear()
  }

  fun refresh() {
    viewModelScope.launch(Dispatchers.IO) {
      val startedAt = System.currentTimeMillis()
      isRefreshing.value = true
      val offline = echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value
      isOfflineCachedFeed.value = offline
      try {
        if (offline) {
          rebuildFeedBlocksFromCache()
          return@launch
        }
        // Genuine Pull-to-Refresh: flush queued mutations & bypass ALL TTLs and negative caches.
        echo.music.iad1tya.spotify.LibrarySyncQueue.flushNow(context, forceRetryFailed = true)
        echo.music.iad1tya.podcast.PodcastContentRepository.clearNegativeCaches()
        echo.music.iad1tya.utils.PodcastShowStore.setLastFeedSyncMsInPrefs(context, 0L)
        newEpisodesFor = null
        newEpisodesAtMs = 0L
        resetPaginationState()
        val currentFollowedIds =
          followed.first().mapNotNull { it.playlist.browseId }.toSet()
        val syncRes =
          echo.music.iad1tya.podcast.PodcastYouTubeSyncManager.autoSyncPodcastsIfStale(
            context = context,
            database = database,
            podcastShows = podcastShows,
            followedIds = currentFollowedIds,
            force = true,
          )
        authBannerState.value = syncRes.authState
        pinnedTopHeroVideoId = null
        feSubsHeadVideoId = null
        val wave1 = syncFollowedWave1(allowHeavyScrape = true, bypassNegativeCache = true)
        if (!YouTube.cookie.isNullOrBlank()) {
          runCatching { SavedEpisodesStore.flushPendingWatchLaterOps(context) }
          withTimeoutOrNull(8_000L) {
            YouTube.watchLaterVideos(maxItems = 150, minDurationSec = MIN_VIDEO_EPISODE_SECONDS).getOrNull()
          }?.let { wlRes ->
            if (wlRes.items.isNotEmpty()) {
              savedEpisodesStore.mergeRemoteWatchLater(wlRes.items)
            }
          }
        }
        val allowGenericHome =
          shouldUseGenericHomeDiscovery(
            isSignedIn = !YouTube.cookie.isNullOrBlank(),
            followedCount = wave1.size,
            subscriptionItemCount =
              cachedFeedEntities.value.count {
                it.seedEpisodeTitle.startsWith("From your YouTube")
              },
          )
        coroutineScope {
          val homeJob =
            if (allowGenericHome) {
              async(Dispatchers.IO) { fetchAndCachePodcastHome(forceChipRefresh = true) }
            } else null
          val feedJob =
            async(Dispatchers.IO) {
              syncRelatedWave2(wave1, force = true)
              echo.music.iad1tya.utils.PodcastShowStore.setLastFeedSyncMsInPrefs(
                context,
                System.currentTimeMillis(),
              )
            }
          homeJob?.await()
          feedJob.await()
        }
        persistFeedUiState()
        loadNewEpisodes()
        rebuildFeedBlocksFromCache()
        lastDiagnostics =
          lastDiagnostics.copy(
            authState = syncRes.authState.name,
            feChannelsStatus = syncRes.feChannelsStatus,
            feChannelsCount = syncRes.feChannelsCount,
            elapsedMs = System.currentTimeMillis() - startedAt,
          )
      } catch (e: Exception) {
        reportException(e)
      } finally {
        isRefreshing.value = false
      }
    }
  }

  /** Latest episodes of the first [MAX_SHOWS] followed channels/playlists, newest first. */
  val newEpisodes = MutableStateFlow<List<SongItem>>(emptyList())
  private var newEpisodesFor: Set<String>? = null
  private var newEpisodesAtMs = 0L

  fun loadNewEpisodes() {
    viewModelScope.launch(Dispatchers.IO) {
      val followedList = followed.first()
      val showIds = followedList.mapNotNull { it.playlist.browseId }.toSet()
      val now = System.currentTimeMillis()
      if (showIds == newEpisodesFor && now >= newEpisodesAtMs && now - newEpisodesAtMs < NEW_EPISODES_TTL_MS) return@launch
      val results =
        showIds
          .take(MAX_SHOWS)
          .map { id ->
            async {
              val showName =
                followedList.firstOrNull { it.playlist.browseId == id }?.playlist?.name.orEmpty()
              val songs =
                if (id.startsWith("UC") && id.length >= 16) {
                  runCatching {
                    echo.music.iad1tya.podcast.PodcastContentRepository.fetchLatestUploadsWithFallback(
                      channelId = id,
                      maxItems = PER_SHOW + 2,
                    )
                      .filter { it.durationSec == null || it.durationSec!! >= MIN_VIDEO_EPISODE_SECONDS }
                      .take(PER_SHOW)
                      .map { v ->
                        SongItem(
                          id = v.id,
                          title = v.title,
                          artists = listOf(Artist(name = showName.ifBlank { "Show" }, id = id)),
                          duration = v.durationSec,
                          thumbnail = v.thumbnailUrl ?: "https://i.ytimg.com/vi/${v.id}/hqdefault.jpg",
                          publishedText = v.uploadDate,
                          explicit = false,
                          musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
                        )
                      }
                  }.getOrNull()
                } else {
                  echo.music.iad1tya.podcast.PodcastContentRepository
                    .fetchPlaylistUpdatesWithFallback(id, showName, PER_SHOW)
                    .takeIf { it.isNotEmpty() }
                }
              id to songs
            }
          }
          .awaitAll()
      // Offline: keep the list for the same shows, and retry next time.
      if (showIds.isNotEmpty() && results.all { it.second == null } && showIds == newEpisodesFor) {
        return@launch
      }

      val progressEntries = PodcastProgress.entries.value
      val unread = mutableSetOf<String>()
      results.forEach { (showId, songs) ->
        val latest = songs?.firstOrNull() ?: return@forEach
        val entry = progressEntries[latest.id]
        if (entry == null || !entry.finished) {
          unread += showId
        }
      }
      unreadShowIds.value = unread

      newEpisodes.value =
        results
          .mapNotNull { it.second }
          .flatten()
          .sortedByDescending { EpisodeDates.parse(it.publishedText, now) ?: 0L }
          .take(MAX_EPISODES)
      if (results.none { it.second == null }) {
        newEpisodesFor = showIds
        newEpisodesAtMs = now
      }
    }
  }

  data class PodcastSyncDiagnostics(
    val authState: String = "OK",
    val feChannelsStatus: Int? = null,
    val feChannelsCount: Int = 0,
    val feSubsStatus: Int? = null,
    val feSubsCount: Int = 0,
    val uulfOk: Int = 0,
    val uulfTimeout: Int = 0,
    val tier1Count: Int = 0,
    val tier2Count: Int = 0,
    val tier3Count: Int = 0,
    val filteredByPurity: Int = 0,
    val filteredByTopic: Int = 0,
    val filteredByHidden: Int = 0,
    val cacheAccountMatch: Boolean = true,
    val elapsedMs: Long = 0L,
  )

  companion object {
    @Volatile var lastDiagnostics: PodcastSyncDiagnostics = PodcastSyncDiagnostics()
      private set
    const val MAX_SHOWS = 20
    const val PER_SHOW = 5
    const val MAX_EPISODES = 20
    const val NEW_EPISODES_TTL_MS = 30 * 60 * 1000L
    const val FEED_SYNC_TTL_MS = 30 * 60 * 1000L // 30-min fresh SWR window (matches Home / Spotify)
    const val MIN_VIDEO_EPISODE_SECONDS = 6 * 60 // 6 min+ excludes music clips
    const val SAVED_EPISODES_PREFS = "saved_podcast_episodes"
    const val KEY_SAVED_IDS = "ids"

    /** Pure Direct-YouTube gate: never fetch generic `FEmusic_home` when signed in with follows/subs. */
    fun shouldUseGenericHomeDiscovery(
      isSignedIn: Boolean,
      followedCount: Int,
      subscriptionItemCount: Int,
    ): Boolean = !isSignedIn || (followedCount <= 0 && subscriptionItemCount <= 0)

    /** Freezes the top hero card while the user is scrolled down so background arrivals never yank scroll. */
    fun selectPinnedHero(
      followedItems: List<echo.music.iad1tya.db.entities.PodcastFeedItemEntity>,
      pinnedVideoId: String?,
      isUserScrolledDown: Boolean,
    ): echo.music.iad1tya.db.entities.PodcastFeedItemEntity? {
      if (followedItems.isEmpty()) return null
      if (isUserScrolledDown && !pinnedVideoId.isNullOrBlank()) {
        followedItems.firstOrNull { it.videoId == pinnedVideoId }?.let { return it }
      }
      return followedItems.first()
    }

    /**
     * Interleaves episodes across channels in round-robin windows of [maxPerWindow] so a
     * single high-volume news channel cannot flood an entire screen while still keeping all items.
     */
    fun interleaveByChannel(
      items: List<echo.music.iad1tya.db.entities.PodcastFeedItemEntity>,
      maxPerWindow: Int = 2,
    ): List<echo.music.iad1tya.db.entities.PodcastFeedItemEntity> {
      if (items.size <= maxPerWindow || maxPerWindow <= 0) return items
      val queues = LinkedHashMap<String, ArrayDeque<echo.music.iad1tya.db.entities.PodcastFeedItemEntity>>()
      for (item in items) {
        val key =
          item.channelId.takeIf { it.isNotBlank() }
            ?: item.channelName.trim().lowercase().takeIf { it.isNotBlank() }
            ?: item.videoId
        queues.getOrPut(key) { ArrayDeque() }.addLast(item)
      }
      if (queues.size <= 1) return items
      val result = ArrayList<echo.music.iad1tya.db.entities.PodcastFeedItemEntity>(items.size)
      while (true) {
        var emittedInRound = false
        for (q in queues.values) {
          var taken = 0
          while (taken < maxPerWindow && q.isNotEmpty()) {
            result.add(q.removeFirst())
            taken += 1
            emittedInRound = true
          }
        }
        if (!emittedInRound) break
      }
      return result
    }
  }
}

@HiltViewModel
class ArtistSongsViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  private val database: MusicDatabase,
  savedStateHandle: SavedStateHandle,
) : ViewModel() {
  val artistId: String = savedStateHandle.get<String>("artistId")!!
  val artist = database.artist(artistId).stateIn(viewModelScope, SharingStarted.Lazily, null)

  val artistPage = mutableStateOf<com.music.innertube.pages.ArtistPage?>(null)

  private val _resolvedAlbumNames = MutableStateFlow<Map<String, String>>(emptyMap())
  val resolvedAlbumNames = _resolvedAlbumNames.asStateFlow()

  private val attemptedAlbumLookupIds = mutableSetOf<String>()

  val songs =
    context.dataStore.data
      .map {
        Triple(
          (try {
              it[ArtistSongSortTypeKey]
            } catch (e: Exception) {
              null
            })
            .toEnum(ArtistSongSortType.CREATE_DATE) to
            ((try {
              it[ArtistSongSortDescendingKey]
            } catch (e: Exception) {
              null
            }) ?: true),
          (try {
            it[HideExplicitKey]
          } catch (e: Exception) {
            null
          }) ?: false,
          (try {
            it[HideVideoSongsKey]
          } catch (e: Exception) {
            null
          }) ?: false,
        )
      }
      .distinctUntilChanged()
      .flatMapLatest { (sortDesc, hideExplicit, hideVideoSongs) ->
        val (sortType, descending) = sortDesc
        database.artistSongs(artistId, sortType, descending).map {
          it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  init {
    if (!artistId.startsWith("LOCAL_ARTIST_")) {
      viewModelScope.launch(Dispatchers.IO) {
        YouTube.artist(artistId)
          .onSuccess { page -> artistPage.value = page }
          .onFailure { reportException(it) }
      }
    }

    viewModelScope.launch(Dispatchers.IO) {
      songs
        .map { list ->
          list
            .filter { s ->
              !s.song.isLocal &&
                s.album?.title.isNullOrBlank() &&
                s.song.albumName.isNullOrBlank() &&
                !_resolvedAlbumNames.value.containsKey(s.id) &&
                s.id !in attemptedAlbumLookupIds
            }
            .take(20)
        }
        .distinctUntilChangedBy { missing -> missing.map { it.id } }
        .collect { candidates ->
          val missing = candidates.filter { attemptedAlbumLookupIds.add(it.id) }
          if (missing.isEmpty()) return@collect
          YouTube.queue(videoIds = missing.map { it.id })
          .onSuccess { items ->
            val found = mutableMapOf<String, String>()
            items.forEach { item ->
              val albumTitle = item.album?.name?.takeIf { it.isNotBlank() } ?: return@forEach
              found[item.id] = albumTitle
            }
            if (found.isNotEmpty()) {
              _resolvedAlbumNames.update { it + found }
              database.transaction {
                missing.forEach { song ->
                  val albumTitle = found[song.id] ?: return@forEach
                  update(song.song.copy(albumName = albumTitle))
                }
              }
            }
          }
          .onFailure { /* offline or rate-limited; subtitle falls back cleanly to artist name */ }
      }
    }
  }
}

@HiltViewModel
class LibraryMixViewModel
@Inject
constructor(
  @ApplicationContext private val appContext: Context,
  database: MusicDatabase,
  private val downloadUtil: DownloadUtil,
  private val syncUtils: SyncUtils,
  private val spotifyLibrarySyncManager: echo.music.iad1tya.spotify.SpotifyLibrarySyncManager,
  private val activityStore: echo.music.iad1tya.ui.screens.library.LibraryActivityStore,
) : ViewModel() {
  private val _isRefreshing = MutableStateFlow(false)
  val isRefreshing = _isRefreshing.asStateFlow()

  private val _playlistsLoaded = MutableStateFlow(false)
  private val _albumsLoaded = MutableStateFlow(false)
  private val _artistsLoaded = MutableStateFlow(false)
  val hasLoaded =
    combine(_playlistsLoaded, _albumsLoaded, _artistsLoaded) { p, al, ar -> p && al && ar }
      .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  val activitySnapshot = activityStore.snapshot

  fun markOpened(key: String) = activityStore.markOpened(key)
  fun togglePin(key: String): Boolean = activityStore.togglePin(key)
  fun togglePinWithResult(key: String): echo.music.iad1tya.ui.screens.library.LibraryActivityStore.PinToggleResult =
    activityStore.togglePinWithResult(key)
  fun movePin(key: String, delta: Int) = activityStore.movePin(key, delta)
  fun setPinnedOrder(keys: List<String>) = activityStore.setPinnedOrder(keys)
  fun removeActivityKey(key: String) = activityStore.remove(key)
  fun pruneMissingPins(validKeys: Set<String>) = activityStore.pruneMissingKeys(validKeys)
  fun seedDefaultPinsOnce(candidates: List<String>) = activityStore.seedDefaultPinsOnce(candidates)

  init {
    // One-time migration of legacy Room `playlist.isPinned` into the single LibraryActivityStore SSOT
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        val roomPinnedKeys =
          database.playlists(PlaylistSortType.CREATE_DATE, true)
            .firstOrNull()
            .orEmpty()
            .filter { it.playlist.isPinned }
            .map { "playlist:${it.id}" }
        activityStore.migrateLegacyPinnedKeys(roomPinnedKeys)
      }
    }
  }
  fun syncSpotifyNow() {
    viewModelScope.launch(Dispatchers.IO) {
      _isRefreshing.value = true
      runCatching { com.music.echo.spotify.SpotifyTwoWaySyncManager.flushPendingRetries(appContext) }
      runCatching { spotifyLibrarySyncManager.syncIfNeeded(force = true) }
      _isRefreshing.value = false
    }
  }

  fun syncSpotifyIfNeeded() {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching { com.music.echo.spotify.SpotifyTwoWaySyncManager.flushPendingRetries(appContext) }
      runCatching { spotifyLibrarySyncManager.syncIfNeeded(force = false) }
    }
  }

  val syncAllLibrary = {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching { com.music.echo.spotify.SpotifyTwoWaySyncManager.flushPendingRetries(appContext) }
      runCatching { syncUtils.tryAutoSync() }
      runCatching { spotifyLibrarySyncManager.syncIfNeeded(force = false) }
    }
  }

  fun refresh() {
    viewModelScope.launch(Dispatchers.IO) {
      _isRefreshing.value = true
      runCatching { com.music.echo.spotify.SpotifyTwoWaySyncManager.flushPendingRetries(appContext) }
      runCatching { syncUtils.performFullSyncSuspend() }
      runCatching { spotifyLibrarySyncManager.syncIfNeeded(force = true) }
      _isRefreshing.value = false
    }
  }

  val topValue =
    appContext.dataStore.data
      .map {
        (try {
          it[TopSize]
        } catch (e: Exception) {
          null
        }) ?: "50"
      }
      .distinctUntilChanged()

  val likedSongsCount =
    appContext.dataStore.data
      .map {
        Pair(
          it[echo.music.iad1tya.constants.HideExplicitKey] ?: false,
          it[echo.music.iad1tya.constants.HideVideoSongsKey] ?: false,
        )
      }
      .distinctUntilChanged()
      .flatMapLatest { (hideExplicit, hideVideos) ->
        database.likedSongsCountFiltered(hideExplicit = hideExplicit, hideVideos = hideVideos)
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  // Unified count matching LibraryDownloadedScreen exactly (Room downloaded U pinnedIds U Media3 completed).
  val downloadedSongsCount =
    combine(
      database.downloadedSongsByCreateDateAsc(),
      downloadUtil.pinnedIds,
      downloadUtil.downloads,
    ) { dbSongs, pinned, dlMap ->
      buildSet {
        dbSongs.forEach { add(it.id) }
        addAll(pinned)
        dlMap.values
          .filter { it.state == androidx.media3.exoplayer.offline.Download.STATE_COMPLETED }
          .forEach { add(it.request.id) }
      }.size
    }.stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val topSongsCount =
    database.mostPlayedSongs(0L, limit = 10)
      .map { it.size }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  var artists =
    database
      .artistsBookmarked(
        ArtistSortType.CREATE_DATE,
        true,
      )
      .map { list ->
        _artistsLoaded.value = true
        list
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
  var albums =
    appContext.dataStore.data
      .map {
        (try {
          it[HideExplicitKey]
        } catch (e: Exception) {
          null
        }) ?: false
      }
      .distinctUntilChanged()
      .flatMapLatest { hideExplicit ->
        database.albumsLiked(AlbumSortType.CREATE_DATE, true).map {
          _albumsLoaded.value = true
          it.filterExplicitAlbums(hideExplicit)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
  var playlists =
    appContext.dataStore.data
      .map {
        (try {
          it[HideYoutubeShortsKey]
        } catch (e: Exception) {
          null
        }) ?: false
      }
      .distinctUntilChanged()
      .flatMapLatest { hideYoutubeShorts ->
        database.playlists(PlaylistSortType.CREATE_DATE, true).map {
          _playlistsLoaded.value = true
          it.filterYoutubeShorts(hideYoutubeShorts)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  // Metadata backfill is already handled (deferred & rate-limited) in
  // LibraryArtistsViewModel & LibraryAlbumsViewModel — do NOT duplicate N+1 loops here!
}

@HiltViewModel
class LibraryViewModel @Inject constructor() : ViewModel() {
  private val curScreen = mutableStateOf(LibraryFilter.LIBRARY)
  val filter: MutableState<LibraryFilter> = curScreen
}
