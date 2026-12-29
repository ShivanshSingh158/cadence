/** Metrolist Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package echo.music.iad1tya.ui.screens.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import echo.music.iad1tya.R
import echo.music.iad1tya.playback.MusicService
import echo.music.iad1tya.widget.MusicWidgetReceiver

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetSettingsScreen(navController: NavController) {
  val context = LocalContext.current
  val prefs = remember {
    context.getSharedPreferences(MusicWidgetReceiver.SETTINGS_PREFS, Context.MODE_PRIVATE)
  }

  var themeStyle by remember {
    mutableStateOf(
      prefs.getString(MusicWidgetReceiver.PREF_THEME_STYLE, MusicWidgetReceiver.THEME_ADAPTIVE)
        ?: MusicWidgetReceiver.THEME_ADAPTIVE,
    )
  }
  var showLabels by remember {
    mutableStateOf(prefs.getBoolean(MusicWidgetReceiver.PREF_SHOW_TILE_LABELS, true))
  }
  var playTileDirectly by remember {
    mutableStateOf(prefs.getBoolean(MusicWidgetReceiver.PREF_PLAY_TILE_DIRECTLY, false))
  }

  val widgetScope = rememberCoroutineScope()
  fun pushWidgetRefresh() {
    val started =
      if (MusicService.isRunning) {
        val intent =
          Intent(context, MusicService::class.java).apply {
            action = MusicWidgetReceiver.ACTION_UPDATE_WIDGET
            putExtra("extra_force_refresh", true)
          }
        runCatching { context.startService(intent); true }.getOrDefault(false)
      } else {
        false
      }
    if (!started) {
      val appCtx = context.applicationContext
      widgetScope.launch(Dispatchers.IO) {
        MusicWidgetReceiver.renderAllFromSnapshot(appCtx)
      }
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Home Screen Widget") },
        navigationIcon = {
          IconButton(onClick = { navController.navigateUp() }) {
            Icon(painter = painterResource(R.drawable.arrow_back), contentDescription = "Back")
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Live Preview Card
      WidgetLivePreview(themeStyle = themeStyle, showLabels = showLabels)

      // Theme Style Picker
      Text(
        text = "Theme Style",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
      )
      val themes =
        listOf(
          MusicWidgetReceiver.THEME_ADAPTIVE to "Adaptive Art",
          MusicWidgetReceiver.THEME_OLED_BLACK to "Pitch Black OLED",
          MusicWidgetReceiver.THEME_TRANSLUCENT_GLASS to "Translucent Glass",
          MusicWidgetReceiver.THEME_MATERIAL_YOU to "Material You",
        )
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        themes.chunked(2).forEach { rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowItems.forEach { (id, label) ->
              val selected = themeStyle == id
              Box(
                modifier =
                  Modifier.weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                      if (selected) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    )
                    .border(
                      width = if (selected) 1.5.dp else 1.dp,
                      color =
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                      shape = RoundedCornerShape(14.dp),
                    )
                    .clickable {
                      themeStyle = id
                      prefs.edit().putString(MusicWidgetReceiver.PREF_THEME_STYLE, id).apply()
                      pushWidgetRefresh()
                    }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 12.dp, horizontal = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                  color =
                    if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      // Behavior Toggles
      Text(
        text = "Tiles & Display",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
      )

      WidgetSettingToggleRow(
        title = "Show tile labels",
        subtitle = "Subtle bottom title strip on quick-access music tiles",
        checked = showLabels,
        onCheckedChange = {
          showLabels = it
          prefs.edit().putBoolean(MusicWidgetReceiver.PREF_SHOW_TILE_LABELS, it).apply()
          pushWidgetRefresh()
        },
      )

      WidgetSettingToggleRow(
        title = "Play tiles directly in background",
        subtitle = "Start playing a quick tile immediately without opening the app",
        checked = playTileDirectly,
        onCheckedChange = {
          playTileDirectly = it
          prefs.edit().putBoolean(MusicWidgetReceiver.PREF_PLAY_TILE_DIRECTLY, it).apply()
          pushWidgetRefresh()
        },
      )

      Button(
        onClick = { pushWidgetRefresh() },
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        shape = RoundedCornerShape(14.dp),
      ) {
        Text("Refresh Widgets Now")
      }
      Spacer(modifier = Modifier.height(24.dp))
    }
  }
}

@Composable
private fun WidgetLivePreview(themeStyle: String, showLabels: Boolean) {
  val isMaterialYou = themeStyle == MusicWidgetReceiver.THEME_MATERIAL_YOU
  val bgBrush =
    when (themeStyle) {
      MusicWidgetReceiver.THEME_OLED_BLACK ->
        Brush.verticalGradient(listOf(Color.Black, Color.Black))
      MusicWidgetReceiver.THEME_TRANSLUCENT_GLASS ->
        Brush.verticalGradient(listOf(Color(0xCC282E3A), Color(0xDC141820)))
      MusicWidgetReceiver.THEME_MATERIAL_YOU ->
        Brush.verticalGradient(
          listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.surfaceContainerHigh,
          ),
        )
      else -> Brush.verticalGradient(listOf(Color(0xFF4A4E5A), Color(0xFF2B2E36)))
    }
  val fg = if (isMaterialYou) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
  val borderColor =
    when (themeStyle) {
      MusicWidgetReceiver.THEME_OLED_BLACK -> Color.White.copy(alpha = 0.16f)
      MusicWidgetReceiver.THEME_TRANSLUCENT_GLASS -> Color.White.copy(alpha = 0.24f)
      else -> Color.Transparent
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(bgBrush)
        .border(1.dp, borderColor, RoundedCornerShape(22.dp))
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier =
          Modifier.size(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(fg.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_widget_soundwave_logo),
          contentDescription = null,
          tint = fg,
          modifier = Modifier.size(28.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Now Playing",
          color = fg,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
        )
        Text(
          text = "Artist Name",
          color = fg.copy(alpha = 0.85f),
          fontSize = 12.sp,
          maxLines = 1,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_widget_skip_prev_white),
            contentDescription = null,
            tint = fg.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp),
          )
          Box(
            modifier = Modifier.size(28.dp).clip(CircleShape).background(fg),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              painter = painterResource(R.drawable.ic_widget_play),
              contentDescription = null,
              tint = if (isMaterialYou) MaterialTheme.colorScheme.primaryContainer else Color(0xFF1E1E1E),
              modifier = Modifier.size(16.dp),
            )
          }
          Icon(
            painter = painterResource(R.drawable.ic_widget_skip_next_white),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp),
          )
          Icon(
            painter = painterResource(R.drawable.ic_widget_heart_filled_clean),
            contentDescription = null,
            tint = echo.music.iad1tya.ui.theme.CadenceTokens.accent,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    LinearProgressIndicator(
      progress = { 0.42f },
      modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
      color = fg,
      trackColor = fg.copy(alpha = 0.25f),
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      val sampleLabels = listOf("Liked", "Top Mix", "Focus", "Chill", "New")
      sampleLabels.forEachIndexed { idx, label ->
        Box(
          modifier =
            Modifier.weight(1f)
              .height(48.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(
                if (idx == 0) {
                  Brush.linearGradient(
                    listOf(
                      echo.music.iad1tya.ui.theme.CadenceTokens.accent,
                      echo.music.iad1tya.ui.theme.CadenceTokens.accentContainer,
                    ),
                  )
                } else {
                  Brush.verticalGradient(listOf(fg.copy(alpha = 0.20f), Color.Black.copy(alpha = 0.36f)))
                },
              ),
          contentAlignment = if (idx == 0) Alignment.Center else Alignment.BottomCenter,
        ) {
          if (idx == 0) {
            Icon(
              painter = painterResource(R.drawable.ic_widget_heart_filled_clean),
              contentDescription = null,
              tint = echo.music.iad1tya.ui.theme.CadenceTokens.onAccent,
              modifier = Modifier.size(18.dp),
            )
          } else if (showLabels) {
            Text(
              text = label,
              color = Color.White,
              fontSize = 9.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(bottom = 3.dp, start = 2.dp, end = 2.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WidgetSettingToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    echo.music.iad1tya.ui.component.EchoSwitch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
