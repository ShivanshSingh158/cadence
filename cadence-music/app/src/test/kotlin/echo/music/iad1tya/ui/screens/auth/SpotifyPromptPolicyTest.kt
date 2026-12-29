package echo.music.iad1tya.ui.screens.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyPromptPolicyTest {
  private val sixHours = SPOTIFY_REMINDER_COOLDOWN_MS
  private val now = 1_000_000_000L

  @Test
  fun freshInstall_opensDualLoginHub() {
    val dest =
      resolveAuthGateDestination(
        isYtSignedIn = false,
        isSpotifyConnected = false,
        hasSkippedAuthGate = false,
        lastPromptDismissedAtMs = 0L,
        lastBackgroundedAtMs = 0L,
        nowMs = now,
        launchedFromExternalIntent = false,
        isEffectivelyPlaying = false,
        isForcedUpdateActive = false,
        isColdStart = true,
      )
    assertEquals(AuthGateDestination.DUAL_LOGIN_HUB, dest)
  }

  @Test
  fun updateWithYtOnly_firstColdStart_opensSpotifySpotlight() {
    val dest =
      resolveAuthGateDestination(
        isYtSignedIn = true,
        isSpotifyConnected = false,
        hasSkippedAuthGate = false,
        lastPromptDismissedAtMs = 0L,
        lastBackgroundedAtMs = 0L,
        nowMs = now,
        launchedFromExternalIntent = false,
        isEffectivelyPlaying = false,
        isForcedUpdateActive = false,
        isColdStart = true,
      )
    assertEquals(AuthGateDestination.SPOTIFY_SPOTLIGHT, dest)
  }

  @Test
  fun ytOnly_reopenedShortlyAfterDismiss_returnsNone() {
    val dest =
      resolveAuthGateDestination(
        isYtSignedIn = true,
        isSpotifyConnected = false,
        hasSkippedAuthGate = false,
        lastPromptDismissedAtMs = now - 10 * 60 * 1000L,
        lastBackgroundedAtMs = now - 10 * 60 * 1000L,
        nowMs = now,
        launchedFromExternalIntent = false,
        isEffectivelyPlaying = false,
        isForcedUpdateActive = false,
        isColdStart = true,
      )
    assertEquals(AuthGateDestination.NONE, dest)
  }

  @Test
  fun ytOnly_dismissedOver6HoursAgo_butBackgrounded5MinAgo_returnsNone() {
    val dest =
      resolveAuthGateDestination(
        isYtSignedIn = true,
        isSpotifyConnected = false,
        hasSkippedAuthGate = false,
        lastPromptDismissedAtMs = now - sixHours - 60_000L,
        lastBackgroundedAtMs = now - 5 * 60 * 1000L,
        nowMs = now,
        launchedFromExternalIntent = false,
        isEffectivelyPlaying = false,
        isForcedUpdateActive = false,
        isColdStart = true,
      )
    assertEquals(AuthGateDestination.NONE, dest)
  }

  @Test
  fun ytOnly_dismissedAndBackgroundedOver6Hours_notPlaying_opensSpotlight() {
    val dest =
      resolveAuthGateDestination(
        isYtSignedIn = true,
        isSpotifyConnected = false,
        hasSkippedAuthGate = false,
        lastPromptDismissedAtMs = now - sixHours - 1L,
        lastBackgroundedAtMs = now - sixHours - 1L,
        nowMs = now,
        launchedFromExternalIntent = false,
        isEffectivelyPlaying = false,
        isForcedUpdateActive = false,
        isColdStart = false,
      )
    assertEquals(AuthGateDestination.SPOTIFY_SPOTLIGHT, dest)
  }

  @Test
  fun ytOnly_6HoursElapsed_butMusicPlaying_neverInterrupts() {
    val dest =
      resolveAuthGateDestination(
        isYtSignedIn = true,
        isSpotifyConnected = false,
        hasSkippedAuthGate = false,
        lastPromptDismissedAtMs = now - sixHours - 1L,
        lastBackgroundedAtMs = now - sixHours - 1L,
        nowMs = now,
        launchedFromExternalIntent = false,
        isEffectivelyPlaying = true,
        isForcedUpdateActive = false,
        isColdStart = false,
      )
    assertEquals(AuthGateDestination.NONE, dest)
  }

  @Test
  fun spotifyConnected_alwaysReturnsNone() {
    val dest =
      resolveAuthGateDestination(
        isYtSignedIn = false,
        isSpotifyConnected = true,
        hasSkippedAuthGate = false,
        lastPromptDismissedAtMs = 0L,
        lastBackgroundedAtMs = 0L,
        nowMs = now,
        launchedFromExternalIntent = false,
        isEffectivelyPlaying = false,
        isForcedUpdateActive = false,
        isColdStart = true,
      )
    assertEquals(AuthGateDestination.NONE, dest)
  }

  @Test
  fun externalDeepLinkOrForcedUpdate_bypassesGate() {
    assertEquals(
      AuthGateDestination.NONE,
      resolveAuthGateDestination(
        isYtSignedIn = false,
        isSpotifyConnected = false,
        hasSkippedAuthGate = false,
        lastPromptDismissedAtMs = 0L,
        lastBackgroundedAtMs = 0L,
        nowMs = now,
        launchedFromExternalIntent = true,
        isEffectivelyPlaying = false,
        isForcedUpdateActive = false,
        isColdStart = true,
      ),
    )
    assertEquals(
      AuthGateDestination.NONE,
      resolveAuthGateDestination(
        isYtSignedIn = false,
        isSpotifyConnected = false,
        hasSkippedAuthGate = false,
        lastPromptDismissedAtMs = 0L,
        lastBackgroundedAtMs = 0L,
        nowMs = now,
        launchedFromExternalIntent = false,
        isEffectivelyPlaying = false,
        isForcedUpdateActive = true,
        isColdStart = true,
      ),
    )
  }

  @Test
  fun skippedZeroAuth_showsSpotlightOnlyAfter6HourBreak() {
    assertEquals(
      AuthGateDestination.NONE,
      resolveAuthGateDestination(
        isYtSignedIn = false,
        isSpotifyConnected = false,
        hasSkippedAuthGate = true,
        lastPromptDismissedAtMs = now - 30 * 60 * 1000L,
        lastBackgroundedAtMs = now - 30 * 60 * 1000L,
        nowMs = now,
        launchedFromExternalIntent = false,
        isEffectivelyPlaying = false,
        isForcedUpdateActive = false,
        isColdStart = true,
      ),
    )
    assertEquals(
      AuthGateDestination.SPOTIFY_SPOTLIGHT,
      resolveAuthGateDestination(
        isYtSignedIn = false,
        isSpotifyConnected = false,
        hasSkippedAuthGate = true,
        lastPromptDismissedAtMs = now - sixHours,
        lastBackgroundedAtMs = now - sixHours,
        nowMs = now,
        launchedFromExternalIntent = false,
        isEffectivelyPlaying = false,
        isForcedUpdateActive = false,
        isColdStart = true,
      ),
    )
  }

  @Test
  fun bannerVisibility_respectsSpotifyConnectionAnd6HourCooldown() {
    assertFalse(
      shouldShowConnectSpotifyBanner(
        isSpotifyConnected = true,
        lastBannerDismissedAtMs = 0L,
        nowMs = now,
      ),
    )
    assertTrue(
      shouldShowConnectSpotifyBanner(
        isSpotifyConnected = false,
        lastBannerDismissedAtMs = 0L,
        nowMs = now,
      ),
    )
    assertFalse(
      shouldShowConnectSpotifyBanner(
        isSpotifyConnected = false,
        lastBannerDismissedAtMs = now - sixHours + 1L,
        nowMs = now,
      ),
    )
    assertTrue(
      shouldShowConnectSpotifyBanner(
        isSpotifyConnected = false,
        lastBannerDismissedAtMs = now - sixHours,
        nowMs = now,
      ),
    )
  }
}
