package echo.music.iad1tya.playback

import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.content.IntentCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver
import timber.log.Timber

/**
 * Media3's [MediaButtonReceiver] with cold-wake support for real Bluetooth / headset playback
 * buttons. When the app process was killed, pressing Play / Play-Pause / Headset Hook / Next /
 * Previous marks a short-lived wake window on [MusicService] and promotes it immediately to a
 * foreground service so the persisted queue (or recent history) restores without ANR.
 */
@OptIn(UnstableApi::class)
class EchoMediaButtonReceiver : MediaButtonReceiver() {
  override fun shouldStartForegroundService(context: Context, intent: Intent): Boolean {
    if (MusicService.canHandleMediaButton()) return true
    val keyEvent = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
    val isPlayWakeKey =
      keyEvent != null &&
        keyEvent.action == KeyEvent.ACTION_DOWN &&
        when (keyEvent.keyCode) {
          KeyEvent.KEYCODE_MEDIA_PLAY,
          KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
          KeyEvent.KEYCODE_HEADSETHOOK,
          KeyEvent.KEYCODE_MEDIA_NEXT,
          KeyEvent.KEYCODE_MEDIA_PREVIOUS -> true
          else -> false
        }
    if (isPlayWakeKey) {
      MusicService.markColdMediaButtonWake()
      Timber.tag("EchoMediaButton").d("Cold wake allowed for media keyCode=${keyEvent?.keyCode}")
      return true
    }
    Timber.tag("EchoMediaButton").d("Ignoring media button: non-playback key or no event (keyCode=${keyEvent?.keyCode})")
    return false
  }
}
