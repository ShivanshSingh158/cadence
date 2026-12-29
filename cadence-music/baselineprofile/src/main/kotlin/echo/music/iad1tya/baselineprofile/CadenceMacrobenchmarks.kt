package echo.music.iad1tya.baselineprofile

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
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
 * Macrobenchmark suite measuring startup latency ([StartupTimingMetric]) and scroll/gesture jank
 * ([FrameTimingMetric]) across all 7 critical Cadence Music user journeys.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class CadenceMacrobenchmarks {
  @get:Rule val benchmarkRule = MacrobenchmarkRule()

  private val targetPackage: String
    get() =
      InstrumentationRegistry.getArguments().getString("targetAppId") ?: "com.oshostream.music"

  @Test
  fun startupColdNone() = measureStartup(CompilationMode.None())

  @Test
  fun startupColdPartialProfile() = measureStartup(CompilationMode.Partial())

  private fun measureStartup(compilationMode: CompilationMode) {
    benchmarkRule.measureRepeated(
      packageName = targetPackage,
      metrics = listOf(StartupTimingMetric()),
      compilationMode = compilationMode,
      iterations = 8,
      startupMode = StartupMode.COLD,
      setupBlock = { pressHome() },
    ) {
      coldStartToHome()
    }
  }

  @Test
  fun homeScrollFrameTiming() {
    benchmarkRule.measureRepeated(
      packageName = targetPackage,
      metrics = listOf(FrameTimingMetric()),
      compilationMode = CompilationMode.Partial(),
      iterations = 5,
      startupMode = StartupMode.WARM,
      setupBlock = { coldStartToHome() },
    ) {
      homeScrollFling()
    }
  }

  @Test
  fun podcastsTabScrollFrameTiming() {
    benchmarkRule.measureRepeated(
      packageName = targetPackage,
      metrics = listOf(FrameTimingMetric()),
      compilationMode = CompilationMode.Partial(),
      iterations = 5,
      startupMode = StartupMode.WARM,
      setupBlock = { coldStartToHome() },
    ) {
      podcastsTabOpenAndScroll()
    }
  }

  @Test
  fun searchOpenAndTypeFrameTiming() {
    benchmarkRule.measureRepeated(
      packageName = targetPackage,
      metrics = listOf(FrameTimingMetric()),
      compilationMode = CompilationMode.Partial(),
      iterations = 5,
      startupMode = StartupMode.WARM,
      setupBlock = { coldStartToHome() },
    ) {
      searchOpenAndType("lo-fi")
    }
  }

  @Test
  fun libraryScrollFrameTiming() {
    benchmarkRule.measureRepeated(
      packageName = targetPackage,
      metrics = listOf(FrameTimingMetric()),
      compilationMode = CompilationMode.Partial(),
      iterations = 5,
      startupMode = StartupMode.WARM,
      setupBlock = { coldStartToHome() },
    ) {
      libraryOpenAndScroll()
    }
  }

  @Test
  fun songPlayClickFrameTiming() {
    benchmarkRule.measureRepeated(
      packageName = targetPackage,
      metrics = listOf(FrameTimingMetric()),
      compilationMode = CompilationMode.Partial(),
      iterations = 5,
      startupMode = StartupMode.WARM,
      setupBlock = { coldStartToHome() },
    ) {
      songPlayClick()
    }
  }

  @Test
  fun miniPlayerExpandLyricsCollapseFrameTiming() {
    benchmarkRule.measureRepeated(
      packageName = targetPackage,
      metrics = listOf(FrameTimingMetric()),
      compilationMode = CompilationMode.Partial(),
      iterations = 5,
      startupMode = StartupMode.WARM,
      setupBlock = { coldStartToHome() },
    ) {
      miniPlayerExpandLyricsCollapse()
    }
  }
}
