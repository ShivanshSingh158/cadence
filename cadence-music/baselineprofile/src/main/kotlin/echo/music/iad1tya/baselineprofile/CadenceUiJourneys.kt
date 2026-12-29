package echo.music.iad1tya.baselineprofile

import android.graphics.Point
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

/**
 * Shared UI Automator user journeys reused by both [BaselineProfileGenerator] and
 * [CadenceMacrobenchmarks].
 *
 * Covers:
 * 1. Cold start -> Home render (Startup Profile)
 * 2. Home scroll fling
 * 3. Podcasts tab open & scroll
 * 4. Search open & type query
 * 5. Library open & scroll
 * 6. MiniPlayer expand -> Player -> Lyrics scroll -> collapse
 * 7. Song play click
 */
internal object CadenceUiJourneys {
  private const val WAIT_LONG_MS = 10_000L
  private const val WAIT_MED_MS = 5_000L
  private const val WAIT_SHORT_MS = 2_000L

  /** Journey 1: Cold start to Home first rendered frame. */
  fun MacrobenchmarkScope.coldStartToHome() {
    pressHome()
    startActivityAndWait()
    device.wait(Until.hasObject(By.pkg(packageName).depth(0)), WAIT_LONG_MS)
    // Wait until bottom navigation or scrollable home content is present.
    val hasHomeTab = device.wait(Until.hasObject(By.text("Home").pkg(packageName)), WAIT_LONG_MS)
    if (!hasHomeTab) {
      device.wait(Until.hasObject(By.scrollable(true).pkg(packageName)), WAIT_MED_MS)
    }
    device.waitForIdle(WAIT_SHORT_MS)
  }

  /** Journey 2: Home scroll fling down and back up. */
  fun MacrobenchmarkScope.homeScrollFling() {
    openNavTab("Home")
    val scroller = findMainScrollable() ?: return
    scroller.setGestureMargin(device.displayWidth / 8)
    scroller.fling(Direction.DOWN)
    device.waitForIdle(WAIT_SHORT_MS)
    scroller.fling(Direction.DOWN)
    device.waitForIdle(WAIT_SHORT_MS)
    scroller.fling(Direction.UP)
    device.waitForIdle(WAIT_SHORT_MS)
  }

  /** Journey 3: Podcasts tab open & scroll. */
  fun MacrobenchmarkScope.podcastsTabOpenAndScroll() {
    openNavTab("Podcast")
    device.waitForIdle(WAIT_MED_MS)
    val scroller = findMainScrollable() ?: return
    scroller.setGestureMargin(device.displayWidth / 8)
    scroller.fling(Direction.DOWN)
    device.waitForIdle(WAIT_SHORT_MS)
    scroller.fling(Direction.UP)
    device.waitForIdle(WAIT_SHORT_MS)
  }

  /** Journey 4: Search open & type query. */
  fun MacrobenchmarkScope.searchOpenAndType(query: String = "lo-fi") {
    openNavTab("Search")
    device.waitForIdle(WAIT_MED_MS)
    val input =
      device.wait(Until.findObject(By.clazz("android.widget.EditText").pkg(packageName)), WAIT_MED_MS)
        ?: device.wait(Until.findObject(By.descContains("Search").pkg(packageName)), WAIT_SHORT_MS)
          ?.also {
            it.click()
            device.waitForIdle(WAIT_SHORT_MS)
          }
          ?.let {
            device.wait(Until.findObject(By.clazz("android.widget.EditText").pkg(packageName)), WAIT_MED_MS)
          }
    input?.apply {
      click()
      text = query
    }
    device.waitForIdle(WAIT_MED_MS)
  }

  /** Journey 5: Library open & scroll. */
  fun MacrobenchmarkScope.libraryOpenAndScroll() {
    openNavTab("Library")
    device.waitForIdle(WAIT_MED_MS)
    val scroller = findMainScrollable() ?: return
    scroller.setGestureMargin(device.displayWidth / 8)
    scroller.fling(Direction.DOWN)
    device.waitForIdle(WAIT_SHORT_MS)
    scroller.fling(Direction.UP)
    device.waitForIdle(WAIT_SHORT_MS)
  }

  /** Journey 7: Song play click (taps the first playable row/card visible in Search or Home). */
  fun MacrobenchmarkScope.songPlayClick() {
    val target =
      device.wait(Until.findObject(By.descContains("Play").pkg(packageName)), WAIT_SHORT_MS)
        ?: device.findObjects(By.clickable(true).pkg(packageName)).firstOrNull { obj ->
          val b = obj.visibleBounds
          // Skip top bar and bottom nav chrome; target a content row/card.
          b.top > device.displayHeight / 5 && b.bottom < (device.displayHeight * 4) / 5 && b.height() > 120
        }
    target?.click()
    device.waitForIdle(WAIT_MED_MS)
  }

  /** Journey 6: MiniPlayer expand -> Player -> Lyrics scroll -> collapse. */
  fun MacrobenchmarkScope.miniPlayerExpandLyricsCollapse() {
    // MiniPlayer sits directly above the bottom navigation bar (or inside the floating pill).
    val miniPlayerX = device.displayWidth / 2
    val miniPlayerStartY = (device.displayHeight * 83) / 100
    val expandEndY = device.displayHeight / 4
    device.swipe(Point(miniPlayerX, miniPlayerStartY), Point(miniPlayerX, expandEndY), 25)
    device.waitForIdle(WAIT_MED_MS)

    // Attempt to open inline/full lyrics if a Lyrics toggle is visible.
    val lyricsToggle =
      device.wait(Until.findObject(By.descContains("Lyrics").pkg(packageName)), WAIT_SHORT_MS)
        ?: device.findObject(By.textContains("Lyrics").pkg(packageName))
    lyricsToggle?.click()
    device.waitForIdle(WAIT_SHORT_MS)

    findMainScrollable()?.let { scroller ->
      scroller.setGestureMargin(device.displayWidth / 8)
      scroller.scroll(Direction.DOWN, 0.8f)
      device.waitForIdle(WAIT_SHORT_MS)
    }

    // Collapse player sheet back down.
    device.swipe(Point(miniPlayerX, expandEndY), Point(miniPlayerX, miniPlayerStartY), 25)
    device.waitForIdle(WAIT_SHORT_MS)
  }

  private fun MacrobenchmarkScope.openNavTab(label: String) {
    val tab =
      device.wait(Until.findObject(By.text(label).pkg(packageName)), WAIT_SHORT_MS)
        ?: device.wait(Until.findObject(By.desc(label).pkg(packageName)), WAIT_SHORT_MS)
    tab?.click()
    device.waitForIdle(WAIT_SHORT_MS)
  }

  private fun MacrobenchmarkScope.findMainScrollable(): UiObject2? =
    device.wait(Until.findObject(By.scrollable(true).pkg(packageName)), WAIT_MED_MS)
}
