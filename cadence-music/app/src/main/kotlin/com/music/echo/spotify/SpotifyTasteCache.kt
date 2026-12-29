package com.music.echo.spotify

import android.content.Context
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Atomic file-backed cache for:
 * 1. Persistent `SpotifyTrack -> YouTube SongItem` resolution mapping (with 24h negative caching)
 * 2. Persistent `SpotifyTasteProfile` (top artists/tracks/liked seeds, 12h TTL, 14d stale max)
 *
 * Scoped by account hash so switching Spotify accounts never bleeds taste between users.
 */
class SpotifyTasteCache(context: Context) {

  @Serializable
  data class CachedTasteArtist(
    val id: String,
    val name: String,
    val thumbnailUrl: String? = null,
    val source: String = "medium_term",
  )

  @Serializable
  data class CachedTasteTrack(
    val id: String,
    val title: String,
    val artistName: String,
    val durationMs: Long = 0L,
    val thumbnailUrl: String? = null,
    val explicit: Boolean = false,
  )

  @Serializable
  data class SpotifyTasteProfile(
    val accountKey: String,
    val updatedAtMs: Long,
    val artists: List<CachedTasteArtist> = emptyList(),
    val tracks: List<CachedTasteTrack> = emptyList(),
    val homeSeedArtistNames: List<String> = emptyList(),
  ) {
    fun isFresh(nowMs: Long = System.currentTimeMillis()): Boolean =
      echo.music.iad1tya.utils.AtomicFileWriter.withinWindow(nowMs, updatedAtMs, TASTE_TTL_MS)

    fun isUsable(nowMs: Long = System.currentTimeMillis()): Boolean =
      (artists.isNotEmpty() || tracks.isNotEmpty() || homeSeedArtistNames.isNotEmpty()) &&
        echo.music.iad1tya.utils.AtomicFileWriter.withinWindow(nowMs, updatedAtMs, TASTE_STALE_MAX_MS)
  }

  @Serializable
  data class CachedResolvedTrack(
    val ytId: String? = null,
    val title: String? = null,
    val artistName: String? = null,
    val thumbnailUrl: String? = null,
    val durationSec: Int? = null,
    val explicit: Boolean = false,
    val cachedAtMs: Long = 0L,
    val isNegativeMiss: Boolean = false,
  ) {
    fun toSongItemOrNull(): SongItem? {
      if (isNegativeMiss || ytId.isNullOrBlank() || title.isNullOrBlank()) return null
      return SongItem(
        id = ytId,
        title = title,
        artists =
          listOfNotNull(
            artistName?.takeIf { it.isNotBlank() }?.let { Artist(name = it, id = null) },
          ),
        thumbnail = thumbnailUrl.orEmpty(),
        explicit = explicit,
        duration = durationSec,
      )
    }
  }

  private val cacheDir: File =
    File(context.applicationContext.filesDir, "rec_cache").apply { mkdirs() }
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val resolverMapFile = File(cacheDir, "spotify_yt_map.json")
  private val resolverLock = Any()
  private val resolverMemory =
    object : LinkedHashMap<String, CachedResolvedTrack>(256, 0.75f, true) {
      override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<String, CachedResolvedTrack>?,
      ): Boolean = size > MAX_PERSISTED_MAPPINGS
    }
  private val flushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  @Volatile private var flushJob: Job? = null
  @Volatile private var resolverLoaded = false
  private val dirtyWrites = AtomicInteger(0)

  fun accountKeyFor(spDc: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(spDc.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }.take(12)
  }

  fun readTasteProfile(accountKey: String): SpotifyTasteProfile? {
    return runCatching {
      val file = File(cacheDir, "taste_$accountKey.json")
      if (!file.isFile) return null
      json.decodeFromString<SpotifyTasteProfile>(file.readText())
    }.onFailure { Timber.tag(TAG).w("Failed to read taste profile: ${it.message}") }.getOrNull()
  }

  fun writeTasteProfile(profile: SpotifyTasteProfile) {
    runCatching {
      val target = File(cacheDir, "taste_${profile.accountKey}.json")
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(target, json.encodeToString(profile))
    }.onFailure { Timber.tag(TAG).w("Failed to write taste profile: ${it.message}") }
  }

  fun clearAccount(accountKey: String? = null) {
    runCatching {
      if (accountKey != null) {
        File(cacheDir, "taste_$accountKey.json").delete()
      } else {
        cacheDir.listFiles()?.filter { it.name.startsWith("taste_") }?.forEach { it.delete() }
      }
    }
  }

  private fun ensureResolverLoaded() {
    if (resolverLoaded) return
    synchronized(resolverLock) {
      if (resolverLoaded) return
      runCatching {
        if (resolverMapFile.isFile) {
          val parsed =
            json.decodeFromString<Map<String, CachedResolvedTrack>>(resolverMapFile.readText())
          resolverMemory.putAll(
            parsed.entries
              .sortedBy { it.value.cachedAtMs }
              .takeLast(MAX_PERSISTED_MAPPINGS)
              .associate { it.key to it.value },
          )
        }
      }.onFailure { Timber.tag(TAG).w("Failed to load resolver cache: ${it.message}") }
      resolverLoaded = true
    }
  }

  fun getResolvedEntry(spotifyTrackId: String): CachedResolvedTrack? {
    if (spotifyTrackId.isBlank()) return null
    ensureResolverLoaded()
    val entry = synchronized(resolverLock) { resolverMemory[spotifyTrackId] } ?: return null
    val ttl = if (entry.isNegativeMiss) NEGATIVE_TTL_MS else HIT_TTL_MS
    return if (echo.music.iad1tya.utils.AtomicFileWriter.withinWindow(System.currentTimeMillis(), entry.cachedAtMs, ttl)) entry else null
  }

  fun putResolvedHit(spotifyTrackId: String, song: SongItem) {
    if (spotifyTrackId.isBlank()) return
    ensureResolverLoaded()
    synchronized(resolverLock) {
      resolverMemory[spotifyTrackId] =
        CachedResolvedTrack(
          ytId = song.id,
          title = song.title,
          artistName = song.artists.joinToString(", ") { it.name }.ifBlank { null },
          thumbnailUrl = song.thumbnail.ifBlank { null },
          durationSec = song.duration,
          explicit = song.explicit,
          cachedAtMs = System.currentTimeMillis(),
          isNegativeMiss = false,
        )
    }
    maybeFlushResolverMap()
  }

  fun putNegativeMiss(spotifyTrackId: String) {
    if (spotifyTrackId.isBlank()) return
    ensureResolverLoaded()
    synchronized(resolverLock) {
      resolverMemory[spotifyTrackId] =
        CachedResolvedTrack(
          cachedAtMs = System.currentTimeMillis(),
          isNegativeMiss = true,
        )
    }
    maybeFlushResolverMap()
  }

  fun flushResolverMap() {
    ensureResolverLoaded()
    flushJob?.cancel()
    flushJob = null
    runCatching {
      val snapshot =
        synchronized(resolverLock) {
          if (resolverMemory.size > MAX_PERSISTED_MAPPINGS) {
            resolverMemory.entries
              .sortedByDescending { it.value.cachedAtMs }
              .take(MAX_PERSISTED_MAPPINGS)
              .associate { it.key to it.value }
          } else {
            HashMap(resolverMemory)
          }
        }
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(resolverMapFile, json.encodeToString(snapshot))
      dirtyWrites.set(0)
    }.onFailure { Timber.tag(TAG).w("Failed to flush resolver map: ${it.message}") }
  }

  fun clearAll() {
    flushJob?.cancel()
    flushJob = null
    synchronized(resolverLock) {
      resolverMemory.clear()
    }
    dirtyWrites.set(0)
    runCatching {
      cacheDir.listFiles()?.forEach { it.delete() }
    }
  }

  private fun maybeFlushResolverMap() {
    val dirty = dirtyWrites.incrementAndGet()
    if (dirty >= FLUSH_IMMEDIATE_THRESHOLD) {
      flushJob?.cancel()
      flushJob = flushScope.launch { flushResolverMap() }
      return
    }
    flushJob?.cancel()
    flushJob =
      flushScope.launch {
        delay(FLUSH_DEBOUNCE_MS)
        if (dirtyWrites.get() > 0) {
          flushResolverMap()
        }
      }
  }

  companion object {
    private const val TAG = "SpotifyTasteCache"
    private const val TASTE_TTL_MS = 12 * 60 * 60 * 1000L
    private const val TASTE_STALE_MAX_MS = 14 * 24 * 60 * 60 * 1000L
    private const val HIT_TTL_MS = 30L * 24 * 60 * 60 * 1000L
    private const val NEGATIVE_TTL_MS = 24 * 60 * 60 * 1000L
    private const val MAX_PERSISTED_MAPPINGS = 4000
    private const val FLUSH_IMMEDIATE_THRESHOLD = 32
    private const val FLUSH_DEBOUNCE_MS = 2_000L
  }
}
