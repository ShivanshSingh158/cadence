package echo.music.iad1tya.podcast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastFollowSyncTest {

  @Test
  fun heuristicPreChecksLikelyPodcastAndTalkChannels() {
    assertTrue(PodcastYouTubeSyncManager.isLikelyPodcastChannel("The Ranveer Show Podcast"))
    assertTrue(PodcastYouTubeSyncManager.isLikelyPodcastChannel("PGX Raw & Real"))
    assertTrue(PodcastYouTubeSyncManager.isLikelyPodcastChannel("The Diary Of A CEO"))
    assertTrue(PodcastYouTubeSyncManager.isLikelyPodcastChannel("Founders Radio"))
    assertTrue(PodcastYouTubeSyncManager.isLikelyPodcastChannel("Deep Dive Explained"))
  }

  @Test
  fun heuristicSkipsMusicLabelsGamingAndVlogChannels() {
    assertFalse(PodcastYouTubeSyncManager.isLikelyPodcastChannel("Karan Aujla - Topic"))
    assertFalse(PodcastYouTubeSyncManager.isLikelyPodcastChannel("T-Series"))
    assertFalse(PodcastYouTubeSyncManager.isLikelyPodcastChannel("Sony Music India"))
    assertFalse(PodcastYouTubeSyncManager.isLikelyPodcastChannel("TaylorSwiftVEVO"))
    assertFalse(PodcastYouTubeSyncManager.isLikelyPodcastChannel("Pro Gaming Plays"))
    assertFalse(PodcastYouTubeSyncManager.isLikelyPodcastChannel("Daily Travel Vlogs"))
  }

  @Test
  fun heuristicRespectsKnownFeedChannelIds() {
    assertTrue(
      PodcastYouTubeSyncManager.isLikelyPodcastChannel(
        channelName = "Nikhil Kamath",
        knownPodcastChannelIds = setOf("UCabc123456789012"),
        channelId = "UCabc123456789012",
      ),
    )
  }

  @Test
  fun followRepoClassifiesChannelsAndNormalizesPlaylists() {
    assertTrue(PodcastFollowRepository.isChannelId("UC1234567890abcdef"))
    assertFalse(PodcastFollowRepository.isChannelId("PL1234567890abcdef"))
    assertEquals("PLxyz987", PodcastFollowRepository.normalizePlaylistId("MPSPPLxyz987"))
    assertEquals("PLxyz987", PodcastFollowRepository.normalizePlaylistId("VLPLxyz987"))
    assertEquals("PLxyz987", PodcastFollowRepository.normalizePlaylistId("PLxyz987"))
  }
}
