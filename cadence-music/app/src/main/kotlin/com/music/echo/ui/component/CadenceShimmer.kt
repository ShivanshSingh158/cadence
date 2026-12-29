package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.ui.theme.LocalMotionBudget
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing

/**
 * Calm single-clock skeleton pulse (0.55f <-> 0.95f, 1400 ms, FastOutSlowInEasing, Reverse).
 * Zero shader passes, zero offscreen layers, zero per-frame allocations.
 * Falls back to static 1f when reduced motion, LOW tier, battery saver, thermal throttle, or ON_STOP.
 */
@Composable
fun rememberCadenceSkeletonPulse(): State<Float> {
  val budget = LocalMotionBudget.current
  if (!budget.animateSkeleton) {
    return remember { mutableFloatStateOf(1f) }
  }
  val transition = rememberInfiniteTransition(label = "cadence_skeleton_pulse")
  return transition.animateFloat(
    initialValue = 0.55f,
    targetValue = 0.95f,
    animationSpec =
      infiniteRepeatable(
        animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
    label = "cadence_skeleton_alpha",
  )
}

/**
 * Applies the calm single-clock skeleton alpha pulse on the GPU RenderNode (graphicsLayer)
 * with zero per-frame recomposition or layout invalidation.
 */
@Composable
fun Modifier.cadenceSkeletonPulse(pulse: State<Float> = rememberCadenceSkeletonPulse()): Modifier =
  this.graphicsLayer { alpha = pulse.value }

/**
 * Shared theme-matched base surface color for Cadence skeletons.
 */
@Composable
fun rememberCadenceSkeletonColor(): Color {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  return if (isNothing) nothingTokens.surface2 else MaterialTheme.colorScheme.surfaceContainerHigh
}

/**
 * Calm Cadence-token skeleton brush with zero offscreen shaders, zero linear-gradient matrix
 * churn, and ZERO per-frame recomposition. Pair with [Modifier.cadenceSkeletonPulse] on the
 * enclosing skeleton container so alpha pulsing happens strictly on the GPU RenderNode.
 */
@Composable
fun rememberCadenceShimmerBrush(): Brush {
  val baseColor = rememberCadenceSkeletonColor()
  return remember(baseColor) { SolidColor(baseColor.copy(alpha = 0.78f)) }
}

/**
 * Exact-geometry Spotify-style detail hero skeleton shared by Playlist, SpotifyPlaylist, and Album screens.
 * Mirrors centered cover -> left-aligned title & meta -> action bar (Save/Download/Share + Shuffle + Play circle) -> tracks.
 */
@Composable
fun CadenceDetailHeroSkeleton(
  modifier: Modifier = Modifier,
  showDownloadButton: Boolean = true,
  trackCount: Int = 7,
  coverSizeOverride: Dp? = null,
) {
  val brush = rememberCadenceShimmerBrush()
  val screenWidth = LocalConfiguration.current.screenWidthDp.dp
  val coverSize = coverSizeOverride ?: (screenWidth * 0.62f).coerceIn(184.dp, 280.dp)

  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).cadenceSkeletonPulse(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Centered square cover art
    Box(
      modifier =
        Modifier.size(coverSize)
          .align(Alignment.CenterHorizontally)
          .clip(RoundedCornerShape(8.dp))
          .background(brush),
    )

    Spacer(Modifier.height(4.dp))

    // Title + creator + metadata lines (left-aligned to match real header)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier = Modifier.fillMaxWidth(0.62f).height(24.dp).clip(RoundedCornerShape(5.dp)).background(brush),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(brush))
        Box(modifier = Modifier.width(120.dp).height(13.dp).clip(RoundedCornerShape(4.dp)).background(brush))
      }
      Box(
        modifier = Modifier.fillMaxWidth(0.36f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(brush),
      )
    }

    // Action row: Save / Download / Share on left, Shuffle & 48dp Play circle on right
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(brush))
        if (showDownloadButton) {
          Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(brush))
        }
        Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(brush))
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(brush))
        Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(brush))
      }
    }

    // Track rows
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
      repeat(trackCount) { idx ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(brush))
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val titleFrac = when (idx % 3) {
              0 -> 0.72f
              1 -> 0.56f
              else -> 0.80f
            }
            Box(
              modifier = Modifier.fillMaxWidth(titleFrac).height(14.dp).clip(RoundedCornerShape(4.dp)).background(brush),
            )
            Box(
              modifier = Modifier.fillMaxWidth(0.42f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(brush),
            )
          }
          Box(modifier = Modifier.size(width = 6.dp, height = 18.dp).clip(RoundedCornerShape(3.dp)).background(brush))
        }
      }
    }
  }
}

/**
 * Exact-geometry skeleton matching the redesigned ArtistScreen:
 * edge-to-edge hero -> title & listeners -> Follow/More + Shuffle/Play -> Popular tracks.
 */
@Composable
fun CadenceArtistHeroSkeleton(
  modifier: Modifier = Modifier,
  trackCount: Int = 5,
) {
  val brush = rememberCadenceShimmerBrush()
  Column(modifier = modifier.fillMaxSize().cadenceSkeletonPulse()) {
    // Full-bleed hero image placeholder
    Box(
      modifier = Modifier.fillMaxWidth().height(300.dp).background(brush),
    )
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Artist name + monthly listeners
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth(0.58f).height(28.dp).clip(RoundedCornerShape(5.dp)).background(brush))
        Box(modifier = Modifier.fillMaxWidth(0.40f).height(13.dp).clip(RoundedCornerShape(4.dp)).background(brush))
      }
      // Action row: Follow pill + More on left, Shuffle + 48dp Play circle on right
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Box(modifier = Modifier.size(width = 88.dp, height = 34.dp).clip(CircleShape).background(brush))
          Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(brush))
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(brush))
          Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(brush))
        }
      }
      // Popular header
      Box(modifier = Modifier.width(100.dp).height(18.dp).clip(RoundedCornerShape(4.dp)).background(brush))
      // Popular rows
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(trackCount) { idx ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(modifier = Modifier.width(16.dp).height(14.dp).clip(RoundedCornerShape(3.dp)).background(brush))
            Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(brush))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              val w = if (idx % 2 == 0) 0.72f else 0.56f
              Box(modifier = Modifier.fillMaxWidth(w).height(14.dp).clip(RoundedCornerShape(4.dp)).background(brush))
              Box(modifier = Modifier.fillMaxWidth(0.38f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(brush))
            }
          }
        }
      }
    }
  }
}

/**
 * 2-column square-card skeleton grid used across Home, Library, Browse, Account, and "You might also like".
 */
@Composable
fun CadenceGridShimmer(
  rows: Int = 3,
  modifier: Modifier = Modifier,
  cardCornerDp: Int = 6,
  circular: Boolean = false,
) {
  val brush = rememberCadenceShimmerBrush()
  val shape = if (circular) CircleShape else RoundedCornerShape(cardCornerDp.dp)
  Column(
    modifier = modifier.fillMaxWidth().cadenceSkeletonPulse(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    repeat(rows) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        repeat(2) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .aspectRatio(1f)
                  .clip(shape)
                  .background(brush),
            )
            Box(
              modifier =
                Modifier.fillMaxWidth(0.8f)
                  .height(14.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(brush),
            )
            Box(
              modifier =
                Modifier.fillMaxWidth(0.55f)
                  .height(11.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(brush),
            )
          }
        }
      }
    }
  }
}

/**
 * Compact 2-column edgy mood/genre card grid skeleton matching MoodAndGenresScreen.
 */
@Composable
fun CadenceMoodGridShimmer(
  rows: Int = 5,
  modifier: Modifier = Modifier,
) {
  val brush = rememberCadenceShimmerBrush()
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).cadenceSkeletonPulse(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    repeat(rows) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        repeat(2) {
          Box(
            modifier =
              Modifier.weight(1f)
                .height(84.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(brush),
          )
        }
      }
    }
  }
}

/**
 * List-row skeleton used across Search, Library, and track lists while loading.
 */
@Composable
fun CadenceListShimmer(
  count: Int = 6,
  modifier: Modifier = Modifier,
  showTrailingDot: Boolean = false,
) {
  val brush = rememberCadenceShimmerBrush()
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).cadenceSkeletonPulse(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    repeat(count) { idx ->
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier =
            Modifier.size(48.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(brush),
        )
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          val w = when (idx % 3) {
            0 -> 0.72f
            1 -> 0.58f
            else -> 0.80f
          }
          Box(
            modifier =
              Modifier.fillMaxWidth(w)
                .height(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(brush),
          )
          Box(
            modifier =
              Modifier.fillMaxWidth(0.45f)
                .height(11.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(brush),
          )
        }
        if (showTrailingDot) {
          Box(
            modifier = Modifier.size(width = 6.dp, height = 18.dp).clip(RoundedCornerShape(3.dp)).background(brush),
          )
        }
      }
    }
  }
}

/**
 * Exact-geometry skeleton matching PodcastChannelScreen: circular avatar + name + Follow row + 16:9 episode cards.
 */
@Composable
fun CadencePodcastChannelSkeleton(
  modifier: Modifier = Modifier,
  episodeCount: Int = 4,
) {
  val brush = rememberCadenceShimmerBrush()
  Column(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 20.dp).cadenceSkeletonPulse(),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Spacer(Modifier.height(36.dp))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Box(modifier = Modifier.size(72.dp).clip(CircleShape).background(brush))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth(0.62f).height(22.dp).clip(RoundedCornerShape(5.dp)).background(brush))
        Box(modifier = Modifier.fillMaxWidth(0.40f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(brush))
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
      Box(modifier = Modifier.size(width = 96.dp, height = 36.dp).clip(CircleShape).background(brush))
      Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(brush))
      Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(brush))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
      Box(modifier = Modifier.size(width = 76.dp, height = 18.dp).clip(RoundedCornerShape(4.dp)).background(brush))
      Box(modifier = Modifier.size(width = 76.dp, height = 18.dp).clip(RoundedCornerShape(4.dp)).background(brush))
    }
    Spacer(Modifier.height(2.dp))
    repeat(episodeCount) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier.width(92.dp)
                .height(52.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(brush),
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.fillMaxWidth(0.86f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(brush))
            Box(modifier = Modifier.fillMaxWidth(0.55f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(brush))
          }
        }
        Box(modifier = Modifier.fillMaxWidth(0.38f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(brush))
      }
    }
  }
}
