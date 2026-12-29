/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
@file:OptIn(ExperimentalSharedTransitionApi::class)

package echo.music.iad1tya.ui.component

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.ui.component.floatingtabbar.FloatingTabBar
import echo.music.iad1tya.ui.component.floatingtabbar.FloatingTabBarDefaults
import echo.music.iad1tya.ui.component.floatingtabbar.FloatingTabBarScrollConnection
import echo.music.iad1tya.ui.component.floatingtabbar.LocalFloatingTabSelectedKey
import echo.music.iad1tya.ui.player.FloatingMiniPlayer
import echo.music.iad1tya.ui.screens.Screens
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing

/**
 * The iOS 26 style floating navigation bar, an alternative to [AppNavigationBar].
 *
 * Collapses to an inline pill while scrolling down (driven by [scrollConnection]) and expands back
 * on scroll up. The search destination is rendered as the standalone circular tab. When the liquid
 * glass effect is enabled for the navigation bar, the tab
 *
 * When [showPlayerAccessory] is true the now playing controls dock into the bar as an accessory (a
 * pill above the tabs when expanded, inline between the tab pill and the search tab when collapsed)
 * and [onAccessoryClick] opens the full player.
 */
@Composable
fun AppFloatingNavBar(
  navigationItems: List<Screens>,
  currentRoute: String?,
  onItemClick: (Screens, Boolean) -> Unit,
  scrollConnection: FloatingTabBarScrollConnection,
  modifier: Modifier = Modifier,
  pureBlack: Boolean = false,
  showPlayerAccessory: Boolean = false,
  onAccessoryClick: () -> Unit = {},
  onMusicRecognitionClick: (() -> Unit)? = null,
  musicRecognitionContentDescription: String = "",
  onSearchLongClick: (() -> Unit)? = null,
) {

  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val glassConfig = LocalGlassEffectConfig.current
  val useGlass = !isNothing && glassConfig.isEnabledFor(GlassComponent.NAV_BAR)

  val backgroundColor =
    when {
      isNothing -> tokens.surface1
      useGlass -> Color.Transparent
      pureBlack -> Color.Black
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

  val adaptiveTextColor =
    if (glassConfig.textColor.isSpecified) {
      glassConfig.textColor
    } else if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
      Color.Black
    } else {
      Color.White
    }

  val selectedContentColor =
    when {
      isNothing -> tokens.textPrimary
      useGlass -> adaptiveTextColor
      pureBlack -> Color.White
      else -> MaterialTheme.colorScheme.primary
    }

  val unselectedContentColor =
    when {
      isNothing -> tokens.textSecondary
      useGlass -> adaptiveTextColor.copy(alpha = 0.65f)
      pureBlack -> Color.White.copy(alpha = 0.65f)
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

  val tabBarContentModifier =
    when {
      isNothing -> Modifier.border(1.dp, tokens.border, RoundedCornerShape(percent = 50))
      useGlass ->
        Modifier.liquidGlass(
            config = glassConfig,
            shape = RoundedCornerShape(percent = 50),
          )
          .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(percent = 50))
      else -> Modifier.border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(percent = 50))
    }

  val selectedTabKey =
    navigationItems
      .firstOrNull { screen -> isRouteSelected(currentRoute, screen.route, navigationItems) }
      ?.route
  val latestSelectedTabKey by rememberUpdatedState(selectedTabKey)

  val searchScreen = navigationItems.firstOrNull { it == Screens.Search }
  val tabScreens = remember(navigationItems) { navigationItems.filter { it != Screens.Search } }

  val accessoryContentColor =
    when {
      isNothing -> tokens.textPrimary
      useGlass -> adaptiveTextColor
      pureBlack -> Color.White
      else -> MaterialTheme.colorScheme.onSurface
    }
  val inlineAccessory:
    (@Composable
    SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit)? =
    if (showPlayerAccessory) {
      { accessoryModifier, _ ->
        FloatingMiniPlayer(
          isInline = true,
          contentColor = accessoryContentColor,
          onClick = onAccessoryClick,
          modifier = accessoryModifier.then(tabBarContentModifier),
        )
      }
    } else {
      null
    }
  val expandedAccessory:
    (@Composable
    SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit)? =
    if (showPlayerAccessory) {
      { accessoryModifier, _ ->
        FloatingMiniPlayer(
          isInline = false,
          contentColor = accessoryContentColor,
          onClick = onAccessoryClick,
          modifier = accessoryModifier.fillMaxWidth().then(tabBarContentModifier),
        )
      }
    } else {
      null
    }

  val hasGlassShadow =
    useGlass &&
      isGlassSupported() &&
      echo.music.iad1tya.ui.theme.LocalMotionBudget.current.allowLiveBlur

  FloatingTabBar(
    selectedTabKey = selectedTabKey,
    scrollConnection = scrollConnection,
    modifier = modifier,
    tabBarContentModifier = tabBarContentModifier,
    inlineAccessory = inlineAccessory,
    expandedAccessory = expandedAccessory,
    colors =
      FloatingTabBarDefaults.colors(
        backgroundColor = backgroundColor,
        accessoryBackgroundColor =
          if (isNothing) {
            if (tokens.isDark) tokens.canvas else tokens.surface1
          } else {
            backgroundColor
          },
      ),
    elevations =
      if (isNothing || hasGlassShadow) FloatingTabBarDefaults.elevations(0.dp, 0.dp)
      else FloatingTabBarDefaults.elevations(),
    // selectedTabKey is intentionally excluded so tab definitions stay stable across taps
    // and only colors/indicator animate via LocalFloatingTabSelectedKey.
    contentKey =
      listOf(
        navigationItems,
        selectedContentColor,
        unselectedContentColor,
        onMusicRecognitionClick,
        musicRecognitionContentDescription,
        isNothing,
      ),
  ) {
    tabScreens.forEach { screen ->
      if (screen == Screens.Library && onMusicRecognitionClick != null) {
        tab(
          key = "music_recognition",
          title = {
            Text(
              text = musicRecognitionContentDescription,
              color = unselectedContentColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          icon = {
            Icon(
              painter = painterResource(echo.music.iad1tya.R.drawable.mic),
              contentDescription = musicRecognitionContentDescription,
              tint = unselectedContentColor,
            )
          },
          onClick = onMusicRecognitionClick,
        )
      }

      tab(
        key = screen.route,
        title = {
          val activeKey = LocalFloatingTabSelectedKey.current
          val isSelected = screen.route == activeKey
          val textColor by
            animateColorAsState(
              targetValue = if (isSelected) selectedContentColor else unselectedContentColor,
              animationSpec = tween(150),
              label = "nav_title_color",
            )
          Text(
            text =
              if (isNothing) stringResource(screen.titleId).uppercase()
              else stringResource(screen.titleId),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        icon = {
          val activeKey = LocalFloatingTabSelectedKey.current
          val isSelected = screen.route == activeKey
          val iconColor by
            animateColorAsState(
              targetValue = if (isSelected) selectedContentColor else unselectedContentColor,
              animationSpec = tween(150),
              label = "nav_icon_color",
            )
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Icon(
              painter =
                painterResource(if (isSelected) screen.iconIdActive else screen.iconIdInactive),
              contentDescription = stringResource(screen.titleId),
              tint = iconColor,
              modifier = Modifier.size(22.dp),
            )
            if (isNothing && isSelected) {
              Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(NothingRed))
            }
          }
        },
        onClick = { onItemClick(screen, screen.route == latestSelectedTabKey) },
      )
    }

    searchScreen?.let { screen ->
      standaloneTab(
        key = screen.route,
        icon = {
          val activeKey = LocalFloatingTabSelectedKey.current
          val isSelected = screen.route == activeKey
          val iconColor by
            animateColorAsState(
              targetValue = if (isSelected) selectedContentColor else unselectedContentColor,
              animationSpec = tween(150),
              label = "nav_search_color",
            )
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Icon(
              painter =
                painterResource(if (isSelected) screen.iconIdActive else screen.iconIdInactive),
              contentDescription = stringResource(screen.titleId),
              tint = iconColor,
              modifier = Modifier.size(22.dp),
            )
            if (isNothing && isSelected) {
              Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(NothingRed))
            }
          }
        },
        onClick = { onItemClick(screen, screen.route == latestSelectedTabKey) },
        onLongClick = onSearchLongClick,
      )
    }
  }
}
