package echo.music.iad1tya.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardColors
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.theme.CadenceTokens

@Composable
fun Material3MenuGroup(items: List<Material3MenuItemData>, modifier: Modifier = Modifier) {
  if (items.isEmpty()) return
  Column(modifier = modifier.fillMaxWidth()) {
    items.forEach { item ->
      val rowModifier =
        Modifier.fillMaxWidth().let { mod ->
          if (item.onClick != null) mod.clickable(onClick = item.onClick) else mod
        }
      Surface(
        modifier = rowModifier,
        color = item.cardColors?.containerColor ?: Color.Transparent,
        shape = RoundedCornerShape(10.dp),
      ) {
        if (item.customComposable != null) {
          item.customComposable.invoke()
        } else {
          Material3MenuItemRow(item = item)
        }
      }
    }
  }
}

@Composable
private fun Material3MenuItemRow(item: Material3MenuItemData) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    item.icon?.let { icon ->
      androidx.compose.foundation.layout.Box(
        modifier = Modifier.width(22.dp).height(22.dp),
        contentAlignment = Alignment.Center,
      ) {
        CompositionLocalProvider(LocalContentColor provides CadenceTokens.textPrimary.copy(alpha = 0.88f)) {
          icon()
        }
      }
      Spacer(modifier = Modifier.width(14.dp))
    }

    ProvideTextStyle(
      MaterialTheme.typography.bodyLarge.copy(
        fontSize = 15.5.sp,
        fontWeight = FontWeight.Normal,
        color = CadenceTokens.textPrimary.copy(alpha = 0.94f),
      ),
    ) {
      androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
        item.title?.invoke()
      }
    }

    item.trailingContent?.let { trailing ->
      Spacer(modifier = Modifier.width(12.dp))
      trailing()
    }
  }
}

data class Material3MenuItemData(
  val icon: (@Composable () -> Unit)? = null,
  val title: (@Composable () -> Unit)? = null,
  val description: (@Composable () -> Unit)? = null,
  val onClick: (() -> Unit)? = null,
  val cardColors: CardColors? = null,
  val trailingContent: (@Composable () -> Unit)? = null,
  val customComposable: (@Composable () -> Unit)? = null,
)
