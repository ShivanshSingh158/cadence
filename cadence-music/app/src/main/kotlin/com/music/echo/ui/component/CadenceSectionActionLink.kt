package echo.music.iad1tya.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.CadenceTokens

/**
 * Unified section header action link (e.g. "Show all") across Home, Search, Podcasts, and Artist.
 * Always follows [CadenceTokens.textPrimary] so dark, light, AMOLED, and Nothing themes stay crisp.
 * Guarantees a >= 48×48dp tap target without shifting visual baseline alignment.
 */
@Composable
fun CadenceSectionActionLink(
  modifier: Modifier = Modifier,
  label: String = stringResource(R.string.show_all),
  onClick: (() -> Unit)? = null,
) {
  Box(
    contentAlignment = Alignment.CenterEnd,
    modifier =
      modifier.then(
        if (onClick != null) {
          Modifier.heightIn(min = CadenceTokens.touchTarget)
            .widthIn(min = CadenceTokens.touchTarget)
            .clip(RoundedCornerShape(CadenceTokens.radiusSm))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
        } else {
          Modifier
        },
      ),
  ) {
    Text(
      text = label,
      color = CadenceTokens.textPrimary,
      fontSize = 12.5.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
    )
  }
}
