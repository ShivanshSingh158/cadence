package echo.music.iad1tya.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.media3.exoplayer.offline.Download
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import timber.log.Timber

/**
 * Handles ExoDownloadService notification actions (Pause / Resume / Cancel pending) via an
 * explicit non-exported broadcast backed directly by [DownloadCoordinator] + [DownloadUtil]
 * (via Hilt EntryPoint), eliminating Android 12–16 background `startService()` failures and
 * keeping UI collection job state in sync immediately.
 */
class DownloadActionReceiver : BroadcastReceiver() {

  @EntryPoint
  @InstallIn(SingletonComponent::class)
  interface DownloadActionEntryPoint {
    fun downloadUtil(): DownloadUtil
    fun downloadCoordinator(): DownloadCoordinator
  }

  override fun onReceive(context: Context, intent: Intent?) {
    val action = intent?.action ?: return
    val entry =
      runCatching {
        EntryPointAccessors.fromApplication(
          context.applicationContext,
          DownloadActionEntryPoint::class.java,
        )
      }.getOrNull()

    if (entry != null) {
      val manager = entry.downloadUtil().downloadManager
      val coordinator = entry.downloadCoordinator()
      when (action) {
        ExoDownloadService.PAUSE_ALL_DOWNLOADS -> {
          coordinator.pauseAll()
          runCatching { manager.pauseDownloads() }
        }
        ExoDownloadService.RESUME_ALL_DOWNLOADS -> {
          coordinator.resumeAll()
          runCatching { manager.resumeDownloads() }
        }
        ExoDownloadService.REMOVE_ALL_PENDING_DOWNLOADS -> {
          val jobs = coordinator.jobs.value
          jobs.forEach { (id, job) ->
            coordinator.cancelPendingForCollection(id, job.songIds)
          }
          val toCancel =
            manager.currentDownloads
              .filter { it.state != Download.STATE_COMPLETED }
              .map { it.request.id }
          toCancel.forEach { id ->
            runCatching { manager.removeDownload(id) }
          }
        }
      }
      return
    }

    val service = ExoDownloadService.activeInstance?.get()
    if (service != null) {
      when (action) {
        ExoDownloadService.PAUSE_ALL_DOWNLOADS ->
          runCatching { service.getDownloadManager().pauseDownloads() }
        ExoDownloadService.RESUME_ALL_DOWNLOADS ->
          runCatching { service.getDownloadManager().resumeDownloads() }
        ExoDownloadService.REMOVE_ALL_PENDING_DOWNLOADS -> {
          service.getDownloadManager().currentDownloads
            .filter { it.state != Download.STATE_COMPLETED }
            .map { it.request.id }
            .forEach { id -> runCatching { service.getDownloadManager().removeDownload(id) } }
        }
      }
      return
    }
    Timber.tag("DownloadActionReceiver").w("Ignoring download action $action: EntryPoint & service unavailable")
  }
}
