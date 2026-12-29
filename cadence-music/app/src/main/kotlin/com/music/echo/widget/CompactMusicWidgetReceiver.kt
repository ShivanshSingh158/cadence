/** Metrolist Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package echo.music.iad1tya.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import echo.music.iad1tya.playback.MusicService
import timber.log.Timber

class CompactMusicWidgetReceiver : MusicWidgetReceiver() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    if (MusicService.isRunning) {
      val intent = Intent(context, MusicService::class.java).apply { action = ACTION_UPDATE_WIDGET }
      try {
        context.startService(intent)
      } catch (e: Exception) {
        Timber.tag("CompactWidget").w(e, "Failed to refresh running MusicService for compact widget")
        renderIdsAsync(context, appWidgetManager, appWidgetIds, isCompact = true, goAsync())
      }
    } else {
      renderIdsAsync(context, appWidgetManager, appWidgetIds, isCompact = true, goAsync())
    }
  }

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: android.os.Bundle,
  ) {
    if (MusicService.isRunning) {
      val intent = Intent(context, MusicService::class.java).apply { action = ACTION_UPDATE_WIDGET }
      try {
        context.startService(intent)
      } catch (e: Exception) {
        Timber.tag("CompactWidget").w(e, "Failed to refresh running MusicService on compact resize")
        renderIdsAsync(context, appWidgetManager, intArrayOf(appWidgetId), isCompact = true, goAsync())
      }
    } else {
      renderIdsAsync(context, appWidgetManager, intArrayOf(appWidgetId), isCompact = true, goAsync())
    }
  }
}
