package echo.music.iad1tya.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import echo.music.iad1tya.baselineprofile.CadenceUiJourneys.coldStartToHome
import echo.music.iad1tya.baselineprofile.CadenceUiJourneys.homeScrollFling
import echo.music.iad1tya.baselineprofile.CadenceUiJourneys.libraryOpenAndScroll
import echo.music.iad1tya.baselineprofile.CadenceUiJourneys.miniPlayerExpandLyricsCollapse
import echo.music.iad1tya.baselineprofile.CadenceUiJourneys.podcastsTabOpenAndScroll
import echo.music.iad1tya.baselineprofile.CadenceUiJourneys.searchOpenAndType
import echo.music.iad1tya.baselineprofile.CadenceUiJourneys.songPlayClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates both:
 * - `startup-prof.txt` (DEX layout optimization for cold start -> Home first frame)
 * - `baseline-prof.txt` (AOT compilation for Home, Podcasts, Search, Library, Play & Player/Lyrics)
 *
 * Run on a physical arm64-v8a device (API 28+):
 * `./gradlew :baselineprofile:generateArm64FossBenchmarkReleaseBaselineProfile`
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {
  @get:Rule val rule = BaselineProfileRule()

  private val targetPackage: String
    get() =
      InstrumentationRegistry.getArguments().getString("targetAppId") ?: "com.oshostream.music"

  @Test
  fun generateStartupProfile() {
    rule.collect(
      packageName = targetPackage,
      includeInStartupProfile = true,
      maxIterations = 10,
      stableIterations = 3,
    ) {
      coldStartToHome()
    }
  }

  @Test
  fun generateUserJourneysBaselineProfile() {
    rule.collect(
      packageName = targetPackage,
      includeInStartupProfile = false,
      maxIterations = 10,
      stableIterations = 3,
    ) {
      coldStartToHome()
      homeScrollFling()
      podcastsTabOpenAndScroll()
      searchOpenAndType("lo-fi")
      libraryOpenAndScroll()
      songPlayClick()
      miniPlayerExpandLyricsCollapse()
    }
  }
}
