package echo.music.iad1tya.extensions

import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Single source of truth for continuous title/artist/device marquee scrolling across Cadence Music.
 * Replaces scattered basicMarquee() configs with one predictable timing curve.
 */
fun Modifier.cadenceMarquee(
  initialDelayMillis: Int = 1200,
  velocity: Dp = 30.dp,
): Modifier =
  this.basicMarquee(
    iterations = Int.MAX_VALUE,
    initialDelayMillis = initialDelayMillis,
    velocity = velocity,
  )
