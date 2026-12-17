package com.oshostream.app.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.oshostream.app.MainActivity
import com.oshostream.app.data.model.DiscourseEpisode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Process-wide state & control bridge powering the OxygenOS 15-compatible
 * Dynamic Island Live Capsule overlay (`LiveCapsuleOverlayController`).
 */
object LiveCapsuleBridge {

    data class QuickTile(
        val episode: DiscourseEpisode,
        val label: String,
        val imageUrl: String?
    )

    data class Snapshot(
        val episode: DiscourseEpisode? = null,
        val title: String = "",
        val subtitle: String = "",
        val artworkUrl: String? = null,
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
        val isPlaying: Boolean = false,
        val isBuffering: Boolean = false,
        val isVideoMode: Boolean = false,
        val hasVideoStreams: Boolean = false,
        val playbackSpeed: Float = 1.0f,
        val outputLabel: String = "Phone Speaker",
        val isSavedMoment: Boolean = false,
        val skipBackSec: Int = 10,
        val skipForwardSec: Int = 30,
        val quickTiles: List<QuickTile> = emptyList()
    )

    interface ActionDelegate {
        fun togglePlayPause()
        fun seekTo(positionMs: Long)
        fun skipBackward()
        fun skipForward()
        fun cycleSpeed()
        fun toggleVideoMode(context: Context)
        fun saveQuickBookmark()
        fun playQuickTile(episode: DiscourseEpisode)
    }

    private val _snapshot = MutableStateFlow(Snapshot())
    val snapshot: StateFlow<Snapshot> = _snapshot.asStateFlow()

    private val _settingEnabled = MutableStateFlow(false)
    val settingEnabled: StateFlow<Boolean> = _settingEnabled.asStateFlow()

    private val _isAppForeground = MutableStateFlow(true)
    private val _isInPip = MutableStateFlow(false)
    private val _dismissedSlug = MutableStateFlow<String?>(null)
    private val _previewActive = MutableStateFlow(false)
    val previewActive: StateFlow<Boolean> = _previewActive.asStateFlow()
    private val _permissionPulse = MutableStateFlow(0)
    val permissionPulse: StateFlow<Int> = _permissionPulse.asStateFlow()

    @Volatile
    private var delegate: ActionDelegate? = null

    private val mainHandler: Handler? by lazy {
        runCatching { Looper.getMainLooper()?.let { Handler(it) } }.getOrNull()
    }
    private val clearPreviewRunnable = Runnable { _previewActive.value = false }

    val shouldShowFlow = combine(
        _settingEnabled,
        _isAppForeground,
        _isInPip,
        _snapshot,
        _dismissedSlug,
        _previewActive
    ) { values ->
        val enabled = values[0] as Boolean
        val fg = values[1] as Boolean
        val pip = values[2] as Boolean
        val snap = values[3] as Snapshot
        val dismissed = values[4] as String?
        val preview = values[5] as Boolean
        val ep = snap.episode
        enabled && ep != null && (preview || (!fg && !pip && dismissed != ep.slug))
    }.distinctUntilChanged()

    fun registerDelegate(actionDelegate: ActionDelegate?) {
        delegate = actionDelegate
    }

    fun getDelegate(): ActionDelegate? = delegate

    fun setSettingEnabled(enabled: Boolean) {
        _settingEnabled.value = enabled
        if (!enabled) {
            _previewActive.value = false
            _dismissedSlug.value = null
        }
        _permissionPulse.value++
    }

    fun notifyPermissionChanged() {
        _permissionPulse.value++
    }

    fun setAppForeground(isForeground: Boolean, inPip: Boolean = false) {
        _isAppForeground.value = isForeground
        _isInPip.value = inPip
        if (!isForeground && _previewActive.value) {
            _previewActive.value = false
        }
    }

    fun triggerPreviewWindow(durationMs: Long = 15_000L) {
        if (!_settingEnabled.value || _snapshot.value.episode == null) return
        _dismissedSlug.value = null
        _previewActive.value = true
        mainHandler?.removeCallbacks(clearPreviewRunnable)
        mainHandler?.postDelayed(clearPreviewRunnable, durationMs.coerceIn(3_000L, 30_000L))
    }

    fun stopPreviewWindow() {
        mainHandler?.removeCallbacks(clearPreviewRunnable)
        _previewActive.value = false
    }

    fun dismissForCurrentEpisode() {
        stopPreviewWindow()
        _dismissedSlug.value = _snapshot.value.episode?.slug
    }

    fun updateSnapshot(next: Snapshot) {
        val prevSlug = _snapshot.value.episode?.slug
        val newSlug = next.episode?.slug
        if (newSlug != null && newSlug != prevSlug && _dismissedSlug.value != newSlug) {
            _dismissedSlug.value = null
        }
        _snapshot.value = next
    }

    fun updatePlaybackTicks(
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        isBuffering: Boolean
    ) {
        val cur = _snapshot.value
        val effDur = if (durationMs > 0L) durationMs else cur.durationMs
        if (cur.positionMs == positionMs &&
            cur.durationMs == effDur &&
            cur.isPlaying == isPlaying &&
            cur.isBuffering == isBuffering
        ) return
        _snapshot.value = cur.copy(
            positionMs = positionMs,
            durationMs = effDur,
            isPlaying = isPlaying,
            isBuffering = isBuffering
        )
    }

    fun markSavedMoment(slug: String) {
        val cur = _snapshot.value
        if (cur.episode?.slug == slug && !cur.isSavedMoment) {
            _snapshot.value = cur.copy(isSavedMoment = true)
        }
    }

    fun openNowPlaying(context: Context) {
        stopPreviewWindow()
        runCatching {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse("oshostream://nowplaying")
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
            }
            context.startActivity(intent)
        }
    }
}
