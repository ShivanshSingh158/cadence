package echo.music.iad1tya.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.viewmodels.CreateAiPlaylistViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateFromTasteDialog(
  onDismiss: () -> Unit,
  onPlaylistCreated: (String) -> Unit,
  viewModel: CreateAiPlaylistViewModel = hiltViewModel(),
) {
  val numSongs by viewModel.numSongs.collectAsStateWithLifecycle()
  val generationLog by viewModel.generationLog.collectAsStateWithLifecycle()
  val errorLog by viewModel.errorLog.collectAsStateWithLifecycle()
  val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()

  LaunchedEffect(Unit) {
    viewModel.resetState()
    viewModel.onNumSongsChanged(20f)
  }

  val handleDismiss = {
    viewModel.resetState()
    onDismiss()
  }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  CadenceModalSheet(
    onDismissRequest = { if (!isGenerating) handleDismiss() },
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = "Create from Taste",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = CadenceTokens.textPrimary,
      )

      when {
        isGenerating -> {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            CircularProgressIndicator(color = CadenceTokens.accent)
            Text(
              text = generationLog.ifBlank { "Analyzing your listening history…" },
              style = MaterialTheme.typography.bodyMedium,
              color = CadenceTokens.textSecondary,
              textAlign = TextAlign.Center,
            )
          }
        }
        errorLog != null -> {
          Text(
            text = errorLog.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextButton(onClick = handleDismiss) {
              Text(stringResource(android.R.string.cancel))
            }
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = { viewModel.generateFromTaste(onPlaylistCreated) },
              shape = CircleShape,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = CadenceTokens.accent,
                  contentColor = CadenceTokens.onAccent,
                ),
            ) {
              Text(stringResource(R.string.try_again), fontWeight = FontWeight.SemiBold)
            }
          }
        }
        else -> {
          Text(
            text = "Build a personalized mix directly from your recent play history and likes.",
            style = MaterialTheme.typography.bodyMedium,
            color = CadenceTokens.textSecondary,
          )

          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Mix length: ${numSongs.toInt()} songs",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
              color = CadenceTokens.textPrimary,
            )
            Slider(
              value = numSongs.coerceIn(10f, 30f),
              onValueChange = viewModel::onNumSongsChanged,
              valueRange = 10f..30f,
              steps = 19,
            )
          }

          Spacer(Modifier.height(2.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextButton(onClick = handleDismiss) {
              Text(stringResource(android.R.string.cancel))
            }
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = { viewModel.generateFromTaste(onPlaylistCreated) },
              shape = CircleShape,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = CadenceTokens.accent,
                  contentColor = CadenceTokens.onAccent,
                ),
            ) {
              Text("Generate Mix", fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }
  }
}
