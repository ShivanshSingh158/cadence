package com.oshostream.app.data.remote

import com.oshostream.app.data.local.OshoGenreClassifier
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.SeriesDetailResult
import java.io.InputStream
import java.io.StringReader
import java.util.concurrent.TimeUnit
import javax.xml.parsers.SAXParser
import javax.xml.parsers.SAXParserFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

object PodcastRssParser {
  private const val MAX_RSS_EPISODES = 500
  private const val MAX_KNOWN_FEEDS = 512
  private const val MAX_CACHED_EPISODES = 4000
  private val HTML_TAG_REGEX = Regex("<[^>]+>")
  private val WHITESPACE_REGEX = Regex("\\s+")
  private val knownFeedUrlBySlug: MutableMap<String, String> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
          size > MAX_KNOWN_FEEDS
      }
    )
  private val cachedEpisodeBySlug: MutableMap<String, DiscourseEpisode> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, DiscourseEpisode>(256, 0.75f, true) {
        override fun removeEldestEntry(
          eldest: MutableMap.MutableEntry<String, DiscourseEpisode>?
        ): Boolean = size > MAX_CACHED_EPISODES
      }
    )
  private val legacyAliasToStableSlug: MutableMap<String, String> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, String>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
          size > MAX_CACHED_EPISODES
      }
    )

  private val saxParserFactory: SAXParserFactory by lazy {
    SAXParserFactory.newInstance().apply {
      isNamespaceAware = false
      runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
      runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
      runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }
  }
  private val threadLocalParser: ThreadLocal<SAXParser> =
    ThreadLocal.withInitial { saxParserFactory.newSAXParser() }

  fun registerKnownFeedUrl(feedUrl: String): String {
    val clean = feedUrl.trim()
    val slug = seriesSlugForFeedUrl(clean)
    if (clean.startsWith("http", true)) {
      knownFeedUrlBySlug[slug] = clean
    }
    return slug
  }

  fun resolveFeedUrl(seriesSlug: String): String? = knownFeedUrlBySlug[seriesSlug]

  fun resolveCachedEpisode(episodeSlug: String): DiscourseEpisode? {
    cachedEpisodeBySlug[episodeSlug]?.let { return it }
    val stable = legacyAliasToStableSlug[episodeSlug] ?: return null
    return cachedEpisodeBySlug[stable]
  }

  fun seriesSlugForFeedUrl(feedUrl: String): String {
    val hex = Integer.toHexString(feedUrl.trim().lowercase().hashCode())
    return "rss:$hex"
  }

  fun episodeSlugForIdentity(feedHash: String, guid: String, audioUrl: String): String {
    val basis = guid.trim().ifBlank { audioUrl.trim() }
    val hash = Integer.toHexString(basis.hashCode())
    return "rss_ep:${feedHash}_g$hash"
  }

  fun parseDurationMs(raw: String): Long {
    val clean = raw.trim()
    if (clean.isBlank()) return 0L
    if (clean.all { it.isDigit() }) {
      return (clean.toLongOrNull() ?: 0L) * 1000L
    }
    val parts = clean.split(":").mapNotNull { it.toLongOrNull() }
    return when (parts.size) {
      2 -> (parts[0] * 60L + parts[1]) * 1000L
      3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
      else -> 0L
    }
  }

  fun formatRssDurationText(ms: Long): String {
    if (ms <= 0L) return ""
    val totalMin = TimeUnit.MILLISECONDS.toMinutes(ms)
    val hours = totalMin / 60L
    val mins = totalMin % 60L
    val secs = TimeUnit.MILLISECONDS.toSeconds(ms) % 60L
    return if (hours > 0) "%d:%02d:%02d".format(hours, mins, secs) else "%d:%02d".format(mins, secs)
  }

  private fun borrowSaxParser(): SAXParser =
    threadLocalParser.get()!!.also { parser -> runCatching { parser.reset() } }

  private fun stripHtmlAndCollapse(raw: String): String =
    raw.replace(HTML_TAG_REGEX, " ").replace(WHITESPACE_REGEX, " ").trim()

  fun parseRssXml(feedUrl: String, xmlText: String): SeriesDetailResult =
    parseRssInputSource(feedUrl, InputSource(StringReader(xmlText.trim())))

  fun parseRssStream(feedUrl: String, inputStream: InputStream): SeriesDetailResult =
    parseRssInputSource(feedUrl, InputSource(inputStream))

  private fun parseRssInputSource(feedUrl: String, inputSource: InputSource): SeriesDetailResult {
    val seriesSlug = registerKnownFeedUrl(feedUrl)
    val feedHash = seriesSlug.removePrefix("rss:")
    var channelTitle = ""
    var channelDesc = ""
    var channelImage = ""
    val rssCategories = LinkedHashSet<String>()
    var totalItemsSeen = 0

    data class PendingRssItem(
      var guid: String = "",
      var title: String = "",
      var audioUrl: String = "",
      var duration: String = "",
      var pubDate: String = "",
      var desc: String = "",
      var image: String = "",
    )
    val rawItems = ArrayList<PendingRssItem>(64)

    val handler =
      object : DefaultHandler() {
        private val tagStack = ArrayList<String>(16)
        private val textBuf = StringBuilder()
        private var currentItem: PendingRssItem? = null

        override fun startElement(
          uri: String?,
          localName: String?,
          qName: String?,
          attributes: Attributes?,
        ) {
          val tag = (qName ?: localName ?: "").lowercase()
          tagStack.add(tag)
          textBuf.setLength(0)

          val item = currentItem
          if (tag == "item" || tag == "entry") {
            totalItemsSeen++
            if (rawItems.size < MAX_RSS_EPISODES) {
              currentItem = PendingRssItem()
            }
          } else if (item != null) {
            if (tag == "enclosure") {
              val url = attributes?.getValue("url")?.trim().orEmpty()
              val mime = attributes?.getValue("type")?.lowercase().orEmpty()
              if (
                item.audioUrl.isBlank() &&
                  url.isNotBlank() &&
                  (mime.isBlank() ||
                    mime.startsWith("audio") ||
                    url.contains(".mp3", true) ||
                    url.contains(".m4a", true))
              ) {
                item.audioUrl = url
              }
            } else if (tag == "itunes:image") {
              val href = attributes?.getValue("href")?.trim().orEmpty()
              if (item.image.isBlank() && href.isNotBlank()) {
                item.image = href
              }
            }
          } else {
            val inChannelOrRoot =
              tagStack.size >= 2 &&
                (tagStack[tagStack.lastIndex - 1] == "channel" ||
                  tagStack[tagStack.lastIndex - 1] == "feed")
            if (tag == "itunes:image" && inChannelOrRoot) {
              val href = attributes?.getValue("href")?.trim().orEmpty()
              if (channelImage.isBlank() && href.isNotBlank()) channelImage = href
            } else if (tag == "itunes:category" || tag == "category") {
              val attrText = attributes?.getValue("text")?.trim().orEmpty()
              if (attrText.isNotBlank()) rssCategories.add(attrText)
            }
          }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
          textBuf.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
          val tag = (qName ?: localName ?: "").lowercase()
          val text = textBuf.toString().trim()
          val item = currentItem
          if (tag == "item" || tag == "entry") {
            if (item != null && item.title.isNotBlank() && item.audioUrl.isNotBlank()) {
              rawItems.add(item)
            }
            currentItem = null
          } else if (item != null) {
            when (tag) {
              "guid",
              "id" -> if (item.guid.isBlank() && text.isNotBlank()) item.guid = text
              "title" -> if (item.title.isBlank()) item.title = text
              "itunes:duration",
              "duration" -> if (item.duration.isBlank()) item.duration = text
              "pubdate",
              "published" -> if (item.pubDate.isBlank()) item.pubDate = text
              "description",
              "itunes:summary",
              "summary" -> if (item.desc.isBlank() && text.isNotBlank()) item.desc = text
            }
          } else {
            val parentTag = if (tagStack.size >= 2) tagStack[tagStack.lastIndex - 1] else ""
            if (parentTag == "channel" || parentTag == "feed") {
              when (tag) {
                "title" -> if (channelTitle.isBlank()) channelTitle = text
                "description",
                "itunes:summary",
                "subtitle" -> if (channelDesc.isBlank() && text.isNotBlank()) channelDesc = text
                "itunes:category",
                "category" -> if (text.isNotBlank() && text.length < 40) rssCategories.add(text)
              }
            } else if (tag == "url" && parentTag == "image" && channelImage.isBlank()) {
              channelImage = text
            }
          }
          if (tagStack.isNotEmpty()) tagStack.removeAt(tagStack.lastIndex)
          textBuf.setLength(0)
        }
      }

    borrowSaxParser().parse(inputSource, handler)

    val categoryList = rssCategories.toList()
    val cleanChannelDesc = stripHtmlAndCollapse(channelDesc)
    val seriesClass =
      OshoGenreClassifier.classify(
        title = channelTitle,
        rssCategories = categoryList,
        description = cleanChannelDesc,
        creatorName = channelTitle,
        episodeCount = totalItemsSeen,
        isOshoSource = false,
      )
    val episodes = ArrayList<DiscourseEpisode>(rawItems.size)
    for (raw in rawItems) {
      val idx = episodes.size + 1
      val durMs = parseDurationMs(raw.duration)
      val cleanEpDesc = stripHtmlAndCollapse(raw.desc)
      val epClass =
        OshoGenreClassifier.classify(
          title = raw.title,
          rssCategories = categoryList,
          description = cleanEpDesc,
          creatorName = channelTitle,
          seriesTitle = channelTitle,
          durationMs = durMs,
        )
      val stableSlug = episodeSlugForIdentity(feedHash, raw.guid, raw.audioUrl)
      val builtEp =
        DiscourseEpisode(
          slug = stableSlug,
          seriesSlug = seriesSlug,
          seriesTitle = channelTitle.ifBlank { "Podcast Feed" },
          title = raw.title,
          index = idx,
          durationText = formatRssDurationText(durMs),
          durationMs = durMs,
          audioUrl = raw.audioUrl,
          description = cleanEpDesc,
          imageUrl = raw.image.ifBlank { channelImage }.ifBlank { null },
          publishedDate = raw.pubDate.take(16),
          sourceType = ContentSource.YOUTUBE_CHANNEL,
          channelAvatarUrl = channelImage.ifBlank { null },
          primaryGenreId = epClass.primaryL2Id,
          subGenres = epClass.orderedSubGenres,
          tags = categoryList,
          spokenFormat = epClass.spokenFormat.label,
        )
      cachedEpisodeBySlug[stableSlug] = builtEp
      legacyAliasToStableSlug["rss_ep:${feedHash}_$idx"] = stableSlug
      episodes.add(builtEp)
    }

    val cleanTitle = channelTitle.ifBlank { feedUrl.substringAfter("://").substringBefore("/") }
    val series =
      DiscourseSeries(
        slug = seriesSlug,
        title = cleanTitle,
        language = categoryList.firstOrNull() ?: "Podcast RSS",
        episodeCount = episodes.size,
        imageUrl = channelImage.ifBlank { null },
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = seriesSlug,
        channelName = cleanTitle,
        primaryGenreId = seriesClass.primaryL2Id,
        subGenres = seriesClass.orderedSubGenres,
        tags = categoryList,
        spokenFormat = seriesClass.spokenFormat.label,
      )
    return SeriesDetailResult(
      series = series,
      episodes = episodes,
      description = cleanChannelDesc,
      hasMoreEpisodes = totalItemsSeen > MAX_RSS_EPISODES,
    )
  }

  fun parseOpmlFeeds(opmlXml: String): List<Pair<String, String>> {
    val out = mutableListOf<Pair<String, String>>()
    val handler =
      object : DefaultHandler() {
        override fun startElement(
          uri: String?,
          localName: String?,
          qName: String?,
          attributes: Attributes?,
        ) {
          val tag = (qName ?: localName ?: "").lowercase()
          if (tag == "outline") {
            val xmlUrl = attributes?.getValue("xmlUrl")?.trim().orEmpty()
            if (xmlUrl.startsWith("http://", true) || xmlUrl.startsWith("https://", true)) {
              val title =
                attributes?.getValue("title")?.takeIf { it.isNotBlank() }
                  ?: attributes?.getValue("text")?.takeIf { it.isNotBlank() }
                  ?: xmlUrl
              out.add(title.trim() to xmlUrl)
            }
          }
        }
      }
    borrowSaxParser().parse(InputSource(StringReader(opmlXml.trim())), handler)
    return out.distinctBy { it.second }
  }
}

class PodcastRssClient(private val httpClient: OkHttpClient) {
  private val etagByUrl = java.util.concurrent.ConcurrentHashMap<String, String>()
  private val lastModifiedByUrl = java.util.concurrent.ConcurrentHashMap<String, String>()
  private val cachedResultByUrl =
    java.util.concurrent.ConcurrentHashMap<String, SeriesDetailResult>()
  private val cleanJson = Json { ignoreUnknownKeys = true }

  @Volatile private var cachedRssDiscoveries: Pair<List<DiscourseEpisode>, Long>? = null
  @Volatile private var cachedLibriVoxBooks: Pair<List<DiscourseSeries>, Long>? = null

  data class CuratedRssFeed(
    val title: String,
    val feedUrl: String,
    val language: String,
    val genreHint: String,
  )

  companion object {
    val CURATED_RSS_FEEDS =
      listOf(
        CuratedRssFeed(
          title = "Philosophize This!",
          feedUrl = "https://philosophizethis.libsyn.com/rss",
          language = "english",
          genreHint = "western_philosophy",
        ),
        CuratedRssFeed(
          title = "Lex Fridman Podcast",
          feedUrl = "https://lexfridman.com/feed/podcast/",
          language = "english",
          genreHint = "science_consciousness",
        ),
        CuratedRssFeed(
          title = "Huberman Lab",
          feedUrl = "https://feeds.megaphone.fm/hubermanlab",
          language = "english",
          genreHint = "psychology_mind",
        ),
      )
  }

  suspend fun fetchPodcastFeed(feedUrl: String): SeriesDetailResult =
    withContext(Dispatchers.IO) {
      val cleanUrl = feedUrl.trim()
      val reqBuilder =
        Request.Builder().url(cleanUrl).header("User-Agent", "CadencePodcastPlayer/1.0")
      etagByUrl[cleanUrl]
        ?.takeIf { it.isNotBlank() }
        ?.let { etag -> reqBuilder.header("If-None-Match", etag) }
      lastModifiedByUrl[cleanUrl]
        ?.takeIf { it.isNotBlank() }
        ?.let { lm -> reqBuilder.header("If-Modified-Since", lm) }
      httpClient.newCall(reqBuilder.build()).execute().use { resp ->
        if (resp.code == 304) {
          cachedResultByUrl[cleanUrl]?.let { cached ->
            return@withContext cached.copy(isFromCache = true)
          }
        }
        if (!resp.isSuccessful) throw IllegalStateException("RSS HTTP ${resp.code}")
        val bodyStream = resp.body?.byteStream() ?: throw IllegalStateException("Empty RSS feed")
        val parsed = PodcastRssParser.parseRssStream(cleanUrl, bodyStream)
        resp.header("ETag")?.takeIf { it.isNotBlank() }?.let { etagByUrl[cleanUrl] = it }
        resp
          .header("Last-Modified")
          ?.takeIf { it.isNotBlank() }
          ?.let { lastModifiedByUrl[cleanUrl] = it }
        cachedResultByUrl[cleanUrl] = parsed
        parsed
      }
    }

  /**
   * Fetches clean native RSS episodes (zero YouTube clickbait, zero expired stream URLs, native 1:1
   * covers) across curated intellectual podcasts and followed RSS subscriptions.
   */
  suspend fun fetchCuratedPodcastDrops(
    extraFeedUrls: List<String> = emptyList(),
    perFeedLimit: Int = 3,
  ): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      if (extraFeedUrls.isEmpty()) {
        cachedRssDiscoveries?.let { (cached, ts) ->
          if (cached.isNotEmpty() && now - ts < TimeUnit.MINUTES.toMillis(30)) {
            return@withContext cached
          }
        }
      }
      val targetUrls =
        (CURATED_RSS_FEEDS.map { it.feedUrl } + extraFeedUrls)
          .map { it.trim() }
          .filter { it.startsWith("http", true) }
          .distinct()
          .take(8)
      val fastClient =
        httpClient
          .newBuilder()
          .connectTimeout(6, TimeUnit.SECONDS)
          .readTimeout(8, TimeUnit.SECONDS)
          .build()
      val episodes = coroutineScope {
        targetUrls
          .map { url ->
            async {
              runCatching {
                  val reqBuilder =
                    Request.Builder()
                      .url(url)
                      .header("User-Agent", "CadencePodcastPlayer/1.0")
                  etagByUrl[url]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { etag -> reqBuilder.header("If-None-Match", etag) }
                  lastModifiedByUrl[url]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { lm -> reqBuilder.header("If-Modified-Since", lm) }
                  fastClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.code == 304) {
                      return@use cachedResultByUrl[url]
                        ?.episodes
                        ?.filter { it.durationMs == 0L || it.durationMs >= 600_000L }
                        ?.take(perFeedLimit)
                        .orEmpty()
                    }
                    if (!resp.isSuccessful) return@use emptyList()
                    val stream = resp.body?.byteStream() ?: return@use emptyList()
                    val parsed = PodcastRssParser.parseRssStream(url, stream)
                    resp.header("ETag")?.takeIf { it.isNotBlank() }?.let { etagByUrl[url] = it }
                    resp
                      .header("Last-Modified")
                      ?.takeIf { it.isNotBlank() }
                      ?.let { lastModifiedByUrl[url] = it }
                    cachedResultByUrl[url] = parsed
                    parsed.episodes
                      .filter { it.durationMs == 0L || it.durationMs >= 600_000L }
                      .take(perFeedLimit)
                  }
                }
                .getOrDefault(emptyList())
            }
          }
          .awaitAll()
          .flatten()
      }
      if (episodes.isNotEmpty() && extraFeedUrls.isEmpty()) {
        cachedRssDiscoveries = episodes to now
      }
      episodes
    }

  /**
   * Queries LibriVox's open keyless audiobook catalog to return authentic unabridged public-domain
   * literature & philosophy books backed directly by LibriVox RSS feeds (`rss:` series).
   */
  suspend fun fetchLibriVoxClassics(limit: Int = 30): List<DiscourseSeries> =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      cachedLibriVoxBooks?.let { (cached, ts) ->
        if (cached.isNotEmpty() && now - ts < TimeUnit.HOURS.toMillis(6)) {
          if (cached.size >= limit || cached.size >= 24) {
            return@withContext cached.take(limit)
          }
        }
      }
      val fastClient =
        httpClient
          .newBuilder()
          .connectTimeout(6, TimeUnit.SECONDS)
          .readTimeout(8, TimeUnit.SECONDS)
          .build()
      val genres = listOf("Philosophy", "Literature", "History", "Fiction", "Science")
      val perGenreLists: List<List<DiscourseSeries>> = coroutineScope {
        genres
          .map { genre ->
            async<List<DiscourseSeries>> {
              val encG = java.net.URLEncoder.encode(genre, "UTF-8")
              val url =
                "https://librivox.org/api/feed/audiobooks/?format=json&extended=1&genre=$encG&limit=10"
              runCatching {
                  val req =
                    Request.Builder()
                      .url(url)
                      .header("User-Agent", "CadencePodcastPlayer/1.0")
                      .build()
                  fastClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<DiscourseSeries>()
                    val raw = resp.body?.string().orEmpty()
                    if (raw.isBlank()) return@use emptyList<DiscourseSeries>()
                    val root = cleanJson.parseToJsonElement(raw).jsonObject
                    val arr = root["books"]?.jsonArray ?: return@use emptyList<DiscourseSeries>()
                    arr.mapNotNull { el ->
                      val obj = el.jsonObject
                      val title = obj["title"]?.jsonPrimitive?.content?.trim().orEmpty()
                      val rssUrl = obj["url_rss"]?.jsonPrimitive?.content?.trim().orEmpty()
                      val totalSecs =
                        obj["totaltimesecs"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L
                      if (title.isBlank() || !rssUrl.startsWith("http", true) || totalSecs < 1800L)
                        return@mapNotNull null
                      val numSections =
                        obj["num_sections"]?.jsonPrimitive?.content?.toIntOrNull() ?: 1
                      val lang =
                        obj["language"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank {
                          "English"
                        }
                      if (!lang.equals("English", true) && !lang.equals("Hindi", true))
                        return@mapNotNull null
                      val iarchiveUrl = obj["url_iarchive"]?.jsonPrimitive?.content?.trim().orEmpty()
                      val archiveId =
                        iarchiveUrl.substringAfterLast("/details/", "").substringBefore("?").trim()
                      val cover =
                        if (archiveId.isNotBlank()) "https://archive.org/services/img/$archiveId"
                        else null
                      val authors =
                        obj["authors"]
                          ?.jsonArray
                          ?.mapNotNull { a ->
                            val ao = a.jsonObject
                            val first = ao["first_name"]?.jsonPrimitive?.content?.trim().orEmpty()
                            val last = ao["last_name"]?.jsonPrimitive?.content?.trim().orEmpty()
                            "$first $last".trim().takeIf { it.isNotBlank() }
                          }
                          ?.joinToString(", ")
                          .orEmpty()
                      val hours = (totalSecs / 3600L).coerceAtLeast(1L)
                      val seriesSlug = PodcastRssParser.registerKnownFeedUrl(rssUrl)
                      DiscourseSeries(
                        slug = seriesSlug,
                        title = title,
                        language = "$lang • ${hours}h unabridged",
                        episodeCount = numSections.coerceAtLeast(1),
                        imageUrl = cover,
                        sourceType = ContentSource.YOUTUBE_PLAYLIST,
                        channelId = rssUrl,
                        channelName = authors.ifBlank { "LibriVox Unabridged" },
                        spokenFormat = "Audiobook",
                        recommendationReason = "Verified LibriVox unabridged edition",
                      )
                    }
                  }
                }
                .getOrDefault(emptyList())
            }
          }
          .awaitAll()
      }
      val books =
        buildList {
            val maxLen = perGenreLists.maxOfOrNull { it.size } ?: 0
            for (i in 0 until maxLen) {
              for (gList in perGenreLists) {
                gList.getOrNull(i)?.let { add(it) }
              }
            }
          }
          .distinctBy {
            com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(it.title, it.slug)
          }
      if (books.isNotEmpty()) {
        cachedLibriVoxBooks = books to now
      }
      books.take(limit)
    }

  /** Instant offline search across already-cached RSS feeds + curated RSS registry. */
  fun searchCachedRssContent(query: String): List<DiscourseSeries> {
    val q = query.trim().lowercase()
    if (q.length < 2) return emptyList()
    val out = mutableListOf<DiscourseSeries>()
    CURATED_RSS_FEEDS.forEach { feed ->
      if (feed.title.lowercase().contains(q) || feed.genreHint.contains(q)) {
        val slug = PodcastRssParser.registerKnownFeedUrl(feed.feedUrl)
        out.add(
          DiscourseSeries(
            slug = slug,
            title = feed.title,
            language = "Podcast RSS • ${feed.language.replaceFirstChar { it.uppercase() }}",
            episodeCount = cachedResultByUrl[feed.feedUrl]?.episodes?.size ?: 0,
            imageUrl = cachedResultByUrl[feed.feedUrl]?.series?.imageUrl,
            sourceType = ContentSource.YOUTUBE_CHANNEL,
            channelId = feed.feedUrl,
            channelName = feed.title,
          )
        )
      }
    }
    cachedLibriVoxBooks?.first.orEmpty().forEach { book ->
      if (
        book.title.lowercase().contains(q) || book.channelName?.lowercase()?.contains(q) == true
      ) {
        out.add(book)
      }
    }
    cachedResultByUrl.values.forEach { detail ->
      if (detail.series.title.lowercase().contains(q)) {
        out.add(detail.series)
      }
      detail.episodes
        .filter { it.title.lowercase().contains(q) }
        .take(3)
        .forEach { ep ->
          out.add(
            DiscourseSeries(
              slug = ep.slug,
              title = ep.title,
              language = ep.durationText.ifBlank { "RSS Episode" },
              episodeCount = 1,
              imageUrl = ep.imageUrl,
              sourceType = ContentSource.YOUTUBE_VIDEO,
              channelId = detail.series.slug,
              channelName = detail.series.title,
            )
          )
        }
    }
    return out.distinctBy { it.slug }.take(10)
  }

  /**
   * Live LibriVox catalog search (title prefix / keyword) returning clean public-domain unabridged
   * audiobooks.
   */
  suspend fun searchLibriVoxBooks(query: String, limit: Int = 6): List<DiscourseSeries> =
    withContext(Dispatchers.IO) {
      val clean = query.trim()
      if (clean.length < 3) return@withContext emptyList()
      val encoded = java.net.URLEncoder.encode("^$clean", "UTF-8")
      val url =
        "https://librivox.org/api/feed/audiobooks/?title=$encoded&format=json&extended=1&limit=${limit.coerceIn(3, 12)}"
      val fastClient =
        httpClient
          .newBuilder()
          .connectTimeout(5, TimeUnit.SECONDS)
          .readTimeout(6, TimeUnit.SECONDS)
          .build()
      runCatching {
          val req =
            Request.Builder().url(url).header("User-Agent", "CadencePodcastPlayer/1.0").build()
          fastClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) return@use emptyList()
            val root = cleanJson.parseToJsonElement(raw).jsonObject
            val arr = root["books"]?.jsonArray ?: return@use emptyList()
            arr.mapNotNull { el ->
              val obj = el.jsonObject
              val title = obj["title"]?.jsonPrimitive?.content?.trim().orEmpty()
              val rssUrl = obj["url_rss"]?.jsonPrimitive?.content?.trim().orEmpty()
              if (title.isBlank() || !rssUrl.startsWith("http", true)) return@mapNotNull null
              val numSections = obj["num_sections"]?.jsonPrimitive?.content?.toIntOrNull() ?: 1
              val lang =
                obj["language"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "English" }
              val iarchiveUrl = obj["url_iarchive"]?.jsonPrimitive?.content?.trim().orEmpty()
              val archiveId =
                iarchiveUrl.substringAfterLast("/details/", "").substringBefore("?").trim()
              val cover =
                if (archiveId.isNotBlank()) "https://archive.org/services/img/$archiveId" else null
              val authors =
                obj["authors"]
                  ?.jsonArray
                  ?.mapNotNull { a ->
                    val ao = a.jsonObject
                    val first = ao["first_name"]?.jsonPrimitive?.content?.trim().orEmpty()
                    val last = ao["last_name"]?.jsonPrimitive?.content?.trim().orEmpty()
                    "$first $last".trim().takeIf { it.isNotBlank() }
                  }
                  ?.joinToString(", ")
                  .orEmpty()
              val seriesSlug = PodcastRssParser.registerKnownFeedUrl(rssUrl)
              DiscourseSeries(
                slug = seriesSlug,
                title = title,
                language = "$lang • LibriVox Unabridged",
                episodeCount = numSections.coerceAtLeast(1),
                imageUrl = cover,
                sourceType = ContentSource.YOUTUBE_PLAYLIST,
                channelId = rssUrl,
                channelName = authors.ifBlank { "LibriVox Unabridged" },
                spokenFormat = "Audiobook",
                recommendationReason = "Verified LibriVox unabridged edition",
              )
            }
          }
        }
        .getOrDefault(emptyList())
    }
}
