package echo.music.iad1tya.playback

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import echo.music.iad1tya.playback.MusicService

/**
 * Clean Cadence Music notification provider.
 * Ensures the shade notification is ongoing ONLY while actively playing,
 * and sends a dismiss intent to MusicService when the user swipes it away while paused.
 */
@OptIn(UnstableApi::class)
class CadenceNotificationProvider(
  private val context: Context,
  notificationIdProvider: DefaultMediaNotificationProvider.NotificationIdProvider,
  channelId: String,
  channelNameResourceId: Int,
) : MediaNotification.Provider {

  private val defaultProvider =
    DefaultMediaNotificationProvider(
      context,
      notificationIdProvider,
      channelId,
      channelNameResourceId,
    )

  fun setSmallIcon(iconResId: Int): CadenceNotificationProvider {
    defaultProvider.setSmallIcon(iconResId)
    return this
  }

  override fun createNotification(
    mediaSession: MediaSession,
    customLayout: ImmutableList<CommandButton>,
    actionFactory: MediaNotification.ActionFactory,
    onNotificationChangedCallback: MediaNotification.Provider.Callback,
  ): MediaNotification {
    defaultProvider.setSmallIcon(
      echo.music.iad1tya.utils.IconUtils.getActiveNotificationIconRes(context),
    )
    val mediaNotification =
      defaultProvider.createNotification(
        mediaSession,
        customLayout,
        actionFactory,
        onNotificationChangedCallback,
      )

    val player = mediaSession.player
    val shouldBeOngoing =
      player.playWhenReady &&
        player.playbackState != Player.STATE_IDLE &&
        player.playbackState != Player.STATE_ENDED

    val notification = mediaNotification.notification
    notification.category = Notification.CATEGORY_TRANSPORT
    notification.visibility = Notification.VISIBILITY_PUBLIC
    if (shouldBeOngoing) {
      notification.flags = notification.flags or Notification.FLAG_ONGOING_EVENT
    } else {
      notification.flags = notification.flags and Notification.FLAG_ONGOING_EVENT.inv()
      val dismissIntent =
        Intent(context, NotificationDismissReceiver::class.java).apply {
          action = ACTION_DISMISS_NOTIFICATION
        }
      notification.deleteIntent =
        PendingIntent.getBroadcast(
          context,
          0,
          dismissIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    return MediaNotification(mediaNotification.notificationId, notification)
  }

  override fun handleCustomCommand(session: MediaSession, action: String, extras: Bundle): Boolean =
    defaultProvider.handleCustomCommand(session, action, extras)

  companion object {
    const val ACTION_DISMISS_NOTIFICATION = "echo.music.iad1tya.ACTION_DISMISS_NOTIFICATION"
  }
}
