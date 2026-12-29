package echo.music.iad1tya.ui.screens.settings

import android.app.Activity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import echo.music.iad1tya.constants.EnableClickHapticsKey
import echo.music.iad1tya.constants.EnableHapticsKey
import echo.music.iad1tya.constants.EnableLongPressHapticsKey
import echo.music.iad1tya.constants.EnableScrollEdgeHapticsKey
import echo.music.iad1tya.constants.EnableSliderHapticsKey
import echo.music.iad1tya.constants.HapticIntensity
import echo.music.iad1tya.constants.HapticIntensityKey
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference

/**
 * Clean Haptics settings screen backed by [CadenceTokens] & [CadenceSettingsScaffold].
 * Removes dead unreachable EnumDialog from previous implementation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HapticsSettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior? = null,
  activity: Activity? = null,
  snackbarHostState: SnackbarHostState? = null,
  highlightKey: String? = null,
) {
  val (enableHaptics, onEnableHapticsChange) =
    rememberPreference(EnableHapticsKey, defaultValue = true)
  val (hapticIntensity, onHapticIntensityChange) =
    rememberEnumPreference(HapticIntensityKey, defaultValue = HapticIntensity.MEDIUM)
  val (enableClick, onEnableClickChange) =
    rememberPreference(EnableClickHapticsKey, defaultValue = true)
  val (enableLongPress, onEnableLongPressChange) =
    rememberPreference(EnableLongPressHapticsKey, defaultValue = true)
  val (enableScrollEdge, onEnableScrollEdgeChange) =
    rememberPreference(EnableScrollEdgeHapticsKey, defaultValue = true)
  val (enableSlider, onEnableSliderChange) =
    rememberPreference(EnableSliderHapticsKey, defaultValue = true)

  CadenceSettingsScaffold(
    title = "Haptics",
    navController = navController,
  ) {
    item(key = "master") {
      SettingsGroupCard {
        SettingsSwitchRow(
          title = "Enable haptics",
          description = "Subtle vibration ticks for taps, menus, edges & sliders",
          checked = enableHaptics,
          onCheckedChange = onEnableHapticsChange,
        )
      }
    }

    if (enableHaptics) {
      item(key = "intensity") {
        SettingsGroupCard(title = "Strength") {
          SettingsRadioRow(
            label = "Light",
            description = "Soft, subtle tap",
            selected = hapticIntensity == HapticIntensity.LIGHT,
            onClick = { onHapticIntensityChange(HapticIntensity.LIGHT) },
          )
          SettingsGroupDivider()
          SettingsRadioRow(
            label = "Medium",
            description = "Balanced default feedback",
            selected = hapticIntensity == HapticIntensity.MEDIUM,
            onClick = { onHapticIntensityChange(HapticIntensity.MEDIUM) },
          )
          SettingsGroupDivider()
          SettingsRadioRow(
            label = "Strong",
            description = "Pronounced tactile click",
            selected = hapticIntensity == HapticIntensity.STRONG,
            onClick = { onHapticIntensityChange(HapticIntensity.STRONG) },
          )
        }
      }

      item(key = "categories") {
        SettingsGroupCard(title = "Feedback types") {
          SettingsSwitchRow(
            title = "Taps & switches",
            description = "Buttons, tabs, and toggles",
            checked = enableClick,
            onCheckedChange = onEnableClickChange,
          )
          SettingsGroupDivider()
          SettingsSwitchRow(
            title = "Long press",
            description = "Context menus and drag handles",
            checked = enableLongPress,
            onCheckedChange = onEnableLongPressChange,
          )
          SettingsGroupDivider()
          SettingsSwitchRow(
            title = "Scroll edges",
            description = "Soft tick at the top or bottom of lists",
            checked = enableScrollEdge,
            onCheckedChange = onEnableScrollEdgeChange,
          )
          SettingsGroupDivider()
          SettingsSwitchRow(
            title = "Sliders & seekbar",
            description = "Ticks while adjusting progress or volume",
            checked = enableSlider,
            onCheckedChange = onEnableSliderChange,
          )
        }
      }
    }
  }
}
