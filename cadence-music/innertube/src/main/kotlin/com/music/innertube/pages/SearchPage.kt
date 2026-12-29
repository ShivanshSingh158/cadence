package com.music.innertube.pages

import com.music.echo.metadata.cleaner.ApiText
import com.music.innertube.models.Album
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.MusicResponsiveListItemRenderer
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.models.clean
import com.music.innertube.models.oddElements
import com.music.innertube.models.splitBySeparator
import com.music.innertube.utils.parseTime

data class SearchResult(
  val items: List<YTItem>,
  val continuation: String? = null,
)

object SearchPage {
  fun toYTItem(renderer: MusicResponsiveListItemRenderer): YTItem? {
    PodcastPage.show(renderer)?.let {
      return it
    }
    PodcastPage.episode(renderer)?.let {
      return it
    }
    val secondaryLine =
      renderer.flexColumns
        .getOrNull(1)
        ?.musicResponsiveListItemFlexColumnRenderer
        ?.text
        ?.runs
        ?.splitBySeparator()
        ?: return null
    val cleanedLine = secondaryLine.clean()
    val secondaryTokens = secondaryLine.map { grp -> grp.joinToString("") { it.text } }
    return when {
      renderer.isSong -> {
        // Extract library tokens using the new method that properly handles multiple toggle items
        val libraryTokens =
          PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)

        SongItem(
          id =
            renderer.playlistItemData?.videoId
              ?: renderer.navigationEndpoint?.watchEndpoint?.videoId
              ?: renderer.overlay
                ?.musicItemThumbnailOverlayRenderer
                ?.content
                ?.musicPlayButtonRenderer
                ?.playNavigationEndpoint
                ?.watchEndpoint
                ?.videoId
              ?: renderer.flexColumns
                .firstOrNull()
                ?.musicResponsiveListItemFlexColumnRenderer
                ?.text
                ?.runs
                ?.firstOrNull()
                ?.navigationEndpoint
                ?.watchEndpoint
                ?.videoId
              ?: return null,
          title =
            renderer.flexColumns
              .firstOrNull()
              ?.musicResponsiveListItemFlexColumnRenderer
              ?.text
              ?.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean) ?: return null,
          artists =
            cleanedLine
              .firstOrNull()
              ?.oddElements()
              ?.mapNotNull { run ->
                val name = ApiText.stripTopicSuffix(run.text)
                if (name.isEmpty() || ApiText.isEntityTypeLabel(name)) null
                else Artist(name = name, id = run.navigationEndpoint?.browseEndpoint?.browseId)
              }
              ?.takeIf { it.isNotEmpty() } ?: return null,
          album =
            cleanedLine
              .getOrNull(1)
              ?.firstOrNull()
              ?.takeIf { it.navigationEndpoint?.browseEndpoint != null }
              ?.let {
                Album(
                  name = ApiText.clean(it.text),
                  id = it.navigationEndpoint?.browseEndpoint?.browseId!!,
                )
              },
          duration = ApiText.extractDuration(secondaryTokens)?.parseTime(),
          musicVideoType = renderer.musicVideoType,
          thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
          explicit =
            renderer.badges?.find {
              it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
            } != null,
          libraryAddToken = libraryTokens.addToken,
          libraryRemoveToken = libraryTokens.removeToken,
        )
      }
      renderer.isArtist -> {
        ArtistItem(
          id = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
          title =
            renderer.flexColumns
              .firstOrNull()
              ?.musicResponsiveListItemFlexColumnRenderer
              ?.text
              ?.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::stripTopicSuffix) ?: return null,
          thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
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
      renderer.isAlbum -> {
        val albumArtists =
          cleanedLine
            .firstOrNull { grp ->
              val joined = grp.joinToString("") { it.text }
              !ApiText.isEntityTypeLabel(joined) && !ApiText.isCountLabel(joined) &&
                ApiText.extractYear(listOf(joined)) == null
            }
            ?.oddElements()
            ?.mapNotNull { run ->
              val name = ApiText.stripTopicSuffix(run.text)
              if (name.isEmpty() || ApiText.isEntityTypeLabel(name)) null
              else Artist(name = name, id = run.navigationEndpoint?.browseEndpoint?.browseId)
            }
            .orEmpty()
        AlbumItem(
          browseId = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
          playlistId =
            renderer.overlay
              ?.musicItemThumbnailOverlayRenderer
              ?.content
              ?.musicPlayButtonRenderer
              ?.playNavigationEndpoint
              ?.anyWatchEndpoint
              ?.playlistId ?: return null,
          title =
            renderer.flexColumns
              .firstOrNull()
              ?.musicResponsiveListItemFlexColumnRenderer
              ?.text
              ?.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean) ?: return null,
          artists = albumArtists,
          year = ApiText.extractYear(secondaryTokens),
          thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
          explicit =
            renderer.badges?.find {
              it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
            } != null,
        )
      }
      renderer.isPlaylist -> {
        val (ownerName, countText) = ApiText.parsePlaylistMeta(secondaryTokens)
        val ownerRun =
          secondaryLine
            .flatten()
            .firstOrNull { run ->
              val cleaned = ApiText.stripTopicSuffix(run.text)
              cleaned.isNotEmpty() && cleaned == ownerName
            }
        val isPodcast =
          renderer.navigationEndpoint?.browseEndpoint?.browseId?.startsWith("MPSP") == true ||
            secondaryTokens.any { ApiText.clean(it).equals("Podcast", ignoreCase = true) }
        PlaylistItem(
          id =
            renderer.navigationEndpoint?.browseEndpoint?.browseId?.removePrefix("VL")?.removePrefix("MPSP")
              ?: return null,
          title =
            renderer.flexColumns
              .firstOrNull()
              ?.musicResponsiveListItemFlexColumnRenderer
              ?.text
              ?.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean) ?: return null,
          author =
            ownerName?.let {
              Artist(
                name = it,
                id = ownerRun?.navigationEndpoint?.browseEndpoint?.browseId,
              )
            },
          songCountText = countText,
          thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
          playEndpoint =
            renderer.overlay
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
          isPodcast = isPodcast,
        )
      }
      else -> null
    }
  }
}
