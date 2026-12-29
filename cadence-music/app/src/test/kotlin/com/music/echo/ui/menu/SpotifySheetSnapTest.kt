package echo.music.iad1tya.ui.menu

import org.junit.Assert.assertEquals
import org.junit.Test

class SpotifySheetSnapTest {
  private val half = 550f
  private val max = 920f

  @Test
  fun fastUpwardFlickAlwaysExpands() {
    assertEquals(
      SheetSnapAction.EXPAND,
      computeSheetSnapAction(currentPx = half, halfPx = half, maxPx = max, velocityY = -1000f, allowDirectDismissAtHalf = true),
    )
  }

  @Test
  fun fastDownwardFlickFromExpandedCollapsesToHalfFirst() {
    assertEquals(
      SheetSnapAction.COLLAPSE_TO_HALF,
      computeSheetSnapAction(currentPx = max, halfPx = half, maxPx = max, velocityY = 1400f, allowDirectDismissAtHalf = true),
    )
  }

  @Test
  fun fastDownwardFlickFromHalfDismissesWhenAllowed() {
    assertEquals(
      SheetSnapAction.DISMISS,
      computeSheetSnapAction(currentPx = half, halfPx = half, maxPx = max, velocityY = 1400f, allowDirectDismissAtHalf = true),
    )
    assertEquals(
      SheetSnapAction.COLLAPSE_TO_HALF,
      computeSheetSnapAction(currentPx = half, halfPx = half, maxPx = max, velocityY = 1400f, allowDirectDismissAtHalf = false),
    )
  }

  @Test
  fun pulledFarBelowHalfDismissesWithoutFlick() {
    assertEquals(
      SheetSnapAction.DISMISS,
      computeSheetSnapAction(currentPx = 400f, halfPx = half, maxPx = max, velocityY = 0f, allowDirectDismissAtHalf = true),
    )
  }

  @Test
  fun slowReleaseSnapsToNearestAnchor() {
    assertEquals(
      SheetSnapAction.EXPAND,
      computeSheetSnapAction(currentPx = 750f, halfPx = half, maxPx = max, velocityY = 0f, allowDirectDismissAtHalf = true),
    )
    assertEquals(
      SheetSnapAction.COLLAPSE_TO_HALF,
      computeSheetSnapAction(currentPx = 700f, halfPx = half, maxPx = max, velocityY = 0f, allowDirectDismissAtHalf = true),
    )
  }
}
