package echo.music.iad1tya.podcast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenContentPurityGateTest {

  @Test
  fun rejectsClickbaitKidsExamAndShorts() {
    assertFalse(
      SpokenContentPurityGate.evaluateEpisode(
        title = "Second Phase of the Indian National Movement | ICSE Class 10 History 2027",
        durationSec = 2400,
      ).isClean,
    )
    assertFalse(
      SpokenContentPurityGate.evaluateEpisode(
        title = "Chinese Influencer's Wedding Became Divorce in 10 Days",
        durationSec = 1800,
      ).isClean,
    )
    assertFalse(
      SpokenContentPurityGate.evaluateEpisode(
        title = "TRS KIDS Moral Stories",
        durationSec = 900,
      ).isClean,
    )
    assertFalse(
      SpokenContentPurityGate.evaluateEpisode(
        title = "Great podcast clip",
        durationSec = 180,
      ).isClean,
    )
  }

  @Test
  fun rescuesGenuineBookAndPhilosophyEpisodesAndFollowedChannels() {
    assertTrue(
      SpokenContentPurityGate.evaluateEpisode(
        title = "The Consolation of Philosophy | Deep Conversation",
        description = "An exploration of Boethius and meaning.",
        durationSec = 3600,
      ).isClean,
    )
    // Followed channels are never filtered out by the purity gate
    assertTrue(
      SpokenContentPurityGate.evaluateEpisode(
        title = "Short bonus update",
        durationSec = 120,
        isFollowedChannel = true,
      ).isClean,
    )
  }

  @Test
  fun detectsHindiEnglishAndMatchesPreference() {
    assertEquals(
      SpokenContentPurityGate.LANG_HINDI,
      SpokenContentPurityGate.detectLanguageHint("ज़िन्दगी का सच क्या है"),
    )
    assertEquals(
      SpokenContentPurityGate.LANG_HINDI,
      SpokenContentPurityGate.detectLanguageHint("Bharat ka itihas aur samaj kaise badla"),
    )
    assertEquals(
      SpokenContentPurityGate.LANG_ENGLISH,
      SpokenContentPurityGate.detectLanguageHint("Deep dive into artificial intelligence"),
    )
    assertTrue(
      SpokenContentPurityGate.matchesLanguagePreference(
        SpokenContentPurityGate.LANG_HINDI,
        SpokenContentPurityGate.LANG_BOTH,
      ),
    )
    assertFalse(
      SpokenContentPurityGate.matchesLanguagePreference(
        SpokenContentPurityGate.LANG_HINDI,
        SpokenContentPurityGate.LANG_ENGLISH,
      ),
    )
  }

  @Test
  fun filtersNoisyShowsInDiscoverGrid() {
    assertFalse(SpokenContentPurityGate.isCleanPodcastShow("TRS KIDS", "The Ranveer Show"))
    assertFalse(SpokenContentPurityGate.isCleanPodcastShow("Kinky History: Podcast", "History"))
    assertTrue(SpokenContentPurityGate.isCleanPodcastShow("Figuring Out", "Raj Shamani"))
  }
}
