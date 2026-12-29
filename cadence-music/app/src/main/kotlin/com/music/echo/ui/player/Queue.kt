package echo.music.iad1tya.ui.player

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ListItemHeight
import echo.music.iad1tya.constants.PlayerBackgroundStyle
import echo.music.iad1tya.constants.QueueEditLockKey
import echo.music.iad1tya.constants.ShowCommentButtonKey
import echo.music.iad1tya.constants.UseNewPlayerDesignKey
import echo.music.iad1tya.echomusic.AudioDeviceBottomSheet
import echo.music.iad1tya.echomusic.isBluetoothHeadphoneConnected
import echo.music.iad1tya.extensions.metadata
import echo.music.iad1tya.extensions.move
import echo.music.iad1tya.extensions.toggleRepeatMode
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.ui.component.ActionPromptDialog
import echo.music.iad1tya.ui.component.BottomSheet
import echo.music.iad1tya.ui.component.BottomSheetState
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.LocalBottomSheetPageState
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.MediaMetadataListItem
import echo.music.iad1tya.ui.component.NothingDottedDivider
import echo.music.iad1tya.ui.component.NothingPillButton
import echo.music.iad1tya.ui.component.NothingSectionHeader
import echo.music.iad1tya.ui.menu.PlayerMenu
import echo.music.iad1tya.ui.menu.QueueMenu
import echo.music.iad1tya.ui.menu.SelectionMediaMetadataMenu
import echo.music.iad1tya.ui.screens.CommentSheet
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.ShowMediaInfo
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@SuppressLint("UnrememberedMutableState")
@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun Queue(
  state: BottomSheetState,
  playerBottomSheetState: BottomSheetState,
  navController: NavController,
  modifier: Modifier = Modifier,
  background: Color,
  onBackgroundColor: Color,
  TextBackgroundColor: Color,
  textButtonColor: Color,
  iconButtonColor: Color,
  pureBlack: Boolean,
  showInlineLyrics: Boolean,
  playerBackground: PlayerBackgroundStyle = PlayerBackgroundStyle.DEFAULT,
  isEpisode: Boolean = false,
  hideCollapsedBar: Boolean = false,
  onToggleLyrics: () -> Unit = {},
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val clipboardManager = LocalClipboard.current
  val menuState = LocalMenuState.current
  val bottomSheetPageState = LocalBottomSheetPageState.current
  var showAudioDeviceBottomSheet by remember { mutableStateOf(false) }

  val isBluetoothConnected by
    produceState(initialValue = isBluetoothHeadphoneConnected(context)) {
      val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

      val receiver =
        object : BroadcastReceiver() {
          override fun onReceive(context: Context, intent: Intent) {
            value = isBluetoothHeadphoneConnected(context)
          }
        }

      val callback =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(
              addedDevices: Array<out android.media.AudioDeviceInfo>?,
            ) {
              value = isBluetoothHeadphoneConnected(context)
            }

            override fun onAudioDevicesRemoved(
              removedDevices: Array<out android.media.AudioDeviceInfo>?,
            ) {
              value = isBluetoothHeadphoneConnected(context)
            }
          }
        } else null

      val filter =
        IntentFilter().apply {
          addAction(AudioManager.ACTION_HEADSET_PLUG)
          addAction("android.bluetooth.adapter.action.STATE_CHANGED")
          addAction("android.bluetooth.device.action.ACL_CONNECTED")
          addAction("android.bluetooth.device.action.ACL_DISCONNECTED")
          addAction("android.media.AUDIO_BECOMING_NOISY")
        }

      androidx.core.content.ContextCompat.registerReceiver(
        context,
        receiver,
        filter,
        androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
      )
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && callback != null) {
        audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
      }

      awaitDispose {
        context.unregisterReceiver(receiver)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && callback != null) {
          audioManager.unregisterAudioDeviceCallback(callback)
        }
      }
    }

  val listenTogetherManager = LocalListenTogetherManager.current
  val isListenTogetherGuest by
    listenTogetherManager?.guestPlaybackRestricted?.collectAsStateWithLifecycle(initialValue = false)
      ?: remember { mutableStateOf(false) }

  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val repeatMode by playerConnection.repeatMode.collectAsStateWithLifecycle()

  val currentWindowIndex by playerConnection.currentWindowIndex.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
  val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
  val smartShuffleEnabled by playerConnection.smartShuffleEnabled.collectAsStateWithLifecycle()
  val recommendedQueueUids by playerConnection.recommendedQueueUids.collectAsStateWithLifecycle()

  val currentFormat by playerConnection.currentFormat.collectAsStateWithLifecycle(initialValue = null)

  val selectedSongs = remember { mutableStateListOf<MediaMetadata>() }
  val selectedItems = remember { mutableStateListOf<Timeline.Window>() }

  val castHandler =
    remember(playerConnection) {
      try {
        playerConnection.service.castConnectionHandler
      } catch (e: Exception) {
        null
      }
    }
  val isCasting by castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
  val castIsPlaying by
    castHandler?.castIsPlaying?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

  var inSelectMode by remember { mutableStateOf(false) }
  val selection = remember { mutableStateListOf<String>() }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }
  if (inSelectMode) {
    BackHandler(onBack = onExitSelectionMode)
  }

  var locked by rememberPreference(QueueEditLockKey, defaultValue = false)

  val (useNewPlayerDesign, onUseNewPlayerDesignChange) =
    rememberPreference(UseNewPlayerDesignKey, defaultValue = false)
  val (showCommentButton) = rememberPreference(ShowCommentButtonKey, defaultValue = false)

  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  var dismissJob: Job? by remember { mutableStateOf(null) }

  var showSleepTimerDialog by remember { mutableStateOf(false) }
  var sleepTimerValue by remember { mutableFloatStateOf(30f) }
  val sleepTimerEnabled =
    remember(
      playerConnection.service.sleepTimer.triggerTime,
      playerConnection.service.sleepTimer.pauseWhenSongEnd,
    ) {
      playerConnection.service.sleepTimer.isActive
    }
  var sleepTimerTimeLeft by remember { mutableLongStateOf(0L) }
  var showCommentSheet by rememberSaveable { mutableStateOf(false) }
  var showClearQueueDialog by rememberSaveable { mutableStateOf(false) }

  val queueBudget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
  LaunchedEffect(sleepTimerEnabled, state.isExpanded, queueBudget.isLifecycleStarted) {
    if (sleepTimerEnabled && state.isExpanded && queueBudget.isLifecycleStarted) {
      while (isActive) {
        sleepTimerTimeLeft =
          if (playerConnection.service.sleepTimer.pauseWhenSongEnd) {
            playerConnection.player.duration - playerConnection.player.currentPosition
          } else {
            playerConnection.service.sleepTimer.triggerTime - System.currentTimeMillis()
          }
        delay(1000L)
      }
    }
  }

  BottomSheet(
    state = state,
    modifier = modifier,
    background = { Box(Modifier.fillMaxSize().background(Color.Unspecified)) },
    collapsedContent = {
      if (!hideCollapsedBar) {
      val isNothing = MaterialTheme.isNothingTheme
      val nothingTokens = MaterialTheme.nothing
      if (useNewPlayerDesign) {

        Row(
          horizontalArrangement = Arrangement.spacedBy(if (isNothing) 8.dp else 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 30.dp, vertical = 12.dp)
              .windowInsetsPadding(
                WindowInsets.systemBars.only(
                  WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                ),
              ),
        ) {
          val buttonSize = 42.dp
          val iconSize = 24.dp
          val queueShape =
            if (isNothing) CircleShape
            else
              RoundedCornerShape(
                topStart = 50.dp,
                bottomStart = 50.dp,
                topEnd = 3.dp,
                bottomEnd = 3.dp,
              )
          val middleShape = if (isNothing) CircleShape else RoundedCornerShape(3.dp)
          val repeatShape =
            if (isNothing) CircleShape
            else
              RoundedCornerShape(
                topStart = 3.dp,
                bottomStart = 3.dp,
                topEnd = 50.dp,
                bottomEnd = 50.dp,
              )

          PlayerQueueButton(
            icon = R.drawable.queue_music,
            onClick = { state.expandSoft() },
            isActive = false,
            shape = queueShape,
            modifier = Modifier.size(buttonSize),
            textButtonColor = textButtonColor,
            iconButtonColor = iconButtonColor,
            iconSize = iconSize,
            textBackgroundColor = TextBackgroundColor,
            playerBackground = playerBackground,
          )

          PlayerQueueButton(
            icon = R.drawable.bedtime,
            onClick = {
              if (sleepTimerEnabled) {
                playerConnection.service.sleepTimer.clear()
              } else {
                showSleepTimerDialog = true
              }
            },
            isActive = sleepTimerEnabled,
            enabled = !isListenTogetherGuest,
            shape = middleShape,
            modifier = Modifier.size(buttonSize),
            textButtonColor = textButtonColor,
            iconButtonColor = iconButtonColor,
            text = if (sleepTimerEnabled) makeTimeString(sleepTimerTimeLeft) else null,
            iconSize = iconSize,
            textBackgroundColor = TextBackgroundColor,
            playerBackground = playerBackground,
          )

          if (!isEpisode) {
            PlayerQueueButton(
              icon = R.drawable.lyrics,
              onClick = { onToggleLyrics() },
              isActive = showInlineLyrics,
              shape = middleShape,
              modifier = Modifier.size(buttonSize),
              textButtonColor = textButtonColor,
              iconButtonColor = iconButtonColor,
              iconSize = iconSize,
              textBackgroundColor = TextBackgroundColor,
              playerBackground = playerBackground,
            )
          }

          if (showCommentButton) {
            PlayerQueueButton(
              icon = R.drawable.chat_msg,
              onClick = { showCommentSheet = true },
              isActive = showCommentSheet,
              shape = middleShape,
              modifier = Modifier.size(buttonSize),
              textButtonColor = textButtonColor,
              iconButtonColor = iconButtonColor,
              iconSize = iconSize,
              textBackgroundColor = TextBackgroundColor,
              playerBackground = playerBackground,
            )
          }

          val shuffleModeEnabledInside by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
          val smartShuffleEnabledInside by playerConnection.smartShuffleEnabled.collectAsStateWithLifecycle()
          PlayerQueueButton(
            icon = if (smartShuffleEnabledInside) R.drawable.ic_smart_shuffle_sparkle else R.drawable.shuffle,
            onClick = { playerConnection.cycleShuffleMode() },
            isActive = shuffleModeEnabledInside,
            enabled = !isListenTogetherGuest,
            shape = middleShape,
            modifier = Modifier.size(buttonSize),
            textButtonColor = textButtonColor,
            iconButtonColor = iconButtonColor,
            iconSize = iconSize,
            textBackgroundColor = TextBackgroundColor,
            playerBackground = playerBackground,
          )

          PlayerQueueButton(
            icon =
              when (repeatMode) {
                Player.REPEAT_MODE_ALL -> R.drawable.repeat
                Player.REPEAT_MODE_ONE -> R.drawable.repeat_one
                else -> R.drawable.repeat
              },
            onClick = {
                  val nextMode =
                    when (repeatMode) {
                      Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                      Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                      else -> Player.REPEAT_MODE_OFF
                    }
                  playerConnection.player.repeatMode = nextMode
                  echo.music.iad1tya.ui.component.showCadenceFeedback(
                    message =
                      when (nextMode) {
                        Player.REPEAT_MODE_ALL -> "Repeat all"
                        Player.REPEAT_MODE_ONE -> "Repeat one"
                        else -> "Repeat off"
                      },
                    context = context,
                    durationMs = 1500L,
                  )
                },
            isActive = repeatMode != Player.REPEAT_MODE_OFF,
            enabled = !isListenTogetherGuest,
            shape = repeatShape,
            modifier = Modifier.size(buttonSize),
            textButtonColor = textButtonColor,
            iconButtonColor = iconButtonColor,
            iconSize = iconSize,
            textBackgroundColor = TextBackgroundColor,
            playerBackground = playerBackground,
          )

          Spacer(modifier = Modifier.weight(1f))

          Box(
            modifier =
              Modifier.size(buttonSize)
                .clip(CircleShape)
                .background(if (isNothing) nothingTokens.surface1 else textButtonColor)
                .then(
                  if (isNothing) Modifier.border(1.dp, nothingTokens.border, CircleShape)
                  else Modifier,
                )
                .clickable {
                  menuState.show {
                    PlayerMenu(
                      mediaMetadata = mediaMetadata,
                      navController = navController,
                      playerBottomSheetState = playerBottomSheetState,
                      isQueueLocked = locked,
                      inSelectMode = inSelectMode,
                      onShowDetailsDialog = {
                        mediaMetadata?.id?.let { bottomSheetPageState.show { ShowMediaInfo(it) } }
                      },
                      onClearQueue = { showClearQueueDialog = true },
                      onDismiss = menuState::dismiss,
                    )
                  }
                },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              painter = painterResource(id = R.drawable.more_vert),
              contentDescription = null,
              modifier = Modifier.size(iconSize),
              tint = if (isNothing) nothingTokens.textPrimary else iconButtonColor,
            )
          }
        }
      } else {

        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 30.dp, vertical = 12.dp)
              .windowInsetsPadding(
                WindowInsets.systemBars.only(
                  WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                ),
              ),
        ) {
          TextButton(onClick = { state.expandSoft() }, modifier = Modifier.wrapContentWidth()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                painter = painterResource(id = R.drawable.apple_queue),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = TextBackgroundColor,
              )
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            modifier = Modifier.width(120.dp),
          ) {
            ToggleButton(
              checked = false,
              onCheckedChange = { showAudioDeviceBottomSheet = true },
              shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
              modifier = Modifier.height(56.dp).weight(1f),
              colors =
                ToggleButtonDefaults.toggleButtonColors(
                  containerColor = TextBackgroundColor.copy(alpha = 0.2f),
                  contentColor = TextBackgroundColor,
                  checkedContainerColor = TextBackgroundColor.copy(alpha = 0.4f),
                  checkedContentColor = TextBackgroundColor,
                ),
            ) {
              Icon(
                painter =
                  painterResource(
                    if (isBluetoothConnected) R.drawable.headset_applemusic
                    else R.drawable.speaker_apple,
                  ),
                contentDescription = null,
                modifier = Modifier.size(30.dp),
              )
            }

            ToggleButton(
              checked = sleepTimerEnabled,
              onCheckedChange = {
                if (!isListenTogetherGuest) {
                  if (sleepTimerEnabled) {
                    playerConnection.service.sleepTimer.clear()
                  } else {
                    showSleepTimerDialog = true
                  }
                }
              },
              shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
              modifier = Modifier.height(56.dp).weight(1f),
              colors =
                ToggleButtonDefaults.toggleButtonColors(
                  containerColor = TextBackgroundColor.copy(alpha = 0.2f),
                  contentColor = TextBackgroundColor,
                  checkedContainerColor = TextBackgroundColor.copy(alpha = 0.4f),
                  checkedContentColor = TextBackgroundColor,
                ),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Icon(
                  painter = painterResource(id = R.drawable.sleep_timer),
                  contentDescription = null,
                  modifier = Modifier.size(30.dp),
                )
                if (sleepTimerEnabled) {
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = makeTimeString(sleepTimerTimeLeft),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextBackgroundColor,
                    maxLines = 1,
                  )
                }
              }
            }
          }

          if (!isEpisode) {
            TextButton(onClick = { onToggleLyrics() }, modifier = Modifier.wrapContentWidth()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Icon(
                  painter = painterResource(id = R.drawable.apple_music_me),
                  contentDescription = null,
                  modifier = Modifier.size(40.dp),
                  tint = TextBackgroundColor,
                )
              }
            }
          } else {
            Spacer(modifier = Modifier.width(64.dp))
          }
        }
      }
      if (showAudioDeviceBottomSheet) {
        AudioDeviceBottomSheet(onDismiss = { showAudioDeviceBottomSheet = false })
      }
      }
    },
  ) {
    val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle()
    val automix by playerConnection.service.automixItems.collectAsStateWithLifecycle()
    val mutableQueueWindows = remember { mutableStateListOf<Timeline.Window>() }
    val historyWindows = remember { mutableStateListOf<Timeline.Window>() }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    val queueLength =
      remember(queueWindows) { queueWindows.sumOf { it.mediaItem.metadata?.duration ?: 0 } }

    val lazyListState = rememberLazyListState()
    // Track dragged item by window UID (never rotated display indices) so drop always moves the right song.
    var draggedUid by remember { mutableStateOf<String?>(null) }
    var dragMoved by remember { mutableStateOf(false) }

    val currentPlayingUid =
      remember(currentWindowIndex, queueWindows) {
        if (currentWindowIndex in queueWindows.indices) {
          queueWindows[currentWindowIndex].uid
        } else null
      }

    // Key-based lookup eliminates every off-by-one bug caused by the pinned current track
    // or automix rows below the queue.
    val reorderableState =
      rememberReorderableLazyListState(
        lazyListState = lazyListState,
        scrollThresholdPadding =
          WindowInsets.systemBars
            .add(WindowInsets(top = ListItemHeight, bottom = ListItemHeight))
            .asPaddingValues(),
      ) { from, to ->
        val fromIdx = mutableQueueWindows.indexOfFirst { it.uid.toString() == from.key }
        val toIdx = mutableQueueWindows.indexOfFirst { it.uid.toString() == to.key }
        if (fromIdx == -1 || toIdx == -1 || fromIdx == toIdx) return@rememberReorderableLazyListState
        // Never allow dragging above the pinned currently-playing song at index 0.
        if (mutableQueueWindows[fromIdx].uid == currentPlayingUid) return@rememberReorderableLazyListState

        if (draggedUid == null) {
          draggedUid = from.key.toString()
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        dragMoved = true
        mutableQueueWindows.move(fromIdx, toIdx)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      }

    LaunchedEffect(reorderableState.isAnyItemDragging) {
      if (!reorderableState.isAnyItemDragging) {
        val movedUid = draggedUid
        if (movedUid != null && dragMoved) {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          val finalIdx = mutableQueueWindows.indexOfFirst { it.uid.toString() == movedUid }
          if (finalIdx != -1) {
            // Anchor relative to the live visual neighbor right above (or below if first upcoming).
            val prevNeighbor =
              if (finalIdx > 0 && mutableQueueWindows[finalIdx - 1].uid != currentPlayingUid) {
                mutableQueueWindows[finalIdx - 1]
              } else {
                null
              }
            val nextNeighbor =
              if (prevNeighbor == null && finalIdx + 1 < mutableQueueWindows.size) {
                mutableQueueWindows[finalIdx + 1]
              } else {
                null
              }
            when {
              prevNeighbor != null ->
                playerConnection.reorderQueueItem(
                  fromUidString = movedUid,
                  toUidString = prevNeighbor.uid.toString(),
                  afterTarget = true,
                )
              nextNeighbor != null ->
                playerConnection.reorderQueueItem(
                  fromUidString = movedUid,
                  toUidString = nextNeighbor.uid.toString(),
                  afterTarget = false,
                )
            }
          }
        }
        draggedUid = null
        dragMoved = false
      }
    }

    LaunchedEffect(queueWindows, shuffleModeEnabled, currentWindowIndex) {
      if (!reorderableState.isAnyItemDragging) {
        val upcoming = ArrayList<Timeline.Window>(queueWindows.size)
        val played = ArrayList<Timeline.Window>()
        if (queueWindows.isNotEmpty() && currentWindowIndex in queueWindows.indices) {
          if (shuffleModeEnabled) {
            val timeline = playerConnection.player.currentTimeline
            if (!timeline.isEmpty) {
              val visited = HashSet<Int>(queueWindows.size)
              visited.add(currentWindowIndex)
              upcoming.add(queueWindows[currentWindowIndex])
              var idx = timeline.getNextWindowIndex(currentWindowIndex, Player.REPEAT_MODE_OFF, true)
              while (idx != androidx.media3.common.C.INDEX_UNSET && visited.add(idx)) {
                queueWindows.getOrNull(idx)?.let { upcoming.add(it) }
                idx = timeline.getNextWindowIndex(idx, Player.REPEAT_MODE_OFF, true)
              }
              var pIdx = timeline.getPreviousWindowIndex(currentWindowIndex, Player.REPEAT_MODE_OFF, true)
              while (pIdx != androidx.media3.common.C.INDEX_UNSET && visited.add(pIdx)) {
                queueWindows.getOrNull(pIdx)?.let { played.add(it) }
                pIdx = timeline.getPreviousWindowIndex(pIdx, Player.REPEAT_MODE_OFF, true)
              }
              queueWindows.forEachIndexed { i, w ->
                if (visited.add(i)) upcoming.add(w)
              }
            } else {
              upcoming.addAll(queueWindows)
            }
          } else {
            // Non-shuffle mode: keep upcoming strictly separate from previously played tracks.
            upcoming.addAll(queueWindows.drop(currentWindowIndex))
            played.addAll(queueWindows.take(currentWindowIndex).asReversed())
          }
        } else {
          upcoming.addAll(queueWindows)
        }
        val prevFirstUpcomingUid = mutableQueueWindows.firstOrNull { it.uid != currentPlayingUid }?.uid
        mutableQueueWindows.apply {
          clear()
          addAll(upcoming)
        }
        historyWindows.apply {
          clear()
          addAll(played)
        }
        val newFirstUpcomingUid = upcoming.firstOrNull { it.uid != currentPlayingUid }?.uid
        // Do NOT force scrollToItem(0) when the user dragged or swiped mid-list.
        if (prevFirstUpcomingUid != newFirstUpcomingUid && !reorderableState.isAnyItemDragging && lazyListState.firstVisibleItemIndex == 0) {
          lazyListState.scrollToItem(0)
        }
      }
    }

    // Always jump to index 0 when the Queue sheet opens or the active track changes
    // so upcoming/newly-queued items are immediately visible without manual scrolling.
    LaunchedEffect(state.isExpanded, currentPlayingUid) {
      if (currentPlayingUid != null && !reorderableState.isAnyItemDragging) {
        lazyListState.scrollToItem(0)
      }
    }

    val isNothing = MaterialTheme.isNothingTheme
    val nothingTokens = MaterialTheme.nothing
    val isDarkQueue = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val sheetBg =
      when {
        isNothing -> nothingTokens.canvas
        isDarkQueue -> echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
      }
    val accentGreen = MaterialTheme.colorScheme.primary
    val deleteRed = Color(0xFFF03744)
    val tileBg =
      when {
        isNothing -> nothingTokens.surface1
        isDarkQueue -> Color(0xFF2B2B2B)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
      }
    val tileActiveBg = accentGreen.copy(alpha = 0.16f)

    var isEditMode by rememberSaveable { mutableStateOf(false) }
    val manualQueuedUids by playerConnection.manualQueueUids.collectAsStateWithLifecycle()
    val queueOrderRevision by playerConnection.queueOrderRevision.collectAsStateWithLifecycle()
    val editSelectedUids = remember { mutableStateListOf<String>() }

    // Clean up selected UIDs for tracks no longer in the queue
    LaunchedEffect(queueWindows, queueOrderRevision, manualQueuedUids.size) {
      val liveUids = queueWindows.map { it.uid.toString() }.toSet()
      editSelectedUids.removeAll { it !in liveUids }
      // Always keep mutableQueueWindows in exact ExoPlayer playback order (including Shuffle!)
      val tl = playerConnection.player.currentTimeline
      if (!tl.isEmpty && playerConnection.player.shuffleModeEnabled) {
        val curIdx = playerConnection.player.currentMediaItemIndex
        val byIndex = queueWindows.associateBy { it.firstPeriodIndex }
        val ordered = mutableListOf<Timeline.Window>()
        val played = mutableListOf<Timeline.Window>()
        val seen = HashSet<Int>()
        if (curIdx in 0 until tl.windowCount && seen.add(curIdx)) {
          byIndex[curIdx]?.let { ordered.add(it) }
        }
        var nextIdx = tl.getNextWindowIndex(curIdx, Player.REPEAT_MODE_OFF, true)
        while (nextIdx != androidx.media3.common.C.INDEX_UNSET && seen.add(nextIdx)) {
          byIndex[nextIdx]?.let { ordered.add(it) }
          nextIdx = tl.getNextWindowIndex(nextIdx, Player.REPEAT_MODE_OFF, true)
        }
        var prevIdx = tl.getPreviousWindowIndex(curIdx, Player.REPEAT_MODE_OFF, true)
        while (prevIdx != androidx.media3.common.C.INDEX_UNSET && seen.add(prevIdx)) {
          byIndex[prevIdx]?.let { played.add(it) }
          prevIdx = tl.getPreviousWindowIndex(prevIdx, Player.REPEAT_MODE_OFF, true)
        }
        queueWindows.forEach { w -> if (seen.add(w.firstPeriodIndex)) ordered.add(w) }
        if (ordered.isNotEmpty()) {
          mutableQueueWindows.clear()
          mutableQueueWindows.addAll(ordered)
        }
        historyWindows.clear()
        historyWindows.addAll(played)
      }
    }

    // Helper: delegate to MusicService (single source of truth), preserve exact selection order,
    // and scroll the queue list back to the top so moved items are immediately visible.
    val moveToTopOfQueue: (List<String>) -> Unit = { targetUids ->
      if (!isListenTogetherGuest && targetUids.isNotEmpty()) {
        playerConnection.moveToTopOfQueue(targetUids)
        coroutineScope.launch {
          lazyListState.animateScrollToItem(0)
        }
      }
    }

    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val containerHeightPx =
      with(density) { configuration.screenHeightDp.dp.toPx() }.coerceAtLeast(1f)
    val statusBarTopDp = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()

    // Spotify 2-stage Queue sheet: opens at 62% (half) -> expands smoothly to 100% (full)
    // before inner song list scrolls -> scrolls list back to top -> collapses to 62% -> dismisses.
    val halfFraction = 0.62f
    val fullFraction = 1.0f
    val sheetFraction = remember { Animatable(halfFraction) }
    val sheetFractionChannel =
      remember { kotlinx.coroutines.channels.Channel<Float>(kotlinx.coroutines.channels.Channel.CONFLATED) }
    LaunchedEffect(sheetFractionChannel) {
      for (next in sheetFractionChannel) {
        sheetFraction.snapTo(next)
      }
    }
    val snapSpring = echo.music.iad1tya.ui.theme.CadenceMotion.sheetFloatSpring

    LaunchedEffect(state.isCollapsed) {
      if (state.isCollapsed) {
        sheetFraction.snapTo(halfFraction)
      }
    }

    val expandProgress = ((sheetFraction.value - halfFraction) / (fullFraction - halfFraction)).coerceIn(0f, 1f)
    val sheetCornerRadius = (24f - 12f * expandProgress).dp
    // Keep the Now Playing player bright & vivid behind the Queue sheet (no muddy black fade).
    val scrimAlpha = 0f

    val twoStageNestedScroll =
      remember(containerHeightPx, state) {
        object : NestedScrollConnection {
          override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            val dy = available.y
            // Dragging UP: expand sheet from half -> full BEFORE scrolling the song list
            if (dy < 0f && sheetFraction.value < fullFraction) {
              val current = sheetFraction.value
              val deltaFrac = -dy / containerHeightPx
              val next = (current + deltaFrac).coerceIn(halfFraction, fullFraction)
              val consumedFrac = next - current
              if (consumedFrac > 0f) {
                coroutineScope.launch { sheetFraction.snapTo(next) }
                return Offset(0f, -consumedFrac * containerHeightPx)
              }
            }
            return Offset.Zero
          }

          override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
          ): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            val dy = available.y
            // Dragging DOWN after list hits top: collapse full -> half first, then dismiss sheet
            if (dy > 0f && consumed.y == 0f) {
              if (sheetFraction.value > halfFraction + 0.005f) {
                val current = sheetFraction.value
                val deltaFrac = dy / containerHeightPx
                val next = (current - deltaFrac).coerceIn(halfFraction, fullFraction)
                val consumedFrac = current - next
                if (consumedFrac > 0f) {
                  coroutineScope.launch { sheetFraction.snapTo(next) }
                  return Offset(0f, consumedFrac * containerHeightPx)
                }
              } else {
                // Already at half detent: hand remaining pull-down to BottomSheetState to close
                state.dispatchRawDelta(dy)
                return Offset(0f, dy)
              }
            }
            return Offset.Zero
          }

          override suspend fun onPreFling(available: Velocity): Velocity {
            val vy = available.y
            val flingThresholdPx = with(density) { 700.dp.toPx() }
            // Upward fling while partially expanded -> snap cleanly to full height
            if (vy < -flingThresholdPx && sheetFraction.value < fullFraction - 0.01f) {
              coroutineScope.launch { sheetFraction.animateTo(fullFraction, snapSpring) }
              return available
            }
            // Downward fling while at top & mid-transition -> snap to half height
            if (
              vy > flingThresholdPx &&
                sheetFraction.value > halfFraction + 0.01f &&
                sheetFraction.value < fullFraction - 0.01f
            ) {
              coroutineScope.launch { sheetFraction.animateTo(halfFraction, snapSpring) }
              return available
            }
            // Downward fling while at half detent and list at top -> dismiss sheet
            if (
              vy > flingThresholdPx &&
                sheetFraction.value <= halfFraction + 0.01f &&
                lazyListState.firstVisibleItemIndex == 0 &&
                lazyListState.firstVisibleItemScrollOffset == 0
            ) {
              state.collapseSoft()
              return available
            }
            return Velocity.Zero
          }

          override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            val current = sheetFraction.value
            if (current > halfFraction + 0.01f && current < fullFraction - 0.01f) {
              val target = if (current >= (halfFraction + fullFraction) / 2f) fullFraction else halfFraction
              coroutineScope.launch { sheetFraction.animateTo(target, snapSpring) }
            }
            return Velocity.Zero
          }
        }
      }

    Box(modifier = Modifier.fillMaxSize()) {
      // Subtle dim scrim above the partial-height Queue sheet (tap to collapse)
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(
              indication = null,
              interactionSource = remember { MutableInteractionSource() },
            ) {
              state.collapseSoft()
            },
      )

      Surface(
        color = sheetBg,
        shape = RoundedCornerShape(topStart = sheetCornerRadius, topEnd = sheetCornerRadius),
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(sheetFraction.value),
      ) {
        Column(
          modifier =
            Modifier.fillMaxSize()
              .padding(top = statusBarTopDp * expandProgress),
        ) {
          // Draggable handle + header region: drag up to expand full, drag down to collapse half/dismiss
          Column(
            modifier =
              Modifier.fillMaxWidth().pointerInput(containerHeightPx, state, density) {
                var totalPullDown = 0f
                val pullDismissPx = SwipeGesturePolicy.DISMISS_THRESHOLD_DP * density.density
                val velocityTracker = VelocityTracker()
                detectVerticalDragGestures(
                  onDragStart = {
                    totalPullDown = 0f
                    velocityTracker.resetTracking()
                  },
                  onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    velocityTracker.addPointerInputChange(change)
                    if (dragAmount < 0f && sheetFraction.value < fullFraction) {
                      val next = (sheetFraction.value - dragAmount / containerHeightPx).coerceIn(halfFraction, fullFraction)
                      sheetFractionChannel.trySend(next)
                    } else if (dragAmount > 0f) {
                      if (sheetFraction.value > halfFraction + 0.005f) {
                        val next = (sheetFraction.value - dragAmount / containerHeightPx).coerceIn(halfFraction, fullFraction)
                        sheetFractionChannel.trySend(next)
                      } else {
                        totalPullDown += dragAmount
                        state.dispatchRawDelta(dragAmount)
                      }
                    }
                  },
                  onDragEnd = {
                    val vy = velocityTracker.calculateVelocity().y
                    val vyDpPerSec = vy / density.density
                    velocityTracker.resetTracking()
                    val cur = sheetFraction.value
                    if (totalPullDown > pullDismissPx || (totalPullDown > 0f && vyDpPerSec > SwipeGesturePolicy.DISMISS_FLING_DP_PER_SEC)) {
                      state.collapse(initialVelocityPxPerSec = -vy)
                    } else if (cur > halfFraction + 0.01f && cur < fullFraction - 0.01f) {
                      val target =
                        when {
                          vyDpPerSec < -SwipeGesturePolicy.DISMISS_FLING_DP_PER_SEC -> fullFraction
                          vyDpPerSec > SwipeGesturePolicy.DISMISS_FLING_DP_PER_SEC -> halfFraction
                          cur >= (halfFraction + fullFraction) / 2f -> fullFraction
                          else -> halfFraction
                        }
                      coroutineScope.launch { sheetFraction.animateTo(target, snapSpring) }
                    } else {
                      state.performFling(-vy, null)
                    }
                    totalPullDown = 0f
                  },
                  onDragCancel = {
                    velocityTracker.resetTracking()
                    val target = if (sheetFraction.value >= (halfFraction + fullFraction) / 2f) fullFraction else halfFraction
                    coroutineScope.launch { sheetFraction.animateTo(target, snapSpring) }
                    totalPullDown = 0f
                  },
                )
              },
          ) {
          // Top drag handle
          Box(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier =
                Modifier.width(40.dp)
                  .height(4.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
            )
          }

          // Header: Normal ("Queue" / "Playing ...") | Clear | Edit  OR  Edit mode ("Edit queue" | X)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
          ) {
            if (isEditMode) {
              Text(
                text = "Edit queue",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
              )
              IconButton(
                onClick = {
                  isEditMode = false
                  editSelectedUids.clear()
                  if (inSelectMode) onExitSelectionMode()
                },
                modifier = Modifier.size(48.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = stringResource(R.string.close),
                  tint = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.size(24.dp),
                )
              }
            } else {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.queue_title),
                  color = MaterialTheme.colorScheme.onSurface,
                  fontSize = 22.sp,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text =
                    if (!queueTitle.isNullOrBlank()) "Playing $queueTitle"
                    else stringResource(R.string.playing_song),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                val hasUpcomingSongs =
                  currentWindowIndex != -1 && currentWindowIndex < queueWindows.lastIndex
                if ((manualQueuedUids.isNotEmpty() || hasUpcomingSongs) && !isListenTogetherGuest) {
                  if (manualQueuedUids.isNotEmpty()) {
                    Surface(
                      color = tileBg,
                      shape = CircleShape,
                      modifier =
                        Modifier.clip(CircleShape).clickable {
                          val prevOrder = queueWindows.map { it.uid.toString() }
                          val removedSnapshot =
                            manualQueuedUids.toSet().let { toClear ->
                              val tl = playerConnection.player.currentTimeline
                              if (!tl.isEmpty) {
                                (0 until tl.windowCount)
                                  .filter { i ->
                                    tl.getWindow(i, Timeline.Window()).uid.toString() in toClear &&
                                      i != playerConnection.player.currentMediaItemIndex
                                  }
                                  .map { i -> i to playerConnection.player.getMediaItemAt(i) }
                              } else emptyList()
                            }
                          playerConnection.clearManualQueue()
                          if (removedSnapshot.isNotEmpty()) {
                            echo.music.iad1tya.ui.component.showCadenceFeedback(
                              message = "Cleared queued songs",
                              snackbarHostState = snackbarHostState,
                              scope = coroutineScope,
                              context = context,
                              isLong = true,
                              actionLabel = context.getString(R.string.undo),
                              priority = true,
                              onAction = {
                                removedSnapshot.sortedBy { it.first }.forEach { (idx, item) ->
                                  val safeIdx = idx.coerceIn(0, playerConnection.player.mediaItemCount)
                                  playerConnection.player.addMediaItem(safeIdx, item)
                                }
                              },
                            )
                          }
                        },
                    ) {
                      Text(
                        text = stringResource(R.string.clear),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                      )
                    }
                  }
                }

                Surface(
                  color = tileBg,
                  shape = CircleShape,
                  modifier =
                    Modifier.clip(CircleShape).clickable {
                      isEditMode = true
                      locked = false
                      editSelectedUids.clear()
                    },
                ) {
                  Text(
                    text = "Edit",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                  )
                }
              }
            }
          }

          // Currently playing song row (pinned with circular Play/Pause)
          mediaMetadata?.let { currentMeta ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    if (isCasting) {
                      if (castIsPlaying) castHandler?.pause() else castHandler?.play()
                    } else {
                      playerConnection.togglePlayPause()
                    }
                  }
                  .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
              AsyncImage(
                model = currentMeta.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)),
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = accentGreen,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = currentMeta.title,
                    color = accentGreen,
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  text = currentMeta.artists.joinToString { it.name },
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 13.sp,
                  lineHeight = 18.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(Modifier.width(12.dp))
              Box(
                modifier =
                  Modifier.size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                      if (isCasting) {
                        if (castIsPlaying) castHandler?.pause() else castHandler?.play()
                      } else {
                        playerConnection.togglePlayPause()
                      }
                    },
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier.size(40.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.onSurface),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector =
                      if (if (isCasting) castIsPlaying else isPlaying) Icons.Filled.Pause
                      else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) stringResource(R.string.pause) else stringResource(R.string.play),
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
            }
          }

          HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            thickness = 0.8.dp,
            modifier = Modifier.padding(horizontal = 16.dp),
          )

          // Section subtitle (shown dynamically inside LazyColumn when manual queue items exist)
          val hasManualQueue =
            mutableQueueWindows.any { it.uid != currentPlayingUid && it.uid.toString() in manualQueuedUids }
          val nextUpLabel =
            if (!queueTitle.isNullOrBlank()) stringResource(R.string.next_up_prefix, queueTitle.orEmpty())
            else stringResource(R.string.next_up_recommended)
          if (!hasManualQueue) {
            Text(
              text = nextUpLabel,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
          }
          } // End draggable Queue header region

          // Clean upcoming track list
          Box(modifier = Modifier.weight(1f)) {
            val displayQueue =
              mutableQueueWindows.filter { it.uid != currentPlayingUid }
            val manualSet = manualQueuedUids.toSet()
            val manualItems = displayQueue.filter { it.uid.toString() in manualSet }
            val contextItems = displayQueue.filterNot { it.uid.toString() in manualSet }

            val queueRow: @Composable androidx.compose.foundation.lazy.LazyItemScope.(Timeline.Window) -> Unit = { window ->
                val isActive = window.uid == currentPlayingUid
                ReorderableItem(
                  state = reorderableState,
                  key = window.uid.toString(),
                ) { isDragging ->
                  val dragScale by
                    animateFloatAsState(
                      targetValue = if (isDragging) 1.025f else 1f,
                      animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                      label = "queue_drag_scale",
                    )
                  val dragBg by
                    animateColorAsState(
                      targetValue =
                        if (isDragging) {
                          if (isNothing) nothingTokens.surface2
                          else MaterialTheme.colorScheme.surfaceContainerHighest
                        } else {
                          sheetBg
                        },
                      animationSpec = tween(durationMillis = 150),
                      label = "queue_drag_bg",
                    )
                  val uidKey = window.uid.toString()
                  val isManuallyQueued = uidKey in manualQueuedUids
                  val isRecommendedTrack = uidKey in recommendedQueueUids
                  val isEditChecked = uidKey in editSelectedUids
                  val currentItem by rememberUpdatedState(window)
                  val hapticsHelper = com.music.echo.utils.LocalHapticHelper.current
                  val rowDensity = androidx.compose.ui.platform.LocalDensity.current
                  val edgeGuardPx = remember(rowDensity) { with(rowDensity) { SwipeGesturePolicy.DOCK_EDGE_EXCLUSION_DP.dp.toPx() } }
                  var startedInEdgeZone by remember { mutableStateOf(false) }
                  val dismissBoxState =
                    rememberSwipeToDismissBoxState(
                      positionalThreshold = { totalDistance -> totalDistance * 0.55f },
                      confirmValueChange = { targetValue ->
                        if (startedInEdgeZone && targetValue != SwipeToDismissBoxValue.Settled) {
                          return@rememberSwipeToDismissBoxState false
                        }
                        when (targetValue) {
                          SwipeToDismissBoxValue.StartToEnd -> {
                            if (!isListenTogetherGuest && !locked) {
                              hapticsHelper.performHaptic(com.music.echo.utils.HapticType.CLICK)
                              moveToTopOfQueue(listOf(currentItem.uid.toString()))
                              echo.music.iad1tya.ui.component.showCadenceFeedback(
                                message = context.getString(R.string.play_next),
                                snackbarHostState = snackbarHostState,
                                scope = coroutineScope,
                                context = context,
                              )
                            }
                            // Snap row cleanly back instead of dismissing it out of the list
                            false
                          }
                          SwipeToDismissBoxValue.EndToStart -> !isListenTogetherGuest
                          SwipeToDismissBoxValue.Settled -> true
                        }
                      },
                    )

                  var processedDismiss by remember { mutableStateOf(false) }
                  LaunchedEffect(dismissBoxState.currentValue) {
                    val dv = dismissBoxState.currentValue
                    if (
                      !processedDismiss &&
                        !isListenTogetherGuest &&
                        dv == SwipeToDismissBoxValue.EndToStart
                    ) {
                      processedDismiss = true
                      val uidToRemove = currentItem.uid.toString()
                      val idxInDisplay = mutableQueueWindows.indexOfFirst { it.uid.toString() == uidToRemove }
                      val prevUidForUndo =
                        if (idxInDisplay > 0) mutableQueueWindows[idxInDisplay - 1].uid.toString()
                        else null
                      val removed = playerConnection.removeQueueItemByUid(uidToRemove)
                      echo.music.iad1tya.ui.component.showCadenceFeedback(
                        message = context.getString(R.string.removed_from_queue),
                        snackbarHostState = snackbarHostState,
                        scope = coroutineScope,
                        context = context,
                        isLong = true,
                        actionLabel = context.getString(R.string.undo),
                        priority = true,
                        onAction = {
                          if (removed != null) {
                            playerConnection.restoreQueueItem(
                              item = removed.second,
                              preferredTimelineIdx = removed.first,
                              afterUidString = prevUidForUndo,
                            )
                          }
                        },
                      )
                    }
                    if (dv == SwipeToDismissBoxValue.Settled) {
                      processedDismiss = false
                    }
                  }

                  val onToggleEditCheck: () -> Unit = {
                    if (uidKey in editSelectedUids) editSelectedUids.remove(uidKey)
                    else editSelectedUids.add(uidKey)
                  }

                  val meta = window.mediaItem.metadata
                  val rowContent: @Composable () -> Unit = {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      modifier =
                        Modifier.fillMaxWidth()
                          .graphicsLayer {
                            scaleX = dragScale
                            scaleY = dragScale
                            shadowElevation = if (isDragging) 14f else 0f
                          }
                          .semantics {
                            if (!isListenTogetherGuest && !locked) {
                              val actions = mutableListOf<CustomAccessibilityAction>()
                              actions.add(
                                CustomAccessibilityAction("Play next") {
                                  moveToTopOfQueue(listOf(currentItem.uid.toString()))
                                  true
                                },
                              )
                              val idxNow = mutableQueueWindows.indexOfFirst { it.uid == currentItem.uid }
                              if (idxNow > 1 && mutableQueueWindows[idxNow - 1].uid != currentPlayingUid) {
                                actions.add(
                                  CustomAccessibilityAction("Move up") {
                                    val prev = mutableQueueWindows[idxNow - 1]
                                    playerConnection.reorderQueueItem(
                                      fromUidString = currentItem.uid.toString(),
                                      toUidString = prev.uid.toString(),
                                      afterTarget = false,
                                    )
                                    true
                                  },
                                )
                              }
                              if (idxNow in 0 until mutableQueueWindows.lastIndex) {
                                actions.add(
                                  CustomAccessibilityAction("Move down") {
                                    val next = mutableQueueWindows[idxNow + 1]
                                    playerConnection.reorderQueueItem(
                                      fromUidString = currentItem.uid.toString(),
                                      toUidString = next.uid.toString(),
                                      afterTarget = true,
                                    )
                                    true
                                  },
                                )
                              }
                              actions.add(
                                CustomAccessibilityAction("Remove from queue") {
                                  val uidStr = currentItem.uid.toString()
                                  val idxDisplay = mutableQueueWindows.indexOfFirst { it.uid.toString() == uidStr }
                                  val prevUid = if (idxDisplay > 0) mutableQueueWindows[idxDisplay - 1].uid.toString() else null
                                  val removed = playerConnection.removeQueueItemByUid(uidStr)
                                  echo.music.iad1tya.ui.component.showCadenceFeedback(
                                    message = context.getString(R.string.removed_from_queue),
                                    snackbarHostState = snackbarHostState,
                                    scope = coroutineScope,
                                    context = context,
                                    isLong = true,
                                    actionLabel = context.getString(R.string.undo),
                                    priority = true,
                                    onAction = {
                                      if (removed != null) {
                                        playerConnection.restoreQueueItem(
                                          item = removed.second,
                                          preferredTimelineIdx = removed.first,
                                          afterUidString = prevUid,
                                        )
                                      }
                                    },
                                  )
                                  true
                                },
                              )
                              customActions = actions
                            }
                          }
                          .clip(RoundedCornerShape(if (isDragging) 12.dp else 0.dp))
                          .background(dragBg)
                          .combinedClickable(
                            onClick = {
                              if (isEditMode) {
                                onToggleEditCheck()
                              } else if (!isListenTogetherGuest) {
                                if (isCasting) {
                                  val navigated =
                                    castHandler?.navigateToMediaIfInQueue(window.mediaItem.mediaId)
                                      ?: false
                                  if (!navigated) {
                                    playerConnection.player.seekToDefaultPosition(
                                      window.firstPeriodIndex,
                                    )
                                  }
                                } else {
                                  playerConnection.player.seekToDefaultPosition(
                                    window.firstPeriodIndex,
                                  )
                                  playerConnection.player.playWhenReady = true
                                }
                              }
                            },
                            onLongClick = {
                              if (!isEditMode && !isListenTogetherGuest) {
                                hapticsHelper.performHaptic(com.music.echo.utils.HapticType.LONG_PRESS)
                                isEditMode = true
                                editSelectedUids.clear()
                                editSelectedUids.add(uidKey)
                              }
                            },
                          )
                          .padding(start = if (isEditMode) 4.dp else 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                    ) {
                      if (isEditMode) {
                        Checkbox(
                          checked = isEditChecked,
                          onCheckedChange = { onToggleEditCheck() },
                        )
                      }
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)),
                      ) {
                        AsyncImage(
                          model = meta?.thumbnailUrl,
                          contentDescription = null,
                          contentScale = ContentScale.Crop,
                          modifier = Modifier.fillMaxSize(),
                        )
                        if (isActive) {
                          Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                          ) {
                            if (isPlaying) {
                              echo.music.iad1tya.ui.component.PlayingIndicator(
                                color = Color.White,
                                isPlaying = true,
                                bars = 3,
                                barWidth = 3.dp,
                                barSpacing = 2.dp,
                                modifier = Modifier.height(16.dp),
                              )
                            } else {
                              Icon(
                                painter = painterResource(R.drawable.play),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                              )
                            }
                          }
                        }
                      }
                      Spacer(Modifier.width(12.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = meta?.title.orEmpty(),
                          color = if (isActive) accentGreen else MaterialTheme.colorScheme.onSurface,
                          fontSize = 16.sp,
                          lineHeight = 21.sp,
                          fontWeight = FontWeight.Medium,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                          if (isManuallyQueued) {
                            Icon(
                              painter = painterResource(R.drawable.queue_music),
                              contentDescription = "Queued",
                              tint = accentGreen,
                              modifier = Modifier.size(14.dp),
                            )
                          }
                          if (isRecommendedTrack) {
                            Icon(
                              painter = painterResource(R.drawable.ic_smart_shuffle_sparkle),
                              contentDescription = "Recommended",
                              tint = accentGreen,
                              modifier = Modifier.size(12.dp),
                            )
                            Text(
                              text = "Recommended ·",
                              color = accentGreen,
                              fontSize = 12.sp,
                              lineHeight = 16.sp,
                              fontWeight = FontWeight.Medium,
                              maxLines = 1,
                            )
                          }
                          Text(
                            text = meta?.artists?.joinToString { it.name }.orEmpty(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                      if (isRecommendedTrack && !isListenTogetherGuest && !isEditMode) {
                        IconButton(
                          onClick = {
                            hapticsHelper.performHaptic(com.music.echo.utils.HapticType.CLICK)
                            playerConnection.dismissRecommendedTrack(uidKey)
                            echo.music.iad1tya.ui.component.showCadenceFeedback(
                              message = "Removed from recommendations",
                              snackbarHostState = snackbarHostState,
                              scope = coroutineScope,
                              context = context,
                            )
                          },
                          modifier = Modifier.size(32.dp),
                        ) {
                          Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = "Dismiss recommendation",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                          )
                        }
                      }
                      if (!isListenTogetherGuest && !locked) {
                        Icon(
                          painter = painterResource(R.drawable.drag_handle),
                          contentDescription = "Reorder",
                          tint = if (isDragging) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier =
                            Modifier.draggableHandle(
                                onDragStarted = {
                                  hapticsHelper.performHaptic(com.music.echo.utils.HapticType.LONG_PRESS)
                                },
                              )
                              .padding(12.dp),
                        )
                      }
                    }
                  }

                  if (locked || isEditMode) {
                    rowContent()
                  } else {
                    SwipeToDismissBox(
                      state = dismissBoxState,
                      enableDismissFromStartToEnd = true,
                      enableDismissFromEndToStart = true,
                      modifier =
                        Modifier.pointerInput(edgeGuardPx) {
                          awaitPointerEventScope {
                            while (true) {
                              val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                              val down = event.changes.firstOrNull { it.pressed && !it.previousPressed }
                              if (down != null) {
                                startedInEdgeZone =
                                  down.position.x < edgeGuardPx || down.position.x > size.width - edgeGuardPx
                              }
                            }
                          }
                        },
                      backgroundContent = {
                        val dir = dismissBoxState.dismissDirection
                        val target = dismissBoxState.targetValue
                        val showRight =
                          dir == SwipeToDismissBoxValue.StartToEnd ||
                            target == SwipeToDismissBoxValue.StartToEnd
                        val showLeft =
                          dir == SwipeToDismissBoxValue.EndToStart ||
                            target == SwipeToDismissBoxValue.EndToStart ||
                            dismissBoxState.currentValue == SwipeToDismissBoxValue.EndToStart
                        when {
                          showRight -> {
                            // Swipe RIGHT -> Green "Play next" (matches Spotify)
                            Box(
                              modifier =
                                Modifier.fillMaxSize()
                                  .background(accentGreen)
                                  .padding(horizontal = 20.dp),
                              contentAlignment = Alignment.CenterStart,
                            ) {
                              Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                              ) {
                                Icon(
                                  painter = painterResource(R.drawable.playlist_add),
                                  contentDescription = "Play next",
                                  tint = Color(0xFF0B0B0D),
                                  modifier = Modifier.size(22.dp),
                                )
                                Text(
                                  text = "Play next",
                                  color = Color(0xFF0B0B0D),
                                  style = MaterialTheme.typography.labelLarge,
                                  fontWeight = FontWeight.Bold,
                                  maxLines = 1,
                                )
                              }
                            }
                          }
                          showLeft -> {
                            // Swipe LEFT -> Red "Remove" (matches Spotify)
                            Box(
                              modifier =
                                Modifier.fillMaxSize()
                                  .background(deleteRed)
                                  .padding(horizontal = 20.dp),
                              contentAlignment = Alignment.CenterEnd,
                            ) {
                              Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                              ) {
                                Text(
                                  text = "Remove",
                                  color = Color(0xFF0B0B0D),
                                  style = MaterialTheme.typography.labelLarge,
                                  fontWeight = FontWeight.Bold,
                                  maxLines = 1,
                                )
                                Icon(
                                  painter = painterResource(R.drawable.delete),
                                  contentDescription = stringResource(R.string.remove_from_queue),
                                  tint = Color(0xFF0B0B0D),
                                  modifier = Modifier.size(22.dp),
                                )
                              }
                            }
                          }
                        }
                      },
                    ) {
                      rowContent()
                    }
                  }
                }
            }

            LazyColumn(
              state = lazyListState,
              modifier = Modifier.fillMaxSize().nestedScroll(twoStageNestedScroll),
            ) {
              if (manualItems.isNotEmpty()) {
                item(key = "header_next_in_queue") {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
                  ) {
                    Text(
                      text = "Next in queue",
                      color = MaterialTheme.colorScheme.onSurface,
                      fontSize = 14.sp,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.weight(1f),
                    )
                    if (!isListenTogetherGuest) {
                      Text(
                        text = "Clear",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier =
                          Modifier.clip(RoundedCornerShape(50))
                            .clickable {
                              playerConnection.clearManualQueue()
                              echo.music.iad1tya.ui.component.showCadenceFeedback(
                                message = "Cleared queued songs",
                                snackbarHostState = snackbarHostState,
                                scope = coroutineScope,
                                context = context,
                              )
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                      )
                    }
                  }
                }
                itemsIndexed(
                  items = manualItems,
                  key = { _, item -> item.uid.toString() },
                  contentType = { _, _ -> "queue_item" },
                ) { _, window ->
                  queueRow(window)
                }
              }

              if (manualItems.isNotEmpty() && contextItems.isNotEmpty()) {
                item(key = "header_next_from") {
                  Text(
                    text =
                      if (!queueTitle.isNullOrBlank()) "Next from: ${queueTitle.orEmpty()}"
                      else stringResource(R.string.next_up_recommended),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                  )
                }
              }

              itemsIndexed(
                items = contextItems,
                key = { _, item -> item.uid.toString() },
                contentType = { _, _ -> "queue_item" },
              ) { _, window ->
                queueRow(window)
              }

              if (historyWindows.isNotEmpty()) {
                item(key = "header_recently_played") {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                      Modifier.fillMaxWidth()
                        .clickable { showHistory = !showHistory }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                  ) {
                    Text(
                      text = "Recently played (${historyWindows.size})",
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      fontSize = 13.sp,
                      fontWeight = FontWeight.SemiBold,
                      modifier = Modifier.weight(1f),
                    )
                    Text(
                      text = if (showHistory) "Hide" else "Show",
                      color = accentGreen,
                      fontSize = 13.sp,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }
                if (showHistory) {
                  itemsIndexed(
                    items = historyWindows,
                    key = { _, it -> "hist_${it.uid}" },
                  ) { _, historyItem ->
                    val histMeta = historyItem.mediaItem.metadata
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      modifier =
                        Modifier.fillMaxWidth()
                          .alpha(0.75f)
                          .clickable(enabled = !isListenTogetherGuest) {
                            val tl = playerConnection.player.currentTimeline
                            val tmpWin = Timeline.Window()
                            val liveIdx =
                              if (!tl.isEmpty) {
                                (0 until tl.windowCount).firstOrNull { i ->
                                  tl.getWindow(i, tmpWin).uid == historyItem.uid
                                } ?: -1
                              } else -1
                            if (liveIdx != -1) {
                              playerConnection.player.seekToDefaultPosition(liveIdx)
                              playerConnection.player.play()
                            }
                          }
                          .padding(start = 16.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
                    ) {
                      AsyncImage(
                        model = histMeta?.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)),
                      )
                      Spacer(Modifier.width(12.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = histMeta?.title.orEmpty(),
                          color = MaterialTheme.colorScheme.onSurface,
                          fontSize = 15.sp,
                          lineHeight = 20.sp,
                          fontWeight = FontWeight.Medium,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                          text = histMeta?.artists?.joinToString { it.name }.orEmpty(),
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          fontSize = 13.sp,
                          lineHeight = 18.sp,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                }
              }

              if (automix.isNotEmpty()) {
                itemsIndexed(
                  items = automix,
                  key = { _, it -> "auto_${it.mediaId}" },
                ) { index, item ->
                  val meta = item.metadata
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                      Modifier.fillMaxWidth()
                        .animateItem()
                        .clickable(enabled = !isListenTogetherGuest) {
                          playerConnection.service.playNextAutomix(item, index)
                        }
                        .padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                  ) {
                    AsyncImage(
                      model = meta?.thumbnailUrl,
                      contentDescription = null,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = meta?.title.orEmpty(),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = meta?.artists?.joinToString { it.name }.orEmpty(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    if (!isListenTogetherGuest) {
                      IconButton(
                        onClick = { playerConnection.service.addToQueueAutomix(item, index) },
                      ) {
                        Icon(
                          painter = painterResource(R.drawable.queue_music),
                          contentDescription = stringResource(R.string.add_to_queue),
                          tint = MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.size(22.dp),
                        )
                      }
                    }
                  }
                }
              }
            }

            SnackbarHost(
              hostState = snackbarHostState,
              modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 6.dp),
            ) { data ->
              androidx.compose.material3.Snackbar(
                snackbarData = data,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                actionColor = accentGreen,
                shape = RoundedCornerShape(12.dp),
              )
            }
          }

          // Fixed bottom bar: Edit mode ("Move up" | "Remove") OR Normal (Shuffle | Repeat | Timer)
          Spacer(Modifier.height(4.dp))
          if (isEditMode) {
            val hasSelected = editSelectedUids.isNotEmpty()
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .background(sheetBg)
                  .navigationBarsPadding()
                  .padding(horizontal = 16.dp, vertical = 14.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Surface(
                color = tileBg,
                shape = CircleShape,
                modifier =
                  Modifier.height(44.dp)
                    .alpha(if (hasSelected) 1f else 0.45f)
                    .clip(CircleShape)
                    .clickable(enabled = hasSelected) {
                      val toMove = editSelectedUids.toList()
                      moveToTopOfQueue(toMove)
                      editSelectedUids.clear()
                      echo.music.iad1tya.ui.component.showCadenceFeedback(
                        message = "Playing next",
                        snackbarHostState = snackbarHostState,
                        scope = coroutineScope,
                        context = context,
                        isLong = true,
                      )
                    },
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 22.dp),
                ) {
                  Text(
                    text = "Play next",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }

              Surface(
                color = tileBg,
                shape = CircleShape,
                modifier =
                  Modifier.height(44.dp)
                    .alpha(if (hasSelected) 1f else 0.45f)
                    .clip(CircleShape)
                    .clickable(enabled = hasSelected) {
                      val uidSet = editSelectedUids.toSet()
                      val tl = playerConnection.player.currentTimeline
                      val tmpWin = Timeline.Window()
                      val removedPairs =
                        if (!tl.isEmpty) {
                          (0 until tl.windowCount)
                            .filter { i -> tl.getWindow(i, tmpWin).uid.toString() in uidSet }
                            .map { i -> i to playerConnection.player.getMediaItemAt(i) }
                        } else emptyList()
                      removedPairs.sortedByDescending { it.first }.forEach { (idx, _) ->
                        playerConnection.player.removeMediaItem(idx)
                      }
                      editSelectedUids.clear()
                      if (removedPairs.isNotEmpty()) {
                        echo.music.iad1tya.ui.component.showCadenceFeedback(
                          message = context.getString(R.string.removed_from_queue),
                          snackbarHostState = snackbarHostState,
                          scope = coroutineScope,
                          context = context,
                          isLong = true,
                          actionLabel = context.getString(R.string.undo),
                          priority = true,
                          onAction = {
                            removedPairs.sortedBy { it.first }.forEach { (idx, item) ->
                              val safeIdx = idx.coerceIn(0, playerConnection.player.mediaItemCount)
                              playerConnection.player.addMediaItem(safeIdx, item)
                            }
                          },
                        )
                      }
                    },
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 22.dp),
                ) {
                  Text(
                    text = "Remove",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
            }
          } else {
            // Floating Shuffle · Repeat · Timer bar over a subtle bottom gradient fade
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                      colors = listOf(Color.Transparent, sheetBg.copy(alpha = 0.90f), sheetBg),
                    ),
                  )
                  .navigationBarsPadding()
                  .padding(horizontal = 16.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              val repeatActive = repeatMode != Player.REPEAT_MODE_OFF
              QueueBottomTile(
                iconRes = if (smartShuffleEnabled) R.drawable.ic_smart_shuffle_sparkle else R.drawable.shuffle,
                label = if (smartShuffleEnabled) "Smart Shuffle" else "Shuffle",
                isActive = shuffleModeEnabled,
                activeColor = accentGreen,
                bgColor = if (shuffleModeEnabled) tileActiveBg else tileBg,
                enabled = !isListenTogetherGuest,
                onClick = { playerConnection.cycleShuffleMode() },
                modifier = Modifier.weight(1f),
              )
              QueueBottomTile(
                iconRes =
                  when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> R.drawable.repeat_one
                    else -> R.drawable.repeat
                  },
                label =
                  when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> "Repeat 1"
                    Player.REPEAT_MODE_ALL -> "Repeat all"
                    else -> "Repeat"
                  },
                isActive = repeatActive,
                activeColor = accentGreen,
                bgColor = if (repeatActive) tileActiveBg else tileBg,
                enabled = !isListenTogetherGuest,
                onClick = {
                  val nextMode =
                    when (repeatMode) {
                      Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                      Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                      else -> Player.REPEAT_MODE_OFF
                    }
                  playerConnection.player.repeatMode = nextMode
                  echo.music.iad1tya.ui.component.showCadenceFeedback(
                    message =
                      when (nextMode) {
                        Player.REPEAT_MODE_ALL -> "Repeat all"
                        Player.REPEAT_MODE_ONE -> "Repeat one"
                        else -> "Repeat off"
                      },
                    context = context,
                    durationMs = 1500L,
                  )
                },
                modifier = Modifier.weight(1f),
              )
              QueueBottomTile(
                iconRes = R.drawable.bedtime,
                label =
                  if (sleepTimerEnabled && sleepTimerTimeLeft > 0L) makeTimeString(sleepTimerTimeLeft)
                  else if (sleepTimerEnabled) "Timer On"
                  else "Timer",
                isActive = sleepTimerEnabled,
                activeColor = accentGreen,
                bgColor = if (sleepTimerEnabled) tileActiveBg else tileBg,
                enabled = true,
                onClick = { showSleepTimerDialog = true },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }
    }
  }

  if (showSleepTimerDialog) {
    SpotifySleepTimerSheet(
      isTimerActive = sleepTimerEnabled,
      onSelectMinutes = { mins ->
        playerConnection.service.sleepTimer.start(mins)
      },
      onSelectEndOfTrack = {
        playerConnection.service.sleepTimer.start(-1)
      },
      onClearTimer = {
        playerConnection.service.sleepTimer.clear()
      },
      onDismiss = { showSleepTimerDialog = false },
    )
  }

  if (showCommentSheet) {
    CommentSheet(videoId = mediaMetadata?.id ?: "", onDismiss = { showCommentSheet = false })
  }

  if (showClearQueueDialog) {
    DefaultDialog(
      onDismiss = { showClearQueueDialog = false },
      icon = {
        Icon(
          painter = painterResource(R.drawable.clear_all),
          contentDescription = null,
          modifier = Modifier.size(24.dp),
        )
      },
      title = { Text(stringResource(R.string.clear_queue)) },
      buttons = {
        TextButton(onClick = { showClearQueueDialog = false }) {
          Text(stringResource(R.string.cancel))
        }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = {
            showClearQueueDialog = false
            val clearedState = playerConnection.clearQueue()
            if (clearedState != null && clearedState.removedItems.isNotEmpty()) {
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = context.getString(R.string.queue_cleared),
                snackbarHostState = snackbarHostState,
                scope = coroutineScope,
                context = context,
                isLong = true,
                actionLabel = context.getString(R.string.undo),
                priority = true,
                onAction = { playerConnection.restoreQueue(clearedState) },
              )
            }
          },
        ) {
          Text(stringResource(R.string.clear))
        }
      },
    ) {
      Text(
        text = stringResource(R.string.clear_queue_confirm),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}

@Composable
private fun QueueBottomTile(
  iconRes: Int,
  label: String,
  isActive: Boolean,
  activeColor: Color,
  bgColor: Color,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = bgColor,
    shape = RoundedCornerShape(12.dp),
    modifier =
      modifier
        .height(64.dp)
        .alpha(if (enabled) 1f else 0.45f)
        .clip(RoundedCornerShape(12.dp))
        .clickable(enabled = enabled, onClick = onClick),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = label,
        tint = if (isActive) activeColor else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(22.dp),
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text = label,
        color = if (isActive) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun PlayerQueueButton(
  icon: Int,
  onClick: () -> Unit,
  isActive: Boolean,
  enabled: Boolean = true,
  shape: RoundedCornerShape,
  modifier: Modifier = Modifier,
  text: String? = null,
  textButtonColor: Color,
  iconButtonColor: Color,
  iconSize: androidx.compose.ui.unit.Dp,
  textBackgroundColor: Color,
  playerBackground: PlayerBackgroundStyle,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val buttonModifier = Modifier.clip(shape).clickable(enabled = enabled, onClick = onClick)

  val alphaFactor = if (enabled) 1f else 0.35f

  val appliedModifier =
    if (isNothing) {
      if (isActive) {
        modifier
          .then(
            buttonModifier
              .background(tokens.textPrimary)
              .border(width = 1.5.dp, color = NothingRed, shape = shape),
          )
          .alpha(alphaFactor)
      } else {
        modifier
          .then(
            buttonModifier
              .background(tokens.surface1)
              .border(width = 1.dp, color = tokens.border, shape = shape),
          )
          .alpha(alphaFactor)
      }
    } else if (isActive) {
      modifier.then(buttonModifier.background(textButtonColor)).alpha(alphaFactor)
    } else {
      modifier
        .then(
          buttonModifier.border(
            width = 1.dp,
            color = textButtonColor.copy(alpha = 0.3f),
            shape = shape,
          ),
        )
        .alpha(alphaFactor)
    }

  Box(modifier = appliedModifier, contentAlignment = Alignment.Center) {
    if (text != null) {
      Text(
        text = text,
        style = if (isNothing) NothingTextStyles.monoBadge else MaterialTheme.typography.labelSmall,
        color =
          if (isNothing) (if (isActive) tokens.canvas else tokens.textPrimary)
          else iconButtonColor.copy(alpha = if (enabled) 1f else 0.6f),
        fontSize = 10.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().basicMarquee(),
      )
    } else {
      val baseTint =
        if (isNothing) {
          if (isActive) tokens.canvas else tokens.textPrimary
        } else if (isActive) {
          iconButtonColor
        } else {
          when (playerBackground) {
            PlayerBackgroundStyle.BLUR,
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.GLOW_ANIMATED,
            PlayerBackgroundStyle.APPLE_MUSIC,
            PlayerBackgroundStyle.LIVE_MESH,
            PlayerBackgroundStyle.LIQUID_GLASS -> Color.White
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
          }
        }
      val finalTint = if (enabled) baseTint else baseTint.copy(alpha = 0.5f)
      Icon(
        painter = painterResource(id = icon),
        contentDescription = null,
        modifier = Modifier.size(iconSize),
        tint = finalTint,
      )
    }
  }
}
