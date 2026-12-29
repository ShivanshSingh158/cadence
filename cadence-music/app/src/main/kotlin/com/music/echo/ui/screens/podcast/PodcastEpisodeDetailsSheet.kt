@file:OptIn(ExperimentalMaterial3Api::class)

package echo.music.iad1tya.ui.screens.podcast

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.pages.PodcastPage
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.db.entities.PlaylistSongMap
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.PlaybackContext
import echo.music.iad1tya.ui.component.CadenceModalSheet
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.SavedEpisodesStore
import echo.music.iad1tya.utils.joinByBullet
import echo.music.iad1tya.utils.makeTimeString
import java.time.LocalDateTime
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** In-memory cache of fetched episode metadata so reopening a sheet shows description/date instantly. */
private data class CachedEpisodeDetails(
  val description: String? = null,
  val publishedText: String? = null,
  val thumbnail: String? = null,
  val duration: Int? = null,
  val title: String? = null,
)

private val episodeDetailsCache = LruCache<String, CachedEpisodeDetails>(100)

/**
 * Shared Spotify-style Podcast Episode Detail bottom sheet used across Home resume tiles,
 * Continue Listening, Recents, PodcastShowScreen, and YourEpisodesScreen.
 */
@Composable
fun PodcastEpisodeDetailsSheet(
  episode: SongItem,
  navController: NavController,
  onDismiss: () -> Unit,
  showTitle: String? = episode.artists.firstOrNull()?.name,
  showBrowseId: String? = episode.artists.firstOrNull()?.id,
  isSavedOverride: Boolean? = null,
  onToggleSave: ((SongItem) -> Unit)? = null,
  onPlayOrResume: ((SongItem, Boolean) -> Unit)? = null,
  onToggleDownload: ((SongItem) -> Unit)? = null,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val playerConnection = LocalPlayerConnection.current
  val scope = rememberCoroutineScope()

  val episodeProgressMap by PodcastProgress.entries.collectAsStateWithLifecycle()
  val downloads by downloadUtil.downloads.collectAsStateWithLifecycle()
  val progress = episodeProgressMap[episode.id]
  val dlState = downloads[episode.id]?.state

  // Reactive saved state (account-partition-aware!) when caller does not supply isSavedOverride
  val liveSavedIds by
    remember(context) { SavedEpisodesStore.observeIdsStatic(context) }
      .collectAsStateWithLifecycle(initialValue = emptySet())
  var optimisticSavedOverride by remember(episode.id) { mutableStateOf<Boolean?>(null) }
  val isSaved = isSavedOverride ?: optimisticSavedOverride ?: (episode.id in liveSavedIds)

  // Cached/fetched enrichment for description & publishedText when opening from Home/Recents/Continue Listening
  val cached = remember(episode.id) { episodeDetailsCache.get(episode.id) }
  var fetchedDetails by remember(episode.id) { mutableStateOf(cached) }
  val needsFetch =
    (episode.description.isNullOrBlank() && fetchedDetails?.description.isNullOrBlank()) ||
      (episode.publishedText.isNullOrBlank() && fetchedDetails?.publishedText.isNullOrBlank())
  var isFetchingDetails by remember(episode.id) { mutableStateOf(false) }

  val effectiveShowId = showBrowseId?.takeIf { it.isNotBlank() } ?: progress?.showBrowseId
  val effectiveShowTitle =
    showTitle?.takeIf { it.isNotBlank() } ?: progress?.show?.takeIf { it.isNotBlank() }
  val cleanShowRouteId =
    effectiveShowId?.let { raw ->
      if (PodcastPage.isShowBrowseId(raw)) PodcastPage.showId(raw) else raw.removePrefix("MPSP")
    }?.takeIf { it.isNotBlank() }

  LaunchedEffect(episode.id, effectiveShowId) {
    if (!needsFetch || episodeDetailsCache.get(episode.id) != null) return@LaunchedEffect
    if (effectiveShowId.isNullOrBlank()) return@LaunchedEffect
    isFetchingDetails = true
    val loaded =
      withContext(Dispatchers.IO) {
        if (echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(effectiveShowId)) {
          val bundle = echo.music.iad1tya.podcast.PodcastContentRepository.loadEnrichment(episode.id, (episode.duration ?: 0) * 1000L)
          bundle?.let {
            CachedEpisodeDetails(
              description = it.description.takeIf(String::isNotBlank),
              publishedText = it.uploadDate?.takeIf(String::isNotBlank),
              thumbnail = episode.thumbnail.takeIf(String::isNotBlank),
              duration = episode.duration?.takeIf { d -> d > 0 },
              title = episode.title.takeIf(String::isNotBlank),
            )
          }
        } else {
          val rawShowId = echo.music.iad1tya.podcast.PodcastIdNormalizer.stripPlaylistPrefix(effectiveShowId)
          val page =
            YouTube.podcast(rawShowId).getOrNull()
              ?: YouTube.playlist(rawShowId).getOrNull()
          page?.songs?.firstOrNull { it.id == episode.id }?.let { matched ->
            CachedEpisodeDetails(
              description = matched.description?.takeIf { it.isNotBlank() },
              publishedText = matched.publishedText?.takeIf { it.isNotBlank() },
              thumbnail = matched.thumbnail.takeIf { it.isNotBlank() },
              duration = matched.duration?.takeIf { it > 0 },
              title = matched.title.takeIf { it.isNotBlank() },
            )
          }
        }
      }
    isFetchingDetails = false
    if (loaded != null) {
      episodeDetailsCache.put(episode.id, loaded)
      fetchedDetails = loaded
    }
  }

  val resolvedEpisode =
    remember(episode, fetchedDetails) {
      episode.copy(
        title = fetchedDetails?.title?.takeIf { episode.title.isBlank() } ?: episode.title,
        thumbnail =
          episode.thumbnail.takeIf { it.isNotBlank() } ?: fetchedDetails?.thumbnail.orEmpty(),
        duration = episode.duration?.takeIf { it > 0 } ?: fetchedDetails?.duration,
        description =
          episode.description?.takeIf { it.isNotBlank() } ?: fetchedDetails?.description,
        publishedText =
          episode.publishedText?.takeIf { it.isNotBlank() } ?: fetchedDetails?.publishedText,
      )
    }

  val defaultPlayOrResume: (SongItem, Boolean) -> Unit = { ep, openVideo ->
    echo.music.iad1tya.podcast.PodcastPlayerLauncher.openEpisode(
      playerConnection = playerConnection,
      item = ep,
      mode =
        if (openVideo) echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO
        else echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.AUDIO,
      queueItems = listOf(ep),
      queueTitle = effectiveShowTitle ?: ep.title,
      showBrowseId = cleanShowRouteId,
      showTitle = effectiveShowTitle,
    )
  }

  val defaultToggleSave: (SongItem) -> Unit = { ep ->
    val willSave = !isSaved
    optimisticSavedOverride = willSave
    echo.music.iad1tya.utils.CadenceBackgroundScope.io.launch {
      val remoteOk =
        SavedEpisodesStore.setSavedInRoomAndPrefs(
          context = context,
          database = database,
          metadata = ep.toMediaMetadata(),
          saved = willSave,
          showTitle = effectiveShowTitle,
          showBrowseId = effectiveShowId,
          autoDownload = true,
          syncWatchLater = true,
        )
      optimisticSavedOverride = null
      val msg =
        when {
          willSave && remoteOk -> "Added to Your Episodes"
          willSave -> "Added to Your Episodes · Will sync online"
          remoteOk -> "Removed from Your Episodes"
          else -> "Removed from Your Episodes · Will sync online"
        }
      showCadenceFeedback(message = msg, context = context, durationMs = 2200L)
    }
  }

  val defaultToggleDownload: (SongItem) -> Unit = { ep ->
    val state = downloads[ep.id]?.state
    if (
      state == Download.STATE_COMPLETED ||
        state == Download.STATE_DOWNLOADING ||
        state == Download.STATE_QUEUED
    ) {
      downloadCoordinator.removeTrackDownloads(listOf(ep.id))
    } else {
      downloadCoordinator.enqueueTrackItems(
        listOf(ep),
        collectionType = echo.music.iad1tya.db.entities.PinnedDownloadEntity.TYPE_PODCAST,
      )
    }
  }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp)
          .padding(bottom = 16.dp),
    ) {
      val windowLayout = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current
      if (windowLayout.isShortHeight) {
        // Side-by-side compact header on short landscape (844x390) so Play stays visible above the fold!
        androidx.compose.foundation.layout.Row(
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          AsyncImage(
            model = resolvedEpisode.thumbnail.takeIf { it.isNotBlank() },
            contentDescription = resolvedEpisode.title,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.width(160.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(CadenceTokens.surfaceCard),
          )
          Text(
            text = resolvedEpisode.title,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold,
            color = CadenceTokens.textPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
        }
      } else {
        AsyncImage(
          model = resolvedEpisode.thumbnail.takeIf { it.isNotBlank() },
          contentDescription = resolvedEpisode.title,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(max = if (windowLayout.isCompactPhone) androidx.compose.ui.unit.Dp.Unspecified else 220.dp)
              .aspectRatio(16f / 9f)
              .clip(RoundedCornerShape(12.dp))
              .background(CadenceTokens.surfaceCard),
        )

        Text(
          text = resolvedEpisode.title,
          fontSize = 18.sp,
          lineHeight = 23.sp,
          fontWeight = FontWeight.Bold,
          color = CadenceTokens.textPrimary,
        )
      }

      // Subtle tappable show name + date + duration
      val tailMeta =
        joinByBullet(
          resolvedEpisode.publishedText,
          resolvedEpisode.duration?.takeIf { it > 0 }?.let { makeTimeString(it * 1000L) },
        )
      if (!effectiveShowTitle.isNullOrBlank() || tailMeta.isNotBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (!effectiveShowTitle.isNullOrBlank()) {
            val canOpenShow = !cleanShowRouteId.isNullOrBlank()
            Text(
              text = effectiveShowTitle,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Medium,
              color = CadenceTokens.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier =
                if (canOpenShow) {
                  Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                  ) {
                    onDismiss()
                    echo.music.iad1tya.podcast.PodcastNavigation.openVerifiedCreatorForEpisode(
                      navController = navController,
                      scope = scope,
                      videoId = resolvedEpisode.id,
                      knownChannelId = effectiveShowId.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) },
                      fallbackShowId = cleanShowRouteId,
                    )
                  }
                } else {
                  Modifier
                },
            )
            if (tailMeta.isNotBlank()) {
              Text(
                text = " • $tailMeta",
                fontSize = 12.5.sp,
                color = CadenceTokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
            }
          } else {
            Text(
              text = tailMeta,
              fontSize = 12.5.sp,
              color = CadenceTokens.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      val progFraction = progress?.fraction
      if (progFraction != null && progFraction > 0f) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(3.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.16f)),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth(if (progress.finished) 1f else progFraction.coerceIn(0.04f, 1f))
                .fillMaxHeight()
                .background(CadenceTokens.positive),
          )
        }
      }

      // Video-first action row: White Watch video / Resume pill + neutral Play audio + Save & Download icons
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Button(
          onClick = {
            onDismiss()
            (onPlayOrResume ?: defaultPlayOrResume)(resolvedEpisode, true)
          },
          shape = RoundedCornerShape(999.dp),
          colors =
            ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
          contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        ) {
          Icon(Icons.Rounded.SmartDisplay, contentDescription = null, modifier = Modifier.size(19.dp))
          Spacer(Modifier.width(5.dp))
          Text(
            text =
              if (progress != null && !progress.finished && progress.positionMs > 0L) "Resume video"
              else "Watch video",
            fontWeight = FontWeight.Bold,
          )
        }
        FilledTonalButton(
          onClick = {
            onDismiss()
            (onPlayOrResume ?: defaultPlayOrResume)(resolvedEpisode, false)
          },
          shape = RoundedCornerShape(999.dp),
          colors =
            ButtonDefaults.filledTonalButtonColors(
              containerColor = Color(0xFF2B2B2B),
              contentColor = Color.White,
            ),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        ) {
          Icon(
            Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text("Audio", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = { (onToggleSave ?: defaultToggleSave)(resolvedEpisode) }) {
          Icon(
            imageVector = if (isSaved) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
            contentDescription = if (isSaved) "Saved" else "Save",
            tint = if (isSaved) Color.White else Color.White.copy(alpha = 0.88f),
            modifier = Modifier.size(24.dp),
          )
        }
        IconButton(onClick = { (onToggleDownload ?: defaultToggleDownload)(resolvedEpisode) }) {
          when (dlState) {
            Download.STATE_COMPLETED -> {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Downloaded",
                tint = CadenceTokens.positive,
                modifier = Modifier.size(22.dp),
              )
            }
            Download.STATE_DOWNLOADING, Download.STATE_QUEUED -> {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = CadenceTokens.positive,
                modifier = Modifier.size(19.dp),
              )
            }
            else -> {
              Icon(
                imageVector = Icons.Rounded.ArrowDownward,
                contentDescription = "Download",
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }
      }

      val desc = resolvedEpisode.description?.takeIf { it.isNotBlank() }
      when {
        desc != null -> {
          Spacer(Modifier.height(4.dp))
          Text(
            text = desc,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            color = CadenceTokens.textSecondary,
            maxLines = 12,
            overflow = TextOverflow.Ellipsis,
          )
        }
        isFetchingDetails -> {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          ) {
            listOf(0.92f, 0.84f, 0.58f).forEach { w ->
              Box(
                modifier =
                  Modifier.fillMaxWidth(w)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
              )
            }
          }
        }
      }
    }
  }
}
