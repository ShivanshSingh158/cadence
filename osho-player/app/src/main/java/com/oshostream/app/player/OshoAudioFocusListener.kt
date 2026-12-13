package com.oshostream.app.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import androidx.media3.common.Player
import androidx.media3.common.Player.PlaybackSuppressionReason

/**
 * Echo-derived transient audio focus loss workaround (androidx/media#1716):
 * re-acquires delayed audio focus gracefully after phone calls or assistant interruptions.
 */
class OshoAudioFocusListener(
    context: Context,
    private val player: Player
) : Player.Listener {

    private val handler = Handler(context.mainLooper)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    @Volatile
    private var pausedByTransientLoss = false

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        if (focusChange == AudioManager.AUDIOFOCUS_GAIN) {
            val shouldResume = pausedByTransientLoss
            pausedByTransientLoss = false
            player.apply {
                setAudioAttributes(audioAttributes, true)
                if (shouldResume && !playWhenReady && mediaItemCount > 0) {
                    play()
                }
            }
            abandonRequest()
        }
    }

    private val focusRequest: AudioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).run {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        setAcceptsDelayedFocusGain(true)
        setOnAudioFocusChangeListener(audioFocusChangeListener, handler)
        build()
    }

    private fun requestFocus() {
        audioManager?.requestAudioFocus(focusRequest)
    }

    private fun abandonRequest() {
        audioManager?.abandonAudioFocusRequest(focusRequest)
    }

    override fun onPlaybackSuppressionReasonChanged(
        playbackSuppressionReason: @PlaybackSuppressionReason Int
    ) {
        if (playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS) {
            pausedByTransientLoss = player.playWhenReady
            player.apply {
                setAudioAttributes(audioAttributes, false)
                playWhenReady = false
            }
            requestFocus()
        }
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
            pausedByTransientLoss = false
            abandonRequest()
        }
    }
}
