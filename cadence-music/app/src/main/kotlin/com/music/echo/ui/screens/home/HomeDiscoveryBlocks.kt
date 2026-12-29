package echo.music.iad1tya.ui.screens.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.pages.MoodAndGenres

/**
 * Archetype 6: 4-Row Snapping Horizontal Quick Picks List + Play All pill.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickPicksSwipeList(
  title: String,
  songs: List<SongItem>,
  activeMediaId: String?,
  isPlaying: Boolean,
  onPlayAll: () -> Unit,
  onSongClick: (SongItem) -> Unit,
  onSongMoreClick: (SongItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val screenWidth = LocalConfiguration.current.screenWidthDp.dp
  val columnWidth = (screenWidth - 48.dp).coerceIn(280.dp, 380.dp)
  val gridState = rememberLazyGridState()
  val snap = rememberSnapFlingBehavior(lazyGridState = gridState)
  val rowCount = minOf(4, songs.size).coerceAtLeast(1)
  val primary = MaterialTheme.colorScheme.primary
  val onPrimary = MaterialTheme.colorScheme.onPrimary

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
      Text(
        text = title,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
      )
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(34.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClick = onPlayAll),
      ) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = androidx.compose.ui.res.stringResource(echo.music.iad1tya.R.string.play_all),
          tint = Color.Black,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    Spacer(Modifier.height(6.dp))

    LazyHorizontalGrid(
      state = gridState,
      flingBehavior = snap,
      rows = GridCells.Fixed(rowCount),
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxWidth().height(56.dp * rowCount),
    ) {
      items(items = songs, key = { "qp_${it.id}" }) { song ->
        val isActive = song.id == activeMediaId
        val url = HomeFeedComposer.upgradeSquareThumbnail(song.thumbnail)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.width(columnWidth)
              .height(54.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(
                if (isActive) primary.copy(alpha = 0.14f) else Color.Transparent,
              )
              .combinedClickable(
                onClick = { onSongClick(song) },
                onLongClick = { onSongMoreClick(song) },
              )
              .padding(horizontal = if (isActive) 6.dp else 0.dp, vertical = 3.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(44.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
          ) {
            Icon(
              imageVector = Icons.Rounded.MusicNote,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
              modifier = Modifier.size(20.dp),
            )
            AsyncImage(
              model = remember(url) { ImageRequest.Builder(context).data(url).size(156).build() },
              contentDescription = song.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              if (isActive && isPlaying) {
                Icon(
                  imageVector = Icons.Rounded.GraphicEq,
                  contentDescription = null,
                  tint = primary,
                  modifier = Modifier.size(15.dp).padding(end = 4.dp),
                )
              }
              Text(
                text = song.title,
                color = if (isActive) primary else MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = song.artists.joinToString(", ") { it.name },
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = { onSongMoreClick(song) },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.MoreVert,
              contentDescription = "More options",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}

/**
 * Archetype 7: 2-Row Mood & Genres Discovery Grid (visual palate cleanser between cover shelves).
 */
@Composable
fun MoodDiscoveryGrid(
  moods: List<MoodAndGenres.Item>,
  onMoodClick: (MoodAndGenres.Item) -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
      Text(
        text = androidx.compose.ui.res.stringResource(echo.music.iad1tya.R.string.moods_and_genres),
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
      )
      echo.music.iad1tya.ui.component.CadenceSectionActionLink(
        onClick = onMoreClick,
      )
    }

    Spacer(Modifier.height(10.dp))

    LazyHorizontalGrid(
      rows = GridCells.Fixed(2),
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().height(118.dp),
    ) {
      items(items = moods, key = { "mood_${it.title}" }) { mood ->
        val accent = remember(mood.stripeColor) { Color(mood.stripeColor) }
        val cardShape = remember { RoundedCornerShape(6.dp) }
        Box(
          contentAlignment = Alignment.CenterStart,
          modifier =
            Modifier.width(156.dp)
              .height(54.dp)
              .clip(cardShape)
              .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                  colors = listOf(accent.copy(alpha = 0.34f), echo.music.iad1tya.ui.theme.CadenceTokens.surfaceCard),
                ),
              )
              .border(
                width = 0.75.dp,
                color = Color.White.copy(alpha = 0.09f),
                shape = cardShape,
              )
              .clickable { onMoodClick(mood) }
              .padding(horizontal = 14.dp),
        ) {
          Text(
            text = mood.title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

/**
 * Archetype 8: Native 16:9 Music Videos Shelf (keeps video thumbnails in their natural aspect ratio).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NativeVideoShelf(
  title: String,
  videos: List<SongItem>,
  onVideoClick: (SongItem) -> Unit,
  onVideoLongClick: (SongItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  Column(modifier = modifier.fillMaxWidth()) {
    Text(
      text = title,
      color = MaterialTheme.colorScheme.onSurface,
      fontSize = 21.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = (-0.3).sp,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )

    Spacer(Modifier.height(10.dp))

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(items = videos, key = { "vid_${it.id}" }) { video ->
        Column(
          modifier =
            Modifier.width(224.dp)
              .combinedClickable(
                onClick = { onVideoClick(video) },
                onLongClick = { onVideoLongClick(video) },
              ),
        ) {
          Box(
            modifier =
              Modifier.width(224.dp)
                .height(126.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
          ) {
            AsyncImage(
              model = remember(video.thumbnail) { ImageRequest.Builder(context).data(video.thumbnail).size(672, 378).build() },
              contentDescription = video.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            video.duration?.takeIf { it > 0 }?.let { sec ->
              val label = "%d:%02d".format(sec / 60, sec % 60)
              Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
              ) {
                Text(
                  text = label,
                  color = Color.White,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
          Spacer(Modifier.height(7.dp))
          Text(
            text = video.title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = video.artists.joinToString(", ") { it.name },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp),
          )
        }
      }
    }
  }
}

/**
 * Archetype 9: 2-Column Editorial Discovery Pair (breaks monotony during deep infinite scrolling).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DiscoveryPairBlock(
  title: String,
  items: List<YTItem>,
  onItemClick: (YTItem) -> Unit,
  onItemLongClick: (YTItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    Text(
      text = title,
      color = MaterialTheme.colorScheme.onSurface,
      fontSize = 21.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = (-0.3).sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(bottom = 10.dp),
    )
    Row(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      items.take(2).forEach { item ->
        val url = HomeFeedComposer.upgradeSquareThumbnail(item.thumbnail)
        Column(
          modifier =
            Modifier.weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.surfaceContainer)
              .combinedClickable(
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(item) },
              ),
        ) {
          val isCompact = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current.isCompactPhone
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.fillMaxWidth()
                .then(
                  if (isCompact) Modifier.height(156.dp)
                  else Modifier.aspectRatio(16f / 10f).heightIn(min = 156.dp, max = 240.dp),
                )
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
          ) {
            AsyncImage(
              model = remember(url, isCompact) {
                ImageRequest.Builder(context).data(url).size(if (isCompact) 468 else 720).build()
              },
              contentDescription = item.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
          Text(
            text = item.title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
          )
        }
      }
      if (items.size < 2) Spacer(Modifier.weight(1f))
    }
  }
}
