/** Metrolist Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package echo.music.iad1tya.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.MainActivity
import echo.music.iad1tya.R
import echo.music.iad1tya.db.MusicDatabase
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

data class WidgetQueueItem(
  val index: Int,
  val title: String,
  val artist: String,
  val isCurrent: Boolean,
)

internal data class WidgetTrackDisplay(
  val title: String,
  val artist: String,
  val artworkUri: String?,
)

internal fun resolveWidgetTrackDisplay(
  songTitle: String?,
  songArtist: String?,
  songThumbnailUrl: String?,
  metadataTitle: String?,
  metadataArtist: String?,
  metadataThumbnailUrl: String?,
  fallbackTitle: String,
  fallbackArtist: String,
): WidgetTrackDisplay {
  val title =
    songTitle?.takeIf { it.isNotBlank() } ?: metadataTitle?.takeIf { it.isNotBlank() } ?: fallbackTitle
  val artist =
    songArtist?.takeIf { it.isNotBlank() } ?: metadataArtist?.takeIf { it.isNotBlank() } ?: fallbackArtist
  val artworkUri =
    songThumbnailUrl?.takeIf { it.isNotBlank() } ?: metadataThumbnailUrl?.takeIf { it.isNotBlank() }
  return WidgetTrackDisplay(title = title, artist = artist, artworkUri = artworkUri)
}

private data class QuickTile(
  val key: String,
  val targetType: String,
  val targetId: String,
  val title: String,
  val thumbnailUrl: String?,
  val isCircle: Boolean = false,
  val isLikedCard: Boolean = false,
)

private data class ContentSignature(
  val songId: String,
  val title: String,
  val artist: String,
  val artworkUri: String?,
  val isPlaying: Boolean,
  val isLiked: Boolean,
  val themeStyle: String,
  val showLabels: Boolean,
  val playTileDirectly: Boolean,
  val tileKeys: List<String>,
  val sizeBuckets: List<Pair<Int, String>>,
  val canPrev: Boolean,
  val canNext: Boolean,
  val logoRes: Int,
)

@Singleton
class EchoMusicWidgetManager
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
) {
  private val imageLoader
    get() = context.imageLoader

  // Caches to prevent reloading artwork / regenerating gradients on every tick
  @Volatile private var cachedArtworkUri: String? = null
  @Volatile private var cachedThemeStyle: String? = null
  @Volatile private var cachedRoundedArt: Bitmap? = null
  @Volatile private var cachedBaseColor: Int = DEFAULT_BG_COLOR
  @Volatile private var cachedBgBitmap: Bitmap? = null
  @Volatile private var cachedCompactBgBitmap: Bitmap? = null
  @Volatile private var cachedPlayBitmap: Bitmap? = null
  @Volatile private var cachedPauseBitmap: Bitmap? = null

  init {
    echo.music.iad1tya.utils.DevicePerformanceGovernor.registerTrimListener {
      tileBitmapCache.evictAll()
      cachedRoundedArt = null
      cachedBgBitmap = null
      cachedCompactBgBitmap = null
      cachedPlayBitmap = null
      cachedPauseBitmap = null
      cachedArtworkUri = null
      lastContentSignature = null
    }
  }

  private val tileBitmapCache =
    object : android.util.LruCache<String, Bitmap>(3 * 1024 * 1024) {
      override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
  @Volatile private var cachedTiles: List<QuickTile> = emptyList()
  @Volatile private var lastTilesRefreshMs: Long = 0L
  @Volatile private var lastContentSignature: ContentSignature? = null
  @Volatile private var lastProgressBucket: Int = -1
  @Volatile private var lastSavedTileKeys: List<String>? = null
  @Volatile private var lastSavedTileLabels: Boolean? = null
  @Volatile private var lastSavedIsPlaying: Boolean? = null
  private val updateMutex = Mutex()

  fun invalidateCache() {
    lastContentSignature = null
    lastProgressBucket = -1
    cachedThemeStyle = null
    lastSavedTileKeys = null
    lastSavedTileLabels = null
    lastSavedIsPlaying = null
    tileBitmapCache.evictAll()
    lastTilesRefreshMs = 0L
  }

  suspend fun updateWidgets(
    songId: String = "",
    title: String,
    artist: String,
    artworkUri: String?,
    isPlaying: Boolean,
    isLiked: Boolean,
    duration: Long = 0,
    currentPosition: Long = 0,
    isShuffle: Boolean = false,
    repeatMode: Int = 0,
    isMuted: Boolean = false,
    queueItems: List<WidgetQueueItem> = emptyList(),
    skipUnchangedAdaptive: Boolean = false,
    canPrev: Boolean = true,
    canNext: Boolean = true,
  ) =
    withContext(Dispatchers.IO) {
      updateMutex.withLock {
    val appWidgetManager = AppWidgetManager.getInstance(context)
    val fullIds = appWidgetManager.getAppWidgetIds(ComponentName(context, MusicWidgetReceiver::class.java))
    val compactIds = appWidgetManager.getAppWidgetIds(ComponentName(context, CompactMusicWidgetReceiver::class.java))
    if (fullIds.isEmpty() && compactIds.isEmpty()) return@withLock

    val themeStyle = MusicWidgetReceiver.getThemeStyle(context)
    val showTileLabels = MusicWidgetReceiver.isShowTileLabels(context)
    val playTileDirectly = MusicWidgetReceiver.isPlayTileDirectly(context)
    val logoRes = echo.music.iad1tya.utils.IconUtils.getActiveWidgetLogoRes(context)
    val progress =
      if (duration > 0L) ((currentPosition.coerceIn(0L, duration) * 1000L) / duration).toInt().coerceIn(0, 1000)
      else 0
    val progressBucket = progress / 5

    val now = System.currentTimeMillis()
    val tiles =
      if (fullIds.isNotEmpty() && (cachedTiles.isEmpty() || now - lastTilesRefreshMs >= TILES_REFRESH_INTERVAL_MS)) {
        loadRecentQuickTiles().also {
          cachedTiles = it
          lastTilesRefreshMs = now
        }
      } else {
        cachedTiles
      }

    val sizeBuckets =
      fullIds.map { id ->
        val minH = appWidgetManager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 174)
        id to "${minH >= 120}_${minH >= 190}"
      } + compactIds.map { it to "compact" }
    val tileKeys = tiles.map { it.key }
    val contentSignature =
      ContentSignature(
        songId = songId,
        title = title,
        artist = artist,
        artworkUri = artworkUri,
        isPlaying = isPlaying,
        isLiked = isLiked,
        themeStyle = themeStyle,
        showLabels = showTileLabels,
        playTileDirectly = playTileDirectly,
        tileKeys = tileKeys,
        sizeBuckets = sizeBuckets,
        canPrev = canPrev,
        canNext = canNext,
        logoRes = logoRes,
      )

    if (skipUnchangedAdaptive && contentSignature == lastContentSignature) {
      if (progressBucket == lastProgressBucket) return@withLock
      // Lightweight progress-only IPC update: zero PNG disk writes, zero bitmap serialization.
      val fullProgressViews =
        android.widget.RemoteViews(context.packageName, R.layout.widget_music_player).apply {
          setProgressBar(R.id.widget_progress_bar, 1000, progress, false)
        }
      fullIds.forEach { id -> appWidgetManager.partiallyUpdateAppWidget(id, fullProgressViews) }
      val compactProgressViews =
        android.widget.RemoteViews(context.packageName, R.layout.widget_music_player_compact).apply {
          setProgressBar(R.id.widget_progress_bar, 1000, progress, false)
        }
      compactIds.forEach { id -> appWidgetManager.partiallyUpdateAppWidget(id, compactProgressViews) }
      lastProgressBucket = progressBucket
      context.getSharedPreferences(MusicWidgetReceiver.SNAPSHOT_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putInt(MusicWidgetReceiver.KEY_PROGRESS, progress)
        .apply()
      return@withLock
    }

    // Update cached artwork, adaptive background & snapshot PNGs ONLY when art or theme changed
    val artOrThemeChanged =
      artworkUri != cachedArtworkUri || themeStyle != cachedThemeStyle || cachedBgBitmap == null
    if (artOrThemeChanged) {
      val rawArt = artworkUri?.let { loadBitmap(it, 320) }
      val baseColor = resolveThemeBaseColor(themeStyle, rawArt)
      cachedArtworkUri = artworkUri
      cachedThemeStyle = themeStyle
      cachedBaseColor = baseColor
      cachedRoundedArt = rawArt?.let { cropRoundedBitmap(it, cornerFraction = 0.14f, sizePx = 160) }
      // Keep full-widget RemoteViews comfortably under Android's ~1 MB Binder transaction limit
      // while preserving alpha rounded corners and translucent glass rendering.
      cachedBgBitmap = renderThemedBackground(themeStyle, baseColor, width = 480, height = 255, radius = 42f)
      cachedCompactBgBitmap = renderThemedBackground(themeStyle, baseColor, width = 480, height = 105, radius = 30f)
      val playTint = if (themeStyle == MusicWidgetReceiver.THEME_OLED_BLACK) 0xFF0A0A0A.toInt() else darken(baseColor, 0.78f)
      cachedPlayBitmap = renderPlayPauseButton(isPlaying = false, iconTint = playTint)
      cachedPauseBitmap = renderPlayPauseButton(isPlaying = true, iconTint = playTint)

      val snapDir = MusicWidgetReceiver.snapshotDir(context)
      cachedBgBitmap?.let { saveSnapshotBitmap(snapDir, MusicWidgetReceiver.SNAP_BG_FILE, it) }
      cachedCompactBgBitmap?.let { saveSnapshotBitmap(snapDir, MusicWidgetReceiver.SNAP_BG_COMPACT_FILE, it) }
      if (cachedRoundedArt != null) {
        saveSnapshotBitmap(snapDir, MusicWidgetReceiver.SNAP_ART_FILE, cachedRoundedArt!!)
      } else {
        java.io.File(snapDir, MusicWidgetReceiver.SNAP_ART_FILE).delete()
      }
      cachedPlayBitmap?.let { saveSnapshotBitmap(snapDir, MusicWidgetReceiver.SNAP_PLAY_FILE, it) }
      cachedPauseBitmap?.let { saveSnapshotBitmap(snapDir, MusicWidgetReceiver.SNAP_PAUSE_FILE, it) }
    }

    val snapDir = MusicWidgetReceiver.snapshotDir(context)
    val shouldSaveTiles = tileKeys != lastSavedTileKeys || showTileLabels != lastSavedTileLabels

    fun bindCommonViews(views: android.widget.RemoteViews, isCompact: Boolean) {
      val bg = if (isCompact) cachedCompactBgBitmap ?: cachedBgBitmap else cachedBgBitmap
      bg?.let { views.setImageViewBitmap(R.id.widget_adaptive_bg, it) }

      views.setTextViewText(R.id.widget_song_title, title.ifBlank { context.getString(R.string.not_playing) })
      views.setTextViewText(
        R.id.widget_artist_name,
        artist.ifBlank { context.getString(R.string.choose_something_below) },
      )

      val artBitmap = cachedRoundedArt
      if (artBitmap != null) {
        views.setImageViewBitmap(R.id.widget_album_art, artBitmap)
      } else {
        views.setImageViewResource(R.id.widget_album_art, R.drawable.ic_widget_soundwave_logo)
      }

      val buttonBitmap = if (isPlaying) cachedPauseBitmap else cachedPlayBitmap
      if (buttonBitmap != null) {
        views.setImageViewBitmap(R.id.widget_play_pause_button, buttonBitmap)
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

      // Like heart state
      views.setImageViewResource(
        R.id.widget_like_button,
        if (isLiked) R.drawable.ic_widget_heart_filled_clean else R.drawable.ic_widget_heart_clean,
      )
      views.setInt(R.id.widget_like_button, "setColorFilter", if (isLiked) 0xFF1DB954.toInt() else 0xFFFFFFFF.toInt())

      // Progress bar
      views.setProgressBar(R.id.widget_progress_bar, 1000, progress, false)

      val openPlayerIntent = createOpenPlayerPendingIntent()
      views.setOnClickPendingIntent(R.id.widget_album_art, openPlayerIntent)
      views.setOnClickPendingIntent(R.id.widget_meta_container, openPlayerIntent)
      if (!isCompact) {
        views.setImageViewResource(R.id.widget_app_logo, logoRes)
        views.setOnClickPendingIntent(R.id.widget_app_logo, openPlayerIntent)
      }

      views.setInt(R.id.widget_prev_button, "setImageAlpha", if (canPrev) 255 else 100)
      views.setInt(R.id.widget_next_button, "setImageAlpha", if (canNext) 255 else 100)
      views.setOnClickPendingIntent(
        R.id.widget_prev_button,
        if (canPrev) createBroadcastPendingIntent(MusicWidgetReceiver.ACTION_PREVIOUS, 101) else null,
      )
      views.setOnClickPendingIntent(
        R.id.widget_play_pause_button,
        createBroadcastPendingIntent(MusicWidgetReceiver.ACTION_PLAY_PAUSE, 102),
      )
      views.setOnClickPendingIntent(
        R.id.widget_next_button,
        if (canNext) createBroadcastPendingIntent(MusicWidgetReceiver.ACTION_NEXT, 103) else null,
      )
      views.setOnClickPendingIntent(
        R.id.widget_like_button,
        createBroadcastPendingIntent(MusicWidgetReceiver.ACTION_LIKE, 104),
      )
    }

    if (fullIds.isNotEmpty()) {
      val tileIds =
        intArrayOf(
          R.id.widget_tile_0,
          R.id.widget_tile_1,
          R.id.widget_tile_2,
          R.id.widget_tile_3,
          R.id.widget_tile_4,
        )
      val tileBitmaps =
        if (tiles.isNotEmpty()) {
          tiles.mapIndexed { i, tile ->
            val bitmap = getTileBitmap(tile, showTileLabels)
            if (shouldSaveTiles) saveSnapshotBitmap(snapDir, "tile_$i.png", bitmap)
            bitmap
          }
        } else {
          emptyList()
        }
      if (shouldSaveTiles) {
        for (i in tiles.size until 5) {
          java.io.File(snapDir, "tile_$i.png").delete()
        }
        lastSavedTileKeys = tileKeys
        lastSavedTileLabels = showTileLabels
      }

      // Build an independent RemoteViews per widget instance so resizing one never mutates another.
      fullIds.forEach { id ->
        val views = android.widget.RemoteViews(context.packageName, R.layout.widget_music_player)
        bindCommonViews(views, isCompact = false)
        val options = appWidgetManager.getAppWidgetOptions(id)
        val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 174)
        val showQuickRow = tiles.isNotEmpty() && minHeightDp >= 120
        val showLargeThreeTiles = minHeightDp >= 190
        views.setViewVisibility(
          R.id.widget_quick_row,
          if (showQuickRow) android.view.View.VISIBLE else android.view.View.GONE,
        )
        if (showQuickRow) {
          for (i in tileIds.indices) {
            val tile = tiles.getOrNull(i)
            val bitmap = tileBitmaps.getOrNull(i)
            val hiddenForLarge = showLargeThreeTiles && i >= 3
            if (tile == null || bitmap == null || hiddenForLarge) {
              views.setViewVisibility(tileIds[i], android.view.View.GONE)
              continue
            }
            views.setViewVisibility(tileIds[i], android.view.View.VISIBLE)
            views.setImageViewBitmap(tileIds[i], bitmap)
            views.setContentDescription(tileIds[i], tile.title)
            views.setOnClickPendingIntent(
              tileIds[i],
              createOpenTargetPendingIntent(tile, requestCode = 200 + i),
            )
          }
        }
        appWidgetManager.updateAppWidget(id, views)
      }
    }

    if (compactIds.isNotEmpty()) {
      val compactViews = android.widget.RemoteViews(context.packageName, R.layout.widget_music_player_compact)
      bindCommonViews(compactViews, isCompact = true)
      compactIds.forEach { id -> appWidgetManager.updateAppWidget(id, compactViews) }
    }

    lastContentSignature = contentSignature
    lastProgressBucket = progressBucket
    val prefsEditor =
      context.getSharedPreferences(MusicWidgetReceiver.SNAPSHOT_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(MusicWidgetReceiver.KEY_SONG_ID, songId)
        .putString(MusicWidgetReceiver.KEY_TITLE, title)
        .putString(MusicWidgetReceiver.KEY_ARTIST, artist)
        .putBoolean(MusicWidgetReceiver.KEY_IS_PLAYING, isPlaying)
        .putBoolean(MusicWidgetReceiver.KEY_IS_LIKED, isLiked)
        .putInt(MusicWidgetReceiver.KEY_PROGRESS, progress)
        .putBoolean(MusicWidgetReceiver.KEY_HAS_TILES, tiles.isNotEmpty())
        .putBoolean(MusicWidgetReceiver.KEY_CAN_PREV, canPrev)
        .putBoolean(MusicWidgetReceiver.KEY_CAN_NEXT, canNext)
    for (i in 0 until 5) {
      val tile = tiles.getOrNull(i)
      if (tile != null) {
        prefsEditor.putString("tile_${i}_type", tile.targetType)
        prefsEditor.putString("tile_${i}_id", tile.targetId)
        prefsEditor.putString("tile_${i}_title", tile.title)
        prefsEditor.putString("tile_${i}_cover", tile.thumbnailUrl.orEmpty())
      } else {
        prefsEditor.remove("tile_${i}_type").remove("tile_${i}_id").remove("tile_${i}_title").remove("tile_${i}_cover")
      }
    }
    prefsEditor.apply()
    lastSavedIsPlaying = isPlaying
    }
  }

  private suspend fun loadRecentQuickTiles(): List<QuickTile> =
    withContext(Dispatchers.IO) {
      // Mirror the exact top 5 tiles from HomeViewModel's unified 2x4 quickTiles grid when available
      val synced = readSyncedHomeTiles(context)
      if (synced.isNotEmpty()) {
        return@withContext synced.take(5)
      }
      try {
        val now = System.currentTimeMillis()
        val thirtyDaysAgo = now - 30L * 24 * 60 * 60 * 1000L

        val recentAlbums =
          database.mostPlayedAlbums(thirtyDaysAgo, limit = 4, toTimeStamp = now).first()
            .ifEmpty { database.mostPlayedAlbums(0L, limit = 4, toTimeStamp = now).first() }

        val recentArtists =
          database.mostPlayedArtists(thirtyDaysAgo, limit = 4, toTimeStamp = now).first()
            .ifEmpty { database.mostPlayedArtists(0L, limit = 4, toTimeStamp = now).first() }

        val playlists =
          database.playlistsByUpdatedDateAsc().first().asReversed().take(5)

        val likedCount = database.likedSongsCount().first()
        val downloaded = database.downloadedSongsByCreateDateAsc().first()
        val topSongs = database.mostPlayedSongs(0L, limit = 10).first()

        val albumTiles =
          recentAlbums.map {
            QuickTile(
              key = "album:${it.id}",
              targetType = TARGET_ALBUM,
              targetId = it.id,
              title = it.album.title,
              thumbnailUrl = it.album.thumbnailUrl,
              isCircle = false,
            )
          }

        val artistTiles =
          recentArtists.map {
            QuickTile(
              key = "artist:${it.id}",
              targetType = TARGET_ARTIST,
              targetId = it.id,
              title = it.artist.name,
              thumbnailUrl = it.artist.thumbnailUrl,
              isCircle = true,
            )
          }

        val playlistTiles =
          playlists
            .filterNot { p ->
              val bId = p.playlist.browseId.orEmpty()
              bId.startsWith("UC") ||
                p.id.startsWith("UC") ||
                bId.startsWith("MPSP") ||
                bId.startsWith("MPED") ||
                p.id == echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID ||
                bId == "SE" ||
                bId == "RDPN"
            }
            .map { p ->
              val bId = p.playlist.browseId.orEmpty()
              val isSpotify =
                p.id.startsWith("SP_") || p.id.startsWith("sp_pl_") || bId.startsWith("spotify:")
              when {
                isSpotify -> {
                  val rawId =
                    when {
                      bId.startsWith("spotify:") -> bId.removePrefix("spotify:")
                      p.id.startsWith("SP_") -> p.id.removePrefix("SP_")
                      else -> p.id.removePrefix("sp_pl_")
                    }
                  QuickTile(
                    key = "pl_spotify:$rawId",
                    targetType = TARGET_SPOTIFY_PLAYLIST,
                    targetId = rawId,
                    title = p.playlist.name,
                    thumbnailUrl = p.playlist.thumbnailUrl ?: p.thumbnails.firstOrNull(),
                    isCircle = false,
                  )
                }
                bId.isNotBlank() && !p.playlist.isLocal ->
                  QuickTile(
                    key = "pl_online:$bId",
                    targetType = TARGET_PLAYLIST_ONLINE,
                    targetId = bId,
                    title = p.playlist.name,
                    thumbnailUrl = p.playlist.thumbnailUrl ?: p.thumbnails.firstOrNull(),
                    isCircle = false,
                  )
                else ->
                  QuickTile(
                    key = "pl_local:${p.playlist.id}",
                    targetType = TARGET_PLAYLIST_LOCAL,
                    targetId = p.playlist.id,
                    title = p.playlist.name,
                    thumbnailUrl = p.playlist.thumbnailUrl ?: p.thumbnails.firstOrNull(),
                    isCircle = false,
                  )
              }
            }

        val likedTile =
          if (likedCount > 0) {
            QuickTile(
              key = "liked",
              targetType = TARGET_LIKED,
              targetId = "liked",
              title = context.getString(R.string.liked_songs),
              thumbnailUrl = null,
              isLikedCard = true,
            )
          } else {
            null
          }

        // Compose a balanced Spotify-style row of 5 unique items:
        // [Playlist/Album, Album/Playlist, Liked Songs (center accent), Artist (circle), Next top item]
        val picked = LinkedHashMap<String, QuickTile>()
        fun addIfRoom(tile: QuickTile?) {
          if (tile != null && picked.size < 5 && !picked.containsKey(tile.key)) {
            picked[tile.key] = tile
          }
        }

        addIfRoom(playlistTiles.getOrNull(0) ?: albumTiles.getOrNull(0))
        addIfRoom(albumTiles.getOrNull(0) ?: playlistTiles.getOrNull(1))
        addIfRoom(likedTile)
        addIfRoom(artistTiles.getOrNull(0))
        addIfRoom(albumTiles.getOrNull(1) ?: playlistTiles.getOrNull(2) ?: artistTiles.getOrNull(1))

        // Fill any remaining slots with additional recent items
        (playlistTiles + albumTiles + artistTiles).forEach { addIfRoom(it) }

        if (picked.size < 5 && topSongs.isNotEmpty()) {
          addIfRoom(
            QuickTile(
              key = "top",
              targetType = TARGET_TOP,
              targetId = "50",
              title = context.getString(R.string.my_top),
              thumbnailUrl = topSongs.firstOrNull()?.thumbnailUrl,
            ),
          )
        }
        if (picked.size < 5 && downloaded.isNotEmpty()) {
          addIfRoom(
            QuickTile(
              key = "downloaded",
              targetType = TARGET_DOWNLOADED,
              targetId = "downloaded",
              title = context.getString(R.string.downloaded_songs),
              thumbnailUrl = downloaded.firstOrNull()?.thumbnailUrl,
            ),
          )
        }

        picked.values.toList().take(5)
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Failed to load widget recent tiles")
        emptyList()
      }
    }

  private suspend fun getTileBitmap(tile: QuickTile, showLabels: Boolean): Bitmap {
    val cacheKey = "${tile.key}|${tile.thumbnailUrl.orEmpty()}|${tile.isCircle}|$showLabels"
    tileBitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }

    val bitmap =
      when {
        tile.isLikedCard -> renderLikedTileBitmap(TILE_SIZE_PX)
        !tile.thumbnailUrl.isNullOrBlank() -> {
          val raw = loadBitmap(tile.thumbnailUrl, TILE_SIZE_PX)
          if (raw != null) {
            if (tile.isCircle) cropCircularBitmap(raw, TILE_SIZE_PX)
            else {
              val rounded = cropRoundedBitmap(raw, cornerFraction = 0.20f, sizePx = TILE_SIZE_PX)
              if (showLabels) {
                drawTileLabelStrip(rounded, tile.title).also { withLabel ->
                  if (withLabel !== rounded && !rounded.isRecycled) rounded.recycle()
                }
              } else {
                rounded
              }
            }
          } else {
            renderFallbackTileBitmap(tile, TILE_SIZE_PX)
          }
        }
        else -> renderFallbackTileBitmap(tile, TILE_SIZE_PX)
      }

    // Byte-capped LRU cache (3 MB) handles eviction cleanly without wiping all tiles.
    tileBitmapCache.put(cacheKey, bitmap)
    return bitmap
  }

  private fun resolveThemeBaseColor(themeStyle: String, rawArt: Bitmap?): Int =
    when (themeStyle) {
      MusicWidgetReceiver.THEME_OLED_BLACK -> 0xFF0A0A0A.toInt()
      MusicWidgetReceiver.THEME_TRANSLUCENT_GLASS -> 0xFF1F232C.toInt()
      MusicWidgetReceiver.THEME_MATERIAL_YOU -> {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
          runCatching {
            val raw = context.getColor(android.R.color.system_accent1_600)
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(raw, hsl)
            hsl[1] = hsl[1].coerceIn(0.18f, 0.45f)
            hsl[2] = hsl[2].coerceIn(0.24f, 0.36f)
            ColorUtils.HSLToColor(hsl)
          }.getOrElse { extractAdaptiveColor(rawArt) }
        } else {
          extractAdaptiveColor(rawArt)
        }
      }
      else -> extractAdaptiveColor(rawArt)
    }

  private fun renderThemedBackground(
    themeStyle: String,
    baseColor: Int,
    width: Int,
    height: Int,
    radius: Float,
  ): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
    when (themeStyle) {
      MusicWidgetReceiver.THEME_OLED_BLACK -> {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF050505.toInt() }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = 2f
          color = 0x26FFFFFF
        }
        canvas.drawRoundRect(RectF(1f, 1f, width - 1f, height - 1f), radius, radius, borderPaint)
      }
      MusicWidgetReceiver.THEME_TRANSLUCENT_GLASS -> {
        val top = ColorUtils.setAlphaComponent(0xFF282E3A.toInt(), 210)
        val bottom = ColorUtils.setAlphaComponent(0xFF141820.toInt(), 225)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader = LinearGradient(0f, 0f, 0f, height.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, radius, radius, paint)
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = 2f
          color = 0x38FFFFFF
        }
        canvas.drawRoundRect(RectF(1f, 1f, width - 1f, height - 1f), radius, radius, sheen)
      }
      else -> {
        val topColor = lighten(baseColor, 1.09f)
        val bottomColor = darken(baseColor, 0.80f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader = LinearGradient(
            0f,
            0f,
            0f,
            height.toFloat(),
            intArrayOf(topColor, baseColor, bottomColor),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP,
          )
        }
        canvas.drawRoundRect(rect, radius, radius, paint)
      }
    }
    return bitmap
  }

  private fun extractAdaptiveColor(bitmap: Bitmap?): Int {
    if (bitmap == null) return DEFAULT_BG_COLOR
    return try {
      val palette = Palette.from(bitmap).maximumColorCount(16).generate()
      val rawColor =
        palette.mutedSwatch?.rgb
          ?: palette.dominantSwatch?.rgb
          ?: palette.darkVibrantSwatch?.rgb
          ?: palette.vibrantSwatch?.rgb
          ?: DEFAULT_BG_COLOR

      val hsl = FloatArray(3)
      ColorUtils.colorToHSL(rawColor, hsl)
      // Keep Spotify-like muted, sophisticated richness with guaranteed white-text legibility
      hsl[1] = hsl[1].coerceIn(0.14f, 0.42f)
      hsl[2] = hsl[2].coerceIn(0.28f, 0.42f)
      ColorUtils.HSLToColor(hsl)
    } catch (_: Exception) {
      DEFAULT_BG_COLOR
    }
  }

  private fun renderPlayPauseButton(isPlaying: Boolean, iconTint: Int): Bitmap {
    val size = 96
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val cx = size / 2f
    val cy = size / 2f
    canvas.drawCircle(cx, cy, size / 2f - 1.5f, circlePaint)

    val iconPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = iconTint
        style = Paint.Style.FILL
      }

    if (isPlaying) {
      // Crisp dual pause bars
      val barW = 10.5f
      val barH = 33f
      val gap = 10.5f
      val leftRect = RectF(cx - gap / 2f - barW, cy - barH / 2f, cx - gap / 2f, cy + barH / 2f)
      val rightRect = RectF(cx + gap / 2f, cy - barH / 2f, cx + gap / 2f + barW, cy + barH / 2f)
      canvas.drawRoundRect(leftRect, 4f, 4f, iconPaint)
      canvas.drawRoundRect(rightRect, 4f, 4f, iconPaint)
    } else {
      // Slightly optically right-shifted play triangle
      val path =
        Path().apply {
          moveTo(cx - 10.5f, cy - 18f)
          lineTo(cx + 19.5f, cy)
          lineTo(cx - 10.5f, cy + 18f)
          close()
        }
      canvas.drawPath(path, iconPaint)
    }

    return bitmap
  }

  private fun renderLikedTileBitmap(size: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val radius = size * 0.20f

    val bgPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            0f,
            0f,
            size.toFloat(),
            size.toFloat(),
            intArrayOf(0xFF450AF5.toInt(), 0xFF8E8EE5.toInt(), 0xFFC4EFD9.toInt()),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, bgPaint)

    // Crisp centered heart
    val cx = size / 2f
    val cy = size / 2f + size * 0.03f
    val s = size * 0.20f
    val heart =
      Path().apply {
        moveTo(cx, cy + s * 0.95f)
        cubicTo(cx - s * 1.4f, cy + s * 0.1f, cx - s * 1.25f, cy - s * 1.05f, cx, cy - s * 0.35f)
        cubicTo(cx + s * 1.25f, cy - s * 1.05f, cx + s * 1.4f, cy + s * 0.1f, cx, cy + s * 0.95f)
        close()
      }
    val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    canvas.drawPath(heart, heartPaint)
    return bitmap
  }

  private fun saveSnapshotBitmap(dir: java.io.File, name: String, bitmap: Bitmap) {
    runCatching {
      val file = java.io.File(dir, name)
      java.io.FileOutputStream(file).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
      }
    }
  }

  private fun drawTileLabelStrip(source: Bitmap, label: String): Bitmap {
    val clean = label.trim()
    if (clean.isEmpty()) return source
    val size = source.width
    val out = source.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(out)
    val radius = size * 0.20f
    val clipPath = Path().apply {
      addRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, Path.Direction.CW)
    }
    canvas.save()
    canvas.clipPath(clipPath)
    val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        0f,
        size * 0.60f,
        0f,
        size.toFloat(),
        Color.TRANSPARENT,
        0xC8000000.toInt(),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawRect(0f, size * 0.60f, size.toFloat(), size.toFloat(), scrimPaint)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = size * 0.125f
      isFakeBoldText = true
      textAlign = Paint.Align.CENTER
    }
    val maxTextW = size * 0.84f
    val fitted = android.text.TextUtils.ellipsize(
      clean,
      android.text.TextPaint(textPaint),
      maxTextW,
      android.text.TextUtils.TruncateAt.END,
    ).toString()
    canvas.drawText(fitted, size / 2f, size * 0.90f, textPaint)
    canvas.restore()
    return out
  }

  private fun renderFallbackTileBitmap(tile: QuickTile, size: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val palette =
      intArrayOf(0xFF3E63DD.toInt(), 0xFF0F766E.toInt(), 0xFF9D174D.toInt(), 0xFF6D28D9.toInt(), 0xFFB45309.toInt())
    val color = palette[kotlin.math.abs(tile.key.hashCode()) % palette.size]

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    if (tile.isCircle) {
      canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
    } else {
      val radius = size * 0.20f
      canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, paint)
    }

    val initial = tile.title.trim().firstOrNull()?.uppercase() ?: "♪"
    val textPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = size * 0.42f
        isFakeBoldText = true
      }
    val yPos = size / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(initial, size / 2f, yPos, textPaint)
    return bitmap
  }

  private fun cropRoundedBitmap(source: Bitmap, cornerFraction: Float, sizePx: Int): Bitmap {
    val square = centerCropSquare(source, sizePx)
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
      }
    val radius = sizePx * cornerFraction
    canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radius, radius, paint)
    if (square !== source && !square.isRecycled) square.recycle()
    return output
  }

  private fun cropCircularBitmap(source: Bitmap, sizePx: Int): Bitmap {
    val square = centerCropSquare(source, sizePx)
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
      }
    canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
    if (square !== source && !square.isRecycled) square.recycle()
    return output
  }

  private fun centerCropSquare(source: Bitmap, sizePx: Int): Bitmap {
    val side = minOf(source.width, source.height)
    val x = (source.width - side) / 2
    val y = (source.height - side) / 2
    val cropped = Bitmap.createBitmap(source, x, y, side, side)
    if (side == sizePx) return cropped
    val scaled = Bitmap.createScaledBitmap(cropped, sizePx, sizePx, true)
    if (scaled !== cropped && cropped !== source && !cropped.isRecycled) cropped.recycle()
    return scaled
  }

  private suspend fun loadBitmap(url: String, sizePx: Int): Bitmap? =
    withContext(Dispatchers.IO) {
      try {
        val request =
          ImageRequest.Builder(context)
            .data(url)
            .size(sizePx, sizePx)
            .allowHardware(false)
            .crossfade(false)
            .build()
        imageLoader.execute(request).image?.toBitmap()
      } catch (_: Exception) {
        null
      }
    }

  private fun darken(color: Int, factor: Float): Int {
    val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
    val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
    val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
    return Color.argb(255, r, g, b)
  }

  private fun lighten(color: Int, factor: Float): Int {
    val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
    val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
    val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
    return Color.argb(255, r, g, b)
  }

  private fun createOpenPlayerPendingIntent(): PendingIntent {
    val intent =
      Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_NOW_PLAYING
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
      }
    return PendingIntent.getActivity(
      context,
      100,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun createBroadcastPendingIntent(action: String, requestCode: Int): PendingIntent {
    val intent =
      Intent(context, MusicWidgetReceiver::class.java).apply {
        this.action = action
      }
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun createOpenTargetPendingIntent(tile: QuickTile, requestCode: Int): PendingIntent {
    val requiresAppLaunch =
      tile.targetType == TARGET_PLAYLIST_ONLINE || tile.targetType == TARGET_SPOTIFY_PLAYLIST
    if (MusicWidgetReceiver.isPlayTileDirectly(context) && !requiresAppLaunch) {
      val broadcastIntent =
        Intent(context, MusicWidgetReceiver::class.java).apply {
          action = MusicWidgetReceiver.ACTION_PLAY_TILE
          putExtra(EXTRA_WIDGET_TARGET_TYPE, tile.targetType)
          putExtra(EXTRA_WIDGET_TARGET_ID, tile.targetId)
          putExtra(EXTRA_WIDGET_TARGET_TITLE, tile.title)
          putExtra(EXTRA_WIDGET_TARGET_COVER, tile.thumbnailUrl.orEmpty())
        }
      return PendingIntent.getBroadcast(
        context,
        requestCode,
        broadcastIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    }
    val intent =
      Intent(context, MainActivity::class.java).apply {
        action = ACTION_OPEN_WIDGET_TARGET
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_WIDGET_TARGET_TYPE, tile.targetType)
        putExtra(EXTRA_WIDGET_TARGET_ID, tile.targetId)
        putExtra(EXTRA_WIDGET_TARGET_TITLE, tile.title)
        putExtra(EXTRA_WIDGET_TARGET_COVER, tile.thumbnailUrl.orEmpty())
      }
    return PendingIntent.getActivity(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  companion object {
    private const val TAG = "EchoMusicWidgetManager"
    private const val DEFAULT_BG_COLOR = 0xFF2B2A33.toInt()
    private const val TILE_SIZE_PX = 108
    private const val TILES_REFRESH_INTERVAL_MS = 60_000L

    const val ACTION_OPEN_WIDGET_TARGET = "echo.music.iad1tya.action.OPEN_WIDGET_TARGET"
    const val EXTRA_WIDGET_TARGET_TYPE = "extra_widget_target_type"
    const val EXTRA_WIDGET_TARGET_ID = "extra_widget_target_id"
    const val EXTRA_WIDGET_TARGET_TITLE = "extra_widget_target_title"
    const val EXTRA_WIDGET_TARGET_COVER = "extra_widget_target_cover"

    const val TARGET_ALBUM = "album"
    const val TARGET_ARTIST = "artist"
    const val TARGET_PLAYLIST_LOCAL = "local"
    const val TARGET_PLAYLIST_ONLINE = "online"
    const val TARGET_LIKED = "liked"
    const val TARGET_DOWNLOADED = "downloaded"
    const val TARGET_TOP = "top"
    const val TARGET_SPOTIFY_PLAYLIST = "spotify_playlist"

    private const val SYNCED_TILES_PREFS = "widget_synced_home_tiles"
    private const val SYNCED_TILES_KEY = "top5_json"

    /**
     * Persists the top 5 tiles from HomeViewModel's unified 2x4 quickTiles grid so the home
     * widget mirrors the exact same top 5 items in the exact same order.
     */
    fun saveSyncedHomeTiles(
      context: Context,
      tiles: List<echo.music.iad1tya.ui.screens.home.HomeQuickTile>,
    ) {
      runCatching {
        val arr = org.json.JSONArray()
        // Music-only smart mix: hide podcast episodes/shows from widget quick tiles
        tiles
          .filter { it.source != echo.music.iad1tya.ui.screens.home.QuickTileSource.PODCAST }
          .take(5)
          .forEach { tile ->
          val (targetType, targetId) =
            when {
              tile.special == echo.music.iad1tya.ui.screens.home.QuickTileSpecial.LIKED_SONGS ->
                TARGET_LIKED to "liked"
              tile.special == echo.music.iad1tya.ui.screens.home.QuickTileSpecial.DOWNLOADED ->
                TARGET_DOWNLOADED to "downloaded"
              tile.source == echo.music.iad1tya.ui.screens.home.QuickTileSource.SPOTIFY &&
                !tile.spotifyPlaylistId.isNullOrBlank() ->
                TARGET_SPOTIFY_PLAYLIST to tile.spotifyPlaylistId
              tile.source == echo.music.iad1tya.ui.screens.home.QuickTileSource.PODCAST &&
                !tile.podcastShowId.isNullOrBlank() ->
                TARGET_PLAYLIST_ONLINE to tile.podcastShowId.removePrefix("MPSP")
              tile.item is com.music.innertube.models.AlbumItem ->
                TARGET_ALBUM to tile.item.id
              tile.item is com.music.innertube.models.ArtistItem ->
                TARGET_ARTIST to tile.item.id
              tile.item is com.music.innertube.models.PlaylistItem ->
                TARGET_PLAYLIST_ONLINE to tile.item.id.removePrefix("VL")
              else ->
                TARGET_PLAYLIST_ONLINE to (tile.item?.id ?: tile.key)
            }
          val obj =
            org.json.JSONObject().apply {
              put("key", tile.key)
              put("targetType", targetType)
              put("targetId", targetId)
              put("title", tile.title)
              put("thumbnailUrl", tile.thumbnailUrl ?: "")
              put("isCircle", tile.isArtist)
              put("isLikedCard", tile.special == echo.music.iad1tya.ui.screens.home.QuickTileSpecial.LIKED_SONGS)
            }
          arr.put(obj)
        }
        context.applicationContext
          .getSharedPreferences(SYNCED_TILES_PREFS, Context.MODE_PRIVATE)
          .edit()
          .putString(SYNCED_TILES_KEY, arr.toString())
          .apply()
      }
    }

    private fun readSyncedHomeTiles(context: Context): List<QuickTile> {
      return runCatching {
        val raw =
          context.applicationContext
            .getSharedPreferences(SYNCED_TILES_PREFS, Context.MODE_PRIVATE)
            .getString(SYNCED_TILES_KEY, null) ?: return emptyList()
        val arr = org.json.JSONArray(raw)
        buildList(arr.length()) {
          for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val key = obj.optString("key")
            val targetType = obj.optString("targetType")
            val targetId = obj.optString("targetId")
            if (key.isBlank() || targetType.isBlank()) continue
            add(
              QuickTile(
                key = key,
                targetType = targetType,
                targetId = targetId,
                title = obj.optString("title"),
                thumbnailUrl = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                isCircle = obj.optBoolean("isCircle", false),
                isLikedCard = obj.optBoolean("isLikedCard", false),
              ),
            )
          }
        }
      }.getOrDefault(emptyList())
    }
  }
}
