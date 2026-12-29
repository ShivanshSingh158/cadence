package echo.music.iad1tya

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.doOnPreDraw
import androidx.datastore.preferences.core.edit
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.music.echo.utils.HapticType
import com.music.echo.utils.rememberHapticHelper
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import dagger.hilt.android.AndroidEntryPoint
import echo.music.iad1tya.ai.AiRecommendationHelper
import echo.music.iad1tya.constants.*
import echo.music.iad1tya.constants.AiRecommendationsKey
import echo.music.iad1tya.constants.AlbumArtThemeRecoloringKey
import echo.music.iad1tya.constants.AppBarHeight
import echo.music.iad1tya.constants.AppLanguageKey
import echo.music.iad1tya.constants.CollapseNavBarOnScrollKey
import echo.music.iad1tya.constants.DarkModeKey
import echo.music.iad1tya.constants.DefaultOpenTabKey
import echo.music.iad1tya.constants.DisableScreenshotKey
import echo.music.iad1tya.constants.EnableHighRefreshRateKey
import echo.music.iad1tya.constants.FloatingToolbarBottomPadding
import echo.music.iad1tya.constants.FloatingToolbarHorizontalPadding
import echo.music.iad1tya.constants.IsMonochromeThemeKey
import echo.music.iad1tya.constants.LastAiRecommendationUpdateDayKey
import echo.music.iad1tya.constants.LiquidGlassBlurRadiusKey
import echo.music.iad1tya.constants.LiquidGlassChromaticAberrationKey
import echo.music.iad1tya.constants.LiquidGlassDepthEffectKey
import echo.music.iad1tya.constants.LiquidGlassGlobalEnabledKey
import echo.music.iad1tya.constants.LiquidGlassLensAmountKey
import echo.music.iad1tya.constants.LiquidGlassLensHeightKey
import echo.music.iad1tya.constants.LiquidGlassMiniPlayerEnabledKey
import echo.music.iad1tya.constants.LiquidGlassNavBarEnabledKey
import echo.music.iad1tya.constants.LiquidGlassPlayerEnabledKey
import echo.music.iad1tya.constants.LiquidGlassSurfaceOpacityKey
import echo.music.iad1tya.constants.LiquidGlassSurfaceTintColorKey
import echo.music.iad1tya.constants.LiquidGlassTextColorKey
import echo.music.iad1tya.constants.LiquidGlassVibrancyKey
import echo.music.iad1tya.constants.ListenTogetherInTopBarKey
import echo.music.iad1tya.constants.ListenTogetherUsernameKey
import echo.music.iad1tya.constants.DockedMiniPlayerHeight
import echo.music.iad1tya.constants.DockedMiniPlayerNavGap
import echo.music.iad1tya.constants.DockedNavigationBarHeight
import echo.music.iad1tya.constants.MiniPlayerBottomSpacing
import echo.music.iad1tya.constants.MiniPlayerHeight
import echo.music.iad1tya.constants.MusicFlowEnabledKey
import echo.music.iad1tya.constants.NavigationBarAnimationSpec
import echo.music.iad1tya.constants.NavigationBarHeight
import echo.music.iad1tya.constants.PauseListenHistoryKey
import echo.music.iad1tya.constants.PauseSearchHistoryKey
import echo.music.iad1tya.constants.PureBlackKey
import echo.music.iad1tya.constants.SYSTEM_DEFAULT
import echo.music.iad1tya.constants.SelectedThemeColorKey
import echo.music.iad1tya.constants.StopMusicOnTaskClearKey
import echo.music.iad1tya.constants.UseFloatingNavBarKey
import echo.music.iad1tya.constants.UseNewMiniPlayerDesignKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.SearchHistory
import echo.music.iad1tya.echomusic.AudioDeviceBottomSheet
import echo.music.iad1tya.echomusic.UpdateNotificationHelper
import echo.music.iad1tya.echomusic.updater.checkForUpdate
import echo.music.iad1tya.echomusic.updater.getAutoUpdateCheckSetting
import echo.music.iad1tya.echomusic.updater.getUpdateNotificationsSetting
import echo.music.iad1tya.echomusic.updater.saveUpdateAvailableState
import echo.music.iad1tya.extensions.toEnum
import echo.music.iad1tya.models.stableKey
import echo.music.iad1tya.models.toMediaMetadata
import kotlinx.serialization.decodeFromString
import echo.music.iad1tya.playback.DownloadUtil
import echo.music.iad1tya.playback.MusicService
import echo.music.iad1tya.playback.MusicService.MusicBinder
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.*
import echo.music.iad1tya.ui.component.AppFloatingNavBar
import echo.music.iad1tya.ui.component.GlassEffectConfig
import echo.music.iad1tya.ui.component.LocalAppBackdrop
import echo.music.iad1tya.ui.component.LocalGlassEffectConfig
import echo.music.iad1tya.ui.component.RingtoneProgressDialog
import echo.music.iad1tya.ui.component.RingtoneTrimmerDialog
import echo.music.iad1tya.ui.component.backdrop.backdrops.layerBackdrop
import echo.music.iad1tya.ui.component.backdrop.backdrops.rememberLayerBackdrop
import echo.music.iad1tya.ui.component.floatingtabbar.rememberFloatingTabBarScrollConnection
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.player.BottomSheetPlayer
import echo.music.iad1tya.ui.screens.Screens
import echo.music.iad1tya.ui.screens.SettingDialoge
import echo.music.iad1tya.ui.screens.WelcomeDialog
import echo.music.iad1tya.ui.screens.navigationBuilder
import echo.music.iad1tya.ui.screens.settings.DarkMode
import echo.music.iad1tya.ui.screens.settings.NavigationTab
import echo.music.iad1tya.ui.screens.settings.RingtoneViewModel
import echo.music.iad1tya.ui.theme.ColorSaver
import echo.music.iad1tya.ui.theme.DefaultThemeColor
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.echomusicTheme
import echo.music.iad1tya.ui.theme.extractThemeColor
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.appBarScrollBehavior
import echo.music.iad1tya.ui.utils.resetHeightOffset
import echo.music.iad1tya.ui.utils.safeOpenExternalBrowser
import echo.music.iad1tya.utils.SyncUtils
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import echo.music.iad1tya.utils.onlinePlaylistRoute
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.utils.reportException
import echo.music.iad1tya.utils.setAppLocale
import echo.music.iad1tya.utils.validOnlinePlaylistId
import echo.music.iad1tya.viewmodels.HomeViewModel
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.dionsegijn.konfetti.compose.KonfettiView
import nl.dionsegijn.konfetti.compose.OnParticleSystemUpdateListener
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.emitter.Emitter
import timber.log.Timber

val EmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

@Suppress("DEPRECATION", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE")
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  companion object {
    private const val EXTRA_VOICE_REQUEST_HANDLED = "echo.music.voice_request_handled"
    const val ACTION_SEARCH = "echo.music.iad1tya.action.SEARCH"
    const val ACTION_LIBRARY = "echo.music.iad1tya.action.LIBRARY"
    const val ACTION_NOW_PLAYING = "echo.music.iad1tya.action.NOW_PLAYING"
    const val ACTION_QUEUE = "echo.music.iad1tya.action.QUEUE"
    const val ACTION_OUTPUT_SWITCHER = "echo.music.iad1tya.action.OUTPUT_SWITCHER"
    const val ACTION_SONG_OPTIONS = "echo.music.iad1tya.action.SONG_OPTIONS"
    const val ACTION_LYRICS = "echo.music.iad1tya.action.LYRICS"
    const val ACTION_MEDIA_OUTPUT = "com.android.settings.panel.action.MEDIA_OUTPUT"
    const val EXTRA_MEDIA_OUTPUT_PACKAGE_NAME = "com.android.settings.panel.extra.PACKAGE_NAME"
  }

  @Inject lateinit var database: MusicDatabase
  @Inject lateinit var localTasteEngine: echo.music.iad1tya.generate.LocalTasteEngine

  @Inject lateinit var downloadUtil: DownloadUtil
  @Inject lateinit var downloadCoordinator: echo.music.iad1tya.playback.DownloadCoordinator

  @Inject lateinit var syncUtils: SyncUtils

  @Inject
  lateinit var listenTogetherManager: echo.music.iad1tya.listentogether.ListenTogetherManager
  private lateinit var navController: NavHostController
  private var pendingIntent: Intent? = null

  private var playerConnection by mutableStateOf<PlayerConnection?>(null)
  private var isInPipMode by mutableStateOf(false)
  private var isServiceBound = false
  private var isActivityStarted = false
  private var deferredBindJob: kotlinx.coroutines.Job? = null

  /** Voice requests seen so far; only the latest one may start playback. */
  private var voiceRequestCount = 0

  private val serviceConnection =
    object : ServiceConnection {
      override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
        if (service is MusicBinder) {
          try {
            playerConnection =
              PlayerConnection(this@MainActivity, service, database, lifecycleScope)
            Timber.tag("MainActivity").d("PlayerConnection created successfully")

            listenTogetherManager.setPlayerConnection(playerConnection)
          } catch (e: Exception) {
            Timber.tag("MainActivity").e(e, "Failed to create PlayerConnection")

            lifecycleScope.launch {
              delay(500)
              try {
                playerConnection =
                  PlayerConnection(this@MainActivity, service, database, lifecycleScope)
                listenTogetherManager.setPlayerConnection(playerConnection)
              } catch (e2: Exception) {
                Timber.tag("MainActivity").e(e2, "Failed to create PlayerConnection on retry")
              }
            }
          }
        }
      }

      override fun onServiceDisconnected(name: ComponentName?) {

        listenTogetherManager.setPlayerConnection(null)
        playerConnection?.dispose()
        playerConnection = null
      }
    }

  private fun shouldBindImmediately(intent: Intent?): Boolean {
    val action = intent?.action ?: return false
    return action == ACTION_NOW_PLAYING ||
      action == ACTION_QUEUE ||
      action == ACTION_LYRICS ||
      action == ACTION_SONG_OPTIONS ||
      action == ACTION_OUTPUT_SWITCHER ||
      action == ACTION_MEDIA_OUTPUT ||
      action == android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH ||
      action == Intent.ACTION_VIEW ||
      action == Intent.ACTION_SEND
  }

  private fun bindMusicServiceIfNeeded() {
    deferredBindJob?.cancel()
    deferredBindJob = null
    if (isServiceBound) return
    isServiceBound =
      runCatching {
        bindService(Intent(this, MusicService::class.java), serviceConnection, BIND_AUTO_CREATE)
      }.getOrDefault(false)
  }

  private fun scheduleDeferredServiceBind() {
    if (isServiceBound || deferredBindJob?.isActive == true) return
    window.decorView.doOnPreDraw {
      if (!isActivityStarted || isServiceBound || deferredBindJob?.isActive == true) {
        return@doOnPreDraw
      }
      deferredBindJob =
        lifecycleScope.launch {
          delay(2_500L)
          if (isActivityStarted) {
            bindMusicServiceIfNeeded()
          }
        }
    }
  }

  override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean {
    if (
      isActivityStarted &&
        !isServiceBound &&
        ev?.actionMasked == android.view.MotionEvent.ACTION_DOWN
    ) {
      bindMusicServiceIfNeeded()
    }
    return super.dispatchTouchEvent(ev)
  }

  override fun onStart() {
    super.onStart()
    isActivityStarted = true
    echo.music.iad1tya.utils.IconUtils.migrateToCadenceAliasIfNeeded(this)
    echo.music.iad1tya.utils.IconUtils.applyTaskDescription(this)

    // Never spam POST_NOTIFICATIONS on every onStart()/resume (especially launch #1 alongside
    // ConnectAccountsScreen). Request it once just-in-time on first active playback below.
    // Defer BIND_AUTO_CREATE past Frame 1 on cold start so it does not defeat the T+3s delay;
    // bind immediately when MusicService is already alive, an intent needs playback, or on touch.
    if (MusicService.currentInstance() != null || shouldBindImmediately(intent)) {
      bindMusicServiceIfNeeded()
    } else {
      scheduleDeferredServiceBind()
    }

    lifecycleScope.launch(Dispatchers.IO) {
      runCatching {
        com.music.echo.spotify.SpotifyTwoWaySyncManager.flushPendingRetries(applicationContext)
      }
    }
  }

  override fun onStop() {
    isActivityStarted = false
    deferredBindJob?.cancel()
    deferredBindJob = null
    if (!isChangingConfigurations) {
      val now = System.currentTimeMillis()
      lifecycleScope.launch(Dispatchers.IO) {
        runCatching {
          dataStore.edit { prefs ->
            prefs[echo.music.iad1tya.constants.LastAppBackgroundedAtMsKey] = now
          }
        }
      }
    }
    if (isServiceBound) {
      runCatching { unbindService(serviceConnection) }
      isServiceBound = false
    }
    super.onStop()
  }

  override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
    com.dpi.DensityScaler.onConfigurationChanged(this, newConfig)
    super.onConfigurationChanged(newConfig)
  }

  override fun onPictureInPictureModeChanged(
    isInPictureInPictureMode: Boolean,
    newConfig: android.content.res.Configuration,
  ) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    isInPipMode = isInPictureInPictureMode
  }

  override fun onDestroy() {
    super.onDestroy()
    val wasPlaying = playerConnection?.isPlaying?.value == true
    listenTogetherManager.setPlayerConnection(null)
    playerConnection?.dispose()
    if (dataStore.get(StopMusicOnTaskClearKey, true) && wasPlaying && isFinishing) {
      stopService(Intent(this, MusicService::class.java))
      playerConnection = null
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (isActivityStarted && shouldBindImmediately(intent)) {
      bindMusicServiceIfNeeded()
    }
    if (::navController.isInitialized) {
      handleDeepLinkIntent(intent, navController)
      handleAssistantSearchIntent(intent, navController)
    } else {
      pendingIntent = intent
    }
  }

  private var isPlaying = false

  override fun startForegroundService(service: Intent): android.content.ComponentName? {
    return try {
      super.startForegroundService(service)
    } catch (e: Exception) {
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          e is android.app.ForegroundServiceStartNotAllowedException
      ) {
        Timber.e(e, "Suppressed ForegroundServiceStartNotAllowedException in MainActivity")
        null
      } else {
        throw e
      }
    }
  }

  @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
  @OptIn(ExperimentalMaterial3Api::class)
  override fun onCreate(savedInstanceState: Bundle?) {
    installSplashScreen()
    super.onCreate(savedInstanceState)

    // Defer MusicService warmup well past Frame 1 + initial Home render so cold start
    // after long hours stays silky smooth and never triggers a 60s CPU/network storm.
    lifecycleScope.launch {
      kotlinx.coroutines.delay(3_000L)
      if (isActivityStarted) {
        bindMusicServiceIfNeeded()
      }
      try {
        startService(Intent(this@MainActivity, echo.music.iad1tya.playback.MusicService::class.java))
      } catch (e: Exception) {
        timber.log.Timber.e(e, "Failed to pre-start MusicService for warmup")
      }
    }

    // Lazily load custom display density override off Main; 99.9% of users stay at 1.0f.
    lifecycleScope.launch(Dispatchers.IO) {
      val customConfig = com.dpi.DensityScaler.loadConfigurationIfNeeded(this@MainActivity)
      if (customConfig != null) {
        withContext(Dispatchers.Main) {
          customConfig.applyDensityScaling(this@MainActivity)
        }
      }
    }

    window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
    WindowCompat.setDecorFitsSystemWindows(window, false)

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      val cachedLang = echo.music.iad1tya.utils.cachedSettingsPreferences?.get(AppLanguageKey)
      if (cachedLang != null) {
        val locale =
          cachedLang.takeUnless { it == SYSTEM_DEFAULT }?.let { Locale.forLanguageTag(it) }
            ?: Locale.getDefault()
        setAppLocale(this, locale)
      } else {
        lifecycleScope.launch(Dispatchers.IO) {
          val storedLang =
            runCatching { dataStore.data.first()[AppLanguageKey] }.getOrNull() ?: return@launch
          if (storedLang != SYSTEM_DEFAULT) {
            val targetLocale = Locale.forLanguageTag(storedLang)
            if (targetLocale != Locale.getDefault()) {
              withContext(Dispatchers.Main) { setAppLocale(this@MainActivity, targetLocale) }
            }
          }
        }
      }
    }

    lifecycleScope.launch(Dispatchers.IO) {
      val restoreFailFile =
        java.io.File(filesDir, echo.music.iad1tya.viewmodels.BackupRestoreViewModel.RESTORE_FAILED_REASON_FILE)
      if (restoreFailFile.exists()) {
        val reason = runCatching { restoreFailFile.readText().trim() }.getOrDefault("")
        runCatching { restoreFailFile.delete() }
        val msg =
          if (reason.isNotBlank()) "Backup restore failed: $reason"
          else "Backup restore failed. Your previous data was kept."
        withContext(Dispatchers.Main) {
          android.widget.Toast.makeText(this@MainActivity, msg, android.widget.Toast.LENGTH_LONG).show()
        }
      }

      val clearExportFile = java.io.File(filesDir, "clear_export_state")
      if (clearExportFile.exists()) {
        dataStore.edit { preferences ->
          preferences.remove(echo.music.iad1tya.constants.ExportingSongIdsKey)
          preferences.remove(echo.music.iad1tya.constants.ExportedSongIdsKey)
          preferences.remove(echo.music.iad1tya.constants.ExportProgressKey)
        }
        runCatching { clearExportFile.delete() }
      }
    }

    lifecycleScope.launch(Dispatchers.IO) {
      dataStore.data
        .map {
          (try {
            it[DisableScreenshotKey]
          } catch (e: Exception) {
            null
          }) ?: false
        }
        .distinctUntilChanged()
        .collectLatest { secure ->
          withContext(Dispatchers.Main) {
            if (secure) {
              window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE,
              )
            } else {
              window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
          }
        }
    }

    lifecycleScope.launch(Dispatchers.IO) {
      // Wait for idle so daily AI recs never fight cold-start Home rendering.
      kotlinx.coroutines.delay(18_000L)
      val aiRecommendationsEnabled =
        dataStore.data.map { it[AiRecommendationsKey] ?: false }.first()
      if (aiRecommendationsEnabled) {
        val lastUpdate = dataStore.data.map { it[LastAiRecommendationUpdateDayKey] ?: 0L }.first()
        val currentDay = System.currentTimeMillis() / (1000 * 60 * 60 * 24)
        if (lastUpdate != currentDay) {
          dataStore.edit { it[LastAiRecommendationUpdateDayKey] = currentDay }
          AiRecommendationHelper.generateRecommendations(this@MainActivity)
        }
      }

      dataStore.data
        .map {
          (try {
            it[AiRecommendationsKey]
          } catch (e: Exception) {
            null
          }) ?: false
        }
        .distinctUntilChanged()
        .collectLatest { enabled ->
          try {
            val workManager = androidx.work.WorkManager.getInstance(this@MainActivity)
            if (enabled) {
              val request =
                androidx.work
                  .PeriodicWorkRequestBuilder<echo.music.iad1tya.ai.AiRecommendationWorker>(
                    1,
                    java.util.concurrent.TimeUnit.DAYS,
                  )
                  .setConstraints(
                    androidx.work.Constraints.Builder()
                      .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                      .build(),
                  )
                  .build()
              workManager.enqueueUniquePeriodicWork(
                "AiRecommendationWorker",
                androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                request,
              )
            } else {
              workManager.cancelUniqueWork("AiRecommendationWorker")
            }
          } catch (e: Exception) {
            Timber.e(e, "Failed to update AiRecommendationWorker schedule")
          }
        }
    }

    // Register dynamic ShortcutManager fallbacks off Main when packageName differs from the
    // static shortcuts.xml targetPackage (debug ".debug" suffix or -PvivoIslandPackage builds).
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1 && packageName != "com.oshostream.music") {
      lifecycleScope.launch(Dispatchers.IO) {
        delay(6_000L)
        runCatching {
          val shortcutManager = getSystemService(android.content.pm.ShortcutManager::class.java)
            ?: return@runCatching
          val searchIntent =
            Intent(this@MainActivity, MainActivity::class.java).apply {
              action = ACTION_SEARCH
              `package` = packageName
            }
          val libraryIntent =
            Intent(this@MainActivity, MainActivity::class.java).apply {
              action = ACTION_LIBRARY
              `package` = packageName
            }
          val searchShortcut =
            android.content.pm.ShortcutInfo.Builder(this@MainActivity, "dynamic_search")
              .setShortLabel(getString(R.string.search))
              .setIcon(
                android.graphics.drawable.Icon.createWithResource(
                  this@MainActivity,
                  R.drawable.shortcut_search,
                ),
              )
              .setIntent(searchIntent)
              .build()
          val libraryShortcut =
            android.content.pm.ShortcutInfo.Builder(this@MainActivity, "dynamic_library")
              .setShortLabel(getString(R.string.filter_library))
              .setIcon(
                android.graphics.drawable.Icon.createWithResource(
                  this@MainActivity,
                  R.drawable.shortcut_library,
                ),
              )
              .setIntent(libraryIntent)
              .build()
          shortcutManager.dynamicShortcuts = listOf(searchShortcut, libraryShortcut)
        }
      }
    }

    setContent {
      echomusicApp(
        playerConnection = playerConnection,
        database = database,
        downloadUtil = downloadUtil,
        syncUtils = syncUtils,
      )
    }
  }

  @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
  @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  private fun echomusicApp(
    playerConnection: PlayerConnection?,
    database: MusicDatabase,
    downloadUtil: DownloadUtil,
    syncUtils: SyncUtils,
  ) {
    // Default false so Cadence keeps its unified Quiet Premium #8DB7FF accent everywhere
    // instead of turning Settings & toggles pink/orange from album art.
    val enableAlbumArtThemeRecoloring by
      rememberPreference(AlbumArtThemeRecoloringKey, defaultValue = false)
    val isEffectivelyPlaying by
      playerConnection?.isEffectivelyPlaying?.collectAsStateWithLifecycle(initialValue = false)
        ?: remember { mutableStateOf(false) }
    val enableHighRefreshRate by rememberPreference(EnableHighRefreshRateKey, defaultValue = true)
    val context = LocalContext.current
    var showUpdateDialog by remember { androidx.compose.runtime.mutableStateOf(false) }
    var availableUpdateVersion by remember { androidx.compose.runtime.mutableStateOf("") }
    var availableUpdateChangelog by remember {
      androidx.compose.runtime.mutableStateOf<
        List<echo.music.iad1tya.echomusic.updater.ChangelogSection>,
      >(
        emptyList(),
      )
    }
    var availableUpdateDescription by remember {
      androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    var availableUpdateApkUrl by remember { androidx.compose.runtime.mutableStateOf("") }
    var availableUpdateSizeMb by remember { androidx.compose.runtime.mutableStateOf("") }
    var availableUpdateSha256 by remember { androidx.compose.runtime.mutableStateOf("") }
    var availableUpdateVersionCode by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var forcedUpdateManifest by remember {
      androidx.compose.runtime.mutableStateOf<
        echo.music.iad1tya.echomusic.updater.CadenceUpdateManifest?,
      >(null)
    }
    LaunchedEffect(context) {
      val cached =
        withContext(Dispatchers.IO) {
          echo.music.iad1tya.echomusic.updater.getCachedForcedUpdate(context)
        }
      if (cached != null && forcedUpdateManifest == null) {
        forcedUpdateManifest = cached
      }
    }
    var whatsNewInfo by remember {
      androidx.compose.runtime.mutableStateOf<echo.music.iad1tya.echomusic.updater.WhatsNewInfo?>(
        null,
      )
    }
    var showPostUpdateBanner by remember { mutableStateOf(false) }
    var showPostUpdateHighlightsSheet by remember { mutableStateOf(false) }
    var postUpdateBullets by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingReadyManifest by remember {
      androidx.compose.runtime.mutableStateOf<
        echo.music.iad1tya.echomusic.updater.CadenceUpdateManifest?,
      >(null)
    }
    var readyUpdateFile by remember { mutableStateOf<java.io.File?>(null) }
    var showUpdateReadyBanner by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
      kotlinx.coroutines.withContext(Dispatchers.IO) {
        echo.music.iad1tya.echomusic.updater.cleanupInstalledUpdateApks(context)
      }
      val currentVersion = BuildConfig.VERSION_NAME
      val currentCode = BuildConfig.VERSION_CODE
      val lastSeenVersion =
        echo.music.iad1tya.echomusic.updater.getLastSeenChangelogVersion(context)
      val lastSeenCode =
        echo.music.iad1tya.echomusic.updater.getLastSeenVersionCode(context)

      if (lastSeenCode == 0) {
        // Fresh install only: seed defaults without overwriting user preferences on upgrades
        if (lastSeenVersion.isEmpty()) {
          context.dataStore.edit { preferences ->
            preferences[echo.music.iad1tya.constants.ForceOpusKey] = true
            preferences[echo.music.iad1tya.constants.EnableCronetKey] = true
          }
        }
        echo.music.iad1tya.echomusic.updater.saveLastSeenVersionCode(context, currentCode)
        echo.music.iad1tya.echomusic.updater.saveLastSeenChangelogVersion(context, currentVersion)
      } else if (lastSeenCode in 1 until currentCode) {
        postUpdateBullets =
          echo.music.iad1tya.echomusic.updater.getPendingWhatsNew(context, currentCode)
            ?.bullets
            .orEmpty()
        echo.music.iad1tya.echomusic.updater.saveLastSeenVersionCode(context, currentCode)
        echo.music.iad1tya.echomusic.updater.saveLastSeenChangelogVersion(context, currentVersion)
        kotlinx.coroutines.delay(600L)
        showPostUpdateBanner = true
      } else if (lastSeenVersion.isEmpty()) {
        echo.music.iad1tya.echomusic.updater.saveLastSeenChangelogVersion(context, currentVersion)
      } else if (lastSeenVersion != currentVersion) {
        whatsNewInfo = null
      }
    }

    val performCadenceUpdateCheck: suspend (Boolean) -> Unit = { forceCheck ->
      echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.loadCached(context)
      echo.music.iad1tya.spotify.Spotify.onHashExpired = { op ->
        lifecycleScope.launch(Dispatchers.IO) {
          echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.refreshOnHashExpired(context, op)
        }
      }
      val now = System.currentTimeMillis()
      val lastCheck = echo.music.iad1tya.echomusic.updater.getLastUpdateCheckMs(context)
      if (forceCheck || now - echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.lastSyncedMs(context) >= 15 * 60 * 1000L) {
        echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.refresh(context)
      }
      if (forceCheck || forcedUpdateManifest != null || now - lastCheck >= 15 * 60 * 1000L) {
        val manifest = echo.music.iad1tya.echomusic.updater.fetchCadenceUpdateManifest(context)
        if (manifest != null) {
          if (manifest.isUpdateAvailable) {
            showUpdateDialog = false
            echo.music.iad1tya.echomusic.updater.savePendingWhatsNew(context, manifest)
            val resolvedTarget = manifest.resolveForDevice()
            val hasValidUrl = resolvedTarget.apkUrl.startsWith("https://", ignoreCase = true)
            val isCriticalBlock = manifest.isForced && hasValidUrl
            val ready =
              kotlinx.coroutines.withContext(Dispatchers.IO) {
                echo.music.iad1tya.echomusic.updater.findReadyUpdateApk(
                  context,
                  manifest.latestVersionName,
                  manifest.latestVersionCode,
                )
              }
            if (isCriticalBlock) {
              // Forced builds with a verified https:// APK URL block immediately
              forcedUpdateManifest = manifest
              showUpdateReadyBanner = false
            } else if (ready != null) {
              // Optional update already downloaded & verified: show non-blocking ready pill (never hijack!)
              forcedUpdateManifest = null
              pendingReadyManifest = manifest
              readyUpdateFile = ready
              showUpdateReadyBanner = true
            } else if (hasValidUrl) {
              // Silent-until-ready: stay completely inside the app while downloading in background
              forcedUpdateManifest = null
              pendingReadyManifest = manifest
              readyUpdateFile = null
              val autoMode = echo.music.iad1tya.echomusic.updater.getAutoDownloadMode(context)
              if (autoMode != echo.music.iad1tya.echomusic.updater.AutoDownloadMode.OFF &&
                echo.music.iad1tya.echomusic.updater.supportsInAppInstall(context)
              ) {
                echo.music.iad1tya.echomusic.updater.enqueueResolvedUpdateDownload(
                  context = context,
                  manifest = manifest,
                  silent = true,
                  wifiOnly = autoMode == echo.music.iad1tya.echomusic.updater.AutoDownloadMode.WIFI_ONLY,
                )
              }
            } else {
              // Empty/invalid apkUrl: never brick the user on an un-installable screen
              forcedUpdateManifest = null
              showUpdateReadyBanner = false
            }
          } else {
            forcedUpdateManifest = null
            pendingReadyManifest = null
            readyUpdateFile = null
            showUpdateReadyBanner = false
            showUpdateDialog = false
          }
        }
      }
    }

    var initialUpdateCheckScheduled by remember { mutableStateOf(false) }
    var lastUpdateCheckLaunchMs by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
      kotlinx.coroutines.delay(5_000L)
      lastUpdateCheckLaunchMs = android.os.SystemClock.elapsedRealtime()
      initialUpdateCheckScheduled = true
      performCadenceUpdateCheck(true)
    }

    val lifecycleOwnerForUpdates = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val updateCheckScope = rememberCoroutineScope()
    DisposableEffect(lifecycleOwnerForUpdates) {
      val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
        if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
          val elapsed = android.os.SystemClock.elapsedRealtime() - lastUpdateCheckLaunchMs
          if (initialUpdateCheckScheduled && elapsed >= 10_000L) {
            lastUpdateCheckLaunchMs = android.os.SystemClock.elapsedRealtime()
            updateCheckScope.launch {
              performCadenceUpdateCheck(false)
            }
          }
        }
      }
      lifecycleOwnerForUpdates.lifecycle.addObserver(observer)
      onDispose { lifecycleOwnerForUpdates.lifecycle.removeObserver(observer) }
    }

    // Observe silent background update completion off main thread and show non-blocking ready pill.
    // Guarded on pendingReadyManifest != null so WorkManager is NOT initialized on Frame 1.
    DisposableEffect(lifecycleOwnerForUpdates, pendingReadyManifest?.latestVersionCode) {
      val activeManifest = pendingReadyManifest
      if (activeManifest == null) {
        return@DisposableEffect onDispose {}
      }
      val liveData =
        androidx.work.WorkManager.getInstance(context)
          .getWorkInfosForUniqueWorkLiveData(
            echo.music.iad1tya.echomusic.updater.CADENCE_UPDATE_WORK_NAME,
          )
      val workObserver =
        androidx.lifecycle.Observer<List<androidx.work.WorkInfo>> { infos ->
          val info = infos?.firstOrNull() ?: return@Observer
          if (info.state != androidx.work.WorkInfo.State.SUCCEEDED) return@Observer
          val target = pendingReadyManifest ?: activeManifest
          val workVersion = info.outputData.getString(
            echo.music.iad1tya.echomusic.updater.downloadmanager.UpdateDownloadWorker.KEY_VERSION,
          )
          if (workVersion != null && workVersion != target.latestVersionName) return@Observer
          val path = info.outputData.getString(
            echo.music.iad1tya.echomusic.updater.downloadmanager.UpdateDownloadWorker.KEY_FILE_PATH,
          ) ?: return@Observer
          updateCheckScope.launch {
            val file = java.io.File(path)
            val isValid =
              kotlinx.coroutines.withContext(Dispatchers.IO) {
                echo.music.iad1tya.echomusic.updater.validateDownloadedApk(
                  context,
                  file,
                  target.latestVersionCode,
                ) == null
              }
            if (isValid) {
              readyUpdateFile = file
              if (forcedUpdateManifest == null) {
                if (target.isForced && target.resolveForDevice().apkUrl.startsWith("https://", ignoreCase = true)) {
                  forcedUpdateManifest = target
                  showUpdateReadyBanner = false
                } else {
                  showUpdateReadyBanner = true
                }
              }
            }
          }
        }
      liveData.observe(lifecycleOwnerForUpdates, workObserver)
      onDispose { liveData.removeObserver(workObserver) }
    }

    LaunchedEffect(enableHighRefreshRate) {
      val window = this@MainActivity.window
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val layoutParams = window.attributes
        if (enableHighRefreshRate) {
          layoutParams.preferredDisplayModeId = 0
        } else {
          val modes = window.windowManager.defaultDisplay.supportedModes
          val mode60 =
            modes.firstOrNull { kotlin.math.abs(it.refreshRate - 60f) < 1f }
              ?: modes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }

          if (mode60 != null) {
            layoutParams.preferredDisplayModeId = mode60.modeId
          }
        }
        window.attributes = layoutParams
      } else {
        val params = window.attributes
        if (enableHighRefreshRate) {
          params.preferredRefreshRate = 0f
        } else {
          params.preferredRefreshRate = 60f
        }
        window.attributes = params
      }
    }

    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.ON)
    val useDarkSystemBars =
      when (darkTheme) {
        DarkMode.ON -> true
        DarkMode.OFF -> false
        DarkMode.AUTO -> isSystemInDarkTheme()
      }
    LaunchedEffect(useDarkSystemBars) { setSystemBarAppearance(useDarkSystemBars) }
    val isSystemInDarkTheme = isSystemInDarkTheme()
    val useDarkTheme =
      remember(darkTheme, isSystemInDarkTheme) {
        if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
      }

    LaunchedEffect(useDarkTheme) { setSystemBarAppearance(useDarkTheme) }

    val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = true)
    val isNothingTheme by rememberPreference(IsNothingThemeKey, defaultValue = false)
    val pureBlack =
      remember(pureBlackEnabled, useDarkTheme, isNothingTheme) {
        (pureBlackEnabled || isNothingTheme) && useDarkTheme
      }
    val isMonochrome by rememberPreference(IsMonochromeThemeKey, defaultValue = false)

    val (selectedThemeColorInt) =
      rememberPreference(SelectedThemeColorKey, defaultValue = DefaultThemeColor.toArgb())
    val selectedThemeColor = Color(selectedThemeColorInt)

    var themeColor by
      rememberSaveable(stateSaver = ColorSaver) { mutableStateOf(selectedThemeColor) }

    LaunchedEffect(
      playerConnection,
      enableAlbumArtThemeRecoloring,
      isEffectivelyPlaying,
      selectedThemeColor,
      isNothingTheme,
    ) {
      val connection = playerConnection
      if (
        isNothingTheme ||
          !enableAlbumArtThemeRecoloring ||
          !isEffectivelyPlaying ||
          connection == null
      ) {
        themeColor = selectedThemeColor
        return@LaunchedEffect
      }

      connection.service.currentMediaMetadata.collectLatest { song ->
        val artworkThemeColor =
          if (song?.thumbnailUrl != null) {
            try {
              echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getOrExtract(
                context = this@MainActivity,
                url = song.thumbnailUrl,
                fallbackColor = selectedThemeColor,
              )?.dominantColor
            } catch (e: CancellationException) {
              throw e
            } catch (e: Exception) {
              null
            }
          } else {
            null
          }

        themeColor = artworkThemeColor ?: selectedThemeColor
      }
    }

    echomusicTheme(
      darkTheme = useDarkTheme,
      pureBlack = pureBlack,
      isMonochrome = isMonochrome,
      isNothingTheme = isNothingTheme,
      themeColor = themeColor,
    ) {
      val hapticHelper = rememberHapticHelper()

      if (showUpdateDialog && forcedUpdateManifest == null) {
        echo.music.iad1tya.echomusic.component.UpdateAvailableDialog(
          version = availableUpdateVersion,
          changelog = availableUpdateChangelog,
          description = availableUpdateDescription,
          apkUrl = availableUpdateApkUrl,
          sizeMb = availableUpdateSizeMb,
          sha256 = availableUpdateSha256,
          versionCode = availableUpdateVersionCode,
          onDismiss = { showUpdateDialog = false },
        )
      } else if (forcedUpdateManifest == null) {
        whatsNewInfo?.let { info ->
          echo.music.iad1tya.echomusic.updater.WhatsNewDialog(
            version = BuildConfig.VERSION_NAME,
            info = info,
            onDismiss = {
              echo.music.iad1tya.echomusic.updater.saveLastSeenChangelogVersion(
                context,
                BuildConfig.VERSION_NAME,
              )
              whatsNewInfo = null
            },
          )
        }
      }
      val nothingTokens = MaterialTheme.nothing
      BoxWithConstraints(
        modifier =
          Modifier.fillMaxSize()
            .background(
              when {
                isNothingTheme -> nothingTokens.canvas
                pureBlack -> Color.Black
                else -> MaterialTheme.colorScheme.surface
              },
            ),
      ) {
        val windowLayout =
          echo.music.iad1tya.ui.adaptive.rememberCadenceWindowLayout(
            windowWidthDp = maxWidth,
            windowHeightDp = maxHeight,
          )
        var isRightPanelOpen by rememberSaveable { mutableStateOf(false) }
        val focusManager = LocalFocusManager.current
        val density = LocalDensity.current
        val configuration = LocalWindowInfo.current
        val cutoutInsets = WindowInsets.displayCutout
        val windowsInsets = WindowInsets.systemBars
        val bottomInset = with(density) { windowsInsets.getBottom(density).toDp() }
        val bottomInsetDp = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

        val navController = rememberNavController()
        val blockedArtists by
          remember {
            dataStore.data
              .map { it[BlockedArtistsKey] ?: emptySet() }
              .distinctUntilChanged()
          }.collectAsStateWithLifecycle(initialValue = emptySet())
        LaunchedEffect(blockedArtists) {
          com.music.innertube.YouTube.blockedArtists = blockedArtists
        }
        val dislikedSongs by
          remember {
            dataStore.data
              .map { it[DislikedSongsKey] ?: emptySet() }
              .distinctUntilChanged()
          }.collectAsStateWithLifecycle(initialValue = emptySet())
        LaunchedEffect(dislikedSongs) {
          com.music.innertube.YouTube.dislikedSongs = dislikedSongs
        }
        val homeViewModel: HomeViewModel = hiltViewModel()
        val accountImageUrl by homeViewModel.accountImageUrl.collectAsStateWithLifecycle()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val onRailSearchLongClick: () -> Unit =
          remember(navController) {
            {} // User requested to disable opening the recognize music page on long press
          }

        val (previousTab, setPreviousTab) = rememberSaveable { mutableStateOf("home") }

        val (listenTogetherInTopBar) =
          rememberPreference(ListenTogetherInTopBarKey, defaultValue = true)
        val navigationItems =
          remember(listenTogetherInTopBar) {
            if (listenTogetherInTopBar) {
              Screens.MainScreens.filter { it != Screens.ListenTogether }
            } else {
              Screens.MainScreens
            }
          }
        val (useNewMiniPlayerDesign) =
          rememberPreference(
            UseNewMiniPlayerDesignKey,
            defaultValue = echo.music.iad1tya.constants.DefaultUseNewMiniPlayerDesign,
          )
        val (musicFlowEnabled) = rememberPreference(MusicFlowEnabledKey, defaultValue = true)
        val defaultOpenTab = remember {
          echo.music.iad1tya.utils.cachedSettingsPreferences
            ?.get(DefaultOpenTabKey)
            .toEnum(defaultValue = NavigationTab.HOME)
        }
        val tabOpenedFromShortcut = remember {
          when (intent?.action) {
            ACTION_SEARCH -> NavigationTab.SEARCH
            ACTION_LIBRARY -> NavigationTab.LIBRARY
            else -> null
          }
        }

        val topLevelScreens = remember {
          listOf(
            Screens.Home.route,
            Screens.Podcast.route,
            Screens.Library.route,
            Screens.ListenTogether.route,
            "settings",
          )
        }

        val (query, onQueryChange) =
          rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }

        val onSearch: (String) -> Unit = remember {
          { searchQuery ->
            if (searchQuery.isNotEmpty()) {
              navController.navigate("search/${android.net.Uri.encode(searchQuery)}")

              if (dataStore[PauseSearchHistoryKey] != true) {
                lifecycleScope.launch(Dispatchers.IO) {
                  database.query { insert(SearchHistory(query = searchQuery)) }
                }
              }
            }
          }
        }

        val currentRoute by remember { derivedStateOf { navBackStackEntry?.destination?.route } }

        val inSearchScreen by remember {
          derivedStateOf { currentRoute?.startsWith("search/") == true }
        }
        val navigationItemRoutes =
          remember(navigationItems) { navigationItems.map { it.route }.toSet() }

        val shouldShowNavigationBar =
          remember(currentRoute, navigationItemRoutes) {
            currentRoute == null ||
              navigationItemRoutes.contains(currentRoute) ||
              currentRoute!!.startsWith("search/") ||
              currentRoute!!.startsWith("album/") ||
              currentRoute!!.startsWith("spotify_album/") ||
              currentRoute!!.startsWith("online_playlist/") ||
              currentRoute!!.startsWith("local_playlist/") ||
              currentRoute!!.startsWith("spotify_playlist/") ||
              currentRoute!!.startsWith("spotify_mood/") ||
              currentRoute!!.startsWith("spotify_browse_section/") ||
              currentRoute!!.startsWith("spotify_home_section/") ||
              currentRoute!!.startsWith("browse/") ||
              currentRoute!!.startsWith("youtube_browse/") ||
              currentRoute == "charts_screen" ||
              currentRoute == "new_release" ||
              currentRoute == "mood_and_genres" ||
              currentRoute == "local_songs" ||
              currentRoute == "downloaded_hub" ||
              currentRoute!!.startsWith("downloaded_hub?") ||
              currentRoute == "account" ||
              currentRoute == "listen_together_from_topbar" ||
              currentRoute!!.startsWith("detailed_listening_history/") ||
              currentRoute == "blocked_artists" ||
              currentRoute == "disliked_songs" ||
              currentRoute == "generate" ||
              currentRoute!!.startsWith("auto_playlist/") ||
              currentRoute!!.startsWith("cache_playlist/") ||
              currentRoute == "offline_backup" ||
              currentRoute!!.startsWith("offline_backup/") ||
              currentRoute!!.startsWith("top_playlist/") ||
              currentRoute!!.startsWith("bottom_playlist/") ||
              currentRoute!!.startsWith("artist/") ||
              currentRoute!!.startsWith("podcast_channel/") ||
              currentRoute == "manage_following" ||
              currentRoute == "your_episodes" ||
              currentRoute!!.startsWith("settings") ||
              currentRoute!!.startsWith("stats") ||
              currentRoute == "history"
          }

        // Spotify Tablet Visual Parity shell: NO left NavigationRail / Sidebar / 76dp bar.
        // Phones (< 600.dp) remain 100% unchanged. Tablets use side-by-side Floating Bottom Dock.
        val showRail = false
        val showTabletDock = windowLayout.useTabletFloatingDock
        val isChromeRoute =
          currentRoute != "update" &&
            currentRoute != "login" &&
            currentRoute?.startsWith(echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_ROUTE) != true
        val leftShellWidth = 0.dp
        val showBottomPlayerRoute =
          isChromeRoute &&
            currentRoute != "listen_together/chat" &&
            currentRoute != "ambient_mode" &&
            currentRoute != "music_flow" &&
            currentRoute != "podcast_video" &&
            currentRoute != "choose_podcasts" &&
            currentRoute != "uptime" &&
            currentRoute != "wrapped" &&
            currentRoute?.startsWith("settings/spotify_login") != true &&
            currentRoute?.startsWith("settings/navidrome_login") != true &&
            currentRoute?.startsWith("settings/jellyfin_login") != true
        val mediaMetadata by
          playerConnection?.mediaMetadata?.collectAsStateWithLifecycle()
            ?: remember { mutableStateOf(null) }
        val showRightPanel =
          windowLayout.supportsRightPanel && isRightPanelOpen && mediaMetadata != null && showBottomPlayerRoute
        val contentPaneWidth =
          (maxWidth - if (showRightPanel) windowLayout.rightPanelWidth + 8.dp else 0.dp)
            .coerceAtLeast(320.dp)

        val (useFloatingNavBar) = rememberPreference(UseFloatingNavBarKey, defaultValue = false)
        val offlineUiState by
          echo.music.iad1tya.utils.OfflineModeController.state.collectAsStateWithLifecycle()
        val isOfflineBarVisible =
          !useFloatingNavBar &&
            shouldShowNavigationBar &&
            !showTabletDock &&
            offlineUiState.connectivity != echo.music.iad1tya.utils.ConnectivityState.ONLINE
        val isTabletOfflinePillVisible =
          showTabletDock &&
            shouldShowNavigationBar &&
            offlineUiState.connectivity != echo.music.iad1tya.utils.ConnectivityState.ONLINE
        val offlineBarHeight by
          animateDpAsState(
            targetValue =
              if (isOfflineBarVisible)
                echo.music.iad1tya.ui.component.ConnectivityStatusBarHeight
              else 0.dp,
            animationSpec = tween(durationMillis = 200),
            label = "offlineBarHeight",
          )
        val activeNavBarHeight =
          if (useFloatingNavBar) NavigationBarHeight else DockedNavigationBarHeight

        val navPadding =
          if (shouldShowNavigationBar && !showRail) {
            activeNavBarHeight
          } else {
            0.dp
          }

        val navigationBarHeight by
          animateDpAsState(
            targetValue = if (shouldShowNavigationBar && !showRail) activeNavBarHeight else 0.dp,
            animationSpec = NavigationBarAnimationSpec,
            label = "navBarHeight",
          )

        val (collapseNavBarOnScroll) =
          rememberPreference(
            CollapseNavBarOnScrollKey,
            defaultValue = echo.music.iad1tya.constants.DefaultCollapseNavBarOnScroll,
          )
        val floatingNavBarScrollConnection =
          rememberFloatingTabBarScrollConnection(scrollThreshold = 56.dp)
        val isDefaultNavCollapsed =
          collapseNavBarOnScroll &&
            !useFloatingNavBar &&
            !showRail &&
            shouldShowNavigationBar &&
            floatingNavBarScrollConnection.isInline

        val playerBottomSheetState =
          rememberBottomSheetState(
            dismissedBound = 0.dp,
            collapsedBound =
              if (showTabletDock) {
                0.dp
              } else if (useFloatingNavBar && !showRail && shouldShowNavigationBar) {
                0.dp
              } else if (isDefaultNavCollapsed) {
                bottomInset +
                  offlineBarHeight +
                  FloatingToolbarBottomPadding +
                  DockedMiniPlayerHeight
              } else {
                bottomInset +
                  offlineBarHeight +
                  (if (!showRail && shouldShowNavigationBar) navPadding else 0.dp) +
                  DockedMiniPlayerNavGap +
                  DockedMiniPlayerHeight
              },
            expandedBound = maxHeight,
            collapsedBoundAnimationSpec =
              if (!useFloatingNavBar && !showRail && shouldShowNavigationBar) {
                echo.music.iad1tya.ui.theme.CadenceMotion.boundsAdjustSpec
              } else {
                NavigationBarAnimationSpec
              },
          )

        var expandQueueRequested by remember { mutableStateOf(false) }
        var showPlayerMenuRequested by remember { mutableStateOf(false) }
        var showAudioDeviceBottomSheet by remember { mutableStateOf(false) }
        var showLyricsRequested by remember { mutableStateOf(false) }

        val handleWidgetAction: (Intent) -> Unit = remember {
          { targetIntent ->
            when (targetIntent.action) {
              ACTION_NOW_PLAYING -> {
                playerBottomSheetState.expandSoft()
              }
              ACTION_QUEUE -> {
                playerBottomSheetState.expandSoft()
                expandQueueRequested = true
              }
              ACTION_SONG_OPTIONS -> {
                playerBottomSheetState.expandSoft()
                showPlayerMenuRequested = true
              }
              ACTION_OUTPUT_SWITCHER -> {
                var launchedSystemPanel = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                  try {
                    val panelIntent =
                      Intent(ACTION_MEDIA_OUTPUT).apply {
                        putExtra(EXTRA_MEDIA_OUTPUT_PACKAGE_NAME, packageName)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                      }
                    if (packageManager.resolveActivity(panelIntent, 0) != null) {
                      startActivity(panelIntent)
                      launchedSystemPanel = true
                    }
                  } catch (_: Exception) {}
                }
                if (!launchedSystemPanel) {
                  showAudioDeviceBottomSheet = true
                }
              }
              ACTION_LYRICS -> {
                playerBottomSheetState.expandSoft()
                showLyricsRequested = true
              }
              echo.music.iad1tya.widget.EchoMusicWidgetManager.ACTION_OPEN_WIDGET_TARGET -> {
                val targetType =
                  targetIntent.getStringExtra(
                    echo.music.iad1tya.widget.EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_TYPE,
                  )
                val targetId =
                  targetIntent.getStringExtra(
                    echo.music.iad1tya.widget.EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_ID,
                  )
                val targetTitle =
                  targetIntent
                    .getStringExtra(
                      echo.music.iad1tya.widget.EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_TITLE,
                    )
                    .orEmpty()
                val targetCover =
                  targetIntent
                    .getStringExtra(
                      echo.music.iad1tya.widget.EchoMusicWidgetManager.EXTRA_WIDGET_TARGET_COVER,
                    )
                    .orEmpty()
                if (!targetId.isNullOrBlank()) {
                  val route =
                    when (targetType) {
                      echo.music.iad1tya.widget.EchoMusicWidgetManager.TARGET_ALBUM ->
                        if (targetId.startsWith("SP_ALB_")) {
                          "spotify_album/${targetId.removePrefix("SP_ALB_")}"
                        } else {
                          "album/$targetId"
                        }
                      echo.music.iad1tya.widget.EchoMusicWidgetManager.TARGET_ARTIST ->
                        "artist/$targetId"
                      echo.music.iad1tya.widget.EchoMusicWidgetManager.TARGET_PLAYLIST_LOCAL ->
                        "local_playlist/$targetId"
                      echo.music.iad1tya.widget.EchoMusicWidgetManager.TARGET_PLAYLIST_ONLINE ->
                        "online_playlist/$targetId"
                      echo.music.iad1tya.widget.EchoMusicWidgetManager.TARGET_SPOTIFY_PLAYLIST -> {
                        val encTitle = android.net.Uri.encode(targetTitle.ifBlank { "Playlist" })
                        val encCover = android.net.Uri.encode(targetCover)
                        "spotify_playlist/$targetId?title=$encTitle&cover=$encCover"
                      }
                      echo.music.iad1tya.widget.EchoMusicWidgetManager.TARGET_LIKED ->
                        "auto_playlist/liked"
                      echo.music.iad1tya.widget.EchoMusicWidgetManager.TARGET_DOWNLOADED ->
                        "auto_playlist/downloaded"
                      echo.music.iad1tya.widget.EchoMusicWidgetManager.TARGET_TOP ->
                        "top_playlist/$targetId"
                      else -> null
                    }
                  if (route != null) {
                    if (playerBottomSheetState.isExpanded) {
                      playerBottomSheetState.collapseSoft()
                    }
                    navController.navigate(route) { launchSingleTop = true }
                  }
                }
              }
            }
          }
        }

        val keyboardController =
          androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        val dismissKeyboardAndFocus = {
          focusManager.clearFocus(force = true)
          keyboardController?.hide()
          val imm =
            getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
              as? android.view.inputmethod.InputMethodManager
          val token = currentFocus?.windowToken ?: window.decorView.windowToken
          imm?.hideSoftInputFromWindow(token, 0)
        }

        DisposableEffect(playerConnection, playerBottomSheetState) {
          playerConnection?.onPlayQueueExpandRequested = {
            dismissKeyboardAndFocus()
            if (!playerBottomSheetState.isExpanded) {
              playerBottomSheetState.expandSoft()
            }
          }
          onDispose {
            playerConnection?.onPlayQueueExpandRequested = null
          }
        }

        LaunchedEffect(playerBottomSheetState.isExpanded) {
          if (playerBottomSheetState.isExpanded) {
            dismissKeyboardAndFocus()
          }
        }

        val onShuffleClick: (() -> Unit)? =
          remember(playerConnection, playerBottomSheetState) {
            playerConnection?.let { connection ->
              {
                if (playerBottomSheetState.isExpanded) {
                  playerBottomSheetState.collapseSoft()
                }
                connection.player.shuffleModeEnabled = !connection.player.shuffleModeEnabled
              }
            }
          }
        val shuffleEnabled by
          playerConnection?.shuffleModeEnabled?.collectAsStateWithLifecycle()
            ?: remember { mutableStateOf(false) }

        val hasDockedPlayerAccessory =
          useFloatingNavBar && mediaMetadata != null && !showRail && shouldShowNavigationBar
        val displayCutoutInsets = WindowInsets.displayCutout

        val playerAwareWindowInsets =
          remember(
            bottomInset,
            isOfflineBarVisible,
            shouldShowNavigationBar,
            playerBottomSheetState.isDismissed,
            showRail,
            showTabletDock,
            hasDockedPlayerAccessory,
            useFloatingNavBar,
            displayCutoutInsets,
            windowLayout.tabletDockHeight,
            showBottomPlayerRoute,
            mediaMetadata != null,
          ) {
            var bottom =
              bottomInset +
                if (isOfflineBarVisible) echo.music.iad1tya.ui.component.ConnectivityStatusBarHeight
                else 0.dp
            if (showTabletDock && shouldShowNavigationBar) {
              bottom += windowLayout.tabletDockHeight + 18.dp
            } else {
              if (shouldShowNavigationBar && !showRail) {
                bottom += activeNavBarHeight
              }
              if (!playerBottomSheetState.isDismissed || hasDockedPlayerAccessory) {
                bottom +=
                  if (useFloatingNavBar) MiniPlayerHeight + MiniPlayerBottomSpacing
                  else DockedMiniPlayerHeight + DockedMiniPlayerNavGap
              }
            }
            windowsInsets
              .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
              .add(WindowInsets(top = AppBarHeight, bottom = bottom))
          }
        val topAppBarScrollBehavior =
          appBarScrollBehavior(
            canScroll = {
              !inSearchScreen &&
                (playerBottomSheetState.isCollapsed || playerBottomSheetState.isDismissed)
            },
          )

        LaunchedEffect(navBackStackEntry) {
          if (inSearchScreen) {
            val searchQuery =
              withContext(Dispatchers.IO) {
                val rawQuery = navBackStackEntry?.arguments?.getString("query")!!
                try {
                  URLDecoder.decode(rawQuery, "UTF-8")
                } catch (e: IllegalArgumentException) {
                  rawQuery
                }
              }
            onQueryChange(TextFieldValue(searchQuery, TextRange(searchQuery.length)))
          } else if (
            navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }
          ) {
            onQueryChange(TextFieldValue())
          }

          if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) {
            if (navigationItems.fastAny { it.route == previousTab }) {
              topAppBarScrollBehavior.state.resetHeightOffset()
            }
          }

          topAppBarScrollBehavior.state.resetHeightOffset()

          navController.currentBackStackEntry?.destination?.route?.let { setPreviousTab(it) }
        }

        LaunchedEffect(mediaMetadata) {
          if (mediaMetadata == null) {
            if (!playerBottomSheetState.isDismissed) {
              playerBottomSheetState.dismiss()
            }
          } else {
            // Restored with its player open, the activity starts to dismiss it while it has no song
            // yet. With the service already playing (started by the car) the song comes before that
            // animation is over, and the player stayed hidden for the whole session.
            if (playerBottomSheetState.isDismissedOrDismissing) {
              playerBottomSheetState.collapseSoft()
            }
          }
        }

        var shouldShowTopBar by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(navBackStackEntry, listenTogetherInTopBar) {
          val currentRoute = navBackStackEntry?.destination?.route
          val isListenTogetherScreen =
            currentRoute == Screens.ListenTogether.route ||
              currentRoute == "listen_together_from_topbar"
          shouldShowTopBar =
            currentRoute in topLevelScreens &&
              currentRoute != Screens.Home.route &&
              currentRoute != Screens.Library.route &&
              currentRoute != Screens.Podcast.route &&
              currentRoute != "settings" &&
              !(isListenTogetherScreen && listenTogetherInTopBar)
        }

        val coroutineScope = rememberCoroutineScope()
        var sharedSong: SongItem? by remember { mutableStateOf(null) }
        val snackbarHostState = remember { SnackbarHostState() }
        var showSettingDialoge by remember { mutableStateOf(false) }

        var showWelcomeDialog by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
          // Upstream Echo Music welcome/support dialog disabled for standalone Cadence Music build.
          showWelcomeDialog = false
        }

        // Track whether app was launched from a deep link, share sheet, voice search, or widget.
        val launchedFromExternalIntent = remember {
          val initial = pendingIntent ?: intent
          val action = initial?.action
          action == Intent.ACTION_VIEW ||
            action == Intent.ACTION_SEND ||
            action == android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH ||
            initial?.hasExtra("widget_action") == true
        }

        val currentAuthCookie by
          rememberPreference(echo.music.iad1tya.constants.InnerTubeCookieKey, "")
        val currentSpotifySpDc by
          rememberPreference(echo.music.iad1tya.constants.SpotifySpDcKey, "")
        val isYtCurrentlySignedIn =
          remember(currentAuthCookie) {
            "SAPISID" in com.music.innertube.utils.parseCookieString(currentAuthCookie)
          }
        val isSpotifyCurrentlyConnected =
          remember(currentSpotifySpDc) { currentSpotifySpDc.isNotBlank() }

        var initialAuthGateChecked by remember { mutableStateOf(false) }
        var wasAnyAccountConnected by remember { mutableStateOf(false) }

        val evaluateAndNavigateAuthGate: suspend (Boolean) -> Unit = { isColdStart ->
          val prefs = context.dataStore.data.first()
          val ytSignedIn =
            "SAPISID" in
              com.music.innertube.utils.parseCookieString(
                prefs[echo.music.iad1tya.constants.InnerTubeCookieKey].orEmpty(),
              )
          val spConnected =
            prefs[echo.music.iad1tya.constants.SpotifySpDcKey].orEmpty().isNotBlank()
          val hasSkipped =
            prefs[echo.music.iad1tya.constants.HasSkippedAuthGateKey] ?: false
          val lastPromptDismissedAtMs =
            prefs[echo.music.iad1tya.constants.SpotifyPromptLastDismissedAtMsKey] ?: 0L
          val lastBackgroundedAtMs =
            prefs[echo.music.iad1tya.constants.LastAppBackgroundedAtMsKey] ?: 0L
          val destination =
            echo.music.iad1tya.ui.screens.auth.resolveAuthGateDestination(
              isYtSignedIn = ytSignedIn,
              isSpotifyConnected = spConnected,
              hasSkippedAuthGate = hasSkipped,
              lastPromptDismissedAtMs = lastPromptDismissedAtMs,
              lastBackgroundedAtMs = lastBackgroundedAtMs,
              nowMs = System.currentTimeMillis(),
              launchedFromExternalIntent = launchedFromExternalIntent && isColdStart,
              isEffectivelyPlaying = isEffectivelyPlaying,
              isForcedUpdateActive = forcedUpdateManifest != null,
              isColdStart = isColdStart,
            )
          val activeRoute = navController.currentDestination?.route
          val onAuthRoute =
            activeRoute?.startsWith(echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_ROUTE) == true ||
              activeRoute == "login" ||
              activeRoute?.startsWith("settings/spotify_login") == true
          if (destination != echo.music.iad1tya.ui.screens.auth.AuthGateDestination.NONE && !onAuthRoute) {
            val mode =
              when (destination) {
                echo.music.iad1tya.ui.screens.auth.AuthGateDestination.DUAL_LOGIN_HUB ->
                  echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_MODE_DUAL
                echo.music.iad1tya.ui.screens.auth.AuthGateDestination.SPOTIFY_SPOTLIGHT ->
                  echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_MODE_SPOTIFY_SPOTLIGHT
                else -> echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_MODE_DUAL
              }
            navController.navigate(echo.music.iad1tya.ui.screens.auth.connectAccountsRoute(mode)) {
              if (isColdStart) {
                popUpTo(navController.graph.startDestinationId) { inclusive = true }
              }
              launchSingleTop = true
            }
          }
          if (isColdStart) {
            wasAnyAccountConnected = ytSignedIn || spConnected
            initialAuthGateChecked = true
          }
        }

        // Cold-start auth gate check (waits for DataStore snapshot to prevent Home/Login flash)
        LaunchedEffect(Unit) {
          evaluateAndNavigateAuthGate(true)
        }

        // Warm-resume check for the 6-hour Spotify Spotlight trigger (only after cold start completes)
        DisposableEffect(lifecycleOwnerForUpdates) {
          var skippedInitialStart = false
          val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_START) {
              if (!skippedInitialStart) {
                skippedInitialStart = true
              } else if (initialAuthGateChecked) {
                updateCheckScope.launch {
                  evaluateAndNavigateAuthGate(false)
                }
              }
            }
          }
          lifecycleOwnerForUpdates.lifecycle.addObserver(observer)
          onDispose { lifecycleOwnerForUpdates.lifecycle.removeObserver(observer) }
        }

        val spotifyNeedsReauth by
          rememberPreference(echo.music.iad1tya.constants.SpotifyNeedsReauthKey, false)

        // Just-in-time notification permission: ask once after the user actually starts playback
        // instead of colliding with ConnectAccountsScreen on launch #1.
        LaunchedEffect(isEffectivelyPlaying) {
          if (
            isEffectivelyPlaying &&
              Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
              ContextCompat.checkSelfPermission(
                this@MainActivity,
                Manifest.permission.POST_NOTIFICATIONS,
              ) != PackageManager.PERMISSION_GRANTED
          ) {
            val prefs = context.dataStore.data.first()
            if (prefs[echo.music.iad1tya.constants.HasPromptedNotificationsKey] != true) {
              context.dataStore.edit {
                it[echo.music.iad1tya.constants.HasPromptedNotificationsKey] = true
              }
              ActivityCompat.requestPermissions(
                this@MainActivity,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                1000,
              )
            }
          }
        }

        // Re-open Login Hub when a signed-in user manually logs out of their last remaining service.
        // Do NOT hijack the screen on a Spotify 401 expiry (spotifyNeedsReauth == true) — Home shows
        // a calm dismissible "Spotify session expired — Sign in again" banner instead.
        LaunchedEffect(
          initialAuthGateChecked,
          isYtCurrentlySignedIn,
          isSpotifyCurrentlyConnected,
          spotifyNeedsReauth,
          forcedUpdateManifest,
        ) {
          if (!initialAuthGateChecked) return@LaunchedEffect
          val nowAnyConnected = isYtCurrentlySignedIn || isSpotifyCurrentlyConnected
          if (
            wasAnyAccountConnected &&
              !nowAnyConnected &&
              !spotifyNeedsReauth &&
              forcedUpdateManifest == null
          ) {
            // Confirm directly against DataStore so Compose's initial default "" values
            // never falsely trigger ConnectAccountsScreen when accounts are signed in.
            val diskPrefs = context.dataStore.data.first()
            val diskYtSignedIn =
              "SAPISID" in
                com.music.innertube.utils.parseCookieString(
                  diskPrefs[echo.music.iad1tya.constants.InnerTubeCookieKey].orEmpty(),
                )
            val diskSpConnected =
              diskPrefs[echo.music.iad1tya.constants.SpotifySpDcKey].orEmpty().isNotBlank()
            if (diskYtSignedIn || diskSpConnected) {
              wasAnyAccountConnected = true
              return@LaunchedEffect
            }
            val activeRoute = navController.currentDestination?.route
            if (activeRoute?.startsWith(echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_ROUTE) != true) {
              navController.navigate(
                echo.music.iad1tya.ui.screens.auth.connectAccountsRoute(
                  echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_MODE_DUAL,
                ),
              ) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
              }
            }
          }
          wasAnyAccountConnected = nowAnyConnected
        }

        // One-time equal-weight opt-in prompt for anonymous crash reporting (default OFF).
        var showDiagnosticsConsentDialog by remember { mutableStateOf(false) }
        val activeNavRoute = navController.currentDestination?.route
        LaunchedEffect(initialAuthGateChecked, forcedUpdateManifest, activeNavRoute) {
          if (!initialAuthGateChecked || forcedUpdateManifest != null) return@LaunchedEffect
          if (activeNavRoute?.startsWith(echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_ROUTE) == true) {
            return@LaunchedEffect
          }
          val prefs = context.dataStore.data.first()
          if (prefs[echo.music.iad1tya.constants.DiagnosticsConsentPromptedKey] != true) {
            showDiagnosticsConsentDialog = true
          }
        }
        if (showDiagnosticsConsentDialog) {
          echo.music.iad1tya.ui.component.DiagnosticsConsentDialog(
            onDecline = {
              showDiagnosticsConsentDialog = false
              coroutineScope.launch {
                context.dataStore.edit {
                  it[echo.music.iad1tya.constants.DiagnosticsConsentPromptedKey] = true
                  it[echo.music.iad1tya.constants.ShareAnonymousReportsKey] = false
                }
              }
            },
            onEnable = {
              showDiagnosticsConsentDialog = false
              coroutineScope.launch {
                context.dataStore.edit {
                  it[echo.music.iad1tya.constants.DiagnosticsConsentPromptedKey] = true
                  it[echo.music.iad1tya.constants.ShareAnonymousReportsKey] = true
                }
              }
            },
          )
        }

        LaunchedEffect(Unit) {
          val activeIntent = pendingIntent ?: intent
          if (activeIntent != null) {
            handleWidgetAction(activeIntent)
          }
          if (pendingIntent != null) {
            handleDeepLinkIntent(pendingIntent!!, navController)
            handleAssistantSearchIntent(pendingIntent!!, navController)
            pendingIntent = null
          } else if (
            intent != null &&
              (intent.action == Intent.ACTION_VIEW || intent.action == Intent.ACTION_SEND)
          ) {
            handleDeepLinkIntent(intent, navController)
          } else if (
            intent != null &&
              intent.action == android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH
          ) {
            handleAssistantSearchIntent(intent, navController)
          }
        }

        DisposableEffect(Unit) {
          val listener =
            Consumer<Intent> { newIntent ->
              handleWidgetAction(newIntent)
              if (
                newIntent.action == Intent.ACTION_VIEW || newIntent.action == Intent.ACTION_SEND
              ) {
                handleDeepLinkIntent(newIntent, navController)
              } else if (
                newIntent.action == android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH
              ) {
                handleAssistantSearchIntent(newIntent, navController)
              }
            }

          addOnNewIntentListener(listener)
          onDispose { removeOnNewIntentListener(listener) }
        }

        val activeRoute = navBackStackEntry?.destination?.route
        val activeAppName =
          remember(context, activeRoute) {
            echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)
          }
        val currentTitle =
          when (activeRoute) {
            Screens.Home.route -> activeAppName
            Screens.Search.route -> stringResource(R.string.search)
            Screens.Library.route -> stringResource(R.string.filter_library)
            Screens.ListenTogether.route -> stringResource(R.string.together)
            Screens.Podcast.route -> "Podcasts"
            else -> ""
          }

        val pauseListenHistory by rememberPreference(PauseListenHistoryKey, defaultValue = false)
        val eventCount by database.eventCount().collectAsStateWithLifecycle(initialValue = 0)
        val showHistoryButton =
          remember(pauseListenHistory, eventCount) { !(pauseListenHistory && eventCount == 0) }

        val baseBg =
          when {
            isNothingTheme -> nothingTokens.canvas
            pureBlack -> Color.Black
            else -> MaterialTheme.colorScheme.background
          }

        // Single batched DataStore flow replacing 13 separate LiquidGlass collectors.
        val glassEffectConfig by
          remember(isNothingTheme) {
            dataStore.data
              .map { prefs ->
                if (isNothingTheme) {
                  GlassEffectConfig(
                    globalEnabled = false,
                    playerEnabled = false,
                    miniPlayerEnabled = false,
                    navBarEnabled = false,
                  )
                } else {
                  val tintInt = prefs[LiquidGlassSurfaceTintColorKey] ?: 0
                  val textInt = prefs[LiquidGlassTextColorKey] ?: 0
                  GlassEffectConfig(
                    globalEnabled = prefs[LiquidGlassGlobalEnabledKey] ?: false,
                    vibrancy = prefs[LiquidGlassVibrancyKey] ?: 1f,
                    blurRadius = prefs[LiquidGlassBlurRadiusKey] ?: 8f,
                    lensHeight = prefs[LiquidGlassLensHeightKey] ?: 0.5f,
                    lensAmount = prefs[LiquidGlassLensAmountKey] ?: 0.5f,
                    chromaticAberration = prefs[LiquidGlassChromaticAberrationKey] ?: true,
                    depthEffect = prefs[LiquidGlassDepthEffectKey] ?: true,
                    surfaceTintColor = if (tintInt == 0) Color.Unspecified else Color(tintInt),
                    surfaceOpacity = prefs[LiquidGlassSurfaceOpacityKey] ?: 0.4f,
                    textColor = if (textInt == 0) Color.Unspecified else Color(textInt),
                    playerEnabled = prefs[LiquidGlassPlayerEnabledKey] ?: false,
                    miniPlayerEnabled = prefs[LiquidGlassMiniPlayerEnabledKey] ?: false,
                    navBarEnabled = prefs[LiquidGlassNavBarEnabledKey] ?: false,
                  )
                }
              }
              .distinctUntilChanged()
          }
            .collectAsStateWithLifecycle(
              initialValue =
                GlassEffectConfig(
                  globalEnabled = false,
                  playerEnabled = false,
                  miniPlayerEnabled = false,
                  navBarEnabled = false,
                ),
            )

        val appBackdrop = rememberLayerBackdrop {
          drawRect(baseBg)
          drawContent()
        }

        val ringtoneViewModel: RingtoneViewModel = viewModel()
        val ringtoneUiState by ringtoneViewModel.uiState.collectAsStateWithLifecycle()

        val customHapticFeedback =
          remember(hapticHelper) {
            object : androidx.compose.ui.hapticfeedback.HapticFeedback {
              override fun performHapticFeedback(
                hapticFeedbackType: androidx.compose.ui.hapticfeedback.HapticFeedbackType,
              ) {
                when (hapticFeedbackType) {
                  androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress ->
                    hapticHelper.performHaptic(HapticType.LONG_PRESS)
                  androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove ->
                    hapticHelper.performHaptic(HapticType.SLIDER_TICK)
                  else -> hapticHelper.performHaptic(HapticType.CLICK)
                }
              }
            }
          }

        val expandPlayer =
          remember(playerBottomSheetState) { { playerBottomSheetState.expandSoft() } }
        // Default OFF for open-source security: LAN HTTP server must never auto-open on untrusted Wi-Fi.
        val (lanSyncEnabled) =
          rememberPreference(echo.music.iad1tya.constants.LanSyncEnabledKey, defaultValue = false)
        val lanSyncManager =
          remember(context) { echo.music.iad1tya.lansync.LanSyncManager.getInstance(context) }
        LaunchedEffect(playerConnection) {
          lanSyncManager.attachPlayerConnection(playerConnection)
        }
        LaunchedEffect(lanSyncEnabled) {
          if (lanSyncEnabled) {
            kotlinx.coroutines.delay(6_000L)
            lanSyncManager.start()
          } else {
            lanSyncManager.stop()
          }
        }

        val accountDrawerState = remember { echo.music.iad1tya.ui.screens.home.AccountDrawerState() }
        var activeShareTarget by remember {
          mutableStateOf<echo.music.iad1tya.ui.component.CadenceShareTarget?>(null)
        }

        // Hoist sheet visibility & unified MotionBudget ABOVE both NavHost and BottomSheet
        // so background tabs, Home equalizers, Podcast autoplay, and Player receivers all share
        // one reactive source of truth (zero repeated StateFlow collectors or false defaults).
        val hoistedSheetActive by remember(playerBottomSheetState) {
          derivedStateOf {
            playerBottomSheetState.progress > 0.005f ||
              playerBottomSheetState.isDragging ||
              playerBottomSheetState.isExpanded
          }
        }
        val hoistedSheetSettled by remember(playerBottomSheetState) {
          derivedStateOf { playerBottomSheetState.isSettled }
        }
        val rootPerfState by
          echo.music.iad1tya.utils.DevicePerformanceGovernor.state.collectAsStateWithLifecycle()
        val rootReducedMotion = echo.music.iad1tya.ui.theme.LocalReducedMotion.current
        val rootLifecycleStarted = echo.music.iad1tya.ui.theme.rememberLifecycleStarted()
        val rootMotionBudget =
          remember(
            rootPerfState,
            rootReducedMotion,
            rootLifecycleStarted,
            hoistedSheetActive,
            hoistedSheetSettled,
          ) {
            echo.music.iad1tya.ui.theme.MotionBudget(
              allowAnimatedGlow = rootPerfState.allowAnimatedGlow,
              allowShimmer = rootPerfState.allowShimmerAnimation,
              allowLiveBlur = rootPerfState.allowLiveBlur && rootLifecycleStarted && !rootReducedMotion,
              allowCanvas = rootPerfState.allowCanvas && rootLifecycleStarted,
              allowParticles = rootPerfState.allowParticles,
              allowSharedElements = rootPerfState.allowSharedElements,
              isReducedMotion = rootReducedMotion,
              isLifecycleStarted = rootLifecycleStarted,
              isPlayerSheetOpen = hoistedSheetActive,
              isPlayerSheetSettled = hoistedSheetSettled,
            )
          }

        val miniPlayerNeedsLiquidGlass by
          remember(isNothingTheme) {
            dataStore.data
              .map { prefs ->
                !isNothingTheme &&
                  prefs[echo.music.iad1tya.constants.MiniPlayerBackgroundStyleKey] ==
                    echo.music.iad1tya.constants.PlayerBackgroundStyle.LIQUID_GLASS.name
              }
              .distinctUntilChanged()
          }.collectAsStateWithLifecycle(initialValue = false)

        val openQueue = remember { { expandQueueRequested = true } }
        val openShareSheet = remember {
          { target: echo.music.iad1tya.ui.component.CadenceShareTarget ->
            activeShareTarget = target
          }
        }

        CompositionLocalProvider(
          echo.music.iad1tya.ui.theme.LocalIsPlayerSheetActive provides hoistedSheetActive,
          echo.music.iad1tya.ui.theme.LocalIsPlayerSheetSettled provides hoistedSheetSettled,
          echo.music.iad1tya.ui.theme.LocalMotionBudget provides rootMotionBudget,
          LocalHapticFeedback provides customHapticFeedback,
          echo.music.iad1tya.ui.component.LocalSnackbarHostState provides snackbarHostState,
          echo.music.iad1tya.ui.component.LocalOpenQueue provides openQueue,
          LocalGlassEffectConfig provides glassEffectConfig,
          LocalAppBackdrop provides appBackdrop,
          LocalRingtoneViewModel provides ringtoneViewModel,
          LocalDatabase provides database,
          LocalContentColor provides
            when {
              isNothingTheme -> nothingTokens.textPrimary
              pureBlack -> Color.White
              else -> contentColorFor(MaterialTheme.colorScheme.surface)
            },
          LocalPlayerConnection provides playerConnection,
          LocalPlayerAwareWindowInsets provides playerAwareWindowInsets,
          echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout provides windowLayout,
          echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp provides contentPaneWidth,
          LocalDownloadUtil provides downloadUtil,
          LocalDownloadCoordinator provides downloadCoordinator,
          echo.music.iad1tya.utils.LocalOfflineState provides offlineUiState,
          LocalSyncUtils provides syncUtils,
          LocalListenTogetherManager provides listenTogetherManager,
          LocalIsInPipMode provides isInPipMode,
          LocalExpandPlayer provides expandPlayer,
          LocalToggleRightNowPlayingPanel provides {
            if (windowLayout.supportsRightPanel) {
              isRightPanelOpen = !isRightPanelOpen
              if (isRightPanelOpen && playerBottomSheetState.isExpanded) {
                playerBottomSheetState.collapseSoft()
              }
            }
          },
          LocalHomeViewModel provides homeViewModel,
          echo.music.iad1tya.ui.screens.home.LocalAccountDrawer provides accountDrawerState,
          echo.music.iad1tya.ui.component.LocalShareSheet provides openShareSheet,
        ) {
          Scaffold(
            topBar = {
              AnimatedVisibility(
                visible = shouldShowTopBar,
                enter = fadeIn(animationSpec = tween(durationMillis = 300)),
                exit = fadeOut(animationSpec = tween(durationMillis = 200)),
              ) {
                Row {
                  TopAppBar(
                    title = {
                      if (isNothingTheme) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement =
                            androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                        ) {
                          Box(
                            modifier = Modifier.size(7.dp).clip(CircleShape).background(NothingRed),
                          )
                          Text(
                            text = currentTitle.uppercase(),
                            style = NothingTextStyles.screenTitle,
                            color = nothingTokens.textPrimary,
                          )
                        }
                      } else {
                        Text(
                          text = currentTitle,
                          style =
                            MaterialTheme.typography.titleLarge.copy(
                              fontWeight = FontWeight.Bold,
                              fontSize = 24.sp,
                              letterSpacing = (-0.3).sp,
                            ),
                          color = Color.White,
                        )
                      }
                    },
                    actions = {
                      if (navBackStackEntry?.destination?.route != Screens.Podcast.route) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(end = 6.dp),
                      ) {
                        val actionBg =
                          if (isNothingTheme) nothingTokens.surface1
                          else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
                        val actionBorder =
                          if (isNothingTheme) nothingTokens.border
                          else Color.White.copy(alpha = 0.10f)

                        if (showHistoryButton) {
                          Box(
                            modifier =
                              Modifier.size(36.dp)
                                .clip(CircleShape)
                                .background(actionBg)
                                .border(0.75.dp, actionBorder, CircleShape)
                                .clickable {
                                  navController.navigate("history") { launchSingleTop = true }
                                },
                            contentAlignment = Alignment.Center,
                          ) {
                            Icon(
                              painter = painterResource(R.drawable.music_history),
                              contentDescription = stringResource(R.string.history),
                              modifier = Modifier.size(19.dp),
                              tint = MaterialTheme.colorScheme.onSurface,
                            )
                          }
                        }

                        Box(
                          modifier =
                            Modifier.size(36.dp)
                              .clip(CircleShape)
                              .background(actionBg)
                              .border(0.75.dp, actionBorder, CircleShape)
                              .clickable {
                                navController.navigate("stats") { launchSingleTop = true }
                              },
                          contentAlignment = Alignment.Center,
                        ) {
                          Icon(
                            painter = painterResource(R.drawable.stats),
                            contentDescription = stringResource(R.string.stats),
                            modifier = Modifier.size(19.dp),
                            tint = MaterialTheme.colorScheme.onSurface,
                          )
                        }

                        Box(
                          modifier =
                            Modifier.size(36.dp)
                              .clip(CircleShape)
                              .background(actionBg)
                              .border(0.75.dp, actionBorder, CircleShape)
                              .clickable { showSettingDialoge = true },
                          contentAlignment = Alignment.Center,
                        ) {
                          if (accountImageUrl != null) {
                            AsyncImage(
                              model = accountImageUrl,
                              contentDescription = stringResource(R.string.account),
                              modifier = Modifier.size(34.dp).clip(CircleShape),
                            )
                          } else {
                            Icon(
                              painter = painterResource(R.drawable.settings),
                              contentDescription = stringResource(R.string.account),
                              modifier = Modifier.size(19.dp),
                              tint = MaterialTheme.colorScheme.onSurface,
                            )
                          }
                        }
                      }
                      }
                    },
                    scrollBehavior = topAppBarScrollBehavior,
                    colors =
                      TopAppBarDefaults.topAppBarColors(
                        containerColor =
                          if (isNothingTheme) nothingTokens.canvas
                          else MaterialTheme.colorScheme.background,
                        scrolledContainerColor =
                          if (isNothingTheme) nothingTokens.canvas
                          else MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                      ),
                    windowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top),
                    modifier =
                      Modifier.windowInsetsPadding(
                        if (showRail) {
                          WindowInsets(left = leftShellWidth)
                            .add(cutoutInsets.only(WindowInsetsSides.Start))
                        } else {
                          cutoutInsets.only(WindowInsetsSides.Start + WindowInsetsSides.End)
                        },
                      ),
                  )
                }
              }
            },
            bottomBar = {
              val lastSearchTapMs = remember { androidx.compose.runtime.mutableLongStateOf(0L) }
              val onNavItemClick: (Screens, Boolean) -> Unit =
                remember(
                  navController,
                  coroutineScope,
                  topAppBarScrollBehavior,
                  playerBottomSheetState,
                ) {
                  { screen: Screens, isSelected: Boolean ->
                    if (playerBottomSheetState.isExpanded) {
                      playerBottomSheetState.collapseSoft()
                    }

                    val now = android.os.SystemClock.elapsedRealtime()
                    val isSearchScreen = screen == Screens.Search
                    if (isSelected && navController.currentDestination?.route == screen.route) {
                      if (isSearchScreen) {
                        val isDoubleTap = now - lastSearchTapMs.longValue <= 380L
                        lastSearchTapMs.longValue = now
                        val key = if (isDoubleTap) "openSearchInput" else "searchRetap"
                        navController.currentBackStackEntry
                          ?.savedStateHandle
                          ?.set(key, System.nanoTime())
                      } else {
                        navController.currentBackStackEntry
                          ?.savedStateHandle
                          ?.set("scrollToTop", true)
                      }
                      coroutineScope.launch { topAppBarScrollBehavior.state.resetHeightOffset() }
                    } else {
                      if (isSearchScreen) {
                        lastSearchTapMs.longValue = now
                      }
                      val popped = navController.popBackStack(screen.route, inclusive = false)
                      if (!popped) {
                        navController.navigate(screen.route) {
                          popUpTo(navController.graph.startDestinationId) { saveState = true }
                          launchSingleTop = true
                          restoreState = true
                        }
                      }
                    }
                  }
                }

              if (
                !showTabletDock &&
                  currentRoute != "update" &&
                  currentRoute != "login" &&
                  currentRoute?.startsWith(echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_ROUTE) != true &&
                  currentRoute != "listen_together/chat" &&
                  currentRoute != "ambient_mode" &&
                  currentRoute != "music_flow" &&
                  currentRoute != "podcast_video" &&
                  currentRoute != "uptime" &&
                  currentRoute != "wrapped" &&
                  currentRoute?.startsWith("settings/spotify_login") != true &&
                  currentRoute?.startsWith("settings/navidrome_login") != true &&
                  currentRoute?.startsWith("settings/jellyfin_login") != true
              ) {
                Box {
                  // Spotify-style zero-blur bottom protective fade behind mini-player & nav dock
                  if (shouldShowNavigationBar) {
                    val fadeBg =
                      if (isNothingTheme) nothingTokens.canvas
                      else if (pureBlack) Color.Black
                      else MaterialTheme.colorScheme.background
                    val scrimHeight =
                      if (useFloatingNavBar) {
                        NavigationBarHeight + FloatingToolbarBottomPadding + bottomInset + 64.dp
                      } else {
                        DockedNavigationBarHeight +
                          DockedMiniPlayerHeight +
                          DockedMiniPlayerNavGap +
                          offlineBarHeight +
                          bottomInset +
                          36.dp
                      }
                    val scrimBrush =
                      if (useFloatingNavBar) {
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                          0.00f to Color.Transparent,
                          0.35f to fadeBg.copy(alpha = 0.34f),
                          0.68f to fadeBg.copy(alpha = 0.76f),
                          1.00f to fadeBg.copy(alpha = 0.94f),
                        )
                      } else {
                        // Balanced Spotify-style bottom fade: cards fade smoothly behind the dock
                        // without white text competing with Home / Search / Podcast / Library icons.
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                          0.00f to Color.Transparent,
                          0.26f to fadeBg.copy(alpha = 0.28f),
                          0.52f to fadeBg.copy(alpha = 0.72f),
                          0.74f to fadeBg.copy(alpha = 0.92f),
                          1.00f to fadeBg.copy(alpha = 0.97f),
                        )
                      }
                    Box(
                      modifier =
                        Modifier.fillMaxWidth()
                          .height(scrimHeight)
                          .align(Alignment.BottomCenter)
                          .graphicsLayer {
                            val progress = playerBottomSheetState.progress.coerceIn(0f, 1f)
                            alpha = (1f - progress * 2.5f).coerceIn(0f, 1f)
                          }
                          .background(scrimBrush),
                    )
                  }

                  BottomSheetPlayer(
                    state = playerBottomSheetState,
                    navController = navController,
                    pureBlack = pureBlack,
                    expandQueueRequested = expandQueueRequested,
                    onQueueExpanded = { expandQueueRequested = false },
                    showPlayerMenuRequested = showPlayerMenuRequested,
                    onPlayerMenuShown = { showPlayerMenuRequested = false },
                    showLyricsRequested = showLyricsRequested,
                    onLyricsShown = { showLyricsRequested = false },
                    isInlineWithNav = isDefaultNavCollapsed,
                  )

                  if (useFloatingNavBar) {
                    Column(
                      modifier =
                        Modifier.align(Alignment.BottomCenter)
                          .padding(horizontal = 16.dp)
                          .padding(bottom = bottomInset + 8.dp)
                          .graphicsLayer {
                            val hiddenOffset = size.height + (bottomInset + 8.dp).toPx()
                            val navBarHeightPx = navigationBarHeight.toPx()
                            translationY =
                              if (navBarHeightPx == 0f) {
                                hiddenOffset
                              } else {
                                val progress = playerBottomSheetState.progress.coerceIn(0f, 1f)
                                val slideOffset = hiddenOffset * progress
                                val hideOffset =
                                  hiddenOffset * (1 - navBarHeightPx / NavigationBarHeight.toPx())
                                slideOffset + hideOffset
                              }
                          },
                      horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                      echo.music.iad1tya.ui.component.ConnectivityStatusBar(
                        onClick = { navController.navigate("offline_backup") },
                        modifier =
                          Modifier.padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                      )
                      AppFloatingNavBar(
                        navigationItems = navigationItems,
                        currentRoute = currentRoute,
                        onItemClick = onNavItemClick,
                        scrollConnection = floatingNavBarScrollConnection,
                        pureBlack = pureBlack,
                        showPlayerAccessory = hasDockedPlayerAccessory,
                        onAccessoryClick = { playerBottomSheetState.expandSoft() },
                        onMusicRecognitionClick = null,
                        musicRecognitionContentDescription = "",
                        onSearchLongClick = onRailSearchLongClick,
                      )
                    }
                  } else {
                    Column(
                      modifier =
                        Modifier.fillMaxWidth()
                          .align(Alignment.BottomCenter)
                          .graphicsLayer {
                            val totalH =
                              (DockedNavigationBarHeight + offlineBarHeight + bottomInset).toPx()
                            val navBarHeightPx = navigationBarHeight.toPx()
                            translationY =
                              if (navBarHeightPx == 0f) {
                                totalH
                              } else {
                                val progress = playerBottomSheetState.progress.coerceIn(0f, 1f)
                                val slideOffset = totalH * progress
                                val hideOffset =
                                  totalH * (1f - navBarHeightPx / DockedNavigationBarHeight.toPx())
                                slideOffset + hideOffset
                              }
                          },
                    ) {
                      AppNavigationBar(
                        navigationItems = navigationItems,
                        currentRoute = currentRoute,
                        onItemClick = onNavItemClick,
                        pureBlack = pureBlack,
                        glassEnabled = true,
                        onSearchLongClick = onRailSearchLongClick,
                        modifier = Modifier.fillMaxWidth(),
                      )
                      val offlineStripBg =
                        when (offlineUiState.connectivity) {
                          echo.music.iad1tya.utils.ConnectivityState.OFFLINE ->
                            MaterialTheme.colorScheme.background
                          echo.music.iad1tya.utils.ConnectivityState.SLOW_CONNECTION ->
                            MaterialTheme.colorScheme.surfaceContainer
                          echo.music.iad1tya.utils.ConnectivityState.ONLINE -> Color.Transparent
                        }
                      echo.music.iad1tya.ui.component.ConnectivityStatusBar(
                        onClick = { navController.navigate("offline_backup") },
                      )
                      if (bottomInset > 0.dp) {
                        androidx.compose.foundation.layout.Spacer(
                          modifier =
                            Modifier.fillMaxWidth()
                              .height(bottomInset)
                              .background(offlineStripBg),
                        )
                      }
                    }
                  }
                }
              } else {
                if (showBottomPlayerRoute) {
                  BottomSheetPlayer(
                    state = playerBottomSheetState,
                    navController = navController,
                    pureBlack = pureBlack,
                    expandQueueRequested = expandQueueRequested,
                    onQueueExpanded = { expandQueueRequested = false },
                    showPlayerMenuRequested = showPlayerMenuRequested,
                    onPlayerMenuShown = { showPlayerMenuRequested = false },
                    showLyricsRequested = showLyricsRequested,
                    onLyricsShown = { showLyricsRequested = false },
                    isInlineWithNav = isDefaultNavCollapsed,
                  )
                }

                if (showBottomPlayerRoute && (isTabletOfflinePillVisible || (shouldShowNavigationBar && showTabletDock))) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(
                          end = if (showRightPanel) windowLayout.rightPanelWidth + 8.dp else 0.dp,
                          bottom = bottomInset + 10.dp,
                        )
                        .graphicsLayer {
                          val p = playerBottomSheetState.progress.coerceIn(0f, 1f)
                          alpha = (1f - p * 3f).coerceIn(0f, 1f)
                        },
                  ) {
                    if (isTabletOfflinePillVisible) {
                      echo.music.iad1tya.ui.component.ConnectivityStatusBar(
                        onClick = { navController.navigate("offline_backup") },
                        modifier =
                          Modifier.widthIn(max = 360.dp)
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                      )
                    }
                    if (shouldShowNavigationBar && playerBottomSheetState.isCollapsed) {
                      echo.music.iad1tya.ui.adaptive.TabletFloatingBottomDock(
                        navigationItems = navigationItems,
                        currentRoute = currentRoute,
                        onNavItemClick = onNavItemClick,
                        onMiniPlayerClick = { playerBottomSheetState.expandSoft() },
                        onDevicesClick = { showAudioDeviceBottomSheet = true },
                        showMiniPlayerPill = !showRightPanel,
                        dockHeight = windowLayout.tabletDockHeight,
                        pureBlack = pureBlack,
                      )
                    }
                  }
                }

                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .align(Alignment.BottomCenter)
                      .height(bottomInsetDp)
                      .graphicsLayer {
                        val progress = playerBottomSheetState.progress
                        alpha =
                          if (
                            progress > 0f ||
                              useFloatingNavBar ||
                              !shouldShowNavigationBar ||
                              (useNewMiniPlayerDesign && !shouldShowNavigationBar)
                          )
                            0f
                          else 1f
                      }
                      .background(baseBg),
                )
              }
            },
            modifier =
              Modifier.fillMaxSize()
                .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection)
                .then(
                  if (!showRail && shouldShowNavigationBar) {
                    Modifier.nestedScroll(floatingNavBarScrollConnection)
                  } else {
                    Modifier
                  },
                ),
          ) {
            Row(Modifier.fillMaxSize()) {
              val onRailItemClick: (Screens, Boolean) -> Unit =
                remember(
                  navController,
                  coroutineScope,
                  topAppBarScrollBehavior,
                  playerBottomSheetState,
                ) {
                  { screen: Screens, isSelected: Boolean ->
                    if (playerBottomSheetState.isExpanded) {
                      playerBottomSheetState.collapseSoft()
                    }

                    if (isSelected && navController.currentDestination?.route == screen.route) {
                      navController.currentBackStackEntry
                        ?.savedStateHandle
                        ?.set("scrollToTop", true)
                      coroutineScope.launch { topAppBarScrollBehavior.state.resetHeightOffset() }
                    } else {
                      val popped = navController.popBackStack(screen.route, inclusive = false)
                      if (!popped) {
                        navController.navigate(screen.route) {
                          popUpTo(navController.graph.startDestinationId) { saveState = true }
                          launchSingleTop = true
                          restoreState = true
                        }
                      }
                    }
                  }
                }

              // No left NavigationRail / Sidebar on Spotify Tablet layout!
              Box(
                Modifier.weight(1f).graphicsLayer {
                  val p = playerBottomSheetState.progress.coerceIn(0f, 1f)
                  // Pure alpha dim only during sheet transition (no full-screen NavHost scale resampling)
                  alpha = if (p > 0.005f) 1f - 0.14f * p else 1f
                },
              ) {
                NavHost(
                  navController = navController,
                  startDestination =
                    when (tabOpenedFromShortcut ?: defaultOpenTab) {
                      NavigationTab.HOME -> Screens.Home
                      NavigationTab.SEARCH -> Screens.Search
                      NavigationTab.LIBRARY -> Screens.Library
                      else -> Screens.Home
                    }.route,
                  enterTransition = {
                    val targetIsTab = navigationItems.any { it.route == targetState.destination.route }
                    val sourceIsTab = navigationItems.any { it.route == initialState.destination.route }
                    if (targetIsTab && sourceIsTab) {
                      echo.music.iad1tya.ui.theme.CadenceMotion.tabEnter()
                    } else {
                      echo.music.iad1tya.ui.theme.CadenceMotion.pushEnter()
                    }
                  },
                  exitTransition = {
                    val targetIsTab = navigationItems.any { it.route == targetState.destination.route }
                    val sourceIsTab = navigationItems.any { it.route == initialState.destination.route }
                    if (targetIsTab && sourceIsTab) {
                      echo.music.iad1tya.ui.theme.CadenceMotion.tabExit()
                    } else {
                      echo.music.iad1tya.ui.theme.CadenceMotion.pushExit()
                    }
                  },
                  popEnterTransition = {
                    val targetIsTab = navigationItems.any { it.route == targetState.destination.route }
                    val sourceIsTab = navigationItems.any { it.route == initialState.destination.route }
                    if (targetIsTab && sourceIsTab) {
                      echo.music.iad1tya.ui.theme.CadenceMotion.tabEnter()
                    } else {
                      echo.music.iad1tya.ui.theme.CadenceMotion.popEnter()
                    }
                  },
                  popExitTransition = {
                    val targetIsTab = navigationItems.any { it.route == targetState.destination.route }
                    val sourceIsTab = navigationItems.any { it.route == initialState.destination.route }
                    if (targetIsTab && sourceIsTab) {
                      echo.music.iad1tya.ui.theme.CadenceMotion.tabExit()
                    } else {
                      echo.music.iad1tya.ui.theme.CadenceMotion.popExit()
                    }
                  },
                  modifier =
                    Modifier.then(
                        if (
                          rootMotionBudget.allowLiveBlur &&
                            (glassEffectConfig.isEnabledFor(
                              echo.music.iad1tya.ui.component.GlassComponent.NAV_BAR,
                            ) ||
                              glassEffectConfig.isEnabledFor(
                                echo.music.iad1tya.ui.component.GlassComponent.MINI_PLAYER,
                              ) ||
                              glassEffectConfig.isEnabledFor(
                                echo.music.iad1tya.ui.component.GlassComponent.PLAYER,
                              ) ||
                              miniPlayerNeedsLiquidGlass)
                        ) {
                          Modifier.layerBackdrop(appBackdrop)
                        } else {
                          Modifier
                        },
                      )
                      .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
                ) {
                  navigationBuilder(
                    navController = navController,
                    scrollBehavior = topAppBarScrollBehavior,
                    activity = this@MainActivity,
                    snackbarHostState = snackbarHostState,
                  )
                }
              }
              if (showRightPanel) {
                echo.music.iad1tya.ui.adaptive.NowPlayingSidePanel(
                  panelWidth = windowLayout.rightPanelWidth,
                  onExpandToFullPlayer = {
                    isRightPanelOpen = false
                    playerBottomSheetState.expandSoft()
                  },
                  onCollapseToMini = { isRightPanelOpen = false },
                  onOpenQueue = {
                    expandQueueRequested = true
                    playerBottomSheetState.expandSoft()
                  },
                  onOpenLyrics = {
                    showLyricsRequested = true
                    playerBottomSheetState.expandSoft()
                  },
                  onDevicesClick = { showAudioDeviceBottomSheet = true },
                  onMoreClick = {
                    showPlayerMenuRequested = true
                    playerBottomSheetState.expandSoft()
                  },
                  pureBlack = pureBlack,
                  bottomInset = bottomInset,
                )
              }
            }
          }

          val rootSnackBottomPad =
            if (playerBottomSheetState.isExpanded) bottomInset + 8.dp
            else playerAwareWindowInsets.asPaddingValues().calculateBottomPadding()
          val rootImeBottomPad = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
          SnackbarHost(
            hostState = snackbarHostState,
            modifier =
              Modifier.align(Alignment.BottomCenter)
                .padding(
                  start = 12.dp,
                  end = 12.dp,
                  bottom = maxOf(rootSnackBottomPad, rootImeBottomPad) + 8.dp,
                ),
          ) { data ->
            echo.music.iad1tya.echomusic.component.CadenceSnackbarPill(data = data)
          }

          echo.music.iad1tya.echomusic.component.PostUpdateBannerPill(
            visible = showPostUpdateBanner && !showUpdateReadyBanner && forcedUpdateManifest == null,
            versionName = BuildConfig.VERSION_NAME,
            onTap = {
              showPostUpdateBanner = false
              showPostUpdateHighlightsSheet = true
            },
            onDismiss = { showPostUpdateBanner = false },
            modifier = Modifier.align(Alignment.TopCenter),
          )

          echo.music.iad1tya.echomusic.component.UpdateReadyBannerPill(
            visible = showUpdateReadyBanner && !showUpdateDialog && forcedUpdateManifest == null && pendingReadyManifest != null,
            versionName = pendingReadyManifest?.latestVersionName.orEmpty(),
            onInstall = {
              showUpdateReadyBanner = false
              val file = readyUpdateFile
              if (file != null && file.exists() && echo.music.iad1tya.echomusic.updater.canInstallUpdates(context)) {
                echo.music.iad1tya.echomusic.updater.launchApkInstaller(context, file)
              } else {
                forcedUpdateManifest = pendingReadyManifest
              }
            },
            onDismiss = { showUpdateReadyBanner = false },
            modifier = Modifier.align(Alignment.TopCenter),
          )

          if (showPostUpdateHighlightsSheet) {
            echo.music.iad1tya.echomusic.component.UpdateHighlightsSheet(
              versionName = BuildConfig.VERSION_NAME,
              bullets = postUpdateBullets,
              onFullChangelog = {
                context.safeOpenExternalBrowser(echo.music.iad1tya.echomusic.updater.CadenceLinks.CHANGELOG)
              },
              onDismiss = { showPostUpdateHighlightsSheet = false },
            )
          }

          BottomSheetMenu(
            state = LocalMenuState.current,
          )

          BottomSheetPage(
            state = LocalBottomSheetPageState.current,
          )

          val drawerSavedAccountsJson by
            rememberPreference(echo.music.iad1tya.constants.SavedAccountsKey, "[]")
          val drawerActiveCookie by
            rememberPreference(echo.music.iad1tya.constants.InnerTubeCookieKey, "")
          val drawerActiveEmail by
            rememberPreference(echo.music.iad1tya.constants.AccountEmailKey, "")
          val drawerActiveDataSyncId by
            rememberPreference(echo.music.iad1tya.constants.DataSyncIdKey, "")
          val drawerSavedAccounts =
            remember(drawerSavedAccountsJson) {
              try {
                kotlinx.serialization.json.Json
                  .decodeFromString<List<echo.music.iad1tya.models.AccountData>>(
                    drawerSavedAccountsJson,
                  )
                  .distinctBy { it.stableKey() }
              } catch (_: Exception) {
                emptyList()
              }
            }
          val drawerCoroutineScope = rememberCoroutineScope()
          val drawerContext = LocalContext.current

          val drawerSpotifySpDc by
            echo.music.iad1tya.utils.rememberPreference(
              echo.music.iad1tya.constants.SpotifySpDcKey,
              "",
            )
          val drawerActiveAccountName by
            rememberPreference(echo.music.iad1tya.constants.AccountNameKey, "")
          val drawerSpotifyAccountName by
            rememberPreference(echo.music.iad1tya.constants.SpotifyAccountNameKey, "")
          val drawerSpotifyAccountAvatarUrl by
            rememberPreference(echo.music.iad1tya.constants.SpotifyAccountAvatarUrlKey, "")
          var showLauncherSheet by remember { mutableStateOf(false) }
          if (showLauncherSheet) {
            echo.music.iad1tya.ui.screens.home.LauncherCustomizationSheet(
              onDismiss = { showLauncherSheet = false },
            )
          }
          activeShareTarget?.let { shareTarget ->
            echo.music.iad1tya.ui.component.CadenceShareSheet(
              target = shareTarget,
              onDismiss = { activeShareTarget = null },
              onFeedback = { msg ->
                echo.music.iad1tya.ui.component.showCadenceFeedback(
                  message = msg,
                  snackbarHostState = snackbarHostState,
                  scope = coroutineScope,
                  context = this@MainActivity,
                  durationMs = 1800L,
                )
              },
            )
          }
          val ytPremiumStatus by
            echo.music.iad1tya.utils.YTPlayerUtils.ytPremiumStatus.collectAsStateWithLifecycle()
          val isYtSignedIn = drawerActiveCookie.contains("SAPISID")
          val isYtPremium =
            ytPremiumStatus == echo.music.iad1tya.utils.YTPlayerUtils.YtPremiumStatus.PREMIUM
          val ytPlanLabel =
            when {
              !isYtSignedIn -> null
              isYtPremium -> "Premium"
              else -> "Free"
            }
          echo.music.iad1tya.ui.screens.home.AccountProfileDrawerOverlay(
            state = accountDrawerState,
            pureBlack = pureBlack,
            savedAccounts = drawerSavedAccounts,
            activeAccountName = drawerActiveAccountName,
            activeDataSyncId = drawerActiveDataSyncId,
            activeEmail = drawerActiveEmail,
            activeCookie = drawerActiveCookie,
            isYtSignedIn = isYtSignedIn,
            isYtPremium = isYtPremium,
            ytPlanLabel = ytPlanLabel,
            onProfileClick = {
              if (!isYtSignedIn && drawerSpotifySpDc.isBlank()) {
                navController.navigate(
                  echo.music.iad1tya.ui.screens.auth.connectAccountsRoute(
                    echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_MODE_DUAL,
                  ),
                )
              } else {
                navController.navigate("settings/account")
              }
            },
            onStatsClick = { navController.navigate("stats") },
            onRecentsClick = { navController.navigate("history") },
            onUpdatesClick = { navController.navigate("settings/update") },
            onSpotifyClick = { navController.navigate("settings/spotify_import") },
            isSpotifyConnected = drawerSpotifySpDc.isNotBlank(),
            spotifyAccountName = drawerSpotifyAccountName,
            spotifyAccountAvatarUrl = drawerSpotifyAccountAvatarUrl,
            onAppIconClick = { showLauncherSheet = true },
            onSettingsClick = { navController.navigate("settings") },
            onAddAccount = { navController.navigate("login") },
            onSwitchAccount = { target ->
              drawerCoroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                drawerContext.dataStore.edit { settings ->
                  settings[echo.music.iad1tya.constants.InnerTubeCookieKey] = target.cookie
                  settings[echo.music.iad1tya.constants.VisitorDataKey] = target.visitorData
                  settings[echo.music.iad1tya.constants.DataSyncIdKey] = target.dataSyncId
                  settings[echo.music.iad1tya.constants.AccountNameKey] = target.name
                  settings[echo.music.iad1tya.constants.AccountEmailKey] = target.email
                  settings[echo.music.iad1tya.constants.AccountChannelHandleKey] =
                    target.channelHandle
                }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                  val launchIntent =
                    drawerContext.packageManager.getLaunchIntentForPackage(
                      drawerContext.packageName,
                    )
                  launchIntent?.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK,
                  )
                  drawerContext.startActivity(launchIntent)
                }
              }
            },
          )

          forcedUpdateManifest?.let { manifest ->
            val isOfflineNow by
              echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline
                .collectAsStateWithLifecycle()
            val canEscapeOffline = isOfflineNow
            echo.music.iad1tya.echomusic.component.ForcedUpdateScreen(
              manifest = manifest,
              onContinueOffline =
                if (canEscapeOffline) {
                  { forcedUpdateManifest = null }
                } else null,
            )
          }

          if (showAudioDeviceBottomSheet) {
            AudioDeviceBottomSheet(onDismiss = { showAudioDeviceBottomSheet = false })
          }

          val incomingPair by lanSyncManager.incomingPairRequest.collectAsStateWithLifecycle()
          incomingPair?.let { pairReq ->
            var codeInput by remember(pairReq.peer.id, pairReq.expiresAtMs) { mutableStateOf("") }
            echo.music.iad1tya.ui.component.DefaultDialog(
              onDismiss = { lanSyncManager.dismissIncomingPairRequest() },
              title = { Text("Pair with ${pairReq.peer.name}") },
              buttons = {
                androidx.compose.material3.TextButton(
                  onClick = { lanSyncManager.dismissIncomingPairRequest() },
                ) {
                  Text("Cancel")
                }
                androidx.compose.material3.Button(
                  onClick = { lanSyncManager.submitIncomingPairCode(codeInput) },
                  enabled = !pairReq.busy && codeInput.length == 6,
                ) {
                  Text(if (pairReq.busy) "Pairing..." else "Pair")
                }
              },
            ) {
              Column(
                verticalArrangement =
                  androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  "Enter the 6-digit connect code shown on ${pairReq.peer.name} to bind devices and sync.",
                )
                androidx.compose.material3.OutlinedTextField(
                  value = codeInput,
                  onValueChange = { next ->
                    if (next.length <= 6 && next.all { it.isDigit() }) {
                      codeInput = next
                    }
                  },
                  label = { Text("6-digit code") },
                  singleLine = true,
                  keyboardOptions =
                    androidx.compose.foundation.text.KeyboardOptions(
                      keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                    ),
                  modifier = Modifier.fillMaxWidth(),
                )
                if (!pairReq.error.isNullOrBlank()) {
                  Text(
                    text = pairReq.error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
              }
            }
          }

          sharedSong?.let { song ->
            playerConnection?.let {
              Dialog(
                onDismissRequest = { sharedSong = null },
                properties = DialogProperties(usePlatformDefaultWidth = false),
              ) {
                Surface(
                  modifier = Modifier.padding(24.dp),
                  shape = RoundedCornerShape(16.dp),
                  color = AlertDialogDefaults.containerColor,
                  tonalElevation = AlertDialogDefaults.TonalElevation,
                ) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    YouTubeSongMenu(
                      song = song,
                      navController = navController,
                      onDismiss = { sharedSong = null },
                    )
                  }
                }
              }
            }
          }

          RingtoneTrimmerDialog(
            isVisible = ringtoneUiState.showTrimmer,
            songId = ringtoneUiState.targetSongId,
            songTitle = ringtoneUiState.targetSongTitle,
            duration = ringtoneUiState.targetSongDuration,
            onDismiss = { ringtoneViewModel.hideTrimmer() },
            onResolveStreamUrl = { ringtoneViewModel.getStreamUrl(this@MainActivity, it) },
            onConfirm = { start, end ->
              ringtoneViewModel.setAsRingtone(this@MainActivity, start, end)
            },
          )

          if (ringtoneUiState.showProgress) {
            RingtoneProgressDialog(
              isVisible = ringtoneUiState.showProgress,
              progress = ringtoneUiState.progress,
              statusMessage = ringtoneUiState.statusMessage,
              isComplete = ringtoneUiState.isComplete,
              isSuccess = ringtoneUiState.isSuccess,
              onDismiss = { ringtoneViewModel.dismissProgress() },
              onOpenSettings = { ringtoneViewModel.openRingtoneSettings(this@MainActivity) },
            )
          }

          if (showSettingDialoge) {
            SettingDialoge(
              onDismissRequest = { showSettingDialoge = false },
              onNavigate = { route ->
                showSettingDialoge = false
                navController.navigate(route) { launchSingleTop = true }
              },
              homeViewModel = homeViewModel,
            )
          }

          if (showWelcomeDialog) {
            WelcomeDialog(
              onDismissRequest = {
                showWelcomeDialog = false
                coroutineScope.launch {
                  context.dataStore.edit {
                    it[echo.music.iad1tya.constants.LastOpenedVersionCodeKey] =
                      BuildConfig.VERSION_CODE
                  }
                }
              },
            )
          }

          var showPartyBomb by remember {
            val today = java.time.LocalDate.now()
            mutableStateOf(today.month == java.time.Month.OCTOBER && today.dayOfMonth == 14)
          }
          if (showPartyBomb) {
            val parties = remember {
              listOf(
                Party(
                  speed = 30f,
                  maxSpeed = 70f,
                  damping = 0.9f,
                  angle = 270,
                  spread = 60,
                  colors = listOf(0xfce18a, 0xff726d, 0xf4306d, 0xb48def),
                  emitter = Emitter(duration = 300, TimeUnit.MILLISECONDS).max(300),
                  position = Position.Relative(0.5, 1.0),
                ),
                Party(
                  speed = 30f,
                  maxSpeed = 70f,
                  damping = 0.9f,
                  angle = 315,
                  spread = 45,
                  colors = listOf(0xfce18a, 0xff726d, 0xf4306d, 0xb48def),
                  emitter = Emitter(duration = 300, TimeUnit.MILLISECONDS).max(300),
                  position = Position.Relative(0.0, 1.0),
                ),
                Party(
                  speed = 30f,
                  maxSpeed = 70f,
                  damping = 0.9f,
                  angle = 225,
                  spread = 45,
                  colors = listOf(0xfce18a, 0xff726d, 0xf4306d, 0xb48def),
                  emitter = Emitter(duration = 300, TimeUnit.MILLISECONDS).max(300),
                  position = Position.Relative(1.0, 1.0),
                ),
              )
            }
            KonfettiView(
              modifier = Modifier.fillMaxSize(),
              parties = parties,
              updateListener =
                object : OnParticleSystemUpdateListener {
                  override fun onParticleSystemEnded(
                    system: nl.dionsegijn.konfetti.core.PartySystem,
                    activeSystems: Int,
                  ) {
                    if (activeSystems == 0) showPartyBomb = false
                  }
                },
            )
          }
        }
      }
    }
  }

  private fun handleDeepLinkIntent(intent: Intent, navController: NavHostController) {
    var uri = intent.data
    if (uri == null) {
      val extraText = intent.extras?.getString(Intent.EXTRA_TEXT)
      if (extraText != null) {
        val urlRegex = "(https?://[^\\s]+)".toRegex()
        val match = urlRegex.find(extraText)
        if (match != null) {
          uri = match.value.toUri()
        }
      }
    }
    if (uri == null) return

    intent.data = null
    intent.removeExtra(Intent.EXTRA_TEXT)
    val coroutineScope = lifecycle.coroutineScope

    val listenCode =
      uri.getQueryParameter("code")
        ?: uri.getQueryParameter("room")
        ?: uri.pathSegments.getOrNull(1)
    val isListenLink =
      uri.pathSegments.firstOrNull() == "listen" ||
        uri.host?.equals("listen", ignoreCase = true) == true
    if (!listenCode.isNullOrBlank() && isListenLink) {
      val username = dataStore.get(ListenTogetherUsernameKey, "").ifBlank { "Guest" }
      listenTogetherManager.joinRoom(listenCode, username)
      return
    }

    when (val path = uri.pathSegments.firstOrNull()) {
      "playlist" -> {
        val playlistId = validOnlinePlaylistId(uri.getQueryParameter("list"))
        if (playlistId == null) {
          android.widget.Toast.makeText(
              this,
              R.string.invalid_playlist_url,
              android.widget.Toast.LENGTH_SHORT,
            )
            .show()
        } else {
          if (playlistId.startsWith("OLAK5uy_")) {
            coroutineScope.launch(Dispatchers.IO) {
              YouTube.albumSongs(playlistId)
                .onSuccess { songs ->
                  songs.firstOrNull()?.album?.id?.let { browseId ->
                    withContext(Dispatchers.Main) {
                      navController.navigate("album/${URLEncoder.encode(browseId, "UTF-8")}")
                    }
                  }
                }
                .onFailure { reportException(it) }
            }
          } else if (isSpotifyBase62Id(playlistId)) {
            navController.navigate("spotify_playlist/${URLEncoder.encode(playlistId, "UTF-8")}")
          } else {
            onlinePlaylistRoute(playlistId)?.let { navController.navigate(it) }
          }
        }
      }
      "album" ->
        uri.lastPathSegment?.let { albumId ->
          val route =
            if (echo.music.iad1tya.ui.screens.library.LibraryClassifier.isSpotifyAlbum("SP_ALB_$albumId") &&
              albumId.length == 22 &&
              albumId.all { it.isLetterOrDigit() }
            ) {
              "spotify_album/${URLEncoder.encode(albumId, "UTF-8")}"
            } else {
              "album/${URLEncoder.encode(albumId, "UTF-8")}"
            }
          navController.navigate(route)
        }
      "artist" ->
        uri.lastPathSegment?.let { artistId ->
          navController.navigate("artist/${URLEncoder.encode(artistId, "UTF-8")}")
        }
      "s" -> {
        val segs = uri.pathSegments
        when {
          segs.size >= 3 && segs[1] == "ch" ->
            navController.navigate("podcast_channel/${URLEncoder.encode(segs[2], "UTF-8")}")
          isCadenceShareHost(uri.host) && segs.size >= 2 ->
            resolveCadenceShortLink("s", segs[1], navController)
        }
      }
      "e" -> {
        val segs = uri.pathSegments
        when {
          segs.size >= 3 && segs[1] == "v" -> {
            val vid = segs[2]
            val startAtMs = parseDeepLinkTimestampMs(uri)
            coroutineScope.launch(Dispatchers.IO) {
              YouTube.queue(listOf(vid), null)
                .onSuccess { queue ->
                  withContext(Dispatchers.Main) {
                    var attempts = 0
                    while (playerConnection == null && attempts < 20) {
                      delay(100)
                      attempts++
                    }
                    playerConnection?.playQueue(
                      YouTubeQueue(
                        WatchEndpoint(videoId = queue.firstOrNull()?.id ?: vid, playlistId = null),
                        queue.firstOrNull()?.toMediaMetadata(),
                      ),
                    )
                    if (startAtMs >= 5_000L) {
                      delay(600)
                      playerConnection?.player?.seekTo(startAtMs)
                    }
                  }
                }
                .onFailure { reportException(it) }
            }
          }
          isCadenceShareHost(uri.host) && segs.size >= 2 ->
            resolveCadenceShortLink("e", segs[1], navController)
        }
      }
      "p",
      "m" -> {
        val segs = uri.pathSegments
        if (isCadenceShareHost(uri.host) && segs.size >= 2) {
          resolveCadenceShortLink(path, segs[1], navController)
        }
      }
      "browse" ->
        uri.lastPathSegment?.let { browseId ->
          navController.navigate("album/${URLEncoder.encode(browseId, "UTF-8")}")
        }
      "channel",
      "c" ->
        uri.lastPathSegment?.let { artistId ->
          navController.navigate("artist/${URLEncoder.encode(artistId, "UTF-8")}")
        }
      "search" -> {
        uri.getQueryParameter("q")?.let {
          navController.navigate("search/${android.net.Uri.encode(it)}")
        }
      }
      "download",
      "changelog",
      "verify" -> {
        if (isCadenceShareHost(uri.host)) {
          safeOpenExternalBrowser(uri.toString())
        }
      }
      else -> {
        val videoId =
          when {
            path == "watch" -> uri.getQueryParameter("v")
            isCadenceShareHost(uri.host) && uri.pathSegments.size >= 3 && uri.pathSegments[0] == "e" && uri.pathSegments[1] == "v" ->
              uri.pathSegments[2]
            uri.host == "youtu.be" || isCadenceShareHost(uri.host) ->
              uri.pathSegments.firstOrNull()?.takeIf { it !in setOf("watch", "playlist", "album", "artist", "e", "s", "p", "m", "download", "changelog") }
            else -> null
          }

        val playlistId = uri.getQueryParameter("list")

        if (videoId != null) {
          val startAtMs = parseDeepLinkTimestampMs(uri)
          coroutineScope.launch(Dispatchers.IO) {
            YouTube.queue(listOf(videoId), playlistId)
              .onSuccess { queue ->
                withContext(Dispatchers.Main) {
                  var attempts = 0
                  while (playerConnection == null && attempts < 20) {
                    delay(100)
                    attempts++
                  }
                  playerConnection?.playQueue(
                    YouTubeQueue(
                      WatchEndpoint(videoId = queue.firstOrNull()?.id, playlistId = playlistId),
                      queue.firstOrNull()?.toMediaMetadata(),
                    ),
                  )
                  if (startAtMs >= 5_000L) {
                    delay(600)
                    playerConnection?.player?.seekTo(startAtMs)
                  }
                }
              }
              .onFailure { reportException(it) }
          }
        } else if (playlistId != null) {
          coroutineScope.launch(Dispatchers.IO) {
            YouTube.queue(null, playlistId)
              .onSuccess { queue ->
                val firstItem = queue.firstOrNull()
                withContext(Dispatchers.Main) {
                  var attempts = 0
                  while (playerConnection == null && attempts < 20) {
                    delay(100)
                    attempts++
                  }
                  playerConnection?.playQueue(
                    YouTubeQueue(
                      WatchEndpoint(videoId = firstItem?.id, playlistId = playlistId),
                      firstItem?.toMediaMetadata(),
                    ),
                  )
                }
              }
              .onFailure { reportException(it) }
          }
        }
      }
    }
  }

  @SuppressLint("ObsoleteSdkInt")
  private fun resolveCadenceShortLink(
    kind: String,
    code: String,
    navController: NavHostController,
  ) {
    val cleanCode = code.trim()
    if (!cleanCode.matches(Regex("[A-Za-z0-9]{6,16}"))) return
    lifecycle.coroutineScope.launch(Dispatchers.IO) {
      try {
        val url =
          "https://cadenceplay.vercel.app/$kind/${URLEncoder.encode(cleanCode, "UTF-8")}?format=json"
        val request =
          okhttp3.Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()
        val body =
          echo.music.iad1tya.net.CadenceHttpClient.fastMetadata
            .newCall(request)
            .execute()
            .use { response ->
              if (!response.isSuccessful) return@launch
              response.body?.string()?.takeIf { it.isNotBlank() } ?: return@launch
            }
        val json = org.json.JSONObject(body)
        val slug = json.optString("slug").trim()
        val seriesSlug = json.optString("seriesSlug").trim()
        val title = json.optString("title").trim()
        val timestampMs = json.optLong("timestampMs", 0L)

        when (kind) {
          "e" -> {
            val videoId =
              slug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":").trim()
            if (videoId.isBlank()) return@launch
            YouTube.queue(listOf(videoId), null)
              .onSuccess { queue ->
                withContext(Dispatchers.Main) {
                  var attempts = 0
                  while (playerConnection == null && attempts < 20) {
                    delay(100)
                    attempts++
                  }
                  playerConnection?.playQueue(
                    YouTubeQueue(
                      WatchEndpoint(videoId = queue.firstOrNull()?.id ?: videoId, playlistId = null),
                      queue.firstOrNull()?.toMediaMetadata(),
                    ),
                  )
                  if (timestampMs >= 5000L) {
                    delay(600)
                    playerConnection?.player?.seekTo(timestampMs)
                  }
                }
              }
              .onFailure { reportException(it) }
          }
          "s" -> {
            val targetId =
              slug.removePrefix("ytch:").ifBlank { seriesSlug.removePrefix("ytch:") }.trim()
            withContext(Dispatchers.Main) {
              when {
                targetId.isNotBlank() ->
                  navController.navigate("podcast_channel/${URLEncoder.encode(targetId, "UTF-8")}")
                title.isNotBlank() ->
                  navController.navigate("search/${android.net.Uri.encode(title)}")
              }
            }
          }
          "p",
          "m" -> {
            withContext(Dispatchers.Main) {
              val route =
                if (isSpotifyBase62Id(slug)) {
                  "spotify_playlist/${URLEncoder.encode(slug, "UTF-8")}"
                } else {
                  onlinePlaylistRoute(slug)
                }
              when {
                route != null -> navController.navigate(route)
                title.isNotBlank() ->
                  navController.navigate("search/${android.net.Uri.encode(title)}")
              }
            }
          }
        }
      } catch (e: Exception) {
        reportException(e)
      }
    }
  }

  private fun setSystemBarAppearance(isDark: Boolean) {
    WindowCompat.getInsetsController(window, window.decorView.rootView).apply {
      isAppearanceLightStatusBars = !isDark
      isAppearanceLightNavigationBars = !isDark
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      window.isNavigationBarContrastEnforced = false
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
      window.statusBarColor =
        (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
      window.navigationBarColor =
        (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
    }
  }

  private fun handleAssistantSearchIntent(
    intent: Intent,
    navController: NavHostController,
  ) {
    if (intent.action == android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
      // A recreated activity gets the same intent again: play it only once.
      if (intent.getBooleanExtra(EXTRA_VOICE_REQUEST_HANDLED, false)) return
      intent.putExtra(EXTRA_VOICE_REQUEST_HANDLED, true)
      val query = intent.getStringExtra(android.app.SearchManager.QUERY)
      val extras = intent.extras
      val request = ++voiceRequestCount
      lifecycleScope.launch {
        // On a cold start the voice request arrives before the service is connected.
        val connection = snapshotFlow { playerConnection }.filterNotNull().first()
        val queue =
          withContext(Dispatchers.IO) {
            runCatching {
                connection.service.mediaLibrarySessionCallback.voiceSearchQueue(query, extras)
              }
              .onFailure(::reportException)
              .getOrNull()
          }
        queue?.mediaItems?.getOrNull(queue.startIndex)?.let {
          connection.service.warmArtwork(it.mediaMetadata.artworkUri)
        }
        // A later request already took over.
        if (request != voiceRequestCount) return@launch
        when {
          queue != null ->
            connection.playQueue(
              ListQueue(
                items = queue.mediaItems,
                startIndex = queue.startIndex,
                position = queue.startPositionMs.coerceAtLeast(0L),
              ),
            )
          // Nothing to play: at least show what was asked for.
          !query.isNullOrBlank() ->
            navController.navigate("search/${android.net.Uri.encode(query)}")
        }
      }
    }
  }
}

private fun isCadenceShareHost(host: String?): Boolean =
  host == "cadenceplay.vercel.app" || host == "cadence-share.vercel.app"

private fun isSpotifyBase62Id(id: String): Boolean =
  id.length == 22 && id.all { it.isLetterOrDigit() }

private fun parseDeepLinkTimestampMs(uri: android.net.Uri): Long {
  val atRaw = uri.getQueryParameter("at")?.trim()?.lowercase().orEmpty()
  if (atRaw.isNotEmpty()) {
    val match = Regex("^(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?$").matchEntire(atRaw)
    if (match != null && match.groupValues.drop(1).any { it.isNotEmpty() }) {
      val h = match.groupValues[1].toLongOrNull() ?: 0L
      val m = match.groupValues[2].toLongOrNull() ?: 0L
      val s = match.groupValues[3].toLongOrNull() ?: 0L
      return (h * 3600L + m * 60L + s) * 1000L
    }
  }
  val tRaw = uri.getQueryParameter("t")?.toLongOrNull() ?: return 0L
  if (tRaw <= 0L) return 0L
  return if (tRaw < 10_000L) tRaw * 1000L else tRaw
}

val LocalDatabase = staticCompositionLocalOf<MusicDatabase> { error("No database provided") }
val LocalRingtoneViewModel =
  compositionLocalOf<RingtoneViewModel> { error("No RingtoneViewModel provided") }

val LocalPlayerConnection =
  compositionLocalOf<PlayerConnection?> { error("No PlayerConnection provided") }

val LocalPlayerAwareWindowInsets =
  compositionLocalOf<WindowInsets> { error("No WindowInsets provided") }
val LocalDownloadUtil = staticCompositionLocalOf<DownloadUtil> { error("No DownloadUtil provided") }
val LocalDownloadCoordinator =
  staticCompositionLocalOf<echo.music.iad1tya.playback.DownloadCoordinator> {
    error("No DownloadCoordinator provided")
  }
val LocalSyncUtils = staticCompositionLocalOf<SyncUtils> { error("No SyncUtils provided") }
val LocalListenTogetherManager =
  staticCompositionLocalOf<echo.music.iad1tya.listentogether.ListenTogetherManager?> { null }
val LocalIsPlayerExpanded = compositionLocalOf { false }
val LocalIsInPipMode = compositionLocalOf { false }
val LocalExpandPlayer = staticCompositionLocalOf<() -> Unit> { {} }
val LocalToggleRightNowPlayingPanel = staticCompositionLocalOf<() -> Unit> { {} }
val LocalHomeViewModel = staticCompositionLocalOf<HomeViewModel?> { null }
