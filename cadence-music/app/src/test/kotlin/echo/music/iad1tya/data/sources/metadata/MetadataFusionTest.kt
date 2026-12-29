package echo.music.iad1tya.data.sources.metadata

import echo.music.iad1tya.data.sources.extra.ExtraAudioSources
import echo.music.iad1tya.data.sources.extra.SaavnRichCredits
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetadataFusionTest {
  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun mergeTrackMetadata_prefersMusicBrainzThenJioSaavnThenItunes() {
    val mb =
      VerifiedTrackMetadata(
        recordingMbid = "mb-123",
        artistMbid = "artist-456",
        albumTitle = "Making Memories",
        songwriters = listOf("Karan Aujla"),
        producers = listOf("Ikky"),
      )
    val saavn =
      SaavnRichCredits(
        album = "Making Memories (Saavn)",
        label = "Rehaan Records",
        releaseDate = "2023-08-18",
        year = "2023",
        language = "Punjabi",
        composers = listOf("Ikky"),
        lyricists = listOf("Karan Aujla"),
        copyright = "© 2023 Rehaan Records",
      )
    val itunes =
      ItunesTrackInfo(
        albumTitle = "Making Memories (iTunes)",
        genre = "Punjabi Pop",
        releaseDate = "2023-08-17",
      )

    val merged =
      MetadataEnrichmentRepository.mergeTrackMetadata(
        mb = mb,
        saavn = saavn,
        itunes = itunes,
        knownIsrc = "INZ031412345",
      )
    assertNotNull(merged)
    assertEquals("mb-123", merged!!.recordingMbid)
    assertEquals("INZ031412345", merged.isrc)
    assertEquals("Making Memories", merged.albumTitle)
    assertEquals("Rehaan Records", merged.recordLabel)
    assertEquals("2023-08-18", merged.releaseDate)
    assertEquals(listOf("Karan Aujla"), merged.songwriters)
    assertEquals(listOf("Ikky"), merged.producers)
    assertEquals(listOf("Ikky"), merged.composers)
    assertEquals(listOf("Karan Aujla"), merged.lyricists)
    assertEquals("Punjabi Pop", merged.genre)
    assertEquals("Punjabi", merged.language)
    assertEquals(listOf("MusicBrainz", "JioSaavn", "iTunes"), merged.sourceBadges)
  }

  @Test
  fun mergeTrackMetadata_fillsIndianTrackWhenMusicBrainzIsNull() {
    val saavn =
      SaavnRichCredits(
        album = "Bairan",
        label = "Speed Records",
        year = "2024",
        language = "Haryanvi",
        composers = listOf("Banjaare"),
        lyricists = listOf("Banjaare"),
      )
    val merged = MetadataEnrichmentRepository.mergeTrackMetadata(null, saavn, null)
    assertNotNull(merged)
    assertEquals("Bairan", merged!!.albumTitle)
    assertEquals("Speed Records", merged.recordLabel)
    assertEquals("2024", merged.releaseDate)
    assertEquals("Haryanvi", merged.language)
    assertEquals(listOf("JioSaavn"), merged.sourceBadges)
    assertNull(MetadataEnrichmentRepository.mergeTrackMetadata(null, null, null))
  }

  @Test
  fun extraAudioSources_extractsRichCreditsAndDecodesHtmlEntities() {
    val raw =
      """
      {
        "year": "2024",
        "language": "hindi",
        "more_info": {
          "album": "Rock &amp; Soul",
          "label": "T-Series",
          "release_date": "2024-05-10",
          "music": "Pritam, Arijit Singh",
          "lyricist": "Amitabh Bhattacharya",
          "singers": "Arijit Singh",
          "copyright_text": "℗ 2024 Super Cassettes"
        }
      }
      """.trimIndent()
    val obj = json.parseToJsonElement(raw) as JsonObject
    val credits = ExtraAudioSources.extractRichCreditsFromSong(obj)
    assertNotNull(credits)
    assertEquals("Rock & Soul", credits!!.album)
    assertEquals("T-Series", credits.label)
    assertEquals("2024-05-10", credits.releaseDate)
    assertEquals("Hindi", credits.language)
    assertEquals(listOf("Pritam", "Arijit Singh"), credits.composers)
    assertEquals(listOf("Amitabh Bhattacharya"), credits.lyricists)
    assertEquals("℗ 2024 Super Cassettes", credits.copyright)
  }

  @Test
  fun verifiedTrackMetadata_decodesLegacyCacheWithoutNewFields() {
    val legacyJson =
      """{"recordingMbid":"abc","isrc":"USRC12345678","albumTitle":"Legacy","songwriters":["A"]}"""
    val decoded = json.decodeFromString<VerifiedTrackMetadata>(legacyJson)
    assertEquals("abc", decoded.recordingMbid)
    assertEquals("Legacy", decoded.albumTitle)
    assertTrue(decoded.composers.isEmpty())
    assertTrue(decoded.sourceBadges.isEmpty())
    assertNull(decoded.genre)
  }
}
