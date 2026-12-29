package echo.music.iad1tya.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.SpotifyBannerLastDismissedAtMsKey
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.ui.screens.auth.shouldShowConnectSpotifyBanner
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.utils.dataStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val BannerSpotifyGreen = Color(0xFF1ED760)
private val BannerSurfaceColor = Color(0xFF111914)

/**
 * Returns `true` ONLY after DataStore has actually emitted AND confirmed Spotify is NOT connected
 * and the 6-hour banner cooldown has elapsed.
 *
 * Prevents Frame-1 "flash in / disappear" flicker AND lets callers omit the item from LazyColumn
 * so `Arrangement.spacedBy(...)` never adds a phantom vertical gap when hidden.
 */
@Composable
fun rememberShouldShowConnectSpotifyBanner(): Boolean {
  val context = LocalContext.current
  val showBanner by
    remember(context) {
      context.dataStore.data
        .map { prefs ->
          shouldShowConnectSpotifyBanner(
            isSpotifyConnected = prefs[SpotifySpDcKey].orEmpty().isNotBlank(),
            lastBannerDismissedAtMs = prefs[SpotifyBannerLastDismissedAtMsKey] ?: 0L,
            nowMs = System.currentTimeMillis(),
          )
        }
        .distinctUntilChanged()
    }
      .collectAsStateWithLifecycle(initialValue = false)
  return showBanner
}

/**
 * Sleek dismissible Connect Spotify banner shared by Home & Library.
 * Dismissing on either screen hides it on both for the 6-hour cooldown.
 * Tapping Connect launches Spotify login directly in 1 tap.
 */
@Composable
fun ConnectSpotifyBanner(
  navController: NavController,
  modifier: Modifier = Modifier,
  visible: Boolean = rememberShouldShowConnectSpotifyBanner(),
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val haptic = LocalHapticFeedback.current

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
  ) {
    val connectInteraction = remember { MutableInteractionSource() }
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = BannerSurfaceColor,
      border = BorderStroke(1.dp, BannerSpotifyGreen.copy(alpha = 0.24f)),
      modifier = modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_spotify),
          contentDescription = null,
          tint = BannerSpotifyGreen,
          modifier = Modifier.size(28.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
          Text(
            text = "Connect Spotify",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Unlock your mixes & playlists",
            color = Color(0xFFB3B3B3),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            navController.navigate("settings/spotify_login")
          },
          shape = CircleShape,
          interactionSource = connectInteraction,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = BannerSpotifyGreen,
              contentColor = Color.Black,
            ),
          modifier =
            Modifier
              .height(34.dp)
              .cadencePressScale(connectInteraction, pressedScale = 0.96f),
        ) {
          Text(
            text = "Connect",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
          )
        }
        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch {
              context.dataStore.edit { prefs ->
                prefs[SpotifyBannerLastDismissedAtMsKey] = System.currentTimeMillis()
              }
            }
          },
          modifier = Modifier.size(36.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Dismiss Spotify banner",
            tint = Color(0xFF8A9A8E),
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}
