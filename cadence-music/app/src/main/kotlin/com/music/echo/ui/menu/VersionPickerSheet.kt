package com.music.echo.ui.menu

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.R
import echo.music.iad1tya.data.sources.TrackSourceOverride
import echo.music.iad1tya.data.sources.TrackSourceOverrideMode
import echo.music.iad1tya.data.sources.TrackSourceOverrideStore
import echo.music.iad1tya.data.sources.extra.ExtraAudioSources
import echo.music.iad1tya.data.sources.extra.SaavnCandidate
import echo.music.iad1tya.models.MediaMetadata
import kotlin.math.abs
import kotlin.math.roundToInt

private val SaavnGreen = Color(0xFF1ED760)
private val YouTubeRed = Color(0xFFFF0033)

private fun formatDurationSec(sec: Int?): String {
  if (sec == null || sec <= 0) return "--:--"
  val m = sec / 60
  val s = sec % 60
  return "%d:%02d".format(m, s)
}

private fun formatDelta(diffMs: Long?): String? {
  if (diffMs == null) return null
  val sec = (abs(diffMs) / 1000.0).roundToInt()
  return if (sec <= 1) "exact match" else "±${sec}s"
}

/**
 * Per-song audio source & version picker sheet.
 * Fixes wrong JioSaavn cuts (like Alfaaz 2:53 vs 3:04) permanently for ONE song without disabling
 * JioSaavn AAC 320 kbps globally.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionPickerSheet(
  mediaMetadata: MediaMetadata,
  referenceDurationMs: Long,
  onSelectOverride: (TrackSourceOverride) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var isLoading by remember { mutableStateOf(true) }
  var loadError by remember { mutableStateOf<String?>(null) }
  var retryKey by remember(mediaMetadata.id) { androidx.compose.runtime.mutableIntStateOf(0) }
  var candidates by remember { mutableStateOf<List<SaavnCandidate>>(emptyList()) }
  var currentOverride by remember(mediaMetadata.id) {
    mutableStateOf(TrackSourceOverrideStore.get(mediaMetadata.id))
  }

  val artistText =
    remember(mediaMetadata.artists) {
      mediaMetadata.artists.joinToString(", ") { it.name }.replace(" - Topic", "")
    }
  val ytDurationSec = remember(referenceDurationMs) {
    if (referenceDurationMs > 0) (referenceDurationMs / 1000L).toInt() else null
  }

  LaunchedEffect(mediaMetadata.id, retryKey) {
    isLoading = true
    loadError = null
    try {
      candidates =
        ExtraAudioSources.listSaavnCandidates(
          title = mediaMetadata.title,
          artist = artistText,
          durationMs = referenceDurationMs.takeIf { it > 0 },
        )
    } catch (ce: kotlinx.coroutines.CancellationException) {
      throw ce
    } catch (e: Exception) {
      candidates = emptyList()
      loadError = echo.music.iad1tya.utils.AppError.from(e).userMessage
    } finally {
      isLoading = false
    }
  }

  val sheetSurface = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet
  val cardSurface = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceCard
  val isForceYt = currentOverride?.mode == TrackSourceOverrideMode.FORCE_YOUTUBE
  val pinnedSaavnId =
    currentOverride
      ?.takeIf { it.mode == TrackSourceOverrideMode.PIN_JIOSAAVN }
      ?.pinnedProviderId

  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetSurface,
    contentColor = Color.White,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Audio source & version",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
          )
          Text(
            text = "${mediaMetadata.title} · ${artistText.ifBlank { "Unknown artist" }}",
            fontSize = 12.5.sp,
            color = Color(0xFFA7A7B3),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (currentOverride != null) {
          TextButton(
            onClick = {
              val reset =
                TrackSourceOverride(
                  mediaId = mediaMetadata.id,
                  mode = TrackSourceOverrideMode.AUTO,
                )
              currentOverride = null
              onSelectOverride(reset)
              onDismiss()
            },
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = null,
              tint = SaavnGreen,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text("Auto", color = SaavnGreen, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
          }
        }
      }

      // 1-tap fix: Force original YouTube Music version for this song forever
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isForceYt) Color(0xFF2B1117) else cardSurface,
        border = BorderStroke(1.dp, if (isForceYt) YouTubeRed else Color.White.copy(alpha = 0.08f)),
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable {
              val ov =
                TrackSourceOverride(
                  mediaId = mediaMetadata.id,
                  mode = TrackSourceOverrideMode.FORCE_YOUTUBE,
                  pinnedLabel = "YouTube Music",
                )
              currentOverride = ov
              onSelectOverride(ov)
              onDismiss()
            },
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(YouTubeRed.copy(alpha = 0.16f)),
          ) {
            Icon(
              painter = painterResource(R.drawable.ic_youtube_music_mono),
              contentDescription = null,
              tint = YouTubeRed,
              modifier = Modifier.size(22.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Use YouTube for this song",
              fontSize = 14.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
            )
            Text(
              text =
                "Main version (${formatDurationSec(ytDurationSec)}) · Keeps JioSaavn on for other songs",
              fontSize = 11.5.sp,
              color = Color(0xFFA7A7B3),
              maxLines = 2,
            )
          }
          if (isForceYt) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = "Active",
              tint = YouTubeRed,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

      Text(
        text = "JioSaavn versions (AAC)",
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFFA7A7B3),
        modifier = Modifier.padding(top = 4.dp),
      )

      when {
        isLoading -> {
          Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(
              color = SaavnGreen,
              strokeWidth = 2.5.dp,
              modifier = Modifier.size(28.dp),
            )
          }
        }
        loadError != null -> {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = cardSurface,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = loadError.orEmpty(),
                fontSize = 12.5.sp,
                color = Color(0xFFA7A7B3),
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = { retryKey++ }) {
                Text("Retry", color = SaavnGreen, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
        candidates.isEmpty() -> {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = cardSurface,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color(0xFF7B7B88),
              )
              Text(
                text = "No matching JioSaavn versions found. Playback uses YouTube automatically.",
                fontSize = 12.5.sp,
                color = Color(0xFFA7A7B3),
              )
            }
          }
        }
        else -> {
          LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(candidates, key = { it.id }) { candidate ->
              val isPinned = pinnedSaavnId == candidate.id
              val delta = formatDelta(candidate.durationDiffMs)
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isPinned) Color(0xFF122619) else cardSurface,
                border =
                  BorderStroke(
                    1.dp,
                    if (isPinned) SaavnGreen else Color.White.copy(alpha = 0.06f),
                  ),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                      val ov =
                        TrackSourceOverride(
                          mediaId = mediaMetadata.id,
                          mode = TrackSourceOverrideMode.PIN_JIOSAAVN,
                          pinnedProviderId = candidate.id,
                          pinnedLabel =
                            "${candidate.title} (${formatDurationSec(candidate.durationSec)})",
                        )
                      currentOverride = ov
                      onSelectOverride(ov)
                      onDismiss()
                    },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = candidate.title,
                      fontSize = 14.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text =
                        buildString {
                          append(candidate.artist.ifBlank { "Unknown" })
                          if (candidate.album.isNotBlank()) {
                            append(" · ")
                            append(candidate.album)
                          }
                        },
                      fontSize = 11.5.sp,
                      color = Color(0xFFA7A7B3),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Column(horizontalAlignment = Alignment.End) {
                    Text(
                      text = formatDurationSec(candidate.durationSec),
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (isPinned) SaavnGreen else Color.White,
                    )
                    Text(
                      text =
                        listOfNotNull(
                          if (candidate.has320) "320k" else "160k",
                          delta,
                        ).joinToString(" · "),
                      fontSize = 10.5.sp,
                      color = if (delta == "exact match") SaavnGreen else Color(0xFF9E9EAB),
                    )
                  }
                  if (isPinned) {
                    Icon(
                      imageVector = Icons.Rounded.CheckCircle,
                      contentDescription = "Pinned",
                      tint = SaavnGreen,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      Spacer(Modifier.height(2.dp))
      Button(
        onClick = onDismiss,
        shape = CircleShape,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = Color.White.copy(alpha = 0.10f),
            contentColor = Color.White,
          ),
        modifier = Modifier.fillMaxWidth().height(46.dp),
      ) {
        Text("Close", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}
