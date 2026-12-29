package echo.music.iad1tya.ui.screens.auth

const val SPOTIFY_REMINDER_COOLDOWN_MS = 6L * 60 * 60 * 1000L

const val CONNECT_ACCOUNTS_ROUTE = "connect_accounts"
const val CONNECT_ACCOUNTS_MODE_DUAL = "dual"
const val CONNECT_ACCOUNTS_MODE_SPOTIFY_SPOTLIGHT = "spotify_spotlight"

enum class AuthGateDestination {
  NONE,
  DUAL_LOGIN_HUB,
  SPOTIFY_SPOTLIGHT,
}

/**
 * Pure decision helper for cold-start and warm-resume auth gating.
 *
 * Rules:
 * - Never block forced updates, deep links/widgets/share intents, or already Spotify-connected users.
 * - On fresh install, update with zero accounts, or after logging out of both services, open the
 *   dual Login Hub (Spotify primary + YouTube Music + Skip for now).
 * - If Spotify is not connected (e.g. YouTube Music only, or user previously skipped), show the
 *   Spotify Spotlight screen ONLY when music is not actively playing AND both:
 *   1) 6+ hours have elapsed since the prompt was last dismissed (or never dismissed), AND
 *   2) the app had a real 6+ hour background/sleep gap (or this is the first cold start with no
 *      recorded background timestamp yet).
 */
fun resolveAuthGateDestination(
  isYtSignedIn: Boolean,
  isSpotifyConnected: Boolean,
  hasSkippedAuthGate: Boolean,
  lastPromptDismissedAtMs: Long,
  lastBackgroundedAtMs: Long,
  nowMs: Long,
  launchedFromExternalIntent: Boolean,
  isEffectivelyPlaying: Boolean,
  isForcedUpdateActive: Boolean,
  isColdStart: Boolean,
): AuthGateDestination {
  if (isForcedUpdateActive || launchedFromExternalIntent || isSpotifyConnected) {
    return AuthGateDestination.NONE
  }
  if (!isYtSignedIn && !hasSkippedAuthGate) {
    return AuthGateDestination.DUAL_LOGIN_HUB
  }
  if (isEffectivelyPlaying) {
    return AuthGateDestination.NONE
  }
  val cooldownElapsed =
    lastPromptDismissedAtMs == 0L || (nowMs - lastPromptDismissedAtMs) >= SPOTIFY_REMINDER_COOLDOWN_MS
  val realBreakElapsed =
    (isColdStart && lastBackgroundedAtMs == 0L) ||
      (lastBackgroundedAtMs > 0L && (nowMs - lastBackgroundedAtMs) >= SPOTIFY_REMINDER_COOLDOWN_MS)
  return if (cooldownElapsed && realBreakElapsed) {
    AuthGateDestination.SPOTIFY_SPOTLIGHT
  } else {
    AuthGateDestination.NONE
  }
}

/**
 * Pure decision helper for the dismissible Connect Spotify banner shared by Home & Library.
 */
fun shouldShowConnectSpotifyBanner(
  isSpotifyConnected: Boolean,
  lastBannerDismissedAtMs: Long,
  nowMs: Long,
): Boolean =
  !isSpotifyConnected &&
    (lastBannerDismissedAtMs == 0L ||
      (nowMs - lastBannerDismissedAtMs) >= SPOTIFY_REMINDER_COOLDOWN_MS)

fun connectAccountsRoute(mode: String): String = "$CONNECT_ACCOUNTS_ROUTE?mode=$mode"
