package echo.music.iad1tya.echomusic.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import echo.music.iad1tya.echomusic.updater.CadenceUpdateManifest
import echo.music.iad1tya.echomusic.updater.FORCED_UPDATE_WORK_NAME
import echo.music.iad1tya.echomusic.updater.canInstallUpdates
import echo.music.iad1tya.echomusic.updater.cancelUpdateDownload
import echo.music.iad1tya.echomusic.updater.downloadmanager.DownloadNotificationManager
import echo.music.iad1tya.echomusic.updater.downloadmanager.UpdateDownloadWorker
import echo.music.iad1tya.echomusic.updater.CADENCE_UPDATE_WORK_NAME
import echo.music.iad1tya.echomusic.updater.enqueueResolvedUpdateDownload
import echo.music.iad1tya.echomusic.updater.hasResumableUpdatePart
import kotlinx.coroutines.launch
import echo.music.iad1tya.echomusic.updater.findReadyUpdateApk
import echo.music.iad1tya.echomusic.updater.formatDownloadProgress
import echo.music.iad1tya.echomusic.updater.getUpdateApkFile
import echo.music.iad1tya.echomusic.updater.launchApkInstaller
import echo.music.iad1tya.echomusic.updater.openInstallPermissionSettings
import echo.music.iad1tya.echomusic.updater.supportsInAppInstall
import echo.music.iad1tya.echomusic.updater.validateDownloadedApk
import echo.music.iad1tya.ui.component.CadenceAmbientBackdrop
import echo.music.iad1tya.ui.component.FloatingPlayWaveMark
import echo.music.iad1tya.ui.component.rememberAmbientTimeSeconds
import echo.music.iad1tya.ui.theme.CadenceMotion
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.safeOpenExternalBrowser
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class ForcedDownloadState {
  IDLE,
  DOWNLOADING,
  NEEDS_PERMISSION,
  READY_TO_INSTALL,
  FAILED,
}

/**
 * Clean, distraction-free full-screen update experience matching the animated Cadence Music hero:
 * floating 3D glass Play-Wave mark, live aurora & wave ribbons, crisp headline, inline download
 * progress bar, zero "Later" button, zero changelog wall, and a clear website fallback.
 */
@Composable
fun ForcedUpdateScreen(
  manifest: CadenceUpdateManifest,
  onContinueOffline: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

  BackHandler(enabled = true) {
    onContinueOffline?.invoke()
  }

  var downloadState by remember(manifest.latestVersionCode) {
    mutableStateOf(ForcedDownloadState.IDLE)
  }
  var progress by remember(manifest.latestVersionCode) { mutableFloatStateOf(-1f) }
  var downloadedBytes by remember(manifest.latestVersionCode) { mutableLongStateOf(0L) }
  var totalBytes by remember(manifest.latestVersionCode) { mutableLongStateOf(-1L) }
  var speedBps by remember(manifest.latestVersionCode) { mutableLongStateOf(-1L) }
  var etaSeconds by remember(manifest.latestVersionCode) { mutableLongStateOf(-1L) }
  var downloadedFile by remember(manifest.latestVersionCode) { mutableStateOf<File?>(null) }
  var errorText by remember(manifest.latestVersionCode) { mutableStateOf<String?>(null) }
  var awaitingPermission by remember(manifest.latestVersionCode) { mutableStateOf(false) }
  var autoLaunchAfterFinish by remember(manifest.latestVersionCode) { mutableStateOf(false) }
  var hasResumablePart by remember(manifest.latestVersionCode) { mutableStateOf(false) }
  var showWhatsNew by remember(manifest.latestVersionCode) { mutableStateOf(false) }
  var hasInstallPermission by remember { mutableStateOf(canInstallUpdates(context)) }

  val resolvedTarget = remember(manifest) { manifest.resolveForDevice() }
  val highlights = remember(manifest) { manifest.shortHighlights(limit = 3) }
  val inAppInstallSupported = remember { supportsInAppInstall(context) }
  val ambientTimeSec = rememberAmbientTimeSeconds()

  LaunchedEffect(manifest.latestVersionName, manifest.latestVersionCode) {
    DownloadNotificationManager.initialize(context)
    val (cached, partExists) =
      withContext(Dispatchers.IO) {
        val ready = findReadyUpdateApk(context, manifest.latestVersionName, manifest.latestVersionCode)
        val hasPart = hasResumableUpdatePart(context, manifest.latestVersionName)
        ready to hasPart
      }
    hasResumablePart = partExists
    if (cached != null) {
      downloadedFile = cached
      progress = 1f
      downloadState =
        if (canInstallUpdates(context)) ForcedDownloadState.READY_TO_INSTALL
        else ForcedDownloadState.NEEDS_PERMISSION
    }
  }

  DisposableEffect(lifecycleOwner, context, manifest.latestVersionName, manifest.latestVersionCode) {
    val liveData =
      WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(CADENCE_UPDATE_WORK_NAME)
    val observer = Observer<List<WorkInfo>> { infos ->
      val info = infos?.firstOrNull() ?: return@Observer
      when (info.state) {
        WorkInfo.State.ENQUEUED,
        WorkInfo.State.RUNNING -> {
          val workVersion = info.progress.getString(UpdateDownloadWorker.KEY_VERSION)
          if (workVersion != null && workVersion != manifest.latestVersionName) return@Observer
          downloadState = ForcedDownloadState.DOWNLOADING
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
          if (workVersion != null && workVersion != manifest.latestVersionName) return@Observer
          val filePath = info.outputData.getString(UpdateDownloadWorker.KEY_FILE_PATH)
          val file = filePath?.let { File(it) } ?: return@Observer
          coroutineScope.launch {
            val validationError =
              withContext(Dispatchers.IO) {
                validateDownloadedApk(context, file, manifest.latestVersionCode)
              }
            if (validationError == null) {
              downloadedFile = file
              progress = 1f
              if (canInstallUpdates(context)) {
                downloadState = ForcedDownloadState.READY_TO_INSTALL
                if (autoLaunchAfterFinish) {
                  autoLaunchAfterFinish = false
                  launchApkInstaller(context, file)
                }
              } else {
                downloadState = ForcedDownloadState.NEEDS_PERMISSION
              }
            } else if (autoLaunchAfterFinish) {
              autoLaunchAfterFinish = false
              downloadState = ForcedDownloadState.FAILED
              errorText = validationError
            }
          }
        }
        WorkInfo.State.FAILED -> {
          if (!autoLaunchAfterFinish && downloadState != ForcedDownloadState.DOWNLOADING) {
            return@Observer
          }
          autoLaunchAfterFinish = false
          downloadState = ForcedDownloadState.FAILED
          speedBps = -1L
          etaSeconds = -1L
          hasResumablePart = hasResumableUpdatePart(context, manifest.latestVersionName)
          errorText =
            info.outputData.getString(UpdateDownloadWorker.KEY_ERROR)
              ?.takeIf { it.isNotBlank() }
              ?: "Download failed. Try again or download from website."
        }
        WorkInfo.State.CANCELLED -> {
          autoLaunchAfterFinish = false
          if (downloadState == ForcedDownloadState.DOWNLOADING) {
            downloadState = ForcedDownloadState.IDLE
            progress = -1f
            downloadedBytes = 0L
            totalBytes = -1L
            speedBps = -1L
            etaSeconds = -1L
            hasResumablePart = hasResumableUpdatePart(context, manifest.latestVersionName)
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
      if (event == Lifecycle.Event.ON_RESUME) {
        val allowed = canInstallUpdates(context)
        hasInstallPermission = allowed
        if (awaitingPermission) {
          awaitingPermission = false
          val file = downloadedFile
          if (file != null && file.exists() && allowed) {
            downloadState = ForcedDownloadState.READY_TO_INSTALL
            launchApkInstaller(context, file)
          }
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  fun startDownload() {
    val targetUrl = resolvedTarget.apkUrl
    if (!inAppInstallSupported || targetUrl.isBlank()) {
      context.safeOpenExternalBrowser(CadenceLinks.DOWNLOAD_HUB)
      return
    }
    errorText = null
    if (!hasResumablePart) {
      progress = -1f
      downloadedBytes = 0L
      totalBytes = -1L
    }
    speedBps = -1L
    etaSeconds = -1L
    autoLaunchAfterFinish = true
    downloadState = ForcedDownloadState.DOWNLOADING

    coroutineScope.launch {
      enqueueResolvedUpdateDownload(
        context = context,
        manifest = manifest,
        silent = false,
        wifiOnly = false,
        replaceExisting = !hasResumablePart,
      )
    }
  }

  val screenBg =
    when {
      isNothing -> nothingTokens.canvas
      isDark -> CadenceBrandPalette.ObsidianBase
      else -> MaterialTheme.colorScheme.background
    }
  val titleColor =
    when {
      isNothing -> nothingTokens.textPrimary
      isDark -> CadenceBrandPalette.TextPrimary
      else -> MaterialTheme.colorScheme.onSurface
    }
  val mutedColor =
    when {
      isNothing -> nothingTokens.textSecondary
      isDark -> CadenceBrandPalette.TextMuted
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  val accentColor = if (isNothing) NothingRed else CadenceBrandPalette.Mint
  val secondaryAccent = if (isNothing) NothingRed else CadenceBrandPalette.Lavender
  val primaryButtonBg = if (isNothing) NothingRed else CadenceBrandPalette.Mint
  val primaryButtonFg = if (isNothing) Color.White else CadenceBrandPalette.OnMint

  val metaLine =
    remember(manifest.latestVersionName, resolvedTarget.sizeMb) {
      buildList {
        if (manifest.latestVersionName.isNotBlank()) add("v${manifest.latestVersionName}")
        if (resolvedTarget.sizeMb.isNotBlank()) add("${resolvedTarget.sizeMb} MB")
      }.joinToString("  ·  ")
    }

  val buttonInteraction = remember { MutableInteractionSource() }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(screenBg)
        .pointerInput(Unit) {
          awaitPointerEventScope {
            while (true) {
              awaitPointerEvent()
            }
          }
        },
  ) {
    // Full-bleed live animated aurora, flowing wave ribbons, and twinkling dust
    if (!isNothing && isDark) {
      CadenceAmbientBackdrop(
        timeSec = ambientTimeSec,
        spotifySpotlight = downloadState == ForcedDownloadState.READY_TO_INSTALL,
        modifier = Modifier.fillMaxSize(),
      )
    } else if (!isNothing) {
      Box(
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(360.dp)
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    CadenceBrandPalette.Violet.copy(alpha = 0.12f),
                    CadenceBrandPalette.Mint.copy(alpha = 0.05f),
                    Color.Transparent,
                  ),
              ),
            ),
      )
    }

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 28.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Minimal brand mark header (matches ConnectAccountsScreen)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
      ) {
        val brandContext = LocalContext.current
        val activeAppName = echo.music.iad1tya.utils.IconUtils.getActiveAppName(brandContext)
        Icon(
          painter = painterResource(echo.music.iad1tya.utils.IconUtils.getActiveWidgetLogoRes(brandContext)),
          contentDescription = null,
          tint = if (isNothing) nothingTokens.textPrimary else Color.Unspecified,
          modifier = Modifier.size(26.dp),
        )
        Text(
          text = activeAppName,
          color = titleColor,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.3).sp,
        )
      }

      // Spacious animated hero center — zero boxes, zero pills, zero changelog clutter
      Column(
        modifier =
          Modifier
            .weight(1f)
            .widthIn(max = 360.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        if (isNothing) {
          Surface(
            shape = RoundedCornerShape(28.dp),
            color = nothingTokens.surface1,
            border = BorderStroke(1.dp, nothingTokens.border),
            modifier = Modifier.size(92.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              val brandContext = LocalContext.current
              Icon(
                painter = painterResource(echo.music.iad1tya.utils.IconUtils.getActiveWidgetLogoRes(brandContext)),
                contentDescription = echo.music.iad1tya.utils.IconUtils.getActiveAppName(brandContext),
                tint = nothingTokens.textPrimary,
                modifier = Modifier.size(52.dp),
              )
            }
          }
        } else {
          FloatingPlayWaveMark(
            timeSec = ambientTimeSec,
            modifier = Modifier.size(132.dp),
          )
        }

        Spacer(Modifier.height(26.dp))

        Text(
          text = "Update available",
          color = titleColor,
          fontSize = 36.sp,
          lineHeight = 40.sp,
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = (-0.9).sp,
          textAlign = TextAlign.Center,
        )

        if (metaLine.isNotBlank()) {
          Spacer(Modifier.height(10.dp))
          Text(
            text = metaLine,
            color = accentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
          )
        }

        Spacer(Modifier.height(14.dp))

        AnimatedContent(
          targetState = downloadState,
          transitionSpec = { fadeIn(CadenceMotion.contentCrossfadeSpec()) togetherWith fadeOut(CadenceMotion.contentCrossfadeSpec()) },
          label = "updateSubtitle",
        ) { state ->
          val subtitle =
            when (state) {
              ForcedDownloadState.IDLE ->
                "Install the latest build to keep listening with the newest fixes and improvements."
              ForcedDownloadState.DOWNLOADING ->
                "Downloading right inside ${echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)}. Keep this screen open for a moment."
              ForcedDownloadState.NEEDS_PERMISSION ->
                "Allow install permission once in Settings — the installer will open right when you return."
              ForcedDownloadState.READY_TO_INSTALL ->
                "Verified and ready. Tap below to finish installing with all your data kept."
              ForcedDownloadState.FAILED ->
                "Download didn't finish. Retry below or grab the APK directly from our website."
            }
          Text(
            text = subtitle,
            color = mutedColor,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 310.dp),
          )
        }
      }

      // Clean bottom action dock — NO "Later" button
      Column(
        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        AnimatedVisibility(
          visible = downloadState == ForcedDownloadState.DOWNLOADING,
          enter = fadeIn(CadenceMotion.contentCrossfadeSpec()),
          exit = fadeOut(CadenceMotion.contentCrossfadeSpec()),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (progress >= 0f) {
              LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = accentColor,
                trackColor = Color.White.copy(alpha = 0.14f),
              )
            } else {
              LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = accentColor,
                trackColor = Color.White.copy(alpha = 0.14f),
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
              color = titleColor.copy(alpha = 0.86f),
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Medium,
              textAlign = TextAlign.Center,
            )
          }
        }

        // Compact expandable 3-bullet "What's new" highlights (keeps hero clean)
        AnimatedVisibility(
          visible = showWhatsNew && highlights.isNotEmpty(),
          enter = fadeIn() + expandVertically(),
          exit = fadeOut() + shrinkVertically(),
        ) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isNothing) nothingTokens.surface1 else Color.White.copy(alpha = 0.06f),
            border =
              BorderStroke(
                1.dp,
                if (isNothing) nothingTokens.border else Color.White.copy(alpha = 0.12f),
              ),
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp).animateContentSize(),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              highlights.forEach { bullet ->
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .padding(top = 6.dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                  )
                  Text(
                    text = bullet,
                    color = titleColor.copy(alpha = 0.88f),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
              TextButton(
                onClick = { context.safeOpenExternalBrowser(CadenceLinks.CHANGELOG) },
                modifier = Modifier.align(Alignment.End).height(32.dp),
              ) {
                Text(
                  text = "Full changelog",
                  color = secondaryAccent,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }

        // Friendly 1-time permission tip shown only before unknown-sources permission is granted
        AnimatedVisibility(
          visible =
            inAppInstallSupported &&
              !hasInstallPermission &&
              downloadState != ForcedDownloadState.NEEDS_PERMISSION &&
              downloadState != ForcedDownloadState.FAILED,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          Text(
            text = "First time: you'll turn on 'Allow from this source' once.",
            color = mutedColor,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 10.dp),
          )
        }

        AnimatedVisibility(
          visible = !errorText.isNullOrBlank() && downloadState == ForcedDownloadState.FAILED,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.ErrorOutline,
              contentDescription = null,
              tint = CadenceTokens.negative,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = errorText.orEmpty(),
              color = CadenceTokens.negative,
              fontSize = 12.5.sp,
              textAlign = TextAlign.Center,
              modifier = Modifier.weight(1f, fill = false),
            )
          }
        }

        val (buttonLabel, buttonIcon, onAction) =
          when (downloadState) {
            ForcedDownloadState.IDLE ->
              Triple<String, ImageVector, () -> Unit>(
                if (hasResumablePart) "Resume update" else "Update now",
                Icons.Rounded.Download,
              ) {
                startDownload()
              }
            ForcedDownloadState.DOWNLOADING ->
              Triple<String, ImageVector, () -> Unit>(
                if (progress > 0f) "Downloading ${(progress * 100).toInt()}%" else "Downloading…",
                Icons.Rounded.Download,
              ) {}
            ForcedDownloadState.NEEDS_PERMISSION ->
              Triple<String, ImageVector, () -> Unit>("Allow install", Icons.Rounded.Security) {
                awaitingPermission = true
                openInstallPermissionSettings(context)
              }
            ForcedDownloadState.READY_TO_INSTALL ->
              Triple<String, ImageVector, () -> Unit>(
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
            ForcedDownloadState.FAILED ->
              Triple<String, ImageVector, () -> Unit>(
                if (hasResumablePart) "Resume update" else "Try again",
                Icons.Rounded.Refresh,
              ) {
                startDownload()
              }
          }

        Button(
          onClick = onAction,
          enabled = downloadState != ForcedDownloadState.DOWNLOADING,
          shape = CircleShape,
          interactionSource = buttonInteraction,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = primaryButtonBg,
              contentColor = primaryButtonFg,
              disabledContainerColor = primaryButtonBg.copy(alpha = 0.42f),
              disabledContentColor = primaryButtonFg.copy(alpha = 0.82f),
            ),
          modifier =
            Modifier.fillMaxWidth().height(54.dp).cadencePressScale(buttonInteraction),
        ) {
          Icon(
            imageVector = buttonIcon,
            contentDescription = null,
            modifier = Modifier.size(19.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = buttonLabel,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
          )
        }

        Spacer(Modifier.height(6.dp))

        // Always-available clean fallback: not downloading? Go to website.
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (downloadState == ForcedDownloadState.DOWNLOADING) {
            TextButton(
              onClick = {
                cancelUpdateDownload(
                  context = context,
                  workName = CADENCE_UPDATE_WORK_NAME,
                  clearPartForVersion = manifest.latestVersionName,
                )
                autoLaunchAfterFinish = false
                downloadState = ForcedDownloadState.IDLE
                progress = -1f
                downloadedBytes = 0L
                totalBytes = -1L
                speedBps = -1L
                etaSeconds = -1L
                hasResumablePart = false
              },
              modifier = Modifier.height(44.dp),
            ) {
              Text(
                text = "Cancel",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = CadenceTokens.negative,
              )
            }
            Text(text = "·", color = mutedColor, fontSize = 13.sp)
          } else {
            TextButton(
              onClick = {
                if (highlights.isNotEmpty()) {
                  showWhatsNew = !showWhatsNew
                } else {
                  context.safeOpenExternalBrowser(CadenceLinks.CHANGELOG)
                }
              },
              modifier = Modifier.height(44.dp),
            ) {
              Text(
                text = if (showWhatsNew) "Hide notes" else "What's new",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = secondaryAccent,
              )
            }
            Text(text = "·", color = mutedColor, fontSize = 13.sp)
          }
          TextButton(
            onClick = { context.safeOpenExternalBrowser(CadenceLinks.DOWNLOAD_HUB) },
            modifier = Modifier.height(44.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.OpenInBrowser,
              contentDescription = null,
              tint = mutedColor,
              modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
              text = "Download from website",
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Medium,
              color = mutedColor,
            )
          }
        }
        if (onContinueOffline != null) {
          TextButton(
            onClick = onContinueOffline,
            modifier = Modifier.height(40.dp),
          ) {
            Text(
              text = "Continue offline",
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
              color = mutedColor,
            )
          }
        }
      }
    }
  }
}
