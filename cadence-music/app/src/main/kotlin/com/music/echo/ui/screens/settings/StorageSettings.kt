package echo.music.iad1tya.ui.screens.settings

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.annotation.ExperimentalCoilApi
import coil3.imageLoader
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ExportDirectoryUriKey
import echo.music.iad1tya.constants.ExportingSongIdsKey
import echo.music.iad1tya.constants.MaxImageCacheSizeKey
import echo.music.iad1tya.constants.MaxSongCacheSizeKey
import echo.music.iad1tya.extensions.tryOrNull
import echo.music.iad1tya.playback.AudioExportService
import echo.music.iad1tya.ui.component.ActionPromptDialog
import echo.music.iad1tya.ui.utils.formatFileSize
import echo.music.iad1tya.utils.launchSafely
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okio.ByteString.Companion.encodeUtf8
import timber.log.Timber

@OptIn(ExperimentalCoilApi::class, ExperimentalMaterial3Api::class, DelicateCoilApi::class)
@Composable
fun StorageSettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  autoOpenExportPicker: Boolean = false,
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val imageDiskCache = context.imageLoader.diskCache ?: return
  val playerCache = LocalPlayerConnection.current?.service?.playerCache ?: return
  val downloadCache = LocalPlayerConnection.current?.service?.downloadCache ?: return

  val coroutineScope = rememberCoroutineScope()
  val songCacheString = stringResource(R.string.song_cache).lowercase()
  val imageCacheString = stringResource(R.string.image_cache).lowercase()
  val (maxImageCacheSize, onMaxImageCacheSizeChange) =
    rememberPreference(key = MaxImageCacheSizeKey, defaultValue = 512)
  val (maxSongCacheSize, onMaxSongCacheSizeChange) =
    rememberPreference(key = MaxSongCacheSizeKey, defaultValue = 1024)
  val (exportDirectoryUri, onExportDirectoryUriChange) =
    rememberPreference(
      key = ExportDirectoryUriKey,
      defaultValue = "",
    )
  val exportingSongIds by rememberPreference(ExportingSongIdsKey, "")
  val exportDirectoryLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) {
        try {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
          )
        } catch (e: SecurityException) {
          Timber.w(e, "Unable to persist export directory permission")
          Toast.makeText(context, R.string.system_picker_unavailable, Toast.LENGTH_LONG).show()
          return@rememberLauncherForActivityResult
        }
        onExportDirectoryUriChange(uri.toString())
      }
    }

  val pickerNotAvailableMsg = stringResource(R.string.picker_not_available)
  val exportDirUnavailableMsg = stringResource(R.string.export_directory_unavailable)

  val launchExportPicker: () -> Unit = {
    exportDirectoryLauncher.launchSafely(null) {
      val fallbackDir = context.getExternalFilesDir(null)
      if (fallbackDir != null) {
        onExportDirectoryUriChange(fallbackDir.toUri().toString())
        Toast.makeText(context, pickerNotAvailableMsg, Toast.LENGTH_LONG).show()
      } else {
        Timber.e("getExternalFilesDir returned null after picker launch failure")
        Toast.makeText(context, exportDirUnavailableMsg, Toast.LENGTH_LONG).show()
      }
    }
  }
  var exportPickerAutoOpened by remember { mutableStateOf(false) }
  LaunchedEffect(autoOpenExportPicker) {
    if (autoOpenExportPicker && !exportPickerAutoOpened) {
      exportPickerAutoOpened = true
      Timber.d("Auto-opening export picker, autoOpenExportPicker=$autoOpenExportPicker")
      launchExportPicker()
    }
  }

  var clearDownloads by remember { mutableStateOf(false) }
  var clearCacheDialog by remember { mutableStateOf(false) }
  var clearImageCacheDialog by remember { mutableStateOf(false) }
  var clearCanvasCacheDialog by remember { mutableStateOf(false) }
  var clearPodcastCacheDialog by remember { mutableStateOf(false) }
  var podcastCacheSize by remember { mutableLongStateOf(0L) }

  var showCacheWarningDialog by remember { mutableStateOf(false) }
  var cacheType by remember { mutableStateOf("") }
  var cacheUsage by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
  var onConfirmAction by remember { mutableStateOf<() -> Unit>({}) }

  var imageCacheSize by remember { mutableLongStateOf(0L) }
  var playerCacheSize by remember { mutableLongStateOf(0L) }
  var downloadCacheSize by remember { mutableLongStateOf(0L) }
  var videoHeadCacheSize by remember { mutableLongStateOf(0L) }
  var cipherCacheSize by remember { mutableLongStateOf(0L) }
  var playerJsCacheSize by remember { mutableLongStateOf(0L) }
  var roomDbSize by remember { mutableLongStateOf(0L) }

  val imageCacheProgress by
    animateFloatAsState(
      targetValue =
        if (maxImageCacheSize > 0) {
          (imageCacheSize.toFloat() / (maxImageCacheSize * 1024 * 1024L)).coerceIn(0f, 1f)
        } else 0f,
      label = "imageCacheProgress",
    )
  val playerCacheProgress by
    animateFloatAsState(
      targetValue =
        if (maxSongCacheSize > 0) {
          (playerCacheSize.toFloat() / (maxSongCacheSize * 1024 * 1024L)).coerceIn(0f, 1f)
        } else 0f,
      label = "playerCacheProgress",
    )

  var previousMaxImageCacheSize by remember { mutableStateOf(maxImageCacheSize) }
  LaunchedEffect(maxImageCacheSize) {
    if (previousMaxImageCacheSize != maxImageCacheSize) {
      previousMaxImageCacheSize = maxImageCacheSize
      SingletonImageLoader.reset()
      if (maxImageCacheSize == 0) {
        coroutineScope.launch(Dispatchers.IO) { imageDiskCache.clear() }
      }
    }
  }
  LaunchedEffect(maxSongCacheSize) {
    coroutineScope.launch(Dispatchers.IO) {
      if (maxSongCacheSize == 0) {
        val pinned =
          runCatching { database.pinnedDownloadDao.getAllIdsBlocking().toSet() }
            .getOrDefault(emptySet())
        val keys = playerCache.keys.toList().filter { it !in pinned }
        keys.forEach { key -> runCatching { playerCache.removeResource(key) } }
      } else if (maxSongCacheSize > 0) {
        echo.music.iad1tya.di.AppModule.playerCacheEvictor?.let { evictor ->
          evictor.maxBytes = maxSongCacheSize * 1024L * 1024L
          runCatching { evictor.applyNow(playerCache) }
        }
      }
    }
  }

  val (offlineModeEnabled, onOfflineModeChange) =
    rememberPreference(echo.music.iad1tya.constants.OfflineModeKey, defaultValue = false)
  val (downloadWifiOnly, onDownloadWifiOnlyChange) =
    rememberPreference(echo.music.iad1tya.constants.DownloadOnWifiOnlyKey, defaultValue = false)
  val (cacheCanvasWifiOnly, onCacheCanvasWifiOnlyChange) =
    rememberPreference(echo.music.iad1tya.constants.CacheCanvasOnWifiOnlyKey, defaultValue = false)
  val (autoDownloadEpisodes, onAutoDownloadEpisodesChange) =
    rememberPreference(echo.music.iad1tya.constants.AutoDownloadSavedEpisodesKey, defaultValue = false)
  val (maxCanvasCacheSize, onMaxCanvasCacheSizeChange) =
    rememberPreference(echo.music.iad1tya.constants.MaxCanvasCacheSizeKey, defaultValue = 512)
  var offlineArtSize by remember { mutableLongStateOf(0L) }
  var canvasCacheSize by remember { mutableLongStateOf(0L) }
  var artistPodcastCacheSize by remember { mutableLongStateOf(0L) }
  var pinnedDownloadsSize by remember { mutableLongStateOf(0L) }

  val lifecycleOwner = LocalLifecycleOwner.current
  LaunchedEffect(imageDiskCache, playerCache, downloadCache, lifecycleOwner) {
    fun dirBytes(dir: java.io.File): Long =
      runCatching {
        if (!dir.exists()) 0L
        else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
      }.getOrDefault(0L)

    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
      while (isActive) {
        kotlinx.coroutines.withContext(Dispatchers.IO) {
          imageCacheSize = runCatching { imageDiskCache.size }.getOrDefault(0L)
          val evictor = echo.music.iad1tya.di.AppModule.playerCacheEvictor
          pinnedDownloadsSize = evictor?.pinnedBytes() ?: tryOrNull { downloadCache.cacheSpace } ?: 0L
          playerCacheSize = evictor?.evictableBytes() ?: tryOrNull { playerCache.cacheSpace } ?: 0L
          downloadCacheSize = pinnedDownloadsSize
          offlineArtSize = echo.music.iad1tya.playback.OfflineArtworkStore.totalBytes(context)
          canvasCacheSize = echo.music.iad1tya.playback.OfflineCanvasCache.totalBytes(context)
          artistPodcastCacheSize =
            echo.music.iad1tya.utils.ArtistProfileCache.totalBytes(context)
          val headCacheBytes = dirBytes(java.io.File(context.cacheDir, "cadence_video_head_cache"))
          videoHeadCacheSize = headCacheBytes
          podcastCacheSize =
            echo.music.iad1tya.utils.PodcastOfflineCache.totalBytes(context) +
              echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.totalBytes(context) +
              echo.music.iad1tya.podcast.PodcastSessionSnapshot.totalBytes(context) +
              headCacheBytes +
              dirBytes(java.io.File(context.filesDir, "podcast_channel_cache")) +
              dirBytes(java.io.File(context.filesDir, "podcast_show_cache"))
          cipherCacheSize = dirBytes(java.io.File(context.filesDir, "cipher_cache"))
          playerJsCacheSize = dirBytes(java.io.File(context.filesDir, "innertubex_players"))
          val dbName = echo.music.iad1tya.db.InternalDatabase.DB_NAME
          roomDbSize =
            listOf(dbName, "$dbName-wal", "$dbName-shm").sumOf { name ->
              runCatching { context.getDatabasePath(name).takeIf { it.exists() }?.length() ?: 0L }
                .getOrDefault(0L)
            }
        }
        delay(12_000L)
      }
    }
  }

  if (clearDownloads) {
    ActionPromptDialog(
      title = stringResource(R.string.clear_all_downloads),
      onDismiss = { clearDownloads = false },
      onConfirm = {
        downloadCoordinator.clearAllDownloads()
        clearDownloads = false
      },
      onCancel = { clearDownloads = false },
      content = { Text(text = stringResource(R.string.clear_downloads_dialog)) },
    )
  }
  if (clearCanvasCacheDialog) {
    ActionPromptDialog(
      title = "Clear Canvas video cache?",
      onDismiss = { clearCanvasCacheDialog = false },
      onConfirm = {
        coroutineScope.launch(Dispatchers.IO) {
          echo.music.iad1tya.playback.OfflineCanvasCache.clear(context)
          canvasCacheSize = 0L
        }
        clearCanvasCacheDialog = false
      },
      onCancel = { clearCanvasCacheDialog = false },
      content = { Text(text = "Removes cached looping Canvas videos. Your songs and playlists stay safe.") },
    )
  }
  if (clearPodcastCacheDialog) {
    ActionPromptDialog(
      title = "Clear podcast cache?",
      onDismiss = { clearPodcastCacheDialog = false },
      onConfirm = {
        coroutineScope.launch(Dispatchers.IO) {
          echo.music.iad1tya.utils.PodcastOfflineCache.clear(context)
          echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.clearAll(context)
          echo.music.iad1tya.podcast.PodcastSessionSnapshot.clear(context)
          echo.music.iad1tya.podcast.VideoStreamCache.clearHeadCache(context)
          echo.music.iad1tya.podcast.PodcastContentRepository.clearChannelCaches()
          echo.music.iad1tya.podcast.PodcastShowDiskCache.clear(context)
          context.getSharedPreferences("podcast_channel_probe_cache", android.content.Context.MODE_PRIVATE).edit().clear().apply()
          podcastCacheSize = 0L
        }
        clearPodcastCacheDialog = false
      },
      onCancel = { clearPodcastCacheDialog = false },
      content = { Text(text = "Clears cached episode metadata, video heads, and feed snapshots. Your permanent downloads and saved episodes stay safe.") },
    )
  }
  if (clearCacheDialog) {
    ActionPromptDialog(
      title = stringResource(R.string.clear_song_cache),
      onDismiss = { clearCacheDialog = false },
      onConfirm = {
        coroutineScope.launch(Dispatchers.IO) {
          // Unified media_store: ONLY remove unpinned cache keys so permanent Downloads stay safe!
          val pinned =
            runCatching { database.pinnedDownloadDao.getAllIdsBlocking().toSet() }
              .getOrDefault(emptySet())
          val keys = playerCache.keys.toList().filter { it !in pinned }
          keys.forEach { key -> runCatching { playerCache.removeResource(key) } }
        }
        clearCacheDialog = false
      },
      onCancel = { clearCacheDialog = false },
      content = { Text(text = "Clears played-song cache to free up space. Your permanent Downloads stay untouched.") },
    )
  }
  if (clearImageCacheDialog) {
    ActionPromptDialog(
      title = stringResource(R.string.clear_image_cache),
      onDismiss = { clearImageCacheDialog = false },
      onConfirm = {
        coroutineScope.launch(Dispatchers.IO) {
          // Use Coil's DiskCache API instead of deleting files out from under its open journal.
          runCatching { imageDiskCache.clear() }
          imageCacheSize = runCatching { imageDiskCache.size }.getOrDefault(0L)
        }
        clearImageCacheDialog = false
      },
      onCancel = { clearImageCacheDialog = false },
      content = { Text(text = stringResource(R.string.clear_image_cache_dialog)) },
    )
  }

  if (showCacheWarningDialog) {
    echo.music.iad1tya.ui.component.DefaultDialog(
      onDismiss = { showCacheWarningDialog = false },
      title = { Text(stringResource(R.string.cache_size_warning_title)) },
      buttons = {
        TextButton(onClick = { showCacheWarningDialog = false }) {
          Text(stringResource(id = android.R.string.cancel))
        }
        TextButton(
          onClick = {
            onConfirmAction()
            showCacheWarningDialog = false
          },
        ) {
          Text(
            stringResource(R.string.cache_size_warning_confirm),
            color = MaterialTheme.colorScheme.error,
          )
        }
      },
    ) {
      Text(
        stringResource(
          R.string.cache_size_warning_message,
          formatFileSize(cacheUsage),
          cacheType,
        ),
      )
    }
  }

  CadenceSettingsScaffold(
    title = "Storage, downloads & backup",
    navController = navController,
  ) {
    item(key = "downloads_card") {
      SettingsGroupCard(title = "Downloads") {
        SettingsNavRow(
          icon = Icons.Outlined.Storage,
          title = stringResource(R.string.downloaded_songs),
          subtitle = formatFileSize(downloadCacheSize),
          isHighlighted = (highlightKey == stringResource(R.string.downloaded_songs)),
          onClick = { navController.navigate("downloaded_hub") },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsDestructiveRow(
          icon = Icons.Outlined.DeleteOutline,
          title = "Delete all downloads",
          subtitle = "Remove offline songs to free up space",
          onClick = { clearDownloads = true },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.FolderOpen,
          title = "Export folder",
          subtitle = if (exportDirectoryUri.isNotBlank()) exportDirectoryUri else "Choose a folder for exported songs",
          isHighlighted = (highlightKey == stringResource(R.string.export_directory)),
          onClick = { launchExportPicker() },
        )
        if (exportingSongIds.isNotBlank()) {
          SettingsGroupDivider(insetStartDp = 52)
          SettingsNavRow(
            icon = Icons.Outlined.Close,
            title = stringResource(R.string.cancel_exports),
            subtitle = stringResource(R.string.exporting),
            onClick = { AudioExportService.cancelAll(context) },
          )
        }
      }
    }

    item(key = "offline_card") {
      SettingsGroupCard(title = "Offline mode") {
        SettingsSwitchRow(
          title = "Offline mode",
          description = "Play only downloaded & cached songs without using data",
          checked = offlineModeEnabled,
          onCheckedChange = onOfflineModeChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Cache Canvas on Wi-Fi only",
          description = "Save looping Canvas visuals for offline use on Wi-Fi",
          checked = cacheCanvasWifiOnly,
          onCheckedChange = onCacheCanvasWifiOnlyChange,
        )
        SettingsGroupDivider()
        SettingsNavRow(
          icon = Icons.Outlined.OfflinePin,
          title = "Offline backup",
          subtitle = "Browse all downloaded & cached songs ready offline",
          onClick = { navController.navigate("offline_backup") },
        )
      }
    }

    item(key = "cache_card") {
      val capLabel =
        when {
          maxSongCacheSize == -1 -> "Unlimited"
          maxSongCacheSize in 1..1023 -> "$maxSongCacheSize MB limit"
          else -> "${maxSongCacheSize / 1024} GB limit"
        }
      val cachePresets =
        listOf(1024 to "1 GB", 2048 to "2 GB", 4096 to "4 GB", 8192 to "8 GB", 12288 to "12 GB", -1 to "Unlimited")
      SettingsGroupCard(title = "Cache") {
        SettingsNavRow(
          icon = Icons.Outlined.Cached,
          title = "Played-song cache",
          subtitle = "${formatFileSize(playerCacheSize)} used · $capLabel (tap to clear)",
          isHighlighted = (highlightKey == stringResource(R.string.clear_song_cache)),
          onClick = { clearCacheDialog = true },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Storage,
          title = "Cache limit",
          subtitle = cachePresets.firstOrNull { it.first == maxSongCacheSize }?.second ?: "$maxSongCacheSize MB",
          onClick = {
            val order = listOf(1024, 2048, 4096, 8192, 12288, -1)
            val nextIdx = (order.indexOf(maxSongCacheSize) + 1) % order.size
            onMaxSongCacheSizeChange(order[nextIdx])
          },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.SmartDisplay,
          title = "Canvas video cache",
          subtitle = "${formatFileSize(canvasCacheSize)} used · ${if (maxCanvasCacheSize <= 0) "Off" else "$maxCanvasCacheSize MB"} (tap to clear)",
          onClick = { clearCanvasCacheDialog = true },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Cached,
          title = "Podcast cache",
          subtitle = "${formatFileSize(podcastCacheSize)} used · episode lists & previews (tap to clear)",
          onClick = { clearPodcastCacheDialog = true },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Image,
          title = "Artwork cache",
          subtitle = "${formatFileSize(imageCacheSize)} used (tap to clear)",
          isHighlighted = (highlightKey == stringResource(R.string.clear_image_cache)),
          onClick = { clearImageCacheDialog = true },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.LibraryMusic,
          title = "Offline artwork & database",
          subtitle = "Artwork: ${formatFileSize(offlineArtSize)} · Profiles: ${formatFileSize(artistPodcastCacheSize)} · Library: ${formatFileSize(roomDbSize)}",
          showChevron = false,
          onClick = {
            android.widget.Toast.makeText(
              context,
              "Saved automatically with every offline download",
              android.widget.Toast.LENGTH_SHORT,
            ).show()
          },
        )
      }
    }

    item(key = "backups_card") {
      SettingsGroupCard(title = "Backup & import") {
        SettingsNavRow(
          icon = Icons.Outlined.Restore,
          title = "Backup & restore",
          subtitle = "Save or restore your library and playlists",
          onClick = { navController.navigate("settings/backup_restore") },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.DownloadForOffline,
          title = "Spotify playlist import",
          subtitle = "Import playlists from your Spotify account",
          onClick = { navController.navigate("settings/spotify_import") },
        )
      }
    }
  }
}
