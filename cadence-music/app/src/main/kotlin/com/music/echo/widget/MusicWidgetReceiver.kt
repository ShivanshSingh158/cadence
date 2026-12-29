/** Metrolist Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package echo.music.iad1tya.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import echo.music.iad1tya.MainActivity
import echo.music.iad1tya.R
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.playback.MusicService
import echo.music.iad1tya.playback.nextWidgetPlayState
import echo.music.iad1tya.playback.resolveWidgetIsPlaying
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import timber.log.Timber

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetDatabaseEntryPoint {
  fun database(): MusicDatabase
}

open class MusicWidgetReceiver : AppWidgetProvider() {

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
        Timber.tag(TAG).w(e, "Failed to refresh running MusicService for widget update")
        renderAllFromSnapshotAsync(context, goAsync())
      }
    } else {
      renderAllFromSnapshotAsync(context, goAsync())
    }
  }

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle,
  ) {
    super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    if (MusicService.isRunning) {
      val intent = Intent(context, MusicService::class.java).apply { action = ACTION_UPDATE_WIDGET }
      try {
        context.startService(intent)
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Failed to refresh running MusicService on widget resize")
        renderIdsAsync(context, appWidgetManager, intArrayOf(appWidgetId), isCompact = false, goAsync())
      }
    } else {
      renderIdsAsync(context, appWidgetManager, intArrayOf(appWidgetId), isCompact = false, goAsync())
    }
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)

    when (intent.action) {
      Intent.ACTION_BOOT_COMPLETED,
      Intent.ACTION_MY_PACKAGE_REPLACED -> {
        if (MusicService.isRunning) {
          runCatching {
            context.startService(
              Intent(context, MusicService::class.java).apply { action = ACTION_UPDATE_WIDGET },
            )
          }.onFailure {
            renderAllFromSnapshotAsync(context, goAsync())
          }
        } else {
          renderAllFromSnapshotAsync(context, goAsync())
        }
      }
      ACTION_PLAY_PAUSE,
      ACTION_LIKE,
      ACTION_NEXT,
      ACTION_PREVIOUS,
      ACTION_SHUFFLE,
      ACTION_REPEAT,
      ACTION_MUTE,
      ACTION_PLAY_TILE,
      ACTION_SKIP_TO_QUEUE_ITEM -> {
        val prefs = context.getSharedPreferences(SNAPSHOT_PREFS, Context.MODE_PRIVATE)
        val wasServiceRunning = MusicService.isRunning
        val persistedIsPlaying = prefs.getBoolean(KEY_IS_PLAYING, false)
        val prevEffectiveIsPlaying = wasServiceRunning && persistedIsPlaying
        var flippedOptimistically = false
        var optimisticTarget = prevEffectiveIsPlaying
        val startsPlayback =
          intent.action == ACTION_PLAY_PAUSE ||
            intent.action == ACTION_NEXT ||
            intent.action == ACTION_PREVIOUS ||
            intent.action == ACTION_PLAY_TILE ||
            intent.action == ACTION_SKIP_TO_QUEUE_ITEM
        if (intent.action == ACTION_PLAY_PAUSE) {
          val nextPlaying =
            nextWidgetPlayState(
              serviceRunning = wasServiceRunning,
              persistedIsPlaying = persistedIsPlaying,
            )
          optimisticTarget = nextPlaying
          prefs.edit().putBoolean(KEY_IS_PLAYING, nextPlaying).apply()
          flippedOptimistically = true
          renderAllFromSnapshotAsync(context, goAsync(), optimisticIsPlaying = nextPlaying)
        } else if (startsPlayback && !wasServiceRunning) {
          optimisticTarget = true
          prefs.edit().putBoolean(KEY_IS_PLAYING, true).apply()
          flippedOptimistically = true
          renderAllFromSnapshotAsync(context, goAsync(), optimisticIsPlaying = true)
        } else if (intent.action == ACTION_LIKE) {
          if (wasServiceRunning) {
            val nextLiked = !prefs.getBoolean(KEY_IS_LIKED, false)
            prefs.edit().putBoolean(KEY_IS_LIKED, nextLiked).apply()
            renderAllFromSnapshotAsync(context, goAsync(), optimisticIsLiked = nextLiked)
          } else {
            // Persist real like toggle directly into Room DB + durable LibrarySyncQueue even when stopped.
            val songId = prefs.getString(KEY_SONG_ID, null)?.takeIf { it.isNotBlank() }
            if (songId != null) {
              val pending = goAsync()
              val appCtx = context.applicationContext
              snapshotExecutor.execute {
                try {
                  val db =
                    EntryPointAccessors.fromApplication(appCtx, WidgetDatabaseEntryPoint::class.java)
                      .database()
                  val toggled =
                    runBlocking {
                      val existing = db.song(songId).firstOrNull()?.song ?: return@runBlocking null
                      val updated = existing.localToggleLike()
                      db.withTransaction { update(updated) }
                      updated.liked
                    }
                  if (toggled != null) {
                    echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                      context = appCtx,
                      kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_SONG,
                      targetId = songId,
                      desiredSaved = toggled,
                    )
                    prefs.edit().putBoolean(KEY_IS_LIKED, toggled).apply()
                    renderAllFromSnapshot(appCtx, optimisticIsLiked = toggled)
                  }
                } catch (e: Exception) {
                  Timber.tag(TAG).w(e, "Failed cold widget like toggle for songId=$songId")
                } finally {
                  pending.finish()
                }
              }
            }
            return
          }
        }

        val serviceIntent =
          Intent(context, MusicService::class.java).apply {
            action = intent.action
            putExtras(intent)
            if (startsPlayback) {
              putExtra(EXTRA_FROM_WIDGET_FGS, true)
            }
            if (intent.action == ACTION_PLAY_PAUSE && optimisticTarget && !wasServiceRunning) {
              putExtra(EXTRA_WIDGET_EXPECT_PLAY, true)
            }
          }
        try {
          if (wasServiceRunning) {
            context.startService(serviceIntent)
          } else if (startsPlayback) {
            ContextCompat.startForegroundService(context, serviceIntent)
          }
        } catch (e: Exception) {
          Timber.tag(TAG).e(e, "Failed to start MusicService for widget action=${intent.action}")
          if (flippedOptimistically) {
            val rollbackPlaying = if (wasServiceRunning) prevEffectiveIsPlaying else false
            prefs.edit().putBoolean(KEY_IS_PLAYING, rollbackPlaying).apply()
            val appCtx = context.applicationContext
            snapshotExecutor.execute {
              runCatching { renderAllFromSnapshot(appCtx, optimisticIsPlaying = rollbackPlaying) }
            }
          }
          val isFgsBlocked =
            (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
              e is android.app.ForegroundServiceStartNotAllowedException) ||
              e is SecurityException
          if (isFgsBlocked && startsPlayback) {
            postTapToResumeNotification(context)
          }
        }
      }
    }
  }

  companion object {
    private const val TAG = "MusicWidgetReceiver"
    const val ACTION_PLAY_PAUSE = "com.music.echo.widget.PLAY_PAUSE"
    const val ACTION_LIKE = "com.music.echo.widget.LIKE"
    const val ACTION_NEXT = "com.music.echo.widget.NEXT"
    const val ACTION_PREVIOUS = "com.music.echo.widget.PREVIOUS"
    const val ACTION_SHUFFLE = "com.music.echo.widget.SHUFFLE"
    const val ACTION_REPEAT = "com.music.echo.widget.REPEAT"
    const val ACTION_MUTE = "com.music.echo.widget.MUTE"
    const val ACTION_PLAY_TILE = "com.music.echo.widget.PLAY_TILE"
    const val ACTION_SKIP_TO_QUEUE_ITEM = "com.music.echo.widget.SKIP_TO_QUEUE_ITEM"
    const val ACTION_UPDATE_WIDGET = "com.music.echo.widget.UPDATE_WIDGET"
    const val EXTRA_QUEUE_INDEX = "extra_queue_index"
    const val EXTRA_FROM_WIDGET_FGS = "extra_from_widget_fgs"
    const val EXTRA_WIDGET_EXPECT_PLAY = "extra_widget_expect_play"

    const val SNAPSHOT_PREFS = "cadence_widget_snapshot"
    const val KEY_SONG_ID = "song_id"
    const val KEY_TITLE = "title"
    const val KEY_ARTIST = "artist"
    const val KEY_IS_PLAYING = "is_playing"
    const val KEY_IS_LIKED = "is_liked"
    const val KEY_PROGRESS = "progress"
    const val KEY_HAS_TILES = "has_tiles"
    const val KEY_CAN_PREV = "can_prev"
    const val KEY_CAN_NEXT = "can_next"

    // Widget Settings preferences
    const val SETTINGS_PREFS = "cadence_widget_settings"
    const val PREF_THEME_STYLE = "theme_style"
    const val PREF_PLAY_TILE_DIRECTLY = "play_tile_directly"
    const val PREF_SHOW_TILE_LABELS = "show_tile_labels"

    const val THEME_ADAPTIVE = "ADAPTIVE"
    const val THEME_OLED_BLACK = "OLED_BLACK"
    const val THEME_TRANSLUCENT_GLASS = "TRANSLUCENT_GLASS"
    const val THEME_MATERIAL_YOU = "MATERIAL_YOU"

    const val SNAP_BG_FILE = "bg.png"
    const val SNAP_BG_COMPACT_FILE = "bg_compact.png"
    const val SNAP_ART_FILE = "art.png"
    const val SNAP_PLAY_FILE = "btn_play.png"
    const val SNAP_PAUSE_FILE = "btn_pause.png"

    fun snapshotDir(context: Context): File =
      File(context.applicationContext.filesDir, "widget_snapshot").apply {
        if (!exists()) mkdirs()
      }

    fun getThemeStyle(context: Context): String =
      context.applicationContext
        .getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        .getString(PREF_THEME_STYLE, THEME_ADAPTIVE)
        ?: THEME_ADAPTIVE

    fun isPlayTileDirectly(context: Context): Boolean =
      context.applicationContext
        .getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        .getBoolean(PREF_PLAY_TILE_DIRECTLY, false)

    fun isShowTileLabels(context: Context): Boolean =
      context.applicationContext
        .getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        .getBoolean(PREF_SHOW_TILE_LABELS, true)

    internal val snapshotExecutor = Executors.newSingleThreadExecutor()

    fun renderAllFromSnapshotAsync(
      context: Context,
      pendingResult: PendingResult?,
      optimisticIsPlaying: Boolean? = null,
      optimisticIsLiked: Boolean? = null,
    ) {
      val appCtx = context.applicationContext
      snapshotExecutor.execute {
        try {
          renderAllFromSnapshot(
            context = appCtx,
            optimisticIsPlaying = optimisticIsPlaying,
            optimisticIsLiked = optimisticIsLiked,
          )
        } catch (e: Exception) {
          Timber.tag(TAG).w(e, "Failed async widget snapshot render")
        } finally {
          pendingResult?.finish()
        }
      }
    }

    fun renderIdsAsync(
      context: Context,
      appWidgetManager: AppWidgetManager,
      widgetIds: IntArray,
      isCompact: Boolean,
      pendingResult: PendingResult?,
    ) {
      val appCtx = context.applicationContext
      snapshotExecutor.execute {
        try {
          renderFromSnapshot(appCtx, appWidgetManager, widgetIds, isCompact = isCompact)
        } catch (e: Exception) {
          Timber.tag(TAG).w(e, "Failed async widget resize render")
        } finally {
          pendingResult?.finish()
        }
      }
    }

    /**
     * Synchronously persists `isPlaying = false` (optionally updating progress) and re-renders
     * all placed widgets from the saved snapshot so killing/stopping the service never leaves
     * a stuck Pause button behind. Safe to call during `onTaskRemoved()` / `onDestroy()`.
     */
    fun markStoppedAndRender(
      context: Context,
      progressOverride: Int? = null,
    ) {
      val appCtx = context.applicationContext
      runCatching {
        val editor =
          appCtx.getSharedPreferences(SNAPSHOT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IS_PLAYING, false)
        if (progressOverride != null) {
          editor.putInt(KEY_PROGRESS, progressOverride.coerceIn(0, 1000))
        }
        editor.apply()
        snapshotExecutor.execute {
          runCatching { renderAllFromSnapshot(appCtx, optimisticIsPlaying = false) }
            .onFailure { Timber.tag(TAG).w(it, "Failed async stopped widget refresh") }
        }
      }.onFailure {
        Timber.tag(TAG).w(it, "Failed stopped widget refresh dispatch")
      }
    }

    private fun decodeSnapshotBitmap(file: File, maxDimPx: Int): android.graphics.Bitmap? {
      if (!file.exists()) return null
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
      var sampleSize = 1
      val largest = maxOf(bounds.outWidth, bounds.outHeight)
      while (largest / (sampleSize * 2) >= maxDimPx) {
        sampleSize *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      return BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
    }

    fun renderAllFromSnapshot(
      context: Context,
      optimisticIsPlaying: Boolean? = null,
      optimisticIsLiked: Boolean? = null,
    ) {
      val mgr = AppWidgetManager.getInstance(context)
      val fullIds = mgr.getAppWidgetIds(ComponentName(context, MusicWidgetReceiver::class.java))
      if (fullIds.isNotEmpty()) {
        renderFromSnapshot(
          context = context,
          appWidgetManager = mgr,
          widgetIds = fullIds,
          isCompact = false,
          optimisticIsPlaying = optimisticIsPlaying,
          optimisticIsLiked = optimisticIsLiked,
        )
      }
      val compactIds =
        mgr.getAppWidgetIds(ComponentName(context, CompactMusicWidgetReceiver::class.java))
      if (compactIds.isNotEmpty()) {
        renderFromSnapshot(
          context = context,
          appWidgetManager = mgr,
          widgetIds = compactIds,
          isCompact = true,
          optimisticIsPlaying = optimisticIsPlaying,
          optimisticIsLiked = optimisticIsLiked,
        )
      }
    }

    fun renderFromSnapshot(
      context: Context,
      appWidgetManager: AppWidgetManager,
      widgetIds: IntArray,
      isCompact: Boolean,
      optimisticIsPlaying: Boolean? = null,
      optimisticIsLiked: Boolean? = null,
    ) {
      val prefs = context.getSharedPreferences(SNAPSHOT_PREFS, Context.MODE_PRIVATE)
      val title = prefs.getString(KEY_TITLE, null)
      val artist = prefs.getString(KEY_ARTIST, null)
      val persistedIsPlaying = prefs.getBoolean(KEY_IS_PLAYING, false)
      val serviceRunning = MusicService.isRunning
      val isPlaying =
        resolveWidgetIsPlaying(
          serviceRunning = serviceRunning,
          persistedIsPlaying = persistedIsPlaying,
          optimisticIsPlaying = optimisticIsPlaying,
        )
      if (!serviceRunning && optimisticIsPlaying == null && persistedIsPlaying) {
        prefs.edit().putBoolean(KEY_IS_PLAYING, false).apply()
      }
      val isLiked = optimisticIsLiked ?: prefs.getBoolean(KEY_IS_LIKED, false)
      val progress = prefs.getInt(KEY_PROGRESS, 0).coerceIn(0, 1000)
      val hasTiles = prefs.getBoolean(KEY_HAS_TILES, false)
      val canPrev = prefs.getBoolean(KEY_CAN_PREV, false)
      val canNext = prefs.getBoolean(KEY_CAN_NEXT, false)

      val layoutRes =
        if (isCompact) R.layout.widget_music_player_compact else R.layout.widget_music_player
      val snapDir = snapshotDir(context)

      // Decode snapshot bitmaps ONCE, then bind independent RemoteViews per widget instance
      val bgFile = File(snapDir, if (isCompact) SNAP_BG_COMPACT_FILE else SNAP_BG_FILE)
      val fallbackBgFile = File(snapDir, SNAP_BG_FILE)
      val resolvedBg = if (bgFile.exists()) bgFile else fallbackBgFile
      val bgBitmap = decodeSnapshotBitmap(resolvedBg, maxDimPx = 512)
      val artBitmap = decodeSnapshotBitmap(File(snapDir, SNAP_ART_FILE), maxDimPx = 256)
      val btnFile = File(snapDir, if (isPlaying) SNAP_PAUSE_FILE else SNAP_PLAY_FILE)
      val btnBitmap = decodeSnapshotBitmap(btnFile, maxDimPx = 128)
      val logoRes = echo.music.iad1tya.utils.IconUtils.getActiveWidgetLogoRes(context)

      val openPlayerIntent =
        PendingIntent.getActivity(
          context,
          100,
          Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_NOW_PLAYING
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
          },
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      val tileIds =
        intArrayOf(
          R.id.widget_tile_0,
          R.id.widget_tile_1,
          R.id.widget_tile_2,
          R.id.widget_tile_3,
          R.id.widget_tile_4,
        )
      val tileBitmaps =
        if (!isCompact) {
          Array(tileIds.size) { i ->
            decodeSnapshotBitmap(File(snapDir, "tile_$i.png"), maxDimPx = 256)
          }
        } else {
          emptyArray()
        }
      val restoredTileCount = tileBitmaps.count { it != null }
      val effectiveHasTiles = hasTiles && restoredTileCount > 0

      widgetIds.forEach { id ->
        val views = RemoteViews(context.packageName, layoutRes)
        bgBitmap?.let { views.setImageViewBitmap(R.id.widget_adaptive_bg, it) }
        if (artBitmap != null) {
          views.setImageViewBitmap(R.id.widget_album_art, artBitmap)
        } else {
          views.setImageViewResource(R.id.widget_album_art, R.drawable.ic_widget_soundwave_logo)
        }
        if (!title.isNullOrBlank()) {
          views.setTextViewText(R.id.widget_song_title, title)
        }
        if (!artist.isNullOrBlank()) {
          views.setTextViewText(R.id.widget_artist_name, artist)
        }
        if (btnBitmap != null) {
          views.setImageViewBitmap(R.id.widget_play_pause_button, btnBitmap)
        } else {
          views.setImageViewResource(
            R.id.widget_play_pause_button,
            if (isPlaying) R.drawable.ic_widget_pause_circle else R.drawable.ic_widget_play_circle,
          )
        }
        views.setContentDescription(
          R.id.widget_play_pause_button,
          context.getString(if (isPlaying) R.string.pause else R.string.play),
        )
        views.setImageViewResource(
          R.id.widget_like_button,
          if (isLiked) R.drawable.ic_widget_heart_filled_clean else R.drawable.ic_widget_heart_clean,
        )
        views.setInt(R.id.widget_like_button, "setColorFilter", if (isLiked) 0xFF1DB954.toInt() else 0xFFFFFFFF.toInt())
        views.setProgressBar(R.id.widget_progress_bar, 1000, progress, false)
        views.setInt(R.id.widget_prev_button, "setImageAlpha", if (canPrev) 255 else 100)
        views.setInt(R.id.widget_next_button, "setImageAlpha", if (canNext) 255 else 100)

        views.setOnClickPendingIntent(R.id.widget_album_art, openPlayerIntent)
        views.setOnClickPendingIntent(R.id.widget_meta_container, openPlayerIntent)
        if (!isCompact) {
          views.setImageViewResource(R.id.widget_app_logo, logoRes)
          views.setOnClickPendingIntent(R.id.widget_app_logo, openPlayerIntent)
        }
        views.setOnClickPendingIntent(
          R.id.widget_prev_button,
          if (canPrev) broadcastIntent(context, ACTION_PREVIOUS, 101) else null,
        )
        views.setOnClickPendingIntent(R.id.widget_play_pause_button, broadcastIntent(context, ACTION_PLAY_PAUSE, 102))
        views.setOnClickPendingIntent(
          R.id.widget_next_button,
          if (canNext) broadcastIntent(context, ACTION_NEXT, 103) else null,
        )
        views.setOnClickPendingIntent(R.id.widget_like_button, broadcastIntent(context, ACTION_LIKE, 104))

        if (!isCompact) {
          val options = appWidgetManager.getAppWidgetOptions(id)
          val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 174)
          val showQuickRow = effectiveHasTiles && minHeightDp >= 120
          val showLargeThreeTiles = minHeightDp >= 190
          views.setViewVisibility(
            R.id.widget_quick_row,
            if (showQuickRow) View.VISIBLE else View.GONE,
          )
          if (showQuickRow) {
            for (i in tileIds.indices) {
              val bmp = tileBitmaps.getOrNull(i)
              val hiddenForLarge = showLargeThreeTiles && i >= 3
              if (bmp == null || hiddenForLarge) {
                views.setViewVisibility(tileIds[i], View.GONE)
                continue
              }
              views.setViewVisibility(tileIds[i], View.VISIBLE)
              views.setImageViewBitmap(tileIds[i], bmp)
              val tileType = prefs.getString("tile_${i}_type", null)
              val tileId = prefs.getString("tile_${i}_id", null)
              val tileTitle = prefs.getString("tile_${i}_title", null)
              val tileCover = prefs.getString("tile_${i}_cover", null).orEmpty()
              if (!tileTitle.isNullOrBlank()) {
                views.setContentDescription(tileIds[i], tileTitle)
              }
              if (!tileType.isNullOrBlank() && !tileId.isNullOrBlank()) {
                val requiresAppLaunch =
                  tileType == EchoMusicWidgetManager.TARGET_PLAYLIST_ONLINE ||
                    tileType == EchoMusicWidgetManager.TARGET_SPOTIFY_PLAYLIST
                val tileIntent =
                  if (isPlayTileDirectly(context) && !requiresAppLaunch) {
                    PendingIntent.getBroadcast(
                      context,
                      200 + i,
                      Intent(context, MusicWidgetReceiver::class.java).apply {
                        action = ACTION_PLAY_TILE
                        putExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_TYPE, tileType)
                        putExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_ID, tileId)
                        putExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_TITLE, tileTitle.orEmpty())
                        putExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_COVER, tileCover)
                      },
                      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                  } else {
                    PendingIntent.getActivity(
                      context,
                      200 + i,
                      Intent(context, MainActivity::class.java).apply {
                        action = EchoMusicWidgetManager.ACTION_OPEN_WIDGET_TARGET
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_TYPE, tileType)
                        putExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_ID, tileId)
                        putExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_TITLE, tileTitle.orEmpty())
                        putExtra(EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_COVER, tileCover)
                      },
                      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                  }
                views.setOnClickPendingIntent(tileIds[i], tileIntent)
              }
            }
          }
        }
        appWidgetManager.updateAppWidget(id, views)
      }
    }

    private fun broadcastIntent(context: Context, action: String, requestCode: Int): PendingIntent =
      PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, MusicWidgetReceiver::class.java).apply { this.action = action },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    private fun postTapToResumeNotification(context: Context) {
      runCatching {
        if (
          android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
              context,
              android.Manifest.permission.POST_NOTIFICATIONS,
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
          return
        }
        echo.music.iad1tya.playback.CadenceNotificationChannels.init(context)
        val nm =
          context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            ?: return
        val openPending =
          PendingIntent.getActivity(
            context,
            199,
            Intent(context, MainActivity::class.java).apply {
              action = MainActivity.ACTION_NOW_PLAYING
              flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
        val notif =
          androidx.core.app.NotificationCompat.Builder(context, MusicService.CHANNEL_ID)
            .setSmallIcon(echo.music.iad1tya.utils.IconUtils.getActiveNotificationIconRes(context))
            .setContentTitle(echo.music.iad1tya.utils.IconUtils.getActiveAppName(context))
            .setContentText("Tap to resume playback")
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
            .build()
        nm.notify(MusicService.NOTIFICATION_ID, notif)
      }
    }
  }
}
