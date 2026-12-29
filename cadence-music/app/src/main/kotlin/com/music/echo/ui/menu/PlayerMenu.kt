package echo.music.iad1tya.ui.menu

import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import com.music.echo.ui.component.SongDnaBottomSheet
import com.music.innertube.models.PODCAST_BROWSE_PREFIX
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.EnableExportAsMp3Key
import echo.music.iad1tya.constants.ExportDirectoryUriKey
import echo.music.iad1tya.constants.ExportedSongIdsKey
import echo.music.iad1tya.constants.ExportingSongIdsKey
import echo.music.iad1tya.constants.ListItemHeight
import echo.music.iad1tya.constants.QueueEditLockKey
import echo.music.iad1tya.constants.ShowLyricsOnPlayerKey
import echo.music.iad1tya.constants.VarispeedKey
import echo.music.iad1tya.listentogether.ConnectionState
import echo.music.iad1tya.listentogether.ListenTogetherEvent
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.ui.component.BottomSheetState
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.ListDialog
import echo.music.iad1tya.ui.component.Material3MenuGroup
import echo.music.iad1tya.ui.component.Material3MenuItemData
import echo.music.iad1tya.ui.component.NewAction
import echo.music.iad1tya.ui.component.NewActionGrid
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.round

@Composable
fun PlayerMenu(
  mediaMetadata: MediaMetadata?,
  navController: NavController,
  playerBottomSheetState: BottomSheetState,
  isQueueTrigger: Boolean? = false,
  isQueueLocked: Boolean? = null,
  inSelectMode: Boolean = false,
  onShowDetailsDialog: () -> Unit,
  onClearQueue: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  mediaMetadata ?: return
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val playerConnection = LocalPlayerConnection.current ?: return

  val audioManager = remember {
    context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
  }
  var systemVolume by remember {
    androidx.compose.runtime.mutableFloatStateOf(
      audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat(),
    )
  }
  var maxSystemVolume by remember {
    androidx.compose.runtime.mutableFloatStateOf(
      audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).toFloat(),
    )
  }

  androidx.compose.runtime.DisposableEffect(context) {
    val volumeChangeReceiver =
      object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: android.content.Intent) {
          if (intent.action == "android.media.VOLUME_CHANGED_ACTION") {
            val streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
            if (streamType == android.media.AudioManager.STREAM_MUSIC) {
              systemVolume =
                audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat()
              maxSystemVolume =
                audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).toFloat()
            }
          }
        }
      }
    androidx.core.content.ContextCompat.registerReceiver(
      context,
      volumeChangeReceiver,
      android.content.IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
      androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
    )
    onDispose { context.unregisterReceiver(volumeChangeReceiver) }
  }

  val castHandler =
    remember(playerConnection) {
      try {
        playerConnection.service.castConnectionHandler
      } catch (e: Exception) {
        null
      }
    }
  val varispeedMode by rememberPreference(VarispeedKey, defaultValue = false)
  var showSpeedDialog by rememberSaveable { mutableStateOf(false) }

  val isCasting by castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
  val castVolume by
    castHandler?.castVolume?.collectAsStateWithLifecycle() ?: remember { mutableFloatStateOf(1f) }
  val castDeviceName by
    castHandler?.castDeviceName?.collectAsStateWithLifecycle() ?: remember { mutableStateOf<String?>(null) }

  if (mediaMetadata.id.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX)) {
    val radioEntry =
      remember(mediaMetadata.id) {
        echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.getEntry(mediaMetadata.id)
      }
    val favoriteRadios by
      echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.favorites.collectAsStateWithLifecycle()
    val isSaved = favoriteRadios.any { it.mediaId == mediaMetadata.id }
    val sleepTimerEnabled = playerConnection.service.sleepTimer.isActive
    val liveTitle by playerConnection.service.liveStreamTitle.collectAsStateWithLifecycle()
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
      ) {
        echo.music.iad1tya.ui.player.RadioArtworkCard(
          stationName = mediaMetadata.title,
          mediaId = mediaMetadata.id,
          primaryUrl = radioEntry?.artworkUrl ?: mediaMetadata.thumbnailUrl,
          fallbackUrl = radioEntry?.fallbackArtworkUrl,
          isPlaying = true,
          compact = true,
          modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = mediaMetadata.title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = liveTitle?.takeIf { it.isNotBlank() }?.let { "â™ª $it" } ?: radioEntry?.subtitle ?: "Live Radio",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.75.dp)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .clickable {
              val savedNow =
                echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.toggleFavoriteById(
                  mediaMetadata.id,
                )
              if (savedNow != null) {
                Toast.makeText(
                  context,
                  if (savedNow) "Saved station" else "Removed station",
                  Toast.LENGTH_SHORT,
                ).show()
              }
              onDismiss()
            }
            .padding(vertical = 14.dp, horizontal = 4.dp),
      ) {
        Icon(
          painter = painterResource(if (isSaved) R.drawable.check else R.drawable.add),
          contentDescription = null,
          tint =
            if (isSaved) echo.music.iad1tya.ui.theme.CadenceTokens.positive
            else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
          text = if (isSaved) "Saved station" else "Save station",
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 15.5.sp,
        )
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .clickable {
              if (sleepTimerEnabled) {
                playerConnection.service.sleepTimer.clear()
                Toast.makeText(context, "Sleep timer cancelled", Toast.LENGTH_SHORT).show()
              } else {
                playerConnection.service.sleepTimer.start(30)
                Toast.makeText(context, "Sleep timer set for 30 min", Toast.LENGTH_SHORT).show()
              }
              onDismiss()
            }
            .padding(vertical = 14.dp, horizontal = 4.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.bedtime),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
          text = if (sleepTimerEnabled) "Cancel sleep timer" else "Sleep timer (30 min)",
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 15.5.sp,
        )
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .clickable {
              val shareText =
                buildString {
                  append("${mediaMetadata.title} (Live Radio)")
                  radioEntry?.homepageUrl?.takeIf { it.isNotBlank() }?.let { append("\n$it") }
                }
              val intent =
                android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                }
              context.startActivity(android.content.Intent.createChooser(intent, null))
              onDismiss()
            }
            .padding(vertical = 14.dp, horizontal = 4.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.share),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
          text = "Share station",
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 15.5.sp,
        )
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .clickable {
              playerConnection.player.stop()
              onDismiss()
            }
            .padding(vertical = 14.dp, horizontal = 4.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_stop_media),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
          text = "Stop radio",
          color = MaterialTheme.colorScheme.error,
          fontSize = 15.5.sp,
        )
      }
    }
    return
  }

  val activeQueue by playerConnection.service.activeQueue.collectAsStateWithLifecycle()
  val isPodcastQueueContext =
    activeQueue.playbackContext?.type ==
      echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PODCAST_SHOW
  val isEpisode = mediaMetadata.let { metadata ->
    val durationMs = maxOf(playerConnection.player.duration, metadata.duration * 1000L)
    PodcastProgress.isPodcastPlayback(
      metadata = metadata,
      durationMs = durationMs,
      launchedFromPodcast = isPodcastQueueContext,
    )
  }

  val librarySong by database.song(mediaMetadata.id).collectAsStateWithLifecycle(initialValue = null)
  val coroutineScope = rememberCoroutineScope()

  val download by
    LocalDownloadUtil.current.getDownload(mediaMetadata.id).collectAsStateWithLifecycle(initialValue = null)

  val artists = remember(mediaMetadata.artists) { mediaMetadata.artists.filter { it.id != null } }

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }

  val (enableExportAsMp3) = rememberPreference(key = EnableExportAsMp3Key, defaultValue = false)
  val (exportDirectoryUri) = rememberPreference(key = ExportDirectoryUriKey, defaultValue = "")
  val (exportingSongIds) = rememberPreference(key = ExportingSongIdsKey, defaultValue = "")
  val (exportedSongIds) = rememberPreference(key = ExportedSongIdsKey, defaultValue = "")
  val (showLyricsOnPlayer, onShowLyricsOnPlayerChange) =
    rememberPreference(key = ShowLyricsOnPlayerKey, defaultValue = true)

  val (exportProgressString) =
    rememberPreference(key = echo.music.iad1tya.constants.ExportProgressKey, defaultValue = "")
  val exportProgress =
    remember(exportProgressString, mediaMetadata.id) {
      exportProgressString
        .split(',')
        .find { it.startsWith("${mediaMetadata.id}:") }
        ?.split(':')
        ?.getOrNull(1)
        ?.toIntOrNull() ?: 0
    }

  val isExporting =
    remember(exportingSongIds, mediaMetadata.id) {
      exportingSongIds.split(",").contains(mediaMetadata.id)
    }
  val isExported =
    remember(exportedSongIds, mediaMetadata.id) {
      exportedSongIds.split(",").contains(mediaMetadata.id)
    }

  var showReExportDialog by
    androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
  if (showReExportDialog) {
    echo.music.iad1tya.ui.component.DefaultDialog(
      onDismiss = { showReExportDialog = false },
      title = { androidx.compose.material3.Text("Re-export") },
      buttons = {
        androidx.compose.material3.TextButton(onClick = { showReExportDialog = false }) {
          androidx.compose.material3.Text("No")
        }
        androidx.compose.material3.Button(
          onClick = {
            showReExportDialog = false
            if (exportDirectoryUri.isBlank()) {
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = context.getString(R.string.export_directory_not_set),
                snackbarHostState = null,
                scope = coroutineScope,
                context = context,
              )
              onDismiss()
            } else {
              onDismiss()
              echo.music.iad1tya.playback.AudioExportService.start(
                context = context,
                songId = mediaMetadata.id,
                songTitle = mediaMetadata.title,
                songArtist = artists.joinToString(", ") { it.name },
                songAlbum = mediaMetadata.album?.title ?: "",
                artworkUrl = mediaMetadata.thumbnailUrl ?: "",
                targetDirectoryUri = exportDirectoryUri,
              )
            }
          },
        ) {
          androidx.compose.material3.Text("Yes")
        }
      },
    ) {
      androidx.compose.material3.Text("Wanna re-export it again?")
    }
  }

  var showAudioDeviceBottomSheet by rememberSaveable { mutableStateOf(false) }
  if (showAudioDeviceBottomSheet) {
    echo.music.iad1tya.echomusic.AudioDeviceBottomSheet(
      onDismiss = { showAudioDeviceBottomSheet = false },
    )
  }

  var showClearQueueDialog by rememberSaveable { mutableStateOf(false) }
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
            onDismiss()
            playerConnection.clearQueue()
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

  var showListenTogetherDialog by rememberSaveable { mutableStateOf(false) }

  val listenTogetherManager = LocalListenTogetherManager.current
  val ringtoneViewModel = echo.music.iad1tya.LocalRingtoneViewModel.current
  val isListenTogetherGuest by
    listenTogetherManager?.guestPlaybackRestricted?.collectAsStateWithLifecycle(initialValue = false)
      ?: remember { mutableStateOf(false) }
  val pendingSuggestions by
    listenTogetherManager?.pendingSuggestions?.collectAsStateWithLifecycle(initialValue = emptyList())
      ?: remember { mutableStateOf(emptyList()) }

  SavedInCurrentMediaSheet(
    isVisible = showChoosePlaylistDialog,
    mediaMetadata = mediaMetadata,
    durationMs = mediaMetadata.duration.takeIf { it > 0 }?.times(1000L) ?: 0L,
    launchedFromPodcast = isPodcastQueueContext,
    onDismiss = { showChoosePlaylistDialog = false },
  )

  ListenTogetherDialog(
    visible = showListenTogetherDialog,
    mediaMetadata = mediaMetadata,
    onDismiss = { showListenTogetherDialog = false },
  )

  var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }

  if (showSelectArtistDialog) {
    ListDialog(
      onDismiss = { showSelectArtistDialog = false },
    ) {
      items(
        items = artists,
        key = { it.id ?: "name_${it.name}" },
        contentType = { "artist" },
      ) { artist ->
        Box(
          contentAlignment = Alignment.CenterStart,
          modifier =
            Modifier.fillParentMaxWidth()
              .height(ListItemHeight)
              .clickable {
                navController.navigate("artist/${artist.id}")
                showSelectArtistDialog = false
                playerBottomSheetState.collapseSoft()
                onDismiss()
              }
              .padding(horizontal = 24.dp),
        ) {
          Text(
            text = artist.name,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }

  var showSongDnaDialog by rememberSaveable { mutableStateOf(false) }
  var showVersionPickerSheet by rememberSaveable { mutableStateOf(false) }
  var showSleepTimerSheet by rememberSaveable { mutableStateOf(false) }
  val sleepTimerEnabled =
    remember(
      playerConnection.service.sleepTimer.triggerTime,
      playerConnection.service.sleepTimer.pauseWhenSongEnd,
    ) {
      playerConnection.service.sleepTimer.isActive
    }

  if (showSleepTimerSheet) {
    echo.music.iad1tya.ui.player.SpotifySleepTimerSheet(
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
      onDismiss = { showSleepTimerSheet = false },
    )
  }

  if (showSongDnaDialog) {
    SongDnaBottomSheet(
      mediaMetadata = mediaMetadata,
      navController = navController,
      onDismiss = { showSongDnaDialog = false },
    )
  }

  if (showVersionPickerSheet) {
    val ytMetaDurationMs =
      mediaMetadata.duration.takeIf { it > 0 }?.times(1000L)
        ?: playerConnection.displayDuration.coerceAtLeast(0L)
    com.music.echo.ui.menu.VersionPickerSheet(
      mediaMetadata = mediaMetadata,
      referenceDurationMs = ytMetaDurationMs,
      onSelectOverride = { override ->
        playerConnection.service.switchTrackSourceAndReload(mediaMetadata.id, override)
        val msg =
          when (override.mode) {
            echo.music.iad1tya.data.sources.TrackSourceOverrideMode.FORCE_YOUTUBE ->
              "Using YouTube for this song"
            echo.music.iad1tya.data.sources.TrackSourceOverrideMode.PIN_JIOSAAVN ->
              "Pinned JioSaavn version"
            echo.music.iad1tya.data.sources.TrackSourceOverrideMode.AUTO ->
              "Reset to automatic source"
          }
        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showVersionPickerSheet = false },
    )
  }

  var showPitchTempoDialog by rememberSaveable { mutableStateOf(false) }

  if (showSpeedDialog) {
    SpeedDialog(
      onDismiss = { showSpeedDialog = false },
    )
  }

  if (showPitchTempoDialog) {
    TempoPitchDialog(
      onDismiss = { showPitchTempoDialog = false },
    )
  }

  val spotifyGreen = MaterialTheme.colorScheme.primary
  val menuSnackbar = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val menuScope = rememberCoroutineScope()
  val isInLibrary = librarySong?.song?.inLibrary != null
  val startingRadioText = stringResource(R.string.starting_radio)
  val (queueLockedPref) = rememberPreference(QueueEditLockKey, defaultValue = false)
  val openQueue = echo.music.iad1tya.ui.component.LocalOpenQueue.current
  val openShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  val podcastVideoState = remember { echo.music.iad1tya.ui.player.podcast.PodcastVideoSession.state }
  val savedEpIds by
    remember(context) { echo.music.iad1tya.utils.SavedEpisodesStore.observeIdsStatic(context) }
      .collectAsStateWithLifecycle(initialValue = emptySet())
  val isSavedInYourEpisodes = mediaMetadata.id in savedEpIds
  val artistAlbumSubtitle =
    remember(mediaMetadata.artists, mediaMetadata.album, isEpisode, podcastVideoState.showNameOverride) {
      if (isEpisode) {
        val show = podcastVideoState.showNameOverride?.takeIf { it.isNotBlank() }
        val host = mediaMetadata.artists.joinToString(", ") { it.name }.takeIf { it.isNotBlank() }
        listOfNotNull(show, host?.let { if (show != null && !show.equals(it, true)) "By $it" else it })
          .joinToString(" • ")
      } else {
        buildList {
          val artistNames = mediaMetadata.artists.joinToString(", ") { it.name }
          if (artistNames.isNotBlank()) add(artistNames)
          mediaMetadata.album?.title?.takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString(" · ")
      }
    }

  SpotifyTwoStageSheet(
    artworkUrl = mediaMetadata.thumbnailUrl,
    title = mediaMetadata.title,
    subtitle = artistAlbumSubtitle,
    headerBanner =
      if (isQueueTrigger != true && isCasting && castDeviceName != null) {
        {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.cast),
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = spotifyGreen,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.casting_to, castDeviceName ?: ""),
              fontSize = 12.sp,
              color = spotifyGreen,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      } else null,
  ) {
      if (isEpisode) {
        val openShare = openShareSheet
        val epDurationMs = maxOf(playerConnection.displayDuration, mediaMetadata.duration * 1000L)
        val rawShowId = mediaMetadata.artists.firstOrNull { it.id?.startsWith(PODCAST_BROWSE_PREFIX) == true }?.id
          ?: podcastVideoState.showChannelId
        val speedBadge =
          echo.music.iad1tya.ui.player.podcast.formatCompactPlaybackSpeed(podcastVideoState.playbackSpeed)

        // 1. Share
        item(key = "pod_share") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.share,
            label = stringResource(R.string.share),
            onClick = {
              val posMs = playerConnection.player.currentPosition.coerceAtLeast(0L)
              onDismiss()
              if (openShare != null) {
                openShare(
                  echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
                    id = mediaMetadata.id,
                    title = mediaMetadata.title,
                    subtitle = podcastVideoState.showNameOverride
                      ?: mediaMetadata.artists.joinToString { it.name },
                    thumbnailUrl = mediaMetadata.thumbnailUrl,
                    positionMs = posMs,
                    quoteSnippet = podcastVideoState.activeCaptionAt(posMs).orEmpty(),
                    durationMs = epDurationMs,
                  ),
                )
              } else {
                val intent =
                  android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                      android.content.Intent.EXTRA_TEXT,
                      "https://cadenceplay.vercel.app/watch?v=${mediaMetadata.id}",
                    )
                  }
                context.startActivity(android.content.Intent.createChooser(intent, null))
              }
            },
          )
        }

        // 2. Subtitles
        item(key = "pod_subtitles") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.lyrics,
            label = "Subtitles • ${podcastVideoState.subtitleSummary}",
            iconTint =
              if (podcastVideoState.subtitlesEnabled) spotifyGreen
              else MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = {
              onDismiss()
              if (podcastVideoState.mode == echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO) {
                podcastVideoState.showSubtitlePickerSheet = true
              } else {
                podcastVideoState.showFullTranscriptSheet = true
              }
            },
          )
        }

        // 3. Add to Your Episodes / Saved to Your Episodes
        item(key = "pod_your_episodes") {
          SpotifyPlayerMenuRow(
            iconRes = if (isSavedInYourEpisodes) R.drawable.library_add_check else R.drawable.library_add,
            label =
              if (isSavedInYourEpisodes) "Saved to Your Episodes"
              else "Add to Your Episodes",
            iconTint = if (isSavedInYourEpisodes) spotifyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = {
              val willSave = !isSavedInYourEpisodes
              menuScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                echo.music.iad1tya.utils.SavedEpisodesStore.setSavedInRoomAndPrefs(
                  context = context,
                  database = database,
                  metadata = mediaMetadata,
                  saved = willSave,
                  showTitle = podcastVideoState.showNameOverride,
                  showBrowseId = rawShowId,
                )
              }
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = if (willSave) "Added to Your Episodes" else "Removed from Your Episodes",
                snackbarHostState = menuSnackbar,
                scope = menuScope,
                context = context,
              )
              onDismiss()
            },
          )
        }

        // 4. Add to playlist
        item(key = "pod_add_playlist") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.playlist_add,
            label = "Add to playlist",
            onClick = { showChoosePlaylistDialog = true },
          )
        }

        // 5. Download / Downloading… / Remove download
        item(key = "pod_download") {
          when (download?.state) {
            Download.STATE_COMPLETED ->
              SpotifyPlayerMenuRow(
                iconRes = R.drawable.offline,
                label = "Remove download",
                iconTint = spotifyGreen,
                onClick = {
                  downloadCoordinator.removeTrackDownloads(listOf(mediaMetadata.id))
                  onDismiss()
                },
              )
            Download.STATE_QUEUED,
            Download.STATE_DOWNLOADING ->
              SpotifyPlayerMenuRow(
                iconRes = R.drawable.download,
                label = "Downloading…",
                onClick = {
                  downloadCoordinator.removeTrackDownloads(listOf(mediaMetadata.id))
                  onDismiss()
                },
              )
            else ->
              SpotifyPlayerMenuRow(
                iconRes = R.drawable.download,
                label = "Download",
                onClick = {
                  downloadCoordinator.enqueueMediaMetadata(listOf(mediaMetadata))
                  onDismiss()
                },
              )
          }
        }

        // 6. Mark as finished
        item(key = "pod_mark_finished") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.check,
            label = "Mark as finished",
            onClick = {
              PodcastProgress.markFinished(mediaMetadata, epDurationMs)
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = "Marked as finished",
                snackbarHostState = menuSnackbar,
                scope = menuScope,
                context = context,
              )
              onDismiss()
            },
          )
        }

        // 7. Mark as not started
        item(key = "pod_mark_unplayed") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.close,
            label = "Mark as not started",
            onClick = {
              PodcastProgress.markUnplayed(mediaMetadata.id)
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = "Marked as not started",
                snackbarHostState = menuSnackbar,
                scope = menuScope,
                context = context,
              )
              onDismiss()
            },
          )
        }

        // 8. Add to Queue
        if (!isListenTogetherGuest) {
          item(key = "pod_add_queue") {
            SpotifyPlayerMenuRow(
              iconRes = R.drawable.queue_music,
              label = "Add to Queue",
              onClick = {
                val current = playerConnection.player.currentMediaItem
                val receipt =
                  if (current != null) playerConnection.addToQueueWithReceipt(listOf(current))
                  else null
                val hasUndo = receipt != null && receipt.uids.isNotEmpty()
                echo.music.iad1tya.ui.component.showCadenceFeedback(
                  message = "Added to queue",
                  snackbarHostState = menuSnackbar,
                  scope = menuScope,
                  context = context,
                  isLong = true,
                  actionLabel =
                    when {
                      openQueue != null -> "Open"
                      hasUndo -> context.getString(R.string.undo)
                      else -> null
                    },
                  priority = true,
                  onAction = {
                    when {
                      openQueue != null -> openQueue()
                      hasUndo && receipt != null -> playerConnection.undoQueueInsert(receipt)
                    }
                  },
                )
                onDismiss()
              },
            )
          }
        }

        // 9. Go to Queue
        item(key = "pod_go_queue") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.queue_music,
            label = "Go to Queue",
            onClick = {
              onDismiss()
              openQueue?.invoke()
            },
          )
        }

        // 10. Go to podcast
        if (!rawShowId.isNullOrBlank()) {
          item(key = "pod_go_show") {
            SpotifyPlayerMenuRow(
              iconRes = R.drawable.radio,
              label = "Go to podcast",
              onClick = {
                val route =
                  if (rawShowId.startsWith("UC")) {
                    "podcast_channel/$rawShowId"
                  } else {
                    "online_playlist/${com.music.innertube.pages.PodcastPage.showId(rawShowId)}"
                  }
                navController.navigate(route)
                playerBottomSheetState.collapseSoft()
                onDismiss()
              },
            )
          }
        }

        // 11. Sleep timer
        if (isQueueTrigger != true) {
          item(key = "pod_sleep_timer") {
            SpotifyPlayerMenuRow(
              iconRes = R.drawable.bedtime,
              label = if (sleepTimerEnabled) "Sleep timer • On" else "Sleep timer",
              iconTint = if (sleepTimerEnabled) spotifyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
              onClick = { showSleepTimerSheet = true },
            )
          }
        }

        // 12. Podcast speed (opens Spotify-exact ruler sheet)
        item(key = "pod_speed") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.speed,
            label = "Podcast speed",
            badge = speedBadge,
            iconTint =
              if (kotlin.math.abs(podcastVideoState.playbackSpeed - 1f) > 0.025f) spotifyGreen
              else MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = {
              onDismiss()
              podcastVideoState.showSpeedSheet = true
            },
          )
        }

        // 13. Equalizer
        if (isQueueTrigger != true) {
          item(key = "pod_eq") {
            SpotifyPlayerMenuRow(
              iconRes = R.drawable.equalizer,
              label = stringResource(R.string.equalizer),
              onClick = {
                navController.navigate("equalizer")
                onDismiss()
              },
            )
          }
        }
        return@SpotifyTwoStageSheet
      }

      // â”€â”€ 1. Play & Queue (Songs) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
      if (!isListenTogetherGuest) {
        item(key = "pm_add_queue") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.queue_music,
            label = stringResource(R.string.add_to_queue),
            onClick = {
              val current = playerConnection.player.currentMediaItem
              val receipt =
                if (current != null) playerConnection.addToQueueWithReceipt(listOf(current))
                else null
              val hasUndo = receipt != null && receipt.uids.isNotEmpty()
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = "Added \"${mediaMetadata.title}\" to queue",
                snackbarHostState = menuSnackbar,
                scope = menuScope,
                context = context,
                isLong = true,
                actionLabel =
                  when {
                    openQueue != null -> "Open"
                    hasUndo -> context.getString(R.string.undo)
                    else -> null
                  },
                priority = true,
                onAction = {
                  when {
                    openQueue != null -> openQueue()
                    hasUndo && receipt != null -> playerConnection.undoQueueInsert(receipt)
                  }
                },
              )
              onDismiss()
            },
          )
        }
      }

      item(key = "pm_go_queue") {
        SpotifyPlayerMenuRow(
          iconRes = R.drawable.queue_music,
          label = "Go to Queue",
          onClick = {
            onDismiss()
            openQueue?.invoke()
          },
        )
      }

      // â”€â”€ 2. Save & Download (seamless Spotify list, no inner divider) â”€â”€

      item(key = "pm_add_playlist") {
        SpotifyPlayerMenuRow(
          iconRes = R.drawable.playlist_add,
          label = stringResource(R.string.add_to_playlist),
          onClick = { showChoosePlaylistDialog = true },
        )
      }

      item(key = "pm_library") {
        SpotifyPlayerMenuRow(
          iconRes = if (isInLibrary) R.drawable.library_add_check else R.drawable.library_add,
          label =
            stringResource(
              if (isInLibrary) R.string.remove_from_library else R.string.add_to_library,
            ),
          iconTint = if (isInLibrary) spotifyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
          onClick = {
            playerConnection.toggleLibrary()
            onDismiss()
          },
        )
      }

      item(key = "pm_download") {
        when (download?.state) {
          Download.STATE_COMPLETED ->
            SpotifyPlayerMenuRow(
              iconRes = R.drawable.offline,
              label = stringResource(R.string.remove_download),
              iconTint = spotifyGreen,
              onClick = {
                downloadCoordinator.removeTrackDownloads(listOf(mediaMetadata.id))
              },
            )
          Download.STATE_QUEUED,
          Download.STATE_DOWNLOADING ->
            SpotifyPlayerMenuRow(
              iconRes = R.drawable.download,
              label = stringResource(R.string.downloading),
              onClick = {
                downloadCoordinator.removeTrackDownloads(listOf(mediaMetadata.id))
              },
            )
          else ->
            SpotifyPlayerMenuRow(
              iconRes = R.drawable.download,
              label = stringResource(R.string.action_download),
              onClick = {
                downloadCoordinator.enqueueMediaMetadata(listOf(mediaMetadata))
              },
            )
        }
      }

      // â”€â”€ 3. Navigate â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

      if (artists.isNotEmpty()) {
        item(key = "pm_artist") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.artist,
            label = if (artists.size > 1) "Go to artists" else "Go to artist",
            onClick = {
              if (mediaMetadata.artists.size == 1) {
                navController.navigate("artist/${mediaMetadata.artists[0].id}")
                playerBottomSheetState.collapseSoft()
                onDismiss()
              } else {
                showSelectArtistDialog = true
              }
            },
          )
        }
      }

      if (!isEpisode && mediaMetadata.album != null) {
        item(key = "pm_album") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.album,
            label = "Go to album",
            onClick = {
              navController.navigate("album/${mediaMetadata.album!!.id}")
              playerBottomSheetState.collapseSoft()
              onDismiss()
            },
          )
        }
      }

      if (!isEpisode && !isListenTogetherGuest) {
        item(key = "pm_radio") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.radio,
            label = "Go to song radio",
            onClick = {
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = startingRadioText,
                snackbarHostState = menuSnackbar,
                scope = menuScope,
                context = context,
              )
              playerConnection.startRadioSeamlessly()
              onDismiss()
            },
          )
        }
      }

      // â”€â”€ 4. Extras (music-only items hidden on Podcasts/Books) â”€â”€â”€â”€â”€â”€â”€â”€â”€

      if (!isEpisode) {
        item(key = "pm_lyrics") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.lyrics,
            label =
              if (showLyricsOnPlayer) "Lyrics · Original language"
              else "Lyrics · Off",
            iconTint = if (showLyricsOnPlayer) spotifyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = {
              onShowLyricsOnPlayerChange(!showLyricsOnPlayer)
              onDismiss()
            },
          )
        }
      }

      if (isQueueTrigger != true) {
        item(key = "pm_sleep_timer") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.bedtime,
            label = if (sleepTimerEnabled) "Sleep timer · On" else "Sleep timer",
            iconTint = if (sleepTimerEnabled) spotifyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = { showSleepTimerSheet = true },
          )
        }

        item(key = "pm_eq") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.equalizer,
            label = stringResource(R.string.equalizer),
            onClick = {
              navController.navigate("equalizer")
              onDismiss()
            },
          )
        }
      }

      if (!isEpisode) {
        item(key = "pm_songdna") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.sparks,
            label = "Explore SongDNA",
            badge = "Beta",
            onClick = { showSongDnaDialog = true },
          )
        }
        item(key = "pm_version_picker") {
          val activeOverride =
            echo.music.iad1tya.data.sources.TrackSourceOverrideStore.get(mediaMetadata.id)
          val badgeText =
            when (activeOverride?.mode) {
              echo.music.iad1tya.data.sources.TrackSourceOverrideMode.FORCE_YOUTUBE -> "YouTube"
              echo.music.iad1tya.data.sources.TrackSourceOverrideMode.PIN_JIOSAAVN -> "Pinned"
              else -> null
            }
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.tune,
            label = "Audio source & version",
            badge = badgeText,
            onClick = { showVersionPickerSheet = true },
          )
        }
      }

      item(key = "pm_share") {
        val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
        SpotifyPlayerMenuRow(
          iconRes = R.drawable.share,
          label = stringResource(R.string.share),
          onClick = {
            onDismiss()
            if (openShare != null) {
              openShare(
                echo.music.iad1tya.ui.component.CadenceShareTarget.Song(
                  id = mediaMetadata.id,
                  title = mediaMetadata.title,
                  subtitle = mediaMetadata.artists.joinToString { it.name },
                  thumbnailUrl = mediaMetadata.thumbnailUrl,
                  positionMs = playerConnection.player.currentPosition.coerceAtLeast(0L),
                  durationMs = maxOf(playerConnection.displayDuration, mediaMetadata.duration * 1000L),
                ),
              )
            } else {
              val intent =
                android.content.Intent().apply {
                  action = android.content.Intent.ACTION_SEND
                  type = "text/plain"
                  putExtra(
                    android.content.Intent.EXTRA_TEXT,
                    "https://cadenceplay.vercel.app/watch?v=${mediaMetadata.id}",
                  )
                }
              context.startActivity(android.content.Intent.createChooser(intent, null))
            }
          },
        )
      }

      // â”€â”€ 5. Danger â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
      val effectiveQueueLocked = isQueueLocked ?: queueLockedPref
      val timeline = playerConnection.player.currentTimeline
      val currentIdx = playerConnection.player.currentMediaItemIndex
      val hasUpcomingSongs =
        !timeline.isEmpty &&
          currentIdx != C.INDEX_UNSET &&
          timeline.getNextWindowIndex(
            currentIdx,
            Player.REPEAT_MODE_OFF,
            playerConnection.player.shuffleModeEnabled,
          ) != C.INDEX_UNSET
      if (!isListenTogetherGuest && !effectiveQueueLocked && !inSelectMode && hasUpcomingSongs) {
        item(key = "pm_clear_queue") {
          SpotifyPlayerMenuRow(
            iconRes = R.drawable.clear_all,
            label = stringResource(R.string.clear_queue),
            iconTint = MaterialTheme.colorScheme.error,
            onClick = {
              if (onClearQueue != null) {
                onClearQueue()
                onDismiss()
              } else {
                showClearQueueDialog = true
              }
            },
          )
        }
      }
  }
}

@Composable
private fun SpotifyPlayerMenuRow(
  iconRes: Int,
  label: String,
  iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
  badge: String? = null,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 52.dp)
        .clickable(onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 12.dp),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint = iconTint,
      modifier = Modifier.size(24.dp),
    )
    Spacer(Modifier.width(18.dp))
    Text(
      text = label,
      color = MaterialTheme.colorScheme.onSurface,
      fontSize = 16.sp,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (!badge.isNullOrBlank()) {
      Spacer(Modifier.width(8.dp))
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(6.dp),
      ) {
        Text(
          text = badge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }
  }
}

@Composable
fun TempoPitchDialog(onDismiss: () -> Unit) {
  val playerConnection = LocalPlayerConnection.current ?: return
  var tempo by remember { mutableFloatStateOf(playerConnection.player.playbackParameters.speed) }
  var transposeValue by remember {
    mutableIntStateOf(round(12 * log2(playerConnection.player.playbackParameters.pitch)).toInt())
  }
  val updatePlaybackParameters = {
    playerConnection.player.playbackParameters =
      PlaybackParameters(tempo, 2f.pow(transposeValue.toFloat() / 12))
  }
  val listenTogetherManager = echo.music.iad1tya.LocalListenTogetherManager.current
  val isInRoom = listenTogetherManager?.isInRoom ?: false

  androidx.compose.ui.window.Dialog(
    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = onDismiss,
  ) {
    androidx.compose.material3.Card(
      modifier =
        Modifier.widthIn(max = echo.music.iad1tya.ui.theme.CadenceTokens.dialogMaxWidthTablet)
          .fillMaxWidth()
          .padding(24.dp),
      shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
      colors =
        androidx.compose.material3.CardDefaults.cardColors(
          containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        ),
      elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
      ) {
        Text(
          text = stringResource(R.string.tempo_and_pitch),
          style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
          fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
          color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(bottom = 24.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (!isInRoom) {
            androidx.compose.material3.Card(
              shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
              colors =
                androidx.compose.material3.CardDefaults.cardColors(
                  containerColor =
                    androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
              elevation =
                androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 0.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Box(modifier = Modifier.padding(vertical = 12.dp)) {
                ValueAdjuster(
                  icon = R.drawable.speed,
                  currentValue = tempo,
                  values = (0..35).map { round((0.25f + it * 0.05f) * 100) / 100 },
                  onValueUpdate = {
                    tempo = it
                    updatePlaybackParameters()
                  },
                  valueText = { "x$it" },
                )
              }
            }
          }
          androidx.compose.material3.Card(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            colors =
              androidx.compose.material3.CardDefaults.cardColors(
                containerColor =
                  androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh,
              ),
            elevation =
              androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(modifier = Modifier.padding(vertical = 12.dp)) {
              ValueAdjuster(
                icon = R.drawable.discover_tune,
                currentValue = transposeValue,
                values = (-12..12).toList(),
                onValueUpdate = {
                  transposeValue = it
                  updatePlaybackParameters()
                },
                valueText = { "${if (it > 0) "+" else ""}$it" },
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(
            onClick = {
              tempo = 1f
              transposeValue = 0
              updatePlaybackParameters()
            },
          ) {
            Text(stringResource(R.string.reset))
          }
          Spacer(modifier = Modifier.width(8.dp))
          TextButton(onClick = onDismiss) {
            Text(stringResource(android.R.string.ok))
          }
        }
      }
    }
  }
}

@Composable
fun <T> ValueAdjuster(
  @DrawableRes icon: Int,
  currentValue: T,
  values: List<T>,
  onValueUpdate: (T) -> Unit,
  valueText: (T) -> String,
  modifier: Modifier = Modifier,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp),
  ) {
    Icon(
      painter = painterResource(icon),
      contentDescription = null,
      modifier = Modifier.size(28.dp),
    )

    Spacer(modifier = Modifier.weight(1f))

    IconButton(
      enabled = currentValue != values.first(),
      onClick = { onValueUpdate(values[values.indexOf(currentValue) - 1]) },
    ) {
      Icon(
        painter = painterResource(R.drawable.remove),
        contentDescription = null,
      )
    }

    Text(
      text = valueText(currentValue),
      style = MaterialTheme.typography.titleMedium,
      textAlign = TextAlign.Center,
      modifier = Modifier.width(80.dp),
    )

    IconButton(
      enabled = currentValue != values.last(),
      onClick = { onValueUpdate(values[values.indexOf(currentValue) + 1]) },
    ) {
      Icon(
        painter = painterResource(R.drawable.add),
        contentDescription = null,
      )
    }
  }
}

@Composable
fun ListenTogetherDialog(visible: Boolean, mediaMetadata: MediaMetadata?, onDismiss: () -> Unit) {
  if (!visible) return

  val context = LocalContext.current
  val listenTogetherManager = echo.music.iad1tya.LocalListenTogetherManager.current

  if (listenTogetherManager == null) {
    ListDialog(onDismiss = onDismiss) {
      item {
        Column(
          modifier = Modifier.fillMaxWidth().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            painter = painterResource(R.drawable.group),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
          )
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text = stringResource(R.string.listen_together),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.listen_together_not_configured),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(24.dp))
          Button(
            onClick = onDismiss,
            colors =
              ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
          ) {
            Text(stringResource(android.R.string.ok))
          }
        }
      }
    }
    return
  }

  val connectionState by listenTogetherManager.connectionState.collectAsStateWithLifecycle()
  val roomState by listenTogetherManager.roomState.collectAsStateWithLifecycle()
  val userId by listenTogetherManager.userId.collectAsStateWithLifecycle()
  val pendingJoinRequests by listenTogetherManager.pendingJoinRequests.collectAsStateWithLifecycle()
  val pendingSuggestions by listenTogetherManager.pendingSuggestions.collectAsStateWithLifecycle()

  var savedUsername by
    rememberPreference(echo.music.iad1tya.constants.ListenTogetherUsernameKey, "")
  var roomCodeInput by rememberSaveable { mutableStateOf("") }
  var usernameInput by rememberSaveable { mutableStateOf(savedUsername) }

  var isCreatingRoom by rememberSaveable { mutableStateOf(false) }
  var isJoiningRoom by rememberSaveable { mutableStateOf(false) }
  var joinErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }

  var selectedUserForMenu by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedUsername by rememberSaveable { mutableStateOf<String?>(null) }

  val waitingForApprovalText = stringResource(R.string.waiting_for_approval)
  val invalidRoomCodeText = stringResource(R.string.invalid_room_code)
  val joinRequestDeniedText = stringResource(R.string.join_request_denied)

  if (selectedUserForMenu != null && selectedUsername != null) {
    ListDialog(
      onDismiss = {
        selectedUserForMenu = null
        selectedUsername = null
      },
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Start,
        ) {
          Icon(
            painter = painterResource(R.drawable.group),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp),
          )
          Spacer(modifier = Modifier.width(16.dp))
          Column {
            Text(
              text = stringResource(R.string.manage_user),
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = selectedUsername ?: "",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item { Spacer(modifier = Modifier.height(12.dp)) }

      item {
        Surface(
          modifier =
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable {
              selectedUserForMenu?.let { listenTogetherManager.kickUser(it, "Removed by host") }
              selectedUserForMenu = null
              selectedUsername = null
            },
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
            Icon(
              painter = painterResource(R.drawable.close),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.kick_user),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
              )
              Text(
                text = stringResource(R.string.kick_user_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(8.dp)) }

      item {
        Surface(
          modifier =
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable {
              selectedUserForMenu?.let { userId ->
                selectedUsername?.let { username ->
                  listenTogetherManager.blockUser(username)
                  listenTogetherManager.kickUser(userId, R.string.user_blocked_by_host.toString())
                }
              }
              selectedUserForMenu = null
              selectedUsername = null
            },
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
            Icon(
              painter = painterResource(R.drawable.close),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.permanently_kick_user),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.permanently_kick_user_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(8.dp)) }

      item {
        Surface(
          modifier =
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable {
              selectedUserForMenu?.let { listenTogetherManager.transferHost(it) }
              selectedUserForMenu = null
              selectedUsername = null
            },
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
            Icon(
              painter = painterResource(R.drawable.crown),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.transfer_ownership),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = stringResource(R.string.transfer_ownership_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
    return
  }

  LaunchedEffect(savedUsername) {
    if (usernameInput.isBlank() && savedUsername.isNotBlank()) {
      usernameInput = savedUsername
    }
  }

  LaunchedEffect(listenTogetherManager) {
    listenTogetherManager.events.collect { event ->
      when (event) {
        is ListenTogetherEvent.JoinRejected -> {
          val reason = event.reason
          joinErrorMessage =
            when {
              reason.isNullOrBlank() -> joinRequestDeniedText
              reason.contains("invalid", ignoreCase = true) == true -> invalidRoomCodeText
              else -> "$joinRequestDeniedText: $reason"
            }
          isJoiningRoom = false
          isCreatingRoom = false
        }
        is ListenTogetherEvent.JoinApproved -> {
          isJoiningRoom = false
          joinErrorMessage = null
        }
        is ListenTogetherEvent.RoomCreated -> {
          isCreatingRoom = false
          val clipboard =
            context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
              as android.content.ClipboardManager
          val clip = android.content.ClipData.newPlainText("ListenTogetherRoom", event.roomCode)
          clipboard.setPrimaryClip(clip)
        }
        else -> {}
      }
    }
  }

  val isInRoom = listenTogetherManager.isInRoom
  val isHost = roomState?.hostId == userId

  ListDialog(onDismiss = onDismiss) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
      ) {
        Icon(
          painter = painterResource(R.drawable.group),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(40.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
          text =
            if (isInRoom) {
              if (isHost) stringResource(R.string.hosting_room)
              else stringResource(R.string.in_room)
            } else {
              stringResource(R.string.listen_together)
            },
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        color =
          when (connectionState) {
            ConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
            ConnectionState.CONNECTING,
            ConnectionState.RECONNECTING -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
            ConnectionState.ERROR -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
            ConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.surfaceVariant
          },
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Box(
              modifier =
                Modifier.size(10.dp)
                  .background(
                    color =
                      when (connectionState) {
                        ConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary
                        ConnectionState.CONNECTING,
                        ConnectionState.RECONNECTING -> MaterialTheme.colorScheme.secondary
                        ConnectionState.ERROR -> MaterialTheme.colorScheme.error
                        ConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.outline
                      },
                    shape = RoundedCornerShape(50),
                  ),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text =
                when (connectionState) {
                  ConnectionState.CONNECTED -> stringResource(R.string.listen_together_connected)
                  ConnectionState.CONNECTING -> stringResource(R.string.listen_together_connecting)
                  ConnectionState.RECONNECTING ->
                    stringResource(R.string.listen_together_reconnecting)
                  ConnectionState.ERROR -> stringResource(R.string.listen_together_error)
                  ConnectionState.DISCONNECTED ->
                    stringResource(R.string.listen_together_disconnected)
                },
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color =
                when (connectionState) {
                  ConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary
                  ConnectionState.CONNECTING,
                  ConnectionState.RECONNECTING -> MaterialTheme.colorScheme.secondary
                  ConnectionState.ERROR -> MaterialTheme.colorScheme.error
                  ConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
          }

          if (
            connectionState == ConnectionState.CONNECTING ||
              connectionState == ConnectionState.RECONNECTING
          ) {
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
              modifier = Modifier.fillMaxWidth(),
              color = MaterialTheme.colorScheme.primary,
            )
          }

          Spacer(modifier = Modifier.height(12.dp))

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (
              connectionState == ConnectionState.DISCONNECTED ||
                connectionState == ConnectionState.ERROR
            ) {
              Button(
                onClick = { listenTogetherManager.connect() },
                modifier = Modifier.weight(1f),
                colors =
                  ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
              ) {
                Text(stringResource(R.string.connect), fontWeight = FontWeight.SemiBold)
              }
            } else {
              Button(
                onClick = { listenTogetherManager.disconnect() },
                modifier = Modifier.weight(1f),
                colors =
                  ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
              ) {
                Text(stringResource(R.string.disconnect), fontWeight = FontWeight.SemiBold)
              }
              FilledTonalButton(
                onClick = { listenTogetherManager.forceReconnect() },
                colors =
                  androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                    containerColor = Color(0xFF2B2B2B),
                    contentColor = Color.White,
                  ),
                modifier = Modifier.weight(1f),
              ) {
                Text("Reconnect", fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    if (connectionState == ConnectionState.CONNECTED && !isInRoom) {
      item {
        Text(
          text = stringResource(R.string.listen_together_background_disconnect_note),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 24.dp),
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
      }
    }

    if (isInRoom) {

      roomState?.let { room ->
        item {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = stringResource(R.string.room_code),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Text(
                  text = room.roomCode,
                  style = MaterialTheme.typography.headlineLarge,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 6.sp,
                )
              }
              if (isHost) {
                Spacer(modifier = Modifier.height(12.dp))
                val inviteLink =
                  remember(room.roomCode) {
                    "https://metroserverx.meowery.eu/listen?code=${room.roomCode}"
                  }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                ) {
                  FilledTonalButton(
                    onClick = {
                      val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE)
                          as android.content.ClipboardManager
                      val clip =
                        android.content.ClipData.newPlainText("Listen Together Link", inviteLink)
                      clipboard.setPrimaryClip(clip)
                      Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT)
                        .show()
                    },
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.link),
                      contentDescription = stringResource(R.string.copy_link),
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.copy_link))
                  }

                  Spacer(modifier = Modifier.width(8.dp))

                  FilledTonalButton(
                    onClick = {
                      val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE)
                          as android.content.ClipboardManager
                      val clip = android.content.ClipData.newPlainText("Room Code", room.roomCode)
                      clipboard.setPrimaryClip(clip)
                      Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT)
                        .show()
                    },
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.content_copy),
                      contentDescription = stringResource(R.string.copy_code),
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.copy_code))
                  }
                }
              }
            }
          }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }

        val connectedUsers = room.users.filter { it.isConnected }

        item {
          Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
              text = stringResource(R.string.connected_users, connectedUsers.size),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(bottom = 12.dp),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              connectedUsers.forEach { user ->
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier =
                    Modifier.width(72.dp)
                      .clickable(
                        enabled = isHost && user.userId != userId,
                        onClick = {
                          selectedUserForMenu = user.userId
                          selectedUsername = user.username
                        },
                      ),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Surface(
                      modifier = Modifier.size(52.dp),
                      shape = RoundedCornerShape(50),
                      color =
                        if (user.isHost) {
                          MaterialTheme.colorScheme.primary
                        } else if (user.userId == userId) {
                          MaterialTheme.colorScheme.secondary
                        } else {
                          MaterialTheme.colorScheme.surfaceVariant
                        },
                    ) {
                      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(
                          text = user.username.take(1).uppercase(),
                          style = MaterialTheme.typography.titleLarge,
                          fontWeight = FontWeight.Bold,
                          color =
                            if (user.isHost) {
                              MaterialTheme.colorScheme.onPrimary
                            } else if (user.userId == userId) {
                              MaterialTheme.colorScheme.onSecondary
                            } else {
                              MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                      }
                    }

                    if (user.isHost || user.userId == userId) {
                      Surface(
                        modifier =
                          Modifier.align(Alignment.BottomEnd)
                            .offset(x = 4.dp, y = 4.dp)
                            .size(18.dp),
                        shape = RoundedCornerShape(50),
                        color =
                          if (user.isHost) MaterialTheme.colorScheme.primary
                          else MaterialTheme.colorScheme.secondary,
                      ) {
                        Box(
                          contentAlignment = Alignment.Center,
                          modifier = Modifier.fillMaxSize(),
                        ) {
                          Icon(
                            painter =
                              painterResource(
                                if (user.isHost) R.drawable.crown else R.drawable.person,
                              ),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(12.dp),
                          )
                        }
                      }
                    }
                  }

                  Spacer(modifier = Modifier.height(6.dp))

                  Text(
                    text = user.username,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (user.userId == userId) FontWeight.Bold else FontWeight.Medium,
                    color =
                      if (user.isHost) {
                        MaterialTheme.colorScheme.primary
                      } else {
                        MaterialTheme.colorScheme.onSurface
                      },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                  )

                  if (user.isHost) {
                    Text(
                      text = stringResource(R.string.host_label),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                    )
                  } else if (user.userId == userId) {
                    Text(
                      text = stringResource(R.string.you_label),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f),
                    )
                  }
                }
              }
            }
          }
        }

        if (isHost && pendingJoinRequests.isNotEmpty()) {
          item {
            Spacer(modifier = Modifier.height(16.dp))
            Spacer(Modifier.height(4.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = stringResource(R.string.pending_requests),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
          }

          items(
            items = pendingJoinRequests,
            key = { it.userId },
            contentType = { "join_request" },
          ) { request ->
            Surface(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(12.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Surface(
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondary,
                  ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                      Text(
                        text = request.username.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondary,
                      )
                    }
                  }
                  Text(
                    text = request.username,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  IconButton(onClick = { listenTogetherManager.approveJoin(request.userId) }) {
                    Icon(
                      painter = painterResource(R.drawable.check),
                      contentDescription = stringResource(R.string.approve),
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(24.dp),
                    )
                  }
                  IconButton(
                    onClick = {
                      listenTogetherManager.rejectJoin(request.userId, "Rejected by host")
                    },
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.close),
                      contentDescription = stringResource(R.string.reject),
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(24.dp),
                    )
                  }
                }
              }
            }
          }
        }

        if (isHost && pendingSuggestions.isNotEmpty()) {
          item {
            Spacer(modifier = Modifier.height(16.dp))
            Spacer(Modifier.height(4.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = stringResource(R.string.pending_suggestions),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
          }

          items(
            items = pendingSuggestions,
            key = { it.suggestionId },
            contentType = { "suggestion" },
          ) { suggestion ->
            Surface(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(12.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.queue_music),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = suggestion.trackInfo.title,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Medium,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = suggestion.fromUsername,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  IconButton(
                    onClick = { listenTogetherManager.approveSuggestion(suggestion.suggestionId) },
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.check),
                      contentDescription = stringResource(R.string.approve),
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(24.dp),
                    )
                  }
                  IconButton(
                    onClick = {
                      listenTogetherManager.rejectSuggestion(
                        suggestion.suggestionId,
                        "Rejected by host",
                      )
                    },
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.close),
                      contentDescription = stringResource(R.string.reject),
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(24.dp),
                    )
                  }
                }
              }
            }
          }
        }

        item {
          Spacer(modifier = Modifier.height(20.dp))
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
              Text(stringResource(R.string.cancel), fontWeight = FontWeight.Medium)
            }
            Button(
              onClick = {
                listenTogetherManager.leaveRoom()
                onDismiss()
              },
              modifier = Modifier.weight(1f),
              colors =
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) {
              Icon(
                painter = painterResource(R.drawable.logout),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.leave_room), fontWeight = FontWeight.SemiBold)
            }
          }
          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    } else {

      item {
        Surface(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Text(
              text = stringResource(R.string.listen_together_description),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )

            OutlinedTextField(
              value = usernameInput,
              onValueChange = { usernameInput = it },
              label = { Text(stringResource(R.string.username)) },
              placeholder = { Text(stringResource(R.string.enter_username)) },
              leadingIcon = {
                Icon(
                  painterResource(R.drawable.person),
                  null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              },
              trailingIcon = {
                if (usernameInput.isNotBlank()) {
                  IconButton(onClick = { usernameInput = "" }) {
                    Icon(painterResource(R.drawable.close), null)
                  }
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = MaterialTheme.colorScheme.primary,
                  unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                  focusedLabelColor = MaterialTheme.colorScheme.primary,
                ),
              modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(4.dp))

            Text(
              text = stringResource(R.string.join_existing_room),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )

            OutlinedTextField(
              value = roomCodeInput,
              onValueChange = {
                roomCodeInput = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8)
              },
              label = { Text(stringResource(R.string.room_code)) },
              placeholder = { Text("ABCD1234") },
              supportingText = {
                Text(
                  text = "${roomCodeInput.length}/8",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              },
              leadingIcon = {
                Icon(
                  painterResource(R.drawable.token),
                  null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = MaterialTheme.colorScheme.primary,
                  unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                  focusedLabelColor = MaterialTheme.colorScheme.primary,
                ),
              modifier = Modifier.fillMaxWidth(),
            )

            if (isJoiningRoom) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = waitingForApprovalText,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.Medium,
                )
              }
            }

            joinErrorMessage?.let { msg ->
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                  modifier = Modifier.padding(12.dp),
                ) {
                  Icon(
                    painterResource(R.drawable.error),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error,
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium,
                  )
                }
              }
            }
          }
        }
      }

      item {
        Spacer(modifier = Modifier.height(20.dp))
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Button(
              onClick = {
                val username = usernameInput.takeIf { it.isNotBlank() } ?: savedUsername
                val finalUsername = username.trim()
                if (finalUsername.isNotBlank()) {
                  savedUsername = finalUsername
                  Toast.makeText(context, R.string.creating_room, Toast.LENGTH_SHORT).show()
                  isCreatingRoom = true
                  isJoiningRoom = false
                  joinErrorMessage = null
                  listenTogetherManager.connect()
                  listenTogetherManager.createRoom(finalUsername)
                } else {
                  Toast.makeText(context, R.string.error_username_empty, Toast.LENGTH_SHORT).show()
                }
              },
              modifier = Modifier.weight(1f),
              enabled = (usernameInput.trim().isNotBlank() || savedUsername.isNotBlank()),
              colors =
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
              Icon(
                painter = painterResource(R.drawable.add),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.create_room), fontWeight = FontWeight.SemiBold)
            }

            if (roomCodeInput.length == 8) {
              Button(
                onClick = {
                  val username = usernameInput.takeIf { it.isNotBlank() } ?: savedUsername
                  val finalUsername = username.trim()
                  if (finalUsername.isNotBlank()) {
                    savedUsername = finalUsername
                    Toast.makeText(
                        context,
                        context.getString(R.string.joining_room, roomCodeInput),
                        Toast.LENGTH_SHORT,
                      )
                      .show()
                    isJoiningRoom = true
                    isCreatingRoom = false
                    joinErrorMessage = null
                    listenTogetherManager.connect()
                    listenTogetherManager.joinRoom(roomCodeInput, finalUsername)
                  } else {
                    Toast.makeText(context, R.string.error_username_empty, Toast.LENGTH_SHORT)
                      .show()
                  }
                },
                modifier = Modifier.weight(1f),
                enabled = (usernameInput.trim().isNotBlank() || savedUsername.isNotBlank()),
                colors =
                  ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
              ) {
                Icon(
                  painter = painterResource(R.drawable.login),
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.join_room), fontWeight = FontWeight.SemiBold)
              }
            }
          }

          TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(
              stringResource(R.string.cancel),
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@Composable
fun SpeedDialog(onDismiss: () -> Unit) {
  val playerConnection = LocalPlayerConnection.current ?: return
  var speed by remember { mutableFloatStateOf(playerConnection.player.playbackParameters.speed) }
  val updatePlaybackParameters = {
    playerConnection.player.playbackParameters = PlaybackParameters(speed, speed)
  }
  val listenTogetherManager = echo.music.iad1tya.LocalListenTogetherManager.current
  val isInRoom = listenTogetherManager?.isInRoom ?: false

  androidx.compose.ui.window.Dialog(
    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = onDismiss,
  ) {
    androidx.compose.material3.Card(
      modifier =
        Modifier.widthIn(max = echo.music.iad1tya.ui.theme.CadenceTokens.dialogMaxWidthTablet)
          .fillMaxWidth()
          .padding(24.dp),
      shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
      colors =
        androidx.compose.material3.CardDefaults.cardColors(
          containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        ),
      elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
      ) {
        Text(
          text = stringResource(R.string.speed),
          style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
          fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
          color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(bottom = 24.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (!isInRoom) {
            androidx.compose.material3.Card(
              shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
              colors =
                androidx.compose.material3.CardDefaults.cardColors(
                  containerColor =
                    androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
              elevation =
                androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 0.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Box(modifier = Modifier.padding(vertical = 12.dp)) {
                ValueAdjuster(
                  icon = R.drawable.speed,
                  currentValue = speed,
                  values = (0..35).map { round((0.25f + it * 0.05f) * 100) / 100 },
                  onValueUpdate = {
                    speed = it
                    updatePlaybackParameters()
                  },
                  valueText = { "x$it" },
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(
            onClick = {
              speed = 1f
              updatePlaybackParameters()
            },
          ) {
            Text(stringResource(R.string.reset))
          }
          TextButton(onClick = onDismiss) {
            Text(stringResource(android.R.string.ok))
          }
        }
      }
    }
  }
}
