package echo.music.iad1tya.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import echo.music.iad1tya.ui.theme.LocalMotionBudget
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.utils.fadingEdge

@Composable
fun OnlineBlur(
  thumbnailUrl: String?,
  modifier: Modifier = Modifier,
) {
  if (MaterialTheme.isNothingTheme) return
  val context = LocalContext.current
  val surface = MaterialTheme.colorScheme.surface
  val allowLiveBlur = LocalMotionBudget.current.allowLiveBlur
  val scrimBrush =
    remember(surface, allowLiveBlur) {
      Brush.verticalGradient(
        0.0f to Color.Black.copy(alpha = if (allowLiveBlur) 0.52f else 0.62f),
        0.22f to Color.Black.copy(alpha = if (allowLiveBlur) 0f else 0.30f),
        0.65f to surface.copy(alpha = if (allowLiveBlur) 0.42f else 0.68f),
        1.0f to surface,
      )
    }
  val model =
    remember(thumbnailUrl, allowLiveBlur) {
      thumbnailUrl?.let {
        ImageRequest.Builder(context)
          .data(it)
          .size(if (allowLiveBlur) 96 else 256, if (allowLiveBlur) 96 else 256)
          .build()
      }
    }

  Box(modifier = modifier) {
    if (model != null) {
      AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alpha = if (allowLiveBlur) 1f else 0.55f,
        modifier =
          Modifier.fillMaxSize()
            .then(if (allowLiveBlur) Modifier.blur(24.dp) else Modifier)
            .fadingEdge(bottom = 200.dp),
      )
    }

    Box(modifier = Modifier.fillMaxSize().background(scrimBrush))
  }
}
