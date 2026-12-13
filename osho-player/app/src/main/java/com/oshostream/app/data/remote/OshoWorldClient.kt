package com.oshostream.app.data.remote

import android.content.Context
import com.oshostream.app.data.local.EpisodeCacheEntity
import com.oshostream.app.data.local.OshoDao
import com.oshostream.app.data.local.OshoGenreClassifier
import com.oshostream.app.data.local.SeriesCacheEntity
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.SeriesDetailResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern
import java.util.zip.GZIPInputStream

@Serializable
private data class BundledCatalogRoot(val series: List<BundledSeries> = emptyList())

@Serializable
private data class BundledSeries(
    val slug: String = "",
    val title: String = "",
    val language: String = "hindi",
    val episodeCount: Int = 0,
    val imageUrl: String? = null,
    val firstEpisodeSlug: String = "",
    val episodes: List<BundledEpisode> = emptyList()
)

@Serializable
private data class BundledEpisode(
    val slug: String = "",
    val title: String = "",
    val index: Int = 1,
    val durationText: String = "",
    val audioUrl: String = "",
    val imageUrl: String? = null
)

class OshoWorldClient(
    private val context: Context,
    private val dao: OshoDao? = null
) {

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        })
        .cache(okhttp3.Cache(File(context.cacheDir, "oshoworld_http_cache"), 20L * 1024L * 1024L))
        .dns(ResilientDns())
        .connectionPool(ConnectionPool(24, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private class ResilientDns : Dns {
        private val cache = ConcurrentHashMap<String, Pair<List<InetAddress>, Long>>()

        override fun lookup(hostname: String): List<InetAddress> {
            val now = System.currentTimeMillis()
            cache[hostname]?.let { (addrs, ts) ->
                if (now - ts < 3 * 60_000L && addrs.isNotEmpty()) return addrs
            }
            return try {
                val resolved = Dns.SYSTEM.lookup(hostname)
                if (resolved.isNotEmpty()) {
                    cache[hostname] = resolved to now
                }
                resolved
            } catch (sysErr: UnknownHostException) {
                cache[hostname]?.let { (addrs, ts) ->
                    if (now - ts < 10 * 60_000L && addrs.isNotEmpty()) return addrs
                }
                val dohAddrs = resolveViaDoh(hostname)
                if (dohAddrs.isNotEmpty()) {
                    cache[hostname] = dohAddrs to now
                    dohAddrs
                } else {
                    throw sysErr
                }
            }
        }

        private fun resolveViaDoh(hostname: String): List<InetAddress> {
            val endpoints = listOf(
                "https://1.1.1.1/dns-query?name=$hostname&type=A",
                "https://8.8.8.8/resolve?name=$hostname&type=A"
            )
            for (ep in endpoints) {
                runCatching {
                    val conn = (URL(ep).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 1800
                        readTimeout = 1800
                        setRequestProperty("Accept", "application/dns-json")
                    }
                    conn.inputStream.buffered().use { stream ->
                        val rootObj = dohJson.parseToJsonElement(stream.bufferedReader().readText()).jsonObject
                        val answers = rootObj.arr("Answer")
                        if (answers != null) {
                            val list = mutableListOf<InetAddress>()
                            for (el in answers) {
                                val item = el as? JsonObject ?: continue
                                if (item.intVal("type") == 1) {
                                    val ip = item.str("data")
                                    if (!ip.isNullOrBlank()) list.add(InetAddress.getByName(ip))
                                }
                            }
                            if (list.isNotEmpty()) return list
                        }
                    }
                }
            }
            return emptyList()
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Volatile
    private var cachedBuildId: String? = null

    @Volatile
    private var cachedSitemapSlugs: List<String>? = null

    @Volatile
    private var cachedBundledCatalog: List<BundledSeries>? = null

    companion object {
        private val dohJson = Json { ignoreUnknownKeys = true }
        private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
        private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
        private fun JsonObject.str(key: String): String? =
            (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
        private fun JsonObject.intVal(key: String): Int? =
            (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.intOrNull

        private const val BASE_URL = "https://oshoworld.com"
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36"
        private const val SITEMAP_CACHE_FILE = "oshoworld_sitemap_slugs.txt"
        private const val SITEMAP_MAX_AGE_MS = 24 * 60 * 60 * 1000L
        private const val REMOTE_CATALOG_FILE = "osho_catalog_cdn.json"
        // Optional jsDelivr/GitHub raw URL pointing to catalog/osho_full_catalog.json.gz once pushed
        private const val REMOTE_CATALOG_GZ_URL = ""
    }

    @kotlin.OptIn(ExperimentalSerializationApi::class)
    private fun getBundledCatalog(): List<BundledSeries> {
        cachedBundledCatalog?.let { return it }
        return synchronized(this) {
            cachedBundledCatalog?.let { return@synchronized it }
            val cdnFile = File(context.filesDir, REMOTE_CATALOG_FILE)
            val cdnSeries = if (cdnFile.exists() && cdnFile.length() > 1024L) {
                runCatching {
                    cdnFile.inputStream().buffered().use { stream ->
                        json.decodeFromStream<BundledCatalogRoot>(stream).series
                    }
                }.getOrDefault(emptyList())
            } else emptyList()

            val loaded = if (cdnSeries.isNotEmpty()) {
                cdnSeries
            } else {
                runCatching {
                    context.assets.open("osho_catalog.json").buffered().use { stream ->
                        json.decodeFromStream<BundledCatalogRoot>(stream).series
                    }
                }.getOrDefault(emptyList())
            }
            cachedBundledCatalog = loaded
            loaded
        }
    }

    suspend fun syncRemoteCdnCatalogIfConfigured() = withContext(Dispatchers.IO) {
        if (REMOTE_CATALOG_GZ_URL.isBlank()) return@withContext
        val cdnFile = File(context.filesDir, REMOTE_CATALOG_FILE)
        val fresh = cdnFile.exists() && (System.currentTimeMillis() - cdnFile.lastModified() < 7 * 24 * 60 * 60 * 1000L)
        if (fresh) return@withContext
        runCatching {
            val req = Request.Builder().url(REMOTE_CATALOG_GZ_URL).header("User-Agent", USER_AGENT).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                resp.body?.byteStream()?.use { raw ->
                    GZIPInputStream(raw).bufferedReader().use { reader ->
                        val text = reader.readText()
                        if (text.contains("\"series\"")) {
                            cdnFile.writeText(text)
                            cachedBundledCatalog = null
                        }
                    }
                }
            }
        }
    }

    private fun getString(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} for $url")
            return resp.body?.string() ?: ""
        }
    }

    suspend fun getBuildId(forceRefresh: Boolean = false): String = withContext(Dispatchers.IO) {
        if (!forceRefresh && cachedBuildId != null) return@withContext cachedBuildId!!
        val html = getString(BASE_URL)
        val matcher = Pattern.compile("\"buildId\":\"([^\"]+)\"").matcher(html)
        val buildId = if (matcher.find()) {
            matcher.group(1)!!
        } else {
            val scriptMatcher = Pattern.compile("/_next/static/([^/]+)/_buildManifest\\.js").matcher(html)
            if (scriptMatcher.find()) scriptMatcher.group(1)!!
            else throw IllegalStateException("Could not resolve Osho World buildId")
        }
        cachedBuildId = buildId
        buildId
    }

    private suspend fun fetchNextData(slug: String): JsonObject = withContext(Dispatchers.IO) {
        val cleanSlug = slug.trimStart('/')
        var buildId = getBuildId()
        val url = "$BASE_URL/_next/data/$buildId/$cleanSlug.json"
        val body = try {
            getString(url)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            buildId = getBuildId(forceRefresh = true)
            getString("$BASE_URL/_next/data/$buildId/$cleanSlug.json")
        }
        json.parseToJsonElement(body).jsonObject
    }

    suspend fun fetchCatalogSeries(language: String = "all"): List<DiscourseSeries> =
        withContext(Dispatchers.IO) {
            val bundled = getBundledCatalog()
                .filter { language == "all" || it.language.equals(language, ignoreCase = true) }
                .map {
                    val genre = OshoGenreClassifier.classify(
                        title = it.title,
                        seriesTitle = it.slug.replace('-', ' '),
                        episodeCount = it.episodeCount,
                        isOshoSource = true
                    )
                    DiscourseSeries(
                        slug = it.slug,
                        title = it.title,
                        language = it.language,
                        episodeCount = it.episodeCount,
                        imageUrl = it.imageUrl,
                        primaryGenreId = genre.primaryL2Id,
                        subGenres = genre.orderedSubGenres,
                        spokenFormat = genre.spokenFormat.label
                    )
                }

            if (bundled.isNotEmpty()) {
                return@withContext bundled
            }

            // Live network fallback if bundled asset is missing
            val homeSlug = if (language == "english") "audio-series-home-english" else "audio-series-home-hindi"
            val root = fetchNextData(homeSlug)
            val pageData = root.obj("pageProps")
                ?.obj("data")
                ?.obj("pageData")
                ?: return@withContext emptyList()

            val items = pageData.arr("items") ?: return@withContext emptyList()
            items.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val slug = obj.str("slug") ?: return@mapNotNull null
                val title = obj.str("title") ?: slug
                val count = obj.intVal("count") ?: 0
                val genre = OshoGenreClassifier.classify(
                    title = title,
                    seriesTitle = slug.replace('-', ' '),
                    episodeCount = count,
                    isOshoSource = true
                )
                DiscourseSeries(
                    slug = slug,
                    title = title,
                    language = if (language == "all") "hindi" else language,
                    episodeCount = count,
                    imageUrl = resolveImageUrl(obj.str("image")),
                    primaryGenreId = genre.primaryL2Id,
                    subGenres = genre.orderedSubGenres,
                    spokenFormat = genre.spokenFormat.label
                )
            }
        }

    suspend fun getSitemapSlugs(forceRefresh: Boolean = false): List<String> = withContext(Dispatchers.IO) {
        if (!forceRefresh && cachedSitemapSlugs != null) return@withContext cachedSitemapSlugs!!
        val cacheFile = File(context.filesDir, SITEMAP_CACHE_FILE)
        if (!forceRefresh && cacheFile.exists() &&
            System.currentTimeMillis() - cacheFile.lastModified() < SITEMAP_MAX_AGE_MS
        ) {
            val lines = cacheFile.readLines().filter { it.isNotBlank() }
            if (lines.isNotEmpty()) {
                cachedSitemapSlugs = lines
                return@withContext lines
            }
        }

        val xml = getString("$BASE_URL/sitemap.xml")
        val matcher = Pattern.compile("<loc>https://oshoworld\\.com/+([^<]+)</loc>").matcher(xml)
        val slugs = mutableListOf<String>()
        while (matcher.find()) {
            val s = matcher.group(1)?.trim()?.trimEnd('/') ?: continue
            if (s.isNotBlank()) slugs.add(s)
        }
        if (slugs.isNotEmpty()) {
            cacheFile.writeText(slugs.joinToString("\n"))
            cachedSitemapSlugs = slugs
        }
        slugs
    }

    suspend fun searchCatalog(query: String, language: String = "all"): List<DiscourseSeries> =
        withContext(Dispatchers.IO) {
            val q = query.trim().lowercase()
            if (q.isBlank()) return@withContext emptyList()
            val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }

            // 1. Instant search across all 309 bundled series (title, slug, episode titles)
            val bundledMatches = getBundledCatalog().filter { s ->
                val langOk = language == "all" || s.language.equals(language, ignoreCase = true)
                if (!langOk) return@filter false
                val haystack = buildString {
                    append(s.title.lowercase()).append(' ')
                    append(s.slug.lowercase()).append(' ')
                    s.episodes.forEach { append(it.title.lowercase()).append(' ') }
                }
                tokens.all { haystack.contains(it) }
            }.map {
                DiscourseSeries(
                    slug = it.slug,
                    title = it.title,
                    language = it.language,
                    episodeCount = it.episodeCount,
                    imageUrl = it.imageUrl
                )
            }

            if (bundledMatches.size >= 20) return@withContext bundledMatches

            // 2. Supplement with sitemap search for any extra slugs
            val seenSlugs = bundledMatches.map { it.slug }.toHashSet()
            val sitemapSlugs = runCatching { getSitemapSlugs() }.getOrDefault(emptyList())
            val extra = sitemapSlugs.filter { slug ->
                if (slug in seenSlugs) return@filter false
                val lower = slug.lowercase()
                !lower.startsWith("product/") &&
                    !lower.startsWith("wp-content/") &&
                    tokens.all { lower.contains(it) } &&
                    (lower.contains("-by-osho") || Regex("-\\d+-\\d+$").containsMatchIn(lower))
            }.take(25).map { slug ->
                DiscourseSeries(
                    slug = slug,
                    title = prettifySlug(slug),
                    language = "osho",
                    episodeCount = 0,
                    imageUrl = null
                )
            }

            bundledMatches + extra
        }

    suspend fun fetchSeriesDetail(seriesSlug: String): SeriesDetailResult = withContext(Dispatchers.IO) {
        val sevenDaysMs = 7L * 24 * 60 * 60 * 1000L
        val cachedSeries = dao?.getSeriesCache(seriesSlug)
        val cachedEpisodes = dao?.getEpisodesForSeries(seriesSlug).orEmpty()
        if (cachedSeries != null && cachedEpisodes.isNotEmpty() &&
            System.currentTimeMillis() - cachedSeries.lastSyncedAt < sevenDaysMs
        ) {
            return@withContext SeriesDetailResult(
                series = DiscourseSeries(
                    slug = cachedSeries.slug,
                    title = cachedSeries.title,
                    language = cachedSeries.language,
                    episodeCount = maxOf(cachedSeries.episodeCount, cachedEpisodes.size),
                    imageUrl = cachedSeries.imageUrl
                ),
                episodes = cachedEpisodes.map {
                    DiscourseEpisode(
                        slug = it.slug,
                        seriesSlug = it.seriesSlug,
                        seriesTitle = it.seriesTitle,
                        title = it.title,
                        index = it.episodeIndex,
                        durationText = it.durationText,
                        durationMs = it.durationMs,
                        audioUrl = resolveAudioUrl(it.audioUrl),
                        imageUrl = it.imageUrl,
                        description = it.description,
                        language = it.language
                    )
                }
            )
        }

        val bundled = getBundledCatalog().firstOrNull { it.slug == seriesSlug }
        if (bundled != null && bundled.episodes.isNotEmpty()) {
            val initialEpisodes = bundled.episodes.map { ep ->
                DiscourseEpisode(
                    slug = ep.slug,
                    seriesSlug = bundled.slug,
                    seriesTitle = bundled.title,
                    title = ep.title,
                    index = ep.index,
                    durationText = ep.durationText,
                    durationMs = parseDurationMs(ep.durationText),
                    audioUrl = resolveAudioUrl(ep.audioUrl),
                    imageUrl = ep.imageUrl ?: bundled.imageUrl,
                    language = bundled.language
                )
            }
            val expanded = expandRemainingEpisodes(
                seriesSlug = bundled.slug,
                seriesTitle = bundled.title,
                language = bundled.language,
                seriesImage = bundled.imageUrl,
                total = bundled.episodeCount,
                initialEpisodes = initialEpisodes
            )
            val res = SeriesDetailResult(
                series = DiscourseSeries(
                    slug = bundled.slug,
                    title = bundled.title,
                    language = bundled.language,
                    episodeCount = maxOf(bundled.episodeCount, expanded.size),
                    imageUrl = bundled.imageUrl
                ),
                episodes = expanded
            )
            persistSeriesToRoom(res)
            return@withContext res
        }

        // Live fetch fallback for series not in bundled catalog
        val root = fetchNextData(seriesSlug)
        val pageData = root.obj("pageProps")
            ?.obj("data")
            ?.obj("pageData")
            ?: throw IllegalStateException("Series not found: $seriesSlug")

        val audioDataObj = pageData.obj("audioData")
        if (audioDataObj != null && pageData.arr("listData") == null) {
            val ep = parseAudioData(audioDataObj, seriesSlug, prettifySlug(seriesSlug), 1)
            val series = DiscourseSeries(seriesSlug, ep.title, ep.language, 1, ep.imageUrl)
            return@withContext SeriesDetailResult(series, listOf(ep))
        }

        val cat = pageData.obj("categoryData")
        val seriesTitle = cat?.str("title") ?: prettifySlug(seriesSlug)
        val language = cat?.str("language") ?: "hindi"
        val total = pageData.intVal("total") ?: 0
        val listData = pageData.arr("listData")

        val episodes = mutableListOf<DiscourseEpisode>()
        var seriesImage: String? = null

        if (listData != null) {
            for (el in listData) {
                val obj = el as? JsonObject ?: continue
                val epSlug = obj.str("slug") ?: continue
                val epTitle = obj.str("title") ?: prettifySlug(epSlug)
                val index = obj.intVal("audio_index") ?: (episodes.size + 1)
                val durText = obj.str("duration") ?: "00:00"
                val file = obj.str("file") ?: ""
                val img = resolveImageUrl(obj.str("imageFile"))
                if (seriesImage == null && img != null && !img.contains("no_image")) {
                    seriesImage = img
                }
                episodes.add(
                    DiscourseEpisode(
                        slug = epSlug,
                        seriesSlug = seriesSlug,
                        seriesTitle = seriesTitle,
                        title = epTitle,
                        index = index,
                        durationText = durText,
                        durationMs = parseDurationMs(durText),
                        audioUrl = resolveAudioUrl(file),
                        imageUrl = img,
                        language = language
                    )
                )
            }
        }

        val expanded = expandRemainingEpisodes(
            seriesSlug = seriesSlug,
            seriesTitle = seriesTitle,
            language = language,
            seriesImage = seriesImage,
            total = total,
            initialEpisodes = episodes
        )
        val series = DiscourseSeries(
            slug = seriesSlug,
            title = seriesTitle,
            language = language,
            episodeCount = maxOf(total, expanded.size),
            imageUrl = seriesImage
        )
        val res = SeriesDetailResult(series, expanded)
        persistSeriesToRoom(res)
        res
    }

    private suspend fun persistSeriesToRoom(result: SeriesDetailResult) {
        val d = dao ?: return
        runCatching {
            val existing = d.getEpisodesForSeries(result.series.slug).associateBy { it.slug }
            d.upsertSeriesCache(
                SeriesCacheEntity(
                    slug = result.series.slug,
                    title = result.series.title,
                    language = result.series.language,
                    episodeCount = result.series.episodeCount,
                    imageUrl = result.series.imageUrl
                )
            )
            d.upsertEpisodes(
                result.episodes.map { ep ->
                    val prev = existing[ep.slug]
                    EpisodeCacheEntity(
                        slug = ep.slug,
                        seriesSlug = ep.seriesSlug,
                        seriesTitle = ep.seriesTitle,
                        title = ep.title,
                        episodeIndex = ep.index,
                        durationText = ep.durationText.ifBlank { prev?.durationText ?: "" },
                        durationMs = if (ep.durationMs > 0) ep.durationMs else (prev?.durationMs ?: 0L),
                        audioUrl = ep.audioUrl.ifBlank { prev?.audioUrl ?: "" },
                        imageUrl = ep.imageUrl ?: prev?.imageUrl ?: result.series.imageUrl,
                        description = ep.description.ifBlank { prev?.description ?: "" },
                        language = ep.language
                    )
                }
            )
        }
    }

    private suspend fun expandRemainingEpisodes(
        seriesSlug: String,
        seriesTitle: String,
        language: String,
        seriesImage: String?,
        total: Int,
        initialEpisodes: List<DiscourseEpisode>
    ): List<DiscourseEpisode> {
        val episodes = initialEpisodes.toMutableList()
        if (total > episodes.size && episodes.isNotEmpty()) {
            val firstEpSlug = episodes.first().slug
            val basePrefix = firstEpSlug.replace(Regex("-\\d+$"), "")
            val padWidth = Regex("-(\\d+)$").find(firstEpSlug)?.groupValues?.get(1)?.length ?: 2
            val existingSlugs = episodes.map { it.slug }.toMutableSet()

            val sitemapSlugs = runCatching { getSitemapSlugs() }.getOrDefault(emptyList())
            val matchedFromSitemap = sitemapSlugs.filter {
                it.startsWith("$basePrefix-") && Regex("^${Regex.escape(basePrefix)}-\\d+$").matches(it)
            }

            if (matchedFromSitemap.isNotEmpty()) {
                for (s in matchedFromSitemap) {
                    if (existingSlugs.add(s)) {
                        val num = s.substringAfterLast("-").toIntOrNull() ?: (episodes.size + 1)
                        episodes.add(
                            DiscourseEpisode(
                                slug = s,
                                seriesSlug = seriesSlug,
                                seriesTitle = seriesTitle,
                                title = "${prettifySlug(basePrefix)} ${num.toString().padStart(padWidth, '0')}",
                                index = num,
                                durationText = "",
                                durationMs = 0L,
                                audioUrl = "",
                                imageUrl = seriesImage,
                                language = language
                            )
                        )
                    }
                }
            }

            // Ensure any remaining index up to total is also available
            if (episodes.size < total) {
                for (i in 1..total) {
                    val numStr = i.toString().padStart(padWidth, '0')
                    val candidateSlug = "$basePrefix-$numStr"
                    if (existingSlugs.add(candidateSlug)) {
                        episodes.add(
                            DiscourseEpisode(
                                slug = candidateSlug,
                                seriesSlug = seriesSlug,
                                seriesTitle = seriesTitle,
                                title = "${prettifySlug(basePrefix)} $numStr",
                                index = i,
                                durationText = "",
                                durationMs = 0L,
                                audioUrl = "",
                                imageUrl = seriesImage,
                                language = language
                            )
                        )
                    }
                }
            }
        }
        return episodes.sortedBy { it.index }
    }

    suspend fun fetchEpisodeDetail(
        episodeSlug: String,
        seriesSlug: String,
        seriesTitle: String,
        fallbackIndex: Int = 1
    ): DiscourseEpisode = withContext(Dispatchers.IO) {
        val cached = dao?.getEpisodeCache(episodeSlug)
        if (cached != null && cached.audioUrl.isNotBlank() && cached.description.isNotBlank()) {
            return@withContext DiscourseEpisode(
                slug = cached.slug,
                seriesSlug = cached.seriesSlug,
                seriesTitle = cached.seriesTitle,
                title = cached.title,
                index = cached.episodeIndex,
                durationText = cached.durationText,
                durationMs = cached.durationMs,
                audioUrl = resolveAudioUrl(cached.audioUrl),
                imageUrl = cached.imageUrl,
                description = cached.description,
                language = cached.language
            )
        }

        val root = fetchNextData(episodeSlug)
        val audioData = root.obj("pageProps")
            ?.obj("data")
            ?.obj("pageData")
            ?.obj("audioData")
            ?: throw IllegalStateException("Episode not found: $episodeSlug")

        val parsed = parseAudioData(audioData, seriesSlug, seriesTitle, fallbackIndex)
        val finalEp = if (parsed.imageUrl.isNullOrBlank()) parsed.copy(imageUrl = cached?.imageUrl) else parsed
        dao?.upsertEpisodes(
            listOf(
                EpisodeCacheEntity(
                    slug = finalEp.slug,
                    seriesSlug = finalEp.seriesSlug,
                    seriesTitle = finalEp.seriesTitle,
                    title = finalEp.title,
                    episodeIndex = finalEp.index,
                    durationText = finalEp.durationText,
                    durationMs = finalEp.durationMs,
                    audioUrl = finalEp.audioUrl,
                    imageUrl = finalEp.imageUrl,
                    description = finalEp.description,
                    language = finalEp.language
                )
            )
        )
        finalEp
    }

    /**
     * Background-hydrates unpopulated Osho Ep 11+ metadata (`audioUrl`, `durationText`, `durationMs`)
     * with bounded concurrency and stores results permanently in `episode_cache` so future opens
     * and taps play immediately without blocking on HTML parsing.
     */
    suspend fun hydrateSeriesEpisodesBackground(
        seriesSlug: String,
        episodes: List<DiscourseEpisode>,
        maxHydrate: Int = 40,
        onBatchUpdated: (List<DiscourseEpisode>) -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        val missing = episodes.filter { it.audioUrl.isBlank() }.take(maxHydrate.coerceIn(1, 40))
        if (missing.isEmpty()) return@withContext
        val sem = Semaphore(4)
        val resolvedBySlug = ConcurrentHashMap<String, DiscourseEpisode>()
        coroutineScope {
            missing.map { ep ->
                async {
                    sem.withPermit {
                        runCatching {
                            val fetched = fetchEpisodeDetail(ep.slug, seriesSlug, ep.seriesTitle, ep.index)
                            if (fetched.audioUrl.isNotBlank()) {
                                val enriched = if (fetched.imageUrl.isNullOrBlank()) fetched.copy(imageUrl = ep.imageUrl) else fetched
                                resolvedBySlug[ep.slug] = enriched
                            }
                        }
                    }
                }
            }.awaitAll()
        }
        if (resolvedBySlug.isNotEmpty()) {
            val merged = episodes.map { resolvedBySlug[it.slug] ?: it }
            onBatchUpdated(merged)
        }
    }

    private fun parseAudioData(
        obj: JsonObject,
        seriesSlug: String,
        seriesTitle: String,
        fallbackIndex: Int
    ): DiscourseEpisode {
        val slug = obj.str("slug") ?: ""
        val title = obj.str("title") ?: prettifySlug(slug)
        val durText = obj.str("duration") ?: "00:00"
        val file = obj.str("audioFile") ?: obj.str("file") ?: ""
        val img = resolveImageUrl(obj.str("imageFile"))
        val desc = obj.str("description")
            ?.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            ?.replace(Regex("<[^>]+>"), "")
            ?.trim() ?: ""
        val lang = obj.str("language") ?: "hindi"
        val index = slug.substringAfterLast("-").toIntOrNull() ?: fallbackIndex

        return DiscourseEpisode(
            slug = slug,
            seriesSlug = seriesSlug,
            seriesTitle = seriesTitle,
            title = title,
            index = index,
            durationText = durText,
            durationMs = parseDurationMs(durText),
            audioUrl = resolveAudioUrl(file),
            imageUrl = img,
            description = desc,
            language = lang
        )
    }

    private fun resolveAudioUrl(path: String): String {
        val clean = path.trim()
        if (clean.isBlank()) return ""
        val full = if (clean.startsWith("http")) clean
        else "$BASE_URL/${clean.trimStart('/')}"
        return full.replace(" ", "%20")
    }

    private fun resolveImageUrl(path: String?): String? {
        if (path.isNullOrBlank()) return null
        if (path.contains("no_image")) return null
        return if (path.startsWith("http")) path
        else "$BASE_URL/${path.trimStart('/')}"
    }

    private fun prettifySlug(slug: String): String {
        return slug.split("-")
            .filter { it.isNotBlank() && it != "by" && it != "osho" }
            .joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercase() }
            }
    }

    private fun parseDurationMs(text: String): Long {
        val parts = text.trim().split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            1 -> parts[0] * 1000L
            else -> 0L
        }
    }
}
