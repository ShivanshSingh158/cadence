package echo.music.iad1tya.ui.screens.home

import androidx.compose.runtime.Immutable
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.music.innertube.pages.HomePage
import com.music.innertube.pages.MoodAndGenres
import echo.music.iad1tya.spotify.models.SpotifyBrowseCard
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection

enum class HomeFilterChipSource {
  SPOTIFY_GENRE,
  YOUTUBE_CHIP,
  RADIO,
}

@Immutable
data class HomeFilterChip(
  val id: String,
  val title: String,
  val source: HomeFilterChipSource,
  val spotifyCard: SpotifyBrowseCard? = null,
  val ytChip: HomePage.Chip? = null,
)

enum class HomeArchetype {
  SPOTIFY_GREETING,
  SPOTIFY_SUB_CHIPS,
  SPOTIFY_SECTION,
  QUICK_RESUME,
  PICKED_FOR_YOU,
  SPOTLIGHT,
  WIDE_SHELF,
  RECENTS_ROW,
  ARTIST_FEATURE,
  QUICK_PICKS_LIST,
  MOOD_GRID,
  VIDEO_ROW,
  DISCOVERY_PAIR,
}

enum class HomeFeedStage {
  PRIMARY_HOME,
  MOOD_CHIPS,
  ARTIST_GRAPH,
  EXPLORE_GENRES,
  TASTE_RADIO,
}

enum class QuickTileSpecial {
  NONE,
  LIKED_SONGS,
  DOWNLOADED,
}

enum class QuickTileSource {
  LOCAL_OR_YT,
  SPOTIFY,
  PODCAST,
}

@Immutable
data class HomeQuickTile(
  val key: String,
  val title: String,
  val thumbnailUrl: String?,
  val item: YTItem? = null,
  val special: QuickTileSpecial = QuickTileSpecial.NONE,
  val isArtist: Boolean = false,
  val source: QuickTileSource = QuickTileSource.LOCAL_OR_YT,
  val spotifyPlaylistId: String? = null,
  val podcastShowId: String? = null,
  val podcastEpisodeId: String? = null,
  val progressFraction: Float? = null,
  val remainingLabel: String? = null,
  val lastPlayedAtMs: Long = 0L,
)

@Immutable
sealed interface HomeFeedBlock {
  val key: String
  val archetype: HomeArchetype

  @Immutable
  data class SpotifyGreeting(
    override val key: String,
    val text: String,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.SPOTIFY_GREETING
  }

  @Immutable
  data class SpotifySubChips(
    override val key: String,
    val chips: List<echo.music.iad1tya.spotify.models.SpotifySubFilterChip>,
    val selectedChipId: String? = null,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.SPOTIFY_SUB_CHIPS
  }

  @Immutable
  data class SpotifySection(
    override val key: String,
    val sectionKey: String,
    val title: String,
    val items: List<SpotifyHomeFeedItem>,
    val headerEntityName: String? = null,
    val headerEntityUri: String? = null,
    val headerEntityImageUrl: String? = null,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.SPOTIFY_SECTION
  }

  @Immutable
  data class QuickResume(
    override val key: String,
    val tiles: List<HomeQuickTile>,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.QUICK_RESUME
  }

  @Immutable
  data class PickedForYou(
    override val key: String,
    val items: List<PickedForYouItem>,
    val isLoading: Boolean = false,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.PICKED_FOR_YOU
  }

  @Immutable
  data class Spotlight(
    override val key: String,
    val eyebrow: String,
    val heading: String,
    val avatarUrl: String?,
    val item: YTItem,
    val badge: String,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.SPOTLIGHT
  }

  @Immutable
  data class WideShelf(
    override val key: String,
    val title: String,
    val eyebrow: String?,
    val items: List<YTItem>,
    val browseEndpoint: BrowseEndpoint? = null,
    val headerAvatarUrl: String? = null,
    val actionLabel: String? = null,
    val playAllEndpoint: WatchEndpoint? = null,
    val numItemsPerColumn: Int = 1,
    val isVideoShelf: Boolean = false,
    val isStackedSongs: Boolean = false,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.WIDE_SHELF
  }

  @Immutable
  data class RecentsRow(
    override val key: String,
    val items: List<YTItem>,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.RECENTS_ROW
  }

  @Immutable
  data class ArtistFeature(
    override val key: String,
    val eyebrow: String,
    val artistName: String,
    val artistId: String?,
    val avatarUrl: String?,
    val items: List<YTItem>,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.ARTIST_FEATURE
  }

  @Immutable
  data class QuickPicksList(
    override val key: String,
    val title: String,
    val songs: List<SongItem>,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.QUICK_PICKS_LIST
  }

  @Immutable
  data class MoodGrid(
    override val key: String,
    val moods: List<MoodAndGenres.Item>,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.MOOD_GRID
  }

  @Immutable
  data class VideoRow(
    override val key: String,
    val title: String,
    val videos: List<SongItem>,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.VIDEO_ROW
  }

  @Immutable
  data class DiscoveryPair(
    override val key: String,
    val title: String,
    val items: List<YTItem>,
  ) : HomeFeedBlock {
    override val archetype: HomeArchetype = HomeArchetype.DISCOVERY_PAIR
  }
}

@Immutable
data class PersonalizedSpotlight(
  val item: com.music.innertube.models.AlbumItem,
  val artistName: String,
  val artistAvatarUrl: String?,
)

@Immutable
data class HomeFeedInput(
  val homePage: HomePage?,
  val quickTiles: List<HomeQuickTile>,
  val recents: List<YTItem>,
  val quickPickSongs: List<SongItem>,
  val forgottenSongs: List<SongItem>,
  val newReleaseAlbums: List<YTItem>,
  val artistRecommendations: List<HomeArtistSeedShelf>,
  val moods: List<MoodAndGenres.Item>,
  val extraShelves: List<HomePage.Section>,
  val isChipFiltered: Boolean,
  val hideVideoSongs: Boolean,
  val personalizedSpotlight: PersonalizedSpotlight? = null,
  val spotifyHomeSections: List<SpotifyHomeFeedSection> = emptyList(),
  val spotifyGreeting: String? = null,
  val selectedSpotifyGenreTitle: String? = null,
  val selectedGenreSections: List<SpotifyHomeFeedSection> = emptyList(),
  val selectedGenreSubChips: List<echo.music.iad1tya.spotify.models.SpotifySubFilterChip> = emptyList(),
  val selectedGenreSubChipId: String? = null,
  val shuffleSeed: Int = 0,
  val pickedForYouPlaylists: List<PickedForYouItem> = emptyList(),
  val showPickedForYouSkeleton: Boolean = false,
)

@Immutable
data class HomeArtistSeedShelf(
  val key: String,
  val artistName: String,
  val artistId: String?,
  val avatarUrl: String?,
  val items: List<YTItem>,
)
