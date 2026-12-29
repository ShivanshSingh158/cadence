package com.music.innertube.pages

import com.music.echo.metadata.cleaner.ApiText
import com.music.innertube.models.Album
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.MusicCardShelfRenderer
import com.music.innertube.models.MusicResponsiveListItemRenderer
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.models.clean
import com.music.innertube.models.filterBlockedArtists
import com.music.innertube.models.filterDislikedSongs
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.models.filterYoutubeShorts
import com.music.innertube.models.oddElements
import com.music.innertube.models.splitBySeparator
import com.music.innertube.utils.parseTime

data class SearchSummary(
  val title: String,
  val items: List<YTItem>,
)

data class SearchSummaryPage(
  val summaries: List<SearchSummary>,
  /** Every result in the order YouTube ranks them, top result first, not grouped by kind. */
  val ranked: List<YTItem> = emptyList(),
) {
  private fun filtered(filter: (SearchSummary) -> List<YTItem>) =
    SearchSummaryPage(
      summaries = summaries.mapNotNull { s -> filter(s).ifEmpty { null }?.let { s.copy(items = it) } },
      ranked = filter(SearchSummary("", ranked)),
    )

  fun filterBlockedArtists() = filtered { it.items.filterBlockedArtists() }

  fun filterDislikedSongs() = filtered { it.items.filterDislikedSongs() }

  fun filterExplicit(enabled: Boolean) =
    if (enabled) filtered { it.items.filterExplicit() } else this

  fun filterVideoSongs(disableVideos: Boolean) =
    if (disableVideos) {
      filtered { if (it.title == "Videos") it.items else it.items.filterVideoSongs(true) }
    } else {
      this
    }

  fun filterYoutubeShorts(enabled: Boolean = false) =
    if (enabled) filtered { it.items.filterYoutubeShorts(true) } else this

  companion object {
    fun fromMusicCardShelfRenderer(renderer: MusicCardShelfRenderer): YTItem? {
      val subtitleGroups = renderer.subtitle.runs?.splitBySeparator().orEmpty()
      val flatTokens = subtitleGroups.map { group -> group.joinToString("") { it.text } }
      val firstIsType =
        flatTokens.firstOrNull()?.let { ApiText.isEntityTypeLabel(it) } == true &&
          subtitleGroups.firstOrNull()?.firstOrNull()?.navigationEndpoint == null
      val contentGroups = if (firstIsType) subtitleGroups.drop(1) else subtitleGroups

      return when {
        renderer.onTap.watchEndpoint != null -> {
          SongItem(
            id = renderer.onTap.watchEndpoint.videoId ?: return null,
            title = renderer.title.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: return null,
            artists =
              contentGroups
                .firstOrNull()
                ?.oddElements()
                ?.mapNotNull { run ->
                  val name = ApiText.stripTopicSuffix(run.text)
                  if (name.isEmpty() || ApiText.isEntityTypeLabel(name)) null
                  else Artist(name = name, id = run.navigationEndpoint?.browseEndpoint?.browseId)
                }
                ?.takeIf { it.isNotEmpty() } ?: return null,
            album =
              contentGroups
                .getOrNull(1)
                ?.firstOrNull()
                ?.takeIf { it.navigationEndpoint?.browseEndpoint != null }
                ?.let {
                  Album(
                    name = ApiText.clean(it.text),
                    id = it.navigationEndpoint?.browseEndpoint?.browseId!!,
                  )
                },
            duration = ApiText.extractDuration(flatTokens)?.parseTime(),
            musicVideoType = renderer.onTap.musicVideoType,
            thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
            explicit =
              renderer.subtitleBadges?.find {
                it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
              } != null,
          )
        }
        renderer.onTap.browseEndpoint?.isArtistEndpoint == true -> {
          ArtistItem(
            id = renderer.onTap.browseEndpoint.browseId,
            title = renderer.title.runs?.firstOrNull()?.text?.let(ApiText::stripTopicSuffix) ?: return null,
            thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
            shuffleEndpoint =
              renderer.buttons
                .find { it.buttonRenderer.icon?.iconType == "MUSIC_SHUFFLE" }
                ?.buttonRenderer
                ?.command
                ?.watchPlaylistEndpoint,
            radioEndpoint =
              renderer.buttons
                .find { it.buttonRenderer.icon?.iconType == "MIX" }
                ?.buttonRenderer
                ?.command
                ?.watchPlaylistEndpoint,
          )
        }
        renderer.onTap.browseEndpoint?.isAlbumEndpoint == true -> {
          val artistGroup = contentGroups.firstOrNull { grp ->
            val joined = grp.joinToString("") { it.text }
            !ApiText.isEntityTypeLabel(joined) && !ApiText.isCountLabel(joined) &&
              ApiText.extractYear(listOf(joined)) == null
          } ?: contentGroups.firstOrNull()
          AlbumItem(
            browseId = renderer.onTap.browseEndpoint.browseId,
            playlistId =
              renderer.buttons.firstOrNull()?.buttonRenderer?.command?.anyWatchEndpoint?.playlistId
                ?: return null,
            title = renderer.title.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: return null,
            artists =
              artistGroup
                ?.oddElements()
                ?.mapNotNull { run ->
                  val name = ApiText.stripTopicSuffix(run.text)
                  if (name.isEmpty() || ApiText.isEntityTypeLabel(name)) null
                  else Artist(name = name, id = run.navigationEndpoint?.browseEndpoint?.browseId)
                }
                .orEmpty(),
            year = ApiText.extractYear(flatTokens),
            thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
            explicit =
              renderer.subtitleBadges?.find {
                it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
              } != null,
          )
        }
        renderer.onTap.browseEndpoint?.isPlaylistEndpoint == true -> {
          val (ownerName, countText) = ApiText.parsePlaylistMeta(flatTokens)
          val ownerRun =
            contentGroups
              .flatten()
              .firstOrNull { run ->
                val cleaned = ApiText.stripTopicSuffix(run.text)
                cleaned.isNotEmpty() && cleaned == ownerName
              }
          val isPodcast =
            renderer.onTap.browseEndpoint.browseId.startsWith("MPSP") ||
              flatTokens.any { ApiText.clean(it).equals("Podcast", ignoreCase = true) }
          PlaylistItem(
            id = renderer.onTap.browseEndpoint.browseId.removePrefix("VL").removePrefix("MPSP"),
            title =
              renderer.title.runs?.joinToString(separator = "") { ApiText.clean(it.text) }
                ?: return null,
            author =
              ownerName?.let {
                Artist(
                  id = ownerRun?.navigationEndpoint?.browseEndpoint?.browseId,
                  name = it,
                )
              },
            songCountText = countText,
            thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
            playEndpoint =
              renderer.buttons
                .find { it.buttonRenderer.icon?.iconType == "PLAY_ARROW" }
                ?.buttonRenderer
                ?.command
                ?.watchPlaylistEndpoint,
            shuffleEndpoint =
              renderer.buttons
                .find { it.buttonRenderer.icon?.iconType == "MUSIC_SHUFFLE" }
                ?.buttonRenderer
                ?.command
                ?.watchPlaylistEndpoint,
            radioEndpoint = null,
            isPodcast = isPodcast,
          )
        }
        else -> null
      }
    }

    fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): YTItem? {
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
          ?.splitBySeparator() ?: return null
      val thirdLine =
        renderer.flexColumns
          .getOrNull(2)
          ?.musicResponsiveListItemFlexColumnRenderer
          ?.text
          ?.runs
          ?.splitBySeparator() ?: emptyList()
      val listRun = (secondaryLine + thirdLine).clean()
      val secondaryTokens = secondaryLine.map { grp -> grp.joinToString("") { it.text } }
      val allTokens = (secondaryLine + thirdLine).map { grp -> grp.joinToString("") { it.text } }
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
              listRun
                .getOrNull(0)
                ?.oddElements()
                ?.mapNotNull { run ->
                  val name = ApiText.stripTopicSuffix(run.text)
                  if (name.isEmpty() || ApiText.isEntityTypeLabel(name)) null
                  else Artist(name = name, id = run.navigationEndpoint?.browseEndpoint?.browseId)
                }
                ?.takeIf { it.isNotEmpty() } ?: return null,
            album =
              listRun
                .getOrNull(1)
                ?.firstOrNull()
                ?.takeIf { it.navigationEndpoint?.browseEndpoint != null }
                ?.let {
                  Album(
                    name = ApiText.clean(it.text),
                    id = it.navigationEndpoint?.browseEndpoint?.browseId!!,
                  )
                },
            duration = ApiText.extractDuration(allTokens)?.parseTime(),
            musicVideoType = renderer.musicVideoType,
            thumbnail =
              renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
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
            thumbnail =
              renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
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
            listRun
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
            year = ApiText.extractYear(allTokens),
            thumbnail =
              renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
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
            thumbnail =
              renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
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
}
