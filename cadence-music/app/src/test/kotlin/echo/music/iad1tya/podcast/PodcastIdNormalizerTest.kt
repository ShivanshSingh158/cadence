package echo.music.iad1tya.podcast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastIdNormalizerTest {

  @Test
  fun classifiesChannelIdsAndHandlesStrictly() {
    assertTrue(PodcastIdNormalizer.isChannelId("UC1234567890abcdef"))
    assertFalse(PodcastIdNormalizer.isChannelId("UCshort"))
    assertFalse(PodcastIdNormalizer.isChannelId("PL1234567890abcdef"))
    assertTrue(PodcastIdNormalizer.isHandle("@shubhankarmishra"))
    assertFalse(PodcastIdNormalizer.isHandle("@"))
  }

  @Test
  fun canonicalKeyStripsShowAndPlaylistPrefixesRepeatedly() {
    assertEquals("PLabc123", PodcastIdNormalizer.canonicalKey("PLabc123"))
    assertEquals("PLabc123", PodcastIdNormalizer.canonicalKey("VLPLabc123"))
    assertEquals("PLabc123", PodcastIdNormalizer.canonicalKey("MPSPPLabc123"))
    assertEquals("PLabc123", PodcastIdNormalizer.canonicalKey("MPSPVLPLabc123"))
    assertEquals("UC1234567890abcdef", PodcastIdNormalizer.canonicalKey("  UC1234567890abcdef  "))
  }

  @Test
  fun rejectsSystemAndRandomLocalIds() {
    assertTrue(PodcastIdNormalizer.isSystemOrLocalPlaylistId("LP_YOUR_EPISODES"))
    assertTrue(PodcastIdNormalizer.isSystemOrLocalPlaylistId("SE"))
    assertTrue(PodcastIdNormalizer.isSystemOrLocalPlaylistId("RDPN"))
    assertTrue(PodcastIdNormalizer.isSystemOrLocalPlaylistId("SP_37i9dQZF"))
    assertTrue(PodcastIdNormalizer.isRandomLocalDbId("LPAbCdEfGh"))
    assertFalse(PodcastIdNormalizer.isRandomLocalDbId("PLAbCdEfGhIjKl"))
  }

  @Test
  fun resolveSafeRouteNeverCrossesChannelAndPlaylistTypes() {
    assertEquals(
      "online_playlist/PLxyz",
      PodcastIdNormalizer.resolveSafeRoute(rawId = "MPSPPLxyz", linkedChannelId = "UC1234567890abcdef"),
    )
    assertEquals(
      "podcast_channel/UC1234567890abcdef",
      PodcastIdNormalizer.resolveSafeRoute(rawId = null, linkedChannelId = "UC1234567890abcdef"),
    )
    assertEquals(
      "podcast_channel/UC1234567890abcdef",
      PodcastIdNormalizer.resolveSafeRoute(rawId = "UC1234567890abcdef"),
    )
    assertEquals(
      "online_playlist/PLxyz123",
      PodcastIdNormalizer.resolveSafeRoute(rawId = "MPSPPLxyz123"),
    )
    assertNull(PodcastIdNormalizer.resolveSafeRoute(rawId = "LPAbCdEfGh"))
    assertNull(PodcastIdNormalizer.resolveSafeRoute(rawId = "   "))
  }
}
