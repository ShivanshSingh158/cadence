package echo.music.iad1tya.ui.component

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.scrollToOnHighlight

@Composable
fun Material3SettingsGroup(
  title: String? = null,
  compact: Boolean = false,
  scrollState: ScrollState? = null,
  items: List<Material3SettingsItem>,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  Column(modifier = Modifier.fillMaxWidth()) {
    title?.let {
      if (isNothing) {
        NothingSectionHeader(
          title = it,
          modifier =
            Modifier.padding(
              bottom = if (compact) 6.dp else 10.dp,
              top = if (compact) 4.dp else 8.dp,
              start = 4.dp,
              end = 4.dp,
            ),
        )
      } else {
        // Spotify-clean bold sentence-case section heading (zero uppercase tracked labels)
        val cleanTitle =
          it.trim().let { raw ->
            if (raw.length > 1 && raw == raw.uppercase()) {
              raw.lowercase().replaceFirstChar { ch -> ch.uppercase() }
            } else {
              raw
            }
          }
        Text(
          text = cleanTitle,
          style =
            MaterialTheme.typography.titleSmall.copy(
              fontSize = if (compact) 13.sp else 14.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.sp,
            ),
          color = CadenceTokens.textPrimary,
          modifier =
            Modifier.padding(
              top = if (compact) 12.dp else 18.dp,
              bottom = if (compact) 4.dp else 6.dp,
              start = 18.dp,
              end = 18.dp,
            ),
        )
      }
    }

    if (isNothing) {
      Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(tokens.cardRadius),
        colors = CardDefaults.cardColors(containerColor = tokens.surface1),
        border = BorderStroke(tokens.borderWidth, tokens.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          items.forEachIndexed { index, item ->
            Material3SettingsItemRow(item = item, compact = compact, scrollState = scrollState)
            if (index < items.lastIndex) {
              NothingDottedDivider(
                color = tokens.border,
                modifier = Modifier.padding(horizontal = if (compact) 14.dp else 20.dp),
              )
            }
          }
        }
      }
    } else {
      // Clean borderless Spotify-style list rows — zero divider lines, smooth breathing room
      Column(modifier = Modifier.fillMaxWidth()) {
        items.forEach { item ->
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .animateContentSize()
                .clip(RoundedCornerShape(CadenceTokens.radiusSm))
                .then(
                  if (item.isHighlighted) {
                    Modifier.background(CadenceTokens.accent.copy(alpha = 0.12f))
                  } else {
                    Modifier
                  },
                ),
          ) {
            Material3SettingsItemRow(item = item, compact = compact, scrollState = scrollState)
          }
        }
        Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
      }
    }
  }
}

@Composable
private fun Material3SettingsItemRow(
  item: Material3SettingsItem,
  compact: Boolean = false,
  scrollState: ScrollState? = null,
) {
  val isNothing = MaterialTheme.isNothingTheme
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(
          enabled = item.enabled && item.onClick != null,
          onClick = { item.onClick?.invoke() },
        )
        .then(
          if (scrollState != null) Modifier.scrollToOnHighlight(scrollState, item.isHighlighted)
          else Modifier,
        )
        .padding(
          horizontal = if (isNothing) (if (compact) 14.dp else 18.dp) else 2.dp,
          vertical = if (compact) 9.dp else 12.dp,
        ),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (item.customIcon != null) {
      Box(
        modifier =
          Modifier.size(if (compact) 30.dp else 36.dp)
            .clip(item.iconShape ?: RoundedCornerShape(CadenceTokens.radiusSm)),
        contentAlignment = Alignment.Center,
      ) {
        item.customIcon.invoke()
      }
      Spacer(modifier = Modifier.width(if (compact) 12.dp else 14.dp))
    } else {
      item.icon?.let { icon ->
        Box(
          modifier =
            Modifier.size(if (compact) 28.dp else 32.dp)
              .clip(item.iconShape ?: RoundedCornerShape(CadenceTokens.radiusXs)),
          contentAlignment = Alignment.Center,
        ) {
          if (item.showBadge) {
            BadgedBox(badge = { Badge(containerColor = CadenceTokens.accent) }) {
              if (item.tintIcon) {
                Icon(
                  painter = icon,
                  contentDescription = null,
                  tint =
                    if (!item.enabled) CadenceTokens.textPrimary.copy(alpha = CadenceTokens.alphaDisabled)
                    else if (item.isHighlighted) CadenceTokens.accent
                    else CadenceTokens.textSecondary,
                  modifier = Modifier.size(if (compact) 19.dp else 21.dp),
                )
              } else {
                Image(
                  painter = icon,
                  contentDescription = null,
                  modifier = Modifier.size(if (compact) 28.dp else 32.dp),
                  contentScale = ContentScale.Crop,
                )
              }
            }
          } else {
            if (item.tintIcon) {
              Icon(
                painter = icon,
                contentDescription = null,
                tint =
                  if (!item.enabled) CadenceTokens.textPrimary.copy(alpha = CadenceTokens.alphaDisabled)
                  else if (item.isHighlighted) CadenceTokens.accent
                  else CadenceTokens.textSecondary,
                modifier = Modifier.size(if (compact) 19.dp else 21.dp),
              )
            } else {
              Image(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 28.dp else 32.dp),
                contentScale = ContentScale.Crop,
              )
            }
          }
        }

        Spacer(modifier = Modifier.width(if (compact) 12.dp else 14.dp))
      }
    }

    Column(modifier = Modifier.weight(1f)) {
      ProvideTextStyle(
        MaterialTheme.typography.titleMedium.copy(
          fontSize = 16.sp,
          lineHeight = 21.sp,
          fontWeight = FontWeight.SemiBold,
          color =
            if (!item.enabled) CadenceTokens.textPrimary.copy(alpha = CadenceTokens.alphaDisabled)
            else CadenceTokens.textPrimary,
        ),
      ) {
        item.title()
      }

      item.description?.let { desc ->
        Spacer(modifier = Modifier.height(3.dp))
        ProvideTextStyle(
          MaterialTheme.typography.bodyMedium.copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color =
              if (!item.enabled) CadenceTokens.textPrimary.copy(alpha = CadenceTokens.alphaDisabled)
              else CadenceTokens.textSecondary,
          ),
        ) {
          desc()
        }
      }
    }

    item.trailingContent?.let { trailing ->
      Spacer(modifier = Modifier.width(12.dp))
      trailing()
    }
  }
}

data class Material3SettingsItem(
  val icon: Painter? = null,
  val customIcon: (@Composable () -> Unit)? = null,
  val title: @Composable () -> Unit,
  val description: (@Composable () -> Unit)? = null,
  val trailingContent: (@Composable () -> Unit)? = null,
  val showBadge: Boolean = false,
  val isHighlighted: Boolean = false,
  val tintIcon: Boolean = true,
  val iconShape: Shape? = null,
  val enabled: Boolean = true,
  val onClick: (() -> Unit)? = null,
)
