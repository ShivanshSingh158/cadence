package echo.music.iad1tya.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import echo.music.iad1tya.ui.theme.CadenceMotion
import echo.music.iad1tya.ui.theme.cadencePressScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.screens.Screens
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@Immutable private data class NavItemState(val isSelected: Boolean, val iconRes: Int)

@Stable
fun isRouteSelected(
  currentRoute: String?,
  screenRoute: String,
  navigationItems: List<Screens>,
): Boolean {
  if (currentRoute == null) return false
  if (currentRoute == screenRoute) return true
  if (screenRoute == Screens.Podcast.route) {
    if (
      currentRoute == "manage_following" ||
        currentRoute == "your_episodes" ||
        currentRoute.startsWith("podcast_channel/")
    ) {
      return true
    }
  }
  return navigationItems.any { it.route == screenRoute } && currentRoute.startsWith("$screenRoute/")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigationRail(
  navigationItems: List<Screens>,
  currentRoute: String?,
  onItemClick: (Screens, Boolean) -> Unit,
  modifier: Modifier = Modifier,
  pureBlack: Boolean = false,
  onSearchLongClick: (() -> Unit)? = null,
  onMusicRecognitionClick: (() -> Unit)? = null,
  musicRecognitionContentDescription: String = "",
  onMusicFlowClick: (() -> Unit)? = null,
  musicFlowIconRes: Int? = R.drawable.swipe_vertical,
  musicFlowContentDescription: String = "",
  onShuffleClick: (() -> Unit)? = null,
  shuffleEnabled: Boolean = false,
  shuffleIconRes: Int? = null,
  shuffleContentDescription: String = "",
  onAiHubClick: (() -> Unit)? = null,
  aiHubIconRes: Int? = null,
  aiHubContentDescription: String = "",
) {
  val containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer
  val haptics = com.music.echo.utils.LocalHapticHelper.current
  val viewConfiguration = LocalViewConfiguration.current
  var showMoreOptionsSheet by rememberSaveable { mutableStateOf(false) }
  val hasMoreOptions =
    onMusicFlowClick != null ||
      (onShuffleClick != null && shuffleIconRes != null) ||
      onAiHubClick != null ||
      onMusicRecognitionClick != null

  NavigationRail(modifier = modifier, containerColor = containerColor) {
    Spacer(modifier = Modifier.weight(1f))

    navigationItems.forEach { screen ->
      val isSelected =
        remember(currentRoute, screen.route) {
          isRouteSelected(currentRoute, screen.route, navigationItems)
        }
      val iconRes =
        remember(isSelected, screen) {
          if (isSelected) screen.iconIdActive else screen.iconIdInactive
        }

      val isSearchItem = screen == Screens.Search && onSearchLongClick != null
      val interactionSource = remember { MutableInteractionSource() }

      if (isSearchItem) {
        val currentIsSelected by rememberUpdatedState(isSelected)
        val currentOnItemClick by rememberUpdatedState(onItemClick)
        val currentOnSearchLongClick by rememberUpdatedState(onSearchLongClick)
        LaunchedEffect(interactionSource) {
          var isLongClick = false
          interactionSource.interactions.collectLatest { interaction ->
            when (interaction) {
              is PressInteraction.Press -> {
                isLongClick = false
                delay(viewConfiguration.longPressTimeoutMillis)
                isLongClick = true
                haptics.performHaptic(com.music.echo.utils.HapticType.LONG_PRESS)
                currentOnSearchLongClick?.invoke()
              }
              is PressInteraction.Release -> {
                if (!isLongClick) {
                  currentOnItemClick(screen, currentIsSelected)
                }
              }
              is PressInteraction.Cancel -> {
                isLongClick = false
              }
            }
          }
        }
      }

      NavigationRailItem(
        selected = isSelected,
        onClick = { onItemClick(screen, isSelected) },
        interactionSource = interactionSource,
        icon = {
          Icon(
            painter = painterResource(id = iconRes),
            contentDescription = stringResource(screen.titleId),
          )
        },
      )
    }

    if (hasMoreOptions) {
      NavigationRailItem(
        selected = false,
        onClick = { showMoreOptionsSheet = true },
        icon = {
          Icon(
            painter = painterResource(id = R.drawable.more_horiz),
            contentDescription = stringResource(R.string.more_label),
          )
        },
      )
    }

    Spacer(modifier = Modifier.weight(1f))
  }

  if (hasMoreOptions && showMoreOptionsSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    CadenceModalSheet(
      onDismissRequest = { showMoreOptionsSheet = false },
      sheetState = sheetState,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = stringResource(R.string.more_options),
          style =
            MaterialTheme.typography.headlineSmall.copy(
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.5.sp,
            ),
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        )

        Material3SettingsGroup(
          items =
            buildList {
              if (onMusicFlowClick != null && musicFlowIconRes != null) {
                add(
                  Material3SettingsItem(
                    title = {
                      Text(
                        if (musicFlowContentDescription.isNotEmpty()) musicFlowContentDescription
                        else stringResource(R.string.music_flow),
                      )
                    },
                    icon = painterResource(musicFlowIconRes),
                    onClick = {
                      showMoreOptionsSheet = false
                      onMusicFlowClick()
                    },
                  ),
                )
              }

              if (onAiHubClick != null && aiHubIconRes != null) {
                add(
                  Material3SettingsItem(
                    title = { Text(aiHubContentDescription) },
                    icon = painterResource(aiHubIconRes),
                    onClick = {
                      showMoreOptionsSheet = false
                      onAiHubClick()
                    },
                  ),
                )
              }

              if (onMusicRecognitionClick != null) {
                add(
                  Material3SettingsItem(
                    title = {
                      Text(
                        musicRecognitionContentDescription.ifEmpty {
                          stringResource(R.string.recognition)
                        },
                      )
                    },
                    icon = painterResource(R.drawable.mic),
                    onClick = {
                      showMoreOptionsSheet = false
                      onMusicRecognitionClick()
                    },
                  ),
                )
              }

              if (onShuffleClick != null && shuffleIconRes != null) {
                add(
                  Material3SettingsItem(
                    title = { Text(shuffleContentDescription) },
                    icon = painterResource(shuffleIconRes),
                    trailingContent = {
                      EchoSwitch(checked = shuffleEnabled, onCheckedChange = { onShuffleClick() })
                    },
                    onClick = onShuffleClick,
                  ),
                )
              }
            },
        )
      }
    }
  }
}

@Composable
fun AppNavigationBar(
  navigationItems: List<Screens>,
  currentRoute: String?,
  onItemClick: (Screens, Boolean) -> Unit,
  modifier: Modifier = Modifier,
  pureBlack: Boolean = false,
  slimNav: Boolean = false,
  glassEnabled: Boolean = false,
  onSearchLongClick: (() -> Unit)? = null,
) {
  val activeColor = MaterialTheme.colorScheme.onSurface
  val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
  val haptics = com.music.echo.utils.LocalHapticHelper.current
  val viewConfiguration = LocalViewConfiguration.current

  androidx.compose.foundation.layout.Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(echo.music.iad1tya.constants.DockedNavigationBarHeight)
        .background(
          if (glassEnabled) Color.Transparent
          else if (pureBlack) Color.Black
          else MaterialTheme.colorScheme.background,
        ),
    horizontalArrangement = Arrangement.SpaceEvenly,
    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
  ) {
    navigationItems.forEach { screen ->
      val isSelected =
        remember(currentRoute, screen.route) {
          isRouteSelected(currentRoute, screen.route, navigationItems)
        }
      val iconRes =
        remember(isSelected, screen) {
          if (isSelected) screen.iconIdActive else screen.iconIdInactive
        }

      val isSearchItem = screen == Screens.Search && onSearchLongClick != null
      val interactionSource = remember { MutableInteractionSource() }

      val itemTint by animateColorAsState(
        targetValue = if (isSelected) activeColor else inactiveColor,
        animationSpec = tween(CadenceMotion.NavTintMs),
        label = "navItemTint",
      )
      val reducedMotion = echo.music.iad1tya.ui.theme.LocalReducedMotion.current
      val iconPopScale = remember { Animatable(1f) }
      var wasSelected by remember { mutableStateOf(isSelected) }
      LaunchedEffect(isSelected, reducedMotion) {
        if (isSelected && !wasSelected && !reducedMotion) {
          iconPopScale.snapTo(1f)
          iconPopScale.animateTo(1.07f, tween(70, easing = CadenceMotion.IosPushEasing))
          iconPopScale.animateTo(1f, tween(80, easing = CadenceMotion.IosPopEasing))
        }
        wasSelected = isSelected
      }
      Column(
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        verticalArrangement = if (slimNav) Arrangement.Center else Arrangement.Top,
        modifier =
          Modifier.weight(1f)
            .fillMaxHeight()
            .then(if (!slimNav) Modifier.padding(top = 8.dp) else Modifier)
            .cadencePressScale(interactionSource, pressedScale = 0.92f)
            .combinedClickable(
              interactionSource = interactionSource,
              indication = null,
              onClick = {
                haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
                onItemClick(screen, isSelected)
              },
              onLongClick =
                if (isSearchItem) {
                  {
                    haptics.performHaptic(com.music.echo.utils.HapticType.LONG_PRESS)
                    onSearchLongClick?.invoke()
                  }
                } else null,
            ),
      ) {
        Icon(
          painter = painterResource(id = iconRes),
          contentDescription = stringResource(screen.titleId),
          tint = itemTint,
          modifier =
            Modifier.size(26.dp).graphicsLayer {
              val s = iconPopScale.value
              scaleX = s
              scaleY = s
            },
        )
        if (!slimNav) {
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = stringResource(screen.titleId),
            color = itemTint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
