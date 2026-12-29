package echo.music.iad1tya.echomusic.updater

import androidx.compose.ui.graphics.Color

/**
 * Single source of truth for outbound Cadence Music website & release URLs.
 * Note: AndroidManifest.xml retains cadence-share.vercel.app for legacy incoming links.
 */
object CadenceLinks {
  const val WEBSITE = "https://cadenceplay.vercel.app"
  const val API_VERSION = "$WEBSITE/api/version"
  const val API_CONFIG = "$WEBSITE/api/config"
  const val API_REPORT = "$WEBSITE/api/report"
  const val DOWNLOAD_HUB = "$WEBSITE/download"
  const val DOWNLOAD_DIRECT = "$WEBSITE/download?direct=1"
  const val CHANGELOG = "$WEBSITE/changelog"
  const val VERIFY = "$WEBSITE/verify"
  const val GITHUB_RELEASES = "https://github.com/ShivanshSingh158/cadence/releases"
  const val GITHUB_ISSUES = "https://github.com/ShivanshSingh158/cadence/issues"
}

/**
 * Unified Charcoal + Green palette matching Theme.kt and CadenceTokens.
 */
object CadenceBrandPalette {
  val ObsidianBase = Color(0xFF121212)
  val SurfaceStrong = Color(0xFF181818)
  val SurfaceElevated = Color(0xFF242424)
  val Hairline = Color(0xFF2A2A2A)
  val HairlineStrong = Color(0xFF3E3E3E)
  val Violet = Color(0xFF1DB954)
  val Lavender = Color(0xFFB3B3B3)
  val Mint = Color(0xFF1ED760)
  val OnMint = Color(0xFF000000)
  val TextPrimary = Color(0xFFFFFFFF)
  val TextMuted = Color(0xFFB3B3B3)
}
