package echo.music.iad1tya.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.R
import echo.music.iad1tya.echomusic.updater.CadenceBrandPalette
import echo.music.iad1tya.echomusic.updater.CadenceLinks

/**
 * First-run welcome dialog unified with the live Spotify Charcoal + Green
 * Cadence Music website experience.
 */
@Composable
fun WelcomeDialog(onDismissRequest: () -> Unit) {
  val uriHandler = LocalUriHandler.current

  Dialog(
    onDismissRequest = onDismissRequest,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.padding(24.dp).fillMaxWidth(),
      shape = RoundedCornerShape(28.dp),
      color = CadenceBrandPalette.SurfaceStrong,
      border = BorderStroke(1.dp, CadenceBrandPalette.HairlineStrong),
      tonalElevation = 0.dp,
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(140.dp)
              .background(
                Brush.verticalGradient(
                  listOf(
                    CadenceBrandPalette.Violet.copy(alpha = 0.22f),
                    CadenceBrandPalette.Mint.copy(alpha = 0.06f),
                    Color.Transparent,
                  ),
                ),
              ),
        )

        Column(
          modifier = Modifier.fillMaxWidth().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(22.dp),
            color = CadenceBrandPalette.ObsidianBase,
            border =
              BorderStroke(
                1.dp,
                Brush.linearGradient(
                  listOf(
                    CadenceBrandPalette.Lavender.copy(alpha = 0.55f),
                    CadenceBrandPalette.Mint.copy(alpha = 0.45f),
                  ),
                ),
              ),
            modifier = Modifier.size(72.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                painter = painterResource(R.drawable.ic_widget_soundwave_logo),
                contentDescription = "Cadence Music",
                tint = Color.Unspecified,
                modifier = Modifier.size(42.dp),
              )
            }
          }

          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Sound, without the noise.",
              color = CadenceBrandPalette.TextPrimary,
              fontSize = 24.sp,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = (-0.5).sp,
              textAlign = TextAlign.Center,
            )
            Text(
              text = "Welcome to Cadence Music v${BuildConfig.VERSION_NAME}",
              color = CadenceBrandPalette.TextMuted,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Medium,
              textAlign = TextAlign.Center,
            )
          }

          Surface(
            shape = RoundedCornerShape(18.dp),
            color = CadenceBrandPalette.ObsidianBase,
            border = BorderStroke(1.dp, CadenceBrandPalette.Hairline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              listOf(
                "Ad-free music and one-tap video podcasts",
                "Live synced lyrics with smooth cover art fallback",
                "Spotify & YouTube playlists saved offline in one place",
              ).forEach { point ->
                Row(
                  verticalAlignment = Alignment.Top,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Box(
                    modifier =
                      Modifier
                        .padding(top = 6.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(CadenceBrandPalette.Mint),
                  )
                  Text(
                    text = point,
                    color = CadenceBrandPalette.TextPrimary.copy(alpha = 0.88f),
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                  )
                }
              }
            }
          }

          Button(
            onClick = onDismissRequest,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = CircleShape,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = CadenceBrandPalette.Mint,
                contentColor = CadenceBrandPalette.OnMint,
              ),
          ) {
            Text(
              text = "Get started",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
            )
          }

          TextButton(onClick = { uriHandler.openUri(CadenceLinks.WEBSITE) }) {
            Text(
              text = "cadenceplay.vercel.app",
              color = CadenceBrandPalette.Lavender,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}
