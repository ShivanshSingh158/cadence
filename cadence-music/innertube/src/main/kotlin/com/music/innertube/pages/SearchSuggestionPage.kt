package com.music.innertube.pages

import com.music.echo.metadata.cleaner.ApiText
import com.music.innertube.models.Album
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.MusicResponsiveListItemRenderer
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.models.clean
import com.music.innertube.models.oddElements
import com.music.innertube.models.splitBySeparator

object SearchSuggestionPage {
  fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): YTItem? {
    PodcastPage.show(renderer)?.let { return it }
    PodcastPage.episode(renderer)?.let { return it }
    return when {
      renderer.isSong -> {
        val secondaryLine =
          renderer.flexColumns
            .getOrNull(1)
            ?.musicResponsiveListItemFlexColumnRenderer
            ?.text
            ?.runs
            ?.splitBySeparator()
            ?.clean()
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
            secondaryLine
              ?.firstOrNull()
              ?.oddElements()
              ?.mapNotNull { run ->
                val name = ApiText.stripTopicSuffix(run.text)
                if (name.isEmpty() || ApiText.isEntityTypeLabel(name)) null
                else Artist(name = name, id = run.navigationEndpoint?.browseEndpoint?.browseId)
              }
              ?.takeIf { it.isNotEmpty() } ?: return null,
          album =
            renderer.flexColumns
              .getOrNull(2)
              ?.musicResponsiveListItemFlexColumnRenderer
              ?.text
              ?.runs
              ?.firstOrNull()
              ?.let {
                Album(
                  name = ApiText.clean(it.text),
                  id = it.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
                )
              },
          duration = null,
          musicVideoType = renderer.musicVideoType,
          thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
          explicit =
            renderer.badges?.find {
              it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
            } != null,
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
        val secondaryLine =
          renderer.flexColumns
            .getOrNull(1)
            ?.musicResponsiveListItemFlexColumnRenderer
            ?.text
            ?.runs
            ?.splitBySeparator() ?: return null
        val cleaned = secondaryLine.clean()
        val tokens = secondaryLine.map { grp -> grp.joinToString("") { it.text } }
        val albumArtists =
          cleaned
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
            renderer.menu
              ?.menuRenderer
              ?.items
              ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MUSIC_SHUFFLE" }
              ?.menuNavigationItemRenderer
              ?.navigationEndpoint
              ?.watchPlaylistEndpoint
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
          year = ApiText.extractYear(tokens),
          thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
          explicit =
            renderer.badges?.find {
              it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
            } != null,
        )
      }
      renderer.isPlaylist -> {
        val secondaryLine =
          renderer.flexColumns
            .getOrNull(1)
            ?.musicResponsiveListItemFlexColumnRenderer
            ?.text
            ?.runs
            ?.splitBySeparator()
            .orEmpty()
        val tokens = secondaryLine.map { grp -> grp.joinToString("") { it.text } }
        val (ownerName, countText) = ApiText.parsePlaylistMeta(tokens)
        com.music.innertube.models.PlaylistItem(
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
          author = ownerName?.let { Artist(name = it, id = null) },
          songCountText = countText,
          thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl(),
          playEndpoint =
            renderer.overlay
              ?.musicItemThumbnailOverlayRenderer
              ?.content
              ?.musicPlayButtonRenderer
              ?.playNavigationEndpoint
              ?.watchPlaylistEndpoint,
          shuffleEndpoint = null,
          radioEndpoint = null,
          isPodcast =
            renderer.navigationEndpoint?.browseEndpoint?.browseId?.startsWith("MPSP") == true ||
              tokens.any { ApiText.clean(it).equals("Podcast", ignoreCase = true) },
        )
      }
      else -> null
    }
  }
}
