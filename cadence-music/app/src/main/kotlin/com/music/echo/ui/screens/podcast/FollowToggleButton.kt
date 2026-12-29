package echo.music.iad1tya.ui.screens.podcast

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import echo.music.iad1tya.podcast.PodcastFollowRepository
import echo.music.iad1tya.podcast.ShowChannelLinkStore
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.cadencePressScale

/**
 * Shared reactive Follow / Following pill bound directly to [PodcastFollowRepository.followedKeys]
 * and [ShowChannelLinkStore.showToChannel] so every surface flips identically in `< 16 ms`.
 */
@Composable
fun FollowToggleButton(
  targetId: String?,
  linkedChannelId: String? = null,
  onToggle: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val haptic = LocalHapticFeedback.current
  val followedKeys by PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
  val links by ShowChannelLinkStore.showToChannel.collectAsStateWithLifecycle()
  val isFollowing =
    remember(followedKeys, links, targetId, linkedChannelId) {
      PodcastFollowRepository.isFollowedIn(
        followedSnapshot = followedKeys,
        linksSnapshot = links,
        targetId = targetId,
        linkedChannelId = linkedChannelId,
      )
    }
  val interaction = remember(targetId) { MutableInteractionSource() }

  Surface(
    shape = RoundedCornerShape(999.dp),
    color = if (isFollowing) CadenceTokens.positive.copy(alpha = 0.16f) else Color.Transparent,
    border =
      BorderStroke(
        width = 1.dp,
        color = if (isFollowing) CadenceTokens.positive else Color.White.copy(alpha = 0.45f),
      ),
    modifier =
      modifier
        .height(36.dp)
        .cadencePressScale(interaction, pressedScale = 0.94f)
        .clickable(
          enabled = enabled && !targetId.isNullOrBlank(),
          interactionSource = interaction,
          indication = null,
        ) {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onToggle(!isFollowing)
        },
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 16.dp),
    ) {
      if (isFollowing) {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = null,
          tint = CadenceTokens.positive,
          modifier = Modifier.size(16.dp),
        )
      }
      Text(
        text = if (isFollowing) "Following" else "Follow",
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (isFollowing) CadenceTokens.positive else Color.White,
        maxLines = 1,
      )
    }
  }
}
