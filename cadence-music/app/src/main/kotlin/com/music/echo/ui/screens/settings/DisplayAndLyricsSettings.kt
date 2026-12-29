package echo.music.iad1tya.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import echo.music.iad1tya.constants.AlbumCanvasEnabledKey
import echo.music.iad1tya.constants.AutoTranslateKey
import echo.music.iad1tya.constants.CanvasThumbnailAnimationKey
import echo.music.iad1tya.constants.DarkModeKey
import echo.music.iad1tya.constants.LyricsClickKey
import echo.music.iad1tya.constants.LyricsRomanizeAsMainKey
import echo.music.iad1tya.constants.LyricsRomanizeHindiKey
import echo.music.iad1tya.constants.LyricsRomanizeJapaneseKey
import echo.music.iad1tya.constants.LyricsRomanizeKoreanKey
import echo.music.iad1tya.constants.LyricsRomanizeChineseKey
import echo.music.iad1tya.constants.LyricsRomanizePunjabiKey
import echo.music.iad1tya.constants.LyricsScrollKey
import echo.music.iad1tya.constants.PureBlackKey
import echo.music.iad1tya.constants.PureBlackMiniPlayerKey
import echo.music.iad1tya.constants.SwipeLyricsKey
import echo.music.iad1tya.constants.SwipeSensitivityKey
import echo.music.iad1tya.constants.SwipeThumbnailKey
import echo.music.iad1tya.constants.SwipeToSongKey
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.roundToInt

/**
 * Clean Appearance & display screen backed by [CadenceTokens] & [CadenceSettingsScaffold].
 * Fixes:
 * - Wires Auto-translate lyrics to the REAL [AutoTranslateKey] (retired dead TranslateLyricsKey)
 * - Unifies Dark mode selector (Follow system / Light / Dark / Pure black OLED)
 * - Adds Home screen widget & AI translation setup links
 * - Supports scroll-to-highlight search jumps via [highlightKey]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplayAndLyricsSettings(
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
            "App theme" to 0,
            "Pure black" to 0,
            "Looping Canvas" to 1,
            "Home screen widget" to 1,
            "Gestures" to 2,
            "Swipe" to 2,
            "Auto-scroll" to 3,
            "Tap lyric" to 3,
            "Auto-translate" to 3,
            "Romanize" to 3,
            "Translation provider" to 3,
          )
        },
    )

  val (darkMode, onDarkModeChange) =
    rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.ON)
  val (pureBlack, onPureBlackChange) =
    rememberPreference(PureBlackKey, defaultValue = true)
  val (_, onPureBlackMiniChange) =
    rememberPreference(PureBlackMiniPlayerKey, defaultValue = false)
  val (canvasEnabled, onCanvasEnabledChange) =
    rememberPreference(CanvasThumbnailAnimationKey, defaultValue = true)
  val (albumCanvasEnabled, onAlbumCanvasEnabledChange) =
    rememberPreference(AlbumCanvasEnabledKey, defaultValue = false)
  val (swipeThumbnail, onSwipeThumbnailChange) =
    rememberPreference(SwipeThumbnailKey, defaultValue = true)
  val (swipeSensitivity, onSwipeSensitivityChange) =
    rememberPreference(SwipeSensitivityKey, defaultValue = 0.73f)
  val (swipeLyrics, onSwipeLyricsChange) =
    rememberPreference(SwipeLyricsKey, defaultValue = false)
  val (swipeToSong, onSwipeToSongChange) =
    rememberPreference(SwipeToSongKey, defaultValue = true)
  var showGestures by rememberSaveable {
    mutableStateOf(highlightKey?.contains("swipe", ignoreCase = true) == true)
  }

  val (lyricsClickToSeek, onLyricsClickToSeekChange) =
    rememberPreference(LyricsClickKey, defaultValue = true)
  val (lyricsAutoScroll, onLyricsAutoScrollChange) =
    rememberPreference(LyricsScrollKey, defaultValue = true)
  val (autoTranslate, onAutoTranslateChange) =
    rememberPreference(AutoTranslateKey, defaultValue = false)
  val (romanizeHindi, onRomanizeHindiChange) =
    rememberPreference(LyricsRomanizeHindiKey, defaultValue = true)
  val (romanizePunjabi, onRomanizePunjabiChange) =
    rememberPreference(LyricsRomanizePunjabiKey, defaultValue = true)
  val (romanizeJapanese, onRomanizeJapaneseChange) =
    rememberPreference(LyricsRomanizeJapaneseKey, defaultValue = true)
  val (romanizeKorean, onRomanizeKoreanChange) =
    rememberPreference(LyricsRomanizeKoreanKey, defaultValue = true)
  val (romanizeChinese, onRomanizeChineseChange) =
    rememberPreference(LyricsRomanizeChineseKey, defaultValue = true)
  val (romanizeAsMain, onRomanizeAsMainChange) =
    rememberPreference(LyricsRomanizeAsMainKey, defaultValue = false)
  var showRomanization by rememberSaveable {
    mutableStateOf(highlightKey?.contains("romaniz", ignoreCase = true) == true)
  }

  CadenceSettingsScaffold(
    title = "Appearance & display",
    navController = navController,
    listState = listState,
  ) {
    item(key = "theme_group") {
      SettingsGroupCard(title = "Theme") {
        SettingsRadioRow(
          label = "Follow system",
          description = "Match your phone's light or dark theme",
          selected = darkMode == DarkMode.AUTO,
          onClick = {
            onDarkModeChange(DarkMode.AUTO)
            onPureBlackChange(false)
            onPureBlackMiniChange(false)
          },
        )
        SettingsGroupDivider()
        SettingsRadioRow(
          label = "Light",
          selected = darkMode == DarkMode.OFF,
          onClick = {
            onDarkModeChange(DarkMode.OFF)
            onPureBlackChange(false)
            onPureBlackMiniChange(false)
          },
        )
        SettingsGroupDivider()
        SettingsRadioRow(
          label = "Dark",
          description = "Charcoal dark surfaces",
          selected = darkMode == DarkMode.ON && !pureBlack,
          onClick = {
            onDarkModeChange(DarkMode.ON)
            onPureBlackChange(false)
            onPureBlackMiniChange(false)
          },
        )
        SettingsGroupDivider()
        SettingsRadioRow(
          label = "Pure black (OLED)",
          description = "True #000000 backgrounds for deeper contrast",
          selected = darkMode == DarkMode.ON && pureBlack,
          onClick = {
            onDarkModeChange(DarkMode.ON)
            onPureBlackChange(true)
            onPureBlackMiniChange(true)
          },
        )
        SettingsGroupDivider()
        SettingsNavRow(
          icon = Icons.Outlined.Palette,
          title = "More colors & styles",
          subtitle = "Monochrome, Nothing & custom accent color",
          onClick = { navController.navigate("settings/appearance/theme") },
        )
      }
    }

    item(key = "now_playing_group") {
      SettingsGroupCard(title = "Now Playing & widget") {
        SettingsSwitchRow(
          title = "Looping Canvas artwork",
          description = "Show short looping visuals on Now Playing when available",
          checked = canvasEnabled,
          isHighlighted = activeHighlight?.contains("Canvas", ignoreCase = true) == true,
          onCheckedChange = onCanvasEnabledChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Album header Canvas",
          description = "Show looping artwork on supported album pages",
          checked = albumCanvasEnabled,
          onCheckedChange = onAlbumCanvasEnabledChange,
        )
        SettingsGroupDivider()
        SettingsNavRow(
          icon = Icons.Outlined.Widgets,
          title = "Home screen widget",
          subtitle = "Theme style, tile labels & tap behavior",
          isHighlighted = activeHighlight?.contains("widget", ignoreCase = true) == true,
          onClick = { navController.navigate("settings/widget") },
        )
      }
    }

    item(key = "gestures_group") {
      SettingsGroupCard(title = "Gestures") {
        SettingsNavRow(
          icon = if (showGestures) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
          title = "Swipe controls",
          subtitle =
            if (showGestures) "Tap to collapse"
            else "Skip tracks, swipe sensitivity & song row swipes",
          showChevron = false,
          onClick = { showGestures = !showGestures },
        )
        AnimatedVisibility(visible = showGestures) {
          Column {
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Swipe artwork to skip",
              description = "Swipe left or right on cover art or the mini player",
              checked = swipeThumbnail,
              onCheckedChange = onSwipeThumbnailChange,
            )
            SettingsGroupDivider()
            SettingsSliderRow(
              title = "Swipe sensitivity",
              description = "How light or firm a swipe needs to be to change songs",
              value = swipeSensitivity,
              valueRange = 0f..1f,
              leftLabel = "Firmer",
              rightLabel = "Lighter",
              valueBadgeProvider = { "${(it * 100f).roundToInt()}%" },
              onValueChangeFinished = onSwipeSensitivityChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Swipe lyrics title to skip",
              description = "Swipe the song title while reading lyrics",
              checked = swipeLyrics,
              onCheckedChange = onSwipeLyricsChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Swipe songs to queue or save",
              description = "Swipe right to queue and left to save in lists",
              checked = swipeToSong,
              onCheckedChange = onSwipeToSongChange,
            )
          }
        }
      }
    }

    item(key = "lyrics_group") {
      SettingsGroupCard(title = "Lyrics & read-along") {
        SettingsSwitchRow(
          title = "Auto-scroll synced lyrics",
          description = "Follow the current line automatically",
          checked = lyricsAutoScroll,
          isHighlighted = activeHighlight?.contains("Auto-scroll", ignoreCase = true) == true,
          onCheckedChange = onLyricsAutoScrollChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Tap lyric line to seek",
          description = "Jump straight to any line you tap",
          checked = lyricsClickToSeek,
          isHighlighted = activeHighlight?.contains("Tap lyric", ignoreCase = true) == true,
          onCheckedChange = onLyricsClickToSeekChange,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = "Auto-translate lyrics",
          description = "Translate lyrics automatically using your configured provider",
          checked = autoTranslate,
          isHighlighted = activeHighlight?.contains("translate", ignoreCase = true) == true,
          onCheckedChange = onAutoTranslateChange,
        )
        SettingsGroupDivider()
        SettingsNavRow(
          icon = Icons.Outlined.AutoAwesome,
          title = "Translation provider & API key",
          subtitle = "Configure OpenRouter, DeepL, Gemini or target language",
          isHighlighted = activeHighlight?.contains("Translation", ignoreCase = true) == true,
          onClick = { navController.navigate("settings/ai") },
        )
        SettingsGroupDivider()
        SettingsNavRow(
          icon = if (showRomanization) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
          title = "Romanization languages",
          subtitle =
            if (showRomanization) "Tap to collapse"
            else "Hindi, Punjabi, Japanese, Korean & Chinese",
          showChevron = false,
          onClick = { showRomanization = !showRomanization },
        )
        AnimatedVisibility(visible = showRomanization) {
          Column {
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Hindi (Devanagari)",
              checked = romanizeHindi,
              onCheckedChange = onRomanizeHindiChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Punjabi (Gurmukhi)",
              checked = romanizePunjabi,
              onCheckedChange = onRomanizePunjabiChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Japanese",
              checked = romanizeJapanese,
              onCheckedChange = onRomanizeJapaneseChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Korean",
              checked = romanizeKorean,
              onCheckedChange = onRomanizeKoreanChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Chinese",
              checked = romanizeChinese,
              onCheckedChange = onRomanizeChineseChange,
            )
            SettingsGroupDivider()
            SettingsSwitchRow(
              title = "Show romanization as main line",
              description = "Display Latin script above the original script",
              checked = romanizeAsMain,
              onCheckedChange = onRomanizeAsMainChange,
            )
          }
        }
      }
    }
  }
}
