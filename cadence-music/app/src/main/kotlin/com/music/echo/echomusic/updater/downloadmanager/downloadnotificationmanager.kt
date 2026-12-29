package echo.music.iad1tya.echomusic.updater.downloadmanager

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.toColorInt
import echo.music.iad1tya.R
import java.io.File

object DownloadNotificationManager {
  @Volatile private var notificationManager: NotificationManager? = null
  @Volatile private var appContext: Context? = null

  const val CHANNEL_ID = echo.music.iad1tya.playback.CadenceNotificationChannels.DOWNLOADS
  const val NOTIFICATION_ID = 5678

  fun initialize(context: Context) {
    val ctx = context.applicationContext
    appContext = ctx
    val manager =
      ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    notificationManager = manager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      runCatching { echo.music.iad1tya.playback.CadenceNotificationChannels.init(ctx) }
      val existing = manager.getNotificationChannel(CHANNEL_ID)
      if (existing == null) {
        val channel =
          NotificationChannel(
            CHANNEL_ID,
            ctx.getString(R.string.download_progress_channel),
            NotificationManager.IMPORTANCE_LOW,
          ).apply {
            group = echo.music.iad1tya.playback.CadenceNotificationChannels.GROUP_DOWNLOADS
            description = ctx.getString(R.string.download_progress_description)
            setSound(null, null)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(false)
            enableLights(false)
          }
        manager.createNotificationChannel(channel)
      }
    }
  }

  private fun canPostNotifications(context: Context, manager: NotificationManager): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      return false
    }
    if (!manager.areNotificationsEnabled()) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val ch = manager.getNotificationChannel(CHANNEL_ID)
      if (ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE) return false
    }
    return true
  }

  private fun safeNotify(notification: Notification) {
    val ctx = appContext ?: return
    val manager = notificationManager ?: return
    if (!canPostNotifications(ctx, manager)) return
    runCatching { manager.notify(NOTIFICATION_ID, notification) }
      .onFailure { Log.w("UpdateNotify", "Failed to post notification: ${it.message}") }
  }

  fun updateProgress(progress: Int, version: String, context: Context? = null) {
    if (context != null && (appContext == null || notificationManager == null)) {
      initialize(context)
    }
    safeNotify(getDownloadProgressNotification(progress.coerceIn(0, 100), version))
  }

  fun getDownloadStartingNotification(version: String, fileSize: String): Notification {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
      buildDownloadStartingModern(version, fileSize)
    } else {
      buildDownloadStartingLegacy(version, fileSize)
    }
  }

  fun getDownloadProgressNotification(progress: Int, version: String): Notification {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
      buildDownloadProgressModern(progress, version)
    } else {
      buildDownloadProgressLegacy(progress, version)
    }
  }

  fun showDownloadComplete(version: String, filePath: String, context: Context? = null) {
    if (context != null && (appContext == null || notificationManager == null)) {
      initialize(context)
    }
    val ctx = appContext ?: return
    val manager = notificationManager ?: return
    if (!canPostNotifications(ctx, manager)) return
    val file = File(filePath)
    if (!file.exists() || file.length() <= 0L) return

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
      showDownloadCompleteModern(ctx, version, file)
    } else {
      showDownloadCompleteLegacy(ctx, version, file)
    }
  }

  fun showDownloadFailed(version: String, errorMessage: String, context: Context? = null) {
    if (context != null && (appContext == null || notificationManager == null)) {
      initialize(context)
    }
    val ctx = appContext ?: return
    val notification =
      NotificationCompat.Builder(ctx, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_sys_warning)
        .setContentTitle(ctx.getString(R.string.update_failed))
        .setContentText(ctx.getString(R.string.failed_to_download_version, version))
        .setStyle(
          NotificationCompat.BigTextStyle()
            .bigText(
              ctx.getString(
                R.string.failed_to_download_version_error,
                version,
                errorMessage,
              ),
            ),
        )
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setAutoCancel(true)
        .build()

    safeNotify(notification)
  }

  fun cancelNotification() {
    runCatching { notificationManager?.cancel(NOTIFICATION_ID) }
  }

  @RequiresApi(Build.VERSION_CODES.BAKLAVA)
  private fun buildProgressStyle(progress: Int): Notification.ProgressStyle =
    Notification.ProgressStyle()
      .also {
        for (i in 0 until 4) {
          it.addProgressSegment(
            Notification.ProgressStyle.Segment(25)
              .setColor(if (i % 2 == 0) "#A855F7".toColorInt() else "#1ED760".toColorInt()),
          )
        }
      }
      .setProgress(progress)

  @RequiresApi(Build.VERSION_CODES.BAKLAVA)
  private fun buildDownloadStartingModern(version: String, fileSize: String): Notification {
    val ctx = checkNotNull(appContext) { "DownloadNotificationManager not initialized" }
    val sizeText = if (fileSize.isNotBlank()) fileSize else ""
    val builder =
      Notification.Builder(ctx, CHANNEL_ID)
        .setSmallIcon(echo.music.iad1tya.utils.IconUtils.getActiveNotificationIconRes(ctx))
        .setContentTitle(ctx.getString(R.string.downloading_update))
        .setContentText(ctx.getString(R.string.version_file_size, version, sizeText))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setStyle(buildProgressStyle(0))
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setCategory(Notification.CATEGORY_PROGRESS)
        .setWhen(System.currentTimeMillis())

    setRequestPromotedOngoingSafely(builder, true)
    setShortCriticalTextSafely(builder, ctx.getString(R.string.starting))

    return builder.build()
  }

  @RequiresApi(Build.VERSION_CODES.BAKLAVA)
  private fun buildDownloadProgressModern(progress: Int, version: String): Notification {
    val ctx = checkNotNull(appContext) { "DownloadNotificationManager not initialized" }
    val builder =
      Notification.Builder(ctx, CHANNEL_ID)
        .setSmallIcon(echo.music.iad1tya.utils.IconUtils.getActiveNotificationIconRes(ctx))
        .setContentTitle(ctx.getString(R.string.downloading_update))
        .setContentText(ctx.getString(R.string.version_progress, version, progress))
        .setOngoing(progress < 100)
        .setOnlyAlertOnce(true)
        .setStyle(buildProgressStyle(progress))
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setCategory(Notification.CATEGORY_PROGRESS)
        .setWhen(System.currentTimeMillis())

    setRequestPromotedOngoingSafely(builder, progress < 100)
    setShortCriticalTextSafely(builder, "$progress%")

    return builder.build()
  }

  private fun buildInstallPendingIntent(ctx: Context, file: File): PendingIntent? =
    runCatching {
      val installIntent =
        Intent(Intent.ACTION_VIEW).apply {
          setDataAndType(
            FileProvider.getUriForFile(ctx, "${ctx.packageName}.FileProvider", file),
            "application/vnd.android.package-archive",
          )
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      PendingIntent.getActivity(
        ctx,
        0,
        installIntent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    }.getOrNull()

  @RequiresApi(Build.VERSION_CODES.BAKLAVA)
  private fun showDownloadCompleteModern(ctx: Context, version: String, file: File) {
    val pendingIntent = buildInstallPendingIntent(ctx, file) ?: return
    val builder =
      Notification.Builder(ctx, CHANNEL_ID)
        .setSmallIcon(R.drawable.updated)
        .setContentTitle(ctx.getString(R.string.update_ready))
        .setContentText(ctx.getString(R.string.tap_to_install_version, version))
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .setStyle(buildProgressStyle(100))
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setCategory(Notification.CATEGORY_STATUS)
        .setWhen(System.currentTimeMillis())

    setRequestPromotedOngoingSafely(builder, false)
    setShortCriticalTextSafely(builder, ctx.getString(R.string.done))

    safeNotify(builder.build())
  }

  private fun setShortCriticalTextSafely(builder: Notification.Builder, text: String) {
    try {
      val method =
        Notification.Builder::class.java.getMethod("setShortCriticalText", CharSequence::class.java)
      method.invoke(builder, text)
    } catch (_: Exception) {
      builder.extras.putCharSequence("android.shortCriticalText", text)
    }
  }

  private fun setRequestPromotedOngoingSafely(builder: Notification.Builder, promoted: Boolean) {
    builder.extras.putBoolean("android.requestPromotedOngoing", promoted)
    try {
      val methodNames =
        arrayOf("setRequestPromotedOngoing", "setPromotedOngoing", "setOngoingActivity")
      for (name in methodNames) {
        try {
          val method =
            Notification.Builder::class.java.getMethod(name, Boolean::class.javaPrimitiveType)
          method.invoke(builder, promoted)
          break
        } catch (_: Exception) {}
      }
    } catch (_: Exception) {}
  }

  private fun buildDownloadStartingLegacy(version: String, fileSize: String): Notification {
    val ctx = checkNotNull(appContext) { "DownloadNotificationManager not initialized" }
    return NotificationCompat.Builder(ctx, CHANNEL_ID)
      .setSmallIcon(echo.music.iad1tya.utils.IconUtils.getActiveNotificationIconRes(ctx))
      .setContentTitle(ctx.getString(R.string.downloading_update))
      .setContentText(ctx.getString(R.string.version_file_size, version, fileSize))
      .setProgress(100, 0, true)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setCategory(NotificationCompat.CATEGORY_PROGRESS)
      .build()
  }

  private fun buildDownloadProgressLegacy(progress: Int, version: String): Notification {
    val ctx = checkNotNull(appContext) { "DownloadNotificationManager not initialized" }
    return NotificationCompat.Builder(ctx, CHANNEL_ID)
      .setSmallIcon(echo.music.iad1tya.utils.IconUtils.getActiveNotificationIconRes(ctx))
      .setContentTitle(ctx.getString(R.string.downloading_update))
      .setContentText(ctx.getString(R.string.version_progress, version, progress))
      .setProgress(100, progress, false)
      .setOngoing(progress < 100)
      .setOnlyAlertOnce(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setCategory(NotificationCompat.CATEGORY_PROGRESS)
      .build()
  }

  private fun showDownloadCompleteLegacy(ctx: Context, version: String, file: File) {
    val pendingIntent = buildInstallPendingIntent(ctx, file) ?: return
    val notification =
      NotificationCompat.Builder(ctx, CHANNEL_ID)
        .setSmallIcon(R.drawable.updated)
        .setContentTitle(ctx.getString(R.string.update_ready))
        .setContentText(ctx.getString(R.string.tap_to_install_version, version))
        .setProgress(0, 0, false)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .build()

    safeNotify(notification)
  }
}
