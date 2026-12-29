package echo.music.iad1tya.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing

val LocalMenuState = compositionLocalOf { MenuState() }

@Stable
class MenuState(
  isVisible: Boolean = false,
  content: @Composable ColumnScope.() -> Unit = {},
) {
  var isVisible by mutableStateOf(isVisible)
  var content by mutableStateOf(content)

  fun show(content: @Composable ColumnScope.() -> Unit) {
    isVisible = true
    this.content = content
  }

  fun dismiss() {
    isVisible = false
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimatedBottomSheet(
  isVisible: Boolean,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
  shape: Shape = CadenceSheetDefaults.SheetShape,
  containerColor: Color =
    if (MaterialTheme.isNothingTheme) MaterialTheme.nothing.surface1
    else echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet,
  contentColor: Color = contentColorFor(containerColor),
  tonalElevation: Dp = 0.dp,
  scrimColor: Color = CadenceSheetDefaults.ScrimColor,
  dragHandle: @Composable (() -> Unit)? = null,
  contentWindowInsets: @Composable () -> WindowInsets = {
    WindowInsets.navigationBars.union(WindowInsets.ime)
  },
  properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
  content: @Composable ColumnScope.() -> Unit,
) {
  var lastContent by remember { mutableStateOf(content) }

  LaunchedEffect(content) {
    if (isVisible) {
      lastContent = content
    }
  }

  var showSheet by remember { mutableStateOf(isVisible) }

  LaunchedEffect(isVisible) {
    if (isVisible) {
      showSheet = true
      if (!sheetState.isVisible) {
        runCatching { sheetState.show() }
      }
    } else {
      try {
        if (sheetState.isVisible) {
          sheetState.hide()
        }
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (_: Exception) {
      } finally {
        showSheet = false
      }
    }
  }

  if (!showSheet && !sheetState.isVisible && !isVisible) {
    return
  }

  // Single unified rise & dismiss motion (no redundant inner slide/fade fighting ModalBottomSheet)
  CadenceModalSheet(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    sheetState = sheetState,
    sheetMaxWidth = sheetMaxWidth,
    shape = shape,
    containerColor = containerColor,
    contentColor = contentColor,
    tonalElevation = tonalElevation,
    scrimColor = scrimColor,
    dragHandle = dragHandle,
    contentWindowInsets = contentWindowInsets,
    properties = properties,
    content = {
      Column(modifier = Modifier.fillMaxWidth(), content = lastContent)
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheetMenu(
  modifier: Modifier = Modifier,
  state: MenuState,
  background: Color = MaterialTheme.colorScheme.surfaceContainer,
  skipPartiallyExpanded: Boolean = true,
) {
  val focusManager = LocalFocusManager.current
  // Short 3-dot action menus open compact so every option is visible immediately,
  // while inheriting CadenceModalSheet's drag-anywhere rubber-band & predictive-back engine.
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded)

  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val isDarkMenu = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val resolvedBackground =
    when {
      isNothing -> tokens.surface1
      background != MaterialTheme.colorScheme.surfaceContainer -> background
      isDarkMenu -> echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
  val sheetShape =
    if (isNothing) RoundedCornerShape(topStart = tokens.sheetRadius, topEnd = tokens.sheetRadius)
    else CadenceSheetDefaults.SheetShape

  AnimatedBottomSheet(
    isVisible = state.isVisible,
    onDismissRequest = {
      focusManager.clearFocus()
      state.isVisible = false
    },
    sheetState = sheetState,
    shape = sheetShape,
    containerColor = resolvedBackground,
    contentColor = if (isNothing) tokens.textPrimary else MaterialTheme.colorScheme.onSurface,
    dragHandle = null,
    contentWindowInsets = { WindowInsets.navigationBars.union(WindowInsets.ime) },
    modifier = modifier,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) { state.content(this) }
  }
}
