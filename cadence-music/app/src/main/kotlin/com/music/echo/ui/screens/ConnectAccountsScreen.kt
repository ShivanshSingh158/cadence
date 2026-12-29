package echo.music.iad1tya.ui.screens

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import com.music.innertube.utils.parseCookieString
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AccountNameKey
import echo.music.iad1tya.constants.HasSkippedAuthGateKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.SpotifyAccountNameKey
import echo.music.iad1tya.constants.SpotifyPromptLastDismissedAtMsKey
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.echomusic.updater.CadenceBrandPalette
import echo.music.iad1tya.ui.component.CadenceAmbientBackdrop
import echo.music.iad1tya.ui.component.FloatingPlayWaveMark
import echo.music.iad1tya.ui.component.rememberAmbientTimeSeconds
import echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_MODE_SPOTIFY_SPOTLIGHT
import echo.music.iad1tya.ui.theme.CadenceMotion
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

private val SpotifyGreen = CadenceBrandPalette.Mint
private val SpotifyConnectedBg = Color(0xFF122619)
private val YouTubeMusicRed = Color(0xFFFF0033)
private val YouTubeConnectedBg = Color(0xFF2B1117)
private val SpotlightCardBg = Color(0xFF111814)

/**
 * Full-screen Spotify-style Login Hub supporting two adaptive modes:
 * - Mode A ("dual"): Fresh install, update with zero accounts, or logout of both services.
 *   Shows Spotify Green pill primary + YouTube Music Red pill + "Skip for now".
 * - Mode B ("spotify_spotlight"): User already has YouTube Music (or skipped earlier) and Spotify
 *   is missing after a 6+ hour break. Highlights Spotify with a subtle YT connected chip + "Maybe later".
 */
@Composable
fun ConnectAccountsScreen(
  navController: NavController,
  mode: String,
  pureBlack: Boolean = false,
  onContinueToHome: () -> Unit,
  onSkip: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val haptic = LocalHapticFeedback.current

  val (innerTubeCookie) = rememberPreference(InnerTubeCookieKey, "")
  val (ytAccountName) = rememberPreference(AccountNameKey, "")
  val (spotifySpDc) = rememberPreference(SpotifySpDcKey, "")
  val (spotifyAccountName) = rememberPreference(SpotifyAccountNameKey, "")

  val isYtSignedIn = remember(innerTubeCookie) {
    "SAPISID" in parseCookieString(innerTubeCookie)
  }
  val isSpotifyConnected = remember(spotifySpDc) { spotifySpDc.isNotBlank() }
  val anyConnected = isYtSignedIn || isSpotifyConnected

  // Stay in Spotlight mode only if explicitly requested AND Spotify isn't already connected.
  val isSpotlightMode = mode == CONNECT_ACCOUNTS_MODE_SPOTIFY_SPOTLIGHT && !isSpotifyConnected

  // Minimize app cleanly instead of popping to an empty back stack when ConnectAccounts is root.
  BackHandler {
    val popped = navController.popBackStack()
    if (!popped) {
      (context as? Activity)?.moveTaskToBack(true)
    }
  }

  val screenBg = if (pureBlack) Color.Black else CadenceBrandPalette.ObsidianBase
  val timeSec = rememberAmbientTimeSeconds()
  val density = LocalDensity.current.density

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(screenBg),
  ) {
    // Live native recreation of cadenceplay.vercel.app aurora, 5 glowing ribbons & drifting dust
    CadenceAmbientBackdrop(
      timeSec = timeSec,
      spotifySpotlight = isSpotlightMode,
      modifier = Modifier.fillMaxSize(),
    )

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Minimal website-style top brand lockup
      Row(
        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val brandContext = LocalContext.current
        Icon(
          painter = painterResource(echo.music.iad1tya.utils.IconUtils.getActiveWidgetLogoRes(brandContext)),
          contentDescription = null,
          tint = Color.Unspecified,
          modifier = Modifier.size(22.dp),
        )
        Text(
          text = echo.music.iad1tya.utils.IconUtils.getActiveAppName(brandContext),
          color = Color.White.copy(alpha = 0.92f),
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.2).sp,
        )
      }

      // Scrollable centered hero section (safe on compact screens & landscape)
      Column(
        modifier =
          Modifier
            .weight(1f)
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        if (isSpotlightMode && isYtSignedIn) {
          Surface(
            shape = CircleShape,
            color = Color(0xCC12171A),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.ic_youtube_music_mono),
                contentDescription = null,
                tint = YouTubeMusicRed,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text =
                  if (ytAccountName.isNotBlank()) "YouTube Music · $ytAccountName"
                  else "YouTube Music connected",
                color = Color.White.copy(alpha = 0.90f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Spacer(Modifier.height(22.dp))
        }

        // Freely floating hero centerpiece (NO box — matches cadenceplay.vercel.app directly)
        if (isSpotlightMode) {
          val bobY = sin(timeSec * 1.15f) * 7f * density
          val rotY = -9f + sin(timeSec * 0.72f) * 7f
          val rotX = 5f + cos(timeSec * 0.58f) * 3.5f
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier
                .size(156.dp)
                .graphicsLayer {
                  translationY = bobY
                  rotationY = rotY
                  rotationX = rotX
                  cameraDistance = 14f * density
                },
          ) {
            Box(
              modifier =
                Modifier
                  .fillMaxSize()
                  .clip(CircleShape)
                  .background(
                    Brush.radialGradient(
                      colors =
                        listOf(
                          SpotifyGreen.copy(alpha = 0.34f),
                          SpotifyGreen.copy(alpha = 0.10f),
                          Color.Transparent,
                        ),
                    ),
                  ),
            )
            Surface(
              shape = CircleShape,
              color = Color(0xE60B1811),
              border = BorderStroke(1.5.dp, SpotifyGreen.copy(alpha = 0.55f)),
              modifier = Modifier.size(96.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  painter = painterResource(R.drawable.ic_spotify),
                  contentDescription = "Spotify",
                  tint = SpotifyGreen,
                  modifier = Modifier.size(56.dp),
                )
              }
            }
          }
        } else {
          FloatingPlayWaveMark(
            timeSec = timeSec,
            modifier = Modifier.size(182.dp),
          )
        }

        Spacer(Modifier.height(14.dp))

        if (isSpotlightMode) {
          Text(
            text = "Better with Spotify.",
            color = CadenceBrandPalette.TextPrimary,
            fontSize = 34.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.8).sp,
            textAlign = TextAlign.Center,
          )
        } else {
          Text(
            text =
              buildAnnotatedString {
                withStyle(SpanStyle(color = Color.White)) {
                  append("Music first.\n")
                }
                withStyle(
                  SpanStyle(
                    brush =
                      Brush.horizontalGradient(
                        colors = listOf(Color(0xFFF5F3FF), Color(0xFFC084FC), Color(0xFFA855F7)),
                      ),
                  ),
                ) {
                  append("Zero noise.")
                }
              },
            fontSize = 38.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.0).sp,
            textAlign = TextAlign.Center,
          )
        }

        Spacer(Modifier.height(12.dp))

        Text(
          text =
            if (isSpotlightMode)
              "Sync your real taste, daily mixes, Liked Songs, and playlists in seconds."
            else
              "Ad-free songs, synced lyrics, video podcasts, and your saved playlists.",
          color = Color(0xFFC4C2CE),
          fontSize = 14.sp,
          lineHeight = 21.sp,
          textAlign = TextAlign.Center,
          modifier = Modifier.widthIn(max = 310.dp),
        )

        if (isSpotlightMode) {
          Spacer(Modifier.height(24.dp))
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xD90E1712),
            border = BorderStroke(1.dp, SpotifyGreen.copy(alpha = 0.24f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              listOf(
                "Personalized Spotify mixes & home feed",
                "Liked Songs & playlists synced both ways",
                "Ad-free playback powered by Cadence",
              ).forEach { point ->
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(11.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(SpotifyGreen),
                  )
                  Text(
                    text = point,
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                  )
                }
              }
            }
          }
        }
      }

      Spacer(Modifier.height(18.dp))

      // Bottom-pinned Spotify-style pill action dock
      Column(
        modifier =
          Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .animateContentSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Primary Pill: Spotify
        val spotifyInteraction = remember { MutableInteractionSource() }
        Button(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (isSpotifyConnected) {
              Toast.makeText(context, "Spotify is already connected", Toast.LENGTH_SHORT).show()
            } else {
              navController.navigate("settings/spotify_login")
            }
          },
          shape = CircleShape,
          interactionSource = spotifyInteraction,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = if (isSpotifyConnected) SpotifyConnectedBg else SpotifyGreen,
              contentColor = if (isSpotifyConnected) SpotifyGreen else Color.Black,
            ),
          border = if (isSpotifyConnected) BorderStroke(1.5.dp, SpotifyGreen) else null,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(54.dp)
              .cadencePressScale(spotifyInteraction, pressedScale = 0.97f),
        ) {
          if (isSpotifyConnected) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              modifier = Modifier.size(22.dp),
            )
          } else {
            Icon(
              painter = painterResource(R.drawable.ic_spotify),
              contentDescription = null,
              modifier = Modifier.size(22.dp),
            )
          }
          Spacer(Modifier.width(10.dp))
          Text(
            text =
              when {
                isSpotifyConnected && spotifyAccountName.isNotBlank() ->
                  "Spotify · $spotifyAccountName"
                isSpotifyConnected -> "Spotify connected"
                isSpotlightMode -> "Connect Spotify"
                else -> "Continue with Spotify"
              },
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        // Secondary Pill: YouTube Music (shown in Mode A)
        if (!isSpotlightMode) {
          val ytInteraction = remember { MutableInteractionSource() }
          Button(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              if (isYtSignedIn) {
                Toast.makeText(context, "YouTube Music is already connected", Toast.LENGTH_SHORT)
                  .show()
              } else {
                navController.navigate("login")
              }
            },
            shape = CircleShape,
            interactionSource = ytInteraction,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = if (isYtSignedIn) YouTubeConnectedBg else YouTubeMusicRed,
                contentColor = Color.White,
              ),
            border = if (isYtSignedIn) BorderStroke(1.5.dp, YouTubeMusicRed) else null,
            modifier =
              Modifier
                .fillMaxWidth()
                .height(54.dp)
                .cadencePressScale(ytInteraction, pressedScale = 0.97f),
          ) {
            if (isYtSignedIn) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = YouTubeMusicRed,
                modifier = Modifier.size(22.dp),
              )
            } else {
              Icon(
                painter = painterResource(R.drawable.ic_youtube_music_mono),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
              )
            }
            Spacer(Modifier.width(10.dp))
            Text(
              text =
                when {
                  isYtSignedIn && ytAccountName.isNotBlank() -> "YouTube Music · $ytAccountName"
                  isYtSignedIn -> "YouTube Music connected"
                  else -> "Continue with YouTube Music"
                },
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        // Continue pill appears cleanly once the user links at least 1 service inside Mode A
        AnimatedVisibility(
          visible = !isSpotlightMode && anyConnected,
          enter = fadeIn(CadenceMotion.contentCrossfadeSpec()) + slideInVertically { it / 3 },
          exit = fadeOut(CadenceMotion.contentCrossfadeSpec()),
        ) {
          val continueInteraction = remember { MutableInteractionSource() }
          Button(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              scope.launch {
                val now = System.currentTimeMillis()
                context.dataStore.edit { prefs ->
                  if (!isSpotifyConnected) {
                    prefs[SpotifyPromptLastDismissedAtMsKey] = now
                  }
                }
                onContinueToHome()
              }
            },
            shape = CircleShape,
            interactionSource = continueInteraction,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black,
              ),
            modifier =
              Modifier
                .fillMaxWidth()
                .height(54.dp)
                .cadencePressScale(continueInteraction, pressedScale = 0.97f),
          ) {
            Text(
              text = "Continue",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        // Single clean dismiss / skip action
        if (isSpotlightMode || !anyConnected) {
          TextButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              scope.launch {
                val now = System.currentTimeMillis()
                context.dataStore.edit { prefs ->
                  prefs[SpotifyPromptLastDismissedAtMsKey] = now
                  if (!isSpotlightMode && !anyConnected) {
                    prefs[HasSkippedAuthGateKey] = true
                  }
                }
                onSkip()
              }
            },
            modifier = Modifier.height(44.dp),
          ) {
            Text(
              text = if (isSpotlightMode) "Maybe later" else "Skip for now",
              color = CadenceBrandPalette.TextMuted,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        } else {
          Spacer(Modifier.height(4.dp))
        }
      }
    }
  }
}
