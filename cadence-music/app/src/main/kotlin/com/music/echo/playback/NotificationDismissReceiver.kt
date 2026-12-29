package echo.music.iad1tya.playback

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Handles swipe-to-dismiss on paused media notifications via broadcast instead of
 * PendingIntent.getService(), avoiding background service start rejections on Android 12–16 OEMs.
 */
class NotificationDismissReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != CadenceNotificationProvider.ACTION_DISMISS_NOTIFICATION) return

    if (MusicService.isRunning) {
      val serviceIntent =
        Intent(context, MusicService::class.java).apply {
          action = CadenceNotificationProvider.ACTION_DISMISS_NOTIFICATION
        }
      runCatching { context.startService(serviceIntent) }
    } else {
      runCatching {
        context.getSystemService(NotificationManager::class.java)?.cancel(MusicService.NOTIFICATION_ID)
      }
    }
  }
}
