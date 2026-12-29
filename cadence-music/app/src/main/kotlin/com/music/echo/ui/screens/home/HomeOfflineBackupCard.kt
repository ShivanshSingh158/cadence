package echo.music.iad1tya.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.OfflineBackupPinnedKey
import echo.music.iad1tya.ui.component.LocalSnackbarHostState
import echo.music.iad1tya.ui.component.showLibraryFeedback
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.rememberPreference

/**
 * Spotify-style `No data, no drama` → `Offline Backup` hero card + `While you're offline` quick
 * carousel shown at the top of Home whenever the device is offline or in manual Offline Mode.
 */
@Composable
fun HomeOfflineBackupSection(
  navController: NavController,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val snackbarHostState = LocalSnackbarHostState.current
  val scope = rememberCoroutineScope()
  val (isPinned, onPinChange) = rememberPreference(OfflineBackupPinnedKey, defaultValue = false)
  val green = CadenceTokens.positive

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = "No data, no drama",
      color = Color.White,
      fontSize = 22.sp,
      fontWeight = FontWeight.ExtraBold,
      modifier = Modifier.padding(horizontal = 16.dp),
    )

    // Hero card matching Screenshot #9
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = Color(0xFF1A1B22),
      onClick = { navController.navigate("offline_backup") },
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(0.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(120.dp)
              .background(
                Brush.linearGradient(listOf(Color(0xFF1B2358), Color(0xFF121633))),
              ),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              painter = painterResource(R.drawable.ic_offline_backup),
              contentDescription = null,
              tint = Color(0xFF7BF2B7),
              modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text = "Offline Backup",
              color = Color.White,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
        Column(
          modifier = Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "Offline Backup",
            color = Color.White,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Tracks you can play offline. So when your connection drops out, they're ready to go.",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          ) {
            IconButton(
              onClick = {
                val next = !isPinned
                onPinChange(next)
                showLibraryFeedback(
                  message = if (next) "Offline Backup added to Your Library" else "Removed from Your Library",
                  snackbarHostState = snackbarHostState,
                  scope = scope,
                  context = context,
                )
              },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                painter = painterResource(if (isPinned) R.drawable.check else R.drawable.add_circle),
                contentDescription = "Add Offline Backup",
                tint = if (isPinned) green else Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(22.dp),
              )
            }
            Spacer(Modifier.weight(1f))
            Surface(
              shape = CircleShape,
              color = Color.White,
              onClick = { navController.navigate("offline_backup") },
              modifier = Modifier.size(36.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  painter = painterResource(R.drawable.play),
                  contentDescription = "Open Offline Backup",
                  tint = Color.Black,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    }

    // "While you're offline" horizontal carousel matching Screenshot #11
    Text(
      text = "While you're offline",
      color = Color.White,
      fontSize = 20.sp,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
    )

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        OfflineQuickTile(
          title = "Downloads",
          subtitle = "Pinned offline",
          bg = Brush.linearGradient(listOf(Color(0xFF0E4D2F), Color(0xFF0A2419))),
          iconRes = R.drawable.offline,
          iconTint = green,
          onClick = { navController.navigate("auto_playlist/downloaded") },
        )
      }
      item {
        OfflineQuickTile(
          title = "Played Offline",
          subtitle = "Cached songs",
          bg = Brush.linearGradient(listOf(Color(0xFF1B2358), Color(0xFF121633))),
          iconRes = R.drawable.ic_offline_backup,
          iconTint = Color(0xFF7BF2B7),
          onClick = { navController.navigate("cache_playlist/cached") },
        )
      }
      item {
        OfflineQuickTile(
          title = "Your Episodes",
          subtitle = "Saved podcasts",
          bg = Brush.linearGradient(listOf(Color(0xFF0B6148), Color(0xFF073428))),
          iconRes = R.drawable.download,
          iconTint = Color(0xFF6EF5B5),
          onClick = { navController.navigate("your_episodes") },
        )
      }
    }
  }
}

@Composable
private fun OfflineQuickTile(
  title: String,
  subtitle: String,
  bg: Brush,
  iconRes: Int,
  iconTint: Color,
  onClick: () -> Unit,
) {
  Column(
    modifier = Modifier.width(126.dp).clickable(onClick = onClick),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.size(126.dp).clip(RoundedCornerShape(8.dp)).background(bg),
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(44.dp),
      )
    }
    Text(
      text = title,
      color = Color.White,
      fontSize = 13.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      Icon(
        painter = painterResource(R.drawable.offline),
        contentDescription = null,
        tint = CadenceTokens.positive,
        modifier = Modifier.size(12.dp),
      )
      Text(
        text = subtitle,
        color = Color.White.copy(alpha = 0.65f),
        fontSize = 11.5.sp,
        maxLines = 1,
      )
    }
  }
}
