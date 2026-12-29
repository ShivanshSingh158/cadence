package echo.music.iad1tya.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import echo.music.iad1tya.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.ui.theme.cadencePressScale

private fun itemCaption(item: YTItem): String =
  when (item) {
    is SongItem -> {
      val artist = item.artists.joinToString(", ") { it.name }
      listOf(artist, item.playsText.orEmpty())
        .filter { it.isNotBlank() }
        .joinToString(" • ")
        .ifBlank { "Song" }
    }
    is AlbumItem -> {
      val type = item.releaseType?.takeIf { it.isNotBlank() } ?: "Album"
      val artist = item.artists?.joinToString(", ") { it.name }.orEmpty()
      listOf(type, artist, item.year?.toString().orEmpty())
        .filter { it.isNotBlank() }
        .joinToString(" • ")
    }
    is ArtistItem -> "Artist"
    is PlaylistItem -> {
      val author = item.author?.name?.takeIf { it.isNotBlank() }
      listOfNotNull(author, item.songCountText?.takeIf { it.isNotBlank() })
        .joinToString(" • ")
        .ifBlank { "Playlist" }
    }
  }

@Composable
internal fun ExplicitBadge(
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f),
  contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(14.dp)
        .clip(RoundedCornerShape(3.dp))
        .background(containerColor),
  ) {
    Text(
      text = "E",
      color = contentColor,
      fontSize = 9.sp,
      fontWeight = FontWeight.Bold,
      lineHeight = 10.sp,
    )
  }
}

@Composable
private fun QuickTileEqualizer(
  isPlaying: Boolean,
  tint: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
) {
  echo.music.iad1tya.ui.component.PlayingIndicator(
    color = tint,
    isPlaying = isPlaying,
    bars = 3,
    barWidth = 2.5.dp,
    barSpacing = 2.dp,
    modifier = modifier.height(14.dp),
  )
}

/**
 * Archetype 1: Compact 2×4 quick-resume shortcut grid (4 cols on expanded tablets).
 * Spotify-style parity: animated green 3-bar equalizer on active tile, green bottom
 * progress bar on in-progress podcast tiles, circular artist portraits, clean 2-line wrapping.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickResumeGrid(
  tiles: List<HomeQuickTile>,
  columns: Int = 2,
  activeMediaId: String?,
  isPlaying: Boolean = false,
  onTileClick: (HomeQuickTile) -> Unit,
  onTileLongClick: (HomeQuickTile) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val rows = remember(tiles, columns) { tiles.chunked(columns) }
  val tileSurface = MaterialTheme.colorScheme.surfaceContainer
  val primary = MaterialTheme.colorScheme.primary
  val spotifyGreen = MaterialTheme.colorScheme.primary
  val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)

  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
  ) {
    rows.forEach { rowTiles ->
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        rowTiles.forEach { tile ->
          val isActive =
            activeMediaId != null && (
              (tile.item != null && tile.item.id == activeMediaId) ||
                (tile.podcastEpisodeId != null && tile.podcastEpisodeId == activeMediaId)
              )
          val shape = RoundedCornerShape(4.dp)
          val progress = tile.progressFraction?.coerceIn(0f, 1f)?.takeIf { it > 0.01f }
          val interactionSource = remember { MutableInteractionSource() }
          val haptics = com.music.echo.utils.LocalHapticHelper.current
          val lastClickRef = remember { longArrayOf(0L) }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 54.dp)
                .cadencePressScale(interactionSource, pressedScale = 0.97f)
                .clip(shape)
                .background(tileSurface)
                .combinedClickable(
                  interactionSource = interactionSource,
                  indication = null,
                  onClick = {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastClickRef[0] >= 350L) {
                      lastClickRef[0] = now
                      haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
                      onTileClick(tile)
                    }
                  },
                  onLongClick = { onTileLongClick(tile) },
                ),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size(54.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
              when (tile.special) {
                QuickTileSpecial.LIKED_SONGS -> {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.fillMaxSize()
                        .background(
                          Brush.linearGradient(
                            listOf(primary, MaterialTheme.colorScheme.primaryContainer),
                          ),
                        ),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Favorite,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
                QuickTileSpecial.DOWNLOADED -> {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.fillMaxSize()
                        .background(
                          Brush.linearGradient(
                            listOf(Color(0xFF0E6E5C), Color(0xFF0A4741)),
                          ),
                        ),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.DownloadDone,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
                QuickTileSpecial.NONE -> {
                  val url = HomeFeedComposer.upgradeSquareThumbnail(tile.thumbnailUrl)
                  if (!url.isNullOrBlank()) {
                    AsyncImage(
                      model =
                        remember(url) {
                          echo.music.iad1tya.utils.ArtworkCacheKey.request(
                            context = context,
                            rawUrl = url,
                            sizePx = 168,
                            tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
                          )
                        },
                      contentDescription = tile.title,
                      contentScale = ContentScale.Crop,
                      modifier =
                        if (tile.isArtist) {
                          Modifier.fillMaxSize().padding(3.dp).clip(CircleShape)
                        } else {
                          Modifier.fillMaxSize()
                        },
                    )
                  } else {
                    Icon(
                      imageVector = if (tile.isArtist) Icons.Rounded.Person else Icons.Rounded.MusicNote,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
              }
            }

            Column(
              verticalArrangement = Arrangement.Center,
              modifier = Modifier.weight(1f).height(54.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.weight(1f)
                    .fillMaxWidth()
                    .padding(
                      start = 10.dp,
                      end = if (isActive) 6.dp else 8.dp,
                      top = if (progress != null) 4.dp else 0.dp,
                      bottom = if (progress != null) 2.dp else 0.dp,
                    ),
              ) {
                val showRemaining =
                  tile.source == QuickTileSource.PODCAST && !tile.remainingLabel.isNullOrBlank()
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = tile.title,
                    color = if (isActive) spotifyGreen else MaterialTheme.colorScheme.onSurface,
                    fontSize = if (showRemaining) 11.5.sp else 12.sp,
                    lineHeight = if (showRemaining) 14.sp else 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.15).sp,
                    maxLines = if (showRemaining) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (showRemaining) {
                    Text(
                      text = tile.remainingLabel!!,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      style = androidx.compose.ui.text.TextStyle(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontFeatureSettings = "tnum",
                      ),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                if (isActive) {
                  Spacer(Modifier.width(6.dp))
                  QuickTileEqualizer(isPlaying = isPlaying, tint = spotifyGreen)
                }
              }
              if (progress != null) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 8.dp, bottom = 4.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(trackColor),
                ) {
                  Box(
                    modifier = Modifier
                      .fillMaxHeight()
                      .fillMaxWidth(progress)
                      .clip(RoundedCornerShape(2.dp))
                      .background(spotifyGreen),
                  )
                }
              }
            }
          }
        }
        repeat(columns - rowTiles.size) {
          Spacer(Modifier.weight(1f))
        }
      }
    }
  }
}
private fun spotlightSubtitle(item: YTItem): String =
  when (item) {
    is SongItem -> item.artists.joinToString(", ") { it.name }
    is AlbumItem -> item.artists?.joinToString(", ") { it.name }.orEmpty()
    is ArtistItem -> "Artist"
    is PlaylistItem -> item.author?.name.orEmpty()
  }

/**
 * Archetype 2: Compact 144dp Spotlight Featured Release Card (Spotify-proportioned, zero squashing).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpotlightReleaseCard(
  block: HomeFeedBlock.Spotlight,
  onClick: (YTItem) -> Unit,
  onPlayClick: (YTItem) -> Unit,
  onMoreClick: (YTItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val primary = MaterialTheme.colorScheme.primary
  val onPrimary = MaterialTheme.colorScheme.onPrimary
  val artUrl = HomeFeedComposer.upgradeSquareThumbnail(block.item.thumbnail)
  val subtitle = remember(block.item) { spotlightSubtitle(block.item) }

  Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(bottom = 10.dp),
    ) {
      if (!block.avatarUrl.isNullOrBlank()) {
        AsyncImage(
          model =
            remember(block.avatarUrl) {
              echo.music.iad1tya.utils.ArtworkCacheKey.request(
                context = context,
                rawUrl = block.avatarUrl,
                sizePx = 108,
                tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
              )
            },
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(36.dp).clip(CircleShape),
        )
      }
      Column {
        Text(
          text = block.eyebrow,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
        )
        Text(
          text = block.heading,
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.3).sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = RoundedCornerShape(8.dp),
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 144.dp)
          .clip(RoundedCornerShape(8.dp))
          .combinedClickable(
            onClick = { onClick(block.item) },
            onLongClick = { onMoreClick(block.item) },
          ),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(144.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
          Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(34.dp),
          )
          AsyncImage(
            model =
              remember(artUrl) {
                echo.music.iad1tya.utils.ArtworkCacheKey.request(
                  context = context,
                  rawUrl = artUrl,
                  sizePx = 432,
                  tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.CARD,
                )
              },
            contentDescription = block.item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }

        Column(
          modifier =
            Modifier.weight(1f)
              .heightIn(min = 144.dp)
              .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = block.badge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = { onMoreClick(block.item) },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }

          Text(
            text = block.item.title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 10.dp),
          )

          if (subtitle.isNotBlank()) {
            Text(
              text = subtitle,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 12.sp,
              lineHeight = 15.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(top = 2.dp, end = 10.dp),
            )
          }

          Spacer(Modifier.weight(1f, fill = false).heightIn(min = 4.dp))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(48.dp)
                  .clip(CircleShape)
                  .clickable { onMoreClick(block.item) },
            ) {
              Surface(
                shape = CircleShape,
                color = Color.Transparent,
                border =
                  androidx.compose.foundation.BorderStroke(
                    width = 1.25.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                  ),
                modifier = Modifier.size(30.dp),
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                  Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add or options",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }

            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(48.dp)
                  .clip(CircleShape)
                  .clickable { onPlayClick(block.item) },
            ) {
              Surface(
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier.size(36.dp),
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                  Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.Black,
                    modifier = Modifier.size(22.dp),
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
/**
 * Archetype 3: Signature Wide Shelf (158dp phone / 176dp tablet, clean 2-line captions).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WideShelfRow(
  title: String,
  eyebrow: String?,
  items: List<YTItem>,
  cardSize: Dp = 158.dp,
  headerAvatarUrl: String? = null,
  actionLabel: String? = null,
  isVideoShelf: Boolean = false,
  isStackedSongs: Boolean = false,
  activeMediaId: String? = null,
  isPlaying: Boolean = false,
  onHeaderClick: (() -> Unit)? = null,
  onPlayAllClick: (() -> Unit)? = null,
  onItemClick: (YTItem) -> Unit,
  onItemLongClick: (YTItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier =
        Modifier.fillMaxWidth()
          .let { if (onHeaderClick != null) it.clickable(onClick = onHeaderClick) else it }
          .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.weight(1f),
      ) {
        if (!headerAvatarUrl.isNullOrBlank()) {
          AsyncImage(
            model =
              remember(headerAvatarUrl) {
                echo.music.iad1tya.utils.ArtworkCacheKey.request(
                  context = context,
                  rawUrl = headerAvatarUrl,
                  sizePx = 120,
                  tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
                )
              },
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          if (!eyebrow.isNullOrBlank()) {
            Text(
              text = eyebrow.uppercase(),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              letterSpacing = 0.6.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.35).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      if (onPlayAllClick != null) {
        Surface(
          onClick = onPlayAllClick,
          shape = CircleShape,
          color = Color.Transparent,
          border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.padding(start = 10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = actionLabel?.takeIf { it.isNotBlank() } ?: "Play all",
              color = MaterialTheme.colorScheme.onSurface,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
            )
          }
        }
      } else if (onHeaderClick != null) {
        Surface(
          onClick = onHeaderClick,
          shape = CircleShape,
          color = Color.Transparent,
          border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.padding(start = 10.dp),
        ) {
          Text(
            text = actionLabel?.takeIf { it.isNotBlank() } ?: "More",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
          )
        }
      }
    }

    Spacer(Modifier.height(10.dp))

    if (isStackedSongs) {
      val songs = items.filterIsInstance<SongItem>()
      val columns = remember(songs) { songs.chunked(4) }
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        itemsIndexed(
          items = columns,
          key = { idx, col -> col.firstOrNull()?.id?.let { "stack_$it" } ?: "stack_idx_$idx" },
          contentType = { _, _ -> "stacked_song_col" },
        ) { _, columnSongs ->
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.width(300.dp),
          ) {
            columnSongs.forEach { song ->
              val url = HomeFeedComposer.upgradeSquareThumbnail(song.thumbnail)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .combinedClickable(
                      onClick = { onItemClick(song) },
                      onLongClick = { onItemLongClick(song) },
                    )
                    .padding(vertical = 2.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(48.dp)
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
                    model =
                      remember(url) {
                        echo.music.iad1tya.utils.ArtworkCacheKey.request(
                          context = context,
                          rawUrl = url,
                          sizePx = 160,
                          tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
                        )
                      },
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = song.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(top = 1.dp),
                  ) {
                    if (song.explicit) ExplicitBadge()
                    Text(
                      text = itemCaption(song),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      fontSize = 12.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                IconButton(
                  onClick = { onItemLongClick(song) },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }
      return@Column
    }

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(
        items = items,
        key = { it.id },
        contentType = { it::class.simpleName ?: "yt_item" },
      ) { item ->
        val isArtist = item is ArtistItem
        val isActive = activeMediaId != null && item.id == activeMediaId
        val isVideoCard = isVideoShelf || (item is SongItem && item.isVideoSong)
        val itemWidth = if (isVideoCard) (cardSize * 1.48f).coerceIn(200.dp, 260.dp) else cardSize
        val url =
          if (isVideoCard) item.thumbnail
          else HomeFeedComposer.upgradeSquareThumbnail(item.thumbnail)
        val cardInteraction = remember { MutableInteractionSource() }
        val haptics = com.music.echo.utils.LocalHapticHelper.current
        val lastClickRef = remember { longArrayOf(0L) }
        Column(
          modifier =
            Modifier.width(itemWidth)
              .clip(RoundedCornerShape(4.dp))
              .cadencePressScale(cardInteraction, pressedScale = 0.97f)
              .combinedClickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = {
                  val now = android.os.SystemClock.elapsedRealtime()
                  if (now - lastClickRef[0] >= 350L) {
                    lastClickRef[0] = now
                    haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
                    onItemClick(item)
                  }
                },
                onLongClick = { onItemLongClick(item) },
              ),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.fillMaxWidth()
                .then(
                  if (isVideoCard) Modifier.aspectRatio(16f / 9f)
                  else Modifier.size(cardSize),
                )
                .clip(
                  when {
                    isArtist -> CircleShape
                    isVideoCard -> RoundedCornerShape(8.dp)
                    else -> RoundedCornerShape(4.dp)
                  },
                )
                .background(MaterialTheme.colorScheme.surfaceContainer),
          ) {
            Icon(
              imageVector = if (isArtist) Icons.Rounded.Person else Icons.Rounded.MusicNote,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
              modifier = Modifier.size(34.dp),
            )
            AsyncImage(
              model =
                remember(url, isVideoCard) {
                  echo.music.iad1tya.utils.ArtworkCacheKey.request(
                    context = context,
                    rawUrl = url,
                    sizePx = if (isVideoCard) 640 else 474,
                    tier =
                      if (isVideoCard) echo.music.iad1tya.utils.ArtworkCacheKey.Tier.HERO
                      else echo.music.iad1tya.utils.ArtworkCacheKey.Tier.CARD,
                  )
                },
              contentDescription = item.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            if (isActive && !isArtist) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
              ) {
                if (isPlaying) {
                  echo.music.iad1tya.ui.component.PlayingIndicator(
                    color = Color.Black,
                    isPlaying = true,
                    bars = 3,
                    barWidth = 2.5.dp,
                    barSpacing = 1.5.dp,
                    modifier = Modifier.height(12.dp),
                  )
                } else {
                  Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Paused",
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
          }
          Spacer(Modifier.height(8.dp))
          Text(
            text = item.title,
            color = if (isActive) echo.music.iad1tya.ui.theme.CadenceTokens.positive else MaterialTheme.colorScheme.onSurface,
            fontSize = 13.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
          )
          val sub = itemCaption(item)
          if (sub.isNotBlank() && !isArtist) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              modifier = Modifier.padding(top = 2.dp),
            ) {
              if (item.explicit) ExplicitBadge()
              Text(
                text = sub,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 15.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}
/**
 * Archetype 4: Compact Mixed-Shape Recents Row (square playlists/albums + circular artists).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentsMixedRow(
  items: List<YTItem>,
  onShowAllClick: () -> Unit,
  onItemClick: (YTItem) -> Unit,
  onItemLongClick: (YTItem) -> Unit,
  modifier: Modifier = Modifier,
  activeMediaId: String? = null,
  isPlaying: Boolean = false,
) {
  val context = LocalContext.current
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
      Text(
        text = "Recents",
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.35).sp,
      )
      echo.music.iad1tya.ui.component.CadenceSectionActionLink(
        onClick = onShowAllClick,
      )
    }

    Spacer(Modifier.height(10.dp))

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(
        items = items,
        key = { "recent_${it.id}" },
        contentType = { it::class.simpleName ?: "recent_item" },
      ) { item ->
        val isArtist = item is ArtistItem
        val isActive = activeMediaId != null && item.id == activeMediaId
        val url = HomeFeedComposer.upgradeSquareThumbnail(item.thumbnail)
        Column(
          horizontalAlignment = if (isArtist) Alignment.CenterHorizontally else Alignment.Start,
          modifier =
            Modifier.width(112.dp)
              .combinedClickable(
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(item) },
              ),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(112.dp)
                .clip(if (isArtist) CircleShape else RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
          ) {
            AsyncImage(
              model =
                remember(url) {
                  echo.music.iad1tya.utils.ArtworkCacheKey.request(
                    context = context,
                    rawUrl = url,
                    sizePx = 348,
                    tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.CARD,
                  )
                },
              contentDescription = item.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            if (isActive && !isArtist) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
              ) {
                Icon(
                  imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                  contentDescription = if (isPlaying) "Playing" else "Paused",
                  tint = Color.Black,
                  modifier = Modifier.size(15.dp),
                )
              }
            }
          }
          Spacer(Modifier.height(7.dp))
          Text(
            text = item.title,
            color = if (isActive) echo.music.iad1tya.ui.theme.CadenceTokens.positive else MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = if (isArtist) "Artist" else itemCaption(item),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
/**
 * Archetype 5: Artist Feature Shelf (circular 40dp avatar + "Similar to <Artist>" + arrow).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArtistFeatureShelf(
  block: HomeFeedBlock.ArtistFeature,
  cardSize: Dp = 150.dp,
  onArtistClick: (String) -> Unit,
  onItemClick: (YTItem) -> Unit,
  onItemLongClick: (YTItem) -> Unit,
  modifier: Modifier = Modifier,
  activeMediaId: String? = null,
  isPlaying: Boolean = false,
) {
  val context = LocalContext.current
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .let { m ->
            if (!block.artistId.isNullOrBlank()) m.clickable { onArtistClick(block.artistId) }
            else m
          }
          .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
      ) {
        Icon(
          imageVector = Icons.Rounded.Person,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
        if (!block.avatarUrl.isNullOrBlank()) {
          AsyncImage(
            model =
              remember(block.avatarUrl) {
                echo.music.iad1tya.utils.ArtworkCacheKey.request(
                  context = context,
                  rawUrl = block.avatarUrl,
                  sizePx = 120,
                  tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
                )
              },
            contentDescription = block.artistName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = block.eyebrow,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
        )
        Text(
          text = block.artistName,
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.3).sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (!block.artistId.isNullOrBlank()) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
          contentDescription = "Open artist",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    Spacer(Modifier.height(10.dp))

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(
        items = block.items,
        key = { "${block.key}_${it.id}" },
        contentType = { it::class.simpleName ?: "artist_feature_item" },
      ) { item ->
        val isArtist = item is ArtistItem
        val isActive = activeMediaId != null && item.id == activeMediaId
        val url = HomeFeedComposer.upgradeSquareThumbnail(item.thumbnail)
        Column(
          modifier =
            Modifier.width(cardSize)
              .combinedClickable(
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(item) },
              ),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(cardSize)
                .clip(if (isArtist) CircleShape else RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
          ) {
            AsyncImage(
              model =
                remember(url) {
                  echo.music.iad1tya.utils.ArtworkCacheKey.request(
                    context = context,
                    rawUrl = url,
                    sizePx = 450,
                    tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.CARD,
                  )
                },
              contentDescription = item.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            if (isActive && !isArtist) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
              ) {
                Icon(
                  imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                  contentDescription = if (isPlaying) "Playing" else "Paused",
                  tint = Color.Black,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
          Spacer(Modifier.height(7.dp))
          Text(
            text = item.title,
            color = if (isActive) echo.music.iad1tya.ui.theme.CadenceTokens.positive else MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            lineHeight = 16.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = itemCaption(item),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp),
          )
        }
      }
    }
  }
}
private data class ResolvedSpotifyArtistHeader(
  val id: String,
  val uri: String,
  val name: String,
  val imageUrl: String?,
)

private object SpotifyArtistHeaderCache {
  val cache = android.util.LruCache<String, ResolvedSpotifyArtistHeader>(64)
  private val attempted = android.util.LruCache<String, Boolean>(128)

  fun markAttempted(key: String): Boolean =
    synchronized(attempted) {
      if (attempted.get(key) != null) false
      else {
        attempted.put(key, true)
        true
      }
    }
}

private fun spotifyFeedItemKey(item: SpotifyHomeFeedItem, index: Int): String =
  item.uri.ifBlank {
    val stableId =
      when (item) {
        is SpotifyHomeFeedItem.Playlist -> item.id
        is SpotifyHomeFeedItem.Album -> item.id
        is SpotifyHomeFeedItem.Artist -> item.id
        is SpotifyHomeFeedItem.Track -> item.id
        is SpotifyHomeFeedItem.Generic -> item.id
      }
    if (stableId.isNotBlank()) "${item::class.simpleName}_$stableId"
    else "${item::class.simpleName}_idx_$index"
  }

@Composable
private fun rememberResolvedSpotifyArtistHeader(
  artistName: String?,
  headerEntityName: String?,
  headerEntityUri: String?,
  headerEntityImageUrl: String?,
  artistAvatarLookup: (String) -> String?,
): ResolvedSpotifyArtistHeader? {
  val cleanName = artistName?.trim()?.takeIf { it.isNotBlank() } ?: return null
  val key = cleanName.lowercase()
  val context = LocalContext.current

  val headerMatches =
    !headerEntityUri.isNullOrBlank() &&
      headerEntityUri.startsWith("spotify:artist:") &&
      (headerEntityName.isNullOrBlank() || headerEntityName.equals(cleanName, ignoreCase = true))
  val initialFromHeader =
    if (headerMatches) {
      val id = headerEntityUri!!.substringAfterLast(":")
      ResolvedSpotifyArtistHeader(
        id = id,
        uri = headerEntityUri,
        name = headerEntityName?.takeIf { it.isNotBlank() } ?: cleanName,
        imageUrl = headerEntityImageUrl?.takeIf { it.isNotBlank() },
      )
    } else null
  val lookupAvatar = artistAvatarLookup(cleanName)?.takeIf { it.isNotBlank() }
  val cached = SpotifyArtistHeaderCache.cache.get(key)

  val bestInitial =
    remember(key, headerEntityUri, headerEntityImageUrl, lookupAvatar) {
      when {
        initialFromHeader?.imageUrl != null -> initialFromHeader
        cached?.imageUrl != null -> cached
        lookupAvatar != null ->
          ResolvedSpotifyArtistHeader(
            id = initialFromHeader?.id.orEmpty(),
            uri = initialFromHeader?.uri ?: "spotify:artist:",
            name = cleanName,
            imageUrl = lookupAvatar,
          )
        else -> initialFromHeader ?: cached
      }
    }

  var resolved by
    remember(key, bestInitial?.imageUrl) {
      androidx.compose.runtime.mutableStateOf(bestInitial)
    }

  androidx.compose.runtime.LaunchedEffect(key, resolved?.imageUrl) {
    if (!resolved?.imageUrl.isNullOrBlank()) return@LaunchedEffect
    if (!SpotifyArtistHeaderCache.markAttempted(key)) return@LaunchedEffect
    val fetched =
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
          echo.music.iad1tya.spotify.SpotifySessionManager.getValidAccessToken(context)
          val artists =
            echo.music.iad1tya.spotify.Spotify.search(
              query = cleanName,
              types = listOf("artist"),
              limit = 3,
            ).getOrNull()?.artists?.items.orEmpty()
          val pick =
            artists.firstOrNull {
              it.name.equals(cleanName, ignoreCase = true) && it.images.isNotEmpty()
            }
              ?: artists.firstOrNull { it.images.isNotEmpty() }
              ?: artists.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
              ?: artists.firstOrNull()
              ?: return@runCatching null
          ResolvedSpotifyArtistHeader(
            id = pick.id,
            uri = pick.uri?.takeIf { it.isNotBlank() } ?: "spotify:artist:${pick.id}",
            name = pick.name.ifBlank { cleanName },
            imageUrl = pick.images.firstOrNull()?.url?.takeIf { it.isNotBlank() },
          )
        }.getOrNull()
      }
    if (fetched != null) {
      SpotifyArtistHeaderCache.cache.put(key, fetched)
      resolved = fetched
    }
  }

  return resolved ?: initialFromHeader
}

@Composable
private fun SpotifyArtistHeaderAvatar(
  imageUrl: String?,
  contentDescription: String,
  size: Dp = 38.dp,
) {
  val context = LocalContext.current
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(size)
        .clip(CircleShape)
        .background(echo.music.iad1tya.ui.theme.CadenceTokens.surfaceCard),
  ) {
    Icon(
      imageVector = Icons.Rounded.Person,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
      modifier = Modifier.size(size * 0.52f),
    )
    if (!imageUrl.isNullOrBlank()) {
      AsyncImage(
        model =
          remember(imageUrl) {
            echo.music.iad1tya.utils.ArtworkCacheKey.request(
              context = context,
              rawUrl = imageUrl,
              sizePx = 160,
              tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
            )
          },
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

/**
 * Clean Spotify-style horizontal shelf for Mixes, Playlists, Radios, Albums & Artists returned by
 * the user's connected Spotify account. No extra badges, track counts, or overflow dots.
 */
@Composable
fun SpotifyHomeSectionRow(
  title: String,
  items: List<SpotifyHomeFeedItem>,
  cardSize: Dp = 158.dp,
  headerEntityName: String? = null,
  headerEntityUri: String? = null,
  headerEntityImageUrl: String? = null,
  onShowAllClick: () -> Unit,
  onItemClick: (SpotifyHomeFeedItem) -> Unit,
  onPlayPlaylistClick: ((SpotifyHomeFeedItem.Playlist) -> Unit)? = null,
  onTogglePreviewPlaylist: ((SpotifyHomeFeedItem.Playlist) -> Unit)? = null,
  activePreviewPlaylistId: String? = null,
  previewTrackLabel: String? = null,
  isPreviewBuffering: Boolean = false,
  isPreviewPlaying: Boolean = false,
  directPlayLoadingPlaylistId: String? = null,
  activeDirectPlayPlaylistId: String? = null,
  activeMediaId: String? = null,
  isMainPlayerPlaying: Boolean = false,
  artistAvatarLookup: (String) -> String? = { null },
  modifier: Modifier = Modifier,
) {
  val lowerTitle = title.lowercase()
  val showTypeEyebrow =
    lowerTitle.startsWith("more like ") ||
      lowerTitle.contains("albums featuring") ||
      lowerTitle.contains("new releases")
  val singleAlbum =
    if (items.size == 1) items.first() as? SpotifyHomeFeedItem.Album else null
  val leadPlaylist = items.firstOrNull() as? SpotifyHomeFeedItem.Playlist
  val isForFansSection = lowerTitle.startsWith("for fans of ")
  val isBasedOnRecentSection = lowerTitle.startsWith("based on your recent")
  val isSingleFeaturedPlaylist = items.size == 1 && leadPlaylist != null

  if (
    leadPlaylist != null &&
      (isSingleFeaturedPlaylist || isForFansSection || isBasedOnRecentSection)
  ) {
    val fanArtist =
      if (isForFansSection) {
        headerEntityName?.takeIf { it.isNotBlank() }
          ?: title.substringAfter("of ", missingDelimiterValue = "").trim().takeIf { it.isNotBlank() }
      } else null
    val resolvedFanArtist =
      rememberResolvedSpotifyArtistHeader(
        artistName = fanArtist,
        headerEntityName = headerEntityName,
        headerEntityUri = headerEntityUri,
        headerEntityImageUrl = headerEntityImageUrl,
        artistAvatarLookup = artistAvatarLookup,
      )
    val fanAvatar = resolvedFanArtist?.imageUrl
    val onFanArtistClick: (() -> Unit)? =
      fanArtist?.let { name ->
        {
          onItemClick(
            SpotifyHomeFeedItem.Artist(
              uri = resolvedFanArtist?.uri ?: "spotify:artist:",
              id = resolvedFanArtist?.id.orEmpty(),
              name = resolvedFanArtist?.name?.takeIf { it.isNotBlank() } ?: name,
              imageUrl = fanAvatar,
            ),
          )
        }
      }
    val isThisPreviewActive = activePreviewPlaylistId == leadPlaylist.id
    val isThisDirectLoading = directPlayLoadingPlaylistId == leadPlaylist.id
    val isThisDirectPlaying =
      activeDirectPlayPlaylistId == leadPlaylist.id && isMainPlayerPlaying
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      SpotifyFeaturedPreviewCard(
        sectionTitle = title,
        playlist = leadPlaylist,
        artistHeaderName = fanArtist,
        artistHeaderAvatarUrl = fanAvatar,
        onArtistClick = onFanArtistClick,
        isPreviewActive = isThisPreviewActive,
        isPreviewBuffering = isThisPreviewActive && isPreviewBuffering,
        isPreviewPlaying = isThisPreviewActive && isPreviewPlaying,
        previewTrackLabel = if (isThisPreviewActive) previewTrackLabel else null,
        isDirectPlayLoading = isThisDirectLoading,
        isThisPlaylistPlaying = isThisDirectPlaying,
        onTogglePreview = {
          if (onTogglePreviewPlaylist != null) onTogglePreviewPlaylist(leadPlaylist)
          else onItemClick(leadPlaylist)
        },
        onOpenPlaylist = { onItemClick(leadPlaylist) },
        onPlayPlaylist = {
          if (onPlayPlaylistClick != null) onPlayPlaylistClick(leadPlaylist)
          else onItemClick(leadPlaylist)
        },
      )
      val tailItems = items.drop(1)
      if (tailItems.isNotEmpty()) {
        val tailHeading =
          when {
            !fanArtist.isNullOrBlank() -> "More like $fanArtist"
            else -> "More like this"
          }
        Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier =
              Modifier.fillMaxWidth()
                .then(if (tailItems.size > 4) Modifier.clickable(onClick = onShowAllClick) else Modifier)
                .padding(horizontal = 16.dp, vertical = 4.dp),
          ) {
            Text(
              text = tailHeading,
              color = MaterialTheme.colorScheme.onSurface,
              fontSize = 20.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = (-0.35).sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            if (tailItems.size > 4) {
              echo.music.iad1tya.ui.component.CadenceSectionActionLink(
                modifier = Modifier.padding(start = 12.dp),
                onClick = onShowAllClick,
              )
            }
          }
          Spacer(Modifier.height(10.dp))
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            itemsIndexed(
              items = tailItems,
              key = { idx, it -> spotifyFeedItemKey(it, idx) },
              contentType = { _, it -> it::class.simpleName ?: "sp_item" },
            ) { _, item ->
              SpotifyHomeFeedCard(
                item = item,
                onClick = { onItemClick(item) },
                showTypeEyebrow = showTypeEyebrow,
                activeMediaId = activeMediaId,
                isPlaying = isMainPlayerPlaying,
                modifier = Modifier.width(cardSize),
              )
            }
          }
        }
      }
    }
    return
  }
  if (singleAlbum != null) {
    val primaryArtist = singleAlbum.artists.firstOrNull()
    val artistName =
      primaryArtist?.name?.takeIf { it.isNotBlank() }
        ?: headerEntityName?.takeIf { it.isNotBlank() }
        ?: title.substringAfter("from ", missingDelimiterValue = title).trim()
    val resolvedArtist =
      rememberResolvedSpotifyArtistHeader(
        artistName = artistName,
        headerEntityName = headerEntityName,
        headerEntityUri = headerEntityUri,
        headerEntityImageUrl = headerEntityImageUrl,
        artistAvatarLookup = artistAvatarLookup,
      )
    val artistAvatar = resolvedArtist?.imageUrl
    SpotifyNewReleaseHeroCard(
      album = singleAlbum,
      artistName = artistName,
      artistAvatarUrl = artistAvatar,
      eyebrow =
        when {
          lowerTitle.contains("latest") -> "Latest release from"
          lowerTitle.contains("new release") -> "New release from"
          else -> title
        },
      onArtistClick = {
        onItemClick(
          SpotifyHomeFeedItem.Artist(
            uri =
              resolvedArtist?.uri
                ?: primaryArtist?.id?.takeIf { it.isNotBlank() }?.let { "spotify:artist:$it" }
                ?: "spotify:artist:",
            id = resolvedArtist?.id ?: primaryArtist?.id.orEmpty(),
            name = artistName,
            imageUrl = artistAvatar,
          ),
        )
      },
      onAlbumClick = { onItemClick(singleAlbum) },
      onPlayClick = { onItemClick(singleAlbum) },
      modifier = modifier,
    )
    return
  }

  val forFansArtist =
    if (lowerTitle.startsWith("for fans of ")) {
      headerEntityName?.takeIf { it.isNotBlank() }
        ?: title.substring(12).trim().takeIf { it.isNotBlank() }
    } else null
  val resolvedForFansArtist =
    rememberResolvedSpotifyArtistHeader(
      artistName = forFansArtist,
      headerEntityName = headerEntityName,
      headerEntityUri = headerEntityUri,
      headerEntityImageUrl = headerEntityImageUrl,
      artistAvatarLookup = artistAvatarLookup,
    )
  val forFansAvatar = resolvedForFansArtist?.imageUrl

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier =
        Modifier.fillMaxWidth()
          .then(if (forFansArtist == null && items.size > 4) Modifier.clickable(onClick = onShowAllClick) else Modifier)
          .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
      if (forFansArtist != null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier =
            Modifier.weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .clickable {
                onItemClick(
                  SpotifyHomeFeedItem.Artist(
                    uri = resolvedForFansArtist?.uri ?: "spotify:artist:",
                    id = resolvedForFansArtist?.id.orEmpty(),
                    name = resolvedForFansArtist?.name?.takeIf { it.isNotBlank() } ?: forFansArtist,
                    imageUrl = forFansAvatar,
                  ),
                )
              }
              .padding(vertical = 2.dp),
        ) {
          SpotifyArtistHeaderAvatar(
            imageUrl = forFansAvatar,
            contentDescription = forFansArtist,
            size = 38.dp,
          )
          Column {
            Text(
              text = "For fans of",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 11.5.sp,
              lineHeight = 14.sp,
              fontWeight = FontWeight.Medium,
            )
            Text(
              text = forFansArtist,
              color = MaterialTheme.colorScheme.onSurface,
              fontSize = 20.sp,
              lineHeight = 23.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = (-0.35).sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      } else {
        Text(
          text = title,
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.35).sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }
      if (items.size > 4) {
        echo.music.iad1tya.ui.component.CadenceSectionActionLink(
          modifier = Modifier.padding(start = 12.dp),
          onClick = onShowAllClick,
        )
      }
    }

    Spacer(Modifier.height(10.dp))

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      itemsIndexed(
        items = items,
        key = { idx, it -> spotifyFeedItemKey(it, idx) },
        contentType = { _, it -> it::class.simpleName ?: "sp_item" },
      ) { _, item ->
        SpotifyHomeFeedCard(
          item = item,
          onClick = { onItemClick(item) },
          showTypeEyebrow = showTypeEyebrow,
          activeMediaId = activeMediaId,
          isPlaying = isMainPlayerPlaying,
          modifier = Modifier.width(cardSize),
        )
      }
    }
  }
}

private fun spotifyHomeItemTitle(item: SpotifyHomeFeedItem): String =
  when (item) {
    is SpotifyHomeFeedItem.Playlist -> item.name
    is SpotifyHomeFeedItem.Album -> item.name
    is SpotifyHomeFeedItem.Artist -> item.name
    is SpotifyHomeFeedItem.Track -> item.name
    is SpotifyHomeFeedItem.Generic -> item.name
  }

private fun stripSpotifyHtml(raw: String): String =
  echo.music.iad1tya.utils.HtmlEntityDecoder.decode(raw, stripTags = true)

private fun spotifyHomeItemSubtitle(item: SpotifyHomeFeedItem): String =
  when (item) {
    is SpotifyHomeFeedItem.Playlist -> {
      val cleaned = item.description?.let(::stripSpotifyHtml).orEmpty()
      val looksBroken =
        cleaned.isBlank() ||
          cleaned.contains("href=", ignoreCase = true) ||
          cleaned.contains("spotify:playlist:", ignoreCase = true) ||
          cleaned.contains("spotify:artist:", ignoreCase = true)
      if (!looksBroken) cleaned
      else item.ownerName?.trim()?.takeIf { it.isNotBlank() } ?: "Spotify"
    }
    is SpotifyHomeFeedItem.Album ->
      item.artists.joinToString(", ") { it.name }.ifBlank { "Album" }
    is SpotifyHomeFeedItem.Artist -> "Artist"
    is SpotifyHomeFeedItem.Track ->
      item.artists.joinToString(", ") { it.name }.ifBlank { item.albumName ?: "Song" }
    is SpotifyHomeFeedItem.Generic ->
      item.subtitle?.takeIf { it.isNotBlank() } ?: "Spotify"
  }

private fun spotifyHomeItemImage(item: SpotifyHomeFeedItem): String? =
  when (item) {
    is SpotifyHomeFeedItem.Playlist -> item.imageUrl
    is SpotifyHomeFeedItem.Album -> item.imageUrl
    is SpotifyHomeFeedItem.Artist -> item.imageUrl
    is SpotifyHomeFeedItem.Track -> item.imageUrl
    is SpotifyHomeFeedItem.Generic -> item.imageUrl
  }

internal fun parseSpotifyAccentColor(hex: String?): Color? =
  hex?.takeIf { it.isNotBlank() }?.let { raw ->
    runCatching { Color(android.graphics.Color.parseColor(raw)) }.getOrNull()
  }

/**
 * Shared Spotify Home card used in both the Home [SpotifyHomeSectionRow] and the 2-column
 * `SpotifyHomeSectionScreen` ("Show all") grid.
 */
@Composable
fun SpotifyHomeFeedCard(
  item: SpotifyHomeFeedItem,
  onClick: () -> Unit,
  showTypeEyebrow: Boolean = false,
  activeMediaId: String? = null,
  isPlaying: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isArtist = item is SpotifyHomeFeedItem.Artist
  val isActive =
    activeMediaId != null &&
      item is SpotifyHomeFeedItem.Track &&
      item.id == activeMediaId
  val imageUrl = spotifyHomeItemImage(item)
  val title = spotifyHomeItemTitle(item)
  val subtitle = spotifyHomeItemSubtitle(item)
  val cardInteraction = remember { MutableInteractionSource() }
  val haptics = com.music.echo.utils.LocalHapticHelper.current
  val lastClickRef = remember { longArrayOf(0L) }
  val albumTypeEyebrow =
    if (showTypeEyebrow && item is SpotifyHomeFeedItem.Album) {
      item.albumType
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.lowercase()
        ?.replaceFirstChar { it.uppercase() }
        ?: "Album"
    } else null
  val accentHex =
    when (item) {
      is SpotifyHomeFeedItem.Playlist -> item.extractedColorHex
      is SpotifyHomeFeedItem.Track -> item.extractedColorHex
      is SpotifyHomeFeedItem.Generic -> item.extractedColorHex
      else -> null
    }
  val placeholderTint =
    remember(accentHex) {
      parseSpotifyAccentColor(accentHex)?.copy(alpha = 0.14f)
    }

  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(4.dp))
        .cadencePressScale(cardInteraction, pressedScale = 0.97f)
        .clickable(
          interactionSource = cardInteraction,
          indication = null,
          onClick = {
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastClickRef[0] >= 350L) {
              lastClickRef[0] = now
              haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
              onClick()
            }
          },
        ),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(1f)
          .clip(if (isArtist) CircleShape else RoundedCornerShape(4.dp))
          .background(placeholderTint ?: MaterialTheme.colorScheme.surfaceContainer),
    ) {
      Icon(
        imageVector = if (isArtist) Icons.Rounded.Person else Icons.Rounded.MusicNote,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.size(34.dp),
      )
      if (!imageUrl.isNullOrBlank()) {
        val cardArtModel =
          remember(imageUrl) {
            echo.music.iad1tya.utils.ArtworkCacheKey.request(
              context = context,
              rawUrl = imageUrl,
              sizePx = 512,
              tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.HERO,
            )
          }
        AsyncImage(
          model = cardArtModel,
          contentDescription = title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      if (isActive && !isArtist) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .padding(8.dp)
              .size(28.dp)
              .clip(CircleShape)
              .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) "Playing" else "Paused",
            tint = Color.Black,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    Spacer(Modifier.height(8.dp))

    if (albumTypeEyebrow != null) {
      Text(
        text = albumTypeEyebrow,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(bottom = 1.dp),
      )
    }

    Text(
      text = title,
      color = MaterialTheme.colorScheme.onSurface,
      fontSize = 13.5.sp,
      lineHeight = 17.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    if (subtitle.isNotBlank()) {
      Text(
        text = subtitle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        lineHeight = 15.5.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp),
      )
    }
  }
}

/**
 * Exact Spotify-style "New release from <Artist>" hero card:
 * - Clickable artist avatar + "New release from" eyebrow + bold artist name
 * - Horizontal dark card with square left artwork, "Single"/"Album" label, 3-dot icon,
 *   title, artist subtitle, + / green-check Save-to-Library button (Room DB AlbumEntity),
 *   and white circular Play button.
 */
@Composable
fun SpotifyNewReleaseHeroCard(
  album: SpotifyHomeFeedItem.Album,
  artistName: String,
  artistAvatarUrl: String?,
  eyebrow: String = "New release from",
  onArtistClick: () -> Unit,
  onAlbumClick: () -> Unit,
  onPlayClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val database = echo.music.iad1tya.LocalDatabase.current
  val scope = androidx.compose.runtime.rememberCoroutineScope()
  val rootSnackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val dbAlbumId = remember(album.id) { "SP_ALB_${album.id}" }
  val savedAlbum by
    remember(dbAlbumId) { database.album(dbAlbumId) }
      .collectAsStateWithLifecycle(initialValue = null)
  val isSaved = savedAlbum?.album?.bookmarkedAt != null
  var isTogglingSave by remember(dbAlbumId) { androidx.compose.runtime.mutableStateOf(false) }
  val releaseTypeLabel =
    album.albumType
      ?.takeIf { it.isNotBlank() }
      ?.replaceFirstChar { it.uppercase() }
      ?: "Single"
  val artistsSubtitle =
    album.artists.joinToString(", ") { it.name }.ifBlank { artistName }

  val toggleSave: () -> Unit = {
    if (!isTogglingSave) {
      isTogglingSave = true
      val snapshot = savedAlbum?.album
      val nowSaved = snapshot?.bookmarkedAt == null
      scope.launch {
        val result =
          kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
              database.withTransaction {
                if (!nowSaved && snapshot != null) {
                  update(snapshot.copy(bookmarkedAt = null))
                } else if (nowSaved) {
                  if (snapshot != null) {
                    update(snapshot.copy(bookmarkedAt = java.time.LocalDateTime.now()))
                  } else {
                    insert(
                      echo.music.iad1tya.db.entities.AlbumEntity(
                        id = dbAlbumId,
                        playlistId = null,
                        title = album.name,
                        thumbnailUrl = album.imageUrl,
                        songCount = 1,
                        duration = 0,
                        bookmarkedAt = java.time.LocalDateTime.now(),
                      ),
                    )
                  }
                }
              }
            }
          }
        isTogglingSave = false
        if (result.isSuccess) {
          val activityKey = "album:$dbAlbumId"
          if (nowSaved) {
            echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(context, activityKey)
          } else {
            echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(context, activityKey)
          }
          echo.music.iad1tya.ui.component.showLibraryFeedback(
            message = if (nowSaved) "Added to Your Library" else "Removed from Your Library",
            snackbarHostState = rootSnackbarHostState,
            scope = scope,
            context = context,
          )
        } else {
          echo.music.iad1tya.ui.component.showLibraryFeedback(
            message = "Couldn't update Your Library. Please try again.",
            snackbarHostState = rootSnackbarHostState,
            scope = scope,
            context = context,
          )
        }
      }
    }
  }

  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
  ) {
    // Pressable artist header -> opens Artist page
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .clickable(onClick = onArtistClick)
          .padding(vertical = 4.dp),
    ) {
      SpotifyArtistHeaderAvatar(
        imageUrl = artistAvatarUrl,
        contentDescription = artistName,
        size = 42.dp,
      )
      Spacer(Modifier.width(10.dp))
      Column {
        Text(
          text = eyebrow,
          color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
          fontSize = 11.5.sp,
          lineHeight = 14.sp,
        )
        Text(
          text = artistName,
          color = Color.White,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.35).sp,
          lineHeight = 23.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Spacer(Modifier.height(10.dp))

    // Horizontal Spotify release card
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 128.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet)
          .clickable(onClick = onAlbumClick),
    ) {
      AsyncImage(
        model =
          remember(album.imageUrl) {
            echo.music.iad1tya.utils.ArtworkCacheKey.request(
              context = context,
              rawUrl = album.imageUrl,
              sizePx = 384,
              tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.CARD,
            )
          },
        contentDescription = album.name,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.size(128.dp)
            .background(echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated),
      )
      Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier =
          Modifier.weight(1f)
            .heightIn(min = 128.dp)
            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
      ) {
        Column {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = releaseTypeLabel,
              color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Medium,
            )
            IconButton(
              onClick = onAlbumClick,
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = "More options",
                tint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          Text(
            text = album.name,
            color = Color.White,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 17.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 10.dp),
          )
          Text(
            text = artistsSubtitle,
            color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp, end = 10.dp),
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          echo.music.iad1tya.ui.component.SaveToggleButton(
            saved = isSaved,
            onClick = toggleSave,
            enabled = !isTogglingSave,
            iconSize = 24.dp,
            touchSize = 48.dp,
            unsavedTint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
          )

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onPlayClick),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(32.dp)
                  .clip(CircleShape)
                  .background(Color.White),
            ) {
              Icon(
                painter = painterResource(R.drawable.play),
                contentDescription = "Play",
                tint = Color.Black,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Spotify-style Featured Tinted Preview Card ("This Is Jokhay", "Made for you",
 * "Based on your recent listening", "For fans of <Artist>") with muted dominant color wash,
 * song count summary, Preview pill, Save (+/check) button, and white circular Play CTA.
 */
@Composable
private fun PreviewEqualizerBars(
  tint: Color = Color.White,
  modifier: Modifier = Modifier,
) {
  val budget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
  val animate = budget.animateInFeed
  val b1: androidx.compose.runtime.State<Float>
  val b2: androidx.compose.runtime.State<Float>
  val b3: androidx.compose.runtime.State<Float>
  if (animate) {
    val transition = rememberInfiniteTransition(label = "preview_eq")
    b1 = transition.animateFloat(
      initialValue = 0.30f,
      targetValue = 1.0f,
      animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
      label = "peq1",
    )
    b2 = transition.animateFloat(
      initialValue = 0.95f,
      targetValue = 0.28f,
      animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
      label = "peq2",
    )
    b3 = transition.animateFloat(
      initialValue = 0.45f,
      targetValue = 0.92f,
      animationSpec = infiniteRepeatable(tween(480, easing = LinearEasing), RepeatMode.Reverse),
      label = "peq3",
    )
  } else {
    b1 = remember { androidx.compose.runtime.mutableFloatStateOf(0.55f) }
    b2 = remember { androidx.compose.runtime.mutableFloatStateOf(0.95f) }
    b3 = remember { androidx.compose.runtime.mutableFloatStateOf(0.70f) }
  }
  androidx.compose.foundation.Canvas(modifier = modifier.width(11.5.dp).height(12.dp)) {
    val barW = 2.5.dp.toPx()
    val gap = 2.dp.toPx()
    val r = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx())
    val fracs = floatArrayOf(b1.value, b2.value, b3.value)
    for (i in 0..2) {
      val h = size.height * fracs[i].coerceIn(0.22f, 1f)
      drawRoundRect(
        color = tint,
        topLeft = androidx.compose.ui.geometry.Offset(i * (barW + gap), size.height - h),
        size = androidx.compose.ui.geometry.Size(barW, h),
        cornerRadius = r,
      )
    }
  }
}

private fun calmSpotifyCardColor(raw: Color): Color =
  echo.music.iad1tya.ui.theme.ArtworkPaletteCache.clampDarkTint(
    raw = raw,
    maxSaturation = 0.34f,
    minValue = 0.18f,
    maxValue = 0.28f,
  )

@Composable
fun SpotifyFeaturedPreviewCard(
  sectionTitle: String,
  playlist: SpotifyHomeFeedItem.Playlist,
  artistHeaderName: String? = null,
  artistHeaderAvatarUrl: String? = null,
  onArtistClick: (() -> Unit)? = null,
  isPreviewActive: Boolean = false,
  isPreviewBuffering: Boolean = false,
  isPreviewPlaying: Boolean = false,
  previewTrackLabel: String? = null,
  isDirectPlayLoading: Boolean = false,
  isThisPlaylistPlaying: Boolean = false,
  onTogglePreview: () -> Unit = {},
  onOpenPlaylist: () -> Unit,
  onPlayPlaylist: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val database = echo.music.iad1tya.LocalDatabase.current
  val scope = androidx.compose.runtime.rememberCoroutineScope()
  val rootSnackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val canonicalPlaylistId = remember(playlist.id) { "SP_${playlist.id}" }
  val legacyPlaylistId = remember(playlist.id) { "SP_PL_${playlist.id}" }
  val canonicalBrowseId = remember(playlist.id) { "spotify:${playlist.id}" }
  val savedPlaylist by
    remember(canonicalBrowseId) { database.playlistByBrowseId(canonicalBrowseId) }
      .collectAsStateWithLifecycle(initialValue = null)
  val isSaved = savedPlaylist?.playlist?.bookmarkedAt != null
  var isTogglingSave by remember(canonicalPlaylistId) { androidx.compose.runtime.mutableStateOf(false) }
  val toggleSavePlaylist: () -> Unit = {
    if (!isTogglingSave) {
      isTogglingSave = true
      scope.launch {
        val outcome =
          kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
              var resolvedSaved = false
              database.withTransaction {
                val existingCanonical = getPlaylistByIdBlocking(canonicalPlaylistId)?.playlist
                val existingLegacy = getPlaylistByIdBlocking(legacyPlaylistId)?.playlist
                val currentlySaved =
                  existingCanonical?.bookmarkedAt != null ||
                    existingLegacy?.bookmarkedAt != null
                val nowSaved = !currentlySaved
                val now = java.time.LocalDateTime.now()
                if (nowSaved) {
                  if (existingCanonical != null) {
                    update(
                      existingCanonical.copy(
                        name = playlist.name.ifBlank { existingCanonical.name },
                        browseId = canonicalBrowseId,
                        thumbnailUrl = playlist.imageUrl ?: existingCanonical.thumbnailUrl,
                        remoteSongCount = playlist.totalCount.takeIf { it > 0 } ?: existingCanonical.remoteSongCount,
                        bookmarkedAt = now,
                        lastUpdateTime = now,
                        isEditable = false,
                        isLocal = false,
                      ),
                    )
                  } else {
                    insert(
                      echo.music.iad1tya.db.entities.PlaylistEntity(
                        id = canonicalPlaylistId,
                        name = playlist.name.ifBlank { "Spotify Playlist" },
                        browseId = canonicalBrowseId,
                        thumbnailUrl = playlist.imageUrl,
                        remoteSongCount = playlist.totalCount.takeIf { it > 0 },
                        isEditable = false,
                        isLocal = false,
                        bookmarkedAt = now,
                        lastUpdateTime = now,
                      ),
                    )
                  }
                } else {
                  existingCanonical?.let { update(it.copy(bookmarkedAt = null, lastUpdateTime = now)) }
                }
                // Remove any legacy duplicate written by older builds using SP_PL_<id>
                existingLegacy?.let { delete(it) }
                resolvedSaved = nowSaved
              }
              val ownerKey = echo.music.iad1tya.spotify.SpotifyAccountScope.activeOwnerKey(context)
              val savedIds =
                echo.music.iad1tya.spotify.SpotifyAccountScope.readSavedIds(context, ownerKey).toMutableSet()
              val unsavedIds =
                echo.music.iad1tya.spotify.SpotifyAccountScope.readUnsavedIds(context, ownerKey).toMutableSet()
              if (resolvedSaved) {
                savedIds.add(playlist.id)
                unsavedIds.remove(playlist.id)
              } else {
                savedIds.remove(playlist.id)
                unsavedIds.add(playlist.id)
              }
              echo.music.iad1tya.spotify.SpotifyAccountScope.writeScopedSets(context, ownerKey, savedIds, unsavedIds)
              resolvedSaved
            }
          }
        isTogglingSave = false
        outcome
          .onSuccess { nowSaved ->
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
              runCatching {
                com.music.echo.spotify.SpotifyTwoWaySyncManager.setPlaylistSaved(
                  context = context,
                  playlistId = playlist.id,
                  saved = nowSaved,
                )
              }
            }
            val activityKey = "playlist:$canonicalPlaylistId"
            if (nowSaved) {
              echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(context, activityKey)
            } else {
              echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(context, activityKey)
            }
            echo.music.iad1tya.ui.component.showLibraryFeedback(
              message = if (nowSaved) "Added to Your Library" else "Removed from Your Library",
              snackbarHostState = rootSnackbarHostState,
              scope = scope,
              context = context,
            )
          }
          .onFailure {
            echo.music.iad1tya.ui.component.showLibraryFeedback(
              message = "Couldn't update Your Library. Please try again.",
              snackbarHostState = rootSnackbarHostState,
              scope = scope,
              context = context,
            )
          }
      }
    }
  }
  val fallbackSurface = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet
  val targetBaseColor =
    remember(playlist.extractedColorHex, fallbackSurface) {
      val parsed = parseSpotifyAccentColor(playlist.extractedColorHex)
      if (parsed != null) calmSpotifyCardColor(parsed) else calmSpotifyCardColor(fallbackSurface)
    }
  val baseColor by
    animateColorAsState(
      targetValue = targetBaseColor,
      animationSpec = tween(durationMillis = 450),
      label = "spotify_card_base_tint",
    )
  val endColor by
    animateColorAsState(
      targetValue =
        Color(
          red = (targetBaseColor.red * 0.78f).coerceAtLeast(0.05f),
          green = (targetBaseColor.green * 0.78f).coerceAtLeast(0.05f),
          blue = (targetBaseColor.blue * 0.78f).coerceAtLeast(0.05f),
          alpha = 1f,
        ),
      animationSpec = tween(durationMillis = 450),
      label = "spotify_card_end_tint",
    )
  val descriptionLine =
    remember(playlist.totalCount, playlist.description, playlist.ownerName) {
      val cleanDesc = spotifyHomeItemSubtitle(playlist)
      val countPart = if (playlist.totalCount > 0) "${playlist.totalCount} songs" else null
      listOfNotNull(countPart, cleanDesc.takeIf { it.isNotBlank() && it != "Spotify" })
        .joinToString(" • ")
        .ifBlank { playlist.ownerName ?: "Spotify" }
    }

  Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    if (!artistHeaderName.isNullOrBlank()) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
          Modifier.fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(if (onArtistClick != null) Modifier.clickable(onClick = onArtistClick) else Modifier)
            .padding(vertical = 2.dp),
      ) {
        SpotifyArtistHeaderAvatar(
          imageUrl = artistHeaderAvatarUrl,
          contentDescription = artistHeaderName,
          size = 38.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "For fans of",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
          )
          Text(
            text = artistHeaderName,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 20.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.35).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    } else {
      Text(
        text = sectionTitle,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.35).sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(bottom = 10.dp),
      )
    }

    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(Brush.verticalGradient(listOf(baseColor, endColor)))
          .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
          .clickable(onClick = onOpenPlaylist)
          .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        AsyncImage(
          model =
            remember(playlist.imageUrl) {
              echo.music.iad1tya.utils.ArtworkCacheKey.request(
                context = context,
                rawUrl = playlist.imageUrl,
                sizePx = 264,
                tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.CARD,
              )
            },
          contentDescription = playlist.name,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(88.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(Color.Black.copy(alpha = 0.25f)),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = playlist.name,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = playlist.ownerName?.takeIf { it.isNotBlank() } ?: "Spotify",
            color = Color.White.copy(alpha = 0.76f),
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Text(
        text = descriptionLine,
        color = Color.White.copy(alpha = 0.82f),
        fontSize = 13.sp,
        lineHeight = 17.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        val pillState =
          when {
            isPreviewActive && isPreviewBuffering -> 1
            isPreviewActive && (isPreviewPlaying || !previewTrackLabel.isNullOrBlank()) -> 2
            else -> 0
          }
        Box(
          contentAlignment = Alignment.CenterStart,
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            onClick = onTogglePreview,
            shape = CircleShape,
            color = Color.Black.copy(alpha = if (pillState == 2) 0.42f else 0.24f),
            border =
              BorderStroke(
                0.75.dp,
                Color.White.copy(alpha = if (pillState == 2) 0.26f else 0.16f),
              ),
          ) {
            AnimatedContent(
              targetState = pillState,
              transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
              label = "preview_pill_state",
            ) { state ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
              ) {
                when (state) {
                  1 -> {
                    CircularProgressIndicator(
                      strokeWidth = 1.8.dp,
                      color = Color.White,
                      modifier = Modifier.size(13.dp),
                    )
                    Text(
                      text = "Loading preview...",
                      color = Color.White.copy(alpha = 0.92f),
                      fontSize = 12.5.sp,
                      fontWeight = FontWeight.Medium,
                      maxLines = 1,
                    )
                  }
                  2 -> {
                    PreviewEqualizerBars(tint = Color.White)
                    val marqueeBudget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
                    Text(
                      text = previewTrackLabel?.takeIf { it.isNotBlank() } ?: "Playing preview",
                      color = Color.White,
                      fontSize = 12.5.sp,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      modifier =
                        if (marqueeBudget.animateInFeed) Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                        else Modifier,
                    )
                  }
                  else -> {
                    Icon(
                      painter = painterResource(R.drawable.volume_off),
                      contentDescription = null,
                      tint = Color.White.copy(alpha = 0.90f),
                      modifier = Modifier.size(15.dp),
                    )
                    Text(
                      text = "Preview playlist",
                      color = Color.White.copy(alpha = 0.92f),
                      fontSize = 12.5.sp,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          echo.music.iad1tya.ui.component.SaveToggleButton(
            saved = isSaved,
            onClick = toggleSavePlaylist,
            enabled = !isTogglingSave,
            iconSize = 24.dp,
            touchSize = 36.dp,
            unsavedTint = Color.White,
          )

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(40.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(enabled = !isDirectPlayLoading, onClick = onPlayPlaylist),
          ) {
            if (isDirectPlayLoading) {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = Color.Black,
                modifier = Modifier.size(18.dp),
              )
            } else {
              Icon(
                painter =
                  painterResource(
                    if (isThisPlaylistPlaying) R.drawable.pause else R.drawable.play,
                  ),
                contentDescription =
                  if (isThisPlaylistPlaying) "Pause playlist" else "Play playlist",
                tint = Color.Black,
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }
      }
    }
  }
}
