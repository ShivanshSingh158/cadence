package echo.music.iad1tya.ui.component

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.data.sources.dictionary.DictionaryClient
import echo.music.iad1tya.data.sources.dictionary.DictionaryEntry
import echo.music.iad1tya.data.sources.dictionary.DictionaryResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Compact bottom sheet for looking up English word definitions, IPA phonetics, and optional
 * pronunciation audio from a single selected lyric line.
 *
 * Pronunciation playback uses a standalone disposable [MediaPlayer] completely isolated from
 * ExoPlayer so music playback is never interrupted or crashed.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordMeaningSheet(
  lyricLine: String,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val words = remember(lyricLine) { DictionaryClient.extractWordsFromLine(lyricLine) }
  var selectedWord by
    remember(lyricLine) {
      mutableStateOf(words.firstOrNull { it.length >= 4 } ?: words.firstOrNull())
    }
  var result by remember(selectedWord) { mutableStateOf<DictionaryResult?>(null) }
  var isLoading by remember(selectedWord) { mutableStateOf(false) }

  // Isolated disposable MediaPlayer strictly for optional dictionary pronunciation clips
  var audioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
  var isAudioPrepared by remember { mutableStateOf(false) }
  var isAudioLoading by remember { mutableStateOf(false) }

  fun releaseAudioPlayer() {
    val playerToRelease = audioPlayer
    val wasPrepared = isAudioPrepared
    audioPlayer = null
    isAudioPrepared = false
    isAudioLoading = false
    if (playerToRelease != null) {
      runCatching {
        playerToRelease.setOnPreparedListener(null)
        playerToRelease.setOnCompletionListener(null)
        playerToRelease.setOnErrorListener(null)
      }
      CoroutineScope(Dispatchers.IO).launch {
        if (wasPrepared) {
          runCatching { playerToRelease.stop() }
        }
        runCatching { playerToRelease.release() }
      }
    }
  }

  DisposableEffect(Unit) {
    onDispose { releaseAudioPlayer() }
  }

  LaunchedEffect(selectedWord) {
    releaseAudioPlayer()
    val target = selectedWord ?: return@LaunchedEffect
    isLoading = true
    result = DictionaryClient.lookupEnglish(target)
    isLoading = false
  }

  fun playPronunciation(url: String) {
    releaseAudioPlayer()
    isAudioLoading = true
    var created: MediaPlayer? = null
    runCatching {
      val mp = MediaPlayer()
      created = mp
      audioPlayer = mp
      mp.setAudioAttributes(
        AudioAttributes.Builder()
          .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .build(),
      )
      mp.setDataSource(url)
      mp.setOnPreparedListener { player ->
        if (audioPlayer === player) {
          isAudioPrepared = true
          isAudioLoading = false
          runCatching { player.start() }
        } else {
          CoroutineScope(Dispatchers.IO).launch {
            runCatching { player.release() }
          }
        }
      }
      mp.setOnCompletionListener { player ->
        if (audioPlayer === player) {
          releaseAudioPlayer()
        }
      }
      mp.setOnErrorListener { player, _, _ ->
        if (audioPlayer === player) {
          releaseAudioPlayer()
        } else {
          CoroutineScope(Dispatchers.IO).launch {
            runCatching { player.release() }
          }
        }
        true
      }
      mp.prepareAsync()
    }.onFailure {
      if (audioPlayer === created) {
        releaseAudioPlayer()
      } else {
        created?.let { orphan ->
          CoroutineScope(Dispatchers.IO).launch { runCatching { orphan.release() } }
        }
        isAudioLoading = false
      }
    }
  }

  CadenceModalSheet(
    onDismissRequest = {
      releaseAudioPlayer()
      onDismiss()
    },
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Word Meaning",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Tap any word from this line",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = {
            releaseAudioPlayer()
            onDismiss()
          },
          modifier =
            Modifier.size(34.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.08f)),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      if (words.isEmpty()) {
        Text(
          text = "No lookup-eligible English words in this line.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 18.dp),
        )
        return@Column
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        words.forEach { word ->
          val active = word == selectedWord
          Surface(
            shape = CircleShape,
            color =
              if (active) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.surfaceContainerHighest,
            border =
              if (active) null
              else BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.clip(CircleShape).clickable { selectedWord = word },
          ) {
            Text(
              text = word,
              color =
                if (active) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface,
              fontSize = 13.sp,
              fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(16.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.75.dp)
      Spacer(Modifier.height(14.dp))

      when {
        isLoading -> {
          val shimmer = rememberCadenceShimmerBrush()
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
              modifier =
                Modifier.fillMaxWidth(0.38f)
                  .height(22.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(shimmer),
            )
            Box(
              modifier =
                Modifier.fillMaxWidth(0.9f)
                  .height(16.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(shimmer),
            )
            Box(
              modifier =
                Modifier.fillMaxWidth(0.68f)
                  .height(16.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(shimmer),
            )
          }
        }
        result is DictionaryResult.Found -> {
          val entry = (result as DictionaryResult.Found).entry
          DictionaryEntryContent(
            entry = entry,
            isAudioLoading = isAudioLoading,
            onPlayAudio = ::playPronunciation,
          )
        }
        result is DictionaryResult.NotFound -> {
          Text(
            text = "No English definition found for \"${selectedWord.orEmpty()}\".",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
          )
        }
        result is DictionaryResult.Unavailable -> {
          Text(
            text = "Dictionary unavailable offline. Playback is unaffected.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun DictionaryEntryContent(
  entry: DictionaryEntry,
  isAudioLoading: Boolean,
  onPlayAudio: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = entry.word,
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (!entry.phonetic.isNullOrBlank()) {
          Text(
            text = entry.phonetic,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
      if (!entry.audioUrl.isNullOrBlank()) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
          modifier =
            Modifier.size(40.dp)
              .clip(CircleShape)
              .clickable(enabled = !isAudioLoading) { onPlayAudio(entry.audioUrl) },
        ) {
          Box(contentAlignment = Alignment.Center) {
            if (isAudioLoading) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
              )
            } else {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = "Play pronunciation",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }

    entry.meanings.forEach { meaning ->
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
          Text(
            text = meaning.partOfSpeech,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        meaning.definitions.forEachIndexed { idx, def ->
          Row(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "${idx + 1}.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.width(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = def.definition,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (!def.example.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                  text = "\"${def.example}\"",
                  style =
                    MaterialTheme.typography.bodySmall.copy(
                      fontStyle = FontStyle.Italic,
                      lineHeight = 18.sp,
                    ),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}
