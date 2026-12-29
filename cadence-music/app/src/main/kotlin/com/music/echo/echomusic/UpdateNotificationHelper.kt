package echo.music.iad1tya.echomusic

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import echo.music.iad1tya.R
import echo.music.iad1tya.echomusic.updater.CadenceLinks

object UpdateNotificationHelper {
  private const val CHANNEL_ID = "updates"
  private const val NOTIFICATION_ID = 1001
  private const val CADENCE_VIOLET_ARGB = 0xFF1ED760.toInt()

  fun showUpdateNotification(context: Context, versionName: String) {
    context.getSystemService(NotificationManager::class.java)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      echo.music.iad1tya.playback.CadenceNotificationChannels.init(context)
    }

    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    val openHubIntent = Intent(Intent.ACTION_VIEW, CadenceLinks.DOWNLOAD_HUB.toUri())
    val openHubPending = PendingIntent.getActivity(context, NOTIFICATION_ID, openHubIntent, flags)

    val directDownloadIntent = Intent(Intent.ACTION_VIEW, CadenceLinks.DOWNLOAD_DIRECT.toUri())
    val directDownloadPending =
      PendingIntent.getActivity(context, NOTIFICATION_ID + 1, directDownloadIntent, flags)

    val changelogIntent = Intent(Intent.ACTION_VIEW, CadenceLinks.CHANGELOG.toUri())
    val changelogPending =
      PendingIntent.getActivity(context, NOTIFICATION_ID + 2, changelogIntent, flags)

    val notif =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(echo.music.iad1tya.utils.IconUtils.getActiveNotificationIconRes(context))
        .setColor(CADENCE_VIOLET_ARGB)
        .setContentTitle(context.getString(R.string.update_available_title))
        .setContentText("${echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)} $versionName is ready to install")
        .setContentIntent(openHubPending)
        .addAction(0, "Download", directDownloadPending)
        .addAction(0, "What's new", changelogPending)
        .setAutoCancel(true)
        .build()

    if (
      Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
    ) {
      NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notif)
    }
  }
}
