package echo.music.iad1tya.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.theme.CadenceTokens

/**
 * Equal-weight, non-dark-pattern opt-in dialog shown once after onboarding/update.
 * Telemetry stays strictly OFF until the user explicitly chooses "Enable".
 * Crash/error reports only — no daily background ping is sent.
 */
@Composable
fun DiagnosticsConsentDialog(
  onDecline: () -> Unit,
  onEnable: () -> Unit,
) {
  DefaultDialog(
    onDismiss = onDecline,
    title = {
      Text(
        text = "Help improve Cadence Music?",
        color = CadenceTokens.textPrimary,
        fontWeight = FontWeight.Bold,
      )
    },
    buttons = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onDecline,
          modifier = Modifier.weight(1f),
        ) {
          Text("No thanks")
        }
        Button(
          onClick = onEnable,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = CadenceTokens.positive,
              contentColor = CadenceTokens.onAccent,
            ),
          modifier = Modifier.weight(1f),
        ) {
          Text("Enable")
        }
      }
    },
  ) {
    Column {
      Text(
        text = "Anonymous crash reporting is OFF by default.",
        color = CadenceTokens.textPrimary,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Medium,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text =
          "If enabled, Cadence sends redacted crash and error logs (app version, device model, Android version, network type, and a random install ID hashed on the server). No daily ping is sent, and cookies, emails, tokens, file paths, and song history are never collected.",
        color = CadenceTokens.textSecondary,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = "You can change this anytime in Settings → Content & privacy.",
        color = CadenceTokens.textSecondary,
        fontSize = 12.sp,
      )
    }
  }
}
