package echo.music.iad1tya.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.SongWithStats
import echo.music.iad1tya.viewmodels.PastArtistSummary
import echo.music.iad1tya.viewmodels.PastPeriodSummary
import echo.music.iad1tya.viewmodels.StatsAggregation
import echo.music.iad1tya.viewmodels.StatsRankTrend
import kotlin.math.abs

internal object StatsPalette {
  val Canvas: Color
    @Composable get() = MaterialTheme.colorScheme.background
  val Card: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceContainer
  val CardHover: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh
  val Border: Color
    @Composable get() = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
  val BorderHover: Color
    @Composable get() = MaterialTheme.colorScheme.outlineVariant
  val Divider: Color
    @Composable get() = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
  val TextPrimary: Color
    @Composable get() = MaterialTheme.colorScheme.onSurface
  val TextSecondary: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
  val TextMuted: Color
    @Composable get() = echo.music.iad1tya.ui.theme.CadenceTokens.textTertiary
  val UpGreen = Color(0xFF74D6A6)
  val DownCoral = Color(0xFFFF7B86)
  val NewBlue: Color
    @Composable get() = MaterialTheme.colorScheme.primary
}

internal fun formatMinutesShort(ms: Long): String {
  val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
  return when {
    totalMinutes >= 60L -> {
      val hrs = totalMinutes / 60L
      val mins = totalMinutes % 60L
      if (mins == 0L) "${hrs}h" else "${hrs}h ${mins}m"
    }
    totalMinutes > 0L -> "${totalMinutes}m"
    ms > 0L -> "<1m"
    else -> "0m"
  }
}

internal fun formatHeroMinutesNumber(ms: Long): Pair<String, String?> {
  val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
  return when {
    totalMinutes >= 600L -> "${totalMinutes / 60L}" to "hours listened"
    totalMinutes >= 60L -> "${totalMinutes / 60L}h ${totalMinutes % 60L}m" to null
    totalMinutes > 0L -> "$totalMinutes" to null
    ms > 0L -> "<1" to null
    else -> "0" to null
  }
}

internal fun highResArtistUrl(raw: String?): String? {
  val url = raw?.trim().orEmpty()
  if (url.isEmpty()) return null
  if (!url.contains("googleusercontent.com", ignoreCase = true)) return url
  return url.replace(Regex("=w\\d+-h\\d+[^?]*$"), "=w544-h544-l90-rj")
    .replace(Regex("=s\\d+[^?]*$"), "=s544-c-k-c0x00ffffff-no-rj")
}

@Composable
internal fun rememberThumbRequest(url: String?, size: Dp): ImageRequest? {
  val context = LocalPlatformContext.current
  val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }
  return remember(url, sizePx) {
    val clean = url?.takeIf { it.isNotBlank() } ?: return@remember null
    ImageRequest.Builder(context)
      .data(clean)
      .size(sizePx)
      .precision(Precision.INEXACT)
      .crossfade(false)
      .build()
  }
}

@Composable
fun ArtistCircleAvatar(
  name: String,
  imageUrl: String?,
  size: androidx.compose.ui.unit.Dp,
  modifier: Modifier = Modifier,
) {
  val resolvedUrl = remember(imageUrl) { highResArtistUrl(imageUrl) }
  val initials = remember(name) {
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
  }
  val bgPalette = remember {
    listOf(
      Color(0xFF2C3E50),
      Color(0xFF3A3042),
      Color(0xFF263B3A),
      Color(0xFF3F332B),
      Color(0xFF2A324B),
    )
  }
  val fallbackBg = remember(name) { bgPalette[kotlin.math.abs(name.hashCode()) % bgPalette.size] }
  val request = rememberThumbRequest(resolvedUrl, size)

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .background(fallbackBg),
  ) {
    Text(
      text = initials,
      color = Color.White.copy(alpha = 0.85f),
      fontSize = (size.value * 0.34f).sp,
      fontWeight = FontWeight.SemiBold,
    )
    if (request != null) {
      AsyncImage(
        model = request,
        contentDescription = name,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape),
      )
    }
  }
}

@Composable
internal fun formatDeltaLabel(
  currentMs: Long,
  prevMs: Long?,
  comparisonLabel: String,
): Pair<String, Color>? {
  if (prevMs == null || prevMs <= 0L || comparisonLabel.isBlank()) return null
  val diffMs = currentMs - prevMs
  val diffMin = diffMs / 60_000L
  val pct = ((diffMs.toDouble() / prevMs.toDouble()) * 100.0).toInt()
  return when {
    diffMin > 0L -> "▲ +${formatMinutesShort(diffMs)} (+${pct}%) vs $comparisonLabel" to StatsPalette.UpGreen
    diffMin < 0L -> "▼ -${formatMinutesShort(abs(diffMs))} (${pct}%) vs $comparisonLabel" to StatsPalette.DownCoral
    else -> null
  }
}

@Composable
fun TrendBadge(trend: StatsRankTrend?, modifier: Modifier = Modifier) {
  if (trend !is StatsRankTrend.Up && trend !is StatsRankTrend.Down) return
  val isUp = trend is StatsRankTrend.Up
  val count = if (trend is StatsRankTrend.Up) trend.positions else (trend as StatsRankTrend.Down).positions
  val fg = if (isUp) StatsPalette.UpGreen else StatsPalette.DownCoral
  val symbol = if (isUp) "▲" else "▼"
  Text(
    text = "$symbol $count",
    color = fg,
    fontSize = 11.sp,
    fontWeight = FontWeight.SemiBold,
    style = TextStyle(fontFeatureSettings = "tnum"),
    modifier = modifier.padding(horizontal = 4.dp),
  )
}

internal fun formatPlaysCount(plays: Int): String =
  "$plays ${if (plays == 1) "play" else "plays"}"

internal fun formatPlaysDeltaLabel(
  currentPlays: Int,
  prevPlays: Int?,
  comparisonLabel: String,
): Pair<String, Color>? {
  if (prevPlays == null || comparisonLabel.isBlank()) return null
  val diff = currentPlays - prevPlays
  return when {
    diff > 0 -> "▲ +$diff ${if (diff == 1) "play" else "plays"} vs $comparisonLabel" to StatsPalette.UpGreen
    diff < 0 -> "▼ $diff ${if (abs(diff) == 1) "play" else "plays"} vs $comparisonLabel" to StatsPalette.DownCoral
    else -> null
  }
}

@Composable
fun TotalPlaysHeroCard(
  totalPlays: Int,
  prevPlays: Int?,
  comparisonLabel: String,
  isPodcastMode: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val delta = formatPlaysDeltaLabel(totalPlays, prevPlays, comparisonLabel)
  Surface(
    color = StatsPalette.Card,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(0.75.dp, StatsPalette.Border),
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick),
  ) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
      Text(
        text = if (isPodcastMode) "Episode plays" else "Total plays",
        color = StatsPalette.TextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
      )
      Spacer(Modifier.height(4.dp))
      Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = totalPlays.toString(),
          color = StatsPalette.TextPrimary,
          fontSize = 42.sp,
          fontWeight = FontWeight.Bold,
          lineHeight = 46.sp,
          style = TextStyle(fontFeatureSettings = "tnum"),
        )
        Text(
          text = if (totalPlays == 1) "play" else "plays",
          color = StatsPalette.TextSecondary,
          fontSize = 15.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(bottom = 8.dp),
        )
      }
      if (delta != null) {
        Spacer(Modifier.height(6.dp))
        Text(
          text = delta.first,
          color = delta.second,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          style = TextStyle(fontFeatureSettings = "tnum"),
        )
      }
    }
  }
}

@Composable
fun StatsBentoOverviewGrid(
  totalPlayTimeMs: Long,
  prevPlayTimeMs: Long?,
  totalPlays: Int,
  prevPlays: Int?,
  comparisonLabel: String,
  topSong: SongWithStats?,
  topArtist: PastArtistSummary?,
  topArtistTrend: StatsRankTrend?,
  isPodcastMode: Boolean,
  onTimeClick: () -> Unit,
  onTopSongClick: () -> Unit,
  onTopArtistClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val (heroNumber, heroOverrideLabel) = formatHeroMinutesNumber(totalPlayTimeMs)
  val totalMinutes = (totalPlayTimeMs / 60_000L).coerceAtLeast(0L)
  val timeLabel =
    when {
      heroOverrideLabel != null -> heroOverrideLabel
      totalMinutes >= 60L -> "Time listened"
      else -> "Minutes listened"
    }
  val timeDelta =
    if (isPodcastMode) {
      formatDeltaLabel(totalPlayTimeMs, prevPlayTimeMs, comparisonLabel)
    } else {
      formatPlaysDeltaLabel(totalPlays, prevPlays, comparisonLabel)
    }

  Row(
    modifier = modifier.fillMaxWidth().height(IntrinsicSize.Max),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Left column: Time listened + Top artist / Top show
    Column(
      modifier = Modifier.weight(1f).fillMaxHeight(),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        color = StatsPalette.Card,
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onTimeClick),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text(
            text = timeLabel,
            color = StatsPalette.TextSecondary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
          )
          Spacer(Modifier.height(4.dp))
          Text(
            text = heroNumber,
            color = StatsPalette.TextPrimary,
            fontSize = if (heroNumber.length > 4) 28.sp else 36.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = if (heroNumber.length > 4) 32.sp else 40.sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
          )
          if (timeDelta != null) {
            Spacer(Modifier.height(4.dp))
            Text(
              text = timeDelta.first.substringBefore(" vs "),
              color = timeDelta.second,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = TextStyle(fontFeatureSettings = "tnum"),
            )
          }
        }
      }

      if (topArtist != null) {
        Surface(
          color = StatsPalette.Card,
          shape = RoundedCornerShape(16.dp),
          modifier =
            Modifier.fillMaxWidth()
              .weight(1f, fill = true)
              .clip(RoundedCornerShape(16.dp))
              .clickable(onClick = onTopArtistClick),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = if (isPodcastMode) "Top show" else "Top artist",
                  color = StatsPalette.TextSecondary,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.Medium,
                )
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = null,
                  tint = StatsPalette.TextSecondary,
                  modifier = Modifier.size(18.dp),
                )
              }
              Spacer(Modifier.height(2.dp))
              Text(
                text = topArtist.name,
                color = StatsPalette.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (isPodcastMode) {
                Text(
                  text = formatMinutesShort(topArtist.timeListenedMs),
                  color = StatsPalette.TextMuted,
                  fontSize = 11.5.sp,
                  style = TextStyle(fontFeatureSettings = "tnum"),
                )
              } else if (topArtistTrend is StatsRankTrend.Up || topArtistTrend is StatsRankTrend.Down) {
                TrendBadge(trend = topArtistTrend, modifier = Modifier.padding(top = 2.dp))
              }
            }
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
              ArtistCircleAvatar(
                name = topArtist.name,
                imageUrl = topArtist.thumbnailUrl,
                size = 96.dp,
              )
            }
          }
        }
      }
    }

    // Right column: Top song / Top episode
    if (topSong != null) {
      Surface(
        color = StatsPalette.Card,
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier.weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onTopSongClick),
      ) {
        Column(
          modifier = Modifier.fillMaxHeight().padding(14.dp),
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = if (isPodcastMode) "Top episode" else "Top song",
                color = StatsPalette.TextSecondary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
              )
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = StatsPalette.TextSecondary,
                modifier = Modifier.size(18.dp),
              )
            }
            Spacer(Modifier.height(2.dp))
            Text(
              text = topSong.title,
              color = StatsPalette.TextPrimary,
              fontSize = 17.sp,
              lineHeight = 21.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
              text =
                if (isPodcastMode) formatMinutesShort(topSong.timeListened ?: 0L)
                else formatPlaysCount(topSong.songCountListened ?: 0),
              color = StatsPalette.TextMuted,
              fontSize = 11.5.sp,
              style = TextStyle(fontFeatureSettings = "tnum"),
            )
          }
          Spacer(Modifier.height(12.dp))
          AsyncImage(
            model = rememberThumbRequest(topSong.thumbnailUrl, 160.dp),
            contentDescription = topSong.title,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp)),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TopRankedSongsCard(
  songs: List<SongWithStats>,
  trends: Map<String, StatsRankTrend>,
  activeSongId: String?,
  title: String,
  isPodcastMode: Boolean,
  onShuffleTop: (() -> Unit)?,
  onShowAll: (() -> Unit)? = null,
  onPlaySong: (Int, SongWithStats) -> Unit,
  onOpenSongMenu: (Int, SongWithStats) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (songs.isEmpty()) return
  val visibleSongs = songs.take(StatsAggregation.PREVIEW_LIMIT)

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f),
      ) {
        Text(
          text = title,
          color = StatsPalette.TextPrimary,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!isPodcastMode && onShuffleTop != null) {
          IconButton(onClick = onShuffleTop, modifier = Modifier.size(34.dp)) {
            Icon(
              imageVector = Icons.Filled.Shuffle,
              contentDescription = "Shuffle top songs",
              tint = StatsPalette.TextSecondary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
      if (onShowAll != null) {
        echo.music.iad1tya.ui.component.CadenceSectionActionLink(onClick = onShowAll)
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      visibleSongs.forEachIndexed { idx, song ->
        val isActive = song.id == activeSongId
        val metric =
          if (isPodcastMode) formatMinutesShort(song.timeListened ?: 0L)
          else formatPlaysCount(song.songCountListened ?: 0)
        val thumbReq = rememberThumbRequest(song.thumbnailUrl, 50.dp)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .combinedClickable(
                onClick = { onPlaySong(idx, song) },
                onLongClick = { onOpenSongMenu(idx, song) },
              )
              .padding(start = 2.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
        ) {
          Text(
            text = "${idx + 1}",
            color = if (idx == 0) StatsPalette.TextPrimary else StatsPalette.TextSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(24.dp),
          )
          AsyncImage(
            model = thumbReq,
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Text(
              text = song.title,
              color = if (isActive) StatsPalette.UpGreen else StatsPalette.TextPrimary,
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
              text =
                buildString {
                  song.artistName?.takeIf { it.isNotBlank() }?.let { append("$it • ") }
                  append(metric)
                },
              color = StatsPalette.TextSecondary,
              fontSize = 12.5.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = TextStyle(fontFeatureSettings = "tnum"),
            )
          }
          TrendBadge(trend = trends[song.id])
          IconButton(onClick = { onOpenSongMenu(idx, song) }, modifier = Modifier.size(40.dp)) {
            Icon(
              imageVector = Icons.Filled.MoreVert,
              contentDescription = if (isPodcastMode) "Episode options" else "Song options",
              tint = StatsPalette.TextSecondary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TopRankedArtistsCard(
  artists: List<PastArtistSummary>,
  trends: Map<String, StatsRankTrend>,
  title: String = "Top artists",
  isPodcastMode: Boolean = false,
  onShowAll: (() -> Unit)? = null,
  onOpenArtist: (PastArtistSummary) -> Unit,
  onOpenArtistMenu: (PastArtistSummary) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (artists.isEmpty()) return
  val visibleArtists = artists.take(StatsAggregation.PREVIEW_LIMIT)

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = title,
        color = StatsPalette.TextPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f),
      )
      if (onShowAll != null) {
        echo.music.iad1tya.ui.component.CadenceSectionActionLink(onClick = onShowAll)
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      visibleArtists.forEachIndexed { idx, artist ->
        val metric =
          if (isPodcastMode) formatMinutesShort(artist.timeListenedMs)
          else formatPlaysCount(artist.playCount)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .combinedClickable(
                onClick = { onOpenArtist(artist) },
                onLongClick = { onOpenArtistMenu(artist) },
              )
              .padding(start = 2.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
        ) {
          Text(
            text = "${idx + 1}",
            color = if (idx == 0) StatsPalette.TextPrimary else StatsPalette.TextSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(24.dp),
          )
          ArtistCircleAvatar(
            name = artist.name,
            imageUrl = artist.thumbnailUrl,
            size = 50.dp,
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Text(
              text = artist.name,
              color = StatsPalette.TextPrimary,
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
              text = metric,
              color = StatsPalette.TextSecondary,
              fontSize = 12.5.sp,
              style = TextStyle(fontFeatureSettings = "tnum"),
            )
          }
          TrendBadge(trend = trends[artist.id])
          IconButton(onClick = { onOpenArtistMenu(artist) }, modifier = Modifier.size(40.dp)) {
            Icon(
              imageVector = Icons.Filled.MoreVert,
              contentDescription = if (isPodcastMode) "Show options" else "Artist options",
              tint = StatsPalette.TextSecondary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
fun PastPeriodCard(
  summary: PastPeriodSummary,
  isPodcastMode: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val thumbReq = rememberThumbRequest(summary.topSong?.thumbnailUrl, 52.dp)
  Surface(
    color = StatsPalette.Card,
    shape = RoundedCornerShape(14.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(12.dp),
    ) {
      AsyncImage(
        model = thumbReq,
        contentDescription = summary.topSong?.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)),
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = summary.label,
          color = StatsPalette.TextPrimary,
          fontSize = 15.5.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        summary.topSong?.let {
          Text(
            text = it.title,
            color = StatsPalette.TextSecondary,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(Modifier.height(2.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text =
              if (isPodcastMode) formatMinutesShort(summary.totalPlayTimeMs)
              else formatPlaysCount(summary.totalPlays),
            color = StatsPalette.TextMuted,
            fontSize = 12.sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
          )
          if (isPodcastMode) {
            val dMs = summary.deltaVsPreviousMs
            if (dMs != null && abs(dMs) >= 60_000L) {
              Text(
                text = if (dMs > 0L) "▲ +${formatMinutesShort(dMs)}" else "▼ -${formatMinutesShort(abs(dMs))}",
                color = if (dMs > 0L) StatsPalette.UpGreen else StatsPalette.DownCoral,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
              )
            }
          } else {
            val d = summary.deltaVsPreviousPlays
            if (d != null && d != 0) {
              Text(
                text = if (d > 0) "▲ +$d" else "▼ $d",
                color = if (d > 0) StatsPalette.UpGreen else StatsPalette.DownCoral,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
              )
            }
          }
        }
      }
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = "Open period details",
        tint = StatsPalette.TextSecondary,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsInfoSheet(onDismiss: () -> Unit) {
  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    contentColor = StatsPalette.TextPrimary,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "How Listening Stats Work",
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = StatsPalette.TextPrimary,
      )
      Text(
        text = "Cadence tracks your play counts privately on this device. Nothing is uploaded anywhere.",
        fontSize = 14.sp,
        color = StatsPalette.TextSecondary,
        lineHeight = 20.sp,
      )
      Text(
        text = "Music ranks your top 10 songs and artists by play count. Podcasts rank your top 10 episodes and shows by total time listened. Rank arrows (▲, ▼) compare against the previous period.",
        fontSize = 14.sp,
        color = StatsPalette.TextSecondary,
        lineHeight = 20.sp,
      )
      Spacer(Modifier.height(16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodDetailSheet(
  summary: PastPeriodSummary,
  isPodcastMode: Boolean,
  onPlaySong: (SongWithStats) -> Unit,
  onOpenArtist: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    contentColor = StatsPalette.TextPrimary,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Column {
        Text(
          text = summary.label,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          color = StatsPalette.TextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text =
            if (isPodcastMode) formatMinutesShort(summary.totalPlayTimeMs)
            else formatPlaysCount(summary.totalPlays),
          fontSize = 13.5.sp,
          color = StatsPalette.TextSecondary,
          style = TextStyle(fontFeatureSettings = "tnum"),
        )
      }

      if (summary.topSongs.isNotEmpty()) {
        Text(
          text = if (isPodcastMode) "Top podcast episodes" else "Top songs",
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = StatsPalette.TextPrimary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          summary.topSongs.take(StatsAggregation.TOP_LIMIT).forEachIndexed { idx, song ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable {
                    onPlaySong(song)
                    onDismiss()
                  }
                  .padding(vertical = 4.dp),
            ) {
              Text(
                text = "${idx + 1}",
                color = StatsPalette.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(22.dp),
              )
              AsyncImage(
                model = rememberThumbRequest(song.thumbnailUrl, 40.dp),
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)),
              )
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = song.title,
                  color = StatsPalette.TextPrimary,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    if (isPodcastMode) formatMinutesShort(song.timeListened ?: 0L)
                    else formatPlaysCount(song.songCountListened ?: 0),
                  color = StatsPalette.TextSecondary,
                  fontSize = 12.sp,
                  style = TextStyle(fontFeatureSettings = "tnum"),
                )
              }
            }
          }
        }
      }

      if (summary.topArtists.isNotEmpty()) {
        Text(
          text = if (isPodcastMode) "Top shows" else "Top artists",
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = StatsPalette.TextPrimary,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          summary.topArtists.take(4).forEach { artist ->
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier =
                Modifier.weight(1f)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable {
                    onOpenArtist(artist.id)
                    onDismiss()
                  }
                  .padding(vertical = 6.dp),
            ) {
              ArtistCircleAvatar(
                name = artist.name,
                imageUrl = artist.thumbnailUrl,
                size = 48.dp,
              )
              Spacer(Modifier.height(6.dp))
              Text(
                text = artist.name,
                color = StatsPalette.TextPrimary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}

@Composable
fun StatsEmptyState(
  isPodcastMode: Boolean,
  onExplore: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier.size(56.dp)
          .clip(CircleShape)
          .background(StatsPalette.Card),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Filled.GraphicEq,
        contentDescription = null,
        tint = StatsPalette.NewBlue,
        modifier = Modifier.size(28.dp),
      )
    }
    Text(
      text = if (isPodcastMode) "No podcast plays yet" else "Start listening to build your stats",
      color = StatsPalette.TextPrimary,
      fontSize = 17.sp,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
    )
    Text(
      text =
        if (isPodcastMode) "Play episodes to see your top 10 podcast episodes and weekly trends."
        else "Play songs to see your top 10 tracks, top 10 artists, and weekly trends.",
      color = StatsPalette.TextSecondary,
      fontSize = 13.5.sp,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(4.dp))
    Surface(
      color = Color.White,
      shape = CircleShape,
      modifier = Modifier.clip(CircleShape).clickable(onClick = onExplore),
    ) {
      Text(
        text = if (isPodcastMode) "Explore podcasts" else "Explore music",
        color = MaterialTheme.colorScheme.onPrimary,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
      )
    }
  }
}
