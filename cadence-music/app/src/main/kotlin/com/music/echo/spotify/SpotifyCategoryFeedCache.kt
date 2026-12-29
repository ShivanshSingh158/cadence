package echo.music.iad1tya.spotify

import android.content.Context
import com.music.echo.spotify.SpotifyHomeSectionsCache
import echo.music.iad1tya.spotify.models.SpotifyCategoryPage
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection
import echo.music.iad1tya.spotify.models.SpotifySubFilterChip
import echo.music.iad1tya.utils.AtomicFileWriter
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

/**
 * Account-scoped, per-pill persistent disk cache for Spotify category feeds (Home pills like
 * Punjabi, Hindi, Hip-Hop, or any dynamic Spotify pill + sub-filter pill).
 *
 * Reuses [SpotifyHomeSectionsCache.CachedItem] / [SpotifyHomeSectionsCache.CachedSection] so all
 * Spotify item types (`Playlist`, `Album`, `Artist`, `Track`, `Generic`) round-trip cleanly.
 *
 * Policy: 30 min fresh / 7 days stale-while-revalidate fallback.
 */
class SpotifyCategoryFeedCache(context: Context) {

  @Serializable
  data class Envelope(
    val accountKey: String,
    val slug: String,
    val updatedAtMs: Long,
    val title: String,
    val source: String = "spotify_browse_page",
    val headerImageUrl: String? = null,
    val headerColorHex: String? = null,
    val subChips: List<SpotifySubFilterChip> = emptyList(),
    val sections: List<SpotifyHomeSectionsCache.CachedSection> = emptyList(),
  ) {
    fun isFresh(nowMs: Long = System.currentTimeMillis()): Boolean =
      AtomicFileWriter.withinWindow(nowMs, updatedAtMs, FRESH_TTL_MS)

    fun isUsable(nowMs: Long = System.currentTimeMillis()): Boolean =
      sections.isNotEmpty() && AtomicFileWriter.withinWindow(nowMs, updatedAtMs, STALE_MAX_MS)

    fun toCategoryPage(): SpotifyCategoryPage =
      SpotifyCategoryPage(
        title = title,
        sections = sections.map { it.toModel() },
        subChips = subChips,
        source = source,
        headerImageUrl = headerImageUrl,
        headerColorHex = headerColorHex,
      )
  }

  private val cacheDir: File =
    File(context.applicationContext.filesDir, "rec_cache").apply { mkdirs() }
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private fun sanitizeSlug(raw: String): String =
    raw.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(48).ifBlank { "default" }

  private fun fileFor(accountKey: String, slug: String): File =
    File(cacheDir, "$FILE_PREFIX${accountKey}_${sanitizeSlug(slug)}.json")

  fun read(accountKey: String, slug: String): Envelope? =
    runCatching {
      val file = fileFor(accountKey, slug)
      if (!file.isFile) return null
      json.decodeFromString<Envelope>(file.readText())
    }.onFailure { Timber.tag(TAG).w("Failed reading category feed cache for $slug: ${it.message}") }
      .getOrNull()

  fun write(accountKey: String, slug: String, page: SpotifyCategoryPage, nowMs: Long = System.currentTimeMillis()) {
    if (page.sections.isEmpty()) return
    runCatching {
      val cachedSections =
        page.sections.map { sec ->
          SpotifyHomeSectionsCache.CachedSection(
            sectionUri = sec.sectionUri,
            title = sec.title.orEmpty(),
            typename = sec.typename,
            totalCount = sec.totalCount,
            items = sec.items.map { it.toCachedItem() },
          )
        }
      val envelope =
        Envelope(
          accountKey = accountKey,
          slug = sanitizeSlug(slug),
          updatedAtMs = nowMs,
          title = page.title,
          source = page.source,
          headerImageUrl = page.headerImageUrl,
          headerColorHex = page.headerColorHex,
          subChips = page.subChips,
          sections = cachedSections,
        )
      AtomicFileWriter.writeText(fileFor(accountKey, slug), json.encodeToString(envelope))
    }.onFailure { Timber.tag(TAG).w("Failed writing category feed cache for $slug: ${it.message}") }
  }

  fun clearAll() {
    runCatching {
      cacheDir.listFiles()
        ?.filter { it.name.startsWith(FILE_PREFIX) }
        ?.forEach { it.delete() }
    }
  }

  private fun SpotifyHomeFeedItem.toCachedItem(): SpotifyHomeSectionsCache.CachedItem =
    when (this) {
      is SpotifyHomeFeedItem.Playlist ->
        SpotifyHomeSectionsCache.CachedItem(
          kind = "playlist",
          uri = uri,
          id = id,
          name = name,
          description = description,
          format = format,
          totalCount = totalCount,
          imageUrl = imageUrl,
          extractedColorHex = extractedColorHex,
          ownerName = ownerName,
          madeForUsername = madeForUsername,
        )
      is SpotifyHomeFeedItem.Album ->
        SpotifyHomeSectionsCache.CachedItem(
          kind = "album",
          uri = uri,
          id = id,
          name = name,
          albumType = albumType,
          artists = artists.map { SpotifyHomeSectionsCache.CachedArtistRef(it.id.orEmpty(), it.name) },
          imageUrl = imageUrl,
        )
      is SpotifyHomeFeedItem.Artist ->
        SpotifyHomeSectionsCache.CachedItem(
          kind = "artist",
          uri = uri,
          id = id,
          name = name,
          imageUrl = imageUrl,
        )
      is SpotifyHomeFeedItem.Track ->
        SpotifyHomeSectionsCache.CachedItem(
          kind = "track",
          uri = uri,
          id = id,
          name = name,
          artists = artists.map { SpotifyHomeSectionsCache.CachedArtistRef(it.id.orEmpty(), it.name) },
          albumName = albumName,
          imageUrl = imageUrl,
          extractedColorHex = extractedColorHex,
        )
      is SpotifyHomeFeedItem.Generic ->
        SpotifyHomeSectionsCache.CachedItem(
          kind = "generic",
          uri = uri,
          id = id,
          name = name,
          subtitle = subtitle,
          imageUrl = imageUrl,
          extractedColorHex = extractedColorHex,
          wrapperType = wrapperType,
          actionUri = actionUri,
        )
    }

  companion object {
    private const val TAG = "SpotifyCategoryCache"
    private const val FILE_PREFIX = "spotify_category_feed_"
    const val FRESH_TTL_MS = 24L * 60 * 60_000L // 1 day fresh disk cache
    const val STALE_MAX_MS = 7L * 24 * 60 * 60_000L
  }
}
