package echo.music.iad1tya.data.sources.radio

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Thread-safe, zero-schema-migration store for resolved Radio Browser & Hearthis.at stream URLs
 * plus a 24-hour dead-station blacklist and saved Favorite stations.
 */
object RadioStreamRegistry {
  private const val PREFS_NAME = "cadence_radio_registry"
  private const val KEY_ENTRIES = "entries_v1"
  private const val KEY_DEAD = "dead_stations_v1"
  private const val KEY_FAVORITES = "favorites_v1"
  internal const val MAX_ENTRIES = 50
  internal const val DEAD_TTL_MS = 24L * 60L * 60L * 1000L // 24 hours

  private val json = Json { ignoreUnknownKeys = true }

  @Volatile private var prefs: SharedPreferences? = null
  private val entries = ConcurrentHashMap<String, RadioRegistryEntry>()
  private val deadStations = ConcurrentHashMap<String, Long>()
  private val _favorites = MutableStateFlow<List<RadioRegistryEntry>>(emptyList())
  val favorites: StateFlow<List<RadioRegistryEntry>> = _favorites.asStateFlow()

  fun init(context: Context) {
    val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs = sp
    entries.clear()
    deadStations.clear()
    sp.getString(KEY_ENTRIES, null)?.let { raw ->
      runCatching { json.decodeFromString<List<RadioRegistryEntry>>(raw) }
        .getOrNull()
        ?.take(MAX_ENTRIES)
        ?.forEach { entry ->
          if (entry.mediaId.isExternalAudioOnlyId() && entry.streamUrl.startsWith("https://")) {
            entries[entry.mediaId] = entry
          }
        }
    }
    val now = System.currentTimeMillis()
    sp.getString(KEY_DEAD, null)?.let { raw ->
      runCatching { json.decodeFromString<Map<String, Long>>(raw) }
        .getOrNull()
        ?.forEach { (uuid, expiresAtMs) ->
          if (expiresAtMs > now) {
            deadStations[uuid] = expiresAtMs
          }
        }
    }
    sp.getString(KEY_FAVORITES, null)?.let { raw ->
      runCatching { json.decodeFromString<List<RadioRegistryEntry>>(raw) }
        .getOrNull()
        ?.let { list ->
          _favorites.value = list.filter { it.mediaId.isLiveRadioId() }
        }
    }
  }

  fun isFavorite(mediaId: String): Boolean = _favorites.value.any { it.mediaId == mediaId }

  fun toggleFavorite(entry: RadioRegistryEntry): Boolean {
    val current = _favorites.value
    val exists = current.any { it.mediaId == entry.mediaId }
    val updated =
      if (exists) current.filterNot { it.mediaId == entry.mediaId }
      else listOf(entry.copy(savedAtMs = System.currentTimeMillis())) + current
    _favorites.value = updated
    persistFavorites()
    return !exists
  }

  fun toggleFavoriteById(mediaId: String): Boolean? {
    val existing = _favorites.value.firstOrNull { it.mediaId == mediaId }
    if (existing != null) {
      return toggleFavorite(existing)
    }
    val entry = entries[mediaId] ?: return null
    return toggleFavorite(entry)
  }

  fun registerStation(station: RadioStation, nowMs: Long = System.currentTimeMillis()) {
    if (!station.streamUrl.startsWith("https://")) return
    putEntry(
      RadioRegistryEntry(
        mediaId = station.mediaId,
        streamUrl = station.streamUrl,
        title = station.name,
        subtitle = station.subtitle,
        artworkUrl = station.bestArtworkUrl,
        fallbackArtworkUrl = station.fallbackArtworkUrl,
        homepageUrl = station.homepageUrl,
        country = station.country,
        language = station.language,
        tags = station.tags,
        bitrateKbps = station.bitrateKbps,
        codec = station.codec,
        isLive = true,
        savedAtMs = nowMs,
      ),
    )
  }

  fun registerMix(mix: HearthisMix, nowMs: Long = System.currentTimeMillis()) {
    if (!mix.streamUrl.startsWith("https://")) return
    putEntry(
      RadioRegistryEntry(
        mediaId = mix.mediaId,
        streamUrl = mix.streamUrl,
        title = mix.title,
        subtitle = mix.subtitle,
        artworkUrl = mix.artworkUrl?.takeIf { it.startsWith("https://") },
        isLive = false,
        savedAtMs = nowMs,
      ),
    )
  }

  internal fun putEntry(entry: RadioRegistryEntry) {
    entries[entry.mediaId] = entry
    if (entries.size > MAX_ENTRIES) {
      val sorted = entries.values.sortedBy { it.savedAtMs }
      val toEvict = sorted.take(entries.size - MAX_ENTRIES)
      toEvict.forEach { entries.remove(it.mediaId) }
    }
    persistEntries()
  }

  fun resolveStreamUrl(mediaId: String): String? =
    entries[mediaId]?.streamUrl?.takeIf { it.startsWith("https://") }

  fun getEntry(mediaId: String): RadioRegistryEntry? = entries[mediaId]

  fun markStationDead(stationUuid: String, nowMs: Long = System.currentTimeMillis()) {
    val cleanUuid = stationUuid.removePrefix(RADIO_MEDIA_PREFIX).trim()
    if (cleanUuid.isBlank()) return
    pruneExpiredDead(nowMs)
    deadStations[cleanUuid] = nowMs + DEAD_TTL_MS
    persistDead()
  }

  fun isStationDead(stationUuid: String, nowMs: Long = System.currentTimeMillis()): Boolean {
    val cleanUuid = stationUuid.removePrefix(RADIO_MEDIA_PREFIX).trim()
    val expiresAt = deadStations[cleanUuid] ?: return false
    if (expiresAt <= nowMs) {
      deadStations.remove(cleanUuid)
      persistDead()
      return false
    }
    return true
  }

  internal fun clearForTests() {
    prefs = null
    entries.clear()
    deadStations.clear()
    _favorites.value = emptyList()
  }

  private fun persistFavorites() {
    val sp = prefs ?: return
    runCatching {
      sp.edit().putString(KEY_FAVORITES, json.encodeToString(_favorites.value)).apply()
    }
  }

  private fun pruneExpiredDead(nowMs: Long) {
    val iter = deadStations.entries.iterator()
    while (iter.hasNext()) {
      if (iter.next().value <= nowMs) {
        iter.remove()
      }
    }
  }

  private fun persistEntries() {
    val sp = prefs ?: return
    runCatching {
      val snapshot = entries.values.sortedByDescending { it.savedAtMs }.take(MAX_ENTRIES)
      sp.edit().putString(KEY_ENTRIES, json.encodeToString(snapshot)).apply()
    }
  }

  private fun persistDead() {
    val sp = prefs ?: return
    runCatching {
      sp.edit().putString(KEY_DEAD, json.encodeToString(deadStations.toMap())).apply()
    }
  }
}
