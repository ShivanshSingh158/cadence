package echo.music.iad1tya.ui.screens.podcast

import android.view.TextureView
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer

/**
 * TextureView-backed video preview surface so Compose rounded-corner clipping,
 * overlays, and smooth alpha crossfades work cleanly with zero SurfaceView z-order artifacts.
 */
@Composable
fun PodcastAutoplaySurface(
  player: ExoPlayer?,
  isFirstFrameRendered: Boolean,
  modifier: Modifier = Modifier,
) {
  if (player == null) return

  val reducedMotion = echo.music.iad1tya.ui.theme.LocalReducedMotion.current
  val videoAlphaState =
    animateFloatAsState(
      targetValue = if (isFirstFrameRendered) 1f else 0f,
      animationSpec = tween(durationMillis = if (reducedMotion) 0 else 280),
      label = "podcastPreviewVideoAlpha",
    )
  var lastAttachedPlayer by remember { mutableStateOf<ExoPlayer?>(null) }

  AndroidView(
    factory = { ctx ->
      TextureView(ctx).apply {
        layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        isOpaque = false
        lastAttachedPlayer = player
        player.setVideoTextureView(this)
      }
    },
    update = { textureView ->
      if (lastAttachedPlayer !== player) {
        lastAttachedPlayer?.clearVideoTextureView(textureView)
        lastAttachedPlayer = player
        player.setVideoTextureView(textureView)
      }
    },
    onRelease = { textureView ->
      lastAttachedPlayer?.clearVideoTextureView(textureView)
      lastAttachedPlayer = null
      player.clearVideoTextureView(textureView)
    },
    modifier = modifier.fillMaxSize().graphicsLayer { alpha = videoAlphaState.value },
  )
}
