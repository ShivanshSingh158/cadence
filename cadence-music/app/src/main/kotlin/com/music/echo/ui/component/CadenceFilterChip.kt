package echo.music.iad1tya.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.echo.utils.HapticType
import com.music.echo.utils.LocalHapticHelper
import echo.music.iad1tya.ui.theme.CadenceMotion
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.LocalReducedMotion
import echo.music.iad1tya.ui.theme.cadencePressScale

/**
 * Single canonical filter chip used across Home, Search, Podcasts, and Library.
 *
 * Guarantees:
 * - >= 48dp min touch target height without inflating visual pill height
 * - >= 34dp min visual pill height (grows cleanly at fontScale = 1.3f, zero clipping)
 * - Smooth 180ms color crossfade gated on LocalReducedMotion
 * - Unified labelLarge typography & theme-aware primary/onPrimary active colors
 * - Tactile press scale + HapticHelper integration honoring HapticsSettings
 */
@Composable
fun CadenceFilterChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = if (selected) MaterialTheme.colorScheme.primary else CadenceTokens.surfaceSheet,
  contentColor: Color = if (selected) MaterialTheme.colorScheme.onPrimary else CadenceTokens.textPrimary,
  border: BorderStroke? = null,
  leadingIcon: (@Composable () -> Unit)? = null,
  hapticOnTap: Boolean = true,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val hapticHelper = LocalHapticHelper.current
  val reducedMotion = LocalReducedMotion.current
  val animDuration = if (reducedMotion) 0 else 180
  val animatedContainer by
    animateColorAsState(
      targetValue = containerColor,
      animationSpec = tween(durationMillis = animDuration, easing = CadenceMotion.BalancedEase),
      label = "cadence_chip_bg",
    )
  val animatedContent by
    animateColorAsState(
      targetValue = contentColor,
      animationSpec = tween(durationMillis = animDuration, easing = CadenceMotion.BalancedEase),
      label = "cadence_chip_fg",
    )

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .heightIn(min = CadenceTokens.touchTarget)
        .cadencePressScale(interactionSource, pressedScale = 0.95f)
        .clip(CircleShape)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = {
            if (hapticOnTap) {
              hapticHelper.performHaptic(HapticType.CLICK)
            }
            onClick()
          },
        ),
  ) {
    Surface(
      color = animatedContainer,
      shape = CircleShape,
      border = border,
      modifier = Modifier.heightIn(min = 34.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
      ) {
        if (leadingIcon != null) {
          leadingIcon()
        }
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
          color = animatedContent,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
