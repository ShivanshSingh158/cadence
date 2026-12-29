package echo.music.iad1tya.spotify

import android.content.Context
import androidx.core.content.edit
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.ui.screens.library.LibraryClassifier
import java.security.MessageDigest
import kotlinx.coroutines.flow.firstOrNull

/**
 * Account-scoped storage helper for Spotify Library mirrors (`SP_*`, `SP_ALB_*`, `SP_ART_*`)
 * and `spotify_saved_playlists.xml`. Prevents Account A's playlists or `unsaved_ids` from
 * ever bleeding into or hiding items from Account B while migrating legacy unscoped sets cleanly.
 */
object SpotifyAccountScope {
  const val SAVED_PREFS = "spotify_saved_playlists"
  const val META_PREFS = "spotify_library_meta"
  private const val KEY_OWNER_ACCOUNT = "owner_account_key"
  private const val KEY_LEGACY_IDS = "ids"
  private const val KEY_LEGACY_UNSAVED = "unsaved_ids"

  fun accountKeyFor(spDc: String): String {
    val clean = spDc.trim()
    if (clean.isEmpty()) return ""
    val bytes = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray(Charsets.UTF_8))
    return bytes.take(8).joinToString("") { "%02x".format(it) }
  }

  private fun idsKey(accountKey: String): String =
    if (accountKey.isBlank()) KEY_LEGACY_IDS else "ids_$accountKey"

  private fun unsavedKey(accountKey: String): String =
    if (accountKey.isBlank()) KEY_LEGACY_UNSAVED else "unsaved_ids_$accountKey"

  fun activeOwnerKey(context: Context): String =
    context.applicationContext
      .getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
      .getString(KEY_OWNER_ACCOUNT, "")
      .orEmpty()

  fun setActiveOwnerKey(context: Context, key: String) {
    context.applicationContext
      .getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
      .edit { putString(KEY_OWNER_ACCOUNT, key) }
  }

  /**
   * Migrates legacy unscoped `ids` / `unsaved_ids` into the first signed-in account's scoped
   * keys once so existing users lose zero saved playlists on upgrade.
   */
  fun migrateLegacyPrefsIfNeeded(context: Context, accountKey: String) {
    if (accountKey.isBlank()) return
    val prefs = context.applicationContext.getSharedPreferences(SAVED_PREFS, Context.MODE_PRIVATE)
    val scopedIdsKey = idsKey(accountKey)
    val scopedUnsavedKey = unsavedKey(accountKey)
    val hasLegacyIds = prefs.contains(KEY_LEGACY_IDS)
    val hasLegacyUnsaved = prefs.contains(KEY_LEGACY_UNSAVED)
    if (!hasLegacyIds && !hasLegacyUnsaved) return
    val owner = activeOwnerKey(context)
    if (owner.isNotBlank() && owner != accountKey) return
    prefs.edit {
      if (hasLegacyIds && !prefs.contains(scopedIdsKey)) {
        putStringSet(scopedIdsKey, prefs.getStringSet(KEY_LEGACY_IDS, emptySet()).orEmpty().toSet())
      }
      if (hasLegacyUnsaved && !prefs.contains(scopedUnsavedKey)) {
        putStringSet(
          scopedUnsavedKey,
          prefs.getStringSet(KEY_LEGACY_UNSAVED, emptySet()).orEmpty().toSet(),
        )
      }
      remove(KEY_LEGACY_IDS)
      remove(KEY_LEGACY_UNSAVED)
    }
    setActiveOwnerKey(context, accountKey)
  }

  fun readSavedIds(context: Context, accountKey: String = activeOwnerKey(context)): Set<String> {
    val prefs = context.applicationContext.getSharedPreferences(SAVED_PREFS, Context.MODE_PRIVATE)
    return if (accountKey.isBlank()) {
      prefs.getStringSet(KEY_LEGACY_IDS, emptySet()).orEmpty().toSet()
    } else {
      prefs.getStringSet(idsKey(accountKey), emptySet()).orEmpty().toSet()
    }
  }

  fun readUnsavedIds(context: Context, accountKey: String = activeOwnerKey(context)): Set<String> {
    val prefs = context.applicationContext.getSharedPreferences(SAVED_PREFS, Context.MODE_PRIVATE)
    return if (accountKey.isBlank()) {
      prefs.getStringSet(KEY_LEGACY_UNSAVED, emptySet()).orEmpty().toSet()
    } else {
      prefs.getStringSet(unsavedKey(accountKey), emptySet()).orEmpty().toSet()
    }
  }

  fun writeScopedSets(
    context: Context,
    accountKey: String,
    savedIds: Set<String>,
    unsavedIds: Set<String>,
  ) {
    val prefs = context.applicationContext.getSharedPreferences(SAVED_PREFS, Context.MODE_PRIVATE)
    prefs.edit {
      putStringSet(idsKey(accountKey), savedIds.toSet())
      putStringSet(unsavedKey(accountKey), unsavedIds.toSet())
    }
  }

  fun clearAccountPrefs(context: Context, accountKey: String) {
    val prefs = context.applicationContext.getSharedPreferences(SAVED_PREFS, Context.MODE_PRIVATE)
    prefs.edit {
      if (accountKey.isNotBlank()) {
        remove(idsKey(accountKey))
        remove(unsavedKey(accountKey))
      } else {
        remove(KEY_LEGACY_IDS)
        remove(KEY_LEGACY_UNSAVED)
      }
    }
  }

  /**
   * Removes synced Spotify mirror rows (`SP_*`, `SP_ALB_*`, `SP_ART_*`) from Room while leaving
   * every Owned Local playlist, YT Music item, podcast, and downloaded song completely untouched.
   */
  suspend fun clearSyncedMirrors(context: Context, database: MusicDatabase) {
    database.withTransaction {
      val playlists = database.playlistsByNameAsc().firstOrNull().orEmpty()
      playlists
        .filter { LibraryClassifier.isSpotifyPlaylist(it.playlist) }
        .forEach { pl ->
          echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
            context,
            "playlist:${pl.playlist.id}",
          )
          database.clearPlaylist(pl.playlist.id)
          database.delete(pl.playlist)
        }
      val albums = database.albumsLikedByNameAsc().firstOrNull().orEmpty()
      albums
        .filter { LibraryClassifier.isSpotifyAlbum(it.id) }
        .forEach { alb ->
          database.update(alb.album.copy(bookmarkedAt = null))
        }
      val artists = database.artistsBookmarkedByNameAsc().firstOrNull().orEmpty()
      artists
        .filter { LibraryClassifier.isSpotifyArtist(it.id) }
        .forEach { art ->
          database.update(art.artist.copy(bookmarkedAt = null))
        }
    }
    val allPins = database.speedDialDao.getAll().firstOrNull().orEmpty()
    allPins
      .filter {
        it.id.startsWith(LibraryClassifier.SPOTIFY_PLAYLIST_PREFIX) ||
          it.id.startsWith(LibraryClassifier.SPOTIFY_PLAYLIST_LEGACY_PREFIX)
      }
      .forEach { database.speedDialDao.delete(it.id) }
    context.applicationContext
      .getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
      .edit { remove("liked_songs_count") }
  }
}
