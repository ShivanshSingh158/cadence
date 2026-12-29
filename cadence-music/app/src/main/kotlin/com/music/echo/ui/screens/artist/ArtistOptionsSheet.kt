package echo.music.iad1tya.ui.screens.artist

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.rememberCoroutineScope
import echo.music.iad1tya.ui.component.LocalSnackbarHostState
import echo.music.iad1tya.ui.component.showCadenceFeedback
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import com.music.innertube.models.ArtistItem
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.CadenceTokens
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistOptionsBottomSheet(
  artistId: String,
  artistName: String,
  artistThumbnail: String?,
  shareLink: String?,
  isFollowing: Boolean,
  isBlocked: Boolean,
  hasRadio: Boolean,
  monthlyListenersText: String?,
  description: String?,
  relatedArtists: List<ArtistItem>,
  onDismiss: () -> Unit,
  onToggleFollow: () -> Unit,
  onToggleBlock: () -> Unit,
  onStartJam: () -> Unit,
  onGoToRadio: () -> Unit,
  onOpenRelatedArtist: (ArtistItem) -> Unit,
  downloadState: Int = androidx.media3.exoplayer.offline.Download.STATE_STOPPED,
  onToggleDownload: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val snackbarHostState = LocalSnackbarHostState.current
  val localShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  val coroutineScope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showSongDna by remember { mutableStateOf(false) }
  var showReportDialog by remember { mutableStateOf(false) }
  var showCadenceCode by remember { mutableStateOf(false) }

  val effectiveShareUrl = shareLink?.takeIf { it.isNotBlank() }
    ?: "https://music.youtube.com/channel/$artistId"

  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
    ) {
      // Artist header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
      ) {
        if (!artistThumbnail.isNullOrBlank()) {
          AsyncImage(
            model = artistThumbnail,
            contentDescription = artistName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(44.dp).clip(CircleShape),
          )
        } else {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
          ) {
            Text(
              text = artistName.take(1).uppercase(),
              color = MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.Bold,
              fontSize = 18.sp,
            )
          }
        }
        Spacer(Modifier.width(14.dp))
        Text(
          text = artistName,
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 16.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.75.dp)
      Spacer(Modifier.height(4.dp))

      // 1. Share
      ArtistSheetOptionRow(
        label = "Share",
        drawableRes = R.drawable.share,
        onClick = {
          onDismiss()
          if (localShareSheet != null) {
            localShareSheet(
              echo.music.iad1tya.ui.component.CadenceShareTarget.Artist(
                id = artistId,
                title = artistName,
                thumbnailUrl = artistThumbnail,
                fallbackUrl = effectiveShareUrl,
              ),
            )
          } else {
            shareArtistLink(context, artistName, effectiveShareUrl)
          }
        },
      )

      // 2. Follow / Following
      ArtistSheetOptionRow(
        label = if (isFollowing) "Following" else "Follow",
        imageVector = if (isFollowing) Icons.Filled.Check else Icons.Outlined.PersonAdd,
        iconTint = if (isFollowing) CadenceTokens.accent else MaterialTheme.colorScheme.onSurface,
        onClick = {
          onToggleFollow()
          showCadenceFeedback(
            message = if (isFollowing) "Unfollowed $artistName" else "Following $artistName",
            snackbarHostState = snackbarHostState,
            scope = coroutineScope,
            context = context,
          )
          onDismiss()
        },
      )

      // 2b. Download (when caller provides songs to download)
      if (onToggleDownload != null) {
        val isDownloaded =
          downloadState == androidx.media3.exoplayer.offline.Download.STATE_COMPLETED
        val isDownloading =
          downloadState == androidx.media3.exoplayer.offline.Download.STATE_DOWNLOADING ||
            downloadState == androidx.media3.exoplayer.offline.Download.STATE_QUEUED
        ArtistSheetOptionRow(
          label =
            when {
              isDownloaded -> "Downloaded"
              isDownloading -> "Downloading…"
              else -> "Download"
            },
          drawableRes = if (isDownloaded) R.drawable.offline else R.drawable.download,
          iconTint =
            if (isDownloaded || isDownloading) CadenceTokens.accent
            else MaterialTheme.colorScheme.onSurface,
          onClick = {
            onToggleDownload()
            onDismiss()
          },
        )
      }

      // 3. Don't play this artist
      ArtistSheetOptionRow(
        label = if (isBlocked) "Allow this artist" else "Don't play this artist",
        imageVector = Icons.Outlined.DoNotDisturbOn,
        iconTint = if (isBlocked) CadenceTokens.accent else MaterialTheme.colorScheme.onSurface,
        onClick = {
          onToggleBlock()
          showCadenceFeedback(
            message = if (isBlocked) "$artistName allowed again" else "Won't play $artistName",
            snackbarHostState = snackbarHostState,
            scope = coroutineScope,
            context = context,
          )
          onDismiss()
        },
      )

      // 4. Start a Jam
      ArtistSheetOptionRow(
        label = "Start a Jam",
        drawableRes = R.drawable.group_add,
        onClick = {
          onDismiss()
          onStartJam()
        },
      )

      // 5. Go to artist radio
      ArtistSheetOptionRow(
        label = "Go to artist radio",
        drawableRes = R.drawable.radio,
        enabled = hasRadio,
        onClick = {
          onDismiss()
          onGoToRadio()
        },
      )

      // 6. Explore SongDNA (Beta)
      ArtistSheetOptionRow(
        label = "Explore SongDNA",
        imageVector = Icons.Outlined.Hub,
        badge = "Beta",
        onClick = { showSongDna = true },
      )

      // 7. Report
      ArtistSheetOptionRow(
        label = "Report",
        imageVector = Icons.Outlined.ReportProblem,
        onClick = { showReportDialog = true },
      )

      // 8. Show Cadence Code
      ArtistSheetOptionRow(
        label = "Show Cadence Code",
        drawableRes = R.drawable.graphic_eq,
        onClick = { showCadenceCode = true },
      )
    }
  }

  if (showSongDna) {
    ArtistSongDnaDialog(
      artistName = artistName,
      artistThumbnail = artistThumbnail,
      monthlyListenersText = monthlyListenersText,
      description = description,
      relatedArtists = relatedArtists,
      onDismiss = { showSongDna = false },
      onOpenArtist = { item ->
        showSongDna = false
        onDismiss()
        onOpenRelatedArtist(item)
      },
    )
  }

  if (showReportDialog) {
    echo.music.iad1tya.ui.component.DefaultDialog(
      onDismiss = { showReportDialog = false },
      title = {
        Text(
          text = "Report $artistName?",
          color = MaterialTheme.colorScheme.onSurface,
          fontWeight = FontWeight.SemiBold,
        )
      },
      buttons = {
        TextButton(onClick = { showReportDialog = false }) {
          Text("Cancel")
        }
        TextButton(
          onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Artist Link", effectiveShareUrl))
            showCadenceFeedback(
              message = "Report submitted & link copied",
              snackbarHostState = snackbarHostState,
              scope = coroutineScope,
              context = context,
            )
            showReportDialog = false
            onDismiss()
          },
        ) {
          Text("Report", color = MaterialTheme.colorScheme.primary)
        }
      },
    ) {
      Text(
        text = "We'll copy the artist link so you can share details about incorrect metadata, impersonation, or abusive content.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 14.sp,
      )
    }
  }

  if (showCadenceCode) {
    ArtistCadenceCodeDialog(
      artistId = artistId,
      artistName = artistName,
      artistThumbnail = artistThumbnail,
      shareUrl = effectiveShareUrl,
      onDismiss = { showCadenceCode = false },
      onShare = {
        if (localShareSheet != null) {
          localShareSheet(
            echo.music.iad1tya.ui.component.CadenceShareTarget.Artist(
              id = artistId,
              title = artistName,
              thumbnailUrl = artistThumbnail,
              fallbackUrl = effectiveShareUrl,
            ),
          )
        } else {
          shareArtistLink(context, artistName, effectiveShareUrl)
        }
      },
      onCopy = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Artist Link", effectiveShareUrl))
        showCadenceFeedback(
          message = context.getString(R.string.link_copied),
          snackbarHostState = snackbarHostState,
          scope = coroutineScope,
          context = context,
        )
      },
    )
  }
}

@Composable
private fun ArtistSheetOptionRow(
  label: String,
  drawableRes: Int? = null,
  imageVector: ImageVector? = null,
  iconTint: Color = MaterialTheme.colorScheme.onSurface,
  badge: String? = null,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 14.dp),
  ) {
    val effectiveAlpha = if (enabled) 1f else 0.38f
    if (imageVector != null) {
      Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = iconTint.copy(alpha = iconTint.alpha * effectiveAlpha),
        modifier = Modifier.size(24.dp),
      )
    } else if (drawableRes != null) {
      Icon(
        painter = painterResource(drawableRes),
        contentDescription = null,
        tint = iconTint.copy(alpha = iconTint.alpha * effectiveAlpha),
        modifier = Modifier.size(24.dp),
      )
    }
    Spacer(Modifier.width(16.dp))
    Text(
      text = label,
      color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
      fontSize = 16.sp,
      fontWeight = FontWeight.Normal,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (!badge.isNullOrBlank()) {
      Spacer(Modifier.width(10.dp))
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(6.dp),
      ) {
        Text(
          text = badge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
      }
    }
  }
}

@Composable
private fun ArtistSongDnaDialog(
  artistName: String,
  artistThumbnail: String?,
  monthlyListenersText: String?,
  description: String?,
  relatedArtists: List<ArtistItem>,
  onDismiss: () -> Unit,
  onOpenArtist: (ArtistItem) -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = echo.music.iad1tya.ui.component.CadenceSheetDefaults.DialogShape,
      color = CadenceTokens.surfaceSheet,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (!artistThumbnail.isNullOrBlank()) {
            AsyncImage(
              model = artistThumbnail,
              contentDescription = artistName,
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(40.dp).clip(CircleShape),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "SongDNA",
                color = CadenceTokens.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
              )
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(5.dp),
              ) {
                Text(
                  text = "Beta",
                  color = CadenceTokens.textSecondary,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                )
              }
            }
            Text(
              text = monthlyListenersText?.let { "$artistName • $it" } ?: artistName,
              color = CadenceTokens.textSecondary,
              fontSize = 13.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (!description.isNullOrBlank()) {
          Text(
            text = description,
            color = CadenceTokens.textPrimary.copy(alpha = 0.85f),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (relatedArtists.isNotEmpty()) {
          Text(
            text = "Connected artists",
            color = CadenceTokens.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(relatedArtists.take(8), key = { it.id }) { related ->
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                  Modifier.width(68.dp).clickable { onOpenArtist(related) },
              ) {
                AsyncImage(
                  model = related.thumbnail,
                  contentDescription = related.title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.size(56.dp).clip(CircleShape),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                  text = related.title,
                  color = CadenceTokens.textPrimary,
                  fontSize = 12.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        } else {
          Text(
            text = "No connected artist graph available yet for $artistName.",
            color = CadenceTokens.textSecondary,
            fontSize = 13.sp,
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) {
            Text("Close", color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }
}

@Composable
private fun ArtistCadenceCodeDialog(
  artistId: String,
  artistName: String,
  artistThumbnail: String?,
  shareUrl: String,
  onDismiss: () -> Unit,
  onShare: () -> Unit,
  onCopy: () -> Unit,
) {
  var showQrMode by remember { mutableStateOf(true) }
  val bars = remember(artistId) {
    val seed = artistId.hashCode()
    List(26) { index ->
      val mixed = abs((seed * 31 + index * 97 + (index * index * 13)))
      0.24f + ((mixed % 76) / 100f)
    }
  }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = echo.music.iad1tya.ui.component.CadenceSheetDefaults.DialogShape,
      color = CadenceTokens.surfaceSheet,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(22.dp),
      ) {
        // Clean mode toggle defaulting to real offline scannable QR Code
        Surface(
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.08f),
          modifier = Modifier.padding(bottom = 14.dp),
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(3.dp),
          ) {
            listOf(true to "QR Code", false to "Wave Card").forEach { (isQr, label) ->
              val selected = showQrMode == isQr
              Surface(
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                modifier = Modifier.clip(CircleShape).clickable { showQrMode = isQr },
              ) {
                Text(
                  text = label,
                  color =
                    if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
              }
            }
          }
        }

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(
                Brush.verticalGradient(
                  listOf(Color(0xFF2B2B2B), Color(0xFF111111)),
                ),
              )
              .padding(vertical = 22.dp, horizontal = 18.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (showQrMode) {
              echo.music.iad1tya.ui.component.CadenceQrCodeCard(
                content = shareUrl,
                size = 172.dp,
              )
              Spacer(Modifier.height(14.dp))
              Text(
                text = artistName,
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = "Scan to open in Cadence Music",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            } else {
              if (!artistThumbnail.isNullOrBlank()) {
                AsyncImage(
                  model = artistThumbnail,
                  contentDescription = artistName,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.size(112.dp).clip(RoundedCornerShape(16.dp)),
                )
                Spacer(Modifier.height(14.dp))
              }
              Text(
                text = artistName,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(14.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(
                  painter = painterResource(R.drawable.ic_widget_soundwave_logo),
                  contentDescription = null,
                  tint = Color.Unspecified,
                  modifier = Modifier.size(30.dp),
                )
                Canvas(modifier = Modifier.weight(1f).height(34.dp)) {
                  val barCount = bars.size
                  val slotWidth = size.width / barCount
                  val barWidth = slotWidth * 0.56f
                  bars.forEachIndexed { idx, h ->
                    val barHeight = (size.height * h).coerceAtLeast(6f)
                    drawRoundRect(
                      color = Color.White,
                      topLeft =
                        Offset(
                          idx * slotWidth + (slotWidth - barWidth) / 2f,
                          (size.height - barHeight) / 2f,
                        ),
                      size = Size(barWidth, barHeight),
                      cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                  }
                }
              }
            }
            Spacer(Modifier.height(10.dp))
            Text(
              text = shareUrl.removePrefix("https://"),
              color = Color.White.copy(alpha = 0.52f),
              fontSize = 11.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Spacer(Modifier.height(16.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = CircleShape,
            modifier = Modifier.weight(1f).height(48.dp).clip(CircleShape).clickable(onClick = onCopy),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text("Copy link", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
          }
          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = CircleShape,
            modifier = Modifier.weight(1f).height(48.dp).clip(CircleShape).clickable(onClick = onShare),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                "Share",
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
              )
            }
          }
        }
      }
    }
  }
}

private fun shareArtistLink(context: Context, artistName: String, url: String) {
  val sendIntent =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, artistName)
      putExtra(Intent.EXTRA_TEXT, "$artistName on Cadence Music\n$url")
    }
  context.startActivity(Intent.createChooser(sendIntent, "Share $artistName"))
}
