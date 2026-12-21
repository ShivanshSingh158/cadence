package com.oshostream.app

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oshostream.app.data.local.AuthStatus
import com.oshostream.app.data.local.ListeningStats
import com.oshostream.app.data.local.toDiscourseEpisode
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.ui.components.CadenceBottomBar
import com.oshostream.app.ui.components.CadenceNavigationRail
import com.oshostream.app.ui.components.FocusModeOverlay
import com.oshostream.app.ui.components.MiniPlayerBar
import com.oshostream.app.ui.components.NowPlayingSheet
import com.oshostream.app.ui.components.OshoShareSheet
import com.oshostream.app.ui.components.OshoUndoSnackbarBanner
import com.oshostream.app.ui.components.SharedPlaylistPreviewSheet
import com.oshostream.app.ui.design.CadenceMotion
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.LocalBottomDockInset
import com.oshostream.app.ui.design.LocalReducedMotion
import com.oshostream.app.ui.design.rememberCadenceWindowMetrics
import com.oshostream.app.ui.screens.AuthFlowOverlay
import com.oshostream.app.ui.screens.HomeScreen
import com.oshostream.app.ui.screens.LibraryScreen
import com.oshostream.app.ui.screens.MergeLocalDataSheet
import com.oshostream.app.ui.screens.MixDetailScreen
import com.oshostream.app.ui.screens.OnboardingScreen
import com.oshostream.app.ui.screens.PlaylistDetailScreen
import com.oshostream.app.ui.screens.SearchScreen
import com.oshostream.app.ui.screens.SeriesDetailScreen
import com.oshostream.app.ui.screens.SetNewPasswordSheet
import com.oshostream.app.ui.theme.*
import com.oshostream.app.ui.viewmodel.ExternalNavTarget
import com.oshostream.app.ui.viewmodel.MainViewModel
import com.oshostream.app.ui.viewmodel.MixDetailState
import com.oshostream.app.ui.viewmodel.UiSnackbarMessage
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

  private val notifPermissionLauncher =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

  private val latestIntent = MutableStateFlow<Intent?>(null)
  private val pipModeFlow = MutableStateFlow(false)
  private var pipEligible: Boolean = false
  private var bgVideoCallback: ((Boolean, Boolean) -> Unit)? = null

  private val pipActionReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        val app = application as? com.oshostream.app.OshoStreamApp ?: return
        when (intent?.getStringExtra("pip_cmd")) {
          "rew" -> app.playerController.skipBackward()
          "toggle" -> {
            app.playerController.togglePlayPause()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode) {
              runCatching {
                setPictureInPictureParams(
                  buildPipParams(!app.playerController.uiState.value.isPlaying)
                )
              }
            }
          }
          "fwd" -> app.playerController.skipForward()
        }
      }
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    latestIntent.value = intent
    val isTabletDevice = resources.configuration.smallestScreenWidthDp >= 600
    requestedOrientation =
      if (isTabletDevice) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      window.attributes =
        window.attributes.apply {
          layoutInDisplayCutoutMode =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
              WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
              WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }
    WindowCompat.getInsetsController(window, window.decorView)?.apply {
      isAppearanceLightStatusBars = false
      isAppearanceLightNavigationBars = false
    }
    enableHighRefreshRate()

    ContextCompat.registerReceiver(
      this,
      pipActionReceiver,
      IntentFilter(ACTION_PIP_CONTROL),
      ContextCompat.RECEIVER_NOT_EXPORTED,
    )

    setContent {
      LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos {}
        if (
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
              this@MainActivity,
              Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
          notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
      }
      CadenceTheme {
        val extIntent by latestIntent.collectAsStateWithLifecycle()
        val isInPip by pipModeFlow.collectAsStateWithLifecycle()
        CadenceRoot(
          externalIntent = extIntent,
          onConsumeExternalIntent = { latestIntent.value = null },
          isInPipMode = isInPip,
          onPipEligibilityChanged = { eligible -> pipEligible = eligible },
          onRegisterBgVideoCallback = { cb -> bgVideoCallback = cb },
          onEnterPip = { enterVideoPipMode(manual = true) },
        )
      }
    }
  }

  private fun buildPipParams(isPlayingNow: Boolean): PictureInPictureParams {
    val builder = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      fun makeAction(reqCode: Int, cmd: String, iconRes: Int, title: String): RemoteAction {
        val pi =
          PendingIntent.getBroadcast(
            this,
            reqCode,
            Intent(ACTION_PIP_CONTROL).setPackage(packageName).putExtra("pip_cmd", cmd),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
        return RemoteAction(Icon.createWithResource(this, iconRes), title, title, pi)
      }
      val appPrefs = (application as? com.oshostream.app.OshoStreamApp)?.preferences
      val backSec = appPrefs?.skipBackSec ?: 10
      val fwdSec = appPrefs?.skipForwardSec ?: 30
      val toggleIcon =
        if (isPlayingNow) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
      val toggleTitle = if (isPlayingNow) "Pause" else "Play"
      builder.setActions(
        listOf(
          makeAction(101, "rew", android.R.drawable.ic_media_rew, "Back ${backSec}s"),
          makeAction(102, "toggle", toggleIcon, toggleTitle),
          makeAction(103, "fwd", android.R.drawable.ic_media_ff, "Forward ${fwdSec}s"),
        )
      )
    }
    return builder.build()
  }

  fun enterVideoPipMode(manual: Boolean = false) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        (manual || pipEligible) &&
        !isInPictureInPictureMode
    ) {
      runCatching {
        val playing =
          (application as? com.oshostream.app.OshoStreamApp)
            ?.playerController
            ?.uiState
            ?.value
            ?.isPlaying == true
        enterPictureInPictureMode(buildPipParams(playing))
      }
    }
  }

  override fun onUserLeaveHint() {
    super.onUserLeaveHint()
    if (pipEligible) {
      enterVideoPipMode()
    }
  }

  override fun onPictureInPictureModeChanged(
    isInPictureInPictureMode: Boolean,
    newConfig: Configuration,
  ) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    pipModeFlow.value = isInPictureInPictureMode
    com.oshostream.app.player.LiveCapsuleBridge.setAppForeground(
      isForeground = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED),
      inPip = isInPictureInPictureMode,
    )
  }

  override fun onStart() {
    super.onStart()
    com.oshostream.app.player.LiveCapsuleBridge.setAppForeground(
      isForeground = true,
      inPip = isInPictureInPictureMode,
    )
    bgVideoCallback?.invoke(false, isInPictureInPictureMode)
  }

  override fun onResume() {
    super.onResume()
    com.oshostream.app.player.LiveCapsuleBridge.notifyPermissionChanged()
  }

  override fun onStop() {
    super.onStop()
    com.oshostream.app.player.LiveCapsuleBridge.setAppForeground(
      isForeground = false,
      inPip = isInPictureInPictureMode,
    )
    bgVideoCallback?.invoke(true, isInPictureInPictureMode)
  }

  override fun onDestroy() {
    runCatching { unregisterReceiver(pipActionReceiver) }
    super.onDestroy()
  }

  companion object {
    private const val ACTION_PIP_CONTROL = "com.oshostream.app.ACTION_PIP_CONTROL"
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    latestIntent.value = intent
  }

  private fun enableHighRefreshRate() {
    runCatching {
      val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
      val display = dm.getDisplay(Display.DEFAULT_DISPLAY) ?: return
      val bestMode = display.supportedModes.maxByOrNull { it.refreshRate } ?: return
      val params = window.attributes
      params.preferredDisplayModeId = bestMode.modeId
      window.attributes = params
    }
  }
}

@Stable
private sealed interface DetailDestination {
  val key: String

  data class Series(val slug: String) : DetailDestination {
    override val key = "ser:$slug"
  }

  data class Playlist(val playlistId: String) : DetailDestination {
    override val key = "pl:$playlistId"
  }

  data object Mix : DetailDestination {
    override val key = "mix"
  }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CadenceRoot(
  vm: MainViewModel = viewModel(),
  externalIntent: Intent? = null,
  onConsumeExternalIntent: () -> Unit = {},
  isInPipMode: Boolean = false,
  onPipEligibilityChanged: (Boolean) -> Unit = {},
  onRegisterBgVideoCallback: (((Boolean, Boolean) -> Unit)?) -> Unit = {},
  onEnterPip: () -> Unit = {},
) {
  val pagerState = rememberPagerState(pageCount = { 3 })
  val visitedTabs = remember { mutableStateMapOf(0 to true) }
  LaunchedEffect(pagerState.currentPage) { visitedTabs[pagerState.currentPage] = true }
  val scope = rememberCoroutineScope()
  val context = LocalContext.current
  val activity = context as? androidx.activity.ComponentActivity
  val showOnboarding by vm.showOnboarding.collectAsStateWithLifecycle()
  val authState by vm.authState.collectAsStateWithLifecycle()
  val showMergeLocalDataPrompt by vm.showMergeLocalDataPrompt.collectAsStateWithLifecycle()
  val showPasswordResetDialog by vm.showPasswordResetDialog.collectAsStateWithLifecycle()
  val mergeLocalDataPending by vm.mergeLocalDataPending.collectAsStateWithLifecycle()
  val activeProfile by vm.activeProfile.collectAsStateWithLifecycle()
  val recreateForProfileSwitch =
    remember(activity) {
      {
        activity?.viewModelStore?.clear()
        activity?.recreate()
        Unit
      }
    }
  var optimisticNavTab by rememberSaveable { mutableIntStateOf(0) }
  val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val obs =
      androidx.lifecycle.LifecycleEventObserver { _, event ->
        if (event == androidx.lifecycle.Lifecycle.Event.ON_START) {
          vm.syncOnForegroundResume()
        }
      }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }
  val crossJumpAlpha = remember { Animatable(1f) }
  LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress) {
    if (!pagerState.isScrollInProgress) {
      optimisticNavTab = pagerState.currentPage
    }
  }
  fun switchMainTab(targetTab: Int) {
    visitedTabs[targetTab] = true
    optimisticNavTab = targetTab
    val distance = abs(targetTab - pagerState.currentPage)
    scope.launch {
      if (distance <= 1) {
        pagerState.animateScrollToPage(targetTab, animationSpec = CadenceMotion.TabSpringSpec)
      } else {
        crossJumpAlpha.snapTo(0.88f)
        pagerState.scrollToPage(targetTab)
        crossJumpAlpha.animateTo(1f, tween(140, easing = OshoMotion.CrispEase))
      }
    }
  }
  var activeSeriesSlug by rememberSaveable { mutableStateOf<String?>(null) }
  val mixDetailState by vm.mixDetailState.collectAsStateWithLifecycle()
  val activePlaylistDetailId by vm.activePlaylistDetailId.collectAsStateWithLifecycle()
  var detailStack by remember { mutableStateOf<List<DetailDestination>>(emptyList()) }
  LaunchedEffect(activeSeriesSlug) {
    val slug = activeSeriesSlug
    if (
      !slug.isNullOrBlank() &&
        detailStack.none { it is DetailDestination.Series && it.slug == slug }
    ) {
      detailStack = detailStack + DetailDestination.Series(slug)
      vm.openSeries(slug, null)
    }
  }
  fun pushSeries(slug: String, seed: DiscourseSeries? = null) {
    detailStack =
      detailStack.filterNot { it is DetailDestination.Series && it.slug == slug } +
        DetailDestination.Series(slug)
    activeSeriesSlug = slug
    vm.openSeries(slug, seed)
  }
  fun popTopDetail() {
    val top = detailStack.lastOrNull() ?: return
    val next = detailStack.dropLast(1)
    detailStack = next
    when (top) {
      is DetailDestination.Series -> {
        val underSeries =
          (next.lastOrNull { it is DetailDestination.Series } as? DetailDestination.Series)?.slug
        activeSeriesSlug = underSeries
        if (underSeries != null) vm.openSeries(underSeries)
      }
      is DetailDestination.Playlist -> vm.closePlaylistDetail()
      DetailDestination.Mix -> vm.closeMixDetail()
    }
  }
  fun clearAllDetails() {
    detailStack = emptyList()
    activeSeriesSlug = null
    vm.closePlaylistDetail()
    vm.closeMixDetail()
  }
  LaunchedEffect(mixDetailState != null) {
    if (mixDetailState != null) {
      if (detailStack.none { it == DetailDestination.Mix }) {
        detailStack = detailStack + DetailDestination.Mix
      }
    } else {
      detailStack = detailStack.filterNot { it == DetailDestination.Mix }
    }
  }
  LaunchedEffect(activePlaylistDetailId) {
    val pid = activePlaylistDetailId
    if (pid != null) {
      if (detailStack.lastOrNull() != DetailDestination.Playlist(pid)) {
        detailStack =
          detailStack.filterNot { it is DetailDestination.Playlist } +
            DetailDestination.Playlist(pid)
      }
    } else {
      detailStack = detailStack.filterNot { it is DetailDestination.Playlist }
    }
  }
  val shareState by vm.shareState.collectAsStateWithLifecycle()
  val sharedPlaylistPreview by vm.sharedPlaylistPreview.collectAsStateWithLifecycle()
  var showNowPlaying by remember { mutableStateOf(false) }
  var showFocusMode by remember { mutableStateOf(false) }
  var predictiveBackProgress by remember { mutableFloatStateOf(0f) }

  val isVideoPlayingForPip by
    remember(vm) {
        vm.playerController.uiState.map { it.isVideoMode && it.isPlaying }.distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialValue = false)
  val pipEnabled by
    remember(vm) { vm.settings.map { it.pipEnabled }.distinctUntilChanged() }
      .collectAsStateWithLifecycle(initialValue = true)
  val largerMiniPlayerVideo by
    remember(vm) { vm.settings.map { it.largerMiniPlayerVideo }.distinctUntilChanged() }
      .collectAsStateWithLifecycle(initialValue = false)
  LaunchedEffect(isVideoPlayingForPip, showNowPlaying, pipEnabled) {
    onPipEligibilityChanged(pipEnabled && showNowPlaying && isVideoPlayingForPip)
  }
  DisposableEffect(vm) {
    onRegisterBgVideoCallback { isBg, inPip ->
      vm.playerController.onAppBackgroundStateChanged(isBg, inPip)
    }
    onDispose { onRegisterBgVideoCallback(null) }
  }

  var homeScrollTopTick by remember { mutableIntStateOf(0) }
  var searchFocusTick by remember { mutableIntStateOf(0) }
  var libraryScrollTopTick by remember { mutableIntStateOf(0) }
  var openWhatsNewTick by remember { mutableIntStateOf(0) }

  val snackbarQueue = remember { mutableStateListOf<UiSnackbarMessage>() }
  val activeSnackbar = snackbarQueue.firstOrNull()
  var openTranscriptRequestTick by remember { mutableIntStateOf(0) }
  var openTranscriptTargetSlug by remember { mutableStateOf("") }
  LaunchedEffect(vm) {
    vm.playerController.autoOpenPlayerEvents.collect {
      if (vm.playerController.uiState.value.currentEpisode != null) {
        showNowPlaying = true
      }
    }
  }
  LaunchedEffect(vm) {
    vm.openTranscriptStageEvents.collect { slug ->
      openTranscriptTargetSlug = slug
      openTranscriptRequestTick++
      if (vm.playerController.uiState.value.currentEpisode != null) {
        showNowPlaying = true
      }
    }
  }
  LaunchedEffect(vm) {
    vm.snackbarEvents.collect { msg ->
      if (snackbarQueue.none { it.id == msg.id }) {
        if (snackbarQueue.size >= 3) snackbarQueue.removeAt(0)
        snackbarQueue.add(msg)
      }
    }
  }
  LaunchedEffect(vm) {
    vm.playerController.uiState
      .map { it.errorMessage }
      .distinctUntilChanged()
      .collect { err ->
        if (!err.isNullOrBlank() && !showNowPlaying) {
          vm.showMessage(err)
        }
      }
  }
  LaunchedEffect(activeSnackbar?.id) {
    if (activeSnackbar != null) {
      val timeoutMs = if (activeSnackbar.actionLabel != null) 7500L else 4800L
      delay(timeoutMs)
      if (snackbarQueue.isNotEmpty() && snackbarQueue.first().id == activeSnackbar.id) {
        snackbarQueue.removeAt(0)
      }
    }
  }

  LaunchedEffect(vm) {
    vm.externalNavEvents.collect { target ->
      when (target) {
        ExternalNavTarget.OpenSearch -> {
          clearAllDetails()
          showNowPlaying = false
          pagerState.animateScrollToPage(
            1,
            animationSpec = spring(dampingRatio = 0.92f, stiffness = 440f),
          )
          searchFocusTick++
        }
        ExternalNavTarget.OpenDownloads -> {
          clearAllDetails()
          showNowPlaying = false
          vm.setLibraryTab("downloads")
          pagerState.animateScrollToPage(
            2,
            animationSpec = spring(dampingRatio = 0.92f, stiffness = 440f),
          )
        }
        ExternalNavTarget.OpenWhatsNew -> {
          clearAllDetails()
          showNowPlaying = false
          pagerState.animateScrollToPage(
            0,
            animationSpec = spring(dampingRatio = 0.92f, stiffness = 440f),
          )
          openWhatsNewTick++
        }
        ExternalNavTarget.OpenNowPlaying -> {
          if (vm.playerController.uiState.value.currentEpisode != null) {
            showNowPlaying = true
          }
        }
        is ExternalNavTarget.OpenSeries -> {
          showNowPlaying = false
          pushSeries(target.series.slug, target.series)
        }
        ExternalNavTarget.OpenMix -> {
          showNowPlaying = false
        }
        ExternalNavTarget.OpenSharedPlaylist -> {
          showNowPlaying = false
        }
      }
    }
  }

  LaunchedEffect(externalIntent) {
    if (externalIntent != null) {
      vm.handleExternalIntent(externalIntent)
      onConsumeExternalIntent()
    }
  }

  val hasActiveEpisode by
    remember(vm) {
        vm.playerController.uiState.map { it.currentEpisode != null }.distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialValue = false)

  PredictiveBackHandler(
    enabled =
      shareState != null ||
        sharedPlaylistPreview != null ||
        showFocusMode ||
        showNowPlaying ||
        detailStack.isNotEmpty()
  ) { progressFlow ->
    try {
      progressFlow.collect { event -> predictiveBackProgress = event.progress }
      predictiveBackProgress = 0f
      when {
        shareState != null -> vm.dismissShareSheet()
        sharedPlaylistPreview != null -> vm.dismissSharedPlaylistPreview()
        showFocusMode -> showFocusMode = false
        showNowPlaying -> showNowPlaying = false
        detailStack.isNotEmpty() -> popTopDetail()
      }
    } catch (e: CancellationException) {
      predictiveBackProgress = 0f
    }
  }

  val windowMetrics = rememberCadenceWindowMetrics()
  val reducedMotion = LocalReducedMotion.current
  val density = LocalDensity.current
  var measuredDockHeightPx by remember { mutableIntStateOf(0) }
  val defaultDockInset =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
      when {
        windowMetrics.useNavigationRail && hasActiveEpisode -> 96.dp
        windowMetrics.useNavigationRail -> 18.dp
        hasActiveEpisode -> 140.dp
        else -> 72.dp
      }
  val measuredDockHeightDp =
    if (measuredDockHeightPx > 0) {
      with(density) { measuredDockHeightPx.toDp() }
    } else {
      defaultDockInset
    }

  val openSeriesCallback = remember(vm) { { slug: String -> pushSeries(slug) } }
  val openSeriesSeededCallback =
    remember(vm) { { series: DiscourseSeries -> pushSeries(series.slug, series) } }

  val effectiveDockInset =
    if (windowMetrics.useNavigationRail) {
      maxOf(
        if (hasActiveEpisode) measuredDockHeightDp else 0.dp,
        if (hasActiveEpisode)
          96.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 18.dp,
      )
    } else {
      maxOf(
        measuredDockHeightDp,
        116.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
      )
    }

  val playerSheetProgress = remember { Animatable(if (showNowPlaying) 1f else 0f) }
  LaunchedEffect(showNowPlaying, isInPipMode, reducedMotion) {
    val target = if (showNowPlaying) 1f else 0f
    if (reducedMotion || isInPipMode) {
      playerSheetProgress.snapTo(target)
    } else if (showNowPlaying) {
      playerSheetProgress.animateTo(target, spring(dampingRatio = 0.94f, stiffness = 430f))
    } else {
      playerSheetProgress.animateTo(
        target,
        tween(durationMillis = 250, easing = androidx.compose.animation.core.FastOutSlowInEasing),
      )
    }
  }

  val onNavTabSelected = { tab: Int ->
    if (detailStack.isEmpty() && optimisticNavTab == tab) {
      when (tab) {
        0 -> homeScrollTopTick++
        1 -> searchFocusTick++
        2 -> libraryScrollTopTick++
      }
    } else if (optimisticNavTab == tab && detailStack.isNotEmpty()) {
      clearAllDetails()
    } else {
      clearAllDetails()
      switchMainTab(tab)
    }
  }

  CompositionLocalProvider(LocalBottomDockInset provides effectiveDockInset) {
    Box(modifier = Modifier.fillMaxSize().background(CadenceTheme.colors.canvas)) {
      Row(modifier = Modifier.fillMaxSize().background(CadenceTheme.colors.canvas)) {
        if (windowMetrics.useNavigationRail) {
          CadenceNavigationRail(
            selectedTab = optimisticNavTab,
            onSelectTab = onNavTabSelected,
            modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
          )
        }
        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(CadenceTheme.colors.canvas)) {
          Box(modifier = Modifier.fillMaxSize()) {
            val tabDepthProgress by
              animateFloatAsState(
                targetValue = if (detailStack.isNotEmpty() && !reducedMotion) 1f else 0f,
                animationSpec = tween(CadenceMotion.TabSwitchMs, easing = CadenceMotion.CrispEase),
                label = "tab_depth_progress",
              )
            HorizontalPager(
              state = pagerState,
              beyondViewportPageCount = 2,
              userScrollEnabled = false,
              modifier =
                Modifier.fillMaxSize().graphicsLayer {
                  if (!reducedMotion) {
                    translationX = -28f * tabDepthProgress
                    alpha = (1f - (0.24f * tabDepthProgress)) * crossJumpAlpha.value
                  }
                },
            ) { tab ->
              if (visitedTabs[tab] != true) return@HorizontalPager
              when (tab) {
                0 ->
                  HomeTabRoute(
                    vm = vm,
                    scrollToTopTick = homeScrollTopTick,
                    openWhatsNewTick = openWhatsNewTick,
                    onOpenSeries = openSeriesSeededCallback,
                    onOpenSearchCategory = { cat ->
                      vm.selectSearchLanguage(cat)
                      switchMainTab(1)
                    },
                    onSelectMasterTheme = { kw ->
                      vm.selectSearchLanguage("all")
                      vm.updateSearchQuery(kw)
                      vm.submitSearch()
                      switchMainTab(1)
                    },
                    onBrowseAllClick = { switchMainTab(1) },
                  )
                1 ->
                  SearchTabRoute(
                    vm = vm,
                    searchFocusTick = searchFocusTick,
                    onOpenSeries = openSeriesSeededCallback,
                    onBrowseCatalogClick = {
                      vm.selectLanguage("browse")
                      switchMainTab(0)
                    },
                  )
                else ->
                  LibraryTabRoute(
                    vm = vm,
                    scrollToTopTick = libraryScrollTopTick,
                    onOpenSeries = openSeriesSeededCallback,
                  )
              }
            }

            AnimatedContent(
              targetState = detailStack.lastOrNull(),
              contentKey = { it?.key ?: "root_none" },
              transitionSpec = {
                if (reducedMotion) {
                  fadeIn(tween(CadenceMotion.ReducedFadeMs)) togetherWith
                    fadeOut(tween(CadenceMotion.ReducedFadeMs))
                } else if (targetState != null) {
                  (slideInHorizontally(CadenceMotion.PushSpringSpec) { (it * 0.28f).toInt() } +
                    fadeIn(tween(180, easing = CadenceMotion.CrispEase))) togetherWith
                    (slideOutHorizontally(tween(180, easing = CadenceMotion.ExitEase)) {
                      -(it * 0.14f).toInt()
                    } + fadeOut(tween(140, easing = CadenceMotion.ExitEase)))
                } else {
                  fadeIn(tween(140, easing = CadenceMotion.CrispEase)) togetherWith
                    (slideOutHorizontally(tween(200, easing = CadenceMotion.ExitEase)) {
                      (it * 0.34f).toInt()
                    } + fadeOut(tween(160, easing = CadenceMotion.ExitEase)))
                }
              },
              label = "detail_stack_transition",
            ) { dest ->
              if (dest != null) {
                val isTopDetail = dest.key == detailStack.lastOrNull()?.key
                Box(
                  modifier =
                    Modifier.fillMaxSize().background(CadenceTheme.colors.canvas).graphicsLayer {
                      if (
                        isTopDetail &&
                          !showNowPlaying &&
                          !showFocusMode &&
                          predictiveBackProgress > 0f
                      ) {
                        val p = predictiveBackProgress.coerceIn(0f, 1f)
                        scaleX = 1f - (0.06f * p)
                        scaleY = 1f - (0.06f * p)
                        translationX = 140f * p
                      }
                    }
                ) {
                  when (dest) {
                    is DetailDestination.Series ->
                      SeriesDetailRoute(
                        vm = vm,
                        activeSeriesSlug = dest.slug,
                        onBack = { popTopDetail() },
                        onOpenSeriesSlug = openSeriesCallback,
                        onCreatorClick = { creator ->
                          clearAllDetails()
                          vm.selectSearchLanguage("all")
                          vm.updateSearchQuery(creator)
                          vm.submitSearch()
                          switchMainTab(1)
                        },
                        onGenreTagClick = { genreId ->
                          clearAllDetails()
                          vm.selectHomeGenre(genreId)
                          switchMainTab(0)
                        },
                      )
                    DetailDestination.Mix -> MixDetailRoute(vm = vm, state = mixDetailState)
                    is DetailDestination.Playlist ->
                      PlaylistDetailRoute(
                        vm = vm,
                        playlistId = dest.playlistId,
                        onOpenSeries = { series -> pushSeries(series.slug, series) },
                      )
                  }
                }
              }
            }
          }

          // Floating bottom dock: stays layout-stable across player open/close (zero LazyColumn
          // relayout)
          if (!windowMetrics.useNavigationRail || hasActiveEpisode) {
            Box(
              modifier =
                Modifier.align(Alignment.BottomCenter)
                  .fillMaxWidth()
                  .background(
                    Brush.verticalGradient(
                      0.0f to Color.Transparent,
                      0.26f to CadenceTheme.colors.canvas.copy(alpha = 0.56f),
                      0.58f to CadenceTheme.colors.canvas.copy(alpha = 0.88f),
                      1.0f to CadenceTheme.colors.canvas,
                    )
                  )
                  .navigationBarsPadding()
                  .let { m ->
                    if (windowMetrics.useNavigationRail) {
                      m.padding(start = 14.dp, end = 14.dp, bottom = 10.dp, top = 6.dp)
                    } else m
                  }
                  .onSizeChanged { size -> measuredDockHeightPx = size.height },
              contentAlignment = Alignment.BottomCenter,
            ) {
              Column(
                modifier =
                  Modifier.align(Alignment.BottomCenter).fillMaxWidth()
              ) {
                AnimatedVisibility(
                  visible = hasActiveEpisode,
                  enter =
                    if (reducedMotion) fadeIn(tween(CadenceMotion.ReducedFadeMs))
                    else
                      fadeIn(tween(160, easing = CadenceMotion.CrispEase)) +
                        slideInVertically(CadenceMotion.SheetSpringSpec) { it / 2 },
                  exit =
                    if (reducedMotion) fadeOut(tween(CadenceMotion.ReducedFadeMs))
                    else fadeOut(tween(130, easing = CadenceMotion.ExitEase)),
                ) {
                  Box(
                    modifier =
                      Modifier.graphicsLayer {
                        val p = playerSheetProgress.value
                        val t = ((0.65f - p) / 0.65f).coerceIn(0f, 1f)
                        alpha = t
                        translationY = p * 18f
                        val s = 0.985f + (0.015f * t)
                        scaleX = s
                        scaleY = s
                      }
                  ) {
                    val allowMiniVideoSurface by
                      remember(isInPipMode) {
                        derivedStateOf {
                          !showNowPlaying &&
                            !isInPipMode &&
                            !showFocusMode &&
                            playerSheetProgress.value <= 0.04f
                        }
                      }
                    MiniPlayerRoute(
                      vm = vm,
                      allowVideoSurface = allowMiniVideoSurface,
                      largerVideoPreview = largerMiniPlayerVideo,
                      onExpand = { showNowPlaying = true },
                    )
                  }
                }

                if (!windowMetrics.useNavigationRail) {
                  CadenceBottomBar(selectedTab = optimisticNavTab, onSelectTab = onNavTabSelected)
                }
              }
            }
          }
        }
      }

      // Persistent GPU-translated NowPlaying sheet: zero tree destruction/re-inflation across
      // open/collapse
      if (hasActiveEpisode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          val fullHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
          val isSheetVisible by
            remember(isInPipMode) {
              derivedStateOf { showNowPlaying || isInPipMode || playerSheetProgress.value > 0.005f }
            }
          val isSheetSettled by
            remember(isInPipMode) {
              derivedStateOf {
                isInPipMode || (showNowPlaying && playerSheetProgress.value > 0.92f)
              }
            }
          Box(
            modifier =
              Modifier.fillMaxSize().graphicsLayer {
                val sheetOpenFrac = if (isInPipMode) 1f else playerSheetProgress.value
                if (!isSheetVisible) {
                  translationY = fullHeightPx + 120f
                  alpha = 0f
                } else {
                  val dragBack =
                    if (
                      !reducedMotion &&
                        showNowPlaying &&
                        !showFocusMode &&
                        predictiveBackProgress > 0f
                    ) {
                      180f * predictiveBackProgress.coerceIn(0f, 1f)
                    } else 0f
                  val subtleScale = 0.96f + (0.04f * sheetOpenFrac)
                  translationY = ((1f - sheetOpenFrac) * fullHeightPx) + dragBack
                  scaleX = subtleScale
                  scaleY = subtleScale
                  transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                  alpha = (sheetOpenFrac / 0.22f).coerceIn(0f, 1f)
                  val shouldRound = !isInPipMode && (sheetOpenFrac < 0.995f || dragBack > 0.5f)
                  if (shouldRound) {
                    val cornerProgress =
                      ((1f - sheetOpenFrac) * 4f + (dragBack / 180f)).coerceIn(0f, 1f)
                    shape =
                      androidx.compose.foundation.shape.RoundedCornerShape(
                        topStart = 28.dp * cornerProgress,
                        topEnd = 28.dp * cornerProgress,
                      )
                    clip = true
                  } else {
                    shape = androidx.compose.ui.graphics.RectangleShape
                    clip = false
                  }
                }
              }
          ) {
            NowPlayingSheetRoute(
              vm = vm,
              isInPipMode = isInPipMode,
              isSheetExpanded = showNowPlaying,
              isSheetVisible = isSheetVisible,
              isSheetSettled = isSheetSettled,
              onEnterPip = onEnterPip,
              onDismiss = { showNowPlaying = false },
              onEnterFocusMode = { showFocusMode = true },
              openTranscriptRequestTick = openTranscriptRequestTick,
              openTranscriptTargetSlug = openTranscriptTargetSlug,
              onOpenSeriesSlug = { slug ->
                showNowPlaying = false
                scope.launch {
                  delay(200L)
                  openSeriesCallback(slug)
                }
              },
              onExploreGenreOrEntity = { value, isGenre ->
                showNowPlaying = false
                clearAllDetails()
                if (isGenre) {
                  vm.selectHomeGenre(value)
                  switchMainTab(0)
                } else {
                  vm.selectSearchLanguage("all")
                  vm.updateSearchQuery(value)
                  vm.submitSearch()
                  switchMainTab(1)
                }
              },
            )
          }
        }
      }

      AnimatedVisibility(
        visible = showFocusMode && hasActiveEpisode,
        enter =
          if (reducedMotion) fadeIn(tween(CadenceMotion.ReducedFadeMs))
          else
            slideInVertically(
              animationSpec = tween(CadenceMotion.TabSwitchMs, easing = CadenceMotion.CrispEase)
            ) {
              16
            } + fadeIn(tween(CadenceMotion.TabSwitchMs, easing = CadenceMotion.CrispEase)),
        exit =
          if (reducedMotion) fadeOut(tween(CadenceMotion.ReducedFadeMs))
          else
            slideOutVertically(
              animationSpec = tween(CadenceMotion.StateMs, easing = CadenceMotion.ExitEase)
            ) {
              16
            } + fadeOut(tween(CadenceMotion.StateMs)),
      ) {
        FocusModeRoute(vm = vm, onExitFocus = { showFocusMode = false })
      }

      AnimatedVisibility(
        visible = authState.status != AuthStatus.SIGNED_OUT && showOnboarding,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(200)),
      ) {
        OnboardingScreen(
          profileName = activeProfile.name,
          initialLanguage = vm.currentOnboardingLanguage(),
          initialThemes = vm.currentOnboardingThemes(),
          initialAttentionMs = vm.currentOnboardingAttentionMs(),
          onComplete = { lang, themes, attMs -> vm.completeOnboarding(lang, themes, attMs) },
          onSkip = { vm.skipOnboarding() },
        )
      }

      AnimatedVisibility(
        visible = authState.status == AuthStatus.SIGNED_OUT,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(220)),
      ) {
        AuthFlowOverlay(
          authState = authState,
          onSignUpWithPassword = vm::signUpWithPassword,
          onSignInWithPassword = vm::signInWithPassword,
          onSendPasswordReset = vm::sendPasswordReset,
          onContinueAsGuest = vm::continueAsGuest,
          onSaveCloudConfig = vm::setCloudBackendConfig,
        )
      }

      if (showMergeLocalDataPrompt) {
        MergeLocalDataSheet(
          isPending = mergeLocalDataPending,
          onMergeLocalIntoCloud = { vm.resolvePostSignInMergeChoice(mergeLocalIntoCloud = true) },
          onReplaceWithCloud = { vm.resolvePostSignInMergeChoice(mergeLocalIntoCloud = false) },
          onDeferChoice = vm::deferPostSignInMergeChoice,
        )
      }

      if (showPasswordResetDialog) {
        SetNewPasswordSheet(
          onUpdatePassword = vm::updatePassword,
          onDismiss = vm::dismissPasswordResetDialog,
        )
      }

      androidx.compose.animation.AnimatedVisibility(
        visible = activeSnackbar != null,
        enter = slideInVertically(OshoMotion.ListSpring) { it } + fadeIn(tween(220)),
        exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(170)),
        modifier =
          Modifier.align(Alignment.BottomCenter).let {
            if (showNowPlaying) it.navigationBarsPadding().padding(bottom = 88.dp)
            else it.padding(bottom = measuredDockHeightDp + 8.dp)
          },
      ) {
        activeSnackbar?.let { msg ->
          OshoUndoSnackbarBanner(
            message = msg.message,
            actionLabel = msg.actionLabel,
            onAction = msg.onAction,
            onDismiss = { snackbarQueue.removeAll { it.id == msg.id } },
          )
        }
      }

      sharedPlaylistPreview?.let { preview ->
        SharedPlaylistPreviewSheet(
          preview = preview,
          onDismiss = vm::dismissSharedPlaylistPreview,
          onPlayTrack = { idx -> vm.playSharedPlaylist(shuffle = false, startIndex = idx) },
          onShufflePlay = { vm.playSharedPlaylist(shuffle = true, startIndex = 0) },
          onSaveToLibrary = vm::saveSharedPlaylistToLibrary,
        )
      }

      shareState?.let { s ->
        OshoShareSheet(
          target = s.target,
          resolvedUrl = s.resolvedUrl,
          isPreparingLink = s.isPreparingLink,
          initialMode = s.initialMode,
          onDismiss = vm::dismissShareSheet,
          onCopiedMessage = vm::showMessage,
        )
      }
    }
  }
}

@Composable
private fun HomeTabRoute(
  vm: MainViewModel,
  scrollToTopTick: Int = 0,
  openWhatsNewTick: Int = 0,
  onOpenSeries: (DiscourseSeries) -> Unit,
  onOpenSearchCategory: (String) -> Unit,
  onSelectMasterTheme: (String) -> Unit,
  onBrowseAllClick: () -> Unit,
) {
  val context = LocalContext.current
  val activity = context as? androidx.activity.ComponentActivity
  val recreateAfterSwitch =
    remember(activity) {
      {
        activity?.viewModelStore?.clear()
        activity?.recreate()
        Unit
      }
    }
  val activeProfile by vm.activeProfile.collectAsStateWithLifecycle()
  val authState by vm.authState.collectAsStateWithLifecycle()
  val profiles by vm.profiles.collectAsStateWithLifecycle()
  val tasteSummary by vm.profileTasteSummary.collectAsStateWithLifecycle()
  val selectedLanguage by vm.selectedLanguage.collectAsStateWithLifecycle()
  val recommendations by vm.recommendations.collectAsStateWithLifecycle()
  val seriesList by vm.seriesList.collectAsStateWithLifecycle()
  val fullSeriesList by vm.fullSeriesList.collectAsStateWithLifecycle()
  val savedSeries by vm.savedSeries.collectAsStateWithLifecycle()
  val savedSlugs by vm.savedSeriesSlugs.collectAsStateWithLifecycle()
  val continueListening by vm.continueListening.collectAsStateWithLifecycle()
  val followedChannels by vm.followedChannels.collectAsStateWithLifecycle()
  val followedChannelIds by vm.followedChannelIds.collectAsStateWithLifecycle()
  val channelFeedItems by vm.channelFeedItems.collectAsStateWithLifecycle()
  val unseenFeedCount by vm.unseenFeedCount.collectAsStateWithLifecycle()
  val dislikedKeys by vm.dislikedKeys.collectAsStateWithLifecycle()
  val offlineMode by vm.offlineMode.collectAsStateWithLifecycle()
  val isRefreshingHome by vm.isRefreshingHome.collectAsStateWithLifecycle()
  val isLoadingMoreHome by vm.isLoadingMoreHome.collectAsStateWithLifecycle()
  val selectedMood by vm.selectedHomeMood.collectAsStateWithLifecycle()
  val selectedHomeGenre by vm.selectedHomeGenre.collectAsStateWithLifecycle()
  val explorationMode by vm.explorationMode.collectAsStateWithLifecycle()
  val genreExploreSeries by vm.genreExploreSeries.collectAsStateWithLifecycle()
  val genreExploreEpisodes by vm.genreExploreEpisodes.collectAsStateWithLifecycle()
  val isLoadingGenreExplore by vm.isLoadingGenreExplore.collectAsStateWithLifecycle()
  val userGenreWeights by vm.userGenreWeights.collectAsStateWithLifecycle()
  val selectedPodcastCategory by vm.selectedPodcastCategory.collectAsStateWithLifecycle()
  val isLoadingYouTubeHomeChip by vm.isLoadingYouTubeHomeChip.collectAsStateWithLifecycle()
  val podcastCategoryResult by vm.podcastCategoryResult.collectAsStateWithLifecycle()
  val isLoadingPodcastCategory by vm.isLoadingPodcastCategory.collectAsStateWithLifecycle()
  val effectiveRecommendations =
    remember(recommendations, selectedPodcastCategory, podcastCategoryResult) {
      val activeCat = selectedPodcastCategory
      val hub = podcastCategoryResult
      if (activeCat != null && hub != null) {
        recommendations.copy(
          trendingPodcasts = hub.episodes.ifEmpty { recommendations.trendingPodcasts },
          personalYouTubeFeed = hub.episodes,
          ytmPodcastShows = hub.shows,
          discoveredShows = hub.shows.ifEmpty { recommendations.discoveredShows },
          podcastCategories = hub.categories.ifEmpty { recommendations.podcastCategories },
          podcastShelves = hub.shelves.ifEmpty { recommendations.podcastShelves },
        )
      } else {
        recommendations
      }
    }
  val settings by vm.settings.collectAsStateWithLifecycle()
  val listenLaterTracks by vm.listenLaterTracks.collectAsStateWithLifecycle()
  val listenLaterSlugs by vm.listenLaterSlugs.collectAsStateWithLifecycle()
  var showAppSettingsSheet by remember { mutableStateOf(false) }
  val onOpenAppSettingsCb = remember<() -> Unit> { { showAppSettingsSheet = true } }
  val onPlayEpisodeDirectCb =
    remember<(DiscourseEpisode) -> Unit>(vm) {
      { ep -> vm.playOrToggleEpisodeDirect(ep, openVideoMode = false) }
    }
  val onPlayEpisodeVideoDirectCb =
    remember<(DiscourseEpisode) -> Unit>(vm) {
      { ep -> vm.playOrToggleEpisodeDirect(ep, openVideoMode = true) }
    }
  val onRetryHomeCb =
    remember<() -> Unit>(vm, selectedLanguage) { { vm.loadHome(selectedLanguage) } }
  val onRefreshChannelFeedCb =
    remember<() -> Unit>(vm) { { vm.refreshChannelFeed(silent = false) } }
  val onDismissRecCb =
    remember<(String, String) -> Unit>(vm) { { k, t -> vm.dismissRecommendation(k, t) } }
  val onShareEpCb = remember<(DiscourseEpisode) -> Unit>(vm) { { ep -> vm.openShareEpisode(ep) } }
  val onOpenProfileSheetCb = remember<() -> Unit>(vm) { { vm.refreshProfileTasteSummary() } }
  val onSwitchProfileCb =
    remember<(String) -> Unit>(vm, recreateAfterSwitch) {
      { id -> vm.switchProfile(id, recreateAfterSwitch) }
    }
  val onCreateProfileCb =
    remember<(String) -> Unit>(vm, recreateAfterSwitch) {
      { name -> vm.createProfileAndSwitch(name, recreateAfterSwitch) }
    }
  val onDeleteProfileCb =
    remember<(String) -> Unit>(vm, recreateAfterSwitch) {
      { id -> vm.deleteProfile(id, recreateAfterSwitch) }
    }
  val onTuneTasteSeedsCb = remember<() -> Unit>(vm) { { vm.openOnboardingManually() } }
  val onExportTasteSnapshotCb = remember<() -> Unit>(vm) { { vm.exportTasteSnapshot() } }
  val isLoadingHome by vm.isLoadingHome.collectAsStateWithLifecycle()
  val homeError by vm.homeError.collectAsStateWithLifecycle()
  val previewPair by
    remember(vm) {
        vm.playerController.uiState
          .map { it.previewEpisodeSlug to it.isPreviewPlaying }
          .distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialValue = null to false)
  val playbackState by
    remember(vm) {
        vm.playerController.uiState
          .map { Triple(it.currentEpisode?.slug, it.currentEpisode?.seriesSlug, it.isPlaying) }
          .distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialValue = Triple(null, null, false))

  HomeScreen(
    selectedLanguage = selectedLanguage,
    recommendations = effectiveRecommendations,
    seriesList = seriesList,
    fullCatalogList = fullSeriesList.ifEmpty { seriesList },
    savedSeries = savedSeries,
    savedSlugs = savedSlugs,
    continueListening = continueListening,
    listenLaterTracks = listenLaterTracks,
    listenLaterSlugs = listenLaterSlugs,
    followedChannels = followedChannels,
    followedChannelIds = followedChannelIds,
    channelFeedItems = channelFeedItems,
    unseenFeedCount = unseenFeedCount,
    dislikedKeys = dislikedKeys,
    offlineMode = offlineMode,
    isRefreshing = isRefreshingHome,
    selectedMood = selectedMood,
    scrollToTopTick = scrollToTopTick,
    openWhatsNewTick = openWhatsNewTick,
    previewEpisodeSlug = previewPair.first,
    isPreviewPlaying = previewPair.second,
    activeEpisodeSlug = playbackState.first,
    activeSeriesSlug = playbackState.second,
    isPlayerPlaying = playbackState.third,
    playbackTicks = vm.playerController.playbackTicks,
    isLoading = isLoadingHome,
    isLoadingMoreFeed = isLoadingMoreHome,
    error = homeError,
    onSelectLanguage = vm::selectLanguage,
    onRetry = onRetryHomeCb,
    onRefreshHome = vm::refreshHome,
    onLoadMoreFeed = vm::loadMoreHomeFeed,
    onSelectMood = vm::selectHomeMood,
    onToggleOfflineMode = vm::setOfflineMode,
    onMarkWhatsNewSeen = vm::markWhatsNewSeen,
    onRefreshChannelFeed = onRefreshChannelFeedCb,
    onDismissRecommendation = onDismissRecCb,
    onPlayMix = vm::playMadeForYouMix,
    onOpenMixDetail = vm::openMixDetail,
    onAddToQueueNext = vm::addToQueueNextWithToast,
    onToggleListenLater = vm::toggleListenLater,
    onOpenSeries = onOpenSeries,
    onPlaySeriesDirect = vm::playSeriesDirect,
    onPlayEpisodeDirect = onPlayEpisodeDirectCb,
    onPlayEpisodeVideoDirect = onPlayEpisodeVideoDirectCb,
    onTogglePlayPause = vm.playerController::togglePlayPause,
    onTogglePreview = vm.playerController::togglePreviewClip,
    onToggleSaveSeries = vm::toggleSaveSeries,
    onToggleFollowChannel = vm::toggleFollowChannel,
    onResumeProgress = vm::resumeFromProgress,
    onOpenSearchCategory = onOpenSearchCategory,
    onSelectMasterTheme = onSelectMasterTheme,
    onBrowseAllClick = onBrowseAllClick,
    activeProfile = activeProfile,
    profiles = profiles,
    tasteSummary = tasteSummary,
    onOpenProfileSheet = onOpenProfileSheetCb,
    onSwitchProfile = onSwitchProfileCb,
    onCreateProfile = onCreateProfileCb,
    onDeleteProfile = onDeleteProfileCb,
    onTuneTasteSeeds = onTuneTasteSeedsCb,
    onExportTasteSnapshot = onExportTasteSnapshotCb,
    onImportTasteSnapshot = vm::importTasteSnapshot,
    onExplainPick = vm::explainPick,
    onPrewarmEpisodes = vm::prewarmVisibleEpisodes,
    selectedHomeGenre = selectedHomeGenre,
    explorationMode = explorationMode,
    genreExploreSeries = genreExploreSeries,
    genreExploreEpisodes = genreExploreEpisodes,
    isLoadingGenreExplore = isLoadingGenreExplore,
    userGenreWeights = userGenreWeights,
    onSelectHomeGenre = vm::selectHomeGenre,
    onSetGenrePreference = vm::setGenrePreference,
    onSetExplorationMode = vm::setExplorationMode,
    onResumeRoutinePlaylist = vm::resumeRoutinePlaylist,
    onSendFeedbackMoreLikeThis = vm::sendRecommendationFeedback,
    onOpenAppSettings = onOpenAppSettingsCb,
    authState = authState,
    onTriggerManualSync = vm::triggerManualSync,
    onOpenSignIn = vm::openSignInFromGuest,
    onSignOutCloud = vm::signOutFromCloud,
    onShareSeries = vm::openShareSeries,
    onShareEpisode = onShareEpCb,
    onShareMix = vm::openShareMix,
    onSaveCloudConfig = vm::setCloudBackendConfig,
    onNotifyCloudSettingsChanged = vm::notifySettingsChanged,
    selectedPodcastCategory = selectedPodcastCategory,
    isLoadingPodcastCategory = isLoadingPodcastCategory,
    onSelectPodcastCategory = vm::selectPodcastCategory,
    isLoadingYouTubeHomeChip = isLoadingYouTubeHomeChip,
    onSelectYouTubeHomeChip = vm::selectYouTubeHomeChip,
  )
  if (showAppSettingsSheet) {
    val streamCacheBytes by vm.streamCacheBytes.collectAsStateWithLifecycle()
    val downloads by vm.allDownloads.collectAsStateWithLifecycle()
    com.oshostream.app.ui.screens.OshoAppSettingsSheet(
      settings = settings,
      streamCacheMb = streamCacheBytes / (1024f * 1024f),
      downloadsTotalMb = downloads.sumOf { it.fileSizeBytes } / (1024f * 1024f),
      explorationMode = explorationMode,
      onUpdateSettings = vm::updateSetting,
      onSetExplorationMode = vm::setExplorationMode,
      onClearStreamCache = vm::clearStreamCache,
      onExportNotes = {
        showAppSettingsSheet = false
        vm.exportBookmarksAndProgress()
      },
      onRetakeOnboarding = {
        showAppSettingsSheet = false
        vm.openOnboardingManually()
      },
      onExportBackupUri = vm::exportFullBackupToUri,
      onRestoreBackupOrOpmlUri = vm::importBackupOrOpmlFromUri,
      onLinkYouTubeAccount = vm::linkYouTubeAccount,
      onDisconnectYouTubeAccount = vm::disconnectYouTubeAccount,
      onSyncYouTubeLibrary = vm::syncYouTubeLibraryNow,
      onDismiss = { showAppSettingsSheet = false },
    )
  }
}

@Composable
private fun SearchTabRoute(
  vm: MainViewModel,
  searchFocusTick: Int = 0,
  onOpenSeries: (DiscourseSeries) -> Unit,
  onBrowseCatalogClick: () -> Unit,
) {
  val query by vm.searchQuery.collectAsStateWithLifecycle()
  val searchSuggestions by vm.searchSuggestions.collectAsStateWithLifecycle()
  val searchLanguage by vm.searchLanguage.collectAsStateWithLifecycle()
  val results by vm.searchResults.collectAsStateWithLifecycle()
  val youtubeSearchItems by vm.youtubeSearchItems.collectAsStateWithLifecycle()
  val cadenceLibraryMatches by vm.cadenceLibraryMatches.collectAsStateWithLifecycle()
  val searchOptions by vm.searchOptions.collectAsStateWithLifecycle()
  val searchSpokenOnly by vm.searchSpokenOnly.collectAsStateWithLifecycle()
  val searchSpellCorrection by vm.searchSpellCorrection.collectAsStateWithLifecycle()
  val isLoadingMoreSearch by vm.isLoadingMoreSearch.collectAsStateWithLifecycle()
  val hasMoreSearchResults by vm.hasMoreSearchResults.collectAsStateWithLifecycle()
  val quoteResults by vm.quoteResults.collectAsStateWithLifecycle()
  val allSeries by vm.seriesList.collectAsStateWithLifecycle()
  val fullSeriesList by vm.fullSeriesList.collectAsStateWithLifecycle()
  val searchHistory by vm.searchHistory.collectAsStateWithLifecycle()
  val followedChannels by vm.followedChannels.collectAsStateWithLifecycle()
  val followedChannelIds by vm.followedChannelIds.collectAsStateWithLifecycle()
  val savedSlugs by vm.savedSeriesSlugs.collectAsStateWithLifecycle()
  val isSearching by vm.isSearching.collectAsStateWithLifecycle()
  val searchError by vm.searchError.collectAsStateWithLifecycle()
  val downloads by vm.allDownloads.collectAsStateWithLifecycle()
  val listenLaterTracks by vm.listenLaterTracks.collectAsStateWithLifecycle()
  val listenLaterSlugs by vm.listenLaterSlugs.collectAsStateWithLifecycle()
  val downloadedSeriesSlugs = remember(downloads) { downloads.map { it.seriesSlug }.toSet() }
  val searchDownloadedOnly by vm.searchDownloadedOnly.collectAsStateWithLifecycle()
  val searchLengthFilter by vm.searchLengthFilter.collectAsStateWithLifecycle()
  val pinnedSearches by vm.pinnedSearches.collectAsStateWithLifecycle()
  val pastedLinkTarget by vm.pastedLinkTarget.collectAsStateWithLifecycle()
  val recentSearchEntities by vm.recentSearchEntities.collectAsStateWithLifecycle()
  val searchRecSlice by
    remember(vm) {
        vm.recommendations
          .map { rec ->
            val seriesBuckets =
              listOf(
                rec.ytmPodcastShows,
                rec.audiobookPicks,
                rec.deepDives,
                rec.quickListens,
                rec.becauseSeries,
                rec.bestOshoCollections,
              )
            val mergedSeries =
              buildList {
                  val maxLen = seriesBuckets.maxOfOrNull { it.size } ?: 0
                  for (i in 0 until maxLen) {
                    for (b in seriesBuckets) {
                      if (i < b.size) add(b[i])
                    }
                  }
                }
                .distinctBy { it.slug }
            val previewBuckets =
              listOf(
                rec.personalYouTubeFeed,
                rec.trendingPodcasts,
                rec.channelEpisodes,
                rec.previewCards.map { it.episode },
                rec.standoutOshoEpisodes,
              )
            val mergedPreviews =
              buildList {
                  val maxLen = previewBuckets.maxOfOrNull { it.size } ?: 0
                  for (i in 0 until maxLen) {
                    for (b in previewBuckets) {
                      if (i < b.size) add(b[i])
                    }
                  }
                }
                .distinctBy { it.slug }
                .filter { !it.imageUrl.isNullOrBlank() }
            Triple(rec.channelPicks, mergedSeries, mergedPreviews)
          }
          .distinctUntilChanged()
          .flowOn(Dispatchers.Default)
      }
      .collectAsStateWithLifecycle(initialValue = Triple(emptyList(), emptyList(), emptyList()))
  val searchProfileTasteSummary by vm.profileTasteSummary.collectAsStateWithLifecycle()
  val searchDislikedKeys by vm.dislikedKeys.collectAsStateWithLifecycle()
  val searchGenreWeights by vm.userGenreWeights.collectAsStateWithLifecycle()
  val searchCompletedCount by
    remember(vm) {
        vm.allProgressMap
          .map { m -> m.values.count { it.isCompleted } }
          .distinctUntilChanged()
          .flowOn(Dispatchers.Default)
      }
      .collectAsStateWithLifecycle(initialValue = 0)
  val searchPersonalizationCtx =
    remember(
      searchRecSlice,
      searchProfileTasteSummary,
      searchDislikedKeys,
      searchGenreWeights,
      searchCompletedCount,
      followedChannelIds,
    ) {
      vm.buildCurrentPersonalizationContext()
    }
  val channelPicks =
    remember(searchRecSlice.first, searchPersonalizationCtx) {
      searchRecSlice.first.filterNot {
        com.oshostream.app.data.local.HomeScoringRanker.isSeriesExcluded(
          it,
          searchPersonalizationCtx,
          allowCompletedBooksFallback = true,
        )
      }
    }
  val recommendedSeries =
    remember(searchRecSlice.second, searchPersonalizationCtx) {
      val merged = searchRecSlice.second
      merged
        .filterNot {
          com.oshostream.app.data.local.HomeScoringRanker.isSeriesExcluded(
            it,
            searchPersonalizationCtx,
            allowCompletedBooksFallback = false,
          )
        }
        .ifEmpty {
          merged.filterNot {
            com.oshostream.app.data.local.HomeScoringRanker.isSeriesExcluded(
              it,
              searchPersonalizationCtx,
              allowCompletedBooksFallback = true,
            )
          }
        }
    }
  val previewCandidates =
    remember(searchRecSlice.third, searchPersonalizationCtx) {
      val merged = searchRecSlice.third
      merged
        .filterNot {
          com.oshostream.app.data.local.HomeScoringRanker.isEpisodeExcluded(
            it,
            searchPersonalizationCtx,
            allowCompletedFallback = false,
          )
        }
        .ifEmpty {
          merged.filterNot {
            com.oshostream.app.data.local.HomeScoringRanker.isEpisodeExcluded(
              it,
              searchPersonalizationCtx,
              allowCompletedFallback = true,
            )
          }
        }
        .take(8)
    }
  val playbackState by
    remember(vm) {
        vm.playerController.uiState
          .map { Triple(it.currentEpisode?.slug, it.currentEpisode?.seriesSlug, it.isPlaying) }
          .distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialValue = Triple(null, null, false))
  val previewState by
    remember(vm) {
        vm.playerController.uiState
          .map { it.previewEpisodeSlug to it.isPreviewPlaying }
          .distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialValue = null to false)
  val tasteSummary by vm.profileTasteSummary.collectAsStateWithLifecycle()
  val genreExploreSeries by vm.genreExploreSeries.collectAsStateWithLifecycle()
  val genreExploreEpisodes by vm.genreExploreEpisodes.collectAsStateWithLifecycle()
  val isLoadingGenreExplore by vm.isLoadingGenreExplore.collectAsStateWithLifecycle()

  SearchScreen(
    query = query,
    searchSuggestions = searchSuggestions,
    searchLanguage = searchLanguage,
    results = results,
    youtubeSearchItems = youtubeSearchItems,
    cadenceLibraryMatches = cadenceLibraryMatches,
    searchOptions = searchOptions,
    searchSpokenOnly = searchSpokenOnly,
    searchSpellCorrection = searchSpellCorrection,
    isLoadingMoreSearch = isLoadingMoreSearch,
    hasMoreSearchResults = hasMoreSearchResults,
    quoteResults = quoteResults,
    allSeries = fullSeriesList.ifEmpty { allSeries },
    searchHistory = searchHistory,
    followedChannels = followedChannels,
    followedChannelIds = followedChannelIds,
    savedSlugs = savedSlugs,
    isSearching = isSearching,
    channelPicks = channelPicks,
    recommendedSeries = recommendedSeries,
    downloadedSeriesSlugs = downloadedSeriesSlugs,
    searchDownloadedOnly = searchDownloadedOnly,
    searchLengthFilter = searchLengthFilter,
    pinnedSearches = pinnedSearches,
    personalizedThemes = tasteSummary.topThemes,
    pastedLinkTarget = pastedLinkTarget,
    searchFocusTick = searchFocusTick,
    activeEpisodeSlug = playbackState.first,
    activeSeriesSlug = playbackState.second,
    isPlayerPlaying = playbackState.third,
    resolveChannelAvatar = vm::cachedChannelAvatar,
    onQueryChange = vm::updateSearchQuery,
    onClearSearch = vm::clearSearch,
    onSubmitSearch = { vm.submitSearch() },
    onSelectLanguage = vm::selectSearchLanguage,
    onToggleDownloadedOnly = vm::setSearchDownloadedOnly,
    onSelectLengthFilter = vm::setSearchLengthFilter,
    onTogglePinSearch = vm::togglePinSearchQuery,
    onBrowseCategorySearch = vm::browseCategorySearch,
    onDeleteHistory = vm::deleteSearchHistory,
    onClearAllHistory = vm::clearAllSearchHistory,
    onToggleSaveSeries = vm::toggleSaveSeries,
    onToggleFollowChannel = vm::toggleFollowChannel,
    onOpenSeries = onOpenSeries,
    onPlaySeriesDirect = vm::playSeriesDirect,
    onTogglePlayPause = vm.playerController::togglePlayPause,
    onPlayQuoteHit = vm::playFromQuoteHit,
    onBrowseCatalogClick = onBrowseCatalogClick,
    onPrewarmSearchResults = vm::prewarmSearchSeries,
    genreExploreSeries = genreExploreSeries,
    genreExploreEpisodes = genreExploreEpisodes,
    isLoadingGenreExplore = isLoadingGenreExplore,
    onExploreGenre = vm::loadGenreExploreItems,
    onPlayEpisodeDirect = { ep ->
      vm.recordSearchEngagement()
      vm.playOrToggleEpisodeDirect(ep)
    },
    onRecordSearchEngagement = vm::recordSearchEngagement,
    recentSearchEntities = recentSearchEntities,
    previewCandidates = previewCandidates,
    activePreviewSlug = previewState.first,
    isPreviewPlaying = previewState.second,
    onRecordSearchEntityHit = vm::recordSearchEntityHit,
    onRemoveRecentEntity = vm::removeRecentSearchEntity,
    onTogglePreviewClip = vm::toggleSearchPreviewClip,
    onExplainSearchMatch = vm::explainSearchMatch,
    onAddSeriesToQueueNext = vm::addSearchSeriesToQueueNext,
    onDismissRecommendation = vm::dismissRecommendation,
    onShareSeries = vm::openShareSeries,
    onUpdateSearchOptions = vm::updateSearchOptions,
    onToggleSearchSpokenOnly = vm::toggleSearchSpokenOnly,
    onResetYouTubeSearchFilters = vm::resetYouTubeSearchFilters,
    onReplaceQueryAndSuggest = vm::replaceSearchQueryAndSuggest,
    onApplyQueryAndSubmit = vm::applySearchQueryAndSubmit,
    onPlaySearchEpisode = vm::playSearchEpisode,
    onEnqueueEpisodeNext = vm::addToQueueNextWithToast,
    onLoadMoreSearchResults = vm::loadMoreSearchResults,
    searchError = searchError,
    personalizationCtx = searchPersonalizationCtx,
  )
}

@Composable
private fun LibraryTabRoute(
  vm: MainViewModel,
  scrollToTopTick: Int = 0,
  onOpenSeries: (DiscourseSeries) -> Unit,
) {
  LaunchedEffect(Unit) { vm.refreshCacheSize() }
  val continueListening by vm.continueListening.collectAsStateWithLifecycle()
  val savedSeries by vm.savedSeries.collectAsStateWithLifecycle()
  val followedChannels by vm.followedChannels.collectAsStateWithLifecycle()
  val customPlaylists by vm.customPlaylists.collectAsStateWithLifecycle()
  val appSettings by vm.settings.collectAsStateWithLifecycle()
  val allPlaylistTracks by vm.allPlaylistTracks.collectAsStateWithLifecycle()
  val pinnedItemKeys by vm.pinnedItemKeys.collectAsStateWithLifecycle()
  val downloads by vm.allDownloads.collectAsStateWithLifecycle()
  val listenLaterTracks by vm.listenLaterTracks.collectAsStateWithLifecycle()
  val listenLaterSlugs by vm.listenLaterSlugs.collectAsStateWithLifecycle()
  val downloadProgress by vm.downloadHelper.downloadProgress.collectAsStateWithLifecycle()
  val bookmarks by vm.allBookmarks.collectAsStateWithLifecycle()
  val stats by
    remember(vm) { vm.recommendations.map { it.stats }.distinctUntilChanged() }
      .collectAsStateWithLifecycle(initialValue = ListeningStats())
  val streamCacheBytes by vm.streamCacheBytes.collectAsStateWithLifecycle()
  val settings by vm.settings.collectAsStateWithLifecycle()
  val libraryTabKey by vm.libraryTabKey.collectAsStateWithLifecycle()
  val libraryGridView by vm.libraryGridView.collectAsStateWithLifecycle()
  val librarySortKey by vm.librarySortKey.collectAsStateWithLifecycle()
  val playbackState by
    remember(vm) {
        vm.playerController.uiState
          .map { Triple(it.currentEpisode?.slug, it.currentEpisode?.seriesSlug, it.isPlaying) }
          .distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialValue = Triple(null, null, false))

  val tasteSummary by vm.profileTasteSummary.collectAsStateWithLifecycle()
  val recommendations by vm.recommendations.collectAsStateWithLifecycle()
  val userGenreWeights by vm.userGenreWeights.collectAsStateWithLifecycle()
  val explorationMode by vm.explorationMode.collectAsStateWithLifecycle()

  LibraryScreen(
    continueListening = continueListening,
    savedSeries = savedSeries,
    followedChannels = followedChannels,
    customPlaylists = customPlaylists,
    allPlaylistTracks = allPlaylistTracks,
    pinnedItemKeys = pinnedItemKeys,
    downloads = downloads,
    downloadProgressMap = downloadProgress,
    bookmarks = bookmarks,
    stats = stats,
    streamCacheBytes = streamCacheBytes,
    trimmedSilenceMinutes = tasteSummary.trimmedSilenceMin,
    settings = settings,
    selectedTabKey = libraryTabKey,
    isGridView = libraryGridView,
    sortKey = librarySortKey,
    scrollToTopTick = scrollToTopTick,
    activeEpisodeSlug = playbackState.first,
    activeSeriesSlug = playbackState.second,
    isPlayerPlaying = playbackState.third,
    playbackTicks = vm.playerController.playbackTicks,
    onSelectTabKey = vm::setLibraryTab,
    onToggleGridView = vm::toggleLibraryGridView,
    onSelectSortKey = vm::setLibrarySortMode,
    onTogglePinItem = vm::togglePinLibraryItem,
    onOpenPlaylist = vm::openPlaylistDetail,
    onCreatePlaylist = { name, desc, starterMode ->
      vm.createCustomPlaylist(
        name = name,
        description = desc,
        initialEpisode = null,
        openAfterCreate = true,
        starterMode = starterMode,
      )
    },
    onUpdatePlaylistDetails = vm::updatePlaylistDetails,
    onDuplicatePlaylist = vm::duplicatePlaylist,
    onDownloadAllInPlaylist = vm::downloadAllInPlaylist,
    onDeletePlaylist = vm::deleteCustomPlaylist,
    onPlayPlaylist = { pid, shuf -> vm.playCustomPlaylist(pid, shuf, 0) },
    onArchiveStaleProgress = { vm.archiveStaleUnfinishedProgress(21) },
    onAddToQueueNext = vm::addToQueueNextWithToast,
    onResumeProgress = vm::resumeFromProgress,
    onTogglePlayPause = vm.playerController::togglePlayPause,
    onRemoveProgress = vm::removeProgress,
    onMarkProgressCompleted = vm::markProgressCompleted,
    onOpenSeries = onOpenSeries,
    onPlaySeriesDirect = vm::playSeriesDirect,
    onDownloadNextForSeries = vm::downloadNextForSeries,
    onUnsaveSeries = vm::toggleSaveSeries,
    onToggleFollowChannel = vm::toggleFollowChannel,
    onPlayDownload = { vm.playerController.playEpisode(it) },
    onPlayOfflineAll = vm::playOfflineDownloads,
    onCleanupCompletedDownloads = vm::cleanupCompletedDownloads,
    onDeleteDownload = vm.downloadHelper::deleteDownload,
    onDeleteSeriesDownloads = vm::deleteSeriesDownloads,
    onCancelDownload = vm.downloadHelper::cancelDownload,
    onPlayBookmark = vm::playFromBookmark,
    onEditBookmarkNote = vm::editBookmarkNote,
    onDeleteBookmark = { id ->
      val target = bookmarks.firstOrNull { it.id == id }
      if (target != null) vm.deleteBookmarkWithUndo(target)
      else vm.playerController.deleteBookmark(id)
    },
    onClearStreamCache = vm::clearStreamCache,
    onExportNotes = vm::exportBookmarksAndProgress,
    onSubscribePodcastRssOrOpml = vm::subscribePodcastRssOrOpml,
    onCancelAllDownloads = vm::cancelAllDownloads,
    onUpdateSettings = vm::updateSetting,
    genreDistribution = recommendations.genreDistribution,
    userGenreWeights = userGenreWeights,
    explorationMode = explorationMode,
    routinePlaylists = recommendations.routinePlaylists,
    onSetGenrePreference = vm::setGenrePreference,
    onSetExplorationMode = vm::setExplorationMode,
    onResumeRoutinePlaylist = vm::resumeRoutinePlaylist,
    onTuneTasteSeeds = { vm.openOnboardingManually() },
    onExportBackupUri = vm::exportFullBackupToUri,
    onRestoreBackupOrOpmlUri = vm::importBackupOrOpmlFromUri,
    onLinkYouTubeAccount = vm::linkYouTubeAccount,
    onDisconnectYouTubeAccount = vm::disconnectYouTubeAccount,
    onSyncYouTubeLibrary = vm::syncYouTubeLibraryNow,
    onShareSeries = vm::openShareSeries,
    onSharePlaylist = vm::openSharePlaylist,
    onShareBookmarkQuote = { bm ->
      vm.openShareQuote(
        quote = bm.note,
        episodeSlug = bm.episodeSlug,
        episodeTitle = bm.episodeTitle,
        seriesTitle = bm.seriesTitle,
        timestampMs = bm.timestampMs,
      )
    },
  )
}

@Composable
private fun SeriesDetailRoute(
  vm: MainViewModel,
  activeSeriesSlug: String?,
  onBack: () -> Unit,
  onOpenSeriesSlug: (String) -> Unit,
  onCreatorClick: (String) -> Unit = {},
  onGenreTagClick: (String) -> Unit = {},
) {
  val seriesDetail by vm.seriesDetail.collectAsStateWithLifecycle()
  val seededSeries by vm.seededSeries.collectAsStateWithLifecycle()
  val isLoadingSeries by vm.isLoadingSeries.collectAsStateWithLifecycle()
  val isSyncingDelta by vm.isSyncingSeriesDelta.collectAsStateWithLifecycle()
  val isLoadingMoreEpisodes by vm.isLoadingMoreEpisodes.collectAsStateWithLifecycle()
  val channelSearchResults by vm.channelSearchResults.collectAsStateWithLifecycle()
  val isSearchingChannel by vm.isSearchingChannel.collectAsStateWithLifecycle()
  val seriesError by vm.seriesError.collectAsStateWithLifecycle()
  val progressMap by vm.allProgressMap.collectAsStateWithLifecycle()
  val downloadsMap by vm.downloadsMap.collectAsStateWithLifecycle()
  val downloadProgress by vm.downloadHelper.downloadProgress.collectAsStateWithLifecycle()
  val savedSlugs by vm.savedSeriesSlugs.collectAsStateWithLifecycle()
  val followedChannelIds by vm.followedChannelIds.collectAsStateWithLifecycle()
  val customPlaylists by vm.customPlaylists.collectAsStateWithLifecycle()
  val listenLaterSlugs by vm.listenLaterSlugs.collectAsStateWithLifecycle()
  val bookmarks by vm.allBookmarks.collectAsStateWithLifecycle()
  val hasActiveEpisode by
    remember(vm) {
        vm.playerController.uiState.map { it.currentEpisode != null }.distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialValue = false)
  val appSettings by vm.settings.collectAsStateWithLifecycle()
  val prefsMap by vm.seriesPlaybackPrefsMap.collectAsStateWithLifecycle()
  val relatedRecKeys by
    remember(vm) {
        vm.recommendations
          .map { Triple(it.channelPicks, it.bestOshoCollections, it.audiobookPicks) }
          .distinctUntilChanged()
          .flowOn(Dispatchers.Default)
      }
      .collectAsStateWithLifecycle(initialValue = Triple(emptyList(), emptyList(), emptyList()))
  val relatedSeries by
    produceState<List<DiscourseSeries>>(
      initialValue = emptyList(),
      seriesDetail?.series?.slug,
      relatedRecKeys,
    ) {
      val target = seriesDetail?.series
      value =
        if (target != null) {
          withContext(Dispatchers.Default) { vm.loadRelatedForSeries(target) }
        } else {
          emptyList()
        }
    }
  val playingMeta by
    remember(vm) {
        vm.playerController.uiState
          .map { it.currentEpisode?.slug to it.isPlaying }
          .distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialValue = null to false)

  SeriesDetailScreen(
    detail = seriesDetail,
    seedSeries = seededSeries?.takeIf { it.slug == activeSeriesSlug },
    activeSeriesSlug = activeSeriesSlug.orEmpty(),
    isLoading = isLoadingSeries,
    isSyncingDelta = isSyncingDelta,
    isLoadingMore = isLoadingMoreEpisodes,
    channelSearchResults = channelSearchResults,
    isSearchingChannel = isSearchingChannel,
    error = seriesError,
    currentEpisodeSlug = playingMeta.first,
    isPlayingCurrent = playingMeta.second,
    isSeriesSaved = activeSeriesSlug != null && savedSlugs.contains(activeSeriesSlug),
    isChannelFollowed =
      seriesDetail?.series?.let { s ->
        val chId = s.channelId ?: s.slug.removePrefix("ytch:")
        followedChannelIds.contains(chId)
      } ?: false,
    progressMap = progressMap,
    downloadsMap = downloadsMap,
    downloadProgressMap = downloadProgress,
    customPlaylists = customPlaylists,
    listenLaterSlugs = listenLaterSlugs,
    bookmarks = bookmarks,
    bottomBarClearance = LocalBottomDockInset.current + CadenceTheme.spacing.bottomBreathingRoom,
    seriesPrefs = activeSeriesSlug?.let { prefsMap[it] },
    relatedSeries = relatedSeries,
    playbackTicks = vm.playerController.playbackTicks,
    onBack = onBack,
    onRetry = { activeSeriesSlug?.let { vm.openSeries(it) } },
    onTogglePlayPause = vm.playerController::togglePlayPause,
    onPlayEpisode = { ep, queue ->
      if (ep.slug == vm.playerController.uiState.value.currentEpisode?.slug) {
        vm.playerController.togglePlayPause()
      } else {
        vm.playerController.playEpisode(
          episode = ep,
          queue = queue,
          sourceSlug = seriesDetail?.series?.slug,
          hasMoreInSource = seriesDetail?.hasMoreEpisodes,
        )
      }
    },
    onPlayEpisodeAtTimestamp = { ep, queue, ms ->
      if (ep.slug == vm.playerController.uiState.value.currentEpisode?.slug) {
        vm.playerController.seekTo(ms)
      } else {
        vm.playerController.playEpisode(
          episode = ep.copy(startPositionMs = ms),
          queue = queue,
          sourceSlug = seriesDetail?.series?.slug,
          hasMoreInSource = seriesDetail?.hasMoreEpisodes,
        )
      }
    },
    onPlayBookmark = { bm ->
      vm.playFromBookmark(bm, seriesDetail?.series?.slug ?: activeSeriesSlug.orEmpty())
    },
    onToggleListenLater = vm::toggleListenLater,
    onShufflePlay = { queue ->
      val shuffled =
        queue.shuffled().take(com.oshostream.app.player.QueueShaper.MAX_TOTAL_QUEUE_SIZE)
      if (shuffled.isNotEmpty()) {
        vm.playerController.playEpisode(
          episode = shuffled.first(),
          queue = shuffled,
          sourceSlug = "shuffle:${seriesDetail?.series?.slug ?: "series"}",
          hasMoreInSource = false,
        )
      }
    },
    onOpenSeriesPlaylist = { pl -> onOpenSeriesSlug(pl.slug) },
    onCreatorClick = onCreatorClick,
    onToggleDownload = { ep ->
      if (downloadsMap.containsKey(ep.slug)) {
        vm.downloadHelper.deleteDownload(ep.slug)
      } else {
        vm.downloadHelper.startDownload(ep)
      }
    },
    onCancelDownload = { ep -> vm.downloadHelper.cancelDownload(ep.slug) },
    onLoadMoreEpisodes = vm::loadMoreSeriesEpisodes,
    onLoadAllEpisodes = vm::loadAllSeriesEpisodes,
    onDownloadNextFive = { episodes -> vm.downloadNextBatch(episodes, 5) },
    onDownloadSelected = { episodes -> episodes.forEach { vm.downloadHelper.startDownload(it) } },
    onAddEpisodesToPlaylist = vm::addEpisodesToPlaylist,
    onCreatePlaylistWithEpisodes = { name, ep -> vm.createCustomPlaylist(name, "", ep) },
    onUpdateSeriesPrefs = { transform ->
      activeSeriesSlug?.let { slug -> vm.updateSeriesPlaybackPrefs(slug, transform) }
    },
    onMarkEpisodesPlayedBulk = vm::markEpisodesPlayedBulk,
    onToggleSaveSeries = vm::toggleSaveSeries,
    onToggleFollowChannel = vm::toggleFollowChannel,
    onPlayNextInQueue = vm::addToQueueNextWithToast,
    onMarkEpisodePlayed = vm::markEpisodePlayed,
    onPrewarmEpisodes = vm::prewarmVisibleEpisodes,
    onPrewarmEpisodePress = vm::prewarmEpisodeOnPressDown,
    onChannelSearchQuery = vm::searchActiveChannel,
    onGenreTagClick = onGenreTagClick,
    onShareSeries = vm::openShareSeries,
    onShareEpisode = { ep -> vm.openShareEpisode(ep) },
  )
}

@Composable
private fun PlaylistDetailRoute(
  vm: MainViewModel,
  playlistId: String?,
  onOpenSeries: (DiscourseSeries) -> Unit,
) {
  val pid = playlistId ?: return
  val customPlaylists by vm.customPlaylists.collectAsStateWithLifecycle()
  val allPlaylistTracks by vm.allPlaylistTracks.collectAsStateWithLifecycle()
  val pinnedItemKeys by vm.pinnedItemKeys.collectAsStateWithLifecycle()
  val allProgressMap by vm.allProgressMap.collectAsStateWithLifecycle()
  val downloadsMap by vm.downloadsMap.collectAsStateWithLifecycle()
  val standoutOshoEpisodes by
    remember(vm) {
        vm.recommendations
          .map { it.standoutOshoEpisodes.take(24) }
          .distinctUntilChanged()
          .flowOn(Dispatchers.Default)
      }
      .collectAsStateWithLifecycle(initialValue = emptyList())
  val continueListening by vm.continueListening.collectAsStateWithLifecycle()
  val downloads by vm.allDownloads.collectAsStateWithLifecycle()
  val listenLaterTracks by vm.listenLaterTracks.collectAsStateWithLifecycle()
  val listenLaterSlugs by vm.listenLaterSlugs.collectAsStateWithLifecycle()
  val playingTuple by
    remember(vm) {
        vm.playerController.uiState
          .map {
            Triple(
              it.currentEpisode?.slug,
              it.queueSourceSlug ?: it.currentEpisode?.seriesSlug,
              it.isPlaying,
            )
          }
          .distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialValue = Triple(null, null, false))

  val playlist =
    remember(customPlaylists, pid) { customPlaylists.firstOrNull { it.playlistId == pid } }
  val orderedTracks by
    produceState(initialValue = emptyList(), allPlaylistTracks, playlist, pid) {
      value =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
          val raw = allPlaylistTracks.filter { it.playlistId == pid }
          vm.sortPlaylistTracks(raw, playlist?.sortOrderMode ?: "custom")
        }
    }
  val recommendedForPlaylist by
    produceState(
      initialValue = emptyList<com.oshostream.app.data.model.DiscourseEpisode>(),
      orderedTracks,
      standoutOshoEpisodes,
    ) {
      value =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
          vm.recommendTracksForPlaylist(orderedTracks)
        }
    }
  val recentEpisodes by
    produceState(
      initialValue = emptyList<com.oshostream.app.data.model.DiscourseEpisode>(),
      continueListening,
    ) {
      value =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
          continueListening
            .sortedByDescending { it.lastPlayedAt }
            .take(20)
            .map { p ->
              val src =
                when {
                  p.episodeSlug.startsWith("rss_ep:") || p.seriesSlug.startsWith("rss:") ->
                    com.oshostream.app.data.model.ContentSource.YOUTUBE_CHANNEL
                  com.oshostream.app.data.remote.YouTubeSpokenClient.isYouTubeSlug(p.episodeSlug) ||
                    p.audioUrl.startsWith("ytv:") ->
                    com.oshostream.app.data.model.ContentSource.YOUTUBE_VIDEO
                  else -> com.oshostream.app.data.model.ContentSource.OSHO_WORLD
                }
              com.oshostream.app.data.model.DiscourseEpisode(
                slug = p.episodeSlug,
                seriesSlug = p.seriesSlug,
                seriesTitle = p.seriesTitle,
                title = p.episodeTitle,
                index = 1,
                durationText = "",
                durationMs = p.durationMs,
                audioUrl = p.audioUrl,
                imageUrl = p.imageUrl,
                sourceType = src,
              )
            }
        }
    }
  val savedOfflineEpisodes by
    produceState(
      initialValue = emptyList<com.oshostream.app.data.model.DiscourseEpisode>(),
      downloads,
    ) {
      value =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
          downloads.map { d ->
            val src =
              when {
                d.episodeSlug.startsWith("rss_ep:") || d.seriesSlug.startsWith("rss:") ->
                  com.oshostream.app.data.model.ContentSource.YOUTUBE_CHANNEL
                com.oshostream.app.data.remote.YouTubeSpokenClient.isYouTubeSlug(d.episodeSlug) ||
                  d.audioUrl.startsWith("ytv:") ->
                  com.oshostream.app.data.model.ContentSource.YOUTUBE_VIDEO
                else -> com.oshostream.app.data.model.ContentSource.OSHO_WORLD
              }
            com.oshostream.app.data.model.DiscourseEpisode(
              slug = d.episodeSlug,
              seriesSlug = d.seriesSlug,
              seriesTitle = d.seriesTitle,
              title = d.episodeTitle,
              index = 1,
              durationText = "",
              durationMs = d.durationMs,
              audioUrl = d.audioUrl,
              imageUrl = d.imageUrl,
              sourceType = src,
            )
          }
        }
    }
  val oshoArchiveEpisodes = standoutOshoEpisodes

  PlaylistDetailScreen(
    playlist = playlist,
    orderedTracks = orderedTracks,
    progressMap = allProgressMap,
    downloadsMap = downloadsMap,
    isPinned = pinnedItemKeys.contains("pl:$pid"),
    activeEpisodeSlug = playingTuple.first,
    activeSeriesSlug = playingTuple.second,
    activeQueueSourceSlug = playingTuple.second,
    isPlayingCurrent = playingTuple.third,
    recommendedForPlaylist = recommendedForPlaylist,
    recentEpisodes = recentEpisodes,
    savedAndOfflineEpisodes = savedOfflineEpisodes,
    oshoArchiveEpisodes = oshoArchiveEpisodes,
    onSearchPickerTracks = vm::searchTracksForPlaylistPicker,
    onBack = { vm.closePlaylistDetail() },
    onPlayAll = { shuffle, startIdx, epSlug ->
      vm.playCustomPlaylist(pid, shuffle, startIdx, epSlug)
    },
    onTogglePlayPause = vm.playerController::togglePlayPause,
    onAddToQueueNext = vm::addToQueueNextWithToast,
    onToggleEpisodeMembership = { ep -> vm.toggleEpisodeInPlaylist(pid, ep) },
    onRemoveTrack = vm::removeTrackFromPlaylist,
    onMoveTrack = { from, to -> vm.movePlaylistTrack(pid, from, to) },
    onMoveTrackById = { fromId, toId -> vm.movePlaylistTrackByIds(pid, fromId, toId) },
    onUpdateDetails = { name, desc -> vm.updatePlaylistDetails(pid, name, desc) },
    onChangeSortMode = { mode -> vm.setPlaylistSortMode(pid, mode) },
    onDownloadAll = { vm.downloadAllInPlaylist(pid) },
    onDownloadSingle = { ep -> vm.downloadHelper.startDownload(ep) },
    onTogglePin = { vm.togglePinLibraryItem("pl:$pid", "playlist") },
    onDuplicatePlaylist = { vm.duplicatePlaylist(pid) },
    onDeletePlaylist = { vm.deleteCustomPlaylist(pid) },
    onOpenSeries = onOpenSeries,
    onSharePlaylist = {
      playlist?.let { pl ->
        vm.openSharePlaylist(pl, orderedTracks.map { it.toDiscourseEpisode() })
      }
    },
    onShareTrack = { ep -> vm.openShareEpisode(ep) },
  )
}

@Composable
private fun MixDetailRoute(vm: MainViewModel, state: MixDetailState?) {
  val allProgressMap by vm.allProgressMap.collectAsStateWithLifecycle()
  val playingPair by
    remember(vm) {
        vm.playerController.uiState
          .map { Triple(it.currentEpisode?.slug, it.queueSourceSlug, it.isPlaying) }
          .distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(initialValue = Triple(null, null, false))

  MixDetailScreen(
    state = state,
    currentEpisodeSlug = playingPair.first,
    currentQueueSourceSlug = playingPair.second,
    isPlayingCurrent = playingPair.third,
    progressMap = allProgressMap,
    onBack = { vm.closeMixDetail() },
    onPlayAll = { tracks, shuffle ->
      val mixId = state?.mix?.id ?: "mix"
      vm.playMixTracks(tracks, startIndex = 0, shuffle = shuffle, mixId = mixId)
    },
    onPlayTrack = { tracks, idx ->
      val mixId = state?.mix?.id ?: "mix"
      vm.playMixTracks(tracks, startIndex = idx, shuffle = false, mixId = mixId)
    },
    onTogglePlayPause = vm.playerController::togglePlayPause,
    onAddToQueueNext = vm::addToQueueNextWithToast,
    onSaveAsPlaylist = { st -> vm.saveMixAsCustomPlaylist(st.mix, st.tracks) },
    onPrewarmEpisodes = vm::prewarmVisibleEpisodes,
    onShareMix = vm::openShareMix,
  )
}

@Composable
private fun MiniPlayerRoute(
  vm: MainViewModel,
  allowVideoSurface: Boolean = true,
  largerVideoPreview: Boolean = false,
  onExpand: () -> Unit,
) {
  val playerState by vm.playerController.uiState.collectAsStateWithLifecycle()
  MiniPlayerBar(
    state = playerState,
    onTogglePlay = vm.playerController::togglePlayPause,
    onRetryPlayback = vm.playerController::retryPlayback,
    onClearError = vm.playerController::clearError,
    onSkipBack = vm.playerController::skipBackward,
    onSkipForward = vm.playerController::skipForward,
    onSetVideoMode = vm.playerController::setVideoModeEnabled,
    onQuickBookmark = {
      val capturedPos =
        vm.playerController.playbackTicks.value.positionMs.takeIf { it > 0L }
          ?: playerState.positionMs
      vm.playerController.addBookmark("Marked moment", capturedPos, playerState.currentEpisode)
      vm.showMessage("Bookmark saved")
    },
    onPrevious = vm.playerController::playPreviousInQueue,
    onNext = vm.playerController::playNextInQueue,
    onSwipeSelectTrack = { chosen ->
      if (playerState.queue.any { it.slug == chosen.slug }) {
        vm.playerController.playEpisode(chosen, playerState.queue, isExplicitPlay = false)
      } else {
        vm.playerController.playRecommendedEpisodeNow(chosen, isExplicitPlay = false)
      }
    },
    onExpand = onExpand,
    allowVideoSurface = allowVideoSurface,
    largerVideoPreview = largerVideoPreview,
    playbackTicks = vm.playerController.playbackTicks,
  )
}

@Composable
private fun NowPlayingSheetRoute(
  vm: MainViewModel,
  isInPipMode: Boolean = false,
  isSheetExpanded: Boolean = true,
  isSheetVisible: Boolean = true,
  isSheetSettled: Boolean = true,
  onEnterPip: () -> Unit = {},
  onDismiss: () -> Unit,
  onEnterFocusMode: () -> Unit,
  openTranscriptRequestTick: Int = 0,
  openTranscriptTargetSlug: String = "",
  onOpenSeriesSlug: (String) -> Unit,
  onExploreGenreOrEntity: (String, Boolean) -> Unit = { _, _ -> },
) {
  val context = LocalContext.current
  val activity = context as? Activity
  val playerState by vm.playerController.uiState.collectAsStateWithLifecycle()
  val ep = playerState.currentEpisode ?: return
  val playerWindowMetrics = rememberCadenceWindowMetrics()
  val isTabletDevice = playerWindowMetrics.isTablet
  var manualFullscreen by remember(ep.slug) { mutableStateOf<Boolean?>(null) }

  DisposableEffect(
    isSheetExpanded,
    playerState.isVideoMode,
    manualFullscreen,
    isInPipMode,
    isTabletDevice,
  ) {
    val desired =
      when {
        isInPipMode -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        isTabletDevice && manualFullscreen == true && isSheetExpanded && playerState.isVideoMode ->
          ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        isTabletDevice -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        !isSheetExpanded -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        !playerState.isVideoMode -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        manualFullscreen == true -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        manualFullscreen == false -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        else ->
          ActivityInfo
            .SCREEN_ORIENTATION_UNSPECIFIED // Auto-sensor tilt between Portrait <-> Landscape
      }
    activity?.requestedOrientation = desired
    onDispose {
      if (!isInPipMode && !isTabletDevice) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
      }
    }
  }
  val currentBookmarks by
    remember(ep.slug, isSheetVisible) {
        if (isSheetVisible) vm.observeBookmarksForEpisode(ep.slug)
        else kotlinx.coroutines.flow.flowOf(emptyList())
      }
      .collectAsStateWithLifecycle(initialValue = emptyList())
  val currentTranscript by
    remember(vm, isSheetVisible) {
        if (isSheetVisible) vm.currentTranscript else kotlinx.coroutines.flow.flowOf(null)
      }
      .collectAsStateWithLifecycle(initialValue = null)
  val isLoadingTranscript by
    remember(vm, isSheetVisible) {
        if (isSheetVisible) vm.isLoadingTranscript else kotlinx.coroutines.flow.flowOf(false)
      }
      .collectAsStateWithLifecycle(initialValue = false)
  val transcriptError by
    remember(vm, isSheetVisible) {
        if (isSheetVisible) vm.transcriptError else kotlinx.coroutines.flow.flowOf(null)
      }
      .collectAsStateWithLifecycle(initialValue = null)
  val episodeAbout by
    remember(vm, isSheetVisible) {
        if (isSheetVisible) vm.episodeAbout else kotlinx.coroutines.flow.flowOf(null)
      }
      .collectAsStateWithLifecycle(initialValue = null)
  val downloadsMap by
    remember(vm, isSheetVisible) {
        if (isSheetVisible) vm.downloadsMap else kotlinx.coroutines.flow.flowOf(emptyMap())
      }
      .collectAsStateWithLifecycle(initialValue = emptyMap())
  val downloadProgress by
    remember(vm, isSheetVisible) {
        if (isSheetVisible) vm.downloadHelper.downloadProgress
        else kotlinx.coroutines.flow.flowOf(emptyMap())
      }
      .collectAsStateWithLifecycle(initialValue = emptyMap())
  val savedSlugs by
    remember(vm, isSheetVisible) {
        if (isSheetVisible) vm.savedSeriesSlugs else kotlinx.coroutines.flow.flowOf(emptySet())
      }
      .collectAsStateWithLifecycle(initialValue = emptySet())
  val followedChannelIds by
    remember(vm, isSheetVisible) {
        if (isSheetVisible) vm.followedChannelIds else kotlinx.coroutines.flow.flowOf(emptySet())
      }
      .collectAsStateWithLifecycle(initialValue = emptySet())
  val customPlaylists by
    remember(vm, isSheetVisible) {
        if (isSheetVisible) vm.customPlaylists else kotlinx.coroutines.flow.flowOf(emptyList())
      }
      .collectAsStateWithLifecycle(initialValue = emptyList())
  val allPlaylistTracks by
    remember(vm, isSheetVisible) {
        if (isSheetVisible) vm.allPlaylistTracks else kotlinx.coroutines.flow.flowOf(emptyList())
      }
      .collectAsStateWithLifecycle(initialValue = emptyList())
  val existingPlaylistIdsForEp =
    remember(allPlaylistTracks, ep.slug) {
      allPlaylistTracks.filter { it.episodeSlug == ep.slug }.map { it.playlistId }.toSet()
    }
  val appSettings by vm.settings.collectAsStateWithLifecycle()

  NowPlayingSheet(
    state = playerState,
    isSheetExpanded = isSheetExpanded,
    isSheetSettled = isSheetSettled,
    bookmarks = currentBookmarks,
    transcript = currentTranscript,
    isLoadingTranscript = isLoadingTranscript,
    episodeAbout = episodeAbout?.takeIf { it.episodeSlug == ep.slug },
    onHoldSpeedActive = { active ->
      if (active) vm.playerController.setTemporaryPlaybackSpeed(2.0f)
      else vm.playerController.restoreConfiguredPlaybackSpeed()
    },
    isCreatorFollowedOrSaved =
      run {
        val ab = episodeAbout?.takeIf { it.episodeSlug == ep.slug }
        when {
          ab?.creatorId != null -> followedChannelIds.contains(ab.creatorId)
          ab?.creatorSeriesSlug?.isNotBlank() == true -> savedSlugs.contains(ab.creatorSeriesSlug)
          else -> savedSlugs.contains(ep.seriesSlug)
        }
      },
    isDownloaded = downloadsMap.containsKey(ep.slug),
    downloadProgress = downloadProgress[ep.slug],
    customPlaylists = customPlaylists,
    existingPlaylistIdsForCurrentEpisode = existingPlaylistIdsForEp,
    onAddToPlaylist = { pid, targetEp -> vm.toggleEpisodeInPlaylist(pid, targetEp) },
    onCreatePlaylistWithEpisode = { name, targetEp -> vm.createCustomPlaylist(name, "", targetEp) },
    onSetCustomEq = vm.playerController::setCustomEq,
    onApplyAutoEqProfile = vm.playerController::applyAutoEqProfile,
    onSetTrimSilenceMode = vm.playerController::setTrimSilenceMode,
    onUndoSponsorSkip = vm.playerController::undoSponsorSkip,
    onDismissSponsorSkip = vm.playerController::dismissSponsorSkipBanner,
    onGenerateAiTranscript = { vm.generateOfflineAiTranscript(ep) },
    onSaveOfflineVideo = { vm.startOfflineVideoDownload(ep) },
    waveformScrubberEnabled = appSettings.waveformScrubberEnabled,
    videoSubtitlesEnabled = appSettings.videoSubtitlesEnabled,
    subtitleTextSizeSp = appSettings.subtitleTextSizeSp,
    pipEnabled = appSettings.pipEnabled,
    onToggleVideoSubtitles = {
      vm.updateSetting { it.copy(videoSubtitlesEnabled = !it.videoSubtitlesEnabled) }
    },
    onSetLoudnessMode = vm.playerController::setLoudnessMode,
    onDismiss = onDismiss,
    onTogglePlay = vm.playerController::togglePlayPause,
    onRetryPlayback = vm.playerController::retryPlayback,
    onClearError = vm.playerController::clearError,
    onSeek = vm.playerController::seekTo,
    onScrubPreviewSeek = vm.playerController::prewarmSeekTarget,
    onWarmChapters = { vm.playerController.warmAllChapters(forceOnCellular = true) },
    onSkipBack = vm.playerController::skipBackward,
    onSkipForward = vm.playerController::skipForward,
    onPrevious = vm.playerController::playPreviousInQueue,
    onNext = vm.playerController::playNextInQueue,
    onChangeSpeed = vm.playerController::setPlaybackSpeed,
    onSetSleepMinutes = vm.playerController::setSleepTimerMinutes,
    onSetSleepEndOfEpisode = vm.playerController::setSleepAtEndOfEpisode,
    onSelectClarityPreset = vm.playerController::setClarityPreset,
    onSelectAudioTrack = vm.playerController::selectAudioTrack,
    onSetVideoMode = { enabled ->
      if (!enabled) manualFullscreen = null
      vm.playerController.setVideoModeEnabled(enabled)
    },
    onSetVideoQualityCap = vm.playerController::setVideoQualityCap,
    isInPipMode = isInPipMode,
    isFullscreenRequested = manualFullscreen == true,
    onEnterPip = onEnterPip,
    onToggleFullscreen = { manualFullscreen = true },
    onExitFullscreen = { manualFullscreen = false },
    onToggleSkipSilence = vm.playerController::toggleSkipSilence,
    onToggleCenteredMono = vm.playerController::toggleCenteredMono,
    onAddBookmark = vm.playerController::addBookmark,
    onAddBookmarkAt = { note, targetEp, tsMs ->
      vm.playerController.addBookmark(note, tsMs, targetEp)
    },
    onDeleteBookmark = vm::deleteBookmarkByIdWithUndo,
    onShareQuote = { quote, epTitle, seriesTitle ->
      vm.openShareQuote(
        quote = quote,
        episodeSlug = ep.slug,
        episodeTitle = epTitle.ifBlank { ep.title },
        seriesTitle = seriesTitle.ifBlank { ep.seriesTitle },
        timestampMs = playerState.positionMs,
      )
    },
    onShareEpisodeLink = { vm.openShareEpisode(ep, playerState.positionMs) },
    onShareEpisode = { target -> vm.openShareEpisode(target) },
    onToggleDownload = {
      when {
        downloadProgress.containsKey(ep.slug) -> vm.downloadHelper.cancelDownload(ep.slug)
        downloadsMap.containsKey(ep.slug) -> vm.downloadHelper.deleteDownload(ep.slug)
        else -> vm.downloadHelper.startDownload(ep)
      }
    },
    onMoveQueueItem = vm.playerController::moveQueueItem,
    onRemoveQueueItem = vm.playerController::removeFromQueue,
    onPlayQueueItem = { qEp ->
      if (playerState.queue.any { it.slug == qEp.slug }) {
        vm.playerController.playEpisode(qEp, playerState.queue)
      } else {
        vm.playerController.playRecommendedEpisodeNow(qEp, isExplicitPlay = false)
      }
    },
    onPlayRecommendedQueueItem = vm.playerController::playRecommendedEpisodeNow,
    onPromoteRecommendedToQueue = vm.playerController::promoteRecommendedToQueue,
    onDismissRecommendedFromQueue = vm.playerController::dismissRecommendedFromQueue,
    onRefreshRecommendedQueue = { vibe ->
      vm.playerController.refreshRecommendedQueue(vibeFilter = vibe, force = true)
    },
    onLoadMoreRecommendedQueue = vm.playerController::loadMoreRecommendedQueue,
    onShuffleQueue = vm.playerController::shuffleQueueRemaining,
    onToggleRepeatMode = vm.playerController::toggleRepeatMode,
    onToggleAutoPlayRecommended = vm.playerController::toggleAutoPlayRecommended,
    onReverseQueue = vm.playerController::reverseQueueRemaining,
    onClearQueue = vm.playerController::clearQueueRemaining,
    onClearQueueHistory = vm.playerController::clearQueueHistory,
    onSortQueueUpcoming = vm::sortQueueUpcoming,
    onSeedRadioFromEpisode = vm::seedRadioFromEpisode,
    onNotInterestedEpisode = { target ->
      vm.dismissRecommendation(target.slug, target.title, "episode")
    },
    onEnterFocusMode = onEnterFocusMode,
    onRequestTranscript = { userInitiated ->
      vm.loadTranscriptForEpisode(ep, playerState.durationMs, userInitiated = userInitiated)
    },
    onRequestAbout = { userInitiated -> vm.loadAboutForEpisode(ep, userInitiated = userInitiated) },
    onToggleFollowOrSaveCreator = {
      val ab = episodeAbout?.takeIf { it.episodeSlug == ep.slug }
      val creatorId = ab?.creatorId
      if (!creatorId.isNullOrBlank()) {
        vm.toggleFollowChannel(
          channelId = creatorId,
          channelName = ab.creatorName.ifBlank { ep.seriesTitle },
          avatarUrl = ab.creatorAvatarUrl ?: ep.imageUrl,
        )
      } else {
        val targetSlug = ab?.creatorSeriesSlug?.takeIf { it.isNotBlank() } ?: ep.seriesSlug
        vm.toggleSaveSeries(
          DiscourseSeries(
            slug = targetSlug,
            title = ab?.creatorName?.ifBlank { ep.seriesTitle } ?: ep.seriesTitle,
            language = ep.language,
            episodeCount = 0,
            imageUrl = ab?.creatorAvatarUrl ?: ep.imageUrl,
            sourceType = ep.sourceType,
          )
        )
      }
    },
    onOpenCreatorSeries = { slug ->
      vm.resolveCreatorSlug(ep, slug) { resolvedSlug -> onOpenSeriesSlug(resolvedSlug) }
    },
    onCalibrateTranscriptLine = vm::calibrateTranscriptAtLine,
    playbackTicks =
      remember(vm, isSheetVisible) {
        if (isSheetVisible) vm.playerController.playbackTicks
        else kotlinx.coroutines.flow.MutableStateFlow(vm.playerController.playbackTicks.value)
      },
    dspTelemetry = vm.playerController.dspTelemetry,
    onRefreshDspTelemetry = vm.playerController::refreshDspTelemetry,
    onExploreGenreOrEntity = onExploreGenreOrEntity,
    transcriptError = transcriptError,
    openTranscriptRequestTick = openTranscriptRequestTick,
    openTranscriptTargetSlug = openTranscriptTargetSlug,
    isSheetVisible = isSheetVisible,
  )
}

@Composable
private fun FocusModeRoute(vm: MainViewModel, onExitFocus: () -> Unit) {
  val playerState by vm.playerController.uiState.collectAsStateWithLifecycle()
  val currentTranscript by vm.currentTranscript.collectAsStateWithLifecycle()
  FocusModeOverlay(
    state = playerState,
    onTogglePlay = vm.playerController::togglePlayPause,
    onRetryPlayback = vm.playerController::retryPlayback,
    onClearError = vm.playerController::clearError,
    onSkipBack = vm.playerController::skipBackward,
    onSkipForward = vm.playerController::skipForward,
    onQuickBookmark = {
      val capturedPos =
        vm.playerController.playbackTicks.value.positionMs.takeIf { it > 0L }
          ?: playerState.positionMs
      vm.playerController.addBookmark("Focus mode mark", capturedPos, playerState.currentEpisode)
    },
    onExitFocus = onExitFocus,
    onSeek = vm.playerController::seekTo,
    onChangeSpeed = vm.playerController::setPlaybackSpeed,
    onSetSleepMinutes = vm.playerController::setSleepTimerMinutes,
    onSetSleepEndOfChapter = vm.playerController::setSleepAtEndOfChapter,
    onSetSleepEndOfEpisode = vm.playerController::setSleepAtEndOfEpisode,
    onToggleSkipSilence = vm.playerController::toggleSkipSilence,
    onPrevious = vm.playerController::playPreviousInQueue,
    onNext = vm.playerController::playNextInQueue,
    transcript = currentTranscript,
    playbackTicks = vm.playerController.playbackTicks,
  )
}
