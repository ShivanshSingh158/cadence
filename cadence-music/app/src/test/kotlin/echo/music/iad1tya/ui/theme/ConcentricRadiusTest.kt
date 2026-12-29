package echo.music.iad1tya.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class ConcentricRadiusTest {
  @Test
  fun step1_exactSubtractionWhenPaddingIsSmall() {
    assertEquals(8.dp, CadenceTokens.concentricRadius(outer = 12.dp, padding = 4.dp))
    assertEquals(16.dp, CadenceTokens.concentricRadius(outer = 24.dp, padding = 8.dp))
  }

  @Test
  fun step2_accountsForBorderWidth() {
    assertEquals(
      7.dp,
      CadenceTokens.concentricRadius(outer = 12.dp, padding = 4.dp, borderWidth = 1.dp),
    )
    assertEquals(
      14.dp,
      CadenceTokens.concentricRadius(outer = 24.dp, padding = 8.dp, borderWidth = 2.dp),
    )
  }

  @Test
  fun step3_clampsAtHalfOuterAndEasesBackAtTwiceOuter() {
    // Exactly at threshold (gap == outer / 2 = 6dp) => floor 6dp
    assertEquals(
      6.dp,
      CadenceTokens.concentricRadius(outer = 12.dp, padding = 6.dp, preferredInner = 10.dp),
    )
    // Beyond 2 * outer (gap >= 24dp) => eases fully back to preferredInner
    assertEquals(
      10.dp,
      CadenceTokens.concentricRadius(outer = 12.dp, padding = 24.dp, preferredInner = 10.dp),
    )
    assertEquals(
      10.dp,
      CadenceTokens.concentricRadius(outer = 12.dp, padding = 32.dp, preferredInner = 10.dp),
    )
    // Spotify docked miniplayer case: outer 6dp, padding 8dp => never collapses to 0dp
    val miniArt =
      CadenceTokens.concentricRadius(outer = 6.dp, padding = 8.dp, preferredInner = 4.dp)
    assertEquals(true, miniArt >= 3.dp && miniArt <= 4.dp)
  }
}
