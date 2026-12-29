package echo.music.iad1tya.ui.player

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.TextureView
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.datastore.preferences.core.edit
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.Player.STATE_ENDED
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Size as CoilSize
import coil3.toBitmap
import com.music.echo.ui.component.BitPerfectBadge
import com.music.innertube.models.PODCAST_BROWSE_PREFIX
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import dagger.hilt.android.EntryPointAccessors
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.applecanvas.AppleMusicCanvasProvider
import echo.music.iad1tya.canvas.CanvasArtwork
import echo.music.iad1tya.canvas.TidalCanvasProvider
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.constants.AudioQualityKey
import echo.music.iad1tya.constants.CanvasThumbnailAnimationKey
import echo.music.iad1tya.constants.CropAlbumArtKey
import echo.music.iad1tya.constants.DarkModeKey
import echo.music.iad1tya.constants.DislikedSongsKey
import echo.music.iad1tya.constants.EnableLyricsThumbnailPlayPauseKey
import echo.music.iad1tya.constants.HidePlayerThumbnailKey
import echo.music.iad1tya.constants.HideStatusBarOnFullscreenKey
import echo.music.iad1tya.constants.KeepScreenOn
import echo.music.iad1tya.constants.MusicFlowEnabledKey
import echo.music.iad1tya.constants.PlayerBackgroundStyle
import echo.music.iad1tya.constants.PlayerBackgroundStyleKey
import echo.music.iad1tya.constants.PlayerButtonsStyle
import echo.music.iad1tya.constants.PlayerButtonsStyleKey
import echo.music.iad1tya.constants.PlayerHorizontalPadding
import echo.music.iad1tya.constants.QueuePeekHeight
import echo.music.iad1tya.constants.ShowLyricsOnPlayerKey
import echo.music.iad1tya.constants.SliderStyle
import echo.music.iad1tya.constants.SliderStyleKey
import echo.music.iad1tya.constants.SquigglySliderKey
import echo.music.iad1tya.constants.SwipeLyricsKey
import echo.music.iad1tya.constants.ThumbnailCornerRadius
import echo.music.iad1tya.constants.UseNewPlayerDesignKey
import echo.music.iad1tya.constants.WavyPlayPauseKey
import echo.music.iad1tya.db.entities.LyricsEntity
import echo.music.iad1tya.echomusic.AudioDeviceBottomSheet
import echo.music.iad1tya.echomusic.getConnectedBluetoothDeviceName
import echo.music.iad1tya.echomusic.isBuds
import echo.music.iad1tya.echomusic.isSpeaker
import echo.music.iad1tya.extensions.togglePlayPause
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.lyrics.LyricsUtils.findCurrentLineIndex
import echo.music.iad1tya.lyrics.LyricsUtils.parseLyrics
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.audio.bluetooth.BluetoothAudioTracker
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.ui.component.BottomSheet
import echo.music.iad1tya.ui.component.BottomSheetState
import echo.music.iad1tya.ui.component.HeartBurstIcon
import echo.music.iad1tya.ui.component.Icon as MIcon
import echo.music.iad1tya.ui.component.LocalBottomSheetPageState
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.Lyrics
import echo.music.iad1tya.ui.component.NothingCircleTransportButton
import echo.music.iad1tya.ui.component.NothingDottedSeekbar
import echo.music.iad1tya.ui.component.PlayerSliderTrack
import echo.music.iad1tya.ui.component.ResizableIconButton
import echo.music.iad1tya.ui.component.SquigglySlider
import echo.music.iad1tya.ui.component.WavySlider
import echo.music.iad1tya.ui.component.rememberBottomSheetState
import echo.music.iad1tya.ui.menu.AddToPlaylistDialog
import echo.music.iad1tya.ui.menu.PlayerMenu
import echo.music.iad1tya.ui.screens.settings.DarkMode
import echo.music.iad1tya.ui.theme.NothingFonts
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.PlayerColorExtractor
import echo.music.iad1tya.ui.theme.PlayerSliderColors
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.ShowMediaInfo
import echo.music.iad1tya.ui.utils.ShowOffsetDialog
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.isLocalMediaId
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.usbaudio.DacDeviceState
import java.io.File
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

private data class WavyShape(val sides: Int, val indent: Float, val rotationDegrees: Float) :
  Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val path = Path()
    val maxRadiusX = size.width / 2f
    val maxRadiusY = size.height / 2f
    val cx = size.width / 2f
    val cy = size.height / 2f

    val steps = 120
    val rotationRad = rotationDegrees * Math.PI / 180.0
    for (i in 0..steps) {
      val angle = i * Math.PI * 2 / steps
      val bumpAngle = angle - rotationRad
      val r = 1f - indent + indent * cos(sides * bumpAngle)
      val x = cx + maxRadiusX * r * cos(angle)
      val y = cy + maxRadiusY * r * sin(angle)
      if (i == 0) path.moveTo(x.toFloat(), y.toFloat()) else path.lineTo(x.toFloat(), y.toFloat())
    }
    path.close()
    return Outline.Generic(path)
  }
}

private fun isSnapshotMatchingEpisode(videoId: String?): Boolean {
  val id = videoId ?: return false
  val snap = echo.music.iad1tya.podcast.PodcastSessionSnapshot.readCached() ?: return false
  return snap.videoId == id &&
    snap.savedAtMs > 0L &&
    (System.currentTimeMillis() - snap.savedAtMs) < 24L * 60L * 60L * 1000L
}

private fun resolvePlayerIsEpisode(
  metadata: MediaMetadata?,
  durationMs: Long,
  launchedFromPodcast: Boolean,
): Boolean {
  if (metadata == null) return false
  return PodcastProgress.isPodcastPlayback(
    metadata = metadata,
    durationMs = durationMs,
    launchedFromPodcast = launchedFromPodcast,
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BottomSheetPlayer(
  state: BottomSheetState,
  navController: NavController,
  modifier: Modifier = Modifier,
  pureBlack: Boolean,
  expandQueueRequested: Boolean = false,
  onQueueExpanded: () -> Unit = {},
  showPlayerMenuRequested: Boolean = false,
  onPlayerMenuShown: () -> Unit = {},
  showLyricsRequested: Boolean = false,
  onLyricsShown: () -> Unit = {},
  isInlineWithNav: Boolean = false,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  val menuState = LocalMenuState.current
  val bottomSheetPageState = LocalBottomSheetPageState.current
  val playerConnection = LocalPlayerConnection.current ?: return

  val (useNewPlayerDesign, onUseNewPlayerDesignChange) =
    rememberPreference(UseNewPlayerDesignKey, defaultValue = false)
  val (musicFlowEnabled) = rememberPreference(MusicFlowEnabledKey, defaultValue = true)
  val showCodecOnPlayer by
    rememberPreference(echo.music.iad1tya.constants.ShowCodecOnPlayerKey, true)
  val hidePlayerSlider by
    rememberPreference(echo.music.iad1tya.constants.HidePlayerSliderKey, true)
  val (hidePlayerThumbnail, onHidePlayerThumbnailChange) =
    rememberPreference(HidePlayerThumbnailKey, false)
  val showSeekButtons by rememberPreference(echo.music.iad1tya.constants.ShowSeekButtonsKey, false)
  val cropAlbumArt by rememberPreference(CropAlbumArtKey, false)
  val showLyricsOnPlayer by rememberPreference(ShowLyricsOnPlayerKey, true)
  val flacUpgradedMediaId by playerConnection.service.flacUpgradedMediaIdFlow.collectAsStateWithLifecycle()
  val activeAddonMediaId by playerConnection.service.activeAddonMediaId.collectAsStateWithLifecycle()
  val sourceOverrideVersion by playerConnection.service.sourceOverrideVersion.collectAsStateWithLifecycle()
  val localMediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val lanSync = playerConnection.lanSync
  val isLanRemote by lanSync.isRemoteControlling.collectAsStateWithLifecycle()
  val lanActivePeer by lanSync.activeRemotePeer.collectAsStateWithLifecycle()
  val lanRemoteMediaMetadata by lanSync.remoteMediaMetadata.collectAsStateWithLifecycle()
  val lanRemotePlaying by lanSync.remotePlaying.collectAsStateWithLifecycle()
  val lanRemotePosition by lanSync.remotePositionMs.collectAsStateWithLifecycle()
  val lanRemoteDuration by lanSync.remoteDurationMs.collectAsStateWithLifecycle()
  val mediaMetadata =
    if (isLanRemote) (lanRemoteMediaMetadata ?: localMediaMetadata) else localMediaMetadata
  val activeQueue by playerConnection.service.activeQueue.collectAsStateWithLifecycle()
  val isPodcastQueueContext =
    activeQueue.playbackContext?.type ==
      echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PODCAST_SHOW
  var restoredPodcastSnapshotMatches by remember(mediaMetadata?.id) {
    mutableStateOf(isSnapshotMatchingEpisode(mediaMetadata?.id))
  }
  val isEpisode =
    resolvePlayerIsEpisode(
      metadata = mediaMetadata,
      durationMs = mediaMetadata?.let { maxOf(playerConnection.displayDuration, it.duration * 1000L) } ?: 0L,
      launchedFromPodcast = isPodcastQueueContext || restoredPodcastSnapshotMatches,
    )
  val isLocalMedia = isLocalMediaMetadata(mediaMetadata)
  val isLiveRadio = mediaMetadata?.id?.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX) == true
  val isHearthisMix = mediaMetadata?.id?.startsWith(echo.music.iad1tya.data.sources.radio.HEARTHIS_MEDIA_PREFIX) == true
  val isExternalRadioOrMix = isLiveRadio || isHearthisMix
  val liveStreamTitle by playerConnection.service.liveStreamTitle.collectAsStateWithLifecycle()
  val favoriteRadioEntries by
    echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.favorites.collectAsStateWithLifecycle()
  val podcastVideoState = remember { echo.music.iad1tya.ui.player.podcast.PodcastVideoSession.state }
  LaunchedEffect(mediaMetadata?.id) {
    val meta = mediaMetadata
    podcastVideoState.resetForNewMedia(meta?.id)
    if (meta != null && !isLocalMedia && !isExternalRadioOrMix) {
      val snap =
        withContext(Dispatchers.IO) {
          echo.music.iad1tya.podcast.PodcastSessionSnapshot.read(context)
        }
      if (
        snap != null &&
        snap.videoId == meta.id &&
        snap.savedAtMs > 0L &&
        (System.currentTimeMillis() - snap.savedAtMs) < 24L * 60L * 60L * 1000L
      ) {
        restoredPodcastSnapshotMatches = true
        if (snap.modeEnum == echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO) {
          podcastVideoState.mode = echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO
        }
        if (snap.playbackSpeed in 0.5f..3.0f) {
          podcastVideoState.playbackSpeed = snap.playbackSpeed
        }
        if (!snap.showTitle.isNullOrBlank() && podcastVideoState.showNameOverride.isNullOrBlank()) {
          podcastVideoState.showNameOverride = snap.showTitle
        }
        if (!snap.showBrowseId.isNullOrBlank() && podcastVideoState.showChannelId.isNullOrBlank()) {
          podcastVideoState.showChannelId = snap.showBrowseId
        }
      }
    }
  }
  // Pre-warm verified UC... channel identity early for ANY non-local media >= 15 min
  // so subtitle / "About the podcast" never falls back to an uncached playlist shimmer!
  LaunchedEffect(mediaMetadata?.id, playerConnection.displayDuration) {
    val meta = mediaMetadata ?: return@LaunchedEffect
    if (isLocalMedia || isExternalRadioOrMix) return@LaunchedEffect
    val durMs = maxOf(playerConnection.displayDuration, meta.duration * 1000L)
    if (isEpisode || durMs >= echo.music.iad1tya.utils.PodcastProgress.MIN_SPOKEN_FALLBACK_MS) {
      val resolved = echo.music.iad1tya.podcast.VerifiedChannelResolver.resolve(videoId = meta.id)
      if (resolved != null && mediaMetadata?.id == meta.id && podcastVideoState.showChannelId.isNullOrBlank()) {
        podcastVideoState.showChannelId = resolved.channelId
        podcastVideoState.showNameOverride = resolved.cleanName
        podcastVideoState.showAvatarUrl = resolved.avatarUrl
      }
    }
  }
  // Speed is owned solely by MusicService.applyEpisodeSpeed() so custom music speeds are never
  // clobbered back to 1.0x and per-episode podcast speed stays consistent across background & UI.
  LaunchedEffect(mediaMetadata?.id, isEpisode) {
    val meta = mediaMetadata
    if (isEpisode && meta != null) {
      podcastVideoState.playbackSpeed =
        podcastVideoState.savedSpeedForEpisodeOrNull(meta.id)
          ?: echo.music.iad1tya.utils.PodcastProgress.speed.value
    } else {
      podcastVideoState.playbackSpeed = 1f
    }
  }
  // Auto-prewarm video URLs + CDN TLS + 96 KB head ONLY for podcasts/episodes so switching to video is instant
  LaunchedEffect(mediaMetadata?.id, isEpisode) {
    val meta = mediaMetadata ?: return@LaunchedEffect
    if (!isEpisode || isLocalMedia) return@LaunchedEffect
    echo.music.iad1tya.podcast.PodcastVideoProvider.prewarmForPodcast(context, meta.id)
  }
  // Auto-fetch Read along transcripts, Chapters, About metadata & Related videos for podcasts/long videos
  LaunchedEffect(mediaMetadata?.id, isEpisode) {
    val meta = mediaMetadata ?: return@LaunchedEffect
    if (!isEpisode || isLocalMedia) return@LaunchedEffect
    podcastVideoState.isEnriching = true
    val durMs = maxOf(playerConnection.displayDuration, meta.duration * 1000L)
    val bundle = echo.music.iad1tya.podcast.PodcastContentRepository.loadEnrichment(meta.id, durMs)
    if (bundle != null && mediaMetadata?.id == bundle.videoId) {
      podcastVideoState.transcriptLines = bundle.transcriptLines
      podcastVideoState.chapters = bundle.chapters
      podcastVideoState.episodeDescription = bundle.description.takeIf { it.isNotBlank() }
      podcastVideoState.episodeDateLabel = bundle.uploadDate
      podcastVideoState.showNameOverride = bundle.showName
      podcastVideoState.showAvatarUrl = bundle.showAvatarUrl
      podcastVideoState.showChannelId = bundle.channelId
      podcastVideoState.showChannelUrl = bundle.channelUrl
      podcastVideoState.creatorEpisodes = bundle.creatorEpisodes
      podcastVideoState.relatedVideos = bundle.relatedVideos
      if (!bundle.subtitleLanguage.isNullOrBlank()) {
        podcastVideoState.subtitleLanguageLabel = bundle.subtitleLanguage
      }
    }
    podcastVideoState.isEnriching = false
  }

  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val playerBackgroundPref by
    rememberEnumPreference(
      key = PlayerBackgroundStyleKey,
      defaultValue = PlayerBackgroundStyle.GRADIENT,
    )
  val playerBackground = if (isNothing) PlayerBackgroundStyle.DEFAULT else playerBackgroundPref
  val playerButtonsStyle by
    rememberEnumPreference(key = PlayerButtonsStyleKey, defaultValue = PlayerButtonsStyle.DEFAULT)

  val isSystemInDarkTheme = isSystemInDarkTheme()
  val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
  val useDarkTheme =
    remember(darkTheme, isSystemInDarkTheme, isNothing, nothingTokens.isDark) {
      when {
        isNothing -> nothingTokens.isDark
        darkTheme == DarkMode.AUTO -> isSystemInDarkTheme
        else -> darkTheme == DarkMode.ON
      }
    }

  val dataSaverEnabled by
    rememberPreference(key = echo.music.iad1tya.constants.DataSaverEnabledKey, defaultValue = false)
  val enableCanvasPref by rememberPreference(CanvasThumbnailAnimationKey, defaultValue = true)
  val enableCanvas = if (dataSaverEnabled || isEpisode || isNothing) false else enableCanvasPref

  val shouldUseDarkButtonColors =
    remember(playerBackground, useDarkTheme, isNothing, nothingTokens.isDark) {
      if (isNothing) {
        nothingTokens.isDark
      } else {
        when (playerBackground) {
          PlayerBackgroundStyle.BLUR,
          PlayerBackgroundStyle.GRADIENT,
          PlayerBackgroundStyle.GLOW_ANIMATED,
          PlayerBackgroundStyle.APPLE_MUSIC,
          PlayerBackgroundStyle.LIVE_MESH,
          PlayerBackgroundStyle.LIQUID_GLASS -> true
          PlayerBackgroundStyle.DEFAULT -> useDarkTheme
        }
      }
    }
  val isPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()
  val isCrossfading by playerConnection.isCrossfading.collectAsStateWithLifecycle()
  val isAutomixing by playerConnection.isAutomixing.collectAsStateWithLifecycle()
  val mixOn by playerConnection.service.mixOn.collectAsStateWithLifecycle()
  val mixStatus by playerConnection.service.mixStatus.collectAsStateWithLifecycle()
  val automixDebug by playerConnection.automixDebugInfo.collectAsStateWithLifecycle()
  val automixDebugOverlayEnabled by
    rememberPreference(echo.music.iad1tya.constants.AutomixDebugOverlayKey, false)

  var currentAudioFormat by remember { mutableStateOf<androidx.media3.common.Format?>(null) }
  DisposableEffect(playerConnection, isCrossfading) {
    val playerToListen = playerConnection.player
    val listener =
      object : Player.Listener {
        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
          val audioTrack = tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO }
          currentAudioFormat = audioTrack?.getTrackFormat(0)
        }
      }
    playerToListen.addListener(listener)
    currentAudioFormat =
      playerToListen.currentTracks.groups
        .firstOrNull { it.type == C.TRACK_TYPE_AUDIO }
        ?.getTrackFormat(0)
    onDispose { playerToListen.removeListener(listener) }
  }
  val swipeLyrics by rememberPreference(SwipeLyricsKey, false)
  val enableLyricsThumbnailPlayPause by rememberPreference(EnableLyricsThumbnailPlayPauseKey, false)
  val isKeepScreenOn by rememberPreference(KeepScreenOn, false)
  val keepScreenOn = isPlaying && isKeepScreenOn

  var isTopLight by remember(mediaMetadata?.id) { mutableStateOf(false) }

  LaunchedEffect(mediaMetadata?.id, playerBackground, useDarkTheme) {
    val currentMetadata = mediaMetadata
    if (playerBackground == PlayerBackgroundStyle.DEFAULT) {
      isTopLight = !useDarkTheme
      return@LaunchedEffect
    }
    if (currentMetadata == null || currentMetadata.thumbnailUrl == null) {
      isTopLight = false
      return@LaunchedEffect
    }

    withContext(Dispatchers.IO) {
      val entry =
        echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getOrExtract(
          context = context,
          url = currentMetadata.thumbnailUrl,
        )
      withContext(Dispatchers.Main) {
        isTopLight = entry != null && entry.topLuminance > 0.55f
      }
    }
  }

  DisposableEffect(
    playerBackground,
    state.isExpanded,
    useDarkTheme,
    keepScreenOn,
    mediaMetadata?.id,
    isTopLight,
  ) {
    val window = (context as? android.app.Activity)?.window
    if (window != null && state.isExpanded) {
      val insetsController = WindowCompat.getInsetsController(window, window.decorView)

      if (isNothing) {
        insetsController.isAppearanceLightStatusBars = !nothingTokens.isDark
      } else {
        // Always keep status bar icons crisp white on the expanded player (Spotify parity)
        // so clock, signal, and battery stay readable on dark/colored/Canvas backgrounds.
        insetsController.isAppearanceLightStatusBars = false
      }

      if (keepScreenOn && state.isExpanded)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    onDispose {
      if (window != null) {
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = !useDarkTheme
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      }
    }
  }
  val onBackgroundColor =
    when {
      isNothing -> nothingTokens.textPrimary
      playerBackground == PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.secondary
      else -> MaterialTheme.colorScheme.onSurface
    }
  val useBlackBackground =
    remember(isSystemInDarkTheme, darkTheme, pureBlack) {
      val useDarkTheme =
        if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
      useDarkTheme && pureBlack
    }

  val playbackState by playerConnection.playbackState.collectAsStateWithLifecycle()
  val currentFormatEntity by database.format(mediaMetadata?.id).collectAsStateWithLifecycle(initialValue = null)
  val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
  val automix by playerConnection.service.automixItems.collectAsStateWithLifecycle()
  val repeatMode by playerConnection.repeatMode.collectAsStateWithLifecycle()
  val canSkipPrevious by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()
  val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()
  val isMuted by playerConnection.isMuted.collectAsStateWithLifecycle()

  val (audioQuality) = rememberEnumPreference(AudioQualityKey, defaultValue = AudioQuality.AUTO)
  val sliderStyle by rememberEnumPreference(SliderStyleKey, SliderStyle.SLIM)
  val squigglySlider by rememberPreference(SquigglySliderKey, defaultValue = false)
  val wavyPlayPause by rememberPreference(WavyPlayPauseKey, defaultValue = true)

  val listenTogetherManager = LocalListenTogetherManager.current
  val isListenTogetherGuest by
    listenTogetherManager?.guestPlaybackRestricted?.collectAsStateWithLifecycle(initialValue = false)
      ?: remember { mutableStateOf(false) }

  val castHandler =
    remember(playerConnection) {
      try {
        playerConnection.service.castConnectionHandler
      } catch (e: Exception) {
        null
      }
    }
  val isCasting by castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
  val castDeviceName by
    castHandler?.castDeviceName?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) }
  val castPosition by
    castHandler?.castPosition?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }
  val castDuration by
    castHandler?.castDuration?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }
  val castIsPlaying by
    castHandler?.castIsPlaying?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
  val castVolume by
    castHandler?.castVolume?.collectAsStateWithLifecycle() ?: remember { mutableFloatStateOf(1f) }

  val effectiveIsPlaying =
    when {
      isCasting -> castIsPlaying
      isLanRemote -> lanRemotePlaying
      else -> isPlaying
    }

  val positionState = remember { mutableLongStateOf(0L) }
  val durationState = remember { mutableLongStateOf(0L) }

  var position by positionState
  var duration by durationState

  val effectivePosition by remember {
    derivedStateOf {
      when {
        isCasting -> castPosition
        isLanRemote -> lanRemotePosition
        else -> position
      }
    }
  }
  val effectivePositionProvider: () -> Long = remember { { effectivePosition } }
  val durationProvider: () -> Long = remember { { durationState.longValue } }

  var sliderPosition by remember { mutableStateOf<Long?>(null) }

  val automixDebugOverlay: @Composable () -> Unit = {
    if (automixDebugOverlayEnabled) {
      val analysis by playerConnection.analysisProgress.collectAsStateWithLifecycle()
      automixDebug?.let { dbg ->
        val mono =
          MaterialTheme.typography.labelSmall.copy(
            fontSize = 9.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
          )
        Column(
          modifier =
            Modifier.padding(horizontal = PlayerHorizontalPadding, vertical = 4.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color.Black.copy(alpha = 0.45f))
              .padding(6.dp),
        ) {
          Text("AUTOMIX  ${dbg.status}", style = mono, color = Color.White)
          dbg.lastVerdict?.let { verdict ->
            // How the last transition went: green beat match, amber smooth, red fallback.
            val verdictColor =
              when (dbg.lastVerdictLevel) {
                echo.music.iad1tya.playback.MusicService.AutomixDebugInfo.VERDICT_BEAT_MATCH -> Color(0xFF69F0AE)
                echo.music.iad1tya.playback.MusicService.AutomixDebugInfo.VERDICT_FALLBACK -> Color(0xFFFF5252)
                else -> Color(0xFFFFD740)
              }
            Text(
              "last: $verdict",
              style = mono.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
              color = verdictColor,
            )
          }
          Text(
            "out: ${dbg.outBpm?.let { "%.1f bpm".format(it) } ?: "—"}" +
              (dbg.outConfidence?.let { "  conf %.2f".format(it) } ?: "") +
              (dbg.outMixOutMs?.takeIf { it > 0 }?.let { "  mixOut ${makeTimeString(it)}" } ?: ""),
            style = mono,
            color = Color.White.copy(alpha = 0.85f),
          )
          Text(
            "in:  ${dbg.inBpm?.let { "%.1f bpm".format(it) } ?: "—"}" +
              (dbg.inConfidence?.let { "  conf %.2f".format(it) } ?: "") +
              (dbg.inMixInMs?.takeIf { it > 0 }?.let { "  mixIn ${makeTimeString(it)}" } ?: ""),
            style = mono,
            color = Color.White.copy(alpha = 0.85f),
          )
          if (dbg.triggerTimeMs != null) {
            val remainingS =
              ((dbg.triggerTimeMs - (sliderPosition ?: effectivePosition)) / 1000).coerceAtLeast(0)
            Text(
              "mix @ ${makeTimeString(dbg.triggerTimeMs)} (in ${remainingS}s)" +
                (dbg.incomingStartMs?.let { "  from ${makeTimeString(it)}" } ?: "") +
                (dbg.tempoRatio?.let { "  ×%.3f".format(it) } ?: "") +
                (dbg.phaseErrorMs?.let { "  phase ${it}ms" } ?: ""),
              style = mono,
              color = Color.White.copy(alpha = 0.85f),
            )
          }
          if (analysis.total > 0) {
            Text(
              "analysis ${analysis.ready}/${analysis.total}" +
                if (analysis.complete) " (ready)" else "",
              style = mono,
              color = Color.White.copy(alpha = 0.85f),
            )
          }
        }
      }
    }
  }

  var lastManualSeekTime by remember { mutableLongStateOf(0L) }

  var gradientColors by remember { mutableStateOf<List<Color>>(emptyList()) }
  val gradientColorsCache = remember { android.util.LruCache<String, List<Color>>(32) }
  var lyricsCardAccentColor by remember { mutableStateOf(Color(0xFF243249)) }
  val lyricsCardColorCache = remember { android.util.LruCache<String, Color>(32) }

  // An automix pick is only a last resort to keep playback going when nothing follows. It must not
  // be appended while the queue of a song that just started is still loading: a one-item queue
  // takes the pick right after the current song, and it then sits in front of the whole radio that
  // arrives a moment later (an unrelated track every time a searched song was skipped). Running it
  // in composition also meant one append per recomposition instead of one per empty queue.
  LaunchedEffect(canSkipNext, automix.firstOrNull()?.mediaId) {
    if (canSkipNext || automix.isEmpty()) return@LaunchedEffect
    // Let a queue that just started deliver its first page before treating the queue as empty.
    delay(AUTOMIX_APPEND_GRACE_MS)
    if (playerConnection.player.hasNextMediaItem()) return@LaunchedEffect
    playerConnection.service.addToQueueAutomix(automix[0], 0)
  }

  val isSheetActiveForReceivers = echo.music.iad1tya.ui.theme.LocalIsPlayerSheetActive.current
  val bluetoothTracker = remember(context) { BluetoothAudioTracker(context) }
  DisposableEffect(bluetoothTracker, isSheetActiveForReceivers) {
    if (isSheetActiveForReceivers) {
      bluetoothTracker.start()
    }
    onDispose { bluetoothTracker.stop() }
  }
  val bluetoothTelemetry by bluetoothTracker.telemetry.collectAsStateWithLifecycle()

  val dacDeviceState by (playerConnection.service.usbDacManager.activeDacFlow).collectAsStateWithLifecycle()

  val bluetoothDeviceName by
    produceState<String?>(initialValue = getConnectedBluetoothDeviceName(context), isSheetActiveForReceivers) {
      if (!isSheetActiveForReceivers) return@produceState
      value = getConnectedBluetoothDeviceName(context)
      val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

      val receiver =
        object : BroadcastReceiver() {
          override fun onReceive(context: Context, intent: Intent) {
            value = getConnectedBluetoothDeviceName(context)
          }
        }

      val callback =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(
              addedDevices: Array<out android.media.AudioDeviceInfo>?,
            ) {
              value = getConnectedBluetoothDeviceName(context)
            }

            override fun onAudioDevicesRemoved(
              removedDevices: Array<out android.media.AudioDeviceInfo>?,
            ) {
              value = getConnectedBluetoothDeviceName(context)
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

  val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
  val maxSystemVolume = remember {
    audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
  }
  val systemVolume by
    produceState(
      initialValue =
        audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxSystemVolume,
      isSheetActiveForReceivers,
    ) {
      if (!isSheetActiveForReceivers) return@produceState
      value = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxSystemVolume
      val receiver =
        object : BroadcastReceiver() {
          override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == "android.media.VOLUME_CHANGED_ACTION") {
              value =
                audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxSystemVolume
            }
          }
        }
      val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
      androidx.core.content.ContextCompat.registerReceiver(
        context,
        receiver,
        filter,
        androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
      )
      awaitDispose { context.unregisterReceiver(receiver) }
    }

  val defaultGradientColors =
    listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant)
  val fallbackColor = MaterialTheme.colorScheme.surface.toArgb()

  LaunchedEffect(mediaMetadata?.id, playerBackground) {
    val currentMetadata = mediaMetadata
    val needsGradient =
      playerBackground == PlayerBackgroundStyle.GRADIENT ||
        playerBackground == PlayerBackgroundStyle.GLOW_ANIMATED

    if (currentMetadata != null && currentMetadata.thumbnailUrl != null) {
      val cachedCardColor = lyricsCardColorCache[currentMetadata.id]
      if (cachedCardColor != null) {
        lyricsCardAccentColor = cachedCardColor
      }
      val cachedColors = if (needsGradient) gradientColorsCache[currentMetadata.id] else null
      if (cachedColors != null) {
        gradientColors = cachedColors
      }
      if (cachedCardColor != null && (!needsGradient || cachedColors != null)) {
        return@LaunchedEffect
      }
      if (!needsGradient) {
        gradientColors = emptyList()
      }
      // Prioritize the sheet expand/drag spring animation on frame 1 before running Palette extraction.
      if (state.isDragging || (!state.isExpanded && state.progress > 0.01f)) {
        delay(280L)
      }
      withContext(Dispatchers.IO) {
        val entry =
          echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getOrExtract(
            context = context,
            url = currentMetadata.thumbnailUrl,
            fallbackColor = Color(fallbackColor),
          )
        if (entry != null) {
          val palette = entry.palette
          val extractedCardColor = extractSpotifyLyricsCardColor(palette)
          lyricsCardColorCache.put(currentMetadata.id, extractedCardColor)
          val extractedColors =
            if (needsGradient) {
              if (playerBackground == PlayerBackgroundStyle.GLOW_ANIMATED) {
                listOfNotNull(
                    palette.getVibrantColor(fallbackColor).let { Color(it) },
                    palette.getLightVibrantColor(fallbackColor).let { Color(it) },
                    palette.getDarkVibrantColor(fallbackColor).let { Color(it) },
                    palette.getMutedColor(fallbackColor).let { Color(it) },
                    palette.getLightMutedColor(fallbackColor).let { Color(it) },
                    palette.getDarkMutedColor(fallbackColor).let { Color(it) },
                  )
                  .distinct()
                  .map {
                    PlayerColorExtractor.clampForWhiteTextContrast(it, maxLuminance = 0.20f)
                  }
              } else {
                PlayerColorExtractor.extractGradientColors(
                  palette = palette,
                  fallbackColor = fallbackColor,
                  baseCanvas = if (useBlackBackground) Color.Black else Color(0xFF121212),
                )
              }
            } else {
              emptyList()
            }
          if (needsGradient) {
            gradientColorsCache.put(currentMetadata.id, extractedColors)
          }
          withContext(Dispatchers.Main) {
            lyricsCardAccentColor = extractedCardColor
            if (needsGradient) {
              gradientColors = extractedColors
            }
          }
        }
      }
    } else {
      gradientColors = emptyList()
    }
  }

  val TextBackgroundColor by
    animateColorAsState(
      targetValue =
        when {
          isNothing -> nothingTokens.textPrimary
          isLocalMedia -> Color.White
          playerBackground == PlayerBackgroundStyle.DEFAULT ->
            MaterialTheme.colorScheme.onBackground
          else -> Color.White
        },
      label = "TextBackgroundColor",
    )

  val icBackgroundColor by
    animateColorAsState(
      targetValue =
        when {
          isNothing -> nothingTokens.canvas
          isLocalMedia -> Color.Black
          playerBackground == PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.surface
          else -> Color.Black
        },
      label = "icBackgroundColor",
    )

  var canvasArtwork by remember(mediaMetadata?.id) { mutableStateOf<CanvasArtwork?>(null) }
  CanvasArtworkFetchEffect(
    mediaMetadata = mediaMetadata,
    enableCanvas = enableCanvas,
    isEpisode = isEpisode,
    context = context,
    onCanvasArtwork = { canvasArtwork = it },
  )

  // Spotify-grade Canvas preloader + bounded warm pool backed by 512 MB OfflineCanvasCache.
  // Never open SimpleCache or runBlocking DataStore on the Main thread during warm-up.
  val canvasPreloader = remember { CanvasPreloader() }
  val canvasDownloadUtil = LocalDownloadUtil.current
  var canvasCache by
    remember { mutableStateOf(echo.music.iad1tya.playback.OfflineCanvasCache.peek()) }
  LaunchedEffect(context, canvasDownloadUtil, enableCanvas, isSheetActiveForReceivers) {
    if (canvasCache == null && enableCanvas && isSheetActiveForReceivers) {
      canvasCache =
        echo.music.iad1tya.playback.OfflineCanvasCache.getAsync(
          context,
          canvasDownloadUtil.databaseProvider,
        )
    }
  }
  val canvasPlayerPool =
    remember(context) {
      CanvasPlayerPool(context = context, downloadCache = canvasCache, maxPlayers = 1)
    }
  LaunchedEffect(canvasCache) {
    canvasPlayerPool.attachCache(canvasCache)
  }
  val preloadedCanvasMap by canvasPreloader.canvasMap.collectAsStateWithLifecycle()
  val canvasPoolVersion by canvasPlayerPool.stateVersion.collectAsStateWithLifecycle()
  val canvasDragOffsetX = remember { androidx.compose.animation.core.Animatable(0f) }
  val canvasDragScope = rememberCoroutineScope()
  // Conflated drag channel eliminates per-move coroutine allocations during cover/canvas swipes.
  val canvasDragChannel = remember { kotlinx.coroutines.channels.Channel<Float>(kotlinx.coroutines.channels.Channel.CONFLATED) }
  LaunchedEffect(canvasDragChannel) {
    for (next in canvasDragChannel) {
      canvasDragOffsetX.snapTo(next)
    }
  }

  val prevQueueMediaItem =
    remember(mediaMetadata?.id) {
      val p = playerConnection.player
      val idx = p.previousMediaItemIndex
      if (idx != androidx.media3.common.C.INDEX_UNSET && idx in 0 until p.mediaItemCount && idx != p.currentMediaItemIndex) {
        p.getMediaItemAt(idx)
      } else {
        null
      }
    }
  val nextQueueMediaItem =
    remember(mediaMetadata?.id) {
      val p = playerConnection.player
      val idx = p.nextMediaItemIndex
      if (idx != androidx.media3.common.C.INDEX_UNSET && idx in 0 until p.mediaItemCount && idx != p.currentMediaItemIndex) {
        p.getMediaItemAt(idx)
      } else {
        null
      }
    }
  val currentQueueMediaItem =
    remember(mediaMetadata?.id) { playerConnection.player.currentMediaItem }

  LaunchedEffect(mediaMetadata?.id, canvasArtwork) {
    val id = mediaMetadata?.id ?: return@LaunchedEffect
    if (canvasArtwork != null) {
      canvasPreloader.putKnown(id, canvasArtwork)
    }
  }

  LaunchedEffect(mediaMetadata?.id) {
    canvasDragOffsetX.snapTo(0f)
  }

  DisposableEffect(canvasPlayerPool, canvasPreloader) {
    onDispose {
      canvasPreloader.dispose()
      canvasPlayerPool.dispose()
    }
  }

  val (textButtonColor, iconButtonColor) =
    when {
      isNothing -> Pair(nothingTokens.textPrimary, nothingTokens.canvas)
      isLocalMedia ||
        playerBackground == PlayerBackgroundStyle.BLUR ||
        playerBackground == PlayerBackgroundStyle.GRADIENT ||
        playerBackground == PlayerBackgroundStyle.GLOW_ANIMATED ||
        playerBackground == PlayerBackgroundStyle.APPLE_MUSIC ||
        playerBackground == PlayerBackgroundStyle.LIVE_MESH ||
        playerBackground == PlayerBackgroundStyle.LIQUID_GLASS -> {
        when (playerButtonsStyle) {
          PlayerButtonsStyle.DEFAULT -> Pair(Color.White, Color.Black)
          PlayerButtonsStyle.PRIMARY ->
            Pair(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
          PlayerButtonsStyle.TERTIARY ->
            Pair(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary)
        }
      }
      else -> {
        when (playerButtonsStyle) {
          PlayerButtonsStyle.DEFAULT ->
            if (useDarkTheme) Pair(Color.White, Color.Black) else Pair(Color.Black, Color.White)
          PlayerButtonsStyle.PRIMARY ->
            Pair(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
          PlayerButtonsStyle.TERTIARY ->
            Pair(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary)
        }
      }
    }

  val (sideButtonContainerColor, sideButtonContentColor) =
    when {
      isNothing -> Pair(nothingTokens.surface1, nothingTokens.textPrimary)
      playerButtonsStyle == PlayerButtonsStyle.DEFAULT ->
        Pair(Color.White.copy(alpha = 0.2f), Color.White)
      playerButtonsStyle == PlayerButtonsStyle.PRIMARY ->
        Pair(
          MaterialTheme.colorScheme.primaryContainer,
          MaterialTheme.colorScheme.onPrimaryContainer,
        )
      else ->
        Pair(
          MaterialTheme.colorScheme.tertiaryContainer,
          MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }

  val download by
    LocalDownloadUtil.current.getDownload(mediaMetadata?.id ?: "").collectAsStateWithLifecycle(initialValue = null)

  val sleepTimerEnabled =
    remember(
      playerConnection.service.sleepTimer.triggerTime,
      playerConnection.service.sleepTimer.pauseWhenSongEnd,
    ) {
      playerConnection.service.sleepTimer.isActive
    }

  val motionBudget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current

  var showSleepTimerDialog by remember { mutableStateOf(false) }
  var showAudioDeviceBottomSheet by remember { mutableStateOf(false) }
  var showOriginalVersionPicker by remember { mutableStateOf(false) }
  val versionPickerSnackbarHostState =
    echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val versionPickerScope = rememberCoroutineScope()

  if (showAudioDeviceBottomSheet) {
    AudioDeviceBottomSheet(onDismiss = { showAudioDeviceBottomSheet = false })
  }

  if (showOriginalVersionPicker && mediaMetadata != null) {
    val activeMeta = mediaMetadata
    val refDurationMs =
      duration.takeIf { it > 0L }
        ?: (activeMeta.duration.takeIf { it > 0 }?.times(1000L) ?: 0L)
    com.music.echo.ui.menu.VersionPickerSheet(
      mediaMetadata = activeMeta,
      referenceDurationMs = refDurationMs,
      onSelectOverride = { override ->
        playerConnection.service.switchTrackSourceAndReload(activeMeta.id, override)
        val msg =
          when (override.mode) {
            echo.music.iad1tya.data.sources.TrackSourceOverrideMode.FORCE_YOUTUBE ->
              "Switched to Original"
            echo.music.iad1tya.data.sources.TrackSourceOverrideMode.PIN_JIOSAAVN ->
              "Pinned JioSaavn version"
            echo.music.iad1tya.data.sources.TrackSourceOverrideMode.AUTO ->
              "Reset to automatic source"
          }
        echo.music.iad1tya.ui.component.showCadenceFeedback(
          message = msg,
          snackbarHostState = versionPickerSnackbarHostState,
          scope = versionPickerScope,
          context = context,
        )
      },
      onDismiss = { showOriginalVersionPicker = false },
    )
  }

  var sleepTimerValue by remember { mutableFloatStateOf(30f) }
  if (showSleepTimerDialog) {
    val nextChapterEndMs =
      if (isEpisode && podcastVideoState.chapters.size > 1) {
        val curPos = effectivePosition
        podcastVideoState.chapters
          .map { it.startMs }
          .firstOrNull { it > curPos + 2_000L }
      } else null
    SpotifySleepTimerSheet(
      isTimerActive = sleepTimerEnabled,
      endOfTrackLabel = if (isEpisode) "End of episode" else "End of track",
      onSelectEndOfChapter =
        nextChapterEndMs?.let { boundaryMs ->
          { playerConnection.service.sleepTimer.startEndOfChapter(boundaryMs) }
        },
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

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }

  echo.music.iad1tya.ui.menu.SavedInCurrentMediaSheet(
    isVisible = showChoosePlaylistDialog,
    mediaMetadata = mediaMetadata,
    durationMs = maxOf(duration, playerConnection.displayDuration, (mediaMetadata?.duration ?: 0) * 1000L),
    launchedFromPodcast = isPodcastQueueContext || restoredPodcastSnapshotMatches,
    onDismiss = { showChoosePlaylistDialog = false },
  )

  var showInlineLyrics by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(isEpisode) {
    if (isEpisode) {
      showInlineLyrics = false
    }
  }

  var isFullScreen by rememberSaveable { mutableStateOf(false) }

  val hideStatusBarOnFullscreen by
    rememberPreference(HideStatusBarOnFullscreenKey, defaultValue = false)

  DisposableEffect(isFullScreen, hideStatusBarOnFullscreen) {
    val window = (context as? android.app.Activity)?.window
    if (window != null) {
      val insetsController = WindowCompat.getInsetsController(window, window.decorView)
      if (isFullScreen && hideStatusBarOnFullscreen) {
        insetsController.hide(WindowInsetsCompat.Type.statusBars())
        insetsController.systemBarsBehavior =
          WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      } else {
        insetsController.show(WindowInsetsCompat.Type.statusBars())
      }
    }

    onDispose {
      if (window != null) {
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.show(WindowInsetsCompat.Type.statusBars())
      }
    }
  }

  // Another song on screen (a mix shows the next one before the player is on it): a drag begun on
  // the one before is dropped, its position means nothing on this one.
  LaunchedEffect(mediaMetadata?.id) { sliderPosition = null }

  // The bar follows the song being played: position and length are re-read together whenever the
  // player's state or song changes, and twice a second while it plays. Before, the length was only
  // refreshed while playing, so a new song kept the previous one's until the next state change.
  // Read sheet state directly (LocalIsPlayerSheetActive is provided INSIDE BottomSheet below,
  // so reading the CompositionLocal here always returned false and froze 0:00 / 0:00!).
  val isPlayerSheetActive by
    remember(state) {
      derivedStateOf { state.progress > 0.005f || state.isExpanded }
    }
  val isPlayerSheetSettled by
    remember(state) {
      derivedStateOf { state.isSettled }
    }
  LaunchedEffect(
    isPlaying,
    playbackState,
    mediaMetadata?.id,
    isCasting,
    isLanRemote,
    isPlayerSheetActive,
    motionBudget.isLifecycleStarted,
  ) {
    // A LAN remote shows the other device's position (below).
    if (isCasting || isLanRemote || !motionBudget.isLifecycleStarted) return@LaunchedEffect
    // Refresh once on track/state change; only tick continuously while the player sheet is open
    // (MiniPlayer drives its own progress strip when collapsed).
    if (sliderPosition == null) {
      position = playerConnection.displayPosition
      duration =
        echo.music.iad1tya.playback.PlaybackCutoffGuard.computeDisplayDuration(
          // Only a metadata length that belongs to the song being played.
          mediaMetadata?.takeIf { it.id == playerConnection.player.currentMediaItem?.mediaId }?.duration,
          playerConnection.displayDuration,
        )
    }
    // Tick continuously while playing & app is foregrounded: 200ms when Player sheet is open,
    // 500ms when collapsed so the MiniPlayer progress bar glides live just like Spotify.
    if (!isPlaying) return@LaunchedEffect
    val tickMs = if (isPlayerSheetActive) 200L else 500L
    while (isActive) {
      delay(tickMs)
      if (sliderPosition == null) {
        position = playerConnection.displayPosition
        duration =
          echo.music.iad1tya.playback.PlaybackCutoffGuard.computeDisplayDuration(
            mediaMetadata?.takeIf { it.id == playerConnection.player.currentMediaItem?.mediaId }?.duration,
            playerConnection.displayDuration,
          )
      }
    }
  }

  LaunchedEffect(isLanRemote, lanRemotePosition, lanRemoteDuration) {
    if (isLanRemote && sliderPosition == null) {
      val timeSinceManualSeek = System.currentTimeMillis() - lastManualSeekTime
      if (timeSinceManualSeek > 1200) {
        position = lanRemotePosition
        if (lanRemoteDuration > 0) duration = lanRemoteDuration
      }
    }
  }

  LaunchedEffect(isCasting, castPosition, castDuration) {
    if (isCasting && sliderPosition == null) {
      val timeSinceManualSeek = System.currentTimeMillis() - lastManualSeekTime
      if (timeSinceManualSeek > 1500) {

        position = castPosition
        if (castDuration > 0) duration = castDuration
      }
    }
  }

  val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
  val hideStaticQueueBar = !useNewPlayerDesign && !isLandscape

  val dismissedBound =
    if (hideStaticQueueBar) 0.dp
    else QueuePeekHeight + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

  val queueSheetState =
    rememberBottomSheetState(
      dismissedBound = dismissedBound,
      expandedBound = state.expandedBound,
      collapsedBound = dismissedBound + 1.dp,
      initialAnchor = 1,
    )

  LaunchedEffect(expandQueueRequested) {
    if (expandQueueRequested) {
      state.expandSoft()
      queueSheetState.expandSoft()
      onQueueExpanded()
    }
  }

  LaunchedEffect(showPlayerMenuRequested, mediaMetadata) {
    val activeMeta = mediaMetadata
    if (showPlayerMenuRequested && activeMeta != null) {
      state.expandSoft()
      menuState.show {
        PlayerMenu(
          mediaMetadata = activeMeta,
          navController = navController,
          playerBottomSheetState = state,
          onShowDetailsDialog = {
            bottomSheetPageState.show { ShowMediaInfo(activeMeta.id) }
          },
          onDismiss = menuState::dismiss,
        )
      }
      onPlayerMenuShown()
    }
  }

  LaunchedEffect(showLyricsRequested) {
    if (showLyricsRequested) {
      state.expandSoft()
      showInlineLyrics = true
      onLyricsShown()
    }
  }

  val bottomSheetBackgroundColor =
    when {
      isNothing -> nothingTokens.canvas
      isLocalMedia -> Color.Black
      useBlackBackground -> Color.Black
      else -> MaterialTheme.colorScheme.background
    }

  val _canvasPoolTick = canvasPoolVersion
  var standaloneCanvasReady by remember(mediaMetadata?.id) { mutableStateOf(false) }
  var standaloneCanvasFailed by remember(mediaMetadata?.id) { mutableStateOf(false) }

  val currentCanvasMediaId = mediaMetadata?.id
  val currentPooledReady =
    remember(currentCanvasMediaId, _canvasPoolTick) {
      canvasPlayerPool.isReady(currentCanvasMediaId)
    }
  val currentPooledFailed =
    remember(currentCanvasMediaId, _canvasPoolTick) {
      canvasPlayerPool.hasFailed(currentCanvasMediaId)
    }

  val backgroundAlphaProvider = remember(state) { { state.progress.coerceIn(0f, 1f) } }
  val showCanvas by remember(state) { derivedStateOf { backgroundAlphaProvider() > 0.01f } }
  val isCanvasEligible =
    !isEpisode &&
      enableCanvas &&
      motionBudget.allowCanvas &&
      canvasArtwork != null &&
      !currentPooledFailed &&
      !standaloneCanvasFailed &&
      podcastVideoState.mode != echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO
  // ONLY hide the album art card once the Canvas video actually renders its first frame!
  // If Canvas is still loading, blocked by memory pressure, or failed, keep the album card visible.
  val isCanvasActive =
    isCanvasEligible && (currentPooledReady || standaloneCanvasReady)

  val canPoolCanvas = isPlayerSheetSettled && enableCanvas && !dataSaverEnabled && !isEpisode

  // Pre-fetch prev / current / next Canvas URLs when expanded & Data Saver is OFF.
  LaunchedEffect(mediaMetadata?.id, canPoolCanvas, prevQueueMediaItem?.mediaId, nextQueueMediaItem?.mediaId) {
    if (!canPoolCanvas) {
      canvasPreloader.cancel()
      return@LaunchedEffect
    }
    val refs =
      listOfNotNull(
        CanvasTrackRef.fromMediaItem(prevQueueMediaItem),
        CanvasTrackRef.fromMediaItem(currentQueueMediaItem),
        CanvasTrackRef.fromMediaItem(nextQueueMediaItem),
      )
    canvasPreloader.prefetch(context, refs)
  }

  // Keep up to 1 muted looping Canvas ExoPlayer warm across expand/collapse transitions.
  // Isolated into a helper composable to keep BottomSheetPlayer's DFA graph small for Kotlin 2.5.
  CanvasPoolLifecycleEffects(
    context = context,
    databaseProvider = canvasDownloadUtil.databaseProvider,
    canPoolCanvas = canPoolCanvas,
    allowCanvas = motionBudget.allowCanvas,
    isPlaying = isPlaying,
    currentMediaId = mediaMetadata?.id,
    canvasArtwork = canvasArtwork,
    preloadedCanvasMap = preloadedCanvasMap,
    prevMediaId = prevQueueMediaItem?.mediaId,
    nextMediaId = nextQueueMediaItem?.mediaId,
    canvasPlayerPool = canvasPlayerPool,
    isPlayerSheetActive = isPlayerSheetActive && motionBudget.isLifecycleStarted,
    enableCanvas = enableCanvas,
    dataSaverEnabled = dataSaverEnabled,
    isEpisode = isEpisode,
  )

  BottomSheet(
    state = state,
    modifier = modifier,
    background = {
      val backgroundThumbnailUrl =
        mediaMetadata?.thumbnailUrl
          ?: playerConnection.player.currentMediaItem?.mediaMetadata?.artworkUri?.toString()
      Box(modifier = Modifier.fillMaxSize().background(bottomSheetBackgroundColor)) {
        if (!isNothing) {
          when (playerBackground) {
            PlayerBackgroundStyle.BLUR -> {
              AnimatedContent(
                targetState = backgroundThumbnailUrl,
                transitionSpec = {
                  fadeIn(tween(echo.music.iad1tya.ui.theme.CadenceMotion.ColorCrossfadeMs, easing = echo.music.iad1tya.ui.theme.CadenceMotion.EmphasizedDecel))
                    .togetherWith(
                      fadeOut(tween(echo.music.iad1tya.ui.theme.CadenceMotion.ColorCrossfadeMs, easing = echo.music.iad1tya.ui.theme.CadenceMotion.EmphasizedDecel)),
                    )
                },
                label = "blurBackground",
              ) { thumbnailUrl ->
                if (thumbnailUrl != null) {
                  Box(modifier = Modifier.graphicsLayer { alpha = backgroundAlphaProvider() }) {
                    val blurBgModel =
                      remember(thumbnailUrl) {
                        echo.music.iad1tya.utils.ArtworkCacheKey.request(
                          context = context,
                          rawUrl = thumbnailUrl,
                          sizePx = 24,
                          tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.BLUR,
                        )
                      }
                    AsyncImage(
                      model = blurBgModel,
                      contentDescription = null,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .background(
                            Brush.verticalGradient(
                              0.0f to Color.Black.copy(alpha = 0.56f),
                              0.18f to Color.Black.copy(alpha = 0.34f),
                              0.55f to Color.Black.copy(alpha = 0.42f),
                              1.0f to Color.Black.copy(alpha = 0.68f),
                            ),
                          ),
                    )
                  }
                }
              }
            }
            PlayerBackgroundStyle.GRADIENT -> {
              AnimatedContent(
                targetState = gradientColors,
                transitionSpec = {
                  fadeIn(tween(echo.music.iad1tya.ui.theme.CadenceMotion.ColorCrossfadeMs, easing = echo.music.iad1tya.ui.theme.CadenceMotion.EmphasizedDecel))
                    .togetherWith(
                      fadeOut(tween(echo.music.iad1tya.ui.theme.CadenceMotion.ColorCrossfadeMs, easing = echo.music.iad1tya.ui.theme.CadenceMotion.EmphasizedDecel)),
                    )
                },
                label = "gradientBackground",
              ) { colors ->
                if (colors.isNotEmpty()) {
                  val gradientColorStops =
                    if (colors.size >= 3) {
                      arrayOf(0.0f to colors[0], 0.5f to colors[1], 1.0f to colors[2])
                    } else {
                      arrayOf(
                        0.0f to colors[0],
                        0.6f to colors[0].copy(alpha = 0.7f),
                        1.0f to Color.Black,
                      )
                    }
                  Box(
                    Modifier.fillMaxSize()
                      .graphicsLayer { alpha = backgroundAlphaProvider() }
                      .background(Brush.verticalGradient(colorStops = gradientColorStops))
                      .background(Color.Black.copy(alpha = 0.2f)),
                  )
                }
              }
            }
            PlayerBackgroundStyle.GLOW_ANIMATED -> {
              AnimatedContent(
                targetState = gradientColors,
                transitionSpec = {
                  fadeIn(tween(echo.music.iad1tya.ui.theme.CadenceMotion.ColorCrossfadeMs, easing = echo.music.iad1tya.ui.theme.CadenceMotion.EmphasizedDecel))
                    .togetherWith(
                      fadeOut(tween(echo.music.iad1tya.ui.theme.CadenceMotion.ColorCrossfadeMs, easing = echo.music.iad1tya.ui.theme.CadenceMotion.EmphasizedDecel)),
                    )
                },
                label = "GlowAnimatedContent",
              ) { colors ->
                if (colors.isNotEmpty()) {
                  val progressState =
                    if (isPlaying && motionBudget.animateInPlayer) {
                      val infiniteTransition = rememberInfiniteTransition(label = "GlowAnimation")
                      infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec =
                          infiniteRepeatable(
                            animation = tween(20000, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart,
                          ),
                        label = "glowProgress",
                      )
                    } else {
                      remember { mutableFloatStateOf(0f) }
                    }

                  val fallbackGlow = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceCard
                  val baseColor = if (useBlackBackground) Color.Black else Color(0xFF121212)
                  val glowAlphas = remember { floatArrayOf(0.85f, 0.80f, 0.75f, 0.70f, 0.65f, 0.60f) }
                  // Cache 6 unit radial gradients at Offset.Zero — onDrawBehind only transforms them
                  // via translate+scale (ZERO Brush allocations & ZERO recompositions per frame!).
                  val unitBrushes =
                    remember(colors, fallbackGlow) {
                      Array(6) { idx ->
                        val c = colors.getOrElse(idx % colors.size) { fallbackGlow }
                        val a = glowAlphas[idx]
                        Brush.radialGradient(
                          colors = listOf(c.copy(alpha = a), c.copy(alpha = a * 0.52f), Color.Transparent),
                          center = Offset.Zero,
                          radius = 1f,
                        )
                      }
                    }

                  Box(
                    modifier =
                      Modifier.fillMaxSize()
                        .graphicsLayer { alpha = backgroundAlphaProvider() }
                        .drawWithCache {
                          val width = size.width
                          val height = size.height
                          val tau = (2.0 * kotlin.math.PI).toFloat()
                          fun osc(p: Float, min: Float, max: Float, phase: Float): Float {
                            val v = kotlin.math.sin(tau * (p + phase))
                            return min + (max - min) * ((v + 1f) * 0.5f)
                          }

                          val glowCoords = Array(6) { FloatArray(3) }

                          onDrawBehind {
                            val p = progressState.value
                            drawRect(color = baseColor)
                            glowCoords[0][0] = osc(p, 0.0f, 1.0f, 0.00f)
                            glowCoords[0][1] = osc(p, 0.0f, 0.5f, 0.07f)
                            glowCoords[0][2] = osc(p, 0.8f, 1.6f, 0.12f)
                            glowCoords[1][0] = osc(p, 1.0f, 0.0f, 0.20f)
                            glowCoords[1][1] = osc(p, 0.5f, 1.0f, 0.25f)
                            glowCoords[1][2] = osc(p, 0.7f, 1.5f, 0.18f)
                            glowCoords[2][0] = osc(p, 0.2f, 0.8f, 0.33f)
                            glowCoords[2][1] = osc(p, 0.8f, 0.2f, 0.36f)
                            glowCoords[2][2] = osc(p, 0.6f, 1.4f, 0.29f)
                            glowCoords[3][0] = osc(p, 0.3f, 0.7f, 0.44f)
                            glowCoords[3][1] = osc(p, 0.2f, 0.8f, 0.41f)
                            glowCoords[3][2] = osc(p, 0.9f, 1.7f, 0.47f)
                            glowCoords[4][0] = osc(p, 0.4f, 0.6f, 0.55f)
                            glowCoords[4][1] = osc(p, 0.0f, 1.0f, 0.51f)
                            glowCoords[4][2] = osc(p, 0.7f, 1.5f, 0.58f)
                            glowCoords[5][0] = osc(p, 0.0f, 1.0f, 0.66f)
                            glowCoords[5][1] = osc(p, 0.5f, 0.7f, 0.62f)
                            glowCoords[5][2] = osc(p, 0.8f, 1.8f, 0.69f)
                            for (i in 0 until 6) {
                              val cx = width * glowCoords[i][0]
                              val cy = height * glowCoords[i][1]
                              val rad = width * glowCoords[i][2]
                              drawContext.canvas.save()
                              drawContext.transform.translate(left = cx, top = cy)
                              drawContext.transform.scale(scaleX = rad, scaleY = rad, pivot = Offset.Zero)
                              drawCircle(brush = unitBrushes[i], radius = 1f, center = Offset.Zero)
                              drawContext.canvas.restore()
                            }
                          }
                        },
                  )
                }
              }
            }
            PlayerBackgroundStyle.APPLE_MUSIC -> {
              AnimatedContent(
                targetState = backgroundThumbnailUrl,
                transitionSpec = { fadeIn(tween(380)).togetherWith(fadeOut(tween(380))) },
                label = "appleMusicBackground",
              ) { thumbnailUrl ->
                if (thumbnailUrl != null) {
                  Box(
                    modifier =
                      Modifier.fillMaxSize().graphicsLayer { alpha = backgroundAlphaProvider() },
                  ) {
                    val blurBgModel =
                      remember(thumbnailUrl) {
                        echo.music.iad1tya.utils.ArtworkCacheKey.request(
                          context = context,
                          rawUrl = thumbnailUrl,
                          sizePx = 24,
                          tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.BLUR,
                        )
                      }
                    AsyncImage(
                      model = blurBgModel,
                      contentDescription = null,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )

                    val clearArtworkAlpha =
                      animateFloatAsState(
                        targetValue = if (showInlineLyrics) 0f else 1f,
                        animationSpec = tween(500),
                        label = "clearArtworkAlpha",
                      )

                    val useOffscreenFade = motionBudget.allowLiveBlur
                    Box(
                      modifier =
                        Modifier.fillMaxWidth()
                          .fillMaxHeight(0.68f)
                          .graphicsLayer {
                            val a = clearArtworkAlpha.value
                            alpha = a
                            compositingStrategy =
                              if (useOffscreenFade && a > 0.005f) CompositingStrategy.Offscreen
                              else CompositingStrategy.Auto
                          }
                          .drawWithCache {
                            val fadeBrush =
                              Brush.verticalGradient(
                                colorStops =
                                  arrayOf(
                                    0.00f to Color.Black,
                                    0.70f to Color.Black,
                                    0.88f to Color.Black.copy(alpha = 0.4f),
                                    1.00f to Color.Transparent,
                                  ),
                              )
                            val scrimFadeBrush =
                              Brush.verticalGradient(
                                colorStops =
                                  arrayOf(
                                    0.00f to Color.Transparent,
                                    0.68f to Color.Transparent,
                                    0.90f to bottomSheetBackgroundColor.copy(alpha = 0.65f),
                                    1.00f to bottomSheetBackgroundColor,
                                  ),
                              )
                            onDrawWithContent {
                              drawContent()
                              if (useOffscreenFade) {
                                drawRect(brush = fadeBrush, blendMode = BlendMode.DstIn)
                              } else {
                                drawRect(brush = scrimFadeBrush)
                              }
                            }
                          },
                    ) {
                      val heroArtModel =
                        remember(thumbnailUrl) {
                          echo.music.iad1tya.utils.ArtworkCacheKey.request(
                            context = context,
                            rawUrl = thumbnailUrl,
                            sizePx = 640,
                            tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.HERO,
                          )
                        }
                      AsyncImage(
                        model = heroArtModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                      )

                      if (isCanvasEligible && showCanvas) {
                        val _poolTick = canvasPoolVersion
                        val pooledCurr = mediaMetadata?.id?.let { canvasPlayerPool.getPlayer(it) }
                        if (pooledCurr != null && canPoolCanvas) {
                          CanvasPooledTextureView(
                            exoPlayer = pooledCurr,
                            isReady = canvasPlayerPool.isReady(mediaMetadata?.id),
                            modifier = Modifier.fillMaxSize(),
                          )
                        } else if (isPlayerSheetSettled && !state.isDragging) {
                          CanvasArtworkPlayer(
                            primaryUrl = canvasArtwork?.animated,
                            fallbackUrl = canvasArtwork?.videoUrl,
                            isPlaying = isPlaying,
                            clipStartMs = canvasArtwork?.clipStartMs,
                            clipEndMs = canvasArtwork?.clipEndMs,
                            onReadyChanged = { standaloneCanvasReady = it },
                            onFailed = { standaloneCanvasFailed = true },
                            modifier = Modifier.fillMaxSize(),
                          )
                        }
                      }
                    }

                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .background(
                            Brush.verticalGradient(
                              colorStops =
                                arrayOf(
                                  0.00f to Color.Black.copy(alpha = 0.56f),
                                  0.16f to Color.Black.copy(alpha = 0.20f),
                                  0.46f to Color.Black.copy(alpha = 0.28f),
                                  0.68f to Color.Black.copy(alpha = 0.66f),
                                  1.00f to Color.Black.copy(alpha = 0.88f),
                                ),
                            ),
                          ),
                    )
                  }
                }
              }
            }
            PlayerBackgroundStyle.LIVE_MESH,
            PlayerBackgroundStyle.LIQUID_GLASS -> {
              val isMeshAnimating = isPlaying && motionBudget.animateInPlayer
              val staticZero = remember { mutableFloatStateOf(0f) }
              val anchorRotationState: androidx.compose.runtime.State<Float>
              val fastRotationState: androidx.compose.runtime.State<Float>
              val slowRotationState: androidx.compose.runtime.State<Float>
              if (isMeshAnimating) {
                val infiniteTransition = rememberInfiniteTransition(label = "liveMeshRotation")
                anchorRotationState =
                  infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = -360f,
                    animationSpec =
                      infiniteRepeatable(
                        animation = tween(80000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                      ),
                    label = "anchorRotation",
                  )
                fastRotationState =
                  infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec =
                      infiniteRepeatable(
                        animation = tween(40000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                      ),
                    label = "fastRotation",
                  )
                slowRotationState =
                  infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec =
                      infiniteRepeatable(
                        animation = tween(60000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                      ),
                    label = "slowRotation",
                  )
              } else {
                anchorRotationState = staticZero
                fastRotationState = staticZero
                slowRotationState = staticZero
              }

              val primaryGlowColor = MaterialTheme.colorScheme.primary
              val tertiaryGlowColor = MaterialTheme.colorScheme.tertiary
              val fastWashBrush =
                remember(primaryGlowColor) {
                  Brush.radialGradient(
                    colors = listOf(primaryGlowColor.copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(220f, 180f),
                    radius = 780f,
                  )
                }
              val slowWashBrush =
                remember(tertiaryGlowColor) {
                  Brush.radialGradient(
                    colors = listOf(tertiaryGlowColor.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(820f, 1200f),
                    radius = 860f,
                  )
                }
              val meshScrimBrush = remember {
                Brush.verticalGradient(
                  colorStops =
                    arrayOf(
                      0.00f to Color.Black.copy(alpha = 0.56f),
                      0.16f to Color.Black.copy(alpha = 0.24f),
                      0.52f to Color.Black.copy(alpha = 0.34f),
                      1.00f to Color.Black.copy(alpha = 0.68f),
                    ),
                )
              }

              AnimatedContent(
                targetState = backgroundThumbnailUrl,
                transitionSpec = {
                  fadeIn(tween(echo.music.iad1tya.ui.theme.CadenceMotion.ColorCrossfadeMs))
                    .togetherWith(fadeOut(tween(echo.music.iad1tya.ui.theme.CadenceMotion.ColorCrossfadeMs)))
                },
                label = "liveMeshBackground",
              ) { thumbnailUrl ->
                if (thumbnailUrl != null) {
                  Box(
                    modifier =
                      Modifier.fillMaxSize()
                        .graphicsLayer {
                          alpha = backgroundAlphaProvider()
                          scaleX = 1.7f
                          scaleY = 1.7f
                        },
                  ) {
                    val colorFilter = remember {
                      val m = ColorMatrix()
                      m.setToSaturation(1.8f)
                      ColorFilter.colorMatrix(m)
                    }
                    val meshArtModel =
                      remember(thumbnailUrl) {
                        echo.music.iad1tya.utils.ArtworkCacheKey.request(
                          context = context,
                          rawUrl = thumbnailUrl,
                          sizePx = 32,
                          tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.BLUR,
                        )
                      }

                    AsyncImage(
                      model = meshArtModel,
                      contentDescription = null,
                      contentScale = ContentScale.Crop,
                      colorFilter = colorFilter,
                      modifier =
                        Modifier.fillMaxSize().graphicsLayer {
                          rotationZ = anchorRotationState.value
                        },
                    )

                    // Replace 2 extra full-screen RenderEffect blur passes with lightweight rotating GPU washes
                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .graphicsLayer {
                            rotationZ = fastRotationState.value
                            alpha = 0.34f
                          }
                          .background(fastWashBrush),
                    )
                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .graphicsLayer {
                            rotationZ = slowRotationState.value
                            alpha = 0.28f
                          }
                          .background(slowWashBrush),
                    )

                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .background(meshScrimBrush),
                    )
                  }
                }
              }
            }
            PlayerBackgroundStyle.DEFAULT -> {}
          }

          // Spotify-style full-bleed looping Canvas with side-by-side swipe preview.
          if (playerBackground != PlayerBackgroundStyle.APPLE_MUSIC && isCanvasEligible && showCanvas) {
            val fullBleedCanvasAlpha by
              animateFloatAsState(
                targetValue = if (showInlineLyrics || !isCanvasActive) 0f else 1f,
                animationSpec = tween(echo.music.iad1tya.ui.theme.CadenceMotion.ContentCrossfadeMs),
                label = "fullBleedCanvasAlpha",
              )
            val _poolTick = canvasPoolVersion
            val currMediaId = mediaMetadata?.id
            val prevMediaId = prevQueueMediaItem?.mediaId
            val nextMediaId = nextQueueMediaItem?.mediaId
            val pooledCurr = currMediaId?.let { canvasPlayerPool.getPlayer(it) }
            val pooledPrev = prevMediaId?.let { canvasPlayerPool.getPlayer(it) }
            val pooledNext = nextMediaId?.let { canvasPlayerPool.getPlayer(it) }
            val screenWidthPx =
              with(LocalDensity.current) {
                LocalConfiguration.current.screenWidthDp.dp.toPx().coerceAtLeast(1f)
              }

            Box(
              modifier =
                Modifier.fillMaxSize()
                  .graphicsLayer { alpha = backgroundAlphaProvider() * fullBleedCanvasAlpha },
            ) {
                // Adjacent NEXT Canvas (slides in from the right edge as finger drags left)
                if (nextQueueMediaItem != null) {
                  Box(
                    modifier =
                      Modifier.fillMaxSize()
                        .graphicsLayer {
                          val dx = canvasDragOffsetX.value
                          translationX = screenWidthPx + dx
                          alpha = if (dx < -1f) 1f else 0f
                        },
                  ) {
                    val nextThumb = nextQueueMediaItem.mediaMetadata.artworkUri?.toString()
                    if (nextThumb != null) {
                      val nextThumbModel =
                        remember(nextThumb) {
                          echo.music.iad1tya.utils.ArtworkCacheKey.request(
                            context = context,
                            rawUrl = nextThumb,
                            sizePx = 640,
                            tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.HERO,
                          )
                        }
                      AsyncImage(
                        model = nextThumbModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                      )
                    }
                    if (pooledNext != null && canPoolCanvas) {
                      CanvasPooledTextureView(
                        exoPlayer = pooledNext,
                        isReady = canvasPlayerPool.isReady(nextMediaId),
                        modifier = Modifier.fillMaxSize(),
                      )
                    }
                  }
                }

                // Adjacent PREVIOUS Canvas (slides in from the left edge as finger drags right)
                if (prevQueueMediaItem != null) {
                  Box(
                    modifier =
                      Modifier.fillMaxSize()
                        .graphicsLayer {
                          val dx = canvasDragOffsetX.value
                          translationX = -screenWidthPx + dx
                          alpha = if (dx > 1f) 1f else 0f
                        },
                  ) {
                    val prevThumb = prevQueueMediaItem.mediaMetadata.artworkUri?.toString()
                    if (prevThumb != null) {
                      val prevThumbModel =
                        remember(prevThumb) {
                          echo.music.iad1tya.utils.ArtworkCacheKey.request(
                            context = context,
                            rawUrl = prevThumb,
                            sizePx = 640,
                            tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.HERO,
                          )
                        }
                      AsyncImage(
                        model = prevThumbModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                      )
                    }
                    if (pooledPrev != null && canPoolCanvas) {
                      CanvasPooledTextureView(
                        exoPlayer = pooledPrev,
                        isReady = canvasPlayerPool.isReady(prevMediaId),
                        modifier = Modifier.fillMaxSize(),
                      )
                    }
                  }
                }

                // Current active Canvas sliding live with finger drag
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .graphicsLayer {
                        translationX = canvasDragOffsetX.value
                      },
                ) {
                  if (pooledCurr != null && canPoolCanvas) {
                    CanvasPooledTextureView(
                      exoPlayer = pooledCurr,
                      isReady = canvasPlayerPool.isReady(currMediaId),
                      modifier = Modifier.fillMaxSize(),
                    )
                  } else if (isPlayerSheetSettled && !state.isDragging) {
                    CanvasArtworkPlayer(
                      primaryUrl = canvasArtwork?.animated,
                      fallbackUrl = canvasArtwork?.videoUrl,
                      isPlaying = isPlaying,
                      clipStartMs = canvasArtwork?.clipStartMs,
                      clipEndMs = canvasArtwork?.clipEndMs,
                      onReadyChanged = { standaloneCanvasReady = it },
                      onFailed = { standaloneCanvasFailed = true },
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                }

                // Subtle top + bottom scrim so header, pills, title, and controls stay crisp.
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .background(
                        Brush.verticalGradient(
                          colorStops =
                            arrayOf(
                              0.00f to Color.Black.copy(alpha = 0.56f),
                              0.16f to Color.Black.copy(alpha = 0.16f),
                              0.48f to Color.Black.copy(alpha = 0.26f),
                              0.72f to Color.Black.copy(alpha = 0.70f),
                              1.00f to Color.Black.copy(alpha = 0.90f),
                            ),
                        ),
                      ),
                )
              }
            }
        }
      }
    },
    onDismiss = {
      // Collapse safely to dock instead of destroying queue & persisted files on accidental fling.
      // Explicit "Clear queue" inside Queue remains the sole destructive queue-clear action.
      state.collapseSoft()
    },
    collapsedContent = {
      MiniPlayer(
        positionState = positionState,
        durationState = durationState,
        isInlineWithNav = isInlineWithNav,
        onClick = { state.expandSoft() },
      )
    },
  ) {
    val snackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
    val controlsContent: @Composable ColumnScope.(MediaMetadata) -> Unit = { mediaMetadata ->
    // Balanced Spotify-like side rail for all controls below cover art (cover art stays untouched!).
    val controlsHorizontalPadding = 20.dp
      val coroutineScope = rememberCoroutineScope()
      val dislikedSongs by
        rememberPreference(key = DislikedSongsKey, defaultValue = emptySet<String>())
      val isDisliked =
        remember(dislikedSongs, mediaMetadata.id) {
          dislikedSongs.any { it.substringBefore("||") == mediaMetadata.id }
        }
      val onToggleDislike: () -> Unit = {
        val id = mediaMetadata.id
        val title = mediaMetadata.title
        val artist = mediaMetadata.artists.firstOrNull()?.name.orEmpty()
        val thumb = mediaMetadata.thumbnailUrl.orEmpty()
        val entry = "$id||$title||$artist||$thumb"

        coroutineScope.launch(Dispatchers.IO) {
          val current = context.dataStore.data.first()[DislikedSongsKey] ?: emptySet()
          val isCurrentlyDisliked = current.any { it.substringBefore("||") == id }
          if (isCurrentlyDisliked) {
            val toRemove = current.filter { it.substringBefore("||") == id }.toSet()
            context.dataStore.edit { prefs ->
              val existing = prefs[DislikedSongsKey] ?: emptySet()
              prefs[DislikedSongsKey] = existing - toRemove
            }
            val existingSong = database.song(id).firstOrNull()
            if (existingSong != null) {
              database.query {
                update(existingSong.song.copy(hideFromQuickPicks = false))
              }
            }
            withContext(Dispatchers.Main) {
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = "Removed from disliked songs",
                snackbarHostState = snackbarHostState,
                scope = coroutineScope,
                context = context,
              )
            }
          } else {
            context.dataStore.edit { prefs ->
              val existing = prefs[DislikedSongsKey] ?: emptySet()
              prefs[DislikedSongsKey] = existing + entry
            }
            val existingSong = database.song(id).firstOrNull()
            if (existingSong != null) {
              database.query {
                update(existingSong.song.copy(hideFromQuickPicks = true))
              }
            }
            withContext(Dispatchers.Main) {
              // Keep search history and Likes completely separate from recommendation feedback.
              val canSkip = playerConnection.player.hasNextMediaItem()
              if (canSkip) {
                playerConnection.seekToNext()
              }
              val msg =
                if (canSkip) "Hidden from recommendations. Skipped to next."
                else "Hidden from recommendations."
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = msg,
                snackbarHostState = snackbarHostState,
                scope = coroutineScope,
                context = context,
                isLong = true,
                actionLabel = context.getString(R.string.undo),
                priority = true,
                onAction = {
                  coroutineScope.launch(Dispatchers.IO) {
                    context.dataStore.edit { prefs ->
                      val existing = prefs[DislikedSongsKey] ?: emptySet()
                      prefs[DislikedSongsKey] = existing.filterNot { it == entry || it.startsWith("$id||") }.toSet()
                    }
                    existingSong?.let { s ->
                      database.query { update(s.song.copy(hideFromQuickPicks = false)) }
                    }
                  }
                },
              )
            }
          }
        }
      }

      val playPauseRoundness by
        animateDpAsState(
          targetValue = if (isPlaying) 24.dp else 36.dp,
          animationSpec = tween(durationMillis = 90, easing = LinearEasing),
          label = "playPauseRoundness",
        )

      if (!showInlineLyrics) {
        if (isEpisode) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.align(Alignment.Start)
                .padding(horizontal = controlsHorizontalPadding)
                .padding(bottom = 10.dp),
          ) {
            val isVideoActive =
              podcastVideoState.mode == echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO
            Surface(
              color = Color.White.copy(alpha = 0.14f),
              shape = RoundedCornerShape(999.dp),
              modifier =
                Modifier.height(34.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .clickable {
                    if (isLocalMedia) {
                      echo.music.iad1tya.ui.component.showCadenceFeedback(
                        message = "Video unavailable for local tracks",
                        snackbarHostState = snackbarHostState,
                        scope = coroutineScope,
                        context = context,
                      )
                    } else {
                      podcastVideoState.toggleMode()
                    }
                  },
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 14.dp),
              ) {
                Icon(
                  painter =
                    painterResource(
                      if (isVideoActive) R.drawable.radio else R.drawable.ic_smart_display,
                    ),
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = if (isVideoActive) "Switch to audio" else "Switch to video",
                  color = Color.White,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }

            if (podcastVideoState.chapters.isNotEmpty()) {
              Surface(
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
                modifier =
                  Modifier.height(34.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { podcastVideoState.showChaptersSheet = true },
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.queue_music),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = "Chapters",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
            }
          }
        } else {
          val isSongVideoActive =
            podcastVideoState.mode == echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
              Modifier.align(Alignment.Start)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = controlsHorizontalPadding)
                .padding(top = 4.dp, bottom = 10.dp),
          ) {
            // Unified Spotify-style "Switch to video / Switch to audio" pill (sleeker compact size)
            if (!isExternalRadioOrMix) {
            Surface(
              color = Color.White.copy(alpha = 0.14f),
              shape = RoundedCornerShape(999.dp),
              modifier =
                Modifier.height(30.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .clickable {
                    if (isLocalMedia) {
                      echo.music.iad1tya.ui.component.showCadenceFeedback(
                        message = "Video unavailable for local tracks",
                        snackbarHostState = snackbarHostState,
                        scope = coroutineScope,
                        context = context,
                      )
                    } else {
                      podcastVideoState.toggleMode()
                    }
                  },
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 10.dp),
              ) {
                Icon(
                  painter =
                    painterResource(
                      if (isSongVideoActive) R.drawable.music_note else R.drawable.ic_smart_display,
                    ),
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = if (isSongVideoActive) "Switch to audio" else "Switch to video",
                  color = Color.White,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
            }

            if (musicFlowEnabled && !isExternalRadioOrMix) {
              Surface(
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
                modifier =
                  Modifier.height(30.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                      navController.navigate("music_flow") { launchSingleTop = true }
                      state.collapseSoft()
                    },
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                  modifier = Modifier.padding(horizontal = 10.dp),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.swipe_vertical),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = "For You",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
            }

            val currentSourceOverride =
              remember(mediaMetadata?.id, sourceOverrideVersion) {
                mediaMetadata?.id?.let {
                  echo.music.iad1tya.data.sources.TrackSourceOverrideStore.get(it)
                }
              }
            val currentMediaId = mediaMetadata?.id
            val isYouTubeBackedTrack =
              currentMediaId != null &&
                !currentMediaId.startsWith("addon_") &&
                !currentMediaId.startsWith("navidrome_") &&
                !currentMediaId.startsWith("jellyfin_")
            val isPlayingFromAddon = currentMediaId != null && activeAddonMediaId == currentMediaId
            val isForcedOriginal =
              currentSourceOverride?.mode ==
                echo.music.iad1tya.data.sources.TrackSourceOverrideMode.FORCE_YOUTUBE
            val showOriginalPill =
              !isLocalMedia &&
                !isEpisode &&
                !isExternalRadioOrMix &&
                isYouTubeBackedTrack &&
                (isPlayingFromAddon || currentSourceOverride != null)

            if (showOriginalPill && currentMediaId != null) {
              Surface(
                color =
                  if (isForcedOriginal) Color.White.copy(alpha = 0.24f)
                  else Color.White.copy(alpha = 0.14f),
                border =
                  if (isForcedOriginal) BorderStroke(0.75.dp, Color.White.copy(alpha = 0.42f))
                  else null,
                shape = RoundedCornerShape(999.dp),
                modifier =
                  Modifier.height(30.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .combinedClickable(
                      onClick = {
                        if (isForcedOriginal) {
                          showOriginalVersionPicker = true
                        } else {
                          playerConnection.service.switchTrackSourceAndReload(
                            currentMediaId,
                            echo.music.iad1tya.data.sources.TrackSourceOverride(
                              mediaId = currentMediaId,
                              mode =
                                echo.music.iad1tya.data.sources.TrackSourceOverrideMode
                                  .FORCE_YOUTUBE,
                              pinnedLabel = "YouTube Music",
                            ),
                          )
                          echo.music.iad1tya.ui.component.showCadenceFeedback(
                            message = "Switched to Original",
                            snackbarHostState = snackbarHostState,
                            scope = coroutineScope,
                            context = context,
                          )
                        }
                      },
                      onLongClick = { showOriginalVersionPicker = true },
                    ),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                  modifier = Modifier.padding(horizontal = 10.dp),
                ) {
                  Icon(
                    painter =
                      painterResource(
                        if (isForcedOriginal) R.drawable.check
                        else R.drawable.ic_youtube_music_mono,
                      ),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = "Original",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
            }
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = controlsHorizontalPadding),
      ) {
        AnimatedContent(
          targetState = showInlineLyrics || isCanvasActive,
          transitionSpec = { echo.music.iad1tya.ui.theme.CadenceMotion.songArtworkTransform() },
          label = "ThumbnailAnimation",
        ) { showCompactThumb ->
          if (showCompactThumb) {
            Row {
              if (hidePlayerThumbnail) {
                Box(
                  modifier =
                    Modifier.size(56.dp)
                      .clip(RoundedCornerShape(ThumbnailCornerRadius))
                      .background(MaterialTheme.colorScheme.surfaceVariant),
                  contentAlignment = Alignment.Center,
                ) {
                  val brandMarkContext = LocalContext.current
                  Icon(
                    painter = painterResource(echo.music.iad1tya.utils.IconUtils.getActiveLogoMarkRes(brandMarkContext)),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = textButtonColor.copy(alpha = 0.7f),
                  )
                }
              } else {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(56.dp).clip(RoundedCornerShape(ThumbnailCornerRadius)).clickable(
                      enabled = (isFullScreen && enableLyricsThumbnailPlayPause) || showInlineLyrics,
                    ) {
                      if (showInlineLyrics && !isFullScreen) {
                        showInlineLyrics = false
                      } else {
                        playerConnection.togglePlayPause()
                      }
                    },
                ) {
                  val inlineThumbPx = with(LocalDensity.current) { 56.dp.roundToPx().coerceAtLeast(112) }
                  val inlineThumbModel =
                    remember(mediaMetadata.thumbnailUrl, inlineThumbPx) {
                      echo.music.iad1tya.utils.ArtworkCacheKey.request(
                        context = context,
                        rawUrl = mediaMetadata.thumbnailUrl,
                        sizePx = inlineThumbPx,
                        tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
                      )
                    }
                  AsyncImage(
                    model = inlineThumbModel,
                    contentDescription = null,
                    contentScale = if (cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                  )

                  if (isFullScreen && enableLyricsThumbnailPlayPause) {
                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .background(Color.Black.copy(alpha = if (isPlaying) 0f else 0.4f)),
                    )

                    androidx.compose.animation.AnimatedVisibility(
                      visible = !isPlaying,
                      enter = fadeIn(),
                      exit = fadeOut(),
                    ) {
                      Icon(
                        painter =
                          painterResource(
                            if (playbackState == Player.STATE_ENDED) R.drawable.replay
                            else R.drawable.play,
                          ),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                      )
                    }
                  }
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
            }
          } else {
            Spacer(modifier = Modifier.width(0.dp))
          }
        }
        val playerSwipeSensitivity by
          rememberPreference(echo.music.iad1tya.constants.SwipeSensitivityKey, defaultValue = 0.73f)
        Column(
          modifier =
            Modifier.weight(1f)
              .graphicsLayer {
                if (isCanvasActive) {
                  val dx = canvasDragOffsetX.value
                  translationX = dx * 0.85f
                  alpha = (1f - kotlin.math.abs(dx) / 900f).coerceIn(0.35f, 1f)
                }
              }
              .horizontalTrackSwipe(
                surface = SwipeGesturePolicy.Surface.LYRICS,
                enabled = isFullScreen && swipeLyrics && !isListenTogetherGuest,
                sensitivity = playerSwipeSensitivity,
                canNextProvider = { isLanRemote || playerConnection.player.nextMediaItemIndex != -1 },
                canPreviousProvider = { isLanRemote || playerConnection.player.previousMediaItemIndex != -1 },
                onSkipDecision = { decision, _ ->
                  if (decision == SwipeGesturePolicy.Decision.NEXT) {
                    playerConnection.seekToNext()
                  } else if (decision == SwipeGesturePolicy.Decision.PREVIOUS) {
                    playerConnection.skipToPreviousItem()
                  }
                },
              ),
        ) {
          AnimatedContent(
            targetState = mediaMetadata.title,
            transitionSpec = { echo.music.iad1tya.ui.theme.CadenceMotion.songTextTransform() },
            label = "playerSongTitle",
          ) { title ->
            val titleInteractionSource = remember { MutableInteractionSource() }
            val isTitlePressed by titleInteractionSource.collectIsPressedAsState()
            val reducedMotion = echo.music.iad1tya.ui.theme.LocalReducedMotion.current
            val titlePressScale by
              animateFloatAsState(
                targetValue = if (isTitlePressed && !reducedMotion) 0.97f else 1f,
                animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.pressScaleSpring,
                label = "titlePressScale",
              )
            Text(
              text = title,
              style =
                if (isNothing) {
                  NothingTextStyles.trackTitle.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                  )
                } else {
                  MaterialTheme.typography.titleLarge
                },
              fontWeight = FontWeight.Bold,
              maxLines = if (isEpisode) 2 else 1,
              overflow = TextOverflow.Ellipsis,
              color = if (isNothing) nothingTokens.textPrimary else TextBackgroundColor,
              modifier =
                Modifier.graphicsLayer {
                  scaleX = titlePressScale
                  scaleY = titlePressScale
                }
                  .then(
                  if (isEpisode) {
                    Modifier
                  } else {
                    Modifier.basicMarquee(
                      iterations = Int.MAX_VALUE,
                      initialDelayMillis = 1200,
                      velocity = 30.dp,
                    )
                  },
                )
                  .combinedClickable(
                    enabled = true,
                    indication = null,
                    interactionSource = titleInteractionSource,
                    onClick = {
                      if (!isExternalRadioOrMix) {
                        mediaMetadata.album?.let { album ->
                          navController.navigate("album/${album.id}")
                          state.collapseSoft()
                        }
                      }
                    },
                    onLongClick = {
                      val clip =
                        ClipData.newPlainText(context.getString(R.string.copied_title), title)
                      clipboardManager.setPrimaryClip(clip)
                      echo.music.iad1tya.ui.component.showCadenceFeedback(
                        message = context.getString(R.string.copied_title),
                        snackbarHostState = snackbarHostState,
                        scope = coroutineScope,
                        context = context,
                      )
                    },
                  ),
            )
          }

          Spacer(Modifier.height(4.dp))

          if (isCasting && castDeviceName != null) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(vertical = 2.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.cast_connected),
                contentDescription = null,
                tint = TextBackgroundColor.copy(alpha = 0.7f),
                modifier = Modifier.size(14.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = "Casting to $castDeviceName",
                style =
                  if (isNothing) NothingTextStyles.monoBadge
                  else MaterialTheme.typography.labelMedium,
                color =
                  if (isNothing) nothingTokens.textSecondary
                  else TextBackgroundColor.copy(alpha = 0.7f),
              )
            }
            Spacer(Modifier.height(2.dp))
          }

          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (mediaMetadata.explicit) MIcon.Explicit(tint = TextBackgroundColor)

            if (mediaMetadata.artists.any { it.name.isNotBlank() }) {
              val artistTextColor =
                if (isNothing) nothingTokens.textSecondary else TextBackgroundColor
              val displayArtists =
                if (isEpisode && !podcastVideoState.showNameOverride.isNullOrBlank()) {
                  listOf(
                    echo.music.iad1tya.models.MediaMetadata.Artist(
                      id = podcastVideoState.showChannelId ?: mediaMetadata.artists.firstOrNull()?.id,
                      name = podcastVideoState.showNameOverride.orEmpty(),
                    ),
                  )
                } else {
                  mediaMetadata.artists
                }
              val annotatedString = buildAnnotatedString {
                displayArtists.forEachIndexed { index, artist ->
                  val payload = "${artist.id.orEmpty()}|${artist.name}"
                  pushStringAnnotation(tag = "artist", annotation = payload)
                  withStyle(
                    SpanStyle(
                      color = artistTextColor,
                      fontSize = if (isNothing) 15.sp else 16.sp,
                      fontFamily = if (isNothing) NothingFonts.Sans else null,
                    ),
                  ) {
                    append(artist.name)
                  }
                  pop()
                  if (index != displayArtists.lastIndex) append(", ")
                }
              }

              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(end = 12.dp),
              ) {
                var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
                var clickOffset by remember { mutableStateOf<Offset?>(null) }
                val artistInteractionSource = remember { MutableInteractionSource() }
                val isArtistPressed by artistInteractionSource.collectIsPressedAsState()
                val reducedMotion = echo.music.iad1tya.ui.theme.LocalReducedMotion.current
                val artistPressScale by
                  animateFloatAsState(
                    targetValue = if (isArtistPressed && !reducedMotion) 0.97f else 1f,
                    animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.pressScaleSpring,
                    label = "artistPressScale",
                  )
                Text(
                  text = annotatedString,
                  style =
                    if (isNothing) NothingTextStyles.body.copy(color = artistTextColor)
                    else MaterialTheme.typography.titleMedium.copy(color = artistTextColor),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  onTextLayout = { layoutResult = it },
                  modifier =
                    Modifier.graphicsLayer {
                      scaleX = artistPressScale
                      scaleY = artistPressScale
                    }
                      .pointerInput(Unit) {
                        awaitPointerEventScope {
                          while (true) {
                            val event = awaitPointerEvent()
                            val tapPosition = event.changes.firstOrNull()?.position
                            if (tapPosition != null) {
                              clickOffset = tapPosition
                            }
                          }
                        }
                      }
                      .combinedClickable(
                        enabled = !isExternalRadioOrMix,
                        indication = null,
                        interactionSource = artistInteractionSource,
                        onClick = {
                          if (isExternalRadioOrMix) return@combinedClickable
                          val tapPosition = clickOffset
                          val layout = layoutResult
                          if (tapPosition != null && layout != null) {
                            val offset = layout.getOffsetForPosition(tapPosition)
                            annotatedString
                              .getStringAnnotations(offset, offset)
                              .firstOrNull()
                                ?.let { ann ->
                                val parts = ann.item.split("|", limit = 2)
                                val artistId = parts.getOrNull(0).orEmpty().trim()
                                val artistName = parts.getOrNull(1).orEmpty().trim()
                                if (artistId.isNotBlank()) {
                                  if (isEpisode) {
                                    echo.music.iad1tya.podcast.PodcastNavigation.openVerifiedCreatorForEpisode(
                                      navController = navController,
                                      scope = coroutineScope,
                                      videoId = mediaMetadata.id,
                                      knownChannelId = podcastVideoState.showChannelId,
                                      fallbackShowId = artistId,
                                      onBeforeNavigate = { state.collapseSoft() },
                                      onFailure = {
                                        echo.music.iad1tya.ui.component.showCadenceFeedback(
                                          message = "Couldn't verify channel right now",
                                          snackbarHostState = snackbarHostState,
                                          scope = coroutineScope,
                                          context = context,
                                        )
                                      },
                                    )
                                  } else {
                                    navController.navigate("artist/$artistId")
                                    state.collapseSoft()
                                  }
                                } else if (artistName.isNotBlank()) {
                                  // Fallback for Spotify / cached tracks missing a YouTube artist ID:
                                  // resolve the verified artist page by name in the background.
                                  coroutineScope.launch {
                                    val resolvedId =
                                      withContext(Dispatchers.IO) {
                                        runCatching {
                                          com.music.innertube.YouTube.search(
                                              artistName,
                                              com.music.innertube.YouTube.SearchFilter.FILTER_ARTIST,
                                            )
                                            .getOrNull()
                                            ?.items
                                            ?.filterIsInstance<com.music.innertube.models.ArtistItem>()
                                            ?.firstOrNull()
                                            ?.id
                                        }.getOrNull()
                                      }
                                    if (!resolvedId.isNullOrBlank()) {
                                      navController.navigate("artist/$resolvedId")
                                      state.collapseSoft()
                                    } else {
                                      echo.music.iad1tya.ui.component.showCadenceFeedback(
                                        message = "Couldn't open $artistName",
                                        snackbarHostState = snackbarHostState,
                                        scope = coroutineScope,
                                        context = context,
                                      )
                                    }
                                  }
                                }
                              }
                          }
                        },
                        onLongClick = {
                          val clip =
                            ClipData.newPlainText(
                              context.getString(R.string.copied_artist),
                              annotatedString,
                            )
                          clipboardManager.setPrimaryClip(clip)
                          echo.music.iad1tya.ui.component.showCadenceFeedback(
                            message = context.getString(R.string.copied_artist),
                            snackbarHostState = snackbarHostState,
                            scope = coroutineScope,
                            context = context,
                          )
                        },
                      ),
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.width(12.dp))

        if (useNewPlayerDesign) {
          val shareShape =
            if (isNothing) {
              CircleShape
            } else {
              RoundedCornerShape(
                topStart = 50.dp,
                bottomStart = 50.dp,
                topEnd = 3.dp,
                bottomEnd = 3.dp,
              )
            }

          val favShape =
            if (isNothing) {
              CircleShape
            } else {
              RoundedCornerShape(
                topStart = 3.dp,
                bottomStart = 3.dp,
                topEnd = 50.dp,
                bottomEnd = 50.dp,
              )
            }

          val middleShape = if (isNothing) CircleShape else RoundedCornerShape(3.dp)
          val actionButtonBg = if (isNothing) nothingTokens.surface1 else textButtonColor
          val actionButtonFg = if (isNothing) nothingTokens.textPrimary else iconButtonColor
          val actionBorderModifier =
            if (isNothing) Modifier.border(1.dp, nothingTokens.border, CircleShape) else Modifier

          Row(
            horizontalArrangement = Arrangement.spacedBy(if (isNothing) 8.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            AnimatedContent(targetState = showInlineLyrics, label = "DownloadButton") { showLyrics
              ->
              if (showLyrics) {
                FilledIconButton(
                  onClick = { isFullScreen = !isFullScreen },
                  shape = shareShape,
                  colors =
                    IconButtonDefaults.filledIconButtonColors(
                      containerColor = actionButtonBg,
                      contentColor = actionButtonFg,
                    ),
                  modifier = Modifier.minimumInteractiveComponentSize().size(42.dp).then(actionBorderModifier),
                ) {
                  Icon(
                    painter =
                      painterResource(
                        if (isFullScreen) R.drawable.fullscreen_exit else R.drawable.fullscreen,
                      ),
                    contentDescription =
                      stringResource(
                        if (isFullScreen) R.string.exit_fullscreen else R.string.enter_fullscreen,
                      ),
                    modifier = Modifier.size(24.dp),
                  )
                }
              } else {
                FilledIconButton(
                  onClick = {
                    mediaMetadata?.let { meta ->
                      when (download?.state) {
                        Download.STATE_COMPLETED,
                        Download.STATE_QUEUED,
                        Download.STATE_DOWNLOADING -> {
                          downloadCoordinator.removeTrackDownloads(listOf(meta.id))
                        }
                        else -> {
                          downloadCoordinator.enqueueMediaMetadata(listOf(meta))
                        }
                      }
                    }
                  },
                  shape = shareShape,
                  colors =
                    IconButtonDefaults.filledIconButtonColors(
                      containerColor = actionButtonBg,
                      contentColor = actionButtonFg,
                    ),
                  modifier = Modifier.minimumInteractiveComponentSize().size(42.dp).then(actionBorderModifier),
                ) {
                  when (download?.state) {
                    Download.STATE_COMPLETED -> {
                      Icon(
                        painter = painterResource(R.drawable.offline),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                      )
                    }
                    Download.STATE_QUEUED,
                    Download.STATE_DOWNLOADING -> {
                      CircularWavyProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                    else -> {
                      Icon(
                        painter = painterResource(R.drawable.download),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                      )
                    }
                  }
                }
              }
            }

            AnimatedContent(targetState = showInlineLyrics, label = "LikeButton") { showLyrics ->
              if (showLyrics) {
                val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
                FilledIconButton(
                  onClick = {
                    menuState.show {
                      echo.music.iad1tya.ui.menu.LyricsMenu(
                        lyricsProvider = { currentLyrics },
                        songProvider = { currentSong?.song },
                        mediaMetadataProvider = { mediaMetadata },
                        onDismiss = menuState::dismiss,
                        onShowOffsetDialog = {
                          bottomSheetPageState.show {
                            ShowOffsetDialog(songProvider = { currentSong?.song })
                          }
                        },
                      )
                    }
                  },
                  shape = favShape,
                  colors =
                    IconButtonDefaults.filledIconButtonColors(
                      containerColor = actionButtonBg,
                      contentColor = actionButtonFg,
                    ),
                  modifier = Modifier.minimumInteractiveComponentSize().size(42.dp).then(actionBorderModifier),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.more_horiz),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                  )
                }
              } else {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(if (isNothing) 8.dp else 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  FilledIconButton(
                    onClick = onToggleDislike,
                    shape = middleShape,
                    colors =
                      IconButtonDefaults.filledIconButtonColors(
                        containerColor =
                          if (isDisliked)
                            if (isNothing) nothingTokens.surface2
                            else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                          else actionButtonBg,
                        contentColor =
                          if (isDisliked)
                            if (isNothing) NothingRed else MaterialTheme.colorScheme.error
                          else actionButtonFg,
                      ),
                    modifier =
                      Modifier.minimumInteractiveComponentSize().size(42.dp)
                        .then(
                          if (isNothing) {
                            Modifier.border(
                              1.dp,
                              if (isDisliked) NothingRed else nothingTokens.border,
                              CircleShape,
                            )
                          } else {
                            Modifier
                          },
                        ),
                  ) {
                    Icon(
                      painter =
                        painterResource(
                          if (isDisliked) R.drawable.thumb_down_filled else R.drawable.thumb_down,
                        ),
                      contentDescription = "Dislike",
                      tint =
                        if (isDisliked)
                          if (isNothing) NothingRed else MaterialTheme.colorScheme.error
                        else actionButtonFg,
                      modifier = Modifier.size(22.dp),
                    )
                  }

                  val newDesignMediaId = mediaMetadata?.id.orEmpty()
                  val newDesignEpSaved =
                    echo.music.iad1tya.ui.menu.rememberIsEpisodeSavedInYourEpisodes(
                      episodeId = newDesignMediaId,
                      isEpisode = isEpisode,
                    )
                  val newDesignRadioFavs by echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.favorites.collectAsStateWithLifecycle()
                  val newDesignSaved =
                    if (isEpisode) newDesignEpSaved
                    else if (isLiveRadio) newDesignRadioFavs.any { it.mediaId == newDesignMediaId }
                    else currentSong?.song?.liked == true
                  FilledIconButton(
                    onClick = playerConnection::toggleLike,
                    shape = favShape,
                    colors =
                      IconButtonDefaults.filledIconButtonColors(
                        containerColor = actionButtonBg,
                        contentColor = actionButtonFg,
                      ),
                    modifier =
                      Modifier.minimumInteractiveComponentSize().size(42.dp)
                        .then(
                          if (isNothing) {
                            Modifier.border(
                              1.dp,
                              if (newDesignSaved) NothingRed
                              else nothingTokens.border,
                              CircleShape,
                            )
                          } else {
                            Modifier
                          },
                        ),
                  ) {
                    HeartBurstIcon(
                      isLiked = newDesignSaved,
                      iconSize = 24.dp,
                      unlikedColor = actionButtonFg,
                    )
                  }
                }
              }
            }
          }
        } else {
          val legacyBg =
            if (isNothing) nothingTokens.surface1 else textButtonColor.copy(alpha = 0.2f)
          val legacyFg = if (isNothing) nothingTokens.textPrimary else textButtonColor
          val legacyShape = if (isNothing) CircleShape else RoundedCornerShape(24.dp)
          val legacyBorder =
            if (isNothing) Modifier.border(1.dp, nothingTokens.border, CircleShape) else Modifier

          if (showInlineLyrics) {
            val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(
                modifier =
                  Modifier.size(40.dp)
                    .clip(legacyShape)
                    .background(legacyBg)
                    .then(legacyBorder)
                    .clickable { isFullScreen = !isFullScreen },
              ) {
                Icon(
                  painter =
                    painterResource(
                      if (isFullScreen) R.drawable.fullscreen_exit else R.drawable.fullscreen,
                    ),
                  contentDescription =
                    stringResource(
                      if (isFullScreen) R.string.exit_fullscreen else R.string.enter_fullscreen,
                    ),
                  tint = legacyFg,
                  modifier = Modifier.align(Alignment.Center).size(24.dp),
                )
              }
              Box(
                modifier =
                  Modifier.size(40.dp)
                    .clip(legacyShape)
                    .background(legacyBg)
                    .then(legacyBorder)
                    .clickable {
                      menuState.show {
                        echo.music.iad1tya.ui.menu.LyricsMenu(
                          lyricsProvider = { currentLyrics },
                          songProvider = { currentSong?.song },
                          mediaMetadataProvider = { mediaMetadata },
                          onDismiss = menuState::dismiss,
                          onShowOffsetDialog = {
                            bottomSheetPageState.show {
                              ShowOffsetDialog(songProvider = { currentSong?.song })
                            }
                          },
                        )
                      }
                    },
              ) {
                Icon(
                  painter = painterResource(R.drawable.more_horiz),
                  contentDescription = null,
                  tint = legacyFg,
                  modifier = Modifier.align(Alignment.Center).size(24.dp),
                )
              }
            }
          } else if (isLiveRadio) {
            val activeRadioId = mediaMetadata.id
            val isSavedStation =
              remember(favoriteRadioEntries, activeRadioId) {
                favoriteRadioEntries.any { it.mediaId == activeRadioId }
              }
            val addHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(44.dp)
                  .clip(CircleShape)
                  .clickable {
                    addHaptic.performHapticFeedback(
                      androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                    )
                    val savedNow =
                      echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.toggleFavoriteById(
                        activeRadioId,
                      )
                    if (savedNow != null) {
                      echo.music.iad1tya.ui.component.showCadenceFeedback(
                        message = if (savedNow) "Saved station" else "Removed station",
                        snackbarHostState = snackbarHostState,
                        scope = coroutineScope,
                        context = context,
                      )
                    }
                  },
            ) {
              if (isSavedStation) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(26.dp)
                      .clip(CircleShape)
                      .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.check),
                    contentDescription = "Saved station",
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp),
                  )
                }
              } else {
                Icon(
                  painter = painterResource(R.drawable.ic_player_add_circle),
                  contentDescription = "Save station",
                  tint = Color.White,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
          } else {
            // Locked A1 Spotify-exact Save button:
            // - Unsaved 1-tap = instant Like/Save (+ "Change" snackbar)
            // - Checked 1-tap / long-press = open SaveToCollectionSheet
            val isEpisodeSaved =
              echo.music.iad1tya.ui.menu.rememberIsEpisodeSavedInYourEpisodes(
                episodeId = mediaMetadata?.id.orEmpty(),
                isEpisode = isEpisode,
              )
            val saved = if (isEpisode) isEpisodeSaved else isCurrentSongLiked(currentSong)
            val addHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(44.dp)
                  .clip(CircleShape)
                  .combinedClickable(
                    onClick = {
                      addHaptic.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                      )
                      if (!saved) {
                        playerConnection.toggleLike()
                        echo.music.iad1tya.ui.component.showCadenceFeedback(
                          message = if (isEpisode) "Saved to Your Episodes" else "Added to Liked Songs",
                          context = context,
                          actionLabel = "Change",
                          onAction = { showChoosePlaylistDialog = true },
                        )
                      } else {
                        showChoosePlaylistDialog = true
                      }
                    },
                    onLongClick = {
                      addHaptic.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress,
                      )
                      showChoosePlaylistDialog = true
                    },
                  ),
            ) {
              if (saved) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(26.dp)
                      .clip(CircleShape)
                      .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.check),
                    contentDescription = if (isEpisode) "Saved in Your Episodes" else "Saved in playlists",
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp),
                  )
                }
              } else {
                Icon(
                  painter = painterResource(R.drawable.ic_player_add_circle),
                  contentDescription = if (isEpisode) "Save to Your Episodes" else "Save to playlist",
                  tint = Color.White,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(if (useNewPlayerDesign || isNothing) 20.dp else 14.dp))

      PlayerMixNextLineLeaf(
        status = mixStatus,
        currentId = mediaMetadata?.id,
        positionProvider = { sliderPosition ?: effectivePosition },
        contentColor = TextBackgroundColor,
        modifier = Modifier.padding(horizontal = controlsHorizontalPadding),
      )

      if (isLiveRadio) {
        val radioEntry =
          remember(mediaMetadata?.id) {
            mediaMetadata?.id?.let {
              echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.getEntry(it)
            }
          }
        val radioQuality =
          remember(radioEntry, currentAudioFormat) {
            val codec =
              radioEntry?.codec?.takeIf { it.isNotBlank() }?.uppercase()
                ?: currentAudioFormat?.sampleMimeType?.substringAfter("audio/")?.uppercase()
                ?: ""
            val kbps =
              radioEntry?.bitrateKbps?.takeIf { it > 0 }
                ?: currentAudioFormat?.bitrate?.takeIf { it > 0 }?.div(1000)
                ?: 0
            buildList {
              if (codec.isNotBlank() && codec != "OCTET-STREAM") add(codec)
              if (kbps > 0) add("$kbps kbps")
            }.joinToString(" • ")
          }
        Spacer(Modifier.height(6.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = controlsHorizontalPadding + 2.dp),
        ) {
          Box(
            modifier =
              Modifier.size(7.dp)
                .clip(CircleShape)
                .background(Color(0xFFFF4D4F)),
          )
          Text(
            text = "LIVE",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = TextBackgroundColor,
            maxLines = 1,
          )
          if (radioQuality.isNotBlank()) {
            Surface(
              color = Color.White.copy(alpha = 0.12f),
              shape = RoundedCornerShape(999.dp),
            ) {
              Text(
                text = radioQuality,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }
          if (!liveStreamTitle.isNullOrBlank()) {
            Text(
              text = "♪ $liveStreamTitle",
              color = TextBackgroundColor.copy(alpha = 0.82f),
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f).basicMarquee(),
            )
          }
        }
        Spacer(Modifier.height(8.dp))
      } else if (isNothing) {
        PlayerNothingSeekbarLeaf(
          positionProvider = { sliderPosition ?: effectivePosition },
          durationProvider = durationProvider,
          enabled = !isListenTogetherGuest,
          onValueChange = { if (!isListenTogetherGuest) sliderPosition = it.toLong() },
          onValueChangeFinished = {
            if (!isListenTogetherGuest) {
              sliderPosition?.let {
                if (isCasting) {
                  castHandler?.seekTo(it)
                  lastManualSeekTime = System.currentTimeMillis()
                } else if (isLanRemote) {
                  lanSync.seekRemote(it)
                  lastManualSeekTime = System.currentTimeMillis()
                } else {
                  playerConnection.seekTo(it)
                }
                position = it
              }
              sliderPosition = null
            }
          },
          modifier = Modifier.fillMaxWidth().padding(horizontal = controlsHorizontalPadding),
        )
      } else {
        when (sliderStyle) {
          SliderStyle.DEFAULT -> {
            val scrubHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            PlayerStandardSeekbarLeaf(
              positionProvider = { sliderPosition ?: effectivePosition },
              durationProvider = durationProvider,
              enabled = !isListenTogetherGuest,
              scrubHaptic = scrubHaptic,
              onScrub = { if (!isListenTogetherGuest) sliderPosition = it },
              onSeekCommit = {
                if (!isListenTogetherGuest) {
                  sliderPosition?.let {
                    if (isCasting) {
                      castHandler?.seekTo(it)
                      lastManualSeekTime = System.currentTimeMillis()
                    } else if (isLanRemote) {
                      lanSync.seekRemote(it)
                      lastManualSeekTime = System.currentTimeMillis()
                    } else {
                      playerConnection.seekTo(it)
                    }
                    position = it
                  }
                  sliderPosition = null
                }
              },
              colors =
                PlayerSliderColors.getSliderColors(
                  activeColor =
                    if (useNewPlayerDesign) textButtonColor else textButtonColor.copy(alpha = 0.7f),
                  playerBackground = playerBackground,
                  useDarkTheme = useDarkTheme,
                ),
              modifier = Modifier.padding(horizontal = controlsHorizontalPadding),
            )
          }
          SliderStyle.WAVY,
          SliderStyle.SLIM -> {
            val trackInteractionSource = remember { MutableInteractionSource() }
            val isTrackDragged by trackInteractionSource.collectIsDraggedAsState()
            val isTrackPressed by trackInteractionSource.collectIsPressedAsState()
            val isTrackActive = (isTrackDragged || isTrackPressed)

            val trackHeight by
              animateDpAsState(
                targetValue = if (isTrackActive) 4.dp else 3.dp,
                animationSpec =
                  spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                  ),
                label = "trackHeight",
              )
            val thumbSize by
              animateDpAsState(
                targetValue = if (isTrackActive) 15.dp else 12.dp,
                animationSpec =
                  spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                  ),
                label = "thumbSize",
              )

            val scrubHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            var hitScrubEdge by remember { mutableStateOf(false) }

            PlayerCustomTrackSeekbarLeaf(
              positionProvider = { sliderPosition ?: effectivePosition },
              durationProvider = durationProvider,
              enabled = !isListenTogetherGuest,
              interactionSource = trackInteractionSource,
              scrubHaptic = scrubHaptic,
              trackHeight = trackHeight,
              thumbSize = thumbSize,
              isEpisode = isEpisode,
              chapters = podcastVideoState.chapters,
              colors =
                PlayerSliderColors.getSliderColors(
                  activeColor = Color.White,
                  playerBackground = playerBackground,
                  useDarkTheme = useDarkTheme,
                ),
              onScrub = { if (!isListenTogetherGuest) sliderPosition = it },
              onSeekCommit = {
                if (!isListenTogetherGuest) {
                  sliderPosition?.let {
                    if (isCasting) {
                      castHandler?.seekTo(it)
                      lastManualSeekTime = System.currentTimeMillis()
                    } else if (isLanRemote) {
                      lanSync.seekRemote(it)
                      lastManualSeekTime = System.currentTimeMillis()
                    } else {
                      playerConnection.seekTo(it)
                    }
                    position = it
                  }
                  sliderPosition = null
                }
              },
              modifier = Modifier.padding(horizontal = controlsHorizontalPadding),
            )
          }
        }
      }
      Spacer(Modifier.height(4.dp))
      if (isLiveRadio) {
        // LIVE badge already displayed above — skip elapsed/duration row for live broadcasts
      } else if (isEpisode && podcastVideoState.chapters.isNotEmpty()) {
        PlayerChapterTimestampRowLeaf(
          positionProvider = { sliderPosition ?: effectivePosition },
          durationProvider = durationProvider,
          chapters = podcastVideoState.chapters,
          isNothing = isNothing,
          timerStyle =
            (if (isNothing) NothingTextStyles.monoTimer else MaterialTheme.typography.labelMedium)
              .copy(fontFeatureSettings = "tnum"),
          textColor = if (isNothing) nothingTokens.textPrimary else TextBackgroundColor,
          chapterColor = TextBackgroundColor.copy(alpha = 0.86f),
          onChapterClick = { podcastVideoState.showChaptersSheet = true },
          modifier = Modifier.fillMaxWidth().padding(horizontal = controlsHorizontalPadding + 2.dp),
        )
      } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = controlsHorizontalPadding + 2.dp),
      ) {
        PlayerElapsedTextLeaf(
          positionProvider = { sliderPosition ?: effectivePosition },
          style =
            (if (isNothing) NothingTextStyles.monoTimer else MaterialTheme.typography.labelMedium)
              .copy(fontFeatureSettings = "tnum"),
          color = if (isNothing) nothingTokens.textPrimary else TextBackgroundColor,
          modifier = Modifier.weight(1f),
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
          val formatText =
            remember(currentAudioFormat, currentFormatEntity) {
              val localAudioFormat = currentAudioFormat
              val localFormatEntity = currentFormatEntity

              val sampleMime = localAudioFormat?.sampleMimeType?.lowercase().orEmpty()
              val entityMime = localFormatEntity?.mimeType?.lowercase().orEmpty()
              val entityCodecs = localFormatEntity?.codecs?.lowercase().orEmpty()

              val codecStr =
                when {
                  sampleMime.contains("alac") -> "ALAC"
                  sampleMime.contains("flac") -> "FLAC"
                  sampleMime.contains("opus") -> "OPUS"
                  sampleMime.contains("mp4a") || sampleMime.contains("aac") -> "AAC"
                  sampleMime.contains("mpeg") || sampleMime.contains("mp3") -> "MP3"
                  sampleMime.contains("vorbis") -> "VORBIS"
                  // Fallbacks if ExoPlayer track format not ready yet:
                  entityCodecs.contains("alac") || entityMime.contains("alac") -> "ALAC"
                  entityCodecs.contains("flac") || entityMime.contains("flac") -> "FLAC"
                  entityCodecs.contains("opus") ||
                    entityMime.contains("opus") ||
                    entityMime.contains("webm") -> "OPUS"
                  entityCodecs.contains("mp4a") ||
                    entityCodecs.contains("aac") ||
                    entityMime.contains("mp4") -> "AAC"
                  entityCodecs.contains("mp3") || entityMime.contains("mpeg") -> "MP3"
                  entityCodecs.isNotBlank() && entityCodecs != "unknown" -> entityCodecs.uppercase()
                  sampleMime.isNotBlank() -> sampleMime.substringAfter("audio/").uppercase()
                  entityMime.isNotBlank() -> entityMime.substringAfter("audio/").uppercase()
                  else -> ""
                }

              val rawBitrate =
                when {
                  localAudioFormat != null && localAudioFormat.bitrate > 0 ->
                    localAudioFormat.bitrate
                  localAudioFormat != null && localAudioFormat.averageBitrate > 0 ->
                    localAudioFormat.averageBitrate
                  // The saved format of a lossless song can be one of a past YouTube play: a song
                  // preloaded from the addon starts without saving its own. FLAC never runs at
                  // a YouTube bitrate, so that figure is not shown.
                  (codecStr == "FLAC" || codecStr == "ALAC") &&
                    !(entityCodecs.contains("flac") || entityCodecs.contains("alac")) -> 0
                  localFormatEntity != null && localFormatEntity.bitrate > 0 -> {
                    // Guard against stale poisoned bitrate (e.g. 1411200 saved for an opus/aac
                    // stream)
                    if (
                      (codecStr == "OPUS" || codecStr == "AAC") &&
                        localFormatEntity.bitrate > 400000
                    ) {
                      if (codecStr == "OPUS") 160000 else 256000
                    } else {
                      localFormatEntity.bitrate
                    }
                  }
                  else -> 0
                }

              val bitrateStr =
                when {
                  rawBitrate > 0 -> "${rawBitrate / 1000} kbps"
                  // Lossless without a known bitrate: its sample rate says more.
                  (codecStr == "FLAC" || codecStr == "ALAC") &&
                    (localAudioFormat?.sampleRate ?: 0) > 0 ->
                    "%.1f kHz"
                      .format(java.util.Locale.ROOT, (localAudioFormat?.sampleRate ?: 0) / 1000f)
                      .replace(".0 kHz", " kHz")
                  else -> ""
                }
              listOf(codecStr, bitrateStr).filter { it.isNotEmpty() }.joinToString(" • ")
            }

          val isBuffering = playbackState == androidx.media3.common.Player.STATE_BUFFERING

          // Beat-synced automix countdown: read inside derivedStateOf so ticks only recompose on beat boundaries.
          val mixBeatMs = automixDebug?.outBpm?.takeIf { it > 0f }?.let { 60_000f / it } ?: 500f
          val mixCountdownActive by
            remember(isCrossfading, automixDebug?.triggerTimeMs, mixBeatMs) {
              derivedStateOf {
                val trigger = automixDebug?.triggerTimeMs ?: return@derivedStateOf false
                val beatsLeft = kotlin.math.ceil((trigger - (sliderPosition ?: effectivePosition)) / mixBeatMs).toInt()
                !isCrossfading && beatsLeft in 1..16
              }
            }

          var showLanBadgeInCodec by remember { mutableStateOf(false) }
          val hasCodecText = showCodecOnPlayer && formatText.isNotEmpty()
          LaunchedEffect(isLanRemote, lanActivePeer?.id, hasCodecText) {
            if (!isLanRemote || lanActivePeer == null) {
              showLanBadgeInCodec = false
              return@LaunchedEffect
            }
            if (!hasCodecText) {
              showLanBadgeInCodec = true
              return@LaunchedEffect
            }
            while (isActive) {
              showLanBadgeInCodec = false
              delay(3000)
              showLanBadgeInCodec = true
              delay(3000)
            }
          }

          val isEpisodeVideoMode =
            isEpisode && podcastVideoState.mode == echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO
          val displayBadgeText =
            if (isEpisodeVideoMode) podcastVideoState.qualitySummary else formatText
          val isLosslessUpgraded =
            !isEpisodeVideoMode && mediaMetadata?.id != null && flacUpgradedMediaId == mediaMetadata?.id
          // Keep audio quality/lossless badge permanently in the center of the timestamp row
          // (right where "Loading" appears) with no 5-second auto-hide.
          val shouldShowCodecBox =
            isEpisodeVideoMode ||
              showCodecOnPlayer && (formatText.isNotEmpty() || isBuffering || isLosslessUpgraded) ||
              (isCrossfading && !mixOn && mixStatus == null) ||
              (isLanRemote && lanActivePeer != null)

          if (dacDeviceState is DacDeviceState.Connected) {
            val connectedDac = dacDeviceState as DacDeviceState.Connected
            val caps = connectedDac.capabilities
            val bestRate = caps.supportedSampleRates.maxOrNull() ?: 96000
            val bestBits = caps.supportedFormats.maxOfOrNull { it.bitDepth } ?: 24
            BitPerfectBadge(
              sampleRate = bestRate,
              bitDepth = bestBits,
              uacVersion = caps.uacVersion,
            )
          }

          // The Mix's one mark: on, coming up (seconds and the next song) or blending.
          PlayerMixStatusLeaf(
            mixOn = mixOn,
            status = mixStatus,
            currentId = mediaMetadata?.id,
            positionProvider = { sliderPosition ?: effectivePosition },
            contentColor = TextBackgroundColor,
          )

          if (sleepTimerEnabled || shouldShowCodecBox) {
            val badgeShape = if (isNothing) CircleShape else RoundedCornerShape(4.dp)
            Box(
              modifier =
                Modifier.clip(badgeShape)
                  .background(
                    if (isNothing) nothingTokens.surface1
                    else TextBackgroundColor.copy(alpha = 0.08f),
                  )
                  .border(
                    width = if (isNothing) 1.dp else 0.5.dp,
                    color =
                      if (isNothing) {
                        if (isCrossfading || mixCountdownActive) NothingRed.copy(alpha = 0.7f)
                        else nothingTokens.border
                      } else {
                        TextBackgroundColor.copy(alpha = 0.12f)
                      },
                    shape = badgeShape,
                  )
                  .clickable(enabled = sleepTimerEnabled || isEpisodeVideoMode) {
                    if (sleepTimerEnabled) showSleepTimerDialog = true
                    else if (isEpisodeVideoMode) podcastVideoState.showQualityPickerSheet = true
                  }
                  .padding(
                    horizontal = if (isNothing) 10.dp else 6.dp,
                    vertical = if (isNothing) 3.dp else 2.dp,
                  ),
            ) {
              val codecBoxState =
                when {
                  sleepTimerEnabled -> 0
                  isCrossfading && !mixOn && mixStatus == null -> 1
                  isLanRemote && lanActivePeer != null && showLanBadgeInCodec -> 5
                  isBuffering -> 2
                  isLosslessUpgraded -> 4
                  else -> 3
                }
              AnimatedContent(
                targetState = codecBoxState,
                transitionSpec = {
                  fadeIn(animationSpec = tween(echo.music.iad1tya.ui.theme.CadenceMotion.ContentCrossfadeMs)) togetherWith
                    fadeOut(animationSpec = tween(echo.music.iad1tya.ui.theme.CadenceMotion.TabScaleMs))
                },
                label = "QualityTimerSwitcher",
              ) { state ->
                val codecTextStyle =
                  if (isNothing) NothingTextStyles.monoBadge
                  else
                    MaterialTheme.typography.labelSmall.copy(
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 1.sp,
                    )
                val codecTint =
                  when {
                    state == 4 -> echo.music.iad1tya.ui.theme.CadenceTokens.positive
                    isNothing -> nothingTokens.textPrimary
                    else -> TextBackgroundColor.copy(alpha = 0.8f)
                  }
                when (state) {
                  4 -> {
                    Text(
                      text = "LOSSLESS",
                      style = codecTextStyle,
                      color = codecTint,
                      maxLines = 1,
                    )
                  }
                  0 -> {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Icon(
                        painter = painterResource(R.drawable.sleep_timer),
                        contentDescription = null,
                        tint = if (isNothing) NothingRed else codecTint,
                        modifier = Modifier.size(12.dp),
                      )
                      SleepTimerCountdownText(
                        playerConnection = playerConnection,
                        isActive = sleepTimerEnabled && motionBudget.isLifecycleStarted && motionBudget.isPlayerSheetOpen,
                        style = codecTextStyle.copy(fontFeatureSettings = "tnum"),
                        color = codecTint,
                      )
                    }
                  }
                  1 -> {
                    val alphaState =
                      if (motionBudget.animateInPlayer) {
                        val infiniteTransition =
                          androidx.compose.animation.core.rememberInfiniteTransition(
                            label = "ShiningCrossfade",
                          )
                        infiniteTransition.animateFloat(
                          initialValue = 0.3f,
                          targetValue = 1f,
                          animationSpec =
                            infiniteRepeatable(
                              animation = tween(800, easing = LinearEasing),
                              repeatMode = RepeatMode.Reverse,
                            ),
                          label = "CrossfadeAlpha",
                        )
                      } else {
                        remember { mutableFloatStateOf(1f) }
                      }
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                      modifier = Modifier.graphicsLayer { alpha = alphaState.value },
                    ) {
                      Icon(
                        painter =
                          painterResource(
                            if (isAutomixing) R.drawable.graphic_eq else R.drawable.sync,
                          ),
                        contentDescription = if (isAutomixing) "Automixing" else "Crossfading",
                        tint = if (isNothing) NothingRed else TextBackgroundColor,
                        modifier = Modifier.size(12.dp),
                      )
                      Text(
                        text =
                          stringResource(
                              if (isAutomixing) R.string.automixing else R.string.crossfading,
                            )
                            .let { if (isNothing) it.uppercase() else it },
                        style = codecTextStyle,
                        color = codecTint,
                        maxLines = 1,
                      )
                    }
                  }
                  2 -> {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(10.dp),
                        color = codecTint,
                        strokeWidth = 1.5.dp,
                      )
                      Text(
                        text =
                          stringResource(R.string.loading).let {
                            if (isNothing) it.uppercase() else it
                          },
                        style = codecTextStyle,
                        color = codecTint,
                        maxLines = 1,
                      )
                    }
                  }
                  3 -> {
                    Text(
                      text = displayBadgeText,
                      style = codecTextStyle,
                      color = codecTint,
                      maxLines = 1,
                    )
                  }
                  5 -> {
                    Text(
                      text = "PLAYING ON ${lanActivePeer?.name?.uppercase() ?: "DEVICE"}",
                      style = codecTextStyle,
                      color = codecTint,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }
        }

        Text(
          text = if (duration != C.TIME_UNSET) makeTimeString(duration) else "",
          style =
            (if (isNothing) NothingTextStyles.monoTimer else MaterialTheme.typography.labelMedium)
              .copy(fontFeatureSettings = "tnum"),
          color = if (isNothing) nothingTokens.textSecondary else TextBackgroundColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.End,
          modifier = Modifier.weight(1f),
        )
      }
      }

      automixDebugOverlay()

      Spacer(Modifier.height(if (useNewPlayerDesign) 20.dp else 8.dp))

      AnimatedVisibility(
        visible = !isFullScreen,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit =
          shrinkVertically(shrinkTowards = Alignment.Top) +
            slideOutVertically(targetOffsetY = { it }) +
            fadeOut(),
      ) {
        Column {
          if (isEpisode) {
            // Single Spotify-style podcast / long-video transport row:
            // 1× speed | ↺15 rewind | White Circle Play/Pause | ↻30 forward | Sleep Timer
            val seekEnabled =
              !isListenTogetherGuest &&
                (if (isCasting) castDuration > 0
                else if (isLanRemote) lanRemoteDuration > 0
                else playerConnection.player.isCurrentMediaItemSeekable)
            val podcastSeekBy: (Long) -> Unit = { offsetMs ->
              playerConnection.seekTo(
                echo.music.iad1tya.playback.seekButtonTarget(
                  if (isCasting) castPosition
                  else if (isLanRemote) lanRemotePosition
                  else playerConnection.displayPosition,
                  if (isCasting) castDuration
                  else if (isLanRemote) lanRemoteDuration else playerConnection.displayDuration,
                  offsetMs,
                ),
              )
            }
            val speedLabel =
              echo.music.iad1tya.ui.player.podcast.formatCompactPlaybackSpeed(
                podcastVideoState.playbackSpeed,
              )

            Row(
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
              // Playback speed pill (opens Spotify-style Speed sheet)
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isListenTogetherGuest) {
                      podcastVideoState.showSpeedSheet = true
                    },
              ) {
                Text(
                  text = speedLabel,
                  color =
                    if (kotlin.math.abs(podcastVideoState.playbackSpeed - 1f) > 0.05f)
                      echo.music.iad1tya.ui.theme.CadenceTokens.positive
                    else Color.White,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                )
              }

              // Rewind 15s (crisp native vector icon — no duplicate text below)
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = seekEnabled) { podcastSeekBy(-15_000L) },
              ) {
                Icon(
                  painter = painterResource(R.drawable.ic_replay_15),
                  contentDescription = "Back 15 seconds",
                  tint = Color.White,
                  modifier = Modifier.size(34.dp),
                )
              }

              // White circular Play / Pause
              Surface(
                shape = CircleShape,
                color = Color.White,
                modifier =
                  Modifier.size(66.dp)
                    .clip(CircleShape)
                    .clickable {
                      if (isListenTogetherGuest) {
                        playerConnection.toggleMute()
                      } else if (isCasting) {
                        if (castIsPlaying) castHandler?.pause() else castHandler?.play()
                      } else if (!isLanRemote && playbackState == STATE_ENDED) {
                        playerConnection.player.seekTo(0, 0)
                        playerConnection.player.playWhenReady = true
                      } else {
                        playerConnection.togglePlayPause()
                      }
                    },
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    painter =
                      painterResource(
                        if (effectiveIsPlaying) R.drawable.pause_applemusic
                        else R.drawable.play_applemusic,
                      ),
                    contentDescription = if (effectiveIsPlaying) "Pause" else "Play",
                    tint = Color.Black,
                    modifier = Modifier.size(30.dp),
                  )
                }
              }

              // Forward 15s (crisp native vector icon — no duplicate text below)
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = seekEnabled) { podcastSeekBy(15_000L) },
              ) {
                Icon(
                  painter = painterResource(R.drawable.ic_forward_15),
                  contentDescription = "Forward 15 seconds",
                  tint = Color.White,
                  modifier = Modifier.size(34.dp),
                )
              }

              // Sleep Timer
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(48.dp)
                    .clip(CircleShape)
                    .clickable { showSleepTimerDialog = true },
              ) {
                Icon(
                  painter = painterResource(R.drawable.sleep_timer),
                  contentDescription = "Sleep timer",
                  tint =
                    if (sleepTimerEnabled) echo.music.iad1tya.ui.theme.CadenceTokens.positive
                    else Color.White,
                  modifier = Modifier.size(23.dp),
                )
              }
            }

            // Unified Podcast utility row: [Queue] [Share] [Lyrics/Chapters] ... [Output]
            val podcastBtName = remember(context) { getConnectedBluetoothDeviceName(context) }
            val podcastHasBt = !podcastBtName.isNullOrBlank()
            val podcastActiveOutputName =
              when {
                isCasting && !castDeviceName.isNullOrBlank() -> castDeviceName
                podcastHasBt -> podcastBtName
                else -> null
              }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = controlsHorizontalPadding)
                  .padding(top = 6.dp, bottom = 4.dp),
            ) {
              // Left: Queue · Share · Lyrics/Chapters (aligned identically to Song player row)
              val podHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                IconButton(
                  onClick = { queueSheetState.expandSoft() },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.queue_music),
                    contentDescription = "Queue",
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(22.dp),
                  )
                }

                val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
                IconButton(
                  onClick = {
                    val shareTarget =
                      if (isEpisode) {
                        echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
                          id = mediaMetadata.id,
                          title = mediaMetadata.title,
                          subtitle = mediaMetadata.artists.joinToString { it.name },
                          thumbnailUrl = mediaMetadata.thumbnailUrl,
                          positionMs = effectivePosition,
                          quoteSnippet = podcastVideoState.activeCaptionAt(effectivePosition).orEmpty(),
                          durationMs = maxOf(playerConnection.displayDuration, mediaMetadata.duration * 1000L),
                        )
                      } else {
                        echo.music.iad1tya.ui.component.CadenceShareTarget.Song(
                          id = mediaMetadata.id,
                          title = mediaMetadata.title,
                          subtitle = mediaMetadata.artists.joinToString { it.name },
                          thumbnailUrl = mediaMetadata.thumbnailUrl,
                          positionMs = effectivePosition,
                          durationMs = maxOf(playerConnection.displayDuration, mediaMetadata.duration * 1000L),
                        )
                      }
                    if (openShare != null) {
                      openShare(shareTarget)
                    } else {
                      val sendIntent =
                        android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                          type = "text/plain"
                          putExtra(android.content.Intent.EXTRA_TEXT, shareTarget.baseUrl)
                        }
                      context.startActivity(android.content.Intent.createChooser(sendIntent, null))
                    }
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.share),
                    contentDescription = "Share",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                  )
                }

                val hasChaptersOrTranscript =
                  podcastVideoState.chapters.isNotEmpty() || podcastVideoState.transcriptLines.isNotEmpty()
                IconButton(
                  onClick = {
                    podHaptic.performHapticFeedback(
                      androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                    )
                    if (podcastVideoState.chapters.isNotEmpty()) {
                      podcastVideoState.showChaptersSheet = true
                    } else {
                      podcastVideoState.showFullTranscriptSheet = true
                    }
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.lyrics),
                    contentDescription = if (podcastVideoState.chapters.isNotEmpty()) "Chapters" else "Transcript",
                    tint =
                      if (hasChaptersOrTranscript) Color.White.copy(alpha = 0.92f)
                      else Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(20.dp),
                  )
                }
              }

              // Right (flush far right, matching song player row): Output / Bluetooth device pill
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier =
                  Modifier.clip(RoundedCornerShape(999.dp))
                    .clickable { showAudioDeviceBottomSheet = true }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
              ) {
                Icon(
                  painter =
                    painterResource(
                      when {
                        isCasting -> R.drawable.cast_connected
                        podcastHasBt -> R.drawable.headset_applemusic
                        else -> R.drawable.speaker_apple
                      },
                    ),
                  contentDescription = "Audio output",
                  tint =
                    if (podcastActiveOutputName != null)
                      echo.music.iad1tya.ui.theme.CadenceTokens.positive
                    else Color.White.copy(alpha = 0.88f),
                  modifier = Modifier.size(20.dp),
                )
                if (!podcastActiveOutputName.isNullOrBlank()) {
                  Text(
                    text = podcastActiveOutputName,
                    color = echo.music.iad1tya.ui.theme.CadenceTokens.positive,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          } else {
          if (showSeekButtons && !useNewPlayerDesign) {
            SeekButtons(
              enabled =
                !isListenTogetherGuest &&
                  (if (isCasting) castDuration > 0
                  else if (isLanRemote) lanRemoteDuration > 0
                  else playerConnection.player.isCurrentMediaItemSeekable),
              color = TextBackgroundColor,
              onSeek = { offsetMs ->
                val currentPosition =
                  if (isCasting) castPosition
                  else if (isLanRemote) lanRemotePosition
                  else playerConnection.displayPosition
                val currentDuration =
                  if (isCasting) castDuration
                  else if (isLanRemote) lanRemoteDuration else playerConnection.displayDuration
                playerConnection.seekTo(
                  echo.music.iad1tya.playback.seekButtonTarget(
                    currentPosition,
                    currentDuration,
                    offsetMs,
                  ),
                )
              },
            )
          }
          if (useNewPlayerDesign) {
            val seekButtonsEnabled =
              !isListenTogetherGuest &&
                (if (isCasting) castDuration > 0
                else if (isLanRemote) lanRemoteDuration > 0
                else playerConnection.player.isCurrentMediaItemSeekable)
            val seekBy: (Long) -> Unit = { offsetMs ->
              val currentPosition =
                if (isCasting) castPosition
                else if (isLanRemote) lanRemotePosition else playerConnection.displayPosition
              val currentDuration =
                if (isCasting) castDuration
                else if (isLanRemote) lanRemoteDuration else playerConnection.displayDuration
              playerConnection.seekTo(
                echo.music.iad1tya.playback.seekButtonTarget(
                  currentPosition,
                  currentDuration,
                  offsetMs,
                ),
              )
            }

            val backInteractionSource = remember { MutableInteractionSource() }
            val nextInteractionSource = remember { MutableInteractionSource() }
            val playPauseInteractionSource = remember { MutableInteractionSource() }
            val seekBackInteractionSource = remember { MutableInteractionSource() }
            val seekForwardInteractionSource = remember { MutableInteractionSource() }

            val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()
            val isBackPressed by backInteractionSource.collectIsPressedAsState()
            var backLongPressFired by remember { mutableStateOf(false) }
            LaunchedEffect(isBackPressed) {
              if (isBackPressed) {
                backLongPressFired = false
                delay(1000L)
                backLongPressFired = true
                playerConnection.skipToPreviousItem()
              }
            }
            val isNextPressed by nextInteractionSource.collectIsPressedAsState()
            val isSeekBackPressed by seekBackInteractionSource.collectIsPressedAsState()
            val isSeekForwardPressed by seekForwardInteractionSource.collectIsPressedAsState()

            val playPauseScale by
              animateFloatAsState(
                targetValue = if (isPlayPausePressed) 0.9f else 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                label = "playPauseScale",
              )

            val backButtonScale by
              animateFloatAsState(
                targetValue = if (isBackPressed) 0.9f else 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                label = "backButtonScale",
              )

            val nextButtonScale by
              animateFloatAsState(
                targetValue = if (isNextPressed) 0.9f else 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                label = "nextButtonScale",
              )

            val seekBackScale by
              animateFloatAsState(
                targetValue = if (isSeekBackPressed) 0.9f else 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                label = "seekBackScale",
              )

            val seekForwardScale by
              animateFloatAsState(
                targetValue = if (isSeekForwardPressed) 0.9f else 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                label = "seekForwardScale",
              )

            val mainButtonSize =
              when {
                isNothing && showSeekButtons -> 56.dp
                isNothing -> 82.dp
                showSeekButtons -> 58.dp
                else -> 88.dp
              }
            val sideTransportSize =
              when {
                isNothing && showSeekButtons -> 50.dp
                isNothing -> 64.dp
                else -> mainButtonSize
              }
            val mainButtonSquircle =
              if (isNothing) CircleShape
              else RoundedCornerShape(if (showSeekButtons) 18.dp else 26.dp)
            val seekButtonSquircle = if (isNothing) CircleShape else RoundedCornerShape(15.dp)
            val nothingSideBorder =
              if (isNothing) Modifier.border(1.dp, nothingTokens.border, CircleShape) else Modifier

            Row(
              horizontalArrangement =
                if (showSeekButtons) Arrangement.SpaceEvenly else Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = if (showSeekButtons) 8.dp else PlayerHorizontalPadding),
            ) {
              FilledIconButton(
                onClick = {
                  if (backLongPressFired) backLongPressFired = false
                  else playerConnection.seekToPrevious()
                },
                enabled = (canSkipPrevious || isLanRemote) && !isListenTogetherGuest,
                shape = mainButtonSquircle,
                interactionSource = backInteractionSource,
                colors =
                  IconButtonDefaults.filledIconButtonColors(
                    containerColor = sideButtonContainerColor,
                    contentColor = sideButtonContentColor,
                  ),
                modifier =
                  Modifier.size(sideTransportSize).then(nothingSideBorder).graphicsLayer {
                    scaleX = backButtonScale
                    scaleY = backButtonScale
                  },
              ) {
                Icon(
                  painter = painterResource(R.drawable.skip_previous),
                  contentDescription = null,
                  modifier = Modifier.size(if (showSeekButtons) 26.dp else 32.dp),
                )
              }

              if (showSeekButtons) {
                FilledIconButton(
                  onClick = { seekBy(-10_000L) },
                  enabled = seekButtonsEnabled,
                  shape = seekButtonSquircle,
                  interactionSource = seekBackInteractionSource,
                  colors =
                    IconButtonDefaults.filledIconButtonColors(
                      containerColor = sideButtonContainerColor,
                      contentColor = sideButtonContentColor,
                    ),
                  modifier =
                    Modifier.size(48.dp).then(nothingSideBorder).graphicsLayer {
                      scaleX = seekBackScale
                      scaleY = seekBackScale
                    },
                ) {
                  Icon(
                    painter = painterResource(R.drawable.ic_replay_10),
                    contentDescription = stringResource(R.string.seek_back_ten_seconds),
                    modifier = Modifier.size(24.dp),
                  )
                }
              } else {
                Spacer(modifier = Modifier.width(if (isNothing) 20.dp else 16.dp))
              }

              val cookieIndent by
                animateFloatAsState(
                  targetValue = if (effectiveIsPlaying && !isNothing) 0.08f else 0f,
                  animationSpec =
                    tween(
                      durationMillis = if (motionBudget.isReducedMotion) 0 else 300,
                      easing = LinearEasing,
                    ),
                  label = "cookieIndent",
                )

              val useWavyPlayShape = !isNothing && wavyPlayPause && cookieIndent > 0f
              val rotationState =
                if (effectiveIsPlaying && useWavyPlayShape && motionBudget.animateInPlayer) {
                  val infiniteTransition = rememberInfiniteTransition(label = "rotation")
                  infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec =
                      infiniteRepeatable(
                        animation = tween(8000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                      ),
                    label = "rotation",
                  )
                } else {
                  remember { mutableFloatStateOf(0f) }
                }
              val staticWavyShape = remember(cookieIndent) { WavyShape(9, cookieIndent, 0f) }

              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(mainButtonSize)
                    .graphicsLayer {
                      scaleX = playPauseScale
                      scaleY = playPauseScale
                    },
              ) {
                if (useWavyPlayShape) {
                  Box(
                    modifier =
                      Modifier.matchParentSize()
                        .graphicsLayer { rotationZ = rotationState.value }
                        .background(textButtonColor, staticWavyShape),
                  )
                }
                FilledIconButton(
                  onClick = {
                    if (isListenTogetherGuest) {
                      playerConnection.toggleMute()
                      return@FilledIconButton
                    }
                    if (isCasting) {
                      if (castIsPlaying) {
                        castHandler?.pause()
                      } else {
                        castHandler?.play()
                      }
                    } else if (!isLanRemote && playbackState == STATE_ENDED) {
                      playerConnection.player.seekTo(0, 0)
                      playerConnection.player.playWhenReady = true
                    } else {
                      playerConnection.togglePlayPause()
                    }
                  },
                  shape = if (useWavyPlayShape) CircleShape else mainButtonSquircle,
                  interactionSource = playPauseInteractionSource,
                  colors =
                    IconButtonDefaults.filledIconButtonColors(
                      containerColor = if (useWavyPlayShape) Color.Transparent else textButtonColor,
                      contentColor = iconButtonColor,
                    ),
                  modifier =
                    Modifier.size(mainButtonSize)
                      .then(
                        if (isNothing && effectiveIsPlaying) {
                          Modifier.border(2.dp, NothingRed, CircleShape).padding(3.dp)
                        } else {
                          Modifier
                        },
                      ),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                  ) {
                    Icon(
                      painter =
                        painterResource(
                          if (isListenTogetherGuest) {
                            if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                          } else {
                            if (effectiveIsPlaying) R.drawable.pause else R.drawable.play
                          },
                        ),
                      contentDescription =
                        if (isListenTogetherGuest) {
                          if (isMuted) stringResource(R.string.unmute)
                          else stringResource(R.string.mute)
                        } else {
                          if (effectiveIsPlaying) stringResource(R.string.pause)
                          else stringResource(R.string.play)
                        },
                      modifier = Modifier.size(if (showSeekButtons) 30.dp else 36.dp),
                    )
                  }
                }
              }

              if (showSeekButtons) {
                FilledIconButton(
                  onClick = { seekBy(10_000L) },
                  enabled = seekButtonsEnabled,
                  shape = seekButtonSquircle,
                  interactionSource = seekForwardInteractionSource,
                  colors =
                    IconButtonDefaults.filledIconButtonColors(
                      containerColor = sideButtonContainerColor,
                      contentColor = sideButtonContentColor,
                    ),
                  modifier =
                    Modifier.size(48.dp).then(nothingSideBorder).graphicsLayer {
                      scaleX = seekForwardScale
                      scaleY = seekForwardScale
                    },
                ) {
                  Icon(
                    painter = painterResource(R.drawable.ic_forward_10),
                    contentDescription = stringResource(R.string.seek_forward_ten_seconds),
                    modifier = Modifier.size(24.dp),
                  )
                }
              } else {
                Spacer(modifier = Modifier.width(if (isNothing) 20.dp else 16.dp))
              }

              FilledIconButton(
                onClick = playerConnection::seekToNext,
                enabled = (canSkipNext || isLanRemote) && !isListenTogetherGuest,
                shape = mainButtonSquircle,
                interactionSource = nextInteractionSource,
                colors =
                  IconButtonDefaults.filledIconButtonColors(
                    containerColor = sideButtonContainerColor,
                    contentColor = sideButtonContentColor,
                  ),
                modifier =
                  Modifier.size(sideTransportSize).then(nothingSideBorder).graphicsLayer {
                    scaleX = nextButtonScale
                    scaleY = nextButtonScale
                  },
              ) {
                Icon(
                  painter = painterResource(R.drawable.skip_next),
                  contentDescription = null,
                  modifier = Modifier.size(if (showSeekButtons) 26.dp else 32.dp),
                )
              }
            }
          } else {
            if (isNothing) {
              Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = PlayerHorizontalPadding),
              ) {
                NothingCircleTransportButton(
                  onClick = playerConnection::seekToPrevious,
                  enabled = (canSkipPrevious || isLanRemote) && !isListenTogetherGuest,
                  size = 60.dp,
                ) {
                  Icon(
                    painter = painterResource(R.drawable.skip_previous),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                  )
                }
                Spacer(Modifier.width(20.dp))
                NothingCircleTransportButton(
                  onClick = {
                    if (isListenTogetherGuest) {
                      playerConnection.toggleMute()
                    } else if (isCasting) {
                      if (castIsPlaying) castHandler?.pause() else castHandler?.play()
                    } else if (!isLanRemote && playbackState == STATE_ENDED) {
                      playerConnection.player.seekTo(0, 0)
                      playerConnection.player.playWhenReady = true
                    } else {
                      playerConnection.togglePlayPause()
                    }
                  },
                  isPrimary = true,
                  isActiveRing = effectiveIsPlaying,
                  size = 78.dp,
                ) {
                  Icon(
                    painter =
                      painterResource(
                        if (isListenTogetherGuest) {
                          if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                        } else if (!isLanRemote && playbackState == STATE_ENDED) {
                          R.drawable.replay
                        } else if (effectiveIsPlaying) {
                          R.drawable.pause
                        } else {
                          R.drawable.play
                        },
                      ),
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                  )
                }
                Spacer(Modifier.width(20.dp))
                NothingCircleTransportButton(
                  onClick = playerConnection::seekToNext,
                  enabled = (canSkipNext || isLanRemote) && !isListenTogetherGuest,
                  size = 60.dp,
                ) {
                  Icon(
                    painter = painterResource(R.drawable.skip_next),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                  )
                }
              }
            } else {
              val isShuffleOn by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
              val isSmartShuffleOn by playerConnection.smartShuffleEnabled.collectAsStateWithLifecycle()
              val isSmartShuffleLoading by playerConnection.smartShuffleLoading.collectAsStateWithLifecycle()
              val transportHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
              val sparkleAlphaState =
                if (isSmartShuffleLoading && motionBudget.animateInPlayer) {
                  val infinite = androidx.compose.animation.core.rememberInfiniteTransition(label = "smart_shuffle_pulse")
                  infinite.animateFloat(
                    initialValue = 0.35f,
                    targetValue = 1.0f,
                    animationSpec =
                      androidx.compose.animation.core.infiniteRepeatable(
                        animation = androidx.compose.animation.core.tween(600),
                        repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
                      ),
                    label = "smart_shuffle_alpha",
                  )
                } else {
                  remember { mutableFloatStateOf(1.0f) }
                }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
              ) {
                // 3-state Shuffle: Off -> Normal -> Smart Shuffle ✨ (clean no-pill design)
                if (isLiveRadio) {
                  Spacer(Modifier.size(44.dp))
                } else Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(48.dp)
                      .clip(CircleShape)
                      .clickable(enabled = !isListenTogetherGuest) {
                        transportHaptic.performHapticFeedback(
                          androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                        )
                        playerConnection.cycleShuffleMode()
                      },
                ) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier.size(width = 28.dp, height = 24.dp),
                    ) {
                      Icon(
                        painter = painterResource(R.drawable.ic_player_shuffle),
                        contentDescription =
                          when {
                            isSmartShuffleOn -> "Smart Shuffle on"
                            isShuffleOn -> stringResource(R.string.shuffle)
                            else -> "Shuffle off"
                          },
                        tint =
                          if (isShuffleOn) echo.music.iad1tya.ui.theme.CadenceTokens.positive
                          else Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(22.dp),
                      )
                      if (isSmartShuffleOn) {
                        Icon(
                          painter = painterResource(R.drawable.ic_smart_shuffle_sparkle),
                          contentDescription = null,
                          tint = echo.music.iad1tya.ui.theme.CadenceTokens.positive,
                          modifier =
                            Modifier.align(Alignment.TopEnd)
                              .size(9.dp)
                              .offset(x = 2.dp, y = (-2).dp)
                              .graphicsLayer { alpha = sparkleAlphaState.value },
                        )
                      }
                    }
                    when {
                      isSmartShuffleOn -> {
                        Text(
                          text = "Smart",
                          color = echo.music.iad1tya.ui.theme.CadenceTokens.positive,
                          fontSize = 8.5.sp,
                          lineHeight = 9.sp,
                          fontWeight = FontWeight.SemiBold,
                          maxLines = 1,
                          modifier = Modifier.graphicsLayer { alpha = sparkleAlphaState.value },
                        )
                      }
                      isShuffleOn -> {
                        Spacer(Modifier.height(2.dp))
                        Box(
                          modifier =
                            Modifier.size(4.dp)
                              .clip(CircleShape)
                              .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
                        )
                      }
                    }
                  }
                }

                // Previous
                ResizableIconButton(
                  icon = R.drawable.ic_player_skip_prev,
                  enabled = (canSkipPrevious || isLanRemote) && !isListenTogetherGuest,
                  color = Color.White,
                  modifier =
                    Modifier.size(48.dp)
                      .padding(6.dp)
                      .graphicsLayer { alpha = if (isListenTogetherGuest) 0.5f else 1f },
                  onClick = playerConnection::seekToPrevious,
                )

                // White circular Play/Pause
                val playPauseCircleInteractionSource = remember { MutableInteractionSource() }
                val isPlayPauseCirclePressed by playPauseCircleInteractionSource.collectIsPressedAsState()
                val playPauseCircleReducedMotion = echo.music.iad1tya.ui.theme.LocalReducedMotion.current
                val playPauseCircleScale by
                  animateFloatAsState(
                    targetValue = if (isPlayPauseCirclePressed && !playPauseCircleReducedMotion) 0.92f else 1f,
                    animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.pressScaleSpring,
                    label = "playPauseCircleScale",
                  )
                Box(
                  modifier =
                    Modifier.size(68.dp)
                      .graphicsLayer {
                        scaleX = playPauseCircleScale
                        scaleY = playPauseCircleScale
                      }
                      .clip(CircleShape)
                      .background(Color.White)
                      .clickable(
                        interactionSource = playPauseCircleInteractionSource,
                        indication = null,
                      ) {
                        if (isListenTogetherGuest) {
                          playerConnection.toggleMute()
                          return@clickable
                        }
                        if (isCasting) {
                          if (castIsPlaying) {
                            castHandler?.pause()
                          } else {
                            castHandler?.play()
                          }
                        } else if (!isLanRemote && playbackState == STATE_ENDED) {
                          playerConnection.player.seekTo(0, 0)
                          playerConnection.player.playWhenReady = true
                        } else {
                          playerConnection.togglePlayPause()
                        }
                      },
                  contentAlignment = Alignment.Center,
                ) {
                  Image(
                    painter =
                      painterResource(
                        if (isListenTogetherGuest) {
                          if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                        } else if (!isLanRemote && playbackState == STATE_ENDED) {
                          R.drawable.replay
                        } else if (effectiveIsPlaying) {
                          R.drawable.pause_applemusic
                        } else {
                          R.drawable.play_applemusic
                        },
                      ),
                    contentDescription =
                      when {
                        isListenTogetherGuest ->
                          if (isMuted) stringResource(R.string.unmute) else stringResource(R.string.mute)
                        effectiveIsPlaying -> stringResource(R.string.pause)
                        else -> stringResource(R.string.play)
                      },
                    colorFilter = ColorFilter.tint(Color(0xFF0B0B0D)),
                    modifier = Modifier.size(32.dp),
                  )
                }

                // Next
                ResizableIconButton(
                  icon = R.drawable.ic_player_skip_next,
                  enabled = (canSkipNext || isLanRemote) && !isListenTogetherGuest,
                  color = Color.White,
                  modifier =
                    Modifier.size(48.dp)
                      .padding(6.dp)
                      .graphicsLayer { alpha = if (isListenTogetherGuest) 0.5f else 1f },
                  onClick = playerConnection::seekToNext,
                )

                // Repeat / Loop (hidden on live radio broadcasts)
                val isRepeatOnTop = repeatMode != Player.REPEAT_MODE_OFF
                val repeatAccent = MaterialTheme.colorScheme.primary
                if (isLiveRadio) {
                  Spacer(Modifier.size(44.dp))
                } else Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(44.dp)
                      .clip(CircleShape)
                      .clickable(enabled = !isListenTogetherGuest) {
                        transportHaptic.performHapticFeedback(
                          androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                        )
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
                ) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                  ) {
                    Icon(
                      painter =
                        painterResource(
                          when (repeatMode) {
                            Player.REPEAT_MODE_ONE -> R.drawable.ic_player_repeat_one
                            else -> R.drawable.ic_player_repeat
                          },
                        ),
                      contentDescription = "Repeat",
                      tint = if (isRepeatOnTop) repeatAccent else Color.White.copy(alpha = 0.88f),
                      modifier = Modifier.size(22.dp),
                    )
                    if (isRepeatOnTop) {
                      Spacer(Modifier.height(2.dp))
                      Box(
                        modifier =
                          Modifier.size(4.dp)
                            .clip(CircleShape)
                            .background(repeatAccent),
                      )
                    }
                  }
                }
              }
            }
          } // end else (!isEpisode)

            if (!hidePlayerSlider) {
              Spacer(modifier = Modifier.height(8.dp))

              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = controlsHorizontalPadding),
              ) {
                val volumeInteractionSource = remember { MutableInteractionSource() }
                val isVolumeDragged by volumeInteractionSource.collectIsDraggedAsState()
                val isVolumePressed by volumeInteractionSource.collectIsPressedAsState()
                val isVolumeActive = isVolumeDragged || isVolumePressed

                var dragVolume by remember { mutableFloatStateOf(systemVolume) }

                val scope = rememberCoroutineScope()

                LaunchedEffect(systemVolume) { if (!isVolumeActive) dragVolume = systemVolume }

                val animatedSystemVolume by
                  animateFloatAsState(
                    targetValue = systemVolume,
                    animationSpec = tween(150, easing = LinearOutSlowInEasing),
                    label = "animatedSystemVolume",
                  )

                val volume =
                  if (isCasting) castVolume
                  else {
                    if (isVolumeActive) dragVolume else animatedSystemVolume
                  }

                val volumeTrackHeight by
                  animateDpAsState(
                    targetValue = if (isVolumeActive) 16.dp else 10.dp,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 600f),
                    label = "volumeTrackHeight",
                  )

                val volumeIconScale by
                  animateFloatAsState(
                    targetValue = if (isVolumeActive) 1.15f else 1f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 600f),
                    label = "volumeIconScale",
                  )

                Icon(
                  painter = painterResource(R.drawable.volume_mute),
                  contentDescription = null,
                  tint = textButtonColor,
                  modifier =
                    Modifier.size(20.dp)
                      .graphicsLayer(scaleX = volumeIconScale, scaleY = volumeIconScale),
                )

                Spacer(Modifier.width(12.dp))

                if (isNothing) {
                  NothingDottedSeekbar(
                    value = volume,
                    valueRange = 0f..1f,
                    onValueChange = { newVolume ->
                      dragVolume = newVolume
                      if (isCasting) {
                        castHandler?.setVolume(newVolume)
                      } else {
                        scope.launch(Dispatchers.Default) {
                          val newStep = (newVolume * maxSystemVolume).roundToInt()
                          audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newStep, 0)
                        }
                      }
                    },
                    interactionSource = volumeInteractionSource,
                    dotCount = 42,
                    trackHeight = 24.dp,
                    lineStrokeWidth = 2.2.dp,
                    dotRadius = 1.25.dp,
                    restThumbRadius = 4.5.dp,
                    dragThumbRadius = 6.dp,
                    activeColor = nothingTokens.textPrimary,
                    inactiveColor = nothingTokens.textMuted,
                    thumbColor = NothingRed,
                    modifier = Modifier.weight(1f),
                  )
                } else {
                  Slider(
                    value = volume,
                    onValueChange = { newVolume ->
                      dragVolume = newVolume
                      if (isCasting) {
                        castHandler?.setVolume(newVolume)
                      } else {
                        scope.launch(Dispatchers.Default) {
                          val newStep = (newVolume * maxSystemVolume).roundToInt()
                          audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newStep, 0)
                        }
                      }
                    },
                    modifier = Modifier.weight(1f),
                    interactionSource = volumeInteractionSource,
                    thumb = {},
                    track = { sliderState ->
                      PlayerSliderTrack(
                        sliderState = sliderState,
                        colors =
                          SliderDefaults.colors(
                            activeTrackColor = textButtonColor.copy(alpha = 0.7f),
                            inactiveTrackColor = textButtonColor.copy(alpha = 0.15f),
                          ),
                        trackHeight = volumeTrackHeight,
                      )
                    },
                  )
                }

                Spacer(Modifier.width(12.dp))

                Icon(
                  painter = painterResource(R.drawable.volume_up),
                  contentDescription = null,
                  tint = textButtonColor,
                  modifier =
                    Modifier.size(20.dp)
                      .graphicsLayer(scaleX = volumeIconScale, scaleY = volumeIconScale),
                )
              }
            }

            val displayBluetoothName =
              remember(bluetoothDeviceName) {
                if (bluetoothDeviceName != null) bluetoothDeviceName else bluetoothDeviceName
              }

            var lastNonNullName by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(bluetoothDeviceName) {
              if (bluetoothDeviceName != null) lastNonNullName = bluetoothDeviceName
            }

            val hasBtConnection = bluetoothDeviceName != null || bluetoothTelemetry.isConnected

            if (!useNewPlayerDesign && !isLandscape) {
              Spacer(Modifier.height(6.dp))
              val accentGreen = echo.music.iad1tya.ui.theme.CadenceTokens.positive
              val activeOutputName =
                when {
                  isCasting && !castDeviceName.isNullOrBlank() -> castDeviceName
                  hasBtConnection -> bluetoothTelemetry.deviceName ?: bluetoothDeviceName ?: lastNonNullName
                  else -> null
                }
              val isRepeatOn = repeatMode != Player.REPEAT_MODE_OFF
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(horizontal = controlsHorizontalPadding),
              ) {
                // Left: [Queue] [Share] (aligned identically to Podcast player row)
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.size(44.dp)
                        .clip(CircleShape)
                        .clickable { queueSheetState.expandSoft() },
                  ) {
                    Icon(
                      painter = painterResource(id = R.drawable.queue_music),
                      contentDescription = "Queue",
                      modifier = Modifier.size(22.dp),
                      tint = Color.White.copy(alpha = 0.88f),
                    )
                  }

                  val openSongShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.size(44.dp)
                        .clip(CircleShape)
                        .clickable(enabled = mediaMetadata != null) {
                          val meta = mediaMetadata ?: return@clickable
                          val shareTarget =
                            echo.music.iad1tya.ui.component.CadenceShareTarget.Song(
                              id = meta.id,
                              title = meta.title,
                              subtitle = meta.artists.joinToString { it.name },
                              thumbnailUrl = meta.thumbnailUrl,
                              positionMs = effectivePosition,
                              durationMs = maxOf(playerConnection.displayDuration, meta.duration * 1000L),
                            )
                          if (openSongShare != null) {
                            openSongShare(shareTarget)
                          } else {
                            val sendIntent =
                              android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, shareTarget.baseUrl)
                              }
                            context.startActivity(android.content.Intent.createChooser(sendIntent, null))
                          }
                        },
                  ) {
                    Icon(
                      painter = painterResource(id = R.drawable.share),
                      contentDescription = "Share",
                      modifier = Modifier.size(20.dp),
                      tint = Color.White.copy(alpha = 0.88f),
                    )
                  }
                }

                // Quality badge now lives permanently in the top timestamp row (no duplicate here).
                Box(modifier = Modifier.weight(1f))

                // Right: Sleep Timer + Output device pill
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier =
                      Modifier.clip(CircleShape)
                        .clickable(enabled = !isListenTogetherGuest) {
                          showSleepTimerDialog = true
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                  ) {
                    Icon(
                      painter = painterResource(id = R.drawable.sleep_timer),
                      contentDescription = "Sleep timer",
                      modifier = Modifier.size(20.dp),
                      tint = if (sleepTimerEnabled) accentGreen else Color.White.copy(alpha = 0.88f),
                    )
                    if (sleepTimerEnabled) {
                      SleepTimerCountdownText(
                        playerConnection = playerConnection,
                        isActive = sleepTimerEnabled && motionBudget.isLifecycleStarted && motionBudget.isPlayerSheetOpen,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = accentGreen,
                      )
                    }
                  }

                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier =
                      Modifier.clip(RoundedCornerShape(999.dp))
                        .clickable { showAudioDeviceBottomSheet = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                  ) {
                    Icon(
                      painter =
                        painterResource(
                          when {
                            isCasting -> R.drawable.cast_connected
                            hasBtConnection -> R.drawable.headset_applemusic
                            else -> R.drawable.speaker_apple
                          },
                        ),
                      contentDescription = "Audio output",
                      modifier = Modifier.size(20.dp),
                      tint = if (activeOutputName != null) accentGreen else Color.White.copy(alpha = 0.88f),
                    )
                    if (!activeOutputName.isNullOrBlank()) {
                      Text(
                        text = activeOutputName,
                        color = accentGreen,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    val playerWindowLayout = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current
    // Spotify Tablet Parity (Images 1, 5, 6, 8): ONLY short landscape phones (<480dp tall)
    // use the compact side-by-side layout. Tablets (>=600dp) use the exact single-column
    // Audio / Video fullscreen player flow so video, top bar, lyrics, About, SongDNA & Explore all shine!
    val useShortLandscapePlayer = playerWindowLayout.isShortHeight
    when {
      useShortLandscapePlayer -> {

        val density = LocalDensity.current
        val verticalPadding =
          max(WindowInsets.systemBars.getTop(density), WindowInsets.systemBars.getBottom(density))
        val verticalPaddingDp = with(density) { verticalPadding.toDp() }
        val verticalWindowInsets =
          WindowInsets(
            left = 0.dp,
            top = verticalPaddingDp,
            right = 0.dp,
            bottom = verticalPaddingDp,
          )

        Row(
          modifier =
            Modifier.windowInsetsPadding(
                WindowInsets.systemBars
                  .only(WindowInsetsSides.Horizontal)
                  .add(verticalWindowInsets),
              )
              .padding(bottom = 24.dp)
              .fillMaxSize(),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.weight(1f).nestedScroll(state.preUpPostDownNestedScrollConnection),
          ) {
            val currentSliderPosition by rememberUpdatedState(sliderPosition)
            val sliderPositionProvider = remember { { currentSliderPosition } }
            val isExpandedProvider = remember(state) { { state.isExpanded } }
            AnimatedContent(
              targetState = showInlineLyrics,
              label = "Lyrics",
              transitionSpec = { fadeIn() togetherWith fadeOut() },
              modifier = Modifier.fillMaxSize(),
            ) { showLyrics ->
              if (showLyrics) {
                InlineLyricsView(
                  mediaMetadata = mediaMetadata,
                  showLyrics = showLyrics,
                  positionProvider = { effectivePosition },
                )
              } else {
                Thumbnail(
                  sliderPositionProvider = sliderPositionProvider,
                  modifier = Modifier.fillMaxSize().animateContentSize(),
                  isPlayerExpanded = isExpandedProvider,
                  isLandscape = true,
                  isListenTogetherGuest = isListenTogetherGuest,
                )
              }
            }
          }

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.weight(if (showInlineLyrics) 0.65f else 1f, false)
                .animateContentSize()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top)),
          ) {
            Spacer(Modifier.weight(1f))

            if (showLyricsOnPlayer && !showInlineLyrics && !isEpisode) {
              PlayerSyncedLyricsView(
                mediaMetadata = mediaMetadata,
                positionProvider = { effectivePosition },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
              )
            }

            mediaMetadata?.let { controlsContent(it) }

            Spacer(Modifier.weight(1f))
          }
        }
      }
      else -> {
        val bottomPadding by
          animateDpAsState(
            targetValue =
              if (isFullScreen || hideStaticQueueBar) 0.dp
              else queueSheetState.collapsedBound,
            label = "bottomPadding",
          )
        val playerScrollState = rememberScrollState()
        val scrollCoroutineScope = rememberCoroutineScope()
        DisposableEffect(state, playerScrollState) {
          state.isAtScrollTopProvider = { playerScrollState.value == 0 }
          onDispose { state.isAtScrollTopProvider = { true } }
        }
        LaunchedEffect(state.isExpanded) {
          if (!state.isExpanded && playerScrollState.value != 0) {
            playerScrollState.scrollTo(0)
          }
        }
        LaunchedEffect(showInlineLyrics) {
          if (showInlineLyrics && playerScrollState.value != 0) {
            playerScrollState.animateScrollTo(0)
          }
        }
        BoxWithConstraints(
          modifier =
            Modifier.fillMaxSize()
              .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
              .padding(bottom = bottomPadding),
        ) {
          val viewportHeight = maxHeight
          val hasArtistPeek = mediaMetadata != null && !showInlineLyrics
          val navBarBottomPadding =
            WindowInsets.systemBars.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
          val statusBarTopPadding =
            WindowInsets.systemBars.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
          // Pull player controls up slightly so the colored Lyrics card header peeks cleanly above the nav bar
          val lyricsPeekHeight =
            if (hasArtistPeek && !isFullScreen) 68.dp + navBarBottomPadding else 0.dp
          val mainStageHeight = (viewportHeight - lyricsPeekHeight).coerceAtLeast(460.dp)
          // Only reveal Spotify's sticky mini header once the main Play/Pause/Next controls row
          // has scrolled completely past the top bar — zero duplicate Play buttons on screen.
          val stickyHeaderDensity = androidx.compose.ui.platform.LocalDensity.current
          val stickyHeaderTriggerPx =
            with(stickyHeaderDensity) {
              (mainStageHeight - statusBarTopPadding - 118.dp).coerceAtLeast(180.dp).roundToPx()
            }
          val showStickyMiniHeader by remember(stickyHeaderTriggerPx) {
            derivedStateOf { playerScrollState.value >= stickyHeaderTriggerPx }
          }

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.fillMaxSize()
                .nestedScroll(state.preUpPostDownNestedScrollConnection)
                .verticalScroll(playerScrollState),
          ) {
            val isInlineVideo =
              podcastVideoState.mode == echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier =
                if (isInlineVideo) {
                  Modifier.fillMaxWidth().padding(top = statusBarTopPadding + 56.dp)
                } else {
                  Modifier.fillMaxWidth().height(mainStageHeight)
                },
            ) {
              val inlineLyricsEntityForStage by
                playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
              val hasLiveInlineLyric =
                !isEpisode &&
                  !showInlineLyrics &&
                  !showLyricsOnPlayer &&
                  rememberHasActiveSyncedLyric(
                    rawLyrics = inlineLyricsEntityForStage?.lyrics,
                    positionMs = effectivePosition,
                  )
              val coverBottomBreathing =
                animateDpAsState(
                  targetValue = if (hasLiveInlineLyric) 8.dp else 0.dp,
                  animationSpec = tween(220),
                  label = "coverBottomBreathing",
                )

              Box(
                contentAlignment = Alignment.TopCenter,
                modifier =
                  if (isInlineVideo) Modifier.fillMaxWidth()
                  else Modifier.weight(1f).graphicsLayer {
                    translationY = -coverBottomBreathing.value.toPx() * 0.5f
                  },
              ) {
                val currentSliderPosition by rememberUpdatedState(sliderPosition)
                val sliderPositionProvider = remember { { currentSliderPosition } }
                val isExpandedProvider = remember(state) { { state.isExpanded } }
                AnimatedContent(
                  targetState = showInlineLyrics,
                  label = "Lyrics",
                  transitionSpec = { fadeIn() togetherWith fadeOut() },
                  modifier = if (isInlineVideo) Modifier.fillMaxWidth() else Modifier.fillMaxSize(),
                ) { showLyrics ->
                  if (showLyrics) {
                    InlineLyricsView(
                      mediaMetadata = mediaMetadata,
                      showLyrics = showLyrics,
                      positionProvider = { effectivePosition },
                    )
                  } else {
                    if (
                      mediaMetadata != null &&
                        podcastVideoState.mode == echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO
                    ) {
                      // Edge-to-edge 16:9 inline video with zero wasted vertical space
                      // + Spotify-style swipe-left/right for next/previous episode
                      val vidHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                      Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        // Video surface owns its own gestures (scrubbing/controls); no parent track swipe here.
                        modifier = Modifier.fillMaxWidth(),
                      ) {
                        echo.music.iad1tya.ui.player.podcast.InlinePodcastVideoSurface(
                          videoId = mediaMetadata.id,
                          thumbnailUrl = mediaMetadata.thumbnailUrl,
                          isPlaying = isPlaying,
                          playbackSpeed = podcastVideoState.playbackSpeed,
                          positionProvider = { effectivePosition },
                          activeCaptionText = null,
                          videoState = podcastVideoState,
                          attachSurface =
                            !podcastVideoState.isManualFullscreen &&
                              isPlayerSheetSettled &&
                              !queueSheetState.isExpanded,
                          onSyncAudioMute = {
                            // Single-Audio Lock: MusicService is ALWAYS the sole audible audio player.
                            playerConnection.player.volume = 1f
                          },
                          onSeekTo = { targetMs -> playerConnection.player.seekTo(targetMs) },
                          onEnterFullscreen = {
                            podcastVideoState.isManualFullscreen = true
                          },
                        )
                        // Clean dedicated CC caption band directly under the video (zero face overlap, zero dead space)
                        if (podcastVideoState.subtitlesEnabled) {
                          PlayerCaptionBandLeaf(
                            videoState = podcastVideoState,
                            positionProvider = effectivePositionProvider,
                          )
                        } else {
                          Spacer(Modifier.height(14.dp))
                        }
                      }
                    } else if (isEpisode && mediaMetadata != null) {
                      // Clean cropped rounded 16:9 episode artwork (eliminates ugly black letterbox bars)
                      // + Spotify-style swipe-left/right for next/previous episode
                      val episodeSwipeSensitivity by
                        rememberPreference(echo.music.iad1tya.constants.SwipeSensitivityKey, defaultValue = 0.73f)
                      val episodeSwipeEnabled by
                        rememberPreference(echo.music.iad1tya.constants.SwipeThumbnailKey, defaultValue = true)
                      val episodeDragOffsetX = remember { androidx.compose.animation.core.Animatable(0f) }
                      val episodeDragChannel = remember { kotlinx.coroutines.channels.Channel<Float>(kotlinx.coroutines.channels.Channel.CONFLATED) }
                      LaunchedEffect(episodeDragChannel) {
                        for (next in episodeDragChannel) {
                          episodeDragOffsetX.snapTo(next)
                        }
                      }
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                          Modifier.fillMaxSize()
                            .padding(horizontal = 20.dp)
                            .horizontalTrackSwipe(
                              surface = SwipeGesturePolicy.Surface.PODCAST_COVER,
                              enabled = episodeSwipeEnabled && !isListenTogetherGuest,
                              sensitivity = episodeSwipeSensitivity,
                              canNextProvider = { isLanRemote || playerConnection.player.nextMediaItemIndex != -1 },
                              canPreviousProvider = { isLanRemote || playerConnection.player.previousMediaItemIndex != -1 },
                              maxDragFraction = 0.35f,
                              onVisualOffsetChange = { physicalPx ->
                                episodeDragChannel.trySend(physicalPx * 0.65f)
                              },
                              onSkipDecision = { decision, _ ->
                                if (decision == SwipeGesturePolicy.Decision.NEXT) {
                                  playerConnection.seekToNext()
                                } else if (decision == SwipeGesturePolicy.Decision.PREVIOUS) {
                                  playerConnection.skipToPreviousItem()
                                }
                                canvasDragScope.launch {
                                  episodeDragOffsetX.animateTo(
                                    0f,
                                    echo.music.iad1tya.ui.theme.CadenceMotion.miniSwipeResetSpring,
                                  )
                                }
                              },
                              onCancelOrReset = {
                                canvasDragScope.launch {
                                  episodeDragOffsetX.animateTo(
                                    0f,
                                    echo.music.iad1tya.ui.theme.CadenceMotion.miniSwipeResetSpring,
                                  )
                                }
                              },
                            ),
                      ) {
                        val episodeThumbModel =
                          remember(mediaMetadata.thumbnailUrl) {
                            echo.music.iad1tya.utils.ArtworkCacheKey.request(
                              context = context,
                              rawUrl = mediaMetadata.thumbnailUrl,
                              sizePx = 640,
                              widthPx = 640,
                              heightPx = 360,
                              tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.HERO,
                            )
                          }
                        AsyncImage(
                          model = episodeThumbModel,
                          contentDescription = mediaMetadata.title,
                          contentScale = ContentScale.Crop,
                          modifier =
                            Modifier.fillMaxWidth()
                              .aspectRatio(16f / 9f)
                              .graphicsLayer {
                                val dx = episodeDragOffsetX.value
                                translationX = dx
                                alpha = (1f - kotlin.math.abs(dx) / 900f).coerceIn(0.65f, 1f)
                              }
                              .clip(RoundedCornerShape(16.dp))
                              .background(Color.Black.copy(alpha = 0.25f)),
                        )
                      }
                    } else {
                      val mixPulse =
                        echo.music.iad1tya.ui.component.rememberMixPulse(
                          active = mixStatus?.blending == true,
                          bpm = mixStatus?.bpm ?: automixDebug?.outBpm,
                        )
                      val songSwipeSensitivity by
                        rememberPreference(echo.music.iad1tya.constants.SwipeSensitivityKey, defaultValue = 0.73f)
                      val songSwipeEnabled by
                        rememberPreference(echo.music.iad1tya.constants.SwipeThumbnailKey, defaultValue = true)
                      val coverLayoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
                      // Avoid stacking over Thumbnail's LazyHorizontalGrid in landscape APPLE_MUSIC mode
                      val enableOverlayCoverSwipe =
                        mediaMetadata != null &&
                          !isListenTogetherGuest &&
                          songSwipeEnabled &&
                          (isCanvasActive || (playerBackground == PlayerBackgroundStyle.APPLE_MUSIC && !isLandscape))
                      val songSwipeModifier =
                        Modifier.horizontalTrackSwipe(
                          surface = SwipeGesturePolicy.Surface.MUSIC_COVER,
                          enabled = enableOverlayCoverSwipe,
                          sensitivity = songSwipeSensitivity,
                          canNextProvider = { isLanRemote || playerConnection.player.nextMediaItemIndex != -1 },
                          canPreviousProvider = { isLanRemote || playerConnection.player.previousMediaItemIndex != -1 },
                          maxDragFraction = 1.0f,
                          onVisualOffsetChange = { physicalPx -> canvasDragChannel.trySend(physicalPx) },
                          onSkipDecision = { decision, widthPx ->
                            val sign = if (coverLayoutDirection == LayoutDirection.Rtl) -1f else 1f
                            canvasDragScope.launch {
                              if (decision == SwipeGesturePolicy.Decision.NEXT) {
                                canvasDragOffsetX.animateTo(
                                  -widthPx * sign,
                                  animationSpec = tween(durationMillis = 190),
                                )
                                playerConnection.seekToNext()
                              } else if (decision == SwipeGesturePolicy.Decision.PREVIOUS) {
                                canvasDragOffsetX.animateTo(
                                  widthPx * sign,
                                  animationSpec = tween(durationMillis = 190),
                                )
                                playerConnection.skipToPreviousItem()
                              }
                              canvasDragOffsetX.snapTo(0f)
                            }
                          },
                          onCancelOrReset = {
                            canvasDragScope.launch {
                              canvasDragOffsetX.animateTo(
                                0f,
                                animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.miniSwipeResetSpring,
                              )
                            }
                          },
                        )
                      Box(modifier = Modifier.fillMaxSize().then(songSwipeModifier)) {
                        if (!isCanvasActive) {
                          val artworkBreathScale by
                            animateFloatAsState(
                              targetValue = if (isPlaying || isEpisode) 1.0f else 0.90f,
                              animationSpec =
                                spring(
                                  dampingRatio = 0.68f,
                                  stiffness = Spring.StiffnessMediumLow,
                                ),
                              label = "artworkBreathScale",
                            )
                          Thumbnail(
                            sliderPositionProvider = sliderPositionProvider,
                            modifier =
                              Modifier.fillMaxSize()
                                .graphicsLayer {
                                  val combinedScale = mixPulse.value * artworkBreathScale
                                  scaleX = combinedScale
                                  scaleY = combinedScale
                                },
                            isPlayerExpanded = isExpandedProvider,
                            isListenTogetherGuest = isListenTogetherGuest,
                          )
                        }
                      }
                    }
                  }
                }
              }

              if (showLyricsOnPlayer && !showInlineLyrics && !isEpisode && !isExternalRadioOrMix) {
                PlayerSyncedLyricsView(
                  mediaMetadata = mediaMetadata,
                  positionProvider = effectivePositionProvider,
                  modifier = Modifier.fillMaxWidth(),
                )
              } else if (!isEpisode && !isExternalRadioOrMix && !showInlineLyrics) {
                PlayerLiveInlineLyricLeaf(
                  rawLyrics = inlineLyricsEntityForStage?.lyrics,
                  positionProvider = effectivePositionProvider,
                  useShadow = isCanvasActive || playerBackground == PlayerBackgroundStyle.APPLE_MUSIC,
                  horizontalPadding = 20.dp,
                  onClick = { showInlineLyrics = true },
                )
              }

              mediaMetadata?.let { controlsContent(it) }

              if (!hasArtistPeek) {
                Spacer(Modifier.windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom)))
              } else {
                Spacer(Modifier.height(6.dp))
              }
            }

            if (hasArtistPeek) {
              mediaMetadata?.let { meta ->
                Column(
                  modifier =
                    Modifier.fillMaxWidth()
                      .background(
                        Brush.verticalGradient(
                          0f to Color.Transparent,
                          0.10f to MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
                          0.22f to MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
                          0.34f to MaterialTheme.colorScheme.background,
                          1f to MaterialTheme.colorScheme.background,
                        ),
                      )
                      .padding(top = 6.dp, bottom = 32.dp)
                      .navigationBarsPadding(),
                  verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                  if (isEpisode) {
                    val savedEpIdsInline by
                      remember(context) {
                        echo.music.iad1tya.utils.SavedEpisodesStore.observeIdsStatic(context)
                      }.collectAsStateWithLifecycle(initialValue = emptySet())
                    val followedKeysLive by
                      echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
                    val showChannelLinksLive by
                      echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.collectAsStateWithLifecycle()
                    val isEpSaved = meta.id in savedEpIdsInline
                    val verifiedChannel =
                      remember(meta.id, podcastVideoState.showChannelId) {
                        echo.music.iad1tya.podcast.VerifiedChannelResolver.getCached(meta.id)
                      }
                    val rawShowId = meta.artists.firstOrNull { !it.id.isNullOrBlank() }?.id
                    val normalizedShowId =
                      rawShowId?.let { id ->
                        echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(id)
                      }
                    val canonicalChannelId =
                      podcastVideoState.showChannelId?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) }
                        ?: verifiedChannel?.channelId?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) }
                        ?: normalizedShowId?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) }
                        ?: echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(normalizedShowId, showChannelLinksLive)
                    val showDisplayName =
                      echo.music.iad1tya.podcast.VerifiedChannelResolver.sanitizeChannelName(
                        podcastVideoState.showNameOverride?.takeIf { it.isNotBlank() }
                          ?: verifiedChannel?.cleanName?.takeIf { it.isNotBlank() }
                          ?: meta.artists.firstOrNull()?.name.orEmpty(),
                      ).ifBlank { "Podcast" }
                    val followKey =
                      canonicalChannelId
                        ?: normalizedShowId?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isRemotePlaylistId(it) }
                    val isShowFollowed =
                      remember(followedKeysLive, showChannelLinksLive, followKey, canonicalChannelId, rawShowId) {
                        echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(
                          followedSnapshot = followedKeysLive,
                          linksSnapshot = showChannelLinksLive,
                          targetId = followKey ?: rawShowId,
                          linkedChannelId = canonicalChannelId,
                        )
                      }
                    val showDescriptionCached =
                      remember(canonicalChannelId) {
                        canonicalChannelId?.let { cid ->
                          echo.music.iad1tya.podcast.PodcastContentRepository.loadChannelCached(cid)?.description?.takeIf(String::isNotBlank)
                        }
                      }

                    Column(
                      verticalArrangement = Arrangement.spacedBy(14.dp),
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    ) {
                      // Exact Spotify card order:
                      // 1. Read along (BIG peeking card)
                      val podcastReadAlongShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
                      PlayerReadAlongCardLeaf(
                        lines = podcastVideoState.transcriptLines,
                        positionProvider = effectivePositionProvider,
                        onShare = {
                          if (podcastReadAlongShare != null) {
                            podcastReadAlongShare(
                              echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
                                id = meta.id,
                                title = meta.title,
                                subtitle = showDisplayName,
                                thumbnailUrl = podcastVideoState.showAvatarUrl ?: meta.thumbnailUrl,
                                positionMs = effectivePosition,
                                quoteSnippet = podcastVideoState.activeCaptionAt(effectivePosition) ?: meta.title,
                                durationMs = maxOf(playerConnection.displayDuration, meta.duration * 1000L),
                                openInQuoteMode = true,
                              ),
                            )
                          } else {
                            val sendIntent =
                              android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                  android.content.Intent.EXTRA_TEXT,
                                  podcastVideoState.activeCaptionAt(effectivePosition)
                                    ?: meta.title,
                                )
                              }
                            context.startActivity(android.content.Intent.createChooser(sendIntent, null))
                          }
                        },
                        onExpand = { podcastVideoState.showFullTranscriptSheet = true },
                      )
                      // 2. Chapters
                      PlayerChaptersPreviewCardLeaf(
                        chapters = podcastVideoState.chapters,
                        positionProvider = effectivePositionProvider,
                        onSeekTo = { targetMs -> playerConnection.player.seekTo(targetMs) },
                        onShowAll = { podcastVideoState.showChaptersSheet = true },
                      )
                      // 3. About the podcast (verified UC... channel only — never episode thumb or fuzzy search!)
                      val resolvedShowAvatar =
                        podcastVideoState.showAvatarUrl?.takeIf { it.isNotBlank() && it != meta.thumbnailUrl }
                          ?: verifiedChannel?.avatarUrl?.takeIf { it.isNotBlank() && it != meta.thumbnailUrl }
                      val openVerifiedShow: () -> Unit = {
                        echo.music.iad1tya.podcast.PodcastNavigation.openVerifiedCreatorForEpisode(
                          navController = navController,
                          scope = scrollCoroutineScope,
                          videoId = meta.id,
                          knownChannelId = canonicalChannelId,
                          fallbackShowId = followKey,
                          onBeforeNavigate = { state.collapseSoft() },
                          onResolved = { resolved ->
                            podcastVideoState.showChannelId = resolved.channelId
                            podcastVideoState.showNameOverride = resolved.cleanName
                            podcastVideoState.showAvatarUrl = resolved.avatarUrl
                          },
                          onFailure = {
                            echo.music.iad1tya.ui.component.showCadenceFeedback(
                              message = "Couldn't verify channel right now",
                              snackbarHostState = snackbarHostState,
                              scope = scrollCoroutineScope,
                              context = context,
                            )
                          },
                        )
                      }
                      echo.music.iad1tya.ui.player.podcast.PodcastAboutShowCard(
                        showName = showDisplayName,
                        thumbnailUrl = resolvedShowAvatar,
                        description = showDescriptionCached,
                        isFollowing = isShowFollowed,
                        onToggleFollow = {
                          val nextFollow = !isShowFollowed
                          scrollCoroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            val targetId =
                              followKey
                                ?: echo.music.iad1tya.podcast.VerifiedChannelResolver.resolve(videoId = meta.id)
                                  ?.channelId
                                  ?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) }
                            if (!targetId.isNullOrBlank()) {
                              echo.music.iad1tya.podcast.PodcastFollowRepository.setFollowing(
                                context = context,
                                database = database,
                                targetId = targetId,
                                follow = nextFollow,
                                displayName = showDisplayName,
                                thumbnailUrl = resolvedShowAvatar,
                                linkedChannelId = canonicalChannelId,
                              )
                              echo.music.iad1tya.ui.component.showLibraryFeedback(
                                message =
                                  if (nextFollow) "Added to Your Library"
                                  else "Removed from Your Library",
                                snackbarHostState = snackbarHostState,
                                scope = scrollCoroutineScope,
                                context = context,
                              )
                            } else {
                              echo.music.iad1tya.ui.component.showCadenceFeedback(
                                message = "Couldn't verify channel to follow",
                                snackbarHostState = snackbarHostState,
                                scope = scrollCoroutineScope,
                                context = context,
                              )
                            }
                          }
                        },
                        onOpenShow = openVerifiedShow,
                      )
                      // 4. About the episode
                      echo.music.iad1tya.ui.player.podcast.PodcastAboutEpisodeCard(
                        title = meta.title,
                        dateLabel = podcastVideoState.episodeDateLabel,
                        description = podcastVideoState.episodeDescription ?: meta.album?.title,
                        isSaved = isEpSaved,
                        onToggleSave = {
                          val willSave = !isEpSaved
                          scrollCoroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            echo.music.iad1tya.utils.SavedEpisodesStore.setSavedInRoomAndPrefs(
                              context = context,
                              database = database,
                              metadata = meta,
                              saved = willSave,
                              showTitle = showDisplayName,
                              showBrowseId = canonicalChannelId ?: followKey,
                            )
                          }
                          echo.music.iad1tya.ui.component.showCadenceFeedback(
                            message = if (willSave) "Added to Your Episodes" else "Removed from Your Episodes",
                            snackbarHostState = snackbarHostState,
                            scope = scrollCoroutineScope,
                            context = context,
                          )
                        },
                      )
                      // 5. More from <Creator>
                      echo.music.iad1tya.ui.player.podcast.PodcastRelatedVideosCard(
                        items = podcastVideoState.creatorEpisodes,
                        creatorName = showDisplayName.takeIf { it != "Podcast" },
                        onSeeAllClick = openVerifiedShow,
                        onPlayItem = { item ->
                          echo.music.iad1tya.podcast.PodcastPlayerLauncher.openEpisode(
                            playerConnection = playerConnection,
                            item = item,
                            mode = podcastVideoState.mode,
                            queueItems =
                              listOf(item) + podcastVideoState.creatorEpisodes.filter { it.id != item.id },
                            queueTitle = showDisplayName.takeIf { it != "Podcast" } ?: item.title,
                            showBrowseId = canonicalChannelId ?: followKey,
                            showTitle = showDisplayName.takeIf { it != "Podcast" },
                          )
                        },
                      )
                      // 6. Related videos (reuses live PodcastUpNextEngine cache to avoid duplicate network fetches)
                      val liveUpNext by
                        echo.music.iad1tya.podcast.PodcastUpNextEngine.relatedForCurrent
                          .collectAsStateWithLifecycle()
                      val liveUpNextSeed by
                        echo.music.iad1tya.podcast.PodcastUpNextEngine.activeVideoId
                          .collectAsStateWithLifecycle()
                      val effectiveRelated =
                        if (liveUpNextSeed == mediaMetadata.id && liveUpNext.isNotEmpty()) {
                          liveUpNext
                        } else {
                          podcastVideoState.relatedVideos
                        }
                      echo.music.iad1tya.ui.player.podcast.PodcastRelatedVideosCard(
                        items = effectiveRelated,
                        titleOverride = "Related videos",
                        onPlayItem = { item ->
                          echo.music.iad1tya.podcast.PodcastPlayerLauncher.openEpisode(
                            playerConnection = playerConnection,
                            item = item,
                            mode = podcastVideoState.mode,
                            queueItems = listOf(item) + effectiveRelated.filter { it.id != item.id },
                            queueTitle = item.title,
                          )
                        },
                      )
                    }
                  } else if (isLiveRadio) {
                    val queueWindows by
                      playerConnection.queueWindows.collectAsStateWithLifecycle(
                        initialValue = emptyList(),
                      )
                    val radioQueueEntries =
                      remember(queueWindows) {
                        queueWindows.mapNotNull { w ->
                          val id = w.mediaItem.mediaId
                          if (!id.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX)) null
                          else {
                            echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.getEntry(id)
                              ?: echo.music.iad1tya.data.sources.radio.RadioRegistryEntry(
                                mediaId = id,
                                streamUrl = "",
                                title = w.mediaItem.mediaMetadata.title?.toString().orEmpty(),
                                subtitle = w.mediaItem.mediaMetadata.artist?.toString().orEmpty(),
                                artworkUrl = w.mediaItem.mediaMetadata.artworkUri?.toString(),
                                isLive = true,
                              )
                          }
                        }
                      }
                    val activeRadioEntry =
                      remember(meta.id) {
                        echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.getEntry(meta.id)
                      }
                    RadioStationQueueCard(
                      stations = radioQueueEntries,
                      activeMediaId = meta.id,
                      isPlaying = effectiveIsPlaying,
                      onSelectStation = { index ->
                        playerConnection.player.seekToDefaultPosition(index)
                        playerConnection.player.prepare()
                        playerConnection.player.play()
                      },
                    )
                    RadioStationInfoCard(
                      entry = activeRadioEntry,
                      stationName = meta.title,
                    )
                  } else if (!isExternalRadioOrMix) {
                    var hasSettledExpandedOnce by remember { mutableStateOf(false) }
                    LaunchedEffect(isPlayerSheetSettled) {
                      if (isPlayerSheetSettled) hasSettledExpandedOnce = true
                    }
                    if (hasSettledExpandedOnce) {
                      SpotifyLyricsCard(
                        mediaMetadata = meta,
                        accentColor = lyricsCardAccentColor,
                        positionProvider = { effectivePosition },
                        onOpenFullLyrics = {
                          showInlineLyrics = true
                          scrollCoroutineScope.launch { playerScrollState.animateScrollTo(0) }
                        },
                      )
                      val queueWindows by
                        playerConnection.queueWindows.collectAsStateWithLifecycle(
                          initialValue = emptyList(),
                        )
                      val queueFallbackItems =
                        remember(meta.id, queueWindows) {
                          queueWindows.mapNotNull { window ->
                            window.mediaItem.mediaMetadata?.let { mm ->
                              val id = window.mediaItem.mediaId
                              if (id.isBlank()) null
                              else {
                                com.music.innertube.models.SongItem(
                                  id = id,
                                  title = mm.title?.toString().orEmpty(),
                                  artists = listOf(com.music.innertube.models.Artist(name = mm.artist?.toString().orEmpty(), id = null)),
                                  thumbnail = mm.artworkUri?.toString().orEmpty(),
                                )
                              }
                            }
                          }
                        }
                      SpotifyRelatedVideosCard(
                        mediaMetadata = meta,
                        queueFallback = queueFallbackItems,
                        onVideoClick = { videoItem ->
                          podcastVideoState.seedForLaunch(
                            videoId = videoItem.id,
                            mode = echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO,
                          )
                          playerConnection.playQueue(
                            echo.music.iad1tya.playback.queues.YouTubeQueue(
                              com.music.innertube.models.WatchEndpoint(videoId = videoItem.id),
                              videoItem.toMediaMetadata(),
                            ),
                          )
                          scrollCoroutineScope.launch { playerScrollState.animateScrollTo(0) }
                        },
                        onOpenMenu = { videoItem ->
                          val itemMeta = videoItem.toMediaMetadata()
                          menuState.show {
                            PlayerMenu(
                              mediaMetadata = itemMeta,
                              navController = navController,
                              playerBottomSheetState = state,
                              onShowDetailsDialog = {
                                bottomSheetPageState.show { ShowMediaInfo(itemMeta.id) }
                              },
                              onDismiss = menuState::dismiss,
                            )
                          }
                        },
                      )
                      SpotifyExploreArtistCard(
                        mediaMetadata = meta,
                        queueFallback = queueFallbackItems,
                        onOpenSeed = { seed ->
                          echo.music.iad1tya.musicflow.MusicFlowSeedBus.set(seed)
                          navController.navigate("music_flow") { launchSingleTop = true }
                          state.collapseSoft()
                        },
                      )
                      SpotifyAboutArtistAndCredits(
                        mediaMetadata = meta,
                        onOpenArtist = { artistId ->
                          if (isEpisode) {
                            echo.music.iad1tya.podcast.PodcastNavigation.openVerifiedCreatorForEpisode(
                              navController = navController,
                              scope = scrollCoroutineScope,
                              videoId = meta.id,
                              knownChannelId = podcastVideoState.showChannelId,
                              fallbackShowId = artistId,
                              onBeforeNavigate = { state.collapseSoft() },
                              onFailure = {
                                echo.music.iad1tya.ui.component.showCadenceFeedback(
                                  message = "Couldn't verify channel right now",
                                  snackbarHostState = snackbarHostState,
                                  scope = scrollCoroutineScope,
                                  context = context,
                                )
                              },
                            )
                          } else {
                            navController.navigate("artist/$artistId")
                            state.collapseSoft()
                          }
                        },
                      )
                      if (!isEpisode) {
                        var showInlineSongDna by remember(meta.id) { mutableStateOf(false) }
                        echo.music.iad1tya.ui.adaptive.InlineSongDnaCard(
                          mediaMetadata = meta,
                          onExploreClick = { showInlineSongDna = true },
                        )
                        if (showInlineSongDna) {
                          com.music.echo.ui.component.SongDnaBottomSheet(
                            mediaMetadata = meta,
                            navController = navController,
                            onDismiss = { showInlineSongDna = false },
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }

          // Clean Spotify top bar: [⌄]   Playing Song   [⋮]
          androidx.activity.compose.PredictiveBackHandler(enabled = !state.isCollapsed && showInlineLyrics) { backFlow ->
            try {
              backFlow.collect { /* smooth predictive gesture tracking before closing inline lyrics */ }
              showInlineLyrics = false
            } catch (_: kotlinx.coroutines.CancellationException) {
              // User cancelled edge back; keep inline lyrics visible.
            }
          }
          val toggleRightPanel = echo.music.iad1tya.LocalToggleRightNowPlayingPanel.current
          val isVideoModeActive =
            podcastVideoState.mode == echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO
          mediaMetadata?.let { meta ->
            SpotifyPlayerTopBar(
              visible = !showStickyMiniHeader && !isFullScreen,
              subtitle =
                when {
                  isLiveRadio -> "Playing Radio"
                  isHearthisMix -> "Playing Mix"
                  isEpisode -> "Playing Episode"
                  else -> "Playing Song"
                },
              onCollapse = {
                if (showInlineLyrics) showInlineLyrics = false
                else state.collapseSoft()
              },
              onToggleSplitPanel =
                if (playerWindowLayout.supportsRightPanel && !showInlineLyrics) toggleRightPanel
                else null,
              onOpenVideoSettings =
                if (!playerWindowLayout.isCompactPhone && isVideoModeActive) {
                  { podcastVideoState.showVideoSettingsSheet = true }
                } else null,
              onOpenMenu = {
                menuState.show {
                  PlayerMenu(
                    mediaMetadata = meta,
                    navController = navController,
                    playerBottomSheetState = state,
                    onShowDetailsDialog = {
                      meta.id.let { bottomSheetPageState.show { ShowMediaInfo(it) } }
                    },
                    onDismiss = menuState::dismiss,
                  )
                }
              },
              modifier = Modifier.align(Alignment.TopCenter),
            )

            // Sticky mini header tinted dynamically from the active track's artwork palette
            // (matches Spotify's warm-colored header instead of static gray).
            val rawHeaderTint =
              gradientColors.firstOrNull()
                ?: if (isNothing) MaterialTheme.nothing.surface1 else lyricsCardAccentColor
            val clampedHeaderTint =
              if (isNothing) rawHeaderTint
              else PlayerColorExtractor.clampForWhiteTextContrast(rawHeaderTint, maxLuminance = 0.18f)
            val headerBase =
              if (isNothing) MaterialTheme.nothing.canvas
              else if (useBlackBackground) Color.Black
              else MaterialTheme.colorScheme.background
            val stickyHeaderBg by
              androidx.compose.animation.animateColorAsState(
                targetValue =
                  androidx.compose.ui.graphics.lerp(
                    clampedHeaderTint,
                    headerBase,
                    if (isNothing) 0.15f else 0.45f,
                  ),
                animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.colorCrossfadeSpec(),
                label = "stickyHeaderBg",
              )
            val stickyHeaderFg =
              if (stickyHeaderBg.luminance() > 0.5f) headerBase else Color.White

            LaunchedEffect(showStickyMiniHeader, state.isExpanded, stickyHeaderBg, isTopLight, useDarkTheme) {
              if (!state.isExpanded) return@LaunchedEffect
              val window = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
              val controller = WindowCompat.getInsetsController(window, window.decorView)
              controller.isAppearanceLightStatusBars =
                if (isNothing) {
                  !nothingTokens.isDark
                } else {
                  stickyHeaderBg.luminance() > 0.5f
                }
            }

            val stickyMetaId = meta.id
            val stickyEpSaved =
              echo.music.iad1tya.ui.menu.rememberIsEpisodeSavedInYourEpisodes(
                episodeId = stickyMetaId,
                isEpisode = isEpisode,
              )
            val stickyRadioFavs by echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.favorites.collectAsStateWithLifecycle()
            val stickySaved =
              if (isEpisode) stickyEpSaved
              else if (isLiveRadio) stickyRadioFavs.any { it.mediaId == stickyMetaId }
              else currentSong?.song?.liked == true
            PlayerStickyMiniHeaderLeaf(
              positionProvider = effectivePositionProvider,
              durationProvider = durationProvider,
              visible = showStickyMiniHeader && !isFullScreen,
              title = meta.title,
              artist = meta.artists.joinToString { it.name },
              isLiked = stickySaved,
              isPlaying = effectiveIsPlaying,
              backgroundColor = stickyHeaderBg,
              contentColor = stickyHeaderFg,
              onToggleLike = { showChoosePlaylistDialog = true },
              onTogglePlay = { playerConnection.togglePlayPause() },
              onTapHeader = {
                scrollCoroutineScope.launch { playerScrollState.animateScrollTo(0) }
              },
              modifier = Modifier.align(Alignment.TopCenter),
            )
          }
        }
      }
    }

    AnimatedVisibility(
      visible = !isFullScreen,
      enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
      exit =
        shrinkVertically(shrinkTowards = Alignment.Top) +
          slideOutVertically(targetOffsetY = { it }) +
          fadeOut(),
    ) {
      Queue(
        state = queueSheetState,
        playerBottomSheetState = state,
        navController = navController,
        background =
          if (useBlackBackground) {
            Color.Black
          } else {
            MaterialTheme.colorScheme.surface
          },
        onBackgroundColor = onBackgroundColor,
        TextBackgroundColor = TextBackgroundColor,
        textButtonColor = textButtonColor,
        iconButtonColor = iconButtonColor,
        pureBlack = pureBlack,
        showInlineLyrics = showInlineLyrics,
        playerBackground = playerBackground,
        isEpisode = isEpisode,
        hideCollapsedBar = hideStaticQueueBar,
        onToggleLyrics = { showInlineLyrics = !showInlineLyrics },
      )
    }

    // Shared inline / fullscreen Video Settings, Subtitles, Quality, and More Options sheets
    if (podcastVideoState.showVideoSettingsSheet) {
      echo.music.iad1tya.ui.player.podcast.PodcastVideoSettingsSheet(
        state = podcastVideoState,
        onDismiss = { podcastVideoState.showVideoSettingsSheet = false },
      )
    }
    if (podcastVideoState.showSubtitlePickerSheet) {
      echo.music.iad1tya.ui.player.podcast.PodcastSubtitlePickerSheet(
        state = podcastVideoState,
        onDismiss = { podcastVideoState.showSubtitlePickerSheet = false },
      )
    }
    if (podcastVideoState.showQualityPickerSheet) {
      echo.music.iad1tya.ui.player.podcast.PodcastQualityPickerSheet(
        state = podcastVideoState,
        onDismiss = { podcastVideoState.showQualityPickerSheet = false },
      )
    }
    val prefSavedEpisodeIdsSheet by
      remember(context) {
        echo.music.iad1tya.utils.SavedEpisodesStore.observeIdsStatic(context)
      }.collectAsStateWithLifecycle(initialValue = emptySet())
    val podcastSaveScope = rememberCoroutineScope()
    val yourEpisodesPlaylistSongs by
      database
        .playlistSongs(echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val currentEpisodeSaved =
      mediaMetadata?.id?.let { id ->
        yourEpisodesPlaylistSongs.any { it.song.id == id } || id in prefSavedEpisodeIdsSheet
      } == true
    val toggleCurrentEpisodeSaved: () -> Unit = {
      val meta = mediaMetadata
      if (meta != null && meta.id.isNotBlank()) {
        val willSave = !currentEpisodeSaved
        podcastSaveScope.launch(kotlinx.coroutines.Dispatchers.IO) {
          echo.music.iad1tya.utils.SavedEpisodesStore.setSavedInRoomAndPrefs(
            context = context,
            database = database,
            metadata = meta,
            saved = willSave,
          )
        }
        echo.music.iad1tya.ui.component.showLibraryFeedback(
          message =
            if (willSave) "Added to Your Episodes" else "Removed from Your Episodes",
          snackbarHostState = snackbarHostState,
          scope = podcastSaveScope,
          context = context,
        )
      }
    }
    val localShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
    if (podcastVideoState.showMoreOptionsSheet && mediaMetadata != null) {
      echo.music.iad1tya.ui.player.podcast.PodcastMoreOptionsSheet(
        title = mediaMetadata.title,
        showName = mediaMetadata.artists.joinToString { it.name },
        thumbnailUrl = mediaMetadata.thumbnailUrl,
        isSaved = currentEpisodeSaved,
        subtitleSummary = podcastVideoState.subtitleSummary,
        onShare = {
          val openShare = localShareSheet
          val target =
            echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
              id = mediaMetadata.id,
              title = mediaMetadata.title,
              subtitle = mediaMetadata.artists.joinToString { it.name },
              thumbnailUrl = mediaMetadata.thumbnailUrl,
              positionMs = effectivePosition,
              quoteSnippet = podcastVideoState.activeCaptionAt(effectivePosition).orEmpty(),
              durationMs = maxOf(playerConnection.displayDuration, mediaMetadata.duration * 1000L),
            )
          if (openShare != null) openShare(target)
        },
        onToggleSubtitles = { podcastVideoState.toggleSubtitles() },
        onToggleSave = toggleCurrentEpisodeSaved,
        onAddToPlaylist = { showChoosePlaylistDialog = true },
        onDismiss = { podcastVideoState.showMoreOptionsSheet = false },
      )
    }

    if (podcastVideoState.showSpeedSheet && mediaMetadata != null) {
      echo.music.iad1tya.ui.player.podcast.PodcastSpeedSheet(
        currentSpeed = podcastVideoState.playbackSpeed,
        onSpeedChange = { speed ->
          podcastVideoState.setSpeedForEpisode(mediaMetadata.id, speed)
          playerConnection.player.setPlaybackSpeed(speed)
        },
        onDismiss = { podcastVideoState.showSpeedSheet = false },
      )
    }

    if (podcastVideoState.showChaptersSheet) {
      echo.music.iad1tya.ui.player.podcast.PodcastChaptersSheet(
        chapters = podcastVideoState.chapters,
        currentPositionMs = effectivePosition,
        onSeekTo = { targetMs -> playerConnection.player.seekTo(targetMs) },
        onDismiss = { podcastVideoState.showChaptersSheet = false },
      )
    }
    if (podcastVideoState.showFullTranscriptSheet && mediaMetadata != null) {
      echo.music.iad1tya.ui.player.podcast.PodcastFullTranscriptSheet(
        showName =
          podcastVideoState.showNameOverride
            ?: mediaMetadata.artists.firstOrNull()?.name
            ?: "Podcast",
        episodeTitle = mediaMetadata.title,
        lines = podcastVideoState.transcriptLines,
        currentPositionMs = effectivePosition,
        isPlaying = isPlaying,
        onSeekTo = { targetMs -> playerConnection.player.seekTo(targetMs) },
        onSeekBy = { delta ->
          val target = (playerConnection.player.currentPosition + delta).coerceAtLeast(0L)
          playerConnection.player.seekTo(target)
        },
        onTogglePlayPause = { playerConnection.player.togglePlayPause() },
        onShareQuote = { quote ->
          val openShare = localShareSheet
          val target =
            echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
              id = mediaMetadata.id,
              title = mediaMetadata.title,
              subtitle = mediaMetadata.artists.joinToString { it.name },
              thumbnailUrl = mediaMetadata.thumbnailUrl,
              positionMs = effectivePosition,
              quoteSnippet = quote,
              durationMs = maxOf(playerConnection.displayDuration, mediaMetadata.duration * 1000L),
              openInQuoteMode = true,
            )
          if (openShare != null) openShare(target)
        },
        onDismiss = { podcastVideoState.showFullTranscriptSheet = false },
      )
    }
    // Opt-in Landscape Fullscreen overlay (smooth fade over shared ExoPlayer — zero reload/flicker)
    AnimatedVisibility(
      visible = podcastVideoState.isManualFullscreen && mediaMetadata != null,
      enter = fadeIn(tween(180)),
      exit = fadeOut(tween(180)),
      modifier = Modifier.fillMaxSize(),
    ) {
      val fsMeta = mediaMetadata ?: return@AnimatedVisibility
      echo.music.iad1tya.ui.player.podcast.PodcastFullscreenVideoOverlay(
        videoId = fsMeta.id,
        title = fsMeta.title,
        showName = fsMeta.artists.joinToString { it.name },
        thumbnailUrl = fsMeta.thumbnailUrl,
        isPlaying = isPlaying,
        isSaved = currentEpisodeSaved,
        currentPositionMs = effectivePosition,
        durationMs = maxOf(playerConnection.displayDuration, fsMeta.duration * 1000L),
        chapters = podcastVideoState.chapters,
        videoState = podcastVideoState,
        onTogglePlayPause = { playerConnection.player.togglePlayPause() },
        onSeekBy = { delta ->
          val target = (playerConnection.player.currentPosition + delta).coerceAtLeast(0L)
          playerConnection.player.seekTo(target)
        },
        onSeekTo = { targetMs -> playerConnection.player.seekTo(targetMs) },
        onSyncAudioMute = {
          // Single-Audio Lock: MusicService is ALWAYS the sole audible audio player.
          playerConnection.player.volume = 1f
        },
        onShare = {
          val openShare = localShareSheet
          val target =
            echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
              id = fsMeta.id,
              title = fsMeta.title,
              subtitle = fsMeta.artists.joinToString { it.name },
              thumbnailUrl = fsMeta.thumbnailUrl,
              positionMs = effectivePosition,
              quoteSnippet = podcastVideoState.activeCaptionAt(effectivePosition).orEmpty(),
              durationMs = maxOf(playerConnection.displayDuration, fsMeta.duration * 1000L),
            )
          if (openShare != null) openShare(target)
        },
        onToggleSave = toggleCurrentEpisodeSaved,
        onExitFullscreen = { podcastVideoState.isManualFullscreen = false },
        onSwitchToAudio = {
          podcastVideoState.isManualFullscreen = false
          podcastVideoState.mode = echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.AUDIO
        },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InlineLyricsView(
  mediaMetadata: MediaMetadata?,
  showLyrics: Boolean,
  modifier: Modifier = Modifier,
  positionProvider: () -> Long,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
  val lyrics = remember(currentLyrics) { currentLyrics?.lyrics?.trim() }
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(mediaMetadata?.id, currentLyrics) {
    if (mediaMetadata != null && currentLyrics == null) {
      delay(500)
      coroutineScope.launch(Dispatchers.IO) {
        try {
          val existing = database.lyrics(mediaMetadata.id).firstOrNull()
          if (existing != null) return@launch
          val entryPoint =
            EntryPointAccessors.fromApplication(
              context.applicationContext,
              echo.music.iad1tya.di.LyricsHelperEntryPoint::class.java,
            )
          val lyricsHelper = entryPoint.lyricsHelper()
          val fetchedLyricsWithProvider = lyricsHelper.getLyrics(mediaMetadata)
          if (!fetchedLyricsWithProvider.isTransientFailure) {
            database.query {
              upsert(
                LyricsEntity(
                  mediaMetadata.id,
                  fetchedLyricsWithProvider.lyrics ?: "",
                  fetchedLyricsWithProvider.providerName,
                ),
              )
            }
          }
        } catch (e: Exception) {
      timber.log.Timber.w(e, "Player non-fatal error")
    }
      }
    }
  }

  Box(
    modifier = modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
    contentAlignment = Alignment.Center,
  ) {
    when {
      lyrics == null -> {
        echo.music.iad1tya.ui.component.CadenceSoundwaveLoader(
          barCount = 5,
          maxBarHeight = 24.dp,
        )
      }
      lyrics == LyricsEntity.LYRICS_NOT_FOUND -> {
        Text(
          text = stringResource(R.string.lyrics_not_found),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
          textAlign = TextAlign.Center,
        )
      }
      else -> {
        val lyricsContent: @Composable () -> Unit = {
          Lyrics(
            sliderPositionProvider = positionProvider,
            modifier = Modifier.padding(horizontal = 24.dp),
            showLyrics = showLyrics,
          )
        }
        ProvideTextStyle(
          value =
            MaterialTheme.typography.bodyMedium.copy(
              fontSize = 14.sp,
              textAlign = TextAlign.Center,
            ),
        ) {
          lyricsContent()
        }
      }
    }
  }
}

private val SYNCED_LYRIC_TIMESTAMP_REGEX = Regex("""\[\d{1,2}:\d{2}([.:]\d{1,3})?]""")

@Composable
private fun rememberHasActiveSyncedLyric(
  rawLyrics: String?,
  positionMs: Long,
): Boolean {
  val trimmed = remember(rawLyrics) { rawLyrics?.trim().orEmpty() }
  val isSynced =
    remember(trimmed) {
      trimmed.isNotEmpty() &&
        trimmed != LyricsEntity.LYRICS_NOT_FOUND &&
        trimmed.startsWith("[") &&
        SYNCED_LYRIC_TIMESTAMP_REGEX.containsMatchIn(trimmed)
    }
  val parsedLines =
    remember(trimmed, isSynced) {
      if (!isSynced) emptyList() else parseLyrics(trimmed)
    }
  val activeIndex =
    remember(parsedLines, positionMs) {
      if (parsedLines.size < 2) -1 else findCurrentLineIndex(parsedLines, positionMs)
    }
  return parsedLines.size >= 2 && parsedLines.getOrNull(activeIndex)?.text?.trim().orEmpty().isNotEmpty()
}

@Composable
private fun LiveInlineLyricLine(
  rawLyrics: String?,
  positionMs: Long,
  useShadow: Boolean,
  horizontalPadding: androidx.compose.ui.unit.Dp,
  onClick: () -> Unit,
) {
  val trimmed = remember(rawLyrics) { rawLyrics?.trim().orEmpty() }
  val isSynced =
    remember(trimmed) {
      trimmed.isNotEmpty() &&
        trimmed != LyricsEntity.LYRICS_NOT_FOUND &&
        trimmed.startsWith("[") &&
        SYNCED_LYRIC_TIMESTAMP_REGEX.containsMatchIn(trimmed)
    }
  val parsedLines =
    remember(trimmed, isSynced) {
      if (!isSynced) emptyList() else parseLyrics(trimmed)
    }
  val activeIndex =
    remember(parsedLines, positionMs) {
      if (parsedLines.size < 2) -1 else findCurrentLineIndex(parsedLines, positionMs)
    }
  val activeLineText =
    remember(parsedLines, activeIndex) {
      parsedLines.getOrNull(activeIndex)?.text?.trim().orEmpty()
    }

  if (parsedLines.size < 2 || activeLineText.isEmpty()) return

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = horizontalPadding)
        .padding(top = 6.dp, bottom = 6.dp)
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onClick),
  ) {
    AnimatedContent(
      targetState = activeLineText,
      transitionSpec = { echo.music.iad1tya.ui.theme.CadenceMotion.songTextTransform() },
      label = "LiveInlineLyricLine",
    ) { line ->
      Text(
        text = line,
        color = Color.White.copy(alpha = 0.78f),
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 18.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            shadow =
              if (useShadow) {
                androidx.compose.ui.graphics.Shadow(
                  color = Color.Black.copy(alpha = 0.65f),
                  offset = Offset(0f, 1.5f),
                  blurRadius = 6f,
                )
              } else {
                null
              },
          ),
      )
    }
  }
}

@Composable
fun MoreActionsButton(
  mediaMetadata: MediaMetadata,
  navController: NavController,
  state: BottomSheetState,
  textButtonColor: Color,
  iconButtonColor: Color,
) {
  val menuState = LocalMenuState.current
  val bottomSheetPageState = LocalBottomSheetPageState.current

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(48.dp)
        .clip(CircleShape)
        .clickable {
          menuState.show {
            PlayerMenu(
              mediaMetadata = mediaMetadata,
              navController = navController,
              playerBottomSheetState = state,
              onShowDetailsDialog = {
                mediaMetadata.id.let { bottomSheetPageState.show { ShowMediaInfo(it) } }
              },
              onDismiss = menuState::dismiss,
            )
          }
        },
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.size(40.dp).clip(RoundedCornerShape(24.dp)).background(textButtonColor),
    ) {
      Image(
        painter = painterResource(R.drawable.more_vert),
        contentDescription = "More options",
        colorFilter = ColorFilter.tint(iconButtonColor),
      )
    }
  }
}

@Composable
private fun PlayerMoreMenuButton(
  mediaMetadata: MediaMetadata,
  navController: NavController,
  state: BottomSheetState,
  textButtonColor: Color,
  iconButtonColor: Color,
) {
  val menuState = LocalMenuState.current
  val bottomSheetPageState = LocalBottomSheetPageState.current

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(48.dp)
        .clip(CircleShape)
        .clickable {
          menuState.show {
            PlayerMenu(
              mediaMetadata = mediaMetadata,
              navController = navController,
              playerBottomSheetState = state,
              onShowDetailsDialog = {
                mediaMetadata.id.let { bottomSheetPageState.show { ShowMediaInfo(it) } }
              },
              onDismiss = menuState::dismiss,
            )
          }
        },
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.size(40.dp).clip(RoundedCornerShape(24.dp)).background(textButtonColor),
    ) {
      Image(
        painter = painterResource(R.drawable.more_horiz),
        contentDescription = "More options",
        colorFilter = ColorFilter.tint(iconButtonColor),
      )
    }
  }
}

@Composable
private fun BackgroundVideoView(
  videoUrl: String,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val perfState by echo.music.iad1tya.utils.DevicePerformanceGovernor.state.collectAsStateWithLifecycle()
  if (!perfState.allowCanvas) return

  val context = LocalContext.current
  var isVideoReady by remember(videoUrl) { mutableStateOf(false) }

  val trackSelector = remember {
    DefaultTrackSelector(context).apply {
      parameters =
        buildUponParameters()
          .setMaxVideoSize(720, 1280)
          .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
          .build()
    }
  }

  val mediaSourceFactory = remember(context) {
    val upstreamFactory =
      androidx.media3.datasource.DefaultDataSource.Factory(
        context.applicationContext,
        androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(CanvasPlayerPool.sharedOkHttpClient),
      )
    androidx.media3.exoplayer.source.DefaultMediaSourceFactory(upstreamFactory)
  }

  val exoPlayer = remember {
    ExoPlayer.Builder(context)
      .setMediaSourceFactory(mediaSourceFactory)
      .setTrackSelector(trackSelector)
      .setLoadControl(CanvasPlayerPool.createCanvasLoadControl())
      .build()
      .apply {
        repeatMode = Player.REPEAT_MODE_ONE
        volume = 0f
        videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
        playWhenReady = isPlaying
      }
  }

  val aspectRatioFrameLayout = remember {
    AspectRatioFrameLayout(context).apply {
      resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
      setBackgroundColor(android.graphics.Color.TRANSPARENT)
    }
  }

  DisposableEffect(exoPlayer) {
    val listener =
      object : Player.Listener {
        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
          if (videoSize.width > 0 && videoSize.height > 0) {
            aspectRatioFrameLayout.setAspectRatio(videoSize.width.toFloat() / videoSize.height)
          }
        }

        override fun onRenderedFirstFrame() {
          isVideoReady = true
        }
      }
    exoPlayer.addListener(listener)
    onDispose { exoPlayer.removeListener(listener) }
  }

  LaunchedEffect(videoUrl) {
    isVideoReady = false
    val mediaItem =
      MediaItem.Builder()
        .setUri(videoUrl)
        .setMimeType(
          if (videoUrl.contains("m3u8")) MimeTypes.APPLICATION_M3U8 else MimeTypes.VIDEO_MP4,
        )
        .build()
    exoPlayer.setMediaItem(mediaItem)
    exoPlayer.prepare()
  }

  LaunchedEffect(isPlaying) { exoPlayer.playWhenReady = isPlaying }

  DisposableEffect(exoPlayer) {
    onDispose {
      exoPlayer.clearVideoSurface()
      exoPlayer.release()
    }
  }

  val alpha by
    animateFloatAsState(
      targetValue = if (isVideoReady) 1f else 0f,
      animationSpec = tween(800),
      label = "videoAlpha",
    )

  AndroidView(
    factory = { _ ->
      aspectRatioFrameLayout.apply {
        isEnabled = false
        isClickable = false
        isFocusable = false

        if (childCount == 0) {
          val textureView =
            TextureView(context).apply {
              layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            }
          addView(textureView)
          exoPlayer.setVideoTextureView(textureView)
        }
      }
    },
    onRelease = { layout ->
      for (i in 0 until layout.childCount) {
        val child = layout.getChildAt(i)
        if (child is TextureView) {
          exoPlayer.clearVideoTextureView(child)
        }
      }
    },
    modifier = modifier.graphicsLayer { this.alpha = alpha },
  )
}

enum class PlayerPillOption {
  SONG,
  VIDEO,
  MUSIC_FLOW,
}

@Composable
fun PlayerTopPill(
  selectedOption: PlayerPillOption,
  onOptionSelected: (PlayerPillOption) -> Unit,
  contentColor: Color,
  modifier: Modifier = Modifier,
  musicFlowEnabled: Boolean = true,
  firstTabTitle: String = "Song",
  firstTabIcon: Int = R.drawable.music_note,
) {
  val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val pillContainerColor = if (isNothing) tokens.surface1 else Color.White.copy(alpha = 0.09f)
  val pillBorderColor = if (isNothing) tokens.border else Color.White.copy(alpha = 0.14f)
  val selectedBgColor = if (isNothing) tokens.surface2 else Color.White.copy(alpha = 0.22f)
  val effectiveContentColor = if (isNothing) tokens.textPrimary else Color.White
  val unselectedContentColor =
    if (isNothing) tokens.textSecondary else Color.White.copy(alpha = 0.68f)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier,
  ) {
    // 1. Segmented Audio / Video switch pill (both options always clearly visible)
    Surface(
      shape = CircleShape,
      color = pillContainerColor,
      contentColor = effectiveContentColor,
      border = BorderStroke(0.75.dp, pillBorderColor),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 3.dp, vertical = 3.dp),
      ) {
        PillTabItem(
          title = firstTabTitle,
          icon = firstTabIcon,
          isSelected = selectedOption == PlayerPillOption.SONG,
          contentColor = effectiveContentColor,
          selectedBgColor = selectedBgColor,
          unselectedContentColor = unselectedContentColor,
          onClick = {
            haptics.performHapticFeedback(
              androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
            )
            onOptionSelected(PlayerPillOption.SONG)
          },
        )
        Spacer(Modifier.width(2.dp))
        PillTabItem(
          title = "Video",
          icon = R.drawable.ic_smart_display,
          isSelected = selectedOption == PlayerPillOption.VIDEO,
          contentColor = effectiveContentColor,
          selectedBgColor = selectedBgColor,
          unselectedContentColor = unselectedContentColor,
          onClick = {
            haptics.performHapticFeedback(
              androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
            )
            onOptionSelected(PlayerPillOption.VIDEO)
          },
        )
      }
    }

    // 2. Separate standalone Music Flow pill
    if (musicFlowEnabled) {
      Surface(
        shape = CircleShape,
        color = pillContainerColor,
        contentColor = effectiveContentColor,
        border = BorderStroke(0.75.dp, pillBorderColor),
      ) {
        PillTabItem(
          title = "Flow",
          icon = R.drawable.swipe_vertical,
          isSelected = selectedOption == PlayerPillOption.MUSIC_FLOW,
          contentColor = effectiveContentColor,
          selectedBgColor = selectedBgColor,
          unselectedContentColor = effectiveContentColor.copy(alpha = 0.9f),
          onClick = {
            haptics.performHapticFeedback(
              androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
            )
            onOptionSelected(PlayerPillOption.MUSIC_FLOW)
          },
        )
      }
    }
  }
}

@Composable
private fun PillTabItem(
  title: String,
  icon: Int,
  isSelected: Boolean,
  contentColor: Color,
  selectedBgColor: Color,
  unselectedContentColor: Color,
  trailingChevronRotation: Float? = null,
  onClick: () -> Unit,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val backgroundModifier =
    if (isSelected) {
      Modifier.background(
        color = selectedBgColor,
        shape = CircleShape,
      )
    } else {
      Modifier
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.clip(CircleShape)
        .then(backgroundModifier)
        .clickable(role = Role.Tab, onClick = onClick)
        .padding(horizontal = 11.dp, vertical = 6.dp),
  ) {
    if (isNothing && isSelected) {
      Box(
        modifier = Modifier.size(5.dp).clip(CircleShape).background(NothingRed),
      )
      Spacer(Modifier.width(5.dp))
    }
    Icon(
      painter = painterResource(icon),
      contentDescription = null,
      tint = if (isSelected) contentColor else unselectedContentColor,
      modifier = Modifier.size(14.dp),
    )
    Spacer(Modifier.width(5.dp))
    Text(
      text = if (isNothing) title.uppercase() else title,
      maxLines = 1,
      style =
        if (isNothing) {
          NothingTextStyles.monoBadge
        } else {
          MaterialTheme.typography.labelMedium.copy(
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 0.15.sp,
          )
        },
      color = if (isSelected) contentColor else unselectedContentColor,
    )
    if (trailingChevronRotation != null) {
      Spacer(Modifier.width(2.dp))
      Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = null,
        tint = if (isSelected) contentColor.copy(alpha = 0.8f) else unselectedContentColor,
        modifier = Modifier.size(14.dp).graphicsLayer { rotationZ = trailingChevronRotation },
      )
    }
  }
}

/** How long an empty queue waits for a page that just started before an automix pick fills in. */
private const val AUTOMIX_APPEND_GRACE_MS = 3_000L

private fun isLocalMediaMetadata(metadata: MediaMetadata?): Boolean =
  if (metadata != null) metadata.id.isLocalMediaId() else false

private fun isCurrentSongLiked(song: echo.music.iad1tya.db.entities.Song?): Boolean =
  if (song != null) song.song.liked else false

@Composable
private fun CanvasArtworkFetchEffect(
  mediaMetadata: MediaMetadata?,
  enableCanvas: Boolean,
  isEpisode: Boolean,
  context: android.content.Context,
  onCanvasArtwork: (CanvasArtwork?) -> Unit,
) {
  var canvasFetchInFlight by remember(mediaMetadata?.id) { mutableStateOf(false) }

  LaunchedEffect(mediaMetadata?.id, enableCanvas, isEpisode) {
    if (isEpisode || !enableCanvas) {
      onCanvasArtwork(null)
      return@LaunchedEffect
    }
    val item = mediaMetadata ?: return@LaunchedEffect

    CanvasArtworkPlaybackCache.get(item.id)?.let { cached ->
      onCanvasArtwork(cached)
      return@LaunchedEffect
    }

    if (canvasFetchInFlight) return@LaunchedEffect
    canvasFetchInFlight = true
    try {
      withContext(Dispatchers.IO) {
        try {
          val file = File(context.filesDir, "canvas_${item.id}.json")
          if (file.exists()) {
            val cached = Json.decodeFromString<echo.music.iad1tya.canvas.CanvasArtwork>(file.readText())
            CanvasArtworkPlaybackCache.put(item.id, cached)
            withContext(Dispatchers.Main) { onCanvasArtwork(cached) }
            return@withContext
          }
        } catch (e: Exception) {
          e.printStackTrace()
        }

        val storefront =
          Locale.getDefault().country.lowercase(Locale.ROOT).takeIf { it.length == 2 } ?: "us"
        val requestedTitle = item.title
        val requestedArtist = item.artists.joinToString { it.name }
        val requestedAlbum = item.album?.title ?: ""

        val s = normalizeCanvasSongTitle(requestedTitle)
        val a = normalizeCanvasArtistName(requestedArtist)

        val genuineCanvas =
          linkedSetOf(
              s to a,
              requestedTitle to a,
              s to requestedArtist,
              requestedTitle to requestedArtist,
            )
            .filter { (song, artist) -> song.isNotBlank() && artist.isNotBlank() }
            .firstNotNullOfOrNull { (song, artist) ->
              if (requestedAlbum.isNotBlank()) {
                AppleMusicCanvasProvider.getByAlbumArtist(
                    album = requestedAlbum,
                    artist = artist,
                    storefront = storefront,
                  )
                  ?.takeIf { !it.preferredAnimationUrl.isNullOrBlank() }
                  ?.let {
                    return@firstNotNullOfOrNull it
                  }
              }

              Spotify.getCanvasForSong(title = song, artist = artist)?.let { spotifyUrl ->
                return@firstNotNullOfOrNull CanvasArtwork(
                  name = song,
                  artist = artist,
                  animated = spotifyUrl,
                )
              }

              AppleMusicCanvasProvider.getBySongArtist(
                  song = song,
                  artist = artist,
                  album = requestedAlbum,
                  storefront = storefront,
                )
                ?.takeIf { !it.preferredAnimationUrl.isNullOrBlank() }
                ?: TidalCanvasProvider.getBySongArtist(
                    song = song,
                    artist = artist,
                    album = requestedAlbum,
                  )
                  ?.takeIf { !it.preferredAnimationUrl.isNullOrBlank() }
            }

        val validated = genuineCanvas?.let { artwork ->
          if (artwork.isYouTubeSnippet) return@let artwork
          val localArtists = splitAndNormalizeArtists(requestedArtist)
          val returnedArtists = splitAndNormalizeArtists(artwork.artist ?: "")
          val artistMatches =
            localArtists.isNotEmpty() &&
              returnedArtists.isNotEmpty() &&
              (localArtists.any { local ->
                returnedArtists.any { it.equals(local, ignoreCase = true) }
              })

          if (artistMatches) artwork else null
        }

        withContext(Dispatchers.Main) {
          onCanvasArtwork(validated)
          if (validated != null) {
            CanvasArtworkPlaybackCache.put(item.id, validated)
          }
        }
      }
    } finally {
      canvasFetchInFlight = false
    }
  }
}

@Composable
private fun CanvasPoolLifecycleEffects(
  context: android.content.Context,
  databaseProvider: androidx.media3.database.DatabaseProvider,
  canPoolCanvas: Boolean,
  allowCanvas: Boolean,
  isPlaying: Boolean,
  currentMediaId: String?,
  canvasArtwork: CanvasArtwork?,
  preloadedCanvasMap: Map<String, CanvasArtwork?>,
  prevMediaId: String?,
  nextMediaId: String?,
  canvasPlayerPool: CanvasPlayerPool,
  isPlayerSheetActive: Boolean,
  enableCanvas: Boolean,
  dataSaverEnabled: Boolean,
  isEpisode: Boolean,
) {
  val canvasAllowed = enableCanvas && !dataSaverEnabled && !isEpisode && allowCanvas

  // Eagerly prefetch the next track's Canvas video bytes (bounded 12 MB) into OfflineCanvasCache
  // so track transitions render frame 0 instantaneously with zero network wait.
  val nextArt = if (nextMediaId != null) preloadedCanvasMap[nextMediaId] else null
  val nextPrefetchUrl = nextArt?.animated?.takeIf { it.isNotBlank() } ?: nextArt?.videoUrl
  LaunchedEffect(nextPrefetchUrl, canvasAllowed) {
    if (!canvasAllowed || nextPrefetchUrl.isNullOrBlank()) return@LaunchedEffect
    if (echo.music.iad1tya.playback.OfflineCanvasCache.isCached(nextPrefetchUrl)) return@LaunchedEffect
    echo.music.iad1tya.playback.OfflineCanvasCache.prefetchCanvas(
      context = context,
      databaseProvider = databaseProvider,
      videoUrl = nextPrefetchUrl,
      okHttpClient = CanvasPlayerPool.sharedOkHttpClient,
    )
  }

  LaunchedEffect(
    canPoolCanvas,
    canvasAllowed,
    isPlaying,
    currentMediaId,
    canvasArtwork,
    preloadedCanvasMap,
    prevMediaId,
    nextMediaId,
  ) {
    if (!canvasAllowed) {
      canvasPlayerPool.releaseAll()
      return@LaunchedEffect
    }
    if (!canPoolCanvas) {
      // Keep the current track's player warm while minimized so re-expanding is instant.
      canvasPlayerPool.pauseAll()
      return@LaunchedEffect
    }
    val currId = currentMediaId
    val currArt = canvasArtwork ?: if (currId != null) preloadedCanvasMap[currId] else null
    if (currId != null && currArt != null) {
      val primaryOrFallback = currArt.animated?.takeIf { it.isNotBlank() } ?: currArt.videoUrl
      val isDiskCached = echo.music.iad1tya.playback.OfflineCanvasCache.isCached(primaryOrFallback)
      if (!isDiskCached) {
        kotlinx.coroutines.delay(120L)
      }
      // Prepare frame 0 even while paused so Spotify-style Canvas displays immediately.
      canvasPlayerPool.prepare(
        mediaId = currId,
        primaryUrl = currArt.animated,
        fallbackUrl = currArt.videoUrl,
        clipStartMs = currArt.clipStartMs,
        clipEndMs = currArt.clipEndMs,
        playWhenReady = isPlaying,
      )
    }
  }

  val canvasLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
  DisposableEffect(canvasLifecycleOwner, canvasPlayerPool) {
    val observer =
      androidx.lifecycle.LifecycleEventObserver { _, event ->
        when (event) {
          androidx.lifecycle.Lifecycle.Event.ON_STOP -> canvasPlayerPool.pauseAll()
          androidx.lifecycle.Lifecycle.Event.ON_START -> {
            if (isPlayerSheetActive && enableCanvas && !dataSaverEnabled && !isEpisode) {
              val activeIds = setOfNotNull(prevMediaId, currentMediaId, nextMediaId)
              canvasPlayerPool.resumeActive(
                mediaIds = activeIds,
                isPlayingCurrent = isPlaying,
                currentId = currentMediaId,
              )
            }
          }
          else -> Unit
        }
      }
    canvasLifecycleOwner.lifecycle.addObserver(observer)
    onDispose { canvasLifecycleOwner.lifecycle.removeObserver(observer) }
  }
}

@Composable
private fun PlayerMixNextLineLeaf(
  status: echo.music.iad1tya.playback.MusicService.MixStatus?,
  currentId: String?,
  positionProvider: () -> Long,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  echo.music.iad1tya.ui.component.MixNextLine(
    status = status,
    currentId = currentId,
    positionMs = positionProvider(),
    contentColor = contentColor,
    modifier = modifier,
  )
}

@Composable
private fun PlayerMixStatusLeaf(
  mixOn: Boolean,
  status: echo.music.iad1tya.playback.MusicService.MixStatus?,
  currentId: String?,
  positionProvider: () -> Long,
  contentColor: Color,
) {
  echo.music.iad1tya.ui.component.MixStatusPill(
    mixOn = mixOn,
    status = status,
    currentId = currentId,
    positionMs = positionProvider(),
    contentColor = contentColor,
  )
}

@Composable
private fun PlayerElapsedTextLeaf(
  positionProvider: () -> Long,
  style: androidx.compose.ui.text.TextStyle,
  color: Color,
  modifier: Modifier = Modifier,
) {
  Text(
    text = makeTimeString(positionProvider()),
    style = style,
    color = color,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier,
  )
}

@Composable
private fun PlayerChapterTimestampRowLeaf(
  positionProvider: () -> Long,
  durationProvider: () -> Long,
  chapters: List<echo.music.iad1tya.ui.player.podcast.PodcastChapterItem>,
  isNothing: Boolean,
  timerStyle: androidx.compose.ui.text.TextStyle,
  textColor: Color,
  chapterColor: Color,
  onChapterClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val livePosMs = positionProvider()
  val duration = durationProvider()
  val liveChapterIdx =
    echo.music.iad1tya.ui.player.podcast.findActiveChapterIndex(chapters, livePosMs)
  val liveChapterTitle = chapters.getOrNull(liveChapterIdx)?.title.orEmpty()
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier,
  ) {
    Text(text = makeTimeString(livePosMs), style = timerStyle, color = textColor, maxLines = 1)
    Spacer(Modifier.width(10.dp))
    Text(
      text = liveChapterTitle,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Medium,
      color = chapterColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Start,
      modifier =
        Modifier.weight(1f)
          .heightIn(min = 36.dp)
          .clip(RoundedCornerShape(4.dp))
          .clickable(onClick = onChapterClick)
          .padding(vertical = 8.dp),
    )
    Spacer(Modifier.width(10.dp))
    Text(
      text = if (duration == C.TIME_UNSET) "" else makeTimeString(duration),
      style = timerStyle,
      color = textColor,
      maxLines = 1,
    )
  }
}

@Composable
private fun PlayerNothingSeekbarLeaf(
  positionProvider: () -> Long,
  durationProvider: () -> Long,
  enabled: Boolean,
  onValueChange: (Float) -> Unit,
  onValueChangeFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val duration = durationProvider()
  NothingDottedSeekbar(
    value = positionProvider().toFloat(),
    valueRange = 0f..(if (duration == C.TIME_UNSET) 0f else duration.toFloat()),
    onValueChange = onValueChange,
    onValueChangeFinished = onValueChangeFinished,
    enabled = enabled,
    modifier = modifier,
  )
}

@Composable
private fun PlayerStandardSeekbarLeaf(
  positionProvider: () -> Long,
  durationProvider: () -> Long,
  enabled: Boolean,
  scrubHaptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
  colors: androidx.compose.material3.SliderColors,
  onScrub: (Long) -> Unit,
  onSeekCommit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var hitScrubEdge by remember { mutableStateOf(false) }
  val duration = durationProvider()
  val maxDur = if (duration == C.TIME_UNSET) 0f else duration.toFloat()
  Slider(
    value = positionProvider().toFloat(),
    valueRange = 0f..maxDur,
    onValueChange = {
      if (enabled) {
        val atEdge = maxDur > 0f && (it <= 0f || it >= maxDur)
        if (atEdge && !hitScrubEdge) {
          scrubHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
          hitScrubEdge = true
        } else if (!atEdge) {
          hitScrubEdge = false
        }
        onScrub(it.toLong())
      }
    },
    onValueChangeFinished = {
      hitScrubEdge = false
      onSeekCommit()
    },
    enabled = enabled,
    colors = colors,
    modifier = modifier,
  )
}

@Composable
private fun PlayerCustomTrackSeekbarLeaf(
  positionProvider: () -> Long,
  durationProvider: () -> Long,
  enabled: Boolean,
  interactionSource: MutableInteractionSource,
  scrubHaptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
  trackHeight: androidx.compose.ui.unit.Dp,
  thumbSize: androidx.compose.ui.unit.Dp,
  isEpisode: Boolean,
  chapters: List<echo.music.iad1tya.ui.player.podcast.PodcastChapterItem>,
  colors: androidx.compose.material3.SliderColors,
  onScrub: (Long) -> Unit,
  onSeekCommit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var hitScrubEdge by remember { mutableStateOf(false) }
  val duration = durationProvider()
  val maxDur = if (duration == C.TIME_UNSET) 0f else duration.toFloat()
  val chapterBreakFractions =
    remember(isEpisode, chapters, duration) {
      if (isEpisode && chapters.size > 1 && duration > 0L) {
        chapters.drop(1).map { (it.startMs.toFloat() / duration.toFloat()).coerceIn(0.01f, 0.99f) }
      } else {
        emptyList()
      }
    }
  Slider(
    value = positionProvider().toFloat(),
    valueRange = 0f..maxDur,
    onValueChange = {
      if (enabled) {
        val atEdge = maxDur > 0f && (it <= 0f || it >= maxDur)
        if (atEdge && !hitScrubEdge) {
          scrubHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
          hitScrubEdge = true
        } else if (!atEdge) {
          hitScrubEdge = false
        }
        onScrub(it.toLong())
      }
    },
    onValueChangeFinished = {
      hitScrubEdge = false
      onSeekCommit()
    },
    enabled = enabled,
    interactionSource = interactionSource,
    thumb = { Spacer(Modifier.size(0.dp)) },
    track = { sliderState ->
      PlayerSliderTrack(
        sliderState = sliderState,
        trackHeight = trackHeight,
        thumbRadius = thumbSize / 2f,
        thumbColor = Color.White,
        colors = colors,
        segmentBreakFractions = chapterBreakFractions,
      )
    },
    modifier = modifier,
  )
}

@Composable
private fun PlayerCaptionBandLeaf(
  videoState: echo.music.iad1tya.ui.player.podcast.PodcastVideoUiState,
  positionProvider: () -> Long,
) {
  val liveLine = videoState.activeCaptionAt(positionProvider())
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
  ) {
    Text(
      text = liveLine ?: "Captions on",
      color = Color.White.copy(alpha = if (liveLine != null) 0.94f else 0.45f),
      fontSize = 14.sp,
      lineHeight = 19.sp,
      fontWeight = FontWeight.Medium,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun PlayerLiveInlineLyricLeaf(
  rawLyrics: String?,
  positionProvider: () -> Long,
  useShadow: Boolean,
  horizontalPadding: androidx.compose.ui.unit.Dp,
  onClick: () -> Unit,
) {
  LiveInlineLyricLine(
    rawLyrics = rawLyrics,
    positionMs = positionProvider(),
    useShadow = useShadow,
    horizontalPadding = horizontalPadding,
    onClick = onClick,
  )
}

@Composable
private fun PlayerReadAlongCardLeaf(
  lines: List<echo.music.iad1tya.ui.player.podcast.PodcastTranscriptLine>,
  positionProvider: () -> Long,
  onShare: () -> Unit,
  onExpand: () -> Unit,
) {
  echo.music.iad1tya.ui.player.podcast.PodcastReadAlongCard(
    lines = lines,
    currentPositionMs = positionProvider(),
    onShare = onShare,
    onExpand = onExpand,
  )
}

@Composable
private fun PlayerChaptersPreviewCardLeaf(
  chapters: List<echo.music.iad1tya.ui.player.podcast.PodcastChapterItem>,
  positionProvider: () -> Long,
  onSeekTo: (Long) -> Unit,
  onShowAll: () -> Unit,
) {
  echo.music.iad1tya.ui.player.podcast.PodcastChaptersPreviewCard(
    chapters = chapters,
    currentPositionMs = positionProvider(),
    onSeekTo = onSeekTo,
    onShowAll = onShowAll,
  )
}

@Composable
private fun PlayerStickyMiniHeaderLeaf(
  positionProvider: () -> Long,
  durationProvider: () -> Long,
  visible: Boolean,
  title: String,
  artist: String,
  isLiked: Boolean,
  isPlaying: Boolean,
  backgroundColor: Color,
  contentColor: Color,
  onToggleLike: () -> Unit,
  onTogglePlay: () -> Unit,
  onTapHeader: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val durMs = durationProvider()
  val progressVal =
    if (durMs > 0L) (positionProvider().toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f
  SpotifyPlayerMiniHeader(
    visible = visible,
    title = title,
    artist = artist,
    isLiked = isLiked,
    isPlaying = isPlaying,
    progress = progressVal,
    backgroundColor = backgroundColor,
    contentColor = contentColor,
    onToggleLike = onToggleLike,
    onTogglePlay = onTogglePlay,
    onTapHeader = onTapHeader,
    modifier = modifier,
  )
}

@Composable
private fun SleepTimerCountdownText(
  playerConnection: echo.music.iad1tya.playback.PlayerConnection,
  isActive: Boolean,
  style: androidx.compose.ui.text.TextStyle,
  color: Color,
) {
  var timeLeftMs by remember { mutableLongStateOf(0L) }
  LaunchedEffect(isActive, playerConnection) {
    if (!isActive) return@LaunchedEffect
    while (isActive) {
      timeLeftMs =
        if (playerConnection.service.sleepTimer.pauseWhenSongEnd) {
          playerConnection.displayDuration - playerConnection.displayPosition
        } else {
          playerConnection.service.sleepTimer.triggerTime - System.currentTimeMillis()
        }
      delay(1000L)
    }
  }
  Text(
    text = makeTimeString(timeLeftMs.coerceAtLeast(0L)),
    style = style,
    color = color,
    maxLines = 1,
  )
}
