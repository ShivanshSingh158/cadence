package echo.music.iad1tya.playback

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import echo.music.iad1tya.R

/**
 * Single source of truth for all Cadence Music notification channel groups,
 * channel IDs, permission checks, and OEM background-battery deep links.
 *
 * Groups (Android 8–16):
 * - Playback (silent, no badge)
 * - Downloads & exports (silent, no badge)
 * - Podcasts & updates
 * - Social & recognition
 */
object CadenceNotificationChannels {
  const val GROUP_PLAYBACK = "cadence_group_playback"
  const val GROUP_DOWNLOADS = "cadence_group_downloads"
  const val GROUP_UPDATES = "cadence_group_updates"
  const val GROUP_SOCIAL = "cadence_group_social"

  const val PLAYBACK = "music_channel_01"
  const val DOWNLOADS = "download"
  const val EXPORTS = "audio_export_channel"
  const val APP_UPDATES = "updates"
  const val NEW_EPISODES = "new_episodes"
  const val LISTEN_TOGETHER = "listen_together_channel"
  const val RECOGNITION = "music_recognition_channel"

  data class OemBatteryTip(
    val manufacturer: String,
    val title: String,
    val description: String,
  )

  fun init(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = context.getSystemService(NotificationManager::class.java) ?: return

    nm.createNotificationChannelGroups(
      listOf(
        NotificationChannelGroup(GROUP_PLAYBACK, "Playback"),
        NotificationChannelGroup(GROUP_DOWNLOADS, "Downloads & exports"),
        NotificationChannelGroup(GROUP_UPDATES, "Podcasts & updates"),
        NotificationChannelGroup(GROUP_SOCIAL, "Social & recognition"),
      ),
    )

    val channels =
      listOf(
        NotificationChannel(
          PLAYBACK,
          context.getString(R.string.music_player),
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          group = GROUP_PLAYBACK
          description = "Now playing media controls on lockscreen and shade"
          setSound(null, null)
          enableVibration(false)
          setShowBadge(false)
        },
        NotificationChannel(
          DOWNLOADS,
          "Downloads",
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          group = GROUP_DOWNLOADS
          description = "Offline song, podcast, and update download progress"
          setSound(null, null)
          enableVibration(false)
          setShowBadge(false)
        },
        NotificationChannel(
          EXPORTS,
          "Audio exports",
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          group = GROUP_DOWNLOADS
          description = "Progress for exporting tracks to device storage"
          setSound(null, null)
          enableVibration(false)
          setShowBadge(false)
        },
        NotificationChannel(
          NEW_EPISODES,
          "New podcast episodes",
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          group = GROUP_UPDATES
          description = "Alerts when followed podcasts publish new episodes"
          setShowBadge(true)
        },
        NotificationChannel(
          APP_UPDATES,
          "App updates",
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          group = GROUP_UPDATES
          description = "New Cadence Music version notifications"
          setShowBadge(true)
        },
        NotificationChannel(
          LISTEN_TOGETHER,
          "Listen Together",
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          group = GROUP_SOCIAL
          description = "Room invites, join requests, and session alerts"
          setShowBadge(true)
        },
        NotificationChannel(
          RECOGNITION,
          "Song recognition",
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          group = GROUP_SOCIAL
          description = "Active status while identifying music around you"
          setSound(null, null)
          enableVibration(false)
          setShowBadge(false)
        },
      )
    nm.createNotificationChannels(channels)
  }

  fun canPostNotifications(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    }
    return androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
  }

  fun openNotificationSettings(context: Context) {
    val intent =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
          putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
      } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
          data = Uri.fromParts("package", context.packageName, null)
        }
      }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    runCatching { context.startActivity(intent) }
  }

  fun openAppBatterySettings(context: Context) {
    val intent =
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    runCatching { context.startActivity(intent) }
  }

  fun detectOemBatteryTip(): OemBatteryTip? {
    val maker = Build.MANUFACTURER.lowercase()
    return when {
      maker.contains("samsung") ->
        OemBatteryTip(
          manufacturer = "Samsung OneUI",
          title = "Keep playback alive on Samsung",
          description = "App info → Battery → Unrestricted stops OneUI from killing audio.",
        )
      maker.contains("xiaomi") || maker.contains("redmi") || maker.contains("poco") ->
        OemBatteryTip(
          manufacturer = "Xiaomi HyperOS / MIUI",
          title = "Allow background audio on Xiaomi",
          description = "App info → Battery saver → No restrictions for reliable playback.",
        )
      maker.contains("oneplus") || maker.contains("oppo") || maker.contains("realme") ->
        OemBatteryTip(
          manufacturer = "OxygenOS / ColorOS",
          title = "Prevent standby stops",
          description = "App info → Battery usage → Allow background activity.",
        )
      maker.contains("vivo") || maker.contains("iqoo") ->
        OemBatteryTip(
          manufacturer = "Vivo / OriginOS",
          title = "Prevent background kills",
          description = "App info → Battery → High background power usage.",
        )
      else -> null
    }
  }
}
