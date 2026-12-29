package echo.music.iad1tya.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.isRouteSelected
import echo.music.iad1tya.ui.screens.Screens
import echo.music.iad1tya.ui.theme.CadenceTokens
import kotlinx.coroutines.delay

/**
 * Exact Spotify Tablet side-by-side Floating Bottom Dock (Screenshots 3, 4 & 7).
 *
 * - Collapsed (Images 3 & 7): Left ~66% rounded Navigation Pill (Home · Search · Podcast · Library)
 *   + Right ~34% rounded MiniPlayer Pill ([44] Title/Artist [Devices] [✓] [⏸] + thin progress line).
 * - Split Mode (Image 4): When [showMiniPlayerPill] is false (Right Now-Playing Panel open),
 *   only the rounded Navigation Pill renders centered cleanly inside the Left ~66% main pane.
 *
 * Never composed on Compact phones (< 600.dp).
 */
@Composable
fun TabletFloatingBottomDock(
  navigationItems: List<Screens>,
  currentRoute: String?,
  onNavItemClick: (Screens, Boolean) -> Unit,
  onMiniPlayerClick: () -> Unit,
  onDevicesClick: () -> Unit,
  showMiniPlayerPill: Boolean,
  dockHeight: Dp = CadenceTokens.tabletNavPillHeight,
  pureBlack: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val playerConnection = LocalPlayerConnection.current
  val mediaMetadata by
    (playerConnection?.mediaMetadata ?: remember { kotlinx.coroutines.flow.MutableStateFlow(null) })
      .collectAsStateWithLifecycle()
  val hasActiveTrack = showMiniPlayerPill && mediaMetadata != null

  val pillSurface =
    if (pureBlack) Color(0xEB111111)
    else CadenceTokens.surfaceSheet.copy(alpha = 0.94f)
  val pillBorder = CadenceTokens.borderSubtle.copy(alpha = 0.45f)

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier
          .then(if (hasActiveTrack) Modifier.fillMaxWidth() else Modifier.widthIn(max = 560.dp).fillMaxWidth()),
    ) {
      // LEFT (~66%): Rounded Pill Navigation Bar (Home · Search · Podcast · Library)
      Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier
            .weight(if (hasActiveTrack) 0.66f else 1f)
            .height(dockHeight)
            .clip(RoundedCornerShape(24.dp))
            .background(pillSurface)
            .border(0.75.dp, pillBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 8.dp),
      ) {
        navigationItems.forEach { screen ->
          val isSelected =
            remember(currentRoute, screen.route, navigationItems) {
              isRouteSelected(currentRoute, screen.route, navigationItems)
            }
          val iconRes = if (isSelected) screen.iconIdActive else screen.iconIdInactive
          val tint = if (isSelected) Color.White else CadenceTokens.textSecondary
          val isCompactH = dockHeight < 56.dp

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier =
              Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(18.dp))
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { onNavItemClick(screen, isSelected) },
                ),
          ) {
            Icon(
              painter = painterResource(id = iconRes),
              contentDescription = stringResource(screen.titleId),
              tint = tint,
              modifier = Modifier.size(if (isCompactH) 22.dp else 24.dp),
            )
            if (!isCompactH) {
              Spacer(Modifier.height(2.dp))
              Text(
                text = stringResource(screen.titleId),
                color = tint,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // RIGHT (~34%): Separate Rounded Floating MiniPlayer Pill (Images 3 & 7)
      if (hasActiveTrack) {
        val meta = mediaMetadata!!
        TabletFloatingMiniPlayerPill(
          title = meta.title,
          artist = meta.artists.joinToString(", ") { it.name }.ifBlank { meta.album?.title.orEmpty() },
          thumbnailUrl = meta.thumbnailUrl,
          onClick = onMiniPlayerClick,
          onDevicesClick = onDevicesClick,
          dockHeight = dockHeight,
          surfaceColor = if (pureBlack) Color(0xF0141414) else CadenceTokens.surfaceElevated,
          borderColor = pillBorder,
          modifier = Modifier.weight(0.34f).widthIn(min = 250.dp, max = 420.dp),
        )
      }
    }
  }
}

@Composable
private fun TabletFloatingMiniPlayerPill(
  title: String,
  artist: String,
  thumbnailUrl: String?,
  onClick: () -> Unit,
  onDevicesClick: () -> Unit,
  dockHeight: Dp,
  surfaceColor: Color,
  borderColor: Color,
  modifier: Modifier = Modifier,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
  val isLiked = currentSong?.song?.liked == true
  val dockMeta by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val dockActiveQueue by playerConnection.service.activeQueue.collectAsStateWithLifecycle()
  val dockIsPodcastCtx =
    dockActiveQueue.playbackContext?.type ==
      echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PODCAST_SHOW
  val dockTarget =
    echo.music.iad1tya.save.classifyMediaTarget(
      metadata = dockMeta,
      durationMs = ((dockMeta?.duration ?: 0) * 1000L).coerceAtLeast(0L),
      isPodcastQueueContext = dockIsPodcastCtx,
    )
  val dockIsEpisode = dockTarget is echo.music.iad1tya.save.SaveTarget.PodcastEpisode
  val dockIsRadio = dockTarget is echo.music.iad1tya.save.SaveTarget.RadioStation
  val dockMediaId = dockMeta?.id.orEmpty()
  val dockEpSaved =
    echo.music.iad1tya.ui.menu.rememberIsEpisodeSavedInYourEpisodes(
      episodeId = dockMediaId,
      isEpisode = dockIsEpisode,
    )
  val dockRadioFavs by echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.favorites.collectAsStateWithLifecycle()
  val isDockSaved =
    if (dockIsEpisode) dockEpSaved
    else if (dockIsRadio) dockRadioFavs.any { it.mediaId == dockMediaId }
    else isLiked
  var progressFraction by remember(title, artist) { mutableFloatStateOf(0f) }

  LaunchedEffect(playerConnection, isPlaying, title) {
    while (true) {
      val p = playerConnection.player
      val d = p.duration
      progressFraction = if (d > 0L) (p.currentPosition.toFloat() / d).coerceIn(0f, 1f) else 0f
      delay(if (isPlaying) 400L else 1200L)
    }
  }

  val shape = RoundedCornerShape(16.dp)
  val artSize = if (dockHeight < 56.dp) 38.dp else 44.dp

  Box(
    modifier =
      modifier
        .height(dockHeight)
        .clip(shape)
        .background(surfaceColor)
        .border(0.75.dp, borderColor, shape)
        .clickable(onClick = onClick),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier =
        Modifier
          .fillMaxWidth()
          .fillMaxHeight()
          .padding(start = 9.dp, end = 4.dp),
    ) {
      AsyncImage(
        model = thumbnailUrl,
        contentDescription = title,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier
            .size(artSize)
            .clip(RoundedCornerShape(6.dp))
            .background(CadenceTokens.surfaceCard),
      )

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          color = Color.White,
          fontSize = 13.sp,
          lineHeight = 16.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.basicMarquee(iterations = 1),
        )
        if (artist.isNotBlank()) {
          Text(
            text = artist,
            color = CadenceTokens.textSecondary,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      IconButton(
        onClick = onDevicesClick,
        modifier = Modifier.size(34.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.cast),
          contentDescription = "Devices",
          tint = Color.White.copy(alpha = 0.85f),
          modifier = Modifier.size(19.dp),
        )
      }

      IconButton(
        onClick = { playerConnection.toggleLike() },
        modifier = Modifier.size(34.dp),
      ) {
        if (isDockSaved) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(20.dp).clip(CircleShape).background(CadenceTokens.positive),
          ) {
            Icon(
              painter = painterResource(R.drawable.check),
              contentDescription = if (dockIsEpisode) "Saved in Your Episodes" else "Saved",
              tint = Color.Black,
              modifier = Modifier.size(13.dp),
            )
          }
        } else {
          Icon(
            painter = painterResource(R.drawable.add_circle),
            contentDescription = if (dockIsEpisode) "Save to Your Episodes" else "Save",
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(20.dp),
          )
        }
      }

      IconButton(
        onClick = { playerConnection.togglePlayPause() },
        modifier = Modifier.size(36.dp),
      ) {
        Icon(
          painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
          contentDescription = if (isPlaying) "Pause" else "Play",
          tint = Color.White,
          modifier = Modifier.size(22.dp),
        )
      }
    }

    // Thin white progress bar along bottom edge of MiniPlayer pill (Images 3 & 7)
    Box(
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .height(2.dp)
          .background(Color.White.copy(alpha = 0.16f)),
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxHeight()
            .fillMaxWidth(progressFraction)
            .background(Color.White),
      )
    }
  }
}
