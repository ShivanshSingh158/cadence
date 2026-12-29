package echo.music.iad1tya.ui.component.musicflow

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import echo.music.iad1tya.R
import echo.music.iad1tya.canvas.CanvasArtwork
import echo.music.iad1tya.lyrics.LyricsUtils.findCurrentLineIndex
import echo.music.iad1tya.lyrics.LyricsUtils.parseLyrics
import echo.music.iad1tya.musicflow.MusicFlowArtistMeta
import echo.music.iad1tya.musicflow.MusicFlowItem
import echo.music.iad1tya.ui.component.shimmer.TextPlaceholder
import androidx.media3.exoplayer.ExoPlayer
import echo.music.iad1tya.ui.player.CanvasPooledTextureView
import echo.music.iad1tya.ui.screens.home.ExplicitBadge
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.utils.resize
import kotlinx.coroutines.delay

data class MusicFlowPageActions(
  val onTogglePlay: () -> Unit,
  val onPlayFullSong: () -> Unit = {},
  val onLike: () -> Unit,
  val onAddToPlaylist: () -> Unit,
  val onLyrics: () -> Unit,
  val onShare: () -> Unit,
  val onDownload: () -> Unit,
  val onMore: () -> Unit,
  val onArtist: (String) -> Unit,
  val onOpenArtistsSheet: () -> Unit = {},
  val onToggleFollowPrimary: (artistId: String, artistName: String) -> Unit = { _, _ -> },
  val onSeek: (Float) -> Unit,
  val onPrevious: () -> Unit = {},
  val onNext: () -> Unit = {},
)

private val SYNCED_FLOW_LYRIC_REGEX = Regex("""\[\d{1,2}:\d{2}([.:]\d{1,3})?]""")

@Composable
fun MusicFlowPage(
  item: MusicFlowItem,
  isCurrentPlayback: Boolean,
  isActivePage: Boolean = isCurrentPlayback,
  isCanvasPlaying: Boolean = isActivePage,
  isPlaying: Boolean,
  isLiked: Boolean,
  downloadState: Int?,
  showCanvas: Boolean,
  canvasArtwork: CanvasArtwork? = null,
  pooledCanvasPlayer: ExoPlayer? = null,
  isPooledCanvasReady: Boolean = false,
  topCornerRadiusDp: Float = 20f,
  artistMetaMap: Map<String, MusicFlowArtistMeta> = emptyMap(),
  isPrimaryArtistFollowed: Boolean = false,
  lyricsAvailable: Boolean,
  showLyrics: Boolean,
  lyricsText: String?,
  progress: () -> Float,
  position: () -> Long,
  duration: () -> Long,
  actions: MusicFlowPageActions,
  modifier: Modifier = Modifier,
) {
  val song = item.song
  val artists = remember(song) { song.artists.distinctBy { it.id ?: it.name.lowercase() } }
  val artistName = remember(song) { song.artists.joinToString(", ") { it.name } }
  val primaryArtist = artists.firstOrNull()
  val primaryArtistId = primaryArtist?.id?.takeIf { it.isNotBlank() }
  val primaryArtistName = primaryArtist?.name.orEmpty()
  val currentActions by rememberUpdatedState(actions)
  val currentlyLiked by rememberUpdatedState(isLiked)
  val playPauseLabel = stringResource(if (isPlaying) R.string.pause else R.string.play)

  val canvasAlpha by
    animateFloatAsState(
      targetValue = if (pooledCanvasPlayer != null && isPooledCanvasReady && showCanvas) 1f else 0f,
      animationSpec = tween(durationMillis = 280),
      label = "CanvasCrossfadeAlpha",
    )

  var showPlayPauseFlash by remember(song.id) { mutableStateOf(false) }
  LaunchedEffect(showPlayPauseFlash) {
    if (showPlayPauseFlash) {
      delay(900)
      showPlayPauseFlash = false
    }
  }

  var showHeartBurst by remember { mutableStateOf(false) }
  val heartScale by
    animateFloatAsState(
      targetValue = if (showHeartBurst) 1.25f else 0f,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
      finishedListener = { if (it > 0f) showHeartBurst = false },
      label = "HeartBurstScale",
    )

  val showCenterControl = isCurrentPlayback && (!isPlaying || showPlayPauseFlash)

  val pageShape =
    remember(topCornerRadiusDp) {
      RoundedCornerShape(
        topStart = topCornerRadiusDp.dp,
        topEnd = topCornerRadiusDp.dp,
        bottomStart = 20.dp,
        bottomEnd = 20.dp,
      )
    }

  Box(
    modifier =
      modifier.fillMaxSize().clip(pageShape).background(Color.Black).pointerInput(Unit) {
        detectTapGestures(
          onTap = {
            currentActions.onTogglePlay()
            showPlayPauseFlash = true
          },
          onDoubleTap = {
            if (!currentlyLiked) currentActions.onLike()
            showHeartBurst = true
          },
          onLongPress = { currentActions.onMore() },
        )
      },
  ) {
    // 1. Full-bleed edge-to-edge album art / Canvas video on phones; centered portrait card on tablets/landscape
    val mfLayout = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current
    val mediaMod =
      if (mfLayout.isCompactPhone) {
        Modifier.fillMaxSize()
      } else {
        Modifier.align(Alignment.Center)
          .fillMaxHeight()
          .widthIn(max = 440.dp)
          .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
          .clip(RoundedCornerShape(20.dp))
      }
    if (!mfLayout.isCompactPhone) {
      AsyncImage(
        model = song.thumbnail.resize(256, 256),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.28f },
      )
    }
    Box(modifier = mediaMod) {
      AsyncImage(
        model = song.thumbnail.resize(1080, 1080),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )

      if (showCanvas && isCanvasPlaying && pooledCanvasPlayer != null) {
        CanvasPooledTextureView(
          exoPlayer = pooledCanvasPlayer,
          isReady = isPooledCanvasReady,
          modifier = Modifier.fillMaxSize().graphicsLayer { alpha = canvasAlpha },
        )
      }
    }

    // 2. Auto-hiding center Play/Pause indicator (visible when paused or briefly after tap)
    AnimatedVisibility(
      visible = showCenterControl,
      enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.85f, animationSpec = tween(150)),
      exit = fadeOut(tween(240)) + scaleOut(targetScale = 0.9f, animationSpec = tween(240)),
      modifier = Modifier.align(Alignment.Center),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(64.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {
                currentActions.onTogglePlay()
                showPlayPauseFlash = true
              },
            ),
      ) {
        Icon(
          painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
          contentDescription = playPauseLabel,
          tint = Color.White,
          modifier =
            Modifier.size(32.dp).then(if (!isPlaying) Modifier.offset(x = 2.dp) else Modifier),
        )
      }
    }

    // 3. Double-tap heart burst
    if (showHeartBurst || heartScale > 0.05f) {
      Icon(
        painter = painterResource(R.drawable.favorite),
        contentDescription = null,
        tint = CadenceTokens.positive,
        modifier =
          Modifier.align(Alignment.Center).size(88.dp).graphicsLayer {
            scaleX = heartScale
            scaleY = heartScale
            alpha = (heartScale / 1.25f).coerceIn(0f, 1f)
          },
      )
    }

    // 4. Spotify-style clean bottom overlay (NO hashtags):
    //    Optional live lyric line -> Creator/Follow row + Share/3-dot column -> Floating Track Card -> hairline bar
    Column(
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .fillMaxWidth()
          .background(
            Brush.verticalGradient(
              0f to Color.Transparent,
              0.24f to Color.Black.copy(alpha = 0.40f),
              0.62f to Color.Black.copy(alpha = 0.82f),
              1f to Color.Black.copy(alpha = 0.96f),
            ),
          )
          .padding(top = 48.dp, bottom = 12.dp),
    ) {
      if (showLyrics && lyricsAvailable && !lyricsText.isNullOrBlank()) {
        BottomLiveLyricLine(
          lyricsText = lyricsText,
          position = position,
          onClick = actions.onLyrics,
        )
      }

      // Creator row (left) + Share & 3-dot column (right) — zero hashtags
      Row(
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, bottom = 10.dp),
      ) {
        // Left: overlapping avatars (+N) + primary artist name + Follow pill
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f).padding(end = 10.dp),
        ) {
          val avatarClickAction: () -> Unit = { actions.onOpenArtistsSheet() }
          val extraCount = (artists.size - 1).coerceAtLeast(0)
          val firstAvatarUrl = primaryArtistId?.let { artistMetaMap[it]?.avatarUrl }
          val secondAvatarUrl = artists.getOrNull(1)?.id?.let { artistMetaMap[it]?.avatarUrl }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.clip(CircleShape)
                .clickable(role = Role.Button, onClick = avatarClickAction)
                .padding(end = 8.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(32.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.18f))
                  .border(1.dp, Color.Black.copy(alpha = 0.6f), CircleShape),
            ) {
              if (!firstAvatarUrl.isNullOrBlank()) {
                AsyncImage(
                  model = firstAvatarUrl,
                  contentDescription = primaryArtistName,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.size(32.dp).clip(CircleShape),
                )
              } else {
                Text(
                  text = primaryArtistName.firstOrNull()?.uppercase() ?: "?",
                  color = Color.White,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
            if (extraCount > 0) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.offset(x = (-10).dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2A2A2A))
                    .border(1.dp, Color.Black.copy(alpha = 0.7f), CircleShape),
              ) {
                if (!secondAvatarUrl.isNullOrBlank() && extraCount == 1) {
                  AsyncImage(
                    model = secondAvatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(32.dp).clip(CircleShape),
                  )
                } else {
                  Text(
                    text = "+$extraCount",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }

          val nameClickAction: () -> Unit = {
            if (artists.size > 1 || primaryArtistId == null) actions.onOpenArtistsSheet()
            else actions.onArtist(primaryArtistId)
          }
          Text(
            text = primaryArtistName,
            color = Color.White,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
              Modifier.weight(1f, fill = false)
                .clip(RoundedCornerShape(6.dp))
                .clickable(role = Role.Button, onClick = nameClickAction)
                .padding(vertical = 4.dp),
          )

          if (primaryArtistId != null) {
            Spacer(Modifier.width(8.dp))
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.clip(CircleShape)
                  .background(
                    if (isPrimaryArtistFollowed) CadenceTokens.positive.copy(alpha = 0.22f)
                    else Color.Black.copy(alpha = 0.35f),
                  )
                  .border(
                    width = 1.dp,
                    color =
                      if (isPrimaryArtistFollowed) CadenceTokens.positive
                      else Color.White.copy(alpha = 0.70f),
                    shape = CircleShape,
                  )
                  .clickable(role = Role.Button) {
                    actions.onToggleFollowPrimary(primaryArtistId, primaryArtistName)
                  }
                  .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
              Text(
                text = stringResource(if (isPrimaryArtistFollowed) R.string.following else R.string.follow),
                color = if (isPrimaryArtistFollowed) CadenceTokens.positive else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
              )
            }
          }
        }

        // Right column: Share + 3-dots
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          val shareLabel = stringResource(R.string.share)
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = shareLabel, onClick = actions.onShare)
                .semantics { contentDescription = shareLabel },
          ) {
            Icon(
              painter = painterResource(R.drawable.share),
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }

          val moreLabel = stringResource(R.string.more_options)
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = moreLabel, onClick = actions.onMore)
                .semantics { contentDescription = moreLabel },
          ) {
            Icon(
              painter = painterResource(R.drawable.more_vert),
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

      // Floating rounded bottom track card (tap artwork/title/artist -> FULL song at 0:00 in Main Player;
      // '+' -> instant Like / long-press Add to Playlist)
      val playFullSongLabel = stringResource(R.string.music_flow_play_full_song_cd)
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.13f),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clickable(
                role = Role.Button,
                onClickLabel = playFullSongLabel,
                onClick = { currentActions.onPlayFullSong() },
              )
              .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        ) {
          AsyncImage(
            model = song.thumbnail.resize(160, 160),
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.size(46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.10f)),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = song.title,
              color = Color.White,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              modifier =
                Modifier.fillMaxWidth().basicMarquee(initialDelayMillis = 1500, velocity = 30.dp),
            )
            Spacer(Modifier.height(2.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              if (song.explicit) {
                ExplicitBadge(
                  containerColor = Color.White.copy(alpha = 0.24f),
                  contentColor = Color.White,
                )
              }
              Text(
                text = artistName,
                color = Color.White.copy(alpha = 0.74f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Spacer(Modifier.width(4.dp))
          val addLabel =
            if (isLiked) stringResource(R.string.add_to_playlist)
            else "Like"
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .combinedClickable(
                  role = Role.Button,
                  // Locked A1 contract: unsaved 1-tap = instant Like; checked 1-tap / long-press = Save to... sheet
                  onClick = if (isLiked) actions.onAddToPlaylist else actions.onLike,
                  onLongClick = actions.onAddToPlaylist,
                )
                .semantics { contentDescription = addLabel },
          ) {
            if (isLiked) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(26.dp).clip(CircleShape).background(CadenceTokens.positive),
              ) {
                Icon(
                  painter = painterResource(R.drawable.check),
                  contentDescription = null,
                  tint = Color.Black,
                  modifier = Modifier.size(16.dp),
                )
              }
            } else {
              Icon(
                painter = painterResource(R.drawable.ic_player_add_circle),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(26.dp),
              )
            }
          }
        }
      }

      // Hairline 2.dp playback progress bar flush along bottom edge
      val currentProgress = if (isCurrentPlayback) progress().coerceIn(0f, 1f) else 0f
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(2.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.18f)),
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth(fraction = currentProgress)
              .height(2.dp)
              .clip(CircleShape)
              .background(Color.White),
        )
      }
    }
  }
}

@Composable
private fun BottomLiveLyricLine(
  lyricsText: String,
  position: () -> Long,
  onClick: () -> Unit,
) {
  val trimmed = remember(lyricsText) { lyricsText.trim() }
  val isSynced =
    remember(trimmed) {
      trimmed.startsWith("[") && SYNCED_FLOW_LYRIC_REGEX.containsMatchIn(trimmed)
    }
  val parsedLines =
    remember(trimmed, isSynced) {
      if (!isSynced) emptyList() else parseLyrics(trimmed).filter { it.text.isNotBlank() }
    }
  if (parsedLines.size < 2) return

  val pos = position()
  val activeIndex = remember(parsedLines, pos) { findCurrentLineIndex(parsedLines, pos) }
  val activeLine = parsedLines.getOrNull(activeIndex)?.text?.trim().orEmpty()
  if (activeLine.isEmpty()) return

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 10.dp)
        .animateContentSize(animationSpec = tween(220))
        .clip(RoundedCornerShape(8.dp))
        .clickable(role = Role.Button, onClick = onClick),
  ) {
    AnimatedContent(
      targetState = activeLine,
      transitionSpec = {
        (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 3 })
          .togetherWith(fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 })
          .using(SizeTransform(clip = true))
      },
      label = "BottomLiveLyricLine",
    ) { line ->
      Text(
        text = line,
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 20.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            shadow =
              Shadow(
                color = Color.Black.copy(alpha = 0.65f),
                offset = Offset(0f, 1.5f),
                blurRadius = 6f,
              ),
          ),
      )
    }
  }
}

@Composable
fun MusicFlowPagePlaceholder(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier.fillMaxSize().background(Color.Black),
    contentAlignment = Alignment.BottomCenter,
  ) {
    val pulse = echo.music.iad1tya.ui.component.rememberCadenceSkeletonPulse()
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .graphicsLayer { alpha = pulse.value },
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 14.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            TextPlaceholder(
              height = 24.dp,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(0.68f),
            )
            Spacer(Modifier.height(8.dp))
            TextPlaceholder(
              height = 14.dp,
              shape = RoundedCornerShape(7.dp),
              modifier = Modifier.fillMaxWidth(0.42f),
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) {
              Box(
                modifier =
                  Modifier.size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
              )
            }
          }
        }
        Spacer(Modifier.height(14.dp))
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(2.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.14f)),
        )
      }
    }
  }
}
