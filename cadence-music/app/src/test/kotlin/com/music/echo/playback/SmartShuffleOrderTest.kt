package com.music.echo.playback

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartShuffleOrderTest {

  @Test
  fun producesExactPermutationWithNoDuplicatesOrLosses() {
    val indices = (0 until 25).toList()
    val artists = indices.associateWith { "artist_${it % 5}" }
    val out = SmartShuffleOrder.arrange(indices, artists, random = Random(42))

    assertEquals(indices.size, out.size)
    assertEquals(indices.toSet(), out.toSet())
  }

  @Test
  fun avoidsBackToBackSameArtistWhenAlternativesExist() {
    val indices = listOf(0, 1, 2, 3, 4, 5, 6, 7, 8)
    val artists =
      mapOf(
        0 to "Arijit",
        1 to "Arijit",
        2 to "Arijit",
        3 to "Karan",
        4 to "Karan",
        5 to "Karan",
        6 to "Diljit",
        7 to "Diljit",
        8 to "Diljit",
      )
    val out =
      SmartShuffleOrder.arrange(
        indices = indices,
        artistKeyByIndex = artists,
        seedArtists = listOf("Arijit"),
        random = Random(7),
      )

    assertNotEquals("First picked song should avoid matching seed artist", "Arijit", artists[out.first()])
    for (i in 1 until out.size) {
      assertNotEquals(
        "Consecutive songs at ${i - 1} and $i should not share artist",
        artists[out[i - 1]],
        artists[out[i]],
      )
    }
  }

  @Test
  fun singleArtistFallsBackGracefullyWithoutHanging() {
    val indices = listOf(10, 11, 12, 13)
    val artists = indices.associateWith { "OnlyArtist" }
    val out = SmartShuffleOrder.arrange(indices, artists, random = Random(99))

    assertEquals(indices.size, out.size)
    assertEquals(indices.toSet(), out.toSet())
  }

  @Test
  fun smallOrEmptyInputHandledCleanly() {
    assertTrue(SmartShuffleOrder.arrange(emptyList()).isEmpty())
    assertEquals(listOf(3), SmartShuffleOrder.arrange(listOf(3)))
  }

  @Test
  fun unplayedSongsAlwaysComeBeforeAlreadyPlayed() {
    val indices = (0 until 10).toList()
    val played = setOf(0, 1, 2, 3)
    val artists = indices.associateWith { "artist_${it % 4}" }
    val out =
      SmartShuffleOrder.arrangeUnplayedFirst(
        indices = indices,
        alreadyPlayedIndices = played,
        artistKeyByIndex = artists,
        random = Random(123),
      )

    assertEquals(indices.size, out.size)
    assertEquals(indices.toSet(), out.toSet())
    val firstHalf = out.take(indices.size - played.size)
    val secondHalf = out.drop(indices.size - played.size)
    assertTrue("No already-played track may precede unplayed tracks", firstHalf.none { it in played })
    assertTrue("All already-played tracks must sit at the end", secondHalf.all { it in played })
  }

  @Test
  fun interleaveRecommendationsPinsPrefixAndInsertsEveryThreeTracks() {
    val base = listOf(0, 99, 1, 2, 3, 4, 5, 6, 7)
    val recs = listOf(100, 101)
    val out =
      SmartShuffleOrder.interleaveRecommendations(
        baseOrder = base,
        recommendedIndices = recs,
        interval = 3,
        pinnedPrefixCount = 2,
      )

    assertEquals(listOf(0, 99, 1, 2, 3, 100, 4, 5, 6, 101, 7), out)
    assertEquals((base + recs).toSet(), out.toSet())
  }

  @Test
  fun interleaveRecommendationsAvoidsAdjacentSameArtist() {
    val base = listOf(0, 1, 2, 3, 4, 5, 6)
    val recs = listOf(10, 11)
    val artists =
      mapOf(
        0 to "Host",
        1 to "A",
        2 to "B",
        3 to "C",
        4 to "D",
        5 to "E",
        6 to "F",
        10 to "C",
        11 to "Z",
      )
    val out =
      SmartShuffleOrder.interleaveRecommendations(
        baseOrder = base,
        recommendedIndices = recs,
        interval = 3,
        pinnedPrefixCount = 1,
        artistKeyByIndex = artists,
      )

    assertEquals(11, out[4])
    assertEquals((base + recs).toSet(), out.toSet())
  }

  @Test
  fun interleaveRecommendationsPreservesAllItemsWhenRecsExceedSlots() {
    val base = listOf(0, 1, 2)
    val recs = listOf(10, 11, 12)
    val out =
      SmartShuffleOrder.interleaveRecommendations(
        baseOrder = base,
        recommendedIndices = recs,
        interval = 3,
        pinnedPrefixCount = 1,
      )

    assertEquals((base + recs).size, out.size)
    assertEquals((base + recs).toSet(), out.toSet())
  }
}
