package echo.music.iad1tya.echomusic.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.R
import echo.music.iad1tya.net.CadenceHttpClient
import okhttp3.CacheControl
import okhttp3.Request
import okhttp3.ResponseBody
import echo.music.iad1tya.echomusic.updater.downloadmanager.DownloadNotificationManager
import echo.music.iad1tya.echomusic.updater.downloadmanager.UpdateDownloadWorker
import echo.music.iad1tya.ui.component.AnimatedActionButton
import echo.music.iad1tya.ui.component.ChangelogItem
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.ErrorSnackbar
import echo.music.iad1tya.ui.component.ExpressiveIconButton
import echo.music.iad1tya.ui.component.detachedItemShape
import echo.music.iad1tya.ui.component.endItemShape
import echo.music.iad1tya.ui.component.leadingItemShape
import echo.music.iad1tya.ui.component.middleItemShape
import echo.music.iad1tya.ui.component.parseMarkdown
import echo.music.iad1tya.ui.utils.parseMarkdownToSections
import echo.music.iad1tya.ui.utils.parseSimpleMarkdown
import echo.music.iad1tya.ui.utils.safeOpenUri
import java.io.File
import java.net.URL
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.regex.Pattern
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ChangelogSection(val title: String, val items: List<String>)

sealed class EchoUpdateStatus {
  object Idle : EchoUpdateStatus()

  object Checking : EchoUpdateStatus()

  data class Available(
    val version: String,
    val changelog: List<ChangelogSection>,
    val size: String,
    val releaseDate: String,
    val description: String?,
    val imageUrl: String?,
    val apkUrl: String?,
  ) : EchoUpdateStatus()

  data class NoUpdate(val version: String) : EchoUpdateStatus()

  data class Error(val message: String) : EchoUpdateStatus()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateScreen(navController: NavHostController) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var status by remember {
    mutableStateOf<EchoUpdateStatus>(EchoUpdateStatus.NoUpdate(BuildConfig.VERSION_NAME))
  }
  var isDownloading by remember { mutableStateOf(false) }
  var downloadProgress by remember { mutableStateOf(0f) }
  var isDownloadComplete by remember { mutableStateOf(false) }
  var downloadedFile by remember { mutableStateOf<File?>(null) }
  var awaitingInstallPermission by remember { mutableStateOf(false) }
  val snackbarHostState = remember { SnackbarHostState() }
  val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

  androidx.compose.runtime.DisposableEffect(lifecycleOwner, awaitingInstallPermission, downloadedFile) {
    val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
      if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && awaitingInstallPermission) {
        awaitingInstallPermission = false
        val file = downloadedFile
        if (file != null) {
          scope.launch {
            val fileExists = withContext(Dispatchers.IO) { file.exists() }
            if (fileExists && canInstallUpdates(context)) {
              val uri =
                FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
              val installIntent =
                Intent(Intent.ACTION_VIEW).apply {
                  setDataAndType(uri, "application/vnd.android.package-archive")
                  addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
              ContextCompat.startActivity(context, installIntent, null)
            }
          }
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val currentVersion = BuildConfig.VERSION_NAME

  LaunchedEffect(Unit) { DownloadNotificationManager.initialize(context) }

  LaunchedEffect(context, lifecycleOwner) {
    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
      WorkManager.getInstance(context)
        .getWorkInfosForUniqueWorkFlow("update_download")
        .collect { workInfos ->
          val workInfo = workInfos.firstOrNull() ?: return@collect

          when (workInfo.state) {
            WorkInfo.State.RUNNING -> {
              isDownloading = true
              downloadProgress = workInfo.progress.getFloat("progress", 0f)
            }
            WorkInfo.State.SUCCEEDED -> {
              isDownloading = false
              isDownloadComplete = true
              val filePath = workInfo.outputData.getString("file_path")
              if (filePath != null) {
                downloadedFile = File(filePath)
              }
            }
            WorkInfo.State.FAILED -> {
              isDownloading = false
              scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.download_failed))
              }
            }
            WorkInfo.State.CANCELLED -> {
              isDownloading = false
              downloadProgress = 0f
            }
            else -> {}
          }
        }
    }
  }

  LaunchedEffect(isDownloadComplete, downloadedFile) {
    val file = downloadedFile
    if (isDownloadComplete && file != null) {
      val exists = withContext(Dispatchers.IO) { file.exists() }
      if (!exists) {
        isDownloadComplete = false
        downloadedFile = null
        downloadProgress = 0f
      }
    }
  }

  fun triggerUpdateCheck() {
    status = EchoUpdateStatus.Checking
    scope.launch {
      delay(1000L)
      checkForUpdate(
        context = context,
        onSuccess = { tag, isAvailable, changelog, size, date, description, imageUrl, apkUrl ->
          saveLastCheckedTime(
            context,
            LocalDateTime.now().format(DISPLAY_DATE_FORMATTER),
          )
          saveUpdateAvailableState(context, isAvailable)
          status =
            if (isAvailable) {
              EchoUpdateStatus.Available(
                version = tag,
                changelog = changelog,
                size = size,
                releaseDate = date,
                description = description,
                imageUrl = imageUrl,
                apkUrl = apkUrl,
              )
            } else {
              EchoUpdateStatus.NoUpdate(tag)
            }
        },
        onError = {
          status = EchoUpdateStatus.Error(context.getString(R.string.cant_check_updates))
        },
      )
    }
  }

  LaunchedEffect(context) {
    val autoUpdateCheckEnabled = withContext(Dispatchers.IO) { getAutoUpdateCheckSetting(context) }
    if (autoUpdateCheckEnabled) {
      triggerUpdateCheck()
    }
  }

  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

  Scaffold(
    topBar = {
      LargeTopAppBar(
        title = {
          val titleText =
            if (status is EchoUpdateStatus.Available) {
              buildAnnotatedString {
                append(stringResource(R.string.new_update) + " ")
                withStyle(
                  SpanStyle(
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                  ),
                ) {
                  append((status as EchoUpdateStatus.Available).version)
                }
              }
            } else {
              AnnotatedString(stringResource(R.string.settings_check_updates_title))
            }
          Text(text = titleText, maxLines = 1)
        },
        navigationIcon = {
          Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp)) {
            ExpressiveIconButton(
              onClick = { navController.navigateUp() },
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = stringResource(R.string.cancel),
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor = MaterialTheme.colorScheme.onSurface,
            )
          }
        },
        scrollBehavior = scrollBehavior,
        colors =
          TopAppBarDefaults.largeTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
          ),
      )
    },
    bottomBar = {
      Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .padding(WindowInsets.navigationBars.asPaddingValues())
              .padding(horizontal = 24.dp, vertical = 16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          when (val currentStatus = status) {
            is EchoUpdateStatus.Idle,
            is EchoUpdateStatus.Checking,
            is EchoUpdateStatus.NoUpdate,
            is EchoUpdateStatus.Error -> {
              AnimatedActionButton(
                text = stringResource(R.string.check_for_update),
                onClick = { triggerUpdateCheck() },
                enabled = currentStatus !is EchoUpdateStatus.Checking && !isDownloading,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            is EchoUpdateStatus.Available -> {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                AnimatedActionButton(
                  text = stringResource(R.string.later),
                  onClick = { navController.navigateUp() },
                  modifier = Modifier.weight(1f),
                  isOutlined = true,
                  enabled = !isDownloading,
                )
                AnimatedActionButton(
                  text =
                    if (isDownloading) "${(downloadProgress * 100).toInt()}%"
                    else if (isDownloadComplete) stringResource(R.string.install)
                    else stringResource(R.string.update_available),
                  onClick = {
                    if (isDownloadComplete) {
                      val file = downloadedFile
                      if (file == null || !file.exists()) {
                        isDownloadComplete = false
                        downloadedFile = null
                        downloadProgress = 0f
                        return@AnimatedActionButton
                      }
                      file.let { f ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                          if (!context.packageManager.canRequestPackageInstalls()) {
                            awaitingInstallPermission = true
                            val intent =
                              Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                                .apply { data = Uri.parse("package:${context.packageName}") }
                            context.startActivity(intent)
                            return@let
                          }
                        }
                        val uri =
                          FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.FileProvider",
                            file,
                          )
                        val installIntent =
                          Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                          }
                        ContextCompat.startActivity(context, installIntent, null)
                      }
                    } else {
                      val urlToDownload =
                        currentStatus.apkUrl
                          ?: ""

                      val constraints =
                        Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

                      val downloadRequest =
                        OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
                          .setInputData(
                            workDataOf(
                              "apk_url" to urlToDownload,
                              "version" to currentStatus.version,
                              "file_size" to currentStatus.size,
                            ),
                          )
                          .setConstraints(constraints)
                          .setBackoffCriteria(
                            BackoffPolicy.EXPONENTIAL,
                            10,
                            java.util.concurrent.TimeUnit.SECONDS,
                          )
                          .addTag("update_download")
                          .build()
                      WorkManager.getInstance(context)
                        .enqueueUniqueWork(
                          "update_download",
                          ExistingWorkPolicy.REPLACE,
                          downloadRequest,
                        )
                      isDownloading = true
                    }
                  },
                  modifier = Modifier.weight(1f),
                  enabled = !isDownloading || isDownloadComplete,
                )
              }
            }
          }
        }
      }
    },
    snackbarHost = { ErrorSnackbar(hostState = snackbarHostState) },
    containerColor = MaterialTheme.colorScheme.background,
    modifier =
      Modifier.widthIn(max = 700.dp)
        .fillMaxSize()
        .nestedScroll(scrollBehavior.nestedScrollConnection),
  ) { padding ->
    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        item {
          val contentModifier =
            if (status is EchoUpdateStatus.Available) {
              Modifier.fillMaxWidth()
            } else {
              Modifier.fillParentMaxSize()
            }

          Box(modifier = contentModifier, contentAlignment = Alignment.Center) {
            when (val currentStatus = status) {
              is EchoUpdateStatus.Checking -> {
                echo.music.iad1tya.ui.component.CadenceSoundwaveLoader(
                  barCount = 5,
                  maxBarHeight = 28.dp,
                )
              }
              is EchoUpdateStatus.NoUpdate -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Icon(
                    painter = painterResource(R.drawable.deployed_app_update),
                    contentDescription = null,
                    modifier = Modifier.size(120.dp),
                    tint = MaterialTheme.colorScheme.primary,
                  )
                  Spacer(modifier = Modifier.height(24.dp))
                  Text(
                    text = stringResource(R.string.on_latest_version),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                  )
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = stringResource(R.string.current_version_v, currentStatus.version),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                  )
                }
              }
              is EchoUpdateStatus.Error -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Icon(
                    painter = painterResource(R.drawable.error),
                    contentDescription = null,
                    modifier = Modifier.size(120.dp),
                    tint = MaterialTheme.colorScheme.error,
                  )
                  Spacer(modifier = Modifier.height(24.dp))
                  Text(
                    text = currentStatus.message,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
              is EchoUpdateStatus.Available -> {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                  Spacer(modifier = Modifier.height(12.dp))
                  Text(
                    text = stringResource(R.string.release_date_v, currentStatus.releaseDate),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = stringResource(R.string.update_size_v, currentStatus.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.height(24.dp))
                  if (!currentStatus.imageUrl.isNullOrBlank()) {
                    val density = LocalDensity.current
                    val configuration = LocalConfiguration.current
                    val bannerWidthPx =
                      with(density) {
                        (configuration.screenWidthDp.dp.coerceAtMost(700.dp) - 48.dp)
                          .roundToPx()
                          .coerceAtLeast(1)
                      }
                    val bannerHeightPx = with(density) { 200.dp.roundToPx().coerceAtLeast(1) }
                    val imageRequest =
                      remember(currentStatus.imageUrl, bannerWidthPx, bannerHeightPx) {
                        ImageRequest.Builder(context)
                          .data(currentStatus.imageUrl)
                          .size(bannerWidthPx, bannerHeightPx)
                          .build()
                      }
                    AsyncImage(
                      model = imageRequest,
                      contentDescription = null,
                      modifier =
                        Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(24.dp)),
                      contentScale = ContentScale.Crop,
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                  }
                  if (!currentStatus.description.isNullOrBlank()) {
                    val annotatedText = currentStatus.description.parseMarkdown()

                    ClickableText(
                      text = annotatedText,
                      onClick = { offset ->
                        annotatedText
                          .getStringAnnotations("URL", offset, offset)
                          .firstOrNull()
                          ?.let {
                            context.safeOpenUri(it.item)
                          }
                      },
                      style =
                        MaterialTheme.typography.bodyMedium.copy(
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          lineHeight = 20.sp,
                        ),
                      modifier = Modifier.padding(bottom = 24.dp),
                    )
                  }

                  currentStatus.changelog.forEach { section ->
                    Text(
                      text = section.title,
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onBackground,
                      modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                    )
                    section.items.forEachIndexed { index, item ->
                      val shape =
                        when {
                          section.items.size == 1 -> detachedItemShape()
                          index == 0 -> leadingItemShape()
                          index == section.items.size - 1 -> endItemShape()
                          else -> middleItemShape()
                        }
                      ChangelogItem(text = item, shape = shape)
                      if (index != section.items.size - 1) {
                        Spacer(modifier = Modifier.height(2.dp))
                      }
                    }
                  }

                  if (currentStatus.changelog.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(24.dp))
                  }

                  if (isDownloading) {
                    if (downloadProgress > 0f) {
                      androidx.compose.material3.LinearProgressIndicator(
                        progress = downloadProgress,
                        modifier =
                          Modifier.fillMaxWidth()
                            .height(8.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                      )
                    } else {
                      androidx.compose.material3.LinearProgressIndicator(
                        modifier =
                          Modifier.fillMaxWidth()
                            .height(8.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                      )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                  }
                }
              }
              else -> {}
            }
          }
        }
      }
    }
  }
}

const val PREFS_NAME = "settings"
const val KEY_AUTO_UPDATE_CHECK = "auto_update_check"
const val KEY_LAST_CHECKED_TIME = "last_checked_time"
const val KEY_BETA_UPDATES = "beta_updates"
const val KEY_UPDATE_AVAILABLE = "update_available"

fun getUpdateAvailableState(context: Context): Boolean {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getBoolean(KEY_UPDATE_AVAILABLE, false)
}

fun saveUpdateAvailableState(context: Context, available: Boolean) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putBoolean(KEY_UPDATE_AVAILABLE, available).apply()
}

fun getAutoUpdateCheckSetting(context: Context): Boolean {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getBoolean(KEY_AUTO_UPDATE_CHECK, true)
}

fun saveAutoUpdateCheckSetting(context: Context, enabled: Boolean) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putBoolean(KEY_AUTO_UPDATE_CHECK, enabled).apply()
}

const val KEY_UPDATE_NOTIFICATIONS = "update_notifications"

fun getUpdateNotificationsSetting(context: Context): Boolean {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getBoolean(KEY_UPDATE_NOTIFICATIONS, true)
}

fun saveUpdateNotificationsSetting(context: Context, enabled: Boolean) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putBoolean(KEY_UPDATE_NOTIFICATIONS, enabled).apply()
}

fun saveLastCheckedTime(context: Context, timestamp: String) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putString(KEY_LAST_CHECKED_TIME, timestamp).apply()
}

fun getLastCheckedTime(context: Context): String {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getString(KEY_LAST_CHECKED_TIME, "") ?: ""
}

fun getBetaUpdatesSetting(context: Context): Boolean {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getBoolean(KEY_BETA_UPDATES, false)
}

fun saveBetaUpdatesSetting(context: Context, enabled: Boolean) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putBoolean(KEY_BETA_UPDATES, enabled).apply()
}

private val GITHUB_DATE_FORMATTER: DateTimeFormatter =
  DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
private val DISPLAY_DATE_FORMATTER: DateTimeFormatter =
  DateTimeFormatter.ofPattern("d MMMM yyyy, h:mm a")
private const val MAX_MANIFEST_BYTES = 512 * 1024

internal fun ResponseBody.readUtf8Capped(maxBytes: Int): String? {
  val contentLen = contentLength()
  if (contentLen > maxBytes.toLong()) return null
  val baos = java.io.ByteArrayOutputStream(minOf(maxBytes, 16 * 1024))
  val buf = ByteArray(8192)
  var total = 0
  byteStream().use { input ->
    while (true) {
      val read = input.read(buf)
      if (read < 0) break
      total += read
      if (total > maxBytes) return null
      baos.write(buf, 0, read)
    }
  }
  return baos.toString(Charsets.UTF_8.name())
}

private fun formatGitHubDate(githubDate: String): String =
  try {
    val dateTime = LocalDateTime.parse(githubDate, GITHUB_DATE_FORMATTER)
    dateTime.format(DISPLAY_DATE_FORMATTER)
  } catch (e: Exception) {
    githubDate
  }

fun isNewerVersion(latestVersion: String, currentVersion: String): Boolean {
  val latestVersionClean = latestVersion.removePrefix("b").removePrefix("v")
  val currentVersionClean = currentVersion.removePrefix("b").removePrefix("v")

  val latestParts = latestVersionClean.split(".").map { it.toIntOrNull() ?: 0 }
  val currentParts = currentVersionClean.split(".").map { it.toIntOrNull() ?: 0 }

  for (i in 0 until maxOf(latestParts.size, currentParts.size)) {
    val latest = latestParts.getOrElse(i) { 0 }
    val current = currentParts.getOrElse(i) { 0 }
    when {
      latest > current -> return true
      latest < current -> return false
    }
  }

  if (latestVersionClean == currentVersionClean) {
    val latestIsBeta = latestVersion.startsWith("b")
    val currentIsBeta = currentVersion.startsWith("b")

    if (currentIsBeta && !latestIsBeta) return true
  }

  return false
}

const val CADENCE_VERSION_URL = CadenceLinks.API_VERSION
const val CADENCE_DOWNLOAD_PAGE_URL = CadenceLinks.DOWNLOAD_HUB
const val KEY_FORCED_UPDATE_JSON = "cached_forced_update_json"
const val KEY_LAST_UPDATE_CHECK_MS = "last_update_check_ms"

data class ApkVariant(
  val abi: String,
  val apkUrl: String,
  val sizeMb: String,
  val sha256: String,
)

data class ApkDeltaPatch(
  val baseVersionCode: Int,
  val baseSha256: String,
  val abi: String,
  val patchUrl: String,
  val sizeMb: String,
  val sha256: String,
)

data class ResolvedApkTarget(
  val abi: String,
  val apkUrl: String,
  val sizeMb: String,
  val sha256: String,
)

/** Smart capped exponential backoff schedule for silent background retries (15s -> 30m cap). */
fun getRetryDelayMs(attempt: Int): Long =
  when {
    attempt <= 0 -> 15_000L
    attempt == 1 -> 30_000L
    attempt == 2 -> 60_000L
    attempt == 3 -> 300_000L
    attempt == 4 -> 900_000L
    else -> 1_800_000L
  }

enum class AutoDownloadMode(val prefValue: String) {
  ALWAYS("always"),
  WIFI_ONLY("wifi_only"),
  OFF("off");

  companion object {
    fun fromPref(value: String?): AutoDownloadMode =
      entries.firstOrNull { it.prefValue == value } ?: ALWAYS
  }
}

const val KEY_AUTO_DOWNLOAD_MODE = "update_auto_download_mode"
const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
const val KEY_PENDING_WHATS_NEW_JSON = "cached_pending_whats_new_json"
const val CADENCE_UPDATE_WORK_NAME = "cadence_update_download"
const val FORCED_UPDATE_WORK_NAME = CADENCE_UPDATE_WORK_NAME

fun getAutoDownloadMode(context: Context): AutoDownloadMode {
  val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .getString(KEY_AUTO_DOWNLOAD_MODE, AutoDownloadMode.ALWAYS.prefValue)
  return AutoDownloadMode.fromPref(raw)
}

fun saveAutoDownloadMode(context: Context, mode: AutoDownloadMode) {
  context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .edit()
    .putString(KEY_AUTO_DOWNLOAD_MODE, mode.prefValue)
    .apply()
}

fun getLastSeenVersionCode(context: Context): Int =
  context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .getInt(KEY_LAST_SEEN_VERSION_CODE, 0)

fun saveLastSeenVersionCode(context: Context, versionCode: Int) {
  context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .edit()
    .putInt(KEY_LAST_SEEN_VERSION_CODE, versionCode)
    .apply()
}

data class PendingWhatsNew(
  val versionName: String,
  val versionCode: Int,
  val bullets: List<String>,
)

fun savePendingWhatsNew(context: Context, manifest: CadenceUpdateManifest) {
  val bullets = manifest.shortHighlights(limit = 3)
  if (bullets.isEmpty() && manifest.message.isBlank()) return
  val arr = JSONArray()
  bullets.forEach { arr.put(it) }
  val obj = JSONObject().apply {
    put("versionName", manifest.latestVersionName)
    put("versionCode", manifest.latestVersionCode)
    put("bullets", arr)
  }
  context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .edit()
    .putString(KEY_PENDING_WHATS_NEW_JSON, obj.toString())
    .apply()
}

fun getPendingWhatsNew(context: Context, currentVersionCode: Int): PendingWhatsNew? {
  val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .getString(KEY_PENDING_WHATS_NEW_JSON, null)
    ?: return null
  return runCatching {
    val obj = JSONObject(raw)
    val code = obj.optInt("versionCode", 0)
    if (code != 0 && code != currentVersionCode) return@runCatching null
    val arr = obj.optJSONArray("bullets") ?: JSONArray()
    val bullets = buildList {
      for (i in 0 until arr.length()) {
        val line = arr.optString(i).trim()
        if (line.isNotEmpty()) add(line)
      }
    }
    PendingWhatsNew(
      versionName = obj.optString("versionName", BuildConfig.VERSION_NAME),
      versionCode = code,
      bullets = bullets,
    )
  }.getOrNull()
}

data class CadenceUpdateManifest(
  val latestVersionName: String,
  val latestVersionCode: Int,
  val minSupportedVersionCode: Int,
  val forceUpdate: Boolean,
  val releaseDate: String,
  val sizeMb: String,
  val apkUrl: String,
  val sha256: String,
  val title: String,
  val message: String,
  val changelog: List<ChangelogSection>,
  val yanked: Boolean = false,
  val variants: Map<String, ApkVariant> = emptyMap(),
  val patches: List<ApkDeltaPatch> = emptyList(),
) {
  val isUpdateAvailable: Boolean
    get() = !yanked && latestVersionCode > BuildConfig.VERSION_CODE

  val isForced: Boolean
    get() = !yanked && isUpdateAvailable && (forceUpdate || BuildConfig.VERSION_CODE < minSupportedVersionCode)

  fun findMatchingPatch(
    installedVersionCode: Int,
    installedApkSha256: String,
    resolvedAbi: String,
  ): ApkDeltaPatch? {
    if (installedVersionCode <= 0 || installedApkSha256.isBlank()) return null
    val normalizedSha = installedApkSha256.trim().lowercase()
    return patches.firstOrNull { patch ->
      patch.baseVersionCode == installedVersionCode &&
        patch.patchUrl.startsWith("https://", ignoreCase = true) &&
        (patch.abi == resolvedAbi || patch.abi == "universal") &&
        patch.baseSha256.trim().lowercase() == normalizedSha
    }
  }

  fun resolveForDevice(supportedAbis: Array<String> = Build.SUPPORTED_ABIS): ResolvedApkTarget {
    for (abi in supportedAbis) {
      val v = variants[abi]
      if (v != null && v.apkUrl.startsWith("https://", ignoreCase = true)) {
        return ResolvedApkTarget(
          abi = v.abi,
          apkUrl = v.apkUrl,
          sizeMb = v.sizeMb.ifBlank { sizeMb },
          sha256 = v.sha256.ifBlank { sha256 },
        )
      }
    }
    val universal = variants["universal"]
    if (universal != null && universal.apkUrl.startsWith("https://", ignoreCase = true)) {
      return ResolvedApkTarget(
        abi = universal.abi,
        apkUrl = universal.apkUrl,
        sizeMb = universal.sizeMb.ifBlank { sizeMb },
        sha256 = universal.sha256.ifBlank { sha256 },
      )
    }
    val urlLower = apkUrl.lowercase()
    val urlSpecificAbi =
      when {
        urlLower.contains("arm64-v8a") || urlLower.contains("-arm64") -> "arm64-v8a"
        urlLower.contains("armeabi-v7a") || urlLower.contains("-armeabi") -> "armeabi-v7a"
        urlLower.contains("x86_64") || urlLower.contains("-x86_64") -> "x86_64"
        Regex("[-_]x86([-.]|$)").containsMatchIn(urlLower) -> "x86"
        else -> null
      }
    if (urlSpecificAbi != null && urlSpecificAbi !in supportedAbis) {
      // Top-level APK targets a different CPU architecture — refuse incompatible download safely.
      return ResolvedApkTarget(
        abi = urlSpecificAbi,
        apkUrl = "",
        sizeMb = sizeMb,
        sha256 = sha256,
      )
    }
    return ResolvedApkTarget(
      abi = urlSpecificAbi ?: "universal",
      apkUrl = apkUrl,
      sizeMb = sizeMb,
      sha256 = sha256,
    )
  }

  fun shortHighlights(limit: Int = 3): List<String> =
    changelog
      .flatMap { it.items }
      .map { it.trim().replace(Regex("\\s+"), " ") }
      .filter { it.isNotEmpty() }
      .take(limit)
}

fun parseCadenceManifest(rawJson: String): CadenceUpdateManifest? {
  return try {
    val obj = JSONObject(rawJson)
    val versionName = obj.optString("latestVersionName").trim()
    val versionCode = obj.optInt("latestVersionCode", 0)
    if (versionName.isEmpty() || versionCode <= 0) return null

    val changelogList = mutableListOf<ChangelogSection>()
    val changelogArray = obj.optJSONArray("changelog")
    if (changelogArray != null) {
      for (i in 0 until changelogArray.length()) {
        val section = changelogArray.optJSONObject(i) ?: continue
        val title = section.optString("title", "What's new")
        val itemsArr = section.optJSONArray("items") ?: JSONArray()
        val items = mutableListOf<String>()
        for (j in 0 until itemsArr.length()) {
          val line = itemsArr.optString(j).trim()
          if (line.isNotEmpty()) items.add(line)
        }
        if (items.isNotEmpty()) {
          changelogList.add(ChangelogSection(title, items))
        }
      }
    }

    val rawApkUrl = obj.optString("apkUrl").trim()
    val safeApkUrl = if (rawApkUrl.startsWith("https://", ignoreCase = true)) rawApkUrl else ""

    val variantsMap = mutableMapOf<String, ApkVariant>()
    val variantsObj = obj.optJSONObject("variants")
    if (variantsObj != null) {
      val keys = variantsObj.keys()
      while (keys.hasNext()) {
        val abi = keys.next().trim()
        if (abi.isEmpty()) continue
        val vObj = variantsObj.optJSONObject(abi) ?: continue
        val vUrl = vObj.optString("apkUrl").trim()
        if (!vUrl.startsWith("https://", ignoreCase = true)) continue
        variantsMap[abi] =
          ApkVariant(
            abi = abi,
            apkUrl = vUrl,
            sizeMb = vObj.optString("sizeMb").trim(),
            sha256 = vObj.optString("sha256").trim(),
          )
      }
    }

    val patchesList = mutableListOf<ApkDeltaPatch>()
    val patchesArr = obj.optJSONArray("patches")
    if (patchesArr != null) {
      for (i in 0 until patchesArr.length()) {
        val pObj = patchesArr.optJSONObject(i) ?: continue
        val pUrl = pObj.optString("patchUrl").trim()
        val pBaseCode = pObj.optInt("baseVersionCode", 0)
        val pBaseSha = pObj.optString("baseSha256").trim()
        if (!pUrl.startsWith("https://", ignoreCase = true) || pBaseCode <= 0 || pBaseSha.isEmpty()) {
          continue
        }
        patchesList.add(
          ApkDeltaPatch(
            baseVersionCode = pBaseCode,
            baseSha256 = pBaseSha,
            abi = pObj.optString("abi", "universal").trim().ifBlank { "universal" },
            patchUrl = pUrl,
            sizeMb = pObj.optString("sizeMb").trim(),
            sha256 = pObj.optString("sha256").trim(),
          ),
        )
      }
    }

    CadenceUpdateManifest(
      latestVersionName = versionName,
      latestVersionCode = versionCode,
      minSupportedVersionCode = obj.optInt("minSupportedVersionCode", 0),
      forceUpdate = obj.optBoolean("forceUpdate", false),
      releaseDate = obj.optString("releaseDate").trim(),
      sizeMb = obj.optString("sizeMb").trim(),
      apkUrl = safeApkUrl,
      sha256 = obj.optString("sha256").trim(),
      title = obj.optString("title", "Update Required").ifBlank { "Update Required" },
      message = obj.optString(
        "message",
        "A new version of Cadence Music is available. Update to continue listening.",
      ),
      changelog = changelogList,
      yanked = obj.optBoolean("yanked", false),
      variants = variantsMap,
      patches = patchesList,
    )
  } catch (e: Exception) {
    Log.e("UpdateCheck", "Failed to parse Cadence manifest: ${e.message}")
    null
  }
}

fun saveCachedForcedUpdate(context: Context, rawJson: String) {
  context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .edit()
    .putString(KEY_FORCED_UPDATE_JSON, rawJson)
    .apply()
}

fun clearCachedForcedUpdate(context: Context) {
  context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .edit()
    .remove(KEY_FORCED_UPDATE_JSON)
    .apply()
}

fun getCachedForcedUpdate(context: Context): CadenceUpdateManifest? {
  val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .getString(KEY_FORCED_UPDATE_JSON, null)
    ?: return null
  val parsed = parseCadenceManifest(raw) ?: run {
    clearCachedForcedUpdate(context)
    return null
  }
  if (!parsed.isForced) {
    clearCachedForcedUpdate(context)
    return null
  }
  return parsed
}

fun getLastUpdateCheckMs(context: Context): Long =
  context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .getLong(KEY_LAST_UPDATE_CHECK_MS, 0L)

fun saveLastUpdateCheckMs(context: Context, timestampMs: Long) {
  context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    .edit()
    .putLong(KEY_LAST_UPDATE_CHECK_MS, timestampMs)
    .apply()
}

suspend fun fetchCadenceUpdateManifest(context: Context): CadenceUpdateManifest? =
  withContext(Dispatchers.IO) {
    val urls =
      listOf(
        CADENCE_VERSION_URL,
        "https://cadence-share.vercel.app/api/version",
      ).distinct()
    for (endpoint in urls) {
      try {
        val request =
          Request.Builder()
            .url(endpoint)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("Accept", "application/json")
            .header("User-Agent", "CadenceMusic/${BuildConfig.VERSION_NAME}")
            .build()
        val rawJson =
          CadenceHttpClient.fastMetadata.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.readUtf8Capped(MAX_MANIFEST_BYTES)
          } ?: continue
        val manifest = parseCadenceManifest(rawJson) ?: continue
        saveLastUpdateCheckMs(context, System.currentTimeMillis())
        saveUpdateAvailableState(context, manifest.isUpdateAvailable)
        if (manifest.isForced) {
          saveCachedForcedUpdate(context, rawJson)
        } else {
          clearCachedForcedUpdate(context)
        }
        return@withContext manifest
      } catch (e: Exception) {
        Log.w("UpdateCheck", "Failed fetching manifest from $endpoint: ${e.message}")
      }
    }
    null
  }

fun canInstallUpdates(context: Context): Boolean =
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    try {
      context.packageManager.canRequestPackageInstalls()
    } catch (_: Exception) {
      false
    }
  } else {
    true
  }

fun supportsInAppInstall(context: Context): Boolean =
  try {
    val info = context.packageManager.getPackageInfo(
      context.packageName,
      android.content.pm.PackageManager.GET_PERMISSIONS,
    )
    info.requestedPermissions?.contains(android.Manifest.permission.REQUEST_INSTALL_PACKAGES) == true
  } catch (_: Exception) {
    false
  }

fun openInstallPermissionSettings(context: Context) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    val intent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
      data = Uri.parse("package:${context.packageName}")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    ContextCompat.startActivity(context, intent, null)
  }
}

private fun extractSigningCertSha256(info: android.content.pm.PackageInfo?): Set<String> {
  if (info == null) return emptySet()
  val sigs =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val sInfo = info.signingInfo ?: return emptySet()
      if (sInfo.hasMultipleSigners()) sInfo.apkContentsSigners else sInfo.signingCertificateHistory
    } else {
      @Suppress("DEPRECATION")
      info.signatures
    } ?: return emptySet()
  val digest = java.security.MessageDigest.getInstance("SHA-256")
  return sigs.map { sig ->
    digest.reset()
    digest.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
  }.toSet()
}

/**
 * Validates that [apkFile] parses as an Android package matching this app's applicationId,
 * signing certificate, and version code (no downgrade below installed build).
 * Returns null when valid, or a clear user-facing error message otherwise.
 */
fun validateDownloadedApk(
  context: Context,
  apkFile: File,
  expectedVersionCode: Int = 0,
): String? {
  if (!apkFile.exists() || apkFile.length() <= 0L) {
    return "Downloaded APK is missing or empty."
  }
  val sigFlags =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
    } else {
      @Suppress("DEPRECATION")
      android.content.pm.PackageManager.GET_SIGNATURES
    }
  val info =
    runCatching { context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, sigFlags) }
      .getOrNull()
      ?: return "Downloaded APK is invalid or corrupted."
  if (info.packageName != context.packageName) {
    if (BuildConfig.DEBUG && info.packageName == context.packageName.removeSuffix(".debug")) {
      return "Debug build cannot install the release APK over itself. Release builds update in-place normally."
    }
    return "Downloaded APK belongs to a different app (${info.packageName})."
  }
  val archiveCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)
  val installedCode = BuildConfig.VERSION_CODE.toLong()
  if (archiveCode < installedCode) {
    return "Downloaded APK (build $archiveCode) is older than installed build $installedCode."
  }
  if (expectedVersionCode > 0 && archiveCode < expectedVersionCode.toLong()) {
    return "Downloaded APK (build $archiveCode) does not match expected build $expectedVersionCode."
  }
  // Verify signing certificate matches currently installed app (prevents signature mismatch & tampering)
  val installedCerts =
    runCatching {
      extractSigningCertSha256(context.packageManager.getPackageInfo(context.packageName, sigFlags))
    }.getOrDefault(emptySet())
  val archiveCerts = extractSigningCertSha256(info)
  if (installedCerts.isNotEmpty() && archiveCerts.isNotEmpty() && installedCerts.intersect(archiveCerts).isEmpty()) {
    return "Downloaded APK signature does not match this installation. Download from the official website."
  }
  // Verify APK native libraries match this device's supported ABIs (prevents INSTALL_FAILED_NO_MATCHING_ABIS)
  val apkAbis =
    runCatching {
      java.util.zip.ZipFile(apkFile).use { zip ->
        val entries = zip.entries()
        buildSet {
          while (entries.hasMoreElements()) {
            val name = entries.nextElement().name
            if (name.startsWith("lib/") && name.endsWith(".so")) {
              val abi = name.removePrefix("lib/").substringBefore("/")
              if (abi.isNotBlank() && abi != name) add(abi)
            }
          }
        }
      }
    }.getOrDefault(emptySet())
  if (apkAbis.isNotEmpty() && apkAbis.intersect(Build.SUPPORTED_ABIS.toSet()).isEmpty()) {
    return "This update isn't compatible with your device architecture (${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"})."
  }
  return null
}

fun isNetworkConnected(context: Context): Boolean {
  val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
    ?: return true
  val net = cm.activeNetwork ?: return false
  val caps = cm.getNetworkCapabilities(net) ?: return false
  return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/** Returns a previously downloaded, valid APK for [version], or null if none is ready. */
fun findReadyUpdateApk(
  context: Context,
  version: String,
  expectedVersionCode: Int = 0,
): File? {
  if (version.isBlank()) return null
  val candidate = getUpdateApkFile(context, version)
  if (!candidate.exists() || candidate.length() <= 0L) return null
  return if (validateDownloadedApk(context, candidate, expectedVersionCode) == null) {
    candidate
  } else {
    candidate.delete()
    null
  }
}

/**
 * Parses an HTTP `Content-Range` header like `bytes 1024-2047/4096` into `(startByte, totalBytes)`.
 * Returns null if the header is missing, malformed, or uses `*` for total length.
 */
fun parseContentRangeStartAndTotal(header: String?): Pair<Long, Long>? {
  if (header.isNullOrBlank()) return null
  val match = Regex("^bytes\\s+(\\d+)-(\\d+)/(\\d+)$", RegexOption.IGNORE_CASE).matchEntire(header.trim())
    ?: return null
  val start = match.groupValues[1].toLongOrNull() ?: return null
  val end = match.groupValues[2].toLongOrNull() ?: return null
  val total = match.groupValues[3].toLongOrNull() ?: return null
  if (start < 0L || end < start || total <= end) return null
  return start to total
}

fun formatBytesMb(bytes: Long): String =
  String.format(java.util.Locale.US, "%.1f MB", bytes.coerceAtLeast(0L) / (1024.0 * 1024.0))

fun formatSpeed(bytesPerSec: Long): String? {
  if (bytesPerSec <= 0L) return null
  val mbPerSec = bytesPerSec / (1024.0 * 1024.0)
  return if (mbPerSec >= 0.1) {
    String.format(java.util.Locale.US, "%.1f MB/s", mbPerSec)
  } else {
    val kbPerSec = (bytesPerSec / 1024.0).coerceAtLeast(1.0)
    String.format(java.util.Locale.US, "%.0f KB/s", kbPerSec)
  }
}

fun formatEta(etaSeconds: Long): String? {
  if (etaSeconds <= 0L) return null
  return if (etaSeconds < 60L) {
    "~${etaSeconds}s left"
  } else {
    val mins = etaSeconds / 60L
    val secs = etaSeconds % 60L
    if (secs == 0L) "~${mins}m left" else "~${mins}m ${secs}s left"
  }
}

fun formatDownloadProgress(
  downloadedBytes: Long,
  totalBytes: Long,
  progress: Float,
  speedBytesPerSec: Long = -1L,
  etaSeconds: Long = -1L,
): String {
  val base =
    when {
      totalBytes > 0L && downloadedBytes >= 0L && progress >= 0f ->
        "${formatBytesMb(downloadedBytes)} / ${formatBytesMb(totalBytes)} · ${(progress * 100f).toInt().coerceIn(0, 100)}%"
      progress >= 0f ->
        "Downloading… ${(progress * 100f).toInt().coerceIn(0, 100)}%"
      downloadedBytes > 0L ->
        "Downloading… ${formatBytesMb(downloadedBytes)}"
      else -> "Preparing download…"
    }
  val extras =
    buildList {
      formatSpeed(speedBytesPerSec)?.let { add(it) }
      formatEta(etaSeconds)?.let { add(it) }
    }
  return if (extras.isEmpty()) base else "$base · ${extras.joinToString(" · ")}"
}

/**
 * Single unified entry point for ALL update downloads (silent background, ForcedUpdateScreen,
 * UpdateSettings, and UpdateAvailableDialog). Guarantees one unique WorkManager job, automatic
 * delta-patch resolution, and zero competing writes to the same `.part` file.
 */
suspend fun enqueueResolvedUpdateDownload(
  context: Context,
  manifest: CadenceUpdateManifest,
  silent: Boolean,
  wifiOnly: Boolean = false,
  replaceExisting: Boolean = false,
): Boolean {
  val target = manifest.resolveForDevice()
  if (!target.apkUrl.startsWith("https://", ignoreCase = true)) return false
  val baseSha =
    if (manifest.patches.isNotEmpty()) {
      withContext(Dispatchers.IO) {
        runCatching {
          ApkDeltaPatcher.computeSha256Hex(File(context.applicationInfo.sourceDir))
        }.getOrNull().orEmpty()
      }
    } else ""
  val patch =
    manifest.findMatchingPatch(
      installedVersionCode = BuildConfig.VERSION_CODE,
      installedApkSha256 = baseSha,
      resolvedAbi = target.abi,
    )
  enqueueUpdateDownload(
    context = context,
    workName = CADENCE_UPDATE_WORK_NAME,
    apkUrl = target.apkUrl,
    version = manifest.latestVersionName,
    versionCode = manifest.latestVersionCode,
    fileSize = patch?.sizeMb?.ifBlank { target.sizeMb } ?: target.sizeMb,
    sha256 = target.sha256,
    silent = silent,
    wifiOnly = wifiOnly,
    patchUrl = patch?.patchUrl,
    patchSha256 = patch?.sha256,
    patchBaseCode = patch?.baseVersionCode ?: 0,
    patchBaseSha256 = patch?.baseSha256,
    replaceExisting = replaceExisting,
  )
  return true
}

fun enqueueUpdateDownload(
  context: Context,
  workName: String = CADENCE_UPDATE_WORK_NAME,
  apkUrl: String,
  version: String,
  versionCode: Int,
  fileSize: String,
  sha256: String,
  silent: Boolean = false,
  wifiOnly: Boolean = false,
  patchUrl: String? = null,
  patchSha256: String? = null,
  patchBaseCode: Int = 0,
  patchBaseSha256: String? = null,
  replaceExisting: Boolean = false,
) {
  DownloadNotificationManager.initialize(context)
  val request =
    OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
      .setInputData(
        workDataOf(
          UpdateDownloadWorker.KEY_APK_URL to apkUrl,
          UpdateDownloadWorker.KEY_VERSION to version,
          UpdateDownloadWorker.KEY_VERSION_CODE to versionCode,
          UpdateDownloadWorker.KEY_FILE_SIZE to fileSize,
          UpdateDownloadWorker.KEY_SHA256 to sha256,
          UpdateDownloadWorker.KEY_SILENT to silent,
          UpdateDownloadWorker.KEY_INFINITE_RETRY to silent,
          UpdateDownloadWorker.KEY_PATCH_URL to patchUrl.orEmpty(),
          UpdateDownloadWorker.KEY_PATCH_SHA256 to patchSha256.orEmpty(),
          UpdateDownloadWorker.KEY_PATCH_BASE_CODE to patchBaseCode,
          UpdateDownloadWorker.KEY_PATCH_BASE_SHA256 to patchBaseSha256.orEmpty(),
        ),
      )
      .setConstraints(
        Constraints.Builder()
          .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
          .build(),
      )
      .setBackoffCriteria(
        BackoffPolicy.EXPONENTIAL,
        15,
        java.util.concurrent.TimeUnit.SECONDS,
      )
      .addTag(CADENCE_UPDATE_WORK_NAME)
      .build()
  WorkManager.getInstance(context)
    .enqueueUniqueWork(
      CADENCE_UPDATE_WORK_NAME,
      if (replaceExisting && !silent) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
      request,
    )
}

fun cancelUpdateDownload(
  context: Context,
  workName: String = CADENCE_UPDATE_WORK_NAME,
  clearPartForVersion: String? = null,
) {
  WorkManager.getInstance(context).cancelUniqueWork(CADENCE_UPDATE_WORK_NAME)
  if (!clearPartForVersion.isNullOrBlank()) {
    deleteUpdatePartsForVersion(context, clearPartForVersion)
  }
  DownloadNotificationManager.cancelNotification()
}

fun launchApkInstaller(context: Context, apkFile: File): Boolean {
  if (!apkFile.exists() || apkFile.length() <= 0L) return false
  if (!canInstallUpdates(context)) return false
  return try {
    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.FileProvider",
      apkFile,
    )
    val installIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    ContextCompat.startActivity(context, installIntent, null)
    true
  } catch (e: Exception) {
    Log.e("UpdateCheck", "Failed to launch APK installer: ${e.message}", e)
    false
  }
}

suspend fun checkForUpdate(
  context: Context,
  onSuccess:
    (
      tag: String,
      isAvailable: Boolean,
      changelog: List<ChangelogSection>,
      size: String,
      date: String,
      description: String?,
      imageUrl: String?,
      apkUrl: String?,
    ) -> Unit,
  onError: () -> Unit,
) {
  val manifest = fetchCadenceUpdateManifest(context)
  if (manifest == null) {
    withContext(Dispatchers.Main) { onError() }
    return
  }
  withContext(Dispatchers.Main) {
    if (manifest.isUpdateAvailable) {
      onSuccess(
        manifest.latestVersionName,
        true,
        manifest.changelog,
        manifest.sizeMb,
        manifest.releaseDate,
        manifest.message,
        null,
        manifest.apkUrl.ifEmpty { CADENCE_DOWNLOAD_PAGE_URL },
      )
    } else {
      onSuccess(BuildConfig.VERSION_NAME, false, emptyList(), "", "", null, null, null)
    }
  }
}

const val KEY_LAST_SEEN_CHANGELOG_VERSION = "last_seen_changelog_version"

fun getLastSeenChangelogVersion(context: Context): String {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getString(KEY_LAST_SEEN_CHANGELOG_VERSION, "") ?: ""
}

fun saveLastSeenChangelogVersion(context: Context, version: String) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putString(KEY_LAST_SEEN_CHANGELOG_VERSION, version).apply()
}

data class WhatsNewInfo(
  val changelog: List<ChangelogSection>,
  val description: String?,
)

/**
 * URLConnection defaults both connect and read timeouts to 0 (infinite) — opening a stream without
 * setting them can hang this Dispatchers.IO call indefinitely on a stalled request.
 */
private fun openTimedStream(url: String): java.io.InputStream =
  (URL(url).openConnection() as java.net.URLConnection)
    .apply {
      connectTimeout = 15_000
      readTimeout = 15_000
    }
    .getInputStream()

/**
 * Looks up the release whose tag matches [currentVersion] (not necessarily the latest — the user
 * may be a version or two behind "latest" right after installing an update) and returns its
 * changelog, mirroring the parsing [checkForUpdate] does for the newest release.
 */
suspend fun fetchChangelogForVersion(currentVersion: String): WhatsNewInfo? = null

@Suppress("unused")
private suspend fun fetchChangelogForVersionDisabled(currentVersion: String): WhatsNewInfo? =
  withContext(Dispatchers.IO) {
    try {
      val cleanCurrent = currentVersion.removePrefix("b").removePrefix("v").trim()
      val releasesJson =
        openTimedStream("")
          .bufferedReader()
          .use { it.readText() }
      val releases = JSONArray(releasesJson)

      var matchedRelease: JSONObject? = null
      for (i in 0 until releases.length()) {
        val release = releases.getJSONObject(i)
        val tagClean = release.getString("tag_name").removePrefix("b").removePrefix("v").trim()
        if (tagClean == cleanCurrent) {
          matchedRelease = release
          break
        }
      }
      val release = matchedRelease ?: return@withContext null
      val tag = release.getString("tag_name")

      val changelogList = mutableListOf<ChangelogSection>()
      var description: String? = null
      try {
        val changelogJson =
          openTimedStream(
              "",
            )
            .bufferedReader()
            .use { it.readText() }
        val changelogData = JSONObject(changelogJson)
        description = changelogData.optString("description").takeIf { it.isNotEmpty() }
        val changelogArray = changelogData.getJSONArray("changelog")
        for (j in 0 until changelogArray.length()) {
          val sectionObj = changelogArray.getJSONObject(j)
          val title = sectionObj.getString("title")
          val itemsArray = sectionObj.getJSONArray("items")
          val itemsList = mutableListOf<String>()
          for (k in 0 until itemsArray.length()) {
            itemsList.add(itemsArray.getString(k))
          }
          changelogList.add(ChangelogSection(title, itemsList))
        }
      } catch (e: Exception) {
        var body = release.optString("body", "")
        val imageRegex = Regex("!\\[(.*?)\\]\\((.*?)\\)")
        imageRegex.find(body)?.let { match -> body = body.replace(match.value, "").trim() }
        val (parsedDesc, parsedSections) = parseMarkdownToSections(body)
        description = parsedDesc ?: body.takeIf { parsedSections.isEmpty() }
        changelogList.addAll(parsedSections)
      }

      if (changelogList.isEmpty() && description.isNullOrBlank()) return@withContext null
      WhatsNewInfo(changelogList, description)
    } catch (e: Exception) {
      Log.e("WhatsNew", "Failed to fetch changelog for version $currentVersion: ${e.message}", e)
      null
    }
  }

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewDialog(
  version: String,
  info: WhatsNewInfo,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val (effectiveDescription, effectiveSections) =
    remember(info) {
      if (info.changelog.isNotEmpty()) {
        Pair(info.description?.takeIf { it.isNotBlank() }, info.changelog)
      } else if (!info.description.isNullOrBlank()) {
        parseMarkdownToSections(info.description)
      } else {
        Pair(null, emptyList())
      }
    }

  androidx.compose.material3.BasicAlertDialog(onDismissRequest = onDismiss) {
    androidx.compose.material3.Surface(
      modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
      shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
      color = CadenceBrandPalette.SurfaceStrong,
      border = androidx.compose.foundation.BorderStroke(1.dp, CadenceBrandPalette.HairlineStrong),
      tonalElevation = 0.dp,
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          androidx.compose.material3.Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
            color = CadenceBrandPalette.ObsidianBase,
            border = androidx.compose.foundation.BorderStroke(1.dp, CadenceBrandPalette.HairlineStrong),
            modifier = Modifier.size(46.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              val brandContext = androidx.compose.ui.platform.LocalContext.current
              Icon(
                painter = painterResource(echo.music.iad1tya.utils.IconUtils.getActiveWidgetLogoRes(brandContext)),
                contentDescription = echo.music.iad1tya.utils.IconUtils.getActiveAppName(brandContext),
                tint = androidx.compose.ui.graphics.Color.Unspecified,
                modifier = Modifier.size(28.dp),
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Updated",
              color = CadenceBrandPalette.Mint,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "What's new in v$version",
              color = CadenceBrandPalette.TextPrimary,
              fontSize = 18.sp,
              fontWeight = FontWeight.ExtraBold,
            )
          }
        }

        androidx.compose.material3.Surface(
          shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
          color = CadenceBrandPalette.ObsidianBase,
          border = androidx.compose.foundation.BorderStroke(1.dp, CadenceBrandPalette.Hairline),
        ) {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            effectiveDescription?.let { description ->
              item(key = "whats_new_description", contentType = "description") {
                val parsedDescription =
                  remember(description) {
                    parseSimpleMarkdown(description, CadenceBrandPalette.Mint)
                  }
                Text(
                  text = parsedDescription,
                  style = MaterialTheme.typography.bodyMedium,
                  color = CadenceBrandPalette.TextMuted,
                  modifier = Modifier.padding(bottom = 6.dp),
                )
              }
            }
            effectiveSections.forEachIndexed { sectionIndex, section ->
              if (section.title.isNotBlank()) {
                item(
                  key = "section_header_${sectionIndex}_${section.title}",
                  contentType = "section_header",
                ) {
                  Text(
                    text = section.title,
                    color = CadenceBrandPalette.Lavender,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp),
                  )
                }
              }
              itemsIndexed(
                items = section.items,
                key = { itemIndex, item -> "section_${sectionIndex}_item_${itemIndex}_${item.hashCode()}" },
                contentType = { _, _ -> "changelog_item" },
              ) { _, changelogItem ->
                val parsedItem =
                  remember(changelogItem) {
                    parseSimpleMarkdown(changelogItem.trim(), CadenceBrandPalette.Mint)
                  }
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
                        .background(
                          CadenceBrandPalette.Mint,
                          androidx.compose.foundation.shape.CircleShape,
                        ),
                  )
                  Text(
                    text = parsedItem,
                    color = CadenceBrandPalette.TextPrimary.copy(alpha = 0.88f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = { context.safeOpenUri(CadenceLinks.CHANGELOG) }) {
            Text(
              text = "Full changelog",
              color = CadenceBrandPalette.Lavender,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
          androidx.compose.material3.Button(
            onClick = onDismiss,
            shape = androidx.compose.foundation.shape.CircleShape,
            colors =
              androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = CadenceBrandPalette.Mint,
                contentColor = CadenceBrandPalette.OnMint,
              ),
          ) {
            Text(
              text = "Done",
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

fun String.extractUrls(): List<Pair<IntRange, String>> {
  val urlPattern =
    Pattern.compile("(?:^|[\\s])((https?://|www\\.|pic\\.)[\\w-]+(\\.[\\w-]+)+([/?].*)?)")
  val matcher = urlPattern.matcher(this)
  val urlList = mutableListOf<Pair<IntRange, String>>()

  while (matcher.find()) {
    val url = matcher.group(1)?.trim() ?: continue
    val range = IntRange(matcher.start(1), matcher.end(1) - 1)

    val fullUrl = if (url.startsWith("http")) url else "https://$url"
    urlList.add(range to fullUrl)
  }

  return urlList
}
