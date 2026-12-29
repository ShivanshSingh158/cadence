package com.music.innertube

import com.music.innertube.models.IpVersion
import com.music.innertube.models.YouTubeClient
import com.music.innertube.models.response.PlayerResponse
import com.music.innertube.utils.filterAddressesByIpVersion
import io.ktor.http.URLBuilder
import io.ktor.http.parseQueryString
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.Collections
import java.util.LinkedHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.StreamInfo

private val CHANNEL_SHORT_DATE_FMT: DateTimeFormatter =
  DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

private fun formatChannelUploadDate(item: StreamInfoItem): String? =
  item.uploadDate?.offsetDateTime()?.toString()?.takeIf { it.isNotBlank() }
    ?: item.textualUploadDate?.takeIf { it.isNotBlank() }

private fun extractUploadTimestampMs(item: StreamInfoItem): Long? =
  runCatching {
    item.uploadDate?.offsetDateTime()?.toInstant()?.toEpochMilli()
  }.getOrNull()

private fun normalizeHttpsUrl(url: String?): String? {
  val trimmed = url?.trim()?.takeIf { it.isNotBlank() } ?: return null
  return if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
}

class NewPipeDownloaderImpl(
  proxy: Proxy?,
  proxyAuth: String? = null,
) : Downloader() {
  private val clientLock = Any()
  @Volatile private var cachedClientBase: OkHttpClient? = InnerTube.sharedOkHttpClient
  @Volatile private var cachedClient: OkHttpClient = buildClient(cachedClientBase)

  private val client: OkHttpClient
    get() {
      val base = InnerTube.sharedOkHttpClient
      if (cachedClientBase === base) return cachedClient
      return synchronized(clientLock) {
        if (cachedClientBase === base) return@synchronized cachedClient
        buildClient(base).also {
          cachedClient = it
          cachedClientBase = base
        }
      }
    }

  private fun buildClient(base: OkHttpClient?): OkHttpClient =
    (base?.newBuilder() ?: OkHttpClient.Builder())
      .fastFallback(true)
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .writeTimeout(12, TimeUnit.SECONDS)
      .callTimeout(15, TimeUnit.SECONDS)
      .dns(
        object : Dns {
          override fun lookup(hostname: String): List<java.net.InetAddress> {
            val addresses = Dns.SYSTEM.lookup(hostname)
            return filterAddressesByIpVersion(addresses, YouTube.ipVersion)
          }
        },
      )
      .proxySelector(
        object : ProxySelector() {
          override fun select(uri: URI?): List<Proxy> =
            listOf(YouTube.proxy ?: Proxy.NO_PROXY)

          override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {}
        },
      )
      .proxyAuthenticator { _, response ->
        if (response.request.header("Proxy-Authorization") != null) return@proxyAuthenticator null
        YouTube.proxyAuth?.let { auth ->
          response.request.newBuilder().header("Proxy-Authorization", auth).build()
        }
      }
      .build()

  @Throws(IOException::class, ReCaptchaException::class)
  override fun execute(request: Request): Response {
    val httpMethod = request.httpMethod()
    val url = request.url()
    val headers = request.headers()
    val dataToSend = request.dataToSend()

    val requestBuilder =
      okhttp3.Request.Builder()
        .method(httpMethod, dataToSend?.toRequestBody())
        .url(url)
        .addHeader("User-Agent", YouTubeClient.USER_AGENT_WEB)
        .also { builder -> YouTube.cookie?.let { builder.addHeader("Cookie", it) } }

    headers.forEach { (headerName, headerValueList) ->
      if (headerValueList.size > 1) {
        requestBuilder.removeHeader(headerName)
        headerValueList.forEach { headerValue -> requestBuilder.addHeader(headerName, headerValue) }
      } else if (headerValueList.size == 1) {
        requestBuilder.header(headerName, headerValueList[0])
      }
    }

    client.newCall(requestBuilder.build()).execute().use { response ->
      if (response.code == 429) {
        throw ReCaptchaException("reCaptcha Challenge requested", url)
      }

      val responseBodyToReturn = response.body.string()
      val latestUrl = response.request.url.toString()
      return Response(
        response.code,
        response.message,
        response.headers.toMultimap(),
        responseBodyToReturn,
        latestUrl,
      )
    }
  }
}

class NewPipeUtils(
  downloader: Downloader,
) {
  init {
    NewPipe.init(downloader)
  }

  fun getSignatureTimestamp(videoId: String): Result<Int> = runCatching {
    YoutubeJavaScriptPlayerManager.getSignatureTimestamp(videoId)
  }

  fun getStreamUrl(
    format: PlayerResponse.StreamingData.Format,
    videoId: String,
  ): String? =
    try {
      val url =
        format.url
          ?: format.signatureCipher?.let { signatureCipher ->
            val params = parseQueryString(signatureCipher)
            val obfuscatedSignature =
              params["s"] ?: throw ParsingException("Could not parse cipher signature")
            val signatureParam =
              params["sp"] ?: throw ParsingException("Could not parse cipher signature parameter")
            val url =
              params["url"]?.let { URLBuilder(it) }
                ?: throw ParsingException("Could not parse cipher url")
            url.parameters[signatureParam] =
              YoutubeJavaScriptPlayerManager.deobfuscateSignature(
                videoId,
                obfuscatedSignature,
              )
            url.toString()
          }
          ?: throw ParsingException("Could not find format url")

      YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(
        videoId,
        url,
      )
    } catch (e: Exception) {
      // Don't print stack trace - caller handles errors
      null
    }
}

object NewPipeExtractor {
  private val initLock = Any()
  @Volatile private var newPipeDownloader: NewPipeDownloaderImpl? = null
  @Volatile private var newPipeUtils: NewPipeUtils? = null
  @Volatile private var isInitialized = false

  private const val MAX_CHANNEL_TAB_CACHE = 50
  private val FMT_PARAM_REGEX = Regex("fmt=[a-zA-Z0-9]+")
  private val VIDEO_ID_REGEX = Regex("(?:v=|youtu\\.be/|shorts/)([a-zA-Z0-9_-]{11})")
  private val HTML_BR_REGEX = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
  private val HTML_TAG_REGEX = Regex("<[^>]+>")
  private val PLAYLIST_ID_REGEX = Regex("[?&]list=([^&#]+)")

  private val tabExecutor =
    Executors.newFixedThreadPool(4) { runnable ->
      Thread(runnable, "newpipe-tab-fetch").apply { isDaemon = true }
    }

  fun init() {
    if (isInitialized) return
    synchronized(initLock) {
      if (isInitialized) return
      val downloader =
        NewPipeDownloaderImpl(proxy = YouTube.proxy, proxyAuth = YouTube.proxyAuth)
      newPipeDownloader = downloader
      newPipeUtils = NewPipeUtils(downloader)
      isInitialized = true
    }
  }

  fun getSignatureTimestamp(videoId: String): Result<Int> {
    init()
    return newPipeUtils?.getSignatureTimestamp(videoId)
      ?: Result.failure(Exception("NewPipeUtils not initialized"))
  }

  fun getStreamUrl(format: PlayerResponse.StreamingData.Format, videoId: String): String? {
    init()
    return newPipeUtils?.getStreamUrl(format, videoId)
  }

  fun newPipePlayer(videoId: String): List<Pair<Int, String>> {
    init()
    // Try all three extractors as a fallback chain
    // 1. BravePipe (most updated, currently wired default)
    // 2. Original NewPipe
    // 3. PipePipe

    val streamsList = mutableListOf<org.schabi.newpipe.extractor.stream.Stream>()

    try {
      val streamInfo =
        StreamInfo.getInfo(NewPipe.getService(0), "https://www.youtube.com/watch?v=$videoId")
      val orderedAudio = orderOriginalAudioFirst(streamInfo.audioStreams)
      streamsList.addAll(
        orderedAudio + streamInfo.videoStreams + streamInfo.videoOnlyStreams,
      )
    } catch (e: Exception) {
      // Attempt 2 and 3 would theoretically use a different classloader or service ID,
      // but since they all share the exact same package org.schabi.newpipe,
      // D8 merged them into one, meaning ONLY the classes from the first loaded JAR actually exist
      // at runtime.
      // A true fallback requires loading them in isolated classloaders or shading.
      // We just catch and ignore here since they share the same classpath.
    }

    return try {
      streamsList.mapNotNull { (it.itagItem?.id ?: return@mapNotNull null) to it.content }
    } catch (e: Exception) {
      emptyList()
    }
  }

  fun getVideoUrlAndDuration(videoId: String): Pair<String, Long>? {
    init()
    return try {
      val streamInfo =
        StreamInfo.getInfo(NewPipe.getService(0), "https://www.youtube.com/watch?v=$videoId")
      val durationSec = streamInfo.duration
      val videoStreams =
        (streamInfo.videoStreams + streamInfo.videoOnlyStreams).distinctBy { it.content }

      val isMp4 = { s: org.schabi.newpipe.extractor.stream.VideoStream ->
        val name = s.format?.name.orEmpty()
        val mime = s.format?.mimeType.orEmpty()
        val suffix = s.format?.suffix.orEmpty()
        val content = s.content.orEmpty()
        name.contains("mp4", ignoreCase = true) ||
          name.contains("mpeg_4", ignoreCase = true) ||
          mime.contains("mp4", ignoreCase = true) ||
          suffix.equals("mp4", ignoreCase = true) ||
          content.contains("mime=video%2Fmp4", ignoreCase = true) ||
          content.contains(".mp4", ignoreCase = true)
      }

      val chosen =
        // 1. 1080p MP4
        videoStreams.filter { isMp4(it) && it.height in 1080..1440 }.maxByOrNull { it.height }
          // 2. 1080p any container
          ?: videoStreams.filter { it.height in 1080..1440 }.maxByOrNull { it.height }
          // 3. 720p MP4
          ?: videoStreams.filter { isMp4(it) && it.height in 720..1079 }.maxByOrNull { it.height }
          // 4. 720p any container
          ?: videoStreams.filter { it.height in 720..1079 }.maxByOrNull { it.height }
          // 5. Highest MP4
          ?: videoStreams.filter { isMp4(it) }.maxByOrNull { it.height }
          // 6. Highest any container
          ?: videoStreams.maxByOrNull { it.height }

      val url = chosen?.content
      if (!url.isNullOrBlank()) {
        Pair(url, durationSec)
      } else {
        null
      }
    } catch (e: Exception) {
      null
    }
  }

  private fun hasMultipleAudioTracks(audioStreams: List<AudioStream>): Boolean {
    if (
      audioStreams.any {
        it.audioTrackType == AudioTrackType.DUBBED ||
          it.audioTrackType == AudioTrackType.DESCRIPTIVE ||
          it.audioTrackType == AudioTrackType.SECONDARY ||
          it.audioTrackName?.contains("dubbed", ignoreCase = true) == true
      }
    ) {
      return true
    }
    val trackIds = audioStreams.mapNotNull { it.audioTrackId?.takeIf { id -> id.isNotBlank() } }.toSet()
    return trackIds.size > 1
  }

  private fun isDubbedAudio(stream: AudioStream): Boolean =
    stream.audioTrackType == AudioTrackType.DUBBED ||
      stream.audioTrackType == AudioTrackType.DESCRIPTIVE ||
      stream.audioTrackType == AudioTrackType.SECONDARY ||
      stream.audioTrackName?.contains("dubbed", ignoreCase = true) == true ||
      stream.audioTrackName?.contains("auto-dub", ignoreCase = true) == true

  private fun isOriginalAudio(stream: AudioStream): Boolean =
    stream.audioTrackType == AudioTrackType.ORIGINAL ||
      stream.audioTrackName?.contains("original", ignoreCase = true) == true ||
      stream.audioTrackId?.endsWith(".4") == true

  private fun orderOriginalAudioFirst(audioStreams: List<AudioStream>): List<AudioStream> {
    if (audioStreams.isEmpty()) return emptyList()
    val original = audioStreams.filter { isOriginalAudio(it) && !isDubbedAudio(it) }
    val nonDubbed = audioStreams.filter { !isOriginalAudio(it) && !isDubbedAudio(it) }
    val dubbed = audioStreams.filter { isDubbedAudio(it) }
    return original + nonDubbed + dubbed
  }

  private fun selectBestOriginalAudio(audioStreams: List<AudioStream>): AudioStream? {
    if (audioStreams.isEmpty()) return null
    val originalPool = audioStreams.filter { isOriginalAudio(it) && !isDubbedAudio(it) }
    val pool =
      when {
        originalPool.isNotEmpty() -> originalPool
        else -> audioStreams.filterNot { isDubbedAudio(it) }.ifEmpty { audioStreams }
      }
    return pool.maxByOrNull { it.averageBitrate }
  }

  fun getVideoTracks(videoId: String): List<NewPipeVideoTrack> {
    init()
    return try {
      val streamInfo =
        StreamInfo.getInfo(NewPipe.getService(0), "https://www.youtube.com/watch?v=$videoId")
      val hasMultiAudio = hasMultipleAudioTracks(streamInfo.audioStreams)
      val bestAudioStream = selectBestOriginalAudio(streamInfo.audioStreams)
      val bestAudio = bestAudioStream?.content
      val bestAudioMime = bestAudioStream?.format?.mimeType?.substringBefore(';')?.trim()
      val list = mutableListOf<NewPipeVideoTrack>()

      if (!hasMultiAudio || bestAudio == null) {
        for (vs in streamInfo.videoStreams) {
          val url = vs.content ?: continue
          val h = if (vs.height > 0) vs.height else 360
          list.add(
            NewPipeVideoTrack(
              label = "${h}p",
              height = h,
              videoUrl = url,
              audioUrl = null,
              isMuxed = true,
            ),
          )
        }
      }

      for (vs in streamInfo.videoOnlyStreams) {
        val url = vs.content ?: continue
        val h = if (vs.height > 0) vs.height else 720
        list.add(
          NewPipeVideoTrack(
            label = "${h}p",
            height = h,
            videoUrl = url,
            audioUrl = bestAudio,
            isMuxed = false,
            audioMimeType = bestAudioMime,
          ),
        )
      }

      list
    } catch (e: Exception) {
      emptyList()
    }
  }

  /**
   * Fetches rich podcast/long-video metadata in one NewPipe StreamInfo call:
   * subtitle URL (preferring official EN/HI -> auto EN/HI), native chapters, description,
   * upload date, uploader bio/avatar, and related video items.
   */
  fun getPodcastEnrichment(videoId: String): NewPipePodcastEnrichment? {
    init()
    return try {
      val info =
        StreamInfo.getInfo(NewPipe.getService(0), "https://www.youtube.com/watch?v=$videoId")

      val subs = info.subtitles.orEmpty()
      val pickedSub =
        subs.firstOrNull { !it.isAutoGenerated && it.languageTag.startsWith("en", true) }
          ?: subs.firstOrNull { !it.isAutoGenerated && it.languageTag.startsWith("hi", true) }
          ?: subs.firstOrNull { it.languageTag.startsWith("en", true) }
          ?: subs.firstOrNull { it.languageTag.startsWith("hi", true) }
          ?: subs.firstOrNull()

      val rawSubUrl = pickedSub?.content
      val vttUrl =
        rawSubUrl?.let { base ->
          when {
            base.contains("fmt=", ignoreCase = true) ->
              base.replace(FMT_PARAM_REGEX, "fmt=vtt")
            base.contains("?") -> "$base&fmt=vtt"
            else -> "$base?fmt=vtt"
          }
        }

      val segments =
        info.streamSegments.orEmpty().map { seg ->
          NewPipeChapter(
            title = seg.title.orEmpty(),
            startMs = seg.startTimeSeconds * 1000L,
            thumbnailUrl = seg.previewUrl,
          )
        }

      val related =
        info.relatedItems.orEmpty()
          .filterIsInstance<org.schabi.newpipe.extractor.stream.StreamInfoItem>()
          .take(12)
          .mapNotNull { item ->
            val url = item.url ?: return@mapNotNull null
            val id =
              VIDEO_ID_REGEX
                .find(url)
                ?.groupValues
                ?.getOrNull(1) ?: return@mapNotNull null
            NewPipeRelatedVideo(
              id = id,
              title = item.name.orEmpty(),
              author = item.uploaderName.orEmpty(),
              thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url,
              durationSec = item.duration.takeIf { it > 0 }?.toInt(),
            )
          }

      val descText = info.description?.content.orEmpty()
        .replace(HTML_BR_REGEX, "\n")
        .replace(HTML_TAG_REGEX, "")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .trim()

      val rawUploaderUrl = info.uploaderUrl?.takeIf { it.isNotBlank() }
      val extractedChannelId =
        rawUploaderUrl
          ?.let { url ->
            when {
              url.contains("/channel/") -> url.substringAfter("/channel/").substringBefore('/').substringBefore('?')
              url.contains("/@") -> "@" + url.substringAfter("/@").substringBefore('/').substringBefore('?')
              else -> null
            }
          }
          ?.takeIf { it.isNotBlank() }

      NewPipePodcastEnrichment(
        description = descText,
        uploadDate = info.textualUploadDate?.takeIf { it.isNotBlank() },
        uploaderName = info.uploaderName?.takeIf { it.isNotBlank() },
        uploaderAvatarUrl = info.uploaderAvatars.maxByOrNull { it.width }?.url,
        uploaderUrl = rawUploaderUrl,
        uploaderChannelId = extractedChannelId,
        subtitleVttUrl = vttUrl,
        subtitleLanguage =
          pickedSub?.let {
            val lang = it.displayLanguageName?.ifBlank { it.languageTag } ?: it.languageTag
            if (it.isAutoGenerated) "$lang (auto-generated)" else lang
          },
        chapters = segments,
        durationMs = info.duration.takeIf { it > 0 }?.times(1000L) ?: 0L,
        relatedVideos = related,
      )
    } catch (_: Exception) {
      null
    }
  }

  private const val MIN_LONG_FORM_SECONDS = 61

  private fun isLongFormUpload(
    url: String?,
    durationSec: Int?,
    isShortForm: Boolean = false,
    title: String = "",
    streamType: org.schabi.newpipe.extractor.stream.StreamType? = null,
  ): Boolean {
    if (isShortForm) return false
    if (streamType == org.schabi.newpipe.extractor.stream.StreamType.LIVE_STREAM ||
      streamType == org.schabi.newpipe.extractor.stream.StreamType.AUDIO_LIVE_STREAM
    ) {
      return false
    }
    if (url.orEmpty().contains("/shorts/", ignoreCase = true)) return false
    if (title.contains("#short", ignoreCase = true)) return false
    // Locked-in rule: hide all 0-duration / live / upcoming items until finished VOD is >= 61s.
    if (durationSec == null || durationSec < MIN_LONG_FORM_SECONDS) return false
    return true
  }

  private val channelTabExtractors:
    MutableMap<String, Pair<org.schabi.newpipe.extractor.linkhandler.ListLinkHandler, org.schabi.newpipe.extractor.Page>> =
    Collections.synchronizedMap(
      object :
        LinkedHashMap<
          String,
          Pair<org.schabi.newpipe.extractor.linkhandler.ListLinkHandler, org.schabi.newpipe.extractor.Page>,
        >(64, 0.75f, true) {
        override fun removeEldestEntry(
          eldest: MutableMap.MutableEntry<
            String,
            Pair<org.schabi.newpipe.extractor.linkhandler.ListLinkHandler, org.schabi.newpipe.extractor.Page>,
          >?,
        ): Boolean = size > MAX_CHANNEL_TAB_CACHE
      },
    )

  /**
   * Resolves a full YouTube channel page (banner, avatar, subscriber count, description,
   * long-form Videos/Podcasts and Playlists tabs) using NewPipeExtractor.
   * Shorts tabs and short clips (< 2 minutes) are strictly excluded.
   */
  fun getChannelPage(channelIdOrUrl: String): NewPipeChannelPage? {
    return try {
      init()
      val url =
        when {
          channelIdOrUrl.startsWith("http", ignoreCase = true) -> channelIdOrUrl
          channelIdOrUrl.startsWith("@") -> "https://www.youtube.com/$channelIdOrUrl"
          channelIdOrUrl.startsWith("UC") -> "https://www.youtube.com/channel/$channelIdOrUrl"
          else -> return null
        }
      val service = ServiceList.YouTube
      val info = org.schabi.newpipe.extractor.channel.ChannelInfo.getInfo(service, url)
      val resolvedId =
        info.id?.takeIf { it.isNotBlank() }
          ?: url.substringAfter("/channel/", "").substringBefore('/').takeIf { it.isNotBlank() }
          ?: channelIdOrUrl

      val videos = mutableListOf<NewPipeChannelVideo>()
      val podcasts = mutableListOf<NewPipeChannelVideo>()
      val playlists = mutableListOf<NewPipeChannelPlaylist>()

      // Collect ONLY relevant tabs (skip Home, Shorts, Live, Community, Releases, Store, etc.)
      val relevantTabs =
        info.tabs.filter { tab ->
          val filtersJoined = tab.contentFilters.joinToString(" ").lowercase()
          val tabUrlLower = tab.url.orEmpty().lowercase()
          if (filtersJoined.contains("short") || tabUrlLower.contains("/shorts")) return@filter false
          if (filtersJoined.contains("community") || tabUrlLower.contains("/community")) return@filter false
          if (filtersJoined.contains("store") || tabUrlLower.contains("/store")) return@filter false
          if (filtersJoined.contains("release") || tabUrlLower.contains("/releases")) return@filter false
          if (filtersJoined.contains("membership") || tabUrlLower.contains("/membership")) return@filter false
          val isPlaylistTab = filtersJoined.contains("playlist") || tabUrlLower.contains("/playlists")
          val isPodcastTab = filtersJoined.contains("podcast") || tabUrlLower.contains("/podcasts")
          val isVideoTab = filtersJoined.contains("video") || tabUrlLower.contains("/videos")
          isPlaylistTab || isPodcastTab || isVideoTab
        }

      // Fetch relevant tabs in parallel using the shared bounded daemon executor
      val tabResults =
        relevantTabs
          .map { tab ->
            tabExecutor.submit(
              java.util.concurrent.Callable {
                val filtersJoined = tab.contentFilters.joinToString(" ").lowercase()
                val tabUrlLower = tab.url.orEmpty().lowercase()
                val isPlaylistTab = filtersJoined.contains("playlist") || tabUrlLower.contains("/playlists")
                val isPodcastTab = filtersJoined.contains("podcast") || tabUrlLower.contains("/podcasts")
                val isVideoTab = filtersJoined.contains("video") || tabUrlLower.contains("/videos")
                val tabVideos = mutableListOf<NewPipeChannelVideo>()
                val tabPodcasts = mutableListOf<NewPipeChannelVideo>()
                val tabPlaylists = mutableListOf<NewPipeChannelPlaylist>()

                val tabExtractor = runCatching { service.getChannelTabExtractor(tab) }.getOrNull()
                if (tabExtractor != null) {
                  runCatching { tabExtractor.fetchPage() }.onSuccess {
                    val page = runCatching { tabExtractor.initialPage }.getOrNull()
                    if (page != null) {
                      for (item in page.items) {
                        when (item) {
                          is StreamInfoItem -> {
                            val itemUrl = item.url.orEmpty()
                            val durationSec = item.duration.takeIf { it > 0 }?.toInt()
                            if (!isLongFormUpload(itemUrl, durationSec, item.isShortFormContent, item.name.orEmpty(), item.streamType)) continue
                            val id =
                              VIDEO_ID_REGEX
                                .find(itemUrl)
                                ?.groupValues
                                ?.getOrNull(1) ?: continue
                            val mapped =
                              NewPipeChannelVideo(
                                id = id,
                                title = item.name.orEmpty(),
                                thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url,
                                durationSec = durationSec,
                                uploadDate = formatChannelUploadDate(item),
                                uploadTimestampMs = extractUploadTimestampMs(item),
                                viewCount = item.viewCount.takeIf { it >= 0 },
                                isShort = false,
                                description = item.shortDescription?.takeIf { it.isNotBlank() },
                              )
                            if (isPodcastTab) tabPodcasts.add(mapped) else tabVideos.add(mapped)
                          }
                          is org.schabi.newpipe.extractor.playlist.PlaylistInfoItem -> {
                            val plId =
                              PLAYLIST_ID_REGEX
                                .find(item.url.orEmpty())
                                ?.groupValues
                                ?.getOrNull(1) ?: continue
                            tabPlaylists.add(
                              NewPipeChannelPlaylist(
                                id = plId,
                                title = item.name.orEmpty(),
                                thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url,
                                streamCount = item.streamCount.takeIf { it > 0 }?.toInt(),
                              ),
                            )
                          }
                        }
                      }
                      val nextPage = page.nextPage
                      if (nextPage != null) {
                        when {
                          isPlaylistTab -> channelTabExtractors["pl:$resolvedId"] = tab to nextPage
                          isPodcastTab -> channelTabExtractors["pod:$resolvedId"] = tab to nextPage
                          isVideoTab -> channelTabExtractors["vid:$resolvedId"] = tab to nextPage
                        }
                      }
                    }
                  }
                }
                Triple(tabVideos, tabPodcasts, tabPlaylists)
              },
            )
          }
          .mapNotNull { fut ->
            runCatching { fut.get(8L, java.util.concurrent.TimeUnit.SECONDS) }.getOrNull()
          }

      for ((tv, tp, tpl) in tabResults) {
        videos.addAll(tv)
        podcasts.addAll(tp)
        playlists.addAll(tpl)
      }

      // Fetch canonical UU-uploads playlist once when needed and reuse for totalCatalogCount.
      var uploadsPlaylistInfo: org.schabi.newpipe.extractor.playlist.PlaylistInfo? = null
      var uploadsPlaylistFetched = false
      fun getUploadsPlaylistInfo(): org.schabi.newpipe.extractor.playlist.PlaylistInfo? {
        if (!resolvedId.startsWith("UC")) return null
        if (!uploadsPlaylistFetched) {
          uploadsPlaylistFetched = true
          val uploadsUrl = "https://www.youtube.com/playlist?list=UU${resolvedId.removePrefix("UC")}"
          uploadsPlaylistInfo =
            runCatching {
              org.schabi.newpipe.extractor.playlist.PlaylistInfo.getInfo(service, uploadsUrl)
            }.getOrNull()
        }
        return uploadsPlaylistInfo
      }

      // Fallback: if Videos/Podcasts tabs were empty or failed, load canonical UU-uploads playlist
      if (videos.isEmpty() && podcasts.isEmpty() && resolvedId.startsWith("UC")) {
        val playlistInfo = getUploadsPlaylistInfo()
        playlistInfo?.relatedItems?.filterIsInstance<StreamInfoItem>()?.forEach { item ->
          val itemUrl = item.url.orEmpty()
          val durationSec = item.duration.takeIf { it > 0 }?.toInt()
          if (!isLongFormUpload(itemUrl, durationSec, item.isShortFormContent, item.name.orEmpty(), item.streamType)) return@forEach
          val id =
            VIDEO_ID_REGEX
              .find(itemUrl)
              ?.groupValues
              ?.getOrNull(1) ?: return@forEach
          videos.add(
            NewPipeChannelVideo(
              id = id,
              title = item.name.orEmpty(),
              thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url,
              durationSec = durationSec,
              uploadDate = formatChannelUploadDate(item),
              uploadTimestampMs = extractUploadTimestampMs(item),
              viewCount = item.viewCount.takeIf { it >= 0 },
              isShort = false,
              description = item.shortDescription?.takeIf { it.isNotBlank() },
            ),
          )
        }
      }

      val distinctVideos = videos.distinctBy { it.id }
      val distinctPodcasts =
        if (podcasts.isNotEmpty()) podcasts.distinctBy { it.id }
        else distinctVideos.filter { (it.durationSec ?: 0) >= 1200 }

      val totalCatalogCount =
        getUploadsPlaylistInfo()?.streamCount?.toInt()?.takeIf { it > 0 }

      NewPipeChannelPage(
        channelId = resolvedId,
        name = info.name.orEmpty(),
        description = info.description.orEmpty(),
        avatarUrl = normalizeHttpsUrl(info.avatars.maxByOrNull { it.width }?.url),
        bannerUrl = normalizeHttpsUrl(info.banners.maxByOrNull { it.width }?.url),
        subscriberCount = info.subscriberCount.takeIf { it >= 0 },
        isVerified = info.isVerified,
        videos = distinctVideos,
        podcasts = distinctPodcasts,
        shorts = emptyList(),
        playlists = playlists.distinctBy { it.id },
        hasMoreVideos =
          channelTabExtractors.containsKey("vid:$resolvedId") ||
            channelTabExtractors.containsKey("pod:$resolvedId"),
        hasMorePlaylists = channelTabExtractors.containsKey("pl:$resolvedId"),
        totalVideoCount = totalCatalogCount,
      )
    } catch (_: Exception) {
      null
    }
  }

  /** Fetches next page of long-form channel videos/podcasts, filtering out Shorts. */
  fun getMoreChannelVideos(channelId: String): Pair<List<NewPipeChannelVideo>, Boolean> {
    val key =
      when {
        channelTabExtractors.containsKey("vid:$channelId") -> "vid:$channelId"
        channelTabExtractors.containsKey("pod:$channelId") -> "pod:$channelId"
        else -> return emptyList<NewPipeChannelVideo>() to false
      }
    val (tab, page) = channelTabExtractors.remove(key) ?: return emptyList<NewPipeChannelVideo>() to false
    return try {
      init()
      val extractor = ServiceList.YouTube.getChannelTabExtractor(tab)
      val next = extractor.getPage(page) ?: return emptyList<NewPipeChannelVideo>() to false
      val items =
        next.items.filterIsInstance<StreamInfoItem>().mapNotNull { item ->
          val itemUrl = item.url.orEmpty()
          val durationSec = item.duration.takeIf { it > 0 }?.toInt()
          if (!isLongFormUpload(itemUrl, durationSec, item.isShortFormContent, item.name.orEmpty(), item.streamType)) return@mapNotNull null
          val id =
            VIDEO_ID_REGEX
              .find(itemUrl)
              ?.groupValues
              ?.getOrNull(1) ?: return@mapNotNull null
          NewPipeChannelVideo(
            id = id,
            title = item.name.orEmpty(),
            thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url,
            durationSec = durationSec,
            uploadDate = formatChannelUploadDate(item),
            uploadTimestampMs = extractUploadTimestampMs(item),
            viewCount = item.viewCount.takeIf { it >= 0 },
            isShort = false,
            description = item.shortDescription?.takeIf { it.isNotBlank() },
          )
        }
      val nextCursor = next.nextPage
      if (nextCursor != null) channelTabExtractors[key] = tab to nextCursor
      items to (nextCursor != null)
    } catch (_: Exception) {
      emptyList<NewPipeChannelVideo>() to false
    }
  }

  /** Fetches next page of channel playlists. */
  fun getMoreChannelPlaylists(channelId: String): Pair<List<NewPipeChannelPlaylist>, Boolean> {
    val key = "pl:$channelId"
    val (tab, page) = channelTabExtractors.remove(key) ?: return emptyList<NewPipeChannelPlaylist>() to false
    return try {
      init()
      val extractor = ServiceList.YouTube.getChannelTabExtractor(tab)
      val next = extractor.getPage(page) ?: return emptyList<NewPipeChannelPlaylist>() to false
      val items =
        next.items.filterIsInstance<org.schabi.newpipe.extractor.playlist.PlaylistInfoItem>().mapNotNull { item ->
          val plId =
            PLAYLIST_ID_REGEX
              .find(item.url.orEmpty())
              ?.groupValues
              ?.getOrNull(1) ?: return@mapNotNull null
          NewPipeChannelPlaylist(
            id = plId,
            title = item.name.orEmpty(),
            thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url,
            streamCount = item.streamCount.takeIf { it > 0 }?.toInt(),
          )
        }
      val nextCursor = next.nextPage
      if (nextCursor != null) channelTabExtractors[key] = tab to nextCursor
      items to (nextCursor != null)
    } catch (_: Exception) {
      emptyList<NewPipeChannelPlaylist>() to false
    }
  }

  /**
   * Searches YouTube channels directly so podcasters like Raj Shamani / Nikhil Kamath
   * resolve to their actual channel instead of unrelated music artists.
   */
  fun searchChannels(query: String): List<NewPipeChannelSearchItem> {
    if (query.isBlank()) return emptyList()
    return try {
      init()
      val service = ServiceList.YouTube
      val handler = service.searchQHFactory.fromQuery(query, listOf("channels"), "")
      val searchInfo = org.schabi.newpipe.extractor.search.SearchInfo.getInfo(service, handler)
      searchInfo.relatedItems
        .filterIsInstance<org.schabi.newpipe.extractor.channel.ChannelInfoItem>()
        .mapNotNull { ch ->
          val chUrl = ch.url?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val id =
            chUrl.substringAfter("/channel/", "").substringBefore('/').substringBefore('?')
              .takeIf { it.isNotBlank() }
              ?: chUrl.substringAfter("/@", "").substringBefore('/').substringBefore('?')
                .takeIf { it.isNotBlank() }?.let { "@$it" }
              ?: return@mapNotNull null
          NewPipeChannelSearchItem(
            channelId = id,
            name = ch.name.orEmpty(),
            avatarUrl = ch.thumbnails.maxByOrNull { it.width }?.url,
            subscriberCount = ch.subscriberCount.takeIf { it >= 0 },
            isVerified = ch.isVerified,
          )
        }
        .take(10)
    } catch (_: Exception) {
      emptyList()
    }
  }

  /** True standard YouTube autocomplete suggestions (not biased toward YouTube Music). */
  fun searchSuggestions(query: String): List<String> {
    if (query.isBlank()) return emptyList()
    return try {
      init()
      ServiceList.YouTube.suggestionExtractor
        .suggestionList(query)
        .orEmpty()
        .filter { it.isNotBlank() }
        .take(6)
    } catch (_: Exception) {
      emptyList()
    }
  }
}

data class NewPipeChannelVideo(
  val id: String,
  val title: String,
  val thumbnailUrl: String?,
  val durationSec: Int?,
  val uploadDate: String?,
  val uploadTimestampMs: Long? = null,
  val viewCount: Long?,
  val isShort: Boolean = false,
  val description: String? = null,
)

data class NewPipeChannelPlaylist(
  val id: String,
  val title: String,
  val thumbnailUrl: String?,
  val streamCount: Int?,
)

data class NewPipeChannelPage(
  val channelId: String,
  val name: String,
  val description: String,
  val avatarUrl: String?,
  val bannerUrl: String?,
  val subscriberCount: Long?,
  val isVerified: Boolean,
  val videos: List<NewPipeChannelVideo>,
  val podcasts: List<NewPipeChannelVideo>,
  val shorts: List<NewPipeChannelVideo>,
  val playlists: List<NewPipeChannelPlaylist>,
  val hasMoreVideos: Boolean = false,
  val hasMorePlaylists: Boolean = false,
  val totalVideoCount: Int? = null,
  val continuationToken: String? = null,
)

data class NewPipeChannelSearchItem(
  val channelId: String,
  val name: String,
  val avatarUrl: String?,
  val subscriberCount: Long?,
  val isVerified: Boolean,
)

data class NewPipeVideoTrack(
  val label: String,
  val height: Int,
  val videoUrl: String,
  val audioUrl: String? = null,
  val isMuxed: Boolean = true,
  val audioMimeType: String? = null,
)

data class NewPipeChapter(
  val title: String,
  val startMs: Long,
  val thumbnailUrl: String? = null,
)

data class NewPipeRelatedVideo(
  val id: String,
  val title: String,
  val author: String,
  val thumbnailUrl: String?,
  val durationSec: Int?,
)

data class NewPipePodcastEnrichment(
  val description: String,
  val uploadDate: String?,
  val uploaderName: String?,
  val uploaderAvatarUrl: String?,
  val uploaderUrl: String? = null,
  val uploaderChannelId: String? = null,
  val subtitleVttUrl: String?,
  val subtitleLanguage: String?,
  val chapters: List<NewPipeChapter>,
  val durationMs: Long,
  val relatedVideos: List<NewPipeRelatedVideo>,
)
