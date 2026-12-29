package echo.music.iad1tya.ui.player.podcast

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.innertube.models.SongItem
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.makeTimeString

/**
 * Below-the-fold Spotify-style podcast cards inside the unified Player sheet:
 * 1. Chapters card with "Show all"
 * 2. About the episode card
 * 3. About the podcast card (with Follow/Following)
 * 4. Read along synced transcript card
 * 5. Related videos horizontal 16:9 shelf
 */
@Composable
fun PodcastChaptersPreviewCard(
  chapters: List<PodcastChapterItem>,
  currentPositionMs: Long,
  onSeekTo: (Long) -> Unit,
  onShowAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (chapters.isEmpty()) return
  val activeIdx = findActiveChapterIndex(chapters, currentPositionMs)
  val preview = chapters.take(4)

  Surface(
    color = Color(0xFF1A1A1D),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Chapters",
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
        echo.music.iad1tya.ui.component.CadenceSectionActionLink(
          onClick = onShowAll,
        )
      }

      preview.forEachIndexed { idx, ch ->
        val isActive = idx == activeIdx
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable { onSeekTo(ch.startMs) }
              .padding(vertical = 4.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.width(56.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.08f)),
          ) {
            if (!ch.thumbnailUrl.isNullOrBlank()) {
              AsyncImage(
                model = ch.thumbnailUrl,
                contentDescription = ch.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = if (isActive) CadenceTokens.positive else Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp),
              )
            }
          }
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = ch.title,
              fontSize = 14.sp,
              fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
              color = if (isActive) CadenceTokens.positive else Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (ch.durationMs > 0L) "${ch.durationMs / 60_000L} min"
                else makeTimeString(ch.startMs),
              fontSize = 12.sp,
              color = Color.White.copy(alpha = 0.6f),
            )
          }
          if (isActive) {
            Box(
              modifier =
                Modifier.padding(end = 4.dp)
                  .size(8.dp)
                  .clip(CircleShape)
                  .background(CadenceTokens.positive),
            )
          }
        }
      }
    }
  }
}

@Composable
fun PodcastAboutEpisodeCard(
  title: String,
  dateLabel: String?,
  description: String?,
  isSaved: Boolean,
  onToggleSave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }

  Surface(
    color = Color(0xFF1A1A1D),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = "About the episode",
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          if (!dateLabel.isNullOrBlank()) {
            val formattedDate =
              remember(dateLabel) {
                val iso = Regex("""^(\d{4})-(\d{2})-(\d{2})""").find(dateLabel.trim())
                if (iso != null) {
                  val months =
                    listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                  val year = iso.groupValues[1]
                  val monthIdx = (iso.groupValues[2].toIntOrNull() ?: 1) - 1
                  val day = iso.groupValues[3].toIntOrNull() ?: 1
                  "$day ${months.getOrElse(monthIdx) { "" }} $year".trim()
                } else {
                  dateLabel
                }
              }
            Spacer(Modifier.height(2.dp))
            Text(
              text = formattedDate,
              fontSize = 12.sp,
              color = Color.White.copy(alpha = 0.6f),
            )
          }
        }
        Spacer(Modifier.width(12.dp))
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .clip(CircleShape)
              .clickable(onClick = onToggleSave),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(32.dp)
                .clip(CircleShape)
                .background(if (isSaved) CadenceTokens.positive else Color.White.copy(alpha = 0.14f)),
          ) {
            Icon(
              imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
              contentDescription = if (isSaved) "Saved episode" else "Save episode",
              tint = if (isSaved) Color.Black else Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      if (!description.isNullOrBlank()) {
        val canExpand = description.length > 130 || description.count { it == '\n' } >= 2
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = description,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = Color.White.copy(alpha = 0.74f),
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable(enabled = canExpand) { expanded = !expanded },
          )
          if (canExpand) {
            Text(
              text = if (expanded) "Show less" else "See more",
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .clickable { expanded = !expanded }
                  .padding(vertical = 2.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
fun PodcastAboutShowCard(
  showName: String,
  thumbnailUrl: String?,
  description: String?,
  isFollowing: Boolean,
  onToggleFollow: () -> Unit,
  onOpenShow: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }

  Surface(
    color = Color(0xFF1A1A1D),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier.fillMaxWidth().clickable(onClick = onOpenShow),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = "About the podcast",
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        AsyncImage(
          model = thumbnailUrl,
          contentDescription = showName,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(48.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.08f)),
        )
        Spacer(Modifier.width(12.dp))
        Text(
          text = showName,
          fontSize = 15.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color.White,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        OutlinedButton(
          onClick = onToggleFollow,
          shape = RoundedCornerShape(999.dp),
          colors =
            ButtonDefaults.outlinedButtonColors(
              containerColor = if (isFollowing) Color.White.copy(alpha = 0.08f) else Color.White,
              contentColor = if (isFollowing) Color.White else Color.Black,
            ),
          modifier = Modifier.height(40.dp),
        ) {
          Text(
            text = if (isFollowing) "Following" else "Follow",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      if (!description.isNullOrBlank()) {
        val canExpand = description.length > 130 || description.count { it == '\n' } >= 2
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = description,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = Color.White.copy(alpha = 0.72f),
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable(enabled = canExpand) { expanded = !expanded },
          )
          if (canExpand) {
            Text(
              text = if (expanded) "Show less" else "See more",
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .clickable { expanded = !expanded }
                  .padding(vertical = 2.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
fun PodcastReadAlongCard(
  lines: List<PodcastTranscriptLine>,
  currentPositionMs: Long,
  accentColor: Color = Color(0xFF4A4A4F),
  @Suppress("UNUSED_PARAMETER") onShare: () -> Unit = {},
  onExpand: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (lines.isEmpty()) return
  val activeIdx = findActiveTranscriptIndex(lines, currentPositionMs).coerceAtLeast(0)

  Surface(
    color = accentColor,
    shape = RoundedCornerShape(18.dp),
    modifier =
      modifier.fillMaxWidth()
        .heightIn(min = 220.dp)
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onExpand),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Read along",
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(34.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.24f))
              .clickable(onClick = onExpand),
        ) {
          Icon(
            imageVector = Icons.Rounded.OpenInFull,
            contentDescription = "Expand transcript",
            tint = Color.White,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      AnimatedContent(
        targetState = activeIdx,
        transitionSpec = {
          (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 }) togetherWith
            (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 4 })
        },
        label = "readAlongLine",
      ) { idx ->
        val prev = lines.getOrNull(idx - 1)
        val current = lines.getOrNull(idx)
        val upcoming = lines.getOrNull(idx + 1)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (prev != null) {
            Text(
              text = prev.text,
              fontSize = 16.sp,
              lineHeight = 22.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White.copy(alpha = 0.48f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (current != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = current.text,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
              )
              val meta =
                buildString {
                  append(makeTimeString(current.startMs))
                  if (!current.speaker.isNullOrBlank()) {
                    append(" • ")
                    append(current.speaker)
                  }
                }
              Text(
                text = meta,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.72f),
              )
            }
          }
          if (upcoming != null) {
            Text(
              text = upcoming.text,
              fontSize = 16.sp,
              lineHeight = 22.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White.copy(alpha = 0.55f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
fun PodcastRelatedVideosCard(
  items: List<SongItem>,
  onPlayItem: (SongItem) -> Unit,
  creatorName: String? = null,
  titleOverride: String? = null,
  onSeeAllClick: (() -> Unit)? = null,
  maxItems: Int = 12,
  modifier: Modifier = Modifier,
) {
  if (items.isEmpty()) return

  Surface(
    color = Color(0xFF1A1A1D),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      ) {
        Text(
          text =
            titleOverride
              ?: if (!creatorName.isNullOrBlank()) "More from $creatorName" else "Related videos",
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (onSeeAllClick != null) {
          Text(
            text = "See all",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = echo.music.iad1tya.ui.theme.CadenceTokens.accent,
            modifier =
              Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onSeeAllClick)
                .padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
      ) {
        items.take(maxItems).forEach { item ->
          Column(
            modifier =
              Modifier.width(230.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onPlayItem(item) },
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .aspectRatio(16f / 9f)
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color.White.copy(alpha = 0.08f)),
            ) {
              AsyncImage(
                model = item.thumbnail,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
              )
              item.duration?.takeIf { it > 0 }?.let { durSec ->
                Surface(
                  color = Color.Black.copy(alpha = 0.72f),
                  shape = RoundedCornerShape(6.dp),
                  modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                ) {
                  Text(
                    text = makeTimeString(durSec * 1000L),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = "Play",
                  tint = Color.Black,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            Spacer(Modifier.height(6.dp))
            Text(
              text = item.title,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = item.artists.joinToString { it.name },
              fontSize = 12.sp,
              color = Color.White.copy(alpha = 0.6f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}
