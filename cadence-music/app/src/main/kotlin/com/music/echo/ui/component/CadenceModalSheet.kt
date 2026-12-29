package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import kotlin.math.abs
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Unified modal sheet, dialog, and dropdown menu styling tokens across Cadence Music.
 */
object CadenceSheetDefaults {
  val SheetShape: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
  val DialogShape: Shape = RoundedCornerShape(24.dp)
  val MenuShape: Shape = RoundedCornerShape(14.dp)
  val ScrimColor: Color = CadenceTokens.scrimStrong
  val DragHandleWidth: Dp = 36.dp
  val DragHandleActiveWidth: Dp = 46.dp
  val DragHandleHeight: Dp = 4.dp
  val DragHandleActiveHeight: Dp = 5.dp
}

/** Dynamic top-rounded clip shape read in graphicsLayer (zero recomposition during drag/back). */
private class DynamicModalTopShape(
  private val radiusPxProvider: () -> Float,
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val r = radiusPxProvider().coerceAtLeast(0f)
    return Outline.Rounded(
      RoundRect(
        left = 0f,
        top = 0f,
        right = size.width,
        bottom = size.height,
        topLeftCornerRadius = CornerRadius(r, r),
        topRightCornerRadius = CornerRadius(r, r),
        bottomLeftCornerRadius = CornerRadius.Zero,
        bottomRightCornerRadius = CornerRadius.Zero,
      ),
    )
  }
}

/**
 * Queue-style rubber-band overscroll & drag connection for bottom sheets.
 * Gives upward overscroll soft resistance and settles back with a damped spring on release.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberSheetDragConnection(
  rubberOffsetPx: Animatable<Float, *>,
  onActiveChange: (Boolean) -> Unit = {},
  canExpandUp: () -> Boolean = { false },
): NestedScrollConnection {
  val density = LocalDensity.current
  val maxUpPx = remember(density) { with(density) { 24.dp.toPx() } }
  val maxDownPx = remember(density) { with(density) { 28.dp.toPx() } }
  val dragChannel = remember { Channel<Float>(Channel.CONFLATED) }
  val snapBackSpec = remember {
    spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
  }

  LaunchedEffect(dragChannel, rubberOffsetPx) {
    for (next in dragChannel) {
      rubberOffsetPx.snapTo(next)
    }
  }

  return remember(rubberOffsetPx, maxUpPx, maxDownPx, dragChannel) {
    object : NestedScrollConnection {
      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        val dy = available.y
        if (abs(dy) < 0.5f) return Offset.Zero
        val current = rubberOffsetPx.value
        val next =
          when {
            // Pulling UP while partially expanded: let ModalBottomSheet drag smoothly up to Expanded!
            dy < 0f && canExpandUp() -> return Offset.Zero
            // Pulling UP past the top of content / max anchor: soft upward rubber-band.
            dy < 0f -> (current + dy * 0.18f).coerceAtLeast(-maxUpPx)
            // Pulling DOWN past the top: let ModalBottomSheet handle dragging the sheet down/dismissing!
            else -> return Offset.Zero
          }
        if (next != current) {
          onActiveChange(true)
          dragChannel.trySend(next)
        }
        return Offset(0f, dy)
      }

      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        onActiveChange(false)
        if (abs(rubberOffsetPx.value) > 0.5f) {
          rubberOffsetPx.animateTo(0f, snapBackSpec)
        }
        return Velocity.Zero
      }
    }
  }
}

/**
 * Bridge allowing nested two-stage sheets (like [echo.music.iad1tya.ui.menu.SpotifyTwoStageSheet])
 * to receive 1:1 vertical drag events directly from [CadenceModalSheet]'s drag handle.
 */
@Stable
class CadenceSheetDragController {
  var onDragDelta: ((Float) -> Boolean)? = null
  var onDragStopped: ((Float) -> Unit)? = null
  var onToggleExpand: (() -> Unit)? = null
  var dismiss: (() -> Unit)? = null
  var extraTranslationYPx: androidx.compose.runtime.MutableFloatState =
    androidx.compose.runtime.mutableFloatStateOf(0f)
}

val LocalCadenceSheetController = compositionLocalOf<CadenceSheetDragController?> { null }

/** Shared compact, tactile drag handle across all Cadence sheets (widens subtly when held/dragged). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadenceDragHandle(
  modifier: Modifier = Modifier,
  isActive: Boolean = false,
  onClick: (() -> Unit)? = null,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val pillWidth by animateDpAsState(
    targetValue = if (isActive) CadenceSheetDefaults.DragHandleActiveWidth else CadenceSheetDefaults.DragHandleWidth,
    animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
    label = "dragHandleWidth",
  )
  val pillHeight by animateDpAsState(
    targetValue = if (isActive) CadenceSheetDefaults.DragHandleActiveHeight else CadenceSheetDefaults.DragHandleHeight,
    animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
    label = "dragHandleHeight",
  )
  val pillAlpha by animateFloatAsState(
    targetValue = if (isActive) 0.78f else 0.42f,
    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
    label = "dragHandleAlpha",
  )
  val handleColor =
    if (isNothing) MaterialTheme.nothing.textMuted.copy(alpha = if (isActive) 0.9f else 0.55f)
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = pillAlpha)

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .fillMaxWidth()
        .then(
          if (onClick != null) {
            Modifier.clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onClick,
            )
          } else {
            Modifier
          },
        )
        // Full-width grab area without bloating modal top dead space.
        .heightIn(min = 30.dp)
        .padding(top = 10.dp, bottom = 6.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(width = pillWidth, height = pillHeight)
          .clip(RoundedCornerShape(3.dp))
          .background(handleColor),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadenceModalSheet(
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
  containerColor: Color =
    if (MaterialTheme.isNothingTheme) MaterialTheme.nothing.surface1
    else CadenceTokens.surfaceSheet,
  contentColor: Color = CadenceTokens.textPrimary,
  tonalElevation: Dp = CadenceTokens.elevationNone,
  scrimColor: Color = CadenceSheetDefaults.ScrimColor,
  shape: Shape =
    if (MaterialTheme.isNothingTheme) {
      RoundedCornerShape(
        topStart = MaterialTheme.nothing.sheetRadius,
        topEnd = MaterialTheme.nothing.sheetRadius,
      )
    } else {
      CadenceSheetDefaults.SheetShape
    },
  dragHandle: @Composable (() -> Unit)? = null,
  contentWindowInsets: @Composable () -> WindowInsets = {
    WindowInsets.navigationBars.union(WindowInsets.ime)
  },
  properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
  content: @Composable ColumnScope.() -> Unit,
) {
  val sheetScope = rememberCoroutineScope()
  val density = LocalDensity.current
  val rubberOffsetPx = remember { Animatable(0f) }
  // Conflated drag channel: avoids allocating a coroutine on every handle drag sample.
  val handleDragChannel = remember { Channel<Float>(Channel.CONFLATED) }
  LaunchedEffect(handleDragChannel, rubberOffsetPx) {
    for (next in handleDragChannel) {
      rubberOffsetPx.snapTo(next)
    }
  }
  var isHandleDragged by remember { mutableStateOf(false) }
  var isHandlePressed by remember { mutableStateOf(false) }
  val baseCornerPx = remember(density) { with(density) { 24.dp.toPx() } }
  val extraCornerPx = remember(density) { with(density) { 4.dp.toPx() } }
  val dynamicShape = remember(baseCornerPx, extraCornerPx) {
    DynamicModalTopShape {
      val rubberFactor = (abs(rubberOffsetPx.value) / 80f).coerceIn(0f, 1f)
      baseCornerPx + rubberFactor * extraCornerPx
    }
  }
  val nestedDragConnection =
    rememberSheetDragConnection(
      rubberOffsetPx = rubberOffsetPx,
      onActiveChange = { isHandleDragged = it },
      canExpandUp = {
        sheetState.currentValue == androidx.compose.material3.SheetValue.PartiallyExpanded ||
          sheetState.targetValue == androidx.compose.material3.SheetValue.PartiallyExpanded
      },
    )

  val sheetController = remember { CadenceSheetDragController() }
  var isDismissing by remember { mutableStateOf(false) }
  val performDismiss: () -> Unit = {
    if (!isDismissing) {
      isDismissing = true
      sheetScope.launch {
        runCatching { sheetState.hide() }
        onDismissRequest()
      }
    }
  }
  sheetController.dismiss = performDismiss

  val dismissThresholdPx = remember(density) { with(density) { 104.dp.toPx() } }
  val handleDragState =
    rememberDraggableState { deltaY ->
      val consumedByTwoStage = sheetController.onDragDelta?.invoke(deltaY) == true
      if (!consumedByTwoStage) {
        val current = rubberOffsetPx.value
        val next =
          when {
            deltaY > 0f -> (current + deltaY).coerceAtLeast(0f)
            current > 0f -> (current + deltaY).coerceAtLeast(0f)
            else -> (current + deltaY * 0.18f).coerceAtLeast(with(density) { (-24).dp.toPx() })
          }
        handleDragChannel.trySend(next)
      }
    }

  val handleModifier =
    Modifier.draggable(
      orientation = Orientation.Vertical,
      state = handleDragState,
      onDragStarted = { isHandleDragged = true },
      onDragStopped = { velocityY ->
        isHandleDragged = false
        val hasTwoStage = sheetController.onDragStopped != null
        if (hasTwoStage) {
          sheetController.onDragStopped?.invoke(velocityY)
          if (!isDismissing && abs(rubberOffsetPx.value) > 0.5f) {
            sheetScope.launch {
              rubberOffsetPx.animateTo(
                0f,
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
              )
            }
          }
        } else {
          val canExpand =
            sheetState.currentValue == androidx.compose.material3.SheetValue.PartiallyExpanded ||
              sheetState.targetValue == androidx.compose.material3.SheetValue.PartiallyExpanded
          val currentY = rubberOffsetPx.value
          when {
            canExpand && (velocityY < -600f || currentY < -with(density) { 16.dp.toPx() }) -> {
              sheetScope.launch {
                rubberOffsetPx.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 500f))
              }
              sheetScope.launch { runCatching { sheetState.expand() } }
            }
            velocityY > 1100f || currentY > dismissThresholdPx -> {
              performDismiss()
            }
            else -> {
              sheetScope.launch {
                rubberOffsetPx.animateTo(
                  0f,
                  spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
                )
              }
            }
          }
        }
      },
    ).pointerInput(Unit) {
      detectTapGestures(
        onPress = {
          isHandlePressed = true
          tryAwaitRelease()
          isHandlePressed = false
        },
        onTap = {
          sheetController.onToggleExpand?.invoke()
            ?: run {
              val isPartial =
                sheetState.currentValue == androidx.compose.material3.SheetValue.PartiallyExpanded
              if (isPartial) {
                sheetScope.launch { runCatching { sheetState.expand() } }
              }
            }
        },
      )
    }

  val resolvedDragHandle: @Composable (() -> Unit) =
    dragHandle ?: {
      CadenceDragHandle(
        modifier = handleModifier,
        isActive = isHandleDragged || isHandlePressed,
        onClick = null,
      )
    }

  val windowLayout = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current
  val effectiveSheetMaxWidth =
    if (sheetMaxWidth == BottomSheetDefaults.SheetMaxWidth && !windowLayout.isCompactPhone) {
      windowLayout.sheetMaxWidth
    } else {
      sheetMaxWidth
    }

  ModalBottomSheet(
    onDismissRequest = onDismissRequest,
    modifier =
      modifier.graphicsLayer {
        translationY = rubberOffsetPx.value + sheetController.extraTranslationYPx.floatValue
        val peeling = abs(rubberOffsetPx.value) > 0.5f
        if (peeling) {
          this.shape = dynamicShape
          clip = true
        }
      },
    sheetState = sheetState,
    sheetMaxWidth = effectiveSheetMaxWidth,
    containerColor = containerColor,
    contentColor = contentColor,
    tonalElevation = tonalElevation,
    scrimColor = scrimColor,
    shape = shape,
    dragHandle = null,
    contentWindowInsets = contentWindowInsets,
    properties = properties,
    content = {
      // Defer Predictive Back natively to Material 3 ModalBottomSheet (zero competing handler / snap).
      CompositionLocalProvider(LocalCadenceSheetController provides sheetController) {
        Column(
          modifier = Modifier.fillMaxWidth().nestedScroll(nestedDragConnection),
        ) {
          resolvedDragHandle()
          content()
        }
      }
    },
  )
}
