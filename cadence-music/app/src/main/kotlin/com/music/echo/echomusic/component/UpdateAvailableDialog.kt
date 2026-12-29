package echo.music.iad1tya.echomusic.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.work.WorkInfo
import androidx.work.WorkManager
import echo.music.iad1tya.R
import echo.music.iad1tya.echomusic.updater.CadenceBrandPalette
import echo.music.iad1tya.echomusic.updater.CadenceLinks
import echo.music.iad1tya.echomusic.updater.ChangelogSection
import echo.music.iad1tya.echomusic.updater.canInstallUpdates
import echo.music.iad1tya.echomusic.updater.cancelUpdateDownload
import echo.music.iad1tya.echomusic.updater.downloadmanager.DownloadNotificationManager
import echo.music.iad1tya.echomusic.updater.downloadmanager.UpdateDownloadWorker
import echo.music.iad1tya.echomusic.updater.enqueueUpdateDownload
import echo.music.iad1tya.echomusic.updater.findReadyUpdateApk
import echo.music.iad1tya.echomusic.updater.formatDownloadProgress
import echo.music.iad1tya.echomusic.updater.launchApkInstaller
import echo.music.iad1tya.echomusic.updater.openInstallPermissionSettings
import echo.music.iad1tya.echomusic.updater.supportsInAppInstall
import echo.music.iad1tya.echomusic.updater.validateDownloadedApk
import echo.music.iad1tya.echomusic.updater.CADENCE_UPDATE_WORK_NAME
import echo.music.iad1tya.ui.component.FloatingPlayWaveMark
import echo.music.iad1tya.ui.component.rememberAmbientTimeSeconds
import echo.music.iad1tya.ui.utils.parseMarkdownToSections
import echo.music.iad1tya.ui.utils.parseSimpleMarkdown
import echo.music.iad1tya.ui.utils.safeOpenExternalBrowser
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class DialogDownloadState {
  IDLE,
  DOWNLOADING,
  NEEDS_PERMISSION,
  READY_TO_INSTALL,
  FAILED,
}

/**
 * Optional update prompt with full QuickBuds-style inline download, progress, permission
 * handoff, SHA-256 verification, and install flow directly inside the dialog.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateAvailableDialog(
  version: String,
  changelog: List<ChangelogSection>,
  description: String?,
  apkUrl: String = "",
  sizeMb: String = "",
  sha256: String = "",
  versionCode: Int = 0,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
  val inAppInstallSupported = remember { supportsInAppInstall(context) }
  val ambientTimeSec = rememberAmbientTimeSeconds()

  var downloadState by remember(version) { mutableStateOf(DialogDownloadState.IDLE) }
  var progress by remember(version) { mutableFloatStateOf(-1f) }
  var downloadedBytes by remember(version) { mutableLongStateOf(0L) }
  var totalBytes by remember(version) { mutableLongStateOf(-1L) }
  var speedBps by remember(version) { mutableLongStateOf(-1L) }
  var etaSeconds by remember(version) { mutableLongStateOf(-1L) }
  var downloadedFile by remember(version) { mutableStateOf<File?>(null) }
  var errorText by remember(version) { mutableStateOf<String?>(null) }
  var awaitingPermission by remember(version) { mutableStateOf(false) }
  var autoLaunchAfterFinish by remember(version) { mutableStateOf(false) }

  LaunchedEffect(version, versionCode) {
    DownloadNotificationManager.initialize(context)
    val cached = withContext(Dispatchers.IO) { findReadyUpdateApk(context, version, versionCode) }
    if (cached != null) {
      downloadedFile = cached
      progress = 1f
      downloadState =
        if (canInstallUpdates(context)) DialogDownloadState.READY_TO_INSTALL
        else DialogDownloadState.NEEDS_PERMISSION
    }
  }

  DisposableEffect(lifecycleOwner, context, version) {
    val liveData =
      WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(CADENCE_UPDATE_WORK_NAME)
    val observer = Observer<List<WorkInfo>> { infos ->
      val info = infos?.firstOrNull() ?: return@Observer
      when (info.state) {
        WorkInfo.State.ENQUEUED,
        WorkInfo.State.RUNNING -> {
          val workVersion = info.progress.getString(UpdateDownloadWorker.KEY_VERSION)
          if (workVersion != null && workVersion != version) return@Observer
          downloadState = DialogDownloadState.DOWNLOADING
          progress = info.progress.getFloat(UpdateDownloadWorker.KEY_PROGRESS, progress)
          downloadedBytes =
            info.progress.getLong(UpdateDownloadWorker.KEY_DOWNLOADED_BYTES, downloadedBytes)
          totalBytes = info.progress.getLong(UpdateDownloadWorker.KEY_TOTAL_BYTES, totalBytes)
          speedBps = info.progress.getLong(UpdateDownloadWorker.KEY_SPEED_BPS, speedBps)
          etaSeconds = info.progress.getLong(UpdateDownloadWorker.KEY_ETA_SECONDS, etaSeconds)
          errorText = null
        }
        WorkInfo.State.SUCCEEDED -> {
          val workVersion = info.outputData.getString(UpdateDownloadWorker.KEY_VERSION)
          if (workVersion != null && workVersion != version) return@Observer
          val filePath = info.outputData.getString(UpdateDownloadWorker.KEY_FILE_PATH)
          val file = filePath?.let { File(it) } ?: return@Observer
          coroutineScope.launch {
            val validationError =
              withContext(Dispatchers.IO) {
                validateDownloadedApk(context, file, versionCode)
              }
            if (validationError == null) {
              downloadedFile = file
              progress = 1f
              if (canInstallUpdates(context)) {
                downloadState = DialogDownloadState.READY_TO_INSTALL
                if (autoLaunchAfterFinish) {
                  autoLaunchAfterFinish = false
                  launchApkInstaller(context, file)
                }
              } else {
                downloadState = DialogDownloadState.NEEDS_PERMISSION
              }
            } else if (autoLaunchAfterFinish) {
              autoLaunchAfterFinish = false
              downloadState = DialogDownloadState.FAILED
              errorText = validationError
            }
          }
        }
        WorkInfo.State.FAILED -> {
          if (!autoLaunchAfterFinish && downloadState != DialogDownloadState.DOWNLOADING) {
            return@Observer
          }
          autoLaunchAfterFinish = false
          downloadState = DialogDownloadState.FAILED
          errorText =
            info.outputData.getString(UpdateDownloadWorker.KEY_ERROR)
              ?.takeIf { it.isNotBlank() }
              ?: "Download failed. Check your connection and try again."
        }
        WorkInfo.State.CANCELLED -> {
          autoLaunchAfterFinish = false
          if (downloadState == DialogDownloadState.DOWNLOADING) {
            downloadState = DialogDownloadState.IDLE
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
          downloadState = DialogDownloadState.READY_TO_INSTALL
          launchApkInstaller(context, file)
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  fun startDownload() {
    if (!inAppInstallSupported || !apkUrl.startsWith("https://", ignoreCase = true)) {
      context.safeOpenExternalBrowser(CadenceLinks.DOWNLOAD_HUB)
      return
    }
    errorText = null
    progress = -1f
    downloadedBytes = 0L
    totalBytes = -1L
    autoLaunchAfterFinish = true
    downloadState = DialogDownloadState.DOWNLOADING
    coroutineScope.launch {
      val cachedManifest = echo.music.iad1tya.echomusic.updater.fetchCadenceUpdateManifest(context)
      if (cachedManifest != null && cachedManifest.latestVersionCode == versionCode) {
        val started =
          echo.music.iad1tya.echomusic.updater.enqueueResolvedUpdateDownload(
            context = context,
            manifest = cachedManifest,
            silent = false,
            wifiOnly = false,
            replaceExisting = true,
          )
        if (!started) {
          downloadState = DialogDownloadState.FAILED
          errorText = "This update isn't available for your device architecture."
        }
      } else {
        enqueueUpdateDownload(
          context = context,
          workName = CADENCE_UPDATE_WORK_NAME,
          apkUrl = apkUrl,
          version = version,
          versionCode = versionCode,
          fileSize = sizeMb,
          sha256 = sha256,
          replaceExisting = true,
        )
      }
    }
  }

  val metaLine =
    remember(version, sizeMb) {
      buildList {
        if (version.isNotBlank()) add("v$version")
        if (sizeMb.isNotBlank()) add("$sizeMb MB")
      }.joinToString("  ·  ")
    }

  BasicAlertDialog(onDismissRequest = onDismiss) {
    Surface(
      modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
      shape = RoundedCornerShape(26.dp),
      color = CadenceBrandPalette.SurfaceStrong,
      border = BorderStroke(1.dp, CadenceBrandPalette.HairlineStrong),
      tonalElevation = 0.dp,
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          FloatingPlayWaveMark(
            timeSec = ambientTimeSec,
            modifier = Modifier.size(54.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(CadenceBrandPalette.Mint),
              )
              Text(
                text = "Update available",
                color = CadenceBrandPalette.Mint,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
              )
            }
            Text(
              text = "${echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)} $version",
              color = CadenceBrandPalette.TextPrimary,
              fontSize = 19.sp,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = (-0.3).sp,
            )
            if (metaLine.isNotBlank()) {
              Text(
                text = metaLine,
                color = CadenceBrandPalette.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }

        if (changelog.isNotEmpty() || !description.isNullOrEmpty()) {
          Surface(
            modifier = Modifier.weight(1f, fill = false),
            shape = RoundedCornerShape(16.dp),
            color = CadenceBrandPalette.ObsidianBase,
            border = BorderStroke(1.dp, CadenceBrandPalette.Hairline),
          ) {
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .padding(14.dp)
                  .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "What's new",
                color = CadenceBrandPalette.Lavender,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
              )

              val (effectiveDescription, effectiveSections) =
                remember(changelog, description) {
                  if (changelog.isNotEmpty()) {
                    Pair(description?.takeIf { it.isNotBlank() }, changelog)
                  } else if (!description.isNullOrBlank()) {
                    parseMarkdownToSections(description)
                  } else {
                    Pair(null, emptyList())
                  }
                }

              if (!effectiveDescription.isNullOrBlank()) {
                Text(
                  text = parseSimpleMarkdown(effectiveDescription, CadenceBrandPalette.Mint),
                  color = CadenceBrandPalette.TextMuted,
                  fontSize = 13.sp,
                  lineHeight = 19.sp,
                )
              }

              effectiveSections.forEach { section ->
                section.items.forEach { item ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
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
                      text = parseSimpleMarkdown(item.trim(), CadenceBrandPalette.Mint),
                      color = CadenceBrandPalette.TextPrimary.copy(alpha = 0.9f),
                      fontSize = 13.sp,
                      lineHeight = 18.sp,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }
          }
        }

        AnimatedVisibility(
          visible = downloadState == DialogDownloadState.DOWNLOADING,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (progress >= 0f) {
              LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = CadenceBrandPalette.Mint,
                trackColor = CadenceBrandPalette.Lavender.copy(alpha = 0.22f),
              )
            } else {
              LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = CadenceBrandPalette.Mint,
                trackColor = CadenceBrandPalette.Lavender.copy(alpha = 0.22f),
              )
            }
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
              fontWeight = FontWeight.Medium,
            )
          }
        }

        AnimatedVisibility(
          visible = downloadState == DialogDownloadState.NEEDS_PERMISSION,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          Text(
            text = "Allow ${echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)} to install updates once, then installation will start automatically.",
            color = CadenceBrandPalette.Lavender,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
          )
        }

        AnimatedVisibility(
          visible = !errorText.isNullOrBlank() && downloadState == DialogDownloadState.FAILED,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ErrorOutline,
              contentDescription = null,
              tint = Color(0xFFFCA5A5),
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = errorText.orEmpty(),
              color = Color(0xFFFCA5A5),
              fontSize = 12.sp,
              lineHeight = 16.sp,
              modifier = Modifier.weight(1f),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          TextButton(
            onClick = {
              if (downloadState == DialogDownloadState.FAILED) {
                context.safeOpenExternalBrowser(CadenceLinks.DOWNLOAD_HUB)
              } else {
                context.safeOpenExternalBrowser(CadenceLinks.CHANGELOG)
              }
            },
          ) {
            Text(
              text = if (downloadState == DialogDownloadState.FAILED) "Website" else "Changelog",
              color = CadenceBrandPalette.Lavender,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (downloadState == DialogDownloadState.DOWNLOADING) {
              TextButton(
                onClick = {
                  cancelUpdateDownload(
                    context = context,
                    workName = CADENCE_UPDATE_WORK_NAME,
                    clearPartForVersion = version,
                  )
                  downloadState = DialogDownloadState.IDLE
                  progress = -1f
                  downloadedBytes = 0L
                  totalBytes = -1L
                  speedBps = -1L
                  etaSeconds = -1L
                  autoLaunchAfterFinish = false
                },
              ) {
                Text(
                  text = "Cancel",
                  color = CadenceBrandPalette.TextMuted,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Medium,
                )
              }
              TextButton(onClick = onDismiss) {
                Text(
                  text = "Hide",
                  color = CadenceBrandPalette.Lavender,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            } else {
              TextButton(onClick = onDismiss) {
                Text(
                  text = "Later",
                  color = CadenceBrandPalette.TextMuted,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Medium,
                )
              }

              val (label, icon, onAction) =
                when (downloadState) {
                  DialogDownloadState.IDLE ->
                    Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>(
                      "Update now",
                      Icons.Rounded.Download,
                    ) { startDownload() }
                  DialogDownloadState.NEEDS_PERMISSION ->
                    Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>(
                      "Allow install",
                      Icons.Rounded.Security,
                    ) {
                      awaitingPermission = true
                      openInstallPermissionSettings(context)
                    }
                  DialogDownloadState.READY_TO_INSTALL ->
                    Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>(
                      "Install update",
                      Icons.Rounded.InstallMobile,
                    ) {
                      val file = downloadedFile
                      if (file != null && file.exists()) {
                        if (canInstallUpdates(context)) {
                          launchApkInstaller(context, file)
                        } else {
                          awaitingPermission = true
                          openInstallPermissionSettings(context)
                        }
                      } else {
                        startDownload()
                      }
                    }
                  DialogDownloadState.FAILED ->
                    Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>(
                      "Try again",
                      Icons.Rounded.Refresh,
                    ) { startDownload() }
                  DialogDownloadState.DOWNLOADING ->
                    Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>(
                      "Downloading…",
                      Icons.Rounded.Download,
                    ) {}
                }

              Button(
                onClick = onAction,
                shape = CircleShape,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = CadenceBrandPalette.Mint,
                    contentColor = CadenceBrandPalette.OnMint,
                  ),
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = label,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }
  }
}
