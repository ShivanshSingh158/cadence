package echo.music.iad1tya.constants

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

const val CONTENT_TYPE_HEADER = 0
const val CONTENT_TYPE_LIST = 1
const val CONTENT_TYPE_SONG = 2
const val CONTENT_TYPE_ARTIST = 3
const val CONTENT_TYPE_ALBUM = 4
const val CONTENT_TYPE_PLAYLIST = 5

val FloatingToolbarHeight = 72.dp
val FloatingToolbarHorizontalPadding = 16.dp
val FloatingToolbarBottomPadding = 12.dp
val NavigationBarHeight = 64.dp
val DockedNavigationBarHeight = 56.dp
val SlimNavBarHeight = 52.dp
val MiniPlayerHeight = 60.dp
val DockedMiniPlayerHeight = 56.dp
val DockedMiniPlayerNavGap = 4.dp
val MinMiniPlayerHeight = 16.dp
val MiniPlayerBottomSpacing = 8.dp
val QueuePeekHeight = 64.dp
val AppBarHeight = 64.dp

val ListItemHeight = 56.dp
val SuggestionItemHeight = 54.dp
val SearchFilterHeight = 44.dp
val ListThumbnailSize = 46.dp
val SmallGridThumbnailHeight = 96.dp
val GridThumbnailHeight = 120.dp
val AlbumThumbnailSize = 144.dp

val ThumbnailCornerRadius = 6.dp

val PlayerHorizontalPadding = 32.dp

val NavigationBarAnimationSpec =
  spring<Dp>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)

val BottomSheetAnimationSpec =
  spring<Dp>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

val BottomSheetSoftAnimationSpec =
  spring<Dp>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)
