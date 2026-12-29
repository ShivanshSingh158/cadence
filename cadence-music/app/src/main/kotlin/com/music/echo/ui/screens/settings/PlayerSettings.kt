package echo.music.iad1tya.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.constants.AudioNormalizationKey
import echo.music.iad1tya.constants.AudioOffload
import echo.music.iad1tya.constants.AutoSkipNextOnErrorKey
import echo.music.iad1tya.constants.BassWarmthHeadphonesKey
import echo.music.iad1tya.constants.CrossfadeDurationKey
import echo.music.iad1tya.constants.CrossfadeEnabledKey
import echo.music.iad1tya.constants.CrossfadeGaplessKey
import echo.music.iad1tya.constants.CrossfadeManualSkipKey
import echo.music.iad1tya.constants.EnableGoogleCastKey
import echo.music.iad1tya.constants.EnableHapticsKey
import echo.music.iad1tya.constants.KeepScreenOn
import echo.music.iad1tya.constants.PauseOnMute
import echo.music.iad1tya.constants.PersistentQueueKey
import echo.music.iad1tya.constants.ResumeOnBluetoothConnectKey
import echo.music.iad1tya.constants.ScreenOffVolumeKeyControlsKey
import echo.music.iad1tya.constants.SimilarContent
import echo.music.iad1tya.constants.SkipSilenceKey
import echo.music.iad1tya.constants.StopMusicOnTaskClearKey
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.roundToInt

/**
 * Clean Playback & audio screen (Category 2) backed by [CadenceTokens] & [CadenceSettingsScaffold].
 * Removes dead AutomixCrossfadeKey, jargon ("task clear", "offload decoding"), and exposes
 * Media quality, Equalizer, Audio sources, and Haptics cleanly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior? = null,
  highlightKey: String? = null,
) {
  val listState = rememberLazyListState()
  val activeHighlight =
    rememberSettingsHighlightPulse(
      highlightKey = highlightKey,
      listState = listState,
      keyToItemIndex =
        remember {
          mapOf(
            "Media quality" to 0,
            "Audio sources" to 0,
            "Gapless" to 1,
            "Crossfade" to 1,
            "Autoplay" to 1,
            "volume" to 1,
            "bass" to 1,
            "Skip silence" to 1,
            "hardware" to 2,
            "queue" to 2,
            "error" to 2,
            "closed" to 2,
            "muted" to 2,
            "Bluetooth" to 2,
            "screen on" to 2,
            "Cast" to 2,
            "Haptic" to 3,
            "Equalizer" to 4,
          )
        },
    )

  val (gapless, onGaplessChange) = rememberPreference(CrossfadeGaplessKey, defaultValue = true)
  val (crossfadeEnabled, onCrossfadeEnabledChange) =
    rememberPreference(CrossfadeEnabledKey, defaultValue = false)
  val (crossfadeDuration, onCrossfadeDurationChange) =
    rememberPreference(CrossfadeDurationKey, defaultValue = 5f)
  val (crossfadeManualSkip, onCrossfadeManualSkipChange) =
    rememberPreference(CrossfadeManualSkipKey, defaultValue = false)
  val (autoplaySimilar, onAutoplaySimilarChange) =
    rememberPreference(SimilarContent, defaultValue = true)
  val (normalizeAudio, onNormalizeAudioChange) =
    rememberPreference(AudioNormalizationKey, defaultValue = true)
  val (bassWarmth, onBassWarmthChange) =
    rememberPreference(BassWarmthHeadphonesKey, defaultValue = true)
  val (skipSilence, onSkipSilenceChange) = rememberPreference(SkipSilenceKey, defaultValue = false)
  val (screenOffVolumeKeys, onScreenOffVolumeKeysChange) =
    rememberPreference(ScreenOffVolumeKeyControlsKey, defaultValue = true)

  val (audioOffload, onAudioOffloadChange) = rememberPreference(AudioOffload, defaultValue = false)
  val (persistentQueue, onPersistentQueueChange) =
    rememberPreference(PersistentQueueKey, defaultValue = true)
  val (autoSkipNextOnError, onAutoSkipNextOnErrorChange) =
    rememberPreference(AutoSkipNextOnErrorKey, defaultValue = false)
  val (stopOnTaskClear, onStopOnTaskClearChange) =
    rememberPreference(StopMusicOnTaskClearKey, defaultValue = true)
  val (pauseOnMute, onPauseOnMuteChange) = rememberPreference(PauseOnMute, defaultValue = false)
  val (resumeOnBluetooth, onResumeOnBluetoothChange) =
    rememberPreference(ResumeOnBluetoothConnectKey, defaultValue = false)
  val (keepScreenOn, onKeepScreenOnChange) = rememberPreference(KeepScreenOn, defaultValue = false)
  val (enableGoogleCast, onEnableGoogleCastChange) =
    rememberPreference(EnableGoogleCastKey, defaultValue = true)
  val (enableHaptics, onEnableHapticsChange) =
    rememberPreference(EnableHapticsKey, defaultValue = true)

  val moreKeys =
    remember {
      listOf("hardware", "offload", "queue", "error", "closed", "muted", "bluetooth", "screen on", "cast")
    }
  var showMoreOptions by rememberSaveable {
    mutableStateOf(
      highlightKey != null && moreKeys.any { highlightKey.contains(it, ignoreCase = true) },
    )
  }

  CadenceSettingsScaffold(
    title = "Playback & audio",
    navController = navController,
    listState = listState,
  ) {
    item(key = "quality_sources") {
      SettingsGroupCard(title = "Streaming & quality") {
        SettingsNavRow(
          icon = Icons.Outlined.Equalizer,
          title = "Media quality",
          subtitle = "Wi-Fi, mobile data, data saver & downloads",
          isHighlighted = activeHighlight?.contains("quality", ignoreCase = true) == true,
          onClick = { navController.navigate("settings/media_quality") },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Dns,
          title = "Extra audio sources",
          subtitle = "JioSaavn fallback & optional custom servers",
          isHighlighted = activeHighlight?.contains("source", ignoreCase = true) == true,
          onClick = { navController.navigate("settings/audio_sources") },
        )
      }
    }

    item(key = "playback_core") {
      SettingsGroupCard(title = "Playback") {
        SettingsSwitchRow(
          title = "Gapless playback",
          description = "Remove silence between songs on albums and mixes",
          checked = gapless,
          isHighlighted = activeHighlight?.contains("Gapless", ignoreCase = true) == true,
          onCheckedChange = onGaplessChange,
        )
        SettingsGroupDivider()
        SettingsSliderRow(
          title = "Crossfade",
          description = "Blend the end of one song into the next",
          value = if (crossfadeEnabled) crossfadeDuration.coerceIn(0f, 12f) else 0f,
          valueRange = 0f..12f,
          steps = 11,
          leftLabel = "Off",
          rightLabel = "12 s",
          valueBadgeProvider = { v -> if (v < 0.5f) "Off" else "${v.roundToInt()} s" },
          onValueChangeFinished = { next ->
            if (next < 0.5f) {
              onCrossfadeEnabledChange(false)
            } else {
              onCrossfadeDurationChange(next)
              onCrossfadeEnabledChange(true)
            }
          },
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Smooth fade when skipping",
          description = "Quick fade-out when you tap next or previous",
          checked = crossfadeManualSkip,
          enabled = crossfadeEnabled,
          onCheckedChange = onCrossfadeManualSkipChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Autoplay similar music",
          description = "Keep playing related songs when your queue ends",
          checked = autoplaySimilar,
          isHighlighted = activeHighlight?.contains("Autoplay", ignoreCase = true) == true,
          onCheckedChange = onAutoplaySimilarChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Match volume across tracks",
          description = "Keep loud and quiet songs at a consistent level",
          checked = normalizeAudio,
          isHighlighted = activeHighlight?.contains("volume", ignoreCase = true) == true,
          onCheckedChange = onNormalizeAudioChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Headphone bass warmth",
          description = "Subtle warm low-end tuning on headphones",
          checked = bassWarmth,
          onCheckedChange = onBassWarmthChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Skip silence",
          description = "Jump over quiet gaps in songs and podcasts",
          checked = skipSilence,
          isHighlighted = activeHighlight?.contains("silence", ignoreCase = true) == true,
          onCheckedChange = onSkipSilenceChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Screen-off volume skip",
          description = "Hold volume up or down to skip songs when the screen is off",
          checked = screenOffVolumeKeys,
          onCheckedChange = onScreenOffVolumeKeysChange,
        )
      }
    }

    item(key = "queue_device") {
      SettingsGroupCard(title = "Queue & device") {
        SettingsNavRow(
          icon = if (showMoreOptions) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
          title = "More playback options",
          subtitle =
            if (showMoreOptions) "Tap to collapse"
            else "Persistent queue, Bluetooth resume, battery & more",
          showChevron = false,
          onClick = { showMoreOptions = !showMoreOptions },
        )
        AnimatedVisibility(visible = showMoreOptions) {
          Column {
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Keep queue after restart",
              description = "Restore your playing queue when you reopen Cadence",
              checked = persistentQueue,
              isHighlighted = activeHighlight?.contains("queue", ignoreCase = true) == true,
              onCheckedChange = onPersistentQueueChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Skip to next if track fails",
              description = "Move forward automatically when a song cannot play",
              checked = autoSkipNextOnError,
              isHighlighted = activeHighlight?.contains("error", ignoreCase = true) == true,
              onCheckedChange = onAutoSkipNextOnErrorChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Stop playback when app is closed",
              description = "Stop audio when you swipe Cadence away from Recents",
              checked = stopOnTaskClear,
              onCheckedChange = onStopOnTaskClearChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Pause when muted",
              description = "Pause playback if media volume reaches zero",
              checked = pauseOnMute,
              onCheckedChange = onPauseOnMuteChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Resume on Bluetooth connect",
              description = "Continue playing when headphones or speakers connect",
              checked = resumeOnBluetooth,
              onCheckedChange = onResumeOnBluetoothChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Keep screen on in full player",
              description = "Prevent sleep while Now Playing is open",
              checked = keepScreenOn,
              onCheckedChange = onKeepScreenOnChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Save battery with hardware decoding",
              description =
                if (crossfadeEnabled) "Automatically paused while crossfade is active"
                else "Let your phone's audio chip decode music to save battery",
              checked = audioOffload,
              onCheckedChange = onAudioOffloadChange,
            )
            if (!BuildConfig.FLAVOR.contains("foss", ignoreCase = true)) {
              SettingsGroupDivider()
              SettingsSwitchRow(
                title = "Google Cast",
                description = "Show Cast button for speakers and TVs",
                checked = enableGoogleCast,
                onCheckedChange = onEnableGoogleCastChange,
              )
            }
          }
        }
      }
    }

    item(key = "haptics_group") {
      SettingsGroupCard(title = "Haptics") {
        SettingsSwitchRow(
          title = "Vibration feedback",
          description = "Subtle tactile ticks for taps, swipes & sliders",
          checked = enableHaptics,
          isHighlighted = activeHighlight?.contains("Haptic", ignoreCase = true) == true,
          onCheckedChange = onEnableHapticsChange,
        )
        if (enableHaptics) {
          SettingsGroupDivider()
          SettingsNavRow(
            icon = Icons.Outlined.Vibration,
            title = "Strength & feedback types",
            subtitle = "Adjust intensity for clicks, long-press & sliders",
            onClick = { navController.navigate("settings/appearance/haptics") },
          )
        }
      }
    }

    item(key = "advanced_audio") {
      SettingsGroupCard(title = "Equalizer & sound effects") {
        SettingsNavRow(
          icon = Icons.Outlined.GraphicEq,
          title = "Equalizer",
          subtitle = "Tune frequencies, bass & presets",
          isHighlighted = activeHighlight?.contains("Equalizer", ignoreCase = true) == true,
          onClick = { navController.navigate("settings/equalizer") },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Equalizer,
          title = "Sound effects & reverb",
          subtitle = "Room reverb, stereo width & 8D orbit",
          onClick = { navController.navigate("settings/audio_lab") },
        )
      }
    }
  }
}
