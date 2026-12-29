package echo.music.iad1tya.ui.screens.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import echo.music.iad1tya.ui.theme.CadenceTokens

private data class OpenSourceCredit(
  val name: String,
  val license: String,
  val note: String,
  val url: String,
)

private val CORE_CREDITS =
  listOf(
    OpenSourceCredit(
      name = "Cadence Music",
      license = "GNU GPLv3",
      note = "Full source code, issue tracker, and release builds.",
      url = "https://github.com/ShivanshSingh158/cadence",
    ),
    OpenSourceCredit(
      name = "Echo Music",
      license = "GNU GPLv3",
      note = "Primary upstream foundation by iad1tya & contributors.",
      url = "https://github.com/EchoMusicApp/Echo-Music",
    ),
    OpenSourceCredit(
      name = "Metrolist",
      license = "GNU GPLv3",
      note = "Upstream playback & UI foundation by mostafaalagamy & MetrolistGroup.",
      url = "https://github.com/mostafaalagamy/Metrolist",
    ),
    OpenSourceCredit(
      name = "NewPipeExtractor",
      license = "GNU GPLv3",
      note = "Stream extraction helpers.",
      url = "https://github.com/TeamNewPipe/NewPipeExtractor",
    ),
    OpenSourceCredit(
      name = "FFTW 3.3.10",
      license = "GNU GPLv2+",
      note = "Fast Fourier Transform library for audio DSP.",
      url = "https://www.fftw.org/",
    ),
    OpenSourceCredit(
      name = "FFmpeg / ffmpeg-kit",
      license = "LGPLv3 / GPLv3",
      note = "Audio transcoding and metadata embedding.",
      url = "https://ffmpeg.org/",
    ),
    OpenSourceCredit(
      name = "AndroidX Media3, Compose, Room & Hilt",
      license = "Apache-2.0",
      note = "Jetpack UI, database, dependency injection, and playback engine.",
      url = "https://developer.android.com/jetpack",
    ),
    OpenSourceCredit(
      name = "Ktor, OkHttp, Retrofit, Coil & Kotlinx",
      license = "Apache-2.0",
      note = "Networking, image loading, and serialization.",
      url = "https://ktor.io/",
    ),
    OpenSourceCredit(
      name = "Mozilla Rhino & quickjs-kt",
      license = "MPL-2.0 / MIT",
      note = "Sandboxed JavaScript execution for signature helpers.",
      url = "https://github.com/mozilla/rhino",
    ),
    OpenSourceCredit(
      name = "uCrop, Lottie, Konfetti & MaterialKolor",
      license = "Apache-2.0 / MIT / ISC",
      note = "Cropping, animations, and dynamic color utilities.",
      url = "https://github.com/Yalantis/uCrop",
    ),
  )

/**
 * Theme-safe Open Source Licenses & GPLv3 Attributions screen backed by [CadenceTokens].
 * Fixes Light-mode contrast bug where hardcoded #B3B3B3 sat on light canvas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenSourceLicensesScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior? = null,
) {
  val uriHandler = LocalUriHandler.current
  val context = LocalContext.current

  CadenceSettingsScaffold(
    title = "Open source licenses",
    navController = navController,
  ) {
    item(key = "intro") {
      SettingsInfoBanner(
        text =
          "Cadence Music is distributed under the GNU General Public License v3.0 (GPLv3). Tap any project below to open its source or license page.",
      )
    }

    item(key = "credits_card") {
      SettingsGroupCard(title = "Projects & licenses") {
        CORE_CREDITS.forEachIndexed { idx, credit ->
          SettingsNavRow(
            title = credit.name,
            subtitle = "${credit.license} · ${credit.note}",
            onClick = {
              runCatching { uriHandler.openUri(credit.url) }.onFailure {
                android.widget.Toast.makeText(
                  context,
                  "No browser available to open ${credit.name}",
                  android.widget.Toast.LENGTH_SHORT,
                ).show()
              }
            },
          )
          if (idx < CORE_CREDITS.lastIndex) SettingsGroupDivider()
        }
      }
    }

    item(key = "full_license_note") {
      Text(
        text = "The complete GPLv3 license text is included in the repository LICENSE file.",
        color = CadenceTokens.textSecondary,
        fontSize = 12.sp,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
      )
    }
  }
}
