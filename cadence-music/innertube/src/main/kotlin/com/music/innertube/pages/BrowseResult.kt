package com.music.innertube.pages

import com.music.innertube.models.GridRenderer
import com.music.innertube.models.MusicCarouselShelfRenderer
import com.music.innertube.models.MusicResponsiveListItemRenderer
import com.music.innertube.models.MusicTwoRowItemRenderer
import com.music.innertube.models.SectionListRenderer
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterBlockedArtists
import com.music.innertube.models.filterDislikedSongs
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.models.filterYoutubeShorts
import com.music.innertube.models.response.BrowseResponse

data class BrowseResult(
  val title: String?,
  val items: List<Item>,
) {
  data class Item(
    val title: String?,
    val items: List<YTItem>,
  )

  /** Artwork of the first item that has one, e.g. the first playlist of a mood page. */
  val artworkUrl: String?
    get() =
      items.firstNotNullOfOrNull { section ->
        section.items.firstNotNullOfOrNull { it.thumbnail?.takeIf(String::isNotBlank) }
      }

  companion object {
    private fun parseTwoRow(renderer: MusicTwoRowItemRenderer): YTItem? =
      PodcastPage.show(renderer)
        ?: PodcastPage.episode(renderer)
        ?: RelatedPage.fromMusicTwoRowItemRenderer(renderer)

    private fun parseResponsiveRow(renderer: MusicResponsiveListItemRenderer): YTItem? =
      PodcastPage.show(renderer)
        ?: PodcastPage.episode(renderer)
        ?: SearchSummaryPage.fromMusicResponsiveListItemRenderer(renderer)

    private fun parseSectionContents(contents: List<SectionListRenderer.Content>?): List<Item> =
      contents
        ?.mapNotNull { content ->
          when {
            content.gridRenderer != null -> {
              BrowseResult.Item(
                title =
                  content.gridRenderer.header
                    ?.gridHeaderRenderer
                    ?.title
                    ?.runs
                    ?.firstOrNull()
                    ?.text,
                items =
                  content.gridRenderer.items
                    .mapNotNull(GridRenderer.Item::musicTwoRowItemRenderer)
                    .mapNotNull(::parseTwoRow),
              ).takeIf { it.items.isNotEmpty() }
            }
            content.musicCarouselShelfRenderer != null -> {
              BrowseResult.Item(
                title =
                  content.musicCarouselShelfRenderer.header
                    ?.musicCarouselShelfBasicHeaderRenderer
                    ?.title
                    ?.runs
                    ?.firstOrNull()
                    ?.text,
                items =
                  content.musicCarouselShelfRenderer.contents.mapNotNull { item ->
                    item.musicTwoRowItemRenderer?.let(::parseTwoRow)
                      ?: item.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it, null) }
                      ?: item.musicResponsiveListItemRenderer?.let(::parseResponsiveRow)
                  },
              ).takeIf { it.items.isNotEmpty() }
            }
            content.musicShelfRenderer != null -> {
              BrowseResult.Item(
                title = content.musicShelfRenderer.title?.runs?.firstOrNull()?.text,
                items =
                  content.musicShelfRenderer.contents.orEmpty().mapNotNull { item ->
                    item.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it, null) }
                      ?: item.musicResponsiveListItemRenderer?.let(::parseResponsiveRow)
                  },
              ).takeIf { it.items.isNotEmpty() }
            }
            content.musicPlaylistShelfRenderer != null -> {
              BrowseResult.Item(
                title = null,
                items =
                  content.musicPlaylistShelfRenderer.contents.mapNotNull { item ->
                    item.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it, null) }
                      ?: item.musicResponsiveListItemRenderer?.let(::parseResponsiveRow)
                  },
              ).takeIf { it.items.isNotEmpty() }
            }
            content.itemSectionRenderer != null -> {
              BrowseResult.Item(
                title = null,
                items =
                  content.itemSectionRenderer.contents.orEmpty().mapNotNull { item ->
                    item.musicResponsiveListItemRenderer?.let(::parseResponsiveRow)
                  },
              ).takeIf { it.items.isNotEmpty() }
            }
            else -> null
          }
        }
        .orEmpty()

    fun fromBrowseResponse(response: BrowseResponse): BrowseResult {
      val primarySections =
        response.contents
          ?.singleColumnBrowseResultsRenderer
          ?.tabs
          ?.firstOrNull()
          ?.tabRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
      val twoColSecondary =
        response.contents
          ?.twoColumnBrowseResultsRenderer
          ?.secondaryContents
          ?.sectionListRenderer
          ?.contents
      val twoColPrimary =
        response.contents
          ?.twoColumnBrowseResultsRenderer
          ?.tabs
          ?.firstOrNull()
          ?.tabRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
      val directSections = response.contents?.sectionListRenderer?.contents

      val parsedItems =
        parseSectionContents(primarySections)
          .ifEmpty { parseSectionContents(twoColSecondary) }
          .ifEmpty { parseSectionContents(directSections) }
          .ifEmpty { parseSectionContents(twoColPrimary) }

      val resolvedTitle =
        response.header?.musicHeaderRenderer?.title?.runs?.firstOrNull()?.text
          ?: response.header?.musicDetailHeaderRenderer?.title?.runs?.firstOrNull()?.text
          ?: response.header?.musicVisualHeaderRenderer?.title?.runs?.firstOrNull()?.text
          ?: twoColPrimary
            ?.firstOrNull()
            ?.let {
              it.musicResponsiveHeaderRenderer?.title?.runs?.firstOrNull()?.text
                ?: it.musicEditablePlaylistDetailHeaderRenderer
                  ?.header
                  ?.musicResponsiveHeaderRenderer
                  ?.title
                  ?.runs
                  ?.firstOrNull()
                  ?.text
            }

      return BrowseResult(
        title = resolvedTitle,
        items = parsedItems,
      )
    }
  }

  fun filterBlockedArtists() =
    copy(
      items =
        items.mapNotNull {
          it.copy(
            items =
              it.items.filterBlockedArtists().ifEmpty {
                return@mapNotNull null
              },
          )
        },
    )

  fun filterDislikedSongs() =
    copy(
      items =
        items.mapNotNull {
          it.copy(
            items =
              it.items.filterDislikedSongs().ifEmpty {
                return@mapNotNull null
              },
          )
        },
    )

  fun filterExplicit(enabled: Boolean = true) =
    if (enabled) {
      copy(
        items =
          items.mapNotNull {
            it.copy(
              items =
                it.items.filterExplicit().ifEmpty {
                  return@mapNotNull null
                },
            )
          },
      )
    } else {
      this
    }

  fun filterVideoSongs(disableVideos: Boolean = false) =
    if (disableVideos) {
      copy(
        items =
          items.mapNotNull {
            it.copy(
              items =
                it.items.filterVideoSongs(true).ifEmpty {
                  return@mapNotNull null
                },
            )
          },
      )
    } else {
      this
    }

  fun filterYoutubeShorts(enabled: Boolean = false) =
    if (enabled) {
      copy(
        items =
          items.mapNotNull {
            it.copy(
              items =
                it.items.filterYoutubeShorts(true).ifEmpty {
                  return@mapNotNull null
                },
            )
          },
      )
    } else {
      this
    }
}
