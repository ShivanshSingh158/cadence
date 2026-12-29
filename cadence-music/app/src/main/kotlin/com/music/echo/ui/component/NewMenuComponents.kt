package echo.music.iad1tya.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing

@Composable
fun NewActionButton(
  icon: @Composable () -> Unit,
  text: String,
  onClick: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  backgroundColor: Color = MaterialTheme.colorScheme.surfaceVariant,
  contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val resolvedBg = if (isNothing) tokens.surface2 else backgroundColor
  val resolvedContent = if (isNothing) tokens.textPrimary else contentColor

  val animatedBackground by
    animateColorAsState(
      targetValue = if (enabled) resolvedBg else resolvedBg.copy(alpha = 0.5f),
      animationSpec = tween(200),
      label = "background",
    )

  val animatedContent by
    animateColorAsState(
      targetValue = if (enabled) resolvedContent else resolvedContent.copy(alpha = 0.5f),
      animationSpec = tween(200),
      label = "content",
    )

  var performAction by remember { mutableStateOf(false) }

  if (performAction) {
    onClick()
    LaunchedEffect(Unit) { performAction = false }
  }

  Card(
    modifier = modifier.clickable(enabled = enabled) { performAction = true },
    colors = CardDefaults.cardColors(containerColor = animatedBackground),
    shape = RoundedCornerShape(if (isNothing) 20.dp else 16.dp),
    border = if (isNothing) BorderStroke(1.dp, tokens.border) else null,
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) { icon() }

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = animatedContent,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.basicMarquee(),
      )
    }
  }
}

@Composable
fun NewMenuItem(
  headlineContent: @Composable () -> Unit,
  leadingContent: @Composable (() -> Unit)? = null,
  trailingContent: @Composable (() -> Unit)? = null,
  supportingContent: @Composable (() -> Unit)? = null,
  onClick: (() -> Unit)? = null,
  enabled: Boolean = true,
  modifier: Modifier = Modifier,
) {
  androidx.compose.material3.ListItem(
    headlineContent = headlineContent,
    leadingContent = leadingContent,
    trailingContent = trailingContent,
    supportingContent = supportingContent,
    modifier =
      modifier.fillMaxWidth().clickable(enabled = enabled) { onClick?.invoke() },
    tonalElevation = 0.dp,
  )
}

@Composable
fun NewMenuSectionHeader(text: String, modifier: Modifier = Modifier) {
  if (MaterialTheme.isNothingTheme) {
    NothingSectionHeader(
      title = text,
      modifier = modifier.padding(horizontal = 20.dp, vertical = 12.dp),
    )
  } else {
    Text(
      text = text,
      style =
        MaterialTheme.typography.titleMedium.copy(
          fontWeight = FontWeight.SemiBold,
          fontSize = 16.sp,
        ),
      color = MaterialTheme.colorScheme.primary,
      modifier = modifier.padding(horizontal = 20.dp, vertical = 12.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NewActionGrid(actions: List<NewAction>, modifier: Modifier = Modifier, columns: Int = 4) {
  if (actions.isEmpty()) return
  // Spotify-exact unified bottom-sheet rhythm: render every quick action as a clean,
  // left-aligned single-line row (zero centered tile grid, zero awkward side gaps).
  Column(modifier = modifier.fillMaxWidth()) {
    actions.forEach { action ->
      var performAction by remember { mutableStateOf(false) }

      if (performAction) {
        action.onClick()
        LaunchedEffect(Unit) { performAction = false }
      }

      val contentCol =
        if (action.contentColor != Color.Unspecified) action.contentColor
        else echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary
      val alpha = if (action.enabled) 0.94f else 0.42f

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .clickable(enabled = action.enabled) { performAction = true }
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .semantics { role = Role.Button },
      ) {
        Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
          androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides contentCol.copy(alpha = alpha),
          ) {
            action.icon()
          }
        }
        Spacer(Modifier.width(18.dp))
        Text(
          text = action.text,
          color = contentCol.copy(alpha = alpha),
          fontSize = 15.5.sp,
          fontWeight = FontWeight.Normal,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

data class NewAction(
  val icon: @Composable () -> Unit,
  val text: String,
  val onClick: @Composable () -> Unit,
  val enabled: Boolean = true,
  val backgroundColor: Color = Color.Unspecified,
  val contentColor: Color = Color.Unspecified,
)

@Composable
fun NewMenuContent(
  headerContent: @Composable (() -> Unit)? = null,
  actionGrid: @Composable (() -> Unit)? = null,
  menuItems: @Composable (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    headerContent?.invoke()

    if (headerContent != null && (actionGrid != null || menuItems != null)) {
      HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        thickness = 0.5.dp,
        color = Color.White.copy(alpha = 0.08f),
      )
    }

    actionGrid?.invoke()

    menuItems?.invoke()
  }
}

@Composable
fun NewIconButton(
  icon: @Composable () -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  backgroundColor: Color = MaterialTheme.colorScheme.surfaceVariant,
  contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
  val animatedBackground by
    animateColorAsState(
      targetValue = if (enabled) backgroundColor else backgroundColor.copy(alpha = 0.5f),
      animationSpec = tween(200),
      label = "background",
    )

  val animatedContent by
    animateColorAsState(
      targetValue = if (enabled) contentColor else contentColor.copy(alpha = 0.5f),
      animationSpec = tween(200),
      label = "content",
    )

  Card(
    modifier = modifier.clickable(enabled = enabled) { onClick() },
    colors = CardDefaults.cardColors(containerColor = animatedBackground),
    shape = CircleShape,
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
  ) {
    Box(modifier = Modifier.size(48.dp).padding(12.dp), contentAlignment = Alignment.Center) {
      icon()
    }
  }
}

@Composable
fun NewMenuContainer(content: @Composable () -> Unit, modifier: Modifier = Modifier) {
  Column(modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(bottom = 20.dp)) {
    content()
  }
}
