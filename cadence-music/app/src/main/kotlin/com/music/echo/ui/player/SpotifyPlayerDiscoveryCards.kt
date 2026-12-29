package echo.music.iad1tya.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.pages.ArtistPage
import echo.music.iad1tya.R
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.musicflow.MusicFlowSeed
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object DiscoveryCacheStore {
  val related = android.util.LruCache<String, List<SongItem>>(32)
  val artistPages = android.util.LruCache<String, ArtistPage>(32)

  init {
    echo.music.iad1tya.utils.DevicePerformanceGovernor.registerTrimListener {
      related.evictAll()
      artistPages.evictAll()
    }
  }
}

private val DiscoveryCardSurface: Color
  @Composable get() = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceCard
private val relatedDiscoveryCache get() = DiscoveryCacheStore.related
private val exploreArtistPageCache get() = DiscoveryCacheStore.artistPages

@Composable
private fun rememberRelatedDiscoveryItems(
  mediaMetadata: MediaMetadata,
  queueFallback: List<SongItem>,
): List<SongItem> {
  var items by
    remember(mediaMetadata.id) {
      mutableStateOf(
        relatedDiscoveryCache.get(mediaMetadata.id)
          ?: queueFallback.filter { it.id != mediaMetadata.id }.distinctBy { it.id }.take(12),
      )
    }

  LaunchedEffect(mediaMetadata.id) {
    if (relatedDiscoveryCache.get(mediaMetadata.id)?.isNotEmpty() == true) {
      items = relatedDiscoveryCache.get(mediaMetadata.id).orEmpty()
      return@LaunchedEffect
    }
    val fetched =
      withContext(Dispatchers.IO) {
        val radio =
          runCatching {
              YouTube.next(
                WatchEndpoint(
                  videoId = mediaMetadata.id,
                  playlistId = "RDAMVM${mediaMetadata.id}",
                ),
              )
                .getOrNull()
                ?.items
                .orEmpty()
            }
            .getOrDefault(emptyList())

        val combined =
          (radio + queueFallback)
            .filter { it.id != mediaMetadata.id }
            .distinctBy { it.id }

        // Prefer official music videos / UGC videos first, then fill with top recommendations
        val videosFirst =
          combined.sortedByDescending { item ->
            when {
              item.musicVideoType?.contains("OMV", ignoreCase = true) == true -> 3
              item.musicVideoType?.contains("UGC", ignoreCase = true) == true -> 2
              item.isVideoSong -> 1
              else -> 0
            }
          }
        videosFirst.take(12)
      }
    if (fetched.isNotEmpty()) {
      relatedDiscoveryCache.put(mediaMetadata.id, fetched)
      items = fetched
    }
  }

  return items
}

/**
 * Spotify-style horizontal "Related videos" carousel card auto-populated from radio/queue.
 */
@Composable
fun SpotifyRelatedVideosCard(
  mediaMetadata: MediaMetadata,
  queueFallback: List<SongItem>,
  onVideoClick: (SongItem) -> Unit,
  onOpenMenu: (SongItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val items = rememberRelatedDiscoveryItems(mediaMetadata, queueFallback)
  if (items.isEmpty()) return

  Surface(
    color = DiscoveryCardSurface,
    shape = RoundedCornerShape(18.dp),
    modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "Related videos",
        color = Color.White,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp),
      )

      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        items(items = items, key = { it.id }) { item ->
          RelatedVideoCardItem(
            item = item,
            onClick = { onVideoClick(item) },
            onMoreClick = { onOpenMenu(item) },
          )
        }
      }
    }
  }
}

@Composable
private fun RelatedVideoCardItem(
  item: SongItem,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
) {
  val durationText =
    remember(item.duration) {
      val secs = item.duration ?: 0
      if (secs <= 0) null
      else String.format("%02d:%02d", secs / 60, secs % 60)
    }

  Column(
    modifier =
      Modifier.width(216.dp)
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(16f / 9f)
          .clip(RoundedCornerShape(12.dp))
          .background(Color(0xFF232327)),
    ) {
      AsyncImage(
        model = item.thumbnail,
        contentDescription = item.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )

      if (durationText != null) {
        Box(
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(8.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color.Black.copy(alpha = 0.72f))
              .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
          Text(
            text = durationText,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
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
          painter = painterResource(R.drawable.play),
          contentDescription = "Play video",
          tint = Color.Black,
          modifier = Modifier.size(18.dp),
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.title,
          color = Color.White,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = item.artists.joinToString { it.name },
          color = Color.White.copy(alpha = 0.68f),
          fontSize = 12.5.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(
        onClick = onMoreClick,
        modifier = Modifier.size(32.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.more_vert),
          contentDescription = "More options",
          tint = Color.White.copy(alpha = 0.78f),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

/**
 * Spotify-style "Explore <Artist>" 3-card portrait row opening seeded For You (Music Flow)
 * with Best Part hook auto-play.
 */
@Composable
fun SpotifyExploreArtistCard(
  mediaMetadata: MediaMetadata,
  queueFallback: List<SongItem>,
  onOpenSeed: (MusicFlowSeed) -> Unit,
  modifier: Modifier = Modifier,
) {
  val primaryArtist =
    mediaMetadata.artists.firstOrNull { !it.id.isNullOrBlank() }
      ?: mediaMetadata.artists.firstOrNull()
      ?: return
  val artistName = primaryArtist.name.ifBlank { return }
  val artistId = primaryArtist.id
  val relatedItems = rememberRelatedDiscoveryItems(mediaMetadata, queueFallback)

  var artistTopSongThumb by remember(artistId, mediaMetadata.id) { mutableStateOf<String?>(null) }

  LaunchedEffect(artistId) {
    if (artistId.isNullOrBlank()) return@LaunchedEffect
    val cached = exploreArtistPageCache.get(artistId)
    val page =
      cached
        ?: withContext(Dispatchers.IO) {
          runCatching { YouTube.artist(artistId).getOrNull() }.getOrNull()
        }?.also { exploreArtistPageCache.put(artistId, it) }
    val topTrack =
      page?.sections
        ?.flatMap { it.items }
        ?.filterIsInstance<SongItem>()
        ?.firstOrNull { it.id != mediaMetadata.id }
    artistTopSongThumb = topTrack?.thumbnail ?: page?.artist?.thumbnail
  }

  val sameArtistFromRelated =
    relatedItems.firstOrNull { item ->
      item.artists.any { a ->
        (artistId != null && a.id == artistId) || a.name.equals(artistName, ignoreCase = true)
      }
    }
  val similarArtistItem =
    relatedItems.firstOrNull { item ->
      item.artists.none { a ->
        (artistId != null && a.id == artistId) || a.name.equals(artistName, ignoreCase = true)
      }
    } ?: relatedItems.getOrNull(1)
  val similarSongItem =
    relatedItems.firstOrNull { it.id != similarArtistItem?.id && it.id != sameArtistFromRelated?.id }
      ?: relatedItems.lastOrNull()

  val card1Thumb = artistTopSongThumb ?: sameArtistFromRelated?.thumbnail ?: mediaMetadata.thumbnailUrl
  val card2Thumb = similarArtistItem?.thumbnail ?: mediaMetadata.thumbnailUrl
  val card3Thumb = similarSongItem?.thumbnail ?: card2Thumb

  Surface(
    color = DiscoveryCardSurface,
    shape = RoundedCornerShape(18.dp),
    modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "Explore $artistName",
        color = Color.White,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        ExplorePortraitCard(
          label = "Songs by $artistName",
          thumbnailUrl = card1Thumb,
          modifier = Modifier.weight(1f),
          onClick = {
            onOpenSeed(
              MusicFlowSeed.ArtistSongs(
                artistId = artistId,
                artistName = artistName,
                fallbackVideoId = mediaMetadata.id,
              ),
            )
          },
        )
        ExplorePortraitCard(
          label = "Similar to $artistName",
          thumbnailUrl = card2Thumb,
          modifier = Modifier.weight(1f),
          onClick = {
            onOpenSeed(
              MusicFlowSeed.SimilarToArtist(
                artistId = artistId,
                artistName = artistName,
                fallbackVideoId = similarArtistItem?.id ?: mediaMetadata.id,
              ),
            )
          },
        )
        ExplorePortraitCard(
          label = "Similar to ${mediaMetadata.title}",
          thumbnailUrl = card3Thumb,
          modifier = Modifier.weight(1f),
          onClick = {
            onOpenSeed(
              MusicFlowSeed.SimilarToSong(
                videoId = mediaMetadata.id,
                songTitle = mediaMetadata.title,
                artistName = artistName,
              ),
            )
          },
        )
      }
    }
  }
}

@Composable
private fun ExplorePortraitCard(
  label: String,
  thumbnailUrl: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .aspectRatio(0.72f)
        .clip(RoundedCornerShape(12.dp))
        .background(Color(0xFF232327))
        .clickable(onClick = onClick),
  ) {
    AsyncImage(
      model = thumbnailUrl,
      contentDescription = label,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              0.35f to Color.Transparent,
              1f to Color.Black.copy(alpha = 0.85f),
            ),
          ),
    )
    Text(
      text = label,
      color = Color.White,
      fontSize = 12.5.sp,
      fontWeight = FontWeight.SemiBold,
      lineHeight = 15.sp,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
    )
  }
}

internal fun MediaMetadata.toFallbackSongItem(): SongItem =
  SongItem(
    id = id,
    title = title,
    artists = artists.map { Artist(name = it.name, id = it.id) },
    album = null,
    duration = duration.takeIf { it > 0 },
    thumbnail = thumbnailUrl.orEmpty(),
    explicit = explicit,
    musicVideoType = musicVideoType,
  )
