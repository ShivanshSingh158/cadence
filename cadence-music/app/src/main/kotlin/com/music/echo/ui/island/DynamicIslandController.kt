package echo.music.iad1tya.ui.island

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import echo.music.iad1tya.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Zero-crash lifecycle controller for Cadence's system-wide Dynamic Island overlay.
 * Owned by [MusicService]; handles overlay permission safety, lockscreen/landscape/screen-off
 * auto-hide, DisplayCutout alignment, and WindowManager attach/detach guards.
 */
class DynamicIslandController(
  private val context: Context,
  private val onTogglePlayPause: () -> Unit,
  private val onPrev: () -> Unit,
  private val onNext: () -> Unit,
  private val onToggleLike: () -> Unit,
  private val onSeekTo: (Long) -> Unit,
) {
  private val TAG = "DynamicIsland"
  private val mainHandler = Handler(Looper.getMainLooper())
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
  private val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

  private var islandView: DynamicIslandView? = null
  private var attached = false
  private var expanded = false
  private var enabled = false
  private var screenOn = true
  private var adjustments = IslandUserAdjustments()
  private var geometry: IslandGeometry = CutoutGeometryResolver.resolve(context, windowManager, adjustments)
  private var currentState = IslandState()
  private var loadedArtworkUrl: String? = null
  private var artworkGeneration = 0L

  private val idleHideRunnable = Runnable {
    if (!currentState.isPlaying && !expanded) {
      detachView()
    }
  }

  private val screenReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(ctx: Context?, intent: Intent?) {
        when (intent?.action) {
          Intent.ACTION_SCREEN_OFF -> {
            screenOn = false
            islandView?.setScreenActive(false)
            updateVisibility()
          }
          Intent.ACTION_SCREEN_ON -> {
            screenOn = true
            islandView?.setScreenActive(true)
            updateVisibility()
          }
          Intent.ACTION_USER_PRESENT -> {
            updateVisibility()
          }
        }
      }
    }

  init {
    val filter =
      IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_OFF)
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_USER_PRESENT)
      }
    runCatching {
      ContextCompat.registerReceiver(context, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }
  }

  fun setConfig(isEnabled: Boolean, newAdjustments: IslandUserAdjustments) {
    mainHandler.post {
      enabled = isEnabled
      adjustments = newAdjustments
      geometry = CutoutGeometryResolver.resolve(context, windowManager, adjustments)
      islandView?.updateGeometry(geometry)
      if (!enabled) {
        expanded = false
        detachView()
      } else {
        updateVisibility()
        if (attached) applyWindowBounds(expanded)
      }
    }
  }

  fun onConfigurationChanged() {
    mainHandler.post {
      geometry = CutoutGeometryResolver.resolve(context, windowManager, adjustments)
      islandView?.updateGeometry(geometry)
      updateVisibility()
      if (attached) applyWindowBounds(expanded)
    }
  }

  fun updatePlayback(
    title: String,
    artist: String,
    artworkUri: String?,
    isPlaying: Boolean,
    isLiked: Boolean,
    positionMs: Long,
    durationMs: Long,
  ) {
    mainHandler.post {
      currentState =
        currentState.copy(
          title = title,
          artist = artist,
          isPlaying = isPlaying,
          isLiked = isLiked,
          positionMs = positionMs,
          durationMs = durationMs,
        )
      islandView?.updateState(currentState)

      if (artworkUri != loadedArtworkUrl) {
        loadedArtworkUrl = artworkUri
        val gen = ++artworkGeneration
        if (!artworkUri.isNullOrBlank()) {
          loadArtworkAsync(artworkUri, gen)
        } else {
          currentState = currentState.copy(artwork = null, accentColor = Color.parseColor("#1A202C"))
          islandView?.updateState(currentState)
        }
      }

      if (isPlaying) {
        mainHandler.removeCallbacks(idleHideRunnable)
      } else {
        mainHandler.removeCallbacks(idleHideRunnable)
        mainHandler.postDelayed(idleHideRunnable, 30_000L)
      }
      updateVisibility()
    }
  }

  fun release() {
    mainHandler.removeCallbacks(idleHideRunnable)
    runCatching { context.unregisterReceiver(screenReceiver) }
    scope.cancel()
    mainHandler.post { detachView() }
  }

  private fun shouldShowOverlay(): Boolean {
    if (!enabled) return false
    if (currentState.title.isBlank() && !currentState.isPlaying) return false
    if (!screenOn) return false
    if (keyguardManager?.isKeyguardLocked == true) return false
    if (geometry.isLandscape) return false
    if (!Settings.canDrawOverlays(context)) return false
    return true
  }

  private fun updateVisibility() {
    if (shouldShowOverlay()) {
      attachIfNeeded()
    } else {
      expanded = false
      detachView()
    }
  }

  private fun attachIfNeeded() {
    if (attached) return
    if (!Settings.canDrawOverlays(context)) return

    val view =
      islandView
        ?: DynamicIslandView(
          context = context,
          onToggleExpand = { setExpanded(!expanded) },
          onCollapse = { setExpanded(false) },
          onOpenApp = { openCadenceApp() },
          onTogglePlayPause = onTogglePlayPause,
          onPrev = onPrev,
          onNext = onNext,
          onToggleLike = onToggleLike,
          onSeekTo = onSeekTo,
        ).also {
          islandView = it
          it.updateGeometry(geometry)
          it.updateState(currentState)
          it.setScreenActive(screenOn)
        }

    val params = buildLayoutParams(expanded = false)
    runCatching {
      windowManager.addView(view, params)
      attached = true
    }.onFailure { err ->
      Timber.tag(TAG).w(err, "Failed to attach Dynamic Island overlay")
      attached = false
    }
  }

  private fun detachView() {
    if (!attached) return
    val view = islandView ?: return
    runCatching {
      windowManager.removeViewImmediate(view)
    }.onFailure { err ->
      Timber.tag(TAG).w(err, "Failed to remove Dynamic Island overlay")
    }
    attached = false
  }

  private fun setExpanded(expand: Boolean) {
    if (expanded == expand || !attached) return
    expanded = expand
    if (expand) {
      applyWindowBounds(expanded = true)
      islandView?.animateTo(expanded = true)
    } else {
      islandView?.animateTo(expanded = false) {
        if (!expanded && attached) {
          applyWindowBounds(expanded = false)
        }
      }
    }
  }

  private fun buildLayoutParams(expanded: Boolean): WindowManager.LayoutParams {
    val w = if (expanded) geometry.expandedWidthPx else geometry.compactWidthPx
    val h = if (expanded) geometry.expandedHeightPx else geometry.compactHeightPx
    val x = if (expanded) geometry.expandedLeftPx else geometry.compactLeftPx
    val y = if (expanded) geometry.expandedTopPx else geometry.compactTopPx

    var flags =
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
    if (expanded) {
      flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
    }

    return WindowManager.LayoutParams(
      w,
      h,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
      flags,
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = Gravity.TOP or Gravity.START
      this.x = x
      this.y = y
    }
  }

  private fun applyWindowBounds(expanded: Boolean) {
    val view = islandView ?: return
    if (!attached) return
    if (!Settings.canDrawOverlays(context)) {
      detachView()
      return
    }
    runCatching {
      windowManager.updateViewLayout(view, buildLayoutParams(expanded))
    }.onFailure { err ->
      Timber.tag(TAG).w(err, "Failed to resize Dynamic Island overlay")
      detachView()
    }
  }

  private fun openCadenceApp() {
    runCatching {
      val intent =
        Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
      context.startActivity(intent)
    }
  }

  private fun loadArtworkAsync(url: String, generation: Long) {
    scope.launch {
      runCatching {
        val request =
          ImageRequest.Builder(context)
            .data(url)
            .size(160, 160)
            .allowHardware(false)
            .build()
        val result = context.imageLoader.execute(request)
        val bmp: Bitmap? = result.image?.toBitmap()
        val cachedEntry = echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getCached(url)
        val accent =
          cachedEntry?.palette?.let { palette ->
            palette.getDarkVibrantColor(
              palette.getVibrantColor(
                palette.getDominantColor(Color.parseColor("#1A202C")),
              ),
            )
          }
            ?: bmp?.let {
              val palette = Palette.from(it).maximumColorCount(8).generate()
              palette.getDarkVibrantColor(
                palette.getVibrantColor(
                  palette.getDominantColor(Color.parseColor("#1A202C")),
                ),
              )
            } ?: Color.parseColor("#1A202C")

        mainHandler.post {
          if (generation != artworkGeneration) return@post
          currentState = currentState.copy(artwork = bmp, accentColor = accent)
          islandView?.updateState(currentState)
        }
      }
    }
  }
}
