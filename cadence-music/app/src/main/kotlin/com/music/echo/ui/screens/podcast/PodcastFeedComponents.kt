package echo.music.iad1tya.ui.screens.podcast

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.music.innertube.models.SongItem
import echo.music.iad1tya.R
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.ui.component.rememberEpisodeState
import echo.music.iad1tya.ui.component.shimmer.TextPlaceholder
import echo.music.iad1tya.ui.player.SwipeGesturePolicy
import echo.music.iad1tya.ui.player.cadenceSystemGestureExclusion
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.utils.EpisodeProgress
import echo.music.iad1tya.utils.joinByBullet
import echo.music.iad1tya.utils.makeTimeString
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private val UnreadDotBlue = Color(0xFF4F9CFF)

private val PODCAST_URL_RE = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)
private val PODCAST_HASHTAG_RE = Regex("""(?<!\w)#\w+""")
private val PODCAST_WHITESPACE_RE = Regex("""\s+""")

/** Strips raw URLs and hashtag spam from podcast description snippets. */
fun sanitizePodcastSnippet(raw: String?): String =
  raw.orEmpty()
    .replace(PODCAST_URL_RE, "")
    .replace(PODCAST_HASHTAG_RE, "")
    .replace(PODCAST_WHITESPACE_RE, " ")
    .trim()

/**
 * Compact Spotify-style horizontal `Following` creator strip with 58dp circular avatars,
 * single-line creator names, and honest unread dots (only when genuinely newer than last seen).
 */
@Composable
fun FollowingCreatorStrip(
  shows: List<Playlist>,
  unreadShowIds: Set<String>,
  seenShowIds: Set<String> = emptySet(),
  onShowClick: (String) -> Unit,
  onAddShowClick: () -> Unit,
  onSeeAllClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val validShows =
    remember(shows) {
      shows.filter { show ->
        val raw = show.playlist.browseId?.takeIf(String::isNotBlank) ?: return@filter false
        !echo.music.iad1tya.podcast.PodcastIdNormalizer.isRandomLocalDbId(raw)
      }
    }
  if (validShows.isEmpty()) {
    val interaction = remember { MutableInteractionSource() }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier =
        modifier.fillMaxWidth()
          .padding(horizontal = 16.dp)
          .heightIn(min = 52.dp)
          .cadencePressScale(interaction, pressedScale = 0.97f)
          .clip(RoundedCornerShape(12.dp))
          .background(CadenceTokens.surfaceSheet)
          .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
          .clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onAddShowClick,
          ),
    ) {
      Icon(
        painter = painterResource(R.drawable.add),
        contentDescription = "Follow podcasts",
        tint = CadenceTokens.textPrimary,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text = "Follow podcasts",
        color = CadenceTokens.textPrimary,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.SemiBold,
      )
    }
    return
  }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "Following",
        fontSize = 15.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp,
        color = CadenceTokens.textPrimary,
      )
      if (onSeeAllClick != null) {
        echo.music.iad1tya.ui.component.CadenceSectionActionLink(
          label = "Manage",
          onClick = onSeeAllClick,
        )
      }
    }
    Spacer(Modifier.height(4.dp))
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(validShows, key = { "follow_${it.id}" }, contentType = { "followed_creator" }) { show ->
        val browseId = show.playlist.browseId?.takeIf { it.isNotBlank() } ?: show.id
        val showUnread = browseId in unreadShowIds && browseId !in seenShowIds
        val interaction = remember { MutableInteractionSource() }
        val cleanName =
          remember(show.playlist.name) {
            echo.music.iad1tya.podcast.VerifiedChannelResolver.sanitizeChannelName(show.playlist.name)
              .ifBlank { show.playlist.name }
          }
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier =
            Modifier.width(56.dp)
              .cadencePressScale(interaction, pressedScale = 0.94f)
              .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = { onShowClick(browseId) },
              ),
        ) {
          Box(modifier = Modifier.size(46.dp)) {
            ShowChannelAvatar(
              name = cleanName,
              avatarUrl = show.playlist.thumbnailUrl ?: show.thumbnails.firstOrNull(),
              episodeThumbnailUrl = null,
              size = 46.dp,
              modifier = Modifier.border(0.75.dp, Color.White.copy(alpha = 0.10f), CircleShape),
            )
            if (showUnread) {
              Box(
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(UnreadDotBlue)
                    .border(1.5.dp, CadenceTokens.canvas, CircleShape),
              )
            }
          }
          Spacer(Modifier.height(4.dp))
          Text(
            text = cleanName,
            color = CadenceTokens.textPrimary,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      item(key = "follow_add_more") {
        val interaction = remember { MutableInteractionSource() }
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier =
            Modifier.width(56.dp)
              .cadencePressScale(interaction, pressedScale = 0.94f)
              .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onAddShowClick,
              ),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(46.dp)
                .clip(CircleShape)
                .background(CadenceTokens.surfaceSheet)
                .border(0.75.dp, CadenceTokens.borderSubtle, CircleShape),
          ) {
            Icon(
              painter = painterResource(R.drawable.add),
              contentDescription = "Discover podcasts",
              tint = CadenceTokens.textSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(Modifier.height(4.dp))
          Text(
            text = "Add",
            color = CadenceTokens.textSecondary,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
          )
        }
      }
    }
  }
}

/**
 * Elevated "Continue listening" hero card for the most recently played unfinished episode.
 * Hidden automatically when [episode] is null (zero empty clutter).
 */
@Composable
fun ContinueListeningHeroCard(
  episode: EpisodeProgress?,
  totalInProgressCount: Int,
  onResumeClick: (EpisodeProgress) -> Unit,
  onShowAllClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  if (episode == null) return
  val haptics = com.music.echo.utils.LocalHapticHelper.current
  val fraction = (episode.fraction ?: 0f).coerceIn(0f, 1f)
  val cleanChannel =
    remember(episode.show) {
      echo.music.iad1tya.podcast.VerifiedChannelResolver.sanitizeChannelName(episode.show)
    }
  val remainingLabel =
    remember(episode.remainingMs) {
      echo.music.iad1tya.utils.formatCompactDuration(episode.remainingMs)
        .takeIf { it.isNotBlank() }
        ?.let { "$it left" }
    }
  val cardInteraction = remember { MutableInteractionSource() }
  val resumeInteraction = remember { MutableInteractionSource() }

  val metaLine =
    remember(cleanChannel, remainingLabel) {
      listOfNotNull(
        cleanChannel.takeIf { it.isNotBlank() },
        remainingLabel?.takeIf { it.isNotBlank() },
      ).joinToString(" • ")
    }

  Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "Continue listening",
        fontSize = 15.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp,
        color = CadenceTokens.textPrimary,
      )
      if (onShowAllClick != null && totalInProgressCount > 1) {
        echo.music.iad1tya.ui.component.CadenceSectionActionLink(
          label = "Show all ($totalInProgressCount)",
          onClick = onShowAllClick,
        )
      }
    }
    Spacer(Modifier.height(6.dp))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 72.dp)
          .cadencePressScale(cardInteraction, pressedScale = 0.985f)
          .clip(RoundedCornerShape(12.dp))
          .background(CadenceTokens.surfaceCard)
          .border(0.75.dp, CadenceTokens.borderSubtle, RoundedCornerShape(12.dp))
          .clickable(
            interactionSource = cardInteraction,
            indication = null,
            onClick = {
              haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
              onResumeClick(episode)
            },
          )
          .padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
    ) {
      // 88x50 (16:9) rounded thumbnail with flush 3dp mint progress bar inside bottom edge
      Box(
        modifier =
          Modifier.size(width = 88.dp, height = 50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(CadenceTokens.surfaceElevated),
      ) {
        AsyncImage(
          model = episode.thumbnailUrl,
          contentDescription = episode.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier =
            Modifier.align(Alignment.BottomStart)
              .fillMaxWidth()
              .height(3.dp)
              .background(Color.Black.copy(alpha = 0.45f)),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth(fraction.coerceAtLeast(0.04f))
                .fillMaxHeight()
                .background(CadenceTokens.positive),
          )
        }
      }
      Spacer(Modifier.width(12.dp))
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = episode.title,
          color = CadenceTokens.textPrimary,
          fontSize = 13.5.sp,
          lineHeight = 17.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (metaLine.isNotBlank()) {
          Text(
            text = metaLine,
            color = CadenceTokens.textSecondary,
            style = androidx.compose.ui.text.TextStyle(
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Medium,
              fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(48.dp)
            .cadencePressScale(resumeInteraction, pressedScale = 0.90f)
            .clickable(
              interactionSource = resumeInteraction,
              indication = null,
              onClick = {
                haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
                onResumeClick(episode)
              },
            ),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(34.dp)
              .clip(CircleShape)
              .background(CadenceTokens.positive),
        ) {
          Icon(
            painter = painterResource(R.drawable.play),
            contentDescription = "Resume episode",
            tint = Color.Black,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

/**
 * Compact 16:9 snap-carousel card for `"New from Following"` & related episode shelves:
 * bottom-left duration badge, single bottom mint progress bar (only when in-progress),
 * 2-line title, clean channel + publish date line, and `⋮` options button (`48dp` target).
 */
@Composable
fun NewFromFollowingCard(
  item: SongItem,
  cardWidthDp: androidx.compose.ui.unit.Dp,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val episodeState = rememberEpisodeState(item)
  val totalMs = ((item.duration ?: 0) * 1000L)
  val durationBadge =
    remember(episodeState, totalMs) {
      when {
        episodeState?.remainingMs != null -> makeTimeString(episodeState.remainingMs)
        totalMs > 0L -> makeTimeString(totalMs)
        else -> null
      }
    }
  val channelName =
    remember(item.artists) {
      echo.music.iad1tya.podcast.VerifiedChannelResolver.sanitizeChannelName(
        item.artists.firstOrNull()?.name.orEmpty(),
      )
    }
  val metaLine =
    remember(channelName, item.publishedText) {
      val datePart =
        echo.music.iad1tya.utils.EpisodeDateFormatter.formatSmartEpisodeDate(item.publishedText)
          .takeIf { it.isNotBlank() }
      joinByBullet(channelName.takeIf { it.isNotBlank() }, datePart)
    }
  val fraction =
    when {
      episodeState?.finished == true -> 1f
      episodeState != null && episodeState.fraction > 0.02f -> episodeState.fraction.coerceIn(0f, 1f)
      else -> 0f
    }

  Column(
    modifier = modifier.width(cardWidthDp).clickable(onClick = onClick),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(16f / 9f)
          .clip(RoundedCornerShape(10.dp))
          .background(CadenceTokens.surfaceCard),
    ) {
      AsyncImage(
        model = item.thumbnail,
        contentDescription = item.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      if (!durationBadge.isNullOrBlank()) {
        Box(
          modifier =
            Modifier.align(Alignment.BottomStart)
              .padding(start = 8.dp, bottom = if (fraction > 0f) 9.dp else 7.dp)
              .clip(RoundedCornerShape(5.dp))
              .background(Color.Black.copy(alpha = 0.72f))
              .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
          Text(
            text = durationBadge,
            color = Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
          )
        }
      }
      if (fraction > 0f) {
        Box(
          modifier =
            Modifier.align(Alignment.BottomStart)
              .fillMaxWidth()
              .height(3.dp)
              .background(Color.Black.copy(alpha = 0.45f)),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(CadenceTokens.positive),
          )
        }
      }
    }
    Row(
      verticalAlignment = Alignment.Top,
      modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = item.title,
          color = CadenceTokens.textPrimary,
          fontSize = 13.5.sp,
          lineHeight = 17.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (metaLine.isNotBlank()) {
          Text(
            text = metaLine,
            color = CadenceTokens.textSecondary,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onMoreClick),
      ) {
        Icon(
          painter = painterResource(R.drawable.more_vert),
          contentDescription = "Episode options",
          tint = CadenceTokens.textSecondary,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

/**
 * Spotify-style 4x2 quick-access grid of followed podcast shows with blue unread-episode dots
 * and a trailing '+' tile to discover & follow more shows.
 */
@Composable
fun FollowedShowsQuickGrid(
  shows: List<Playlist>,
  unreadShowIds: Set<String>,
  onShowClick: (String) -> Unit,
  onAddShowClick: () -> Unit,
  onSeeAllClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  // Filter out unroutable random local Room PKs so quick grid never sends LPxxxx to online_playlist/.
  val validShows =
    shows.filter { show ->
      val raw = show.playlist.browseId?.takeIf(String::isNotBlank) ?: return@filter false
      !echo.music.iad1tya.podcast.PodcastIdNormalizer.isRandomLocalDbId(raw)
    }
  if (validShows.isEmpty()) {
    val interaction = remember { MutableInteractionSource() }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier =
        modifier.fillMaxWidth()
          .padding(horizontal = 16.dp)
          .height(54.dp)
          .cadencePressScale(interaction, pressedScale = 0.97f)
          .clip(RoundedCornerShape(12.dp))
          .background(CadenceTokens.surfaceSheet)
          .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
          .clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onAddShowClick,
          ),
    ) {
      Icon(
        painter = painterResource(R.drawable.add),
        contentDescription = "Follow podcasts",
        tint = CadenceTokens.textPrimary,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text = "Follow podcasts",
        color = CadenceTokens.textPrimary,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.SemiBold,
      )
    }
    return
  }
  val showSeeAll = onSeeAllClick != null && validShows.isNotEmpty()
  val visibleShows = if (showSeeAll) validShows.take(6) else validShows.take(7)
  // Always show [+] and [Manage / See all] whenever user follows >= 1 show.
  val totalCells = (visibleShows.size + 1 + if (showSeeAll) 1 else 0).coerceAtMost(8)
  val rows = if (totalCells > 4) 2 else 1

  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    for (row in 0 until rows) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        for (col in 0 until 4) {
          val index = row * 4 + col
          when {
            index < visibleShows.size -> {
              val show = visibleShows[index]
              val browseId = show.playlist.browseId?.takeIf { it.isNotBlank() } ?: show.id
              val hasUnread = browseId in unreadShowIds
              val interaction = remember { MutableInteractionSource() }
              Box(
                modifier =
                  Modifier.weight(1f)
                    .aspectRatio(1f)
                    .cadencePressScale(interaction, pressedScale = 0.94f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CadenceTokens.surfaceCard)
                    .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                    .clickable(
                      interactionSource = interaction,
                      indication = null,
                      onClick = { onShowClick(browseId) },
                    ),
              ) {
                AsyncImage(
                  model = show.playlist.thumbnailUrl ?: show.thumbnails.firstOrNull(),
                  contentDescription = show.playlist.name,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
                // Soft inner wash so stark white logos sit comfortably on dark surfaces
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .background(Color.Black.copy(alpha = 0.06f)),
                )
                if (hasUnread) {
                  Box(
                    modifier =
                      Modifier.align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(UnreadDotBlue)
                        .border(1.5.dp, Color.Black, CircleShape),
                  )
                }
              }
            }
            index == visibleShows.size -> {
              val interaction = remember { MutableInteractionSource() }
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.weight(1f)
                    .aspectRatio(1f)
                    .cadencePressScale(interaction, pressedScale = 0.94f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CadenceTokens.surfaceSheet)
                    .clickable(
                      interactionSource = interaction,
                      indication = null,
                      onClick = onAddShowClick,
                    ),
              ) {
                Icon(
                  painter = painterResource(R.drawable.add),
                  contentDescription = "Discover podcasts",
                  tint = CadenceTokens.textSecondary,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
            showSeeAll && index == visibleShows.size + 1 -> {
              val interaction = remember { MutableInteractionSource() }
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.weight(1f)
                    .aspectRatio(1f)
                    .cadencePressScale(interaction, pressedScale = 0.94f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(
                      interactionSource = interaction,
                      indication = null,
                      onClick = { onSeeAllClick?.invoke() },
                    ),
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = if (validShows.size >= 7) "See all" else "Manage",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = "${validShows.size}",
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                  )
                }
              }
            }
            else -> Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
          }
        }
      }
    }
  }
}

/**
 * Compact Spotify-style Recents / Continue Listening horizontal strip with thin bottom progress bars.
 */
@Composable
fun RecentsProgressStrip(
  episodes: List<EpisodeProgress>,
  onEpisodeClick: (EpisodeProgress) -> Unit,
  onShowAllClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  if (episodes.isEmpty()) return

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "Recents",
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = CadenceTokens.textPrimary,
      )
      if (onShowAllClick != null) {
        echo.music.iad1tya.ui.component.CadenceSectionActionLink(
          onClick = onShowAllClick,
        )
      }
    }

    Spacer(Modifier.height(4.dp))

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(episodes, key = { "recent_${it.id}" }, contentType = { "recent_episode" }) { episode ->
        val interaction = remember { MutableInteractionSource() }
        val fraction = (episode.fraction ?: 0f).coerceIn(0f, 1f)
        Column(
          modifier =
            Modifier.width(116.dp)
              .cadencePressScale(interaction, pressedScale = 0.96f)
              .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = { onEpisodeClick(episode) },
              ),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(CadenceTokens.surfaceCard),
          ) {
            AsyncImage(
              model = episode.thumbnailUrl,
              contentDescription = episode.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
          Spacer(Modifier.height(6.dp))
          Text(
            text = episode.title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CadenceTokens.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.sp,
          )
          if (fraction > 0f) {
            Spacer(Modifier.height(5.dp))
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(3.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.2f)),
            ) {
              Box(
                modifier =
                  Modifier.fillMaxWidth(fraction.coerceAtLeast(0.06f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(CadenceTokens.positive),
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Spotify-style full-width 16:9 podcast/video hero card featuring:
 * - Inline muted video autoplay surface (crossfades in once first frame renders)
 * - Top-left duration pill
 * - Right-side floating vertical action rail: '+' save, Mute/Unmute speaker, white circular Play
 * - Bottom progress bar when partially listened
 * - Footer with square show avatar, bold 2-line title, 'Show • Date', and overflow menu
 */
@Composable
fun SpotifyPodcastHeroCard(
  sectionTitle: String?,
  item: SongItem,
  showAvatarUrl: String? = null,
  channelNameOverride: String? = null,
  channelIdOverride: String? = null,
  isSaved: Boolean,
  isAutoplayActive: Boolean,
  isFirstFrameRendered: Boolean,
  isMuted: Boolean,
  autoplayPlayer: ExoPlayer?,
  onCardClick: () -> Unit,
  onPlayClick: () -> Unit,
  onWatchVideoClick: () -> Unit,
  onToggleSave: () -> Unit,
  onToggleMute: () -> Unit,
  onSeekTo: (Long) -> Unit = {},
  onAddToQueue: () -> Unit,
  onShareTimestamp: (() -> Unit)? = null,
  onMarkPlayed: () -> Unit,
  onGoToShow: ((String) -> Unit)?,
  onHideChannel: (() -> Unit)? = null,
  onOpenOptions: (() -> Unit)? = null,
  isLive: Boolean = false,
  isVerified: Boolean = false,
  metaSubtitleOverride: String? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val haptics = com.music.echo.utils.LocalHapticHelper.current
  val episodeState = rememberEpisodeState(item)
  var showMenu by remember { mutableStateOf(false) }

  // Live preview timeline state isolated in a leaf holder so 250ms ticks don't recompose the whole card
  val itemDurationSec = item.duration ?: 0
  var isScrubbing by remember(item.id) { mutableStateOf(false) }
  var scrubFraction by remember(item.id) { mutableFloatStateOf(0f) }
  val liveDurationMsState = remember(item.id) { mutableLongStateOf(itemDurationSec * 1000L) }
  val previewPositionMsState =
    remember(item.id) {
      mutableLongStateOf(
        if (episodeState != null && itemDurationSec > 0) {
          (episodeState.fraction.coerceIn(0f, 1f) * itemDurationSec * 1000L).toLong()
        } else {
          0L
        },
      )
    }

  LaunchedEffect(isAutoplayActive, autoplayPlayer, isScrubbing, item.id) {
    if (!isAutoplayActive || autoplayPlayer == null || isScrubbing) return@LaunchedEffect
    while (isActive) {
      previewPositionMsState.longValue = autoplayPlayer.currentPosition.coerceAtLeast(0L)
      val d = autoplayPlayer.duration
      if (d > 0L && d != C.TIME_UNSET) liveDurationMsState.longValue = d
      delay(250L)
    }
  }

  val totalDurationMs =
    when {
      liveDurationMsState.longValue > 0L -> liveDurationMsState.longValue
      itemDurationSec > 0 -> itemDurationSec * 1000L
      else -> 0L
    }
  val scrubPositionMs = (totalDurationMs * scrubFraction.coerceIn(0f, 1f)).toLong()
  val staticDurationText =
    when {
      episodeState?.remainingMs != null -> makeTimeString(episodeState.remainingMs)
      totalDurationMs > 0L -> makeTimeString(totalDurationMs)
      else -> null
    }
  // Clean channel name ONLY (drop series/playlist prefixes & redundant "| Podcast" wrappers)
  val showName =
    remember(channelNameOverride, item.artists) {
      val raw = channelNameOverride?.takeIf { it.isNotBlank() }
        ?: item.artists.firstOrNull()?.name.orEmpty()
      echo.music.iad1tya.podcast.VerifiedChannelResolver.sanitizeChannelName(raw)
    }
  val showBrowseId =
    remember(channelIdOverride, item.artists) {
      channelIdOverride?.takeIf { it.isNotBlank() }
        ?: item.artists.firstOrNull()?.id
    }
  val footerSubtitle =
    remember(item.publishedText, totalDurationMs, episodeState) {
      val durPart =
        totalDurationMs.takeIf { it > 0L }?.let {
          echo.music.iad1tya.utils.formatCompactDuration(it)
        }?.takeIf { it.isNotBlank() }
      val progressPart =
        when {
          episodeState?.finished == true -> "Played"
          episodeState != null && episodeState.fraction > 0.02f -> {
            val pct = (episodeState.fraction * 100f).roundToInt().coerceIn(1, 99)
            "$pct% played"
          }
          else -> null
        }
      val datePart =
        echo.music.iad1tya.utils.EpisodeDateFormatter.formatSmartEpisodeDate(item.publishedText)
          .takeIf { it.isNotBlank() }
      joinByBullet(datePart, durPart, progressPart)
        .ifBlank { showName }
    }

  Column(modifier = modifier.fillMaxWidth()) {
    if (!sectionTitle.isNullOrBlank()) {
      Text(
        text = sectionTitle,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = CadenceTokens.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp),
      )
    }

    // Edge-to-edge 16:9 hero media container on phones;
    // EXACT Spotify Tablet Hero Stage (Images 4 & 7) on tablets:
    // ONE full-width rounded black stage (~296dp tall) with centered 16:9 video inside,
    // right-edge (+ / Mute / Play) floating circles, and green progress dot flush at bottom.
    val windowLayout = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current
    val paneW = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current
    val isPhoneEdgeToEdge = windowLayout.isCompactPhone
    val heroCornerShape =
      if (isPhoneEdgeToEdge) androidx.compose.ui.graphics.RectangleShape
      else RoundedCornerShape(CadenceTokens.radiusLg)
    val stageHeight =
      if (windowLayout.isShortHeight) {
        (windowLayout.windowHeightDp * 0.62f).coerceAtLeast(180.dp)
      } else {
        CadenceTokens.tabletHeroStageHeight
      }
    val cardInteraction = remember { MutableInteractionSource() }
    Box(
      modifier =
        Modifier
          .then(
            if (isPhoneEdgeToEdge) {
              Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            } else {
              Modifier.padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(stageHeight)
            },
          )
          .clip(heroCornerShape)
          .cadencePressScale(cardInteraction, pressedScale = 0.992f)
          .background(if (isPhoneEdgeToEdge) CadenceTokens.surfaceCard else Color.Black)
          .clickable(
            interactionSource = cardInteraction,
            indication = null,
            onClick = onCardClick,
          ),
    ) {
      // Inner media box: full stage on phone, centered 16:9 frame inside black wings on tablet (Images 4 & 7)
      Box(
        modifier =
          if (isPhoneEdgeToEdge) {
            Modifier.fillMaxSize()
          } else {
            Modifier.align(Alignment.Center)
              .fillMaxHeight()
              .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
          },
      ) {
        // Fallback icon behind thumbnail so failed/slow loads never show a blank black void
        Icon(
          painter = painterResource(R.drawable.radio),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
          modifier = Modifier.align(Alignment.Center).size(42.dp),
        )

        // Static high-res thumbnail (window/pane-scoped, never raw displayMetrics!)
        val heroThumbWidthPx =
          remember(density, paneW) { with(density) { paneW.toPx().toInt() }.coerceIn(320, 1440) }
        val heroThumbHeightPx = remember(heroThumbWidthPx) { (heroThumbWidthPx * 9 / 16).coerceAtLeast(180) }
        AsyncImage(
          model =
            remember(item.thumbnail, heroThumbWidthPx, heroThumbHeightPx) {
              echo.music.iad1tya.utils.ArtworkCacheKey.request(
                context = context,
                rawUrl = item.thumbnail,
                sizePx = heroThumbWidthPx,
                widthPx = heroThumbWidthPx,
                heightPx = heroThumbHeightPx,
              )
            },
          contentDescription = item.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )

        // Inline autoplay video layer (mounted only on the single active card)
        if (isAutoplayActive && autoplayPlayer != null) {
          PodcastAutoplaySurface(
            player = autoplayPlayer,
            isFirstFrameRendered = isFirstFrameRendered,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }

      // Subtle scrim on right edge and bottom edge for crisp icon legibility
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.horizontalGradient(
                0f to Color.Transparent,
                0.65f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.42f),
              ),
            ),
      )
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.25f),
                0.3f to Color.Transparent,
                0.78f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.45f),
              ),
            ),
      )

      // Bottom-left LIVE or duration badge (leaf composable isolates 250ms preview ticker recomposition)
      if (isLive) {
        Box(
          modifier =
            Modifier.align(Alignment.BottomStart)
              .padding(start = 10.dp, bottom = 10.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(Color(0xFFE53935))
              .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
          Text(
            text = "LIVE",
            color = Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
          )
        }
      } else if (!staticDurationText.isNullOrBlank() || (isScrubbing && totalDurationMs > 0L)) {
        HeroDurationBadgeLeaf(
          isAutoplayActive = isAutoplayActive,
          isScrubbing = isScrubbing,
          totalDurationMs = totalDurationMs,
          scrubPositionMs = scrubPositionMs,
          previewPositionProvider = { previewPositionMsState.longValue },
          fallbackText = staticDurationText,
          modifier =
            Modifier.align(Alignment.BottomStart)
              .padding(start = 10.dp, bottom = if (totalDurationMs > 0L) 14.dp else 10.dp),
        )
      }

      // Right-side clean Spotify-style floating action rail: borderless '+', borderless Speaker, white Play circle
      Column(
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        // Clean borderless Save (+) / green Check button (48dp hit target)
        val saveInteraction = remember { MutableInteractionSource() }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .cadencePressScale(saveInteraction, pressedScale = 0.85f)
              .clickable(
                interactionSource = saveInteraction,
                indication = null,
                onClick = {
                  haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
                  onToggleSave()
                },
              ),
        ) {
          if (isSaved) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(26.dp)
                  .shadow(4.dp, CircleShape)
                  .clip(CircleShape)
                  .background(CadenceTokens.positive),
            ) {
              Icon(
                painter = painterResource(R.drawable.check),
                contentDescription = "Saved",
                tint = Color.Black,
                modifier = Modifier.size(16.dp),
              )
            }
          } else {
            Icon(
              painter = painterResource(R.drawable.ic_player_add_circle),
              contentDescription = "Save episode",
              tint = Color.White,
              modifier = Modifier.size(28.dp),
            )
          }
        }

        // Clean borderless Mute / Unmute speaker button (48dp hit target)
        val muteInteraction = remember { MutableInteractionSource() }
        val isSoundOn = isAutoplayActive && !isMuted
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .cadencePressScale(muteInteraction, pressedScale = 0.85f)
              .clickable(
                interactionSource = muteInteraction,
                indication = null,
                onClick = {
                  haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
                  onToggleMute()
                },
              ),
        ) {
          Icon(
            painter =
              painterResource(
                if (isSoundOn) R.drawable.volume_up else R.drawable.volume_off,
              ),
            contentDescription = if (isSoundOn) "Mute preview" else "Unmute preview",
            tint = if (isSoundOn) Color.White else Color.White.copy(alpha = 0.90f),
            modifier = Modifier.size(25.dp),
          )
        }

        // Primary white circular Play button
        val playInteraction = remember { MutableInteractionSource() }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .cadencePressScale(playInteraction, pressedScale = 0.88f)
              .shadow(6.dp, CircleShape)
              .clip(CircleShape)
              .background(Color.White)
              .clickable(
                interactionSource = playInteraction,
                indication = null,
                onClick = {
                  haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
                  onPlayClick()
                },
              ),
        ) {
          Icon(
            painter = painterResource(R.drawable.play),
            contentDescription = "Play episode",
            tint = Color.Black,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      // Dim scrim + floating rounded thumbnail preview & timestamp while scrubbing (Spotify parity)
      if (isScrubbing && totalDurationMs > 0L) {
        Box(
          modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.44f)),
        )
        var scrubCardWidthPx by remember { mutableStateOf(0f) }
        val previewW = 132.dp
        val previewWPx = with(density) { previewW.toPx() }
        val previewHPx = remember(previewWPx) { (previewWPx * 9f / 16f).roundToInt().coerceAtLeast(1) }
        val edgePadPx = with(density) { 10.dp.toPx() }
        Box(
          modifier =
            Modifier.fillMaxSize()
              .padding(bottom = 26.dp)
              .onSizeChanged { scrubCardWidthPx = it.width.toFloat() },
        ) {
          val desiredCenterPx = scrubCardWidthPx * scrubFraction.coerceIn(0f, 1f)
          val clampedX =
            (desiredCenterPx - previewWPx / 2f)
              .coerceIn(edgePadPx, (scrubCardWidthPx - previewWPx - edgePadPx).coerceAtLeast(edgePadPx))

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.align(Alignment.BottomStart)
                .offset { IntOffset(clampedX.roundToInt(), 0) }
                .width(previewW),
          ) {
            AsyncImage(
              model =
                remember(item.thumbnail, previewWPx, previewHPx) {
                  echo.music.iad1tya.utils.ArtworkCacheKey.request(
                    context = context,
                    rawUrl = item.thumbnail,
                    sizePx = previewWPx.roundToInt().coerceAtLeast(1),
                    widthPx = previewWPx.roundToInt().coerceAtLeast(1),
                    heightPx = previewHPx,
                  )
                },
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.fillMaxWidth()
                  .aspectRatio(16f / 9f)
                  .shadow(8.dp, RoundedCornerShape(8.dp))
                  .clip(RoundedCornerShape(8.dp))
                  .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.height(6.dp))
            Text(
              text = makeTimeString(scrubPositionMs),
              color = Color.White,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .background(Color.Black.copy(alpha = 0.72f))
                  .padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }
      }

      // Interactive Spotify-style green timeline scrubber bar (rendered BELOW right-rail hit zone!)
      if (totalDurationMs > 0L) {
        HeroTimelineScrubberLeaf(
          itemId = item.id,
          totalDurationMs = totalDurationMs,
          isAutoplayActive = isAutoplayActive,
          isScrubbing = isScrubbing,
          scrubFraction = scrubFraction,
          episodeFinished = episodeState?.finished == true,
          episodeFraction = episodeState?.fraction ?: 0f,
          previewPositionProvider = { previewPositionMsState.longValue },
          onScrubStart = { f ->
            isScrubbing = true
            scrubFraction = f
            haptics.performHaptic(com.music.echo.utils.HapticType.SLIDER_TICK)
          },
          onScrubChange = { f -> scrubFraction = f },
          onScrubCancel = { isScrubbing = false },
          onScrubEnd = { f ->
            val targetMs = (totalDurationMs * f).toLong()
            previewPositionMsState.longValue = targetMs
            isScrubbing = false
            onSeekTo(targetMs)
          },
          onTapSeek = { f ->
            val targetMs = (totalDurationMs * f).toLong()
            previewPositionMsState.longValue = targetMs
            scrubFraction = f
            haptics.performHaptic(com.music.echo.utils.HapticType.SLIDER_TICK)
            onSeekTo(targetMs)
          },
          modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
        )
      }
    }

    Spacer(Modifier.height(10.dp))

    val heroMetaLine =
      remember(showName, footerSubtitle, metaSubtitleOverride, isVerified) {
        val verifiedShow =
          if (showName.isNotBlank() && isVerified) "$showName ✓" else showName
        if (!metaSubtitleOverride.isNullOrBlank()) {
          listOfNotNull(
            verifiedShow.takeIf { it.isNotBlank() },
            metaSubtitleOverride,
          ).joinToString(" • ")
        } else {
          listOfNotNull(
            verifiedShow.takeIf { it.isNotBlank() },
            footerSubtitle.takeIf { it.isNotBlank() && it != showName },
          ).joinToString(" • ")
        }
      }

    // Metadata footer with circular channel logo (SINGLE progress bar lives on the 16:9 media edge)
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ShowChannelAvatar(
        name = showName,
        avatarUrl = showAvatarUrl,
        episodeThumbnailUrl = item.thumbnail,
        size = 36.dp,
        modifier =
          Modifier.clickable(enabled = !showBrowseId.isNullOrBlank() || showName.isNotBlank()) {
            val target = showBrowseId?.takeIf { it.isNotBlank() } ?: showName
            onGoToShow?.invoke(target)
          },
      )

      Spacer(Modifier.width(12.dp))

      Column(
        modifier = Modifier.weight(1f).clickable(onClick = onCardClick),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = item.title,
          fontSize = 15.sp,
          lineHeight = 19.sp,
          fontWeight = FontWeight.SemiBold,
          color = CadenceTokens.textPrimary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (heroMetaLine.isNotBlank()) {
          Text(
            text = heroMetaLine,
            style = androidx.compose.ui.text.TextStyle(
              fontSize = 12.sp,
              fontFeatureSettings = "tnum",
            ),
            color = CadenceTokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Box {
        IconButton(
          onClick = {
            if (onOpenOptions != null) onOpenOptions()
            else showMenu = true
          },
        ) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = "More options",
            tint = CadenceTokens.textSecondary,
            modifier = Modifier.size(20.dp),
          )
        }
        DropdownMenu(
          expanded = showMenu,
          onDismissRequest = { showMenu = false },
          shape = RoundedCornerShape(14.dp),
        ) {
          DropdownMenuItem(
            text = { Text("Watch video") },
            leadingIcon = {
              Icon(painterResource(R.drawable.ic_smart_display), contentDescription = null)
            },
            onClick = {
              showMenu = false
              onWatchVideoClick()
            },
          )
          DropdownMenuItem(
            text = { Text("Play audio") },
            leadingIcon = {
              Icon(painterResource(R.drawable.play), contentDescription = null)
            },
            onClick = {
              showMenu = false
              onPlayClick()
            },
          )
          DropdownMenuItem(
            text = { Text(if (isSaved) "Remove from saved" else "Save for later") },
            leadingIcon = {
              Icon(
                painterResource(if (isSaved) R.drawable.check else R.drawable.add),
                contentDescription = null,
              )
            },
            onClick = {
              showMenu = false
              onToggleSave()
            },
          )
          if (onShareTimestamp != null) {
            DropdownMenuItem(
              text = { Text("Share timestamp") },
              leadingIcon = {
                Icon(painterResource(R.drawable.share), contentDescription = null)
              },
              onClick = {
                showMenu = false
                onShareTimestamp()
              },
            )
          }
          DropdownMenuItem(
            text = { Text("Add to queue") },
            leadingIcon = {
              Icon(painterResource(R.drawable.queue_music), contentDescription = null)
            },
            onClick = {
              showMenu = false
              onAddToQueue()
            },
          )
          DropdownMenuItem(
            text = { Text("Mark as played") },
            leadingIcon = {
              Icon(painterResource(R.drawable.check), contentDescription = null)
            },
            onClick = {
              showMenu = false
              onMarkPlayed()
            },
          )
          if (!showBrowseId.isNullOrBlank() && onGoToShow != null) {
            DropdownMenuItem(
              text = { Text("Go to show") },
              leadingIcon = {
                Icon(painterResource(R.drawable.radio), contentDescription = null)
              },
              onClick = {
                showMenu = false
                onGoToShow(showBrowseId)
              },
            )
          }
          if (onHideChannel != null) {
            DropdownMenuItem(
              text = { Text("Not interested · Hide channel") },
              leadingIcon = {
                Icon(painterResource(R.drawable.close), contentDescription = null)
              },
              onClick = {
                showMenu = false
                onHideChannel()
              },
            )
          }
        }
      }
    }
  }
}

/** Skeleton loader matching the 4x2 followed shows grid + 16:9 hero podcast cards. */
@Composable
fun PodcastFeedShimmer(modifier: Modifier = Modifier) {
  val brush = echo.music.iad1tya.ui.component.rememberCadenceShimmerBrush()
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    // 4x2 grid shimmer
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      repeat(2) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          repeat(4) {
            Box(
              modifier =
                Modifier.weight(1f)
                  .aspectRatio(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(brush),
            )
          }
        }
      }
    }

    // 16:9 hero card shimmers
    repeat(2) {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
          modifier = Modifier.width(190.dp).height(20.dp).clip(RoundedCornerShape(4.dp)).background(brush),
        )
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .aspectRatio(16f / 9f)
              .clip(RoundedCornerShape(10.dp))
              .background(brush),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(brush),
          )
          Spacer(Modifier.width(12.dp))
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.fillMaxWidth(0.8f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(brush))
            Box(modifier = Modifier.fillMaxWidth(0.45f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(brush))
          }
        }
      }
    }
  }
}

private val SHOW_AVATAR_PALETTE =
  listOf(
    Color(0xFF3E63DD),
    Color(0xFF0F766E),
    Color(0xFFB45309),
    Color(0xFF9D174D),
    Color(0xFF6D28D9),
    Color(0xFF1D4ED8),
    Color(0xFF15803D),
    Color(0xFFC2410C),
  )

/**
 * Circular channel/show logo for podcast episode cards.
 * Uses the real show/channel avatar URL when available and distinct from the episode thumbnail;
 * otherwise renders a clean colored initials circle so the video thumbnail is never repeated.
 */
@Composable
fun ShowChannelAvatar(
  name: String,
  avatarUrl: String?,
  episodeThumbnailUrl: String?,
  size: androidx.compose.ui.unit.Dp = 38.dp,
  modifier: Modifier = Modifier,
) {
  var failed by remember(avatarUrl) { mutableStateOf(false) }
  val validUrl =
    avatarUrl?.takeIf { it.isNotBlank() && it != episodeThumbnailUrl && !failed }
  val initials =
    remember(name) {
      val parts = name.trim().split(PODCAST_WHITESPACE_RE).filter { it.isNotBlank() }
      when {
        parts.isEmpty() -> "P"
        parts.size == 1 -> parts[0].take(1).uppercase()
        else -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
      }
    }
  val bg =
    remember(name) {
      val idx = kotlin.math.abs(name.ifBlank { "podcast" }.hashCode()) % SHOW_AVATAR_PALETTE.size
      SHOW_AVATAR_PALETTE[idx]
    }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(size)
        .clip(CircleShape)
        .background(bg),
  ) {
    if (validUrl != null) {
      AsyncImage(
        model = validUrl,
        contentDescription = name,
        contentScale = ContentScale.Crop,
        onError = { failed = true },
        modifier = Modifier.fillMaxSize().clip(CircleShape),
      )
    } else {
      Text(
        text = initials,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = (size.value * 0.36f).sp,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun HeroDurationBadgeLeaf(
  isAutoplayActive: Boolean,
  isScrubbing: Boolean,
  totalDurationMs: Long,
  scrubPositionMs: Long,
  previewPositionProvider: () -> Long,
  fallbackText: String?,
  modifier: Modifier = Modifier,
) {
  val text =
    when {
      isScrubbing && totalDurationMs > 0L -> makeTimeString(scrubPositionMs)
      isAutoplayActive && totalDurationMs > 0L ->
        makeTimeString((totalDurationMs - previewPositionProvider()).coerceAtLeast(0L))
      else -> fallbackText
    }
  if (text.isNullOrBlank()) return
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(6.dp))
        .background(Color.Black.copy(alpha = 0.72f))
        .padding(horizontal = 8.dp, vertical = 3.dp),
  ) {
    Text(
      text = text,
      color = Color.White,
      fontSize = 11.5.sp,
      fontWeight = FontWeight.SemiBold,
      style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
    )
  }
}

@Composable
private fun HeroTimelineScrubberLeaf(
  itemId: String,
  totalDurationMs: Long,
  isAutoplayActive: Boolean,
  isScrubbing: Boolean,
  scrubFraction: Float,
  episodeFinished: Boolean,
  episodeFraction: Float,
  previewPositionProvider: () -> Long,
  onScrubStart: (Float) -> Unit,
  onScrubChange: (Float) -> Unit,
  onScrubCancel: () -> Unit,
  onScrubEnd: (Float) -> Unit,
  onTapSeek: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val heroRtl =
    androidx.compose.ui.platform.LocalLayoutDirection.current ==
      androidx.compose.ui.unit.LayoutDirection.Rtl
  val displayFractionProvider: () -> Float =
    remember(isScrubbing, scrubFraction, totalDurationMs, isAutoplayActive, episodeFinished, episodeFraction, previewPositionProvider) {
      {
        when {
          isScrubbing -> scrubFraction.coerceIn(0f, 1f)
          totalDurationMs > 0L -> {
            val previewPos = previewPositionProvider()
            if (isAutoplayActive || previewPos > 0L) {
              (previewPos.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
            } else if (episodeFinished) 1f else episodeFraction.coerceIn(0f, 1f)
          }
          episodeFinished -> 1f
          else -> episodeFraction.coerceIn(0f, 1f)
        }
      }
    }

  var trackWidthPx by remember { mutableStateOf(0f) }
  val trackHeight = if (isScrubbing) 4.5.dp else 3.dp
  val thumbSize = if (isScrubbing) 14.dp else 10.dp
  val thumbSizePx = with(density) { thumbSize.toPx() }
  val trackHeightPx = with(density) { trackHeight.toPx() }

  Box(
    contentAlignment = Alignment.BottomStart,
    modifier =
      modifier.height(48.dp)
        .onSizeChanged { trackWidthPx = it.width.toFloat() },
  ) {

    // Hit zone excludes the trailing 68dp right-rail column so the white Play button NEVER seeks!
    Box(
      modifier =
        Modifier.align(Alignment.BottomStart)
          .fillMaxWidth()
          .padding(end = 68.dp)
          .height(48.dp)
          .cadenceSystemGestureExclusion()
          .pointerInput(itemId, totalDurationMs, heroRtl, trackWidthPx) {
            detectTapGestures { offset ->
              val denom = trackWidthPx.coerceAtLeast(1f)
              val rawF =
                (if (heroRtl) (offset.x + (denom - size.width)) / denom else offset.x / denom)
                  .coerceIn(0f, 1f)
              onTapSeek(if (heroRtl) 1f - rawF else rawF)
            }
          }
          .pointerInput(itemId, totalDurationMs, heroRtl, trackWidthPx) {
            detectHorizontalDragGestures(
              onDragStart = { startOffset ->
                val denom = trackWidthPx.coerceAtLeast(1f)
                val rawF =
                  (if (heroRtl) (startOffset.x + (denom - size.width)) / denom else startOffset.x / denom)
                    .coerceIn(0f, 1f)
                onScrubStart(if (heroRtl) 1f - rawF else rawF)
              },
              onHorizontalDrag = { change, _ ->
                change.consume()
                val denom = trackWidthPx.coerceAtLeast(1f)
                val rawF =
                  (if (heroRtl) (change.position.x + (denom - size.width)) / denom else change.position.x / denom)
                    .coerceIn(0f, 1f)
                onScrubChange(if (heroRtl) 1f - rawF else rawF)
              },
              onDragCancel = onScrubCancel,
              onDragEnd = { onScrubEnd(scrubFraction.coerceIn(0f, 1f)) },
            )
          },
    )

    // Background track (full edge-to-edge width)
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(trackHeight)
          .background(Color.White.copy(alpha = 0.28f)),
    )
    // Played green track (reads previewPositionProvider inside graphicsLayer to avoid per-frame recomposition)
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(trackHeight)
          .graphicsLayer {
            val f = displayFractionProvider().coerceAtLeast(0.01f)
            scaleX = f
            transformOrigin =
              androidx.compose.ui.graphics.TransformOrigin(if (heroRtl) 1f else 0f, 0.5f)
          }
          .background(CadenceTokens.positive),
    )
    // Draggable green thumb dot
    if (episodeFraction > 0f || episodeFinished || isScrubbing || isAutoplayActive) {
      Box(
        modifier =
          Modifier.align(Alignment.BottomStart)
            .offset {
              val f = displayFractionProvider()
              val visualFraction = if (heroRtl) 1f - f else f
              val offsetX =
                (trackWidthPx * visualFraction - thumbSizePx / 2f)
                  .coerceIn(0f, (trackWidthPx - thumbSizePx).coerceAtLeast(0f))
              IntOffset(
                offsetX.roundToInt(),
                (thumbSizePx / 2f - trackHeightPx / 2f).roundToInt(),
              )
            }
            .size(thumbSize)
            .graphicsLayer {
              val s = if (isScrubbing) 1.15f else 1f
              scaleX = s
              scaleY = s
            }
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(CadenceTokens.positive),
      )
    }
  }
}
