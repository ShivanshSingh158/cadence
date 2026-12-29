package echo.music.iad1tya.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import androidx.work.WorkInfo
import androidx.work.WorkManager
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.echomusic.updater.AppLinksStatus
import echo.music.iad1tya.echomusic.updater.AppLinksVerifier
import echo.music.iad1tya.echomusic.updater.AutoDownloadMode
import echo.music.iad1tya.echomusic.updater.CadenceBrandPalette
import echo.music.iad1tya.echomusic.updater.CadenceLinks
import echo.music.iad1tya.echomusic.updater.CadenceUpdateManifest
import echo.music.iad1tya.echomusic.updater.autoClearOldApks
import echo.music.iad1tya.echomusic.updater.canInstallUpdates
import echo.music.iad1tya.echomusic.updater.cancelUpdateDownload
import echo.music.iad1tya.echomusic.updater.downloadmanager.DownloadNotificationManager
import echo.music.iad1tya.echomusic.updater.downloadmanager.UpdateDownloadWorker
import echo.music.iad1tya.echomusic.updater.enqueueUpdateDownload
import echo.music.iad1tya.echomusic.updater.fetchCadenceUpdateManifest
import echo.music.iad1tya.echomusic.updater.findReadyUpdateApk
import echo.music.iad1tya.echomusic.updater.formatDownloadProgress
import echo.music.iad1tya.echomusic.updater.getAutoDownloadMode
import echo.music.iad1tya.echomusic.updater.CADENCE_UPDATE_WORK_NAME
import echo.music.iad1tya.echomusic.updater.enqueueResolvedUpdateDownload
import echo.music.iad1tya.echomusic.updater.launchApkInstaller
import echo.music.iad1tya.echomusic.updater.openInstallPermissionSettings
import echo.music.iad1tya.echomusic.updater.saveAutoDownloadMode
import echo.music.iad1tya.echomusic.updater.supportsInAppInstall
import echo.music.iad1tya.echomusic.updater.validateDownloadedApk
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.ui.utils.safeOpenExternalBrowser
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SettingsDownloadState {
  IDLE,
  DOWNLOADING,
  NEEDS_PERMISSION,
  READY_TO_INSTALL,
  FAILED,
}

/**
 * In-app Update Hub unified with the live Violet-Obsidian + Electric Violet + Cyan-Mint website.
 * Fetches live release metadata from CadenceLinks.API_VERSION, downloads & verifies SHA-256
 * directly via UpdateDownloadWorker, and surfaces clean website / changelog / verify links.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null,
) {
  val scrollState = rememberScrollState()
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  val inAppInstallSupported = remember { supportsInAppInstall(context) }
  val appLinksStatus = remember { AppLinksVerifier.checkStatus(context) }

  var isChecking by remember { mutableStateOf(true) }
  var checkFailed by remember { mutableStateOf(false) }
  var manifest by remember { mutableStateOf<CadenceUpdateManifest?>(null) }

  var downloadState by remember { mutableStateOf(SettingsDownloadState.IDLE) }
  var progress by remember { mutableFloatStateOf(-1f) }
  var downloadedBytes by remember { mutableLongStateOf(0L) }
  var totalBytes by remember { mutableLongStateOf(-1L) }
  var speedBps by remember { mutableLongStateOf(-1L) }
  var etaSeconds by remember { mutableLongStateOf(-1L) }
  var downloadedFile by remember { mutableStateOf<File?>(null) }
  var awaitingPermission by remember { mutableStateOf(false) }
  var autoLaunchAfterFinish by remember { mutableStateOf(false) }
  var downloadError by remember { mutableStateOf<String?>(null) }
  var showChecksum by remember { mutableStateOf(false) }
  var copiedSha by remember { mutableStateOf(false) }
  var autoDownloadMode by remember { mutableStateOf(getAutoDownloadMode(context)) }

  fun checkNow() {
    scope.launch {
      isChecking = true
      checkFailed = false
      val fetched = fetchCadenceUpdateManifest(context)
      if (fetched != null) {
        manifest = fetched
        if (fetched.isUpdateAvailable) {
          val keepName =
            echo.music.iad1tya.echomusic.updater.getUpdateApkFile(context, fetched.latestVersionName).name
          withContext(Dispatchers.IO) { autoClearOldApks(context, keepFileName = keepName) }
          val cached =
            withContext(Dispatchers.IO) {
              findReadyUpdateApk(context, fetched.latestVersionName, fetched.latestVersionCode)
            }
          if (cached != null) {
            downloadedFile = cached
            progress = 1f
            downloadState =
              if (canInstallUpdates(context)) SettingsDownloadState.READY_TO_INSTALL
              else SettingsDownloadState.NEEDS_PERMISSION
          }
        }
      } else {
        checkFailed = true
      }
      isChecking = false
    }
  }

  LaunchedEffect(Unit) {
    DownloadNotificationManager.initialize(context)
    checkNow()
  }

  LaunchedEffect(copiedSha) {
    if (copiedSha) {
      delay(1800)
      copiedSha = false
    }
  }

  DisposableEffect(lifecycleOwner, context, manifest?.latestVersionName, manifest?.latestVersionCode) {
    val liveData =
      WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(CADENCE_UPDATE_WORK_NAME)
    val observer = Observer<List<WorkInfo>> { infos ->
      val info = infos?.firstOrNull() ?: return@Observer
      val targetVersion = manifest?.latestVersionName
      val targetVersionCode = manifest?.latestVersionCode ?: 0
      when (info.state) {
        WorkInfo.State.ENQUEUED,
        WorkInfo.State.RUNNING -> {
          val workVersion = info.progress.getString(UpdateDownloadWorker.KEY_VERSION)
          if (targetVersion != null && workVersion != null && workVersion != targetVersion) {
            return@Observer
          }
          downloadState = SettingsDownloadState.DOWNLOADING
          progress = info.progress.getFloat(UpdateDownloadWorker.KEY_PROGRESS, progress)
          downloadedBytes =
            info.progress.getLong(UpdateDownloadWorker.KEY_DOWNLOADED_BYTES, downloadedBytes)
          totalBytes = info.progress.getLong(UpdateDownloadWorker.KEY_TOTAL_BYTES, totalBytes)
          speedBps = info.progress.getLong(UpdateDownloadWorker.KEY_SPEED_BPS, speedBps)
          etaSeconds = info.progress.getLong(UpdateDownloadWorker.KEY_ETA_SECONDS, etaSeconds)
          downloadError = null
        }
        WorkInfo.State.SUCCEEDED -> {
          val workVersion = info.outputData.getString(UpdateDownloadWorker.KEY_VERSION)
          if (targetVersion != null && workVersion != null && workVersion != targetVersion) {
            return@Observer
          }
          val filePath = info.outputData.getString(UpdateDownloadWorker.KEY_FILE_PATH)
          val file = filePath?.let { File(it) } ?: return@Observer
          scope.launch {
            val validationError =
              withContext(Dispatchers.IO) {
                validateDownloadedApk(context, file, targetVersionCode)
              }
            if (validationError == null) {
              downloadedFile = file
              progress = 1f
              if (canInstallUpdates(context)) {
                downloadState = SettingsDownloadState.READY_TO_INSTALL
                if (autoLaunchAfterFinish) {
                  autoLaunchAfterFinish = false
                  launchApkInstaller(context, file)
                }
              } else {
                downloadState = SettingsDownloadState.NEEDS_PERMISSION
              }
            } else if (autoLaunchAfterFinish) {
              autoLaunchAfterFinish = false
              downloadState = SettingsDownloadState.FAILED
              downloadError = validationError
            }
          }
        }
        WorkInfo.State.FAILED -> {
          if (!autoLaunchAfterFinish && downloadState != SettingsDownloadState.DOWNLOADING) {
            return@Observer
          }
          autoLaunchAfterFinish = false
          downloadState = SettingsDownloadState.FAILED
          downloadError =
            info.outputData.getString(UpdateDownloadWorker.KEY_ERROR)
              ?.takeIf { it.isNotBlank() }
              ?: "Download failed. Check your connection and try again."
        }
        WorkInfo.State.CANCELLED -> {
          autoLaunchAfterFinish = false
          if (downloadState == SettingsDownloadState.DOWNLOADING) {
            downloadState = SettingsDownloadState.IDLE
            progress = -1f
            downloadedBytes = 0L
            totalBytes = -1L
          }
        }
        else -> Unit
      }
    }
    liveData.observe(lifecycleOwner, observer)
    onDispose { liveData.removeObserver(observer) }
  }

  DisposableEffect(lifecycleOwner, awaitingPermission, downloadedFile) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME && awaitingPermission) {
        awaitingPermission = false
        val file = downloadedFile
        if (file != null && file.exists() && canInstallUpdates(context)) {
          downloadState = SettingsDownloadState.READY_TO_INSTALL
          launchApkInstaller(context, file)
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  fun startDownload(target: CadenceUpdateManifest) {
    val resolved = target.resolveForDevice()
    if (!inAppInstallSupported || resolved.apkUrl.isBlank()) {
      context.safeOpenExternalBrowser(CadenceLinks.DOWNLOAD_HUB)
      return
    }
    downloadError = null
    progress = -1f
    downloadedBytes = 0L
    totalBytes = -1L
    speedBps = -1L
    etaSeconds = -1L
    autoLaunchAfterFinish = true
    downloadState = SettingsDownloadState.DOWNLOADING

    scope.launch {
      enqueueResolvedUpdateDownload(
        context = context,
        manifest = target,
        silent = false,
        wifiOnly = false,
        replaceExisting = true,
      )
    }
  }

  val live = manifest
  val resolvedLive = remember(live) { live?.resolveForDevice() }
  val updateAvailable = live?.isUpdateAvailable == true

  Box(
    modifier = Modifier.fillMaxSize().background(echo.music.iad1tya.ui.theme.CadenceTokens.canvas),
  ) {
    Column(
      Modifier
        .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal))
        .verticalScroll(scrollState)
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Spacer(
        Modifier.windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top),
        ),
      )
      Spacer(Modifier.height(64.dp))

      // Hero Release Status Card
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = CadenceBrandPalette.SurfaceStrong,
        border =
          BorderStroke(
            1.dp,
            if (updateAvailable) CadenceBrandPalette.Mint.copy(alpha = 0.42f)
            else CadenceBrandPalette.Hairline,
          ),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = CadenceBrandPalette.ObsidianBase,
              border = BorderStroke(1.dp, CadenceBrandPalette.HairlineStrong),
              modifier = Modifier.size(56.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  painter = painterResource(echo.music.iad1tya.utils.IconUtils.getActiveWidgetLogoRes(context)),
                  contentDescription = echo.music.iad1tya.utils.IconUtils.getActiveAppName(context),
                  tint = Color.Unspecified,
                  modifier = Modifier.size(32.dp),
                )
              }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              when {
                isChecking -> {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(14.dp),
                      strokeWidth = 2.dp,
                      color = CadenceBrandPalette.Mint,
                    )
                    Text(
                      text = "Checking for updates…",
                      color = CadenceBrandPalette.TextPrimary,
                      fontSize = 15.sp,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
                updateAvailable && live != null -> {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                  ) {
                    Box(
                      modifier =
                        Modifier
                          .size(8.dp)
                          .clip(CircleShape)
                          .background(CadenceBrandPalette.Mint),
                    )
                    Text(
                      text = "Update available",
                      color = CadenceBrandPalette.Mint,
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                  Text(
                    text = "${echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)} v${live.latestVersionName}",
                    color = CadenceBrandPalette.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                  )
                }
                checkFailed -> {
                  Text(
                    text = "Couldn't reach update server",
                    color = CadenceBrandPalette.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
                else -> {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.CheckCircle,
                      contentDescription = null,
                      tint = CadenceBrandPalette.Mint,
                      modifier = Modifier.size(17.dp),
                    )
                    Text(
                      text = "You're up to date",
                      color = CadenceBrandPalette.Mint,
                      fontSize = 15.sp,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }

              Text(
                text =
                  buildString {
                    append("Installed v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    if (resolvedLive != null && resolvedLive.sizeMb.isNotBlank()) {
                      append("  ·  ${resolvedLive.sizeMb} MB")
                    }
                  },
                color = CadenceBrandPalette.TextMuted,
                fontSize = 12.5.sp,
              )
              if (live != null && live.releaseDate.isNotBlank()) {
                Text(
                  text = "Released ${live.releaseDate}",
                  color = CadenceBrandPalette.TextMuted,
                  fontSize = 12.sp,
                )
              }
            }
          }

          if (downloadState == SettingsDownloadState.DOWNLOADING) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              if (progress >= 0f) {
                LinearProgressIndicator(
                  progress = { progress.coerceIn(0f, 1f) },
                  modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                  color = CadenceBrandPalette.Mint,
                  trackColor = CadenceBrandPalette.Lavender.copy(alpha = 0.2f),
                )
              } else {
                LinearProgressIndicator(
                  modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                  color = CadenceBrandPalette.Mint,
                  trackColor = CadenceBrandPalette.Lavender.copy(alpha = 0.2f),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text =
                    formatDownloadProgress(
                      downloadedBytes = downloadedBytes,
                      totalBytes = totalBytes,
                      progress = progress,
                      speedBytesPerSec = speedBps,
                      etaSeconds = etaSeconds,
                    ),
                  color = CadenceBrandPalette.TextMuted,
                  fontSize = 12.sp,
                  modifier = Modifier.weight(1f),
                )
                TextButton(
                  onClick = {
                    cancelUpdateDownload(
                      context = context,
                      workName = CADENCE_UPDATE_WORK_NAME,
                      clearPartForVersion = live?.latestVersionName,
                    )
                    autoLaunchAfterFinish = false
                    downloadState = SettingsDownloadState.IDLE
                    progress = -1f
                    downloadedBytes = 0L
                    totalBytes = -1L
                    speedBps = -1L
                    etaSeconds = -1L
                  },
                ) {
                  Text(
                    text = "Cancel",
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
            }
          }

          downloadError?.let { err ->
            Text(
              text = err,
              color = Color(0xFFFCA5A5),
              fontSize = 12.5.sp,
            )
          }

          if (updateAvailable && live != null) {
            val (btnText, btnIcon, onClick) =
              when (downloadState) {
                SettingsDownloadState.IDLE ->
                  Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>(
                    "Download now",
                    Icons.Rounded.Download,
                  ) { startDownload(live) }
                SettingsDownloadState.DOWNLOADING ->
                  Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>(
                    if (progress > 0f) "Downloading ${(progress * 100).toInt()}%" else "Downloading…",
                    Icons.Rounded.Download,
                  ) {}
                SettingsDownloadState.NEEDS_PERMISSION ->
                  Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>(
                    "Allow install",
                    Icons.Rounded.Security,
                  ) {
                    awaitingPermission = true
                    openInstallPermissionSettings(context)
                  }
                SettingsDownloadState.READY_TO_INSTALL ->
                  Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>(
                    "Install update",
                    Icons.Rounded.InstallMobile,
                  ) {
                    val file = downloadedFile
                    if (file != null && file.exists()) {
                      if (canInstallUpdates(context)) launchApkInstaller(context, file)
                      else {
                        awaitingPermission = true
                        openInstallPermissionSettings(context)
                      }
                    } else {
                      startDownload(live)
                    }
                  }
                SettingsDownloadState.FAILED ->
                  Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>(
                    "Try again",
                    Icons.Rounded.Refresh,
                  ) { startDownload(live) }
              }

            Button(
              onClick = onClick,
              enabled = downloadState != SettingsDownloadState.DOWNLOADING,
              shape = CircleShape,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = CadenceBrandPalette.Mint,
                  contentColor = CadenceBrandPalette.OnMint,
                  disabledContainerColor = CadenceBrandPalette.Mint.copy(alpha = 0.45f),
                  disabledContentColor = CadenceBrandPalette.OnMint.copy(alpha = 0.78f),
                ),
              modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
              Icon(imageVector = btnIcon, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text(text = btnText, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            }
          } else {
            OutlinedButton(
              onClick = { checkNow() },
              enabled = !isChecking,
              shape = CircleShape,
              border = BorderStroke(1.dp, CadenceBrandPalette.HairlineStrong),
              modifier = Modifier.fillMaxWidth().height(46.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = CadenceBrandPalette.Mint,
                modifier = Modifier.size(17.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = if (isChecking) "Checking…" else "Check again",
                color = CadenceBrandPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }

      // What's new card from live manifest
      val notes =
        remember(live) {
          live?.changelog?.flatMap { it.items }?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        }
      if (notes.isNotEmpty()) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = CadenceBrandPalette.SurfaceStrong,
          border = BorderStroke(1.dp, CadenceBrandPalette.Hairline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "What's new in v${live?.latestVersionName}",
              color = CadenceBrandPalette.Lavender,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
            )
            notes.forEach { item ->
              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Box(
                  modifier =
                    Modifier
                      .padding(top = 7.dp)
                      .size(5.dp)
                      .clip(CircleShape)
                      .background(CadenceBrandPalette.Mint),
                )
                Text(
                  text = item,
                  color = CadenceBrandPalette.TextPrimary.copy(alpha = 0.88f),
                  fontSize = 13.5.sp,
                  lineHeight = 19.sp,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }

      // Expandable copyable SHA-256 verification card (matches resolved ABI APK!)
      val sha = resolvedLive?.sha256.orEmpty()
      if (sha.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = CadenceBrandPalette.SurfaceStrong,
          border = BorderStroke(1.dp, CadenceBrandPalette.Hairline),
          modifier = Modifier.fillMaxWidth().animateContentSize(),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clickable { showChecksum = !showChecksum }
                  .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.VerifiedUser,
                contentDescription = null,
                tint = CadenceBrandPalette.Mint,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = "Verify APK checksum (SHA-256)",
                color = CadenceBrandPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
              )
              Icon(
                imageVector = if (showChecksum) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = CadenceBrandPalette.TextMuted,
              )
            }
            if (showChecksum) {
              Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = sha,
                  color = CadenceBrandPalette.TextMuted,
                  fontFamily = FontFamily.Monospace,
                  fontSize = 11.5.sp,
                  lineHeight = 16.sp,
                )
                TextButton(
                  onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Cadence SHA-256", sha))
                    copiedSha = true
                  },
                ) {
                  Icon(
                    imageVector = if (copiedSha) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = CadenceBrandPalette.Mint,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = if (copiedSha) "Copied checksum" else "Copy checksum",
                    color = CadenceBrandPalette.Mint,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
            }
          }
        }
      }

      // Auto-download preference card (Always / Wi-Fi only / Off)
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = CadenceBrandPalette.SurfaceStrong,
        border = BorderStroke(1.dp, CadenceBrandPalette.Hairline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Auto-download updates",
            color = CadenceBrandPalette.TextPrimary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Downloads quietly in the background so updates are ready instantly.",
            color = CadenceBrandPalette.TextMuted,
            fontSize = 12.sp,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(
              AutoDownloadMode.ALWAYS to "Always",
              AutoDownloadMode.WIFI_ONLY to "Wi-Fi only",
              AutoDownloadMode.OFF to "Off",
            ).forEach { (mode, label) ->
              val selected = autoDownloadMode == mode
              Surface(
                shape = CircleShape,
                color =
                  if (selected) CadenceBrandPalette.Mint.copy(alpha = 0.18f)
                  else CadenceBrandPalette.ObsidianBase,
                border =
                  BorderStroke(
                    1.dp,
                    if (selected) CadenceBrandPalette.Mint
                    else CadenceBrandPalette.HairlineStrong,
                  ),
                modifier =
                  Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .clickable {
                      autoDownloadMode = mode
                      saveAutoDownloadMode(context, mode)
                    },
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(vertical = 9.dp),
                ) {
                  Text(
                    text = label,
                    color =
                      if (selected) CadenceBrandPalette.Mint
                      else CadenceBrandPalette.TextMuted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
      }

      // Clean unified website links (zero ads!)
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = CadenceBrandPalette.SurfaceStrong,
        border = BorderStroke(1.dp, CadenceBrandPalette.Hairline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          UpdateLinkRow(
            icon = Icons.Outlined.Language,
            title = "Download from website",
            subtitle = "Signed release hub · no ads, ever",
            onClick = { context.safeOpenExternalBrowser(CadenceLinks.DOWNLOAD_HUB) },
          )
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CadenceBrandPalette.Hairline),
          )
          UpdateLinkRow(
            icon = Icons.Outlined.History,
            title = "Full changelog",
            subtitle = "Every release note on cadenceplay.vercel.app",
            onClick = { context.safeOpenExternalBrowser(CadenceLinks.CHANGELOG) },
          )
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(CadenceBrandPalette.Hairline),
          )
          UpdateLinkRow(
            icon = Icons.Outlined.VerifiedUser,
            title = "Verify & App Links",
            subtitle = AppLinksVerifier.statusSubtitle(appLinksStatus),
            onClick = {
              if (appLinksStatus == AppLinksStatus.NOT_VERIFIED) {
                AppLinksVerifier.openAppLinksSettings(context)
              } else {
                context.safeOpenExternalBrowser(CadenceLinks.VERIFY)
              }
            },
          )
        }
      }

      Spacer(Modifier.height(24.dp))
      Spacer(
        Modifier.windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom),
        ),
      )
    }

    TopAppBar(
      title = {
        Text(
          stringResource(R.string.update_settings_title),
          color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
          fontWeight = FontWeight.Bold,
        )
      },
      navigationIcon = {
        IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
          Icon(
            painterResource(R.drawable.arrow_back),
            contentDescription = "Back",
            tint = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
          )
        }
      },
      colors =
        TopAppBarDefaults.topAppBarColors(
          containerColor = echo.music.iad1tya.ui.theme.CadenceTokens.canvas.copy(alpha = 0.94f),
        ),
    )
  }
}

@Composable
private fun UpdateLinkRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 14.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = CadenceBrandPalette.Lavender,
      modifier = Modifier.size(20.dp),
    )
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        color = CadenceBrandPalette.TextPrimary,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = subtitle,
        color = CadenceBrandPalette.TextMuted,
        fontSize = 12.5.sp,
      )
    }
  }
}
