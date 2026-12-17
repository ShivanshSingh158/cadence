package com.oshostream.app.ui.util

import com.oshostream.app.data.model.ContentSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareLinkBuilderTest {

  @Test
  fun formatAndParseCompactTimestamp_roundTripsHumanReadableAtTokens() {
    assertEquals("", ShareLinkBuilder.formatCompactTimestamp(4_999L))
    assertEquals("45s", ShareLinkBuilder.formatCompactTimestamp(45_000L))
    assertEquals("14m22s", ShareLinkBuilder.formatCompactTimestamp(862_000L))
    assertEquals("1h2m5s", ShareLinkBuilder.formatCompactTimestamp(3_725_000L))

    assertEquals(0L, ShareLinkBuilder.parseCompactTimestamp(null))
    assertEquals(0L, ShareLinkBuilder.parseCompactTimestamp("bad"))
    assertEquals(45_000L, ShareLinkBuilder.parseCompactTimestamp("45s"))
    assertEquals(862_000L, ShareLinkBuilder.parseCompactTimestamp("14m22s"))
    assertEquals(3_725_000L, ShareLinkBuilder.parseCompactTimestamp("1h2m5s"))
  }

  @Test
  fun withTimestamp_togglesAndReplacesCleanlyWithoutAccumulatingParams() {
    val clean = "https://cadence-share.vercel.app/e/8k3m9p2x"
    val stamped = ShareLinkBuilder.withTimestamp(clean, 862_000L, includeTimestamp = true)
    assertEquals("https://cadence-share.vercel.app/e/8k3m9p2x?at=14m22s", stamped)

    val updated = ShareLinkBuilder.withTimestamp(stamped, 90_000L, includeTimestamp = true)
    assertEquals("https://cadence-share.vercel.app/e/8k3m9p2x?at=1m30s", updated)

    val cleared = ShareLinkBuilder.withTimestamp(updated, 90_000L, includeTimestamp = false)
    assertEquals(clean, cleared)
  }

  @Test
  fun deterministicShortCode_containsDigitAndDetectsWithoutSeriesSlugCollision() {
    val epCode = ShareLinkBuilder.deterministicShortCode("e", "ytv:dQw4w9WgXcQ")
    val oshoCode = ShareLinkBuilder.deterministicShortCode("s", "meditation")

    assertEquals(8, epCode.length)
    assertTrue(epCode.any { it in '2'..'9' })
    assertTrue(ShareLinkBuilder.isShortCode(epCode))
    assertTrue(ShareLinkBuilder.isShortCode(oshoCode))

    // Real human-readable slugs must NOT be misclassified as short codes
    assertFalse(ShareLinkBuilder.isShortCode("meditation"))
    assertFalse(ShareLinkBuilder.isShortCode("vigyan-bhairav-tantra"))
    assertFalse(ShareLinkBuilder.isShortCode("ytv:dQw4w9WgXcQ"))
    assertFalse(ShareLinkBuilder.isShortCode("v/dQw4w9WgXcQ"))
  }

  @Test
  fun canonicalOfflineLinks_stayShortWithoutMetadataBloat() {
    val epTarget =
      ShareTarget.EpisodeTarget(
        episodeSlug = "ytc_ep:dQw4w9WgXcQ:123",
        seriesSlug = "ytch:UCx8K92",
        title =
          "Very Long Discourse Title That Previously Bloated Every Shared Link Over 300 Characters",
        creator = "Long Channel Name",
        imageUrl = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
        sourceType = ContentSource.YOUTUBE_VIDEO,
        currentPositionMs = 862_000L,
      )
    val epUrl = ShareLinkBuilder.buildEpisodeShareUrl(epTarget, includeTimestamp = false)
    assertEquals("${ShareLinkBuilder.shareBaseUrl()}/e/v/dQw4w9WgXcQ", epUrl)
    assertFalse(epUrl.contains("ti="))
    assertFalse(epUrl.contains("img="))

    val chTarget =
      ShareTarget.SeriesTarget(
        seriesSlug = "ytch:UCx8K92",
        title = "Dwarkesh Podcast",
        creator = "Dwarkesh",
        imageUrl = "https://yt3.ggpht.com/avatar.jpg",
        sourceType = ContentSource.YOUTUBE_CHANNEL,
      )
    assertEquals(
      "${ShareLinkBuilder.shareBaseUrl()}/s/ch/UCx8K92",
      ShareLinkBuilder.buildSeriesShareUrl(chTarget),
    )

    val oshoSeries =
      ShareTarget.SeriesTarget(
        seriesSlug = "vigyan-bhairav-tantra",
        title = "Vigyan Bhairav Tantra",
        creator = "Osho",
        imageUrl = null,
        sourceType = ContentSource.OSHO_WORLD,
      )
    assertEquals(
      "${ShareLinkBuilder.shareBaseUrl()}/s/o/vigyan-bhairav-tantra",
      ShareLinkBuilder.buildSeriesShareUrl(oshoSeries),
    )
  }

  @Test
  fun decompressGzipBounded_rejectsOversizedPayloadsAndValidatesNormalOnes() {
    val sampleJson =
      """{"n":"Morning Sanctuary","tr":[{"g":"ytv:abc","t":"Talk 1"}]}""".toByteArray()
    val baos = java.io.ByteArrayOutputStream()
    java.util.zip.GZIPOutputStream(baos).use { it.write(sampleJson) }
    val compressed = baos.toByteArray()

    val ok = ShareLinkBuilder.decompressGzipBounded(compressed, 4096)
    assertTrue(ok != null && ok.contentEquals(sampleJson))

    val blocked = ShareLinkBuilder.decompressGzipBounded(compressed, 16)
    assertEquals(null, blocked)
  }
}
