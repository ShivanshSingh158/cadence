package echo.music.iad1tya.ui.screens.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.music.echo.metadata.cleaner.ApiText
import com.music.innertube.NewPipeChannelSearchItem
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.CadenceSubtitleFormatter
import echo.music.iad1tya.ui.component.EpisodeProgressBar
import echo.music.iad1tya.ui.component.rememberEpisodeState
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.utils.ListenerFormatUtils
import echo.music.iad1tya.utils.makeTimeString

/** Formats a clean, zero-duplication subtitle for any search entity. */
internal fun formatUnifiedSearchSubtitle(item: YTItem): String =
  when (item) {
    is SongItem -> {
      val artists =
        item.artists
          .map { ApiText.stripTopicSuffix(it.name) }
          .filter { it.isNotBlank() && !ApiText.isEntityTypeLabel(it) }
          .distinct()
          .joinToString(", ")
      val dur = item.duration?.takeIf { it > 0 }?.let { makeTimeString(it * 1000L) }
      when {
        item.isPodcastEpisode -> {
          val dateOrDur = item.publishedText?.takeIf { it.isNotBlank() } ?: dur
          CadenceSubtitleFormatter.format("Episode", artists.ifBlank { null }, dateOrDur, rowTitle = item.title)
        }
        item.isVideoSong ->
          CadenceSubtitleFormatter.format("Video", artists.ifBlank { null }, dur, rowTitle = item.title)
        else ->
          CadenceSubtitleFormatter.format("Song", artists.ifBlank { null }, dur, rowTitle = item.title)
      }
    }
    is AlbumItem -> {
      val artists =
        item.artists
          .orEmpty()
          .map { ApiText.stripTopicSuffix(it.name) }
          .filter { it.isNotBlank() && !ApiText.isEntityTypeLabel(it) }
          .distinct()
          .joinToString(", ")
      val year = item.year?.takeIf { it in 1900..2099 }?.toString()
      CadenceSubtitleFormatter.format("Album", artists.ifBlank { null }, year, rowTitle = item.title)
    }
    is ArtistItem -> "Artist"
    is PlaylistItem -> {
      val typeLabel = if (item.isPodcast) "Podcast" else "Playlist"
      val rawOwner = item.author?.name.orEmpty()
      val (cleanOwner, _) =
        if (rawOwner.contains("•") || rawOwner.contains(",")) {
          ApiText.parsePlaylistMeta(rawOwner.split("•", ","))
        } else {
          ApiText.stripTopicSuffix(rawOwner).takeIf { it.isNotBlank() && !ApiText.isEntityTypeLabel(it) } to null
        }
      CadenceSubtitleFormatter.format(typeLabel, cleanOwner, rowTitle = item.title)
    }
  }

/**
 * Elevated rounded hero card for the top search match in live typing & submitted `All` views.
 * Shared across `SearchScreen` and `OnlineSearchResult` with 48dp Play/Pause CTA synced to playback.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TopResultHeroCard(
  item: YTItem,
  isActive: Boolean,
  isPlaying: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  onPlayClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val haptics = com.music.echo.utils.LocalHapticHelper.current
  val isArtist = item is ArtistItem
  val isPodcastShow = item is PlaylistItem && item.isPodcast
  val entityLabel =
    when (item) {
      is ArtistItem -> "Artist"
      is AlbumItem -> "Album"
      is PlaylistItem -> if (item.isPodcast) "Podcast" else "Playlist"
      is SongItem -> when {
        item.isPodcastEpisode -> "Episode"
        item.isVideoSong -> "Video"
        else -> "Song"
      }
    }
  val creatorLine =
    when (item) {
      is ArtistItem -> null
      is AlbumItem -> item.artists.orEmpty().joinToString(", ") { ApiText.stripTopicSuffix(it.name) }.ifBlank { null }
      is PlaylistItem -> item.author?.name?.let { ApiText.stripTopicSuffix(it) }?.takeIf { it.isNotBlank() }
      is SongItem -> item.artists.joinToString(", ") { ApiText.stripTopicSuffix(it.name) }.ifBlank { null }
    }
  val isVideoRow = item is SongItem && item.isVideoSong && !item.isPodcastEpisode
  val thumbWidth = if (isVideoRow) 72.dp else 50.dp
  val thumbHeight = 50.dp
  val thumbShape = if (isArtist) CircleShape else RoundedCornerShape(6.dp)
  val thumbModel =
    remember(item.thumbnail) {
      item.thumbnail?.takeIf { it.isNotBlank() }?.let {
        ImageRequest.Builder(context).data(it).size(180, 180).build()
      }
    }
  val cardInteraction = remember { MutableInteractionSource() }
  val playInteraction = remember { MutableInteractionSource() }
  val subtitleLine =
    listOfNotNull(entityLabel, creatorLine).joinToString(" • ")

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .cadencePressScale(cardInteraction, pressedScale = 0.985f)
        .combinedClickable(
          interactionSource = cardInteraction,
          indication = null,
          onClick = {
            haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
            onClick()
          },
          onLongClick = onLongClick,
        )
        .padding(horizontal = 16.dp, vertical = 7.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(width = thumbWidth, height = thumbHeight)
          .clip(thumbShape)
          .background(CadenceTokens.surfaceElevated),
    ) {
      if (thumbModel != null) {
        AsyncImage(
          model = thumbModel,
          contentDescription = item.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          imageVector =
            when {
              isArtist -> Icons.Rounded.Person
              isPodcastShow || (item is SongItem && item.isPodcastEpisode) -> Icons.Rounded.Podcasts
              else -> Icons.Rounded.MusicNote
            },
          contentDescription = null,
          tint = CadenceTokens.textSecondary,
          modifier = Modifier.size(22.dp),
        )
      }
    }

    Spacer(Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = item.title,
        color = CadenceTokens.positive,
        fontSize = 15.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitleLine,
        style = MaterialTheme.typography.bodySmall,
        color = if (isActive) CadenceTokens.positive.copy(alpha = 0.85f) else CadenceTokens.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(Modifier.width(8.dp))

    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(38.dp)
          .cadencePressScale(playInteraction, pressedScale = 0.90f)
          .clip(CircleShape)
          .background(CadenceTokens.positive.copy(alpha = if (isActive && isPlaying) 0.22f else 0.14f))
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
        imageVector = if (isActive && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = if (isActive && isPlaying) "Pause" else "Play",
        tint = CadenceTokens.positive,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

/**
 * Unified Spotify-tier row used identically across Recents, Live Typing Top Results, and
 * Submitted Search Results. Every trailing action enforces a `48 dp` minimum touch target.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UnifiedSearchRow(
  item: YTItem,
  isActive: Boolean,
  isPlaying: Boolean,
  isSaved: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onMoreClick: () -> Unit,
  onToggleSave: (() -> Unit)? = null,
  onRemoveRecent: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isArtist = item is ArtistItem
  val isVideoOrEpisode = item is SongItem && (item.isVideoSong || item.isPodcastEpisode)
  val isPodcastShow = item is PlaylistItem && item.isPodcast
  val isFollowable = isArtist || isPodcastShow
  val episodeState = if (item is SongItem && item.isPodcastEpisode) rememberEpisodeState(item) else null

  val thumbShape =
    when {
      isArtist -> CircleShape
      isPodcastShow || (item is SongItem && item.isPodcastEpisode) -> RoundedCornerShape(6.dp)
      else -> RoundedCornerShape(4.dp)
    }
  val thumbWidth = if (isVideoOrEpisode) 64.dp else 48.dp
  val thumbHeight = if (isVideoOrEpisode) 36.dp else 48.dp
  val thumbModel =
    remember(item.thumbnail, isVideoOrEpisode) {
      item.thumbnail?.takeIf { it.isNotBlank() }?.let {
        echo.music.iad1tya.utils.ArtworkCacheKey.request(
          context = context,
          rawUrl = it,
          sizePx = if (isVideoOrEpisode) 192 else 144,
          widthPx = if (isVideoOrEpisode) 192 else 144,
          heightPx = if (isVideoOrEpisode) 108 else 144,
          tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.THUMB,
        )
      }
    }
  val subtitle = remember(item) { formatUnifiedSearchSubtitle(item) }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.width(thumbWidth)
          .height(thumbHeight)
          .clip(thumbShape)
          .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      if (thumbModel != null) {
        AsyncImage(
          model = thumbModel,
          contentDescription = item.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          imageVector =
            when {
              isArtist -> Icons.Rounded.Person
              isPodcastShow || (item is SongItem && item.isPodcastEpisode) -> Icons.Rounded.Podcasts
              else -> Icons.Rounded.MusicNote
            },
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
          modifier = Modifier.size(20.dp),
        )
      }
    }

    Spacer(Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (isActive) {
          echo.music.iad1tya.ui.component.PlayingIndicator(
            color = accentColor,
            isPlaying = isPlaying,
            bars = 3,
            barWidth = 2.5.dp,
            barSpacing = 1.5.dp,
            modifier = Modifier.padding(end = 5.dp).height(12.dp),
          )
        }
        Text(
          text = item.title,
          color = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface,
          fontSize = 14.5.sp,
          lineHeight = 18.sp,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (item is SongItem && item.isVideoSong && !item.isPodcastEpisode) {
          Icon(
            imageVector = Icons.Rounded.SmartDisplay,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(12.dp),
          )
        }
        if (item.explicit) {
          echo.music.iad1tya.ui.component.Icon.Explicit(
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            trailingSpacing = 0.dp,
          )
        }
        Text(
          text = subtitle,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 12.5.sp,
          lineHeight = 16.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (episodeState != null) {
        EpisodeProgressBar(episodeState, Modifier.padding(top = 2.dp, end = 6.dp))
      }
    }

    if (isFollowable && onToggleSave != null) {
      FollowPillButton(
        isFollowing = isSaved,
        accentColor = accentColor,
        onClick = onToggleSave,
      )
    } else if (onToggleSave != null) {
      IconButton(onClick = onToggleSave, modifier = Modifier.size(48.dp)) {
        if (isSaved) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(20.dp)
                .clip(CircleShape)
                .background(CadenceTokens.positive),
          ) {
            Icon(
              painter = painterResource(R.drawable.check),
              contentDescription = stringResource(R.string.liked),
              tint = Color.Black,
              modifier = Modifier.size(13.dp),
            )
          }
        } else {
          Icon(
            imageVector = Icons.Outlined.AddCircleOutline,
            contentDescription = stringResource(R.string.save),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp),
          )
        }
      }
    }

    if (onRemoveRecent != null) {
      IconButton(onClick = onRemoveRecent, modifier = Modifier.size(48.dp)) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Remove from Recents",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(19.dp),
        )
      }
    } else {
      IconButton(onClick = onMoreClick, modifier = Modifier.size(48.dp)) {
        Icon(
          painter = painterResource(R.drawable.more_vert),
          contentDescription = stringResource(R.string.more_options),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(19.dp),
        )
      }
    }
  }
}

@Composable
fun UnifiedChannelRow(
  channel: NewPipeChannelSearchItem,
  isFollowing: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  onToggleFollow: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val subText =
    remember(channel.subscriberCount) {
      val c = channel.subscriberCount
      if (c == null || c <= 0L) null
      else {
        val raw =
          when {
            c >= 1_000_000L -> String.format("%.1fM", c / 1_000_000.0)
            c >= 1_000L -> String.format("%.1fK", c / 1_000.0)
            else -> "$c"
          }
        ListenerFormatUtils.formatSubscribers(raw)
      }
    }
  val avatarModel =
    remember(channel.avatarUrl) {
      channel.avatarUrl?.takeIf { it.isNotBlank() }?.let {
        ImageRequest.Builder(context).data(it).size(144).build()
      }
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(48.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      if (avatarModel != null) {
        AsyncImage(
          model = avatarModel,
          contentDescription = channel.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          imageVector = Icons.Rounded.Podcasts,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.size(22.dp),
        )
      }
    }

    Spacer(Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = ApiText.stripTopicSuffix(channel.name),
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 14.5.sp,
          lineHeight = 18.sp,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (channel.isVerified) {
          Icon(
            imageVector = Icons.Rounded.Verified,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(14.dp),
          )
        }
      }
      Text(
        text = listOfNotNull("Channel", subText).joinToString(" • "),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    FollowPillButton(
      isFollowing = isFollowing,
      accentColor = accentColor,
      onClick = onToggleFollow,
    )
  }
}

@Composable
private fun FollowPillButton(
  isFollowing: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
) {
  val pillBorder =
    if (isFollowing) accentColor.copy(alpha = 0.8f)
    else MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.height(48.dp)
        .clip(CircleShape)
        .clickable(onClick = onClick)
        .padding(horizontal = 4.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.height(30.dp)
          .clip(CircleShape)
          .border(1.dp, pillBorder, CircleShape)
          .padding(horizontal = 12.dp),
    ) {
      Text(
        text = if (isFollowing) "Following" else "Follow",
        color = if (isFollowing) accentColor else MaterialTheme.colorScheme.onSurface,
        fontSize = 12.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
      )
    }
  }
}
