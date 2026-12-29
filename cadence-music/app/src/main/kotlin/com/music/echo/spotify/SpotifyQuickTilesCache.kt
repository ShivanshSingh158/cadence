package com.music.echo.spotify

import android.content.Context
import echo.music.iad1tya.spotify.models.SpotifyHomeFeed
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.ui.screens.home.HomeQuickTile
import echo.music.iad1tya.ui.screens.home.QuickTileSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.security.MessageDigest

/**
 * Persistent 30-minute cache for Spotify quick-resume tiles shown in the Home 2x4 grid.
 *
 * Scoped by `sha256(sp_dc).take(12)` so switching or disconnecting Spotify accounts never bleeds
 * tiles between users. Serves stale entries up to 7 days on cold start or offline.
 */
class SpotifyQuickTilesCache(context: Context) {

  @Serializable
  data class CachedTile(
    val id: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val isArtist: Boolean = false,
    val isPlaylist: Boolean = true,
  ) {
    fun toHomeQuickTile(): HomeQuickTile =
      HomeQuickTile(
        key = "tile_sp_$id",
        title = title,
        thumbnailUrl = thumbnailUrl,
        isArtist = isArtist,
        source = QuickTileSource.SPOTIFY,
        spotifyPlaylistId = if (isPlaylist) id else null,
      )
  }

  @Serializable
  data class Envelope(
    val accountKey: String,
    val updatedAtMs: Long,
    val tiles: List<CachedTile> = emptyList(),
  ) {
    fun isFresh(nowMs: Long = System.currentTimeMillis()): Boolean =
      echo.music.iad1tya.utils.AtomicFileWriter.withinWindow(nowMs, updatedAtMs, TTL_MS)

    fun isUsable(nowMs: Long = System.currentTimeMillis()): Boolean =
      tiles.isNotEmpty() &&
        echo.music.iad1tya.utils.AtomicFileWriter.withinWindow(nowMs, updatedAtMs, STALE_MAX_MS)
  }

  private val cacheDir: File =
    File(context.applicationContext.filesDir, "rec_cache").apply { mkdirs() }
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  fun accountKeyFor(spDc: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(spDc.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }.take(12)
  }

  fun read(accountKey: String): Envelope? =
    runCatching {
      val file = File(cacheDir, "spotify_quick_tiles_$accountKey.json")
      if (!file.isFile) return null
      json.decodeFromString<Envelope>(file.readText())
    }.onFailure { Timber.tag(TAG).w("Failed reading Spotify quick tiles cache: ${it.message}") }
      .getOrNull()

  fun writeFromHomeFeed(accountKey: String, feed: SpotifyHomeFeed): List<HomeQuickTile> {
    val priorityKeywords =
      listOf(
        "recently played",
        "jump back in",
        "made for",
        "daily mix",
        "discover weekly",
        "release radar",
        "daylist",
        "top mixes",
        "favorite artists",
        "recommended",
      )
    val skipKeywords = listOf("podcast", "episode", "audiobook", "show", "book")

    val extracted =
      feed.sections
        .filter { section ->
          val titleLower = section.title.orEmpty().lowercase()
          skipKeywords.none { kw -> titleLower.contains(kw) }
        }
        .sortedByDescending { section ->
          val titleLower = section.title.orEmpty().lowercase()
          val idx = priorityKeywords.indexOfFirst { kw -> titleLower.contains(kw) }
          if (idx >= 0) priorityKeywords.size - idx else 0
        }
        .flatMap { it.items }
        .mapNotNull { item ->
          when (item) {
            is SpotifyHomeFeedItem.Playlist ->
              CachedTile(
                id = item.id,
                title = item.name,
                thumbnailUrl = item.imageUrl,
                isArtist = false,
                isPlaylist = true,
              )
            else -> null
          }
        }
        .distinctBy { it.id }
        .take(8)

    if (extracted.isNotEmpty()) {
      runCatching {
        val target = File(cacheDir, "spotify_quick_tiles_$accountKey.json")
        echo.music.iad1tya.utils.AtomicFileWriter.writeText(
          target,
          json.encodeToString(
            Envelope(
              accountKey = accountKey,
              updatedAtMs = System.currentTimeMillis(),
              tiles = extracted,
            ),
          ),
        )
      }.onFailure { Timber.tag(TAG).w("Failed writing Spotify quick tiles cache: ${it.message}") }
    }

    return extracted.map { it.toHomeQuickTile() }
  }

  companion object {
    private const val TAG = "SpotifyQuickTilesCache"
    private const val TTL_MS = 30 * 60 * 1000L
    private const val STALE_MAX_MS = 7L * 24 * 60 * 60 * 1000L

    fun clearAll(context: Context) {
      runCatching {
        val dir = File(context.applicationContext.filesDir, "rec_cache")
        dir.listFiles()
          ?.filter { it.name.startsWith("spotify_quick_tiles_") }
          ?.forEach { it.delete() }
      }
    }
  }
}
