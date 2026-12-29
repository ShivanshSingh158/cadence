package echo.music.iad1tya.playback

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import androidx.media3.common.util.NotificationUtil
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.PlatformScheduler
import androidx.media3.exoplayer.scheduler.Scheduler
import dagger.hilt.android.AndroidEntryPoint
import echo.music.iad1tya.R
import javax.inject.Inject

@AndroidEntryPoint
class ExoDownloadService :
  DownloadService(NOTIFICATION_ID, 1000L, CHANNEL_ID, R.string.downloading, 0) {
  @Inject lateinit var downloadUtil: DownloadUtil

  override fun onCreate() {
    super.onCreate()
    activeInstance = java.lang.ref.WeakReference(this)
  }

  override fun onDestroy() {
    activeInstance = null
    super.onDestroy()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      REMOVE_ALL_PENDING_DOWNLOADS -> {
        // SAFE Cancel: remove ONLY non-completed downloads — never wipe already-finished offline songs!
        val toCancel =
          downloadManager.currentDownloads
            .filter { it.state != Download.STATE_COMPLETED }
            .map { it.request.id }
        toCancel.forEach { id ->
          runCatching { downloadManager.removeDownload(id) }
        }
      }
      PAUSE_ALL_DOWNLOADS -> {
        runCatching { downloadManager.pauseDownloads() }
      }
      RESUME_ALL_DOWNLOADS -> {
        runCatching { downloadManager.resumeDownloads() }
      }
    }
    return super.onStartCommand(intent, flags, startId)
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    // Android 15+ dataSync FGS timeout: pause cleanly without losing progress and stop self.
    runCatching { downloadManager.pauseDownloads() }
    runCatching { stopForeground(STOP_FOREGROUND_DETACH) }
    stopSelf()
  }

  public override fun getDownloadManager() = downloadUtil.downloadManager

  override fun getScheduler(): Scheduler = PlatformScheduler(this, JOB_ID)

  override fun getForegroundNotification(
    downloads: MutableList<Download>,
    notMetRequirements: Int,
  ): Notification {
    val active = downloads.filter { it.state != Download.STATE_COMPLETED }
    val message =
      if (active.size == 1) DownloadUtil.decodeDownloadTitle(active[0].request.data)
      else resources.getQuantityString(R.plurals.n_song, active.size.coerceAtLeast(1), active.size.coerceAtLeast(1))

    val isPaused = downloadManager.downloadsPaused
    val toggleAction =
      if (isPaused) {
        Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.play),
            getString(R.string.play),
            PendingIntent.getBroadcast(
              this,
              1,
              Intent(this, DownloadActionReceiver::class.java).setAction(RESUME_ALL_DOWNLOADS),
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
          )
          .build()
      } else {
        Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.pause),
            getString(R.string.pause),
            PendingIntent.getBroadcast(
              this,
              2,
              Intent(this, DownloadActionReceiver::class.java).setAction(PAUSE_ALL_DOWNLOADS),
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
          )
          .build()
      }

    return Notification.Builder.recoverBuilder(
        this,
        downloadUtil.downloadNotificationHelper.buildProgressNotification(
          this,
          R.drawable.download,
          null,
          message,
          downloads,
          notMetRequirements,
        ),
      )
      .addAction(toggleAction)
      .addAction(
        Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.close),
            "Cancel pending",
            PendingIntent.getBroadcast(
              this,
              0,
              Intent(this, DownloadActionReceiver::class.java).setAction(REMOVE_ALL_PENDING_DOWNLOADS),
              PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
          )
          .build(),
      )
      .build()
  }

  class TerminalStateNotificationHelper(
    private val context: Context,
    private val notificationHelper: DownloadNotificationHelper,
    private var nextNotificationId: Int,
  ) : DownloadManager.Listener {
    override fun onDownloadChanged(
      downloadManager: DownloadManager,
      download: Download,
      finalException: Exception?,
    ) {
      if (download.state == Download.STATE_FAILED) {
        val notification =
          notificationHelper.buildDownloadFailedNotification(
            context,
            R.drawable.error,
            null,
            DownloadUtil.decodeDownloadTitle(download.request.data),
          )
        NotificationUtil.setNotification(context, nextNotificationId++, notification)
      }
    }
  }

  companion object {
    @Volatile var activeInstance: java.lang.ref.WeakReference<ExoDownloadService>? = null
    const val CHANNEL_ID = "download"
    const val NOTIFICATION_ID = 1
    const val JOB_ID = 1
    const val REMOVE_ALL_PENDING_DOWNLOADS = "REMOVE_ALL_PENDING_DOWNLOADS"
    const val PAUSE_ALL_DOWNLOADS = "PAUSE_ALL_DOWNLOADS"
    const val RESUME_ALL_DOWNLOADS = "RESUME_ALL_DOWNLOADS"
  }
}
