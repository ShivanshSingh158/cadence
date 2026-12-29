package echo.music.iad1tya.ui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.music.echo.utils.HapticType
import com.music.echo.utils.LocalHapticHelper
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.LocalIsNothingTheme
import echo.music.iad1tya.ui.theme.LocalNothingTokens
import echo.music.iad1tya.ui.theme.cadencePressScale
import kotlinx.coroutines.delay

/**
 * Single unified Settings design system matching Home's exact visual DNA:
 * - Backed strictly by [CadenceTokens] (OLED Pure Black / Dark / Light / Nothing / Monochrome)
 * - Pinned 58dp header with GPU-only scroll-phase scrim fade (matches HomeStickyHeader)
 * - Unified LazyColumn + LocalPlayerAwareWindowInsets bottom clearance
 * - Clean grouped surfaceCard containers (radiusLg = 12dp) with inset hairline dividers
 * - Zero hardcoded white/dark hex literals
 */
@Composable
fun CadenceSettingsScaffold(
  title: String,
  navController: NavController,
  onSearchClick: (() -> Unit)? = null,
  onBackClick: (() -> Unit)? = null,
  listState: LazyListState = rememberLazyListState(),
  content: LazyListScope.() -> Unit,
) {
  val layout = LocalCadenceWindowLayout.current
  val bg = if (LocalIsNothingTheme.current) LocalNothingTokens.current.canvas else CadenceTokens.canvas
  val scrimBrush =
    remember(bg) {
      Brush.verticalGradient(
        0.0f to bg,
        0.80f to bg.copy(alpha = 0.96f),
        1.0f to Color.Transparent,
      )
    }
  val scrimAlpha by remember {
    derivedStateOf {
      if (listState.firstVisibleItemIndex > 0) 1f
      else (listState.firstVisibleItemScrollOffset / 48f).coerceIn(0f, 1f)
    }
  }
  val headerHeight = CadenceTokens.appBarHeight
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val bottomInset =
    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(bg)
        .windowInsetsPadding(
          WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal),
        ),
  ) {
    LazyColumn(
      state = listState,
      horizontalAlignment = Alignment.CenterHorizontally,
      contentPadding =
        PaddingValues(
          top = statusTop + headerHeight + CadenceTokens.spaceSm,
          bottom = bottomInset + CadenceTokens.spaceXl,
          start = CadenceTokens.screenPadH,
          end = CadenceTokens.screenPadH,
        ),
      verticalArrangement = Arrangement.spacedBy(CadenceTokens.spaceMd),
      modifier =
        Modifier.fillMaxSize()
          .let { m ->
            if (layout.isCompactPhone) m
            else m.widthIn(max = CadenceTokens.readingMaxWidth).align(Alignment.TopCenter)
          },
      content = content,
    )

    Box(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
      Box(
        modifier =
          Modifier.matchParentSize()
            .graphicsLayer { alpha = scrimAlpha }
            .background(scrimBrush),
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .statusBarsPadding()
            .height(headerHeight)
            .padding(horizontal = CadenceTokens.spaceXs),
      ) {
        IconButton(
          onClick = { onBackClick?.invoke() ?: navController.navigateUp() },
          modifier = Modifier.size(CadenceTokens.touchTarget),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = CadenceTokens.textPrimary,
          )
        }
        Text(
          text = title,
          color = CadenceTokens.textPrimary,
          style =
            MaterialTheme.typography.titleLarge.copy(
              fontSize = 20.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = (-0.2).sp,
            ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(horizontal = CadenceTokens.spaceSm),
        )
        if (onSearchClick != null) {
          IconButton(
            onClick = onSearchClick,
            modifier = Modifier.size(CadenceTokens.touchTarget),
          ) {
            Icon(
              imageVector = Icons.Outlined.Search,
              contentDescription = "Search settings",
              tint = CadenceTokens.textPrimary,
            )
          }
        }
      }
    }
  }
}

/**
 * Convenience scroll-to-highlight pulse helper for Settings search jumps.
 */
@Composable
fun rememberSettingsHighlightPulse(
  highlightKey: String?,
  listState: LazyListState,
  keyToItemIndex: Map<String, Int>,
): String? {
  var activeKey by remember(highlightKey) { mutableStateOf(highlightKey?.takeIf { it.isNotBlank() }) }
  LaunchedEffect(highlightKey) {
    val key = highlightKey?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
    val idx =
      keyToItemIndex.entries.firstOrNull { (k, _) ->
        k.equals(key, ignoreCase = true) || k.contains(key, ignoreCase = true)
      }?.value
    if (idx != null) {
      runCatching { listState.animateScrollToItem(idx) }
    }
    activeKey = key
    delay(1800L)
    activeKey = null
  }
  return activeKey
}

@Composable
fun SettingsGroupCard(
  modifier: Modifier = Modifier,
  title: String? = null,
  footer: String? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val cardColor =
    if (LocalIsNothingTheme.current) LocalNothingTokens.current.surface1
    else CadenceTokens.surfaceCard
  Column(modifier = modifier.fillMaxWidth()) {
    if (!title.isNullOrBlank()) {
      Text(
        text = title,
        color = CadenceTokens.textSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 6.dp, bottom = 6.dp, top = 4.dp),
      )
    }
    Surface(
      color = cardColor,
      shape = RoundedCornerShape(CadenceTokens.radiusLg),
      tonalElevation = 0.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
    if (!footer.isNullOrBlank()) {
      Text(
        text = footer,
        color = CadenceTokens.textSecondary,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp),
      )
    }
  }
}

@Composable
fun SettingsGroupDivider(insetStartDp: Int = 16) {
  val divColor =
    if (LocalIsNothingTheme.current) LocalNothingTokens.current.border
    else CadenceTokens.hairline
  HorizontalDivider(
    color = divColor,
    thickness = 0.75.dp,
    modifier = Modifier.fillMaxWidth().padding(start = insetStartDp.dp),
  )
}

@Composable
fun SettingsInfoBanner(
  text: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = CadenceTokens.surfaceCard,
    shape = RoundedCornerShape(CadenceTokens.radiusLg),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.Top,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.Info,
        contentDescription = null,
        tint = CadenceTokens.textSecondary,
        modifier = Modifier.padding(top = 1.dp).size(17.dp),
      )
      Spacer(Modifier.width(10.dp))
      Text(
        text = text,
        color = CadenceTokens.textSecondary,
        fontSize = 13.sp,
        lineHeight = 18.sp,
      )
    }
  }
}

@Composable
fun CadenceSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  enabled: Boolean = true,
) {
  val haptic = LocalHapticHelper.current
  val onTrack = CadenceTokens.positive
  val offTrack = CadenceTokens.surfaceElevated
  val onThumb = CadenceTokens.onAccent
  val offThumb = CadenceTokens.textSecondary
  val trackColor by
    animateColorAsState(
      targetValue = if (checked) onTrack else offTrack,
      animationSpec = tween(160),
      label = "cadenceSwitchTrack",
    )
  val thumbOffsetState =
    animateDpAsState(
      targetValue = if (checked) 23.dp else 3.dp,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
      label = "cadenceSwitchThumb",
    )

  Box(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .width(50.dp)
        .height(28.dp)
        .alpha(if (enabled) 1f else CadenceTokens.alphaDisabled)
        .clip(CircleShape)
        .background(trackColor)
        .border(
          width = if (checked) 0.dp else 1.dp,
          color = if (checked) Color.Transparent else CadenceTokens.borderStrong,
          shape = CircleShape,
        )
        .clickable(
          enabled = enabled,
          role = Role.Switch,
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
        ) {
          haptic.performHaptic(HapticType.CLICK)
          onCheckedChange(!checked)
        }
        .semantics { stateDescription = if (checked) "On" else "Off" },
    contentAlignment = Alignment.CenterStart,
  ) {
    Box(
      modifier =
        Modifier.offset { IntOffset(thumbOffsetState.value.roundToPx(), 0) }
          .size(22.dp)
          .clip(CircleShape)
          .background(if (checked) onThumb else offThumb),
    )
  }
}

@Composable
fun SettingsNavRow(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  icon: ImageVector? = null,
  isHighlighted: Boolean = false,
  enabled: Boolean = true,
  showChevron: Boolean = true,
  trailingContent: (@Composable () -> Unit)? = null,
) {
  val interaction = remember { MutableInteractionSource() }
  val haptic = LocalHapticHelper.current
  val bg by
    animateColorAsState(
      targetValue = if (isHighlighted) CadenceTokens.accent.copy(alpha = 0.14f) else Color.Transparent,
      animationSpec = tween(220),
      label = "settingsNavRowBg",
    )
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = CadenceTokens.listItemHeight)
        .background(bg)
        .alpha(if (enabled) 1f else CadenceTokens.alphaDisabled)
        .cadencePressScale(interaction, pressedScale = 0.985f)
        .clickable(
          enabled = enabled,
          interactionSource = interaction,
          indication = null,
        ) {
          haptic.performHaptic(HapticType.CLICK)
          onClick()
        }
        .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = CadenceTokens.textPrimary,
        modifier = Modifier.size(CadenceTokens.iconMd),
      )
      Spacer(Modifier.width(14.dp))
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        color = CadenceTokens.textPrimary,
        fontSize = 15.5.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Spacer(Modifier.height(2.dp))
        Text(
          text = subtitle,
          color = CadenceTokens.textSecondary,
          fontSize = 13.sp,
          lineHeight = 17.sp,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (trailingContent != null) {
      Spacer(Modifier.width(10.dp))
      trailingContent()
    } else if (showChevron) {
      Spacer(Modifier.width(6.dp))
      Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = null,
        tint = CadenceTokens.textTertiary,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
fun SettingsDestructiveRow(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  icon: ImageVector? = null,
  enabled: Boolean = true,
) {
  val interaction = remember { MutableInteractionSource() }
  val haptic = LocalHapticHelper.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = CadenceTokens.listItemHeight)
        .alpha(if (enabled) 1f else CadenceTokens.alphaDisabled)
        .cadencePressScale(interaction, pressedScale = 0.985f)
        .clickable(
          enabled = enabled,
          interactionSource = interaction,
          indication = null,
        ) {
          haptic.performHaptic(HapticType.CLICK)
          onClick()
        }
        .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = CadenceTokens.negative,
        modifier = Modifier.size(CadenceTokens.iconMd),
      )
      Spacer(Modifier.width(14.dp))
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        color = CadenceTokens.negative,
        fontSize = 15.5.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Spacer(Modifier.height(2.dp))
        Text(
          text = subtitle,
          color = CadenceTokens.textSecondary,
          fontSize = 13.sp,
          lineHeight = 17.sp,
        )
      }
    }
  }
}

@Composable
fun SettingsSwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  description: String? = null,
  isHighlighted: Boolean = false,
  enabled: Boolean = true,
) {
  val bg by
    animateColorAsState(
      targetValue = if (isHighlighted) CadenceTokens.accent.copy(alpha = 0.14f) else Color.Transparent,
      animationSpec = tween(220),
      label = "settingsSwitchRowBg",
    )
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = CadenceTokens.listItemHeight)
        .background(bg)
        .alpha(if (enabled) 1f else CadenceTokens.alphaDisabled)
        .clickable(enabled = enabled) { onCheckedChange(!checked) }
        .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        color = CadenceTokens.textPrimary,
        fontSize = 15.5.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (!description.isNullOrBlank()) {
        Spacer(Modifier.height(2.dp))
        Text(
          text = description,
          color = CadenceTokens.textSecondary,
          fontSize = 13.sp,
          lineHeight = 17.sp,
        )
      }
    }
    Spacer(Modifier.width(12.dp))
    CadenceSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
  }
}

@Composable
fun SettingsRadioRow(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  description: String? = null,
  enabled: Boolean = true,
) {
  val haptic = LocalHapticHelper.current
  val ringColor by
    animateColorAsState(
      targetValue = if (selected) CadenceTokens.positive else CadenceTokens.textTertiary,
      animationSpec = tween(140),
      label = "cadenceRadioRing",
    )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = CadenceTokens.listItemHeight)
        .alpha(if (enabled) 1f else CadenceTokens.alphaDisabled)
        .clickable(enabled = enabled) {
          haptic.performHaptic(HapticType.CLICK)
          onClick()
        }
        .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        color = CadenceTokens.textPrimary,
        fontSize = 15.5.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
      )
      if (!description.isNullOrBlank()) {
        Spacer(Modifier.height(2.dp))
        Text(
          text = description,
          color = CadenceTokens.textSecondary,
          fontSize = 12.5.sp,
          lineHeight = 17.sp,
        )
      }
    }
    Spacer(Modifier.width(12.dp))
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(22.dp)
          .border(width = if (selected) 5.5.dp else 1.8.dp, color = ringColor, shape = CircleShape),
    ) {
      if (selected) {
        Box(
          modifier =
            Modifier.size(7.dp)
              .clip(CircleShape)
              .background(CadenceTokens.surfaceCard),
        )
      }
    }
  }
}

/**
 * Disk-safe slider row: updates [draft] live while dragging and commits via [onValueChangeFinished]
 * so DataStore is never hammered during continuous scrub gestures.
 */
@Composable
fun SettingsSliderRow(
  title: String,
  value: Float,
  onValueChangeFinished: (Float) -> Unit,
  valueRange: ClosedFloatingPointRange<Float>,
  leftLabel: String,
  rightLabel: String,
  modifier: Modifier = Modifier,
  description: String? = null,
  steps: Int = 0,
  valueBadgeProvider: (Float) -> String = { "" },
) {
  val haptic = LocalHapticHelper.current
  var draft by remember(value) { mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive)) }
  val badge = valueBadgeProvider(draft)
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      Text(
        text = title,
        color = CadenceTokens.textPrimary,
        fontSize = 15.5.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.weight(1f),
      )
      if (badge.isNotBlank()) {
        Text(
          text = badge,
          color = CadenceTokens.positive,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        )
      }
    }
    if (!description.isNullOrBlank()) {
      Spacer(Modifier.height(2.dp))
      Text(
        text = description,
        color = CadenceTokens.textSecondary,
        fontSize = 13.sp,
        lineHeight = 17.sp,
      )
    }
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      Text(text = leftLabel, color = CadenceTokens.textSecondary, fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp))
      Slider(
        value = draft,
        onValueChange = { next ->
          if (kotlin.math.abs(next - draft) > (valueRange.endInclusive - valueRange.start) * 0.04f) {
            haptic.performHaptic(HapticType.SLIDER_TICK)
          }
          draft = next
        },
        onValueChangeFinished = { onValueChangeFinished(draft) },
        valueRange = valueRange,
        steps = steps,
        colors =
          SliderDefaults.colors(
            thumbColor = CadenceTokens.textPrimary,
            activeTrackColor = CadenceTokens.positive,
            inactiveTrackColor = CadenceTokens.surfaceElevated,
          ),
        modifier = Modifier.weight(1f),
      )
      Text(text = rightLabel, color = CadenceTokens.textSecondary, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
    }
  }
}

@Composable
fun SettingsQuickTile(
  icon: ImageVector,
  title: String,
  status: String,
  isActive: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interaction = remember { MutableInteractionSource() }
  val haptic = LocalHapticHelper.current
  val fg = if (isActive) CadenceTokens.positive else CadenceTokens.textPrimary
  Surface(
    color = if (isActive) CadenceTokens.accentContainer else CadenceTokens.surfaceCard,
    shape = RoundedCornerShape(CadenceTokens.radiusLg),
    modifier =
      modifier
        .heightIn(min = 90.dp)
        .cadencePressScale(interaction, pressedScale = 0.96f)
        .clip(RoundedCornerShape(CadenceTokens.radiusLg))
        .clickable(interactionSource = interaction, indication = null) {
          haptic.performHaptic(HapticType.CLICK)
          onClick()
        },
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
    ) {
      Icon(imageVector = icon, contentDescription = title, tint = fg, modifier = Modifier.size(22.dp))
      Text(
        text = title,
        color = fg,
        style =
          MaterialTheme.typography.labelMedium.copy(
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
          ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
      Text(
        text = status,
        color = if (isActive) fg else CadenceTokens.textSecondary,
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
          ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
fun SettingsPillButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = CadenceTokens.surfaceElevated,
  contentColor: Color = CadenceTokens.textPrimary,
) {
  val interaction = remember { MutableInteractionSource() }
  val haptic = LocalHapticHelper.current
  Surface(
    color = containerColor,
    shape = CircleShape,
    modifier =
      modifier
        .height(48.dp)
        .cadencePressScale(interaction, pressedScale = 0.96f)
        .clip(CircleShape)
        .clickable(interactionSource = interaction, indication = null) {
          haptic.performHaptic(HapticType.CLICK)
          onClick()
        },
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 32.dp)) {
      Text(
        text = text,
        color = contentColor,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.labelLarge,
      )
    }
  }
}
