package echo.music.iad1tya.data.sources.radio

import androidx.compose.runtime.Immutable
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.serialization.Serializable

const val RADIO_MEDIA_PREFIX = "radio_"
const val HEARTHIS_MEDIA_PREFIX = "hearthis_"

fun String.isLiveRadioId(): Boolean = startsWith(RADIO_MEDIA_PREFIX)

fun String.isHearthisMixId(): Boolean = startsWith(HEARTHIS_MEDIA_PREFIX)

fun String.isExternalAudioOnlyId(): Boolean = isLiveRadioId() || isHearthisMixId()

@Immutable
@Serializable
data class RadioStation(
  val uuid: String,
  val name: String,
  val streamUrl: String,
  val faviconUrl: String? = null,
  val homepageUrl: String? = null,
  val country: String = "",
  val language: String = "",
  val tags: String = "",
  val bitrateKbps: Int = 0,
  val codec: String = "",
) {
  val mediaId: String
    get() = "$RADIO_MEDIA_PREFIX$uuid"

  val displayName: String
    get() = formatStationDisplayName(name)

  val isHd: Boolean
    get() = bitrateKbps >= 192

  /** Best HTTPS artwork URL: station favicon first, else high-res logo from station homepage domain. */
  val bestArtworkUrl: String?
    get() =
      faviconUrl?.trim()?.takeIf { it.startsWith("https://") && !it.endsWith(".ico", ignoreCase = true) }
        ?: extractHomepageDomain(homepageUrl)?.let { "https://icon.horse/icon/$it" }
        ?: faviconUrl?.trim()?.takeIf { it.startsWith("https://") }

  /** Secondary fallback logo URL (homepage domain via icon.horse) if [faviconUrl] 404s or is blurry. */
  val fallbackArtworkUrl: String?
    get() = extractHomepageDomain(homepageUrl)?.let { "https://icon.horse/icon/$it" }

  val qualityLabel: String
    get() =
      buildList {
        if (codec.isNotBlank()) add(codec.uppercase())
        if (bitrateKbps > 0) add("$bitrateKbps kbps")
      }.joinToString(" • ")

  val subtitle: String
    get() =
      buildList {
        if (country.isNotBlank()) add(country)
        if (bitrateKbps > 0) add("$bitrateKbps kbps")
        add("LIVE")
      }.joinToString(" • ")

  fun toMediaItem(): MediaItem {
    val art = bestArtworkUrl
    val metadata =
      MediaMetadata.Builder()
        .setTitle(displayName)
        .setArtist(subtitle.ifBlank { "Live Radio" })
        .setArtworkUri(art?.toUri())
        .setIsPlayable(true)
        .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
        .build()
    return MediaItem.Builder()
      .setMediaId(mediaId)
      .setUri(streamUrl)
      .setCustomCacheKey(mediaId)
      .setMediaMetadata(metadata)
      .build()
  }
}

private val FM_FREQ_REGEX = Regex("""\b(\d{2,3}\.\d)\b""")
private val PRESERVED_ACRONYMS =
  setOf("fm", "am", "big", "air", "bbc", "hd", "dj", "tv", "uk", "us", "usa", "vip", "edm", "rnb", "nrj", "cnn", "npr", "cbc", "abc", "kbs")
private val MONOGRAM_SKIP_WORDS = setOf("the", "and", "of", "radio", "fm", "am", "live", "online", "station", "music", "india", "hits")

fun extractStationFrequency(name: String): String? =
  FM_FREQ_REGEX.find(name)?.groupValues?.getOrNull(1)

/** Cleans messy all-lowercase Radio Browser names while preserving acronyms & FM frequencies. */
fun formatStationDisplayName(raw: String): String {
  val trimmed = raw.trim().replace(Regex("\\s+"), " ")
  if (trimmed.isEmpty()) return raw
  val hasUpper = trimmed.any { it.isUpperCase() }
  if (hasUpper) return trimmed
  return trimmed.split(" ").joinToString(" ") { token ->
    val lower = token.lowercase()
    when {
      lower in PRESERVED_ACRONYMS -> lower.uppercase()
      Regex("""^\d{2,4}'?s$""").matches(lower) -> lower
      Regex("""^\d+(st|nd|rd|th)$""").matches(lower) -> lower
      token.any { it.isDigit() } -> token.uppercase()
      else -> token.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
    }
  }
}

/**
 * Generates a crisp poster badge for stations without logos:
 * - FM frequency when present (`"BIG 92.7 FM"` → `"92.7"`)
 * - Digit-aware compact monogram (`"Bollywood 90s Radio"` → `"B90"`)
 * - Clean 2-letter initials (`"Diverse FM"` → `"DF"`, `"Chillwave Radio"` → `"CR"`)
 */
fun extractStationMonogram(name: String): String {
  extractStationFrequency(name)?.let { return it }
  val words =
    name
      .replace(Regex("[^A-Za-z0-9\\s]"), " ")
      .trim()
      .split(Regex("\\s+"))
      .filter { it.isNotBlank() }
  val meaningful = words.filter { it.lowercase() !in MONOGRAM_SKIP_WORDS }.ifEmpty { words }
  if (meaningful.isEmpty()) return "FM"
  val first = meaningful[0]
  val second = meaningful.getOrNull(1)
  return when {
    second != null && second.all { it.isDigit() } ->
      "${first.first().uppercaseChar()}${second.take(2)}"
    second != null && Regex("""^\d{2,4}s$""", RegexOption.IGNORE_CASE).matches(second) ->
      "${first.first().uppercaseChar()}${second.filter { it.isDigit() }.take(2)}"
    second != null ->
      "${first.first().uppercaseChar()}${second.first().uppercaseChar()}"
    words.size >= 2 -> {
      val partner = words.firstOrNull { !it.equals(first, ignoreCase = true) }
      if (partner != null) "${first.first().uppercaseChar()}${partner.first().uppercaseChar()}"
      else first.take(2).uppercase()
    }
    first.length >= 2 -> first.take(2).uppercase()
    else -> first.uppercase()
  }
}

/** Formats Hearthis mix duration seconds into compact badge labels (`3480` → `"58m"`, `4320` → `"1h 12m"`). */
fun formatMixDuration(durationSec: Int): String? {
  if (durationSec <= 0) return null
  val totalMinutes = (durationSec / 60).coerceAtLeast(1)
  val hours = totalMinutes / 60
  val mins = totalMinutes % 60
  return when {
    hours > 0 && mins > 0 -> "${hours}h ${mins}m"
    hours > 0 -> "${hours}h"
    else -> "${mins}m"
  }
}

fun extractHomepageDomain(homepageUrl: String?): String? {
  val raw = homepageUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
  val withScheme = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
  val host =
    runCatching { java.net.URI(withScheme).host }
      .getOrNull()
      ?.lowercase()
      ?.removePrefix("www.")
      ?.takeIf { it.contains('.') && !it.endsWith(".local") }
      ?: return null
  return host
}

@Immutable
@Serializable
data class HearthisMix(
  val id: String,
  val title: String,
  val artistName: String,
  val genre: String = "",
  val durationSec: Int = 0,
  val streamUrl: String,
  val artworkUrl: String? = null,
  val permalinkUrl: String? = null,
) {
  val mediaId: String
    get() = "$HEARTHIS_MEDIA_PREFIX$id"

  val formattedDuration: String?
    get() = formatMixDuration(durationSec)

  val subtitle: String
    get() =
      buildList {
        if (artistName.isNotBlank()) add(artistName)
        if (genre.isNotBlank()) add(genre)
      }.joinToString(" • ").ifBlank { "DJ Mix" }

  fun toMediaItem(): MediaItem {
    val metadata =
      MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artistName.ifBlank { "DJ Mix" })
        .setArtworkUri(artworkUrl?.takeIf { it.startsWith("https://") }?.toUri())
        .setIsPlayable(true)
        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
        .build()
    return MediaItem.Builder()
      .setMediaId(mediaId)
      .setUri(streamUrl)
      .setCustomCacheKey(mediaId)
      .setMediaMetadata(metadata)
      .build()
  }
}

@Immutable
@Serializable
data class RadioRegistryEntry(
  val mediaId: String,
  val streamUrl: String,
  val title: String,
  val subtitle: String,
  val artworkUrl: String? = null,
  val fallbackArtworkUrl: String? = null,
  val homepageUrl: String? = null,
  val country: String = "",
  val language: String = "",
  val tags: String = "",
  val bitrateKbps: Int = 0,
  val codec: String = "",
  val isLive: Boolean,
  val savedAtMs: Long = System.currentTimeMillis(),
)

enum class RadioCategory(
  val label: String,
  val tag: String?,
  val countryCode: String? = null,
  val language: String? = null,
  val mixQueries: List<String> = emptyList(),
  val mixSectionTitle: String = "DJ Sets & Mixes",
) {
  TOP("Top", null, mixQueries = emptyList(), mixSectionTitle = "DJ Sets & Mixes"),
  HINDI(
    label = "Hindi",
    tag = null,
    countryCode = "IN",
    language = "hindi",
    mixQueries = listOf("bollywood", "hindi"),
    mixSectionTitle = "Hindi DJ Mixes",
  ),
  PUNJABI(
    label = "Punjabi",
    tag = "punjabi",
    mixQueries = listOf("punjabi", "bhangra"),
    mixSectionTitle = "Punjabi DJ Mixes",
  ),
  ENGLISH(
    label = "English",
    tag = null,
    language = "english",
    mixQueries = listOf("english pop", "deep house"),
    mixSectionTitle = "English DJ Mixes",
  ),
  TAMIL(
    label = "Tamil",
    tag = "tamil",
    mixQueries = listOf("tamil", "kollywood"),
    mixSectionTitle = "Tamil DJ Mixes",
  ),
  LOFI(
    label = "Lo-Fi",
    tag = "lofi",
    mixQueries = listOf("lofi", "chillhop"),
    mixSectionTitle = "Lo-Fi Mixes",
  ),
  JAZZ(
    label = "Jazz",
    tag = "jazz",
    mixQueries = listOf("jazz"),
    mixSectionTitle = "Jazz Sets",
  ),
  POP(
    label = "Pop",
    tag = "pop",
    mixQueries = listOf("pop mix"),
    mixSectionTitle = "Pop DJ Mixes",
  ),
  NEWS(
    label = "News",
    tag = "news",
    mixQueries = emptyList(),
    mixSectionTitle = "",
  ),
}

data class RadioFetchResult<T>(
  val items: List<T>,
  val fromStaleCache: Boolean = false,
  val failed: Boolean = false,
)
