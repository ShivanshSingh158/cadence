package echo.music.iad1tya.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.makeTimeString
import kotlinx.coroutines.delay

/**
 * Exact Spotify Tablet Right Docked Now-Playing Panel matching Screenshot 4.
 *
 * Layout (~34% width, rounded 16.dp card with 8.dp gap from main pane):
 * - Header: [|<] Expand, [⌄] Collapse, context title, [⋮] Overflow
 * - Rounded square artwork
 * - Active subtitle/context line
 * - Dark pill [▶ Switch to video]
 * - Title + Artist | [×] Dislike/Skip + Green [✓] Like
 * - Full-width scrubber w/ elapsed / duration timestamps
 * - 5-button transport row (⇄, |◀, white circle ⏸/▶, ▶|, ↻)
 * - Utility row: Devices (left) · Share + Queue (right)
 * - Peeking colored Lyrics card CTA
 *
 * Never composed on Compact phones (< 600.dp) or when collapsed.
 */
@Composable
fun NowPlayingSidePanel(
  panelWidth: Dp,
  onExpandToFullPlayer: () -> Unit,
  onCollapseToMini: () -> Unit,
  onOpenQueue: () -> Unit,
  onOpenLyrics: () -> Unit,
  onDevicesClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
  pureBlack: Boolean = false,
  bottomInset: Dp = 0.dp,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val metadata = mediaMetadata ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
  val shuffleEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
  val repeatMode by playerConnection.repeatMode.collectAsStateWithLifecycle()
  val canSkipPrev by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()
  val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()
  val isLiked = currentSong?.song?.liked == true
  val sideActiveQueue by playerConnection.service.activeQueue.collectAsStateWithLifecycle()
  val sideIsPodcastCtx =
    sideActiveQueue.playbackContext?.type ==
      echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PODCAST_SHOW
  val sideTarget =
    echo.music.iad1tya.save.classifyMediaTarget(
      metadata = metadata,
      durationMs = (metadata.duration * 1000L).coerceAtLeast(0L),
      isPodcastQueueContext = sideIsPodcastCtx,
    )
  val sideIsEpisode = sideTarget is echo.music.iad1tya.save.SaveTarget.PodcastEpisode
  val sideIsRadio = sideTarget is echo.music.iad1tya.save.SaveTarget.RadioStation
  val sideEpSaved =
    echo.music.iad1tya.ui.menu.rememberIsEpisodeSavedInYourEpisodes(
      episodeId = metadata.id,
      isEpisode = sideIsEpisode,
    )
  val sideRadioFavs by echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.favorites.collectAsStateWithLifecycle()
  val isSideSaved =
    when {
      sideIsEpisode -> sideEpSaved
      sideIsRadio -> sideRadioFavs.any { it.mediaId == metadata.id }
      else -> isLiked
    }

  var positionMs by remember(metadata.id) { mutableLongStateOf(0L) }
  var durationMs by remember(metadata.id) {
    mutableLongStateOf((metadata.duration * 1000L).coerceAtLeast(0L))
  }
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(playerConnection, metadata.id, isPlaying) {
    while (true) {
      if (!isDragging) {
        val p = playerConnection.player
        positionMs = p.currentPosition.coerceAtLeast(0L)
        val d = p.duration
        if (d > 0L) durationMs = d
      }
      delay(if (isPlaying) 450L else 1400L)
    }
  }

  val artistsText =
    remember(metadata.artists) {
      metadata.artists.joinToString(", ") { it.name }.ifBlank { metadata.album?.title.orEmpty() }
    }
  val contextLabel = metadata.album?.title?.takeIf { it.isNotBlank() } ?: "Now playing"

  val panelBg =
    if (pureBlack) {
      Brush.verticalGradient(listOf(Color(0xFF1A1E24), Color(0xFF0A0A0A)))
    } else {
      Brush.verticalGradient(listOf(Color(0xFF283038), CadenceTokens.surfaceCard))
    }

  Box(
    modifier =
      modifier
        .width(panelWidth + 8.dp)
        .fillMaxHeight()
        .background(if (pureBlack) Color.Black else CadenceTokens.canvas)
        .statusBarsPadding()
        .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = bottomInset + 8.dp),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .fillMaxHeight()
          .clip(RoundedCornerShape(16.dp))
          .background(panelBg)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
      // 1. Header Row: [|<] Expand | [⌄] Collapse | context | [⋮]
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(44.dp),
      ) {
        IconButton(onClick = onExpandToFullPlayer, modifier = Modifier.size(34.dp)) {
          SpotifySplitToggleIcon(isPanelOpen = true, tint = Color.White, size = 18.dp)
        }
        IconButton(onClick = onCollapseToMini, modifier = Modifier.size(34.dp)) {
          Icon(
            painter = painterResource(R.drawable.expand_more),
            contentDescription = "Collapse to mini player",
            tint = Color.White,
            modifier = Modifier.size(22.dp),
          )
        }
        Text(
          text = contextLabel,
          color = Color.White.copy(alpha = 0.88f),
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
          textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        IconButton(onClick = onMoreClick, modifier = Modifier.size(34.dp)) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = "More options",
            tint = Color.White,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      Spacer(Modifier.height(8.dp))

      // 2. Centered Rounded Square Artwork
      AsyncImage(
        model = metadata.thumbnailUrl,
        contentDescription = metadata.title,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(CadenceTokens.surfaceElevated)
            .clickable(onClick = onExpandToFullPlayer),
      )

      Spacer(Modifier.height(14.dp))

      // 3. Switch to video pill (opens fullscreen player video mode cleanly)
      Surface(
        color = Color.Black.copy(alpha = 0.45f),
        shape = RoundedCornerShape(999.dp),
        modifier =
          Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onExpandToFullPlayer),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = 12.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_smart_display),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = "Switch to video",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      Spacer(Modifier.height(12.dp))

      // 4. Title / Artist + [×] Dislike/Skip + Green [✓] Like
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(
            text = metadata.title,
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.basicMarquee(iterations = 1),
          )
          if (artistsText.isNotBlank()) {
            Text(
              text = artistsText,
              color = Color.White.copy(alpha = 0.72f),
              fontSize = 13.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        IconButton(
          onClick = { playerConnection.seekToNext() },
          modifier = Modifier.size(36.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.close),
            contentDescription = "Skip",
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp),
          )
        }
        IconButton(
          onClick = { playerConnection.toggleLike() },
          modifier = Modifier.size(36.dp),
        ) {
          if (isSideSaved) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size(24.dp).clip(CircleShape).background(CadenceTokens.positive),
            ) {
              Icon(
                painter = painterResource(R.drawable.check),
                contentDescription = if (sideIsEpisode) "Saved in Your Episodes" else "Saved",
                tint = Color.Black,
                modifier = Modifier.size(15.dp),
              )
            }
          } else {
            Icon(
              painter = painterResource(R.drawable.add_circle),
              contentDescription = if (sideIsEpisode) "Save to Your Episodes" else "Save",
              tint = Color.White.copy(alpha = 0.88f),
              modifier = Modifier.size(24.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(6.dp))

      // 5. Thin Scrubber + Tabular Timestamps
      val safeDuration = durationMs.coerceAtLeast(1L)
      val displayFraction =
        if (isDragging) dragFraction else (positionMs.toFloat() / safeDuration).coerceIn(0f, 1f)
      val displayPosMs = if (isDragging) (dragFraction * safeDuration).toLong() else positionMs

      Slider(
        value = displayFraction,
        onValueChange = {
          isDragging = true
          dragFraction = it
        },
        onValueChangeFinished = {
          val target = (dragFraction * safeDuration).toLong()
          positionMs = target
          playerConnection.seekTo(target)
          isDragging = false
        },
        colors =
          SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = Color.White,
            inactiveTrackColor = Color.White.copy(alpha = 0.24f),
          ),
        modifier = Modifier.fillMaxWidth().height(20.dp),
      )
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = makeTimeString(displayPosMs),
          style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
          color = Color.White.copy(alpha = 0.68f),
          fontSize = 11.sp,
        )
        Text(
          text = makeTimeString(durationMs),
          style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
          color = Color.White.copy(alpha = 0.68f),
          fontSize = 11.sp,
        )
      }

      Spacer(Modifier.height(10.dp))

      // 6. 5-Button Transport Row
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        IconButton(
          onClick = { playerConnection.player.shuffleModeEnabled = !shuffleEnabled },
          modifier = Modifier.size(38.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.shuffle),
            contentDescription = "Shuffle",
            tint = if (shuffleEnabled) CadenceTokens.spotifyBrand else Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(20.dp),
          )
        }
        IconButton(
          onClick = { playerConnection.seekToPrevious() },
          enabled = canSkipPrev,
          modifier = Modifier.size(40.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.skip_previous),
            contentDescription = "Previous",
            tint = if (canSkipPrev) Color.White else Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size(26.dp),
          )
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier
              .size(54.dp)
              .clip(CircleShape)
              .background(Color.White)
              .clickable { playerConnection.togglePlayPause() },
        ) {
          Icon(
            painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = Color.Black,
            modifier = Modifier.size(28.dp),
          )
        }
        IconButton(
          onClick = { playerConnection.seekToNext() },
          enabled = canSkipNext,
          modifier = Modifier.size(40.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.skip_next),
            contentDescription = "Next",
            tint = if (canSkipNext) Color.White else Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size(26.dp),
          )
        }
        IconButton(
          onClick = {
            val next =
              when (repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
              }
            playerConnection.player.repeatMode = next
          },
          modifier = Modifier.size(38.dp),
        ) {
          Icon(
            painter =
              painterResource(
                if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one
                else R.drawable.repeat,
              ),
            contentDescription = "Repeat",
            tint = if (repeatMode != Player.REPEAT_MODE_OFF) CadenceTokens.spotifyBrand else Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(20.dp),
          )
        }
      }

      Spacer(Modifier.height(10.dp))

      // 7. Utility Row: Devices (left) · Share + Queue (right)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        IconButton(onClick = onDevicesClick, modifier = Modifier.size(36.dp)) {
          Icon(
            painter = painterResource(R.drawable.cast),
            contentDescription = "Devices",
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(20.dp),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(onClick = onMoreClick, modifier = Modifier.size(36.dp)) {
            Icon(
              painter = painterResource(R.drawable.share),
              contentDescription = "Share",
              tint = Color.White.copy(alpha = 0.85f),
              modifier = Modifier.size(19.dp),
            )
          }
          IconButton(onClick = onOpenQueue, modifier = Modifier.size(36.dp)) {
            Icon(
              painter = painterResource(R.drawable.queue_music),
              contentDescription = "Queue",
              tint = Color.White.copy(alpha = 0.85f),
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(12.dp))

      // 8. Peeking Lyrics Card CTA (Image 4 bottom)
      Surface(
        color = Color(0xFF1A437A),
        shape = RoundedCornerShape(14.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenLyrics),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Lyrics",
              color = Color.White,
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Open",
              color = Color.White.copy(alpha = 0.85f),
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Spacer(Modifier.height(8.dp))
          Text(
            text = "Tap to view full synced lyrics",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      Spacer(Modifier.height(12.dp))
    }
  }
}
