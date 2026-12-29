package com.music.echo.spotify

import android.content.Context
import echo.music.iad1tya.spotify.models.SpotifyTrack
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CachedSpotifyPlaylist(
  val playlistId: String,
  val title: String,
  val coverUrl: String? = null,
  val totalCount: Int = 0,
  val cachedAtMs: Long = System.currentTimeMillis(),
  val tracks: List<SpotifyTrack> = emptyList(),
)

/**
 * Lightweight on-device JSON cache for saved Spotify playlists so they stay browsable
 * even when Spotify is offline or unreachable, without polluting Room's YouTube song tables
 * or auto-downloading audio.
 */
object SpotifyPlaylistCache {
  private const val DIR_NAME = "spotify_saved_tracks"
  private const val MAX_CACHED_PLAYLISTS = 40
  private const val MAX_CACHE_BYTES = 20L * 1024L * 1024L
  private const val CACHE_TTL_MS = 14L * 24L * 60L * 60L * 1000L
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private fun cacheDir(context: Context): File =
    File(context.applicationContext.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

  private fun safeFile(context: Context, playlistId: String): File {
    val safeName = playlistId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    return File(cacheDir(context), "$safeName.json")
  }

  private fun pruneIfNeeded(dir: File, nowMs: Long) {
    runCatching {
      val files = dir.listFiles()?.filter { it.isFile } ?: return@runCatching
      val live = mutableListOf<File>()
      for (file in files) {
        if (!echo.music.iad1tya.utils.AtomicFileWriter.withinWindow(nowMs, file.lastModified(), CACHE_TTL_MS)) {
          file.delete()
        } else {
          live.add(file)
        }
      }
      var totalBytes = live.sumOf { it.length() }
      if (live.size <= MAX_CACHED_PLAYLISTS && totalBytes <= MAX_CACHE_BYTES) return@runCatching
      var remaining = live.size
      for (file in live.sortedBy { it.lastModified() }) {
        if (remaining <= MAX_CACHED_PLAYLISTS && totalBytes <= MAX_CACHE_BYTES) break
        val len = file.length()
        if (file.delete()) {
          remaining--
          totalBytes -= len
        }
      }
    }
  }

  fun save(
    context: Context,
    playlistId: String,
    title: String,
    coverUrl: String?,
    totalCount: Int,
    tracks: List<SpotifyTrack>,
  ) {
    if (playlistId.isBlank() || tracks.isEmpty()) return
    runCatching {
      val now = System.currentTimeMillis()
      val dir = cacheDir(context)
      val target = safeFile(context, playlistId)
      val payload =
        CachedSpotifyPlaylist(
          playlistId = playlistId,
          title = title,
          coverUrl = coverUrl,
          totalCount = totalCount.coerceAtLeast(tracks.size),
          cachedAtMs = now,
          tracks = tracks,
        )
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(target, json.encodeToString(payload))
      pruneIfNeeded(dir, now)
    }
  }

  fun read(context: Context, playlistId: String): CachedSpotifyPlaylist? {
    if (playlistId.isBlank()) return null
    val file = safeFile(context, playlistId)
    return runCatching {
      if (!file.exists()) return@runCatching null
      val now = System.currentTimeMillis()
      val parsed = json.decodeFromString<CachedSpotifyPlaylist>(file.readText())
      if (!echo.music.iad1tya.utils.AtomicFileWriter.withinWindow(now, parsed.cachedAtMs, CACHE_TTL_MS)) {
        file.delete()
        return@runCatching null
      }
      runCatching { file.setLastModified(now) }
      parsed
    }.onFailure {
      echo.music.iad1tya.utils.AtomicFileWriter.quarantineCorrupt(file)
    }.getOrNull()
  }

  fun remove(context: Context, playlistId: String) {
    if (playlistId.isBlank()) return
    runCatching {
      val file = safeFile(context, playlistId)
      if (file.exists()) file.delete()
    }
  }

  fun clearAll(context: Context) {
    runCatching {
      val dir = File(context.applicationContext.filesDir, DIR_NAME)
      dir.listFiles()?.forEach { it.delete() }
    }
  }

  fun hasCache(context: Context, playlistId: String): Boolean {
    if (playlistId.isBlank()) return false
    return safeFile(context, playlistId).exists()
  }
}
