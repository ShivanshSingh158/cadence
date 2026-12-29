package echo.music.iad1tya.spotify.models

import kotlinx.serialization.Serializable

@Serializable
enum class BrowseSectionKind {
  MORE_FOR_YOU,
  GENRES,
  PODCASTS,
  EXPLORE,
  OTHER,
}

@Serializable
data class SpotifyBrowseCard(
  val uri: String,
  val pageId: String,
  val title: String,
  val backgroundColorHex: String? = null,
  val imageUrl: String? = null,
  val fallbackQuery: String = title,
)

@Serializable
data class SpotifyBrowseSection(
  val id: String,
  val title: String,
  val kind: BrowseSectionKind,
  val items: List<SpotifyBrowseCard>,
)

@Serializable
data class SpotifyBrowseHub(
  val sections: List<SpotifyBrowseSection>,
  val source: String = "spotify_browse_all",
) {
  fun sectionOf(kind: BrowseSectionKind): SpotifyBrowseSection? =
    sections.firstOrNull { it.kind == kind && it.items.isNotEmpty() }

  fun allGenreCards(): List<SpotifyBrowseCard> =
    sections
      .filter { it.kind == BrowseSectionKind.GENRES }
      .flatMap { it.items }
      .distinctBy { it.title.lowercase() }
}

@Serializable
data class SpotifySubFilterChip(
  val id: String,
  val title: String,
  val uri: String? = null,
  val query: String = title,
)

data class SpotifyCategoryPage(
  val title: String,
  val sections: List<SpotifyHomeFeedSection>,
  val subChips: List<SpotifySubFilterChip> = emptyList(),
  val source: String = "spotify_browse_page",
  val headerImageUrl: String? = null,
  val headerColorHex: String? = null,
)

data class SpotifyArtistExternalLink(
  val label: String,
  val url: String,
)

data class SpotifyArtistOverview(
  val id: String,
  val name: String,
  val avatarUrl: String? = null,
  val headerImageUrl: String? = null,
  val monthlyListeners: Long? = null,
  val verified: Boolean = false,
  val biography: String? = null,
  val externalLinks: List<SpotifyArtistExternalLink> = emptyList(),
)
