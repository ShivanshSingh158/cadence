/*
 * Cadence Music (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Adapted from Vivi Music (vivimusic Project (C) 2026, GPL-3.0)
 * https://github.com/vivizzz007/vivi-music
 */

package echo.music.iad1tya.spotify

import android.content.Context
import androidx.datastore.preferences.core.edit
import echo.music.iad1tya.constants.RecommendationSource
import echo.music.iad1tya.constants.RecommendationSourceKey
import echo.music.iad1tya.constants.SpotifyAccessTokenExpiresAtKey
import echo.music.iad1tya.constants.SpotifyAccessTokenKey
import echo.music.iad1tya.constants.SpotifyAccountAvatarUrlKey
import echo.music.iad1tya.constants.SpotifyAccountNameKey
import echo.music.iad1tya.constants.SpotifyNeedsReauthKey
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.constants.SpotifySpKeyKey
import echo.music.iad1tya.spotify.models.SpotifySession
import echo.music.iad1tya.utils.clearSpotifyWebAuthCookies
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.reportException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Manages Spotify authentication session state, persistence, and token refreshes.
 *
 * Preserves Cadence Music's individual DataStore preference keys so all downstream settings, library
 * observers, and playback components continue working without disruption.
 */
object SpotifySessionManager {
  private const val TOKEN_EXPIRY_GRACE_MS = 60_000L
  private val refreshMutex = Mutex()

  suspend fun getSession(context: Context): SpotifySession? =
    withContext(Dispatchers.IO) {
      val prefs = context.dataStore.data.first()
      val spDc = prefs[SpotifySpDcKey].orEmpty()
      if (spDc.isBlank()) return@withContext null

      SpotifySession(
        spDc = spDc,
        spKey = prefs[SpotifySpKeyKey],
        accessToken = prefs[SpotifyAccessTokenKey],
        expiresAt = prefs[SpotifyAccessTokenExpiresAtKey] ?: 0L,
        accountName = prefs[SpotifyAccountNameKey],
        accountAvatarUrl = prefs[SpotifyAccountAvatarUrlKey],
      )
    }

  suspend fun saveSession(
    context: Context,
    session: SpotifySession,
  ) =
    withContext(Dispatchers.IO) {
      context.dataStore.edit { prefs ->
        prefs[SpotifySpDcKey] = session.spDc
        if (!session.spKey.isNullOrBlank()) {
          prefs[SpotifySpKeyKey] = session.spKey
        } else {
          prefs.remove(SpotifySpKeyKey)
        }
        if (!session.accessToken.isNullOrBlank()) {
          prefs[SpotifyAccessTokenKey] = session.accessToken
          prefs[SpotifyAccessTokenExpiresAtKey] = session.expiresAt
        }
        if (!session.accountName.isNullOrBlank()) {
          prefs[SpotifyAccountNameKey] = session.accountName
        }
        if (!session.accountAvatarUrl.isNullOrBlank()) {
          prefs[SpotifyAccountAvatarUrlKey] = session.accountAvatarUrl
        }
        if (session.spDc.isNotBlank()) {
          prefs[RecommendationSourceKey] = RecommendationSource.SPOTIFY.name
          prefs[SpotifyNeedsReauthKey] = false
        }
      }
      com.music.echo.spotify.SpotifyRecommendationDiagnostics.updateAuthHealth(
        if (session.spDc.isNotBlank()) com.music.echo.spotify.SpotifyAuthHealth.CONNECTED
        else com.music.echo.spotify.SpotifyAuthHealth.DISCONNECTED,
      )
    }

    suspend fun clearSession(
      context: Context,
      markNeedsReauth: Boolean = false,
      removeSyncedMirrors: Boolean = false,
      database: echo.music.iad1tya.db.MusicDatabase? = null,
    ) =
    withContext(Dispatchers.IO) {
      val previousOwner = SpotifyAccountScope.activeOwnerKey(context)
      context.dataStore.edit { prefs ->
        prefs.remove(SpotifySpDcKey)
        prefs.remove(SpotifySpKeyKey)
        prefs.remove(SpotifyAccessTokenKey)
        prefs.remove(SpotifyAccessTokenExpiresAtKey)
        prefs.remove(SpotifyAccountNameKey)
        prefs.remove(SpotifyAccountAvatarUrlKey)
        prefs[RecommendationSourceKey] = RecommendationSource.YOUTUBE.name
        prefs[SpotifyNeedsReauthKey] = markNeedsReauth
        // Do NOT reset HasSkippedAuthGateKey on a 401 expiry — show a calm banner instead of
        // hijacking the user away from playback with popUpTo(0).
        if (!markNeedsReauth) {
          val hasYt =
            "SAPISID" in
              com.music.innertube.utils.parseCookieString(
                prefs[echo.music.iad1tya.constants.InnerTubeCookieKey].orEmpty(),
              )
          if (!hasYt) {
            prefs[echo.music.iad1tya.constants.HasSkippedAuthGateKey] = false
            prefs[echo.music.iad1tya.constants.SpotifyPromptLastDismissedAtMsKey] = 0L
          }
        }
      }
      Spotify.accessToken = null
      if (removeSyncedMirrors && database != null) {
        runCatching { SpotifyAccountScope.clearSyncedMirrors(context, database) }
        SpotifyAccountScope.clearAccountPrefs(context, previousOwner)
        SpotifyAccountScope.setActiveOwnerKey(context, "")
        com.music.echo.spotify.SpotifyPlaylistCache.clearAll(context)
      }
      if (!markNeedsReauth) {
        com.music.echo.spotify.SpotifyTwoWaySyncManager.clearPendingRetries(context)
      }
      com.music.echo.spotify.SpotifyQuickTilesCache.clearAll(context)
      com.music.echo.spotify.SpotifyHomeSectionsCache.clearAll(context)
      runCatching { com.music.echo.spotify.SpotifyTasteCache(context).clearAll() }
      runCatching { SpotifyBrowseRepository(context).clearAllCaches() }
      com.music.echo.spotify.SpotifyRecommendationDiagnostics.updateAuthHealth(
        if (markNeedsReauth) com.music.echo.spotify.SpotifyAuthHealth.NEEDS_REAUTH
        else com.music.echo.spotify.SpotifyAuthHealth.DISCONNECTED,
      )
      withContext(Dispatchers.Main) {
        clearSpotifyWebAuthCookies()
      }
    }

  /**
   * Retrieves an active, non-expired access token. If the cached token is expired or missing,
   * automatically refreshes it using the persisted `sp_dc` cookie with single-flight protection.
   */
  suspend fun getValidAccessToken(context: Context): String? =
    withContext(Dispatchers.IO) {
      val session = getSession(context) ?: run {
        com.music.echo.spotify.SpotifyRecommendationDiagnostics.updateAuthHealth(
          com.music.echo.spotify.SpotifyAuthHealth.DISCONNECTED,
        )
        return@withContext null
      }

      if (
        !session.accessToken.isNullOrBlank() &&
          session.expiresAt > System.currentTimeMillis() + TOKEN_EXPIRY_GRACE_MS
      ) {
        Spotify.accessToken = session.accessToken
        com.music.echo.spotify.SpotifyRecommendationDiagnostics.updateAuthHealth(
          com.music.echo.spotify.SpotifyAuthHealth.CONNECTED,
        )
        return@withContext session.accessToken
      }

      forceRefreshAccessToken(context, previousToken = session.accessToken)
    }

  /**
   * Single-flight token refresh guarded by [refreshMutex]. If another coroutine already refreshed
   * the token after [previousToken], returns the fresh token without making a duplicate request.
   */
  suspend fun forceRefreshAccessToken(
    context: Context,
    previousToken: String? = Spotify.accessToken,
  ): String? =
    withContext(Dispatchers.IO) {
      refreshMutex.withLock {
        val session = getSession(context) ?: return@withLock null
        if (
          !session.accessToken.isNullOrBlank() &&
            session.accessToken != previousToken &&
            session.expiresAt > System.currentTimeMillis() + TOKEN_EXPIRY_GRACE_MS
        ) {
          Spotify.accessToken = session.accessToken
          return@withLock session.accessToken
        }

        try {
          val token = SpotifyAuth.fetchAccessToken(session.spDc, session.spKey.orEmpty()).getOrThrow()
          Spotify.accessToken = token.accessToken

          context.dataStore.edit { prefs ->
            prefs[SpotifyAccessTokenKey] = token.accessToken
            prefs[SpotifyAccessTokenExpiresAtKey] = token.accessTokenExpirationTimestampMs
            prefs[SpotifyNeedsReauthKey] = false
          }
          com.music.echo.spotify.SpotifyRecommendationDiagnostics.updateAuthHealth(
            com.music.echo.spotify.SpotifyAuthHealth.REFRESHED,
          )
          return@withLock token.accessToken
        } catch (e: Exception) {
          Timber.e(e, "Failed to refresh Spotify access token")
          val spEx = e as? Spotify.SpotifyException
          if (spEx?.statusCode == 401) {
            com.music.echo.spotify.SpotifyRecommendationDiagnostics.updateAuthHealth(
              com.music.echo.spotify.SpotifyAuthHealth.NEEDS_REAUTH,
            )
            // Only wipe persisted sp_dc session when Spotify confirmed the cookie itself is invalid
            // (not when TOTP nuance refresh failed due to a Gist hiccup/rotation).
            if (spEx.isConfirmedInvalidSession) {
              clearSession(context, markNeedsReauth = true)
            }
          }
          return@withLock null
        }
      }
    }
}
