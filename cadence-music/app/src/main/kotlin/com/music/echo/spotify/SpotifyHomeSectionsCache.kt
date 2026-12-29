package com.music.echo.spotify

import android.content.Context
import echo.music.iad1tya.spotify.models.SpotifyHomeFeed
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection
import echo.music.iad1tya.spotify.models.SpotifySimpleArtist
import java.io.File
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

/**
 * Account-scoped persistent cache for Spotify Home music sections (Mixes, Playlists, Radios,
 * Made for you, Jump back in, etc.).
 *
 * Scoped by `sha256(sp_dc).take(12)` so switching or disconnecting Spotify accounts never bleeds
 * sections between users. Fresh for 30 minutes; serves stale data up to 7 days on cold start or
 * transient network failures.
 */
class SpotifyHomeSectionsCache(context: Context) {

  @Serializable
  data class CachedArtistRef(
    val id: String,
    val name: String,
  )

  @Serializable
  data class CachedItem(
    val kind: String, // "playlist" | "album" | "artist" | "track" | "generic"
    val uri: String,
    val id: String,
    val name: String,
    val description: String? = null,
    val format: String? = null,
    val totalCount: Int = 0,
    val imageUrl: String? = null,
    val extractedColorHex: String? = null,
    val ownerName: String? = null,
    val madeForUsername: String? = null,
    val albumType: String? = null,
    val artists: List<CachedArtistRef> = emptyList(),
    val albumName: String? = null,
    val subtitle: String? = null,
    val wrapperType: String? = null,
    val actionUri: String? = null,
  ) {
    fun toModel(): SpotifyHomeFeedItem =
      when (kind) {
        "album" ->
          SpotifyHomeFeedItem.Album(
            uri = uri,
            id = id,
            name = name,
            albumType = albumType,
            artists = artists.map { SpotifySimpleArtist(id = it.id, name = it.name) },
            imageUrl = imageUrl,
          )
        "artist" ->
          SpotifyHomeFeedItem.Artist(
            uri = uri,
            id = id,
            name = name,
            imageUrl = imageUrl,
          )
        "track" ->
          SpotifyHomeFeedItem.Track(
            uri = uri,
            id = id,
            name = name,
            artists = artists.map { SpotifySimpleArtist(id = it.id, name = it.name) },
            albumName = albumName,
            imageUrl = imageUrl,
            extractedColorHex = extractedColorHex,
          )
        "generic" ->
          SpotifyHomeFeedItem.Generic(
            uri = uri,
            id = id,
            name = name,
            subtitle = subtitle,
            imageUrl = imageUrl,
            extractedColorHex = extractedColorHex,
            wrapperType = wrapperType ?: "Unknown",
            actionUri = actionUri,
          )
        else ->
          SpotifyHomeFeedItem.Playlist(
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
      }
  }

  @Serializable
  data class CachedSection(
    val sectionUri: String,
    val title: String,
    val typename: String,
    val totalCount: Int,
    val items: List<CachedItem>,
    val headerEntityName: String? = null,
    val headerEntityUri: String? = null,
    val headerEntityImageUrl: String? = null,
  ) {
    fun toModel(): SpotifyHomeFeedSection =
      SpotifyHomeFeedSection(
        sectionUri = sectionUri,
        title = title,
        typename = typename,
        totalCount = totalCount,
        items = items.map { it.toModel() },
        headerEntityName = headerEntityName,
        headerEntityUri = headerEntityUri,
        headerEntityImageUrl = headerEntityImageUrl,
      )
  }

  @Serializable
  data class Envelope(
    val accountKey: String,
    val updatedAtMs: Long,
    val source: String = "home_gql",
    val greeting: String? = null,
    val sections: List<CachedSection> = emptyList(),
  ) {
    fun isFresh(nowMs: Long = System.currentTimeMillis()): Boolean =
      echo.music.iad1tya.utils.AtomicFileWriter.withinWindow(nowMs, updatedAtMs, TTL_MS)

    fun isUsable(nowMs: Long = System.currentTimeMillis()): Boolean =
      sections.isNotEmpty() &&
        echo.music.iad1tya.utils.AtomicFileWriter.withinWindow(nowMs, updatedAtMs, STALE_MAX_MS)
  }

  @Serializable
  data class ArchivedMix(
    val id: String,
    val uri: String,
    val name: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val ownerName: String? = null,
    val seenAtMs: Long,
  )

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
      val file = File(cacheDir, "spotify_home_sections_$accountKey.json")
      if (!file.isFile) return null
      json.decodeFromString<Envelope>(file.readText())
    }.onFailure { Timber.tag(TAG).w("Failed reading Spotify home sections cache: ${it.message}") }
      .getOrNull()

  fun writeFromHomeFeed(accountKey: String, feed: SpotifyHomeFeed): List<SpotifyHomeFeedSection> {
    val filtered = filterMusicSections(feed.sections)
    writeSections(
      accountKey = accountKey,
      sections = filtered,
      source = "home_gql",
      greeting = feed.greeting,
    )
    return filtered
  }

  fun writeSections(
    accountKey: String,
    sections: List<SpotifyHomeFeedSection>,
    source: String,
    greeting: String? = null,
  ) {
    val cleaned = filterMusicSections(sections)
    if (cleaned.isEmpty()) return

    val cachedSections =
      cleaned.map { section ->
        CachedSection(
          sectionUri = section.sectionUri.ifBlank { section.title.orEmpty() },
          title = section.title.orEmpty().trim(),
          typename = section.typename,
          totalCount = section.totalCount.coerceAtLeast(section.items.size),
          items = section.items.map { it.toCachedItem() },
          headerEntityName = section.headerEntityName,
          headerEntityUri = section.headerEntityUri,
          headerEntityImageUrl = section.headerEntityImageUrl,
        )
      }

    runCatching {
      val target = File(cacheDir, "spotify_home_sections_$accountKey.json")
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(
        target,
        json.encodeToString(
          Envelope(
            accountKey = accountKey,
            updatedAtMs = System.currentTimeMillis(),
            source = source,
            greeting = greeting,
            sections = cachedSections,
          ),
        ),
      )
    }.onFailure { Timber.tag(TAG).w("Failed writing Spotify home sections cache: ${it.message}") }

    if (source == "home_gql") {
      appendToArchive(accountKey, cleaned)
    }
  }

  private fun appendToArchive(accountKey: String, sections: List<SpotifyHomeFeedSection>) {
    val now = System.currentTimeMillis()
    val incoming =
      sections
        .flatMap { it.items }
        .filterIsInstance<SpotifyHomeFeedItem.Playlist>()
        .filter { it.id.isNotBlank() && it.name.isNotBlank() }
    if (incoming.isEmpty()) return

    runCatching {
      val existing = readArchive(accountKey)
      val byId = LinkedHashMap<String, ArchivedMix>(existing.size + incoming.size)
      for (item in incoming) {
        byId[item.id] =
          ArchivedMix(
            id = item.id,
            uri = item.uri,
            name = item.name,
            description = item.description,
            imageUrl = item.imageUrl,
            ownerName = item.ownerName,
            seenAtMs = now,
          )
      }
      for (old in existing) {
        byId.putIfAbsent(old.id, old)
      }
      val merged = byId.values.sortedByDescending { it.seenAtMs }.take(MAX_ARCHIVE_ITEMS)
      val target = File(cacheDir, "spotify_mixes_archive_$accountKey.json")
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(target, json.encodeToString(merged))
    }.onFailure { Timber.tag(TAG).w("Failed updating Spotify mixes archive: ${it.message}") }
  }

  fun readArchive(accountKey: String): List<ArchivedMix> =
    runCatching {
      val file = File(cacheDir, "spotify_mixes_archive_$accountKey.json")
      if (!file.isFile) return emptyList()
      json.decodeFromString<List<ArchivedMix>>(file.readText())
    }.onFailure { Timber.tag(TAG).w("Failed reading Spotify mixes archive: ${it.message}") }
      .getOrDefault(emptyList())

  fun clearArchive(accountKey: String) {
    runCatching {
      File(cacheDir, "spotify_mixes_archive_$accountKey.json").delete()
    }
  }

  fun writePodcastSections(accountKey: String, sections: List<SpotifyHomeFeedSection>) {
    if (sections.isEmpty()) return
    val cachedSections =
      sections.map { section ->
        CachedSection(
          sectionUri = section.sectionUri.ifBlank { section.title.orEmpty() },
          title = section.title.orEmpty().trim(),
          typename = section.typename,
          totalCount = section.totalCount.coerceAtLeast(section.items.size),
          items = section.items.map { it.toCachedItem() },
          headerEntityName = section.headerEntityName,
          headerEntityUri = section.headerEntityUri,
          headerEntityImageUrl = section.headerEntityImageUrl,
        )
      }
    runCatching {
      val target = File(cacheDir, "spotify_podcast_sections_$accountKey.json")
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(
        target,
        json.encodeToString(
          Envelope(
            accountKey = accountKey,
            updatedAtMs = System.currentTimeMillis(),
            source = "home_gql_podcasts",
            sections = cachedSections,
          ),
        ),
      )
    }.onFailure { Timber.tag(TAG).w("Failed writing Spotify podcast cache: ${it.message}") }
  }

  fun readPodcastSections(accountKey: String): List<SpotifyHomeFeedSection> =
    runCatching {
      val file = File(cacheDir, "spotify_podcast_sections_$accountKey.json")
      if (!file.isFile) return emptyList()
      json.decodeFromString<Envelope>(file.readText()).sections.map { it.toModel() }
    }.onFailure { Timber.tag(TAG).w("Failed reading Spotify podcast cache: ${it.message}") }
      .getOrDefault(emptyList())

  private fun SpotifyHomeFeedItem.toCachedItem(): CachedItem =
    when (this) {
      is SpotifyHomeFeedItem.Playlist ->
        CachedItem(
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
        CachedItem(
          kind = "album",
          uri = uri,
          id = id,
          name = name,
          albumType = albumType,
          artists = artists.map { CachedArtistRef(id = it.id.orEmpty(), name = it.name) },
          imageUrl = imageUrl,
        )
      is SpotifyHomeFeedItem.Artist ->
        CachedItem(
          kind = "artist",
          uri = uri,
          id = id,
          name = name,
          imageUrl = imageUrl,
        )
      is SpotifyHomeFeedItem.Track ->
        CachedItem(
          kind = "track",
          uri = uri,
          id = id,
          name = name,
          artists = artists.map { CachedArtistRef(id = it.id.orEmpty(), name = it.name) },
          albumName = albumName,
          imageUrl = imageUrl,
          extractedColorHex = extractedColorHex,
        )
      is SpotifyHomeFeedItem.Generic ->
        CachedItem(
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
    private const val TAG = "SpotifyHomeSectionsCache"
    private const val TTL_MS = 30 * 60 * 1000L
    private const val STALE_MAX_MS = 7L * 24 * 60 * 60 * 1000L
    private const val MAX_ARCHIVE_ITEMS = 120

    // Word-boundary matchers for genuine non-music spoken/book shelves so music titles like
    // "Showstoppers", "Bookmarked", or "Greatest Showman" are never accidentally discarded.
    val NON_MUSIC_SECTION_REGEX =
      Regex(
        """(?i)\b(podcasts?|episodes?|audiobooks?|spoken\s+word|your\s+shows|top\s+shows|popular\s+shows|featured\s+shows|comedy\s+shows|news\s+shows|shows\s+to\s+try)\b""",
      )

    fun isNonMusicSectionTitle(title: String?): Boolean {
      val clean = title?.replace('\u00A0', ' ')?.trim().orEmpty()
      if (clean.isBlank()) return false
      return NON_MUSIC_SECTION_REGEX.containsMatchIn(clean)
    }

    /**
     * Keep every music section Spotify returns; drop only genuine podcast/episode/audiobook shelves.
     * Preserves distinct personalized rows (e.g. "Made for you" vs "Made for <Name>" vs
     * "For fans of <Artist>") while deduplicating identical normalized titles.
     */
    fun filterMusicSections(sections: List<SpotifyHomeFeedSection>): List<SpotifyHomeFeedSection> {
      data class MergedBucket(
        val sectionUri: String,
        val title: String,
        val typename: String,
        var headerEntityName: String? = null,
        var headerEntityUri: String? = null,
        var headerEntityImageUrl: String? = null,
        val items: MutableList<SpotifyHomeFeedItem> = mutableListOf(),
        val seenKeys: MutableSet<String> = mutableSetOf(),
      )

      fun normalizeSectionKey(raw: String): String =
        raw
          .replace('\u00A0', ' ')
          .lowercase()
          .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
          .replace(Regex("\\s+"), " ")
          .trim()

      val merged = LinkedHashMap<String, MergedBucket>()

      for (section in sections) {
        val rawTitle = section.title?.replace('\u00A0', ' ')?.trim().orEmpty()
        if (rawTitle.isBlank() || section.items.isEmpty()) continue
        if (isNonMusicSectionTitle(rawTitle)) continue
        val baseKey = normalizeSectionKey(rawTitle)
        if (baseKey.isBlank()) continue
        // Keep each 1-item HomeFeedBaselineSectionData spotlight ("Made for you", "More like ...",
        // "Based on your recent listening") as its own distinct Featured Preview Card — exactly
        // like mobile Spotify — instead of collapsing them into a single flat carousel.
        val mergeKey =
          if (section.typename == "HomeFeedBaselineSectionData" && section.items.size == 1) {
            val itemKey = section.items.first().uri.ifBlank { section.sectionUri }
            "$baseKey::baseline::$itemKey"
          } else {
            baseKey
          }

        val bucket =
          merged.getOrPut(mergeKey) {
            MergedBucket(
              sectionUri = section.sectionUri.ifBlank { rawTitle },
              title = rawTitle,
              typename = section.typename,
              headerEntityName = section.headerEntityName,
              headerEntityUri = section.headerEntityUri,
              headerEntityImageUrl = section.headerEntityImageUrl,
            )
          }
        if (bucket.headerEntityName.isNullOrBlank() && !section.headerEntityName.isNullOrBlank()) {
          bucket.headerEntityName = section.headerEntityName
        }
        if (bucket.headerEntityUri.isNullOrBlank() && !section.headerEntityUri.isNullOrBlank()) {
          bucket.headerEntityUri = section.headerEntityUri
        }
        if (bucket.headerEntityImageUrl.isNullOrBlank() && !section.headerEntityImageUrl.isNullOrBlank()) {
          bucket.headerEntityImageUrl = section.headerEntityImageUrl
        }

        for (item in section.items) {
          val dedupeKey =
            item.uri.takeIf { it.isNotBlank() }
              ?: "${item::class.simpleName}:${item.hashCode()}"
          if (bucket.seenKeys.add(dedupeKey)) {
            bucket.items.add(item)
          }
        }
      }

      // Zero-drop rule: keep EVERY non-empty music section (including 1-item drops like
      // "Recently played", "More like Jagjit Singh", or any future editorial spotlight Spotify adds).
      // Only genuine podcast/episode/audiobook shelves and HomeShortsSectionData (QuickResume 2x4) are excluded.
      return merged.values
        .filter { bucket ->
          bucket.items.isNotEmpty() && bucket.typename != "HomeShortsSectionData"
        }
        .map { b ->
          SpotifyHomeFeedSection(
            sectionUri = b.sectionUri,
            title = b.title,
            typename = b.typename,
            totalCount = b.items.size,
            items = b.items,
            headerEntityName = b.headerEntityName,
            headerEntityUri = b.headerEntityUri,
            headerEntityImageUrl = b.headerEntityImageUrl,
          )
        }
    }

    /** Extract podcast/show sections instead of discarding them, for the Podcast tab. */
    fun extractPodcastSections(sections: List<SpotifyHomeFeedSection>): List<SpotifyHomeFeedSection> =
      sections.filter { section ->
        val title = section.title?.trim().orEmpty()
        if (title.isBlank() || section.items.isEmpty()) return@filter false
        isNonMusicSectionTitle(title)
      }

    fun clearAll(context: Context) {
      runCatching {
        val dir = File(context.applicationContext.filesDir, "rec_cache")
        dir.listFiles()
          ?.filter {
            it.name.startsWith("spotify_home_sections_") ||
              it.name.startsWith("spotify_podcast_sections_") ||
              it.name.startsWith("spotify_mixes_archive_")
          }
          ?.forEach { it.delete() }
      }
    }
  }
}
