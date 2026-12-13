package com.oshostream.app.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.SessionAvailabilityListener
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.google.android.gms.cast.framework.CastContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Runtime-safe Media3 Cast bridge (`androidx.media3:media3-cast:1.5.1`).
 * Probes [CastContext] gracefully so devices/emulators without Google Play Services or a Cast
 * OptionsProvider never crash, while enabling seamless TV/Speaker handoff when Cast is ready.
 */
@OptIn(UnstableApi::class)
class CastBridge(context: Context) {

    private val _isCastAvailable = MutableStateFlow(false)
    val isCastAvailable: StateFlow<Boolean> = _isCastAvailable.asStateFlow()

    private val _isCasting = MutableStateFlow(false)
    val isCasting: StateFlow<Boolean> = _isCasting.asStateFlow()

    private val _castDeviceName = MutableStateFlow<String?>(null)
    val castDeviceName: StateFlow<String?> = _castDeviceName.asStateFlow()

    private var castContext: CastContext? = null
    private var castPlayer: CastPlayer? = null

    init {
        runCatching {
            val ctx = CastContext.getSharedInstance(context.applicationContext)
            castContext = ctx
            val cp = CastPlayer(ctx)
            castPlayer = cp
            _isCastAvailable.value = true
            _isCasting.value = cp.isCastSessionAvailable
            cp.setSessionAvailabilityListener(object : SessionAvailabilityListener {
                override fun onCastSessionAvailable() {
                    _isCasting.value = true
                    _castDeviceName.value = ctx.sessionManager.currentCastSession?.castDevice?.friendlyName
                }

                override fun onCastSessionUnavailable() {
                    _isCasting.value = false
                    _castDeviceName.value = null
                }
            })
        }
    }

    fun activeRemotePlayer(): Player? = castPlayer?.takeIf { _isCasting.value }

    fun release() {
        runCatching {
            castPlayer?.setSessionAvailabilityListener(null)
            castPlayer?.release()
        }
        castPlayer = null
    }
}
