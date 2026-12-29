package com.music.innertube.pages

import com.music.echo.metadata.cleaner.ApiText
import com.music.innertube.models.Album
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.GridRenderer
import com.music.innertube.models.ItemSectionRenderer
import com.music.innertube.models.MusicCardShelfRenderer
import com.music.innertube.models.MusicCarouselShelfRenderer
import com.music.innertube.models.MusicShelfRenderer
import com.music.innertube.models.MusicTwoRowItemRenderer
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SectionListRenderer
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterBlockedArtists
import com.music.innertube.models.filterDislikedSongs
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.models.oddElements

data class HomePage(
  val chips: List<Chip>?,
  val sections: List<Section>,
  val continuation: String? = null,
) {
  data class Chip(
    val title: String,
    val endpoint: BrowseEndpoint?,
    val deselectEndPoint: BrowseEndpoint?,
    val isSelected: Boolean = false,
    val iconType: String? = null,
  ) {
    companion object {
      fun fromChipCloudChipRenderer(
        renderer: SectionListRenderer.Header.ChipCloudRenderer.Chip,
      ): Chip? {
        return Chip(
          title = renderer.chipCloudChipRenderer.text?.runs?.firstOrNull()?.text ?: return null,
          endpoint = renderer.chipCloudChipRenderer.navigationEndpoint.browseEndpoint,
          deselectEndPoint = renderer.chipCloudChipRenderer.onDeselectedCommand?.browseEndpoint,
          isSelected = renderer.chipCloudChipRenderer.isSelected,
          iconType = renderer.chipCloudChipRenderer.icon?.iconType,
        )
      }
    }
  }

  data class Section(
    val title: String,
    val label: String?,
    val thumbnail: String?,
    val endpoint: BrowseEndpoint?,
    val items: List<YTItem>,
    /** "Casuale" card leading the shelf, when YouTube ships one. */
    val shuffle: Shuffle? = null,
    /** Every item is a live stream, as in the "Listen together" stations. */
    val liveOnly: Boolean = false,
    /** Circular artist/profile avatar strictly from the shelf header (never item cover fallback). */
    val headerAvatarUrl: String? = null,
    /** Real button label sent by YT Music ("More", "Play all", etc.). */
    val actionLabel: String? = null,
    /** Play-all endpoint when YT Music provides a watch/playlist button on the shelf header. */
    val playAllEndpoint: WatchEndpoint? = null,
    /** Layout hint from MusicCarouselShelfRenderer (>= 3 means stacked song list like Quick picks). */
    val numItemsPerColumn: Int = 1,
    /** Card sizing hint from MusicCarouselShelfRenderer. */
    val itemSize: String? = null,
    /** Source InnerTube renderer name for diagnostics and layout dispatch. */
    val rendererType: String = "musicCarouselShelfRenderer",
  ) {
    /**
     * The "Listen together" stations: live streams the app cannot join. Recognized by their items,
     * whatever the language: the title alone matched only in English, so in Italian ("Da ascoltare
     * insieme") they showed.
     */
    val isStationListenTogether: Boolean
      get() {
        if (liveOnly) return true
        val titleUpper = title.uppercase()
        val labelUpper = label?.uppercase().orEmpty()
        return titleUpper.contains("LISTEN TOGETHER") ||
          (labelUpper.contains("STATION") && titleUpper.contains("LISTEN TOGETHER")) ||
          (labelUpper.contains("LISTEN TOGETHER") && titleUpper.contains("STATION"))
      }

    /** Shuffle entry point for the shelf, e.g. for Automotive "play all". */
    data class Shuffle(val title: String, val thumbnail: String?)

    companion object {
      fun fromGridRenderer(renderer: GridRenderer): Section? {
        val title = renderer.header?.gridHeaderRenderer?.title?.runs?.firstOrNull()?.text ?: return null
        val items =
          renderer.items
            .mapNotNull { it.musicTwoRowItemRenderer?.let { card -> fromMusicTwoRowItemRenderer(card) } }
            .ifEmpty { return null }
        return Section(
          title = title,
          label = null,
          thumbnail = items.firstOrNull()?.thumbnail,
          endpoint = null,
          items = items,
          rendererType = "gridRenderer",
        )
      }

      fun fromItemSectionRenderer(renderer: ItemSectionRenderer): Section? {
        val rows =
          renderer.contents
            ?.mapNotNull { it.musicResponsiveListItemRenderer }
            ?.mapNotNull { SearchSummaryPage.fromMusicResponsiveListItemRenderer(it) }
            ?.distinctBy { it.id }
            ?.ifEmpty { null }
            ?: return null
        return Section(
          title = rows.firstOrNull()?.title?.takeIf { it.isNotBlank() } ?: "Highlights",
          label = null,
          thumbnail = rows.firstOrNull()?.thumbnail,
          endpoint = null,
          items = rows,
          rendererType = "itemSectionRenderer",
        )
      }

      fun fromMusicCardShelfRenderer(renderer: MusicCardShelfRenderer): Section? {
        val headerTitle =
          renderer.header?.musicCardShelfHeaderBasicRenderer?.title?.runs?.firstOrNull()?.text
            ?: renderer.title.runs?.firstOrNull()?.text
            ?: return null
        val heroItem = SearchSummaryPage.fromMusicCardShelfRenderer(renderer)
        val previewItems =
          renderer.contents
            ?.mapNotNull { it.musicResponsiveListItemRenderer }
            ?.mapNotNull { SearchSummaryPage.fromMusicResponsiveListItemRenderer(it) }
            .orEmpty()
        val allItems = (listOfNotNull(heroItem) + previewItems).distinctBy { it.id }.ifEmpty { return null }
        return Section(
          title = headerTitle,
          label = renderer.subtitle.runs?.joinToString("") { it.text }?.takeIf { it.isNotBlank() },
          thumbnail = heroItem?.thumbnail ?: allItems.firstOrNull()?.thumbnail,
          endpoint = renderer.onTap.browseEndpoint,
          items = allItems,
          rendererType = "musicCardShelfRenderer",
        )
      }

      fun fromMusicShelfRenderer(renderer: MusicShelfRenderer): Section? {
        val title = renderer.title?.runs?.firstOrNull()?.text ?: return null
        val items =
          renderer.contents
            ?.mapNotNull { it.musicResponsiveListItemRenderer }
            ?.mapNotNull { SearchSummaryPage.fromMusicResponsiveListItemRenderer(it) }
            ?.distinctBy { it.id }
            ?.ifEmpty { null } ?: return null
        return Section(
          title = title,
          label = null,
          thumbnail = items.firstOrNull()?.thumbnail,
          endpoint = renderer.moreContentButton?.buttonRenderer?.navigationEndpoint?.browseEndpoint
            ?: renderer.bottomEndpoint?.browseEndpoint,
          items = items,
          actionLabel = renderer.moreContentButton?.buttonRenderer?.text?.runs?.firstOrNull()?.text,
          playAllEndpoint =
            renderer.moreContentButton?.buttonRenderer?.navigationEndpoint?.watchEndpoint
              ?: renderer.moreContentButton?.buttonRenderer?.navigationEndpoint?.watchPlaylistEndpoint,
          rendererType = "musicShelfRenderer",
        )
      }

      fun fromMusicCarouselShelfRenderer(renderer: MusicCarouselShelfRenderer): Section? {
        val basicHeader = renderer.header?.musicCarouselShelfBasicHeaderRenderer ?: return null
        val headerAvatar = basicHeader.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl()
        val moreBtn = basicHeader.moreContentButton?.buttonRenderer
        val moreBtnNav = moreBtn?.navigationEndpoint ?: moreBtn?.command
        return Section(
          title = basicHeader.title.runs?.firstOrNull()?.text ?: return null,
          label = basicHeader.strapline?.runs?.firstOrNull()?.text,
          thumbnail =
            headerAvatar
              ?: renderer.contents.firstNotNullOfOrNull {
                it.musicShuffleRenderer?.getThumbnailUrl()
              }
              ?: renderer.contents
                .mapNotNull { it.musicTwoRowItemRenderer }
                .mapNotNull { itemThumbnailUrl(it) }
                .firstOrNull()
              ?: renderer.contents.firstNotNullOfOrNull {
                it.musicMultiRowListItemRenderer
                  ?.thumbnail
                  ?.musicThumbnailRenderer
                  ?.getThumbnailUrl()
              },
          endpoint = moreBtnNav?.browseEndpoint,
          headerAvatarUrl = headerAvatar,
          actionLabel = moreBtn?.text?.runs?.joinToString("") { it.text }?.trim()?.takeIf { it.isNotBlank() },
          playAllEndpoint = moreBtnNav?.watchEndpoint ?: moreBtnNav?.watchPlaylistEndpoint,
          numItemsPerColumn = (renderer.numItemsPerColumn ?: 1).coerceAtLeast(1),
          itemSize = renderer.itemSize.takeIf { it.isNotBlank() },
          rendererType = "musicCarouselShelfRenderer",
          items =
            renderer.contents
              .mapNotNull { content ->
                content.musicTwoRowItemRenderer?.let { fromMusicTwoRowItemRenderer(it) }
                  ?: content.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it) }
                  // Shelves of list rows ("Quick picks", often "Listen again"): they were dropped,
                  // whole sections with them. They are read as in the search results.
                  ?: content.musicResponsiveListItemRenderer?.let {
                    SearchSummaryPage.fromMusicResponsiveListItemRenderer(it)
                  }
              }
              .ifEmpty {
                return null
              },
          // A live stream carries a badge under its title that is not an inline one (the
          // explicit badge is): stations are live streams only.
          liveOnly =
            renderer.contents
              .filter { it.musicShuffleRenderer == null }
              .let { cards ->
                cards.isNotEmpty() &&
                  cards.all { content ->
                    // A live stream is a video with that badge: podcast cards carry badges of
                    // their own, and counting them hid the Podcast chip's shelves.
                    val card = content.musicTwoRowItemRenderer ?: return@all false
                    card.navigationEndpoint.watchEndpoint?.videoId != null &&
                      card.musicVideoType != "MUSIC_VIDEO_TYPE_PODCAST_EPISODE" &&
                      card.subtitleBadges?.any { it.musicInlineBadgeRenderer == null } == true
                  }
              },
          shuffle =
            renderer.contents.firstNotNullOfOrNull { content ->
              content.musicShuffleRenderer?.let { shuffleRenderer ->
                Shuffle(
                  title =
                    shuffleRenderer.title?.runs?.firstOrNull()?.text?.let(ApiText::clean)
                      ?: "Shuffle",
                  thumbnail = shuffleRenderer.getThumbnailUrl(),
                )
              }
            },
        )
      }

      private val YEAR_REGEX = Regex("""\b(19|20)\d{2}\b""")
      private val EXACT_YEAR_REGEX = Regex("""^\d{4}$""")

      private fun itemThumbnailUrl(renderer: MusicTwoRowItemRenderer): String? =
        renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl()
          ?: renderer.thumbnailRenderer.croppedSquareThumbnailRenderer?.getThumbnailUrl()

      private fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): YTItem? {
        PodcastPage.show(renderer)?.let {
          return it
        }
        PodcastPage.episode(renderer)?.let {
          return it
        }
        return when {
          renderer.isSong -> {
            val subtitleRuns = renderer.subtitle?.runs?.oddElements() ?: return null
            SongItem(
              id = renderer.navigationEndpoint.watchEndpoint?.videoId ?: return null,
              title = renderer.title.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: return null,
              artists =
                subtitleRuns
                  .filter { run ->
                    run.navigationEndpoint?.browseEndpoint?.browseId?.startsWith("UC") == true ||
                      (run.navigationEndpoint?.browseEndpoint != null &&
                        run.navigationEndpoint.browseEndpoint.browseId.startsWith("MPREb_") != true)
                  }
                  .map { run ->
                    Artist(
                      name = ApiText.clean(run.text),
                      id = run.navigationEndpoint?.browseEndpoint?.browseId,
                    )
                  }
                  .ifEmpty {
                    subtitleRuns.firstOrNull()?.let { run ->
                      listOf(Artist(name = ApiText.clean(run.text), id = null))
                    } ?: emptyList()
                  },
              album =
                subtitleRuns
                  .firstOrNull {
                    it.navigationEndpoint?.browseEndpoint?.browseId?.startsWith("MPREb_") == true
                  }
                  ?.let {
                    Album(
                      name = ApiText.clean(it.text),
                      id = it.navigationEndpoint?.browseEndpoint?.browseId ?: return@let null,
                    )
                  },
              duration = null,
              musicVideoType = renderer.musicVideoType,
              playsText =
                subtitleRuns
                  .map { ApiText.clean(it.text) }
                  .firstOrNull {
                    it.contains("play", ignoreCase = true) ||
                      it.contains("view", ignoreCase = true) ||
                      it.contains("watching", ignoreCase = true)
                  },
              thumbnail =
                renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
              explicit =
                renderer.subtitleBadges?.any {
                  it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
                } == true,
            )
          }
          renderer.isAlbum -> {
            val subtitleRuns = renderer.subtitle?.runs?.oddElements().orEmpty()
            val firstSubtitle = subtitleRuns.firstOrNull()?.text?.let(ApiText::clean)
            val releaseType =
              firstSubtitle?.takeIf {
                it.equals("Album", ignoreCase = true) ||
                  it.equals("Single", ignoreCase = true) ||
                  it.equals("EP", ignoreCase = true) ||
                  it.equals("Audiobook", ignoreCase = true)
              }
            val parsedYear =
              subtitleRuns.firstNotNullOfOrNull { run ->
                YEAR_REGEX.find(run.text)?.value?.toIntOrNull()
              }
            val artistRuns =
              subtitleRuns
                .drop(if (releaseType != null) 1 else 0)
                .filterNot { EXACT_YEAR_REGEX.matches(it.text.trim()) }
            val browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null
            val overlayPlaylistId =
              renderer.thumbnailOverlay
                ?.musicItemThumbnailOverlayRenderer
                ?.content
                ?.musicPlayButtonRenderer
                ?.playNavigationEndpoint
                ?.watchPlaylistEndpoint
                ?.playlistId
                .orEmpty()
            AlbumItem(
              browseId = browseId,
              playlistId = overlayPlaylistId,
              title = renderer.title.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: return null,
              artists =
                artistRuns.map {
                  Artist(
                    name = ApiText.clean(it.text),
                    id = it.navigationEndpoint?.browseEndpoint?.browseId,
                  )
                },
              year = parsedYear,
              thumbnail =
                renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
              explicit =
                renderer.subtitleBadges?.find {
                  it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
                } != null,
              releaseType = releaseType,
            )
          }
          renderer.isPlaylist -> {
            val subtitleRuns = renderer.subtitle?.runs?.oddElements().orEmpty()
            val authorName = subtitleRuns.firstOrNull()?.text?.let(ApiText::clean)
            val extraMeta =
              subtitleRuns
                .drop(1)
                .map { ApiText.clean(it.text) }
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .takeIf { it.isNotBlank() }
            PlaylistItem(
              id =
                renderer.navigationEndpoint.browseEndpoint?.browseId?.removePrefix("VL")
                  ?: return null,
              title = renderer.title.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: return null,
              author =
                Artist(
                  name = authorName ?: "YouTube Music",
                  id = subtitleRuns.firstOrNull()?.navigationEndpoint?.browseEndpoint?.browseId,
                ),
              songCountText = extraMeta,
              thumbnail =
                renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
              playEndpoint =
                renderer.thumbnailOverlay
                  ?.musicItemThumbnailOverlayRenderer
                  ?.content
                  ?.musicPlayButtonRenderer
                  ?.playNavigationEndpoint
                  ?.watchPlaylistEndpoint,
              shuffleEndpoint =
                renderer.menu
                  ?.menuRenderer
                  ?.items
                  ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MUSIC_SHUFFLE" }
                  ?.menuNavigationItemRenderer
                  ?.navigationEndpoint
                  ?.watchPlaylistEndpoint,
              radioEndpoint =
                renderer.menu
                  ?.menuRenderer
                  ?.items
                  ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MIX" }
                  ?.menuNavigationItemRenderer
                  ?.navigationEndpoint
                  ?.watchPlaylistEndpoint,
            )
          }
          renderer.isArtist -> {
            ArtistItem(
              id = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
              title = renderer.title.runs?.lastOrNull()?.text?.let(ApiText::clean) ?: return null,
              thumbnail =
                renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
              shuffleEndpoint =
                renderer.menu
                  ?.menuRenderer
                  ?.items
                  ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MUSIC_SHUFFLE" }
                  ?.menuNavigationItemRenderer
                  ?.navigationEndpoint
                  ?.watchPlaylistEndpoint,
              radioEndpoint =
                renderer.menu
                  ?.menuRenderer
                  ?.items
                  ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MIX" }
                  ?.menuNavigationItemRenderer
                  ?.navigationEndpoint
                  ?.watchPlaylistEndpoint,
            )
          }
          else -> null
        }
      }
    }
  }

  fun filterBlockedArtists() =
    copy(sections = sections.map { it.copy(items = it.items.filterBlockedArtists()) })

  fun filterDislikedSongs() =
    copy(sections = sections.map { it.copy(items = it.items.filterDislikedSongs()) })

  fun filterExplicit(enabled: Boolean = true) =
    if (enabled) {
      copy(sections = sections.map { it.copy(items = it.items.filterExplicit()) })
    } else this

  fun filterVideoSongs(disableVideos: Boolean = false) =
    if (disableVideos) {
      copy(
        sections =
          sections.map { section -> section.copy(items = section.items.filterVideoSongs(true)) },
      )
    } else this
}
