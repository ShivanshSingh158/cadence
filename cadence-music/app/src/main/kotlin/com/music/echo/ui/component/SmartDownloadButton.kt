package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.R
import echo.music.iad1tya.playback.CollectionDownloadAggregate
import echo.music.iad1tya.playback.CollectionDownloadStatus
import echo.music.iad1tya.ui.theme.CadenceTokens

/**
 * Smart 4-state Download button reused across playlists, albums, artists, and podcasts:
 * - **IDLE**: `↓` starts app-scoped [DownloadCoordinator] download immediately.
 * - **PREPARING / DOWNLOADING / PAUSED**: determinate circular ring (`%`) → opens compact sheet.
 * - **PARTIAL_OR_FAILED**: amber/green dot ring → opens sheet with `Retry missing`.
 * - **COMPLETED**: crisp solid green `↓` badge → asks confirmation before removing!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartDownloadButton(
  title: String,
  aggregate: CollectionDownloadAggregate,
  onStartDownload: () -> Unit,
  onPauseAll: () -> Unit,
  onResumeAll: () -> Unit,
  onCancelPending: () -> Unit,
  onRetryFailed: () -> Unit,
  onConfirmRemoveAll: () -> Unit,
  modifier: Modifier = Modifier,
  iconSize: Dp = 22.dp,
  touchSize: Dp = 48.dp,
  idleTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
  var showQueueSheet by remember { mutableStateOf(false) }
  var showRemoveDialog by remember { mutableStateOf(false) }
  val green = CadenceTokens.positive

  IconButton(
    onClick = {
      when (aggregate.status) {
        CollectionDownloadStatus.IDLE -> onStartDownload()
        CollectionDownloadStatus.PREPARING,
        CollectionDownloadStatus.DOWNLOADING,
        CollectionDownloadStatus.PAUSED,
        CollectionDownloadStatus.PARTIAL_OR_FAILED -> showQueueSheet = true
        CollectionDownloadStatus.COMPLETED -> showRemoveDialog = true
      }
    },
    modifier = modifier.size(touchSize),
  ) {
    when (aggregate.status) {
      CollectionDownloadStatus.IDLE -> {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(iconSize + 2.dp)
              .clip(CircleShape)
              .border(1.5.dp, idleTint, CircleShape),
        ) {
          Icon(
            imageVector = Icons.Rounded.ArrowDownward,
            contentDescription = "Download",
            tint = idleTint,
            modifier = Modifier.size(iconSize - 8.dp),
          )
        }
      }
      CollectionDownloadStatus.COMPLETED -> {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(iconSize + 2.dp)
              .clip(CircleShape)
              .background(green),
        ) {
          Icon(
            imageVector = Icons.Rounded.ArrowDownward,
            contentDescription = "Downloaded",
            tint = Color.Black,
            modifier = Modifier.size(iconSize - 7.dp),
          )
        }
      }
      CollectionDownloadStatus.PREPARING,
      CollectionDownloadStatus.DOWNLOADING,
      CollectionDownloadStatus.PAUSED,
      CollectionDownloadStatus.PARTIAL_OR_FAILED -> {
        val ringColor =
          when (aggregate.status) {
            CollectionDownloadStatus.PARTIAL_OR_FAILED -> Color(0xFFFFB020)
            CollectionDownloadStatus.PAUSED -> Color.White.copy(alpha = 0.55f)
            else -> green
          }
        val targetFraction =
          if (aggregate.status == CollectionDownloadStatus.PREPARING) 0.22f
          else aggregate.progressFraction.coerceIn(0.05f, 1f)
        val animatedFraction by
          animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            label = "smart_download_ring",
          )
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(iconSize + 4.dp)) {
          Canvas(modifier = Modifier.matchParentSize()) {
            val strokeWidth = 2.2.dp.toPx()
            drawArc(
              color = Color.White.copy(alpha = 0.18f),
              startAngle = 0f,
              sweepAngle = 360f,
              useCenter = false,
              style = Stroke(strokeWidth),
            )
            drawArc(
              color = ringColor,
              startAngle = -90f,
              sweepAngle = (animatedFraction * 360f).coerceIn(18f, 360f),
              useCenter = false,
              style = Stroke(strokeWidth, cap = StrokeCap.Round),
            )
            // Centered Spotify-style stop square inside the ring while active/preparing.
            if (
              aggregate.status == CollectionDownloadStatus.PREPARING ||
                aggregate.status == CollectionDownloadStatus.DOWNLOADING
            ) {
              val sq = size.minDimension * 0.30f
              drawRoundRect(
                color = ringColor,
                topLeft = Offset((size.width - sq) / 2f, (size.height - sq) / 2f),
                size = Size(sq, sq),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
              )
            }
          }
          if (
            aggregate.status == CollectionDownloadStatus.PAUSED ||
              aggregate.status == CollectionDownloadStatus.PARTIAL_OR_FAILED
          ) {
            Icon(
              painter =
                painterResource(
                  if (aggregate.status == CollectionDownloadStatus.PAUSED) R.drawable.pause
                  else R.drawable.refresh,
                ),
              contentDescription = "Download status",
              tint = ringColor,
              modifier = Modifier.size(iconSize - 10.dp),
            )
          }
        }
      }
    }
  }

  if (showQueueSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    CadenceModalSheet(
      onDismissRequest = { showQueueSheet = false },
      sheetState = sheetState,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(bottom = 8.dp)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = title.ifBlank { "Downloads" },
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        val statusLine =
          buildString {
            when (aggregate.status) {
              CollectionDownloadStatus.PREPARING -> {
                if (aggregate.totalCount > 0 && aggregate.matchedCount > 0) {
                  append("Matching ${aggregate.matchedCount} of ${aggregate.totalCount} songs…")
                } else if (aggregate.totalCount > 0) {
                  append("Preparing ${aggregate.totalCount} songs…")
                } else {
                  append("Preparing playlist tracks…")
                }
              }
              CollectionDownloadStatus.PAUSED ->
                append("Paused · ${aggregate.completedCount} of ${aggregate.totalCount} downloaded")
              CollectionDownloadStatus.PARTIAL_OR_FAILED -> {
                append("${aggregate.completedCount} of ${aggregate.totalCount} downloaded")
                if (aggregate.failedCount > 0) {
                  append(" · ${aggregate.failedCount} failed")
                } else if (aggregate.remainingCount > 0) {
                  append(" · ${aggregate.remainingCount} remaining")
                }
              }
              else ->
                append("Downloading · ${aggregate.completedCount} of ${aggregate.totalCount} done")
            }
            if (aggregate.unavailableCount > 0) {
              append(" · ${aggregate.unavailableCount} unavailable")
            }
          }
        Text(
          text = statusLine,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(
          progress = { aggregate.progressFraction },
          color = if (aggregate.status == CollectionDownloadStatus.PARTIAL_OR_FAILED) Color(0xFFFFB020) else green,
          trackColor = Color.White.copy(alpha = 0.12f),
          modifier = Modifier.fillMaxWidth().height(6.dp),
        )
        val hasPendingWork =
          aggregate.isPreparing ||
            aggregate.status == CollectionDownloadStatus.PREPARING ||
            aggregate.status == CollectionDownloadStatus.DOWNLOADING ||
            aggregate.status == CollectionDownloadStatus.PAUSED ||
            aggregate.queuedCount > 0
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          when (aggregate.status) {
            CollectionDownloadStatus.PAUSED -> {
              Button(
                onClick = {
                  onResumeAll()
                  showQueueSheet = false
                },
                colors = ButtonDefaults.buttonColors(containerColor = green, contentColor = Color.Black),
                shape = CircleShape,
                modifier = Modifier.weight(1f),
              ) {
                Text("Resume", fontWeight = FontWeight.SemiBold)
              }
            }
            CollectionDownloadStatus.PARTIAL_OR_FAILED -> {
              val retryLabel =
                when {
                  aggregate.failedCount > 0 && aggregate.remainingCount == 0 ->
                    "Retry ${aggregate.failedCount} failed"
                  aggregate.remainingCount > 0 ->
                    "Download ${aggregate.remainingCount} remaining"
                  else -> "Download missing"
                }
              Button(
                onClick = {
                  onRetryFailed()
                  showQueueSheet = false
                },
                colors = ButtonDefaults.buttonColors(containerColor = green, contentColor = Color.Black),
                shape = CircleShape,
                modifier = Modifier.weight(1f),
              ) {
                Text(retryLabel, fontWeight = FontWeight.SemiBold)
              }
            }
            else -> {
              OutlinedButton(
                onClick = {
                  onPauseAll()
                  showQueueSheet = false
                },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
              ) {
                Text("Pause")
              }
            }
          }
          if (hasPendingWork) {
            OutlinedButton(
              onClick = {
                onCancelPending()
                showQueueSheet = false
              },
              shape = CircleShape,
              modifier = Modifier.weight(1f),
            ) {
              Text("Cancel pending")
            }
          }
        }
        if (aggregate.completedCount > 0) {
          TextButton(
            onClick = {
              showQueueSheet = false
              showRemoveDialog = true
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
          ) {
            Text("Remove ${aggregate.completedCount} downloaded", color = MaterialTheme.colorScheme.error)
          }
        }
        Spacer(Modifier.height(4.dp))
      }
    }
  }

  if (showRemoveDialog) {
    DefaultDialog(
      onDismiss = { showRemoveDialog = false },
      title = {
        Text(
          text = "Remove downloads?",
          fontWeight = FontWeight.SemiBold,
        )
      },
      buttons = {
        TextButton(onClick = { showRemoveDialog = false }) {
          Text("Cancel")
        }
        TextButton(
          onClick = {
            showRemoveDialog = false
            onConfirmRemoveAll()
          },
        ) {
          Text("Remove", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
        }
      },
    ) {
      Text(
        text =
          buildString {
            val removeCount =
              if (aggregate.completedCount > 0) aggregate.completedCount
              else aggregate.totalCount
            append(
              "Remove $removeCount downloaded song${if (removeCount == 1) "" else "s"} from \"$title\"?",
            )
            if (aggregate.unavailableCount > 0) {
              append(" (${aggregate.unavailableCount} unavailable track${if (aggregate.unavailableCount == 1) "" else "s"} skipped.)")
            }
            append(" Songs will still be playable online.")
          },
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
