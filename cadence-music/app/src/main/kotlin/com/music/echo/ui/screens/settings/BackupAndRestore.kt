package echo.music.iad1tya.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import echo.music.iad1tya.R
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.ui.menu.AddToPlaylistDialogOnline
import echo.music.iad1tya.ui.menu.CsvColumnMappingDialog
import echo.music.iad1tya.ui.menu.CsvImportProgressDialog
import echo.music.iad1tya.ui.menu.LoadingScreen
import echo.music.iad1tya.ui.utils.safeNavigate
import echo.music.iad1tya.ui.utils.safeNavigateUp
import echo.music.iad1tya.utils.launchSafely
import echo.music.iad1tya.utils.runSuspendCatching
import echo.music.iad1tya.viewmodels.BackupRestoreViewModel
import echo.music.iad1tya.viewmodels.ConvertedSongLog
import echo.music.iad1tya.viewmodels.CsvImportState
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class BackupSubScreen {
  MAIN,
  IMPORT,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupAndRestore(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: BackupRestoreViewModel = hiltViewModel(),
  highlightKey: String? = null,
) {
  var importedTitle by remember { mutableStateOf("") }
  val importedSongs = remember { mutableStateListOf<Song>() }
  var showChoosePlaylistDialogOnline by rememberSaveable { mutableStateOf(false) }

  var isProgressStarted by rememberSaveable { mutableStateOf(false) }

  var progressPercentage by rememberSaveable { mutableIntStateOf(0) }

  var csvImportState by remember { mutableStateOf<CsvImportState?>(null) }
  var showCsvColumnMapping by rememberSaveable { mutableStateOf(false) }
  var showCsvImportProgress by rememberSaveable { mutableStateOf(false) }
  var csvImportProgress by rememberSaveable { mutableIntStateOf(0) }
  val csvRecentLogs = remember { mutableStateListOf<ConvertedSongLog>() }
  var pendingCsvUri by remember { mutableStateOf<android.net.Uri?>(null) }

  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var isBusy by rememberSaveable { mutableStateOf(false) }
  var includeAccounts by rememberSaveable { mutableStateOf(true) }

  val backupLauncher =
    rememberLauncherForActivityResult(
      ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
      if (uri != null && !isBusy) {
        isBusy = true
        coroutineScope.launch {
          try {
            viewModel.backup(context, uri, includeAccounts = includeAccounts)
          } finally {
            isBusy = false
          }
        }
      }
    }
  val restoreLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null && !isBusy) {
        isBusy = true
        coroutineScope.launch {
          try {
            viewModel.restore(context, uri)
          } finally {
            isBusy = false
          }
        }
      }
    }
  val importPlaylistFromCsv =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri == null || isBusy) return@rememberLauncherForActivityResult
      pendingCsvUri = uri
      isBusy = true
      coroutineScope.launch {
        try {
          val previewState = viewModel.previewCsvFile(context, uri)
          csvImportState = previewState
          showCsvColumnMapping = true
        } finally {
          isBusy = false
        }
      }
    }
  val importM3uLauncherOnline =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri == null || isBusy) return@rememberLauncherForActivityResult
      isBusy = true
      coroutineScope.launch {
        try {
          val result = viewModel.loadM3UOnline(context, uri)
          importedSongs.clear()
          importedSongs.addAll(result)

          if (importedSongs.isNotEmpty()) {
            showChoosePlaylistDialogOnline = true
          } else {
            android.widget.Toast.makeText(
                context,
                "No playable songs found in playlist file",
                android.widget.Toast.LENGTH_SHORT,
              )
              .show()
          }
        } finally {
          isBusy = false
        }
      }
    }

  var currentScreen by rememberSaveable { mutableStateOf(BackupSubScreen.MAIN) }

  BackHandler(enabled = currentScreen != BackupSubScreen.MAIN) {
    currentScreen = BackupSubScreen.MAIN
  }

  val titleText =
    when (currentScreen) {
      BackupSubScreen.MAIN -> stringResource(R.string.backup_restore)
      BackupSubScreen.IMPORT -> "Import"
    }

  CadenceSettingsScaffold(
    title = titleText,
    navController = navController,
    onBackClick = {
      if (currentScreen != BackupSubScreen.MAIN) {
        currentScreen = BackupSubScreen.MAIN
      } else {
        navController.safeNavigateUp()
      }
    },
  ) {
    item(key = "backup_content") {
      Crossfade(targetState = currentScreen, label = "BackupSubScreen") { screen ->
        when (screen) {
          BackupSubScreen.MAIN -> {
            SettingsGroupCard(title = "Library backup") {
              SettingsNavRow(
                icon = Icons.Outlined.Backup,
                title = "Back up my library",
                subtitle =
                  if (includeAccounts) "Save playlists, likes, settings & signed-in accounts"
                  else "Save playlists, likes & library without account sign-ins",
                onClick = {
                  val formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                  backupLauncher.launchSafely(
                    "${context.getString(R.string.app_name)}_${
                      LocalDateTime.now().format(formatter)
                    }.backup",
                    context,
                  )
                },
              )
              SettingsGroupDivider()
              SettingsSwitchRow(
                title = "Include accounts in backup",
                description =
                  "Keep YouTube Music & Spotify logins in the backup file. Turn off before sharing a backup.",
                checked = includeAccounts,
                onCheckedChange = { includeAccounts = it },
              )
              SettingsGroupDivider()
              SettingsNavRow(
                icon = Icons.Outlined.Restore,
                title = "Restore or import playlist",
                subtitle = "Load a backup, M3U, or CSV file",
                onClick = { currentScreen = BackupSubScreen.IMPORT },
              )
              SettingsGroupDivider()
              SettingsNavRow(
                icon = Icons.Outlined.DownloadForOffline,
                title = "Import from Spotify",
                subtitle = stringResource(R.string.spotify_import_desc),
                onClick = { navController.safeNavigate("settings/spotify_import") },
              )
            }
          }
          BackupSubScreen.IMPORT -> {
            SettingsGroupCard(title = "Import data") {
              SettingsNavRow(
                icon = Icons.Outlined.Restore,
                title = "Import from local file",
                subtitle = "Restore a .backup file created by Cadence",
                onClick = {
                  restoreLauncher.launchSafely(arrayOf("application/octet-stream", "*/*"), context)
                },
              )
              SettingsGroupDivider()
              SettingsNavRow(
                icon = Icons.Outlined.PlaylistAdd,
                title = "Import M3U playlist",
                subtitle = "Match tracks from an .m3u playlist file",
                onClick = {
                  importM3uLauncherOnline.launchSafely(
                    arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "audio/*", "*/*"),
                    context,
                  )
                },
              )
              SettingsGroupDivider()
              SettingsNavRow(
                icon = Icons.Outlined.PlaylistAdd,
                title = "Import CSV playlist",
                subtitle = "Map columns and import songs from a .csv file",
                onClick = {
                  importPlaylistFromCsv.launchSafely(
                    arrayOf(
                      "text/csv",
                      "text/comma-separated-values",
                      "application/csv",
                      "text/plain",
                    ),
                    context,
                  )
                },
              )
            }
          }
        }
      }
    }
  }

  AddToPlaylistDialogOnline(
    isVisible = showChoosePlaylistDialogOnline,
    allowSyncing = false,
    initialTextFieldValue = importedTitle,
    songs = importedSongs,
    onDismiss = { showChoosePlaylistDialogOnline = false },
    onProgressStart = { newVal -> isProgressStarted = newVal },
    onPercentageChange = { newPercentage -> progressPercentage = newPercentage },
  )

  LaunchedEffect(progressPercentage, isProgressStarted) {
    if (isProgressStarted) {
      val stalledTimeoutMs = if (progressPercentage >= 99) 10_000L else 30_000L
      delay(stalledTimeoutMs)
      isProgressStarted = false
      progressPercentage = 0
    }
  }

  LoadingScreen(
    isVisible = isProgressStarted,
    value = progressPercentage,
  )

  csvImportState?.let { state ->
    CsvColumnMappingDialog(
      isVisible = showCsvColumnMapping,
      csvState = state,
      onDismiss = {
        showCsvColumnMapping = false
        csvImportState = null
      },
      onConfirm = { mappingState ->
        showCsvColumnMapping = false
        csvImportState = mappingState
        pendingCsvUri?.let { uri ->
          if (!showCsvImportProgress) {
            showCsvImportProgress = true
            csvImportProgress = 0
            csvRecentLogs.clear()
            coroutineScope.launch(Dispatchers.Default) {
              val result =
                runSuspendCatching {
                    viewModel.importPlaylistFromCsv(
                      context,
                      uri,
                      mappingState,
                      onProgress = { progress ->
                        coroutineScope.launch(Dispatchers.Main) { csvImportProgress = progress }
                      },
                      onLogUpdate = { logs ->
                        coroutineScope.launch(Dispatchers.Main) {
                          csvRecentLogs.clear()
                          csvRecentLogs.addAll(logs)
                        }
                      },
                    )
                  }
                  .getOrNull()
              kotlinx.coroutines.withContext(Dispatchers.Main) {
                showCsvImportProgress = false
                csvImportProgress = 0
                csvRecentLogs.clear()
                if (!result.isNullOrEmpty()) {
                  importedSongs.clear()
                  importedSongs.addAll(result)
                  showChoosePlaylistDialogOnline = true
                } else {
                  android.widget.Toast.makeText(
                      context,
                      if (result == null) "Couldn't read CSV file. Please try again."
                      else "No matching songs found in CSV",
                      android.widget.Toast.LENGTH_SHORT,
                    )
                    .show()
                }
              }
            }
          }
        }
      },
    )
  }

  CsvImportProgressDialog(
    isVisible = showCsvImportProgress,
    progress = csvImportProgress,
    recentLogs = csvRecentLogs.toList(),
    onDismiss = {},
  )
}
