package echo.music.iad1tya.ui.screens.playlist

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AppBarHeight
import echo.music.iad1tya.ui.component.CadenceGridShimmer
import echo.music.iad1tya.ui.component.OnlineBlur
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.NavController
import echo.music.iad1tya.ui.utils.safeNavigate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import echo.music.iad1tya.ui.theme.CadenceMotion
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import java.text.NumberFormat
import java.util.Locale

/**
 * Shared Spotify-clean playlist hero header matching `OnlinePlaylistScreen` ("Archive mix").
 *
 * Layout:
 * - Ambient [OnlineBlur] artwork backdrop extending under the status bar & transparent TopAppBar
 * - Centered rounded-8dp cover art (212dp phone / 256dp tablet), or custom [coverContent]
 * - Left-aligned bold title + optional explicit icon + single quiet meta line
 * - Single action row: compact [leftActions] on the left; Shuffle + circular Play/Pause on the right
 */
@Composable
fun PlaylistHeroHeader(
  title: String,
  metaText: String,
  coverUrl: String?,
  onPlayClick: () -> Unit,
  onShuffleClick: (() -> Unit)? = null,
  isPlaying: Boolean = false,
  isExplicit: Boolean = false,
  playEnabled: Boolean = true,
  coverContent: (@Composable BoxScope.() -> Unit)? = null,
  metaContent: (@Composable ColumnScope.() -> Unit)? = null,
  leftActions: @Composable RowScope.() -> Unit = {},
  scrollFractionProvider: (() -> Float)? = null,
  modifier: Modifier = Modifier,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val context = LocalContext.current
  val density = LocalDensity.current
  val systemBarsTopPadding = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
  val headerOffset = with(density) { -(systemBarsTopPadding + AppBarHeight).roundToPx() }
  val coverShape = RoundedCornerShape(8.dp)
  val coverSize = if (echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current > 600.dp) 256.dp else 212.dp
  val playInteraction = remember { MutableInteractionSource() }

  Box(modifier = modifier.fillMaxWidth().clipToBounds()) {
    OnlineBlur(
      thumbnailUrl = coverUrl,
      modifier = Modifier.matchParentSize().offset { IntOffset(0, headerOffset) },
    )

    Column(
      modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
      horizontalAlignment = Alignment.Start,
    ) {
      Spacer(Modifier.height(10.dp))

      Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(coverSize)
              .let { base ->
                if (scrollFractionProvider != null) {
                  base.graphicsLayer {
                    val fraction = scrollFractionProvider().coerceIn(0f, 1f)
                    val scale = 1f - (0.14f * fraction)
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - (0.85f * fraction)
                    translationY = fraction * size.height * 0.18f
                  }
                } else base
              }
              .clip(coverShape)
              .background(
                if (isNothing) nothingTokens.surface1
                else MaterialTheme.colorScheme.surfaceContainer,
              )
              .then(
                if (isNothing) {
                  Modifier.border(1.dp, nothingTokens.border, coverShape)
                } else {
                  Modifier.border(0.75.dp, Color.White.copy(alpha = 0.08f), coverShape)
                },
              ),
        ) {
          if (coverContent != null) {
            coverContent()
          } else if (title.equals("Liked Songs", ignoreCase = true)) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                      listOf(Color(0xFF5340FF), Color(0xFFB39DFF), Color(0xFFD7E9F7)),
                    ),
                  ),
            ) {
              Icon(
                painter = painterResource(R.drawable.favorite),
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(64.dp),
              )
            }
          } else {
            Icon(
              painter = painterResource(R.drawable.music_note),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
              modifier = Modifier.size(48.dp),
            )
            if (!coverUrl.isNullOrBlank()) {
              AsyncImage(
                model = ImageRequest.Builder(context).data(coverUrl).build(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
        }
      }

      Spacer(Modifier.height(18.dp))

      Text(
        text = if (isNothing) title.uppercase() else title,
        style =
          if (isNothing) NothingTextStyles.screenTitle
          else MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        color = if (isNothing) nothingTokens.textPrimary else CadenceTokens.textPrimary,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      )

      if (metaContent != null) {
        Spacer(Modifier.height(6.dp))
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          content = metaContent,
        )
      } else if (metaText.isNotBlank()) {
        Spacer(Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (isExplicit) {
            echo.music.iad1tya.ui.component.Icon.Explicit(
              tint = CadenceTokens.textSecondary,
            )
          }
          Text(
            text = if (isNothing) metaText.uppercase() else metaText,
            style =
              if (isNothing) NothingTextStyles.monoIndex
              else MaterialTheme.typography.bodyMedium,
            color = CadenceTokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(Modifier.height(12.dp))

      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          content = leftActions,
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (onShuffleClick != null) {
            IconButton(
              enabled = playEnabled,
              onClick = onShuffleClick,
            ) {
              Icon(
                painter = painterResource(R.drawable.shuffle),
                contentDescription = stringResource(R.string.shuffle_content_desc),
                tint =
                  if (playEnabled) CadenceTokens.textPrimary
                  else CadenceTokens.textPrimary.copy(alpha = 0.4f),
                modifier = Modifier.size(23.dp),
              )
            }
          }

          Surface(
            enabled = playEnabled,
            onClick = onPlayClick,
            interactionSource = playInteraction,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier =
              Modifier.size(52.dp).cadencePressScale(playInteraction, pressedScale = 0.94f),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
              Icon(
                painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(26.dp),
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Extracts the dominant color from [coverUrl] off the main thread so sticky TopAppBars
 * across all playlist screens smoothly match the cover art gradient when scrolled.
 */
@Composable
fun rememberPlaylistTopBarTint(coverUrl: String?): Color? {
  val context = androidx.compose.ui.platform.LocalContext.current
  val tintState = androidx.compose.runtime.remember(coverUrl) {
    androidx.compose.runtime.mutableStateOf<Color?>(null)
  }
  androidx.compose.runtime.LaunchedEffect(coverUrl) {
    if (coverUrl.isNullOrBlank()) {
      tintState.value = null
      return@LaunchedEffect
    }
    tintState.value =
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val entry =
          echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getOrExtract(
            context = context,
            url = coverUrl,
            fallbackColor = Color(0xFF1A1A1A),
          )
        entry?.let {
          echo.music.iad1tya.ui.theme.PlayerColorExtractor.clampForWhiteTextContrast(
            it.dominantColor,
            maxLuminance = 0.18f,
          )
        }
      }
  }
  return tintState.value
}

/**
 * Shared primary-token sticky Play/Pause pill displayed inside playlist TopAppBars when scrolled.
 */
@Composable
fun StickyPlaylistPlayButton(
  visible: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  androidx.compose.animation.AnimatedVisibility(
    visible = visible,
    enter =
      androidx.compose.animation.fadeIn(
        androidx.compose.animation.core.tween(CadenceMotion.TabScaleMs, easing = CadenceMotion.StandardEase),
      ) +
        androidx.compose.animation.scaleIn(
          initialScale = 0.88f,
          animationSpec = androidx.compose.animation.core.tween(CadenceMotion.TabScaleMs, easing = CadenceMotion.IosPushEasing),
        ),
    exit =
      androidx.compose.animation.fadeOut(
        androidx.compose.animation.core.tween(CadenceMotion.TabFadeOutMs, easing = CadenceMotion.StandardEase),
      ) +
        androidx.compose.animation.scaleOut(
          targetScale = 0.88f,
          animationSpec = androidx.compose.animation.core.tween(CadenceMotion.TabFadeOutMs, easing = CadenceMotion.IosPopEasing),
        ),
    modifier = modifier,
  ) {
    androidx.compose.material3.IconButton(
      onClick = onClick,
      modifier = Modifier.padding(end = 2.dp).size(48.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(38.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
      ) {
        Icon(
          painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
          contentDescription = if (isPlaying) "Pause" else "Play",
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

/**
 * Subtle translucent dark pill behind TopAppBar icons ONLY when floating over cover art.
 * Smoothly fades away as [scrollFraction] approaches 1f.
 */
fun Modifier.playlistTopBarIconPill(scrollFraction: Float): Modifier {
  val alpha = (1f - scrollFraction.coerceIn(0f, 1f)) * 0.35f
  return this
    .clip(CircleShape)
    .background(Color.Black.copy(alpha = alpha), CircleShape)
}

/**
 * Formats a duration in milliseconds into compact human-readable form:
 * - "2h 37m", "2h", "42m", "<1m" (for short non-zero listening times), or "" when <= 0.
 */
fun formatDurationCompact(durationMs: Long, showUnderMinute: Boolean = false): String {
  if (durationMs <= 0L) return ""
  val totalMinutes = durationMs / 60_000L
  val hours = totalMinutes / 60L
  val minutes = totalMinutes % 60L
  return when {
    hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
    hours > 0L -> "${hours}h"
    minutes > 0L -> "${minutes}m"
    showUnderMinute -> "<1m"
    else -> ""
  }
}

/**
 * Formats playlist count and duration cleanly:
 * - "1 song", "35 songs • 1h 57m", "1,240 songs • 42m", "50 songs" (when duration unknown).
 */
fun formatPlaylistMeta(
  songCount: Int,
  totalDurationMs: Long,
  isEpisodes: Boolean = false,
): String {
  val safeCount = songCount.coerceAtLeast(0)
  val formattedCount = NumberFormat.getIntegerInstance(Locale.getDefault()).format(safeCount)
  val unit =
    if (isEpisodes) {
      if (safeCount == 1) "episode" else "episodes"
    } else {
      if (safeCount == 1) "song" else "songs"
    }
  val dur = formatDurationCompact(totalDurationMs)
  return if (dur.isNotBlank()) "$formattedCount $unit • $dur" else "$formattedCount $unit"
}

/**
 * Shared artist-click navigator: opens ArtistScreen directly when [PlaylistArtistLink.ytId]
 * is known, or falls back to a YouTube Music FILTER_ARTIST lookup on Dispatchers.IO.
 */
@Composable
fun rememberArtistNavigator(
  navController: NavController,
  snackbarHostState: SnackbarHostState? = null,
): (PlaylistArtistLink) -> Unit {
  val scope = rememberCoroutineScope()
  val isResolving = remember { androidx.compose.runtime.mutableStateOf(false) }
  return remember(navController, snackbarHostState) {
    { artist: PlaylistArtistLink ->
      val directId = artist.ytId?.takeIf { it.isNotBlank() }
      if (directId != null) {
        navController.safeNavigate("artist/$directId")
      } else if (artist.name.isNotBlank() && !isResolving.value) {
        isResolving.value = true
        scope.launch {
          try {
            val result =
              withContext(Dispatchers.IO) {
                com.music.innertube.YouTube.search(
                  query = artist.name,
                  filter = com.music.innertube.YouTube.SearchFilter.FILTER_ARTIST,
                )
              }
            val ytId =
              result.getOrNull()
                ?.items
                ?.filterIsInstance<com.music.innertube.models.ArtistItem>()
                ?.firstOrNull()
                ?.id
            val failure = result.exceptionOrNull()
            when {
              !ytId.isNullOrBlank() -> navController.safeNavigate("artist/$ytId")
              failure != null ->
                snackbarHostState?.showSnackbar(
                  echo.music.iad1tya.utils.AppError.from(failure).userMessage,
                )
              else ->
                snackbarHostState?.showSnackbar("Artist not found on YouTube Music")
            }
          } finally {
            isResolving.value = false
          }
        }
      }
    }
  }
}

/**
 * Formats seconds-based duration into the same human-readable "1h 57m" / "42m" format.
 */
fun formatPlaylistMetaFromSeconds(
  songCount: Int,
  totalDurationSeconds: Long,
  isEpisodes: Boolean = false,
): String = formatPlaylistMeta(songCount, totalDurationSeconds.coerceAtLeast(0L) * 1000L, isEpisodes)

data class PlaylistArtistLink(
  val name: String,
  val ytId: String? = null,
)

/**
 * Subtle "Made for you" editorial badge row using Cadence tokens.
 */
@Composable
fun PlaylistMadeForYouRow(
  label: String = "Made for you",
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier = modifier,
  ) {
    Icon(
      painter = painterResource(R.drawable.sparks),
      contentDescription = null,
      tint = CadenceTokens.accent,
      modifier = Modifier.size(15.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Medium,
      color = CadenceTokens.textSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/**
 * Renders clickable artist names using [LinkAnnotation.Clickable] so tapping an individual artist
 * opens their ArtistScreen without triggering the parent row click.
 *
 * When [naturalList] is true (hero header), renders:
 * - "Shubh"
 * - "Shubh and Cheema Y"
 * - "Shubh, Cheema Y and Badshah"
 *
 * When [naturalList] is false (track row subtitle), renders comma-separated artists with optional [suffix].
 */
@Composable
fun ClickablePlaylistArtistsText(
  artists: List<PlaylistArtistLink>,
  onArtistClick: (PlaylistArtistLink) -> Unit,
  modifier: Modifier = Modifier,
  style: TextStyle = MaterialTheme.typography.bodyMedium,
  color: Color = CadenceTokens.textSecondary,
  underline: Boolean = false,
  naturalList: Boolean = false,
  suffix: String? = null,
  maxLines: Int = 1,
) {
  val cleanArtists = artists.filter { it.name.isNotBlank() }
  if (cleanArtists.isEmpty()) {
    if (!suffix.isNullOrBlank()) {
      Text(
        text = suffix,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
      )
    }
    return
  }

  val linkStyle =
    TextLinkStyles(
      style =
        SpanStyle(
          color = color,
          textDecoration = if (underline) TextDecoration.Underline else TextDecoration.None,
          fontWeight = if (underline) FontWeight.Medium else null,
        ),
    )

  val annotated =
    buildAnnotatedString {
      cleanArtists.forEachIndexed { index, artist ->
        if (index > 0) {
          val sep =
            if (naturalList && index == cleanArtists.lastIndex) " and " else ", "
          withStyle(SpanStyle(color = CadenceTokens.textSecondary)) { append(sep) }
        }
        withLink(
          LinkAnnotation.Clickable(
            tag = "artist_${index}_${artist.name}",
            styles = linkStyle,
            linkInteractionListener = { onArtistClick(artist) },
          ),
        ) {
          append(artist.name)
        }
      }
      if (!suffix.isNullOrBlank()) {
        withStyle(SpanStyle(color = CadenceTokens.textSecondary)) {
          append(suffix)
        }
      }
    }

  Text(
    text = annotated,
    style = style,
    color = color,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier,
  )
}

data class RelatedPlaylistCardData(
  val id: String,
  val title: String,
  val subtitle: String? = null,
  val coverUrl: String? = null,
)

/**
 * Shared 2-column "You might also like" section with an instant 6-card Cadence-token shimmer.
 * Collapses cleanly when loading completes with zero items.
 */
@Composable
fun RelatedPlaylistsSection(
  items: List<RelatedPlaylistCardData>,
  isLoading: Boolean,
  onItemClick: (RelatedPlaylistCardData) -> Unit,
  modifier: Modifier = Modifier,
  title: String = "You might also like",
) {
  if (!isLoading && items.isEmpty()) return

  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val displayState = if (isLoading && items.isEmpty()) 0 else 1

  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = if (isNothing) title.uppercase() else title,
      style =
        if (isNothing) NothingTextStyles.sectionHeader
        else MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
      color = if (isNothing) nothingTokens.textPrimary else CadenceTokens.textPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    AnimatedContent(
      targetState = displayState,
      transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
      label = "related_playlists_crossfade",
    ) { state ->
      if (state == 0) {
        RelatedPlaylistsShimmerGrid()
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
          items.take(6).chunked(2).forEach { pair ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              pair.forEach { card ->
                RelatedPlaylistGridCard(
                  card = card,
                  onClick = { onItemClick(card) },
                  modifier = Modifier.weight(1f),
                )
              }
              if (pair.size == 1) {
                Spacer(modifier = Modifier.weight(1f))
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RelatedPlaylistGridCard(
  card: RelatedPlaylistCardData,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val artShape = RoundedCornerShape(8.dp)

  Column(
    modifier = modifier.clip(artShape).clickable(onClick = onClick),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(1f)
          .clip(artShape)
          .background(
            if (isNothing) nothingTokens.surface1
            else MaterialTheme.colorScheme.surfaceContainer,
          ),
    ) {
      Icon(
        painter = painterResource(R.drawable.music_note),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.size(32.dp),
      )
      if (!card.coverUrl.isNullOrBlank()) {
        AsyncImage(
          model = ImageRequest.Builder(context).data(card.coverUrl).build(),
          contentDescription = card.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
    Text(
      text = card.title,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
      color = if (isNothing) nothingTokens.textPrimary else CadenceTokens.textPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (!card.subtitle.isNullOrBlank()) {
      Text(
        text = card.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = CadenceTokens.textSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun RelatedPlaylistsShimmerGrid() {
  CadenceGridShimmer(rows = 3)
}
