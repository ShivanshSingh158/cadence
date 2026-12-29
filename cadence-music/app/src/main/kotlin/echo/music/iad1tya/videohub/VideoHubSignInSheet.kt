package echo.music.iad1tya.videohub

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.component.CadenceModalSheet
import echo.music.iad1tya.ui.theme.CadenceTokens
import kotlinx.coroutines.launch

/**
 * Cadence OLED-native OAuth device-code modal for YouTube Video Hub (`youtube.com/activate`).
 * Completely isolated from YouTube Music cookie login — explains dual auth clearly.
 */
@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun VideoHubSignInSheet(
  onDismiss: () -> Unit,
  musicSignedIn: Boolean,
  onOpenMusicLogin: () -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val authState by VideoHubRepository.authState.collectAsState()
  val banner by VideoHubRepository.statusBanner.collectAsState()

  CadenceModalSheet(
    onDismissRequest = {
      if (authState is VideoHubAuthState.Pairing) VideoHubRepository.cancelPairing()
      onDismiss()
    },
    containerColor = CadenceTokens.surfaceSheet,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = "YouTube Video Hub",
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        color = CadenceTokens.textPrimary,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = "Separate from YouTube Music login — unlocks your real YouTube Home feed (zero Shorts), Subscriptions, Watch Later, and watch-history sync.",
        fontSize = 13.sp,
        color = CadenceTokens.textSecondary,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(16.dp))

      when (val state = authState) {
        is VideoHubAuthState.Pairing -> {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0E0E0E))
                .padding(vertical = 18.dp, horizontal = 16.dp),
          ) {
            Text(
              text = state.userCode,
              fontSize = 30.sp,
              fontWeight = FontWeight.ExtraBold,
              fontFamily = FontFamily.Monospace,
              letterSpacing = 3.sp,
              color = Color.White,
            )
          }
          Spacer(Modifier.height(12.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            FilledTonalButton(
              onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("YouTube activation code", state.userCode))
                Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
              },
              shape = RoundedCornerShape(999.dp),
              colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = Color(0xFF262626),
                contentColor = Color.White,
              ),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
              Spacer(Modifier.width(6.dp))
              Text("Copy code", fontWeight = FontWeight.SemiBold)
            }
            Button(
              onClick = {
                runCatching {
                  context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(state.verificationUrl)).apply {
                      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                  )
                }
              },
              shape = RoundedCornerShape(999.dp),
              colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(17.dp))
              Spacer(Modifier.width(6.dp))
              Text("Activate", fontWeight = FontWeight.Bold)
            }
          }
          Spacer(Modifier.height(14.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = CadenceTokens.positive,
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Waiting for approval… (${state.remainingSec}s left)",
              fontSize = 12.sp,
              color = CadenceTokens.textSecondary,
            )
          }
          Spacer(Modifier.height(8.dp))
          TextButton(onClick = { VideoHubRepository.cancelPairing() }) {
            Text("Cancel", color = CadenceTokens.textSecondary)
          }
        }

        is VideoHubAuthState.SignedIn -> {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF141414))
                .padding(12.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size(36.dp).clip(CircleShape).background(CadenceTokens.positive.copy(alpha = 0.2f)),
            ) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = CadenceTokens.positive, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(state.selectedAccount.name, color = CadenceTokens.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text(
                state.selectedAccount.email ?: "Connected — YouTube Music login stays untouched",
                color = CadenceTokens.textSecondary,
                fontSize = 12.sp,
              )
            }
          }
          if (state.accounts.size > 1) {
            Spacer(Modifier.height(10.dp))
            Text("Switch account", color = CadenceTokens.textSecondary, fontSize = 12.sp, modifier = Modifier.align(Alignment.Start))
            Spacer(Modifier.height(4.dp))
            state.accounts.forEach { acc ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { scope.launch { VideoHubRepository.selectAccount(acc.id) } }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
              ) {
                Text(
                  text = if (acc.isBrandAccount) "${acc.name} (Brand)" else acc.name,
                  color = if (acc.isSelected) CadenceTokens.positive else CadenceTokens.textPrimary,
                  fontSize = 13.sp,
                  fontWeight = if (acc.isSelected) FontWeight.Bold else FontWeight.Normal,
                  modifier = Modifier.weight(1f),
                )
                if (acc.isSelected) {
                  Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = CadenceTokens.positive, modifier = Modifier.size(16.dp))
                }
              }
            }
          }
          if (!musicSignedIn) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { onDismiss(); onOpenMusicLogin() }) {
              Text("Also sign in to YouTube Music for songs & library", color = CadenceTokens.positive, fontSize = 12.sp)
            }
          }
          Spacer(Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(
              onClick = {
                VideoHubRepository.signOut()
                onDismiss()
              },
              shape = RoundedCornerShape(999.dp),
              colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = Color(0xFF2B1C1C),
                contentColor = Color(0xFFFF7A7A),
              ),
              modifier = Modifier.weight(1f),
            ) {
              Text("Sign out", fontWeight = FontWeight.SemiBold)
            }
            Button(
              onClick = onDismiss,
              shape = RoundedCornerShape(999.dp),
              colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
              modifier = Modifier.weight(1f),
            ) {
              Text("Done", fontWeight = FontWeight.Bold)
            }
          }
        }

        is VideoHubAuthState.TokenExpired -> {
          Text(
            text = state.reason,
            color = Color(0xFFFFB74D),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(12.dp))
          Button(
            onClick = { VideoHubRepository.startDeviceCodeSignIn() },
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Reconnect YouTube Video Hub", fontWeight = FontWeight.Bold)
          }
        }

        is VideoHubAuthState.SignedOut -> {
          if (!banner.isNullOrBlank()) {
            Text(banner!!, color = Color(0xFFFFB74D), fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
          }
          Button(
            onClick = { VideoHubRepository.startDeviceCodeSignIn() },
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Get activation code", fontWeight = FontWeight.Bold)
          }
          Spacer(Modifier.height(6.dp))
          Text(
            text = "Your YouTube Music login stays completely separate.",
            fontSize = 11.sp,
            color = CadenceTokens.textSecondary,
          )
        }
      }
      Spacer(Modifier.height(16.dp))
    }
  }
}
