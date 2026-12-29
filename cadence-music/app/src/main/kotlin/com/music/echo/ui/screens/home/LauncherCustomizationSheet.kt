package echo.music.iad1tya.ui.screens.home

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AppIconTypeKey
import echo.music.iad1tya.constants.AppLauncherNameKey
import echo.music.iad1tya.ui.component.CadenceModalSheet
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.AppIconType
import echo.music.iad1tya.utils.AppLauncherName
import echo.music.iad1tya.utils.IconUtils
import echo.music.iad1tya.utils.rememberEnumPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LauncherCustomizationSheet(
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val (appIconType, onAppIconTypeChange) =
    rememberEnumPreference(AppIconTypeKey, defaultValue = AppIconType.DEFAULT)
  val (appLauncherName, onAppLauncherNameChange) =
    rememberEnumPreference(AppLauncherNameKey, defaultValue = AppLauncherName.CADENCE)
  val accentGreen = CadenceTokens.spotifyBrand

  CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 10.dp),
    ) {
      Text(
        text = "App icon & name",
        color = Color.White,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text = "Mix any launcher icon with any app name.",
        color = Color.White.copy(alpha = 0.6f),
        fontSize = 13.sp,
      )

      Spacer(Modifier.height(18.dp))

      Text(
        text = "Icon",
        color = Color.White.copy(alpha = 0.85f),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
      )
      Spacer(Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        listOf(
          AppIconType.DEFAULT to R.mipmap.ic_launcher,
        ).forEach { (type, iconRes) ->
          val selected = appIconType == type
          Column(
            modifier =
              Modifier.weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) accentGreen.copy(alpha = 0.12f) else Color(0xFF262626))
                .border(
                  width = if (selected) 1.5.dp else 0.dp,
                  color = if (selected) accentGreen else Color.Transparent,
                  shape = RoundedCornerShape(14.dp),
                )
                .clickable {
                  if (appIconType != type) {
                    onAppIconTypeChange(type)
                    IconUtils.setLauncher(context, type, appLauncherName)
                    Toast.makeText(
                        context,
                        "App icon updated to ${type.label}",
                        Toast.LENGTH_SHORT,
                      )
                      .show()
                  }
                }
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            androidx.compose.ui.viewinterop.AndroidView(
              factory = { ctx ->
                android.widget.ImageView(ctx).apply {
                  scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                }
              },
              update = { iv -> iv.setImageResource(iconRes) },
              modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.height(8.dp))
            Text(
              text = type.label,
              color = if (selected) accentGreen else Color.White,
              fontSize = 14.sp,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
          }
        }
      }

      Spacer(Modifier.height(18.dp))

      Text(
        text = "App name",
        color = Color.White.copy(alpha = 0.85f),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
      )
      Spacer(Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AppLauncherName.entries.forEach { name ->
          val selected = appLauncherName == name
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.weight(1f)
                .height(44.dp)
                .clip(CircleShape)
                .background(if (selected) accentGreen else Color(0xFF262626))
                .clickable {
                  if (appLauncherName != name) {
                    onAppLauncherNameChange(name)
                    IconUtils.setLauncher(context, appIconType, name)
                    Toast.makeText(
                        context,
                        "App name updated to ${name.label}",
                        Toast.LENGTH_SHORT,
                      )
                      .show()
                  }
                },
          ) {
            Text(
              text = name.label,
              color = if (selected) Color.Black else Color.White,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}
