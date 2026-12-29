package com.music.echo.extensions

import echo.music.iad1tya.data.sources.extra.ExtraAudioSources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackMatcherTest {
  @Test
  fun rejectsDifferentArtistWithSameTitle() {
    val candidates =
      listOf(
        TrackMatcher.MatchCandidate("noizy", "Follow You", "Noizy", 164),
        TrackMatcher.MatchCandidate("imagine", "Follow You", "Imagine Dragons", 176),
      )

    val match = TrackMatcher.selectBestMatch(candidates, "Follow You", "Nozi", 180_000L)
    assertNull(match)
  }

  @Test
  fun rejectsRemixWhenOriginalRequested() {
    val candidates =
      listOf(
        TrackMatcher.MatchCandidate("orig", "Follow You", "Nozi", 180),
        TrackMatcher.MatchCandidate("remix", "Follow You (Remix)", "Nozi", 200),
      )

    assertEquals(
      "remix",
      TrackMatcher.selectBestMatch(candidates, "Follow You (Remix)", "Nozi", 200_000L),
    )
    assertNull(
      TrackMatcher.selectBestMatch(
        listOf(TrackMatcher.MatchCandidate("orig", "Follow You", "Nozi", 180)),
        "Follow You (Remix)",
        "Nozi",
        200_000L,
      ),
    )
  }

  @Test
  fun selectsMatchingArtistAndCloserDuration() {
    val candidates =
      listOf(
        TrackMatcher.MatchCandidate("other", "Follow You", "Noizy", 164),
        TrackMatcher.MatchCandidate("live", "Follow You (Live)", "Nozi", 190),
        TrackMatcher.MatchCandidate("exact", "Follow You", "Nozi", 181),
      )

    val match = TrackMatcher.selectBestMatch(candidates, "Follow You", "Nozi", 180_000L)
    assertEquals("exact", match)
  }

  @Test
  fun rejectsInstrumentalAndKaraokeWhenOriginalRequested() {
    val candidates =
      listOf(
        TrackMatcher.MatchCandidate("inst", "Blinding Lights (Instrumental)", "The Weeknd", 200),
        TrackMatcher.MatchCandidate("kar", "Blinding Lights (Karaoke)", "The Weeknd", 200),
      )

    assertNull(
      TrackMatcher.selectBestMatch(candidates, "Blinding Lights", "The Weeknd", 200_000L),
    )
    assertEquals(
      "inst",
      TrackMatcher.selectBestMatch(
        candidates,
        "Blinding Lights (Instrumental)",
        "The Weeknd",
        200_000L,
      ),
    )
  }

  @Test
  fun selectsCallingOverAnnihilateOrSubtitleOrInstrumentalRemake() {
    val jiosaavnRanked =
      listOf(
        TrackMatcher.MatchCandidate(
          "annihilate",
          "Annihilate (Spider-Man: Across the Spider-Verse)",
          "Metro Boomin, Swae Lee, Lil Wayne, Offset",
          231,
        ),
        TrackMatcher.MatchCandidate(
          "subtitle",
          "Spider-Man: Across the Spider-Verse",
          "Metro Boomin, Swae Lee",
          219,
        ),
        TrackMatcher.MatchCandidate(
          "instrumental",
          "Calling - Spider-Man: Across the Spider-Verse - Instrumental",
          "Metro Boomin, Swae Lee, NAV",
          219,
        ),
        TrackMatcher.MatchCandidate(
          "calling",
          "Calling (Spider-Man: Across the Spider-Verse)",
          "Metro Boomin, Swae Lee, NAV",
          219,
        ),
      )

    assertEquals(
      "calling",
      TrackMatcher.selectBestMatch(
        jiosaavnRanked,
        "Calling (Spider-Man: Across the Spider-Verse) (feat. A Boogie wit da Hoodie)",
        "Metro Boomin, Swae Lee, NAV",
        220_000L,
      ),
    )

    assertNull(
      TrackMatcher.selectBestMatch(
        listOf(
          TrackMatcher.MatchCandidate(
            "subtitle-only",
            "Spider-Man: Across the Spider-Verse",
            "Metro Boomin, Swae Lee, NAV",
            219,
          ),
          TrackMatcher.MatchCandidate(
            "inst-only",
            "Calling (Spider-Man: Across the Spider-Verse) - Instrumental",
            "Metro Boomin, Swae Lee, NAV",
            219,
          ),
        ),
        "Calling (Spider-Man: Across the Spider-Verse) (feat. A Boogie wit da Hoodie)",
        "Metro Boomin, Swae Lee, NAV",
        220_000L,
      ),
    )

    assertNull(
      TrackMatcher.selectBestMatch(
        listOf(TrackMatcher.MatchCandidate("love", "Love", "Taylor Swift", 190)),
        "Love Story (Taylor's Version)",
        "Taylor Swift",
        235_000L,
      ),
    )

    assertNull(
      TrackMatcher.selectBestMatch(
        listOf(
          TrackMatcher.MatchCandidate(
            "wrong-paren",
            "Welcome to New York (Live in Paris)",
            "Taylor Swift",
            210,
          ),
        ),
        "Paris",
        "Taylor Swift",
        196_000L,
      ),
    )

    assertEquals(
      "calling-paren",
      TrackMatcher.selectBestMatch(
        listOf(
          TrackMatcher.MatchCandidate(
            "annihilate",
            "Annihilate (Spider-Man: Across the Spider-Verse)",
            "Metro Boomin, Swae Lee",
            231,
          ),
          TrackMatcher.MatchCandidate(
            "calling-paren",
            "Calling (Spider-Man: Across the Spider-Verse)",
            "Metro Boomin, Swae Lee, NAV",
            219,
          ),
        ),
        "Calling - Spider-Man: Across the Spider-Verse",
        "Metro Boomin, Swae Lee, NAV",
        220_000L,
      ),
    )

    assertNull(
      TrackMatcher.selectBestMatch(
        listOf(TrackMatcher.MatchCandidate("plain", "Follow You", "Nozi", 180)),
        "Follow You (feat. Guest - Remix)",
        "Nozi",
        180_000L,
      ),
    )
  }

  @Test
  fun rejectsCandidateWhenDurationDiffersMoreThan25Seconds() {
    val extendedCut =
      listOf(TrackMatcher.MatchCandidate("saavn-ext", "Alfaaz", "Hamza Malik, Zain Zohaib", 235))
    assertNull(
      TrackMatcher.selectBestMatch(extendedCut, "Alfaaz", "Hamza Malik, Zain Zohaib", 184_000L),
    )

    val withinTolerance =
      listOf(TrackMatcher.MatchCandidate("saavn-ok", "Alfaaz", "Hamza Malik, Zain Zohaib", 209))
    assertEquals(
      "saavn-ok",
      TrackMatcher.selectBestMatch(withinTolerance, "Alfaaz", "Hamza Malik, Zain Zohaib", 184_000L),
    )
  }

  @Test
  fun prefersClosestDurationCut_forAlfaazAlternateVersions() {
    val candidates =
      listOf(
        TrackMatcher.MatchCandidate("saavn-253", "Alfaaz", "Hamza Malik, Zain Zohaib", 173),
        TrackMatcher.MatchCandidate("saavn-304", "Alfaaz", "Hamza Malik, Zain Zohaib", 184),
      )
    assertEquals(
      "saavn-304",
      TrackMatcher.selectBestMatch(candidates, "Alfaaz", "Hamza Malik, Zain Zohaib", 184_000L),
    )

    val ranked =
      TrackMatcher.rankCandidates(candidates, "Alfaaz", "Hamza Malik, Zain Zohaib", 184_000L)
    assertEquals(2, ranked.size)
    assertEquals("saavn-304", ranked.first().item)
    assertEquals("saavn-253", ranked.last().item)
  }

  @Test
  fun audioOnlyCutoff_enforcesStrict5sWindow_whileVideoAllows25sIntro() {
    val candidates =
      listOf(TrackMatcher.MatchCandidate("saavn-studio", "Track Name", "Artist Name", 184))

    // Audio-only ±3s and ±5s match cleanly
    assertEquals(
      "saavn-studio",
      TrackMatcher.selectBestMatch(
        candidates,
        "Track Name",
        "Artist Name",
        187_000L, // +3s
        isAudioOnly = true,
      ),
    )
    assertEquals(
      "saavn-studio",
      TrackMatcher.selectBestMatch(
        candidates,
        "Track Name",
        "Artist Name",
        189_000L, // +5s
        isAudioOnly = true,
      ),
    )
    assertEquals(
      "saavn-studio",
      TrackMatcher.selectBestMatch(
        candidates,
        "Track Name",
        "Artist Name",
        179_000L, // -5s
        isAudioOnly = true,
      ),
    )

    // Audio-only ±6s, ±10s, and ±11s (2:53 vs 3:04) are rejected so YouTube Music plays instead
    assertNull(
      TrackMatcher.selectBestMatch(
        candidates,
        "Track Name",
        "Artist Name",
        190_000L, // +6s
        isAudioOnly = true,
      ),
    )
    assertNull(
      TrackMatcher.selectBestMatch(
        candidates,
        "Track Name",
        "Artist Name",
        174_000L, // -10s
        isAudioOnly = true,
      ),
    )
    assertNull(
      TrackMatcher.selectBestMatch(
        listOf(TrackMatcher.MatchCandidate("saavn-253", "Alfaaz", "Hamza Malik, Zain Zohaib", 173)),
        "Alfaaz",
        "Hamza Malik, Zain Zohaib",
        184_000L, // 2:53 vs 3:04 (-11s)
        isAudioOnly = true,
      ),
    )

    // Music video with 14s intro (198s vs 184s) still matches JioSaavn AAC 320 kbps
    assertEquals(
      "saavn-studio",
      TrackMatcher.selectBestMatch(
        candidates,
        "Track Name",
        "Artist Name",
        198_000L,
        isAudioOnly = false,
      ),
    )
    // Music video with 25s intro still matches; 26s is rejected
    assertEquals(
      "saavn-studio",
      TrackMatcher.selectBestMatch(
        candidates,
        "Track Name",
        "Artist Name",
        209_000L,
        isAudioOnly = false,
      ),
    )
    assertNull(
      TrackMatcher.selectBestMatch(
        candidates,
        "Track Name",
        "Artist Name",
        210_000L,
        isAudioOnly = false,
      ),
    )
  }

  @Test
  fun rejectsAlfaazAlanWalkerRelight_whenRequestingOriginalAlfaaz() {
    val candidates =
      listOf(
        TrackMatcher.MatchCandidate(
          "saavn-relight",
          "Alfaaz (Alan Walker Relight)",
          "Alan Walker, Hamza Malik, James Arthur",
          174,
        ),
      )
    assertNull(
      TrackMatcher.selectBestMatch(
        candidates,
        "Alfaaz",
        "Hamza Malik, Zain Zohaib",
        184_000L,
      ),
    )
  }

  @Test
  fun rejectsUnrequestedLiveAcousticRemixExtendedAndDemoVariants() {
    val unrequested =
      listOf(
        TrackMatcher.MatchCandidate("live", "Song Title (Live)", "Artist One", 200),
        TrackMatcher.MatchCandidate("acoustic", "Song Title (Acoustic)", "Artist One", 200),
        TrackMatcher.MatchCandidate("unplugged", "Song Title (Unplugged)", "Artist One", 200),
        TrackMatcher.MatchCandidate("remix", "Song Title (Remix)", "Artist One", 200),
        TrackMatcher.MatchCandidate("extended", "Song Title (Extended)", "Artist One", 200),
        TrackMatcher.MatchCandidate("demo", "Song Title (Demo)", "Artist One", 200),
      )
    assertNull(
      TrackMatcher.selectBestMatch(unrequested, "Song Title", "Artist One", 200_000L),
    )
  }

  @Test
  fun rejectsSingleGenericSurnameArtistCollision() {
    val candidates =
      listOf(
        TrackMatcher.MatchCandidate("wrong-singh", "Dilbar", "Mika Singh", 200),
      )
    assertNull(
      TrackMatcher.selectBestMatch(candidates, "Dilbar", "Arijit Singh", 200_000L),
    )
  }
}
