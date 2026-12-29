package echo.music.iad1tya.ui.screens.settings

/**
 * Shared UI enums relocated out of the deleted legacy AppearanceSettings.kt
 * so existing callers across the app continue compiling with zero churn.
 */
enum class DarkMode {
  ON,
  OFF,
  AUTO,
}

enum class NavigationTab {
  HOME,
  SEARCH,
  LIBRARY,
}

enum class LyricsPosition {
  LEFT,
  CENTER,
  RIGHT,
}
