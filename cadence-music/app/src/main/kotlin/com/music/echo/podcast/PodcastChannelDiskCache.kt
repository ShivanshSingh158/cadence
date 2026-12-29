package echo.music.iad1tya.podcast

import com.music.innertube.NewPipeChannelPage
import com.music.innertube.NewPipeChannelPlaylist
import com.music.innertube.NewPipeChannelVideo
import echo.music.iad1tya.utils.AtomicFileWriter
import java.io.File
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber

@Serializable
data class CachedChannelEpisode(
  val id: String,
  val title: String,
  val thumbnailUrl: String? = null,
  val durationSec: Int? = null,
  val uploadDate: String? = null,
  val uploadTimestampMs: Long? = null,
  val viewCount: Long? = null,
  val description: String? = null,
)

@Serializable
data class CachedChannelPlaylist(
  val id: String,
  val title: String,
  val thumbnailUrl: String? = null,
  val streamCount: Int? = null,
)

@Serializable
data class CachedChannelSnapshot(
  val cacheKey: String,
  val canonicalUcId: String = "",
  val name: String = "",
  val description: String = "",
  val avatarUrl: String? = null,
  val bannerUrl: String? = null,
  val subscriberCount: Long? = null,
  val totalVideoCount: Int? = null,
  val isVerified: Boolean = false,
  val feedEtag: String = "",
  val topVideoId: String = "",
  val continuationToken: String? = null,
  val hasMoreVideos: Boolean = false,
  val hasMorePlaylists: Boolean = false,
  val lastSyncedAtMs: Long = 0L,
  val lastOpenedAtMs: Long = 0L,
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  val episodes: List<CachedChannelEpisode> = emptyList(),
  val playlists: List<CachedChannelPlaylist> = emptyList(),
) {
  fun toChannelPage(): NewPipeChannelPage =
    NewPipeChannelPage(
      channelId = canonicalUcId.ifBlank { cacheKey },
      name = name,
      description = description,
      avatarUrl = avatarUrl,
      bannerUrl = bannerUrl,
      subscriberCount = subscriberCount,
      isVerified = isVerified,
      videos =
        episodes
          .filter { (it.durationSec ?: 0) >= MIN_LONG_FORM_SECONDS }
          .map { ep ->
            NewPipeChannelVideo(
              id = ep.id,
              title = ep.title,
              thumbnailUrl = ep.thumbnailUrl,
              durationSec = ep.durationSec,
              uploadDate = ep.uploadDate,
              uploadTimestampMs = ep.uploadTimestampMs,
              viewCount = ep.viewCount,
              isShort = false,
              description = ep.description,
            )
          },
      podcasts = emptyList(),
      shorts = emptyList(),
      playlists =
        playlists.map { pl ->
          NewPipeChannelPlaylist(
            id = pl.id,
            title = pl.title,
            thumbnailUrl = pl.thumbnailUrl,
            streamCount = pl.streamCount,
          )
        },
      hasMoreVideos = hasMoreVideos,
      hasMorePlaylists = hasMorePlaylists,
      totalVideoCount = totalVideoCount,
      continuationToken = continuationToken,
    )

  /** Fraction (0..1) of the top 12 visible episodes that carry a verified `>= 61s` duration. */
  fun topDurationCoverage(): Float {
    val sample = episodes.take(12)
    if (sample.isEmpty()) return 0f
    return sample.count { (it.durationSec ?: 0) >= MIN_LONG_FORM_SECONDS }.toFloat() / sample.size.toFloat()
  }

  /** Fraction (0..1) of the top 12 visible episodes that carry an ISO timestamp or uploadTimestampMs. */
  fun topIsoDateCoverage(): Float {
    val sample = episodes.take(12)
    if (sample.isEmpty()) return 0f
    return sample.count {
      (it.uploadTimestampMs ?: 0L) > 0L ||
        echo.music.iad1tya.utils.EpisodeDateFormatter.isIsoDate(it.uploadDate)
    }.toFloat() / sample.size.toFloat()
  }

  companion object {
    const val CURRENT_SCHEMA_VERSION = 2
    const val MIN_LONG_FORM_SECONDS = 61
    const val MAX_CACHED_EPISODES_PER_CHANNEL = 150

    fun fromPage(
      cacheKey: String,
      page: NewPipeChannelPage,
      feedEtag: String,
      syncedAtMs: Long,
      openedAtMs: Long = syncedAtMs,
    ): CachedChannelSnapshot {
      val mergedEpisodes =
        (page.videos + page.podcasts)
          .filter { !it.isShort && (it.durationSec ?: 0) >= MIN_LONG_FORM_SECONDS }
          .distinctBy { it.id }
          .take(MAX_CACHED_EPISODES_PER_CHANNEL)
      return CachedChannelSnapshot(
        cacheKey = cacheKey,
        canonicalUcId = page.channelId,
        name = page.name,
        description = page.description,
        avatarUrl = page.avatarUrl,
        bannerUrl = page.bannerUrl,
        subscriberCount = page.subscriberCount,
        totalVideoCount = page.totalVideoCount,
        isVerified = page.isVerified,
        feedEtag = feedEtag,
        topVideoId = mergedEpisodes.firstOrNull()?.id.orEmpty(),
        continuationToken = page.continuationToken,
        hasMoreVideos = page.hasMoreVideos,
        hasMorePlaylists = page.hasMorePlaylists,
        lastSyncedAtMs = syncedAtMs,
        lastOpenedAtMs = openedAtMs,
        schemaVersion = CURRENT_SCHEMA_VERSION,
        episodes =
          mergedEpisodes.map { ep ->
            CachedChannelEpisode(
              id = ep.id,
              title = ep.title,
              thumbnailUrl = ep.thumbnailUrl,
              durationSec = ep.durationSec,
              uploadDate = ep.uploadDate,
              uploadTimestampMs = ep.uploadTimestampMs,
              viewCount = ep.viewCount,
              description = ep.description,
            )
          },
        playlists =
          page.playlists
            .distinctBy { it.id }
            .take(80)
            .map { pl ->
              CachedChannelPlaylist(
                id = pl.id,
                title = pl.title,
                thumbnailUrl = pl.thumbnailUrl,
                streamCount = pl.streamCount,
              )
            },
      )
    }
  }
}

/**
 * Crash-safe, zero-Room-migration JSON disk cache for podcast/creator channels.
 *
 * Improvements over v1:
 * - `schemaVersion` auto-invalidates stale/poisoned caches after parser upgrades
 * - Uses [AtomicFileWriter.writeText] (`.tmp` -> `flush()` -> `fd.sync()` -> `ATOMIC_MOVE`)
 * - SHA-256 filenames (zero truncation collisions) + lightweight `aliases.json` (`@handle -> UC...`)
 *   so every channel consumes strictly ONE slot in the [MAX_CHANNELS] cap
 * - Lightweight `index.json` avoids re-parsing all JSON files on disk during LRU pruning
 * - Followed-channel protection: evicts non-followed channels before followed channels!
 */
class PodcastChannelDiskCache(
  private val rootDir: File,
  private val maxChannels: Int = MAX_CHANNELS,
  private val isProtectedKey: (String) -> Boolean = { false },
) {
  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private val lock = Any()
  private val aliasesFile get() = File(rootDir, ALIASES_FILE)
  private val indexFile get() = File(rootDir, INDEX_FILE)

  private var aliasesCache: MutableMap<String, String>? = null
  private var indexCache: MutableMap<String, Long>? = null

  fun read(key: String): CachedChannelSnapshot? {
    val clean = normalizeKey(key) ?: return null
    return synchronized(lock) {
      val canonical = loadAliasesLocked()[clean] ?: clean
      val file = fileForHashed(canonical)
      if (!file.exists()) {
        // Legacy v1 filename compatibility cleanup
        val legacy = legacyFileFor(key)
        if (legacy != null && legacy.exists()) {
          runCatching { legacy.delete() }
        }
        return@synchronized null
      }
      try {
        val snap =
          json.decodeFromString(CachedChannelSnapshot.serializer(), file.readText(Charsets.UTF_8))
        if (snap.schemaVersion != CachedChannelSnapshot.CURRENT_SCHEMA_VERSION) {
          Timber.tag(TAG).d("Busting outdated channel cache schema v${snap.schemaVersion} for $canonical")
          runCatching { file.delete() }
          removeFromIndexLocked(canonical)
          return@synchronized null
        }
        snap
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Corrupted channel cache for $canonical; quarantining")
        AtomicFileWriter.quarantineCorrupt(file)
        removeFromIndexLocked(canonical)
        null
      }
    }
  }

  fun write(snapshot: CachedChannelSnapshot, aliasKeys: Collection<String> = emptyList()) {
    val canonicalRaw = snapshot.canonicalUcId.ifBlank { snapshot.cacheKey }
    val canonical = normalizeKey(canonicalRaw) ?: return
    synchronized(lock) {
      try {
        if (!rootDir.exists() && !rootDir.mkdirs()) return@synchronized
        val file = fileForHashed(canonical)
        val normalizedSnap =
          snapshot.copy(
            cacheKey = canonicalRaw.trim(),
            schemaVersion = CachedChannelSnapshot.CURRENT_SCHEMA_VERSION,
          )
        val encoded = json.encodeToString(CachedChannelSnapshot.serializer(), normalizedSnap)
        if (!AtomicFileWriter.writeText(file, encoded)) {
          Timber.tag(TAG).w("Atomic write failed for channel cache $canonical")
          return@synchronized
        }

        // Record aliases (@handle -> UC...) so handle & UC share ONE disk file.
        val aliases = loadAliasesLocked()
        var aliasDirty = false
        for (alias in aliasKeys + snapshot.cacheKey) {
          val normAlias = normalizeKey(alias) ?: continue
          if (normAlias != canonical && aliases[normAlias] != canonical) {
            aliases[normAlias] = canonical
            aliasDirty = true
          }
        }
        if (aliasDirty) saveAliasesLocked(aliases)

        val index = loadIndexLocked()
        index[canonical] = normalizedSnap.lastOpenedAtMs.coerceAtLeast(normalizedSnap.lastSyncedAtMs)
        saveIndexLocked(index)

        pruneIfNeededLocked(index, aliases)
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Failed writing channel cache for $canonical")
      }
    }
  }

  fun touchOpened(key: String, nowMs: Long) {
    val clean = normalizeKey(key) ?: return
    synchronized(lock) {
      val canonical = loadAliasesLocked()[clean] ?: clean
      val index = loadIndexLocked()
      if (index.containsKey(canonical)) {
        index[canonical] = nowMs
        saveIndexLocked(index)
      }
    }
  }

  /** Safely clears disk files AND in-memory index/alias caches under lock (no StorageSettings race). */
  fun clear() {
    synchronized(lock) {
      aliasesCache = mutableMapOf()
      indexCache = mutableMapOf()
      runCatching { rootDir.deleteRecursively() }
    }
  }

  private fun pruneIfNeededLocked(
    index: MutableMap<String, Long>,
    aliases: MutableMap<String, String>,
  ) {
    if (index.size <= maxChannels) return
    val removeCount = index.size - maxChannels
    // Always evict non-followed channels first; never evict followed channels before non-followed!
    val ranked =
      index.entries
        .sortedWith(
          compareBy<Map.Entry<String, Long>> { (k, _) ->
            val rawUc = k.takeIf { it.startsWith("uc") }?.let { "UC" + it.removePrefix("uc") } ?: k
            isProtectedKey(rawUc) || isProtectedKey(k)
          }.thenBy { it.value },
        )
    var indexDirty = false
    var aliasDirty = false
    for ((key, _) in ranked.take(removeCount)) {
      val f = fileForHashed(key)
      runCatching { f.delete() }
      index.remove(key)
      indexDirty = true
      val staleAliases = aliases.entries.filter { it.value == key }.map { it.key }
      if (staleAliases.isNotEmpty()) {
        staleAliases.forEach { aliases.remove(it) }
        aliasDirty = true
      }
    }
    if (indexDirty) saveIndexLocked(index)
    if (aliasDirty) saveAliasesLocked(aliases)
  }

  private fun loadAliasesLocked(): MutableMap<String, String> {
    aliasesCache?.let { return it }
    val loaded =
      runCatching {
        if (!aliasesFile.exists()) mutableMapOf()
        else json.decodeFromString<Map<String, String>>(aliasesFile.readText(Charsets.UTF_8)).toMutableMap()
      }.getOrElse {
        runCatching { aliasesFile.delete() }
        mutableMapOf()
      }
    aliasesCache = loaded
    return loaded
  }

  private fun saveAliasesLocked(aliases: Map<String, String>) {
    runCatching {
      AtomicFileWriter.writeText(aliasesFile, json.encodeToString(aliases))
    }
  }

  private fun loadIndexLocked(): MutableMap<String, Long> {
    indexCache?.let { return it }
    val loaded =
      runCatching {
        if (!indexFile.exists()) mutableMapOf()
        else json.decodeFromString<Map<String, Long>>(indexFile.readText(Charsets.UTF_8)).toMutableMap()
      }.getOrElse {
        runCatching { indexFile.delete() }
        mutableMapOf()
      }
    indexCache = loaded
    return loaded
  }

  private fun saveIndexLocked(index: Map<String, Long>) {
    runCatching {
      AtomicFileWriter.writeText(indexFile, json.encodeToString(index))
    }
  }

  private fun removeFromIndexLocked(canonical: String) {
    val index = loadIndexLocked()
    if (index.remove(canonical) != null) saveIndexLocked(index)
  }

  private fun normalizeKey(rawKey: String): String? =
    rawKey.trim().lowercase().takeIf { it.isNotBlank() }

  private fun fileForHashed(canonicalKey: String): File {
    val digest = MessageDigest.getInstance("SHA-256").digest(canonicalKey.toByteArray(Charsets.UTF_8))
    val chars = CharArray(40)
    for (i in 0 until 20) {
      val b = digest[i].toInt() and 0xFF
      chars[i * 2] = HEX_LUT[b ushr 4]
      chars[i * 2 + 1] = HEX_LUT[b and 0x0F]
    }
    return File(rootDir, "${String(chars)}.json")
  }

  private fun legacyFileFor(rawKey: String): File? {
    val sanitized = rawKey.trim().lowercase().replace(SAFE_KEY_REGEX, "_").take(80)
    if (sanitized.isBlank()) return null
    return File(rootDir, "$sanitized.json")
  }

  companion object {
    private const val TAG = "ChannelDiskCache"
    private const val ALIASES_FILE = "aliases.json"
    private const val INDEX_FILE = "index.json"
    const val MAX_CHANNELS = 60
    private val HEX_LUT = "0123456789abcdef".toCharArray()
    private val SAFE_KEY_REGEX = Regex("""[^a-z0-9._-]""")
  }
}
