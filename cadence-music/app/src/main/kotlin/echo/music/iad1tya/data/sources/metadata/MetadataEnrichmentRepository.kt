package echo.music.iad1tya.data.sources.metadata

import android.content.Context
import echo.music.iad1tya.constants.DataSaverEnabledKey
import echo.music.iad1tya.data.sources.extra.ExtraAudioSources
import echo.music.iad1tya.data.sources.extra.SaavnRichCredits
import echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig
import echo.music.iad1tya.utils.OfflineModeController
import echo.music.iad1tya.utils.Wikipedia
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import echo.music.iad1tya.utils.runSuspendCatching
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

/**
 * Orchestrates optional, zero-login metadata enrichment (`MusicBrainz v2` + read-only `Wikidata`)
 * with:
 * - Zero Room schema migrations (persisted JSON cache in `files/metadata_enrichment_cache.json`)
 * - Negative caching (`FOUND`: 90 days, `NOT_FOUND`: 30 days, `ERROR`: 1 hour)
 * - OTA kill switches from [CadenceRemoteConfig]
 * - Offline / Data Saver / local file / podcast guards
 * - Hard 8s overall coroutine timeout & silent fallback (`null` on any failure)
 */
object MetadataEnrichmentRepository {
  private const val TAG = "MetadataEnrichment"
  private const val CACHE_FILE_NAME = "metadata_enrichment_cache.json"
  private const val STATUS_FOUND = "FOUND"
  private const val STATUS_NOT_FOUND = "NOT_FOUND"
  private const val STATUS_ERROR = "ERROR"

  private const val TTL_FOUND_MS = 90L * 24 * 60 * 60 * 1000L
  private const val TTL_NOT_FOUND_MS = 3L * 24 * 60 * 60 * 1000L
  private const val TTL_ERROR_MS = 60L * 60 * 1000L
  private const val LOOKUP_TIMEOUT_MS = 8_000L
  private const val MAX_CACHE_ENTRIES = 500

  @Serializable
  private data class CacheEntry(
    val status: String,
    val payloadJson: String? = null,
    val expiresAtMs: Long,
  )

  private val json = Json { ignoreUnknownKeys = true }
  private val memoryCache = ConcurrentHashMap<String, CacheEntry>()
  private val isrcByMediaId = ConcurrentHashMap<String, String>()
  private val writeLock = Any()
  @Volatile private var cacheFile: File? = null
  @Volatile private var appContext: Context? = null

  /** Records a verified ISRC (e.g. from Spotify) so MusicBrainz uses exact ISRC lookup. */
  fun recordKnownIsrc(songId: String, isrc: String?) {
    val cleanId = songId.trim()
    val cleanIsrc = isrc?.trim()?.uppercase()?.takeIf { it.length == 12 } ?: return
    if (cleanId.isNotBlank()) {
      if (isrcByMediaId.size > 500) isrcByMediaId.clear()
      isrcByMediaId[cleanId] = cleanIsrc
    }
  }

  fun getKnownIsrc(songId: String): String? = isrcByMediaId[songId.trim()]

  /** Pure deterministic merger combining MusicBrainz, JioSaavn, and iTunes fields by trust priority. */
  internal fun mergeTrackMetadata(
    mb: VerifiedTrackMetadata?,
    saavn: SaavnRichCredits?,
    itunes: ItunesTrackInfo?,
    knownIsrc: String? = null,
  ): VerifiedTrackMetadata? {
    if (mb == null && saavn == null && itunes == null) return null
    val badges =
      buildList {
        if (mb != null) add("MusicBrainz")
        if (saavn != null) add("JioSaavn")
        if (itunes != null) add("iTunes")
      }
    return VerifiedTrackMetadata(
      recordingMbid = mb?.recordingMbid.orEmpty(),
      artistMbid = mb?.artistMbid,
      isrc = mb?.isrc?.takeIf { it.isNotBlank() } ?: knownIsrc,
      albumTitle =
        mb?.albumTitle?.takeIf { it.isNotBlank() }
          ?: saavn?.album?.takeIf { it.isNotBlank() }
          ?: itunes?.albumTitle?.takeIf { it.isNotBlank() },
      releaseDate =
        mb?.releaseDate?.takeIf { it.isNotBlank() }
          ?: saavn?.releaseDate?.takeIf { it.isNotBlank() }
          ?: saavn?.year?.takeIf { it.isNotBlank() }
          ?: itunes?.releaseDate?.takeIf { it.isNotBlank() },
      recordLabel =
        mb?.recordLabel?.takeIf { it.isNotBlank() }
          ?: saavn?.label?.takeIf { it.isNotBlank() },
      songwriters = mb?.songwriters.orEmpty(),
      producers = mb?.producers.orEmpty(),
      durationMs = mb?.durationMs,
      composers = saavn?.composers.orEmpty(),
      lyricists = saavn?.lyricists.orEmpty(),
      genre = itunes?.genre?.takeIf { it.isNotBlank() },
      language = saavn?.language?.takeIf { it.isNotBlank() },
      copyright = saavn?.copyright?.takeIf { it.isNotBlank() },
      sourceBadges = badges,
    )
  }

  fun init(context: Context) {
    val ctx = context.applicationContext
    appContext = ctx
    MusicBrainzClient.init(ctx)
    WikidataClient.init(ctx)
    val file = File(ctx.filesDir, CACHE_FILE_NAME)
    cacheFile = file
    runCatching {
      if (file.exists() && file.length() > 0L) {
        val loaded = json.decodeFromString<Map<String, CacheEntry>>(file.readText())
        val now = System.currentTimeMillis()
        loaded.forEach { (k, v) ->
          if (v.expiresAtMs > now) {
            memoryCache[k] = v
          }
        }
      }
    }.onFailure {
      Timber.tag(TAG).w("Metadata cache reset after parse error: ${it.message}")
      memoryCache.clear()
    }
  }

  /**
   * Returns verified MusicBrainz track metadata for a non-local, non-podcast song, or `null` if
   * disabled, offline, Data Saver is ON, ambiguous, or unavailable.
   */
  suspend fun getTrackMetadata(
    songId: String,
    title: String,
    artist: String,
    durationMs: Long?,
    isLocal: Boolean = false,
    isEpisode: Boolean = false,
    isrc: String? = null,
  ): VerifiedTrackMetadata? =
    withContext(Dispatchers.IO) {
      if (songId.isBlank() || isLocal || isEpisode) return@withContext null
      if (songId.startsWith("LOCAL_") || songId.startsWith("navidrome_") || songId.startsWith("jellyfin_")) {
        return@withContext null
      }

      val cacheKey = "song:$songId"
      val now = System.currentTimeMillis()
      val cached = memoryCache[cacheKey]
      if (cached != null && cached.expiresAtMs > now) {
        return@withContext if (cached.status == STATUS_FOUND && cached.payloadJson != null) {
          runCatching { json.decodeFromString<VerifiedTrackMetadata>(cached.payloadJson) }.getOrNull()
        } else {
          null
        }
      }

      val effectiveIsrc = isrc?.takeIf { it.isNotBlank() } ?: isrcByMediaId[songId]
      val cachedSaavn = ExtraAudioSources.getCachedRichCredits(title, artist)
      val mbEnabled = CadenceRemoteConfig.current.enableMusicBrainz
      val online = canUseNetwork()

      if (!online) {
        return@withContext cachedSaavn?.let { mergeTrackMetadata(null, it, null, effectiveIsrc) }
      }

      // Fuse MusicBrainz (exact ISRC first) + JioSaavn rich credits in parallel, bounded to 8s.
      var mbResult: MetadataLookupResult<VerifiedTrackMetadata> = MetadataLookupResult.NotFound
      var saavnCredits: SaavnRichCredits? = cachedSaavn
      val lookupCompleted =
        withTimeoutOrNull(LOOKUP_TIMEOUT_MS) {
          coroutineScope {
            val mbDeferred =
              if (mbEnabled) {
                async {
                  MusicBrainzClient.instance.lookupTrack(
                    title = title,
                    artist = artist,
                    durationMs = durationMs,
                    isrc = effectiveIsrc,
                  )
                }
              } else {
                null
              }
            val saavnDeferred =
              if (saavnCredits == null) {
                async {
                  runSuspendCatching {
                    ExtraAudioSources.lookupRichCredits(
                      title = title,
                      artist = artist,
                      durationMs = durationMs,
                    )
                  }.getOrNull()
                }
              } else {
                null
              }
            mbResult = mbDeferred?.await() ?: MetadataLookupResult.NotFound
            if (saavnCredits == null) {
              saavnCredits = saavnDeferred?.await()
            }
          }
          true
        } ?: false
      if (!lookupCompleted && mbResult !is MetadataLookupResult.Found) {
        mbResult = MetadataLookupResult.Error
      }

      val mbData = (mbResult as? MetadataLookupResult.Found)?.data

      // Also enrich genre / missing album / missing release date via keyless iTunes Search once
      // per track (result is cached for 90 days).
      val itunesData =
        withTimeoutOrNull(4_500L) {
          runSuspendCatching {
            ItunesMetadataClient.lookupTrack(
              title = title,
              artist = artist,
              durationMs = durationMs,
            )
          }.getOrNull()
        }

      val merged = mergeTrackMetadata(mbData, saavnCredits, itunesData, effectiveIsrc)
      if (merged != null) {
        saveCache(
          key = cacheKey,
          entry =
            CacheEntry(
              status = STATUS_FOUND,
              payloadJson = json.encodeToString(merged),
              expiresAtMs = now + TTL_FOUND_MS,
            ),
        )
        merged
      } else if (mbResult is MetadataLookupResult.Error) {
        saveCache(
          key = cacheKey,
          entry = CacheEntry(status = STATUS_ERROR, expiresAtMs = now + TTL_ERROR_MS),
        )
        null
      } else {
        saveCache(
          key = cacheKey,
          entry = CacheEntry(status = STATUS_NOT_FOUND, expiresAtMs = now + TTL_NOT_FOUND_MS),
        )
        null
      }
    }

  /**
   * Returns verified Wikidata artist facts strictly resolved from a verified Wikipedia page title
   * or MusicBrainz artist ID — never via fuzzy name search.
   */
  suspend fun getArtistFacts(
    artistId: String,
    wikipediaPageTitle: String? = null,
    artistMbid: String? = null,
  ): VerifiedArtistFacts? =
    withContext(Dispatchers.IO) {
      if (artistId.isBlank() || artistId.startsWith("LOCAL_ARTIST_")) return@withContext null

      val cacheKey = "artist:$artistId"
      val now = System.currentTimeMillis()
      val cached = memoryCache[cacheKey]
      if (cached != null && cached.expiresAtMs > now) {
        return@withContext if (cached.status == STATUS_FOUND && cached.payloadJson != null) {
          runCatching { json.decodeFromString<VerifiedArtistFacts>(cached.payloadJson) }.getOrNull()
        } else {
          null
        }
      }

      if (!CadenceRemoteConfig.current.enableWikidata) return@withContext null
      if (!canUseNetwork()) return@withContext null

      val qId =
        withTimeoutOrNull(LOOKUP_TIMEOUT_MS) {
          val fromWiki =
            wikipediaPageTitle?.takeIf { it.isNotBlank() }?.let { Wikipedia.fetchWikibaseItem(it) }
          fromWiki
            ?: if (CadenceRemoteConfig.current.enableMusicBrainz && !artistMbid.isNullOrBlank()) {
              MusicBrainzClient.instance.fetchArtistWikidataId(artistMbid)
            } else {
              null
            }
        } ?: return@withContext null

      val result =
        withTimeoutOrNull(LOOKUP_TIMEOUT_MS) {
          WikidataClient.instance.fetchArtistFacts(qId)
        } ?: MetadataLookupResult.Error

      when (result) {
        is MetadataLookupResult.Found -> {
          saveCache(
            key = cacheKey,
            entry =
              CacheEntry(
                status = STATUS_FOUND,
                payloadJson = json.encodeToString(result.data),
                expiresAtMs = now + TTL_FOUND_MS,
              ),
          )
          result.data
        }
        MetadataLookupResult.NotFound -> {
          saveCache(
            key = cacheKey,
            entry = CacheEntry(status = STATUS_NOT_FOUND, expiresAtMs = now + TTL_NOT_FOUND_MS),
          )
          null
        }
        MetadataLookupResult.Error -> {
          saveCache(
            key = cacheKey,
            entry = CacheEntry(status = STATUS_ERROR, expiresAtMs = now + TTL_ERROR_MS),
          )
          null
        }
      }
    }

  private suspend fun canUseNetwork(): Boolean {
    if (OfflineModeController.isEffectivelyOffline.value) return false
    val ctx = appContext ?: return true
    val dataSaver = runCatching { ctx.dataStore.get(DataSaverEnabledKey, false) }.getOrDefault(false)
    return !dataSaver
  }

  private fun saveCache(key: String, entry: CacheEntry) {
    memoryCache[key] = entry
    val file = cacheFile ?: return
    synchronized(writeLock) {
      runCatching {
        if (memoryCache.size > MAX_CACHE_ENTRIES) {
          val now = System.currentTimeMillis()
          memoryCache.entries.removeIf { it.value.expiresAtMs <= now }
          while (memoryCache.size > MAX_CACHE_ENTRIES) {
            val firstKey = memoryCache.keys.firstOrNull() ?: break
            memoryCache.remove(firstKey)
          }
        }
        echo.music.iad1tya.utils.AtomicFileWriter.writeText(file, json.encodeToString(memoryCache.toMap()))
      }.onFailure {
        Timber.tag(TAG).w("Failed to persist metadata cache: ${it.message}")
      }
    }
  }
}
