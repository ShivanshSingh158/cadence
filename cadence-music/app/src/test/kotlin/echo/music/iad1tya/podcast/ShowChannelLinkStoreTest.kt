package echo.music.iad1tya.podcast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ShowChannelLinkStoreTest {

  private val channelUc = "UCshubhankar123456"
  private val showPl = "PLshubhankarShow01"
  private val showPl2 = "PLshubhankarShow02"

  @Before
  fun setUp() {
    ShowChannelLinkStore.resetForTest()
    PodcastFollowRepository.setFollowedKeysForTest(emptySet())
  }

  @Test
  fun linksShowAndChannelBidirectionallyWithPrefixNormalization() {
    ShowChannelLinkStore.link("MPSP$showPl", channelUc)
    ShowChannelLinkStore.link("VL$showPl2", channelUc)

    assertEquals(channelUc, ShowChannelLinkStore.linkedChannelFor(showPl))
    assertEquals(channelUc, ShowChannelLinkStore.linkedChannelFor("MPSP$showPl"))
    assertEquals(setOf(showPl, showPl2), ShowChannelLinkStore.linkedShowsFor(channelUc))
  }

  @Test
  fun isFollowedInPropagatesAcrossLinkedChannelAndAllItsShows() {
    ShowChannelLinkStore.link(showPl, channelUc)
    ShowChannelLinkStore.link(showPl2, channelUc)

    // Follow creator UC... -> BOTH shows immediately resolve as followed!
    val followedByUc = setOf(channelUc)
    val links = ShowChannelLinkStore.showToChannel.value
    assertTrue(PodcastFollowRepository.isFollowedIn(followedByUc, links, channelUc))
    assertTrue(PodcastFollowRepository.isFollowedIn(followedByUc, links, "MPSP$showPl"))
    assertTrue(PodcastFollowRepository.isFollowedIn(followedByUc, links, "VL$showPl2"))

    // Follow show PL... -> linked creator & sibling show immediately resolve as followed!
    val followedByShow = setOf(showPl)
    assertTrue(PodcastFollowRepository.isFollowedIn(followedByShow, links, channelUc))
    assertTrue(PodcastFollowRepository.isFollowedIn(followedByShow, links, showPl2))

    // Unrelated channel stays false.
    assertFalse(PodcastFollowRepository.isFollowedIn(followedByUc, links, "UCotherChannel12345"))
  }

  @Test
  fun ignoresNonChannelTargetsAndLocalIds() {
    ShowChannelLinkStore.link("LPAbCdEfGh", channelUc)
    ShowChannelLinkStore.link(showPl, "PLnotAChannel")
    assertTrue(ShowChannelLinkStore.showToChannel.value.isEmpty())
  }
}
