package echo.music.iad1tya.podcast

import com.music.innertube.models.PODCAST_BROWSE_PREFIX
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_OMV
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.ui.player.podcast.formatCompactPlaybackSpeed
import echo.music.iad1tya.ui.player.podcast.formatPlaybackSpeed
import echo.music.iad1tya.ui.player.podcast.snapSpeedToStep
import echo.music.iad1tya.utils.PodcastProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastDetectionAndSpeedTest {

  private fun meta(
    id: String = "vid1",
    title: String,
    artist: String,
    artistId: String? = "UC_artist",
    durationSec: Int,
    type: String? = MUSIC_VIDEO_TYPE_OMV,
  ) = MediaMetadata(
    id = id,
    title = title,
    artists = listOf(MediaMetadata.Artist(id = artistId, name = artist)),
    duration = durationSec,
    musicVideoType = type,
  )

  @Test
  fun longQawwaliAndMusicTracksStayInSongPlayer() {
    val piyaGharAaya = meta(
      title = "Piya Ghar Aaya | Qawwali",
      artist = "Nusrat Fateh Ali Khan",
      durationSec = 13 * 60,
    )
    assertFalse(PodcastProgress.isPodcastPlayback(piyaGharAaya, 13 * 60_000L, savedProgress = null))

    val damMast = meta(
      title = "Dam Mast Qalandar (Full Song)",
      artist = "Nusrat Fateh Ali Khan",
      durationSec = 15 * 60,
    )
    assertFalse(PodcastProgress.isPodcastPlayback(damMast, 15 * 60_000L, savedProgress = null))

    val cokeStudio = meta(
      title = "Pasoori | Coke Studio Season 14",
      artist = "Ali Sethi x Shae Gill",
      durationSec = 14 * 60,
    )
    assertFalse(PodcastProgress.isPodcastPlayback(cokeStudio, 14 * 60_000L, savedProgress = null))

    val untitledLongUpload = meta(
      title = "Piya Ghar Aaya",
      artist = "Ustad Rahat Fateh Ali Khan",
      durationSec = 13 * 60,
    )
    assertFalse(PodcastProgress.isPodcastPlayback(untitledLongUpload, 13 * 60_000L, savedProgress = null))
  }

  @Test
  fun realPodcastsAndSpokenWordEpisodesOpenPodcastPlayer() {
    val linkedShow = meta(
      title = "Short bonus clip",
      artist = "WTF is with Nikhil Kamath",
      artistId = "${PODCAST_BROWSE_PREFIX}PL12345",
      durationSec = 4 * 60,
      type = MUSIC_VIDEO_TYPE_PODCAST_EPISODE,
    )
    assertTrue(PodcastProgress.isPodcastPlayback(linkedShow, 4 * 60_000L, savedProgress = null))

    val ytMusicEpisode = meta(
      title = "If UPI Is Free, Who Pays for It?",
      artist = "Nikhil Kamath",
      durationSec = 95 * 60,
      type = MUSIC_VIDEO_TYPE_PODCAST_EPISODE,
    )
    assertTrue(PodcastProgress.isPodcastPlayback(ytMusicEpisode, 95 * 60_000L, savedProgress = null))

    val regularYtPodcast = meta(
      title = "WTF is with Nikhil Kamath | Ep. 22",
      artist = "Nikhil Kamath",
      durationSec = 105 * 60,
      type = MUSIC_VIDEO_TYPE_OMV,
    )
    assertTrue(PodcastProgress.isPodcastPlayback(regularYtPodcast, 105 * 60_000L, savedProgress = null))

    // Regression test for Img 8: 2:23:06 episode without the word "Podcast" or "with"
    val vedikaEpisode = meta(
      title = "Vedika Pinto On Musafir Cafe",
      artist = "Shubhankar Mishra",
      artistId = null,
      durationSec = 8586,
      type = MUSIC_VIDEO_TYPE_OMV,
    )
    assertTrue(PodcastProgress.isPodcastPlayback(vedikaEpisode, 8586_000L, savedProgress = null))
  }

  @Test
  fun longJukeboxConcertAndDjSetStayInSongPlayer() {
    val jukebox = meta(
      title = "90s Bollywood Romantic Hits Jukebox",
      artist = "T-Series",
      durationSec = 95 * 60,
    )
    assertFalse(PodcastProgress.isPodcastPlayback(jukebox, 95 * 60_000L, savedProgress = null))

    val djSet = meta(
      title = "Boiler Room London DJ Set",
      artist = "Boiler Room",
      durationSec = 70 * 60,
    )
    assertFalse(PodcastProgress.isPodcastPlayback(djSet, 70 * 60_000L, savedProgress = null))

    val topicTrack = meta(
      title = "Extended Ambient Suite",
      artist = "Artist Name - Topic",
      durationSec = 60 * 60,
    )
    assertFalse(PodcastProgress.isPodcastPlayback(topicTrack, 60 * 60_000L, savedProgress = null))
  }

  @Test
  fun skipIntervalsAreUnifiedAt15SecondsAndSeedSurvivesSameVideoReset() {
    assertEquals(15_000L, PodcastProgress.SKIP_BACK_MS)
    assertEquals(15_000L, PodcastProgress.SKIP_FORWARD_MS)

    val state = echo.music.iad1tya.ui.player.podcast.PodcastVideoUiState()
    state.seedForLaunch(
      videoId = "ep_abc",
      mode = echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO,
      showName = "Shubhankar Mishra",
      showChannelId = "UCshubhankar123456",
      showAvatarUrl = "https://example.com/a.jpg",
    )
    state.resetForNewMedia("ep_abc")
    assertEquals(echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO, state.mode)
    assertEquals("UCshubhankar123456", state.showChannelId)
    assertEquals("Shubhankar Mishra", state.showNameOverride)

    state.resetForNewMedia("ep_other")
    assertEquals(echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.AUDIO, state.mode)
    assertEquals(null, state.showChannelId)
    assertEquals(null, state.showNameOverride)
  }

  @Test
  fun speedSnappingAndFormattingCoverHalfToThreeX() {
    assertEquals(0.5f, snapSpeedToStep(0.1f), 0.0001f)
    assertEquals(3.0f, snapSpeedToStep(4.5f), 0.0001f)
    assertEquals(1.05f, snapSpeedToStep(1.04f), 0.0001f)
    assertEquals(1.25f, snapSpeedToStep(1.26f), 0.0001f)

    assertEquals("0.5×", formatPlaybackSpeed(0.5f))
    assertEquals("1.0×", formatPlaybackSpeed(1.0f))
    assertEquals("1.25×", formatPlaybackSpeed(1.25f))
    assertEquals("1.5×", formatPlaybackSpeed(1.5f))
    assertEquals("2.05×", formatPlaybackSpeed(2.05f))
    assertEquals("3.0×", formatPlaybackSpeed(3.0f))

    assertEquals("1×", formatCompactPlaybackSpeed(1.0f))
    assertEquals("1.25×", formatCompactPlaybackSpeed(1.25f))
    assertEquals("2×", formatCompactPlaybackSpeed(2.0f))
    assertEquals("3×", formatCompactPlaybackSpeed(3.0f))
  }

  @Test
  fun shortVideosFromPodcastsOpenPodcastPlayerWhileMusicStaysSong() {
    // Regression test: 4:28 News Pinch explainer stamped MUSIC_VIDEO_TYPE_PODCAST_EPISODE
    val shortNewsVideo = meta(
      id = "news_pinch_428",
      title = "Bangladesh Border पर Sheikh Hasina की NO ENTRY! बॉर्डर पर क्या घमासान हुआ?",
      artist = "News Pinch",
      artistId = "UCnewspinch1234567",
      durationSec = 268,
      type = MUSIC_VIDEO_TYPE_PODCAST_EPISODE,
    )
    assertTrue(PodcastProgress.isPodcastPlayback(shortNewsVideo, 268_000L, savedProgress = null))

    // Short non-music video launched inside a Podcast queue (even with OMV type) stays Podcast Player
    val shortOmvFromPodcastQueue = meta(
      id = "short_explainer",
      title = "Why Markets Fell Today | Quick Explainer",
      artist = "Firstpost",
      artistId = "UCfirstpost1234567",
      durationSec = 210,
      type = MUSIC_VIDEO_TYPE_OMV,
    )
    assertTrue(
      PodcastProgress.isPodcastPlayback(
        shortOmvFromPodcastQueue,
        210_000L,
        savedProgress = null,
        launchedFromPodcast = true,
      ),
    )

    // Same short OMV video outside Podcasts stays in Song player (no Home/Search regression)
    assertFalse(
      PodcastProgress.isPodcastPlayback(
        shortOmvFromPodcastQueue,
        210_000L,
        savedProgress = null,
        launchedFromPodcast = false,
      ),
    )

    // Clear music video inside a Podcast queue still stays in Song player
    val musicVideoInPodcastQueue = meta(
      id = "song_330",
      title = "Midnight Rain (Official Music Video)",
      artist = "Some Artist",
      artistId = "UCsomeartist123456",
      durationSec = 210,
      type = MUSIC_VIDEO_TYPE_PODCAST_EPISODE,
    )
    assertFalse(
      PodcastProgress.isPodcastPlayback(
        musicVideoInPodcastQueue,
        210_000L,
        savedProgress = null,
        launchedFromPodcast = true,
      ),
    )
  }
}
