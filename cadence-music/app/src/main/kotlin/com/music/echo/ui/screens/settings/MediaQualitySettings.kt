package echo.music.iad1tya.ui.screens.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.constants.AudioQualityCellularKey
import echo.music.iad1tya.constants.AudioQualityKey
import echo.music.iad1tya.constants.AudioQualityWifiKey
import echo.music.iad1tya.constants.AutoDownloadOnLikeKey
import echo.music.iad1tya.constants.DataSaverEnabledKey
import echo.music.iad1tya.constants.DownloadOnWifiOnlyKey
import echo.music.iad1tya.constants.DownloadWithMetadataKey
import echo.music.iad1tya.utils.YTPlayerUtils
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference

/**
 * Clean Streaming & Download Quality screen backed by [CadenceTokens] & [CadenceSettingsScaffold].
 * Fixes:
 * - Honest copy for "Best available" (FLAC only via add-ons/servers; YouTube streams Opus/AAC)
 * - Honest copy for "Auto" (switches to standard on mobile data; no fake bandwidth probing claim)
 * - Independent Wi-Fi and Mobile data selections matching fixed MusicService.getEffectiveAudioQuality()
 */
@Composable
fun MediaQualitySettings(
  navController: NavController,
) {
  val (dataSaverEnabled, onDataSaverEnabledChange) =
    rememberPreference(key = DataSaverEnabledKey, defaultValue = false)
  val (_, onAudioQualityChange) =
    rememberEnumPreference(AudioQualityKey, defaultValue = AudioQuality.AUTO)
  val (audioQualityWifi, onAudioQualityWifiChange) =
    rememberEnumPreference(AudioQualityWifiKey, defaultValue = AudioQuality.AUTO)
  val (audioQualityCellular, onAudioQualityCellularChange) =
    rememberEnumPreference(AudioQualityCellularKey, defaultValue = AudioQuality.AUTO)
  val (downloadOnWifiOnly, onDownloadOnWifiOnlyChange) =
    rememberPreference(DownloadOnWifiOnlyKey, defaultValue = true)
  val (autoDownloadOnLike, onAutoDownloadOnLikeChange) =
    rememberPreference(AutoDownloadOnLikeKey, defaultValue = false)
  val (downloadWithMetadata, onDownloadWithMetadataChange) =
    rememberPreference(DownloadWithMetadataKey, defaultValue = true)
  val ytPremiumStatus by YTPlayerUtils.ytPremiumStatus.collectAsStateWithLifecycle()

  val qualityOptions =
    listOf(
      Triple(AudioQuality.AUTO, "Automatic", "Standard on mobile data, higher on Wi-Fi"),
      Triple(AudioQuality.LOW, "Low", "~64 kbps · saves data"),
      Triple(AudioQuality.MEDIUM, "Normal", "~160 kbps · everyday clarity"),
      Triple(AudioQuality.HIGH, "High", "Highest YouTube stream · ~256 kbps"),
      Triple(
        AudioQuality.LOSSLESS,
        "Best available",
        "FLAC via audio servers/add-ons; YouTube uses Opus/AAC",
      ),
    )

  CadenceSettingsScaffold(
    title = "Media quality",
    navController = navController,
  ) {
    item(key = "banner") {
      SettingsInfoBanner(
        text =
          if (ytPremiumStatus == YTPlayerUtils.YtPremiumStatus.PREMIUM) {
            "Changes apply on the next song. YouTube Music Premium is active (up to ~256 kbps AAC/Opus)."
          } else {
            "Changes apply on the next song (cached or downloaded tracks play as saved)."
          },
      )
    }

    if (dataSaverEnabled) {
      item(key = "datasaver_notice") {
        SettingsInfoBanner("Data saver is on — streaming is locked to Low on both Wi-Fi and mobile data.")
      }
    }

    item(key = "wifi_quality") {
      SettingsGroupCard(title = "Wi-Fi streaming quality") {
        qualityOptions.forEachIndexed { idx, (value, label, desc) ->
          SettingsRadioRow(
            label = label,
            description = desc,
            selected = audioQualityWifi == value,
            enabled = !dataSaverEnabled,
            onClick = {
              onAudioQualityWifiChange(value)
              onAudioQualityChange(value)
            },
          )
          if (idx < qualityOptions.lastIndex) SettingsGroupDivider()
        }
      }
    }

    item(key = "cellular_quality") {
      SettingsGroupCard(title = "Mobile data streaming quality") {
        qualityOptions.forEachIndexed { idx, (value, label, desc) ->
          SettingsRadioRow(
            label = label,
            description = desc,
            selected = audioQualityCellular == value,
            enabled = !dataSaverEnabled,
            onClick = { onAudioQualityCellularChange(value) },
          )
          if (idx < qualityOptions.lastIndex) SettingsGroupDivider()
        }
      }
    }

    item(key = "downloads_group") {
      SettingsGroupCard(title = "Data saver & downloads") {
        SettingsSwitchRow(
          title = "Data saver mode",
          description = "Lock streaming to Low and pause animated visuals & preloading",
          checked = dataSaverEnabled,
          onCheckedChange = onDataSaverEnabledChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Download on Wi-Fi only",
          description = "Avoid using mobile data for offline downloads",
          checked = downloadOnWifiOnly,
          onCheckedChange = onDownloadOnWifiOnlyChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Auto-download liked songs",
          description = "Automatically save songs you like for offline listening",
          checked = autoDownloadOnLike,
          onCheckedChange = onAutoDownloadOnLikeChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Embed song details in downloads",
          description = "Save title, artist, album info, and lyrics with offline tracks",
          checked = downloadWithMetadata,
          onCheckedChange = onDownloadWithMetadataChange,
        )
      }
    }

    item(key = "sources_group") {
      SettingsGroupCard(title = "Audio sources") {
        SettingsNavRow(
          icon = Icons.Outlined.Dns,
          title = "Extra audio sources",
          subtitle = "JioSaavn fallback & optional custom audio servers",
          onClick = { navController.navigate("settings/audio_sources") },
        )
      }
    }
  }
}
