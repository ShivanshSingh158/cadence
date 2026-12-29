package echo.music.iad1tya.ui.screens.settings

import echo.music.iad1tya.constants.SHARE_ANONYMOUS_REPORTS_DEFAULT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchIntegrityTest {

  private val validBaseRoutes =
    setOf(
      "settings/account",
      "settings/lastfm",
      "settings/discord",
      "stats",
      "settings/player",
      "settings/media_quality",
      "settings/audio_sources",
      "settings/extensions",
      "settings/appearance/haptics",
      "settings/equalizer",
      "settings/audio_lab",
      "settings/appearance",
      "settings/appearance/theme",
      "settings/widget",
      "settings/ai",
      "settings/content",
      "blocked_artists",
      "disliked_songs",
      "settings/music_flow",
      "downloaded_hub",
      "settings/storage",
      "settings/backup_restore",
      "settings/spotify_import",
      "settings/update",
      "settings/troubleshoot",
      "uptime",
      "settings/licenses",
    )

  private val bannedTerms =
    listOf(
      "liquid glass",
      "echo connect",
      "bitchord",
      "sadie sink",
      "sabrina carpenter",
      "millie bobby",
      "buy me a coffee",
      "patreon",
      "upi",
      "navidrome",
      "jellyfin",
      "listen together",
      "automix debug",
    )

  @Test
  fun allSearchRoutesExist() {
    val invalid = CLEAN_SEARCHABLE_SETTINGS.filter { it.route.substringBefore("?") !in validBaseRoutes }
    assertTrue("Found invalid routes: ${invalid.map { "${it.title} -> ${it.route}" }}", invalid.isEmpty())
  }

  @Test
  fun noDuplicateTitleRoutePairs() {
    val seen = mutableSetOf<Pair<String, String>>()
    val dupes = mutableListOf<String>()
    for (entry in CLEAN_SEARCHABLE_SETTINGS) {
      val key = entry.title.lowercase() to entry.route
      if (!seen.add(key)) dupes.add("${entry.title} -> ${entry.route}")
    }
    assertTrue("Duplicate searchable settings: $dupes", dupes.isEmpty())
  }

  @Test
  fun noRetiredOrLegacyTermsInIndex() {
    val hits = mutableListOf<String>()
    for (entry in CLEAN_SEARCHABLE_SETTINGS) {
      val blob = "${entry.title} ${entry.description.orEmpty()}".lowercase()
      for (term in bannedTerms) {
        if (blob.contains(term)) hits.add("${entry.title} contains '$term'")
      }
    }
    assertTrue("Retired terms leaked into SearchableSettings: $hits", hits.isEmpty())
  }

  @Test
  fun diagnosticsDefaultsToOptInOff() {
    assertFalse("Crash reporting must default to OFF for FOSS trust", SHARE_ANONYMOUS_REPORTS_DEFAULT)
    assertEquals(true, CLEAN_SEARCHABLE_SETTINGS.any { it.route == "settings/content" && it.aliasesLower.contains("crash") })
  }
}
