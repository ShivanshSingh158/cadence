package com.music.innertube.pages

import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.Button
import com.music.innertube.models.GridRenderer
import com.music.innertube.models.Icon
import com.music.innertube.models.Menu
import com.music.innertube.models.MusicCarouselShelfRenderer
import com.music.innertube.models.MusicTwoRowItemRenderer
import com.music.innertube.models.NavigationEndpoint
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Run
import com.music.innertube.models.Runs
import com.music.innertube.models.SongItem
import com.music.innertube.models.Thumbnail
import com.music.innertube.models.ThumbnailRenderer
import com.music.innertube.models.Thumbnails
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_OMV
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePageApiNativeTest {

  private fun thumb(url: String) =
    ThumbnailRenderer(
      musicThumbnailRenderer =
        ThumbnailRenderer.MusicThumbnailRenderer(
          thumbnail = Thumbnails(listOf(Thumbnail(url = url, width = 544, height = 544))),
          thumbnailCrop = null,
          thumbnailScale = null,
        ),
      musicAnimatedThumbnailRenderer = null,
      croppedSquareThumbnailRenderer = null,
    )

  private fun browseEp(id: String, pageType: String) =
    NavigationEndpoint(
      browseEndpoint =
        BrowseEndpoint(
          browseId = id,
          browseEndpointContextSupportedConfigs =
            BrowseEndpoint.BrowseEndpointContextSupportedConfigs(
              browseEndpointContextMusicConfig =
                BrowseEndpoint.BrowseEndpointContextSupportedConfigs.BrowseEndpointContextMusicConfig(
                  pageType = pageType,
                ),
            ),
        ),
    )

  @Test
  fun fromMusicCarouselShelfRenderer_preservesLayoutHeaderAndSongVideoMetadata() {
    val songCard =
      MusicTwoRowItemRenderer(
        title = Runs(listOf(Run("Sample Video Track", null))),
        subtitle =
          Runs(
            listOf(
              Run("Artist A", browseEp("UCartist1", "MUSIC_PAGE_TYPE_ARTIST")),
              Run(" • ", null),
              Run("14M plays", null),
            ),
          ),
        subtitleBadges = null,
        menu = null,
        thumbnailRenderer = thumb("https://i.ytimg.com/vi/vid1/hqdefault.jpg"),
        navigationEndpoint =
          NavigationEndpoint(
            watchEndpoint =
              WatchEndpoint(
                videoId = "vid1",
                watchEndpointMusicSupportedConfigs =
                  WatchEndpointMusicSupportedConfigs(
                    watchEndpointMusicConfig =
                      WatchEndpointMusicConfig(musicVideoType = MUSIC_VIDEO_TYPE_OMV),
                  ),
              ),
          ),
        thumbnailOverlay = null,
      )

    val shelf =
      MusicCarouselShelfRenderer(
        header =
          MusicCarouselShelfRenderer.Header(
            musicCarouselShelfBasicHeaderRenderer =
              MusicCarouselShelfRenderer.Header.MusicCarouselShelfBasicHeaderRenderer(
                strapline = Runs(listOf(Run("Start radio from a song", null))),
                title = Runs(listOf(Run("Quick picks", null))),
                thumbnail = thumb("https://lh3.googleusercontent.com/avatar.jpg"),
                moreContentButton =
                  Button(
                    buttonRenderer =
                      Button.ButtonRenderer(
                        text = Runs(listOf(Run("Play all", null))),
                        navigationEndpoint = NavigationEndpoint(watchEndpoint = WatchEndpoint(videoId = "vid1")),
                        command = null,
                        icon = Icon(iconType = "PLAY_ARROW"),
                      ),
                  ),
              ),
          ),
        contents = listOf(MusicCarouselShelfRenderer.Content(songCard, null, null, null, null)),
        itemSize = "COLLECTION_STYLE_ITEM_SIZE_LARGE",
        numItemsPerColumn = 4,
      )

    val parsed = HomePage.Section.fromMusicCarouselShelfRenderer(shelf)
    assertNotNull(parsed)
    parsed!!
    assertEquals(4, parsed.numItemsPerColumn)
    assertEquals("https://lh3.googleusercontent.com/avatar.jpg", parsed.headerAvatarUrl)
    assertEquals("Play all", parsed.actionLabel)
    assertEquals("vid1", parsed.playAllEndpoint?.videoId)
    val song = parsed.items.single() as SongItem
    assertTrue(song.isVideoSong)
    assertEquals("14M plays", song.playsText)
  }

  @Test
  fun fromMusicTwoRowItemRenderer_keepsPlaylistsArtistsAndAlbumsWithoutMenuShuffle() {
    val playlistCard =
      MusicTwoRowItemRenderer(
        title = Runs(listOf(Run("My Focus Mix", null))),
        subtitle = Runs(listOf(Run("YouTube Music", null), Run(" • ", null), Run("50 songs", null))),
        subtitleBadges = null,
        menu = null,
        thumbnailRenderer = thumb("https://example.com/pl.jpg"),
        navigationEndpoint = browseEp("VLPL123", "MUSIC_PAGE_TYPE_PLAYLIST"),
        thumbnailOverlay = null,
      )
    val artistCard =
      MusicTwoRowItemRenderer(
        title = Runs(listOf(Run("Satinder Sartaaj", null))),
        subtitle = Runs(listOf(Run("Artist", null))),
        subtitleBadges = null,
        menu = null,
        thumbnailRenderer = thumb("https://example.com/ar.jpg"),
        navigationEndpoint = browseEp("UC123", "MUSIC_PAGE_TYPE_ARTIST"),
        thumbnailOverlay = null,
      )
    val albumCard =
      MusicTwoRowItemRenderer(
        title = Runs(listOf(Run("New EP", null))),
        subtitle =
          Runs(
            listOf(
              Run("EP", null),
              Run(" • ", null),
              Run("Diljit Dosanjh", null),
              Run(" • ", null),
              Run("2026", null),
            ),
          ),
        subtitleBadges = null,
        menu = null,
        thumbnailRenderer = thumb("https://example.com/alb.jpg"),
        navigationEndpoint = browseEp("MPREb_123", "MUSIC_PAGE_TYPE_ALBUM"),
        thumbnailOverlay = null,
      )

    val grid =
      GridRenderer(
        header =
          GridRenderer.Header(
            gridHeaderRenderer = GridRenderer.Header.GridHeaderRenderer(Runs(listOf(Run("From YT Grid", null)))),
          ),
        items =
          listOf(playlistCard, artistCard, albumCard).map {
            GridRenderer.Item(musicTwoRowItemRenderer = it, musicNavigationButtonRenderer = null)
          },
        continuations = null,
      )

    val section = HomePage.Section.fromGridRenderer(grid)
    assertNotNull(section)
    section!!
    assertEquals("gridRenderer", section.rendererType)
    assertEquals(3, section.items.size)

    val playlist = section.items[0] as PlaylistItem
    assertEquals("50 songs", playlist.songCountText)
    assertNull(playlist.shuffleEndpoint)

    val artist = section.items[1] as ArtistItem
    assertEquals("Satinder Sartaaj", artist.title)
    assertNull(artist.shuffleEndpoint)

    val album = section.items[2] as AlbumItem
    assertEquals("EP", album.releaseType)
    assertEquals(2026, album.year)
  }
}
