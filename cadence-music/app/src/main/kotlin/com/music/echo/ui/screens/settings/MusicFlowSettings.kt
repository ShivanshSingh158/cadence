package echo.music.iad1tya.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.navigation.NavController
import echo.music.iad1tya.constants.AutoDownloadSavedEpisodesKey
import echo.music.iad1tya.constants.CanvasThumbnailAnimationKey
import echo.music.iad1tya.constants.MusicFlowAnimatedBackgroundKey
import echo.music.iad1tya.constants.MusicFlowAutoNextKey
import echo.music.iad1tya.constants.MusicFlowAutoplayKey
import echo.music.iad1tya.constants.MusicFlowCellularPrefetchKey
import echo.music.iad1tya.constants.MusicFlowEnabledKey
import echo.music.iad1tya.constants.MusicFlowHideRecentKey
import echo.music.iad1tya.constants.MusicFlowLyricsKey
import echo.music.iad1tya.constants.PodcastHidePlayedKey
import echo.music.iad1tya.constants.RecommendationSource
import echo.music.iad1tya.constants.RecommendationSourceKey
import echo.music.iad1tya.constants.ShowHomeCommunityKey
import echo.music.iad1tya.constants.ShowHomeHeroCarouselKey
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.podcast.PodcastFeedAutoplayController
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference

/**
 * Category 5: Podcasts & discovery (replaces bare MusicFlowSettings.kt).
 * Unifies Podcast preview autoplay, hide-played episodes, Home feed toggles,
 * Recommendation source, and For You (Music Flow) preferences on [CadenceSettingsScaffold].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicFlowSettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior? = null,
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val listState = rememberLazyListState()
  val activeHighlight =
    rememberSettingsHighlightPulse(
      highlightKey = highlightKey,
      listState = listState,
      keyToItemIndex =
        remember {
          mapOf(
            "autoplay" to 0,
            "preview" to 0,
            "Hide played" to 0,
            "Auto-download saved" to 0,
            "carousel" to 1,
            "community" to 1,
            "Recommendation" to 1,
            "For You" to 2,
          )
        },
    )

  val podcastPrefs =
    remember(context) { context.getSharedPreferences("cadence_podcast_prefs", Context.MODE_PRIVATE) }
  var previewAutoplayMode by remember {
    mutableIntStateOf(
      podcastPrefs.getInt("inline_autoplay_mode", PodcastFeedAutoplayController.AUTOPLAY_WIFI_ONLY),
    )
  }
  val (hidePlayed, onHidePlayedChange) =
    rememberPreference(PodcastHidePlayedKey, defaultValue = false)
  val (autoDownloadEpisodes, onAutoDownloadEpisodesChange) =
    rememberPreference(AutoDownloadSavedEpisodesKey, defaultValue = false)

  val (showHeroCarousel, onShowHeroCarouselChange) =
    rememberPreference(ShowHomeHeroCarouselKey, defaultValue = true)
  val (showHomeCommunity, onShowHomeCommunityChange) =
    rememberPreference(ShowHomeCommunityKey, defaultValue = false)
  val (recSource, onRecSourceChange) =
    rememberEnumPreference(RecommendationSourceKey, defaultValue = RecommendationSource.YOUTUBE)
  val (spotifyCookie) = rememberPreference(SpotifySpDcKey, defaultValue = "")

  val (flowEnabled, onFlowEnabledChange) = rememberPreference(MusicFlowEnabledKey, defaultValue = true)
  val (flowAutoplay, onFlowAutoplayChange) =
    rememberPreference(MusicFlowAutoplayKey, defaultValue = true)
  val (flowAutoNext, onFlowAutoNextChange) =
    rememberPreference(MusicFlowAutoNextKey, defaultValue = true)
  val (flowHideRecent, onFlowHideRecentChange) =
    rememberPreference(MusicFlowHideRecentKey, defaultValue = true)
  val (canvasDefault) = rememberPreference(CanvasThumbnailAnimationKey, defaultValue = false)
  val (flowAnimatedBg, onFlowAnimatedBgChange) =
    rememberPreference(MusicFlowAnimatedBackgroundKey, defaultValue = canvasDefault)
  val (flowLyrics, onFlowLyricsChange) = rememberPreference(MusicFlowLyricsKey, defaultValue = true)
  val (flowCellularPrefetch, onFlowCellularPrefetchChange) =
    rememberPreference(MusicFlowCellularPrefetchKey, defaultValue = true)

  CadenceSettingsScaffold(
    title = "Podcasts & discovery",
    navController = navController,
    listState = listState,
  ) {
    item(key = "podcasts_group") {
      SettingsGroupCard(title = "Podcasts") {
        SettingsRadioRow(
          label = "Video previews on Wi-Fi only",
          description = "Play muted inline previews when on Wi-Fi",
          selected = previewAutoplayMode == PodcastFeedAutoplayController.AUTOPLAY_WIFI_ONLY,
          onClick = {
            previewAutoplayMode = PodcastFeedAutoplayController.AUTOPLAY_WIFI_ONLY
            podcastPrefs.edit { putInt("inline_autoplay_mode", previewAutoplayMode) }
          },
        )
        SettingsGroupDivider()
        SettingsRadioRow(
          label = "Video previews always on",
          description = "Uses mobile data when not on Wi-Fi",
          selected = previewAutoplayMode == PodcastFeedAutoplayController.AUTOPLAY_ALWAYS,
          onClick = {
            previewAutoplayMode = PodcastFeedAutoplayController.AUTOPLAY_ALWAYS
            podcastPrefs.edit { putInt("inline_autoplay_mode", previewAutoplayMode) }
          },
        )
        SettingsGroupDivider()
        SettingsRadioRow(
          label = "Video previews off",
          selected = previewAutoplayMode == PodcastFeedAutoplayController.AUTOPLAY_OFF,
          onClick = {
            previewAutoplayMode = PodcastFeedAutoplayController.AUTOPLAY_OFF
            podcastPrefs.edit { putInt("inline_autoplay_mode", previewAutoplayMode) }
          },
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Hide played episodes",
          description = "Leave finished episodes out of show lists",
          checked = hidePlayed,
          isHighlighted = activeHighlight?.contains("played", ignoreCase = true) == true,
          onCheckedChange = onHidePlayedChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Auto-download saved episodes",
          description = "Download podcast episodes automatically when you save them",
          checked = autoDownloadEpisodes,
          onCheckedChange = onAutoDownloadEpisodesChange,
        )
      }
    }

    item(key = "home_feed_group") {
      SettingsGroupCard(title = "Home feed") {
        SettingsSwitchRow(
          title = "Featured carousel",
          description = "Show the large rotating hero section on Home",
          checked = showHeroCarousel,
          isHighlighted = activeHighlight?.contains("carousel", ignoreCase = true) == true,
          onCheckedChange = onShowHeroCarouselChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Community playlists",
          description = "Show playlists created by listeners on Home",
          checked = showHomeCommunity,
          isHighlighted = activeHighlight?.contains("community", ignoreCase = true) == true,
          onCheckedChange = onShowHomeCommunityChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Use Spotify for recommendations",
          description =
            if (spotifyCookie.isNotBlank()) "Off uses YouTube Music recommendations"
            else "Connect Spotify in Account first",
          checked = recSource == RecommendationSource.SPOTIFY && spotifyCookie.isNotBlank(),
          enabled = spotifyCookie.isNotBlank(),
          onCheckedChange = { useSpotify ->
            onRecSourceChange(if (useSpotify) RecommendationSource.SPOTIFY else RecommendationSource.YOUTUBE)
          },
        )
      }
    }

    item(key = "for_you_group") {
      SettingsGroupCard(title = "For You feed") {
        SettingsSwitchRow(
          title = "Show For You shortcut",
          description = "Add the For You discovery feed shortcut on Home",
          checked = flowEnabled,
          isHighlighted = activeHighlight?.contains("For You", ignoreCase = true) == true,
          onCheckedChange = onFlowEnabledChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Autoplay",
          description = "Start playing as soon as a song appears",
          checked = flowAutoplay,
          enabled = flowEnabled,
          onCheckedChange = onFlowAutoplayChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Auto-advance",
          description = "Move to the next song when one finishes",
          checked = flowAutoNext,
          enabled = flowEnabled,
          onCheckedChange = onFlowAutoNextChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Skip recently played",
          description = "Avoid showing songs you played recently",
          checked = flowHideRecent,
          enabled = flowEnabled,
          onCheckedChange = onFlowHideRecentChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Animated backgrounds",
          description = "Show looping artwork when available (off with Data saver)",
          checked = flowAnimatedBg,
          enabled = flowEnabled,
          onCheckedChange = onFlowAnimatedBgChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Lyric preview",
          description = "Show the current lyric line on each card",
          checked = flowLyrics,
          enabled = flowEnabled,
          onCheckedChange = onFlowLyricsChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Preload artwork on mobile data",
          description = "Only artwork and titles are preloaded, never audio",
          checked = flowCellularPrefetch,
          enabled = flowEnabled,
          onCheckedChange = onFlowCellularPrefetchChange,
        )
      }
    }
  }
}
