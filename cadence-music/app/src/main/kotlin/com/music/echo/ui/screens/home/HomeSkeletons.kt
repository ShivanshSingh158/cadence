package echo.music.iad1tya.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.ui.component.cadenceSkeletonPulse
import echo.music.iad1tya.ui.component.rememberCadenceShimmerBrush

/**
 * Exact-geometry cold-start shimmer matching QuickResumeGrid (2×4) + Moods shelf + WideShelf (128–176dp).
 * Uses a single synced Cadence shimmer wave and eliminates layout shift when real Home data arrives.
 */
@Composable
fun HomeFeedSkeleton(modifier: Modifier = Modifier) {
  val brush = rememberCadenceShimmerBrush()
  val screenWidth = LocalConfiguration.current.screenWidthDp.dp
  // Exact-geometry match with HomeScreen wideCardSize (~28-32% next-card peek on phones).
  val shelfCardWidth =
    when {
      screenWidth >= 840.dp -> 176.dp
      screenWidth >= 600.dp -> 168.dp
      else -> ((screenWidth - 40.dp) / 2.32f).coerceIn(124.dp, 184.dp)
    }
  Column(
    verticalArrangement = Arrangement.spacedBy(18.dp),
    modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp).cadenceSkeletonPulse(),
  ) {
    // 2×4 QuickResumeGrid skeleton (exact match: 50dp height, 7dp spacing, 4dp corners)
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
      repeat(4) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
          repeat(2) {
            Box(
              modifier = Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(4.dp)).background(brush),
            )
          }
        }
      }
    }

    // Two WideShelfRow skeletons matching real Spotify/YT shelf order above Moods (zero CLS jump)
    repeat(2) {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(horizontal = 4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(modifier = Modifier.width(160.dp).height(20.dp).clip(RoundedCornerShape(4.dp)).background(brush))
          Box(modifier = Modifier.width(52.dp).height(12.dp).clip(RoundedCornerShape(4.dp)).background(brush))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          repeat(3) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(modifier = Modifier.size(shelfCardWidth).clip(RoundedCornerShape(6.dp)).background(brush))
              Box(modifier = Modifier.width(shelfCardWidth * 0.78f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(brush))
            }
          }
        }
      }
    }

    Spacer(Modifier.height(16.dp))
  }
}

/**
 * Dedicated shelf-only loading skeleton for Home category/mood pills (e.g. Punjabi, Hindi).
 * Shows sub-filter chip placeholders + 3 horizontal shelf rows — NEVER a fake 2×4 grid.
 */
@Composable
fun CategoryFeedSkeleton(modifier: Modifier = Modifier) {
  val brush = rememberCadenceShimmerBrush()
  val screenWidth = LocalConfiguration.current.screenWidthDp.dp
  val shelfCardWidth =
    when {
      screenWidth >= 840.dp -> 176.dp
      screenWidth >= 600.dp -> 168.dp
      else -> ((screenWidth - 40.dp) / 2.32f).coerceIn(124.dp, 184.dp)
    }
  Column(
    verticalArrangement = Arrangement.spacedBy(20.dp),
    modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp).cadenceSkeletonPulse(),
  ) {
    // Sub-filter pills shimmer row
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
      listOf(112.dp, 96.dp, 108.dp, 88.dp).forEach { w ->
        Box(
          modifier =
            Modifier.width(w)
              .height(32.dp)
              .clip(androidx.compose.foundation.shape.CircleShape)
              .background(brush),
        )
      }
    }

    // 3 variable horizontal shelf skeletons
    repeat(3) {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(horizontal = 4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(modifier = Modifier.width(172.dp).height(20.dp).clip(RoundedCornerShape(4.dp)).background(brush))
          Box(modifier = Modifier.width(48.dp).height(12.dp).clip(RoundedCornerShape(4.dp)).background(brush))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          repeat(3) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(modifier = Modifier.size(shelfCardWidth).clip(RoundedCornerShape(6.dp)).background(brush))
              Box(modifier = Modifier.width(shelfCardWidth * 0.82f).height(13.dp).clip(RoundedCornerShape(4.dp)).background(brush))
              Box(modifier = Modifier.width(shelfCardWidth * 0.56f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(brush))
            }
          }
        }
      }
    }

    Spacer(Modifier.height(16.dp))
  }
}
