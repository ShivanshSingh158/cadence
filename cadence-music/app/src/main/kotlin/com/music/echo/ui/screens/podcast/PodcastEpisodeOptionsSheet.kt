@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package echo.music.iad1tya.ui.screens.podcast

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import coil3.compose.AsyncImage
import com.music.innertube.models.SongItem
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.CadenceDragHandle
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.formatCompactDuration
import echo.music.iad1tya.utils.makeTimeString

/**
 * Rounded Cadence bottom sheet replacing the raw floating `DropdownMenu` on podcast cards.
 * Wires all 12 real actions cleanly with live download state, dynamic Share timestamp label,
 * bidirectional Mark played/unplayed, and separate single-episode vs channel dismissal.
 */
@Composable
fun PodcastEpisodeOptionsSheet(
  item: SongItem,
  channelName: String,
  showBrowseId: String?,
  isSaved: Boolean,
  currentPositionMs: Long,
  onDismiss: () -> Unit,
  onWatchVideo: () -> Unit,
  onPlayAudio: () -> Unit,
  onToggleSave: () -> Unit,
  onDownloadClick: (downloadState: Int?) -> Unit,
  onPlayNext: () -> Unit,
  onAddToQueue: () -> Unit,
  onTogglePlayed: (markPlayed: Boolean) -> Unit,
  onShare: () -> Unit,
  onViewDetails: () -> Unit,
  onGoToChannel: ((String) -> Unit)?,
  onNotInterested: () -> Unit,
  onHideChannel: (() -> Unit)?,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val downloadUtil = LocalDownloadUtil.current
  val downloads by downloadUtil.downloads.collectAsStateWithLifecycle()
  val dl = downloads[item.id]
  val dlState = dl?.state
  val dlPercent = dl?.percentDownloaded?.toInt()?.coerceIn(0, 100) ?: 0
  val progressMap by PodcastProgress.entries.collectAsStateWithLifecycle()
  val epProgress = progressMap[item.id]
  val isPlayed = epProgress?.finished == true
  var confirmDeleteDownload by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

  if (confirmDeleteDownload) {
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { confirmDeleteDownload = false },
      containerColor = CadenceTokens.surfaceSheet,
      titleContentColor = CadenceTokens.textPrimary,
      textContentColor = CadenceTokens.textSecondary,
      title = { Text("Remove download?") },
      text = { Text("Remove \"${item.title}\" from offline storage? You can download it again anytime.") },
      confirmButton = {
        androidx.compose.material3.TextButton(
          onClick = {
            confirmDeleteDownload = false
            onDismiss()
            onDownloadClick(dlState)
          },
        ) {
          Text("Remove", color = CadenceTokens.negative, fontWeight = FontWeight.SemiBold)
        }
      },
      dismissButton = {
        androidx.compose.material3.TextButton(onClick = { confirmDeleteDownload = false }) {
          Text("Cancel", color = CadenceTokens.textPrimary)
        }
      },
    )
  }
  val durationText =
    ((item.duration ?: 0) * 1000L).takeIf { it > 0L }?.let { formatCompactDuration(it) }.orEmpty()
  val metaLine =
    listOfNotNull(channelName.takeIf { it.isNotBlank() }, durationText.takeIf { it.isNotBlank() })
      .joinToString(" • ")

  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = CadenceTokens.radiusXl, topEnd = CadenceTokens.radiusXl),
    containerColor = CadenceTokens.surfaceSheet,
    contentColor = CadenceTokens.textPrimary,
    dragHandle = { CadenceDragHandle() },
    contentWindowInsets = { WindowInsets.navigationBars.union(WindowInsets.ime) },
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(bottom = 16.dp),
    ) {
      // Compact pinned header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      ) {
        AsyncImage(
          model = item.thumbnail,
          contentDescription = item.title,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.width(72.dp)
              .aspectRatio(16f / 9f)
              .clip(RoundedCornerShape(CadenceTokens.radiusMd))
              .background(CadenceTokens.surfaceCard),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = item.title,
            fontSize = 15.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = CadenceTokens.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          if (metaLine.isNotBlank()) {
            Text(
              text = metaLine,
              fontSize = 12.5.sp,
              color = CadenceTokens.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Spacer(Modifier.height(6.dp))
      HorizontalDivider(color = CadenceTokens.borderSubtle, thickness = 0.6.dp)
      Spacer(Modifier.height(4.dp))

      OptionRow(
        iconRes = R.drawable.ic_smart_display,
        label = "Watch video",
        onClick = { onDismiss(); onWatchVideo() },
      )
      OptionRow(
        iconRes = R.drawable.play,
        label = "Play audio",
        onClick = { onDismiss(); onPlayAudio() },
      )
      OptionRow(
        iconRes = if (isSaved) R.drawable.check else R.drawable.add,
        label = if (isSaved) "Saved" else "Save episode",
        tint = if (isSaved) CadenceTokens.positive else CadenceTokens.textPrimary,
        onClick = { onDismiss(); onToggleSave() },
      )
      val (dlIcon, dlLabel, dlTint) =
        when (dlState) {
          Download.STATE_COMPLETED -> Triple(R.drawable.offline, "Downloaded · Tap to remove", CadenceTokens.positive)
          Download.STATE_DOWNLOADING, Download.STATE_QUEUED ->
            Triple(R.drawable.download, "Downloading $dlPercent% · Tap to cancel", CadenceTokens.accent)
          Download.STATE_FAILED, Download.STATE_STOPPED ->
            Triple(R.drawable.download, "Download failed · Tap to retry", CadenceTokens.negative)
          else -> Triple(R.drawable.download, "Download", CadenceTokens.textPrimary)
        }
      OptionRow(
        iconRes = dlIcon,
        label = dlLabel,
        tint = dlTint,
        onClick = {
          if (dlState == Download.STATE_COMPLETED) {
            confirmDeleteDownload = true
          } else {
            onDismiss()
            onDownloadClick(dlState)
          }
        },
      )
      OptionRow(
        iconRes = R.drawable.playlist_play,
        label = "Play next",
        onClick = { onDismiss(); onPlayNext() },
      )
      OptionRow(
        iconRes = R.drawable.queue_music,
        label = "Add to queue",
        onClick = { onDismiss(); onAddToQueue() },
      )
      OptionRow(
        iconRes = R.drawable.check,
        label = if (isPlayed) "Mark as unplayed" else "Mark as played",
        onClick = { onDismiss(); onTogglePlayed(!isPlayed) },
      )
      val shareLabel =
        if (currentPositionMs >= 5_000L) "Share at ${makeTimeString(currentPositionMs)}"
        else "Share episode"
      OptionRow(
        iconRes = R.drawable.share,
        label = shareLabel,
        onClick = { onDismiss(); onShare() },
      )
      OptionRow(
        iconRes = R.drawable.info,
        label = "View episode details",
        onClick = { onDismiss(); onViewDetails() },
      )
      val goTarget = showBrowseId?.takeIf { it.isNotBlank() } ?: channelName.takeIf { it.isNotBlank() }
      if (goTarget != null && onGoToChannel != null) {
        OptionRow(
          iconRes = R.drawable.radio,
          label = if (goTarget.startsWith("UC")) "Go to channel" else "Go to show",
          onClick = { onDismiss(); onGoToChannel(goTarget) },
        )
      }

      HorizontalDivider(
        color = CadenceTokens.borderSubtle,
        thickness = 0.6.dp,
        modifier = Modifier.padding(vertical = 4.dp),
      )

      OptionRow(
        iconRes = R.drawable.close,
        label = "Not interested",
        onClick = { onDismiss(); onNotInterested() },
      )
      if (onHideChannel != null) {
        OptionRow(
          iconRes = R.drawable.visibility_off,
          label = "Hide channel",
          tint = CadenceTokens.negative,
          onClick = { onDismiss(); onHideChannel() },
        )
      }
    }
  }
}

@Composable
private fun OptionRow(
  @DrawableRes iconRes: Int,
  label: String,
  tint: Color = CadenceTokens.textPrimary,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 48.dp)
        .clickable(onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 12.dp),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(22.dp),
    )
    Spacer(Modifier.width(16.dp))
    Text(
      text = label,
      color = tint,
      fontSize = 15.sp,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
  }
}
