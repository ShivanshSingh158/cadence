package echo.music.iad1tya.ui.utils

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun LazyListState.isScrollingUp(): Boolean {
  var scrollingUp by remember(this) { mutableStateOf(true) }
  LaunchedEffect(this) {
    var prevIndex = firstVisibleItemIndex
    var prevOffset = firstVisibleItemScrollOffset
    snapshotFlow { firstVisibleItemIndex to firstVisibleItemScrollOffset }
      .distinctUntilChanged()
      .collect { (index, offset) ->
        val next =
          when {
            index == 0 && offset == 0 -> true
            index != prevIndex -> index < prevIndex
            offset - prevOffset < -8 -> true
            offset - prevOffset > 8 -> false
            else -> scrollingUp
          }
        prevIndex = index
        prevOffset = offset
        if (next != scrollingUp) scrollingUp = next
      }
  }
  return scrollingUp
}

@Composable
fun LazyGridState.isScrollingUp(): Boolean {
  var scrollingUp by remember(this) { mutableStateOf(true) }
  LaunchedEffect(this) {
    var prevIndex = firstVisibleItemIndex
    var prevOffset = firstVisibleItemScrollOffset
    snapshotFlow { firstVisibleItemIndex to firstVisibleItemScrollOffset }
      .distinctUntilChanged()
      .collect { (index, offset) ->
        val next =
          when {
            index == 0 && offset == 0 -> true
            index != prevIndex -> index < prevIndex
            offset - prevOffset < -8 -> true
            offset - prevOffset > 8 -> false
            else -> scrollingUp
          }
        prevIndex = index
        prevOffset = offset
        if (next != scrollingUp) scrollingUp = next
      }
  }
  return scrollingUp
}

@Composable
fun ScrollState.isScrollingUp(): Boolean {
  var scrollingUp by remember(this) { mutableStateOf(true) }
  LaunchedEffect(this) {
    var prevOffset = value
    snapshotFlow { value }
      .distinctUntilChanged()
      .collect { offset ->
        val next =
          when {
            offset == 0 -> true
            offset - prevOffset < -8 -> true
            offset - prevOffset > 8 -> false
            else -> scrollingUp
          }
        prevOffset = offset
        if (next != scrollingUp) scrollingUp = next
      }
  }
  return scrollingUp
}
